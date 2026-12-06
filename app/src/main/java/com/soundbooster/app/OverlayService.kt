package com.soundbooster.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import android.media.AudioManager
import androidx.core.app.NotificationCompat
import kotlin.math.max
import kotlin.math.min

class OverlayService : Service() {
    companion object {
        const val ACTION_SHOW = "com.soundbooster.app.SHOW_OVERLAY"
        private const val CHANNEL_ID = "sound_booster_overlay"
        private const val NOTIFICATION_ID = 1701
        private var runningService: OverlayService? = null
        fun updateAppVolume(value: Int) { runningService?.runOnUi { runningService?.appVolume = value.coerceIn(0, 500); runningService?.volumeLabel?.text = "${value.coerceIn(0, 500)}%" ; runningService?.appSeek?.progress = value.coerceIn(0, 500) } }
        fun updateEnabled(value: Boolean) { runningService?.runOnUi { runningService?.enabled = value; runningService?.toggleButton?.text = if (value) "Durdur" else "Başlat" } }
    }

    private lateinit var wm: WindowManager
    private var bubble: View? = null
    private var panel: View? = null
    private lateinit var bubbleParams: WindowManager.LayoutParams
    private var panelParams: WindowManager.LayoutParams? = null
    private var appVolume = 100
    private var enabled = true
    private var downX = 0f
    private var downY = 0f
    private var startX = 0
    private var startY = 0
    private var dragged = false
    private var volumeLabel: TextView? = null
    private var appSeek: SeekBar? = null
    private var toggleButton: Button? = null

    override fun onCreate() {
        super.onCreate()
        runningService = this
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        val prefs = getSharedPreferences("booster", MODE_PRIVATE)
        appVolume = prefs.getInt("app_volume", 100)
        enabled = prefs.getBoolean("enabled", true)
        createNotificationChannel()
        startForeground(NOTIFICATION_ID, buildNotification())
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_SHOW) {
            if (bubble == null) showBubble()
        }
        return START_STICKY
    }

    private fun overlayType(): Int =
        if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE

    private fun baseParams(width: Int, height: Int): WindowManager.LayoutParams =
        WindowManager.LayoutParams(width, height, overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT).apply { gravity = Gravity.TOP or Gravity.LEFT }

    private fun showBubble() {
        if (Build.VERSION.SDK_INT >= 23 && !android.provider.Settings.canDrawOverlays(this)) {
            stopSelf(); return
        }
        val prefs = getSharedPreferences("booster", MODE_PRIVATE)
        val density = resources.displayMetrics.density
        val size = (58 * density).toInt()
        bubbleParams = baseParams(size, size)
        bubbleParams.x = prefs.getInt("overlay_x", (18 * density).toInt())
        bubbleParams.y = prefs.getInt("overlay_y", (resources.displayMetrics.heightPixels * .42f).toInt())
        val icon = android.widget.ImageView(this).apply {
            setImageResource(R.drawable.ic_sound)
            scaleType = android.widget.ImageView.ScaleType.CENTER
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(164, 240, 107), Color.rgb(198, 255, 155))).apply {
                cornerRadius = 19 * density
            }
            elevation = 9 * density
            contentDescription = "Sound Booster kontrol paneli"
        }
        bubble = icon
        icon.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.rawX; downY = event.rawY
                    startX = bubbleParams.x; startY = bubbleParams.y; dragged = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - downX).toInt()
                    val dy = (event.rawY - downY).toInt()
                    if (kotlin.math.abs(dx) > 5 || kotlin.math.abs(dy) > 5) dragged = true
                    if (dragged) {
                        val bounds = screenBounds()
                        bubbleParams.x = (startX + dx).coerceIn(0, max(0, bounds.first - bubbleParams.width))
                        bubbleParams.y = (startY + dy).coerceIn(0, max(0, bounds.second - bubbleParams.height))
                        wm.updateViewLayout(icon, bubbleParams)
                        closePanel()
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (dragged) savePosition() else togglePanel()
                    true
                }
                else -> true
            }
        }
        try { wm.addView(icon, bubbleParams) } catch (_: Exception) { stopSelf() }
    }


    private fun screenBounds(): Pair<Int, Int> {
        val metrics = resources.displayMetrics
        return Pair(metrics.widthPixels, metrics.heightPixels)
    }

    private fun savePosition() {
        getSharedPreferences("booster", MODE_PRIVATE).edit()
            .putInt("overlay_x", bubbleParams.x).putInt("overlay_y", bubbleParams.y).apply()
    }

    private fun togglePanel() { if (panel == null) showPanel() else closePanel() }

    private fun showPanel() {
        val density = resources.displayMetrics.density
        fun dp(v: Int) = (v * density).toInt()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(15), dp(13), dp(15), dp(13))
            background = GradientDrawable().apply {
                setColor(Color.rgb(17, 21, 30)); cornerRadius = dp(22).toFloat()
                setStroke(dp(1), Color.rgb(43, 53, 64))
            }
            elevation = dp(14).toFloat()
        }
        val head = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        head.addView(TextView(this).apply {
            text = "SOUND BOOSTER"; textSize = 13f; setTextColor(Color.rgb(244, 246, 251)); typeface = android.graphics.Typeface.DEFAULT_BOLD
        }, LinearLayout.LayoutParams(0, dp(34), 1f))
        head.addView(Button(this).apply {
            text = "×"; textSize = 18f; setTextColor(Color.rgb(210, 218, 228)); background = GradientDrawable().apply { setColor(Color.rgb(35, 44, 55)); cornerRadius = dp(11).toFloat() }
            setOnClickListener { closePanel() }
        }, LinearLayout.LayoutParams(dp(38), dp(34)))
        root.addView(head)

        volumeLabel = TextView(this).apply {
            text = "$appVolume%"; textSize = 27f; gravity = Gravity.CENTER
            setTextColor(Color.rgb(164, 240, 107)); typeface = android.graphics.Typeface.DEFAULT_BOLD
            setPadding(0, dp(5), 0, dp(3))
        }
        root.addView(volumeLabel)
        root.addView(TextView(this).apply { text = "Uygulama ses seviyesi"; textSize = 10f; gravity = Gravity.CENTER; setTextColor(Color.rgb(137, 147, 165)) })
        appSeek = SeekBar(this).apply {
            max = 500; progress = appVolume
            progressTintList = android.content.res.ColorStateList.valueOf(Color.rgb(164, 240, 107))
            thumbTintList = android.content.res.ColorStateList.valueOf(Color.rgb(164, 240, 107))
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seek: SeekBar?, value: Int, fromUser: Boolean) {
                    appVolume = value; volumeLabel?.text = "$value%"
                    if (fromUser) {
                        getSharedPreferences("booster", MODE_PRIVATE).edit().putInt("app_volume", value).apply()
                        MainActivity.dispatchToWeb("if(typeof setVolume==='function')setVolume($value)")
                    }
                }
                override fun onStartTrackingTouch(seek: SeekBar?) {}
                override fun onStopTrackingTouch(seek: SeekBar?) {}
            })
        }
        root.addView(appSeek, LinearLayout.LayoutParams(-1, dp(35)))

        root.addView(TextView(this).apply {
            text = "Telefon medya sesi"; textSize = 10f; setTextColor(Color.rgb(137, 147, 165))
            setPadding(0, dp(8), 0, 0)
        })
        val audio = getSystemService(AUDIO_SERVICE) as AudioManager
        val maxStream = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        val sysSeek = SeekBar(this).apply {
            max = 100; progress = if (maxStream == 0) 0 else audio.getStreamVolume(AudioManager.STREAM_MUSIC) * 100 / maxStream
            progressTintList = android.content.res.ColorStateList.valueOf(Color.rgb(164, 240, 107))
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seek: SeekBar?, value: Int, fromUser: Boolean) {
                    if (fromUser) audio.setStreamVolume(AudioManager.STREAM_MUSIC, (maxStream * value / 100f).toInt(), 0)
                }
                override fun onStartTrackingTouch(seek: SeekBar?) {}
                override fun onStopTrackingTouch(seek: SeekBar?) {}
            })
        }
        root.addView(sysSeek, LinearLayout.LayoutParams(-1, dp(35)))

        val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        toggleButton = Button(this).apply {
            text = if (enabled) "Durdur" else "Başlat"; textSize = 11f; setTextColor(Color.rgb(20, 32, 14))
            background = GradientDrawable().apply { setColor(Color.rgb(164, 240, 107)); cornerRadius = dp(12).toFloat() }
            setOnClickListener {
                enabled = !enabled
                toggleButton?.text = if (enabled) "Durdur" else "Başlat"
                getSharedPreferences("booster", MODE_PRIVATE).edit().putBoolean("enabled", enabled).apply()
                MainActivity.dispatchToWeb("if(typeof enabled!=='undefined'){enabled=${enabled};if(typeof refreshPower==='function')refreshPower()}")
            }
        }
        actions.addView(toggleButton, LinearLayout.LayoutParams(0, dp(43), 1f))
        actions.addView(Button(this).apply {
            text = "Kapat"; textSize = 11f; setTextColor(Color.rgb(224, 231, 239))
            background = GradientDrawable().apply { setColor(Color.rgb(39, 48, 60)); cornerRadius = dp(12).toFloat() }
            setOnClickListener { stopSelf() }
        }, LinearLayout.LayoutParams(0, dp(43), 1f))
        root.addView(actions)
        root.addView(Button(this).apply {
            text = "Uygulamayı aç"; textSize = 11f; setTextColor(Color.rgb(164, 240, 107))
            background = GradientDrawable().apply { setColor(Color.rgb(31, 43, 32)); cornerRadius = dp(12).toFloat(); setStroke(dp(1), Color.rgb(66, 91, 57)) }
            setOnClickListener {
                val launch = packageManager.getLaunchIntentForPackage(packageName)
                launch?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                if (launch != null) startActivity(launch)
                closePanel()
            }
        }, LinearLayout.LayoutParams(-1, dp(42)))

        val bounds = screenBounds()
        val panelWidth = dp(248)
        val panelHeight = dp(330)
        val bubbleLeft = bubbleParams.x
        val preferLeft = bubbleLeft + bubbleParams.width + panelWidth > bounds.first
        val x = if (preferLeft) max(0, bubbleLeft - panelWidth - dp(8))
                else min(bounds.first - panelWidth, bubbleLeft + bubbleParams.width + dp(8))
        val y = bubbleParams.y.coerceIn(dp(8), max(dp(8), bounds.second - panelHeight - dp(8)))
        panelParams = baseParams(panelWidth, -2).apply { this.x = x; this.y = y }
        panel = root
        try { wm.addView(root, panelParams) } catch (_: Exception) { panel = null }
    }

    private fun closePanel() {
        panel?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        panel = null; panelParams = null; volumeLabel = null; appSeek = null; toggleButton = null
    }

    private fun runOnUi(block: () -> Unit) { android.os.Handler(mainLooper).post(block) }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(CHANNEL_ID, "Sound Booster yüzen kontrol",
                NotificationManager.IMPORTANCE_LOW).apply {
                description = "Ekran üzerindeki ses kontrolünün çalıştığını gösterir"
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val open = packageManager.getLaunchIntentForPackage(packageName)
        val pending = PendingIntent.getActivity(this, 0, open,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_sound)
            .setContentTitle("Sound Booster etkin")
            .setContentText("Yüzen ses kontrolü çalışıyor")
            .setContentIntent(pending).setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW).build()
    }

    override fun onDestroy() {
        closePanel()
        bubble?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        bubble = null
        if (runningService === this) runningService = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
