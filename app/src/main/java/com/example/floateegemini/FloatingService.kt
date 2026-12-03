package com.example.floateegemini

import android.annotation.SuppressLint
import android.app.*
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.camera2.CameraManager
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.*
import android.provider.Settings
import android.util.Base64
import android.view.*
import android.webkit.*
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.NotificationCompat
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.util.Locale
import kotlin.math.abs

class FloatingService : Service() {

    companion object {
        const val ACTION_SHOW_BUBBLE = "ACTION_SHOW_BUBBLE"
        const val ACTION_START_PROJECTION = "ACTION_START_PROJECTION"
        const val ACTION_RESTORE_OVERLAY = "ACTION_RESTORE_OVERLAY"
        const val CROP_FULL = 0
        const val CROP_TOP = 1
        const val CROP_MIDDLE = 2
        const val CROP_BOTTOM = 3
    }

    private lateinit var windowManager: WindowManager
    private var floatingView: View? = null
    private lateinit var params: WindowManager.LayoutParams

    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null

    private var capturedImageUri: Uri? = null
    private var capturedImageBase64: String? = null
    private var pendingPromptText: String = ""
    private var filePathCallback: ValueCallback<Array<Uri>>? = null

    private var isFlashOn = false
    private var isSemiTransparent = false
    private var isBubbleLocked = false
    private var isGeminiExpanded = false
    private var focusTimer: CountDownTimer? = null

    // Watchdog anti-hilang di semua aplikasi (termasuk game fullscreen / aplikasi edukasi / mode imersif)
    private val watchdogHandler = Handler(Looper.getMainLooper())
    private val overlayWatchdog = object : Runnable {
        override fun run() {
            pastikanOverlayTetapTampil()
            watchdogHandler.postDelayed(this, 1200L)
        }
    }

    // State Kalkulator Presisi Tinggi (BigDecimal)
    private var calcCurrent = "0"
    private var calcFirstOperand: BigDecimal? = null
    private var calcOperator = ""
    private var calcResetOnNextDigit = false
    private var calcJustEvaluated = false

    private var refBubbleView: LinearLayout? = null
    private var refMenuPanel: FrameLayout? = null
    private var refGeminiPanel: LinearLayout? = null
    private var refWebView: WebView? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action

        tampilkanBubbleJikaBelumAda()

        if (action == ACTION_RESTORE_OVERLAY) {
            pastikanOverlayTetapTampil(forceReattach = true)
            Toast.makeText(this, "Floatee AI dipulihkan ke layar", Toast.LENGTH_SHORT).show()
        }

        if (action == ACTION_START_PROJECTION) {
            startForegroundSafely(withMediaProjection = true)

            val resultCode = intent.getIntExtra("RESULT_CODE", Activity.RESULT_CANCELED)
            val data: Intent? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra("DATA", Intent::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra("DATA")
            }

            val autoScanAfter = intent.getBooleanExtra("AUTO_SCAN_AFTER", false)
            val promptFromIntent = intent.getStringExtra("PENDING_PROMPT") ?: ""
            val cropMode = intent.getIntExtra("CROP_MODE", CROP_FULL)

            if (resultCode == Activity.RESULT_OK && data != null) {
                try {
                    val projectionManager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                    mediaProjection?.stop()
                    mediaProjection = projectionManager.getMediaProjection(resultCode, data)

                    mediaProjection?.registerCallback(object : MediaProjection.Callback() {
                        override fun onStop() {
                            super.onStop()
                            virtualDisplay?.release()
                            imageReader?.close()
                            mediaProjection = null
                        }
                    }, Handler(Looper.getMainLooper()))

                    setupPersistentScreenReader()
                    Toast.makeText(this, "Scan Layar Pro Siap!", Toast.LENGTH_SHORT).show()

                    if (autoScanAfter && refBubbleView != null && refMenuPanel != null && refGeminiPanel != null && refWebView != null) {
                        Handler(Looper.getMainLooper()).postDelayed({
                            jalankanScanDanBukaGemini(
                                refBubbleView!!,
                                refMenuPanel!!,
                                refGeminiPanel!!,
                                refWebView!!,
                                promptFromIntent,
                                cropMode
                            )
                        }, 350)
                    }
                } catch (e: Exception) {
                    Toast.makeText(this, "Gagal inisialisasi layar: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        } else {
            startForegroundSafely(withMediaProjection = (mediaProjection != null))
        }

        return START_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        // Pastikan service & bubble tetap hidup saat aplikasi utama ditutup dari Recent Apps
        val restartIntent = Intent(applicationContext, FloatingService::class.java).apply {
            action = ACTION_SHOW_BUBBLE
        }
        val pendingIntent = PendingIntent.getService(
            applicationContext,
            102,
            restartIntent,
            PendingIntent.FLAG_ONE_SHOT or PendingIntent.FLAG_IMMUTABLE
        )
        val alarmManager = getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarmManager.set(AlarmManager.ELAPSED_REALTIME, SystemClock.elapsedRealtime() + 500, pendingIntent)
        super.onTaskRemoved(rootIntent)
    }

    private fun startForegroundSafely(withMediaProjection: Boolean) {
        val channelId = "floatee_overpower_v11"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Floatee AI Pro Sky Edition",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                setShowBadge(false)
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }

        // Ketuk notifikasi untuk memunculkan paksa bubble jika tertutup aplikasi lain
        val restoreIntent = Intent(this, FloatingService::class.java).apply {
            action = ACTION_RESTORE_OVERLAY
        }
        val restorePendingIntent = PendingIntent.getService(
            this,
            105,
            restoreIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle("Floatee AI Pro Aktif")
            .setContentText("Ketuk notifikasi ini jika bubble tertutup aplikasi lain")
            .setSmallIcon(android.R.drawable.ic_menu_camera)
            .setContentIntent(restorePendingIntent)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setOngoing(true)
            .build()

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val serviceType = if (withMediaProjection) {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION or ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                } else {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                }
                startForeground(101, notification, serviceType)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && withMediaProjection) {
                startForeground(101, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
            } else {
                startForeground(101, notification)
            }
        } catch (e: Exception) {
            try {
                startForeground(101, notification)
            } catch (_: Exception) {}
        }
    }

    private fun setupPersistentScreenReader() {
        virtualDisplay?.release()
        imageReader?.close()

        val metrics = resources.displayMetrics
        val width = metrics.widthPixels
        val height = metrics.heightPixels
        val density = metrics.densityDpi

        imageReader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 2)
        virtualDisplay = mediaProjection?.createVirtualDisplay(
            "FloateeOverpowerCapture",
            width, height, density,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            imageReader?.surface, null, null
        )
    }

    private fun createOverlayLayoutParams(focusable: Boolean = false): WindowManager.LayoutParams {
        val layoutFlag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        // Flag optimal agar tetap muncul di atas aplikasi fullscreen, cutout/notch, & mode imersif
        var windowFlags = WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED

        if (!focusable) {
            windowFlags = windowFlags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
        }

        return WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            layoutFlag,
            windowFlags,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = if (::params.isInitialized) params.x else 30
            y = if (::params.isInitialized) params.y else 260
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
    }

    private fun tampilkanBubbleJikaBelumAda() {
        if (!Settings.canDrawOverlays(this)) return
        if (floatingView != null) {
            pastikanOverlayTetapTampil()
            return
        }

        try {
            val view = LayoutInflater.from(this).inflate(R.layout.layout_floating, null)
            floatingView = view
            params = createOverlayLayoutParams(focusable = false)

            windowManager.addView(view, params)
            setupViews(view)

            watchdogHandler.removeCallbacks(overlayWatchdog)
            watchdogHandler.postDelayed(overlayWatchdog, 1200L)
        } catch (e: Exception) {
            Toast.makeText(this, "Error menampilkan bubble: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun pastikanOverlayTetapTampil(forceReattach: Boolean = false) {
        if (!Settings.canDrawOverlays(this)) return
        val view = floatingView
        if (view == null) {
            tampilkanBubbleJikaBelumAda()
            return
        }

        try {
            if (forceReattach || !view.isAttachedToWindow || view.windowToken == null) {
                try {
                    windowManager.removeViewImmediate(view)
                } catch (_: Exception) {}
                params = createOverlayLayoutParams(focusable = false)
                windowManager.addView(view, params)
            } else {
                if (view.visibility != View.VISIBLE) {
                    view.visibility = View.VISIBLE
                }
                // Pastikan koordinat tidak terlempar keluar layar saat rotasi / pindah aplikasi fullscreen
                val metrics = resources.displayMetrics
                val maxW = (metrics.widthPixels - 80).coerceAtLeast(100)
                val maxH = (metrics.heightPixels - 120).coerceAtLeast(100)
                val clampedX = params.x.coerceIn(0, maxW)
                val clampedY = params.y.coerceIn(0, maxH)
                if (clampedX != params.x || clampedY != params.y) {
                    params.x = clampedX
                    params.y = clampedY
                    windowManager.updateViewLayout(view, params)
                }

                // Jika semua panel tertutup & bubble ikut tersembunyi, munculkan kembali bubble
                val anyPanelOpen = (refMenuPanel?.visibility == View.VISIBLE) ||
                        (refGeminiPanel?.visibility == View.VISIBLE) ||
                        (view.findViewById<View>(R.id.calcPanel)?.visibility == View.VISIBLE) ||
                        (view.findViewById<View>(R.id.timerPanel)?.visibility == View.VISIBLE) ||
                        (view.findViewById<View>(R.id.notePanel)?.visibility == View.VISIBLE) ||
                        (view.findViewById<View>(R.id.cropPanel)?.visibility == View.VISIBLE) ||
                        (view.findViewById<View>(R.id.customAskPanel)?.visibility == View.VISIBLE)

                if (!anyPanelOpen && refBubbleView?.visibility != View.VISIBLE) {
                    refBubbleView?.visibility = View.VISIBLE
                }
            }
        } catch (_: Exception) {
            try {
                floatingView = null
                tampilkanBubbleJikaBelumAda()
            } catch (_: Exception) {}
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupViews(rootView: View) {
        val bubbleView = rootView.findViewById<LinearLayout>(R.id.bubbleView)
        val menuPanel = rootView.findViewById<FrameLayout>(R.id.menuPanel)
        val menuCloudView = rootView.findViewById<CloudSkyView>(R.id.menuCloudView)
        val cropPanel = rootView.findViewById<LinearLayout>(R.id.cropPanel)
        val customAskPanel = rootView.findViewById<LinearLayout>(R.id.customAskPanel)
        val calcPanel = rootView.findViewById<LinearLayout>(R.id.calcPanel)
        val timerPanel = rootView.findViewById<LinearLayout>(R.id.timerPanel)
        val notePanel = rootView.findViewById<LinearLayout>(R.id.notePanel)
        val geminiPanel = rootView.findViewById<LinearLayout>(R.id.geminiPanel)

        val headerMenuDrag = rootView.findViewById<View>(R.id.headerMenuDrag)
        val headerCropDrag = rootView.findViewById<View>(R.id.headerCropDrag)
        val headerCustomDrag = rootView.findViewById<View>(R.id.headerCustomDrag)
        val headerCalcDrag = rootView.findViewById<View>(R.id.headerCalcDrag)
        val headerTimerDrag = rootView.findViewById<View>(R.id.headerTimerDrag)
        val headerNoteDrag = rootView.findViewById<View>(R.id.headerNoteDrag)
        val headerGeminiDrag = rootView.findViewById<View>(R.id.headerGeminiDrag)

        val btnScan = rootView.findViewById<Button>(R.id.btnScan)
        val btnCropScan = rootView.findViewById<Button>(R.id.btnCropScan)
        val btnSummarize = rootView.findViewById<Button>(R.id.btnSummarize)
        val btnTranslate = rootView.findViewById<Button>(R.id.btnTranslate)
        val btnSolveMath = rootView.findViewById<Button>(R.id.btnSolveMath)
        val btnExplain = rootView.findViewById<Button>(R.id.btnExplain)
        val btnExtractText = rootView.findViewById<Button>(R.id.btnExtractText)
        val btnReplyChat = rootView.findViewById<Button>(R.id.btnReplyChat)
        val btnDictionary = rootView.findViewById<Button>(R.id.btnDictionary)
        val btnCustomAsk = rootView.findViewById<Button>(R.id.btnCustomAsk)
        val btnOpenTimer = rootView.findViewById<Button>(R.id.btnOpenTimer)
        val btnOpenCalc = rootView.findViewById<Button>(R.id.btnOpenCalc)

        val btnOpenNote = rootView.findViewById<Button>(R.id.btnOpenNote)
        val btnFlashlight = rootView.findViewById<Button>(R.id.btnFlashlight)
        val btnLockBubble = rootView.findViewById<Button>(R.id.btnLockBubble)
        val btnStopService = rootView.findViewById<Button>(R.id.btnStopService)

        val btnCloseMenu = rootView.findViewById<TextView>(R.id.btnCloseMenu)
        val btnCloseCrop = rootView.findViewById<TextView>(R.id.btnCloseCrop)
        val btnCloseCustomAsk = rootView.findViewById<TextView>(R.id.btnCloseCustomAsk)
        val btnCloseCalc = rootView.findViewById<TextView>(R.id.btnCloseCalc)
        val btnCloseTimer = rootView.findViewById<TextView>(R.id.btnCloseTimer)
        val btnCloseNote = rootView.findViewById<TextView>(R.id.btnCloseNote)
        val btnCloseGemini = rootView.findViewById<TextView>(R.id.btnCloseGemini)
        val btnReloadGemini = rootView.findViewById<TextView>(R.id.btnReloadGemini)
        val btnOpacityGemini = rootView.findViewById<TextView>(R.id.btnOpacityGemini)
        val btnResizeGemini = rootView.findViewById<TextView>(R.id.btnResizeGemini)

        val btnCropTop = rootView.findViewById<Button>(R.id.btnCropTop)
        val btnCropMiddle = rootView.findViewById<Button>(R.id.btnCropMiddle)
        val btnCropBottom = rootView.findViewById<Button>(R.id.btnCropBottom)

        val etCustomPrompt = rootView.findViewById<EditText>(R.id.etCustomPrompt)
        val btnSendCustomScan = rootView.findViewById<Button>(R.id.btnSendCustomScan)

        val tvTimerDisplay = rootView.findViewById<TextView>(R.id.tvTimerDisplay)
        val btnTimer5 = rootView.findViewById<Button>(R.id.btnTimer5)
        val btnTimer15 = rootView.findViewById<Button>(R.id.btnTimer15)
        val btnTimer25 = rootView.findViewById<Button>(R.id.btnTimer25)

        val etQuickNote = rootView.findViewById<EditText>(R.id.etQuickNote)
        val btnCopyNote = rootView.findViewById<Button>(R.id.btnCopyNote)
        val btnClearNote = rootView.findViewById<Button>(R.id.btnClearNote)

        val webView = rootView.findViewById<WebView>(R.id.webViewGemini)

        refBubbleView = bubbleView
        refMenuPanel = menuPanel
        refGeminiPanel = geminiPanel
        refWebView = webView

        setupWebView(webView)
        setupCalculator(rootView)

        if (webView.url == null) {
            webView.loadUrl("https://gemini.google.com/app")
        }

        fun attachDragListener(targetView: View, isBubble: Boolean = false, onClickAction: (() -> Unit)? = null) {
            targetView.setOnTouchListener(object : View.OnTouchListener {
                private var initialX = 0
                private var initialY = 0
                private var initialTouchX = 0f
                private var initialTouchY = 0f

                override fun onTouch(v: View, event: MotionEvent): Boolean {
                    val currentScreenW = resources.displayMetrics.widthPixels
                    val currentScreenH = resources.displayMetrics.heightPixels

                    when (event.action) {
                        MotionEvent.ACTION_DOWN -> {
                            initialX = params.x
                            initialY = params.y
                            initialTouchX = event.rawX
                            initialTouchY = event.rawY
                            if (isBubble) v.alpha = 1.0f
                            return true
                        }
                        MotionEvent.ACTION_MOVE -> {
                            if (!isBubble || !isBubbleLocked) {
                                val nextX = initialX + (event.rawX - initialTouchX).toInt()
                                val nextY = initialY + (event.rawY - initialTouchY).toInt()
                                params.x = nextX.coerceIn(0, (currentScreenW - 80).coerceAtLeast(100))
                                params.y = nextY.coerceIn(0, (currentScreenH - 100).coerceAtLeast(100))
                                floatingView?.let { windowManager.updateViewLayout(it, params) }
                            }
                            return true
                        }
                        MotionEvent.ACTION_UP -> {
                            if (isBubble) {
                                v.alpha = 0.85f
                                if (!isBubbleLocked && (abs(event.rawX - initialTouchX) >= 10 || abs(event.rawY - initialTouchY) >= 10)) {
                                    val bubbleW = v.width.coerceAtLeast(100)
                                    params.x = if (params.x + bubbleW / 2 < currentScreenW / 2) 18 else (currentScreenW - bubbleW - 18)
                                    floatingView?.let { windowManager.updateViewLayout(it, params) }
                                }
                            }
                            if (abs(event.rawX - initialTouchX) < 10 && abs(event.rawY - initialTouchY) < 10) {
                                onClickAction?.invoke()
                            }
                            return true
                        }
                    }
                    return false
                }
            })
        }

        attachDragListener(bubbleView, isBubble = true) {
            setWindowFocusable(false)
            menuCloudView.generateRandomClouds()
            bubbleView.visibility = View.GONE
            menuPanel.visibility = View.VISIBLE
            pastikanPanelDiDalamLayar()
        }

        attachDragListener(headerMenuDrag)
        attachDragListener(headerCropDrag)
        attachDragListener(headerCustomDrag)
        attachDragListener(headerCalcDrag)
        attachDragListener(headerTimerDrag)
        attachDragListener(headerNoteDrag)
        attachDragListener(headerGeminiDrag)

        btnCloseMenu.setOnClickListener {
            menuPanel.visibility = View.GONE
            bubbleView.visibility = View.VISIBLE
            setWindowFocusable(false)
        }

        btnCloseGemini.setOnClickListener {
            geminiPanel.visibility = View.GONE
            bubbleView.visibility = View.VISIBLE
            setWindowFocusable(false)
        }

        btnReloadGemini.setOnClickListener {
            webView.reload()
        }

        btnOpacityGemini.setOnClickListener {
            isSemiTransparent = !isSemiTransparent
            geminiPanel.alpha = if (isSemiTransparent) 0.68f else 1.0f
        }

        btnResizeGemini.setOnClickListener {
            isGeminiExpanded = !isGeminiExpanded
            val density = resources.displayMetrics.density
            val lp = geminiPanel.layoutParams
            if (isGeminiExpanded) {
                lp.width = (365 * density).toInt()
                lp.height = (590 * density).toInt()
                Toast.makeText(this, "Mode layar AI diperbesar", Toast.LENGTH_SHORT).show()
            } else {
                lp.width = (338 * density).toInt()
                lp.height = (480 * density).toInt()
                Toast.makeText(this, "Mode layar AI standar", Toast.LENGTH_SHORT).show()
            }
            geminiPanel.layoutParams = lp
            pastikanPanelDiDalamLayar()
        }

        webView.setOnTouchListener { _, event ->
            if (event.action == MotionEvent.ACTION_DOWN) {
                setWindowFocusable(true)
            }
            false
        }

        // 8 Fitur Scan Layar AI Otomatis
        btnScan.setOnClickListener {
            jalankanScanDanBukaGemini(bubbleView, menuPanel, geminiPanel, webView, "Jelaskan isi gambar layar ini secara lengkap dan jelas.", CROP_FULL)
        }

        btnSummarize.setOnClickListener {
            jalankanScanDanBukaGemini(
                bubbleView, menuPanel, geminiPanel, webView,
                "Ringkas isi penting dari layar ini dalam poin-poin singkat dan mudah dipahami.", CROP_FULL
            )
        }

        btnTranslate.setOnClickListener {
            jalankanScanDanBukaGemini(
                bubbleView, menuPanel, geminiPanel, webView,
                "Terjemahkan semua teks yang terlihat di gambar layar ini ke Bahasa Indonesia yang alami.", CROP_FULL
            )
        }

        btnSolveMath.setOnClickListener {
            jalankanScanDanBukaGemini(
                bubbleView, menuPanel, geminiPanel, webView,
                "Jawab soal pada gambar layar ini hanya dengan huruf pilihannya saja (a, b, c, atau d). Jika tidak ada pilihan a, b, c, d, tuliskan langsung kalimat atau jawaban singkatnya saja. Jangan berikan penjelasan apa pun, cukup huruf a, b, c, d atau jawaban singkatnya saja.", CROP_FULL
            )
        }

        btnExplain.setOnClickListener {
            jalankanScanDanBukaGemini(
                bubbleView, menuPanel, geminiPanel, webView,
                "Jelaskan konteks dari layar ini dan periksa apakah informasi di dalamnya akurat atau hanya mitos.", CROP_FULL
            )
        }

        btnExtractText.setOnClickListener {
            jalankanScanDanBukaGemini(
                bubbleView, menuPanel, geminiPanel, webView,
                "Salin dan tuliskan ulang seluruh teks yang terbaca dari gambar layar ini secara rapi tanpa mengubah isinya.", CROP_FULL
            )
        }

        btnReplyChat.setOnClickListener {
            jalankanScanDanBukaGemini(
                bubbleView, menuPanel, geminiPanel, webView,
                "Lihat percakapan atau pesan di layar ini, lalu berikan 3 pilihan balasan yang sopan, cerdas, dan natural.", CROP_FULL
            )
        }

        btnDictionary.setOnClickListener {
            jalankanScanDanBukaGemini(
                bubbleView, menuPanel, geminiPanel, webView,
                "Identifikasi kata-kata sulit, istilah asing, atau slang di layar ini, lalu berikan arti, sinonim, dan contoh penggunaannya.", CROP_FULL
            )
        }

        // Fitur Tanya Kustom + Scan Layar
        btnCustomAsk.setOnClickListener {
            menuPanel.visibility = View.GONE
            customAskPanel.visibility = View.VISIBLE
            setWindowFocusable(true)
            pastikanPanelDiDalamLayar()
        }

        btnCloseCustomAsk.setOnClickListener {
            customAskPanel.visibility = View.GONE
            bubbleView.visibility = View.VISIBLE
            setWindowFocusable(false)
        }

        btnSendCustomScan.setOnClickListener {
            val customQ = etCustomPrompt.text.toString().trim()
            val finalPrompt = if (customQ.isNotEmpty()) customQ else "Jelaskan isi layar ini."
            customAskPanel.visibility = View.GONE
            setWindowFocusable(false)
            jalankanScanDanBukaGemini(bubbleView, menuPanel, geminiPanel, webView, finalPrompt, CROP_FULL)
        }

        // Fitur Crop Area Layar
        btnCropScan.setOnClickListener {
            menuPanel.visibility = View.GONE
            cropPanel.visibility = View.VISIBLE
            pastikanPanelDiDalamLayar()
        }

        btnCloseCrop.setOnClickListener {
            cropPanel.visibility = View.GONE
            bubbleView.visibility = View.VISIBLE
        }

        btnCropTop.setOnClickListener {
            cropPanel.visibility = View.GONE
            jalankanScanDanBukaGemini(bubbleView, menuPanel, geminiPanel, webView, "Analisis bagian atas layar ini.", CROP_TOP)
        }

        btnCropMiddle.setOnClickListener {
            cropPanel.visibility = View.GONE
            jalankanScanDanBukaGemini(bubbleView, menuPanel, geminiPanel, webView, "Jawab atau jelaskan bagian tengah layar ini.", CROP_MIDDLE)
        }

        btnCropBottom.setOnClickListener {
            cropPanel.visibility = View.GONE
            jalankanScanDanBukaGemini(bubbleView, menuPanel, geminiPanel, webView, "Baca dan jelaskan teks/subtitle di bagian bawah layar ini.", CROP_BOTTOM)
        }

        // Fitur Kalkulator Mengambang
        btnOpenCalc.setOnClickListener {
            menuPanel.visibility = View.GONE
            calcPanel.visibility = View.VISIBLE
            pastikanPanelDiDalamLayar()
        }

        btnCloseCalc.setOnClickListener {
            calcPanel.visibility = View.GONE
            bubbleView.visibility = View.VISIBLE
        }

        // Fitur Timer Fokus
        btnOpenTimer.setOnClickListener {
            menuPanel.visibility = View.GONE
            timerPanel.visibility = View.VISIBLE
            pastikanPanelDiDalamLayar()
        }

        btnCloseTimer.setOnClickListener {
            timerPanel.visibility = View.GONE
            bubbleView.visibility = View.VISIBLE
        }

        fun mulaiTimerFokus(menit: Int) {
            focusTimer?.cancel()
            Toast.makeText(this, "Timer fokus $menit menit dimulai!", Toast.LENGTH_SHORT).show()
            focusTimer = object : CountDownTimer(menit * 60 * 1000L, 1000L) {
                override fun onTick(millisUntilFinished: Long) {
                    val totalDetik = millisUntilFinished / 1000
                    val m = totalDetik / 60
                    val s = totalDetik % 60
                    tvTimerDisplay.text = String.format(Locale.getDefault(), "%02d:%02d", m, s)
                }

                override fun onFinish() {
                    tvTimerDisplay.text = "00:00"
                    Toast.makeText(this@FloatingService, "Waktu fokus $menit menit selesai!", Toast.LENGTH_LONG).show()
                }
            }.start()
        }

        btnTimer5.setOnClickListener { mulaiTimerFokus(5) }
        btnTimer15.setOnClickListener { mulaiTimerFokus(15) }
        btnTimer25.setOnClickListener { mulaiTimerFokus(25) }

        // Fitur Kunci Posisi Bubble
        btnLockBubble.setOnClickListener {
            isBubbleLocked = !isBubbleLocked
            btnLockBubble.text = if (isBubbleLocked) "Kunci" else "Bebas"
            btnLockBubble.setCompoundDrawablesWithIntrinsicBounds(
                if (isBubbleLocked) R.drawable.ic_ui_lock else R.drawable.ic_ui_unlock,
                0, 0, 0
            )
            Toast.makeText(
                this,
                if (isBubbleLocked) "Posisi bubble dikunci" else "Bubble bebas digeser (Snap aktif)",
                Toast.LENGTH_SHORT
            ).show()
        }

        // Fitur Catatan Cepat
        btnOpenNote.setOnClickListener {
            menuPanel.visibility = View.GONE
            notePanel.visibility = View.VISIBLE
            setWindowFocusable(true)
            pastikanPanelDiDalamLayar()
        }

        btnCloseNote.setOnClickListener {
            notePanel.visibility = View.GONE
            bubbleView.visibility = View.VISIBLE
            setWindowFocusable(false)
        }

        btnCopyNote.setOnClickListener {
            val text = etQuickNote.text.toString()
            if (text.isNotEmpty()) {
                val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("Floatee Note", text))
                Toast.makeText(this, "Catatan disalin", Toast.LENGTH_SHORT).show()
            }
        }

        btnClearNote.setOnClickListener {
            etQuickNote.setText("")
        }

        btnFlashlight.setOnClickListener {
            toggleFlashlight(btnFlashlight)
        }

        btnStopService.setOnClickListener {
            stopSelf()
        }
    }

    private fun pastikanPanelDiDalamLayar() {
        floatingView?.post {
            try {
                val view = floatingView ?: return@post
                val metrics = resources.displayMetrics
                val maxX = (metrics.widthPixels - view.width - 12).coerceAtLeast(12)
                val maxY = (metrics.heightPixels - view.height - 24).coerceAtLeast(24)
                val newX = params.x.coerceIn(12, maxX)
                val newY = params.y.coerceIn(24, maxY)
                if (newX != params.x || newY != params.y) {
                    params.x = newX
                    params.y = newY
                    windowManager.updateViewLayout(view, params)
                }
            } catch (_: Exception) {}
        }
    }

    private fun setupCalculator(rootView: View) {
        val tvDisplay = rootView.findViewById<TextView>(R.id.tvCalcDisplay)
        val tvHistory = rootView.findViewById<TextView>(R.id.tvCalcHistory)
        val btnCopyCalc = rootView.findViewById<TextView>(R.id.btnCopyCalc)

        fun formatBigDecimal(bd: BigDecimal): String {
            val clean = bd.stripTrailingZeros()
            return if (clean.compareTo(BigDecimal.ZERO) == 0) "0" else clean.toPlainString()
        }

        fun symbolOf(op: String): String = when (op) {
            "*" -> "×"
            "/" -> "÷"
            else -> op
        }

        fun updateDisplay() {
            tvDisplay.text = calcCurrent
            val first = calcFirstOperand
            tvHistory.text = if (first != null && calcOperator.isNotEmpty()) {
                "${formatBigDecimal(first)} ${symbolOf(calcOperator)}"
            } else {
                ""
            }
        }

        fun hitungOperasi(a: BigDecimal, b: BigDecimal, op: String): BigDecimal? {
            return when (op) {
                "+" -> a.add(b, MathContext.DECIMAL64)
                "-" -> a.subtract(b, MathContext.DECIMAL64)
                "*" -> a.multiply(b, MathContext.DECIMAL64)
                "/" -> {
                    if (b.compareTo(BigDecimal.ZERO) == 0) {
                        null
                    } else {
                        a.divide(b, 10, RoundingMode.HALF_UP).stripTrailingZeros()
                    }
                }
                else -> b
            }
        }

        fun onDigit(d: String) {
            if (calcCurrent == "Error" || calcResetOnNextDigit || calcJustEvaluated) {
                if (calcJustEvaluated) {
                    calcFirstOperand = null
                    calcOperator = ""
                }
                calcCurrent = if (d == ".") "0." else d
                calcResetOnNextDigit = false
                calcJustEvaluated = false
            } else {
                calcCurrent = when {
                    d == "." && calcCurrent.contains(".") -> calcCurrent
                    calcCurrent == "0" && d != "." -> d
                    calcCurrent.length >= 16 -> calcCurrent
                    else -> calcCurrent + d
                }
            }
            updateDisplay()
        }

        fun onOperator(op: String) {
            if (calcCurrent == "Error") {
                calcCurrent = "0"
                calcFirstOperand = BigDecimal.ZERO
                calcOperator = op
                calcResetOnNextDigit = true
                calcJustEvaluated = false
                updateDisplay()
                return
            }

            val currentVal = calcCurrent.toBigDecimalOrNull() ?: BigDecimal.ZERO

            // Jika pengguna mengganti operator sebelum mengetik angka kedua (misal tekan + lalu ×)
            if (calcResetOnNextDigit && calcFirstOperand != null && !calcJustEvaluated) {
                calcOperator = op
                updateDisplay()
                return
            }

            // Operasi berantai otomatis (misal 5 + 3 × 2 -> 5 + 3 dihitung dulu menjadi 8 ×)
            if (calcFirstOperand != null && calcOperator.isNotEmpty() && !calcResetOnNextDigit) {
                val intermediate = hitungOperasi(calcFirstOperand!!, currentVal, calcOperator)
                if (intermediate == null) {
                    calcCurrent = "Error"
                    calcFirstOperand = null
                    calcOperator = ""
                    calcResetOnNextDigit = true
                    calcJustEvaluated = true
                    updateDisplay()
                    return
                }
                calcFirstOperand = intermediate
                calcCurrent = formatBigDecimal(intermediate)
            } else {
                calcFirstOperand = currentVal
            }

            calcOperator = op
            calcResetOnNextDigit = true
            calcJustEvaluated = false
            updateDisplay()
        }

        fun onEquals() {
            if (calcCurrent == "Error") return
            val first = calcFirstOperand
            if (first == null || calcOperator.isEmpty()) {
                calcJustEvaluated = true
                updateDisplay()
                return
            }

            val second = calcCurrent.toBigDecimalOrNull() ?: BigDecimal.ZERO
            val formulaStr = "${formatBigDecimal(first)} ${symbolOf(calcOperator)} ${formatBigDecimal(second)} ="
            val result = hitungOperasi(first, second, calcOperator)

            if (result == null) {
                calcCurrent = "Error"
            } else {
                calcCurrent = formatBigDecimal(result)
            }

            calcFirstOperand = null
            calcOperator = ""
            calcResetOnNextDigit = true
            calcJustEvaluated = true
            tvDisplay.text = calcCurrent
            tvHistory.text = formulaStr
        }

        val digitIds = mapOf(
            R.id.btnCalc0 to "0", R.id.btnCalc1 to "1", R.id.btnCalc2 to "2",
            R.id.btnCalc3 to "3", R.id.btnCalc4 to "4", R.id.btnCalc5 to "5",
            R.id.btnCalc6 to "6", R.id.btnCalc7 to "7", R.id.btnCalc8 to "8",
            R.id.btnCalc9 to "9", R.id.btnCalcDot to "."
        )
        for ((id, digit) in digitIds) {
            rootView.findViewById<Button>(id).setOnClickListener { onDigit(digit) }
        }

        rootView.findViewById<Button>(R.id.btnCalcAdd).setOnClickListener { onOperator("+") }
        rootView.findViewById<Button>(R.id.btnCalcSub).setOnClickListener { onOperator("-") }
        rootView.findViewById<Button>(R.id.btnCalcMul).setOnClickListener { onOperator("*") }
        rootView.findViewById<Button>(R.id.btnCalcDiv).setOnClickListener { onOperator("/") }
        rootView.findViewById<Button>(R.id.btnCalcEq).setOnClickListener { onEquals() }

        rootView.findViewById<Button>(R.id.btnCalcC).setOnClickListener {
            calcCurrent = "0"
            calcFirstOperand = null
            calcOperator = ""
            calcResetOnNextDigit = false
            calcJustEvaluated = false
            updateDisplay()
        }

        rootView.findViewById<Button>(R.id.btnCalcBack).setOnClickListener {
            if (calcCurrent == "Error" || calcJustEvaluated) {
                calcCurrent = "0"
                calcJustEvaluated = false
            } else if (!calcResetOnNextDigit) {
                val dropped = calcCurrent.dropLast(1)
                calcCurrent = if (dropped.isEmpty() || dropped == "-") "0" else dropped
            }
            updateDisplay()
        }

        btnCopyCalc.setOnClickListener {
            if (calcCurrent != "Error") {
                val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("Floatee Calc", calcCurrent))
                Toast.makeText(this, "Hasil ($calcCurrent) disalin", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun setWindowFocusable(focusable: Boolean) {
        val updatedParams = createOverlayLayoutParams(focusable = focusable)
        if (params.flags != updatedParams.flags) {
            params.flags = updatedParams.flags
            floatingView?.let {
                try {
                    windowManager.updateViewLayout(it, params)
                } catch (_: Exception) {}
            }
        }
    }

    private fun jalankanScanDanBukaGemini(
        bubbleView: LinearLayout,
        menuPanel: FrameLayout,
        geminiPanel: LinearLayout,
        webView: WebView,
        promptOtomatis: String,
        cropMode: Int = CROP_FULL
    ) {
        if (mediaProjection == null || imageReader == null) {
            menuPanel.visibility = View.GONE
            bubbleView.visibility = View.VISIBLE
            val permIntent = Intent(this, CapturePermissionActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                putExtra("PENDING_PROMPT", promptOtomatis)
                putExtra("AUTO_SCAN_AFTER", true)
                putExtra("CROP_MODE", cropMode)
            }
            startActivity(permIntent)
            return
        }

        menuPanel.visibility = View.GONE
        bubbleView.visibility = View.GONE
        pendingPromptText = promptOtomatis

        // Jeda singkat 65ms agar animasi penutupan panel selesai sebelum frame layar ditangkap
        Handler(Looper.getMainLooper()).postDelayed({
            ambilFrameLayarInstan(cropMode) { uriGambar, base64Gambar ->
                capturedImageUri = uriGambar
                capturedImageBase64 = base64Gambar

                setWindowFocusable(false)
                geminiPanel.visibility = View.VISIBLE
                pastikanPanelDiDalamLayar()

                if (webView.url != null && webView.url!!.contains("gemini.google.com")) {
                    injeksiGambarDanKirimKeGemini(webView)
                } else {
                    webView.loadUrl("https://gemini.google.com/app")
                }
            }
        }, 65)
    }

    private fun toggleFlashlight(btnFlashlight: Button) {
        try {
            val cameraManager = getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val cameraId = cameraManager.cameraIdList.firstOrNull() ?: return
            isFlashOn = !isFlashOn
            cameraManager.setTorchMode(cameraId, isFlashOn)
            btnFlashlight.text = if (isFlashOn) "On" else "Flash"
        } catch (e: Exception) {
            Toast.makeText(this, "Senter tidak tersedia", Toast.LENGTH_SHORT).show()
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun setupWebView(webView: WebView) {
        val cookieManager = CookieManager.getInstance()
        cookieManager.setAcceptCookie(true)
        cookieManager.setAcceptThirdPartyCookies(webView, true)

        // Akselerasi hardware untuk rendering respons cepat
        webView.setLayerType(View.LAYER_TYPE_HARDWARE, null)

        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            allowFileAccess = true
            cacheMode = WebSettings.LOAD_CACHE_ELSE_NETWORK
            mediaPlaybackRequiresUserGesture = true
            userAgentString = "Mozilla/5.0 (Linux; Android 15) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
        }

        webView.webChromeClient = object : WebChromeClient() {
            override fun onShowFileChooser(
                webView: WebView?,
                filePathCallback: ValueCallback<Array<Uri>>?,
                fileChooserParams: FileChooserParams?
            ): Boolean {
                val uri = capturedImageUri
                if (uri != null && filePathCallback != null) {
                    filePathCallback.onReceiveValue(arrayOf(uri))
                    capturedImageUri = null
                    return true
                }
                this@FloatingService.filePathCallback = filePathCallback
                return true
            }
        }

        webView.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                CookieManager.getInstance().flush()
                if (capturedImageBase64 != null && view != null) {
                    Handler(Looper.getMainLooper()).postDelayed({
                        injeksiGambarDanKirimKeGemini(view)
                    }, 750)
                }
            }
        }
    }

    private fun injeksiGambarDanKirimKeGemini(webView: WebView) {
        val base64Data = capturedImageBase64 ?: return
        val escapedPrompt = pendingPromptText
            .replace("\\", "\\\\")
            .replace("'", "\\'")
            .replace("\n", "\\n")
            .replace("\r", "")
        capturedImageBase64 = null

        val rawJs = """
(function() {
    try {
        var b64 = '__BASE64__';
        var promptText = '__PROMPT__';

        function decodeAndAttach() {
            var byteCharacters = atob(b64);
            var byteNumbers = new Array(byteCharacters.length);
            for (var i = 0; i < byteCharacters.length; i++) {
                byteNumbers[i] = byteCharacters.charCodeAt(i);
            }
            var byteArray = new Uint8Array(byteNumbers);
            var blob = new Blob([byteArray], {type: 'image/jpeg'});
            var file = new File([blob], 'screen_scan.jpg', {type: 'image/jpeg'});

            var dataTransfer = new DataTransfer();
            dataTransfer.items.add(file);

            var editor = document.querySelector('div[contenteditable="true"], textarea, rich-textarea div[contenteditable="true"]');
            if (editor) {
                editor.focus();
                // Bersihkan teks sisa sebelumnya jika masih ada
                try {
                    document.execCommand('selectAll', false, null);
                    document.execCommand('delete', false, null);
                } catch (errClear) {}

                try {
                    var pasteEvent = new ClipboardEvent('paste', {
                        bubbles: true,
                        cancelable: true,
                        clipboardData: dataTransfer
                    });
                    editor.dispatchEvent(pasteEvent);
                } catch (errPaste) {}
            }

            var fileInputs = document.querySelectorAll('input[type="file"]');
            for (var j = 0; j < fileInputs.length; j++) {
                try {
                    fileInputs[j].files = dataTransfer.files;
                    fileInputs[j].dispatchEvent(new Event('change', { bubbles: true }));
                } catch (errInput) {}
            }

            if (promptText && promptText.length > 0 && editor) {
                setTimeout(function() {
                    editor.focus();
                    document.execCommand('insertText', false, promptText);
                    editor.dispatchEvent(new Event('input', { bubbles: true }));
                }, 150);
            }

            // Polling cepat setiap 200ms sampai gambar selesai terunggah & tombol Kirim aktif (maksimal 5 detik)
            var attempts = 0;
            var sendPoller = setInterval(function() {
                attempts++;
                var sendBtn = document.querySelector(
                    'button[aria-label*="Send"], button[aria-label*="Kirim"], button.send-button, button[data-test-id="send-button"]'
                );
                var isUploading = document.querySelector('mat-progress-spinner, [role="progressbar"], .uploading');
                if (sendBtn && !sendBtn.disabled && !isUploading && attempts >= 3) {
                    clearInterval(sendPoller);
                    sendBtn.click();

                    // Auto-scroll ke bawah agar jawaban terbaru langsung terlihat
                    setTimeout(function() {
                        window.scrollTo(0, document.body.scrollHeight);
                    }, 800);
                } else if (attempts >= 25) {
                    clearInterval(sendPoller);
                    if (sendBtn && !sendBtn.disabled) sendBtn.click();
                }
            }, 200);
        }

        // Tunggu editor siap jika halaman baru dimuat
        var waitEditorCount = 0;
        var editorTimer = setInterval(function() {
            waitEditorCount++;
            var ed = document.querySelector('div[contenteditable="true"], textarea, rich-textarea div[contenteditable="true"]');
            if (ed || waitEditorCount >= 15) {
                clearInterval(editorTimer);
                decodeAndAttach();
            }
        }, 120);
    } catch (e) {
        console.log('Floatee auto-attach error:', e);
    }
})();
        """.trimIndent()
        val finalJs = rawJs
            .replace("__BASE64__", base64Data)
            .replace("__PROMPT__", escapedPrompt)

        webView.evaluateJavascript(finalJs, null)
    }

    private fun ambilFrameLayarInstan(cropMode: Int, onSuccess: (Uri, String) -> Unit) {
        val metrics = resources.displayMetrics
        val width = metrics.widthPixels
        val height = metrics.heightPixels

        var image = imageReader?.acquireLatestImage()
        if (image == null) {
            SystemClock.sleep(50)
            image = imageReader?.acquireLatestImage()
        }

        if (image != null) {
            val planes = image.planes
            val buffer = planes[0].buffer
            val pixelStride = planes[0].pixelStride
            val rowStride = planes[0].rowStride
            val rowPadding = rowStride - pixelStride * width

            val fullBitmap = Bitmap.createBitmap(
                width + rowPadding / pixelStride,
                height,
                Bitmap.Config.ARGB_8888
            )
            fullBitmap.copyPixelsFromBuffer(buffer)
            image.close()

            val screenBitmap = Bitmap.createBitmap(fullBitmap, 0, 0, width, height)
            if (fullBitmap != screenBitmap) {
                fullBitmap.recycle()
            }

            val croppedBitmap = when (cropMode) {
                CROP_TOP -> Bitmap.createBitmap(screenBitmap, 0, 0, width, (height * 0.45f).toInt())
                CROP_MIDDLE -> Bitmap.createBitmap(screenBitmap, 0, (height * 0.25f).toInt(), width, (height * 0.50f).toInt())
                CROP_BOTTOM -> Bitmap.createBitmap(screenBitmap, 0, (height * 0.50f).toInt(), width, (height * 0.50f).toInt())
                else -> screenBitmap
            }

            // Kompresi ukuran pintar (maks lebar 960px, JPEG 75%) agar proses upload ke AI 3x lebih cepat namun teks soal tetap tajam terbaca
            val maxDim = 960
            val finalBitmap = if (croppedBitmap.width > maxDim || croppedBitmap.height > maxDim) {
                val scale = maxDim.toFloat() / maxOf(croppedBitmap.width, croppedBitmap.height)
                val targetW = (croppedBitmap.width * scale).toInt().coerceAtLeast(1)
                val targetH = (croppedBitmap.height * scale).toInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(croppedBitmap, targetW, targetH, true)
            } else {
                croppedBitmap
            }

            val file = File(cacheDir, "scan_${System.currentTimeMillis()}.jpg")
            FileOutputStream(file).use { out ->
                finalBitmap.compress(Bitmap.CompressFormat.JPEG, 78, out)
            }

            val baos = ByteArrayOutputStream()
            finalBitmap.compress(Bitmap.CompressFormat.JPEG, 75, baos)
            val base64String = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)

            onSuccess(Uri.fromFile(file), base64String)
        } else {
            refBubbleView?.visibility = View.VISIBLE
            Toast.makeText(this, "Layar belum siap, ketuk Scan sekali lagi", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        watchdogHandler.removeCallbacks(overlayWatchdog)
        focusTimer?.cancel()
        CookieManager.getInstance().flush()
        floatingView?.let {
            try {
                windowManager.removeView(it)
            } catch (_: Exception) {}
        }
        floatingView = null
        virtualDisplay?.release()
        imageReader?.close()
        mediaProjection?.stop()
    }
}
