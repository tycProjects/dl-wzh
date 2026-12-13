package com.hoangsub.core.backend

import com.hoangsub.core.backend.BackendParsing.errorMessage
import com.hoangsub.core.backend.BackendParsing.parseErrorText
import com.hoangsub.core.json.JsonExt
import com.hoangsub.core.json.JsonExt.arrayAny
import com.hoangsub.core.json.JsonExt.boolAny
import com.hoangsub.core.json.JsonExt.longAny
import com.hoangsub.core.json.JsonExt.stringAny
import com.hoangsub.core.model.Cue
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import okhttp3.Headers
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.SocketTimeoutException
import java.util.concurrent.TimeUnit
import kotlin.math.min

/**
 * Client HTTP thật cho HoangSub API (FastAPI trên Render).
 *
 * - Không hardcode token; token do người dùng nhập, lấy qua [tokenProvider].
 * - Timeout dài vì Render free tier có thể mất ~20 giây để khởi động.
 * - Mọi lỗi được đổi thành [ApiError] tiếng Việt để UI hiển thị trực tiếp.
 * - Upload chia nhỏ, có thể tiếp tục từ vị trí đã upload.
 */
class HoangSubHttpClient(
    baseUrl: String = DEFAULT_BASE_URL,
    private val tokenProvider: () -> String?,
    private val tokenStyle: () -> TokenStyle = { TokenStyle.BEARER },
    private val client: OkHttpClient = createDefaultHttpClient(),
    private val sleeper: (Long) -> Unit = { Thread.sleep(it) },
) : BackendClient {

    private val base: String = baseUrl.trim().trimEnd('/')

    private val mediaJson = "application/json; charset=utf-8".toMediaType()
    private val mediaBinary = "application/octet-stream".toMediaType()

    // ---------------------------------------------------------------- status

    override fun status(): ApiResult<BackendStatus> {
        val result = getJson("/api/status", auth = false, retries = 1)
        return when (result) {
            is ApiResult.Err -> result
            is ApiResult.Ok -> {
                val body = result.value
                ApiResult.Ok(
                    BackendStatus(
                        service = body.stringAny("service", "name"),
                        version = body.stringAny("version"),
                        authorized = body.boolAny("authorized", "auth") ?: false,
                    ),
                )
            }
        }
    }

    /** Dò header token đúng bằng cách gọi một endpoint cần xác thực. */
    override fun detectTokenStyle(token: String): ApiResult<TokenStyle> {
        if (token.isBlank()) return ApiResult.Err(ApiError.unauthorized("Bạn chưa nhập token."))
        var lastError: ApiError? = null
        for (style in TokenStyle.detectionOrder) {
            val request = baseRequest("/api/projects", style, token).get().build()
            val result = runCall(request)
            when (result) {
                is ApiResult.Ok -> return ApiResult.Ok(style)
                is ApiResult.Err -> {
                    if (result.error.kind != ErrorKind.UNAUTHORIZED) lastError = result.error
                }
            }
        }
        return ApiResult.Err(lastError ?: ApiError.unauthorized())
    }

    override fun tokenStyleFor(token: String): TokenStyle? {
        return detectTokenStyle(token).valueOrNull()
    }

    // ---------------------------------------------------------------- providers

    override fun providers(): ApiResult<List<ProviderOption>> =
        getJson("/api/providers").map { BackendParsing.parseProviders(it).map { p ->
            ProviderOption(p.id, p.name, p.kind)
        } }

    override fun voices(provider: String, language: String?): ApiResult<List<VoiceOption>> {
        val url = urlBuilder("/api/tts/voices")
            .addQueryParameter("provider", provider)
            .apply { if (!language.isNullOrBlank()) addQueryParameter("language", language) }
            .build()
        return getJson(url.toString()).map { BackendParsing.parseVoices(it).map { v ->
            VoiceOption(v.id, v.name, v.language, v.provider)
        } }
    }

    override fun projects(): ApiResult<List<RemoteProject>> =
        getJson("/api/projects").map { root ->
            val list = (root as? JsonArray)?.toList()
                ?: (root as? JsonObject)?.let { obj ->
                    obj.arrayAny("projects", "items", "data", "results")?.toList()
                        ?: emptyList()
                }
                ?: emptyList()
            list.mapNotNull { item ->
                if (item !is JsonObject) return@mapNotNull null
                val id = item.stringAny("id", "project_id", "projectId", "name") ?: return@mapNotNull null
                val name = item.stringAny("name", "title", "project_name")
                val created = item.longAny("created_at", "createdAt", "created")
                val files = item.arrayAny("files", "file_ids", "fileIds")
                    ?.mapNotNull { (it as? JsonPrimitive)?.content }
                    ?: emptyList()
                RemoteProject(id, name, created, files)
            }
        }

    override fun deleteProject(projectId: String): ApiResult<Unit> =
        delete("/api/projects/${encode(projectId)}")

    // ---------------------------------------------------------------- upload

    override fun uploadInit(
        filename: String,
        size: Long,
        projectId: String,
        projectName: String?,
    ): ApiResult<UploadInitResult> {
        val body = buildJsonObject {
            put("filename", filename)
            put("size", size)
            put("project_id", projectId)
            if (!projectName.isNullOrBlank()) put("project_name", projectName)
        }
        return postJson("/api/upload/init", body).map { root ->
            val init = BackendParsing.parseUploadInit(root)
            val already = BackendParsing.parseUploadProgress(root).receivedBytes ?: 0
            UploadInitResult(init.uploadId, init.chunkSize, init.fileId, already)
        }
    }

    /**
     * Upload một phần. [offset] là vị trí byte bắt đầu của phần này trong file.
     * Trả về tiến độ đọc được từ phản hồi (nếu máy chủ không trả, client tự cộng).
     */
    override fun uploadChunk(
        uploadId: String,
        offset: Long,
        bytes: ByteArray,
        knownTotal: Long?,
    ): ApiResult<UploadProgress> {
        val url = urlBuilder("/api/upload/${encode(uploadId)}")
            .addQueryParameter("offset", offset.toString())
            .build()
        val request = authorizedRequest(url)
            .put(bytes.toRequestBody(mediaBinary))
            .build()
        val result = runCall(request, retries = 2, sleeper = sleeper)
        return when (result) {
            is ApiResult.Err -> result
            is ApiResult.Ok -> {
                val parsed = BackendParsing.parseUploadProgress(result.value)
                // "received" của máy chủ có thể là số byte của riêng phần vừa gửi
                // hoặc tổng số byte đã nhận. Nếu nó không lớn hơn kích thước
                // phần hiện tại thì cộng vào offset; ngược lại coi là vị trí tuyệt đối.
                val received = parsed.receivedBytes
                val uploaded = when {
                    received == null -> offset + bytes.size
                    received > offset -> received
                    else -> offset + received
                }.coerceAtMost(knownTotal ?: Long.MAX_VALUE)
                ApiResult.Ok(
                    UploadProgress(
                        uploadedBytes = uploaded,
                        totalBytes = parsed.totalBytes ?: knownTotal ?: uploaded,
                        fileId = parsed.fileId,
                    ),
                )
            }
        }
    }

    override fun uploadProgress(uploadId: String): ApiResult<UploadProgress> {
        val result = getJson("/api/upload/${encode(uploadId)}")
        return when (result) {
            is ApiResult.Err -> result
            is ApiResult.Ok -> {
                val parsed = BackendParsing.parseUploadProgress(result.value)
                val received = parsed.receivedBytes ?: 0
                ApiResult.Ok(
                    UploadProgress(
                        uploadedBytes = received,
                        totalBytes = parsed.totalBytes ?: received,
                        fileId = parsed.fileId,
                    ),
                )
            }
        }
    }

    /** Fallback multipart cho file nhỏ khi API chia phần không khả dụng. */
    override fun uploadMultipart(
        filename: String,
        bytes: ByteArray,
        projectId: String,
    ): ApiResult<RemoteUploadInit> {
        val boundary = "hoangsub-" + System.nanoTime().toString(16)
        val body = buildMultipart(boundary, filename, bytes, projectId)
        val request = authorizedRequest(urlBuilder("/api/upload").build())
            .post(body.toRequestBody("multipart/form-data; boundary=$boundary".toMediaType()))
            .build()
        return when (val result = runCall(request, retries = 0)) {
            is ApiResult.Err -> result
            is ApiResult.Ok -> {
                val parsed = BackendParsing.parseUploadInit(result.value)
                ApiResult.Ok(
                    RemoteUploadInit(parsed.uploadId, parsed.chunkSize, parsed.fileId),
                )
            }
        }
    }

    private fun buildMultipart(
        boundary: String,
        filename: String,
        bytes: ByteArray,
        projectId: String,
    ): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        fun write(text: String) = out.write(text.toByteArray(Charsets.UTF_8))
        write("--$boundary\r\n")
        write("Content-Disposition: form-data; name=\"project_id\"\r\n\r\n$projectId\r\n")
        write("--$boundary\r\n")
        write("Content-Disposition: form-data; name=\"file\"; filename=\"$filename\"\r\n")
        write("Content-Type: application/octet-stream\r\n\r\n")
        out.write(bytes)
        write("\r\n--$boundary--\r\n")
        return out.toByteArray()
    }

    // ---------------------------------------------------------------- jobs

    override fun transcribe(
        fileId: String,
        options: TranscribeOptions,
    ): ApiResult<JobResult> {
        val body = buildJsonObject {
            put("file_id", fileId)
            put("language", options.language)
            put("engine", options.engine)
        }
        return postJson("/api/transcribe", body).map { BackendParsing.parseJob(it).toJobResult() }
    }

    override fun translate(
        projectId: String,
        targetLang: String,
        sourceLang: String,
        style: String,
        segments: List<Cue>,
    ): ApiResult<JobResult> {
        if (segments.isEmpty()) {
            return ApiResult.Err(ApiError(ErrorKind.CLIENT, "Chưa có phụ đề để dịch."))
        }
        if (segments.size > 6000) {
            return ApiResult.Err(ApiError(ErrorKind.CLIENT, "Tối đa 6000 dòng mỗi lần dịch (hiện có ${segments.size})."))
        }
        val body = buildJsonObject {
            put("project_id", projectId)
            put("source_lang", sourceLang)
            put("target_lang", targetLang)
            put("style", style)
            putJsonArray("segments") {
                segments.forEachIndexed { index, cue ->
                    addJsonObject {
                        put("id", cue.id.takeIf { it > 0 } ?: (index + 1).toLong())
                        put("text", cue.text)
                    }
                }
            }
        }
        return postJson("/api/translate", body).map { BackendParsing.parseJob(it).toJobResult() }
    }

    override fun tts(
        projectId: String,
        provider: String,
        voiceId: String,
        speed: Double,
        format: String,
        text: String?,
        segments: List<Cue>,
        fitToTiming: Boolean,
        includeSegments: Boolean,
    ): ApiResult<JobResult> {
        val body = buildJsonObject {
            put("project_id", projectId)
            put("provider", provider)
            put("voice_id", voiceId)
            put("speed", speed)
            put("format", format)
            if (!text.isNullOrBlank()) put("text", text) else if (segments.isNotEmpty()) {
                putJsonArray("segments") {
                    segments.forEach { cue ->
                        addJsonObject {
                            put("start_ms", cue.startMs)
                            put("end_ms", cue.endMs)
                            put("text", cue.text)
                        }
                    }
                }
            }
            put("fit_to_timing", fitToTiming)
            put("include_segments", includeSegments)
        }
        return postJson("/api/tts", body).map { BackendParsing.parseJob(it).toJobResult() }
    }

    override fun render(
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
    ): ApiResult<JobResult> {
        val body = buildJsonObject {
            put("video_file_id", videoFileId)
            if (!voiceFileId.isNullOrBlank()) put("voice_file_id", voiceFileId)
            if (segments.isNotEmpty()) {
                putJsonArray("segments") {
                    segments.forEach { cue ->
                        addJsonObject {
                            put("start_ms", cue.startMs)
                            put("end_ms", cue.endMs)
                            put("text", cue.text)
                        }
                    }
                }
            }
            put("burn_subtitles", burnSubtitles)
            put("position", position)
            put("font_size", fontSize)
            put("color", color)
            put("original_volume", originalVolume)
            put("voice_volume", voiceVolume)
            put("audio_delay_ms", audioDelayMs)
            put("resolution", resolution)
            put("container", container)
            put("crf", crf)
        }
        return postJson("/api/render", body).map { BackendParsing.parseJob(it).toJobResult() }
    }

    override fun convertAudio(fileId: String, format: String): ApiResult<JobResult> {
        val body = buildJsonObject {
            put("file_id", fileId)
            put("format", format)
        }
        return postJson("/api/convert/audio", body).map { BackendParsing.parseJob(it).toJobResult() }
    }

    override fun job(jobId: String): ApiResult<JobResult> =
        getJson("/api/jobs/${encode(jobId)}").map { BackendParsing.parseJob(it).toJobResult() }

    override fun cancelJob(jobId: String): ApiResult<Unit> =
        delete("/api/jobs/${encode(jobId)}")

    private fun RemoteJob.toJobResult(): JobResult = JobResult(
        jobId = jobId,
        status = status,
        progress = progress,
        segments = segments,
        language = language,
        fileId = fileId,
        message = message,
    )

    // ---------------------------------------------------------------- files

    override fun download(
        fileId: String,
        destination: File,
        onProgress: (Long, Long) -> Unit,
        isCancelled: () -> Boolean,
    ): ApiResult<File> {
        val existing = if (destination.exists()) destination.length() else 0L
        var attempt = 0
        while (attempt < 2) {
            attempt++
            val builder = authorizedRequest(urlBuilder("/api/files/${encode(fileId)}").build()).get()
            if (existing > 0) builder.header("Range", "bytes=$existing-")
            val request = builder.build()
            try {
                client.newCall(request).execute().use { response ->
                    if (response.code == 401 || response.code == 403) {
                        return ApiResult.Err(
                            ApiError.unauthorized(parseErrorText(response.bodyText())),
                        )
                    }
                    if (!response.isSuccessful) {
                        val error = httpError(response.code, response.bodyText())
                        if (error.retryable && attempt < 2) {
                            sleeper(backoffMs(attempt))
                            return@use
                        }
                        return ApiResult.Err(error)
                    }
                    val append = existing > 0 && response.code == 206
                    if (!append && destination.exists()) destination.delete()
                    val total = (response.body?.contentLength() ?: -1L).let { length ->
                        if (length > 0) length + if (append) existing else 0 else -1L
                    }
                    val stream = response.body?.byteStream() ?: return ApiResult.Err(ApiError.parse())
                    val buffer = ByteArray(256 * 1024)
                    var written = if (append) existing else 0L
                    destination.parentFile?.mkdirs()
                    java.io.FileOutputStream(destination, append).use { output ->
                        while (true) {
                            if (isCancelled()) {
                                return ApiResult.Err(ApiError.cancelled())
                            }
                            val read = stream.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            written += read
                            onProgress(written, if (total > 0) total else -1L)
                        }
                        output.flush()
                    }
                    if (total > 0 && written < total) {
                        return ApiResult.Err(ApiError(ErrorKind.NETWORK, "Tải tệp chưa xong, vui lòng thử lại."))
                    }
                    return ApiResult.Ok(destination)
                }
            } catch (e: SocketTimeoutException) {
                if (attempt < 2) {
                    sleeper(backoffMs(attempt))
                    continue
                }
                return ApiResult.Err(ApiError.timeout(e))
            } catch (e: IOException) {
                if (attempt < 2) {
                    sleeper(backoffMs(attempt))
                    continue
                }
                return ApiResult.Err(ApiError.network(e))
            }
        }
        return ApiResult.Err(ApiError.network())
    }

    /**
     * Poll job định kỳ. [onUpdate] được gọi mỗi lần, [isCancelled] để dừng mềm.
     * Backoff tăng dần tới [maxIntervalMs] để tiết kiệm pin/mạng.
     */
    fun pollJob(
        jobId: String,
        initialIntervalMs: Long = 1_500,
        maxIntervalMs: Long = 6_000,
        timeoutMs: Long = 60 * 60 * 1000L,
        isCancelled: () -> Boolean = { false },
        onUpdate: (JobResult) -> Unit,
    ): ApiResult<JobResult> {
        val started = System.currentTimeMillis()
        var interval = initialIntervalMs
        while (true) {
            if (isCancelled()) return ApiResult.Err(ApiError.cancelled())
            if (System.currentTimeMillis() - started > timeoutMs) {
                return ApiResult.Err(ApiError(ErrorKind.TIMEOUT, "Tác vụ chạy quá lâu, đã dừng theo dõi."))
            }
            when (val result = job(jobId)) {
                is ApiResult.Err -> {
                    if (!result.error.retryable) return result
                }
                is ApiResult.Ok -> {
                    onUpdate(result.value)
                    if (result.value.completed) return result
                    if (result.value.failed) {
                        return ApiResult.Err(
                            ApiError(
                                ErrorKind.SERVER,
                                result.value.message ?: "Máy chủ báo tác vụ thất bại.",
                            ),
                        )
                    }
                }
            }
            sleeper(interval)
            interval = min(maxIntervalMs, (interval * 1.5).toLong())
        }
    }

    // ---------------------------------------------------------------- http

    private fun urlBuilder(path: String): okhttp3.HttpUrl.Builder {
        val full = if (path.startsWith("http://") || path.startsWith("https://")) path else base + path
        return full.toHttpUrlOrNull()?.newBuilder()
            ?: throw IllegalArgumentException("URL không hợp lệ: $full")
    }

    private fun baseRequest(
        path: String,
        style: TokenStyle,
        token: String,
    ): Request.Builder {
        val builder = Request.Builder()
            .url(urlBuilder(path).build())
            .header("Accept", "application/json")
            .header("User-Agent", "HoangSub-Android/1.0")
        if (token.isNotBlank()) {
            builder.header(style.headerName(), style.headerValue(token))
        }
        return builder
    }

    private fun authorizedRequest(url: okhttp3.HttpUrl): Request.Builder {
        val token = tokenProvider()?.trim().orEmpty()
        return baseRequest(url.toString(), tokenStyle(), token).url(url)
    }

    private fun getJson(path: String, auth: Boolean = true, retries: Int = 2): ApiResult<JsonElement> {
        val request = if (auth) {
            authorizedRequest(urlBuilder(path).build()).get().build()
        } else {
            baseRequest(path, tokenStyle(), "").get().build()
        }
        return runCall(request, retries)
    }

    private fun postJson(path: String, body: JsonObject): ApiResult<JsonElement> {
        val request = authorizedRequest(urlBuilder(path).build())
            .post(body.toString().toRequestBody(mediaJson))
            .build()
        return runCall(request, retries = 0)
    }

    private fun delete(path: String): ApiResult<Unit> {
        val request = authorizedRequest(urlBuilder(path).build()).delete().build()
        return when (val result = runCall(request, retries = 0)) {
            is ApiResult.Err -> result
            is ApiResult.Ok -> ApiResult.Ok(Unit)
        }
    }

    private fun runCall(
        request: Request,
        retries: Int = 0,
        sleeper: (Long) -> Unit = this.sleeper,
    ): ApiResult<JsonElement> {
        var attempt = 0
        while (true) {
            attempt++
            try {
                client.newCall(request).execute().use { response ->
                    val text = response.bodyText()
                    if (!response.isSuccessful) {
                        val error = httpError(response.code, text)
                        if (error.retryable && attempt <= retries) {
                            sleeper(backoffMs(attempt))
                        } else {
                            return ApiResult.Err(error)
                        }
                    } else {
                        val parsed = JsonExt.parse(text)
                            ?: return if (text.isBlank()) {
                                ApiResult.Ok(JsonObject(emptyMap()))
                            } else {
                                ApiResult.Err(ApiError.parse())
                            }
                        return ApiResult.Ok(parsed)
                    }
                }
            } catch (e: SocketTimeoutException) {
                if (attempt <= retries) {
                    sleeper(backoffMs(attempt))
                } else {
                    return ApiResult.Err(ApiError.timeout(e))
                }
            } catch (e: IOException) {
                if (attempt <= retries) {
                    sleeper(backoffMs(attempt))
                } else {
                    return ApiResult.Err(ApiError.network(e))
                }
            } catch (e: IllegalArgumentException) {
                return ApiResult.Err(ApiError(ErrorKind.CLIENT, e.message ?: "Yêu cầu không hợp lệ.", cause = e))
            } catch (e: Exception) {
                return ApiResult.Err(ApiError(ErrorKind.UNKNOWN, e.message ?: "Lỗi không xác định.", cause = e))
            }
        }
    }

    private fun httpError(code: Int, body: String): ApiError {
        val message = parseErrorText(body)
        return when (code) {
            401, 403 -> ApiError.unauthorized(message)
            404 -> ApiError(ErrorKind.NOT_FOUND, message ?: "Không tìm thấy tài nguyên trên máy chủ.", code)
            408, 504 -> ApiError(ErrorKind.TIMEOUT, message ?: "Máy chủ phản hồi quá lâu.", httpCode = code)
            429 -> ApiError(ErrorKind.SERVER, message ?: "Bạn thao tác quá nhanh, vui lòng đợi một chút.", httpCode = code)
            in 500..599 -> ApiError(
                ErrorKind.SERVER,
                message ?: "Máy chủ đang bận hoặc khởi động lại (mã $code). Thử lại sau ít giây.",
                httpCode = code,
            )
            in 400..499 -> ApiError(
                ErrorKind.CLIENT,
                message ?: "Yêu cầu không hợp lệ (mã $code).",
                httpCode = code,
            )
            else -> ApiError(ErrorKind.UNKNOWN, message ?: "Lỗi máy chủ (mã $code).", httpCode = code)
        }
    }

    private fun Response.bodyText(): String = try {
        body?.string().orEmpty()
    } catch (_: Exception) {
        ""
    }

    private fun backoffMs(attempt: Int): Long = when (attempt) {
        1 -> 1_000L
        2 -> 2_500L
        else -> 5_000L
    }

    private fun encode(value: String): String =
        java.net.URLEncoder.encode(value, "UTF-8").replace("+", "%20")

    companion object {
        const val DEFAULT_BASE_URL = "https://hoang-sub-api.onrender.com"
    }
}

private fun createDefaultHttpClient(): OkHttpClient = OkHttpClient.Builder()
    .connectTimeout(30, TimeUnit.SECONDS)
    .readTimeout(180, TimeUnit.SECONDS)
    .writeTimeout(180, TimeUnit.SECONDS)
    .callTimeout(10, TimeUnit.MINUTES)
    .retryOnConnectionFailure(true)
    .build()
