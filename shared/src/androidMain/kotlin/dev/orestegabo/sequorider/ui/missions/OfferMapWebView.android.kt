package dev.orestegabo.sequorider.ui.missions

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Color
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView

@SuppressLint("SetJavaScriptEnabled")
@Composable
internal actual fun OfferMapWebView(document: String, night: Boolean, modifier: Modifier) {
    val currentNight = rememberUpdatedState(night)
    key(document) {
        AndroidView(
            modifier = modifier,
            factory = { context ->
                WebView(context).apply {
                    setBackgroundColor(Color.TRANSPARENT)
                    isVerticalScrollBarEnabled = false
                    isHorizontalScrollBarEnabled = false
                    settings.apply {
                        javaScriptEnabled = true
                        allowFileAccess = false
                        allowContentAccess = false
                        mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                        javaScriptCanOpenWindowsAutomatically = false
                    }
                    webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView, url: String) {
                            view.evaluateJavascript(offerMapPaletteScript(currentNight.value), null)
                        }
                        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                            if (request.isForMainFrame && request.hasGesture() && request.url.toString() in offerMapAttributionUrls) {
                                try {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, request.url))
                                } catch (_: ActivityNotFoundException) {
                                    // The attribution remains visible when no browser can open its source.
                                }
                            }
                            return true
                        }
                    }
                    loadDataWithBaseURL(OfferMapDocumentOrigin, offerMapInitialDocument(document, night), "text/html", "utf-8", null)
                }
            },
            update = { it.evaluateJavascript(offerMapPaletteScript(night), null) },
            onRelease = { view ->
                view.stopLoading()
                view.destroy()
            },
        )
    }
}
