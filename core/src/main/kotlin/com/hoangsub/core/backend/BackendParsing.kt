package com.hoangsub.core.backend

import com.hoangsub.core.json.JsonExt
import com.hoangsub.core.json.JsonExt.arrayAny
import com.hoangsub.core.json.JsonExt.asObjectOrNull
import com.hoangsub.core.json.JsonExt.boolAny
import com.hoangsub.core.json.JsonExt.direct
import com.hoangsub.core.json.JsonExt.doubleAny
import com.hoangsub.core.json.JsonExt.findField
import com.hoangsub.core.json.JsonExt.longAny
import com.hoangsub.core.json.JsonExt.stringAny
import com.hoangsub.core.model.Cue
import com.hoangsub.core.subtitle.Timecode
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.math.roundToInt

data class RemoteSegments(
    val segments: List<Cue>,
    val language: String?,
)

data class RemoteJob(
    val jobId: String?,
    val status: String,
    val progress: Int?,
    val segments: List<Cue>,
    val language: String?,
    val fileId: String?,
    val message: String?,
)

data class RemoteUploadInit(
    val uploadId: String?,
    val chunkSize: Long,
    val fileId: String?,
)

data class RemoteUploadProgress(
    val fileId: String?,
    val receivedBytes: Long?,
    val totalBytes: Long?,
    val status: String?,
    val message: String?,
)

data class RemoteVoice(
    val id: String,
    val name: String,
    val language: String?,
    val provider: String?,
)

data class RemoteProvider(
    val id: String,
    val name: String,
    val kind: String,
)

object BackendParsing {

    private val START_KEYS = arrayOf(
        "start_ms", "startMs", "start_milliseconds", "start", "begin_ms", "begin", "from_ms", "from",
    )
    private val END_KEYS = arrayOf(
        "end_ms", "endMs", "end_milliseconds", "end", "stop_ms", "stop", "to_ms", "to",
    )
    private val FILE_KEYS = arrayOf(
        "file_id", "fileId", "output_file_id", "outputFileId", "audio_file_id", "audioFileId",
        "video_file_id", "videoFileId", "result_file_id", "resultFileId",
    )

    fun normalizeStatus(raw: String?): String {
        val value = raw?.trim()?.lowercase() ?: return "unknown"
        return when (value) {
            "completed", "complete", "done", "success", "succeeded", "finished", "ok" -> "completed"
            "failed", "failure", "error", "cancelled", "canceled", "timeout", "expired" -> "failed"
            "running", "processing", "in_progress", "in-progress", "working",
            "transcribing", "translating", "rendering", "uploading", "synthesizing" -> "processing"
            "queued", "pending", "waiting", "created", "accepted" -> "queued"
            else -> value
        }
    }

    fun isCompleted(status: String): Boolean = normalizeStatus(status) == "completed"
    fun isFailed(status: String): Boolean = normalizeStatus(status) == "failed"

    fun jobId(root: JsonElement): String? =
        root.stringAny("job_id", "jobId", "task_id", "taskId", "id")
            ?.takeIf { it.length <= 128 }

    fun parseSegments(root: JsonElement): List<Cue> {
        val array: JsonArray = root.arrayAny("segments", "subtitles", "cues", "lines", "captions")
            ?: (root as? JsonArray)
            ?: return emptyList()
        val cues = mutableListOf<Cue>()
        for (item in array) {
            val obj = item as? JsonObject ?: continue
            val text = obj.stringAny(
                "text", "translated_text", "translatedText", "translation", "content", "subtitle", "sentence",
            )?.trim()?.takeIf { it.isNotEmpty() } ?: continue
            val start = obj.timeMs(START_KEYS) ?: continue
            val end = obj.timeMs(END_KEYS)
                ?: obj.durationMs()?.let { start + it }
                ?: (start + 2_000)
            if (end <= start) continue
            cues += Cue(
                id = (cues.size + 1).toLong(),
                startMs = start,
                endMs = end,
                text = text,
            )
        }
        return cues
    }

    private fun JsonObject.timeMs(keys: Array<String>): Long? {
        for (key in keys) {
            val element = direct(key) ?: continue
            val primitive = element as? JsonPrimitive ?: continue
            val text = primitive.content.trim()
            if (text.isEmpty() || text == "null") continue
            // Chuỗi timecode dạng 00:00:01,500
            if (text.contains(':')) {
                Timecode.parse(text)?.let { return it }
            }
            val number = text.toDoubleOrNull() ?: continue
            return if (key.contains("ms", ignoreCase = true)) {
                number.toLong()
            } else {
                (number * 1000.0).toLong()
            }
        }
        return null
    }

    private fun JsonObject.durationMs(): Long? {
        val keys = arrayOf("duration_ms", "durationMs", "duration")
        for (key in keys) {
            val element = direct(key) ?: continue
            val primitive = element as? JsonPrimitive ?: continue
            val number = primitive.content.toDoubleOrNull() ?: continue
            return if (key.contains("ms", ignoreCase = true)) number.toLong() else (number * 1000).toLong()
        }
        return null
    }

    fun parseFileId(root: JsonElement): String? =
        root.stringAny(*FILE_KEYS)?.trim()?.takeIf { it.isNotEmpty() && it != "null" && it.length <= 128 }

    fun parseJob(root: JsonElement): RemoteJob {
        val rawStatus = root.stringAny("status", "state", "job_status", "jobStatus")
        val segments = parseSegments(root)
        val fileId = parseFileId(root)
        val language = root.stringAny(
            "language", "detected_language", "detectedLanguage", "source_language", "sourceLang",
        )
        val progressRaw = root.doubleAny("progress", "percent", "percentage", "progress_percent")
        val progress = progressRaw?.let {
            if (it <= 1.0) (it * 100.0).roundToInt().coerceIn(0, 100) else it.roundToInt().coerceIn(0, 100)
        }
        val status = if (rawStatus == null && (segments.isNotEmpty() || fileId != null)) {
            "completed"
        } else {
            normalizeStatus(rawStatus)
        }
        return RemoteJob(
            jobId = jobId(root),
            status = status,
            progress = progress,
            segments = segments,
            language = language,
            fileId = fileId,
            message = errorMessage(root) ?: root.stringAny("message", "detail", "msg"),
        )
    }

    fun parseUploadInit(root: JsonElement): RemoteUploadInit {
        val uploadId = root.stringAny("upload_id", "uploadId", "id")
            ?.trim()?.takeIf { it.isNotEmpty() && it != "null" }
        val chunkSize = root.longAny("chunk_size", "chunkSize", "part_size", "partSize")
            ?.takeIf { it in 64 * 1024..64L * 1024 * 1024 }
            ?: (8L * 1024 * 1024)
        return RemoteUploadInit(
            uploadId = uploadId,
            chunkSize = chunkSize,
            fileId = parseFileId(root),
        )
    }

    fun parseUploadProgress(root: JsonElement): RemoteUploadProgress = RemoteUploadProgress(
        fileId = parseFileId(root),
        receivedBytes = root.longAny("received", "received_bytes", "uploaded", "uploaded_bytes", "offset", "bytes"),
        totalBytes = root.longAny("total", "total_bytes", "size"),
        status = root.stringAny("status", "state"),
        message = errorMessage(root) ?: root.stringAny("message", "detail", "msg"),
    )

    fun parseVoices(root: JsonElement): List<RemoteVoice> {
        val array = root.arrayAny("voices", "items", "data", "results")
            ?: (root as? JsonArray)
            ?: return emptyList()
        val result = mutableListOf<RemoteVoice>()
        for (item in array) {
            when (item) {
                is JsonPrimitive -> {
                    val id = item.content.trim()
                    if (id.isNotEmpty()) result += RemoteVoice(id, id, null, null)
                }
                is JsonObject -> {
                    val id = item.stringAny("id", "voice_id", "voiceId", "name", "value")
                        ?.trim()?.takeIf { it.isNotEmpty() } ?: continue
                    val name = item.stringAny("name", "display_name", "displayName", "label", "title") ?: id
                    val language = item.stringAny("language", "lang", "locale")
                    val provider = item.stringAny("provider", "engine")
                    result += RemoteVoice(id, name, language, provider)
                }
                else -> Unit
            }
        }
        return result.distinctBy { it.provider.orEmpty() + "|" + it.id }
    }

    fun parseProviders(root: JsonElement): List<RemoteProvider> {
        val result = mutableListOf<RemoteProvider>()
        fun add(kind: String, item: JsonElement) {
            when (item) {
                is JsonPrimitive -> {
                    val id = item.content.trim()
                    if (id.isNotEmpty()) result += RemoteProvider(id, id, kind)
                }
                is JsonObject -> {
                    val id = item.stringAny("id", "provider", "provider_id", "providerId", "name", "value")
                        ?.trim()?.takeIf { it.isNotEmpty() } ?: return
                    val name = item.stringAny("name", "label", "title", "display_name") ?: id
                    val itemKind = item.stringAny("kind", "type", "category") ?: kind
                    result += RemoteProvider(id, name, normalizeProviderKind(itemKind))
                }
                else -> Unit
            }
        }

        val rootObj = root.asObjectOrNull()
        if (rootObj != null) {
            val kindKeys = listOf(
                "tts" to "tts",
                "speech" to "tts",
                "asr" to "asr",
                "stt" to "asr",
                "transcribe" to "asr",
                "translate" to "translate",
                "translation" to "translate",
                "llm" to "llm",
            )
            for ((key, kind) in kindKeys) {
                val array = rootObj.direct(key) as? JsonArray ?: continue
                array.forEach { add(kind, it) }
            }
            val generic = rootObj.direct("providers") as? JsonArray
            generic?.forEach { item ->
                val kind = (item as? JsonObject)?.stringAny("kind", "type", "category")
                add(normalizeProviderKind(kind ?: "unknown"), item)
            }
        }
        val rootArray = root as? JsonArray
        rootArray?.forEach { item ->
            val kind = (item as? JsonObject)?.stringAny("kind", "type", "category")
            add(normalizeProviderKind(kind ?: "unknown"), item)
        }
        return result.distinctBy { it.kind + "|" + it.id }
    }

    private fun normalizeProviderKind(raw: String): String = when (raw.lowercase()) {
        "tts", "speech", "text-to-speech" -> "tts"
        "asr", "stt", "transcribe", "speech-to-text" -> "asr"
        "translate", "translation", "mt" -> "translate"
        else -> raw.lowercase()
    }

    fun errorMessage(root: JsonElement): String? {
        val errorField = root.findField("error")
        if (errorField is JsonObject) {
            val message = errorField.stringAny("message", "msg", "detail", "description")
            if (!message.isNullOrBlank()) return message
        }
        if (errorField is JsonPrimitive && errorField.isString && errorField.content.isNotBlank()) {
            return errorField.content
        }
        val detail = root.findField("detail") ?: root.findField("errors")
        if (detail is JsonArray) {
            val messages = detail.mapNotNull { item ->
                when (item) {
                    is JsonObject -> item.stringAny("msg", "message", "detail")
                    is JsonPrimitive -> item.content
                    else -> null
                }
            }
            if (messages.isNotEmpty()) return messages.joinToString("; ")
        }
        return root.stringAny("message", "detail", "msg")
    }

    fun parseErrorText(text: String): String? {
        val parsed = JsonExt.parse(text) ?: return null
        return errorMessage(parsed)
    }
}
