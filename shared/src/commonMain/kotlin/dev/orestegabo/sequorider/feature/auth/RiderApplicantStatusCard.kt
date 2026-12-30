package dev.orestegabo.sequorider.feature.auth

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.orestegabo.sequorider.ui.components.RiderActionButton
import dev.orestegabo.sequorider.core.application.RiderApplicationReply
import dev.orestegabo.sequorider.feature.settings.LocalAppLanguage
import dev.orestegabo.sequorider.model.RiderSection
import dev.orestegabo.sequorider.platform.formatRiderHistoryTime
import dev.orestegabo.sequorider.platform.parseRiderHistoryInstant
import dev.orestegabo.sequorider.ui.chrome.navigationIcon
import dev.orestegabo.sequorider.ui.missions.RiderMissionIcons
import org.jetbrains.compose.resources.painterResource
import sequorider.shared.generated.resources.Res
import sequorider.shared.generated.resources.rider_application_waiting_sticker

@Composable
internal fun RiderApplicantStatusCard(
    status: RiderApplicantProgress,
    isRefreshing: Boolean,
    busy: Boolean,
    errorMessage: String?,
    sendingRequestId: String?,
    replyFailure: Pair<String, RiderApplicantReplyProblem>?,
    onReply: (String, RiderApplicationReply) -> Unit,
    onRefresh: () -> Unit,
    onOpenWorkspace: () -> Unit,
    onOpenVerification: (() -> Unit)? = null,
    onOpenVisit: (() -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val stage = status.stage
    val pending = stage == RiderApplicantStage.PENDING
    val approved = stage == RiderApplicantStage.APPROVED
    val provisioned = stage == RiderApplicantStage.ALREADY_PROVISIONED
    val rejected = stage == RiderApplicantStage.REJECTED
    val checkAccess = approved || provisioned
    val visit = status.inPersonVisit
    val reviewRequests = status.reviewRequests.filter {
        visit == null || it.requiredPhotoKinds.isEmpty()
    }
    val actionRequired = pending && reviewRequests.any { it.respondedAt == null }
    val waitingForVisit = pending && onOpenVisit != null && visit?.verifiedAt == null
    val officeUnavailable = waitingForVisit && visit?.siteAvailable == false
    val language = LocalAppLanguage.current
    val submissionTime = parseRiderHistoryInstant(status.submittedAt)?.let { formatRiderHistoryTime(it, language) }
    val decisionTime = parseRiderHistoryInstant(status.updatedAt)?.let { formatRiderHistoryTime(it, language) }
    val overview = stage.overview()
    val decisionIcon = if (rejected) RiderMissionIcons.CancelCircle else RiderMissionIcons.Check

    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp).semantics { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(9.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (pending) {
            Box(contentAlignment = Alignment.Center) {
                Box(Modifier.size(112.dp).background(colors.primaryContainer.copy(alpha = 0.38f), CircleShape))
                Image(
                    painter = painterResource(Res.drawable.rider_application_waiting_sticker),
                    contentDescription = null,
                    modifier = Modifier.widthIn(max = 144.dp).fillMaxWidth().aspectRatio(1.09f),
                    contentScale = ContentScale.Fit,
                )
            }
            Surface(shape = CircleShape, color = colors.tertiaryContainer, contentColor = colors.onTertiaryContainer) {
                Row(
                    Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(RiderMissionIcons.Clock, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text(
                        if (waitingForVisit) applicantText("In-person verification", "Vérification en agence")
                        else if (onOpenVerification != null) applicantText("Verification needed", "Vérification requise")
                        else if (actionRequired) applicantText("Reply needed", "Réponse attendue")
                        else applicantText("In review", "En cours d’examen"),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        } else {
            Box(
                Modifier.size(62.dp).background(if (rejected) colors.errorContainer else colors.primaryContainer, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    decisionIcon,
                    contentDescription = null,
                    modifier = Modifier.size(30.dp),
                    tint = if (rejected) colors.onErrorContainer else colors.onPrimaryContainer,
                )
            }
        }
        ApplicantTitle(
            when {
                waitingForVisit -> applicantText("Verify your profile in person", "Vérifiez votre profil en agence")
                onOpenVerification != null -> applicantText("Complete profile verification", "Complétez la vérification du profil")
                else -> overview.title
            },
            textAlign = TextAlign.Center,
        )
        Text(
            if (officeUnavailable) applicantText(
                "Choose another office or complete verification in the app.",
                "Choisissez une autre agence ou terminez la vérification dans l’application.",
            ) else if (waitingForVisit) applicantText(
                "Bring the required originals and show your visit code to Sequo staff.",
                "Apportez les originaux demandés et présentez votre code à l’équipe Sequo.",
            ) else if (onOpenVerification != null) applicantText(
                "Complete verification so Sequo can review your application.",
                "Terminez la vérification pour que Sequo puisse examiner votre dossier.",
            ) else if (actionRequired) applicantText(
                "Read the request from Sequo below and send your reply.",
                "Consultez la demande de Sequo ci-dessous et envoyez votre réponse.",
            ) else if (status.canAccessWorkspace) applicantText(
                "Your Rider workspace is ready.", "Votre espace livreur est prêt.",
            ) else overview.detail,
            style = if (pending) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }

    status.decisionMessage?.takeIf(String::isNotBlank)?.let { message ->
        ApplicantPanel {
            Text(applicantText("Message from Sequo", "Message de Sequo"), style = MaterialTheme.typography.titleMedium)
            Text(message, style = MaterialTheme.typography.bodyMedium)
        }
    }
    ApplicantFeedback(errorMessage)
    if (onOpenVerification != null) {
        RiderActionButton(onClick = onOpenVerification, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
            Text(applicantText("Continue verification", "Continuer la vérification"))
        }
    }
    if (onOpenVisit != null) {
        RiderActionButton(onClick = onOpenVisit, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
            Text(applicantText("View in-person verification", "Voir la vérification en agence"))
        }
    }
    if (status.canAccessWorkspace) {
        RiderActionButton(onClick = onOpenWorkspace, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
            Text(if (isRefreshing) applicantText("Checking…", "Vérification…") else applicantText("Open Rider workspace", "Ouvrir l’espace livreur"))
        }
    } else {
        ApplicantRefresh(isRefreshing, checkAccess, onRefresh, enabled = !busy)
    }
    val remainingRequests = if (pending) reviewRequests.filterNot { it.hasVerificationPhotoReceipt } else reviewRequests
    RiderApplicantReviewCards(remainingRequests, pending, busy, sendingRequestId, replyFailure, onReply)
    if (pending) RiderVerificationReceipt(reviewRequests = reviewRequests)
    if (!provisioned) {
        val reviewLabel = when {
            approved -> applicantText("Application approved", "Candidature approuvée")
            rejected -> applicantText("Application declined", "Candidature refusée")
            officeUnavailable -> applicantText("Office unavailable", "Agence indisponible")
            waitingForVisit -> applicantText("Waiting for your visit", "En attente de votre visite")
            onOpenVerification != null -> applicantText("Waiting for verification", "En attente de la vérification")
            actionRequired -> applicantText("Waiting for your reply", "En attente de votre réponse")
            else -> applicantText("Awaiting review", "En attente d’examen")
        }
        ApplicantPanel {
            Text(
                applicantText("Application progress", "Suivi de la candidature"),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            HorizontalDivider(color = colors.outlineVariant)
            Column {
                ApplicantTimelineRow(
                    label = applicantText("Application sent", "Candidature envoyée"),
                    detail = submissionTime,
                    icon = RiderMissionIcons.Check,
                    container = colors.primaryContainer,
                    tint = colors.onPrimaryContainer,
                    hasPrevious = false,
                    hasNext = true,
                )
                ApplicantTimelineRow(
                    label = reviewLabel,
                    detail = decisionTime.takeIf { approved || rejected },
                    icon = if (pending) RiderMissionIcons.Clock else decisionIcon,
                    container = when {
                        approved -> colors.primaryContainer
                        rejected -> colors.errorContainer
                        else -> colors.tertiaryContainer
                    },
                    tint = when {
                        approved -> colors.onPrimaryContainer
                        rejected -> colors.onErrorContainer
                        else -> colors.onTertiaryContainer
                    },
                    hasPrevious = true,
                    hasNext = !rejected,
                )
                if (!rejected) {
                    ApplicantTimelineRow(
                        label = applicantText("Rider workspace", "Espace livreur"),
                        detail = if (approved) applicantText("Check your access", "Vérifiez votre accès")
                        else applicantText("After approval", "Après approbation"),
                        icon = RiderSection.Missions.navigationIcon(),
                        container = colors.surfaceContainerLow,
                        tint = colors.onSurfaceVariant,
                        hasPrevious = true,
                        hasNext = false,
                        waiting = pending,
                    )
                }
            }
        }
    }
}

@Composable
private fun ApplicantTimelineRow(
    label: String,
    detail: String?,
    icon: ImageVector,
    container: Color,
    tint: Color,
    hasPrevious: Boolean,
    hasNext: Boolean,
    waiting: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val markerSize = 30.dp
    val verticalPadding = 5.dp
    Row(
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}
            .drawBehind {
                val center = Offset(markerSize.toPx() / 2f, verticalPadding.toPx() + markerSize.toPx() / 2f)
                if (hasPrevious) drawLine(colors.outlineVariant, Offset(center.x, 0f), center, 1.dp.toPx())
                if (hasNext) drawLine(colors.outlineVariant, center, Offset(center.x, size.height), 1.dp.toPx())
            }
            .padding(vertical = verticalPadding),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Surface(Modifier.size(markerSize), shape = CircleShape, color = container, contentColor = tint) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
            }
        }
        Column(
            Modifier.weight(1f).align(Alignment.CenterVertically),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                label,
                style = MaterialTheme.typography.titleSmall,
                color = if (waiting) colors.onSurfaceVariant else colors.onSurface,
            )
            detail?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant) }
        }
    }
}

private data class ApplicantOverview(val title: String, val detail: String)

@Composable
private fun RiderApplicantStage.overview(): ApplicantOverview = when (this) {
    RiderApplicantStage.PENDING -> ApplicantOverview(
        applicantText("Application received", "Candidature reçue"),
        applicantText(
            "The Sequo team will review your details and contact you if they need more information. You can check the decision here.",
            "L’équipe Sequo va examiner votre dossier et vous contactera si elle a besoin de précisions. Vous pourrez consulter la décision ici.",
        ),
    )
    RiderApplicantStage.APPROVED -> ApplicantOverview(
        applicantText("Application approved", "Candidature approuvée"),
        applicantText(
            "Check your Rider access. You may need to sign in again with Google.",
            "Vérifiez votre accès. Vous devrez peut-être vous reconnecter avec Google.",
        ),
    )
    RiderApplicantStage.REJECTED -> ApplicantOverview(
        applicantText("Application declined", "Candidature refusée"),
        applicantText(
            "Contact Sequo support if you have questions about this decision.",
            "Contactez l’assistance Sequo si vous avez des questions sur cette décision.",
        ),
    )
    RiderApplicantStage.ALREADY_PROVISIONED -> ApplicantOverview(
        applicantText("Rider profile on file", "Profil livreur enregistré"),
        applicantText("Check access to your Rider workspace.", "Vérifiez l’accès à votre espace livreur."),
    )
    RiderApplicantStage.NEW -> ApplicantOverview(applicantText("Rider application", "Candidature livreur"), "")
}
