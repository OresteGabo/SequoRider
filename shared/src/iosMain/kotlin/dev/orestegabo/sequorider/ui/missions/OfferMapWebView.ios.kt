package dev.orestegabo.sequorider.ui.missions

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.UIKitInteropProperties
import androidx.compose.ui.viewinterop.UIKitView
import kotlinx.cinterop.ExperimentalForeignApi
import platform.CoreGraphics.CGRectMake
import platform.Foundation.NSURL
import platform.UIKit.UIApplication
import platform.WebKit.WKNavigation
import platform.WebKit.WKNavigationAction
import platform.WebKit.WKNavigationActionPolicy
import platform.WebKit.WKNavigationDelegateProtocol
import platform.WebKit.WKNavigationTypeLinkActivated
import platform.WebKit.WKWebView
import platform.WebKit.WKWebViewConfiguration
import platform.WebKit.WKWebsiteDataStore
import platform.darwin.NSObject

@OptIn(ExperimentalForeignApi::class)
@Composable
internal actual fun OfferMapWebView(document: String, night: Boolean, modifier: Modifier) {
    val currentNight = rememberUpdatedState(night)
    key(document) {
        val navigation = remember { OfferMapNavigationDelegate { currentNight.value } }
        UIKitView(
            modifier = modifier,
            factory = {
                val config = WKWebViewConfiguration().apply {
                    websiteDataStore = WKWebsiteDataStore.nonPersistentDataStore()
                    preferences.javaScriptCanOpenWindowsAutomatically = false
                }
                WKWebView(frame = CGRectMake(0.0, 0.0, 0.0, 0.0), configuration = config).apply {
                    navigationDelegate = navigation
                    scrollView.scrollEnabled = false
                    loadHTMLString(offerMapInitialDocument(document, night), baseURL = NSURL.URLWithString(OfferMapDocumentOrigin))
                }
            },
            update = { it.evaluateJavaScript(offerMapPaletteScript(night), completionHandler = null) },
            onRelease = { view ->
                view.stopLoading()
                view.navigationDelegate = null
            },
            properties = UIKitInteropProperties(isInteractive = true, isNativeAccessibilityEnabled = true),
        )
    }
}

@OptIn(ExperimentalForeignApi::class)
private class OfferMapNavigationDelegate(private val currentNight: () -> Boolean) : NSObject(), WKNavigationDelegateProtocol {
    override fun webView(webView: WKWebView, didFinishNavigation: WKNavigation?) {
        webView.evaluateJavaScript(offerMapPaletteScript(currentNight()), completionHandler = null)
    }
    override fun webView(
        webView: WKWebView,
        decidePolicyForNavigationAction: WKNavigationAction,
        decisionHandler: (WKNavigationActionPolicy) -> Unit,
    ) {
        val action = decidePolicyForNavigationAction
        val url = action.request.URL
        val address = url?.absoluteString
        if (url != null && address in offerMapAttributionUrls && action.navigationType == WKNavigationTypeLinkActivated) {
            UIApplication.sharedApplication.openURL(url, options = emptyMap<Any?, Any>(), completionHandler = null)
        }
        decisionHandler(if (address == OfferMapDocumentOrigin || address == "about:blank") {
            WKNavigationActionPolicy.WKNavigationActionPolicyAllow
        } else {
            WKNavigationActionPolicy.WKNavigationActionPolicyCancel
        })
    }
}
