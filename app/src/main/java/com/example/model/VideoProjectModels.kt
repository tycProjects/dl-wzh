package com.example.model

import kotlinx.serialization.Serializable
import java.util.UUID

@Serializable
enum class AspectRatioPreset(
    val labelBn: String,
    val ratioLabel: String,
    val widthPx: Int,
    val heightPx: Int
) {
    RATIO_9_16("রিলস / শর্টস", "9:16", 1080, 1920),
    RATIO_16_9("ইউটিউব", "16:9", 1920, 1080),
    RATIO_1_1("বর্গাকার", "1:1", 1080, 1080),
    RATIO_4_5("পোর্ট্রেট", "4:5", 1080, 1350);

    val aspectFloat: Float
        get() = widthPx.toFloat() / heightPx.toFloat()

    fun scaledDimensions(shortEdgePx: Int): Pair<Int, Int> {
        val wRatio = widthPx.toFloat()
        val hRatio = heightPx.toFloat()
        return if (wRatio <= hRatio) {
            val w = shortEdgePx
            val h = ((shortEdgePx * (hRatio / wRatio)).toInt() / 2) * 2
            w to h
        } else {
            val h = shortEdgePx
            val w = ((shortEdgePx * (wRatio / hRatio)).toInt() / 2) * 2
            w to h
        }
    }
}

@Serializable
enum class ExportResolution(val label: String, val subLabel: String, val shortEdgePx: Int) {
    HD_720P("720P", "HD", 720),
    FHD_1080P("1080P", "FHD", 1080),
    QHD_2K("2K", "QHD", 1440),
    UHD_4K("4K", "UHD", 2160)
}

@Serializable
enum class ExportFrameRate(val label: String, val fps: Int) {
    FPS_24("24 FPS", 24),
    FPS_30("30 FPS", 30),
    FPS_60("60 FPS", 60)
}

@Serializable
enum class ExportBitrate(val labelBn: String, val bitrateBps: Int) {
    LOW("লো", 4_000_000),
    MEDIUM("মিডিয়াম", 9_000_000),
    HIGH("হাই", 18_000_000)
}

@Serializable
enum class CanvasBackgroundMode(val labelBn: String) {
    BLACK("কালো"),
    SOLID("সলিড কালার"),
    GRADIENT("গ্রেডিয়েন্ট")
}

@Serializable
enum class CutoutBgMode(val labelBn: String) {
    TRANSPARENT("স্বচ্ছ / কালো"),
    SOLID("সলিড কালার"),
    GRADIENT("গ্রেডিয়েন্ট"),
    BLUR("ব্যাকগ্রাউন্ড ব্লার"),
    IMAGE("কাস্টম ছবি")
}

@Serializable
enum class ClipAnimation(val labelBn: String, val category: String, val accentHex: Long) {
    NONE("স্বাভাবিক", "সব", 0xFF64748B),
    FADE_IN("ফেড ইন", "বেসিক", 0xFF38BDF8),
    FADE_IN_OUT("ফেড ইন-আউট", "বেসিক", 0xFF0EA5E9),
    ZOOM_IN("জুম ইন", "জুম", 0xFF00E676),
    ZOOM_OUT("জুম আউট", "জুম", 0xFF10B981),
    KEN_BURNS("কেন বার্নস", "ক্যামেরা", 0xFF14B8A6),
    SLIDE_LEFT("বাম স্লাইড", "মোশন", 0xFF8B5CF6),
    SLIDE_RIGHT("ডান স্লাইড", "মোশন", 0xFFA855F7),
    SLIDE_UP("উপরে স্লাইড", "মোশন", 0xFFC084FC),
    SLIDE_DOWN("নিচে স্লাইড", "মোশন", 0xFFD946EF),
    BOUNCE_IN("বাউন্স ইন", "ট্রেন্ডিং", 0xFFF97316),
    SPIN_IN("রোটেট ইন", "থ্রি-ডি", 0xFFF59E0B),
    FLIP_3D("ফ্লিপ ৩ডি", "থ্রি-ডি", 0xFFE11D74),
    SHAKE_CAM("ক্যামেরা শেক", "ক্যামেরা", 0xFFFF5263),
    PULSE("পালস বিট", "ট্রেন্ডিং", 0xFF2EE6D6)
}

@Serializable
enum class VideoEffectPreset(val labelBn: String, val category: String, val accentHex: Long) {
    NONE("স্বাভাবিক", "সব", 0xFF64748B),
    GLOW("গ্লো", "ট্রেন্ডিং", 0xFF00E676),
    NEON("নিওন", "ট্রেন্ডিং", 0xFFA855F7),
    FIRE("ফায়ার", "ট্রেন্ডিং", 0xFFF97316),
    SMOKE("স্মোক", "নেচার", 0xFF94A3B8),
    SHAKE("শেক ইফেক্ট", "পার্টি", 0xFFE11D74),
    SOFT_FOCUS("ড্রিম সফট", "বেসিক", 0xFFC084FC),
    ZOOM_BEAT("জুম বিট", "পার্টি", 0xFF2EE6D6),
    FILM("সিনেমা ফিল্ম", "বেসিক", 0xFFF59E0B),
    DREAM("ড্রিম", "ব্লিং", 0xFFEC4899),
    VINTAGE("ভিন্টেজ", "নেচার", 0xFFD4A373),
    HDR_BOOST("HDR বুস্ট", "বেসিক", 0xFF38BDF8),
    BW_NOIR("সাদাকালো", "বেসিক", 0xFF475569),
    PARTY_STROBE("পার্টি স্ট্রোব", "পার্টি", 0xFF8B5CF6),
    GOLDEN_HOUR("গোল্ডেন সান", "নেচার", 0xFFFFC857),
    BLING_SPARK("ব্লিং হাইলাইট", "ব্লিং", 0xFF00E676)
}

@Serializable
enum class ColorFilterPreset(val labelBn: String, val category: String) {
    NORMAL("আসল", "সব"),
    CINEMA_WARM("সিনেমা উষ্ণ", "সিনেমা"),
    COOL_TEAL("নিওন টিল", "নিওন"),
    BW_NOIR("সাদাকালো", "সিনেমা"),
    VIVID("ভাইব্র্যান্ট", "নিওন"),
    VINTAGE("ভিন্টেজ", "সিনেমা"),
    SOFT_DREAM("ড্রিম গ্লো", "গ্লো"),
    FIRE_GLOW("ফায়ার টোন", "গ্লো")
}

@Serializable
enum class OverlayAnimation(val labelBn: String) {
    NONE("স্থির"),
    FADE("ফেড ইন-আউট"),
    SLIDE_UP("নিচ থেকে উপরে"),
    SLIDE_LEFT("বাম থেকে ডানে"),
    POP_BOUNCE("পপ বাউন্স"),
    PULSE("পালস"),
    FLOAT_TILT("ফ্লোট টিল্ট"),
    SPIN("স্পিন")
}

@Serializable
enum class OverlayType {
    TEXT,
    IMAGE,
    STICKER
}

@Serializable
enum class StickerCategory(val labelBn: String) {
    ALL("সব"),
    EMOJI("ইমোজি"),
    LOVE("লাভ"),
    ARROW("অ্যারো"),
    SOCIAL("সোশ্যাল")
}

@Serializable
enum class StickerKind(val labelBn: String, val category: StickerCategory) {
    CROWN_KING("ক্রাউন", StickerCategory.EMOJI),
    STAR_SPARKLE("স্টার", StickerCategory.EMOJI),
    HUNDRED_SCORE("১০০%", StickerCategory.EMOJI),
    EMOJI_HEART_EYES("লাভ আই", StickerCategory.EMOJI),
    EMOJI_COOL("কুল", StickerCategory.EMOJI),
    EMOJI_CRY("কান্না", StickerCategory.EMOJI),
    EMOJI_WOW("ওয়াও", StickerCategory.EMOJI),
    EMOJI_SHOCK("শক", StickerCategory.EMOJI),

    HEART_RED("রেড হার্ট", StickerCategory.LOVE),
    HEART_NEON_PURPLE("নিওন হার্ট", StickerCategory.LOVE),
    HEART_GLOW_PINK("গ্লো হার্ট", StickerCategory.LOVE),
    HEART_LOVE("লাভ ব্যাজ", StickerCategory.LOVE),
    FIRE_HOT("ফায়ার", StickerCategory.LOVE),

    ARROW_NEON_GREEN("গ্রিন অ্যারো", StickerCategory.ARROW),
    ARROW_RIGHT("ডান অ্যারো", StickerCategory.ARROW),
    ARROW_UP("আপ অ্যারো", StickerCategory.ARROW),
    HAND_TAP("ট্যাপ", StickerCategory.ARROW),
    THUMBS_UP("লাইক", StickerCategory.ARROW),

    LIVE_BADGE("লাইভ", StickerCategory.SOCIAL),
    SUBSCRIBE_PILL("সাবস্ক্রাইব", StickerCategory.SOCIAL),
    FOLLOW_GREEN("ফলো", StickerCategory.SOCIAL),
    SHARE_PILL("শেয়ার", StickerCategory.SOCIAL),
    LOCATION_PIN("লোকেশন", StickerCategory.SOCIAL),
    FLASH_DEAL("হাইলাইট", StickerCategory.SOCIAL),
    NEON_RING("নিওন রিং", StickerCategory.SOCIAL),
    CINEMA_FRAME("সিনেমা ফ্রেম", StickerCategory.SOCIAL)
}

@Serializable
enum class PipShape(val labelBn: String) {
    NONE("স্বাভাবিক"),
    ROUNDED("রাউন্ডেড"),
    CIRCLE("সার্কেল"),
    HEART("হার্ট"),
    STAR("স্টার")
}

@Serializable
data class VideoTemplatePreset(
    val id: String,
    val titleBn: String,
    val subtitleBn: String,
    val aspectRatio: AspectRatioPreset,
    val filter: ColorFilterPreset,
    val effect: VideoEffectPreset = VideoEffectPreset.GLOW,
    val animation: ClipAnimation,
    val starterText: String,
    val textColorArgb: Long,
    val bgColorArgb: Long,
    val overlayAnim: OverlayAnimation,
    val accentHex: Long
)

object BuiltInTemplates {
    val all = listOf(
        VideoTemplatePreset(
            id = "tpl_neon_reels",
            titleBn = "নিওন রিলস",
            subtitleBn = "9:16 • নিওন + বাউন্স",
            aspectRatio = AspectRatioPreset.RATIO_9_16,
            filter = ColorFilterPreset.COOL_TEAL,
            effect = VideoEffectPreset.NEON,
            animation = ClipAnimation.BOUNCE_IN,
            starterText = "Deshi Edit",
            textColorArgb = 0xFF00E676,
            bgColorArgb = 0xD9070A08,
            overlayAnim = OverlayAnimation.POP_BOUNCE,
            accentHex = 0xFF00E676
        ),
        VideoTemplatePreset(
            id = "tpl_cinema_sunset",
            titleBn = "সিনেমা সানসেট",
            subtitleBn = "16:9 • গ্লো + জুম",
            aspectRatio = AspectRatioPreset.RATIO_16_9,
            filter = ColorFilterPreset.CINEMA_WARM,
            effect = VideoEffectPreset.GOLDEN_HOUR,
            animation = ClipAnimation.ZOOM_IN,
            starterText = "ভ্রমণের গল্প",
            textColorArgb = 0xFFFFC857,
            bgColorArgb = 0xB3131722,
            overlayAnim = OverlayAnimation.FADE,
            accentHex = 0xFFF97316
        ),
        VideoTemplatePreset(
            id = "tpl_heart_vibe",
            titleBn = "লাভ স্টোরি",
            subtitleBn = "9:16 • ড্রিম + ফেড",
            aspectRatio = AspectRatioPreset.RATIO_9_16,
            filter = ColorFilterPreset.SOFT_DREAM,
            effect = VideoEffectPreset.DREAM,
            animation = ClipAnimation.FADE_IN,
            starterText = "সুন্দর মুহূর্ত",
            textColorArgb = 0xFFFFFFFF,
            bgColorArgb = 0xD9E11D74,
            overlayAnim = OverlayAnimation.SLIDE_UP,
            accentHex = 0xFFE11D74
        ),
        VideoTemplatePreset(
            id = "tpl_vintage_vlog",
            titleBn = "ভিন্টেজ ভ্লগ",
            subtitleBn = "4:5 • রেট্রো + স্লাইড",
            aspectRatio = AspectRatioPreset.RATIO_4_5,
            filter = ColorFilterPreset.VINTAGE,
            effect = VideoEffectPreset.FILM,
            animation = ClipAnimation.SLIDE_LEFT,
            starterText = "ডেইলি ভ্লগ",
            textColorArgb = 0xFFFFF3E0,
            bgColorArgb = 0xCC3E2723,
            overlayAnim = OverlayAnimation.SLIDE_LEFT,
            accentHex = 0xFF7E3AF2
        )
    )
}

@Serializable
data class VideoClip(
    val id: String = UUID.randomUUID().toString(),
    val filePath: String,
    val displayName: String,
    val isImage: Boolean = false,
    val sourceDurationMs: Long,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = sourceDurationMs,
    val volume: Float = 1f,
    val isMuted: Boolean = false,
    val speed: Float = 1f,
    val opacity: Float = 1f,
    val brightness: Float = 0f,
    val contrast: Float = 1f,
    val saturation: Float = 1f,
    val vignette: Float = 0f,
    val isFlippedH: Boolean = false,
    val chromaKeyEnabled: Boolean = false,
    val chromaKeyColorArgb: Long = 0xFF00B140,
    val chromaKeySimilarity: Float = 0.28f,
    val chromaKeySmoothness: Float = 0.14f,
    val cutoutEnabled: Boolean = false,
    val cutoutSensitivity: Float = 0.42f,
    val cutoutBgMode: CutoutBgMode = CutoutBgMode.SOLID,
    val cutoutBgColorArgb: Long = 0xFF0B1410,
    val cutoutBgSecondaryColorArgb: Long = 0xFF102A3A,
    val cutoutBgImagePath: String? = null,
    val cutoutProcessedPath: String? = null,
    val animation: ClipAnimation = ClipAnimation.NONE,
    val effect: VideoEffectPreset = VideoEffectPreset.NONE,
    val filter: ColorFilterPreset = ColorFilterPreset.NORMAL,
    val rotationDegrees: Float = 0f,
    val thumbnailPaths: List<String> = emptyList()
) {
    val trimmedSourceDurationMs: Long
        get() = (trimEndMs - trimStartMs).coerceAtLeast(300L)

    val effectiveDurationMs: Long
        get() = (trimmedSourceDurationMs / speed.coerceIn(0.25f, 4f)).toLong().coerceAtLeast(300L)

    val activeRenderPath: String
        get() = if (isImage && (cutoutEnabled || chromaKeyEnabled) && !cutoutProcessedPath.isNullOrBlank()) {
            cutoutProcessedPath
        } else {
            filePath
        }
}

@Serializable
data class AudioTrackItem(
    val id: String = UUID.randomUUID().toString(),
    val filePath: String,
    val displayName: String,
    val sourceDurationMs: Long,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = sourceDurationMs,
    val volume: Float = 0.85f,
    val isMuted: Boolean = false,
    val loopToFill: Boolean = true,
    val fadeInMs: Long = 0L,
    val fadeOutMs: Long = 0L,
    val waveformSamples: List<Float> = emptyList()
) {
    val effectiveDurationMs: Long
        get() = (trimEndMs - trimStartMs).coerceAtLeast(500L)
}

@Serializable
data class OverlayItem(
    val id: String = UUID.randomUUID().toString(),
    val type: OverlayType,
    val text: String = "",
    val textColorArgb: Long = 0xFFFFFFFF,
    val backgroundColorArgb: Long = 0xCC101512,
    val fontSizeSp: Float = 28f,
    val hasShadow: Boolean = true,
    val hasGlow: Boolean = false,
    val glowColorArgb: Long = 0xFF00E676,
    val glowRadius: Float = 20f,
    val hasStroke: Boolean = false,
    val strokeColorArgb: Long = 0xFF000000,
    val isBold: Boolean = true,
    val isItalic: Boolean = false,
    val isUnderline: Boolean = false,
    val textAlign: Int = 1,
    val imagePath: String? = null,
    val pipShape: PipShape = PipShape.NONE,
    val chromaKeyEnabled: Boolean = false,
    val chromaKeyColorArgb: Long = 0xFF00B140,
    val chromaKeySimilarity: Float = 0.28f,
    val chromaKeySmoothness: Float = 0.14f,
    val cutoutEnabled: Boolean = false,
    val cutoutSensitivity: Float = 0.42f,
    val cutoutBgMode: CutoutBgMode = CutoutBgMode.TRANSPARENT,
    val cutoutBgColorArgb: Long = 0x00000000,
    val cutoutProcessedPath: String? = null,
    val stickerKind: StickerKind? = null,
    val centerX: Float = 0.5f,
    val centerY: Float = 0.5f,
    val scale: Float = 1f,
    val rotationDegrees: Float = 0f,
    val isFlippedH: Boolean = false,
    val isFlippedV: Boolean = false,
    val opacity: Float = 1f,
    val startTimeMs: Long = 0L,
    val endTimeMs: Long = 4000L,
    val animation: OverlayAnimation = OverlayAnimation.FADE
)

@Serializable
data class VideoProject(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "নতুন প্রজেক্ট",
    val aspectRatio: AspectRatioPreset = AspectRatioPreset.RATIO_9_16,
    val exportResolution: ExportResolution = ExportResolution.FHD_1080P,
    val exportFrameRate: ExportFrameRate = ExportFrameRate.FPS_30,
    val exportBitrate: ExportBitrate = ExportBitrate.HIGH,
    val includeWatermark: Boolean = false,
    val canvasBgMode: CanvasBackgroundMode = CanvasBackgroundMode.BLACK,
    val canvasBgColorArgb: Long = 0xFF070A08,
    val canvasBgSecondaryArgb: Long = 0xFF102A22,
    val clips: List<VideoClip> = emptyList(),
    val audioTracks: List<AudioTrackItem> = emptyList(),
    val overlays: List<OverlayItem> = emptyList(),
    val lastExportedPath: String? = null,
    val updatedAt: Long = System.currentTimeMillis()
) {
    val totalDurationMs: Long
        get() = clips.sumOf { it.effectiveDurationMs }
}
