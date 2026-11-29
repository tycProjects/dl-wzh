package com.anzas.vibramusic

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.net.Uri
import android.os.Binder
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.media.app.NotificationCompat.MediaStyle
import androidx.media.session.MediaButtonReceiver
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.roundToInt

/**
 * Owns local playback independently from Flutter's Activity lifecycle.
 * The native Activity sends commands and reads state.
 */
class MediaPlaybackService : Service() {
    data class PlaybackItem(
        val id: String,
        val uri: String,
        val title: String,
        val artist: String,
        val album: String,
        val durationMs: Int,
        val artworkPath: String = "",
    ) {
        fun toJson(): JSONObject = JSONObject().apply {
            put("id", id)
            put("uri", uri)
            put("title", title)
            put("artist", artist)
            put("album", album)
            put("durationMs", durationMs)
            put("artworkPath", artworkPath)
        }

        fun toMap(): Map<String, Any> = mapOf(
            "id" to id,
            "uri" to uri,
            "title" to title,
            "artist" to artist,
            "album" to album,
            "durationMs" to durationMs,
            "artworkPath" to artworkPath,
        )

        companion object {
            fun fromJson(json: JSONObject): PlaybackItem = PlaybackItem(
                id = json.optString("id"),
                uri = json.optString("uri"),
                title = json.optString("title", "Local audio"),
                artist = json.optString("artist", "On this device"),
                album = json.optString("album"),
                durationMs = json.optInt("durationMs", 0),
                artworkPath = json.optString("artworkPath"),
            )
        }
    }

    inner class LocalBinder : Binder() {
        fun service(): MediaPlaybackService = this@MediaPlaybackService
    }

    private val binder = LocalBinder()
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var audioManager: AudioManager
    private lateinit var mediaSession: MediaSessionCompat
    private val prefs by lazy { getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) }

    private var currentPlayer: MediaPlayer? = null
    private var nextPlayer: MediaPlayer? = null
    private var nextPrepared = false
    private var transitioning = false
    private var crossfadeUiPromoted = false
    private var crossfadeGeneration = 0
    private var queue: MutableList<PlaybackItem> = mutableListOf()
    private var currentIndex = -1
    private var desiredStartPositionMs = 0
    private var playWhenPrepared = false
    private var resumeAfterFocusGain = false

    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var eqEnabled = false
    private var eqPreset = -1
    private var bassStrength = 0
    private var crossfadeMs = 0

    private var focusRequest: AudioFocusRequest? = null
    @Volatile private var currentArtwork: Bitmap? = null
    @Volatile private var artworkTrackId: String? = null

    private val noisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) pausePlayback("becoming_noisy")
        }
    }

    private val progressRunnable = object : Runnable {
        override fun run() {
            try {
                val player = currentPlayer
                if (player != null) {
                    broadcastState("progress")
                    if (player.isPlaying && crossfadeMs > 0 && !transitioning && nextPrepared && hasNext()) {
                        val remaining = player.duration - player.currentPosition
                        if (remaining in 1..crossfadeMs) startCrossfade()
                    }
                }
            } catch (_: Exception) {}
            handler.postDelayed(this, 750L)
        }
    }

    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        when (change) {
            AudioManager.AUDIOFOCUS_LOSS -> {
                resumeAfterFocusGain = false
                pausePlayback("audio_focus_loss")
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                resumeAfterFocusGain = currentPlayer?.isPlaying == true
                pausePlayback("audio_focus_transient")
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                try { currentPlayer?.setVolume(0.20f, 0.20f) } catch (_: Exception) {}
                try { nextPlayer?.setVolume(0.20f, 0.20f) } catch (_: Exception) {}
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                try { currentPlayer?.setVolume(1f, 1f) } catch (_: Exception) {}
                if (!transitioning) try { nextPlayer?.setVolume(0f, 0f) } catch (_: Exception) {}
                if (resumeAfterFocusGain) {
                    resumeAfterFocusGain = false
                    resumePlayback()
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        eqEnabled = prefs.getBoolean(KEY_EQ_ENABLED, false)
        eqPreset = prefs.getInt(KEY_EQ_PRESET, -1)
        bassStrength = prefs.getInt(KEY_BASS, 0).coerceIn(0, 1000)
        crossfadeMs = prefs.getInt(KEY_CROSSFADE, 0).coerceIn(0, 10000)
        createNotificationChannel()
        createMediaSession()
        androidx.core.content.ContextCompat.registerReceiver(this, noisyReceiver, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY), androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED)
        handler.post(progressRunnable)
    }

    override fun onBind(intent: Intent?): IBinder = binder

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PLAY_ITEM -> handlePlayIntent(intent)
            ACTION_PAUSE -> pausePlayback("command")
            ACTION_RESUME, ACTION_TOGGLE -> {
                if (intent.action == ACTION_TOGGLE && currentPlayer?.isPlaying == true) pausePlayback("toggle")
                else resumePlayback()
            }
            ACTION_SEEK -> seekTo(intent.getIntExtra(EXTRA_POSITION_MS, 0))
            ACTION_NEXT -> skipNext()
            ACTION_PREVIOUS -> skipPrevious()
            ACTION_STOP -> stopPlayback(true)
            ACTION_SET_EQ_ENABLED -> setEqualizerEnabled(intent.getBooleanExtra(EXTRA_ENABLED, false))
            ACTION_SET_EQ_BAND -> setEqualizerBand(
                intent.getIntExtra(EXTRA_BAND, -1),
                intent.getIntExtra(EXTRA_LEVEL, 0),
            )
            ACTION_USE_EQ_PRESET -> useEqualizerPreset(intent.getIntExtra(EXTRA_PRESET, -1))
            ACTION_SET_BASS -> setBass(intent.getIntExtra(EXTRA_STRENGTH, 0))
            ACTION_SET_CROSSFADE -> setCrossfade(intent.getIntExtra(EXTRA_CROSSFADE_MS, 0))
            ACTION_REQUEST_STATE -> broadcastState("requested")
            Intent.ACTION_MEDIA_BUTTON -> MediaButtonReceiver.handleIntent(mediaSession, intent)
        }
        val receivedAction = intent?.action
        if (currentPlayer == null && receivedAction != null && receivedAction in setOf(
                ACTION_SET_EQ_ENABLED,
                ACTION_SET_EQ_BAND,
                ACTION_USE_EQ_PRESET,
                ACTION_SET_BASS,
                ACTION_SET_CROSSFADE,
                ACTION_REQUEST_STATE,
            )) {
            handler.postDelayed({ if (currentPlayer == null) stopSelf() }, 250L)
        }
        return START_NOT_STICKY
    }

    private fun handlePlayIntent(intent: Intent) {
        val rawQueue = intent.getStringExtra(EXTRA_QUEUE_JSON).orEmpty()
        val parsed = parseQueue(rawQueue)
        if (parsed.isNotEmpty()) queue = parsed.toMutableList()
        currentIndex = intent.getIntExtra(EXTRA_INDEX, currentIndex).coerceIn(0, (queue.size - 1).coerceAtLeast(0))
        desiredStartPositionMs = intent.getIntExtra(EXTRA_POSITION_MS, 0).coerceAtLeast(0)
        playWhenPrepared = true
        if (queue.isEmpty()) {
            val uri = intent.getStringExtra(EXTRA_URI).orEmpty()
            if (uri.isNotBlank()) {
                queue.add(
                    PlaybackItem(
                        id = intent.getStringExtra(EXTRA_ID).orEmpty(),
                        uri = uri,
                        title = intent.getStringExtra(EXTRA_TITLE).orEmpty().ifBlank { "Local audio" },
                        artist = intent.getStringExtra(EXTRA_ARTIST).orEmpty().ifBlank { "On this device" },
                        album = intent.getStringExtra(EXTRA_ALBUM).orEmpty(),
                        durationMs = intent.getIntExtra(EXTRA_DURATION_MS, 0),
                        artworkPath = intent.getStringExtra(EXTRA_ARTWORK_PATH).orEmpty(),
                    ),
                )
                currentIndex = 0
            }
        }
        if (queue.isEmpty() || currentIndex !in queue.indices) return
        lastSnapshot = snapshotMap(false, desiredStartPositionMs, queue[currentIndex].durationMs)
        ensureForeground()
        prepareIndex(currentIndex, desiredStartPositionMs, autoPlay = true)
    }

    private fun prepareIndex(index: Int, positionMs: Int = 0, autoPlay: Boolean = true) {
        if (index !in queue.indices) {
            stopPlayback(false)
            return
        }
        transitioning = false
        crossfadeUiPromoted = false
        crossfadeGeneration += 1
        releasePlayers()
        currentIndex = index
        desiredStartPositionMs = positionMs.coerceAtLeast(0)
        playWhenPrepared = autoPlay
        val item = queue[index]
        currentArtwork = null
        artworkTrackId = item.id
        loadArtworkAsync(item)
        val player = createPlayer(item)
        currentPlayer = player
        ensureForeground()
        player.setOnPreparedListener { prepared ->
            try {
                if (desiredStartPositionMs > 0) prepared.seekTo(desiredStartPositionMs.coerceAtMost(prepared.duration.coerceAtLeast(0)))
                attachAudioEffects(prepared)
                prepareNextPlayer()
                if (playWhenPrepared && requestAudioFocus()) prepared.start()
                updateMediaSession()
                ensureForeground()
                broadcastState("prepared")
            } catch (e: Exception) {
                broadcastError("LOCAL_PLAY", e.message ?: "Gagal memulai audio lokal")
            }
        }
        player.prepareAsync()
    }

    private fun createPlayer(item: PlaybackItem): MediaPlayer {
        return MediaPlayer().apply {
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build(),
            )
            try { setWakeMode(this@MediaPlaybackService, PowerManager.PARTIAL_WAKE_LOCK) } catch (_: Exception) {}
            setDataSource(this@MediaPlaybackService, Uri.parse(item.uri))
            setOnCompletionListener { completed ->
                if (completed === currentPlayer && !transitioning) onCurrentCompleted()
            }
            setOnErrorListener { _, what, extra ->
                broadcastError("MEDIA_PLAYER", "MediaPlayer error $what/$extra")
                true
            }
        }
    }

    private fun prepareNextPlayer() {
        releaseNextPlayer()
        if (!hasNext()) return
        nextPrepared = false
        val next = createPlayer(queue[currentIndex + 1])
        nextPlayer = next
        next.setOnPreparedListener { prepared ->
            nextPrepared = true
            if (crossfadeMs <= 0) {
                try { currentPlayer?.setNextMediaPlayer(prepared) } catch (_: Exception) {}
            }
        }
        try { next.prepareAsync() } catch (_: Exception) { releaseNextPlayer() }
    }

    private fun onCurrentCompleted() {
        if (!hasNext()) {
            playingFinished()
            return
        }
        if (crossfadeMs <= 0 && nextPrepared && nextPlayer != null) {
            val old = currentPlayer
            currentPlayer = nextPlayer
            nextPlayer = null
            nextPrepared = false
            currentIndex += 1
            try { old?.release() } catch (_: Exception) {}
            attachAudioEffects(currentPlayer)
            prepareNextPlayer()
            updateMediaSession()
            ensureForeground()
            broadcastState("track_changed")
            return
        }
        prepareIndex(currentIndex + 1, 0, autoPlay = true)
    }

    private fun startCrossfade() {
        val outgoing = currentPlayer ?: return
        val incoming = nextPlayer ?: return
        if (!nextPrepared || transitioning || !hasNext()) return
        transitioning = true
        crossfadeUiPromoted = false
        crossfadeGeneration += 1
        val generation = crossfadeGeneration
        // Keep nextPlayer referenced during the overlap. This lets pause/stop/skip
        // control and release both players safely while a crossfade is in progress.
        try {
            incoming.setVolume(0f, 0f)
            if (!incoming.isPlaying) incoming.start()
        } catch (_: Exception) {
            transitioning = false
            return
        }
        val duration = crossfadeMs.coerceAtLeast(400)
        val steps = 20
        val stepDelay = (duration / steps).coerceAtLeast(20)
        for (step in 1..steps) {
            handler.postDelayed({
                if (!transitioning || generation != crossfadeGeneration) return@postDelayed
                val ratio = step.toFloat() / steps.toFloat()
                try { outgoing.setVolume(1f - ratio, 1f - ratio) } catch (_: Exception) {}
                try { incoming.setVolume(ratio, ratio) } catch (_: Exception) {}
                // Promote the incoming song in Flutter/lyrics once it is clearly
                // audible. Previously track_changed was sent only after the whole
                // crossfade finished, so a 10s crossfade could leave UI/lyrics
                // showing the previous song for nearly 10 seconds.
                if (!crossfadeUiPromoted && step >= 5) {
                    crossfadeUiPromoted = true
                    broadcastState("track_changed")
                }
                if (step == steps) {
                    try { outgoing.stop() } catch (_: Exception) {}
                    try { outgoing.release() } catch (_: Exception) {}
                    currentPlayer = incoming
                    nextPlayer = null
                    nextPrepared = false
                    currentIndex += 1
                    transitioning = false
                    crossfadeUiPromoted = false
                    attachAudioEffects(incoming)
                    prepareNextPlayer()
                    updateMediaSession()
                    ensureForeground()
                    broadcastState("track_changed")
                }
            }, stepDelay.toLong() * step)
        }
    }

    private fun playingFinished() {
        playWhenPrepared = false
        updateMediaSession()
        broadcastState("completed")
        ensureForeground()
    }

    private fun pausePlayback(reason: String) {
        val wasTransitioning = transitioning
        transitioning = false
        crossfadeUiPromoted = false
        crossfadeGeneration += 1
        try { currentPlayer?.takeIf { it.isPlaying }?.pause() } catch (_: Exception) {}
        try { nextPlayer?.takeIf { it.isPlaying }?.pause() } catch (_: Exception) {}
        if (wasTransitioning) {
            // Restart the overlap cleanly after resume instead of leaving the incoming
            // player halfway through the song.
            try { currentPlayer?.setVolume(1f, 1f) } catch (_: Exception) {}
            try { nextPlayer?.seekTo(0) } catch (_: Exception) {}
            try { nextPlayer?.setVolume(0f, 0f) } catch (_: Exception) {}
        }
        updateMediaSession()
        ensureForeground()
        broadcastState("paused:$reason")
    }

    private fun resumePlayback() {
        val player = currentPlayer ?: return
        try {
            if (requestAudioFocus()) player.start()
            updateMediaSession()
            ensureForeground()
            broadcastState("resumed")
        } catch (e: Exception) {
            broadcastError("LOCAL_RESUME", e.message ?: "Gagal melanjutkan audio")
        }
    }

    private fun seekTo(positionMs: Int) {
        val player = currentPlayer ?: return
        try {
            player.seekTo(positionMs.coerceIn(0, player.duration.coerceAtLeast(0)))
            broadcastState("seek")
        } catch (e: Exception) {
            broadcastError("LOCAL_SEEK", e.message ?: "Gagal seek")
        }
    }

    private fun skipNext() {
        if (hasNext()) prepareIndex(currentIndex + 1, 0, autoPlay = true)
        else stopPlayback(false)
    }

    private fun skipPrevious() {
        val position = try { currentPlayer?.currentPosition ?: 0 } catch (_: Exception) { 0 }
        if (position > 5000 || currentIndex <= 0) seekTo(0)
        else prepareIndex(currentIndex - 1, 0, autoPlay = true)
    }

    private fun stopPlayback(removeNotification: Boolean) {
        playWhenPrepared = false
        transitioning = false
        crossfadeUiPromoted = false
        crossfadeGeneration += 1
        releasePlayers()
        releaseAudioEffects()
        abandonAudioFocus()
        currentIndex = -1
        queue.clear()
        lastSnapshot = emptySnapshot()
        currentArtwork = null
        artworkTrackId = null
        artworkSnapshot = null
        updateMediaSession()
        broadcastState("stopped")
        VibraWidgetProvider.updateAll(this, lastSnapshot)
        if (removeNotification) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        } else {
            stopForeground(STOP_FOREGROUND_REMOVE)
        }
    }

    private fun releasePlayers() {
        try { currentPlayer?.stop() } catch (_: Exception) {}
        try { currentPlayer?.release() } catch (_: Exception) {}
        currentPlayer = null
        releaseNextPlayer()
    }

    private fun releaseNextPlayer() {
        try { nextPlayer?.stop() } catch (_: Exception) {}
        try { nextPlayer?.release() } catch (_: Exception) {}
        nextPlayer = null
        nextPrepared = false
    }

    private fun hasNext(): Boolean = currentIndex >= 0 && currentIndex + 1 < queue.size

    private fun createMediaSession() {
        mediaSession = MediaSessionCompat(this, "VibraLocalPlayback").apply {
            setFlags(MediaSessionCompat.FLAG_HANDLES_MEDIA_BUTTONS or MediaSessionCompat.FLAG_HANDLES_TRANSPORT_CONTROLS)
            setMediaButtonReceiver(
                PendingIntent.getService(
                    this@MediaPlaybackService,
                    299,
                    Intent(this@MediaPlaybackService, MediaPlaybackService::class.java).setAction(Intent.ACTION_MEDIA_BUTTON),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                ),
            )
            setCallback(object : MediaSessionCompat.Callback() {
                override fun onPlay() = resumePlayback()
                override fun onPause() = pausePlayback("media_session")
                override fun onSkipToNext() = skipNext()
                override fun onSkipToPrevious() = skipPrevious()
                override fun onSeekTo(pos: Long) = seekTo(pos.coerceAtMost(Int.MAX_VALUE.toLong()).toInt())
                override fun onStop() = stopPlayback(true)
            })
            isActive = true
        }
        updateMediaSession()
    }

    private fun updateMediaSession() {
        val player = currentPlayer
        val item = queue.getOrNull(currentIndex)
        val isPlaying = try { player?.isPlaying == true } catch (_: Exception) { false }
        val position = try { player?.currentPosition ?: 0 } catch (_: Exception) { 0 }
        val duration = try { player?.duration ?: (item?.durationMs ?: 0) } catch (_: Exception) { item?.durationMs ?: 0 }
        val state = if (isPlaying) PlaybackStateCompat.STATE_PLAYING else PlaybackStateCompat.STATE_PAUSED
        mediaSession.setPlaybackState(
            PlaybackStateCompat.Builder()
                .setActions(
                    PlaybackStateCompat.ACTION_PLAY or PlaybackStateCompat.ACTION_PAUSE or
                        PlaybackStateCompat.ACTION_PLAY_PAUSE or PlaybackStateCompat.ACTION_SEEK_TO or
                        PlaybackStateCompat.ACTION_SKIP_TO_NEXT or PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS or
                        PlaybackStateCompat.ACTION_STOP,
                )
                .setState(state, position.toLong(), if (isPlaying) 1f else 0f)
                .build(),
        )
        if (item != null) {
            mediaSession.setMetadata(
                MediaMetadataCompat.Builder()
                    .putString(MediaMetadataCompat.METADATA_KEY_TITLE, item.title)
                    .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, item.artist)
                    .putString(MediaMetadataCompat.METADATA_KEY_ALBUM, item.album)
                    .putLong(MediaMetadataCompat.METADATA_KEY_DURATION, duration.toLong())
                    .apply { currentArtwork?.let { putBitmap(MediaMetadataCompat.METADATA_KEY_ALBUM_ART, it) } }
                    .build(),
            )
        }
    }

    private fun ensureForeground() {
        val notification = buildNotification()
        startForeground(NOTIFICATION_ID, notification)
        VibraWidgetProvider.updateAll(this, snapshotMap())
    }

    private fun buildNotification(): android.app.Notification {
        val item = queue.getOrNull(currentIndex)
        val playing = try { currentPlayer?.isPlaying == true } catch (_: Exception) { false }
        val contentIntent = PendingIntent.getActivity(
            this,
            300,
            Intent(this, MainActivity::class.java).apply { flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        fun actionPending(action: String, code: Int): PendingIntent = PendingIntent.getService(
            this,
            code,
            Intent(this, MediaPlaybackService::class.java).setAction(action),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val toggleAction = if (playing) ACTION_PAUSE else ACTION_RESUME
        val toggleIcon = if (playing) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play
        val toggleLabel = if (playing) "Pause" else "Play"

        val artwork = try {
            item?.artworkPath?.takeIf { it.isNotBlank() }?.let { BitmapFactory.decodeFile(it) }
        } catch (_: Exception) { null }
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_vibra)
            .setLargeIcon(artwork)
            .setContentTitle(item?.title ?: "Vibra Music")
            .setContentText(item?.artist?.ifBlank { "On this device" } ?: "Local Music")
            .setSubText("Vibra Music")
            .setContentIntent(contentIntent)
            .apply { currentArtwork?.let { setLargeIcon(it) } }
            .setOnlyAlertOnce(true)
            .setOngoing(playing)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(android.R.drawable.ic_media_previous, "Previous", actionPending(ACTION_PREVIOUS, 301))
            .addAction(toggleIcon, toggleLabel, actionPending(toggleAction, 302))
            .addAction(android.R.drawable.ic_media_next, "Next", actionPending(ACTION_NEXT, 303))
            .setStyle(
                MediaStyle()
                    .setMediaSession(mediaSession.sessionToken)
                    .setShowActionsInCompactView(0, 1, 2),
            )
            .build()
    }

    private fun loadArtworkAsync(item: PlaybackItem) {
        Thread {
            val bitmap = decodeEmbeddedArtwork(item.uri)
            if (artworkTrackId != item.id) return@Thread
            currentArtwork = bitmap
            artworkSnapshot = bitmap
            handler.post {
                if (queue.getOrNull(currentIndex)?.id == item.id) {
                    updateMediaSession()
                    ensureForegroundNoWidgetLoop()
                    VibraWidgetProvider.updateAll(this, snapshotMap())
                }
            }
        }.start()
    }

    private fun decodeEmbeddedArtwork(uriString: String): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(this, Uri.parse(uriString))
            val data = retriever.embeddedPicture ?: return null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(data, 0, data.size, bounds)
            var sample = 1
            while (bounds.outWidth / sample > 512 || bounds.outHeight / sample > 512) sample *= 2
            val options = BitmapFactory.Options().apply { inSampleSize = sample.coerceAtLeast(1) }
            BitmapFactory.decodeByteArray(data, 0, data.size, options)
        } catch (_: Exception) {
            null
        } finally {
            try { retriever.release() } catch (_: Exception) {}
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Vibra Music", NotificationManager.IMPORTANCE_LOW).apply {
                    description = "Kontrol pemutaran musik Vibra Music"
                    setShowBadge(false)
                },
            )
        }
    }

    private fun requestAudioFocus(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val request = focusRequest ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build(),
                )
                .setOnAudioFocusChangeListener(focusListener)
                .setAcceptsDelayedFocusGain(false)
                .build()
                .also { focusRequest = it }
            audioManager.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        } else {
            @Suppress("DEPRECATION")
            audioManager.requestAudioFocus(focusListener, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        }
    }

    private fun abandonAudioFocus() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            focusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
        } else {
            @Suppress("DEPRECATION")
            audioManager.abandonAudioFocus(focusListener)
        }
    }

    private fun attachAudioEffects(player: MediaPlayer?) {
        releaseAudioEffects()
        val target = player ?: return
        val sessionId = try { target.audioSessionId } catch (_: Exception) { 0 }
        if (sessionId <= 0) return
        try {
            equalizer = Equalizer(0, sessionId).apply {
                enabled = eqEnabled
                if (eqPreset >= 0 && eqPreset < numberOfPresets) {
                    usePreset(eqPreset.toShort())
                } else {
                    applySavedCustomLevels(this)
                }
            }
        } catch (_: Exception) {
            equalizer = null
        }
        try {
            bassBoost = BassBoost(0, sessionId).apply {
                enabled = bassStrength > 0
                if (strengthSupported) setStrength(bassStrength.toShort())
            }
        } catch (_: Exception) {
            bassBoost = null
        }
    }

    private fun releaseAudioEffects() {
        try { equalizer?.release() } catch (_: Exception) {}
        try { bassBoost?.release() } catch (_: Exception) {}
        equalizer = null
        bassBoost = null
    }

    fun equalizerCapabilities(): Map<String, Any> {
        val eq = equalizer
        if (eq == null) {
            return mapOf(
                "supported" to false,
                "enabled" to eqEnabled,
                "bandCount" to 0,
                "minLevel" to 0,
                "maxLevel" to 0,
                "bands" to emptyList<Map<String, Any>>(),
                "presets" to emptyList<Map<String, Any>>(),
                "bassSupported" to false,
                "bassStrength" to bassStrength,
                "crossfadeMs" to crossfadeMs,
            )
        }
        return try {
            val range = eq.bandLevelRange
            val bands = (0 until eq.numberOfBands.toInt()).map { index ->
                val band = index.toShort()
                mapOf(
                    "index" to index,
                    "frequencyHz" to (eq.getCenterFreq(band) / 1000),
                    "level" to eq.getBandLevel(band).toInt(),
                )
            }
            val presets = (0 until eq.numberOfPresets.toInt()).map { index ->
                mapOf("index" to index, "name" to eq.getPresetName(index.toShort()))
            }
            mapOf(
                "supported" to true,
                "enabled" to eq.enabled,
                "bandCount" to eq.numberOfBands.toInt(),
                "minLevel" to range[0].toInt(),
                "maxLevel" to range[1].toInt(),
                "bands" to bands,
                "presets" to presets,
                "activePreset" to eqPreset,
                "bassSupported" to (bassBoost?.strengthSupported == true),
                "bassStrength" to bassStrength,
                "crossfadeMs" to crossfadeMs,
            )
        } catch (_: Exception) {
            mapOf("supported" to false, "enabled" to eqEnabled, "crossfadeMs" to crossfadeMs)
        }
    }

    private fun setEqualizerEnabled(enabled: Boolean) {
        eqEnabled = enabled
        prefs.edit().putBoolean(KEY_EQ_ENABLED, enabled).apply()
        try { equalizer?.enabled = enabled } catch (_: Exception) {}
        broadcastState("eq_changed")
    }

    private fun setEqualizerBand(bandIndex: Int, level: Int) {
        val eq = equalizer ?: return
        if (bandIndex !in 0 until eq.numberOfBands.toInt()) return
        val range = eq.bandLevelRange
        val safe = level.coerceIn(range[0].toInt(), range[1].toInt())
        try {
            eqPreset = -1
            eq.enabled = true
            eqEnabled = true
            eq.setBandLevel(bandIndex.toShort(), safe.toShort())
            saveCustomLevel(bandIndex, safe)
            prefs.edit().putBoolean(KEY_EQ_ENABLED, true).putInt(KEY_EQ_PRESET, -1).apply()
        } catch (_: Exception) {}
        broadcastState("eq_changed")
    }

    private fun useEqualizerPreset(index: Int) {
        val eq = equalizer ?: return
        if (index !in 0 until eq.numberOfPresets.toInt()) return
        try {
            eqPreset = index
            eqEnabled = true
            eq.enabled = true
            eq.usePreset(index.toShort())
            prefs.edit().putBoolean(KEY_EQ_ENABLED, true).putInt(KEY_EQ_PRESET, index).apply()
        } catch (_: Exception) {}
        broadcastState("eq_changed")
    }

    private fun setBass(value: Int) {
        bassStrength = value.coerceIn(0, 1000)
        prefs.edit().putInt(KEY_BASS, bassStrength).apply()
        try {
            bassBoost?.let {
                it.enabled = bassStrength > 0
                if (it.strengthSupported) it.setStrength(bassStrength.toShort())
            }
        } catch (_: Exception) {}
        broadcastState("eq_changed")
    }

    private fun setCrossfade(valueMs: Int) {
        crossfadeMs = valueMs.coerceIn(0, 10000)
        prefs.edit().putInt(KEY_CROSSFADE, crossfadeMs).apply()
        if (crossfadeMs <= 0 && nextPrepared) {
            try { currentPlayer?.setNextMediaPlayer(nextPlayer) } catch (_: Exception) {}
        }
        broadcastState("crossfade_changed")
    }

    private fun saveCustomLevel(index: Int, level: Int) {
        val json = try { JSONObject(prefs.getString(KEY_EQ_CUSTOM, "{}") ?: "{}") } catch (_: Exception) { JSONObject() }
        json.put(index.toString(), level)
        prefs.edit().putString(KEY_EQ_CUSTOM, json.toString()).apply()
    }

    private fun applySavedCustomLevels(eq: Equalizer) {
        val json = try { JSONObject(prefs.getString(KEY_EQ_CUSTOM, "{}") ?: "{}") } catch (_: Exception) { JSONObject() }
        val range = eq.bandLevelRange
        for (index in 0 until eq.numberOfBands.toInt()) {
            if (!json.has(index.toString())) continue
            val safe = json.optInt(index.toString(), 0).coerceIn(range[0].toInt(), range[1].toInt())
            try { eq.setBandLevel(index.toShort(), safe.toShort()) } catch (_: Exception) {}
        }
    }

    fun snapshotMap(): Map<String, Any> {
        val useIncoming = transitioning && crossfadeUiPromoted && nextPlayer != null && hasNext()
        val snapshotIndex = if (useIncoming) currentIndex + 1 else currentIndex
        val player = if (useIncoming) nextPlayer else currentPlayer
        val item = queue.getOrNull(snapshotIndex)
        val playing = try { player?.isPlaying == true } catch (_: Exception) { false }
        val position = try { player?.currentPosition ?: 0 } catch (_: Exception) { 0 }
        val duration = try { player?.duration ?: (item?.durationMs ?: 0) } catch (_: Exception) { item?.durationMs ?: 0 }
        return snapshotMap(playing, position, duration, snapshotIndex)
    }

    private fun snapshotMap(playing: Boolean, position: Int, duration: Int, snapshotIndex: Int = currentIndex): Map<String, Any> {
        val item = queue.getOrNull(snapshotIndex)
        return mutableMapOf<String, Any>(
            "playing" to playing,
            "positionMs" to position.coerceAtLeast(0),
            "durationMs" to duration.coerceAtLeast(0),
            "queueIndex" to snapshotIndex,
            "queueSize" to queue.size,
            "crossfadeMs" to crossfadeMs,
        ).apply {
            if (item != null) put("track", item.toMap())
        }
    }

    private fun broadcastState(reason: String) {
        val snapshot = snapshotMap().toMutableMap()
        snapshot["reason"] = reason
        lastSnapshot = snapshot
        sendBroadcast(Intent(ACTION_STATE_CHANGED).setPackage(packageName).apply {
            putExtra(EXTRA_STATE_JSON, mapToJson(snapshot).toString())
        })
        // Progress ticks are for the native player slider only. MediaSession can extrapolate
        // position from playback speed, and re-rendering notification/widget every
        // 750 ms wastes CPU/battery.
        if (reason != "progress") {
            updateMediaSession()
            VibraWidgetProvider.updateAll(this, snapshot)
            if (currentPlayer != null) ensureForegroundNoWidgetLoop()
        }
    }

    private fun ensureForegroundNoWidgetLoop() {
        try { startForeground(NOTIFICATION_ID, buildNotification()) } catch (_: Exception) {}
    }

    private fun broadcastError(code: String, message: String) {
        sendBroadcast(Intent(ACTION_STATE_CHANGED).setPackage(packageName).apply {
            putExtra(EXTRA_ERROR_CODE, code)
            putExtra(EXTRA_ERROR_MESSAGE, message)
        })
    }

    private fun mapToJson(map: Map<String, Any>): JSONObject {
        val json = JSONObject()
        for ((key, value) in map) {
            when (value) {
                is Map<*, *> -> {
                    val child = JSONObject()
                    for ((k, v) in value) if (k != null && v != null) child.put(k.toString(), v)
                    json.put(key, child)
                }
                else -> json.put(key, value)
            }
        }
        return json
    }

    private fun parseQueue(raw: String): List<PlaybackItem> {
        if (raw.isBlank()) return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val item = PlaybackItem.fromJson(array.getJSONObject(index))
                    if (item.uri.isNotBlank()) add(item)
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        try { unregisterReceiver(noisyReceiver) } catch (_: Exception) {}
        releasePlayers()
        releaseAudioEffects()
        abandonAudioFocus()
        try { mediaSession.release() } catch (_: Exception) {}
        if (instance === this) instance = null
        super.onDestroy()
    }

    companion object {
        const val ACTION_PLAY_ITEM = "com.anzas.vibramusic.action.PLAY_ITEM"
        const val ACTION_PAUSE = "com.anzas.vibramusic.action.PAUSE"
        const val ACTION_RESUME = "com.anzas.vibramusic.action.RESUME"
        const val ACTION_TOGGLE = "com.anzas.vibramusic.action.TOGGLE"
        const val ACTION_SEEK = "com.anzas.vibramusic.action.SEEK"
        const val ACTION_NEXT = "com.anzas.vibramusic.action.NEXT"
        const val ACTION_PREVIOUS = "com.anzas.vibramusic.action.PREVIOUS"
        const val ACTION_STOP = "com.anzas.vibramusic.action.STOP"
        const val ACTION_REQUEST_STATE = "com.anzas.vibramusic.action.REQUEST_STATE"
        const val ACTION_SET_EQ_ENABLED = "com.anzas.vibramusic.action.SET_EQ_ENABLED"
        const val ACTION_SET_EQ_BAND = "com.anzas.vibramusic.action.SET_EQ_BAND"
        const val ACTION_USE_EQ_PRESET = "com.anzas.vibramusic.action.USE_EQ_PRESET"
        const val ACTION_SET_BASS = "com.anzas.vibramusic.action.SET_BASS"
        const val ACTION_SET_CROSSFADE = "com.anzas.vibramusic.action.SET_CROSSFADE"
        const val ACTION_STATE_CHANGED = "com.anzas.vibramusic.action.STATE_CHANGED"

        const val EXTRA_QUEUE_JSON = "queueJson"
        const val EXTRA_INDEX = "index"
        const val EXTRA_POSITION_MS = "positionMs"
        const val EXTRA_URI = "uri"
        const val EXTRA_ID = "id"
        const val EXTRA_TITLE = "title"
        const val EXTRA_ARTIST = "artist"
        const val EXTRA_ALBUM = "album"
        const val EXTRA_DURATION_MS = "durationMs"
        const val EXTRA_ARTWORK_PATH = "artworkPath"
        const val EXTRA_ENABLED = "enabled"
        const val EXTRA_BAND = "band"
        const val EXTRA_LEVEL = "level"
        const val EXTRA_PRESET = "preset"
        const val EXTRA_STRENGTH = "strength"
        const val EXTRA_CROSSFADE_MS = "crossfadeMs"
        const val EXTRA_STATE_JSON = "stateJson"
        const val EXTRA_ERROR_CODE = "errorCode"
        const val EXTRA_ERROR_MESSAGE = "errorMessage"

        private const val CHANNEL_ID = "vibra_local_playback"
        private const val NOTIFICATION_ID = 4206
        private const val PREFS_NAME = "vibra_native_audio"
        private const val KEY_EQ_ENABLED = "eq_enabled"
        private const val KEY_EQ_PRESET = "eq_preset"
        private const val KEY_EQ_CUSTOM = "eq_custom"
        private const val KEY_BASS = "bass_strength"
        private const val KEY_CROSSFADE = "crossfade_ms"

        @Volatile
        var instance: MediaPlaybackService? = null
            private set

        @Volatile
        var lastSnapshot: Map<String, Any> = emptySnapshot()
            private set

        @Volatile
        var artworkSnapshot: Bitmap? = null
            private set

        fun storedAudioSettings(context: Context): Map<String, Any> {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            return mapOf(
                "supported" to false,
                "enabled" to prefs.getBoolean(KEY_EQ_ENABLED, false),
                "bandCount" to 0,
                "minLevel" to 0,
                "maxLevel" to 0,
                "bands" to emptyList<Map<String, Any>>(),
                "presets" to emptyList<Map<String, Any>>(),
                "activePreset" to prefs.getInt(KEY_EQ_PRESET, -1),
                "bassSupported" to false,
                "bassStrength" to prefs.getInt(KEY_BASS, 0).coerceIn(0, 1000),
                "crossfadeMs" to prefs.getInt(KEY_CROSSFADE, 0).coerceIn(0, 10000),
            )
        }

        fun emptySnapshot(): Map<String, Any> = mapOf(
            "playing" to false,
            "positionMs" to 0,
            "durationMs" to 0,
            "queueIndex" to -1,
            "queueSize" to 0,
            "crossfadeMs" to 0,
        )
    }
}
