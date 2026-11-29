package com.example.data.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Base64
import android.util.Log
import com.example.domain.model.AiProviderType
import com.example.domain.model.AiStreamEvent
import com.example.domain.model.ChatRole
import com.example.domain.model.ConnectionStatus
import com.example.domain.model.ImageAspectRatio
import com.example.domain.model.ImageStylePreset
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.UUID
import java.util.concurrent.TimeUnit

/**
 * Supports both Google AI Studio keys (AIza...) and Vertex AI Express / Google Authorization keys (AQ....)
 * with automatic endpoint & compatible model resolution so valid Google keys connect seamlessly.
 */
class GeminiApiClient(private val context: Context) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private fun isNetworkConnected(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return true
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun streamChat(
        baseUrl: String,
        apiKey: String,
        model: String,
        systemPrompt: String,
        turns: List<ChatTurn>
    ): Flow<AiStreamEvent> = flow {
        if (!isNetworkConnected()) {
            emit(AiStreamEvent.Error("No internet connection. Please check your network and try again."))
            return@flow
        }
        val cleanKey = apiKey.trim()
        if (cleanKey.isBlank()) {
            emit(AiStreamEvent.Error("Google API Key is missing. Add it in API Settings."))
            return@flow
        }

        val endpoints = buildEndpointCandidates(baseUrl, cleanKey)
        val models = buildModelCandidates(model)
        val payload = buildChatPayload(systemPrompt, turns, maxOutputTokens = null)

        var lastError: String? = null
        try {
            for (endpoint in endpoints) {
                for (candidateModel in models) {
                    val url = "$endpoint/models/$candidateModel:streamGenerateContent?alt=sse"
                    val request = Request.Builder()
                        .url(url)
                        .addHeader("x-goog-api-key", cleanKey)
                        .addHeader("Content-Type", "application/json")
                        .addHeader("Accept", "text/event-stream")
                        .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
                        .build()

                    client.newCall(request).execute().use { response ->
                        if (!response.isSuccessful) {
                            val errBody = response.body?.string().orEmpty()
                            lastError = parseGeminiError(response.code, errBody, candidateModel, endpoint)
                            if (shouldTryNextCandidate(response.code)) {
                                return@use
                            } else {
                                emit(AiStreamEvent.Error(lastError!!))
                                return@flow
                            }
                        }

                        val body = response.body
                        if (body == null) {
                            lastError = "Empty response received from AI service."
                            return@use
                        }

                        val contentType = response.header("Content-Type").orEmpty()
                        if (!contentType.contains("text/event-stream", ignoreCase = true)) {
                            val raw = body.string()
                            val text = extractTextFromGeminiPayload(raw)
                            if (text.isBlank()) {
                                emit(AiStreamEvent.Error("Gemini returned an empty response."))
                            } else {
                                emit(AiStreamEvent.Completed(text, isPlaceholder = false))
                            }
                            return@flow
                        }

                        val accumulated = StringBuilder()
                        val source = body.source()
                        while (!source.exhausted()) {
                            val line = source.readUtf8Line() ?: break
                            if (line.startsWith("data:")) {
                                val jsonPart = line.removePrefix("data:").trim()
                                if (jsonPart.isBlank() || jsonPart == "[DONE]") continue
                                val chunkText = extractTextFromGeminiPayload(jsonPart)
                                if (chunkText.isNotEmpty()) {
                                    accumulated.append(chunkText)
                                    emit(AiStreamEvent.Delta(accumulated.toString()))
                                }
                            }
                        }

                        val finalText = accumulated.toString()
                        if (finalText.isBlank()) {
                            emit(AiStreamEvent.Error("AI finished without returning text (content may have been filtered)."))
                        } else {
                            emit(AiStreamEvent.Completed(finalText, isPlaceholder = false))
                        }
                        return@flow
                    }
                }
            }

            // If streaming candidates returned 400/401/403/404, try non-streaming generateContent once on best pair
            val fallbackResult = tryNonStreamingFallback(endpoints, models, cleanKey, payload)
            if (fallbackResult != null) {
                emit(AiStreamEvent.Completed(fallbackResult, isPlaceholder = false))
            } else {
                emit(AiStreamEvent.Error(lastError ?: "Unable to connect with the selected model or API key."))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: UnknownHostException) {
            emit(AiStreamEvent.Error("Cannot reach Google AI servers. Check your internet connection."))
        } catch (e: SocketTimeoutException) {
            emit(AiStreamEvent.Error("Request timed out while waiting for AI response."))
        } catch (e: IOException) {
            Log.e(TAG, "Gemini network error", e)
            emit(AiStreamEvent.Error("Network error: ${e.localizedMessage ?: "Connection failed"}"))
        } catch (e: Exception) {
            Log.e(TAG, "Gemini chat error", e)
            emit(AiStreamEvent.Error(e.localizedMessage ?: "Failed to get response from Gemini."))
        }
    }.flowOn(Dispatchers.IO)

    private fun tryNonStreamingFallback(
        endpoints: List<String>,
        models: List<String>,
        apiKey: String,
        payload: JSONObject
    ): String? {
        for (endpoint in endpoints) {
            for (candidateModel in models.take(2)) {
                val req = Request.Builder()
                    .url("$endpoint/models/$candidateModel:generateContent")
                    .addHeader("x-goog-api-key", apiKey)
                    .addHeader("Content-Type", "application/json")
                    .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
                    .build()
                runCatching {
                    client.newCall(req).execute().use { resp ->
                        if (resp.isSuccessful) {
                            val raw = resp.body?.string().orEmpty()
                            val text = extractTextFromGeminiPayload(raw)
                            if (text.isNotBlank()) return text
                        }
                    }
                }
            }
        }
        return null
    }

    suspend fun testConnection(
        baseUrl: String,
        apiKey: String,
        chatModel: String
    ): ConnectionStatus = withContext(Dispatchers.IO) {
        if (!isNetworkConnected()) {
            return@withContext ConnectionStatus.Error("No internet connection detected.")
        }
        val cleanKey = apiKey.trim()
        if (cleanKey.isBlank()) {
            return@withContext ConnectionStatus.Error("Enter your Google API key first.")
        }

        val endpoints = buildEndpointCandidates(baseUrl, cleanKey)
        val models = buildModelCandidates(chatModel)
        val payload = JSONObject().apply {
            put("contents", JSONArray().apply {
                put(JSONObject().apply {
                    put("role", "user")
                    put("parts", JSONArray().apply {
                        put(JSONObject().apply { put("text", "Reply with OK") })
                    })
                })
            })
            put("generationConfig", JSONObject().apply {
                put("maxOutputTokens", 64)
            })
        }

        var lastError: String? = null
        try {
            for (endpoint in endpoints) {
                for (candidateModel in models) {
                    val request = Request.Builder()
                        .url("$endpoint/models/$candidateModel:generateContent")
                        .addHeader("x-goog-api-key", cleanKey)
                        .addHeader("Content-Type", "application/json")
                        .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
                        .build()

                    client.newCall(request).execute().use { response ->
                        val raw = response.body?.string().orEmpty()
                        if (response.isSuccessful) {
                            val label = if (endpoint.contains("aiplatform.googleapis.com")) {
                                "Vertex Express"
                            } else {
                                "Google AI Studio"
                            }
                            return@withContext ConnectionStatus.Connected("Connected to $label ($candidateModel)")
                        } else {
                            lastError = parseGeminiError(response.code, raw, candidateModel, endpoint)
                            if (!shouldTryNextCandidate(response.code)) {
                                return@withContext ConnectionStatus.Error(lastError!!)
                            }
                        }
                    }
                }
            }
            ConnectionStatus.Error(lastError ?: "Connection test failed.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: UnknownHostException) {
            ConnectionStatus.Error("Cannot reach Google AI servers. Check internet connection.")
        } catch (e: SocketTimeoutException) {
            ConnectionStatus.Error("Connection timed out while verifying API key.")
        } catch (e: Exception) {
            Log.e(TAG, "Gemini testConnection failed", e)
            ConnectionStatus.Error(e.localizedMessage ?: "Connection test failed.")
        }
    }

    suspend fun generateImage(
        baseUrl: String,
        apiKey: String,
        imageModel: String,
        prompt: String,
        style: ImageStylePreset,
        aspectRatio: ImageAspectRatio
    ): Result<GeneratedImageOutput> = withContext(Dispatchers.IO) {
        if (!isNetworkConnected()) {
            return@withContext Result.failure(IllegalStateException("No internet connection."))
        }
        val cleanKey = apiKey.trim()
        if (cleanKey.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Google API key is missing."))
        }

        val endpoints = buildEndpointCandidates(baseUrl, cleanKey)
        val imageModels = buildImageModelCandidates(imageModel)
        val enhancedPrompt = "$prompt. Aspect ratio ${aspectRatio.label}. Style: ${style.promptSuffix}."

        var lastException: Exception? = null
        for (endpoint in endpoints) {
            for (modelCandidate in imageModels) {
                try {
                    val base64Image = if (modelCandidate.contains("imagen", ignoreCase = true)) {
                        callImagenPredict(endpoint, cleanKey, modelCandidate, enhancedPrompt, aspectRatio.label)
                    } else {
                        callGeminiImageGenerateContent(endpoint, cleanKey, modelCandidate, enhancedPrompt)
                    }

                    val bytes = Base64.decode(base64Image, Base64.DEFAULT)
                    val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                        ?: throw IllegalStateException("Failed to decode generated image.")

                    val dir = File(context.filesDir, "generated_images").apply { mkdirs() }
                    val file = File(dir, "iqedit_${UUID.randomUUID()}.png")
                    FileOutputStream(file).use { out ->
                        bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
                    }
                    return@withContext Result.success(GeneratedImageOutput(file.absolutePath, modelCandidate))
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Image attempt failed on $endpoint / $modelCandidate: ${e.message}")
                    lastException = e
                }
            }
        }
        Result.failure(
            IllegalStateException(
                lastException?.localizedMessage
                    ?: "Image generation is not enabled for this API key or model."
            )
        )
    }

    private fun callImagenPredict(
        baseUrl: String,
        apiKey: String,
        model: String,
        prompt: String,
        aspectRatioLabel: String
    ): String {
        val payload = JSONObject().apply {
            put("instances", JSONArray().apply {
                put(JSONObject().apply { put("prompt", prompt) })
            })
            put("parameters", JSONObject().apply {
                put("sampleCount", 1)
                put("aspectRatio", aspectRatioLabel)
            })
        }
        val request = Request.Builder()
            .url("$baseUrl/models/$model:predict")
            .addHeader("x-goog-api-key", apiKey)
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()

        client.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IllegalStateException(parseGeminiError(response.code, raw, model, baseUrl))
            }
            val json = JSONObject(raw)
            val predictions = json.optJSONArray("predictions")
            val first = predictions?.optJSONObject(0)
                ?: throw IllegalStateException("No image predictions returned.")
            val b64 = first.optString("bytesBase64Encoded", "")
            if (b64.isBlank()) throw IllegalStateException("Empty image payload returned.")
            return b64
        }
    }

    private fun callGeminiImageGenerateContent(
        baseUrl: String,
        apiKey: String,
        model: String,
        prompt: String
    ): String {
        val payload = JSONObject().apply {
            put("contents", JSONArray().apply {
                put(JSONObject().apply {
                    put("role", "user")
                    put("parts", JSONArray().apply {
                        put(JSONObject().apply { put("text", prompt) })
                    })
                })
            })
            put("generationConfig", JSONObject().apply {
                put("responseModalities", JSONArray().apply {
                    put("TEXT")
                    put("IMAGE")
                })
            })
        }
        val request = Request.Builder()
            .url("$baseUrl/models/$model:generateContent")
            .addHeader("x-goog-api-key", apiKey)
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()

        client.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IllegalStateException(parseGeminiError(response.code, raw, model, baseUrl))
            }
            val json = JSONObject(raw)
            val parts = json.optJSONArray("candidates")
                ?.optJSONObject(0)
                ?.optJSONObject("content")
                ?.optJSONArray("parts")
                ?: throw IllegalStateException("No image data returned by $model.")
            for (i in 0 until parts.length()) {
                val partObj = parts.optJSONObject(i) ?: continue
                val inlineData = partObj.optJSONObject("inlineData") ?: partObj.optJSONObject("inline_data")
                val data = inlineData?.optString("data", "").orEmpty()
                if (data.isNotBlank()) return data
            }
            throw IllegalStateException("Model $model returned no image attachment.")
        }
    }

    private fun buildChatPayload(
        systemPrompt: String,
        turns: List<ChatTurn>,
        maxOutputTokens: Int?
    ): JSONObject {
        val contentsArray = JSONArray().apply {
            turns.forEach { turn ->
                put(JSONObject().apply {
                    put("role", if (turn.role == ChatRole.USER) "user" else "model")
                    put("parts", JSONArray().apply {
                        put(JSONObject().apply { put("text", turn.content) })
                    })
                })
            }
        }
        return JSONObject().apply {
            put("systemInstruction", JSONObject().apply {
                put("parts", JSONArray().apply {
                    put(JSONObject().apply { put("text", systemPrompt) })
                })
            })
            put("contents", contentsArray)
            put("generationConfig", JSONObject().apply {
                put("temperature", 0.7)
                if (maxOutputTokens != null) {
                    put("maxOutputTokens", maxOutputTokens)
                }
            })
        }
    }

    private fun extractTextFromGeminiPayload(rawJson: String): String {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty()) return ""
        return try {
            if (trimmed.startsWith("[")) {
                val arr = JSONArray(trimmed)
                val sb = StringBuilder()
                for (i in 0 until arr.length()) {
                    sb.append(extractTextFromObject(arr.optJSONObject(i)))
                }
                sb.toString()
            } else {
                extractTextFromObject(JSONObject(trimmed))
            }
        } catch (_: Exception) {
            ""
        }
    }

    private fun extractTextFromObject(obj: JSONObject?): String {
        if (obj == null) return ""
        val candidates = obj.optJSONArray("candidates") ?: return ""
        if (candidates.length() == 0) return ""
        val parts = candidates.optJSONObject(0)
            ?.optJSONObject("content")
            ?.optJSONArray("parts") ?: return ""
        val sb = StringBuilder()
        for (i in 0 until parts.length()) {
            val part = parts.optJSONObject(i) ?: continue
            // Skip internal thought tokens if marked with thought=true
            if (part.optBoolean("thought", false)) continue
            val text = part.optString("text", "")
            sb.append(text)
        }
        return sb.toString()
    }

    private fun shouldTryNextCandidate(httpCode: Int): Boolean =
        httpCode == 400 || httpCode == 401 || httpCode == 403 || httpCode == 404

    private fun parseGeminiError(code: Int, body: String, model: String, endpoint: String): String {
        val serverMsg = try {
            JSONObject(body).optJSONObject("error")?.optString("message").orEmpty()
        } catch (_: Exception) {
            ""
        }
        val detail = if (serverMsg.isNotBlank()) " ($serverMsg)" else ""
        val serviceName = if (endpoint.contains("aiplatform.googleapis.com")) {
            "Vertex AI Express"
        } else {
            "Google AI Studio"
        }
        return when (code) {
            400 -> "$serviceName rejected the request for '$model' (HTTP 400)$detail."
            401, 403 -> "Unauthorized or restricted API key on $serviceName (HTTP $code)$detail."
            404 -> "Model '$model' was not found on $serviceName (HTTP 404)$detail."
            429 -> "Rate limit or quota exceeded (HTTP 429)$detail. Wait a moment and retry."
            in 500..599 -> "$serviceName server error (HTTP $code)$detail."
            else -> "$serviceName request failed (HTTP $code)$detail."
        }
    }

    companion object {
        private const val TAG = "GeminiApiClient"
        const val DEFAULT_GEMINI_BASE_URL = "https://generativelanguage.googleapis.com/v1beta"
        const val DEFAULT_VERTEX_EXPRESS_BASE_URL = "https://aiplatform.googleapis.com/v1/publishers/google"
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

        fun buildEndpointCandidates(configuredBaseUrl: String, apiKey: String): List<String> {
            val cleanConfigured = configuredBaseUrl.trim().trimEnd('/')
            val isAqKey = AiProviderType.isVertexExpressKey(apiKey)
            val ordered = LinkedHashSet<String>()
            if (cleanConfigured.startsWith("http") && cleanConfigured.contains("googleapis.com")) {
                ordered.add(cleanConfigured)
            }
            if (isAqKey) {
                ordered.add(DEFAULT_VERTEX_EXPRESS_BASE_URL)
                ordered.add(DEFAULT_GEMINI_BASE_URL)
            } else {
                ordered.add(DEFAULT_GEMINI_BASE_URL)
                ordered.add(DEFAULT_VERTEX_EXPRESS_BASE_URL)
            }
            return ordered.toList()
        }

        fun buildModelCandidates(configuredModel: String): List<String> {
            val clean = configuredModel.trim()
                .removePrefix("models/")
                .takeIf { it.isNotBlank() && it != "preview-placeholder" }
            val ordered = LinkedHashSet<String>()
            if (clean != null) ordered.add(clean)
            ordered.add("gemini-2.5-flash")
            ordered.add("gemini-2.5-flash-lite")
            ordered.add("gemini-2.0-flash")
            return ordered.toList()
        }

        fun buildImageModelCandidates(configuredModel: String): List<String> {
            val clean = configuredModel.trim()
                .removePrefix("models/")
                .takeIf { it.isNotBlank() }
            val ordered = LinkedHashSet<String>()
            if (clean != null) ordered.add(clean)
            ordered.add("gemini-2.5-flash-image")
            ordered.add("imagen-3.0-generate-002")
            ordered.add("gemini-2.0-flash-exp-image-generation")
            return ordered.toList()
        }
    }
}
