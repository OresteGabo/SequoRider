package dev.orestegabo.sequorider.feature.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.orestegabo.sequorider.ui.components.RiderActionButton
import dev.orestegabo.sequo.design.SequoDesign
import dev.orestegabo.sequorider.ui.components.RiderPanelShape
import dev.orestegabo.sequorider.ui.components.RiderCard
import dev.orestegabo.sequorider.core.application.RiderApplicationReply
import dev.orestegabo.sequorider.core.application.RiderApplicationReviewRequest
import dev.orestegabo.sequorider.feature.settings.RiderSettingsIcons
import dev.orestegabo.sequorider.feature.settings.RiderSupportDialog
import dev.orestegabo.sequorider.model.RiderSection
import dev.orestegabo.sequorider.platform.RiderApplicationCameraResult
import dev.orestegabo.sequorider.platform.RiderApplicationDocument
import dev.orestegabo.sequorider.platform.rememberRiderApplicationCamera
import dev.orestegabo.sequorider.platform.rememberRiderApplicationPhotoPreview
import dev.orestegabo.sequorider.platform.riderVerificationPreviewProperties
import dev.orestegabo.sequorider.ui.chrome.navigationIcon
import dev.orestegabo.sequorider.ui.chrome.riderChevronBackIcon
import dev.orestegabo.sequorider.ui.missions.RiderMissionIcons
import dev.orestegabo.sequorider.ui.navigation.RiderBackHandler
import kotlin.uuid.Uuid

@OptIn(kotlin.uuid.ExperimentalUuidApi::class)
@Composable
internal fun RiderVerificationScreen(
    request: RiderApplicationReviewRequest,
    vehicleType: String?,
    busy: Boolean,
    isSending: Boolean,
    problem: RiderApplicantReplyProblem?,
    onBack: () -> Unit,
    onReply: (String, RiderApplicationReply) -> Unit,
    onChooseOffice: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val requiredKinds = request.requiredPhotoKinds
    var photos by remember { mutableStateOf<Map<String, RiderApplicationDocument>>(emptyMap()) }
    var openingCameraFor by remember { mutableStateOf<String?>(null) }
    var previewKind by remember { mutableStateOf<String?>(null) }
    var cameraProblem by remember { mutableStateOf<RiderApplicationCameraResult?>(null) }
    var attemptedReply by remember { mutableStateOf<RiderApplicationReply?>(null) }
    var exitAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var supportOpen by remember { mutableStateOf(false) }
    val camera = rememberRiderApplicationCamera { result ->
        val kind = openingCameraFor
        openingCameraFor = null
        if (kind != null) {
            when (result) {
                is RiderApplicationCameraResult.Captured -> {
                    photos = photos + (kind to result.document)
                    attemptedReply = null
                    cameraProblem = null
                }
                RiderApplicationCameraResult.Cancelled -> Unit
                else -> cameraProblem = result
            }
        }
    }
    val cameraBusy = openingCameraFor != null
    val enabled = !busy && !cameraBusy
    val orderedPhotos = requiredKinds.mapNotNull(photos::get)

    fun openCamera(kind: String) {
        if (!enabled) return
        previewKind = null
        cameraProblem = null
        openingCameraFor = kind
        camera()
    }

    fun leaveVerification(action: () -> Unit) {
        if (!enabled) return
        if (photos.isEmpty()) action() else exitAction = action
    }

    val goBack = { leaveVerification(onBack) }

    RiderBackHandler(enabled = true, onBack = goBack)
    Surface(modifier.fillMaxSize(), color = colors.background) {
        Column(Modifier.fillMaxSize()) {
            VerificationHeader(onBack = goBack, onHelp = { supportOpen = true }, enabled = enabled)
            Column(
                modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                    .padding(horizontal = SequoDesign.ScreenGutter, vertical = SequoDesign.SectionGap),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                ApplicantTitle(applicantText("Become a Sequo Rider", "Devenez Rider Sequo"))
                Text(
                    applicantText(
                        "Take the requested photos so the Sequo team can review your application.",
                        "Prenez les photos demandées pour que l’équipe Sequo puisse examiner votre dossier.",
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                )
                VerificationProgress(orderedPhotos.size, requiredKinds.size)
                VerificationProfileCard()
                requiredKinds.forEach { kind ->
                    VerificationPhotoRow(
                        kind = kind,
                        vehicleType = vehicleType,
                        hasPhoto = photos.containsKey(kind),
                        enabled = enabled,
                        onClick = { if (photos.containsKey(kind)) previewKind = kind else openCamera(kind) },
                    )
                }
                if (cameraBusy) Text(applicantText("Opening camera…", "Ouverture de la caméra…"), style = MaterialTheme.typography.bodySmall)
                ApplicantFeedback(cameraProblem?.message())
                if (!isSending) ApplicantFeedback(problem?.message())
            }
            HorizontalDivider(color = colors.outlineVariant)
            Surface(color = colors.surface) {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = SequoDesign.ScreenGutter, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    RiderActionButton(
                        onClick = {
                            val reply = attemptedReply ?: RiderApplicationReply(null, orderedPhotos, Uuid.random().toString())
                                .also { attemptedReply = it }
                            onReply(request.id, reply)
                        },
                        enabled = enabled && requiredKinds.isNotEmpty() && orderedPhotos.size == requiredKinds.size,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(if (isSending) applicantText("Sending photos…", "Envoi des photos…")
                            else applicantText("Submit for review", "Envoyer pour examen"))
                    }
                    if (onChooseOffice != null) {
                        TextButton(
                            onClick = { leaveVerification(onChooseOffice) },
                            enabled = enabled,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(applicantText("Verify in person", "Vérifier en agence"))
                        }
                    }
                }
            }
        }
    }
    previewKind?.let { kind ->
        photos[kind]?.let { document ->
            RiderVerificationPhotoPreview(
                document = document,
                title = verificationPhotoLabel(kind),
                onDismiss = { previewKind = null },
                onRetake = { openCamera(kind) },
            )
        }
    }
    exitAction?.let { action ->
        AlertDialog(
            onDismissRequest = { exitAction = null },
            title = { Text(applicantText("Leave verification?", "Quitter la vérification ?")) },
            text = { Text(applicantText("You’ll need to retake the photos you haven’t sent.", "Vous devrez reprendre les photos que vous n’avez pas envoyées.")) },
            confirmButton = {
                TextButton(onClick = {
                    exitAction = null
                    action()
                }) { Text(applicantText("Leave", "Quitter")) }
            },
            dismissButton = {
                TextButton(onClick = { exitAction = null }) { Text(applicantText("Keep photos", "Garder les photos")) }
            },
        )
    }
    if (supportOpen) RiderSupportDialog(onClose = { supportOpen = false })
}

@Composable
private fun VerificationHeader(onBack: () -> Unit, onHelp: () -> Unit, enabled: Boolean) {
    Surface(color = MaterialTheme.colorScheme.surface) {
        Column {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack, enabled = enabled) {
                    Icon(riderChevronBackIcon, applicantText("Back to application", "Retour à la candidature"))
                }
                Text(
                    applicantText("Profile verification", "Vérification du profil"),
                    modifier = Modifier.weight(1f).semantics { heading() },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                IconButton(onClick = onHelp, enabled = enabled) {
                    Icon(RiderSettingsIcons.Help, applicantText("Verification help", "Aide à la vérification"))
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

@Composable
private fun VerificationProgress(captured: Int, required: Int) {
    val colors = MaterialTheme.colorScheme
    val progress = (1f + captured.toFloat() / required.coerceAtLeast(1)) / 3f
    RiderCard {
        Column(Modifier.fillMaxWidth().padding(SequoDesign.CardPadding), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    applicantText("Step 2 of 3", "Étape 2 sur 3"), modifier = Modifier.weight(1f),
                    color = colors.primary, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold,
                )
                Text(applicantText("$captured of $required photos", "$captured photos sur $required"),
                    color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
            }
            LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
            Text(applicantText("Profile  ·  Photos  ·  Review", "Profil  ·  Photos  ·  Examen"),
                color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun VerificationProfileCard() {
    RiderCard {
        Row(
            Modifier.fillMaxWidth().padding(SequoDesign.CardPadding),
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            VerificationIcon(RiderMissionIcons.Check, complete = true)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(applicantText("Personal information", "Informations personnelles"), style = MaterialTheme.typography.titleSmall)
                Text(applicantText("Profile information saved", "Informations du profil enregistrées"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun VerificationPhotoRow(kind: String, vehicleType: String?, hasPhoto: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val icon = if (hasPhoto) RiderMissionIcons.Check else when (kind) {
        "PROFILE_PHOTO" -> RiderSection.Account.navigationIcon()
        "DRIVING_LICENCE", "VEHICLE_DOCUMENT" -> RiderSection.ActiveRoute.navigationIcon()
        else -> RiderSettingsIcons.Shield
    }
    Surface(
        onClick = onClick, enabled = enabled, modifier = Modifier.fillMaxWidth(), shape = RiderPanelShape,
        color = colors.surface, border = BorderStroke(1.dp, if (hasPhoto) colors.primary.copy(alpha = 0.45f) else colors.outlineVariant),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(SequoDesign.CardPadding),
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            VerificationIcon(icon, hasPhoto)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(verificationPhotoLabel(kind), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(verificationPhotoHint(kind, vehicleType), color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(if (hasPhoto) applicantText("View", "Voir") else applicantText("Add", "Ajouter"),
                    color = if (enabled) colors.primary else colors.onSurfaceVariant, style = MaterialTheme.typography.labelLarge)
                if (hasPhoto) Text(applicantText("Captured", "Prise"), color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun VerificationIcon(icon: ImageVector, complete: Boolean) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = CircleShape,
        color = if (complete) colors.primaryContainer else colors.surfaceContainerHigh,
        contentColor = if (complete) colors.onPrimaryContainer else colors.onSurfaceVariant,
    ) {
        Box(Modifier.size(39.dp), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
internal fun RiderVerificationPhotoPreview(
    document: RiderApplicationDocument,
    title: String,
    onDismiss: () -> Unit,
    onRetake: (() -> Unit)? = null,
) {
    val preview = rememberRiderApplicationPhotoPreview(document)
    AlertDialog(
        onDismissRequest = onDismiss,
        properties = riderVerificationPreviewProperties(),
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (preview != null) {
                    Image(preview, applicantText("Captured photo", "Photo prise"),
                        modifier = Modifier.fillMaxWidth().heightIn(max = 300.dp), contentScale = ContentScale.Fit)
                    Text(applicantText("Check that the photo is sharp and all important details are visible.",
                        "Vérifiez que la photo est nette et que les informations importantes sont visibles."))
                } else {
                    Text(applicantText("Preview unavailable. Retake the photo if you’re unsure about its quality.",
                        "Aperçu indisponible. Reprenez la photo si vous doutez de sa qualité."))
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(applicantText("Done", "Terminé")) } },
        dismissButton = onRetake?.let { retake ->
            { TextButton(onClick = retake) { Text(applicantText("Retake", "Reprendre")) } }
        },
    )
}

@Composable
internal fun verificationPhotoLabel(kind: String): String = when (kind) {
    "IDENTITY_PHOTO" -> applicantText("Identity document", "Pièce d’identité")
    "DRIVING_LICENCE" -> applicantText("Driving licence", "Permis de conduire")
    "VEHICLE_DOCUMENT" -> applicantText("Vehicle document", "Justificatif du véhicule")
    "PROFILE_PHOTO" -> applicantText("Profile photo", "Photo de profil")
    else -> applicantText("Requested photo", "Photo demandée")
}

@Composable
private fun verificationPhotoHint(kind: String, vehicleType: String?): String = when (kind) {
    "IDENTITY_PHOTO" -> applicantText("Photo side of your ID or the photo page of your passport.", "Face avec photo de votre pièce d’identité ou page photo de votre passeport.")
    "DRIVING_LICENCE" -> applicantText("Show your name and licence details.", "Montrez votre nom et les informations du permis.")
    "VEHICLE_DOCUMENT" -> applicantText("Show the document that identifies the vehicle you’ll use.", "Montrez le document qui identifie le véhicule utilisé.")
    "PROFILE_PHOTO" -> if (vehicleType.equals("Moto", ignoreCase = true) || vehicleType.equals("Bicycle", ignoreCase = true)) {
        applicantText("Wear your helmet and keep your face visible.", "Portez votre casque et gardez le visage visible.")
    } else applicantText("Take a clear photo of your face.", "Prenez une photo nette de votre visage.")
    else -> applicantText("Capture it clearly with the camera.", "Photographiez-la clairement avec la caméra.")
}

@Composable
internal fun RiderApplicationCameraResult.message(): String? = when (this) {
    RiderApplicationCameraResult.PermissionDenied -> applicantText("Allow camera access in your phone settings, then try again.", "Autorisez la caméra dans les réglages du téléphone, puis réessayez.")
    RiderApplicationCameraResult.Unavailable -> applicantText("A camera isn’t available on this device. Try a device with a working camera.", "La caméra est indisponible sur cet appareil. Utilisez un appareil équipé d’une caméra fonctionnelle.")
    RiderApplicationCameraResult.TooLarge -> applicantText("The photo couldn’t be reduced enough. Retake it in clear light.", "La photo n’a pas pu être suffisamment réduite. Reprenez-la avec un bon éclairage.")
    RiderApplicationCameraResult.Failed -> applicantText("Couldn’t capture this photo. Open the camera and try again.", "Impossible de prendre cette photo. Rouvrez la caméra et réessayez.")
    RiderApplicationCameraResult.Cancelled, is RiderApplicationCameraResult.Captured -> null
}
