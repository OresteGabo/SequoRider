package dev.orestegabo.sequorider.platform

import androidx.compose.runtime.Composable
import kotlinx.coroutines.flow.Flow

/** Local navigation preference. The server still supplies the route and verifies the assignment. */
internal interface RiderActiveMissionStore {
    fun read(accountId: String): String?
    fun write(accountId: String, missionId: String?)
}

internal fun riderActiveMissionKey(accountId: String): String = "sequorider.activeMission.$accountId"

@Composable
internal expect fun rememberRiderActiveMissionStore(): RiderActiveMissionStore

/** A foreground collection observes network availability. It does not confirm API reachability. */
@Composable
internal expect fun rememberRiderConnectivity(): Flow<Boolean>
