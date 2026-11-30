package dev.ryu.corner

import android.app.*
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.*
import android.os.*
import android.view.*
import android.widget.TextView

class CrossView(c: Context, private val col: Int, private val shape: String) : View(c) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = col; strokeWidth = 6f; style = Paint.Style.STROKE }
    override fun onDraw(cv: Canvas) {
        val w = width / 2f; val h = height / 2f; val a = width / 2f
        when (shape) {
            "dot" -> { p.style = Paint.Style.FILL; cv.drawCircle(w, h, a / 8, p); p.style = Paint.Style.STROKE }
            "circle" -> { cv.drawCircle(w, h, a * .65f, p); p.style = Paint.Style.FILL; cv.drawCircle(w, h, 4f, p); p.style = Paint.Style.STROKE }
            "x" -> {
                cv.drawLine(w - a * .6f, h - a * .6f, w - a * .15f, h - a * .15f, p); cv.drawLine(w + a * .15f, h + a * .15f, w + a * .6f, h + a * .6f, p)
                cv.drawLine(w + a * .6f, h - a * .6f, w + a * .15f, h - a * .15f, p); cv.drawLine(w - a * .15f, h + a * .15f, w - a * .6f, h + a * .6f, p)
            }
            else -> {
                cv.drawLine(w, 0f, w, h - a * .25f, p); cv.drawLine(w, h + a * .25f, w, height.toFloat(), p)
                cv.drawLine(0f, h, w - a * .25f, h, p); cv.drawLine(w + a * .25f, h, width.toFloat(), h, p)
            }
        }
    }
}

class OverlayService : Service() {
    private lateinit var wm: WindowManager
    private var cross: View? = null
    private var hud: TextView? = null
    private val handler = Handler(Looper.getMainLooper())
    private val tick = object : Runnable {
        override fun run() {
            val cpu = Sys.cpu().let { if (it < 0) "-" else "$it%" }
            hud?.text = "RAM ${Sys.ram(this@OverlayService)}%\nCPU $cpu\nNET ${Sys.netKBs()} KB/s"
            handler.postDelayed(this, 1000)
        }
    }

    override fun onBind(i: Intent?): IBinder? = null

    override fun onStartCommand(i: Intent?, f: Int, id: Int): Int {
        startFg()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        clear()
        val d = resources.displayMetrics.density
        if (i?.getBooleanExtra("cross", false) == true) {
            val s = (i.getIntExtra("size", 44) * d * 1.5f).toInt()
            val color = try { Color.parseColor(i.getStringExtra("color")) } catch (e: Exception) { Color.WHITE }
            cross = CrossView(this, color, i.getStringExtra("style") ?: "plus")
            wm.addView(cross, lp(s, s, Gravity.CENTER, true))
        }
        if (i?.getBooleanExtra("hud", false) == true) {
            val lpHud = lp(WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.START, false)
            lpHud.x = (16 * d).toInt(); lpHud.y = (120 * d).toInt()
            hud = TextView(this).apply {
                setTextColor(Color.WHITE); textSize = 12f; setBackgroundColor(0xCC000000.toInt()); setPadding(24, 16, 24, 16)
                var dx = 0f; var dy = 0f; var sx = 0; var sy = 0
                setOnTouchListener { v, e ->
                    when (e.action) {
                        MotionEvent.ACTION_DOWN -> { dx = e.rawX; dy = e.rawY; sx = lpHud.x; sy = lpHud.y }
                        MotionEvent.ACTION_MOVE -> { lpHud.x = sx + (e.rawX - dx).toInt(); lpHud.y = sy + (e.rawY - dy).toInt(); wm.updateViewLayout(v, lpHud) }
                    }
                    true
                }
            }
            wm.addView(hud, lpHud)
            handler.post(tick)
        }
        if (cross == null && hud == null) stopSelf()
        return START_NOT_STICKY
    }

    private fun lp(w: Int, h: Int, g: Int, notTouch: Boolean) = WindowManager.LayoutParams(
        w, h, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            (if (notTouch) WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE else 0),
        PixelFormat.TRANSLUCENT).apply { gravity = g }

    private fun clear() {
        handler.removeCallbacks(tick)
        cross?.let { wm.removeView(it) }; hud?.let { wm.removeView(it) }
        cross = null; hud = null
    }

    private fun startFg() {
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(NotificationChannel("ov", "Overlay", NotificationManager.IMPORTANCE_LOW))
        val n = Notification.Builder(this, "ov").setContentTitle("RYUXIE CORNER").setContentText("Overlay aktif")
            .setSmallIcon(android.R.drawable.ic_menu_compass).build()
        if (Build.VERSION.SDK_INT >= 34) startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE) else startForeground(1, n)
    }

    override fun onDestroy() { clear(); super.onDestroy() }
}
