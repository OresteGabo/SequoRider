package dev.orestegabo.sequorider

import dev.orestegabo.sequorider.core.application.RiderApplicationApi
import dev.orestegabo.sequorider.core.application.RiderApplicationReply
import dev.orestegabo.sequorider.core.network.defaultNetworkJson
import dev.orestegabo.sequorider.platform.RiderApplicationDocumentLimit
import dev.orestegabo.sequorider.platform.RiderApplicationDocumentResult
import dev.orestegabo.sequorider.platform.riderApplicationDocument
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
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class RiderApplicationReviewTest {
    @Test
    fun replyUsesScopedMultipartAndReadsBackStaffRequestAndAttachments() = runBlocking {
        val pdf = "%PDF-1.6".encodeToByteArray()
        val jpeg = byteArrayOf(0xff.toByte(), 0xd8.toByte(), 0xff.toByte())
        val engine = MockEngine { request ->
            assertEquals(HttpMethod.Post, request.method)
            assertEquals("/api/partner-applications/rider/me/review-requests/request-1/respond", request.url.encodedPath)
            assertTrue(request.headers.getAll(HttpHeaders.ContentType).orEmpty().none { it == "application/json" })
            assertEquals("multipart", request.body.contentType?.contentType)
            val body = request.body.toByteArray().decodeToString()
            assertTrue("name=idempotencyKey\r\n" in body && "fixture-operation" in body)
            assertTrue("name=responseNote\r\n" in body && "Synthetic reply\nSecond line." in body)
            assertEquals(2, Regex("name=files(?:;|\\r\\n)").findAll(body).count())
            assertTrue("filename=\"permit.pdf\"" in body && "filename=\"vehicle.jpg\"" in body)
            respond(
                """{"state":"PENDING","contactAvailable":true,"canAccessRiderWorkspace":false,
                    "reviewRequests":[{"id":"request-1","message":"Attach the requested document.",
                    "attachmentRequired":true,"requestedAt":"2026-01-01T10:00:00Z","respondedAt":"2026-01-01T11:00:00Z",
                    "responseNote":"Synthetic reply","attachments":[{"id":"file-1","fileName":"permit.pdf",
                    "contentType":"application/pdf","byteSize":8}]}]}""",
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
            )
        }
        HttpClient(engine) {
            defaultRequest { headers { append(HttpHeaders.ContentType, ContentType.Application.Json.toString()) } }
            install(HttpTimeout)
            install(ContentNegotiation) { json(defaultNetworkJson) }
        }.use { client ->
            val files = listOf(
                assertIs<RiderApplicationDocumentResult.Picked>(riderApplicationDocument("permit.pdf", pdf, pdf.size)).document,
                assertIs<RiderApplicationDocumentResult.Picked>(riderApplicationDocument("vehicle.png", jpeg, jpeg.size)).document,
            )
            val response = RiderApplicationApi("http://127.0.0.1:55840", client).respond(
                "request-1", RiderApplicationReply("Synthetic reply\nSecond line.", files, "fixture-operation"),
            )
            val request = response.reviewRequests.single()
            assertEquals("2026-01-01T11:00:00Z", request.respondedAt)
            assertEquals("permit.pdf", request.attachments.single().fileName)
        }
    }

    @Test
    fun pickerChecksSizeAndSignatureBeforeAcceptingAFileName() {
        val text = "unrelated fixture content".encodeToByteArray()
        assertEquals(RiderApplicationDocumentResult.Unsupported, riderApplicationDocument("example.pdf", text, text.size))
        assertEquals(RiderApplicationDocumentResult.TooLarge,
            riderApplicationDocument("example.pdf", text, RiderApplicationDocumentLimit + 1))
        val pdf = "%PDF-1.6".encodeToByteArray()
        val selected = assertIs<RiderApplicationDocumentResult.Picked>(
            riderApplicationDocument("folder/example.pdf", pdf, pdf.size),
        )
        assertEquals("example.pdf", selected.document.name)
        assertEquals("application/pdf", selected.document.contentType)
    }
}
