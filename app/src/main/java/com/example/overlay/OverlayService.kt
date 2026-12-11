package com.example.overlay

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.app.Activity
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
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.util.DisplayMetrics
import android.util.Log
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.ai.AiStreamEvent
import com.example.ai.NoInternetException
import com.example.ai.ScreenAiRepository
import com.example.automation.ScreenAutomationCoordinator
import com.example.automation.ScreenAutomationService
import com.example.configureAppCheck
import com.example.data.PreferencesRepository
import com.example.model.AnalysisMode
import com.example.model.AutoActionMode
import com.example.model.AutomationExecutionStatus
import com.example.model.AutomationPhase
import com.example.model.OverlayErrorType
import com.example.model.OverlayUiState
import com.example.model.StructuredScreenPlan
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

private const val TAG = "OverlayService"
private const val NOTIFICATION_CHANNEL_ID = "layarai_overlay_channel"
private const val NOTIFICATION_ID = 4102

class OverlayService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var windowManager: WindowManager
    private lateinit var preferencesRepository: PreferencesRepository
    private lateinit var screenAiRepository: ScreenAiRepository
    private lateinit var screenCaptureManager: ScreenCaptureManager
    private val automationCoordinator = ScreenAutomationCoordinator()

    private val lifecycleOwner = ServiceLifecycleOwner()

    private var bubbleContainer: BubbleDragContainer? = null
    private var panelContainer: FrameLayout? = null
    private var hideTargetContainer: FrameLayout? = null
    private var autoActionHudContainer: FrameLayout? = null
    private var bubbleParams: WindowManager.LayoutParams? = null
    private var panelParams: WindowManager.LayoutParams? = null

    private var analysisJob: Job? = null
    private var automationJob: Job? = null
    private var edgeSnapAnimator: ValueAnimator? = null

    private var lastCapturedPackage: String? = null
    private var lastCapturedHierarchy: String? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        configureAppCheck(this, null)

        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        preferencesRepository = PreferencesRepository(applicationContext)
        screenAiRepository = ScreenAiRepository(applicationContext, preferencesRepository)
        screenCaptureManager = ScreenCaptureManager(
            context = applicationContext,
            onProjectionRevoked = {
                serviceScope.launch {
                    OverlayStateHolder.setHasActiveProjection(false)
                    updateNotification()
                }
            }
        )

        lifecycleOwner.onCreate()
        lifecycleOwner.onResume()

        serviceScope.launch {
            preferencesRepository.preferencesFlow.collect { prefs ->
                OverlayStateHolder.setActiveMode(prefs.defaultMode)
                OverlayStateHolder.setAutoActionConfig(
                    mode = prefs.autoActionMode,
                    delayMs = prefs.autoActionDelayMs
                )
                OverlayStateHolder.updateBubbleAppearance(
                    imagePath = prefs.customBubbleImagePath,
                    revision = prefs.customBubbleImageRevision,
                    size = prefs.bubbleSize,
                    opacity = prefs.bubbleOpacity
                )
            }
        }

        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!Settings.canDrawOverlays(this)) {
            Log.w(TAG, "Overlay permission missing; stopping OverlayService")
            OverlayStateHolder.setStatusBannerMessage(
                "Aktifkan izin Tampil di Atas Aplikasi Lain terlebih dahulu."
            )
            stopSelf()
            return START_NOT_STICKY
        }

        startForegroundCompat(buildNotification())
        ensureOverlayViewsAttached()
        OverlayStateHolder.setServiceRunning(true)

        when (intent?.action) {
            ACTION_START_PROJECTION -> {
                val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
                @Suppress("DEPRECATION")
                val data: Intent? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
                } else {
                    intent.getParcelableExtra(EXTRA_RESULT_DATA)
                }
                val triggerCapture = intent.getBooleanExtra(EXTRA_TRIGGER_CAPTURE, false)

                if (resultCode == Activity.RESULT_OK && data != null) {
                    val started = screenCaptureManager.startProjection(resultCode, data)
                    OverlayStateHolder.setHasActiveProjection(started)
                    updateNotification()
                    if (started && triggerCapture) {
                        serviceScope.launch {
                            delay(250L)
                            triggerCaptureAndAnalyze()
                        }
                    } else if (!started) {
                        showErrorPanel(
                            mode = OverlayStateHolder.activeMode.value,
                            type = OverlayErrorType.PROJECTION_REVOKED,
                            message = "Gagal memulai layanan tangkap layar. Coba izinkan ulang."
                        )
                    }
                }
            }

            ACTION_CAPTURE_NOW -> {
                triggerCaptureAndAnalyze()
            }

            ACTION_HIDE_BUBBLE -> {
                hideBubble()
            }

            ACTION_SHOW_BUBBLE -> {
                showBubble()
            }

            ACTION_CANCEL_AUTO_ACTION -> {
                cancelAutomationKillSwitch()
            }

            ACTION_STOP_SERVICE -> {
                stopSelf()
                return START_NOT_STICKY
            }
        }

        return START_STICKY
    }

    override fun onDestroy() {
        analysisJob?.cancel()
        automationJob?.cancel()
        edgeSnapAnimator?.cancel()
        removeOverlayViews()
        screenCaptureManager.release()
        lifecycleOwner.onPause()
        lifecycleOwner.onDestroy()
        OverlayStateHolder.setServiceRunning(false)
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun startForegroundCompat(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                NOTIFICATION_CHANNEL_ID,
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notification_channel_desc)
                setShowBadge(false)
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    private fun updateNotification() {
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(NOTIFICATION_ID, buildNotification())
    }

    private fun buildNotification(): Notification {
        val isHidden = OverlayStateHolder.isBubbleHidden.value
        val isAutomating = OverlayStateHolder.automationStatus.value.phase == AutomationPhase.RUNNING

        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val captureIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, OverlayService::class.java).apply { action = ACTION_CAPTURE_NOW },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val toggleVisibilityAction = if (isHidden) ACTION_SHOW_BUBBLE else ACTION_HIDE_BUBBLE
        val toggleVisibilityIntent = PendingIntent.getService(
            this,
            3,
            Intent(this, OverlayService::class.java).apply { action = toggleVisibilityAction },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val cancelAutoIntent = PendingIntent.getService(
            this,
            4,
            Intent(this, OverlayService::class.java).apply { action = ACTION_CANCEL_AUTO_ACTION },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val stopIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, OverlayService::class.java).apply { action = ACTION_STOP_SERVICE },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val title = when {
            isAutomating -> getString(R.string.notification_title_automating)
            isHidden -> getString(R.string.notification_title_hidden)
            else -> getString(R.string.notification_title)
        }

        val bodyText = when {
            isAutomating -> OverlayStateHolder.automationStatus.value.currentStepMessage
                .ifBlank { "Menjalankan klik/ketik otomatis..." }
            !screenCaptureManager.hasActiveProjection() ->
                getString(R.string.notification_body_needs_projection)
            isHidden ->
                getString(R.string.notification_body_hidden)
            else ->
                getString(R.string.notification_body_ready)
        }

        val visibilityLabel = if (isHidden) {
            getString(R.string.notification_action_show)
        } else {
            getString(R.string.notification_action_hide)
        }

        val builder = NotificationCompat.Builder(this, NOTIFICATION_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_camera)
            .setContentTitle(title)
            .setContentText(bodyText)
            .setOngoing(true)
            .setContentIntent(openAppIntent)

        if (isAutomating) {
            builder.addAction(
                android.R.drawable.ic_delete,
                getString(R.string.notification_action_cancel_auto),
                cancelAutoIntent
            )
        } else {
            builder.addAction(
                android.R.drawable.ic_menu_view,
                getString(R.string.notification_action_capture),
                captureIntent
            )
            builder.addAction(
                if (isHidden) android.R.drawable.ic_menu_add else android.R.drawable.ic_menu_close_clear_cancel,
                visibilityLabel,
                toggleVisibilityIntent
            )
        }

        return builder
            .addAction(
                android.R.drawable.ic_lock_power_off,
                getString(R.string.notification_action_stop),
                stopIntent
            )
            .build()
    }

    @SuppressLint("RtlHardcoded")
    private fun ensureOverlayViewsAttached() {
        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        if (hideTargetContainer == null) {
            val density = resources.displayMetrics.density
            val hideParams = WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                overlayType,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                y = (28 * density).toInt()
            }

            val hideCompose = ComposeView(this).apply {
                setContent {
                    val isOverZone by OverlayStateHolder.isDraggingOverHideZone.collectAsState()
                    HideBubbleDropZone(isOverZone = isOverZone)
                }
            }

            val hideContainer = FrameLayout(this).apply {
                visibility = View.GONE
                lifecycleOwner.attachToView(this)
                addView(hideCompose)
            }
            hideTargetContainer = hideContainer
            windowManager.addView(hideContainer, hideParams)
        }

        if (autoActionHudContainer == null) {
            val density = resources.displayMetrics.density
            val hudParams = WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                overlayType,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                y = (24 * density).toInt()
            }

            val hudCompose = ComposeView(this).apply {
                setContent {
                    val status by OverlayStateHolder.automationStatus.collectAsState()
                    AutoActionKillSwitchHud(
                        status = status,
                        onKillSwitchStop = { cancelAutomationKillSwitch() }
                    )
                }
            }

            val hudContainer = FrameLayout(this).apply {
                visibility = View.GONE
                lifecycleOwner.attachToView(this)
                addView(hudCompose)
            }
            autoActionHudContainer = hudContainer
            windowManager.addView(hudContainer, hudParams)
        }

        if (bubbleContainer == null) {
            val density = resources.displayMetrics.density
            val screenWidth = getScreenWidthPx()
            val edgeMargin = (12 * density).toInt()
            val bubbleSizePx = (64 * density).toInt()

            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                overlayType,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.LEFT
                x = (screenWidth - bubbleSizePx - edgeMargin).coerceAtLeast(edgeMargin)
                y = (220 * density).toInt()
            }
            bubbleParams = params

            val composeView = ComposeView(this).apply {
                setContent {
                    val hasProjection by OverlayStateHolder.hasActiveProjection.collectAsState()
                    val uiState by OverlayStateHolder.overlayUiState.collectAsState()
                    val customPath by OverlayStateHolder.customBubbleImagePath.collectAsState()
                    val imageRevision by OverlayStateHolder.customBubbleImageRevision.collectAsState()
                    val bubbleSize by OverlayStateHolder.bubbleSize.collectAsState()
                    val bubbleOpacity by OverlayStateHolder.bubbleOpacity.collectAsState()
                    val isProcessing = uiState is OverlayUiState.Capturing ||
                        uiState is OverlayUiState.Loading ||
                        uiState is OverlayUiState.Streaming

                    FloatingBubbleContent(
                        hasActiveProjection = hasProjection,
                        isProcessing = isProcessing,
                        customImagePath = customPath,
                        imageRevision = imageRevision,
                        bubbleSize = bubbleSize,
                        bubbleOpacity = bubbleOpacity
                    )
                }
            }

            val container = BubbleDragContainer(
                context = this,
                getParams = { bubbleParams },
                getScreenHeight = { getScreenHeightPx() },
                onDragStart = {
                    hideTargetContainer?.visibility = View.VISIBLE
                },
                onMove = { updated, inHideZone ->
                    OverlayStateHolder.setDraggingOverHideZone(inHideZone)
                    try {
                        windowManager.updateViewLayout(bubbleContainer, updated)
                    } catch (_: Exception) {
                    }
                },
                onRelease = { inHideZone ->
                    hideTargetContainer?.visibility = View.GONE
                    OverlayStateHolder.setDraggingOverHideZone(false)
                    if (inHideZone) {
                        hideBubble()
                    } else {
                        snapBubbleToEdge()
                    }
                },
                onSingleTap = { triggerCaptureAndAnalyze() }
            ).apply {
                visibility = if (OverlayStateHolder.isBubbleHidden.value) View.GONE else View.VISIBLE
                lifecycleOwner.attachToView(this)
                addView(composeView)
            }

            bubbleContainer = container
            windowManager.addView(container, params)
        }

        if (panelContainer == null) {
            val density = resources.displayMetrics.density
            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                overlayType,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                y = (56 * density).toInt()
            }
            panelParams = params

            val composeView = ComposeView(this).apply {
                setContent {
                    val uiState by OverlayStateHolder.overlayUiState.collectAsState()
                    val activeMode by OverlayStateHolder.activeMode.collectAsState()
                    val autoActionMode by OverlayStateHolder.autoActionMode.collectAsState()
                    val automationStatus by OverlayStateHolder.automationStatus.collectAsState()

                    FloatingResultCard(
                        uiState = uiState,
                        activeMode = activeMode,
                        autoActionMode = autoActionMode,
                        automationStatus = automationStatus,
                        onSelectMode = { mode -> switchModeAndReanalyze(mode) },
                        onSelectAutoActionMode = { newAutoMode ->
                            serviceScope.launch {
                                preferencesRepository.setAutoActionMode(newAutoMode)
                            }
                        },
                        onRunPlanManually = { plan ->
                            val autoMode = OverlayStateHolder.autoActionMode.value
                            val effectiveMode = if (autoMode == AutoActionMode.MANUAL) {
                                AutoActionMode.FILL_ONLY
                            } else {
                                autoMode
                            }
                            runAutomationPlan(
                                plan = plan,
                                autoMode = effectiveMode,
                                delayMs = OverlayStateHolder.autoActionDelayMs.value,
                                expectedPackage = lastCapturedPackage
                            )
                        },
                        onCancelAutomation = { cancelAutomationKillSwitch() },
                        onRecapture = { triggerCaptureAndAnalyze() },
                        onRequestProjectionPermission = { requestProjectionPermission(triggerCapture = true) },
                        onCopyText = { text -> copyToClipboard(text) },
                        onMinimize = { collapsePanelToBubble() },
                        onHideBubble = { hideBubble() },
                        onDragVertical = { deltaY -> movePanelVertically(deltaY) }
                    )
                }
            }

            val container = FrameLayout(this).apply {
                visibility = View.GONE
                lifecycleOwner.attachToView(this)
                addView(composeView)
            }

            panelContainer = container
            windowManager.addView(container, params)
        }
    }

    private fun removeOverlayViews() {
        bubbleContainer?.let { view ->
            try {
                windowManager.removeView(view)
            } catch (_: Exception) {
            }
        }
        bubbleContainer = null

        panelContainer?.let { view ->
            try {
                windowManager.removeView(view)
            } catch (_: Exception) {
            }
        }
        panelContainer = null

        hideTargetContainer?.let { view ->
            try {
                windowManager.removeView(view)
            } catch (_: Exception) {
            }
        }
        hideTargetContainer = null

        autoActionHudContainer?.let { view ->
            try {
                windowManager.removeView(view)
            } catch (_: Exception) {
            }
        }
        autoActionHudContainer = null
    }

    private fun hideBubble() {
        analysisJob?.cancel()
        automationJob?.cancel()
        hideTargetContainer?.visibility = View.GONE
        autoActionHudContainer?.visibility = View.GONE
        panelContainer?.visibility = View.GONE
        bubbleContainer?.visibility = View.GONE
        OverlayStateHolder.setDraggingOverHideZone(false)
        OverlayStateHolder.setBubbleHidden(true)
        OverlayStateHolder.setOverlayUiState(OverlayUiState.BubbleIdle)
        updateNotification()
    }

    private fun showBubble() {
        OverlayStateHolder.setBubbleHidden(false)
        panelContainer?.visibility = View.GONE
        autoActionHudContainer?.visibility = View.GONE
        bubbleContainer?.visibility = View.VISIBLE
        OverlayStateHolder.setOverlayUiState(OverlayUiState.BubbleIdle)
        updateNotification()
    }

    private fun snapBubbleToEdge() {
        val container = bubbleContainer ?: return
        val params = bubbleParams ?: return
        val screenWidth = getScreenWidthPx()
        val density = resources.displayMetrics.density
        val edgeMargin = (12 * density).toInt()
        val viewWidth = if (container.width > 0) container.width else (64 * density).toInt()

        val centerX = params.x + viewWidth / 2
        val targetX = if (centerX < screenWidth / 2) {
            edgeMargin
        } else {
            (screenWidth - viewWidth - edgeMargin).coerceAtLeast(edgeMargin)
        }

        edgeSnapAnimator?.cancel()
        edgeSnapAnimator = ValueAnimator.ofInt(params.x, targetX).apply {
            duration = 220L
            interpolator = DecelerateInterpolator()
            addUpdateListener { anim ->
                val value = anim.animatedValue as Int
                params.x = value
                try {
                    if (container.isAttachedToWindow) {
                        windowManager.updateViewLayout(container, params)
                    }
                } catch (_: Exception) {
                }
            }
            start()
        }
    }

    private fun movePanelVertically(deltaY: Float) {
        val container = panelContainer ?: return
        val params = panelParams ?: return
        val maxY = (getScreenHeightPx() * 0.55f).toInt()
        val minY = (24 * resources.displayMetrics.density).toInt()
        params.y = (params.y + deltaY.toInt()).coerceIn(minY, maxY)
        try {
            if (container.isAttachedToWindow) {
                windowManager.updateViewLayout(container, params)
            }
        } catch (_: Exception) {
        }
    }

    private fun triggerCaptureAndAnalyze() {
        serviceScope.launch {
            val prefs = preferencesRepository.getPreferences()
            if (prefs.hapticEnabled) {
                performHapticPulse()
            }

            if (!screenCaptureManager.hasActiveProjection()) {
                OverlayStateHolder.setHasActiveProjection(false)
                requestProjectionPermission(triggerCapture = true)
                return@launch
            }

            analysisJob?.cancel()
            automationJob?.cancel()
            OverlayStateHolder.setAutomationStatus(AutomationExecutionStatus())

            val mode = OverlayStateHolder.activeMode.value

            // Hide overlay windows temporarily so screenshot & UI hierarchy capture only the target app.
            bubbleContainer?.visibility = View.GONE
            panelContainer?.visibility = View.GONE
            hideTargetContainer?.visibility = View.GONE
            autoActionHudContainer?.visibility = View.GONE
            OverlayStateHolder.setOverlayUiState(OverlayUiState.Capturing)

            delay(180L)

            val accessibilityService = ScreenAutomationService.instance
            lastCapturedPackage = accessibilityService?.getActivePackageName()
            lastCapturedHierarchy = accessibilityService?.captureUiHierarchySummary(
                screenWidth = getScreenWidthPx(),
                screenHeight = getScreenHeightPx()
            )

            val capturedBitmap = withContext(Dispatchers.Default) {
                screenCaptureManager.captureScreen()
            }

            if (capturedBitmap == null) {
                if (!screenCaptureManager.hasActiveProjection()) {
                    OverlayStateHolder.setHasActiveProjection(false)
                    showErrorPanel(
                        mode = mode,
                        type = OverlayErrorType.PROJECTION_REVOKED,
                        message = "Izin tangkap layar berakhir. Ketuk tombol di bawah untuk mengizinkan ulang."
                    )
                } else {
                    showErrorPanel(
                        mode = mode,
                        type = OverlayErrorType.SCREENSHOT_FAILED,
                        message = "Gagal menangkap layar saat ini. Pastikan layar aktif dan tidak dilindungi privasi DRM."
                    )
                }
                return@launch
            }

            OverlayStateHolder.updateLastBitmap(capturedBitmap)
            analyzeBitmap(capturedBitmap, mode)
        }
    }

    private fun switchModeAndReanalyze(newMode: AnalysisMode) {
        OverlayStateHolder.setActiveMode(newMode)
        val cachedBitmap = OverlayStateHolder.lastCapturedBitmap
        if (cachedBitmap != null && !cachedBitmap.isRecycled) {
            analyzeBitmap(cachedBitmap, newMode)
        } else {
            triggerCaptureAndAnalyze()
        }
    }

    private fun analyzeBitmap(bitmap: Bitmap, mode: AnalysisMode) {
        analysisJob?.cancel()
        analysisJob = serviceScope.launch {
            bubbleContainer?.visibility = View.GONE
            panelContainer?.visibility = View.VISIBLE
            OverlayStateHolder.setOverlayUiState(OverlayUiState.Loading(mode))

            try {
                val prefs = preferencesRepository.preferencesFlow.first()
                val shouldDetectElements = prefs.autoActionMode != AutoActionMode.MANUAL ||
                    ScreenAutomationService.isConnected.value

                if (shouldDetectElements) {
                    val plan = screenAiRepository.analyzeScreenWithActionPlan(
                        screenshot = bitmap,
                        mode = mode,
                        language = prefs.outputLanguage,
                        uiHierarchySummary = lastCapturedHierarchy
                    )
                    OverlayStateHolder.setOverlayUiState(
                        OverlayUiState.Success(mode, plan.answerText, plan)
                    )
                    preferencesRepository.addHistoryItem(mode, plan.answerText)
                    if (prefs.autoCopyEnabled) {
                        copyToClipboard(plan.answerText)
                    }

                    if (prefs.autoActionMode != AutoActionMode.MANUAL) {
                        runAutomationPlan(
                            plan = plan,
                            autoMode = prefs.autoActionMode,
                            delayMs = prefs.autoActionDelayMs,
                            expectedPackage = lastCapturedPackage
                        )
                    }
                } else {
                    screenAiRepository.analyzeScreenStream(
                        screenshot = bitmap,
                        mode = mode,
                        language = prefs.outputLanguage
                    ).collect { event ->
                        when (event) {
                            is AiStreamEvent.Streaming -> {
                                OverlayStateHolder.setOverlayUiState(
                                    OverlayUiState.Streaming(mode, event.accumulatedText)
                                )
                            }

                            is AiStreamEvent.Completed -> {
                                OverlayStateHolder.setOverlayUiState(
                                    OverlayUiState.Success(mode, event.fullText, plan = null)
                                )
                                preferencesRepository.addHistoryItem(mode, event.fullText)
                                if (prefs.autoCopyEnabled) {
                                    copyToClipboard(event.fullText)
                                }
                            }
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: NoInternetException) {
                showErrorPanel(
                    mode = mode,
                    type = OverlayErrorType.NO_INTERNET,
                    message = e.message ?: "Tidak ada koneksi internet."
                )
            } catch (e: Exception) {
                Log.e(TAG, "AI analysis failed", e)
                showErrorPanel(
                    mode = mode,
                    type = OverlayErrorType.AI_ERROR,
                    message = ScreenAiRepository.toUserFriendlyErrorMessage(e, applicationContext)
                )
            }
        }
    }

    private fun runAutomationPlan(
        plan: StructuredScreenPlan,
        autoMode: AutoActionMode,
        delayMs: Long,
        expectedPackage: String?
    ) {
        automationJob?.cancel()
        automationJob = serviceScope.launch {
            autoActionHudContainer?.visibility = View.VISIBLE
            updateNotification()

            try {
                val result = automationCoordinator.executePlan(
                    plan = plan,
                    autoMode = autoMode,
                    delayMs = delayMs,
                    expectedPackage = expectedPackage,
                    screenWidth = getScreenWidthPx(),
                    screenHeight = getScreenHeightPx(),
                    onBeforeGestureOverlayHide = {
                        // Hide big result panel during automated touch/gesture dispatch so it never blocks targets.
                        panelContainer?.visibility = View.GONE
                        bubbleContainer?.visibility = View.GONE
                        delay(120L)
                    }
                )
                OverlayStateHolder.setAutomationStatus(result)
            } catch (e: CancellationException) {
                throw e
            } finally {
                autoActionHudContainer?.visibility = View.GONE
                panelContainer?.visibility = View.VISIBLE
                updateNotification()
            }
        }
    }

    private fun cancelAutomationKillSwitch() {
        automationJob?.cancel()
        automationJob = null
        autoActionHudContainer?.visibility = View.GONE
        val currentLogs = OverlayStateHolder.automationStatus.value.logs.toMutableList()
        val msg = "Aksi otomatis dibatalkan via Kill Switch."
        if (currentLogs.lastOrNull() != msg) {
            currentLogs.add(msg)
        }
        OverlayStateHolder.setAutomationStatus(
            AutomationExecutionStatus(
                phase = AutomationPhase.CANCELLED,
                currentStepMessage = msg,
                logs = currentLogs
            )
        )
        if (OverlayStateHolder.overlayUiState.value !is OverlayUiState.BubbleIdle) {
            panelContainer?.visibility = View.VISIBLE
        }
        updateNotification()
    }

    private fun showErrorPanel(
        mode: AnalysisMode,
        type: OverlayErrorType,
        message: String
    ) {
        bubbleContainer?.visibility = View.GONE
        autoActionHudContainer?.visibility = View.GONE
        panelContainer?.visibility = View.VISIBLE
        OverlayStateHolder.setOverlayUiState(
            OverlayUiState.Error(mode = mode, type = type, message = message)
        )
    }

    private fun collapsePanelToBubble() {
        analysisJob?.cancel()
        automationJob?.cancel()
        autoActionHudContainer?.visibility = View.GONE
        panelContainer?.visibility = View.GONE
        OverlayStateHolder.setBubbleHidden(false)
        bubbleContainer?.visibility = View.VISIBLE
        OverlayStateHolder.setOverlayUiState(OverlayUiState.BubbleIdle)
        OverlayStateHolder.setAutomationStatus(AutomationExecutionStatus())
        updateNotification()
    }

    private fun requestProjectionPermission(triggerCapture: Boolean) {
        collapsePanelToBubble()
        startActivity(
            ProjectionPermissionActivity.createIntent(
                context = this,
                triggerCaptureAfterGrant = triggerCapture
            )
        )
    }

    private fun copyToClipboard(text: String) {
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("LayarAI Jawaban", text))
    }

    private fun performHapticPulse() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val manager = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                manager.defaultVibrator.vibrate(
                    VibrationEffect.createOneShot(25L, VibrationEffect.DEFAULT_AMPLITUDE)
                )
            } else {
                @Suppress("DEPRECATION")
                val vibrator = getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator.vibrate(
                        VibrationEffect.createOneShot(25L, VibrationEffect.DEFAULT_AMPLITUDE)
                    )
                } else {
                    @Suppress("DEPRECATION")
                    vibrator.vibrate(25L)
                }
            }
        } catch (_: Exception) {
        }
    }

    private fun getScreenWidthPx(): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            windowManager.currentWindowMetrics.bounds.width()
        } else {
            val metrics = DisplayMetrics()
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay.getRealMetrics(metrics)
            metrics.widthPixels
        }
    }

    private fun getScreenHeightPx(): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            windowManager.currentWindowMetrics.bounds.height()
        } else {
            val metrics = DisplayMetrics()
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay.getRealMetrics(metrics)
            metrics.heightPixels
        }
    }

    companion object {
        const val ACTION_START_PROJECTION = "com.example.action.START_PROJECTION"
        const val ACTION_CAPTURE_NOW = "com.example.action.CAPTURE_NOW"
        const val ACTION_HIDE_BUBBLE = "com.example.action.HIDE_BUBBLE"
        const val ACTION_SHOW_BUBBLE = "com.example.action.SHOW_BUBBLE"
        const val ACTION_CANCEL_AUTO_ACTION = "com.example.action.CANCEL_AUTO_ACTION"
        const val ACTION_STOP_SERVICE = "com.example.action.STOP_SERVICE"

        const val EXTRA_RESULT_CODE = "extra_result_code"
        const val EXTRA_RESULT_DATA = "extra_result_data"
        const val EXTRA_TRIGGER_CAPTURE = "extra_trigger_capture"
    }
}

private class BubbleDragContainer(
    context: Context,
    private val getParams: () -> WindowManager.LayoutParams?,
    private val getScreenHeight: () -> Int,
    private val onDragStart: () -> Unit,
    private val onMove: (WindowManager.LayoutParams, inHideZone: Boolean) -> Unit,
    private val onRelease: (inHideZone: Boolean) -> Unit,
    private val onSingleTap: () -> Unit
) : FrameLayout(context) {

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private var initialX = 0
    private var initialY = 0
    private var downRawX = 0f
    private var downRawY = 0f
    private var isDragging = false

    private fun isInHideZone(rawY: Float): Boolean {
        val screenHeight = getScreenHeight().coerceAtLeast(1)
        return rawY >= screenHeight * 0.80f
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        val params = getParams() ?: return super.dispatchTouchEvent(ev)
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                initialX = params.x
                initialY = params.y
                downRawX = ev.rawX
                downRawY = ev.rawY
                isDragging = false
                super.dispatchTouchEvent(ev)
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                val dx = ev.rawX - downRawX
                val dy = ev.rawY - downRawY
                if (!isDragging && (abs(dx) > touchSlop || abs(dy) > touchSlop)) {
                    isDragging = true
                    onDragStart()
                }
                if (isDragging) {
                    params.x = initialX + dx.toInt()
                    params.y = (initialY + dy.toInt()).coerceAtLeast(0)
                    onMove(params, isInHideZone(ev.rawY))
                }
                return true
            }

            MotionEvent.ACTION_UP -> {
                super.dispatchTouchEvent(ev)
                if (isDragging) {
                    onRelease(isInHideZone(ev.rawY))
                } else {
                    onSingleTap()
                }
                isDragging = false
                return true
            }

            MotionEvent.ACTION_CANCEL -> {
                super.dispatchTouchEvent(ev)
                if (isDragging) {
                    onRelease(false)
                }
                isDragging = false
                return true
            }
        }
        return super.dispatchTouchEvent(ev)
    }
}
