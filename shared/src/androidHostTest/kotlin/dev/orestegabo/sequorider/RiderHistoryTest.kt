package dev.orestegabo.sequorider

import dev.orestegabo.sequorider.core.missions.confirmsAcceptance
import dev.orestegabo.sequorider.feature.settings.RiderText
import dev.orestegabo.sequorider.model.DemoRiderData
import dev.orestegabo.sequorider.model.MissionDestinationType
import dev.orestegabo.sequorider.model.MissionStatus
import dev.orestegabo.sequorider.model.RiderIncident
import dev.orestegabo.sequorider.model.RiderIncidentAction
import dev.orestegabo.sequorider.model.RiderParcelHolder
import dev.orestegabo.sequorider.model.isInProgress
import dev.orestegabo.sequorider.ui.history.RiderHistoryOutcome
import dev.orestegabo.sequorider.ui.history.historyEntries
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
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
