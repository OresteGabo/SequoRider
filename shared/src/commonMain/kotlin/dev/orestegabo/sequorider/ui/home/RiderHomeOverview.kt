package dev.orestegabo.sequorider.ui.home

import dev.orestegabo.sequorider.model.MissionStatus
import dev.orestegabo.sequorider.model.PayoutEntryStatus
import dev.orestegabo.sequorider.model.PayoutHistoryItem
import dev.orestegabo.sequorider.model.PayoutSummary
import dev.orestegabo.sequorider.model.RiderMission
import dev.orestegabo.sequorider.platform.parseRiderHistoryInstant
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
    // All Sequo Rider activity is grouped by the Lomé calendar day (UTC+0).
    val dayStart = Instant.fromEpochSeconds(now.epochSeconds - now.epochSeconds.mod(86_400L))
    val completed = if (missionListKnown) {
        missions.filter { it.status in completedHomeStatuses }.distinctBy { it.id }
    } else {
        emptyList()
    }
    val earnings = if (payoutSummary == null) null else payoutHistory.mapNotNull { item ->
        if (item.status != PayoutEntryStatus.AVAILABLE && item.status != PayoutEntryStatus.CORRECTED) return@mapNotNull null
        val recordedAt = parseRiderHistoryInstant(item.createdAt) ?: return@mapNotNull null
        if (recordedAt in dayStart..now) item.recordedPayImpactCfa?.toLong() else null
    }.takeIf { payoutSummary.payable || it.isNotEmpty() }?.sum()

    val latestMission = completed.maxByOrNull { it.homeCompletedAt() ?: Instant.DISTANT_PAST }
    val latestActivity = latestMission?.let { mission ->
        val payEntries = payoutHistory.filter {
            it.missionId == mission.id && it.account == "CourierPayable" && it.status == PayoutEntryStatus.AVAILABLE &&
                it.direction == "Credit"
        }
        val recordedPay = payEntries.takeIf { it.isNotEmpty() }
            ?.sumOf { it.payableAmountCfa.toLong() }
            ?.takeIf { it in 1..Int.MAX_VALUE.toLong() }?.toInt()
        RiderHomeActivity(mission, recordedPay)
    }
    return RiderHomeOverview(
        metrics = RiderHomeMetrics(
            earningsCfa = earnings,
            completedMissions = completed.count { it.homeCompletedAt()?.let { at -> at in dayStart..now } == true }
                .takeIf { missionListKnown },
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

private val completedHomeStatuses = setOf(
    MissionStatus.DELIVERED_TO_CUSTOMER,
    MissionStatus.DEPOSITED_AT_RELAY,
    MissionStatus.RELEASED_BY_RELAY,
    MissionStatus.HANDED_TO_SEQUO,
)
