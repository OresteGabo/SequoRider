package dev.orestegabo.sequorider

import dev.orestegabo.sequorider.core.missions.NetworkRiderMissionRepository
import dev.orestegabo.sequorider.core.missions.RiderMissionApiClient
import dev.orestegabo.sequorider.core.missions.RiderMissionApiException
import dev.orestegabo.sequorider.core.missions.RiderOfferAcceptance
import dev.orestegabo.sequorider.core.missions.acceptWithReadback
import dev.orestegabo.sequorider.core.network.defaultNetworkJson
import dev.orestegabo.sequorider.model.MissionStatus
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandler
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.plugins.HttpResponseValidator
import io.ktor.client.plugins.ResponseException
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RiderOfferAcceptanceTest {
    @Test
    fun timeoutAfterCommitRecoversTheLinkedCourierAssignmentWithoutReposting() = runBlocking {
        val committed = AtomicBoolean(false)
        Fixture { request ->
            if (request.method == HttpMethod.Post) {
                assertTrue(committed.compareAndSet(false, true))
                throw HttpRequestTimeoutException(request)
            }
            assertTrue(committed.get())
            respond(acceptedMission, headers = jsonHeaders)
        }.use { fixture ->
            val result = assertIs<RiderOfferAcceptance.Assigned>(fixture.repository.acceptWithReadback(missionId))
            assertEquals(missionId, result.mission.id)
            assertEquals("linked-courier-profile", result.mission.courierId)
            assertEquals(MissionStatus.ACCEPTED_BY_COURIER, result.mission.status)
            assertEquals(acceptedAt, result.mission.acceptedAt)
            assertNull(result.mission.customerDeliveryNote)
            assertEquals("Fixture district", result.mission.dropoffStop.area)
            assertEquals("CUSTOMER_ADDRESS", result.mission.routeStops.last().title)
            assertEquals(listOf(HttpMethod.Post, HttpMethod.Get), fixture.requests)
        }
    }

    @Test
    fun confirmedPostNeedsNoReadback() = runBlocking {
        Fixture { respond(acceptedMission, headers = jsonHeaders) }.use { fixture ->
            val result = assertIs<RiderOfferAcceptance.Assigned>(fixture.repository.acceptWithReadback(missionId))
            assertEquals(acceptedAt, result.mission.acceptedAt)
            assertNull(result.mission.customerDeliveryNote)
            assertEquals(listOf(HttpMethod.Post), fixture.requests)
        }
    }

    @Test
    fun expiredRemovedOrReassignedOfferDoesNotConfirmAnAssignment() = runBlocking {
        val expiredMission = acceptedMission.replace("ACCEPTED_BY_COURIER", "PROBLEM_REPORTED")
            .replace("\"$acceptedAt\"", "null")
        val readbacks = listOf(
            HttpStatusCode.OK to expiredMission,
            HttpStatusCode.Forbidden to "{}",
            HttpStatusCode.NotFound to "{}",
        )
        for ((status, body) in readbacks) {
            Fixture { request ->
                if (request.method == HttpMethod.Post) respond("{}", HttpStatusCode.BadRequest, jsonHeaders)
                else respond(body, status, jsonHeaders)
            }.use { fixture ->
                val result = assertIs<RiderOfferAcceptance.NotAssigned>(fixture.repository.acceptWithReadback(missionId))
                assertFalse(result.offerAvailable)
                assertEquals(400, assertIs<RiderMissionApiException>(result.rejection).statusCode)
                assertEquals(listOf(HttpMethod.Post, HttpMethod.Get), fixture.requests)
            }
        }
    }

    @Test
    fun failedReadbackLeavesTheResultUnconfirmedWithoutReposting() = runBlocking {
        Fixture { request -> throw HttpRequestTimeoutException(request) }.use { fixture ->
            assertEquals(RiderOfferAcceptance.Unconfirmed, fixture.repository.acceptWithReadback(missionId))
            assertEquals(listOf(HttpMethod.Post, HttpMethod.Get), fixture.requests)
        }
    }

    @Test
    fun aCancelledWorkspaceDoesNotStartReadback() = runBlocking {
        Fixture { throw CancellationException("Fixture workspace closed") }.use { fixture ->
            assertFailsWith<CancellationException> { fixture.repository.acceptWithReadback(missionId) }
            assertEquals(listOf(HttpMethod.Post), fixture.requests)
        }
    }

    private class Fixture(onRequest: MockRequestHandler) : AutoCloseable {
        val requests = mutableListOf<HttpMethod>()
        private val client = HttpClient(MockEngine { request ->
            requests += request.method
            val path = "/api/rider/missions/$missionId"
            assertEquals(if (request.method == HttpMethod.Post) "$path/accept" else path, request.url.encodedPath)
            assertEquals("Bearer fixture-auth-user-token", request.headers[HttpHeaders.Authorization])
            onRequest(request)
        }) {
            expectSuccess = true
            install(ContentNegotiation) { json(defaultNetworkJson) }
            HttpResponseValidator {
                handleResponseExceptionWithRequest { cause, _ ->
                    if (cause is ResponseException) throw RiderMissionApiException(cause.response.status.value, null, cause)
                }
            }
        }
        val repository = NetworkRiderMissionRepository(
            RiderMissionApiClient("http://127.0.0.1:55840", { "fixture-auth-user-token" }, client),
        )

        override fun close() = repository.close()
    }

    private companion object {
        const val missionId = "offer-fixture"
        const val acceptedAt = "2030-01-02T03:04:05Z"
        val jsonHeaders = headersOf(HttpHeaders.ContentType, "application/json")
        val acceptedMission = """
            {"id":"$missionId","deliveryCode":"delivery-fixture","orderId":"order-fixture",
             "status":"ACCEPTED_BY_COURIER","courierId":"linked-courier-profile","acceptedAt":"$acceptedAt",
             "deliveryMode":"STANDARD","destinationType":"CUSTOMER_ADDRESS","dropoffArea":"Fixture district",
             "homeDestination":{"recipientName":"Fixture recipient","phoneNumber":"fixture-contact",
              "city":"Fixture city","streetHint":"Fixture street"}}
        """.trimIndent()
    }
}
