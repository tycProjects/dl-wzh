package com.example.data

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import com.example.model.AudioTrackItem
import com.example.model.VideoClip
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.UUID
import kotlin.math.abs
import kotlin.math.max

class MediaStorageHelper(private val context: Context) {

    private val mediaDir: File
        get() = File(context.filesDir, "media").apply { mkdirs() }

    private val thumbsDir: File
        get() = File(context.filesDir, "thumbs").apply { mkdirs() }

    val exportsDir: File
        get() = File(context.filesDir, "exports").apply { mkdirs() }

    suspend fun importVisualMedia(uri: Uri): VideoClip? = withContext(Dispatchers.IO) {
        try {
            val mimeType = runCatching { context.contentResolver.getType(uri) }.getOrNull().orEmpty()
            val displayNameHint = resolveDisplayName(uri)
            val extRaw = resolveExtension(uri, mimeType, displayNameHint, fallback = "mp4")
            val guessedImage = mimeType.startsWith("image/") ||
                extRaw.lowercase() in IMAGE_EXTENSIONS

            val tempFile = File(mediaDir, "${UUID.randomUUID()}.$extRaw")
            if (!copyUriToFile(uri, tempFile)) {
                tempFile.delete()
                return@withContext null
            }

            // Verify actual content type if MIME was ambiguous
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(tempFile.absolutePath, bounds)
            val isActuallyImage = guessedImage || (bounds.outWidth > 0 && bounds.outHeight > 0)

            if (isActuallyImage) {
                val finalImageFile = ensureCompatibleImageFile(tempFile, extRaw)
                val displayName = displayNameHint ?: "ছবি ক্লিপ"
                val thumbPath = createImageThumbnail(finalImageFile)
                VideoClip(
                    filePath = finalImageFile.absolutePath,
                    displayName = displayName,
                    isImage = true,
                    sourceDurationMs = 4000L,
                    trimStartMs = 0L,
                    trimEndMs = 4000L,
                    thumbnailPaths = listOfNotNull(thumbPath)
                )
            } else {
                val displayName = displayNameHint ?: "ভিডিও ক্লিপ"
                val durationMs = extractDurationMs(tempFile.absolutePath).coerceIn(500L, 3_600_000L)
                val thumbs = extractVideoThumbnails(tempFile.absolutePath, durationMs, count = 6)
                VideoClip(
                    filePath = tempFile.absolutePath,
                    displayName = displayName,
                    isImage = false,
                    sourceDurationMs = durationMs,
                    trimStartMs = 0L,
                    trimEndMs = durationMs,
                    thumbnailPaths = thumbs
                )
            }
        } catch (_: Throwable) {
            null
        }
    }

    suspend fun importAudio(uri: Uri): AudioTrackItem? = withContext(Dispatchers.IO) {
        try {
            val mimeType = runCatching { context.contentResolver.getType(uri) }.getOrNull().orEmpty()
            val displayName = resolveDisplayName(uri) ?: "অডিও ট্র্যাক"
            val ext = resolveExtension(uri, mimeType, displayName, fallback = "mp3")
            val destFile = File(mediaDir, "${UUID.randomUUID()}.$ext")

            if (!copyUriToFile(uri, destFile)) {
                destFile.delete()
                return@withContext null
            }

            val durationMs = extractDurationMs(destFile.absolutePath).coerceIn(500L, 3_600_000L)
            val waveform = extractWaveformSamples(destFile.absolutePath, sampleCount = 48)
            AudioTrackItem(
                filePath = destFile.absolutePath,
                displayName = displayName,
                sourceDurationMs = durationMs,
                trimStartMs = 0L,
                trimEndMs = durationMs,
                waveformSamples = waveform
            )
        } catch (_: Throwable) {
            null
        }
    }

    suspend fun importLocalAudioFile(file: File, label: String): AudioTrackItem? = withContext(Dispatchers.IO) {
        if (!file.exists() || file.length() <= 0L) return@withContext null
        val durationMs = extractDurationMs(file.absolutePath).coerceAtLeast(800L)
        val waveform = extractWaveformSamples(file.absolutePath, sampleCount = 48)
        AudioTrackItem(
            filePath = file.absolutePath,
            displayName = label,
            sourceDurationMs = durationMs,
            trimStartMs = 0L,
            trimEndMs = durationMs,
            loopToFill = false,
            waveformSamples = waveform
        )
    }

    suspend fun extractAudioFromVideo(videoPath: String, label: String): AudioTrackItem? = withContext(Dispatchers.IO) {
        val src = File(videoPath)
        if (!src.exists()) return@withContext null
        val outFile = File(mediaDir, "extracted_${UUID.randomUUID()}.m4a")
        val extractor = MediaExtractor()
        var muxer: MediaMuxer? = null
        return@withContext try {
            extractor.setDataSource(src.absolutePath)
            var audioTrackIndex = -1
            var audioFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val f = extractor.getTrackFormat(i)
                val mime = f.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    audioFormat = f
                    break
                }
            }
            if (audioTrackIndex < 0 || audioFormat == null) return@withContext null
            extractor.selectTrack(audioTrackIndex)
            muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val muxTrack = muxer.addTrack(audioFormat)
            muxer.start()

            val buffer = ByteBuffer.allocate(256 * 1024)
            val info = MediaCodec.BufferInfo()
            while (true) {
                val sampleSize = extractor.readSampleData(buffer, 0)
                if (sampleSize < 0) break
                info.offset = 0
                info.size = sampleSize
                info.presentationTimeUs = extractor.sampleTime.coerceAtLeast(0L)
                info.flags = if ((extractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) {
                    MediaCodec.BUFFER_FLAG_KEY_FRAME
                } else 0
                muxer.writeSampleData(muxTrack, buffer, info)
                extractor.advance()
            }
            muxer.stop()
            muxer.release()
            muxer = null
            importLocalAudioFile(outFile, label)
        } catch (_: Throwable) {
            outFile.delete()
            null
        } finally {
            runCatching { muxer?.release() }
            runCatching { extractor.release() }
        }
    }

    suspend fun captureFreezeFrame(videoPath: String, positionMs: Long, label: String): VideoClip? = withContext(Dispatchers.IO) {
        val src = File(videoPath)
        if (!src.exists()) return@withContext null
        val retriever = MediaMetadataRetriever()
        return@withContext try {
            retriever.setDataSource(src.absolutePath)
            val frame = retriever.getFrameAtTime(
                positionMs.coerceAtLeast(0L) * 1000L,
                MediaMetadataRetriever.OPTION_CLOSEST_SYNC
            ) ?: return@withContext null
            val outFile = File(mediaDir, "freeze_${UUID.randomUUID()}.jpg")
            FileOutputStream(outFile).use { frame.compress(Bitmap.CompressFormat.JPEG, 92, it) }
            frame.recycle()
            val thumb = createImageThumbnail(outFile)
            VideoClip(
                filePath = outFile.absolutePath,
                displayName = label,
                isImage = true,
                sourceDurationMs = 3000L,
                trimStartMs = 0L,
                trimEndMs = 3000L,
                thumbnailPaths = listOfNotNull(thumb)
            )
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    suspend fun calculateStorageUsageBytes(): Long = withContext(Dispatchers.IO) {
        fun folderBytes(dir: File): Long = dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        folderBytes(mediaDir) + folderBytes(thumbsDir) + folderBytes(exportsDir)
    }

    suspend fun clearExportCache(): Long = withContext(Dispatchers.IO) {
        exportsDir.listFiles()?.forEach { it.delete() }
        calculateStorageUsageBytes()
    }

    suspend fun importOverlayImage(uri: Uri): String? = withContext(Dispatchers.IO) {
        try {
            val mimeType = runCatching { context.contentResolver.getType(uri) }.getOrNull().orEmpty()
            val nameHint = resolveDisplayName(uri)
            val ext = resolveExtension(uri, mimeType, nameHint, fallback = "png")
            val destFile = File(mediaDir, "overlay_${UUID.randomUUID()}.$ext")
            if (!copyUriToFile(uri, destFile)) {
                destFile.delete()
                return@withContext null
            }
            ensureCompatibleImageFile(destFile, ext).absolutePath
        } catch (_: Throwable) {
            null
        }
    }

    fun createExportFile(projectTitle: String): File {
        val safeName = projectTitle.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(24).ifBlank { "DeshiEdit" }
        return File(exportsDir, "${safeName}_${System.currentTimeMillis()}.mp4")
    }

    suspend fun saveExportToGallery(sourceFile: File, title: String): Uri? = withContext(Dispatchers.IO) {
        if (!sourceFile.exists()) return@withContext null
        val fileName = "${title.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "DeshiEdit" }}_${System.currentTimeMillis()}.mp4"
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/DeshiEdit")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
        }
        val resolver = context.contentResolver
        val itemUri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
            ?: return@withContext null
        return@withContext try {
            resolver.openOutputStream(itemUri)?.use { out ->
                sourceFile.inputStream().use { input -> input.copyTo(out) }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Video.Media.IS_PENDING, 0)
                resolver.update(itemUri, values, null, null)
            }
            itemUri
        } catch (_: Throwable) {
            runCatching { resolver.delete(itemUri, null, null) }
            null
        }
    }

    fun getShareUri(file: File): Uri {
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    private fun copyUriToFile(uri: Uri, destFile: File): Boolean {
        if (uri.scheme == "file" && !uri.path.isNullOrBlank()) {
            val src = File(uri.path!!)
            if (src.exists() && src.length() > 0) {
                src.inputStream().use { input ->
                    FileOutputStream(destFile).use { output -> input.copyTo(output) }
                }
                return destFile.exists() && destFile.length() > 0
            }
        }
        try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(destFile).use { output ->
                    input.copyTo(output, bufferSize = 8192)
                }
            }
            if (destFile.exists() && destFile.length() > 0) return true
        } catch (_: Throwable) {
            // Try ParcelFileDescriptor fallback below
        }
        return try {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                FileInputStream(pfd.fileDescriptor).use { input ->
                    FileOutputStream(destFile).use { output ->
                        input.copyTo(output, bufferSize = 8192)
                    }
                }
            }
            destFile.exists() && destFile.length() > 0
        } catch (_: Throwable) {
            false
        }
    }

    private fun ensureCompatibleImageFile(file: File, ext: String): File {
        val lower = ext.lowercase()
        if (lower in setOf("jpg", "jpeg", "png", "webp")) return file
        // Convert HEIC / BMP / GIF / exotic formats into PNG so Media3 BitmapFactoryImageAssetLoader never fails
        return try {
            val bmp = BitmapFactory.decodeFile(file.absolutePath) ?: return file
            val pngFile = File(mediaDir, "${UUID.randomUUID()}.png")
            FileOutputStream(pngFile).use { bmp.compress(Bitmap.CompressFormat.PNG, 95, it) }
            bmp.recycle()
            file.delete()
            pngFile
        } catch (_: Throwable) {
            file
        }
    }

    private fun resolveDisplayName(uri: Uri): String? {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) cursor.getString(idx) else null
                    } else null
                }
        } catch (_: Throwable) {
            uri.lastPathSegment?.substringAfterLast('/')
        }
    }

    private fun resolveExtension(uri: Uri, mimeType: String, nameHint: String?, fallback: String): String {
        val fromMime = if (mimeType.isNotBlank()) MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType) else null
        if (!fromMime.isNullOrBlank()) return fromMime
        val candidate = nameHint ?: uri.lastPathSegment.orEmpty()
        val dot = candidate.lastIndexOf('.')
        if (dot in 1 until candidate.length - 1) {
            val ext = candidate.substring(dot + 1).lowercase().take(5)
            if (ext.all { it.isLetterOrDigit() }) return ext
        }
        return fallback
    }

    private fun extractDurationMs(filePath: String): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(filePath)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 3000L
        } catch (_: Throwable) {
            3000L
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun createImageThumbnail(imageFile: File): String? {
        return try {
            val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
            val bmp = BitmapFactory.decodeFile(imageFile.absolutePath, opts) ?: return null
            val scaled = Bitmap.createScaledBitmap(bmp, 160, 160, true)
            if (scaled != bmp) bmp.recycle()
            val outFile = File(thumbsDir, "thumb_${UUID.randomUUID()}.jpg")
            FileOutputStream(outFile).use { scaled.compress(Bitmap.CompressFormat.JPEG, 80, it) }
            scaled.recycle()
            outFile.absolutePath
        } catch (_: Throwable) {
            null
        }
    }

    private fun extractVideoThumbnails(filePath: String, durationMs: Long, count: Int): List<String> {
        val retriever = MediaMetadataRetriever()
        val result = mutableListOf<String>()
        try {
            retriever.setDataSource(filePath)
            val step = max(1L, durationMs / count)
            for (i in 0 until count) {
                val timeUs = (i * step + step / 2L).coerceAtMost((durationMs - 10L).coerceAtLeast(0L)) * 1000L
                val frame = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                    retriever.getScaledFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, 240, 240)
                } else {
                    retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                } ?: continue
                val ratio = frame.width.toFloat() / max(1, frame.height).toFloat()
                val targetH = 120
                val targetW = (targetH * ratio).toInt().coerceIn(80, 240)
                val scaled = Bitmap.createScaledBitmap(frame, targetW, targetH, true)
                if (scaled != frame) frame.recycle()
                val outFile = File(thumbsDir, "thumb_${UUID.randomUUID()}.jpg")
                FileOutputStream(outFile).use { scaled.compress(Bitmap.CompressFormat.JPEG, 78, it) }
                scaled.recycle()
                result.add(outFile.absolutePath)
            }
        } catch (_: Throwable) {
            // Best-effort thumbnails
        } finally {
            runCatching { retriever.release() }
        }
        return result
    }

    private fun extractWaveformSamples(filePath: String, sampleCount: Int): List<Float> {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        return try {
            extractor.setDataSource(filePath)
            var audioTrackIndex = -1
            var format: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val trackFormat = extractor.getTrackFormat(i)
                val mime = trackFormat.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    format = trackFormat
                    break
                }
            }
            if (audioTrackIndex < 0 || format == null) return List(sampleCount) { 0.35f }
            val mime = format.getString(MediaFormat.KEY_MIME) ?: return List(sampleCount) { 0.35f }
            extractor.selectTrack(audioTrackIndex)
            val durationUs = if (format.containsKey(MediaFormat.KEY_DURATION)) {
                format.getLong(MediaFormat.KEY_DURATION).coerceAtLeast(500_000L)
            } else 10_000_000L

            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(format, null, null, 0)
            codec.start()

            var pcmEncoding = if (format.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                format.getInteger(MediaFormat.KEY_PCM_ENCODING)
            } else AudioFormat.ENCODING_PCM_16BIT

            val bufferInfo = MediaCodec.BufferInfo()
            val peaks = FloatArray(sampleCount)
            val counts = IntArray(sampleCount)
            var sawInputEOS = false
            var sawOutputEOS = false
            var decodedFrames = 0

            while (!sawOutputEOS && decodedFrames < 180) {
                if (!sawInputEOS) {
                    val inIdx = codec.dequeueInputBuffer(4000)
                    if (inIdx >= 0) {
                        val inputBuf = codec.getInputBuffer(inIdx)
                        if (inputBuf == null) {
                            codec.queueInputBuffer(inIdx, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            sawInputEOS = true
                        } else {
                            val sampleSize = extractor.readSampleData(inputBuf, 0)
                            if (sampleSize < 0) {
                                codec.queueInputBuffer(inIdx, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                sawInputEOS = true
                            } else {
                                codec.queueInputBuffer(inIdx, 0, sampleSize, extractor.sampleTime, 0)
                                // Skip ahead gently on long tracks so we sample across duration without seeking codec state
                                val stepAhead = max(1, (durationUs / 1_000_000L).toInt() / 8)
                                for (s in 0 until stepAhead) {
                                    if (!extractor.advance()) break
                                }
                            }
                        }
                    }
                }

                val outIdx = codec.dequeueOutputBuffer(bufferInfo, 4000)
                if (outIdx >= 0) {
                    val outBuf = codec.getOutputBuffer(outIdx)
                    if (outBuf != null && bufferInfo.size > 0) {
                        val dup = outBuf.duplicate().order(ByteOrder.LITTLE_ENDIAN)
                        dup.position(bufferInfo.offset)
                        dup.limit(bufferInfo.offset + bufferInfo.size)
                        var maxAmp = 0f
                        var idx = 0
                        if (pcmEncoding == AudioFormat.ENCODING_PCM_FLOAT) {
                            while (dup.remaining() >= 4 && idx < 512) {
                                val amp = abs(dup.float)
                                if (amp > maxAmp) maxAmp = amp
                                idx++
                            }
                        } else {
                            while (dup.remaining() >= 2 && idx < 512) {
                                val amp = abs(dup.short.toInt()) / 32767f
                                if (amp > maxAmp) maxAmp = amp
                                idx++
                            }
                        }
                        val bucket = ((bufferInfo.presentationTimeUs.toDouble() / max(1L, durationUs)) * sampleCount)
                            .toInt().coerceIn(0, sampleCount - 1)
                        peaks[bucket] = max(peaks[bucket], maxAmp.coerceIn(0.08f, 1f))
                        counts[bucket]++
                    }
                    codec.releaseOutputBuffer(outIdx, false)
                    decodedFrames++
                    if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) sawOutputEOS = true
                } else if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    val outFmt = codec.outputFormat
                    if (outFmt.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                        pcmEncoding = outFmt.getInteger(MediaFormat.KEY_PCM_ENCODING)
                    }
                } else if (outIdx == MediaCodec.INFO_TRY_AGAIN_LATER && sawInputEOS) {
                    break
                }
            }

            var lastVal = 0.35f
            for (i in 0 until sampleCount) {
                if (counts[i] == 0) peaks[i] = lastVal else lastVal = peaks[i]
            }
            peaks.map { it.coerceIn(0.12f, 1f) }
        } catch (_: Throwable) {
            List(sampleCount) { 0.35f }
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }
    }

    companion object {
        private val IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp", "heic", "heif", "bmp", "gif")
    }
}
