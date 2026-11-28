package com.example.domain.model

data class ElevenLabsVoiceOption(
    val id: String,
    val name: String,
    val description: String,
)

data class ApiConfig(
    val geminiApiKey: String = "",
    val geminiModel: String = DEFAULT_GEMINI_MODEL,
    val elevenLabsApiKey: String = "",
    val elevenLabsVoiceId: String = DEFAULT_ELEVENLABS_VOICE_ID,
) {
    val isGeminiConfigured: Boolean
        get() = geminiApiKey.isNotBlank()

    val isElevenLabsConfigured: Boolean
        get() = elevenLabsApiKey.isNotBlank() && elevenLabsVoiceId.isNotBlank()

    companion object {
        const val DEFAULT_GEMINI_MODEL = "gemini-2.5-flash"
        const val DEFAULT_ELEVENLABS_VOICE_ID = "JBFqnCBsd6RMkjVDRZzb"

        val GEMINI_MODEL_OPTIONS = listOf(
            "gemini-2.5-flash",
            "gemini-2.5-flash-lite",
            "gemini-2.5-pro",
        )

        val ELEVENLABS_PRESET_VOICES = listOf(
            ElevenLabsVoiceOption("JBFqnCBsd6RMkjVDRZzb", "George", "Warm British baritone"),
            ElevenLabsVoiceOption("21m00Tcm4TlvDq8ikWAM", "Rachel", "Clear studio narration"),
            ElevenLabsVoiceOption("ErXwobaYiN019PkySvjV", "Antoni", "Crisp assistant voice"),
            ElevenLabsVoiceOption("pNInz6obpgDQGcFmaJgB", "Adam", "Deep authoritative tone"),
        )
    }
}

sealed interface ApiConnectionTestResult {
    data object Idle : ApiConnectionTestResult
    data object Testing : ApiConnectionTestResult
    data class Success(val message: String) : ApiConnectionTestResult
    data class Error(val message: String) : ApiConnectionTestResult
}
