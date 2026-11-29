package com.faris.island.island

import com.faris.island.island.motion.MotionBlurMath

import androidx.compose.ui.draw.drawWithContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.setValue
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.delay
import android.os.SystemClock
import com.faris.island.util.IslandDiagnostics
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.zIndex
import androidx.compose.runtime.State
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.unit.dp
import com.faris.island.core.Controls
import com.faris.island.core.IslandActivity
import com.faris.island.core.IslandBus
import com.faris.island.core.IslandState
import com.faris.island.core.CutoutProfile
import com.faris.island.core.CutoutType
import com.faris.island.core.IslandUiState
import com.faris.island.core.TapAction
import com.faris.island.data.IslandSettings
import com.faris.island.data.AnimationOption
import com.faris.island.island.motion.motionBlurGpu
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import kotlin.math.roundToInt
import kotlin.math.abs

/**
 * Layered island renderer. The capsule anchor, expanded panel, and notification
 * banner have separate positioning/animation channels. Expanded progress controls
 * only the capsule visibility and panel reveal; it never changes capsule geometry.
 */
@Composable
fun IslandRoot(
    state: IslandUiState,
    settings: IslandSettings,
    topOffsetDp: Int = 0,
    onExpand: () -> Unit,
    onCollapse: () -> Unit,
    onOutsideTap: () -> Unit,
    measuredScreenWidthDp: Int = 0
) {
    val islandState = state.islandState
    val context = LocalContext.current
    // System "Remove animations" (animator scale 0) switches off the decorative cascade/bloom as well.
    val systemAnimationsOff = remember {
        android.provider.Settings.Global.getFloat(context.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    val reducedMotion = settings.lowPowerMode || systemAnimationsOff
    // Landscape + game in front: banners draw as compact banners. Derived on every frame of change, never stored,
    // so portrait (or leaving the game) restores the user's own banner setting automatically.
    val gameActive by com.faris.island.core.GameMode.active.collectAsState()
    val landscapeNow by com.faris.island.core.GameMode.landscapeState.collectAsState()
    val compactBanners = settings.compactBanner || gameActive
    // Low-end mode forces the white palette (it is lighter to draw and reads well on the static glass).
    // The saved choice is not changed, so turning low-end off brings the chosen theme back.
    val islandThemeName = if (settings.lowEndMode) "WHITE" else settings.islandTheme.name
    // Entering Low-End releases Premium GPU effects and the entire secondary artwork cache.
    // WhatsApp/avatar and music art are drawn from their already-bounded activity-owned source bitmaps.
    LaunchedEffect(settings.lowEndMode) {
        // Apply the renderer state before notifying the media listener, so every decode started
        // by the listener sees the correct bitmap limit and shader policy.
        com.faris.island.core.DeviceProfile.setLowEnd(settings.lowEndMode)
        com.faris.island.core.DeviceProfile.applyStaticGlass(settings.lowEndMode)
        // The listener drops its Premium artwork copy or rebuilds it at the Low-End bound.
        // Old UI frames are allowed to finish before their bitmap references become collectible.
        com.faris.island.service.WhatsAppNotificationListener.onLowEndModeChanged(settings.lowEndMode)
        if (settings.lowEndMode) {
            com.faris.island.service.WhatsAppNotificationListener.onTrimMemory()
            IslandDiagnostics.recordLazy("LOW_END_CACHE_TRIM") { "reason=low_end_enabled" }
        } else {
            IslandDiagnostics.recordLazy("LOW_END_CACHE_TRIM") { "reason=low_end_disabled" }
        }
    }
    SideEffect {
        GlassTuning.sheenStrength = settings.sheenStrength
        GlassTuning.edgeHighlight = settings.glassConfig.edgeHighlight
        GlassTuning.profileSheenExpanded = settings.profileSheenExpanded
        GlassTuning.profileSheenBanner = settings.profileSheenBanner
        // Low-End is an explicit visual/resource mode: only its own toggle may replace
        // the normal convex mirror lens with the shader-free static surfaces. Low Power
        // and Android Battery Saver may reduce motion, but must not silently remove glass.
        com.faris.island.core.DeviceProfile.setLowEnd(settings.lowEndMode)
        com.faris.island.core.DeviceProfile.applyStaticGlass(settings.lowEndMode)
        // The in-app Low Power switch must reach the same central clock budget as Android's
        // Battery Saver. It changes ambient refresh cadence only; the selected glass renderer
        // and all core media / WhatsApp interactions remain intact.
        com.faris.island.core.DeviceProfile.setUserLowPowerMode(settings.lowPowerMode)
        GlassTuning.lowEnd = if (settings.lowEndMode) 1 else 0
        GlassTuning.glassSurfaceOpacity = settings.glassSurfaceOpacity
    }
    // One gesture dispatcher for every state (compact, banner, expanded layer), so the Tap /
    // Double tap / Long press settings always apply. "Expand" means the right thing for the
    // context (banner media, WhatsApp stack, or the normal expand). Play/pause and next only make
    // sense for music, so they fall back to "expand" on chat/call capsules.
    // Keep the gesture dispatcher stable across ordinary recompositions. The latest state and
    // callbacks are read through updated-state holders, so this does not capture stale closures.
    val latestIslandState by rememberUpdatedState(state)
    val latestOnExpand by rememberUpdatedState(onExpand)
    val runGesture: (TapAction, IslandActivity, Boolean) -> Unit = remember(context) {
        { action: TapAction, activity: IslandActivity, inBanner: Boolean ->
            val effective = if (activity !is IslandActivity.Media &&
                (action == TapAction.PLAY_PAUSE || action == TapAction.NEXT_TRACK)) TapAction.EXPAND else action
            if (effective == TapAction.EXPAND) {
                // STAGE170 routing (clarified):
                // - Music actually PLAYING: the capsule ALWAYS opens the music expand, even when
                //   unread banners are queued — never the message replay. The side indicator is
                //   the way to reach the saved/unanswered messages while music plays.
                // - No music playing: both the capsule and the indicator show the queued
                //   unanswered messages (replay). A paused capsule gives way to the unread
                //   banners, same as the stage163 rule.
                val mediaWaiting = latestIslandState.pendingMedia != null
                val musicPlaying = latestIslandState.pendingMedia?.isPlaying == true ||
                    (latestIslandState.current as? IslandActivity.Media)?.isPlaying == true
                when (TapRouting.resolve(
                    musicPlaying = musicPlaying,
                    mediaWaiting = mediaWaiting,
                    hasQueuedWhatsApp = latestIslandState.whatsAppItems.isNotEmpty(),
                    activityIsCall = activity is IslandActivity.Call,
                    activityIsWhatsApp = activity is IslandActivity.WhatsApp
                )) {
                    TapRouting.Route.EXPAND_MEDIA_FROM_BANNER -> IslandBus.expandMediaFromBanner()
                    TapRouting.Route.EXPAND -> latestOnExpand()
                    TapRouting.Route.REPLAY_WHATSAPP -> IslandBus.startWhatsAppReplay()
                    TapRouting.Route.OPEN_WHATSAPP -> handleTap(TapAction.OPEN_APP, activity, latestOnExpand, context)
                }
            } else {
                handleTap(effective, activity, latestOnExpand, context)
            }
        }
    }
    val hasDoubleTap = settings.doubleTapAction != TapAction.NOTHING
    val hasLongPress = settings.longPressAction != TapAction.NOTHING
    val current = state.current
    val pendingMedia = state.pendingMedia
    // Respect the detected cutout type instead of treating every detected cutout as
    // a waterdrop. Manual sharp-notch mode remains an explicit override.
    val useWaterDropShape = !settings.iphoneNotchEnabled && (
        settings.sharpNotch || state.cutout.type == CutoutType.WATERDROP
        )

    // Target progress: 0 compact/banner, 1 expanded
    val targetProgress = when (islandState) {
        IslandState.EXPANDED -> 1f
        else -> 0f
    }

    val progress = remember { Animatable(0f) }
    // Gooey merge during the capsule morph (Android 12+, not in low-end mode). See Metaball.kt.
    val metaballCache = remember { com.faris.island.island.motion.Metaball.EffectCache() }
    // Diagnostic samples are intentionally throttled: enough to identify geometry jumps
    // without turning the in-app recorder into a source of animation jank.
    // Banner has its own entrance channel; it never participates in the capsule morph.
    val bannerOffsetY = remember { Animatable(-34f) }
    // Resolve the current WhatsApp notification identity before effects use it.
    val bannerKey = (current as? IslandActivity.WhatsApp)?.id
    // Auto-expire only the visible banner. The queued notifications remain in IslandBus,
    // and the capsule geometry is untouched; the side indicator becomes the entry point.
    LaunchedEffect(islandState, bannerKey, settings.whatsAppBannerMs, state.replayMode) {
        if (!state.replayMode && islandState == IslandState.BANNER && current is IslandActivity.WhatsApp) {
            val timeoutMs = settings.whatsAppBannerMs.coerceIn(1500, 10000).toLong()
            // Quick-reply is an active interaction: pause expiry while the input is open.
            // Once the user closes/sends the reply, grant the banner a fresh timeout.
            while (IslandBus.state.value.islandState == IslandState.BANNER &&
                (IslandBus.state.value.current as? IslandActivity.WhatsApp)?.id == bannerKey) {
                // Event, not polling: suspend until the quick-reply editor closes.
                if (IslandBus.replyOpen) IslandBus.replyOpenState.first { !it }
                // Pesan sedang dibaca penuh: timer tidak berjalan sampai pembacaan selesai.
                if (IslandBus.bannerReading) IslandBus.bannerReadingFlow.first { !it }
                if (IslandBus.state.value.islandState != IslandState.BANNER ||
                    (IslandBus.state.value.current as? IslandActivity.WhatsApp)?.id != bannerKey) break
                delay(timeoutMs)
                if (IslandBus.replyOpen || IslandBus.bannerReading) continue
                if (IslandBus.state.value.islandState == IslandState.BANNER &&
                    (IslandBus.state.value.current as? IslandActivity.WhatsApp)?.id == bannerKey) {
                    IslandBus.collapseWhatsAppBanner()
                }
                break
            }
        }
    }

    // ---- Banner exit ----
    // The BANNER branch is removed the moment the state flips, so a banner that merely times out
    // (collapses to the side indicator) used to vanish in one frame. We keep a lightweight copy
    // for ~220 ms and fade/lift it. Dismissed or opened chats are NOT replayed: their own
    // swipe/open motion already ran, and a ghost at the centre would look like a glitch.
    val bannerHold = remember { BannerHold() }
    if (islandState == IslandState.BANNER && current is IslandActivity.WhatsApp) bannerHold.last = current
    var exitingBanner by remember { mutableStateOf<IslandActivity.WhatsApp?>(null) }
    val bannerExit = remember { Animatable(0f) }
    LaunchedEffect(islandState) {
        if (islandState == IslandState.BANNER) { exitingBanner = null; bannerHold.skipExit = false; return@LaunchedEffect }
        val last = bannerHold.last ?: return@LaunchedEffect
        bannerHold.last = null
        // A swipe-up already played the identical tuck animation on the live banner. Replaying it
        // here put a second, paler copy back at full opacity = the "faint white box" on dismiss.
        val alreadyTucked = bannerHold.skipExit
        bannerHold.skipExit = false
        val stillQueued = IslandBus.state.value.whatsAppItems.any { it.id == last.id }
        if (islandState == IslandState.COMPACT && stillQueued && !reducedMotion && !alreadyTucked) {
            try {
                exitingBanner = last
                bannerExit.snapTo(0f)
                // Same curve + endpoints as the swipe-up tuck (see IslandMotion.kt).
                bannerExit.animateTo(1f, tween(
                    (BANNER_TUCK_MS / settings.animationSpeed.coerceIn(0.05f, 2f)).toInt().coerceIn(200, if (settings.animationSpeed < 0.5f) 8000 else 700),
                    easing = BannerTuckEasing))
            } finally {
                exitingBanner = null
            }
        }
    }

    // Banner entrance only when entering BANNER (or switching WA id).
    // Do NOT depend on media metadata updates — that caused stutter.
    LaunchedEffect(islandState, bannerKey, settings.animationSpeed, settings.expandStyle, settings.elasticity) {
        if (islandState == IslandState.BANNER) {
            bannerOffsetY.snapTo(-26f)
            bannerOffsetY.animateTo(0f, if (reducedMotion) islandSpring(settings, false) else bannerEnterSpring())
        } else {
            // Instant reset when leaving banner — no reverse animation that fights morph.
            bannerOffsetY.snapTo(0f)
        }
    }
    // Keep the latest motion preferences without restarting an in-flight transition.
    // Re-keying this effect on every settings change cancelled and recreated the
    // animation coroutine, which could discard velocity and produce a tiny hitch.
    val latestSettings by rememberUpdatedState(settings)
    // One transition owner only. Animatable retargets from its current value when
    // the destination changes, preserving a continuous transition under rapid taps.
    LaunchedEffect(targetProgress) {
        if (targetProgress == 1f && progress.value < 0.001f) {
            // Single-frame pre-roll: enough for layout/window resize to settle, but short
            // enough that a tap feels instant. Two frames (~32 ms) felt laggy on expand.
            withFrameNanos { }
        }
        if (abs(progress.value - targetProgress) > 0.001f) {
            // Same spring for open and close (reference: one islandSpring for both directions).
            val spec = islandMorphSpring(latestSettings, opening = targetProgress == 1f)
            progress.animateTo(targetProgress, spec)
        }
        // Spring overshoot can leave a tiny residue; land exactly on the target.
        if (progress.value != targetProgress) progress.snapTo(targetProgress)
    }

    // Appearance scale: pop-in when leaving HIDDEN
    val appear = remember { Animatable(0f) }
    // UNIFIED MOTION: the close choreography keeps painting after the bus state has already
    // flipped (AI closed with music restores COMPACT; AI closed with nothing restores HIDDEN).
    // panelKeep must therefore exist BEFORE the visibility gate, so the tree stays composed
    // until the morph has fully settled and the final frame lands on the true endpoint.
    var panelKeep by remember { mutableStateOf(false) }
    val hasActiveContent = islandState != IslandState.HIDDEN && current != null
    val showIdleNotch = settings.iphoneNotchEnabled && !settings.hideNotchWhenIdle && islandState == IslandState.HIDDEN
    val isVisible = hasActiveContent || showIdleNotch || panelKeep
    LaunchedEffect(isVisible) {
        if (isVisible) {
            appear.snapTo(0.88f)
            appear.animateTo(1f, islandSpring(settings, false))
        } else {
            appear.snapTo(0f)
        }
    }

    if (!isVisible) return

    // Keep the physical capsule anchor fixed for every state. The previous code
    // translated the entire root by expandedOffsetY, moving the capsule together
    // with the expanding card. Expanded content now grows from the same top anchor.
    // progress is animated every frame. Reading it here would recompose this whole tree on
    // every frame of the morph (the main cause of choppy open/close). Composition only sees
    // the three boolean thresholds below; the per-frame values are read in graphicsLayer.
    // The panel is composed as soon as the state flips to EXPANDED (still invisible: progress is 0, so its
    // alpha is 0), not one frame after the spring has started. Composing the heavy card INSIDE the
    // running spring made the first frames jump (log: progress 0.000 -> 0.309 in one step); now the
    // composition, the shader compile and the window resize all land before the animation clock starts.
    // The panel stays composed for a moment after closing, so the spring overshoot around 0 cannot remove
    // and re-add it (that was the double blink). It is released only once the close has settled.
    // Unified Animation Controller hand-off: an expanded panel that is closing keeps its own
    // activity + geometry (captured in [IslandMotionController.outgoing]) so the incoming
    // surface never pops into the shell mid-choreography (the "AI panel closes -> Music
    // Expanded appears first -> then it closes" bug). The controller's closing flag lets
    // delayed events (banner raise, window settle) wait for the real end instead of a guess.
    LaunchedEffect(islandState) {
        if (islandState == IslandState.EXPANDED) {
            // A new expanded panel takes over (fresh open, or a reversal of an unfinished
            // close): drop the stale close coordination before composing the new host.
            com.faris.island.core.IslandMotionController.endClose()
            // Reserve the expanded host before the first morph frame.
            panelKeep = true
        } else if (panelKeep || com.faris.island.core.IslandMotionController.outgoing != null) {
            // Keep the panel and its GL surface alive until Animatable has COMPLETED
            // the close, including its final snapTo(target). A value-only threshold is
            // not sufficient for the Jelly spring: it can cross zero, briefly rebound
            // above 0.001, and make panelShown remove/re-add the whole glass subtree.
            // That teardown/recreation is the single-frame flash seen at the capsule.
            // Waiting for both idle + the exact compact endpoint also handles INSTANT
            // motion and retargeting without a guessed post-animation delay.
            com.faris.island.core.IslandMotionController.beginClose()
            val stamp = com.faris.island.core.IslandMotionController.currentStamp()
            try {
                snapshotFlow { progress.isRunning to progress.value }
                    .first { (running, value) -> !running && value <= 0.001f }
            } finally {
                panelKeep = false
                // Stamp-checked release: a newer transition (re-open) has bumped the stamp,
                // so an expired close callback can never clear the newer snapshot.
                com.faris.island.core.IslandMotionController.releaseOutgoing(stamp)
                // Expanded sudah benar-benar tertutup: bongkar data hati lokal yang hanya dipakai panel.
                // Dilewati bila panel dibuka lagi (close dibatalkan).
                if (com.faris.island.core.IslandBus.state.value.islandState != IslandState.EXPANDED) {
                    LikedTracks.release()
                }
            }
        }
    }
    val panelShown by remember(islandState) {
        derivedStateOf { panelKeep || islandState == IslandState.EXPANDED || progress.value.coerceIn(0f, 1f) > 0.001f }
    }
    // STAGE PERF: `hostWide` adalah derivedStateOf yang identik dengan `panelShown` (dievaluasi
    // per frame morph dua kali). Kini keduanya satu derived state yang sama.
    val hostWide = panelShown
    // During opening, remove the compact copy after its fade-out. During closing,
    // compose it earlier (at zero alpha) so its exact artwork/visualizer slots can
    // receive the expanded content without a one-frame pop.
    val capsuleFading by remember(islandState) {
        derivedStateOf {
            val p = progress.value.coerceIn(0f, 1f)
            if (islandState == IslandState.EXPANDED) p < 0.35f else p < 0.90f
        }
    }
    // A notification banner must never animate the capsule itself. Read the
    // animated appearance value in the layer phase (below), not during composition;
    // reading Animatable.value here invalidated the entire island tree on every frame.
    val isBannerState = islandState == IslandState.BANNER

    // --- Size morph (lerp compact ↔ expanded) ---
    val density = context.resources.displayMetrics.density
    val screenW = (measuredScreenWidthDp.takeIf { it > 0 }
        ?: (context.resources.displayMetrics.widthPixels / density).roundToInt()).coerceAtLeast(240)
    // Notch size for the chosen cutout profile (AUTO follows what the screen reports).
    val notchSize = CutoutProfile.resolve(
        settings.cutoutProfile,
        state.cutout,
        density,
        settings.iphoneNotchWidth,
        settings.iphoneNotchHeight
    )
    val compactW = notchSize.first.dp.coerceIn(88.dp, 480.dp)
    // Game capsule is bounded by the real display width. This matters on narrow landscape
    // displays and prevents a user-configured width from extending beyond the overlay lane.
    val gameMediaForLayout = if (gameActive) pendingMedia ?: (current as? IslandActivity.Media) else null
    // Shared with the drawing and touch windows so the top-attached Notch is never
    // clipped or given a narrower hit region than its visible silhouette.
    // Indikator notifikasi mengikuti lebar capsule yang sedang tampil (game atau potret).
    val capsuleWTarget = if (gameActive) {
        GameCapsuleSizing.widthFor(gameMediaForLayout, settings.gameCapsuleWidth, screenW).dp
    } else compactW
    // Lyric-driven width changes animate through a spring instead of resizing in one frame.
    // This is a single Compose animation value: no timer or background worker is added.
    val capsuleW by animateDpAsState(
        targetValue = capsuleWTarget,
        // Tanpa pantulan (damping 1.0): lebar naik atau turun mulus, tidak melewati target lalu kembali.
        animationSpec = spring(dampingRatio = 1f, stiffness = 420f),
        label = "gameCapsuleWidth",
    )
    // Indikator notifikasi mengikuti lebar capsule yang sedang tampil (game atau potret).
    // Harus setelah `capsuleW` dideklarasikan (sebelumnya dipakai di atasnya: unresolved reference).
    val indicatorBaseW = if (gameActive) capsuleW else compactW
    // Game capsule height is independent from the camera cutout and can be adjusted in settings.
    val compactHTarget = if (gameActive) {
        GameCapsuleSizing.compactHeightDp(settings.gameCapsuleHeight).dp
    } else notchSize.second.dp.coerceIn(24.dp, 64.dp)
    val compactH by animateDpAsState(
        targetValue = compactHTarget,
        animationSpec = spring(dampingRatio = 0.88f, stiffness = 620f),
        label = "gameCapsuleHeight",
    )
    // Default expanded width remains unchanged outside Game Mode.
    val expandedW = settings.expandedWidth
        .dp
        .coerceIn(180.dp, screenW.coerceAtLeast(180).dp)
    // Indikator notifikasi: di mode game ukurannya = foto album kapsul; di potret tetap 20 dp.
    // Mode game: indikator sama besar dengan foto album bulat di kapsul compact (helper yang sama).
    // Indikator selalu 20 dp (potret dan landscape).
    val notifDot = 20.dp
    // Landscape: banner menempel ke tepi atas (kapsul potret tidak ada, jadi tidak ada jarak kapsul + 8 dp).
    val bannerTopGap = if (landscapeNow) 0.dp else compactH + 8.dp
    // Keep the capsule and its external WhatsApp bubble inside the display bounds.
    val maxHorizontalOffset = ((screenW.dp - maxOf(compactW, capsuleW)) / 2f - 28.dp).coerceAtLeast(0.dp)
    // Off-centre punch holes: the capsule is moved onto the real cutout, then the user's own X offset is added.
    val cutoutShiftDp = CutoutProfile.autoShiftDp(settings.cutoutProfile, state.cutout, screenW)
    // Game layout is physically centered on the landscape display; punch-hole and user
    // portrait calibration offsets must not pull the game capsule away from screen center.
    val horizontalOffset = if (gameActive) 0.dp else
        (settings.offsetX + cutoutShiftDp).dp.coerceIn(-maxHorizontalOffset, maxHorizontalOffset)
    // The media card never goes below the height its layout needs (art row, lyric line, progress
    // row); "Tinggi minimum" can only make it taller. Extra height is spread evenly inside the card.
    val mediaMinH = if (current is IslandActivity.Media) {
        mediaCardMinHeightDp(settings.showLyrics, settings.lyricFontSize).dp
    } else 0.dp
    val configuredExpandedH = maxOf(
        if (settings.expandedMinHeight > 0) settings.expandedMinHeight.dp else 118.dp,
        mediaMinH
    )
    // Lyrics may wrap to two lines; reserve the extra line so the card grows instead of squashing.
    // (The media card's own minimum height already reserves the second lyric line.)
    val lyricExtraH = 0.dp
    val stackItems = remember(state.current, state.whatsAppItems) { state.stackItems() }
    // AI chat card: content-sized. Before the first measurement a
    // 400 dp estimate is used; the cap keeps the card inside the fixed draw window.
    val aiMode = current is IslandActivity.Ai
    val aiMeasuredH = if (state.aiPanelHeightDp > 0) state.aiPanelHeightDp.dp else 400.dp
    val gameMediaMode = gameActive && (pendingMedia != null || current is IslandActivity.Media)
    val gamePanelHeightTarget = GameCapsuleSizing.expandedHeightDp(settings.gameCapsuleHeight).dp
    val gamePanelHeight by animateDpAsState(
        targetValue = gamePanelHeightTarget,
        animationSpec = spring(dampingRatio = 0.88f, stiffness = 560f),
        label = "gameExpandedHeight",
    )
    val gamePanelWidthTarget = GameCapsuleSizing.expandedWidthDp(settings.gameCapsuleWidth, screenW).dp
    val gamePanelWidth by animateDpAsState(
        targetValue = gamePanelWidthTarget,
        animationSpec = spring(dampingRatio = 0.88f, stiffness = 560f),
        label = "gameExpandedWidth",
    )
    val gameExpandedOffset by animateDpAsState(
        targetValue = GameCapsuleSizing.expandedOffsetDp(settings.expandedOffsetY).dp,
        animationSpec = spring(dampingRatio = 0.90f, stiffness = 700f),
        label = "gameExpandedOffset",
    )
    val expandedH = if (aiMode) {
        // AI is a reading surface, so it gets its own near-full-height budget.
        // Reserve the capsule anchor, user Y offset and a small bottom safety margin.
        // STAGE 72: the cap is now the ONE shared WindowTuning.aiPanelCapDp — the same number
        // the panel itself and the touch window use, so a stretched panel can never put its
        // chip row outside the touchable surface again.
        val aiCapDp = com.faris.island.core.WindowTuning.aiPanelCapDp(
            LocalConfiguration.current.screenHeightDp.toFloat(),
            compactH.value,
            settings.expandedOffsetY.toFloat()
        ).dp
        // STAGE 70: the user-set minimum height ("Tinggi minimum panel AI") guarantees the chat
        // is comfortably readable from the first frame; taller content still grows to fit.
        maxOf(configuredExpandedH, aiMeasuredH, settings.aiPanelMinHeight.coerceAtLeast(320).dp).coerceAtMost(aiCapDp)
    } else if (gameMediaMode) {
        // Game panel size is linked to its compact capsule settings, not the generic tall media card.
        gamePanelHeight
    } else configuredExpandedH + lyricExtraH
    LaunchedEffect(islandState, capsuleWTarget, compactHTarget, gamePanelWidthTarget, gamePanelHeightTarget, horizontalOffset, settings.expandedOffsetY) {
        IslandDiagnostics.recordLazy("ISLAND_GEOMETRY") { "state=$islandState compact=${capsuleWTarget.value}x${compactHTarget.value}dp expanded=${gamePanelWidthTarget.value}x${gamePanelHeightTarget.value}dp xOffset=${horizontalOffset.value}dp expandedOffsetY=${GameCapsuleSizing.expandedOffsetDp(settings.expandedOffsetY)}dp" }
    }
    // WhatsApp expanded panel (stack and single chat): the same width as the WhatsApp banner, reaching up to
    // the screen edge (8 dp margin, like the banner). Other panels keep the expanded-width setting.
    val waBannerW = (if (settings.compactBanner) settings.compactBannerWidth else settings.standardBannerWidth)
        .coerceIn(200, (screenW - 8).coerceAtLeast(200)).dp
    // AI card uses nearly the full usable width (adaptive). Media expandedWidth is often
    // too narrow and makes the chat look flattened ("gepeng") especially when summoned
    // from the system assistant / long-press power.
    val panelW = when {
        current is IslandActivity.WhatsApp -> waBannerW
        current is IslandActivity.Ai -> (screenW - 20).coerceIn(300, (screenW - 8).coerceAtLeast(300)).dp
        // Keep the horizontal layout, but size it from the compact game width setting.
        gameMediaMode -> gamePanelWidth
        else -> expandedW
    }

    // Keep the overlay window tightly bounded to interactive content. A full-width
    // transparent accessibility overlay can intercept taps intended for other apps.
    // The window remains gravity-centered; changing its width does not move the island
    // anchor, while the banner's own entrance stays on its independent Y animation.
    val sideAllowance = if (current is IslandActivity.WhatsApp && state.whatsAppItems.isNotEmpty()) 56.dp else 0.dp
    val compactSceneWidth = (maxOf(compactW, capsuleW) + sideAllowance + abs(horizontalOffset.value).dp * 2f)
        .coerceAtMost(screenW.dp)
    val bannerContentWidth = maxOf(settings.compactBannerWidth, settings.standardBannerWidth)
        .coerceIn(180, (screenW - 8).coerceAtLeast(180)).dp + 8.dp
    // Keep the measured overlay width stable while a WhatsApp item moves between
    // compact/banner/expanded. WindowManager re-centers WRAP_CONTENT windows on
    // every width change; that was the source of the capsule's visible side-jump.
    // A WhatsApp host must not change width while the state morphs. WindowManager
    // centers WRAP_CONTENT windows again whenever width changes, which visibly drags
    // the capsule sideways on expand/collapse. Reserve the largest required width
    // (banner OR expanded card) for the entire WhatsApp lifecycle.
    val whatsappHostWidth = if (current is IslandActivity.WhatsApp) {
        maxOf(compactSceneWidth, bannerContentWidth, panelW)
    } else compactSceneWidth
    // Width changes only once at the expanded-state boundary, never per animation
    // frame. Center gravity preserves the physical center while avoiding a wide
    // touchable window during ordinary compact playback.
    // Keep the drawing/touch host at one width for the whole activity lifecycle.
    // A WRAP_CONTENT window that changes width at the EXPANDED boundary can be
    // re-laid out by WindowManager between frames. Center gravity is not enough to
    // prevent the one-frame stale-surface jump on several OEM builds.
    // Keep the compact touch window narrow so swipes starting elsewhere on the
    // status bar can reach Quick Settings. Expand the host only while the card or
    // wide WhatsApp banner is actually visible; center gravity preserves the notch anchor.
    // Reserve the expanded width throughout the entire morph, including closing.
    // The previous state-only switch shrank 600dp -> 244dp immediately on
    // COMPACT, before progress reached zero; centered WRAP_CONTENT windows can
    // then recenter and visibly drag the capsule. Release width after morph end.
    val expandedHostWidth = maxOf(compactSceneWidth, panelW).coerceAtMost(screenW.dp)
    val sceneWidthDp = when {
        islandState == IslandState.BANNER -> maxOf(compactSceneWidth, bannerContentWidth).coerceAtMost(screenW.dp)
        islandState == IslandState.EXPANDED || hostWide -> expandedHostWidth
        else -> compactSceneWidth
    }

    // Unified close coordination. While a panel is expanded, remember its activity and exact
    // resting geometry. When the expanded state is left, the closing shell keeps drawing the
    // OUTGOING panel at the FROZEN geometry: the restored compact activity (music capsule) is
    // handed the cover by the normal hand-off choreography instead of popping into the shell
    // at full size while the outgoing panel is still closing.
    val expandedOffset = if (gameMediaMode) gameExpandedOffset
        else settings.expandedOffsetY.coerceIn(-compactH.value.toInt(), 240).dp
    val panelTop = if (gameMediaMode) 0.dp else compactH + expandedOffset
    androidx.compose.runtime.SideEffect {
        if (islandState == IslandState.EXPANDED && current != null) {
            com.faris.island.core.IslandMotionController.captureOutgoing(
                com.faris.island.core.IslandMotionController.OutgoingPanel(current, panelW, expandedH, panelTop)
            )
        }
    }
    // Read once per composition; it is Compose state, so a capture/release re-subscribes here.
    // `outgoingNow` is non-null exactly while a close is painting (state left EXPANDED, panel
    // still held, a snapshot exists); all closing reads go through safe calls on it.
    val outgoingNow = com.faris.island.core.IslandMotionController.outgoing
        ?.takeIf { islandState != IslandState.EXPANDED && panelKeep }
    val shellW = outgoingNow?.widthDp ?: panelW
    val shellH = outgoingNow?.heightDp ?: expandedH
    val shellTop = outgoingNow?.topDp ?: panelTop

    // Motion Blur: kecepatan morph dilaporkan dari snapshotFlow (event, bukan loop).
    // Setelah progress berhenti berubah, kecepatan direset ke 0 sekali.
    val motionBlurOn = settings.motionBlur && !settings.lowEndMode
    // The gooey blur + threshold is the motion blur on Android 12+. It follows the motion blur setting.
    val metaballOn = motionBlurOn && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S
    val morphDistancePx by rememberUpdatedState(shellH.value * density)
    LaunchedEffect(motionBlurOn) {
        if (!motionBlurOn) {
            com.faris.island.island.motion.MotionBlur.signedVelocityPx = 0f
            return@LaunchedEffect
        }
        // The last moving speed is kept: when the morph stops it reports velocity 0, and the trail fades from here.
        var lastMoving = 0f
        snapshotFlow { progress.value to progress.velocity }
            .collectLatest { (_, velocity) ->
                if (kotlin.math.abs(velocity) > 0.0001f) {
                    lastMoving = velocity * morphDistancePx
                    com.faris.island.island.motion.MotionBlur.signedVelocityPx = lastMoving
                    return@collectLatest
                }
                // Hold briefly, then fade out smoothly (ease in and out) instead of cutting the trail off.
                delay(MotionBlurMath.HOLD_MS)
                val start = lastMoving
                for (i in 1..MotionBlurMath.FADE_STEPS) {
                    val t = i.toFloat() / MotionBlurMath.FADE_STEPS
                    com.faris.island.island.motion.MotionBlur.signedVelocityPx =
                        start * (1f - t * t * (3f - 2f * t))
                    delay(MotionBlurMath.FADE_FRAME_MS)
                }
                com.faris.island.island.motion.MotionBlur.signedVelocityPx = 0f
                lastMoving = 0f
            }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            // Top-aligned explicitly. The default for wrapContentHeight is vertically CENTRED, which
            // moved the capsule to the middle of the 60% drawing window while touch bounds stayed at the top.
            .wrapContentHeight(Alignment.Top)
            .padding(top = topOffsetDp.dp)
            .graphicsLayer {
                clip = false
                // Scale from the top-centre anchor (under the notch / capsule), not the screen centre.
                transformOrigin = TransformOrigin(0.5f, 0f)
                // Keep frame-by-frame animation reads in the graphics layer. This
                // schedules layer updates instead of recomposing and remeasuring all
                // descendants (media artwork, lyrics, notification cards) every frame.
                val appearScale = if (isBannerState) 1f else appear.value
                scaleX = appearScale
                scaleY = appearScale
                alpha = appearScale.coerceIn(0f, 1f)
            },
        contentAlignment = Alignment.TopCenter
    ) {
        when {
            // HIDDEN without a closing panel keeps only the optional idle notch. HIDDEN with a
            // panel still closing falls through to the morph branch below, so an AI panel
            // closed with nothing behind it shrinks into the notch instead of vanishing
            // mid-animation.
            islandState == IslandState.HIDDEN && !panelKeep -> {
                if (settings.iphoneNotchEnabled && !settings.hideNotchWhenIdle) {
                    Box(
                        Modifier
                            // Same horizontal offset as the compact capsule, so the idle notch and the
                            // active capsule sit on exactly the same spot (no jump on activation).
                            .offset(x = horizontalOffset)
                            .width(compactW)
                            .height(compactH)
                            .clip(iPhoneNotchShape())
                            .background(androidx.compose.ui.graphics.Color.Black)
                            // STAGE 74: the idle notch keeps working as the island entry point.
                            // Tapping it summons the assistant card (the island itself has no
                            // other active content while hidden, so EXPAND would be a no-op).
                            .clickable { IslandBus.pushAi() }
                    )
                }
            }
            islandState == IslandState.BANNER -> {
                val availableBannerWidth = screenW.coerceAtLeast(188)
                val waTopGap = bannerTopGap
                // Capsule layer — absolute position, never moves when banner enters.
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .offset(x = horizontalOffset)
                        .width(compactW)
                        .height(compactH),
                    contentAlignment = Alignment.Center
                ) {
                    // Landscape: kapsul potret tidak pernah digambar, termasuk saat banner tampil.
                    if (pendingMedia == null && !landscapeNow) {
                        (current as? IslandActivity.WhatsApp)?.let { wa ->
                            CompactIsland(
                                activity = wa.copy(messageCount = stackItems.size.coerceAtLeast(1)),
                                waterDrop = useWaterDropShape,
                                iPhoneNotch = settings.iphoneNotchEnabled,
                                widthDp = compactW,
                                heightDp = compactH,
                                swipeTracks = false,
                                swipeExpand = true,
                                onTap = { runGesture(settings.tapAction, wa, true) },
                                onDoubleTap = { runGesture(settings.doubleTapAction, wa, true) },
                                onLongPress = { runGesture(settings.longPressAction, wa, true) },
                                onSwipeUp = { if (pendingMedia != null) IslandBus.expandMediaFromBanner() else IslandBus.collapseWhatsAppBanner() },
                                onHorizontalDismiss = { IslandBus.clearWhatsApp(wa.id) },
                                allowHorizontalGesture = false,
                                allowSwipeDismiss = false,
                                themeMode = islandThemeName,
                                hapticsEnabled = settings.hapticsEnabled,
                                // STAGE170: double tap only means something on a music capsule
                                // (play/pause). On the WhatsApp capsule the double-tap action just
                                // duplicated the single tap, and the detection window only delayed
                                // it — so this capsule uses the instant single-tap path.
                                hasDoubleTap = false,
                                hasLongPress = hasLongPress
                            )
                        }
                    }
                    // Landscape: kapsul disembunyikan sementara selama banner tampil, tidak pernah diganti kapsul potret.
                    if (!landscapeNow) pendingMedia?.let { media ->
                        CompactIsland(
                            activity = media,
                            waterDrop = useWaterDropShape,
                            iPhoneNotch = settings.iphoneNotchEnabled,
                            widthDp = compactW,
                            heightDp = compactH,
                            swipeTracks = settings.swipeTracks,
                            swipeExpand = settings.swipeExpand,
                            onTap = { runGesture(settings.tapAction, media, true) },
                            onDoubleTap = { runGesture(settings.doubleTapAction, media, true) },
                            onLongPress = { runGesture(settings.longPressAction, media, true) },
                            onSwipeUp = { if (settings.swipeExpand) IslandBus.expandMediaFromBanner() },
                            onHorizontalDismiss = { IslandBus.forceDismissMedia() },
                            allowHorizontalGesture = true,
                            allowSwipeDismiss = false,
                            themeMode = islandThemeName,
                            hapticsEnabled = settings.hapticsEnabled,
                            hasDoubleTap = hasDoubleTap,
                            hasLongPress = hasLongPress
                        )
                    }
                }
                // Unread WhatsApp marker — independent of capsule size, left by default.
                // STAGE169: the indicator pops in (scale+fade) and tucks back out instead of
                // appearing/vanishing in a single frame.
                androidx.compose.animation.AnimatedVisibility(
                    visible = state.whatsAppItems.isNotEmpty() && !landscapeNow,
                    enter = fadeIn(tween(200)) + scaleIn(tween(240, easing = FastOutSlowInEasing), initialScale = 0.55f),
                    exit = fadeOut(tween(160)) + scaleOut(tween(180, easing = FastOutSlowInEasing), targetScale = 0.55f)
                ) {
                    WhatsUnreadMarker(
                        dotDp = notifDot,
                        onClick = { IslandBus.startWhatsAppReplay() },
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .offset(
                                x = horizontalOffset + if (settings.whatsAppIndicatorLeft) {
                                    -(indicatorBaseW / 2 + 8.dp + notifDot / 2)
                                } else {
                                    indicatorBaseW / 2 + 8.dp + notifDot / 2
                                },
                                y = (compactH - maxOf(40.dp, notifDot)) / 2
                            )
                    )
                }
                // STAGE 70: banner content swap crossfade. When a call takes over a chat banner,
                // or a newer chat replaces the current one, the outgoing card fades out under the
                // incoming one instead of vanishing in a single frame (the "patah-patah" report).
                // Slots keep the last content per identity key, so the fading copy still shows its
                // own sender/message. Same-id metadata updates refresh live (slots are rewritten on
                // every recomposition) and old slots are pruned 400 ms after each swap, so no avatar
                // bitmap is ever retained.
                val bannerKeyNow = when (current) {
                    is IslandActivity.Call -> "call:${current.id}"
                    is IslandActivity.WhatsApp -> "wa:${current.id}"
                    else -> ""
                }
                val bannerSlots = remember { androidx.compose.runtime.snapshots.SnapshotStateMap<String, IslandActivity>() }
                when (current) {
                    is IslandActivity.Call -> bannerSlots[bannerKeyNow] = current
                    is IslandActivity.WhatsApp -> bannerSlots[bannerKeyNow] = current
                    else -> {}
                }
                LaunchedEffect(bannerKeyNow) {
                    delay(400)
                    bannerSlots.keys.retainAll { it == bannerKeyNow }
                }
                AnimatedContent(
                    targetState = bannerKeyNow,
                    transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(180)) },
                    label = "bannerSwap"
                ) { slotKey ->
                    Box(Modifier.fillMaxSize()) {
                        val slotActivity = bannerSlots[slotKey]
                        when (slotActivity) {
                            is IslandActivity.Call -> CallBanner(
                                call = slotActivity,
                                glassConfig = state.glassConfig,
                                showAlbumBackground = settings.showAlbumBackground,
                                compactMode = compactBanners,
                                compactWidthDp = settings.compactBannerWidth.coerceIn(180, 900),
                                compactHeightDp = settings.compactBannerHeight,
                                standardWidthDp = settings.standardBannerWidth.coerceIn(200, 900),
                                standardHeightDp = settings.standardBannerHeight,
                                bannerFontSize = settings.bannerFontSize,
                                bannerFontWeight = settings.bannerFontWeight,
                                backgroundOpacity = settings.backgroundOpacity,
                                edgeLensStrength = settings.edgeLensStrength,
                                lowPowerMode = reducedMotion,
                                onOpen = { handleTap(TapAction.OPEN_APP, slotActivity, {}, context) },
                                themeMode = islandThemeName,
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .padding(top = bannerTopGap)
                            )
                            is IslandActivity.WhatsApp -> {
                                val wa = slotActivity
                                WhatsAppBanner(
                                    activity = wa,
                                    glassConfig = state.glassConfig,
                                    showAlbumBackground = settings.showAlbumBackground,
                                    compactMode = compactBanners,
                                    backgroundOpacity = settings.backgroundOpacity,
                                    edgeLensStrength = settings.edgeLensStrength,
                                    themeMode = islandThemeName,
                                    // Allow banner almost full-width (8dp margin each side).
                                    // Slider max 560 is honored when the display is wide enough.
                                    compactWidthDp = settings.compactBannerWidth.coerceIn(
                                        180,
                                        (availableBannerWidth - 8).coerceAtLeast(180)
                                    ),
                                    compactHeightDp = settings.compactBannerHeight,
                                    standardHeightDp = settings.standardBannerHeight,
                                    bannerFontSize = settings.bannerFontSize,
                                    bannerFontWeight = settings.bannerFontWeight,
                                    lowPowerMode = reducedMotion,
                                    standardWidthDp = settings.standardBannerWidth.coerceIn(
                                        200,
                                        (availableBannerWidth - 8).coerceAtLeast(200)
                                    ),
                                    onTap = {
                                        // Open only the tapped chat, and remove just that card once it has opened.
                                        if (com.faris.island.core.Controls.openChat(context, wa.contentIntent, wa.packageName)) {
                                            IslandBus.clearWhatsApp(wa.id)
                                        }
                                    },
                                    onDismiss = {
                                        // STAGE 163: geser kiri/kanan pada banner MENGHAPUS notifikasinya
                                        // sungguhan (cancelNotification lewat listener), bukan hanya
                                        // menyembunyikan kartu. Fallback island-side tetap jalan bila
                                        // listener tidak terikat. Mode replay juga ikut berpindah kartu.
                                        com.faris.island.service.WhatsAppNotificationListener.requestCancel(wa.id)
                                        if (state.replayMode) {
                                            // The card already animated fully off-screen; do not
                                            // add the separate compact tuck ghost on the final item.
                                            bannerHold.skipExit = true
                                        }
                                        IslandBus.clearWhatsApp(wa.id)
                                    },
                                    onSwipeUp = {
                                        bannerHold.skipExit = true
                                        if (state.replayMode) IslandBus.endWhatsAppReplay()
                                        else IslandBus.collapseWhatsAppBanner()
                                    },
                                    replayMode = state.replayMode,
                                    collapseTravelDp = compactH.value / 2f + 8f,
                                    modifier = Modifier
                                        .align(Alignment.TopCenter)
                                        .padding(top = waTopGap)
                                        .onSizeChanged { size ->
                                            IslandBus.setBannerMeasuredHeight((size.height / density).toInt())
                                        }
                                        .graphicsLayer {
                                            translationY = bannerOffsetY.value * density
                                            clip = false
                                            // Grows out of the capsule: scale from the top centre + a quick fade.
                                            // Fully inert (scale 1, alpha 1) once the spring has settled.
                                            val k = bannerEnterT(bannerOffsetY.value)
                                            val a = smooth(k, 0f, 0.55f)
                                            val sc = 0.80f + 0.20f * k.coerceAtMost(1f)
                                            transformOrigin = TransformOrigin(0.5f, 0f)
                                            scaleX = sc
                                            scaleY = sc
                                            alpha = a
                                            // Group alpha: overlapping glass layers must fade as one surface.
                                            compositingStrategy = if (a < 0.999f) androidx.compose.ui.graphics.CompositingStrategy.Offscreen
                                            else androidx.compose.ui.graphics.CompositingStrategy.Auto
                                        }
                                )
                            }
                            else -> {}
                        }
                    }
                }
            }
            else -> {
                // COMPACT or EXPANDED (and mid-morph). While a close is painting, the shell keeps
                // the OUTGOING panel (captured geometry); the compact receiver below shows the
                // INCOMING state. When the AI panel is closed with nothing behind it (HIDDEN
                // restore), the shell alone performs the close into the notch.
                val incoming = current
                val shellAct = outgoingNow?.activity ?: incoming
                val receiverAct = pendingMedia ?: incoming
                shellAct?.let { act ->
                    if (islandState == IslandState.COMPACT && !panelShown) {
                        // Compact window stays close to the capsule to preserve touch pass-through.
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .offset(x = horizontalOffset)
                                .width(capsuleW)
                                .height(compactH),
                            contentAlignment = Alignment.Center
                        ) {
                            val capsuleActivity = if (gameActive && receiverAct !is IslandActivity.Media && act is IslandActivity.Media) act else (receiverAct ?: act)
                            if (gameActive) {
                                if (capsuleActivity is IslandActivity.Media) {
                                    GameCapsule(
                                        media = capsuleActivity,
                                        widthDp = capsuleW,
                                        heightDp = compactH,
                                        onTap = { runGesture(settings.tapAction, capsuleActivity, false) },
                                        onLongPress = null,
                                        onDoubleTap = { com.faris.island.core.Controls.playPause() },
                                        uiScale = settings.gameUiScalePct / 100f,
                                    )
                                }
                                // No portrait capsule is rendered while landscape Game Mode owns the overlay.
                            } else if (!landscapeNow) {
                            CompactIsland(
                                activity = capsuleActivity,
                                waterDrop = useWaterDropShape,
                                iPhoneNotch = settings.iphoneNotchEnabled,
                                widthDp = compactW,
                                heightDp = compactH,
                                // Horizontal swipe is enabled only for the media capsule.
                                // It sends next/previous commands without translating the capsule.
                                swipeTracks = settings.swipeTracks && capsuleActivity is IslandActivity.Media,
                                swipeExpand = settings.swipeExpand,
                                onTap = { runGesture(settings.tapAction, capsuleActivity, false) },
                                onDoubleTap = { runGesture(settings.doubleTapAction, capsuleActivity, false) },
                                onLongPress = { runGesture(settings.longPressAction, capsuleActivity, false) },
                                onSwipeUp = {
                                    if (settings.swipeExpand) {
                                        if (pendingMedia != null) IslandBus.expandMediaFromBanner() else onExpand()
                                    } else onCollapse()
                                },
                                onHorizontalDismiss = {},
                                allowHorizontalGesture = capsuleActivity is IslandActivity.Media,
                                allowSwipeDismiss = false,
                                themeMode = islandThemeName,
                                hapticsEnabled = settings.hapticsEnabled,
                                // STAGE170: the double-tap window is only worth its small single-tap
                                // latency when the action is real (play/pause on music). Chat/call
                                // capsules tap instantly instead.
                                hasDoubleTap = TapRouting.doubleTapWindowEnabled(hasDoubleTap, capsuleActivity is IslandActivity.Media),
                                hasLongPress = hasLongPress
                            )
                            }
                        }
                        // Keep the unread marker visible in COMPACT when WhatsApp is queued.
                        // STAGE169: same pop-in / tuck-out transition as the banner branch.
                        androidx.compose.animation.AnimatedVisibility(
                            visible = state.whatsAppItems.isNotEmpty(),
                            enter = fadeIn(tween(200)) + scaleIn(tween(240, easing = FastOutSlowInEasing), initialScale = 0.55f),
                            exit = fadeOut(tween(160)) + scaleOut(tween(180, easing = FastOutSlowInEasing), targetScale = 0.55f)
                        ) {
                            WhatsUnreadMarker(
                                dotDp = notifDot,
                                onClick = { IslandBus.startWhatsAppReplay() },
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .offset(
                                        x = horizontalOffset + if (settings.whatsAppIndicatorLeft) {
                                            -(indicatorBaseW / 2 + 8.dp + notifDot / 2)
                                        } else {
                                            indicatorBaseW / 2 + 8.dp + notifDot / 2
                                        },
                                        y = (compactH - maxOf(40.dp, notifDot)) / 2
                                    )
                            )
                        }
                    } else {
                        // EXPANDED is a separate layer, not a resize of the capsule.
                        // `progress` is its own open/close controller: the capsule fades
                        // out at its fixed notch anchor while the card appears below it.
                        // On collapse, the same controller reverses, restoring the capsule
                        // at exactly the same X/Y instead of animating it toward an edge.
                        // (expandedOffset / panelTop are hoisted above the state dispatch so the
                        // outgoing-panel snapshot can capture the same values.)
                        // Jelly overshoot grows the panel past its resting height. The overlay window wraps its
                        // content, so reserve a little room below or the stretch is cut flat (which is why
                        // the old jelly looked stiff).
                        // The spring is used even in low-power mode (islandSpring is called with reducedMotion=false
                        // above), so the overshoot happens there too. The old `!reducedMotion` check removed the
                        // slack exactly when the log showed progress=1.11, cutting the bottom of the jelly flat.
                        //
                        // STAGE 68 (never cut in any state): the reserve and the render amplitude now come from
                        // ONE shared formula (WindowTuning), so this side and the window owner (service) can
                        // never disagree again:
                        //   1. The service adds jellyRoomReserveDp() to the required window height -> the window
                        //      guarantees room below the resting panel bottom.
                        //   2. Here the same inputs rebuild the required height, run it through the same
                        //      windowHeightDp() the service uses, and derive the EXACT room left under the
                        //      resting bottom. The jelly crest amplitude (prMax) is clamped to that room, so
                        //      even a screen-capped window (tall AI panel) shows a lively but fully visible
                        //      overshoot instead of a flat-cut bottom.
                        val jellyActive = false &&
                            settings.expandStyle != com.faris.island.core.ExpandStyle.INSTANT
                        val jellyOvershoot = com.faris.island.core.WindowTuning.jellyOvershootFraction(settings.elasticity)
                        // Same card budget the service uses for its window (max of the resting surfaces).
                        // STAGE 73 (RAM): AI panel room only while the panel is open — the shared
                        // WindowTuning rule, identical to the service window and the stack budget
                        // above. Closed panel = media/banner budget, so the guaranteed room and
                        // the jelly clamp below are computed from the window that really exists.
                        val screenHdpNow = LocalConfiguration.current.screenHeightDp.toFloat()
                        val aiCardDp = com.faris.island.core.WindowTuning.aiPanelWindowReserveDp(
                            screenHdpNow,
                            compactH.value,
                            settings.expandedOffsetY.coerceAtLeast(0).toFloat(),
                            settings.aiEnabled,
                            aiMode
                        )
                        val gameCardDp = if (gameMediaMode) gamePanelHeight.value else 0f
                        val windowCardDp = if (gameMediaMode) gameCardDp else maxOf(
                            (if (settings.expandedMinHeight > 0) settings.expandedMinHeight else 118).toFloat(),
                            mediaCardMinHeightDp(settings.showLyrics, settings.lyricFontSize).toFloat(),
                            aiCardDp,
                        )
                        val requiredWindowDp = com.faris.island.core.WindowTuning.drawWindowRequiredHeightDp(
                            capsuleHDp = compactH.value,
                            offsetYDp = if (gameMediaMode) expandedOffset.value.coerceAtLeast(0f)
                                else settings.expandedOffsetY.coerceAtLeast(0).toFloat(),
                            cardDp = windowCardDp,
                            compactBannerHDp = settings.compactBannerHeight.toFloat(),
                            standardBannerHDp = settings.standardBannerHeight.toFloat(),
                            jellyActive = jellyActive,
                            elasticity = settings.elasticity,
                            aiPanelOpen = aiCardDp > 0f
                        )
                        val guaranteedWindowDp = com.faris.island.core.WindowTuning.windowHeightDp(screenHdpNow, requiredWindowDp)
                        // Exact room below the resting bottom of THIS panel inside the guaranteed window.
                        // (While closing, room is computed from the FROZEN outgoing geometry so the
                        // jelly/clamp math matches the surface that is actually painting.)
                        val roomBelowDp = (guaranteedWindowDp - shellTop.value - shellH.value).coerceAtLeast(0f)
                        // Growth distance capsule -> resting bottom: the distance the crest travels past it.
                        val jellyGrowDp = (shellTop.value + shellH.value - compactH.value).coerceAtLeast(1f)
                        // Render amplitude: full jelly when the window has room (normal cards), gently reduced
                        // when the window is screen-capped (tall AI panel) — visible jelly, never a flat cut.
                        val jellyPrMax = 1f + ((roomBelowDp / jellyGrowDp).coerceIn(0f, 0.25f))
                        val jellySlack = if (jellyActive) {
                            com.faris.island.core.WindowTuning.jellyRoomReserveDp(jellyGrowDp, jellyOvershoot).dp
                        } else 0.dp
                        val stageHeight = (maxOf(
                            (if (gameMediaMode) panelTop else panelTop.coerceAtLeast(compactH)) + expandedH,
                            (if (gameMediaMode) shellTop else shellTop.coerceAtLeast(compactH)) + shellH
                        ) + jellySlack).coerceAtLeast(compactH)
                        Box(
                            modifier = Modifier
                                .width(sceneWidthDp)
                                .height(stageHeight),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            // Capsule remains at the original anchor for the whole
                            // transition, but is fully hidden once expansion completes.
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    // The selected compact capsule is the foreground mask:
                                    // the closing panel must pass UNDER it, not paint over it.
                                    .zIndex(2f)
                                    .offset(x = horizontalOffset)
                                    .width(if (gameActive) capsuleW else compactW)
                                    .height(compactH)
                                    .graphicsLayer {
                                        // Opening hides the compact copy after its hand-off. Closing
                                        // reveals it during the final contraction, reaching full opacity
                                        // before the glass/backdrop's own last-stage fade completes.
                                        val p = progress.value
                                        val t = if (islandState == IslandState.EXPANDED) {
                                            (1f - p / 0.22f).coerceIn(0f, 1f)
                                        } else {
                                            // Closing hand-off starts earlier and completes before
                                            // the motion surface disappears, so the exact selected
                                            // compact cutout is already visible underneath it.
                                            closeCompactHandoffAlpha(p)
                                        }
                                        alpha = t
                                        // The receiving capsule may compress slightly under the
                                        // incoming artwork, but it is never allowed to grow past its
                                        // exact CutoutProfile endpoint (no overhanging black pill).
                                        if (islandState == IslandState.EXPANDED) {
                                            scaleX = 0.94f + 0.06f * t
                                            scaleY = 0.94f + 0.06f * t
                                        } else {
                                            // STAGE 144: one bounded "swallow" pulse (<= 4 %), exactly 1x1 at rest.
                                            val tuckAmp = if (false)
                                                closeTuckAmplitude(settings.elasticity) else 0f
                                            scaleX = closeReceiverScaleX(p, tuckAmp)
                                            scaleY = closeReceiverScaleY(p, tuckAmp)
                                        }
                                        transformOrigin = TransformOrigin(0.5f, 0f)
                                    }
                                    // A zero-alpha copy still records its artwork draws into the layer; skip them
                                    // until the hand-off is visible. Composition and slot layout are unchanged.
                                    .drawWithContent {
                                        if (compactCopyVisible(progress.value, islandState == IslandState.EXPANDED)) drawContent()
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                if (capsuleFading) receiverAct?.let { receiver ->
                                    if (gameActive) {
                                        val gameReceiver = receiver as? IslandActivity.Media
                                            ?: pendingMedia ?: (current as? IslandActivity.Media)
                                        if (gameReceiver != null) {
                                            // Kapsul lirik disembunyikan selama banner tampil, lalu kembali tanpa morph.
                                            if (islandState != IslandState.BANNER) GameCapsule(
                                                media = gameReceiver,
                                                widthDp = capsuleW,
                                                heightDp = compactH,
                                                onTap = { runGesture(settings.tapAction, gameReceiver, false) },
                                                onLongPress = null,
                                                onDoubleTap = { com.faris.island.core.Controls.playPause() },
                                                uiScale = settings.gameUiScalePct / 100f,
                                            )
                                        }
                                    } else if (!landscapeNow) {
                                        // Potret saja: di landscape kapsul potret tidak pernah digambar.
                                        CompactIsland(
                                            activity = receiver,
                                            waterDrop = useWaterDropShape,
                                            iPhoneNotch = settings.iphoneNotchEnabled,
                                            widthDp = compactW,
                                            heightDp = compactH,
                                            swipeTracks = settings.swipeTracks,
                                            swipeExpand = settings.swipeExpand,
                                            onTap = { runGesture(settings.tapAction, receiver, false) },
                                            onDoubleTap = { runGesture(settings.doubleTapAction, receiver, false) },
                                            onLongPress = { runGesture(settings.longPressAction, receiver, false) },
                                            onSwipeUp = { if (settings.swipeExpand) onExpand() else onCollapse() },
                                            onHorizontalDismiss = { IslandBus.forceDismissMedia() },
                                            allowHorizontalGesture = true,
                                            allowSwipeDismiss = false,
                                            themeMode = islandThemeName,
                                            hapticsEnabled = settings.hapticsEnabled,
                                            hasDoubleTap = hasDoubleTap,
                                            hasLongPress = hasLongPress
                                        )
                                    }
                                }
                            }
                            if (panelShown) {
                                val jellyOption = false
                                val opening = islandState == IslandState.EXPANDED
                                // The closing silhouette must be a real capsule, not a scaled rounded
                                // rectangle. Its corner radii are computed in the panel's local space
                                // and compensated for the non-uniform X/Y morph scale below.
                                val endCorner = settings.expandedCornerRadius.toFloat()
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopCenter)
                                        // Keep the morphing surface behind the real capsule.
                                        .zIndex(1f)
                                        .offset(y = shellTop)
                                        .width(shellW)
                                        .height(shellH)
                                        // STAGE201: jejak gerak DI LUAR graphicsLayer. Layer di bawah memotong (clip) konten
                                        // ke bentuk shell, sehingga bayangan yang digeser keluar bentuk ikut terpotong dan tidak
                                        // pernah terlihat. Di sini bayangan digambar tanpa klip; konten shell tetap di-clip.
                                        // Metaball and motion blur both add a layer to this shell during the morph. When metaball
                                        // is on, the shell keeps one layer (metaball) and motion blur is skipped.
                                        .motionBlurGpu(enabled = motionBlurOn && !gameActive && !metaballOn)
                                        .graphicsLayer {
                                            // Everything that changes per frame lives here (layer phase):
                                            // no recomposition, no re-measure, GPU-only transform.
                                            val reveal = progress.value.coerceIn(0f, 1f)
                                            // Gooey merge: blur, then threshold, peaking mid-morph; null at rest.
                                            renderEffect = if (metaballOn) {
                                                metaballCache.forProgress(reveal, density)?.asComposeRenderEffect()
                                            } else {
                                                null
                                            }
                                            // Always morph the clip itself, including the default iOS
                                            // preset. A fixed RoundedCornerShape becomes a box when the
                                            // panel is scaled down to capsule dimensions.
                                            // STAGE 136: use a true capsule as the compact endpoint.
                                            // The previous top radius started at zero, leaving square top
                                            // corners during the final frames (the faint rectangular ghost).
                                            // The outer outline is derived from the current X/Y scale, not
                                            // just the final scale. This keeps the rendered corner radius
                                            // physically circular while the surface contracts non-uniformly.
                                            // Titik awal skala = kapsul yang sedang tampil. Di mode game itu lebar game capsule
                                            // (capsuleW, dianimasikan pegas), bukan lebar kapsul potret. Dengan begitu morph
                                            // membesar/mengecil tepat dari dan ke kapsul game.
                                            val startWDp = if (gameActive) capsuleW.value else compactW.value
                                            val rx = (startWDp / shellW.value.coerceAtLeast(1f)).coerceIn(0.2f, 1f)
                                            val ry = (compactH.value / shellH.value.coerceAtLeast(1f)).coerceIn(0.1f, 1f)
                                            transformOrigin = TransformOrigin(0.5f, 0f)
                                            // STAGE 144: the shell never uses ModulateAlpha-breaking offscreen alpha and
                                            // never leaves the box between the expanded card and the capsule.
                                            compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.ModulateAlpha
                                            if (!opening) {
                                                // CLOSE: hold, then height leads (flat bar), width tucks last.
                                                // Scales are clamped to [capsule .. expanded]: the silhouette can
                                                // neither exceed the card nor drop below the capsule, and there is
                                                // no translation pulse, so nothing can overhang the end point.
                                                val hP = closeShellHeightProgress(reveal)
                                                val wP = closeShellWidthProgress(reveal)
                                                // STAGE 145: endpoint = 70 % width x 80 % height of the capsule,
                                                // reached by reveal 0.30, centred vertically on the capsule.
                                                val ex = rx * CLOSE_SHELL_END_WIDTH
                                                val ey = ry * CLOSE_SHELL_END_HEIGHT
                                                scaleX = (ex + (1f - ex) * wP).coerceIn(ex, 1f)
                                                scaleY = (ey + (1f - ey) * hP).coerceIn(ey, 1f)
                                                translationX = horizontalOffset.toPx() * (1f - wP)
                                                val scaledH = shellH.toPx() * scaleY
                                                val centerDrop = ((compactH.toPx() - scaledH) * 0.5f).coerceAtLeast(0f)
                                                translationY = -shellTop.toPx() * (1f - hP) + centerDrop * (1f - hP)
                                            } else if (jellyOption) {
                                                val pr = progress.value.coerceIn(0f, jellyPrMax)
                                                val squash = (pr - 1f).coerceAtLeast(0f) * 0.55f
                                                val maxSx = (sceneWidthDp.value / shellW.value.coerceAtLeast(1f)).coerceAtLeast(1f)
                                                val baseX = rx + (1f - rx) * pr - squash
                                                val baseY = ry + (1f - ry) * pr
                                                val jellyPulse = if (opening) 0f else closeJellyPulse(reveal)
                                                val recoil = jellyPulse * 1.55f
                                                if (opening) {
                                                    // Keep the existing restrained opening stretch.
                                                    scaleX = (baseX + recoil * 0.42f).coerceIn(0.3f, maxSx)
                                                    scaleY = (baseY - recoil * 0.72f).coerceAtLeast(0.1f)
                                                } else {
                                                    // On close, the silhouette may recoil inside its path but
                                                    // never grows beyond the expanded card or below capsule size.
                                                    scaleX = (baseX + recoil * 0.42f).coerceIn(rx, 1f)
                                                    scaleY = (baseY - recoil * 0.72f).coerceIn(ry, 1f)
                                                }
                                                translationX = horizontalOffset.toPx() * (1f - reveal)
                                                translationY = -shellTop.toPx() * (1f - pr) +
                                                    (jellyPulse * 90f * density)
                                            } else {
                                                scaleX = rx + (1f - rx) * reveal
                                                scaleY = ry + (1f - ry) * reveal
                                                translationX = horizontalOffset.toPx() * (1f - reveal)
                                                translationY = -shellTop.toPx() * (1f - reveal)
                                            }
                                            // Corner radius is specified in physical (post-scale) dp.
                                            // Divide by each current scale to build the local elliptical
                                            // outline, otherwise the bottom corners flatten/oversize on
                                            // the final frames and leave a rounded-rectangle ghost.
                                            val physicalRadiusDp = islandMorphCornerRadiusDp(
                                                compactHeightDp = compactH.value,
                                                expandedCornerRadiusDp = endCorner,
                                                reveal = reveal,
                                                opening = opening
                                            )
                                            val localRadiusX = (physicalRadiusDp * density /
                                                scaleX.coerceAtLeast(0.001f)).coerceAtMost(size.width * 0.5f)
                                            val localRadiusY = (physicalRadiusDp * density /
                                                scaleY.coerceAtLeast(0.001f)).coerceAtMost(size.height * 0.5f)
                                            // Clip bulat standar (dihitung GPU, tanpa path kubik per frame).
                                            // Memakai radius terkecil dari dua sumbu; perbedaannya hanya
                                            // terlihat saat morph, endpoint akhir tetap CompactIsland.
                                            // Mode game: kartu menggambar sendiri bentuk menjuntai (sudut atas
                                            // melengkung keluar); klip bulat shell akan memotongnya.
                                            shape = if (gameMediaMode) androidx.compose.ui.graphics.RectangleShape
                                            else RoundedCornerShape(CornerSize(minOf(localRadiusX, localRadiusY)))
                                            clip = true
                                            shadowElevation = 0f
                                            // Media artwork is handed to CompactIsland separately. Its
                                            // broad glass/body/backdrop yields early; non-media surfaces
                                            // share the same bounded close fade.
                                            alpha = if (opening) {
                                                smooth(reveal, 0f, 0.10f)
                                            } else if (act is IslandActivity.Media) {
                                                // Keep the transparent motion shell and album art alive;
                                                // the glass substrate yields through glassMorphAlpha.
                                                1f
                                            } else {
                                                // AI panel: its neon card is the shrinking shell, so it stays
                                                // opaque until it is capsule-sized, then yields under the pill.
                                                closeMotionSurfaceAlpha(reveal)
                                            }
                                        }
                                    , contentAlignment = Alignment.Center
                                ) {
                                    // No independent black backing is drawn here. CompactIsland already
                                    // supplies the opaque AMOLED pill; fading a second Color.Black skin
                                    // back in during close was the silhouette behind the shrinking glass.
                                    // Expanded controls/metadata leave through their own reverse stagger.
                                    // Read in the layer phase only.
                                    Box(
                                        Modifier.graphicsLayer {
                                            val closeProgress = progress.value.coerceIn(0f, 1f)
                                            // Opening content develops with the card. On close, reverse the
                                            // choreography at the capsule end: controls/artwork shrink and
                                            // fade INTO the notch instead of remaining visible until clipped.
                                            val t = if (opening) smooth(closeProgress, 0.08f, 0.50f)
                                                else closeContentProgress(closeProgress)
                                            compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.ModulateAlpha
                                            alpha = if (opening) t else 1f
                                            if (opening) {
                                                val sc = 0.94f + 0.06f * t
                                                scaleX = sc
                                                scaleY = sc
                                                translationY = (1f - t) * -7f * density
                                            } else {
                                                // STAGE 144: no parent squeeze on close. Items leave through
                                                // their own stagger (media) or AiPanel's inner fade, while the
                                                // shell holds, so text is never visibly distorted.
                                                scaleX = 1f
                                                scaleY = 1f
                                                translationY = 0f
                                            }
                                            transformOrigin = TransformOrigin(0.5f, 0f)
                                        }
                                    ) {
                                    LiquidReveal(
                                        state = act,
                                        // Mode game: lagu berganti dianggap konten yang sama, tanpa animasi reveal ulang
                                        // (sebelumnya id lagu baru memicu reveal dan kartu berkedip).
                                        contentKey = { if (gameActive) "game-media" else it.id },
                                        enabled = settings.liquidExpand && !gameActive,
                                        blurDp = 0f,
                                        shapeSpec = islandSpring(settings, false),
                                        fadeSpec = DiMotion.fadeSpring(durationPercentFromSpeed(settings.animationSpeed))
                                    ) { a ->
                                    val gameMediaActivity = (a as? IslandActivity.Media) ?: pendingMedia ?: (current as? IslandActivity.Media)
                                    if (gameActive) {
                                        // Game Mode owns the entire Island surface. Never fall back to
                                        // portrait ExpandedIsland, even if a transient activity is not media.
                                        gameMediaActivity?.let { gameMedia ->
                                            if (settings.gameExpandedStyle == "CAPSULE") {
                                                GameCapsuleExpandedCard(
                                                    media = gameMedia,
                                                    widthDp = shellW.value.dp,
                                                    uiScale = settings.gameUiScalePct / 100f,
                                                    heightDp = shellH.value.dp,
                                                    onPrevious = { com.faris.island.core.Controls.prev() },
                                                    onPlayPause = { com.faris.island.core.Controls.playPause() },
                                                    onNext = { com.faris.island.core.Controls.next() },
                                                    onCollapse = onCollapse,
                                                )
                                            } else {
                                                GameNotchExpandedCard(
                                                    media = gameMedia,
                                                    widthDp = shellW.value.dp,
                                                    uiScale = settings.gameUiScalePct / 100f,
                                                    heightDp = shellH.value.dp,
                                                    onPrevious = { com.faris.island.core.Controls.prev() },
                                                    onPlayPause = { com.faris.island.core.Controls.playPause() },
                                                    onNext = { com.faris.island.core.Controls.next() },
                                                    onCollapse = onCollapse,
                                                )
                                            }
                                        }
                                    } else {
                                    ExpandedIsland(
                                        enterSpec = islandSpring(settings, false),
                                        exitSpec = islandMorphSpring(settings, opening = false),
                                        open = islandState == IslandState.EXPANDED,
                                        activity = a,
                                        glassConfig = state.glassConfig,
                                        showLyrics = settings.showLyrics,
                                        expandedWidthDp = shellW.value.roundToInt(),
                                        expandedMinHeightDp = shellH.value.roundToInt(),
                                        // STAGE 72: the AI panel clamps itself to this same value,
                                        // so its measured height can never exceed the host window.
                                        aiPanelMaxHeightDp = shellH.value.roundToInt(),
                                        showAlbumBackground = settings.showAlbumBackground,
                                        lowPowerMode = reducedMotion,
                                        lyricGlowIntensity = settings.lyricGlowIntensity,
                                        lyricGlowEnabled = settings.lyricGlowEnabled,
                                        lyricFontSize = settings.lyricFontSize,
                                        lyricFontWeight = settings.lyricFontWeight,
                                        glassSweepEnabled = settings.glassSweepEnabled,
                                        glassSweepOpacity = settings.glassSweepOpacity,
                                        glassSweepDurationMs = settings.glassSweepDurationMs,
                                        backgroundOpacity = settings.backgroundOpacity,
                                        edgeLensStrength = settings.edgeLensStrength,
                                        themeMode = islandThemeName,
                                        onAiHeightDp = { IslandBus.setAiPanelHeight(it) },
                                        hapticsEnabled = settings.hapticsEnabled,
                                        cornerRadiusDp = settings.expandedCornerRadius,
                                        openProgress = { progress.value },
                                        onCollapse = onCollapse
                                    )
                                    }
                                    }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        // Fading copy of the banner that just timed out (see "Banner exit" above). Non-interactive.
        exitingBanner?.let { wa ->
            val exitW = screenW.coerceAtLeast(188)
            WhatsAppBanner(
                activity = wa,
                glassConfig = state.glassConfig,
                showAlbumBackground = settings.showAlbumBackground,
                compactMode = compactBanners,
                backgroundOpacity = settings.backgroundOpacity,
                edgeLensStrength = settings.edgeLensStrength,
                themeMode = islandThemeName,
                compactWidthDp = settings.compactBannerWidth.coerceIn(180, (exitW - 8).coerceAtLeast(180)),
                compactHeightDp = settings.compactBannerHeight,
                standardHeightDp = settings.standardBannerHeight,
                bannerFontSize = settings.bannerFontSize,
                bannerFontWeight = settings.bannerFontWeight,
                lowPowerMode = true,
                standardWidthDp = settings.standardBannerWidth.coerceIn(200, (exitW - 8).coerceAtLeast(200)),
                onTap = {},
                onDismiss = {},
                isGhost = true,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = bannerTopGap)
                    .graphicsLayer {
                        // Same tuck as the swipe-up path: glide up into the capsule while shrinking.
                        val e = bannerExit.value
                        transformOrigin = TransformOrigin(0.5f, 0f)
                        translationY = -(compactH.value / 2f + 8f) * density * e
                        scaleX = tuckScaleX(e)
                        scaleY = tuckScaleY(e)
                        val a = tuckAlpha(e)
                        alpha = a
                        compositingStrategy = if (a < 0.999f) androidx.compose.ui.graphics.CompositingStrategy.Offscreen
                        else androidx.compose.ui.graphics.CompositingStrategy.Auto
                    }
            )
        }
    }
}

private fun handleTap(action: TapAction, activity: IslandActivity, onExpand: () -> Unit, context: android.content.Context) {
    when (action) {
        TapAction.EXPAND -> onExpand()
        TapAction.OPEN_AI -> IslandBus.pushAi()
        TapAction.PLAY_PAUSE -> com.faris.island.core.Controls.playPause()
        TapAction.NEXT_TRACK -> com.faris.island.core.Controls.next()
        TapAction.OPEN_APP -> when (activity) {
            is IslandActivity.Media -> if (activity.packageName.isNotBlank()) com.faris.island.core.Controls.openApp(context, activity.packageName) else onExpand()
            is IslandActivity.Ai -> onExpand()
            is IslandActivity.Call -> Controls.fireAction(context, activity.contentIntent)
            is IslandActivity.WhatsApp -> {
                val openedByNotification = com.faris.island.core.Controls.fireAction(context, activity.contentIntent)
                // Open the app that posted the notification, never a fixed app.
                val opened = if (openedByNotification) true else activity.packageName.isNotBlank() &&
                    com.faris.island.core.Controls.openApp(context, activity.packageName)
                // Opening an app clears only that app's cards.
                if (opened) {
                    IslandBus.clearWhatsApp(packageName = activity.packageName.ifBlank { null })
                }
            }
        }
        TapAction.NOTHING -> {}
    }
}


/**
 * Side indicator for notifications that have not been seen or interacted with yet (only ones that
 * vibrate ever enter the queue). A plain bell on a flat violet-to-cyan disc: no glow, no halo, no
 * animation. Tapping it starts (or restarts) a manual replay of active notifications.
 */
@Composable
private fun WhatsUnreadMarker(
    modifier: Modifier,
    dotDp: androidx.compose.ui.unit.Dp = 20.dp,
    onClick: () -> Unit,
) {
    val fill = remember {
        androidx.compose.ui.graphics.Brush.linearGradient(
            listOf(androidx.compose.ui.graphics.Color(0xFF8B5CF6), androidx.compose.ui.graphics.Color(0xFF22D3EE))
        )
    }
    // STAGE169: subtle press dip (layer transform only — still a plain, glow-free indicator).
    val source = remember { MutableInteractionSource() }
    // Visual 20dp; the tappable area is 40dp. 40 keeps the touch area from covering the app beneath.
    Box(
        modifier = modifier
            .size(maxOf(40.dp, dotDp))
            .clickable(interactionSource = source, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(dotDp)
                .pressScaleWith(source, pressedScale = 0.86f)
                .clip(CircleShape)
                .background(fill),
            contentAlignment = Alignment.Center
        ) {
            NotificationBellGlyph(dotDp * 0.65f)
        }
    }
}

@Composable
private fun NotificationBellGlyph(sizeDp: androidx.compose.ui.unit.Dp = 13.dp) {
    // Static vector: build the paths once per size instead of on every draw.
    Box(
        Modifier
            .size(sizeDp)
            .drawWithCache {
                val u = size.minDimension / 24f
                val white = androidx.compose.ui.graphics.Color.White
                val body = Path().apply {
                    moveTo(4.5f * u, 17.5f * u)
                    lineTo(6.2f * u, 15.8f * u)
                    lineTo(6.2f * u, 10.8f * u)
                    cubicTo(6.2f * u, 7.6f * u, 8.5f * u, 5.6f * u, 12f * u, 5.6f * u)
                    cubicTo(15.5f * u, 5.6f * u, 17.8f * u, 7.6f * u, 17.8f * u, 10.8f * u)
                    lineTo(17.8f * u, 15.8f * u)
                    lineTo(19.5f * u, 17.5f * u)
                    close()
                }
                onDrawBehind {
                    drawPath(body, white)
                    drawLine(white, androidx.compose.ui.geometry.Offset(12f * u, 3.4f * u),
                        androidx.compose.ui.geometry.Offset(12f * u, 5.8f * u), strokeWidth = 2f * u, cap = StrokeCap.Round)
                    drawCircle(white, radius = 1.9f * u, center = androidx.compose.ui.geometry.Offset(12f * u, 20f * u))
                }
            }
    )
}


/** Plain (non-observable) holder for the last banner shown, used to render its exit fade. */
private class BannerHold {
    var last: IslandActivity.WhatsApp? = null
    /** Set by the live banner when it has already animated itself away (swipe-up). */
    var skipExit: Boolean = false
}

/** Visible while the compact copy's alpha is above zero (opening: before 22 % progress; closing: hand-off curve). */
private fun compactCopyVisible(p: Float, expanded: Boolean): Boolean {
    val progress = p.coerceIn(0f, 1f)
    val alpha = if (expanded) 1f - progress / 0.22f else closeCompactHandoffAlpha(progress)
    return alpha > 0f
}
