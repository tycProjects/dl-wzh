package com.example.domain

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class ExtractedVideoMetadata(
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val bitrateBps: Long,
    val thumbnail: Bitmap?,
) {
    val durationSec: Long get() = (durationMs / 1000L).coerceAtLeast(1L)
    val resolutionLabel: String get() = if (width > 0 && height > 0) "${width}x${height}" else "1080x1920"
}

object VideoMetadataExtractor {
    suspend fun extract(context: Context, uri: Uri): ExtractedVideoMetadata = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 15_000L
            val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 1080
            val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 1920
            val bitrate = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toLongOrNull() ?: 0L
            val frame = retriever.getFrameAtTime(500_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            ExtractedVideoMetadata(
                durationMs = durationMs.coerceAtLeast(1_000L),
                width = width,
                height = height,
                bitrateBps = bitrate,
                thumbnail = frame,
            )
        } catch (_: Exception) {
            ExtractedVideoMetadata(
                durationMs = 15_000L,
                width = 1080,
                height = 1920,
                bitrateBps = 0L,
                thumbnail = null,
            )
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }
    }
}
