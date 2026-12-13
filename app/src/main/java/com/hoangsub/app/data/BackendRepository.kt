package com.hoangsub.app.data

import com.hoangsub.core.backend.ApiError
import com.hoangsub.core.backend.ApiResult
import com.hoangsub.core.backend.BackendClient
import com.hoangsub.core.backend.BackendStatus
import com.hoangsub.core.backend.ErrorKind
import com.hoangsub.core.backend.HoangSubHttpClient
import com.hoangsub.core.backend.JobResult
import com.hoangsub.core.backend.RemoteProject
import com.hoangsub.core.backend.ResumableUploader
import com.hoangsub.core.backend.TokenStyle
import com.hoangsub.core.backend.TranscribeOptions
import com.hoangsub.core.backend.UploadProgress
import com.hoangsub.core.backend.UploadResult
import com.hoangsub.core.backend.VoiceOption
import com.hoangsub.core.model.Cue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Cầu nối giữa UI/pipeline và backend. Token lấy từ Cài đặt mỗi lần gọi
 * nên đổi token không cần khởi động lại ứng dụng.
 */
class BackendRepository(private val settings: SettingsRepository) {

    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(180, TimeUnit.SECONDS)
        .writeTimeout(180, TimeUnit.SECONDS)
        .callTimeout(10, TimeUnit.MINUTES)
        .retryOnConnectionFailure(true)
        .build()

    fun client(tokenOverride: String? = null, styleOverride: TokenStyle? = null): HoangSubHttpClient {
        val current = settings.current
        return HoangSubHttpClient(
            baseUrl = current.baseUrl,
            tokenProvider = { tokenOverride ?: settings.current.token },
            tokenStyle = { styleOverride ?: settings.current.tokenStyle },
            client = http,
        )
    }

    suspend fun status(): ApiResult<BackendStatus> = withContext(Dispatchers.IO) {
        client().status()
    }

    /**
     * Kiểm tra token thật với máy chủ, tự dò header đúng, rồi lưu lại.
     */
    suspend fun verifyAndSaveToken(token: String): ApiResult<TokenStyle> = withContext(Dispatchers.IO) {
        val clean = token.trim()
        if (clean.isEmpty()) {
            return@withContext ApiResult.Err(ApiError.unauthorized("Bạn chưa nhập token."))
        }
        when (val detected = client(tokenOverride = clean).detectTokenStyle(clean)) {
            is ApiResult.Err -> detected
            is ApiResult.Ok -> {
                settings.setToken(clean)
                settings.setTokenStyle(detected.value)
                detected
            }
        }
    }

    suspend fun providers() = withContext(Dispatchers.IO) { client().providers() }

    suspend fun voices(provider: String, language: String?) = withContext(Dispatchers.IO) {
        client().voices(provider, language)
    }

    suspend fun remoteProjects(): ApiResult<List<RemoteProject>> = withContext(Dispatchers.IO) {
        client().projects()
    }

    // ------------------------------------------------------------ upload

    suspend fun upload(
        file: File,
        source: com.hoangsub.core.backend.UploadSource,
        projectId: String,
        projectName: String,
        onProgress: (UploadProgress) -> Unit,
        isCancelled: () -> Boolean,
    ): ApiResult<UploadResult> = withContext(Dispatchers.IO) {
        val uploader = ResumableUploader(
            client = client(),
            isCancelled = isCancelled,
            onSleep = { Thread.sleep(it) },
        )
        uploader.upload(
            ResumableUploader.Request(
                filename = file.name,
                projectId = projectId,
                projectName = projectName,
                source = source,
            ),
            onProgress = onProgress,
        )
    }

    // ------------------------------------------------------------ jobs

    suspend fun transcribe(
        fileId: String,
        options: TranscribeOptions,
        onUpdate: (JobResult) -> Unit,
        isCancelled: () -> Boolean,
    ): ApiResult<JobResult> = runJob(onUpdate, isCancelled) { it.transcribe(fileId, options) }

    suspend fun translate(
        projectId: String,
        targetLang: String,
        sourceLang: String,
        style: String,
        segments: List<Cue>,
        onUpdate: (JobResult) -> Unit,
        isCancelled: () -> Boolean,
    ): ApiResult<JobResult> = runJob(onUpdate, isCancelled) {
        it.translate(projectId, targetLang, sourceLang, style, segments)
    }

    suspend fun tts(
        projectId: String,
        provider: String,
        voiceId: String,
        speed: Double,
        text: String?,
        segments: List<Cue>,
        onUpdate: (JobResult) -> Unit,
        isCancelled: () -> Boolean,
    ): ApiResult<JobResult> = runJob(onUpdate, isCancelled) {
        it.tts(
            projectId = projectId,
            provider = provider,
            voiceId = voiceId,
            speed = speed,
            format = "mp3",
            text = text,
            segments = segments,
            fitToTiming = true,
            includeSegments = false,
        )
    }

    suspend fun render(
        videoFileId: String,
        voiceFileId: String?,
        segments: List<Cue>,
        burnSubtitles: Boolean,
        position: String,
        fontSize: Int,
        color: String,
        originalVolume: Double,
        voiceVolume: Double,
        audioDelayMs: Long,
        resolution: String,
        container: String,
        crf: Int,
        onUpdate: (JobResult) -> Unit,
        isCancelled: () -> Boolean,
    ): ApiResult<JobResult> = runJob(onUpdate, isCancelled) {
        it.render(
            videoFileId, voiceFileId, segments, burnSubtitles, position, fontSize, color,
            originalVolume, voiceVolume, audioDelayMs, resolution, container, crf,
        )
    }

    suspend fun convertAudio(
        fileId: String,
        format: String,
        onUpdate: (JobResult) -> Unit,
        isCancelled: () -> Boolean,
    ): ApiResult<JobResult> = runJob(onUpdate, isCancelled) { it.convertAudio(fileId, format) }

    suspend fun download(
        fileId: String,
        destination: File,
        onProgress: (Long, Long) -> Unit,
        isCancelled: () -> Boolean,
    ): ApiResult<File> = withContext(Dispatchers.IO) {
        client().download(fileId, destination, onProgress, isCancelled)
    }

    suspend fun cancelRemoteJob(jobId: String) = withContext(Dispatchers.IO) {
        client().cancelJob(jobId)
    }

    private suspend fun runJob(
        onUpdate: (JobResult) -> Unit,
        isCancelled: () -> Boolean,
        create: (HoangSubHttpClient) -> ApiResult<JobResult>,
    ): ApiResult<JobResult> = withContext(Dispatchers.IO) {
        val httpClient = client()
        when (val created = create(httpClient)) {
            is ApiResult.Err -> created
            is ApiResult.Ok -> {
                val job = created.value
                onUpdate(job)
                if (job.failed) {
                    return@withContext ApiResult.Err(
                        ApiError(ErrorKind.SERVER, job.message ?: "Máy chủ báo tác vụ thất bại."),
                    )
                }
                val jobId = job.jobId
                if (job.completed || jobId == null) {
                    return@withContext created
                }
                httpClient.pollJob(
                    jobId = jobId,
                    isCancelled = isCancelled,
                    onUpdate = onUpdate,
                )
            }
        }
    }

    companion object {
        fun explain(error: ApiError): String = error.message
    }
}

/** Tiện ích cho UI: lấy thông điệp lỗi ngắn gọn. */
fun ApiResult<*>.errorText(fallback: String = "Đã xảy ra lỗi."): String =
    (this as? ApiResult.Err)?.error?.message ?: fallback

fun BackendClient.requireToken(token: String?): ApiError? =
    if (token.isNullOrBlank()) ApiError.unauthorized("Chưa có token máy chủ. Vào Cài đặt để nhập token.") else null
