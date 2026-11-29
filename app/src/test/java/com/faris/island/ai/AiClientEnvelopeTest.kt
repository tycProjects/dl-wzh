package com.faris.island.ai

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AiClientEnvelopeTest {
    @Test fun realAgentEnvelopeIsNeverContinued() {
        val env = """{"thought":"t","reply":"","actions":[],"done":false}"""
        assertTrue(AiClient.looksLikeAgentEnvelope(env))
        assertTrue(AiClient.looksLikeAgentEnvelope("  \n" + env))
    }

    @Test fun plainJsonExampleInAChatAnswerIsStillContinued() {
        assertFalse(AiClient.looksLikeAgentEnvelope("""{"name":"Budi","age":3}"""))
        // Only two of the three protocol keys is not an envelope either.
        assertFalse(AiClient.looksLikeAgentEnvelope("""{"actions":[],"done":true}"""))
    }

    @Test fun normalProseIsNotAnEnvelope() {
        assertFalse(AiClient.looksLikeAgentEnvelope("Berikut penjelasannya ..."))
        assertFalse(AiClient.looksLikeAgentEnvelope(""))
    }
}
