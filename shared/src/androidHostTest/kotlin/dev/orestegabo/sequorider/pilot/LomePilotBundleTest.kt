package dev.orestegabo.sequorider.pilot

import dev.orestegabo.sequorider.core.navigation.ScooterRoutePoint
import dev.orestegabo.sequorider.core.navigation.ScooterRouteResult
import dev.orestegabo.sequorider.ui.navigation.pilot.asRoutePosition
import dev.orestegabo.sequorider.ui.navigation.pilot.parseLomePilotBundle
import dev.orestegabo.sequorider.ui.navigation.pilot.progressFrom
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class LomePilotBundleTest {
    @Test
    fun bundledPublicPinsHaveAConnectedOfflineRoute() {
        val bundle = parseLomePilotBundle(File("src/commonMain/composeResources/files/lome_scooter_pilot.json").readText())
        val (pickup, dropoff) = bundle.demoPins
        val route = bundle.router.route(pickup.point.asRoutePosition(), dropoff.point.asRoutePosition())
        assertTrue(bundle.roads.isNotEmpty())
        assertTrue(route is ScooterRouteResult.Found)
        assertTrue(route.distanceMeters in 1_300.0..1_700.0)
        assertEquals(pickup.point, route.geometry.first())
        assertEquals(dropoff.point, route.geometry.last())
        assertTrue(route.geometry.all(bundle::contains))
    }

    @Test
    fun routeProgressDistinguishesMovementAlongTheLineFromDrift() {
        val route = ScooterRouteResult.Found(
            geometry = listOf(ScooterRoutePoint(6.125, 1.22), ScooterRoutePoint(6.125, 1.23)),
            distanceMeters = 1_100.0,
            originSnapDistanceMeters = 0.0,
            destinationSnapDistanceMeters = 0.0,
        )
        val onRoute = assertNotNull(route.progressFrom(ScooterRoutePoint(6.125, 1.225)))
        assertEquals(0.0, onRoute.fromRouteMeters, 0.1)
        assertEquals(550.0, onRoute.remainingMeters, 0.1)
        val offRoute = assertNotNull(route.progressFrom(ScooterRoutePoint(6.126, 1.225)))
        assertTrue(offRoute.fromRouteMeters > 100)
    }
}
