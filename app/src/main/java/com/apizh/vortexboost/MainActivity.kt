package com.apizh.vortexboost

import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.webkit.WebViewAssetLoader
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

class MainActivity : AppCompatActivity() {

    private lateinit var webView: WebView

    companion object {
        private const val HOST = "appassets.androidplatform.net"
        private const val HOME = "https://$HOST/assets/index.html"
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 28) {
            window.attributes.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }

        // Semua konten dilayani dari assets lewat origin HTTPS virtual (bukan file://).
        val loader = WebViewAssetLoader.Builder()
            .setDomain(HOST)
            .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(this))
            .addPathHandler("/icon/", IconHandler(packageManager))
            .build()

        webView = WebView(this).apply {
            setBackgroundColor(0xFF09090B.toInt())
            overScrollMode = WebView.OVER_SCROLL_NEVER
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                allowFileAccess = false
                allowContentAccess = false
                mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                cacheMode = WebSettings.LOAD_DEFAULT
            }
            webViewClient = object : WebViewClient() {
                override fun shouldInterceptRequest(v: WebView, r: WebResourceRequest): WebResourceResponse? =
                    loader.shouldInterceptRequest(r.url)

                // Blokir navigasi keluar origin lokal -> bridge hanya bisa diakses halaman aplikasi.
                override fun shouldOverrideUrlLoading(v: WebView, r: WebResourceRequest): Boolean =
                    r.url.host != HOST
            }
            addJavascriptInterface(Bridge(), "VortexNative")
        }
        setContentView(webView)
        webView.loadUrl(HOME)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                webView.evaluateJavascript("window.vbBack ? window.vbBack() : false") { r ->
                    if (r != "true") finish()
                }
            }
        })
    }

    override fun onResume() {
        super.onResume()
        // Sinkronkan daftar aplikasi (mis. game baru di-install / di-uninstall).
        if (::webView.isInitialized) webView.evaluateJavascript("window.vbRefresh && window.vbRefresh()", null)
    }

    override fun onDestroy() {
        if (::webView.isInitialized) { webView.removeJavascriptInterface("VortexNative"); webView.destroy() }
        super.onDestroy()
    }

    /** JavaScript Bridge. */
    inner class Bridge {

        /** Semua aplikasi ber-launcher (kecuali VORTEX BOOST). Game (kategori GAME) di urutan teratas. */
        @JavascriptInterface
        fun getApps(): String {
            val pm = packageManager
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val list = pm.queryIntentActivities(intent, 0)
            val seen = HashSet<String>()
            val items = ArrayList<JSONObject>()
            for (ri in list) {
                val ai = ri.activityInfo?.applicationInfo ?: continue
                val pkg = ai.packageName
                if (pkg == packageName || !seen.add(pkg)) continue
                items.add(JSONObject().put("name", ri.loadLabel(pm).toString())
                    .put("pkg", pkg).put("isGame", isGame(ai)))
            }
            items.sortWith(compareByDescending<JSONObject> { it.getBoolean("isGame") }
                .thenBy { it.getString("name").lowercase() })
            return JSONArray(items).toString()
        }

        /** Hasil: ok | notinstalled | error */
        @JavascriptInterface
        fun launch(pkg: String): String {
            return try {
                val i = packageManager.getLaunchIntentForPackage(pkg) ?: return "notinstalled"
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
                runOnUiThread { try { startActivity(i) } catch (_: Exception) {} }
                "ok"
            } catch (e: Exception) { "error" }
        }

        @JavascriptInterface
        fun getVersion(): String = try {
            packageManager.getPackageInfo(packageName, 0).versionName ?: "1.0.0"
        } catch (e: Exception) { "1.0.0" }

        @JavascriptInterface
        fun getPackageId(): String = packageName
    }

    @Suppress("DEPRECATION")
    private fun isGame(ai: ApplicationInfo): Boolean {
        if (Build.VERSION.SDK_INT >= 26 && ai.category == ApplicationInfo.CATEGORY_GAME) return true
        return (ai.flags and ApplicationInfo.FLAG_IS_GAME) != 0   // penanda game lama (pra-Android 8)
    }

    /** Melayani ikon aplikasi di https://appassets.androidplatform.net/icon/<package> */
    private class IconHandler(private val pm: PackageManager) : WebViewAssetLoader.PathHandler {
        override fun handle(path: String): WebResourceResponse? {
            return try {
                val pkg = Uri.decode(path)
                val bmp = toBitmap(pm.getApplicationIcon(pkg))
                val out = ByteArrayOutputStream()
                bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
                WebResourceResponse("image/png", null, ByteArrayInputStream(out.toByteArray()))
            } catch (e: Exception) { null }
        }

        private fun toBitmap(d: Drawable): Bitmap {
            if (d is BitmapDrawable && d.bitmap != null) return Bitmap.createScaledBitmap(d.bitmap, 128, 128, true)
            val b = Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888)
            val c = Canvas(b)
            d.setBounds(0, 0, 128, 128)
            d.draw(c)
            return b
        }
    }
}
