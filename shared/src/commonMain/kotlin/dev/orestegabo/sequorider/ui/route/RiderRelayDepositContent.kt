package dev.orestegabo.sequorider.ui.route

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.orestegabo.sequorider.feature.settings.RiderSettingsIcons
import dev.orestegabo.sequorider.feature.settings.RiderText
import dev.orestegabo.sequorider.feature.settings.appText
import dev.orestegabo.sequorider.feature.settings.missionPlaceText
import dev.orestegabo.sequorider.model.RiderMission
import dev.orestegabo.sequorider.ui.chrome.riderClipboardIcon
import dev.orestegabo.sequorider.ui.missions.RiderMissionIcons
import dev.orestegabo.sequorider.ui.navigation.withLargerGuidanceText
import dev.orestegabo.sequorider.ui.missions.missionAccent

@Composable
internal fun RelayRouteHeader(reference: String, onRefresh: (() -> Unit)?, enabled: Boolean) {
    val colors = MaterialTheme.colorScheme
    val accent = missionAccent()
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val compact = maxWidth < 222.dp * LocalDensity.current.fontScale
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(Modifier.weight(1f, fill = false), shape = CircleShape, color = colors.surfaceContainerHigh) {
                Text(
                    "${appText(RiderText.RelayMissionLabel)} · $reference",
                    Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            if (onRefresh != null) {
                if (compact) {
                    IconButton(onClick = onRefresh, enabled = enabled) {
                        Icon(RiderSettingsIcons.Refresh, appText(RiderText.Refresh))
                    }
                } else {
                    OutlinedButton(
                        onClick = onRefresh,
                        enabled = enabled,
                        shape = RoundedCornerShape(9.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = accent),
                        contentPadding = PaddingValues(horizontal = 9.dp, vertical = 6.dp),
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(RiderSettingsIcons.Refresh, contentDescription = null, modifier = Modifier.size(19.dp))
                            Text(appText(RiderText.Refresh))
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun RelayRouteOverview(mission: RiderMission, largerGuidanceText: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    val stops = mission.currentStepPlace(RiderMissionStep.RelayDeposit).orEmpty().map { missionPlaceText(it) }
    val relayName = mission.dropoffStop.title.trim().takeIf { it.isNotBlank() && it != mission.destinationType.name }
        ?.let { missionPlaceText(it) } ?: appText(RiderText.RelayPoint)
    val address = mission.currentStop?.address?.trim()
        ?.takeIf { !mission.courierId.isNullOrBlank() && it.isNotBlank() && it != relayName }
        ?: stops.lastOrNull()?.takeUnless { it == relayName }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(11.dp),
        color = colors.surfaceContainerLow,
        border = BorderStroke(1.dp, colors.outlineVariant),
        shadowElevation = 2.dp,
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Surface(shape = CircleShape, color = colors.primaryContainer, contentColor = colors.onPrimaryContainer) {
                Text(
                    appText(RiderText.RelayDeposit).uppercase(),
                    Modifier.padding(horizontal = 8.dp, vertical = 4.dp).semantics { heading() },
                    style = MaterialTheme.typography.labelMedium,
                )
            }
            Text(relayName, style = MaterialTheme.typography.titleMedium.withLargerGuidanceText(largerGuidanceText),
                fontWeight = FontWeight.Bold)
            if (address != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Icon(RiderMissionIcons.Pin, null, Modifier.size(17.dp), tint = colors.onSurfaceVariant)
                    Text(
                        address,
                        style = MaterialTheme.typography.bodyMedium.withLargerGuidanceText(largerGuidanceText),
                        color = colors.onSurfaceVariant,
                    )
                }
            }
            RelayDepositProgress()
        }
    }
}

@Composable
private fun RelayDepositProgress() {
    val colors = MaterialTheme.colorScheme
    val accent = colors.primary
    Column(Modifier.fillMaxWidth().padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Canvas(Modifier.fillMaxWidth().height(20.dp).clearAndSetSemantics {}) {
            val from = Offset(size.width * 0.25f, center.y)
            val to = Offset(size.width * 0.75f, center.y)
            drawLine(accent, from, to, strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
            drawCircle(accent, 8.dp.toPx(), from)
            drawLine(colors.onPrimary, from + Offset(-3.3.dp.toPx(), 0f), from + Offset(-0.9.dp.toPx(), 2.2.dp.toPx()),
                strokeWidth = 1.4.dp.toPx(), cap = StrokeCap.Round)
            drawLine(colors.onPrimary, from + Offset(-0.9.dp.toPx(), 2.2.dp.toPx()), from + Offset(3.6.dp.toPx(), -2.6.dp.toPx()),
                strokeWidth = 1.4.dp.toPx(), cap = StrokeCap.Round)
            drawCircle(colors.surfaceContainerLow, 8.dp.toPx(), to)
            drawCircle(accent, 7.dp.toPx(), to, style = Stroke(1.7.dp.toPx()))
            drawCircle(accent, 3.7.dp.toPx(), to)
        }
        Row(Modifier.fillMaxWidth()) {
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(appText(RiderText.RelayPickupStage), color = colors.primary,
                    textAlign = TextAlign.Center, style = MaterialTheme.typography.labelLarge)
                Text(appText(RiderText.RelayPickupCompleted), color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center, style = MaterialTheme.typography.bodySmall)
            }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(appText(RiderText.RelayDeposit), color = colors.primary,
                    textAlign = TextAlign.Center, style = MaterialTheme.typography.labelLarge)
                Text(appText(RiderText.RelayCurrentStage), color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
internal fun RelayDepositFields(
    lockerSlot: String,
    onSlotChange: (String) -> Unit,
    proof: String,
    onProofChange: (String) -> Unit,
    enabled: Boolean,
    relayAssigned: Boolean,
    onReportProblem: () -> Unit,
    largerGuidanceText: Boolean = false,
    reportEnabled: Boolean = enabled,
) {
    val colors = MaterialTheme.colorScheme
    PickupGuidance(RiderText.RouteRelayInstructions, largerGuidanceText = largerGuidanceText)
    if (!relayAssigned) {
        Text(appText(RiderText.RelayDepositDestinationChanged), color = colors.onSurfaceVariant)
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(11.dp),
        color = colors.surfaceContainerLow,
        border = BorderStroke(1.dp, colors.outlineVariant),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
            RelayDepositField(
                value = lockerSlot,
                onValueChange = onSlotChange,
                enabled = enabled && relayAssigned,
                label = RiderText.LockerSlot,
                placeholder = RiderText.LockerSlotPlaceholder,
                icon = riderClipboardIcon,
                singleLine = true,
            )
            RelayDepositField(
                value = proof,
                onValueChange = onProofChange,
                enabled = enabled && relayAssigned,
                label = RiderText.RelayHandoffProof,
                placeholder = RiderText.RelayHandoffProofPlaceholder,
                icon = RiderMissionIcons.Message,
                singleLine = false,
            )
        }
    }
    TextButton(onClick = onReportProblem, enabled = reportEnabled,
        colors = ButtonDefaults.textButtonColors(contentColor = colors.error)) {
        Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(RiderMissionIcons.Warning, contentDescription = null, modifier = Modifier.size(19.dp))
            Text(appText(RiderText.RelayReportDepositProblem), fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun RelayDepositField(
    value: String,
    onValueChange: (String) -> Unit,
    enabled: Boolean,
    label: RiderText,
    placeholder: RiderText,
    icon: ImageVector,
    singleLine: Boolean,
) {
    val fieldName = appText(label)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Text(fieldName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f).clearAndSetSemantics {})
            if (singleLine) Text(appText(RiderText.RelaySlotRequiredHint), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        OutlinedTextField(
            value,
            onValueChange,
            modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
                .semantics { contentDescription = fieldName },
            enabled = enabled,
            shape = RoundedCornerShape(9.dp),
            leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(19.dp)) },
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
            ),
            placeholder = { Text(appText(placeholder)) },
            keyboardOptions = KeyboardOptions(imeAction = if (singleLine) ImeAction.Next else ImeAction.Done),
            singleLine = singleLine,
            maxLines = if (singleLine) 1 else 3,
        )
    }
}
