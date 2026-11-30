package dev.ryu.corner

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import org.json.JSONArray
import org.json.JSONObject

class MainActivity : Activity() {
    private lateinit var web: WebView

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        web = WebView(this)
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.webViewClient = WebViewClient()
        web.webChromeClient = WebChromeClient() // supaya alert() / prompt() tampil
        web.addJavascriptInterface(Bridge(), "Android")
        web.loadUrl("file:///android_asset/index.html")
        setContentView(web)
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() { if (web.canGoBack()) web.goBack() else super.onBackPressed() }

    inner class Bridge {
        @JavascriptInterface fun stats(): String = try { Sys.json(this@MainActivity) } catch (e: Exception) { "{}" }

        /** Daftar aplikasi terpasang di HP: [{n: nama, p: package}]. Tidak pernah melempar error. */
        @Suppress("DEPRECATION")
        @JavascriptInterface fun apps(): String {
            val arr = JSONArray()
            try {
                val pm = packageManager
                val seen = HashSet<String>()
                val items = ArrayList<Pair<String, String>>()
                val q = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                for (r in pm.queryIntentActivities(q, 0)) {
                    val p = r.activityInfo.packageName
                    if (p != packageName && seen.add(p)) items.add(Pair(r.loadLabel(pm).toString(), p))
                }
                if (items.isEmpty()) { // cadangan jika cara pertama kosong
                    for (a in pm.getInstalledApplications(0)) {
                        if (a.packageName != packageName && pm.getLaunchIntentForPackage(a.packageName) != null && seen.add(a.packageName))
                            items.add(Pair(a.loadLabel(pm).toString(), a.packageName))
                    }
                }
                items.sortBy { it.first.lowercase() }
                for ((n, p) in items) arr.put(JSONObject().put("n", n).put("p", p))
            } catch (e: Exception) { /* kembalikan daftar yang sudah terkumpul */ }
            return arr.toString()
        }

        /** Buka aplikasi lewat package; jika kosong/gagal, cari berdasarkan nama. */
        @JavascriptInterface fun launchPkg(pkg: String, name: String): Boolean {
            return try {
                var li: Intent? = if (pkg.isNotEmpty()) packageManager.getLaunchIntentForPackage(pkg) else null
                if (li == null && name.isNotEmpty()) {
                    val q = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                    val hit = packageManager.queryIntentActivities(q, 0)
                        .firstOrNull { it.loadLabel(packageManager).toString().contains(name, true) }
                    if (hit != null) li = packageManager.getLaunchIntentForPackage(hit.activityInfo.packageName)
                }
                if (li == null) false else { runOnUiThread { startActivity(li) }; true }
            } catch (e: Exception) { false }
        }

        @JavascriptInterface fun launch(name: String): Boolean = launchPkg("", name)

        /** Buka halaman izin aplikasi (beberapa HP butuh izin "daftar aplikasi terpasang"). */
        @JavascriptInterface fun openSettings() {
            runOnUiThread {
                startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
            }
        }

        @JavascriptInterface fun overlay(cross: Boolean, color: String, size: Int, style: String, hud: Boolean) {
            val i = Intent(this@MainActivity, OverlayService::class.java)
            if (!cross && !hud) { stopService(i); return }
            if (!Settings.canDrawOverlays(this@MainActivity)) {
                runOnUiThread { startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))) }
                return
            }
            i.putExtra("cross", cross).putExtra("color", color).putExtra("size", size).putExtra("style", style).putExtra("hud", hud)
            runOnUiThread { startForegroundService(i) }
        }
    }
}
