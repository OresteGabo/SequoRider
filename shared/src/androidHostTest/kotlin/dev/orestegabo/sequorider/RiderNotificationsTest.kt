package dev.orestegabo.sequorider

import com.sun.net.httpserver.HttpServer
import dev.orestegabo.sequorider.core.notifications.RiderNotificationDeliveryDto
import dev.orestegabo.sequorider.core.notifications.RiderNotificationInboxLimit
import dev.orestegabo.sequorider.core.notifications.RiderNotificationMessageDto
import dev.orestegabo.sequorider.core.notifications.RiderNotificationsApiClient
import dev.orestegabo.sequorider.core.notifications.inboxMayHaveUnreadNotifications
import dev.orestegabo.sequorider.core.notifications.toDomain
import dev.orestegabo.sequorider.model.RiderNotificationEventType
import dev.orestegabo.sequorider.model.RiderNotificationMissionTarget
import dev.orestegabo.sequorider.model.RiderNotificationPreferenceEventType
import java.net.InetSocketAddress
import java.util.concurrent.atomic.AtomicReference
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

class RiderNotificationsTest {
    @Test
    fun riderLinksRequireMatchingMissionMetadataAndAnOfferAttempt() {
        val offer = RiderNotificationMessageDto(
            id = "notification-fixture",
            eventId = "offer-fixture",
            recipientUserId = "rider-fixture",
            appFamily = "SEQUO_RIDER",
            eventType = "RIDER_MISSION_OFFERED",
            severity = "ACTION_REQUIRED",
            title = "New delivery mission",
            body = "A delivery mission is available.",
            createdAt = "2026-12-10T09:00:00Z",
            actionUrl = "sequo://rider/missions/mission-fixture",
            payload = """{"missionId":"mission-fixture","offerAttempt":4}""",
            deliveries = listOf(RiderNotificationDeliveryDto("IN_APP")),
        )
        val target = RiderNotificationMissionTarget("mission-fixture", 4)
        assertEquals(target, offer.toDomain().missionTarget)
        assertTrue(offer.toDomain().showsUnreadBadge)
        assertFalse(offer.copy(deliveries = emptyList()).toDomain().showsUnreadBadge)
        assertFalse(offer.copy(archivedAt = offer.createdAt).toDomain().showsUnreadBadge)
        assertNull(offer.copy(appFamily = "SEQUO_CUSTOMER").toDomain().missionTarget)
        assertNull(offer.copy(actionUrl = "https://example.invalid/rider/missions/mission-fixture").toDomain().missionTarget)
        assertNull(offer.copy(payload = """{"missionId":"wrong-mission","offerAttempt":4}""").toDomain().missionTarget)
        val update = offer.copy(eventType = "RIDER_MISSION_UPDATED", payload = """{"missionId":"mission-fixture"}""")
        assertEquals(RiderNotificationMissionTarget("mission-fixture"), update.toDomain().missionTarget)
        assertNull(update.copy(eventType = offer.eventType).toDomain().missionTarget)
        val unknown = offer.copy(eventType = "FUTURE_EVENT").toDomain()
        assertEquals(RiderNotificationEventType.OTHER, unknown.eventType)
        assertNull(unknown.missionTarget)
        val previouslyRead = offer.copy(readAt = offer.createdAt).toDomain()
        assertFalse(listOf(previouslyRead).inboxMayHaveUnreadNotifications())
        val fullPage = List(RiderNotificationInboxLimit) { index -> previouslyRead.copy(id = "read-$index") }
        assertTrue(fullPage.inboxMayHaveUnreadNotifications())
    }

    @Test
    fun markAllReadUsesTheDedicatedRiderEndpointWithoutIndividualMessages() = runBlocking {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val request = AtomicReference<List<String?>>()
        val path = "/api/notifications/inbox/rider/read-all"
        server.createContext(path) { exchange ->
            exchange.use {
                request.set(listOf(it.requestMethod, it.requestURI.toString(), it.requestHeaders.getFirst("Authorization"),
                    it.requestBody.bufferedReader().use { body -> body.readText() }))
                it.sendResponseHeaders(204, -1)
            }
        }
        server.start()
        val client = RiderNotificationsApiClient("http://127.0.0.1:${server.address.port}", { "rider-fixture" })
        try {
            client.markAllRead()
            assertEquals(listOf("PATCH", path, "Bearer rider-fixture", ""), request.get())
        } finally {
            client.close()
            server.stop(0)
        }
    }

    @Test
    fun clientRequestsTheRiderInboxAndSavesTheEffectivePreferenceScope() = runBlocking {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val inboxQuery = AtomicReference<String>()
        val requestBody = AtomicReference<String>()
        val preferencePath = "/api/notifications/preferences/SEQUO_RIDER"
        val effective = """{"appFamily":"SEQUO_RIDER","eventType":"RIDER_MISSION_OFFERED","pushEnabled":false,"inAppEnabled":true}"""
        server.createContext("/api/notifications/inbox") { exchange ->
            inboxQuery.set(exchange.requestURI.rawQuery)
            val body = "[]".toByteArray()
            exchange.responseHeaders.set("Content-Type", "application/json")
            exchange.sendResponseHeaders(200, body.size.toLong())
            exchange.responseBody.use { it.write(body) }
        }
        server.createContext(preferencePath) { exchange ->
            val response = if (exchange.requestMethod == "PUT") {
                requestBody.set(exchange.requestBody.bufferedReader().use { it.readText() })
                effective.replace("\"inAppEnabled\":true", "\"inAppEnabled\":false")
            } else effective
            val body = response.toByteArray()
            exchange.responseHeaders.set("Content-Type", "application/json")
            exchange.sendResponseHeaders(200, body.size.toLong())
            exchange.responseBody.use { it.write(body) }
        }
        server.start()
        val client = RiderNotificationsApiClient("http://127.0.0.1:${server.address.port}", { "rider-fixture" })
        try {
            assertTrue(client.inbox().isEmpty())
            assertTrue("appFamily=SEQUO_RIDER" in inboxQuery.get().split('&'))
            val initial = client.effectivePreference("RIDER_MISSION_OFFERED")
            assertEquals(RiderNotificationPreferenceEventType.RIDER_MISSION_OFFERED, initial.eventType)
            assertTrue(initial.inAppEnabled)
            assertFalse(client.savePreference(initial.copy(inAppEnabled = false)).inAppEnabled)
            val body = Json.parseToJsonElement(requestBody.get()).jsonObject
            assertEquals("RIDER_MISSION_OFFERED", body.getValue("eventType").jsonPrimitive.content)
            assertEquals("false", body.getValue("inAppEnabled").jsonPrimitive.content)
            assertEquals("false", body.getValue("smsEnabled").jsonPrimitive.content)
        } finally {
            client.close()
            server.stop(0)
        }
    }
}
