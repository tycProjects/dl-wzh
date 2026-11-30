package com.mayaai.assistant.elevenlabs

import com.mayaai.assistant.network.ApiErrorClassifier
import com.mayaai.assistant.network.ApiResult
import com.mayaai.assistant.network.MayaError
import com.mayaai.assistant.network.NetworkMonitor
import com.mayaai.assistant.security.CredentialsRepository
import com.mayaai.assistant.settings.AppSettings
import java.io.File
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * Real ElevenLabs TTS. The Voice ID saved in Settings is used for every generated response.
 * Audio is written to a temp file in the cache dir and deleted by the caller after playback.
 */
class ElevenLabsRepository(
    private val api: ElevenLabsApiService,
    private val credentials: CredentialsRepository,
    private val settings: AppSettings,
    private val network: NetworkMonitor,
    private val cacheDir: File,
) {
    fun isConfigured(): Boolean = credentials.elevenKey() != null && credentials.voiceId() != null

    /**
     * Synthesises [text]. [keyOverride]/[voiceOverride] let Settings test values before saving;
     * normal conversation always passes null and therefore uses the saved key and Voice ID.
     */
    suspend fun synthesize(
        text: String,
        keyOverride: String? = null,
        voiceOverride: String? = null,
    ): ApiResult<File> {
        val key = keyOverride?.trim()?.takeIf { it.isNotEmpty() } ?: credentials.elevenKey()
        val voiceId = voiceOverride?.trim()?.takeIf { it.isNotEmpty() } ?: credentials.voiceId()
        if (key == null || voiceId == null) return ApiResult.Failure(MayaError.ElevenMissingCredentials())
        if (!VOICE_ID_PATTERN.matches(voiceId)) return ApiResult.Failure(MayaError.ElevenInvalidVoice())
        if (text.isBlank()) return ApiResult.Failure(MayaError.ElevenUnavailable("nothing to speak"))
        if (!network.isOnline()) return ApiResult.Failure(MayaError.Offline())

        val body = TtsRequest(text = text.take(MAX_CHARS), modelId = settings.value.elevenModelId)
        var attempt = 0
        while (true) {
            attempt++
            val outcome: ApiResult<File> = try {
                val resp = api.synthesize(voiceId, key, "audio/mpeg", OUTPUT_FORMAT, body)
                if (resp.isSuccessful) {
                    val payload = resp.body()
                    if (payload == null) {
                        ApiResult.Failure(MayaError.ElevenUnavailable("empty audio"))
                    } else {
                        saveAudio(payload)
                    }
                } else {
                    ApiResult.Failure(ApiErrorClassifier.elevenLabs(resp.code(), resp.errorBody()?.string()))
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                ApiResult.Failure(ApiErrorClassifier.fromThrowable(t, ApiErrorClassifier.Service.ELEVENLABS))
            }
            val retry = outcome is ApiResult.Failure && outcome.error.retryable && attempt <= MAX_RETRIES
            if (!retry) return outcome
            delay(RETRY_DELAY_MS * attempt)
        }
    }

    private suspend fun saveAudio(payload: okhttp3.ResponseBody): ApiResult<File> = withContext(Dispatchers.IO) {
        try {
            cacheDir.mkdirs()
            cacheDir.listFiles { f -> f.name.startsWith(FILE_PREFIX) }?.forEach { it.delete() }
            val file = File.createTempFile(FILE_PREFIX, ".mp3", cacheDir)
            payload.use { p ->
                p.byteStream().use { input -> file.outputStream().use { out -> input.copyTo(out) } }
            }
            if (file.length() < MIN_AUDIO_BYTES) {
                file.delete()
                ApiResult.Failure(MayaError.ElevenUnavailable("audio response was empty"))
            } else {
                ApiResult.Success(file)
            }
        } catch (e: java.io.IOException) {
            ApiResult.Failure(MayaError.ElevenUnavailable("could not read audio"))
        }
    }

    private companion object {
        const val OUTPUT_FORMAT = "mp3_44100_128"
        const val FILE_PREFIX = "maya_tts_"
        const val MAX_CHARS = 4000
        const val MIN_AUDIO_BYTES = 200L
        const val MAX_RETRIES = 1
        const val RETRY_DELAY_MS = 800L
        val VOICE_ID_PATTERN = Regex("^[A-Za-z0-9_-]{6,64}\$")
    }
}
