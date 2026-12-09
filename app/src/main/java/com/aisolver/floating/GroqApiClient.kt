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
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(35, TimeUnit.SECONDS)
        .build()

    fun generateAllAnswerKeys(apiKey: String, screenContent: String): String {
        val prompt = """
            Berikut adalah teks soal dan pilihan jawaban yang terbaca dari layar aplikasi ujian/kuis:

            $screenContent

            Tugasmu:
            1. Identifikasi SEMUA soal yang ada di teks tersebut secara berurutan (Nomor 1, 2, 3, dst.).
            2. Tentukan kunci jawaban yang paling benar untuk masing-masing soal berdasarkan pilihan yang tersedia (atau jawaban singkat jika soal isian).
            3. Tulis hasilnya dengan format rapi dan singkat seperti ini:
               1. [Ringkasan singkat soal]
                  Jawaban: [Huruf/Teks jawaban yang benar]

               2. [Ringkasan singkat soal]
                  Jawaban: [Huruf/Teks jawaban yang benar]

            Jangan tulis pembukaan atau penutup yang panjang. Langsung daftar kunci jawaban semua soal.
        """.trimIndent()

        val messages = JSONArray().apply {
            put(JSONObject().apply {
                put("role", "system")
                put("content", "Kamu adalah asisten pembuat kunci jawaban soal yang akurat, ringkas, dan jelas dalam Bahasa Indonesia.")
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
            put("max_tokens", 1200)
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
            return json.getJSONArray("choices")
                .getJSONObject(0)
                .getJSONObject("message")
                .getString("content")
                .trim()
        }
    }
}
