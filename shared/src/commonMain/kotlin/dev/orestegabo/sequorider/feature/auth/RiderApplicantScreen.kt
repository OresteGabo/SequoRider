package dev.orestegabo.sequorider.feature.auth

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.safeContentPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.orestegabo.sequo.design.SequoActionButton
import dev.orestegabo.sequo.design.SequoDesign
import dev.orestegabo.sequo.design.SequoPanel
import dev.orestegabo.sequo.design.sequoBrandSymbolPainter
import dev.orestegabo.sequorider.feature.settings.AppLanguage
import dev.orestegabo.sequorider.feature.settings.LocalAppLanguage
import dev.orestegabo.sequorider.feature.settings.RiderText
import dev.orestegabo.sequorider.feature.settings.appText

internal enum class RiderApplicantStage { NEW, PENDING, APPROVED, REJECTED, ALREADY_PROVISIONED }

internal enum class RiderApplicantVehicle { Moto, Bicycle, Car, Van }

internal data class RiderApplicantProgress(
    val stage: RiderApplicantStage,
    val contactAvailable: Boolean,
    val submittedAt: String? = null,
    val updatedAt: String? = null,
)

internal data class RiderApplicantDraft(
    val displayName: String,
    val city: String,
    val neighborhood: String,
    val landmark: String?,
    val vehicleType: RiderApplicantVehicle,
    val acknowledged: Boolean,
)

@Composable
internal fun RiderApplicantScreen(
    accountKey: String,
    initialName: String?,
    status: RiderApplicantProgress?,
    isRefreshing: Boolean,
    isSubmitting: Boolean,
    errorMessage: String?,
    onSubmit: (RiderApplicantDraft) -> Unit,
    onRefresh: () -> Unit,
    onSignOut: () -> Unit,
    onLanguageChange: (AppLanguage) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val busy = isRefreshing || isSubmitting
    Box(
        modifier = modifier.fillMaxSize().background(colors.background).safeContentPadding().imePadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        key(accountKey) {
            Column(
                modifier = Modifier.widthIn(max = 510.dp).fillMaxWidth().verticalScroll(rememberScrollState())
                    .padding(horizontal = SequoDesign.ScreenGutter, vertical = SequoDesign.SectionGap),
                verticalArrangement = Arrangement.spacedBy(SequoDesign.SectionGap),
            ) {
                ApplicantBrand(onLanguageChange)
                when {
                    status == null -> ApplicantStatusUnavailable(isRefreshing, errorMessage, onRefresh)
                    status.stage == RiderApplicantStage.NEW && !status.contactAvailable -> ApplicantContactRequired(busy, errorMessage, onRefresh)
                    status.stage == RiderApplicantStage.NEW -> {
                        RiderApplicantForm(initialName, busy, isSubmitting, errorMessage, onSubmit)
                        if (errorMessage != null && !isSubmitting) {
                            ApplicantRefresh(isRefreshing, checkAccess = false, onRefresh)
                        }
                    }
                    else -> RiderApplicantStatusCard(status, isRefreshing, errorMessage, onRefresh)
                }
                TextButton(
                    onClick = onSignOut,
                    modifier = Modifier.fillMaxWidth().heightIn(min = SequoDesign.ControlHeight),
                ) {
                    Text(applicantText("Sign out", "Se déconnecter"))
                }
            }
        }
    }
}

@Composable
private fun ApplicantBrand(onLanguageChange: (AppLanguage) -> Unit) {
    val language = LocalAppLanguage.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(sequoBrandSymbolPainter(), contentDescription = null, modifier = Modifier.size(37.dp))
        Text(appText(RiderText.AppName), Modifier.weight(1f), color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Row(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf(AppLanguage.English, AppLanguage.French).forEach { option ->
                val english = option == AppLanguage.English
                val label = if (english) "English" else "Français"
                FilterChip(
                    selected = option == language,
                    onClick = { onLanguageChange(option) },
                    label = { Text(if (english) "EN" else "FR") },
                    modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = label },
                )
            }
        }
    }
}

@Composable
private fun ApplicantStatusUnavailable(isRefreshing: Boolean, errorMessage: String?, onRefresh: () -> Unit) {
    ApplicantTitle(applicantText("Rider application", "Candidature livreur"))
    SequoPanel {
        Column(
            Modifier.fillMaxWidth().padding(SequoDesign.CardPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (isRefreshing) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                ) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    Text(applicantText("Checking application status…", "Vérification de la candidature…"))
                }
            } else {
                ApplicantFeedback(errorMessage ?: applicantText("Application status is unavailable.", "L’état de la candidature est indisponible."))
                ApplicantRefresh(isRefreshing = false, checkAccess = false, onRefresh = onRefresh)
            }
        }
    }
}

@Composable
private fun ApplicantContactRequired(busy: Boolean, errorMessage: String?, onRefresh: () -> Unit) {
    ApplicantTitle(applicantText("Rider application", "Candidature livreur"))
    SequoPanel {
        Column(
            Modifier.fillMaxWidth().padding(SequoDesign.CardPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(applicantText("Contact details required", "Coordonnées nécessaires"), style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold)
            Text(applicantText("This account needs a contact SEQUO can use to reach you. Sign in with an account that has an email or phone number.",
                "SEQUO a besoin d’un moyen de vous joindre. Connectez-vous avec un compte qui possède une adresse e-mail ou un numéro de téléphone."),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            ApplicantFeedback(errorMessage)
            ApplicantRefresh(isRefreshing = busy, checkAccess = false, onRefresh = onRefresh)
        }
    }
}

@Composable
internal fun ApplicantTitle(title: String) {
    Text(title, modifier = Modifier.semantics { heading() },
        style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
}

@Composable
internal fun ApplicantFeedback(message: String?) {
    if (!message.isNullOrBlank()) {
        Text(message, Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
    }
}

@Composable
internal fun ApplicantRefresh(isRefreshing: Boolean, checkAccess: Boolean, onRefresh: () -> Unit) {
    SequoActionButton(onClick = onRefresh, enabled = !isRefreshing, modifier = Modifier.fillMaxWidth()) {
        Text(
            when {
                isRefreshing -> applicantText("Checking…", "Vérification…")
                checkAccess -> applicantText("Refresh Rider access", "Actualiser l’accès livreur")
                else -> applicantText("Refresh status", "Actualiser le statut")
            },
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
internal fun applicantText(english: String, french: String): String =
    if (LocalAppLanguage.current == AppLanguage.French) french else english

@Composable
internal fun RiderApplicantVehicle.label(): String = when (this) {
    RiderApplicantVehicle.Moto -> applicantText("Motorcycle", "Moto")
    RiderApplicantVehicle.Bicycle -> applicantText("Bicycle", "Vélo")
    RiderApplicantVehicle.Car -> applicantText("Car", "Voiture")
    RiderApplicantVehicle.Van -> applicantText("Van", "Utilitaire")
}
