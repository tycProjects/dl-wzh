package com.example.overlay

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.view.animation.AccelerateDecelerateInterpolator
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.audio.SoundEffectsEngine
import com.example.data.CrosshairRepository
import com.example.model.CrosshairConfig
import com.example.model.CrosshairStyle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.math.abs

class CrosshairOverlayService : Service() {

    private lateinit var windowManager: WindowManager
    private lateinit var repository: CrosshairRepository
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var reticleView: ReticleOverlayView? = null
    private var reticleParams: WindowManager.LayoutParams? = null

    private var controllerView: LinearLayout? = null
    private var controllerParams: WindowManager.LayoutParams? = null
    private var toggleIconView: ImageView? = null
    private var statusBadgeView: TextView? = null
    private var nextButtonView: ImageView? = null
    private var fovView: FovOverlayView? = null
    private var fovParams: WindowManager.LayoutParams? = null
    private var floatingPanel: LinearLayout? = null
    private var floatingPanelParams: WindowManager.LayoutParams? = null
    private var fovSizeDp = 220
    private var fovVisible = true

    private var cachedCustomId: String? = null
    private var cachedCustomBitmap: Bitmap? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        repository = CrosshairRepository.getInstance(applicationContext)
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                repository.setServiceStatus(running = false, visible = false)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_TOGGLE -> {
                handleToggleCrosshair()
                return START_STICKY
            }
            ACTION_NEXT -> {
                handleNextInSequence()
                return START_STICKY
            }
        }

        if (!Settings.canDrawOverlays(this)) {
            repository.setServiceStatus(running = false, visible = false)
            stopSelf()
            return START_NOT_STICKY
        }

        val initialConfig = repository.config.value
        startForeground(NOTIFICATION_ID, buildNotification(initialConfig))

        ensureOverlayViewsCreated()
        repository.setServiceStatus(running = true, visible = true)

        SoundEffectsEngine.play(
            pack = initialConfig.soundPack,
            action = SoundEffectsEngine.SoundAction.TOGGLE_ON,
            volume = initialConfig.soundVolume
        )

        serviceScope.launch {
            repository.config.collectLatest { cfg ->
                applyConfigToOverlays(cfg)
            }
        }

        return START_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
        reticleView?.let {
            it.stopPulse()
            runCatching { windowManager.removeView(it) }
        }
        controllerView?.let {
            runCatching { windowManager.removeView(it) }
        }
        fovView?.let { runCatching { windowManager.removeView(it) } }
        floatingPanel?.let { runCatching { windowManager.removeView(it) } }
        reticleView = null
        controllerView = null
        fovView = null
        floatingPanel = null
        cachedCustomBitmap?.recycle()
        cachedCustomBitmap = null
        repository.setServiceStatus(running = false, visible = repository.config.value.isCrosshairVisible)
    }

    private fun handleToggleCrosshair() {
        val visible = repository.toggleCrosshairVisibility()
        val cfg = repository.config.value
        SoundEffectsEngine.play(
            pack = cfg.soundPack,
            action = if (visible) SoundEffectsEngine.SoundAction.TOGGLE_ON else SoundEffectsEngine.SoundAction.TOGGLE_OFF,
            volume = cfg.soundVolume
        )
        applyConfigToOverlays(cfg)
    }

    private fun handleNextInSequence() {
        repository.cycleNextInSequence()
        val cfg = repository.config.value
        SoundEffectsEngine.play(
            pack = cfg.soundPack,
            action = SoundEffectsEngine.SoundAction.SWITCH_NEXT,
            volume = cfg.soundVolume
        )
        applyConfigToOverlays(cfg)
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun ensureOverlayViewsCreated() {
        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        if (reticleView == null) {
            val view = ReticleOverlayView(this)
            val lp = WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                overlayType,
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.CENTER
            }
            windowManager.addView(view, lp)
            reticleView = view
            reticleParams = lp
        }

        if (fovView == null) {
            val ring = FovOverlayView(this)
            val initialPx = (fovSizeDp * resources.displayMetrics.density).toInt()
            val ringLp = WindowManager.LayoutParams(
                initialPx, initialPx, overlayType,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply { gravity = Gravity.CENTER }
            windowManager.addView(ring, ringLp)
            fovView = ring
            fovParams = ringLp
            ring.visibility = if (fovVisible) View.VISIBLE else View.GONE
        }

        if (floatingPanel == null) {
            val density = resources.displayMetrics.density
            val panel = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding((14 * density).toInt(), (12 * density).toInt(), (14 * density).toInt(), (12 * density).toInt())
                background = GradientDrawable().apply {
                    cornerRadius = 18f * density
                    setColor(Color.argb(242, 12, 19, 31))
                    setStroke((1.5f * density).toInt(), Color.rgb(0, 220, 245))
                }
                elevation = 14f * density
            }
            val heading = TextView(this).apply {
                text = "AIMFORGE  •  FOV CONTROL"
                setTextColor(Color.rgb(0, 230, 250))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                setPadding(0, 0, 0, (6 * density).toInt())
            }
            val sizeLabel = TextView(this).apply {
                text = "ขนาดวงกลม FOV: ${fovSizeDp} dp"
                setTextColor(Color.WHITE)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            }
            val slider = SeekBar(this).apply {
                max = 420
                progress = (fovSizeDp - 80).coerceIn(0, 420)
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                        fovSizeDp = 80 + progress
                        sizeLabel.text = "ขนาดวงกลม FOV: ${fovSizeDp} dp"
                        val px = (fovSizeDp * density).toInt()
                        fovParams?.let { it.width = px; it.height = px; fovView?.let { v -> runCatching { windowManager.updateViewLayout(v, it) } } }
                        fovView?.invalidate()
                    }
                    override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                    override fun onStopTrackingTouch(seekBar: SeekBar?) {}
                })
            }
            val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            val toggleFov = TextView(this).apply {
                text = "ซ่อน/แสดง FOV"
                setTextColor(Color.WHITE); setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                setPadding((8 * density).toInt(), (8 * density).toInt(), (14 * density).toInt(), (8 * density).toInt())
                setOnClickListener { fovVisible = !fovVisible; fovView?.visibility = if (fovVisible) View.VISIBLE else View.GONE }
            }
            val closePanel = TextView(this).apply {
                text = "ปิดแผง"
                setTextColor(Color.rgb(255, 90, 110)); setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                setPadding((12 * density).toInt(), (8 * density).toInt(), (8 * density).toInt(), (8 * density).toInt())
                setOnClickListener { panel.visibility = View.GONE }
            }
            actions.addView(toggleFov); actions.addView(closePanel)
            panel.addView(heading); panel.addView(sizeLabel); panel.addView(slider); panel.addView(actions)
            val panelLp = WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
                overlayType, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply { gravity = Gravity.TOP or Gravity.START; x = (16 * density).toInt(); y = (230 * density).toInt() }
            windowManager.addView(panel, panelLp)
            panel.visibility = View.GONE
            floatingPanel = panel
            floatingPanelParams = panelLp
            var panelStartX = 0
            var panelStartY = 0
            var panelDownX = 0f
            var panelDownY = 0f
            heading.setOnTouchListener { _, event ->
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> { panelStartX = panelLp.x; panelStartY = panelLp.y; panelDownX = event.rawX; panelDownY = event.rawY; true }
                    MotionEvent.ACTION_MOVE -> { panelLp.x = panelStartX + (event.rawX - panelDownX).toInt(); panelLp.y = panelStartY + (event.rawY - panelDownY).toInt(); runCatching { windowManager.updateViewLayout(panel, panelLp) }; true }
                    else -> true
                }
            }
        }

        if (controllerView == null) {
            val density = resources.displayMetrics.density
            val pill = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding((10 * density).toInt(), (7 * density).toInt(), (10 * density).toInt(), (7 * density).toInt())
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = 999f
                    setColor(Color.argb(228, 15, 21, 33))
                    setStroke((1.5f * density).toInt(), Color.argb(190, 0, 240, 255))
                }
                elevation = 10f * density
            }

            val toggleIcon = ImageView(this).apply {
                setImageResource(android.R.drawable.ic_menu_mylocation)
                val size = (28 * density).toInt()
                layoutParams = LinearLayout.LayoutParams(size, size)
                contentDescription = getString(R.string.notification_action_toggle)
            }

            val badge = TextView(this).apply {
                text = "ON"
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                setTextColor(Color.parseColor("#00F0FF"))
                setPadding((6 * density).toInt(), 0, (6 * density).toInt(), 0)
            }

            val nextBtn = ImageView(this).apply {
                setImageResource(android.R.drawable.ic_media_next)
                val size = (24 * density).toInt()
                layoutParams = LinearLayout.LayoutParams(size, size)
                setColorFilter(Color.parseColor("#F2F6FF"))
                contentDescription = getString(R.string.notification_action_next)
                setOnClickListener { handleNextInSequence() }
            }

            val fovButton = TextView(this).apply {
                text = "FOV"
                setTextColor(Color.rgb(0, 230, 250))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                setPadding((8 * density).toInt(), 0, (5 * density).toInt(), 0)
                setOnClickListener { floatingPanel?.visibility = if (floatingPanel?.visibility == View.VISIBLE) View.GONE else View.VISIBLE }
            }
            pill.addView(toggleIcon)
            pill.addView(badge)
            pill.addView(fovButton)
            pill.addView(nextBtn)

            val lp = WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                overlayType,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                x = (16 * density).toInt()
                y = (160 * density).toInt()
            }

            val touchSlop = ViewConfiguration.get(this).scaledTouchSlop
            var initialX = 0
            var initialY = 0
            var downRawX = 0f
            var downRawY = 0f
            var isDragging = false
            var downTime = 0L

            pill.setOnTouchListener { _, event ->
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        initialX = lp.x
                        initialY = lp.y
                        downRawX = event.rawX
                        downRawY = event.rawY
                        isDragging = false
                        downTime = System.currentTimeMillis()
                        true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = (event.rawX - downRawX).toInt()
                        val dy = (event.rawY - downRawY).toInt()
                        if (!isDragging && (abs(dx) > touchSlop || abs(dy) > touchSlop)) {
                            isDragging = true
                        }
                        if (isDragging) {
                            lp.x = initialX + dx
                            lp.y = initialY + dy
                            runCatching { windowManager.updateViewLayout(pill, lp) }
                        }
                        true
                    }
                    MotionEvent.ACTION_UP -> {
                        if (!isDragging) {
                            val held = System.currentTimeMillis() - downTime
                            if (held > 550L) {
                                // Long press opens AimForge studio
                                val openIntent = Intent(this, MainActivity::class.java).apply {
                                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                                }
                                startActivity(openIntent)
                            } else {
                                handleToggleCrosshair()
                            }
                        }
                        true
                    }
                    else -> false
                }
            }

            windowManager.addView(pill, lp)
            controllerView = pill
            controllerParams = lp
            toggleIconView = toggleIcon
            statusBadgeView = badge
            nextButtonView = nextBtn
        }
    }

    private fun applyConfigToOverlays(cfg: CrosshairConfig) {
        if (cfg.activeStyle == CrosshairStyle.CUSTOM_IMAGE && cfg.activeCustomId != cachedCustomId) {
            cachedCustomBitmap?.recycle()
            cachedCustomBitmap = repository.loadCustomBitmap(cfg.activeCustomId)
            cachedCustomId = cfg.activeCustomId
        } else if (cfg.activeStyle != CrosshairStyle.CUSTOM_IMAGE && cachedCustomId != null) {
            cachedCustomBitmap?.recycle()
            cachedCustomBitmap = null
            cachedCustomId = null
        }

        reticleView?.let { rv ->
            rv.visibility = if (cfg.isCrosshairVisible) View.VISIBLE else View.GONE
            rv.update(cfg, cachedCustomBitmap)
            reticleParams?.let { lp ->
                val sizePx = ((cfg.sizeDp + 24f) * resources.displayMetrics.density).toInt().coerceAtLeast(96)
                lp.width = sizePx
                lp.height = sizePx
                lp.x = cfg.offsetX
                lp.y = cfg.offsetY
                runCatching { windowManager.updateViewLayout(rv, lp) }
            }
        }

        val activeColor = cfg.colorArgb.toInt()
        toggleIconView?.setColorFilter(if (cfg.isCrosshairVisible) activeColor else Color.parseColor("#8C9BB5"))
        statusBadgeView?.apply {
            val seqLabel = if (cfg.sequence.size > 1) {
                "${cfg.sequenceIndex + 1}/${cfg.sequence.size}"
            } else if (cfg.isCrosshairVisible) {
                "ON"
            } else {
                "OFF"
            }
            text = if (cfg.isCrosshairVisible) seqLabel else "OFF"
            setTextColor(if (cfg.isCrosshairVisible) activeColor else Color.parseColor("#FF3B5C"))
        }
        nextButtonView?.visibility = if (cfg.sequence.size > 1) View.VISIBLE else View.GONE

        controllerView?.apply {
            scaleX = cfg.floatingButtonScale
            scaleY = cfg.floatingButtonScale
            (background as? GradientDrawable)?.setStroke(
                (1.5f * resources.displayMetrics.density).toInt(),
                if (cfg.isCrosshairVisible) activeColor else Color.parseColor("#FF3B5C")
            )
        }

        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIFICATION_ID, buildNotification(cfg))
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notification_channel_desc)
                setShowBadge(false)
            }
            val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(cfg: CrosshairConfig): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val toggleIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, CrosshairOverlayService::class.java).apply { action = ACTION_TOGGLE },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val nextIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, CrosshairOverlayService::class.java).apply { action = ACTION_NEXT },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = PendingIntent.getService(
            this,
            3,
            Intent(this, CrosshairOverlayService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentTitle(getString(R.string.notification_title))
            .setContentText(
                if (cfg.isCrosshairVisible) getString(R.string.notification_text_on)
                else getString(R.string.notification_text_off)
            )
            .setContentIntent(openAppIntent)
            .setOngoing(true)
            .addAction(0, getString(R.string.notification_action_toggle), toggleIntent)
            .addAction(0, getString(R.string.notification_action_next), nextIntent)
            .addAction(0, getString(R.string.notification_action_stop), stopIntent)
            .build()
    }

    private class FovOverlayView(context: Context) : View(context) {
        private val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            style = android.graphics.Paint.Style.STROKE
            strokeWidth = 2f * resources.displayMetrics.density
            color = Color.argb(170, 0, 230, 250)
        }
        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val inset = paint.strokeWidth / 2f + 1f
            canvas.drawCircle(width / 2f, height / 2f, (minOf(width, height) / 2f) - inset, paint)
        }
    }

    private class ReticleOverlayView(context: Context) : View(context) {
        private var currentConfig = CrosshairConfig()
        private var customBitmap: Bitmap? = null
        private var pulseScale = 1f
        private var pulseAnimator: ValueAnimator? = null

        fun update(config: CrosshairConfig, bitmap: Bitmap?) {
            val pulseChanged = currentConfig.pulseAnimation != config.pulseAnimation
            currentConfig = config
            customBitmap = bitmap
            if (pulseChanged || (config.pulseAnimation && pulseAnimator == null)) {
                if (config.pulseAnimation) startPulse() else stopPulse()
            }
            invalidate()
        }

        private fun startPulse() {
            pulseAnimator?.cancel()
            pulseAnimator = ValueAnimator.ofFloat(0.94f, 1.08f).apply {
                duration = 950L
                repeatCount = ValueAnimator.INFINITE
                repeatMode = ValueAnimator.REVERSE
                interpolator = AccelerateDecelerateInterpolator()
                addUpdateListener {
                    pulseScale = it.animatedValue as Float
                    invalidate()
                }
                start()
            }
        }

        fun stopPulse() {
            pulseAnimator?.cancel()
            pulseAnimator = null
            pulseScale = 1f
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            CrosshairRenderer.drawCrosshair(
                canvas = canvas,
                centerX = width / 2f,
                centerY = height / 2f,
                density = resources.displayMetrics.density,
                config = currentConfig,
                customBitmap = customBitmap,
                pulseScale = pulseScale
            )
        }
    }

    companion object {
        private const val CHANNEL_ID = "aimforge_overlay_channel"
        private const val NOTIFICATION_ID = 4109

        const val ACTION_START = "com.example.overlay.START"
        const val ACTION_STOP = "com.example.overlay.STOP"
        const val ACTION_TOGGLE = "com.example.overlay.TOGGLE"
        const val ACTION_NEXT = "com.example.overlay.NEXT"

        fun start(context: Context) {
            val intent = Intent(context, CrosshairOverlayService::class.java).apply {
                action = ACTION_START
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, CrosshairOverlayService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
