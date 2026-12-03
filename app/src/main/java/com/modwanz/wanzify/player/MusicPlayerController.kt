package com.modwanz.wanzify.player

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.modwanz.wanzify.data.model.Track
import com.modwanz.wanzify.data.model.TrackSource
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.io.File

class MusicPlayerController(private val context: Context) {

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var progressJob: Job? = null

    private val trackRegistry = mutableMapOf<String, Track>()

    private val _state = MutableStateFlow(PlayerUiState())
    val state: StateFlow<PlayerUiState> = _state.asStateFlow()

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            syncState()
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            syncState()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            syncState()
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            syncState()
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            syncState()
        }
    }

    fun connect() {
        if (controllerFuture != null) return
        val sessionToken = SessionToken(
            context,
            ComponentName(context, MusicPlaybackService::class.java)
        )
        val future = MediaController.Builder(context, sessionToken).buildAsync()
        controllerFuture = future
        future.addListener({
            runCatching {
                mediaController = future.get()
                mediaController?.addListener(playerListener)
                syncState()
                startProgressLoop()
            }
        }, ContextCompat.getMainExecutor(context))
    }

    fun playTracks(tracks: List<Track>, startIndex: Int = 0) {
        val playable = tracks.filter { it.source != TrackSource.YOUTUBE_OFFICIAL }
        if (playable.isEmpty()) return

        val controller = mediaController ?: return
        val items = playable.map { track ->
            trackRegistry[track.id] = track
            track.toMediaItem()
        }

        val safeIndex = startIndex.coerceIn(0, items.lastIndex)
        controller.setMediaItems(items, safeIndex, 0L)
        controller.prepare()
        controller.play()
        syncState()
    }

    fun togglePlayPause() {
        val controller = mediaController ?: return
        if (controller.isPlaying) controller.pause() else controller.play()
    }

    fun skipNext(): Boolean {
        val c = mediaController ?: return false
        return if (c.hasNextMediaItem()) {
            c.seekToNextMediaItem()
            c.play()
            syncState()
            true
        } else {
            false
        }
    }

    /**
     * 3-second rule:
     * - If current playback position > 3 seconds, restart current track from 00:00.
     * - Otherwise, move to previous track if available; else safely restart from 00:00.
     */
    fun skipPrevious(): Boolean {
        val c = mediaController ?: return false
        return if (c.currentPosition > 3000L) {
            c.seekTo(0L)
            syncState()
            true
        } else if (c.hasPreviousMediaItem()) {
            c.seekToPreviousMediaItem()
            c.play()
            syncState()
            true
        } else {
            c.seekTo(0L)
            syncState()
            false
        }
    }

    fun seekTo(positionMs: Long) {
        mediaController?.seekTo(positionMs)
        syncState()
    }

    fun playQueueIndex(index: Int) {
        val controller = mediaController ?: return
        if (index in 0 until controller.mediaItemCount) {
            controller.seekToDefaultPosition(index)
            controller.play()
        }
    }

    fun toggleShuffle() {
        val controller = mediaController ?: return
        controller.shuffleModeEnabled = !controller.shuffleModeEnabled
    }

    fun cycleRepeatMode() {
        val controller = mediaController ?: return
        controller.repeatMode = when (controller.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }

    private fun startProgressLoop() {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (isActive) {
                val c = mediaController
                if (c != null && c.isPlaying) {
                    _state.update {
                        it.copy(
                            positionMs = c.currentPosition.coerceAtLeast(0L),
                            durationMs = c.duration.coerceAtLeast(0L)
                        )
                    }
                }
                delay(500L)
            }
        }
    }

    private fun syncState() {
        val c = mediaController ?: return
        val currentId = c.currentMediaItem?.mediaId
        val currentTrack = currentId?.let { trackRegistry[it] } ?: c.currentMediaItem?.toFallbackTrack()

        val queue = buildList {
            for (i in 0 until c.mediaItemCount) {
                val item = c.getMediaItemAt(i)
                add(trackRegistry[item.mediaId] ?: item.toFallbackTrack())
            }
        }

        _state.update {
            it.copy(
                currentTrack = currentTrack,
                queue = queue,
                isPlaying = c.isPlaying,
                positionMs = c.currentPosition.coerceAtLeast(0L),
                durationMs = c.duration.coerceAtLeast(0L),
                shuffleEnabled = c.shuffleModeEnabled,
                repeatMode = c.repeatMode
            )
        }
    }

    private fun Track.toMediaItem(): MediaItem {
        val uri = if (mediaUri.startsWith("/")) {
            Uri.fromFile(File(mediaUri))
        } else {
            Uri.parse(mediaUri)
        }

        val extras = Bundle().apply {
            putString("source", source.name)
            putString("artworkUrl", artworkUrl)
        }

        val metadata = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(album)
            .setArtworkUri(if (artworkUrl.isNotBlank()) Uri.parse(artworkUrl) else null)
            .setExtras(extras)
            .build()

        return MediaItem.Builder()
            .setMediaId(id)
            .setUri(uri)
            .setMediaMetadata(metadata)
            .build()
    }

    private fun MediaItem.toFallbackTrack(): Track {
        val meta = mediaMetadata
        return Track(
            id = mediaId,
            title = meta.title?.toString() ?: "Unknown Track",
            artist = meta.artist?.toString() ?: "Unknown Artist",
            album = meta.albumTitle?.toString() ?: "",
            artworkUrl = meta.artworkUri?.toString().orEmpty(),
            mediaUri = localConfiguration?.uri?.toString().orEmpty(),
            source = TrackSource.LOCAL
        )
    }

    fun release() {
        progressJob?.cancel()
        mediaController?.removeListener(playerListener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        mediaController = null
    }
}
