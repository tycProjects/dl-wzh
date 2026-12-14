package com.faris.island.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalHttpUrlTest {
    @Test
    fun onlyThisDeviceMayUseHttp() {
        assertTrue(AiClient.isLocalHttpUrl("http://127.0.0.1:11434/v1"))
        assertTrue(AiClient.isLocalHttpUrl("http://localhost:1234/v1"))
    }

    @Test
    fun everyOtherHttpHostIsRejected() {
        assertFalse(AiClient.isLocalHttpUrl("http://api.example.com/v1"))
        assertFalse(AiClient.isLocalHttpUrl("http://192.168.1.20:8080"))
        assertFalse(AiClient.isLocalHttpUrl("http://10.0.0.5/v1"))
        assertFalse(AiClient.isLocalHttpUrl("http://mac-mini.local:11434"))
        assertFalse(AiClient.isLocalHttpUrl("not a url"))
    }

    @Test
    fun normalizeRejectsPublicHttpButKeepsHttps() {
        var threw = false
        try { AiClient.normalizeApiRoot("http://api.example.com/v1") } catch (e: IllegalArgumentException) { threw = true }
        assertTrue(threw)
        assertEquals("https://api.groq.com/openai/v1", AiClient.normalizeApiRoot("https://api.groq.com/openai/v1"))
        assertEquals("http://127.0.0.1:11434/v1", AiClient.normalizeApiRoot("http://127.0.0.1:11434/v1"))
    }
}
