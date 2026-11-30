package com.mayaai.assistant.gemini

import kotlinx.serialization.Serializable

@Serializable
data class GeminiResponse(
    val candidates: List<Candidate> = emptyList(),
    val promptFeedback: PromptFeedback? = null,
)

@Serializable
data class Candidate(
    val content: Content? = null,
    val finishReason: String? = null,
)

@Serializable
data class PromptFeedback(
    val blockReason: String? = null,
)

/** Response of `GET /v1beta/models`. */
@Serializable
data class GeminiModelList(
    val models: List<GeminiModelInfo> = emptyList(),
    val nextPageToken: String? = null,
)

@Serializable
data class GeminiModelInfo(
    /** Fully qualified, e.g. "models/gemini-2.5-flash". */
    val name: String,
    val displayName: String? = null,
    val supportedGenerationMethods: List<String> = emptyList(),
)

/** Joined text of the first candidate, or null if the response contains no text. */
fun GeminiResponse.extractText(): String? =
    candidates.firstOrNull()
        ?.content
        ?.parts
        ?.mapNotNull { it.text }
        ?.joinToString("")
        ?.trim()
        ?.takeIf { it.isNotEmpty() }

/** Model ids that support text generation, without the "models/" prefix, newest-looking names first. */
fun GeminiModelList.generationModelIds(): List<String> =
    models.asSequence()
        .filter { "generateContent" in it.supportedGenerationMethods }
        .map { it.name.removePrefix("models/") }
        .filter { it.startsWith("gemini") }
        .distinct()
        .sortedDescending()
        .toList()
