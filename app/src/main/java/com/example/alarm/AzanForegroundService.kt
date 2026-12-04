package com.example.alarm

import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import com.example.ManOfFajarApplication
import com.example.R
import com.example.domain.model.AlarmSoundSource
import com.example.ui.alarm.AzanRingingActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class ActiveAlarmState(
    val prayerId: String,
    val label: String,
    val soundSource: String,
    val volumePercent: Int,
    val vibrationEnabled: Boolean,
    val snoozeMinutes: Int,
    val requestCode: Int
)

class AzanForegroundService : Service() {

    private var mediaPlayer: MediaPlayer? = null
    private var vibrator: Vibrator? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var audioFocusRequest: AudioFocusRequest? = null
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        NotificationHelper.createNotificationChannels(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP_ALARM -> {
                stopPlaybackAndSelf()
                return START_NOT_STICKY
            }
            ACTION_SNOOZE_ALARM -> {
                val active = _activeAlarm.value
                if (active != null) {
                    AlarmScheduler(this).scheduleSnooze(
                        prayerId = active.prayerId,
                        label = active.label,
                        soundSource = active.soundSource,
                        volumePercent = active.volumePercent,
                        vibrationEnabled = active.vibrationEnabled,
                        snoozeMinutes = active.snoozeMinutes,
                        requestCode = active.requestCode
                    )
                }
                stopPlaybackAndSelf()
                return START_NOT_STICKY
            }
            ACTION_START_ALARM, null -> {
                val prayerId = intent?.getStringExtra(AlarmScheduler.EXTRA_PRAYER_ID) ?: "fajr"
                val label = intent?.getStringExtra(AlarmScheduler.EXTRA_LABEL) ?: "Fajr"
                val soundSource = intent?.getStringExtra(AlarmScheduler.EXTRA_SOUND_SOURCE)
                    ?: AlarmSoundSource.UPLOADED_ADHAN.name
                val volume = intent?.getIntExtra(AlarmScheduler.EXTRA_VOLUME, 90) ?: 90
                val vibration = intent?.getBooleanExtra(AlarmScheduler.EXTRA_VIBRATION, true) ?: true
                val snooze = intent?.getIntExtra(AlarmScheduler.EXTRA_SNOOZE_MINUTES, 10) ?: 10
                val reqCode = intent?.getIntExtra(AlarmScheduler.EXTRA_REQUEST_CODE, 1001) ?: 1001

                val state = ActiveAlarmState(
                    prayerId = prayerId,
                    label = label,
                    soundSource = soundSource,
                    volumePercent = volume,
                    vibrationEnabled = vibration,
                    snoozeMinutes = snooze,
                    requestCode = reqCode
                )

                // Prevent duplicate concurrent playback
                if (_isRinging.value && mediaPlayer?.isPlaying == true) {
                    return START_NOT_STICKY
                }

                AdhanPreviewPlayer.stopPreview()
                _activeAlarm.value = state
                _isRinging.value = true

                acquireWakeLock()
                startForegroundWithFullScreen(state)
                startAudioPlayback(state)
                if (state.vibrationEnabled) startVibration()

                // Launch full-screen ringing screen
                val ringIntent = Intent(this, AzanRingingActivity::class.java).apply {
                    addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_CLEAR_TOP or
                            Intent.FLAG_ACTIVITY_SINGLE_TOP
                    )
                }
                runCatching { startActivity(ringIntent) }

                // Record in notification history
                serviceScope.launch {
                    val app = applicationContext as? ManOfFajarApplication
                    app?.container?.repository?.logNotification(
                        title = "Azan: ${state.label}",
                        body = "Prayer alarm triggered with uploaded Adhan audio.",
                        category = "AZAN"
                    )
                }
            }
        }
        return START_NOT_STICKY
    }

    private fun startForegroundWithFullScreen(state: ActiveAlarmState) {
        val fullScreenIntent = Intent(this, AzanRingingActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val fullScreenPi = PendingIntent.getActivity(
            this,
            8100,
            fullScreenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopPi = PendingIntent.getService(
            this,
            8101,
            Intent(this, AzanForegroundService::class.java).apply { action = ACTION_STOP_ALARM },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val snoozePi = PendingIntent.getService(
            this,
            8102,
            Intent(this, AzanForegroundService::class.java).apply { action = ACTION_SNOOZE_ALARM },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, NotificationHelper.CHANNEL_AZAN_ALARM)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("MAN OF FAJAR™ — ${state.label} Azan")
            .setContentText("Rise With Faith. Tap to open or stop Adhan.")
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setFullScreenIntent(fullScreenPi, true)
            .setContentIntent(fullScreenPi)
            .addAction(0, getString(R.string.stop_adhan_action), stopPi)
            .addAction(0, "Snooze ${state.snoozeMinutes}m", snoozePi)
            .build()

        startForeground(NotificationHelper.AZAN_NOTIFICATION_ID, notification)
    }

    private fun startAudioPlayback(state: ActiveAlarmState) {
        stopMediaPlayerOnly()
        requestAudioFocus()

        val source = runCatching { AlarmSoundSource.valueOf(state.soundSource) }
            .getOrDefault(AlarmSoundSource.UPLOADED_ADHAN)

        runCatching {
            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                if (source == AlarmSoundSource.UPLOADED_ADHAN) {
                    val afd = resources.openRawResourceFd(R.raw.uploaded_azan)
                    setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                    afd.close()
                } else {
                    val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                        ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                    setDataSource(this@AzanForegroundService, uri)
                }
                val vol = state.volumePercent.coerceIn(0, 100) / 100f
                setVolume(vol, vol)
                isLooping = false
                setOnCompletionListener {
                    stopPlaybackAndSelf()
                }
                prepare()
                start()
            }
            mediaPlayer = player
        }.onFailure {
            stopPlaybackAndSelf()
        }
    }

    private fun requestAudioFocus() {
        val audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .build()
            audioFocusRequest = req
            audioManager.requestAudioFocus(req)
        }
    }

    private fun startVibration() {
        val pattern = longArrayOf(0, 600, 800, 600, 1200)
        vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
            vm.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator?.vibrate(VibrationEffect.createWaveform(pattern, 0))
        } else {
            @Suppress("DEPRECATION")
            vibrator?.vibrate(pattern, 0)
        }
    }

    private fun acquireWakeLock() {
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "ManOfFajar:AzanWakeLock").apply {
            acquire(5 * 60 * 1000L)
        }
    }

    private fun stopMediaPlayerOnly() {
        runCatching {
            mediaPlayer?.let {
                if (it.isPlaying) it.stop()
                it.release()
            }
        }
        mediaPlayer = null
    }

    private fun stopPlaybackAndSelf() {
        stopMediaPlayerOnly()
        runCatching { vibrator?.cancel() }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            audioFocusRequest?.let {
                val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
                am.abandonAudioFocusRequest(it)
            }
        }
        runCatching {
            if (wakeLock?.isHeld == true) wakeLock?.release()
        }
        _isRinging.value = false
        _activeAlarm.value = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        stopMediaPlayerOnly()
        runCatching { vibrator?.cancel() }
        runCatching {
            if (wakeLock?.isHeld == true) wakeLock?.release()
        }
        _isRinging.value = false
        _activeAlarm.value = null
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START_ALARM = "com.example.alarm.ACTION_START_ALARM"
        const val ACTION_STOP_ALARM = "com.example.alarm.ACTION_STOP_ALARM"
        const val ACTION_SNOOZE_ALARM = "com.example.alarm.ACTION_SNOOZE_ALARM"

        private val _isRinging = MutableStateFlow(false)
        val isRinging: StateFlow<Boolean> = _isRinging.asStateFlow()

        private val _activeAlarm = MutableStateFlow<ActiveAlarmState?>(null)
        val activeAlarm: StateFlow<ActiveAlarmState?> = _activeAlarm.asStateFlow()

        fun stopAlarm(context: Context) {
            val intent = Intent(context, AzanForegroundService::class.java).apply {
                action = ACTION_STOP_ALARM
            }
            context.startService(intent)
        }

        fun snoozeAlarm(context: Context) {
            val intent = Intent(context, AzanForegroundService::class.java).apply {
                action = ACTION_SNOOZE_ALARM
            }
            context.startService(intent)
        }
    }
}
