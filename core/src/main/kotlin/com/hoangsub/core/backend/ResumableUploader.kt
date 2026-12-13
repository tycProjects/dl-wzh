package com.hoangsub.core.backend

import kotlin.math.min

/**
 * Upload file lớn theo từng phần, tự tiếp tục khi mạng đứt.
 *
 * Luồng: init -> PUT từng chunk tại offset -> (khi lỗi) hỏi lại tiến độ -> tiếp tục.
 * Không đọc cả file vào RAM: mỗi lần chỉ đọc tối đa một chunk.
 */
class ResumableUploader(
    private val client: BackendClient,
    private val chunkSizeHint: Long = 8L * 1024 * 1024,
    private val maxChunkBytes: Int = 8 * 1024 * 1024,
    private val maxRetriesPerChunk: Int = 4,
    private val onSleep: (Long) -> Unit = { Thread.sleep(it) },
    private val isCancelled: () -> Boolean = { false },
) {

    data class Request(
        val filename: String,
        val projectId: String,
        val projectName: String? = null,
        val source: UploadSource,
        val existingUploadId: String? = null,
        val existingFileId: String? = null,
    )

    fun upload(
        request: Request,
        onProgress: (UploadProgress) -> Unit = {},
    ): ApiResult<UploadResult> {
        val size = request.source.size
        if (size <= 0) {
            return ApiResult.Err(ApiError(ErrorKind.CLIENT, "Tệp rỗng, không thể tải lên."))
        }

        var uploadId = request.existingUploadId
        var fileId = request.existingFileId
        var offset = 0L
        val maxChunk = maxChunkBytes.toLong().coerceAtLeast(1L)
        var chunkSize = chunkSizeHint.coerceIn(1L, maxChunk)

        if (uploadId == null) {
            when (val init = client.uploadInit(request.filename, size, request.projectId, request.projectName)) {
                is ApiResult.Err -> return init
                is ApiResult.Ok -> {
                    uploadId = init.value.uploadId
                    fileId = fileId ?: init.value.fileId
                    chunkSize = init.value.chunkSize.coerceIn(1L, maxChunk)
                    offset = init.value.alreadyUploaded.coerceIn(0, size)
                }
            }
        }

        if (uploadId == null) {
            if (fileId != null) {
                onProgress(UploadProgress(size, size, fileId))
                return ApiResult.Ok(UploadResult(fileId, null, size))
            }
            // Backend không trả upload_id: thử multipart nếu file đủ nhỏ.
            if (size <= maxChunkBytes) {
                val bytes = request.source.read(0, size.toInt())
                return when (val multi = client.uploadMultipart(request.filename, bytes, request.projectId)) {
                    is ApiResult.Err -> multi
                    is ApiResult.Ok -> {
                        val id = multi.value.fileId
                            ?: return ApiResult.Err(
                                ApiError(ErrorKind.PARSE, "Máy chủ không trả mã tệp sau khi tải lên."),
                            )
                        onProgress(UploadProgress(size, size, id))
                        ApiResult.Ok(UploadResult(id, null, size))
                    }
                }
            }
            return ApiResult.Err(ApiError(ErrorKind.PARSE, "Máy chủ không trả mã phiên tải lên (upload_id)."))
        }

        // Máy chủ có thể đã nhận một phần từ lần chạy trước: hỏi lại vị trí thật.
        if (offset > 0) {
            when (val progress = client.uploadProgress(uploadId)) {
                is ApiResult.Ok -> {
                    val serverOffset = progress.value.uploadedBytes
                    if (serverOffset in (offset + 1)..size) offset = serverOffset
                    fileId = progress.value.fileId ?: fileId
                }
                is ApiResult.Err -> if (!progress.error.retryable) return progress
            }
        }

        while (offset < size) {
            if (isCancelled()) return ApiResult.Err(ApiError.cancelled())

            val length = min(chunkSize, size - offset).toInt()
            val bytes = request.source.read(offset, length)
            if (bytes.isEmpty()) {
                return ApiResult.Err(ApiError(ErrorKind.CLIENT, "Không đọc được dữ liệu tệp tại vị trí $offset."))
            }

            var attempt = 0
            var advanced = false
            var lastError: ApiError? = null
            while (attempt <= maxRetriesPerChunk && !advanced) {
                if (isCancelled()) return ApiResult.Err(ApiError.cancelled())
                attempt++
                when (val result = client.uploadChunk(uploadId, offset, bytes, size)) {
                    is ApiResult.Err -> {
                        lastError = result.error
                        if (!result.error.retryable) return result
                        onSleep(backoff(attempt))
                    }
                    is ApiResult.Ok -> {
                        fileId = result.value.fileId ?: fileId
                        val uploaded = result.value.uploadedBytes.takeIf { it > offset } ?: (offset + bytes.size)
                        offset = min(uploaded, size)
                        advanced = true
                        onProgress(UploadProgress(offset, size, fileId))
                    }
                }
            }
            if (!advanced) {
                // Hết lượt thử: hỏi máy chủ đã nhận tới đâu rồi tiếp tục từ đó.
                val progress = client.uploadProgress(uploadId)
                if (progress is ApiResult.Ok) {
                    fileId = progress.value.fileId ?: fileId
                    val serverOffset = progress.value.uploadedBytes
                    if (serverOffset > offset) {
                        offset = min(serverOffset, size)
                        onProgress(UploadProgress(offset, size, fileId))
                        continue
                    }
                }
                return ApiResult.Err(
                    lastError ?: ApiError(ErrorKind.NETWORK, "Tải lên bị gián đoạn, vui lòng thử lại."),
                )
            }
        }

        if (fileId == null) {
            when (val progress = client.uploadProgress(uploadId)) {
                is ApiResult.Ok -> fileId = progress.value.fileId
                is ApiResult.Err -> if (!progress.error.retryable) return progress
            }
        }
        if (fileId == null) {
            return ApiResult.Err(ApiError(ErrorKind.PARSE, "Máy chủ không trả mã tệp (file_id) sau khi tải lên."))
        }
        onProgress(UploadProgress(size, size, fileId))
        return ApiResult.Ok(UploadResult(fileId, uploadId, size))
    }

    private fun backoff(attempt: Int): Long = when (attempt) {
        0, 1 -> 1_000L
        2 -> 3_000L
        3 -> 6_000L
        else -> 10_000L
    }
}

data class UploadResult(
    val fileId: String,
    val uploadId: String?,
    val bytes: Long,
)
