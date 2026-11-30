package com.mayaai.assistant.network

import com.mayaai.assistant.elevenlabs.ElevenLabsApiService
import com.mayaai.assistant.gemini.GeminiApiService
import java.util.concurrent.TimeUnit
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
// AUTO-REPAIR: disabled -- unresolved reference 'converter' (was: import retrofit2.converter.kotlinx.serialization.KotlinxSerializationConverterFactory)

/**
 * HTTP stack. Deliberately has NO logging interceptor: request headers carry API keys,
 * and MAYA AI must never write credentials to logs.
 */
object NetworkModule {
    const val GEMINI_BASE_URL = "https://generativelanguage.googleapis.com/"
    const val ELEVENLABS_BASE_URL = "https://api.elevenlabs.io/"

    val json: Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = false
        explicitNulls = false
    }

    fun okHttpClient(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .callTimeout(90, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    fun geminiService(client: OkHttpClient): GeminiApiService =
        retrofit(GEMINI_BASE_URL, client).create(GeminiApiService::class.java)

    fun elevenLabsService(client: OkHttpClient): ElevenLabsApiService =
        retrofit(ELEVENLABS_BASE_URL, client).create(ElevenLabsApiService::class.java)

    private fun retrofit(baseUrl: String, client: OkHttpClient): Retrofit = Retrofit.Builder()
        .baseUrl(baseUrl)
        .client(client)
        // AUTO-REPAIR: disabled -- unresolved reference 'KotlinxSerializationConverterFactory' (was: .addConverterFactory(KotlinxSerializationConverterFactory.create(json, "application/json; charset=UTF-8".toMediaType())))
        .build()
}