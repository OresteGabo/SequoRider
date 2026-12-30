package dev.orestegabo.sequorider

import dev.orestegabo.sequorider.core.missions.MemoryRiderOfflineActionStorage
import dev.orestegabo.sequorider.core.missions.RiderOfflineAction
import dev.orestegabo.sequorider.core.missions.RiderOfflineActionKind
import dev.orestegabo.sequorider.core.missions.RiderOfflineActionPhase
import dev.orestegabo.sequorider.core.missions.StoredRiderOfflineActionStore
import dev.orestegabo.sequorider.model.DemoRiderData
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RiderOfflineActionStoreTest {
    private val marker = RiderOfflineAction(
        kind = RiderOfflineActionKind.HOME_DELIVERY,
        courierId = "fixture-courier",
        missionId = "fixture-mission",
        assignmentAttempt = 2L,
        pickupAt = "2026-12-30T12:00:00Z",
        idempotencyKey = "fixture-mission-deliver",
    )

    @Test
    fun restoresOnlyMetadataForTheSameAccountAndClearsItIndependently() = runBlocking<Unit> {
        val storage = MemoryRiderOfflineActionStorage()
        val original = StoredRiderOfflineActionStore(storage)
        val pending = marker.copy(phase = RiderOfflineActionPhase.MAY_HAVE_BEEN_SENT)
        assertTrue(original.enqueue("account-a", marker))
        assertTrue(original.enqueue("account-b", marker))
        assertTrue(original.update("account-a", marker, pending))
        val reopened = StoredRiderOfflineActionStore(storage)
        assertEquals(listOf(pending), reopened.read("account-a"))
        assertEquals(listOf(marker), reopened.read("account-b"))
        assertEquals(emptyList(), reopened.read("unrelated-account"))

        val fields = Json.parseToJsonElement(checkNotNull(storage.read("account-a"))).jsonArray.single().jsonObject.keys
        assertEquals(setOf("kind", "missionId", "courierId", "assignmentAttempt", "pickupAt", "idempotencyKey", "phase"), fields)
        reopened.clear("account-a")
        assertNull(storage.read("account-a"))
        assertEquals(listOf(marker), reopened.read("account-b"))
    }

    @Test
    fun exactRetryKeepsLaterPhaseAndStaleResultsCannotChangeIt() = runBlocking<Unit> {
        val store = StoredRiderOfflineActionStore(MemoryRiderOfflineActionStorage())
        val sent = marker.copy(phase = RiderOfflineActionPhase.MAY_HAVE_BEEN_SENT)
        val needsReentry = marker.copy(phase = RiderOfflineActionPhase.NEEDS_REENTRY)
        assertTrue(store.enqueue("account", marker))
        assertTrue(store.update("account", marker, sent))
        assertTrue(store.enqueue("account", marker))
        assertEquals(listOf(sent), store.read("account"))
        assertFalse(store.remove("account", marker))
        assertFalse(store.update("account", marker, needsReentry))
        assertFailsWith<IllegalArgumentException> {
            store.update("account", sent, sent.copy(idempotencyKey = "different-operation"))
        }
        assertTrue(store.update("account", sent, needsReentry))
        assertTrue(store.remove("account", needsReentry))
        assertEquals(emptyList(), store.read("account"))
    }

    @Test
    fun cannotRecordTwoActionsForOneAssignmentEvenFromSeparateWorkspaceInstances() = runBlocking<Unit> {
        val storage = MemoryRiderOfflineActionStorage()
        val firstWorkspace = StoredRiderOfflineActionStore(storage)
        val secondWorkspace = StoredRiderOfflineActionStore(storage)
        val incident = marker.copy(
            kind = RiderOfflineActionKind.INCIDENT,
            idempotencyKey = "fixture-mission-problem-at-revision",
            expectedUpdatedAt = "2026-12-30T12:01:00Z",
        )
        val outcomes = listOf(
            async { firstWorkspace.enqueue("account", marker) },
            async { secondWorkspace.enqueue("account", incident) },
        ).awaitAll()
        assertEquals(1, outcomes.count { it })
        val recorded = firstWorkspace.read("account").single()
        assertTrue(recorded == marker || recorded == incident)

        val reassigned = incident.copy(assignmentAttempt = 3L, pickupAt = "2026-12-30T12:20:00Z")
        assertTrue(secondWorkspace.enqueue("account", reassigned))
        assertEquals(listOf(recorded, reassigned), secondWorkspace.read("account"))
    }

    @Test
    fun matchesOnlyTheExactCourierAssignmentAndPickup() {
        val mission = DemoRiderData.missions.first().copy(
            id = marker.missionId,
            courierId = marker.courierId,
            assignmentAttempt = marker.assignmentAttempt,
            pickupAt = marker.pickupAt,
        )
        assertTrue(marker.matchesAssignment(mission))
        assertFalse(marker.matchesAssignment(mission.copy(id = "other-mission")))
        assertFalse(marker.matchesAssignment(mission.copy(courierId = "other-rider")))
        assertFalse(marker.matchesAssignment(mission.copy(assignmentAttempt = 3L)))
        assertFalse(marker.matchesAssignment(mission.copy(pickupAt = "2026-12-30T12:10:00Z")))
        assertFalse(marker.matchesAssignment(mission.copy(assignmentAttempt = null, pickupAt = null)))
    }
}
