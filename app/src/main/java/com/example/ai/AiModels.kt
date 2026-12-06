package com.example.ai

enum class AiProvider(
    val label: String,
    val defaultModel: String,
    val defaultBaseUrl: String,
    val keyHint: String
) {
    GEMINI(
        label = "Google Gemini",
        defaultModel = "gemini-2.5-flash",
        defaultBaseUrl = "https://generativelanguage.googleapis.com/v1beta",
        keyHint = "AIza..."
    ),
    ANTHROPIC(
        label = "Anthropic Claude",
        defaultModel = "claude-sonnet-5-5",
        defaultBaseUrl = "https://api.anthropic.com/v1",
        keyHint = "sk-ant-..."
    ),
    OPENAI_COMPATIBLE(
        label = "OpenAI / Kompatibel",
        defaultModel = "gpt-4o",
        defaultBaseUrl = "https://api.openai.com/v1",
        keyHint = "sk-..."
    )
}

data class AiSettings(
    val provider: AiProvider = AiProvider.GEMINI,
    val model: String = AiProvider.GEMINI.defaultModel,
    val baseUrl: String = AiProvider.GEMINI.defaultBaseUrl,
    val apiKey: String = ""
) {
    val isReady: Boolean get() = apiKey.isNotBlank() && model.isNotBlank() && baseUrl.isNotBlank()
}

data class AiImage(val mimeType: String, val base64: String)

data class AiMessage(
    val role: Role,
    val text: String,
    val images: List<AiImage> = emptyList()
) {
    enum class Role { USER, ASSISTANT }
}

data class AiReply(
    val text: String,
    /** true bila model berhenti karena batas token (jawaban terpotong). */
    val truncated: Boolean
)

class AiException(message: String, val httpCode: Int? = null) : Exception(message)
