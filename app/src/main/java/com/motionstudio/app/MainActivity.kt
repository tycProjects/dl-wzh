package com.motionstudio.app

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.webkit.*
import androidx.webkit.WebViewAssetLoader

class MainActivity : Activity() {
    private lateinit var web: WebView
    private var chooser: ValueCallback<Array<Uri>>? = null

    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        web = WebView(this)
        setContentView(web)
        val st = web.settings
        st.javaScriptEnabled = true
        st.domStorageEnabled = true
        st.databaseEnabled = true
        st.allowFileAccess = false
        st.mediaPlaybackRequiresUserGesture = false
        st.setSupportMultipleWindows(false)

        val loader = WebViewAssetLoader.Builder()
            .addPathHandler("/", WebViewAssetLoader.AssetsPathHandler(this))
            .build()

        web.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(v: WebView, r: WebResourceRequest): WebResourceResponse? =
                loader.shouldInterceptRequest(r.url)

            override fun shouldOverrideUrlLoading(v: WebView, r: WebResourceRequest): Boolean {
                if (r.url.host == "appassets.androidplatform.net") return false
                try { startActivity(Intent(Intent.ACTION_VIEW, r.url).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) {}
                return true
            }
        }

        web.webChromeClient = object : WebChromeClient() {
            override fun onShowFileChooser(v: WebView, cb: ValueCallback<Array<Uri>>, p: FileChooserParams): Boolean {
                chooser?.onReceiveValue(null)
                chooser = cb
                val i = Intent(Intent.ACTION_GET_CONTENT).addCategory(Intent.CATEGORY_OPENABLE)
                    .setType("*/*").putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                val acc = p.acceptTypes?.filter { it.isNotBlank() }
                if (!acc.isNullOrEmpty() && acc.all { it.contains("/") }) i.putExtra(Intent.EXTRA_MIME_TYPES, acc.toTypedArray())
                return try { startActivityForResult(i, 77); true } catch (_: Exception) { chooser = null; false }
            }
        }

        web.addJavascriptInterface(MotionNative(this, web), "MotionNative")
        if (s == null) web.loadUrl("https://appassets.androidplatform.net/index.html") else web.restoreState(s)
        if (android.os.Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 10)
    }

    override fun onActivityResult(rc: Int, res: Int, d: Intent?) {
        if (rc == 77) {
            val out: Array<Uri>? = if (res == RESULT_OK && d != null) {
                val c = d.clipData
                if (c != null) Array(c.itemCount) { c.getItemAt(it).uri } else d.data?.let { arrayOf(it) }
            } else null
            chooser?.onReceiveValue(out); chooser = null
        } else super.onActivityResult(rc, res, d)
    }

    override fun onSaveInstanceState(o: Bundle) { super.onSaveInstanceState(o); web.saveState(o) }

    override fun onPause() { super.onPause(); web.resumeTimers() }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() { moveTaskToBack(true) }
}
