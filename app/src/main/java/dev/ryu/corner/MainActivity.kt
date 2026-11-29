package dev.ryu.corner

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient

class MainActivity : Activity() {
    private lateinit var web: WebView

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        web = WebView(this)
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.webViewClient = WebViewClient()
        web.addJavascriptInterface(Bridge(), "Android")
        web.loadUrl("file:///android_asset/index.html")
        setContentView(web)
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() { if (web.canGoBack()) web.goBack() else super.onBackPressed() }

    inner class Bridge {
        @JavascriptInterface fun stats(): String = Sys.json(this@MainActivity)

        /** Daftar aplikasi terpasang di HP (nama + package) untuk menu APLIKASI. */
        @JavascriptInterface fun apps(): String {
            val q = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val arr = org.json.JSONArray()
            packageManager.queryIntentActivities(q, 0)
                .filter { it.activityInfo.packageName != packageName }
                .sortedBy { it.loadLabel(packageManager).toString().lowercase() }
                .forEach { arr.put(org.json.JSONObject().put("n", it.loadLabel(packageManager).toString()).put("p", it.activityInfo.packageName)) }
            return arr.toString()
        }

        @JavascriptInterface fun launchPkg(pkg: String, name: String): Boolean {
            if (pkg.isNotEmpty()) {
                val li = packageManager.getLaunchIntentForPackage(pkg)
                if (li != null) { startActivity(li); return true }
            }
            return launch(name)
        }

        @JavascriptInterface fun overlay(cross: Boolean, color: String, size: Int, style: String, hud: Boolean) {
            val i = Intent(this@MainActivity, OverlayService::class.java)
            if (!cross && !hud) { stopService(i); return }
            if (!Settings.canDrawOverlays(this@MainActivity)) {
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
                return
            }
            i.putExtra("cross", cross).putExtra("color", color).putExtra("size", size).putExtra("style", style).putExtra("hud", hud)
            startForegroundService(i)
        }

        /** Buka aplikasi terpasang yang namanya mengandung teks tertentu (mis. "Free Fire"). */
        @JavascriptInterface fun launch(name: String): Boolean {
            val q = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val hit = packageManager.queryIntentActivities(q, 0)
                .firstOrNull { it.loadLabel(packageManager).toString().contains(name, true) } ?: return false
            val li = packageManager.getLaunchIntentForPackage(hit.activityInfo.packageName) ?: return false
            startActivity(li)
            return true
        }
    }
}
