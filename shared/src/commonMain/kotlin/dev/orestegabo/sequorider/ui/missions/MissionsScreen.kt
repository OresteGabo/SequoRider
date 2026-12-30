package dev.orestegabo.sequorider.ui.missions

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.orestegabo.sequo.design.SequoDesign
import dev.orestegabo.sequorider.feature.settings.RiderSettingsIcons
import dev.orestegabo.sequorider.feature.settings.RiderText
import dev.orestegabo.sequorider.feature.settings.appText
import dev.orestegabo.sequorider.feature.settings.missionEtaText
import dev.orestegabo.sequorider.feature.settings.missionModeText
import dev.orestegabo.sequorider.feature.settings.missionPlaceText
import dev.orestegabo.sequorider.feature.settings.missionRouteText
import dev.orestegabo.sequorider.feature.settings.missionStatusText
import dev.orestegabo.sequorider.feature.settings.workStatusText
import dev.orestegabo.sequorider.model.MissionStatus
import dev.orestegabo.sequorider.model.RiderMission
import dev.orestegabo.sequorider.model.RiderPayWorkforce
import dev.orestegabo.sequorider.model.RiderSection
import dev.orestegabo.sequorider.model.RiderWorkAvailability
import dev.orestegabo.sequorider.model.isInProgress
import dev.orestegabo.sequorider.model.payEstimateCfa
import dev.orestegabo.sequorider.model.riderPayWorkforce
import dev.orestegabo.sequorider.ui.chrome.navigationIcon
import dev.orestegabo.sequorider.ui.components.RiderEmptyState
import dev.orestegabo.sequorider.ui.components.RiderKeyValueRow

internal enum class MissionFilter(val label: RiderText, val emptyText: RiderText) {
    Offers(RiderText.MissionFilterAvailable, RiderText.MissionOffersEmpty),
    InProgress(RiderText.MissionFilterActive, RiderText.MissionActiveEmpty),
}

@Composable
internal fun MissionsScreen(
    missions: List<RiderMission>,
    workAvailability: RiderWorkAvailability?,
    isListConfirmed: Boolean,
    isLoading: Boolean,
    isOffline: Boolean,
    accessDenied: Boolean,
    actionInProgressMissionId: String?,
    actionErrorText: RiderText?,
    selectedFilter: MissionFilter,
    onFilterSelected: (MissionFilter) -> Unit,
    onRefresh: () -> Unit,
    onRetry: () -> Unit,
    onAcceptMission: (RiderMission) -> Unit,
    onOfferClick: (RiderMission) -> Unit,
    onRouteClick: (RiderMission) -> Unit,
    onHistory: () -> Unit,
    modifier: Modifier = Modifier,
    localMode: Boolean = false,
    actionStatusText: RiderText? = null,
) {
    val colors = MaterialTheme.colorScheme
    val visibleMissions = if (accessDenied) emptyList() else missions
    val offeredMissions = visibleMissions.filter {
        it.status == MissionStatus.OFFERED_TO_COURIER && !isOffline && workAvailability?.canTakeNewWork != false
    }
    val activeMissions = visibleMissions.filter { it.isInProgress() }
    val activeTab = selectedFilter == MissionFilter.InProgress
    val filteredMissions = if (activeTab) activeMissions else offeredMissions
    val readFailed = accessDenied || isOffline
    val showConnectionFailure = isOffline && !accessDenied
    val cachedActiveWork = showConnectionFailure && activeMissions.isNotEmpty()
    val emptyQueue = isListConfirmed && !isLoading && !readFailed && filteredMissions.isEmpty()
    val emptyOffers = emptyQueue && !activeTab
    val available = !localMode && workAvailability?.canTakeNewWork == true && !readFailed
    val readStatus = when {
        accessDenied -> RiderText.MissionReadDenied
        isLoading -> RiderText.LoadingMissions
        localMode -> RiderText.NoServerActions
        else -> null
    }
    val workStatus = workAvailability.takeUnless { readFailed }.workStatusText()
    val showWorkStatus = !localMode && !accessDenied && (workAvailability != null || !isLoading)

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 13.dp),
        verticalArrangement = Arrangement.spacedBy(SequoDesign.SectionGap),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (showConnectionFailure) {
                    MissionConnectionBanner(isLoading, cachedActiveWork, onRetry)
                } else {
                    MissionAvailabilityBanner(
                        workStatus = workStatus.takeIf { showWorkStatus },
                        readStatus = readStatus,
                        available = available,
                        activeTab = activeTab,
                        emptyOffers = emptyOffers,
                        readFailed = readFailed,
                        isLoading = isLoading,
                        onRefresh = if (readFailed) onRetry else onRefresh,
                    )
                }
                if (actionErrorText != null && (localMode || actionErrorText != workStatus)) {
                    Text(appText(actionErrorText), modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        color = colors.error)
                }
                if (actionStatusText != null) {
                    Text(appText(actionStatusText), modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        item {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MissionFilter.entries.forEach { filter ->
                    item {
                        MissionFilterChip(
                            filter,
                            count = if (filter == MissionFilter.InProgress) activeMissions.size else offeredMissions.size,
                            selected = selectedFilter == filter,
                            activeTab = activeTab,
                            compactShape = activeTab || emptyOffers || showConnectionFailure,
                            offline = showConnectionFailure,
                            onClick = { onFilterSelected(filter) },
                        )
                    }
                }
                item {
                    TextButton(onClick = onHistory) { Text(appText(RiderText.History)) }
                }
            }
        }
        when {
            showConnectionFailure && filteredMissions.isEmpty() -> item {
                UnavailableMissionsState(isLoading, onRetry)
            }
            emptyOffers -> item { EmptyMissionOffers(searching = available) }
            emptyQueue -> item {
                RiderEmptyState(
                    icon = RiderSection.Missions.navigationIcon(),
                    title = appText(selectedFilter.emptyText),
                )
            }
        }
        items(filteredMissions, key = { it.id }) { mission ->
            val actionsEnabled = actionInProgressMissionId == null && !readFailed && !isLoading
            if (mission.status == MissionStatus.OFFERED_TO_COURIER) {
                MissionOfferCard(mission, actionsEnabled, onOfferClick, onAcceptMission)
            } else {
                ActiveMissionCard(mission, actionsEnabled, onRouteClick)
            }
        }
    }
}

@Composable
private fun MissionAvailabilityBanner(
    workStatus: RiderText?,
    readStatus: RiderText?,
    available: Boolean,
    activeTab: Boolean,
    emptyOffers: Boolean,
    readFailed: Boolean,
    isLoading: Boolean,
    onRefresh: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val accent = missionAccent()
    val surface = if (available) colors.primaryContainer.copy(alpha = 0.63f) else colors.surfaceContainerLow
    val stackedRefresh = (activeTab || emptyOffers) && available
    val text: @Composable (Modifier) -> Unit = { modifier ->
        Column(modifier.semantics { liveRegion = LiveRegionMode.Polite }, verticalArrangement = Arrangement.spacedBy(3.dp)) {
            val label = if (activeTab && available) RiderText.MissionAvailable else workStatus ?: readStatus
            if (label != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically) {
                    val mark = when {
                        available && colors.background.luminance() > 0.5f -> colors.secondary
                        available -> colors.primary
                        readFailed -> colors.error
                        else -> colors.outline
                    }
                    if (emptyOffers && available) {
                        MissionSearchMark(mark, size = 25.dp)
                    } else {
                        Box(Modifier.size(11.dp).background(mark, CircleShape))
                    }
                    Text(appText(label), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                }
            }
            if (activeTab && available && workStatus != null) {
                Text(appText(workStatus), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
            if (readStatus != null && workStatus != null) {
                Text(appText(readStatus), style = MaterialTheme.typography.bodySmall,
                    color = if (readFailed && !isLoading) colors.error else colors.onSurfaceVariant)
            }
        }
    }
    val refresh: @Composable () -> Unit = {
        val label = appText(if (readFailed) RiderText.Retry else RiderText.Refresh)
        TextButton(
            onClick = onRefresh,
            enabled = !isLoading,
            colors = ButtonDefaults.textButtonColors(contentColor = accent),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
        ) {
            if (stackedRefresh) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (emptyOffers) {
                        Icon(RiderSettingsIcons.Refresh, contentDescription = null, modifier = Modifier.size(24.dp))
                    } else {
                        Surface(shape = CircleShape, color = colors.surface) {
                            Icon(RiderSettingsIcons.Refresh, contentDescription = null, modifier = Modifier.padding(7.dp).size(16.dp))
                        }
                    }
                    Text(label, style = MaterialTheme.typography.labelMedium)
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(RiderSettingsIcons.Refresh, contentDescription = null, modifier = Modifier.size(19.dp))
                    Text(label, style = MaterialTheme.typography.titleSmall)
                }
            }
        }
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = surface,
        border = if (stackedRefresh) BorderStroke(1.dp, accent.copy(alpha = 0.25f)) else null,
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 13.dp, vertical = if (emptyOffers) 10.dp else 7.dp)) {
            if (maxWidth < 276.dp * LocalDensity.current.fontScale) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    text(Modifier.fillMaxWidth())
                    refresh()
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                    text(Modifier.weight(1f))
                    if (!activeTab) {
                        Box(Modifier.height(if (emptyOffers) 43.dp else 24.dp).width(1.dp).background(colors.outlineVariant))
                    }
                    refresh()
                }
            }
        }
    }
}

@Composable
private fun MissionFilterChip(
    filter: MissionFilter,
    count: Int,
    selected: Boolean,
    activeTab: Boolean,
    compactShape: Boolean,
    offline: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val accent = missionAccent()
    FilterChip(
        selected = selected,
        onClick = onClick,
        shape = if (compactShape) RoundedCornerShape(10.dp) else CircleShape,
        border = BorderStroke(1.dp, if (selected && !offline) accent else colors.outlineVariant),
        colors = FilterChipDefaults.filterChipColors(
            containerColor = if (offline) colors.surfaceContainerLow else Color.Transparent,
            selectedContainerColor = if (offline) colors.surface else accent,
            selectedLabelColor = if (offline) colors.onSurface else colors.onPrimary,
            labelColor = colors.onSurfaceVariant,
        ),
        label = {
            Row(
                Modifier.padding(horizontal = 5.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val label = appText(filter.label)
                Text(if (selected && !offline) label else "$label ($count)", style = MaterialTheme.typography.titleSmall)
                if (selected && !offline) {
                    Surface(shape = CircleShape, color = if (activeTab) colors.primaryContainer else colors.onPrimary,
                        contentColor = if (activeTab) colors.onPrimaryContainer else accent) {
                        Text(count.toString(), modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                            style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    }
                }
            }
        },
    )
}

@Composable
private fun ActiveMissionCard(mission: RiderMission, actionsEnabled: Boolean, onRouteClick: (RiderMission) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val route = missionRouteText(mission.pickupArea, mission.dropoffArea)
    val reviewing = mission.status == MissionStatus.PROBLEM_REPORTED || mission.incident?.awaitingOperations == true
    val estimate = mission.payEstimateCfa()
    val count = mission.packageCount.takeIf { it > 0 }
    val type = missionModeText(mission.deliveryOptionId, mission.serviceType.name)
    val salaried = mission.assignmentWorkforceType.riderPayWorkforce() == RiderPayWorkforce.Salaried
    val eta = missionEtaText(mission.etaMinutes, mission.slaLabel)

    MissionCardSurface(shadow = true) {
        Column(
            Modifier.fillMaxWidth().padding(13.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                if (maxWidth < 258.dp * LocalDensity.current.fontScale || reviewing) {
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(mission.displayReference, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        MissionStatusBadge(mission.status, reviewing)
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(mission.displayReference, modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        MissionStatusBadge(mission.status, reviewing)
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (mission.pickupName.isNotBlank()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            if (mission.status == MissionStatus.PICKED_UP_FROM_SELLER) RiderSection.Missions.navigationIcon() else RiderMissionIcons.Store,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                            tint = colors.onSurfaceVariant,
                        )
                        Text(missionPlaceText(mission.pickupName), style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold)
                    }
                }
                if (route.isNotBlank()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(RiderMissionIcons.Pin, contentDescription = null, modifier = Modifier.size(18.dp), tint = colors.onSurfaceVariant)
                        Text(route, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                    }
                }
            }
            if (mission.status == MissionStatus.ACCEPTED_BY_COURIER && mission.pickupArea.isNotBlank() && mission.dropoffArea.isNotBlank()) {
                RiderMissionMap(RiderMissionMapVariant.Strip)
            } else {
                HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.65f))
            }
            val metrics = listOfNotNull(
                count?.let { MissionMetric(RiderText.PackageCount, it.toString(), RiderSection.Missions.navigationIcon(), extraWeight = 0.8f) },
                MissionMetric(RiderText.MissionType, type, RiderMissionIcons.Bolt),
                estimate?.let {
                    MissionMetric(RiderText.OfferEstimatedPay, it.formatMissionPay(), RiderSection.Payout.navigationIcon(),
                        emphasized = true, extraWeight = 1.4f)
                },
                RiderText.Workforce.takeIf { salaried }?.let {
                    MissionMetric(it, appText(RiderText.WorkforceSalaried), RiderSection.Account.navigationIcon(), extraWeight = 1.4f)
                },
            )
            MissionMetrics(metrics, tiles = false)
            if (mission.pickupStops.size > 1) {
                RiderKeyValueRow(appText(RiderText.PickupCount), mission.pickupStops.size.toString())
            }
            if (mission.distanceKm.isNotBlank()) {
                RiderKeyValueRow(appText(RiderText.Distance), mission.distanceKm)
            }
            if (eta != appText(RiderText.NotAvailableYet)) {
                RiderKeyValueRow(appText(RiderText.EtaSla), eta)
            }
            MissionActionButton(
                RiderText.ViewRoute,
                onClick = { onRouteClick(mission) },
                enabled = actionsEnabled,
                modifier = Modifier.fillMaxWidth(),
                icon = RiderMissionIcons.Directions,
            )
        }
    }
}

@Composable
private fun MissionStatusBadge(status: MissionStatus, reviewing: Boolean) {
    val colors = MaterialTheme.colorScheme
    val (container, textColor) = when {
        reviewing -> colors.errorContainer to colors.onErrorContainer
        status == MissionStatus.PICKED_UP_FROM_SELLER -> colors.tertiaryContainer to colors.onTertiaryContainer
        else -> colors.primaryContainer to colors.onPrimaryContainer
    }
    Surface(shape = CircleShape, color = container, contentColor = textColor) {
        Row(
            Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (status == MissionStatus.ACCEPTED_BY_COURIER && !reviewing) {
                Icon(RiderMissionIcons.Check, contentDescription = null, modifier = Modifier.size(15.dp))
            }
            Text(if (reviewing) appText(RiderText.OperationsReview) else missionStatusText(status),
                style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        }
    }
}
