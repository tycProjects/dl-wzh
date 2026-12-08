package com.kiwii.browser.browser

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.net.http.SslError
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.view.View
import android.webkit.CookieManager
import android.webkit.GeolocationPermissions
import android.webkit.JavascriptInterface
import android.webkit.JsPromptResult
import android.webkit.JsResult
import android.webkit.PermissionRequest
import android.webkit.SslErrorHandler
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.compose.ui.graphics.asImageBitmap
import androidx.webkit.Profile
import androidx.webkit.ProfileStore
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.kiwii.browser.data.BrowserPrefs
import java.io.ByteArrayInputStream

/** Everything that configures a WebView: settings, clients, extension injection, blocking, profiles. */
object WebFactory {

    private val main = Handler(Looper.getMainLooper())

    // ------------------------------------------------------------------ user agents

    private fun defaultUa(ctx: Context) = WebSettings.getDefaultUserAgent(ctx)

    /** The stock WebView UA contains "; wv" and "Version/4.0", which makes many sites serve a worse page. */
    private fun chromeUa(ctx: Context) = defaultUa(ctx).replace("; wv", "").replace("Version/4.0 ", "")

    private fun desktopUa(ctx: Context): String {
        val v = Regex("Chrome/([\\d.]+)").find(defaultUa(ctx))?.groupValues?.get(1) ?: "124.0.0.0"
        return "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/$v Safari/537.36"
    }

    // ------------------------------------------------------------------ profiles (isolated cookies)

    private fun profilesSupported() = WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)

    fun cookieManagerFor(profileName: String?): CookieManager {
        if (profileName != null && profilesSupported()) {
            runCatching { return ProfileStore.getInstance().getOrCreateProfile(profileName).cookieManager }
        }
        return CookieManager.getInstance()
    }

    fun profileFor(profileName: String?): Profile? =
        if (profileName != null && profilesSupported()) runCatching { ProfileStore.getInstance().getOrCreateProfile(profileName) }.getOrNull() else null

    // ------------------------------------------------------------------ settings

    @SuppressLint("SetJavaScriptEnabled")
    fun applyPrefs(wv: WebView, tab: TabState, prefs: BrowserPrefs, profileName: String?) {
        val ctx = wv.context
        val s = wv.settings
        s.javaScriptEnabled = prefs.javascript
        s.textZoom = prefs.textZoom
        s.cacheMode = if (tab.isPrivate) WebSettings.LOAD_NO_CACHE else WebSettings.LOAD_DEFAULT
        s.setGeolocationEnabled(prefs.allowLocation)

        val desktop = tab.desktop || prefs.uaMode == "desktop"
        val ua = when {
            desktop -> desktopUa(ctx)
            prefs.uaMode == "custom" && prefs.customUa.isNotBlank() -> prefs.customUa
            prefs.uaMode == "default" -> defaultUa(ctx)
            else -> chromeUa(ctx)
        }
        if (tab.appliedUa != ua) {
            val firstTime = tab.appliedUa == null
            s.userAgentString = ua
            tab.appliedUa = ua
            if (!firstTime && tab.started && wv.url != null) wv.reload()
        }
        s.useWideViewPort = true
        s.loadWithOverviewMode = desktop

        if (WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING)) {
            runCatching { WebSettingsCompat.setAlgorithmicDarkeningAllowed(s, prefs.forceDark) }
        }
        runCatching { cookieManagerFor(profileName).setAcceptThirdPartyCookies(wv, prefs.thirdPartyCookies) }
        wv.keepScreenOn = prefs.keepScreenOn
    }

    // ------------------------------------------------------------------ extension injection

    /** (Re)installs the extension scripts on this tab. Cheap no-op when nothing changed. */
    fun installScripts(wv: WebView, tab: TabState, scripts: List<String>) {
        val key = scripts.hashCode()
        if (key == tab.scriptsKey && tab.scriptsKey != 0) return
        tab.scriptsKey = key
        tab.scriptHandlers.forEach { runCatching { it.remove() } }
        tab.scriptHandlers.clear()
        if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
            scripts.forEach { js ->
                runCatching { tab.scriptHandlers += WebViewCompat.addDocumentStartJavaScript(wv, js, setOf("*")) }
            }
        }
    }

    // ------------------------------------------------------------------ the bridge extensions talk to

    class Bridge(private val host: BrowserViewModel) {
        @JavascriptInterface fun get(id: String, key: String): String = host.extGet(id, key)
        @JavascriptInterface fun set(id: String, key: String, value: String) = host.extSet(id, key, value)
        @JavascriptInterface fun toast(msg: String) {
            main.post { Toast.makeText(host.app, msg.take(200), Toast.LENGTH_SHORT).show() }
        }
    }

    // ------------------------------------------------------------------ creation

    @SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
    fun create(ctx: Context, tab: TabState, vm: BrowserViewModel): WebView {
        val wv = WebView(ctx)
        val profileName = vm.profileName(tab)
        if (profileName != null && profilesSupported()) {
            runCatching {
                ProfileStore.getInstance().getOrCreateProfile(profileName)
                WebViewCompat.setProfile(wv, profileName)
            }
        }

        wv.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = false
            allowContentAccess = true
            mediaPlaybackRequiresUserGesture = false
            javaScriptCanOpenWindowsAutomatically = true
            setSupportMultipleWindows(true)
            setSupportZoom(true)
            builtInZoomControls = true
            displayZoomControls = false
            safeBrowsingEnabled = true
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
        }
        wv.addJavascriptInterface(Bridge(vm), "__KiWiiBridge")
        CookieManager.getInstance().setAcceptCookie(true)

        wv.setDownloadListener { url, ua, disposition, mime, _ -> vm.download(url, ua, disposition, mime, tab.isPrivate) }

        // scroll direction -> hide/show the browser chrome
        wv.setOnScrollChangeListener { _, _, y, _, oldY -> vm.onWebScroll(y - oldY, y) }

        wv.setOnLongClickListener { v ->
            val result = (v as WebView).hitTestResult
            when (result.type) {
                WebView.HitTestResult.SRC_ANCHOR_TYPE,
                WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE,
                WebView.HitTestResult.IMAGE_TYPE -> {
                    val msg = Handler(Looper.getMainLooper()) { m ->
                        val link = m.data.getString("url")
                        val image = if (result.type == WebView.HitTestResult.IMAGE_TYPE) result.extra else m.data.getString("src")
                        vm.showLinkMenu(link, image, tab.isPrivate)
                        true
                    }.obtainMessage()
                    v.requestFocusNodeHref(msg)
                    true
                }
                else -> false
            }
        }

        wv.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val u = request.url
                val s = u.toString()
                return when (u.scheme) {
                    "http" -> {
                        if (vm.prefs.httpsOnly && request.isForMainFrame) {
                            view.loadUrl(s.replaceFirst("http://", "https://")); true
                        } else false
                    }
                    "https", "about", "blob", "data", "javascript" -> false
                    else -> { openExternal(view.context, s); true }
                }
            }

            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
                val host = request.url.host ?: return null
                if (!vm.isBlockedHost(host)) return null
                main.post { tab.blocked += 1 }
                return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
            }

            override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
                tab.url = url
                tab.loading = true
                tab.progress = 0.05f
                tab.blocked = 0
                tab.secure = url.startsWith("https://")
                tab.started = true
                vm.chromeVisible = true
                if (!WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
                    vm.extScripts.value.forEach { view.evaluateJavascript(it, null) }
                }
            }

            override fun onPageFinished(view: WebView, url: String) {
                tab.loading = false
                tab.progress = 1f
                tab.canGoBack = view.canGoBack()
                tab.canGoForward = view.canGoForward()
                vm.recordVisit(tab, url)
                runCatching { cookieManagerFor(vm.profileName(tab)).flush() }
            }

            override fun doUpdateVisitedHistory(view: WebView, url: String, isReload: Boolean) {
                tab.url = url
                tab.canGoBack = view.canGoBack()
                tab.canGoForward = view.canGoForward()
            }

            override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                if (request.isForMainFrame && error.errorCode != ERROR_UNKNOWN) {
                    showErrorPage(view, request.url.toString(), "Can't reach this page", error.description.toString())
                }
            }

            override fun onReceivedSslError(view: WebView, handler: SslErrorHandler, error: SslError) {
                handler.cancel()
                tab.secure = false
                showErrorPage(view, error.url ?: tab.url, "Your connection isn't private", "The site's security certificate can't be trusted.")
            }
        }

        wv.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView, newProgress: Int) {
                tab.progress = newProgress / 100f
                tab.loading = newProgress < 100
            }

            override fun onReceivedTitle(view: WebView, title: String?) {
                tab.title = title.orEmpty()
                vm.updateHistoryTitle(tab.url, tab.title)
            }

            override fun onReceivedIcon(view: WebView, icon: Bitmap?) {
                tab.favicon = icon?.asImageBitmap()
            }

            override fun onShowCustomView(view: View, callback: CustomViewCallback) = vm.enterFullscreen(view, callback)
            override fun onHideCustomView() = vm.exitFullscreen()

            override fun onShowFileChooser(
                webView: WebView, callback: ValueCallback<Array<Uri>>, params: FileChooserParams,
            ): Boolean = vm.chooseFile(callback, params)

            override fun onPermissionRequest(request: PermissionRequest) = vm.onWebPermission(request)

            override fun onGeolocationPermissionsShowPrompt(origin: String, callback: GeolocationPermissions.Callback) =
                vm.onGeolocation(origin, callback)

            override fun onJsAlert(view: WebView, url: String, message: String, result: JsResult): Boolean {
                vm.showJsDialog(JsDialogState.Alert(url, message, result)); return true
            }

            override fun onJsConfirm(view: WebView, url: String, message: String, result: JsResult): Boolean {
                vm.showJsDialog(JsDialogState.Confirm(url, message, result)); return true
            }

            override fun onJsPrompt(view: WebView, url: String, message: String, default: String?, result: JsPromptResult): Boolean {
                vm.showJsDialog(JsDialogState.Prompt(url, message, default.orEmpty(), result)); return true
            }

            override fun onCreateWindow(view: WebView, isDialog: Boolean, isUserGesture: Boolean, resultMsg: Message): Boolean {
                if (vm.prefs.blockPopups && !isUserGesture) return false
                val temp = WebView(view.context)
                var handled = false
                temp.webViewClient = object : WebViewClient() {
                    private fun grab(url: String?) {
                        if (handled || url.isNullOrBlank() || url == "about:blank") return
                        handled = true
                        vm.openInNewTab(url, tab.isPrivate)
                        main.post { runCatching { temp.destroy() } }
                    }
                    override fun shouldOverrideUrlLoading(v: WebView, request: WebResourceRequest): Boolean {
                        grab(request.url.toString()); return true
                    }
                    override fun onPageStarted(v: WebView, url: String?, favicon: Bitmap?) = grab(url)
                }
                (resultMsg.obj as WebView.WebViewTransport).webView = temp
                resultMsg.sendToTarget()
                return true
            }

            override fun onCloseWindow(window: WebView) = vm.closeTabOf(window)
        }

        applyPrefs(wv, tab, vm.prefs, profileName)
        return wv
    }

    // ------------------------------------------------------------------ helpers

    private fun openExternal(ctx: Context, url: String) {
        try {
            val intent = if (url.startsWith("intent:")) Intent.parseUri(url, Intent.URI_INTENT_SCHEME) else Intent(Intent.ACTION_VIEW, Uri.parse(url))
            intent.addCategory(Intent.CATEGORY_BROWSABLE)
            intent.component = null
            intent.selector = null
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            ctx.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(ctx, "No app can open this link", Toast.LENGTH_SHORT).show()
        } catch (_: Exception) {
        }
    }

    private fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

    private fun showErrorPage(view: WebView, failingUrl: String, title: String, detail: String) {
        val html = """
            <html><head><meta name="viewport" content="width=device-width,initial-scale=1">
            <style>
              :root{color-scheme:light dark}
              body{font:16px/1.5 system-ui,sans-serif;margin:0;min-height:100vh;display:flex;align-items:center;justify-content:center;background:#f6f8f1;color:#1b1f16}
              @media(prefers-color-scheme:dark){body{background:#12150f;color:#e3e8da}}
              .c{max-width:26rem;padding:2rem}
              h1{font-size:1.5rem;margin:.2em 0}
              .k{font-size:3rem}
              code{opacity:.7;word-break:break-all}
            </style></head>
            <body><div class="c"><div class="k">&#129373;</div><h1>${esc(title)}</h1>
            <p>${esc(detail)}</p><p><code>${esc(failingUrl)}</code></p></div></body></html>
        """.trimIndent()
        view.loadDataWithBaseURL(failingUrl, html, "text/html", "utf-8", failingUrl)
    }
}
