package com.hoangsub.app.ai

import com.hoangsub.app.data.SettingsRepository
import com.hoangsub.core.backend.ApiError
import com.hoangsub.core.backend.ApiResult
import com.hoangsub.core.backend.ErrorKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

/**
 * Client cho mọi API tương thích OpenAI Chat Completions.
 * Người dùng tự nhập base URL/model/key trong Cài đặt, không có key trong mã nguồn.
 */
class AiClient(private val settings: SettingsRepository) {

    data class Message(val role: String, val content: String) {
        companion object {
            fun system(content: String) = Message("system", content)
            fun user(content: String) = Message("user", content)
            fun assistant(content: String) = Message("assistant", content)
        }
    }

    private val http = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(180, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    suspend fun chat(
        messages: List<Message>,
        temperature: Double = 0.3,
        maxTokens: Int = 1500,
    ): ApiResult<String> = withContext(Dispatchers.IO) {
        val current = settings.current
        if (!current.hasAiKey) {
            return@withContext ApiResult.Err(
                ApiError(ErrorKind.UNAUTHORIZED, "Chưa nhập API key cho trợ lý AI trong Cài đặt."),
            )
        }
        if (current.aiModel.isBlank()) {
            return@withContext ApiResult.Err(
                ApiError(ErrorKind.CLIENT, "Chưa nhập tên model AI trong Cài đặt."),
            )
        }
        val base = current.aiBaseUrl.trim().trimEnd('/')
        val url = when {
            base.endsWith("/chat/completions") -> base
            base.endsWith("/v1") -> "$base/chat/completions"
            else -> "$base/v1/chat/completions"
        }
        val body = buildJsonObject {
            put("model", current.aiModel)
            put("temperature", temperature.coerceIn(0.0, 2.0))
            put("max_tokens", maxTokens.coerceIn(64, 8000))
            putJsonArray("messages") {
                messages.forEach { message ->
                    addJsonObject {
                        put("role", message.role)
                        put("content", message.content)
                    }
                }
            }
        }
        val request = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer ${current.aiKey}")
            .header("Content-Type", "application/json")
            .header("Accept", "application/json")
            .post(body.toString().toRequestBody("application/json".toMediaType()))
            .build()
        try {
            http.newCall(request).execute().use { response ->
                val text = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val message = parseError(text) ?: "Máy chủ AI trả lỗi ${response.code}."
                    val kind = when (response.code) {
                        401, 403 -> ErrorKind.UNAUTHORIZED
                        404 -> ErrorKind.NOT_FOUND
                        429 -> ErrorKind.SERVER
                        in 500..599 -> ErrorKind.SERVER
                        else -> ErrorKind.CLIENT
                    }
                    return@withContext ApiResult.Err(ApiError(kind, message, httpCode = response.code))
                }
                val root = runCatching {
                    com.hoangsub.core.json.JsonExt.json.parseToJsonElement(text)
                }.getOrNull()
                val content = extractContent(root)
                if (content.isNullOrBlank()) {
                    ApiResult.Err(ApiError(ErrorKind.PARSE, "AI trả về nội dung rỗng."))
                } else {
                    ApiResult.Ok(content.trim())
                }
            }
        } catch (e: java.net.SocketTimeoutException) {
            ApiResult.Err(ApiError.timeout(e))
        } catch (e: java.io.IOException) {
            ApiResult.Err(ApiError.network(e))
        } catch (e: Exception) {
            ApiResult.Err(ApiError(ErrorKind.UNKNOWN, e.message ?: "Lỗi không xác định.", cause = e))
        }
    }

    private fun extractContent(root: kotlinx.serialization.json.JsonElement?): String? {
        val obj = root as? JsonObject ?: return null
        val choices = obj["choices"] as? JsonArray ?: return null
        val first = choices.firstOrNull() as? JsonObject ?: return null
        val message = first["message"] as? JsonObject
        val content = message?.get("content")
        if (content is JsonPrimitive) return content.content
        if (content is JsonArray) {
            return content.mapNotNull { part ->
                val partObj = part as? JsonObject ?: return@mapNotNull null
                (partObj["text"] as? JsonPrimitive)?.content
            }.joinToString("\n").ifBlank { null }
        }
        return null
    }

    private fun parseError(text: String): String? {
        val root = runCatching {
            com.hoangsub.core.json.JsonExt.json.parseToJsonElement(text)
        }.getOrNull() as? JsonObject ?: return null
        val error = root["error"] as? JsonObject ?: return null
        return (error["message"] as? JsonPrimitive)?.content
    }

    companion object {
        /** Lệnh hệ thống dùng chung, không chứa prompt độc quyền của ứng dụng khác. */
        const val SYSTEM_VI = "Bạn là trợ lý biên tập phụ đề và video. " +
            "Trả lời bằng tiếng Việt, ngắn gọn, đúng trọng tâm. " +
            "Không bịa thông tin không có trong nội dung người dùng đưa."
    }
}
