package com.example.data

import com.example.domain.model.ChatMessage
import com.example.domain.model.ChatSender
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

interface GeminiService {
    suspend fun testConnection(apiKey: String, model: String): Result<String>
    suspend fun generateReply(
        apiKey: String,
        model: String,
        history: List<ChatMessage>,
        prompt: String,
    ): Result<String>
}

class OkHttpGeminiService(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build(),
) : GeminiService {

    private val json = Json { ignoreUnknownKeys = true }
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    override suspend fun testConnection(apiKey: String, model: String): Result<String> =
        withContext(Dispatchers.IO) {
            val cleanKey = apiKey.trim()
            if (cleanKey.isEmpty()) {
                return@withContext Result.failure(IllegalArgumentException("Gemini API key is empty."))
            }
            val safeModel = model.trim().ifEmpty { "gemini-2.5-flash" }
            try {
                val request = Request.Builder()
                    .url("https://generativelanguage.googleapis.com/v1beta/models/$safeModel")
                    .addHeader("x-goog-api-key", cleanKey)
                    .get()
                    .build()

                client.newCall(request).execute().use { response ->
                    val body = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        val message = extractErrorMessage(body) ?: "HTTP ${response.code}"
                        return@withContext Result.failure(IllegalStateException("Gemini check failed: $message"))
                    }
                    val root = json.parseToJsonElement(body).jsonObject
                    val displayName = root["displayName"]?.jsonPrimitive?.content ?: safeModel
                    Result.success("Connected to $displayName")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(IllegalStateException(e.localizedMessage ?: "Network error contacting Gemini."))
            }
        }

    override suspend fun generateReply(
        apiKey: String,
        model: String,
        history: List<ChatMessage>,
        prompt: String,
    ): Result<String> = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Gemini API key is not configured."))
        }
        val safeModel = model.trim().ifEmpty { "gemini-2.5-flash" }

        try {
            val payload = buildJsonObject {
                putJsonObject("systemInstruction") {
                    putJsonArray("parts") {
                        addJsonObject {
                            put(
                                "text",
                                "You are J.A.R.V.I.S., a concise, intelligent Android Command Center AI assistant. Give clear, helpful, grounded answers.",
                            )
                        }
                    }
                }
                putJsonArray("contents") {
                    history
                        .filter { !it.isError && (it.sender == ChatSender.USER || it.sender == ChatSender.JARVIS) }
                        .takeLast(10)
                        .forEach { msg ->
                            addJsonObject {
                                put("role", if (msg.sender == ChatSender.USER) "user" else "model")
                                putJsonArray("parts") {
                                    addJsonObject { put("text", msg.text) }
                                }
                            }
                        }
                    addJsonObject {
                        put("role", "user")
                        putJsonArray("parts") {
                            addJsonObject { put("text", prompt) }
                        }
                    }
                }
            }.toString()

            val request = Request.Builder()
                .url("https://generativelanguage.googleapis.com/v1beta/models/$safeModel:generateContent")
                .addHeader("x-goog-api-key", cleanKey)
                .post(payload.toRequestBody(jsonMediaType))
                .build()

            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val message = extractErrorMessage(body) ?: "HTTP ${response.code}"
                    return@withContext Result.failure(IllegalStateException("Gemini error: $message"))
                }

                val root = json.parseToJsonElement(body).jsonObject
                val candidates = root["candidates"]?.jsonArray
                val parts = candidates?.firstOrNull()?.jsonObject
                    ?.get("content")?.jsonObject
                    ?.get("parts")?.jsonArray
                val text = parts
                    ?.mapNotNull { it.jsonObject["text"]?.jsonPrimitive?.content }
                    ?.joinToString("\n")
                    ?.trim()
                    .orEmpty()

                if (text.isEmpty()) {
                    Result.failure(IllegalStateException("Gemini returned an empty response."))
                } else {
                    Result.success(text)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(e.localizedMessage ?: "Failed to reach Gemini API."))
        }
    }

    private fun extractErrorMessage(rawBody: String): String? {
        return runCatching {
            val root = json.parseToJsonElement(rawBody).jsonObject
            root["error"]?.jsonObject?.get("message")?.jsonPrimitive?.content
        }.getOrNull()
    }
}
