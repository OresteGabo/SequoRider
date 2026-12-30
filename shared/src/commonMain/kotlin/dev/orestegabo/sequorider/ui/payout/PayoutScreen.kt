package dev.orestegabo.sequorider.ui.payout

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
import dev.orestegabo.sequorider.feature.settings.missionRouteText
import dev.orestegabo.sequorider.feature.settings.missionWorkforceText
import dev.orestegabo.sequorider.model.PayoutEntryStatus
import dev.orestegabo.sequorider.model.PayoutHistoryItem
import dev.orestegabo.sequorider.model.PayoutSummary
import dev.orestegabo.sequorider.model.RiderMission
import dev.orestegabo.sequorider.model.RiderPayWorkforce
import dev.orestegabo.sequorider.model.RiderSection
import dev.orestegabo.sequorider.model.riderPayWorkforce
import dev.orestegabo.sequorider.platform.parseRiderHistoryInstant
import dev.orestegabo.sequorider.ui.chrome.RiderUnderlinedTabs
import dev.orestegabo.sequorider.ui.chrome.navigationIcon
import dev.orestegabo.sequorider.ui.components.RiderEmptyState
import dev.orestegabo.sequorider.ui.components.RiderKeyValueRow
import dev.orestegabo.sequorider.ui.components.RiderStatusPill
import dev.orestegabo.sequorider.ui.history.RiderHistoryEntry
import dev.orestegabo.sequorider.ui.history.compactHistoryTimestamp
import dev.orestegabo.sequorider.ui.history.historyDateLabel
import dev.orestegabo.sequorider.ui.history.historyEntries
import dev.orestegabo.sequorider.ui.history.lomeDay
import dev.orestegabo.sequorider.ui.missions.RiderMissionIcons
import kotlin.time.Clock
import kotlin.time.Instant

private enum class EarningsSheet { Balance, Ledger }

@OptIn(ExperimentalMaterial3Api::class)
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
    missions: List<RiderMission> = emptyList(),
    missionListKnown: Boolean = false,
    availabilityWriteFailed: Boolean = false,
    now: Instant = Clock.System.now(),
    readFailed: Boolean = false,
    onOpenWithdrawal: (() -> Unit)? = null,
) {
    var period by remember { mutableStateOf(RiderEarningsPeriod.Today) }
    var sheet by remember { mutableStateOf<EarningsSheet?>(null) }
    val actual = summary.takeUnless { isLoading || isOffline || readFailed || accessDenied }
    val retry = if (isOffline || readFailed || accessDenied) onRetry else onRefresh
    val readStatus = when {
        accessDenied -> RiderText.PayoutAccessDenied
        isLoading -> RiderText.PayoutLoading
        isOffline -> RiderText.PayoutNoConnection
        readFailed -> RiderText.PayoutOffline
        actual == null -> RiderText.NotAvailableYet
        else -> null
    }
    val records = remember(actual != null, history) {
        if (actual == null) emptyList() else history.recordedPayEntries().distinctBy { it.id }
            .sortedByDescending { parseRiderHistoryInstant(it.createdAt) }
    }
    val amountsVisible = actual?.showsIndependentEarnings(records) == true
    val groups = remember(period, records, missions, missionListKnown, now) {
        riderEarningsPeriod(period, records, missions, missionListKnown, now)
    }
    val missionsById = remember(missions, missionListKnown) {
        if (missionListKnown) missions.historyEntries().associateBy { it.id } else emptyMap()
    }
    LaunchedEffect(actual == null) {
        if (actual == null) sheet = null
    }

    Column(modifier) {
        RiderUnderlinedTabs(
            labels = RiderEarningsPeriod.entries.map { it.label() },
            selectedIndex = period.ordinal,
            onTabSelected = { period = RiderEarningsPeriod.entries[it] },
        )
        PullToRefreshBox(isRefreshing = isLoading, onRefresh = retry, modifier = Modifier.weight(1f)) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = SequoDesign.ScreenGutter, vertical = SequoDesign.SectionGap),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (readStatus != null || isDemo || availabilityWriteFailed) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (isDemo) {
                                Text(appText(RiderText.PayoutLocalDemo), style = MaterialTheme.typography.labelLarge)
                            }
                            if (readStatus != null) {
                                Text(
                                    appText(readStatus),
                                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (readFailed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (!isLoading) {
                                    TextButton(onClick = retry) {
                                        Text(appText(if (readFailed) RiderText.Retry else RiderText.Refresh))
                                    }
                                }
                            }
                            if (availabilityWriteFailed) {
                                Text(
                                    appText(RiderText.HomeAvailabilityError),
                                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }
                }
                if (actual != null) {
                    item {
                        EarningsRecap(
                            period = period,
                            data = groups,
                            amountsVisible = amountsVisible,
                            historical = !actual.payable,
                        )
                    }
                    if (!actual.payable) {
                        item {
                            val message = if (actual.workforceType.riderPayWorkforce() == RiderPayWorkforce.Salaried) {
                                RiderText.SalaryHandledOutsideSplits
                            } else RiderText.WorkforceUnknown
                            Text(
                                appText(message),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (amountsVisible || (actual.reviewRequiredCfa ?: 0) > 0 || (actual.unverifiedTransferCfa ?: 0) > 0) {
                        item {
                            EarningsBalance(
                                summary = actual,
                                amountsVisible = amountsVisible,
                                onDetails = { sheet = EarningsSheet.Balance },
                                onWithdrawal = onOpenWithdrawal.takeIf { actual.payable && !isDemo },
                            )
                        }
                    }
                    if (amountsVisible || records.isNotEmpty()) {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    earningsText("Earnings details", "Détail des gains"),
                                    modifier = Modifier.weight(1f).semantics { heading() },
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                )
                                if (records.isNotEmpty()) {
                                    TextButton(onClick = { sheet = EarningsSheet.Ledger }) {
                                        Text(earningsText("All records", "Tout voir"))
                                    }
                                }
                                IconButton(onClick = onRefresh) {
                                    Icon(RiderSettingsIcons.Refresh, contentDescription = appText(RiderText.Refresh))
                                }
                            }
                        }
                        if (groups.entries.isEmpty()) {
                            item {
                                RiderEmptyState(
                                    icon = RiderSection.Payout.navigationIcon(),
                                    title = earningsText("No entries for this period", "Aucune écriture pour cette période"),
                                )
                            }
                        }
                        val days = groups.entries.groupBy { parseRiderHistoryInstant(it.createdAt)?.lomeDay() }
                        days.forEach { (day, rows) ->
                            item(key = "earnings-day-${day.orEmpty()}") {
                                val label = when (day) {
                                    now.lomeDay() -> earningsText("Today", "Aujourd’hui")
                                    null -> appText(RiderText.HistoryTimeUnavailable)
                                    else -> historyDateLabel(day)
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                    Text(
                                        "$label (${rows.size})",
                                        modifier = Modifier.semantics { heading() },
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        style = MaterialTheme.typography.titleSmall,
                                    )
                                    RiderCard {
                                        Column {
                                            rows.forEachIndexed { index, record ->
                                                if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                                EarningsLedgerRow(record, missionsById[record.missionId])
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (actual != null) {
        when (sheet) {
            EarningsSheet.Balance -> BalanceDetails(actual, amountsVisible, isDemo) { sheet = null }
            EarningsSheet.Ledger -> RiderEarningsLedger(records, missionsById, onDismiss = { sheet = null })
            null -> Unit
        }
    }
}

@Composable
private fun EarningsRecap(
    period: RiderEarningsPeriod,
    data: RiderEarningsPeriodData,
    amountsVisible: Boolean,
    historical: Boolean,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RiderPanelShape,
        color = lerp(colors.surfaceContainerLow, colors.tertiaryContainer, 0.13f),
    ) {
        Column(Modifier.fillMaxWidth().padding(SequoDesign.CardPadding), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            val label = when (period) {
                RiderEarningsPeriod.Today -> earningsText("Today’s earnings", "Gains du jour")
                RiderEarningsPeriod.Week -> earningsText("This week’s earnings", "Gains de la semaine")
                RiderEarningsPeriod.Month -> earningsText("This month’s earnings", "Gains du mois")
            }
            Text(
                label.uppercase(),
                modifier = Modifier.semantics { heading() },
                color = colors.onSurfaceVariant,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                data.earningsCfa.takeIf { amountsVisible }?.earningsCfa() ?: "—",
                color = colors.primary,
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
            )
            if (amountsVisible && historical) {
                Text(
                    appText(RiderText.HistoricalIndependentEarnings),
                    color = colors.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            if (amountsVisible) data.dayDeltaCfa?.let { EarningsChange(it) }
            HorizontalDivider(modifier = Modifier.padding(vertical = 3.dp), color = colors.outlineVariant)
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    data.completedTrips?.toString() ?: "—",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    earningsText("Completed trips", "Courses terminées"),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun EarningsChange(delta: Long) {
    val colors = MaterialTheme.colorScheme
    val (container, content) = when {
        delta > 0 -> colors.primaryContainer to colors.onPrimaryContainer
        delta < 0 -> colors.tertiaryContainer to colors.onTertiaryContainer
        else -> colors.surfaceContainerHigh to colors.onSurfaceVariant
    }
    Row(
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(shape = CircleShape, color = container, contentColor = content) {
            Text(
                delta.earningsCfa(signed = true),
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Text(
            earningsText("vs yesterday", "par rapport à hier"),
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
        )
    }
}

@Composable
private fun EarningsBalance(
    summary: PayoutSummary,
    amountsVisible: Boolean,
    onDetails: () -> Unit,
    onWithdrawal: (() -> Unit)?,
) {
    val colors = MaterialTheme.colorScheme
    RiderCard {
        Column(Modifier.fillMaxWidth().padding(SequoDesign.CardPadding), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                appText(RiderText.RecordedRemainingPay).uppercase(),
                modifier = Modifier.semantics { heading() },
                color = colors.onSurfaceVariant,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                summary.availableCfa.takeIf { amountsVisible }?.toLong()?.earningsCfa() ?: "—",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
            )
            val detailsLabel = earningsText("Balance details", "Détail du solde")
            val primaryLabel = if (onWithdrawal == null) detailsLabel
            else earningsText("Mobile Money withdrawals", "Retraits Mobile Money")
            RiderActionButton(onClick = onWithdrawal ?: onDetails, modifier = Modifier.fillMaxWidth()) {
                Icon(RiderSection.Payout.navigationIcon(), contentDescription = null, modifier = Modifier.padding(end = 7.dp).size(19.dp))
                Text(primaryLabel, textAlign = TextAlign.Center)
            }
            if (onWithdrawal != null) {
                TextButton(onClick = onDetails, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text(detailsLabel) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BalanceDetails(
    summary: PayoutSummary,
    amountsVisible: Boolean,
    isDemo: Boolean,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(
                start = SequoDesign.ScreenGutter, end = SequoDesign.ScreenGutter, bottom = 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            EarningsSheetHeader(earningsText("Balance details", "Détail du solde"), onDismiss)
            if (amountsVisible) {
                RiderKeyValueRow(
                    appText(if (summary.payable) RiderText.RecordedEarnings else RiderText.HistoricalIndependentEarnings),
                    summary.earnedTotalCfa?.toLong()?.earningsCfa() ?: appText(RiderText.NotAvailableYet),
                )
                summary.settledMissionCount?.let {
                    RiderKeyValueRow(appText(RiderText.MissionsWithRecordedPay), it.toString())
                }
                RiderKeyValueRow(appText(RiderText.RecordedRemainingPay), summary.availableCfa.toLong().earningsCfa())
                RiderKeyValueRow(appText(RiderText.HeldRecordedPay), summary.onHoldCfa.toLong().earningsCfa())
            }
            summary.reviewRequiredCfa?.takeIf { it > 0 }?.let {
                RiderKeyValueRow(appText(RiderText.ReviewRequiredAmount), it.toLong().earningsCfa())
            }
            summary.unverifiedTransferCfa?.takeIf { it > 0 }?.let {
                RiderKeyValueRow(appText(RiderText.UnverifiedTransfers), it.toLong().earningsCfa())
            }
            val transferMessage = when {
                isDemo -> RiderText.PayoutLocalDemo
                summary.transferStatus == "NOT_INTEGRATED" -> RiderText.TransferNotIntegrated
                else -> RiderText.TransferVerificationUnavailable
            }
            Text(
                appText(transferMessage),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RiderEarningsLedger(
    records: List<PayoutHistoryItem>,
    missionsById: Map<String, RiderHistoryEntry> = emptyMap(),
    onDismiss: () -> Unit,
    isLoading: Boolean = false,
    readError: RiderText? = null,
    onRetry: (() -> Unit)? = null,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth().fillMaxHeight(0.82f),
            contentPadding = PaddingValues(start = SequoDesign.ScreenGutter, end = SequoDesign.ScreenGutter, bottom = 20.dp),
        ) {
            item { EarningsSheetHeader(earningsText("All ledger records", "Toutes les écritures"), onDismiss) }
            if (isLoading || readError != null) {
                item {
                    Text(
                        appText(readError ?: RiderText.PayoutLoading),
                        modifier = Modifier.padding(vertical = 8.dp).semantics { liveRegion = LiveRegionMode.Polite },
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    if (onRetry != null && readError != null) {
                        TextButton(onClick = onRetry) { Text(appText(RiderText.Retry)) }
                    }
                }
            } else if (records.isEmpty()) {
                item {
                    RiderEmptyState(
                        icon = RiderSection.Payout.navigationIcon(),
                        title = earningsText("No earnings records yet", "Aucune écriture de gains"),
                    )
                }
            }
            itemsIndexed(records, key = { _, record -> record.id }) { index, record ->
                if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                EarningsLedgerRow(record, missionsById[record.missionId], fullDate = true)
            }
        }
    }
}

@Composable
private fun EarningsSheetHeader(title: String, onClose: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            title,
            modifier = Modifier.weight(1f).semantics { heading() },
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )
        IconButton(onClick = onClose) {
            Icon(RiderSettingsIcons.Close, contentDescription = earningsText("Close", "Fermer"))
        }
    }
}

@Composable
private fun EarningsLedgerRow(record: PayoutHistoryItem, mission: RiderHistoryEntry?, fullDate: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    val (referenceType, reference) = payoutReference(record)
    val title = when {
        reference != null && referenceType == RiderText.MissionCode ->
            "${earningsText("Trip", "Course")} ${reference}"
        reference != null -> reference
        else -> appText(referenceType)
    }
    val timestamp = parseRiderHistoryInstant(record.createdAt)
    val date = when {
        fullDate -> timestamp?.toString()?.let(::compactHistoryTimestamp) ?: appText(RiderText.HistoryTimeUnavailable)
        else -> timestamp?.toString()?.substringAfter('T')?.take(5).orEmpty()
    }
    val route = mission?.takeIf { record.missionReference != null }?.let {
        missionRouteText(it.pickupName ?: it.pickupArea.orEmpty(), it.relayName ?: it.dropoffArea.orEmpty())
    }?.takeIf(String::isNotBlank)
    val (amountLabel, amount) = record.ledgerAmount()
    val isEarning = record.status == PayoutEntryStatus.AVAILABLE || record.status == PayoutEntryStatus.CORRECTED
    val signed = isEarning && record.recordedPayImpactCfa != null
    val accent = when (record.status) {
        PayoutEntryStatus.AVAILABLE -> colors.primary
        PayoutEntryStatus.CORRECTED, PayoutEntryStatus.NOT_APPLICABLE -> colors.outline
        else -> colors.tertiary
    }
    val details: @Composable (Modifier) -> Unit = { modifier ->
        Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            if (route != null) {
                Text(route, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
            if (date.isNotEmpty()) {
                Text(date, style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
            }
            if (fullDate && record.workforceType.riderPayWorkforce() != RiderPayWorkforce.Unknown) {
                Text(missionWorkforceText(record.workforceType), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
        }
    }
    val amountColumn: @Composable (Alignment.Horizontal) -> Unit = { alignment ->
        Column(horizontalAlignment = alignment, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                amount.toLong().earningsCfa(signed),
                color = if (signed && amount > 0) colors.primary else colors.onSurface,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            if (fullDate && amountLabel != RiderText.RecordedAmount) {
                Text(appText(amountLabel), style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
            }
            RiderStatusPill(appText(record.ledgerStatusLabel()), accent = accent)
        }
    }
    BoxWithConstraints(Modifier.fillMaxWidth().padding(12.dp)) {
        if (maxWidth < 275.dp * LocalDensity.current.fontScale) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                details(Modifier.fillMaxWidth())
                amountColumn(Alignment.Start)
            }
        } else {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top,
            ) {
                details(Modifier.weight(1f))
                amountColumn(Alignment.End)
            }
        }
    }
}

@Composable
private fun RiderEarningsPeriod.label(): String = when (this) {
    RiderEarningsPeriod.Today -> earningsText("Today", "Aujourd’hui")
    RiderEarningsPeriod.Week -> earningsText("This week", "Cette semaine")
    RiderEarningsPeriod.Month -> earningsText("This month", "Ce mois")
}

@Composable
internal fun earningsText(english: String, french: String): String =
    if (LocalAppLanguage.current == AppLanguage.French) french else english

internal fun Long.earningsCfa(signed: Boolean = false): String {
    val digits = toString().removePrefix("-").reversed().chunked(3).joinToString(" ").reversed()
    val sign = when {
        this < 0 -> "−"
        this > 0 && signed -> "+"
        else -> ""
    }
    return "$sign$digits CFA"
}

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
