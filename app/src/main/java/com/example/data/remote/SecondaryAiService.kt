package com.example.data.remote

import android.graphics.Bitmap
import android.util.Base64
import android.util.Log
import com.example.core.GuardrailsEngine
import com.example.data.model.ChatMessage
import com.example.data.model.SecondaryAiConfig
import com.example.data.model.SecondaryApiProtocol
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit

private const val TAG = "SecondaryAiService"
private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

data class ConnectionTestResult(
    val success: Boolean,
    val latencyMs: Long,
    val summary: String
)

class SecondaryAiService {
    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    fun streamChatResponse(
        config: SecondaryAiConfig,
        systemInstruction: String,
        history: List<ChatMessage>,
        userPrompt: String,
        attachedImage: Bitmap? = null
    ): Flow<String> = flow {
        require(config.apiKey.isNotBlank()) {
            "Secondary AI API key is not configured. Open the Engines tab to connect your key."
        }
        val validatedBaseUrl = GuardrailsEngine.validateExternalEndpointUrl(config.baseUrl)
            .getOrThrow()

        if (config.providerPreset.protocol == SecondaryApiProtocol.ANTHROPIC) {
            val fullText = executeAnthropicRequest(
                config = config.copy(baseUrl = validatedBaseUrl),
                systemInstruction = systemInstruction,
                history = history,
                userPrompt = userPrompt,
                attachedImage = attachedImage,
                onChunk = { accumulated -> emit(accumulated) }
            )
            if (fullText.isBlank()) {
                throw IllegalStateException("Secondary AI returned an empty response.")
            }
        } else {
            val fullText = executeOpenAiCompatibleStream(
                config = config.copy(baseUrl = validatedBaseUrl),
                systemInstruction = systemInstruction,
                history = history,
                userPrompt = userPrompt,
                attachedImage = attachedImage,
                onChunk = { accumulated -> emit(accumulated) }
            )
            if (fullText.isBlank()) {
                throw IllegalStateException("Secondary AI returned an empty response.")
            }
        }
    }.flowOn(Dispatchers.IO)

    suspend fun generateSingleText(
        config: SecondaryAiConfig,
        systemInstruction: String,
        prompt: String
    ): String = withContext(Dispatchers.IO) {
        var finalText = ""
        streamChatResponse(
            config = config,
            systemInstruction = systemInstruction,
            history = emptyList(),
            userPrompt = prompt,
            attachedImage = null
        ).collect { accumulated ->
            finalText = accumulated
        }
        finalText
    }

    suspend fun testConnection(config: SecondaryAiConfig): ConnectionTestResult =
        withContext(Dispatchers.IO) {
            val started = System.currentTimeMillis()
            try {
                if (config.apiKey.isBlank()) {
                    return@withContext ConnectionTestResult(
                        success = false,
                        latencyMs = 0L,
                        summary = "Enter your secondary AI API key first."
                    )
                }
                val validatedBaseUrl = GuardrailsEngine.validateExternalEndpointUrl(config.baseUrl)
                    .getOrElse { err ->
                        return@withContext ConnectionTestResult(
                            success = false,
                            latencyMs = 0L,
                            summary = err.message ?: "Invalid HTTPS endpoint URL."
                        )
                    }

                withTimeout(25_000L) {
                    val reply = if (config.providerPreset.protocol == SecondaryApiProtocol.ANTHROPIC) {
                        executeAnthropicRequest(
                            config = config.copy(baseUrl = validatedBaseUrl),
                            systemInstruction = "Reply with only OK.",
                            history = emptyList(),
                            userPrompt = "Ping",
                            attachedImage = null,
                            maxTokens = 16,
                            onChunk = {}
                        )
                    } else {
                        executeOpenAiCompatibleStream(
                            config = config.copy(baseUrl = validatedBaseUrl),
                            systemInstruction = "Reply with only OK.",
                            history = emptyList(),
                            userPrompt = "Ping",
                            attachedImage = null,
                            maxTokens = 16,
                            onChunk = {}
                        )
                    }
                    val elapsed = (System.currentTimeMillis() - started).coerceAtLeast(1L)
                    ConnectionTestResult(
                        success = true,
                        latencyMs = elapsed,
                        summary = "Connected to ${config.providerPreset.displayName} (${config.modelName}) in ${elapsed}ms: ${reply.take(40)}"
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val elapsed = (System.currentTimeMillis() - started).coerceAtLeast(1L)
                Log.e(TAG, "Secondary AI connection test failed", e)
                ConnectionTestResult(
                    success = false,
                    latencyMs = elapsed,
                    summary = e.localizedMessage ?: "Connection failed."
                )
            }
        }

    private suspend fun executeOpenAiCompatibleStream(
        config: SecondaryAiConfig,
        systemInstruction: String,
        history: List<ChatMessage>,
        userPrompt: String,
        attachedImage: Bitmap?,
        maxTokens: Int = 2048,
        onChunk: suspend (String) -> Unit
    ): String {
        val url = if (config.baseUrl.endsWith("/chat/completions")) {
            config.baseUrl
        } else {
            "${config.baseUrl}/chat/completions"
        }

        val messagesArray = JSONArray()
        if (systemInstruction.isNotBlank()) {
            messagesArray.put(
                JSONObject().apply {
                    put("role", "system")
                    put("content", systemInstruction)
                }
            )
        }
        history.takeLast(12).forEach { msg ->
            if (msg.role == "user" || msg.role == "assistant") {
                messagesArray.put(
                    JSONObject().apply {
                        put("role", msg.role)
                        put("content", msg.content)
                    }
                )
            }
        }

        if (attachedImage != null) {
            val b64 = bitmapToJpegBase64(attachedImage)
            val contentParts = JSONArray().apply {
                put(JSONObject().apply {
                    put("type", "text")
                    put("text", userPrompt)
                })
                put(JSONObject().apply {
                    put("type", "image_url")
                    put("image_url", JSONObject().apply {
                        put("url", "data:image/jpeg;base64,$b64")
                    })
                })
            }
            messagesArray.put(JSONObject().apply {
                put("role", "user")
                put("content", contentParts)
            })
        } else {
            messagesArray.put(JSONObject().apply {
                put("role", "user")
                put("content", userPrompt)
            })
        }

        val payload = JSONObject().apply {
            put("model", config.modelName)
            put("messages", messagesArray)
            put("temperature", config.temperature.toDouble())
            put("max_tokens", maxTokens)
            put("stream", true)
        }

        val request = Request.Builder()
            .url(url)
            .addHeader("Authorization", "Bearer ${config.apiKey}")
            .addHeader("Content-Type", "application/json")
            .addHeader("Accept", "text/event-stream")
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()

        val accumulated = StringBuilder()
        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                val errBody = response.body?.string()?.take(400).orEmpty()
                val parsedMsg = extractApiErrorMessage(errBody)
                throw IllegalStateException("HTTP ${response.code}: $parsedMsg")
            }

            val body = response.body
                ?: throw IllegalStateException("Empty response body from secondary AI.")

            val contentType = response.header("Content-Type").orEmpty()
            if (!contentType.contains("text/event-stream", ignoreCase = true)) {
                val raw = body.string()
                val json = JSONObject(raw)
                val text = json.optJSONArray("choices")
                    ?.optJSONObject(0)
                    ?.optJSONObject("message")
                    ?.optString("content")
                    .orEmpty()
                accumulated.append(text)
                if (accumulated.isNotEmpty()) {
                    onChunk(accumulated.toString())
                }
                return accumulated.toString()
            }

            val reader = body.charStream().buffered()
            var line: String?
            while (reader.readLine().also { line = it } != null) {
                val trimmed = line?.trim().orEmpty()
                if (!trimmed.startsWith("data:")) continue
                val dataStr = trimmed.removePrefix("data:").trim()
                if (dataStr == "[DONE]" || dataStr.isEmpty()) continue
                try {
                    val eventJson = JSONObject(dataStr)
                    val delta = eventJson.optJSONArray("choices")
                        ?.optJSONObject(0)
                        ?.optJSONObject("delta")
                    val contentPiece = delta?.optString("content").orEmpty()
                    if (contentPiece.isNotEmpty()) {
                        accumulated.append(contentPiece)
                        onChunk(accumulated.toString())
                    }
                } catch (_: Exception) {
                    // Ignore non-JSON keepalive comments
                }
            }
        }
        return accumulated.toString()
    }

    private suspend fun executeAnthropicRequest(
        config: SecondaryAiConfig,
        systemInstruction: String,
        history: List<ChatMessage>,
        userPrompt: String,
        attachedImage: Bitmap?,
        maxTokens: Int = 2048,
        onChunk: suspend (String) -> Unit
    ): String {
        val url = if (config.baseUrl.endsWith("/messages")) {
            config.baseUrl
        } else {
            "${config.baseUrl}/messages"
        }

        val messagesArray = JSONArray()
        history.takeLast(12).forEach { msg ->
            if (msg.role == "user" || msg.role == "assistant") {
                messagesArray.put(JSONObject().apply {
                    put("role", msg.role)
                    put("content", msg.content)
                })
            }
        }
        if (attachedImage != null) {
            val b64 = bitmapToJpegBase64(attachedImage)
            val contentParts = JSONArray().apply {
                put(JSONObject().apply {
                    put("type", "image")
                    put("source", JSONObject().apply {
                        put("type", "base64")
                        put("media_type", "image/jpeg")
                        put("data", b64)
                    })
                })
                put(JSONObject().apply {
                    put("type", "text")
                    put("text", userPrompt)
                })
            }
            messagesArray.put(JSONObject().apply {
                put("role", "user")
                put("content", contentParts)
            })
        } else {
            messagesArray.put(JSONObject().apply {
                put("role", "user")
                put("content", userPrompt)
            })
        }

        val payload = JSONObject().apply {
            put("model", config.modelName)
            put("max_tokens", maxTokens)
            if (systemInstruction.isNotBlank()) {
                put("system", systemInstruction)
            }
            put("temperature", config.temperature.toDouble().coerceIn(0.0, 1.0))
            put("messages", messagesArray)
            put("stream", true)
        }

        val request = Request.Builder()
            .url(url)
            .addHeader("x-api-key", config.apiKey)
            .addHeader("anthropic-version", "2023-06-01")
            .addHeader("Content-Type", "application/json")
            .addHeader("Accept", "text/event-stream")
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()

        val accumulated = StringBuilder()
        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                val errBody = response.body?.string()?.take(400).orEmpty()
                val parsedMsg = extractApiErrorMessage(errBody)
                throw IllegalStateException("HTTP ${response.code}: $parsedMsg")
            }

            val body = response.body
                ?: throw IllegalStateException("Empty response body from Anthropic API.")

            val reader = body.charStream().buffered()
            var line: String?
            while (reader.readLine().also { line = it } != null) {
                val trimmed = line?.trim().orEmpty()
                if (!trimmed.startsWith("data:")) continue
                val dataStr = trimmed.removePrefix("data:").trim()
                if (dataStr.isEmpty()) continue
                try {
                    val eventJson = JSONObject(dataStr)
                    if (eventJson.optString("type") == "content_block_delta") {
                        val textPiece = eventJson.optJSONObject("delta")
                            ?.optString("text")
                            .orEmpty()
                        if (textPiece.isNotEmpty()) {
                            accumulated.append(textPiece)
                            onChunk(accumulated.toString())
                        }
                    }
                } catch (_: Exception) {
                    // Ignore keepalive frames
                }
            }
        }
        return accumulated.toString()
    }

    private fun extractApiErrorMessage(raw: String): String {
        if (raw.isBlank()) return "Provider rejected request. Verify your API key, endpoint URL, and model ID."
        return try {
            val json = JSONObject(raw)
            json.optJSONObject("error")?.optString("message")?.ifBlank { null }
                ?: json.optString("message").ifBlank { null }
                ?: raw
        } catch (_: Exception) {
            raw
        }
    }

    private fun bitmapToJpegBase64(bitmap: Bitmap): String {
        val maxDim = 1024
        val scaled = if (bitmap.width > maxDim || bitmap.height > maxDim) {
            val ratio = minOf(maxDim.toFloat() / bitmap.width, maxDim.toFloat() / bitmap.height)
            Bitmap.createScaledBitmap(
                bitmap,
                (bitmap.width * ratio).toInt().coerceAtLeast(1),
                (bitmap.height * ratio).toInt().coerceAtLeast(1),
                true
            )
        } else {
            bitmap
        }
        val stream = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 82, stream)
        return Base64.encodeToString(stream.toByteArray(), Base64.NO_WRAP)
    }
}
