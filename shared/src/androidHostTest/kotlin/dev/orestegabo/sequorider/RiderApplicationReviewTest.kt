package dev.orestegabo.sequorider

import dev.orestegabo.sequorider.core.application.RiderApplicationApi
import dev.orestegabo.sequorider.core.application.RiderApplicationReply
import dev.orestegabo.sequorider.core.network.defaultNetworkJson
import dev.orestegabo.sequorider.platform.RiderApplicationDocument
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.headers
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RiderApplicationReviewTest {
    @Test
    fun verificationUsesScopedCameraMultipartAndReadsBackTheEvidenceSlots() = runBlocking {
        val jpeg = ByteArrayOutputStream().use { output ->
            check(ImageIO.write(BufferedImage(48, 32, BufferedImage.TYPE_INT_RGB), "jpeg", output))
            output.toByteArray()
        }
        val engine = MockEngine { request ->
            assertEquals(HttpMethod.Post, request.method)
            assertEquals("/api/partner-applications/rider/me/review-requests/request-1/respond", request.url.encodedPath)
            assertTrue(request.headers.getAll(HttpHeaders.ContentType).orEmpty().none { it == "application/json" })
            assertEquals("multipart", request.body.contentType?.contentType)
            val body = request.body.toByteArray().decodeToString()
            assertTrue("name=idempotencyKey\r\n" in body && "fixture-operation" in body)
            assertTrue("name=evidenceSource\r\n" in body && "CAMERA_CAPTURE" in body)
            assertEquals(2, Regex("name=files(?:;|\\r\\n)").findAll(body).count())
            assertTrue("filename=\"photo-1.jpg\"" in body && "filename=\"photo-2.jpg\"" in body)
            assertFalse("original-name" in body)
            respond(
                """{"state":"PENDING","contactAvailable":true,"canAccessRiderWorkspace":false,"vehicleType":"Bicycle",
                    "reviewRequests":[{"id":"request-1","message":"Take the requested photos.","attachmentRequired":true,
                    "requiredPhotoKinds":["IDENTITY_PHOTO","PROFILE_PHOTO"],"requestedAt":"2026-01-01T10:00:00Z",
                    "respondedAt":"2026-01-01T11:00:00Z","attachments":[{"id":"file-1","fileName":"photo-1.jpg",
                    "contentType":"image/jpeg","byteSize":${jpeg.size},"photoKind":"IDENTITY_PHOTO"}]}]}""",
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
            )
        }
        HttpClient(engine) {
            defaultRequest { headers { append(HttpHeaders.ContentType, ContentType.Application.Json.toString()) } }
            install(HttpTimeout)
            install(ContentNegotiation) { json(defaultNetworkJson) }
        }.use { client ->
            val api = RiderApplicationApi("http://127.0.0.1:55840", client)
            val documents = List(2) { RiderApplicationDocument("original-name.jpg", "image/jpeg", jpeg) }
            val response = api.respond("request-1", RiderApplicationReply(null, documents, "fixture-operation"))
            val request = response.reviewRequests.single()
            assertEquals("Bicycle", response.vehicleType)
            assertEquals(listOf("IDENTITY_PHOTO", "PROFILE_PHOTO"), request.requiredPhotoKinds)
            assertEquals("2026-01-01T11:00:00Z", request.respondedAt)
            assertEquals("IDENTITY_PHOTO", request.attachments.single().photoKind)
        }
    }

    @Test
    fun supplementalNoteDoesNotClaimCameraEvidenceAndPdfIsNotSent() = runBlocking {
        var received = 0
        val engine = MockEngine { request ->
            received++
            val body = request.body.toByteArray().decodeToString()
            assertTrue("name=responseNote\r\n" in body && "Synthetic reply" in body)
            assertFalse("evidenceSource" in body || "name=files" in body)
            respond(
                """{"state":"PENDING","contactAvailable":true,"canAccessRiderWorkspace":false}""",
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
            )
        }
        HttpClient(engine) {
            install(HttpTimeout)
            install(ContentNegotiation) { json(defaultNetworkJson) }
        }.use { client ->
            val api = RiderApplicationApi("http://127.0.0.1:55840", client)
            val pdf = RiderApplicationDocument("document.pdf", "application/pdf", "%PDF-1.6".encodeToByteArray())
            assertFailsWith<IllegalArgumentException> {
                api.respond("supplemental", RiderApplicationReply(null, listOf(pdf), "upload-pdf"))
            }
            api.respond("supplemental", RiderApplicationReply("Synthetic reply", emptyList(), "reply-only"))
            assertEquals(1, received)
        }
    }
}
