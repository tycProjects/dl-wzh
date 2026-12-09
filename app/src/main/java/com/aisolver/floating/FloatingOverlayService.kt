package com.aisolver.floating

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import androidx.core.app.NotificationCompat

class FloatingOverlayService : Service() {

    private lateinit var windowManager: WindowManager
    private lateinit var overlayView: View
    private lateinit var params: WindowManager.LayoutParams
    private var panelWidthDp = 305
    private var panelHeightDp = 450

    companion object {
        var instance: FloatingOverlayService? = null
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
        startSafeForegroundNotification()

        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        overlayView = LayoutInflater.from(this).inflate(R.layout.layout_floating_panel, null)

        val layoutType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            layoutType,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 30
            y = 140
        }

        setupPanelUI()
        windowManager.addView(overlayView, params)
    }

    private fun startSafeForegroundNotification() {
        val channelId = "ai_solver_overlay_channel"
        val manager = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "AI Solver Floating Panel",
                NotificationManager.IMPORTANCE_LOW
            )
            manager.createNotificationChannel(channel)
        }
        val notification: Notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle("AI Solver Aktif")
            .setContentText("Panel kunci jawaban mengambang siap")
            .setSmallIcon(R.drawable.ic_minecraft_block)
            .setOngoing(true)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(101, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(101, notification)
        }
    }

    private fun setupPanelUI() {
        val prefs = getSharedPreferences("ai_solver_prefs", Context.MODE_PRIVATE)
        val rootContainer = overlayView.findViewById<FrameLayout>(R.id.floatingRootContainer)
        val minimizedBubble = overlayView.findViewById<FrameLayout>(R.id.minimizedBubbleView)
        val expandedPanelCard = overlayView.findViewById<View>(R.id.expandedPanelCard)
        val expandedPanel = overlayView.findViewById<FrameLayout>(R.id.expandedPanelView)
        val headerBar = overlayView.findViewById<LinearLayout>(R.id.panelHeaderBar)

        val btnSizeDown = overlayView.findViewById<View>(R.id.btnSizeDown)
        val btnSizeUp = overlayView.findViewById<View>(R.id.btnSizeUp)
        val btnMinimize = overlayView.findViewById<View>(R.id.btnMinimizeBubble)
        val btnClose = overlayView.findViewById<View>(R.id.btnCloseOverlay)
        val btnClearAnswers = overlayView.findViewById<View>(R.id.btnClearAnswers)

        val seekOpacity = overlayView.findViewById<SeekBar>(R.id.seekOpacity)
        val tvOpacity = overlayView.findViewById<TextView>(R.id.tvOpacityPercent)
        val etPanelKey = overlayView.findViewById<EditText>(R.id.etPanelApiKey)
        val tvAnswerKeysList = overlayView.findViewById<TextView>(R.id.tvAnswerKeysList)

        val btnStartSolver = overlayView.findViewById<View>(R.id.btnStartSolver)
        val btnStopSolverOff = overlayView.findViewById<View>(R.id.btnStopSolverOff)

        etPanelKey.setText(prefs.getString("groq_api_key", ""))
        etPanelKey.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                prefs.edit().putString("groq_api_key", s?.toString()?.trim() ?: "").apply()
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        seekOpacity.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                val safePercent = progress.coerceAtLeast(20)
                tvOpacity.text = "$safePercent%"
                rootContainer.alpha = safePercent / 100f
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })

        val density = resources.displayMetrics.density
        btnSizeDown.setOnClickListener {
            panelWidthDp = (panelWidthDp - 25).coerceAtLeast(240)
            panelHeightDp = (panelHeightDp - 40).coerceAtLeast(320)
            expandedPanel.layoutParams.width = (panelWidthDp * density).toInt()
            expandedPanel.layoutParams.height = (panelHeightDp * density).toInt()
            expandedPanel.requestLayout()
        }
        btnSizeUp.setOnClickListener {
            panelWidthDp = (panelWidthDp + 25).coerceAtMost(380)
            panelHeightDp = (panelHeightDp + 40).coerceAtMost(620)
            expandedPanel.layoutParams.width = (panelWidthDp * density).toInt()
            expandedPanel.layoutParams.height = (panelHeightDp * density).toInt()
            expandedPanel.requestLayout()
        }

        btnMinimize.setOnClickListener {
            expandedPanelCard.visibility = View.GONE
            minimizedBubble.visibility = View.VISIBLE
        }

        minimizedBubble.setOnClickListener {
            minimizedBubble.visibility = View.GONE
            expandedPanelCard.visibility = View.VISIBLE
        }

        btnClose.setOnClickListener {
            SolverState.isRunning = false
            stopSelf()
        }

        btnClearAnswers.setOnClickListener {
            tvAnswerKeysList.text = "Daftar kunci jawaban dibersihkan."
            updateStatus("Status: Siap.")
        }

        btnStartSolver.setOnClickListener {
            val key = etPanelKey.text.toString().trim()
            if (key.isEmpty()) {
                updateStatus("Error: Isi Groq API Key terlebih dahulu.")
                return@setOnClickListener
            }
            prefs.edit().putString("groq_api_key", key).apply()

            val acc = SolverAccessibilityService.instance
            if (acc == null) {
                SolverState.isRunning = false
                refreshSolverStateUI()
                updateStatus("Izin Aksesibilitas belum aktif.")
                return@setOnClickListener
            }

            SolverState.isRunning = true
            refreshSolverStateUI()
            tvAnswerKeysList.text = "Sedang membaca semua soal..."
            updateStatus("AI Solver ON: Membaca soal tanpa mengklik...")
            acc.triggerSolveCurrentScreen()
        }

        btnStopSolverOff.setOnClickListener {
            SolverState.isRunning = false
            refreshSolverStateUI()
            updateStatus("Status: Off.")
        }

        setupDragGesture(headerBar)
        setupDragGesture(minimizedBubble)
    }

    fun refreshSolverStateUI() {
        overlayView.post {
            val label = overlayView.findViewById<TextView>(R.id.tvStartSolverLabel)
            if (SolverState.isRunning) {
                label?.text = "AI Solver [ON]"
                label?.setTextColor(0xFF6CC349.toInt())
            } else {
                label?.text = "AI Solver"
                label?.setTextColor(0xFFFFFFFF.toInt())
            }
        }
    }

    fun showAllAnswerKeys(answerKeysText: String) {
        overlayView.post {
            SolverState.isRunning = false
            refreshSolverStateUI()
            updateStatus("Selesai! Kunci jawaban semua soal ditampilkan di bawah.")
            overlayView.findViewById<TextView>(R.id.tvAnswerKeysList)?.text = answerKeysText
            overlayView.findViewById<ScrollView>(R.id.scrollAnswerKeys)?.scrollTo(0, 0)
        }
    }

    fun updateStatus(message: String) {
        overlayView.post {
            overlayView.findViewById<TextView>(R.id.tvSolverStatus)?.text = message
        }
    }

    private fun setupDragGesture(dragTarget: View) {
        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f

        dragTarget.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    false
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - initialTouchX).toInt()
                    val dy = (event.rawY - initialTouchY).toInt()
                    if (Math.abs(dx) > 5 || Math.abs(dy) > 5) {
                        params.x = initialX + dx
                        params.y = initialY + dy
                        windowManager.updateViewLayout(overlayView, params)
                        true
                    } else {
                        false
                    }
                }
                else -> false
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        instance = null
        if (::overlayView.isInitialized) {
            windowManager.removeView(overlayView)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
