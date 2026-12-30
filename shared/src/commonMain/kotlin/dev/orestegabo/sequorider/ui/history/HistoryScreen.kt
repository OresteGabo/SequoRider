package dev.orestegabo.sequorider.ui.history

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import dev.orestegabo.sequo.design.SequoDesign
import dev.orestegabo.sequorider.ui.components.RiderControlShape
import dev.orestegabo.sequorider.ui.components.RiderPanelShape
import dev.orestegabo.sequorider.ui.components.RiderOutlineButton
import dev.orestegabo.sequorider.ui.components.RiderCard
import dev.orestegabo.sequorider.core.missions.RiderMissionApiException
import dev.orestegabo.sequorider.core.network.riderAccessDenied
import dev.orestegabo.sequorider.core.network.riderRequest
import dev.orestegabo.sequorider.feature.settings.AppLanguage
import dev.orestegabo.sequorider.feature.settings.LocalAppLanguage
import dev.orestegabo.sequorider.feature.settings.RiderSettingsIcons
import dev.orestegabo.sequorider.feature.settings.RiderText
import dev.orestegabo.sequorider.feature.settings.appText
import dev.orestegabo.sequorider.feature.settings.missionModeText
import dev.orestegabo.sequorider.feature.settings.missionPlaceText
import dev.orestegabo.sequorider.model.PayoutHistoryItem
import dev.orestegabo.sequorider.model.PayoutSummary
import dev.orestegabo.sequorider.model.RiderMission
import dev.orestegabo.sequorider.model.RiderSection
import dev.orestegabo.sequorider.ui.chrome.navigationIcon
import dev.orestegabo.sequorider.ui.components.RiderEmptyState
import dev.orestegabo.sequorider.ui.missions.RiderMissionIcons
import dev.orestegabo.sequorider.ui.missions.missionAccent
import dev.orestegabo.sequorider.ui.payout.RiderEarningsPeriod
import dev.orestegabo.sequorider.ui.payout.riderEarningsPeriod
import dev.orestegabo.sequorider.ui.payout.showsIndependentEarnings
import kotlin.time.Clock
import kotlin.time.Instant

@Composable
fun HistoryScreen(
    missions: List<RiderMission>,
    isLoading: Boolean,
    isOffline: Boolean,
    accessDenied: Boolean = false,
    onRefresh: () -> Unit,
    onRetry: () -> Unit,
    loadMission: suspend (String) -> RiderMission?,
    onSupport: () -> Unit,
    modifier: Modifier = Modifier,
    localMode: Boolean = false,
    payoutHistory: List<PayoutHistoryItem> = emptyList(),
    payoutSummary: PayoutSummary? = null,
    payoutLoading: Boolean = false,
    now: Instant = Clock.System.now(),
) {
    var selectedFilter by remember { mutableStateOf(HistoryFilter.All) }
    var query by remember { mutableStateOf("") }
    var selectedId by remember(loadMission) { mutableStateOf<String?>(null) }
    val entries = remember(missions, accessDenied) { if (accessDenied) emptyList() else missions.historyEntries() }
    val search = query.trim()
    val days = remember(entries, search, selectedFilter) {
        entries.filter { entry ->
            selectedFilter.includes(entry.outcome) &&
                (search.isEmpty() || entry.reference?.contains(search, ignoreCase = true) == true)
        }.groupBy { it.time?.lomeDay() }
    }
    val missionsKnown = !accessDenied && !isLoading && !isOffline
    val todaySummary = remember(missionsKnown, missions, payoutHistory, now) {
        riderEarningsPeriod(RiderEarningsPeriod.Today, payoutHistory, missions, missionsKnown, now)
    }
    val completions = todaySummary.completedTrips
    val earningsAvailable = !accessDenied && !localMode && payoutSummary?.showsIndependentEarnings(payoutHistory) == true
    val earnings = todaySummary.earningsCfa.takeIf { earningsAvailable }
    val earningsByMission = remember(earningsAvailable, payoutHistory, now) {
        if (earningsAvailable) payoutHistory.historyEarningsByMission(now) else emptyMap()
    }
    val readFailed = accessDenied || isOffline
    val statusText = when {
        accessDenied -> RiderText.MissionReadDenied
        isLoading -> RiderText.LoadingMissions
        isOffline && entries.isNotEmpty() -> RiderText.LastConfirmedMissions
        isOffline -> RiderText.OfflineMissions
        localMode -> RiderText.HistoryLocalDemo
        else -> null
    }
    val refresh = if (readFailed) onRetry else onRefresh

    val selectedEntry = entries.firstOrNull { it.id == selectedId }
    val selectedMission = selectedEntry?.let { entry -> missions.firstOrNull { it.id == entry.id } }
    LaunchedEffect(selectedId, selectedMission?.id) {
        if (selectedMission == null) selectedId = null
    }
    if (selectedEntry != null && selectedMission != null) {
        var retry by remember(selectedMission.id, selectedMission.courierId) { mutableStateOf(0) }
        var details by remember(loadMission, selectedMission.id, selectedMission.courierId, retry) {
            mutableStateOf<RiderHistoryDetailsState>(RiderHistoryDetailsState.Loading)
        }
        LaunchedEffect(loadMission, selectedMission.id, selectedMission.courierId, retry) {
            details = riderRequest { loadMission(selectedMission.id) }.fold(
                onSuccess = { mission -> mission?.historyDetailsFor(selectedMission) ?: RiderHistoryDetailsState.Denied },
                onFailure = { error ->
                    if (riderAccessDenied(error) || (error as? RiderMissionApiException)?.statusCode == 404) {
                        RiderHistoryDetailsState.Denied
                    } else RiderHistoryDetailsState.Unavailable
                },
            )
        }
        HistoryDetailsSheet(
            entry = selectedEntry,
            details = details,
            earnings = earningsByMission[selectedEntry.id].takeIf { details is RiderHistoryDetailsState.Ready },
            earningsLoading = payoutLoading && !localMode,
            onRetry = { retry++ },
            onDismiss = { selectedId = null },
            onSupport = {
                selectedId = null
                onSupport()
            },
        )
    }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = SequoDesign.ScreenGutter, vertical = 13.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (!accessDenied) {
            item { HistoryToday(completions, earnings) }
            item {
                HistoryControls(
                    query = query,
                    onQueryChange = { query = it.take(80) },
                    filter = selectedFilter,
                    onFilterChange = { selectedFilter = it },
                    isLoading = isLoading,
                    readFailed = readFailed,
                    onRefresh = refresh,
                )
            }
        }
        if (statusText != null) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        appText(statusText),
                        modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
                        color = if (readFailed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    if (readFailed) {
                        TextButton(onClick = onRetry, enabled = !isLoading) { Text(appText(RiderText.Retry)) }
                    }
                }
            }
        }
        if (!isLoading && !readFailed && days.isEmpty()) {
            item {
                RiderEmptyState(
                    icon = RiderSection.History.navigationIcon(),
                    title = if (search.isNotEmpty() || selectedFilter != HistoryFilter.All) {
                        historyText("No matching trips", "Aucune course correspondante")
                    } else appText(RiderText.HistoryEmpty),
                )
            }
        }
        days.forEach { (date, entriesOnDate) ->
            item(key = "history-heading-${date.orEmpty()}") {
                val label = when (date) {
                    now.lomeDay() -> historyText("Today", "Aujourd’hui")
                    null -> historyText("Unknown date", "Date inconnue")
                    else -> historyDateLabel(date)
                }
                val count = entriesOnDate.size
                val countLabel = if (count == 1) historyText("1 trip", "1 course")
                else historyText("$count trips", "$count courses")
                Row(
                    Modifier.fillMaxWidth().padding(top = 3.dp).semantics(mergeDescendants = true) { heading() },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(label, style = MaterialTheme.typography.titleSmall)
                    Text(countLabel, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            items(entriesOnDate, key = { "history-${it.id}" }) { entry ->
                HistoryMissionCard(entry, earningsByMission[entry.id], onDetails = { selectedId = entry.id })
            }
        }
    }
}

@Composable
private fun HistoryToday(completions: Int?, earnings: Long?) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RiderPanelShape,
        color = colors.surfaceContainerLow,
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.6f)),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                historyText("Today in Lomé", "Aujourd’hui à Lomé"),
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleSmall,
            )
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                HistoryMetric(
                    label = historyText("Completed trips", "Courses terminées"),
                    value = completions?.toString() ?: "—",
                    modifier = Modifier.weight(1f),
                )
                VerticalDivider(Modifier.fillMaxHeight(), color = colors.outlineVariant)
                HistoryMetric(
                    label = historyText("Recorded earnings", "Gains enregistrés"),
                    value = earnings?.let { "${formatHistoryAmount(it)} CFA" } ?: "—",
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun HistoryMetric(label: String, value: String, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun HistoryControls(
    query: String,
    onQueryChange: (String) -> Unit,
    filter: HistoryFilter,
    onFilterChange: (HistoryFilter) -> Unit,
    isLoading: Boolean,
    readFailed: Boolean,
    onRefresh: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val filterLabel = historyText("Filter history", "Filtrer l’historique")
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier.weight(1f),
            shape = RiderControlShape,
            label = { Text(historyText("Search by reference", "Rechercher par référence")) },
            leadingIcon = { Icon(historySearchIcon, contentDescription = null) },
            trailingIcon = if (query.isEmpty()) null else ({
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(RiderSettingsIcons.Close, historyText("Clear search", "Effacer la recherche"))
                }
            }),
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        )
        Box {
            Surface(
                shape = RiderControlShape,
                color = if (filter == HistoryFilter.All) colors.surface else colors.primaryContainer,
                border = BorderStroke(1.dp, colors.outlineVariant),
            ) {
                IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(48.dp)) {
                    Icon(historyFilterIcon, "$filterLabel · ${appText(filter.label)}", tint = colors.onSurface)
                }
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                HistoryFilter.entries.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(appText(option.label)) },
                        modifier = Modifier.semantics { selected = filter == option },
                        leadingIcon = if (filter == option) ({
                            Icon(RiderMissionIcons.Check, contentDescription = null, tint = missionAccent())
                        }) else null,
                        onClick = {
                            onFilterChange(option)
                            menuOpen = false
                        },
                    )
                }
                HorizontalDivider()
                DropdownMenuItem(
                    text = { Text(appText(if (readFailed) RiderText.Retry else RiderText.Refresh)) },
                    leadingIcon = { Icon(RiderSettingsIcons.Refresh, contentDescription = null) },
                    enabled = !isLoading,
                    onClick = {
                        menuOpen = false
                        onRefresh()
                    },
                )
            }
        }
    }
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun HistoryMissionCard(entry: RiderHistoryEntry, recordedPay: Long?, onDetails: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    RiderCard {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
                maxItemsInEachRow = 2,
            ) {
                Text(
                    entry.reference ?: appText(RiderText.HistoryReferenceUnavailable),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                HistoryOutcomeBadge(entry.outcome)
            }
            HistoryServiceBadge(entry)
            HistoryRoute(entry)
            HorizontalDivider(color = colors.outlineVariant)
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(historyTimeLabel(entry), style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                    val packageLabel = entry.packageCount?.let { "${appText(RiderText.PackageCount)} · $it" }
                    if (packageLabel != null || recordedPay != null) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            packageLabel?.let { Text(it, style = MaterialTheme.typography.labelMedium) }
                            recordedPay?.let { RecordedCoursePay(it) }
                        }
                    }
                }
                RiderOutlineButton(onClick = onDetails, contentPadding = PaddingValues(horizontal = 12.dp)) {
                    Text(historyText("Details", "Détails"))
                }
            }
        }
    }
}

@Composable
internal fun HistoryServiceBadge(entry: RiderHistoryEntry) {
    val colors = MaterialTheme.colorScheme
    val unavailable = appText(RiderText.NotAvailableYet)
    val mode = missionModeText(entry.deliveryOptionId, entry.legacyService)
    val label = when {
        entry.routeType == RiderText.HistoryRelayDelivery -> appText(RiderText.RelayPoint)
        mode != unavailable -> mode
        else -> missionModeText(null, entry.legacyService).takeUnless { it == unavailable }
    } ?: return
    val relay = entry.routeType == RiderText.HistoryRelayDelivery
    val express = label == appText(RiderText.ModeExpress)
    val (container, content, icon) = when {
        relay -> Triple(colors.primaryContainer, colors.onPrimaryContainer, RiderSection.Missions.navigationIcon())
        express -> Triple(colors.tertiaryContainer, colors.onTertiaryContainer, RiderMissionIcons.Bolt)
        else -> Triple(colors.surfaceContainerLow, colors.onSurfaceVariant, null)
    }
    Surface(shape = CircleShape, color = container, contentColor = content) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            icon?.let { Icon(it, contentDescription = null, modifier = Modifier.size(14.dp)) }
            Text(label, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun HistoryRoute(entry: RiderHistoryEntry) {
    val pickupName = entry.pickupName?.let { missionPlaceText(it) }
    val pickupArea = entry.pickupArea?.let { missionPlaceText(it) }
    val dropoffName = entry.relayName?.let { missionPlaceText(it) }
    val dropoffArea = entry.dropoffArea?.let { missionPlaceText(it) }
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        HistoryStop(
            title = pickupName ?: pickupArea ?: historyText("Pickup", "Collecte"),
            area = pickupArea.takeIf { pickupName != null },
            icon = RiderMissionIcons.Store,
        )
        HistoryStop(
            title = dropoffName ?: dropoffArea ?: appText(entry.routeType),
            area = dropoffArea.takeIf { dropoffName != null },
            icon = RiderMissionIcons.Pin,
        )
    }
}

@Composable
private fun HistoryStop(title: String, area: String?, icon: ImageVector) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Surface(shape = CircleShape, color = colors.primaryContainer.copy(alpha = 0.55f), contentColor = colors.primary) {
            Icon(icon, contentDescription = null, modifier = Modifier.padding(5.dp).size(16.dp))
        }
        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            area?.takeUnless { it == title }?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun RecordedCoursePay(amount: Long) {
    val display = "${if (amount > 0) "+" else ""}${formatHistoryAmount(amount)} CFA"
    Text(
        historyText("Recorded · $display", "Enregistré · $display"),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.SemiBold,
    )
}

@Composable
internal fun HistoryOutcomeBadge(outcome: RiderHistoryOutcome) {
    val colors = MaterialTheme.colorScheme
    val dark = colors.surface.luminance() < 0.5f
    val (container, content, icon) = when (outcome) {
        RiderHistoryOutcome.HomeDelivery -> Triple(colors.primaryContainer, colors.onPrimaryContainer, RiderMissionIcons.Check)
        RiderHistoryOutcome.RelayHandoff -> Triple(
            if (dark) Color(0xFF153744) else Color(0xFFDCEFF9),
            if (dark) Color(0xFFA9DDF7) else Color(0xFF075476),
            RiderMissionIcons.Store,
        )
        RiderHistoryOutcome.SequoReceipt -> Triple(colors.primaryContainer.copy(alpha = 0.55f), missionAccent(), null)
        RiderHistoryOutcome.Cancelled -> Triple(colors.surfaceContainerHigh, colors.onSurfaceVariant, RiderMissionIcons.CancelCircle)
    }
    Surface(shape = CircleShape, color = container, contentColor = content) {
        Row(
            modifier = Modifier.heightIn(min = 26.dp).padding(horizontal = 9.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            icon?.let { Icon(it, contentDescription = null, modifier = Modifier.size(15.dp)) }
            Text(appText(outcome.label), style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun historyTimeLabel(entry: RiderHistoryEntry): String {
    val clock = entry.time?.toString()?.substringAfter('T')?.take(5) ?: return appText(RiderText.HistoryTimeUnavailable)
    return "${appText(entry.timeLabel)} · $clock"
}

private val historyMonthsEnglish = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
private val historyMonthsFrench = listOf("janv.", "févr.", "mars", "avr.", "mai", "juin", "juil.", "août", "sept.", "oct.", "nov.", "déc.")

@Composable
internal fun historyDateLabel(date: String): String {
    val parts = date.split('-')
    val monthIndex = parts.getOrNull(1)?.toIntOrNull()?.minus(1) ?: return date
    val day = parts.getOrNull(2)?.toIntOrNull() ?: return date
    return if (LocalAppLanguage.current == AppLanguage.French) {
        val month = historyMonthsFrench.getOrNull(monthIndex) ?: return date
        "$day $month ${parts.first()}"
    } else {
        val month = historyMonthsEnglish.getOrNull(monthIndex) ?: return date
        "$month $day, ${parts.first()}"
    }
}

@Composable
internal fun historyText(english: String, french: String): String =
    if (LocalAppLanguage.current == AppLanguage.French) french else english

internal fun formatHistoryAmount(amount: Long): String {
    val text = amount.toString()
    val digits = text.removePrefix("-").reversed().chunked(3).joinToString(" ").reversed()
    return if (amount < 0) "−$digits" else digits
}

private val historySearchIcon = historyIcon("Search") {
    moveTo(16.5f, 10.5f)
    curveTo(16.5f, 14f, 14f, 16.5f, 10.5f, 16.5f)
    curveTo(7f, 16.5f, 4.5f, 14f, 4.5f, 10.5f)
    curveTo(4.5f, 7f, 7f, 4.5f, 10.5f, 4.5f)
    curveTo(14f, 4.5f, 16.5f, 7f, 16.5f, 10.5f)
    close()
    moveTo(15f, 15f)
    lineTo(20f, 20f)
}

private val historyFilterIcon = historyIcon("Filter") {
    moveTo(4f, 6f); lineTo(10f, 6f)
    moveTo(14f, 6f); lineTo(20f, 6f)
    moveTo(10f, 3.5f); lineTo(10f, 8.5f)
    moveTo(4f, 12f); lineTo(14f, 12f)
    moveTo(18f, 12f); lineTo(20f, 12f)
    moveTo(14f, 9.5f); lineTo(14f, 14.5f)
    moveTo(4f, 18f); lineTo(7f, 18f)
    moveTo(11f, 18f); lineTo(20f, 18f)
    moveTo(7f, 15.5f); lineTo(7f, 20.5f)
}

private fun historyIcon(name: String, outline: PathBuilder.() -> Unit): ImageVector =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).path(
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 1.75f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
        pathBuilder = outline,
    ).build()

private enum class HistoryFilter(val label: RiderText) {
    All(RiderText.HistoryFilterAll),
    Completed(RiderText.HistoryFilterCompleted),
    Cancelled(RiderText.HistoryFilterCancelled);

    fun includes(outcome: RiderHistoryOutcome): Boolean = when (this) {
        All -> true
        Completed -> outcome != RiderHistoryOutcome.Cancelled
        Cancelled -> outcome == RiderHistoryOutcome.Cancelled
    }
}
private val historyIsoTimestamp = Regex("""^(\d{4}-\d{2}-\d{2})T(\d{2}:\d{2}):\d{2}(?:\.\d+)?(Z|[+-]\d{2}:\d{2})$""")

internal fun compactHistoryTimestamp(value: String): String {
    val match = historyIsoTimestamp.matchEntire(value) ?: return value
    val (date, minute, offset) = match.destructured
    val zone = if (offset == "Z") "UTC" else offset
    return "$date $minute $zone"
}
