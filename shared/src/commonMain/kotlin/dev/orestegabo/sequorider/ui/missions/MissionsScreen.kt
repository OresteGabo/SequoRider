package dev.orestegabo.sequorider.ui.missions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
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
import dev.orestegabo.sequorider.ui.chrome.RiderUnderlinedTabs
import dev.orestegabo.sequorider.ui.chrome.navigationIcon
import dev.orestegabo.sequorider.ui.components.RiderKeyValueRow

internal enum class CoursesTab(val label: RiderText) {
    InProgress(RiderText.MissionFilterActive),
    Completed(RiderText.MissionFilterCompleted),
}

@Composable
internal fun CoursesTabs(
    selectedTab: CoursesTab,
    activeCount: Int?,
    completedCount: Int?,
    onTabSelected: (CoursesTab) -> Unit,
) {
    val tabs = CoursesTab.entries
    RiderUnderlinedTabs(
        labels = tabs.map { tab ->
            val count = if (tab == CoursesTab.InProgress) activeCount else completedCount
            val label = appText(tab.label)
            if (count == null) label else "$label ($count)"
        },
        selectedIndex = selectedTab.ordinal,
        onTabSelected = { onTabSelected(tabs[it]) },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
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
    onRefresh: () -> Unit,
    onAcceptMission: (RiderMission) -> Unit,
    onOfferClick: (RiderMission) -> Unit,
    onRouteClick: (RiderMission) -> Unit,
    onHome: () -> Unit,
    modifier: Modifier = Modifier,
    localMode: Boolean = false,
    actionStatusText: RiderText? = null,
) {
    val colors = MaterialTheme.colorScheme
    val visibleMissions = if (accessDenied) emptyList() else missions
    val activeMissions = visibleMissions.filter(RiderMission::isInProgress)
    val offers = visibleMissions.filter {
        it.status == MissionStatus.OFFERED_TO_COURIER && !isOffline && workAvailability?.canTakeNewWork != false
    }
    val readFailed = accessDenied || isOffline
    val actionsEnabled = actionInProgressMissionId == null && !readFailed && !isLoading
    val workStatus = workAvailability.workStatusText()
    val restrictedWorkStatus = workStatus.takeIf { !localMode && !readFailed && workAvailability?.canTakeNewWork == false }
    val empty = isListConfirmed && !isLoading && !readFailed && activeMissions.isEmpty() && offers.isEmpty()

    PullToRefreshBox(isRefreshing = isLoading, onRefresh = onRefresh, modifier = modifier) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = SequoDesign.ScreenGutter, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when {
                accessDenied -> item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            appText(RiderText.MissionReadDenied),
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        )
                        TextButton(onClick = onRefresh, enabled = !isLoading) { Text(appText(RiderText.Retry)) }
                    }
                }
                isOffline -> item {
                    if (activeMissions.isNotEmpty()) {
                        MissionConnectionBanner(isLoading, hasCachedActiveWork = true, onRetry = onRefresh)
                    } else {
                        UnavailableMissionsState(isLoading, onRefresh)
                    }
                }
                !isListConfirmed -> item {
                    Text(
                        appText(RiderText.LoadingMissions),
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        color = colors.onSurfaceVariant,
                    )
                }
            }
            if (actionErrorText != null && (localMode || actionErrorText != restrictedWorkStatus)) {
                item {
                    Text(
                        appText(actionErrorText),
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.error,
                    )
                }
            }
            if (actionStatusText != null) {
                item {
                    Text(
                        appText(actionStatusText),
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            if (empty) {
                item {
                    EmptyCoursesState(
                        availabilityHint = when {
                            localMode -> RiderText.NoServerActions
                            restrictedWorkStatus != null -> restrictedWorkStatus
                            workAvailability == null -> RiderText.WorkAvailabilityUnknown
                            else -> null
                        },
                        onHome = onHome,
                    )
                }
            } else if (!readFailed && (activeMissions.isNotEmpty() || offers.isNotEmpty())) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            val label = if (activeMissions.isEmpty()) RiderText.MissionActiveEmpty else RiderText.MissionFilterActive
                            Text(
                                appText(label),
                                modifier = Modifier.semantics { heading() },
                                style = MaterialTheme.typography.titleMedium,
                            )
                            val note = if (localMode) RiderText.NoServerActions else restrictedWorkStatus
                            note?.let { Text(appText(it), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant) }
                        }
                        IconButton(onClick = onRefresh, enabled = !isLoading) {
                            Icon(RiderSettingsIcons.Refresh, contentDescription = appText(RiderText.Refresh))
                        }
                    }
                }
            }
            items(activeMissions, key = { it.id }) { mission ->
                ActiveMissionCard(mission, actionsEnabled, onRouteClick)
            }
            if (offers.isNotEmpty()) {
                item {
                    Text(
                        appText(RiderText.MissionFilterAvailable),
                        modifier = Modifier.padding(top = 6.dp).semantics { heading() },
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
                items(offers, key = { it.id }) { mission ->
                    MissionOfferCard(mission, actionsEnabled, onOfferClick, onAcceptMission)
                }
            }
        }
    }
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
            HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.65f))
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
