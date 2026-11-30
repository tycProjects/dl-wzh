package com.example.media

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.CompositionPlayer
import com.example.model.VideoProject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(UnstableApi::class)
class PlayerSessionManager(
    private val context: Context,
    private val scope: CoroutineScope,
    private val onIsPlayingChanged: (Boolean) -> Unit,
    private val onPositionChanged: (Long) -> Unit,
    private val onError: (String?) -> Unit
) {
    private var player: CompositionPlayer? = null
    private var pollingJob: Job? = null
    private var buildJob: Job? = null
    private var lastProject: VideoProject? = null
    private var triedFallback = false

    fun ensurePlayer(): CompositionPlayer {
        player?.let { return it }
        val created = CompositionPlayer.Builder(context).build().apply {
            repeatMode = Player.REPEAT_MODE_ALL
            addListener(object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    onIsPlayingChanged(isPlaying)
                }

                override fun onPlayerError(error: PlaybackException) {
                    onIsPlayingChanged(false)
                    val proj = lastProject
                    if (!triedFallback && proj != null && proj.clips.isNotEmpty()) {
                        triedFallback = true
                        rebuild(proj, resumePositionMs = currentPosition.coerceAtLeast(0L), autoPlay = false, safeFallback = true)
                    } else {
                        onError("প্রিভিউ লোড করতে সমস্যা: ${error.localizedMessage ?: "ডিভাইসফরম্যাটত্রুটি"}")
                    }
                }
            })
        }
        player = created
        startPolling()
        return created
    }

    fun rebuild(
        project: VideoProject,
        resumePositionMs: Long,
        autoPlay: Boolean,
        safeFallback: Boolean = false
    ) {
        lastProject = project
        if (!safeFallback) triedFallback = false

        val activePlayer = player ?: return
        if (project.clips.isEmpty()) {
            buildJob?.cancel()
            runCatching {
                activePlayer.stop()
                activePlayer.clearMediaItems()
            }
            onIsPlayingChanged(false)
            onPositionChanged(0L)
            return
        }

        buildJob?.cancel()
        buildJob = scope.launch {
            val composition = withContext(Dispatchers.IO) {
                runCatching {
                    CompositionBuilder.buildComposition(
                        context = context,
                        project = project,
                        forExport = false,
                        safeFallbackMode = safeFallback
                    )
                }.getOrNull()
            }
            if (composition == null) {
                onError("ক্লিপ ফাইল পাওয়া যায়নি")
                return@launch
            }
            val safeResume = resumePositionMs.coerceIn(0L, project.totalDurationMs.coerceAtLeast(1L) - 1L)
            try {
                activePlayer.setComposition(composition)
                activePlayer.prepare()
                if (safeResume > 0L) {
                    activePlayer.seekTo(safeResume)
                }
                if (autoPlay) {
                    activePlayer.play()
                }
                onError(null)
            } catch (e: Throwable) {
                if (!safeFallback) {
                    triedFallback = true
                    rebuild(project, resumePositionMs, autoPlay = false, safeFallback = true)
                } else {
                    onError(e.localizedMessage ?: "প্রিভিউ প্লেয়ার চালু করা যায়নি")
                }
            }
        }
    }

    fun togglePlayPause(project: VideoProject, currentPositionMs: Long) {
        val activePlayer = player ?: return
        if (project.clips.isEmpty()) return
        if (activePlayer.isPlaying) {
            activePlayer.pause()
        } else {
            if (activePlayer.playbackState == Player.STATE_ENDED || activePlayer.playbackState == Player.STATE_IDLE) {
                if (activePlayer.playbackState == Player.STATE_IDLE) {
                    rebuild(project, currentPositionMs, autoPlay = true)
                    return
                }
                activePlayer.seekTo(0L)
            }
            activePlayer.play()
        }
    }

    fun pause() {
        runCatching { player?.pause() }
    }

    fun seekTo(positionMs: Long, totalDurationMs: Long) {
        val clamped = positionMs.coerceIn(0L, totalDurationMs.coerceAtLeast(0L))
        runCatching { player?.seekTo(clamped) }
        onPositionChanged(clamped)
    }

    fun release() {
        buildJob?.cancel()
        pollingJob?.cancel()
        pollingJob = null
        runCatching { player?.release() }
        player = null
    }

    private fun startPolling() {
        pollingJob?.cancel()
        pollingJob = scope.launch {
            while (isActive) {
                val p = player
                if (p != null && (lastProject?.clips?.isNotEmpty() == true)) {
                    val pos = runCatching { p.currentPosition.coerceAtLeast(0L) }.getOrDefault(0L)
                    onPositionChanged(pos)
                }
                delay(75L)
            }
        }
    }
}
