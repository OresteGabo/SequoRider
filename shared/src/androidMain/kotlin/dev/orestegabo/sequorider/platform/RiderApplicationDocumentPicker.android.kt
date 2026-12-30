package dev.orestegabo.sequorider.platform

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal actual fun rememberRiderApplicationDocumentPicker(
    onResult: (RiderApplicationDocumentResult) -> Unit,
): () -> Unit {
    val resolver = LocalContext.current.contentResolver
    val scope = rememberCoroutineScope()
    val resultHandler by rememberUpdatedState(onResult)
    var busy by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        scope.launch {
            try {
                val result = if (uri == null) RiderApplicationDocumentResult.Cancelled else withContext(Dispatchers.IO) {
                    loadRiderApplicationDocument(resolver, uri)
                }
                resultHandler(result)
            } finally {
                busy = false
            }
        }
    }
    return {
        if (!busy) {
            busy = true
            try {
                launcher.launch(arrayOf("application/pdf", "image/jpeg", "image/png"))
            } catch (_: Exception) {
                busy = false
                resultHandler(RiderApplicationDocumentResult.Failed)
            }
        }
    }
}

private fun loadRiderApplicationDocument(resolver: ContentResolver, uri: Uri): RiderApplicationDocumentResult {
    if (uri.scheme != ContentResolver.SCHEME_CONTENT) return RiderApplicationDocumentResult.Failed
    return try {
        val name = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) it.getString(0) else null
        }
        resolver.openInputStream(uri)?.use { stream ->
            val bytes = ByteArray(RiderApplicationDocumentLimit + 1)
            var size = 0
            while (size < bytes.size) {
                val read = stream.read(bytes, size, bytes.size - size)
                if (read == -1) break
                if (read == 0) return RiderApplicationDocumentResult.Failed
                size += read
            }
            riderApplicationDocument(name, bytes, size)
        } ?: RiderApplicationDocumentResult.Failed
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        RiderApplicationDocumentResult.Failed
    }
}
