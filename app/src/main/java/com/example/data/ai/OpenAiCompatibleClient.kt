package com.example.data.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Base64
import android.util.Log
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

class OpenAiCompatibleClient(private val context: Context) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    fun isNetworkConnected(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return true
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun streamChatCompletions(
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
        val cleanBase = baseUrl.trim().trimEnd('/')
        if (cleanBase.isBlank() || !cleanBase.startsWith("http")) {
            emit(AiStreamEvent.Error("Invalid API Base URL. Please configure a valid HTTPS endpoint in API Settings."))
            return@flow
        }
        if (apiKey.isBlank()) {
            emit(AiStreamEvent.Error("API Key is missing. Add your API key in API Settings."))
            return@flow
        }

        val messagesJson = JSONArray().apply {
            put(JSONObject().apply {
                put("role", "system")
                put("content", systemPrompt)
            })
            turns.forEach { turn ->
                put(JSONObject().apply {
                    put("role", if (turn.role == ChatRole.USER) "user" else "assistant")
                    put("content", turn.content)
                })
            }
        }

        val payload = JSONObject().apply {
            put("model", model.ifBlank { "gpt-4o-mini" })
            put("messages", messagesJson)
            put("stream", true)
            put("temperature", 0.7)
        }

        val request = Request.Builder()
            .url("$cleanBase/chat/completions")
            .addHeader("Authorization", "Bearer $apiKey")
            .addHeader("Content-Type", "application/json")
            .addHeader("Accept", "text/event-stream")
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()

        try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    val bodyStr = response.body?.string().orEmpty()
                    emit(AiStreamEvent.Error(parseHttpError(response.code, bodyStr)))
                    return@flow
                }

                val contentType = response.header("Content-Type").orEmpty()
                val body = response.body
                if (body == null) {
                    emit(AiStreamEvent.Error("Empty response received from AI provider."))
                    return@flow
                }

                if (!contentType.contains("text/event-stream", ignoreCase = true)) {
                    val raw = body.string()
                    val fullText = extractNonStreamingContent(raw)
                    if (fullText.isBlank()) {
                        emit(AiStreamEvent.Error("Provider returned an empty message."))
                    } else {
                        emit(AiStreamEvent.Completed(fullText, isPlaceholder = false))
                    }
                    return@flow
                }

                val accumulated = StringBuilder()
                val source = body.source()
                while (!source.exhausted()) {
                    val line = source.readUtf8Line() ?: break
                    if (line.startsWith("data:")) {
                        val data = line.removePrefix("data:").trim()
                        if (data == "[DONE]") break
                        if (data.isBlank()) continue
                        val delta = extractSseDelta(data)
                        if (delta.isNotEmpty()) {
                            accumulated.append(delta)
                            emit(AiStreamEvent.Delta(accumulated.toString()))
                        }
                    }
                }

                val finalText = accumulated.toString()
                if (finalText.isBlank()) {
                    emit(AiStreamEvent.Error("Stream finished with no generated text."))
                } else {
                    emit(AiStreamEvent.Completed(finalText, isPlaceholder = false))
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: UnknownHostException) {
            emit(AiStreamEvent.Error("Unable to reach API host. Check your internet connection or Base URL."))
        } catch (e: SocketTimeoutException) {
            emit(AiStreamEvent.Error("Request timed out while waiting for the AI provider."))
        } catch (e: IOException) {
            Log.e(TAG, "Chat request IO failure", e)
            emit(AiStreamEvent.Error("Network error: ${e.localizedMessage ?: "Connection failed"}"))
        } catch (e: Exception) {
            Log.e(TAG, "Chat request failed", e)
            emit(AiStreamEvent.Error(e.localizedMessage ?: "Unexpected error communicating with AI provider."))
        }
    }.flowOn(Dispatchers.IO)

    suspend fun testConnection(
        baseUrl: String,
        apiKey: String,
        chatModel: String
    ): ConnectionStatus = withContext(Dispatchers.IO) {
        if (!isNetworkConnected()) {
            return@withContext ConnectionStatus.Error("No internet connection detected.")
        }
        val cleanBase = baseUrl.trim().trimEnd('/')
        if (cleanBase.isBlank() || !cleanBase.startsWith("http")) {
            return@withContext ConnectionStatus.Error("Base URL must start with https://")
        }
        if (apiKey.isBlank()) {
            return@withContext ConnectionStatus.Error("Enter an API key first.")
        }

        try {
            // Perform a minimal 1-token chat completion check so both key AND model are verified.
            val payload = JSONObject().apply {
                put("model", chatModel.ifBlank { "gpt-4o-mini" })
                put("messages", JSONArray().apply {
                    put(JSONObject().apply {
                        put("role", "user")
                        put("content", "Reply with OK")
                    })
                })
                put("max_tokens", 5)
            }

            val request = Request.Builder()
                .url("$cleanBase/chat/completions")
                .addHeader("Authorization", "Bearer $apiKey")
                .addHeader("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
                .build()

            client.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (response.isSuccessful) {
                    ConnectionStatus.Connected("Verified (${chatModel.ifBlank { "default" }})")
                } else {
                    ConnectionStatus.Error(parseHttpError(response.code, raw))
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: UnknownHostException) {
            ConnectionStatus.Error("Could not resolve host. Verify Base URL and internet.")
        } catch (e: SocketTimeoutException) {
            ConnectionStatus.Error("Connection timed out while verifying API.")
        } catch (e: Exception) {
            Log.e(TAG, "Connection test failed", e)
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
        val cleanBase = baseUrl.trim().trimEnd('/')
        if (cleanBase.isBlank() || apiKey.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Missing API URL or API key."))
        }
        val modelName = imageModel.trim().ifBlank { "dall-e-3" }
        val enhancedPrompt = "$prompt. Style: ${style.promptSuffix}."

        try {
            val result = executeImageRequest(cleanBase, apiKey, modelName, enhancedPrompt, aspectRatio.openAiSize)
            if (result.isSuccess) return@withContext result

            // Fallback to 1024x1024 if provider rejects non-square sizes
            if (aspectRatio != ImageAspectRatio.SQUARE_1_1) {
                val fallback = executeImageRequest(cleanBase, apiKey, modelName, enhancedPrompt, "1024x1024")
                if (fallback.isSuccess) return@withContext fallback
            }
            result
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Image generation error", e)
            Result.failure(IllegalStateException(e.localizedMessage ?: "Image generation failed."))
        }
    }

    private fun executeImageRequest(
        cleanBase: String,
        apiKey: String,
        modelName: String,
        prompt: String,
        size: String
    ): Result<GeneratedImageOutput> {
        val payload = JSONObject().apply {
            put("model", modelName)
            put("prompt", prompt)
            put("n", 1)
            put("size", size)
        }

        val request = Request.Builder()
            .url("$cleanBase/images/generations")
            .addHeader("Authorization", "Bearer $apiKey")
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()

        client.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                return Result.failure(IllegalStateException(parseHttpError(response.code, raw)))
            }

            val json = JSONObject(raw)
            val dataArr = json.optJSONArray("data")
            val first = dataArr?.optJSONObject(0)
                ?: return Result.failure(IllegalStateException("No image payload returned by provider."))

            val b64 = first.optString("b64_json", "")
            val url = first.optString("url", "")

            val imageBytes = when {
                b64.isNotBlank() -> Base64.decode(b64, Base64.DEFAULT)
                url.isNotBlank() -> downloadBytes(url)
                else -> return Result.failure(IllegalStateException("Provider returned neither image URL nor base64 data."))
            }

            val bitmap = BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size)
                ?: return Result.failure(IllegalStateException("Failed to decode generated image."))

            val dir = File(context.filesDir, "generated_images").apply { mkdirs() }
            val file = File(dir, "iqedit_${UUID.randomUUID()}.png")
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
            }
            return Result.success(GeneratedImageOutput(file.absolutePath, modelName))
        }
    }

    private fun downloadBytes(url: String): ByteArray {
        val req = Request.Builder().url(url).get().build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IOException("Failed to download generated image (HTTP ${resp.code})")
            return resp.body?.bytes() ?: throw IOException("Empty image download")
        }
    }

    private fun extractSseDelta(jsonLine: String): String {
        return try {
            val obj = JSONObject(jsonLine)
            val choices = obj.optJSONArray("choices") ?: return ""
            if (choices.length() == 0) return ""
            val choice = choices.getJSONObject(0)
            val delta = choice.optJSONObject("delta")
            if (delta != null) {
                delta.optString("content", "")
            } else {
                choice.optJSONObject("message")?.optString("content", "").orEmpty()
            }
        } catch (_: Exception) {
            ""
        }
    }

    private fun extractNonStreamingContent(rawJson: String): String {
        return try {
            val obj = JSONObject(rawJson)
            val choices = obj.optJSONArray("choices") ?: return ""
            if (choices.length() == 0) return ""
            choices.getJSONObject(0)
                .optJSONObject("message")
                ?.optString("content", "")
                .orEmpty()
        } catch (_: Exception) {
            ""
        }
    }

    private fun parseHttpError(code: Int, body: String): String {
        val serverMsg = try {
            JSONObject(body).optJSONObject("error")?.optString("message").orEmpty()
        } catch (_: Exception) {
            ""
        }
        val detail = if (serverMsg.isNotBlank()) " ($serverMsg)" else ""
        return when (code) {
            401 -> "Invalid or expired API key (HTTP 401)$detail."
            403 -> "Access forbidden for this API key or model (HTTP 403)$detail."
            404 -> "API endpoint or model not found (HTTP 404)$detail."
            429 -> "Rate limit or quota exceeded (HTTP 429)$detail. Try again later."
            in 500..599 -> "AI provider server error (HTTP $code)$detail."
            else -> "API request failed (HTTP $code)$detail."
        }
    }

    companion object {
        private const val TAG = "OpenAiClient"
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
