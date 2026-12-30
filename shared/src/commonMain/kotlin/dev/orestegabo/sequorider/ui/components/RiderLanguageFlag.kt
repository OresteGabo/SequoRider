package dev.orestegabo.sequorider.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Composable
internal fun RiderLanguageFlag(english: Boolean, alpha: Float = 1f) {
    Canvas(Modifier.size(width = 22.dp, height = 16.dp).clip(RoundedCornerShape(8.dp))) {
        if (english) {
            val white = Color.White.copy(alpha = alpha)
            val red = Color(0xFFC8102E).copy(alpha = alpha)
            val topRight = Offset(size.width, 0f)
            val bottomLeft = Offset(0f, size.height)
            val bottomRight = Offset(size.width, size.height)
            drawRect(Color(0xFF163B7A).copy(alpha = alpha))
            drawLine(white, Offset.Zero, bottomRight, strokeWidth = 5.dp.toPx())
            drawLine(white, topRight, bottomLeft, strokeWidth = 5.dp.toPx())
            drawLine(red, Offset.Zero, bottomRight, strokeWidth = 2.dp.toPx())
            drawLine(red, topRight, bottomLeft, strokeWidth = 2.dp.toPx())
            val whiteWidth = 5.dp.toPx()
            val redWidth = 2.8.dp.toPx()
            drawRect(white, Offset(center.x - whiteWidth / 2f, 0f), Size(whiteWidth, size.height))
            drawRect(white, Offset(0f, center.y - whiteWidth / 2f), Size(size.width, whiteWidth))
            drawRect(red, Offset(center.x - redWidth / 2f, 0f), Size(redWidth, size.height))
            drawRect(red, Offset(0f, center.y - redWidth / 2f), Size(size.width, redWidth))
        } else {
            val stripe = Size(size.width / 3f, size.height)
            drawRect(Color(0xFF1B3F8B).copy(alpha = alpha), size = stripe)
            drawRect(Color.White.copy(alpha = alpha), Offset(stripe.width, 0f), stripe)
            drawRect(Color(0xFFE23D3D).copy(alpha = alpha), Offset(stripe.width * 2f, 0f), stripe)
        }
    }
}
