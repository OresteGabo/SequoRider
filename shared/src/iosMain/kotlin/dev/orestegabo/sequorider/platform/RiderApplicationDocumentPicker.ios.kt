package dev.orestegabo.sequorider.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import platform.Foundation.NSFileCoordinator
import platform.Foundation.NSURL
import platform.UIKit.UIApplication
import platform.UIKit.UIDocumentPickerDelegateProtocol
import platform.UIKit.UIDocumentPickerViewController
import platform.UIKit.UISceneActivationStateForegroundActive
import platform.UIKit.UIViewController
import platform.UIKit.UIWindow
import platform.UIKit.UIWindowScene
import platform.UniformTypeIdentifiers.UTTypeJPEG
import platform.UniformTypeIdentifiers.UTTypePDF
import platform.UniformTypeIdentifiers.UTTypePNG
import platform.darwin.NSObject
import platform.posix.fclose
import platform.posix.ferror
import platform.posix.fopen
import platform.posix.fread

@Composable
internal actual fun rememberRiderApplicationDocumentPicker(
    onResult: (RiderApplicationDocumentResult) -> Unit,
): () -> Unit {
    val scope = rememberCoroutineScope()
    val resultHandler by rememberUpdatedState(onResult)
    val picker = remember { IosRiderApplicationDocumentPicker(scope) { resultHandler(it) } }
    DisposableEffect(picker) { onDispose(picker::dispose) }
    return picker::open
}

@OptIn(ExperimentalForeignApi::class)
private class IosRiderApplicationDocumentPicker(
    private val scope: CoroutineScope,
    private val onResult: (RiderApplicationDocumentResult) -> Unit,
) : NSObject(), UIDocumentPickerDelegateProtocol {
    private var activePicker: UIDocumentPickerViewController? = null
    private var reading = false

    fun open() {
        if (activePicker != null || reading) return
        val presenter = documentPickerPresenter()
        if (presenter == null) {
            onResult(RiderApplicationDocumentResult.Failed)
            return
        }
        val picker = UIDocumentPickerViewController(
            forOpeningContentTypes = listOf(UTTypePDF, UTTypeJPEG, UTTypePNG),
            asCopy = false,
        )
        picker.delegate = this
        activePicker = picker
        presenter.presentViewController(picker, animated = true, completion = null)
    }

    override fun documentPicker(controller: UIDocumentPickerViewController, didPickDocumentsAtURLs: List<*>) {
        if (controller != activePicker) return
        activePicker = null
        val url = didPickDocumentsAtURLs.singleOrNull() as? NSURL
        if (url == null) {
            onResult(RiderApplicationDocumentResult.Failed)
            return
        }
        reading = true
        scope.launch {
            try {
                onResult(withContext(Dispatchers.Default) { loadRiderApplicationDocument(url) })
            } finally {
                reading = false
            }
        }
    }

    override fun documentPickerWasCancelled(controller: UIDocumentPickerViewController) {
        if (controller != activePicker) return
        activePicker = null
        onResult(RiderApplicationDocumentResult.Cancelled)
    }

    fun dispose() {
        activePicker?.let {
            it.delegate = null
            it.dismissViewControllerAnimated(false, null)
        }
        activePicker = null
    }
}

@OptIn(ExperimentalForeignApi::class)
private fun loadRiderApplicationDocument(url: NSURL): RiderApplicationDocumentResult {
    if (!url.isFileURL()) return RiderApplicationDocumentResult.Failed
    val scoped = url.startAccessingSecurityScopedResource()
    try {
        var result: RiderApplicationDocumentResult = RiderApplicationDocumentResult.Failed
        NSFileCoordinator().coordinateReadingItemAtURL(url, options = 0uL, error = null) { readableUrl ->
            val path = readableUrl?.path ?: return@coordinateReadingItemAtURL
            val file = fopen(path, "rb") ?: return@coordinateReadingItemAtURL
            try {
                val bytes = ByteArray(RiderApplicationDocumentLimit + 1)
                val size = bytes.usePinned { fread(it.addressOf(0), 1u, bytes.size.toULong(), file) }.toInt()
                if (ferror(file) == 0) result = riderApplicationDocument(url.lastPathComponent, bytes, size)
            } finally {
                fclose(file)
            }
        }
        return result
    } finally {
        if (scoped) url.stopAccessingSecurityScopedResource()
    }
}

private fun documentPickerPresenter(): UIViewController? {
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
