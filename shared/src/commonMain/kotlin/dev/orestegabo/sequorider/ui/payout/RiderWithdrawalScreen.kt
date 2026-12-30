package dev.orestegabo.sequorider.ui.payout

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.sp
import dev.orestegabo.sequorider.ui.components.RiderActionButton
import dev.orestegabo.sequo.design.SequoDesign
import dev.orestegabo.sequorider.ui.components.RiderOutlineButton
import dev.orestegabo.sequorider.ui.components.RiderCard
import dev.orestegabo.sequorider.feature.settings.RiderSettingsIcons
import dev.orestegabo.sequorider.feature.settings.RiderText
import dev.orestegabo.sequorider.feature.settings.appText
import dev.orestegabo.sequorider.model.PayoutSummary
import dev.orestegabo.sequorider.model.RiderSection
import dev.orestegabo.sequorider.ui.chrome.navigationIcon
import dev.orestegabo.sequorider.ui.chrome.riderChevronBackIcon
import dev.orestegabo.sequorider.ui.missions.RiderMissionIcons

@Composable
internal fun RiderWithdrawalScreen(
    summary: PayoutSummary?,
    isLoading: Boolean,
    readError: RiderText?,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onSupport: () -> Unit,
    onViewStatus: () -> Unit,
    onManageNumber: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val currentSummary = summary.takeUnless { isLoading || readError != null }
    val recordedBalance = currentSummary?.takeIf { it.payable }?.availableCfa?.toLong()
    Surface(modifier.fillMaxSize(), color = colors.background) {
        Column(Modifier.fillMaxSize()) {
            WithdrawalHeader(onBack, onSupport)
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                    .padding(horizontal = SequoDesign.ScreenGutter, vertical = SequoDesign.SectionGap),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                WithdrawalBalance(recordedBalance, isLoading, readError, onRetry)
                WithdrawalReceivingAccount(onManageNumber)
                if (currentSummary?.payable == true) WithdrawalStatus(currentSummary.transferStatus)
            }
            HorizontalDivider(color = colors.outlineVariant)
            Surface(color = colors.surface) {
                RiderActionButton(
                    onClick = onViewStatus,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = SequoDesign.ScreenGutter, vertical = 10.dp),
                ) {
                    Text(earningsText("View withdrawal status", "Voir le statut du retrait"), textAlign = TextAlign.Center)
                }
            }
        }
    }
}

@Composable
private fun WithdrawalHeader(onBack: () -> Unit, onSupport: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(color = colors.surface) {
        Column {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(riderChevronBackIcon, earningsText("Back to earnings", "Retour aux gains"))
                }
                Text(
                    earningsText("Mobile Money withdrawal", "Retrait Mobile Money"),
                    modifier = Modifier.weight(1f).semantics { heading() },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                IconButton(onClick = onSupport) {
                    Icon(RiderSettingsIcons.Help, earningsText("Withdrawal help", "Aide sur les retraits"))
                }
            }
            HorizontalDivider(color = colors.outlineVariant)
        }
    }
}

@Composable
private fun WithdrawalBalance(amount: Long?, isLoading: Boolean, readError: RiderText?, onRetry: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val title = appText(RiderText.RecordedRemainingPay)
    if (amount != null) {
        Column(
            Modifier.fillMaxWidth().padding(vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.labelLarge,
                color = colors.onSurfaceVariant, textAlign = TextAlign.Center)
            Text(amount.earningsCfa(), Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.displaySmall.copy(fontSize = 38.sp, fontWeight = FontWeight.Bold),
                color = colors.primary, textAlign = TextAlign.Center)
        }
        return
    }
    RiderCard {
        Column(Modifier.padding(SequoDesign.CardPadding), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(RiderSection.Payout.navigationIcon(), contentDescription = null, modifier = Modifier.size(21.dp))
                Text(
                    title,
                    modifier = Modifier.semantics { heading() },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            when {
                isLoading -> Row(
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(Modifier.size(18.dp), color = colors.primary, strokeWidth = 2.dp)
                    Text(earningsText("Loading recorded balance…", "Chargement du solde enregistré…"), style = MaterialTheme.typography.bodyMedium)
                }
                readError != null -> {
                    Text(
                        appText(readError),
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    RiderOutlineButton(onClick = onRetry, contentPadding = PaddingValues(horizontal = 14.dp)) {
                        Text(appText(RiderText.Retry))
                    }
                }
                else -> Text(
                    earningsText("No recorded payable balance is available for this account.", "Aucun solde payable enregistré n’est disponible pour ce compte."),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

@Composable
private fun WithdrawalReceivingAccount(onManageNumber: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    RiderCard {
        Row(
            Modifier.fillMaxWidth().padding(SequoDesign.CardPadding),
            horizontalArrangement = Arrangement.spacedBy(11.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Surface(shape = CircleShape, color = colors.primaryContainer, contentColor = colors.onPrimaryContainer) {
                Box(Modifier.size(38.dp), contentAlignment = Alignment.Center) {
                    Icon(RiderMissionIcons.Phone, contentDescription = null, modifier = Modifier.size(19.dp))
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(
                    earningsText("Receiving account", "Compte de réception"),
                    modifier = Modifier.semantics { heading() },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    earningsText(
                        "A verified Mobile Money account is required to receive a withdrawal.",
                        "Un compte Mobile Money vérifié est nécessaire pour recevoir un retrait.",
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                )
                RiderOutlineButton(onClick = onManageNumber, modifier = Modifier.fillMaxWidth()) {
                    Text(earningsText("Manage payout number", "Gérer le numéro de versement"), textAlign = TextAlign.Center)
                }
            }
        }
    }
}

@Composable
private fun WithdrawalStatus(transferStatus: String?) {
    val colors = MaterialTheme.colorScheme
    val message = if (transferStatus == "NOT_INTEGRATED") {
        earningsText(
            "Mobile Money transfers aren’t connected to SequoRider yet.",
            "Le service de versement Mobile Money n’est pas encore activé dans SequoRider.",
        )
    } else {
        earningsText(
            "We couldn’t confirm whether Mobile Money withdrawals are available.",
            "Nous n’avons pas pu vérifier si les retraits Mobile Money sont disponibles.",
        )
    }
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 5.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.spacedBy(9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(RiderMissionIcons.AlertCircle, contentDescription = null, modifier = Modifier.size(19.dp), tint = colors.onSurfaceVariant)
        Text(message, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
    }
}
