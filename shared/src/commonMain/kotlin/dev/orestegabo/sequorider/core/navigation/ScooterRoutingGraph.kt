package dev.orestegabo.sequorider.core.navigation

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull

internal data class ScooterRoutePoint(val latitude: Double, val longitude: Double) {
    internal fun isValid(): Boolean = latitude in -90.0..90.0 && longitude in -180.0..180.0
}

internal data class ScooterRouteBounds(val west: Double, val south: Double, val east: Double, val north: Double) {
    init {
        require(ScooterRoutePoint(south, west).isValid() && ScooterRoutePoint(north, east).isValid())
        require(west < east && south < north)
    }

    operator fun contains(point: ScooterRoutePoint): Boolean =
        point.latitude in south..north && point.longitude in west..east
}

internal data class ScooterRoutingEdge(val from: Int, val to: Int, val meters: Double)
internal data class ScooterTurnRestriction(val incoming: Int, val outgoing: Int)

internal class ScooterRoutingGraph(
    val bounds: ScooterRouteBounds,
    val nodes: List<ScooterRoutePoint>,
    val edges: List<ScooterRoutingEdge>,
    restrictedTurns: List<ScooterTurnRestriction>,
) {
    private val forbiddenTurns: Set<Long>
    private val outgoing: Array<IntArray>

    init {
        require(nodes.isNotEmpty() && nodes.all(ScooterRoutePoint::isValid)) { "Invalid scooter routing nodes" }
        require(edges.isNotEmpty()) { "No scooter routing edges" }
        val byFrom = Array(nodes.size) { mutableListOf<Int>() }
        edges.forEachIndexed { index, edge ->
            require(edge.from in nodes.indices && edge.to in nodes.indices && edge.from != edge.to &&
                nodes[edge.from] != nodes[edge.to] && edge.meters.isFinite() && edge.meters > 0) {
                "Invalid scooter routing edge"
            }
            byFrom[edge.from].add(index)
        }
        outgoing = Array(nodes.size) { byFrom[it].toIntArray() }
        forbiddenTurns = restrictedTurns.mapTo(mutableSetOf()) { turn ->
            require(turn.incoming in edges.indices && turn.outgoing in edges.indices &&
                edges[turn.incoming].to == edges[turn.outgoing].from) { "Invalid scooter turn restriction" }
            turnKey(turn.incoming, turn.outgoing)
        }
    }

    fun edgesLeaving(node: Int): IntArray = outgoing[node]

    fun turnAllowed(incoming: Int, outgoing: Int): Boolean = turnKey(incoming, outgoing) !in forbiddenTurns

    private fun turnKey(incoming: Int, outgoing: Int): Long = (incoming.toLong() shl 32) or outgoing.toLong()

    companion object {
        /**
         * Edge and node IDs are array indices. A prohibited turn names two directed edge IDs.
         * Coordinates in the asset use longitude first so they match the map geometry format.
         */
        fun fromJson(routing: JsonObject, bounds: ScooterRouteBounds): ScooterRoutingGraph {
            val nodes = routing.array("nodes").map { row ->
                val pair = row.tuple(2)
                ScooterRoutePoint(pair.number(1), pair.number(0))
            }
            val edges = routing.array("edges").map { row ->
                val edge = row.tuple(3)
                ScooterRoutingEdge(edge.index(0), edge.index(1), edge.number(2))
            }
            val turns = routing.array("restrictedTurns").map { row ->
                val pair = row.tuple(2)
                ScooterTurnRestriction(pair.index(0), pair.index(1))
            }
            return ScooterRoutingGraph(bounds, nodes, edges, turns)
        }

        private fun JsonObject.array(name: String): JsonArray =
            this[name] as? JsonArray ?: throw IllegalArgumentException("Invalid routing array: $name")

        private fun JsonElement.tuple(size: Int): JsonArray =
            (this as? JsonArray)?.takeIf { it.size == size } ?: throw IllegalArgumentException("Invalid routing tuple")

        private fun JsonArray.number(index: Int): Double =
            (this[index] as? JsonPrimitive)?.takeUnless { it.isString }?.doubleOrNull
                ?: throw IllegalArgumentException("Invalid routing number")

        private fun JsonArray.index(index: Int): Int =
            (this[index] as? JsonPrimitive)?.takeUnless { it.isString }?.intOrNull
                ?: throw IllegalArgumentException("Invalid routing index")
    }
}
