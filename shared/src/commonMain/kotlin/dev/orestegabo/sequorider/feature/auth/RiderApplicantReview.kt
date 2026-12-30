package dev.orestegabo.sequorider.feature.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import dev.orestegabo.sequorider.ui.components.RiderActionButton
import dev.orestegabo.sequorider.ui.components.RiderOutlineButton
import dev.orestegabo.sequorider.core.application.RiderApplicationReply
import dev.orestegabo.sequorider.core.application.RiderApplicationResponseNoteLimit
import dev.orestegabo.sequorider.core.application.RiderApplicationReviewRequest
import dev.orestegabo.sequorider.feature.settings.LocalAppLanguage
import dev.orestegabo.sequorider.platform.RiderApplicationDocument
import dev.orestegabo.sequorider.platform.RiderApplicationDocumentCountLimit
import dev.orestegabo.sequorider.platform.RiderApplicationCameraResult
import dev.orestegabo.sequorider.platform.RiderApplicationDocumentTotalLimit
import dev.orestegabo.sequorider.platform.formatRiderHistoryTime
import dev.orestegabo.sequorider.platform.parseRiderHistoryInstant
import dev.orestegabo.sequorider.platform.rememberRiderApplicationCamera
import kotlin.uuid.Uuid

internal enum class RiderApplicantReplyProblem {
    Invalid, TooLarge, Unsupported, Closed, CannotConfirm, Unavailable, SignInAgain, Wait,
}

@Composable
internal fun RiderApplicantReviewCards(
    requests: List<RiderApplicationReviewRequest>,
    canReply: Boolean,
    busy: Boolean,
    sendingRequestId: String?,
    failure: Pair<String, RiderApplicantReplyProblem>?,
    onReply: (String, RiderApplicationReply) -> Unit,
) {
    val language = LocalAppLanguage.current
    // Present requests awaiting the rider's answer ahead of the conversation history.
    requests.filter { it.requiredPhotoKinds.isEmpty() || it.respondedAt != null }
        .sortedBy { it.respondedAt != null }.forEach { request ->
        key(request.id) {
            ApplicantPanel {
                Text(
                    if (request.respondedAt == null) {
                        if (canReply) applicantText("More information requested", "Des précisions sont demandées")
                        else applicantText("Request from Sequo", "Demande de Sequo")
                    } else if (request.requiredPhotoKinds.isNotEmpty()) {
                        applicantText("Verification response received", "Réponse de vérification reçue")
                    } else applicantText("Reply received", "Réponse reçue"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                parseRiderHistoryInstant(request.requestedAt)?.let {
                    ApplicantReviewCaption(formatRiderHistoryTime(it, language))
                }
                if (request.requiredPhotoKinds.isEmpty()) Text(request.message, style = MaterialTheme.typography.bodyMedium)
                when {
                    request.respondedAt != null -> {
                        val sentAt = parseRiderHistoryInstant(request.respondedAt)?.let { formatRiderHistoryTime(it, language) }
                        sentAt?.let { ApplicantReviewCaption(applicantText("Replied on $it", "Réponse envoyée le $it")) }
                        request.responseNote?.takeIf(String::isNotBlank)?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                        request.attachments.forEach { attachment ->
                            ApplicantReviewCaption(attachment.photoKind?.let { verificationPhotoLabel(it) } ?: attachment.fileName)
                        }
                    }
                    canReply -> ApplicantReviewReply(
                        request = request,
                        busy = busy,
                        isSending = sendingRequestId == request.id,
                        problem = failure?.takeIf { it.first == request.id }?.second,
                        onReply = onReply,
                    )
                }
            }
        }
    }
}

@OptIn(kotlin.uuid.ExperimentalUuidApi::class)
@Composable
private fun ApplicantReviewReply(
    request: RiderApplicationReviewRequest,
    busy: Boolean,
    isSending: Boolean,
    problem: RiderApplicantReplyProblem?,
    onReply: (String, RiderApplicationReply) -> Unit,
) {
    var note by remember { mutableStateOf("") }
    var files by remember { mutableStateOf(emptyList<RiderApplicationDocument>()) }
    var retry by remember { mutableStateOf<RiderApplicationReply?>(null) }
    var capturing by remember { mutableStateOf(false) }
    var cameraProblem by remember { mutableStateOf<RiderApplicationCameraResult?>(null) }
    var preview by remember { mutableStateOf<RiderApplicationDocument?>(null) }
    val openCamera = rememberRiderApplicationCamera { result ->
        capturing = false
        when (result) {
            is RiderApplicationCameraResult.Captured -> {
                if (files.sumOf { it.bytes.size } + result.document.bytes.size <= RiderApplicationDocumentTotalLimit) {
                    files = files + result.document
                    retry = null
                    cameraProblem = null
                } else {
                    cameraProblem = RiderApplicationCameraResult.TooLarge
                }
            }
            RiderApplicationCameraResult.Cancelled -> Unit
            else -> cameraProblem = result
        }
    }
    val cleanNote = note.trim().takeIf(String::isNotBlank)
    val canSend = !busy && !capturing && (cleanNote != null || files.isNotEmpty()) &&
        (!request.attachmentRequired || files.isNotEmpty())

    OutlinedTextField(
        value = note,
        onValueChange = {
            if (it.length <= RiderApplicationResponseNoteLimit) {
                if (note.trim() != it.trim()) retry = null
                note = it
            }
        },
        modifier = Modifier.fillMaxWidth(),
        label = { Text(applicantText("Your reply", "Votre réponse")) },
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        minLines = 2,
        maxLines = 5,
        enabled = !busy,
    )
    if (request.attachmentRequired) {
        ApplicantReviewCaption(applicantText("Take at least one photo to reply.", "Prenez au moins une photo pour répondre."))
    }
    files.forEachIndexed { index, file ->
        val photoNumber = index + 1
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(applicantText("Photo $photoNumber", "Photo $photoNumber"), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
            TextButton(onClick = { preview = file }, enabled = !busy && !capturing) {
                Text(applicantText("View", "Voir"))
            }
            TextButton(
                onClick = {
                    files = files.filterNot { it === file }
                    retry = null
                    cameraProblem = null
                },
                enabled = !busy && !capturing,
            ) { Text(applicantText("Remove", "Retirer")) }
        }
    }
    RiderOutlineButton(
        onClick = {
            capturing = true
            cameraProblem = null
            openCamera()
        },
        modifier = Modifier.fillMaxWidth(),
        enabled = !busy && !capturing && files.size < RiderApplicationDocumentCountLimit &&
            files.sumOf { it.bytes.size } < RiderApplicationDocumentTotalLimit,
    ) {
        Text(if (capturing) applicantText("Opening camera…", "Ouverture de la caméra…")
            else applicantText("Take a photo", "Prendre une photo"))
    }
    ApplicantReviewCaption(applicantText("Take up to 3 photos in the app.", "Prenez jusqu’à 3 photos dans l’application."))
    ApplicantFeedback(cameraProblem?.message())
    if (!isSending) ApplicantFeedback(problem?.message())
    RiderActionButton(
        onClick = {
            val reply = retry?.takeIf { it.note == cleanNote && it.files == files }
                ?: RiderApplicationReply(cleanNote, files, Uuid.random().toString()).also { retry = it }
            onReply(request.id, reply)
        },
        modifier = Modifier.fillMaxWidth(),
        enabled = canSend,
    ) {
        Text(if (isSending) applicantText("Sending…", "Envoi en cours…") else applicantText("Send reply", "Envoyer la réponse"))
    }
    preview?.let { document ->
        RiderVerificationPhotoPreview(document, applicantText("Captured photo", "Photo prise"), onDismiss = { preview = null })
    }
}

@Composable
private fun ApplicantReviewCaption(message: String) {
    Text(message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
internal fun RiderApplicantReplyProblem.message(): String = when (this) {
    RiderApplicantReplyProblem.Invalid -> applicantText("Check your reply and attachments before sending.", "Vérifiez votre réponse et vos pièces jointes avant l’envoi.")
    RiderApplicantReplyProblem.TooLarge -> applicantText("The photos exceed the upload limit. Retake a photo before sending.", "Les photos dépassent la limite autorisée. Reprenez une photo avant l’envoi.")
    RiderApplicantReplyProblem.Unsupported -> applicantText("Retake the requested photos with the in-app camera.", "Reprenez les photos demandées avec la caméra de l’application.")
    RiderApplicantReplyProblem.Closed -> applicantText("This request has changed. Refresh your application to see its current status.", "Cette demande a changé. Actualisez votre candidature pour voir son statut actuel.")
    RiderApplicantReplyProblem.CannotConfirm -> applicantText("We couldn’t confirm your reply. Refresh your application or try sending it again.", "Impossible de confirmer votre réponse. Actualisez votre candidature ou réessayez l’envoi.")
    RiderApplicantReplyProblem.Unavailable -> applicantText("Replies are temporarily unavailable. Try again later or contact Sequo support.", "L’envoi de réponses est temporairement indisponible. Réessayez plus tard ou contactez l’assistance Sequo.")
    RiderApplicantReplyProblem.SignInAgain -> applicantText("Sign in again before sending your reply.", "Reconnectez-vous avant d’envoyer votre réponse.")
    RiderApplicantReplyProblem.Wait -> applicantText("Wait a moment before trying again.", "Patientez un instant avant de réessayer.")
}
