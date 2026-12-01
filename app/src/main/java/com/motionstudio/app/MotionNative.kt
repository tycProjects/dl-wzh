package com.motionstudio.app

import android.app.Activity
import android.content.ContentValues
import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import android.provider.Settings
import android.util.Base64
import android.webkit.JavascriptInterface
import android.webkit.WebView
import org.json.JSONObject
import java.io.OutputStream

class MotionNative(private val a: Activity, private val web: WebView) {
    private var out: OutputStream? = null
    private var uri: Uri? = null
    private val alias = mapOf(
        "wa" to "whatsapp", "yt" to "youtube", "tt" to "tiktok", "ig" to "instagram",
        "fb" to "facebook", "gmail" to "gmail", "maps" to "maps", "tele" to "telegram"
    )

    init {
        OverlayService.onCommand = { t ->
            web.post { web.evaluateJavascript("window.__onOverlayCmd&&window.__onOverlayCmd(" + JSONObject.quote(t) + ")", null) }
        }
    }

    @JavascriptInterface fun overlayAvailable(): Boolean = true
    @JavascriptInterface fun overlayPermission(): Boolean = Settings.canDrawOverlays(a)
    @JavascriptInterface fun isOverlayOn(): Boolean = OverlayService.running

    @JavascriptInterface fun requestOverlayPermission() {
        a.runOnUiThread {
            a.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + a.packageName)))
        }
    }

    @JavascriptInterface fun startOverlay(text: String) {
        if (!Settings.canDrawOverlays(a)) return
        a.startForegroundService(Intent(a, OverlayService::class.java).putExtra("t", text))
    }

    @JavascriptInterface fun stopOverlay() { a.stopService(Intent(a, OverlayService::class.java)) }
    @JavascriptInterface fun updateOverlay(state: String, text: String) { OverlayService.push(state, text) }

    @JavascriptInterface fun openApp(query: String): String {
        val pm = a.packageManager
        var key = query.trim().lowercase()
        if (key.isEmpty()) return "none"
        alias[key]?.let { key = it }
        var pkg: String? = null
        var label = key
        if (key.contains('.') && !key.contains(' ') && pm.getLaunchIntentForPackage(key) != null) pkg = key
        if (pkg == null) {
            val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            var best = 99
            for (ri in pm.queryIntentActivities(i, 0)) {
                val l = ri.loadLabel(pm).toString()
                val ll = l.lowercase()
                val sc = when { ll == key -> 0; ll.startsWith(key) -> 1; ll.contains(key) -> 2; else -> 99 }
                if (sc < best) { best = sc; pkg = ri.activityInfo.packageName; label = l }
            }
            if (best == 99) return "none"
        }
        val it = pm.getLaunchIntentForPackage(pkg!!) ?: return "none"
        a.applicationContext.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        return "ok:$label"
    }

    @JavascriptInterface fun openUri(url: String): Boolean {
        val u = Uri.parse(url)
        if (u.scheme !in setOf("http", "https", "geo", "mailto", "tel")) return false
        val act = if (u.scheme == "tel") Intent.ACTION_DIAL else Intent.ACTION_VIEW
        return try { a.applicationContext.startActivity(Intent(act, u).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true } catch (_: Exception) { false }
    }

    @JavascriptInterface fun saveBegin(name: String, mime: String): Boolean {
        return try {
            val v = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, name)
                put(MediaStore.Downloads.MIME_TYPE, mime)
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            uri = a.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v)
            out = uri?.let { a.contentResolver.openOutputStream(it) }
            out != null
        } catch (_: Exception) { false }
    }

    @JavascriptInterface fun saveChunk(b64: String): Boolean =
        try { out!!.write(Base64.decode(b64, Base64.DEFAULT)); true } catch (_: Exception) { false }

    @JavascriptInterface fun saveEnd(ok: Boolean): String {
        try { out?.close() } catch (_: Exception) {}
        val u = uri
        out = null; uri = null
        if (u == null) return ""
        return try {
            if (ok) {
                a.contentResolver.update(u, ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }, null, null)
                u.toString()
            } else { a.contentResolver.delete(u, null, null); "" }
        } catch (_: Exception) { "" }
    }

    @JavascriptInterface fun shareUri(u: String, mime: String) {
        a.runOnUiThread {
            val i = Intent(Intent.ACTION_SEND).setType(mime).putExtra(Intent.EXTRA_STREAM, Uri.parse(u))
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            a.startActivity(Intent.createChooser(i, "Bagikan video"))
        }
    }
}
