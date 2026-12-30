package dev.orestegabo.sequorider.feature.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.orestegabo.sequorider.core.application.RiderApplicationReviewRequest
import dev.orestegabo.sequorider.feature.settings.LocalAppLanguage
import dev.orestegabo.sequorider.platform.formatRiderHistoryTime
import dev.orestegabo.sequorider.platform.parseRiderHistoryInstant
import dev.orestegabo.sequorider.ui.missions.RiderMissionIcons

internal val RiderApplicationReviewRequest.hasVerificationPhotoReceipt: Boolean
    get() = respondedAt != null && receivedVerificationPhotoKinds().isNotEmpty()

private fun RiderApplicationReviewRequest.receivedVerificationPhotoKinds(): List<String> {
    val received = attachments.mapNotNull { it.photoKind }.toSet()
    return requiredPhotoKinds.distinct().filter { it in received }
}

@Composable
internal fun RiderVerificationReceipt(reviewRequests: List<RiderApplicationReviewRequest>) {
    reviewRequests.filter { it.hasVerificationPhotoReceipt }.forEach { request ->
        VerificationPhotoReceiptCard(request)
    }
}

@Composable
private fun VerificationPhotoReceiptCard(request: RiderApplicationReviewRequest) {
    val language = LocalAppLanguage.current
    val requestedAt = parseRiderHistoryInstant(request.requestedAt)?.let { formatRiderHistoryTime(it, language) }
    val respondedAt = parseRiderHistoryInstant(request.respondedAt)?.let { formatRiderHistoryTime(it, language) }
    val receivedKinds = request.receivedVerificationPhotoKinds()
    ApplicantPanel {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val useColumns = maxWidth >= 280.dp && LocalDensity.current.fontScale <= 1.2f
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    if (useColumns) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ReceiptTitle(Modifier.weight(1f))
                            requestedAt?.let { ReceiptCaption(it) }
                        }
                    } else {
                        ReceiptTitle()
                        requestedAt?.let { ReceiptCaption(it) }
                    }
                    respondedAt?.let { time ->
                        ReceiptCaption(applicantText("Replied on $time", "Réponse envoyée le $time"))
                    }
                }
                request.responseNote?.takeIf(String::isNotBlank)?.let {
                    Text(it, style = MaterialTheme.typography.bodyMedium)
                }
                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    if (useColumns) {
                        receivedKinds.chunked(2).forEach { row ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                row.forEach { kind -> ReceivedPhotoLabel(kind, Modifier.weight(1f)) }
                                if (row.size == 1) Box(Modifier.weight(1f))
                            }
                        }
                    } else {
                        receivedKinds.forEach { ReceivedPhotoLabel(it) }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReceiptTitle(modifier: Modifier = Modifier) {
    Text(
        applicantText("Verification photos received", "Photos de vérification reçues"),
        modifier = modifier.semantics { heading() },
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
    )
}

@Composable
private fun ReceiptCaption(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun ReceivedPhotoLabel(kind: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = RiderMissionIcons.Check,
            contentDescription = null,
            modifier = Modifier.size(22.dp),
            tint = MaterialTheme.colorScheme.primary,
        )
        Text(verificationPhotoLabel(kind), style = MaterialTheme.typography.bodyMedium)
    }
}
