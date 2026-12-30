package dev.orestegabo.sequorider.ui.route

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.orestegabo.sequorider.feature.auth.RiderVerificationPhotoPreview
import dev.orestegabo.sequorider.feature.auth.applicantText
import dev.orestegabo.sequorider.feature.auth.message
import dev.orestegabo.sequorider.platform.RiderApplicationCameraResult
import dev.orestegabo.sequorider.platform.RiderApplicationDocument
import dev.orestegabo.sequorider.platform.rememberRiderApplicationCamera
import dev.orestegabo.sequorider.ui.missions.RiderMissionIcons
import dev.orestegabo.sequorider.ui.missions.missionAccent

@Composable
internal fun RiderIncidentPhotoField(
    photo: RiderApplicationDocument?,
    onPhotoChange: (RiderApplicationDocument?) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onCaptureInProgress: (Boolean) -> Unit = {},
) {
    var captureInProgress by remember { mutableStateOf(false) }
    var cameraProblem by remember { mutableStateOf<RiderApplicationCameraResult?>(null) }
    var previewOpen by remember(photo) { mutableStateOf(false) }
    val reportCapture by rememberUpdatedState(onCaptureInProgress)
    val colors = MaterialTheme.colorScheme
    val accent = if (enabled) missionAccent() else colors.onSurfaceVariant
    val openCamera = rememberRiderApplicationCamera(
        captureHint = applicantText(
            "Frame the parcel or delivery location and keep people out of the photo.",
            "Cadrez le colis ou le lieu de livraison en évitant de photographier des personnes.",
        ),
    ) { result ->
        if (enabled) {
            when (result) {
                is RiderApplicationCameraResult.Captured -> onPhotoChange(result.document)
                RiderApplicationCameraResult.Cancelled -> Unit
                else -> cameraProblem = result
            }
        }
        captureInProgress = false
        reportCapture(false)
    }
    DisposableEffect(Unit) {
        onDispose { if (captureInProgress) reportCapture(false) }
    }

    fun startCapture() {
        if (!enabled || captureInProgress) return
        previewOpen = false
        cameraProblem = null
        captureInProgress = true
        reportCapture(true)
        openCamera()
    }

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            applicantText("Photo evidence (optional)", "Photo de l’incident (facultative)"),
            style = MaterialTheme.typography.titleSmall,
        )
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = colors.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth(),
        ) {
            val outline = colors.outline.copy(alpha = if (enabled) 0.6f else 0.35f)
            Column(
                modifier = Modifier.fillMaxWidth()
                    .drawWithCache {
                        val width = 1.dp.toPx()
                        val inset = width / 2
                        val pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))
                        onDrawBehind {
                            drawRoundRect(
                                color = outline,
                                topLeft = Offset(inset, inset),
                                size = Size(size.width - width, size.height - width),
                                cornerRadius = CornerRadius(12.dp.toPx()),
                                style = Stroke(width, pathEffect = pathEffect),
                            )
                        }
                    }
                    .clickable(enabled = enabled && !captureInProgress, role = Role.Button) {
                        if (photo == null) startCapture() else previewOpen = true
                    }
                    .heightIn(min = 70.dp)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    Icon(
                        if (photo == null) RiderMissionIcons.Camera else RiderMissionIcons.Check,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        when {
                            captureInProgress -> applicantText("Opening camera…", "Ouverture de l’appareil photo…")
                            photo != null -> applicantText("Preview incident photo", "Voir la photo de l’incident")
                            else -> applicantText("Take a photo on site", "Prendre une photo sur place")
                        },
                        color = accent,
                        style = MaterialTheme.typography.titleSmall,
                    )
                }
                if (photo == null) {
                    Text(
                        applicantText("Parcel or delivery location", "Le colis ou le lieu de livraison"),
                        color = colors.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
        if (photo != null) {
            TextButton(
                onClick = {
                    previewOpen = false
                    cameraProblem = null
                    onPhotoChange(null)
                },
                enabled = enabled && !captureInProgress,
            ) {
                Text(applicantText("Remove photo", "Retirer la photo"))
            }
        }
        cameraProblem?.message()?.let { message ->
            Text(
                message,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                color = colors.error,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }

    if (photo != null && previewOpen) {
        RiderVerificationPhotoPreview(
            document = photo,
            title = applicantText("Captured incident photo", "Photo de l’incident"),
            onDismiss = { previewOpen = false },
            onRetake = { startCapture() }.takeIf { enabled && !captureInProgress },
        )
    }
}
