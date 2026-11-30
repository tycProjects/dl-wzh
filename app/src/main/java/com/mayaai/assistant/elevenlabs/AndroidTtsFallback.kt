package com.mayaai.assistant.elevenlabs

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.mayaai.assistant.network.MayaError
import com.mayaai.assistant.network.MayaException
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.util.Locale
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Android's built-in TextToSpeech. Used ONLY as a clearly labelled fallback when ElevenLabs is unavailable
 * and the user has allowed the fallback in Settings.
 */
@Singleton
class AndroidTtsFallback @Inject constructor(@ApplicationContext private val context: Context) {

    private var tts: TextToSpeech? = null
    private var ready = false

    private suspend fun ensureReady(): TextToSpeech? = withContext(Dispatchers.Main.immediate) {
        if (ready) return@withContext tts
        suspendCancellableCoroutine<TextToSpeech?> { cont ->
            var created: TextToSpeech? = null
            created = TextToSpeech(context) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    tts = created
                    ready = true
                    if (cont.isActive) cont.resume(created)
                } else {
                    created?.shutdown()
                    if (cont.isActive) cont.resume(null)
                }
            }
            cont.invokeOnCancellation { created?.shutdown() }
        }
    }

    suspend fun speak(text: String, languageTag: String) {
        val engine = ensureReady() ?: throw MayaException(MayaError.AudioPlayback("Android TTS unavailable"))
        engine.language = Locale.forLanguageTag(languageTag)
        suspendCancellableCoroutine<Unit> { cont ->
            engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) = Unit
                override fun onDone(utteranceId: String?) {
                    if (cont.isActive) cont.resume(Unit)
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    if (cont.isActive) cont.resumeWithException(MayaException(MayaError.AudioPlayback("Android TTS error")))
                }

                override fun onError(utteranceId: String?, errorCode: Int) {
                    if (cont.isActive) cont.resumeWithException(MayaException(MayaError.AudioPlayback("Android TTS error $errorCode")))
                }
            })
            cont.invokeOnCancellation { engine.stop() }
            val result = engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, UUID.randomUUID().toString())
            if (result != TextToSpeech.SUCCESS && cont.isActive) {
                cont.resumeWithException(MayaException(MayaError.AudioPlayback("Android TTS refused text")))
            }
        }
    }

    fun stop() {
        tts?.stop()
    }
}
