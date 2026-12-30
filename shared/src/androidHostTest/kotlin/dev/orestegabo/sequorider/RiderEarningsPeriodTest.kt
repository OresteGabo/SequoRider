package dev.orestegabo.sequorider

import dev.orestegabo.sequorider.model.DemoRiderData
import dev.orestegabo.sequorider.model.MissionDestinationType
import dev.orestegabo.sequorider.model.MissionStatus
import dev.orestegabo.sequorider.model.PayoutEntryStatus
import dev.orestegabo.sequorider.model.PayoutHistoryItem
import dev.orestegabo.sequorider.ui.payout.RiderEarningsPeriod
import dev.orestegabo.sequorider.ui.payout.riderEarningsPeriod
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Instant

class RiderEarningsPeriodTest {
    @Test
    fun todayUsesLomeMidnightAndIncludesSignedAdjustmentsButNotHoldsOrDuplicates() {
        val now = Instant.parse("2026-12-30T00:30:00Z")
        val credit = ledger("credit", "2026-12-29T19:00:00-05:00", amount = 500)
        val adjustment = ledger(
            "adjustment", "2026-12-30T00:02:00Z", amount = 100,
            status = PayoutEntryStatus.CORRECTED, direction = "Debit",
        ).copy(account = "Adjustment")
        val history = listOf(
            ledger("yesterday", "2026-12-29T23:59:59.999999999Z", amount = 200),
            credit,
            ledger("hold", "2026-12-30T00:03:00Z", status = PayoutEntryStatus.ON_HOLD),
            adjustment,
            credit.copy(payableAmountCfa = 999),
            ledger("review", "2026-12-30T00:04:00Z", status = PayoutEntryStatus.REVIEW_REQUIRED),
            ledger("future", "2026-12-30T00:30:00.001Z"),
            ledger("salary", "2026-12-30T00:05:00Z", status = PayoutEntryStatus.NOT_APPLICABLE),
        )

        val today = riderEarningsPeriod(RiderEarningsPeriod.Today, history, emptyList(), true, now)

        assertEquals(listOf("review", "hold", "adjustment", "credit"), today.entries.map { it.id })
        assertEquals(400L, today.earningsCfa)
        assertEquals(200L, today.dayDeltaCfa)
        assertEquals(0, today.completedTrips)
    }

    @Test
    fun weekBeginsOnMondayAndMonthOnTheFirstEvenWithOffsetTimestamps() {
        val now = Instant.parse("2027-01-07T10:00:00Z")
        val history = listOf(
            ledger("before-month", "2027-01-01T04:30:00+05:00", amount = 80),
            ledger("month-start", "2026-12-31T19:00:00-05:00", amount = 100),
            ledger("sunday", "2027-01-03T23:59:59Z", amount = 150),
            ledger("monday", "2027-01-03T19:00:00-05:00", amount = 200),
            ledger("right-now", "2027-01-07T10:00:00Z", amount = 250),
        )

        val week = riderEarningsPeriod(RiderEarningsPeriod.Week, history, emptyList(), true, now)
        val month = riderEarningsPeriod(RiderEarningsPeriod.Month, history, emptyList(), true, now)

        assertEquals(listOf("right-now", "monday"), week.entries.map { it.id })
        assertEquals(450L, week.earningsCfa)
        assertEquals(listOf("right-now", "monday", "sunday", "month-start"), month.entries.map { it.id })
        assertEquals(700L, month.earningsCfa)
        assertNull(week.dayDeltaCfa)
        assertNull(month.dayDeltaCfa)
    }

    @Test
    fun countsOnlyConfirmedTripCompletionsInTheSelectedPeriod() {
        val now = Instant.parse("2027-01-07T10:00:00Z")
        val completed = DemoRiderData.missions.first().copy(
            status = MissionStatus.DELIVERED_TO_CUSTOMER,
            deliveredAt = "2027-01-07T01:15:00Z",
            updatedAt = "2027-01-07T01:15:00Z",
        )
        val missions = listOf(
            completed, completed,
            completed.copy(id = "prior-week", deliveredAt = "2027-01-03T12:00:00Z"),
            completed.copy(id = "future", deliveredAt = "2027-01-07T10:00:01Z"),
            completed.copy(id = "unknown", deliveredAt = null),
            completed.copy(id = "cancelled", status = MissionStatus.CANCELLED),
            completed.copy(id = "ongoing", status = MissionStatus.ACCEPTED_BY_COURIER),
            completed.copy(
                id = "relay", status = MissionStatus.RELEASED_BY_RELAY,
                destinationType = MissionDestinationType.RELAY_POINT,
                relayDepositedAt = "2027-01-05T05:30:00+02:00",
            ),
        )

        assertEquals(1, riderEarningsPeriod(RiderEarningsPeriod.Today, emptyList(), missions, true, now).completedTrips)
        assertEquals(2, riderEarningsPeriod(RiderEarningsPeriod.Week, emptyList(), missions, true, now).completedTrips)
        assertEquals(3, riderEarningsPeriod(RiderEarningsPeriod.Month, emptyList(), missions, true, now).completedTrips)
        assertNull(riderEarningsPeriod(RiderEarningsPeriod.Today, emptyList(), missions, false, now).completedTrips)
    }

    @Test
    fun missingEarningsDatesOrInRangeDirectionsKeepAmountsUnknown() {
        val now = Instant.parse("2027-01-07T10:00:00Z")
        val today = ledger("today", "2027-01-07T01:00:00Z", amount = 100)
        val yesterday = ledger("yesterday", "2027-01-06T15:00:00Z", direction = null)
        val undatedHold = ledger("undated-hold", "", status = PayoutEntryStatus.ON_HOLD)

        val knownToday = riderEarningsPeriod(RiderEarningsPeriod.Today, listOf(today, yesterday, undatedHold), emptyList(), true, now)
        assertEquals(listOf("today"), knownToday.entries.map { it.id })
        assertEquals(100L, knownToday.earningsCfa)
        assertNull(knownToday.dayDeltaCfa)

        val missingDirection = riderEarningsPeriod(RiderEarningsPeriod.Today, listOf(today.copy(direction = null)), emptyList(), true, now)
        assertNull(missingDirection.earningsCfa)
        assertEquals(listOf("today"), missingDirection.entries.map { it.id })

        val missingTime = riderEarningsPeriod(RiderEarningsPeriod.Month, listOf(today.copy(createdAt = "")), emptyList(), true, now)
        assertNull(missingTime.earningsCfa)
        assertEquals(emptyList(), missingTime.entries)

        val empty = riderEarningsPeriod(RiderEarningsPeriod.Today, listOf(undatedHold), emptyList(), true, now)
        assertEquals(0L, empty.earningsCfa)
        assertEquals(0L, empty.dayDeltaCfa)
    }

    private fun ledger(
        id: String,
        at: String,
        amount: Int = 50,
        status: PayoutEntryStatus = PayoutEntryStatus.AVAILABLE,
        direction: String? = "Credit",
    ) = PayoutHistoryItem(
        id = id,
        missionId = id,
        amountCfa = amount,
        payableAmountCfa = amount,
        status = status,
        payableToRider = direction == "Credit",
        description = "",
        createdAt = at,
        account = "CourierPayable",
        direction = direction,
    )
}
