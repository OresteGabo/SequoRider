package dev.orestegabo.sequorider.feature.auth

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeContentPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.orestegabo.sequo.design.SequoActionButton
import dev.orestegabo.sequo.design.SequoDesign
import dev.orestegabo.sequo.design.SequoOutlineButton
import dev.orestegabo.sequo.design.SequoPanel
import dev.orestegabo.sequo.design.sequoBrandSymbolPainter
import dev.orestegabo.sequorider.core.application.RiderApplicationReply
import dev.orestegabo.sequorider.core.application.RiderApplicationReviewRequest
import dev.orestegabo.sequorider.core.application.RiderInPersonVisit
import dev.orestegabo.sequorider.core.application.RiderVerificationSite
import dev.orestegabo.sequorider.feature.settings.AppLanguage
import dev.orestegabo.sequorider.feature.settings.LocalAppLanguage
import dev.orestegabo.sequorider.feature.settings.RiderSupportDialog
import dev.orestegabo.sequorider.feature.settings.RiderText
import dev.orestegabo.sequorider.feature.settings.appText
import dev.orestegabo.sequorider.feature.settings.RiderSettingsIcons
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource
import sequorider.shared.generated.resources.Res
import sequorider.shared.generated.resources.rider_application_unavailable

internal enum class RiderApplicantStage { NEW, PENDING, APPROVED, REJECTED, ALREADY_PROVISIONED }

internal enum class RiderApplicantVehicle { Moto, Bicycle, Car, Van }

internal data class RiderApplicantProgress(
    val stage: RiderApplicantStage,
    val contactAvailable: Boolean,
    val submittedAt: String? = null,
    val updatedAt: String? = null,
    val decisionMessage: String? = null,
    val canAccessWorkspace: Boolean = false,
    val vehicleType: String? = null,
    val reviewRequests: List<RiderApplicationReviewRequest> = emptyList(),
    val verificationSites: List<RiderVerificationSite> = emptyList(),
    val inPersonVisit: RiderInPersonVisit? = null,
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
    accountContacts: List<String>,
    status: RiderApplicantProgress?,
    isRefreshing: Boolean,
    isSubmitting: Boolean,
    errorMessage: String?,
    sendingRequestId: String?,
    replyFailure: Pair<String, RiderApplicantReplyProblem>?,
    onSubmit: (RiderApplicantDraft) -> Unit,
    onReply: (String, RiderApplicationReply) -> Unit,
    visitProblem: String?,
    onChangeVerification: (String?) -> Unit,
    onClearVisitProblem: () -> Unit,
    onRefresh: () -> Unit,
    onOpenWorkspace: () -> Unit,
    onSignOut: () -> Unit,
    onLanguageChange: (AppLanguage) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val busy = isRefreshing || isSubmitting
    BoxWithConstraints(
        modifier = modifier.fillMaxSize().background(colors.background).safeContentPadding().imePadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        val viewportHeight = maxHeight
        key(accountKey) {
            val scroll = rememberScrollState()
            val scope = rememberCoroutineScope()
            var supportOpen by remember { mutableStateOf(false) }
            var deferredVerificationId by remember { mutableStateOf<String?>(null) }
            var choosingOffice by remember { mutableStateOf(false) }
            var deferredVisitReference by remember { mutableStateOf<String?>(null) }
            val stage = status?.stage
            val visit = status?.inPersonVisit?.takeIf { stage == RiderApplicantStage.PENDING }
            LaunchedEffect(visit?.reference) {
                if (visit != null) choosingOffice = false
            }
            LaunchedEffect(stage) { scroll.scrollTo(0) }
            val verification = status?.reviewRequests?.firstOrNull {
                it.requiredPhotoKinds.isNotEmpty() && it.respondedAt == null
            }?.takeIf { stage == RiderApplicantStage.PENDING }
            if ((choosingOffice && verification != null) || (visit != null && visit.reference != deferredVisitReference)) {
                RiderInPersonVerificationScreen(
                    sites = status?.verificationSites.orEmpty(),
                    visit = visit,
                    busy = busy,
                    problem = visitProblem ?: errorMessage,
                    onSelectSite = { siteId -> onChangeVerification(siteId) },
                    onUseInApp = {
                        if (visit == null) {
                            choosingOffice = false
                            onClearVisitProblem()
                        } else {
                            deferredVerificationId = null
                            onChangeVerification(null)
                        }
                    },
                    onBack = {
                        choosingOffice = false
                        deferredVisitReference = visit?.reference
                        deferredVerificationId = verification?.id
                        onClearVisitProblem()
                    },
                    onRefresh = onRefresh,
                    modifier = Modifier.widthIn(max = 510.dp).fillMaxSize(),
                )
            } else if (visit == null && verification != null && verification.id != deferredVerificationId) {
                key(verification.id, verification.requiredPhotoKinds) {
                    RiderVerificationScreen(
                        request = verification,
                        vehicleType = status.vehicleType,
                        busy = busy,
                        isSending = sendingRequestId == verification.id,
                        problem = replyFailure?.takeIf { it.first == verification.id }?.second,
                        onBack = { deferredVerificationId = verification.id },
                        onReply = onReply,
                        onChooseOffice = status.verificationSites.takeIf { it.isNotEmpty() }?.let {
                            {
                                onClearVisitProblem()
                                choosingOffice = true
                            }
                        },
                        modifier = Modifier.widthIn(max = 510.dp).fillMaxSize(),
                    )
                }
            } else {
                val statusUnavailable = status == null && errorMessage != null
                Column(
                    modifier = Modifier.widthIn(max = 510.dp).fillMaxWidth().verticalScroll(scroll)
                        .heightIn(min = if (statusUnavailable) viewportHeight else 0.dp)
                        .padding(horizontal = SequoDesign.ScreenGutter, vertical = SequoDesign.SectionGap),
                    verticalArrangement = if (statusUnavailable) Arrangement.SpaceBetween
                        else Arrangement.spacedBy(SequoDesign.SectionGap),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(if (statusUnavailable) 32.dp else SequoDesign.SectionGap)) {
                        ApplicantBrand(onLanguageChange)
                        when {
                            status == null && errorMessage != null -> ApplicantStatusUnavailable(
                                isRefreshing = isRefreshing,
                                errorMessage = errorMessage,
                                onRefresh = onRefresh,
                                onSupport = { supportOpen = true },
                            )
                            status == null -> ApplicantStatusChecking()
                            stage == RiderApplicantStage.NEW && !status.contactAvailable ->
                                ApplicantContactRequired(busy, errorMessage, onRefresh)
                            stage == RiderApplicantStage.NEW -> {
                                RiderApplicantForm(
                                    initialName = initialName,
                                    accountContacts = accountContacts,
                                    busy = busy,
                                    isSubmitting = isSubmitting,
                                    errorMessage = errorMessage,
                                    onSubmit = onSubmit,
                                    onStepChanged = { scope.launch { scroll.scrollTo(0) } },
                                )
                                if (errorMessage != null && !isSubmitting) {
                                    ApplicantRefresh(isRefreshing, checkAccess = false, onRefresh)
                                }
                            }
                            else -> RiderApplicantStatusCard(
                                status = status,
                                isRefreshing = isRefreshing,
                                busy = busy,
                                errorMessage = errorMessage,
                                sendingRequestId = sendingRequestId,
                                replyFailure = replyFailure,
                                onReply = onReply,
                                onRefresh = onRefresh,
                                onOpenWorkspace = onOpenWorkspace,
                                onOpenVerification = verification?.takeIf { visit == null }?.let {
                                    { deferredVerificationId = null }
                                },
                                onOpenVisit = visit?.let { { deferredVisitReference = null } },
                            )
                        }
                    }
                    Column(
                        Modifier.fillMaxWidth().padding(top = if (statusUnavailable) 24.dp else 0.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        if (!statusUnavailable && (stage == RiderApplicantStage.REJECTED || errorMessage != null || replyFailure != null)) {
                            TextButton(onClick = { supportOpen = true }) { Text(appText(RiderText.Support)) }
                        }
                        TextButton(
                            onClick = onSignOut,
                            enabled = !isSubmitting,
                            colors = ButtonDefaults.textButtonColors(contentColor = colors.onSurfaceVariant),
                        ) {
                            if (statusUnavailable) {
                                Icon(RiderSettingsIcons.Exit, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                            Text(appText(RiderText.SignOut), Modifier.padding(start = if (statusUnavailable) 8.dp else 0.dp))
                        }
                    }
                }

                if (supportOpen) RiderSupportDialog(onClose = { supportOpen = false })
            }
        }
    }
}

@Composable
private fun ApplicantBrand(onLanguageChange: (AppLanguage) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(sequoBrandSymbolPainter(), contentDescription = null, modifier = Modifier.size(36.dp))
        Text(
            appText(RiderText.AppName),
            modifier = Modifier.weight(1f),
            color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )
        RiderLanguageSwitch(LocalAppLanguage.current, onLanguageChange)
    }
}

@Composable
private fun ApplicantStatusChecking() {
    val colors = MaterialTheme.colorScheme
    ApplicantPanel(
        alignment = Alignment.CenterHorizontally,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Box(
            Modifier.size(56.dp).background(colors.surfaceContainerHigh, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
        }
        ApplicantTitle(
            applicantText("Checking your application", "Vérification de votre candidature"),
            textAlign = TextAlign.Center,
        )
        Text(
            applicantText("We’re checking whether you already have an application.", "Nous vérifions si vous avez déjà une candidature."),
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            color = colors.onSurfaceVariant,
        )
    }
}

@Composable
private fun ApplicantStatusUnavailable(
    isRefreshing: Boolean,
    errorMessage: String,
    onRefresh: () -> Unit,
    onSupport: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    SequoPanel(Modifier.shadow(4.dp, SequoDesign.CardShape, spotColor = colors.onSurface.copy(alpha = 0.18f))) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Image(
                painterResource(Res.drawable.rider_application_unavailable),
                contentDescription = null,
                modifier = Modifier.widthIn(max = 158.dp).fillMaxWidth().aspectRatio(1f),
            )
            Column(
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ApplicantTitle(
                    applicantText("Application status unavailable", "Statut de la candidature indisponible"),
                    textAlign = TextAlign.Center,
                )
                Text(
                    errorMessage,
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                    color = colors.onSurfaceVariant,
                )
            }
            Column(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SequoActionButton(onClick = onRefresh, enabled = !isRefreshing, modifier = Modifier.fillMaxWidth()) {
                    if (isRefreshing) {
                        CircularProgressIndicator(Modifier.size(18.dp), color = colors.onSurfaceVariant, strokeWidth = 2.dp)
                    } else {
                        Icon(RiderSettingsIcons.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Text(
                        if (isRefreshing) applicantText("Checking…", "Vérification…") else applicantText("Try again", "Réessayer"),
                        Modifier.padding(start = 8.dp),
                    )
                }
                SequoOutlineButton(onClick = onSupport, modifier = Modifier.fillMaxWidth()) {
                    Icon(RiderSettingsIcons.Support, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(applicantText("Contact support", "Contacter l’assistance"), Modifier.padding(start = 8.dp))
                }
            }
        }
    }
}

@Composable
private fun ApplicantContactRequired(busy: Boolean, errorMessage: String?, onRefresh: () -> Unit) {
    ApplicantPanel {
        ApplicantTitle(applicantText("Account contact required", "Coordonnées nécessaires"))
        Text(
            applicantText(
                "Sign in with an account that has an email or phone number so Sequo can reach you about your application.",
                "Connectez-vous avec un compte qui possède une adresse e-mail ou un numéro de téléphone pour que Sequo puisse vous joindre.",
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        ApplicantFeedback(errorMessage)
        ApplicantRefresh(isRefreshing = busy, checkAccess = false, onRefresh = onRefresh)
    }
}

@Composable
internal fun ApplicantPanel(
    modifier: Modifier = Modifier,
    alignment: Alignment.Horizontal = Alignment.Start,
    content: @Composable ColumnScope.() -> Unit,
) {
    SequoPanel(modifier) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(SequoDesign.CardPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = alignment,
            content = content,
        )
    }
}

@Composable
internal fun ApplicantTitle(title: String, textAlign: TextAlign = TextAlign.Start) {
    Text(
        title,
        modifier = Modifier.semantics { heading() },
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
        textAlign = textAlign,
    )
}

@Composable
internal fun ApplicantFeedback(message: String?) {
    if (!message.isNullOrBlank()) {
        Text(
            message,
            Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
        )
    }
}

@Composable
internal fun ApplicantRefresh(
    isRefreshing: Boolean,
    checkAccess: Boolean,
    onRefresh: () -> Unit,
    enabled: Boolean = !isRefreshing,
) {
    SequoOutlineButton(onClick = onRefresh, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
        if (isRefreshing) {
            CircularProgressIndicator(Modifier.padding(end = 8.dp).size(16.dp), strokeWidth = 2.dp)
        }
        Text(
            when {
                isRefreshing -> applicantText("Checking…", "Vérification…")
                checkAccess -> applicantText("Check Rider access", "Vérifier l’accès livreur")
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
