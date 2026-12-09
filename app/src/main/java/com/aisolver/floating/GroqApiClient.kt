package com.aisolver.floating

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

object GroqApiClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    fun solveMultipleChoice(apiKey: String, question: String, options: List<String>): Int {
        val optionsFormatted = options.mapIndexed { index, text -> "$index: $text" }.joinToString("\n")
        val prompt = """
            Pilih SATU indeks jawaban yang paling benar (0 sampai ${options.size - 1}) untuk soal berikut.
            Soal:
            $question

            Pilihan Jawaban:
            $optionsFormatted

            Balas HANYA dengan satu angka indeks jawaban yang benar. Jangan tulis penjelasan.
        """.trimIndent()

        val messages = JSONArray().apply {
            put(JSONObject().apply {
                put("role", "system")
                put("content", "Jawab hanya dengan satu angka indeks pilihan yang tepat.")
            })
            put(JSONObject().apply {
                put("role", "user")
                put("content", prompt)
            })
        }

        val payload = JSONObject().apply {
            put("model", "llama-3.3-70b-versatile")
            put("messages", messages)
            put("temperature", 0.1)
            put("max_tokens", 10)
        }

        val request = Request.Builder()
            .url("https://api.groq.com/openai/v1/chat/completions")
            .addHeader("Authorization", "Bearer $apiKey")
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody("application/json".toMediaType()))
            .build()

        client.newCall(request).execute().use { response ->
            val bodyStr = response.body?.string() ?: ""
            if (!response.isSuccessful) {
                throw Exception("Groq HTTP ${response.code}")
            }
            val json = JSONObject(bodyStr)
            val content = json.getJSONArray("choices")
                .getJSONObject(0)
                .getJSONObject("message")
                .getString("content")
                .trim()

            val numberMatch = Regex("\\d+").find(content)?.value?.toIntOrNull() ?: 0
            return if (numberMatch in options.indices) numberMatch else 0
        }
    }
}
