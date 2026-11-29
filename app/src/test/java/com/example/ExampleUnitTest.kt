package com.example

import com.example.data.ai.GeminiApiClient
import com.example.data.ai.IqEditPrompts
import com.example.domain.model.AiProviderType
import com.example.domain.model.AiToolType
import com.example.domain.model.UserPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
  @Test
  fun addition_isCorrect() {
    assertEquals(4, 2 + 2)
  }

  @Test
  fun systemPrompt_enforcesIqEditIdentityAndLanguages() {
    val prompt = IqEditPrompts.buildSystemPrompt(UserPreferences())
    assertTrue(prompt.contains("I was created by IQ Edit."))
    assertTrue(prompt.contains("Bengali and English"))
  }

  @Test
  fun googleGeminiProvider_hasValidDefaults() {
    assertEquals("https://generativelanguage.googleapis.com/v1beta", AiProviderType.GOOGLE_GEMINI.defaultBaseUrl)
    assertEquals("gemini-2.5-flash", AiProviderType.GOOGLE_GEMINI.defaultChatModel)
    assertEquals("https://aiplatform.googleapis.com/v1/publishers/google", AiProviderType.VERTEX_EXPRESS.defaultBaseUrl)
  }

  @Test
  fun googleKeyDetection_supportsBothAizaAndAqKeys() {
    assertTrue(AiProviderType.isGoogleKey("AIzaSyDummyExampleKey123"))
    assertTrue(AiProviderType.isGoogleKey("AQ.Ab8DummyExampleKey123"))
    assertEquals(AiProviderType.VERTEX_EXPRESS, AiProviderType.preferredGoogleProviderForKey("AQ.Ab8DummyExampleKey123"))
    assertEquals(AiProviderType.GOOGLE_GEMINI, AiProviderType.preferredGoogleProviderForKey("AIzaSyDummyExampleKey123"))
  }

  @Test
  fun geminiClient_resolvesEndpointAndModelCandidates() {
    val aqEndpoints = GeminiApiClient.buildEndpointCandidates("", "AQ.Ab8DummyKey")
    assertEquals(GeminiApiClient.DEFAULT_VERTEX_EXPRESS_BASE_URL, aqEndpoints.first())
    assertTrue(aqEndpoints.contains(GeminiApiClient.DEFAULT_GEMINI_BASE_URL))

    val models = GeminiApiClient.buildModelCandidates("preview-placeholder")
    assertEquals("gemini-2.5-flash", models.first())
    assertTrue(models.contains("gemini-2.0-flash"))
  }

  @Test
  fun toolPrompt_formatsCorrectly() {
    val prompt = IqEditPrompts.buildToolPrompt(AiToolType.TRANSLATION, "To Bengali (বাংলা)", "Hello world")
    assertTrue(prompt.contains("Translation Assistant"))
    assertTrue(prompt.contains("Hello world"))
  }
}
