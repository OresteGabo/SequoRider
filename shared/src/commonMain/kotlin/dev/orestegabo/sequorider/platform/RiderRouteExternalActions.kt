package dev.orestegabo.sequorider.platform

import androidx.compose.runtime.Composable
import io.ktor.http.URLBuilder

internal data class RiderMapPin(val latitude: Double, val longitude: Double) {
    val coordinates: String get() = "$latitude,$longitude"
}

internal data class RiderDirectionsTarget(val query: String, val pin: RiderMapPin?) {
    val destination: String? get() = pin?.coordinates ?: query.trim().takeIf(String::isNotEmpty)

    fun googleMapsDirectionsUrl(): String? {
        val safeDestination = destination ?: return null
        return URLBuilder("https://www.google.com/maps/dir/").apply {
            parameters.append("api", "1")
            parameters.append("destination", safeDestination)
            parameters.append("travelmode", "driving")
            // Confirm text-only destinations in Maps before starting navigation.
            if (pin != null) parameters.append("dir_action", "navigate")
        }.buildString().takeIf { it.length <= 2048 }
    }
}

internal class RiderRouteExternalActions(
    val openDirections: suspend (RiderDirectionsTarget) -> Boolean,
    val copyLocation: (String) -> Unit,
    val call: suspend (String) -> Boolean,
    val composeMessage: suspend (String) -> Boolean,
)

@Composable
internal expect fun rememberRiderRouteExternalActions(): RiderRouteExternalActions
