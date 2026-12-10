package com.example.player

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import com.example.data.local.SongEntity
import com.example.data.remote.CloudNetworkGuard
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class AlunAudioPlayer(
  private val context: Context,
  private val scope: CoroutineScope,
  private val onTrackCompleted: () -> Unit,
  private val onRemotePlaybackError: ((SongEntity) -> Unit)? = null,
  private val onDurationResolved: ((SongEntity, Long) -> Unit)? = null,
) {
  private var mediaPlayer: MediaPlayer? = null
  private var tickerJob: Job? = null
  private var isPrepared: Boolean = false
  private var pendingPlayAfterPrepare: Boolean = false
  private var currentLoadedSong: SongEntity? = null
  private var lastSeekUptimeMs: Long = 0L

  private val _isPlaying = MutableStateFlow(false)
  val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

  private val _isBuffering = MutableStateFlow(false)
  val isBuffering: StateFlow<Boolean> = _isBuffering.asStateFlow()

  private val _bufferingPercent = MutableStateFlow(0)
  val bufferingPercent: StateFlow<Int> = _bufferingPercent.asStateFlow()

  private val _isCloudStream = MutableStateFlow(false)
  val isCloudStream: StateFlow<Boolean> = _isCloudStream.asStateFlow()

  private val _positionMs = MutableStateFlow(0L)
  val positionMs: StateFlow<Long> = _positionMs.asStateFlow()

  private val _durationMs = MutableStateFlow(0L)
  val durationMs: StateFlow<Long> = _durationMs.asStateFlow()

  private val _errorMessage = MutableStateFlow<String?>(null)
  val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

  fun playSong(song: SongEntity, startPlaying: Boolean = true) {
    releaseMediaPlayer()
    _errorMessage.value = null
    _positionMs.value = 0L
    _bufferingPercent.value = 0
    currentLoadedSong = song

    try {
      val audioUri = song.audioUri
      val isRemoteUrl = CloudNetworkGuard.isSafeHttpUrl(audioUri)
      _isCloudStream.value = isRemoteUrl

      if (isRemoteUrl && !CloudNetworkGuard.isOnline(context)) {
        _isPlaying.value = false
        _isBuffering.value = false
        _durationMs.value =
          if (song.genre == "Radio" && song.durationMs == 0L) 0L
          else AudioSourcePolicy.resolveEffectiveDurationMs(audioUri, song.durationMs).takeIf { it > 0L } ?: 180_000L
        _errorMessage.value =
          "Tidak ada koneksi internet untuk streaming \"${song.title}\". Aktifkan Wi-Fi atau data seluler."
        return
      }

      val player =
        MediaPlayer().apply {
          setAudioAttributes(
            AudioAttributes.Builder()
              .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
              .setUsage(AudioAttributes.USAGE_MEDIA)
              .build()
          )
        }

      if (isRemoteUrl) {
        mediaPlayer = player
        isPrepared = false
        pendingPlayAfterPrepare = startPlaying
        _isPlaying.value = startPlaying
        _isBuffering.value = startPlaying
        _durationMs.value =
          if (song.genre == "Radio" && song.durationMs == 0L) 0L
          else AudioSourcePolicy.resolveEffectiveDurationMs(audioUri, song.durationMs).takeIf { it > 0L } ?: 180_000L
        attachListeners(player, song, isRemote = true)
        val headers = mapOf("User-Agent" to "Mozilla/5.0 (Linux; Android 14) AlunMusic/1.0")
        player.setDataSource(context, Uri.parse(audioUri), headers)
        player.prepareAsync()
        return
      }

      val loaded =
        when {
          !audioUri.isNullOrBlank() -> {
            player.setDataSource(context, Uri.parse(audioUri))
            player.prepare()
            true
          }
          !song.audioResName.isNullOrBlank() -> {
            val resId = context.resources.getIdentifier(song.audioResName, "raw", context.packageName)
            if (resId != 0) {
              val afd = context.resources.openRawResourceFd(resId)
              player.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
              afd.close()
              player.prepare()
              true
            } else {
              false
            }
          }
          else -> false
        }

      if (!loaded) {
        player.release()
        _durationMs.value = song.durationMs
        _isPlaying.value = false
        _isBuffering.value = false
        _errorMessage.value = "Sumber audio tidak tersedia untuk \"${song.title}\""
        return
      }

      mediaPlayer = player
      isPrepared = true
      pendingPlayAfterPrepare = false
      _isBuffering.value = false
      _bufferingPercent.value = 100
      val localActualDuration = player.duration.toLong().takeIf { it > 0L } ?: song.durationMs
      _durationMs.value = localActualDuration
      if (localActualDuration > 0L) {
        onDurationResolved?.invoke(song, localActualDuration)
      }
      attachListeners(player, song, isRemote = false)

      if (startPlaying) {
        player.start()
        _isPlaying.value = true
        startTicker()
      } else {
        _isPlaying.value = false
      }
    } catch (e: SecurityException) {
      releaseMediaPlayer()
      _isPlaying.value = false
      _durationMs.value = song.durationMs
      _errorMessage.value = "Izin akses audio lokal ditolak atau URL tidak aman."
    } catch (e: Exception) {
      releaseMediaPlayer()
      _isPlaying.value = false
      _durationMs.value = song.durationMs
      _errorMessage.value = "Gagal memutar lagu: ${e.localizedMessage ?: "Kendala jaringan atau audio"}"
    }
  }

  private fun attachListeners(player: MediaPlayer, song: SongEntity, isRemote: Boolean) {
    player.setOnPreparedListener { prepared ->
      if (mediaPlayer !== prepared) return@setOnPreparedListener
      isPrepared = true
      _isBuffering.value = false
      _errorMessage.value = null
      val actualDur = runCatching { prepared.duration.toLong() }.getOrDefault(0L)
      if (actualDur > 0L) {
        _durationMs.value = actualDur
        onDurationResolved?.invoke(song, actualDur)
      }
      if (pendingPlayAfterPrepare) {
        pendingPlayAfterPrepare = false
        try {
          prepared.start()
          _isPlaying.value = true
          startTicker()
        } catch (_: IllegalStateException) {
          _isPlaying.value = false
        }
      } else {
        _isPlaying.value = false
      }
    }
    player.setOnBufferingUpdateListener { mp, percent ->
      if (mediaPlayer !== mp) return@setOnBufferingUpdateListener
      _bufferingPercent.value = percent.coerceIn(0, 100)
    }
    player.setOnInfoListener { mp, what, _ ->
      if (mediaPlayer !== mp) return@setOnInfoListener false
      when (what) {
        MediaPlayer.MEDIA_INFO_BUFFERING_START -> {
          _isBuffering.value = true
          true
        }
        MediaPlayer.MEDIA_INFO_BUFFERING_END -> {
          _isBuffering.value = false
          true
        }
        else -> false
      }
    }
    player.setOnCompletionListener { completed ->
      if (mediaPlayer !== completed) return@setOnCompletionListener
      _isPlaying.value = false
      _isBuffering.value = false
      tickerJob?.cancel()
      onTrackCompleted()
    }
    player.setOnSeekCompleteListener { seeked ->
      if (mediaPlayer !== seeked) return@setOnSeekCompleteListener
      lastSeekUptimeMs = 0L
      runCatching { seeked.currentPosition.toLong() }.getOrNull()?.let { pos ->
        if (pos >= 0L) _positionMs.value = pos
      }
    }
    player.setOnErrorListener { errored, what, extra ->
      if (mediaPlayer !== errored) return@setOnErrorListener true
      releaseMediaPlayer()
      _isPlaying.value = false
      if (isRemote && onRemotePlaybackError != null) {
        onRemotePlaybackError.invoke(song)
      } else {
        _errorMessage.value = mapMediaError(song.title, what, extra)
      }
      true
    }
  }

  private fun mapMediaError(title: String, what: Int, extra: Int): String =
    when {
      extra == MediaPlayer.MEDIA_ERROR_TIMED_OUT ->
        "Streaming \"$title\" melebihi batas waktu. Periksa koneksi internet Anda."
      extra == MediaPlayer.MEDIA_ERROR_IO || what == MediaPlayer.MEDIA_ERROR_SERVER_DIED ->
        "Koneksi streaming \"$title\" terputus. Coba putar ulang sebentar lagi."
      extra == MediaPlayer.MEDIA_ERROR_UNSUPPORTED || extra == MediaPlayer.MEDIA_ERROR_MALFORMED ->
        "Format audio \"$title\" tidak didukung perangkat."
      else -> "Gagal memuat aliran audio untuk \"$title\"."
    }

  fun hasLoadedPlayer(): Boolean = mediaPlayer != null

  fun loadMetadataOnly(song: SongEntity) {
    loadSpotifyMetadataOnly(song)
  }

  fun loadSpotifyMetadataOnly(song: SongEntity) {
    releaseMediaPlayer()
    _errorMessage.value = null
    _isCloudStream.value = CloudNetworkGuard.isSafeHttpUrl(song.audioUri)
    _isPlaying.value = false
    _isBuffering.value = false
    _bufferingPercent.value = 0
    _positionMs.value = 0L
    _durationMs.value =
      if (song.genre == "Radio" && song.durationMs == 0L) 0L
      else AudioSourcePolicy.resolveEffectiveDurationMs(song.audioUri, song.durationMs).takeIf { it > 0L } ?: 180_000L
    currentLoadedSong = song
  }

  fun reportError(message: String) {
    _isPlaying.value = false
    _isBuffering.value = false
    _errorMessage.value = message
  }

  fun togglePlayPause(): Boolean {
    val player = mediaPlayer ?: return retryPlayback()
    if (!isPrepared) {
      pendingPlayAfterPrepare = !pendingPlayAfterPrepare
      _isPlaying.value = pendingPlayAfterPrepare
      _isBuffering.value = pendingPlayAfterPrepare
      return pendingPlayAfterPrepare
    }
    return try {
      if (player.isPlaying) {
        player.pause()
        _isPlaying.value = false
        tickerJob?.cancel()
        false
      } else {
        player.start()
        _isPlaying.value = true
        startTicker()
        true
      }
    } catch (_: IllegalStateException) {
      false
    }
  }

  fun pause() {
    pendingPlayAfterPrepare = false
    _isBuffering.value = false
    try {
      if (isPrepared && mediaPlayer?.isPlaying == true) {
        mediaPlayer?.pause()
      }
    } catch (_: IllegalStateException) {
    }
    _isPlaying.value = false
    tickerJob?.cancel()
  }

  fun seekTo(targetMs: Long) {
    val player = mediaPlayer ?: return
    if (!isPrepared) return
    val maxDuration = maxOf(_durationMs.value, runCatching { player.duration.toLong() }.getOrDefault(0L), 1L)
    if (_durationMs.value <= 0L && maxDuration > 1L) {
      _durationMs.value = maxDuration
    }
    val clamped = targetMs.coerceIn(0L, maxDuration)
    try {
      lastSeekUptimeMs = SystemClock.uptimeMillis()
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        player.seekTo(clamped, MediaPlayer.SEEK_CLOSEST)
      } else {
        player.seekTo(clamped.toInt())
      }
      _positionMs.value = clamped
    } catch (_: IllegalStateException) {
      lastSeekUptimeMs = 0L
    }
  }

  fun clearError() {
    _errorMessage.value = null
  }

  fun retryPlayback(): Boolean {
    val song = currentLoadedSong ?: return false
    playSong(song, startPlaying = true)
    return true
  }

  private fun startTicker() {
    tickerJob?.cancel()
    tickerJob =
      scope.launch {
        while (isActive) {
          val player = mediaPlayer
          if (player != null && isPrepared) {
            try {
              val dur = player.duration.toLong()
              if (dur > 0L && dur != _durationMs.value) {
                _durationMs.value = dur
              }
              val withinSeekGrace =
                lastSeekUptimeMs > 0L && (SystemClock.uptimeMillis() - lastSeekUptimeMs) < 280L
              if (player.isPlaying && !withinSeekGrace) {
                _positionMs.value = player.currentPosition.toLong()
              }
            } catch (_: IllegalStateException) {
            }
          }
          delay(80L)
        }
      }
  }

  private fun releaseMediaPlayer() {
    tickerJob?.cancel()
    tickerJob = null
    val playerToRelease = mediaPlayer
    val wasPrepared = isPrepared
    mediaPlayer = null
    isPrepared = false
    pendingPlayAfterPrepare = false
    _isBuffering.value = false
    _bufferingPercent.value = 0
    if (playerToRelease != null) {
      runCatching {
        playerToRelease.setOnPreparedListener(null)
        playerToRelease.setOnBufferingUpdateListener(null)
        playerToRelease.setOnInfoListener(null)
        playerToRelease.setOnSeekCompleteListener(null)
        playerToRelease.setOnCompletionListener(null)
        playerToRelease.setOnErrorListener(null)
      }
      // Never call stop() in Preparing (state 4) or non-started states; release() cleanly tears down any state.
      if (wasPrepared) {
        runCatching {
          if (playerToRelease.isPlaying) {
            playerToRelease.stop()
          }
        }
      }
      runCatching { playerToRelease.release() }
    }
  }

  fun release() {
    releaseMediaPlayer()
    currentLoadedSong = null
    _isPlaying.value = false
    _isCloudStream.value = false
    _positionMs.value = 0L
  }
}
