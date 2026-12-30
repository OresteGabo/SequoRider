package dev.orestegabo.sequorider.core.missions

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal actual fun rememberRiderOfflineActionStore(): RiderOfflineActionStore {
    val context = LocalContext.current.applicationContext
    val preview = LocalInspectionMode.current
    return remember(context, preview) {
        StoredRiderOfflineActionStore(
            if (preview) MemoryRiderOfflineActionStorage() else AndroidRiderOfflineActionStorage(context),
        )
    }
}

private class AndroidRiderOfflineActionStorage(context: Context) : RiderOfflineActionStorage {
    private val preferences by lazy {
        EncryptedSharedPreferences.create(
            context,
            "sequo_rider_offline_actions",
            MasterKey.Builder(context, "sequo_rider_offline_actions_key").setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    }

    override suspend fun read(accountId: String): String? = withContext(Dispatchers.IO) {
        preferences.getString(accountId, null)
    }

    override suspend fun write(accountId: String, value: String?) = withContext(Dispatchers.IO) {
        val editor = preferences.edit()
        if (value == null) editor.remove(accountId) else editor.putString(accountId, value)
        check(editor.commit()) { "Could not save offline action status." }
    }
}
