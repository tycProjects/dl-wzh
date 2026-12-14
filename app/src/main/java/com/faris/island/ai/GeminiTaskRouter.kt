package com.faris.island.ai

/** Tasks that the current Aether Island client can route to a Gemini API model. */
enum class GeminiTask {
    CHAT,
    COMPLEX_REASONING,
    SCREEN_ANALYSIS,
    IMAGE_UNDERSTANDING,
    IMAGE_GENERATION,
    VIDEO_GENERATION,
    EMBEDDINGS,
    DEEP_RESEARCH
}

/**
 * Capability-aware model selection. The live models.list response is the authority for
 * availability and supported API methods; the small modality catalog only narrows the
 * tasks that can safely be sent through this app's currently implemented REST clients.
 * No model is selected merely because its name looks plausible.
 */
object GeminiTaskRouter {
    private val visionFamilies = listOf(
        "gemini-3", "gemini-2.5", "gemini-2.0-flash"
    )

    fun supports(task: GeminiTask, model: GeminiModelDescriptor): Boolean {
        val id = model.id.lowercase().removePrefix("models/")
        return when (task) {
            GeminiTask.CHAT -> "generateContent" in model.supportedMethods && AiClient.isUsableGeminiChat(id)
            GeminiTask.COMPLEX_REASONING -> "generateContent" in model.supportedMethods &&
                (id.startsWith("gemini-3-pro") || id.startsWith("gemini-2.5-pro"))
            GeminiTask.SCREEN_ANALYSIS, GeminiTask.IMAGE_UNDERSTANDING ->
                "generateContent" in model.supportedMethods &&
                    AiClient.isUsableGeminiChat(id) && visionFamilies.any { id.startsWith(it) }
            GeminiTask.IMAGE_GENERATION ->
                "generateContent" in model.supportedMethods && id in ModelPicker.GEMINI_IMAGE_CATALOG
            // These remaining tasks need separate video/embedding/Research transports.
            // They intentionally cannot fall through to ordinary generateContent chat.
            GeminiTask.VIDEO_GENERATION,
            GeminiTask.EMBEDDINGS,
            GeminiTask.DEEP_RESEARCH -> false
        }
    }

    /** Keep the currently selected model if valid; otherwise choose the preferred live option. */
    fun select(
        task: GeminiTask,
        catalog: List<GeminiModelDescriptor>,
        preferredModelId: String? = null
    ): String? {
        val available = catalog.filter { supports(task, it) }
        val preferred = preferredModelId?.removePrefix("models/")
        // A model explicitly selected by the user wins whenever it supports this task.
        // Automatic preference is used only when no valid user selection exists.
        if (preferred != null && available.any { it.id == preferred }) return preferred
        val ids = available.map { it.id }
        return when (task) {
            GeminiTask.CHAT -> ModelPicker.pickGeminiChat(ids)
            GeminiTask.COMPLEX_REASONING -> listOf(
                "gemini-3-pro-preview", "gemini-3-pro", "gemini-2.5-pro"
            ).firstOrNull { it in ids }
            GeminiTask.SCREEN_ANALYSIS, GeminiTask.IMAGE_UNDERSTANDING ->
                ModelPicker.pickGeminiChat(ids)
            GeminiTask.IMAGE_GENERATION -> ModelPicker.pickGeminiImage(ids)
            else -> null
        }
    }


}
