package com.brickly.ubuntumobile

import android.annotation.SuppressLint
import android.app.ActivityOptions
import android.graphics.Rect
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Bundle
import android.util.Base64
import android.view.KeyEvent
import android.view.WindowManager
import android.webkit.*
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.graphics.drawable.toBitmap
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.webkit.WebViewAssetLoader
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream

class MainActivity : ComponentActivity() {

    private lateinit var web: WebView
    private var fileCb: ValueCallback<Array<Uri>>? = null

    // Lets <input type="file"> work (wallpapers, GIFs, custom-img, neofetch logo)
    private val picker = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        fileCb?.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(r.resultCode, r.data))
        fileCb = null
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, false)

        web = WebView(this)
        setContentView(web)

        WindowInsetsControllerCompat(window, web).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }

        // Serve the bundled HTML from a real https origin so localStorage / IndexedDB persist properly
        val loader = WebViewAssetLoader.Builder()
            .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(this))
            .build()

        web.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            allowFileAccess = false
            mediaPlaybackRequiresUserGesture = false      // GIF / video wallpapers + custom-img
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            useWideViewPort = true
            loadWithOverviewMode = true
        }
        web.overScrollMode = WebView.OVER_SCROLL_NEVER

        web.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? =
                loader.shouldInterceptRequest(request.url)

            // External links (e.g. the Discord button) open in the real browser; iframes still load inside
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                if (request.isForMainFrame && request.url.host != "appassets.androidplatform.net") {
                    startActivity(Intent(Intent.ACTION_VIEW, request.url))
                    return true
                }
                return false
            }
        }

        web.webChromeClient = object : WebChromeClient() {
            override fun onShowFileChooser(
                w: WebView, cb: ValueCallback<Array<Uri>>, params: FileChooserParams
            ): Boolean {
                fileCb?.onReceiveValue(null)
                fileCb = cb
                return try { picker.launch(params.createIntent()); true } catch (e: Exception) { fileCb = null; false }
            }
        }

        // The page looks for window.Android  ->  Android.apps() and Android.launch(pkg)
        WebView.setWebContentsDebuggingEnabled(true)   // lets you inspect via chrome://inspect
        web.addJavascriptInterface(Bridge(), "Android")

        web.loadUrl("https://appassets.androidplatform.net/assets/ubuntu-mobile.html")
    }

    inner class Bridge {
        private var err = ""

        @JavascriptInterface fun ping(): String = "ok"
        @JavascriptInterface fun lastError(): String = err

        /** JSON: [{"pkg":"...","name":"...","icon":"data:image/png;base64,..."}] */
        @JavascriptInterface
        fun apps(): String {
            return try {
                val pm = packageManager
                val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                val out = JSONArray()
                pm.queryIntentActivities(intent, 0)
                    .distinctBy { it.activityInfo.packageName }
                    .filter { it.activityInfo.packageName != packageName }
                    .sortedBy { it.loadLabel(pm).toString().lowercase() }
                    .forEach { ri ->
                        runCatching {
                            out.put(
                                JSONObject()
                                    .put("pkg", ri.activityInfo.packageName)
                                    .put("name", ri.loadLabel(pm).toString())
                                    .put("icon", "data:image/png;base64," + iconB64(ri.loadIcon(pm)))
                            )
                        }
                    }
                err = ""
                out.toString()
            } catch (e: Exception) {
                err = e.toString()
                "[]"
            }
        }

        // Same thing under other common names, so the page finds it either way
        @JavascriptInterface fun getApps(): String = apps()
        @JavascriptInterface fun getInstalledApps(): String = apps()

        @JavascriptInterface
        fun launch(pkg: String) {
            runOnUiThread {
                val i = packageManager.getLaunchIntentForPackage(pkg)
                if (i != null) {
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    startActivity(i)
                } else {
                    Toast.makeText(this@MainActivity, "App not installed", Toast.LENGTH_SHORT).show()
                }
            }
        }
        @JavascriptInterface fun launchApp(pkg: String) = launch(pkg)

        /** Opens the app in a floating window (centered, wFrac x hFrac of the screen).
         *  Uses the standard launch-bounds option and also asks for freeform mode.
         *  If the phone refuses, it just opens the app normally. */
        @JavascriptInterface
        fun launchFloating(pkg: String, wFrac: Float, hFrac: Float) {
            runOnUiThread {
                val i = packageManager.getLaunchIntentForPackage(pkg)
                if (i == null) {
                    Toast.makeText(this@MainActivity, "App not installed", Toast.LENGTH_SHORT).show()
                    return@runOnUiThread
                }
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                try {
                    val dm = resources.displayMetrics
                    val w = (dm.widthPixels * wFrac).toInt()
                    val h = (dm.heightPixels * hFrac).toInt()
                    val l = (dm.widthPixels - w) / 2
                    val t = (dm.heightPixels - h) / 2
                    val opts = ActivityOptions.makeBasic().setLaunchBounds(Rect(l, t, l + w, t + h))
                    try {   // windowing mode 5 = freeform; only honored where the system allows it
                        ActivityOptions::class.java
                            .getMethod("setLaunchWindowingMode", Int::class.javaPrimitiveType)
                            .invoke(opts, 5)
                    } catch (_: Throwable) {}
                    startActivity(i, opts.toBundle())
                } catch (e: Exception) {
                    startActivity(i)
                }
            }
        }
    }

    private fun iconB64(d: Drawable): String {
        val bmp = d.toBitmap(96, 96, Bitmap.Config.ARGB_8888)
        val bos = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.PNG, 100, bos)
        return Base64.encodeToString(bos.toByteArray(), Base64.NO_WRAP)
    }

    // Back button: don't close the desktop, just send the app to the background
    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_BACK) { moveTaskToBack(true); return true }
        return super.onKeyDown(keyCode, event)
    }

    override fun onPause() { super.onPause(); web.onPause() }
    override fun onResume() { super.onResume(); web.onResume() }
}
