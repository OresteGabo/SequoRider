package dev.orestegabo.sequorider.ui.route

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.orestegabo.sequorider.feature.settings.RiderText
import dev.orestegabo.sequorider.feature.settings.appText
import dev.orestegabo.sequorider.model.RiderMission
import dev.orestegabo.sequorider.model.RiderStopLocation
import dev.orestegabo.sequorider.platform.RiderDirectionsTarget
import dev.orestegabo.sequorider.platform.RiderMapPin
import dev.orestegabo.sequorider.platform.rememberRiderRouteExternalActions
import dev.orestegabo.sequorider.ui.missions.RiderMissionIcons
import dev.orestegabo.sequorider.ui.missions.missionAccent
import kotlinx.coroutines.launch

@Composable
@OptIn(ExperimentalLayoutApi::class)
internal fun RiderStopActions(
    mission: RiderMission,
    step: RiderMissionStep,
    enabled: Boolean,
    outlined: Boolean = false,
    offline: Boolean = false,
) {
    val stop = mission.navigationStop()
    val homeDelivery = step == RiderMissionStep.HomeDelivery
    val operatorPickup = step == RiderMissionStep.Pickup && mission.operatorPickupRequired
    val outlineShape = when {
        homeDelivery || (outlined && (operatorPickup || step == RiderMissionStep.RelayDeposit)) -> RoundedCornerShape(9.dp)
        outlined -> CircleShape
        else -> null
    }
    val directions = stop?.directionsTarget()
    val phone = stop?.contactPhone?.dialableRiderNumber()
    val canCall = phone != null && (homeDelivery || step == RiderMissionStep.Pickup)
    val external = rememberRiderRouteExternalActions()
    val scope = rememberCoroutineScope()
    var status by remember(mission.id, step, stop) { mutableStateOf<RiderText?>(null) }
    var launching by remember(mission.id, step, stop) { mutableStateOf(false) }
    val canLaunch = enabled && !launching

    fun launch(action: suspend () -> Boolean, failure: RiderText) {
        launching = true
        scope.launch {
            try {
                status = if (action()) null else failure
            } finally {
                launching = false
            }
        }
    }

    val copyLabel = if (directions?.query.isNullOrBlank()) RiderText.RouteCopyPin else RiderText.RouteCopyAddress
    fun copyLocation(target: RiderDirectionsTarget) {
        val hasAddress = target.query.isNotBlank()
        external.copyLocation(if (hasAddress) target.query else target.pin?.coordinates.orEmpty())
        status = if (hasAddress) RiderText.RouteAddressCopied else RiderText.RoutePinCopied
    }

    if (directions == null) {
        Text(appText(RiderText.RoutePlaceUnavailable), color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (!canCall) Text(appText(RiderText.RouteLocationHelp), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (directions != null || canCall) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val wide = maxWidth >= (if (homeDelivery) 290.dp else 260.dp) * LocalDensity.current.fontScale
            val maxItems = when {
                homeDelivery -> if (wide) 3 else 1
                outlined -> if (wide) 2 else 1
                else -> Int.MAX_VALUE
            }
            FlowRow(
                Modifier.fillMaxWidth(),
                maxItemsInEachRow = maxItems,
                horizontalArrangement = Arrangement.spacedBy(if (outlineShape != null) 8.dp else 4.dp),
            ) {
                val buttonModifier = when {
                    outlineShape == null -> Modifier
                    wide -> Modifier.weight(1f)
                    else -> Modifier.fillMaxWidth()
                }
                if (homeDelivery && phone != null) {
                    StopActionButton(RiderText.RouteCallRecipient, RiderMissionIcons.Phone, canLaunch, outlineShape, buttonModifier) {
                        launch({ external.call(phone) }, RiderText.RouteDialUnavailable)
                    }
                    StopActionButton(RiderText.RouteMessageAction, RiderMissionIcons.Message, canLaunch, outlineShape, buttonModifier) {
                        launch({ external.composeMessage(phone) }, RiderText.RouteMessageUnavailable)
                    }
                }
                if (directions != null && !offline) {
                    StopActionButton(
                        if (homeDelivery) RiderText.RouteNavigateAction else RiderText.RouteOpenMaps,
                        if (homeDelivery) RiderMissionIcons.Directions else if (operatorPickup) RiderMissionIcons.Pin else RiderMissionIcons.Map,
                        enabled = canLaunch,
                        outlineShape = outlineShape,
                        modifier = buttonModifier,
                    ) {
                        launch({ external.openDirections(directions) }, RiderText.RouteMapsUnavailable)
                    }
                }
                if (directions != null && !homeDelivery) {
                    StopActionButton(copyLabel, RiderMissionIcons.Copy, canLaunch, outlineShape, buttonModifier) {
                        copyLocation(directions)
                    }
                }
                if (!homeDelivery && canCall) {
                    TextButton(
                        onClick = { launch({ external.call(phone) }, RiderText.RouteDialUnavailable) },
                        enabled = canLaunch,
                    ) { Text(appText(RiderText.RouteCallPickup)) }
                }
            }
        }
        if (homeDelivery && directions != null) {
            StopActionButton(copyLabel, RiderMissionIcons.Copy, canLaunch, outlineShape = null, modifier = Modifier) {
                copyLocation(directions)
            }
        }
    }
    status?.let {
        Text(
            appText(it),
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun StopActionButton(
    label: RiderText,
    icon: ImageVector,
    enabled: Boolean,
    outlineShape: Shape?,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    if (outlineShape != null) {
        OutlinedButton(
            onClick = onClick,
            enabled = enabled,
            modifier = modifier,
            shape = outlineShape,
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 7.dp),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = missionAccent(),
            ),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                Text(appText(label), style = MaterialTheme.typography.labelMedium)
            }
        }
    } else {
        TextButton(onClick = onClick, enabled = enabled, modifier = modifier) { Text(appText(label)) }
    }
}

internal fun RiderStopLocation.directionsTarget(): RiderDirectionsTarget? {
    val pin = if (latitude != null && longitude != null && latitude in -90.0..90.0 && longitude in -180.0..180.0 &&
        (latitude != 0.0 || longitude != 0.0)
    ) RiderMapPin(latitude, longitude) else null
    val query = address.trim()
    return if (pin != null || query.isNotEmpty()) RiderDirectionsTarget(query, pin) else null
}

internal fun String.dialableRiderNumber(): String? {
    val number = trim()
    val localPart = number.removePrefix("+")
    if (localPart.any { it !in '0'..'9' && it !in " -()." }) return null
    val digits = localPart.filter { it in '0'..'9' }
    if (digits.length !in 4..15) return null
    return if (number.startsWith('+')) "+$digits" else digits
}
