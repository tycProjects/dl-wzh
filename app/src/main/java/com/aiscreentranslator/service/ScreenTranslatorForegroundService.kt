package com.aiscreentranslator.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.Rect
import android.os.Build
import android.os.IBinder
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.aiscreentranslator.AiScreenTranslatorApp
import com.aiscreentranslator.MainActivity
import com.aiscreentranslator.R
import com.aiscreentranslator.domain.live.LiveTranslationCoordinator
import com.aiscreentranslator.domain.model.AppSettings
import com.aiscreentranslator.domain.model.CaptureMode
import com.aiscreentranslator.domain.model.ServiceStatus
import com.aiscreentranslator.domain.model.TranslationError
import com.aiscreentranslator.domain.model.TranslationOutcome
import com.aiscreentranslator.domain.model.TranslationRequest
import com.aiscreentranslator.service.overlay.FloatingOverlayController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Foreground Service managing MediaProjection screen capture, Floating Overlays,
 * Instant Translation (Full Screen & Area Selection), and Continuous Live Translation.
 */
class ScreenTranslatorForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private lateinit var app: AiScreenTranslatorApp
    private lateinit var captureManager: ScreenCaptureManager
    private lateinit var overlayController: FloatingOverlayController
    private lateinit var liveCoordinator: LiveTranslationCoordinator

    private var settingsSnapshot: AppSettings = AppSettings()
    private var currentMode: CaptureMode = CaptureMode.INSTANT
    private var liveLoopJob: Job? = null
    private var instantJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        app = application as AiScreenTranslatorApp
        createNotificationChannel()

        captureManager = ScreenCaptureManager(
            context = this,
            onProjectionStopped = {
                serviceScope.launch {
                    stopAllAndShutdown("หยุดการจับภาพหน้าจอแล้ว")
                }
            },
            onProtectedContentDetected = { isProtected ->
                serviceScope.launch {
                    if (isProtected) {
                        app.container.runtimeState.updateServiceStatus(ServiceStatus.PROTECTED_SCREEN)
                        app.container.runtimeState.setProtectedScreenNotice(
                            "หน้าจอนี้ถูกป้องกันการจับภาพ (FLAG_SECURE) ระบบไม่สามารถอ่านข้อความจากหน้านี้ได้"
                        )
                        overlayController.showProtectedScreenNotice(true)
                    } else {
                        app.container.runtimeState.setProtectedScreenNotice(null)
                        overlayController.showProtectedScreenNotice(false)
                        if (captureManager.isRunning()) {
                            app.container.runtimeState.updateServiceStatus(
                                if (currentMode == CaptureMode.LIVE) ServiceStatus.ACTIVE_LIVE else ServiceStatus.ACTIVE_INSTANT
                            )
                        }
                    }
                }
            }
        )

        overlayController = FloatingOverlayController(
            context = this,
            callbacks = object : FloatingOverlayController.Callbacks {
                override fun onInstantTranslateClicked() {
                    triggerInstantTranslation(cropRect = null)
                }

                override fun onAreaSelected(rect: Rect) {
                    triggerInstantTranslation(cropRect = rect)
                }

                override fun onToggleLiveModeClicked() {
                    val next = if (currentMode == CaptureMode.LIVE) CaptureMode.INSTANT else CaptureMode.LIVE
                    switchCaptureMode(next)
                }

                override fun onToggleLivePauseClicked() {
                    val nextPaused = !liveCoordinator.isPaused.value
                    liveCoordinator.setPaused(nextPaused)
                    overlayController.setLivePaused(nextPaused)
                }

                override fun onRetranslateClicked(originalText: String) {
                    retranslateText(originalText)
                }

                override fun onClearContextClicked() {
                    app.container.contextMemory.clearContext()
                    liveCoordinator.clearSubtitles()
                }

                override fun onStopServiceClicked() {
                    stopAllAndShutdown(null)
                }
            }
        )

        liveCoordinator = LiveTranslationCoordinator(
            scope = serviceScope,
            translateAction = { request ->
                app.container.performTranslation(request, saveToHistoryIfEnabled = true)
            }
        )

        observeSettings()
        observeLiveCoordinator()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, -1)
                val projectionData: Intent? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(EXTRA_PROJECTION_DATA, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(EXTRA_PROJECTION_DATA)
                }
                val modeName = intent.getStringExtra(EXTRA_MODE)
                val requestedMode = runCatching { CaptureMode.valueOf(modeName ?: "") }.getOrDefault(CaptureMode.INSTANT)

                if (projectionData == null) {
                    stopAllAndShutdown("ไม่พบสิทธิ์การจับภาพหน้าจอ กรุณาอนุญาตใหม่อีกครั้ง")
                    return START_NOT_STICKY
                }

                // Android 14/15/16 CRITICAL: Start foreground with MEDIA_PROJECTION type BEFORE getMediaProjection()
                startForegroundInternal(requestedMode)

                val started = captureManager.start(resultCode, projectionData)
                if (!started) {
                    stopAllAndShutdown("ไม่สามารถเริ่มระบบจับภาพหน้าจอได้ กรุณาลองใหม่อีกครั้ง")
                    return START_NOT_STICKY
                }

                if (PermissionHelper.canDrawOverlays(this)) {
                    overlayController.showFloatingButton()
                }
                switchCaptureMode(requestedMode)
            }

            ACTION_SWITCH_MODE -> {
                val modeName = intent.getStringExtra(EXTRA_MODE)
                val nextMode = runCatching { CaptureMode.valueOf(modeName ?: "") }.getOrDefault(CaptureMode.INSTANT)
                if (captureManager.isRunning()) {
                    switchCaptureMode(nextMode)
                }
            }

            ACTION_TOGGLE_LIVE -> {
                if (captureManager.isRunning()) {
                    val next = if (currentMode == CaptureMode.LIVE) CaptureMode.INSTANT else CaptureMode.LIVE
                    switchCaptureMode(next)
                }
            }

            ACTION_STOP -> {
                stopAllAndShutdown(null)
            }
        }
        return START_NOT_STICKY
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        captureManager.handleConfigurationChanged()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        liveLoopJob?.cancel()
        instantJob?.cancel()
        overlayController.removeAllOverlays()
        captureManager.stop()
        app.container.runtimeState.updateServiceStatus(ServiceStatus.STOPPED)
        app.container.runtimeState.setBusy(false)
        app.container.runtimeState.setProtectedScreenNotice(null)
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun observeSettings() {
        serviceScope.launch {
            app.container.settingsRepository.settingsFlow.collectLatest { settings ->
                settingsSnapshot = settings
                overlayController.updateSettings(settings)
            }
        }
    }

    private fun observeLiveCoordinator() {
        serviceScope.launch {
            liveCoordinator.subtitles.collectLatest { items ->
                app.container.runtimeState.updateLiveSubtitles(items)
                overlayController.updateLiveSubtitles(items, liveCoordinator.lastError.value)
            }
        }
        serviceScope.launch {
            liveCoordinator.lastError.collectLatest { err ->
                overlayController.updateLiveSubtitles(liveCoordinator.subtitles.value, err)
            }
        }
    }

    private fun switchCaptureMode(mode: CaptureMode) {
        currentMode = mode
        app.container.runtimeState.updateCaptureMode(mode)
        app.container.runtimeState.updateServiceStatus(
            if (mode == CaptureMode.LIVE) ServiceStatus.ACTIVE_LIVE else ServiceStatus.ACTIVE_INSTANT
        )
        overlayController.updateMode(mode)
        updateNotification(mode)

        liveLoopJob?.cancel()
        if (mode == CaptureMode.LIVE) {
            liveCoordinator.reset()
            liveCoordinator.setPaused(false)
            overlayController.setLivePaused(false)
            startLiveTranslationLoop()
        } else {
            liveCoordinator.reset()
        }
    }

    private fun triggerInstantTranslation(cropRect: Rect?) {
        instantJob?.cancel()
        instantJob = serviceScope.launch {
            if (!captureManager.isRunning()) {
                overlayController.showErrorCard(
                    TranslationError.InvalidInput("ระบบจับภาพหน้าจอหยุดทำงานแล้ว กรุณากดเริ่มแปลใหม่")
                )
                return@launch
            }

            app.container.runtimeState.setBusy(true)
            overlayController.setBusy(true)

            // Hide our own overlay briefly so OCR reads only the underlying app
            overlayController.setOverlaysVisibleForCapture(false)
            delay(140L)
            val captured = captureManager.captureLatestFrame()
            overlayController.setOverlaysVisibleForCapture(true)

            if (captured == null) {
                app.container.runtimeState.setBusy(false)
                overlayController.setBusy(false)
                overlayController.showErrorCard(
                    TranslationError.InvalidInput("ไม่สามารถจับภาพหน้าจอได้ หรือหน้าจอถูกป้องกันด้วย FLAG_SECURE")
                )
                return@launch
            }

            try {
                if (captured.isLikelyProtected) {
                    overlayController.showProtectedScreenNotice(true)
                    overlayController.showErrorCard(
                        TranslationError.InvalidInput("ตรวจพบหน้าจอที่ถูกป้องกัน (FLAG_SECURE) ไม่สามารถอ่านข้อความได้")
                    )
                    return@launch
                }

                val ocrResult = app.container.ocrEngine.recognize(
                    bitmap = captured.bitmap,
                    sourceLanguage = settingsSnapshot.sourceLanguage,
                    cropRect = cropRect,
                    smallTextBoost = settingsSnapshot.ocrSmallTextBoost,
                    minConfidence = settingsSnapshot.ocrMinConfidence,
                    suppressDuplicates = settingsSnapshot.ocrSuppressDuplicates
                )

                if (ocrResult.isEmpty) {
                    val msg = ocrResult.lowConfidenceWarning
                        ?: "ไม่พบข้อความภาษาอังกฤษหรือภาษาจีนบนหน้าจอ ลองใช้ 'เลือกพื้นที่' ครอบบริเวณข้อความโดยตรง"
                    overlayController.showErrorCard(TranslationError.InvalidInput(msg))
                    return@launch
                }

                val style = if (settingsSnapshot.gamingModeEnabled) {
                    com.aiscreentranslator.domain.model.TranslationStyle.GAMING
                } else {
                    settingsSnapshot.translationStyle
                }

                val request = TranslationRequest(
                    text = ocrResult.fullOrderedText,
                    sourceLanguageHint = if (settingsSnapshot.sourceLanguage == com.aiscreentranslator.domain.model.SourceLanguage.AUTO) {
                        ocrResult.detectedLanguage
                    } else {
                        settingsSnapshot.sourceLanguage
                    },
                    style = style,
                    gamingModeEnabled = settingsSnapshot.gamingModeEnabled,
                    ocrHasLowConfidence = ocrResult.hasLowConfidenceSegments,
                    requestAlternatives = true
                )

                when (val outcome = app.container.performTranslation(request)) {
                    is TranslationOutcome.Success -> overlayController.showTranslationResultCard(outcome.result)
                    is TranslationOutcome.Failure -> overlayController.showErrorCard(outcome.error)
                }
            } finally {
                if (!captured.bitmap.isRecycled) {
                    captured.bitmap.recycle()
                }
                app.container.runtimeState.setBusy(false)
                overlayController.setBusy(false)
            }
        }
    }

    private fun retranslateText(originalText: String) {
        instantJob?.cancel()
        instantJob = serviceScope.launch {
            app.container.runtimeState.setBusy(true)
            overlayController.setBusy(true)
            try {
                val request = TranslationRequest(
                    text = originalText,
                    sourceLanguageHint = settingsSnapshot.sourceLanguage,
                    style = settingsSnapshot.translationStyle,
                    gamingModeEnabled = settingsSnapshot.gamingModeEnabled,
                    forceBypassCache = true,
                    requestAlternatives = true
                )
                when (val outcome = app.container.performTranslation(request)) {
                    is TranslationOutcome.Success -> overlayController.showTranslationResultCard(outcome.result)
                    is TranslationOutcome.Failure -> overlayController.showErrorCard(outcome.error)
                }
            } finally {
                app.container.runtimeState.setBusy(false)
                overlayController.setBusy(false)
            }
        }
    }

    /**
     * Continuous Live Translation loop with adaptive frame sampling, visual change gating,
     * OCR deduplication, caching, debounce, and rate limiting.
     */
    private fun startLiveTranslationLoop() {
        liveLoopJob?.cancel()
        liveLoopJob = serviceScope.launch(Dispatchers.Default) {
            while (isActive && captureManager.isRunning() && currentMode == CaptureMode.LIVE) {
                val perfMode = settingsSnapshot.performanceMode

                if (!liveCoordinator.isPaused.value) {
                    val frame = captureManager.captureLatestFrame()
                    if (frame != null) {
                        try {
                            if (!frame.isLikelyProtected &&
                                liveCoordinator.shouldRunOcrForFrame(frame.signature, perfMode)
                            ) {
                                // Exclude bottom 22% strip where the live subtitle bar usually sits to avoid self-reading
                                val safeHeight = (frame.bitmap.height * 0.78f).toInt().coerceAtLeast(100)
                                val liveCrop = Rect(0, 0, frame.bitmap.width, safeHeight)

                                val ocrResult = app.container.ocrEngine.recognize(
                                    bitmap = frame.bitmap,
                                    sourceLanguage = settingsSnapshot.sourceLanguage,
                                    cropRect = liveCrop,
                                    smallTextBoost = settingsSnapshot.ocrSmallTextBoost,
                                    minConfidence = settingsSnapshot.ocrMinConfidence,
                                    suppressDuplicates = settingsSnapshot.ocrSuppressDuplicates
                                )

                                if (!ocrResult.isEmpty) {
                                    val style = if (settingsSnapshot.gamingModeEnabled) {
                                        com.aiscreentranslator.domain.model.TranslationStyle.GAMING
                                    } else {
                                        settingsSnapshot.translationStyle
                                    }
                                    liveCoordinator.onOcrResult(
                                        ocrResult = ocrResult,
                                        sourceLanguage = settingsSnapshot.sourceLanguage,
                                        style = style,
                                        performanceMode = perfMode,
                                        gamingModeEnabled = settingsSnapshot.gamingModeEnabled
                                    )
                                }
                            }
                        } finally {
                            if (!frame.bitmap.isRecycled) {
                                frame.bitmap.recycle()
                            }
                        }
                    }
                }

                delay(perfMode.frameIntervalMs)
            }
        }
    }

    private fun stopAllAndShutdown(toastMessage: String?) {
        liveLoopJob?.cancel()
        instantJob?.cancel()
        overlayController.removeAllOverlays()
        captureManager.stop()
        app.container.runtimeState.updateServiceStatus(ServiceStatus.STOPPED)
        app.container.runtimeState.setBusy(false)
        app.container.runtimeState.setProtectedScreenNotice(null)
        if (!toastMessage.isNullOrBlank()) {
            Toast.makeText(this, toastMessage, Toast.LENGTH_SHORT).show()
        }
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun startForegroundInternal(mode: CaptureMode) {
        val notification = buildNotification(mode)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun updateNotification(mode: CaptureMode) {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(NOTIFICATION_ID, buildNotification(mode))
    }

    private fun buildNotification(mode: CaptureMode): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val stopPendingIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, ScreenTranslatorForegroundService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val toggleLivePendingIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, ScreenTranslatorForegroundService::class.java).apply { action = ACTION_TOGGLE_LIVE },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val title = if (mode == CaptureMode.LIVE) {
            getString(R.string.notification_title_live)
        } else {
            getString(R.string.notification_title_instant)
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(getString(R.string.notification_text_active))
            .setOngoing(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(openAppIntent)
            .addAction(0, getString(R.string.notification_action_toggle_live), toggleLivePendingIntent)
            .addAction(0, getString(R.string.notification_action_stop), stopPendingIntent)
            .build()
    }

    private fun createNotificationChannel() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.notification_channel_desc)
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    companion object {
        private const val CHANNEL_ID = "screen_translator_service_channel"
        private const val NOTIFICATION_ID = 1042

        const val ACTION_START = "com.aiscreentranslator.action.START"
        const val ACTION_STOP = "com.aiscreentranslator.action.STOP"
        const val ACTION_SWITCH_MODE = "com.aiscreentranslator.action.SWITCH_MODE"
        const val ACTION_TOGGLE_LIVE = "com.aiscreentranslator.action.TOGGLE_LIVE"

        private const val EXTRA_RESULT_CODE = "extra_result_code"
        private const val EXTRA_PROJECTION_DATA = "extra_projection_data"
        private const val EXTRA_MODE = "extra_mode"

        fun startWithProjection(
            context: Context,
            resultCode: Int,
            projectionData: Intent,
            mode: CaptureMode
        ) {
            val intent = Intent(context, ScreenTranslatorForegroundService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_RESULT_CODE, resultCode)
                putExtra(EXTRA_PROJECTION_DATA, projectionData)
                putExtra(EXTRA_MODE, mode.name)
            }
            context.startForegroundService(intent)
        }

        fun switchMode(context: Context, mode: CaptureMode) {
            val intent = Intent(context, ScreenTranslatorForegroundService::class.java).apply {
                action = ACTION_SWITCH_MODE
                putExtra(EXTRA_MODE, mode.name)
            }
            context.startService(intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, ScreenTranslatorForegroundService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
