package dev.orestegabo.sequorider

import com.sun.net.httpserver.HttpServer
import dev.orestegabo.sequorider.core.network.SequoApiException
import dev.orestegabo.sequorider.core.payout.DemoPayoutRepository
import dev.orestegabo.sequorider.core.payout.NetworkRiderPayoutRepository
import dev.orestegabo.sequorider.core.payout.RiderPayoutApiClient
import dev.orestegabo.sequorider.model.RiderPayoutAccountProvider
import dev.orestegabo.sequorider.model.RiderPayoutAccountState
import dev.orestegabo.sequorider.model.RiderPayoutAccountStatus
import dev.orestegabo.sequorider.model.normalizeRiderPayoutPhone
import java.net.InetSocketAddress
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.LinkedBlockingQueue
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RiderPayoutAccountClientTest {
    @Test
    fun keepsVerifiedDestinationWhileReplacementIsPendingOrRejected() = runBlocking<Unit> {
        fixture(
            Response(200, accountState(pendingRequest)),
            Response(200, accountState(rejectedRequest)),
        ) { repository, requests ->
            val pending = repository.account()
            val existing = assertNotNull(pending.verifiedAccount)
            assertEquals("verified-fixture", existing.id)
            assertEquals(RiderPayoutAccountProvider.YAS_TOGO, existing.provider)
            assertEquals("+22800000001", existing.phoneNumber)
            assertEquals("Sample rider", existing.accountHolderName)
            assertEquals(RiderPayoutAccountStatus.VERIFIED, existing.status)
            assertEquals("2026-12-30T09:00:00Z", existing.reviewedAt)
            val replacement = assertNotNull(pending.latestRequest)
            assertEquals(RiderPayoutAccountStatus.PENDING, replacement.status)
            assertEquals(RiderPayoutAccountProvider.MOOV_AFRICA, replacement.provider)
            assertEquals("2026-12-30T10:00:00Z", replacement.submittedAt)
            assertNull(replacement.reviewedAt)
            assertNull(replacement.reason)

            val rejected = repository.account()
            assertEquals(existing, rejected.verifiedAccount)
            assertEquals(RiderPayoutAccountStatus.REJECTED, rejected.latestRequest?.status)
            assertEquals("Check account holder details", rejected.latestRequest?.reason)
            assertEquals("2026-12-30T11:00:00Z", rejected.latestRequest?.reviewedAt)
            assertEquals(listOf("GET", "GET"), requests.map { it.method })
            assertTrue(requests.all { it.body.isBlank() })
        }
    }

    @Test
    fun submitsOnlyDestinationAndIdempotencyKeyAndAllowsExactRetry() = runBlocking<Unit> {
        fixture(
            Response(503, """{"code":"try_again"}"""),
            Response(200, accountState(pendingRequest)),
            Response(409, """{"code":"conflict"}"""),
        ) { repository, requests ->
            val key = "fixture-account-change-1"
            val provider = RiderPayoutAccountProvider.MOOV_AFRICA
            val phone = "+22800000002"
            val name = "Sample rider"
            assertEquals(503, assertFailsWith<SequoApiException> {
                repository.submitAccount(provider, phone, name, key)
            }.statusCode)
            assertEquals(1, requests.size, "An ambiguous response must not trigger a repeat write on its own.")

            val submitted = repository.submitAccount(provider, phone, name, key)
            assertEquals("verified-fixture", submitted.verifiedAccount?.id)
            assertEquals(RiderPayoutAccountStatus.PENDING, submitted.latestRequest?.status)
            assertEquals(409, assertFailsWith<SequoApiException> {
                repository.submitAccount(provider, phone, "Updated name", key)
            }.statusCode)

            assertEquals(listOf("PUT", "PUT", "PUT"), requests.map { it.method })
            val submittedBodies = requests.map { request ->
                Json.parseToJsonElement(request.body).jsonObject.mapValues { it.value.jsonPrimitive.content }
            }
            val expected = mapOf(
                "provider" to "MOOV_AFRICA",
                "phoneNumber" to phone,
                "accountHolderName" to name,
                "idempotencyKey" to key,
            )
            assertEquals(listOf(expected, expected, expected + ("accountHolderName" to "Updated name")), submittedBodies)
        }
    }

    @Test
    fun propagatesDenialAndDoesNotTreatPendingOrMissingDestinationAsVerified() = runBlocking<Unit> {
        fixture(
            Response(403, """{"code":"forbidden"}"""),
            Response(200, """{"verifiedAccount":null,"latestRequest":null}"""),
            Response(200, """{"verifiedAccount":$pendingRequest}"""),
        ) { repository, _ ->
            assertEquals(403, assertFailsWith<SequoApiException> { repository.account() }.statusCode)
            assertEquals(RiderPayoutAccountState(), repository.account())
            assertFailsWith<IllegalStateException> { repository.account() }
        }
        val demo = DemoPayoutRepository()
        assertEquals(RiderPayoutAccountState(), demo.account())
        assertFailsWith<IllegalStateException> {
            demo.submitAccount(RiderPayoutAccountProvider.YAS_TOGO, "+22800000001", "Fixture", "fixture-request-1")
        }
    }

    @Test
    fun normalizesSupportedTogoNumbersAndRejectsOtherDestinations() {
        assertEquals("+22800000001", normalizeRiderPayoutPhone(" 00 00-00 01 "))
        assertEquals("+22800000001", normalizeRiderPayoutPhone("+228 00 00-00 01"))
        assertNull(normalizeRiderPayoutPhone("+22900000001"))
        assertNull(normalizeRiderPayoutPhone("+2280000001"))
        assertNull(normalizeRiderPayoutPhone("+228000000011"))
        assertNull(normalizeRiderPayoutPhone("+228٠٠٠٠٠٠٠١"))
        assertNull(normalizeRiderPayoutPhone("+2280000I001"))
    }

    private suspend fun fixture(
        vararg responses: Response,
        test: suspend (NetworkRiderPayoutRepository, List<Request>) -> Unit,
    ) {
        val remaining = LinkedBlockingQueue(responses.toList())
        val requests = CopyOnWriteArrayList<Request>()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/api/rider/payouts/account") { exchange ->
            requests.add(
                Request(
                    exchange.requestMethod,
                    exchange.requestURI.toString(),
                    exchange.requestHeaders.getFirst("Authorization"),
                    exchange.requestBody.bufferedReader().use { it.readText() },
                ),
            )
            val reply = remaining.poll() ?: Response(500, "{}")
            val bytes = reply.body.toByteArray()
            exchange.responseHeaders.set("Content-Type", "application/json")
            exchange.sendResponseHeaders(reply.status, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.start()
        val repository = NetworkRiderPayoutRepository(
            RiderPayoutApiClient("http://127.0.0.1:${server.address.port}", { "rider-account-fixture" }),
        )
        try {
            test(repository, requests)
            assertTrue(remaining.isEmpty())
            assertEquals(responses.size, requests.size)
            for (request in requests) {
                assertEquals("/api/rider/payouts/account", request.path)
                assertEquals("Bearer rider-account-fixture", request.auth)
            }
        } finally {
            repository.close()
            server.stop(0)
        }
    }

    private fun accountState(latestRequest: String): String = """
        {"verifiedAccount":{"id":"verified-fixture","provider":"YAS_TOGO","phoneNumber":"+22800000001",
          "accountHolderName":"Sample rider","status":"VERIFIED","submittedAt":"2026-12-30T08:00:00Z",
          "reviewedAt":"2026-12-30T09:00:00Z"},"latestRequest":$latestRequest}
    """.trimIndent()

    private val pendingRequest = """
        {"id":"replacement-fixture","provider":"MOOV_AFRICA","phoneNumber":"+22800000002",
         "accountHolderName":"Sample rider","status":"PENDING","submittedAt":"2026-12-30T10:00:00Z"}
    """.trimIndent()

    private val rejectedRequest = """
        {"id":"replacement-fixture","provider":"MOOV_AFRICA","phoneNumber":"+22800000002",
         "accountHolderName":"Sample rider","status":"REJECTED","submittedAt":"2026-12-30T10:00:00Z",
         "reviewedAt":"2026-12-30T11:00:00Z","reason":"Check account holder details"}
    """.trimIndent()

    private data class Response(val status: Int, val body: String)

    private data class Request(val method: String, val path: String, val auth: String?, val body: String)
}
