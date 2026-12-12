package dev.orestegabo.sequorider.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import platform.Foundation.NSUserDefaults
import platform.Network.nw_path_get_status
import platform.Network.nw_path_monitor_cancel
import platform.Network.nw_path_monitor_create
import platform.Network.nw_path_monitor_set_queue
import platform.Network.nw_path_monitor_set_update_handler
import platform.Network.nw_path_monitor_start
import platform.Network.nw_path_status_satisfied
import platform.darwin.dispatch_get_main_queue

@Composable
internal actual fun rememberRiderActiveMissionStore(): RiderActiveMissionStore = remember {
    val preferences = NSUserDefaults.standardUserDefaults
    object : RiderActiveMissionStore {
        override fun read(accountId: String): String? = preferences.stringForKey(riderActiveMissionKey(accountId))

        override fun write(accountId: String, missionId: String?) {
            preferences.setObject(missionId, forKey = riderActiveMissionKey(accountId))
        }
    }
}

@OptIn(ExperimentalForeignApi::class)
@Composable
internal actual fun rememberRiderConnectivity(): Flow<Boolean> = remember {
    callbackFlow {
        val monitor = nw_path_monitor_create()
        if (monitor == null) {
            close()
            return@callbackFlow
        }
        nw_path_monitor_set_queue(monitor, dispatch_get_main_queue())
        nw_path_monitor_set_update_handler(monitor) { path ->
            trySend(nw_path_get_status(path) == nw_path_status_satisfied)
        }
        nw_path_monitor_start(monitor)
        awaitClose { nw_path_monitor_cancel(monitor) }
    }.distinctUntilChanged()
}
