package com.prismlite.shader

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.graphics.drawable.Icon
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.opengl.GLSurfaceView
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
import android.view.Surface
import android.view.View
import android.view.WindowManager
import androidx.core.content.IntentCompat

/**
 * Captura o app escolhido (Roblox) com MediaProjection, aplica o shader em OpenGL e
 * desenha o resultado numa janela de overlay que deixa os toques passarem.
 */
class ShaderService : Service() {

    private val main = Handler(Looper.getMainLooper())
    private var projection: MediaProjection? = null
    private var display: VirtualDisplay? = null
    private var glView: GLSurfaceView? = null
    private var renderer: ShaderRenderer? = null
    private var stopping = false
    private var lastPkg: String? = ROBLOX

    // Só mostra o overlay enquanto o Roblox é o app em primeiro plano
    private val poll = object : Runnable {
        override fun run() {
            if (stopping) return
            updateForeground()
            applyVisibility(lastPkg == ROBLOX)
            main.postDelayed(this, POLL_MS)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> start(intent)
            ACTION_NEXT -> {
                val n = ShaderState.presets.size
                if (n > 0) ShaderState.index = (ShaderState.index + 1) % n
                getSystemService(NotificationManager::class.java).notify(NOTIF_ID, buildNotification())
            }
            ACTION_STOP -> stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun start(intent: Intent) {
        if (projection != null || glView != null) return   // um único overlay
        if (ShaderState.presets.isEmpty()) ShaderState.presets = Preset.loadAll(this)

        createChannel()
        startForeground(NOTIF_ID, buildNotification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)

        val code = intent.getIntExtra(EXTRA_CODE, 0)
        val data = IntentCompat.getParcelableExtra(intent, EXTRA_DATA, Intent::class.java)
        if (data == null) { stopSelf(); return }

        val mpm = getSystemService(MediaProjectionManager::class.java)
        val mp = mpm.getMediaProjection(code, data)
        // Android 14+: o callback precisa ser registrado ANTES de criar o VirtualDisplay
        mp.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() { if (!stopping) stopSelf() }
        }, main)
        projection = mp

        val wm = getSystemService(WindowManager::class.java)
        val b = wm.maximumWindowMetrics.bounds
        val scale = CAPTURE_SCALE
        val capW = (b.width() * scale).toInt() and 1.inv()
        val capH = (b.height() * scale).toInt() and 1.inv()
        val dpi = resources.displayMetrics.densityDpi

        val view = GLSurfaceView(this)
        view.setEGLContextClientVersion(3)
        view.preserveEGLContextOnPause = true
        val r = ShaderRenderer(
            capW, capH,
            onSurface = { surface -> main.post { createDisplay(surface, capW, capH, dpi) } },
            requestRender = { view.requestRender() },
        )
        view.setRenderer(r)
        view.renderMode = GLSurfaceView.RENDERMODE_WHEN_DIRTY
        glView = view
        renderer = r

        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            // Android 12+ bloqueia toques que atravessam overlays com opacidade > 0.8
            alpha = OVERLAY_ALPHA
        }
        wm.addView(view, lp)
        running = true
        main.postDelayed(poll, POLL_MS)
    }

    private fun updateForeground() {
        val usm = getSystemService(UsageStatsManager::class.java)
        val now = System.currentTimeMillis()
        val events = usm.queryEvents(now - 10_000, now)
        val e = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(e)
            if (e.eventType == UsageEvents.Event.ACTIVITY_RESUMED) lastPkg = e.packageName
        }
    }

    private fun applyVisibility(show: Boolean) {
        val v = glView ?: return
        val target = if (show) View.VISIBLE else View.GONE
        if (v.visibility != target) {
            v.visibility = target
            if (show) v.requestRender()
        }
    }

    private fun createDisplay(surface: Surface, w: Int, h: Int, dpi: Int) {
        val existing = display
        if (existing != null) { existing.surface = surface; return }   // Android 14+: um VirtualDisplay por projeção
        display = projection?.createVirtualDisplay(
            "PrismLite", w, h, dpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            surface, null, null,
        )
    }

    override fun onDestroy() {
        stopping = true
        running = false
        main.removeCallbacks(poll)
        display?.release()
        projection?.stop()
        glView?.let { runCatching { getSystemService(WindowManager::class.java).removeView(it) } }
        renderer?.release()
        glView = null
        renderer = null
        projection = null
        super.onDestroy()
    }

    private fun createChannel() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "PrismLite", NotificationManager.IMPORTANCE_LOW)
        )
    }

    private fun buildNotification(): Notification {
        val name = ShaderState.current?.name ?: "-"
        fun pi(action: String) = PendingIntent.getService(
            this, action.hashCode(),
            Intent(this, ShaderService::class.java).setAction(action),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .setContentTitle("PrismLite ativo")
            .setContentText("Preset: $name · só ativo no Roblox")
            .setOngoing(true)
            .addAction(Notification.Action.Builder(
                Icon.createWithResource(this, android.R.drawable.ic_media_next), "Próximo preset", pi(ACTION_NEXT)).build())
            .addAction(Notification.Action.Builder(
                Icon.createWithResource(this, android.R.drawable.ic_menu_close_clear_cancel), "Parar", pi(ACTION_STOP)).build())
            .build()
    }

    companion object {
        const val ACTION_START = "com.prismlite.START"
        const val ACTION_NEXT = "com.prismlite.NEXT"
        const val ACTION_STOP = "com.prismlite.STOP"
        const val EXTRA_CODE = "code"
        const val EXTRA_DATA = "data"
        const val ROBLOX = "com.roblox.client"
        @Volatile var running = false
        private const val POLL_MS = 500L
        private const val CHANNEL = "prismlite"
        private const val NOTIF_ID = 1
        private const val CAPTURE_SCALE = 0.75f   // resolução da captura (menor = mais FPS)
        private const val OVERLAY_ALPHA = 0.8f
    }
}
