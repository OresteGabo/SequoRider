package dev.orestegabo.sequorider.core.application

import dev.orestegabo.sequorider.core.network.NetworkConfig
import dev.orestegabo.sequorider.core.network.RiderRequestSession
import dev.orestegabo.sequorider.core.network.createSequoHttpClient
import dev.orestegabo.sequorider.core.network.withRiderSession
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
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

    fun close() = client.close()

    private val endpoint = "${baseUrl.trimEnd('/')}/api/partner-applications/rider/me"
}

@Serializable
internal data class RiderApplicationRequest(
    val displayName: String,
    val city: String,
    val neighborhood: String,
    val vehicleType: String,
    val acknowledged: Boolean,
    val landmark: String? = null,
)

@Serializable
internal data class RiderApplicationResponse(
    val state: String,
    val contactAvailable: Boolean,
    val canAccessRiderWorkspace: Boolean,
    val submittedAt: String? = null,
    val updatedAt: String? = null,
)
