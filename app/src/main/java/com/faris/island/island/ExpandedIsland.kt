package com.faris.island.island

import com.faris.island.util.IslandDiagnostics
import androidx.compose.runtime.key
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.faris.island.core.Controls
import com.faris.island.core.GlassConfig
import com.faris.island.core.IslandActivity
import com.faris.island.core.IslandBus
import com.faris.island.core.NewArtworkStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import android.os.SystemClock
import android.widget.Toast
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** OLED pure black for expanded text. */
private val OledBlack = Color(0xFF000000)

/**
 * Batas kartu musik yang dipakai layanan untuk membedakan tap di kartu dari tap di luar kartu.
 */
object ExpandedTouchGate {
    /** Diisi kartu (pengamat Initial-pass) saat tekanan benar-benar mengenai kartu. Dibaca saat DOWN saja. */
    @Volatile var cardDown = false
    /** Batas kartu musik di koordinat jendela gambar. Null sampai kartu pertama kali diukur. */
    @Volatile var cardRect: androidx.compose.ui.geometry.Rect? = null
}

/**
 * A shared, layer-only cascade for expanded controls and metadata. Every item samples the
 * root morph clock; no child owns a second entrance/exit timeline. The same curve is
 * sampled in both directions, so reversing mid-flight follows the exact same path backward.
 */
private fun Modifier.islandStaggerIn(
    enter: () -> Float,
    index: Int,
    distanceDp: Float = 10f
): Modifier = graphicsLayer {
    val t = ((enter().coerceIn(0f, 1f) - index * 0.07f) / 0.46f).coerceIn(0f, 1f)
    val eased = IosEase.transform(t)
    alpha = eased
    // The shell already owns all size scaling. Children only fade/lift so nested scale springs
    // cannot multiply with the parent morph or make controls visibly collide/overshoot.
    translationY = (1f - eased) * distanceDp * density
}
@Composable
fun ExpandedIsland(
    activity: IslandActivity,
    /** true while the island is expanded; content reads the same root morph progress. */
    open: Boolean = true,
    /** Kecepatan animasi dari pengaturan; laju gelombang bar mengikutinya. */
    animationSpeed: Float = 1f,
    glassConfig: GlassConfig,
    showLyrics: Boolean = true,
    expandedWidthDp: Int = 340,
    expandedMinHeightDp: Int = 0,
    aiPanelMaxHeightDp: Int = 0,
    showAlbumBackground: Boolean = true,
    expandedScale: Float = 1f,
    lowPowerMode: Boolean = false,
    lyricFontSize: Int = 14,
    lyricFontWeight: Int = 500,
    glassSweepEnabled: Boolean = false,
    sweepAllowed: Boolean = true,
    glassSweepOpacity: Float = 0.25f,
    glassSweepDurationMs: Int = 700,
    backgroundOpacity: Float = 1.0f,
    edgeLensStrength: Float = 0.85f,
    /** Gaya Baru kartu musik: kaca optik dengan pantulan yang bergerak mengikuti kemiringan HP. */
    opticalCard: Boolean = false,
    /** Cahaya lembut yang mengikuti jari di kartu musik saat ditekan. */
    touchLight: Boolean = false,
    /** Blur latar belakang gaya baru, 0..100. 0 = tanpa blur sistem. */
    newStyleBlur: Int = 50,
    /** Kepekatan kaca gaya baru saat blur aktif, 20..100. */
    newStyleTint: Int = 60,
    /** Gaya Baru · gelombang: artwork diredupkan sebagai latar, bar progres bergelombang. */
    newPlayerWaves: Boolean = false,
    progressWave: Boolean = true,
    /** Gaya Baru · gradien pemutar: warna sampul dengan cahaya lembut. */
    newPlayerGradient: Boolean = false,
    /** Gaya Baru · bentuk sampul: biasa, berputar, atau piringan hitam. */
    newArtworkStyle: NewArtworkStyle = NewArtworkStyle.STANDARD,
    /** Gaya Baru · warna kaca (ARGB). */
    newCardTint: Long = 0xFFFFFFFFL,
    /** Gaya Baru · lebar garis tepi kartu (dp), 0 = mati. */
    newCardOutlineDp: Int = 0,
    newCardOutlineOpacity: Int = 60,
    /** Gaya Baru · kedalaman tepi kaca 0..100. */
    newStyleDepth: Int = 60,
    /** Reports the measured height (dp) of the AI chat card. */
    onAiHeightDp: (Int) -> Unit = {},
    themeMode: String = "ADAPTIVE",
    hapticsEnabled: Boolean = false,
    /** Corner radius (dp) of the panel clip, so the glass rim follows the real corner. */
    cornerRadiusDp: Int = 22,
    /** Tinggi tambahan (dp) untuk baris lirik ketiga; animasinya dikendalikan IslandRoot. */
    lyricExtraDp: Dp = 0.dp,
    /** Open/close morph progress (0..1), read only while drawing. */
    openProgress: () -> Float = { 1f },
    onCollapse: () -> Unit
) {
    val context = LocalContext.current
    val effectiveGlassConfig = if (lowPowerMode) {
        glassConfig.copy(ambientReflection = 0.28f)
    } else glassConfig
    when (activity) {
        is IslandActivity.Media -> MediaExpanded(
            open = open,
            animationSpeed = animationSpeed,
            media = activity,
            glassConfig = effectiveGlassConfig,
            showLyrics = showLyrics,
            // IslandRoot already applies expandedScale to the shared morph bounds.
            widthDp = expandedWidthDp.dp,
            minHeightDp = if (expandedMinHeightDp > 0) expandedMinHeightDp.dp else null,
            showAlbumBackground = showAlbumBackground,
            layoutScale = expandedScale.coerceIn(0.6f, 1.25f),
            lowPowerMode = lowPowerMode,
            lyricFontSize = lyricFontSize,
            lyricFontWeight = lyricFontWeight,
            glassSweepEnabled = glassSweepEnabled,
            sweepAllowed = sweepAllowed,
            glassSweepOpacity = glassSweepOpacity,
            glassSweepDurationMs = glassSweepDurationMs,
            backgroundOpacity = backgroundOpacity,
            edgeLensStrength = edgeLensStrength,
            opticalCard = opticalCard,
            touchLight = touchLight,
            newStyleBlur = newStyleBlur,
            newStyleTint = newStyleTint,
            newStyleDepth = newStyleDepth,
            newPlayerWaves = newPlayerWaves,
            progressWave = progressWave,
            newPlayerGradient = newPlayerGradient,
            newArtworkStyle = newArtworkStyle,
            newCardTint = newCardTint,
            newCardOutlineDp = newCardOutlineDp,
            newCardOutlineOpacity = newCardOutlineOpacity,
            themeMode = themeMode,
            hapticsEnabled = hapticsEnabled,
            cornerRadiusDp = cornerRadiusDp,
            lyricExtraDp = lyricExtraDp,
            openProgress = openProgress,
            onCollapse = onCollapse
        )
        is IslandActivity.Call -> CallExpanded(call = activity, widthDp = expandedWidthDp.dp)
        is IslandActivity.Ai -> AiPanel(
            widthDp = expandedWidthDp,
            cornerRadiusDp = cornerRadiusDp,
            // panel measured up to ~0.94 of the screen and its bottom (chips + command field)
            // fell below the touch window when the height slider was pushed to the maximum.
            maxHeightDp = aiPanelMaxHeightDp,
            onHeightDp = onAiHeightDp,
            openProgress = openProgress,
            onCollapse = onCollapse
        )
        // Chats/notifications have no expanded panel (no stack): banner + unread marker only.
        is IslandActivity.WhatsApp -> Unit
    }
}

// ---- Media card geometry (dp). The smallest height at which the layout below does not clip;
// IslandRoot never makes the media card shorter than this (see mediaCardMinHeightDp).
/**
 * Smallest card height (dp) for the media layout (1.4.70 arrangement): art row (title + lyric box or
 * artist), progress bar with times, and the transport row. Prevents the bottom row from being cut.
 */
fun mediaCardMinHeightDp(showLyrics: Boolean, lyricFontSize: Int): Int {
    // Slot lirik tinggi tetap (lihat slot di bawah): 2 baris × lineHeight (~1,3 sp) dibulatkan.
    val row = if (showLyrics) 18 + (lyricFontSize.coerceIn(9, 22) * 2.6f).toInt() else 44
    return 16 + row + 30 + 36 + 8 + 4
}

private val HeartRed = Color(0xFFFF4D5E)

@Composable
private fun MediaExpanded(
    open: Boolean,
    /** Kecepatan animasi dari pengaturan; diteruskan ke bar progres. */
    animationSpeed: Float = 1f,
    media: IslandActivity.Media,
    glassConfig: GlassConfig,
    showLyrics: Boolean,
    widthDp: Dp,
    minHeightDp: Dp?,
    showAlbumBackground: Boolean,
    layoutScale: Float,
    lowPowerMode: Boolean,
    lyricFontSize: Int,
    lyricFontWeight: Int,
    glassSweepEnabled: Boolean,
    // Sapuan kaca hanya dimatikan oleh animasi sistem yang dimatikan (aksesibilitas),
    // bukan oleh "Mode hemat daya". Sapuan murah: satu drawRect selama ~0,7 dtk.
    sweepAllowed: Boolean = true,
    glassSweepOpacity: Float,
    glassSweepDurationMs: Int,
    backgroundOpacity: Float,
    edgeLensStrength: Float,
    opticalCard: Boolean = false,
    touchLight: Boolean = false,
    newStyleBlur: Int = 50,
    newStyleTint: Int = 60,
    newStyleDepth: Int = 60,
    newPlayerWaves: Boolean = false,
    progressWave: Boolean = true,
    newPlayerGradient: Boolean = false,
    newArtworkStyle: NewArtworkStyle = NewArtworkStyle.STANDARD,
    newCardTint: Long = 0xFFFFFFFFL,
    newCardOutlineDp: Int = 0,
    newCardOutlineOpacity: Int = 60,
    themeMode: String,
    hapticsEnabled: Boolean,
    cornerRadiusDp: Int,
    lyricExtraDp: Dp = 0.dp,
    openProgress: () -> Float,
    onCollapse: () -> Unit
) {
    val accent = media.accentColor ?: Color(0xFF5B8DEF)
    // Kabut kaca optik mengikuti setting transparansi dan putih, dengan batas yang sama seperti liquidGlass.
    val opticalFrost = glassFrost(glassConfig)
    val useOptical = opticalCard && !com.faris.island.core.DeviceProfile.lowEndRender
    // Sensor hanya dibutuhkan jalur shader (API 33+); jalur Canvas tidak memakai kemiringan.
    val opticalTilt = rememberOpticalTilt(enabled = useOptical && open && android.os.Build.VERSION.SDK_INT >= 33)
    // Blur sistem menggantikan sebagian kabut: kaca tetap terbaca di atas latar yang kabur.
    val blurOn = useOptical && newStyleBlur > 0 && android.os.Build.VERSION.SDK_INT >= 31
    val opticalBody = if (blurOn) newStyleTint.coerceIn(20, 100) / 100f * 0.28f else opticalFrost
    // Saat kartu menutup, geometri blur dihapus agar sub-window ikut disembunyikan.
    DisposableEffect(open, blurOn) { onDispose { if (blurOn) com.faris.island.core.IslandBus.setMusicCardBackdrop(null) } }
    // Same radius as the panel clip in IslandRoot, so the glass rim follows the real corner.
    val shape = RoundedCornerShape(cornerRadiusDp.coerceIn(8, 48).dp)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    // Landscape, saat tutup: kartu langsung menjadi hitam penuh dan dipertahankan sampai shell mengecil.
    // Konten menghilang lebih dulu (lihat alpha kolom); kapsul baru muncul setelah morph selesai.
    val landscapeNow by com.faris.island.core.GameMode.landscapeState.collectAsState()
    val closeBlack = landscapeNow && !open

    // Drag follows finger — applied OUTSIDE clip so it is not cut off
    var swipeOffsetX by remember(media.id) { mutableFloatStateOf(0f) }
    val dismissAlpha = remember { Animatable(1f) }
    val haptic = LocalHapticFeedback.current
    val tick: () -> Unit = { if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
    val latestCollapse by rememberUpdatedState(onCollapse)
    // The same composable instance can be reused for the next track after a swipe-dismiss;
    // restore only alpha. Swipe distance itself owns the one and only dismissal scale.
    LaunchedEffect(media.id) { dismissAlpha.snapTo(1f) }

    // ---- small-detail motion (all read in layer/draw phase; no recomposition) ----
    // Every detail is slaved to the root morph. There is no second entrance/exit clock that can
    // drift, keep animating after close, or let controls overlap the shrinking surface.
    val enter: () -> Float = openProgress
    val heartBurst = remember { Animatable(1f) }
    val playRing = remember { Animatable(1f) }
    // Ikon berbalik saat ditekan; status asli pemutar menyusul (key = media.isPlaying) dan mengoreksi.
    var tapPlaying by remember(media.isPlaying) { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(tapPlaying) { if (tapPlaying != null) { delay(1200); tapPlaying = null } }
    var firstPlaybackChange by remember { mutableStateOf(true) }
    LaunchedEffect(media.isPlaying) {
        // Skip the first run: opening the panel must not look like a play/pause toggle.
        if (firstPlaybackChange) { firstPlaybackChange = false; return@LaunchedEffect }
        playRing.snapTo(0f)
        playRing.animateTo(1f, islandTween(560, easing = ExpoOut))
    }
    // Apple-Music style: artwork settles smaller while paused, springs back when playing.
    val artRest = animateFloatAsState(
        targetValue = if (media.isPlaying) 1f else 0.9f,
        animationSpec = speedSpring(dampingRatio = 1f, stiffness = Spring.StiffnessMediumLow),
        label = "art-rest"
    )
    val prevNudge = remember { Animatable(0f) }
    val nextNudge = remember { Animatable(0f) }

    // Blurred artwork + adaptive ink colour (white on dark art, black on light art).
    val art = rememberArtBackdrop(
        media.artwork,
        enabled = showAlbumBackground
    )
    // ADAPTIVE memakai teks putih (sama seperti WHITE).
    val useLightInk = when (themeMode) {
        "BLACK", "OUTLINE" -> false
        else -> true
    }
    // Outline is a text treatment; its controls retain the built-in high-contrast white.
    val ink = if (themeMode == "OUTLINE" || useLightInk) Color.White else OledBlack

    // The player's own like state wins when it reports one; the local store is the fallback
    // and is kept in sync so the heart stays right when the app exposes no rating.
    // After a tap the player needs a moment to confirm; its old answer must not flip the heart back.
    val lastLocalToggleAt = remember { longArrayOf(0L) }
    val lastLocalValue = remember { booleanArrayOf(false) }
    var liked by remember(media.id, media.title, media.artist, media.userLiked) {
        LikedTracks.init(context)
        val reported = media.userLiked
        val recentlyTapped = SystemClock.elapsedRealtime() - lastLocalToggleAt[0] < 1800L
        if (recentlyTapped) {
            mutableStateOf(lastLocalValue[0])
        } else {
            // The music app reports the real state, so it is read and never copied into the local set.
            // The local set only answers when the app reports nothing.
            mutableStateOf(reported ?: LikedTracks.isLiked(media.id, media.title, media.artist))
        }
    }
    // Reconcile the heart exactly once whenever this expanded panel opens. No polling:
    // read the selected player's current rating/custom-action state, and keep a very recent
    // local tap authoritative until its own confirmation window has elapsed.
    LaunchedEffect(open, media.id, media.title, media.artist) {
        if (!open) return@LaunchedEffect
        val recentlyTapped = SystemClock.elapsedRealtime() - lastLocalToggleAt[0] < 1800L
        if (recentlyTapped) {
            liked = lastLocalValue[0]
            return@LaunchedEffect
        }
        val controller = Controls.mediaController ?: return@LaunchedEffect
        // Membaca metadata MediaController adalah panggilan IPC. Dijalankan di luar thread UI agar tidak
        // menahan frame pertama morph buka; hasilnya tetap dibaca persis seperti sebelumnya.
        val reported = withContext(Dispatchers.Default) {
            runCatching { Controls.readLiked(controller, controller.metadata) }.getOrNull()
        } ?: return@LaunchedEffect
        // Ketukan lokal yang terjadi selama pembacaan menang atas nilai dari pemutar.
        if (SystemClock.elapsedRealtime() - lastLocalToggleAt[0] < 1800L) {
            liked = lastLocalValue[0]
            return@LaunchedEffect
        }
        liked = reported
        LikedTracks.setLiked(media.id, media.title, media.artist, reported)
    }

    // SATU sumber posisi pemutaran (PlaybackClock): dulu composable ini menjalankan ticker
    // `while(true)` sendiri, yang bisa berjalan paralel dengan ticker GameIsland saat morph, dan
    // di-restart pada setiap push bus (kunci `media.position`). Kini panel hanya membaca State
    // bersama; loop tunggal di PlaybackClock otomatis mati saat panel ditutup (open=false), musik
    // dijeda, layar mati, atau tidak ada konsumen lain. Wake di batas baris lirik tetap dijamin:
    // lirik tetap presisi saat lagu baru mulai, jeda, lanjut, berganti, atau seek.
    val livePosState = rememberPlaybackPosition(
        trackKey = PlaybackClock.trackKeyOf(media),
        playing = media.isPlaying && open,
        seedPos = media.position,
        duration = media.duration,
        lyrics = media.lyrics,
        lineOnly = false,
    )

    // Binary-search friendly lyric line from exact timestamp
    // Playback position can update several times per second. Expose only the
    // current lyric string as derived state so text consumers recompose when the
    // lyric line changes, not on every playback-position tick.
    // Only lyrics that carry real timestamps are ever shown. When there is no timed line to show
    // (no lyrics found, intro before the first timestamp, or a blank cue) the slot falls back to
    // the artist name instead of the title or any estimated text.
    val lyricSlot by remember(media.lyrics, media.artist) {
        derivedStateOf {
            val lines = media.lyrics
            val fallback = media.artist.trim()
            if (lines.isEmpty()) LyricSlot(fallback, 0L, 0L, timed = false)
            else if (livePosState.longValue < lines[0].timeMs) {
                // Intro: the first sung line must not appear before its own timestamp.
                LyricSlot(fallback, 0L, lines[0].timeMs, timed = false)
            } else {
                // Pencarian baris kini SATU implementasi (LyricTiming) yang sama dengan kapsul game —
                val best = com.faris.island.core.LyricTiming.lineIndexAt(lines, livePosState.longValue)
                    .coerceAtLeast(0)
                val start = lines[best].timeMs
                val end = if (best < lines.lastIndex) lines[best + 1].timeMs else start + 4500L
                val text = lines[best].text.trim()
                if (text.isBlank()) LyricSlot(fallback, start, end, timed = false)
                else LyricSlot(text, start, end, timed = true)
            }
        }
    }
    val lyricText = lyricSlot.text
    // Jumlah baris yang benar-benar dibutuhkan lirik ini (maksimum 2 + LYRIC_MAX_EXTRA_LINES), diukur oleh OutlinedText.
    // Tidak di-reset per lagu: tinggi lirik lama bertahan sampai pengukuran lagu baru selesai (tidak menyusut-membesar).
    var lyricLinesNeeded by remember { mutableIntStateOf(2) }
    // Lebar slot lirik dan pengukur teks. Jumlah baris dihitung dari lirik PENUH pada lebar slot sebenarnya,
    // bukan dari teks yang sedang diketik atau dianimasikan, sehingga kartu selalu meninggi sesuai panjang lirik.
    var lyricSlotWidthPx by remember { mutableIntStateOf(0) }
    val lyricMeasurer = androidx.compose.ui.text.rememberTextMeasurer()
    LaunchedEffect(lyricText, lyricSlotWidthPx, lyricFontSize, lyricFontWeight, showLyrics, CodeLyricStyle.enabled) {
        if (!showLyrics || lyricSlotWidthPx <= 0) return@LaunchedEffect
        val code = CodeLyricStyle.enabled
        val size = lyricFontSize.coerceIn(9, 22)
        val measured = lyricMeasurer.measure(
            text = if (code) CodeLyric.annotate(lyricText) else androidx.compose.ui.text.AnnotatedString(lyricText),
            style = androidx.compose.ui.text.TextStyle(
                fontSize = size.sp,
                fontWeight = FontWeight(if (code) lyricFontWeight.coerceIn(300, 400) else lyricFontWeight.coerceIn(300, 900)),
                lineHeight = (size * if (code) 1.22f else 1.28f).sp,
                letterSpacing = (if (code) 0.04f else inkTrackingSp(size.toFloat())).sp,
                fontFamily = if (code) androidx.compose.ui.text.font.FontFamily.Monospace else null
            ),
            constraints = androidx.compose.ui.unit.Constraints(maxWidth = lyricSlotWidthPx),
            maxLines = 2 + LYRIC_MAX_EXTRA_LINES
        )
        lyricLinesNeeded = measured.lineCount
    }
    // Lirik tiga baris: tinggi kartu bertambah satu baris hanya saat lirik memang butuh baris ketiga, lalu
    // kembali seperti semula. Nilai ini dibaca IslandRoot (tinggi kartu, animasi) dan layanan (area sentuh).
    LaunchedEffect(lyricLinesNeeded, showLyrics) {
        com.faris.island.core.IslandBus.lyricExtraLines.value =
            if (showLyrics) lyricExtraLinesFor(lyricLinesNeeded) else 0
    }
    DisposableEffect(Unit) {
        onDispose { com.faris.island.core.IslandBus.lyricExtraLines.value = 0 }
    }

    // One-shot glass sweep: retriggers on a new expanded media item, never loops.
    // 0f = band fully off the left edge, 1f = band fully off the right edge, so it enters
    // and exits smoothly instead of popping in/out mid-surface.
    val glassSweep = remember { Animatable(0f) }
    // Dijalankan ulang setiap panel expand dibuka (open berubah ke true), bukan hanya saat lagu berganti.
    LaunchedEffect(media.id, open, glassSweepEnabled, sweepAllowed) {
        glassSweep.snapTo(0f)
        // Reduced-motion mode disables decorative sweeps as well as motion on the main shell.
        // Previously this one-shot shader pass still ran when Android animations were disabled
        // or the app's Low Power option was active.
        if (open && glassSweepEnabled && sweepAllowed) {
            // Let the expand morph settle first so the sweep never competes with it for frames.
            delay((280f / animationSpeed.coerceIn(0.5f, 2.8f)).toLong().coerceIn(140L, 420L))
            glassSweep.animateTo(
                1f,
                islandTween(
                    durationMillis = glassSweepDurationMs.coerceIn(500, 2600),
                    easing = androidx.compose.animation.core.CubicBezierEasing(0.35f, 0f, 0.55f, 1f)
                )
            )
        }
    }

    // Lebar desain kartu dan lebar yang benar-benar terukur. Window atau morph bisa membuat kaca lebih
    // sempit dari desain; isi kemudian diskalakan proporsional dari kiri, bukan dipotong oleh tepi kaca.
    // Lebar kartu = lebar shell (tidak dipotong 8 dp dari layar), supaya kartu tepat di tengah shell.
    val cardDesignW = widthDp.coerceIn(220.dp, screenWidthDp.dp)
    val cardDesignPx = with(density) { cardDesignW.toPx() }
    var cardMeasuredPx by remember { mutableIntStateOf(0) }
    val fitScale = if (cardMeasuredPx > 0 && cardDesignPx > 0f) {
        (cardMeasuredPx / cardDesignPx).coerceIn(0.3f, 1f)
    } else 1f

    // Cahaya sentuh: tidak aktif di perangkat low-end. Mati otomatis jika opsi dimatikan.
    val touchLightState = rememberTouchLight(enabled = touchLight)
    // Clock bersama untuk Gaya Baru: hanya berjalan saat memutar, kartu terbuka, dan layar menyala.
    val interactive by com.faris.island.core.ScreenState.interactive.collectAsState()
    // Satu clock untuk gradien, gelombang, dan putaran sampul. Aktif juga saat sampul berputar atau piringan
    // dipilih tanpa Gaya Baru, supaya animasinya tetap jalan.
    // Putaran sampul berhenti saat animasi sistem dimatikan (lowPowerMode = reduced motion).
    val artworkSpins = newArtworkStyle != NewArtworkStyle.STANDARD && !lowPowerMode
    val newFrame = rememberWavePhase(active = opticalCard && media.isPlaying && open && interactive)
    val spinPhase = rememberSpinPhase(active = artworkSpins && media.isPlaying && open && interactive)
    // Outer box: no clip — so drag is never cut
    Box(
        modifier = Modifier
            .width(cardDesignW)
            .onGloballyPositioned { coords ->
                ExpandedTouchGate.cardRect = coords.boundsInWindow()
                if (blurOn && open) {
                    val r = coords.boundsInWindow()
                    val corner = cornerRadiusDp.coerceIn(8, 48) * density.density
                    com.faris.island.core.IslandBus.setMusicCardBackdrop(
                        com.faris.island.core.MusicCardBackdropGeometry(
                            left = r.left, top = r.top, right = r.right, bottom = r.bottom,
                            cornerPx = corner, topCornerPx = corner, blurStrength = newStyleBlur
                        )
                    )
                }
            }
            .onSizeChanged { cardMeasuredPx = it.width }
            .pointerInput(media.id) {
                // Hanya mengamati (Initial pass, tidak mengonsumsi sentuhan).
                awaitPointerEventScope {
                    while (true) {
                        val ev = awaitPointerEvent(PointerEventPass.Initial)
                        if (ev.type == PointerEventType.Press) ExpandedTouchGate.cardDown = true
                    }
                }
            }
            .then(if (minHeightDp != null) Modifier.heightIn(min = minHeightDp) else Modifier)
            .graphicsLayer {
                // Tanpa bayangan: tidak ada blur bayangan yang dihitung ulang tiap frame.
                this.shape = shape
                clip = false
                shadowElevation = 0f
                // Keep the whole surface inside the WRAP_CONTENT overlay window.
                // Drag feedback is a subtle compression; dismiss fades/scales instead
                // of translating beyond the window bounds (which caused edge clipping).
                val dragProgress = (kotlin.math.abs(swipeOffsetX) / size.width.coerceAtLeast(1f)).coerceIn(0f, 1f)
                scaleX = 1f - dragProgress * 0.06f
                scaleY = 1f - dragProgress * 0.02f
                alpha = dismissAlpha.value * (1f - dragProgress * 0.30f)
            }
            // Notification-style swipe-to-dismiss: horizontal only, starts on the banner.
            // Vertical movement and taps remain normal UI interactions.
            .pointerInput(media.id) {
                detectHorizontalDragGestures(
                    onHorizontalDrag = { change, dragAmount ->
                        if (dragAmount > 0f || swipeOffsetX > 0f) {
                            change.consume()
                            swipeOffsetX = (swipeOffsetX + dragAmount).coerceIn(0f, size.width * 0.85f)
                        }
                    },
                    onDragEnd = {
                        val threshold = with(density) { 76.dp.toPx() }
                        if (swipeOffsetX >= threshold) {
                            scope.launch {
                                launch {
                                    androidx.compose.animation.core.Animatable(swipeOffsetX).animateTo(
                                        size.width.toFloat() * 1.15f,
                                        islandTween(200, easing = ExpoOut)
                                    ) { swipeOffsetX = value }
                                }
                                launch { dismissAlpha.animateTo(0f, islandTween(190, easing = ExpoOut)) }
                                delay(200)
                                IslandBus.forceDismissMedia()
                            }
                        } else {
                            scope.launch {
                                androidx.compose.animation.core.Animatable(swipeOffsetX).animateTo(
                                    0f, speedSpring(dampingRatio = 1f, stiffness = Spring.StiffnessMedium)
                                ) { swipeOffsetX = value }
                            }
                        }
                    },
                    onDragCancel = {
                        scope.launch {
                            androidx.compose.animation.core.Animatable(swipeOffsetX).animateTo(
                                0f, speedSpring(dampingRatio = 1f, stiffness = Spring.StiffnessMedium)
                            ) { swipeOffsetX = value }
                        }
                    }
                )
            }
            // Swipe up anywhere on the card to close it (mirrors swipe-up-to-open on the capsule).
            .pointerInput(media.id) {
                var total = 0f
                detectVerticalDragGestures(
                    onDragStart = { total = 0f },
                    onVerticalDrag = { _, amount -> total += amount },
                    onDragEnd = {
                        if (total < -with(density) { 40.dp.toPx() }) { tick(); latestCollapse() }
                        total = 0f
                    },
                    onDragCancel = { total = 0f }
                )
            }
    ) {
        // Diagnostics: one line whenever the art or glass settings change (cheap; off unless recording is on).
        LaunchedEffect(art?.key, backgroundOpacity, edgeLensStrength, lowPowerMode, showAlbumBackground) {
            IslandDiagnostics.recordLazy("GLASS_FX") { "artKey=${art?.key} opacity=$backgroundOpacity lens=$edgeLensStrength lowPower=$lowPowerMode album=$showAlbumBackground lyricsOn=$showLyrics" }
        }
        // The morph shell clips every child. Its photographic substrate / static OLED base is
        // a separate layer from the media controls, so it can yield to the compact pill without
        // fading the album-art content before that content reaches its compact slot.
        // Buka: backdrop kaca dan blur naik halus dari progres buka.
        // Tutup: memudar seperti biasa.
        // Backdrop and rim use one reversible alpha curve; no opacity jump when direction flips.
        val glassMorphAlpha: () -> Float = { if (closeBlack) 0f else morphInnerSurfaceAlpha(openProgress()) }
        Box(
            Modifier.fillMaxSize().clip(shape).then(
                if (touchLightState != null) Modifier.trackTouchLight(touchLightState) else Modifier
            )
        ) {
            if (closeBlack) Box(Modifier.matchParentSize().background(OledBlack))
            // Background and one-shot sweep only. Normal mode uses the glass material below;
            // Low-End uses one OLED-black fill and skips artwork/tint work entirely.
            Box(
                Modifier.matchParentSize()
                    .graphicsLayer {
                        alpha = glassMorphAlpha().coerceIn(0f, 1f)
                        compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.ModulateAlpha
                    }
                    .background(
                        if (com.faris.island.core.DeviceProfile.lowEndRender) Color.Black
                        else Color.Transparent
                    )
            )
            // Gaya Baru · gelombang: artwork diredupkan sebagai latar, menggantikan backdrop biasa.
            if (opticalCard && newPlayerWaves && !com.faris.island.core.DeviceProfile.lowEndRender) Box(
                Modifier.matchParentSize()
                    .graphicsLayer {
                        alpha = glassMorphAlpha().coerceIn(0f, 1f)
                        compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.ModulateAlpha
                    }
                    .newStyleWavesArtwork(media.artwork)
            )
            if (!com.faris.island.core.DeviceProfile.lowEndRender && showAlbumBackground && media.artwork != null &&
                !(opticalCard && newPlayerWaves)) {
                FluidGlassBackdrop(
                    art = art,
                    photoAlpha = 0.72f,
                    modifier = Modifier.matchParentSize(),
                    opacity = backgroundOpacity,
                    morphAlpha = glassMorphAlpha
                )
            }

            run {
                Box(
                    Modifier
                        .matchParentSize()
                        // One alpha encloses the normal glass body and its bloom. Applying alpha
                        // only to glassBody left the accent glow hanging behind the compact pill.
                        .graphicsLayer {
                            alpha = glassMorphAlpha().coerceIn(0f, 1f)
                            compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.ModulateAlpha
                        }
                        .then(
                            if (com.faris.island.core.DeviceProfile.lowEndRender) Modifier.background(Color.Black)
                            else if (useOptical) Modifier.opticalGlass(
                                shape, Color(newCardTint), opticalBody,
                                depth = newStyleDepth.coerceIn(0, 100) / 100f,
                                tilt = { opticalTilt.value }
                            )
                            else Modifier.glassBody(
                                GlassProfile.EXPANDED, glassConfig, accent, shape, edgeLensStrength,
                                themeMode == "WHITE"
                            )
                        )
                )
                // Gradasi bawah dengan warna dominan album, hanya untuk panel expanded musik (gaya kapsul landscape).
                if (!com.faris.island.core.DeviceProfile.lowEndRender) Box(
                    Modifier
                        .matchParentSize()
                        .graphicsLayer {
                            alpha = glassMorphAlpha().coerceIn(0f, 1f)
                            compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.ModulateAlpha
                        }
                        .drawWithCache {
                            val bottomTint = Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0.00f to Color.Transparent,
                                    0.48f to Color.Transparent,
                                    1.00f to accent.textSafeTint().copy(alpha = 0.70f),
                                ),
                                startY = 0f,
                                endY = size.height
                            )
                            onDrawBehind { drawRect(bottomTint) }
                        }
                )
            }


            // Garis tepi kartu: di atas kaca, di bawah gradien, sapuan, dan isi.
            if (opticalCard && !com.faris.island.core.DeviceProfile.lowEndRender) Box(
                Modifier.matchParentSize()
                    .graphicsLayer {
                        alpha = glassMorphAlpha().coerceIn(0f, 1f)
                        compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.ModulateAlpha
                    }
                    .newStyleOutline(
                        cornerPx = cornerRadiusDp.coerceIn(8, 48) * density.density,
                        widthDp = newCardOutlineDp,
                        opacityPct = newCardOutlineOpacity,
                        color = Color.White
                    )
            )
            // Gaya Baru · gradien pemutar: warna sampul dengan cahaya lembut yang bergerak pelan.
            if (opticalCard && newPlayerGradient && !com.faris.island.core.DeviceProfile.lowEndRender) Box(
                Modifier.matchParentSize()
                    .graphicsLayer {
                        alpha = glassMorphAlpha().coerceIn(0f, 1f)
                        compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.ModulateAlpha
                    }
                    .newStyleGradient(accent) { newFrame.floatValue }
            )
            // Kilau satu kali di atas lapisan kaca. Sebelumnya digambar di bawah backdrop dan body kaca,
            // sehingga tertutup dan tidak pernah terlihat. Satu layer, tanpa offscreen.
            if (!com.faris.island.core.DeviceProfile.lowEndRender) Box(
                Modifier.matchParentSize()
                    .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.ModulateAlpha }
                    .drawWithCache {
                        // Kilau satu kali dari pojok kiri atas ke kanan bawah (serong 45°).
                        // Ringan: satu brush (5 stop) dibuat sekali per ukuran; tiap frame hanya satu
                        // translate + satu drawRect.
                        val alpha = glassSweepOpacity.coerceIn(0f, 1f)
                        val w = size.width
                        val h = size.height
                        val sqrt2 = kotlin.math.sqrt(2f)
                        val diag = (w + h) / sqrt2
                        val band = diag * 0.22f
                        // Gradien sepanjang diagonal (1,1): posisi s = (x + y) / sqrt2 dari 0 sampai diag.
                        val sweepBrush = Brush.linearGradient(
                            // Puncak memakai nilai penuh,
                            // dan pita sedikit lebih lebar agar kilau terlihat jelas di layar.
                            colorStops = arrayOf(
                                0.00f to Color.Transparent,
                                0.36f to Color.Transparent,
                                0.50f to Color.White.copy(alpha = alpha),
                                0.64f to Color.Transparent,
                                1.00f to Color.Transparent
                            ),
                            start = Offset.Zero,
                            end = Offset(diag / sqrt2, diag / sqrt2)
                        )
                        onDrawWithContent {
                            drawContent()
                            val p = glassSweep.value
                            if (glassSweepEnabled && alpha > 0.01f && p > 0f && p < 1f) {
                                // Pusat pita dari sebelum pojok kiri atas (s = -band/2) sampai lewat pojok kanan bawah.
                                val sCenter = -band / 2f + (diag + band) * p
                                val shift = (sCenter - diag / 2f) / sqrt2
                                translate(left = shift, top = shift) {
                                    drawRect(brush = sweepBrush, topLeft = Offset(-shift, -shift), size = size)
                                }
                            }
                        }
                    }
            )
            if (touchLightState != null) Box(
                Modifier.matchParentSize().touchLightHighlight(touchLightState, accent)
            )
            // Layout of 1.4.70 (art | title + lyric, progress bar with times underneath, transport row),
            // keeping every small-detail motion of 1.4.71 (per-element cascade, press halo, heart burst,
            // play/pause ring, cover cross-fade, title/lyric slide, nudges).
            Column(
                Modifier
                    // Isi dilayout pada lebar desain penuh (requiredWidth tidak diperkecil parent), lalu
                    // diskalakan ke lebar kartu yang terukur. Dengan begitu judul, bar progres, dan label
                    // waktu tidak pernah keluar dari kaca.
                    .requiredWidth(cardDesignW)
                    .fillMaxHeight()
                    .padding(
                        horizontal = 12.dp,
                        vertical = if (layoutScale < 0.85f) 7.dp else 8.dp
                    )
                    .graphicsLayer {
                        scaleX = fitScale
                        scaleY = fitScale
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0.5f)
                    }
                    .graphicsLayer {
                        // While swiping away, the content glides a little inside the glass and
                        // fades, so the gesture has depth even though the glass itself stays put.
                        val p = (swipeOffsetX / size.width.coerceAtLeast(1f)).coerceIn(0f, 1f)
                        translationX = swipeOffsetX * 0.22f
                        // Tutup landscape: konten memudar lebih dulu, sebelum kartu hitam mulai mengecil.
                        val contentClose = if (closeBlack) smooth(openProgress(), 0.72f, 0.9f) else 1f
                        alpha = (1f - p * 0.55f) * contentClose
                    },
                // At the natural height this equals the 1.4.70 spacing; extra "Tinggi minimum" is shared evenly.
                verticalArrangement = Arrangement.SpaceEvenly,
                horizontalAlignment = Alignment.Start
            ) {
                // Suasana lagu, dihitung sekali per lagu dari judul, artis, dan lirik.
                val songMood = rememberSongMood(media)
                // Row: art | title + lyric (or artist)
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val artSize = if (layoutScale < 0.85f) 36.dp else 42.dp
                    Box(
                        Modifier
                            .size(artSize)
                            .graphicsLayer {
                                val enterT = (enter() / 0.46f).coerceIn(0f, 1f)
                                val enterEase = IosEase.transform(enterT)
                                // The expanded cover stays in its geometrically matching slot until
                                // the real compact cover takes over. This is a complementary hand-off,
                                // not two independently fading copies.
                                alpha = enterEase
                                val entranceScale = 0.78f + 0.22f * enterEase
                                // One layer combines the root hand-off with the playback rest scale.
                                val scale = entranceScale * artRest.value
                                scaleX = scale
                                scaleY = scale
                                translationY = (1f - enterEase) * 6f * this.density
                            }
                            .clip(RoundedCornerShape(9.dp))
                            .clickable { Controls.openApp(context, media.packageName) }
                    ) {
                        // New cover = a soft cross-fade, never a hard swap.
                        androidx.compose.animation.Crossfade(
                            targetState = media.artwork,
                            animationSpec = islandTween(360),
                            label = "art"
                        ) { bmp ->
                            if (bmp != null && newArtworkStyle == NewArtworkStyle.RECORD) {
                                NewStyleVinylArt(
                                    art = bmp,
                                    spinning = media.isPlaying && open && !lowPowerMode,
                                    phase = { spinPhase.floatValue },
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else if (bmp != null && newArtworkStyle == NewArtworkStyle.SPIN) {
                                // Sampul bulat yang berputar; satu putaran sekitar 6 detik, sama dengan piringan.
                                Image(
                                    painter = rememberSafeBitmapPainter(bmp),
                                    contentDescription = null,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(CircleShape)
                                        .graphicsLayer {
                                            rotationZ = if (artworkSpins && media.isPlaying && open) spinPhase.floatValue * 17.14f else 0f
                                        },
                                    contentScale = ContentScale.Crop
                                )
                            } else if (bmp != null) {
                                Image(
                                    painter = rememberSafeBitmapPainter(bmp),
                                    contentDescription = null,
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                            } else {
                                Box(
                                    Modifier.fillMaxSize().background(Color.Black.copy(0.06f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.MusicNote, null, tint = ink, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        // Title: a new track slides up into place while the old one lifts away.
                        AnimatedContent(
                            targetState = media.title,
                            modifier = Modifier.fillMaxWidth().islandStaggerIn(enter, 1, distanceDp = 6f),
                            transitionSpec = {
                                (fadeIn(islandTween(300, delayMillis = 80)) +
                                    slideInVertically(islandTween(340, easing = ExpoOut)) { it / 2 }) togetherWith
                                    (fadeOut(islandTween(160)) + slideOutVertically(islandTween(240, easing = ExpoOut)) { -it / 2 })
                            },
                            label = "title"
                        ) { titleText ->
                            OutlinedText(
                                titleText,
                                color = if (themeMode == "OUTLINE") OutlineTextFill else ink,
                                outlineEnabled = themeMode == "OUTLINE",
                                contrastAssist = themeMode != "OUTLINE",
                                fontSize = if (layoutScale < 0.85f) 13.sp else 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (showLyrics) {
                            val codeLyricStyle = CodeLyricStyle.enabled
                            val lyricSize = lyricFontSize.coerceIn(9, 22).sp
                            // A monospace syntax line is visually denser than regular lyric text.
                            // Cap only code mode; the user's weight setting remains unchanged elsewhere.
                            val lyricWeight = FontWeight(
                                if (codeLyricStyle) lyricFontWeight.coerceIn(300, 400)
                                else lyricFontWeight.coerceIn(300, 900)
                            )
                            AnimatedContent(
                                targetState = lyricText,
                                modifier = Modifier.fillMaxWidth().islandStaggerIn(enter, 2, distanceDp = 6f),
                                transitionSpec = {
                                    // A new line rises in from below with a tiny grow; the old one lifts away.
                                    (fadeIn(islandTween(320, delayMillis = 90)) +
                                        slideInVertically(islandTween(380, easing = ExpoOut)) { it / 2 }) togetherWith
                                        (fadeOut(islandTween(180, easing = ExpoOut)) + slideOutVertically(islandTween(260, easing = ExpoOut)) { -it / 3 })
                                },
                                label = "lyric"
                            ) { lyricLine ->
                                val typedCodeLine = rememberCodeTypedLine(lyricLine, enabled = codeLyricStyle)
                                // Slot TINGGI TETAP + clip: baris lirik dua-baris (atau font pilihan
                                // pengguna) tidak pernah mendorong bar progres/kontrol keluar dari
                                // panel — keluapan hanya terpotong di dalam slotnya sendiri.
                                Box(
                                    Modifier.fillMaxWidth()
                                        .onSizeChanged { lyricSlotWidthPx = it.width }
                                        .height((lyricFontSize.coerceIn(9, 22) * 2.6f).dp + lyricExtraDp)
                                        .clipToBounds(),
                                    contentAlignment = Alignment.TopStart
                                ) {
                                    OutlinedText(
                                        lyricLine,
                                        color = if (themeMode == "OUTLINE") OutlineTextFill else ink,
                                        outlineEnabled = themeMode == "OUTLINE",
                                        contrastAssist = themeMode != "OUTLINE",
                                        fontSize = lyricSize,
                                        fontWeight = lyricWeight,
                                        outlineWidth = if (codeLyricStyle) 1.0.dp else 2.0.dp,
                                        style = androidx.compose.ui.text.TextStyle(
                                            textAlign = androidx.compose.ui.text.style.TextAlign.Start,
                                            lineHeight = (lyricFontSize.coerceIn(9, 22) * if (codeLyricStyle) 1.22f else 1.28f).sp,
                                            letterSpacing = if (codeLyricStyle) 0.04.sp else androidx.compose.ui.unit.TextUnit.Unspecified,
                                            fontFamily = if (codeLyricStyle) androidx.compose.ui.text.font.FontFamily.Monospace else null,
                                        ),
                                        annotated = typedCodeLine,
                                        // Dua baris bawaan + LYRIC_MAX_EXTRA_LINES tambahan (lihat LyricSlot.kt).
                                        maxLines = 2 + LYRIC_MAX_EXTRA_LINES,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        } else if (media.artist.isNotBlank()) {
                            androidx.compose.animation.Crossfade(
                                targetState = media.artist,
                                animationSpec = islandTween(260),
                                modifier = Modifier.islandStaggerIn(enter, 2, distanceDp = 6f),
                                label = "artist"
                            ) { artistText ->
                                OutlinedText(
                                    artistText,
                                    color = if (themeMode == "OUTLINE") OutlineTextFill else ink,
                                    outlineEnabled = themeMode == "OUTLINE",
                                    contrastAssist = themeMode != "OUTLINE",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    if (CompanionTuning.catEnabled) {
                        Spacer(Modifier.width(6.dp))
                        CatCompanion(
                            Modifier.size(26.dp),
                            playing = media.isPlaying,
                            trackKey = media.id,
                            songMood = songMood,
                            liked = liked
                        )
                    }
                }

                if (media.duration > 0) {
                    ProgressSection(
                        media = media,
                        livePosState = livePosState,
                        ink = ink,
                        outline = themeMode == "OUTLINE",
                        enter = enter,
                        staggerIndex = 3,
                        open = open,
                        onTick = tick,
                        lowPowerMode = lowPowerMode,
                        animationSpeed = animationSpeed,
                        waveOverride = progressWave
                    )
                }

                // Transport row
                Row(
                    Modifier
                        .fillMaxWidth()
                        .requiredHeight(40.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Heart: the icon swaps with a pop, and a ring + sparks burst out when it turns red.
                    PressIconButton(
                        onClick = {
                            tick()
                            val next = !liked
                            // Always perform a real, persistent in-app favorite action.
                            // Also forward the rating/custom action when the player exposes it.
                            liked = next
                            lastLocalToggleAt[0] = SystemClock.elapsedRealtime()
                            lastLocalValue[0] = next
                            LikedTracks.setLiked(media.id, media.title, media.artist, next)
                            if (next) {
                                scope.launch {
                                    heartBurst.snapTo(0f)
                                    heartBurst.animateTo(1f, islandTween(620, easing = ExpoOut))
                                }
                            }
                            val sentToPlayer = Controls.toggleFavorite(next)
                            Toast.makeText(
                                context,
                                if (sentToPlayer) {
                                    if (next) "Ditambahkan ke favorit pemutar" else "Dihapus dari favorit pemutar"
                                } else {
                                    if (next) "Disimpan di favorit Aether Island" else "Dihapus dari favorit Aether Island"
                                },
                                Toast.LENGTH_SHORT
                            ).show()
                        },
                        haloColor = ink.copy(alpha = 0.16f),
                        modifier = Modifier
                            .requiredSize(34.dp)
                            .islandStaggerIn(enter, 4, distanceDp = 8f)
                            .drawBehind {
                                val b = heartBurst.value
                                if (b > 0f && b < 1f) {
                                    val fade = 1f - b
                                    val r0 = size.minDimension * 0.30f
                                    val r = r0 + size.minDimension * 0.70f * b
                                    for (i in 0 until 6) {
                                        val ang = (i * 60f - 90f) * (PI.toFloat() / 180f)
                                        drawCircle(
                                            color = HeartRed.copy(alpha = fade * 0.9f),
                                            radius = (0.6f + 2.2f * fade) * this.density,
                                            center = Offset(center.x + cos(ang) * r, center.y + sin(ang) * r)
                                        )
                                    }
                                    drawCircle(
                                        color = HeartRed.copy(alpha = fade * 0.38f),
                                        radius = r0 + size.minDimension * 0.5f * b,
                                        center = center,
                                        style = Stroke(width = (0.6f + 1.6f * fade) * this.density)
                                    )
                                }
                            }
                    ) {
                        AnimatedContent(
                            targetState = liked,
                            transitionSpec = {
                                fadeIn(islandTween(150, delayMillis = 40)) togetherWith fadeOut(islandTween(100))
                            },
                            contentAlignment = Alignment.Center,
                            label = "like"
                        ) { isLiked ->
                            Icon(
                                if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                null,
                                tint = if (isLiked) HeartRed else ink.copy(0.7f),
                                modifier = Modifier
                                    .size(18.dp)
                            )
                        }
                    }
                    PressIconButton(
                        onClick = {
                            tick()
                            Controls.prev()
                            scope.launch {
                                prevNudge.snapTo(0f)
                                prevNudge.animateTo(-7f, islandTween(70))
                                prevNudge.animateTo(0f, speedSpring(dampingRatio = 1f, stiffness = Spring.StiffnessMedium))
                            }
                        },
                        haloColor = ink.copy(alpha = 0.16f),
                        modifier = Modifier
                            .requiredSize(34.dp)
                            .clip(CircleShape)
                            .glassControl(ink)
                            .islandStaggerIn(enter, 5, distanceDp = 8f)
                    ) {
                        Icon(
                            Icons.Rounded.SkipPrevious, null, tint = ink,
                            modifier = Modifier.size(24.dp).graphicsLayer { translationX = prevNudge.value * this.density }
                        )
                    }
                    // Filled glass-white play/pause disc. Icon contrast flips with the ink.
                    val playSource = remember { MutableInteractionSource() }
                    Box(
                        Modifier
                            .requiredSize(40.dp)
                            .islandStaggerIn(enter, 6, distanceDp = 8f)
                            .pressScaleWith(playSource, 0.9f)
                            .drawBehind {
                                // A ring pings outward each time playback toggles.
                                val r = playRing.value
                                if (r > 0f && r < 1f) {
                                    drawCircle(
                                        color = ink.copy(alpha = 0.40f * (1f - r)),
                                        radius = size.minDimension / 2f * (1f + 0.8f * r),
                                        style = Stroke(width = 1.6f * this.density)
                                    )
                                }
                            }
                            .clip(CircleShape)
                            .glassControl(ink)
                            .clickable(interactionSource = playSource, indication = null) {
                                tick()
                                val want = !(tapPlaying ?: media.isPlaying)
                                tapPlaying = want
                                Controls.playPause(want)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        AnimatedContent(
                            targetState = tapPlaying ?: media.isPlaying,
                            transitionSpec = {
                                fadeIn(islandTween(180, delayMillis = 50)) togetherWith fadeOut(islandTween(110))
                            },
                            contentAlignment = Alignment.Center,
                            label = "playpause"
                        ) { playing ->
                            Icon(
                                if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                null,
                                tint = ink,
                                modifier = Modifier
                                    .size(26.dp)
                            )
                        }
                    }
                    PressIconButton(
                        onClick = {
                            tick()
                            Controls.next()
                            scope.launch {
                                nextNudge.snapTo(0f)
                                nextNudge.animateTo(7f, islandTween(70))
                                nextNudge.animateTo(0f, speedSpring(dampingRatio = 1f, stiffness = Spring.StiffnessMedium))
                            }
                        },
                        haloColor = ink.copy(alpha = 0.16f),
                        modifier = Modifier
                            .requiredSize(34.dp)
                            .clip(CircleShape)
                            .glassControl(ink)
                            .islandStaggerIn(enter, 7, distanceDp = 8f)
                    ) {
                        Icon(
                            Icons.Rounded.SkipNext, null, tint = ink,
                            modifier = Modifier.size(24.dp).graphicsLayer { translationX = nextNudge.value * this.density }
                        )
                    }
                    // Repeat this song: the slot to the right of "next".
                    if (Controls.repeatSupported.collectAsState().value) RepeatOneButton(
                        ink = ink,
                        accent = accent,
                        durationMs = media.duration,
                        livePosState = livePosState,
                        enter = enter,
                        open = open,
                        onTick = tick
                    )
                }
            }
        }
    }
}

/**
 * Repeat-one button (music only), the right-hand slot of the transport row. Small details, all drawn
 * in the graphics/draw phase so nothing recomposes while they run:
 *  - cascades in with the other controls (stagger), press scale and halo (PressIconButton)
 *  - on toggle: a full icon turn, three orbiting dots and a ring that pings outward
 *  - when on: a soft accent disc behind the icon, a dot underneath, and the icon at full strength
 *  - each time the song loops back to the start, a short ring pulse confirms the repeat
 */
@Composable
private fun RepeatOneButton(
    ink: Color,
    accent: Color,
    durationMs: Long,
    livePosState: LongState,
    enter: () -> Float,
    open: Boolean,
    onTick: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val on by Controls.repeatOne.collectAsState()
    val spin = remember { Animatable(0f) }
    val ring = remember { Animatable(1f) }
    val loopPulse = remember { Animatable(0f) }
    val disc = animateFloatAsState(
        targetValue = if (on) 1f else 0f,
        animationSpec = speedSpring(dampingRatio = 1f, stiffness = Spring.StiffnessMediumLow),
        label = "repeat-disc"
    )
    val dot = animateFloatAsState(
        targetValue = if (on) 1f else 0f,
        animationSpec = speedSpring(dampingRatio = 1f, stiffness = Spring.StiffnessMedium),
        label = "repeat-dot"
    )
    val strength = animateFloatAsState(
        targetValue = if (on) 1f else 0.55f,
        animationSpec = islandTween(220),
        label = "repeat-strength"
    )

    // Loop detection: only watched while repeat is on, and only reads a value that already ticks.
    LaunchedEffect(on, durationMs) {
        if (!on || durationMs <= 0L) return@LaunchedEffect
        var prev = livePosState.longValue
        snapshotFlow { livePosState.longValue }.collect { cur ->
            if (cur < prev && prev > durationMs * 0.75f && cur < durationMs * 0.25f) {
                loopPulse.snapTo(1f)
                loopPulse.animateTo(0f, islandTween(720, easing = ExpoOut))
            }
            prev = cur
        }
    }

    PressIconButton(
        onClick = {
            onTick()
            val next = !on
            Controls.setRepeatOne(next)
            scope.launch { spin.snapTo(0f); spin.animateTo(1f, islandTween(640, easing = ExpoOut)) }
            if (next) scope.launch { ring.snapTo(0f); ring.animateTo(1f, islandTween(620, easing = ExpoOut)) }
        },
        haloColor = ink.copy(alpha = 0.16f),
        modifier = Modifier
            .size(34.dp)
            .islandStaggerIn(enter, 7, distanceDp = 8f)
            .drawBehind {
                val d = this.density
                val half = size.minDimension / 2f
                val dv = disc.value
                if (dv > 0.01f) {
                    drawCircle(accent.copy(alpha = 0.30f * dv), radius = half * (0.62f + 0.38f * dv))
                }
                val r = ring.value
                if (r > 0f && r < 1f) {
                    drawCircle(
                        color = accent.copy(alpha = 0.55f * (1f - r)),
                        radius = half * (1f + 0.7f * r),
                        style = Stroke(width = (0.6f + 1.4f * (1f - r)) * d)
                    )
                }
                val sp = spin.value
                if (sp > 0f && sp < 1f) {
                    val fade = sin(PI.toFloat() * sp)
                    for (i in 0 until 3) {
                        val ang = (sp * 360f + i * 120f - 90f) * (PI.toFloat() / 180f)
                        drawCircle(
                            color = accent.copy(alpha = fade * 0.9f),
                            radius = (1.1f + 1.1f * fade) * d,
                            center = Offset(center.x + cos(ang) * half * 0.92f, center.y + sin(ang) * half * 0.92f)
                        )
                    }
                }
                val lp = loopPulse.value
                if (lp > 0.01f) {
                    drawCircle(
                        color = ink.copy(alpha = 0.40f * lp),
                        radius = half * (1f + 0.55f * (1f - lp)),
                        style = Stroke(width = 1.3f * d)
                    )
                }
                val dd = dot.value
                if (dd > 0.01f) {
                    drawCircle(ink.copy(alpha = 0.85f * dd), radius = 1.7f * dd * d, center = Offset(center.x, size.height - 2.6f * d))
                }
            }
    ) {
        AnimatedContent(
            targetState = on,
            transitionSpec = {
                fadeIn(islandTween(150, delayMillis = 40)) togetherWith fadeOut(islandTween(100))
            },
            contentAlignment = Alignment.Center,
            label = "repeat-icon"
        ) { isOn ->
            Icon(
                if (isOn) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                null,
                tint = ink.copy(alpha = strength.value),
                modifier = Modifier
                    .size(20.dp)
                    .graphicsLayer { rotationZ = spin.value * 360f }
            )
        }
    }
}

/**
 * Progress bar + times (1.4.70 layout: bar on top, times underneath). Lives in its own composable so
 * the 4 Hz position ticks recompose only this small subtree instead of the whole expanded card.
 * Supports tap-to-seek and drag-to-scrub (track thickens, thumb grows, time follows the finger,
 * seek on release). A tap makes the thumb pulse; while playing the filled part carries a soft glow.
 */
@Composable
private fun ProgressSection(
    media: IslandActivity.Media,
    livePosState: LongState,
    ink: Color,
    outline: Boolean,
    enter: () -> Float,
    staggerIndex: Int,
    open: Boolean,
    onTick: () -> Unit,
    lowPowerMode: Boolean = false,
    /** Kecepatan animasi dari pengaturan; laju gelombang bar mengikutinya. */
    animationSpeed: Float = 1f,
    /** Gaya Baru memilih gelombang sendiri; null = ikuti pengaturan global (gaya lama). */
    waveOverride: Boolean? = null
) {
    val scope = rememberCoroutineScope()
    var scrub by remember(media.id) { mutableFloatStateOf(-1f) }
    val scrubbing = scrub >= 0f
    val duration = media.duration.coerceAtLeast(1L)
    // Posisi dibaca HANYA lewat derivedStateOf/draw phase. Sebelumnya `livePosState.longValue` dibaca
    // langsung di composition, sehingga baris ini recompose tiap tick 250 ms, dan animateFloatAsState
    // (tween 300 ms) dimulai ulang tiap tick: animasi nyaris tak pernah selesai, layar digambar ulang
    // terus selama expanded terbuka. Gerak 250 ms pada bar selebar layar hanya sub-pixel, jadi tween
    // tidak menambah apa pun secara visual.
    val shownPosState = remember(media.id, duration) {
        derivedStateOf { if (scrub >= 0f) (scrub * duration).toLong() else livePosState.longValue }
    }
    val shownSecond by remember(media.id) { derivedStateOf { shownPosState.value / 1000L } }
    val shownText = remember(shownSecond) { formatTime(shownSecond * 1000L) }
    val durationText = remember(media.duration) { formatTime(media.duration) }
    // Jangkar posisi: setiap sampel dari clock dicatat beserta waktunya. Bar dibaca tiap frame dari jangkar
    // (posisi terakhir + waktu yang berlalu saat memutar), jadi bergerak mulus tanpa tween yang tertinggal.
    val anchor = remember(media.id) { PositionAnchor() }
    LaunchedEffect(media.id) {
        snapshotFlow { livePosState.longValue }.collect { p -> anchor.set(p, SystemClock.uptimeMillis()) }
    }
    val thumbAnim = animateFloatAsState(
        if (scrubbing) 6f else if (media.isPlaying) 3f else 4.6f,
        speedSpring(dampingRatio = 1f, stiffness = Spring.StiffnessMedium), label = "thumb"
    )
    val trackAnim = animateFloatAsState(
        if (scrubbing) 5.5f else 3.6f,
        speedSpring(dampingRatio = 1f, stiffness = Spring.StiffnessMedium), label = "track"
    )
    val tapBump = remember { Animatable(0f) }
    val textColor = if (outline) OutlineTextFill else ink
    // Garis ombak sebagai bar progres: ikut fase bersama (WaveClock) hanya saat memutar, panel terbuka,
    // dan layar menyala. Saat dijeda atau tidak terlihat, tidak ada frame yang diminta.
    val interactive by com.faris.island.core.ScreenState.interactive.collectAsState()
    val waveOn = waveOverride ?: WaveTuning.enabled
    // Sumber frame bersama dipakai di kedua mode. Tanpa ini bar mode biasa hanya digambar ulang saat
    // ada state lain berubah, sehingga posisi tertahan (terlihat seperti tick tiap ~3 detik).
    val barFrame = rememberWavePhase(active = media.isPlaying && open && interactive)
    val wavePalette = remember(media.accentColors, media.accentColor) {
        buildWavePalette(media.accentColors, media.accentColor)
    }
    Column(
        Modifier.fillMaxWidth().islandStaggerIn(enter, staggerIndex, distanceDp = 6f),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(14.dp)
                .pointerInput(media.id, media.duration) {
                    detectTapGestures { off ->
                        val p = (off.x / size.width).coerceIn(0f, 1f)
                        val target = (p * media.duration).toLong()
                        onTick()
                        Controls.seekTo(target)
                        // Seek lewat clock bersama: state tampil instan dan ticker melanjutkan dari
                        // titik ini.
                        PlaybackClock.seek(target)
                        anchor.set(target, SystemClock.uptimeMillis())
                        scope.launch {
                            tapBump.snapTo(1f)
                            tapBump.animateTo(0f, speedSpring(dampingRatio = 1f, stiffness = Spring.StiffnessMedium))
                        }
                    }
                }
                .pointerInput(media.id, media.duration) {
                    detectHorizontalDragGestures(
                        onDragStart = { off ->
                            scrub = (off.x / size.width).coerceIn(0f, 1f)
                            onTick()
                        },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            scrub = (change.position.x / size.width).coerceIn(0f, 1f)
                        },
                        onDragEnd = {
                            val target = (scrub.coerceIn(0f, 1f) * media.duration).toLong()
                            scrub = -1f
                            onTick()
                            Controls.seekTo(target)
                            PlaybackClock.seek(target)
                            anchor.set(target, SystemClock.uptimeMillis())
                        },
                        onDragCancel = { scrub = -1f }
                    )
                }
                .drawBehind {
                    val h = trackAnim.value.dp.toPx()
                    val cy = size.height / 2f
                    val corner = CornerRadius(h / 2f)
                    val livePos = if (scrubbing) (scrub * duration).toLong()
                        else anchor.liveAt(SystemClock.uptimeMillis(), media.isPlaying, duration)
                    val progress = (livePos.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
                    val x = size.width * progress
                    // Membaca state frame di fase draw: draw diminta ulang tiap frame saat memutar.
                    val frame = barFrame.floatValue
                    if (waveOn) {
                        // Garis ombak setinggi bar progres: bagian yang sudah diputar penuh, sisanya redup.
                        drawWaveLines(frame, wavePalette, progress, h)
                    } else {
                        drawRoundRect(Color.White.copy(alpha = 0.22f), Offset(0f, cy - h / 2f), Size(size.width, h), corner)
                        if (x > 2f) drawRoundRect(Color.White, Offset(0f, cy - h / 2f), Size(x, h), corner)
                    }
                    if (scrubbing) {
                        drawRoundRect(Color.White.copy(alpha = 0.18f), Offset(0f, cy - h), Size(x, h * 2f), CornerRadius(h))
                    }
                    val r = (thumbAnim.value + tapBump.value * 2.4f).dp.toPx()
                    drawCircle(Color.White, r, Offset(x.coerceIn(r, (size.width - r).coerceAtLeast(r)), cy))
                }
        )
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            OutlinedText(shownText, color = textColor, outlineEnabled = outline,
                contrastAssist = !outline, outlineWidth = 1.4.dp, fontSize = 10.5.sp,
                fontWeight = FontWeight.Medium, tabularNumbers = true)
            OutlinedText(durationText, color = textColor, outlineEnabled = outline,
                contrastAssist = !outline, outlineWidth = 1.4.dp, fontSize = 10.5.sp,
                fontWeight = FontWeight.Medium, tabularNumbers = true)
        }
    }
}

/** Jangkar posisi pemutaran: sampel terakhir dari clock dan waktunya. Dibaca tiap frame untuk bar progres. */
private class PositionAnchor {
    private var pos = 0L
    private var at = 0L

    fun set(p: Long, now: Long) {
        pos = p
        at = now
    }

    /**
     * Posisi saat ini. Saat memutar, posisi diekstrapolasi dari sampel terakhir. Ekstrapolasi dibatasi
     * [MAX_EXTRAPOLATE_MS] agar sampel yang terlambat tidak membuat bar melompat jauh ke depan.
     */
    fun liveAt(now: Long, playing: Boolean, duration: Long): Long {
        if (!playing) return pos.coerceIn(0L, duration)
        val elapsed = (now - at).coerceIn(0L, MAX_EXTRAPOLATE_MS)
        return (pos + elapsed).coerceIn(0L, duration)
    }

    private companion object {
        const val MAX_EXTRAPOLATE_MS = 1_100L
    }
}

/**
 * Cadangan status hati untuk pemutar yang tidak melaporkannya sendiri (status utama datang dari aplikasi musik,
 * lewat MediaSession). Tidak ada salinan set di memori: tiap baca langsung ke SharedPreferences, jadi tidak ada
 * data yang tertinggal saat lagu berganti. Handle dilepas lewat [release] saat overlay idle.
 */
object LikedTracks {
    private var prefs: android.content.SharedPreferences? = null

    @Synchronized
    fun release() {
        prefs = null
    }

    @Synchronized
    fun init(context: android.content.Context) {
        if (prefs != null) return
        prefs = context.applicationContext.getSharedPreferences("liked_tracks", android.content.Context.MODE_PRIVATE)
    }

    private fun key(id: String, title: String, artist: String) =
        "${id.trim()}|${title.trim().lowercase()}|${artist.trim().lowercase()}"

    @Synchronized
    fun isLiked(id: String, title: String, artist: String): Boolean =
        prefs?.getStringSet("ids", null)?.contains(key(id, title, artist)) == true

    @Synchronized
    fun setLiked(id: String, title: String, artist: String, liked: Boolean) {
        val p = prefs ?: return
        // Set dari getStringSet tidak boleh diubah langsung; salinan hanya hidup selama pemanggilan ini.
        val ids = HashSet(p.getStringSet("ids", null) ?: emptySet())
        val k = key(id, title, artist)
        if (liked) ids.add(k) else ids.remove(k)
        p.edit().putStringSet("ids", ids).apply()
    }
}



private fun formatTime(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    return "%d:%02d".format(s / 60, s % 60)
}
