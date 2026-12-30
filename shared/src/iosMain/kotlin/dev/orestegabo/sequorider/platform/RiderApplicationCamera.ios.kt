package dev.orestegabo.sequorider.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.window.DialogProperties
import kotlin.coroutines.resume
import kotlin.math.roundToInt
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.autoreleasepool
import kotlinx.cinterop.readBytes
import kotlinx.cinterop.useContents
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import platform.AVFoundation.AVAuthorizationStatusAuthorized
import platform.AVFoundation.AVAuthorizationStatusNotDetermined
import platform.AVFoundation.AVCaptureDevice
import platform.AVFoundation.AVMediaTypeVideo
import platform.AVFoundation.authorizationStatusForMediaType
import platform.AVFoundation.requestAccessForMediaType
import platform.CoreGraphics.CGRectMake
import platform.CoreGraphics.CGSizeMake
import org.jetbrains.compose.resources.decodeToImageBitmap
import platform.Foundation.NSData
import platform.Foundation.create
import platform.UIKit.UIApplication
import platform.UIKit.UIGraphicsImageRenderer
import platform.UIKit.UIGraphicsImageRendererFormat
import platform.UIKit.UIGraphicsImageRendererFormatRangeStandard
import platform.UIKit.UIImage
import platform.UIKit.UIImageJPEGRepresentation
import platform.UIKit.UIImagePickerController
import platform.UIKit.UIImagePickerControllerDelegateProtocol
import platform.UIKit.UIImagePickerControllerOriginalImage
import platform.UIKit.UIImagePickerControllerSourceType
import platform.UIKit.UIModalPresentationFullScreen
import platform.UIKit.UINavigationControllerDelegateProtocol
import platform.UIKit.UISceneActivationStateForegroundActive
import platform.UIKit.UIViewController
import platform.UIKit.UIWindow
import platform.UIKit.UIWindowScene
import platform.UIKit.endEditing
import platform.UniformTypeIdentifiers.UTTypeImage
import platform.darwin.NSObject

@Composable
internal actual fun rememberRiderApplicationCamera(
    captureHint: String?,
    onResult: (RiderApplicationCameraResult) -> Unit,
): () -> Unit {
    val result = rememberUpdatedState(onResult)
    val scope = rememberCoroutineScope()
    val camera = remember(scope) { IosApplicationCamera(scope) { result.value(it) } }
    DisposableEffect(camera) { onDispose(camera::dispose) }
    return camera::open
}

@OptIn(ExperimentalForeignApi::class)
private class IosApplicationCamera(
    private val scope: CoroutineScope,
    private val onResult: (RiderApplicationCameraResult) -> Unit,
) : NSObject(), UIImagePickerControllerDelegateProtocol, UINavigationControllerDelegateProtocol {
    private var activePicker: UIImagePickerController? = null
    private var busy = false
    private var disposed = false

    fun open() {
        if (busy || disposed) return
        busy = true
        scope.launch(Dispatchers.Main.immediate) {
            val source = UIImagePickerControllerSourceType.UIImagePickerControllerSourceTypeCamera
            if (!UIImagePickerController.isSourceTypeAvailable(source)) {
                finish(RiderApplicationCameraResult.Unavailable)
                return@launch
            }
            val permission = when (AVCaptureDevice.authorizationStatusForMediaType(AVMediaTypeVideo)) {
                AVAuthorizationStatusAuthorized -> true
                AVAuthorizationStatusNotDetermined -> awaitCameraPermission()
                else -> false
            }
            if (disposed) return@launch
            if (!permission) {
                finish(RiderApplicationCameraResult.PermissionDenied)
                return@launch
            }
            val presenter = riderCameraPresenter()
            if (presenter == null) {
                finish(RiderApplicationCameraResult.Unavailable)
                return@launch
            }
            presenter.view.endEditing(true)
            val picker = UIImagePickerController().apply {
                sourceType = source
                mediaTypes = listOf(UTTypeImage.identifier)
                modalPresentationStyle = UIModalPresentationFullScreen
                allowsEditing = false
                delegate = this@IosApplicationCamera
            }
            activePicker = picker
            presenter.presentViewController(picker, animated = true, completion = null)
        }
    }

    override fun imagePickerController(
        picker: UIImagePickerController,
        didFinishPickingMediaWithInfo: Map<Any?, *>,
    ) {
        if (picker != activePicker) return
        val image = didFinishPickingMediaWithInfo[UIImagePickerControllerOriginalImage] as? UIImage
        dismissPicker {
            if (image == null) {
                finish(RiderApplicationCameraResult.Failed)
            } else {
                scope.launch {
                    val result = try {
                        withContext(Dispatchers.Default) { encodeRiderCameraImage(image) }
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        RiderApplicationCameraResult.Failed
                    }
                    finish(result)
                }
            }
        }
    }

    override fun imagePickerControllerDidCancel(picker: UIImagePickerController) {
        if (picker == activePicker) dismissPicker { finish(RiderApplicationCameraResult.Cancelled) }
    }

    fun dispose() {
        disposed = true
        dismissPicker()
    }

    private fun dismissPicker(completion: (() -> Unit)? = null) {
        val picker = activePicker ?: return
        activePicker = null
        picker.delegate = null
        picker.dismissViewControllerAnimated(!disposed) {
            if (!disposed) completion?.invoke()
        }
    }

    private fun finish(result: RiderApplicationCameraResult) {
        busy = false
        if (!disposed) onResult(result)
    }
}

private suspend fun awaitCameraPermission(): Boolean = suspendCancellableCoroutine { continuation ->
    AVCaptureDevice.requestAccessForMediaType(AVMediaTypeVideo) { granted ->
        if (continuation.isActive) continuation.resume(granted)
    }
}

private fun riderCameraPresenter(): UIViewController? {
    val application = UIApplication.sharedApplication
    val window = application.connectedScenes.filterIsInstance<UIWindowScene>()
        .filter { it.activationState == UISceneActivationStateForegroundActive }
        .flatMap { scene -> scene.windows.filterIsInstance<UIWindow>() }
        .firstOrNull { it.isKeyWindow() } ?: application.keyWindow
    var controller = window?.rootViewController ?: return null
    while (true) {
        controller = controller.presentedViewController ?: return controller.takeIf { it.viewIfLoaded?.window != null }
    }
}

@OptIn(BetaInteropApi::class, ExperimentalForeignApi::class)
private fun encodeRiderCameraImage(image: UIImage): RiderApplicationCameraResult = autoreleasepool {
    val (width, height) = image.size.useContents { width * image.scale to height * image.scale }
    if (width <= 0 || height <= 0 || !width.isFinite() || !height.isFinite()) {
        return@autoreleasepool RiderApplicationCameraResult.Failed
    }
    val sourceEdge = maxOf(width, height)
    val data = compactRiderCameraJpeg(
        sourceEdge = sourceEdge.roundToInt(),
        render = { edge -> renderRiderCameraImage(image, width, height, edge) },
        encode = { frame, quality ->
            UIImageJPEGRepresentation(frame, quality / 100.0) ?: return@autoreleasepool RiderApplicationCameraResult.Failed
        },
        byteCount = { it.length.toLong() },
    ) ?: return@autoreleasepool RiderApplicationCameraResult.TooLarge
    val jpeg = data.bytes?.readBytes(data.length.toInt()) ?: return@autoreleasepool RiderApplicationCameraResult.Failed
    riderCameraDocument(jpeg)
}

internal actual fun riderVerificationPreviewProperties(): DialogProperties = DialogProperties()

@Composable
internal actual fun rememberRiderApplicationPhotoPreview(document: RiderApplicationDocument): ImageBitmap? {
    val preview by produceState<ImageBitmap?>(null, document) {
        value = withContext(Dispatchers.Default) { riderCameraThumbnail(document) }
    }
    return preview
}

@OptIn(BetaInteropApi::class, ExperimentalForeignApi::class)
private fun riderCameraThumbnail(document: RiderApplicationDocument): ImageBitmap? = autoreleasepool {
    if (!document.isRiderCameraJpeg()) return@autoreleasepool null
    val bytes = document.bytes
    runCatching {
        val data = bytes.usePinned { NSData.create(bytes = it.addressOf(0), length = bytes.size.toULong()) }
        val image = UIImage(data = data)
        val (width, height) = image.size.useContents { width * image.scale to height * image.scale }
        if (width <= 0 || height <= 0 || maxOf(width, height) > 2000) return@autoreleasepool null
        val thumbnail = renderRiderCameraImage(image, width, height, edge = 1100)
        val jpeg = UIImageJPEGRepresentation(thumbnail, 0.9) ?: return@autoreleasepool null
        jpeg.bytes?.readBytes(jpeg.length.toInt())?.decodeToImageBitmap()
    }.getOrNull()
}

@OptIn(ExperimentalForeignApi::class)
private fun renderRiderCameraImage(image: UIImage, width: Double, height: Double, edge: Int): UIImage {
    val ratio = minOf(1.0, edge / maxOf(width, height))
    val scaledWidth = (width * ratio).roundToInt().coerceAtLeast(1).toDouble()
    val scaledHeight = (height * ratio).roundToInt().coerceAtLeast(1).toDouble()
    val format = UIGraphicsImageRendererFormat().apply {
        scale = 1.0
        opaque = true
        preferredRange = UIGraphicsImageRendererFormatRangeStandard
    }
    // UIKit draws the oriented pixels into a fresh bitmap, without the source EXIF data.
    return UIGraphicsImageRenderer(size = CGSizeMake(scaledWidth, scaledHeight), format = format).imageWithActions {
        image.drawInRect(CGRectMake(0.0, 0.0, scaledWidth, scaledHeight))
    }
}
