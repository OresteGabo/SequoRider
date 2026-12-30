package dev.orestegabo.sequorider.ui.history

import dev.orestegabo.sequorider.core.missions.matchesRouteScope
import dev.orestegabo.sequorider.feature.settings.RiderText
import dev.orestegabo.sequorider.model.MissionDestinationType
import dev.orestegabo.sequorider.model.MissionStatus
import dev.orestegabo.sequorider.model.PayoutHistoryItem
import dev.orestegabo.sequorider.model.RiderMission
import dev.orestegabo.sequorider.model.isInProgress
import dev.orestegabo.sequorider.platform.parseRiderHistoryInstant
import dev.orestegabo.sequorider.ui.payout.isRecordedEarning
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
    val deliveryOptionId: String?,
    val legacyService: String,
    val outcome: RiderHistoryOutcome,
    val time: Instant?,
    val timeLabel: RiderText,
    val completedAt: Instant?,
    val pickupName: String?,
    val pickupArea: String?,
    val dropoffArea: String?,
    val relayName: String?,
    val packageCount: Int?,
)

internal sealed interface RiderHistoryDetailsState {
    data object Loading : RiderHistoryDetailsState
    data object Unavailable : RiderHistoryDetailsState
    data object Denied : RiderHistoryDetailsState
    data class Ready(
        val trip: RiderHistoryEntry,
        val pickupAt: Instant?,
        val tripDurationMinutes: Long?,
        val proofRecorded: Boolean? = null,
    ) : RiderHistoryDetailsState
}

internal fun RiderMission.historyDetailsFor(summary: RiderMission): RiderHistoryDetailsState.Ready? {
    if (!matchesRouteScope(summary)) return null
    val trip = historyEntry() ?: return null
    val pickup = parseRiderHistoryInstant(pickupAt)
    val handoff = when (trip.outcome) {
        RiderHistoryOutcome.HomeDelivery -> parseRiderHistoryInstant(deliveredAt)
        RiderHistoryOutcome.RelayHandoff -> parseRiderHistoryInstant(relayDepositedAt)
        else -> null
    }
    val minutes = if (pickup != null && handoff != null && handoff > pickup) {
        (handoff - pickup).inWholeMinutes.takeIf { it > 0 }
    } else null
    return RiderHistoryDetailsState.Ready(trip, pickup, minutes, proofRecorded = true.takeIf { handoff != null })
}

internal fun List<RiderMission>.historyEntries(): List<RiderHistoryEntry> =
    mapNotNull(RiderMission::historyEntry).sortedByDescending { it.time }.distinctBy { it.id }

// Lomé is UTC+0. A calendar day here is independent of the handset's time zone.
internal fun Instant.lomeDay(): String = toString().substringBefore('T')

internal fun List<PayoutHistoryItem>.historyEarningsByMission(now: Instant): Map<String, Long> =
    distinctBy { it.id }
        // Adjustment entries point to an original ledger record, not a confirmed mission ID.
        .filter { it.account == "CourierPayable" && it.isRecordedEarning() && it.missionId.isNotBlank() }
        .groupBy { it.missionId }
        .mapNotNull { (missionId, entries) ->
            val posted = entries.filter { entry ->
                val postedAt = parseRiderHistoryInstant(entry.createdAt) ?: return@mapNotNull null
                postedAt <= now
            }
            if (posted.isEmpty()) return@mapNotNull null
            val total = posted.sumOf { entry ->
                entry.recordedPayImpactCfa?.toLong() ?: return@mapNotNull null
            }
            missionId to total
        }.toMap()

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
        reference = listOfNotNull(publicReference, code).firstNotNullOfOrNull { candidate ->
            candidate.trim().takeIf { it.isNotEmpty() && it != id && !internalUuid.matches(it) }
        },
        routeType = routeType,
        deliveryOptionId = deliveryOptionId,
        legacyService = serviceType.name,
        outcome = outcome,
        time = outcomeTime ?: lastUpdated ?: created,
        timeLabel = timeLabel,
        completedAt = outcomeTime.takeUnless { outcome == RiderHistoryOutcome.Cancelled },
        pickupName = pickupName.historyPlace(),
        pickupArea = pickupArea.historyPlace(),
        dropoffArea = dropoffArea.historyPlace(),
        relayName = if (destinationType == MissionDestinationType.RELAY_POINT && dropoffStop.destinationType == destinationType) {
            dropoffStop.title.historyPlace()?.takeUnless { it.equals(destinationType.name, ignoreCase = true) }
        } else null,
        packageCount = packageCount.takeIf { it > 0 },
    )
}

private val internalUuid = Regex("[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}", RegexOption.IGNORE_CASE)

private fun String.historyPlace(): String? = trim().takeIf { it.isNotBlank() && !internalUuid.matches(it) }
