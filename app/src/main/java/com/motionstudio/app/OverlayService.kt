package com.motionstudio.app

import android.app.*
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.*
import android.widget.*

class OverlayService : Service() {
    companion object {
        @Volatile var running = false
        var onCommand: ((String) -> Unit)? = null
        private var inst: OverlayService? = null
        fun push(state: String, text: String) {
            Handler(Looper.getMainLooper()).post { inst?.show(state, text) }
        }
    }

    private lateinit var wm: WindowManager
    private var bubble: TextView? = null
    private var panel: LinearLayout? = null
    private var status: TextView? = null
    private var bp: WindowManager.LayoutParams? = null
    private val accent = Color.parseColor("#2F6BFF")

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onBind(i: Intent?): IBinder? = null

    override fun onStartCommand(i: Intent?, f: Int, id: Int): Int {
        val ch = "ms_overlay"
        val nm = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) nm.createNotificationChannel(NotificationChannel(ch, "Overlay agen", NotificationManager.IMPORTANCE_LOW))
        val open = PendingIntent.getActivity(this, 0, packageManager.getLaunchIntentForPackage(packageName), PendingIntent.FLAG_IMMUTABLE)
        val n = (if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, ch) else Notification.Builder(this))
            .setContentTitle("Motion Studio").setContentText("Overlay agen aktif")
            .setSmallIcon(applicationInfo.icon).setContentIntent(open).setOngoing(true).build()
        if (Build.VERSION.SDK_INT >= 34) startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE) else startForeground(1, n)
        if (bubble == null) build(i?.getStringExtra("t") ?: "Siap")
        running = true; inst = this
        return START_STICKY
    }

    @Suppress("DEPRECATION")
    private fun type(): Int =
        if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else WindowManager.LayoutParams.TYPE_PHONE

    private fun build(initial: String) {
        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val b = TextView(this).apply {
            text = "AI"; setTextColor(Color.WHITE); textSize = 14f; gravity = Gravity.CENTER
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(accent) }
            elevation = dp(6).toFloat()
        }
        val p = WindowManager.LayoutParams(dp(52), dp(52), type(), WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT)
        p.gravity = Gravity.TOP or Gravity.START; p.x = dp(12); p.y = dp(220)
        var sx = 0f; var sy = 0f; var ox = 0; var oy = 0; var moved = false
        b.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> { sx = e.rawX; sy = e.rawY; ox = p.x; oy = p.y; moved = false }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (e.rawX - sx).toInt(); val dy = (e.rawY - sy).toInt()
                    if (Math.abs(dx) > dp(6) || Math.abs(dy) > dp(6)) moved = true
                    if (moved) { p.x = ox + dx; p.y = oy + dy; wm.updateViewLayout(b, p) }
                }
                MotionEvent.ACTION_UP -> if (!moved) togglePanel()
            }
            true
        }
        wm.addView(b, p); bubble = b; bp = p
        show("idle", initial)
    }

    private fun togglePanel() {
        if (panel != null) { closePanel(); return }
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(14), dp(12), dp(14), dp(12))
            background = GradientDrawable().apply { cornerRadius = dp(14).toFloat(); setColor(Color.parseColor("#14171D")); setStroke(dp(1), Color.parseColor("#2A2F3A")) }
        }
        val s = TextView(this).apply { setTextColor(Color.parseColor("#E8EAF0")); textSize = 13f; maxLines = 6; text = status?.text ?: "Siap" }
        status = s
        val et = EditText(this).apply { hint = "Perintah untuk agen"; setTextColor(Color.WHITE); setHintTextColor(Color.GRAY); textSize = 13f; maxLines = 3 }
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        fun btn(t: String, f: () -> Unit) = Button(this).apply { text = t; isAllCaps = false; textSize = 12f; setOnClickListener { f() } }
        row.addView(btn("Kirim") { val t = et.text.toString().trim(); if (t.isNotEmpty()) { onCommand?.invoke(t); et.setText("") } })
        row.addView(btn("Buka app") { packageManager.getLaunchIntentForPackage(packageName)?.let { startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }; closePanel() })
        row.addView(btn("Tutup") { closePanel() })
        col.addView(s); col.addView(et); col.addView(row)
        val pp = WindowManager.LayoutParams(dp(300), WindowManager.LayoutParams.WRAP_CONTENT, type(),
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH, PixelFormat.TRANSLUCENT)
        pp.gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL; pp.y = dp(120)
        pp.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        col.setOnTouchListener { _, e -> if (e.action == MotionEvent.ACTION_OUTSIDE) closePanel(); false }
        wm.addView(col, pp); panel = col
    }

    private fun closePanel() { panel?.let { try { wm.removeView(it) } catch (_: Exception) {} }; panel = null }

    private fun show(state: String, text: String) {
        bubble?.let {
            (it.background as? GradientDrawable)?.setColor(when (state) { "busy" -> Color.parseColor("#6B7280"); "error" -> Color.parseColor("#B42318"); else -> accent })
            it.text = if (state == "busy") "..." else "AI"
        }
        status?.text = text
    }

    override fun onDestroy() {
        closePanel(); bubble?.let { try { wm.removeView(it) } catch (_: Exception) {} }; bubble = null
        running = false; inst = null
        super.onDestroy()
    }
}
