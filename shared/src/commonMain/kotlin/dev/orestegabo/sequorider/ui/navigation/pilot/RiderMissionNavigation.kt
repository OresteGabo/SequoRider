package dev.orestegabo.sequorider.ui.navigation.pilot

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.orestegabo.sequorider.core.navigation.ScooterRoutePoint
import dev.orestegabo.sequorider.core.navigation.ScooterRouteResult
import dev.orestegabo.sequorider.model.RiderStopLocation
import dev.orestegabo.sequorider.platform.RiderPilotFix
import dev.orestegabo.sequorider.platform.RiderPilotLocation
import dev.orestegabo.sequorider.platform.RiderPilotLocationStatus
import dev.orestegabo.sequorider.ui.missions.RiderMissionIcons
import dev.orestegabo.sequorider.ui.navigation.withLargerGuidanceText
import kotlinx.coroutines.delay
import kotlin.math.ceil
import kotlin.math.max
import kotlin.time.Clock

/** Routing and location start only for the current authorized stop and stay on this device. */
@Composable
internal fun RiderMissionNavigation(
    stop: RiderStopLocation,
    location: RiderPilotLocation,
    modifier: Modifier = Modifier,
    mapHeight: Dp = 240.dp,
    largerGuidanceText: Boolean = false,
) {
    val target = if (stop.latitude != null && stop.longitude != null) {
        ScooterRoutePoint(stop.latitude, stop.longitude).takeIf { it.isValid() }
    } else null
    if (target == null) {
        MissionNavigationNotice(
            pilotText("No map pin is saved for this stop.", "Aucun repère n’est enregistré pour cette étape."),
            largerGuidanceText,
            modifier,
        )
        return
    }

    var loadAttempt by remember { mutableIntStateOf(0) }
    val loaded by rememberLomePilotBundle(loadAttempt)
    val bundle = loaded?.getOrNull()
    when {
        loaded == null -> MissionNavigationNotice(
            pilotText("Loading the offline map…", "Chargement de la carte hors ligne…"),
            largerGuidanceText,
            modifier,
        )
        bundle == null -> {
            Column(modifier.fillMaxWidth()) {
                MissionNavigationNotice(
                    pilotText("Could not load the offline map.", "Impossible de charger la carte hors ligne."),
                    largerGuidanceText,
                )
                TextButton(onClick = { loadAttempt++ }) { Text(pilotText("Retry map", "Réessayer la carte")) }
            }
        }
        !bundle.contains(target) -> MissionNavigationNotice(
            pilotText("This stop is outside the offline Lomé map.", "Cette étape est hors de la carte hors ligne de Lomé."),
            largerGuidanceText,
            modifier,
        )
        else -> key(target) { MissionNavigationMap(bundle, target, location, mapHeight, largerGuidanceText, modifier) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MissionNavigationMap(
    bundle: LomePilotBundle,
    target: ScooterRoutePoint,
    location: RiderPilotLocation,
    mapHeight: Dp,
    largerGuidanceText: Boolean,
    modifier: Modifier,
) {
    val freshFix = rememberFreshNavigationFix(location.fix)
    val outsideMap = freshFix != null && !bundle.contains(freshFix.asRoutePoint())
    val accuracy = freshFix?.accuracyMeters
    val routingFix = freshFix?.takeIf { !outsideMap && accuracy != null && accuracy in 0f..MaxNavigationAccuracyMeters }
    val guidance = rememberLomePilotGuidance(bundle.router, routingFix, target)
    val route = guidance.result as? ScooterRouteResult.Found
    val progress = guidance.progress?.takeIf { routingFix != null && route != null }
    val onRoute = progress?.takeIf { it.fromRouteMeters <= max(30.0, (routingFix?.accuracyMeters ?: 0f) + 10.0) }
    val farFromMappedRoad = route != null && route.destinationSnapDistanceMeters > MaxStopRoadOffsetMeters
    val distance = onRoute?.remainingMeters?.takeIf { !farFromMappedRoad && it.isFinite() && it >= 0.0 }
    val statusText = when {
        outsideMap -> pilotText("Your GPS position is outside the offline map.", "Votre position GPS est hors de la carte hors ligne.")
        freshFix != null && routingFix == null -> pilotText("Waiting for a more accurate GPS fix.", "En attente d’une position GPS plus précise.")
        location.status == RiderPilotLocationStatus.Ready && freshFix == null ->
            pilotText("Waiting for a current GPS fix…", "En attente d’une position GPS récente…")
        guidance.calculating -> pilotText("Calculating the offline route…", "Calcul de l’itinéraire hors ligne…")
        guidance.result is ScooterRouteResult.Unavailable -> guidance.result.reason.pilotMessage()
        progress != null && onRoute == null ->
            pilotText("Off the mapped route. Checking your position…", "Hors de l’itinéraire cartographié. Vérification de votre position…")
        farFromMappedRoad -> pilotText("The mapped route ends near the saved pin. Check the final stretch.", "L’itinéraire cartographié s’arrête près du repère enregistré. Vérifiez le dernier tronçon.")
        distance != null && distance <= 15 -> pilotText("Near the end of the mapped route", "Près de la fin de l’itinéraire cartographié")
        distance != null -> pilotDistance(ceil(distance / 10) * 10) + pilotText(" remaining", " restants")
        location.status == RiderPilotLocationStatus.Idle ->
            pilotText("Offline navigation", "Navigation hors ligne")
        else -> location.status.pilotLabel()
    }
    val tracking = location.status == RiderPilotLocationStatus.Ready || location.status == RiderPilotLocationStatus.FindingSignal
    val showSettings = location.status in setOf(
        RiderPilotLocationStatus.PermissionDenied,
        RiderPilotLocationStatus.PermissionRestricted,
        RiderPilotLocationStatus.ApproximateLocation,
        RiderPilotLocationStatus.LocationDisabled,
    )
    val colors = MaterialTheme.colorScheme
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
            shape = RoundedCornerShape(14.dp),
            color = colors.primary,
            contentColor = colors.onPrimary,
        ) {
            val actionColors = ButtonDefaults.textButtonColors(
                containerColor = colors.onPrimary.copy(alpha = 0.12f),
                contentColor = colors.onPrimary,
                disabledContentColor = colors.onPrimary.copy(alpha = 0.62f),
            )
            BoxWithConstraints(Modifier.fillMaxWidth().padding(start = 12.dp, end = 6.dp, top = 2.dp, bottom = 2.dp)) {
                val stackActions = largerGuidanceText || maxWidth < 300.dp * LocalDensity.current.fontScale
                val guidanceStyle = if (distance != null && largerGuidanceText) {
                    MaterialTheme.typography.titleMedium
                } else {
                    MaterialTheme.typography.bodyMedium
                }
                val gpsAction: @Composable () -> Unit = {
                    TextButton(
                        onClick = when {
                            showSettings -> location.openSettings
                            tracking -> location.stop
                            else -> location.start
                        },
                        enabled = location.status != RiderPilotLocationStatus.RequestingPermission,
                        colors = actionColors,
                    ) {
                        Text(
                            when {
                                showSettings -> pilotText("Location settings", "Réglages GPS")
                                tracking -> pilotText("Stop GPS", "Arrêter le GPS")
                                else -> pilotText("Start GPS", "Démarrer le GPS")
                            },
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(RiderMissionIcons.Directions, contentDescription = null, modifier = Modifier.size(19.dp))
                        Text(
                            statusText,
                            modifier = Modifier.weight(1f).then(
                                if (distance == null) Modifier.semantics { liveRegion = LiveRegionMode.Polite } else Modifier,
                            ),
                            fontWeight = if (distance != null) FontWeight.Bold else FontWeight.Medium,
                            style = guidanceStyle.withLargerGuidanceText(largerGuidanceText),
                        )
                        if (!stackActions) gpsAction()
                    }
                    if (stackActions || showSettings) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (stackActions) gpsAction()
                            if (showSettings) {
                                TextButton(onClick = location.stop, colors = actionColors) {
                                    Text(pilotText("Stop GPS", "Arrêter le GPS"))
                                }
                            }
                        }
                    }
                }
            }
        }
        LomePilotMap(
            bundle = bundle,
            pickup = null,
            dropoff = target,
            planned = emptyList(),
            live = route?.geometry?.takeIf { onRoute != null }.orEmpty(),
            fix = routingFix,
            onSelectPoint = null,
            modifier = Modifier.fillMaxWidth().height(mapHeight),
        )

    }
}

@Composable
private fun MissionNavigationNotice(text: String, largerGuidanceText: Boolean, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val color = MaterialTheme.colorScheme.onSurfaceVariant
        Icon(RiderMissionIcons.Map, contentDescription = null, modifier = Modifier.size(17.dp), tint = color)
        Text(text, style = MaterialTheme.typography.bodySmall.withLargerGuidanceText(largerGuidanceText), color = color)
    }
}

@Composable
private fun rememberFreshNavigationFix(fix: RiderPilotFix?): RiderPilotFix? {
    val fresh by produceState<RiderPilotFix?>(null, fix) {
        value = null
        if (fix != null) {
            val ageMillis = Clock.System.now().toEpochMilliseconds() - fix.timestampMillis
            if (ageMillis in 0L until NavigationFixMaxAgeMillis) {
                value = fix
                delay(NavigationFixMaxAgeMillis - ageMillis)
                value = null
            }
        }
    }
    return fresh?.takeIf { it == fix }
}

private const val NavigationFixMaxAgeMillis = 15_000L
private const val MaxNavigationAccuracyMeters = 50f
private const val MaxStopRoadOffsetMeters = 30.0
