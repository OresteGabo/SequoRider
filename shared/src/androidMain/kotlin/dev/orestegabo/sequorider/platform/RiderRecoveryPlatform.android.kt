package dev.orestegabo.sequorider.platform

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow

@Composable
internal actual fun rememberRiderActiveMissionStore(): RiderActiveMissionStore {
    val context = LocalContext.current.applicationContext
    return remember(context) {
        val preferences = context.getSharedPreferences("sequo_rider_active_mission", Context.MODE_PRIVATE)
        object : RiderActiveMissionStore {
            override fun read(accountId: String): String? = preferences.getString(riderActiveMissionKey(accountId), null)

            override fun write(accountId: String, missionId: String?) {
                preferences.edit().putString(riderActiveMissionKey(accountId), missionId).apply()
            }
        }
    }
}

@Composable
internal actual fun rememberRiderConnectivity(): Flow<Boolean> {
    val context = LocalContext.current.applicationContext
    return remember(context) {
        val manager = context.getSystemService(ConnectivityManager::class.java)
        if (manager == null) emptyFlow() else callbackFlow {
            val callback = object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    trySend(true)
                }

                override fun onLost(network: Network) {
                    trySend(false)
                }
            }
            try {
                if (manager.activeNetwork == null) trySend(false)
                manager.registerDefaultNetworkCallback(callback)
            } catch (_: SecurityException) {
                close()
                return@callbackFlow
            }
            awaitClose { manager.unregisterNetworkCallback(callback) }
        }.distinctUntilChanged()
    }
}
