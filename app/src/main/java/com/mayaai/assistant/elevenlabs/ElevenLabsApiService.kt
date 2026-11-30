package com.mayaai.assistant.elevenlabs

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/** ElevenLabs Text-to-Speech: `POST /v1/text-to-speech/{voice_id}` returns raw audio bytes. */
interface ElevenLabsApiService {
    @POST("v1/text-to-speech/{voiceId}")
    suspend fun synthesize(
        @Path("voiceId") voiceId: String,
        @Header("xi-api-key") apiKey: String,
        @Header("Accept") accept: String,
        @Query("output_format") outputFormat: String,
        @Body body: TtsRequest,
    ): Response<ResponseBody>
}

@Serializable
data class TtsRequest(
    val text: String,
    @SerialName("model_id") val modelId: String,
)
