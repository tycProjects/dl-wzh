package com.mayaai.assistant.gemini

/** Builds the system instruction. Pure function, unit tested. */
object PromptBuilder {
    private const val BASE =
        "You are MAYA AI, a friendly and capable voice assistant inside an Android app. " +
            "Your replies are spoken aloud, so keep them short (one to three sentences unless the user asks for detail), " +
            "natural and conversational, with no markdown, no emojis, no bullet lists and no code blocks. " +
            "Reply in the language the user spoke (English, Hindi/Hinglish or Bangla). " +
            "Phone actions such as calling, messaging and opening apps are performed by the app itself, " +
            "so never claim you did them. " +
            "You only know what is in this conversation and in the notes below; never pretend to remember anything else."

    fun systemPrompt(memoryFacts: List<String>): String {
        if (memoryFacts.isEmpty()) return BASE
        val notes = memoryFacts.joinToString("\n") { "- $it" }
        return "$BASE\n\nNotes the user explicitly asked you to remember:\n$notes"
    }

    const val IMAGE_DEFAULT_PROMPT =
        "Describe this image clearly and concisely. Mention the main subjects, any visible text, and anything notable."
}
