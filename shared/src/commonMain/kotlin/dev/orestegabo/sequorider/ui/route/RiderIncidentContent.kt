package dev.orestegabo.sequorider.ui.route

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.orestegabo.sequo.design.SequoActionButton
import dev.orestegabo.sequorider.feature.settings.RiderSettingsIcons
import dev.orestegabo.sequorider.feature.settings.RiderText
import dev.orestegabo.sequorider.feature.settings.appText
import dev.orestegabo.sequorider.feature.settings.missionPlaceText
import dev.orestegabo.sequorider.model.RiderIncident
import dev.orestegabo.sequorider.model.RiderIncidentAction
import dev.orestegabo.sequorider.model.RiderMission
import dev.orestegabo.sequorider.model.RiderParcelHolder
import dev.orestegabo.sequorider.model.RiderProblemDraft
import dev.orestegabo.sequorider.model.RiderProblemReason
import dev.orestegabo.sequorider.platform.rememberRiderRouteExternalActions
import dev.orestegabo.sequorider.ui.components.RiderKeyValueRow
import dev.orestegabo.sequorider.ui.missions.RiderMissionIcons
import dev.orestegabo.sequorider.ui.missions.missionAccent

internal fun RiderMissionStep.problemReasons(): List<RiderProblemReason> = when (this) {
    RiderMissionStep.Pickup -> listOf(
        RiderProblemReason.PACKAGE_MISSING, RiderProblemReason.PACKAGE_DAMAGED,
        RiderProblemReason.PICKUP_UNAVAILABLE, RiderProblemReason.OTHER,
    )
    RiderMissionStep.HomeDelivery -> listOf(
        RiderProblemReason.RECIPIENT_UNREACHABLE, RiderProblemReason.ADDRESS_UNCLEAR,
        RiderProblemReason.PACKAGE_DAMAGED, RiderProblemReason.OTHER,
    )
    RiderMissionStep.RelayDeposit -> listOf(
        RiderProblemReason.RELAY_UNAVAILABLE, RiderProblemReason.ADDRESS_UNCLEAR,
        RiderProblemReason.PACKAGE_DAMAGED, RiderProblemReason.OTHER,
    )
    RiderMissionStep.SequoReceipt -> listOf(
        RiderProblemReason.SEQUO_UNAVAILABLE, RiderProblemReason.ADDRESS_UNCLEAR,
        RiderProblemReason.PACKAGE_DAMAGED, RiderProblemReason.OTHER,
    )
    RiderMissionStep.ReadOnly -> emptyList()
}

@Composable
internal fun RiderProblemDialog(
    title: RiderText,
    reasons: List<RiderProblemReason>,
    retryDraft: RiderProblemDraft?,
    onDismiss: () -> Unit,
    onSubmit: (RiderProblemDraft) -> Unit,
) {
    var reason by remember(retryDraft) { mutableStateOf(retryDraft?.reason?.takeIf { it in reasons }) }
    var note by remember(retryDraft) { mutableStateOf(retryDraft?.note.orEmpty()) }
    val isPickup = title == RiderText.CannotPickup
    val canSubmit = reason != null && (reason != RiderProblemReason.OTHER || note.isNotBlank())
    val submit: () -> Unit = {
        reason?.let { onSubmit(RiderProblemDraft(it, note.trim().ifBlank { null })) }
    }
    val fields: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(if (isPickup) 14.dp else 8.dp)) {
            Column(Modifier.selectableGroup()) {
                for (option in reasons) {
                    Row(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            .selectable(selected = reason == option, role = Role.RadioButton, onClick = { reason = option }),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        RadioButton(selected = reason == option, onClick = null)
                        Text(
                            appText(option.title),
                            style = if (isPickup) MaterialTheme.typography.bodyLarge else LocalTextStyle.current,
                        )
                    }
                }
            }
            val label = if (reason == RiderProblemReason.OTHER) RiderText.FieldNoteRequired else RiderText.FieldNoteOptional
            if (isPickup) {
                PickupDialogField(
                    value = note,
                    onValueChange = { note = it.take(MaxProblemNoteLength) },
                    label = label,
                    placeholder = RiderText.PickupProblemNotePlaceholder,
                    labelStyle = MaterialTheme.typography.titleMedium,
                    minLines = 2,
                )
            } else {
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(MaxProblemNoteLength) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(appText(label)) },
                    maxLines = 3,
                )
            }
        }
    }
    if (isPickup) {
        RiderPickupProblemDialog(onDismiss = onDismiss, onSubmit = submit, canSubmit = canSubmit, fields = fields)
        return
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(appText(title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) { fields() }
        },
        confirmButton = {
            SequoActionButton(onClick = submit, enabled = canSubmit) { Text(appText(RiderText.ConfirmProblem)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(appText(RiderText.Dismiss)) } },
    )
}

@Composable
internal fun RiderReportedIncidentBanner(mission: RiderMission) {
    val colors = MaterialTheme.colorScheme
    val afterPickup = mission.pickupAt != null || mission.incident?.holder == RiderParcelHolder.RIDER
    val area = if (afterPickup) {
        mission.dropoffArea.takeUnless { it == mission.currentStop?.address }.orEmpty()
    } else {
        mission.pickupArea
    }
    val status = appText(RiderText.StatusProblem)
    val place = missionPlaceText(area)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = colors.errorContainer,
        contentColor = colors.onErrorContainer,
    ) {
        Row(
            Modifier.padding(horizontal = 13.dp, vertical = 13.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(incidentStatusIcon, contentDescription = null, modifier = Modifier.size(22.dp))
            Text(
                if (place.isBlank()) status else "$status · $place",
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleSmall,
            )
        }
    }
}

@Composable
internal fun RiderIncidentDetails(incident: RiderIncident?, reference: String, assignmentReleased: Boolean = false) {
    val external = rememberRiderRouteExternalActions()
    var copied by remember(reference) { mutableStateOf(false) }
    val copyReference: () -> Unit = {
        external.copyLocation(reference)
        copied = true
    }
    if (assignmentReleased) {
        if (incident != null) IncidentParcelHolder(incident)
        TextButton(onClick = copyReference) { Text(appText(RiderText.CopyMissionReference)) }
    } else {
        val colors = MaterialTheme.colorScheme
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            IncidentParcelHolder(incident)
            incident?.reason?.let { reason ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        if (reason == RiderProblemReason.RECIPIENT_UNREACHABLE) incidentPhoneIcon else RiderMissionIcons.Warning,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp),
                        tint = colors.error,
                    )
                    Text(
                        appText(reason.title),
                        modifier = Modifier.semantics { heading() },
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
            incident?.note?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            val instruction = when (incident?.nextAction) {
                RiderIncidentAction.KEEP_PARCEL_AND_CONTACT_OPERATIONS -> RiderText.FieldKeepParcel
                RiderIncidentAction.WAIT_FOR_OPERATIONS -> RiderText.FieldWaitForOperations
                RiderIncidentAction.CONTACT_OPERATIONS, null -> RiderText.FieldConfirmCustody
            }
            Text(appText(instruction), style = MaterialTheme.typography.bodyMedium)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                color = colors.surfaceContainerLow,
                contentColor = colors.onSurfaceVariant,
            ) {
                Row(
                    Modifier.padding(9.dp),
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(incidentInfoIcon, contentDescription = null, modifier = Modifier.size(17.dp))
                    Text(appText(RiderText.RouteProblemGuidance), style = MaterialTheme.typography.bodyMedium)
                }
            }
            TextButton(
                onClick = copyReference,
                contentPadding = PaddingValues(horizontal = 7.dp, vertical = 6.dp),
                colors = ButtonDefaults.textButtonColors(contentColor = missionAccent()),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(RiderMissionIcons.Copy, contentDescription = null, modifier = Modifier.size(19.dp))
                    Text(appText(RiderText.CopyMissionReference), style = MaterialTheme.typography.titleSmall)
                }
            }
        }
    }
    if (copied) Text(
        appText(RiderText.MissionReferenceCopied),
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        style = MaterialTheme.typography.bodySmall,
    )
}

@Composable
private fun IncidentParcelHolder(incident: RiderIncident?) {
    val holder = when (incident?.holder) {
        RiderParcelHolder.MERCHANT -> RiderText.FieldHolderMerchant
        RiderParcelHolder.RIDER -> RiderText.FieldHolderRider
        RiderParcelHolder.SEQUO -> RiderText.FieldHolderSequo
        RiderParcelHolder.RELAY -> RiderText.FieldHolderRelay
        RiderParcelHolder.UNKNOWN, null -> RiderText.FieldHolderUnknown
    }
    RiderKeyValueRow(appText(RiderText.FieldParcelHolder), appText(holder))
}

private val incidentStatusIcon = incidentCircleIcon("Incident status", isInformation = false)
private val incidentInfoIcon = incidentCircleIcon("Incident information", isInformation = true)

private fun incidentCircleIcon(name: String, isInformation: Boolean) = incidentOutlineIcon(name) {
    moveTo(21f, 12f)
    curveTo(21f, 17f, 17f, 21f, 12f, 21f)
    curveTo(7f, 21f, 3f, 17f, 3f, 12f)
    curveTo(3f, 7f, 7f, 3f, 12f, 3f)
    curveTo(17f, 3f, 21f, 7f, 21f, 12f)
    close()
    if (isInformation) {
        moveTo(12f, 7.8f); verticalLineTo(8f)
        moveTo(12f, 11f); verticalLineTo(16.2f)
    } else {
        moveTo(12f, 7.8f); verticalLineTo(13f)
        moveTo(12f, 16.2f); verticalLineTo(16.4f)
    }
}

private val incidentPhoneIcon = incidentOutlineIcon("Unreachable recipient") {
    moveTo(19.8f, 16.6f)
    lineTo(16.2f, 14.4f)
    quadTo(15.5f, 13.9f, 14.9f, 14.5f)
    lineTo(13.6f, 15.8f)
    quadTo(10f, 14.1f, 8.3f, 10.4f)
    lineTo(9.6f, 9.1f)
    quadTo(10.2f, 8.5f, 9.7f, 7.8f)
    lineTo(7.5f, 4.2f)
    quadTo(7f, 3.4f, 6.1f, 3.7f)
    lineTo(4.3f, 4.3f)
    quadTo(3.2f, 4.7f, 3.3f, 6f)
    curveTo(4.1f, 13.8f, 10.2f, 19.9f, 18f, 20.7f)
    quadTo(19.3f, 20.8f, 19.7f, 19.7f)
    lineTo(20.3f, 17.9f)
    quadTo(20.6f, 17.1f, 19.8f, 16.6f)
    close()
    moveTo(17.5f, 4f); verticalLineTo(7.6f)
    moveTo(17.5f, 10f); verticalLineTo(10.2f)
}

private fun incidentOutlineIcon(name: String, paths: PathBuilder.() -> Unit): ImageVector =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).path(
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 1.75f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
        pathBuilder = paths,
    ).build()

@Composable
internal fun IncidentDetailsToggle(expanded: Boolean, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(15.dp),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = missionAccent(),
        ),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(appText(if (expanded) RiderText.RouteHideDetails else RiderText.RouteShowDetails),
                style = MaterialTheme.typography.titleMedium)
            Icon(
                RiderSettingsIcons.Chevron,
                contentDescription = null,
                modifier = Modifier.rotate(if (expanded) -90f else 90f).size(18.dp),
            )
        }
    }
}

private val RiderProblemReason.title: RiderText
    get() = when (this) {
        RiderProblemReason.PACKAGE_MISSING -> RiderText.FieldParcelMissing
        RiderProblemReason.PACKAGE_DAMAGED -> RiderText.FieldParcelDamaged
        RiderProblemReason.PICKUP_UNAVAILABLE -> RiderText.FieldPickupUnavailable
        RiderProblemReason.RECIPIENT_UNREACHABLE -> RiderText.FieldRecipientUnreachable
        RiderProblemReason.ADDRESS_UNCLEAR -> RiderText.FieldAddressUnclear
        RiderProblemReason.RELAY_UNAVAILABLE -> RiderText.FieldRelayUnavailable
        RiderProblemReason.SEQUO_UNAVAILABLE -> RiderText.FieldSequoUnavailable
        RiderProblemReason.OTHER -> RiderText.FieldOther
    }

private const val MaxProblemNoteLength = 100
