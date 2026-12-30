package dev.orestegabo.sequorider

import dev.orestegabo.sequorider.core.missions.FakeRiderMissionRepository
import dev.orestegabo.sequorider.core.missions.RiderMissionApiException
import dev.orestegabo.sequorider.core.missions.RiderOfflineActionKind
import dev.orestegabo.sequorider.core.missions.RiderOfflineActionPhase
import dev.orestegabo.sequorider.core.missions.RiderOfflineInput
import dev.orestegabo.sequorider.core.missions.RiderOfflineSyncResult
import dev.orestegabo.sequorider.core.missions.RiderProblemReportResult
import dev.orestegabo.sequorider.core.missions.fieldProblemReport
import dev.orestegabo.sequorider.core.missions.offlineAction
import dev.orestegabo.sequorider.core.missions.syncOfflineAction
import dev.orestegabo.sequorider.model.DemoRiderData
import dev.orestegabo.sequorider.model.MissionDestinationType
import dev.orestegabo.sequorider.model.MissionStatus
import dev.orestegabo.sequorider.model.ProofRequirement
import dev.orestegabo.sequorider.model.RiderMission
import dev.orestegabo.sequorider.model.RiderIncidentPhoto
import dev.orestegabo.sequorider.model.RiderProblemDraft
import dev.orestegabo.sequorider.model.RiderProblemReason
import dev.orestegabo.sequorider.model.RiderProblemReceipt
import dev.orestegabo.sequorider.model.RiderProblemReport
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertSame

class RiderOfflineDeliverySyncTest {
    private val assigned = DemoRiderData.missions.first().copy(
        status = MissionStatus.PICKED_UP_FROM_SELLER,
        destinationType = MissionDestinationType.CUSTOMER_ADDRESS,
        proofRequirements = listOf(ProofRequirement.DELIVERY_PIN),
        courierId = "fixture-rider",
        assignmentAttempt = 3,
        pickupAt = "2026-12-30T09:00:00Z",
        updatedAt = "2026-12-30T09:00:00Z",
        incident = null,
    )
    private val marker = checkNotNull(assigned.offlineAction(RiderOfflineActionKind.HOME_DELIVERY))
    private val proof = RiderOfflineInput.HomeProof("123456", null)

    @Test
    fun lostDeliveryReplyConfirmsWithOneWriteAndTheOriginalKey() = runBlocking {
        val repo = OfflineRepo(assigned)
        repo.writeThen = { mission ->
            repo.current = mission.copy(status = MissionStatus.DELIVERED_TO_CUSTOMER, deliveredAt = "2026-12-30T09:05:00Z")
            error("simulated lost response")
        }
        var marked = 0

        val result = repo.syncOfflineAction(marker, proof) {
            assertEquals(1, repo.reads)
            assertEquals(0, repo.writes)
            marked++
            true
        }

        assertIs<RiderOfflineSyncResult.Delivered>(result)
        assertEquals(1, marked)
        assertEquals(1, repo.writes)
        assertEquals(marker.idempotencyKey, repo.writeKey)
    }

    @Test
    fun possiblySentPinIsReconciledWithoutRepeatingIt() = runBlocking {
        val repo = OfflineRepo(assigned)
        val attempted = marker.copy(phase = RiderOfflineActionPhase.MAY_HAVE_BEEN_SENT)
        assertIs<RiderOfflineSyncResult.Reenter>(
            repo.syncOfflineAction(attempted, proof) { error("must not mark another attempt") },
        )
        assertEquals(0, repo.writes)

        repo.current = assigned.copy(status = MissionStatus.DELIVERED_TO_CUSTOMER, deliveredAt = "2026-12-30T09:05:00Z")
        assertIs<RiderOfflineSyncResult.Delivered>(
            repo.syncOfflineAction(attempted, null) { error("must not mark another attempt") },
        )
        assertEquals(0, repo.writes)
    }

    @Test
    fun offlineOrReassignedReadPreventsSending() = runBlocking {
        val repo = OfflineRepo(assigned)
        repo.readFailure = IllegalStateException("loopback unavailable")
        assertSame(RiderOfflineSyncResult.Waiting, repo.syncOfflineAction(marker, proof) { false })

        repo.readFailure = null
        repo.current = assigned.copy(assignmentAttempt = 4)
        assertIs<RiderOfflineSyncResult.NoLongerAssigned>(repo.syncOfflineAction(marker, proof) { false })

        repo.current = assigned
        assertSame(RiderOfflineSyncResult.MarkerUnavailable, repo.syncOfflineAction(marker, proof) { false })
        assertEquals(0, repo.writes)
    }

    @Test
    fun rejectedPinRequiresExplicitReentry() = runBlocking {
        val repo = OfflineRepo(assigned)
        val rejection = RiderMissionApiException(400, """{"code":"invalid_delivery_pin"}""", IllegalStateException("PIN rejected"))
        repo.writeThen = { throw rejection }

        val result = assertIs<RiderOfflineSyncResult.Reenter>(repo.syncOfflineAction(marker, proof) { true })

        assertSame(rejection, result.error)
        assertEquals(1, repo.writes)
    }

    @Test
    fun incidentReceiptAfterRestartDoesNotNeedLocalEvidence() = runBlocking {
        val attempted = checkNotNull(assigned.offlineAction(RiderOfflineActionKind.INCIDENT))
            .copy(phase = RiderOfflineActionPhase.MAY_HAVE_BEEN_SENT)
        val repo = OfflineRepo(assigned).apply { receipt = RiderProblemReceipt(assignmentReleased = true, incident = null) }

        val result = assertIs<RiderOfflineSyncResult.IncidentRecorded>(
            repo.syncOfflineAction(attempted, null) { error("receipt found") },
        )

        assertEquals(repo.receipt, assertIs<RiderProblemReportResult.Receipt>(result.result).receipt)
        assertEquals(attempted.idempotencyKey, repo.receiptKey)
        assertEquals(0, repo.reads)
        assertEquals(0, repo.writes)
    }

    @Test
    fun interruptedIncidentUploadRepeatsTheExactReportAfterCheckingForAReceipt() = runBlocking {
        val queued = checkNotNull(assigned.offlineAction(RiderOfflineActionKind.INCIDENT))
        val photo = RiderIncidentPhoto(byteArrayOf(1, 2, 3))
        val report = assigned.fieldProblemReport(RiderProblemDraft(RiderProblemReason.RECIPIENT_UNREACHABLE, "No answer", photo))
        val repo = OfflineRepo(assigned)
        repo.reportThen = { error("connection dropped before the report reached the server") }
        val input = RiderOfflineInput.Incident(report)

        assertSame(RiderOfflineSyncResult.Waiting, repo.syncOfflineAction(queued, input) { true })
        assertEquals(queued.idempotencyKey, repo.receiptKey)
        assertEquals(1, repo.reports.size)

        repo.reportThen = {
            assertEquals(2, repo.receiptReads)
            repo.receipt = RiderProblemReceipt(assignmentReleased = false, incident = null, photoAttached = true)
            error("connection dropped after the server saved the report")
        }
        val sent = queued.copy(phase = RiderOfflineActionPhase.MAY_HAVE_BEEN_SENT)
        val result = assertIs<RiderOfflineSyncResult.IncidentRecorded>(repo.syncOfflineAction(sent, input) { true })

        assertEquals(repo.receipt, assertIs<RiderProblemReportResult.Receipt>(result.result).receipt)
        assertEquals(2, repo.reports.size)
        repo.reports.forEach { submitted -> assertSame(report, submitted) }
    }

    @Test
    fun roadsideBeforePickupQueuesAgainstOnlyTheExactUnchangedAssignment() = runBlocking {
        val awaitingPickup = assigned.copy(status = MissionStatus.ACCEPTED_BY_COURIER, pickupAt = null)
        assertNull(awaitingPickup.offlineAction(RiderOfflineActionKind.INCIDENT))
        assertNull(awaitingPickup.copy(assignmentAttempt = null).offlineAction(RiderOfflineActionKind.INCIDENT, roadside = true))
        val queued = checkNotNull(awaitingPickup.offlineAction(RiderOfflineActionKind.INCIDENT, roadside = true))
        val report = awaitingPickup.fieldProblemReport(RiderProblemDraft(RiderProblemReason.FLAT_TIRE, null))
        val repo = OfflineRepo(assigned)

        assertIs<RiderOfflineSyncResult.NoLongerAssigned>(
            repo.syncOfflineAction(queued, RiderOfflineInput.Incident(report)) { error("pickup already happened") },
        )
        assertEquals(0, repo.reports.size)

        repo.current = awaitingPickup
        val transfer = report.copy(draft = report.draft.copy(requestParcelTransfer = true))
        assertIs<RiderOfflineSyncResult.Reenter>(
            repo.syncOfflineAction(queued, RiderOfflineInput.Incident(transfer)) { error("parcel not held") },
        )
        repo.reportThen = { awaitingPickup.copy(status = MissionStatus.PROBLEM_REPORTED) }
        assertIs<RiderOfflineSyncResult.IncidentRecorded>(
            repo.syncOfflineAction(queued, RiderOfflineInput.Incident(report)) { true },
        )
        assertEquals(listOf(report), repo.reports)
    }

    private class OfflineRepo(var current: RiderMission) : FakeRiderMissionRepository() {
        var reads = 0
        var writes = 0
        var writeKey: String? = null
        var receiptKey: String? = null
        var receiptReads = 0
        val reports = mutableListOf<RiderProblemReport>()
        var receipt: RiderProblemReceipt? = null
        var readFailure: Throwable? = null
        var writeThen: (RiderMission) -> RiderMission = { it }
        var reportThen: () -> RiderMission = { current }

        override suspend fun getMission(missionId: String, includeRecipientDetails: Boolean): RiderMission {
            reads++
            readFailure?.let { throw it }
            return current
        }

        override suspend fun markDelivered(
            missionId: String,
            proofMetadata: String?,
            deliveryPin: String?,
            idempotencyKey: String?,
        ): RiderMission {
            writes++
            writeKey = idempotencyKey
            return writeThen(current)
        }

        override suspend fun reportProblem(missionId: String, report: RiderProblemReport): RiderMission {
            reports += report
            return reportThen()
        }

        override suspend fun getProblemReceipt(missionId: String, idempotencyKey: String?): RiderProblemReceipt? {
            receiptReads++
            receiptKey = idempotencyKey
            return receipt
        }
    }
}
