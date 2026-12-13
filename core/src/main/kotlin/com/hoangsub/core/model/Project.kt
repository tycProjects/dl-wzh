package com.hoangsub.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class ProjectKind {
    TRANSLATE,
    OCR,
    SUBTITLE,
    TTS,
    VIDEO_TOOL,
}

@Serializable
enum class ProjectStatus {
    DRAFT,
    QUEUED,
    PROCESSING,
    READY,
    FAILED,
}

@Serializable
enum class SubtitleFormat {
    SRT,
    VTT,
    ASS,
}

/**
 * Trạng thái dự án được lưu bền vào bộ nhớ ứng dụng (JSON).
 * Không chứa API key hay token.
 */
@Serializable
data class Project(
    val id: String,
    val name: String,
    val kind: ProjectKind = ProjectKind.TRANSLATE,
    val status: ProjectStatus = ProjectStatus.DRAFT,
    val progress: Int = 0,
    val message: String? = null,
    val error: String? = null,
    val videoUri: String? = null,
    val videoName: String? = null,
    val durationMs: Long = 0,
    val sourceLang: String = "auto",
    val targetLang: String = "vi",
    val segments: List<Cue> = emptyList(),
    val outputFile: String? = null,
    val outputMime: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),

    // Pipeline dịch video
    val asrEngine: String = "faster-whisper",
    val translateEngine: String = "backend", // backend | local
    val style: String = "natural",            // natural | literal | concise
    val remoteFileId: String? = null,
    val uploadId: String? = null,
    val uploadedBytes: Long = 0,
    val localVideoPath: String? = null,

    // Công cụ video
    val operation: String? = null,            // trim | extract_audio | convert | burn
    val startMs: Long = 0,
    val endMs: Long = 0,
    val position: String = "bottom",          // bottom | middle | top
    val fontSize: Int = 54,
    val subtitleColor: String = "#FFFFFF",
    val renderMode: String = "local",         // local | cloud
    val resolution: String = "original",      // original | 1080 | 720 | 480

    // TTS / lồng tiếng
    val audioFile: String? = null,
    val remoteVoiceFileId: String? = null,
    val provider: String? = null,             // device | backend provider id
    val voiceId: String? = null,
    val speed: Float = 1f,
    val volume: Float = 1f,
    val ttsText: String? = null,

    // Dự án đã có SRT hay chưa
    val srtFile: String? = null,
) {
    val hasVideo: Boolean get() = !videoUri.isNullOrBlank()
    val hasSubtitles: Boolean get() = segments.isNotEmpty()
}
