package com.faris.island.ai

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AgentStepPromptAppContextTest {
    @Test
    fun appContextIsAddedOnlyWhenPresent() {
        val without = AgentStepPrompt.build(listOf("ok"), emptyList(), "L", "", "buka x", null, null)
        assertFalse(without.contains("Panduan app di depan"))
        val with = AgentStepPrompt.build(listOf("ok"), emptyList(), "L", "", "buka x", null, null, "Tombol kirim kanan bawah")
        assertTrue(with.contains("Panduan app di depan"))
        assertTrue(with.contains("Tombol kirim kanan bawah"))
    }
}
