package com.example.alarm

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import com.example.R
import com.example.domain.model.AlarmSoundSource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * In-app audio preview controller for the bundled uploaded Adhan (R.raw.uploaded_azan)
 * or optional standard system alarm sound. Prevents overlapping playback.
 */
object AdhanPreviewPlayer {
    private var mediaPlayer: MediaPlayer? = null
    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _activePreviewId = MutableStateFlow<String?>(null)
    val activePreviewId: StateFlow<String?> = _activePreviewId.asStateFlow()

    fun togglePreview(
        context: Context,
        previewId: String,
        soundSource: AlarmSoundSource,
        volumePercent: Int = 90
    ) {
        if (_isPlaying.value && _activePreviewId.value == previewId) {
            stopPreview()
            return
        }
        stopPreview()

        runCatching {
            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                if (soundSource == AlarmSoundSource.UPLOADED_ADHAN) {
                    val afd = context.resources.openRawResourceFd(R.raw.uploaded_azan)
                    setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                    afd.close()
                } else {
                    val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                        ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                    setDataSource(context, uri)
                }
                val vol = (volumePercent.coerceIn(0, 100) / 100f)
                setVolume(vol, vol)
                setOnCompletionListener {
                    stopPreview()
                }
                prepare()
                start()
            }
            mediaPlayer = player
            _activePreviewId.value = previewId
            _isPlaying.value = true
        }.onFailure {
            stopPreview()
        }
    }

    fun stopPreview() {
        runCatching {
            mediaPlayer?.let {
                if (it.isPlaying) it.stop()
                it.release()
            }
        }
        mediaPlayer = null
        _isPlaying.value = false
        _activePreviewId.value = null
    }
}
