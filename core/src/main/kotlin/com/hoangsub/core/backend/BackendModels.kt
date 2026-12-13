package com.hoangsub.core.backend

import com.hoangsub.core.model.Cue

data class BackendStatus(
    val service: String?,
    val version: String?,
    val authorized: Boolean,
)

data class RemoteProject(
    val id: String,
    val name: String?,
    val createdAt: Long?,
    val files: List<String> = emptyList(),
)

interface UploadSource {
    val size: Long
    fun read(offset: Long, length: Int): ByteArray
}

data class UploadState(
    val uploadId: String,
    val fileId: String?,
    val chunkSize: Long,
    val uploadedBytes: Long,
)

data class UploadProgress(
    val uploadedBytes: Long,
    val totalBytes: Long,
    val fileId: String? = null,
) {
    val percent: Int
        get() = if (totalBytes <= 0) 0 else ((uploadedBytes * 100) / totalBytes).toInt().coerceIn(0, 100)
}

/**
 * Header xác thực. Backend không khai báo scheme trong OpenAPI nên cho phép chọn/ tự dò.
 * Mặc định Authorization: Bearer <token> (chuỗi "Bearer " có trong APK gốc).
 */
enum class TokenStyle(val id: String, val label: String) {
    BEARER("bearer", "Authorization: Bearer"),
    X_API_TOKEN("x_api_token", "X-API-Token"),
    API_KEY("api_key", "X-Api-Key"),
    X_TOKEN("x_token", "X-Token"),
    RAW_AUTH("raw_auth", "Authorization (raw)"),
    ;

    fun headerValue(token: String): String = when (this) {
        BEARER -> "Bearer $token"
        else -> token
    }

    fun headerName(): String = when (this) {
        BEARER, RAW_AUTH -> "Authorization"
        X_API_TOKEN -> "X-API-Token"
        API_KEY -> "X-Api-Key"
        X_TOKEN -> "X-Token"
    }

    companion object {
        fun fromId(id: String?): TokenStyle =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: BEARER

        /** Thứ tự thử khi dò token. */
        val detectionOrder: List<TokenStyle> = listOf(BEARER, X_API_TOKEN, API_KEY, X_TOKEN, RAW_AUTH)
    }
}

data class TranscribeOptions(
    val language: String = "auto",
    val engine: String = "faster-whisper",
)

data class UploadInitResult(
    val uploadId: String?,
    val chunkSize: Long,
    val fileId: String?,
    val alreadyUploaded: Long,
)

data class JobResult(
    val jobId: String?,
    val status: String,
    val progress: Int?,
    val segments: List<Cue>,
    val language: String?,
    val fileId: String?,
    val message: String?,
) {
    val completed: Boolean get() = BackendParsing.isCompleted(status)
    val failed: Boolean get() = BackendParsing.isFailed(status)
}

data class VoiceOption(
    val id: String,
    val name: String,
    val language: String?,
    val provider: String?,
)

data class ProviderOption(
    val id: String,
    val name: String,
    val kind: String,
)
