package dev.orestegabo.sequorider

import dev.orestegabo.sequorider.core.missions.confirmsAcceptance
import dev.orestegabo.sequorider.feature.settings.RiderText
import dev.orestegabo.sequorider.model.DemoRiderData
import dev.orestegabo.sequorider.model.MissionDestinationType
import dev.orestegabo.sequorider.model.MissionStatus
import dev.orestegabo.sequorider.model.PayoutEntryStatus
import dev.orestegabo.sequorider.model.PayoutHistoryItem
import dev.orestegabo.sequorider.model.RiderIncident
import dev.orestegabo.sequorider.model.RiderIncidentAction
import dev.orestegabo.sequorider.model.RiderParcelHolder
import dev.orestegabo.sequorider.model.isInProgress
import dev.orestegabo.sequorider.ui.history.RiderHistoryOutcome
import dev.orestegabo.sequorider.ui.history.historyDetailsFor
import dev.orestegabo.sequorider.ui.history.historyEarningsByMission
import dev.orestegabo.sequorider.ui.history.historyEntries
import dev.orestegabo.sequorider.ui.history.lomeDay
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

class RiderHistoryTest {
    private val assigned = DemoRiderData.missions.first().copy(
        status = MissionStatus.ACCEPTED_BY_COURIER,
        publicReference = null,
        createdAt = null,
        updatedAt = null,
        deliveredAt = null,
        relayDepositedAt = null,
    )

    @Test
    fun historyShowsRiderHandoffsAndKeepsUnresolvedCustodyInActiveWork() {
        val relay = assigned.copy(
            id = "relay-leg",
            status = MissionStatus.DEPOSITED_AT_RELAY,
            destinationType = MissionDestinationType.RELAY_POINT,
            relayDepositedAt = "2026-12-10T09:30:00+02:00",
        )
        val collected = relay.copy(
            id = "relay-withdrawal-leg", status = MissionStatus.RELEASED_BY_RELAY, deliveredAt = "2026-12-10T13:00:00Z",
        )
        val home = assigned.copy(
            id = "home-leg", status = MissionStatus.DELIVERED_TO_CUSTOMER, destinationType = MissionDestinationType.CUSTOMER_ADDRESS,
            publicReference = "RDR-HOME-01", deliveredAt = "2026-12-10T08:15:00Z",
        )
        val sequo = assigned.copy(
            id = "sequo-leg", status = MissionStatus.HANDED_TO_SEQUO,
            destinationType = MissionDestinationType.SEQUO_CONSOLIDATION, updatedAt = "2026-12-10T07:45:00Z",
        )
        val cancelled = assigned.copy(id = "released-cancelled", status = MissionStatus.CANCELLED, updatedAt = "2026-12-10T06:00:00Z")
        val issue = assigned.copy(id = "live-problem", status = MissionStatus.PROBLEM_REPORTED)
        val heldCancellation = cancelled.copy(
            id = "held-cancellation",
            incident = RiderIncident(RiderParcelHolder.RIDER, RiderIncidentAction.KEEP_PARCEL_AND_CONTACT_OPERATIONS, true),
        )
        val missions = listOf(assigned, collected, issue, cancelled, sequo, relay, heldCancellation, home)
        val entries = missions.historyEntries()

        assertEquals(listOf(home.id, sequo.id, collected.id, relay.id, cancelled.id), entries.map { it.id })
        assertEquals(listOf(RiderHistoryOutcome.HomeDelivery, RiderHistoryOutcome.SequoReceipt, RiderHistoryOutcome.RelayHandoff,
            RiderHistoryOutcome.RelayHandoff, RiderHistoryOutcome.Cancelled), entries.map { it.outcome })
        assertEquals(listOf(RiderText.HomeDelivery, RiderText.HistorySequoConsolidation, RiderText.HistoryRelayDelivery),
            entries.take(3).map { it.routeType })
        assertEquals(Instant.parse("2026-12-10T07:30:00Z"), entries[2].time)
        assertEquals(entries[2].time, entries[3].time)
        assertEquals(RiderText.HistoryCancelledAt, entries.last().timeLabel)
        assertEquals(listOf(assigned.id, issue.id, heldCancellation.id), missions.filter { it.isInProgress() }.map { it.id })
        assertTrue(relay.confirmsAcceptance(relay.id))
    }

    @Test
    fun tripDetailsRequireTheSameAssignmentAndUseTheRidersActualHandoff() {
        val summary = assigned.copy(id = "completed-leg", courierId = "assigned-courier")
        val detail = summary.copy(
            status = MissionStatus.RELEASED_BY_RELAY,
            destinationType = MissionDestinationType.RELAY_POINT,
            pickupName = "Recorded pickup shop",
            pickupAt = "2026-12-10T09:10:00+02:00",
            relayDepositedAt = "2026-12-10T07:30:00Z",
            deliveredAt = "2026-12-10T13:00:00Z",
            packageCount = 3,
            problemMetadata = "Private proof metadata",
        )
        val scoped = assertNotNull(detail.historyDetailsFor(summary))
        assertEquals("Recorded pickup shop", scoped.trip.pickupName)
        assertEquals(3, scoped.trip.packageCount)
        assertEquals(Instant.parse("2026-12-10T07:10:00Z"), scoped.pickupAt)
        assertEquals(Instant.parse("2026-12-10T07:30:00Z"), scoped.trip.completedAt)
        assertEquals(20L, scoped.tripDurationMinutes)
        assertEquals(true, scoped.proofRecorded)
        assertFalse(scoped.toString().contains("Private proof metadata"))
        assertNull(detail.historyDetailsFor(summary.copy(id = "different-leg")))
        assertNull(detail.historyDetailsFor(summary.copy(courierId = "different-courier")))
        assertNull(detail.copy(status = MissionStatus.ACCEPTED_BY_COURIER).historyDetailsFor(summary))
        val legacy = assertNotNull(detail.copy(relayDepositedAt = null).historyDetailsFor(summary))
        assertNull(legacy.tripDurationMinutes)
        assertNull(legacy.proofRecorded)
    }

    @Test
    fun groupsHistoryByLomeDayAndKeepsFallbackDatesOutOfCompletionCounts() {
        val delivery = assigned.copy(
            id = "daily-delivery",
            code = "DELIVERY-02",
            publicReference = "a19277c7-0670-47a2-8980-87a22a1d2b03",
            status = MissionStatus.DELIVERED_TO_CUSTOMER,
            deliveredAt = "2026-12-11T00:30:00+02:00",
        )
        val legacy = delivery.copy(id = "legacy-delivery", deliveredAt = null, createdAt = "2026-12-11T12:15:00Z")
        val entries = listOf(delivery, legacy).historyEntries()

        assertEquals(listOf("2026-12-11", "2026-12-10"), entries.groupBy { it.time?.lomeDay() }.keys.toList())
        assertNull(entries.first().completedAt)
        assertEquals("2026-12-10", entries.last().completedAt?.lomeDay())
        assertEquals("DELIVERY-02", entries.last().reference)
    }

    @Test
    fun showsOnlySignedCourierLedgerAmountsNetOfCorrectionsAndDuplicates() {
        val credit = PayoutHistoryItem(
            id = "recorded-credit",
            missionId = "completed-mission",
            amountCfa = 1500,
            payableAmountCfa = 1500,
            status = PayoutEntryStatus.AVAILABLE,
            payableToRider = true,
            description = "",
            createdAt = "2026-12-10T07:00:00Z",
            account = "CourierPayable",
            direction = "Credit",
        )
        val correction = credit.copy(
            id = "recorded-correction",
            payableAmountCfa = 300,
            status = PayoutEntryStatus.CORRECTED,
            direction = "Debit",
        )
        val wrongAccount = credit.copy(id = "wrong-account", account = "PlatformRevenue")
        val missingDirection = credit.copy(id = "missing-direction", direction = null)
        val onHold = credit.copy(id = "hold", status = PayoutEntryStatus.ON_HOLD)
        val records = listOf(credit, credit, correction, wrongAccount, missingDirection, onHold)

        val now = Instant.parse("2026-12-10T08:00:00Z")
        assertEquals(mapOf("completed-mission" to 1200L), records.filterNot { it == missingDirection }.historyEarningsByMission(now))
        assertEquals(emptyMap(), records.historyEarningsByMission(now))
    }

    @Test
    fun legacyHistoryUsesOnlyVerifiedReferenceAndDateFields() {
        val legacy = assigned.copy(
            id = "legacy-id",
            code = "LEGACY-MISSION",
            orderReference = "ORDER-REFERENCE",
            status = MissionStatus.DELIVERED_TO_CUSTOMER,
            deliveredAt = "unavailable-date",
            updatedAt = " ",
            createdAt = "2026-12-10T07:00:00Z",
            problemMetadata = "Fixture internal review",
            expectedPayoutCfa = 850,
        )
        val noFields = legacy.copy(id = "no-fields", code = "", createdAt = null, status = MissionStatus.CANCELLED)
        val entries = listOf(noFields, legacy).historyEntries()

        assertEquals("LEGACY-MISSION", entries.first().reference)
        assertEquals(RiderText.CreatedAt, entries.first().timeLabel)
        assertEquals(Instant.parse("2026-12-10T07:00:00Z"), entries.first().time)
        assertNull(entries.last().reference)
        assertNull(entries.last().time)
        assertFalse(entries.toString().contains("Fixture internal review"))
        assertFalse(entries.toString().contains("ORDER-REFERENCE"))
        assertFalse(entries.toString().contains("850"))
    }
}
