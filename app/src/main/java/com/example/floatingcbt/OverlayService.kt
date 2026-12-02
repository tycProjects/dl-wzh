package com.example.floatingcbt

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.TextView
import androidx.core.app.NotificationCompat

class OverlayService : Service() {

    private lateinit var windowManager: WindowManager
    private lateinit var overlayView: View
    private lateinit var params: WindowManager.LayoutParams
    private lateinit var tvNotes: TextView
    private lateinit var tvAnswer: TextView
    private lateinit var btnAnswer: Button

    private var captureManager: ScreenCaptureManager? = null
    private var fontSizeSp = 16f
    private val handler = Handler(Looper.getMainLooper())

    private val prefs by lazy { getSharedPreferences("overlay_prefs", MODE_PRIVATE) }

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        createChannel()
        startForeground(1, buildNotification())
        showOverlay()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val resultCode = intent?.getIntExtra("capture_result_code", -1) ?: -1
        val data = if (Build.VERSION.SDK_INT >= 33) {
            intent?.getParcelableExtra("capture_data", Intent::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent?.getParcelableExtra<Intent>("capture_data")
        }

        if (resultCode != -1 && data != null) {
            captureManager?.release()
            captureManager = ScreenCaptureManager(applicationContext) { bitmap ->
                onScreenshot(bitmap)
            }.also { it.start(resultCode, data) }
        }

        loadNotes()
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        captureManager?.release()
        if (::overlayView.isInitialized) {
            try { windowManager.removeView(overlayView) } catch (_: Exception) {}
        }
        super.onDestroy()
    }

    private fun showOverlay() {
        val inflater = getSystemService(LAYOUT_INFLATER_SERVICE) as LayoutInflater
        overlayView = inflater.inflate(R.layout.overlay_panel, null)

        tvNotes = overlayView.findViewById(R.id.tvNotes)
        tvAnswer = overlayView.findViewById(R.id.tvAnswer)
        btnAnswer = overlayView.findViewById(R.id.btnAnswer)

        loadNotes()

        params = WindowManager.LayoutParams(
            dp(340), dp(520),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(16); y = dp(100)
        }

        val header = overlayView.findViewById<View>(R.id.header)
        header.setOnTouchListener(object : View.OnTouchListener {
            private var startX = 0
            private var startY = 0
            private var touchX = 0f
            private var touchY = 0f

            override fun onTouch(v: View, event: MotionEvent): Boolean {
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        startX = params.x
                        startY = params.y
                        touchX = event.rawX
                        touchY = event.rawY
                        return true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        params.x = startX + (event.rawX - touchX).toInt()
                        params.y = startY + (event.rawY - touchY).toInt()
                        windowManager.updateViewLayout(overlayView, params)
                        return true
                    }
                }
                return false
            }
        })

        overlayView.findViewById<Button>(R.id.btnClose).setOnClickListener {
            stopSelf()
        }

        overlayView.findViewById<Button>(R.id.btnReload).setOnClickListener {
            loadNotes()
        }

        overlayView.findViewById<Button>(R.id.btnBigger).setOnClickListener {
            fontSizeSp = (fontSizeSp + 2f).coerceAtMost(32f)
            tvNotes.textSize = fontSizeSp
            tvAnswer.textSize = fontSizeSp
        }

        overlayView.findViewById<Button>(R.id.btnSmaller).setOnClickListener {
            fontSizeSp = (fontSizeSp - 2f).coerceAtLeast(10f)
            tvNotes.textSize = fontSizeSp
            tvAnswer.textSize = fontSizeSp
        }

        btnAnswer.setOnClickListener {
            val cm = captureManager
            if (cm == null) {
                tvAnswer.text = "Sesi screenshot belum aktif. Tekan Mulai Overlay lagi."
                return@setOnClickListener
            }
            tvAnswer.text = "Membaca layar..."
            btnAnswer.isEnabled = false
            cm.capture()
        }

        windowManager.addView(overlayView, params)
    }

    private fun onScreenshot(bitmap: Bitmap?) {
        if (bitmap == null) {
            tvAnswer.text = "Gagal menangkap layar."
            btnAnswer.isEnabled = true
            return
        }

        val apiKey = prefs.getString("groq_api_key", "").orEmpty()
        if (apiKey.isBlank()) {
            tvAnswer.text = "API key Groq belum diisi."
            btnAnswer.isEnabled = true
            return
        }

        val subject = prefs.getString("subject_hint", "").orEmpty()

        Thread {
            val result = GroqClient.askVision(apiKey, bitmap, subject)
            bitmap.recycle()

            handler.post {
                btnAnswer.isEnabled = true
                result.onSuccess { answer ->
                    tvAnswer.text = buildString {
                        append("Jawaban: ")
                        append(answer.jawaban)
                        if (answer.alasan.isNotBlank()) {
                            append("\n\n")
                            append(answer.alasan)
                        }
                    }
                }.onFailure { err ->
                    tvAnswer.text = "Error: ${err.message}"
                }
            }
        }.start()
    }

    private fun loadNotes() {
        tvNotes.text = prefs.getString(
            "notes",
            "Belum ada catatan.\nIsi dari aplikasi utama lalu tekan Mulai Overlay."
        ) ?: ""
        tvNotes.textSize = fontSizeSp
        if (::tvAnswer.isInitialized) tvAnswer.textSize = fontSizeSp
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(
                NotificationChannel(
                    "overlay_channel",
                    "Floating Overlay",
                    NotificationManager.IMPORTANCE_LOW
                )
            )
        }
    }

    private fun buildNotification(): Notification {
        val pendingIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, "overlay_channel")
            .setContentTitle("Floating CBT Assistant")
            .setContentText("Overlay + Groq vision aktif")
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .build()
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()
}
