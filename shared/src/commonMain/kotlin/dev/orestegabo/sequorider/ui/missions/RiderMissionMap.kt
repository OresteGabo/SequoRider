package dev.orestegabo.sequorider.ui.missions

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.painterResource
import sequorider.shared.generated.resources.Res
import sequorider.shared.generated.resources.rider_mission_map

internal enum class RiderMissionMapVariant { Thumbnail, Detail, Strip }

/** Decorative map artwork. Its markers and paths do not use mission coordinates. */
@Composable
internal fun RiderMissionMap(variant: RiderMissionMapVariant, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val dark = colors.surface.luminance() < 0.5f
    val ink = if (dark) colors.primary else Color(0xFF0D5D47)
    val outline = if (dark) colors.surfaceContainerHigh else Color.White
    val frame = when (variant) {
        RiderMissionMapVariant.Thumbnail -> Modifier.size(74.dp)
        RiderMissionMapVariant.Detail -> Modifier.fillMaxWidth().aspectRatio(2.8f)
        RiderMissionMapVariant.Strip -> Modifier.fillMaxWidth().height(29.dp)
    }

    Box(
        modifier.then(frame)
            .clip(RoundedCornerShape(if (variant == RiderMissionMapVariant.Detail) 12.dp else 8.dp))
            .background(colors.surfaceContainerHigh)
            .clearAndSetSemantics {},
    ) {
        Image(
            painterResource(Res.drawable.rider_mission_map),
            contentDescription = null,
            modifier = Modifier.matchParentSize(),
            contentScale = ContentScale.Crop,
            alpha = if (dark) 0.25f else 1f,
        )
        when (variant) {
            RiderMissionMapVariant.Thumbnail -> Canvas(Modifier.matchParentSize()) {
                drawCircle(ink, 4.dp.toPx(), at(0.74f, 0.40f))
            }
            RiderMissionMapVariant.Detail -> {
                val measurer = rememberTextMeasurer()
                val markerStyle = TextStyle(
                    fontSize = with(LocalDensity.current) { 9.dp.toSp() },
                    fontWeight = FontWeight.Bold,
                )
                val startText = measurer.measure("A", style = markerStyle)
                val endText = measurer.measure("B", style = markerStyle)
                Canvas(Modifier.matchParentSize()) {
                    val start = at(0.24f, 0.61f)
                    val end = at(0.79f, 0.56f)
                    val route = Path().apply {
                        moveTo(start.x, start.y)
                        lineTo(size.width * 0.28f, size.height * 0.78f)
                        lineTo(size.width * 0.68f, size.height * 0.34f)
                        lineTo(size.width * 0.72f, size.height * 0.66f)
                        lineTo(end.x, end.y)
                    }
                    drawPath(route, ink, style = Stroke(
                        width = 2.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 4.dp.toPx())),
                    ))
                    drawMapPin(start, ink, outline, startText, colors.onPrimary)
                    drawMapPin(end, colors.inverseSurface, outline, endText, colors.inverseOnSurface)
                    drawScooter(at(0.47f, 0.59f), ink, outline)
                }
            }
            RiderMissionMapVariant.Strip -> Canvas(Modifier.matchParentSize()) {
                val start = at(0.23f, 0.85f)
                val end = at(0.77f, 0.68f)
                val route = Path().apply {
                    moveTo(start.x, start.y)
                    lineTo(size.width * 0.43f, size.height * 0.28f)
                    lineTo(size.width * 0.56f, size.height * 0.83f)
                    lineTo(size.width * 0.62f, size.height * 0.84f)
                    lineTo(size.width * 0.75f, size.height * 0.27f)
                    lineTo(end.x, end.y)
                }
                drawPath(route, ink, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawMapPin(start, ink, outline)
                drawCircle(outline, 5.dp.toPx(), end)
                drawCircle(ink, 3.5.dp.toPx(), end)
            }
        }
    }
}

private fun DrawScope.at(x: Float, y: Float) = Offset(size.width * x, size.height * y)

private fun DrawScope.drawMapPin(
    tip: Offset,
    ink: Color,
    outline: Color,
    label: TextLayoutResult? = null,
    labelColor: Color = Color.White,
) {
    val radius = 8.dp.toPx()
    val x = tip.x
    val y = tip.y
    val pin = Path().apply {
        moveTo(x, y)
        cubicTo(x - 0.42f * radius, y - 0.55f * radius, x - radius, y - radius, x - radius, y - 1.55f * radius)
        cubicTo(x - radius, y - 2.85f * radius, x + radius, y - 2.85f * radius, x + radius, y - 1.55f * radius)
        cubicTo(x + radius, y - radius, x + 0.42f * radius, y - 0.55f * radius, x, y)
        close()
    }
    drawPath(pin, outline, style = Stroke(2.dp.toPx(), join = StrokeJoin.Round))
    drawPath(pin, ink)

    val markerCenter = Offset(x, y - 1.55f * radius)
    if (label == null) {
        drawCircle(outline, 2.7.dp.toPx(), markerCenter)
    } else {
        drawText(
            label,
            color = labelColor,
            topLeft = markerCenter - Offset(label.size.width / 2f, label.size.height / 2f),
        )
    }
}

private fun DrawScope.drawScooter(center: Offset, ink: Color, outline: Color) {
    val pixelUnit = 1.dp.toPx()
    drawCircle(outline, 14.dp.toPx(), center)
    withTransform({
        translate(center.x - 12 * pixelUnit, center.y - 11 * pixelUnit)
        scale(pixelUnit, pixelUnit, pivot = Offset.Zero)
    }) {
        val body = Path().apply {
            moveTo(4f, 15f)
            lineTo(9f, 15f)
            lineTo(11f, 18f)
            lineTo(16f, 18f)
            lineTo(19f, 10f)
            lineTo(16f, 10f)
            moveTo(19f, 12f)
            lineTo(21f, 17f)
            moveTo(11f, 8f)
            lineTo(10f, 13f)
            lineTo(14f, 14f)
            lineTo(16f, 11f)
            moveTo(12f, 9f)
            lineTo(15f, 11f)
            lineTo(18f, 10f)
        }
        drawPath(body, ink, style = Stroke(2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawCircle(ink, 2.3f, Offset(12f, 5f))
        drawCircle(ink, 2.7f, Offset(5f, 18f), style = Stroke(1.7f))
        drawCircle(ink, 2.7f, Offset(20f, 18f), style = Stroke(1.7f))
    }
}
