package com.hoangsub.app.media

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import com.hoangsub.app.util.Files
import com.hoangsub.core.backend.UploadSource
import com.hoangsub.core.model.Cue
import java.io.File
import java.io.RandomAccessFile
import java.util.concurrent.atomic.AtomicBoolean

data class MediaInfo(
    val displayName: String,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val mime: String?,
    val sizeBytes: Long,
)

class MediaTools(private val context: Context) {

    fun queryName(uri: Uri): String {
        var name: String? = null
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (index >= 0) name = cursor.getString(index)
                    }
                }
        }
        return name ?: uri.lastPathSegment?.substringAfterLast('/') ?: "video"
    }

    fun querySize(uri: Uri): Long {
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val index = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (index >= 0 && !cursor.isNull(index)) return cursor.getLong(index)
                    }
                }
        }
        return 0L
    }

    fun probe(uri: Uri): MediaInfo {
        val resolver = context.contentResolver
        val name = queryName(uri)
        val mime = resolver.getType(uri)
        val size = querySize(uri)
        var duration = 0L
        var width = 0
        var height = 0
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
        } catch (e: Exception) {
            // Không đọc được metadata: vẫn cho phép thử các bước sau với thông tin tối thiểu.
        } finally {
            runCatching { retriever.release() }
        }
        return MediaInfo(
            displayName = name,
            durationMs = duration,
            width = width,
            height = height,
            mime = mime,
            sizeBytes = size,
        )
    }

    fun thumbnail(uri: Uri, maxWidth: Int = 640): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val frame = retriever.getFrameAtTime(0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: return null
            if (frame.width <= maxWidth) frame else {
                val ratio = maxWidth.toFloat() / frame.width
                Bitmap.createScaledBitmap(frame, maxWidth, (frame.height * ratio).toInt(), true)
            }
        } catch (e: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    /**
     * Sao chép nội dung SAF sang bộ nhớ đệm để upload bằng RandomAccessFile.
     * Không nạp cả video vào RAM.
     */
    fun importToCache(
        uri: Uri,
        onProgress: (copied: Long, total: Long) -> Unit = { _, _ -> },
        isCancelled: () -> Boolean = { false },
    ): File {
        val info = probe(uri)
        val dir = File(context.cacheDir, "imports").apply { mkdirs() }
        val ext = Files.extensionOf(info.displayName, info.mime)
        val target = File(dir, "src_${System.currentTimeMillis()}.$ext")
        val input = context.contentResolver.openInputStream(uri)
            ?: throw IllegalStateException("Không mở được tệp đã chọn.")
        try {
            input.use { source ->
                target.outputStream().use { output ->
                    val buffer = ByteArray(512 * 1024)
                    var copied = 0L
                    var reportAt = 0L
                    while (true) {
                        if (isCancelled()) throw java.io.InterruptedIOException("Đã huỷ.")
                        val read = source.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                        copied += read
                        if (copied - reportAt >= 512 * 1024) {
                            reportAt = copied
                            onProgress(copied, info.sizeBytes)
                        }
                    }
                    output.flush()
                    onProgress(copied, if (info.sizeBytes > 0) info.sizeBytes else copied)
                }
            }
        } catch (e: Exception) {
            target.delete()
            throw e
        }
        if (target.length() <= 0) {
            target.delete()
            throw IllegalStateException("Tệp đã chọn rỗng.")
        }
        return target
    }

    fun fileSource(file: File): UploadSource = object : UploadSource {
        override val size: Long = file.length()
        override fun read(offset: Long, length: Int): ByteArray {
            if (offset < 0 || length <= 0) return ByteArray(0)
            val available = (size - offset).coerceAtLeast(0)
            val toRead = minOf(available, length.toLong()).toInt()
            if (toRead <= 0) return ByteArray(0)
            RandomAccessFile(file, "r").use { raf ->
                raf.seek(offset)
                val buffer = ByteArray(toRead)
                var readTotal = 0
                while (readTotal < toRead) {
                    val read = raf.read(buffer, readTotal, toRead - readTotal)
                    if (read < 0) break
                    readTotal += read
                }
                return if (readTotal == toRead) buffer else buffer.copyOf(readTotal)
            }
        }
    }

    companion object {
        /** Lấy mẫu khung hình cho OCR, tránh giải mã cả video. */
        fun sampleFrames(
            context: Context,
            uri: Uri,
            intervalMs: Long,
            maxFrames: Int,
            onFrame: (timeMs: Long, bitmap: Bitmap) -> Boolean,
        ): Int {
            val retriever = MediaMetadataRetriever()
            var processed = 0
            try {
                retriever.setDataSource(context, uri)
                val duration = retriever
                    .extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull() ?: return 0
                var time = 0L
                while (time < duration && processed < maxFrames) {
                    val frame = retriever.getFrameAtTime(
                        time * 1000,
                        MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                    )
                    if (frame != null) {
                        processed++
                        val shouldContinue = onFrame(time, frame)
                        frame.recycle()
                        if (!shouldContinue) break
                    }
                    time += intervalMs.coerceAtLeast(150)
                }
            } finally {
                runCatching { retriever.release() }
            }
            return processed
        }
    }
}

/**
 * Gom các dòng OCR rời rạc thành phụ đề có thời gian, loại bỏ trùng lặp.
 */
object OcrCueBuilder {

    fun build(
        samples: List<Pair<Long, List<String>>>,
        frameIntervalMs: Long,
        minTextLength: Int = 2,
    ): List<Cue> {
        if (samples.isEmpty()) return emptyList()
        val cues = mutableListOf<Cue>()
        var currentText: String? = null
        var currentStart = 0L
        var currentEnd = 0L

        fun flush() {
            val text = currentText ?: return
            if (text.length >= minTextLength) {
                cues += Cue(
                    id = (cues.size + 1).toLong(),
                    startMs = currentStart,
                    endMs = (currentEnd + frameIntervalMs).coerceAtLeast(currentStart + 500),
                    text = text,
                )
            }
            currentText = null
        }

        for ((time, lines) in samples) {
            val text = lines
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .joinToString(" ")
                .trim()
            if (text.isEmpty()) {
                flush()
                continue
            }
            if (currentText == null) {
                currentText = text
                currentStart = time
                currentEnd = time
            } else {
                val similarity = com.hoangsub.core.util.TextUtils.similarity(currentText!!, text)
                if (similarity >= 0.7) {
                    currentEnd = time
                } else {
                    flush()
                    currentText = text
                    currentStart = time
                    currentEnd = time
                }
            }
        }
        flush()
        return cues
    }
}
