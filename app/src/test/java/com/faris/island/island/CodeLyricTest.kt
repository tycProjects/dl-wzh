package com.faris.island.island

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CodeLyricTest {
    @Test
    fun lyricTextStaysIntactInsideCode() {
        val line = "datang lagi"
        assertTrue(CodeLyric.display(line).contains(line))
    }

    @Test
    fun lineLooksLikeCodeStatement() {
        val shown = CodeLyric.display("datang lagi")
        assertTrue(shown.endsWith(";") || shown.startsWith("// "))
    }

    @Test
    fun blankLineStaysEmpty() {
        assertEquals("", CodeLyric.display("   "))
    }

    @Test
    fun quotesAreEscapedLikeRealCode() {
        val shown = CodeLyric.display("aku \"kamu\"")
        val escaped = "\\\"kamu\\\""
        assertTrue(shown.contains(escaped) || shown.startsWith("// "))
    }

    @Test
    fun samePatternForSameLine() {
        assertEquals(CodeLyric.display("hujan turun"), CodeLyric.display("hujan turun"))
    }

    @Test
    fun annotatedTextMatchesDisplayText() {
        val line = "adakah sumur diladang"
        assertEquals(CodeLyric.display(line), CodeLyric.annotate(line).text)
    }
}
