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
        openDirections = { target ->
            // Google publishes driving directions coverage for Togo, where Sequo Rider operates.
            application.openInstalledApp(target.googleMapsDirectionsUrl()?.let { NSURL.URLWithString(it) }) ||
                application.openInstalledApp(target.appleMapsUrl())
        },
        copyLocation = { location -> UIPasteboard.generalPasteboard.string = location },
        call = { number -> application.openInstalledApp(NSURL.URLWithString("tel:$number")) },
        composeMessage = { number -> application.openInstalledApp(NSURL.URLWithString("sms:$number")) },
    )
}

private fun RiderDirectionsTarget.appleMapsUrl(): NSURL? {
    val mapDestination = destination ?: return null
    return NSURLComponents().apply {
        scheme = "maps"
        host = ""
        queryItems = listOf(
            NSURLQueryItem(name = "daddr", value = mapDestination),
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
