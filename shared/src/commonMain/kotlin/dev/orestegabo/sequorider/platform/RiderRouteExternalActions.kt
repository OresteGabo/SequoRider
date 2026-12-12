package dev.orestegabo.sequorider.platform

import androidx.compose.runtime.Composable

internal data class RiderMapPin(val latitude: Double, val longitude: Double) {
    val coordinates: String get() = "$latitude,$longitude"
}

internal data class RiderDirectionsTarget(val query: String, val pin: RiderMapPin?)

internal class RiderRouteExternalActions(
    val openDirections: suspend (RiderDirectionsTarget) -> Boolean,
    val copyLocation: (String) -> Unit,
    val call: suspend (String) -> Boolean,
)

@Composable
internal expect fun rememberRiderRouteExternalActions(): RiderRouteExternalActions
