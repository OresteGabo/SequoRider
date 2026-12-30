package dev.orestegabo.sequorider.feature.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.orestegabo.sequorider.ui.components.RiderActionButton
import dev.orestegabo.sequo.design.SequoDesign
import dev.orestegabo.sequorider.ui.components.RiderOutlineButton
import dev.orestegabo.sequorider.ui.missions.RiderMissionIcons
import dev.orestegabo.sequorider.ui.navigation.RiderBackHandler

private const val NameLimit = 160
private const val AreaLimit = 128
private const val LandmarkLimit = 500

@Composable
internal fun RiderApplicantForm(
    initialName: String?,
    accountContacts: List<String>,
    busy: Boolean,
    isSubmitting: Boolean,
    errorMessage: String?,
    onSubmit: (RiderApplicantDraft) -> Unit,
    onStepChanged: () -> Unit,
) {
    var name by remember { mutableStateOf(initialName.orEmpty()) }
    var city by remember { mutableStateOf("") }
    var neighborhood by remember { mutableStateOf("") }
    var landmark by remember { mutableStateOf("") }
    var vehicle by remember { mutableStateOf<RiderApplicantVehicle?>(null) }
    var acknowledged by remember { mutableStateOf(false) }
    var reviewing by remember { mutableStateOf(false) }
    val focus = LocalFocusManager.current

    val draft = vehicle?.takeIf {
        name.trim().length in 1..NameLimit && city.trim().length in 1..AreaLimit &&
            neighborhood.trim().length in 1..AreaLimit && landmark.trim().length <= LandmarkLimit
    }?.let {
        RiderApplicantDraft(name.trim(), city.trim(), neighborhood.trim(), landmark.trim().ifEmpty { null }, it, acknowledged)
    }

    fun editDetails() {
        reviewing = false
        onStepChanged()
    }

    RiderBackHandler(enabled = reviewing && !busy, onBack = ::editDetails)
    ApplicantStep(reviewing)
    if (reviewing && draft != null) {
        ApplicantTitle(applicantText("Review your application", "Vérifiez votre candidature"))
        ApplicantPanel {
            ApplicantReviewDetail(applicantText("Full name", "Nom complet"), draft.displayName)
            ApplicantReviewDetail(applicantText("Delivery area", "Zone de livraison"), "${draft.neighborhood}, ${draft.city}")
            ApplicantReviewDetail(applicantText("Vehicle", "Véhicule"), draft.vehicleType.label())
            draft.landmark?.let { ApplicantReviewDetail(applicantText("Landmark", "Repère"), it) }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            ApplicantReviewDetail(
                label = applicantText("How Sequo can reach you", "Comment Sequo peut vous joindre"),
                value = accountContacts.takeIf { it.isNotEmpty() }?.joinToString("\n")
                    ?: applicantText("The contact on your Sequo account", "Les coordonnées de votre compte Sequo"),
            )
        }
        Row(
            Modifier.fillMaxWidth().heightIn(min = SequoDesign.ControlHeight)
                .toggleable(value = acknowledged, enabled = !busy, role = Role.Checkbox, onValueChange = { acknowledged = it })
                .padding(vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Checkbox(checked = acknowledged, enabled = !busy, onCheckedChange = null)
            Text(
                applicantText(
                    "I agree that Sequo can review my application and contact me about it.",
                    "J’accepte que Sequo examine ma candidature et me contacte à ce sujet.",
                ),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        ApplicantFeedback(errorMessage)
        RiderActionButton(
            onClick = { onSubmit(draft) },
            enabled = !busy && acknowledged,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                if (isSubmitting) applicantText("Sending…", "Envoi…")
                else applicantText("Continue to verification", "Continuer la vérification"),
                textAlign = TextAlign.Center,
            )
        }
        RiderOutlineButton(onClick = ::editDetails, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
            Text(applicantText("Edit details", "Modifier les informations"), textAlign = TextAlign.Center)
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            ApplicantTitle(applicantText("Apply to deliver with Sequo", "Devenir livreur Sequo"))
            Text(
                applicantText(
                    "Tell us where you want to deliver and which vehicle you use.",
                    "Indiquez où vous souhaitez livrer et quel véhicule vous utilisez.",
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        ApplicantPanel {
            ApplicantField(name, { name = it }, applicantText("Full name", "Nom complet"), NameLimit, !busy)
            ApplicantField(city, { city = it }, applicantText("City", "Ville"), AreaLimit, !busy, example = "Lomé")
            ApplicantField(
                neighborhood, { neighborhood = it }, applicantText("Neighborhood", "Quartier"), AreaLimit, !busy, example = "Tokoin",
            )
            ApplicantField(
                landmark, { landmark = it }, applicantText("Landmark (optional)", "Repère (facultatif)"), LandmarkLimit, !busy,
                example = applicantText("e.g. near the market", "Ex. près du marché"), imeAction = ImeAction.Done,
            )
        }
        ApplicantPanel {
            ApplicantVehicleSelector(vehicle, !busy) { vehicle = it }
        }
        ApplicantFeedback(errorMessage)
        RiderActionButton(
            onClick = {
                focus.clearFocus()
                reviewing = true
                onStepChanged()
            },
            enabled = !busy && draft != null,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(applicantText("Review application", "Vérifier la candidature"), textAlign = TextAlign.Center)
            Icon(RiderMissionIcons.Forward, contentDescription = null, modifier = Modifier.padding(start = 8.dp).size(18.dp))
        }
    }
}

@Composable
private fun ApplicantStep(reviewing: Boolean) {
    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            if (reviewing) applicantText("Step 1 of 3 · Review profile", "Étape 1 sur 3 · Relire le profil")
            else applicantText("Step 1 of 3 · Profile", "Étape 1 sur 3 · Profil"),
            style = MaterialTheme.typography.labelLarge,
            color = colors.primary,
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(Modifier.weight(1f).height(5.dp).background(colors.primary, CircleShape))
            repeat(2) { Box(Modifier.weight(1f).height(5.dp).background(colors.outlineVariant, CircleShape)) }
        }
    }
}

@Composable
private fun ApplicantReviewDetail(label: String, value: String) {
    Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun ApplicantField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    limit: Int,
    enabled: Boolean,
    example: String? = null,
    imeAction: ImeAction = ImeAction.Next,
) {
    val tooLong = value.trim().length > limit
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        modifier = Modifier.fillMaxWidth(),
        enabled = enabled,
        label = { Text(label) },
        placeholder = example?.let { { Text(it) } },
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
    Column(Modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            applicantText("Which vehicle will you use?", "Quel véhicule utiliserez-vous ?"),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
        )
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
