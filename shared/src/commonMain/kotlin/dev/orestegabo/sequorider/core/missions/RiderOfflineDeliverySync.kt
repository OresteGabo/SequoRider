package dev.orestegabo.sequorider.core.missions

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.orestegabo.sequorider.core.network.RiderActionNeedsRetryException
import dev.orestegabo.sequorider.core.network.SequoApiException
import dev.orestegabo.sequorider.core.network.riderAccessDenied
import dev.orestegabo.sequorider.core.network.riderRequest
import dev.orestegabo.sequorider.model.MissionDestinationType
import dev.orestegabo.sequorider.model.MissionStatus
import dev.orestegabo.sequorider.model.ProofRequirement
import dev.orestegabo.sequorider.model.RiderMission
import dev.orestegabo.sequorider.model.RiderProblemReport

/** Sensitive inputs are neither serializable nor retained across a workspace or process restart. */
internal sealed interface RiderOfflineInput {
    class HomeProof(val pin: String?, val note: String?) : RiderOfflineInput
    class Incident(val report: RiderProblemReport) : RiderOfflineInput
}

internal sealed interface RiderOfflineSyncResult {
    data class Delivered(val mission: RiderMission) : RiderOfflineSyncResult
    data class IncidentRecorded(val result: RiderProblemReportResult) : RiderOfflineSyncResult
    data class Reenter(val error: Throwable? = null) : RiderOfflineSyncResult
    data class RetryManually(val error: Throwable) : RiderOfflineSyncResult
    data class NoLongerAssigned(val error: Throwable? = null) : RiderOfflineSyncResult
    data object Waiting : RiderOfflineSyncResult
    data object MarkerUnavailable : RiderOfflineSyncResult
}

internal class RiderDeliveryOutbox(
    private val accountId: String,
    private val store: RiderOfflineActionStore,
) {
    var actions by mutableStateOf(emptyList<RiderOfflineAction>())
        private set
    var loaded by mutableStateOf(false)
        private set
    private val inputs = mutableMapOf<String, RiderOfflineInput>()

    suspend fun load() {
        actions = store.read(accountId)
        loaded = true
    }

    suspend fun stage(action: RiderOfflineAction, input: RiderOfflineInput): Boolean {
        if (!loaded) load()
        val previous = actions.firstOrNull(action::sameAssignment)
        val saved = when {
            previous == null -> store.enqueue(accountId, action)
            previous.phase == RiderOfflineActionPhase.NEEDS_REENTRY && previous.sameOperation(action) ->
                store.update(accountId, previous, action)
            else -> false
        }
        if (!saved) {
            load()
            return false
        }
        // Publish the input before the worker can observe the persisted operation.
        val persisted = store.read(accountId)
        if (action !in persisted) {
            actions = persisted
            return false
        }
        inputs[action.idempotencyKey] = input
        actions = persisted
        return true
    }

    fun input(action: RiderOfflineAction): RiderOfflineInput? = inputs[action.idempotencyKey]

    fun forgetInput(action: RiderOfflineAction) {
        inputs.remove(action.idempotencyKey)
    }

    fun clearInputs() = inputs.clear()

    suspend fun changePhase(action: RiderOfflineAction, phase: RiderOfflineActionPhase): RiderOfflineAction? {
        val updated = action.copy(phase = phase)
        if (!store.update(accountId, action, updated)) {
            load()
            return null
        }
        actions = actions.map { if (it == action) updated else it }
        if (phase == RiderOfflineActionPhase.NEEDS_REENTRY) forgetInput(action)
        return updated
    }

    suspend fun finish(action: RiderOfflineAction) {
        forgetInput(action)
        try {
            store.remove(accountId, action)
        } finally {
            // The server outcome is authoritative even if clearing a local marker fails.
            actions = actions - action
        }
    }

    suspend fun clear() {
        clearInputs()
        actions = emptyList()
        store.clear(accountId)
    }
}

internal fun RiderMission.offlineAction(kind: RiderOfflineActionKind, roadside: Boolean = false): RiderOfflineAction? {
    val courier = courierId?.takeIf(String::isNotBlank) ?: return null
    val pickup = pickupAt?.takeIf(String::isNotBlank)
    val awaitingPickup = roadside && kind == RiderOfflineActionKind.INCIDENT && pickupAt == null &&
        assignmentAttempt != null && status == MissionStatus.ACCEPTED_BY_COURIER
    val holdingParcel = pickup != null && status == MissionStatus.PICKED_UP_FROM_SELLER
    if ((!holdingParcel && !awaitingPickup) || incident?.awaitingOperations == true) return null
    val revision = updatedAt?.takeIf(String::isNotBlank)
    val key = when (kind) {
        RiderOfflineActionKind.HOME_DELIVERY -> {
            if (destinationType != MissionDestinationType.CUSTOMER_ADDRESS) return null
            "$id-deliver"
        }
        RiderOfflineActionKind.INCIDENT -> {
            if (revision == null) return null
            "$id-problem-$revision"
        }
    }
    return RiderOfflineAction(
        kind = kind,
        missionId = id,
        courierId = courier,
        assignmentAttempt = assignmentAttempt,
        pickupAt = pickup,
        idempotencyKey = key,
        expectedUpdatedAt = revision.takeIf { kind == RiderOfflineActionKind.INCIDENT },
        roadside = roadside,
    )
}

/** Reconcile before any retry and never submit against a cached assignment. */
internal suspend fun RiderMissionRepository.syncOfflineAction(
    action: RiderOfflineAction,
    input: RiderOfflineInput?,
    markPotentiallySent: suspend () -> Boolean,
): RiderOfflineSyncResult {
    if (action.kind == RiderOfflineActionKind.INCIDENT && action.phase == RiderOfflineActionPhase.MAY_HAVE_BEEN_SENT) {
        val receipt = riderRequest { getProblemReceipt(action.missionId, action.idempotencyKey) }
        receipt.exceptionOrNull()?.let { return offlineReadFailure(it) }
        receipt.getOrNull()?.let {
            val draft = (input as? RiderOfflineInput.Incident)?.report?.draft
            return if (draft?.matchesRecordedReport(it.photoAttached, it.requestParcelTransfer) == false) {
                RiderOfflineSyncResult.Reenter()
            } else {
                RiderOfflineSyncResult.IncidentRecorded(RiderProblemReportResult.Receipt(it))
            }
        }
    }

    val read = riderRequest { getMission(action.missionId, includeRecipientDetails = false) }
    read.exceptionOrNull()?.let { return offlineReadFailure(it) }
    val mission = read.getOrNull()
    if (mission == null || !action.matchesAssignment(mission)) return RiderOfflineSyncResult.NoLongerAssigned()

    if (action.kind == RiderOfflineActionKind.HOME_DELIVERY &&
        mission.status == MissionStatus.DELIVERED_TO_CUSTOMER && !mission.deliveredAt.isNullOrBlank()
    ) {
        return RiderOfflineSyncResult.Delivered(mission)
    }

    if (mission.offlineAction(action.kind, action.roadside) == null) return RiderOfflineSyncResult.NoLongerAssigned()

    return when (action.kind) {
        RiderOfflineActionKind.HOME_DELIVERY -> {
            val proof = input as? RiderOfflineInput.HomeProof ?: return RiderOfflineSyncResult.Reenter()
            // An unanswered PIN submission may have consumed an attempt. A fresh scoped read
            // can confirm success; another PIN submission requires the rider's explicit action.
            if (action.phase != RiderOfflineActionPhase.QUEUED ||
                mission.destinationType != MissionDestinationType.CUSTOMER_ADDRESS ||
                (ProofRequirement.DELIVERY_PIN in mission.proofRequirements) != (proof.pin != null)
            ) return RiderOfflineSyncResult.Reenter()
            if (!markPotentiallySent()) return RiderOfflineSyncResult.MarkerUnavailable
            val result = riderRequest {
                completeCustomerDeliveryWithReadback(mission, proof.pin, proof.note, action.idempotencyKey)
            }
            result.getOrNull()?.let { RiderOfflineSyncResult.Delivered(it) }
                ?: offlineWriteFailure(result.exceptionOrNull())
        }
        RiderOfflineActionKind.INCIDENT -> {
            if (mission.updatedAt != action.expectedUpdatedAt) return RiderOfflineSyncResult.NoLongerAssigned()
            val report = (input as? RiderOfflineInput.Incident)?.report ?: return RiderOfflineSyncResult.Reenter()
            if (report.idempotencyKey != action.idempotencyKey || report.expectedUpdatedAt != action.expectedUpdatedAt ||
                (report.draft.requestParcelTransfer && action.pickupAt == null)
            ) {
                return RiderOfflineSyncResult.Reenter()
            }
            if (!markPotentiallySent()) return RiderOfflineSyncResult.MarkerUnavailable
            val result = riderRequest { reportProblemWithReadback(mission, report) }
            result.getOrNull()?.let { RiderOfflineSyncResult.IncidentRecorded(it) }
                ?: offlineWriteFailure(result.exceptionOrNull())
        }
    }
}

private fun offlineReadFailure(error: Throwable): RiderOfflineSyncResult = when {
    riderAccessDenied(error) || error.riderOfflineStatusCode() == 404 -> RiderOfflineSyncResult.NoLongerAssigned(error)
    error is RiderActionNeedsRetryException || error.riderOfflineStatusCode() == 429 -> RiderOfflineSyncResult.RetryManually(error)
    else -> RiderOfflineSyncResult.Waiting
}

private fun offlineWriteFailure(error: Throwable?): RiderOfflineSyncResult = when {
    error == null -> RiderOfflineSyncResult.Waiting
    riderAccessDenied(error) || error.riderOfflineStatusCode() == 404 -> RiderOfflineSyncResult.NoLongerAssigned(error)
    error is RiderActionNeedsRetryException || error.riderOfflineStatusCode() == 429 -> RiderOfflineSyncResult.RetryManually(error)
    error is RiderDeliveryUnconfirmedException || error is RiderProblemUnconfirmedException -> {
        // Reconcile on the next successful read before asking for the PIN again.
        when (val cause = error.cause) {
            is RiderMissionApiException -> if (cause.statusCode == 429) RiderOfflineSyncResult.RetryManually(cause) else RiderOfflineSyncResult.Waiting
            else -> RiderOfflineSyncResult.Waiting
        }
    }
    else -> RiderOfflineSyncResult.Reenter(error)
}

private fun Throwable.riderOfflineStatusCode(): Int? = when (this) {
    is RiderMissionApiException -> statusCode
    is SequoApiException -> statusCode
    else -> null
}
