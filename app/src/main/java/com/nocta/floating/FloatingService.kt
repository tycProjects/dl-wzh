package com.nocta.floating

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.net.URLEncoder
import kotlin.math.abs

class FloatingService : Service() {

    private lateinit var wm: WindowManager
    private val handler = Handler(Looper.getMainLooper())
    private val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

    private var projection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var sw = 0
    private var sh = 0

    private var bubble: View? = null
    private var box: View? = null
    private var boxParams: WindowManager.LayoutParams? = null
    private var panel: View? = null

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "STOP") { stopSelf(); return START_NOT_STICKY }
        if (projection != null) return START_NOT_STICKY

        startAsForeground()

        val code = intent?.getIntExtra("code", 0) ?: 0
        val data: Intent? = if (Build.VERSION.SDK_INT >= 33)
            intent?.getParcelableExtra("data", Intent::class.java) else @Suppress("DEPRECATION") intent?.getParcelableExtra("data")
        if (data == null) { stopSelf(); return START_NOT_STICKY }

        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        val dm = DisplayMetrics()
        @Suppress("DEPRECATION") wm.defaultDisplay.getRealMetrics(dm)
        sw = dm.widthPixels; sh = dm.heightPixels

        val mpm = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        projection = mpm.getMediaProjection(code, data).also { p ->
            p.registerCallback(object : MediaProjection.Callback() {
                override fun onStop() { stopSelf() }
            }, handler)
            virtualDisplay = p.createVirtualDisplay(
                "nocta", sw, sh, dm.densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, null, null, null
            )
        }
        showBubble()
        return START_NOT_STICKY
    }

    private fun startAsForeground() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("nocta", "Nocta Floating", NotificationManager.IMPORTANCE_LOW))
        val stop = PendingIntent.getService(
            this, 0, Intent(this, FloatingService::class.java).setAction("STOP"),
            PendingIntent.FLAG_IMMUTABLE
        )
        val n = Notification.Builder(this, "nocta")
            .setContentTitle("Nocta Floating aktif")
            .setSmallIcon(android.R.drawable.ic_menu_search)
            .addAction(Notification.Action.Builder(null, "Matikan", stop).build())
            .build()
        if (Build.VERSION.SDK_INT >= 29)
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
        else startForeground(1, n)
    }

    private fun overlayParams(w: Int, h: Int, focusable: Boolean = false) = WindowManager.LayoutParams(
        w, h,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
        PixelFormat.TRANSLUCENT
    ).apply { gravity = Gravity.TOP or Gravity.START }

    // ---------- Tombol melayang ----------
    private fun showBubble() {
        val size = dp(52)
        val v = TextView(this).apply {
            text = "N"; textSize = 20f; setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL; setColor(Color.parseColor("#E61A237E"))
                setStroke(dp(2), Color.parseColor("#00E5FF"))
            }
        }
        val p = overlayParams(size, size).apply { x = dp(8); y = dp(200) }
        draggable(v, p) { toggleBox() }
        wm.addView(v, p)
        bubble = v
    }

    private fun draggable(v: View, p: WindowManager.LayoutParams, onClick: () -> Unit) {
        var dx = 0f; var dy = 0f; var sx = 0; var sy = 0; var moved = false
        v.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> { dx = e.rawX; dy = e.rawY; sx = p.x; sy = p.y; moved = false }
                MotionEvent.ACTION_MOVE -> {
                    if (abs(e.rawX - dx) > dp(6) || abs(e.rawY - dy) > dp(6)) moved = true
                    if (moved) { p.x = sx + (e.rawX - dx).toInt(); p.y = sy + (e.rawY - dy).toInt(); wm.updateViewLayout(v, p) }
                }
                MotionEvent.ACTION_UP -> if (!moved) onClick()
            }
            true
        }
    }

    // ---------- Kotak seleksi ----------
    private fun toggleBox() { if (box == null) showBox() else hideBox() }

    private fun hideBox() { box?.let { wm.removeView(it) }; box = null }

    private fun showBox() {
        closePanel()
        val root = FrameLayout(this).apply {
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#1A00E5FF"))
                setStroke(dp(3), Color.parseColor("#00E5FF"))
                cornerRadius = dp(8).toFloat()
            }
        }
        val p = overlayParams(sw - dp(48), dp(220)).apply { x = dp(24); y = dp(300) }

        fun chip(label: String, color: String, gravity: Int, margin: Int, click: () -> Unit) =
            TextView(this).apply {
                text = label; textSize = 20f; setTextColor(Color.WHITE); this.gravity = Gravity.CENTER
                background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor(color)) }
                layoutParams = FrameLayout.LayoutParams(dp(44), dp(44), gravity).apply {
                    setMargins(margin, dp(4), margin, dp(4))
                }
                setOnClickListener { click() }
            }

        root.addView(chip("✓", "#2E7D32", Gravity.TOP or Gravity.END, dp(4)) { onConfirm() })
        root.addView(chip("✕", "#C62828", Gravity.TOP or Gravity.START, dp(4)) { hideBox() })

        // pegangan resize di pojok kanan bawah
        val handle = TextView(this).apply {
            text = "◢"; textSize = 22f; setTextColor(Color.parseColor("#00E5FF")); gravity = Gravity.CENTER
            layoutParams = FrameLayout.LayoutParams(dp(48), dp(48), Gravity.BOTTOM or Gravity.END)
        }
        var rx = 0f; var ry = 0f; var rw = 0; var rh = 0
        handle.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> { rx = e.rawX; ry = e.rawY; rw = p.width; rh = p.height }
                MotionEvent.ACTION_MOVE -> {
                    p.width = (rw + (e.rawX - rx)).toInt().coerceIn(dp(120), sw - p.x)
                    p.height = (rh + (e.rawY - ry)).toInt().coerceIn(dp(100), sh - p.y)
                    wm.updateViewLayout(root, p)
                }
            }
            true
        }
        root.addView(handle)

        draggable(root, p) {}
        wm.addView(root, p)
        box = root; boxParams = p
    }

    // ---------- Tangkap + OCR ----------
    private fun onConfirm() {
        val b = box ?: return
        val p = boxParams ?: return
        val rect = Rect(p.x, p.y, p.x + p.width, p.y + p.height)
        b.visibility = View.INVISIBLE
        bubble?.visibility = View.INVISIBLE
        handler.postDelayed({
            capture(rect) { bmp ->
                bubble?.visibility = View.VISIBLE
                b.visibility = View.VISIBLE
                if (bmp == null) {
                    Toast.makeText(this, "Gagal menangkap layar", Toast.LENGTH_SHORT).show()
                } else {
                    recognizer.process(InputImage.fromBitmap(bmp, 0))
                        .addOnSuccessListener { r -> showPanel(r.text.trim().replace(Regex("\\s+"), " ")) }
                        .addOnFailureListener { showPanel("") }
                }
            }
        }, 250)
    }

    private fun capture(rect: Rect, done: (Bitmap?) -> Unit) {
        val vd = virtualDisplay ?: return done(null)
        val reader = ImageReader.newInstance(sw, sh, PixelFormat.RGBA_8888, 2)
        var finished = false
        val timeout = Runnable {
            if (!finished) { finished = true; vd.surface = null; reader.close(); done(null) }
        }
        reader.setOnImageAvailableListener({ r ->
            if (finished) return@setOnImageAvailableListener
            val img = r.acquireLatestImage() ?: return@setOnImageAvailableListener
            finished = true
            handler.removeCallbacks(timeout)
            var out: Bitmap? = null
            try {
                val plane = img.planes[0]
                val pad = plane.rowStride - plane.pixelStride * sw
                val full = Bitmap.createBitmap(sw + pad / plane.pixelStride, sh, Bitmap.Config.ARGB_8888)
                full.copyPixelsFromBuffer(plane.buffer)
                val l = rect.left.coerceIn(0, sw - 1); val t = rect.top.coerceIn(0, sh - 1)
                val w = rect.width().coerceAtMost(sw - l).coerceAtLeast(1)
                val h = rect.height().coerceAtMost(sh - t).coerceAtLeast(1)
                out = Bitmap.createBitmap(full, l, t, w, h)
            } catch (_: Exception) {
            } finally {
                img.close(); vd.surface = null; reader.close()
            }
            done(out)
        }, handler)
        vd.surface = reader.surface
        handler.postDelayed(timeout, 3000)
    }

    // ---------- Panel pilih tujuan ----------
    private fun showPanel(text: String) {
        closePanel()
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(12))
            background = GradientDrawable().apply { setColor(Color.WHITE); cornerRadius = dp(16).toFloat() }
        }
        col.addView(TextView(this).apply {
            this.text = if (text.isEmpty()) "Teks tidak terbaca, coba geser kotaknya." else text
            maxLines = 5; setTextColor(Color.BLACK); textSize = 14f
        })
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, dp(10), 0, 0) }
        fun btn(label: String, color: String, click: () -> Unit) = TextView(this).apply {
            this.text = label; setTextColor(Color.WHITE); gravity = Gravity.CENTER; textSize = 14f
            background = GradientDrawable().apply { setColor(Color.parseColor(color)); cornerRadius = dp(10).toFloat() }
            layoutParams = LinearLayout.LayoutParams(0, dp(44), 1f).apply { setMargins(dp(3), 0, dp(3), 0) }
            setOnClickListener { click() }
        }
        if (text.isNotEmpty()) {
            row.addView(btn("Google", "#1A73E8") { openUrl("https://www.google.com/search?q=" + enc(text)) })
            row.addView(btn("Gemini", "#6B4EFF") { openGemini(text) })
            row.addView(btn("ChatGPT", "#10A37F") { openUrl("https://chatgpt.com/?q=" + enc("Jawab soal ini: $text")) })
        }
        row.addView(btn("✕", "#757575") { closePanel() }.also {
            it.layoutParams = LinearLayout.LayoutParams(dp(48), dp(44)).apply { setMargins(dp(3), 0, 0, 0) }
        })
        col.addView(row)

        val p = overlayParams(sw - dp(32), WindowManager.LayoutParams.WRAP_CONTENT).apply {
            x = dp(16); y = sh - dp(260)
        }
        wm.addView(col, p)
        panel = col
    }

    private fun closePanel() { panel?.let { wm.removeView(it) }; panel = null }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    private fun openUrl(url: String) {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        closePanel()
    }

    private fun openGemini(text: String) {
        // Gemini belum punya deep link resmi untuk isi otomatis: teks disalin, tinggal tempel.
        (getSystemService(CLIPBOARD_SERVICE) as ClipboardManager)
            .setPrimaryClip(ClipData.newPlainText("soal", text))
        Toast.makeText(this, "Teks disalin, tempel di Gemini", Toast.LENGTH_LONG).show()
        val app = packageManager.getLaunchIntentForPackage("com.google.android.apps.bard")
        val i = app ?: Intent(Intent.ACTION_VIEW, Uri.parse("https://gemini.google.com/app"))
        startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        closePanel()
    }

    override fun onDestroy() {
        closePanel(); hideBox()
        bubble?.let { wm.removeView(it) }; bubble = null
        virtualDisplay?.release(); projection?.stop(); projection = null
        recognizer.close()
        super.onDestroy()
    }
}
