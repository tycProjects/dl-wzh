package com.example.data

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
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
import java.io.FileOutputStream
import java.nio.ByteOrder
import java.util.UUID
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

class MediaStorageHelper(private val context: Context) {

    private val mediaDir: File
        get() = File(context.filesDir, "media").apply { mkdirs() }

    private val thumbsDir: File
        get() = File(context.filesDir, "thumbs").apply { mkdirs() }

    val exportsDir: File
        get() = File(context.filesDir, "exports").apply { mkdirs() }

    suspend fun importVisualMedia(uri: Uri): VideoClip? = withContext(Dispatchers.IO) {
        val mimeType = context.contentResolver.getType(uri).orEmpty()
        val isImage = mimeType.startsWith("image/")
        val displayName = resolveDisplayName(uri) ?: if (isImage) "ছবি ক্লিপ" else "ভিডিও ক্লিপ"
        val ext = resolveExtension(uri, mimeType, if (isImage) "jpg" else "mp4")
        val destFile = File(mediaDir, "${UUID.randomUUID()}.$ext")

        if (!copyUriToFile(uri, destFile)) return@withContext null

        if (isImage) {
            val thumbPath = createImageThumbnail(destFile)
            VideoClip(
                filePath = destFile.absolutePath,
                displayName = displayName,
                isImage = true,
                sourceDurationMs = 4000L,
                trimStartMs = 0L,
                trimEndMs = 4000L,
                thumbnailPaths = listOfNotNull(thumbPath)
            )
        } else {
            val durationMs = extractDurationMs(destFile.absolutePath).coerceAtLeast(1000L)
            val thumbs = extractVideoThumbnails(destFile.absolutePath, durationMs, count = 6)
            VideoClip(
                filePath = destFile.absolutePath,
                displayName = displayName,
                isImage = false,
                sourceDurationMs = durationMs,
                trimStartMs = 0L,
                trimEndMs = durationMs,
                thumbnailPaths = thumbs
            )
        }
    }

    suspend fun importAudio(uri: Uri): AudioTrackItem? = withContext(Dispatchers.IO) {
        val mimeType = context.contentResolver.getType(uri).orEmpty()
        val displayName = resolveDisplayName(uri) ?: "অডিও ট্র্যাক"
        val ext = resolveExtension(uri, mimeType, "mp3")
        val destFile = File(mediaDir, "${UUID.randomUUID()}.$ext")

        if (!copyUriToFile(uri, destFile)) return@withContext null

        val durationMs = extractDurationMs(destFile.absolutePath).coerceAtLeast(1000L)
        val waveform = extractWaveformSamples(destFile.absolutePath, sampleCount = 48)
        AudioTrackItem(
            filePath = destFile.absolutePath,
            displayName = displayName,
            sourceDurationMs = durationMs,
            trimStartMs = 0L,
            trimEndMs = durationMs,
            waveformSamples = waveform
        )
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

    suspend fun calculateStorageUsageBytes(): Long = withContext(Dispatchers.IO) {
        fun folderBytes(dir: File): Long = dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        folderBytes(mediaDir) + folderBytes(thumbsDir) + folderBytes(exportsDir)
    }

    suspend fun clearExportCache(): Long = withContext(Dispatchers.IO) {
        exportsDir.listFiles()?.forEach { it.delete() }
        calculateStorageUsageBytes()
    }

    suspend fun importOverlayImage(uri: Uri): String? = withContext(Dispatchers.IO) {
        val mimeType = context.contentResolver.getType(uri).orEmpty()
        val ext = resolveExtension(uri, mimeType, "png")
        val destFile = File(mediaDir, "overlay_${UUID.randomUUID()}.$ext")
        if (!copyUriToFile(uri, destFile)) return@withContext null
        destFile.absolutePath
    }

    fun createExportFile(projectTitle: String): File {
        val safeName = projectTitle.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(24).ifBlank { "CutCraft" }
        return File(exportsDir, "${safeName}_${System.currentTimeMillis()}.mp4")
    }

    suspend fun saveExportToGallery(sourceFile: File, title: String): Uri? = withContext(Dispatchers.IO) {
        if (!sourceFile.exists()) return@withContext null
        val fileName = "${title.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "CutCraft" }}_${System.currentTimeMillis()}.mp4"
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/CutCraft")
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
        } catch (_: Exception) {
            runCatching { resolver.delete(itemUri, null, null) }
            null
        }
    }

    fun getShareUri(file: File): Uri {
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    private fun copyUriToFile(uri: Uri, destFile: File): Boolean {
        return try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(destFile).use { output ->
                    input.copyTo(output)
                }
            }
            destFile.exists() && destFile.length() > 0
        } catch (_: Exception) {
            false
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
        } catch (_: Exception) {
            null
        }
    }

    private fun resolveExtension(uri: Uri, mimeType: String, fallback: String): String {
        val fromMime = MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType)
        if (!fromMime.isNullOrBlank()) return fromMime
        val lastSeg = uri.lastPathSegment.orEmpty()
        val dot = lastSeg.lastIndexOf('.')
        if (dot in 1 until lastSeg.length - 1) {
            return lastSeg.substring(dot + 1).take(6)
        }
        return fallback
    }

    private fun extractDurationMs(filePath: String): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(filePath)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 3000L
        } catch (_: Exception) {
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
        } catch (_: Exception) {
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
                val timeUs = (i * step + step / 2L).coerceAtMost(durationMs - 10L) * 1000L
                val frame = retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    ?: continue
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
        } catch (_: Exception) {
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
            if (audioTrackIndex < 0 || format == null) {
                return List(sampleCount) { 0.35f }
            }
            extractor.selectTrack(audioTrackIndex)
            val durationUs = if (format.containsKey(MediaFormat.KEY_DURATION)) {
                format.getLong(MediaFormat.KEY_DURATION)
            } else 10_000_000L
            val mime = format.getString(MediaFormat.KEY_MIME)!!
            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(format, null, null, 0)
            codec.start()

            val bufferInfo = MediaCodec.BufferInfo()
            val peaks = FloatArray(sampleCount)
            val counts = IntArray(sampleCount)
            var sawInputEOS = false
            var sawOutputEOS = false
            var decodedFrames = 0

            // Sample up to ~250 frames by jumping across the file for fast extraction
            val stepUs = max(100_000L, durationUs / sampleCount)
            var nextSeekBucket = 0

            while (!sawOutputEOS && decodedFrames < 220) {
                if (!sawInputEOS && nextSeekBucket < sampleCount) {
                    val inIdx = codec.dequeueInputBuffer(5000)
                    if (inIdx >= 0) {
                        if (nextSeekBucket > 0) {
                            extractor.seekTo(nextSeekBucket * stepUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
                        }
                        val inputBuf = codec.getInputBuffer(inIdx)!!
                        val sampleSize = extractor.readSampleData(inputBuf, 0)
                        if (sampleSize < 0) {
                            codec.queueInputBuffer(inIdx, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            sawInputEOS = true
                        } else {
                            val pts = extractor.sampleTime
                            codec.queueInputBuffer(inIdx, 0, sampleSize, pts, 0)
                            extractor.advance()
                            nextSeekBucket++
                        }
                    }
                } else if (!sawInputEOS) {
                    val inIdx = codec.dequeueInputBuffer(5000)
                    if (inIdx >= 0) {
                        codec.queueInputBuffer(inIdx, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                        sawInputEOS = true
                    }
                }

                val outIdx = codec.dequeueOutputBuffer(bufferInfo, 5000)
                if (outIdx >= 0) {
                    val outBuf = codec.getOutputBuffer(outIdx)
                    if (outBuf != null && bufferInfo.size > 0) {
                        outBuf.order(ByteOrder.LITTLE_ENDIAN)
                        val shortBuf = outBuf.asShortBuffer()
                        var maxAmp = 0
                        var idx = 0
                        while (shortBuf.hasRemaining()) {
                            val s = abs(shortBuf.get().toInt())
                            if (s > maxAmp) maxAmp = s
                            idx++
                            if (idx > 1024) break
                        }
                        val bucket = ((bufferInfo.presentationTimeUs.toDouble() / max(1L, durationUs)) * sampleCount)
                            .toInt().coerceIn(0, sampleCount - 1)
                        val norm = (maxAmp / 32767f).coerceIn(0.08f, 1f)
                        peaks[bucket] = max(peaks[bucket], norm)
                        counts[bucket]++
                    }
                    codec.releaseOutputBuffer(outIdx, false)
                    decodedFrames++
                    if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        sawOutputEOS = true
                    }
                } else if (outIdx == MediaCodec.INFO_TRY_AGAIN_LATER && sawInputEOS) {
                    break
                }
            }

            // Fill any empty buckets smoothly using neighbors
            var lastVal = 0.35f
            for (i in 0 until sampleCount) {
                if (counts[i] == 0) {
                    peaks[i] = lastVal
                } else {
                    lastVal = peaks[i]
                }
            }
            peaks.map { it.coerceIn(0.12f, 1f) }
        } catch (_: Exception) {
            List(sampleCount) { 0.35f }
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }
    }
}
