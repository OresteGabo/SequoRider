package dev.orestegabo.sequorider

import dev.orestegabo.sequorider.core.application.RiderApplicationApi
import dev.orestegabo.sequorider.core.application.RiderApplicationRequest
import dev.orestegabo.sequorider.core.auth.AuthApiClient
import dev.orestegabo.sequorider.core.auth.hasRiderAccess
import dev.orestegabo.sequorider.core.auth.AuthApiException
import dev.orestegabo.sequorider.core.auth.AuthRepository
import dev.orestegabo.sequorider.core.auth.AuthSession
import dev.orestegabo.sequorider.core.auth.AuthSessionStore
import dev.orestegabo.sequorider.core.auth.CurrentUser
import dev.orestegabo.sequorider.core.auth.AuthUserMessage
import dev.orestegabo.sequorider.core.auth.SecureSessionCache
import dev.orestegabo.sequorider.core.auth.SecureTokenStorage
import dev.orestegabo.sequorider.core.network.RiderActionNeedsRetryException
import dev.orestegabo.sequorider.core.network.defaultNetworkJson
import dev.orestegabo.sequorider.core.network.withRiderSession
import dev.orestegabo.sequorider.core.missions.RiderMissionApiClient
import dev.orestegabo.sequorider.model.MissionStatus
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandler
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.http.content.TextContent
import io.ktor.serialization.kotlinx.json.json
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlinx.serialization.json.Json
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RiderSessionRenewalTest {
    @Test
    fun googleApplicantKeepsTheirOwnApplicationAcrossSessionRestore() = runBlocking {
        Fixture().use { fixture ->
            fixture.store.clear()
            fixture.secure.clearSession()
            fixture.googleRole = "CUSTOMER"

            val applicant = fixture.repository.loginWithGoogle("fixture-google-assertion")
            assertFalse(applicant.hasRiderAccess())
            assertEquals("google-refresh", fixture.secure.token)
            assertEquals(applicant, fixture.store.getRememberedUser())
            var submitted = false
            fixture.client("google-access") { request ->
                assertEquals("/api/partner-applications/rider/me", request.url.encodedPath)
                assertEquals("Bearer google-access", request.headers[HttpHeaders.Authorization])
                if (request.method == HttpMethod.Post) {
                    assertEquals(
                        Json.parseToJsonElement("""
                            {"displayName":"Kossi Amegah","firstName":"Kossi","lastName":"Amegah","vehicleType":"Moto","acknowledged":true}
                        """.trimIndent()),
                        Json.parseToJsonElement((request.body as TextContent).text),
                    )
                    submitted = true
                }
                val state = if (submitted) "PENDING" else "NEW"
                val names = if (request.method == HttpMethod.Post)
                    ""","displayName":"Kossi Amegah","firstName":"Kossi","lastName":"Amegah"""" else ""
                respond("""{"state":"$state","contactAvailable":true,"canAccessRiderWorkspace":false$names}""",
                    headers = headersOf(HttpHeaders.ContentType, "application/json"))
            }.use { client ->
                val api = RiderApplicationApi(BaseUrl, client)
                assertEquals("NEW", api.status().state)
                val response = api.submit(RiderApplicationRequest(
                    displayName = "Kossi Amegah",
                    vehicleType = "Moto",
                    acknowledged = true,
                    firstName = "Kossi",
                    lastName = "Amegah",
                ))
                assertEquals("PENDING", response.state)
                assertEquals("Kossi", response.firstName)
                assertEquals("Amegah", response.lastName)
                assertFalse(response.canAccessRiderWorkspace)
                assertEquals("PENDING", api.status().state)
            }

            Fixture(store = fixture.store, secure = fixture.secure).use { relaunched ->
                relaunched.googleRole = "CUSTOMER"
                assertEquals(applicant, relaunched.repository.restoreSavedSession())
                assertEquals("google-access", relaunched.repository.requestSession("google-access").accessToken())
            }
            fixture.repository.logout()
            assertEquals(1, fixture.logouts.get())
            assertNull(fixture.store.session)
            assertNull(fixture.store.getRememberedUser())
            assertNull(fixture.secure.token)

            fixture.googleRole = "COURIER"
            val rider = fixture.repository.loginWithGoogle("fixture-google-assertion")
            assertEquals(applicant.id, rider.id)
            assertTrue(rider.hasRiderAccess())
        }
    }

    @Test
    fun approvedGoogleWorkspaceStillEndsIfCourierRoleIsRemoved() = runBlocking {
        Fixture().use { fixture ->
            assertTrue(fixture.repository.loginWithGoogle("fixture-google-assertion").hasRiderAccess())
            fixture.googleRole = "CUSTOMER"
            val denied = assertFailsWith<AuthApiException> { fixture.repository.restoreSavedSession() }
            assertEquals(AuthUserMessage.RiderRoleRequired, denied.userMessage)
            assertNull(fixture.store.session)
            assertNull(fixture.secure.token)
        }
    }

    @Test
    fun suspendedProfileDoesNotOpenOrRememberWorkspace() = runBlocking {
        Fixture().use { fixture ->
            fixture.store.clear()
            fixture.secure.clearSession()
            fixture.googleStatus = "SUSPENDED"
            val denied = assertFailsWith<AuthApiException> { fixture.repository.loginWithGoogle("fixture-google-assertion") }
            assertEquals(AuthUserMessage.RiderAccountUnavailable, denied.userMessage)
            assertEquals(1, fixture.logouts.get())
            assertNull(fixture.store.getRememberedUser())
            assertNull(fixture.repository.requestSession("google-access").accessToken())
        }
    }

    @Test
    fun relaunchRenewsExpiredSessionAndLoadsTheAssignedMission() = runBlocking {
        Fixture().use { beforeRelaunch ->
            beforeRelaunch.restore()
            Fixture(store = beforeRelaunch.store, secure = beforeRelaunch.secure).use { relaunched ->
                relaunched.expiredProfileResponse = HttpStatusCode.Unauthorized
                assertEquals("rider-first", relaunched.restore()?.id)
                val client = relaunched.client(originToken = "renewed-access") { request ->
                    assertEquals("/api/rider/missions", request.url.encodedPath)
                    assertEquals("Bearer renewed-access", request.headers[HttpHeaders.Authorization])
                    respond("""[{"id":"mission-in-hand","deliveryCode":"delivery-one","orderId":"order-one",
                        "courierId":"linked-courier","deliveryMode":"STANDARD","status":"PICKED_UP_FROM_SELLER",
                        "destinationType":"CUSTOMER_ADDRESS"}]""", headers = headersOf(HttpHeaders.ContentType, "application/json"))
                }
                val missions = RiderMissionApiClient(BaseUrl, { null }, client)
                try {
                    val mission = missions.listMissions().single()
                    assertEquals("mission-in-hand", mission.id)
                    assertEquals(MissionStatus.PICKED_UP_FROM_SELLER, mission.status)
                    assertEquals(1, relaunched.refreshes.get())
                } finally { missions.close() }
            }
        }
    }

    @Test
    fun revokedRefreshEndsTheWorkspaceAndClearsBothStores() = runBlocking {
        Fixture().use { fixture ->
            fixture.restore()
            fixture.refreshResponse = HttpStatusCode.Unauthorized
            fixture.client { respond("", HttpStatusCode.Unauthorized) }.use { client ->
                assertEquals(401, assertFailsWith<AuthApiException> { client.get("$BaseUrl/api/rider/missions") }.statusCode)
            }
            assertEquals("expired-access", fixture.repository.sessionEnd.value?.originToken)
            assertEquals(AuthUserMessage.SessionRestoreFailed, fixture.repository.sessionEnd.value?.message)
            assertNull(fixture.store.session)
            assertNull(fixture.store.getRememberedUser())
            assertNull(fixture.secure.token)
        }
    }

    @Test
    fun transientProfileFailurePreservesRotationAndValidatesBeforeSendingAnotherRead() = runBlocking {
        val missionReads = AtomicInteger()
        Fixture().use { fixture ->
            fixture.restore()
            fixture.renewedProfileResponse = HttpStatusCode.ServiceUnavailable
            fixture.client { request ->
                missionReads.incrementAndGet()
                if (request.headers[HttpHeaders.Authorization] == "Bearer expired-access") {
                    respond("", HttpStatusCode.Unauthorized)
                } else respond("read completed")
            }.use { client ->
                repeat(2) {
                    assertEquals(503, assertFailsWith<AuthApiException> { client.get("$BaseUrl/api/rider/missions") }.statusCode)
                }
                assertEquals(1, missionReads.get())
                assertEquals("renewed-refresh", fixture.secure.token)
                assertNull(fixture.repository.sessionEnd.value)

                fixture.renewedProfileResponse = HttpStatusCode.OK
                assertEquals("read completed", client.get("$BaseUrl/api/rider/missions").bodyAsText())
                assertEquals(2, missionReads.get())
                assertEquals(1, fixture.refreshes.get())
            }
        }
    }

    @Test
    fun concurrentReadsRefreshOnceAndRepeatWithTheNewToken() = runBlocking {
        val bothRejected = CompletableDeferred<Unit>()
        val expiredReads = AtomicInteger()
        val renewedReads = AtomicInteger()
        Fixture().use { fixture ->
            fixture.restore()
            fixture.client {
                when (it.headers[HttpHeaders.Authorization]) {
                    "Bearer expired-access" -> {
                        if (expiredReads.incrementAndGet() == 2) bothRejected.complete(Unit)
                        bothRejected.await()
                        respond("", HttpStatusCode.Unauthorized)
                    }
                    "Bearer renewed-access" -> {
                        renewedReads.incrementAndGet()
                        respond("read completed")
                    }
                    else -> error("Unexpected bearer token")
                }
            }.use { client ->
                val results = withTimeout(3_000) {
                    List(2) { async { client.get("$BaseUrl/api/rider/missions").bodyAsText() } }.awaitAll()
                }
                assertEquals(List(2) { "read completed" }, results)
                assertEquals(2, expiredReads.get())
                assertEquals(2, renewedReads.get())
                assertEquals("expired-access", fixture.repository.workspaceOrigin("rider-first"))
                assertNull(fixture.repository.workspaceOrigin("different-account"))
                assertEquals(1, fixture.refreshes.get())
                assertEquals("renewed-refresh", fixture.secure.token)
            }
        }
    }

    @Test
    fun rejectedWriteRequiresAnExplicitRetryAfterRenewal() = runBlocking {
        val writes = AtomicInteger()
        Fixture().use { fixture ->
            fixture.restore()
            fixture.client {
                assertEquals(HttpMethod.Post, it.method)
                writes.incrementAndGet()
                when (it.headers[HttpHeaders.Authorization]) {
                    "Bearer expired-access" -> respond("", HttpStatusCode.Unauthorized)
                    "Bearer renewed-access" -> respond("write completed")
                    else -> error("Unexpected bearer token")
                }
            }.use { client ->
                assertFailsWith<RiderActionNeedsRetryException> { client.post("$BaseUrl/api/rider/missions/one/accept") }
                assertEquals(1, writes.get())
                assertEquals(1, fixture.refreshes.get())

                assertEquals("write completed", client.post("$BaseUrl/api/rider/missions/one/accept").bodyAsText())
                assertEquals(2, writes.get())
            }
        }
    }

    @Test
    fun previousWorkspaceCannotRefreshOrUseTheReplacementSession() = runBlocking {
        Fixture().use { fixture ->
            fixture.restore()
            val old = fixture.repository.requestSession("expired-access")
            fixture.repository.loginWithTestAccount("next-rider", "demo-password")
            val replacement = fixture.repository.requestSession("replacement-access")

            assertNull(old.accessToken())
            assertNull(old.refreshAfterUnauthorized("expired-access"))
            assertEquals("replacement-access", replacement.accessToken())
            assertEquals("replacement-refresh", fixture.secure.token)
            assertEquals(0, fixture.refreshes.get())

            fixture.repository.logout()
            assertNull(replacement.accessToken())
            assertNull(replacement.refreshAfterUnauthorized("replacement-access"))
            assertNull(fixture.store.session)
            assertNull(fixture.secure.token)
            assertEquals(0, fixture.refreshes.get())
        }
    }

    @Test
    fun lateReadFromPreviousAccountCannotPublishItsResponse() = runBlocking {
        val started = CompletableDeferred<Unit>()
        val finish = CompletableDeferred<Unit>()
        Fixture().use { fixture ->
            fixture.restore()
            fixture.client {
                started.complete(Unit)
                finish.await()
                respond("previous rider mission")
            }.use { client ->
                val read = async { client.get("$BaseUrl/api/rider/missions").bodyAsText() }
                try {
                    withTimeout(3_000) { started.await() }
                    fixture.repository.logout()
                    fixture.repository.loginWithGoogle("fixture-google-assertion")
                } finally { finish.complete(Unit) }
                withTimeout(3_000) { read.join() }
                assertTrue(read.isCancelled)
                assertEquals("google-access", fixture.repository.requestSession("google-access").accessToken())
            }
        }
    }

    @Test
    fun cancelledReadDoesNotReplayOrLoseTheReplacementRefreshToken() = runBlocking {
        val refreshing = CompletableDeferred<Unit>()
        val finishRefresh = CompletableDeferred<Unit>()
        val reads = AtomicInteger()
        Fixture { refreshing.complete(Unit); finishRefresh.await() }.use { fixture ->
            fixture.restore()
            fixture.client {
                reads.incrementAndGet()
                respond("", HttpStatusCode.Unauthorized)
            }.use { client ->
                val read = async { client.get("$BaseUrl/api/rider/missions") }
                try {
                    withTimeout(3_000) { refreshing.await() }
                } finally {
                    read.cancel()
                    finishRefresh.complete(Unit)
                }
                withTimeout(3_000) { read.join() }
                assertTrue(read.isCancelled)
                assertEquals(1, reads.get())
                assertEquals("renewed-access", fixture.store.session?.accessToken)
                assertEquals("renewed-refresh", fixture.secure.token)
            }
        }
    }

    @Test
    fun foreignOriginCannotReceiveBearerOrRefresh() = runBlocking {
        Fixture().use { fixture ->
            fixture.restore()
            fixture.client { error("Unexpected network request") }.use { client ->
                assertFailsWith<IllegalArgumentException> { client.get("https://different.example.invalid/api/rider/missions") }
            }
            assertEquals(0, fixture.refreshes.get())
        }
    }

    private class Fixture(
        val store: MemorySessionStore = MemorySessionStore(),
        val secure: MemoryTokens = MemoryTokens(),
        onRefresh: suspend () -> Unit = {},
    ) : AutoCloseable {
        val refreshes = AtomicInteger()
        val logouts = AtomicInteger()
        var expiredProfileResponse = HttpStatusCode.OK
        var renewedProfileResponse = HttpStatusCode.OK
        var refreshResponse = HttpStatusCode.OK
        var googleRole = "COURIER"
        var googleStatus = "ACTIVE"
        private var googleDeviceInUse = false
        private val authClient = mockClient { request ->
            val json = when (request.url.encodedPath) {
                "/api/auth/me" -> when (request.headers[HttpHeaders.Authorization]) {
                    "Bearer expired-access" -> {
                        if (expiredProfileResponse != HttpStatusCode.OK) return@mockClient respond("", expiredProfileResponse)
                        rider("rider-first")
                    }
                    "Bearer renewed-access" -> {
                        if (renewedProfileResponse != HttpStatusCode.OK) return@mockClient respond("", renewedProfileResponse)
                        rider("rider-first")
                    }
                    "Bearer google-access" -> rider("google-rider", googleRole, googleStatus, "GOOGLE")
                    "Bearer replacement-access" -> rider("rider-replacement")
                    else -> error("Unexpected bearer in user request")
                }
                "/api/auth/refresh" -> {
                    refreshes.incrementAndGet()
                    onRefresh()
                    if (refreshResponse != HttpStatusCode.OK) return@mockClient respond("", refreshResponse)
                    tokens("renewed")
                }
                "/api/auth/social/GOOGLE" -> {
                    assertEquals(HttpMethod.Post, request.method)
                    check(!googleDeviceInUse) { "Previous device session was not revoked" }
                    googleDeviceInUse = true
                    tokens("google")
                }
                "/api/auth/test-accounts/session" -> tokens("replacement")
                "/api/auth/logout" -> {
                    logouts.incrementAndGet()
                    googleDeviceInUse = false
                    "{}"
                }
                else -> error("Unexpected auth endpoint: ${request.url.encodedPath}")
            }
            respond(json, headers = headersOf(HttpHeaders.ContentType, "application/json"))
        }
        val repository = AuthRepository(
            AuthApiClient(BaseUrl, authClient, { "fixture-device" }, "LOCAL_FIXTURE"),
            store,
            SecureSessionCache(secure),
        )

        suspend fun restore() = repository.restoreSavedSession()

        fun client(originToken: String = "expired-access", handler: MockRequestHandler): HttpClient =
            mockClient(handler).withRiderSession(repository.requestSession(originToken), BaseUrl)

        override fun close() = repository.close()
    }

    private class MemorySessionStore : AuthSessionStore {
        var session: AuthSession? = AuthSession("expired-access", "expired-refresh", 3600)
        private var rememberedUser: CurrentUser? = null
        override suspend fun save(session: AuthSession) { this.session = session }
        override suspend fun get() = session
        override suspend fun saveRememberedUser(user: CurrentUser) { rememberedUser = user }
        override suspend fun getRememberedUser() = rememberedUser
        override suspend fun clear() { session = null; rememberedUser = null }
    }

    private class MemoryTokens : SecureTokenStorage {
        var token: String? = "expired-refresh"
        override suspend fun saveRefreshToken(token: String) { this.token = token }
        override suspend fun getRefreshToken() = token
        override suspend fun clearSession() { token = null }
    }

    private companion object {
        const val BaseUrl = "http://127.0.0.1:55840"

        fun mockClient(handler: MockRequestHandler): HttpClient = HttpClient(MockEngine(handler)) {
            expectSuccess = true
            install(ContentNegotiation) { json(defaultNetworkJson) }
        }

        fun tokens(prefix: String) =
            """{"accessToken":"$prefix-access","refreshToken":"$prefix-refresh","expiresIn":3600}"""

        fun rider(id: String, role: String = "COURIER", status: String = "ACTIVE", provider: String = "EMAIL") =
            """{"id":"$id","provider":"$provider","status":"$status","roles":["$role"]}"""
    }
}
