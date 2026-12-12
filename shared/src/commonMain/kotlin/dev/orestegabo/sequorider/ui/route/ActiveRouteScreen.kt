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
import androidx.compose.foundation.text.KeyboardActions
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
import dev.orestegabo.sequorider.model.MissionStatus
import dev.orestegabo.sequorider.model.ProofRequirement
import dev.orestegabo.sequorider.model.RiderMission
import dev.orestegabo.sequorider.model.RiderProblemDraft
import dev.orestegabo.sequorider.model.RiderReleasedAssignment
import dev.orestegabo.sequorider.model.RiderSection
import dev.orestegabo.sequorider.model.formatCfa
import dev.orestegabo.sequorider.model.isInProgress
import dev.orestegabo.sequorider.model.payEstimateCfa
import dev.orestegabo.sequorider.ui.chrome.navigationIcon
import dev.orestegabo.sequorider.ui.components.RiderCard
import dev.orestegabo.sequorider.ui.components.RiderEmptyState
import dev.orestegabo.sequorider.ui.components.RiderIconMark
import dev.orestegabo.sequorider.ui.components.RiderKeyValueRow
import dev.orestegabo.sequorider.ui.missions.MissionActionButton
import dev.orestegabo.sequorider.ui.missions.RiderMissionIcons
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
    onConfirmDelivery: (RiderMission, String, String) -> Unit,
    onConfirmRelayDeposit: (mission: RiderMission, slotCode: String, proof: String) -> Unit,
    onReportProblem: (RiderMission, RiderProblemDraft) -> Unit,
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
) {
    val openIncident = mission?.status == MissionStatus.PROBLEM_REPORTED || mission?.incident?.awaitingOperations == true
    val step = if (openIncident) RiderMissionStep.ReadOnly else riderMissionStep(mission?.status, mission?.destinationType)
    val actionsDisabled = actionInProgress || isLoading || isOffline || accessDenied
    val canRefresh = !isLoading && !actionInProgress
    val loadMessage = when {
        accessDenied -> RiderText.MissionReadDenied
        isOffline -> RiderText.OfflineMissions
        isLoading -> RiderText.LoadingMissions
        else -> null
    }
    val assignmentAt = mission?.acceptedAt ?: mission?.assignedAt
    var custodyNote by remember(mission?.id, assignmentAt, step) { mutableStateOf("") }
    val expectedCount = mission?.expectedMerchantPickupCount()
    var receivedCountText by remember(mission?.id, mission?.acceptedAt, expectedCount) { mutableStateOf("") }
    var deliveryPin by remember(mission?.id, mission?.status, mission?.destinationType, mission?.pickupAt) { mutableStateOf("") }
    var deliveryNote by remember(mission?.id, assignmentAt, step) { mutableStateOf("") }
    var relayProof by remember(mission?.id, mission?.status, mission?.relayPointId) { mutableStateOf("") }
    var lockerSlot by remember(mission?.id, mission?.status, mission?.relayPointId) { mutableStateOf("") }
    var problemDialogOpen by remember(mission?.id) { mutableStateOf(false) }
    var cancelDialogOpen by remember(mission?.id, mission?.assignmentAttempt) { mutableStateOf(false) }
    var cancelReason by remember(mission?.id, mission?.assignmentAttempt) { mutableStateOf("") }
    var cancelReasonTouched by remember(mission?.id, mission?.assignmentAttempt) { mutableStateOf(false) }
    var detailsOpen by remember(mission?.id, step) { mutableStateOf(false) }

    if (mission == null) {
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
                        detail = if (cachedRoute != null && !accessDenied) {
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
    val canCancel = step == RiderMissionStep.Pickup && mission.pickupAt == null && mission.assignmentAttempt != null
    val operatorPickup = step == RiderMissionStep.Pickup && mission.operatorPickupRequired
    val waitingForOperations = step == RiderMissionStep.SequoReceipt || mission.status == MissionStatus.DEPOSITED_AT_RELAY ||
        openIncident
    val merchantPickup = step == RiderMissionStep.Pickup && mission.isMerchantPickup()
    val pickupOverview = merchantPickup || operatorPickup
    val merchantPickupForm = merchantPickup && !operatorPickup
    val compactPickup = merchantPickupForm && detailsOpen
    val relayDeposit = step == RiderMissionStep.RelayDeposit
    val receivedCount = receivedCountText.toIntOrNull()
    val requiresPin = ProofRequirement.DELIVERY_PIN in mission.proofRequirements
    val hasAssignedRelay = !mission.relayPointId.isNullOrBlank()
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
            onClick = { onMarkPickupDone(mission, custodyNote, receivedCount.takeIf { expectedCount != null }) },
        )
        step == RiderMissionStep.HomeDelivery -> RouteAction(
            label = RiderText.ConfirmDelivery,
            enabled = !actionsDisabled && (if (requiresPin) deliveryPin.length == MaxDeliveryPinLength else deliveryNote.isNotBlank()),
            onClick = {
                val enteredPin = deliveryPin
                deliveryPin = ""
                onConfirmDelivery(mission, enteredPin, deliveryNote)
            },
        )
        step == RiderMissionStep.RelayDeposit -> RouteAction(
            label = RiderText.ConfirmDeposit,
            enabled = canEnterRelayProof && lockerSlot.isNotBlank() && relayProof.isNotBlank(),
            onClick = {
                val enteredSlot = lockerSlot
                lockerSlot = ""
                onConfirmRelayDeposit(mission, enteredSlot, relayProof)
            },
        )
        else -> null
    }
    val actionError = if (actionFailed || actionErrorText != null) actionErrorText ?: RiderText.MissionActionFailed else null
    if (canReportProblem && problemDialogOpen && !actionsDisabled) {
        RiderProblemDialog(
            title = if (step == RiderMissionStep.Pickup) RiderText.CannotPickup else RiderText.ReportDeliveryProblem,
            reasons = problemReasons,
            retryDraft = retryProblemDraft,
            onDismiss = { problemDialogOpen = false },
            onSubmit = { draft ->
                problemDialogOpen = false
                onReportProblem(mission, draft)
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
                    onCancelMission(mission, cancelReason.trim())
                }
            },
        )
    }

    val detailsContent: @Composable () -> Unit = {
        if (!openIncident) HorizontalDivider()
        if (compactPickup) {
            RiderStopActions(mission, step, enabled = !actionsDisabled, outlined = true)
            if (onRefresh != null) {
                TextButton(onClick = onRefresh, enabled = canRefresh) { Text(appText(RiderText.Refresh)) }
            }
        }
        RouteDetails(
            mission = mission,
            step = step,
            deliveryNote = deliveryNote,
            onDeliveryNoteChange = { deliveryNote = sanitizePickupText(it, MaxPickupReasonLength) },
            actionsDisabled = actionsDisabled,
        )
    }

    RouteActionLayout(modifier, primaryAction, actionError) {
        item {
            RiderCard {
                Column(
                    Modifier.fillMaxWidth().padding(if (operatorPickup || relayDeposit) 13.dp else SequoDesign.CardPadding),
                    verticalArrangement = Arrangement.spacedBy(when {
                        relayDeposit -> 7.dp
                        operatorPickup -> 8.dp
                        else -> 10.dp
                    }),
                ) {
                    if (pickupOverview) {
                        PickupRouteHeader(mission, compactPickup, onRefresh, canRefresh)
                        if (!compactPickup) {
                            PickupRouteOverview(mission, enabled = !actionsDisabled)
                        }
                    } else if (relayDeposit) {
                        RelayRouteHeader(mission.displayReference, onRefresh, canRefresh)
                        RelayRouteOverview(mission)
                        RiderStopActions(mission, step, enabled = !actionsDisabled, outlined = true)
                    } else {
                        BoxWithConstraints(Modifier.fillMaxWidth()) {
                            val compactRefresh = maxWidth < 250.dp * LocalDensity.current.fontScale
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    mission.displayReference,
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
                        if (openIncident) RiderReportedIncidentBanner(mission) else RouteStepOverview(mission, step)
                        if (step != RiderMissionStep.ReadOnly) {
                            RiderStopActions(mission, step, enabled = !actionsDisabled)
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

                    if (step != RiderMissionStep.ReadOnly) HorizontalDivider()
                    if (relayDeposit || mission.status == MissionStatus.DEPOSITED_AT_RELAY) {
                        RiderKeyValueRow(
                            appText(RiderText.PickupPackageReference),
                            mission.relayParcelReference ?: mission.merchantSubOrderReference?.takeIf(String::isNotBlank)
                                ?: appText(RiderText.NotAvailableYet),
                        )
                    }
                    if (step == RiderMissionStep.SequoReceipt || mission.status == MissionStatus.HANDED_TO_SEQUO) {
                        RiderKeyValueRow(
                            appText(RiderText.PickupPackageReference),
                            mission.consolidationReceipt?.packageReference
                                ?: mission.merchantSubOrderReference?.takeIf(String::isNotBlank)
                                ?: appText(RiderText.NotAvailableYet),
                        )
                    }
                    when (step) {
                        RiderMissionStep.Pickup -> {
                            if (pickupOverview) {
                                val reference = mission.pickupReference?.takeIf(String::isNotBlank) ?: if (!operatorPickup) {
                                    mission.merchantSubOrderReference?.takeIf(String::isNotBlank) ?: mission.merchantSubOrderId
                                } else null
                                PickupParcelDetails(
                                    reference ?: appText(RiderText.NotAvailableYet),
                                    mission.packageCount.takeIf { it > 0 },
                                    compact = compactPickup,
                                    operatorPickup = operatorPickup,
                                )
                            }
                            val instructions = when {
                                operatorPickup -> when (mission.pickupSource) {
                                    "SEQUO_CONSOLIDATION" -> RiderText.SequoPickupInstructions
                                    "RELAY_POINT" -> RiderText.RelayPickupInstructions
                                    else -> RiderText.OperatorPickupInstructions
                                }
                                merchantPickup -> RiderText.MerchantPickupInstructions
                                else -> RiderText.RoutePickupInstructions
                            }
                            if (pickupOverview) PickupGuidance(instructions, operatorPickup)
                            else Text(appText(instructions), style = MaterialTheme.typography.bodyMedium)
                            if (merchantPickupForm) {
                                MerchantPickupForm(
                                    expectedCount = expectedCount,
                                    receivedPackageCount = receivedCountText,
                                    onReceivedCountChange = { receivedCountText = it },
                                    custodyNote = custodyNote,
                                    onCustodyNoteChange = { custodyNote = sanitizePickupText(it, MaxCustodyNoteLength) },
                                    enabled = !actionsDisabled,
                                    onReportProblem = { problemDialogOpen = true },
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
                        RiderMissionStep.HomeDelivery -> {
                            if (requiresPin) {
                                Text(appText(RiderText.RouteHomeInstructions), style = MaterialTheme.typography.bodyMedium)
                                DeliveryPinField(
                                    deliveryPin,
                                    enabled = !actionsDisabled,
                                    onChange = { deliveryPin = it.filter { char -> char in '0'..'9' }.take(MaxDeliveryPinLength) },
                                )
                            } else {
                                OutlinedTextField(
                                    value = deliveryNote,
                                    onValueChange = { deliveryNote = sanitizePickupText(it, MaxPickupReasonLength) },
                                    modifier = Modifier.fillMaxWidth(),
                                    enabled = !actionsDisabled,
                                    label = { Text(appText(RiderText.RouteDeliveryProof)) },
                                    maxLines = 3,
                                )
                            }
                        }
                        RiderMissionStep.RelayDeposit -> {
                            RelayDepositFields(
                                lockerSlot = lockerSlot,
                                onSlotChange = { lockerSlot = it.filterNot(Char::isISOControl).take(MaxLockerSlotLength) },
                                proof = relayProof,
                                onProofChange = { relayProof = sanitizePickupText(it, MaxCustodyNoteLength) },
                                enabled = !actionsDisabled,
                                relayAssigned = hasAssignedRelay,
                                onReportProblem = { problemDialogOpen = true },
                            )
                        }
                        RiderMissionStep.SequoReceipt -> Text(appText(
                            if (mission.consolidationReceipt?.awaitingOperationsReceipt == false) RiderText.ConsolidationReceiptCheck
                            else RiderText.ConsolidationReceiptPending,
                        ))
                        RiderMissionStep.ReadOnly -> when {
                            openIncident -> {
                                (mission.relayParcelReference ?: mission.merchantSubOrderReference?.takeIf(String::isNotBlank))?.let {
                                    RiderKeyValueRow(appText(RiderText.PickupPackageReference), it)
                                }
                                RiderIncidentDetails(mission.incident, mission.displayReference)
                            }
                            mission.status == MissionStatus.DEPOSITED_AT_RELAY -> Text(appText(RiderText.RouteAtRelayGuidance))
                            else -> Unit
                        }
                    }
                    if (operatorPickup) {
                        PickupExceptionActions(
                            enabled = !actionsDisabled,
                            onReportProblem = { problemDialogOpen = true },
                            onCancel = if (canCancel) ({ cancelDialogOpen = true }) else null,
                            operatorPickup = true,
                        )
                    } else if (!merchantPickupForm) {
                        if (canReportProblem && !relayDeposit) {
                            TextButton(onClick = { problemDialogOpen = true }, enabled = !actionsDisabled) {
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
                            if (detailsOpen) detailsContent()
                        }
                    }
                }
            }
        }
    }
}

private data class RouteAction(val label: RiderText, val enabled: Boolean, val onClick: () -> Unit)

@Composable
private fun RouteActionLayout(
    modifier: Modifier,
    action: RouteAction?,
    actionError: RiderText?,
    content: LazyListScope.() -> Unit,
) {
    BoxWithConstraints(modifier.imePadding()) {
        // A very short viewport, such as a landscape phone with its keyboard open, needs the full scroll area.
        val keepActionVisible = action != null && maxHeight >= 180.dp
        Column(Modifier.fillMaxSize()) {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = SequoDesign.ScreenGutter, vertical = SequoDesign.SectionGap),
                verticalArrangement = Arrangement.spacedBy(SequoDesign.SectionGap),
            ) {
                content()
                if (!keepActionVisible && action != null) {
                    item { RouteActionContent(action, actionError) }
                }
            }
            if (keepActionVisible) {
                Surface(color = MaterialTheme.colorScheme.surface) {
                    Column {
                        HorizontalDivider()
                        RouteActionContent(
                            action,
                            actionError,
                            Modifier.padding(horizontal = SequoDesign.ScreenGutter, vertical = 8.dp),
                        )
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
private fun RouteStepOverview(mission: RiderMission, step: RiderMissionStep) {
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
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = accent,
                    )
                    if (place != null) {
                        if (place.isEmpty() && step == RiderMissionStep.ReadOnly) {
                            Text(appText(RiderText.RoutePlaceUnavailable), style = MaterialTheme.typography.bodyMedium)
                        } else {
                            place.forEach { Text(missionPlaceText(it), style = MaterialTheme.typography.bodyMedium) }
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
private fun DeliveryPinField(deliveryPin: String, enabled: Boolean, onChange: (String) -> Unit) {
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    OutlinedTextField(
        value = deliveryPin,
        onValueChange = onChange,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(appText(RiderText.DeliveryPin)) },
        supportingText = { Text(appText(RiderText.DeliveryPinRequired)) },
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = {
            focusManager.clearFocus()
            keyboard?.hide()
        }),
        singleLine = true,
    )
}

@Composable
private fun RouteDetails(
    mission: RiderMission,
    step: RiderMissionStep,
    deliveryNote: String,
    onDeliveryNoteChange: (String) -> Unit,
    actionsDisabled: Boolean,
) {
    Column(Modifier.fillMaxWidth().padding(vertical = SequoDesign.CardPadding), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        mission.orderReference?.takeIf(String::isNotBlank)?.let { RiderKeyValueRow(appText(RiderText.OrderId), it) }
        RiderKeyValueRow(appText(RiderText.MissionType), missionModeText(mission.deliveryOptionId, mission.serviceType.name))
        mission.assignmentWorkforceType?.let { RiderKeyValueRow(appText(RiderText.Workforce), missionWorkforceText(it)) }
        mission.packageCount.takeIf { it > 0 }?.let { RiderKeyValueRow(appText(RiderText.PackageCount), it.toString()) }
        if (mission.isInProgress()) {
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
            if (ProofRequirement.DELIVERY_PIN in mission.proofRequirements) {
                OutlinedTextField(
                    value = deliveryNote,
                    onValueChange = onDeliveryNoteChange,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !actionsDisabled,
                    label = { Text(appText(RiderText.RouteOptionalDeliveryProof)) },
                    maxLines = 3,
                )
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
private const val MaxDeliveryPinLength = 6
private const val MaxLockerSlotLength = 32
