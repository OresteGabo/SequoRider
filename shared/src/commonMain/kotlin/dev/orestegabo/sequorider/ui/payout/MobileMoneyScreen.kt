package dev.orestegabo.sequorider.ui.payout

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.orestegabo.sequo.design.SequoDesign
import dev.orestegabo.sequorider.ui.components.RiderPanelShape
import dev.orestegabo.sequorider.ui.components.RiderOutlineButton
import dev.orestegabo.sequorider.ui.components.RiderCard
import dev.orestegabo.sequorider.feature.settings.RiderSettingsIcons
import dev.orestegabo.sequorider.feature.settings.RiderText
import dev.orestegabo.sequorider.feature.settings.appText
import dev.orestegabo.sequorider.model.RiderPayoutAccount
import dev.orestegabo.sequorider.model.RiderPayoutAccountProvider
import dev.orestegabo.sequorider.model.RiderPayoutAccountState
import dev.orestegabo.sequorider.model.RiderPayoutAccountStatus
import dev.orestegabo.sequorider.model.RiderSection
import dev.orestegabo.sequorider.platform.parseRiderHistoryInstant
import dev.orestegabo.sequorider.ui.chrome.navigationIcon
import dev.orestegabo.sequorider.ui.chrome.riderChevronBackIcon
import dev.orestegabo.sequorider.ui.components.RiderStatusPill
import dev.orestegabo.sequorider.ui.history.historyDateLabel
import dev.orestegabo.sequorider.ui.history.lomeDay
import dev.orestegabo.sequorider.ui.missions.RiderMissionIcons

@Composable
internal fun MobileMoneyScreen(
    state: RiderPayoutAccountState?,
    loading: Boolean,
    error: String?,
    onRetry: () -> Unit,
    onEdit: () -> Unit,
    onClose: () -> Unit,
    onProfile: (() -> Unit)?,
    onSupport: () -> Unit,
    onEarningsRecords: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Surface(modifier.fillMaxSize(), color = colors.background) {
        Column(Modifier.fillMaxSize()) {
            MobileMoneyHeader(
                title = earningsText("Mobile Money account", "Compte Mobile Money"),
                subtitle = earningsText("Manage your payout number", "Gérez votre numéro de versement"),
                onBack = onClose,
                onSupport = onSupport,
            )
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                    .padding(horizontal = SequoDesign.ScreenGutter, vertical = SequoDesign.SectionGap),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                when {
                    loading -> MobileMoneyLoading()
                    error != null -> MobileMoneyLoadError(error, onRetry)
                    state != null -> {
                        val verified = state.verifiedAccount
                        val change = state.latestRequest?.takeUnless { it.id == verified?.id }
                        if (verified != null) {
                            MobileMoneyAccountCard(
                                verified,
                                title = if (change == null) {
                                    earningsText("Verified account", "Compte vérifié")
                                } else {
                                    earningsText("Last verified account", "Dernier compte vérifié")
                                },
                            )
                        } else if (change == null) {
                            MobileMoneyEmpty(onEdit)
                        }
                        if (change != null) {
                            MobileMoneyAccountCard(
                                change,
                                title = earningsText("Verification request", "Demande de vérification"),
                                onRefresh = onRetry.takeIf { change.status == RiderPayoutAccountStatus.PENDING },
                            )
                        }
                        MobileMoneyAutomaticPayout()
                        if (verified != null || change != null) MobileMoneyReverify(onEdit, change?.status)
                        MobileMoneyNameRule()
                        MobileMoneyEarningsLink(onEarningsRecords)
                    }
                }
            }
            HorizontalDivider(color = colors.outlineVariant)
            Row(
                Modifier.fillMaxWidth().padding(horizontal = SequoDesign.ScreenGutter, vertical = 9.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (onProfile != null) {
                    RiderOutlineButton(onClick = onProfile, modifier = Modifier.weight(1f)) {
                        Text(earningsText("Back to profile", "Retour au profil"), textAlign = TextAlign.Center)
                    }
                }
                RiderOutlineButton(onClick = onClose, modifier = Modifier.weight(1f)) {
                    Text(earningsText("Close", "Fermer"))
                }
            }
        }
    }
}

@Composable
internal fun MobileMoneyHeader(
    title: String,
    subtitle: String?,
    onBack: () -> Unit,
    onSupport: () -> Unit,
    enabled: Boolean = true,
) {
    val colors = MaterialTheme.colorScheme
    Surface(color = colors.surface) {
        Column {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 5.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack, enabled = enabled) {
                    Icon(riderChevronBackIcon, earningsText("Back", "Retour"))
                }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        title,
                        modifier = Modifier.semantics { heading() },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                    )
                    if (subtitle != null) {
                        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant, textAlign = TextAlign.Center)
                    }
                }
                IconButton(onClick = onSupport, enabled = enabled) {
                    Icon(RiderSettingsIcons.Help, earningsText("Mobile Money help", "Aide Mobile Money"))
                }
            }
            HorizontalDivider(color = colors.outlineVariant)
        }
    }
}

@Composable
private fun MobileMoneyLoading() {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 12.dp).semantics { liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircularProgressIndicator(modifier = Modifier.size(19.dp), strokeWidth = 2.dp)
        Text(earningsText("Loading your Mobile Money account…", "Chargement de votre compte Mobile Money…"))
    }
}

@Composable
private fun MobileMoneyLoadError(error: String, onRetry: () -> Unit) {
    RiderCard {
        Column(Modifier.padding(SequoDesign.CardPadding), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(error, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            RiderOutlineButton(onClick = onRetry, modifier = Modifier.fillMaxWidth()) { Text(appText(RiderText.Retry)) }
        }
    }
}

@Composable
private fun MobileMoneyAccountCard(
    account: RiderPayoutAccount,
    title: String,
    onRefresh: (() -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    RiderCard(elevation = if (account.status == RiderPayoutAccountStatus.VERIFIED) 2.dp else 0.dp) {
        Column(
            Modifier.fillMaxWidth().padding(SequoDesign.CardPadding),
            verticalArrangement = Arrangement.spacedBy(11.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MobileMoneyMark()
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        account.provider.mobileMoneyLabel(),
                        modifier = Modifier.semantics { heading() },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(title, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                }
                val status = when (account.status) {
                    RiderPayoutAccountStatus.VERIFIED -> earningsText("Verified", "Vérifié")
                    RiderPayoutAccountStatus.PENDING -> earningsText("In review", "En cours d’examen")
                    RiderPayoutAccountStatus.REJECTED -> earningsText("Declined", "Refusé")
                }
                val accent = when (account.status) {
                    RiderPayoutAccountStatus.VERIFIED -> colors.primary
                    RiderPayoutAccountStatus.PENDING -> colors.tertiary
                    RiderPayoutAccountStatus.REJECTED -> colors.error
                }
                RiderStatusPill(status, accent = accent)
            }
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(account.phoneNumber.displayMobileMoneyNumber(), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(
                    earningsText("Account holder", "Titulaire") + " · " + account.accountHolderName,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                )
            }
            val date = when (account.status) {
                RiderPayoutAccountStatus.VERIFIED, RiderPayoutAccountStatus.REJECTED -> account.reviewedAt
                RiderPayoutAccountStatus.PENDING -> account.submittedAt
            }?.let(::parseRiderHistoryInstant)?.lomeDay()
            val dateLabel = when (account.status) {
                RiderPayoutAccountStatus.VERIFIED -> earningsText("Verified on", "Vérifié le")
                RiderPayoutAccountStatus.PENDING -> earningsText("Submitted on", "Envoyé le")
                RiderPayoutAccountStatus.REJECTED -> earningsText("Declined on", "Refusé le")
            }
            if (date != null) {
                Text("$dateLabel ${historyDateLabel(date)}", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
            if (account.status == RiderPayoutAccountStatus.REJECTED && !account.reason.isNullOrBlank()) {
                Text(account.reason, style = MaterialTheme.typography.bodyMedium, color = colors.error)
            }
            if (onRefresh != null) {
                TextButton(onClick = onRefresh) {
                    Text(earningsText("Check status", "Actualiser le statut"))
                }
            }
        }
    }
}

@Composable
private fun MobileMoneyMark() {
    val colors = MaterialTheme.colorScheme
    Surface(shape = CircleShape, color = colors.primaryContainer, contentColor = colors.onPrimaryContainer) {
        Box(Modifier.size(39.dp), contentAlignment = Alignment.Center) {
            Icon(RiderSection.Payout.navigationIcon(), contentDescription = null, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun MobileMoneyEmpty(onEdit: () -> Unit) {
    RiderCard {
        Column(Modifier.fillMaxWidth().padding(SequoDesign.CardPadding), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            MobileMoneyMark()
            Text(
                earningsText("Add a payout number", "Ajoutez un numéro de versement"),
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(
                earningsText("Submit your own Mobile Money account for Sequo to verify.", "Soumettez votre compte Mobile Money pour que Sequo le vérifie."),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            RiderOutlineButton(onClick = onEdit, modifier = Modifier.fillMaxWidth()) {
                Text(earningsText("Add number", "Ajouter un numéro"))
            }
        }
    }
}

@Composable
private fun MobileMoneyAutomaticPayout() {
    RiderCard {
        Row(
            Modifier.fillMaxWidth().padding(SequoDesign.CardPadding),
            horizontalArrangement = Arrangement.spacedBy(11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(RiderSection.Payout.navigationIcon(), contentDescription = null, modifier = Modifier.size(21.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(earningsText("Automatic payouts", "Versement automatique"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(
                    earningsText("Mobile Money transfers are unavailable.", "Les versements Mobile Money sont indisponibles."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(checked = false, onCheckedChange = null, enabled = false)
        }
    }
}

@Composable
private fun MobileMoneyReverify(onEdit: () -> Unit, requestStatus: RiderPayoutAccountStatus?) {
    RiderCard {
        Column(Modifier.fillMaxWidth().padding(SequoDesign.CardPadding), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Text(
                earningsText("New number, SIM or provider?", "Nouveau numéro, carte SIM ou opérateur ?"),
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                earningsText("Send a new verification request when your Mobile Money account changes.", "Demandez une nouvelle vérification si votre compte Mobile Money change."),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            RiderOutlineButton(onClick = onEdit, modifier = Modifier.fillMaxWidth()) {
                Text(
                    if (requestStatus == RiderPayoutAccountStatus.PENDING) {
                        earningsText("Update request", "Modifier la demande")
                    } else {
                        earningsText("Start a new verification", "Lancer une ré-vérification")
                    },
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
internal fun MobileMoneyNameRule() {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RiderPanelShape,
        color = colors.primaryContainer.copy(alpha = 0.30f),
        border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.16f)),
    ) {
        Row(Modifier.fillMaxWidth().padding(SequoDesign.CardPadding), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            Icon(RiderMissionIcons.AlertCircle, contentDescription = null, modifier = Modifier.size(18.dp), tint = colors.primary)
            Text(
                earningsText(
                    "Use a Mobile Money account in the same name as your ID verified by Sequo.",
                    "Utilisez un compte Mobile Money au même nom que la pièce d’identité vérifiée par Sequo.",
                ),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
private fun MobileMoneyEarningsLink(onClick: () -> Unit) {
    RiderOutlineButton(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Text(earningsText("View earnings records", "Voir les écritures de gains"))
    }
}

internal fun RiderPayoutAccountProvider.mobileMoneyLabel(): String = when (this) {
    RiderPayoutAccountProvider.YAS_TOGO -> "Yas Togo"
    RiderPayoutAccountProvider.MOOV_AFRICA -> "Moov Africa"
}

private fun String.displayMobileMoneyNumber(): String =
    if (startsWith("+228") && length == 12) "+228 " + drop(4).chunked(2).joinToString(" ") else this
