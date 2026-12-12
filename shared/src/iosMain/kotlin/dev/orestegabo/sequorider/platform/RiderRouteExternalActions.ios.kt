package dev.orestegabo.sequorider.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlinx.coroutines.suspendCancellableCoroutine
import platform.Foundation.NSURL
import platform.Foundation.NSURLComponents
import platform.Foundation.NSURLQueryItem
import platform.UIKit.UIApplication
import platform.UIKit.UIPasteboard
import kotlin.coroutines.resume

@Composable
internal actual fun rememberRiderRouteExternalActions(): RiderRouteExternalActions = remember {
    val application = UIApplication.sharedApplication
    RiderRouteExternalActions(
        openDirections = { target -> application.openInstalledApp(target.appleMapsUrl()) },
        copyLocation = { location -> UIPasteboard.generalPasteboard.string = location },
        call = { number -> application.openInstalledApp(NSURL.URLWithString("tel:$number")) },
    )
}

private fun RiderDirectionsTarget.appleMapsUrl(): NSURL? {
    val destination = pin?.let { "${it.latitude},${it.longitude}" } ?: query.trim()
    if (destination.isEmpty()) return null
    return NSURLComponents().apply {
        scheme = "maps"
        host = ""
        queryItems = listOf(
            NSURLQueryItem(name = "daddr", value = destination),
            NSURLQueryItem(name = "dirflg", value = "d"),
        )
        percentEncodedQuery = percentEncodedQuery?.replace("+", "%2B")
    }.URL
}

private suspend fun UIApplication.openInstalledApp(url: NSURL?): Boolean {
    if (url == null || !canOpenURL(url)) return false
    return suspendCancellableCoroutine { continuation ->
        openURL(url, options = emptyMap<Any?, Any>()) { opened ->
            if (continuation.isActive) continuation.resume(opened)
        }
    }
}
