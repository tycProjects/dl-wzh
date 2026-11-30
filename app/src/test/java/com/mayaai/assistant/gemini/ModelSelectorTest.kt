package com.mayaai.assistant.gemini

import org.junit.Assert.assertEquals
import org.junit.Test

class ModelSelectorTest {
    @Test fun picksHighestStableFlash() {
        val names = listOf("gemini-2.0-flash", "gemini-2.5-flash", "gemini-2.5-flash-lite", "gemini-2.5-pro")
        assertEquals("gemini-2.5-flash", ModelSelector.pickDefault(names))
    }

    @Test fun listParsingKeepsOnlyGenerateContent() {
        val list = GeminiModelList(
            models = listOf(
                GeminiModelInfo("models/gemini-2.5-flash", supportedGenerationMethods = listOf("generateContent")),
                GeminiModelInfo("models/text-embedding-004", supportedGenerationMethods = listOf("embedContent")),
            ),
        )
        assertEquals(listOf("gemini-2.5-flash"), list.generationModelIds())
    }
}
