package com.mayaai.assistant.voice

import com.mayaai.assistant.elevenlabs.AndroidTtsFallback
import com.mayaai.assistant.elevenlabs.AudioPlayer
import com.mayaai.assistant.elevenlabs.ElevenLabsRepository
import com.mayaai.assistant.network.ApiResult
import com.mayaai.assistant.network.MayaError
import com.mayaai.assistant.network.toMayaError
import com.mayaai.assistant.settings.AppSettings
import com.mayaai.assistant.utils.TextCleaner
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException

sealed interface SpeakOutcome {
    /** Spoken with the configured ElevenLabs voice. */
    data object ElevenLabs : SpeakOutcome

    /** ElevenLabs failed ([reason]); Android's built-in voice was used because the fallback is enabled. */
    data class Fallback(val reason: MayaError) : SpeakOutcome

    /** Nothing was spoken ([reason]); the reply is still shown as text. */
    data class Failed(val reason: MayaError) : SpeakOutcome
}

/** Single entry point for speaking text: ElevenLabs first, optional clearly-flagged Android TTS fallback. */
@Singleton
class SpeechOutput @Inject constructor(
    private val elevenLabs: ElevenLabsRepository,
    private val player: AudioPlayer,
    private val fallback: AndroidTtsFallback,
    private val settings: AppSettings,
) {
    suspend fun speak(text: String): SpeakOutcome {
        val clean = TextCleaner.forSpeech(text)
        if (clean.isEmpty()) return SpeakOutcome.ElevenLabs

        var failure: MayaError
        when (val synth = elevenLabs.synthesize(clean)) {
            is ApiResult.Success -> {
                val file = synth.value
                try {
                    player.play(file)
                    return SpeakOutcome.ElevenLabs
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    failure = e.toMayaError()
                } finally {
                    file.delete()
                }
            }
            is ApiResult.Failure -> failure = synth.error
        }

        if (!settings.value.fallbackTtsEnabled) return SpeakOutcome.Failed(failure)
        return try {
            fallback.speak(clean, settings.value.speechLanguage)
            SpeakOutcome.Fallback(failure)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            SpeakOutcome.Failed(failure)
        }
    }

    fun pause(): Boolean = player.pause()
    fun resume(): Boolean = player.resume()

    fun stop() {
        player.stop()
        fallback.stop()
    }
}
