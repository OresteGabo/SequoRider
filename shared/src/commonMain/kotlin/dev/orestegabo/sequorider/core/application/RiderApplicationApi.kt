package dev.orestegabo.sequorider.core.application

import dev.orestegabo.sequorider.core.network.NetworkConfig
import dev.orestegabo.sequorider.core.network.RiderRequestSession
import dev.orestegabo.sequorider.core.network.createSequoHttpClient
import dev.orestegabo.sequorider.core.network.withRiderSession
import dev.orestegabo.sequorider.platform.RiderApplicationDocument
import dev.orestegabo.sequorider.platform.RiderApplicationInitialDocumentCountLimit
import dev.orestegabo.sequorider.platform.isRiderCameraJpeg
import dev.orestegabo.sequorider.platform.RiderApplicationDocumentTotalLimit
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.timeout
import io.ktor.client.request.forms.MultiPartFormDataContent
import io.ktor.client.request.forms.formData
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.encodeURLPathPart
import io.ktor.http.contentType
import kotlinx.serialization.Serializable

internal class RiderApplicationApi(
    private val baseUrl: String,
    private val client: HttpClient,
) {
    constructor(session: RiderRequestSession) : this(
        baseUrl = NetworkConfig.BaseUrl,
        client = createSequoHttpClient().withRiderSession(session),
    )

    suspend fun status(): RiderApplicationResponse =
        client.get(endpoint).body()

    suspend fun submit(application: RiderApplicationRequest): RiderApplicationResponse =
        client.post(endpoint) {
            contentType(ContentType.Application.Json)
            setBody(application)
        }.body()

    suspend fun setVerificationMethod(request: RiderVerificationMethodRequest): RiderApplicationResponse =
        client.post("$endpoint/verification-method") {
            contentType(ContentType.Application.Json)
            setBody(request)
        }.body()

    suspend fun respond(requestId: String, reply: RiderApplicationReply): RiderApplicationResponse {
        require(reply.note == null || reply.note.length <= RiderApplicationResponseNoteLimit)
        require(reply.note?.isNotBlank() == true || reply.files.isNotEmpty())
        require(reply.files.size <= RiderApplicationInitialDocumentCountLimit)
        require(reply.files.all(RiderApplicationDocument::isRiderCameraJpeg))
        require(reply.files.sumOf { it.bytes.size } <= RiderApplicationDocumentTotalLimit)
        val multipart = MultiPartFormDataContent(formData {
            append("idempotencyKey", reply.idempotencyKey)
            reply.note?.let { append("responseNote", it) }
            if (reply.files.isNotEmpty()) append("evidenceSource", "CAMERA_CAPTURE")
            reply.files.forEachIndexed { index, file ->
                append("files", file.bytes, Headers.build {
                    append(HttpHeaders.ContentType, ContentType.Image.JPEG.toString())
                    append(HttpHeaders.ContentDisposition, "filename=\"photo-${index + 1}.jpg\"")
                })
            }
        })
        return client.post("$endpoint/review-requests/${requestId.encodeURLPathPart()}/respond") {
            timeout {
                requestTimeoutMillis = 120_000L
                socketTimeoutMillis = 120_000L
            }
            contentType(multipart.contentType)
            setBody(multipart)
        }.body()
    }

    fun close() = client.close()

    private val endpoint = "${baseUrl.trimEnd('/')}/api/partner-applications/rider/me"
}

@Serializable
internal data class RiderApplicationRequest(
    val displayName: String,
    val vehicleType: String,
    val acknowledged: Boolean,
    val firstName: String? = null,
    val lastName: String? = null,
)

@Serializable
internal data class RiderApplicationResponse(
    val state: String,
    val contactAvailable: Boolean,
    val canAccessRiderWorkspace: Boolean,
    val submittedAt: String? = null,
    val updatedAt: String? = null,
    val decisionMessage: String? = null,
    val dispatchPaused: Boolean = false,
    val vehicleType: String? = null,
    val reviewRequests: List<RiderApplicationReviewRequest> = emptyList(),
    val verificationSites: List<RiderVerificationSite> = emptyList(),
    val verification: RiderVerification? = null,
    val displayName: String? = null,
    val firstName: String? = null,
    val lastName: String? = null,
)

@Serializable
internal data class RiderVerificationMethodRequest(
    val method: RiderVerificationMethod,
    val siteId: String?,
    val expectedApplicationUpdatedAt: String,
    val idempotencyKey: String,
)

@Serializable
internal enum class RiderVerificationMethod { IN_APP, IN_PERSON }

@Serializable
internal data class RiderVerification(
    val method: RiderVerificationMethod,
    val visit: RiderInPersonVisit? = null,
)

@Serializable
internal data class RiderVerificationSite(
    val id: String,
    val name: String,
    val address: String,
    val hours: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
)

@Serializable
internal data class RiderInPersonVisit(
    val reference: String,
    val site: RiderVerificationSite,
    val selectedAt: String,
    val verifiedAt: String? = null,
    val requiredOriginalKinds: List<String> = emptyList(),
    val qrRows: List<String> = emptyList(),
    val siteAvailable: Boolean = true,
)

@Serializable
internal data class RiderApplicationReviewRequest(
    val id: String,
    val message: String,
    val attachmentRequired: Boolean,
    val requestedAt: String,
    val respondedAt: String? = null,
    val responseNote: String? = null,
    val requiredPhotoKinds: List<String> = emptyList(),
    val attachments: List<RiderApplicationReviewAttachment> = emptyList(),
)

@Serializable
internal data class RiderApplicationReviewAttachment(
    val id: String,
    val fileName: String,
    val contentType: String,
    val byteSize: Int,
    val photoKind: String? = null,
)

internal const val RiderApplicationResponseNoteLimit = 2_000

internal class RiderApplicationReply(
    val note: String?,
    val files: List<RiderApplicationDocument>,
    val idempotencyKey: String,
)
