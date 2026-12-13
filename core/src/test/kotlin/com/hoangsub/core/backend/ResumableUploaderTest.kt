package com.hoangsub.core.backend

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ResumableUploaderTest {

    private class FakeBackend(
        var uploadId: String? = "up-1",
        var failChunkAt: Long? = null,
        var resumeAt: Long = 0,
        var fileId: String? = "file-1",
        var chunkSize: Long = 1024,
        var failTimes: Int = 0,
        var alreadyUploaded: Long = 0,
    ) : BackendClient {
        val uploadedOffsets = mutableListOf<Long>()
        var progressChecks = 0
        var multipartCalls = 0
        var cancelled = false

        override fun status() = ApiResult.Ok(BackendStatus("hoang-sub", "1.0.0", true))
        override fun detectTokenStyle(token: String) = ApiResult.Ok(TokenStyle.BEARER)
        override fun tokenStyleFor(token: String) = TokenStyle.BEARER
        override fun providers() = ApiResult.Ok(emptyList<ProviderOption>())
        override fun voices(provider: String, language: String?) = ApiResult.Ok(emptyList<VoiceOption>())
        override fun projects() = ApiResult.Ok(emptyList<RemoteProject>())
        override fun deleteProject(projectId: String) = ApiResult.Ok(Unit)

        override fun uploadInit(
            filename: String,
            size: Long,
            projectId: String,
            projectName: String?,
        ): ApiResult<UploadInitResult> = ApiResult.Ok(
            UploadInitResult(uploadId, chunkSize, fileId?.takeIf { alreadyUploaded >= size }, alreadyUploaded),
        )

        override fun uploadChunk(
            uploadId: String,
            offset: Long,
            bytes: ByteArray,
            knownTotal: Long?,
        ): ApiResult<UploadProgress> {
            uploadedOffsets += offset
            if (failChunkAt != null && offset == failChunkAt && failTimes > 0) {
                failTimes--
                return ApiResult.Err(ApiError.network())
            }
            return ApiResult.Ok(UploadProgress(offset + bytes.size, knownTotal ?: offset + bytes.size, fileId))
        }

        override fun uploadProgress(uploadId: String): ApiResult<UploadProgress> {
            progressChecks++
            return ApiResult.Ok(UploadProgress(resumeAt, 0, fileId))
        }

        override fun uploadMultipart(
            filename: String,
            bytes: ByteArray,
            projectId: String,
        ): ApiResult<RemoteUploadInit> {
            multipartCalls++
            return ApiResult.Ok(RemoteUploadInit(null, 1024, "multi-file"))
        }

        override fun transcribe(fileId: String, options: TranscribeOptions) =
            ApiResult.Ok(JobResult("j", "completed", 100, emptyList(), null, fileId, null))

        override fun translate(
            projectId: String,
            targetLang: String,
            sourceLang: String,
            style: String,
            segments: List<com.hoangsub.core.model.Cue>,
        ) = ApiResult.Ok(JobResult(null, "completed", 100, segments, null, null, null))

        override fun tts(
            projectId: String,
            provider: String,
            voiceId: String,
            speed: Double,
            format: String,
            text: String?,
            segments: List<com.hoangsub.core.model.Cue>,
            fitToTiming: Boolean,
            includeSegments: Boolean,
        ) = ApiResult.Ok(JobResult("j", "completed", 100, emptyList(), null, "audio", null))

        override fun render(
            videoFileId: String,
            voiceFileId: String?,
            segments: List<com.hoangsub.core.model.Cue>,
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
        ) = ApiResult.Ok(JobResult("j", "completed", 100, emptyList(), null, "video", null))

        override fun convertAudio(fileId: String, format: String) =
            ApiResult.Ok(JobResult("j", "completed", 100, emptyList(), null, "audio", null))

        override fun job(jobId: String) = ApiResult.Ok(JobResult(jobId, "completed", 100, emptyList(), null, null, null))
        override fun cancelJob(jobId: String) = ApiResult.Ok(Unit)

        override fun download(
            fileId: String,
            destination: File,
            onProgress: (Long, Long) -> Unit,
            isCancelled: () -> Boolean,
        ) = ApiResult.Ok(destination)
    }

    private fun source(size: Int) = object : UploadSource {
        override val size: Long = size.toLong()
        override fun read(offset: Long, length: Int): ByteArray {
            val end = minOf(size.toLong(), offset + length).toInt()
            return ByteArray(end - offset.toInt()) { (offset + it).toByte() }
        }
    }

    @Test
    fun `uploads in chunks and reports progress`() {
        val backend = FakeBackend(chunkSize = 100)
        val uploader = ResumableUploader(backend, maxChunkBytes = 100, onSleep = { })
        val progress = mutableListOf<Int>()
        val result = uploader.upload(
            ResumableUploader.Request("video.mp4", "project-1", source = source(250)),
        ) { progress += it.percent }
        val value = result.valueOrNull()!!
        assertEquals("file-1", value.fileId)
        assertEquals(250L, value.bytes)
        assertEquals(listOf(0L, 100L, 200L), backend.uploadedOffsets)
        assertEquals(100, progress.last())
    }

    @Test
    fun `resumes from server offset after failure`() {
        // Lô 100 lỗi quá số lần thử, máy chủ báo đã nhận 200 byte -> tiếp tục từ 200.
        val backend = FakeBackend(chunkSize = 100, failChunkAt = 100, resumeAt = 200, failTimes = 10)
        val uploader = ResumableUploader(backend, maxChunkBytes = 100, onSleep = { })
        val result = uploader.upload(
            ResumableUploader.Request("video.mp4", "project-1", source = source(300)),
        )
        assertEquals(300L, result.valueOrNull()!!.bytes)
        assertTrue(backend.uploadedOffsets.contains(100L))
        assertTrue(backend.uploadedOffsets.contains(200L))
        assertEquals(1, backend.progressChecks)
    }

    @Test
    fun `falls back to multipart for small file without upload id`() {
        val backend = FakeBackend(uploadId = null, fileId = null, chunkSize = 100)
        val uploader = ResumableUploader(backend, maxChunkBytes = 1000, onSleep = { })
        val result = uploader.upload(
            ResumableUploader.Request("audio.mp3", "project-1", source = source(500)),
        )
        assertEquals("multi-file", result.valueOrNull()!!.fileId)
        assertEquals(1, backend.multipartCalls)
    }

    @Test
    fun `cancellation stops upload`() {
        val backend = FakeBackend(chunkSize = 100)
        var cancelled = false
        val uploader = ResumableUploader(
            backend,
            maxChunkBytes = 100,
            onSleep = { },
            isCancelled = { cancelled },
        )
        cancelled = true
        val result = uploader.upload(ResumableUploader.Request("v.mp4", "p", source = source(300)))
        assertEquals(ErrorKind.CANCELLED, result.errorOrNull()!!.kind)
        assertTrue(backend.uploadedOffsets.isEmpty())
    }

    @Test
    fun `rejects empty file`() {
        val uploader = ResumableUploader(FakeBackend(), onSleep = { })
        val result = uploader.upload(ResumableUploader.Request("x", "p", source = source(0)))
        assertEquals(ErrorKind.CLIENT, result.errorOrNull()!!.kind)
    }
}
