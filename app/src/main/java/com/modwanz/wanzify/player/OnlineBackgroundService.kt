package com.modwanz.wanzify.player

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.modwanz.wanzify.R
import com.modwanz.wanzify.ui.main.MainActivity

/**
 * Foreground service that keeps WANZIFY alive in the background with Previous / Play-Pause / Next
 * notification controls while streaming YouTube music or running in Picture-in-Picture mode.
 */
class OnlineBackgroundService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_PREV, ACTION_PLAY_PAUSE, ACTION_NEXT -> {
                sendBroadcast(Intent(BROADCAST_CONTROL).apply {
                    setPackage(packageName)
                    putExtra(EXTRA_CONTROL_ACTION, intent.action)
                })
                return START_STICKY
            }
        }

        val title = intent?.getStringExtra(EXTRA_TITLE) ?: "WANZIFY Online Player"
        val artist = intent?.getStringExtra(EXTRA_ARTIST) ?: "Playing in background"
        val isPlaying = intent?.getBooleanExtra(EXTRA_IS_PLAYING, true) ?: true

        ensureChannel()
        val notification = buildNotification(title, artist, isPlaying)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        return START_STICKY
    }

    private fun serviceActionIntent(action: String, reqCode: Int): PendingIntent {
        val intent = Intent(this, OnlineBackgroundService::class.java).apply {
            this.action = action
        }
        return PendingIntent.getService(
            this,
            reqCode,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }

    private fun buildNotification(title: String, artist: String, isPlaying: Boolean): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val playPauseIcon = if (isPlaying) R.drawable.ic_pause else R.drawable.ic_play
        val playPauseLabel = if (isPlaying) "Pause" else "Play"

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_music_note)
            .setContentTitle(title)
            .setContentText(artist)
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(openIntent)
            .addAction(R.drawable.ic_skip_previous, "Previous", serviceActionIntent(ACTION_PREV, 10))
            .addAction(playPauseIcon, playPauseLabel, serviceActionIntent(ACTION_PLAY_PAUSE, 11))
            .addAction(R.drawable.ic_skip_next, "Next", serviceActionIntent(ACTION_NEXT, 12))
            .addAction(R.drawable.ic_close, "Stop", serviceActionIntent(ACTION_STOP, 13))
            .build()
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)
            val channel = NotificationChannel(
                CHANNEL_ID,
                "WANZIFY Background Stream",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Keeps YouTube & online music active in background"
                setShowBadge(false)
            }
            manager?.createNotificationChannel(channel)
        }
    }

    companion object {
        private const val CHANNEL_ID = "wanzify_online_bg_channel"
        private const val NOTIFICATION_ID = 2042
        const val BROADCAST_CONTROL = "com.modwanz.wanzify.ONLINE_MEDIA_CONTROL"
        const val EXTRA_CONTROL_ACTION = "extra_control_action"
        const val ACTION_PREV = "com.modwanz.wanzify.ACTION_ONLINE_PREV"
        const val ACTION_PLAY_PAUSE = "com.modwanz.wanzify.ACTION_ONLINE_PLAY_PAUSE"
        const val ACTION_NEXT = "com.modwanz.wanzify.ACTION_ONLINE_NEXT"
        const val ACTION_STOP = "com.modwanz.wanzify.ACTION_STOP_ONLINE_BG"
        private const val EXTRA_TITLE = "extra_title"
        private const val EXTRA_ARTIST = "extra_artist"
        private const val EXTRA_IS_PLAYING = "extra_is_playing"

        fun start(context: Context, title: String, artist: String, isPlaying: Boolean = true) {
            val intent = Intent(context, OnlineBackgroundService::class.java).apply {
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_ARTIST, artist)
                putExtra(EXTRA_IS_PLAYING, isPlaying)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            runCatching {
                val intent = Intent(context, OnlineBackgroundService::class.java).apply {
                    action = ACTION_STOP
                }
                context.startService(intent)
            }
        }
    }
}
