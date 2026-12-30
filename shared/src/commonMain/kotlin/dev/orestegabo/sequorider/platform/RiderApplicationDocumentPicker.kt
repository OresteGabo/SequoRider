package dev.orestegabo.sequorider.platform

import androidx.compose.runtime.Composable

internal const val RiderApplicationDocumentLimit = 5 * 1024 * 1024
internal const val RiderApplicationDocumentTotalLimit = 8 * 1024 * 1024
internal const val RiderApplicationDocumentCountLimit = 3

internal class RiderApplicationDocument(
    val name: String,
    val contentType: String,
    val bytes: ByteArray,
)

internal sealed interface RiderApplicationDocumentResult {
    data class Picked(val document: RiderApplicationDocument) : RiderApplicationDocumentResult
    data object Cancelled : RiderApplicationDocumentResult
    data object TooLarge : RiderApplicationDocumentResult
    data object Unsupported : RiderApplicationDocumentResult
    data object Failed : RiderApplicationDocumentResult
}

@Composable
internal expect fun rememberRiderApplicationDocumentPicker(
    onResult: (RiderApplicationDocumentResult) -> Unit,
): () -> Unit

internal fun riderApplicationDocument(
    name: String?,
    bytes: ByteArray,
    size: Int,
): RiderApplicationDocumentResult {
    if (size > RiderApplicationDocumentLimit) return RiderApplicationDocumentResult.TooLarge
    fun matches(vararg signature: Int): Boolean =
        size >= signature.size && signature.indices.all { (bytes[it].toInt() and 0xff) == signature[it] }

    val (contentType, extension) = when {
        matches(0x25, 0x50, 0x44, 0x46, 0x2d) -> "application/pdf" to "pdf"
        matches(0xff, 0xd8, 0xff) -> "image/jpeg" to "jpg"
        matches(0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a) -> "image/png" to "png"
        else -> return RiderApplicationDocumentResult.Unsupported
    }
    val stem = name.orEmpty().substringAfterLast('/').substringAfterLast('\\').substringBeforeLast('.')
        .filter { it.isLetterOrDigit() || it in " _-" }.trim().take(80).ifBlank { "document" }
    return RiderApplicationDocumentResult.Picked(
        RiderApplicationDocument("$stem.$extension", contentType, bytes.copyOf(size)),
    )
}
