package dev.orestegabo.sequorider.ui.navigation.pilot

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import dev.orestegabo.sequorider.core.navigation.ScooterRouteFailure
import dev.orestegabo.sequorider.core.navigation.ScooterRoutePoint
import dev.orestegabo.sequorider.core.navigation.ScooterRouteResult
import dev.orestegabo.sequorider.feature.settings.AppLanguage
import dev.orestegabo.sequorider.feature.settings.LocalAppLanguage
import dev.orestegabo.sequorider.platform.RiderPilotLocation
import dev.orestegabo.sequorider.platform.RiderPilotLocationStatus
import dev.orestegabo.sequorider.platform.rememberRiderPilotLocation
import dev.orestegabo.sequorider.ui.navigation.withLargerGuidanceText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.roundToLong

@Composable
internal fun RiderOfflinePilotScreen(
    onClose: () -> Unit,
    backToHome: Boolean,
    modifier: Modifier = Modifier,
    largerGuidanceText: Boolean = false,
) {
    var loadAttempt by remember { mutableStateOf(0) }
    val loaded by rememberLomePilotBundle(loadAttempt)
    Surface(modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            Row(
                Modifier.fillMaxWidth().padding(end = 16.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                TextButton(onClick = onClose) {
                    Text(if (backToHome) pilotText("‹ Home", "‹ Accueil") else pilotText("‹ Back", "‹ Retour"))
                }
                Text(
                    pilotText("Lomé offline pilot", "Pilote hors ligne à Lomé"),
                    modifier = Modifier.weight(1f).semantics { heading() },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
            }
            HorizontalDivider()
            val bundle = loaded?.getOrNull()
            if (bundle != null) {
                LomePilotContent(bundle, largerGuidanceText, Modifier.weight(1f))
            } else {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (loaded == null) pilotText("Loading the offline map…", "Chargement de la carte hors ligne…")
                        else pilotText("The bundled map could not be opened.", "Impossible d’ouvrir la carte intégrée."),
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        style = MaterialTheme.typography.bodyLarge.withLargerGuidanceText(largerGuidanceText),
                    )
                    if (loaded != null) TextButton(onClick = { loadAttempt++ }) { Text(pilotText("Try again", "Réessayer")) }
                }
            }
        }
    }
}

@Composable
private fun LomePilotContent(bundle: LomePilotBundle, largerGuidanceText: Boolean, modifier: Modifier) {
    val location = rememberRiderPilotLocation()
    var pickup by remember(bundle) { mutableStateOf(bundle.demoPins[0]) }
    var dropoff by remember(bundle) { mutableStateOf(bundle.demoPins[1]) }
    var nextStop by remember(bundle) { mutableStateOf(PilotStop.Pickup) }
    var dialog by remember { mutableStateOf<PilotPinEdit?>(null) }
    var selectingOnMap by remember { mutableStateOf<PilotStop?>(null) }
    val gpsFix = location.fix
    val nightMap = useLomePilotNight(bundle, pickup.point, dropoff.point, gpsFix)
    val accurateFix = gpsFix?.takeIf {
        it.accuracyMeters != null && it.accuracyMeters in 0f..65f && bundle.contains(it.asRoutePoint())
    }
    val routeTarget = if (nextStop == PilotStop.Pickup) pickup.point else dropoff.point
    val guidance = rememberLomePilotGuidance(bundle.router, accurateFix, routeTarget)
    var planned by remember(bundle, pickup, dropoff) { mutableStateOf<ScooterRouteResult?>(null) }
    LaunchedEffect(bundle, pickup, dropoff) {
        planned = withContext(Dispatchers.Default) {
            bundle.router.route(pickup.point.asRoutePosition(), dropoff.point.asRoutePosition())
        }
    }
    val plannedRoute = planned as? ScooterRouteResult.Found
    val liveRoute = guidance.result as? ScooterRouteResult.Found
    val hasSamplePins = pickup == bundle.demoPins[0] || dropoff == bundle.demoPins[1]

    BoxWithConstraints(modifier.fillMaxWidth()) {
        val mapHeight = (maxHeight * 0.46f).coerceAtMost(390.dp)
        Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
            Spacer(Modifier.height(10.dp))
            LomePilotMap(
                bundle = bundle,
                pickup = pickup.point,
                dropoff = dropoff.point,
                planned = plannedRoute?.geometry.orEmpty(),
                live = liveRoute?.geometry.orEmpty(),
                fix = gpsFix,
                onSelectPoint = selectingOnMap?.let { stop ->
                    { point ->
                        selectingOnMap = null
                        dialog = PilotPinEdit(stop, point)
                    }
                },
                modifier = Modifier.fillMaxWidth().height(mapHeight),
                night = nightMap,
            )
            if (selectingOnMap != null) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        pilotText("Tap the exact stop on the map.", "Touchez l’emplacement exact sur la carte."),
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium.withLargerGuidanceText(largerGuidanceText),
                    )
                    TextButton(onClick = { selectingOnMap = null }) { Text(pilotText("Cancel", "Annuler")) }
                }
            } else {
                LomePilotLegend(nightMap, Modifier.padding(vertical = 8.dp))
            }
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                PilotRouteCard(
                    location = location,
                    plannedRoute = planned,
                    guidance = guidance,
                    outsideCoverage = gpsFix != null && !bundle.contains(gpsFix.asRoutePoint()),
                    accurate = accurateFix != null,
                    nextStop = nextStop,
                    onStopSelected = { nextStop = it },
                    largerGuidanceText = largerGuidanceText,
                )
                Text(
                    pilotText("Route pins", "Repères de l’itinéraire"),
                    modifier = Modifier.semantics { heading() },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                PilotPinRow(PilotStop.Pickup, pickup) { dialog = PilotPinEdit(PilotStop.Pickup, pickup.point) }
                PilotPinRow(PilotStop.Dropoff, dropoff) { dialog = PilotPinEdit(PilotStop.Dropoff, dropoff.point) }
                if (hasSamplePins) {
                    Text(
                        pilotText(
                            "Public test pins are checked against the map. Confirm actual pickup and delivery points before a field trial.",
                            "Les repères publics de test ont été vérifiés sur la carte. Confirmez les lieux réels avant un essai sur le terrain.",
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                if (pickup != bundle.demoPins[0] || dropoff != bundle.demoPins[1]) {
                    TextButton(onClick = {
                        pickup = bundle.demoPins[0]
                        dropoff = bundle.demoPins[1]
                        nextStop = PilotStop.Pickup
                    }) { Text(pilotText("Restore public test pins", "Rétablir les repères publics de test")) }
                }
                Text(
                    pilotText("Map data", "Données cartographiques") + " · " + bundle.dataTimestamp.take(10),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
    dialog?.let { edit ->
        val confirmedLabel = edit.stop.confirmedLabel()
        PilotPinDialog(
            edit = edit,
            bundle = bundle,
            otherPin = if (edit.stop == PilotStop.Pickup) dropoff.point else pickup.point,
            currentPoint = accurateFix?.asRoutePoint(),
            onClose = { dialog = null },
            onChooseOnMap = {
                dialog = null
                selectingOnMap = edit.stop
            },
            onConfirm = { point ->
                val confirmed = LomePilotPin(confirmedLabel, point)
                if (edit.stop == PilotStop.Pickup) pickup = confirmed else dropoff = confirmed
                dialog = null
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PilotRouteCard(
    location: RiderPilotLocation,
    plannedRoute: ScooterRouteResult?,
    guidance: LomePilotGuidance,
    outsideCoverage: Boolean,
    accurate: Boolean,
    nextStop: PilotStop,
    onStopSelected: (PilotStop) -> Unit,
    largerGuidanceText: Boolean,
) {
    val colors = MaterialTheme.colorScheme
    val active = location.status in setOf(RiderPilotLocationStatus.Ready, RiderPilotLocationStatus.FindingSignal)
    val statusText = when {
        outsideCoverage -> pilotText("GPS is outside the pilot area.", "Votre position GPS est hors de la zone pilote.")
        location.status == RiderPilotLocationStatus.Ready && !accurate ->
            pilotText("Waiting for a more accurate GPS fix.", "En attente d’une position GPS plus précise.")
        location.status == RiderPilotLocationStatus.Ready && guidance.calculating ->
            pilotText("Calculating from your location…", "Calcul depuis votre position…")
        location.status == RiderPilotLocationStatus.Ready -> pilotText("GPS active · on-device routing", "GPS actif · calcul sur l’appareil")
        else -> location.status.pilotLabel()
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = colors.surfaceContainerLow,
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                when (plannedRoute) {
                    is ScooterRouteResult.Found -> pilotText("Scooter route", "Itinéraire scooter") + " · " + pilotDistance(plannedRoute.distanceMeters)
                    is ScooterRouteResult.Unavailable -> plannedRoute.reason.pilotMessage()
                    null -> pilotText("Calculating route…", "Calcul de l’itinéraire…")
                },
                style = MaterialTheme.typography.titleMedium.withLargerGuidanceText(largerGuidanceText),
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                statusText,
                style = MaterialTheme.typography.bodyMedium.withLargerGuidanceText(largerGuidanceText),
                color = colors.onSurfaceVariant,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
            if (active) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PilotStop.entries.forEach { stop ->
                        FilterChip(
                            selected = nextStop == stop,
                            onClick = { onStopSelected(stop) },
                            label = { Text(stop.directionLabel()) },
                        )
                    }
                }
            }
            val live = guidance.result
            if (live is ScooterRouteResult.Unavailable) {
                Text(
                    live.reason.pilotMessage(),
                    style = MaterialTheme.typography.bodySmall.withLargerGuidanceText(largerGuidanceText),
                    color = colors.error,
                )
            }
            if (live is ScooterRouteResult.Found && location.fix != null) {
                val progress = guidance.progress
                val threshold = max(30.0, (location.fix.accuracyMeters ?: 0f) + 10.0)
                val routeDetail = when {
                    progress == null -> pilotDistance(live.distanceMeters)
                    progress.fromRouteMeters > threshold -> pilotText("Off the route · checking GPS", "Hors itinéraire · vérification du GPS")
                    progress.remainingMeters <= 15 && live.destinationSnapDistanceMeters <= 25 ->
                        pilotText("Near your selected stop", "Vous approchez du point sélectionné")
                    else -> pilotDistance(progress.remainingMeters) + pilotText(" remaining", " restants")
                }
                Text(
                    routeDetail,
                    style = MaterialTheme.typography.titleSmall.withLargerGuidanceText(largerGuidanceText),
                    color = colors.primary,
                )
            }
            val plannedSnap = plannedRoute as? ScooterRouteResult.Found
            if ((plannedSnap?.destinationSnapDistanceMeters ?: 0.0) > 25 ||
                (plannedSnap?.originSnapDistanceMeters ?: 0.0) > 25) {
                Text(
                    pilotText("The route follows the nearest mapped road. Check the last stretch at the pin.",
                        "L’itinéraire suit la route cartographiée la plus proche. Vérifiez le dernier tronçon sur place."),
                    style = MaterialTheme.typography.bodySmall.withLargerGuidanceText(largerGuidanceText),
                    color = colors.onSurfaceVariant,
                )
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = if (active) location.stop else location.start,
                    enabled = location.status != RiderPilotLocationStatus.RequestingPermission,
                ) {
                    Text(if (active) pilotText("Stop GPS", "Arrêter le GPS") else pilotText("Start GPS", "Démarrer le GPS"))
                }
                if (location.status in setOf(
                        RiderPilotLocationStatus.PermissionDenied,
                        RiderPilotLocationStatus.PermissionRestricted,
                        RiderPilotLocationStatus.ApproximateLocation,
                        RiderPilotLocationStatus.LocationDisabled,
                    )) {
                    TextButton(onClick = location.openSettings) { Text(pilotText("Settings", "Réglages")) }
                }
            }
        }
    }
}

@Composable
private fun PilotPinRow(stop: PilotStop, pin: LomePilotPin, onEdit: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(stop.label(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(pin.label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            Text(
                "${coordinateText(pin.point.latitude)}, ${coordinateText(pin.point.longitude)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        TextButton(onClick = onEdit) { Text(pilotText("Change", "Modifier")) }
    }
}

@Composable
private fun PilotPinDialog(
    edit: PilotPinEdit,
    bundle: LomePilotBundle,
    otherPin: ScooterRoutePoint,
    currentPoint: ScooterRoutePoint?,
    onClose: () -> Unit,
    onChooseOnMap: () -> Unit,
    onConfirm: (ScooterRoutePoint) -> Unit,
) {
    var latitude by remember(edit) { mutableStateOf(coordinateText(edit.point.latitude)) }
    var longitude by remember(edit) { mutableStateOf(coordinateText(edit.point.longitude)) }
    val lat = latitude.trim().replace(',', '.').toDoubleOrNull()
    val lon = longitude.trim().replace(',', '.').toDoubleOrNull()
    val point = if (lat != null && lon != null) ScooterRoutePoint(lat, lon) else null
    val valid = point != null && bundle.contains(point) && point != otherPin
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(edit.stop.confirmedLabel()) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(pilotText("Enter the coordinates you verified for this stop.", "Saisissez les coordonnées que vous avez vérifiées pour ce point."))
                OutlinedTextField(
                    value = latitude,
                    onValueChange = { if (it.length <= 18) latitude = it },
                    label = { Text("Latitude") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
                OutlinedTextField(
                    value = longitude,
                    onValueChange = { if (it.length <= 18) longitude = it },
                    label = { Text("Longitude") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
                if (!valid) {
                    Text(
                        pilotText("Choose a different point inside the Lomé pilot map.", "Choisissez un point distinct dans la zone pilote de Lomé."),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                TextButton(onClick = onChooseOnMap) { Text(pilotText("Choose on map", "Choisir sur la carte")) }
                if (currentPoint != null) {
                    TextButton(onClick = {
                        latitude = coordinateText(currentPoint.latitude)
                        longitude = coordinateText(currentPoint.longitude)
                    }) { Text(pilotText("Use current GPS position", "Utiliser ma position GPS")) }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { point?.takeIf { valid }?.let(onConfirm) }, enabled = valid) {
                Text(pilotText("Confirm pin", "Confirmer le repère"))
            }
        },
        dismissButton = { TextButton(onClick = onClose) { Text(pilotText("Cancel", "Annuler")) } },
    )
}

private data class PilotPinEdit(val stop: PilotStop, val point: ScooterRoutePoint)

private enum class PilotStop {
    Pickup, Dropoff;

    @Composable fun label(): String = when (this) {
        Pickup -> pilotText("Pickup", "Retrait")
        Dropoff -> pilotText("Drop-off", "Livraison")
    }

    @Composable fun confirmedLabel(): String = when (this) {
        Pickup -> pilotText("Confirmed pickup pin", "Repère de retrait confirmé")
        Dropoff -> pilotText("Confirmed drop-off pin", "Repère de livraison confirmé")
    }

    @Composable fun directionLabel(): String = when (this) {
        Pickup -> pilotText("To pickup", "Vers le retrait")
        Dropoff -> pilotText("To drop-off", "Vers la livraison")
    }
}

@Composable
internal fun RiderPilotLocationStatus.pilotLabel(): String = when (this) {
    RiderPilotLocationStatus.Idle -> pilotText("Bundled map · GPS starts on request", "Carte intégrée · GPS sur demande")
    RiderPilotLocationStatus.RequestingPermission -> pilotText("Waiting for location permission…", "En attente de l’autorisation de localisation…")
    RiderPilotLocationStatus.PermissionDenied -> pilotText("Allow location to follow your position.", "Autorisez la localisation pour suivre votre position.")
    RiderPilotLocationStatus.PermissionRestricted -> pilotText("Location access is restricted on this device.", "La localisation est restreinte sur cet appareil.")
    RiderPilotLocationStatus.ApproximateLocation -> pilotText("Enable precise location for scooter routing.", "Activez la position précise pour l’itinéraire scooter.")
    RiderPilotLocationStatus.LocationDisabled -> pilotText("Turn on location services to use GPS.", "Activez les services de localisation pour utiliser le GPS.")
    RiderPilotLocationStatus.FindingSignal -> pilotText("Finding a GPS signal…", "Recherche du signal GPS…")
    RiderPilotLocationStatus.Ready -> pilotText("GPS active", "GPS actif")
}

@Composable
internal fun ScooterRouteFailure.pilotMessage(): String = when (this) {
    ScooterRouteFailure.InvalidPosition -> pilotText("Check the pin coordinates.", "Vérifiez les coordonnées du repère.")
    ScooterRouteFailure.CoarsePosition, ScooterRouteFailure.InaccuratePosition ->
        pilotText("A precise location is needed to route from here.", "Une position précise est nécessaire pour partir d’ici.")
    ScooterRouteFailure.OutsideCoverage -> pilotText("This point is outside the offline map.", "Ce point est hors de la carte hors ligne.")
    ScooterRouteFailure.NoNearbyRoad -> pilotText("No mapped scooter road near this point.", "Aucune route scooter cartographiée près de ce point.")
    ScooterRouteFailure.NoRoute -> pilotText("No scooter route connects these points in the pilot area.",
        "Aucun itinéraire scooter ne relie ces points dans la zone pilote.")
}

private fun coordinateText(value: Double): String = ((value * 1_000_000).roundToLong() / 1_000_000.0).toString()

@Composable
internal fun pilotText(english: String, french: String): String =
    if (LocalAppLanguage.current == AppLanguage.French) french else english
