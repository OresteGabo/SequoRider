package dev.orestegabo.sequorider.core.missions

import androidx.compose.runtime.Composable
import dev.orestegabo.sequorider.model.RiderMission
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
internal enum class RiderOfflineActionKind { HOME_DELIVERY, INCIDENT }

@Serializable
internal enum class RiderOfflineActionPhase { QUEUED, MAY_HAVE_BEEN_SENT, NEEDS_REENTRY }

/** An operation receipt to reconcile after reconnect. Proof, including a PIN, notes and photos, is never stored here. */
@Serializable
internal data class RiderOfflineAction(
    val kind: RiderOfflineActionKind,
    val missionId: String,
    val courierId: String,
    val assignmentAttempt: Long?,
    val pickupAt: String?,
    val idempotencyKey: String,
    val expectedUpdatedAt: String? = null,
    val phase: RiderOfflineActionPhase = RiderOfflineActionPhase.QUEUED,
    val roadside: Boolean = false,
) {
    init {
        val awaitingPickup = roadside && kind == RiderOfflineActionKind.INCIDENT && pickupAt == null &&
            assignmentAttempt != null && !expectedUpdatedAt.isNullOrBlank()
        require(missionId.isNotBlank() && courierId.isNotBlank() && idempotencyKey.isNotBlank() &&
            (!pickupAt.isNullOrBlank() || awaitingPickup)
        ) { "An offline action needs a confirmed assignment and operation identity." }
    }

    fun matchesAssignment(mission: RiderMission): Boolean = missionId == mission.id && courierId == mission.courierId &&
        assignmentAttempt == mission.assignmentAttempt && pickupAt == mission.pickupAt

    internal fun sameAssignment(other: RiderOfflineAction): Boolean = missionId == other.missionId &&
        courierId == other.courierId && assignmentAttempt == other.assignmentAttempt && pickupAt == other.pickupAt

    internal fun sameOperation(other: RiderOfflineAction): Boolean = copy(phase = other.phase) == other
}

internal interface RiderOfflineActionStore {
    suspend fun read(accountId: String): List<RiderOfflineAction>

    /** Keeps one operation per exact assignment. An exact retry leaves any recorded phase intact. */
    suspend fun enqueue(accountId: String, action: RiderOfflineAction): Boolean

    /** A stale notification or response cannot change a different operation or a more recent phase. */
    suspend fun update(accountId: String, expected: RiderOfflineAction, replacement: RiderOfflineAction): Boolean

    suspend fun remove(accountId: String, expected: RiderOfflineAction): Boolean
    suspend fun clear(accountId: String)
}

@Composable
internal expect fun rememberRiderOfflineActionStore(): RiderOfflineActionStore

internal interface RiderOfflineActionStorage {
    suspend fun read(accountId: String): String?
    suspend fun write(accountId: String, value: String?)
}

/** Serializes read-modify-write operations across Rider workspaces in the same process. */
internal class StoredRiderOfflineActionStore(private val storage: RiderOfflineActionStorage) : RiderOfflineActionStore {
    override suspend fun read(accountId: String): List<RiderOfflineAction> = storageLock.withLock {
        readActions(accountId)
    }

    override suspend fun enqueue(accountId: String, action: RiderOfflineAction): Boolean = storageLock.withLock {
        val current = readActions(accountId)
        val existing = current.firstOrNull(action::sameAssignment)
        if (existing != null) return@withLock existing.sameOperation(action)
        writeActions(accountId, current + action)
        true
    }

    override suspend fun update(accountId: String, expected: RiderOfflineAction, replacement: RiderOfflineAction): Boolean =
        storageLock.withLock {
            require(expected.sameOperation(replacement)) { "An offline action update cannot change its operation identity." }
            val current = readActions(accountId)
            if (expected !in current) return@withLock false
            writeActions(accountId, current.map { if (it == expected) replacement else it })
            true
        }

    override suspend fun remove(accountId: String, expected: RiderOfflineAction): Boolean = storageLock.withLock {
        val current = readActions(accountId)
        if (expected !in current) return@withLock false
        writeActions(accountId, current - expected)
        true
    }

    override suspend fun clear(accountId: String) = storageLock.withLock { writeActions(accountId, emptyList()) }

    private suspend fun readActions(accountId: String): List<RiderOfflineAction> {
        require(accountId.isNotBlank()) { "An offline action needs an account." }
        return storage.read(accountId)?.let { Json.decodeFromString<List<RiderOfflineAction>>(it) }.orEmpty()
    }

    private suspend fun writeActions(accountId: String, actions: List<RiderOfflineAction>) {
        require(accountId.isNotBlank()) { "An offline action needs an account." }
        storage.write(accountId, actions.takeIf { it.isNotEmpty() }?.let { Json.encodeToString(it) })
    }

    private companion object {
        val storageLock = Mutex()
    }
}

internal class MemoryRiderOfflineActionStorage : RiderOfflineActionStorage {
    private val records = mutableMapOf<String, String>()

    override suspend fun read(accountId: String): String? = records[accountId]

    override suspend fun write(accountId: String, value: String?) {
        if (value == null) records.remove(accountId) else records[accountId] = value
    }
}
