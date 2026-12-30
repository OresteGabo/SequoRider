package dev.orestegabo.sequorider

import dev.orestegabo.sequorider.model.DemoRiderData
import dev.orestegabo.sequorider.model.MissionStatus
import dev.orestegabo.sequorider.model.PayoutEntryStatus
import dev.orestegabo.sequorider.ui.home.riderHomeOverview
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Instant

class RiderHomeOverviewTest {
    @Test
    fun groupsCompletionAndRecordedEarningsByLomeDay() {
        val now = Instant.parse("2026-12-30T00:30:00Z")
        val mission = DemoRiderData.missions.first { it.status == MissionStatus.DELIVERED_TO_CUSTOMER }
        val completedToday = mission.copy(deliveredAt = "2026-12-29T19:05:00-05:00")
        val missions = listOf(
            completedToday,
            mission.copy(id = "yesterday", deliveredAt = "2026-12-29T23:59:59Z"),
            mission.copy(id = "malformed", deliveredAt = null, createdAt = "2026-12-30T00:15:00Z"),
            mission.copy(id = "cancelled", status = MissionStatus.CANCELLED, deliveredAt = "2026-12-30T00:20:00Z"),
        )
        val credit = DemoRiderData.payoutHistory.first().copy(createdAt = "2026-12-30T00:06:00Z")
        val entries = listOf(
            credit,
            credit.copy(id = "prior-credit", missionId = "yesterday", createdAt = "2026-12-29T23:59:59Z"),
            credit.copy(id = "hold", status = PayoutEntryStatus.ON_HOLD),
            credit.copy(id = "debit", missionId = "adjustment", status = PayoutEntryStatus.CORRECTED, direction = "Debit",
                payableAmountCfa = 100),
        )
        val overview = riderHomeOverview(missions, true, DemoRiderData.payoutSummary, entries, now)

        assertEquals(1, overview.metrics.completedMissions)
        assertEquals(400L, overview.metrics.earningsCfa)
        assertNull(overview.metrics.distanceKm)
        assertEquals(completedToday, overview.latestActivity?.mission)
        assertEquals(500, overview.latestActivity?.recordedPayCfa)
    }

    @Test
    fun keepsMissingReadsAndSalariedPayDistinctFromARecordedZero() {
        val now = Instant.parse("2026-12-30T00:30:00Z")
        val unavailable = riderHomeOverview(emptyList(), false, null, emptyList(), now)
        assertNull(unavailable.metrics.completedMissions)
        assertNull(unavailable.metrics.earningsCfa)

        val salaried = riderHomeOverview(emptyList(), true, DemoRiderData.payoutSummary.copy(payable = false), emptyList(), now)
        assertEquals(0, salaried.metrics.completedMissions)
        assertNull(salaried.metrics.earningsCfa)
    }
}
