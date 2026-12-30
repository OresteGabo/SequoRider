package dev.orestegabo.sequorider.feature.auth

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import dev.orestegabo.sequorider.ui.components.RiderActionButton
import dev.orestegabo.sequo.design.SequoDesign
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
import dev.orestegabo.sequorider.ui.chrome.riderClipboardIcon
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
    applicantName: String? = null,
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
    val allPhotosCaptured = requiredKinds.isNotEmpty() && orderedPhotos.size == requiredKinds.size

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
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                VerificationProgress(orderedPhotos.size, requiredKinds.size)
                Column(
                    Modifier.padding(vertical = 3.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    ApplicantTitle(applicantText("Become a Sequo Rider", "Devenez Rider Sequo"))
                    Text(
                        applicantText(
                            "Take clear photos of your documents so our team can verify your account.",
                            "Prenez des photos nettes de vos documents pour que notre équipe puisse vérifier votre compte.",
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                    )
                }
                VerificationProfileCard(applicantName, vehicleType)
                requiredKinds.forEach { kind ->
                    VerificationPhotoRow(
                        kind = kind,
                        vehicleType = vehicleType,
                        hasPhoto = photos.containsKey(kind),
                        enabled = enabled,
                        onOpen = { if (photos.containsKey(kind)) previewKind = kind else openCamera(kind) },
                        onCapture = { openCamera(kind) },
                    )
                }
                if (cameraBusy) Text(applicantText("Opening camera…", "Ouverture de la caméra…"), style = MaterialTheme.typography.bodySmall)
                ApplicantFeedback(cameraProblem?.message())
                if (!isSending) ApplicantFeedback(problem?.message())
                VerificationPhotoTips()
            }
            HorizontalDivider(color = colors.outlineVariant)
            Surface(color = colors.background) {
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
                        enabled = enabled && allPhotosCaptured,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            disabledContainerColor = colors.primary.copy(alpha = 0.45f),
                            disabledContentColor = colors.onPrimary,
                        ),
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                if (isSending) applicantText("Sending photos…", "Envoi des photos…")
                                else applicantText("Submit for review", "Envoyer pour examen"),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center,
                            )
                            if (!allPhotosCaptured && !isSending) {
                                Text(
                                    applicantText("Capture the remaining photos to submit", "Prenez les photos restantes pour envoyer le dossier"),
                                    style = MaterialTheme.typography.bodySmall,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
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
    val colors = MaterialTheme.colorScheme
    Column {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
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
                Box(
                    Modifier.size(32.dp).background(colors.surfaceContainer, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        RiderSettingsIcons.Help,
                        applicantText("Verification help", "Aide à la vérification"),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
        HorizontalDivider(color = colors.outlineVariant)
    }
}

@Composable
private fun VerificationProgress(captured: Int, required: Int) {
    val colors = MaterialTheme.colorScheme
    val currentStep = applicantText("Current step", "Étape en cours")
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            applicantText("STEP 2 OF 3 · DOCUMENT PHOTOS", "ÉTAPE 2 SUR 3 · PHOTOS DES DOCUMENTS"),
            color = colors.onSurfaceVariant,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
        )
        Box {
            Canvas(Modifier.fillMaxWidth().height(18.dp).clearAndSetSemantics {}) {
                val lineInset = 12.dp.toPx()
                val centerY = size.height / 2f
                drawLine(colors.primary, Offset(lineInset, centerY), Offset(size.width / 2f, centerY), 2.dp.toPx(), StrokeCap.Round)
                drawLine(colors.outlineVariant, Offset(size.width / 2f, centerY), Offset(size.width - lineInset, centerY), 2.dp.toPx(), StrokeCap.Round)
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Box(Modifier.size(18.dp).background(colors.primary, CircleShape), contentAlignment = Alignment.Center) {
                        Icon(RiderMissionIcons.Check, contentDescription = null, modifier = Modifier.size(14.dp), tint = colors.onPrimary)
                    }
                    Text(
                        applicantText("Profile", "Profil"),
                        color = colors.primary,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Column(
                    Modifier.weight(1f).semantics { stateDescription = currentStep },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Box(
                        Modifier.size(18.dp).background(colors.primaryContainer, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(Modifier.size(11.dp).background(colors.primary, CircleShape))
                    }
                    Text(applicantText("Photos", "Photos"), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        applicantText("$captured of $required captured", "$captured photos sur $required"),
                        color = colors.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                    )
                }
                Column(
                    Modifier.weight(1f),
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Box(
                        Modifier.size(18.dp)
                            .background(colors.background, CircleShape)
                            .border(2.dp, colors.outlineVariant, CircleShape),
                    )
                    Text(
                        applicantText("Review", "Examen"),
                        color = colors.onSurfaceVariant,
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        }
    }
}

@Composable
private fun VerificationProfileCard(applicantName: String?, vehicleType: String?) {
    val colors = MaterialTheme.colorScheme
    val vehicle = RiderApplicantVehicle.entries.firstOrNull { it.name.equals(vehicleType, ignoreCase = true) }
    val summary = listOfNotNull(applicantName?.takeIf(String::isNotBlank), vehicle?.label()).joinToString(" · ")
    RiderCard(elevation = 1.dp) {
        Row(
            Modifier.fillMaxWidth().padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            VerificationIcon(RiderMissionIcons.Check, round = true)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    applicantText("Personal information", "Informations personnelles"),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    summary.ifEmpty { applicantText("Profile information saved", "Informations du profil enregistrées") },
                    color = colors.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Surface(shape = CircleShape, color = colors.primaryContainer, contentColor = colors.onPrimaryContainer) {
                Text(
                    applicantText("Saved", "Enregistré"),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
private fun VerificationPhotoRow(
    kind: String,
    vehicleType: String?,
    hasPhoto: Boolean,
    enabled: Boolean,
    onOpen: () -> Unit,
    onCapture: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val icon = if (hasPhoto) RiderMissionIcons.Check else when (kind) {
        "PROFILE_PHOTO" -> RiderSection.Account.navigationIcon()
        "DRIVING_LICENCE" -> RiderMissionIcons.Wheel
        "VEHICLE_DOCUMENT" -> riderClipboardIcon
        else -> RiderSettingsIcons.Shield
    }
    val title = when (kind) {
        "IDENTITY_PHOTO" -> applicantText("Identity document (ID or passport)", "Pièce d’identité (CNI ou passeport)")
        "VEHICLE_DOCUMENT" -> applicantText("Vehicle document (carte grise)", "Justificatif du véhicule (carte grise)")
        else -> verificationPhotoLabel(kind)
    }
    val action = if (hasPhoto) applicantText("Retake", "Reprendre") else applicantText("Add", "Ajouter")
    val view = applicantText("View photo", "Voir la photo")
    val addDocument = applicantText("Add photo for $title", "Ajouter la photo · $title")
    val retakeDocument = applicantText("Retake photo for $title", "Reprendre la photo · $title")
    RiderCard(elevation = 1.dp) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                Modifier.weight(1f).heightIn(min = SequoDesign.ControlHeight)
                    .clickable(enabled = enabled, onClickLabel = if (hasPhoto) view else addDocument, onClick = onOpen),
                horizontalArrangement = Arrangement.spacedBy(9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                VerificationIcon(icon, round = false)
                Column(Modifier.weight(1f).padding(vertical = 3.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(
                        if (hasPhoto) view else verificationPhotoHint(kind, vehicleType),
                        color = if (hasPhoto) colors.primary else colors.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            Button(
                onClick = onCapture,
                enabled = enabled,
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier.semantics { contentDescription = if (hasPhoto) retakeDocument else addDocument },
            ) {
                if (!hasPhoto) {
                    Text("+", Modifier.padding(end = 4.dp).clearAndSetSemantics {}, style = MaterialTheme.typography.titleSmall)
                }
                Text(action, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun VerificationIcon(icon: ImageVector, round: Boolean) {
    val colors = MaterialTheme.colorScheme
    Box(
        Modifier.size(37.dp).background(
            if (round) colors.primaryContainer else colors.surfaceContainerLow,
            if (round) CircleShape else MaterialTheme.shapes.small,
        ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(21.dp), tint = colors.primary)
    }
}

@Composable
private fun VerificationPhotoTips() {
    val colors = MaterialTheme.colorScheme
    val label = applicantText("Photo tips", "Conseils pour les photos")
    val tip = applicantText(
        "Use good lighting. Keep documents uncropped, readable and free of glare.",
        "Utilisez un bon éclairage. Gardez les documents entiers, lisibles et sans reflets.",
    )
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = colors.tertiaryContainer.copy(alpha = 0.4f),
        contentColor = colors.onSurface,
    ) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(RiderMissionIcons.Bolt, contentDescription = null, modifier = Modifier.size(17.dp), tint = colors.tertiary)
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(label) }
                    append(" · ")
                    append(tip)
                },
                style = MaterialTheme.typography.bodySmall,
            )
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
    "DRIVING_LICENCE" -> applicantText("Show your name and licence details on the front.", "Montrez votre nom et les informations au recto du permis.")
    "VEHICLE_DOCUMENT" -> applicantText("Show the registration or document that identifies your vehicle.", "Photographiez la carte grise ou le justificatif qui identifie le véhicule.")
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
