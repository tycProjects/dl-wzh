package com.example.data

import android.content.Context
import android.media.MediaPlayer
import com.example.domain.model.ElevenLabsVoiceOption
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

interface ElevenLabsService {
    suspend fun testConnection(apiKey: String): Result<List<ElevenLabsVoiceOption>>
    suspend fun speakText(apiKey: String, voiceId: String, text: String): Result<Unit>
    fun stopPlayback()
}

class OkHttpElevenLabsService(
    private val context: Context,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build(),
) : ElevenLabsService {

    private val json = Json { ignoreUnknownKeys = true }
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private var activePlayer: MediaPlayer? = null

    override suspend fun testConnection(apiKey: String): Result<List<ElevenLabsVoiceOption>> =
        withContext(Dispatchers.IO) {
            val cleanKey = apiKey.trim()
            if (cleanKey.isEmpty()) {
                return@withContext Result.failure(IllegalArgumentException("ElevenLabs API key is empty."))
            }
            try {
                val request = Request.Builder()
                    .url("https://api.elevenlabs.io/v1/voices")
                    .addHeader("xi-api-key", cleanKey)
                    .get()
                    .build()

                client.newCall(request).execute().use { response ->
                    val body = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        val message = extractErrorMessage(body) ?: "HTTP ${response.code}"
                        return@withContext Result.failure(IllegalStateException("ElevenLabs check failed: $message"))
                    }
                    val root = json.parseToJsonElement(body).jsonObject
                    val voices = root["voices"]?.jsonArray?.mapNotNull { el ->
                        val obj = el.jsonObject
                        val id = obj["voice_id"]?.jsonPrimitive?.content ?: return@mapNotNull null
                        val name = obj["name"]?.jsonPrimitive?.content ?: id
                        val category = obj["category"]?.jsonPrimitive?.content ?: "voice"
                        ElevenLabsVoiceOption(id = id, name = name, description = category)
                    }.orEmpty()
                    Result.success(voices)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(IllegalStateException(e.localizedMessage ?: "Network error contacting ElevenLabs."))
            }
        }

    override suspend fun speakText(apiKey: String, voiceId: String, text: String): Result<Unit> {
        val cleanKey = apiKey.trim()
        val cleanVoice = voiceId.trim()
        val cleanText = text.trim()
        if (cleanKey.isEmpty() || cleanVoice.isEmpty()) {
            return Result.failure(IllegalArgumentException("ElevenLabs API key or Voice ID is missing."))
        }
        if (cleanText.isEmpty()) {
            return Result.success(Unit)
        }

        val audioFileResult = withContext(Dispatchers.IO) {
            try {
                val payload = buildJsonObject {
                    put("text", cleanText.take(1500))
                    put("model_id", "eleven_multilingual_v2")
                }.toString()

                val request = Request.Builder()
                    .url("https://api.elevenlabs.io/v1/text-to-speech/$cleanVoice")
                    .addHeader("xi-api-key", cleanKey)
                    .addHeader("Accept", "audio/mpeg")
                    .post(payload.toRequestBody(jsonMediaType))
                    .build()

                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        val errBody = response.body?.string().orEmpty()
                        val message = extractErrorMessage(errBody) ?: "HTTP ${response.code}"
                        return@withContext Result.failure(IllegalStateException("ElevenLabs TTS error: $message"))
                    }
                    val bytes = response.body?.bytes()
                        ?: return@withContext Result.failure(IllegalStateException("Empty audio response from ElevenLabs."))

                    val tempFile = File.createTempFile("jarvis_tts_", ".mp3", context.cacheDir)
                    tempFile.writeBytes(bytes)
                    Result.success(tempFile)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(IllegalStateException(e.localizedMessage ?: "Failed to synthesize speech."))
            }
        }

        val tempFile = audioFileResult.getOrElse { return Result.failure(it) }

        return try {
            playMp3File(tempFile)
            Result.success(Unit)
        } catch (e: CancellationException) {
            stopPlayback()
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(e.localizedMessage ?: "Audio playback failed."))
        } finally {
            runCatching { tempFile.delete() }
        }
    }

    private suspend fun playMp3File(file: File) = withContext(Dispatchers.Main) {
        stopPlayback()
        suspendCancellableCoroutine<Unit> { cont ->
            val player = MediaPlayer()
            activePlayer = player
            player.setOnCompletionListener {
                runCatching { it.release() }
                if (activePlayer === it) activePlayer = null
                if (cont.isActive) cont.resume(Unit)
            }
            player.setOnErrorListener { mp, what, extra ->
                runCatching { mp.release() }
                if (activePlayer === mp) activePlayer = null
                if (cont.isActive) {
                    cont.resume(Unit)
                }
                true
            }
            cont.invokeOnCancellation {
                runCatching {
                    if (player.isPlaying) player.stop()
                    player.release()
                }
                if (activePlayer === player) activePlayer = null
            }
            player.setDataSource(file.absolutePath)
            player.prepare()
            player.start()
        }
    }

    override fun stopPlayback() {
        runCatching {
            activePlayer?.let { player ->
                if (player.isPlaying) player.stop()
                player.release()
            }
        }
        activePlayer = null
    }

    private fun extractErrorMessage(rawBody: String): String? {
        return runCatching {
            val root = json.parseToJsonElement(rawBody).jsonObject
            root["detail"]?.let { detail ->
                if (detail is kotlinx.serialization.json.JsonObject) {
                    detail["message"]?.jsonPrimitive?.content
                } else {
                    detail.jsonPrimitive.content
                }
            }
        }.getOrNull()
    }
}
