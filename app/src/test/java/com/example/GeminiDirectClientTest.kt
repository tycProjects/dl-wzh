package com.example

import com.example.ai.GeminiApiHttpException
import com.example.ai.GeminiDirectClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GeminiDirectClientTest {

    @Test
    fun resolveApiKey_filtersPlaceholdersAndPrefersUserKey() {
        assertNull(GeminiDirectClient.resolveApiKey("", "MY_GEMINI_API_KEY"))
        assertNull(GeminiDirectClient.resolveApiKey("  ", "null"))
        assertNull(GeminiDirectClient.resolveApiKey("YOUR_API_KEY", "REPLACE_ME"))

        assertEquals(
            "AIzaBuildKey123",
            GeminiDirectClient.resolveApiKey("MY_GEMINI_API_KEY", "  AIzaBuildKey123  ")
        )
        assertEquals(
            "AIzaUserKey456",
            GeminiDirectClient.resolveApiKey("  AIzaUserKey456 ", "AIzaBuildKey123")
        )
    }

    @Test
    fun stripMarkdownCodeFences_unwrapsJsonBlocksCleanly() {
        val wrapped = """
            ```json
            {"answerText":"B","confidence":0.95}
            ```
        """.trimIndent()
        assertEquals(
            """{"answerText":"B","confidence":0.95}""",
            GeminiDirectClient.stripMarkdownCodeFences(wrapped)
        )
        assertEquals(
            """{"answerText":"A"}""",
            GeminiDirectClient.stripMarkdownCodeFences("""{"answerText":"A"}""")
        )
    }

    @Test
    fun apiHttpException_distinguishesInvalidApiKeyFromTransientErrors() {
        val invalidErr = GeminiApiHttpException(
            statusCode = 400,
            apiStatus = "INVALID_ARGUMENT (API_KEY_INVALID)",
            message = "API key not valid. Please pass a valid API key."
        )
        assertTrue(invalidErr.isInvalidApiKey)
        assertFalse(invalidErr.isTransient)

        val leakedErr = GeminiApiHttpException(
            statusCode = 403,
            apiStatus = "PERMISSION_DENIED",
            message = "Your API key was reported as leaked."
        )
        assertTrue(leakedErr.isInvalidApiKey)
        assertFalse(leakedErr.isTransient)

        val quotaErr = GeminiApiHttpException(
            statusCode = 429,
            apiStatus = "RESOURCE_EXHAUSTED",
            message = "Resource exhausted"
        )
        assertFalse(quotaErr.isInvalidApiKey)
        assertTrue(quotaErr.isTransient)

        val unavailableErr = GeminiApiHttpException(
            statusCode = 503,
            apiStatus = "UNAVAILABLE",
            message = "Service temporarily unavailable"
        )
        assertFalse(unavailableErr.isInvalidApiKey)
        assertTrue(unavailableErr.isTransient)
    }
}
