package dev.orestegabo.sequorider.ui.route

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.password
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import dev.orestegabo.sequo.design.SequoDesign
import dev.orestegabo.sequorider.ui.components.RiderControlShape
import dev.orestegabo.sequorider.ui.components.RiderPanelShape
import dev.orestegabo.sequorider.feature.settings.RiderSettingsIcons
import dev.orestegabo.sequorider.feature.settings.RiderText
import dev.orestegabo.sequorider.feature.settings.appText
import dev.orestegabo.sequorider.model.MissionDestinationType
import dev.orestegabo.sequorider.model.MissionStatus
import dev.orestegabo.sequorider.model.ProofRequirement
import dev.orestegabo.sequorider.model.RiderMission
import dev.orestegabo.sequorider.ui.chrome.riderChevronBackIcon
import dev.orestegabo.sequorider.ui.missions.RiderMissionIcons

internal class HomeDeliveryProofDraft {
    val pin = mutableStateOf("")
    val note = mutableStateOf("")
}

@Composable
internal fun HomeDeliveryProofScreen(
    mission: RiderMission?,
    actionInProgress: Boolean,
    isOffline: Boolean,
    onBack: () -> Unit,
    onProblem: () -> Unit,
    onConfirm: (pin: String, note: String) -> Unit,
    modifier: Modifier = Modifier,
    actionError: RiderText? = null,
    isLoading: Boolean = false,
    canSubmit: Boolean = true,
    confirmed: Boolean = false,
    onDone: () -> Unit = onBack,
    onRefresh: (() -> Unit)? = null,
    retainedDraft: HomeDeliveryProofDraft? = null,
    offlineRoute: RiderOfflineRouteUi? = null,
    onQueueOfflineProof: ((pin: String, note: String) -> Unit)? = null,
) {
    val assignment = mission?.takeIf {
        !it.courierId.isNullOrBlank() && it.destinationType == MissionDestinationType.CUSTOMER_ADDRESS &&
            it.status == MissionStatus.PICKED_UP_FROM_SELLER && it.incident?.awaitingOperations != true
    }
    val visibleAssignment = assignment.takeUnless { confirmed || (isOffline && offlineRoute == null) }
    val requiresPin = ProofRequirement.DELIVERY_PIN in assignment?.proofRequirements.orEmpty()
    val pendingAction = !confirmed && offlineRoute?.hasPendingAction == true
    val canQueueProof = isOffline && !confirmed && !assignment?.pickupAt.isNullOrBlank() && requiresPin &&
        offlineRoute?.canCaptureHomeProof == true && onQueueOfflineProof != null
    val draft = retainedDraft ?: remember(assignment?.id, assignment?.courierId, assignment?.assignmentAttempt, requiresPin) {
        HomeDeliveryProofDraft()
    }
    var pin by draft.pin
    var note by draft.note
    LaunchedEffect(pendingAction) {
        if (pendingAction) {
            pin = ""
            note = ""
        }
    }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val unconfirmed = actionError == RiderText.DeliveryUnconfirmed
    val canEdit = visibleAssignment != null && !actionInProgress && !unconfirmed && !pendingAction &&
        (if (isOffline) canQueueProof else !isLoading && canSubmit)
    val pinInNote = requiresPin && pin.length == ProofPinLength && note.contains(pin)
    val complete = if (requiresPin) pin.length == ProofPinLength else note.isNotBlank()
    val canConfirm = canEdit && complete && !pinInNote
    val reportProblem = onProblem.takeIf {
        visibleAssignment != null && !pendingAction && !actionInProgress &&
            (if (isOffline) offlineRoute?.canQueueIncident == true else !isLoading && canSubmit)
    }?.let { report ->
        {
            pin = ""
            focusManager.clearFocus()
            keyboard?.hide()
            report()
        }
    }
    val tryConfirm: () -> Unit = {
        val enteredPin = pin.takeIf { requiresPin }.orEmpty()
        val cleanNote = note.trim()
        val validProof = if (requiresPin) enteredPin.length == ProofPinLength && !cleanNote.contains(enteredPin) else cleanNote.isNotEmpty()
        if (canEdit && validProof) {
            focusManager.clearFocus()
            keyboard?.hide()
            if (isOffline) {
                onQueueOfflineProof?.invoke(enteredPin, cleanNote)
            } else {
                pin = ""
                onConfirm(enteredPin, cleanNote)
            }
        }
    }
    val colors = MaterialTheme.colorScheme
    Surface(modifier.fillMaxSize(), color = colors.background) {
        BoxWithConstraints(Modifier.fillMaxSize().imePadding()) {
            val pinnedFooter = maxHeight >= 225.dp
            val footer: @Composable () -> Unit = {
                DeliveryProofFooter(
                    confirmed = confirmed,
                    actionInProgress = actionInProgress,
                    canConfirm = canConfirm,
                    queueOffline = canQueueProof,
                    onConfirm = tryConfirm,
                    onDone = onDone,
                )
            }
            Column(Modifier.fillMaxSize()) {
                DeliveryProofHeader(
                    reference = (if (confirmed) mission else visibleAssignment)?.displayReference?.takeIf(String::isNotBlank),
                    onBack = if (confirmed) onDone else onBack,
                    backEnabled = confirmed || !actionInProgress,
                    onProblem = reportProblem,
                )
                Column(
                    modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                        .padding(horizontal = SequoDesign.ScreenGutter, vertical = SequoDesign.SectionGap),
                    verticalArrangement = Arrangement.spacedBy(SequoDesign.SectionGap),
                ) {
                    if (confirmed) {
                        DeliveryProofConfirmed()
                    } else {
                        val issue = if (pinInNote) RiderText.DeliveryProofContainsPin else actionError
                        if (issue != null) DeliveryProofNotice(issue, isError = true)
                        if (isOffline && offlineRoute != null) OfflineRiderRouteNotice(offlineRoute)
                        if (pendingAction && offlineRoute != null) OfflineRiderActionNotice(offlineRoute, busy = actionInProgress)
                        if (canQueueProof && !pendingAction) {
                            DeliveryProofNotice(RiderText.OfflineProofGuide)
                            Text(appText(RiderText.OfflineEvidenceSessionOnly), style = MaterialTheme.typography.bodySmall)
                        } else if (isOffline && !pendingAction) DeliveryProofNotice(RiderText.DeliveryProofOffline)
                        else if (isLoading && !pendingAction) DeliveryProofNotice(RiderText.LoadingMissions)
                        else if (visibleAssignment == null && issue == null && !actionInProgress && !pendingAction) {
                            DeliveryProofNotice(RiderText.DeliveryProofUnavailable)
                        }
                        if (onRefresh != null && (visibleAssignment == null || unconfirmed) && !actionInProgress && !pendingAction) {
                            TextButton(onClick = onRefresh, enabled = !isLoading) { Text(appText(RiderText.Refresh)) }
                        }
                        if (visibleAssignment != null) DeliveryProofContext(visibleAssignment)
                        if (visibleAssignment != null && !pendingAction && (!isOffline || canQueueProof)) {
                            DeliveryProofInputPanel(
                                requiresPin = requiresPin,
                                pin = pin,
                                onPinChange = { input -> pin = input.filter { it in '0'..'9' }.take(ProofPinLength) },
                                pinInvalid = actionError == RiderText.DeliveryPinInvalid,
                                note = note,
                                onNoteChange = { input -> note = input.filter(::isDeliveryNoteChar).take(ProofNoteMaxLength) },
                                pinInNote = pinInNote,
                                canEdit = canEdit,
                                onPinProblem = reportProblem,
                            )
                        }
                    }
                    if (!pinnedFooter && !pendingAction) footer()
                }
                if (pinnedFooter && !pendingAction) {
                    Surface(color = colors.surface) {
                        Column {
                            HorizontalDivider()
                            Box(Modifier.padding(horizontal = SequoDesign.ScreenGutter, vertical = 10.dp)) { footer() }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DeliveryProofHeader(reference: String?, onBack: () -> Unit, backEnabled: Boolean, onProblem: (() -> Unit)?) {
    val colors = MaterialTheme.colorScheme
    Surface(color = colors.surface) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack, enabled = backEnabled) {
                    Icon(riderChevronBackIcon, appText(RiderText.DeliveryProofBack))
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        appText(RiderText.DeliveryProofTitle),
                        modifier = Modifier.semantics { heading() },
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.titleLarge,
                    )
                    if (reference != null) Text(reference, style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                }
                if (onProblem != null) IconButton(onClick = onProblem) {
                    Icon(RiderSettingsIcons.Help, appText(RiderText.DeliveryProofHelp))
                }
            }
            HorizontalDivider()
        }
    }
}

@Composable
private fun DeliveryProofContext(mission: RiderMission) {
    val colors = MaterialTheme.colorScheme
    val recipient = mission.dropoffStop.title.trim().takeIf { it.isNotBlank() && it != mission.destinationType.name }
    val address = mission.currentStop?.address?.trim()?.takeIf(String::isNotBlank)
    val area = mission.dropoffStop.area.trim().takeIf { it.isNotBlank() && address == null }
    val packageText = when {
        mission.packageCount == 1 -> appText(RiderText.PickupExpectedOne)
        mission.packageCount > 1 -> appText(RiderText.PickupExpectedMany).replace("{count}", mission.packageCount.toString())
        else -> null
    }
    if (recipient == null && address == null && area == null && packageText == null) return
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RiderPanelShape,
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outlineVariant),
    ) {
        Row(
            Modifier.padding(SequoDesign.CardPadding),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Surface(shape = CircleShape, color = colors.primaryContainer, contentColor = colors.onPrimaryContainer) {
                Box(Modifier.size(38.dp), contentAlignment = Alignment.Center) {
                    Icon(RiderMissionIcons.Pin, contentDescription = null, modifier = Modifier.size(20.dp))
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                if (recipient != null) {
                    Text(appText(RiderText.DeliveryProofRecipient), style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                    Text(recipient, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                }
                if (address != null || area != null) {
                    val placeLabel = if (address != null) RiderText.DeliveryProofAddress else RiderText.DeliveryProofArea
                    Text(appText(placeLabel), style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                    Text(address ?: checkNotNull(area), style = MaterialTheme.typography.bodyMedium)
                }
                if (packageText != null) Text(packageText, style = MaterialTheme.typography.labelLarge, color = colors.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun DeliveryProofInputPanel(
    requiresPin: Boolean,
    pin: String,
    onPinChange: (String) -> Unit,
    pinInvalid: Boolean,
    note: String,
    onNoteChange: (String) -> Unit,
    pinInNote: Boolean,
    canEdit: Boolean,
    onPinProblem: (() -> Unit)?,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RiderPanelShape,
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outlineVariant),
    ) {
        Column(Modifier.padding(SequoDesign.CardPadding), verticalArrangement = Arrangement.spacedBy(11.dp)) {
            if (requiresPin) {
                Text(
                    appText(RiderText.DeliveryPin),
                    modifier = Modifier.semantics { heading() },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(appText(RiderText.RouteHomeInstructions), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                DeliveryProofPinField(pin, onPinChange, canEdit, pinInvalid)
                Text(appText(RiderText.DeliveryPinRequired), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                if (onPinProblem != null) TextButton(onClick = onPinProblem) { Text(appText(RiderText.DeliveryProofPinProblem)) }
                HorizontalDivider()
            }
            OutlinedTextField(
                value = note,
                onValueChange = onNoteChange,
                modifier = Modifier.fillMaxWidth(),
                enabled = canEdit,
                isError = pinInNote,
                label = { Text(appText(if (requiresPin) RiderText.RouteOptionalDeliveryProof else RiderText.RouteDeliveryProof)) },
                supportingText = {
                    Text(appText(if (requiresPin) RiderText.DeliveryProofNoteHint else RiderText.DeliveryProofLegacyNoteHint))
                },
                minLines = 2,
                maxLines = 4,
            )
        }
    }
}

@Composable
private fun DeliveryProofPinField(pin: String, onChange: (String) -> Unit, enabled: Boolean, invalid: Boolean) {
    val colors = MaterialTheme.colorScheme
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val label = appText(RiderText.DeliveryPin)
    val count = appText(RiderText.DeliveryProofPinProgress)
        .replace("{entered}", pin.length.toString())
        .replace("{total}", ProofPinLength.toString())
    var focused by remember { mutableStateOf(false) }
    BasicTextField(
        value = pin,
        onValueChange = onChange,
        enabled = enabled,
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        textStyle = MaterialTheme.typography.titleLarge.copy(color = Color.Transparent),
        cursorBrush = SolidColor(Color.Transparent),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done, autoCorrectEnabled = false),
        keyboardActions = KeyboardActions(onDone = {
            focusManager.clearFocus()
            keyboard?.hide()
        }),
        modifier = Modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused }.semantics {
            contentDescription = label
            stateDescription = count
            password()
        },
        decorationBox = { innerField ->
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                innerField()
                Row(
                    Modifier.fillMaxWidth().clearAndSetSemantics {},
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    repeat(ProofPinLength) { index ->
                        val filled = index < pin.length
                        val active = enabled && focused && index == pin.length.coerceAtMost(ProofPinLength - 1)
                        val outline = when {
                            invalid -> colors.error
                            active -> colors.primary
                            else -> colors.outlineVariant
                        }
                        Surface(
                            Modifier.weight(1f).heightIn(min = SequoDesign.ControlHeight),
                            color = colors.surfaceContainerLow,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(if (active) 2.dp else 1.dp, outline),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (filled) Box(Modifier.size(9.dp).background(colors.onSurface, CircleShape))
                            }
                        }
                    }
                }
            }
        },
    )
}

@Composable
private fun DeliveryProofNotice(label: RiderText, isError: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = if (isError) colors.errorContainer else colors.surfaceContainerLow,
        contentColor = if (isError) colors.onErrorContainer else colors.onSurfaceVariant,
    ) {
        Text(
            appText(label),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp).semantics { liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun DeliveryProofConfirmed() {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RiderPanelShape,
        color = colors.primaryContainer,
        contentColor = colors.onPrimaryContainer,
    ) {
        Row(
            Modifier.padding(SequoDesign.CardPadding).semantics { liveRegion = LiveRegionMode.Polite },
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(RiderMissionIcons.Check, contentDescription = null)
            Text(appText(RiderText.DeliveryProofConfirmed), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun DeliveryProofFooter(
    confirmed: Boolean,
    actionInProgress: Boolean,
    canConfirm: Boolean,
    queueOffline: Boolean,
    onConfirm: () -> Unit,
    onDone: () -> Unit,
) {
    Button(
        onClick = if (confirmed) onDone else onConfirm,
        modifier = Modifier.fillMaxWidth().heightIn(min = SequoDesign.ControlHeight),
        enabled = confirmed || canConfirm,
        shape = RiderControlShape,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (actionInProgress && !confirmed) CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                strokeWidth = 2.dp,
            )
            Text(appText(when {
                confirmed -> RiderText.BackToMissions
                actionInProgress -> RiderText.DeliveryProofPending
                queueOffline -> RiderText.OfflineProofSave
                else -> RiderText.ConfirmDelivery
            }))
        }
    }
}

private fun isDeliveryNoteChar(char: Char): Boolean =
    char.isLetterOrDigit() || char.isWhitespace() || char in ".,'!?;:-()/+"

private const val ProofPinLength = 6
private const val ProofNoteMaxLength = 120
