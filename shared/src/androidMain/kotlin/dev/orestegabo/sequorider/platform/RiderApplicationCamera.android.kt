package dev.orestegabo.sequorider.platform

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageFormat
import android.graphics.Matrix
import android.util.Size
import android.view.Surface as AndroidSurface
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.CameraState
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.lifecycle.awaitInstance
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Observer
import androidx.lifecycle.compose.LocalLifecycleOwner
import dev.orestegabo.sequo.design.SequoActionButton
import dev.orestegabo.sequo.design.SequoOutlineButton
import dev.orestegabo.sequorider.feature.auth.applicantText
import dev.orestegabo.sequorider.feature.settings.RiderSettingsIcons
import java.io.ByteArrayOutputStream
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asExecutor
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.withContext

@Composable
internal actual fun rememberRiderApplicationCamera(
    captureHint: String?,
    onResult: (RiderApplicationCameraResult) -> Unit,
): () -> Unit {
    var open by remember { mutableStateOf(false) }
    val result = rememberUpdatedState(onResult)
    if (open) {
        fun finish(value: RiderApplicationCameraResult) {
            if (!open) return
            open = false
            result.value(value)
        }
        Dialog(
            onDismissRequest = { finish(RiderApplicationCameraResult.Cancelled) },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                dismissOnClickOutside = false,
                securePolicy = SecureFlagPolicy.SecureOn,
                decorFitsSystemWindows = false,
            ),
        ) {
            RiderCameraDialog(captureHint, ::finish)
        }
    }
    return { open = true }
}

@Composable
private fun RiderCameraDialog(captureHint: String?, onResult: (RiderApplicationCameraResult) -> Unit) {
    val context = LocalContext.current
    val manager = context.packageManager
    val backAvailable = remember(manager) { manager.hasSystemFeature(PackageManager.FEATURE_CAMERA) }
    val frontAvailable = remember(manager) { manager.hasSystemFeature(PackageManager.FEATURE_CAMERA_FRONT) }
    var permission by remember(context) { mutableStateOf(context.hasRiderCameraPermission()) }
    var useFront by remember { mutableStateOf(!backAvailable && frontAvailable) }
    var frame by remember { mutableStateOf<RiderApplicationDocument?>(null) }
    var captureAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var capturing by remember { mutableStateOf(false) }
    val requestPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        permission = granted
        if (!granted) onResult(RiderApplicationCameraResult.PermissionDenied)
    }
    LaunchedEffect(backAvailable, frontAvailable) {
        when {
            !backAvailable && !frontAvailable -> onResult(RiderApplicationCameraResult.Unavailable)
            !permission -> {
                try {
                    requestPermission.launch(Manifest.permission.CAMERA)
                } catch (_: IllegalStateException) {
                    onResult(RiderApplicationCameraResult.Unavailable)
                }
            }
        }
    }

    Surface(Modifier.fillMaxSize(), color = Color.Black, contentColor = Color.White) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { onResult(RiderApplicationCameraResult.Cancelled) }) {
                    Icon(RiderSettingsIcons.Close, applicantText("Close camera", "Fermer l’appareil photo"))
                }
                Text(
                    if (frame == null) applicantText("Take a photo", "Prendre une photo")
                    else applicantText("Review photo", "Vérifier la photo"),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleLarge,
                )
                if (permission && frame == null && backAvailable && frontAvailable) {
                    IconButton(onClick = {
                        captureAction = null
                        useFront = !useFront
                    }, enabled = !capturing) {
                        Icon(RiderSettingsIcons.Refresh, applicantText("Switch camera", "Changer de caméra"))
                    }
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                val photo = frame
                if (photo != null) {
                    val preview = rememberRiderApplicationPhotoPreview(photo)
                    if (preview != null) {
                        Image(preview, applicantText("Captured photo", "Photo prise"), Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                    } else {
                        Text(applicantText("Preparing preview…", "Préparation de l’aperçu…"))
                    }
                } else if (permission) {
                    RiderCameraPreview(
                        useFront = useFront,
                        onCaptureAvailable = { captureAction = it },
                        onResult = { result ->
                            captureAction = null
                            capturing = false
                            if (result is RiderApplicationCameraResult.Captured) frame = result.document else onResult(result)
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val photo = frame
                if (photo != null) {
                    Text(
                        applicantText("Check that the photo is sharp before using it.", "Vérifiez que la photo est nette avant de l’utiliser."),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SequoOutlineButton(onClick = { frame = null }, modifier = Modifier.weight(1f)) {
                            Text(applicantText("Retake", "Reprendre"), color = Color.White)
                        }
                        SequoActionButton(onClick = { onResult(RiderApplicationCameraResult.Captured(photo)) }, modifier = Modifier.weight(1f)) {
                            Text(applicantText("Use photo", "Utiliser la photo"))
                        }
                    }
                } else {
                    Text(
                        captureHint ?: applicantText(
                            "Keep the document or face in frame. Avoid glare.",
                            "Cadrez le document ou le visage et évitez les reflets.",
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    SequoActionButton(
                        modifier = Modifier.fillMaxWidth(), enabled = captureAction != null && !capturing,
                        onClick = {
                            captureAction?.let { takePhoto ->
                                capturing = true
                                takePhoto()
                            }
                        },
                    ) {
                        if (capturing) CircularProgressIndicator(Modifier.padding(end = 8.dp).size(18.dp), color = Color.White, strokeWidth = 2.dp)
                        Text(applicantText("Take photo", "Prendre la photo"))
                    }
                }
            }
        }
    }
}

@Composable
private fun RiderCameraPreview(
    useFront: Boolean,
    onCaptureAvailable: ((() -> Unit)?) -> Unit,
    onResult: (RiderApplicationCameraResult) -> Unit,
    modifier: Modifier,
) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val currentResult = rememberUpdatedState(onResult)
    val currentAvailability = rememberUpdatedState(onCaptureAvailable)
    val live = remember(context, owner, useFront) { AtomicBoolean(true) }
    DisposableEffect(live) { onDispose { live.set(false) } }
    val view = remember(context) {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FIT_CENTER
            setBackgroundColor(android.graphics.Color.BLACK)
        }
    }
    AndroidView(factory = { view }, modifier = modifier)
    LaunchedEffect(context, owner, view, useFront) {
        val main = ContextCompat.getMainExecutor(context)
        val worker = Dispatchers.Default.asExecutor()
        val capture = ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
            .setResolutionSelector(
                ResolutionSelector.Builder().setResolutionStrategy(
                    ResolutionStrategy(Size(2000, 1500), ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER),
                ).build(),
            )
            .build()
        val preview = Preview.Builder().build()
        val selector = if (useFront) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
        var provider: ProcessCameraProvider? = null
        var camera: Camera? = null
        val observer = Observer<CameraState> { state ->
            if (live.get() && state.error != null) {
                currentResult.value(if (context.hasRiderCameraPermission()) RiderApplicationCameraResult.Unavailable else RiderApplicationCameraResult.PermissionDenied)
            }
        }
        try {
            val cameraProvider = ProcessCameraProvider.awaitInstance(context.applicationContext)
            provider = cameraProvider
            preview.setSurfaceProvider(view.surfaceProvider)
            camera = cameraProvider.bindToLifecycle(owner, selector, preview, capture)
            camera.cameraInfo.cameraState.observe(owner, observer)
            currentAvailability.value {
                capture.targetRotation = view.display?.rotation ?: AndroidSurface.ROTATION_0
                try {
                    capture.takePicture(worker, object : ImageCapture.OnImageCapturedCallback() {
                        override fun onCaptureSuccess(image: ImageProxy) {
                            val result = try {
                                if (live.get()) encodeRiderCameraCapture(image) else RiderApplicationCameraResult.Cancelled
                            } catch (_: Exception) {
                                RiderApplicationCameraResult.Failed
                            } finally {
                                image.close()
                            }
                            main.execute { if (live.get()) currentResult.value(result) }
                        }
                        override fun onError(exception: ImageCaptureException) {
                            main.execute { if (live.get()) currentResult.value(RiderApplicationCameraResult.Failed) }
                        }
                    })
                } catch (_: Exception) {
                    if (live.get()) currentResult.value(RiderApplicationCameraResult.Failed)
                }
            }
            awaitCancellation()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            if (live.get()) {
                currentResult.value(if (context.hasRiderCameraPermission()) RiderApplicationCameraResult.Unavailable else RiderApplicationCameraResult.PermissionDenied)
            }
        } finally {
            live.set(false)
            camera?.cameraInfo?.cameraState?.removeObserver(observer)
            provider?.unbind(preview, capture)
        }
    }
}

internal actual fun riderVerificationPreviewProperties(): DialogProperties =
    DialogProperties(securePolicy = SecureFlagPolicy.SecureOn)

@Composable
internal actual fun rememberRiderApplicationPhotoPreview(document: RiderApplicationDocument): ImageBitmap? {
    val preview by produceState<ImageBitmap?>(null, document) {
        value = withContext(Dispatchers.Default) {
            if (!document.isRiderCameraJpeg()) null else decodeCameraBitmap(document.bytes, targetEdge = 1100, hardLimit = true)?.asImageBitmap()
        }
    }
    return preview
}

private fun Context.hasRiderCameraPermission(): Boolean =
    ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

private fun encodeRiderCameraCapture(image: ImageProxy): RiderApplicationCameraResult {
    if (image.format != ImageFormat.JPEG) return RiderApplicationCameraResult.Failed
    val buffer = image.planes.singleOrNull()?.buffer?.asReadOnlyBuffer() ?: return RiderApplicationCameraResult.Failed
    if (buffer.remaining() !in 1..MaxRiderCameraInputBytes) return RiderApplicationCameraResult.TooLarge
    val bytes = ByteArray(buffer.remaining()).also { buffer.get(it) }
    val decoded = decodeCameraBitmap(bytes, targetEdge = 2000) ?: return RiderApplicationCameraResult.Failed
    val rotation = image.imageInfo.rotationDegrees
    val bitmap = if (rotation == 0) decoded else try {
        val matrix = Matrix().apply { setRotate(rotation.toFloat()) }
        Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
    } finally {
        decoded.recycle()
    }
    return try {
        val fullEdge = maxOf(bitmap.width, bitmap.height)
        // Bitmap re-encoding writes just the rendered pixels, without the source EXIF metadata.
        val jpeg = compactRiderCameraJpeg(
            sourceEdge = fullEdge,
            render = { edge ->
                if (edge == fullEdge) bitmap else {
                    val ratio = edge.toDouble() / fullEdge
                    Bitmap.createScaledBitmap(
                        bitmap,
                        (bitmap.width * ratio).roundToInt().coerceAtLeast(1),
                        (bitmap.height * ratio).roundToInt().coerceAtLeast(1),
                        true,
                    )
                }
            },
            encode = { frame, quality ->
                ByteArrayOutputStream().use { output ->
                    if (!frame.compress(Bitmap.CompressFormat.JPEG, quality, output)) return RiderApplicationCameraResult.Failed
                    output.toByteArray()
                }
            },
            byteCount = { it.size.toLong() },
            release = { if (it !== bitmap) it.recycle() },
        ) ?: return RiderApplicationCameraResult.TooLarge
        riderCameraDocument(jpeg)
    } finally {
        bitmap.recycle()
    }
}

private fun decodeCameraBitmap(bytes: ByteArray, targetEdge: Int, hardLimit: Boolean = false): Bitmap? {
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
    val edge = maxOf(options.outWidth, options.outHeight)
    if (options.outWidth < 1 || options.outHeight < 1 || edge > 16000) return null
    options.inSampleSize = 1
    val decodedEdgeLimit = if (hardLimit) targetEdge else targetEdge * 2
    while (edge / options.inSampleSize > decodedEdgeLimit) options.inSampleSize *= 2
    options.inJustDecodeBounds = false
    options.inPreferredConfig = Bitmap.Config.ARGB_8888
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
}

private const val MaxRiderCameraInputBytes = 20 * 1024 * 1024
