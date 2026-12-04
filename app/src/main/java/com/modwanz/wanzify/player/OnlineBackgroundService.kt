package com.modwanz.wanzify.player

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.os.IBinder
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import androidx.core.app.NotificationCompat
import androidx.media.app.NotificationCompat.MediaStyle
import com.bumptech.glide.Glide
import com.modwanz.wanzify.R
import com.modwanz.wanzify.ui.main.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Rich MediaSession foreground service for YouTube & online background playback.
 * Renders the modern Android MediaStyle lockscreen & notification card with:
 * - Dynamic background color extracted from album artwork
 * - Rounded album cover thumbnail & app badge
 * - Previous / Play-Pause / Next icons
 * - Interactive real-time seekbar with timestamps & Android audio output switcher
 */
class OnlineBackgroundService : Service() {

    private lateinit var mediaSession: MediaSessionCompat
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var currentTitle: String = "WANZIFY"
    private var currentArtist: String = ""
    private var currentArtworkUrl: String = ""
    private var currentArtworkBitmap: Bitmap? = null
    private var currentDurationMs: Long = 0L
    private var currentPositionMs: Long = 0L
    private var currentIsPlaying: Boolean = true
    private var foregroundStarted: Boolean = false

    override fun onCreate() {
        super.onCreate()
        ensureChannel()

        mediaSession = MediaSessionCompat(this, "WanzifyOnlineMediaSession").apply {
            setCallback(object : MediaSessionCompat.Callback() {
                override fun onPlay() = dispatchControl(ACTION_PLAY_PAUSE)
                override fun onPause() = dispatchControl(ACTION_PLAY_PAUSE)
                override fun onSkipToPrevious() = dispatchControl(ACTION_PREV)
                override fun onSkipToNext() = dispatchControl(ACTION_NEXT)
                override fun onSeekTo(pos: Long) {
                    currentPositionMs = pos
                    updatePlaybackState()
                    sendBroadcast(Intent(BROADCAST_CONTROL).apply {
                        setPackage(packageName)
                        putExtra(EXTRA_CONTROL_ACTION, ACTION_SEEK)
                        putExtra(EXTRA_SEEK_POS_MS, pos)
                    })
                }
                override fun onStop() {
                    stopSelfSafely()
                }
            })
            isActive = true
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopSelfSafely()
                return START_NOT_STICKY
            }
            ACTION_PREV, ACTION_PLAY_PAUSE, ACTION_NEXT -> {
                dispatchControl(intent.action!!)
                return START_STICKY
            }
            ACTION_SYNC_PROGRESS -> {
                val pos = intent.getLongExtra(EXTRA_POSITION_MS, currentPositionMs)
                val dur = intent.getLongExtra(EXTRA_DURATION_MS, currentDurationMs)
                val playing = intent.getBooleanExtra(EXTRA_IS_PLAYING, currentIsPlaying)
                currentPositionMs = pos
                currentIsPlaying = playing
                if (dur > 0L && dur != currentDurationMs) {
                    currentDurationMs = dur
                    updateSessionMetadata()
                }
                updatePlaybackState()
                return START_STICKY
            }
        }

        val title = intent?.getStringExtra(EXTRA_TITLE) ?: currentTitle
        val artist = intent?.getStringExtra(EXTRA_ARTIST) ?: currentArtist
        val artworkUrl = intent?.getStringExtra(EXTRA_ARTWORK_URL) ?: currentArtworkUrl
        val durationMs = intent?.getLongExtra(EXTRA_DURATION_MS, currentDurationMs) ?: currentDurationMs
        val positionMs = intent?.getLongExtra(EXTRA_POSITION_MS, currentPositionMs) ?: currentPositionMs
        val isPlaying = intent?.getBooleanExtra(EXTRA_IS_PLAYING, true) ?: true

        val artworkChanged = artworkUrl.isNotBlank() && artworkUrl != currentArtworkUrl
        currentTitle = title
        currentArtist = artist
        currentDurationMs = durationMs
        currentPositionMs = positionMs
        currentIsPlaying = isPlaying

        if (artworkChanged) {
            currentArtworkUrl = artworkUrl
            loadArtworkAsync(artworkUrl)
        }

        updateSessionMetadata()
        updatePlaybackState()
        postOrStartForeground()

        return START_STICKY
    }

    private fun loadArtworkAsync(url: String) {
        serviceScope.launch {
            val bmp = runCatching {
                Glide.with(applicationContext)
                    .asBitmap()
                    .load(url)
                    .submit(512, 512)
                    .get()
            }.getOrNull()

            if (bmp != null && url == currentArtworkUrl) {
                currentArtworkBitmap = bmp
                updateSessionMetadata()
                postOrStartForeground()
            }
        }
    }

    private fun updateSessionMetadata() {
        val builder = MediaMetadataCompat.Builder()
            .putString(MediaMetadataCompat.METADATA_KEY_TITLE, currentTitle)
            .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, currentArtist)
            .putLong(MediaMetadataCompat.METADATA_KEY_DURATION, currentDurationMs.coerceAtLeast(0L))

        val bmp = currentArtworkBitmap
        if (bmp != null) {
            builder.putBitmap(MediaMetadataCompat.METADATA_KEY_ALBUM_ART, bmp)
            builder.putBitmap(MediaMetadataCompat.METADATA_KEY_DISPLAY_ICON, bmp)
        }
        mediaSession.setMetadata(builder.build())
    }

    private fun updatePlaybackState() {
        val state = if (currentIsPlaying) {
            PlaybackStateCompat.STATE_PLAYING
        } else {
            PlaybackStateCompat.STATE_PAUSED
        }
        val speed = if (currentIsPlaying) 1.0f else 0.0f
        val actions = PlaybackStateCompat.ACTION_PLAY or
            PlaybackStateCompat.ACTION_PAUSE or
            PlaybackStateCompat.ACTION_PLAY_PAUSE or
            PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS or
            PlaybackStateCompat.ACTION_SKIP_TO_NEXT or
            PlaybackStateCompat.ACTION_SEEK_TO or
            PlaybackStateCompat.ACTION_STOP

        mediaSession.setPlaybackState(
            PlaybackStateCompat.Builder()
                .setActions(actions)
                .setState(state, currentPositionMs.coerceAtLeast(0L), speed)
                .build()
        )
    }

    private fun postOrStartForeground() {
        val notification = buildNotification()
        if (!foregroundStarted) {
            foregroundStarted = true
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } else {
            val manager = getSystemService(NotificationManager::class.java)
            manager?.notify(NOTIFICATION_ID, notification)
        }
    }

    private fun dispatchControl(action: String) {
        sendBroadcast(Intent(BROADCAST_CONTROL).apply {
            setPackage(packageName)
            putExtra(EXTRA_CONTROL_ACTION, action)
        })
    }

    private fun stopSelfSafely() {
        foregroundStarted = false
        runCatching { mediaSession.isActive = false }
        runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
        stopSelf()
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

    private fun buildNotification(): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val playPauseIcon = if (currentIsPlaying) R.drawable.ic_pause else R.drawable.ic_play
        val playPauseLabel = if (currentIsPlaying) "Pause" else "Play"

        val mediaStyle = MediaStyle()
            .setMediaSession(mediaSession.sessionToken)
            .setShowActionsInCompactView(0, 1, 2)

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_music_note)
            .setContentTitle(currentTitle)
            .setContentText(currentArtist)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(currentIsPlaying)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setContentIntent(openIntent)
            .setStyle(mediaStyle)
            .addAction(R.drawable.ic_skip_previous, "Previous", serviceActionIntent(ACTION_PREV, 10))
            .addAction(playPauseIcon, playPauseLabel, serviceActionIntent(ACTION_PLAY_PAUSE, 11))
            .addAction(R.drawable.ic_skip_next, "Next", serviceActionIntent(ACTION_NEXT, 12))

        val bmp = currentArtworkBitmap
        if (bmp != null) {
            builder.setLargeIcon(bmp)
        } else {
            runCatching {
                BitmapFactory.decodeResource(resources, R.mipmap.ic_launcher)
            }.getOrNull()?.let { builder.setLargeIcon(it) }
        }

        return builder.build()
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)
            val channel = NotificationChannel(
                CHANNEL_ID,
                "WANZIFY Media Playback",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Media playback controls and progress on lock screen"
                setShowBadge(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            manager?.createNotificationChannel(channel)
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        runCatching {
            mediaSession.isActive = false
            mediaSession.release()
        }
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "wanzify_online_bg_channel"
        private const val NOTIFICATION_ID = 2042
        const val BROADCAST_CONTROL = "com.modwanz.wanzify.ONLINE_MEDIA_CONTROL"
        const val EXTRA_CONTROL_ACTION = "extra_control_action"
        const val EXTRA_SEEK_POS_MS = "extra_seek_pos_ms"
        const val ACTION_PREV = "com.modwanz.wanzify.ACTION_ONLINE_PREV"
        const val ACTION_PLAY_PAUSE = "com.modwanz.wanzify.ACTION_ONLINE_PLAY_PAUSE"
        const val ACTION_NEXT = "com.modwanz.wanzify.ACTION_ONLINE_NEXT"
        const val ACTION_SEEK = "com.modwanz.wanzify.ACTION_ONLINE_SEEK"
        const val ACTION_STOP = "com.modwanz.wanzify.ACTION_STOP_ONLINE_BG"
        private const val ACTION_SYNC_PROGRESS = "com.modwanz.wanzify.ACTION_SYNC_PROGRESS"
        private const val EXTRA_TITLE = "extra_title"
        private const val EXTRA_ARTIST = "extra_artist"
        private const val EXTRA_ARTWORK_URL = "extra_artwork_url"
        private const val EXTRA_DURATION_MS = "extra_duration_ms"
        private const val EXTRA_POSITION_MS = "extra_position_ms"
        private const val EXTRA_IS_PLAYING = "extra_is_playing"

        fun start(
            context: Context,
            title: String,
            artist: String,
            isPlaying: Boolean = true,
            artworkUrl: String = "",
            durationMs: Long = 0L,
            positionMs: Long = 0L
        ) {
            val intent = Intent(context, OnlineBackgroundService::class.java).apply {
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_ARTIST, artist)
                putExtra(EXTRA_IS_PLAYING, isPlaying)
                putExtra(EXTRA_ARTWORK_URL, artworkUrl)
                putExtra(EXTRA_DURATION_MS, durationMs)
                putExtra(EXTRA_POSITION_MS, positionMs)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun syncProgress(
            context: Context,
            positionMs: Long,
            durationMs: Long,
            isPlaying: Boolean
        ) {
            runCatching {
                val intent = Intent(context, OnlineBackgroundService::class.java).apply {
                    action = ACTION_SYNC_PROGRESS
                    putExtra(EXTRA_POSITION_MS, positionMs)
                    putExtra(EXTRA_DURATION_MS, durationMs)
                    putExtra(EXTRA_IS_PLAYING, isPlaying)
                }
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
