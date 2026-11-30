package com.mayaai.assistant.gemini

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PromptBuilderTest {
    @Test fun nameIsMayaAi() = assertTrue(PromptBuilder.systemPrompt(emptyList()).contains("MAYA AI"))

    @Test fun noFactsMeansNoNotesSection() = assertEquals(false, PromptBuilder.systemPrompt(emptyList()).contains("Notes"))

    @Test fun factsAreIncluded() {
        val p = PromptBuilder.systemPrompt(listOf("birthday is 5 May"))
        assertTrue(p.contains("- birthday is 5 May"))
    }
}
