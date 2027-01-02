package dev.orestegabo.sequorider.feature.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.orestegabo.sequo.design.SequoDesign
import dev.orestegabo.sequorider.feature.settings.AppLanguage
import dev.orestegabo.sequorider.feature.settings.RiderText
import dev.orestegabo.sequorider.feature.settings.appText
import dev.orestegabo.sequorider.ui.components.RiderActionButton
import dev.orestegabo.sequorider.ui.components.RiderOutlineButton
import dev.orestegabo.sequorider.ui.missions.RiderMissionIcons

@Composable
internal fun RiderApplicantReview(
    draft: RiderApplicantDraft,
    accountContacts: List<String>,
    busy: Boolean,
    isSubmitting: Boolean,
    isRefreshing: Boolean,
    errorMessage: String?,
    onAcknowledgedChange: (Boolean) -> Unit,
    onSubmit: () -> Unit,
    onEdit: () -> Unit,
    onRefresh: () -> Unit,
    onSupport: () -> Unit,
    onSignOut: () -> Unit,
    onLanguageChange: (AppLanguage) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(horizontal = SequoDesign.ScreenGutter, vertical = SequoDesign.SectionGap),
        verticalArrangement = Arrangement.spacedBy(SequoDesign.SectionGap),
    ) {
        ApplicantBrand(onLanguageChange)
        ApplicantReviewProgress()
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            ApplicantTitle(applicantText("Review your application", "Vérifiez votre candidature"))
            Text(
                applicantText(
                    "Please review your details before continuing to the next verification step.",
                    "Vérifiez vos informations avant de passer à l’étape suivante.",
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
            )
        }
        ApplicantPanel {
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                ApplicantReviewField(applicantText("First name", "Prénom"), Modifier.weight(1f)) {
                    ApplicantReviewValue(draft.firstName)
                }
                ApplicantReviewField(applicantText("Last name", "Nom"), Modifier.weight(1f)) {
                    ApplicantReviewValue(draft.lastName)
                }
            }
            HorizontalDivider(color = colors.outlineVariant)
            ApplicantReviewField(applicantText("Vehicle", "Véhicule")) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        draft.vehicleType.symbol,
                        modifier = Modifier.clearAndSetSemantics {},
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    ApplicantReviewValue(draft.vehicleType.label())
                }
            }
            HorizontalDivider(color = colors.outlineVariant)
            ApplicantReviewField(applicantText("Contact info", "Coordonnées")) {
                if (accountContacts.isEmpty()) {
                    ApplicantReviewValue(
                        applicantText("The contact on your Sequo account", "Les coordonnées de votre compte Sequo"),
                    )
                } else {
                    accountContacts.forEach { contact ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                if ('@' in contact) RiderMissionIcons.Message else RiderMissionIcons.Phone,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = colors.onSurfaceVariant,
                            )
                            ApplicantReviewValue(contact, Modifier.weight(1f, fill = false))
                        }
                    }
                }
            }
        }
        RiderApplicantConsent(
            acknowledged = draft.acknowledged,
            enabled = !busy,
            onAcknowledgedChange = onAcknowledgedChange,
        )
        ApplicantFeedback(errorMessage)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            RiderActionButton(onClick = onSubmit, enabled = !busy && draft.acknowledged, modifier = Modifier.fillMaxWidth()) {
                Text(
                    if (isSubmitting) applicantText("Sending…", "Envoi…")
                    else applicantText("Continue to verification", "Continuer la vérification"),
                    textAlign = TextAlign.Center,
                )
            }
            RiderOutlineButton(onClick = onEdit, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                Text(applicantText("Edit details", "Modifier les informations"), textAlign = TextAlign.Center)
            }
            if (errorMessage != null && !isSubmitting) {
                ApplicantRefresh(isRefreshing, checkAccess = false, onRefresh)
                TextButton(onClick = onSupport, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                    Text(appText(RiderText.Support))
                }
            }
            TextButton(
                onClick = onSignOut,
                enabled = !busy,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.textButtonColors(contentColor = colors.onSurfaceVariant),
            ) {
                Text(appText(RiderText.SignOut))
            }
        }
    }
}

@Composable
private fun ApplicantReviewProgress() {
    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Text(
            applicantText("Step 1 of 3 · Review profile", "Étape 1 sur 3 · Relire le profil"),
            style = MaterialTheme.typography.labelLarge,
            color = colors.primary,
            fontWeight = FontWeight.SemiBold,
        )
        Row(
            Modifier.fillMaxWidth().clearAndSetSemantics {},
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            repeat(3) { index ->
                Box(
                    Modifier.weight(1f).height(5.dp)
                        .background(if (index == 0) colors.primary else colors.outlineVariant, CircleShape),
                )
            }
        }
    }
}

@Composable
private fun ApplicantReviewField(label: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        content()
    }
}

@Composable
private fun ApplicantReviewValue(value: String, modifier: Modifier = Modifier) {
    Text(
        value,
        modifier = modifier,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
    )
}

internal val RiderApplicantVehicle.symbol: String
    get() = when (this) {
        RiderApplicantVehicle.Moto -> "🏍️"
        RiderApplicantVehicle.Bicycle -> "🚲"
        RiderApplicantVehicle.Car -> "🚗"
        RiderApplicantVehicle.Van -> "🚐"
    }
