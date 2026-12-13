package com.hoangsub.app.media

import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Effect
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.Presentation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.hoangsub.core.model.Cue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Công cụ video chạy trên máy bằng Media3 Transformer:
 * cắt, đổi độ phân giải, tách âm thanh, burn phụ đề.
 */
@androidx.annotation.OptIn(UnstableApi::class)
class VideoEditor(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    data class Request(
        val input: Uri,
        val output: File,
        val startMs: Long = 0,
        val endMs: Long = 0,
        val height: Int? = null,
        val removeVideo: Boolean = false,
        val removeAudio: Boolean = false,
        val cues: List<Cue> = emptyList(),
        val fontSize: Int = 54,
        val color: String = "#FFFFFF",
        val position: String = "bottom",
    )

    suspend fun export(request: Request, onProgress: (Int) -> Unit = {}): File {
        request.output.parentFile?.mkdirs()
        if (request.output.exists()) request.output.delete()

        val builder = MediaItem.Builder().setUri(request.input)
        if (request.endMs > request.startMs && request.startMs >= 0) {
            builder.setClippingConfiguration(
                MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(request.startMs)
                    .setEndPositionMs(request.endMs)
                    .build(),
            )
        }
        val mediaItem = builder.build()

        val edited = EditedMediaItem.Builder(mediaItem)
            .setRemoveVideo(request.removeVideo)
            .setRemoveAudio(request.removeAudio)
            .build()

        val effects = mutableListOf<Effect>()
        if (request.height != null && request.height > 0) {
            effects += Presentation.createForHeight(request.height)
        }
        if (request.cues.isNotEmpty() && !request.removeVideo) {
            effects += OverlayEffect(
                listOf(
                    SubtitleOverlay(
                        cues = request.cues,
                        fontSizeAt1080 = request.fontSize,
                        colorHex = request.color,
                        position = request.position,
                    ),
                ),
            )
        }

        val transformer = Transformer.Builder(context)
            .setAudioMimeType(MimeTypes.AUDIO_AAC)
            .setVideoEffects(effects)
            .build()

        return suspendCancellableCoroutine { continuation ->
            val progressJob: Job = scope.launch {
                val holder = ProgressHolder()
                while (isActive) {
                    val state = try {
                        transformer.getProgress(holder)
                    } catch (e: Exception) {
                        Transformer.PROGRESS_STATE_NOT_STARTED
                    }
                    if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                        onProgress(holder.progress.coerceIn(0, 100))
                    }
                    delay(400)
                }
            }
            transformer.addListener(object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                    progressJob.cancel()
                    if (continuation.isActive) continuation.resume(request.output)
                }

                override fun onError(
                    composition: Composition,
                    exportResult: ExportResult,
                    exportException: ExportException,
                ) {
                    progressJob.cancel()
                    if (continuation.isActive) {
                        continuation.resumeWithException(
                            IllegalStateException(
                                exportException.message ?: "Không xuất được video trên máy.",
                                exportException,
                            ),
                        )
                    }
                }
            })
            continuation.invokeOnCancellation {
                progressJob.cancel()
                runCatching { transformer.cancel() }
                request.output.delete()
            }
            try {
                transformer.start(edited, request.output.absolutePath)
            } catch (e: Exception) {
                progressJob.cancel()
                if (continuation.isActive) continuation.resumeWithException(e)
            }
        }
    }
}
