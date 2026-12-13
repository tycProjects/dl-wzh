package com.hoangsub.core.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TextUtilsTest {

    @Test
    fun `normalizes punctuation and spaces`() {
        assertEquals("xin chao cac ban", TextUtils.normalizeForMatch("  Xin chào, các bạn!  "))
    }

    @Test
    fun `detects CJK and similarity`() {
        assertTrue(TextUtils.isMostlyCjk("你好世界"))
        assertEquals(1.0, TextUtils.similarity("你好世界", "你好世界"), 0.001)
        assertTrue(TextUtils.similarity("你好世界", "你好，世界") > 0.8)
        assertTrue(TextUtils.similarity("hello", "goodbye") < 0.5)
    }

    @Test
    fun `wraps long latin text`() {
        val wrapped = TextUtils.wrapForOverlay("Đây là một câu phụ đề rất dài cần được ngắt dòng", 20)
        assertTrue(wrapped.contains("\n"))
        assertTrue(wrapped.lines().all { it.length <= 22 })
    }

    @Test
    fun `wraps CJK without spaces`() {
        val wrapped = TextUtils.wrapForOverlay("你好世界你好世界你好世界", 4)
        assertEquals(3, wrapped.lines().size)
        assertTrue(wrapped.lines().all { it.length <= 4 })
    }

    @Test
    fun `cleans html and ass tags`() {
        assertEquals("Xin chào\nThế giới", TextUtils.cleanForOverlay("<i>Xin chào</i>\\NThế giới"))
    }
}
