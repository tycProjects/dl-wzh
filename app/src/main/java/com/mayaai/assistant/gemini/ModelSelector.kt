package com.mayaai.assistant.gemini

/** Pure logic for choosing a currently available Gemini model, so no model name is hard-coded. */
object ModelSelector {

    /** Last-resort alias used only if the model list cannot be fetched. */
    const val FALLBACK_ALIAS = "gemini-flash-latest"

    private val stableFlash = Regex("^gemini-(\\d+(?:\\.\\d+)?)-flash\$")

    /** Names (without the "models/" prefix) of models that can generate content. */
    fun generationModels(models: List<GeminiModelInfo>): List<String> =
        models.filter { it.supportedGenerationMethods?.contains("generateContent") == true }
            .map { it.name.removePrefix("models/") }
            .filter { it.startsWith("gemini") }
            .sorted()

    /**
     * Prefers the highest-version stable "gemini-X-flash" model; otherwise any flash model that is not a
     * lite/preview/experimental/special-purpose variant; otherwise the first generation-capable model.
     */
    fun pickDefault(available: List<String>): String? {
        available.mapNotNull { name ->
            stableFlash.matchEntire(name)?.let { name to it.groupValues[1].toDouble() }
        }.maxByOrNull { it.second }?.let { return it.first }

        val excluded = listOf("lite", "preview", "exp", "image", "tts", "live", "audio", "thinking", "embedding")
        available.filter { n -> "flash" in n && excluded.none { it in n } }.lastOrNull()?.let { return it }
        return available.firstOrNull()
    }
}
