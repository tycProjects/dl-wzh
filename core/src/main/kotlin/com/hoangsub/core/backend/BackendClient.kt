package com.hoangsub.core.backend

import com.hoangsub.core.model.Cue
import java.io.File

/**
 * Hợp đồng với backend HoangSub. Tách interface để có thể:
 * - thay bằng fake trong test,
 * - đổi nhà cung cấp/máy chủ mà không sửa UI.
 */
interface BackendClient {

    fun status(): ApiResult<BackendStatus>

    /** Dò header xác thực phù hợp với token đã nhập. */
    fun detectTokenStyle(token: String): ApiResult<TokenStyle>

    fun tokenStyleFor(token: String): TokenStyle?

    fun providers(): ApiResult<List<ProviderOption>>

    fun voices(provider: String, language: String? = null): ApiResult<List<VoiceOption>>

    fun projects(): ApiResult<List<RemoteProject>>

    fun deleteProject(projectId: String): ApiResult<Unit>

    // ------------------------------------------------------------ upload

    fun uploadInit(
        filename: String,
        size: Long,
        projectId: String,
        projectName: String? = null,
    ): ApiResult<UploadInitResult>

    fun uploadChunk(
        uploadId: String,
        offset: Long,
        bytes: ByteArray,
        knownTotal: Long? = null,
    ): ApiResult<UploadProgress>

    fun uploadProgress(uploadId: String): ApiResult<UploadProgress>

    fun uploadMultipart(
        filename: String,
        bytes: ByteArray,
        projectId: String,
    ): ApiResult<RemoteUploadInit>

    // ------------------------------------------------------------ jobs

    fun transcribe(fileId: String, options: TranscribeOptions = TranscribeOptions()): ApiResult<JobResult>

    fun translate(
        projectId: String,
        targetLang: String,
        sourceLang: String = "auto",
        style: String = "natural",
        segments: List<Cue>,
    ): ApiResult<JobResult>

    fun tts(
        projectId: String,
        provider: String,
        voiceId: String,
        speed: Double = 1.0,
        format: String = "mp3",
        text: String? = null,
        segments: List<Cue> = emptyList(),
        fitToTiming: Boolean = true,
        includeSegments: Boolean = false,
    ): ApiResult<JobResult>

    fun render(
        videoFileId: String,
        voiceFileId: String?,
        segments: List<Cue>,
        burnSubtitles: Boolean = true,
        position: String = "bottom",
        fontSize: Int = 54,
        color: String = "#FFFFFF",
        originalVolume: Double = 1.0,
        voiceVolume: Double = 1.0,
        audioDelayMs: Long = 0,
        resolution: String = "original",
        container: String = "mp4",
        crf: Int = 21,
    ): ApiResult<JobResult>

    fun convertAudio(fileId: String, format: String): ApiResult<JobResult>

    fun job(jobId: String): ApiResult<JobResult>

    fun cancelJob(jobId: String): ApiResult<Unit>

    fun download(
        fileId: String,
        destination: File,
        onProgress: (downloaded: Long, total: Long) -> Unit = { _, _ -> },
        isCancelled: () -> Boolean = { false },
    ): ApiResult<File>
}
