package com.hoangsub.app.util

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import java.io.File
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object Files {
    private val symbols = DecimalFormatSymbols(Locale.US)

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0) return "0 B"
        val units = arrayOf("B", "KB", "MB", "GB")
        var value = bytes.toDouble()
        var unit = 0
        while (value >= 1024 && unit < units.lastIndex) {
            value /= 1024
            unit++
        }
        val format = DecimalFormat(if (value >= 100 || unit == 0) "0" else "0.0", symbols)
        return "${format.format(value)} ${units[unit]}"
    }

    fun formatDuration(ms: Long): String {
        if (ms <= 0) return "0:00"
        val totalSeconds = ms / 1000
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60
        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%d:%02d", minutes, seconds)
        }
    }

    fun formatDate(millis: Long): String =
        SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date(millis))

    fun sanitize(name: String, fallback: String = "hoangsub"): String {
        val cleaned = name.replace(Regex("[\\\/:*?\"<>|\\n\\r\\t]"), "_").trim().trim('.')
        return cleaned.ifBlank { fallback }.take(96)
    }

    fun extensionOf(name: String, mime: String?): String {
        val fromName = name.substringAfterLast('.', "").lowercase()
        if (fromName.isNotEmpty() && fromName.length <= 5) return fromName
        val fromMime = mime?.substringAfter('/', "")?.substringBefore(';')?.lowercase().orEmpty()
        return when (fromMime) {
            "mpeg" -> "mp3"
            "mp4" -> "mp4"
            "x-matroska" -> "mkv"
            "quicktime" -> "mov"
            "webm" -> "webm"
            "plain" -> "srt"
            else -> if (fromMime.isNotEmpty() && fromMime.all { it.isLetterOrDigit() }) fromMime else "bin"
        }
    }
}

object Outputs {

    private const val FOLDER = "HoangSub"

    /** Thư mục đầu ra của ứng dụng (không cần quyền). */
    fun appDir(context: Context, sub: String = ""): File {
        val base = context.getExternalFilesDir(Environment.DIRECTORY_MOVIES)
            ?: File(context.filesDir, "media")
        val dir = if (sub.isBlank()) File(base, FOLDER) else File(File(base, FOLDER), sub)
        dir.mkdirs()
        return dir
    }

    fun newFile(context: Context, baseName: String, extension: String, sub: String = ""): File {
        val dir = appDir(context, sub)
        val safeBase = Files.sanitize(baseName)
        var candidate = File(dir, "$safeBase.$extension")
        var index = 2
        while (candidate.exists()) {
            candidate = File(dir, "${safeBase}_$index.$extension")
            index++
        }
        return candidate
    }

    fun shareUri(context: Context, file: File): Uri =
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

    /** Mở tệp bằng ứng dụng phù hợp trên máy. */
    fun open(context: Context, file: File, mime: String) {
        val uri = shareUri(context, file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mime)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(intent, "Mở bằng"))
    }

    /** Chia sẻ tệp qua ứng dụng khác. */
    fun share(context: Context, file: File, mime: String) {
        val uri = shareUri(context, file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Chia sẻ tệp"))
    }

    /**
     * Đưa file vào thư mục Download của người dùng.
     * Android 10+ dùng MediaStore nên không cần quyền bộ nhớ.
     */
    fun publishToDownloads(
        context: Context,
        file: File,
        displayName: String,
        mime: String,
    ): Result<Uri> = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, displayName)
                put(MediaStore.Downloads.MIME_TYPE, mime)
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = resolver.insert(collection, values)
                ?: throw IllegalStateException("Không tạo được mục trong thư mục Download.")
            try {
                resolver.openOutputStream(uri)?.use { output ->
                    file.inputStream().use { input -> input.copyTo(output, 256 * 1024) }
                } ?: throw IllegalStateException("Không mở được tệp đích.")
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            } catch (e: Exception) {
                resolver.delete(uri, null, null)
                throw e
            }
            uri
        } else {
            @Suppress("DEPRECATION")
            val downloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            downloads.mkdirs()
            val target = File(downloads, Files.sanitize(displayName))
            file.inputStream().use { input ->
                target.outputStream().use { output -> input.copyTo(output, 256 * 1024) }
            }
            Uri.fromFile(target)
        }
    }

    fun mimeFor(extension: String): String = when (extension.lowercase()) {
        "mp4" -> "video/mp4"
        "mov" -> "video/quicktime"
        "mkv" -> "video/x-matroska"
        "webm" -> "video/webm"
        "mp3" -> "audio/mpeg"
        "wav" -> "audio/wav"
        "m4a", "aac" -> "audio/mp4"
        "srt" -> "application/x-subrip"
        "vtt" -> "text/vtt"
        "ass", "ssa" -> "text/x-ssa"
        "json" -> "application/json"
        "txt" -> "text/plain"
        else -> "application/octet-stream"
    }

    /** Xoá tệp tạm cũ hơn [days] ngày để không chiếm bộ nhớ. */
    fun cleanupCache(context: Context, days: Int = 7) {
        val cutoff = System.currentTimeMillis() - days.toLong() * 24 * 3600 * 1000
        context.cacheDir.listFiles()?.forEach { file ->
            if (file.lastModified() < cutoff) file.deleteRecursively()
        }
    }
}
