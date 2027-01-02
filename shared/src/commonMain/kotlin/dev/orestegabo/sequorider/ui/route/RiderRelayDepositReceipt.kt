package dev.orestegabo.sequorider.ui.route

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.orestegabo.sequo.design.SequoDesign
import dev.orestegabo.sequorider.feature.settings.LocalAppLanguage
import dev.orestegabo.sequorider.feature.settings.RiderSettingsIcons
import dev.orestegabo.sequorider.feature.settings.RiderText
import dev.orestegabo.sequorider.feature.settings.appText
import dev.orestegabo.sequorider.feature.settings.missionPlaceText
import dev.orestegabo.sequorider.model.MissionStatus
import dev.orestegabo.sequorider.model.RiderMission
import dev.orestegabo.sequorider.model.RiderSection
import dev.orestegabo.sequorider.platform.formatRiderHistoryTime
import dev.orestegabo.sequorider.platform.parseRiderHistoryInstant
import dev.orestegabo.sequorider.ui.chrome.navigationIcon
import dev.orestegabo.sequorider.ui.components.RiderCard
import dev.orestegabo.sequorider.ui.components.RiderKeyValueRow
import dev.orestegabo.sequorider.ui.missions.RiderMissionIcons

@Composable
internal fun RelayReceiptBanner(reference: String) {
    val colors = MaterialTheme.colorScheme
    val referenceChip: @Composable () -> Unit = {
        Surface(shape = RoundedCornerShape(5.dp), color = colors.surfaceContainerLow,
            border = BorderStroke(1.dp, colors.outlineVariant)) {
            Text("${appText(RiderText.RelayMissionLabel).uppercase()} · $reference",
                Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                style = MaterialTheme.typography.labelMedium, color = colors.primary)
        }
    }
    val statusChip: @Composable () -> Unit = {
        Surface(shape = RoundedCornerShape(5.dp), color = colors.primaryContainer, contentColor = colors.onPrimaryContainer) {
            Row(Modifier.padding(horizontal = 8.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Icon(RiderMissionIcons.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                Text(appText(RiderText.RelayDepositConfirmed).uppercase(), style = MaterialTheme.typography.labelMedium)
            }
        }
    }
    Surface(color = colors.primaryContainer.copy(alpha = 0.52f)) {
        Column(Modifier.drawBehind {
            drawRect(colors.primary.copy(alpha = 0.75f), size = Size(3.dp.toPx(), size.height))
        }) {
            BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = SequoDesign.ScreenGutter, vertical = 11.dp)) {
                if (maxWidth < 307.dp * LocalDensity.current.fontScale) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        referenceChip()
                        statusChip()
                    }
                } else {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) { referenceChip() }
                        statusChip()
                    }
                }
            }
            HorizontalDivider(color = colors.primary.copy(alpha = 0.18f))
        }
    }
}

@Composable
internal fun RelayDepositReceiptCard(
    mission: RiderMission,
    detailsOpen: Boolean,
    onToggleDetails: () -> Unit,
    details: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val relayName = mission.dropoffStop.title.trim().takeIf { it.isNotBlank() && it != mission.destinationType.name }
    val relayAddress = mission.relayDepositReceipt?.address ?: mission.dropoffStop.area.trim().takeIf(String::isNotBlank)
    val recordedAt = parseRiderHistoryInstant(mission.relayDepositedAt)
        ?.let { formatRiderHistoryTime(it, LocalAppLanguage.current) }
    RiderCard(elevation = 2.dp) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 13.dp),
            verticalArrangement = Arrangement.spacedBy(11.dp)) {
            Column(Modifier.fillMaxWidth().padding(vertical = 3.dp).semantics { liveRegion = LiveRegionMode.Polite },
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                RelayReceiptSuccessMark(Modifier.padding(bottom = 3.dp))
                Text(appText(RiderText.RelayDepositRecorded), Modifier.semantics { heading() },
                    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                    color = colors.primary, textAlign = TextAlign.Center)
                if (recordedAt != null) {
                    Text(appText(RiderText.RelayDepositRecordedAt).replace("{timestamp}", recordedAt),
                        style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant, textAlign = TextAlign.Center)
                }
            }
            HorizontalDivider()
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Surface(shape = RoundedCornerShape(5.dp), color = colors.surfaceContainerLow) {
                    Text(appText(RiderText.RelayReceiptDestination).uppercase(),
                        Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                }
                Text(relayName?.let { missionPlaceText(it) } ?: appText(RiderText.RelayPoint),
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                if (relayAddress != null) {
                    Text(missionPlaceText(relayAddress), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                }
            }
            RelayReceiptProgress()
            val parcelReference = mission.relayParcelReference
            val lockerCode = mission.relayDepositReceipt?.lockerCode
            if (parcelReference != null || lockerCode != null) {
                Surface(shape = RoundedCornerShape(9.dp), color = colors.surfaceContainerLow) {
                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        if (parcelReference != null) RiderKeyValueRow(appText(RiderText.PickupPackageReference), parcelReference)
                        if (lockerCode != null) RiderKeyValueRow(appText(RiderText.RelayReceiptLocker), lockerCode)
                    }
                }
            }
            Surface(shape = RoundedCornerShape(9.dp), color = colors.primaryContainer.copy(alpha = 0.52f),
                border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.20f))) {
                Row(Modifier.fillMaxWidth().padding(11.dp), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    Icon(RiderSection.Missions.navigationIcon(), contentDescription = null,
                        modifier = Modifier.size(16.dp), tint = colors.primary)
                    Text(appText(if (mission.status == MissionStatus.RELEASED_BY_RELAY) RiderText.RelayReceiptReleased else RiderText.RelayReceiptCustody),
                        style = MaterialTheme.typography.bodyMedium, color = colors.onSurface)
                }
            }
            Surface(onClick = onToggleDetails, shape = RoundedCornerShape(9.dp),
                border = BorderStroke(1.dp, colors.outlineVariant), color = colors.surface) {
                Row(Modifier.fillMaxWidth().heightIn(min = 44.dp).padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(appText(if (detailsOpen) RiderText.RouteHideDetails else RiderText.RelayReceiptShowMission),
                        Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                    Icon(RiderSettingsIcons.Chevron, contentDescription = null,
                        modifier = Modifier.size(19.dp).rotate(if (detailsOpen) 90f else 0f), tint = colors.onSurfaceVariant)
                }
            }
            if (detailsOpen) details()
        }
    }
}

@Composable
private fun RelayReceiptSuccessMark(modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Box(modifier.size(81.dp)) {
        Surface(Modifier.size(73.dp).align(Alignment.TopStart), shape = CircleShape, color = colors.primary,
            border = BorderStroke(3.dp, colors.surface), shadowElevation = 4.dp) {
            Box(contentAlignment = Alignment.Center) {
                Canvas(Modifier.size(33.dp)) {
                    val start = Offset(size.width * 0.12f, size.height * 0.49f)
                    val elbow = Offset(size.width * 0.40f, size.height * 0.76f)
                    val end = Offset(size.width * 0.90f, size.height * 0.24f)
                    drawLine(colors.onPrimary, start, elbow, 4.dp.toPx(), StrokeCap.Round)
                    drawLine(colors.onPrimary, elbow, end, 4.dp.toPx(), StrokeCap.Round)
                }
            }
        }
        Surface(Modifier.size(35.dp).align(Alignment.BottomEnd), shape = RoundedCornerShape(9.dp),
            color = colors.primaryContainer, border = BorderStroke(2.dp, colors.surface)) {
            Box(contentAlignment = Alignment.Center) {
                Icon(RiderSection.Missions.navigationIcon(), contentDescription = null,
                    modifier = Modifier.size(25.dp), tint = colors.primary)
            }
        }
    }
}

@Composable
private fun RelayReceiptProgress() {
    val colors = MaterialTheme.colorScheme
    val mark: @Composable (RiderText) -> Unit = { label ->
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(RiderMissionIcons.Check, contentDescription = null, modifier = Modifier.size(17.dp), tint = colors.primary)
            Text(appText(label), style = MaterialTheme.typography.labelLarge, color = colors.primary)
        }
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth < 260.dp * LocalDensity.current.fontScale) {
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                mark(RiderText.RelayReceiptCollected)
                mark(RiderText.RelayReceiptDeposited)
            }
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                mark(RiderText.RelayReceiptCollected)
                Box(Modifier.weight(1f).height(4.dp).background(colors.primary, CircleShape))
                mark(RiderText.RelayReceiptDeposited)
            }
        }
    }
}

@Composable
internal fun RelayReceiptRefresh(onRefresh: () -> Unit, enabled: Boolean) {
    TextButton(onClick = onRefresh, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(RiderSettingsIcons.Refresh, contentDescription = null, modifier = Modifier.size(17.dp))
            Text(appText(RiderText.RelayReceiptRefresh), textAlign = TextAlign.Center)
        }
    }
}
