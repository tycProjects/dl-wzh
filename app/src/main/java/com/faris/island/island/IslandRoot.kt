package com.faris.island.island

import com.faris.island.core.motionSpeed


import androidx.compose.animation.core.Animatable
import com.faris.island.core.MotionEngine
import com.faris.island.motion.simple.SimpleGeometry
import com.faris.island.motion.simple.SimpleMorph
import com.faris.island.motion.simple.SimpleSpring
import com.faris.island.motion.simple.driveSimpleSpring
import com.faris.island.motion.simple.driveSimpleMorph
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.setValue
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import com.faris.island.util.IslandDiagnostics
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.zIndex
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.faris.island.core.Controls
import com.faris.island.core.morphSpeedSettings
import com.faris.island.core.IslandActivity
import com.faris.island.core.IslandBus
import com.faris.island.core.IslandState
import com.faris.island.core.CutoutProfile
import com.faris.island.core.IslandUiState
import com.faris.island.core.TapAction
import com.faris.island.core.NewArtworkStyle
import com.faris.island.data.IslandSettings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import kotlin.math.roundToInt
import androidx.compose.ui.graphics.Shape
import kotlin.math.abs

/**
 * Island renderer. One root morph progress owns the compact/expanded silhouette and
 * all content hand-offs. Independent motion is reserved for unrelated lifecycles
 * (for example, a notification banner entering while the capsule stays anchored).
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
    val reducedMotion = systemAnimationsOff
    // Landscape + game in front: banners draw as compact banners. Derived on every frame of change, never stored,
    // so portrait (or leaving the game) restores the user's own banner setting automatically.
    val gameActive by com.faris.island.core.GameMode.active.collectAsState()
    // Kecepatan island untuk semua animasi non-morph (lihat IslandMotionSpeed).
    IslandMotionSpeed.effective = settings.animationSpeed.motionSpeed()
    val landscapeNow by com.faris.island.core.GameMode.landscapeState.collectAsState()
    // Kapsul game landscape bisa disembunyikan sementara dengan tekan lama (untuk melihat skor di baliknya).
    val gameCapsuleHidden by com.faris.island.core.GameMode.capsuleHidden.collectAsState()
    val gameCapsuleVisibility = remember { Animatable(1f) }
    // Mesin sederhana (motion/simple): satu pegas untuk morph dan fade kapsul game.
    val simpleMode = settings.motionEngine == MotionEngine.SIMPLE
    val simpleCapsuleSpring = remember { SimpleSpring() }
    // Satu spring untuk fade kapsul game. Hitbox tetap di tempat yang sama selama animasi.
    LaunchedEffect(gameCapsuleHidden, settings.animationSpeed, simpleMode) {
        val target = if (gameCapsuleHidden) 0f else 1f
        if (simpleMode) {
            gameCapsuleVisibility.driveSimpleSpring(simpleCapsuleSpring, target, opening = false, speed = settings.animationSpeed.motionSpeed())
        } else {
            gameCapsuleVisibility.animateTo(
                targetValue = target,
                animationSpec = islandMicroSpring(MORPH_STIFFNESS * 6.4f * speedScale(settings.animationSpeed.motionSpeed()))
            )
        }
    }
    // Reset hanya saat keluar dari landscape, atau saat game benar-benar mati selama 1,5 dtk.
    LaunchedEffect(landscapeNow) {
        if (!landscapeNow) com.faris.island.core.GameMode.setCapsuleHidden(false)
    }
    LaunchedEffect(gameActive) {
        if (!gameActive) {
            kotlinx.coroutines.delay(1_500L)
            com.faris.island.core.GameMode.setCapsuleHidden(false)
        }
    }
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
        com.faris.island.core.DeviceProfile.applyLowEndRender(settings.lowEndMode)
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
        // Low-End is an explicit visual/resource mode: only its own toggle may replace
        // the normal convex mirror lens with the shader-free static surfaces. Low Power
        // and Android Battery Saver may reduce motion, but must not silently remove glass.
        com.faris.island.core.DeviceProfile.setLowEnd(settings.lowEndMode)
        com.faris.island.core.DeviceProfile.applyLowEndRender(settings.lowEndMode)
        GlassTuning.lowEnd = if (settings.lowEndMode) 1 else 0
        WaveTuning.enabled = settings.musicWave
        CompanionTuning.catEnabled = settings.catCompanion
        CompanionTuning.pixelEnabled = settings.pixelCompanion
        CodeLyricStyle.enabled = settings.codeLyricStyle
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
    // Dibaca di coroutine tutup: landscape memakai pegas tutup yang lebih pelan.
    val latestLandscape by rememberUpdatedState(landscapeNow)
    val runGesture: (TapAction, IslandActivity, Boolean) -> Unit = remember(context) {
        { action: TapAction, activity: IslandActivity, inBanner: Boolean ->
            val effective = if (activity !is IslandActivity.Media &&
                (action == TapAction.PLAY_PAUSE || action == TapAction.NEXT_TRACK)) TapAction.EXPAND else action
            if (effective == TapAction.EXPAND) {
                // - Music present (playing or paused): the capsule ALWAYS opens the music expand,
                //   never the message replay. The side indicator reaches the saved messages.
                // - No music at all: the capsule and the indicator show the queued messages.
                val mediaWaiting = latestIslandState.pendingMedia != null
                // Music present = a media session exists, playing OR paused (the session itself is the
                // signal; it is removed by the listener when the system drops the media).
                val musicPresent = latestIslandState.pendingMedia != null ||
                    latestIslandState.current is IslandActivity.Media
                when (TapRouting.resolve(
                    musicPresent = musicPresent,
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
    // Gaya tajam hanya mengikuti pilihan pengguna ("Atas tajam"). Dulu deteksi cutout WATERDROP ikut
    // memaksa gaya tajam, sehingga perangkat dengan lubang kamera bulat (rasio ~1:1) selalu tampil tajam
    // walaupun "Pil" dipilih. Pil dan Notch iPhone sekarang selalu dihormati.
    val useWaterDropShape = !settings.iphoneNotchEnabled && settings.sharpNotch
    // Bentuk kapsul yang sedang dipakai (pil, notch iPhone, atau atas tajam). Shell tutup menyusut ke bentuk ini.
    val morphCapsuleKind = when {
        settings.iphoneNotchEnabled -> CapsuleKind.NOTCH
        useWaterDropShape -> CapsuleKind.SHARP_TOP
        else -> CapsuleKind.PILL
    }
    // Diagnostik bentuk kapsul: mencatat bentuk yang dipakai dan sumber pengaturannya, untuk melacak perangkat
    // (mis. Snapdragon/Exynos) yang menampilkan notch saat pil dipilih.
    LaunchedEffect(morphCapsuleKind, settings.iphoneNotchEnabled, settings.sharpNotch, state.cutout.type) {
        IslandDiagnostics.recordLazy("CAPSULE_SHAPE") {
            "kind=$morphCapsuleKind iphoneNotch=${settings.iphoneNotchEnabled} sharp=${settings.sharpNotch} " +
                "cutout=${state.cutout.type} waterDrop=$useWaterDropShape"
        }
    }

    // Target progress: 0 compact/banner, 1 expanded
    val targetProgress = when (islandState) {
        IslandState.EXPANDED -> 1f
        else -> 0f
    }

    val progress = remember { Animatable(0f) }
    // Mesin sederhana (motion/simple): satu pegas menggerakkan progress; jelly dan pantulan bawaan dimatikan.
    val simpleMorph = remember { SimpleMorph() }
    // Mesin sederhana: progres shell linear (tanpa lag pangkat). Bawaan tetap memakai shellLagProgress.
    fun shellProgressOf(p: Float): Float = if (simpleMode) p.coerceIn(0f, 1f) else shellLagProgress(p)
    // Melar bawah di akhir buka: pegas yang dilepas dari amplitudo ke 0 (lihat LaunchedEffect(targetProgress)).
    val bottomStretch = remember { Animatable(0f) }
    // Satu pegas progress menggerakkan morph DAN jelly. Tidak ada animator jelly kedua:
    // overshoot + velocity dari pegas yang sama langsung membentuk regangan shell/kapsul.
    // Menahan pelepasan panel sampai pegas morph benar-benar settle.
    var jellyBusy by remember { mutableStateOf(false) }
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
                // A long-press drag is an active interaction just like reply/read mode.
                // Race the timeout against drag-start so expiry cannot remove the card under
                // the finger. After release, grant a complete fresh timeout.
                val dragStarted = withTimeoutOrNull(timeoutMs) {
                    IslandBus.floatDragging.first { it }
                }
                if (dragStarted != null || IslandBus.floatDragging.value) {
                    IslandBus.floatDragging.first { !it }
                    continue
                }
                if (IslandBus.replyOpen || IslandBus.bannerReading) continue
                val latest = IslandBus.state.value
                if (latest.islandState == IslandState.BANNER &&
                    (latest.current as? IslandActivity.WhatsApp)?.id == bannerKey &&
                    !IslandBus.floatDragging.value) {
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
                    (BANNER_TUCK_MS / settings.animationSpeed.motionSpeed()).toInt().coerceIn(200, if (settings.animationSpeed < 0.5f) 8000 else 700),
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
            bannerOffsetY.animateTo(0f, if (reducedMotion) islandSpring(settings, false) else islandMorphSpring(settings, criticallyDamped = true))
        } else {
            // Instant reset when leaving banner — no reverse animation that fights morph.
            bannerOffsetY.snapTo(0f)
        }
    }
    // Keep the latest motion preferences without restarting an in-flight transition.
    // Re-keying this effect on every settings change cancelled and recreated the
    // animation coroutine, which could discard velocity and produce a tiny hitch.
    val latestSettings by rememberUpdatedState(settings)
    // One underdamped root spring owns the full morph and its 3-4 naturally decaying
    // rebounds. The same velocity is sampled by shell and capsule layers for jelly stretch.
    // Retargeting preserves velocity so reversing mid-flight remains continuous.
    // Jendela overlay dikunci selama morph berjalan (lihat IslandMotionController.morphing).
    LaunchedEffect(Unit) {
        snapshotFlow { progress.isRunning || bottomStretch.isRunning || jellyBusy }
            .collect {
                com.faris.island.core.IslandMotionController.setMorphing(it)
                if (!it) com.faris.island.util.NativeTrim.onMorphSettled()
            }
    }
    // Peralihan arah untuk pantulan kapsul (lihat capsuleImpactScaleY). Hanya nilai, tidak memicu komposisi.
    val impactMix = remember { Animatable(0f) }
    LaunchedEffect(targetProgress) {
        impactMix.animateTo(if (targetProgress == 0f) 1f else 0f, islandTween(IMPACT_MIX_MS))
    }
    LaunchedEffect(targetProgress) {
        val motionSettings = latestSettings.morphSpeedSettings(latestLandscape)
        val target = if (targetProgress == 1f) 1f else 0f
        val moved = abs(progress.value - target) > 0.001f
        if (motionSettings.motionEngine == MotionEngine.SIMPLE) {
            // Jalur sederhana: pegas dari motion/simple. Pantulan bawah bawaan tidak dipakai.
            bottomStretch.snapTo(0f)
            jellyBusy = false
            if (target == 1f && progress.value < 0.001f) {
                withFrameNanos { }
                withFrameNanos { }
            }
            if (reducedMotion || motionSettings.expandStyle == com.faris.island.core.ExpandStyle.INSTANT) {
                progress.snapTo(target)
            } else {
                progress.driveSimpleMorph(simpleMorph, target, motionSettings.animationSpeed.motionSpeed())
            }
            return@LaunchedEffect
        }
        if (moved) {
            // Kunci status morphing sejak awal agar listener layout/window tidak memicu
            // updateViewLayout di tengah jalan saat animasi buka berjalan.
            jellyBusy = true
        }
        try {
            if (target == 1f && progress.value < 0.001f) {
                // Let a newly opened overlay finish composition, layout, and window resize before moving.
                withFrameNanos { }
                withFrameNanos { }
            }
            val closeStretchJob = if (target == 0f && abs(bottomStretch.value) > 0.0005f) {
                // Melar yang masih berjalan meluruh ke 0 bersamaan dengan tutup, tanpa lompatan.
                launch { bottomStretch.animateTo(0f, bottomStretchSpring(motionSettings)) }
            } else null
            if (moved) {
                val opening = target == 1f
                // Potret: pantulan dimulai di tengah buka dengan kecepatan awal. Landscape tidak memakai ini,
                // karena lonjakan di tengah jalan itulah yang terasa tiba-tiba cepat.
                val launchVelocity = if (opening && !latestLandscape && motionSettings.expandStyle != com.faris.island.core.ExpandStyle.INSTANT) {
                    bottomStretchLaunchVelocity(motionSettings)
                } else 0f
                if (opening && latestLandscape && motionSettings.expandStyle != com.faris.island.core.ExpandStyle.INSTANT) {
                    // Landscape: pantulan bawah mulai setelah jeda, lalu naik halus, seperti versi final.
                    launch {
                        delay(bottomBounceDelayMs(motionSettings))
                        bottomStretch.animateTo(
                            bottomStretchAmplitude(motionSettings.elasticity),
                            androidx.compose.animation.core.tween(
                                durationMillis = bottomRampMs(motionSettings),
                                easing = androidx.compose.animation.core.EaseInOutSine
                            )
                        )
                        bottomStretch.animateTo(0f, bottomStretchSpring(motionSettings))
                    }
                }
                if (opening && launchVelocity <= 0f && bottomStretch.value != 0f) {
                    bottomStretch.snapTo(0f)
                }
                var stretchLaunched = false
                var stretchJob: kotlinx.coroutines.Job? = null
                // Picu bottomStretch langsung dari frame callback progress (tanpa snapshotFlow)
                // agar tidak ada jeda frame tambahan tepat di tengah animasi buka.
                val startStretchIfNeeded: (Float) -> Unit = { currentProgress ->
                    if (!stretchLaunched && opening && launchVelocity > 0f && currentProgress >= 0.62f) {
                        stretchLaunched = true
                        stretchJob = launch {
                            bottomStretch.animateTo(
                                0f,
                                bottomStretchSpring(motionSettings),
                                initialVelocity = launchVelocity
                            )
                        }
                    }
                }
                startStretchIfNeeded(progress.value)
                progress.animateTo(
                    target,
                    when {
                        opening -> islandMorphSpring(motionSettings, criticallyDamped = true)
                        else -> islandCloseMorphSpring(motionSettings)
                    }
                ) {
                    startStretchIfNeeded(value)
                }
                // Only remove sub-pixel numerical residue after the spring has naturally settled.
                progress.snapTo(target)
                startStretchIfNeeded(target)
                stretchJob?.join()
                closeStretchJob?.join()
            } else if (!progress.isRunning) {
                progress.snapTo(target)
                // Tutup yang dibatalkan oleh buka ulang bisa meninggalkan melar setengah jalan; luruhkan ke 0.
                if (target == 1f && abs(bottomStretch.value) > 0.0005f) {
                    jellyBusy = true
                    bottomStretch.animateTo(0f, bottomStretchSpring(motionSettings))
                }
                closeStretchJob?.join()
            } else {
                closeStretchJob?.join()
            }
        } finally {
            jellyBusy = false
        }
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
    LaunchedEffect(isVisible, simpleMode) {
        if (isVisible) {
            // Saat langsung membuka panel dari HIDDEN, root morph sudah menjadi animasi masuk.
            // Jangan menambahkan scale spring kedua di atasnya. Mesin sederhana tidak memakai scale ini.
            if (simpleMode || targetProgress == 1f) {
                appear.snapTo(1f)
            } else {
                appear.snapTo(0.88f)
                appear.animateTo(1f, islandSpring(settings, false))
            }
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
    // The panel stays composed until the root progress reaches the exact compact endpoint.
    // This avoids tearing down its surface while the final morph frame is still being drawn.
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
            com.faris.island.util.NativeTrim.onOverlayOpened()
            // Reserve the expanded host before the first morph frame.
            panelKeep = true
        } else if (panelKeep || com.faris.island.core.IslandMotionController.outgoing != null) {
            // Keep the panel and its GL surface alive until the morph is idle at the exact
            // compact endpoint. This avoids tearing down the glass subtree on the final frame
            // and also handles INSTANT motion or a transition that was retargeted mid-flight.
            com.faris.island.core.IslandMotionController.beginClose()
            val stamp = com.faris.island.core.IslandMotionController.currentStamp()
            try {
                snapshotFlow { Triple(progress.isRunning, progress.value, jellyBusy) }
                    .first { (running, value, busy) -> !running && value <= 0.001f && !busy }
            } finally {
                panelKeep = false
                // Stamp-checked release: a newer transition (re-open) has bumped the stamp,
                // so an expired close callback can never clear the newer snapshot.
                com.faris.island.core.IslandMotionController.releaseOutgoing(stamp)
                // Panel sudah benar-benar tertutup: pembersihan rendah. Dilewati bila panel dibuka lagi.
                if (com.faris.island.core.IslandBus.state.value.islandState != IslandState.EXPANDED) {
                    com.faris.island.util.NativeTrim.onOverlayClosed()
                }
            }
        }
    }
    val panelShown by remember {
        derivedStateOf { panelKeep || latestIslandState.islandState == IslandState.EXPANDED || progress.value.coerceIn(0f, 1f) > 0.001f }
    }
    // STAGE PERF: `hostWide` adalah derivedStateOf yang identik dengan `panelShown` (dievaluasi
    // per frame morph dua kali). Kini keduanya satu derived state yang sama.
    val hostWide = panelShown
    // During opening, remove the compact copy after its fade-out. During closing,
    // compose it earlier (at zero alpha) so its exact artwork/visualizer slots can
    // receive the expanded content without a one-frame pop.
    // Capsule face stays composed while its alpha is above zero (one curve for open and close).
    val capsuleFading by remember(simpleMode) {
        derivedStateOf {
            if (simpleMode) {
                // Gate harus memakai kurva yang sama dengan alpha kapsul, agar kapsul tidak hilang lebih cepat.
                SimpleGeometry.capsuleAlpha(progress.value.coerceIn(0f, 1f)) > 0f
            } else {
                // Gerbang ini sengaja lebih lebar dari alpha layer (cover <= CAPSULE_COVER_MAX), sehingga isi
                // kapsul tetap tersusun selama alpha-nya belum nol dan tidak pernah dilepas mendadak.
                capsuleFaceAlpha(shellProgressOf(progress.value.coerceIn(0f, 1f)), CAPSULE_COVER_MAX) > 0f
            }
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
    // Lebar banner dibatasi lane jendela overlay (sama dengan drawLane di IslandAccessibilityService), bukan
    // lebar layar. Di landscape lane jauh lebih sempit dari layar; banner selebar layar terpotong di tepinya.
    val bannerLaneW = com.faris.island.core.WindowTuning.laneWidthDp(
        screenW.toFloat(),
        maxOf(settings.compactBannerWidth, settings.standardBannerWidth).toFloat() *
            com.faris.island.core.WindowTuning.BULGE_RESERVE
    ).toInt().coerceAtLeast(188)
    // Notch size for the chosen cutout profile (AUTO follows what the screen reports).
    val notchSize = CutoutProfile.resolve(
        settings.cutoutProfile,
        state.cutout,
        density,
        settings.iphoneNotchWidth,
        settings.iphoneNotchHeight
    )
    val compactW = notchSize.first.dp.coerceIn(88.dp, 480.dp)
    // Saat banner diseret, capsule disembunyikan sebentar: jendela overlay berubah ukuran selama seret,
    // dan capsule tidak boleh terlihat bergeser. Muncul lagi di posisi semulanya begitu seret selesai.
    val floatDragging by IslandBus.floatDragging.collectAsState()
    val capsuleDragAlpha by animateFloatAsState(
        if (floatDragging) 0f else 1f,
        islandTween(140),
        label = "capsule-drag-hide"
    )
    // Game capsule is bounded by the real display width. This matters on narrow landscape
    // displays and prevents a user-configured width from extending beyond the overlay lane.
    val gameMediaForLayout = if (gameActive) pendingMedia ?: (current as? IslandActivity.Media) else null
    // Shared with the drawing and touch windows so the top-attached Notch is never
    // clipped or given a narrower hit region than its visible silhouette.
    // Indikator notifikasi mengikuti lebar capsule yang sedang tampil (game atau potret).
    // Lebar dibaca dari posisi putar LIVE. derivedStateOf hanya memberi nilai baru saat baris lirik berganti
    // (bukan setiap tick), sehingga kapsul melebar sebelum baris panjang tampil dan kembali setelahnya.
    val gameCompactHDp = GameCapsuleSizing.compactHeightDp(settings.gameCapsuleHeight).toFloat()
    val gameUiScale = settings.gameUiScalePct / 100f
    val capsuleWTarget by remember(gameMediaForLayout, gameActive, settings.gameCapsuleWidth, screenW, gameCompactHDp, gameUiScale, settings.codeLyricStyle, settings.pixelCompanion) {
        derivedStateOf {
            if (gameActive) {
                GameCapsuleSizing.widthFor(
                    gameMediaForLayout,
                    settings.gameCapsuleWidth,
                    screenW,
                    GameCapsuleSizing.livePositionMs(),
                    gameCompactHDp,
                    gameUiScale,
                ).dp
            } else compactW
        }
    }
    // Lyric-driven width changes animate through a spring instead of resizing in one frame.
    // This is a single Compose animation value: no timer or background worker is added.
    val capsuleW by animateDpAsState(
        targetValue = capsuleWTarget,
        animationSpec = islandGeometrySpring(settings, criticallyDamped = true),
        label = "gameCapsuleWidth",
    )
    // Indikator notifikasi mengikuti lebar capsule yang sedang tampil (game atau potret).
    // Harus setelah `capsuleW` dideklarasikan.
    val indicatorBaseW = if (gameActive) capsuleW else compactW
    // Game capsule height is independent from the camera cutout and can be adjusted in settings.
    val compactHTarget = if (gameActive) {
        GameCapsuleSizing.compactHeightDp(settings.gameCapsuleHeight).dp
    } else notchSize.second.dp.coerceIn(com.faris.island.core.CutoutProfile.PORTRAIT_HEIGHT_MIN_DP.dp, 64.dp)
    val compactH by animateDpAsState(
        targetValue = compactHTarget,
        animationSpec = islandGeometrySpring(settings, criticallyDamped = true),
        label = "gameCapsuleHeight",
    )
    // The compact endpoint is sampled from the rendered capsule and kept current while expanded.
    // As soon as closing begins it freezes, so open/close and mid-flight reversals use one geometry.
    val closeTargetW = remember { mutableStateOf(capsuleW.value) }
    val closeTargetH = remember { mutableStateOf(compactH.value) }
    SideEffect {
        if (targetProgress == 1f) {
            closeTargetW.value = capsuleW.value
            closeTargetH.value = compactH.value
        }
    }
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
    // Lirik panjang: kartu bertambah baris sesuai kebutuhan lirik (maksimum LYRIC_MAX_EXTRA_LINES), dianimasikan halus.
    // Target dari MediaExpanded lewat IslandBus.lyricExtraLines; nol untuk selain kartu musik.
    val lyricExtraLinesNow by com.faris.island.core.IslandBus.lyricExtraLines.collectAsState()
    val lyricExtraTargetDp = if (current is IslandActivity.Media && settings.showLyrics) {
        lyricLineHeightDp(settings.lyricFontSize) * lyricExtraLinesNow
    } else 0f
    val lyricExtraH by animateDpAsState(
        targetValue = lyricExtraTargetDp.dp,
        animationSpec = islandGeometrySpring(settings, criticallyDamped = true),
        label = "lyricExtraH",
    )
    val stackItems = remember(state.current, state.whatsAppItems) { state.stackItems() }
    // AI chat card: content-sized. Before the first measurement a
    // 400 dp estimate is used; the cap keeps the card inside the fixed draw window.
    val aiMode = current is IslandActivity.Ai
    val aiMeasuredH = if (state.aiPanelHeightDp > 0) state.aiPanelHeightDp.dp else 400.dp
    val gameMediaMode = gameActive && (pendingMedia != null || current is IslandActivity.Media)
    val gamePanelHeightTarget = GameCapsuleSizing.expandedHeightDp(settings.gameCapsuleHeight).dp
    val gamePanelHeight by animateDpAsState(
        targetValue = gamePanelHeightTarget,
        animationSpec = islandGeometrySpring(settings, criticallyDamped = true),
        label = "gameExpandedHeight",
    )
    // Kartu expand game melebar sendiri bila lirik aktif lebih dari dua baris, lalu kembali ke lebar dasar.
    val gamePanelWidthTarget by remember(gameMediaForLayout, settings.gameCapsuleWidth, screenW, gameUiScale) {
        derivedStateOf {
            GameCapsuleSizing.expandedFitWidthDp(
                gameMediaForLayout,
                GameCapsuleSizing.expandedWidthDp(settings.gameCapsuleWidth, screenW),
                screenW,
                GameCapsuleSizing.livePositionMs(),
                gameUiScale,
            ).dp
        }
    }
    val gamePanelWidth by animateDpAsState(
        targetValue = gamePanelWidthTarget,
        animationSpec = islandGeometrySpring(settings, criticallyDamped = true),
        label = "gameExpandedWidth",
    )
    val gameExpandedOffset by animateDpAsState(
        targetValue = GameCapsuleSizing.expandedOffsetDp(settings.expandedOffsetY).dp,
        animationSpec = islandGeometrySpring(settings, criticallyDamped = true),
        label = "gameExpandedOffset",
    )
    val expandedH = if (aiMode) {
        // AI is a reading surface, so it gets its own near-full-height budget.
        // Reserve the capsule anchor, user Y offset and a small bottom safety margin.
        // the panel itself and the touch window use, so a stretched panel can never put its
        // chip row outside the touchable surface again.
        val aiCapDp = com.faris.island.core.WindowTuning.aiPanelCapDp(
            LocalConfiguration.current.screenHeightDp.toFloat(),
            compactH.value,
            settings.expandedOffsetY.toFloat()
        ).dp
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
    // Lebar host overlay (dp) mengikuti aktivitas. Kompak: lebar kapsul + ruang sisi (indikator WhatsApp),
    // ditambah ruang untuk geseran horizontal. Banner dan expanded memakai lebar konten masing-masing.
    // Lebar host dibaca dari sini untuk seluruh siklus buka-tutup, sehingga WindowManager tidak
    // mengukur ulang jendela di tengah animasi (center gravity tetap menjaga posisi kapsul).
    // Mengapa tidak mengikuti state saja: jendela WRAP_CONTENT yang berubah lebar saat state berganti
    // bisa diposisikan ulang oleh WindowManager dan membuat kapsul tampak bergeser.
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
    // Cover tutup: progress saat shell SUDAH sepenuhnya di dalam kapsul (dihitung dari geometri yang sama
    // dengan render shell). Kapsul tetap opaque sampai titik ini, lalu baru memudar.
    val closeGeo = remember(
        shellW, shellH, shellTop, horizontalOffset, closeTargetW.value, closeTargetH.value,
        compactW, capsuleW, compactH, gameActive, gameMediaMode, morphCapsuleKind, settings.elasticity, landscapeNow
    ) {
        CloseGeometry(
            shellWDp = shellW.value,
            shellHDp = shellH.value,
            shellTopDp = shellTop.value,
            offsetDp = horizontalOffset.value,
            // Landscape: batas kecil supaya ujung tutup selalu di bawah ukuran kapsul. Potret tidak berubah.
            rx = closeEndScaleX(closeTargetW.value, shellW.value, if (landscapeNow) 0.01f else 0.2f),
            ry = closeEndScaleY(closeTargetH.value, shellH.value, if (landscapeNow) 0.01f else 0.1f),
            capWDp = (if (gameActive) capsuleW else compactW).value,
            capHDp = compactH.value,
            // Bottom: 1:1 with the spring's extension (fraction of the body travel), no tuning gain.
            bottomGain = 1f,
            // Sides: area-preserving approximation (body length ≈ 0.75 × shell height).
            sideGain = JELLY_SIDE_RATIO
        )
    }
    // Catatan penutupan (cover) dicatat sekali per perubahan slider/geometri, lalu diganti bila berubah.
    val closeCover = remember(closeGeo, settings.expandedCornerRadius, settings.elasticity, morphCapsuleKind) {
        CloseProfileCache.coverFor(closeGeo, settings.expandedCornerRadius, settings.elasticity, morphCapsuleKind)
    }
    // Titik kontak tutup (progress layar saat shell menyentuh kapsul). Denyut kapsul dipasang di sini.
    val closeContact = remember(closeGeo) { closeContactProgress(closeGeo) }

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
                            // Tapping it summons the assistant card, except while the idle eyes are on:
                            // then a tap does nothing (the eyes only look).
                            .then(if (settings.idleEyes) Modifier else Modifier.clickable { IslandBus.pushAi() })
                    ) {
                        if (settings.idleEyes) IdleEyes(Modifier.fillMaxSize())
                    }
                }
            }
            islandState == IslandState.BANNER -> {
                val availableBannerWidth = bannerLaneW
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
                // The indicator uses one bounded spring for scale and a short fade for opacity.
                androidx.compose.animation.AnimatedVisibility(
                    visible = state.whatsAppItems.isNotEmpty() && !landscapeNow,
                    enter = fadeIn(islandTween(180)) + scaleIn(speedSpring(dampingRatio = 1f, stiffness = 520f), initialScale = 0.55f),
                    exit = fadeOut(islandTween(140)) + scaleOut(speedSpring(dampingRatio = 1f, stiffness = 520f), targetScale = 0.55f)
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
                    transitionSpec = { fadeIn(islandTween(200)) togetherWith fadeOut(islandTween(180)) },
                    label = "bannerSwap",
                    modifier = Modifier.zIndex(-1f)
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
                                    onFloatDragState = { com.faris.island.core.IslandBus.setFloatDragging(it) },
                                    onFloatOpen = { x, y ->
                                        // The notification may be dismissed by Android while the
                                        // finger is still dragging. Never launch a floating activity
                                        // from a stale banner identity; there is then no window to
                                        // leave behind or intercept touches.
                                        val latest = IslandBus.state.value
                                        val stillAvailable = latest.islandState == IslandState.BANNER &&
                                            (latest.current as? IslandActivity.WhatsApp)?.id == wa.id &&
                                            latest.whatsAppItems.any { it.id == wa.id }
                                        if (stillAvailable &&
                                            com.faris.island.core.Controls.openChatFloating(context, wa.contentIntent, wa.packageName, x, y)) {
                                            IslandBus.clearWhatsApp(wa.id)
                                        }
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
                    if (islandState == IslandState.COMPACT && !panelShown && !jellyBusy) {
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
                                    LandscapeGameCapsuleSlot(
                                        media = capsuleActivity,
                                        widthDp = capsuleW,
                                        heightDp = compactH,
                                        hidden = gameCapsuleHidden,
                                        visibility = gameCapsuleVisibility,
                                        landscape = landscapeNow,
                                        uiScale = settings.gameUiScalePct / 100f,
                                        onTap = { runGesture(settings.tapAction, capsuleActivity, false) },
                                        onToggleHidden = { com.faris.island.core.GameMode.toggleCapsuleHidden() },
                                        onDoubleTap = { com.faris.island.core.Controls.playPause() }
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
                                // latency when the action is real (play/pause on music). Chat/call
                                // capsules tap instantly instead.
                                hasDoubleTap = TapRouting.doubleTapWindowEnabled(hasDoubleTap, capsuleActivity is IslandActivity.Media),
                                hasLongPress = hasLongPress
                            )
                            }
                        }
                        // Keep the unread marker visible in COMPACT when WhatsApp is queued.
                        // Same bounded scale spring and fade as the banner branch.
                        androidx.compose.animation.AnimatedVisibility(
                            visible = state.whatsAppItems.isNotEmpty() && !(gameActive && gameCapsuleHidden),
                            enter = fadeIn(islandTween(180)) + scaleIn(speedSpring(dampingRatio = 1f, stiffness = 520f), initialScale = 0.55f),
                            exit = fadeOut(islandTween(140)) + scaleOut(speedSpring(dampingRatio = 1f, stiffness = 520f), targetScale = 0.55f)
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
                        // One critically damped morph progress owns the shell geometry and is
                        // clamped to the resting card bounds. The window needs no overshoot buffer.
                        val stageHeight = maxOf(
                            (if (gameMediaMode) panelTop else panelTop.coerceAtLeast(compactH)) + expandedH,
                            (if (gameMediaMode) shellTop else shellTop.coerceAtLeast(compactH)) + shellH
                        ).coerceAtLeast(compactH)
                        Box(
                            modifier = Modifier
                                .width(sceneWidthDp * 1.12f)
                                .height(stageHeight * 1.12f),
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
                                        // Compact capsule and expanded shell are exact opacity complements.
                                        // Reversing the morph simply retraces the same hand-off curve.
                                        val p = progress.value.coerceIn(0f, 1f)
                                        // Kapsul: alpha dan skala dasar saja. Tanpa jelly kontur, tanpa perhitungan per frame.
                                        alpha = (if (simpleMode) SimpleGeometry.capsuleAlpha(p)
                                        else capsuleFaceAlpha(shellLagProgress(p), closeCover)) * capsuleDragAlpha
                                        // Memball satu kali saat shell masuk ke kapsul (tutup saja). Satu lobus, bukan pegas berulang.
                                        // Satu reaksi kapsul: kompresi penerimaan (buka) atau pantulan di titik kontak (tutup).
                                        val sy = if (simpleMode || landscapeNow) 1f else capsuleImpactScaleY(
                                            reveal = p,
                                            contact = closeContact,
                                            closeMix = impactMix.value,
                                            bouncy = settings.elasticity.name != "NONE"
                                        )
                                        // Kapsul yang menekan ke dalam juga sedikit melebar, seperti bola yang gepeng.
                                        scaleY = sy
                                        scaleX = 1f + (1f - sy) * 0.5f
                                        transformOrigin = TransformOrigin(0.5f, 0f)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                if (capsuleFading) receiverAct?.let { receiver ->
                                    if (gameActive) {
                                        val gameReceiver = receiver as? IslandActivity.Media
                                            ?: pendingMedia ?: (current as? IslandActivity.Media)
                                        if (gameReceiver != null) {
                                            // Kapsul lirik disembunyikan selama banner tampil, lalu kembali tanpa morph.
                                            if (islandState != IslandState.BANNER) LandscapeGameCapsuleSlot(
                                                media = gameReceiver,
                                                widthDp = capsuleW,
                                                heightDp = compactH,
                                                hidden = gameCapsuleHidden,
                                                visibility = gameCapsuleVisibility,
                                                landscape = landscapeNow,
                                                uiScale = settings.gameUiScalePct / 100f,
                                                onTap = { runGesture(settings.tapAction, gameReceiver, false) },
                                                onToggleHidden = { com.faris.island.core.GameMode.toggleCapsuleHidden() },
                                                onDoubleTap = { com.faris.island.core.Controls.playPause() }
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
                                // The closing silhouette must be a real capsule, not a scaled rounded
                                // rectangle. Its corner radii are computed in the panel's local space
                                // and compensated for the non-uniform X/Y morph scale below.
                                // Mode game landscape: kartu istirahat berbentuk persegi (radius 0), jadi morph memakai klip yang sama dengan potret.
                                val endCorner = if (gameMediaMode) 0f else settings.expandedCornerRadius.toFloat()
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopCenter)
                                        // Keep the morphing surface behind the real capsule.
                                        .zIndex(1f)
                                        .offset(y = shellTop)
                                        .width(shellW)
                                        .height(shellH + JELLY_MARGIN_DP.dp)
                                        // ke bentuk shell, sehingga bayangan yang digeser keluar bentuk ikut terpotong dan tidak
                                        // pernah terlihat. Di sini bayangan digambar tanpa klip; konten shell tetap di-clip.
                                    , contentAlignment = Alignment.Center
                                ) {
                                    // No independent black backing is drawn here. CompactIsland already
                                    // supplies the opaque AMOLED pill; fading a second Color.Black skin
                                    // back in during close was the silhouette behind the shrinking glass.
                                    // Expanded controls/metadata leave through their own reverse stagger.
                                    // Read in the layer phase only.
                                    // Child panels own their progress-driven entrances/exits. The shell
                                    // already performs the only parent morph, so no second alpha/scale layer
                                    // is stacked around the entire content tree.
                                    val shellRadiusDpCache = remember { intArrayOf(-1) }
                                    val shellShapeMap = remember { HashMap<Int, RoundedCornerShape>() }
                                    val shellShapeCache = remember { arrayOf<androidx.compose.ui.graphics.Shape>(androidx.compose.ui.graphics.RectangleShape) }
                                    Box(
                                        Modifier
                                            .align(Alignment.TopStart)
                                            .width(shellW)
                                            .height(shellH)
                                            .graphicsLayer {
                                                // Satu layer untuk morph dan melar bawah. Melar = pegas bottomStretch (akhir buka).
                                                val reveal = progress.value.coerceIn(0f, 1f)
                                                val bottomLobe = bottomStretch.value
                                                val m = shellProgressOf(reveal)
                                                val baseScaleX = closeShellScaleX(m, closeGeo.rx, closeGeo.sideGain, 0f, 0f).coerceAtLeast(0.05f)
                                                val shellTopNowDp = closeShellTopDp(closeGeo, m)
                                                val baseHeightDp = closeShellBottomDp(closeGeo, m, 0f) - shellTopNowDp
                                                val baseScaleY = (baseHeightDp / shellH.value.coerceAtLeast(1f)).coerceAtLeast(0.0001f)
                                                val maxSx = (sceneWidthDp.value / shellW.value.coerceAtLeast(1f)).coerceAtLeast(1f)
                                                // Jelly: bagian bawah melar -> sisi menyempit; memantul -> sisi melebar (berlawanan,
                                                // seperti jellySidePulse). Dengan JELLY_SIDE_RATIO, luas kira-kira tetap.
                                                val sideLobe = (1f - sideSquashRatio(settings) * bottomLobe).coerceAtLeast(0.3f)
                                                val sx = (baseScaleX * sideLobe).coerceIn(0.3f, maxSx)
                                                val sy = (baseScaleY * (1f + bottomLobe)).coerceAtLeast(0.1f)
                                                scaleX = sx
                                                scaleY = sy
                                                transformOrigin = TransformOrigin(0.5f, 0f)
                                                translationX = horizontalOffset.toPx() * (1f - m)
                                                translationY = (shellTopNowDp - shellTop.value) * density
                                                compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Auto
                                                // Fungsi progress saja (tanpa arah): tidak ada lompatan saat tap dibalik.
                                                alpha = smooth(reveal, 0f, 0.03f)
                                                val (topDp, _) = islandMorphRadiiDp(
                                                    compactHeightDp = compactH.value,
                                                    expandedCornerRadiusDp = endCorner,
                                                    reveal = reveal,
                                                    kind = morphCapsuleKind
                                                )
                                                // Radius fisik dibagi skala lokal, dikuantisasi per 2 dp dan di-cache di map
                                                // agar tidak mengalokasikan RoundedCornerShape atau membatalkan RenderNode outline tiap frame.
                                                val rDp = if (reveal >= 0.995f && abs(sy - 1f) < 0.08f && abs(sx - 1f) < 0.08f) {
                                                    endCorner.roundToInt().coerceAtLeast(0)
                                                } else {
                                                    val rRawDp = minOf(
                                                        topDp / sx.coerceAtLeast(0.001f),
                                                        topDp / sy.coerceAtLeast(0.001f)
                                                    )
                                                    val maxDp = (minOf(size.width, size.height) * 0.5f / density).toInt()
                                                    (((rRawDp / 2f).roundToInt()) * 2).coerceIn(0, maxDp.coerceAtLeast(0))
                                                }
                                                if (rDp != shellRadiusDpCache[0]) {
                                                    shellRadiusDpCache[0] = rDp
                                                    shellShapeCache[0] = shellShapeMap.getOrPut(rDp) { RoundedCornerShape(rDp.dp) }
                                                }
                                                clip = true
                                                shape = shellShapeCache[0]
                                                shadowElevation = 0f
                                            }
                                    ) {
                                    LiquidReveal(
                                        state = act,
                                        // Mode game: lagu berganti dianggap konten yang sama, tanpa animasi reveal ulang
                                        contentKey = { if (gameActive) "game-media" else it.id },
                                        enabled = settings.liquidExpand && !gameActive,
                                        // Pergantian konten: pegas kritis, bukan pegas memantul kedua di atas morph.
                                        shapeSpec = islandMorphSpring(settings, criticallyDamped = true),
                                        fadeSpec = islandFadeSpring(settings)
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
                                                    onCollapse = { IslandBus.collapseDeliberate() },
                                                    openProgress = { progress.value.coerceIn(0f, 1f) },
                                                    touchLight = true,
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
                                                    onCollapse = { IslandBus.collapseDeliberate() },
                                                    openProgress = { progress.value.coerceIn(0f, 1f) },
                                                    touchLight = true,
                                                )
                                            }
                                        }
                                    } else {
                                    ExpandedIsland(
                                        open = islandState == IslandState.EXPANDED,
                                        lyricExtraDp = lyricExtraH,
                                        animationSpeed = settings.morphSpeedSettings(landscapeNow).animationSpeed.motionSpeed(),
                                        activity = a,
                                        glassConfig = state.glassConfig,
                                        showLyrics = settings.showLyrics,
                                        expandedWidthDp = shellW.value.roundToInt(),
                                        expandedMinHeightDp = shellH.value.roundToInt(),
                                        // so its measured height can never exceed the host window.
                                        aiPanelMaxHeightDp = shellH.value.roundToInt(),
                                        showAlbumBackground = settings.showAlbumBackground,
                                        lowPowerMode = reducedMotion,
                                        lyricFontSize = settings.lyricFontSize,
                                        lyricFontWeight = settings.lyricFontWeight,
                                        glassSweepEnabled = settings.glassSweepEnabled,
                                        sweepAllowed = !systemAnimationsOff && !settings.lowEndMode,
                                        glassSweepOpacity = settings.glassSweepOpacity,
                                        glassSweepDurationMs = settings.glassSweepDurationMs,
                                        backgroundOpacity = settings.backgroundOpacity,
                                        edgeLensStrength = settings.edgeLensStrength,
                                        opticalCard = settings.newMusicStyle,
                                        touchLight = true,
                                        newStyleDepth = settings.newStyleDepth,
                                        newPlayerWaves = settings.newPlayerWaves,
                                        progressWave = settings.progressWave,
                                        newPlayerGradient = settings.newPlayerGradient,
                                        newArtworkStyle = if (settings.newMusicStyle) settings.newArtworkStyle else NewArtworkStyle.STANDARD,
                                        newCardTint = settings.newCardTint,
                                        newCardOutlineDp = settings.newCardOutlineDp,
                                        newCardOutlineOpacity = settings.newCardOutlineOpacity,
                                        newStyleBlur = settings.newStyleBlurStrength,
                                        newStyleTint = settings.newStyleTintOpacity,
                                        themeMode = islandThemeName,
                                        onAiHeightDp = { IslandBus.setAiPanelHeight(it) },
                                        hapticsEnabled = settings.hapticsEnabled,
                                        cornerRadiusDp = settings.expandedCornerRadius,
                                        openProgress = { progress.value.coerceIn(0f, 1f) },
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
            val exitW = bannerLaneW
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
                    .zIndex(-1f)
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
            is IslandActivity.Call -> Controls.showCallScreen(context)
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

/**
 * Kapsul game landscape dengan tekan-lama untuk sembunyi/tampil. Dipakai oleh kedua jalur render
 * (compact dan layer morph) agar perilakunya sama. Hitbox (ukuran slot) tidak pernah berubah; yang
 * hilang hanya visual, dan saat tersembunyi overlay transparan khusus menangani tekan-lama untuk tampil lagi.
 */
@Composable
private fun LandscapeGameCapsuleSlot(
    media: IslandActivity.Media,
    widthDp: Dp,
    heightDp: Dp,
    hidden: Boolean,
    visibility: Animatable<Float, AnimationVector1D>,
    landscape: Boolean,
    uiScale: Float,
    onTap: () -> Unit,
    onToggleHidden: () -> Unit,
    onDoubleTap: () -> Unit
) {
    val latestHidden by rememberUpdatedState(hidden)
    val latestOnTap by rememberUpdatedState(onTap)
    val latestOnDoubleTap by rememberUpdatedState(onDoubleTap)
    val latestOnToggle by rememberUpdatedState(onToggleHidden)
    // Saat sudah sepenuhnya tersembunyi (alpha 0), konten tidak di-compose sama sekali: gelombang dan
    // lirik di dalamnya ikut berhenti, dan tidak ada yang digambar. derivedStateOf hanya memicu
    // recompose saat melewati ambang, bukan setiap frame fade.
    val fullyHidden by remember { derivedStateOf { visibility.value <= 0.001f } }
    Box(Modifier.width(widthDp).height(heightDp), contentAlignment = Alignment.Center) {
        if (!fullyHidden) Box(
            Modifier.fillMaxSize().graphicsLayer {
                // Fade only; the capsule's own press feedback owns scale.
                alpha = visibility.value.coerceIn(0f, 1f)
            }
        ) {
            GameCapsule(
                media = media,
                widthDp = widthDp,
                heightDp = heightDp,
                onTap = { if (!latestHidden) latestOnTap() },
                // Saat tersembunyi, tekan-lama ditangani overlay di bawah; hanya satu handler yang aktif.
                onLongPress = if (landscape && !hidden) ({ latestOnToggle() }) else null,
                onDoubleTap = { if (!latestHidden) latestOnDoubleTap() },
                // Geser kiri-kanan ganti lagu. Tidak aktif saat disembunyikan (sentuhan ditangani service).
                onSwipeTrack = { next -> if (!latestHidden) { com.faris.island.core.IslandBus.noteTrackSwipe(); if (next) com.faris.island.core.Controls.next() else com.faris.island.core.Controls.prev() } },
                uiScale = uiScale
            )
        }
        // Saat tersembunyi, sentuhan di area ini ditangani service (TouchForwardingView), bukan di sini:
        // tap biasa diteruskan ke sistem, tekan-lama menampilkan kapsul lagi.
    }
}

