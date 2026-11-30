package com.mayaai.assistant.network

import java.io.IOException
import java.io.InterruptedIOException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.UnknownHostException
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Pure (Android-free) mapping from HTTP status codes / exceptions to [MayaError].
 * Kept separate from the repositories so it can be unit tested on the JVM.
 * Never includes request headers or keys in any message.
 */
object ApiErrorClassifier {
    enum class Service { GEMINI, ELEVENLABS }

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    fun gemini(httpCode: Int, body: String?, model: String): MayaError {
        val (status, message) = parseGeminiError(body)
        val msg = message.lowercase()
        return when {
            httpCode == 429 || status == "RESOURCE_EXHAUSTED" -> MayaError.GeminiQuota()
            msg.contains("location is not supported") ->
                MayaError.GeminiUnavailable("Gemini is not available in your region")
            httpCode == 401 || httpCode == 403 -> MayaError.GeminiInvalidKey()
            httpCode == 400 && (msg.contains("api key") || msg.contains("api_key")) ->
                MayaError.GeminiInvalidKey()
            httpCode == 404 || status == "NOT_FOUND" -> MayaError.GeminiModelNotFound(model)
            httpCode in 500..599 -> MayaError.GeminiUnavailable("server error $httpCode", retryable = true)
            else -> MayaError.GeminiUnavailable(
                "HTTP $httpCode" + if (status.isNotEmpty()) " $status" else "",
            )
        }
    }

    fun elevenLabs(httpCode: Int, body: String?): MayaError {
        val (status, message) = parseElevenError(body)
        val msg = message.lowercase()
        return when {
            status == "quota_exceeded" || msg.contains("quota") || msg.contains("character limit") ->
                MayaError.ElevenQuota()
            status == "voice_not_found" || status == "invalid_uid" || httpCode == 404 ->
                MayaError.ElevenInvalidVoice()
            httpCode == 401 || httpCode == 403 || status == "invalid_api_key" ->
                MayaError.ElevenInvalidKey()
            httpCode == 400 && msg.contains("voice") -> MayaError.ElevenInvalidVoice()
            httpCode == 429 ->
                MayaError.ElevenUnavailable("rate limit or too many concurrent requests", retryable = true)
            httpCode in 500..599 -> MayaError.ElevenUnavailable("server error $httpCode", retryable = true)
            else -> MayaError.ElevenUnavailable(
                "HTTP $httpCode" + if (status.isNotEmpty()) " $status" else "",
            )
        }
    }

    fun fromThrowable(t: Throwable, service: Service): MayaError = when (t) {
        is SerializationException -> when (service) {
            Service.GEMINI -> MayaError.GeminiBadResponse("invalid JSON")
            Service.ELEVENLABS -> MayaError.ElevenUnavailable("unreadable response")
        }
        is InterruptedIOException -> MayaError.Timeout() // includes SocketTimeoutException
        is UnknownHostException, is ConnectException, is NoRouteToHostException -> MayaError.Offline()
        is IOException -> unavailable(service, t.javaClass.simpleName, retryable = true)
        else -> MayaError.Unknown(t.javaClass.simpleName)
    }

    private fun unavailable(service: Service, detail: String, retryable: Boolean): MayaError = when (service) {
        Service.GEMINI -> MayaError.GeminiUnavailable(detail, retryable)
        Service.ELEVENLABS -> MayaError.ElevenUnavailable(detail, retryable)
    }

    /** Gemini error body: {"error":{"code":429,"message":"...","status":"RESOURCE_EXHAUSTED"}} */
    internal fun parseGeminiError(body: String?): Pair<String, String> {
        if (body.isNullOrBlank()) return "" to ""
        return try {
            val err = json.parseToJsonElement(body).jsonObject["error"]?.jsonObject
            val status = err?.get("status")?.jsonPrimitive?.contentOrNull ?: ""
            val message = err?.get("message")?.jsonPrimitive?.contentOrNull ?: ""
            status to message
        } catch (e: Exception) {
            "" to ""
        }
    }

    /** ElevenLabs error body: {"detail":{"status":"...","message":"..."}} or {"detail":"text"} or an array. */
    internal fun parseElevenError(body: String?): Pair<String, String> {
        if (body.isNullOrBlank()) return "" to ""
        return try {
            val detail = json.parseToJsonElement(body).jsonObject["detail"]
            when (detail) {
                is JsonObject -> {
                    val status = detail["status"]?.jsonPrimitive?.contentOrNull ?: ""
                    val message = detail["message"]?.jsonPrimitive?.contentOrNull ?: ""
                    status.lowercase() to message
                }
                is JsonPrimitive -> "" to (detail.contentOrNull ?: "")
                is JsonArray -> "" to detail.toString().take(200)
                else -> "" to ""
            }
        } catch (e: Exception) {
            "" to ""
        }
    }
}
