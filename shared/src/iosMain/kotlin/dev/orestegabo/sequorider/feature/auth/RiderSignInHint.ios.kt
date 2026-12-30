package dev.orestegabo.sequorider.feature.auth

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalInspectionMode
import dev.orestegabo.sequorider.core.auth.AuthKeychainStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal actual fun rememberRiderSignInHint(): RiderSignInHint {
    val preview = LocalInspectionMode.current
    return remember(preview) {
        RiderSignInHint(if (preview) PreviewRiderSignInHintStorage else IosRiderSignInHintStorage())
    }
}

private class IosRiderSignInHintStorage : RiderSignInHintStorage {
    private val keychain = AuthKeychainStore(service = "dev.orestegabo.sequorider.sign-in-hint")

    override suspend fun read(): String? = withContext(Dispatchers.Default) { keychain.get(Item) }

    override suspend fun write(value: String) = withContext(Dispatchers.Default) { keychain.save(Item, value) }

    private companion object {
        const val Item = "returning_google"
    }
}
