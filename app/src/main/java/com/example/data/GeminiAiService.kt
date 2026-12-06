package com.example.data

import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerationConfig
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "GeminiAiService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES =
  listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
  )

data class LanguageCloneResult(
  val urduOriginal: String,
  val sindhi: String,
  val pashto: String,
  val english: String,
  val voiceToneNote: String,
)

data class PhotoVideoStoryboard(
  val title: String,
  val musicMood: String,
  val sceneCaptions: List<String>,
)

class GeminiAiService {

  private fun createModel(
    modelName: String,
    level: ThinkingLevel,
    schema: Schema? = null,
    maxTokens: Int = 2048,
  ): GenerativeModel {
    val config: GenerationConfig = generationConfig {
      if (schema != null) {
        responseMimeType = "application/json"
        responseSchema = schema
        maxOutputTokens = maxTokens
      }
      thinkingConfig = thinkingConfig { thinkingLevel = level }
    }
    return Firebase.ai.generativeModel(modelName = modelName, generationConfig = config)
  }

  private val primaryTextModel by lazy {
    createModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
  }

  private val fallbackTextModel by lazy {
    createModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
  }

  private val smartReplySchema by lazy {
    Schema.obj(
      properties =
        mapOf(
          "replies" to
            Schema.array(
              items = Schema.string(),
              description = "3 short warm respectful family smart reply options",
            )
        )
    )
  }

  private val primarySmartReplyModel by lazy {
    createModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, smartReplySchema, 1024)
  }

  private val languageCloneSchema by lazy {
    Schema.obj(
      properties =
        mapOf(
          "sindhi" to Schema.string(description = "Natural Sindhi translation preserving speaker warmth and tone"),
          "pashto" to Schema.string(description = "Natural Pashto translation preserving speaker warmth and tone"),
          "english" to Schema.string(description = "Natural English translation preserving speaker warmth and tone"),
          "voiceToneNote" to Schema.string(description = "Short description of speaker cadence and emotion"),
        )
    )
  }

  private val primaryLanguageCloneModel by lazy {
    createModel("gemini-4-hydrogen", ThinkingLevel.LOW, languageCloneSchema, 4096)
  }

  private val fallbackLanguageCloneModel by lazy {
    createModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, languageCloneSchema, 4096)
  }

  private val photoStoryboardSchema by lazy {
    Schema.obj(
      properties =
        mapOf(
          "title" to Schema.string(description = "Short luxury family memory video title"),
          "musicMood" to Schema.string(description = "Suggested musical mood e.g. Warm Golden Acoustic"),
          "scenes" to
            Schema.array(
              items = Schema.string(),
              description = "4 concise poetic video subtitle frames describing the photo memory",
            ),
        )
    )
  }

  private val primaryPhotoStoryModel by lazy {
    createModel("gemini-4-hydrogen", ThinkingLevel.LOW, photoStoryboardSchema, 4096)
  }

  private val fallbackPhotoStoryModel by lazy {
    createModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, photoStoryboardSchema, 4096)
  }

  private fun isTransientAiFailure(e: Exception): Boolean {
    if (e is RequestTimeoutException || e is QuotaExceededException) {
      return true
    }
    if (e is ServerException) {
      val message = e.message.orEmpty().lowercase()
      if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
        return false
      }
      return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
        TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
    }
    return false
  }

  private suspend fun <T> runWithFallback(
    primary: GenerativeModel,
    fallback: GenerativeModel,
    block: suspend (GenerativeModel) -> T,
  ): T {
    try {
      return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
    } catch (e: TimeoutCancellationException) {
      currentCoroutineContext().ensureActive()
      Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      if (!isTransientAiFailure(e)) {
        throw e
      }
      Log.w(TAG, "Primary model hit transient error; falling back", e)
    }
    return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
  }

  suspend fun generateSmartReplies(
    contactName: String,
    recentMessages: List<String>,
  ): List<String> {
    val contextBlock = recentMessages.takeLast(6).joinToString("\n")
    val prompt =
      "You are assisting in a warm South Asian family chat with $contactName. " +
        "Based on these recent messages:\n$contextBlock\n\n" +
        "Return 3 short, natural, affectionate replies (under 8 words each)."
    val jsonString =
      withTimeout(PRIMARY_TIMEOUT_MS) {
        val buffer = StringBuilder()
        primarySmartReplyModel.generateContentStream(prompt).collect { chunk ->
          buffer.append(chunk.text.orEmpty())
        }
        buffer.toString()
      }
    val json = JSONObject(jsonString)
    val array = json.getJSONArray("replies")
    return (0 until array.length()).map { array.getString(it) }.filter { it.isNotBlank() }.take(3)
  }

  suspend fun translateMessage(
    messageText: String,
    targetLanguage: String,
  ): String {
    val prompt =
      "Translate the following family chat message naturally into $targetLanguage. " +
        "Return only the translated sentence without quotes or extra commentary:\n$messageText"
    val result =
      runWithFallback(primaryTextModel, fallbackTextModel) { model ->
        val buffer = StringBuilder()
        model.generateContentStream(prompt).collect { chunk ->
          buffer.append(chunk.text.orEmpty())
        }
        buffer.toString().trim()
      }
    require(result.isNotBlank()) { "Translation returned empty response." }
    return result
  }

  suspend fun languageCloneTranslate(urduInput: String): LanguageCloneResult {
    val prompt =
      "You are a voice-preserving family translator. Take this Urdu / Roman Urdu message:\n" +
        "\"$urduInput\"\n\n" +
        "Translate it faithfully into Sindhi (in Arabic-Sindhi script), Pashto (in Pashto script), and English, " +
        "preserving the exact warmth, respect, and speaking cadence of the speaker."
    val jsonString =
      runWithFallback(primaryLanguageCloneModel, fallbackLanguageCloneModel) { model ->
        val buffer = StringBuilder()
        model.generateContentStream(prompt).collect { chunk ->
          buffer.append(chunk.text.orEmpty())
        }
        buffer.toString()
      }
    val json = JSONObject(jsonString)
    return LanguageCloneResult(
      urduOriginal = urduInput,
      sindhi = json.getString("sindhi"),
      pashto = json.getString("pashto"),
      english = json.getString("english"),
      voiceToneNote = json.optString("voiceToneNote", "Warm conversational family tone"),
    )
  }

  suspend fun summarizeCallRecording(callTranscript: String): String {
    val prompt =
      "Summarize this family voice/call recording transcript clearly in concise bullet points:\n" +
        "- Key topics discussed\n- Action items & who is responsible\n- Any dates, Kharcha expenses, or reminders\n\n" +
        "Transcript:\n$callTranscript"
    val summary =
      runWithFallback(primaryTextModel, fallbackTextModel) { model ->
        val buffer = StringBuilder()
        model.generateContentStream(prompt).collect { chunk ->
          buffer.append(chunk.text.orEmpty())
        }
        buffer.toString().trim()
      }
    require(summary.isNotBlank()) { "Call summary returned empty response." }
    return summary
  }

  suspend fun analyzePhotoToStoryScript(
    bitmap: Bitmap,
    captionHint: String,
  ): PhotoVideoStoryboard {
    val prompt = content {
      image(bitmap)
      text(
        "Create a 4-scene cinematic luxury family story reel script based on this photo" +
          (if (captionHint.isNotBlank()) " and theme '$captionHint'" else "") +
          ". Keep each scene caption under 10 words."
      )
    }
    val jsonString =
      runWithFallback(primaryPhotoStoryModel, fallbackPhotoStoryModel) { model ->
        val buffer = StringBuilder()
        model.generateContentStream(prompt).collect { chunk ->
          buffer.append(chunk.text.orEmpty())
        }
        buffer.toString()
      }
    val json = JSONObject(jsonString)
    val scenesArray = json.getJSONArray("scenes")
    val scenes = (0 until scenesArray.length()).map { scenesArray.getString(it) }
    return PhotoVideoStoryboard(
      title = json.optString("title", "Golden Family Memory"),
      musicMood = json.optString("musicMood", "Warm Acoustic Gold"),
      sceneCaptions = scenes.ifEmpty { listOf("Moments crafted in gold", "Together as one family") },
    )
  }
}
