package dev.orestegabo.sequorider.ui.payout

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.orestegabo.sequo.design.SequoDesign
import dev.orestegabo.sequorider.feature.settings.RiderText
import dev.orestegabo.sequorider.feature.settings.appText
import dev.orestegabo.sequorider.feature.settings.missionWorkforceText
import dev.orestegabo.sequorider.model.PayoutEntryStatus
import dev.orestegabo.sequorider.model.PayoutHistoryItem
import dev.orestegabo.sequorider.model.PayoutSummary
import dev.orestegabo.sequorider.model.RiderPayWorkforce
import dev.orestegabo.sequorider.model.RiderSection
import dev.orestegabo.sequorider.model.formatCfa
import dev.orestegabo.sequorider.model.riderPayWorkforce
import dev.orestegabo.sequorider.ui.chrome.navigationIcon
import dev.orestegabo.sequorider.ui.components.RiderCard
import dev.orestegabo.sequorider.ui.components.RiderEmptyState
import dev.orestegabo.sequorider.ui.components.RiderIconMark
import dev.orestegabo.sequorider.ui.components.RiderKeyValueRow
import dev.orestegabo.sequorider.ui.components.RiderStatusPill
import dev.orestegabo.sequorider.ui.history.compactHistoryTimestamp

@Composable
fun PayoutScreen(
    summary: PayoutSummary?,
    history: List<PayoutHistoryItem>,
    isLoading: Boolean,
    isOffline: Boolean,
    onRefresh: () -> Unit,
    onRetry: () -> Unit,
    accessDenied: Boolean = false,
    isDemo: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val actual = summary.takeUnless { isLoading || isOffline || accessDenied }
    val payHistory = history.recordedPayEntries()
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = SequoDesign.ScreenGutter, vertical = SequoDesign.SectionGap),
        verticalArrangement = Arrangement.spacedBy(SequoDesign.SectionGap),
    ) {
        item {
            val readStatus = when {
                accessDenied -> RiderText.PayoutAccessDenied
                isLoading -> RiderText.PayoutLoading
                isOffline -> RiderText.PayoutOffline
                actual == null -> RiderText.NotAvailableYet
                else -> null
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        if (isDemo) Text(appText(RiderText.PayoutLocalDemo), style = MaterialTheme.typography.labelLarge)
                        if (readStatus != null) {
                            Text(
                                appText(readStatus),
                                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (isOffline || accessDenied) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    val readFailed = isOffline || accessDenied
                    TextButton(onClick = if (readFailed) onRetry else onRefresh, enabled = !isLoading) {
                        Text(appText(if (readFailed) RiderText.Retry else RiderText.Refresh))
                    }
                }
            }
        }
        if (actual != null) {
            if (!actual.payable) {
                val workforceCopy = if (actual.workforceType.riderPayWorkforce() == RiderPayWorkforce.Salaried) {
                    RiderText.SalaryHandledOutsideSplits
                } else RiderText.WorkforceUnknown
                item { RiderCard { Text(appText(workforceCopy), Modifier.padding(SequoDesign.CardPadding)) } }
            }
            val showAmounts = actual.showsIndependentEarnings(payHistory)
            val underReview = actual.reviewRequiredCfa?.takeIf { it > 0 }
            if (showAmounts || underReview != null) {
                item {
                    RiderCard {
                        Column(
                            Modifier.fillMaxWidth().padding(SequoDesign.CardPadding),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            if (showAmounts) {
                                RecordedEarningsAmount(actual.earnedTotalCfa, historical = !actual.payable)
                                actual.settledMissionCount?.let {
                                    RiderKeyValueRow(appText(RiderText.MissionsWithRecordedPay), it.toString())
                                }
                                RiderKeyValueRow(appText(RiderText.RecordedRemainingPay), actual.availableCfa.formatCfa())
                                RiderKeyValueRow(appText(RiderText.HeldRecordedPay), actual.onHoldCfa.formatCfa())
                            }
                            underReview?.let { amount ->
                                if (showAmounts) HorizontalDivider()
                                RiderKeyValueRow(appText(RiderText.ReviewRequiredAmount), amount.formatCfa())
                            }
                        }
                    }
                }
            }
            val unverified = actual.unverifiedTransferCfa?.takeIf { it > 0 }
            if ((showAmounts && actual.transferStatus != null) || unverified != null) {
                item {
                    RiderCard {
                        Column(Modifier.fillMaxWidth().padding(SequoDesign.CardPadding), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                appText(if (actual.transferStatus == "NOT_INTEGRATED") RiderText.TransferNotIntegrated else RiderText.TransferVerificationUnavailable),
                                style = MaterialTheme.typography.titleSmall,
                            )
                            unverified?.let { RiderKeyValueRow(appText(RiderText.UnverifiedTransfers), it.formatCfa()) }
                        }
                    }
                }
            }
            if (showAmounts || payHistory.isNotEmpty()) {
                item {
                    Text(appText(RiderText.PayoutHistory), modifier = Modifier.semantics { heading() },
                        style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                if (payHistory.isEmpty()) {
                    item {
                        RiderEmptyState(icon = RiderSection.Payout.navigationIcon(), title = appText(RiderText.PayoutHistoryEmpty))
                    }
                } else {
                    items(payHistory, key = { it.id }) { PayoutHistoryCard(it) }
                }
            }
        }
    }
}

@Composable
private fun RecordedEarningsAmount(amount: Int?, historical: Boolean) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Row(
            Modifier.padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RiderIconMark(RiderSection.Payout.navigationIcon(), Modifier.size(42.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(appText(if (historical) RiderText.HistoricalIndependentEarnings else RiderText.RecordedEarnings),
                    style = MaterialTheme.typography.labelLarge)
                Text(
                    amount?.formatCfa() ?: appText(RiderText.NotAvailableYet),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun PayoutHistoryCard(record: PayoutHistoryItem) {
    val reference = payoutReference(record)
    val (amountLabel, amount) = record.ledgerAmount()
    RiderCard {
        Column(Modifier.fillMaxWidth().padding(SequoDesign.CardPadding), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(appText(reference.first), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        reference.second ?: appText(RiderText.NotAvailableYet),
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(amount.formatCfa(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(appText(amountLabel), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            val colors = MaterialTheme.colorScheme
            val accent = when (record.status) {
                PayoutEntryStatus.ON_HOLD, PayoutEntryStatus.REVIEW_REQUIRED, PayoutEntryStatus.PROCESSING, PayoutEntryStatus.PAID -> colors.tertiary
                PayoutEntryStatus.NOT_APPLICABLE, PayoutEntryStatus.CORRECTED -> colors.outline
                PayoutEntryStatus.AVAILABLE -> colors.primary
            }
            RiderStatusPill(appText(record.ledgerStatusLabel()), accent = accent)
            if (record.workforceType.riderPayWorkforce() != RiderPayWorkforce.Unknown) {
                RiderKeyValueRow(appText(RiderText.HistoricalWorkforce), missionWorkforceText(record.workforceType))
            }
            Text(compactHistoryTimestamp(record.createdAt), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

internal fun List<PayoutHistoryItem>.recordedPayEntries(): List<PayoutHistoryItem> =
    filter { it.status != PayoutEntryStatus.NOT_APPLICABLE }

internal fun PayoutSummary.showsIndependentEarnings(history: List<PayoutHistoryItem>): Boolean =
    payable || (earnedTotalCfa ?: 0) > 0 || (settledMissionCount ?: 0) > 0 || availableCfa > 0 || onHoldCfa > 0 ||
        history.any { it.status == PayoutEntryStatus.AVAILABLE || it.status == PayoutEntryStatus.CORRECTED || it.status == PayoutEntryStatus.ON_HOLD }

internal fun PayoutHistoryItem.ledgerAmount(): Pair<RiderText, Int> {
    val impact = recordedPayImpactCfa
    return when {
        status == PayoutEntryStatus.CORRECTED && impact != null -> RiderText.RecordedPayImpact to impact
        status == PayoutEntryStatus.ON_HOLD && impact != null -> RiderText.RecordedBalanceImpact to impact
        status == PayoutEntryStatus.AVAILABLE && impact != null -> RiderText.RecordedAmount to impact
        else -> RiderText.RecordedAmount to amountCfa
    }
}

internal fun PayoutHistoryItem.ledgerStatusLabel(): RiderText = when (status) {
    PayoutEntryStatus.AVAILABLE -> RiderText.LedgerEntryAvailable
    PayoutEntryStatus.ON_HOLD -> if ((recordedPayImpactCfa ?: 0) > 0) RiderText.LedgerHoldReleased else RiderText.LedgerEntryHold
    PayoutEntryStatus.CORRECTED -> RiderText.LedgerEntryCorrection
    PayoutEntryStatus.REVIEW_REQUIRED, PayoutEntryStatus.PAID, PayoutEntryStatus.PROCESSING -> RiderText.LedgerEntryReview
    PayoutEntryStatus.NOT_APPLICABLE -> RiderText.LedgerEntryNotApplicable
}

/** A financial source ID is not necessarily a mission. Missing legacy aliases stay unavailable. */
internal fun payoutReference(record: PayoutHistoryItem): Pair<RiderText, String?> =
    record.missionReference?.takeIf(String::isNotBlank)?.let { RiderText.MissionCode to it }
        ?: (RiderText.SourceReference to record.publicReference?.takeIf(String::isNotBlank))
