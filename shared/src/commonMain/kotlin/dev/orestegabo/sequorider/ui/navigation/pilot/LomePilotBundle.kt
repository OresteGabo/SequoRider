package dev.orestegabo.sequorider.ui.navigation.pilot

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import dev.orestegabo.sequorider.core.navigation.OfflineScooterRouter
import dev.orestegabo.sequorider.core.navigation.ScooterRouteBounds
import dev.orestegabo.sequorider.core.navigation.ScooterRoutePoint
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.jetbrains.compose.resources.ExperimentalResourceApi
import sequorider.shared.generated.resources.Res

internal data class LomePilotPin(val label: String, val point: ScooterRoutePoint)

internal data class LomeMapFeature(val kind: String, val points: List<ScooterRoutePoint>)

internal data class LomePilotBundle(
    val bounds: ScooterRouteBounds,
    val center: ScooterRoutePoint,
    val demoPins: List<LomePilotPin>,
    val roads: List<LomeMapFeature>,
    val areas: List<LomeMapFeature>,
    val attribution: String,
    val dataTimestamp: String,
    val router: OfflineScooterRouter,
) {
    fun contains(point: ScooterRoutePoint): Boolean =
        point.latitude in bounds.south..bounds.north && point.longitude in bounds.west..bounds.east
}

@OptIn(ExperimentalResourceApi::class)
@Composable
internal fun rememberLomePilotBundle(loadAttempt: Int): State<Result<LomePilotBundle>?> = produceState<Result<LomePilotBundle>?>(null, loadAttempt) {
    value = null
    value = try {
        val source = Res.readBytes("files/lome_scooter_pilot.json")
        Result.success(withContext(Dispatchers.Default) { parseLomePilotBundle(source.decodeToString()) })
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (failure: Exception) {
        Result.failure(failure)
    }
}

private val pilotJson = Json { ignoreUnknownKeys = true }

internal fun parseLomePilotBundle(source: String): LomePilotBundle {
    val root = pilotJson.parseToJsonElement(source).jsonObject
    require(root.getValue("schemaVersion").jsonPrimitive.int == 1)
    val metadata = pilotJson.decodeFromJsonElement<PilotMetadata>(root.getValue("metadata"))
    val map = pilotJson.decodeFromJsonElement<PilotMapFile>(root.getValue("map"))
    val (west, south, east, north) = metadata.bounds
    val bounds = ScooterRouteBounds(west, south, east, north)
    val bundle = LomePilotBundle(
        bounds = bounds,
        center = metadata.center.toMapPoint(),
        demoPins = metadata.demoPins.map { LomePilotPin(it.name, it.coordinate.toMapPoint()) },
        roads = map.roads.toFeatures(map.roadClasses),
        areas = map.areas.toFeatures(map.areaClasses ?: map.roadClasses),
        attribution = metadata.attribution,
        dataTimestamp = metadata.dataTimestamp,
        router = OfflineScooterRouter.fromRoutingJson(root.getValue("routing").jsonObject, bounds),
    )
    require(bundle.demoPins.size == 2 && bundle.demoPins.all { bundle.contains(it.point) && it.label.isNotBlank() })
    require(bundle.demoPins[0].point != bundle.demoPins[1].point && bundle.roads.isNotEmpty())
    require(bundle.contains(bundle.center) && bundle.attribution.isNotBlank())
    return bundle
}

private fun List<Double>.toMapPoint(): ScooterRoutePoint {
    require(size == 2)
    val (longitude, latitude) = this
    require(latitude in -85.0..85.0 && longitude in -180.0..180.0)
    return ScooterRoutePoint(latitude, longitude)
}

private fun List<JsonElement>.toFeatures(classes: List<String>): List<LomeMapFeature> = map { item ->
    val (index, coordinateList) = item.jsonArray
    val kind = classes[index.jsonPrimitive.int]
    val points = coordinateList.jsonArray.map {
        pilotJson.decodeFromJsonElement<List<Double>>(it).toMapPoint()
    }
    LomeMapFeature(kind, points)
}

@Serializable
private data class PilotMetadata(
    val bounds: List<Double>,
    val center: List<Double>,
    val demoPins: List<PilotPinFile>,
    val attribution: String,
    val dataTimestamp: String,
)

@Serializable
private data class PilotPinFile(val name: String, val coordinate: List<Double>)

@Serializable
private data class PilotMapFile(
    val roadClasses: List<String>,
    val roads: List<JsonElement>,
    val areaClasses: List<String>? = null,
    val areas: List<JsonElement>,
)
