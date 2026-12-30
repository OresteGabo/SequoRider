package dev.orestegabo.sequorider.ui.route

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.orestegabo.sequorider.ui.components.RiderActionButton
import dev.orestegabo.sequo.design.SequoDesign
import dev.orestegabo.sequorider.ui.components.RiderOutlineButton
import dev.orestegabo.sequorider.ui.components.RiderCard
import dev.orestegabo.sequorider.ui.components.RiderControlShape
import dev.orestegabo.sequorider.core.navigation.ScooterRoutePoint
import dev.orestegabo.sequorider.feature.settings.RiderSettingsIcons
import dev.orestegabo.sequorider.feature.settings.RiderSupportDialog
import dev.orestegabo.sequorider.feature.settings.RiderText
import dev.orestegabo.sequorider.feature.settings.appText
import dev.orestegabo.sequorider.model.MissionStatus
import dev.orestegabo.sequorider.model.RiderIncidentPhoto
import dev.orestegabo.sequorider.model.RiderMission
import dev.orestegabo.sequorider.model.RiderProblemDraft
import dev.orestegabo.sequorider.model.RiderProblemLocation
import dev.orestegabo.sequorider.model.RiderProblemReason
import dev.orestegabo.sequorider.platform.RiderApplicationDocument
import dev.orestegabo.sequorider.platform.RiderPilotLocationStatus
import dev.orestegabo.sequorider.platform.rememberRiderPilotLocation
import dev.orestegabo.sequorider.platform.rememberRiderRouteExternalActions
import dev.orestegabo.sequorider.ui.chrome.riderChevronBackIcon
import dev.orestegabo.sequorider.ui.chrome.riderSolidParcelIcon
import dev.orestegabo.sequorider.ui.missions.RiderMissionIcons
import dev.orestegabo.sequorider.ui.navigation.RiderBackHandler
import dev.orestegabo.sequorider.ui.navigation.pilot.LomePilotMap
import dev.orestegabo.sequorider.ui.navigation.pilot.rememberLomePilotBundle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.round
import kotlin.time.Clock

@Composable
internal fun RiderRoadsideIncidentScreen(
    mission: RiderMission?,
    submitting: Boolean,
    canSend: Boolean,
    canQueue: Boolean,
    problem: RiderText?,
    offlineRoute: RiderOfflineRouteUi? = null,
    retryDraft: RiderProblemDraft? = null,
    onRetryRead: (() -> Unit)? = null,
    onBack: () -> Unit,
    onSubmit: (RiderProblemDraft) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val external = rememberRiderRouteExternalActions()
    val scope = rememberCoroutineScope()
    val gps = rememberRiderPilotLocation()
    val assignment = mission?.id to mission?.assignmentAttempt
    var category by remember(assignment) { mutableStateOf<RoadsideCategory?>(null) }
    var parcelReason by remember(assignment) { mutableStateOf<RiderProblemReason?>(null) }
    var note by remember(assignment) { mutableStateOf("") }
    var photo by remember(assignment) { mutableStateOf<RiderApplicationDocument?>(null) }
    var point by remember(assignment) { mutableStateOf<RiderProblemLocation?>(null) }
    var requestTransfer by remember(assignment) { mutableStateOf(false) }
    var locating by remember(assignment) { mutableStateOf(false) }
    var locationFailure by remember(assignment) { mutableStateOf<RiderText?>(null) }
    var capturing by remember { mutableStateOf(false) }
    var supportOpen by remember { mutableStateOf(false) }
    var discardOpen by remember { mutableStateOf(false) }
    var emergencyDialFailed by remember { mutableStateOf(false) }

    val pendingAction = offlineRoute?.hasPendingAction == true
    val cachedRoute = offlineRoute != null && (canQueue || problem == RiderText.OfflineMissions)
    val acceptsChanges = mission != null && (canSend || canQueue) && !submitting &&
        retryDraft == null && !pendingAction
    val canEdit = acceptsChanges && !capturing
    val holdingParcel = mission?.status == MissionStatus.PICKED_UP_FROM_SELLER &&
        !mission.pickupAt.isNullOrBlank() && !mission.courierId.isNullOrBlank()
    val reason = category?.let { if (it == RoadsideCategory.Parcel) parcelReason else it.reason }
        ?.takeUnless { it == RiderProblemReason.PACKAGE_LOST && !holdingParcel }
    val hasRevision = !mission?.updatedAt.isNullOrBlank()
    val canAttachEvidence = canEdit && hasRevision
    val canRequestTransfer = hasRevision && holdingParcel && reason != RiderProblemReason.PACKAGE_LOST
    val canSubmit = mission != null && (canSend || canQueue) && !submitting && !capturing && !pendingAction &&
        (retryDraft != null || (reason != null && (photo == null || note.isNotBlank())))

    LaunchedEffect(assignment, canAttachEvidence) {
        if (!canAttachEvidence) {
            locating = false
            gps.stop()
        }
    }
    LaunchedEffect(pendingAction) {
        if (pendingAction) {
            category = null
            parcelReason = null
            note = ""
            photo = null
            point = null
            requestTransfer = false
            locationFailure = null
        }
    }
    LaunchedEffect(locating, gps.fix, canAttachEvidence) {
        val fix = gps.fix ?: return@LaunchedEffect
        val accuracy = fix.accuracyMeters ?: return@LaunchedEffect
        val age = Clock.System.now().toEpochMilliseconds() - fix.timestampMillis
        if (locating && canAttachEvidence && age in 0L..15_000L && accuracy in 0.1f..100f) {
            point = RiderProblemLocation(fix.latitude, fix.longitude, accuracy.toDouble())
            locating = false
            gps.stop()
        }
    }
    LaunchedEffect(locating) {
        if (locating) {
            delay(25_000)
            locationFailure = RiderText.RoadsideGpsFailed
            locating = false
            gps.stop()
        }
    }
    LaunchedEffect(locating, gps.status) {
        if (locating && gps.status in setOf(
                RiderPilotLocationStatus.PermissionDenied,
                RiderPilotLocationStatus.PermissionRestricted,
                RiderPilotLocationStatus.ApproximateLocation,
                RiderPilotLocationStatus.LocationDisabled,
            )
        ) {
            locationFailure = RiderText.RoadsideGpsSettings
            locating = false
            gps.stop()
        }
    }

    val dispatchNumber = mission?.operationsSupportPhone?.dialableRiderNumber()
    val contactSequo: () -> Unit = {
        if (dispatchNumber == null) supportOpen = true
        else scope.launch {
            if (!external.call(dispatchNumber)) supportOpen = true
        }
    }
    val callEmergency: () -> Unit = {
        scope.launch { emergencyDialFailed = !external.call(TogoRescueNumber) }
    }
    val allowBack = !submitting && !capturing
    val back: () -> Unit = {
        if (allowBack) {
            if (retryDraft == null && !pendingAction &&
                (category != null || note.isNotEmpty() || photo != null || point != null || requestTransfer)
            ) discardOpen = true else onBack()
        }
    }
    RiderBackHandler(enabled = !supportOpen && !discardOpen, onBack = back)
    val reference = mission?.orderReference?.takeIf(String::isNotBlank)?.let {
        appText(RiderText.IncidentReportOrder).replace("{reference}", it)
    } ?: mission?.displayReference?.takeIf(String::isNotBlank)

    Surface(modifier.fillMaxSize().imePadding(), color = colors.background) {
        Column(Modifier.fillMaxSize()) {
            Surface(color = colors.surface) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = back, enabled = allowBack) {
                        Icon(riderChevronBackIcon, appText(if (mission == null) RiderText.Dismiss else RiderText.IncidentBack))
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            appText(RiderText.RoadsideTitle), Modifier.semantics { heading() },
                            style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                        )
                        Text(
                            listOfNotNull(appText(RiderText.RoadsideSubtitle), reference).joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = contactSequo) {
                        Icon(RiderSettingsIcons.Support, appText(RiderText.IncidentContactSupport))
                    }
                }
            }
            HorizontalDivider(color = colors.outlineVariant)
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                    .padding(horizontal = SequoDesign.ScreenGutter, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                RoadsideHelpCard(
                    dispatchNumber = dispatchNumber,
                    emergencyDialFailed = emergencyDialFailed,
                    onEmergency = callEmergency,
                    onSequoHelp = contactSequo,
                )
                if (mission != null) {
                    if (cachedRoute) OfflineRiderRouteNotice(offlineRoute)
                    if (pendingAction) {
                        OfflineRiderActionNotice(offlineRoute, busy = submitting || capturing)
                    } else if (retryDraft != null) {
                        RiderCard {
                            Text(
                                appText(RiderText.RoadsideRetryGuidance),
                                Modifier.fillMaxWidth().padding(12.dp),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    } else {
                        Text(
                            appText(RiderText.IncidentReasonPrompt).uppercase(),
                            Modifier.semantics { heading() }, style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold, color = colors.onSurfaceVariant,
                        )
                        RoadsideCategories(category, enabled = canEdit, onSelect = { category = it })
                        if (category == RoadsideCategory.Parcel) {
                            RoadsideParcelChoices(parcelReason, holdingParcel, canEdit) {
                                parcelReason = it
                                if (it == RiderProblemReason.PACKAGE_LOST) requestTransfer = false
                            }
                        }
                        RiderCard {
                            Column(
                                Modifier.fillMaxWidth().padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                RoadsideLocation(
                                    point = point,
                                    finding = locating,
                                    failure = locationFailure,
                                    enabled = canAttachEvidence,
                                    onStart = {
                                        locationFailure = null
                                        locating = true
                                        gps.start()
                                    },
                                    onStop = {
                                        locating = false
                                        gps.stop()
                                    },
                                    onSettings = gps.openSettings,
                                    onRemove = {
                                        point = null
                                        locationFailure = null
                                    },
                                )
                                if (!hasRevision) {
                                    Text(
                                        appText(RiderText.RoadsideEvidenceNeedsRefresh),
                                        style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant,
                                    )
                                }
                                if (canRequestTransfer) {
                                    HorizontalDivider(color = colors.outlineVariant)
                                    Row(
                                        Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(appText(RiderText.RoadsideTransfer), style = MaterialTheme.typography.titleSmall)
                                            Text(
                                                appText(RiderText.RoadsideTransferGuidance),
                                                style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant,
                                            )
                                        }
                                        val transferLabel = appText(RiderText.RoadsideTransfer)
                                        Switch(
                                            checked = requestTransfer,
                                            onCheckedChange = { requestTransfer = it },
                                            enabled = canEdit,
                                            modifier = Modifier.semantics { contentDescription = transferLabel },
                                        )
                                    }
                                }
                            }
                        }
                        OutlinedTextField(
                            value = note,
                            onValueChange = { note = it.filterNot { character -> character == '\u0000' }.take(RoadsideNoteLimit) },
                            modifier = Modifier.fillMaxWidth(),
                            readOnly = !canEdit,
                            label = {
                                Text(appText(if (photo == null) RiderText.RoadsideDetailsOptional else RiderText.IncidentDetailsRequired))
                            },
                            supportingText = if (photo != null && note.isBlank()) {
                                { Text(appText(RiderText.RoadsidePhotoNeedsDetails)) }
                            } else null,
                            placeholder = { Text(appText(RiderText.IncidentDetailsHint)) },
                            minLines = 2,
                            maxLines = 4,
                            shape = RoundedCornerShape(12.dp),
                        )
                        RiderIncidentPhotoField(
                            photo = photo,
                            onPhotoChange = { photo = it },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = acceptsChanges && hasRevision,
                            onCaptureInProgress = { capturing = it },
                        )
                        if (canQueue) {
                            Text(
                                appText(RiderText.OfflineEvidenceSessionOnly),
                                style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            if (mission != null) {
                HorizontalDivider(color = colors.outlineVariant)
                Surface(color = colors.surface) {
                    Column(
                        Modifier.fillMaxWidth().padding(horizontal = SequoDesign.ScreenGutter, vertical = 7.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (problem != null && !submitting && !(cachedRoute && problem == RiderText.OfflineMissions)) {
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
                                if (canSubmit) {
                                    val draft = retryDraft ?: reason?.let {
                                        RiderProblemDraft(
                                            reason = it,
                                            note = note.trim().takeIf(String::isNotEmpty),
                                            photo = photo?.takeIf { hasRevision }?.let { captured -> RiderIncidentPhoto(captured.bytes) },
                                            location = point?.takeIf { hasRevision },
                                            requestParcelTransfer = requestTransfer && canRequestTransfer,
                                        )
                                    }
                                    if (draft != null) onSubmit(draft)
                                }
                            },
                            enabled = canSubmit,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(appText(when {
                                submitting -> RiderText.IncidentSending
                                canQueue -> RiderText.OfflineIncidentSave
                                retryDraft != null -> RiderText.IncidentRetry
                                else -> RiderText.IncidentSubmit
                            }))
                        }
                        TextButton(onClick = back, enabled = allowBack, modifier = Modifier.fillMaxWidth()) {
                            Text(appText(RiderText.IncidentBack))
                        }
                    }
                }
            }
        }
    }
    if (discardOpen) {
        AlertDialog(
            onDismissRequest = { discardOpen = false },
            title = { Text(appText(RiderText.IncidentDiscardTitle)) },
            text = { Text(appText(RiderText.RoadsideDiscardMessage)) },
            confirmButton = { TextButton(onClick = onBack) { Text(appText(RiderText.IncidentDiscardConfirm)) } },
            dismissButton = { TextButton(onClick = { discardOpen = false }) { Text(appText(RiderText.Dismiss)) } },
        )
    }
    if (supportOpen) RiderSupportDialog(onClose = { supportOpen = false })
}

@Composable
private fun RoadsideHelpCard(
    dispatchNumber: String?,
    emergencyDialFailed: Boolean,
    onEmergency: () -> Unit,
    onSequoHelp: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = colors.errorContainer.copy(alpha = 0.56f),
        contentColor = colors.onErrorContainer,
        border = BorderStroke(1.dp, colors.error.copy(alpha = 0.32f)),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(RiderMissionIcons.Warning, null, Modifier.size(24.dp), tint = colors.error)
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        appText(RiderText.RoadsideHelpTitle), Modifier.semantics { heading() },
                        style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                    )
                    Text(appText(RiderText.RoadsideHelpGuidance), style = MaterialTheme.typography.bodySmall)
                }
            }
            Button(
                onClick = onEmergency,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = colors.error, contentColor = colors.onError),
                shape = RoundedCornerShape(10.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(RiderMissionIcons.Phone, null, Modifier.size(18.dp))
                    Text(appText(RiderText.RoadsideEmergencyCall))
                }
            }
            if (emergencyDialFailed) {
                Text(
                    appText(RiderText.RoadsideEmergencyDialFailed),
                    Modifier.semantics { liveRegion = LiveRegionMode.Assertive },
                    style = MaterialTheme.typography.bodySmall, color = colors.error,
                )
            }
        }
    }
    RiderOutlineButton(onClick = onSequoHelp, modifier = Modifier.fillMaxWidth()) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(RiderSettingsIcons.Support, null, Modifier.size(19.dp))
            Text(appText(if (dispatchNumber == null) RiderText.IncidentContactSupport else RiderText.RoadsideCallDispatch))
        }
    }
}

private enum class RoadsideCategory(
    val title: RiderText,
    val hint: RiderText,
    val reason: RiderProblemReason?,
    val icon: ImageVector,
) {
    Tire(RiderText.RoadsideFlatTire, RiderText.RoadsideFlatTireHint, RiderProblemReason.FLAT_TIRE, RiderMissionIcons.Wheel),
    Collision(RiderText.RoadsideCollision, RiderText.RoadsideCollisionHint, RiderProblemReason.COLLISION, RiderMissionIcons.Warning),
    Breakdown(RiderText.RoadsideBreakdown, RiderText.RoadsideBreakdownHint, RiderProblemReason.MECHANICAL_BREAKDOWN, RiderMissionIcons.Wrench),
    Police(RiderText.RoadsidePoliceStop, RiderText.RoadsidePoliceStopHint, RiderProblemReason.POLICE_STOP, RiderSettingsIcons.Shield),
    Weather(RiderText.RoadsideBlockedWeather, RiderText.RoadsideBlockedWeatherHint, RiderProblemReason.ROAD_BLOCKED_WEATHER, RiderMissionIcons.Rain),
    Parcel(RiderText.RoadsideParcel, RiderText.RoadsideParcelHint, null, riderSolidParcelIcon),
}

@Composable
private fun RoadsideCategories(
    selected: RoadsideCategory?,
    enabled: Boolean,
    onSelect: (RoadsideCategory) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    BoxWithConstraints(Modifier.fillMaxWidth().selectableGroup()) {
        val columns = if (maxWidth < 290.dp || LocalDensity.current.fontScale > 1.35f) 1 else 2
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            RoadsideCategory.entries.chunked(columns).forEach { choices ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    choices.forEach { choice ->
                        val active = choice == selected
                        Surface(
                            modifier = Modifier.weight(1f).clip(RiderControlShape)
                                .selectable(active, enabled, Role.RadioButton) { onSelect(choice) },
                            shape = RiderControlShape,
                            color = if (active) colors.primaryContainer.copy(alpha = 0.32f) else colors.surface,
                            border = BorderStroke(if (active) 1.5.dp else 1.dp, if (active) colors.primary else colors.outlineVariant),
                        ) {
                            Row(
                                Modifier.heightIn(min = 77.dp).padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = if (active) colors.primaryContainer else colors.surfaceContainerHigh,
                                    modifier = Modifier.size(33.dp),
                                ) {
                                    Icon(
                                        choice.icon, null, Modifier.padding(7.dp),
                                        tint = if (active) colors.primary else colors.onSurfaceVariant,
                                    )
                                }
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        appText(choice.title), style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(appText(choice.hint), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RoadsideParcelChoices(
    selected: RiderProblemReason?,
    holdingParcel: Boolean,
    enabled: Boolean,
    onSelect: (RiderProblemReason) -> Unit,
) {
    RiderCard {
        Column(Modifier.fillMaxWidth().selectableGroup().padding(horizontal = 10.dp, vertical = 2.dp)) {
            val options = listOf(
                RiderProblemReason.PACKAGE_DAMAGED to RiderText.RoadsideParcelDamaged,
                RiderProblemReason.PACKAGE_LOST to RiderText.RoadsideParcelLost,
            )
            options.forEach { (reason, label) ->
                val allowed = enabled && (reason != RiderProblemReason.PACKAGE_LOST || holdingParcel)
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 46.dp)
                        .selectable(selected == reason, allowed, Role.RadioButton) { onSelect(reason) },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    RadioButton(selected == reason, onClick = null, enabled = allowed)
                    Text(
                        appText(label), color = if (allowed) MaterialTheme.colorScheme.onSurface
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (!holdingParcel) {
                Text(
                    appText(RiderText.RoadsideParcelLostEarly), Modifier.padding(start = 8.dp, bottom = 8.dp),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RoadsideLocation(
    point: RiderProblemLocation?,
    finding: Boolean,
    failure: RiderText?,
    enabled: Boolean,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onSettings: () -> Unit,
    onRemove: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(RiderMissionIcons.Pin, null, Modifier.size(21.dp), tint = colors.primary)
        Text(
            appText(RiderText.RoadsideLocation), Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
        )
    }
    Text(
        appText(if (point == null) RiderText.RoadsideLocationGuidance else RiderText.RoadsideLocationAttached),
        style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant,
    )
    if (point != null) {
        RoadsidePointPreview(point)
    }
    if (finding || failure != null) {
        Text(
            appText(if (finding) RiderText.RoadsideGpsFinding else requireNotNull(failure)),
            Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant,
        )
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        if (finding) {
            TextButton(onClick = onStop, enabled = enabled) { Text(appText(RiderText.RoadsideGpsStop)) }
        } else {
            TextButton(onClick = onStart, enabled = enabled) {
                Text(appText(if (point == null) RiderText.RoadsideGpsAttach else RiderText.RoadsideGpsReplace))
            }
        }
        if (failure == RiderText.RoadsideGpsSettings) {
            TextButton(onClick = onSettings, enabled = enabled) { Text(appText(RiderText.RoadsideOpenSettings)) }
        }
        if (point != null && !finding) {
            TextButton(onClick = onRemove, enabled = enabled) { Text(appText(RiderText.RoadsideGpsRemove)) }
        }
    }
}

@Composable
private fun RoadsidePointPreview(point: RiderProblemLocation) {
    val colors = MaterialTheme.colorScheme
    val loaded by rememberLomePilotBundle(loadAttempt = 0)
    val pin = ScooterRoutePoint(point.latitude, point.longitude)
    val bundle = loaded?.getOrNull()?.takeIf { it.contains(pin) }
    if (bundle != null) LomePilotMap(
        bundle = bundle, pickup = pin, dropoff = null,
        planned = emptyList(), live = emptyList(), fix = null, onSelectPoint = null,
        modifier = Modifier.fillMaxWidth().height(135.dp),
        interactive = false,
    )
    val coordinates = "${round(point.latitude * 100_000) / 100_000}, ${round(point.longitude * 100_000) / 100_000}"
    val accuracy = point.accuracyMeters?.let { appText(RiderText.RoadsideAccuracy).replace("{meters}", round(it).toInt().toString()) }
    Text(
        listOfNotNull(coordinates, accuracy).joinToString(" · "),
        style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant,
    )
}

private const val TogoRescueNumber = "118"
private const val RoadsideNoteLimit = 500
