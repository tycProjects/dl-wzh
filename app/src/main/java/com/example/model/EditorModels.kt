package com.example.model

import java.util.UUID

enum class AspectRatioOption(val label: String, val ratio: Float, val width: Int, val height: Int) {
    PORTRAIT_9_16("9:16", 9f / 16f, 1080, 1920),
    LANDSCAPE_16_9("16:9", 16f / 9f, 1920, 1080),
    SQUARE_1_1("1:1", 1f, 1080, 1080),
    SOCIAL_4_5("4:5", 4f / 5f, 1080, 1350),
    CLASSIC_4_3("4:3", 4f / 3f, 1440, 1080)
}

enum class ExportResolution(val label: String, val shortEdge: Int, val bitrateMbps: Int) {
    HD_720P("720p HD", 720, 6),
    FHD_1080P("1080p Full HD", 1080, 12),
    UHD_4K("4K Ultra HD", 2160, 28)
}

enum class ExportFps(val value: Int, val label: String) {
    FPS_24(24, "24 fps"),
    FPS_30(30, "30 fps"),
    FPS_60(60, "60 fps")
}

enum class FilterPreset(val label: String) {
    NONE("Original"),
    TEAL_ORANGE("Cinematic"),
    VINTAGE("Vintage 90s"),
    NOIR_BW("Noir B&W"),
    WARM_GOLDEN("Golden Hour"),
    CYBER_NEON("Cyber Neon"),
    PORTRAIT("Portrait Glow"),
    FADE_FILM("Matte Film")
}

enum class EffectType(val label: String) {
    NONE("None"),
    VIGNETTE("Vignette"),
    BLUR("Dream Blur"),
    GLITCH("RGB Glitch"),
    GRAIN("Film Grain"),
    LIGHT_LEAK("Light Leak"),
    CHROMATIC("Prism Edge")
}

enum class TransitionType(val label: String) {
    CUT("Cut"),
    DISSOLVE("Dissolve"),
    DIP_BLACK("Dip Black"),
    SLIDE_LEFT("Slide"),
    ZOOM_IN("Zoom Pop"),
    WIPE("Wipe"),
    GLITCH_CUT("Flash Cut")
}

enum class MaskType(val label: String) {
    NONE("None"),
    CIRCLE("Circle"),
    RECTANGLE("Frame"),
    LINEAR_SPLIT("Split"),
    MIRROR("Mirror")
}

enum class TextFontOption(val label: String) {
    SPACE_GROTESK("Studio Sans"),
    BEBAS_NEUE("Cinema Bold"),
    PLAYFAIR("Editorial Serif"),
    PACIFICO("Vlog Script"),
    JETBRAINS_MONO("Timecode Mono"),
    JAKARTA("Modern Clean")
}

enum class TextAnimationType(val label: String) {
    NONE("Static"),
    FADE("Fade In"),
    POP("Pop Scale"),
    SLIDE_UP("Slide Up"),
    TYPEWRITER("Typewriter"),
    BOUNCE("Bounce")
}

enum class AudioEqPreset(val label: String) {
    FLAT("Flat"),
    VOICE_BOOST("Voice Clear"),
    BASS_PUNCH("Bass Punch"),
    CINEMA_WIDE("Cinema"),
    PODCAST("Podcast")
}

data class ColorGrading(
    val filterPreset: FilterPreset = FilterPreset.NONE,
    val filterIntensity: Float = 0.85f,
    val brightness: Float = 0f,      // -1f..1f
    val contrast: Float = 0f,        // -1f..1f
    val saturation: Float = 0f,      // -1f..1f
    val temperature: Float = 0f,     // -1f..1f
    val tint: Float = 0f             // -1f..1f
)

data class ChromaKeyConfig(
    val enabled: Boolean = false,
    val keyColorArgb: Long = 0xFF00C853L,
    val sensitivity: Float = 0.4f,
    val smoothness: Float = 0.2f
)

data class KeyframePoint(
    val id: String = UUID.randomUUID().toString(),
    val timeOffsetMs: Long = 0L,
    val posX: Float = 0f,
    val posY: Float = 0f,
    val scale: Float = 1f,
    val rotation: Float = 0f,
    val opacity: Float = 1f
)

data class VideoClip(
    val id: String = UUID.randomUUID().toString(),
    val uri: String,
    val displayName: String,
    val isImage: Boolean = false,
    val drawableResName: String? = null,
    val sourceDurationMs: Long = 5000L,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = 5000L,
    val speed: Float = 1f,
    val isReversed: Boolean = false,
    val isFrozen: Boolean = false,
    val volume: Float = 1f,
    val isMuted: Boolean = false,
    val rotationDegrees: Float = 0f,
    val flipHorizontal: Boolean = false,
    val flipVertical: Boolean = false,
    val scale: Float = 1f,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val opacity: Float = 1f,
    val colorGrading: ColorGrading = ColorGrading(),
    val effectType: EffectType = EffectType.NONE,
    val effectIntensity: Float = 0.6f,
    val transitionIn: TransitionType = TransitionType.CUT,
    val transitionDurationMs: Long = 500L,
    val maskType: MaskType = MaskType.NONE,
    val maskFeather: Float = 0.2f,
    val chromaKey: ChromaKeyConfig = ChromaKeyConfig(),
    val keyframes: List<KeyframePoint> = emptyList(),
    val thumbnailPaths: List<String> = emptyList()
) {
    val effectiveDurationMs: Long
        get() {
            val raw = (trimEndMs - trimStartMs).coerceAtLeast(300L)
            return if (isFrozen) 3000L else (raw / speed.coerceIn(0.25f, 4f)).toLong().coerceAtLeast(300L)
        }
}

data class AudioClip(
    val id: String = UUID.randomUUID().toString(),
    val uri: String,
    val displayName: String,
    val sourceDurationMs: Long = 10000L,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = 10000L,
    val timelineStartMs: Long = 0L,
    val volume: Float = 0.85f,
    val fadeInMs: Long = 300L,
    val fadeOutMs: Long = 500L,
    val eqPreset: AudioEqPreset = AudioEqPreset.FLAT,
    val noiseReduction: Boolean = false,
    val isVoiceover: Boolean = false,
    val waveformPeaks: List<Float> = emptyList()
) {
    val effectiveDurationMs: Long
        get() = (trimEndMs - trimStartMs).coerceAtLeast(300L)
}

data class TextOverlay(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val timelineStartMs: Long = 0L,
    val durationMs: Long = 3500L,
    val font: TextFontOption = TextFontOption.BEBAS_NEUE,
    val fontSizeSp: Float = 28f,
    val colorArgb: Long = 0xFFFFFFFFL,
    val backgroundColorArgb: Long = 0x990A0D12L,
    val hasStroke: Boolean = true,
    val posX: Float = 0.5f,          // normalized 0..1
    val posY: Float = 0.78f,         // normalized 0..1
    val scale: Float = 1f,
    val rotation: Float = 0f,
    val animation: TextAnimationType = TextAnimationType.FADE,
    val isSubtitle: Boolean = false
)

data class StickerOverlay(
    val id: String = UUID.randomUUID().toString(),
    val symbol: String,
    val label: String,
    val timelineStartMs: Long = 0L,
    val durationMs: Long = 3000L,
    val posX: Float = 0.5f,
    val posY: Float = 0.35f,
    val scale: Float = 1f,
    val rotation: Float = 0f,
    val animation: TextAnimationType = TextAnimationType.POP
)

data class TimelineDocument(
    val aspectRatio: AspectRatioOption = AspectRatioOption.PORTRAIT_9_16,
    val resolution: ExportResolution = ExportResolution.FHD_1080P,
    val fps: ExportFps = ExportFps.FPS_30,
    val videoClips: List<VideoClip> = emptyList(),
    val audioClips: List<AudioClip> = emptyList(),
    val textOverlays: List<TextOverlay> = emptyList(),
    val stickerOverlays: List<StickerOverlay> = emptyList(),
    val watermarkEnabled: Boolean = false,
    val watermarkText: String = "VeloCut"
) {
    val totalDurationMs: Long
        get() {
            val videoEnd = videoClips.sumOf { it.effectiveDurationMs }
            val audioEnd = audioClips.maxOfOrNull { it.timelineStartMs + it.effectiveDurationMs } ?: 0L
            val textEnd = textOverlays.maxOfOrNull { it.timelineStartMs + it.durationMs } ?: 0L
            val stickerEnd = stickerOverlays.maxOfOrNull { it.timelineStartMs + it.durationMs } ?: 0L
            return maxOf(videoEnd, audioEnd, textEnd, stickerEnd, 1000L)
        }

    fun clipStartTimes(): Map<String, Long> {
        var cursor = 0L
        val map = LinkedHashMap<String, Long>()
        for (clip in videoClips) {
            map[clip.id] = cursor
            cursor += clip.effectiveDurationMs
        }
        return map
    }

    fun activeVideoClipAt(positionMs: Long): Pair<VideoClip, Long>? {
        var cursor = 0L
        for (clip in videoClips) {
            val end = cursor + clip.effectiveDurationMs
            if (positionMs in cursor until end) {
                return clip to (positionMs - cursor)
            }
            cursor = end
        }
        return videoClips.lastOrNull()?.let { it to it.effectiveDurationMs }
    }
}

data class StudioTemplate(
    val id: String,
    val title: String,
    val category: String,
    val durationLabel: String,
    val aspectRatio: AspectRatioOption,
    val drawableResName: String,
    val description: String,
    val document: TimelineDocument
)
