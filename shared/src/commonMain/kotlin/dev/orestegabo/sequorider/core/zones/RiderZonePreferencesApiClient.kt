package dev.orestegabo.sequorider.core.zones

import dev.orestegabo.sequorider.core.network.NetworkConfig
import dev.orestegabo.sequorider.core.network.RiderRequestSession
import dev.orestegabo.sequorider.core.network.createSequoHttpClient
import dev.orestegabo.sequorider.core.network.withRiderSession
import dev.orestegabo.sequorider.model.RiderZonePreferences
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import kotlinx.serialization.Serializable

internal class RiderZonePreferencesApiClient(
    session: RiderRequestSession,
    baseUrl: String = NetworkConfig.BaseUrl,
) {
    private val httpClient = createSequoHttpClient(baseUrl = baseUrl).withRiderSession(session, baseUrl)
    private val url = "${baseUrl.trimEnd('/')}/api/rider/zones/preferences"

    suspend fun preferences(): RiderZonePreferences = httpClient.get(url).body()

    suspend fun savePreferences(disabledZoneIds: Set<String>, expectedVersion: Long): RiderZonePreferences =
        httpClient.put(url) {
            setBody(RiderZonePreferencesUpdate(disabledZoneIds.sorted(), expectedVersion))
        }.body()

    fun close() = httpClient.close()
}

@Serializable
private data class RiderZonePreferencesUpdate(
    val disabledZoneIds: List<String>,
    val expectedVersion: Long,
)
