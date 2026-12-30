package dev.orestegabo.sequorider.ui.missions

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.orestegabo.sequorider.ui.components.RiderOutlineButton
import dev.orestegabo.sequorider.ui.components.RiderActionButton
import dev.orestegabo.sequorider.ui.components.RiderCard
import dev.orestegabo.sequorider.feature.settings.RiderText
import dev.orestegabo.sequorider.feature.settings.appText

@Composable
internal fun missionAccent(): Color = MaterialTheme.colorScheme.primary

internal fun Int.formatMissionPay(): String {
    val digits = toString().reversed().chunked(3).joinToString("\u202F").reversed()
    return "$digits\u00A0FCFA"
}

@Composable
internal fun MissionCardSurface(
    modifier: Modifier = Modifier,
    shadow: Boolean = false,
    content: @Composable () -> Unit,
) {
    RiderCard(modifier = modifier, elevation = if (shadow) 2.dp else 0.dp, content = content)
}

@Composable
internal fun MissionActionButton(
    label: RiderText,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    outlined: Boolean = false,
    icon: ImageVector? = null,
    trailingIcon: ImageVector? = null,
) {
    val accent = missionAccent()
    val content: @Composable () -> Unit = {
        Row(horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically) {
            icon?.let { Icon(it, contentDescription = null, modifier = Modifier.size(21.dp)) }
            Text(appText(label), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            trailingIcon?.let { Icon(it, contentDescription = null, modifier = Modifier.size(20.dp)) }
        }
    }
    if (outlined) {
        RiderOutlineButton(onClick, modifier, enabled, colors = ButtonDefaults.outlinedButtonColors(contentColor = accent)) {
            content()
        }
    } else {
        RiderActionButton(onClick, modifier, enabled) { content() }
    }
}

internal data class MissionMetric(
    val label: RiderText,
    val value: String,
    val icon: ImageVector,
    val emphasized: Boolean = false,
    val extraWeight: Float = 1f,
)

@Composable
internal fun MissionMetrics(metrics: List<MissionMetric>, tiles: Boolean, centered: Boolean = false) {
    if (metrics.isEmpty()) return
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val compact = maxWidth < 275.dp * LocalDensity.current.fontScale
        if (compact) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                metrics.forEach { MissionMetricContent(it, tiles, Modifier.fillMaxWidth()) }
            }
        } else {
            Row(
                modifier = if (centered) Modifier.height(IntrinsicSize.Min) else Modifier,
                horizontalArrangement = Arrangement.spacedBy(if (tiles) 8.dp else 10.dp),
            ) {
                metrics.forEach { metric ->
                    val tile = Modifier.weight(metric.extraWeight)
                    if (centered) CenteredMissionMetricTile(metric, tile.fillMaxHeight())
                    else MissionMetricContent(metric, tiles, tile)
                }
            }
        }
    }
}

@Composable
private fun CenteredMissionMetricTile(metric: MissionMetric, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    Surface(modifier, shape = RoundedCornerShape(11.dp), color = colors.surface,
        border = BorderStroke(1.dp, colors.outlineVariant)) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 5.dp, vertical = 9.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
        ) {
            Icon(metric.icon, null, Modifier.size(19.dp), tint = missionAccent())
            Text(metric.value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center)
            Text(appText(metric.label), style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun MissionMetricContent(metric: MissionMetric, tile: Boolean, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    val content: @Composable () -> Unit = {
        Row(
            modifier = if (tile) Modifier.padding(horizontal = 8.dp, vertical = 9.dp) else Modifier,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(metric.icon, contentDescription = null, Modifier.padding(top = 1.dp).size(if (tile) 15.dp else 19.dp),
                tint = colors.onSurfaceVariant)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(appText(metric.label), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                Text(metric.value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
                    color = if (metric.emphasized) missionAccent() else colors.onSurface)
            }
        }
    }
    if (tile) {
        Surface(modifier, shape = RoundedCornerShape(11.dp), color = colors.surfaceContainerLow) { content() }
    } else {
        Column(modifier) { content() }
    }
}

internal object RiderMissionIcons {
    val CancelCircle = missionIcon("Cancel circle") {
        moveTo(21f, 12f); curveTo(21f, 16.97f, 16.97f, 21f, 12f, 21f)
        curveTo(7.03f, 21f, 3f, 16.97f, 3f, 12f)
        curveTo(3f, 7.03f, 7.03f, 3f, 12f, 3f)
        curveTo(16.97f, 3f, 21f, 7.03f, 21f, 12f); close()
        moveTo(9f, 9f); lineTo(15f, 15f)
        moveTo(15f, 9f); lineTo(9f, 15f)
    }
    val Map = missionIcon("Map") {
        moveTo(3f, 6f); lineTo(9f, 3f); lineTo(15f, 6f); lineTo(21f, 3f)
        verticalLineTo(18f); lineTo(15f, 21f); lineTo(9f, 18f); lineTo(3f, 21f); close()
        moveTo(9f, 3f); verticalLineTo(18f)
        moveTo(15f, 6f); verticalLineTo(21f)
    }
    val Phone = missionIcon("Phone") {
        moveTo(7f, 4f); lineTo(10f, 8f); lineTo(8f, 10f)
        quadTo(10.5f, 14f, 14f, 16f); lineTo(16f, 14f); lineTo(20f, 17f)
        quadTo(19.5f, 20.5f, 17f, 20.5f); curveTo(11f, 20.5f, 3.5f, 13f, 3.5f, 7f)
        quadTo(3.5f, 4.5f, 7f, 4f); close()
    }
    val Camera = missionIcon("Camera") {
        moveTo(4f, 6f); horizontalLineTo(7.7f); lineTo(9.6f, 3.5f); horizontalLineTo(14.4f)
        lineTo(16.3f, 6f); horizontalLineTo(20f); quadTo(22f, 6f, 22f, 8f)
        verticalLineTo(18f); quadTo(22f, 20f, 20f, 20f); horizontalLineTo(4f)
        quadTo(2f, 20f, 2f, 18f); verticalLineTo(8f); quadTo(2f, 6f, 4f, 6f); close()
        moveTo(12f, 17f); curveTo(14.2f, 17f, 16f, 15.2f, 16f, 13f)
        curveTo(16f, 10.8f, 14.2f, 9f, 12f, 9f); curveTo(9.8f, 9f, 8f, 10.8f, 8f, 13f)
        curveTo(8f, 15.2f, 9.8f, 17f, 12f, 17f); close()
    }
    val Message = missionIcon("Message") {
        moveTo(6f, 4f); horizontalLineTo(18f); quadTo(20f, 4f, 20f, 6f)
        verticalLineTo(14f); quadTo(20f, 16f, 18f, 16f); horizontalLineTo(9f)
        lineTo(4f, 20f); verticalLineTo(6f); quadTo(4f, 4f, 6f, 4f); close()
    }
    val Copy = missionIcon("Copy") {
        moveTo(7f, 16f); horizontalLineTo(5f); quadTo(3f, 16f, 3f, 14f)
        verticalLineTo(5f); quadTo(3f, 3f, 5f, 3f); horizontalLineTo(14f); quadTo(16f, 3f, 16f, 5f)
        verticalLineTo(7f)
        moveTo(11f, 8f); horizontalLineTo(19f); quadTo(21f, 8f, 21f, 10f)
        verticalLineTo(19f); quadTo(21f, 21f, 19f, 21f); horizontalLineTo(10f)
        quadTo(8f, 21f, 8f, 19f); verticalLineTo(10f); quadTo(8f, 8f, 10f, 8f); close()
    }
    val Warning = missionIcon("Warning") {
        moveTo(10.3f, 4.4f); quadTo(12f, 1.8f, 13.7f, 4.4f)
        lineTo(21.1f, 18f); quadTo(22.5f, 20.5f, 19.8f, 20.5f)
        horizontalLineTo(4.2f); quadTo(1.5f, 20.5f, 2.9f, 18f); close()
        moveTo(12f, 8.5f); verticalLineTo(13.5f)
        moveTo(12f, 16.7f); verticalLineTo(17f)
    }
    val AlertCircle = missionIcon("Alert circle") {
        moveTo(21f, 12f); curveTo(21f, 16.97f, 16.97f, 21f, 12f, 21f)
        curveTo(7.03f, 21f, 3f, 16.97f, 3f, 12f)
        curveTo(3f, 7.03f, 7.03f, 3f, 12f, 3f)
        curveTo(16.97f, 3f, 21f, 7.03f, 21f, 12f); close()
        moveTo(12f, 7.4f); verticalLineTo(12.8f)
        moveTo(12f, 16.3f); verticalLineTo(16.5f)
    }
    val Release = missionIcon("Release assignment") {
        moveTo(3f, 6f); horizontalLineTo(21f)
        moveTo(9f, 6f); verticalLineTo(3f); horizontalLineTo(15f); verticalLineTo(6f)
        moveTo(5.5f, 6f); lineTo(6.6f, 19.5f); quadTo(6.8f, 21f, 8.3f, 21f)
        horizontalLineTo(15.7f); quadTo(17.2f, 21f, 17.4f, 19.5f); lineTo(18.5f, 6f)
        moveTo(10f, 10f); verticalLineTo(17f)
        moveTo(14f, 10f); verticalLineTo(17f)
    }
    val Check = missionIcon("Check circle") {
        moveTo(21f, 12f); curveTo(21f, 16.97f, 16.97f, 21f, 12f, 21f)
        curveTo(7.03f, 21f, 3f, 16.97f, 3f, 12f)
        curveTo(3f, 7.03f, 7.03f, 3f, 12f, 3f)
        curveTo(16.97f, 3f, 21f, 7.03f, 21f, 12f); close()
        moveTo(8f, 12f); lineTo(10.7f, 14.7f); lineTo(16.4f, 8.7f)
    }
    val Forward = missionIcon("Forward", autoMirror = true) {
        moveTo(4f, 12f); horizontalLineTo(20f)
        moveTo(13.5f, 5.5f); lineTo(20f, 12f); lineTo(13.5f, 18.5f)
    }
    val Directions = missionIcon("Directions") {
        moveTo(21f, 3f); lineTo(14.5f, 21f); lineTo(10.7f, 13.3f)
        lineTo(3f, 9.5f); close()
    }
    val Clock = missionIcon("Timing") {
        moveTo(21f, 13f); curveTo(21f, 17.97f, 16.97f, 22f, 12f, 22f)
        curveTo(7.03f, 22f, 3f, 17.97f, 3f, 13f)
        curveTo(3f, 8.03f, 7.03f, 4f, 12f, 4f)
        curveTo(16.97f, 4f, 21f, 8.03f, 21f, 13f); close()
        moveTo(12f, 8f); verticalLineTo(13f); lineTo(15f, 15f)
        moveTo(10f, 1.5f); horizontalLineTo(14f)
    }
    val Wheel = missionIcon("Wheel") {
        moveTo(21f, 12f); curveTo(21f, 17f, 17f, 21f, 12f, 21f)
        curveTo(7f, 21f, 3f, 17f, 3f, 12f); curveTo(3f, 7f, 7f, 3f, 12f, 3f)
        curveTo(17f, 3f, 21f, 7f, 21f, 12f); close()
        moveTo(16.5f, 12f); curveTo(16.5f, 14.5f, 14.5f, 16.5f, 12f, 16.5f)
        curveTo(9.5f, 16.5f, 7.5f, 14.5f, 7.5f, 12f)
        curveTo(7.5f, 9.5f, 9.5f, 7.5f, 12f, 7.5f)
        curveTo(14.5f, 7.5f, 16.5f, 9.5f, 16.5f, 12f); close()
        moveTo(12f, 12f); verticalLineTo(7.5f)
        moveTo(12f, 12f); lineTo(8.2f, 14.4f)
        moveTo(12f, 12f); lineTo(15.8f, 14.4f)
    }
    val Wrench = missionIcon("Repair") {
        moveTo(21f, 7f); lineTo(17.6f, 10.4f); lineTo(14f, 9.5f); lineTo(13.2f, 6f)
        lineTo(16.5f, 2.7f)
        curveTo(12f, 2.1f, 8.7f, 6.2f, 10.2f, 10.3f)
        lineTo(3.9f, 16.8f); quadTo(2.4f, 18.3f, 3.9f, 19.8f)
        quadTo(5.4f, 21.3f, 6.9f, 19.8f); lineTo(13.4f, 13.5f)
        curveTo(17.8f, 15f, 21.5f, 11.6f, 21f, 7f); close()
    }
    val Rain = missionIcon("Heavy rain") {
        moveTo(6.6f, 15f); quadTo(3f, 15f, 3f, 11.5f); quadTo(3f, 8f, 6.6f, 8f)
        curveTo(7.4f, 4.7f, 10.6f, 3.3f, 13f, 4.4f)
        quadTo(15.6f, 5.3f, 16.4f, 8f)
        quadTo(21f, 7.5f, 21f, 11.6f); quadTo(21f, 15f, 17.8f, 15f); horizontalLineTo(6.6f)
        moveTo(8f, 17.8f); lineTo(6.8f, 20.3f)
        moveTo(12f, 17.8f); lineTo(10.8f, 20.3f)
        moveTo(16f, 17.8f); lineTo(14.8f, 20.3f)
    }
    val Bolt = missionIcon("Service type") {
        moveTo(13f, 2f); lineTo(3f, 14f); horizontalLineTo(10f)
        lineTo(9f, 22f); lineTo(21f, 10f); horizontalLineTo(13f); close()
    }
    val Pin = missionIcon("Location") {
        moveTo(12f, 22f); curveTo(7f, 16.8f, 5f, 13.5f, 5f, 10f)
        curveTo(5f, 6.1f, 8.1f, 3f, 12f, 3f); curveTo(15.9f, 3f, 19f, 6.1f, 19f, 10f)
        curveTo(19f, 13.5f, 17f, 16.8f, 12f, 22f); close()
        moveTo(14.5f, 10f); curveTo(14.5f, 11.4f, 13.4f, 12.5f, 12f, 12.5f)
        curveTo(10.6f, 12.5f, 9.5f, 11.4f, 9.5f, 10f); curveTo(9.5f, 8.6f, 10.6f, 7.5f, 12f, 7.5f)
        curveTo(13.4f, 7.5f, 14.5f, 8.6f, 14.5f, 10f); close()
    }
    val Store = missionIcon("Pickup shop") {
        moveTo(4f, 9f); lineTo(6f, 4f); horizontalLineTo(18f); lineTo(20f, 9f)
        lineTo(20f, 11f); quadTo(18f, 14f, 16f, 11f)
        quadTo(14f, 14f, 12f, 11f); quadTo(10f, 14f, 8f, 11f)
        quadTo(6f, 14f, 4f, 11f); close()
        moveTo(5f, 13f); verticalLineTo(21f); horizontalLineTo(19f); verticalLineTo(13f)
        moveTo(10f, 21f); verticalLineTo(16f); horizontalLineTo(14f); verticalLineTo(21f)
    }
}

private fun missionIcon(
    name: String,
    autoMirror: Boolean = false,
    outline: PathBuilder.() -> Unit,
): ImageVector = ImageVector.Builder(
    name = "Rider.$name",
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f,
    autoMirror = autoMirror,
).path(
    stroke = SolidColor(Color.Black),
    strokeLineWidth = 1.75f,
    strokeLineCap = StrokeCap.Round,
    strokeLineJoin = StrokeJoin.Round,
    pathBuilder = outline,
).build()
