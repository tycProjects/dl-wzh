package com.example.engine

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.util.Log
import androidx.annotation.OptIn
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.SonicAudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.Contrast
import androidx.media3.effect.HslAdjustment
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.Presentation
import androidx.media3.effect.RgbAdjustment
import androidx.media3.effect.RgbFilter
import androidx.media3.effect.ScaleAndRotateTransformation
import androidx.media3.effect.SpeedChangeEffect
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.example.R
import com.example.model.EffectType
import com.example.model.ExportFps
import com.example.model.ExportResolution
import com.example.model.FilterPreset
import com.example.model.StickerOverlay
import com.example.model.TextFontOption
import com.example.model.TextOverlay
import com.example.model.TimelineDocument
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import kotlin.math.abs
import kotlin.math.roundToInt

private const val TAG = "VideoExportEngine"

sealed interface ExportState {
    data object Idle : ExportState
    data class Preparing(val message: String) : ExportState
    data class Exporting(val progressPercent: Int, val stage: String) : ExportState
    data class Completed(
        val filePath: String,
        val shareUri: Uri,
        val galleryUri: Uri?,
        val fileSizeBytes: Long,
        val durationMs: Long,
        val resolutionLabel: String,
        val fps: Int
    ) : ExportState
    data class Error(val message: String) : ExportState
}

@OptIn(UnstableApi::class)
class VideoExportEngine(
    private val context: Context,
    private val mediaProcessor: MediaProcessor
) {
    private val _exportState = MutableStateFlow<ExportState>(ExportState.Idle)
    val exportState: StateFlow<ExportState> = _exportState.asStateFlow()

    private val mainHandler = Handler(Looper.getMainLooper())
    private var activeTransformer: Transformer? = null
    private var progressRunnable: Runnable? = null

    fun reset() {
        cancelExport()
        _exportState.value = ExportState.Idle
    }

    fun cancelExport() {
        progressRunnable?.let { mainHandler.removeCallbacks(it) }
        progressRunnable = null
        mainHandler.post {
            runCatching { activeTransformer?.cancel() }
            activeTransformer = null
        }
    }

    fun startOfflineExport(
        scope: CoroutineScope,
        projectTitle: String,
        document: TimelineDocument,
        resolution: ExportResolution,
        fps: ExportFps,
        includeWatermark: Boolean,
        onCompleted: (ExportState.Completed) -> Unit
    ) {
        if (document.videoClips.isEmpty()) {
            _exportState.value = ExportState.Error("Add at least one video or photo clip before exporting.")
            return
        }

        scope.launch {
            _exportState.value = ExportState.Preparing("Preparing offline clips & layers...")
            try {
                val (outW, outH) = computeOutputDimensions(document.aspectRatio.ratio, resolution.shortEdge)
                val safeName = projectTitle.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "VeloCut_Edit" }
                val exportsDir = File(context.getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: context.filesDir, "VeloCut").apply {
                    mkdirs()
                }
                val outputFile = File(exportsDir, "${safeName}_${System.currentTimeMillis()}.mp4")

                val editedVideoItems = mutableListOf<EditedMediaItem>()
                var cursorMs = 0L

                for (clip in document.videoClips) {
                    val resolvedUri: Uri? = when {
                        clip.uri.isNotBlank() -> Uri.parse(clip.uri)
                        clip.drawableResName != null -> {
                            mediaProcessor.materializeDrawableToLocalFile(clip.drawableResName)?.let { Uri.fromFile(it) }
                        }
                        else -> null
                    }
                    if (resolvedUri == null) continue

                    val clipStartTimeline = cursorMs
                    val clipEndTimeline = cursorMs + clip.effectiveDurationMs
                    cursorMs = clipEndTimeline

                    val mediaItemBuilder = MediaItem.Builder().setUri(resolvedUri)
                    if (!clip.isImage && !clip.isFrozen) {
                        val trimStart = clip.trimStartMs.coerceAtLeast(0L)
                        val trimEnd = clip.trimEndMs.coerceAtLeast(trimStart + 300L)
                        mediaItemBuilder.setClippingConfiguration(
                            MediaItem.ClippingConfiguration.Builder()
                                .setStartPositionMs(trimStart)
                                .setEndPositionMs(trimEnd)
                                .build()
                        )
                    }

                    val videoEffects = mutableListOf<Effect>()
                    val audioProcessors = mutableListOf<AudioProcessor>()

                    // 1. Scale / Rotate / Flip transform
                    val scaleX = clip.scale * if (clip.flipHorizontal) -1f else 1f
                    val scaleY = clip.scale * if (clip.flipVertical) -1f else 1f
                    if (clip.rotationDegrees != 0f || scaleX != 1f || scaleY != 1f) {
                        videoEffects.add(
                            ScaleAndRotateTransformation.Builder()
                                .setRotationDegrees(-clip.rotationDegrees)
                                .setScale(scaleX, scaleY)
                                .build()
                        )
                    }

                    // 2. Color Grading & Filters
                    if (clip.colorGrading.filterPreset == FilterPreset.NOIR_BW) {
                        videoEffects.add(RgbFilter.createGrayscaleFilter())
                    } else {
                        val (r, g, b) = ColorGradingHelper.rgbScalesForExport(clip.colorGrading)
                        if (abs(r - 1f) > 0.02f || abs(g - 1f) > 0.02f || abs(b - 1f) > 0.02f) {
                            videoEffects.add(
                                RgbAdjustment.Builder()
                                    .setRedScale(r)
                                    .setGreenScale(g)
                                    .setBlueScale(b)
                                    .build()
                            )
                        }
                    }

                    if (abs(clip.colorGrading.contrast) > 0.03f) {
                        videoEffects.add(Contrast(clip.colorGrading.contrast.coerceIn(-0.9f, 0.9f)))
                    }
                    if (abs(clip.colorGrading.saturation) > 0.03f && clip.colorGrading.filterPreset != FilterPreset.NOIR_BW) {
                        videoEffects.add(
                            HslAdjustment.Builder()
                                .adjustSaturation((clip.colorGrading.saturation * 100f).coerceIn(-100f, 100f))
                                .build()
                        )
                    }

                    // 3. Speed Control (video + audio pitch-preserved SonicAudioProcessor)
                    if (!clip.isImage && !clip.isFrozen && abs(clip.speed - 1f) > 0.05f) {
                        val clampedSpeed = clip.speed.coerceIn(0.25f, 4f)
                        videoEffects.add(SpeedChangeEffect(clampedSpeed))
                        audioProcessors.add(SonicAudioProcessor().apply { setSpeed(clampedSpeed) })
                    }

                    // 4. Burn in Text, Subtitles, Stickers, Vignette, and optional Watermark via BitmapOverlay
                    val overlappingTexts = document.textOverlays.filter {
                        it.timelineStartMs < clipEndTimeline && (it.timelineStartMs + it.durationMs) > clipStartTimeline
                    }
                    val overlappingStickers = document.stickerOverlays.filter {
                        it.timelineStartMs < clipEndTimeline && (it.timelineStartMs + it.durationMs) > clipStartTimeline
                    }
                    if (overlappingTexts.isNotEmpty() || overlappingStickers.isNotEmpty() ||
                        clip.effectType == EffectType.VIGNETTE || includeWatermark
                    ) {
                        val overlayBmp = renderOverlayBitmap(
                            width = outW,
                            height = outH,
                            texts = overlappingTexts,
                            stickers = overlappingStickers,
                            vignetteIntensity = if (clip.effectType == EffectType.VIGNETTE) clip.effectIntensity else 0f,
                            watermarkText = if (includeWatermark) document.watermarkText else null
                        )
                        videoEffects.add(OverlayEffect(listOf(StaticBitmapOverlay(overlayBmp))))
                    }

                    // 5. Output frame presentation
                    videoEffects.add(
                        Presentation.createForWidthAndHeight(
                            outW,
                            outH,
                            Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP
                        )
                    )

                    val itemBuilder = EditedMediaItem.Builder(mediaItemBuilder.build())
                        .setEffects(Effects(audioProcessors, videoEffects))
                        .setRemoveAudio(clip.isMuted || clip.isImage || clip.isFrozen)

                    if (clip.isImage || clip.isFrozen) {
                        itemBuilder
                            .setDurationUs(clip.effectiveDurationMs * 1000L)
                            .setFrameRate(fps.value)
                    }
                    editedVideoItems.add(itemBuilder.build())
                }

                if (editedVideoItems.isEmpty()) {
                    _exportState.value = ExportState.Error("No playable media sources found in project.")
                    return@launch
                }

                val sequences = mutableListOf<EditedMediaItemSequence>()
                sequences.add(EditedMediaItemSequence.Builder(editedVideoItems).build())

                // Optional extra audio tracks (music + recorded voiceovers)
                val audioItems = document.audioClips.mapNotNull { audio ->
                    if (audio.uri.isBlank()) return@mapNotNull null
                    val trimStart = audio.trimStartMs.coerceAtLeast(0L)
                    val trimEnd = audio.trimEndMs.coerceAtLeast(trimStart + 300L)
                    val item = MediaItem.Builder()
                        .setUri(Uri.parse(audio.uri))
                        .setClippingConfiguration(
                            MediaItem.ClippingConfiguration.Builder()
                                .setStartPositionMs(trimStart)
                                .setEndPositionMs(trimEnd)
                                .build()
                        )
                        .build()
                    EditedMediaItem.Builder(item).setRemoveVideo(true).build()
                }
                if (audioItems.isNotEmpty()) {
                    sequences.add(
                        EditedMediaItemSequence.Builder(audioItems)
                            .setIsLooping(false)
                            .build()
                    )
                }

                val composition = Composition.Builder(sequences).build()

                withContext(Dispatchers.Main) {
                    _exportState.value = ExportState.Exporting(2, "Encoding H.264 MP4 (${outW}×${outH} @ ${fps.value}fps)")
                    val listener = object : Transformer.Listener {
                        override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                            progressRunnable?.let { mainHandler.removeCallbacks(it) }
                            progressRunnable = null
                            activeTransformer = null
                            scope.launch(Dispatchers.IO) {
                                val galleryUri = saveMp4ToGallery(outputFile, outputFile.name)
                                val shareUri = FileProvider.getUriForFile(
                                    context,
                                    "${context.packageName}.fileprovider",
                                    outputFile
                                )
                                val done = ExportState.Completed(
                                    filePath = outputFile.absolutePath,
                                    shareUri = shareUri,
                                    galleryUri = galleryUri,
                                    fileSizeBytes = outputFile.length(),
                                    durationMs = exportResult.durationMs.takeIf { it > 0L } ?: document.totalDurationMs,
                                    resolutionLabel = "${outW}×${outH}",
                                    fps = fps.value
                                )
                                _exportState.value = done
                                withContext(Dispatchers.Main) {
                                    onCompleted(done)
                                }
                            }
                        }

                        override fun onError(
                            composition: Composition,
                            exportResult: ExportResult,
                            exportException: ExportException
                        ) {
                            progressRunnable?.let { mainHandler.removeCallbacks(it) }
                            progressRunnable = null
                            activeTransformer = null
                            Log.e(TAG, "Media3 Transformer export failed", exportException)
                            _exportState.value = ExportState.Error(
                                exportException.localizedMessage ?: "Export failed during hardware encoding."
                            )
                        }
                    }

                    val transformer = Transformer.Builder(context)
                        .setVideoMimeType(MimeTypes.VIDEO_H264)
                        .setAudioMimeType(MimeTypes.AUDIO_AAC)
                        .addListener(listener)
                        .build()

                    activeTransformer = transformer
                    transformer.start(composition, outputFile.absolutePath)

                    val holder = ProgressHolder()
                    val poller = object : Runnable {
                        override fun run() {
                            val t = activeTransformer ?: return
                            val state = t.getProgress(holder)
                            if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                                val pct = holder.progress.coerceIn(2, 99)
                                _exportState.value = ExportState.Exporting(
                                    progressPercent = pct,
                                    stage = "Encoding H.264 MP4 • $pct%"
                                )
                            }
                            if (state != Transformer.PROGRESS_STATE_NOT_STARTED) {
                                mainHandler.postDelayed(this, 250L)
                            }
                        }
                    }
                    progressRunnable = poller
                    mainHandler.postDelayed(poller, 250L)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Export setup failed", e)
                _exportState.value = ExportState.Error(e.localizedMessage ?: "Export setup failed.")
            }
        }
    }

    private fun computeOutputDimensions(aspectRatio: Float, shortEdge: Int): Pair<Int, Int> {
        val rawW: Int
        val rawH: Int
        if (aspectRatio >= 1f) {
            rawH = shortEdge
            rawW = (shortEdge * aspectRatio).roundToInt()
        } else {
            rawW = shortEdge
            rawH = (shortEdge / aspectRatio).roundToInt()
        }
        // Encoders require dimensions divisible by 16 for wide compatibility
        val evenW = ((rawW + 8) / 16) * 16
        val evenH = ((rawH + 8) / 16) * 16
        return evenW.coerceIn(480, 3840) to evenH.coerceIn(480, 3840)
    }

    private fun renderOverlayBitmap(
        width: Int,
        height: Int,
        texts: List<TextOverlay>,
        stickers: List<StickerOverlay>,
        vignetteIntensity: Float,
        watermarkText: String?
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Vignette radial darkening
        if (vignetteIntensity > 0.02f) {
            val vignettePaint = Paint(Paint.ANTI_ALIAS_FLAG)
            val alpha = (vignetteIntensity * 210).roundToInt().coerceIn(0, 230)
            vignettePaint.shader = RadialGradient(
                width / 2f,
                height / 2f,
                maxOf(width, height) * 0.72f,
                intArrayOf(Color.TRANSPARENT, Color.TRANSPARENT, Color.argb(alpha, 0, 0, 0)),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), vignettePaint)
        }

        val scaleFactor = width / 420f

        // Render text & subtitle layers
        for (layer in texts) {
            val typeface = resolveTypeface(layer.font)
            val textSizePx = layer.fontSizeSp * scaleFactor * layer.scale
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = layer.colorArgb.toInt()
                textSize = textSizePx
                textAlign = Paint.Align.CENTER
                this.typeface = typeface
            }
            val cx = layer.posX * width
            val cy = layer.posY * height
            val textWidth = paint.measureText(layer.text)
            val fm = paint.fontMetrics
            val padX = 20f * scaleFactor
            val padY = 10f * scaleFactor

            canvas.save()
            canvas.rotate(layer.rotation, cx, cy)
            val bgAlpha = Color.alpha(layer.backgroundColorArgb.toInt())
            if (bgAlpha > 0) {
                val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = layer.backgroundColorArgb.toInt()
                }
                val rect = RectF(
                    cx - textWidth / 2f - padX,
                    cy + fm.ascent - padY,
                    cx + textWidth / 2f + padX,
                    cy + fm.descent + padY
                )
                canvas.drawRoundRect(rect, 14f * scaleFactor, 14f * scaleFactor, bgPaint)
            }
            if (layer.hasStroke) {
                val strokePaint = Paint(paint).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 3f * scaleFactor
                    color = Color.argb(200, 10, 13, 18)
                }
                canvas.drawText(layer.text, cx, cy, strokePaint)
            }
            canvas.drawText(layer.text, cx, cy, paint)
            canvas.restore()
        }

        // Render stickers / emojis
        for (sticker in stickers) {
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = 48f * scaleFactor * sticker.scale
                textAlign = Paint.Align.CENTER
            }
            val cx = sticker.posX * width
            val cy = sticker.posY * height
            canvas.save()
            canvas.rotate(sticker.rotation, cx, cy)
            canvas.drawText(sticker.symbol, cx, cy, paint)
            canvas.restore()
        }

        // Optional watermark
        if (!watermarkText.isNullOrBlank()) {
            val wmPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(175, 255, 255, 255)
                textSize = 16f * scaleFactor
                textAlign = Paint.Align.RIGHT
                typeface = resolveTypeface(TextFontOption.SPACE_GROTESK)
            }
            canvas.drawText(watermarkText, width - 24f * scaleFactor, 36f * scaleFactor, wmPaint)
        }

        return bitmap
    }

    private fun resolveTypeface(font: TextFontOption): Typeface {
        val resId = when (font) {
            TextFontOption.SPACE_GROTESK -> R.font.space_grotesk
            TextFontOption.BEBAS_NEUE -> R.font.bebas_neue
            TextFontOption.PLAYFAIR -> R.font.playfair_display
            TextFontOption.PACIFICO -> R.font.pacifico
            TextFontOption.JETBRAINS_MONO -> R.font.jetbrains_mono
            TextFontOption.JAKARTA -> R.font.plus_jakarta_sans
        }
        return runCatching { ResourcesCompat.getFont(context, resId) }.getOrNull() ?: Typeface.DEFAULT_BOLD
    }

    private fun saveMp4ToGallery(sourceFile: File, displayName: String): Uri? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        return try {
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, displayName)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/VeloCut")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val itemUri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return null
            resolver.openOutputStream(itemUri)?.use { out ->
                FileInputStream(sourceFile).use { input ->
                    input.copyTo(out, bufferSize = 64 * 1024)
                }
            }
            values.clear()
            values.put(MediaStore.Video.Media.IS_PENDING, 0)
            resolver.update(itemUri, values, null, null)
            itemUri
        } catch (e: Exception) {
            Log.e(TAG, "Could not mirror MP4 to MediaStore Gallery", e)
            null
        }
    }

    private class StaticBitmapOverlay(private val bitmap: Bitmap) : BitmapOverlay() {
        override fun getBitmap(presentationTimeUs: Long): Bitmap = bitmap
    }
}
