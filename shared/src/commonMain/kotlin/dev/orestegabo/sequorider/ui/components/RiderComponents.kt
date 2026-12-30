package dev.orestegabo.sequorider.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.orestegabo.sequo.design.SequoDesign

internal val RiderPanelShape = RoundedCornerShape(14.dp)
internal val RiderControlShape = RoundedCornerShape(10.dp)

@Composable
internal fun riderPanelBorder(): BorderStroke = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)

@Composable
fun RiderCard(
    modifier: Modifier = Modifier,
    elevation: Dp = 0.dp,
    content: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RiderPanelShape,
        color = colors.surface,
        contentColor = colors.onSurface,
        border = riderPanelBorder(),
        shadowElevation = elevation,
        content = content,
    )
}

@Composable
internal fun RiderActionButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: ButtonColors = ButtonDefaults.buttonColors(),
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    content: @Composable RowScope.() -> Unit,
) {
    Button(onClick, modifier.heightIn(min = SequoDesign.ControlHeight), enabled,
        shape = RiderControlShape, colors = colors, contentPadding = contentPadding, content = content)
}

@Composable
internal fun RiderOutlineButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: ButtonColors = ButtonDefaults.outlinedButtonColors(),
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    content: @Composable RowScope.() -> Unit,
) {
    val palette = MaterialTheme.colorScheme
    OutlinedButton(onClick, modifier.heightIn(min = SequoDesign.ControlHeight), enabled,
        shape = RiderControlShape, colors = colors,
        border = BorderStroke(1.dp, if (enabled) palette.outline else palette.outlineVariant),
        contentPadding = contentPadding, content = content)
}

@Composable
fun RiderMetric(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Column(Modifier.padding(SequoDesign.CardPadding), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun RiderStatusPill(
    label: String,
    modifier: Modifier = Modifier,
    accent: Color = MaterialTheme.colorScheme.primary,
) {
    Surface(
        modifier = modifier.widthIn(max = 280.dp),
        shape = CircleShape,
        color = accent.copy(alpha = 0.14f),
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Text(label, modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
internal fun RiderIconMark(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
) {
    val shape = RoundedCornerShape(12.dp)
    Box(modifier.size(34.dp).clip(shape).background(color.copy(alpha = 0.13f))
        .border(1.dp, color.copy(alpha = 0.22f), shape), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(17.dp), tint = color)
    }
}

@Composable
internal fun RiderEmptyState(
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier,
    detail: String? = null,
) {
    val colors = MaterialTheme.colorScheme
    val ink = colors.primary
    Surface(
        modifier = modifier.fillMaxWidth(), shape = RoundedCornerShape(30.dp), color = colors.surface,
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.48f)),
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // Same paper tile and companion shapes as Sequo's empty-state artwork.
            Box(Modifier.size(200.dp, 147.dp).clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val artworkScale = size.width / 240f
                    withTransform({ scale(artworkScale, artworkScale, pivot = Offset.Zero) }) {
                        drawOval(ink.copy(alpha = 0.07f), Offset(24f, 28f), Size(194f, 135f))
                        drawCircle(colors.tertiaryContainer.copy(alpha = 0.55f), 26f, Offset(190f, 42f))
                        drawCircle(colors.primaryContainer.copy(alpha = 0.72f), 14f, Offset(39f, 112f))
                        drawCircle(ink.copy(alpha = 0.25f), 3f, Offset(202f, 106f))
                        drawCircle(ink.copy(alpha = 0.24f), 2.5f, Offset(58f, 33f))
                        drawLine(ink.copy(alpha = 0.19f), Offset(47f, 159f), Offset(193f, 159f), 2f, StrokeCap.Round)
                        drawRoundRect(ink.copy(alpha = 0.06f), Offset(65f, 41f), Size(119f, 115f), CornerRadius(25f))
                        drawRoundRect(colors.surfaceContainerLowest, Offset(59f, 32f), Size(122f, 116f), CornerRadius(25f))
                        drawRoundRect(ink.copy(alpha = 0.13f), Offset(59f, 32f), Size(122f, 116f), CornerRadius(25f), style = Stroke(1.5f))
                    }
                }
                Icon(icon, contentDescription = null, tint = ink, modifier = Modifier.size(47.dp))
            }
            Text(title, modifier = Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center)
            if (!detail.isNullOrBlank()) {
                Text(detail, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center, modifier = Modifier.widthIn(max = 320.dp))
            }
        }
    }
}

@Composable
fun RiderKeyValueRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    val labelContent = @Composable { textModifier: Modifier ->
        Text(label, modifier = textModifier, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    val valueContent = @Composable { textModifier: Modifier, alignment: TextAlign ->
        Text(value, modifier = textModifier, style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold, textAlign = alignment)
    }
    BoxWithConstraints(modifier.fillMaxWidth(), propagateMinConstraints = true) {
        if (maxWidth < 250.dp * LocalDensity.current.fontScale) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                labelContent(Modifier)
                valueContent(Modifier, TextAlign.Start)
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                labelContent(Modifier.weight(1f))
                valueContent(Modifier.weight(1.25f), TextAlign.End)
            }
        }
    }
}

/** A long localized status gets its own row instead of compressing the route/reference. */
@Composable
fun RiderMissionHeader(
    reference: String,
    status: String,
    title: String? = null,
    route: String? = null,
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(reference, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
        title?.takeIf { it.isNotBlank() }?.let {
            Text(it, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        route?.takeIf { it.isNotBlank() }?.let {
            Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        RiderStatusPill(status)
    }
}
