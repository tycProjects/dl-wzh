package com.mayaai.assistant.gemini

import kotlinx.serialization.Serializable

/** Request body for `POST /v1beta/models/{model}:generateContent`. Field names match the REST API. */
@Serializable
data class GeminiRequest(
    val contents: List<Content>,
    val systemInstruction: Content? = null,
    val generationConfig: GenerationConfig? = null,
)

@Serializable
data class Content(
    val role: String? = null,
    val parts: List<Part>,
)

@Serializable
data class Part(
    val text: String? = null,
    val inlineData: InlineData? = null,
)

@Serializable
data class InlineData(
    val mimeType: String,
    /** Base64 payload without data-URI prefix. */
    val data: String,
)

@Serializable
data class GenerationConfig(
    val temperature: Float? = null,
    val maxOutputTokens: Int? = null,
)
