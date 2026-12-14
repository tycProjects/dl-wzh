package com.aiscreentranslator.data.ai

import com.aiscreentranslator.domain.model.AiConfig
import com.aiscreentranslator.domain.model.AiProviderType
import com.aiscreentranslator.domain.model.SourceLanguage
import com.aiscreentranslator.domain.model.TranslationError
import com.aiscreentranslator.domain.model.TranslationOutcome
import com.aiscreentranslator.domain.model.TranslationRequest
import com.aiscreentranslator.domain.model.TranslationStyle
import com.aiscreentranslator.domain.translation.ContextMemoryManager
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Integration tests using OkHttp MockWebServer verifying real HTTP provider wiring for:
 * - Gemini API (header auth, JSON parsing, alternatives)
 * - OpenAI-Compatible API (Bearer auth, JSON parsing)
 * - Custom / Backend Proxy Endpoint
 * - HTTP 429 Quota, HTTP 401 Unauthorized, 500 Retry, Missing API Key, Demo Mode isolation, and Secret Redaction
 */
class AiProvidersAndErrorHandlingTest {

    private lateinit var mockServer: MockWebServer
    private val httpClient = OkHttpClient()

    @Before
    fun setUp() {
        mockServer = MockWebServer()
        mockServer.start()
    }

    @After
    fun tearDown() {
        mockServer.shutdown()
    }

    @Test
    fun geminiProvider_sendsHeaderKeyAndParsesNaturalThaiJson() = runTest {
        val geminiJson = """
            {
              "candidates": [
                {
                  "content": {
                    "parts": [
                      {
                        "text": "{\"translation\":\"ฉันไม่มีทางเลือกเลย\",\"alternatives\":[\"ผมไม่มีทางเลือกจริง ๆ\",\"มันจำเป็นจริง ๆ\"],\"detected_language\":\"en\",\"tone_note\":\"น้ำเสียงจำใจตามบริบทก่อนหน้า\",\"preserved_terms\":[],\"uncertain_meaning\":false}"
                      }
                    ]
                  }
                }
              ]
            }
        """.trimIndent()
        mockServer.enqueue(MockResponse().setResponseCode(200).setBody(geminiJson))

        val engine = TranslationEngine(ContextMemoryManager(), httpClient)
        val config = AiConfig(
            providerType = AiProviderType.GEMINI,
            endpoint = mockServer.url("/v1beta").toString(),
            modelName = "gemini-2.5-flash"
        )
        val outcome = engine.translate(
            rawRequest = TranslationRequest(text = "I had no choice.", style = TranslationStyle.NATURAL),
            config = config,
            apiKey = "test-secret-gemini-key-12345"
        )

        assertTrue(outcome is TranslationOutcome.Success)
        val res = (outcome as TranslationOutcome.Success).result
        assertEquals("ฉันไม่มีทางเลือกเลย", res.translatedText)
        assertEquals(2, res.alternatives.size)
        assertEquals(SourceLanguage.ENGLISH, res.detectedLanguage)
        assertFalse(res.isDemoResult)

        val recorded = mockServer.takeRequest()
        assertEquals("test-secret-gemini-key-12345", recorded.getHeader("x-goog-api-key"))
        assertFalse(recorded.path.orEmpty().contains("test-secret-gemini-key-12345"))
    }

    @Test
    fun openAiProvider_handlesChineseIdiomAndRetriesOn503() = runTest {
        mockServer.enqueue(MockResponse().setResponseCode(503).setBody("Service temporarily unavailable"))
        val openAiJson = """
            {
              "choices": [
                {
                  "message": {
                    "content": "{\"translation\":\"ไม่ต้องคิดมากหรอก เดี๋ยวทุกอย่างก็ผ่านไปได้เอง\",\"alternatives\":[\"อย่ากังวลไปเลย\"],\"detected_language\":\"zh-Hans\",\"tone_note\":\"ปลอบใจแบบเป็นกันเอง\",\"preserved_terms\":[],\"uncertain_meaning\":false}"
                  }
                }
              ]
            }
        """.trimIndent()
        mockServer.enqueue(MockResponse().setResponseCode(200).setBody(openAiJson))

        val engine = TranslationEngine(ContextMemoryManager(), httpClient)
        val config = AiConfig(
            providerType = AiProviderType.OPENAI_COMPATIBLE,
            endpoint = mockServer.url("/v1/chat/completions").toString(),
            modelName = "gpt-4o-mini"
        )
        val outcome = engine.translate(
            rawRequest = TranslationRequest(text = "别想太多，船到桥头自然直。", style = TranslationStyle.CASUAL),
            config = config,
            apiKey = "sk-test-openai-99999"
        )

        assertTrue(outcome is TranslationOutcome.Success)
        val res = (outcome as TranslationOutcome.Success).result
        assertTrue(res.translatedText.contains("ไม่ต้องคิดมาก"))
        assertEquals(SourceLanguage.CHINESE_SIMPLIFIED, res.detectedLanguage)
        assertEquals(2, mockServer.requestCount) // Verified automatic retry
    }

    @Test
    fun customBackendProxy_worksWithoutClientApiKey() = runTest {
        mockServer.enqueue(
            MockResponse().setResponseCode(200).setBody("""{"translatedText":"ลุยบอสกันเลย!","detected_language":"en"}""")
        )
        val engine = TranslationEngine(ContextMemoryManager(), httpClient)
        val config = AiConfig(
            providerType = AiProviderType.CUSTOM_ENDPOINT,
            endpoint = mockServer.url("/v1/translate").toString(),
            useBackendProxy = true
        )
        val outcome = engine.translate(
            rawRequest = TranslationRequest(text = "Let's raid the boss!", style = TranslationStyle.GAMING),
            config = config,
            apiKey = ""
        )
        assertTrue(outcome is TranslationOutcome.Success)
        assertEquals("ลุยบอสกันเลย!", (outcome as TranslationOutcome.Success).result.translatedText)
    }

    @Test
    fun missingApiKey_inApiMode_returnsSetupErrorNeverFakeResult() = runTest {
        val engine = TranslationEngine(ContextMemoryManager(), httpClient)
        val config = AiConfig(providerType = AiProviderType.GEMINI, demoModeEnabled = false, useBackendProxy = false)
        val outcome = engine.translate(
            rawRequest = TranslationRequest(text = "Hello world"),
            config = config,
            apiKey = ""
        )
        assertTrue(outcome is TranslationOutcome.Failure)
        assertEquals(TranslationError.ApiKeyMissing, (outcome as TranslationOutcome.Failure).error)
    }

    @Test
    fun quotaExceeded429_andUnauthorized401_andSecretRedaction() = runTest {
        mockServer.enqueue(MockResponse().setResponseCode(429).addHeader("Retry-After", "30").setBody("Quota exceeded"))
        val engine = TranslationEngine(ContextMemoryManager(), httpClient)
        val config = AiConfig(
            providerType = AiProviderType.OPENAI_COMPATIBLE,
            endpoint = mockServer.url("/v1/chat/completions").toString()
        )

        val quotaOut = engine.translate(TranslationRequest("Test quota"), config, "sk-supersecret-abc123")
        assertTrue(quotaOut is TranslationOutcome.Failure)
        val quotaErr = (quotaOut as TranslationOutcome.Failure).error
        assertTrue(quotaErr is TranslationError.QuotaExceeded)
        assertEquals(30, (quotaErr as TranslationError.QuotaExceeded).retryAfterSeconds)

        mockServer.enqueue(MockResponse().setResponseCode(401).setBody("Invalid key sk-supersecret-abc123"))
        val unauthOut = engine.translate(TranslationRequest("Test auth"), config, "sk-supersecret-abc123")
        assertTrue(unauthOut is TranslationOutcome.Failure)
        assertEquals(TranslationError.Unauthorized, (unauthOut as TranslationOutcome.Failure).error)

        // Verify redaction removes API keys from arbitrary error strings
        val redacted = AiProviderSupport.redactSecrets("Failed with Bearer sk-supersecret-abc123 and ?key=sk-supersecret-abc123", "sk-supersecret-abc123")
        assertFalse(redacted.contains("sk-supersecret-abc123"))
    }

    @Test
    fun demoMode_isExplicitlyMarkedAsDemoResult() = runTest {
        val engine = TranslationEngine(ContextMemoryManager(), httpClient)
        val config = AiConfig(demoModeEnabled = true)
        val outcome = engine.translate(
            rawRequest = TranslationRequest(text = "Why did you leave?"),
            config = config,
            apiKey = ""
        )
        assertTrue(outcome is TranslationOutcome.Success)
        val res = (outcome as TranslationOutcome.Success).result
        assertTrue(res.isDemoResult)
        assertTrue(res.translatedText.contains("[DEMO]"))
    }
}
