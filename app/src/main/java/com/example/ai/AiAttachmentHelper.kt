package com.example.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import android.media.ExifInterface
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.os.StatFs
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import com.example.engine.DeviceProfile
import com.example.engine.OptimizationTier
import com.example.engine.ZipAnalyzer
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.util.Locale
import java.util.UUID
import java.util.zip.ZipInputStream
import kotlin.math.max
import kotlin.math.roundToInt

enum class AttachmentKind(val badge: String) {
    IMAGE("FOTO"),
    VIDEO("VIDEO"),
    AUDIO("AUDIO"),
    PDF("PDF"),
    ZIP_ARCHIVE("ZIP"),
    TEXT_CODE("KODE"),
    OTHER_FILE("FILE")
}

data class AiAttachmentItem(
    val id: String,
    val stagedFilePath: String,
    val displayUri: Uri,
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val kind: AttachmentKind,
    val isFromCamera: Boolean = false
) {
    val formattedSize: String
        get() = AiAttachmentProcessor.formatAttachmentSize(sizeBytes)
}

sealed interface AiMediaPart {
    val label: String

    data class TextBlock(
        override val label: String,
        val text: String
    ) : AiMediaPart

    data class ImageBitmapPart(
        override val label: String,
        val bitmap: Bitmap
    ) : AiMediaPart

    data class InlineBinaryPart(
        override val label: String,
        val bytes: ByteArray,
        val mimeType: String
    ) : AiMediaPart
}

data class AiChatAttachmentBadge(
    val name: String,
    val kind: AttachmentKind,
    val sizeLabel: String,
    val thumbnailUri: Uri? = null
)

data class AiChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val attachments: List<AiChatAttachmentBadge> = emptyList(),
    val isError: Boolean = false,
    val timestampMillis: Long = System.currentTimeMillis()
)

object AiAttachmentProcessor {

    const val INLINE_WIRE_FILE_THRESHOLD_BYTES = 16L * 1024L * 1024L
    const val MAX_TOTAL_INLINE_BYTES = 16L * 1024L * 1024L // Keep Gemini HTTP inline wire payload safely under 20 MB
    private const val MAX_INLINE_BITMAPS = 14
    private const val MAX_TOTAL_TEXT_BUDGET = 48_000
    private const val MIN_FREE_DISK_MARGIN_BYTES = 32L * 1024L * 1024L

    private val IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp", "heic", "heif", "gif", "bmp")
    private val VIDEO_EXTENSIONS = setOf("mp4", "webm", "mov", "3gp", "3gpp", "mkv", "avi", "mpeg", "mpg", "m4v")
    private val AUDIO_EXTENSIONS = setOf("mp3", "wav", "ogg", "aac", "m4a", "flac", "opus", "aiff")
    private val ZIP_EXTENSIONS = setOf("zip", "jar", "apk", "aab", "xapk")
    private val EXTRA_TEXT_EXTENSIONS = setOf(
        "py", "sh", "bat", "ps1", "rb", "go", "rs", "c", "cpp", "cc", "h", "hpp",
        "php", "swift", "dart", "toml", "ini", "cfg", "conf", "log", "env", "gitignore"
    )

    fun createCameraOutputTarget(context: Context): Pair<File, Uri> {
        val dir = File(context.cacheDir, "ai_camera").apply { mkdirs() }
        val file = File(dir, "cam_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        return file to uri
    }

    fun stageUriAttachment(
        context: Context,
        uri: Uri,
        isFromCamera: Boolean = false,
        forcedName: String? = null
    ): AiAttachmentItem {
        val (rawName, declaredSize) = resolveFileMeta(context, uri, forcedName)
        val safeName = rawName.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "attachment.bin" }
        val detectedMime = context.contentResolver.getType(uri)
        val kind = classifyAttachmentKind(rawName, detectedMime)
        val normalizedMime = normalizeMimeForGemini(rawName, detectedMime, kind)

        val dir = File(context.cacheDir, "ai_attachments").apply { mkdirs() }
        val freeBytes = runCatching { StatFs(dir.absolutePath).availableBytes }.getOrDefault(Long.MAX_VALUE)
        if (freeBytes < MIN_FREE_DISK_MARGIN_BYTES) {
            throw IllegalStateException("Ruang penyimpanan internal perangkat hampir penuh (sisa < 32 MB).")
        }
        if (declaredSize != null && declaredSize > (freeBytes - MIN_FREE_DISK_MARGIN_BYTES)) {
            throw IllegalStateException(
                "Ruang penyimpanan tersisa (${formatAttachmentSize(freeBytes)}) tidak cukup untuk '$rawName' (${formatAttachmentSize(declaredSize)})."
            )
        }

        val id = UUID.randomUUID().toString().take(12)
        val outFile = File(dir, "${id}_$safeName")

        var copiedBytes = 0L
        var nextDiskCheckBytes = 16L * 1024L * 1024L
        try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                outFile.outputStream().buffered(64 * 1024).use { output ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val read = input.read(buf)
                        if (read <= 0) break
                        copiedBytes += read
                        if (copiedBytes >= nextDiskCheckBytes) {
                            val remaining = runCatching { StatFs(dir.absolutePath).availableBytes }.getOrDefault(Long.MAX_VALUE)
                            if (remaining < MIN_FREE_DISK_MARGIN_BYTES) {
                                throw IllegalStateException("Penyimpanan perangkat hampir penuh saat menyalin '$rawName'.")
                            }
                            nextDiskCheckBytes += 16L * 1024L * 1024L
                        }
                        output.write(buf, 0, read)
                    }
                    output.flush()
                }
            } ?: throw IllegalStateException("Tidak dapat membuka file '$rawName'.")
        } catch (t: Throwable) {
            outFile.delete()
            throw t
        }

        return AiAttachmentItem(
            id = id,
            stagedFilePath = outFile.absolutePath,
            displayUri = Uri.fromFile(outFile),
            displayName = rawName,
            mimeType = normalizedMime,
            sizeBytes = outFile.length(),
            kind = kind,
            isFromCamera = isFromCamera
        )
    }

    fun stageFileDirectly(
        file: File,
        isFromCamera: Boolean = false
    ): AiAttachmentItem {
        if (!file.exists() || file.length() == 0L) {
            throw IllegalStateException("File hasil kamera kosong atau tidak ditemukan.")
        }
        val kind = classifyAttachmentKind(file.name, "image/jpeg")
        if (kind == AttachmentKind.IMAGE && file.length() > 2_000_000L) {
            compressImageFileInPlace(file)
        }
        val id = UUID.randomUUID().toString().take(12)
        return AiAttachmentItem(
            id = id,
            stagedFilePath = file.absolutePath,
            displayUri = Uri.fromFile(file),
            displayName = file.name,
            mimeType = "image/jpeg",
            sizeBytes = file.length(),
            kind = kind,
            isFromCamera = isFromCamera
        )
    }

    fun deleteStagedFile(item: AiAttachmentItem) {
        runCatching { File(item.stagedFilePath).delete() }
    }

    fun prepareMediaParts(
        attachments: List<AiAttachmentItem>,
        deviceProfile: DeviceProfile
    ): List<AiMediaPart> {
        if (attachments.isEmpty()) return emptyList()

        val maxDim = when {
            attachments.size > 8 || deviceProfile.isLowRamDevice -> 768
            deviceProfile.tier == OptimizationTier.BALANCED -> 1024
            else -> 1440
        }
        val textCap = deviceProfile.maxEditorChars.coerceIn(10_000, 28_000)

        val parts = mutableListOf<AiMediaPart>()
        var inlineUsed = 0L
        var bitmapCount = 0
        var remainingTextBudget = MAX_TOTAL_TEXT_BUDGET

        for ((index, item) in attachments.withIndex()) {
            val file = File(item.stagedFilePath)
            if (!file.exists()) {
                parts.add(
                    AiMediaPart.TextBlock(
                        label = item.displayName,
                        text = "[Lampiran '${item.displayName}' tidak lagi tersedia di cache lokal.]"
                    )
                )
                continue
            }

            val size = file.length()
            if (size == 0L) {
                parts.add(
                    AiMediaPart.TextBlock(
                        label = item.displayName,
                        text = "[Lampiran file kosong '${item.displayName}' • MIME: ${item.mimeType} • Ukuran: 0 B]"
                    )
                )
                continue
            }

            val remainingFiles = (attachments.size - index).coerceAtLeast(1)
            val adaptiveTextCap = if (remainingTextBudget <= 400) {
                0
            } else {
                (remainingTextBudget / remainingFiles).coerceIn(1_200, textCap)
            }

            when (item.kind) {
                AttachmentKind.IMAGE -> {
                    val bmp = if (bitmapCount < MAX_INLINE_BITMAPS) {
                        decodeScaledBitmap(file, maxDimension = maxDim)
                    } else null
                    if (bmp != null) {
                        bitmapCount++
                        inlineUsed += 350_000L
                        parts.add(AiMediaPart.ImageBitmapPart(item.displayName, bmp))
                    } else if (bitmapCount < MAX_INLINE_BITMAPS &&
                        size <= INLINE_WIRE_FILE_THRESHOLD_BYTES &&
                        (inlineUsed + size) <= MAX_TOTAL_INLINE_BYTES
                    ) {
                        inlineUsed += size
                        parts.add(AiMediaPart.InlineBinaryPart(item.displayName, file.readBytes(), item.mimeType))
                    } else {
                        parts.add(
                            AiMediaPart.TextBlock(
                                label = item.displayName,
                                text = "[Lampiran gambar '${item.displayName}' • MIME: ${item.mimeType} • Ukuran: ${formatAttachmentSize(size)}]"
                            )
                        )
                    }
                }

                AttachmentKind.VIDEO -> {
                    if (size <= INLINE_WIRE_FILE_THRESHOLD_BYTES && (inlineUsed + size) <= MAX_TOTAL_INLINE_BYTES) {
                        inlineUsed += size
                        parts.add(AiMediaPart.InlineBinaryPart(item.displayName, file.readBytes(), item.mimeType))
                    } else {
                        val frameLimit = (MAX_INLINE_BITMAPS - bitmapCount).coerceIn(0, 6)
                        val extracted = extractLargeVideoFramesAndMetadata(
                            file = file,
                            displayName = item.displayName,
                            mimeType = item.mimeType,
                            sizeBytes = size,
                            maxDim = maxDim.coerceAtMost(1024),
                            maxFrames = frameLimit
                        )
                        bitmapCount += extracted.count { it is AiMediaPart.ImageBitmapPart }
                        inlineUsed += extracted.count { it is AiMediaPart.ImageBitmapPart } * 300_000L
                        parts.addAll(extracted)
                    }
                }

                AttachmentKind.PDF -> {
                    if (size <= INLINE_WIRE_FILE_THRESHOLD_BYTES && (inlineUsed + size) <= MAX_TOTAL_INLINE_BYTES) {
                        inlineUsed += size
                        parts.add(AiMediaPart.InlineBinaryPart(item.displayName, file.readBytes(), item.mimeType))
                    } else {
                        val pageLimit = (MAX_INLINE_BITMAPS - bitmapCount).coerceIn(0, 6)
                        val extracted = extractLargePdfPagesAndMetadata(
                            file = file,
                            displayName = item.displayName,
                            sizeBytes = size,
                            maxDim = maxDim.coerceAtMost(1280),
                            maxPages = pageLimit
                        )
                        bitmapCount += extracted.count { it is AiMediaPart.ImageBitmapPart }
                        inlineUsed += extracted.count { it is AiMediaPart.ImageBitmapPart } * 300_000L
                        parts.addAll(extracted)
                    }
                }

                AttachmentKind.AUDIO -> {
                    if (size <= INLINE_WIRE_FILE_THRESHOLD_BYTES && (inlineUsed + size) <= MAX_TOTAL_INLINE_BYTES) {
                        inlineUsed += size
                        parts.add(AiMediaPart.InlineBinaryPart(item.displayName, file.readBytes(), item.mimeType))
                    } else {
                        parts.add(
                            extractLargeAudioMetadata(
                                file = file,
                                displayName = item.displayName,
                                mimeType = item.mimeType,
                                sizeBytes = size
                            )
                        )
                    }
                }

                AttachmentKind.TEXT_CODE -> {
                    if (adaptiveTextCap <= 0) {
                        parts.add(
                            AiMediaPart.TextBlock(
                                label = item.displayName,
                                text = "[Lampiran file kode '${item.displayName}' • MIME: ${item.mimeType} • Ukuran: ${item.formattedSize}]"
                            )
                        )
                    } else {
                        val content = readBoundedUtf8Text(file, maxChars = adaptiveTextCap)
                        val block = buildString {
                            append("--- LAMPIRAN FILE (${item.mimeType} • ${item.formattedSize}): ${item.displayName} ---\n")
                            append(content)
                            append("\n--- AKHIR ${item.displayName} ---")
                        }
                        remainingTextBudget = (remainingTextBudget - block.length).coerceAtLeast(0)
                        parts.add(AiMediaPart.TextBlock(item.displayName, block))
                    }
                }

                AttachmentKind.ZIP_ARCHIVE -> {
                    val budget = adaptiveTextCap.coerceAtLeast(1_500)
                    val summary = extractArchiveSummaryForAi(file, item.displayName, maxTotalChars = budget)
                    remainingTextBudget = (remainingTextBudget - summary.length).coerceAtLeast(0)
                    parts.add(AiMediaPart.TextBlock(item.displayName, summary))
                }

                AttachmentKind.OTHER_FILE -> {
                    val sampleSize = minOf(size, 4096L).toInt()
                    val sample = ByteArray(sampleSize)
                    FileInputStream(file).use { it.read(sample) }
                    if (looksLikeUtf8Text(sample) && adaptiveTextCap > 0) {
                        val content = readBoundedUtf8Text(file, maxChars = adaptiveTextCap)
                        val block = "--- LAMPIRAN TEKS (${item.mimeType} • ${item.formattedSize}): ${item.displayName} ---\n$content\n--- AKHIR ${item.displayName} ---"
                        remainingTextBudget = (remainingTextBudget - block.length).coerceAtLeast(0)
                        parts.add(AiMediaPart.TextBlock(item.displayName, block))
                    } else {
                        val hexHeader = sample.take(24).joinToString(" ") { "%02X".format(it) }
                        parts.add(
                            AiMediaPart.TextBlock(
                                label = item.displayName,
                                text = "[Lampiran file biner '${item.displayName}' • MIME: ${item.mimeType} • Ukuran: ${item.formattedSize} • Header hex: $hexHeader]"
                            )
                        )
                    }
                }
            }
        }
        return parts
    }

    private fun extractLargeVideoFramesAndMetadata(
        file: File,
        displayName: String,
        mimeType: String,
        sizeBytes: Long,
        maxDim: Int,
        maxFrames: Int = 6
    ): List<AiMediaPart> {
        val out = mutableListOf<AiMediaPart>()
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(file.absolutePath)
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH).orEmpty()
            val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT).orEmpty()
            val bitrate = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toLongOrNull() ?: 0L

            val framesToCapture = maxFrames.coerceAtLeast(0)
            val capturedFrames = mutableListOf<AiMediaPart.ImageBitmapPart>()
            if (framesToCapture > 0 && durationMs > 0L) {
                for (idx in 0 until framesToCapture) {
                    val ratio = if (framesToCapture == 1) 0.5 else (idx + 0.5) / framesToCapture.toDouble()
                    val timeUs = (durationMs * 1000L * ratio).toLong().coerceAtLeast(0L)
                    val frame = runCatching {
                        retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    }.getOrNull()
                    if (frame != null) {
                        val scaled = scaleBitmapDown(frame, maxDim)
                        val sec = timeUs / 1_000_000.0
                        capturedFrames.add(
                            AiMediaPart.ImageBitmapPart(
                                label = "$displayName @ ${String.format(Locale.US, "%.1fs", sec)}",
                                bitmap = scaled
                            )
                        )
                    }
                }
            } else if (framesToCapture > 0) {
                val frame = runCatching { retriever.getFrameAtTime(0L) }.getOrNull()
                if (frame != null) {
                    capturedFrames.add(AiMediaPart.ImageBitmapPart(displayName, scaleBitmapDown(frame, maxDim)))
                }
            }

            val metaSummary = buildString {
                append("--- LAMPIRAN VIDEO BESAR ($mimeType • ${formatAttachmentSize(sizeBytes)}): $displayName ---\n")
                if (durationMs > 0L) append("Durasi: ${String.format(Locale.US, "%.1f", durationMs / 1000.0)} detik\n")
                if (width.isNotBlank() && height.isNotBlank()) append("Resolusi: ${width}x${height}\n")
                if (bitrate > 0L) append("Bitrate: ${bitrate / 1000} kbps\n")
                append("Mode: Video > 16 MB diekstrak menjadi ${capturedFrames.size} keyframe sampel berurutan agar diproses cepat tanpa batas ukuran.\n")
                append("--- AKHIR INFO VIDEO ---")
            }
            out.add(AiMediaPart.TextBlock(displayName, metaSummary))
            out.addAll(capturedFrames)
        } catch (t: Throwable) {
            out.add(
                AiMediaPart.TextBlock(
                    label = displayName,
                    text = "[Lampiran video besar '$displayName' • MIME: $mimeType • Ukuran: ${formatAttachmentSize(sizeBytes)} (ekstraksi frame dilewati: ${t.localizedMessage ?: "codec tidak didukung"})]"
                )
            )
        } finally {
            runCatching { retriever.release() }
        }
        return out
    }

    private fun extractLargePdfPagesAndMetadata(
        file: File,
        displayName: String,
        sizeBytes: Long,
        maxDim: Int,
        maxPages: Int = 6
    ): List<AiMediaPart> {
        val out = mutableListOf<AiMediaPart>()
        var pfd: ParcelFileDescriptor? = null
        var renderer: PdfRenderer? = null
        try {
            pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            renderer = PdfRenderer(pfd)
            val pageCount = renderer.pageCount
            val targetPages = maxPages.coerceAtLeast(0)
            val sampleIndices = when {
                targetPages == 0 || pageCount == 0 -> emptyList()
                pageCount <= targetPages -> (0 until pageCount).toList()
                targetPages == 1 -> listOf(0)
                else -> (0 until targetPages).map { i -> ((i * (pageCount - 1)) / (targetPages - 1).toDouble()).roundToInt() }.distinct()
            }

            val rendered = mutableListOf<AiMediaPart.ImageBitmapPart>()
            for (pageIndex in sampleIndices) {
                renderer.openPage(pageIndex).use { page ->
                    val scale = minOf(
                        maxDim.toFloat() / page.width.coerceAtLeast(1).toFloat(),
                        maxDim.toFloat() / page.height.coerceAtLeast(1).toFloat(),
                        2.0f
                    ).coerceAtLeast(0.5f)
                    val targetW = (page.width * scale).roundToInt().coerceIn(256, maxDim)
                    val targetH = (page.height * scale).roundToInt().coerceIn(256, maxDim)
                    val bmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                    Canvas(bmp).drawColor(Color.WHITE)
                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    rendered.add(
                        AiMediaPart.ImageBitmapPart(
                            label = "$displayName (Hal ${pageIndex + 1}/$pageCount)",
                            bitmap = bmp
                        )
                    )
                }
            }

            out.add(
                AiMediaPart.TextBlock(
                    label = displayName,
                    text = "--- LAMPIRAN PDF BESAR (${formatAttachmentSize(sizeBytes)}): $displayName ---\n" +
                        "Total halaman: $pageCount halaman.\n" +
                        "Mode: PDF > 16 MB dirender menjadi ${rendered.size} sampel halaman visual (${sampleIndices.joinToString(", ") { (it + 1).toString() }}) untuk dianalisis AI."
                )
            )
            out.addAll(rendered)
        } catch (t: Throwable) {
            out.add(
                AiMediaPart.TextBlock(
                    label = displayName,
                    text = "[Lampiran PDF besar '$displayName' • Ukuran: ${formatAttachmentSize(sizeBytes)} (gagal render halaman: ${t.localizedMessage ?: "error"})]"
                )
            )
        } finally {
            runCatching { renderer?.close() }
            runCatching { pfd?.close() }
        }
        return out
    }

    private fun extractLargeAudioMetadata(
        file: File,
        displayName: String,
        mimeType: String,
        sizeBytes: Long
    ): AiMediaPart.TextBlock {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            val bitrate = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toLongOrNull() ?: 0L
            val title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE).orEmpty()
            val artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST).orEmpty()
            val info = buildString {
                append("--- LAMPIRAN AUDIO BESAR ($mimeType • ${formatAttachmentSize(sizeBytes)}): $displayName ---\n")
                if (durationMs > 0L) append("Durasi: ${String.format(Locale.US, "%.1f", durationMs / 1000.0)} detik\n")
                if (bitrate > 0L) append("Bitrate: ${bitrate / 1000} kbps\n")
                if (title.isNotBlank()) append("Judul: $title\n")
                if (artist.isNotBlank()) append("Artis: $artist\n")
                append("Catatan: Audio melebihi batas kirim langsung 16 MB sehingga dirangkum metadatanya.")
            }
            AiMediaPart.TextBlock(displayName, info)
        } catch (_: Throwable) {
            AiMediaPart.TextBlock(
                displayName,
                "[Lampiran audio besar '$displayName' • MIME: $mimeType • Ukuran: ${formatAttachmentSize(sizeBytes)}]"
            )
        } finally {
            runCatching { retriever.release() }
        }
    }

    fun classifyAttachmentKind(fileName: String, mimeType: String?): AttachmentKind {
        val ext = fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
        val mime = mimeType?.lowercase(Locale.ROOT).orEmpty()
        return when {
            mime.startsWith("image/") || ext in IMAGE_EXTENSIONS -> AttachmentKind.IMAGE
            mime.startsWith("video/") || ext in VIDEO_EXTENSIONS -> AttachmentKind.VIDEO
            mime.startsWith("audio/") || ext in AUDIO_EXTENSIONS -> AttachmentKind.AUDIO
            mime == "application/pdf" || ext == "pdf" -> AttachmentKind.PDF
            mime in setOf("application/zip", "application/x-zip-compressed", "application/vnd.android.package-archive") ||
                ext in ZIP_EXTENSIONS -> AttachmentKind.ZIP_ARCHIVE
            mime.startsWith("text/") ||
                mime in setOf("application/json", "application/xml", "application/javascript", "application/x-javascript") ||
                ZipAnalyzer.isTextSourcePath(fileName) ||
                ext in EXTRA_TEXT_EXTENSIONS -> AttachmentKind.TEXT_CODE
            else -> AttachmentKind.OTHER_FILE
        }
    }

    fun normalizeMimeForGemini(
        fileName: String,
        rawMime: String?,
        kind: AttachmentKind = classifyAttachmentKind(fileName, rawMime)
    ): String {
        val ext = fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
        val mime = rawMime?.lowercase(Locale.ROOT)?.substringBefore(';')?.trim().orEmpty()
        return when (kind) {
            AttachmentKind.IMAGE -> when (ext) {
                "png" -> "image/png"
                "webp" -> "image/webp"
                "heic" -> "image/heic"
                "heif" -> "image/heif"
                else -> if (mime in setOf("image/jpeg", "image/png", "image/webp", "image/heic", "image/heif")) mime else "image/jpeg"
            }
            AttachmentKind.VIDEO -> when (ext) {
                "webm" -> "video/webm"
                "mov" -> "video/quicktime"
                "3gp", "3gpp" -> "video/3gpp"
                "avi" -> "video/avi"
                "mpeg", "mpg" -> "video/mpeg"
                else -> if (mime in setOf("video/mp4", "video/webm", "video/quicktime", "video/3gpp", "video/mpeg", "video/avi")) mime else "video/mp4"
            }
            AttachmentKind.AUDIO -> when (ext) {
                "wav" -> "audio/wav"
                "ogg", "opus" -> "audio/ogg"
                "aac" -> "audio/aac"
                "flac" -> "audio/flac"
                "m4a" -> "audio/mp4"
                else -> if (mime.startsWith("audio/")) mime else "audio/mpeg"
            }
            AttachmentKind.PDF -> "application/pdf"
            AttachmentKind.ZIP_ARCHIVE -> "application/zip"
            AttachmentKind.TEXT_CODE -> if (mime.startsWith("text/")) mime else "text/plain"
            AttachmentKind.OTHER_FILE -> mime.ifBlank { "application/octet-stream" }
        }
    }

    /**
     * Unlimited attachment size support: files larger than 16 MB are kept on disk and automatically
     * adapted (scaled bitmaps, video keyframes, PDF page renders, streamed summaries) before sending.
     */
    @Suppress("UNUSED_PARAMETER")
    fun validateTotalPayloadBudget(
        attachments: List<AiAttachmentItem>,
        maxBatchBytes: Long = MAX_TOTAL_INLINE_BYTES
    ): String? = null

    fun looksLikeUtf8Text(sample: ByteArray): Boolean {
        if (sample.isEmpty()) return false
        var printable = 0
        for (b in sample) {
            val v = b.toInt() and 0xFF
            if (v == 0) return false
            if (v in 0x20..0x7E || v == 0x09 || v == 0x0A || v == 0x0D || v >= 0x80) {
                printable++
            }
        }
        return (printable.toDouble() / sample.size.toDouble()) >= 0.85
    }

    fun formatAttachmentSize(bytes: Long): String {
        return when {
            bytes < 1024L -> "$bytes B"
            bytes < 1024L * 1024L -> "${(bytes / 1024.0).roundToInt()} KB"
            bytes < 1024L * 1024L * 1024L -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
            else -> String.format(Locale.US, "%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0))
        }
    }

    private fun resolveFileMeta(context: Context, uri: Uri, forcedName: String?): Pair<String, Long?> {
        var queriedName: String? = null
        var queriedSize: Long? = null
        runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null,
                null,
                null
            )?.use { c ->
                if (c.moveToFirst()) {
                    val nameIdx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (nameIdx >= 0) {
                        queriedName = c.getString(nameIdx)?.takeIf { it.isNotBlank() }
                    }
                    val sizeIdx = c.getColumnIndex(OpenableColumns.SIZE)
                    if (sizeIdx >= 0 && !c.isNull(sizeIdx)) {
                        val size = c.getLong(sizeIdx)
                        if (size > 0L) queriedSize = size
                    }
                }
            }
        }
        val finalName = forcedName?.takeIf { it.isNotBlank() }
            ?: queriedName
            ?: uri.lastPathSegment?.substringAfterLast('/')?.ifBlank { null }
            ?: "lampiran"
        return finalName to queriedSize
    }

    private fun readBoundedUtf8Text(file: File, maxChars: Int): String {
        val totalLen = file.length()
        val maxReadBytes = minOf(totalLen, maxChars.toLong() * 3L, 256L * 1024L).toInt().coerceAtLeast(0)
        val buf = ByteArray(maxReadBytes)
        var totalRead = 0
        FileInputStream(file).use { input ->
            while (totalRead < maxReadBytes) {
                val read = input.read(buf, totalRead, maxReadBytes - totalRead)
                if (read <= 0) break
                totalRead += read
            }
        }
        val text = buf.decodeToString(0, totalRead)
        return if (text.length > maxChars || totalLen > maxReadBytes.toLong()) {
            text.take(maxChars) + "\n/* ...dipotong dari total ${formatAttachmentSize(totalLen)} demi hemat memori... */"
        } else {
            text
        }
    }

    private fun extractArchiveSummaryForAi(
        zipFile: File,
        displayName: String,
        maxTotalChars: Int
    ): String {
        val sb = StringBuilder()
        val entryNames = mutableListOf<String>()
        var remaining = maxTotalChars

        runCatching {
            ZipInputStream(FileInputStream(zipFile).buffered(32 * 1024)).use { zis ->
                val buffer = ByteArray(16 * 1024)
                while (true) {
                    val entry = zis.nextEntry ?: break
                    if (!entry.isDirectory) {
                        val clean = ZipAnalyzer.sanitizeZipPath(entry.name)
                        if (clean.isNotEmpty()) {
                            entryNames.add(clean)
                            if (ZipAnalyzer.isTextSourcePath(clean) && remaining > 512) {
                                val out = ByteArrayOutputStream()
                                var readTotal = 0
                                while (true) {
                                    val r = zis.read(buffer)
                                    if (r <= 0) break
                                    readTotal += r
                                    if (readTotal > 64 * 1024) break
                                    out.write(buffer, 0, r)
                                }
                                val text = out.toByteArray().toString(Charsets.UTF_8)
                                val snippet = if (text.length > 6000) text.take(6000) + "\n/* ... */" else text
                                val block = "\n--- ZIP ENTRY: $clean ---\n$snippet\n"
                                if (block.length <= remaining) {
                                    sb.append(block)
                                    remaining -= block.length
                                }
                            }
                        }
                    }
                    zis.closeEntry()
                }
            }
        }

        val header = buildString {
            append("=== LAMPIRAN ARSIP '$displayName' (${entryNames.size} file • ${formatAttachmentSize(zipFile.length())}) ===\n")
            if (entryNames.isNotEmpty()) {
                append("Daftar file: ${entryNames.take(60).joinToString(", ")}\n")
                if (entryNames.size > 60) append("... dan ${entryNames.size - 60} file lainnya.\n")
            }
        }
        return header + sb.toString()
    }

    private fun scaleBitmapDown(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val curMax = max(bitmap.width, bitmap.height)
        if (curMax <= maxDimension) return bitmap
        val scale = maxDimension.toFloat() / curMax.toFloat()
        val dstW = (bitmap.width * scale).roundToInt().coerceAtLeast(1)
        val dstH = (bitmap.height * scale).roundToInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(bitmap, dstW, dstH, true)
        if (scaled !== bitmap) bitmap.recycle()
        return scaled
    }

    private fun decodeScaledBitmap(file: File, maxDimension: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        val rawW = bounds.outWidth
        val rawH = bounds.outHeight
        if (rawW <= 0 || rawH <= 0) return null

        var sample = 1
        while ((rawW / sample) > maxDimension || (rawH / sample) > maxDimension) {
            sample *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = BitmapFactory.decodeFile(file.absolutePath, decodeOpts) ?: return null
        val oriented = applyExifOrientation(file, decoded)

        val curMax = max(oriented.width, oriented.height)
        if (curMax <= maxDimension) return oriented

        val scale = maxDimension.toFloat() / curMax.toFloat()
        val dstW = (oriented.width * scale).roundToInt().coerceAtLeast(1)
        val dstH = (oriented.height * scale).roundToInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(oriented, dstW, dstH, true)
        if (scaled !== oriented) oriented.recycle()
        return scaled
    }

    private fun compressImageFileInPlace(file: File) {
        val bmp = decodeScaledBitmap(file, maxDimension = 1440) ?: return
        runCatching {
            file.outputStream().use { out ->
                bmp.compress(Bitmap.CompressFormat.JPEG, 86, out)
            }
        }
        bmp.recycle()
    }

    private fun applyExifOrientation(file: File, bitmap: Bitmap): Bitmap {
        val orientation = runCatching {
            ExifInterface(file.absolutePath).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val degrees = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        if (degrees == 0f) return bitmap

        val matrix = Matrix().apply { postRotate(degrees) }
        val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (rotated !== bitmap) bitmap.recycle()
        return rotated
    }
}
