package dev.orestegabo.sequorider.ui.route

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.orestegabo.sequorider.ui.components.RiderActionButton
import dev.orestegabo.sequo.design.SequoDesign
import dev.orestegabo.sequorider.ui.components.RiderOutlineButton
import dev.orestegabo.sequorider.ui.components.RiderCard
import dev.orestegabo.sequorider.feature.settings.RiderSettingsIcons
import dev.orestegabo.sequorider.feature.settings.RiderSupportDialog
import dev.orestegabo.sequorider.feature.settings.RiderText
import dev.orestegabo.sequorider.feature.settings.appText
import dev.orestegabo.sequorider.model.RiderIncidentPhoto
import dev.orestegabo.sequorider.model.RiderMission
import dev.orestegabo.sequorider.model.RiderProblemDraft
import dev.orestegabo.sequorider.model.RiderProblemReason
import dev.orestegabo.sequorider.model.RiderSection
import dev.orestegabo.sequorider.platform.RiderApplicationDocument
import dev.orestegabo.sequorider.platform.RiderApplicationJpegContentType
import dev.orestegabo.sequorider.platform.rememberRiderRouteExternalActions
import dev.orestegabo.sequorider.ui.chrome.navigationIcon
import dev.orestegabo.sequorider.ui.chrome.riderChevronBackIcon
import dev.orestegabo.sequorider.ui.missions.RiderMissionIcons
import dev.orestegabo.sequorider.ui.navigation.RiderBackHandler
import kotlinx.coroutines.launch

@Composable
internal fun IncidentReportScreen(
    mission: RiderMission,
    reasons: List<RiderProblemReason>,
    retryDraft: RiderProblemDraft?,
    submitting: Boolean,
    canSend: Boolean,
    problem: RiderText?,
    onBack: () -> Unit,
    onRetryRead: (() -> Unit)?,
    onSubmit: (RiderProblemDraft) -> Unit,
    modifier: Modifier = Modifier,
    canQueue: Boolean = false,
    offlineRoute: RiderOfflineRouteUi? = null,
) {
    val colors = MaterialTheme.colorScheme
    val operations = rememberRiderRouteExternalActions()
    val scope = rememberCoroutineScope()
    var reason by remember { mutableStateOf(retryDraft?.reason?.takeIf { it in reasons }) }
    var note by remember { mutableStateOf(retryDraft?.note.orEmpty()) }
    var photo by remember {
        mutableStateOf(retryDraft?.photo?.let { RiderApplicationDocument("incident.jpg", RiderApplicationJpegContentType, it.jpeg) })
    }
    var capturing by remember { mutableStateOf(false) }
    var confirmDiscard by remember { mutableStateOf(false) }
    var supportOpen by remember { mutableStateOf(false) }
    val pendingAction = offlineRoute?.hasPendingAction == true
    val canQueueIncident = canQueue && offlineRoute?.canQueueIncident == true
    val showCachedRoute = offlineRoute != null && (canQueue || problem == RiderText.OfflineMissions)
    val canEdit = (canSend || canQueueIncident) && !submitting && retryDraft == null && !pendingAction
    LaunchedEffect(pendingAction) {
        if (pendingAction) {
            reason = null
            note = ""
            photo = null
            confirmDiscard = false
        }
    }
    val allowBack = !submitting && !capturing
    val supportPhone = mission.operationsSupportPhone
    val back: () -> Unit = {
        if (allowBack) {
            if (!pendingAction && retryDraft == null && (reason != null || note.isNotEmpty() || photo != null)) confirmDiscard = true
            else onBack()
        }
    }
    val contactSupport: () -> Unit = {
        if (supportPhone == null) supportOpen = true
        else scope.launch { if (!operations.call(supportPhone)) supportOpen = true }
    }
    RiderBackHandler(enabled = !supportOpen && !confirmDiscard, onBack = back)
    val reference = mission.orderReference?.takeIf(String::isNotBlank)?.let {
        appText(RiderText.IncidentReportOrder).replace("{reference}", it)
    } ?: mission.displayReference
    val merchant = mission.pickupName.trim().takeIf { it.isNotBlank() && it != mission.displayReference && it != mission.merchantSubOrderReference }
    val subtitle = listOfNotNull(reference, merchant).joinToString(" · ")

    Surface(modifier.fillMaxSize().imePadding(), color = colors.background) {
        Column(Modifier.fillMaxSize()) {
            Surface(color = colors.surface) {
                Column {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = back, enabled = allowBack) {
                            Icon(riderChevronBackIcon, appText(RiderText.IncidentBack))
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                appText(RiderText.IncidentReportTitle),
                                modifier = Modifier.semantics { heading() },
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(subtitle, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                        }
                        IconButton(onClick = contactSupport, enabled = !capturing) {
                            Icon(RiderSettingsIcons.Support, appText(RiderText.IncidentContactSupport))
                        }
                    }
                    HorizontalDivider(color = colors.outlineVariant)
                }
            }
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                    .padding(horizontal = SequoDesign.ScreenGutter, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (showCachedRoute && offlineRoute != null) OfflineRiderRouteNotice(offlineRoute)
                if (pendingAction && offlineRoute != null) {
                    OfflineRiderActionNotice(offlineRoute, busy = submitting || capturing)
                } else {
                    Text(
                        appText(RiderText.IncidentReasonPrompt).uppercase(),
                        Modifier.semantics { heading() },
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.onSurfaceVariant,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        reasons.forEach { option ->
                            IncidentReasonRow(option, reason == option, canEdit && !capturing) { reason = option }
                        }
                    }
                    RiderCard {
                        Column(Modifier.fillMaxWidth().padding(11.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = note,
                                onValueChange = { note = it.filterNot { character -> character == '\u0000' }.take(IncidentNoteLimit) },
                                modifier = Modifier.fillMaxWidth(),
                                readOnly = !canEdit,
                                label = { Text(appText(RiderText.IncidentDetailsRequired)) },
                                placeholder = { Text(appText(RiderText.IncidentDetailsHint)) },
                                minLines = 2,
                                maxLines = 4,
                                shape = RoundedCornerShape(10.dp),
                            )
                            RiderIncidentPhotoField(
                                photo = photo,
                                onPhotoChange = { photo = it },
                                modifier = Modifier.fillMaxWidth(),
                                enabled = canEdit,
                                onCaptureInProgress = { capturing = it },
                            )
                        }
                    }
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        color = colors.surfaceContainerHigh,
                        contentColor = colors.onSurfaceVariant,
                    ) {
                        Row(
                            Modifier.padding(10.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(RiderSettingsIcons.Support, null, Modifier.size(19.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(appText(if (canQueueIncident) RiderText.OfflineIncidentGuide else RiderText.IncidentReviewGuidance),
                                    style = MaterialTheme.typography.bodySmall)
                                if (canQueueIncident) {
                                    Text(appText(RiderText.OfflineEvidenceSessionOnly), style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            }
            HorizontalDivider(color = colors.outlineVariant)
            Surface(color = colors.surface) {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = SequoDesign.ScreenGutter, vertical = 9.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    if (problem != null && !submitting && !(showCachedRoute && problem == RiderText.OfflineMissions)) {
                        Text(
                            appText(problem), Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                            style = MaterialTheme.typography.bodySmall, color = colors.error,
                        )
                        if (onRetryRead != null) {
                            TextButton(onClick = onRetryRead, enabled = !capturing) { Text(appText(RiderText.Refresh)) }
                        }
                    }
                    if (!pendingAction) RiderActionButton(
                        onClick = {
                            val selected = reason
                            val details = note.trim()
                            if ((canSend || canQueueIncident) && selected != null && details.isNotBlank()) {
                                onSubmit(retryDraft ?: RiderProblemDraft(selected, details, photo?.let { RiderIncidentPhoto(it.bytes) }))
                            }
                        },
                        enabled = (canSend || canQueueIncident) && !submitting && !capturing && reason != null && note.isNotBlank(),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(appText(when {
                            submitting -> RiderText.IncidentSending
                            canQueueIncident -> RiderText.OfflineIncidentSave
                            retryDraft != null -> RiderText.IncidentRetry
                            else -> RiderText.IncidentSubmit
                        }))
                    }
                    RiderOutlineButton(
                        onClick = contactSupport,
                        enabled = !capturing,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(appText(if (supportPhone == null) RiderText.IncidentContactSupport else RiderText.IncidentCallSupport))
                    }
                }
            }
        }
    }
    if (confirmDiscard) {
        AlertDialog(
            onDismissRequest = { confirmDiscard = false },
            title = { Text(appText(RiderText.IncidentDiscardTitle)) },
            text = { Text(appText(RiderText.IncidentDiscardMessage)) },
            confirmButton = { TextButton(onClick = onBack) { Text(appText(RiderText.IncidentDiscardConfirm)) } },
            dismissButton = { TextButton(onClick = { confirmDiscard = false }) { Text(appText(RiderText.Dismiss)) } },
        )
    }
    if (supportOpen) RiderSupportDialog(onClose = { supportOpen = false })
}

@Composable
private fun IncidentReasonRow(reason: RiderProblemReason, selected: Boolean, enabled: Boolean, onSelect: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val accent = if (selected) colors.primary else colors.onSurfaceVariant
    val (icon, description) = when (reason) {
        RiderProblemReason.RECIPIENT_UNREACHABLE -> incidentPhoneIcon to RiderText.IncidentRecipientHint
        RiderProblemReason.ADDRESS_UNCLEAR -> RiderMissionIcons.Pin to RiderText.IncidentAddressHint
        RiderProblemReason.PACKAGE_DAMAGED -> RiderSection.Missions.navigationIcon() to RiderText.IncidentDamageHint
        RiderProblemReason.RELAY_UNAVAILABLE -> RiderMissionIcons.Store to RiderText.IncidentRelayHint
        RiderProblemReason.SEQUO_UNAVAILABLE -> RiderMissionIcons.Store to RiderText.IncidentSequoHint
        RiderProblemReason.PACKAGE_MISSING -> RiderSection.Missions.navigationIcon() to RiderText.IncidentMissingHint
        RiderProblemReason.PICKUP_UNAVAILABLE -> RiderMissionIcons.Store to RiderText.IncidentPickupHint
        RiderProblemReason.OTHER -> RiderSettingsIcons.Help to RiderText.IncidentOtherHint
        RiderProblemReason.FLAT_TIRE -> RiderMissionIcons.Clock to RiderText.RoadsideFlatTireHint
        RiderProblemReason.COLLISION -> RiderMissionIcons.Warning to RiderText.RoadsideCollisionHint
        RiderProblemReason.MECHANICAL_BREAKDOWN -> RiderSettingsIcons.Build to RiderText.RoadsideBreakdownHint
        RiderProblemReason.POLICE_STOP -> RiderSettingsIcons.Shield to RiderText.RoadsidePoliceStopHint
        RiderProblemReason.ROAD_BLOCKED_WEATHER -> RiderMissionIcons.Bolt to RiderText.RoadsideBlockedWeatherHint
        RiderProblemReason.PACKAGE_LOST -> RiderSection.Missions.navigationIcon() to RiderText.RoadsideParcelHint
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = if (selected) colors.primaryContainer.copy(alpha = 0.28f) else colors.surface,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) accent else colors.outlineVariant),
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 59.dp)
                .selectable(selected, enabled = enabled, role = Role.RadioButton, onClick = onSelect)
                .padding(start = 9.dp, end = 10.dp, top = 7.dp, bottom = 7.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadioButton(selected, onClick = null, enabled = enabled)
            ReasonIcon(icon, selected)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(appText(reason.title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(appText(description), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun ReasonIcon(icon: ImageVector, selected: Boolean) {
    val colors = MaterialTheme.colorScheme
    Box(
        Modifier.size(32.dp).background(if (selected) colors.primaryContainer else colors.surfaceContainer, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, Modifier.size(18.dp), tint = if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant)
    }
}

private const val IncidentNoteLimit = 500
