package dev.orestegabo.sequorider.platform

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.window.DialogProperties

internal const val RiderApplicationDocumentLimit = 1024 * 1024
internal const val RiderApplicationDocumentTotalLimit = 4 * RiderApplicationDocumentLimit
internal const val RiderApplicationDocumentCountLimit = 3
internal const val RiderApplicationInitialDocumentCountLimit = 4
internal const val RiderApplicationJpegContentType = "image/jpeg"

internal class RiderApplicationDocument(
    val name: String,
    val contentType: String,
    val bytes: ByteArray,
)

internal sealed interface RiderApplicationCameraResult {
    data class Captured(val document: RiderApplicationDocument) : RiderApplicationCameraResult
    data object Cancelled : RiderApplicationCameraResult
    data object PermissionDenied : RiderApplicationCameraResult
    data object Unavailable : RiderApplicationCameraResult
    data object TooLarge : RiderApplicationCameraResult
    data object Failed : RiderApplicationCameraResult
}

@Composable
internal expect fun rememberRiderApplicationCamera(
    captureHint: String? = null,
    onResult: (RiderApplicationCameraResult) -> Unit,
): () -> Unit

internal expect fun riderVerificationPreviewProperties(): DialogProperties

@Composable
internal expect fun rememberRiderApplicationPhotoPreview(document: RiderApplicationDocument): ImageBitmap?

internal fun RiderApplicationDocument.isRiderCameraJpeg(): Boolean =
    contentType == RiderApplicationJpegContentType && bytes.size <= RiderApplicationDocumentLimit && isRiderApplicationJpeg(bytes)

// Keep the initial image large enough for small printed text, even when reducing the JPEG quality.
private val riderCameraEdges = listOf(2000, 1800, 1600)
private val riderCameraQualities = listOf(92, 88, 84, 80)

internal inline fun <Frame, Jpeg> compactRiderCameraJpeg(
    sourceEdge: Int,
    render: (edge: Int) -> Frame,
    encode: (frame: Frame, quality: Int) -> Jpeg,
    byteCount: (Jpeg) -> Long,
    release: (Frame) -> Unit = {},
): Jpeg? {
    if (sourceEdge <= 0) return null
    for (edge in riderCameraEdges.map { minOf(sourceEdge, it) }.distinct()) {
        val frame = render(edge)
        try {
            for (quality in riderCameraQualities) {
                val jpeg = encode(frame, quality)
                if (byteCount(jpeg) in 1L..RiderApplicationDocumentLimit.toLong()) return jpeg
            }
        } finally {
            release(frame)
        }
    }
    return null
}

internal fun riderCameraDocument(jpeg: ByteArray): RiderApplicationCameraResult {
    if (jpeg.size > RiderApplicationDocumentLimit) return RiderApplicationCameraResult.TooLarge
    if (!isRiderApplicationJpeg(jpeg)) return RiderApplicationCameraResult.Failed
    return RiderApplicationCameraResult.Captured(RiderApplicationDocument("document.jpg", RiderApplicationJpegContentType, jpeg))
}

internal fun isRiderApplicationJpeg(bytes: ByteArray): Boolean =
    bytes.size >= 5 && bytes[0] == 0xff.toByte() && bytes[1] == 0xd8.toByte() && bytes[2] == 0xff.toByte() &&
        bytes[bytes.lastIndex - 1] == 0xff.toByte() && bytes.last() == 0xd9.toByte()
