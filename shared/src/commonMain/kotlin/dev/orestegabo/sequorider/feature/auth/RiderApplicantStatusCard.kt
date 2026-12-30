package dev.orestegabo.sequorider.feature.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.orestegabo.sequo.design.SequoDesign
import dev.orestegabo.sequo.design.SequoPanel
import dev.orestegabo.sequorider.feature.settings.LocalAppLanguage
import dev.orestegabo.sequorider.model.RiderSection
import dev.orestegabo.sequorider.platform.formatRiderHistoryTime
import dev.orestegabo.sequorider.platform.parseRiderHistoryInstant
import dev.orestegabo.sequorider.ui.chrome.navigationIcon
import dev.orestegabo.sequorider.ui.missions.RiderMissionIcons

@Composable
internal fun RiderApplicantStatusCard(
    status: RiderApplicantProgress,
    isRefreshing: Boolean,
    errorMessage: String?,
    onRefresh: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val stage = status.stage
    val approved = stage == RiderApplicantStage.APPROVED
    val provisioned = stage == RiderApplicantStage.ALREADY_PROVISIONED
    val rejected = stage == RiderApplicantStage.REJECTED
    val checkAccess = approved || provisioned
    val language = LocalAppLanguage.current
    val submissionTime = parseRiderHistoryInstant(status.submittedAt)?.let { formatRiderHistoryTime(it, language) }
    val decisionTime = parseRiderHistoryInstant(status.updatedAt)?.let { formatRiderHistoryTime(it, language) }

    ApplicantTitle(applicantText("Your Rider application", "Votre candidature livreur"))
    SequoPanel {
        Column(
            Modifier.fillMaxWidth().padding(SequoDesign.CardPadding),
            verticalArrangement = Arrangement.spacedBy(13.dp),
        ) {
            val overview = stage.overview()
            Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite }, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(overview.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                    color = if (rejected) colors.error else if (checkAccess) colors.primary else colors.onSurface)
                Text(overview.detail, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            }
            if (!provisioned) {
                HorizontalDivider(color = colors.outlineVariant)
                ApplicantTimelineRow(applicantText("Application sent", "Candidature envoyée"), submissionTime,
                    RiderMissionIcons.Check, colors.primaryContainer, colors.onPrimaryContainer)
                val reviewLabel = when {
                    approved -> applicantText("Application approved", "Candidature approuvée")
                    rejected -> applicantText("Application declined", "Candidature refusée")
                    else -> applicantText("Awaiting review", "En attente d’examen")
                }
                ApplicantTimelineRow(
                    reviewLabel, decisionTime.takeIf { approved || rejected },
                    if (approved) RiderMissionIcons.Check else if (rejected) RiderMissionIcons.CancelCircle else RiderMissionIcons.Clock,
                    if (approved) colors.primaryContainer else if (rejected) colors.errorContainer else colors.tertiaryContainer,
                    if (approved) colors.onPrimaryContainer else if (rejected) colors.onErrorContainer else colors.onTertiaryContainer,
                )
                if (!rejected) {
                    ApplicantTimelineRow(applicantText("Rider workspace", "Espace livreur"),
                        if (approved) applicantText("Check your access", "Vérifiez votre accès") else applicantText("After approval", "Après approbation"),
                        RiderSection.Missions.navigationIcon(), colors.surfaceContainerHigh, colors.onSurfaceVariant)
                }
            }
        }
    }
    ApplicantFeedback(errorMessage)
    ApplicantRefresh(isRefreshing, checkAccess, onRefresh)
}

@Composable
private fun ApplicantTimelineRow(label: String, detail: String?, icon: ImageVector, container: Color, tint: Color) {
    Row(
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(Modifier.size(29.dp), shape = CircleShape, color = container, contentColor = tint) {
            Box(contentAlignment = Alignment.Center) { Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp)) }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(label, style = MaterialTheme.typography.titleSmall)
            detail?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}

private data class ApplicantOverview(val title: String, val detail: String)

@Composable
private fun RiderApplicantStage.overview(): ApplicantOverview = when (this) {
    RiderApplicantStage.PENDING -> ApplicantOverview(
        applicantText("Application received", "Candidature reçue"),
        applicantText("SEQUO will review your application. Check this screen for the decision.",
            "SEQUO va examiner votre candidature. Vous pourrez consulter la décision ici."),
    )
    RiderApplicantStage.APPROVED -> ApplicantOverview(
        applicantText("Application approved", "Candidature approuvée"),
        applicantText("Refresh to check access to your Rider workspace.", "Actualisez pour vérifier l’accès à votre espace livreur."),
    )
    RiderApplicantStage.REJECTED -> ApplicantOverview(
        applicantText("Application declined", "Candidature refusée"),
        applicantText("Contact SEQUO support if you have questions about this decision.",
            "Contactez l’assistance SEQUO si vous avez des questions sur cette décision."),
    )
    RiderApplicantStage.ALREADY_PROVISIONED -> ApplicantOverview(
        applicantText("Rider profile on file", "Profil livreur enregistré"),
        applicantText("Refresh to check access to your Rider workspace.", "Actualisez pour vérifier l’accès à votre espace livreur."),
    )
    RiderApplicantStage.NEW -> ApplicantOverview(applicantText("Rider application", "Candidature livreur"), "")
}
