package dev.orestegabo.sequorider.ui.navigation

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.isSpecified

internal fun TextStyle.withLargerGuidanceText(enabled: Boolean): TextStyle {
    if (!enabled) return this
    return copy(
        fontSize = if (fontSize.isSpecified) fontSize * GuidanceTextScale else fontSize,
        lineHeight = if (lineHeight.isSpecified) lineHeight * GuidanceTextScale else lineHeight,
    )
}

private const val GuidanceTextScale = 1.25f
