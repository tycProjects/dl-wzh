package com.example.data.media

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.annotation.OptIn
import androidx.core.content.ContextCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaController
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionToken
import com.example.MainActivity
import com.example.data.model.MusicRepeatMode
import com.example.data.model.MusicTrack
import com.example.data.repository.MusicAndAdminRepository
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class MusicPlayerState(
    val currentTrack: MusicTrack? = null,
    val isPlaying: Boolean = false,
    val isLoadingTrack: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val repeatMode: MusicRepeatMode = MusicRepeatMode.OFF,
    val shuffleEnabled: Boolean = false,
    val errorMessage: String? = null
)

object MemoraMusicCoordinator {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow(MusicPlayerState())
    val state: StateFlow<MusicPlayerState> = _state.asStateFlow()

    private var appContext: Context? = null
    private var repo: MusicAndAdminRepository? = null
    private var serviceRef: MemoraMusicService? = null
    private var exoPlayer: ExoPlayer? = null
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null

    private var playlist: List<MusicTrack> = emptyList()
    private var shuffledQueue: List<MusicTrack> = emptyList()

    private var loadJob: Job? = null
    private var progressJob: Job? = null

    fun init(context: Context, repository: MusicAndAdminRepository) {
        if (appContext == null) {
            appContext = context.applicationContext
        }
        repo = repository
    }

    fun hasPlaylistMultiple(): Boolean = playlist.size > 1

    fun activeQueue(): List<MusicTrack> =
        if (_state.value.shuffleEnabled && shuffledQueue.isNotEmpty()) shuffledQueue else playlist

    private fun rebuildShuffledQueue(anchorTrack: MusicTrack?) {
        val rest = playlist.filter { it.id != anchorTrack?.id }.shuffled()
        shuffledQueue = if (anchorTrack != null) listOf(anchorTrack) + rest else rest
    }

    fun updatePlaylist(tracks: List<MusicTrack>) {
        playlist = tracks
        val cur = _state.value.currentTrack
        if (_state.value.shuffleEnabled) {
            val anchor = cur?.takeIf { c -> tracks.any { it.id == c.id } }
            rebuildShuffledQueue(anchor)
        }
        if (cur != null && tracks.none { it.id == cur.id }) {
            stopAndDismiss()
        }
    }

    internal fun attachServicePlayer(service: MemoraMusicService, player: ExoPlayer) {
        serviceRef = service
        exoPlayer = player
        syncExoRepeatMode()
    }

    internal fun detachService(service: MemoraMusicService) {
        if (serviceRef === service) {
            serviceRef = null
            exoPlayer = null
        }
    }

    private fun ensureServiceAndController() {
        val ctx = appContext ?: return
        if (controllerFuture == null && controller == null) {
            val token = SessionToken(ctx, ComponentName(ctx, MemoraMusicService::class.java))
            val future = MediaController.Builder(ctx, token).buildAsync()
            controllerFuture = future
            future.addListener(
                {
                    try {
                        controller = future.get()
                    } catch (_: Exception) {
                        controllerFuture = null
                    }
                },
                ContextCompat.getMainExecutor(ctx)
            )
        }
    }

    private fun syncExoRepeatMode() {
        val exo = exoPlayer ?: return
        exo.repeatMode = when (_state.value.repeatMode) {
            MusicRepeatMode.ONE -> Player.REPEAT_MODE_ONE
            MusicRepeatMode.OFF, MusicRepeatMode.ALL -> Player.REPEAT_MODE_OFF
        }
        exo.shuffleModeEnabled = _state.value.shuffleEnabled
    }

    fun playTrack(track: MusicTrack) {
        val current = _state.value.currentTrack
        val exo = exoPlayer
        if (current?.id == track.id && exo != null && !_state.value.isLoadingTrack &&
            exo.playbackState != Player.STATE_IDLE
        ) {
            if (exo.playbackState == Player.STATE_ENDED) {
                exo.seekTo(0L)
                exo.play()
            } else {
                togglePlayPause()
            }
            return
        }

        val ctx = appContext ?: return
        val repository = repo ?: return
        ensureServiceAndController()

        loadJob?.cancel()
        loadJob = scope.launch {
            _state.update {
                it.copy(
                    currentTrack = track,
                    isLoadingTrack = true,
                    isPlaying = false,
                    positionMs = 0L,
                    durationMs = track.durationMs,
                    errorMessage = null
                )
            }
            if (_state.value.shuffleEnabled && shuffledQueue.none { it.id == track.id }) {
                rebuildShuffledQueue(track)
            }

            val fileRes = repository.resolveCachedMp3File(ctx, track)
            if (fileRes.isFailure) {
                _state.update {
                    it.copy(
                        isLoadingTrack = false,
                        errorMessage = fileRes.exceptionOrNull()?.localizedMessage ?: "Failed to load audio"
                    )
                }
                return@launch
            }

            // Wait briefly for MediaSessionService player attachment if binding
            var attempts = 0
            while (exoPlayer == null && attempts < 40) {
                delay(50L)
                attempts++
            }
            val activeExo = exoPlayer
            if (activeExo == null) {
                _state.update {
                    it.copy(
                        isLoadingTrack = false,
                        errorMessage = "Audio player service unavailable"
                    )
                }
                return@launch
            }

            val file = fileRes.getOrThrow()
            val metadata = MediaMetadata.Builder()
                .setTitle(track.title)
                .setArtist(track.artist.ifBlank { "Memora ViEn" })
                .setAlbumTitle("Memora ViEn")
                .build()
            val item = MediaItem.Builder()
                .setMediaId(track.id)
                .setUri(Uri.fromFile(file))
                .setMediaMetadata(metadata)
                .build()

            syncExoRepeatMode()
            activeExo.setMediaItem(item)
            activeExo.prepare()
            activeExo.playWhenReady = true
            startProgressTicker()
        }
    }

    fun togglePlayPause() {
        val exo = exoPlayer ?: return
        if (exo.isPlaying) {
            exo.pause()
        } else {
            if (exo.playbackState == Player.STATE_ENDED) {
                exo.seekTo(0L)
            }
            exo.play()
        }
    }

    fun seekTo(positionMs: Long) {
        val clamped = positionMs.coerceAtLeast(0L)
        exoPlayer?.seekTo(clamped)
        _state.update { it.copy(positionMs = clamped) }
    }

    fun toggleShuffle() {
        val nextShuffle = !_state.value.shuffleEnabled
        _state.update { it.copy(shuffleEnabled = nextShuffle) }
        if (nextShuffle) {
            rebuildShuffledQueue(_state.value.currentTrack)
        }
        syncExoRepeatMode()
    }

    fun cycleRepeatMode() {
        val nextMode = _state.value.repeatMode.next()
        _state.update { it.copy(repeatMode = nextMode) }
        syncExoRepeatMode()
    }

    fun playNext() {
        val cur = _state.value.currentTrack ?: return
        val queue = activeQueue()
        if (queue.isEmpty()) return
        val idx = queue.indexOfFirst { it.id == cur.id }
        val nextTrack = if (idx < 0 || idx + 1 >= queue.size) {
            if (_state.value.shuffleEnabled) {
                rebuildShuffledQueue(null)
                activeQueue().firstOrNull() ?: queue.first()
            } else {
                queue.first()
            }
        } else {
            queue[idx + 1]
        }
        playTrack(nextTrack)
    }

    fun playPrevious() {
        val cur = _state.value.currentTrack ?: return
        val exo = exoPlayer
        if (exo != null && exo.currentPosition > 3000L) {
            seekTo(0L)
            return
        }
        val queue = activeQueue()
        if (queue.isEmpty()) return
        val idx = queue.indexOfFirst { it.id == cur.id }
        val prevTrack = if (idx <= 0) queue.last() else queue[idx - 1]
        playTrack(prevTrack)
    }

    internal fun onPlaybackStateChanged(playbackState: Int) {
        val exo = exoPlayer ?: return
        if (playbackState == Player.STATE_READY) {
            val dur = exo.duration.takeIf { it > 0 } ?: _state.value.currentTrack?.durationMs ?: 0L
            _state.update { it.copy(durationMs = dur, isLoadingTrack = false) }
        } else if (playbackState == Player.STATE_ENDED) {
            onTrackCompleted()
        }
    }

    private fun onTrackCompleted() {
        if (_state.value.repeatMode == MusicRepeatMode.ONE) return
        val cur = _state.value.currentTrack ?: return
        val queue = activeQueue()
        if (queue.isEmpty()) return
        val idx = queue.indexOfFirst { it.id == cur.id }
        val hasNextInQueue = idx >= 0 && idx + 1 < queue.size

        when (_state.value.repeatMode) {
            MusicRepeatMode.ALL -> {
                if (hasNextInQueue) {
                    playTrack(queue[idx + 1])
                } else {
                    if (_state.value.shuffleEnabled) {
                        rebuildShuffledQueue(null)
                    }
                    activeQueue().firstOrNull()?.let { playTrack(it) }
                }
            }
            MusicRepeatMode.OFF -> {
                if (hasNextInQueue) {
                    playTrack(queue[idx + 1])
                } else {
                    exoPlayer?.pause()
                    exoPlayer?.seekTo(0L)
                    _state.update { it.copy(isPlaying = false, positionMs = 0L) }
                }
            }
            MusicRepeatMode.ONE -> Unit
        }
    }

    internal fun onIsPlayingChanged(isPlaying: Boolean) {
        _state.update { it.copy(isPlaying = isPlaying) }
    }

    fun stopAndDismiss() {
        loadJob?.cancel()
        progressJob?.cancel()
        exoPlayer?.stop()
        exoPlayer?.clearMediaItems()
        val preservedRepeat = _state.value.repeatMode
        val preservedShuffle = _state.value.shuffleEnabled
        _state.value = MusicPlayerState(
            repeatMode = preservedRepeat,
            shuffleEnabled = preservedShuffle
        )
        serviceRef?.stopSelf()
    }

    private fun startProgressTicker() {
        progressJob?.cancel()
        progressJob = scope.launch(Dispatchers.Main.immediate) {
            while (isActive) {
                exoPlayer?.let { p ->
                    val dur = p.duration.takeIf { it > 0 } ?: _state.value.durationMs
                    _state.update {
                        it.copy(
                            positionMs = p.currentPosition.coerceAtLeast(0L),
                            durationMs = dur
                        )
                    }
                }
                delay(400L)
            }
        }
    }

    fun releaseControllerIfIdle() {
        if (!_state.value.isPlaying && _state.value.currentTrack == null) {
            progressJob?.cancel()
            loadJob?.cancel()
            controllerFuture?.let { MediaController.releaseFuture(it) }
            controllerFuture = null
            controller = null
        }
    }
}

@OptIn(UnstableApi::class)
class MemoraMusicService : MediaSessionService() {
    private var mediaSession: MediaSession? = null
    private var exoPlayer: ExoPlayer? = null

    override fun onCreate() {
        super.onCreate()
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val player = ExoPlayer.Builder(this)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .build()

        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                MemoraMusicCoordinator.onIsPlayingChanged(isPlaying)
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                MemoraMusicCoordinator.onPlaybackStateChanged(playbackState)
            }
        })

        val forwardingPlayer = object : ForwardingPlayer(player) {
            override fun getAvailableCommands(): Player.Commands {
                val base = super.getAvailableCommands().buildUpon()
                if (MemoraMusicCoordinator.hasPlaylistMultiple()) {
                    base.add(Player.COMMAND_SEEK_TO_NEXT)
                    base.add(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
                    base.add(Player.COMMAND_SEEK_TO_PREVIOUS)
                    base.add(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
                }
                return base.build()
            }

            override fun hasNextMediaItem(): Boolean = MemoraMusicCoordinator.hasPlaylistMultiple()

            override fun hasPreviousMediaItem(): Boolean = MemoraMusicCoordinator.hasPlaylistMultiple()

            override fun seekToNext() {
                MemoraMusicCoordinator.playNext()
            }

            override fun seekToNextMediaItem() {
                MemoraMusicCoordinator.playNext()
            }

            override fun seekToPrevious() {
                MemoraMusicCoordinator.playPrevious()
            }

            override fun seekToPreviousMediaItem() {
                MemoraMusicCoordinator.playPrevious()
            }

            override fun setRepeatMode(repeatMode: Int) {
                MemoraMusicCoordinator.cycleRepeatMode()
            }

            override fun setShuffleModeEnabled(shuffleModeEnabled: Boolean) {
                MemoraMusicCoordinator.toggleShuffle()
            }
        }

        val sessionActivityIntent = PendingIntent.getActivity(
            this,
            1001,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        exoPlayer = player
        mediaSession = MediaSession.Builder(this, forwardingPlayer)
            .setSessionActivity(sessionActivityIntent)
            .build()

        MemoraMusicCoordinator.attachServicePlayer(this, player)
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player == null || !player.playWhenReady || player.playbackState == Player.STATE_IDLE) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        MemoraMusicCoordinator.detachService(this)
        mediaSession?.run {
            player.release()
            release()
        }
        mediaSession = null
        exoPlayer = null
        super.onDestroy()
    }
}
