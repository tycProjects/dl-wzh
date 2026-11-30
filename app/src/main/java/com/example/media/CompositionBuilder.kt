package com.example.media

import android.content.Context
import android.graphics.Matrix
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.SpeedChangingAudioProcessor
import androidx.media3.common.audio.SpeedProvider
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.FrameDropEffect
import androidx.media3.effect.MatrixTransformation
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.Presentation
import androidx.media3.effect.RgbMatrix
import androidx.media3.effect.ScaleAndRotateTransformation
import androidx.media3.effect.SpeedChangeEffect
import androidx.media3.effect.StaticOverlaySettings
import androidx.media3.effect.TextureOverlay
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import com.example.model.CanvasBackgroundMode
import com.example.model.ClipAnimation
import com.example.model.ColorFilterPreset
import com.example.model.VideoClip
import com.example.model.VideoEffectPreset
import com.example.model.VideoProject
import java.io.File
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

@OptIn(UnstableApi::class)
object CompositionBuilder {

    fun buildComposition(
        context: Context,
        project: VideoProject,
        forExport: Boolean = false,
        safeFallbackMode: Boolean = false
    ): Composition? {
        val validClips = project.clips.filter { File(it.activeRenderPath).exists() }
        if (validClips.isEmpty()) return null

        val shortEdge = if (forExport) project.exportResolution.shortEdgePx else 720
        val (targetW, targetH) = project.aspectRatio.scaledDimensions(shortEdge)

        val editedVideoItems = validClips.map { clip ->
            buildEditedVideoClip(
                clip = clip,
                project = project,
                targetW = targetW,
                targetH = targetH,
                forExport = forExport,
                safeFallbackMode = safeFallbackMode
            )
        }

        val sequences = mutableListOf<EditedMediaItemSequence>()
        val hasAnyVideoAudio = validClips.any { !it.isImage && !it.isMuted && hasAudioTrack(it.filePath) }
        val videoSeqBuilder = EditedMediaItemSequence.withAudioAndVideoFrom(editedVideoItems)
            .buildUpon()
        if (hasAnyVideoAudio || project.audioTracks.isEmpty()) {
            videoSeqBuilder.experimentalSetForceAudioTrack(true)
        }
        sequences += videoSeqBuilder.build()

        // CompositionPlayer only supports 1 video sequence + 1 audio sequence cleanly.
        val activeAudioTracks = project.audioTracks.filter {
            !it.isMuted && it.volume > 0.01f && File(it.filePath).exists() && hasAudioTrack(it.filePath)
        }
        if (activeAudioTracks.isNotEmpty()) {
            val totalVideoMs = validClips.sumOf { it.effectiveDurationMs }.coerceAtLeast(1000L)
            if (activeAudioTracks.size == 1 || !forExport) {
                // If >1 active track, pre-mix into single WAV so both Music + Voiceover play together safely!
                val singleOrMixed = if (activeAudioTracks.size == 1) {
                    val track = activeAudioTracks.first()
                    val clipConfig = MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(track.trimStartMs.coerceAtLeast(0L))
                        .setEndPositionMs(track.trimEndMs.coerceAtLeast(track.trimStartMs + 300L))
                        .build()
                    val mediaItem = MediaItem.Builder()
                        .setUri(Uri.fromFile(File(track.filePath)))
                        .setClippingConfiguration(clipConfig)
                        .build()
                    val audioProcessors = listOf<AudioProcessor>(
                        VolumeAudioProcessor(
                            volume = track.volume,
                            fadeInMs = track.fadeInMs,
                            fadeOutMs = track.fadeOutMs,
                            totalDurationMs = track.effectiveDurationMs
                        )
                    )
                    val editedAudio = EditedMediaItem.Builder(mediaItem)
                        .setRemoveVideo(true)
                        .setDurationUs(track.effectiveDurationMs * 1000L)
                        .setEffects(Effects(audioProcessors, emptyList()))
                        .build()
                    EditedMediaItemSequence.withAudioFrom(listOf(editedAudio))
                        .buildUpon()
                        .setIsLooping(track.loopToFill)
                        .build()
                } else {
                    val mixedWav = AudioMixerHelper.mixTracksToWav(context, activeAudioTracks, totalVideoMs)
                    val fallbackTrack = activeAudioTracks.first()
                    if (mixedWav != null && mixedWav.exists()) {
                        val mediaItem = MediaItem.Builder()
                            .setUri(Uri.fromFile(mixedWav))
                            .build()
                        val editedAudio = EditedMediaItem.Builder(mediaItem)
                            .setRemoveVideo(true)
                            .setDurationUs(totalVideoMs * 1000L)
                            .build()
                        EditedMediaItemSequence.withAudioFrom(listOf(editedAudio))
                            .buildUpon()
                            .setIsLooping(false)
                            .build()
                    } else {
                        val mediaItem = MediaItem.Builder()
                            .setUri(Uri.fromFile(File(fallbackTrack.filePath)))
                            .build()
                        val editedAudio = EditedMediaItem.Builder(mediaItem)
                            .setRemoveVideo(true)
                            .setDurationUs(fallbackTrack.effectiveDurationMs * 1000L)
                            .build()
                        EditedMediaItemSequence.withAudioFrom(listOf(editedAudio))
                            .buildUpon()
                            .setIsLooping(fallbackTrack.loopToFill)
                            .build()
                    }
                }
                sequences += singleOrMixed
            } else {
                // During Transformer export, if mixing succeeds use single crisp WAV, else multi-sequence
                val mixedWav = AudioMixerHelper.mixTracksToWav(context, activeAudioTracks, totalVideoMs)
                if (mixedWav != null && mixedWav.exists()) {
                    val editedAudio = EditedMediaItem.Builder(
                        MediaItem.Builder().setUri(Uri.fromFile(mixedWav)).build()
                    )
                        .setRemoveVideo(true)
                        .setDurationUs(totalVideoMs * 1000L)
                        .build()
                    sequences += EditedMediaItemSequence.withAudioFrom(listOf(editedAudio))
                } else {
                    activeAudioTracks.forEach { track ->
                        val clipConfig = MediaItem.ClippingConfiguration.Builder()
                            .setStartPositionMs(track.trimStartMs.coerceAtLeast(0L))
                            .setEndPositionMs(track.trimEndMs.coerceAtLeast(track.trimStartMs + 300L))
                            .build()
                        val mediaItem = MediaItem.Builder()
                            .setUri(Uri.fromFile(File(track.filePath)))
                            .setClippingConfiguration(clipConfig)
                            .build()
                        val audioProcessors = listOf<AudioProcessor>(
                            VolumeAudioProcessor(track.volume, track.fadeInMs, track.fadeOutMs, track.effectiveDurationMs)
                        )
                        val editedAudio = EditedMediaItem.Builder(mediaItem)
                            .setRemoveVideo(true)
                            .setDurationUs(track.effectiveDurationMs * 1000L)
                            .setEffects(Effects(audioProcessors, emptyList()))
                            .build()
                        sequences += EditedMediaItemSequence.withAudioFrom(listOf(editedAudio))
                            .buildUpon()
                            .setIsLooping(track.loopToFill)
                            .build()
                    }
                }
            }
        }

        val compositionVideoEffects = mutableListOf<Effect>()

        if (!safeFallbackMode) {
            val textureOverlays = mutableListOf<TextureOverlay>()
            project.overlays.forEach { item ->
                val bmp = runCatching { OverlayBitmapRenderer.renderOverlayBitmap(context, item) }.getOrNull()
                if (bmp != null && bmp.width > 0 && bmp.height > 0) {
                    textureOverlays += AnimatedBitmapOverlay(bmp, item, targetW)
                }
            }

            if (project.includeWatermark) {
                val wmBmp = OverlayBitmapRenderer.renderWatermarkBitmap(context)
                val wmSettings = StaticOverlaySettings.Builder()
                    .setBackgroundFrameAnchor(0.92f, -0.90f)
                    .setOverlayFrameAnchor(1f, -1f)
                    .setScale((targetW / 1080f).coerceAtLeast(0.55f), (targetW / 1080f).coerceAtLeast(0.55f))
                    .setAlphaScale(0.88f)
                    .build()
                textureOverlays += BitmapOverlay.createStaticBitmapOverlay(wmBmp, wmSettings)
            }

            if (textureOverlays.isNotEmpty()) {
                compositionVideoEffects += OverlayEffect(textureOverlays)
            }
        }

        // Enforce exact target output frame rate during export (24 / 30 / 60 FPS)
        if (forExport) {
            compositionVideoEffects += FrameDropEffect.createDefaultFrameDropEffect(
                project.exportFrameRate.fps.toFloat()
            )
        }

        return Composition.Builder(sequences)
            .setEffects(Effects(emptyList(), compositionVideoEffects))
            .build()
    }

    private fun buildEditedVideoClip(
        clip: VideoClip,
        project: VideoProject,
        targetW: Int,
        targetH: Int,
        forExport: Boolean,
        safeFallbackMode: Boolean
    ): EditedMediaItem {
        val targetFps = project.exportFrameRate.fps
        val mediaUri = Uri.fromFile(File(clip.activeRenderPath))
        val mediaBuilder = MediaItem.Builder().setUri(mediaUri)
        if (clip.isImage) {
            mediaBuilder.setImageDurationMs(clip.trimmedSourceDurationMs)
        } else {
            mediaBuilder.setClippingConfiguration(
                MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(clip.trimStartMs.coerceAtLeast(0L))
                    .setEndPositionMs(clip.trimEndMs.coerceAtLeast(clip.trimStartMs + 300L))
                    .build()
            )
        }

        val audioProcessors = mutableListOf<AudioProcessor>()
        val videoEffects = mutableListOf<Effect>()

        if (clip.rotationDegrees != 0f) {
            videoEffects += ScaleAndRotateTransformation.Builder()
                .setRotationDegrees(-clip.rotationDegrees)
                .build()
        }

        if (!clip.isImage && clip.speed != 1f) {
            val speedValue = clip.speed.coerceIn(0.25f, 4.0f)
            val speedProvider = object : SpeedProvider {
                override fun getSpeed(timeUs: Long): Float = speedValue
                override fun getNextSpeedChangeTimeUs(timeUs: Long): Long = Long.MAX_VALUE
            }
            videoEffects += SpeedChangeEffect(speedProvider)
            if (!clip.isMuted && hasAudioTrack(clip.filePath)) {
                audioProcessors += SpeedChangingAudioProcessor(speedProvider)
            }
        }

        if (!clip.isImage && !clip.isMuted && clip.volume != 1f && hasAudioTrack(clip.filePath)) {
            audioProcessors += VolumeAudioProcessor(clip.volume)
        }

        if (!safeFallbackMode) {
            buildAnimationMatrixEffect(clip.animation, clip.effectiveDurationMs)?.let {
                videoEffects += it
            }

            buildEffectMotionMatrix(clip.effect)?.let {
                videoEffects += it
            }

            val needsRgb = clip.animation == ClipAnimation.FADE_IN ||
                clip.animation == ClipAnimation.FADE_IN_OUT ||
                clip.filter != ColorFilterPreset.NORMAL ||
                clip.effect != VideoEffectPreset.NONE

            if (needsRgb) {
                videoEffects += buildColorEffectAndFadeRgbMatrix(
                    filter = clip.filter,
                    effect = clip.effect,
                    animation = clip.animation,
                    durationMs = clip.effectiveDurationMs
                )
            }

            val bgPrimary = when (project.canvasBgMode) {
                CanvasBackgroundMode.BLACK -> 0xFF000000L
                else -> project.canvasBgColorArgb
            }
            val bgSecondary = when (project.canvasBgMode) {
                CanvasBackgroundMode.GRADIENT -> project.canvasBgSecondaryArgb
                else -> bgPrimary
            }
            ProClipShaderEffect.fromClip(
                clip = clip,
                canvasBgColorArgb = bgPrimary,
                canvasBgSecondaryArgb = bgSecondary
            )?.let { shaderEffect ->
                videoEffects += shaderEffect
            }
        }

        videoEffects += Presentation.createForWidthAndHeight(
            targetW,
            targetH,
            Presentation.LAYOUT_SCALE_TO_FIT
        )

        val builder = EditedMediaItem.Builder(mediaBuilder.build())
            .setEffects(Effects(audioProcessors, videoEffects))

        if (clip.isImage) {
            builder.setFrameRate(if (forExport) targetFps else 30)
        } else {
            builder.setDurationUs(clip.trimmedSourceDurationMs * 1000L)
            if (clip.isMuted || !hasAudioTrack(clip.filePath)) {
                builder.setRemoveAudio(true)
            }
        }

        return builder.build()
    }

    private fun hasAudioTrack(filePath: String): Boolean {
        val extractor = MediaExtractor()
        return try {
            extractor.setDataSource(filePath)
            for (i in 0 until extractor.trackCount) {
                val mime = extractor.getTrackFormat(i).getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) return true
            }
            false
        } catch (_: Throwable) {
            false
        } finally {
            runCatching { extractor.release() }
        }
    }

    private fun buildAnimationMatrixEffect(
        animation: ClipAnimation,
        durationMs: Long
    ): MatrixTransformation? {
        if (
            animation == ClipAnimation.NONE ||
            animation == ClipAnimation.FADE_IN ||
            animation == ClipAnimation.FADE_IN_OUT
        ) {
            return null
        }
        val totalMs = durationMs.coerceAtLeast(400L).toFloat()

        return MatrixTransformation { presentationTimeUs ->
            val matrix = Matrix()
            val timeMs = presentationTimeUs / 1000f
            val introT = (timeMs / 650f).coerceIn(0f, 1f)
            val fullT = (timeMs / totalMs).coerceIn(0f, 1f)

            when (animation) {
                ClipAnimation.ZOOM_IN -> {
                    val s = 1f + 0.25f * fullT; matrix.postScale(s, s)
                }
                ClipAnimation.ZOOM_OUT -> {
                    val s = 1.28f - 0.28f * fullT; matrix.postScale(s, s)
                }
                ClipAnimation.KEN_BURNS -> {
                    val s = 1.06f + 0.16f * fullT
                    matrix.postScale(s, s)
                    matrix.postTranslate(-0.10f + 0.20f * fullT, 0.06f - 0.12f * fullT)
                }
                ClipAnimation.SLIDE_LEFT -> matrix.postTranslate(-2.0f * (1f - easeOutCubic(introT)), 0f)
                ClipAnimation.SLIDE_RIGHT -> matrix.postTranslate(2.0f * (1f - easeOutCubic(introT)), 0f)
                ClipAnimation.SLIDE_UP -> matrix.postTranslate(0f, -2.0f * (1f - easeOutCubic(introT)))
                ClipAnimation.SLIDE_DOWN -> matrix.postTranslate(0f, 2.0f * (1f - easeOutCubic(introT)))
                ClipAnimation.BOUNCE_IN -> {
                    val s = easeOutBack(introT).coerceAtLeast(0.15f); matrix.postScale(s, s)
                }
                ClipAnimation.SPIN_IN -> {
                    val eased = easeOutCubic(introT)
                    val s = 0.72f + 0.28f * eased
                    matrix.postScale(s, s)
                    matrix.postRotate(-24f * (1f - eased))
                }
                ClipAnimation.FLIP_3D -> {
                    val eased = easeOutCubic(introT)
                    val sx = cos((1f - eased) * (PI.toFloat() / 2f)).coerceAtLeast(0.06f)
                    matrix.postScale(sx, 0.85f + 0.15f * eased)
                }
                ClipAnimation.SHAKE_CAM -> {
                    val damp = (1f - introT).coerceAtLeast(0.25f)
                    matrix.postScale(1.06f, 1.06f)
                    matrix.postTranslate(0.04f * damp * sin(timeMs * 0.042f), 0.03f * damp * cos(timeMs * 0.055f))
                }
                ClipAnimation.PULSE -> {
                    val s = 1.04f + 0.05f * sin(timeMs * 0.005f * PI.toFloat())
                    matrix.postScale(s, s)
                }
                else -> Unit
            }
            matrix
        }
    }

    private fun buildEffectMotionMatrix(effect: VideoEffectPreset): MatrixTransformation? {
        return when (effect) {
            VideoEffectPreset.SHAKE -> MatrixTransformation { presentationTimeUs ->
                val ms = presentationTimeUs / 1000f
                Matrix().apply {
                    postScale(1.07f, 1.07f)
                    postTranslate(0.032f * sin(ms * 0.05f), 0.025f * cos(ms * 0.065f))
                }
            }
            VideoEffectPreset.ZOOM_BEAT -> MatrixTransformation { presentationTimeUs ->
                val ms = presentationTimeUs / 1000f
                val beat = abs(sin(ms * 0.0038f * PI.toFloat()))
                val s = 1.0f + 0.14f * beat * beat
                Matrix().apply { postScale(s, s) }
            }
            else -> null
        }
    }

    private fun buildColorEffectAndFadeRgbMatrix(
        filter: ColorFilterPreset,
        effect: VideoEffectPreset,
        animation: ClipAnimation,
        durationMs: Long
    ): RgbMatrix {
        val combinedStatic = multiplyRgbMatrices(staticVideoEffectMatrix(effect), colorFilterMatrix(filter))
        val totalMs = durationMs.coerceAtLeast(500L).toFloat()

        return RgbMatrix { presentationTimeUs, _ ->
            val timeMs = presentationTimeUs / 1000f
            var gainR = 1f; var gainG = 1f; var gainB = 1f

            when (effect) {
                VideoEffectPreset.PARTY_STROBE -> {
                    val wave = sin(timeMs * 0.008f * PI.toFloat())
                    val wave2 = cos(timeMs * 0.005f * PI.toFloat())
                    gainR = 1.08f + 0.20f * wave; gainG = 1.02f + 0.14f * wave2; gainB = 1.12f - 0.18f * wave
                }
                VideoEffectPreset.BLING_SPARK -> {
                    val pulse = (sin(timeMs * 0.006f * PI.toFloat()) * 0.5f + 0.5f)
                    val boost = 1f + 0.24f * pulse * pulse
                    gainR = boost; gainG = boost; gainB = boost * 0.96f
                }
                else -> Unit
            }

            val fadeFactor = when (animation) {
                ClipAnimation.FADE_IN -> (timeMs / 700f).coerceIn(0f, 1f)
                ClipAnimation.FADE_IN_OUT -> minOf((timeMs / 600f).coerceIn(0f, 1f), ((totalMs - timeMs) / 600f).coerceIn(0f, 1f))
                else -> 1f
            }

            if (fadeFactor >= 0.999f && gainR == 1f && gainG == 1f && gainB == 1f) {
                combinedStatic
            } else {
                FloatArray(16) { idx ->
                    val col = idx / 4
                    val row = idx % 4
                    when {
                        row == 3 && col == 3 -> 1f
                        row == 3 -> 0f
                        else -> {
                            val g = when (row) { 0 -> gainR; 1 -> gainG; else -> gainB }
                            combinedStatic[idx] * g * fadeFactor
                        }
                    }
                }
            }
        }
    }

    private fun colorFilterMatrix(filter: ColorFilterPreset): FloatArray = when (filter) {
        ColorFilterPreset.NORMAL -> identity4x4()
        ColorFilterPreset.CINEMA_WARM -> floatArrayOf(1.14f, 0.04f, 0f, 0f, 0.02f, 1.02f, 0f, 0f, 0f, 0f, 0.84f, 0f, 0.03f, 0.01f, -0.02f, 1f)
        ColorFilterPreset.COOL_TEAL -> floatArrayOf(0.86f, 0f, 0.06f, 0f, 0f, 1.08f, 0.04f, 0f, 0.03f, 0.08f, 1.20f, 0f, -0.02f, 0.02f, 0.05f, 1f)
        ColorFilterPreset.BW_NOIR -> floatArrayOf(0.33f, 0.33f, 0.33f, 0f, 0.59f, 0.59f, 0.59f, 0f, 0.11f, 0.11f, 0.11f, 0f, -0.03f, -0.03f, -0.03f, 1f)
        ColorFilterPreset.VIVID -> floatArrayOf(1.24f, -0.10f, -0.10f, 0f, -0.10f, 1.24f, -0.10f, 0f, -0.10f, -0.10f, 1.24f, 0f, 0f, 0f, 0f, 1f)
        ColorFilterPreset.VINTAGE -> floatArrayOf(0.96f, 0.15f, 0.08f, 0f, 0.12f, 0.88f, 0.06f, 0f, 0.04f, 0.08f, 0.72f, 0f, 0.04f, 0.02f, -0.01f, 1f)
        ColorFilterPreset.SOFT_DREAM -> floatArrayOf(0.95f, 0.06f, 0.06f, 0f, 0.05f, 0.94f, 0.08f, 0f, 0.06f, 0.06f, 1.05f, 0f, 0.06f, 0.05f, 0.07f, 1f)
        ColorFilterPreset.FIRE_GLOW -> floatArrayOf(1.26f, 0.06f, 0f, 0f, 0.02f, 0.96f, 0f, 0f, 0f, 0f, 0.72f, 0f, 0.05f, 0.01f, -0.04f, 1f)
    }

    private fun staticVideoEffectMatrix(effect: VideoEffectPreset): FloatArray = when (effect) {
        VideoEffectPreset.NONE, VideoEffectPreset.SHAKE, VideoEffectPreset.ZOOM_BEAT -> identity4x4()
        VideoEffectPreset.GLOW -> floatArrayOf(1.12f, 0.04f, 0.02f, 0f, 0.02f, 1.16f, 0.02f, 0f, 0.02f, 0.02f, 1.10f, 0f, 0.06f, 0.08f, 0.05f, 1f)
        VideoEffectPreset.NEON -> floatArrayOf(1.18f, -0.10f, 0.15f, 0f, -0.08f, 1.24f, 0.08f, 0f, 0.14f, 0.02f, 1.32f, 0f, 0.02f, 0.04f, 0.08f, 1f)
        VideoEffectPreset.FIRE -> floatArrayOf(1.30f, 0.08f, 0f, 0f, 0.04f, 0.96f, 0f, 0f, 0f, 0f, 0.68f, 0f, 0.07f, 0.01f, -0.05f, 1f)
        VideoEffectPreset.SMOKE -> floatArrayOf(0.78f, 0.10f, 0.10f, 0f, 0.10f, 0.80f, 0.10f, 0f, 0.10f, 0.10f, 0.86f, 0f, 0.10f, 0.10f, 0.12f, 1f)
        VideoEffectPreset.SOFT_FOCUS -> floatArrayOf(0.94f, 0.05f, 0.05f, 0f, 0.04f, 0.94f, 0.06f, 0f, 0.05f, 0.05f, 1.02f, 0f, 0.05f, 0.05f, 0.06f, 1f)
        VideoEffectPreset.FILM -> floatArrayOf(1.08f, 0.04f, 0f, 0f, 0.02f, 1.00f, 0.04f, 0f, -0.04f, 0.02f, 0.92f, 0f, -0.02f, -0.01f, 0.02f, 1f)
        VideoEffectPreset.DREAM -> floatArrayOf(1.06f, 0.04f, 0.12f, 0f, 0.04f, 0.96f, 0.10f, 0f, 0.10f, 0.06f, 1.18f, 0f, 0.05f, 0.03f, 0.07f, 1f)
        VideoEffectPreset.VINTAGE -> floatArrayOf(0.98f, 0.14f, 0.08f, 0f, 0.10f, 0.88f, 0.06f, 0f, 0.04f, 0.08f, 0.74f, 0f, 0.04f, 0.02f, -0.01f, 1f)
        VideoEffectPreset.HDR_BOOST -> floatArrayOf(1.28f, -0.08f, -0.08f, 0f, -0.08f, 1.28f, -0.08f, 0f, -0.08f, -0.08f, 1.28f, 0f, -0.03f, -0.03f, -0.03f, 1f)
        VideoEffectPreset.BW_NOIR -> floatArrayOf(0.30f, 0.30f, 0.30f, 0f, 0.59f, 0.59f, 0.59f, 0f, 0.11f, 0.11f, 0.11f, 0f, -0.04f, -0.04f, -0.04f, 1f)
        VideoEffectPreset.PARTY_STROBE -> floatArrayOf(1.15f, -0.05f, 0.10f, 0f, -0.05f, 1.10f, 0.05f, 0f, 0.10f, 0f, 1.20f, 0f, 0.02f, 0.01f, 0.04f, 1f)
        VideoEffectPreset.GOLDEN_HOUR -> floatArrayOf(1.20f, 0.08f, 0f, 0f, 0.05f, 1.06f, 0f, 0f, 0f, 0f, 0.76f, 0f, 0.05f, 0.02f, -0.03f, 1f)
        VideoEffectPreset.BLING_SPARK -> floatArrayOf(1.14f, 0.04f, 0.04f, 0f, 0.04f, 1.14f, 0.04f, 0f, 0.04f, 0.04f, 1.14f, 0f, 0.03f, 0.03f, 0.03f, 1f)
    }

    private fun identity4x4(): FloatArray = floatArrayOf(
        1f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 1f
    )

    private fun multiplyRgbMatrices(a: FloatArray, b: FloatArray): FloatArray {
        val out = FloatArray(16)
        for (col in 0 until 4) {
            for (row in 0 until 4) {
                var sum = 0f
                for (k in 0 until 4) sum += a[k * 4 + row] * b[col * 4 + k]
                out[col * 4 + row] = sum
            }
        }
        return out
    }

    private fun easeOutCubic(t: Float): Float {
        val inv = 1f - t
        return 1f - inv * inv * inv
    }

    private fun easeOutBack(t: Float): Float {
        val c1 = 1.70158f; val c3 = c1 + 1f; val tm1 = t - 1f
        return 1f + c3 * tm1 * tm1 * tm1 + c1 * tm1 * tm1
    }
}
