package com.example

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.AudioProcessor.StreamMetadata
import androidx.media3.common.util.UnstableApi
import com.example.media.VolumeAudioProcessor
import com.example.model.AspectRatioPreset
import com.example.model.AudioTrackItem
import com.example.model.BuiltInTemplates
import com.example.model.ClipAnimation
import com.example.model.ColorFilterPreset
import com.example.model.ExportBitrate
import com.example.model.ExportFrameRate
import com.example.model.ExportResolution
import com.example.model.OverlayAnimation
import com.example.model.OverlayItem
import com.example.model.OverlayType
import com.example.model.PipShape
import com.example.model.StickerKind
import com.example.model.VideoClip
import com.example.model.VideoEffectPreset
import com.example.model.VideoProject
import com.example.ui.formatFileSize
import com.example.ui.formatTimecode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class ExampleUnitTest {

    @Test
    fun videoProjectDurationReflectsTrimAndSpeed() {
        val clip1 = VideoClip(
            filePath = "/tmp/v1.mp4",
            displayName = "v1.mp4",
            sourceDurationMs = 10_000L,
            trimStartMs = 2_000L,
            trimEndMs = 8_000L,
            speed = 2.0f,
            animation = ClipAnimation.ZOOM_IN,
            effect = VideoEffectPreset.NEON,
            filter = ColorFilterPreset.CINEMA_WARM
        )
        val clip2 = VideoClip(
            filePath = "/tmp/p1.jpg",
            displayName = "p1.jpg",
            isImage = true,
            sourceDurationMs = 4_000L,
            trimStartMs = 0L,
            trimEndMs = 4_000L
        )
        val project = VideoProject(
            title = "স্টুডিও প্রজেক্ট",
            aspectRatio = AspectRatioPreset.RATIO_9_16,
            exportBitrate = ExportBitrate.HIGH,
            clips = listOf(clip1, clip2),
            audioTracks = listOf(
                AudioTrackItem(
                    filePath = "/tmp/a1.mp3",
                    displayName = "a1.mp3",
                    sourceDurationMs = 20_000L,
                    trimStartMs = 1_000L,
                    trimEndMs = 9_000L
                )
            ),
            overlays = listOf(
                OverlayItem(
                    type = OverlayType.STICKER,
                    stickerKind = StickerKind.CROWN_KING,
                    animation = OverlayAnimation.POP_BOUNCE
                ),
                OverlayItem(
                    type = OverlayType.IMAGE,
                    imagePath = "/tmp/pip.png",
                    pipShape = PipShape.HEART
                )
            )
        )

        assertEquals(3000L, clip1.effectiveDurationMs)
        assertEquals(7000L, project.totalDurationMs)
        assertEquals(8000L, project.audioTracks.first().effectiveDurationMs)
    }

    @Test
    fun formatUtilsFormatsTimecodesAndSizes() {
        assertEquals("00:00.0", formatTimecode(0L))
        assertEquals("01:05.4", formatTimecode(65_420L))
        assertEquals("512 KB", formatFileSize(512 * 1024L))
        assertEquals("2.5 MB", formatFileSize((2.5 * 1024 * 1024).toLong()))
    }

    @OptIn(UnstableApi::class)
    @Test
    fun volumeAudioProcessorScalesPcm16AndFloat() {
        val processor = VolumeAudioProcessor(0.5f)
        processor.configure(AudioFormat(44100, 1, C.ENCODING_PCM_16BIT))
        processor.flush(StreamMetadata.DEFAULT)

        val input16 = ByteBuffer.allocateDirect(4).order(ByteOrder.LITTLE_ENDIAN).apply {
            putShort(12000)
            putShort(-18000)
            flip()
        }
        processor.queueInput(input16)
        val out16 = processor.output
        assertEquals(6000.toShort(), out16.short)
        assertEquals((-9000).toShort(), out16.short)

        val floatProcessor = VolumeAudioProcessor(1.5f)
        floatProcessor.configure(AudioFormat(48000, 1, C.ENCODING_PCM_FLOAT))
        floatProcessor.flush(StreamMetadata.DEFAULT)

        val inputFloat = ByteBuffer.allocateDirect(8).order(ByteOrder.LITTLE_ENDIAN).apply {
            putFloat(0.4f)
            putFloat(0.9f)
            flip()
        }
        floatProcessor.queueInput(inputFloat)
        val outFloat = floatProcessor.output
        assertEquals(0.6f, outFloat.float, 0.001f)
        assertEquals(1.0f, outFloat.float, 0.001f)
        assertTrue(AspectRatioPreset.RATIO_9_16.aspectFloat < 1f)
    }

    @Test
    fun studioCatalogAndExportLimitsMatchRequirements() {
        val (w720, h720) = AspectRatioPreset.RATIO_9_16.scaledDimensions(ExportResolution.HD_720P.shortEdgePx)
        assertEquals(720, w720)
        assertEquals(1280, h720)

        val (w2k, h2k) = AspectRatioPreset.RATIO_16_9.scaledDimensions(ExportResolution.QHD_2K.shortEdgePx)
        assertEquals(2560, w2k)
        assertEquals(1440, h2k)

        // Resolution capped at 2K and FPS capped at 60
        assertEquals(1440, ExportResolution.entries.maxOf { it.shortEdgePx })
        assertEquals(60, ExportFrameRate.entries.maxOf { it.fps })

        // Abundant stickers (26), effects (16), clip animations (15), overlay animations (8), PIP shapes (5)
        assertEquals(26, StickerKind.entries.size)
        assertEquals(16, VideoEffectPreset.entries.size)
        assertEquals(15, ClipAnimation.entries.size)
        assertEquals(8, OverlayAnimation.entries.size)
        assertEquals(5, PipShape.entries.size)
        assertTrue(BuiltInTemplates.all.size >= 4)
    }
}
