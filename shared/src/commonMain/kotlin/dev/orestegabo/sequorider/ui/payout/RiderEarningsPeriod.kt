package dev.orestegabo.sequorider.ui.payout

import dev.orestegabo.sequorider.model.PayoutEntryStatus
import dev.orestegabo.sequorider.model.PayoutHistoryItem
import dev.orestegabo.sequorider.model.PayoutSummary
import dev.orestegabo.sequorider.model.RiderMission
import dev.orestegabo.sequorider.platform.parseRiderHistoryInstant
import dev.orestegabo.sequorider.ui.history.historyEntries
import dev.orestegabo.sequorider.ui.history.lomeDay
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.nanoseconds
import kotlin.time.Instant

internal enum class RiderEarningsPeriod { Today, Week, Month }

internal data class RiderEarningsPeriodData(
    val entries: List<PayoutHistoryItem>,
    val earningsCfa: Long?,
    val completedTrips: Int?,
    val dayDeltaCfa: Long?,
)

internal fun riderEarningsPeriod(
    period: RiderEarningsPeriod,
    history: List<PayoutHistoryItem>,
    missions: List<RiderMission>,
    missionListKnown: Boolean,
    now: Instant,
): RiderEarningsPeriodData {
    val today = Instant.parse("${now.lomeDay()}T00:00:00Z")
    val start = when (period) {
        RiderEarningsPeriod.Today -> today
        RiderEarningsPeriod.Week -> {
            // The Unix epoch began on Thursday, three days after Monday.
            val daysFromMonday = (today.epochSeconds / SecondsPerDay + 3L).mod(7L)
            today - daysFromMonday.days
        }
        RiderEarningsPeriod.Month -> Instant.parse("${now.lomeDay().substringBeforeLast('-')}-01T00:00:00Z")
    }
    val range = start..now
    val ledger = history.recordedPayEntries().distinctBy { it.id }.map { item ->
        DatedLedgerEntry(item, parseRiderHistoryInstant(item.createdAt))
    }
    val earnings = ledger.earningsCfaIn(range)
    val dayDelta = if (period == RiderEarningsPeriod.Today && earnings != null) {
        ledger.earningsCfaIn((today - 1.days)..(today - 1.nanoseconds))?.let { yesterday -> earnings - yesterday }
    } else null

    return RiderEarningsPeriodData(
        entries = ledger.filter { it.recordedAt?.let(range::contains) == true }
            .sortedByDescending { it.recordedAt }
            .map { it.item },
        earningsCfa = earnings,
        completedTrips = if (missionListKnown) {
            missions.historyEntries().count { it.completedAt?.let(range::contains) == true }
        } else null,
        dayDeltaCfa = dayDelta,
    )
}

private data class DatedLedgerEntry(val item: PayoutHistoryItem, val recordedAt: Instant?)

private fun List<DatedLedgerEntry>.earningsCfaIn(range: ClosedRange<Instant>): Long? {
    var total = 0L
    for ((item, recordedAt) in this) {
        if (!item.isRecordedEarning()) continue
        // Without a posting time an earnings entry cannot be assigned to any period.
        if (recordedAt == null) return null
        if (recordedAt !in range) continue
        if (item.direction != "Credit" && item.direction != "Debit") return null
        total += item.recordedPayImpactCfa?.toLong() ?: return null
    }
    return total
}

internal fun PayoutHistoryItem.isRecordedEarning(): Boolean =
    status == PayoutEntryStatus.AVAILABLE || status == PayoutEntryStatus.CORRECTED

internal fun List<PayoutHistoryItem>.recordedPayEntries(): List<PayoutHistoryItem> =
    filter { it.status != PayoutEntryStatus.NOT_APPLICABLE }

internal fun PayoutSummary.showsIndependentEarnings(history: List<PayoutHistoryItem>): Boolean =
    payable || (earnedTotalCfa ?: 0) > 0 || (settledMissionCount ?: 0) > 0 || availableCfa > 0 || onHoldCfa > 0 ||
        history.any { it.isRecordedEarning() || it.status == PayoutEntryStatus.ON_HOLD }

private const val SecondsPerDay = 86_400L
