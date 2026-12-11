package com.liquidglass.controlcenter.services

import android.app.Notification
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.LruCache
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class GlassNotification(
    val key: String,
    val packageName: String,
    val appName: String,
    val appIcon: Bitmap?,
    val title: String,
    val text: String,
    val postTime: Long,
    val isOngoing: Boolean,
    val contentIntent: PendingIntent?
)

data class MediaPlaybackInfo(
    val title: String = "Not Playing",
    val artist: String = "Tap to open music",
    val isPlaying: Boolean = false,
    val albumArt: Bitmap? = null,
    val hasActiveSession: Boolean = false
)

class GlassNotificationListener : NotificationListenerService() {

    private var mediaSessionManager: MediaSessionManager? = null
    private var activeController: MediaController? = null
    private val listenerScope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    private var refreshJob: Job? = null

    private val iconCache = object : LruCache<String, Bitmap>(40) {}
    private val labelCache = object : LruCache<String, String>(60) {}

    private val controllerCallback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) {
            publishMediaState(activeController)
        }

        override fun onMetadataChanged(metadata: MediaMetadata?) {
            publishMediaState(activeController)
        }
    }

    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
        attachTopController(controllers)
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        instance = this
        _isConnected.value = true
        scheduleRefresh(immediate = true)
        setupMediaSessionListener()
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        _isConnected.value = false
        listenerScope.cancel()
        try {
            activeController?.unregisterCallback(controllerCallback)
            mediaSessionManager?.removeOnActiveSessionsChangedListener(sessionsListener)
        } catch (_: Exception) {
        }
        if (instance === this) {
            instance = null
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        scheduleRefresh(immediate = false)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        scheduleRefresh(immediate = false)
    }

    private fun scheduleRefresh(immediate: Boolean) {
        refreshJob?.cancel()
        refreshJob = listenerScope.launch {
            if (!immediate) delay(60L)
            refreshNotificationsInternal()
        }
    }

    private fun setupMediaSessionListener() {
        try {
            val manager = getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
            mediaSessionManager = manager
            val component = ComponentName(this, GlassNotificationListener::class.java)
            manager.addOnActiveSessionsChangedListener(sessionsListener, component)
            attachTopController(manager.getActiveSessions(component))
        } catch (_: SecurityException) {
            _mediaInfo.value = MediaPlaybackInfo()
        }
    }

    private fun attachTopController(controllers: List<MediaController>?) {
        activeController?.unregisterCallback(controllerCallback)
        val top = controllers?.firstOrNull { controller ->
            val state = controller.playbackState?.state
            state == PlaybackState.STATE_PLAYING ||
                state == PlaybackState.STATE_PAUSED ||
                controller.metadata != null
        } ?: controllers?.firstOrNull()

        activeController = top
        top?.registerCallback(controllerCallback)
        publishMediaState(top)
    }

    private fun publishMediaState(controller: MediaController?) {
        if (controller == null) {
            _mediaInfo.value = MediaPlaybackInfo()
            return
        }
        val meta = controller.metadata
        val state = controller.playbackState?.state
        val title = meta?.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: meta?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
            ?: "Unknown Track"
        val artist = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: meta?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: ""
        val art = meta?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_ART)
        _mediaInfo.value = MediaPlaybackInfo(
            title = title,
            artist = artist.ifBlank { controller.packageName },
            isPlaying = state == PlaybackState.STATE_PLAYING,
            albumArt = art,
            hasActiveSession = true
        )
    }

    private fun refreshNotificationsInternal() {
        val current = try {
            activeNotifications ?: emptyArray()
        } catch (_: Exception) {
            emptyArray()
        }
        val pm = packageManager
        val list = current
            .asSequence()
            .filter { sbn ->
                val flags = sbn.notification.flags
                val isGroupSummary = (flags and Notification.FLAG_GROUP_SUMMARY) != 0
                !isGroupSummary && sbn.packageName != packageName
            }
            .sortedByDescending { it.postTime }
            .mapNotNull { sbn ->
                val extras = sbn.notification.extras
                val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
                val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
                    ?: extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty()
                if (title.isBlank() && text.isBlank()) return@mapNotNull null

                val pkg = sbn.packageName
                val appLabel = labelCache.get(pkg) ?: try {
                    val info = pm.getApplicationInfo(pkg, 0)
                    pm.getApplicationLabel(info).toString().also { labelCache.put(pkg, it) }
                } catch (_: PackageManager.NameNotFoundException) {
                    pkg
                }

                val iconBitmap = iconCache.get(pkg) ?: try {
                    drawableToBitmap(pm.getApplicationIcon(pkg)).also { iconCache.put(pkg, it) }
                } catch (_: Exception) {
                    null
                }

                GlassNotification(
                    key = sbn.key,
                    packageName = pkg,
                    appName = appLabel,
                    appIcon = iconBitmap,
                    title = title.ifBlank { appLabel },
                    text = text,
                    postTime = sbn.postTime,
                    isOngoing = sbn.isOngoing,
                    contentIntent = sbn.notification.contentIntent
                )
            }
            .toList()
        _notifications.value = list
    }

    private fun drawableToBitmap(drawable: Drawable): Bitmap {
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            return drawable.bitmap
        }
        val width = drawable.intrinsicWidth.coerceIn(48, 96)
        val height = drawable.intrinsicHeight.coerceIn(48, 96)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bitmap
    }

    companion object {
        @Volatile
        private var instance: GlassNotificationListener? = null

        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        private val _notifications = MutableStateFlow<List<GlassNotification>>(emptyList())
        val notifications: StateFlow<List<GlassNotification>> = _notifications.asStateFlow()

        private val _mediaInfo = MutableStateFlow(MediaPlaybackInfo())
        val mediaInfo: StateFlow<MediaPlaybackInfo> = _mediaInfo.asStateFlow()

        fun dismissNotification(key: String) {
            try {
                instance?.cancelNotification(key)
            } catch (_: Exception) {
            }
        }

        fun clearAllDismissible() {
            val listener = instance ?: return
            _notifications.value.filter { !it.isOngoing }.forEach { notif ->
                try {
                    listener.cancelNotification(notif.key)
                } catch (_: Exception) {
                }
            }
        }

        fun togglePlayPause() {
            val controller = instance?.activeController ?: return
            val state = controller.playbackState?.state
            if (state == PlaybackState.STATE_PLAYING) {
                controller.transportControls.pause()
            } else {
                controller.transportControls.play()
            }
        }

        fun skipNext() {
            instance?.activeController?.transportControls?.skipToNext()
        }

        fun skipPrevious() {
            instance?.activeController?.transportControls?.skipToPrevious()
        }

        fun openMediaApp() {
            try {
                instance?.activeController?.sessionActivity?.send()
            } catch (_: Exception) {
            }
        }
    }
}
