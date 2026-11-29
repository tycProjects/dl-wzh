package com.faris.island.island

import com.faris.island.util.IslandDiagnostics
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.key
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.zIndex
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.roundToInt

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.animation.animateContentSize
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
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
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
import kotlinx.coroutines.delay
import android.os.SystemClock
import android.widget.Toast
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import kotlinx.coroutines.launch

/** OLED pure black for expanded text. */
private val OledBlack = Color(0xFF000000)

/**
 * A shared, layer-only cascade for expanded controls and metadata. Opening staggers from
 * the capsule outward; closing reverses the order and finishes every expanded-only item in
 * the first ~35–45% of the close. Reading the Animatable from graphicsLayer avoids a
 * recomposition per frame.
 */
private fun Modifier.islandStaggerIn(
    enter: Animatable<Float, AnimationVector1D>,
    index: Int,
    open: Boolean,
    distanceDp: Float = 10f,
    fromScale: Float = 0.92f
): Modifier = graphicsLayer {
    val t = if (open) {
        ((enter.value - index * 0.07f) / 0.46f).coerceIn(0f, 1f)
    } else {
        // STAGE 144 "release" phase: higher-index controls leave first, and every item is gone
        // (reveal 0.74..0.86) BEFORE the shell height starts to contract (reveal < 0.80). With the
        // time-based close easing this is the first ~150 ms, so text is never squashed by the
        // shrinking card. The artwork has its own later hand-off to the compact cover.
        val closeStart = (0.88f + index * 0.024f).coerceAtMost(1f)
        val closeEnd = closeStart - 0.14f
        ((enter.value - closeEnd) / (closeStart - closeEnd)).coerceIn(0f, 1f)
    }
    val eased = IosEase.transform(t)
    alpha = eased
    val direction = if (open) 1f else -1f
    translationY = (1f - eased) * distanceDp * density * direction
    val scale = fromScale + (1f - fromScale) * eased
    scaleX = scale
    scaleY = scale
}
@Composable
fun ExpandedIsland(
    activity: IslandActivity,
    /** Same spring as the island morph, so content enters at the slider's speed. */
    /** true while the island is expanded; the content reverses when this goes false (close). */
    open: Boolean = true,
    enterSpec: androidx.compose.animation.core.FiniteAnimationSpec<Float> =
        tween(780, easing = androidx.compose.animation.core.LinearEasing),
    /** Uses the outer capsule morph's longer close duration so item exits stay in phase. */
    exitSpec: androidx.compose.animation.core.FiniteAnimationSpec<Float> =
        tween(1240, easing = IosEase),
    glassConfig: GlassConfig,
    showLyrics: Boolean = true,
    expandedWidthDp: Int = 340,
    expandedMinHeightDp: Int = 0,
    /** STAGE 72: shared cap (dp) the AI panel must not exceed, so its chips stay touchable. */
    aiPanelMaxHeightDp: Int = 0,
    showAlbumBackground: Boolean = true,
    expandedScale: Float = 1f,
    lowPowerMode: Boolean = false,
    lyricGlowIntensity: Float = 0.14f,
    lyricGlowEnabled: Boolean = false,
    lyricFontSize: Int = 14,
    lyricFontWeight: Int = 500,
    glassSweepEnabled: Boolean = true,
    glassSweepOpacity: Float = 0.25f,
    glassSweepDurationMs: Int = 700,
    backgroundOpacity: Float = 1.0f,
    edgeLensStrength: Float = 0.85f,
    /** Reports the measured height (dp) of the AI chat card. */
    onAiHeightDp: (Int) -> Unit = {},
    themeMode: String = "ADAPTIVE",
    hapticsEnabled: Boolean = false,
    /** Corner radius (dp) of the panel clip, so the glass rim follows the real corner. */
    cornerRadiusDp: Int = 22,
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
            enterSpec = enterSpec,
            exitSpec = exitSpec,
            media = activity,
            glassConfig = effectiveGlassConfig,
            showLyrics = showLyrics,
            // IslandRoot already applies expandedScale to the shared morph bounds.
            widthDp = expandedWidthDp.dp,
            minHeightDp = if (expandedMinHeightDp > 0) expandedMinHeightDp.dp else null,
            showAlbumBackground = showAlbumBackground,
            layoutScale = expandedScale.coerceIn(0.6f, 1.25f),
            lowPowerMode = lowPowerMode,
            lyricGlowIntensity = lyricGlowIntensity,
            lyricGlowEnabled = lyricGlowEnabled,
            lyricFontSize = lyricFontSize,
            lyricFontWeight = lyricFontWeight,
            glassSweepEnabled = glassSweepEnabled,
            glassSweepOpacity = glassSweepOpacity,
            glassSweepDurationMs = glassSweepDurationMs,
            backgroundOpacity = backgroundOpacity,
            edgeLensStrength = edgeLensStrength,
            themeMode = themeMode,
            hapticsEnabled = hapticsEnabled,
            cornerRadiusDp = cornerRadiusDp,
            openProgress = openProgress,
            onCollapse = onCollapse
        )
        is IslandActivity.Call -> CallExpanded(call = activity, widthDp = expandedWidthDp.dp)
        is IslandActivity.Ai -> AiPanel(
            open = open,
            widthDp = expandedWidthDp,
            cornerRadiusDp = cornerRadiusDp,
            // STAGE 72: the same shared cap IslandRoot uses for the host window. Without it the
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
    enterSpec: androidx.compose.animation.core.FiniteAnimationSpec<Float>,
    exitSpec: androidx.compose.animation.core.FiniteAnimationSpec<Float>,
    media: IslandActivity.Media,
    glassConfig: GlassConfig,
    showLyrics: Boolean,
    widthDp: Dp,
    minHeightDp: Dp?,
    showAlbumBackground: Boolean,
    layoutScale: Float,
    lowPowerMode: Boolean,
    lyricGlowIntensity: Float,
    lyricGlowEnabled: Boolean,
    lyricFontSize: Int,
    lyricFontWeight: Int,
    glassSweepEnabled: Boolean,
    glassSweepOpacity: Float,
    glassSweepDurationMs: Int,
    backgroundOpacity: Float,
    edgeLensStrength: Float,
    themeMode: String,
    hapticsEnabled: Boolean,
    cornerRadiusDp: Int,
    openProgress: () -> Float,
    onCollapse: () -> Unit
) {
    val accent = media.accentColor ?: Color(0xFF5B8DEF)
    // Same radius as the panel clip in IslandRoot, so the glass rim follows the real corner.
    val shape = RoundedCornerShape(cornerRadiusDp.coerceIn(8, 48).dp)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val screenWidthDp = LocalConfiguration.current.screenWidthDp

    // Drag follows finger — applied OUTSIDE clip so it is not cut off
    var swipeOffsetX by remember(media.id) { mutableFloatStateOf(0f) }
    val dismissAlpha = remember { Animatable(1f) }
    val dismissScale = remember { Animatable(1f) }
    val haptic = LocalHapticFeedback.current
    val tick: () -> Unit = { if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
    val latestCollapse by rememberUpdatedState(onCollapse)
    // The same composable instance can be reused for the next track after a swipe-dismiss;
    // without this reset it would stay invisible (alpha 0 / scale .84) forever.
    LaunchedEffect(media.id) {
        dismissAlpha.snapTo(1f)
        dismissScale.snapTo(1f)
    }

    // ---- small-detail motion (all read in layer/draw phase; no recomposition) ----
    // One cascade clock for the whole card: art, title, each button, lyric line and progress bar
    // enter one after another (see islandStaggerIn). It starts a beat after the glass begins to open,
    // so the card is seen unfolding first and the details then settle in.
    val enter = remember { Animatable(if (lowPowerMode) 1f else 0f) }
    // Opening runs the stagger forward; closing runs it backward, so the items that entered last
    // (highest index, e.g. controls) leave first. Same spring, so it follows the slider speed.
    LaunchedEffect(open) {
        val target = if (open) 1f else 0f
        val spec = if (open) enterSpec else exitSpec
        if (kotlin.math.abs(enter.value - target) > 0.001f) enter.animateTo(target, spec)
    }
    val artPop = remember { Animatable(1f) }
    LaunchedEffect(media.id) {
        if (!lowPowerMode) {
            artPop.snapTo(0.86f)
            // STAGE 133: ζ 0,5 -> 0,58 — pantulan tetap terasa, amplitudo turun ke ~10 %
            // agar tidak terbaca sebagai lompatan di GPU lambat / refresh rate rendah.
            artPop.animateTo(1f, spring(dampingRatio = 0.58f, stiffness = Spring.StiffnessMediumLow))
        }
    }
    val heartPop = remember { Animatable(1f) }
    val heartBurst = remember { Animatable(1f) }
    val playBump = remember { Animatable(1f) }
    val playRing = remember { Animatable(1f) }
    // Ikon berbalik saat ditekan; status asli pemutar menyusul (key = media.isPlaying) dan mengoreksi.
    var tapPlaying by remember(media.isPlaying) { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(tapPlaying) { if (tapPlaying != null) { delay(1200); tapPlaying = null } }
    var firstBump by remember { mutableStateOf(true) }
    LaunchedEffect(media.isPlaying) {
        // Skip the very first run: opening the panel must not look like a play/pause toggle.
        if (firstBump) { firstBump = false; return@LaunchedEffect }
        playBump.snapTo(0.78f)
        playRing.snapTo(0f)
        launch { playRing.animateTo(1f, tween(560, easing = ExpoOut)) }
        // STAGE 133: ζ 0,45 -> 0,55 — bump play/pause lebih tenang, tetap jelly.
        playBump.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium))
    }
    // Apple-Music style: artwork settles smaller while paused, springs back when playing.
    val artRest = animateFloatAsState(
        targetValue = if (media.isPlaying) 1f else 0.9f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow),
        label = "art-rest"
    )
    val prevNudge = remember { Animatable(0f) }
    val nextNudge = remember { Animatable(0f) }

    // Blurred artwork + adaptive ink colour (white on dark art, black on light art).
    val art = rememberArtBackdrop(
        media.artwork,
        enabled = showAlbumBackground,
        // No settle delay: the backdrop is prewarmed once the song has played 2.5 s (see the media listener).
        settleDelayMs = 0L
    ).value
    // ADAPTIVE memakai teks putih (sama seperti WHITE).
    val useLightInk = when (themeMode) {
        "BLACK", "OUTLINE" -> false
        else -> true
    }
    // Outline is a text treatment; its controls retain the built-in high-contrast white.
    val ink = if (themeMode == "OUTLINE" || useLightInk) Color.White else OledBlack
    val inkMuted = ink.copy(alpha = if (useLightInk) 0.72f else 0.55f)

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
                // dulu binary search ditulis ulang di sini (tiga implementasi di tiga tempat).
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
    // Reading head for the optional lyric glow (only runs while glow is on and lyrics are synced).
    val readingHead = rememberReadingHead(
        slot = lyricSlot,
        position = { livePosState.longValue },
        playing = media.isPlaying,
        enabled = false // blur removed: lyric halo is disabled
    )

    // One-shot glass sweep: retriggers on a new expanded media item, never loops.
    // 0f = band fully off the left edge, 1f = band fully off the right edge, so it enters
    // and exits smoothly instead of popping in/out mid-surface.
    val glassSweep = remember { Animatable(0f) }
    // Dijalankan ulang setiap panel expand dibuka (open berubah ke true), bukan hanya saat lagu berganti.
    LaunchedEffect(media.id, open, glassSweepEnabled, lowPowerMode) {
        glassSweep.snapTo(0f)
        // Reduced-motion mode disables decorative sweeps as well as motion on the main shell.
        // Previously this one-shot shader pass still ran when Android animations were disabled
        // or the app's Low Power option was active.
        if (open && glassSweepEnabled && !lowPowerMode) {
            // Let the expand morph settle first so the sweep never competes with it for frames.
            delay(240L)
            glassSweep.animateTo(
                1f,
                tween(
                    durationMillis = glassSweepDurationMs.coerceIn(500, 2600),
                    easing = androidx.compose.animation.core.CubicBezierEasing(0.35f, 0f, 0.55f, 1f)
                )
            )
        }
    }

    // Outer box: no clip — so drag is never cut
    Box(
        modifier = Modifier
            .width(widthDp.coerceIn(220.dp, (screenWidthDp - 8).coerceAtLeast(220).dp))
            .then(if (minHeightDp != null) Modifier.heightIn(min = minHeightDp) else Modifier)
            .graphicsLayer {
                // Keep the shadow attached to the same scalar as the capsule morph.
                // A fixed 26 dp / high-alpha black shadow remained visible as a dark
                // fringe while the clipped panel contracted into the small pill.
                val morphReveal = openProgress().coerceIn(0f, 1f)
                // Platform elevation shadows are cast outside the source outline. Even at low
                // alpha they can exceed the destination pill, so they exist only while fully open.
                // The close path relies on the clipped, inset glass rim instead of a drop shadow.
                val shadowProgress = if (open) morphReveal else 0f
                this.shape = shape
                clip = false
                shadowElevation = if (open) {
                    (glassConfig.expandedShadow.coerceIn(0f, 1f) * 9f * shadowProgress).dp.toPx()
                } else 0f
                ambientShadowColor = Color.Black.copy(alpha = 0.22f * shadowProgress)
                spotShadowColor = Color.Black.copy(alpha = 0.26f * shadowProgress)
                // Keep the whole surface inside the WRAP_CONTENT overlay window.
                // Drag feedback is a subtle compression; dismiss fades/scales instead
                // of translating beyond the window bounds (which caused edge clipping).
                val dragProgress = (kotlin.math.abs(swipeOffsetX) / size.width.coerceAtLeast(1f)).coerceIn(0f, 1f)
                scaleX = dismissScale.value * (1f - dragProgress * 0.06f)
                scaleY = dismissScale.value * (1f - dragProgress * 0.02f)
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
                                        tween(200, easing = ExpoOut)
                                    ) { swipeOffsetX = value }
                                }
                                launch { dismissAlpha.animateTo(0f, tween(190, easing = ExpoOut)) }
                                launch { dismissScale.animateTo(0.84f, tween(200, easing = ExpoOut)) }
                                delay(200)
                                IslandBus.forceDismissMedia()
                            }
                        } else {
                            scope.launch {
                                androidx.compose.animation.core.Animatable(swipeOffsetX).animateTo(
                                    0f, spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMedium)
                                ) { swipeOffsetX = value }
                                dismissScale.animateTo(1f, spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMedium))
                            }
                        }
                    },
                    onDragCancel = {
                        scope.launch {
                            androidx.compose.animation.core.Animatable(swipeOffsetX).animateTo(
                                0f, spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMedium)
                            ) { swipeOffsetX = value }
                            dismissScale.animateTo(1f, spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMedium))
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
        val glassMorphAlpha: () -> Float = {
            if (open) 1f else closeMotionSurfaceAlpha(openProgress())
        }
        Box(Modifier.fillMaxSize().clip(shape)) {
            // Background and one-shot sweep only. No per-frame bitmap or offscreen surface is
            // created; ModulateAlpha keeps the existing render node and fades it in place.
            Box(
                Modifier.matchParentSize()
                    .graphicsLayer {
                        alpha = glassMorphAlpha().coerceIn(0f, 1f)
                        compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.ModulateAlpha
                    }
                    .background(if (com.faris.island.core.DeviceProfile.staticGlass) Color.Black else Color.Transparent)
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
                            // Puncak memakai nilai penuh (sebelumnya dikali 0,45 sehingga 100% hanya ~45% putih),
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
            if (showAlbumBackground && media.artwork != null && !com.faris.island.core.DeviceProfile.staticGlass) {
                FluidGlassBackdrop(
                    owner = "expanded",
                    art = art,
                    accent = accent,
                    photoAlpha = 0.72f,
                    animate = false,
                    modifier = Modifier.matchParentSize(),
                    opacity = backgroundOpacity,
                    lensStrength = edgeLensStrength,
                    lensCornerDp = cornerRadiusDp.coerceIn(8, 48).toFloat(),
                    frostStrength = glassConfig.frostStrength,
                    waveStrength = 0f,
                    haze = 1f,
                    morphAlpha = glassMorphAlpha
                )
            }

            if (!com.faris.island.core.DeviceProfile.staticGlass) {
                Box(
                    Modifier
                        .matchParentSize()
                        // One alpha encloses both the glass body and its bloom. Applying alpha
                        // only to glassBody left the accent glow hanging behind the compact pill.
                        .graphicsLayer {
                            alpha = glassMorphAlpha().coerceIn(0f, 1f)
                            compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.ModulateAlpha
                        }
                        .glassBody(
                            GlassProfile.EXPANDED, glassConfig, accent, shape, edgeLensStrength,
                            themeMode == "WHITE"
                        )
                        .then(if (lowPowerMode || com.faris.island.core.DeviceProfile.staticGlass) Modifier else Modifier.openBloom(accent, openProgress))
                )
                // Gradasi bawah dengan warna dominan album, hanya untuk panel expanded musik (gaya kapsul landscape).
                // Sebelumnya gradasi ini ada di Modifier.liquidGlass yang tidak pernah dipanggil di portrait.
                Box(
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
                Box(
                    Modifier.matchParentSize().glassEdge(
                        GlassProfile.EXPANDED,
                        cornerRadiusDp.coerceIn(8, 48).toFloat(),
                        morphAlpha = glassMorphAlpha
                    )
                )
            }


            // Layout of 1.4.70 (art | title + lyric, progress bar with times underneath, transport row),
            // keeping every small-detail motion of 1.4.71 (per-element cascade, press halo, heart burst,
            // play/pause ring, cover cross-fade, title/lyric slide, nudges).
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(
                        horizontal = 12.dp,
                        vertical = if (layoutScale < 0.85f) 7.dp else 8.dp
                    )
                    .graphicsLayer {
                        // While swiping away, the content glides a little inside the glass and
                        // fades, so the gesture has depth even though the glass itself stays put.
                        val p = (swipeOffsetX / size.width.coerceAtLeast(1f)).coerceIn(0f, 1f)
                        translationX = swipeOffsetX * 0.22f
                        alpha = 1f - p * 0.55f
                    },
                // At the natural height this equals the 1.4.70 spacing; extra "Tinggi minimum" is shared evenly.
                verticalArrangement = Arrangement.SpaceEvenly,
                horizontalAlignment = Alignment.Start
            ) {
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
                                val enterT = (enter.value / 0.46f).coerceIn(0f, 1f)
                                val enterEase = IosEase.transform(enterT)
                                // The expanded cover stays in its geometrically matching slot until
                                // the real compact cover takes over. This is a complementary hand-off,
                                // not two independently fading copies.
                                alpha = if (open) enterEase else 1f - closeCompactHandoffAlpha(openProgress())
                                if (open) {
                                    val s = 0.78f + 0.22f * enterEase
                                    scaleX = s
                                    scaleY = s
                                    translationY = (1f - enterEase) * 6f * this.density
                                }
                            }
                            .graphicsLayer { val a = artPop.value * artRest.value; scaleX = a; scaleY = a }
                            .clip(RoundedCornerShape(9.dp))
                            .clickable { Controls.openApp(context, media.packageName) }
                    ) {
                        // New cover = a soft cross-fade, never a hard swap.
                        androidx.compose.animation.Crossfade(
                            targetState = media.artwork,
                            animationSpec = tween(360),
                            label = "art"
                        ) { bmp ->
                            if (bmp != null) {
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
                            modifier = Modifier.fillMaxWidth().islandStaggerIn(enter, 1, open, distanceDp = 6f),
                            transitionSpec = {
                                (fadeIn(tween(300, delayMillis = 80)) +
                                    slideInVertically(tween(340, easing = ExpoOut)) { it / 2 }) togetherWith
                                    (fadeOut(tween(160)) + slideOutVertically(tween(240, easing = ExpoOut)) { -it / 2 })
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
                            // Glow always respects intensity slider; lowPower only softens it.
                            val glowAlpha = if (lyricGlowEnabled) (lyricGlowIntensity * 1.15f).coerceIn(0f, 0.85f) else 0f
                            val lyricSize = lyricFontSize.coerceIn(9, 22).sp
                            val lyricWeight = FontWeight(lyricFontWeight.coerceIn(300, 900))
                            AnimatedContent(
                                targetState = lyricText,
                                modifier = Modifier.fillMaxWidth().islandStaggerIn(enter, 2, open, distanceDp = 6f),
                                transitionSpec = {
                                    // A new line rises in from below with a tiny grow; the old one lifts away.
                                    (fadeIn(tween(320, delayMillis = 90)) +
                                        slideInVertically(tween(380, easing = ExpoOut)) { it / 2 } +
                                        scaleIn(tween(380, easing = ExpoOut), initialScale = 0.96f)) togetherWith
                                        (fadeOut(tween(180, easing = ExpoOut)) + slideOutVertically(tween(260, easing = ExpoOut)) { -it / 3 })
                                },
                                label = "lyric"
                            ) { lyricLine ->
                                // Slot TINGGI TETAP + clip: baris lirik dua-baris (atau font pilihan
                                // pengguna) tidak pernah mendorong bar progres/kontrol keluar dari
                                // panel — keluapan hanya terpotong di dalam slotnya sendiri.
                                Box(
                                    Modifier.fillMaxWidth()
                                        .height((lyricFontSize.coerceIn(9, 22) * 2.6f).dp)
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
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    // Optional glow: only the words being read light up (see LyricGlow.kt).
                                    if (glowAlpha > 0.02f && media.isPlaying && open && !com.faris.island.core.DeviceProfile.staticGlass) {
                                        ReadingGlowLine(
                                            text = lyricLine,
                                            color = if (themeMode == "OUTLINE") Color.White else ink,
                                            fontSize = lyricSize,
                                            fontWeight = lyricWeight,
                                            intensity = lyricGlowIntensity,
                                            head = if (lyricSlot.timed && lyricLine == lyricSlot.text) ({ readingHead.value }) else null,
                                            lowPower = lowPowerMode,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                            }
                        } else if (media.artist.isNotBlank()) {
                            androidx.compose.animation.Crossfade(
                                targetState = media.artist,
                                animationSpec = tween(260),
                                modifier = Modifier.islandStaggerIn(enter, 2, open, distanceDp = 6f),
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
                        lowPowerMode = lowPowerMode
                    )
                }

                // Transport row
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(36.dp),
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
                            scope.launch {
                                heartPop.snapTo(if (next) 0.55f else 0.8f)
                                heartPop.animateTo(1f, spring(dampingRatio = if (next) 0.35f else 0.6f, stiffness = Spring.StiffnessMedium))
                            }
                            if (next) {
                                scope.launch {
                                    heartBurst.snapTo(0f)
                                    heartBurst.animateTo(1f, tween(620, easing = ExpoOut))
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
                            .size(34.dp)
                            .islandStaggerIn(enter, 4, open, distanceDp = 8f, fromScale = 0.5f)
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
                                (fadeIn(tween(150, delayMillis = 40)) +
                                    scaleIn(spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium), initialScale = 0.3f)) togetherWith
                                    (fadeOut(tween(100)) + scaleOut(tween(120), targetScale = 0.3f))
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
                                    .graphicsLayer { scaleX = heartPop.value; scaleY = heartPop.value }
                            )
                        }
                    }
                    PressIconButton(
                        onClick = {
                            tick()
                            Controls.prev()
                            scope.launch {
                                prevNudge.snapTo(0f)
                                prevNudge.animateTo(-7f, tween(70))
                                prevNudge.animateTo(0f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium))
                            }
                        },
                        haloColor = ink.copy(alpha = 0.16f),
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .glassControl(ink)
                            .islandStaggerIn(enter, 5, open, distanceDp = 8f, fromScale = 0.5f)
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
                            .size(40.dp)
                            .islandStaggerIn(enter, 6, open, distanceDp = 8f, fromScale = 0.5f)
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
                                (fadeIn(tween(180, delayMillis = 50)) +
                                    scaleIn(spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMedium), initialScale = 0.4f)) togetherWith
                                    (fadeOut(tween(110)) + scaleOut(tween(130), targetScale = 0.4f))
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
                                    .graphicsLayer { scaleX = playBump.value; scaleY = playBump.value }
                            )
                        }
                    }
                    PressIconButton(
                        onClick = {
                            tick()
                            Controls.next()
                            scope.launch {
                                nextNudge.snapTo(0f)
                                nextNudge.animateTo(7f, tween(70))
                                nextNudge.animateTo(0f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium))
                            }
                        },
                        haloColor = ink.copy(alpha = 0.16f),
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .glassControl(ink)
                            .islandStaggerIn(enter, 7, open, distanceDp = 8f, fromScale = 0.5f)
                    ) {
                        Icon(
                            Icons.Rounded.SkipNext, null, tint = ink,
                            modifier = Modifier.size(24.dp).graphicsLayer { translationX = nextNudge.value * this.density }
                        )
                    }
                    // Repeat this song: the slot to the right of "next".
                    RepeatOneButton(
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
 *  - cascades in with the other controls (stagger), jelly press scale and halo (PressIconButton)
 *  - on toggle: a full icon turn, a springy pop, three orbiting dots and a ring that pings outward
 *  - when on: a soft accent disc behind the icon, a dot underneath, and the icon at full strength
 *  - each time the song loops back to the start, a short ring pulse confirms the repeat
 */
@Composable
private fun RepeatOneButton(
    ink: Color,
    accent: Color,
    durationMs: Long,
    livePosState: LongState,
    enter: Animatable<Float, AnimationVector1D>,
    open: Boolean,
    onTick: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val on by Controls.repeatOne.collectAsState()
    val spin = remember { Animatable(0f) }
    val pop = remember { Animatable(1f) }
    val ring = remember { Animatable(1f) }
    val loopPulse = remember { Animatable(0f) }
    val disc = animateFloatAsState(
        targetValue = if (on) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMediumLow),
        label = "repeat-disc"
    )
    val dot = animateFloatAsState(
        targetValue = if (on) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium),
        label = "repeat-dot"
    )
    val strength = animateFloatAsState(
        targetValue = if (on) 1f else 0.55f,
        animationSpec = tween(220),
        label = "repeat-strength"
    )

    // Loop detection: only watched while repeat is on, and only reads a value that already ticks.
    LaunchedEffect(on, durationMs) {
        if (!on || durationMs <= 0L) return@LaunchedEffect
        var prev = livePosState.longValue
        snapshotFlow { livePosState.longValue }.collect { cur ->
            if (cur < prev && prev > durationMs * 0.75f && cur < durationMs * 0.25f) {
                loopPulse.snapTo(1f)
                loopPulse.animateTo(0f, tween(720, easing = ExpoOut))
            }
            prev = cur
        }
    }

    PressIconButton(
        onClick = {
            onTick()
            val next = !on
            Controls.setRepeatOne(next)
            scope.launch { spin.snapTo(0f); spin.animateTo(1f, tween(640, easing = ExpoOut)) }
            scope.launch {
                pop.snapTo(if (next) 0.55f else 0.8f)
                pop.animateTo(1f, spring(dampingRatio = if (next) 0.35f else 0.6f, stiffness = Spring.StiffnessMedium))
            }
            if (next) scope.launch { ring.snapTo(0f); ring.animateTo(1f, tween(620, easing = ExpoOut)) }
            Toast.makeText(
                context,
                if (next) "Ulangi lagu ini: aktif" else "Ulangi lagu ini: mati",
                Toast.LENGTH_SHORT
            ).show()
        },
        haloColor = ink.copy(alpha = 0.16f),
        modifier = Modifier
            .size(34.dp)
            .islandStaggerIn(enter, 7, open, distanceDp = 8f, fromScale = 0.5f)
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
                (fadeIn(tween(150, delayMillis = 40)) +
                    scaleIn(spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium), initialScale = 0.3f)) togetherWith
                    (fadeOut(tween(100)) + scaleOut(tween(120), targetScale = 0.3f))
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
                    .graphicsLayer {
                        val sc = pop.value
                        scaleX = sc
                        scaleY = sc
                        rotationZ = spin.value * 360f
                    }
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
    enter: Animatable<Float, AnimationVector1D>,
    staggerIndex: Int,
    open: Boolean,
    onTick: () -> Unit,
    lowPowerMode: Boolean = false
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
    val progressState = remember(media.id, duration) {
        derivedStateOf { (shownPosState.value.toFloat() / duration.toFloat()).coerceIn(0f, 1f) }
    }
    val thumbAnim = animateFloatAsState(
        if (scrubbing) 6f else if (media.isPlaying) 3f else 4.6f,
        spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium), label = "thumb"
    )
    val trackAnim = animateFloatAsState(
        if (scrubbing) 4f else 2.5f,
        spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMedium), label = "track"
    )
    val tapBump = remember { Animatable(0f) }
    val textColor = if (outline) OutlineTextFill else ink
    // Glowing wave on the filled bar (One UI-style). Phase is fixed (no clock). The amplitude eases
    // in on play and settles flat on pause, so pausing is a calm settle instead of the wave snapping
    // off. Skipped entirely on static/low-end render.
    val waveAmp by animateFloatAsState(
        if (media.isPlaying && !lowPowerMode && !com.faris.island.core.DeviceProfile.staticGlass) 1f else 0f,
        spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessLow),
        label = "wave-amp"
    )
    Column(
        Modifier.fillMaxWidth().islandStaggerIn(enter, staggerIndex, open, distanceDp = 6f),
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
                        // titik ini (dulu tulis langsung ke MutableLongState lokal).
                        PlaybackClock.seek(target)
                        scope.launch {
                            tapBump.snapTo(1f)
                            tapBump.animateTo(0f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium))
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
                        },
                        onDragCancel = { scrub = -1f }
                    )
                }
                .drawBehind {
                    val h = trackAnim.value.dp.toPx()
                    val cy = size.height / 2f
                    val corner = CornerRadius(h / 2f)
                    drawRoundRect(ink.copy(0.14f), Offset(0f, cy - h / 2f), Size(size.width, h), corner)
                    val x = size.width * progressState.value
                    if (scrubbing && waveAmp < 0.05f) {
                        // Scrub feedback while the wave is still asleep (paused state).
                        drawRoundRect(ink.copy(0.18f), Offset(0f, cy - h), Size(x, h * 2f), CornerRadius(h))
                    }
                    drawRoundRect(ink.copy(0.9f), Offset(0f, cy - h / 2f), Size(x, h), corner)
                    if (waveAmp > 0.02f && x > 2f) {
                        // Living wave riding the filled bar: soft halo pass, then the bright crest,
                        // plus a breathing glow right at the playhead. All drawn, never recomposed.
                        val lambda = (size.width / 2.6f).coerceAtLeast(60f)
                        val amp = waveAmp * 2.1f.dp.toPx()
                        val phaseRad = 0f
                        drawSineBand(0f, x, cy, amp, lambda, phaseRad, ink.copy(alpha = 0.16f * waveAmp), 4.6f.dp.toPx())
                        drawSineBand(0f, x, cy, amp, lambda, phaseRad, ink.copy(alpha = 0.42f * waveAmp), 2.0f.dp.toPx())
                        val breathe = 0.6f + 0.4f * sin(phaseRad)
                        drawCircle(ink.copy(alpha = 0.20f * waveAmp * breathe), radius = h * 2.4f, center = Offset(x, cy))
                    }
                    val r = (thumbAnim.value + tapBump.value * 2.4f).dp.toPx()
                    drawCircle(ink, r, Offset(x.coerceIn(r, (size.width - r).coerceAtLeast(r)), cy))
                }
        )
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            OutlinedText(shownText, color = textColor, outlineEnabled = outline,
                contrastAssist = !outline, outlineWidth = 1.4.dp, fontSize = 9.5.sp,
                fontWeight = FontWeight.Medium, tabularNumbers = true)
            OutlinedText(durationText, color = textColor, outlineEnabled = outline,
                contrastAssist = !outline, outlineWidth = 1.4.dp, fontSize = 9.5.sp,
                fontWeight = FontWeight.Medium, tabularNumbers = true)
        }
    }
}

/**
 * One glowing wave segment from [x0] to [x1] along [cy] (used by the music progress bar while
 * playing). Draw-phase helper: no state, no allocation beyond one path per pass.
 */
private fun DrawScope.drawSineBand(
    x0: Float,
    x1: Float,
    cy: Float,
    amp: Float,
    lambda: Float,
    phase: Float,
    color: Color,
    strokePx: Float
) {
    if (x1 <= x0 || amp <= 0f) return
    val path = Path()
    val step = 6f
    var x = x0
    path.moveTo(x, cy + amp * sin(2f * PI.toFloat() * x / lambda + phase))
    while (x < x1) {
        x = (x + step).coerceAtMost(x1)
        path.lineTo(x, cy + amp * sin(2f * PI.toFloat() * x / lambda + phase))
    }
    drawPath(path, color, style = Stroke(width = strokePx, cap = StrokeCap.Round))
}

object LikedTracks {
    private val mem = mutableSetOf<String>()
    private var prefs: android.content.SharedPreferences? = null

    /** Dilepas saat expanded ditutup; init() memuat ulang dari SharedPreferences saat dibuka lagi. */
    @Synchronized
    fun release() {
        mem.clear()
        prefs = null
    }

    @Synchronized
    fun init(context: android.content.Context) {
        if (prefs != null) return
        prefs = context.applicationContext.getSharedPreferences("liked_tracks", android.content.Context.MODE_PRIVATE)
        prefs?.getStringSet("ids", emptySet())?.let { mem.addAll(it) }
    }

    private fun key(id: String, title: String, artist: String) =
        "${id.trim()}|${title.trim().lowercase()}|${artist.trim().lowercase()}"

    fun isLiked(id: String, title: String, artist: String): Boolean =
        key(id, title, artist) in mem

    fun setLiked(id: String, title: String, artist: String, liked: Boolean) {
        val k = key(id, title, artist)
        if (liked) {
            mem.add(k)
        } else {
            mem.remove(k)
        }
        prefs?.edit()?.putStringSet("ids", HashSet(mem))?.apply()
    }
}



private fun formatTime(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    return "%d:%02d".format(s / 60, s % 60)
}
