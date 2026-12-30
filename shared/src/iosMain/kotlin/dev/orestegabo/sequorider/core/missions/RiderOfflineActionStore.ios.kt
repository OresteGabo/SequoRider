package dev.orestegabo.sequorider.core.missions

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalInspectionMode
import dev.orestegabo.sequorider.core.auth.AuthKeychainStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal actual fun rememberRiderOfflineActionStore(): RiderOfflineActionStore {
    val preview = LocalInspectionMode.current
    return remember(preview) {
        StoredRiderOfflineActionStore(
            if (preview) MemoryRiderOfflineActionStorage() else IosRiderOfflineActionStorage(),
        )
    }
}

private class IosRiderOfflineActionStorage : RiderOfflineActionStorage {
    private val keychain = AuthKeychainStore(service = "dev.orestegabo.sequorider.offline-actions")

    override suspend fun read(accountId: String): String? = withContext(Dispatchers.Default) {
        keychain.get(accountId)
    }

    override suspend fun write(accountId: String, value: String?) = withContext(Dispatchers.Default) {
        if (value == null) keychain.clear(accountId) else keychain.save(accountId, value)
    }
}
