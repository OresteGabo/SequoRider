package dev.orestegabo.sequorider.ui.missions

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.orestegabo.sequo.design.SequoDesign
import dev.orestegabo.sequorider.ui.components.RiderControlShape
import dev.orestegabo.sequorider.feature.settings.LocalAppLanguage
import dev.orestegabo.sequorider.feature.settings.RiderSettingsIcons
import dev.orestegabo.sequorider.feature.settings.RiderText
import dev.orestegabo.sequorider.feature.settings.appText
import dev.orestegabo.sequorider.feature.settings.missionEtaText
import dev.orestegabo.sequorider.feature.settings.missionModeText
import dev.orestegabo.sequorider.feature.settings.missionPlaceText
import dev.orestegabo.sequorider.model.MissionStatus
import dev.orestegabo.sequorider.model.RiderMission
import dev.orestegabo.sequorider.model.RiderPayWorkforce
import dev.orestegabo.sequorider.model.RiderSection
import dev.orestegabo.sequorider.model.approximateDispatchKm
import dev.orestegabo.sequorider.model.payEstimateCfa
import dev.orestegabo.sequorider.model.riderPayWorkforce
import dev.orestegabo.sequorider.ui.chrome.navigationIcon
import dev.orestegabo.sequorider.ui.chrome.riderChevronBackIcon
import dev.orestegabo.sequorider.ui.components.RiderEmptyState
import kotlinx.coroutines.delay

@Composable
internal fun MissionOfferCard(
    mission: RiderMission,
    actionsEnabled: Boolean,
    onView: (RiderMission) -> Unit,
    onAccept: (RiderMission) -> Unit,
) {
    MissionCardSurface {
        Column(
            Modifier.fillMaxWidth().padding(SequoDesign.CardPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OfferHeading(mission)
            Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                BoxWithConstraints(Modifier.fillMaxWidth().padding(12.dp)) {
                    val showThumbnail = maxWidth >= 245.dp * LocalDensity.current.fontScale
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OfferStops(mission, detail = false, modifier = Modifier.weight(1f))
                        if (showThumbnail) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            ) {
                                Box(Modifier.size(54.dp), contentAlignment = Alignment.Center) {
                                    Icon(RiderSection.Missions.navigationIcon(), contentDescription = null, modifier = Modifier.size(26.dp))
                                }
                            }
                        }
                    }
                }
            }
            OfferSummary(mission)
            MissionActionButton(
                RiderText.AcceptMission,
                onClick = { onAccept(mission) },
                enabled = actionsEnabled,
                modifier = Modifier.fillMaxWidth(),
                icon = RiderMissionIcons.Check,
                trailingIcon = RiderMissionIcons.Forward,
            )
            MissionActionButton(
                RiderText.ViewOffer,
                onClick = { onView(mission) },
                enabled = actionsEnabled,
                modifier = Modifier.fillMaxWidth(),
                outlined = true,
            )
        }
    }
}

@Composable
internal fun MissionOfferScreen(
    mission: RiderMission?,
    isLoading: Boolean,
    actionInProgress: Boolean,
    statusMessage: RiderText?,
    actionErrorText: RiderText?,
    onAccept: (RiderMission) -> Unit,
    onDecline: (RiderMission) -> Unit,
    onRefresh: () -> Unit,
    onBackToMissions: () -> Unit,
    onDismissOffer: () -> Unit,
    onOfferExpired: () -> Unit,
    modifier: Modifier = Modifier,
    declinedOfferType: String? = null,
) {
    val declined = statusMessage == RiderText.OfferDeclined
    val availableOffer = mission?.takeIf { !isLoading && it.status == MissionStatus.OFFERED_TO_COURIER && statusMessage == null }
    if (availableOffer != null) {
        AvailableMissionOffer(
            mission = availableOffer,
            actionInProgress = actionInProgress,
            actionErrorText = actionErrorText,
            onAccept = { onAccept(availableOffer) },
            onDecline = { onDecline(availableOffer) },
            onRefresh = onRefresh,
            onDismiss = onDismissOffer,
            onExpired = onOfferExpired,
            modifier = modifier,
        )
        return
    }
    val retryRead = statusMessage == RiderText.OfflineMissions || statusMessage == RiderText.OfferLoadUnavailable ||
        statusMessage == RiderText.MissionReadDenied
    val colors = MaterialTheme.colorScheme
    Column(modifier) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = SequoDesign.ScreenGutter, vertical = if (declined) 24.dp else 13.dp),
            verticalArrangement = Arrangement.spacedBy(if (declined) 18.dp else 12.dp),
        ) {
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    if (declined) {
                        TextButton(
                            onClick = onRefresh,
                            enabled = !isLoading && !actionInProgress,
                            colors = ButtonDefaults.textButtonColors(contentColor = missionAccent()),
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(RiderSettingsIcons.Refresh, contentDescription = null, modifier = Modifier.size(21.dp))
                                Text(appText(RiderText.Refresh), style = MaterialTheme.typography.titleMedium)
                            }
                        }
                    } else if (statusMessage == RiderText.OfferExpired) {
                        MissionActionButton(RiderText.OfferReturnToOffers, onClick = onBackToMissions)
                    } else {
                        MissionActionButton(
                            if (retryRead) RiderText.Retry else RiderText.Refresh,
                            onClick = onRefresh,
                            enabled = !isLoading && !actionInProgress,
                            outlined = true,
                            icon = RiderSettingsIcons.Refresh,
                        )
                    }
                }
            }
            if (declined) {
                item { DeclinedOfferCard(declinedOfferType, onBackToMissions) }
            } else if (isLoading) {
                item {
                    Text(
                        appText(RiderText.LoadingMissions),
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        color = colors.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            } else {
                item {
                    RiderEmptyState(
                        icon = RiderSection.Missions.navigationIcon(),
                        title = appText(statusMessage ?: RiderText.OfferUnavailable),
                        detail = actionErrorText?.takeIf { it != statusMessage }?.let { appText(it) },
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
            }
        }
    }
}

@Composable
private fun AvailableMissionOffer(
    mission: RiderMission,
    actionInProgress: Boolean,
    actionErrorText: RiderText?,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
    onRefresh: () -> Unit,
    onDismiss: () -> Unit,
    onExpired: () -> Unit,
    modifier: Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val timing = mission.offerTiming
    val countdown by produceState(timing?.countdown(), timing) {
        value = timing?.countdown()
        while (value?.secondsRemaining?.let { it > 0 } == true) {
            delay(200)
            value = timing?.countdown()
        }
    }
    val expired = countdown?.secondsRemaining == 0L
    LaunchedEffect(mission.id, mission.offerAttempt, expired) {
        if (expired) onExpired()
    }
    var mapExpanded by remember(mission.id, mission.offerAttempt) { mutableStateOf(false) }
    val offerMap = mission.offerMap
    val pickup = offerMap?.pickup
    val dropoff = offerMap?.dropoff
    val gutter = SequoDesign.ScreenGutter
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        color = colors.background,
    ) {
        Column {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Box {
                        DispatchCountdownHero(countdown?.secondsRemaining, countdown?.progress)
                        IconButton(
                            onClick = onDismiss,
                            enabled = !actionInProgress,
                            modifier = Modifier.align(Alignment.TopStart).padding(top = 22.dp),
                        ) {
                            Icon(riderChevronBackIcon, appText(RiderText.OfferReturnToOffers))
                        }
                    }
                }
                item {
                    DispatchFare(mission, Modifier.fillMaxWidth().padding(horizontal = gutter))
                }
                item {
                    Column(
                        Modifier.fillMaxWidth().padding(horizontal = gutter),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        OfferMetrics(mission)
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = colors.surface,
                            border = BorderStroke(1.dp, colors.outlineVariant),
                        ) {
                            OfferStops(mission, detail = true, modifier = Modifier.padding(12.dp))
                        }
                    }
                }
                if (!expired && (pickup != null || dropoff != null)) {
                    item {
                        Column(Modifier.fillMaxWidth().padding(horizontal = gutter)) {
                            TextButton(onClick = { mapExpanded = !mapExpanded }) {
                                Icon(RiderMissionIcons.Map, null, Modifier.size(18.dp))
                                Text(
                                    appText(if (mapExpanded) RiderText.OfferHideAreaMap else RiderText.OfferViewAreaMap),
                                    modifier = Modifier.padding(start = 7.dp),
                                )
                            }
                            if (mapExpanded) RiderOfferStreetMap(pickup = pickup, dropoff = dropoff, height = 220.dp)
                        }
                    }
                }
            }
            OfferActions(
                canDecline = mission.offerAttempt != null,
                pay = mission.offerFareCfa,
                actionInProgress = actionInProgress,
                actionErrorText = actionErrorText,
                expired = expired,
                onAccept = onAccept,
                onDecline = onDecline,
                onDismiss = onDismiss,
                onRefresh = onRefresh,
            )
        }
    }
}

@Composable
private fun DispatchFare(mission: RiderMission, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val guaranteed = mission.offerFareCfa
    val amount = guaranteed ?: mission.payEstimateCfa()
    val salaried = mission.assignmentWorkforceType.riderPayWorkforce() == RiderPayWorkforce.Salaried
    if (amount == null && !salaried) return
    Surface(
        modifier,
        shape = RoundedCornerShape(12.dp),
        color = colors.primaryContainer.copy(alpha = 0.32f),
        border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.22f)),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 13.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            if (amount != null) {
                val label = if (guaranteed != null) RiderText.OfferGuaranteedFare else RiderText.OfferEstimatedPay
                Text(
                    appText(label).uppercase(),
                    color = missionAccent(),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
                Text(
                    amount.formatMissionPay(),
                    color = missionAccent(),
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center,
                )
            } else {
                Text(
                    appText(RiderText.WorkforceSalaried),
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun OfferActions(
    canDecline: Boolean,
    pay: Int?,
    actionInProgress: Boolean,
    actionErrorText: RiderText?,
    expired: Boolean,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
    onDismiss: () -> Unit,
    onRefresh: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RiderControlShape
    val feedback = if (actionInProgress) RiderText.MissionActionInProgress else actionErrorText
    val accept: @Composable (Modifier) -> Unit = { buttonModifier ->
        Button(
            onClick = onAccept,
            enabled = !actionInProgress,
            modifier = buttonModifier.heightIn(min = SequoDesign.ControlHeight),
            shape = shape,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
            colors = ButtonDefaults.buttonColors(containerColor = missionAccent(), contentColor = colors.onPrimary),
        ) {
            val label = if (pay == null) appText(RiderText.AcceptMission)
                else appText(RiderText.OfferAcceptWithPay).replace("{amount}", pay.formatMissionPay())
            Text(label, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            Icon(RiderMissionIcons.Forward, null, Modifier.padding(start = 6.dp).size(18.dp))
        }
    }
    val decline: @Composable (Modifier) -> Unit = { buttonModifier ->
        OutlinedButton(
            onClick = onDecline,
            enabled = !actionInProgress,
            modifier = buttonModifier.heightIn(min = SequoDesign.ControlHeight),
            shape = shape,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = colors.errorContainer.copy(alpha = 0.65f),
                contentColor = colors.onErrorContainer,
            ),
            border = BorderStroke(1.dp, colors.error.copy(alpha = 0.2f)),
        ) {
            Text(appText(RiderText.DeclineOffer), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        }
    }
    Surface(color = colors.surface) {
        Column {
            HorizontalDivider(color = colors.outlineVariant)
            Column(
                Modifier.fillMaxWidth().padding(horizontal = SequoDesign.ScreenGutter, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (feedback != null) {
                    Text(
                        appText(feedback),
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (actionInProgress) colors.onSurfaceVariant else colors.error,
                    )
                }
                if (actionErrorText != null && !actionInProgress && !expired) {
                    TextButton(onClick = onRefresh) { Text(appText(RiderText.Refresh)) }
                }
                if (expired) {
                    MissionActionButton(
                        RiderText.OfferReturnToOffers,
                        onClick = onDismiss,
                        enabled = !actionInProgress,
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else BoxWithConstraints(Modifier.fillMaxWidth()) {
                    if (canDecline && maxWidth >= 280.dp * LocalDensity.current.fontScale) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            decline(Modifier.weight(1f))
                            accept(Modifier.weight(1.7f))
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            accept(Modifier.fillMaxWidth())
                            if (canDecline) decline(Modifier.fillMaxWidth())
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OfferHeading(mission: RiderMission) {
    val colors = MaterialTheme.colorScheme
    val pay = mission.offerFareCfa ?: mission.payEstimateCfa()
    val salaried = mission.assignmentWorkforceType.riderPayWorkforce() == RiderPayWorkforce.Salaried
    val reference: @Composable () -> Unit = {
        Surface(shape = RoundedCornerShape(8.dp), color = colors.surfaceContainer) {
            Text(
                mission.displayReference,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
            )
        }
    }
    val estimate: @Composable (Boolean) -> Unit = { alignEnd ->
        val alignment = if (alignEnd) TextAlign.End else TextAlign.Start
        Column(
            horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            if (pay != null) {
                Text(
                    pay.formatMissionPay(),
                    color = colors.onSurface,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    textAlign = alignment,
                )
                Text(appText(if (mission.offerFareCfa != null) RiderText.OfferGuaranteedFare else RiderText.OfferEstimatedPay), style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant, textAlign = alignment)
            } else if (salaried) {
                Text(appText(RiderText.WorkforceSalaried), style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant, textAlign = alignment)
            }
        }
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth < 238.dp * LocalDensity.current.fontScale) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                reference()
                estimate(false)
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                Box(Modifier.weight(1f)) { reference() }
                Box(Modifier.weight(1.3f), contentAlignment = Alignment.TopEnd) { estimate(true) }
            }
        }
    }
}

@Composable
private fun OfferStops(mission: RiderMission, detail: Boolean, modifier: Modifier = Modifier) {
    val language = LocalAppLanguage.current
    val references = setOf(mission.merchantSubOrderReference, mission.merchantSubOrderId, mission.displayReference, mission.code)
    val pickupName = mission.pickupName.trim().takeIf { it.isNotBlank() && it !in references }
    val pickupArea = mission.pickupArea.trim().takeIf(String::isNotBlank)
    val pickup = if (detail) pickupName ?: pickupArea else
        listOfNotNull(pickupName, pickupArea).distinct().joinToString(" · ") { missionPlaceText(it, language) }
    val pickupDistrict = pickupArea?.takeIf { detail && pickupName != null && it != pickupName }
    val unknown = appText(RiderText.NotAvailableYet)
    Column(modifier.fillMaxWidth()) {
        OfferStop(RiderText.OfferPickup, pickup?.let { missionPlaceText(it, language) }.orEmpty().ifBlank { unknown },
            detail, first = true, district = pickupDistrict)
        OfferStop(
            RiderText.OfferDestinationArea,
            missionPlaceText(mission.dropoffArea).ifBlank { unknown },
            detail,
            first = false,
        )
    }
}

@Composable
private fun OfferStop(label: RiderText, value: String, detail: Boolean, first: Boolean, district: String? = null) {
    val colors = MaterialTheme.colorScheme
    val accent = if (detail) missionAccent() else colors.onSurfaceVariant
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            Modifier.width(if (detail) 15.dp else 22.dp).fillMaxHeight().drawBehind {
                if (first) {
                    drawLine(
                        accent.copy(alpha = if (detail) 0.9f else 0.45f),
                        start = Offset(center.x, if (detail) 16.dp.toPx() else 24.dp.toPx()),
                        end = Offset(center.x, size.height),
                        strokeWidth = 1.5.dp.toPx(),
                        pathEffect = if (detail) null else PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 2.5.dp.toPx())),
                    )
                }
            },
            contentAlignment = Alignment.TopCenter,
        ) {
            if (detail && first) {
                Box(Modifier.padding(top = 5.dp).size(9.dp).background(accent, CircleShape))
            } else {
                Icon(
                    if (first) RiderSection.ActiveRoute.navigationIcon() else RiderMissionIcons.Pin,
                    contentDescription = null,
                    modifier = Modifier.padding(top = 3.dp).size(18.dp),
                    tint = accent,
                )
            }
        }
        Column(Modifier.weight(1f).padding(bottom = if (first) 9.dp else 0.dp)) {
            if (detail) {
                Text(
                    "${appText(label)} · $value",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                district?.let {
                    Text(missionPlaceText(it), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                }
            } else {
                Text(appText(label), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                Text(value, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

@Composable
private fun OfferSummary(mission: RiderMission) {
    val colors = MaterialTheme.colorScheme
    val eta = missionEtaText(mission.etaMinutes, mission.slaLabel).takeUnless { it == appText(RiderText.NotAvailableYet) }
    val type = missionModeText(mission.deliveryOptionId, mission.serviceType.name)
    if (mission.packageCount > 0) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(RiderSection.Missions.navigationIcon(), contentDescription = null, modifier = Modifier.size(19.dp), tint = colors.onSurfaceVariant)
            Text(appText(RiderText.PackageCount), modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            Text(mission.packageCount.toString(), style = MaterialTheme.typography.titleMedium)
        }
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth < 285.dp * LocalDensity.current.fontScale) {
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                eta?.let { OfferEta(it) }
                OfferServiceType(type)
            }
        } else {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (eta != null) OfferEta(eta, Modifier.weight(1f))
                OfferServiceType(type)
            }
        }
    }
}

@Composable
private fun OfferEta(eta: String, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(RiderMissionIcons.Clock, contentDescription = null, modifier = Modifier.size(18.dp), tint = colors.onSurfaceVariant)
        Text(appText(RiderText.EtaSla), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
        Text(eta, style = MaterialTheme.typography.titleSmall)
    }
}

@Composable
private fun OfferServiceType(type: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(RiderMissionIcons.Bolt, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(type, style = MaterialTheme.typography.titleSmall)
    }
}

@Composable
private fun OfferMetrics(mission: RiderMission) {
    val eta = missionEtaText(mission.etaMinutes, mission.slaLabel)
        .takeUnless { it == appText(RiderText.NotAvailableYet) }
    val approximateDistance = mission.offerMap?.approximateDispatchKm()
    val routeDistance = mission.distanceKm.takeIf(String::isNotBlank)
    val metrics = listOfNotNull(
        routeDistance?.let { MissionMetric(RiderText.OfferDistance, it, RiderMissionIcons.Pin) }
            ?: approximateDistance?.let { MissionMetric(RiderText.OfferStraightLineDistance, "≈ $it km", RiderMissionIcons.Pin) },
        eta?.let { MissionMetric(
            if (mission.etaMinutes > 0) RiderText.MissionEstimatedDuration else RiderText.OfferDeliveryWindow,
            it,
            RiderMissionIcons.Clock,
        ) },
        mission.packageCount.takeIf { it > 0 }?.let {
            MissionMetric(RiderText.PackageCount, it.toString(), RiderSection.Missions.navigationIcon())
        },
    )
    MissionMetrics(metrics, tiles = true, centered = true)
}
