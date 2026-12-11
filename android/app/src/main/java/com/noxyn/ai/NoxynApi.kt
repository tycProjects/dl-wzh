package com.noxyn.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class ApiReply(
    val text: String,
    val conversationId: String?,
    val details: String? = null
)

object NoxynApi {
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(760, TimeUnit.SECONDS)
        .callTimeout(790, TimeUnit.SECONDS)
        .build()

    suspend fun send(
        baseUrl: String,
        message: String,
        agent: String,
        model: String,
        conversationId: String?
    ): ApiReply = withContext(Dispatchers.IO) {
        val payload = JSONObject()
            .put("message", message)
            .put("agent", agent)
            .put("model", model)
        if (!conversationId.isNullOrBlank()) payload.put("conversation_id", conversationId)
        request(baseUrl, "/v1/chat", payload, conversationId)
    }

    suspend fun runTeam(
        baseUrl: String,
        message: String,
        model: String,
        conversationId: String?
    ): ApiReply = withContext(Dispatchers.IO) {
        val payload = JSONObject()
            .put("message", message)
            .put("model", model)
        if (!conversationId.isNullOrBlank()) payload.put("conversation_id", conversationId)
        request(baseUrl, "/v1/agent/run", payload, conversationId, teamResponse = true)
    }

    private fun request(
        baseUrl: String,
        path: String,
        payload: JSONObject,
        fallbackConversationId: String?,
        teamResponse: Boolean = false
    ): ApiReply {
        return try {
            val body = payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
            val request = Request.Builder()
                .url(baseUrl.trim().trimEnd('/') + path)
                .post(body)
                .build()
            client.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    ApiReply("Backend error ${response.code}: ${raw.take(700)}", fallbackConversationId)
                } else {
                    val data = JSONObject(raw)
                    val reply = data.optString("reply", "The backend returned an empty response.")
                    val conversationId = data.optString("conversation_id")
                        .takeIf { it.isNotBlank() } ?: fallbackConversationId
                    val details = if (teamResponse) {
                        val completed = data.optInt("specialists_completed", 0)
                        val failed = data.optJSONObject("specialists_failed")?.length() ?: 0
                        val taskId = data.optString("task_id", "")
                        buildString {
                            append("FABLE team run · $completed specialists completed")
                            if (failed > 0) append(" · $failed failed")
                            if (taskId.isNotBlank()) append(" · task $taskId")
                        }
                    } else {
                        "${data.optString("agent", "FABLE")} · ${data.optString("model", "server model")}"
                    }
                    ApiReply(reply, conversationId, details)
                }
            }
        } catch (error: Exception) {
            ApiReply(
                "Couldn't reach the NØXYN backend. Check the backend URL and connection. Details: ${error.message ?: "unknown error"}",
                fallbackConversationId
            )
        }
    }
}
