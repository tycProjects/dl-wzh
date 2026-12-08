package com.kiwii.browser.browser

import android.webkit.WebView
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.webkit.ScriptHandler
import java.util.UUID

class TabState(
    val isPrivate: Boolean,
    startUrl: String = NEW_TAB_URL,
) {
    val id: String = UUID.randomUUID().toString()

    var url by mutableStateOf(startUrl)
    var title by mutableStateOf("")
    var progress by mutableFloatStateOf(0f)
    var loading by mutableStateOf(false)
    var canGoBack by mutableStateOf(false)
    var canGoForward by mutableStateOf(false)
    var secure by mutableStateOf(false)
    var desktop by mutableStateOf(false)
    var blocked by mutableIntStateOf(0)
    var favicon by mutableStateOf<ImageBitmap?>(null)

    /** False while the tab shows KiWii's own new-tab page; flips to true on the first navigation. */
    var started by mutableStateOf(!UrlUtils.isNewTab(startUrl))
    val isNewTab: Boolean get() = !started

    // WebView plumbing (not Compose state)
    var webView: WebView? = null
    var pendingUrl: String? = if (UrlUtils.isNewTab(startUrl)) null else startUrl
    val scriptHandlers = mutableListOf<ScriptHandler>()
    var scriptsKey: Int = 0
    var appliedUa: String? = null

    val displayTitle: String
        get() = when {
            isNewTab -> "New tab"
            title.isNotBlank() -> title
            else -> UrlUtils.host(url).ifBlank { url }
        }

    fun destroyWebView() {
        webView?.let { wv ->
            runCatching {
                wv.stopLoading()
                (wv.parent as? android.view.ViewGroup)?.removeView(wv)
                wv.destroy()
            }
        }
        webView = null
        scriptHandlers.clear()
    }
}
