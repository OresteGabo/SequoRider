package dev.orestegabo.sequorider.ui.route

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.orestegabo.sequo.design.SequoDesign
import dev.orestegabo.sequorider.feature.settings.RiderSettingsIcons
import dev.orestegabo.sequorider.feature.settings.RiderText
import dev.orestegabo.sequorider.feature.settings.appText
import dev.orestegabo.sequorider.ui.components.RiderKeyValueRow
import dev.orestegabo.sequorider.ui.missions.RiderMissionIcons
import dev.orestegabo.sequorider.ui.navigation.withLargerGuidanceText

@Composable
internal fun PickupParcelDetails(
    reference: String,
    expectedCount: Int?,
    compact: Boolean = false,
    operatorPickup: Boolean = false,
) {
    val count = when {
        expectedCount == null || expectedCount <= 0 -> appText(RiderText.NotAvailableYet)
        compact -> expectedCount.toString()
        expectedCount == 1 -> appText(RiderText.PickupExpectedOne)
        else -> appText(RiderText.PickupExpectedMany).replace("{count}", expectedCount.toString())
    }
    val packageReference = appText(RiderText.PickupPackageReference)
    val packageCount = appText(RiderText.PickupExpectedCount)
    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        if (compact || operatorPickup) {
            RiderKeyValueRow(packageReference, reference)
            RiderKeyValueRow(packageCount, count)
        } else {
            Text(
                appText(RiderText.PickupParcelDetailsTitle),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() },
            )
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                if (maxWidth < 220.dp * LocalDensity.current.fontScale) {
                    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        PickupParcelFact(packageReference, reference)
                        PickupParcelFact(packageCount, count)
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        PickupParcelFact(packageReference, reference, Modifier.weight(1f))
                        PickupParcelFact(packageCount, count, Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun PickupParcelFact(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier.semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
internal fun PickupGuidance(
    instructions: RiderText,
    operatorPickup: Boolean = false,
    largerGuidanceText: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(11.dp),
        color = colors.tertiaryContainer.copy(alpha = 0.62f),
        contentColor = colors.onTertiaryContainer,
    ) {
        Row(
            Modifier.padding(horizontal = if (operatorPickup) 10.dp else 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(if (operatorPickup) 6.dp else 8.dp),
        ) {
            val ink = colors.tertiary
            if (operatorPickup) {
                Icon(RiderMissionIcons.AlertCircle, null, Modifier.padding(top = 2.dp).size(19.dp), tint = ink)
            } else {
                Canvas(Modifier.padding(top = 2.dp).size(18.dp).clearAndSetSemantics {}) {
                    val stroke = 1.5.dp.toPx()
                    drawCircle(ink, radius = size.minDimension / 2 - stroke, style = Stroke(stroke))
                    drawCircle(ink, radius = stroke / 1.7f, center = Offset(center.x, size.height * 0.31f))
                    drawLine(ink, Offset(center.x, size.height * 0.47f), Offset(center.x, size.height * 0.72f), stroke, StrokeCap.Round)
                }
            }
            Text(appText(instructions), style = MaterialTheme.typography.bodyMedium.withLargerGuidanceText(largerGuidanceText))
        }
    }
}

@Composable
internal fun MerchantPickupForm(
    expectedCount: Int?,
    receivedPackageCount: String,
    onReceivedCountChange: (String) -> Unit,
    custodyNote: String,
    onCustodyNoteChange: (String) -> Unit,
    enabled: Boolean,
    onReportProblem: () -> Unit,
    onCancel: (() -> Unit)?,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (expectedCount != null) {
            ReceivedPackageCount(expectedCount, receivedPackageCount, onReceivedCountChange, enabled)
        }
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            val label = appText(RiderText.CustodyNote)
            Text(label, style = MaterialTheme.typography.titleSmall)
            OutlinedTextField(
                value = custodyNote,
                onValueChange = onCustodyNoteChange,
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = label },
                enabled = enabled,
                shape = RoundedCornerShape(11.dp),
                placeholder = { Text(appText(RiderText.CustodyNotePlaceholder)) },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                maxLines = 3,
            )
        }
        PickupExceptionActions(enabled, onReportProblem, onCancel)
    }
}

@Composable
private fun ReceivedPackageCount(expectedCount: Int, value: String, onChange: (String) -> Unit, enabled: Boolean) {
    val count = value.toIntOrNull()
    val mismatch = value.isNotEmpty() && count != expectedCount
    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(appText(RiderText.PickupReceivedCount), style = MaterialTheme.typography.titleSmall)
        val countField: @Composable () -> Unit = {
            PickupCountStepper(value, onChange, enabled, mismatch)
        }
        val countSummary: @Composable () -> Unit = {
            if (count != null && count > 0) {
                val (container, content) = if (mismatch) {
                    colors.errorContainer to colors.onErrorContainer
                } else {
                    colors.primaryContainer to colors.onPrimaryContainer
                }
                Surface(shape = RoundedCornerShape(8.dp), color = container, contentColor = content) {
                    val summary = if (count == 1) appText(RiderText.PickupReceivedOne)
                    else appText(RiderText.PickupReceivedMany).replace("{count}", count.toString())
                    Text(summary, Modifier.padding(horizontal = 8.dp, vertical = 5.dp), style = MaterialTheme.typography.labelLarge)
                }
            }
        }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            if (maxWidth < 245.dp * LocalDensity.current.fontScale || value.length > 4) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    countField()
                    countSummary()
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    countField()
                    countSummary()
                }
            }
        }
        if (mismatch) {
            Text(
                appText(RiderText.PickupCountMismatch),
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.bodySmall,
                color = colors.error,
            )
        }
    }
}

@Composable
private fun PickupCountStepper(value: String, onChange: (String) -> Unit, enabled: Boolean, mismatch: Boolean) {
    val colors = MaterialTheme.colorScheme
    val count = value.toIntOrNull()
    val label = appText(RiderText.PickupReceivedCount)
    val errorMessage = appText(RiderText.PickupCountMismatch)
    val fieldWidth = maxOf(54, 16 + value.length * 11).dp * LocalDensity.current.fontScale
    Surface(
        shape = RoundedCornerShape(11.dp),
        border = BorderStroke(1.dp, if (mismatch) colors.error else colors.outlineVariant),
        color = colors.surface,
    ) {
        Row(Modifier.height(IntrinsicSize.Min), verticalAlignment = Alignment.CenterVertically) {
            PickupCountControl(increase = false, enabled = enabled && count != null && count > 1) {
                count?.let { onChange((it - 1).toString()) }
            }
            VerticalDivider(Modifier.fillMaxHeight(), color = colors.outlineVariant)
            BasicTextField(
                value = value,
                onValueChange = { onChange(it.filter { char -> char in '0'..'9' }.take(10)) },
                modifier = Modifier.widthIn(max = 140.dp).width(fieldWidth).semantics {
                    contentDescription = label
                    if (mismatch) error(errorMessage)
                },
                enabled = enabled,
                textStyle = MaterialTheme.typography.titleMedium.copy(
                    color = if (enabled) colors.onSurface else colors.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                ),
                cursorBrush = SolidColor(colors.primary),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                singleLine = true,
                decorationBox = { inner ->
                    Box(
                        Modifier.heightIn(min = SequoDesign.ControlHeight).padding(horizontal = 7.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (value.isEmpty()) {
                            Text(
                                "—",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.onSurfaceVariant,
                                modifier = Modifier.clearAndSetSemantics {},
                            )
                        }
                        inner()
                    }
                },
            )
            VerticalDivider(Modifier.fillMaxHeight(), color = colors.outlineVariant)
            PickupCountControl(
                increase = true,
                enabled = enabled && (value.isEmpty() || count != null && count < Int.MAX_VALUE),
            ) {
                onChange(((count ?: 0) + 1).toString())
            }
        }
    }
}

@Composable
private fun PickupCountControl(increase: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val label = appText(if (increase) RiderText.PickupIncreaseCount else RiderText.PickupDecreaseCount)
    val colors = MaterialTheme.colorScheme
    val ink = if (enabled) colors.onSurface else colors.onSurface.copy(alpha = 0.38f)
    IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.semantics { contentDescription = label }) {
        Canvas(Modifier.size(16.dp)) {
            val stroke = 1.8.dp.toPx()
            drawLine(ink, Offset(stroke, center.y), Offset(size.width - stroke, center.y), stroke, StrokeCap.Round)
            if (increase) drawLine(ink, Offset(center.x, stroke), Offset(center.x, size.height - stroke), stroke, StrokeCap.Round)
        }
    }
}

@Composable
internal fun PickupExceptionActions(
    enabled: Boolean,
    onReportProblem: () -> Unit,
    onCancel: (() -> Unit)?,
    operatorPickup: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(11.dp),
        color = if (operatorPickup) colors.surface else colors.surfaceContainerLow,
    ) {
        Column {
            PickupExceptionAction(
                RiderText.CannotPickup,
                if (operatorPickup) RiderMissionIcons.AlertCircle else RiderMissionIcons.Warning,
                enabled,
                onReportProblem,
                detail = RiderText.PickupProblemDetail.takeUnless { operatorPickup },
                showChevron = operatorPickup,
            )
            if (onCancel != null) {
                HorizontalDivider(
                    if (operatorPickup) Modifier else Modifier.padding(horizontal = 10.dp),
                    color = colors.outlineVariant,
                )
                val icon = if (operatorPickup) RiderMissionIcons.Release else RiderSettingsIcons.Close
                PickupExceptionAction(RiderText.CancelMission, icon, enabled, onCancel, showChevron = operatorPickup)
            }
        }
    }
}

@Composable
private fun PickupExceptionAction(
    label: RiderText,
    icon: ImageVector,
    enabled: Boolean,
    onClick: () -> Unit,
    detail: RiderText? = null,
    showChevron: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val ink = when {
        !enabled -> colors.onSurfaceVariant.copy(alpha = 0.65f)
        showChevron -> colors.onSurface
        else -> colors.error
    }
    Row(
        Modifier.fillMaxWidth().clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .heightIn(min = SequoDesign.ControlHeight).padding(horizontal = if (showChevron) 0.dp else 10.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = if (detail == null) Alignment.CenterVertically else Alignment.Top,
    ) {
        Icon(
            icon, contentDescription = null, modifier = Modifier.size(19.dp),
            tint = if (enabled && label == RiderText.CannotPickup) colors.error else ink,
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(appText(label), style = MaterialTheme.typography.titleSmall, color = ink)
            if (detail != null) {
                Text(appText(detail), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
        }
        if (showChevron) {
            Icon(RiderSettingsIcons.Chevron, null, Modifier.size(19.dp), tint = colors.onSurfaceVariant)
        }
    }
}
