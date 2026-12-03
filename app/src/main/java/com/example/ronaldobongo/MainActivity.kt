package com.example.ronaldobongo

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.webkit.JavascriptInterface
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient

class MainActivity : Activity() {
    private lateinit var webView: WebView
    private var pendingOverlay = false
    private var uploadCallback: ValueCallback<Array<Uri>>? = null
    private val uploadRequest = 77

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        webView = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            webViewClient = WebViewClient()
            webChromeClient = object : WebChromeClient() {
                override fun onShowFileChooser(view: WebView?, callback: ValueCallback<Array<Uri>>?, params: FileChooserParams?): Boolean {
                    uploadCallback?.onReceiveValue(null)
                    uploadCallback = callback
                    return try {
                        val intent = Intent(Intent.ACTION_GET_CONTENT).apply { type = "image/*"; addCategory(Intent.CATEGORY_OPENABLE) }
                        startActivityForResult(Intent.createChooser(intent, "Chọn ảnh chibi"), uploadRequest)
                        true
                    } catch (_: android.content.ActivityNotFoundException) {
                        uploadCallback?.onReceiveValue(null)
                        uploadCallback = null
                        false
                    }
                }
            }
            addJavascriptInterface(BongoBridge(), "BongoAndroid")
            loadUrl("file:///android_asset/index.html")
        }
        setContentView(webView)
    }

    inner class BongoBridge {
        @JavascriptInterface fun requestOverlayPermission() {
            runOnUiThread {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this@MainActivity)) {
                    val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
                    startActivity(intent)
                }
            }
        }

        @JavascriptInterface fun requestInputPermission() {
            runOnUiThread { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        }

        @JavascriptInterface fun setOverlayEnabled(enabled: Boolean) {
            runOnUiThread {
                if (enabled) {
                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(this@MainActivity)) {
                        startService(Intent(this@MainActivity, FloatingCatService::class.java))
                    } else {
                        pendingOverlay = true
                        requestOverlayPermission()
                    }
                } else {
                    pendingOverlay = false
                    stopService(Intent(this@MainActivity, FloatingCatService::class.java))
                }
            }
        }

        @JavascriptInterface fun hasOverlayPermission(): Boolean =
            Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(this@MainActivity)

        @JavascriptInterface fun hasInputPermission(): Boolean = isInputServiceEnabled()

        @JavascriptInterface fun setOverlaySize(percent: Int) {
            val size = percent.coerceIn(30, 200)
            getSharedPreferences("bongo", MODE_PRIVATE).edit().putInt("size", size).apply()
            FloatingCatService.resize(size)
        }

        @JavascriptInterface fun setMouseTracking(enabled: Boolean) {
            getSharedPreferences("bongo", MODE_PRIVATE).edit().putBoolean("mouseTracking", enabled).apply()
            FloatingCatService.clickSensor(enabled)
        }

        @JavascriptInterface fun setFpsLook(enabled: Boolean) {
            // Android routes requested relative mouse events exclusively to AccessibilityService.
            // Keep this disabled so FPS camera movement and clicks remain with the game.
            getSharedPreferences("bongo", MODE_PRIVATE).edit().putBoolean("fpsLook", false).apply()
            InputMonitorService.refresh()
        }

        @JavascriptInterface fun hasFpsLook(): Boolean = false

        @JavascriptInterface fun hasMouseTracking(): Boolean =
            getSharedPreferences("bongo", MODE_PRIVATE).getBoolean("mouseTracking", false)

        @JavascriptInterface fun getOverlaySize(): Int =
            getSharedPreferences("bongo", MODE_PRIVATE).getInt("size", 100)

        @JavascriptInterface fun setMoveMode(enabled: Boolean) {
            getSharedPreferences("bongo", MODE_PRIVATE).edit().putBoolean("moveMode", enabled).apply()
            FloatingCatService.moveMode(enabled)
        }

        @JavascriptInterface fun hasMoveMode(): Boolean =
            getSharedPreferences("bongo", MODE_PRIVATE).getBoolean("moveMode", false)

        @JavascriptInterface fun setKeyCapture(enabled: Boolean) {
            getSharedPreferences("bongo", MODE_PRIVATE).edit().putBoolean("keyCapture", enabled).apply()
            InputMonitorService.refresh()
        }

        @JavascriptInterface fun hasKeyCapture(): Boolean =
            getSharedPreferences("bongo", MODE_PRIVATE).getBoolean("keyCapture", true)

        @JavascriptInterface fun getAndroidApiLevel(): Int = Build.VERSION.SDK_INT
    }

    override fun onResume() {
        super.onResume()
        if (!::webView.isInitialized) return
        val allowed = Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(this)
        if (pendingOverlay && allowed) {
            pendingOverlay = false
            startService(Intent(this, FloatingCatService::class.java))
        }
        webView.evaluateJavascript(
            "document.querySelector('#permission-status').textContent = " +
                "'Phủ màn hình: ${if (allowed) "dabat" else "chuabat"}. Phím vật lý: ${if (isInputServiceEnabled()) "dabat" else "chuabat"}.'", null
        )
    }

    private fun isInputServiceEnabled(): Boolean {
        val enabled = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty()
        return enabled.contains(InputMonitorService::class.java.name, ignoreCase = true)
    }

    @Deprecated("Deprecated in Android")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == uploadRequest) {
            val result = if (resultCode == RESULT_OK && data?.data != null) arrayOf(data.data!!) else null
            uploadCallback?.onReceiveValue(result)
            uploadCallback = null
        }
    }

    @Deprecated("Deprecated in Android")
    override fun onBackPressed() {
        if (webView.canGoBack()) webView.goBack() else super.onBackPressed()
    }
}
