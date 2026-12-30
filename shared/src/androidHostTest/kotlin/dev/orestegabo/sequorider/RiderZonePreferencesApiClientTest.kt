package dev.orestegabo.sequorider

import com.sun.net.httpserver.HttpServer
import dev.orestegabo.sequorider.core.network.RiderActionNeedsRetryException
import dev.orestegabo.sequorider.core.network.RiderRequestSession
import dev.orestegabo.sequorider.core.network.SequoApiException
import dev.orestegabo.sequorider.core.zones.RiderZonePreferencesApiClient
import io.ktor.serialization.JsonConvertException
import java.net.InetSocketAddress
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.LinkedBlockingQueue
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class RiderZonePreferencesApiClientTest {
    @Test
    fun readsTheServerCatalogAndDefaultPreferencesWithoutRiderIds() = runBlocking<Unit> {
        fixture(Reply(200, snapshot(version = 0L))) { client, requests ->
            val state = client.preferences()
            assertEquals(0L, state.version)
            assertTrue(state.disabledZoneIds.isEmpty())
            assertEquals(listOf("west-corridor", "central-corridor"), state.zones.map { it.id })
            assertEquals("Corridor Ouest", state.zones.first().name)
            assertEquals(listOf("Adidogomé", "Sagbado"), state.zones.first().neighborhoods)
            assertEquals(listOf("Bè"), state.zones.last().neighborhoods)
            assertEquals(listOf(Request("GET", "Bearer rider-zones-0", "", "/api/rider/zones/preferences")), requests)
        }
    }

    @Test
    fun savesCompleteVersionedPreferencesAndKeepsServerConflictsObservable() = runBlocking<Unit> {
        val version = 3_000_000_000L
        fixture(
            Reply(200, snapshot(version + 1L, "central-corridor", "west-corridor")),
            Reply(200, snapshot(version + 1L, "central-corridor", "west-corridor")),
            Reply(409, """{"code":"conflict"}"""),
            Reply(400, """{"code":"invalid_request"}"""),
        ) { client, requests ->
            val disabledIds = linkedSetOf("west-corridor", "central-corridor")
            val saved = client.savePreferences(disabledIds, expectedVersion = version)
            assertEquals(version + 1L, saved.version)
            assertEquals(disabledIds, saved.disabledZoneIds)
            assertEquals(saved, client.savePreferences(disabledIds, expectedVersion = version))
            assertEquals(409, assertFailsWith<SequoApiException> {
                client.savePreferences(emptySet(), expectedVersion = version)
            }.statusCode)
            assertEquals(400, assertFailsWith<SequoApiException> {
                client.savePreferences(setOf("unknown-corridor"), expectedVersion = saved.version)
            }.statusCode)

            assertEquals(listOf("PUT", "PUT", "PUT", "PUT"), requests.map { it.method })
            assertTrue(requests.all { it.auth == "Bearer rider-zones-0" })
            val update = Json.parseToJsonElement(
                """{"disabledZoneIds":["central-corridor","west-corridor"],"expectedVersion":$version}""",
            ).jsonObject
            assertEquals(update, Json.parseToJsonElement(requests[0].body).jsonObject)
            assertEquals(update, Json.parseToJsonElement(requests[1].body).jsonObject)
            val clearing = """{"disabledZoneIds":[],"expectedVersion":$version}"""
            assertEquals(Json.parseToJsonElement(clearing), Json.parseToJsonElement(requests[2].body))
        }
    }

    @Test
    fun renewsReadCredentialsAndRequiresExplicitRetryForWrites() = runBlocking<Unit> {
        fixture(
            Reply(401, "{}"),
            Reply(200, snapshot(0L)),
            Reply(401, "{}"),
            Reply(200, snapshot(1L, "west-corridor")),
        ) { client, requests ->
            assertEquals(0L, client.preferences().version)
            val disabledIds = setOf("west-corridor")
            assertFailsWith<RiderActionNeedsRetryException> { client.savePreferences(disabledIds, expectedVersion = 0L) }
            assertEquals(listOf("GET", "GET", "PUT"), requests.map { it.method })
            assertEquals(disabledIds, client.savePreferences(disabledIds, expectedVersion = 0L).disabledZoneIds)
            assertEquals(requests[2].body, requests[3].body)
            assertEquals(listOf(0, 1, 1, 2).map { "Bearer rider-zones-$it" }, requests.map { it.auth })
        }
    }

    @Test
    fun propagatesUnavailableReadsAndDoesNotInventEmptyPreferencesForInvalidResponses() = runBlocking<Unit> {
        fixture(
            Reply(503, "{}"),
            Reply(200, snapshot(0L, "not-in-catalog")),
            Reply(200, """{"zones":[],"disabledZoneIds":[],"version":0}"""),
        ) { client, _ ->
            assertEquals(503, assertFailsWith<SequoApiException> { client.preferences() }.statusCode)
            assertFailsWith<JsonConvertException> { client.preferences() }
            assertTrue(client.preferences().zones.isEmpty())
        }
    }

    private suspend fun fixture(
        vararg replies: Reply,
        test: suspend (RiderZonePreferencesApiClient, List<Request>) -> Unit,
    ) {
        val pending = LinkedBlockingQueue(replies.toList())
        val requests = CopyOnWriteArrayList<Request>()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/api/rider/zones/preferences") { exchange ->
            requests.add(
                Request(
                    method = exchange.requestMethod,
                    auth = exchange.requestHeaders.getFirst("Authorization"),
                    body = exchange.requestBody.bufferedReader().use { it.readText() },
                    path = exchange.requestURI.toString(),
                ),
            )
            val reply = pending.poll() ?: Reply(500, "{}")
            val bytes = reply.json.toByteArray()
            exchange.responseHeaders.set("Content-Type", "application/json")
            exchange.sendResponseHeaders(reply.status, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.start()
        var credentialVersion = 0
        val session = RiderRequestSession(
            accessToken = { "rider-zones-$credentialVersion" },
            refreshAfterUnauthorized = { "rider-zones-${++credentialVersion}" },
            isCurrent = { true },
        )
        val client = RiderZonePreferencesApiClient(session, "http://127.0.0.1:${server.address.port}")
        try {
            test(client, requests)
            assertEquals(replies.size, requests.size)
            assertTrue(requests.all { it.path == "/api/rider/zones/preferences" })
        } finally {
            client.close()
            server.stop(0)
        }
    }

    private fun snapshot(version: Long, vararg disabledIds: String): String = """
        {"zones":[
          {"id":"west-corridor","name":"Corridor Ouest","neighborhoods":["Adidogomé","Sagbado"]},
          {"id":"central-corridor","name":"Corridor Central","neighborhoods":["Bè"]}
        ],"disabledZoneIds":[${disabledIds.joinToString(",") { "\"$it\"" }}],"version":$version}
    """.trimIndent()

    private data class Reply(val status: Int, val json: String)

    private data class Request(val method: String, val auth: String?, val body: String, val path: String)
}
