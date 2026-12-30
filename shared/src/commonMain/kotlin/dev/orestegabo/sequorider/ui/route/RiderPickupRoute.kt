package dev.orestegabo.sequorider.ui.route

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.orestegabo.sequorider.feature.settings.RiderSettingsIcons
import dev.orestegabo.sequorider.feature.settings.RiderText
import dev.orestegabo.sequorider.feature.settings.appText
import dev.orestegabo.sequorider.feature.settings.missionPlaceText
import dev.orestegabo.sequorider.model.RiderMission
import dev.orestegabo.sequorider.model.RiderSection
import dev.orestegabo.sequorider.ui.chrome.navigationIcon
import dev.orestegabo.sequorider.ui.missions.MissionActionButton
import dev.orestegabo.sequorider.ui.missions.MissionCardSurface
import dev.orestegabo.sequorider.ui.missions.RiderMissionIcons
import dev.orestegabo.sequorider.ui.missions.missionAccent
import org.jetbrains.compose.resources.painterResource
import sequorider.shared.generated.resources.Res
import sequorider.shared.generated.resources.rider_empty_route

@Composable
internal fun EmptyRouteCard(onGoToMissions: (() -> Unit)?) {
    MissionCardSurface(
        modifier = Modifier.padding(vertical = 12.dp),
        shadow = true,
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 25.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Image(
                painterResource(Res.drawable.rider_empty_route),
                contentDescription = null,
                modifier = Modifier.widthIn(max = 244.dp).fillMaxWidth().height(192.dp),
            )
            Text(
                appText(RiderText.RouteEmptyTitle),
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center,
            )
            Text(
                appText(RiderText.RouteEmptyDetail),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            if (onGoToMissions != null) {
                MissionActionButton(
                    RiderText.RouteGoToMissions,
                    onClick = onGoToMissions,
                    modifier = Modifier.padding(top = 6.dp),
                    icon = RiderSection.Missions.navigationIcon(),
                )
            }
        }
    }
}

@Composable
internal fun PickupRouteHeader(
    mission: RiderMission,
    compact: Boolean,
    onRefresh: (() -> Unit)?,
    canRefresh: Boolean,
) {
    val colors = MaterialTheme.colorScheme
    val accent = missionAccent()
    val operatorPickup = mission.operatorPickupRequired
    if (compact) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(mission.displayReference, style = MaterialTheme.typography.titleLarge)
            Row(
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(11.dp).background(accent.copy(alpha = 0.22f), CircleShape), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(6.dp).background(accent, CircleShape))
                }
                val name = missionPlaceText(mission.pickupName)
                val label = appText(RiderText.RoutePickupStage)
                Text(
                    if (name.isBlank()) label else "$label · $name",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                )
            }
        }
    } else {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val compactWidth = maxWidth < (if (operatorPickup) 215.dp else 292.dp) * LocalDensity.current.fontScale
            val summary: @Composable () -> Unit = {
                if (operatorPickup) {
                    Surface(shape = RoundedCornerShape(6.dp), color = colors.surfaceContainerHigh) {
                        Text(
                            mission.displayReference,
                            Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                } else {
                    Text(mission.displayReference, style = MaterialTheme.typography.titleMedium)
                    Surface(
                        shape = CircleShape,
                        color = colors.tertiaryContainer,
                        contentColor = colors.onTertiaryContainer,
                    ) {
                        Text(
                            appText(RiderText.RoutePickupActive),
                            Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                if (compactWidth) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) { summary() }
                } else {
                    Row(
                        Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) { summary() }
                }
                if (onRefresh != null) {
                    if (compactWidth) {
                        IconButton(onClick = onRefresh, enabled = canRefresh) {
                            Icon(RiderSettingsIcons.Refresh, appText(RiderText.Refresh), tint = if (canRefresh) accent else colors.onSurfaceVariant)
                        }
                    } else {
                        TextButton(
                            onClick = onRefresh,
                            enabled = canRefresh,
                            colors = ButtonDefaults.textButtonColors(contentColor = accent),
                            contentPadding = PaddingValues(horizontal = 7.dp),
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(RiderSettingsIcons.Refresh, null, Modifier.size(19.dp))
                                Text(appText(RiderText.Refresh))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun PickupRouteOverview(mission: RiderMission, enabled: Boolean, offline: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    val accent = missionAccent()
    val name = missionPlaceText(mission.pickupName).ifBlank { appText(RiderText.RoutePlaceUnavailable) }
    val address = mission.currentStop?.address?.trim()
        ?.takeIf { !mission.courierId.isNullOrBlank() && it.isNotBlank() && it != name }
        ?: missionPlaceText(mission.pickupArea).takeUnless { it.isBlank() || it == name }
    if (mission.operatorPickupRequired) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(11.dp),
            color = colors.surfaceContainerLow,
        ) {
            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier.size(36.dp).background(colors.primaryContainer, RoundedCornerShape(9.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(RiderSection.ActiveRoute.navigationIcon(), null, Modifier.size(23.dp), tint = accent)
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            appText(RiderText.NextPickup),
                            Modifier.semantics { heading() },
                            style = MaterialTheme.typography.titleSmall,
                            color = accent,
                        )
                        Text(name, style = MaterialTheme.typography.titleMedium)
                        if (address != null) {
                            Text(address, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                        }
                    }
                }
                PickupProgress(accent, fullTrack = true)
            }
        }
        RiderStopActions(mission, RiderMissionStep.Pickup, enabled, outlined = true, offline = offline)
        return
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(13.dp),
        color = colors.surfaceContainerLow,
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.7f)),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Surface(shape = CircleShape, color = colors.primaryContainer, contentColor = colors.onPrimaryContainer) {
                Text(
                    appText(RiderText.NextPickup).uppercase(),
                    Modifier.padding(horizontal = 7.dp, vertical = 3.dp).semantics { heading() },
                    style = MaterialTheme.typography.labelMedium,
                )
            }
            Text(name, style = MaterialTheme.typography.titleLarge)
            if (address != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.Top) {
                    Icon(RiderMissionIcons.Pin, null, Modifier.size(17.dp), tint = colors.onSurfaceVariant)
                    Text(address, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                }
            }
            PickupProgress(accent = accent)
            RiderStopActions(mission, RiderMissionStep.Pickup, enabled, outlined = true, offline = offline)
        }
    }
}

@Composable
private fun PickupProgress(accent: Color, fullTrack: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    val activeTrack = if (fullTrack) colors.secondary else accent
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Canvas(Modifier.fillMaxWidth().height(20.dp).clearAndSetSemantics {}) {
            val start = Offset(size.width * 0.25f, center.y)
            val end = Offset(size.width * 0.75f, center.y)
            val railStart = if (fullTrack) Offset(3.dp.toPx(), center.y) else start
            val railEnd = if (fullTrack) Offset(size.width - 3.dp.toPx(), center.y) else end
            val trackWidth = if (fullTrack) 5.dp else 3.dp
            drawLine(colors.outlineVariant, railStart, railEnd, strokeWidth = trackWidth.toPx(), cap = StrokeCap.Round)
            drawLine(activeTrack, railStart, center, strokeWidth = trackWidth.toPx(), cap = StrokeCap.Round)
            if (fullTrack) {
                drawCircle(colors.surfaceContainerLow, 10.dp.toPx(), start)
                drawCircle(activeTrack, 7.dp.toPx(), start, style = Stroke(width = 2.dp.toPx()))
                drawCircle(activeTrack, 3.dp.toPx(), start)
                drawCircle(colors.surfaceContainerLow, 9.dp.toPx(), end)
                drawCircle(colors.outlineVariant, 6.dp.toPx(), end)
                drawCircle(colors.onSurfaceVariant.copy(alpha = 0.5f), 2.dp.toPx(), end)
            } else {
                drawCircle(colors.outlineVariant, 5.dp.toPx(), end)
                drawCircle(accent, 8.dp.toPx(), start)
                drawCircle(colors.surfaceContainerLow, 3.dp.toPx(), start)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                if (fullTrack) appText(RiderText.RoutePickupStage) else "1. ${appText(RiderText.RoutePickupStage)}",
                Modifier.weight(1f),
                textAlign = TextAlign.Center,
                color = accent,
                style = MaterialTheme.typography.labelMedium,
            )
            Text(
                if (fullTrack) appText(RiderText.RouteDeliveryStage) else "2. ${appText(RiderText.RouteDeliveryStage)}",
                Modifier.weight(1f),
                textAlign = TextAlign.Center,
                color = colors.onSurfaceVariant,
                style = MaterialTheme.typography.labelMedium,
            )
        }
    }
}

@Composable
internal fun PickupDetailsToggle(expanded: Boolean, onToggle: () -> Unit, outlined: Boolean = false) {
    val label = appText(if (expanded) RiderText.RouteHideDetails else RiderText.RouteShowDetails)
    if (outlined) {
        OutlinedButton(
            onClick = onToggle,
            modifier = Modifier.fillMaxWidth().heightIn(min = 45.dp),
            shape = RoundedCornerShape(13.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = missionAccent(),
            ),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(label, style = MaterialTheme.typography.titleSmall)
                Icon(
                    RiderSettingsIcons.Chevron,
                    contentDescription = null,
                    modifier = Modifier.rotate(if (expanded) -90f else 90f).size(18.dp),
                )
            }
        }
        return
    }
    TextButton(onClick = onToggle, modifier = Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                label,
                Modifier.weight(1f),
                color = missionAccent(),
                style = MaterialTheme.typography.titleMedium,
            )
            Icon(
                RiderSettingsIcons.Chevron,
                contentDescription = null,
                modifier = Modifier.rotate(if (expanded) -90f else 90f).size(20.dp),
                tint = missionAccent(),
            )
        }
    }
}
