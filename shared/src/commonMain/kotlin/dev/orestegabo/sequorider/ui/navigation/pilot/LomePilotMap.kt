package dev.orestegabo.sequorider.ui.navigation.pilot

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.orestegabo.sequorider.core.navigation.ScooterRoutePoint
import dev.orestegabo.sequorider.platform.RiderPilotFix
import dev.orestegabo.sequorider.ui.navigation.useNightRiderMap
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.tan

@Composable
internal fun useLomePilotNight(
    bundle: LomePilotBundle,
    pickup: ScooterRoutePoint?,
    dropoff: ScooterRoutePoint?,
    fix: RiderPilotFix?,
): Boolean {
    val gpsPoint = fix?.let { ScooterRoutePoint(it.latitude, it.longitude) }?.takeIf(bundle::contains)
    val solarReference = gpsPoint ?: pickup?.takeIf(bundle::contains) ?: dropoff?.takeIf(bundle::contains)
    return useNightRiderMap(solarReference)
}

@Composable
internal fun LomePilotMap(
    bundle: LomePilotBundle,
    pickup: ScooterRoutePoint?,
    dropoff: ScooterRoutePoint?,
    planned: List<ScooterRoutePoint>,
    live: List<ScooterRoutePoint>,
    fix: RiderPilotFix?,
    onSelectPoint: ((ScooterRoutePoint) -> Unit)?,
    modifier: Modifier = Modifier,
    night: Boolean = useLomePilotNight(bundle, pickup, dropoff, fix),
    interactive: Boolean = true,
) {
    val palette = if (night) DarkMap else LightMap
    val uriHandler = LocalUriHandler.current
    val projection = remember(bundle) { LomeProjection(bundle) }
    val geometry = remember(bundle) { PilotMapPaths(projection, bundle) }
    val pickupPoint = remember(projection, pickup) { pickup?.let(projection::project) }
    val dropoffPoint = remember(projection, dropoff) { dropoff?.let(projection::project) }
    val singleTarget = if (pickupPoint != null && dropoffPoint != null) null else pickupPoint ?: dropoffPoint
    val fitted = remember(projection, pickupPoint, dropoffPoint) {
        when {
            pickupPoint != null && dropoffPoint != null -> projection.fit(pickupPoint, dropoffPoint)
            singleTarget != null -> PilotMapCamera(singleTarget, 14f)
            else -> PilotMapCamera(projection.project(bundle.center), 1f)
        }
    }
    var camera by remember(fitted) { mutableStateOf(fitted) }
    val plannedPath = remember(projection, planned) { projection.path(planned) }
    val livePath = remember(projection, live) { projection.path(live) }
    val gpsPoint = fix?.let { ScooterRoutePoint(it.latitude, it.longitude) }?.takeIf(bundle::contains)
    LaunchedEffect(fitted, gpsPoint != null) {
        if (singleTarget != null && gpsPoint != null && camera == fitted) {
            camera = projection.fit(singleTarget, projection.project(gpsPoint))
        }
    }
    val currentSelector by rememberUpdatedState(onSelectPoint)
    val mapDescription = if (singleTarget != null) {
        pilotText("Offline map of Lomé with the saved stop", "Carte hors ligne de Lomé avec le point enregistré")
    } else pilotText("Lomé street map", "Carte des rues de Lomé")
    val gestures = Modifier
        .pointerInput(projection) {
            detectTransformGestures { centroid, pan, zoomChange, _ ->
                val dimensions = Size(size.width.toFloat(), size.height.toFloat())
                val scale = projection.scale(dimensions, camera.zoom)
                if (scale <= 0f) return@detectTransformGestures
                val zoom = (camera.zoom * zoomChange).coerceIn(1f, 35f)
                val anchor = camera.center + (centroid - dimensions.midpoint) / scale
                val center = anchor - (centroid + pan - dimensions.midpoint) / projection.scale(dimensions, zoom)
                camera = PilotMapCamera(projection.clampCenter(center), zoom)
            }
        }
        .then(if (onSelectPoint == null) Modifier else Modifier.pointerInput(projection) {
            detectTapGestures { tap ->
                val dimensions = Size(size.width.toFloat(), size.height.toFloat())
                if (size.width > 0 && size.height > 0) {
                    val point = projection.unproject(camera.center + (tap - dimensions.midpoint) / projection.scale(dimensions, camera.zoom))
                    if (bundle.contains(point)) currentSelector?.invoke(point)
                }
            }
        })
    BoxWithConstraints(modifier.clip(RoundedCornerShape(14.dp)).background(palette.ground)) {
        Canvas(
            Modifier.matchParentSize().then(if (interactive) gestures else Modifier)
                .semantics { contentDescription = mapDescription },
        ) {
            val scale = projection.scale(size, camera.zoom)
            if (scale <= 0f) return@Canvas
            fun screen(point: Offset): Offset = (point - camera.center) * scale + size.midpoint
            withTransform({
                translate(size.width / 2f, size.height / 2f)
                scale(scale, scale, Offset.Zero)
                translate(-camera.center.x, -camera.center.y)
            }) {
                geometry.areas.forEach { (kind, path) ->
                    val color = when (kind) {
                        "water" -> palette.water
                        "park", "green", "vegetation" -> palette.green
                        else -> palette.blocks
                    }
                    drawPath(path, color)
                }
                geometry.roads.entries.sortedBy { roadWidth(it.key) }.forEach { (kind, path) ->
                    val width = roadWidth(kind).dp.toPx() / scale
                    val style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    drawPath(path, if (roadWidth(kind) >= 1.7f) palette.mainRoad else palette.road, style = style)
                }
                if (planned.isNotEmpty()) {
                    val width = if (live.isEmpty()) 5.dp else 3.dp
                    drawRoute(plannedPath, if (live.isEmpty()) palette.route else palette.secondaryRoute, width.toPx() / scale)
                }
                if (live.isNotEmpty()) drawRoute(livePath, palette.route, 5.dp.toPx() / scale)
            }
            if (singleTarget == null) {
                pickupPoint?.let { drawPin(screen(it), palette.pickup, 8.dp.toPx()) }
                dropoffPoint?.let { drawPin(screen(it), palette.dropoff, 8.dp.toPx()) }
            }
            if (gpsPoint != null) {
                val position = screen(projection.project(gpsPoint))
                fix.accuracyMeters?.takeIf { it.isFinite() && it > 0f }?.let { accuracy ->
                    val radius = (accuracy * scale / projection.metersPerDegree).coerceIn(5.dp.toPx(), 160.dp.toPx())
                    drawCircle(palette.gps.copy(alpha = 0.17f), radius, position)
                }
                drawPin(position, palette.gps, 7.dp.toPx())
            }
            if (singleTarget != null) {
                drawPin(screen(singleTarget), if (pickupPoint != null) palette.pickup else palette.dropoff, 8.dp.toPx())
            }
        }
        if (interactive) {
            val controls: @Composable () -> Unit = {
                MapControl("+", pilotText("Zoom in", "Zoom avant"), palette) {
                    camera = camera.copy(zoom = (camera.zoom * 1.5f).coerceAtMost(35f))
                }
                MapControl("−", pilotText("Zoom out", "Zoom arrière"), palette) {
                    camera = camera.copy(zoom = (camera.zoom / 1.5f).coerceAtLeast(1f))
                }
                MapControl("◎", pilotText("Recenter map", "Recentrer la carte"), palette) {
                    camera = gpsPoint?.let { point ->
                        val riderPoint = projection.project(point)
                        if (singleTarget != null) projection.fit(singleTarget, riderPoint)
                        else PilotMapCamera(riderPoint, camera.zoom)
                    } ?: fitted
                }
            }
            val controlsModifier = Modifier.align(Alignment.TopEnd).padding(10.dp)
            if (maxHeight < 170.dp) {
                Row(controlsModifier, horizontalArrangement = Arrangement.spacedBy(6.dp)) { controls() }
            } else {
                Column(controlsModifier, verticalArrangement = Arrangement.spacedBy(6.dp)) { controls() }
            }
        }
        Surface(
            onClick = { runCatching { uriHandler.openUri("https://www.openstreetmap.org/copyright") } },
            modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp),
            shape = RoundedCornerShape(4.dp),
            color = palette.chrome,
            contentColor = palette.onChrome,
        ) {
            Text(
                bundle.attribution,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}

@Composable
private fun MapControl(glyph: String, description: String, palette: PilotMapPalette, onClick: () -> Unit) {
    Surface(
        modifier = Modifier.size(44.dp).semantics { contentDescription = description },
        onClick = onClick,
        shape = CircleShape,
        shadowElevation = 1.dp,
        color = palette.chrome,
        contentColor = palette.onChrome,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(glyph, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
internal fun LomePilotLegend(night: Boolean, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val palette = if (night) DarkMap else LightMap
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        listOf(
            pilotText("Pickup", "Retrait") to palette.pickup,
            pilotText("Drop-off", "Livraison") to palette.dropoff,
            "GPS" to palette.gps,
        ).forEach { (label, color) ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Box(Modifier.size(8.dp).background(color, CircleShape))
                Text(label, style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
            }
        }
    }
}

private data class PilotMapCamera(val center: Offset, val zoom: Float)

private data class PilotMapPalette(
    val ground: Color, val water: Color, val green: Color, val blocks: Color,
    val road: Color, val mainRoad: Color, val route: Color, val secondaryRoute: Color,
    val pickup: Color, val dropoff: Color, val gps: Color,
    val chrome: Color, val onChrome: Color,
)

private val LightMap = PilotMapPalette(
    Color(0xFFF4F2E9), Color(0xFFABCED7), Color(0xFFDCE7D3), Color(0xFFE6DFD2),
    Color(0xFFC9C6B9), Color(0xFFDEAA65), Color(0xFF126046), Color(0xFF6D937F),
    Color(0xFF13795A), Color(0xFF984329), Color(0xFF2668D7),
    Color(0xFFFFFFFB), Color(0xFF233730),
)
private val DarkMap = PilotMapPalette(
    Color(0xFF242B29), Color(0xFF274A5D), Color(0xFF344A36), Color(0xFF393936),
    Color(0xFF646766), Color(0xFFB78855), Color(0xFF7EDAB3), Color(0xFF78A092),
    Color(0xFF419B77), Color(0xFFEB9B77), Color(0xFF579DFF),
    Color(0xFF292F2C), Color(0xFFF0F5F0),
)

private data class PilotMapPaths(val areas: Map<String, Path>, val roads: Map<String, Path>) {
    constructor(projection: LomeProjection, bundle: LomePilotBundle) : this(
        projection.paths(bundle.areas, closed = true),
        projection.paths(bundle.roads, closed = false),
    )
}

private class LomeProjection(bundle: LomePilotBundle) {
    private val west = bundle.bounds.west
    private val south = bundle.bounds.south
    private val east = bundle.bounds.east
    private val north = bundle.bounds.north
    private val latitudeOrigin = mercatorY(bundle.center.latitude)
    private val longitudeOrigin = bundle.center.longitude
    private val topLeft = project(ScooterRoutePoint(north, west))
    private val bottomRight = project(ScooterRoutePoint(south, east))
    private val mapWidth = bottomRight.x - topLeft.x
    private val mapHeight = bottomRight.y - topLeft.y
    val metersPerDegree = (111_195 * kotlin.math.cos(bundle.center.latitude * PI / 180)).toFloat()

    fun project(point: ScooterRoutePoint) =
        Offset((point.longitude - longitudeOrigin).toFloat(), (mercatorY(point.latitude) - latitudeOrigin).toFloat())

    fun unproject(point: Offset): ScooterRoutePoint {
        val latitude = (2 * atan(exp(-(latitudeOrigin + point.y) * PI / 180)) - PI / 2) * 180 / PI
        return ScooterRoutePoint(latitude, longitudeOrigin + point.x)
    }

    fun scale(size: Size, zoom: Float): Float = minOf(size.width / mapWidth, size.height / mapHeight) * zoom

    fun fit(first: Offset, last: Offset): PilotMapCamera {
        val span = max(abs(first.x - last.x) / mapWidth, abs(first.y - last.y) / mapHeight)
        return PilotMapCamera(clampCenter((first + last) / 2f), (0.62f / span.coerceAtLeast(0.01f)).coerceIn(1f, 22f))
    }

    fun clampCenter(center: Offset) =
        Offset(center.x.coerceIn(topLeft.x, bottomRight.x), center.y.coerceIn(topLeft.y, bottomRight.y))

    fun path(points: List<ScooterRoutePoint>) = Path().apply { addLine(points, closed = false) }

    fun paths(features: List<LomeMapFeature>, closed: Boolean): Map<String, Path> =
        features.groupBy(LomeMapFeature::kind).mapValues { (_, grouped) ->
            Path().apply { grouped.forEach { feature -> addLine(feature.points, closed) } }
        }

    private fun Path.addLine(points: List<ScooterRoutePoint>, closed: Boolean) {
        if (points.size < 2) return
        val first = project(points.first())
        moveTo(first.x, first.y)
        for (index in 1 until points.size) {
            val position = project(points[index])
            lineTo(position.x, position.y)
        }
        if (closed) close()
    }
}

private fun mercatorY(latitude: Double): Double = -ln(tan(PI / 4 + latitude * PI / 360)) * 180 / PI

private val Size.midpoint get() = Offset(width / 2f, height / 2f)

private fun roadWidth(kind: String): Float = when (kind) {
    "major" -> 2.1f
    "arterial" -> 1.7f
    "secondary" -> 1.35f
    "service", "path" -> 0.65f
    else -> 1f
}

private fun DrawScope.drawPin(center: Offset, color: Color, radius: Float) {
    drawCircle(Color.White, radius + 1.5.dp.toPx(), center)
    drawCircle(color, radius, center)
}

private fun DrawScope.drawRoute(path: Path, color: Color, width: Float) {
    drawPath(path, Color.White.copy(alpha = 0.85f), style = Stroke(width * 1.55f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(path, color, style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round))
}
