package com.example.ioslockscreen

import android.app.*
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.view.*
import android.widget.FrameLayout
import kotlin.math.abs

class EdgeGestureService : Service() {
    private var wm: WindowManager? = null
    private var touchZone: View? = null

    override fun onCreate() {
        super.onCreate()
        val channel = "ios_gesture"
        if (Build.VERSION.SDK_INT >= 26) {
            getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(channel, "iOS Lock Screen gesture", NotificationManager.IMPORTANCE_MIN)
            )
        }
        val builder = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, channel)
            else Notification.Builder(this)
        startForeground(30, builder.setSmallIcon(android.R.drawable.ic_lock_idle_lock)
            .setContentTitle("iOS Lock Screen").setContentText("Жест сверху слева активен").build())
        if (android.provider.Settings.canDrawOverlays(this)) addZone()
    }

    private fun addZone() {
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        val view = FrameLayout(this)
        val params = WindowManager.LayoutParams(
            dp(92), dp(150),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.LEFT }
        var x = 0f
        var y = 0f
        view.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { x = e.rawX; y = e.rawY; true }
                MotionEvent.ACTION_UP -> {
                    val dx = e.rawX - x
                    val dy = e.rawY - y
                    if (dy > dp(48) && abs(dy) > abs(dx) * 1.15f) {
                        startActivity(Intent(this, LockScreenActivity::class.java)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP))
                    }
                    true
                }
                else -> true
            }
        }
        touchZone = view
        try { wm?.addView(view, params) } catch (_: Exception) { touchZone = null }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    override fun onDestroy() {
        try { touchZone?.let { wm?.removeView(it) } } catch (_: Exception) {}
        touchZone = null
        super.onDestroy()
    }
    override fun onBind(intent: Intent?): IBinder? = null
}
