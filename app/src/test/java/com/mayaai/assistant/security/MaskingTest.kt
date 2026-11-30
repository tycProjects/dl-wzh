package com.mayaai.assistant.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class MaskingTest {
    @Test fun longKeyShowsOnlyEnds() {
        val masked = Masking.maskKey("AIzaSyABCDEFGHIJKLMNOP1234")
        assertEquals("AIza" + "•".repeat(16) + "1234", masked)
        assertFalse(masked.contains("ABCDEFGH"))
    }

    @Test fun shortSecretFullyMasked() = assertEquals("•••••", Masking.maskKey("short"))

    @Test fun emptyStaysEmpty() = assertEquals("", Masking.maskKey("   "))
}
