package dev.orestegabo.sequorider.feature.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.orestegabo.sequo.design.SequoDesign
import dev.orestegabo.sequorider.feature.settings.AppLanguage
import dev.orestegabo.sequorider.feature.settings.RiderText
import dev.orestegabo.sequorider.feature.settings.appText
import dev.orestegabo.sequorider.ui.chrome.riderChevronBackIcon
import dev.orestegabo.sequorider.ui.chrome.riderClipboardIcon
import dev.orestegabo.sequorider.ui.components.RiderActionButton
import dev.orestegabo.sequorider.ui.components.RiderCard
import dev.orestegabo.sequorider.ui.missions.RiderMissionIcons
import dev.orestegabo.sequorider.ui.navigation.RiderBackHandler

private const val NameLimit = 160

@Composable
internal fun RiderApplicantForm(
    initialFirstName: String?,
    initialLastName: String?,
    accountContacts: List<String>,
    busy: Boolean,
    isSubmitting: Boolean,
    isRefreshing: Boolean,
    errorMessage: String?,
    onSubmit: (RiderApplicantDraft) -> Unit,
    onRefresh: () -> Unit,
    onSupport: () -> Unit,
    onSignOut: () -> Unit,
    onLanguageChange: (AppLanguage) -> Unit,
    modifier: Modifier = Modifier,
) {
    var firstName by rememberSaveable { mutableStateOf(initialFirstName.orEmpty()) }
    var lastName by rememberSaveable { mutableStateOf(initialLastName.orEmpty()) }
    var vehicle by rememberSaveable { mutableStateOf<RiderApplicantVehicle?>(null) }
    var acknowledged by rememberSaveable { mutableStateOf(false) }
    var reviewing by rememberSaveable { mutableStateOf(false) }
    var confirmExit by rememberSaveable { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    val colors = MaterialTheme.colorScheme
    val trimmedFirstName = firstName.trim()
    val trimmedLastName = lastName.trim()
    val nameTooLong = trimmedFirstName.length + trimmedLastName.length + 1 > NameLimit
    val draft = vehicle?.takeIf { trimmedFirstName.isNotEmpty() && trimmedLastName.isNotEmpty() && !nameTooLong }?.let {
        RiderApplicantDraft(trimmedFirstName, trimmedLastName, it, acknowledged)
    }

    val requestExit = {
        if (!busy) {
            focus.clearFocus()
            confirmExit = true
        }
    }
    RiderBackHandler(enabled = !confirmExit) {
        if (!busy) {
            if (reviewing) reviewing = false else requestExit()
        }
    }

    if (reviewing && draft != null) {
        RiderApplicantReview(
            draft = draft,
            accountContacts = accountContacts,
            busy = busy,
            isSubmitting = isSubmitting,
            isRefreshing = isRefreshing,
            errorMessage = errorMessage,
            onAcknowledgedChange = { acknowledged = it },
            onSubmit = { if (!busy && draft.acknowledged) onSubmit(draft) },
            onEdit = { reviewing = false },
            onRefresh = onRefresh,
            onSupport = onSupport,
            onSignOut = requestExit,
            onLanguageChange = onLanguageChange,
            modifier = modifier.fillMaxSize(),
        )
    } else {
        Column(modifier.fillMaxSize()) {
            ApplicantHeader(onBack = requestExit, enabled = !busy)
            Column(
                modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                    .padding(horizontal = SequoDesign.ScreenGutter, vertical = SequoDesign.SectionGap),
                verticalArrangement = Arrangement.spacedBy(SequoDesign.SectionGap),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    ApplicantTitle(applicantText("Become a Sequo Rider", "Devenez Rider Sequo"))
                    Text(
                        applicantText(
                            "Complete your profile to start delivering in Lomé.",
                            "Complétez votre profil pour commencer à livrer à Lomé.",
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                    )
                }
                ApplicantSteps()
                ApplicantServiceArea()
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        OutlinedTextField(
                            value = firstName,
                            onValueChange = { firstName = it.take(NameLimit) },
                            modifier = Modifier.weight(1f),
                            enabled = !busy,
                            label = { Text(applicantText("First name", "Prénom")) },
                            shape = MaterialTheme.shapes.medium,
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
                            isError = nameTooLong,
                        )
                        OutlinedTextField(
                            value = lastName,
                            onValueChange = { lastName = it.take(NameLimit) },
                            modifier = Modifier.weight(1f),
                            enabled = !busy,
                            label = { Text(applicantText("Last name", "Nom")) },
                            shape = MaterialTheme.shapes.medium,
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                            isError = nameTooLong,
                        )
                    }
                    if (nameTooLong) {
                        Text(
                            applicantText(
                                "Use at most $NameLimit characters for both names together.",
                                "Limitez le prénom et le nom à $NameLimit caractères au total.",
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.error,
                        )
                    }
                }
                ApplicantVehicleSelector(vehicle, !busy) { vehicle = it }
                RiderApplicantConsent(acknowledged, enabled = !busy) { acknowledged = it }
                ApplicantNextStep(vehicle)
                ApplicantFeedback(errorMessage)
                if (errorMessage != null && !isSubmitting) {
                    ApplicantRefresh(isRefreshing, checkAccess = false, onRefresh)
                    TextButton(onClick = onSupport) { Text(appText(RiderText.Support)) }
                }
            }
            HorizontalDivider(color = colors.outlineVariant)
            Surface(color = colors.background) {
                RiderActionButton(
                    onClick = {
                        focus.clearFocus()
                        reviewing = true
                    },
                    enabled = !busy && draft != null && acknowledged,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = SequoDesign.ScreenGutter, vertical = 14.dp),
                ) {
                    Text(
                        applicantText("Review application", "Vérifier la candidature"),
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
    if (confirmExit) {
        AlertDialog(
            onDismissRequest = { confirmExit = false },
            title = { Text(applicantText("Leave profile verification?", "Quitter la vérification du profil ?")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(applicantText("You’ll return to the sign-in screen.", "Vous retournerez à l’écran de connexion."))
                    if (accountContacts.isNotEmpty()) {
                        Text(
                            accountContacts.joinToString("\n"),
                            color = colors.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmExit = false
                    onSignOut()
                }) { Text(appText(RiderText.SignOut)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmExit = false }) {
                    Text(applicantText("Keep editing", "Continuer la saisie"))
                }
            },
        )
    }
}

@Composable
internal fun RiderApplicantConsent(
    acknowledged: Boolean,
    enabled: Boolean,
    onAcknowledgedChange: (Boolean) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = SequoDesign.ControlHeight)
            .toggleable(value = acknowledged, enabled = enabled, role = Role.Checkbox, onValueChange = onAcknowledgedChange),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Checkbox(checked = acknowledged, enabled = enabled, onCheckedChange = null)
        Text(
            applicantText(
                "I agree that Sequo can review my application and contact me about it.",
                "J’accepte que Sequo examine mon dossier et me contacte à ce sujet.",
            ),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun ApplicantHeader(onBack: () -> Unit, enabled: Boolean) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().padding(start = 4.dp, end = SequoDesign.ScreenGutter, top = 6.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack, enabled = enabled) {
            Icon(riderChevronBackIcon, applicantText("Back", "Retour"))
        }
        Text(
            applicantText("Profile verification", "Vérification du profil"),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleLarge,
            color = colors.primary,
            fontWeight = FontWeight.SemiBold,
        )
        Surface(shape = CircleShape, color = colors.tertiary.copy(alpha = 0.12f), contentColor = colors.onSurface) {
            Text(
                applicantText("Step 1 of 3", "Étape 1 sur 3"),
                Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                style = MaterialTheme.typography.labelMedium,
            )
        }
    }
    HorizontalDivider(color = colors.outlineVariant)
}

@Composable
private fun ApplicantSteps() {
    val colors = MaterialTheme.colorScheme
    val current = applicantText("Current step", "Étape en cours")
    val steps = listOf(
        applicantText("Profile", "Profil"),
        applicantText("Verification", "Vérification"),
        applicantText("Approval", "Validation"),
    )
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = colors.surfaceContainerLow,
        border = BorderStroke(1.dp, colors.outlineVariant),
    ) {
        Box(Modifier.padding(horizontal = 10.dp, vertical = 14.dp)) {
            Canvas(Modifier.fillMaxWidth().height(16.dp)) {
                val columnWidth = size.width / steps.size
                repeat(steps.lastIndex) { index ->
                    val center = columnWidth * (index + 0.5f)
                    drawLine(
                        color = colors.outlineVariant,
                        start = Offset(center + 15.dp.toPx(), size.height / 2f),
                        end = Offset(center + columnWidth - 15.dp.toPx(), size.height / 2f),
                        strokeWidth = 2.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }
            }
            Row(Modifier.fillMaxWidth()) {
                steps.forEachIndexed { index, label ->
                    val active = index == 0
                    Column(
                        Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Box(
                            Modifier.size(16.dp).background(
                                if (active) colors.primary else colors.surfaceContainerLow,
                                CircleShape,
                            ).border(2.dp, if (active) colors.primary else colors.outlineVariant, CircleShape),
                        )
                        Text(
                            label,
                            modifier = if (active) Modifier.semantics { stateDescription = current } else Modifier,
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (active) colors.primary else colors.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ApplicantServiceArea() {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = colors.surfaceContainerLow,
        border = BorderStroke(1.dp, colors.outlineVariant),
    ) {
        Row(
            Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            Icon(RiderMissionIcons.Pin, contentDescription = null, modifier = Modifier.size(20.dp), tint = colors.primary)
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    applicantText("Service in Lomé", "Service à Lomé"),
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.primary,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    applicantText(
                        "You can adjust your pickup zones later in Settings.",
                        "Vous pourrez ajuster vos zones de retrait dans les paramètres.",
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun ApplicantNextStep(vehicle: RiderApplicantVehicle?) {
    val colors = MaterialTheme.colorScheme
    val documents = when (vehicle) {
        null -> applicantText(
            "The documents depend on your vehicle.",
            "Les justificatifs dépendent du véhicule choisi.",
        )
        RiderApplicantVehicle.Bicycle -> applicantText(
            "Identity document and profile photo",
            "Pièce d’identité et photo de profil",
        )
        else -> applicantText(
            "Identity document, profile photo, driving licence and vehicle document",
            "Pièce d’identité, photo de profil, permis et justificatif du véhicule",
        )
    }
    RiderCard {
        Row(
            Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                Modifier.size(42.dp).background(colors.surfaceContainerLow, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(riderClipboardIcon, contentDescription = null, Modifier.size(21.dp), tint = colors.onSurfaceVariant)
            }
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    applicantText("NEXT · STEP 2", "À VENIR · ÉTAPE 2"),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                )
                Text(
                    if (vehicle == RiderApplicantVehicle.Bicycle) {
                        applicantText("Identity verification", "Vérification de l’identité")
                    } else {
                        applicantText("Identity and vehicle verification", "Vérification de l’identité et du véhicule")
                    },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(documents, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun ApplicantVehicleSelector(
    selected: RiderApplicantVehicle?,
    enabled: Boolean,
    onSelect: (RiderApplicantVehicle) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            applicantText("Which vehicle will you use?", "Quel véhicule utiliserez-vous ?"),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
        )
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            RiderApplicantVehicle.entries.chunked(2).forEach { group ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    group.forEach { vehicle ->
                        val isSelected = selected == vehicle
                        Surface(
                            modifier = Modifier.weight(1f).heightIn(min = SequoDesign.ControlHeight)
                                .selectable(selected = isSelected, enabled = enabled, role = Role.RadioButton, onClick = { onSelect(vehicle) }),
                            shape = MaterialTheme.shapes.medium,
                            color = if (isSelected) colors.surfaceContainer else colors.surface,
                            border = BorderStroke(1.dp, if (isSelected) colors.primary else colors.outlineVariant),
                        ) {
                            Row(
                                Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    vehicle.symbol,
                                    modifier = Modifier.clearAndSetSemantics {},
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text(vehicle.label(), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                                if (isSelected) {
                                    Icon(RiderMissionIcons.Check, contentDescription = null, Modifier.size(16.dp), tint = colors.primary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
