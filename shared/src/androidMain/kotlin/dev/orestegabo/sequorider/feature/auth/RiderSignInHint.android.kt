package dev.orestegabo.sequorider.feature.auth

import android.content.Context
import android.util.AtomicFile
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal actual fun rememberRiderSignInHint(): RiderSignInHint {
    val context = LocalContext.current.applicationContext
    val preview = LocalInspectionMode.current
    return remember(context, preview) {
        RiderSignInHint(if (preview) PreviewRiderSignInHintStorage else AndroidRiderSignInHintStorage(context))
    }
}

private class AndroidRiderSignInHintStorage(context: Context) : RiderSignInHintStorage {
    private val file = AtomicFile(File(context.noBackupFilesDir, "rider_sign_in_hint"))

    override suspend fun read(): String? = withContext(Dispatchers.IO) {
        file.openRead().use { input ->
            if (input.channel.size() in 1L..MaxSignInHintBytes) input.readBytes().decodeToString() else null
        }
    }

    override suspend fun write(value: String) = withContext(Dispatchers.IO) {
        val output = file.startWrite()
        try {
            output.write(value.encodeToByteArray())
            file.finishWrite(output)
        } catch (failure: Throwable) {
            file.failWrite(output)
            throw failure
        }
    }

    private companion object {
        const val MaxSignInHintBytes = 32L
    }
}
