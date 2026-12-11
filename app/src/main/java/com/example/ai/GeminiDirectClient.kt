package com.example.ai

import android.graphics.Bitmap
import android.util.Base64
import android.util.Log
import com.example.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.ByteArrayOutputStream
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.nio.charset.StandardCharsets

private const val DIRECT_TAG = "GeminiDirectClient"
private const val GEMINI_API_BASE_URL = "https://generativelanguage.googleapis.com/v1beta"
private const val CONNECT_TIMEOUT_MS = 15_000
private const val READ_TIMEOUT_MS = 35_000

class GeminiApiHttpException(
    val statusCode: Int,
    val apiStatus: String,
    override val message: String
) : Exception(message) {
    val isInvalidApiKey: Boolean
        get() {
            val upperStatus = apiStatus.uppercase()
            val lowerMessage = message.lowercase()
            return "API_KEY_INVALID" in upperStatus ||
                "api key not valid" in lowerMessage ||
                "api_key_invalid" in lowerMessage ||
                "api key expired" in lowerMessage ||
                "reported as leaked" in lowerMessage ||
                (statusCode == 400 && "api key" in lowerMessage)
        }

    val isTransient: Boolean
        get() {
            if (isInvalidApiKey) return false
            return statusCode == 404 || statusCode == 429 || statusCode == 500 ||
                statusCode == 503 || statusCode == 504
        }
}

class GeminiPromptBlockedException(message: String) : Exception(message)

class GeminiResponseStoppedException(message: String) : Exception(message)

object GeminiDirectClient {

    private val fallbackModels = listOf(
        "gemini-2.5-flash",
        "gemini-2.5-flash-lite",
        "gemini-2.0-flash"
    )

    fun isUsableApiKey(candidate: String?): Boolean {
        val trimmed = candidate?.trim().orEmpty()
        if (trimmed.isEmpty()) return false
        if (trimmed.equals("null", ignoreCase = true)) return false
        if (trimmed == "MY_GEMINI_API_KEY") return false
        if (trimmed.startsWith("YOUR_") || trimmed.startsWith("REPLACE_")) return false
        return true
    }

    fun resolveApiKey(userSavedKey: String?, buildConfigKey: String?): String? {
        val userKey = userSavedKey?.trim().orEmpty()
        if (isUsableApiKey(userKey)) return userKey
        val buildKey = buildConfigKey?.trim().orEmpty()
        if (isUsableApiKey(buildKey)) return buildKey
        return null
    }

    fun resolveEffectiveApiKey(userSavedKey: String?): String? =
        resolveApiKey(userSavedKey, BuildConfig.GEMINI_API_KEY)

    fun hasBuildConfigApiKey(): Boolean = isUsableApiKey(BuildConfig.GEMINI_API_KEY)

    fun encodeBitmapToJpegBase64(bitmap: Bitmap, quality: Int = 85): String {
        val output = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, quality, output)
        return Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP)
    }

    suspend fun verifyApiKey(rawKey: String): Result<Unit> = withContext(Dispatchers.IO) {
        val apiKey = rawKey.trim()
        if (!isUsableApiKey(apiKey)) {
            return@withContext Result.failure(
                IllegalArgumentException("Format Gemini API Key tidak valid atau masih kosong.")
            )
        }

        var connection: HttpURLConnection? = null
        try {
            val url = URL("$GEMINI_API_BASE_URL/models?pageSize=1")
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = 15_000
                setRequestProperty("x-goog-api-key", apiKey)
            }
            val code = connection.responseCode
            if (code in 200..299) {
                Result.success(Unit)
            } else {
                val errorBody = readStreamSafely(connection.errorStream)
                Result.failure(parseApiError(code, errorBody))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            connection?.disconnect()
        }
    }

    fun streamContent(
        apiKey: String,
        imageBase64: String,
        systemPrompt: String,
        userPrompt: String
    ): Flow<AiStreamEvent> = flow {
        val payload = buildGenerateRequestJson(
            imageBase64 = imageBase64,
            systemPrompt = systemPrompt,
            userPrompt = userPrompt,
            structured = false
        ).toString()

        var lastError: Exception? = null
        for ((index, model) in fallbackModels.withIndex()) {
            val timeoutMs = if (index == 0) 25_000L else 35_000L
            try {
                val fullText = withTimeout(timeoutMs) {
                    streamModelOnce(
                        apiKey = apiKey,
                        model = model,
                        requestBody = payload,
                        onAccumulated = { accumulated ->
                            emit(AiStreamEvent.Streaming(accumulated))
                        }
                    )
                }
                if (fullText.isBlank()) {
                    throw IllegalStateException("Model AI mengembalikan jawaban kosong. Coba tangkap ulang layar.")
                }
                emit(AiStreamEvent.Completed(fullText))
                return@flow
            } catch (e: CancellationException) {
                throw e
            } catch (e: GeminiPromptBlockedException) {
                throw e
            } catch (e: GeminiResponseStoppedException) {
                throw e
            } catch (e: Exception) {
                lastError = e
                val canFallback = index < fallbackModels.lastIndex && isTransientFailure(e)
                if (!canFallback) {
                    throw e
                }
                Log.w(DIRECT_TAG, "Model $model gagal sementara, beralih ke fallback berikutnya", e)
            }
        }
        throw lastError ?: IllegalStateException("Gagal memproses permintaan Gemini API.")
    }.flowOn(Dispatchers.IO)

    suspend fun generateStructuredActionJson(
        apiKey: String,
        imageBase64: String,
        systemPrompt: String,
        userPrompt: String
    ): String = withContext(Dispatchers.IO) {
        val payload = buildGenerateRequestJson(
            imageBase64 = imageBase64,
            systemPrompt = systemPrompt,
            userPrompt = userPrompt,
            structured = true
        ).toString()

        var lastError: Exception? = null
        for ((index, model) in fallbackModels.withIndex()) {
            val timeoutMs = if (index == 0) 25_000L else 35_000L
            try {
                val rawResponse = withTimeout(timeoutMs) {
                    executeGenerateOnce(
                        apiKey = apiKey,
                        model = model,
                        requestBody = payload
                    )
                }
                val text = extractTextFromResponseJson(rawResponse).let(::stripMarkdownCodeFences)
                if (text.isBlank()) {
                    throw IllegalStateException("Model AI mengembalikan respons JSON kosong.")
                }
                return@withContext text
            } catch (e: CancellationException) {
                throw e
            } catch (e: GeminiPromptBlockedException) {
                throw e
            } catch (e: GeminiResponseStoppedException) {
                throw e
            } catch (e: Exception) {
                lastError = e
                val canFallback = index < fallbackModels.lastIndex && isTransientFailure(e)
                if (!canFallback) {
                    throw e
                }
                Log.w(DIRECT_TAG, "Structured model $model gagal sementara, fallback...", e)
            }
        }
        throw lastError ?: IllegalStateException("Gagal memproses permintaan Gemini API.")
    }

    private suspend fun streamModelOnce(
        apiKey: String,
        model: String,
        requestBody: String,
        onAccumulated: suspend (String) -> Unit
    ): String {
        var connection: HttpURLConnection? = null
        try {
            val url = URL("$GEMINI_API_BASE_URL/models/$model:streamGenerateContent?alt=sse")
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doInput = true
                doOutput = true
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                setRequestProperty("Accept", "text/event-stream")
                setRequestProperty("x-goog-api-key", apiKey)
            }

            OutputStreamWriter(connection.outputStream, StandardCharsets.UTF_8).use { writer ->
                writer.write(requestBody)
                writer.flush()
            }

            val code = connection.responseCode
            if (code !in 200..299) {
                val errorBody = readStreamSafely(connection.errorStream)
                throw parseApiError(code, errorBody)
            }

            val accumulated = StringBuilder()
            BufferedReader(InputStreamReader(connection.inputStream, StandardCharsets.UTF_8)).use { reader ->
                val eventDataBuffer = StringBuilder()
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val line = reader.readLine() ?: break
                    if (line.startsWith("data:")) {
                        val payloadLine = line.removePrefix("data:").trim()
                        if (payloadLine.isNotEmpty() && payloadLine != "[DONE]") {
                            eventDataBuffer.append(payloadLine)
                        }
                    } else if (line.isBlank() && eventDataBuffer.isNotEmpty()) {
                        val delta = extractTextFromResponseJson(eventDataBuffer.toString())
                        eventDataBuffer.setLength(0)
                        if (delta.isNotEmpty()) {
                            accumulated.append(delta)
                            onAccumulated(accumulated.toString())
                        }
                    }
                }
                if (eventDataBuffer.isNotEmpty()) {
                    val delta = extractTextFromResponseJson(eventDataBuffer.toString())
                    if (delta.isNotEmpty()) {
                        accumulated.append(delta)
                        onAccumulated(accumulated.toString())
                    }
                }
            }
            return accumulated.toString().trim()
        } finally {
            connection?.disconnect()
        }
    }

    private fun executeGenerateOnce(
        apiKey: String,
        model: String,
        requestBody: String
    ): String {
        var connection: HttpURLConnection? = null
        try {
            val url = URL("$GEMINI_API_BASE_URL/models/$model:generateContent")
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doInput = true
                doOutput = true
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                setRequestProperty("x-goog-api-key", apiKey)
            }

            OutputStreamWriter(connection.outputStream, StandardCharsets.UTF_8).use { writer ->
                writer.write(requestBody)
                writer.flush()
            }

            val code = connection.responseCode
            if (code !in 200..299) {
                val errorBody = readStreamSafely(connection.errorStream)
                throw parseApiError(code, errorBody)
            }
            return readStreamSafely(connection.inputStream)
        } finally {
            connection?.disconnect()
        }
    }

    private fun isTransientFailure(error: Exception): Boolean = when (error) {
        is GeminiApiHttpException -> error.isTransient
        is SocketTimeoutException -> true
        is kotlinx.coroutines.TimeoutCancellationException -> true
        else -> false
    }

    fun parseApiError(statusCode: Int, errorBody: String): GeminiApiHttpException {
        var apiStatus = ""
        var apiMessage = ""
        if (errorBody.isNotBlank()) {
            try {
                val errObj = JSONObject(errorBody).optJSONObject("error")
                if (errObj != null) {
                    if (!errObj.isNull("status")) {
                        apiStatus = errObj.optString("status").trim()
                    }
                    if (!errObj.isNull("message")) {
                        apiMessage = errObj.optString("message").trim()
                    }
                    val details = errObj.optJSONArray("details")
                    if (details != null) {
                        for (i in 0 until details.length()) {
                            val detailObj = details.optJSONObject(i) ?: continue
                            val reason = if (!detailObj.isNull("reason")) {
                                detailObj.optString("reason").trim()
                            } else {
                                ""
                            }
                            if (reason.isNotBlank()) {
                                apiStatus = if (apiStatus.isBlank()) reason else "$apiStatus ($reason)"
                            }
                        }
                    }
                }
            } catch (_: Exception) {
                apiMessage = errorBody.take(200).trim()
            }
        }
        val finalMessage = apiMessage.ifBlank { "HTTP $statusCode dari server Gemini API." }
        return GeminiApiHttpException(
            statusCode = statusCode,
            apiStatus = apiStatus,
            message = finalMessage
        )
    }

    fun extractTextFromResponseJson(rawJson: String): String {
        if (rawJson.isBlank()) return ""
        val root = JSONObject(rawJson)

        val promptFeedback = root.optJSONObject("promptFeedback")
        val blockReason = if (promptFeedback != null && !promptFeedback.isNull("blockReason")) {
            promptFeedback.optString("blockReason").trim()
        } else {
            ""
        }
        if (blockReason.isNotBlank() && blockReason != "BLOCK_REASON_UNSPECIFIED") {
            throw GeminiPromptBlockedException(
                "Konten layar diblokir oleh filter keamanan Gemini ($blockReason)."
            )
        }

        val candidates = root.optJSONArray("candidates") ?: return ""
        if (candidates.length() == 0) return ""
        val firstCandidate = candidates.optJSONObject(0) ?: return ""

        val finishReason = if (!firstCandidate.isNull("finishReason")) {
            firstCandidate.optString("finishReason").trim()
        } else {
            ""
        }
        if (finishReason in setOf("SAFETY", "RECITATION", "PROHIBITED_CONTENT", "BLOCKLIST", "SPII")) {
            throw GeminiResponseStoppedException(
                "Respons Gemini dihentikan karena kebijakan konten ($finishReason)."
            )
        }

        val parts = firstCandidate.optJSONObject("content")?.optJSONArray("parts") ?: return ""
        val buffer = StringBuilder()
        for (i in 0 until parts.length()) {
            val part = parts.optJSONObject(i) ?: continue
            if (part.optBoolean("thought", false)) continue
            if (part.isNull("text")) continue
            val text = part.optString("text")
            if (text.isNotEmpty()) {
                buffer.append(text)
            }
        }
        return buffer.toString()
    }

    fun stripMarkdownCodeFences(raw: String): String {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("```")) return trimmed
        val firstNewLine = trimmed.indexOf('\n')
        val withoutStart = if (firstNewLine >= 0) trimmed.substring(firstNewLine + 1) else trimmed.removePrefix("```")
        return withoutStart.removeSuffix("```").trim()
    }

    private fun buildGenerateRequestJson(
        imageBase64: String,
        systemPrompt: String,
        userPrompt: String,
        structured: Boolean
    ): JSONObject {
        val partsArray = JSONArray().apply {
            put(
                JSONObject().put(
                    "inlineData",
                    JSONObject()
                        .put("mimeType", "image/jpeg")
                        .put("data", imageBase64)
                )
            )
            put(JSONObject().put("text", userPrompt))
        }

        val generationConfig = JSONObject().apply {
            if (structured) {
                put("responseMimeType", "application/json")
                put("responseSchema", buildStructuredResponseSchema())
                put("maxOutputTokens", 8192)
            } else {
                put("maxOutputTokens", 4096)
            }
        }

        return JSONObject().apply {
            put(
                "systemInstruction",
                JSONObject().put(
                    "parts",
                    JSONArray().put(JSONObject().put("text", systemPrompt))
                )
            )
            put(
                "contents",
                JSONArray().put(
                    JSONObject()
                        .put("role", "user")
                        .put("parts", partsArray)
                )
            )
            put("generationConfig", generationConfig)
        }
    }

    private fun buildStructuredResponseSchema(): JSONObject {
        val answerActionSchema = JSONObject()
            .put("type", "OBJECT")
            .put(
                "properties",
                JSONObject()
                    .put(
                        "actionType",
                        JSONObject()
                            .put("type", "STRING")
                            .put("enum", JSONArray().put("TAP").put("TYPE_TEXT").put("NONE"))
                            .put("description", "TAP untuk memilih opsi/tombol jawaban, TYPE_TEXT untuk mengisi kolom input, NONE jika tidak ada aksi.")
                    )
                    .put(
                        "targetLabel",
                        JSONObject()
                            .put("type", "STRING")
                            .put("description", "Untuk pilihan ganda A/B/C/D/E, isi HANYA huruf opsinya (A, B, C, D, atau E). Untuk selain pilihan ganda, isi label singkat tombol/kolom.")
                    )
                    .put(
                        "optionLetter",
                        JSONObject()
                            .put("type", "STRING")
                            .put("description", "Jika pilihan ganda, isi HANYA satu huruf besar A, B, C, D, atau E (kosongkan jika bukan pilihan ganda).")
                    )
                    .put(
                        "textToType",
                        JSONObject()
                            .put("type", "STRING")
                            .put("description", "Teks jawaban singkat yang perlu diketik jika actionType adalah TYPE_TEXT.")
                    )
                    .put(
                        "normalizedX",
                        JSONObject()
                            .put("type", "NUMBER")
                            .put("description", "Koordinat X (0..1000) TEPAT di tengah tombol/lingkaran/kotak huruf A/B/C/D/E atau radio button-nya, JANGAN di teks jawaban.")
                    )
                    .put(
                        "normalizedY",
                        JSONObject()
                            .put("type", "NUMBER")
                            .put("description", "Koordinat Y (0..1000) TEPAT di tengah tombol/lingkaran/kotak huruf A/B/C/D/E atau radio button-nya.")
                    )
            )
            .put(
                "required",
                JSONArray()
                    .put("actionType")
                    .put("targetLabel")
                    .put("normalizedX")
                    .put("normalizedY")
            )

        val nextActionSchema = JSONObject()
            .put("type", "OBJECT")
            .put(
                "properties",
                JSONObject()
                    .put(
                        "found",
                        JSONObject()
                            .put("type", "BOOLEAN")
                            .put("description", "true jika tombol lanjut kuis/soal terlihat jelas, termasuk tombol kotak biru/hijau berisi ikon '>' atau '→' di area soal.")
                    )
                    .put(
                        "targetLabel",
                        JSONObject()
                            .put("type", "STRING")
                            .put("description", "Label tombol Lanjut (misal 'Lanjut', 'Kirim', atau 'Kotak >').")
                    )
                    .put(
                        "normalizedX",
                        JSONObject()
                            .put("type", "NUMBER")
                            .put("description", "Koordinat X (0..1000) tepat di tengah tombol Lanjut / kotak biru-hijau '>' milik soal (BUKAN toolbar browser bawah).")
                    )
                    .put(
                        "normalizedY",
                        JSONObject()
                            .put("type", "NUMBER")
                            .put("description", "Koordinat Y (0..1000) tepat di tengah tombol Lanjut / kotak biru-hijau '>' milik soal.")
                    )
            )
            .put(
                "required",
                JSONArray()
                    .put("found")
                    .put("targetLabel")
                    .put("normalizedX")
                    .put("normalizedY")
            )

        return JSONObject()
            .put("type", "OBJECT")
            .put(
                "properties",
                JSONObject()
                    .put(
                        "answerText",
                        JSONObject()
                            .put("type", "STRING")
                            .put("description", "Jawaban ringkas dan jelas untuk ditampilkan kepada pengguna.")
                    )
                    .put(
                        "confidence",
                        JSONObject()
                            .put("type", "NUMBER")
                            .put("description", "Tingkat keyakinan dari 0.0 sampai 1.0 terhadap jawaban dan posisi target.")
                    )
                    .put(
                        "isUncertain",
                        JSONObject()
                            .put("type", "BOOLEAN")
                            .put("description", "true jika pertanyaan ambigu, jawaban tidak pasti, atau elemen target tidak terlihat jelas.")
                    )
                    .put("answerAction", answerActionSchema)
                    .put("nextAction", nextActionSchema)
            )
            .put(
                "required",
                JSONArray()
                    .put("answerText")
                    .put("confidence")
                    .put("isUncertain")
                    .put("answerAction")
                    .put("nextAction")
            )
    }

    private fun readStreamSafely(stream: java.io.InputStream?): String {
        if (stream == null) return ""
        return BufferedReader(InputStreamReader(stream, StandardCharsets.UTF_8)).use { it.readText() }
    }
}
