package com.kiwii.browser.ui.components

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.view.ViewGroup
import android.webkit.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewFeature
import com.kiwii.browser.data.model.BrowserTab
import com.kiwii.browser.data.model.ExtensionItem
import com.kiwii.browser.data.model.ExtensionRunAt
import java.io.ByteArrayInputStream

private val AD_HOSTS = setOf(
    "doubleclick.net", "googlesyndication.com", "googleadservices.com",
    "adservice.google.com", "ads.yahoo.com", "adnxs.com", "taboola.com",
    "outbrain.com", "scorecardresearch.com", "quantserve.com"
)

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun KiWiiWebView(
    tab: BrowserTab,
    extensions: List<ExtensionItem>,
    forceDarkWeb: Boolean,
    quickGoogleEmail: String?,
    modifier: Modifier = Modifier,
    onWebViewCreated: (WebView) -> Unit,
    onPageUpdated: (url: String, title: String, canBack: Boolean, canFwd: Boolean, progress: Int, loading: Boolean) -> Unit,
    onTrackerBlocked: () -> Unit,
    onDownloadRequested: (fileName: String, url: String, mimeType: String) -> Unit,
    onHistoryRecord: (title: String, url: String) -> Unit
) {
    val adBlockEnabled = remember(extensions) {
        extensions.any { it.id == "kiwii_adblock" && it.enabled }
    }

    AndroidView(
        modifier = modifier,
        factory = { context ->
            WebView(context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = !tab.isIncognito
                    databaseEnabled = !tab.isIncognito
                    builtInZoomControls = true
                    displayZoomControls = false
                    loadWithOverviewMode = true
                    useWideViewPort = true
                    mediaPlaybackRequiresUserGesture = false
                }

                setDownloadListener { url, _, contentDisposition, mimeType, _ ->
                    val name = URLUtil.guessFileName(url, contentDisposition, mimeType)
                    onDownloadRequested(name, url, mimeType ?: "application/octet-stream")
                }

                webChromeClient = object : WebChromeClient() {
                    override fun onProgressChanged(view: WebView?, newProgress: Int) {
                        onPageUpdated(
                            view?.url ?: tab.url,
                            view?.title ?: tab.title,
                            view?.canGoBack() ?: false,
                            view?.canGoForward() ?: false,
                            newProgress,
                            newProgress < 100
                        )
                    }

                    override fun onReceivedTitle(view: WebView?, title: String?) {
                        if (!title.isNullOrBlank()) {
                            onPageUpdated(
                                view?.url ?: tab.url,
                                title,
                                view?.canGoBack() ?: false,
                                view?.canGoForward() ?: false,
                                100,
                                false
                            )
                        }
                    }
                }

                webViewClient = object : WebViewClient() {
                    override fun shouldInterceptRequest(
                        view: WebView?,
                        request: WebResourceRequest?
                    ): WebResourceResponse? {
                        val host = request?.url?.host ?: return null
                        if (adBlockEnabled && AD_HOSTS.any { host.endsWith(it) }) {
                            onTrackerBlocked()
                            return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
                        }
                        return super.shouldInterceptRequest(view, request)
                    }

                    override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                        super.onPageStarted(view, url, favicon)
                        url?.let {
                            injectExtensions(view, it, extensions, ExtensionRunAt.DOCUMENT_START)
                        }
                    }

                    override fun onPageFinished(view: WebView?, url: String?) {
                        super.onPageFinished(view, url)
                        url?.let { currentUrl ->
                            injectExtensions(view, currentUrl, extensions, ExtensionRunAt.DOCUMENT_END)
                            if (tab.readerMode) {
                                injectReaderMode(view)
                            }
                            if (!quickGoogleEmail.isNullOrBlank() &&
                                (currentUrl.contains("accounts.google.com") || currentUrl.contains("login"))
                            ) {
                                val escaped = quickGoogleEmail.replace("'", "\\'")
                                view?.evaluateJavascript(
                                    """
                                    (function(){
                                        var emailInput = document.querySelector('input[type="email"], input[name="identifier"], input[name="email"]');
                                        if(emailInput && !emailInput.value){
                                            emailInput.value = '$escaped';
                                            emailInput.dispatchEvent(new Event('input', {bubbles:true}));
                                        }
                                    })();
                                    """.trimIndent(),
                                    null
                                )
                            }
                            onHistoryRecord(view?.title ?: currentUrl, currentUrl)
                        }
                        onPageUpdated(
                            view?.url ?: tab.url,
                            view?.title ?: tab.title,
                            view?.canGoBack() ?: false,
                            view?.canGoForward() ?: false,
                            100,
                            false
                        )
                    }
                }

                onWebViewCreated(this)
            }
        },
        update = { webView ->
            if (WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING)) {
                WebSettingsCompat.setAlgorithmicDarkeningAllowed(webView.settings, forceDarkWeb)
            }
            val desiredUa = if (tab.desktopMode) {
                "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
            } else null
            if (webView.settings.userAgentString != desiredUa && desiredUa != null) {
                webView.settings.userAgentString = desiredUa
            }
            if (!tab.url.startsWith("kiwii://") && webView.url != tab.url) {
                webView.loadUrl(tab.url)
            }
        }
    )
}

private fun injectExtensions(
    webView: WebView?,
    url: String,
    extensions: List<ExtensionItem>,
    phase: ExtensionRunAt
) {
    extensions.filter { it.enabled && it.runAt == phase && it.matchesUrl(url) }.forEach { ext ->
        if (ext.cssPayload.isNotBlank()) {
            val escapedCss = ext.cssPayload.replace("`", "\\`")
            val cssScript = """
                (function(){
                    var s = document.createElement('style');
                    s.setAttribute('data-kiwii-ext', '${ext.id}');
                    s.textContent = `$escapedCss`;
                    (document.head || document.documentElement).appendChild(s);
                })();
            """.trimIndent()
            webView?.evaluateJavascript(cssScript, null)
        }
        if (ext.jsPayload.isNotBlank()) {
            webView?.evaluateJavascript(ext.jsPayload, null)
        }
    }
}

private fun injectReaderMode(webView: WebView?) {
    val readerJs = """
        (function(){
            document.body.style.maxWidth = '720px';
            document.body.style.margin = '24px auto';
            document.body.style.padding = '0 20px';
            document.body.style.fontSize = '18px';
            document.body.style.lineHeight = '1.75';
        })();
    """.trimIndent()
    webView?.evaluateJavascript(readerJs, null)
}
