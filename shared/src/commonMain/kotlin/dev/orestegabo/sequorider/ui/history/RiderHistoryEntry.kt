package dev.orestegabo.sequorider.ui.history

import dev.orestegabo.sequorider.feature.settings.RiderText
import dev.orestegabo.sequorider.model.MissionDestinationType
import dev.orestegabo.sequorider.model.MissionStatus
import dev.orestegabo.sequorider.model.RiderMission
import dev.orestegabo.sequorider.model.isInProgress
import dev.orestegabo.sequorider.platform.parseRiderHistoryInstant
import kotlin.time.Instant

internal enum class RiderHistoryOutcome(val label: RiderText) {
    HomeDelivery(RiderText.Delivered),
    RelayHandoff(RiderText.HistoryHandedToRelay),
    SequoReceipt(RiderText.ConsolidationReceived),
    Cancelled(RiderText.StatusCancelled),
}

internal data class RiderHistoryEntry(
    val id: String,
    val reference: String?,
    val routeType: RiderText,
    val outcome: RiderHistoryOutcome,
    val time: Instant?,
    val timeLabel: RiderText,
)

internal fun List<RiderMission>.historyEntries(): List<RiderHistoryEntry> =
    mapNotNull(RiderMission::historyEntry).sortedByDescending { it.time }

private fun RiderMission.historyEntry(): RiderHistoryEntry? {
    if (isInProgress()) return null
    val outcome = when (status) {
        MissionStatus.DELIVERED_TO_CUSTOMER -> RiderHistoryOutcome.HomeDelivery
        MissionStatus.DEPOSITED_AT_RELAY, MissionStatus.RELEASED_BY_RELAY -> RiderHistoryOutcome.RelayHandoff
        MissionStatus.HANDED_TO_SEQUO -> RiderHistoryOutcome.SequoReceipt
        MissionStatus.CANCELLED -> RiderHistoryOutcome.Cancelled
        else -> return null
    }
    val routeType = when (destinationType) {
        MissionDestinationType.CUSTOMER_ADDRESS -> RiderText.HomeDelivery
        MissionDestinationType.RELAY_POINT -> RiderText.HistoryRelayDelivery
        MissionDestinationType.SEQUO_CONSOLIDATION -> RiderText.HistorySequoConsolidation
    }
    val outcomeTime = parseRiderHistoryInstant(when (outcome) {
        RiderHistoryOutcome.HomeDelivery -> deliveredAt
        RiderHistoryOutcome.RelayHandoff -> relayDepositedAt
        RiderHistoryOutcome.SequoReceipt, RiderHistoryOutcome.Cancelled -> updatedAt
    })
    val lastUpdated = if (outcomeTime == null) parseRiderHistoryInstant(updatedAt) else null
    val created = if (outcomeTime == null && lastUpdated == null) parseRiderHistoryInstant(createdAt) else null
    val timeLabel = when {
        outcomeTime != null && outcome == RiderHistoryOutcome.Cancelled -> RiderText.HistoryCancelledAt
        outcomeTime != null -> RiderText.CompletionTime
        lastUpdated != null -> RiderText.UpdatedAt
        else -> RiderText.CreatedAt
    }
    return RiderHistoryEntry(
        id = id,
        reference = publicReference?.trim()?.takeIf(String::isNotBlank) ?: code.trim().takeIf(String::isNotBlank),
        routeType = routeType,
        outcome = outcome,
        time = outcomeTime ?: lastUpdated ?: created,
        timeLabel = timeLabel,
    )
}
