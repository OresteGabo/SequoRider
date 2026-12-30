package dev.orestegabo.sequorider.ui.route

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.orestegabo.sequorider.feature.settings.LocalAppLanguage
import dev.orestegabo.sequorider.feature.settings.RiderText
import dev.orestegabo.sequorider.feature.settings.appText
import dev.orestegabo.sequorider.platform.formatRiderHistoryTime
import dev.orestegabo.sequorider.ui.missions.RiderMissionIcons
import kotlin.time.Instant

enum class RiderOfflineOperationKind { HomeProof, Incident }

enum class RiderOfflineProofStatus { None, Pending, Syncing, NeedsAttention, NeedsReentry }

data class RiderOfflineRouteUi(
    val lastConfirmedAt: Instant? = null,
    val canCaptureHomeProof: Boolean = false,
    val proofStatus: RiderOfflineProofStatus = RiderOfflineProofStatus.None,
    val onRetrySync: (() -> Unit)? = null,
    val onCorrectProof: (() -> Unit)? = null,
    val canQueueIncident: Boolean = false,
    val operationKind: RiderOfflineOperationKind? = null,
) {
    internal val hasPendingAction: Boolean get() = proofStatus != RiderOfflineProofStatus.None
}

@Composable
internal fun OfflineRiderRouteNotice(state: RiderOfflineRouteUi, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val confirmedAt = state.lastConfirmedAt?.let { formatRiderHistoryTime(it, LocalAppLanguage.current) }
    Surface(
        modifier = modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
        shape = RoundedCornerShape(12.dp),
        color = lerp(colors.surface, colors.tertiaryContainer, 0.62f),
        contentColor = colors.onSurface,
        border = BorderStroke(1.dp, colors.tertiary.copy(alpha = 0.28f)),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(11.dp),
            horizontalArrangement = Arrangement.spacedBy(9.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(RiderMissionIcons.Map, null, Modifier.size(20.dp), tint = colors.tertiary)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(appText(RiderText.OfflineRouteCached), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleSmall)
                Text(
                    confirmedAt?.let { appText(RiderText.OfflineRouteLastConfirmedAt).replace("{time}", it) }
                        ?: appText(RiderText.LastConfirmedRoute),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

@Composable
internal fun OfflineRiderActionNotice(state: RiderOfflineRouteUi, modifier: Modifier = Modifier, busy: Boolean = false) {
    if (!state.hasPendingAction) return
    val colors = MaterialTheme.colorScheme
    val incident = state.operationKind == RiderOfflineOperationKind.Incident
    val statusText = when (state.proofStatus) {
        RiderOfflineProofStatus.None -> return
        RiderOfflineProofStatus.Pending -> if (incident) RiderText.OfflineIncidentPending else RiderText.OfflineProofPending
        RiderOfflineProofStatus.Syncing -> if (incident) RiderText.OfflineIncidentChecking else RiderText.OfflineProofChecking
        RiderOfflineProofStatus.NeedsAttention -> RiderText.OfflineActionNeedsAttention
        RiderOfflineProofStatus.NeedsReentry -> if (incident) RiderText.OfflineIncidentReentry else RiderText.OfflineProofReentry
    }
    val detail = when (state.proofStatus) {
        RiderOfflineProofStatus.Pending -> RiderText.OfflineActionPendingDetail
        RiderOfflineProofStatus.NeedsReentry -> RiderText.OfflineActionReentryDetail
        else -> null
    }
    val showCorrection = state.proofStatus == RiderOfflineProofStatus.NeedsReentry ||
        state.proofStatus == RiderOfflineProofStatus.NeedsAttention
    Surface(
        modifier = modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
        shape = RoundedCornerShape(12.dp),
        color = colors.surfaceContainerLow,
        border = BorderStroke(1.dp, colors.outlineVariant),
    ) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(RiderMissionIcons.Clock, null, Modifier.size(19.dp), tint = colors.primary)
                Text(appText(statusText), style = MaterialTheme.typography.titleSmall)
            }
            if (detail != null) {
                Text(appText(detail), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
            if (showCorrection && state.onCorrectProof != null) {
                TextButton(onClick = state.onCorrectProof, enabled = !busy) {
                    Text(appText(if (incident) RiderText.OfflineIncidentReenterAction else RiderText.OfflineProofReenterAction))
                }
            }
            if (state.onRetrySync != null && state.proofStatus != RiderOfflineProofStatus.Syncing) {
                TextButton(onClick = state.onRetrySync, enabled = !busy) { Text(appText(RiderText.OfflineRetrySync)) }
            }
        }
    }
}
