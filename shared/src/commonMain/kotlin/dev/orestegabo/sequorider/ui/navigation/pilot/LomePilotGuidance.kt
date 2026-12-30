package dev.orestegabo.sequorider.ui.navigation.pilot

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import dev.orestegabo.sequorider.core.navigation.OfflineScooterRouter
import dev.orestegabo.sequorider.core.navigation.ScooterRoutePoint
import dev.orestegabo.sequorider.core.navigation.ScooterRoutePosition
import dev.orestegabo.sequorider.core.navigation.ScooterRouteResult
import dev.orestegabo.sequorider.platform.RiderPilotFix
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt

internal data class LomePilotGuidance(
    val result: ScooterRouteResult?,
    val progress: PilotRouteProgress?,
    val calculating: Boolean,
)

internal data class PilotRouteProgress(val fromRouteMeters: Double, val remainingMeters: Double)

internal fun ScooterRoutePoint.asRoutePosition(accuracy: Double? = null) =
    ScooterRoutePosition(latitude, longitude, accuracyMeters = accuracy)

internal fun RiderPilotFix.asRoutePoint() = ScooterRoutePoint(latitude, longitude)

@Composable
internal fun rememberLomePilotGuidance(
    router: OfflineScooterRouter,
    fix: RiderPilotFix?,
    destination: ScooterRoutePoint,
): LomePilotGuidance {
    var requestedFix by remember(router, destination) { mutableStateOf<RiderPilotFix?>(null) }
    var offRouteSamples by remember(router, destination) { mutableStateOf(0) }
    val request = requestedFix
    var result by remember(router, destination, request) { mutableStateOf<ScooterRouteResult?>(null) }
    val route = result as? ScooterRouteResult.Found
    val progress = remember(route, fix) { if (fix != null && route != null) route.progressFrom(fix.asRoutePoint()) else null }

    LaunchedEffect(router, destination, fix) {
        if (fix == null) {
            requestedFix = null
            offRouteSamples = 0
            return@LaunchedEffect
        }
        val previous = requestedFix
        if (previous == null) {
            requestedFix = fix
            return@LaunchedEffect
        }
        if (result == null || fix.timestampMillis <= previous.timestampMillis) return@LaunchedEffect

        val minimumOffset = max(30.0, (fix.accuracyMeters ?: 0f) + 10.0)
        val offRoute = progress?.let { it.fromRouteMeters > minimumOffset }
            ?: (planarDistance(previous.asRoutePoint(), fix.asRoutePoint()) > minimumOffset)
        offRouteSamples = if (offRoute) (offRouteSamples + 1).coerceAtMost(2) else 0
        if (offRouteSamples >= 2 && fix.timestampMillis - previous.timestampMillis >= 6_000) {
            requestedFix = fix
            offRouteSamples = 0
        }
    }
    LaunchedEffect(router, destination, request) {
        if (request != null) {
            result = withContext(Dispatchers.Default) {
                router.route(request.asRoutePoint().asRoutePosition(request.accuracyMeters?.toDouble()), destination.asRoutePosition())
            }
        }
    }
    return LomePilotGuidance(
        result = result.takeIf { fix != null },
        progress = progress,
        calculating = fix != null && result == null,
    )
}

internal fun ScooterRouteResult.Found.progressFrom(point: ScooterRoutePoint): PilotRouteProgress? {
    val first = geometry.firstOrNull() ?: return null
    if (geometry.size == 1) return PilotRouteProgress(planarDistance(point, first), 0.0)

    var walked = 0.0
    var nearest = Double.POSITIVE_INFINITY
    var alongNearest = 0.0
    val longitudeScale = longitudeMeterScale(point.latitude)
    for (index in 1 until geometry.size) {
        val start = geometry[index - 1]
        val end = geometry[index]
        val startX = (start.longitude - point.longitude) * longitudeScale
        val startY = (start.latitude - point.latitude) * LatitudeMeterScale
        val deltaX = (end.longitude - start.longitude) * longitudeScale
        val deltaY = (end.latitude - start.latitude) * LatitudeMeterScale
        val length = hypot(deltaX, deltaY)
        if (length == 0.0) continue
        val t = (-(startX * deltaX + startY * deltaY) / (length * length)).coerceIn(0.0, 1.0)
        val lateral = hypot(startX + deltaX * t, startY + deltaY * t)
        if (lateral < nearest) {
            nearest = lateral
            alongNearest = walked + length * t
        }
        walked += length
    }
    if (!nearest.isFinite() || walked == 0.0) return PilotRouteProgress(planarDistance(point, first), distanceMeters)
    return PilotRouteProgress(nearest, distanceMeters * ((walked - alongNearest) / walked).coerceIn(0.0, 1.0))
}

private fun planarDistance(first: ScooterRoutePoint, second: ScooterRoutePoint): Double =
    hypot(
        (first.latitude - second.latitude) * LatitudeMeterScale,
        (first.longitude - second.longitude) * longitudeMeterScale(first.latitude),
    )

private const val LatitudeMeterScale = 111_195.0

private fun longitudeMeterScale(latitude: Double): Double = LatitudeMeterScale * cos(latitude * PI / 180)

@Composable
internal fun pilotDistance(meters: Double): String {
    if (meters < 1_000.0) return "${meters.roundToInt()} m"
    val tenths = (meters / 100).roundToInt()
    val decimal = pilotText(".", ",")
    return "${tenths / 10}$decimal${tenths % 10} km"
}
