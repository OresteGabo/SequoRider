package dev.orestegabo.sequorider

import com.sun.net.httpserver.HttpServer
import dev.orestegabo.sequorider.core.missions.NetworkRiderMissionRepository
import dev.orestegabo.sequorider.core.missions.RiderMissionApiClient
import dev.orestegabo.sequorider.core.missions.RiderMissionApiException
import dev.orestegabo.sequorider.core.missions.RiderPickupUnconfirmedException
import dev.orestegabo.sequorider.core.missions.RiderProblemReportResult
import dev.orestegabo.sequorider.core.missions.RiderProblemUnconfirmedException
import dev.orestegabo.sequorider.core.missions.completeCustomerDeliveryWithReadback
import dev.orestegabo.sequorider.core.missions.completeRelayDepositWithReadback
import dev.orestegabo.sequorider.core.missions.completePickupWithReadback
import dev.orestegabo.sequorider.core.missions.expectedMerchantPickupCount
import dev.orestegabo.sequorider.core.missions.fieldProblemReport
import dev.orestegabo.sequorider.core.missions.matchesRouteScope
import dev.orestegabo.sequorider.core.missions.reportProblemWithReadback
import dev.orestegabo.sequorider.core.missions.routeSummaryFor
import dev.orestegabo.sequorider.feature.settings.RiderText
import dev.orestegabo.sequorider.feature.settings.workStatusText
import dev.orestegabo.sequorider.model.DemoRiderData
import dev.orestegabo.sequorider.model.MissionStatus
import dev.orestegabo.sequorider.model.ProofRequirement
import dev.orestegabo.sequorider.model.RiderParcelHolder
import dev.orestegabo.sequorider.model.RiderIncidentPhoto
import dev.orestegabo.sequorider.model.RiderProblemDraft
import dev.orestegabo.sequorider.model.RiderProblemLocation
import dev.orestegabo.sequorider.model.RiderProblemReason
import dev.orestegabo.sequorider.model.RiderWorkBlockReason
import dev.orestegabo.sequorider.model.isInProgress
import dev.orestegabo.sequorider.platform.RiderMapPin
import dev.orestegabo.sequorider.ui.route.directionsTarget
import dev.orestegabo.sequorider.ui.route.navigationStop
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.net.InetSocketAddress
import java.security.SecureRandom
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import javax.imageio.ImageIO
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

class RiderMissionClientTest {
    private val mission = """
        {"id":"mission-1","publicReference":"DZ9-X8W-7P3","orderReference":"C12-345-6E6","merchantSubOrderReference":"MAB-CDE-FJZ","deliveryCode":"delivery-1","orderId":"order-1","courierId":"courier-1",
         "merchantSubOrderId":"sub-1","deliveryMode":"STANDARD","status":"ACCEPTED_BY_COURIER",
         "destinationType":"CUSTOMER_ADDRESS","packageCount":2,"pickupName":"Fixture merchant",
         "dropoffArea":"Tokoin, Lomé","homeDestination":{"recipientName":"Fixture customer",
         "phoneNumber":"+22890000000","city":"Lomé","area":"Tokoin","streetHint":"Fixture destination"}}
    """.trimIndent()

    @Test
    fun declinesOnlyTheServerOfferAttemptAndSurfacesAStaleResponse() = runBlocking {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val attempt = AtomicInteger(1)
        val requests = AtomicInteger()
        server.createContext("/api/rider/missions/offer-fixture") { exchange ->
            assertEquals("GET", exchange.requestMethod)
            assertEquals("Bearer rider-fixture", exchange.requestHeaders.getFirst("Authorization"))
            val body = """{"id":"offer-fixture","deliveryCode":"offer-reference","orderId":"order-fixture",
                "status":"OFFERED_TO_COURIER","deliveryMode":"STANDARD","destinationType":"CUSTOMER_ADDRESS",
                "offerAttempt":${attempt.get()}}""".toByteArray()
            exchange.responseHeaders.set("Content-Type", "application/json")
            exchange.sendResponseHeaders(200, body.size.toLong())
            exchange.responseBody.use { it.write(body) }
        }
        server.createContext("/api/rider/missions/offer-fixture/decline") { exchange ->
            requests.incrementAndGet()
            assertEquals("POST", exchange.requestMethod)
            assertEquals("Bearer rider-fixture", exchange.requestHeaders.getFirst("Authorization"))
            assertTrue(exchange.requestHeaders.getFirst("Content-Type").startsWith("application/json"))
            val requestBody = exchange.requestBody.readBytes().decodeToString()
            assertEquals(Json.parseToJsonElement("""{"offerAttempt":1}"""), Json.parseToJsonElement(requestBody))
            exchange.sendResponseHeaders(if (attempt.get() == 1) 204 else 409, -1)
            exchange.close()
        }
        server.start()
        val client = RiderMissionApiClient("http://127.0.0.1:${server.address.port}", { "rider-fixture" })
        try {
            val offer = client.getMission("offer-fixture")
            assertEquals(1L, offer.offerAttempt)
            assertFailsWith<IllegalArgumentException> { client.declineOffer(offer.id, 0) }
            assertEquals(0, requests.get())
            client.declineOffer(offer.id, requireNotNull(offer.offerAttempt))
            assertEquals(1, requests.get())

            attempt.set(2)
            assertEquals(409, assertFailsWith<RiderMissionApiException> {
                client.declineOffer(offer.id, requireNotNull(offer.offerAttempt))
            }.statusCode)
            assertEquals(2L, client.getMission(offer.id).offerAttempt)
        } finally {
            client.close()
            server.stop(0)
        }
    }

    @Test
    fun changesOnlyTheSignedInRidersOfferPreference() = runBlocking {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/api/rider/missions/availability") { exchange ->
            assertEquals("PUT", exchange.requestMethod)
            assertEquals("Bearer rider-fixture", exchange.requestHeaders.getFirst("Authorization"))
            assertNull(exchange.requestURI.rawQuery)
            assertEquals(
                Json.parseToJsonElement("""{"availableForOffers":false}"""),
                Json.parseToJsonElement(exchange.requestBody.readBytes().decodeToString()),
            )
            val response = """{"canTakeNewWork":false,"reason":"SELF_PAUSED","availableForOffers":false,
                "canChangeAvailability":true}""".encodeToByteArray()
            exchange.responseHeaders.set("Content-Type", "application/json")
            exchange.sendResponseHeaders(200, response.size.toLong())
            exchange.responseBody.use { it.write(response) }
        }
        server.start()
        val client = RiderMissionApiClient("http://127.0.0.1:${server.address.port}", { "rider-fixture" })
        try {
            val availability = client.setAvailableForOffers(false)
            assertFalse(availability.canTakeNewWork)
            assertEquals(false, availability.availableForOffers)
            assertTrue(availability.canChangeAvailability)
            assertEquals(RiderWorkBlockReason.SELF_PAUSED, availability.reason)
        } finally {
            client.close()
            server.stop(0)
        }
    }

    @Test
    fun previewsOnlyCoarsePinsFromAnOfferedMissionDetail() = runBlocking {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val state = AtomicReference("OFFERED_TO_COURIER")
        val response = { """
            {"id":"offer-map-fixture","deliveryCode":"map-reference","orderId":"order-fixture",
             "status":"${state.get()}","deliveryMode":"STANDARD","destinationType":"CUSTOMER_ADDRESS",
             "offerMap":{"pickup":{"latitude":6.231234,"longitude":1.21},"dropoff":{"latitude":6.15,"longitude":1.23}}}
        """.trimIndent() }
        server.createContext("/api/rider/missions") { exchange ->
            val json = response()
            val body = (if (exchange.requestURI.path.endsWith("/missions")) "[$json]" else json).encodeToByteArray()
            exchange.responseHeaders.set("Content-Type", "application/json")
            exchange.sendResponseHeaders(200, body.size.toLong())
            exchange.responseBody.use { it.write(body) }
        }
        server.start()
        val client = RiderMissionApiClient("http://127.0.0.1:${server.address.port}", { "rider-fixture" })
        try {
            val offer = client.getMission("offer-map-fixture")
            val preview = requireNotNull(offer.offerMap)
            assertNull(preview.pickup)
            assertEquals(6.15, preview.dropoff?.latitude)
            assertEquals(1.23, preview.dropoff?.longitude)
            assertNull(offer.currentStop)
            assertNull(client.getMission(offer.id, includeRecipientDetails = false).offerMap)
            assertNull(client.listMissions().single().offerMap)
            state.set("ACCEPTED_BY_COURIER")
            assertNull(client.getMission(offer.id).offerMap)
        } finally {
            client.close()
            server.stop(0)
        }
    }

    @Test
    fun readsCancellationReceiptForTheAcceptedAttemptAfterAnUncertainWrite() = runBlocking {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val status = AtomicReference("ACCEPTED_BY_COURIER")
        val writes = AtomicInteger()
        val route = "/api/rider/missions/assignment-fixture"
        server.createContext(route) { exchange ->
            assertEquals("GET", exchange.requestMethod)
            val body = """{"id":"assignment-fixture","deliveryCode":"fixture-reference","orderId":"order-fixture",
                "courierId":"courier-fixture","status":"${status.get()}","deliveryMode":"STANDARD",
                "destinationType":"CUSTOMER_ADDRESS","assignmentAttempt":0}""".toByteArray()
            exchange.responseHeaders.set("Content-Type", "application/json")
            exchange.sendResponseHeaders(200, body.size.toLong())
            exchange.responseBody.use { it.write(body) }
        }
        server.createContext("$route/cancel") { exchange ->
            assertEquals("Bearer rider-fixture", exchange.requestHeaders.getFirst("Authorization"))
            when (exchange.requestMethod) {
                "POST" -> {
                    val json = Json.parseToJsonElement(exchange.requestBody.readBytes().decodeToString())
                    assertEquals(Json.parseToJsonElement("""{"assignmentAttempt":0,"reason":"Fixture breakdown"}"""), json)
                    writes.incrementAndGet()
                    exchange.sendResponseHeaders(503, -1)
                }
                "GET" -> {
                    assertEquals("assignmentAttempt=0", exchange.requestURI.rawQuery)
                    exchange.sendResponseHeaders(if (writes.get() == 1) 204 else 404, -1)
                }
                else -> error("Unexpected request method")
            }
            exchange.close()
        }
        server.start()
        val client = RiderMissionApiClient("http://127.0.0.1:${server.address.port}", { "rider-fixture" })
        try {
            val mission = client.getMission("assignment-fixture")
            val attempt = requireNotNull(mission.assignmentAttempt)
            assertEquals(0L, attempt)
            assertFalse(client.hasCancellationReceipt(mission.id, attempt))
            assertEquals(503, assertFailsWith<RiderMissionApiException> {
                client.cancelAssignment(mission.id, attempt, " Fixture\nbreakdown ")
            }.statusCode)
            assertTrue(client.hasCancellationReceipt(mission.id, attempt))
            assertEquals(1, writes.get())

            status.set("PICKED_UP_FROM_SELLER")
            assertNull(client.getMission(mission.id).assignmentAttempt)
        } finally {
            client.close()
            server.stop(0)
        }
    }

    @Test
    fun readsOwnEligibilityAndKeepsCurrentWorkAccessibleIfStatusIsUnavailable() = runBlocking {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val availability = AtomicReference<String?>("""{"canTakeNewWork":false,"reason":"PAUSED"}""")
        server.createContext("/api/rider/missions/availability") { exchange ->
            assertEquals("GET", exchange.requestMethod)
            assertEquals("Bearer rider-fixture", exchange.requestHeaders.getFirst("Authorization"))
            assertNull(exchange.requestURI.rawQuery)
            val payload = availability.get()
            if (payload == null) {
                exchange.sendResponseHeaders(404, -1)
                exchange.close()
            } else {
                val body = payload.toByteArray()
                exchange.responseHeaders.set("Content-Type", "application/json")
                exchange.sendResponseHeaders(200, body.size.toLong())
                exchange.responseBody.use { it.write(body) }
            }
        }
        server.createContext("/api/rider/missions") { exchange ->
            assertEquals("Bearer rider-fixture", exchange.requestHeaders.getFirst("Authorization"))
            val body = "[${mission.replace("ACCEPTED_BY_COURIER", "PICKED_UP_FROM_SELLER")}]".toByteArray()
            exchange.responseHeaders.set("Content-Type", "application/json")
            exchange.sendResponseHeaders(200, body.size.toLong())
            exchange.responseBody.use { it.write(body) }
        }
        server.start()
        val repository = NetworkRiderMissionRepository(RiderMissionApiClient("http://127.0.0.1:${server.address.port}", { "rider-fixture" }))
        try {
            val paused = repository.workAvailability()
            assertFalse(paused.canTakeNewWork)
            assertEquals(RiderWorkBlockReason.PAUSED, paused.reason)
            assertEquals(RiderText.CourierPausedForOffers, paused.workStatusText())

            availability.set("""{"canTakeNewWork":true,"reason":null}""")
            assertEquals(RiderText.WorkAvailable, repository.workAvailability().workStatusText())
            availability.set("""{"canTakeNewWork":false,"reason":"NEW_POLICY_REASON"}""")
            assertEquals(RiderText.WorkUnavailable, repository.workAvailability().workStatusText())

            availability.set(null)
            assertEquals(404, assertFailsWith<RiderMissionApiException> { repository.workAvailability() }.statusCode)
            assertEquals(MissionStatus.PICKED_UP_FROM_SELLER, repository.listMissions().single().status)
        } finally {
            repository.close()
            server.stop(0)
        }
    }

    @Test
    fun readsCoarseQueueAndScopedRouteAndPropagatesOfflineFailures() = runBlocking<Unit> {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        var unavailable = false
        val pickup = mission.dropLast(1) + """, "pickupArea":"Fixture pickup area","pickupContactPhone":"+22890000001"}"""
        val delivery = pickup.replace("ACCEPTED_BY_COURIER", "PICKED_UP_FROM_SELLER")
            .replace("\"streetHint\":", "\"latitude\":6.1,\"longitude\":1.2,\"streetHint\":")
        val detail = AtomicReference(pickup)
        server.createContext("/api/rider/missions") { exchange ->
            assertEquals("Bearer rider-fixture", exchange.requestHeaders.getFirst("Authorization"))
            assertEquals("summary=true", exchange.requestURI.rawQuery)
            val body = if (unavailable) """{"message":"Unavailable"}""" else
                "[$pickup,${delivery.replace("mission-1", "mission-done").replace("PICKED_UP_FROM_SELLER", "DELIVERED_TO_CUSTOMER")}]"
            val bytes = body.toByteArray()
            exchange.responseHeaders.set("Content-Type", "application/json")
            exchange.sendResponseHeaders(if (unavailable) 503 else 200, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.createContext("/api/rider/missions/mission-1") { exchange ->
            assertEquals("Bearer rider-fixture", exchange.requestHeaders.getFirst("Authorization"))
            assertNull(exchange.requestURI.rawQuery)
            val body = detail.get().toByteArray()
            exchange.responseHeaders.set("Content-Type", "application/json")
            exchange.sendResponseHeaders(200, body.size.toLong())
            exchange.responseBody.use { it.write(body) }
        }
        server.start()
        val client = RiderMissionApiClient("http://127.0.0.1:${server.address.port}", { "rider-fixture" })
        try {
            val records = client.listMissions()
            val active = records.first()
            assertEquals(2, active.packageCount)
            assertEquals("DZ9-X8W-7P3", active.displayReference)
            assertEquals("C12-345-6E6", active.displayOrderReference)
            assertEquals("mission-1", active.id)
            assertEquals("delivery-1", active.code)
            assertEquals("", active.slaLabel, "A status is not an ETA when no configured timing exists")
            assertEquals("Fixture merchant", active.pickupName)
            assertEquals("Tokoin, Lomé", active.dropoffArea)
            assertEquals("Tokoin, Lomé", active.dropoffStop.area)
            assertNull(active.customerDeliveryNote)
            assertNull(active.currentStop)
            assertTrue(active.isInProgress())
            assertTrue(records.any { it.status == MissionStatus.DELIVERED_TO_CUSTOMER })
            val pickupRoute = client.getMission(active.id)
            assertEquals("Tokoin, Lomé", pickupRoute.dropoffStop.area)
            assertNull(pickupRoute.customerDeliveryNote)
            assertEquals("Fixture merchant, Fixture pickup area", pickupRoute.currentStop?.directionsTarget()?.query)
            assertEquals("+22890000001", pickupRoute.currentStop?.contactPhone)

            detail.set(delivery)
            val route = client.getMission(active.id)
            assertEquals("Fixture destination, Tokoin, Lomé", route.dropoffStop.area)
            assertEquals("Fixture destination", route.customerDeliveryNote)
            assertEquals("+22890000000", route.currentStop?.contactPhone)
            assertEquals(RiderMapPin(6.1, 1.2), route.navigationStop()?.directionsTarget()?.pin)
            assertNull(route.copy(courierId = null).navigationStop())
            assertNull(route.copy(status = MissionStatus.PROBLEM_REPORTED).navigationStop())
            assertNull(route.copy(status = MissionStatus.DELIVERED_TO_CUSTOMER).navigationStop())
            assertNull(client.getMission(active.id, includeRecipientDetails = false).currentStop)

            for (status in listOf("OFFERED_TO_COURIER", "PROBLEM_REPORTED", "DELIVERED_TO_CUSTOMER")) {
                detail.set(delivery.replace("PICKED_UP_FROM_SELLER", status))
                val oldRoute = client.getMission(active.id)
                assertNull(oldRoute.customerDeliveryNote)
                assertNull(oldRoute.currentStop)
                assertEquals("Tokoin, Lomé", oldRoute.dropoffStop.area)
            }
            detail.set(delivery.replace("\"courierId\":\"courier-1\"", "\"courierId\":null"))
            val unassigned = client.getMission(active.id)
            assertNull(unassigned.currentStop)
            assertNull(unassigned.customerDeliveryNote)

            detail.set(pickup.replace("ACCEPTED_BY_COURIER", "PICKED_UP_FROM_SELLER")
                .replace(",\"area\":\"Tokoin\",\"streetHint\":\"Fixture destination\"", ""))
            val missing = client.getMission(active.id)
            assertNull(missing.currentStop?.directionsTarget())
            assertEquals("+22890000000", missing.currentStop?.contactPhone)
            assertTrue(NetworkRiderMissionRepository(client).activeRoute().stops.isEmpty())
            unavailable = true
            assertEquals(503, assertFailsWith<RiderMissionApiException> { client.listMissions() }.statusCode)
        } finally {
            client.close()
            server.stop(0)
        }
    }

    @Test
    fun relayReadAndDepositUsePersistedDestinationAndTypedSlot() = runBlocking<Unit> {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val relay = mission.replace("CUSTOMER_ADDRESS", "RELAY_POINT").replace("ACCEPTED_BY_COURIER", "PICKED_UP_FROM_SELLER")
            .replace("\"dropoffArea\":\"Tokoin, Lomé\",", "")
            .dropLast(1) +
            """, "relayDestination":{"id":"relay-A","name":"Relais A","city":"Lomé","landmark":"Approved staging landmark"}}"""
        server.createContext("/api/rider/missions/mission-1") { exchange ->
            assertEquals("Bearer rider-fixture", exchange.requestHeaders.getFirst("Authorization"))
            val deposit = exchange.requestURI.path.endsWith("/relay-deposit")
            if (deposit) {
                val body = Json.parseToJsonElement(exchange.requestBody.readBytes().decodeToString())
                assertEquals(Json.parseToJsonElement("""{"relayPointId":"relay-A","lockerCode":"SLOT-1","proofMetadata":"Custody accepted","idempotencyKey":"deposit-1"}"""), body)
            }
            val bytes = (if (deposit) relay.replace("PICKED_UP_FROM_SELLER", "DEPOSITED_AT_RELAY") else relay).toByteArray()
            exchange.responseHeaders.set("Content-Type", "application/json")
            exchange.sendResponseHeaders(200, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.start()
        val client = RiderMissionApiClient("http://127.0.0.1:${server.address.port}", { "rider-fixture" })
        try {
            val actual = client.getMission("mission-1")
            assertEquals("relay-A", actual.relayPointId)
            assertEquals("Relais A", actual.dropoffStop.title)
            assertEquals("Approved staging landmark, Lomé", actual.dropoffStop.area)
            assertEquals(actual.dropoffStop.area, actual.dropoffArea)
            assertEquals(null, actual.customerDeliveryNote)
            assertEquals("Approved staging landmark, Lomé", actual.currentStop?.directionsTarget()?.query)
            assertNull(actual.currentStop?.directionsTarget()?.pin)
            val deposited = client.depositAtRelay("mission-1", "Custody accepted", "deposit-1", actual.relayPointId, "SLOT-1")
            assertEquals(MissionStatus.DEPOSITED_AT_RELAY, deposited.status)
        } finally { client.close(); server.stop(0) }
    }

    @Test
    fun readsTheConfiguredModeEtaAndActualWorkforce() = runBlocking<Unit> {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/api/rider/missions/mission-1") { exchange ->
            val response = mission.dropLast(1) + """, "deliveryOption":{"id":"DEFERRED","etaMinMinutes":1440,"etaMaxMinutes":2880},"assignmentWorkforceType":"Freelancer"}"""
            val bytes = response.toByteArray(); exchange.responseHeaders.set("Content-Type", "application/json")
            exchange.sendResponseHeaders(200, bytes.size.toLong()); exchange.responseBody.use { it.write(bytes) }
        }
        server.start()
        val client = RiderMissionApiClient("http://127.0.0.1:${server.address.port}", { "rider-fixture" })
        try {
            val current = client.getMission("mission-1")
            assertEquals("DEFERRED", current.deliveryOptionId)
            assertEquals("1440–2880 min", current.slaLabel)
            assertEquals("Freelancer", current.assignmentWorkforceType)
        } finally {client.close();server.stop(0)}
    }

    @Test
    fun preservesLegacyHistoryAndOnlySurfacesConfirmedOfferFacts() = runBlocking<Unit> {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val snapshot = """
            [
              {"id":"legacy","deliveryCode":"legacy-code","orderId":"legacy-order","merchantSubOrderId":"legacy-part",
               "deliveryMode":"STANDARD","status":"DELIVERED_TO_CUSTOMER","destinationType":"CUSTOMER_ADDRESS",
               "deliveredAt":"2026-10-10T12:00:00Z"},
              {"id":"partial-timing","deliveryCode":"partial-code","orderId":"offer-order","deliveryMode":"STANDARD",
               "status":"OFFERED_TO_COURIER","destinationType":"CUSTOMER_ADDRESS",
               "deliveryOption":{"id":"DEFERRED","etaMinMinutes":15}},
              {"id":"reversed-timing","deliveryCode":"reversed-code","orderId":"offer-order","deliveryMode":"STANDARD",
               "status":"OFFERED_TO_COURIER","destinationType":"CUSTOMER_ADDRESS",
               "deliveryOption":{"id":"DEFERRED","etaMinMinutes":35,"etaMaxMinutes":20}},
              {"id":"zero-timing","deliveryCode":"zero-code","orderId":"offer-order","deliveryMode":"STANDARD",
               "status":"OFFERED_TO_COURIER","destinationType":"CUSTOMER_ADDRESS",
               "deliveryOption":{"id":"DEFERRED","etaMinMinutes":0,"etaMaxMinutes":20}},
              {"id":"confirmed","deliveryCode":"confirmed-code","orderId":"offer-order","deliveryMode":"STANDARD",
               "status":"OFFERED_TO_COURIER","destinationType":"CUSTOMER_ADDRESS","pickupName":"Fixture shop",
               "pickupArea":" Fixture pickup area ","dropoffArea":"Fixture destination area","packageCount":3,
               "courierFeeCfa":0,"deliveryOption":{"id":"DEFERRED","etaMinMinutes":15,"etaMaxMinutes":35}}
            ]
        """.trimIndent().toByteArray()
        server.createContext("/api/rider/missions") { exchange ->
            assertEquals("GET", exchange.requestMethod)
            assertEquals("summary=true", exchange.requestURI.rawQuery)
            exchange.responseHeaders.set("Content-Type", "application/json")
            exchange.sendResponseHeaders(200, snapshot.size.toLong())
            exchange.responseBody.use { it.write(snapshot) }
        }
        server.start()
        val client = RiderMissionApiClient("http://127.0.0.1:${server.address.port}", { "rider-fixture" })
        try {
            val records = client.listMissions().associateBy { it.id }
            val legacy = records.getValue("legacy")
            assertEquals(MissionStatus.DELIVERED_TO_CUSTOMER, legacy.status)
            assertEquals("legacy-code", legacy.displayReference)
            assertEquals("2026-10-10T12:00:00Z", legacy.deliveredAt)
            assertEquals("", legacy.pickupName)
            assertEquals("", legacy.pickupArea)
            assertEquals("", legacy.slaLabel)
            assertNull(legacy.expectedPayoutCfa)

            for (id in listOf("partial-timing", "reversed-timing", "zero-timing")) {
                assertEquals("", records.getValue(id).slaLabel)
            }
            val confirmed = records.getValue("confirmed")
            assertEquals("Fixture shop", confirmed.pickupName)
            assertEquals("Fixture pickup area", confirmed.pickupArea)
            assertEquals("Fixture pickup area", confirmed.pickupStops.single().area)
            assertEquals("Fixture destination area", confirmed.dropoffArea)
            assertEquals(3, confirmed.packageCount)
            assertEquals(0, confirmed.expectedPayoutCfa)
            assertEquals("15–35 min", confirmed.slaLabel)
        } finally {
            client.close()
            server.stop(0)
        }
    }

    @Test
    fun consolidationCollectionAndFinalDispatchKeepTheirDistinctCustodyDestinations() = runBlocking<Unit> {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val intake = """
            {"id":"collection-1","deliveryCode":"collection-code","orderId":"order-1","courierId":"courier-1",
             "merchantSubOrderId":"sub-1","deliveryMode":"STANDARD","status":"PICKED_UP_FROM_SELLER",
             "destinationType":"SEQUO_CONSOLIDATION","packageCount":2,"pickupName":"Fixture merchant",
             "pickupSource":"MERCHANT","dropoffName":"SEQUO consolidation","pickupAt":"2026-11-08T10:00:00Z",
             "consolidationReceipt":{"packageReference":"MER-FIXTURE","awaitingOperationsReceipt":true,
             "receivingSite":{"name":"Fixture receiving desk","streetAddress":"Fixture receiving address","city":"Fixture city",
             "latitude":6.1,"longitude":1.2}}}
        """.trimIndent()
        val finalDispatch = """
            {"id":"final-1","deliveryCode":"final-code","orderId":"order-1","courierId":"courier-1",
             "deliveryMode":"STANDARD","status":"PICKED_UP_FROM_SELLER","destinationType":"CUSTOMER_ADDRESS",
             "packageCount":1,"pickupName":"SEQUO consolidation","pickupSource":"SEQUO_CONSOLIDATION",
             "homeDestination":{"recipientName":"Fixture customer","phoneNumber":"+22890000000",
             "city":"Lomé","area":"Tokoin","streetHint":"Fixture destination"}}
        """.trimIndent()
        val received = AtomicBoolean(false)
        fun collectionSnapshot(): String = if (received.get()) intake
            .replace("PICKED_UP_FROM_SELLER", "HANDED_TO_SEQUO")
            .replace("\"awaitingOperationsReceipt\":true", "\"awaitingOperationsReceipt\":false") else intake
        server.createContext("/api/rider/missions") { exchange ->
            assertEquals("Bearer rider-fixture", exchange.requestHeaders.getFirst("Authorization"))
            val bytes = "[${collectionSnapshot()},$finalDispatch]".toByteArray()
            exchange.responseHeaders.set("Content-Type", "application/json")
            exchange.sendResponseHeaders(200, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.createContext("/api/rider/missions/collection-1") { exchange ->
            assertEquals("GET", exchange.requestMethod)
            val bytes = collectionSnapshot().toByteArray()
            exchange.responseHeaders.set("Content-Type", "application/json")
            exchange.sendResponseHeaders(200, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.createContext("/api/rider/missions/final-1") { exchange ->
            assertEquals("Bearer rider-fixture", exchange.requestHeaders.getFirst("Authorization"))
            val bytes = finalDispatch.toByteArray()
            exchange.responseHeaders.set("Content-Type", "application/json")
            exchange.sendResponseHeaders(200, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.start()
        val client = RiderMissionApiClient("http://127.0.0.1:${server.address.port}", { "rider-fixture" })
        try {
            val (collection, final) = client.listMissions()
            assertEquals("MERCHANT", collection.pickupSource)
            assertEquals("Fixture merchant", collection.pickupName)
            assertEquals("SEQUO consolidation", collection.dropoffStop.title)
            assertEquals(null, collection.customerDeliveryNote)
            assertNull(collection.consolidationReceipt)
            assertNull(collection.currentStop)
            assertTrue(collection.proofRequirements.isEmpty())
            assertTrue(!collection.dropoffStop.completed)
            val pendingReceipt = client.getMission(collection.id)
            assertEquals("MER-FIXTURE", pendingReceipt.consolidationReceipt?.packageReference)
            assertEquals(true, pendingReceipt.consolidationReceipt?.awaitingOperationsReceipt)
            assertEquals("Fixture receiving desk", pendingReceipt.dropoffStop.title)
            assertEquals("Fixture receiving address, Fixture city", pendingReceipt.currentStop?.address)
            assertEquals(RiderMapPin(6.1, 1.2), pendingReceipt.currentStop?.directionsTarget()?.pin)
            assertEquals("SEQUO_CONSOLIDATION", final.pickupSource)
            assertEquals("SEQUO consolidation", final.pickupName)
            assertEquals(1, final.packageCount)
            assertNull(final.customerDeliveryNote)
            val route = client.getMission(final.id)
            assertEquals("Fixture customer", route.dropoffStop.title)
            assertTrue(route.customerDeliveryNote.orEmpty().contains("Fixture destination"))
            assertTrue(ProofRequirement.DELIVERY_PIN in route.proofRequirements)
            received.set(true)
            val recordedReceipt = client.getMission(collection.id)
            assertEquals(MissionStatus.HANDED_TO_SEQUO, recordedReceipt.status)
            assertTrue(recordedReceipt.dropoffStop.completed)
            assertTrue(recordedReceipt.proofRequirements.isEmpty())
            assertEquals("MER-FIXTURE", recordedReceipt.consolidationReceipt?.packageReference)
            assertEquals(false, recordedReceipt.consolidationReceipt?.awaitingOperationsReceipt)
            assertNull(recordedReceipt.currentStop)
        } finally { client.close(); server.stop(0) }
    }

    @Test
    fun operatorPickupDetailUsesTheRecordedSiteAndHandoffState() = runBlocking {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val pickedUp = AtomicBoolean(false)
        val sources = listOf("SEQUO_CONSOLIDATION", "RELAY_POINT", "legacy")
        fun snapshot(source: String): String {
            val relay = source == "RELAY_POINT"
            val legacy = source == "legacy"
            val status = if (pickedUp.get()) "PICKED_UP_FROM_SELLER" else "ACCEPTED_BY_COURIER"
            val site = when {
                relay -> ""","pickupSite":{"landmark":"Fixture relay counter","city":"Fixture city","latitude":6.1,"longitude":1.2}"""
                legacy -> ""
                else -> ""","pickupArea":"Fixture city","pickupSite":{"city":"Fixture city"}"""
            }
            val proof = if (legacy) "" else ",\"operatorPickupRequired\":true,\"pickupReference\":\" PKG-FIXTURE \""
            val pickup = if (pickedUp.get()) ",\"pickupAt\":\"2026-11-08T10:00:00Z\"" else ""
            return """{"id":"$source","deliveryCode":"fixture-delivery","orderId":"fixture-order","courierId":"courier-1",
                "deliveryMode":"STANDARD","status":"$status","destinationType":"CUSTOMER_ADDRESS","packageCount":1,
                "pickupSource":"${if (legacy) "SEQUO_CONSOLIDATION" else source}","pickupName":"${if (relay) "Fixture relay" else "SEQUO consolidation"}"$site$proof$pickup}"""
        }
        server.createContext("/api/rider/missions") { exchange ->
            assertEquals("GET", exchange.requestMethod)
            val target = exchange.requestURI.path.substringAfterLast('/')
            val body = if (target in sources) snapshot(target) else sources.joinToString(",", "[", "]", transform = ::snapshot)
            val bytes = body.toByteArray()
            exchange.responseHeaders.set("Content-Type", "application/json")
            exchange.sendResponseHeaders(200, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.start()
        val client = RiderMissionApiClient("http://127.0.0.1:${server.address.port}", { "rider-fixture" })
        try {
            assertTrue(client.listMissions().all { it.pickupReference == null && it.currentStop == null })
            for (source in sources.take(2)) {
                val detail = client.getMission(source)
                assertTrue(detail.operatorPickupRequired)
                assertEquals("PKG-FIXTURE", detail.pickupReference)
                assertEquals(listOf(ProofRequirement.OPERATOR_PICKUP_HANDOFF), detail.proofRequirements)
                assertNull(detail.pickupAt)
                assertNull(detail.expectedMerchantPickupCount())
            }
            val relay = client.getMission("RELAY_POINT")
            assertEquals("Fixture relay", relay.pickupName)
            assertEquals("Fixture relay counter, Fixture city", relay.currentStop?.address)
            assertEquals(RiderMapPin(6.1, 1.2), relay.currentStop?.directionsTarget()?.pin)
            val sequo = client.getMission("SEQUO_CONSOLIDATION")
            assertEquals("Fixture city", sequo.pickupArea)
            assertNull(sequo.currentStop?.directionsTarget())
            val legacy = client.getMission("legacy")
            assertFalse(legacy.operatorPickupRequired)
            assertEquals(listOf(ProofRequirement.SELLER_PICKUP_PROOF), legacy.proofRequirements)

            pickedUp.set(true)
            for (source in sources.take(2)) {
                val detail = client.getMission(source)
                assertEquals(MissionStatus.PICKED_UP_FROM_SELLER, detail.status)
                assertEquals("2026-11-08T10:00:00Z", detail.pickupAt)
                assertNull(detail.pickupReference)
                assertTrue(ProofRequirement.DELIVERY_PIN in detail.proofRequirements)
            }
        } finally { client.close(); server.stop(0) }
    }

    @Test
    fun deliveryUsesServerProofPolicyAndReconcilesACommittedWriteWithoutResendingThePin() = runBlocking {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val route = "/api/rider/missions/mission-1"
        val pickupAt = "2026-11-08T10:00:00Z"
        val deliveredAt = "2026-11-08T10:10:00Z"
        val issued = SecureRandom().nextInt(1_000_000)
        val validPin = issued.toString().padStart(6, '0')
        val wrongPin = ((issued + 1) % 1_000_000).toString().padStart(6, '0')
        val writes = CopyOnWriteArrayList<String>()
        val delivered = AtomicBoolean(false)
        val revision = AtomicInteger(1)
        val requiresPin = AtomicReference<Boolean?>(null)
        server.createContext(route) { exchange ->
            val status = if (delivered.get()) "DELIVERED_TO_CUSTOMER" else "PICKED_UP_FROM_SELLER"
            val completion = if (delivered.get()) ",\"deliveredAt\":\"$deliveredAt\"" else ""
            val proofPolicy = requiresPin.get()?.let { ",\"deliveryPinRequired\":$it" }.orEmpty()
            val body = """{"id":"mission-1","orderId":"fixture-order","deliveryCode":"fixture-delivery",
                "courierId":"fixture-courier","deliveryMode":"STANDARD","destinationType":"CUSTOMER_ADDRESS",
                "status":"$status","pickupAt":"$pickupAt","updatedAt":"revision-${revision.get()}"$proofPolicy$completion}""".toByteArray()
            exchange.responseHeaders.set("Content-Type", "application/json")
            exchange.sendResponseHeaders(200, body.size.toLong())
            exchange.responseBody.use { it.write(body) }
        }
        server.createContext("$route/delivery/complete") { exchange ->
            val payload = Json.parseToJsonElement(exchange.requestBody.bufferedReader().use { it.readText() }).jsonObject
            writes += payload.getValue("idempotencyKey").jsonPrimitive.content
            val matches = payload.getValue("deliveryPin").jsonPrimitive.content == validPin
            if (matches) delivered.set(true)
            val body = (if (matches) "{}" else """{"code":"invalid_delivery_pin"}""").toByteArray()
            exchange.responseHeaders.set("Content-Type", "application/json")
            exchange.sendResponseHeaders(if (matches) 503 else 400, body.size.toLong())
            exchange.responseBody.use { it.write(body) }
        }
        server.start()
        val client = RiderMissionApiClient("http://127.0.0.1:${server.address.port}", { "rider-fixture" })
        try {
            val repo = NetworkRiderMissionRepository(client)
            assertTrue(ProofRequirement.DELIVERY_PIN in client.getMission("mission-1").proofRequirements)
            requiresPin.set(false)
            assertEquals(listOf(ProofRequirement.CUSTOMER_DELIVERY_PROOF), client.getMission("mission-1").proofRequirements)
            requiresPin.set(true)
            val pending = client.getMission("mission-1")
            assertTrue(ProofRequirement.DELIVERY_PIN in pending.proofRequirements)

            val rejected = assertFailsWith<RiderMissionApiException> {
                repo.completeCustomerDeliveryWithReadback(pending, wrongPin, null)
            }
            assertEquals(400, rejected.statusCode)
            assertFalse(delivered.get())
            assertEquals(1, writes.size)

            revision.incrementAndGet()
            val refreshed = client.getMission("mission-1")
            assertEquals(MissionStatus.PICKED_UP_FROM_SELLER, refreshed.status)
            val confirmed = repo.completeCustomerDeliveryWithReadback(refreshed, validPin, null)
            assertEquals(MissionStatus.DELIVERED_TO_CUSTOMER, confirmed.status)
            assertEquals(deliveredAt, confirmed.deliveredAt)
            assertEquals(listOf("mission-1-deliver", "mission-1-deliver"), writes.toList())
            assertTrue(confirmed.proofRequirements.isEmpty())
        } finally { client.close(); server.stop(0) }
    }

    @Test
    fun relayDepositUsesTheAssignedSiteAndReadsBackAnInterruptedCommit() = runBlocking {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val route = "/api/rider/missions/mission-relay"
        val assignedSite = "assigned-relay"
        val handoffNote = "Relay operator confirmed physical receipt."
        val availableSlot = "FIXTURE_AVAILABLE_SLOT"
        val occupiedSlot = "FIXTURE_OCCUPIED_SLOT"
        val timestamp = "2026-11-08T10:15:00Z"
        val recorded = AtomicBoolean(false)
        val writes = CopyOnWriteArrayList<String>()
        server.createContext(route) { exchange ->
            val status = if (recorded.get()) "DEPOSITED_AT_RELAY" else "PICKED_UP_FROM_SELLER"
            val receipt = if (recorded.get()) ",\"relayDepositedAt\":\"$timestamp\"" else ""
            val response = """{"id":"mission-relay","deliveryCode":"fixture-delivery","orderId":"fixture-order",
                "courierId":"fixture-courier","deliveryMode":"RELAY","destinationType":"RELAY_POINT",
                "relayPointId":"$assignedSite","dropoffName":"Fixture assigned relay","relayParcelReference":"PRC-FIXTURE",
                "pickupAt":"2026-11-08T10:00:00Z","status":"$status"$receipt}""".toByteArray()
            exchange.responseHeaders.set("Content-Type", "application/json")
            exchange.sendResponseHeaders(200, response.size.toLong())
            exchange.responseBody.use { it.write(response) }
        }
        server.createContext("$route/relay-deposit") { exchange ->
            val payload = Json.parseToJsonElement(exchange.requestBody.bufferedReader().use { it.readText() }).jsonObject
            writes += payload.getValue("idempotencyKey").jsonPrimitive.content
            val correctSite = payload.getValue("relayPointId").jsonPrimitive.content == assignedSite
            val correctProof = payload.getValue("proofMetadata").jsonPrimitive.content == handoffNote
            val available = payload.getValue("lockerCode").jsonPrimitive.content == availableSlot
            val committed = correctSite && correctProof && available
            if (committed) recorded.set(true)
            val response = when {
                !correctSite -> """{"code":"relay_destination_mismatch"}"""
                !correctProof -> """{"code":"relay_deposit_proof_required"}"""
                !available -> """{"code":"relay_slot_occupied"}"""
                else -> "{}"
            }.toByteArray()
            exchange.responseHeaders.set("Content-Type", "application/json")
            exchange.sendResponseHeaders(if (committed) 503 else 400, response.size.toLong())
            exchange.responseBody.use { it.write(response) }
        }
        server.start()
        val client = RiderMissionApiClient("http://127.0.0.1:${server.address.port}", { "rider-fixture" })
        try {
            val repo = NetworkRiderMissionRepository(client)
            val assignment = client.getMission("mission-relay")
            assertEquals(assignedSite, assignment.relayPointId)
            assertEquals("Fixture assigned relay", assignment.dropoffStop.title)
            assertEquals("PRC-FIXTURE", assignment.relayParcelReference)
            val rejected = assertFailsWith<RiderMissionApiException> {
                repo.completeRelayDepositWithReadback(assignment, occupiedSlot, handoffNote)
            }
            assertEquals(400, rejected.statusCode)
            assertTrue(rejected.responseBody.orEmpty().contains("relay_slot_occupied"))
            assertFalse(recorded.get())

            val confirmed = repo.completeRelayDepositWithReadback(assignment, " $availableSlot ", " $handoffNote ")
            assertEquals(MissionStatus.DEPOSITED_AT_RELAY, confirmed.status)
            assertEquals(timestamp, confirmed.relayDepositedAt)
            assertEquals("PRC-FIXTURE", confirmed.relayParcelReference)
            assertEquals(listOf("mission-relay-relay-deposit", "mission-relay-relay-deposit"), writes.toList())
        } finally { client.close(); server.stop(0) }
    }

    @Test
    fun problemReportRetriesTheSameDraftAndReadsScopedReceiptAfterResponseLoss() = runBlocking {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val route = "/api/rider/missions/mission-1"
        val revision = "2026-11-08T10:00:00Z"
        val writes = CopyOnWriteArrayList<String>()
        val committed = AtomicBoolean(false)
        val released = AtomicBoolean(false)
        server.createContext(route) { exchange ->
            val response = """{"id":"mission-1","orderId":"fixture-order","deliveryCode":"fixture-delivery",
                "courierId":"fixture-courier","deliveryMode":"STANDARD","destinationType":"CUSTOMER_ADDRESS",
                "status":"ACCEPTED_BY_COURIER","updatedAt":"$revision"}""".toByteArray()
            exchange.responseHeaders.set("Content-Type", "application/json")
            exchange.sendResponseHeaders(200, response.size.toLong())
            exchange.responseBody.use { it.write(response) }
        }
        server.createContext("$route/problem") { exchange ->
            val status: Int
            val response: String
            if (exchange.requestMethod == "POST") {
                writes += exchange.requestBody.bufferedReader().use { it.readText() }
                if (writes.size == 2) committed.set(true)
                status = 503
                response = "{}"
            } else if (committed.get()) {
                status = 200
                response = """{"assignmentReleased":${released.get()},"incident":{"holder":"MERCHANT",
                    "nextAction":"WAIT_FOR_OPERATIONS","awaitingOperations":${!released.get()},"reasonCode":"PACKAGE_MISSING"}}"""
            } else {
                status = 404
                response = "{}"
            }
            val bytes = response.toByteArray()
            exchange.responseHeaders.set("Content-Type", "application/json")
            exchange.sendResponseHeaders(status, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.start()
        val client = RiderMissionApiClient("http://127.0.0.1:${server.address.port}", { "rider-fixture" })
        try {
            val repo = NetworkRiderMissionRepository(client)
            val mission = client.getMission("mission-1")
            val draft = RiderProblemDraft(RiderProblemReason.PACKAGE_MISSING, "  Parcel absent at counter.  ")
            val first = mission.fieldProblemReport(draft)
            assertFailsWith<RiderProblemUnconfirmedException> { repo.reportProblemWithReadback(mission, first) }
            assertEquals(1, writes.size)
            assertFalse(committed.get())

            val refreshed = client.getMission("mission-1")
            val result = repo.reportProblemWithReadback(refreshed, refreshed.fieldProblemReport(first.draft))
            assertTrue(result is RiderProblemReportResult.Receipt)
            assertEquals(RiderParcelHolder.MERCHANT, result.receipt.incident?.holder)
            assertTrue(result.receipt.incident?.awaitingOperations == true)
            assertEquals(2, writes.size)
            assertTrue(writes[0] == writes[1])
            val payload = Json.parseToJsonElement(writes.first()).jsonObject
            assertEquals("PACKAGE_MISSING", payload.getValue("reasonCode").jsonPrimitive.content)
            assertEquals("Parcel absent at counter.", payload.getValue("note").jsonPrimitive.content)
            assertEquals(revision, payload.getValue("expectedUpdatedAt").jsonPrimitive.content)

            released.set(true)
            assertTrue(repo.getProblemReceipt(mission.id)?.assignmentReleased == true)
            assertEquals(2, writes.size)
        } finally { client.close(); server.stop(0) }
    }

    @Test
    fun roadsidePhotoAndHandoffUseTheScopedMultipartReportAndReceiptAfterResponseLoss() = runBlocking {
        val path = "/api/rider/missions/mission-with-incident/problem"
        val revision = "2026-11-08T10:00:00Z"
        val jpeg = ByteArrayOutputStream().use { output ->
            check(ImageIO.write(BufferedImage(48, 32, BufferedImage.TYPE_INT_RGB), "jpeg", output))
            output.toByteArray()
        }
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val writes = AtomicInteger()
        val requests = CopyOnWriteArrayList<String>()
        server.createContext(path) { exchange ->
            val authorization = exchange.requestHeaders.getFirst("Authorization")
            val result: Pair<Int, String> = when {
                authorization != "Bearer rider-fixture" -> 401 to "{}"
                exchange.requestMethod == "POST" -> {
                    writes.incrementAndGet()
                    val type = exchange.requestHeaders.getFirst("Content-Type").orEmpty()
                    val body = exchange.requestBody.readBytes().toString(Charsets.ISO_8859_1)
                    val valid = type.startsWith("multipart/form-data") &&
                        "name=report" in body && "Content-Type: application/json" in body &&
                        "COLLISION" in body && revision in body && "Stopped off the road." in body &&
                        "\"requestParcelTransfer\":true" in body && "\"latitude\":6.145" in body &&
                        "\"longitude\":1.224" in body && "\"accuracyMeters\":9.0" in body &&
                        "name=evidenceSource" in body && "CAMERA_CAPTURE" in body &&
                        "name=photo" in body && "Content-Type: image/jpeg" in body &&
                        jpeg.toString(Charsets.ISO_8859_1) in body
                    requests += if (valid) "photo report" else "unexpected upload"
                    503 to "{}"
                }
                writes.get() == 1 && exchange.requestURI.rawQuery?.startsWith("idempotencyKey=mission-with-incident-problem-") == true -> {
                    requests += "scoped receipt"
                    200 to """{"assignmentReleased":false,"photoAttached":true,"requestParcelTransfer":true,"incident":{
                        "holder":"RIDER","nextAction":"KEEP_PARCEL_AND_CONTACT_OPERATIONS","photoAttached":true,
                        "reasonCode":"COLLISION","location":{"latitude":6.145,"longitude":1.224,"accuracyMeters":9.0},
                        "requestParcelTransfer":true}}"""
                }
                else -> 404 to "{}"
            }
            val (status, json) = result
            val response = json.toByteArray()
            exchange.responseHeaders.set("Content-Type", "application/json")
            exchange.sendResponseHeaders(status, response.size.toLong())
            exchange.responseBody.use { it.write(response) }
        }
        server.start()
        val client = RiderMissionApiClient("http://127.0.0.1:${server.address.port}", { "rider-fixture" })
        try {
            val repo = NetworkRiderMissionRepository(client)
            val assigned = DemoRiderData.missions.first().copy(
                id = "mission-with-incident", updatedAt = revision, status = MissionStatus.PICKED_UP_FROM_SELLER,
            )
            val location = RiderProblemLocation(latitude = 6.145, longitude = 1.224, accuracyMeters = 9.0)
            val draft = RiderProblemDraft(
                RiderProblemReason.COLLISION, "Stopped off the road.", RiderIncidentPhoto(jpeg),
                location = location, requestParcelTransfer = true,
            )
            val outcome = repo.reportProblemWithReadback(assigned, assigned.fieldProblemReport(draft))
            assertTrue(outcome is RiderProblemReportResult.Receipt)
            val incident = checkNotNull(outcome.receipt.incident)
            assertTrue(outcome.receipt.photoAttached)
            assertTrue(incident.photoAttached)
            assertTrue(outcome.receipt.requestParcelTransfer)
            assertEquals(RiderProblemReason.COLLISION, incident.reason)
            assertEquals(location, incident.location)
            assertEquals(listOf("photo report", "scoped receipt"), requests.toList())
            assertEquals(1, writes.get())
        } finally {
            client.close()
            server.stop(0)
        }
    }

    @Test
    fun unresolvedCustodyRemainsActiveUntilTheApiProvidesANewRoute() = runBlocking {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val phase = AtomicInteger(0)
        server.createContext("/api/rider/missions/mission-1") { exchange ->
            val detail = when (phase.get()) {
                0 -> "\"status\":\"PROBLEM_REPORTED\""
                1 -> """"status":"CANCELLED","incident":{"holder":"RIDER",
                      "nextAction":"KEEP_PARCEL_AND_CONTACT_OPERATIONS","awaitingOperations":true}"""
                else -> "\"status\":\"PICKED_UP_FROM_SELLER\",\"relayPointId\":\"replacement-relay\",\"dropoffName\":\"Fixture replacement relay\""
            }
            val response = """{"id":"mission-1","orderId":"fixture-order","deliveryCode":"fixture-delivery",
                "courierId":"fixture-courier","deliveryMode":"RELAY","destinationType":"RELAY_POINT",$detail}""".toByteArray()
            exchange.responseHeaders.set("Content-Type", "application/json")
            exchange.sendResponseHeaders(200, response.size.toLong())
            exchange.responseBody.use { it.write(response) }
        }
        server.start()
        val client = RiderMissionApiClient("http://127.0.0.1:${server.address.port}", { "rider-fixture" })
        try {
            val legacy = client.getMission("mission-1")
            assertTrue(legacy.isInProgress())
            assertNull(legacy.incident)
            phase.set(1)
            val held = client.getMission("mission-1")
            assertTrue(held.isInProgress())
            assertEquals(RiderParcelHolder.RIDER, held.incident?.holder)
            phase.set(2)
            val rerouted = client.getMission("mission-1")
            assertEquals(MissionStatus.PICKED_UP_FROM_SELLER, rerouted.status)
            assertEquals("Fixture replacement relay", rerouted.dropoffStop.title)
            assertEquals("replacement-relay", rerouted.relayPointId)
            assertNull(rerouted.incident)
        } finally { client.close(); server.stop(0) }
    }

    @Test
    fun merchantPickupRetriesTheSameAssignmentAfterAnUncommittedWriteAndReadsBackACommit() = runBlocking {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val reads = AtomicInteger()
        val writes = AtomicInteger()
        val acceptedAt = "2026-11-08T10:00:00Z"
        val pickupAt = "2026-11-08T10:10:00Z"
        val accepted = mission.dropLast(1) + ""","acceptedAt":"$acceptedAt","updatedAt":"2026-11-08T10:05:00Z"}"""
        val collected = accepted.replace("ACCEPTED_BY_COURIER", "PICKED_UP_FROM_SELLER").dropLast(1) +
            ""","pickupAt":"$pickupAt"}"""
        val route = "/api/rider/missions/mission-1"
        server.createContext(route) { exchange ->
            assertEquals("GET", exchange.requestMethod)
            reads.incrementAndGet()
            val bytes = (if (writes.get() < 2) accepted else collected).toByteArray()
            exchange.responseHeaders.set("Content-Type", "application/json")
            exchange.sendResponseHeaders(200, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.createContext("$route/pickup/complete") { exchange ->
            assertEquals("POST", exchange.requestMethod)
            val actual = Json.parseToJsonElement(exchange.requestBody.readBytes().decodeToString())
            val expected = """{"proofMetadata":"Fixture receipt","idempotencyKey":"mission-1-pickup-$acceptedAt","receivedPackageCount":2,"expectedAssignmentAt":"$acceptedAt"}"""
            assertEquals(Json.parseToJsonElement(expected), actual)
            writes.incrementAndGet()
            exchange.sendResponseHeaders(503, -1)
            exchange.close()
        }
        server.start()
        val repository = NetworkRiderMissionRepository(RiderMissionApiClient("http://127.0.0.1:${server.address.port}", { "rider-fixture" }))
        try {
            val assignment = repository.getMission("mission-1")
            assertEquals(2, assignment.expectedMerchantPickupCount())
            assertFailsWith<RiderPickupUnconfirmedException> {
                repository.completePickupWithReadback(assignment, " Fixture receipt ", 2)
            }
            assertEquals(1, writes.get())
            val pickup = repository.completePickupWithReadback(assignment, " Fixture receipt ", 2)
            assertEquals(MissionStatus.PICKED_UP_FROM_SELLER, pickup.status)
            assertEquals(pickupAt, pickup.pickupAt)
            assertEquals(2, writes.get())
            assertEquals(3, reads.get())
        } finally {
            repository.close()
            server.stop(0)
        }
    }

    @Test
    fun rememberedRouteRequiresAConfirmedAssignmentAndDoesNotSelectAnotherRoute() {
        val saved = DemoRiderData.missions.first().copy(status = MissionStatus.ACCEPTED_BY_COURIER)
        val other = saved.copy(id = "other-route")
        val returnedToDispatch = saved.copy(status = MissionStatus.OFFERED_TO_COURIER)
        val completed = saved.copy(status = MissionStatus.DELIVERED_TO_CUSTOMER)

        assertEquals(saved, listOf(other, saved).routeSummaryFor(saved.id))
        assertNull(listOf(other, saved).routeSummaryFor(null))
        assertNull(listOf(other, returnedToDispatch).routeSummaryFor(saved.id))
        assertEquals(completed, listOf(other, completed).routeSummaryFor(saved.id))
        assertTrue(completed.matchesRouteScope(saved))
        assertFalse(saved.copy(courierId = "other-rider").matchesRouteScope(saved))
        assertFalse(returnedToDispatch.matchesRouteScope(saved))
    }

    @Test
    fun proofRequestUsesJsonAndStableRetryKeyAndDoesNotMaskRejection() = runBlocking<Unit> {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        var calls = 0
        server.createContext("/api/rider/missions/mission-1/pickup/complete") { exchange ->
            calls++
            assertTrue(exchange.requestHeaders.getFirst("Content-Type").startsWith("application/json"))
            val body = exchange.requestBody.readBytes().decodeToString()
            assertEquals(Json.parseToJsonElement("""{"proofMetadata":"Receipt fixture","idempotencyKey":"pickup-1"}"""),
                Json.parseToJsonElement(body))
            val bytes = """{"code":"invalid_mission_transition","message":"Package is already delivered."}""".toByteArray()
            exchange.responseHeaders.set("Content-Type", "application/json")
            exchange.sendResponseHeaders(400, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.start()
        val client = RiderMissionApiClient("http://127.0.0.1:${server.address.port}", { "rider-fixture" })
        try {
            assertFailsWith<IllegalArgumentException> { client.markPickedUp("mission-1", null, "pickup-1") }
            assertFailsWith<IllegalArgumentException> { client.markPickedUp("mission-1", " \t ", "pickup-1") }
            assertEquals(0, calls)

            val error = assertFailsWith<RiderMissionApiException> {
                client.markPickedUp("mission-1", "Receipt fixture", "pickup-1")
            }
            assertEquals(400, error.statusCode)
            assertEquals(1, calls)
        } finally {
            client.close()
            server.stop(0)
        }
    }
}
