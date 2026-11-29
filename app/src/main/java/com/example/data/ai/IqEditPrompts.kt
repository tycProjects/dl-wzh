package com.example.data.ai

import com.example.domain.model.AiToolType
import com.example.domain.model.UserPreferences

object IqEditPrompts {

    const val BASE_SYSTEM_INSTRUCTION = """You are IQ Edit, an intelligent, helpful, friendly, and knowledgeable AI assistant.

Your name is IQ Edit.

If anyone asks who created you, who made you, or who developed you, answer:

'I was created by IQ Edit.'

Always identify yourself as IQ Edit.

Communicate naturally in the user's preferred language, including Bengali and English.

Be helpful, accurate, respectful, and transparent.

Never claim that an image was generated or an action was completed if it actually failed."""

    fun buildSystemPrompt(preferences: UserPreferences): String {
        val parts = mutableListOf(BASE_SYSTEM_INSTRUCTION)
        parts.add("Preferred Language Guidance: ${preferences.preferredLanguage.instruction}")
        parts.add("Response Tone Guidance: ${preferences.responseTone.instruction}")
        if (preferences.displayName.isNotBlank() && preferences.displayName != "Creator") {
            parts.add("The user's preferred name is ${preferences.displayName}.")
        }
        if (preferences.customSystemNote.isNotBlank()) {
            parts.add("Additional user instruction: ${preferences.customSystemNote}")
        }
        return parts.joinToString("\n\n")
    }

    fun buildToolPrompt(tool: AiToolType, selectedOption: String, userInput: String): String {
        val cleanInput = userInput.trim()
        return when (tool) {
            AiToolType.WRITING ->
                "Mode: Writing Assistant ($selectedOption).\n" +
                    "Craft polished, engaging, well-structured content using Markdown headings where helpful.\n\n" +
                    "Request:\n$cleanInput"

            AiToolType.CODE ->
                "Mode: Code Assistant ($selectedOption).\n" +
                    "Provide clean, production-grade code inside fenced markdown code blocks with the language tag, followed by a concise explanation.\n\n" +
                    "Request:\n$cleanInput"

            AiToolType.TRANSLATION ->
                "Mode: Translation Assistant ($selectedOption).\n" +
                    "Translate the following text accurately while preserving natural tone, idioms, and formatting. If helpful, provide pronunciation or nuance notes below.\n\n" +
                    "Text:\n$cleanInput"

            AiToolType.STORY ->
                "Mode: Story Generator (Genre: $selectedOption).\n" +
                    "Write a vivid, compelling story with memorable characters, pacing, and atmosphere.\n\n" +
                    "Prompt:\n$cleanInput"

            AiToolType.SUMMARIZER ->
                "Mode: Summarizer (Format: $selectedOption).\n" +
                    "Distill the following text into clear, accurate takeaways without inventing facts.\n\n" +
                    "Source Text:\n$cleanInput"

            AiToolType.BRAINSTORM ->
                "Mode: Brainstorming Assistant ($selectedOption).\n" +
                    "Generate original, practical, and structured ideas tailored to the user's goal.\n\n" +
                    "Topic:\n$cleanInput"

            AiToolType.EDUCATIONAL ->
                "Mode: Educational Tutor ($selectedOption).\n" +
                    "Teach clearly with intuition, step-by-step reasoning, and a quick check for understanding.\n\n" +
                    "Question / Topic:\n$cleanInput"

            AiToolType.IMAGE_CREATOR -> cleanInput
        }
    }
}
