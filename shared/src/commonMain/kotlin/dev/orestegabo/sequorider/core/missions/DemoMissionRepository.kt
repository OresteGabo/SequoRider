package dev.orestegabo.sequorider.core.missions

import dev.orestegabo.sequorider.model.DemoRiderData
import kotlin.time.Clock
import dev.orestegabo.sequorider.model.MissionStatus
import dev.orestegabo.sequorider.model.RiderMission
import dev.orestegabo.sequorider.model.RiderRelayDepositReceipt
import dev.orestegabo.sequorider.model.RiderIncident
import dev.orestegabo.sequorider.model.RiderIncidentAction
import dev.orestegabo.sequorider.model.RiderParcelHolder
import dev.orestegabo.sequorider.model.RiderProblemReceipt
import dev.orestegabo.sequorider.model.RiderProblemReport
import dev.orestegabo.sequorider.model.RiderRoutePlan
import dev.orestegabo.sequorider.model.RiderWorkAvailability
import dev.orestegabo.sequorider.model.RiderWorkBlockReason

interface RiderMissionRepository {
    fun close() = Unit
    suspend fun listMissions(courierId: String? = null, status: MissionStatus? = null): List<RiderMission>
    suspend fun getMission(missionId: String, includeRecipientDetails: Boolean = true): RiderMission?
    suspend fun acceptMission(missionId: String, offerAttempt: Long? = null): RiderMission
    suspend fun declineOffer(missionId: String, offerAttempt: Long)
    suspend fun cancelAssignment(missionId: String, assignmentAttempt: Long, reason: String)
    suspend fun hasCancellationReceipt(missionId: String, assignmentAttempt: Long): Boolean
    suspend fun startPickup(missionId: String): RiderMission
    suspend fun markPickedUp(
        missionId: String,
        proofMetadata: String?,
        idempotencyKey: String?,
        receivedPackageCount: Int? = null,
        expectedAssignmentAt: String? = null,
    ): RiderMission
    suspend fun startDelivery(missionId: String): RiderMission
    suspend fun markDelivered(missionId: String, proofMetadata: String?, deliveryPin: String?, idempotencyKey: String?): RiderMission
    suspend fun depositAtRelay(missionId: String, proofMetadata: String?, idempotencyKey: String?, relayPointId: String? = null, lockerCode: String? = null): RiderMission
    suspend fun reportProblem(missionId: String, report: RiderProblemReport): RiderMission
    suspend fun getProblemReceipt(missionId: String, idempotencyKey: String? = null): RiderProblemReceipt? = null
    suspend fun workAvailability(): RiderWorkAvailability
    suspend fun setAvailableForOffers(available: Boolean): RiderWorkAvailability
    fun activeRoute(): RiderRoutePlan
}

open class FakeRiderMissionRepository(
    missions: List<RiderMission> = DemoRiderData.missions,
) : RiderMissionRepository {
    private val missionState = missions.toMutableList()
    private var availableForOffers = true
    private val cancellationReceipts = mutableSetOf<Pair<String, Long>>()

    override suspend fun listMissions(courierId: String?, status: MissionStatus?): List<RiderMission> =
        missionState
            .filter { availableForOffers || it.status != MissionStatus.OFFERED_TO_COURIER }
            .filter { courierId == null || it.courierId == courierId }
            .filter { status == null || it.status == status }

    override suspend fun getMission(missionId: String, includeRecipientDetails: Boolean): RiderMission? =
        missionState.firstOrNull { it.id == missionId && (availableForOffers || it.status != MissionStatus.OFFERED_TO_COURIER) }

    override suspend fun acceptMission(missionId: String, offerAttempt: Long?): RiderMission =
        updateMission(missionId) {
            check(availableForOffers && it.status == MissionStatus.OFFERED_TO_COURIER)
            check(offerAttempt == null || it.offerAttempt == offerAttempt)
            it.copy(status = MissionStatus.ACCEPTED_BY_COURIER, acceptedAt = Clock.System.now().toString(), offerAttempt = null,
                offerMap = null, offerExpiresAt = null, offerTiming = null, offerFareCfa = null)
        }

    override suspend fun declineOffer(missionId: String, offerAttempt: Long) {
        val mission = requireMission(missionId)
        check(mission.status == MissionStatus.OFFERED_TO_COURIER && mission.offerAttempt == offerAttempt)
        missionState.remove(mission)
    }

    override suspend fun cancelAssignment(missionId: String, assignmentAttempt: Long, reason: String) {
        require(reason.isNotBlank())
        if (hasCancellationReceipt(missionId, assignmentAttempt)) return
        val mission = requireMission(missionId)
        check(mission.status == MissionStatus.ACCEPTED_BY_COURIER && mission.pickupAt == null &&
            mission.assignmentAttempt == assignmentAttempt)
        missionState.remove(mission)
        cancellationReceipts.add(missionId to assignmentAttempt)
    }

    override suspend fun hasCancellationReceipt(missionId: String, assignmentAttempt: Long): Boolean =
        missionId to assignmentAttempt in cancellationReceipts

    override suspend fun startPickup(missionId: String): RiderMission =
        requireMission(missionId)

    override suspend fun markPickedUp(
        missionId: String,
        proofMetadata: String?,
        idempotencyKey: String?,
        receivedPackageCount: Int?,
        expectedAssignmentAt: String?,
    ): RiderMission =
        updateMission(missionId) { mission ->
            require(receivedPackageCount == null || receivedPackageCount == mission.packageCount)
            require(expectedAssignmentAt == null || expectedAssignmentAt == (mission.acceptedAt ?: mission.assignedAt))
            mission.copy(
                status = MissionStatus.PICKED_UP_FROM_SELLER,
                pickupAt = Clock.System.now().toString(),
                pickupStops = mission.pickupStops.map { it.copy(completed = true) },
                routeStops = mission.routeStops.mapIndexed { index, stop -> if (index == 0) stop.copy(completed = true) else stop },
            )
        }

    override suspend fun startDelivery(missionId: String): RiderMission =
        requireMission(missionId)

    override suspend fun markDelivered(missionId: String, proofMetadata: String?, deliveryPin: String?, idempotencyKey: String?): RiderMission =
        updateMission(missionId) { mission ->
            mission.copy(
                status = MissionStatus.DELIVERED_TO_CUSTOMER,
                deliveredAt = Clock.System.now().toString(),
                dropoffStop = mission.dropoffStop.copy(completed = true),
                routeStops = mission.routeStops.mapIndexed { index, stop -> if (index == mission.routeStops.lastIndex) stop.copy(completed = true) else stop },
            )
        }

    override suspend fun depositAtRelay(missionId: String, proofMetadata: String?, idempotencyKey: String?, relayPointId: String?, lockerCode: String?): RiderMission =
        updateMission(missionId) { mission ->
            mission.copy(
                status = MissionStatus.DEPOSITED_AT_RELAY,
                relayDepositedAt = Clock.System.now().toString(),
                relayDepositReceipt = RiderRelayDepositReceipt(mission.currentStop?.address, lockerCode?.trim()),
                dropoffStop = mission.dropoffStop.copy(completed = true),
                routeStops = mission.routeStops.mapIndexed { index, stop -> if (index == mission.routeStops.lastIndex) stop.copy(completed = true) else stop },
            )
        }

    override suspend fun reportProblem(missionId: String, report: RiderProblemReport): RiderMission =
        updateMission(missionId) { mission ->
            val carrying = mission.pickupAt != null
            mission.copy(
                status = MissionStatus.PROBLEM_REPORTED,
                incident = RiderIncident(
                    holder = if (carrying) RiderParcelHolder.RIDER else RiderParcelHolder.MERCHANT,
                    nextAction = if (carrying) RiderIncidentAction.KEEP_PARCEL_AND_CONTACT_OPERATIONS else RiderIncidentAction.WAIT_FOR_OPERATIONS,
                    awaitingOperations = true,
                    reason = report.draft.reason,
                    note = report.draft.note,
                photoAttached = report.draft.photo != null,
                ),
            )
        }

    override suspend fun workAvailability(): RiderWorkAvailability =
        RiderWorkAvailability(
            canTakeNewWork = availableForOffers,
            reason = RiderWorkBlockReason.SELF_PAUSED.takeUnless { availableForOffers },
            availableForOffers = availableForOffers,
            canChangeAvailability = true,
        )

    override suspend fun setAvailableForOffers(available: Boolean): RiderWorkAvailability {
        availableForOffers = available
        return workAvailability()
    }

    override fun activeRoute(): RiderRoutePlan = DemoRiderData.routePlan

    private fun requireMission(missionId: String): RiderMission =
        missionState.firstOrNull { it.id == missionId } ?: error("Fake mission not found.")

    private fun updateMission(missionId: String, update: (RiderMission) -> RiderMission): RiderMission {
        val index = missionState.indexOfFirst { it.id == missionId }
        if (index < 0) error("Fake mission not found.")
        val updated = update(missionState[index])
        missionState[index] = updated
        return updated
    }
}

class DemoMissionRepository : FakeRiderMissionRepository()
