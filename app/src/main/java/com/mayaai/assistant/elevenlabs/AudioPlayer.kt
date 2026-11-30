package com.mayaai.assistant.elevenlabs

import android.media.AudioAttributes
import android.media.MediaPlayer
import com.mayaai.assistant.network.MayaError
import com.mayaai.assistant.network.MayaException
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Plays a single audio file at a time. play() suspends until playback ends, is stopped, or fails. */
@Singleton
class AudioPlayer @Inject constructor() {

    private var player: MediaPlayer? = null
    private var activeContinuation: CancellableContinuation<Unit>? = null

    suspend fun play(file: File) = withContext(Dispatchers.Main.immediate) {
        stop()
        suspendCancellableCoroutine<Unit> { cont ->
            val mp = MediaPlayer()
            player = mp
            activeContinuation = cont
            fun finish(error: MayaException?) {
                releasePlayer(mp)
                if (activeContinuation === cont) activeContinuation = null
                if (cont.isActive) {
                    if (error == null) cont.resume(Unit) else cont.resumeWithException(error)
                }
            }
            try {
                mp.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                mp.setDataSource(file.absolutePath)
                mp.setOnPreparedListener { it.start() }
                mp.setOnCompletionListener { finish(null) }
                mp.setOnErrorListener { _, what, extra ->
                    finish(MayaException(MayaError.AudioPlayback("MediaPlayer error $what/$extra")))
                    true
                }
                mp.prepareAsync()
            } catch (e: Exception) {
                finish(MayaException(MayaError.AudioPlayback(e.javaClass.simpleName), e))
            }
            cont.invokeOnCancellation { releasePlayer(mp) }
        }
    }

    /** Pauses if currently playing. @return true if playback was paused. */
    fun pause(): Boolean {
        val p = player ?: return false
        return try {
            if (p.isPlaying) {
                p.pause()
                true
            } else false
        } catch (e: IllegalStateException) {
            false
        }
    }

    fun resume(): Boolean {
        val p = player ?: return false
        return try {
            p.start()
            true
        } catch (e: IllegalStateException) {
            false
        }
    }

    /** Stops immediately; a suspended play() call returns normally. */
    fun stop() {
        val mp = player
        val cont = activeContinuation
        activeContinuation = null
        if (mp != null) releasePlayer(mp)
        if (cont != null && cont.isActive) cont.resume(Unit)
    }

    @Synchronized
    private fun releasePlayer(mp: MediaPlayer) {
        if (player === mp) player = null
        try {
            mp.setOnCompletionListener(null)
            mp.setOnErrorListener(null)
            mp.reset()
        } catch (_: Exception) {
        }
        try {
            mp.release()
        } catch (_: Exception) {
        }
    }
}
