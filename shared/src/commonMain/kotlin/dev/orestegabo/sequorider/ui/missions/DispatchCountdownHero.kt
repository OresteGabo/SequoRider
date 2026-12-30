package dev.orestegabo.sequorider.ui.missions

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.orestegabo.sequo.design.SequoDesign
import dev.orestegabo.sequorider.feature.settings.AppLanguage
import dev.orestegabo.sequorider.feature.settings.LocalAppLanguage
import dev.orestegabo.sequorider.feature.settings.RiderText
import dev.orestegabo.sequorider.feature.settings.appText

@Composable
internal fun DispatchCountdownHero(
    secondsRemaining: Long?,
    progress: Float?,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val french = LocalAppLanguage.current == AppLanguage.French
    val seconds = secondsRemaining?.coerceAtLeast(0)
    val expired = seconds == 0L
    val title = when {
        expired && french -> "Offre expirée"
        expired -> "Offer expired"
        else -> appText(RiderText.OfferAvailable)
    }
    val caption = if (french) "Pour accepter" else "Left to accept"
    Surface(modifier.fillMaxWidth(), color = colors.surfaceContainerLow) {
        BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            DispatchStreetTexture(Modifier.matchParentSize())
            val fontScale = LocalDensity.current.fontScale
            val showCaptionInRing = fontScale <= 1.3f && maxWidth >= 260.dp
            val diameter = (138.dp * fontScale).coerceIn(126.dp, 160.dp)
                .coerceAtMost((maxWidth - 24.dp).coerceAtLeast(1.dp))
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = if (seconds == null) 15.dp else 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    title.uppercase(),
                    modifier = Modifier.semantics {
                        heading()
                        if (expired) liveRegion = LiveRegionMode.Polite
                    },
                    color = if (expired) colors.onSurfaceVariant else missionAccent(),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp,
                    textAlign = TextAlign.Center,
                )
                if (seconds == null) {
                    Icon(
                        RiderMissionIcons.Bolt,
                        contentDescription = null,
                        modifier = Modifier.size(24.dp),
                        tint = missionAccent(),
                    )
                } else {
                    val summary = countdownAccessibilityText(seconds, french)
                    val value = countdownDisplayText(seconds)
                    Box(
                        Modifier.size(diameter).clearAndSetSemantics {
                            contentDescription = summary
                        },
                        contentAlignment = Alignment.Center,
                    ) {
                        CountdownRing(
                            progress = progress?.takeIf(Float::isFinite)?.coerceIn(0f, 1f),
                            expired = expired,
                            modifier = Modifier.matchParentSize(),
                        )
                        Column(
                            modifier = Modifier.padding(horizontal = 13.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                value,
                                color = colors.onSurface,
                                fontSize = if (fontScale > 1.3f || value.length > 5) 31.sp else 39.sp,
                                lineHeight = if (fontScale > 1.3f || value.length > 5) 36.sp else 44.sp,
                                fontWeight = FontWeight.ExtraBold,
                                textAlign = TextAlign.Center,
                                softWrap = false,
                            )
                            if (showCaptionInRing && !expired) {
                                Text(
                                    caption,
                                    color = colors.onSurfaceVariant,
                                    style = MaterialTheme.typography.bodyMedium,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                    if (!showCaptionInRing && !expired) {
                        Text(
                            caption,
                            modifier = Modifier.clearAndSetSemantics {},
                            color = colors.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CountdownRing(progress: Float?, expired: Boolean, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val tint = colors.secondary
    val warm = colors.tertiary
    val sweep = Brush.sweepGradient(0f to warm, 0.36f to warm, 0.44f to tint, 1f to tint)
    val thickness = 8.dp
    Surface(modifier, shape = CircleShape, color = colors.background) {
        Canvas(Modifier.fillMaxSize()) {
            val strokeWidth = thickness.toPx()
            val style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            val arcInset = strokeWidth / 2f
            val topLeft = Offset(arcInset, arcInset)
            val bounds = Size(size.width - strokeWidth, size.height - strokeWidth)
            if (bounds.isEmpty()) return@Canvas
            drawCircle(
                color = tint.copy(alpha = 0.20f),
                radius = size.minDimension / 2f - arcInset,
                style = style,
            )
            if (!expired) {
                val angle = 360f * (progress ?: 0f)
                when {
                    angle >= 359.9f -> rotate(-90f) {
                        drawCircle(sweep, radius = size.minDimension / 2f - arcInset, style = style)
                    }
                    angle > 0f -> rotate(-90f) {
                        drawArc(
                            brush = sweep,
                            startAngle = 0f,
                            sweepAngle = angle,
                            useCenter = false,
                            topLeft = topLeft,
                            size = bounds,
                            style = style,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DispatchStreetTexture(modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    Canvas(modifier) {
        val width = size.width
        val height = size.height
        val road = colors.outline.copy(alpha = 0.14f)
        val lane = colors.outline.copy(alpha = 0.08f)
        val block = colors.secondary.copy(alpha = 0.07f)
        fun point(x: Float, y: Float) = Offset(x * width, y * height)
        repeat(9) { row ->
            val y = row * 0.16f - 0.24f
            drawLine(lane, point(0f, y + 0.36f), point(1f, y), strokeWidth = 0.85.dp.toPx())
        }
        repeat(11) { column ->
            val x = column * 0.12f - 0.24f
            drawLine(lane, point(x, 0f), point(x + 0.24f, 1f), strokeWidth = 0.85.dp.toPx())
        }
        drawLine(road, point(0f, 0.76f), point(1f, 0.11f), strokeWidth = 2.5.dp.toPx())
        drawLine(road, point(0.13f, 0f), point(0.5f, 1f), strokeWidth = 2.dp.toPx())
        drawLine(road, point(0.66f, 0f), point(0.96f, 1f), strokeWidth = 2.dp.toPx())
        rotate(-14f, pivot = point(0.14f, 0.35f)) {
            drawRoundRect(block, topLeft = point(0.08f, 0.28f), size = Size(width * 0.12f, height * 0.14f))
        }
        rotate(-20f, pivot = point(0.9f, 0.62f)) {
            drawRoundRect(block, topLeft = point(0.85f, 0.56f), size = Size(width * 0.1f, height * 0.12f))
        }
        drawRect(Brush.verticalGradient(0f to colors.surfaceContainerLow.copy(alpha = 0.16f), 1f to colors.surfaceContainerLow))
    }
}

private fun countdownDisplayText(seconds: Long): String =
    if (seconds < 60) "$seconds s" else "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}"

private fun countdownAccessibilityText(seconds: Long, french: Boolean): String {
    val minutes = seconds / 60
    val remainder = seconds % 60
    val minuteWord = if (minutes == 1L) "minute" else "minutes"
    val secondWord = when {
        french && remainder == 1L -> "seconde"
        french -> "secondes"
        remainder == 1L -> "second"
        else -> "seconds"
    }
    val time = when {
        minutes == 0L -> "$remainder $secondWord"
        remainder == 0L -> "$minutes $minuteWord"
        else -> "$minutes $minuteWord $remainder $secondWord"
    }
    return if (french) "$time pour accepter" else "$time left to accept"
}
