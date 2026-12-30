package dev.orestegabo.sequorider.ui.payout

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.orestegabo.sequorider.ui.components.RiderActionButton
import dev.orestegabo.sequo.design.SequoDesign
import dev.orestegabo.sequorider.ui.components.RiderPanelShape
import dev.orestegabo.sequorider.ui.components.RiderCard
import dev.orestegabo.sequorider.feature.settings.AppLanguage
import dev.orestegabo.sequorider.feature.settings.LocalAppLanguage
import dev.orestegabo.sequorider.feature.settings.RiderSettingsIcons
import dev.orestegabo.sequorider.feature.settings.RiderText
import dev.orestegabo.sequorider.feature.settings.appText
import dev.orestegabo.sequorider.model.PayoutSummary
import dev.orestegabo.sequorider.theme.SequoTheme
import dev.orestegabo.sequorider.ui.components.RiderKeyValueRow
import dev.orestegabo.sequorider.ui.missions.RiderMissionIcons

@Composable
internal fun RiderWithdrawalStatusScreen(
    summary: PayoutSummary?,
    isLoading: Boolean,
    readError: RiderText?,
    onClose: () -> Unit,
    onRefresh: () -> Unit,
    onHome: () -> Unit,
    onHistory: () -> Unit,
    onSupport: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val current = summary.takeUnless { isLoading || readError != null }
    val notIntegrated = current?.transferStatus == "NOT_INTEGRATED"
    val title = when {
        isLoading -> earningsText("Checking withdrawal status", "Vérification du statut")
        notIntegrated -> earningsText("Withdrawals unavailable", "Retraits indisponibles")
        else -> earningsText("Withdrawal status unavailable", "Statut du retrait indisponible")
    }
    val message = when {
        isLoading -> null
        readError != null -> appText(readError)
        notIntegrated -> earningsText(
            "Mobile Money withdrawals aren’t connected to SequoRider yet.",
            "Les retraits Mobile Money ne sont pas encore activés dans SequoRider.",
        )
        else -> earningsText(
            "Withdrawal availability could not be verified. Refresh or contact support.",
            "La disponibilité des retraits n’a pas pu être vérifiée. Actualisez ou contactez l’assistance.",
        )
    }
    val balance = current?.takeIf { it.payable }?.availableCfa?.toLong()
    WithdrawalStatusLayout(
        onClose = onClose,
        onRefresh = onRefresh,
        onHome = onHome,
        onHistory = onHistory.takeUnless { readError == RiderText.PayoutAccessDenied },
        historyLabel = earningsText("View earnings records", "Voir les écritures de gains"),
        modifier = modifier,
        isLoading = isLoading,
    ) {
        WithdrawalStatusHero(
            icon = RiderMissionIcons.AlertCircle,
            title = title,
            description = message,
            loading = isLoading,
        )
        if (balance != null) {
            WithdrawalDetails(
                listOf(appText(RiderText.RecordedRemainingPay) to balance.earningsCfa()),
            )
        }
        if (!isLoading) {
            WithdrawalHelp(
                message = earningsText(
                    "Sequo support can help with questions about your balance or a transfer.",
                    "L’assistance Sequo peut vous aider pour toute question sur votre solde ou un versement.",
                ),
                onSupport = onSupport,
            )
        }
    }
}

@Composable
private fun WithdrawalStatusLayout(
    onClose: () -> Unit,
    onRefresh: () -> Unit,
    onHome: () -> Unit,
    onHistory: (() -> Unit)?,
    historyLabel: String,
    modifier: Modifier = Modifier,
    isLoading: Boolean = false,
    subtitle: String = "Mobile Money",
    content: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(modifier.fillMaxSize(), color = colors.background) {
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onClose) {
                    Icon(RiderSettingsIcons.Close, earningsText("Close withdrawal status", "Fermer le statut du retrait"))
                }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        earningsText("Withdrawal status", "Statut du retrait"),
                        modifier = Modifier.semantics { heading() },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    )
                    Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                }
                IconButton(onClick = onRefresh, enabled = !isLoading) {
                    Icon(RiderSettingsIcons.Refresh, appText(RiderText.Refresh))
                }
            }
            HorizontalDivider(color = colors.outlineVariant)
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                    .padding(horizontal = SequoDesign.ScreenGutter, vertical = SequoDesign.SectionGap),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                content()
            }
            HorizontalDivider(color = colors.outlineVariant)
            Column(
                Modifier.fillMaxWidth().padding(horizontal = SequoDesign.ScreenGutter, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                RiderActionButton(onClick = onHome, modifier = Modifier.fillMaxWidth()) {
                    Text(earningsText("Back to home", "Retour à l’accueil"), textAlign = TextAlign.Center)
                }
                if (onHistory != null) {
                    TextButton(onClick = onHistory) {
                        Text(historyLabel, textAlign = TextAlign.Center)
                    }
                }
            }
        }
    }
}

@Composable
private fun WithdrawalStatusHero(
    icon: ImageVector,
    title: String,
    description: String?,
    badge: String? = null,
    amountCfa: Long? = null,
    confirmed: Boolean = false,
    loading: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val accent = if (confirmed) colors.primary else colors.onSurfaceVariant
    Column(
        Modifier.fillMaxWidth().padding(top = 5.dp, bottom = 4.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Surface(
            shape = CircleShape,
            color = if (confirmed) colors.primaryContainer else colors.surfaceContainerHigh,
            contentColor = accent,
        ) {
            Box(Modifier.size(46.dp), contentAlignment = Alignment.Center) {
                if (loading) {
                    CircularProgressIndicator(modifier = Modifier.size(26.dp), strokeWidth = 2.dp)
                } else {
                    Icon(icon, contentDescription = null, modifier = Modifier.size(29.dp))
                }
            }
        }
        Text(
            title,
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineSmall,
            color = if (confirmed) accent else colors.onSurface,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        if (badge != null) {
            Surface(shape = CircleShape, color = colors.primaryContainer, contentColor = colors.onPrimaryContainer) {
                Row(
                    Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (confirmed) Icon(RiderMissionIcons.Check, contentDescription = null, modifier = Modifier.size(13.dp))
                    Text(badge, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        if (amountCfa != null) {
            Text(amountCfa.earningsCfa(), style = MaterialTheme.typography.headlineLarge, color = accent, fontWeight = FontWeight.Bold)
        }
        if (description != null) {
            Text(
                description,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun WithdrawalDetails(details: List<Pair<String, String>>) {
    RiderCard {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = SequoDesign.CardPadding, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            details.forEach { (label, value) -> RiderKeyValueRow(label, value) }
        }
    }
}

@Composable
private fun WithdrawalHelp(message: String, onSupport: (() -> Unit)? = null) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RiderPanelShape,
        color = colors.primaryContainer.copy(alpha = 0.30f),
        border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.15f)),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(SequoDesign.CardPadding),
            horizontalArrangement = Arrangement.spacedBy(9.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(RiderMissionIcons.AlertCircle, contentDescription = null, modifier = Modifier.size(17.dp), tint = colors.primary)
            Column(Modifier.weight(1f)) {
                Text(message, style = MaterialTheme.typography.bodyMedium, color = colors.onSurface)
                if (onSupport != null) {
                    TextButton(onClick = onSupport) {
                        Text(earningsText("Contact support", "Contacter l’assistance"))
                    }
                }
            }
        }
    }
}

@Composable
private fun ConfirmedWithdrawalTimeline(events: List<Pair<String, String>>) {
    val colors = MaterialTheme.colorScheme
    RiderCard {
        Column(Modifier.fillMaxWidth().padding(horizontal = SequoDesign.CardPadding, vertical = 12.dp)) {
            Text(
                earningsText("Transaction timeline", "Suivi de la transaction").uppercase(),
                modifier = Modifier.padding(bottom = 8.dp).semantics { heading() },
                style = MaterialTheme.typography.labelLarge,
                color = colors.onSurfaceVariant,
            )
            events.forEachIndexed { index, (title, detail) ->
                Row(
                    Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                ) {
                    Box(Modifier.width(22.dp).fillMaxHeight(), contentAlignment = Alignment.TopCenter) {
                        if (index < events.lastIndex) {
                            Box(Modifier.padding(top = 19.dp).width(2.dp).fillMaxHeight().background(colors.primary.copy(alpha = 0.64f)))
                        }
                        Surface(color = colors.primary, contentColor = colors.onPrimary, shape = CircleShape) {
                            Box(Modifier.size(17.dp), contentAlignment = Alignment.Center) {
                                Icon(RiderMissionIcons.Check, contentDescription = null, modifier = Modifier.size(12.dp))
                            }
                        }
                    }
                    Column(Modifier.weight(1f).padding(bottom = if (index < events.lastIndex) 8.dp else 0.dp)) {
                        Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        Text(detail, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Preview(name = "Withdrawal confirmation · FR", widthDp = 390, heightDp = 844, showBackground = true)
@Composable
private fun ConfirmedWithdrawalPreview() {
    CompositionLocalProvider(LocalAppLanguage provides AppLanguage.French) {
        SequoTheme(darkTheme = false) {
            WithdrawalStatusLayout(
                onClose = {},
                onRefresh = {},
                onHome = {},
                onHistory = {},
                historyLabel = "Voir l’historique des retraits",
                subtitle = "Règlement automatique",
            ) {
                WithdrawalStatusHero(
                    icon = RiderMissionIcons.Check,
                    title = "Retrait envoyé",
                    badge = "Transféré avec succès",
                    amountCfa = 12_400L,
                    confirmed = true,
                    description = "Vers votre compte Mobile Money",
                )
                ConfirmedWithdrawalTimeline(
                    events = listOf(
                        "Demande initiée · 11:31" to "Solde vérifié",
                        "Traitement automatique · 11:31" to "Instruction envoyée à l’opérateur",
                        "Envoi confirmé · 11:32" to "Versement confirmé par l’opérateur",
                    ),
                )
                WithdrawalDetails(
                    details = listOf(
                        "Mode de paiement" to "Mobile Money",
                        "Numéro bénéficiaire" to "+228 •• •• •• 56",
                        "Référence opérateur" to "EXEMPLE-94021",
                        "Date et heure" to "Aujourd’hui, 11:32",
                        "Frais de transfert" to "0 CFA",
                        "Référence Sequo" to "SEQ-WD-94021",
                    ),
                )
                WithdrawalHelp("Besoin d’aide ? Indiquez la référence opérateur à l’assistance.")
            }
        }
    }
}
