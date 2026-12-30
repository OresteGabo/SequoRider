package dev.orestegabo.sequorider.core.navigation

import kotlinx.serialization.json.JsonObject
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sqrt

internal data class ScooterRoutePosition(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Double? = null,
    val isCoarse: Boolean = false,
)

internal enum class ScooterRouteFailure {
    InvalidPosition,
    CoarsePosition,
    InaccuratePosition,
    OutsideCoverage,
    NoNearbyRoad,
    NoRoute,
}

internal sealed interface ScooterRouteResult {
    data class Found(
        val geometry: List<ScooterRoutePoint>,
        val distanceMeters: Double,
        val originSnapDistanceMeters: Double,
        val destinationSnapDistanceMeters: Double,
    ) : ScooterRouteResult

    data class Unavailable(val reason: ScooterRouteFailure) : ScooterRouteResult
}

/** Computes routes across the bundled directed graph without network requests. */
internal class OfflineScooterRouter(private val graph: ScooterRoutingGraph) {
    fun route(origin: ScooterRoutePosition, destination: ScooterRoutePosition): ScooterRouteResult {
        val originPoint = ScooterRoutePoint(origin.latitude, origin.longitude)
        val destinationPoint = ScooterRoutePoint(destination.latitude, destination.longitude)
        val failure = positionFailure(origin, originPoint) ?: positionFailure(destination, destinationPoint)
        if (failure != null) return ScooterRouteResult.Unavailable(failure)

        val start = snapToRoad(originPoint) ?: return ScooterRouteResult.Unavailable(ScooterRouteFailure.NoNearbyRoad)
        val end = snapToRoad(destinationPoint) ?: return ScooterRouteResult.Unavailable(ScooterRouteFailure.NoNearbyRoad)
        return shortestRoute(start, end)
    }

    private fun positionFailure(position: ScooterRoutePosition, point: ScooterRoutePoint): ScooterRouteFailure? = when {
        !point.isValid() -> ScooterRouteFailure.InvalidPosition
        position.isCoarse -> ScooterRouteFailure.CoarsePosition
        position.accuracyMeters != null && position.accuracyMeters !in 0.0..MaxAccuracyMeters ->
            ScooterRouteFailure.InaccuratePosition
        point !in graph.bounds -> ScooterRouteFailure.OutsideCoverage
        else -> null
    }

    private fun snapToRoad(point: ScooterRoutePoint): SegmentSnap? {
        // A local metric projection is sufficient for the short road segments in the Lomé graph.
        val metersPerLongitude = MetersPerLatitude * cos(point.latitude * PI / 180)
        var nearest: SegmentSnap? = null
        var nearestSquaredDistance = MaxSnapDistanceMeters * MaxSnapDistanceMeters
        for ((index, edge) in graph.edges.withIndex()) {
            val from = graph.nodes[edge.from]
            val to = graph.nodes[edge.to]
            val x = (from.longitude - point.longitude) * metersPerLongitude
            val y = (from.latitude - point.latitude) * MetersPerLatitude
            val dx = (to.longitude - from.longitude) * metersPerLongitude
            val dy = (to.latitude - from.latitude) * MetersPerLatitude
            val segmentLengthSquared = dx * dx + dy * dy
            if (segmentLengthSquared <= 0.0) continue
            val fraction = (-(x * dx + y * dy) / segmentLengthSquared).coerceIn(0.0, 1.0)
            val projectedX = x + fraction * dx
            val projectedY = y + fraction * dy
            val squaredDistance = projectedX * projectedX + projectedY * projectedY
            if (squaredDistance > nearestSquaredDistance || (nearest != null && squaredDistance == nearestSquaredDistance)) continue
            val node = when {
                fraction <= EndpointTolerance -> edge.from
                fraction >= 1 - EndpointTolerance -> edge.to
                else -> null
            }
            val snappedPoint = node?.let(graph.nodes::get) ?: ScooterRoutePoint(
                from.latitude + fraction * (to.latitude - from.latitude),
                from.longitude + fraction * (to.longitude - from.longitude),
            )
            nearestSquaredDistance = squaredDistance
            nearest = SegmentSnap(index, fraction, snappedPoint, sqrt(squaredDistance), node)
        }
        return nearest
    }

    private fun directionsAt(snap: SegmentSnap): List<SegmentSnap> {
        val edge = graph.edges[snap.edge]
        return buildList {
            for (index in graph.edgesLeaving(edge.from)) {
                if (graph.edges[index].to == edge.to) add(snap.copy(edge = index))
            }
            for (index in graph.edgesLeaving(edge.to)) {
                if (graph.edges[index].to == edge.from) add(snap.copy(edge = index, fraction = 1 - snap.fraction))
            }
        }
    }

    private fun shortestRoute(start: SegmentSnap, end: SegmentSnap): ScooterRouteResult {
        val distanceByEdge = DoubleArray(graph.edges.size) { Double.POSITIVE_INFINITY }
        val previousEdge = IntArray(graph.edges.size) { NoEdge }
        val frontier = ScooterRouteFrontier()
        val endByEdge = if (end.node == null) directionsAt(end).associateBy { it.edge } else emptyMap()
        var best: RouteEnd? = null

        fun finish(distance: Double, lastEdge: Int) {
            if (best?.let { distance >= it.distance } != true) {
                best = RouteEnd(distance, lastEdge)
            }
        }

        fun followEdge(index: Int, previous: Int, distance: Double, fromFraction: Double = 0.0) {
            val edge = graph.edges[index]
            endByEdge[index]?.let { target ->
                if (target.fraction >= fromFraction) {
                    finish(distance + (target.fraction - fromFraction) * edge.meters, previous)
                }
            }
            val endDistance = distance + (1 - fromFraction) * edge.meters
            if (endDistance < distanceByEdge[index]) {
                distanceByEdge[index] = endDistance
                previousEdge[index] = previous
                frontier.add(EdgeVisit(index, endDistance))
            }
        }

        val startNode = start.node
        if (startNode == null) {
            directionsAt(start).forEach { followEdge(it.edge, NoEdge, 0.0, it.fraction) }
        } else {
            if (startNode == end.node) finish(0.0, NoEdge)
            for (edge in graph.edgesLeaving(startNode)) followEdge(edge, NoEdge, 0.0)
        }

        while (true) {
            val visit = frontier.removeMin() ?: break
            if (best?.let { visit.distance >= it.distance } == true) break
            if (visit.distance != distanceByEdge[visit.edge]) continue
            val node = graph.edges[visit.edge].to
            if (node == end.node) finish(visit.distance, visit.edge)
            for (outgoing in graph.edgesLeaving(node)) {
                if (graph.turnAllowed(visit.edge, outgoing)) followEdge(outgoing, visit.edge, visit.distance)
            }
        }

        val routeEnd = best ?: return ScooterRouteResult.Unavailable(ScooterRouteFailure.NoRoute)
        val backtrack = mutableListOf<ScooterRoutePoint>()
        var edge = routeEnd.lastEdge
        while (edge != NoEdge) {
            backtrack.add(graph.nodes[graph.edges[edge].to])
            edge = previousEdge[edge]
        }
        val geometry = buildList {
            add(start.point)
            for (point in backtrack.asReversed()) if (last() != point) add(point)
            if (last() != end.point) add(end.point)
        }
        return ScooterRouteResult.Found(geometry, routeEnd.distance, start.distanceFromRoad, end.distanceFromRoad)
    }

    private data class SegmentSnap(
        val edge: Int,
        val fraction: Double,
        val point: ScooterRoutePoint,
        val distanceFromRoad: Double,
        val node: Int?,
    )

    private data class RouteEnd(val distance: Double, val lastEdge: Int)

    companion object {
        private const val MetersPerLatitude = 111_195.0
        private const val MaxAccuracyMeters = 100.0
        private const val MaxSnapDistanceMeters = 120.0
        private const val EndpointTolerance = 1e-8
        private const val NoEdge = -1

        fun fromRoutingJson(routing: JsonObject, bounds: ScooterRouteBounds): OfflineScooterRouter =
            OfflineScooterRouter(ScooterRoutingGraph.fromJson(routing, bounds))
    }
}

private data class EdgeVisit(val edge: Int, val distance: Double)

/** A common-code min heap for the Dijkstra frontier. */
private class ScooterRouteFrontier {
    private val visits = mutableListOf<EdgeVisit>()

    fun add(visit: EdgeVisit) {
        var index = visits.size
        visits.add(visit)
        while (index > 0) {
            val parent = (index - 1) / 2
            if (visits[parent].distance <= visit.distance) break
            visits[index] = visits[parent]
            index = parent
        }
        visits[index] = visit
    }

    fun removeMin(): EdgeVisit? {
        val first = visits.firstOrNull() ?: return null
        val last = visits.removeAt(visits.lastIndex)
        if (visits.isEmpty()) return first
        var index = 0
        while (index * 2 + 1 < visits.size) {
            val left = index * 2 + 1
            val right = left + 1
            val child = if (right < visits.size && visits[right].distance < visits[left].distance) right else left
            if (visits[child].distance >= last.distance) break
            visits[index] = visits[child]
            index = child
        }
        visits[index] = last
        return first
    }
}
