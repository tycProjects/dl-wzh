package com.hoangsub.core.backend

enum class ErrorKind {
    NETWORK,
    TIMEOUT,
    UNAUTHORIZED,
    NOT_FOUND,
    SERVER,
    CLIENT,
    PARSE,
    CANCELLED,
    UNKNOWN,
}

/**
 * Lỗi API đã được chuẩn hoá để UI hiển thị đúng tiếng Việt và gợi ý cách xử lý.
 */
data class ApiError(
    val kind: ErrorKind,
    val message: String,
    val httpCode: Int? = null,
    val code: String? = null,
    val cause: Throwable? = null,
) {
    val retryable: Boolean
        get() = kind == ErrorKind.NETWORK || kind == ErrorKind.TIMEOUT || kind == ErrorKind.SERVER

    companion object {
        fun network(cause: Throwable? = null): ApiError = ApiError(
            kind = ErrorKind.NETWORK,
            message = "Không kết nối được máy chủ. Kiểm tra mạng rồi thử lại.",
            cause = cause,
        )

        fun timeout(cause: Throwable? = null): ApiError = ApiError(
            kind = ErrorKind.TIMEOUT,
            message = "Máy chủ phản hồi quá lâu. Máy chủ miễn phí có thể đang khởi động lại, vui lòng thử lại.",
            cause = cause,
        )

        fun unauthorized(message: String? = null): ApiError = ApiError(
            kind = ErrorKind.UNAUTHORIZED,
            message = message ?: "Token không đúng hoặc chưa nhập. Vào Cài đặt để nhập token.",
            httpCode = 401,
            code = "unauthorized",
        )

        fun cancelled(): ApiError = ApiError(
            kind = ErrorKind.CANCELLED,
            message = "Đã huỷ tác vụ.",
        )

        fun parse(cause: Throwable? = null): ApiError = ApiError(
            kind = ErrorKind.PARSE,
            message = "Không đọc được dữ liệu máy chủ trả về.",
            cause = cause,
        )
    }
}

sealed class ApiResult<out T> {
    data class Ok<T>(val value: T) : ApiResult<T>()
    data class Err(val error: ApiError) : ApiResult<Nothing>()

    val isOk: Boolean get() = this is Ok<T>

    fun valueOrNull(): T? = (this as? Ok<T>)?.value

    fun errorOrNull(): ApiError? = (this as? Err)?.error

    inline fun <R> map(transform: (T) -> R): ApiResult<R> = when (this) {
        is Ok -> Ok(transform(value))
        is Err -> this
    }

    inline fun onOk(block: (T) -> Unit): ApiResult<T> {
        if (this is Ok) block(value)
        return this
    }

    inline fun onErr(block: (ApiError) -> Unit): ApiResult<T> {
        if (this is Err) block(error)
        return this
    }
}
