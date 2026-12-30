package dev.orestegabo.sequorider.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import dev.orestegabo.sequo.design.SequoLightColors
import dev.orestegabo.sequo.design.SequoDarkColors
import dev.orestegabo.sequo.design.SequoTypography
import dev.orestegabo.sequo.design.SequoThemeShapes

enum class SequoContrast {
    Normal,
    Medium,
    High,
}

@Composable
fun SequoTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    contrast: SequoContrast = SequoContrast.Normal,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (contrast == SequoContrast.Normal) {
        if (darkTheme) SequoDarkColors else RiderLightColors
    } else {
        // Retain Rider's supported accessibility palettes for callers requesting extra contrast.
        sequoColorScheme(darkTheme = darkTheme, contrast = contrast)
    }
    val semanticColors = if (darkTheme) {
        sequoSemanticColorsDark
    } else {
        sequoSemanticColorsLight
    }

    CompositionLocalProvider(LocalSequoSemanticColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = SequoTypography,
            shapes = SequoThemeShapes,
            content = content,
        )
    }
}

// Warm surfaces and deep green keep the working screens readable in daylight.
private val RiderLightColors = SequoLightColors.copy(
    primary = Color(0xFF214D3A),
    primaryContainer = Color(0xFFE0EEE4),
    onPrimaryContainer = Color(0xFF173F2D),
    background = Color(0xFFF7F6F1),
    onBackground = Color(0xFF1A201C),
    onSurface = Color(0xFF1A201C),
    onSurfaceVariant = Color(0xFF505951),
    surfaceVariant = Color(0xFFE7EAE1),
    surfaceBright = Color(0xFFFCFBF8),
    surfaceContainerLow = Color(0xFFF3F3EB),
    surfaceContainer = Color(0xFFEEEEE5),
    surfaceContainerHigh = Color(0xFFE8ECE3),
    surfaceContainerHighest = Color(0xFFE2E8DF),
    outline = Color(0xFF747C73),
    outlineVariant = Color(0xFFD4D7CE),
)
