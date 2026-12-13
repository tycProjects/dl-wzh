package com.hoangsub.core.subtitle

import com.hoangsub.core.model.SubtitleFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SubtitleCodecTest {

    @Test
    fun `parses SRT with BOM CRLF and multiline text`() {
        val content = "\uFEFF1\r\n00:00:01,000 --> 00:00:03,500\r\nXin chào\r\ndòng hai\r\n\r\n" +
            "2\r\n00:00:04,000 --> 00:00:06,000\r\nTạm biệt\r\n"
        val cues = SubtitleCodec.parse(content)
        assertEquals(2, cues.size)
        assertEquals(1000L, cues[0].startMs)
        assertEquals(3500L, cues[0].endMs)
        assertEquals("Xin chào\ndòng hai", cues[0].text)
        assertEquals(4000L, cues[1].startMs)
    }

    @Test
    fun `parses SRT timing with settings on the end line`() {
        val content = "1\n00:00:01,000 --> 00:00:02,500 align:start position:0%\nHello\n"
        val cues = SubtitleCodec.parse(content)
        assertEquals(1, cues.size)
        assertEquals(2500L, cues[0].endMs)
        assertEquals("Hello", cues[0].text)
    }

    @Test
    fun `parses VTT`() {
        val content = "WEBVTT\n\nNOTE đoạn ghi chú\n\ncue-1\n00:01.000 --> 00:03.500\nXin chào\n\n" +
            "00:00:05.000 --> 00:00:07.000\nThế giới\n"
        val cues = SubtitleCodec.parse(content)
        assertEquals(2, cues.size)
        assertEquals(1000L, cues[0].startMs)
        assertEquals(3500L, cues[0].endMs)
        assertEquals("Thế giới", cues[1].text)
    }

    @Test
    fun `parses ASS and removes override tags`() {
        val content = """
            [Script Info]
            Title: test

            [Events]
            Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text
            Dialogue: 0,0:00:01.00,0:00:03.50,Default,,0,0,0,,{\i1}Xin chào{\i0}\NThế giới
        """.trimIndent()
        val cues = SubtitleCodec.parse(content, SubtitleFormat.ASS)
        assertEquals(1, cues.size)
        assertEquals(1000L, cues[0].startMs)
        assertEquals(3500L, cues[0].endMs)
        assertEquals("Xin chào\nThế giới", cues[0].text)
    }

    @Test
    fun `exports valid SRT`() {
        val cues = SubtitleCodec.parse("1\n00:00:01,000 --> 00:00:02,000\nHello\n")
        val output = SubtitleCodec.serialize(cues, SubtitleFormat.SRT)
        assertTrue(output.startsWith("1\n00:00:01,000 --> 00:00:02,000\nHello"))
        val roundtrip = SubtitleCodec.parse(output)
        assertEquals(1, roundtrip.size)
        assertEquals("Hello", roundtrip[0].text)
    }

    @Test
    fun `detects formats`() {
        assertEquals(SubtitleFormat.SRT, SubtitleCodec.detect("1\n00:00:01,000 --> 00:00:02,000\nHi"))
        assertEquals(SubtitleFormat.VTT, SubtitleCodec.detect("WEBVTT\n\n00:01.000 --> 00:02.000\nHi"))
        assertEquals(SubtitleFormat.ASS, SubtitleCodec.detect("[Script Info]\n[Events]\n"))
    }

    @Test
    fun `invalid timings are skipped instead of crashing`() {
        val content = "1\nbad --> time\nHello\n\n2\n00:00:03,000 --> 00:00:02,000\nWrong\n"
        assertTrue(SubtitleCodec.parse(content).isEmpty())
        assertNotNull(Timecode.parse("00:00:01,500"))
    }
}
