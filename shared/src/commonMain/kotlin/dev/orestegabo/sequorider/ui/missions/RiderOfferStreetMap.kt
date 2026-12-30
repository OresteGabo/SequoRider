package dev.orestegabo.sequorider.ui.missions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.orestegabo.sequorider.core.navigation.ScooterRoutePoint
import dev.orestegabo.sequorider.core.network.NetworkConfig
import dev.orestegabo.sequorider.feature.settings.AppLanguage
import dev.orestegabo.sequorider.feature.settings.LocalAppLanguage
import dev.orestegabo.sequorider.model.RiderOfferMapPoint
import dev.orestegabo.sequorider.ui.navigation.useNightRiderMap
import kotlinx.coroutines.CancellationException
import org.jetbrains.compose.resources.ExperimentalResourceApi
import sequorider.shared.generated.resources.Res
import kotlin.math.round

internal const val OfferMapDocumentOrigin = "https://rider-offer-map.invalid/"

internal val offerMapAttributionUrls = setOf(
    "https://openfreemap.org/",
    "https://openmaptiles.org/",
    "https://www.openstreetmap.org/copyright",
)

@OptIn(ExperimentalResourceApi::class)
@Composable
internal fun RiderOfferStreetMap(
    pickup: RiderOfferMapPoint?,
    dropoff: RiderOfferMapPoint?,
    height: Dp,
    modifier: Modifier = Modifier,
) {
    val french = LocalAppLanguage.current == AppLanguage.French
    val solarReference = pickup.toSolarReference() ?: dropoff.toSolarReference()
    val night = useNightRiderMap(solarReference)
    val showStreetMap = NetworkConfig.Environment != "LOCAL_FIXTURE" && !LocalInspectionMode.current
    val template = produceState<Result<String>?>(null, showStreetMap) {
        value = if (showStreetMap) {
            try {
                Result.success(Res.readBytes("files/rider_offer_map.html").decodeToString())
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Result.failure(error)
            }
        } else null
    }.value
    val document = template?.getOrNull()
        ?.replace("__MAP_LANGUAGE__", if (french) "fr" else "en")
        ?.replace("__PICKUP_POINT__", pickup.toMapCoordinates())
        ?.replace("__DROPOFF_POINT__", dropoff.toMapCoordinates())

    val hasMapSurface = showStreetMap && (template == null || document != null)
    val mapHeight = if (hasMapSurface) height else height.coerceAtMost(84.dp)
    Box(modifier.fillMaxWidth().height(mapHeight).clip(RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
        if (document != null) {
            OfferMapWebView(document, night, Modifier.matchParentSize())
        } else {
            val label = when {
                showStreetMap && template == null && french -> "Chargement de la carte…"
                showStreetMap && template == null -> "Loading street map…"
                french -> "Carte indisponible"
                else -> "Street map unavailable"
            }
            Surface(
                Modifier.matchParentSize(),
                color = if (night) Color(0xFF252E2A) else Color(0xFFE9EEE8),
                contentColor = if (night) Color(0xFFE5EEE8) else Color(0xFF233730),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(9.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(RiderMissionIcons.Pin, null, Modifier.size(24.dp))
                    Text(label, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

private fun RiderOfferMapPoint?.toMapCoordinates(): String {
    if (this == null || latitude !in -85.0..85.0 || longitude !in -180.0..180.0) return "null"
    // Keep offer markers approximate even if a future API sends greater precision.
    val coarseLatitude = round(latitude * 100.0) / 100.0
    val coarseLongitude = round(longitude * 100.0) / 100.0
    return "[$coarseLongitude,$coarseLatitude]"
}

private fun RiderOfferMapPoint?.toSolarReference(): ScooterRoutePoint? =
    this?.let { ScooterRoutePoint(it.latitude, it.longitude) }?.takeIf(ScooterRoutePoint::isValid)

internal fun offerMapInitialDocument(document: String, night: Boolean): String =
    document.replace("__MAP_THEME__", if (night) "night" else "day")

internal fun offerMapPaletteScript(night: Boolean): String =
    "if (document.documentElement) document.documentElement.dataset.mapTheme = '${if (night) "night" else "day"}';"

@Composable
internal expect fun OfferMapWebView(document: String, night: Boolean, modifier: Modifier)
