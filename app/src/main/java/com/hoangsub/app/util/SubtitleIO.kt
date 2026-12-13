package com.hoangsub.app.util

import android.content.Context
import android.net.Uri
import com.hoangsub.core.model.Cue
import com.hoangsub.core.model.Project
import com.hoangsub.core.model.SubtitleFormat
import com.hoangsub.core.subtitle.SubtitleCodec
import java.io.File

object SubtitleIO {

    fun readText(context: Context, uri: Uri): String {
        val resolver = context.contentResolver
        val bytes = resolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw IllegalStateException("Không mở được tệp phụ đề.")
        if (bytes.size > 20 * 1024 * 1024) {
            throw IllegalStateException("Tệp phụ đề quá lớn (tối đa 20 MB).")
        }
        return decode(bytes)
    }

    fun decode(bytes: ByteArray): String {
        val utf8 = runCatching { bytes.toString(Charsets.UTF_8) }.getOrNull()
        if (utf8 != null && !utf8.contains('\uFFFD')) return utf8.removePrefix("\uFEFF")
        val utf16 = runCatching {
            if (bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) {
                String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)
            } else {
                String(bytes, Charsets.UTF_16LE)
            }
        }.getOrNull()
        if (utf16 != null && utf16.isNotBlank()) return utf16.removePrefix("\uFEFF")
        return bytes.toString(Charsets.ISO_8859_1)
    }

    fun parse(context: Context, uri: Uri): List<Cue> = SubtitleCodec.parse(readText(context, uri))

    fun writeToCache(context: Context, baseName: String, cues: List<Cue>, format: SubtitleFormat): File {
        val ext = when (format) {
            SubtitleFormat.SRT -> "srt"
            SubtitleFormat.VTT -> "vtt"
            SubtitleFormat.ASS -> "ass"
        }
        val dir = File(context.filesDir, "exports").apply { mkdirs() }
        val file = File(dir, "${Files.sanitize(baseName)}.$ext")
        file.writeText(SubtitleCodec.serialize(cues, format))
        return file
    }

    fun exportProject(context: Context, project: Project, cues: List<Cue>, format: SubtitleFormat): File {
        return writeToCache(context, project.name, cues, format)
    }

    /** Lưu nội dung vào URI do người dùng chọn (SAF), ghi qua stream. */
    fun saveToUri(context: Context, uri: Uri, content: String) {
        context.contentResolver.openOutputStream(uri)?.use { output ->
            output.write(content.toByteArray(Charsets.UTF_8))
            output.flush()
        } ?: throw IllegalStateException("Không ghi được vào vị trí đã chọn.")
    }

    fun serialize(cues: List<Cue>, format: SubtitleFormat): String =
        SubtitleCodec.serialize(cues, format)
}
