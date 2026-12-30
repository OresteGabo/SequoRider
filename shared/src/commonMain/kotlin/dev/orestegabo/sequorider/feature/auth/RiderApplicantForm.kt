package dev.orestegabo.sequorider.feature.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.orestegabo.sequo.design.SequoActionButton
import dev.orestegabo.sequo.design.SequoDesign
import dev.orestegabo.sequo.design.SequoPanel

private const val NameLimit = 160
private const val AreaLimit = 128
private const val LandmarkLimit = 500

@Composable
internal fun RiderApplicantForm(
    initialName: String?,
    busy: Boolean,
    isSubmitting: Boolean,
    errorMessage: String?,
    onSubmit: (RiderApplicantDraft) -> Unit,
) {
    var name by remember { mutableStateOf(initialName.orEmpty()) }
    var city by remember { mutableStateOf("") }
    var neighborhood by remember { mutableStateOf("") }
    var landmark by remember { mutableStateOf("") }
    var vehicle by remember { mutableStateOf<RiderApplicantVehicle?>(null) }
    var acknowledged by remember { mutableStateOf(false) }
    var pendingConfirmation by remember { mutableStateOf<RiderApplicantDraft?>(null) }
    val focus = LocalFocusManager.current

    val draft = vehicle?.takeIf {
        acknowledged && name.trim().length in 1..NameLimit && city.trim().length in 1..AreaLimit &&
            neighborhood.trim().length in 1..AreaLimit && landmark.trim().length <= LandmarkLimit
    }?.let {
        RiderApplicantDraft(name.trim(), city.trim(), neighborhood.trim(), landmark.trim().ifEmpty { null }, it, acknowledged)
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        ApplicantTitle(applicantText("Apply to ride with SEQUO", "Devenir livreur SEQUO"))
        Text(applicantText("Tell us where you want to deliver and which vehicle you use.",
            "Indiquez où vous souhaitez livrer et quel véhicule vous utilisez."),
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }

    SequoPanel {
        Column(
            Modifier.fillMaxWidth().padding(SequoDesign.CardPadding),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ApplicantField(name, { name = it }, applicantText("Full name", "Nom complet"), NameLimit, !busy)
            ApplicantField(city, { city = it }, applicantText("City", "Ville"), AreaLimit, !busy)
            ApplicantField(neighborhood, { neighborhood = it }, applicantText("Neighborhood", "Quartier"), AreaLimit, !busy)
            ApplicantField(landmark, { landmark = it }, applicantText("Landmark (optional)", "Repère (facultatif)"), LandmarkLimit, !busy,
                imeAction = ImeAction.Done)
            ApplicantVehicleSelector(vehicle, !busy) { vehicle = it }
        }
    }

    Row(
        Modifier.fillMaxWidth().heightIn(min = SequoDesign.ControlHeight)
            .toggleable(value = acknowledged, enabled = !busy, role = Role.Checkbox, onValueChange = { acknowledged = it })
            .padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Checkbox(checked = acknowledged, enabled = !busy, onCheckedChange = null)
        Text(applicantText("I agree that SEQUO can review my application and contact me using my account details.",
            "J’accepte que SEQUO examine ma candidature et me contacte aux coordonnées de mon compte."),
            style = MaterialTheme.typography.bodyMedium)
    }

    ApplicantFeedback(errorMessage)
    SequoActionButton(
        onClick = {
            focus.clearFocus()
            pendingConfirmation = draft
        },
        enabled = !busy && draft != null,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(if (isSubmitting) applicantText("Sending…", "Envoi…")
        else applicantText("Review application", "Vérifier la candidature"), textAlign = TextAlign.Center)
    }

    pendingConfirmation?.let { confirmedDraft ->
        AlertDialog(
            onDismissRequest = { if (!busy) pendingConfirmation = null },
            title = { Text(applicantText("Send your application?", "Envoyer votre candidature ?")) },
            text = {
                Column(Modifier.heightIn(max = 232.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(confirmedDraft.displayName, fontWeight = FontWeight.SemiBold)
                    Text("${confirmedDraft.neighborhood}, ${confirmedDraft.city}")
                    Text(confirmedDraft.vehicleType.label())
                    confirmedDraft.landmark?.let { Text(it) }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingConfirmation = null
                        onSubmit(confirmedDraft)
                    },
                    enabled = !busy,
                ) {
                    Text(applicantText("Send application", "Envoyer"))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingConfirmation = null }, enabled = !busy) {
                    Text(applicantText("Edit", "Modifier"))
                }
            },
        )
    }
}

@Composable
private fun ApplicantField(value: String, onChange: (String) -> Unit, label: String, limit: Int, enabled: Boolean,
                           imeAction: ImeAction = ImeAction.Next) {
    val tooLong = value.trim().length > limit
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        modifier = Modifier.fillMaxWidth(),
        enabled = enabled,
        label = { Text(label) },
        shape = RoundedCornerShape(12.dp),
        singleLine = true,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = imeAction),
        isError = tooLong,
        supportingText = if (tooLong) {
            { Text(applicantText("Use at most $limit characters.", "$limit caractères maximum.")) }
        } else null,
    )
}

@Composable
private fun ApplicantVehicleSelector(selected: RiderApplicantVehicle?, enabled: Boolean, onSelect: (RiderApplicantVehicle) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Text(applicantText("Vehicle", "Véhicule"), Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        RiderApplicantVehicle.entries.chunked(2).forEach { group ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                group.forEach { vehicle ->
                    val isSelected = selected == vehicle
                    Surface(
                        modifier = Modifier.weight(1f).heightIn(min = SequoDesign.ControlHeight)
                            .selectable(selected = isSelected, enabled = enabled, role = Role.RadioButton, onClick = { onSelect(vehicle) }),
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) colors.primaryContainer else colors.surface,
                        border = BorderStroke(1.dp, if (isSelected) colors.primary else colors.outlineVariant),
                    ) {
                        Row(
                            Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = isSelected, enabled = enabled, onClick = null)
                            Text(vehicle.label(), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
    }
}
