package com.faris.island.island

import org.junit.Assert.assertEquals
import org.junit.Test

class CodeLyricTest {
    @Test
    fun lineBecomesCallWithArguments() {
        assertEquals("datang(lagi);", CodeLyric.display("datang lagi"))
    }

    @Test
    fun singleWordBecomesEmptyCall() {
        assertEquals("hai();", CodeLyric.display("hai"))
    }

    @Test
    fun blankLineStaysEmpty() {
        assertEquals("", CodeLyric.display("   "))
    }

    @Test
    fun keepsOriginalPunctuationInArguments() {
        assertEquals("aku(, kamu!);", CodeLyric.display("aku, kamu!"))
    }

    @Test
    fun annotatedTextMatchesDisplayText() {
        val line = "adakah sumur diladang"
        assertEquals(CodeLyric.display(line), CodeLyric.annotate(line).text)
    }
}
