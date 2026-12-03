package com.example.dynamicisland

import android.animation.ValueAnimator
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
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
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat

class IslandOverlayService : Service() {

    private lateinit var wm: WindowManager
    private lateinit var host: FrameLayout
    private lateinit var pill: LinearLayout
    private lateinit var titleView: TextView
    private lateinit var textView: TextView
    private val handler = Handler(Looper.getMainLooper())
    private var expanded = false
    private var attached = false

    private val collapseRunnable = Runnable { collapse() }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        startAsForeground()
        buildOverlay()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_SHOW -> {
                val title = intent.getStringExtra(EXTRA_TITLE).orEmpty()
                val text = intent.getStringExtra(EXTRA_TEXT).orEmpty()
                show(title, text)
            }
            ACTION_STOP -> {
                stopSelf()
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        if (attached) {
            runCatching { wm.removeView(host) }
            attached = false
        }
        isRunning = false
        super.onDestroy()
    }

    // ---------- Foreground notification ----------
    private fun startAsForeground() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Dynamic Island", NotificationManager.IMPORTANCE_MIN)
        )
        val notif: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Dynamic Island aktif")
            .setContentText("Overlay berjalan di atas aplikasi lain")
            .setOngoing(true)
            .build()

        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(1, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(1, notif)
        }
        isRunning = true
    }

    // ---------- Overlay ----------
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun buildOverlay() {
        host = FrameLayout(this)

        pill = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(6), dp(16), dp(6))
            background = GradientDrawable().apply {
                setColor(Color.BLACK)
                cornerRadius = dp(24).toFloat()
            }
            elevation = dp(8).toFloat()
        }

        titleView = TextView(this).apply {
            setTextColor(Color.WHITE)
            textSize = 14f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            maxLines = 1
        }
        textView = TextView(this).apply {
            setTextColor(Color.LTGRAY)
            textSize = 12f
            maxLines = 2
            visibility = View.GONE
        }
        pill.addView(titleView)
        pill.addView(textView)

        host.addView(
            pill,
            FrameLayout.LayoutParams(dp(110), dp(36), Gravity.TOP or Gravity.CENTER_HORIZONTAL)
        )
        titleView.text = "●"
        titleView.gravity = Gravity.CENTER

        pill.setOnClickListener {
            if (expanded) collapse() else expand()
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = dp(8)
        }

        wm.addView(host, params)
        attached = true
    }

    private fun show(title: String, text: String) {
        titleView.text = title.ifBlank { "Notifikasi" }
        textView.text = text
        titleView.gravity = Gravity.START
        expand()
        handler.removeCallbacks(collapseRunnable)
        handler.postDelayed(collapseRunnable, 4000)
    }

    private fun expand() {
        if (textView.text.isNullOrBlank()) return
        expanded = true
        textView.visibility = View.VISIBLE
        animateSize(dp(320), dp(84))
    }

    private fun collapse() {
        expanded = false
        textView.visibility = View.GONE
        titleView.text = "●"
        titleView.gravity = Gravity.CENTER
        animateSize(dp(110), dp(36))
    }

    private fun animateSize(targetW: Int, targetH: Int) {
        val lp = pill.layoutParams as FrameLayout.LayoutParams
        val startW = if (lp.width > 0) lp.width else pill.width
        val startH = if (lp.height > 0) lp.height else pill.height
        ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 350
            interpolator = OvershootInterpolator(1.1f)
            addUpdateListener {
                val f = it.animatedValue as Float
                lp.width = (startW + (targetW - startW) * f).toInt()
                lp.height = (startH + (targetH - startH) * f).toInt()
                pill.layoutParams = lp
            }
            start()
        }
    }

    companion object {
        const val ACTION_SHOW = "com.example.dynamicisland.SHOW"
        const val ACTION_STOP = "com.example.dynamicisland.STOP"
        const val EXTRA_TITLE = "title"
        const val EXTRA_TEXT = "text"
        private const val CHANNEL_ID = "island_channel"

        @Volatile
        var isRunning = false

        fun start(context: Context) {
            val i = Intent(context, IslandOverlayService::class.java)
            if (Build.VERSION.SDK_INT >= 26) context.startForegroundService(i)
            else context.startService(i)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, IslandOverlayService::class.java))
        }

        fun push(context: Context, title: String, text: String) {
            val i = Intent(context, IslandOverlayService::class.java).apply {
                action = ACTION_SHOW
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_TEXT, text)
            }
            if (Build.VERSION.SDK_INT >= 26) context.startForegroundService(i)
            else context.startService(i)
        }
    }
}
