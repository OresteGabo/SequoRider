package dev.orestegabo.sequorider.ui.history

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.orestegabo.sequorider.ui.components.RiderActionButton
import dev.orestegabo.sequo.design.SequoDesign
import dev.orestegabo.sequorider.ui.components.RiderPanelShape
import dev.orestegabo.sequorider.ui.components.RiderOutlineButton
import dev.orestegabo.sequorider.ui.components.RiderCard
import dev.orestegabo.sequorider.feature.settings.RiderSettingsIcons
import dev.orestegabo.sequorider.feature.settings.RiderText
import dev.orestegabo.sequorider.feature.settings.appText
import dev.orestegabo.sequorider.feature.settings.missionPlaceText
import dev.orestegabo.sequorider.platform.rememberRiderRouteExternalActions
import dev.orestegabo.sequorider.ui.missions.RiderMissionIcons
import kotlin.time.Instant

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HistoryDetailsSheet(
    entry: RiderHistoryEntry,
    details: RiderHistoryDetailsState,
    earnings: Long?,
    earningsLoading: Boolean,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
    onSupport: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val reference = (details as? RiderHistoryDetailsState.Ready)?.trip?.reference ?: entry.reference
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.background,
        contentColor = colors.onBackground,
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().heightIn(max = maxHeight)) {
                HistoryDetailsHeader(reference, onDismiss)
                HorizontalDivider(color = colors.outlineVariant)
                Column(
                    Modifier.weight(1f, fill = false).fillMaxWidth().verticalScroll(rememberScrollState())
                        .padding(horizontal = SequoDesign.ScreenGutter, vertical = 13.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    when (details) {
                        RiderHistoryDetailsState.Loading -> HistoryDetailsMessage(
                            message = historyText("Loading trip details…", "Chargement des détails de la course…"),
                            loading = true,
                        )
                        RiderHistoryDetailsState.Unavailable -> HistoryDetailsMessage(
                            message = historyText("Trip details are unavailable right now.", "Les détails de la course sont temporairement indisponibles."),
                            onRetry = onRetry,
                        )
                        RiderHistoryDetailsState.Denied -> HistoryDetailsMessage(
                            message = historyText("These trip details are no longer available to this account.", "Les détails de cette course ne sont plus accessibles à ce compte."),
                        )
                        is RiderHistoryDetailsState.Ready -> {
                            HistoryDetailsOutcome(details.trip)
                            HistoryDetailsEarnings(earnings, earningsLoading)
                            HistoryDetailsRoute(details)
                            HistoryDetailsParcels(details.trip.packageCount, handoffRecorded = details.proofRecorded == true)
                        }
                    }
                }
                HorizontalDivider(color = colors.outlineVariant)
                HistoryDetailsFooter(onDismiss, onSupport)
            }
        }
    }
}

@Composable
private fun HistoryDetailsHeader(reference: String?, onDismiss: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val external = rememberRiderRouteExternalActions()
    var copied by remember(reference) { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(start = SequoDesign.ScreenGutter, end = 12.dp, bottom = 10.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                historyText("Trip details", "Détails de la course"),
                modifier = Modifier.weight(1f).semantics { heading() },
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            IconButton(onClick = onDismiss) {
                Icon(RiderSettingsIcons.Close, historyText("Close details", "Fermer les détails"))
            }
        }
        if (reference != null) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    reference,
                    modifier = Modifier.weight(1f, fill = false),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurfaceVariant,
                )
                IconButton(onClick = {
                    external.copyLocation(reference)
                    copied = true
                }) {
                    Icon(RiderMissionIcons.Copy, appText(RiderText.CopyMissionReference), Modifier.size(19.dp), tint = colors.primary)
                }
            }
            if (copied) {
                Text(
                    appText(RiderText.MissionReferenceCopied),
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    color = colors.primary,
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HistoryDetailsOutcome(trip: RiderHistoryEntry) {
    FlowRow(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        HistoryOutcomeBadge(trip.outcome)
        HistoryServiceBadge(trip)
        if (trip.routeType != RiderText.HistoryRelayDelivery) {
            Text(
                appText(trip.routeType),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun HistoryDetailsRoute(details: RiderHistoryDetailsState.Ready) {
    val trip = details.trip
    val pickupName = trip.pickupName?.let { missionPlaceText(it) }
    val pickupArea = trip.pickupArea?.let { missionPlaceText(it) }
    val relay = trip.relayName?.let { missionPlaceText(it) }
    val destinationArea = trip.dropoffArea?.let { missionPlaceText(it) }
    val hasPickup = pickupName != null || pickupArea != null || details.pickupAt != null
    val hasDestination = relay != null || destinationArea != null
    val completedAt = when (trip.outcome) {
        RiderHistoryOutcome.HomeDelivery, RiderHistoryOutcome.RelayHandoff -> trip.completedAt
        RiderHistoryOutcome.SequoReceipt, RiderHistoryOutcome.Cancelled -> null
    }
    val outcomeTime = completedAt ?: trip.time
    val timeLabel = when {
        completedAt != null -> RiderText.CompletionTime
        trip.timeLabel == RiderText.CreatedAt -> trip.timeLabel
        else -> RiderText.UpdatedAt
    }
    val duration = details.tripDurationMinutes?.takeIf { it >= 0 }
    if (!hasPickup && !hasDestination && outcomeTime == null && duration == null) return
    HistoryDetailsPanel(historyText("Route and timing", "Trajet et horaires")) {
        if (hasPickup) {
            HistoryDetailsRow(
                icon = RiderMissionIcons.Store,
                title = historyText("Pickup", "Collecte"),
                description = listOfNotNull(pickupName, pickupArea).distinct().joinToString(" · ").takeIf(String::isNotBlank),
                timestamp = details.pickupAt?.let { historyDetailsTimestamp(it) },
            )
        }
        if (hasDestination) {
            if (hasPickup) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            HistoryDetailsRow(
                icon = RiderMissionIcons.Pin,
                title = if (relay != null) appText(RiderText.RelayPoint) else historyText("Destination area", "Zone de destination"),
                description = listOfNotNull(relay, destinationArea).distinct().joinToString(" · "),
            )
        }
        if (outcomeTime != null) {
            HistoryDetailsRow(
                icon = RiderMissionIcons.Clock,
                title = appText(timeLabel),
                description = historyDetailsTimestamp(outcomeTime),
            )
        }
        if (duration != null) {
            HistoryDetailsRow(
                icon = RiderMissionIcons.Clock,
                title = historyText("Pickup to completion", "De la collecte à la fin de course"),
                description = "$duration min",
            )
        }
    }
}

@Composable
private fun HistoryDetailsParcels(count: Int?, handoffRecorded: Boolean) {
    if (count == null && !handoffRecorded) return
    HistoryDetailsPanel(historyText("Parcels", "Colis")) {
        if (count != null) {
            Text(
                if (count == 1) appText(RiderText.PickupExpectedOne)
                else appText(RiderText.PickupExpectedMany).replace("{count}", count.toString()),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        if (handoffRecorded) {
            HistoryDetailsRow(RiderMissionIcons.Check, historyText("Handoff recorded", "Remise enregistrée"))
        }
    }
}

@Composable
private fun HistoryDetailsEarnings(earnings: Long?, loading: Boolean) {
    if (earnings == null && !loading) return
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RiderPanelShape,
        color = colors.primaryContainer.copy(alpha = 0.32f),
        contentColor = colors.onSurface,
        border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.25f)),
    ) {
        Column(Modifier.padding(SequoDesign.CardPadding), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                historyText("Recorded earnings", "Gains enregistrés"),
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            if (loading) {
                Text(
                    historyText("Loading recorded earnings…", "Chargement des gains enregistrés…"),
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    color = colors.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            } else if (earnings != null) {
                val sign = if (earnings > 0) "+" else ""
                Text(
                    "$sign${formatHistoryAmount(earnings)} CFA",
                    color = colors.primary,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun HistoryDetailsPanel(title: String, content: @Composable () -> Unit) {
    RiderCard {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, modifier = Modifier.semantics { heading() }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            content()
        }
    }
}

@Composable
private fun HistoryDetailsRow(icon: ImageVector, title: String, description: String? = null, timestamp: String? = null) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Surface(shape = CircleShape, color = colors.primaryContainer, contentColor = colors.onPrimaryContainer) {
            Box(Modifier.size(30.dp), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Medium)
            description?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant) }
            timestamp?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant) }
        }
    }
}

@Composable
private fun historyDetailsTimestamp(instant: Instant): String =
    "${historyDateLabel(instant.lomeDay())} · ${instant.toString().substringAfter('T').take(5)} UTC"

@Composable
private fun HistoryDetailsMessage(message: String, loading: Boolean = false, onRetry: (() -> Unit)? = null) {
    val colors = MaterialTheme.colorScheme
    RiderCard {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
                horizontalArrangement = Arrangement.spacedBy(9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (loading) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Icon(RiderMissionIcons.AlertCircle, contentDescription = null, modifier = Modifier.size(20.dp), tint = colors.onSurfaceVariant)
                }
                Text(message, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            }
            if (onRetry != null) TextButton(onClick = onRetry) { Text(appText(RiderText.Retry)) }
        }
    }
}

@Composable
private fun HistoryDetailsFooter(onDismiss: () -> Unit, onSupport: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surface) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = SequoDesign.ScreenGutter, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val padding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
            RiderOutlineButton(onClick = onSupport, modifier = Modifier.weight(1f), contentPadding = padding) {
                Icon(RiderSettingsIcons.Help, contentDescription = null, modifier = Modifier.padding(end = 4.dp).size(18.dp))
                Text(historyText("Need help?", "Besoin d’aide ?"), textAlign = TextAlign.Center)
            }
            RiderActionButton(onClick = onDismiss, modifier = Modifier.weight(1f), contentPadding = padding) {
                Text(historyText("Close", "Fermer"), textAlign = TextAlign.Center)
            }
        }
    }
}
