package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.util.Log
import com.example.model.AudioClip
import com.example.model.VideoClip
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.abs
import kotlin.math.sin

private const val TAG = "MediaProcessor"

class MediaProcessor(private val context: Context) {

    private var activeRecorder: MediaRecorder? = null
    private var activeRecordingFile: File? = null
    private var recordingStartTimeMs: Long = 0L

    private val thumbDir: File
        get() = File(context.cacheDir, "thumbnails").apply { mkdirs() }

    private val mediaDir: File
        get() = File(context.filesDir, "studio_media").apply { mkdirs() }

    suspend fun importVisualMedia(uri: Uri): VideoClip = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val mime = resolver.getType(uri).orEmpty()
        val displayName = queryDisplayName(uri) ?: "Clip_${System.currentTimeMillis() % 10000}"

        // Take persistable URI permission when granted by SAF/Picker, or copy locally so offline edits never break
        try {
            resolver.takePersistableUriPermission(
                uri,
                android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        } catch (_: Exception) {
            // Photo Picker URIs may be temporary; copy into app private offline media folder
        }

        val isImage = mime.startsWith("image/")
        val localFile = copyUriToLocalMedia(uri, if (isImage) "jpg" else "mp4")
        val finalUri = if (localFile != null) Uri.fromFile(localFile).toString() else uri.toString()

        if (isImage) {
            val thumbPath = createImageThumb(localFile ?: uri)
            VideoClip(
                uri = finalUri,
                displayName = displayName,
                isImage = true,
                sourceDurationMs = 4000L,
                trimStartMs = 0L,
                trimEndMs = 4000L,
                thumbnailPaths = listOfNotNull(thumbPath)
            )
        } else {
            val retriever = MediaMetadataRetriever()
            var durationMs = 5000L
            val thumbs = mutableListOf<String>()
            try {
                if (localFile != null) {
                    retriever.setDataSource(localFile.absolutePath)
                } else {
                    retriever.setDataSource(context, uri)
                }
                durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull()?.coerceAtLeast(500L) ?: 5000L

                val sampleCount = 5
                for (i in 0 until sampleCount) {
                    val timeUs = ((durationMs * 1000L) * i / sampleCount).coerceAtLeast(0L)
                    val frame = retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    if (frame != null) {
                        val scaled = Bitmap.createScaledBitmap(frame, 160, 90, true)
                        val outFile = File(thumbDir, "th_${UUID.randomUUID()}.jpg")
                        FileOutputStream(outFile).use { fos ->
                            scaled.compress(Bitmap.CompressFormat.JPEG, 76, fos)
                        }
                        if (scaled != frame) scaled.recycle()
                        frame.recycle()
                        thumbs.add(outFile.absolutePath)
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to extract video metadata", e)
            } finally {
                runCatching { retriever.release() }
            }

            VideoClip(
                uri = finalUri,
                displayName = displayName,
                isImage = false,
                sourceDurationMs = durationMs,
                trimStartMs = 0L,
                trimEndMs = durationMs,
                thumbnailPaths = thumbs
            )
        }
    }

    suspend fun importAudioMedia(uri: Uri, timelineStartMs: Long): AudioClip = withContext(Dispatchers.IO) {
        val displayName = queryDisplayName(uri) ?: "Audio_${System.currentTimeMillis() % 10000}"
        val localFile = copyUriToLocalMedia(uri, "m4a")
        val finalUri = if (localFile != null) Uri.fromFile(localFile).toString() else uri.toString()

        var durationMs = 15000L
        val retriever = MediaMetadataRetriever()
        try {
            if (localFile != null) {
                retriever.setDataSource(localFile.absolutePath)
            } else {
                retriever.setDataSource(context, uri)
            }
            durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()?.coerceAtLeast(500L) ?: 15000L
        } catch (e: Exception) {
            Log.e(TAG, "Audio metadata extraction failed", e)
        } finally {
            runCatching { retriever.release() }
        }

        val peaks = extractWaveformPeaks(localFile, 48)
        AudioClip(
            uri = finalUri,
            displayName = displayName,
            sourceDurationMs = durationMs,
            trimStartMs = 0L,
            trimEndMs = durationMs,
            timelineStartMs = timelineStartMs,
            waveformPeaks = peaks
        )
    }

    suspend fun materializeDrawableToLocalFile(drawableResName: String): File? = withContext(Dispatchers.IO) {
        val resId = context.resources.getIdentifier(drawableResName, "drawable", context.packageName)
        if (resId == 0) return@withContext null
        val outFile = File(mediaDir, "tpl_$drawableResName.jpg")
        if (outFile.exists() && outFile.length() > 0L) return@withContext outFile
        try {
            val bmp = BitmapFactory.decodeResource(context.resources, resId) ?: return@withContext null
            FileOutputStream(outFile).use { fos ->
                bmp.compress(Bitmap.CompressFormat.JPEG, 92, fos)
            }
            bmp.recycle()
            outFile
        } catch (e: Exception) {
            Log.e(TAG, "Failed to materialize drawable $drawableResName", e)
            null
        }
    }

    suspend fun saveBitmapToLocalMedia(bitmap: Bitmap, prefix: String = "ai_img"): File =
        withContext(Dispatchers.IO) {
            val outFile = File(mediaDir, "${prefix}_${UUID.randomUUID()}.png")
            FileOutputStream(outFile).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
            }
            outFile
        }

    suspend fun saveAudioBytesToLocalMedia(bytes: ByteArray, extension: String = "wav", prefix: String = "ai_tts"): File =
        withContext(Dispatchers.IO) {
            val outFile = File(mediaDir, "${prefix}_${UUID.randomUUID()}.$extension")
            outFile.writeBytes(bytes)
            outFile
        }

    fun startVoiceoverRecording(): Result<File> {
        return try {
            stopVoiceoverRecording()
            val outFile = File(mediaDir, "vo_${System.currentTimeMillis()}.m4a")
            val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            recorder.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(128_000)
                setAudioSamplingRate(44_100)
                setOutputFile(outFile.absolutePath)
                prepare()
                start()
            }
            activeRecorder = recorder
            activeRecordingFile = outFile
            recordingStartTimeMs = System.currentTimeMillis()
            Result.success(outFile)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start voiceover recording", e)
            Result.failure(e)
        }
    }

    fun stopVoiceoverRecording(): Pair<File, Long>? {
        val recorder = activeRecorder ?: return null
        val file = activeRecordingFile
        val elapsed = (System.currentTimeMillis() - recordingStartTimeMs).coerceAtLeast(500L)
        return try {
            recorder.stop()
            recorder.release()
            activeRecorder = null
            activeRecordingFile = null
            if (file != null && file.exists() && file.length() > 0L) {
                file to elapsed
            } else null
        } catch (e: Exception) {
            Log.e(TAG, "Error stopping voiceover recording", e)
            runCatching { recorder.release() }
            activeRecorder = null
            activeRecordingFile = null
            null
        }
    }

    fun getCurrentMicAmplitude(): Float {
        return try {
            val amp = activeRecorder?.maxAmplitude ?: 0
            (amp / 32767f).coerceIn(0.05f, 1f)
        } catch (_: Exception) {
            0.1f
        }
    }

    fun getCacheSizeBytes(): Long {
        return thumbDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    fun clearThumbnailCache() {
        thumbDir.listFiles()?.forEach { it.delete() }
    }

    fun extractWaveformPeaks(file: File?, barCount: Int): List<Float> {
        if (file == null || !file.exists() || file.length() < 64L) {
            return List(barCount) { idx ->
                (0.25f + 0.65f * abs(sin(idx * 0.45))).toFloat().coerceIn(0.15f, 1f)
            }
        }
        return try {
            val bytes = file.readBytes()
            val step = (bytes.size / barCount).coerceAtLeast(1)
            List(barCount) { i ->
                val start = (i * step).coerceAtMost(bytes.lastIndex)
                val end = ((i + 1) * step).coerceAtMost(bytes.size)
                var sum = 0L
                val stride = ((end - start) / 32).coerceAtLeast(1)
                var count = 0
                var pos = start
                while (pos < end) {
                    sum += abs(bytes[pos].toInt())
                    count++
                    pos += stride
                }
                val avg = if (count > 0) sum.toFloat() / (count * 128f) else 0.3f
                avg.coerceIn(0.15f, 1f)
            }
        } catch (_: Exception) {
            List(barCount) { 0.4f }
        }
    }

    private fun copyUriToLocalMedia(uri: Uri, defaultExt: String): File? {
        if (uri.scheme == "file" && uri.path != null) {
            val existing = File(uri.path!!)
            if (existing.exists()) return existing
        }
        return try {
            val outFile = File(mediaDir, "media_${UUID.randomUUID()}.$defaultExt")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(outFile).use { output ->
                    input.copyTo(output, bufferSize = 64 * 1024)
                }
            } ?: return null
            outFile
        } catch (e: Exception) {
            Log.e(TAG, "Failed to copy media locally for offline editing", e)
            null
        }
    }

    private fun createImageThumb(source: Any): String? {
        return try {
            val bmp = when (source) {
                is File -> BitmapFactory.decodeFile(source.absolutePath)
                is Uri -> context.contentResolver.openInputStream(source)?.use { BitmapFactory.decodeStream(it) }
                else -> null
            } ?: return null
            val scaled = Bitmap.createScaledBitmap(bmp, 160, 90, true)
            val outFile = File(thumbDir, "imgth_${UUID.randomUUID()}.jpg")
            FileOutputStream(outFile).use { scaled.compress(Bitmap.CompressFormat.JPEG, 78, it) }
            if (scaled != bmp) scaled.recycle()
            bmp.recycle()
            outFile.absolutePath
        } catch (_: Exception) {
            null
        }
    }

    private fun queryDisplayName(uri: Uri): String? {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        } catch (_: Exception) {
            null
        }
    }
}
