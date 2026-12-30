package dev.orestegabo.sequorider.core.navigation

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject

class OfflineScooterRouterTest {
    private val bounds = ScooterRouteBounds(west = 1.15, south = 6.1, east = 1.3, north = 6.25)

    @Test
    fun loadsCompactLongitudeLatitudeGraphAndSnapsToPartialOneWayEdge() {
        val routing = Json.parseToJsonElement(
            """
            {
              "nodes": [[1.2, 6.17], [1.21, 6.17]],
              "edges": [[0, 1, 1000]],
              "restrictedTurns": []
            }
            """.trimIndent(),
        ).jsonObject
        val router = OfflineScooterRouter.fromRoutingJson(routing, bounds)
        val start = ScooterRoutePosition(6.1701, 1.2025, accuracyMeters = 15.0)
        val end = ScooterRoutePosition(6.1701, 1.2075)

        val path = assertIs<ScooterRouteResult.Found>(router.route(start, end))
        assertEquals(500.0, path.distanceMeters, absoluteTolerance = 0.0001)
        assertEquals(2, path.geometry.size)
        assertEquals(6.17, path.geometry.first().latitude, absoluteTolerance = 0.0000001)
        assertEquals(1.2025, path.geometry.first().longitude, absoluteTolerance = 0.0000001)
        assertEquals(1.2075, path.geometry.last().longitude, absoluteTolerance = 0.0000001)
        assertTrue(path.originSnapDistanceMeters in 11.0..12.0)
        assertTrue(path.destinationSnapDistanceMeters in 11.0..12.0)
        assertEquals(ScooterRouteResult.Unavailable(ScooterRouteFailure.NoRoute), router.route(end, start))
    }

    @Test
    fun weightedDistanceCanChooseMoreEdges() {
        val nodes = listOf(
            ScooterRoutePoint(6.170, 1.200),
            ScooterRoutePoint(6.172, 1.204),
            ScooterRoutePoint(6.170, 1.208),
            ScooterRoutePoint(6.170, 1.202),
            ScooterRoutePoint(6.170, 1.205),
        )
        val router = router(nodes, listOf(
            ScooterRoutingEdge(0, 1, 600.0),
            ScooterRoutingEdge(1, 2, 600.0),
            ScooterRoutingEdge(0, 3, 220.0),
            ScooterRoutingEdge(3, 4, 330.0),
            ScooterRoutingEdge(4, 2, 330.0),
        ))

        val path = assertIs<ScooterRouteResult.Found>(router.route(nodes[0].position(), nodes[2].position()))
        assertEquals(listOf(nodes[0], nodes[3], nodes[4], nodes[2]), path.geometry)
        assertEquals(880.0, path.distanceMeters)
    }

    @Test
    fun arrivalOnDifferentEdgeCanUseARestrictedJunction() {
        val nodes = listOf(
            ScooterRoutePoint(6.170, 1.200),
            ScooterRoutePoint(6.170, 1.204),
            ScooterRoutePoint(6.170, 1.208),
            ScooterRoutePoint(6.173, 1.204),
        )
        val router = router(
            nodes,
            listOf(
                ScooterRoutingEdge(0, 1, 440.0),
                ScooterRoutingEdge(1, 2, 440.0),
                ScooterRoutingEdge(0, 3, 560.0),
                ScooterRoutingEdge(3, 1, 330.0),
            ),
            listOf(ScooterTurnRestriction(incoming = 0, outgoing = 1)),
        )

        val path = assertIs<ScooterRouteResult.Found>(router.route(nodes[0].position(), nodes[2].position()))
        assertEquals(listOf(nodes[0], nodes[3], nodes[1], nodes[2]), path.geometry)
        assertEquals(1330.0, path.distanceMeters)

        // Snapping inside the final road must still obey the turn into that road.
        val partial = assertIs<ScooterRouteResult.Found>(
            router.route(nodes[0].position(), ScooterRoutePosition(6.17, 1.206)),
        )
        assertEquals(listOf(nodes[0], nodes[3], nodes[1]), partial.geometry.dropLast(1))
        assertEquals(1110.0, partial.distanceMeters, absoluteTolerance = 0.0001)
    }

    @Test
    fun oppositeEligibleDirectionsShareAPhysicalSnap() {
        val nodes = listOf(ScooterRoutePoint(6.17, 1.20), ScooterRoutePoint(6.17, 1.21))
        val router = router(nodes, listOf(
            ScooterRoutingEdge(0, 1, 1000.0),
            ScooterRoutingEdge(1, 0, 1000.0),
        ))
        val first = ScooterRoutePosition(6.17, 1.202)
        val second = ScooterRoutePosition(6.17, 1.209)

        val reverse = assertIs<ScooterRouteResult.Found>(router.route(second, first))
        assertEquals(700.0, reverse.distanceMeters, absoluteTolerance = 0.0001)
        val arrived = assertIs<ScooterRouteResult.Found>(router.route(first, first))
        assertEquals(0.0, arrived.distanceMeters)
        assertEquals(1, arrived.geometry.size)
    }

    @Test
    fun rejectsPositionsOutsideCoverageOrUnfitForLocalRouting() {
        val nodes = listOf(ScooterRoutePoint(6.17, 1.20), ScooterRoutePoint(6.17, 1.21))
        val router = router(nodes, listOf(ScooterRoutingEdge(0, 1, 1000.0)))
        val pin = nodes.first().position()
        val invalidPositions = mapOf(
            pin.copy(latitude = Double.NaN) to ScooterRouteFailure.InvalidPosition,
            pin.copy(isCoarse = true) to ScooterRouteFailure.CoarsePosition,
            pin.copy(accuracyMeters = 101.0) to ScooterRouteFailure.InaccuratePosition,
            pin.copy(accuracyMeters = Double.NaN) to ScooterRouteFailure.InaccuratePosition,
            pin.copy(latitude = 7.0) to ScooterRouteFailure.OutsideCoverage,
            pin.copy(latitude = 6.18) to ScooterRouteFailure.NoNearbyRoad,
        )

        for ((invalid, reason) in invalidPositions) {
            assertEquals(ScooterRouteResult.Unavailable(reason), router.route(pin, invalid))
        }
    }

    @Test
    fun rejectsRestrictionsThatDoNotMeetAtANode() {
        val routing = Json.parseToJsonElement(
            """
            {
              "nodes": [[1.2, 6.17], [1.21, 6.17], [1.22, 6.17], [1.23, 6.17]],
              "edges": [[0, 1, 1000], [2, 3, 1000]],
              "restrictedTurns": [[0, 1]]
            }
            """.trimIndent(),
        ).jsonObject
        assertFailsWith<IllegalArgumentException> { OfflineScooterRouter.fromRoutingJson(routing, bounds) }
    }

    private fun ScooterRoutePoint.position() = ScooterRoutePosition(latitude, longitude)

    private fun router(
        nodes: List<ScooterRoutePoint>,
        edges: List<ScooterRoutingEdge>,
        restrictedTurns: List<ScooterTurnRestriction> = emptyList(),
    ) = OfflineScooterRouter(ScooterRoutingGraph(bounds, nodes, edges, restrictedTurns))
}
