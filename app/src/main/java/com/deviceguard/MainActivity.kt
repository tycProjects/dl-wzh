package com.deviceguard

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.webkit.WebView
import android.webkit.WebViewClient
import android.webkit.WebChromeClient
import android.webkit.JavascriptInterface
import org.json.JSONObject

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val w = WebView(this)
        w.settings.javaScriptEnabled = true
        w.settings.domStorageEnabled = true
        w.webChromeClient = WebChromeClient()
        w.webViewClient = WebViewClient()
        w.addJavascriptInterface(Bridge(), "DG")
        setContentView(w)
        w.loadUrl("file:///android_asset/index.html")
    }

    inner class Bridge {
        @JavascriptInterface fun permissionStatus(): String {
            val ok = CacheCleaner.hasPermission(this@MainActivity)
            return JSONObject().put("ready", ok).toString()
        }
        @JavascriptInterface fun setAuto(enabled: Boolean): String {
            if (enabled && !CacheCleaner.hasPermission(this@MainActivity)) {
                return JSONObject().put("ok", false).put("status", "Thiếu quyền hệ thống").toString()
            }
            val i = Intent(this@MainActivity, AutoCacheService::class.java)
            if (enabled) startService(i) else stopService(i)
            return JSONObject().put("ok", true).put("status", if (enabled) "Đã bật" else "Đã tắt").toString()
        }
        @JavascriptInterface fun getLogs(): String = CacheCleaner.getLogs(this@MainActivity)
    }
}