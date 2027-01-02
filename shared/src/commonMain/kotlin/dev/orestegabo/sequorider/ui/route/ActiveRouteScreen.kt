package dev.orestegabo.sequorider.ui.route

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import dev.orestegabo.sequo.design.SequoActionButton as Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import dev.orestegabo.sequo.design.SequoOutlineButton as OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.orestegabo.sequo.design.SequoDesign
import dev.orestegabo.sequorider.core.missions.expectedMerchantPickupCount
import dev.orestegabo.sequorider.core.missions.isMerchantPickup
import dev.orestegabo.sequorider.feature.settings.missionModeText
import dev.orestegabo.sequorider.feature.settings.missionWorkforceText
import dev.orestegabo.sequorider.feature.settings.missionStatusText
import dev.orestegabo.sequorider.feature.settings.RiderText
import dev.orestegabo.sequorider.feature.settings.RiderSettingsIcons
import dev.orestegabo.sequorider.feature.settings.appText
import dev.orestegabo.sequorider.model.MissionDestinationType
import dev.orestegabo.sequorider.model.MissionStatus
import dev.orestegabo.sequorider.model.ProofRequirement
import dev.orestegabo.sequorider.model.RiderMission
import dev.orestegabo.sequorider.model.RiderProblemDraft
import dev.orestegabo.sequorider.model.RiderReleasedAssignment
import dev.orestegabo.sequorider.model.RiderSection
import dev.orestegabo.sequorider.model.formatCfa
import dev.orestegabo.sequorider.model.hasRecordedRelayDeposit
import dev.orestegabo.sequorider.model.isInProgress
import dev.orestegabo.sequorider.model.payEstimateCfa
import dev.orestegabo.sequorider.platform.RiderMapPin
import dev.orestegabo.sequorider.platform.RiderPilotLocationStatus
import dev.orestegabo.sequorider.platform.rememberRiderPilotLocation
import dev.orestegabo.sequorider.ui.chrome.navigationIcon
import dev.orestegabo.sequorider.ui.components.RiderCard
import dev.orestegabo.sequorider.ui.components.RiderEmptyState
import dev.orestegabo.sequorider.ui.components.RiderIconMark
import dev.orestegabo.sequorider.ui.components.RiderKeyValueRow
import dev.orestegabo.sequorider.ui.missions.MissionActionButton
import dev.orestegabo.sequorider.ui.missions.RiderMissionIcons
import dev.orestegabo.sequorider.ui.navigation.pilot.RiderMissionNavigation
import dev.orestegabo.sequorider.ui.navigation.withLargerGuidanceText
import dev.orestegabo.sequorider.feature.settings.missionEtaText
import dev.orestegabo.sequorider.feature.settings.missionPlaceText

@Composable
fun ActiveRouteScreen(
    mission: RiderMission?,
    actionInProgress: Boolean,
    actionFailed: Boolean,
    isOffline: Boolean = false,
    isLoading: Boolean = false,
    accessDenied: Boolean = false,
    onMarkPickupDone: (RiderMission, String, Int?) -> Unit,
    onOpenDeliveryProof: (RiderMission) -> Unit,
    onConfirmRelayDeposit: (mission: RiderMission, slotCode: String, proof: String) -> Unit,
    onReportProblem: (RiderMission, RiderProblemDraft) -> Unit,
    onOpenDeliveryIncident: (RiderMission) -> Unit,
    onCancelMission: (RiderMission, String) -> Unit,
    modifier: Modifier = Modifier,
    actionErrorText: RiderText? = null,
    actionStatusText: RiderText? = null,
    readMessage: RiderText? = null,
    onRetryRead: (() -> Unit)? = null,
    onRefresh: (() -> Unit)? = null,
    retryProblemDraft: RiderProblemDraft? = null,
    releasedAssignment: RiderReleasedAssignment? = null,
    onBackToMissions: (() -> Unit)? = null,
    cachedRoute: RiderMission? = null,
    largerGuidanceText: Boolean = false,
    offlineRoute: RiderOfflineRouteUi? = null,
) {
    val offlineSnapshot = (cachedRoute ?: mission)?.takeIf {
        isOffline && !accessDenied && offlineRoute != null && !it.courierId.isNullOrBlank() && it.isInProgress()
    }
    val currentMission = if (isOffline) offlineSnapshot else mission
    val openIncident = currentMission?.status == MissionStatus.PROBLEM_REPORTED || currentMission?.incident?.awaitingOperations == true
    val step = if (openIncident) RiderMissionStep.ReadOnly else riderMissionStep(currentMission?.status, currentMission?.destinationType)
    val actionsDisabled = actionInProgress || isLoading || isOffline || accessDenied || offlineRoute?.hasPendingAction == true
    val contactsEnabled = !accessDenied && (offlineSnapshot != null || (!actionInProgress && !isLoading))
    val canRefresh = !isLoading && !actionInProgress
    val loadMessage = when {
        accessDenied -> RiderText.MissionReadDenied
        isOffline && offlineSnapshot == null -> RiderText.OfflineMissions
        isLoading -> RiderText.LoadingMissions
        else -> null
    }
    val assignmentAt = currentMission?.acceptedAt ?: currentMission?.assignedAt
    val navigationStop = currentMission?.navigationStop()?.takeUnless { accessDenied }
    val navigationScope = navigationStop?.directionsTarget()?.pin?.let { pin ->
        RouteNavigationScope(currentMission.id, currentMission.courierId, assignmentAt, currentMission.status, currentMission.destinationType, pin)
    }
    val location = rememberRiderPilotLocation()
    var gpsScope by remember { mutableStateOf<RouteNavigationScope?>(null) }
    // Permission prompts and foreground refreshes temporarily unmount the map, not the route screen.
    val preserveGps = gpsScope != null && !accessDenied &&
        (gpsScope == navigationScope || (!isOffline && isLoading && navigationScope == null))
    LaunchedEffect(gpsScope, preserveGps) {
        if (gpsScope != null && !preserveGps) {
            gpsScope = null
            location.stop()
        }
    }

    var custodyNote by remember(currentMission?.id, assignmentAt, step) { mutableStateOf("") }
    val expectedCount = currentMission?.expectedMerchantPickupCount()
    var receivedCountText by remember(currentMission?.id, currentMission?.acceptedAt, expectedCount) { mutableStateOf("") }
    var relayProof by remember(currentMission?.id, currentMission?.status, currentMission?.relayPointId) { mutableStateOf("") }
    var lockerSlot by remember(currentMission?.id, currentMission?.status, currentMission?.relayPointId) { mutableStateOf("") }
    var problemDialogOpen by remember(currentMission?.id) { mutableStateOf(false) }
    var cancelDialogOpen by remember(currentMission?.id, currentMission?.assignmentAttempt) { mutableStateOf(false) }
    var cancelReason by remember(currentMission?.id, currentMission?.assignmentAttempt) { mutableStateOf("") }
    var cancelReasonTouched by remember(currentMission?.id, currentMission?.assignmentAttempt) { mutableStateOf(false) }
    var detailsOpen by remember(currentMission?.id, step) { mutableStateOf(false) }

    if (currentMission == null || accessDenied) {
        LazyColumn(
            modifier = modifier,
            contentPadding = PaddingValues(horizontal = SequoDesign.ScreenGutter, vertical = SequoDesign.SectionGap),
            verticalArrangement = Arrangement.spacedBy(SequoDesign.SectionGap),
        ) {
            item {
                if (releasedAssignment != null && !accessDenied) {
                    RiderCard {
                        Column(Modifier.fillMaxWidth().padding(SequoDesign.CardPadding), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(appText(RiderText.FieldAssignmentReleased), style = MaterialTheme.typography.titleMedium)
                            Text(releasedAssignment.reference, style = MaterialTheme.typography.labelLarge)
                            RiderIncidentDetails(releasedAssignment.incident, releasedAssignment.reference, assignmentReleased = true)
                            if (onBackToMissions != null) {
                                Button(onClick = onBackToMissions, modifier = Modifier.fillMaxWidth()) { Text(appText(RiderText.BackToMissions)) }
                            }
                        }
                    }
                } else if (isLoading && loadMessage == RiderText.LoadingMissions) {
                    Text(
                        appText(loadMessage),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else if (loadMessage == null && (readMessage == null || readMessage == RiderText.RouteSelectionRequired) &&
                    cachedRoute == null && actionErrorText == null && actionStatusText == null
                ) {
                    EmptyRouteCard(onBackToMissions)
                } else {
                    RiderEmptyState(
                        icon = RiderSection.ActiveRoute.navigationIcon(),
                        title = appText(loadMessage ?: readMessage ?: RiderText.RouteSelectionRequired),
                        detail = if (cachedRoute != null && !accessDenied && !isOffline) {
                            "${appText(RiderText.LastConfirmedRoute)}\n${cachedRoute.displayReference} · ${missionStatusText(cachedRoute.status)}"
                        } else {
                            (actionErrorText ?: actionStatusText)?.let { appText(it) }
                        },
                    )
                }
            }
            val retry = onRetryRead ?: onRefresh?.takeIf { isOffline || accessDenied }
            if (retry != null && canRefresh && releasedAssignment == null) item {
                OutlinedButton(onClick = retry, modifier = Modifier.fillMaxWidth()) { Text(appText(RiderText.Retry)) }
            }
        }
        return
    }

    val problemReasons = step.problemReasons()
    val canReportProblem = problemReasons.isNotEmpty()
    val holdingCachedParcel = offlineSnapshot?.let {
        it.status == MissionStatus.PICKED_UP_FROM_SELLER && !it.pickupAt.isNullOrBlank() &&
            it.incident?.awaitingOperations != true
    } == true
    val canQueueOfflineAction = holdingCachedParcel && !actionInProgress && !accessDenied &&
        offlineRoute?.hasPendingAction != true
    val canOpenCachedProof = canQueueOfflineAction && offlineRoute?.canCaptureHomeProof == true &&
        ProofRequirement.DELIVERY_PIN in currentMission.proofRequirements
    val canOpenCachedIncident = canQueueOfflineAction && offlineRoute?.canQueueIncident == true
    val incidentActionEnabled = !actionsDisabled || canOpenCachedIncident
    val openProblemReport: () -> Unit = {
        if (step == RiderMissionStep.Pickup) problemDialogOpen = true else onOpenDeliveryIncident(currentMission)
    }
    val canCancel = step == RiderMissionStep.Pickup && currentMission.pickupAt == null && currentMission.assignmentAttempt != null
    val operatorPickup = step == RiderMissionStep.Pickup && currentMission.operatorPickupRequired
    val waitingForOperations = step == RiderMissionStep.SequoReceipt || currentMission.status == MissionStatus.DEPOSITED_AT_RELAY ||
        openIncident
    val merchantPickup = step == RiderMissionStep.Pickup && currentMission.isMerchantPickup()
    val pickupOverview = merchantPickup || operatorPickup
    val merchantPickupForm = merchantPickup && !operatorPickup
    val compactPickup = merchantPickupForm && detailsOpen
    val relayDeposit = step == RiderMissionStep.RelayDeposit
    val receivedCount = receivedCountText.toIntOrNull()
    val hasAssignedRelay = !currentMission.relayPointId.isNullOrBlank()
    val canEnterRelayProof = !actionsDisabled && hasAssignedRelay
    val primaryAction = when {
        waitingForOperations || operatorPickup -> onRefresh?.let {
            val label = when {
                operatorPickup -> RiderText.CheckPickupConfirmation
                step == RiderMissionStep.SequoReceipt -> RiderText.CheckConsolidationReceipt
                else -> RiderText.Refresh
            }
            RouteAction(label, canRefresh, it)
        }
        step == RiderMissionStep.Pickup -> RouteAction(
            label = if (merchantPickup) RiderText.ConfirmMerchantPickup else RiderText.MarkPickupDone,
            enabled = !actionsDisabled && custodyNote.isNotBlank() && (expectedCount == null || receivedCount == expectedCount),
            onClick = { onMarkPickupDone(currentMission, custodyNote, receivedCount.takeIf { expectedCount != null }) },
        )
        step == RiderMissionStep.HomeDelivery && (canOpenCachedProof || (!isOffline && offlineRoute?.hasPendingAction != true)) ->
            RouteAction(
                label = if (canOpenCachedProof) RiderText.OfflineProofOpen else RiderText.RouteArrivedAtDestination,
                enabled = !actionsDisabled || canOpenCachedProof,
                onClick = { onOpenDeliveryProof(currentMission) },
            )
        step == RiderMissionStep.RelayDeposit -> RouteAction(
            label = RiderText.ConfirmDeposit,
            enabled = canEnterRelayProof && lockerSlot.isNotBlank() && relayProof.isNotBlank(),
            onClick = { onConfirmRelayDeposit(currentMission, lockerSlot, relayProof) },
        )
        else -> null
    }
    val actionError = if (actionFailed || actionErrorText != null) actionErrorText ?: RiderText.MissionActionFailed else null
    if (currentMission.hasRecordedRelayDeposit()) {
        RouteActionLayout(
            modifier = modifier,
            action = onBackToMissions?.let { RouteAction(RiderText.RelayReceiptFinish, true, it) },
            actionError = actionError,
            navigation = null,
            connectionNotice = { RelayReceiptBanner(currentMission.displayReference) },
            afterAction = onRefresh?.let { refresh -> { RelayReceiptRefresh(refresh, enabled = canRefresh) } },
            largerGuidanceText = largerGuidanceText,
        ) {
            item {
                RelayDepositReceiptCard(currentMission, detailsOpen, onToggleDetails = { detailsOpen = !detailsOpen }) {
                    HorizontalDivider()
                    RouteDetails(currentMission, step)
                }
            }
        }
        return
    }
    val homeDelivery = step == RiderMissionStep.HomeDelivery
    if (step == RiderMissionStep.Pickup && problemDialogOpen && !actionsDisabled) {
        RiderPickupProblemReportDialog(
            reasons = problemReasons,
            retryDraft = retryProblemDraft,
            onDismiss = { problemDialogOpen = false },
            onSubmit = { draft ->
                problemDialogOpen = false
                onReportProblem(currentMission, draft)
            },
        )
    }
    if (canCancel && cancelDialogOpen && !actionsDisabled) {
        RiderPickupCancellationDialog(
            title = RiderText.CancelMission,
            guidance = RiderText.CancelMissionGuidance,
            requiredMessage = RiderText.CancelMissionReasonRequired,
            confirmation = RiderText.CancelMission,
            reason = cancelReason,
            reasonTouched = cancelReasonTouched,
            maxLength = MaxPickupReasonLength,
            onReasonChange = {
                cancelReason = sanitizePickupText(it, MaxPickupReasonLength)
                cancelReasonTouched = true
            },
            onDismiss = {
                cancelDialogOpen = false
                cancelReasonTouched = false
            },
            onSubmit = {
                cancelReasonTouched = true
                if (cancelReason.isNotBlank()) {
                    cancelDialogOpen = false
                    onCancelMission(currentMission, cancelReason.trim())
                }
            },
        )
    }

    val detailsContent: @Composable () -> Unit = {
        if (!openIncident) HorizontalDivider()
        if (compactPickup) {
            RiderStopActions(currentMission, step, enabled = contactsEnabled, outlined = true, offline = isOffline)
            if (onRefresh != null) {
                TextButton(onClick = onRefresh, enabled = canRefresh) { Text(appText(RiderText.Refresh)) }
            }
        }
        RouteDetails(mission = currentMission, step = step)
    }

    val navigation: (@Composable (Dp) -> Unit)? = if (navigationStop != null) {
        { height ->
            val trackingThisStop = navigationScope != null && gpsScope == navigationScope
            RiderMissionNavigation(
                stop = navigationStop,
                location = location.copy(
                    status = if (trackingThisStop) location.status else RiderPilotLocationStatus.Idle,
                    fix = location.fix.takeIf { trackingThisStop },
                    start = {
                        if (navigationScope != null) {
                            gpsScope = navigationScope
                            location.start()
                        }
                    },
                    stop = {
                        gpsScope = null
                        location.stop()
                    },
                ),
                mapHeight = height,
                largerGuidanceText = largerGuidanceText,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    } else null
    val reportDeliveryProblem: (@Composable () -> Unit)? = if (homeDelivery && canReportProblem) {
        {
            TextButton(
                onClick = openProblemReport,
                enabled = incidentActionEnabled,
                modifier = Modifier.fillMaxWidth(),
            ) { Text(appText(RiderText.ReportDeliveryProblem)) }
        }
    } else null

    RouteActionLayout(
        modifier = modifier,
        action = primaryAction,
        actionError = actionError,
        // Keep the relay form as the first scroll item even when the keyboard resizes the route.
        navigation = navigation.takeUnless { relayDeposit },
        connectionNotice = offlineRoute?.takeIf { offlineSnapshot != null }?.let { state ->
            { OfflineRiderRouteNotice(state, Modifier.padding(horizontal = SequoDesign.ScreenGutter, vertical = 6.dp)) }
        },
        afterAction = if (relayDeposit) {
            {
                Text(
                    appText(RiderText.RelayDepositCustomerPickup),
                    Modifier.fillMaxWidth().padding(top = 5.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                )
            }
        } else reportDeliveryProblem,
        largerGuidanceText = largerGuidanceText,
    ) {
        if (offlineRoute?.hasPendingAction == true) item {
            OfflineRiderActionNotice(offlineRoute, busy = actionInProgress)
        }
        item {
            val stopContent: @Composable () -> Unit = {
                Column(
                    Modifier.fillMaxWidth().padding(when {
                        homeDelivery -> 0.dp
                        operatorPickup || relayDeposit -> 13.dp
                        else -> SequoDesign.CardPadding
                    }),
                    verticalArrangement = Arrangement.spacedBy(if (operatorPickup) 8.dp else 10.dp),
                ) {
                    if (pickupOverview) {
                        PickupRouteHeader(currentMission, compactPickup, onRefresh, canRefresh)
                        if (!compactPickup) {
                            PickupRouteOverview(currentMission, enabled = contactsEnabled, offline = isOffline)
                        }
                    } else if (relayDeposit) {
                        RelayRouteHeader(currentMission.displayReference, onRefresh, canRefresh)
                        RelayRouteOverview(currentMission, largerGuidanceText)
                        RiderStopActions(currentMission, step, enabled = contactsEnabled, outlined = true, offline = isOffline)
                    } else if (homeDelivery) {
                        HomeDeliveryOverview(currentMission, largerGuidanceText)
                        RiderStopActions(currentMission, step, enabled = contactsEnabled, offline = isOffline)
                        if (onRefresh != null) {
                            TextButton(onClick = onRefresh, enabled = canRefresh) { Text(appText(RiderText.Refresh)) }
                        }
                    } else {
                        BoxWithConstraints(Modifier.fillMaxWidth()) {
                            val compactRefresh = maxWidth < 250.dp * LocalDensity.current.fontScale
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    currentMission.displayReference,
                                    modifier = Modifier.weight(1f),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (onRefresh != null && !waitingForOperations) {
                                    if (compactRefresh) {
                                        IconButton(onClick = onRefresh, enabled = canRefresh) {
                                            Icon(RiderSettingsIcons.Refresh, appText(RiderText.Refresh))
                                        }
                                    } else TextButton(onClick = onRefresh, enabled = canRefresh) { Text(appText(RiderText.Refresh)) }
                                }
                            }
                        }
                        if (openIncident) {
                            RiderReportedIncidentBanner(currentMission)
                        } else {
                            RouteStepOverview(currentMission, step, largerGuidanceText)
                        }
                        if (step != RiderMissionStep.ReadOnly) {
                            RiderStopActions(currentMission, step, enabled = contactsEnabled, offline = isOffline)
                        }
                    }

                    if (primaryAction == null && actionError != null) {
                        RouteFeedback(actionError, isError = true)
                    }
                    if (actionStatusText != null && !openIncident) {
                        RouteFeedback(actionStatusText)
                    }
                    when {
                        loadMessage != null -> RouteFeedback(loadMessage)
                        actionInProgress -> RouteFeedback(RiderText.MissionActionInProgress)
                    }

                    if (step != RiderMissionStep.ReadOnly && !homeDelivery) HorizontalDivider()
                    if (relayDeposit) {
                        RiderKeyValueRow(
                            appText(RiderText.PickupPackageReference),
                            currentMission.relayParcelReference ?: currentMission.merchantSubOrderReference?.takeIf(String::isNotBlank)
                                ?: appText(RiderText.RouteReferencePending),
                        )
                    } else if (currentMission.status == MissionStatus.DEPOSITED_AT_RELAY) {
                        RiderKeyValueRow(
                            appText(RiderText.PickupPackageReference),
                            currentMission.relayParcelReference ?: currentMission.merchantSubOrderReference?.takeIf(String::isNotBlank)
                                ?: appText(RiderText.NotAvailableYet),
                        )
                    }
                    if (step == RiderMissionStep.SequoReceipt || currentMission.status == MissionStatus.HANDED_TO_SEQUO) {
                        RiderKeyValueRow(
                            appText(RiderText.PickupPackageReference),
                            currentMission.consolidationReceipt?.packageReference
                                ?: currentMission.merchantSubOrderReference?.takeIf(String::isNotBlank)
                                ?: appText(RiderText.NotAvailableYet),
                        )
                    }
                    when (step) {
                        RiderMissionStep.Pickup -> {
                            if (pickupOverview) {
                                val reference = currentMission.pickupReference?.takeIf(String::isNotBlank) ?: if (!operatorPickup) {
                                    currentMission.merchantSubOrderReference?.takeIf(String::isNotBlank) ?: currentMission.merchantSubOrderId
                                } else null
                                PickupParcelDetails(
                                    reference ?: appText(RiderText.NotAvailableYet),
                                    currentMission.packageCount.takeIf { it > 0 },
                                    compact = compactPickup,
                                    operatorPickup = operatorPickup,
                                )
                            }
                            val instructions = when {
                                operatorPickup -> when (currentMission.pickupSource) {
                                    "SEQUO_CONSOLIDATION" -> RiderText.SequoPickupInstructions
                                    "RELAY_POINT" -> RiderText.RelayPickupInstructions
                                    else -> RiderText.OperatorPickupInstructions
                                }
                                merchantPickup -> RiderText.MerchantPickupInstructions
                                else -> RiderText.RoutePickupInstructions
                            }
                            if (pickupOverview) {
                                PickupGuidance(instructions, operatorPickup, largerGuidanceText)
                            } else {
                                Text(
                                    appText(instructions),
                                    style = MaterialTheme.typography.bodyMedium.withLargerGuidanceText(largerGuidanceText),
                                )
                            }
                            if (merchantPickupForm) {
                                MerchantPickupForm(
                                    expectedCount = expectedCount,
                                    receivedPackageCount = receivedCountText,
                                    onReceivedCountChange = { receivedCountText = it },
                                    custodyNote = custodyNote,
                                    onCustodyNoteChange = { custodyNote = sanitizePickupText(it, MaxCustodyNoteLength) },
                                    enabled = !actionsDisabled,
                                    onReportProblem = openProblemReport,
                                    onCancel = if (canCancel) ({ cancelDialogOpen = true }) else null,
                                )
                            } else if (!operatorPickup) {
                                OutlinedTextField(
                                    value = custodyNote,
                                    onValueChange = { custodyNote = sanitizePickupText(it, MaxCustodyNoteLength) },
                                    modifier = Modifier.fillMaxWidth(),
                                    enabled = !actionsDisabled,
                                    label = { Text(appText(RiderText.CustodyNote)) },
                                    placeholder = { Text(appText(RiderText.CustodyNotePlaceholder)) },
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                    maxLines = 3,
                                )
                            }
                        }
                        RiderMissionStep.HomeDelivery -> Unit
                        RiderMissionStep.RelayDeposit -> {
                            RelayDepositFields(
                                lockerSlot = lockerSlot,
                                onSlotChange = { lockerSlot = it.filterNot(Char::isISOControl).take(MaxLockerSlotLength) },
                                proof = relayProof,
                                onProofChange = { relayProof = sanitizePickupText(it, MaxCustodyNoteLength) },
                                enabled = !actionsDisabled,
                                relayAssigned = hasAssignedRelay,
                                onReportProblem = openProblemReport,
                                reportEnabled = incidentActionEnabled,
                                largerGuidanceText = largerGuidanceText,
                            )
                        }
                        RiderMissionStep.SequoReceipt -> Text(appText(
                            if (currentMission.consolidationReceipt?.awaitingOperationsReceipt == false) RiderText.ConsolidationReceiptCheck
                            else RiderText.ConsolidationReceiptPending,
                        ))
                        RiderMissionStep.ReadOnly -> when {
                            openIncident -> {
                                (currentMission.relayParcelReference ?: currentMission.merchantSubOrderReference?.takeIf(String::isNotBlank))?.let {
                                    RiderKeyValueRow(appText(RiderText.PickupPackageReference), it)
                                }
                                RiderIncidentDetails(currentMission.incident, currentMission.displayReference)
                            }
                            currentMission.status == MissionStatus.DEPOSITED_AT_RELAY -> Text(appText(RiderText.RouteAtRelayGuidance))
                            else -> Unit
                        }
                    }
                    if (operatorPickup) {
                        PickupExceptionActions(
                            enabled = !actionsDisabled,
                            onReportProblem = openProblemReport,
                            onCancel = if (canCancel) ({ cancelDialogOpen = true }) else null,
                            operatorPickup = true,
                        )
                    } else if (!merchantPickupForm) {
                        if (canReportProblem && !relayDeposit && !homeDelivery) {
                            TextButton(onClick = openProblemReport, enabled = incidentActionEnabled) {
                                Text(appText(if (step == RiderMissionStep.Pickup) RiderText.CannotPickup else RiderText.ReportDeliveryProblem))
                            }
                        }
                        if (canCancel) {
                            TextButton(onClick = { cancelDialogOpen = true }, enabled = !actionsDisabled) {
                                Text(appText(RiderText.CancelMission))
                            }
                        }
                    }
                }
            }
            if (homeDelivery) stopContent() else RiderCard(content = stopContent)
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (openIncident) IncidentDetailsToggle(detailsOpen, onClick = { detailsOpen = !detailsOpen })
                if (operatorPickup) {
                    PickupDetailsToggle(detailsOpen, onToggle = { detailsOpen = !detailsOpen }, outlined = true)
                    if (detailsOpen) {
                        RiderCard {
                            Column(Modifier.fillMaxWidth().padding(SequoDesign.CardPadding)) { detailsContent() }
                        }
                    }
                } else if (!openIncident || detailsOpen) {
                    RiderCard {
                        Column(Modifier.fillMaxWidth().padding(horizontal = SequoDesign.CardPadding)) {
                            if (merchantPickupForm) {
                                PickupDetailsToggle(detailsOpen, onToggle = { detailsOpen = !detailsOpen })
                            } else if (!openIncident) {
                                TextButton(onClick = { detailsOpen = !detailsOpen }) {
                                    Text(appText(if (detailsOpen) RiderText.RouteHideDetails else RiderText.RouteShowDetails))
                                }
                            }
                            if (detailsOpen) {
                                detailsContent()
                                if (relayDeposit) navigation?.invoke(220.dp)
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class RouteNavigationScope(
    val missionId: String,
    val courierId: String?,
    val assignmentAt: String?,
    val status: MissionStatus,
    val destination: MissionDestinationType,
    val stopPin: RiderMapPin,
)

private data class RouteAction(val label: RiderText, val enabled: Boolean, val onClick: () -> Unit)

@Composable
private fun RouteActionLayout(
    modifier: Modifier,
    action: RouteAction?,
    actionError: RiderText?,
    navigation: (@Composable (Dp) -> Unit)?,
    connectionNotice: (@Composable () -> Unit)?,
    afterAction: (@Composable () -> Unit)?,
    largerGuidanceText: Boolean,
    content: LazyListScope.() -> Unit,
) {
    BoxWithConstraints(modifier.imePadding()) {
        val hasFooter = action != null || afterAction != null
        val keepActionVisible = hasFooter && maxHeight >= 180.dp
        val minimumPinnedHeight = if (largerGuidanceText) 600.dp else 515.dp
        val accessiblePinnedHeight = minimumPinnedHeight * LocalDensity.current.fontScale.coerceAtLeast(1f)
        val pinNavigation = navigation != null && maxHeight >= accessiblePinnedHeight
        val mapHeight = if (pinNavigation) (maxHeight * 0.43f).coerceIn(200.dp, 310.dp) else 220.dp
        val footer: @Composable (Modifier) -> Unit = { footerModifier ->
            Column(footerModifier) {
                if (action != null) RouteActionContent(action, actionError)
                afterAction?.invoke()
            }
        }

        Column(Modifier.fillMaxSize()) {
            connectionNotice?.invoke()
            if (pinNavigation) navigation(mapHeight)
            Surface(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                shape = if (pinNavigation) RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp) else MaterialTheme.shapes.extraSmall,
                color = if (pinNavigation) MaterialTheme.colorScheme.surface else Color.Transparent,
            ) {
                Column {
                    LazyColumn(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = SequoDesign.ScreenGutter, vertical = SequoDesign.SectionGap),
                        verticalArrangement = Arrangement.spacedBy(SequoDesign.SectionGap),
                    ) {
                        if (!pinNavigation && navigation != null) item { navigation(mapHeight) }
                        content()
                        if (!keepActionVisible && hasFooter) item { footer(Modifier.fillMaxWidth()) }
                    }
                    if (keepActionVisible) {
                        Surface(color = MaterialTheme.colorScheme.surface) {
                            Column {
                                HorizontalDivider()
                                footer(Modifier.padding(horizontal = SequoDesign.ScreenGutter, vertical = 8.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RouteActionContent(action: RouteAction, actionError: RiderText?, modifier: Modifier = Modifier) {
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (actionError != null) RouteFeedback(actionError, isError = true)
        val submit: () -> Unit = {
            focusManager.clearFocus()
            keyboard?.hide()
            action.onClick()
        }
        val icon = when (action.label) {
            RiderText.ConfirmMerchantPickup -> RiderMissionIcons.Check
            RiderText.ConfirmDeposit -> RiderMissionIcons.Check
            RiderText.RelayReceiptFinish -> RiderMissionIcons.Check
            RiderText.CheckPickupConfirmation -> RiderMissionIcons.Check
            RiderText.Refresh -> RiderSettingsIcons.Refresh
            else -> null
        }
        if (icon != null) {
            MissionActionButton(
                action.label,
                onClick = submit,
                enabled = action.enabled,
                modifier = Modifier.fillMaxWidth(),
                icon = icon,
            )
        } else {
            Button(onClick = submit, enabled = action.enabled, modifier = Modifier.fillMaxWidth()) { Text(appText(action.label)) }
        }
    }
}

@Composable
private fun RouteFeedback(label: RiderText, isError: Boolean = false) {
    Text(
        appText(label),
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium,
    )
}

@Composable
private fun RouteStepOverview(mission: RiderMission, step: RiderMissionStep, largerGuidanceText: Boolean) {
    val colors = MaterialTheme.colorScheme
    val accent = colors.primary
    val place = mission.currentStepPlace(step)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = colors.surfaceContainerLow,
        contentColor = colors.onSurface,
    ) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically) {
                RiderIconMark(RiderSection.ActiveRoute.navigationIcon(), Modifier.size(36.dp), color = accent)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        step.title?.let { appText(it) } ?: missionStatusText(mission.status),
                        modifier = Modifier.semantics { heading() },
                        style = MaterialTheme.typography.titleMedium.withLargerGuidanceText(largerGuidanceText),
                        fontWeight = FontWeight.Bold,
                        color = accent,
                    )
                    if (place != null) {
                        if (place.isEmpty() && step == RiderMissionStep.ReadOnly) {
                            Text(appText(RiderText.RoutePlaceUnavailable), style = MaterialTheme.typography.bodyMedium)
                        } else {
                            place.forEach {
                                Text(
                                    missionPlaceText(it),
                                    style = MaterialTheme.typography.bodyMedium.withLargerGuidanceText(largerGuidanceText),
                                )
                            }
                        }
                    }
                }
            }
            val phase = when (mission.status) {
                MissionStatus.ACCEPTED_BY_COURIER -> 0
                MissionStatus.PICKED_UP_FROM_SELLER -> 1
                MissionStatus.DEPOSITED_AT_RELAY, MissionStatus.HANDED_TO_SEQUO,
                MissionStatus.DELIVERED_TO_CUSTOMER, MissionStatus.RELEASED_BY_RELAY -> 2
                else -> null
            }
            if (phase != null) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    repeat(2) { index ->
                        val color = when {
                            index == phase -> colors.primary
                            index < phase -> colors.primary.copy(alpha = 0.62f)
                            else -> colors.outlineVariant
                        }
                        Box(Modifier.weight(1f).height(4.dp).background(color, CircleShape))
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeDeliveryOverview(mission: RiderMission, largerGuidanceText: Boolean) {
    val colors = MaterialTheme.colorScheme
    val place = mission.currentStepPlace(RiderMissionStep.HomeDelivery).orEmpty()
    val address = mission.navigationStop()?.address?.takeIf(String::isNotBlank) ?: place.getOrNull(1)
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(8.dp).background(colors.primary, CircleShape))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(appText(RiderText.RouteDeliveryInProgress), style = MaterialTheme.typography.labelLarge)
            Text(mission.displayReference, style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
        }
        Surface(shape = CircleShape, color = colors.primaryContainer, contentColor = colors.onPrimaryContainer) {
            Text(
                appText(RiderText.HomeDelivery),
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                style = MaterialTheme.typography.labelMedium,
            )
        }
    }
    HorizontalDivider()
    Text(
        place.firstOrNull()?.let { missionPlaceText(it) } ?: appText(RiderText.HomeDelivery),
        modifier = Modifier.semantics { heading() },
        style = MaterialTheme.typography.headlineSmall.withLargerGuidanceText(largerGuidanceText),
        fontWeight = FontWeight.Bold,
    )
    address?.takeUnless { it == place.firstOrNull() }?.let {
        Text(
            missionPlaceText(it),
            style = MaterialTheme.typography.bodyMedium.withLargerGuidanceText(largerGuidanceText),
            color = colors.onSurfaceVariant,
        )
    }
    val packages = when {
        mission.packageCount == 1 -> appText(RiderText.PickupExpectedOne)
        mission.packageCount > 1 -> appText(RiderText.PickupExpectedMany).replace("{count}", mission.packageCount.toString())
        else -> null
    }
    val references = listOfNotNull(
        packages,
        mission.orderReference?.takeIf(String::isNotBlank)?.let { "${appText(RiderText.OrderId)} $it" },
    )
    if (references.isNotEmpty()) {
        Text(references.joinToString(" · "), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
    }
    mission.payEstimateCfa()?.let {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            color = colors.surfaceContainerLow,
        ) {
            Row(
                Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(appText(RiderText.OfferEstimatedPay), Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
                Text(it.formatCfa(), style = MaterialTheme.typography.titleSmall)
            }
        }
    }
}

@Composable
private fun RouteDetails(mission: RiderMission, step: RiderMissionStep) {
    Column(Modifier.fillMaxWidth().padding(vertical = SequoDesign.CardPadding), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        mission.orderReference?.takeIf(String::isNotBlank)?.let { RiderKeyValueRow(appText(RiderText.OrderId), it) }
        RiderKeyValueRow(appText(RiderText.MissionType), missionModeText(mission.deliveryOptionId, mission.serviceType.name))
        mission.assignmentWorkforceType?.let { RiderKeyValueRow(appText(RiderText.Workforce), missionWorkforceText(it)) }
        mission.packageCount.takeIf { it > 0 }?.let { RiderKeyValueRow(appText(RiderText.PackageCount), it.toString()) }
        if (mission.isInProgress() && step != RiderMissionStep.HomeDelivery) {
            mission.payEstimateCfa()?.let { RiderKeyValueRow(appText(RiderText.OfferEstimatedPay), it.formatCfa()) }
        }
        val timing = missionEtaText(mission.etaMinutes, mission.slaLabel)
        if (timing != appText(RiderText.NotAvailableYet)) RiderKeyValueRow(appText(RiderText.EtaSla), timing)
        if (step == RiderMissionStep.Pickup && mission.dropoffArea.isNotBlank()) {
            RiderKeyValueRow(appText(RiderText.DropoffStop), missionPlaceText(mission.dropoffArea))
        }
        if (step == RiderMissionStep.HomeDelivery) {
            mission.customerDeliveryNote?.takeIf { it.isNotBlank() && mission.currentStop == null }?.let {
                RiderKeyValueRow(appText(RiderText.CustomerDeliveryNote), it)
            }
        }
        if (step == RiderMissionStep.ReadOnly && mission.status != MissionStatus.PROBLEM_REPORTED && mission.incident?.awaitingOperations != true) {
            Text(appText(RiderText.RouteOperationsHelp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun sanitizePickupText(input: String, maxLength: Int): String =
    input
        .filter { it.isAllowedPickupTextChar() }
        .take(maxLength)

private fun Char.isAllowedPickupTextChar(): Boolean =
    isLetterOrDigit() || isWhitespace() || this in ".,'!?;:-()/+"

private const val MaxCustodyNoteLength = 120
private const val MaxPickupReasonLength = 100
private const val MaxLockerSlotLength = 32
