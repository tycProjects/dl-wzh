// Android / Kotlin / WebView stereo; target: 8cordVR side-by-side VR Box browser and LAN pointer.
package com.eightcord.vr

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.*
import androidx.appcompat.app.AppCompatActivity

class VrActivity : AppCompatActivity() {
    private lateinit var root: FrameLayout
    private lateinit var left: WebView
    private lateinit var right: WebView
    private lateinit var laser: LaserView
    private lateinit var controllerLabel: TextView
    private var server: ControllerServer? = null
    private var pointerX = .5f
    private var pointerY = .5f

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.decorView.systemUiVisibility = (View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or View.SYSTEM_UI_FLAG_LAYOUT_STABLE)
        root = FrameLayout(this)
        val column = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(Color.BLACK) }
        val bar = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(5, 4, 5, 4); setBackgroundColor(0xFF081521.toInt()) }
        val url = EditText(this).apply { setSingleLine(); textSize = 12f; setTextColor(Color.WHITE); setHintTextColor(0xFF8DA6B9.toInt()); hint = "URL ou pesquisa"; setText("https://www.google.com") }
        bar.addView(url, LinearLayout.LayoutParams(0, 46, 1f))
        bar.addView(Button(this).apply { text = "IR"; setOnClickListener { loadAddress(url.text.toString()) } })
        bar.addView(Button(this).apply { text = "⌂"; setOnClickListener { url.setText("https://www.google.com"); loadAddress(url.text.toString()) } })
        bar.addView(Button(this).apply { text = "SAIR"; setOnClickListener { finish() } })
        column.addView(bar, LinearLayout.LayoutParams(-1, 54))
        val pair = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        left = makeWebView(); right = makeWebView()
        pair.addView(left, LinearLayout.LayoutParams(0, -1, 1f)); pair.addView(right, LinearLayout.LayoutParams(0, -1, 1f))
        column.addView(pair, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(column, FrameLayout.LayoutParams(-1, -1))
        laser = LaserView(this); root.addView(laser, FrameLayout.LayoutParams(-1, -1))
        controllerLabel = TextView(this).apply { textSize = 10f; setTextColor(0xFFBDEEFF.toInt()); setBackgroundColor(0x99000000.toInt()); setPadding(8, 5, 8, 5) }
        root.addView(controllerLabel, FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL))
        setContentView(root)
        loadAddress(url.text.toString())
        server = ControllerServer(this) { type, x, y ->
            runOnUiThread {
                pointerX = x; pointerY = y; laser.setPoint(x, y)
                if (type == "pinch") injectTap(x, y)
            }
        }
        try {
            server?.start()
            controllerLabel.text = "Controle: http://${ControllerServer.localIp()}:48124  ·  WebSocket :48123"
        } catch (e: Exception) { controllerLabel.text = "Controle LAN indisponível: ${e.message}" }
    }

    private fun makeWebView() = WebView(this).apply {
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.mediaPlaybackRequiresUserGesture = false
        webChromeClient = WebChromeClient()
        webViewClient = WebViewClient()
        setBackgroundColor(Color.BLACK)
    }

    private fun loadAddress(raw: String) {
        val text = raw.trim()
        if (text.isBlank()) return
        val address = when {
            text.startsWith("http://") || text.startsWith("https://") -> text
            text.contains('.') && !text.contains(' ') -> "https://$text"
            else -> "https://www.google.com/search?q=" + android.net.Uri.encode(text)
        }
        left.loadUrl(address); right.loadUrl(address)
    }

    private fun injectTap(nx: Float, ny: Float) {
        val content = root.getChildAt(0) as? ViewGroup ?: return
        val barHeight = 54f * resources.displayMetrics.density
        val x = nx * root.width
        val y = (barHeight + ny * (root.height - barHeight)).coerceIn(barHeight, root.height.toFloat())
        val down = MotionEvent.obtain(System.currentTimeMillis(), System.currentTimeMillis(), MotionEvent.ACTION_DOWN, x, y, 0)
        val up = MotionEvent.obtain(System.currentTimeMillis(), System.currentTimeMillis() + 70, MotionEvent.ACTION_UP, x, y, 0)
        dispatchTouchEvent(down); dispatchTouchEvent(up); down.recycle(); up.recycle()
    }

    override fun onDestroy() { server?.stop(); left.destroy(); right.destroy(); super.onDestroy() }
}

private class LaserView(context: android.content.Context) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.CYAN; style = Paint.Style.STROKE; strokeWidth = 3f }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; style = Paint.Style.FILL }
    private var px = .5f; private var py = .5f
    fun setPoint(x: Float, y: Float) { px = x; py = y; invalidate() }
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val x = px * width; val y = py * height
        canvas.drawCircle(x, y, 13f, paint); canvas.drawCircle(x, y, 4f, fill)
        canvas.drawLine(x - 22, y, x + 22, y, paint); canvas.drawLine(x, y - 22, x, y + 22, paint)
    }
}
