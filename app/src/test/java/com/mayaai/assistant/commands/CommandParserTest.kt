package com.mayaai.assistant.commands

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CommandParserTest {
    private fun parse(s: String) = CommandParser.parse(s)

    @Test fun wakeWordIsStrippedButNamesAreKept() {
        assertEquals("YouTube kholo", parse("MAYA AI, YouTube kholo.").raw)
        assertEquals("Mayank ko call karo", parse("Mayank ko call karo").raw)
    }

    @Test fun youtubeOpen() {
        val c = parse("MAYA AI, YouTube kholo.")
        assertEquals(CommandType.OPEN_APP, c.type)
        assertEquals("YouTube", c.target)
    }

    @Test fun chromeOpen() {
        val c = parse("MAYA AI, Chrome open karo.")
        assertEquals(CommandType.OPEN_APP, c.type)
        assertEquals("Chrome", c.target)
    }

    @Test fun callContact() {
        val c = parse("MAYA AI, Mummy ko call karo.")
        assertEquals(CommandType.CALL_CONTACT, c.type)
        assertEquals("Mummy", c.target)
    }

    @Test fun whatsappMessage() {
        val c = parse("MAYA AI, Rahul ko WhatsApp message bhejo.")
        assertEquals(CommandType.SEND_MESSAGE, c.type)
        assertEquals("Rahul", c.target)
        assertEquals(MessageApp.WHATSAPP, c.messageApp)
        assertNull(c.body)
    }

    @Test fun smsMessage() {
        val c = parse("Rahul ko SMS bhejo")
        assertEquals(CommandType.SEND_MESSAGE, c.type)
        assertEquals(MessageApp.SMS, c.messageApp)
    }

    @Test fun youtubeSearchExtractsQuery() {
        val c = parse("MAYA AI, YouTube par Bangla technology tutorial search karo.")
        assertEquals(CommandType.PLAY_YOUTUBE, c.type)
        assertEquals("Bangla technology tutorial", c.target)
    }

    @Test fun youtubeSearchSong() {
        val c = parse("MAYA AI, Arijit Singh ka gana YouTube par search karo.")
        assertEquals(CommandType.PLAY_YOUTUBE, c.type)
    }

    @Test fun rememberFact() {
        val c = parse("yaad rakho ki mera birthday 5 May hai")
        assertEquals(CommandType.MEMORY, c.type)
        assertEquals(MemoryOp.REMEMBER, c.memoryOp)
        assertEquals("mera birthday 5 May hai", c.target)
    }

    @Test fun cameraAndSettings() {
        assertEquals(CommandType.CAMERA, parse("camera kholo").type)
        assertEquals(CommandType.SETTINGS, parse("settings kholo").type)
    }

    @Test fun ordinaryQuestionIsChat() {
        assertEquals(CommandType.CHAT, parse("India ki rajdhani kya hai").type)
        assertEquals(CommandType.CHAT, parse("open source kya hota hai").type)
    }

    @Test fun stopPhrase() {
        val c = parse("MAYA AI, band karo")
        assertEquals(CommandType.SYSTEM_ACTION, c.type)
        assertEquals(SystemAction.STOP_CONVERSATION, c.systemAction)
    }

    @Test fun wakeWordAloneIsEmptyChat() {
        val c = parse("MAYA AI")
        assertEquals(CommandType.CHAT, c.type)
        assertEquals("", c.raw)
    }
}
