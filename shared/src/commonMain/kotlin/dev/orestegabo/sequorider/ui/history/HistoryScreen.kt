package dev.orestegabo.sequorider.ui.history

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.orestegabo.sequo.design.SequoDesign
import dev.orestegabo.sequorider.feature.settings.LocalAppLanguage
import dev.orestegabo.sequorider.feature.settings.RiderSettingsIcons
import dev.orestegabo.sequorider.feature.settings.RiderText
import dev.orestegabo.sequorider.feature.settings.appText
import dev.orestegabo.sequorider.model.RiderMission
import dev.orestegabo.sequorider.model.RiderSection
import dev.orestegabo.sequorider.platform.formatRiderHistoryTime
import dev.orestegabo.sequorider.ui.chrome.navigationIcon
import dev.orestegabo.sequorider.ui.components.RiderCard
import dev.orestegabo.sequorider.ui.components.RiderEmptyState
import dev.orestegabo.sequorider.ui.missions.RiderMissionIcons
import dev.orestegabo.sequorider.ui.missions.missionAccent

@Composable
fun HistoryScreen(
    missions: List<RiderMission>,
    isLoading: Boolean,
    isOffline: Boolean,
    accessDenied: Boolean = false,
    onRefresh: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    localMode: Boolean = false,
) {
    var selectedFilter by remember { mutableStateOf(HistoryFilter.All) }
    val entries = remember(missions, accessDenied) { if (accessDenied) emptyList() else missions.historyEntries() }
    val filteredEntries = entries.filter { selectedFilter.includes(it.outcome) }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = SequoDesign.ScreenGutter, vertical = SequoDesign.SectionGap),
        verticalArrangement = Arrangement.spacedBy(SequoDesign.SectionGap),
    ) {
        item {
            val readStatus = when {
                accessDenied -> RiderText.MissionReadDenied
                isLoading -> RiderText.LoadingMissions
                isOffline && entries.isNotEmpty() -> RiderText.LastConfirmedMissions
                isOffline -> RiderText.OfflineMissions
                localMode -> RiderText.HistoryLocalDemo
                else -> null
            }
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (readStatus != null) {
                    Text(
                        appText(readStatus),
                        modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (accessDenied || isOffline) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                val readFailed = isOffline || accessDenied
                TextButton(
                    onClick = if (readFailed) onRetry else onRefresh,
                    enabled = !isLoading,
                    colors = ButtonDefaults.textButtonColors(contentColor = missionAccent()),
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(RiderSettingsIcons.Refresh, contentDescription = null, modifier = Modifier.size(20.dp))
                        Text(
                            appText(if (readFailed) RiderText.Retry else RiderText.Refresh),
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                }
            }
        }
        if (!accessDenied && entries.isNotEmpty()) item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HistoryFilter.entries.forEach { filter ->
                    item {
                        val colors = MaterialTheme.colorScheme
                        val accent = missionAccent()
                        val selected = filter == selectedFilter
                        FilterChip(
                            selected = selected,
                            onClick = { selectedFilter = filter },
                            label = {
                                Text(
                                    appText(filter.label),
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                                    style = MaterialTheme.typography.titleSmall,
                                )
                            },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, if (selected) accent else colors.outlineVariant),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = accent,
                                selectedLabelColor = colors.onPrimary,
                                labelColor = colors.onSurfaceVariant,
                            ),
                        )
                    }
                }
            }
        }
        if (!isLoading && !isOffline && !accessDenied && filteredEntries.isEmpty()) {
            item {
                RiderEmptyState(icon = RiderSection.History.navigationIcon(), title = appText(RiderText.HistoryEmpty))
            }
        }
        items(filteredEntries, key = { it.id }) { HistoryMissionCard(it) }
    }
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun HistoryMissionCard(entry: RiderHistoryEntry) {
    val language = LocalAppLanguage.current
    val colors = MaterialTheme.colorScheme
    RiderCard {
        Column(
            Modifier.fillMaxWidth().padding(SequoDesign.CardPadding).semantics(mergeDescendants = true) {},
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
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
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                val routeIcon = when (entry.routeType) {
                    RiderText.HomeDelivery -> homeHistoryIcon
                    RiderText.HistoryRelayDelivery -> RiderMissionIcons.Store
                    RiderText.HistorySequoConsolidation -> facilityHistoryIcon
                    else -> RiderSection.History.navigationIcon()
                }
                Icon(routeIcon, contentDescription = null, modifier = Modifier.size(22.dp))
                Text(appText(entry.routeType), style = MaterialTheme.typography.bodyLarge)
            }
            val date = entry.time?.let { formatRiderHistoryTime(it, language) }
            Text(
                if (date != null) "${appText(entry.timeLabel)}: $date" else appText(RiderText.HistoryTimeUnavailable),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun HistoryOutcomeBadge(outcome: RiderHistoryOutcome) {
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
            modifier = Modifier.padding(start = 9.dp, end = 9.dp, top = 4.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            icon?.let { Icon(it, contentDescription = null, modifier = Modifier.size(15.dp)) }
            Text(
                appText(outcome.label),
                style = if (outcome == RiderHistoryOutcome.SequoReceipt) MaterialTheme.typography.labelSmall
                    else MaterialTheme.typography.labelLarge,
            )
        }
    }
}

private val homeHistoryIcon = historyIcon("Home") {
    moveTo(2.5f, 11f); lineTo(12f, 3f); lineTo(21.5f, 11f)
    moveTo(5f, 9.2f); verticalLineTo(20.5f); horizontalLineTo(19f); verticalLineTo(9.2f)
    moveTo(9.5f, 20.5f); verticalLineTo(13.5f); horizontalLineTo(14.5f); verticalLineTo(20.5f)
}

private val facilityHistoryIcon = historyIcon("Consolidation facility") {
    moveTo(3f, 20.5f); verticalLineTo(9f); lineTo(12f, 4f); lineTo(21f, 9f)
    verticalLineTo(20.5f); close()
    moveTo(7f, 20.5f); verticalLineTo(12f); horizontalLineTo(17f); verticalLineTo(20.5f)
    moveTo(7f, 16.3f); horizontalLineTo(12f); verticalLineTo(20.5f)
    moveTo(12f, 16.3f); verticalLineTo(12f)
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
