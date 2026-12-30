package dev.orestegabo.sequorider.ui.home

import dev.orestegabo.sequorider.model.MissionStatus
import dev.orestegabo.sequorider.model.PayoutHistoryItem
import dev.orestegabo.sequorider.model.PayoutSummary
import dev.orestegabo.sequorider.model.RiderMission
import dev.orestegabo.sequorider.platform.parseRiderHistoryInstant
import dev.orestegabo.sequorider.ui.history.historyEarningsByMission
import dev.orestegabo.sequorider.ui.history.historyEntries
import dev.orestegabo.sequorider.ui.payout.RiderEarningsPeriod
import dev.orestegabo.sequorider.ui.payout.riderEarningsPeriod
import dev.orestegabo.sequorider.ui.payout.showsIndependentEarnings
import kotlin.time.Instant

internal data class RiderHomeOverview(
    val metrics: RiderHomeMetrics,
    val latestActivity: RiderHomeActivity?,
)

internal fun riderHomeOverview(
    missions: List<RiderMission>,
    missionListKnown: Boolean,
    payoutSummary: PayoutSummary?,
    payoutHistory: List<PayoutHistoryItem>,
    now: Instant,
): RiderHomeOverview {
    val today = riderEarningsPeriod(RiderEarningsPeriod.Today, payoutHistory, missions, missionListKnown, now)
    val showEarnings = payoutSummary?.showsIndependentEarnings(payoutHistory) == true
    val latestActivity = if (missionListKnown) {
        missions.historyEntries().firstOrNull { it.completedAt?.let { time -> time <= now } == true }
            ?.let { entry ->
                missions.firstOrNull { it.id == entry.id }?.let { mission ->
                    val recordedPay = if (showEarnings) payoutHistory.historyEarningsByMission(now)[entry.id] else null
                    RiderHomeActivity(mission, recordedPay)
                }
            }
    } else null
    return RiderHomeOverview(
        metrics = RiderHomeMetrics(
            earningsCfa = today.earningsCfa.takeIf { showEarnings },
            completedMissions = today.completedTrips,
        ),
        latestActivity = latestActivity,
    )
}

internal fun RiderMission.homeCompletedAt(): Instant? = parseRiderHistoryInstant(when (status) {
    MissionStatus.DELIVERED_TO_CUSTOMER -> deliveredAt
    MissionStatus.DEPOSITED_AT_RELAY, MissionStatus.RELEASED_BY_RELAY -> relayDepositedAt
    MissionStatus.HANDED_TO_SEQUO -> updatedAt
    else -> null
})
