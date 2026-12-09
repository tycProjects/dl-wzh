package com.faris.island.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WaHistoryTest {
    private fun raw(sender: String?, text: String, t: Long = 0L) = WaHistory.Raw(sender, text, t)

    @Test fun latestSenderIsTheGroupMemberNotTheGroup() {
        val r = WaHistory.build(listOf(raw("Budi", "halo"), raw("Siti", "siap")))
        assertEquals("Siti", r.latestSender)
        assertEquals(listOf("Budi"), r.previous.map { it.sender })
    }

    @Test fun previousExcludesNewestAndKeepsOrder() {
        val r = WaHistory.build(listOf(raw("A", "1"), raw("B", "2"), raw("A", "3")))
        assertEquals(listOf("1", "2"), r.previous.map { it.text })
    }

    @Test fun blankSenderIsTheUser() {
        val r = WaHistory.build(listOf(raw(null, "oke"), raw("Ummi", "ya")))
        assertTrue(r.previous.single().fromMe)
        assertFalse(r.previous.single().sender.isNotEmpty())
    }

    @Test fun capsCountAndLength() {
        val many = (1..20).map { raw("X$it", "m$it") } + raw("Z", "z".repeat(1_000))
        val r = WaHistory.build(many)
        assertEquals(WaHistory.MAX_PREVIOUS, r.previous.size)
        assertEquals("m20", r.previous.last().text)
        val long = WaHistory.build(listOf(raw("A", "b".repeat(1_000)), raw("B", "c")))
        assertEquals(WaHistory.MAX_LINE_CHARS, long.previous.single().text.length)
    }

    @Test fun emptyOrBlankGivesNothing() {
        assertNull(WaHistory.build(emptyList()).latestSender)
        assertTrue(WaHistory.build(listOf(raw("A", "  "))).previous.isEmpty())
    }

    @Test fun hueIsStablePerNameAndCaseInsensitive() {
        assertEquals(WaHistory.senderHue("Budi"), WaHistory.senderHue(" budi "), 0f)
        assertTrue(WaHistory.senderHue("Budi") in 0f..359f)
    }
}
