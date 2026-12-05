package com.soundbooster.app

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import java.lang.ref.WeakReference
import androidx.core.content.ContextCompat

class MainActivity : Activity() {
    companion object {
        private var activeWebView: WeakReference<WebView>? = null
        fun dispatchToWeb(script: String) { activeWebView?.get()?.post { activeWebView?.get()?.evaluateJavascript(script, null) } }
    }
    private lateinit var webView: WebView
    private var fileCallback: android.webkit.ValueCallback<Array<Uri>>? = null
    private val requestOverlay = 4101
    private val requestNotifications = 4102

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        webView = WebView(this)
        webView.settings.javaScriptEnabled = true
        webView.settings.domStorageEnabled = true
        webView.settings.allowFileAccess = true
        webView.settings.mediaPlaybackRequiresUserGesture = true
        webView.webViewClient = WebViewClient()
        webView.webChromeClient = object : WebChromeClient() {
            override fun onShowFileChooser(
                view: WebView?, callback: android.webkit.ValueCallback<Array<Uri>>?,
                params: FileChooserParams?
            ): Boolean {
                fileCallback?.onReceiveValue(null)
                fileCallback = callback
                return try {
                    startActivityForResult(params?.createIntent() ?: Intent(Intent.ACTION_GET_CONTENT).setType("audio/*"), 4200)
                    true
                } catch (_: Exception) {
                    fileCallback = null
                    false
                }
            }
        }
        webView.addJavascriptInterface(AndroidBridge(), "AndroidBridge")
        setContentView(webView)
        activeWebView = WeakReference(webView)
        webView.loadUrl("file:///android_asset/Sound-Booster.html")
        requestNotificationPermissionIfNeeded()
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), requestNotifications)
        }
    }

    inner class AndroidBridge {
        @JavascriptInterface fun requestOverlay() = runOnUiThread {
            if (!Settings.canDrawOverlays(this@MainActivity)) {
                val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName"))
                startActivityForResult(intent, requestOverlay)
                Toast.makeText(this@MainActivity, "Sound Booster için diğer uygulamaların üzerinde gösterme iznini aç.", Toast.LENGTH_LONG).show()
            } else {
                startOverlayService()
            }
        }

        @JavascriptInterface fun setAppVolume(value: Int) {
            getSharedPreferences("booster", MODE_PRIVATE).edit().putInt("app_volume", value.coerceIn(0, 500)).apply()
            OverlayService.updateAppVolume(value.coerceIn(0, 500))
        }

        @JavascriptInterface fun setBoosterEnabled(value: Boolean) {
            getSharedPreferences("booster", MODE_PRIVATE).edit().putBoolean("enabled", value).apply()
            OverlayService.updateEnabled(value)
        }

        @JavascriptInterface fun getAppVolume(): Int = getSharedPreferences("booster", MODE_PRIVATE).getInt("app_volume", 100)
        @JavascriptInterface fun getBoosterEnabled(): Boolean = getSharedPreferences("booster", MODE_PRIVATE).getBoolean("enabled", true)
        @JavascriptInterface fun getAutoStart(): Boolean = getSharedPreferences("booster", MODE_PRIVATE).getBoolean("auto_start", false)

        @JavascriptInterface fun setAutoStart(value: Boolean) {
            getSharedPreferences("booster", MODE_PRIVATE).edit().putBoolean("auto_start", value).apply()
            Toast.makeText(this@MainActivity,
                if (value) "Yeniden başlatma seçeneği açıldı. Telefon ayarları pil kısıtlaması uygulayabilir." else "Otomatik başlatma kapatıldı.",
                Toast.LENGTH_LONG).show()
        }

        @JavascriptInterface fun setSystemMediaVolume(percent: Int) {
            setMediaVolume(percent)
        }
    }

    private fun setMediaVolume(percent: Int) {
        val audioManager = getSystemService(AUDIO_SERVICE) as AudioManager
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        val target = (max * percent.coerceIn(0, 100) / 100f).toInt()
        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
    }

    private fun startOverlayService() {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestNotificationPermissionIfNeeded()
        }
        val intent = Intent(this, OverlayService::class.java).setAction(OverlayService.ACTION_SHOW)
        ContextCompat.startForegroundService(this, intent)
        Toast.makeText(this, "Yüzen kontrol etkinleştirildi.", Toast.LENGTH_SHORT).show()
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == requestOverlay && Settings.canDrawOverlays(this)) startOverlayService()
        if (requestCode == 4200) {
            fileCallback?.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(resultCode, data))
            fileCallback = null
        }
    }

    override fun onBackPressed() {
        if (::webView.isInitialized && webView.canGoBack()) webView.goBack() else super.onBackPressed()
    }

    override fun onDestroy() {
        if (::webView.isInitialized) webView.destroy()
        if (activeWebView?.get() === webView) activeWebView = null
        super.onDestroy()
    }
}
