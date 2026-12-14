package com.faris.island.service

import android.accessibilityservice.AccessibilityService
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.widget.FrameLayout
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.faris.island.IslandApplication
import com.faris.island.core.CutoutProfile
import com.faris.island.core.IslandBus
import com.faris.island.core.IslandState
import com.faris.island.core.IslandUiState
import com.faris.island.data.IslandSettings
import com.faris.island.island.IslandRoot
import com.faris.island.util.CutoutDetector
import com.faris.island.util.IslandDiagnostics
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * AccessibilityService hosts TYPE_ACCESSIBILITY_OVERLAY (required over status bar).
 * Applies live settings and creates the overlay only while notch/activity content is visible.
 */
class IslandAccessibilityService : AccessibilityService(), LifecycleOwner, SavedStateRegistryOwner {

    private val job = SupervisorJob()
    private val scope = CoroutineScope(Dispatchers.Main + job + kotlinx.coroutines.CoroutineExceptionHandler { _, e -> com.faris.island.util.IslandDiagnostics.recordError("AccessibilityService", "coroutine", e) })

    private lateinit var windowManager: WindowManager
    private var overlayView: ComposeView? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var touchView: TouchForwardingView? = null
    private var touchLayoutParams: WindowManager.LayoutParams? = null
    private val touchHandler = Handler(Looper.getMainLooper())
    /** Evaluasi ulang kapsul setelah buka kunci. Satu objek agar bisa dibatalkan saat layar terkunci lagi. */
    private val overlayRetryRunnable = Runnable {
        if (!com.faris.island.core.ScreenState.locked.value) {
            val show = shouldShowOverlay(settingsFlow.value, IslandBus.state.value)
            IslandDiagnostics.recordLazy("OVERLAY_RETRY") { "show=$show overlayAttached=${overlayView?.isAttachedToWindow == true}" }
            updateOverlayPresence(show)
        }
    }
    private var lastTouchBounds: String = ""
    /** Ukuran jendela sentuh kartu normal (x, y, w, h) saat tap-catcher aktif; null bila tidak aktif. */
    private var catcherRestore: IntArray? = null
    // The renderer animates EXPANDED -> COMPACT for roughly 0.5-0.7 s. The separate
    // transparent touch window must not shrink to compact bounds during that morph.
    // Layout callbacks can arrive after the state callback and used to replace the
    // 250 ms state debounce with a 48 ms draw-layout debounce, moving the hit target
    // while the card was still visibly closing.
    private var lastTouchBoundsState: IslandState? = null
    private var closeMorphHoldUntilMs: Long = 0L
    // Saat panel baru terbuka, jendela sentuh masih menyesuaikan ukuran. Tap di luar pada saat itu
    // bukan niat menutup, jadi diabaikan selama jeda singkat ini (lihat outsideTapMayCollapse).
    private var expandedSinceMs: Long = 0L
    // Jeda setelah panel terbuka sebelum tap di luar diterima. Tidak lagi menunggu morph selesai:
    // pantulan pegas bisa berjalan lama dan membuat tap di luar terasa tidak merespons.
    private val OUTSIDE_TAP_SETTLE_MS = 150L
    private var lastCollectedIslandState: IslandState? = null
    private var lastSettingsFingerprint: Int = 0
    private var settingsEmissionCount = 0L
    private var lastSettingsEmissionAt = 0L
    private val touchBoundsUpdate = Runnable { updateTouchWindow("settled") }
    private var overlayLayoutListener: View.OnLayoutChangeListener? = null
    // Avoid issuing identical WindowManager updates for every DataStore emission.
    private var lastAppliedWindowY: Int? = null
    /** Left edge (px) of the drawing window's lane. Centred on screen, so the capsule never moves. */
    private var drawLaneX = 0
    /** True while the drawing surface is reduced to the compact capsule bounds. */
    private var windowShrunk = false
    private var shrinkScheduled = false
    private val shrinkHandler = Handler(Looper.getMainLooper())
    private val shrinkRunnable = Runnable { shrinkWindowToCapsule() }
    private var serviceConnected = false
    private var lastLoggedIslandState: IslandState? = null
    private val SHRINK_AFTER_MS = 2_500L
    // Keep only the capsule-sized surface while idle. The state collector grows the window
    // before Compose renders a banner/expanded state; the morph's pre-roll gives the new surface
    // two frames to settle before the first visible transition frame.
    private val windowShrinkAllowed = true
    // Measured once before the first overlay is created; refreshed on configuration changes.
    @Volatile private var displayWidthDp: Int = 0
    @Volatile private var displayHeightDp: Int = 0
    @Volatile private var displayDensity: Float = 1f
    @Volatile private var displayWidthPx: Int = 0
    @Volatile private var displayHeightPx: Int = 0
    private var displayListener: android.hardware.display.DisplayManager.DisplayListener? = null
    private var lastDisplaySig = ""

    // Seeded from DeviceProfile.lowEndRender (set in IslandApplication.onCreate, before this
    // service or any overlay Composable exists) rather than the IslandSettings() default.
    // lowEndRender is true for BOTH confirmed Low-End and UNRESOLVED (the preference isn't known
    // yet — fresh install, or upgrading from a build predating the fast flag): the safe path is
    // the same in either case. Without this, the first overlay frame — which can be created
    // before app.settingsRepository.settings (DataStore) has emitted — would carry
    // lowEndMode=false, and IslandRoot's SideEffect would push that stale default into
    // DeviceProfile, briefly re-arming premium shader/backdrop creation for a user whose saved
    // (or not-yet-known) preference was Low-End.
    private val settingsFlow = MutableStateFlow(
        IslandSettings(lowEndMode = com.faris.island.core.DeviceProfile.lowEndRender)
    )

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateRegistryController = SavedStateRegistryController.create(this)

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val savedStateRegistry: SavedStateRegistry
        get() = savedStateRegistryController.savedStateRegistry

    private var callMonitor: CallMonitor? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        // Android may re-deliver the connection callback to the same instance.
        // Keep collectors and listeners single-instance rather than multiplying them.
        if (serviceConnected) {
            updateOverlayPresence(shouldShowOverlay(settingsFlow.value, IslandBus.state.value))
            return
        }
        serviceConnected = true
        isRunning = true
        instance = this
        IslandDiagnostics.recordLazy("SERVICE_CONNECTED") { "display service connected" }
        savedStateRegistryController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)

        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        measureDisplayProfile()
        // Setelah restart dalam keadaan landscape tidak ada onConfigurationChanged, jadi GameMode salah mengira
        // HP masih potret (kapsul potret tergambar di landscape). Baca orientasi nyata sekali saat tersambung.
        com.faris.island.core.GameMode.onOrientation(
            resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
        )
        scheduleTouchWindowUpdate("boot-orientation")
        IslandBus.setCutout(CutoutDetector.detect(this))
        lastTouchBoundsState = IslandBus.state.value.islandState
        registerDisplayListener()
        callMonitor?.stop()
        callMonitor = CallMonitor(this, scope).also { runCatching { it.start() } }

        // Collect settings live — layout, glass, and enabled flag
        val app = applicationContext as? IslandApplication
        if (app != null) {
            scope.launch {
                IslandBus.floatDragging.collect { setFloatDragFullscreen(it) }
            }
            // Safety net: if Android removes/replaces the notification while the pointer
            // coroutine is being disposed, onDragCancel is not guaranteed to run. Observe
            // both the drag flag and the authoritative banner state so the fullscreen
            // drawing/touch windows are restored immediately when that banner no longer exists.
            scope.launch {
                combine(IslandBus.floatDragging, IslandBus.state) { dragging, state ->
                    dragging && (state.islandState != IslandState.BANNER ||
                        (state.current as? com.faris.island.core.IslandActivity.WhatsApp)?.let { active ->
                            state.whatsAppItems.any { it.id == active.id }
                        } != true)
                }.distinctUntilChanged().collect { staleDrag ->
                    if (staleDrag) IslandBus.setFloatDragging(false)
                }
            }
            scope.launch {
                app.settingsRepository.settings.distinctUntilChanged().collect { s ->
                    val now = SystemClock.uptimeMillis()
                    settingsEmissionCount++
                    val fingerprint = s.hashCode()
                    val delta = if (lastSettingsEmissionAt == 0L) 0L else now - lastSettingsEmissionAt
                    IslandDiagnostics.recordLazy("SETTINGS_APPLIED") { "count=$settingsEmissionCount deltaMs=$delta changed=${fingerprint != lastSettingsFingerprint} enabled=${s.enabled} hideStatusIcons=${s.hideStatusIcons} x=${s.offsetX} y=${s.offsetY} diagnostics=${s.diagnosticsEnabled}" }
                    lastSettingsEmissionAt = now
                    lastSettingsFingerprint = fingerprint
                    settingsFlow.value = s
                    com.faris.island.core.IslandBus.applyMusicOnlyChange(s.musicOnly)
                    applyLayout(s)
                    IslandBus.setGlassConfig(s.glassConfig)
                    // Create the Compose overlay only while it needs to be visible.
                    updateOverlayPresence(shouldShowOverlay(s, IslandBus.state.value))
                }
            }
        }

        observeVisibility()
        // First start (or restart): bind the notification listener now so music and banners work at once.
        com.faris.island.service.WhatsAppNotificationListener.ensureConnected(this)
        // Cold start after long idle: AiLauncherActivity may have requested the AI panel before
        // this service finished binding. Apply current bus state immediately so the AI card
        // appears without waiting for the next settings/state emission.
        android.os.Handler(android.os.Looper.getMainLooper()).post {
            // Event: service bound after long idle. Deliver any pending AI summon once.
            if (IslandBus.pendingAiSummon) IslandBus.pushAi()
            updateOverlayPresence(shouldShowOverlay(settingsFlow.value, IslandBus.state.value))
            applyLayout(settingsFlow.value)
            scheduleTouchWindowUpdate("service-connected")
            if (IslandBus.state.value.current is com.faris.island.core.IslandActivity.Ai) {
                IslandBus.markAiSummonPresented()
            }
        }
    }

    /** Measure the real display before composing any island content.
     * Real metrics include the full display bounds; dp conversion is cached until
     * Android reports a configuration/display change.
     */
    private fun measureDisplayProfile(log: Boolean = true) {
        // Real window bounds (full display, including system bars and cutout area), Android 11+ API.
        val bounds = runCatching { windowManager.currentWindowMetrics.bounds }.getOrNull()
        val widthPx = bounds?.width()?.takeIf { it > 0 } ?: resources.displayMetrics.widthPixels
        val heightPx = bounds?.height()?.takeIf { it > 0 } ?: resources.displayMetrics.heightPixels
        displayWidthPx = widthPx
        displayHeightPx = heightPx
        displayDensity = resources.displayMetrics.density.takeIf { it > 0f } ?: 1f
        displayWidthDp = (widthPx / displayDensity).toInt().coerceAtLeast(240)
        displayHeightDp = (heightPx / displayDensity).toInt().coerceAtLeast(320)
        if (log) IslandDiagnostics.recordLazy("DISPLAY_PROFILE") { "${widthPx}x${heightPx}px density=$displayDensity dp=${displayWidthDp}x${displayHeightDp}" }
    }

    private var lastConfigOrientation = android.content.res.Configuration.ORIENTATION_UNDEFINED

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        val orientationNow = newConfig.orientation
        if (orientationNow != lastConfigOrientation) {
            if (lastConfigOrientation != android.content.res.Configuration.ORIENTATION_UNDEFINED) {
                WhatsAppNotificationListener.onOrientationChanged()
            }
            lastConfigOrientation = orientationNow
        }
        // Update game-mode state BEFORE recomputing lane/touch geometry. The previous order
        // measured the rotated display while GameMode still held the portrait value, leaving
        // the first landscape frame with a narrow stale overlay window on some devices.
        val wasGameMode = com.faris.island.core.GameMode.active.value
        com.faris.island.core.GameMode.onOrientation(
            newConfig.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
        )
        if (::windowManager.isInitialized) onDisplayChanged("configuration")
        if (::windowManager.isInitialized) updateOverlayPresence(shouldShowOverlay(settingsFlow.value, IslandBus.state.value))
        if (wasGameMode != com.faris.island.core.GameMode.active.value) {
            applyLayout(settingsFlow.value)
            scheduleTouchWindowUpdate("game-orientation")
        }
    }

    /** Rotation, fold/unfold, density or resolution change: re-measure and re-read the cutout. */
    private fun onDisplayChanged(reason: String) {
        // DisplayListener fires for brightness and other non-geometry changes too. Re-laying out the window
        // for those cost CPU and battery on every call, so act only when size, density or rotation changed.
        measureDisplayProfile(log = false)
        val sig = "$displayWidthPx,$displayHeightPx,$displayDensity"
        if (sig == lastDisplaySig) return
        lastDisplaySig = sig
        IslandDiagnostics.recordLazy("DISPLAY_PROFILE") { "${displayWidthPx}x${displayHeightPx}px density=$displayDensity dp=${displayWidthDp}x${displayHeightDp} reason=$reason" }
        com.faris.island.util.BitmapRelease.ledger("display:$reason")
        IslandDiagnostics.recordResourceSnapshot("display:$reason")
        CutoutDetector.invalidate()
        IslandBus.setCutout(CutoutDetector.detect(this))
        // Saat seret banner ke jendela melayang, window sedang dibuka layar penuh: jangan ditimpa ukuran lane.
        if (floatDragSaved == null) layoutParams?.let { lp ->
            val (laneW, laneX) = drawLane(settingsFlow.value)
            drawLaneX = laneX
            lp.width = laneW
            lp.x = laneX
            lp.height = targetWindowHeightPx(settingsFlow.value)
            lp.y = windowYPx(settingsFlow.value)
            lastAppliedWindowY = lp.y
            try { overlayView?.let { windowManager.updateViewLayout(it, lp) } } catch (_: Exception) {}
        }
        overlayView?.requestLayout()
        lastTouchBounds = ""
        scheduleTouchWindowUpdate(reason)
    }

    private fun registerDisplayListener() {
        if (displayListener != null) return
        val dm = getSystemService(DISPLAY_SERVICE) as? android.hardware.display.DisplayManager ?: return
        val l = object : android.hardware.display.DisplayManager.DisplayListener {
            override fun onDisplayAdded(displayId: Int) {}
            override fun onDisplayRemoved(displayId: Int) {}
            override fun onDisplayChanged(displayId: Int) {
                if (displayId == android.view.Display.DEFAULT_DISPLAY) this@IslandAccessibilityService.onDisplayChanged("display")
            }
        }
        displayListener = l
        dm.registerDisplayListener(l, touchHandler)
    }

    private fun unregisterDisplayListener() {
        val l = displayListener ?: return
        (getSystemService(DISPLAY_SERVICE) as? android.hardware.display.DisplayManager)?.unregisterDisplayListener(l)
        displayListener = null
    }

    /**
     * Lane (width px, left x px) of the drawing window for these settings. It covers the widest state the
     * island shows (expanded card, banner, or capsule with the WhatsApp side room) plus a small edge, and is
     * centred on the screen. It never depends on the animation, so it changes only with settings or rotation.
     */
    private fun drawLane(s: IslandSettings): Pair<Int, Int> {
        val density = resources.displayMetrics.density
        val screenPx = displayWidthPx.takeIf { it > 0 } ?: resources.displayMetrics.widthPixels
        val screenWdp = displayWidthDp.takeIf { it > 0 } ?: (screenPx / density).toInt()
        val state = IslandBus.state.value
        val notch = CutoutProfile.resolve(s.cutoutProfile, state.cutout, density, s.iphoneNotchWidth, s.iphoneNotchHeight)
        val compactW = notch.first.coerceIn(88, 480)
        // Match IslandRoot's anchor width in game mode too; using notch width here
        // under-reserved the lane when a wide landscape capsule was horizontally offset.
        val anchorW = if (com.faris.island.core.GameMode.active.value) {
            val media = state.pendingMedia ?: (state.current as? com.faris.island.core.IslandActivity.Media)
            maxOf(compactW, com.faris.island.island.GameCapsuleSizing.widthFor(media, s.gameCapsuleWidth, screenWdp,
                positionMs = com.faris.island.island.GameCapsuleSizing.livePositionMs(),
                compactHeightDp = com.faris.island.island.GameCapsuleSizing.compactHeightDp(s.gameCapsuleHeight).toFloat(),
                uiScale = s.gameUiScalePct / 100f))
        } else compactW
        val maxShiftDp = ((screenWdp - anchorW) / 2f - 28f).coerceAtLeast(0f)
        val shiftDp = if (com.faris.island.core.GameMode.active.value) 0f else
            (s.offsetX + CutoutProfile.autoShiftDp(s.cutoutProfile, state.cutout, screenWdp))
                .coerceIn(-maxShiftDp, maxShiftDp)
        // 56 dp WhatsApp side room is always reserved, so the lane never changes when a chat arrives.
        val compactSceneDp = anchorW + 56f + kotlin.math.abs(shiftDp) * 2f
        val expandedDp = s.expandedWidth.coerceIn(180, screenWdp.coerceAtLeast(180)).toFloat()
        val bannerDp = maxOf(s.compactBannerWidth, s.standardBannerWidth).toFloat()
        // Game lane follows the active compact capsule width; while expanded it reserves the full horizontal card.
        val gameLaneActive = com.faris.island.core.GameMode.active.value &&
            (state.pendingMedia != null || state.current is com.faris.island.core.IslandActivity.Media)
        // Lebar panel expand game: konstan (dari pengaturan), dipakai sebagai lebar lane di semua state.
        // Lane = lebar lirik terpanjang lagu ini (sekali per lagu), bukan per baris: window tidak bergeser saat lirik berganti.
        val gameDp = if (gameLaneActive)
            com.faris.island.island.GameCapsuleSizing.songLaneDp(
                state.pendingMedia ?: (state.current as? com.faris.island.core.IslandActivity.Media),
                s.gameCapsuleWidth, screenWdp,
                com.faris.island.island.GameCapsuleSizing.compactHeightDp(s.gameCapsuleHeight).toFloat(),
                s.gameUiScalePct / 100f
            ).toFloat()
        else 0f
        // Mode game: lebar lane hanya dari batas konten tetap (panel game dan banner dari pengaturan).
        // compactSceneDp ikut lebar lirik dan state, jadi tidak dipakai di mode game agar lane tidak berubah.
        val widest = if (gameLaneActive) maxOf(gameDp, bannerDp)
            else maxOf(compactSceneDp, expandedDp, bannerDp, gameDp)
        // Cadangan bulge untuk lebar gambar (jendela draw tetap NOT_TOUCHABLE, tidak menyerap sentuhan).
        val bulgeWidest = widest * com.faris.island.core.WindowTuning.BULGE_RESERVE
        val laneDp = com.faris.island.core.WindowTuning.laneWidthDp(screenWdp.toFloat(), bulgeWidest)
        val lanePx = kotlin.math.round(laneDp * density).toInt().coerceIn(1, screenPx)
        return lanePx to ((screenPx - lanePx) / 2).coerceAtLeast(0)
    }

    /** Window Y in px: the user's calibration plus the shift that centres the capsule on a punch hole below the top edge. */
    private fun windowYPx(s: IslandSettings): Int {
        // Landscape punya desain sendiri: selalu menempel ke tepi atas, kalibrasi Y potret tidak dipakai.
        if (com.faris.island.core.GameMode.landscapeState.value) return 0
        val density = resources.displayMetrics.density
        val state = IslandBus.state.value
        val capsuleH = CutoutProfile.resolve(s.cutoutProfile, state.cutout, density, s.iphoneNotchWidth, s.iphoneNotchHeight).second
        val auto = CutoutProfile.autoShiftYDp(s.cutoutProfile, state.cutout, density, capsuleH)
        return ((s.offsetY + auto) * density).toInt()
    }

    /** Fixed draw height (see WindowTuning): enough for the largest media card or banner. */
    private fun drawWindowFixedHeightPx(): Int {
        val d = resources.displayMetrics.density
        val screenPx = displayHeightPx.takeIf { it > 0 } ?: resources.displayMetrics.heightPixels
        val s = settingsFlow.value
        val gameState = IslandBus.state.value
        val gameMediaActive = com.faris.island.core.GameMode.active.value &&
            (gameState.pendingMedia != null || gameState.current is com.faris.island.core.IslandActivity.Media)
        val capsuleH = if (gameMediaActive) {
            com.faris.island.island.GameCapsuleSizing.compactHeightDp(s.gameCapsuleHeight).toFloat()
        } else CutoutProfile.resolve(
            s.cutoutProfile, gameState.cutout, d, s.iphoneNotchWidth, s.iphoneNotchHeight
        ).second.coerceIn(com.faris.island.core.CutoutProfile.PORTRAIT_HEIGHT_MIN_DP, 64).toFloat()
        val panelOpenNow = gameState.current is com.faris.island.core.IslandActivity.Ai
        val gameCard = if (gameMediaActive) {
            com.faris.island.island.GameCapsuleSizing.expandedHeightDp(s.gameCapsuleHeight).toFloat()
        } else 0f
        val card = if (gameMediaActive) gameCard else maxOf(
            (if (s.expandedMinHeight > 0) s.expandedMinHeight else 118).toFloat(),
            com.faris.island.island.mediaCardMinHeightDp(s.showLyrics, s.lyricFontSize).toFloat(),
            com.faris.island.core.WindowTuning.aiPanelWindowReserveDp(
                screenHeightDp = screenPx / d,
                capsuleHDp = capsuleH,
                offsetYDp = s.expandedOffsetY.coerceAtLeast(0).toFloat(),
                aiEnabled = s.aiEnabled,
                panelOpen = panelOpenNow
            )
        )
        // Reserve only the actual bounded jelly deformation, not the larger theoretical
        // unbounded spring overshoot. This keeps the lower-edge recoil inside the overlay
        // without allocating excess window height or surface memory.
        val travelDp = card + s.expandedOffsetY.coerceAtLeast(0).toFloat()
        val springReserve = travelDp * com.faris.island.island.jellyStretchGain(s.elasticity)
        val bulgeCard = card * com.faris.island.core.WindowTuning.BULGE_RESERVE + springReserve
        val required = com.faris.island.core.WindowTuning.drawWindowRequiredHeightDp(
            capsuleHDp = capsuleH,
            offsetYDp = if (gameMediaActive) com.faris.island.island.GameCapsuleSizing.expandedOffsetDp(s.expandedOffsetY).toFloat()
                else s.expandedOffsetY.coerceAtLeast(0).toFloat(),
            cardDp = bulgeCard,
            compactBannerHDp = s.compactBannerHeight.toFloat(),
            standardBannerHDp = s.standardBannerHeight.toFloat()
        )
        val heightDp = com.faris.island.core.WindowTuning.windowHeightDp(screenPx / d, required)
        return (heightDp * d).toInt().coerceAtLeast(1)
    }

    /** Height the drawing window should have right now: full, or capsule-only while it is shrunk. */
    private fun targetWindowHeightPx(s: IslandSettings): Int {
        // The flag is checked too: turning the feature off must restore the full height at once.
        if (!windowShrunk) return drawWindowFixedHeightPx()
        val d = resources.displayMetrics.density
        val capsuleH = CutoutProfile.resolve(
            s.cutoutProfile, IslandBus.state.value.cutout, d, s.iphoneNotchWidth, s.iphoneNotchHeight
        ).second.coerceIn(com.faris.island.core.CutoutProfile.PORTRAIT_HEIGHT_MIN_DP, 64).toFloat()
        // Must cover the touch bounds: updateTouchWindow uses compact height = notch height + 28 dp. A smaller
        // window made taps in the lower band reach a view that could not draw there, so they were lost.
        val touchH = CutoutProfile.resolve(
            s.cutoutProfile, IslandBus.state.value.cutout, d, s.iphoneNotchWidth, s.iphoneNotchHeight
        ).second + 28f
        val drawH = capsuleH + 16f
        return (maxOf(drawH, touchH) * d).toInt().coerceIn(1, drawWindowFixedHeightPx())
    }

    /** Idle capsule: shrink after a quiet period. Starts the timer once, so frequent state updates do not postpone it. */
    private fun scheduleWindowShrink() {
        if (!windowShrinkAllowed || windowShrunk || shrinkScheduled) return
        shrinkScheduled = true
        shrinkHandler.postDelayed(shrinkRunnable, SHRINK_AFTER_MS)
    }

    private fun shrinkWindowToCapsule() {
        shrinkScheduled = false
        if (overlayView == null || windowShrunk) return
        // Jangan ubah ukuran jendela selama morph bergerak; pengecilan dijadwalkan ulang saat morph selesai.
        if (com.faris.island.core.IslandMotionController.morphing.value) return
        if (IslandBus.state.value.islandState != IslandState.COMPACT) return
        windowShrunk = true
        IslandDiagnostics.recordLazy("WINDOW_SHRINK") { "to=capsule" }
        applyLayout(settingsFlow.value)
        // Tidak ada trim renderer saat capsule diam: cache yang dibuang akan dibangun ulang pada
        // state berikutnya (siklus major fault). Trim hanya saat layar mati (NativeTrim).
    }

    /** Restore the full content budget before an expanded/banner state or an owned touch. */
    private fun cancelWindowShrink(reason: String) {
        shrinkHandler.removeCallbacks(shrinkRunnable)
        shrinkScheduled = false
        if (!windowShrunk) return
        windowShrunk = false
        IslandDiagnostics.recordLazy("WINDOW_GROW") { "reason=$reason" }
        applyLayout(settingsFlow.value)
    }

    private fun createOverlay() {
        if (overlayView != null) return
        IslandDiagnostics.recordLazy("WINDOW_CREATE_BEGIN") { "architecture=two-window drawWidth=MATCH_PARENT touchWindow=transparent-forwarder gravity=TOP|START" }
        val s = settingsFlow.value
        // WRAP_CONTENT width + FLAG_NOT_TOUCH_MODAL:
        // - touches outside the island pass through → quick panel / status bar tetap bisa di-swipe
        // - FLAG_NOT_FOCUSABLE default: tidak mencuri fokus keyboard kecuali saat quick-reply
        // Created at the full content budget. After 8 seconds in COMPACT the drawing surface
        // shrinks once to capsule bounds; a state event grows it before an expanded/banner frame.
        // This avoids retaining a tall GPU surface throughout long music playback.
        val (laneW, laneX) = drawLane(s)
        drawLaneX = laneX
        val params = WindowManager.LayoutParams(
            laneW,
            drawWindowFixedHeightPx(),
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            baseFlags() or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            // Keep the overlay window itself centered in every state. Horizontal
            // calibration is applied inside the Compose scene with reserved side room,
            // so WRAP_CONTENT width changes cannot recenter/drag the capsule.
            x = laneX
            y = windowYPx(s)
            // ALWAYS draws into the cutout area on every edge/orientation (punch hole, notch, waterdrop).
            layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            // Never let a ROM push the overlay below the status bar: no system-bar insets are fitted.
            fitInsetsTypes = 0
            title = "DynamicIsland"
            // No fixed refresh request here: the rate is boosted only while the island animates or is touched.
        }
        layoutParams = params

        val view = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            // Explicitly transparent: when a system notification is dismissed and the
            // Compose content/window resizes, never expose the default View background.
            setBackgroundColor(android.graphics.Color.TRANSPARENT)
            setViewTreeLifecycleOwner(this@IslandAccessibilityService)
            setViewTreeSavedStateRegistryOwner(this@IslandAccessibilityService)
            setContent { OverlayContent() }
            clipChildren = false
            clipToPadding = false
            clipBounds = null
            // Drawing window is permanently MATCH_PARENT width. Touch is handled by a
            // second transparent window and forwarded here with screen-coordinate offsets.
            val boundsListener = View.OnLayoutChangeListener { v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom ->
                if (left == oldLeft && top == oldTop && right == oldRight && bottom == oldBottom) return@OnLayoutChangeListener
                val lp = this@IslandAccessibilityService.layoutParams ?: return@OnLayoutChangeListener
                // The WindowManager anchor is deliberately invariant. State-specific
                // horizontal placement belongs to the Compose content, not this window.
                if (!com.faris.island.core.IslandMotionController.morphing.value) {
                    scheduleTouchWindowUpdate("draw-layout")
                }
                if (lp.x != drawLaneX) {
                    lp.x = drawLaneX
                    try { windowManager.updateViewLayout(v, lp) } catch (_: Exception) {}
                }
            }
            overlayLayoutListener = boundsListener
            addOnLayoutChangeListener(boundsListener)
            // Touches are delivered by TouchForwardingView; this listener is retained
            // only for outside-touch notifications where the platform sends them.
            setOnTouchListener { _, event ->
                if (event.action == MotionEvent.ACTION_OUTSIDE) {
                    // Never auto-close BANNER (WhatsApp reply needs to stay open).
                    // Only collapse pure media EXPANDED when not typing a reply.
                    // The keyboard and other windows are outside the island: they must not close an
                    // open reply or an AI session while the composer/file picker window is open.
                    // open — an outside tap collapses it so the system is never blocked by an
                    // invisible or unattended panel. The chat itself lives in AiSession and is
                    // kept; the answer lands in history and is visible when the panel reopens.
                    collapseOnOutsideTap(event)
                    false
                } else {
                    false
                }
            }
        }
        overlayView = view
        try {
            windowManager.addView(view, params)
            com.faris.island.core.ScreenState.setOverlayAttached(true)
            IslandDiagnostics.recordLazy("DRAW_WINDOW_CREATED") { "x=${params.x} y=${params.y} w=${params.width} h=${params.height} flags=${params.flags}" }
            createTouchWindow()
            scheduleTouchWindowUpdate("created")
            attachMusicBackdrop(view)
        } catch (e: Exception) {
            com.faris.island.core.ScreenState.setOverlayAttached(false)
            // A partially-added view must not retain its Compose tree after an add failure.
            runCatching { windowManager.removeViewImmediate(view) }
            view.disposeComposition()
            if (overlayView === view) overlayView = null
            layoutParams = null
            IslandDiagnostics.recordLazy("WINDOW_CREATE_FAILED") { "${e.javaClass.simpleName}: ${e.message}" }
            if (com.faris.island.util.IslandDiagnostics.isEnabled()) e.printStackTrace()
        }
    }

    /** Whether the current gesture is owned by the island. Decided once on ACTION_DOWN, so a gesture never flips midway. */
    private var gestureOwned = false

    // ---- Kapsul game landscape yang disembunyikan ----
    // Saat kapsul disembunyikan, area kapsul dan indikatornya tidak boleh menyerap sentuhan biasa.
    // Sentuhan di area itu ditahan sebentar: bila lepas sebelum tekan-lama, sentuhannya diputar ulang
    // ke sistem/aplikasi di bawahnya (tap, atau geser bila jari bergerak). Bila ditahan sampai tekan-lama,
    // kapsul kembali tampil dan sisa sentuhan diabaikan.
    private var hiddenTouchActive = false
    private var hiddenTouchMoved = false
    private var hiddenLongFired = false
    private var hiddenDownX = 0f
    private var hiddenDownY = 0f
    private var hiddenLastX = 0f
    private var hiddenLastY = 0f
    private var hiddenDownAt = 0L
    /** True selama sentuhan yang diputar ulang sedang berjalan, agar tidak dihitung ulang sebagai sentuhan baru. */
    @Volatile private var hiddenReplayInFlight = false
    private val hiddenHandler: Handler by lazy { Handler(Looper.getMainLooper()) }
    private val hiddenLongPressRunnable = Runnable {
        if (hiddenTouchActive && !hiddenTouchMoved) {
            hiddenLongFired = true
            com.faris.island.core.GameMode.toggleCapsuleHidden()
        }
    }
    private val REPLAY_SETTLE_MS = 30L
    private val hiddenReplayReset = Runnable {
        hiddenReplayInFlight = false
        setTouchPassThrough(false)
    }
    private val hiddenTouchSlopPx: Float by lazy {
        android.view.ViewConfiguration.get(this).scaledTouchSlop.toFloat()
    }

    /** Zona sentuh kapsul game yang sedang disembunyikan: landscape, sesi game aktif, kapsul compact. */
    private fun hiddenCapsuleZone(): Boolean =
        com.faris.island.core.GameMode.landscapeState.value &&
            com.faris.island.core.GameMode.active.value &&
            com.faris.island.core.GameMode.capsuleHidden.value &&
            IslandBus.state.value.islandState == IslandState.COMPACT

    /**
     * True bila sentuhan ditangani di sini dan tidak boleh diteruskan ke Compose.
     * False bila sentuhan harus berjalan seperti biasa.
     */
    private fun handleHiddenCapsuleTouch(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                if (hiddenReplayInFlight || !hiddenCapsuleZone()) return false
                hiddenTouchActive = true
                hiddenTouchMoved = false
                hiddenLongFired = false
                hiddenDownX = event.rawX
                hiddenDownY = event.rawY
                hiddenLastX = hiddenDownX
                hiddenLastY = hiddenDownY
                hiddenDownAt = event.eventTime
                hiddenHandler.postDelayed(hiddenLongPressRunnable, com.faris.island.island.CAPSULE_LONG_PRESS_MS)
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (!hiddenTouchActive) return false
                hiddenLastX = event.rawX
                hiddenLastY = event.rawY
                val dx = hiddenLastX - hiddenDownX
                val dy = hiddenLastY - hiddenDownY
                if (!hiddenTouchMoved && kotlin.math.sqrt(dx * dx + dy * dy) > hiddenTouchSlopPx) {
                    hiddenTouchMoved = true
                    hiddenHandler.removeCallbacks(hiddenLongPressRunnable)
                }
                return true
            }
            MotionEvent.ACTION_POINTER_DOWN, MotionEvent.ACTION_POINTER_UP -> {
                // Jari kedua selama sentuhan yang sedang ditangani: tetap di sini, tidak bocor ke Compose.
                return hiddenTouchActive
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (!hiddenTouchActive) return false
                hiddenTouchActive = false
                hiddenHandler.removeCallbacks(hiddenLongPressRunnable)
                hiddenLastX = event.rawX
                hiddenLastY = event.rawY
                if (event.actionMasked == MotionEvent.ACTION_UP && !hiddenLongFired) {
                    replayHiddenTouch(
                        hiddenDownX, hiddenDownY, hiddenLastX, hiddenLastY,
                        moved = hiddenTouchMoved,
                        durationMs = event.eventTime - hiddenDownAt,
                    )
                }
                return true
            }
        }
        return false
    }

    /** Memutar ulang tap (atau geser bila jari bergerak) ke sistem di bawah kapsul lewat dispatchGesture. */
    private fun replayHiddenTouch(x0: Float, y0: Float, x1: Float, y1: Float, moved: Boolean, durationMs: Long) {
        val path = android.graphics.Path().apply {
            moveTo(x0, y0)
            if (moved) lineTo(x1, y1)
        }
        val duration = durationMs.coerceIn(60L, 400L)
        val stroke = android.accessibilityservice.GestureDescription.StrokeDescription(path, 0L, duration)
        val gesture = android.accessibilityservice.GestureDescription.Builder().addStroke(stroke).build()
        hiddenReplayInFlight = true
        // Jendela sentuh harus lewat (tidak bisa disentuh) selama tap diputar ulang; kalau tidak, tap itu
        // mendarat di jendela kapsul sendiri dan ditolak oleh hiddenReplayInFlight.
        setTouchPassThrough(true)
        // Pengaman: bila callback tidak pernah datang, status dilepas setelah 600 ms.
        hiddenHandler.removeCallbacks(hiddenReplayReset)
        hiddenHandler.postDelayed(hiddenReplayReset, 600L)
        // Jeda singkat agar perubahan flag sudah sampai ke pengirim input sebelum gestur diinjeksi.
        hiddenHandler.postDelayed({
            val ok = dispatchGesture(gesture, object : AccessibilityService.GestureResultCallback() {
                override fun onCompleted(gestureDescription: android.accessibilityservice.GestureDescription?) {
                    hiddenHandler.removeCallbacks(hiddenReplayReset)
                    hiddenHandler.postDelayed(hiddenReplayReset, 80L)
                }
                override fun onCancelled(gestureDescription: android.accessibilityservice.GestureDescription?) {
                    hiddenHandler.removeCallbacks(hiddenReplayReset)
                    hiddenHandler.post(hiddenReplayReset)
                }
            }, null)
            if (!ok) {
                hiddenHandler.removeCallbacks(hiddenReplayReset)
                hiddenHandler.post(hiddenReplayReset)
            }
        }, REPLAY_SETTLE_MS)
    }

    /** Transparent independent input window. It forwards touch events into the fixed-width renderer. */
    private fun createTouchWindow() {
        if (touchView != null) return
        val touch = TouchForwardingView(this) { event ->
            if (event.action == MotionEvent.ACTION_OUTSIDE) {
                // picker) guard the outside-tap collapse. A model that is merely generating no
                // longer keeps the big expanded surface above the system UI while the user is
                // clearly interacting with something else.
                collapseOnOutsideTap(event)
                return@TouchForwardingView false
            }
            if (overlayHidden) return@TouchForwardingView false
            // Kapsul game landscape yang disembunyikan: sentuhan tidak diteruskan ke Compose.
            if (handleHiddenCapsuleTouch(event)) return@TouchForwardingView true
            if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                cancelWindowShrink("touch")
                com.faris.island.island.ExpandedTouchGate.cardDown = false
            }
            val target = overlayView ?: return@TouchForwardingView false
            val copy = MotionEvent.obtain(event)
            val lp = touchLayoutParams
            // Touch-local -> draw-local: add the touch window origin, remove the draw window origin.
            val drawLp = layoutParams
            copy.offsetLocation(((lp?.x ?: 0) - (drawLp?.x ?: 0)).toFloat(), ((lp?.y ?: 0) - (drawLp?.y ?: 0)).toFloat())
            val handled = target.dispatchTouchEvent(copy)
            copy.recycle()
            // Only own the gesture when Compose actually consumed the DOWN. Returning false
            // on unhandled taps lets FLAG_NOT_TOUCH_MODAL pass them to the app underneath
            // (home screen icons, status bar) instead of swallowing them.
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    gestureOwned = handled
                    // Tap di area kosong sekitar kartu musik yang terbuka: tutup panel, sama seperti tap di luar.
                    // Kartu dianggap ditekan bila Compose melaporkannya (cardDown) atau batas geometri mengenainya.
                    collapseMusicCardOnEmptyTap(event)
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    val result = gestureOwned
                    gestureOwned = false
                    return@TouchForwardingView result
                }
            }
            val result = gestureOwned
            result
        }
        touchView = touch
        val params = WindowManager.LayoutParams(1, 1,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT).apply {
            // A touch window recreated while the island is hidden must stay untouchable too.
            if (overlayHidden) flags = flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
            gravity = Gravity.TOP or Gravity.START
            title = "AndroidIslandTouch"
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            fitInsetsTypes = 0
        }
        touchLayoutParams = params
        try {
            windowManager.addView(touch, params)
            IslandDiagnostics.recordLazy("TOUCH_WINDOW_CREATED") { "transparent=true forwarding=true" }
        } catch (e: Exception) {
            touchView = null
            touchLayoutParams = null
            IslandDiagnostics.recordLazy("TOUCH_WINDOW_CREATE_FAILED") { "${e.javaClass.simpleName}:${e.message}" }
        }
    }

    private val lyricLineHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private val lyricLineRunnable = Runnable { onLyricLineBoundary() }

    /**
     * Mode game: kapsul melebar/menyusut mengikuti lirik, tetapi lirik berganti di sisi Compose tanpa
     * update media. Karena itu area sentuh dan lebar lane dijadwalkan ulang tepat di batas baris
     * berikutnya. Hanya satu timer, tanpa polling, dan berhenti saat mode game atau musik mati.
     */
    private fun scheduleNextLyricLine() {
        lyricLineHandler.removeCallbacks(lyricLineRunnable)
        if (!com.faris.island.core.GameMode.active.value) return
        val state = IslandBus.state.value
        val media = state.pendingMedia ?: (state.current as? com.faris.island.core.IslandActivity.Media) ?: return
        if (!media.isPlaying || media.lyrics.isEmpty()) return
        // Satu sumber posisi: jam playback bersama (PlaybackClock). Mode game dengan kapsul tersusun
        // selalu memilikinya hidup, jadi ukuran jendela sentuh dan lebar lane mengikuti LIRIK YANG
        // TAMPIL persis. Bila jam idle (tidak ada konsumen UI), penjadwalan batas baris ditunda dan push bus berikutnya
        // (event-driven) menjadwalkannya ulang.
        val livePos = com.faris.island.island.PlaybackClock.peekLivePosition() ?: return
        val idx = com.faris.island.core.LyricTiming.lineIndexAt(media.lyrics, livePos)
        val nextStart = media.lyrics.getOrNull(idx + 1)?.timeMs ?: return
        lyricLineHandler.postDelayed(lyricLineRunnable, (nextStart - livePos).coerceIn(30L, 60_000L))
    }

    private fun onLyricLineBoundary() {
        if (!com.faris.island.core.GameMode.active.value) return
        applyLayout(settingsFlow.value)
        scheduleTouchWindowUpdate("lyric-line")
        scheduleNextLyricLine()
    }

    /**
     * True bila sentuhan jatuh di dalam batas kartu musik. Koordinat sentuh dipindah ke ruang jendela
     * gambar, sama seperti yang dilakukan sebelum diteruskan ke Compose. Tanpa batas yang sudah diukur,
     * dianggap di dalam kartu supaya tidak ada penutupan yang salah.
     */
    private fun isInsideExpandedCard(event: MotionEvent): Boolean {
        val r = com.faris.island.island.ExpandedTouchGate.cardRect ?: return true
        val lp = touchLayoutParams
        val drawLp = layoutParams
        val dx = ((lp?.x ?: 0) - (drawLp?.x ?: 0)).toFloat()
        val dy = ((lp?.y ?: 0) - (drawLp?.y ?: 0)).toFloat()
        return com.faris.island.island.TouchBounds.pointInRect(event.x, event.y, r.left, r.top, r.right, r.bottom, dx, dy)
    }

    /**
     * Kartu musik terbuka: sentuhan turun yang tidak mengenai kartu (area kosong jendela sentuh) menutup panel.
     * Panel AI dan panggilan tetap memakai aturan tutup yang lama.
     */
    private fun collapseMusicCardOnEmptyTap(event: MotionEvent) {
        val s = IslandBus.state.value
        val cardDown = com.faris.island.island.ExpandedTouchGate.cardDown
        val insideCard = isInsideExpandedCard(event)
        if (OutsideTapPolicy.collapseOnDown(
                expanded = s.islandState == IslandState.EXPANDED,
                mediaExpanded = s.current is com.faris.island.core.IslandActivity.Media,
                boundsReady = touchBoundsReady(),
                settled = outsideTapMayCollapse(),
                cardDown = cardDown,
                insideCard = insideCard,
                replyOpen = IslandBus.replyOpen,
                externalAi = IslandBus.externalAiActive,
                agentBusy = com.faris.island.ai.AiSession.agentBusy.value,
            )) {
            IslandDiagnostics.recordLazy("CARD_TAP_COLLAPSE") { "down cardDown=$cardDown insideCard=$insideCard" }
            IslandBus.collapseDeliberate()
        }
    }

    /** Tap di luar hanya menutup panel setelah jeda singkat sejak panel terbuka, supaya tap yang membukanya tidak ikut menutup. */
    private fun outsideTapMayCollapse(): Boolean =
        SystemClock.uptimeMillis() - expandedSinceMs >= OUTSIDE_TAP_SETTLE_MS

    /** ACTION_OUTSIDE: menutup kartu, kecuali titiknya jatuh di atas kartu atau sesi AI/balasan masih dipakai. */
    private fun collapseOnOutsideTap(event: MotionEvent) {
        if (OutsideTapPolicy.collapseOnOutside(
                expanded = IslandBus.state.value.islandState == IslandState.EXPANDED,
                boundsReady = touchBoundsReady(),
                settled = outsideTapMayCollapse(),
                insideCard = isRawPointInExpandedCard(event.rawX, event.rawY),
                replyOpen = IslandBus.replyOpen,
                externalAi = IslandBus.externalAiActive,
                agentBusy = com.faris.island.ai.AiSession.agentBusy.value,
            )) {
            IslandDiagnostics.recordLazy("CARD_TAP_COLLAPSE") { "outside raw=${event.rawX},${event.rawY}" }
            IslandBus.collapseDeliberate()
        }
    }

    /** True bila jendela sentuh sudah berupa catcher kartu expand, bukan ukuran kapsul. */
    private fun touchBoundsReady(): Boolean = lastTouchBounds.endsWith(",true,false")

    /**
     * Titik layar absolut (rawX/rawY) di dalam persegi jendela sentuh. Tidak bergantung pada jendela asal event
     * maupun pemetaan geometri kartu, sehingga cukup untuk memutuskan apakah tap benar-benar di luar area kartu.
     */
    private fun isRawPointInExpandedCard(rawX: Float, rawY: Float): Boolean {
        val r = com.faris.island.island.ExpandedTouchGate.cardRect ?: return true
        // Tanpa jendela gambar, anggap di dalam kartu: lebih baik tidak menutup daripada menutup salah.
        val drawLp = layoutParams ?: return true
        return com.faris.island.island.TouchBounds.pointInRect(
            rawX, rawY, r.left, r.top, r.right, r.bottom,
            -drawLp.x.toFloat(), -drawLp.y.toFloat(),
        )
    }

    private fun scheduleTouchWindowUpdate(reason: String) {
        val now = SystemClock.uptimeMillis()
        val currentState = IslandBus.state.value.islandState
        val previousState = lastTouchBoundsState
        // Tap-catcher layar penuh harus lepas SEGERA saat kartu tidak lagi expanded. Jika menunggu jadwal
        // (yang ditahan 760 ms atau lebih), layar bagian bawah tetap terblokir setelah kartu tertutup.
        if (catcherRestore != null && currentState != IslandState.EXPANDED) {
            // Status dicatat di sini juga, supaya panggilan berikutnya tidak membaca transisi tutup lagi
            // dan menjadwalkan penahanan 760 ms yang tidak perlu.
            lastTouchBoundsState = currentState
            updateTouchWindow("close-release")
            return
        }

        if (previousState != currentState) {
            // Only the closing direction needs to retain the larger expanded hit area.
            // On opening, the expanded bounds can be installed promptly so controls
            // become touchable as soon as they appear.
            if (previousState == IslandState.EXPANDED && currentState != IslandState.EXPANDED) {
                closeMorphHoldUntilMs = now + 760L
            } else if (currentState == IslandState.EXPANDED) {
                closeMorphHoldUntilMs = 0L
            }
            lastTouchBoundsState = currentState
            if (previousState == IslandState.EXPANDED && currentState != IslandState.EXPANDED) {
                com.faris.island.island.ExpandedTouchGate.cardRect = null
            }
        }

        val enteringExpanded = currentState == IslandState.EXPANDED && previousState != IslandState.EXPANDED
        if (com.faris.island.core.IslandMotionController.morphing.value &&
            reason != "state" && reason != "morph-settled" && !enteringExpanded
        ) {
            return
        }
        touchHandler.removeCallbacks(touchBoundsUpdate)
        if (reason == "morph-settled" && !com.faris.island.core.IslandMotionController.morphing.value) {
            closeMorphHoldUntilMs = 0L
        }
        val baseDelayMs = when {
            reason == "morph-settled" -> 0L
            enteringExpanded -> 0L
            reason == "state" || reason == "visibility" -> 250L
            else -> 48L
        }
        // A later DRAW_LAYOUT/DISPLAY callback must not cancel the close hold with its
        // shorter debounce. Keep the expanded hit rectangle until the morph has settled.
        val holdRemainingMs = (closeMorphHoldUntilMs - now).coerceAtLeast(0L)
        val delayMs = maxOf(baseDelayMs, holdRemainingMs)
        touchHandler.postDelayed(touchBoundsUpdate, delayMs)
    }

    /** Same height rule IslandRoot uses for the expanded card, so touch bounds cover every control. */
    private fun expandedPanelHeightDp(
        settings: com.faris.island.data.IslandSettings,
        state: com.faris.island.core.IslandUiState
    ): Int {
        val base = settings.expandedMinHeight.coerceAtLeast(118)
        val mediaMin = if (state.current is com.faris.island.core.IslandActivity.Media) {
            com.faris.island.island.mediaCardMinHeightDp(settings.showLyrics, settings.lyricFontSize)
        } else 0
        // Baris lirik ketiga menambah tinggi kartu sesuai target IslandRoot, agar area sentuh ikut membesar.
        val lyricExtra = if (state.current is com.faris.island.core.IslandActivity.Media && settings.showLyrics) {
            kotlin.math.ceil(com.faris.island.island.lyricLineHeightDp(settings.lyricFontSize) * IslandBus.lyricExtraLines.value).toInt()
        } else 0
        val aiMin = if (state.current is com.faris.island.core.IslandActivity.Ai) {
            // Prefer measured height; fall back to a modest estimate so the touch window
            // does not cover the whole screen before the first layout pass.
            if (state.aiPanelHeightDp > 0) state.aiPanelHeightDp else 320
        } else 0
        return maxOf(base, mediaMin, aiMin) + lyricExtra
    }

    private fun updateTouchWindow(reason: String) {
        if (floatDragSaved != null) return
        val currentState = IslandBus.state.value.islandState
        // Kartu berhenti expand: tap-catcher (layar penuh) harus langsung dilepas. Jendela kembali ke ukuran kartu,
        // supaya sentuhan ke sistem tidak terblokir selama animasi tutup berjalan.
        val restore = catcherRestore
        if (restore != null && currentState != IslandState.EXPANDED) {
            catcherRestore = null
            lastTouchBounds = ""
            touchLayoutParams?.let { tlp ->
                tlp.x = restore[0]; tlp.y = restore[1]; tlp.width = restore[2]; tlp.height = restore[3]
                touchView?.let { v ->
                    try { if (v.isAttachedToWindow) windowManager.updateViewLayout(v, tlp) } catch (_: Exception) {}
                }
            }
        }
        val morphingNow = com.faris.island.core.IslandMotionController.morphing.value
        if (morphingNow) {
            // Saat morph berjalan, jangan panggil updateViewLayout berulang kali di tengah animasi:
            // izinkan hanya pembaruan awal saat baru masuk EXPANDED, sisanya tunggu "morph-settled".
            val alreadyExpandedBounds = lastTouchBounds.endsWith(",true,false")
            if (currentState != IslandState.EXPANDED || alreadyExpandedBounds) return
        }
        val target = touchView ?: return
        val lp = touchLayoutParams ?: return
        val settings = settingsFlow.value
        val density = resources.displayMetrics.density
        val screenW = displayWidthDp.takeIf { it > 0 } ?: (resources.displayMetrics.widthPixels / density).toInt()
        val state = IslandBus.state.value
        val gameMediaActive = com.faris.island.core.GameMode.active.value &&
            (state.pendingMedia != null || state.current is com.faris.island.core.IslandActivity.Media)
        val expanded = state.islandState == IslandState.EXPANDED
        val banner = state.islandState == IslandState.BANNER
        // Touch bounds must match the drawn notch, so use the same profile resolution as IslandRoot.
        val notchSize = CutoutProfile.resolve(
            settings.cutoutProfile,
            state.cutout,
            density,
            settings.iphoneNotchWidth,
            settings.iphoneNotchHeight
        )
        val compactW = notchSize.first.coerceIn(88, 480)
        val compactH = if (gameMediaActive)
            com.faris.island.island.GameCapsuleSizing.compactHeightDp(settings.gameCapsuleHeight)
        else notchSize.second
        val expandedW = settings.expandedWidth.coerceIn(180, screenW)
        // Hit bounds mirror the *visible content* for the active state. In particular,
        // non-compact banners use their own width/height settings; previously the touch
        // window used compactBannerHeight even when the rendered card was standard-sized.
        // Samakan dengan IslandRoot: di mode game banner selalu memakai ukuran compact.
        val bannerCompact = settings.compactBanner || com.faris.island.core.GameMode.active.value
        val bannerWidth = if (bannerCompact) settings.compactBannerWidth else settings.standardBannerWidth
        val bannerHeight = if (bannerCompact) settings.compactBannerHeight else settings.standardBannerHeight
        val bannerW = bannerWidth.coerceIn(180, (screenW - 8).coerceAtLeast(180))
        val gameMediaForBounds = state.pendingMedia ?: (state.current as? com.faris.island.core.IslandActivity.Media)
        val gameCompactWidth = if (gameMediaActive) {
            com.faris.island.island.GameCapsuleSizing.widthFor(
                gameMediaForBounds, settings.gameCapsuleWidth, screenW,
                positionMs = com.faris.island.island.GameCapsuleSizing.livePositionMs(),
                compactHeightDp = com.faris.island.island.GameCapsuleSizing.compactHeightDp(settings.gameCapsuleHeight).toFloat(),
                uiScale = settings.gameUiScalePct / 100f
            )
        } else compactW
        val widthDp = when {
            expanded && state.current is com.faris.island.core.IslandActivity.WhatsApp ->
                maxOf(compactW, bannerW)
            expanded && state.current is com.faris.island.core.IslandActivity.Ai ->
                // Match IslandRoot adaptive AI width — but never claim the full display so
                // taps on the home screen / dock outside the card still reach the system.
                (screenW - 20).coerceIn(300, (screenW - 8).coerceAtLeast(300))
            // Mode game (landscape + game di depan): area sentuh mengikuti lebar kapsul / panel game.
            expanded && gameMediaActive ->
                com.faris.island.island.GameCapsuleSizing.expandedWidthDp(settings.gameCapsuleWidth, screenW)
            // Banner di landscape: kapsul disembunyikan saat banner tampil, jadi area sentuh = lebar banner.
            banner && gameMediaActive -> bannerW
            // Kapsul game compact: lebar kapsul + ruang indikator notifikasi di kedua sisi, supaya
            // indikator di landscape bisa disentuh (memunculkan lagi notif tersimpan) seperti di potret.
            !expanded && gameMediaActive -> gameCompactWidth + if (state.whatsAppItems.isNotEmpty()) {
                (20f / 2f + 28f).toInt() * 2
            } else 0
            expanded -> maxOf(compactW, expandedW)
            banner -> maxOf(compactW + 8, bannerW)
            else -> compactW + if (state.whatsAppItems.isNotEmpty()) 56 else 0
        }
        val heightDp = when {
            expanded && state.current is com.faris.island.core.IslandActivity.Ai ->
                // offset, then the measured panel — capped by the ONE shared aiPanelCapDp chain.
                // Previously this branch measured the bare panel height with a hard 0.78 screen
                // cap, so a stretched panel put its chip row below the touchable surface and taps
                // fell through to the system ("chip tidak bisa menerima sentuhan").
                (compactH + settings.expandedOffsetY.coerceAtLeast(0) +
                    expandedPanelHeightDp(settings, state) + 8)
                    .coerceAtMost(
                        (com.faris.island.core.WindowTuning.aiPanelCapDp(
                            resources.displayMetrics.heightPixels / density,
                            compactH.toFloat(),
                            settings.expandedOffsetY.toFloat()
                        ) + compactH + settings.expandedOffsetY.coerceAtLeast(0) + 8).toInt()
                    )
            expanded && gameMediaActive -> {
                // Panel game menempel di tepi atas dan MENGGANTIKAN kapsul, jadi area sentuh hanya
                // setinggi panel yang terlihat. Tidak ada ruang cadangan untuk pantulan lama,
                // sehingga strip transparan di bawah panel tidak memblokir sentuhan ke game/sistem.
                com.faris.island.island.GameCapsuleSizing.expandedHeightDp(settings.gameCapsuleHeight) +
                    com.faris.island.island.GameCapsuleSizing.expandedOffsetDp(settings.expandedOffsetY)
            }
            expanded -> compactH + expandedPanelHeightDp(settings, state) + settings.expandedOffsetY.coerceAtLeast(0) + 4
            // Tepat sebatas banner yang tampil. Tanpa slack di bawahnya, sentuhan di luar banner tetap ke app.
            banner -> (if (com.faris.island.core.GameMode.landscapeState.value) 0 else compactH + 8) +
                maxOf(bannerHeight, state.bannerMeasuredDp)
            else -> {
                // Only the unread-indicator area reserves extra room below the capsule. Without unread
                // items the window hugs the capsule, so taps just under it reach the app underneath.
                compactH + if (state.whatsAppItems.isNotEmpty()) 8 else 0
            }
        }
        val w = (widthDp * density).toInt().coerceAtLeast(1)
        val h = (heightDp * density).toInt().coerceAtLeast(1)
        // Same shift and clamp as IslandRoot (user X offset + automatic move onto an off-centre punch hole).
        val touchAnchorW = if (!expanded && com.faris.island.core.GameMode.active.value &&
            (state.pendingMedia != null || state.current is com.faris.island.core.IslandActivity.Media)) widthDp else compactW
        val maxShiftDp = ((screenW - touchAnchorW) / 2f - 28f).coerceAtLeast(0f)
        val shiftDp = if (com.faris.island.core.GameMode.active.value) 0f else
            (settings.offsetX + CutoutProfile.autoShiftDp(settings.cutoutProfile, state.cutout, screenW))
                .coerceIn(-maxShiftDp, maxShiftDp)
        val horizontalShift = if (expanded || banner) 0 else (shiftDp * density).toInt()
        val screenPx = displayWidthPx.takeIf { it > 0 } ?: resources.displayMetrics.widthPixels
        val x = (((screenPx - w) / 2) + horizontalShift).coerceIn(0, (screenPx - w).coerceAtLeast(0))
        val y = windowYPx(settings)
        // Kartu musik potret terbuka: jendela sentuh membentang ke seluruh lebar dan ke bawah sampai tepi layar.
        // Tanpa ini, tap di samping atau di bawah kartu berada di luar jendela dan tidak pernah sampai ke
        // layanan, sehingga panel tidak pernah tertutup. Area di atas kartu (status bar) tetap di luar jendela.
        val tapCatcher = expanded && !banner && state.current is com.faris.island.core.IslandActivity.Media &&
            !com.faris.island.core.GameMode.active.value
        val catcherW = if (tapCatcher) screenPx else w
        val catcherH = if (tapCatcher) (resources.displayMetrics.heightPixels - y).coerceAtLeast(h) else h
        val catcherX = if (tapCatcher) 0 else x
        catcherRestore = if (tapCatcher) intArrayOf(x, y, w, h) else null
        val fingerprint = "$catcherX,$y,$catcherW,$catcherH,$expanded,$banner"
        if (fingerprint == lastTouchBounds) return
        lp.width = catcherW; lp.height = catcherH; lp.x = catcherX; lp.y = y
        try {
            if (target.isAttachedToWindow) windowManager.updateViewLayout(target, lp)
            lastTouchBounds = fingerprint
        } catch (e: Exception) {
            IslandDiagnostics.recordLazy("TOUCH_BOUNDS_FAILED") { "${e.javaClass.simpleName}:${e.message} bounds=$fingerprint" }
        }
    }

    private class TouchForwardingView(context: android.content.Context, private val forward: (MotionEvent) -> Boolean) : FrameLayout(context) {
        override fun dispatchTouchEvent(ev: MotionEvent): Boolean = forward(ev)
    }

    /** True while an AI window (typing card, file picker) is on top and the island is invisible. */
    @Volatile private var overlayHidden = false
    /** Layar AI menyembunyikan overlay (composer, file picker). */
    @Volatile private var aiHidesOverlay = false
    /** Notification shade / quick settings sedang terbuka. Kapsul tidak di-render selama itu. */
    @Volatile private var quickPanelOpen = false
    private fun setAiHidden(hidden: Boolean) {
        aiHidesOverlay = hidden
        applyOverlayHidden(aiHidesOverlay || quickPanelOpen)
    }

    /**
     * Event-driven (hanya saat window-state berubah): cek jendela systemui shade/quick settings.
     * Tidak ada polling. Perubahan status hanya memicu satu kali apply.
     */
    private fun detectQuickPanel() {
        val list = try { windows } catch (_: Exception) { null } ?: return
        val open = list.any { w ->
            w.type == android.view.accessibility.AccessibilityWindowInfo.TYPE_SYSTEM &&
                w.title?.toString()?.let { t -> t.contains("Shade", ignoreCase = true) || t.contains("QuickSettings", ignoreCase = true) } == true
        }
        if (open == quickPanelOpen) return
        quickPanelOpen = open
        applyOverlayHidden(aiHidesOverlay || quickPanelOpen)
    }

    /**
     * Membuat jendela sentuh lewat sementara (replay tap kapsul tersembunyi). Saat overlay memang
     * tersembunyi, jendela tetap tidak bisa disentuh; jadi melepas [passThrough] tidak membukanya lagi.
     */
    private fun setTouchPassThrough(passThrough: Boolean) {
        val view = touchView ?: return
        val lp = touchLayoutParams ?: return
        val notTouchable = WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        val want = passThrough || overlayHidden
        val newFlags = if (want) lp.flags or notTouchable else lp.flags and notTouchable.inv()
        if (newFlags == lp.flags) return
        lp.flags = newFlags
        try {
            if (view.isAttachedToWindow) windowManager.updateViewLayout(view, lp)
        } catch (_: Exception) {
        }
    }

    /**
     * Hiding the overlay used to only set alpha=0 on the draw window. The separate touch window
     * kept its full panel-sized rectangle and still forwarded taps into the invisible panel, so
     * it sat above the typing card and swallowed every tap there. While hidden, the touch window
     * is made untouchable so every tap reaches the window underneath.
     */
    private fun applyOverlayHidden(hidden: Boolean) {
        overlayHidden = hidden
        // INVISIBLE (bukan alpha 0): view tidak di-draw sama sekali saat tersembunyi.
        overlayView?.let { v ->
            v.alpha = 1f
            v.visibility = if (hidden) android.view.View.INVISIBLE else android.view.View.VISIBLE
        }
        val view = touchView ?: return
        val lp = touchLayoutParams ?: return
        val notTouchable = WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        val newFlags = if (hidden) lp.flags or notTouchable else lp.flags and notTouchable.inv()
        if (newFlags == lp.flags) return
        lp.flags = newFlags
        try {
            if (view.isAttachedToWindow) windowManager.updateViewLayout(view, lp)
        } catch (_: Exception) {
        }
    }

    private fun baseFlags(focusable: Boolean = false): Int {
        // NOT_TOUCH_MODAL + WATCH_OUTSIDE_TOUCH: touches outside island go to system
        // (quick panel / status bar stay usable). Reference uses the same pattern.
        var flags = WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            // Lets the draw window reach the very top edge of the display on every ROM, so the
            // notch is flush with the screen top. Part of baseFlags so focus changes keep it.
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
            WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED
        if (!focusable) {
            flags = flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
        }
        return flags
    }

    /**
     * Allow soft-keyboard when user opens quick-reply field.
     * Call with true when reply UI is shown, false when dismissed.
     */
    /**
     * Overlay IME is intentionally not used for AI typing (see [com.faris.island.ai.AiComposerActivity]).
     * This only toggles focus flags for legacy reply fields if needed; the draw window stays
     * FLAG_NOT_TOUCHABLE so it never blocks the system UI or shifts when the keyboard opens.
     */
    fun setOverlayFocusable(focusable: Boolean) {
        val lp = layoutParams ?: return
        val view = overlayView ?: return
        val notTouchable = WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        // Always keep NOT_TOUCHABLE: touches stay on the small touch-forwarder window.
        // Never apply SOFT_INPUT_ADJUST_RESIZE here — it shifted the island to the left.
        lp.flags = if (focusable) {
            baseFlags(focusable = true) or notTouchable
        } else {
            baseFlags(focusable = false) or notTouchable
        }
        lp.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING
        try {
            windowManager.updateViewLayout(view, lp)
            IslandDiagnostics.recordLazy("WINDOW_FOCUS_MODE") {
                "focusable=$focusable flags=${lp.flags} softInput=${lp.softInputMode}"
            }
            if (focusable) {
                view.isFocusable = true
                view.isFocusableInTouchMode = true
            } else {
                view.clearFocus()
                view.isFocusable = false
                view.isFocusableInTouchMode = false
            }
        } catch (_: Exception) {
        }
    }

    private val PANEL_CLOSE_GRACE_MS = 1200L
    private var lastPanelOpen = false
    private var panelCloseGraceUntilMs = 0L

    /** Ukuran window (x, y, w, h) sebelum seretan banner melebar; dikembalikan saat seretan selesai. */
    private var floatDragSaved: IntArray? = null

    /**
     * Seret banner ke jendela melayang: window gambar dan window sentuh dibuka ke layar penuh supaya kartu
     * bisa diseret ke seluruh layar (tanpa ini kartu terpotong di tepi window). Saat selesai, ukuran lama dipulihkan.
     */
    private fun setFloatDragFullscreen(on: Boolean) {
        val dl = layoutParams ?: return
        val tl = touchLayoutParams
        if (on) {
            if (floatDragSaved != null) return
            floatDragSaved = intArrayOf(dl.x, dl.y, dl.width, dl.height, tl?.x ?: 0, tl?.y ?: 0, tl?.width ?: 0, tl?.height ?: 0)
            // Ukuran layar dari sumber yang sama dengan layout lain (currentWindowMetrics), bukan displayMetrics:
            // setelah rotasi, displayMetrics bisa tertinggal sehingga jendela seret lebih sempit dari layar.
            val sw = displayWidthPx.takeIf { it > 0 } ?: resources.displayMetrics.widthPixels
            val sh = displayHeightPx.takeIf { it > 0 } ?: resources.displayMetrics.heightPixels
            dl.x = 0; dl.y = 0; dl.width = sw; dl.height = sh
            try { overlayView?.let { windowManager.updateViewLayout(it, dl) } } catch (_: Exception) {}
            if (tl != null) {
                tl.x = 0; tl.y = 0; tl.width = sw; tl.height = sh
                try { touchView?.let { windowManager.updateViewLayout(it, tl) } } catch (_: Exception) {}
            }
        } else {
            val saved = floatDragSaved ?: return
            floatDragSaved = null
            dl.x = saved[0]; dl.y = saved[1]; dl.width = saved[2]; dl.height = saved[3]
            try { overlayView?.let { windowManager.updateViewLayout(it, dl) } } catch (_: Exception) {}
            if (tl != null) {
                tl.x = saved[4]; tl.y = saved[5]; tl.width = saved[6]; tl.height = saved[7]
                try { touchView?.let { windowManager.updateViewLayout(it, tl) } } catch (_: Exception) {}
            }
            lastTouchBounds = ""
            applyLayout(settingsFlow.value)
            scheduleTouchWindowUpdate("float-end")
        }
    }

    private fun applyLayout(s: IslandSettings) {
        // Saat seret ke jendela melayang, window dibuka penuh; layout normal ditunda sampai dipulihkan.
        if (floatDragSaved != null) return
        layoutParams?.let { lp ->
            // Capsule anchor Y is controlled only by the global notch offset. The
            // expanded card's independent offset is applied inside IslandRoot.
            val desiredY = windowYPx(s)
            // morph keeps painting the outgoing panel for a moment — shrinking the window to the
            // closed-state budget at the same instant would slice the moving panel at the window
            // bottom (the "terpotong" class of bug). For a short
            // grace window after the close the previous height is kept, then the window settles
            // into the smaller closed-state budget. Opening grows immediately: a bigger window
            // with transparent room never clips anything.
            val panelOpen = IslandBus.state.value.current is com.faris.island.core.IslandActivity.Ai
            if (lastPanelOpen && !panelOpen) {
                panelCloseGraceUntilMs = android.os.SystemClock.uptimeMillis() + PANEL_CLOSE_GRACE_MS
            }
            lastPanelOpen = panelOpen
            val closedBudgetH = targetWindowHeightPx(s)
            // Unified motion: while the close choreography is still painting (slow speed slider
            // can exceed the fixed grace), keep the taller window instead of slicing the shell flat.
            val closePainting = com.faris.island.core.IslandMotionController.closeInProgress
            val morphing = com.faris.island.core.IslandMotionController.morphing.value
            val desiredH = if (morphing || android.os.SystemClock.uptimeMillis() < panelCloseGraceUntilMs || closePainting) {
                maxOf(closedBudgetH, lp.height)
            } else closedBudgetH
            val (laneW, laneX) = drawLane(s)
            drawLaneX = laneX
            val changed = lp.x != laneX || lp.width != laneW || lp.y != desiredY || lastAppliedWindowY != desiredY || lp.height != desiredH
            if (!changed) return
            lp.x = laneX
            lp.width = laneW
            lp.y = desiredY
            lp.height = desiredH
            try {
                overlayView?.let { windowManager.updateViewLayout(it, lp) }
                lastAppliedWindowY = desiredY
            } catch (e: Exception) {
                IslandDiagnostics.recordLazy("WINDOW_LAYOUT_FAILED") { "${e.javaClass.simpleName}: ${e.message}" }
            }
        }
    }

    @Composable
    private fun OverlayContent() {
        val uiState by IslandBus.state.collectAsState()
        val settings by settingsFlow.collectAsState()
        if (!settings.enabled) return
        // Position is controlled once by WindowManager: auto mode is flush to the display top,
        // manual mode uses the calibrated offsetY. Avoid applying the offset twice in Compose.
        val topPad = 0
        IslandRoot(
            state = uiState.copy(glassConfig = settings.glassConfig),
            settings = settings,
            topOffsetDp = topPad,
            onExpand = { IslandBus.expand() },
            onCollapse = { IslandBus.collapse() },
            onOutsideTap = { IslandBus.collapse() },
            measuredScreenWidthDp = displayWidthDp.takeIf { it > 0 } ?: (resources.displayMetrics.widthPixels / resources.displayMetrics.density).toInt()
        )
    }

    private fun disposeOverlay() {
        // Stop every visibility-gated animation before releasing the window/composition.
        com.faris.island.core.ScreenState.setOverlayAttached(false)
        windowShrunk = false
        shrinkScheduled = false
        shrinkHandler.removeCallbacks(shrinkRunnable)
        val view = overlayView
        if (view == null) {
            // Also release a possibly orphaned touch window when the draw window was already lost.
            touchHandler.removeCallbacks(touchBoundsUpdate)
            touchView?.let { touch -> runCatching { windowManager.removeViewImmediate(touch) } }
            touchView = null
            touchLayoutParams = null
            lastTouchBounds = ""
            return
        }
        IslandDiagnostics.recordLazy("WINDOW_DISPOSE") { "view=${view.width}x${view.height} attached=${view.isAttachedToWindow}" }
        overlayLayoutListener?.let { view.removeOnLayoutChangeListener(it) }
        overlayLayoutListener = null
        view.setOnTouchListener(null)
        view.setOnClickListener(null)
        // Always try to remove, and remove immediately. Skipping the call when isAttachedToWindow is false
        // left the window registered with WindowManager after the system had detached it, so one window
        // (surfaces, GPU buffers, ViewRootImpl) leaked per screen-off/on cycle. A view that is not in the
        // manager throws, which the catch absorbs.
        try {
            if (::windowManager.isInitialized) windowManager.removeViewImmediate(view)
        } catch (_: Exception) {}
        detachMusicBackdrop()
        view.disposeComposition()
        overlayView = null
        layoutParams = null
        touchHandler.removeCallbacks(touchBoundsUpdate)
        touchView?.let { touch ->
            try { windowManager.removeViewImmediate(touch) } catch (_: Exception) {}
        }
        touchView = null
        touchLayoutParams = null
        lastTouchBounds = ""
    }

    /**
     * Masa tenggang sebelum composition overlay dibuang setelah tersembunyi. Notifikasi yang datang beruntun
     * tidak lagi memicu buang-bangun ComposeView + ViewRootImpl (setiap pembangunan ulang mahal).
     */
    private val overlayIdleGraceMs = 1_500L

    private val overlayIdleDispose = Runnable {
        IslandDiagnostics.recordLazy("RENDERER_STOP") { "reason=hidden_after_grace compositionDisposed=true" }
        disposeOverlay()
        com.faris.island.util.ResourceGovernor.onOverlayIdle(true)
    }

    private fun updateOverlayPresence(visible: Boolean) {
        if (visible) {
            touchHandler.removeCallbacks(overlayIdleDispose)
            com.faris.island.util.ResourceGovernor.onOverlayIdle(false)
            // After a long idle with the screen off, the system can detach the overlay window. The reference
            // stays set, so the old code kept a dead ComposeView (it disposes its composition when detached)
            // and never drew again until the service restarted. A detached view is rebuilt here instead.
            if (overlayView?.isAttachedToWindow == false || touchView?.isAttachedToWindow == false) {
                IslandDiagnostics.recordLazy("RENDERER_RESTART") { "reason=detached" }
                disposeOverlay()
            }
            val justCreatedOverlay = overlayView == null
            if (justCreatedOverlay) {
                IslandDiagnostics.recordLazy("RENDERER_START") { "reason=visible" }
                createOverlay()
            }
            val view = overlayView ?: return
            // Hormati penyembunyian (panel AI, panel notifikasi, atau notifikasi masuk). Tanpa ini, setiap
            // update state akan memunculkan kembali kapsul yang sedang disembunyikan.
            val targetVisibility = if (overlayHidden) View.INVISIBLE else View.VISIBLE
            val visibilityChanged = view.visibility != targetVisibility
            if (visibilityChanged) view.visibility = targetVisibility
            val justCreatedTouch = touchView == null
            if (justCreatedTouch) createTouchWindow()
            if (justCreatedOverlay || visibilityChanged || justCreatedTouch) {
                view.requestLayout()
                scheduleTouchWindowUpdate("visibility")
            }
        } else {
            // Dispose the ComposeView and its composition while idle, rather than
            // keeping a hidden overlay tree alive in memory.
            touchHandler.removeCallbacks(overlayIdleDispose)
            touchHandler.postDelayed(overlayIdleDispose, overlayIdleGraceMs)
        }
    }

    private fun shouldShowOverlay(settings: IslandSettings, state: IslandUiState): Boolean {
        com.faris.island.core.ScreenState.refreshAsync(this)
        if (!settings.enabled) return false
        // Hanya musik: tanpa pemutar aktif (dan bukan AI yang dipanggil user) window dilepas sepenuhnya.
        // Indikator notifikasi (whatsAppItems) tetap menjaga overlay agar tidak hilang.
        if (settings.musicOnly && state.current !is com.faris.island.core.IslandActivity.Media &&
            state.current !is com.faris.island.core.IslandActivity.Ai && state.pendingMedia == null &&
            state.whatsAppItems.isEmpty()) return false
        // Landscape without music: nothing is drawn. The portrait capsule must never appear in landscape.
        if (com.faris.island.core.GameMode.landscapeState.value && !com.faris.island.core.GameMode.active.value &&
            state.islandState != IslandState.BANNER) return false
        // No admin access code accepted on this phone: never draw anything.
        if (!com.faris.island.security.AccessGate.isUnlocked()) return false
        // Screen off: nothing is visible, so the window (its surfaces and GPU buffers) is released. It is
        // built again when the screen comes back on, from the same state, so the content is unchanged.
        if (!com.faris.island.core.ScreenState.interactive.value) return false
        // Lock screen: AI stays only when the user explicitly summoned it
        // (long-press power / digital assistant). Other banners remain hidden on the keyguard.
        if (com.faris.island.core.ScreenState.locked.value) {
            val cur = state.current
            return state.islandState != IslandState.HIDDEN && (
                cur is com.faris.island.core.IslandActivity.Ai
                )
        }
        // A panel that is still closing keeps the window alive until its morph has settled. Without this,
        // an AI panel closed with no music and no notch removed the window at once, so the close motion
        // never painted (it looked like the panel just vanished).
        if (com.faris.island.core.IslandMotionController.outgoing != null) return true
        val hasActiveContent = state.islandState != IslandState.HIDDEN && state.current != null
        // Landscape: notch potret tidak pernah digambar, bahkan saat idle.
        val showIdleNotch = settings.iphoneNotchEnabled && !settings.hideNotchWhenIdle &&
            state.islandState == IslandState.HIDDEN && !com.faris.island.core.GameMode.landscapeState.value
        return hasActiveContent || showIdleNotch
    }

    private fun observeVisibility() {
        // Screen back on: check the overlay now, so a window lost during idle is rebuilt before the next notification.
        scope.launch {
            com.faris.island.core.ScreenState.interactive.collect { on ->
                // Event-driven: screen back on after idle. If the user summoned AI while the
                // display was still off/locked, re-apply the AI card then show the overlay.
                if (on && IslandBus.pendingAiSummon) {
                    IslandBus.pushAi()
                }
                if (on) {
                    // see NONE while the panel is still waking (or was read before the ROM
                    // populated the geometry), and that stale NONE pins the capsule in the wrong
                    // place for the whole session. Re-read once per screen-on — event, not polling
                    // — and re-apply the window/touch geometry only when something really changed.
                    com.faris.island.util.CutoutDetector.invalidate()
                    val fresh = com.faris.island.util.CutoutDetector.detect(this@IslandAccessibilityService)
                    if (fresh != IslandBus.state.value.cutout) {
                        IslandBus.setCutout(fresh)
                        layoutParams?.let { lp ->
                            lp.y = windowYPx(settingsFlow.value)
                            lastAppliedWindowY = lp.y
                            try { overlayView?.let { windowManager.updateViewLayout(it, lp) } } catch (_: Exception) {}
                        }
                        lastTouchBounds = ""
                        scheduleTouchWindowUpdate("cutout-refresh")
                    }
                }
                updateOverlayPresence(shouldShowOverlay(settingsFlow.value, IslandBus.state.value))
                if (on && IslandBus.state.value.current is com.faris.island.core.IslandActivity.Ai) {
                    IslandBus.markAiSummonPresented()
                }
            }
        }
        // Re-evaluate as soon as the lock screen appears or goes away.
        scope.launch {
            com.faris.island.core.ScreenState.locked.collect {
                IslandDiagnostics.recordLazy("KEYGUARD") { "locked=$it" }
                if (!it && IslandBus.pendingAiSummon) {
                    IslandBus.pushAi()
                }
                val state = IslandBus.state.value
                val show = shouldShowOverlay(settingsFlow.value, state)
                // Satu baris per perubahan keyguard: semua syarat keputusan tampil/sembunyi kapsul.
                IslandDiagnostics.recordLazy("OVERLAY_DECISION") {
                    "locked=$it show=$show enabled=${settingsFlow.value.enabled} musicOnly=${settingsFlow.value.musicOnly} " +
                        "interactive=${com.faris.island.core.ScreenState.interactive.value} " +
                        "cur=${state.current?.javaClass?.simpleName} island=${state.islandState} " +
                        "pending=${state.pendingMedia != null} wa=${state.whatsAppItems.size} " +
                        "landscape=${com.faris.island.core.GameMode.landscapeState.value} " +
                        "quickPanel=$quickPanelOpen aiHidden=$aiHidesOverlay overlayHidden=$overlayHidden " +
                        "outgoing=${com.faris.island.core.IslandMotionController.outgoing != null}"
                }
                updateOverlayPresence(show)
                if (it) touchHandler.removeCallbacks(overlayRetryRunnable)
                if (!it) {
                    // Shade yang terbuka saat layar dikunci bisa tidak pernah memberi event tutup.
                    // Flag dibaca ulang dari window nyata, sehingga kapsul tidak tertinggal tersembunyi.
                    quickPanelOpen = false
                    applyOverlayHidden(aiHidesOverlay)
                    detectQuickPanel()
                    // Keputusan tampil hanya dievaluasi sekali saat keyguard berubah. Bila saat itu state belum stabil
                    // (media, layar, shade), tidak ada event lain yang memintanya lagi. Maka evaluasi diulang beberapa
                    // kali, di thread utama, dan berhenti sendiri bila layar terkunci lagi.
                    touchHandler.removeCallbacks(overlayRetryRunnable)
                    for (d in longArrayOf(300L, 1000L, 2500L)) touchHandler.postDelayed(overlayRetryRunnable, d)
                    applyLayout(settingsFlow.value)
                    scheduleTouchWindowUpdate("keyguard")
                    if (state.current is com.faris.island.core.IslandActivity.Ai) {
                        IslandBus.markAiSummonPresented()
                    }
                }
            }
        }
        // Event-driven: re-evaluate the window only when a close starts or settles (no polling).
        // Morph selesai: jadwalkan ulang pengecilan jendela (hanya bila kembali ke kapsul diam), dan terapkan
        // layout yang tertunda. Saat morph mulai, pengecilan yang sedang menunggu dibatalkan.
        scope.launch {
            com.faris.island.core.IslandMotionController.morphing.collect { moving ->
                if (moving) {
                    shrinkHandler.removeCallbacks(shrinkRunnable)
                    shrinkScheduled = false
                } else {
                    if (IslandBus.state.value.islandState == IslandState.COMPACT) scheduleWindowShrink()
                    applyLayout(settingsFlow.value)
                    scheduleTouchWindowUpdate("morph-settled")
                }
            }
        }
        scope.launch {
            com.faris.island.core.IslandMotionController.holdsOverlay.collect {
                updateOverlayPresence(shouldShowOverlay(settingsFlow.value, IslandBus.state.value))
            }
        }
        scope.launch {
            // Mode game berubah karena sesi musik muncul atau hilang: jendela sentuh harus ikut menyesuaikan.
            com.faris.island.core.GameMode.active.drop(1).collect { scheduleTouchWindowUpdate("game-active") }
        }
        scope.launch {
            IslandBus.lyricExtraLines.drop(1).collect { scheduleTouchWindowUpdate("lyric-extra") }
        }
        scope.launch {
            IslandBus.state.collect { state ->
                if (state.islandState == IslandState.EXPANDED && lastCollectedIslandState != IslandState.EXPANDED) {
                    expandedSinceMs = SystemClock.uptimeMillis()
                }
                lastCollectedIslandState = state.islandState
                val wasGameMode = com.faris.island.core.GameMode.active.value
                val media = (state.current as? com.faris.island.core.IslandActivity.Media) ?: state.pendingMedia
                com.faris.island.core.GameMode.onMediaPresent(media != null)
                if (wasGameMode != com.faris.island.core.GameMode.active.value) scheduleTouchWindowUpdate("game-media")
                scheduleNextLyricLine()
                if (state.islandState == IslandState.COMPACT) scheduleWindowShrink() else cancelWindowShrink("state=${state.islandState}")
                if (state.islandState != lastLoggedIslandState) {
                    IslandDiagnostics.recordLazy("ISLAND_FLIP") { "from=$lastLoggedIslandState to=${state.islandState}" }
                    lastLoggedIslandState = state.islandState
                }
                updateOverlayPresence(shouldShowOverlay(settingsFlow.value, state))
                applyLayout(settingsFlow.value)
                scheduleTouchWindowUpdate("state")
            }
        }
    }

    private fun applyContentWatch(enabled: Boolean) {
        val info = serviceInfo ?: return
        val withoutContent = info.eventTypes and AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED.inv()
        val wanted = if (enabled) withoutContent or AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED else withoutContent
        if (info.eventTypes == wanted) return
        info.eventTypes = wanted
        serviceInfo = info
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val type = event?.eventType
        if (type == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED || type == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED) {
            bumpWindowVersion()
        }
        if (type == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED) return
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        detectQuickPanel()
        val pkg = event.packageName?.toString()
        com.faris.island.ai.ScreenReader.onWindowStateChanged(pkg, event.className)
        // While the AI is acting, its own taps and app switches fire these events: they are not the
        // user reading the chat, so the banners must stay (clearing them here made banners vanish mid-run).
        // Recents/launcher took over: an AI card left open here keeps its touch window sized to
        // the card, which swallows taps on the apps underneath while nothing is drawn. Close it.
        // Only the Recents screen counts. Every other systemui window (heads-up notification, volume
        // bar, screenshot, edge panel...) fires this same event and used to close the AI panel on
        // its own while nobody touched anything.
        if (pkg == "com.android.systemui" &&
            event.className?.toString()?.contains("recents", ignoreCase = true) == true &&
            com.faris.island.core.IslandBus.state.value.current is com.faris.island.core.IslandActivity.Ai &&
            com.faris.island.ai.AiSession.status.value == com.faris.island.ai.AiSession.Status.IDLE
        ) {
            com.faris.island.core.IslandBus.closeAi()
        }
        // Opening an app the user was notified about clears that app's cards (any app, not only WhatsApp).
        // The list check is a cheap in-memory scan, so unrelated window events cost nothing.
        if (pkg != null &&
            com.faris.island.ai.AiSession.status.value == com.faris.island.ai.AiSession.Status.IDLE &&
            com.faris.island.core.IslandBus.state.value.whatsAppItems.any { it.packageName == pkg }
        ) {
            com.faris.island.service.WhatsAppNotificationListener.onAppOpened(pkg)
            com.faris.island.core.IslandBus.clearWhatsApp(packageName = pkg)
        }
    }
    override fun onInterrupt() {}

    private var musicBackdrop: MusicCardBackdrop? = null
    private var musicBackdropJob: kotlinx.coroutines.Job? = null
    private val MUSIC_BACKDROP_MIN_INTERVAL_MS = 33L

    /** Blur gaya baru hidup selama overlay ada; berhenti saat layar terkunci. */
    private fun attachMusicBackdrop(view: View) {
        detachMusicBackdrop()
        val layer = MusicCardBackdrop(this, view)
        musicBackdrop = layer
        musicBackdropJob = scope.launch {
            kotlinx.coroutines.flow.combine(
                IslandBus.musicCardBackdrop,
                com.faris.island.core.ScreenState.locked
            ) { geometry, locked -> if (locked) null else geometry }
                // Latest value only, at most one window update per interval: the card morph emits a
                // layout every frame, and every window update is a WindowManager IPC call.
                .conflate()
                .collect {
                    layer.update(it)
                    kotlinx.coroutines.delay(MUSIC_BACKDROP_MIN_INTERVAL_MS)
                }
        }
    }

    private fun detachMusicBackdrop() {
        musicBackdropJob?.cancel()
        musicBackdropJob = null
        musicBackdrop?.close()
        musicBackdrop = null
    }

    override fun onDestroy() {
        detachMusicBackdrop()
        lyricLineHandler.removeCallbacks(lyricLineRunnable)
        touchHandler.removeCallbacksAndMessages(null)
        shrinkHandler.removeCallbacksAndMessages(null)
        lyricLineHandler.removeCallbacksAndMessages(null)
        IslandDiagnostics.recordLazy("SERVICE_DESTROY") { "service destroyed" }
        callMonitor?.stop()
        callMonitor = null
        serviceConnected = false
        if (instance === this) instance = null
        isRunning = instance != null
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        shrinkHandler.removeCallbacks(shrinkRunnable)
        touchHandler.removeCallbacksAndMessages(null)
        unregisterDisplayListener()
        disposeOverlay()
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        @Volatile var isRunning: Boolean = false
            private set

        @Volatile
        private var instance: IslandAccessibilityService? = null

        /** Bumped on every window state or content event. Waiters observe it instead of polling the screen. */
        private val versionFlow = kotlinx.coroutines.flow.MutableStateFlow(0L)
        val windowVersion: kotlinx.coroutines.flow.StateFlow<Long> get() = versionFlow

        /** Content-changed events are costly, so they are subscribed only while a navigation step waits for the screen. */
        private var contentWatchRefs = 0

        @Synchronized
        fun acquireContentWatch() {
            contentWatchRefs++
            applyContentWatchOnMain()
        }

        @Synchronized
        fun releaseContentWatch() {
            contentWatchRefs = (contentWatchRefs - 1).coerceAtLeast(0)
            applyContentWatchOnMain()
        }

        internal fun bumpWindowVersion() {
            versionFlow.value = versionFlow.value + 1
        }

        private fun applyContentWatchOnMain() {
            val enabled = contentWatchRefs > 0
            android.os.Handler(android.os.Looper.getMainLooper()).post { instance?.applyContentWatch(enabled) }
        }

        /** Re-evaluates whether the overlay should exist (used right after an access code is accepted). */
        fun refreshOverlay() {
            val i = instance ?: return
            i.updateOverlayPresence(i.shouldShowOverlay(i.settingsFlow.value, IslandBus.state.value))
        }

        fun setFocusable(focusable: Boolean) {
            instance?.setOverlayFocusable(focusable)
        }

        /** Hides or shows the whole overlay (AI panel and island) without destroying it. */
        fun setOverlayHidden(hidden: Boolean) {
            instance?.setAiHidden(hidden)
        }

        /** Root of the foreground app window, not the overlay. */
        private fun appRoot(): android.view.accessibility.AccessibilityNodeInfo? {
            val svc = instance ?: return null
            val windows = runCatching { svc.windows }.getOrNull().orEmpty()
            val appNode = runCatching {
                windows.firstOrNull {
                    it.type == android.view.accessibility.AccessibilityWindowInfo.TYPE_APPLICATION && it.isActive
                }?.root
            }.getOrNull()
            recycleWindows(windows)
            return appNode ?: svc.rootInActiveWindow
        }

        /** Clicks an exact visible label; substring matches are unsafe for short labels. */
        fun clickByText(text: String): Boolean {
            val root = appRoot() ?: return false
            var found: List<android.view.accessibility.AccessibilityNodeInfo> = emptyList()
            try {
                val wanted = text.trim().replace(Regex("\\s+"), " ").lowercase(java.util.Locale.ROOT)
                if (wanted.isBlank()) return false
                found = root.findAccessibilityNodeInfosByText(text).orEmpty()
                val matches = found.filterNot { it.isEditable }
                val exact = matches.filter { node ->
                    listOf(node.text, node.contentDescription).any { value ->
                        value?.toString()?.trim()?.replace(Regex("\\s+"), " ")
                            ?.equals(wanted, ignoreCase = true) == true
                    }
                }
                // Never fall back to the first partial match: e.g. "Cari" must not tap
                // a TikTok suggestion labelled "Pencarian · ...".
                for (node in exact) {
                    clickUpChain(node, stopOnClickable = true)?.let { return it }
                }
                if (exact.isNotEmpty()) return exact.firstOrNull()?.let { tapNode(it) } ?: false
                // No exact label. Results often add decoration ("Ummi Faris 💕"), so accept a label that STARTS
                // with the wanted text, but only when the wanted text is specific (4+ characters), the match is a
                // single visible node, and it is not a related-search suggestion.
                if (wanted.length < 4) return false
                val loose = matches.filter { node ->
                    node.isVisibleToUser && listOf(node.text, node.contentDescription).any { value ->
                        val v = value?.toString()?.trim()?.replace(Regex("\\s+"), " ").orEmpty()
                        v.startsWith(wanted, ignoreCase = true) && !com.faris.island.ai.SearchControlMatcher.isSuggestionChip(v)
                    }
                }
                val only = loose.singleOrNull() ?: return false
                return clickUpChain(only, stopOnClickable = true) ?: tapNode(only)
            } finally {
                recycleNodes(found + root)
            }
        }

        /** Label tombol putar yang dikenali (dicocokkan persis, tanpa huruf besar/kecil). */
        private val PLAY_LABELS = listOf("Putar", "Play", "Mainkan", "Putar lagu", "Play song", "Putar semua", "Play all")

        /**
         * Menekan tombol Putar yang terlihat di aplikasi di depan, seperti manusia menekan tombol play.
         * Hanya label yang cocok persis; kolom pencarian, saran, dan hasil dilewati.
         */
        fun clickPlayControl(): Boolean {
            val root = appRoot() ?: return false
            try {
                for (label in PLAY_LABELS) {
                    val found = root.findAccessibilityNodeInfosByText(label).orEmpty()
                    try {
                        val hit = found.firstOrNull { node ->
                            !node.isEditable && node.isVisibleToUser && listOf(node.text, node.contentDescription).any { value ->
                                value?.toString()?.trim()?.equals(label, ignoreCase = true) == true
                            }
                        } ?: continue
                        return clickUpChain(hit, stopOnClickable = true) ?: tapNode(hit)
                    } finally {
                        recycleNodes(found)
                    }
                }
            } finally {
                recycleNodes(listOf(root))
            }
            // Ikon tanpa deskripsi: cocokkan nama view id (mis. btn_play) lalu tekan tombolnya.
            return clickByIconKeywords(com.faris.island.ai.UiIcon.PLAY)
        }

        /**
         * Menekan tombol yang nama view id, deskripsi, atau teksnya cocok dengan jenis ikon [icon].
         * Tombol sensitif (telepon, video call) tidak pernah ditekan di sini.
         */
        fun clickByIconKeywords(icon: com.faris.island.ai.UiIcon): Boolean {
            val root = appRoot() ?: return false
            var owned: android.view.accessibility.AccessibilityNodeInfo? = null
            try {
                val hit = findFirstNode(root, 0) { node ->
                    if (!node.isVisibleToUser || node.isEditable) return@findFirstNode false
                    val label = listOf(node.viewIdResourceName, node.contentDescription, node.text)
                        .joinToString(" ") { it?.toString().orEmpty() }
                    if (label.isBlank()) return@findFirstNode false
                    com.faris.island.ai.UiIcon.classify(label) == icon &&
                        !com.faris.island.ai.UiIcon.isSensitiveLabel(label)
                } ?: return false
                owned = hit
                return clickUpChain(hit, stopOnClickable = true) ?: tapNode(hit)
            } finally {
                recycleNodes(listOfNotNull(owned, root))
            }
        }

        /** DFS terbatas kedalaman; mengembalikan node pertama yang lolos [test]. */
        private fun findFirstNode(
            node: android.view.accessibility.AccessibilityNodeInfo,
            depth: Int,
            test: (android.view.accessibility.AccessibilityNodeInfo) -> Boolean
        ): android.view.accessibility.AccessibilityNodeInfo? {
            if (depth > 30) return null
            if (test(node)) return node
            for (i in 0 until node.childCount) {
                val child = node.getChild(i) ?: continue
                val found = findFirstNode(child, depth + 1, test)
                if (found != null) {
                    // A deeper match stays valid after its ancestor is released.
                    if (found !== child) recycleNodes(listOf(child))
                    return found
                }
                recycleNodes(listOf(child))
            }
            return null
        }

        /** Taps the centre of a node on screen, for text that is visible but not clickable itself. */
        private fun tapNode(node: android.view.accessibility.AccessibilityNodeInfo): Boolean {
            val svc = instance ?: return false
            val r = android.graphics.Rect()
            node.getBoundsInScreen(r)
            if (r.isEmpty) return false
            val path = android.graphics.Path().apply { moveTo(r.exactCenterX(), r.exactCenterY()) }
            val stroke = android.accessibilityservice.GestureDescription.StrokeDescription(path, 0, 60)
            val gesture = android.accessibilityservice.GestureDescription.Builder().addStroke(stroke).build()
            return svc.dispatchGesture(gesture, null, null)
        }

        /** Scrolls the first scrollable container of the foreground app. */
        fun scroll(down: Boolean): Boolean {
            val root = appRoot() ?: return false
            val container = findScrollable(root)
            try {
                // Feeds such as TikTok often expose no scrollable node: fall back to a real swipe.
                if (container == null) return swipe(down)
                val action = if (down) {
                    android.view.accessibility.AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
                } else {
                    android.view.accessibility.AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
                }
                return container.performAction(action) || swipe(down)
            } finally {
                recycleNodes(listOfNotNull(container, root))
            }
        }

        /** Full-screen directional swipe, distinct from a semantic scroll-container action. */
        fun swipe(down: Boolean): Boolean = swipeDirection(if (down) "DOWN" else "UP")

        fun swipeDirection(direction: String): Boolean {
            val svc = instance ?: return false
            val dm = svc.resources.displayMetrics
            val w = dm.widthPixels.toFloat()
            val h = dm.heightPixels.toFloat()
            val cx = w / 2f
            val cy = h / 2f
            val coords = when (direction.uppercase()) {
                "LEFT" -> floatArrayOf(w * .78f, cy, w * .22f, cy)
                "RIGHT" -> floatArrayOf(w * .22f, cy, w * .78f, cy)
                "UP" -> floatArrayOf(cx, h * .72f, cx, h * .28f)
                else -> floatArrayOf(cx, h * .28f, cx, h * .72f)
            }
            val path = android.graphics.Path().apply { moveTo(coords[0], coords[1]); lineTo(coords[2], coords[3]) }
            val stroke = android.accessibilityservice.GestureDescription.StrokeDescription(path, 0, 260)
            return svc.dispatchGesture(android.accessibilityservice.GestureDescription.Builder().addStroke(stroke).build(), null, null)
        }

        fun longPressText(text: String): Boolean {
            val svc = instance ?: return false
            val node = findVisibleTextNode(text) ?: return false
            val bounds = android.graphics.Rect().also { node.getBoundsInScreen(it) }
            recycleNodes(listOf(node)) // only the copied bounds are used from here on
            if (bounds.isEmpty) return false
            val path = android.graphics.Path().apply { moveTo(bounds.exactCenterX(), bounds.exactCenterY()) }
            val stroke = android.accessibilityservice.GestureDescription.StrokeDescription(path, 0, 750)
            return svc.dispatchGesture(android.accessibilityservice.GestureDescription.Builder().addStroke(stroke).build(), null, null)
        }

        fun dragTextToText(fromText: String, toText: String): Boolean {
            val svc = instance ?: return false
            val from = findVisibleTextNode(fromText) ?: return false
            val to = findVisibleTextNode(toText) ?: return false
            val a = android.graphics.Rect().also { from.getBoundsInScreen(it) }
            val b = android.graphics.Rect().also { to.getBoundsInScreen(it) }
            recycleNodes(listOf(from, to)) // only the copied bounds are used from here on
            if (a.isEmpty || b.isEmpty) return false
            val path = android.graphics.Path().apply {
                moveTo(a.exactCenterX(), a.exactCenterY())
                lineTo(b.exactCenterX(), b.exactCenterY())
            }
            val stroke = android.accessibilityservice.GestureDescription.StrokeDescription(path, 0, 500)
            return svc.dispatchGesture(android.accessibilityservice.GestureDescription.Builder().addStroke(stroke).build(), null, null)
        }

        /** Two-finger pinch. Only invoke after the foreground content is known to support zoom. */
        fun pinch(zoomIn: Boolean): Boolean {
            val svc = instance ?: return false
            val dm = svc.resources.displayMetrics
            val cx = dm.widthPixels / 2f
            val cy = dm.heightPixels / 2f
            val spread = minOf(dm.widthPixels, dm.heightPixels) * .16f
            val inner = spread * .35f
            val leftStart = if (zoomIn) cx - inner else cx - spread
            val rightStart = if (zoomIn) cx + inner else cx + spread
            val leftEnd = if (zoomIn) cx - spread else cx - inner
            val rightEnd = if (zoomIn) cx + spread else cx + inner
            val builder = android.accessibilityservice.GestureDescription.Builder()
            listOf(leftStart to leftEnd, rightStart to rightEnd).forEach { (startX, endX) ->
                val path = android.graphics.Path().apply { moveTo(startX, cy); lineTo(endX, cy) }
                builder.addStroke(android.accessibilityservice.GestureDescription.StrokeDescription(path, 0, 350))
            }
            return svc.dispatchGesture(builder.build(), null, null)
        }

        private fun findVisibleTextNode(text: String): android.view.accessibility.AccessibilityNodeInfo? {
            val root = appRoot() ?: return null
            val all = root.findAccessibilityNodeInfosByText(text).orEmpty()
            val hit = all.firstOrNull { node ->
                if (!node.isVisibleToUser) return@firstOrNull false
                val bounds = android.graphics.Rect().also { node.getBoundsInScreen(it) }
                !bounds.isEmpty && (node.text?.toString()?.contains(text, true) == true ||
                    node.contentDescription?.toString()?.contains(text, true) == true)
            }
            // The caller owns [hit] and releases it after reading its bounds; the rest is released here.
            recycleNodes(all.filterNot { it === hit } + root)
            return hit
        }

        private fun findScrollable(node: android.view.accessibility.AccessibilityNodeInfo): android.view.accessibility.AccessibilityNodeInfo? {
            // Prefer the largest visible scrollable region: it is usually the feed/list, not a tiny nested control.
            val owned = ArrayList<android.view.accessibility.AccessibilityNodeInfo>()
            var best: android.view.accessibility.AccessibilityNodeInfo? = null
            var bestArea = -1L
            fun visit(current: android.view.accessibility.AccessibilityNodeInfo, depth: Int) {
                if (depth > 24) return
                if (current.isScrollable && current.isVisibleToUser) {
                    val r = android.graphics.Rect().also(current::getBoundsInScreen)
                    val area = if (r.isEmpty) 0L else r.width().toLong() * r.height().toLong()
                    if (area > bestArea) { best = current; bestArea = area }
                }
                for (i in 0 until current.childCount) current.getChild(i)?.let { child ->
                    owned += child
                    visit(child, depth + 1)
                }
            }
            visit(node, 0)
            recycleNodes(owned.filterNot { it === best })
            return best
        }

        fun goBack(): Boolean =
            instance?.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK) == true

        /** Home, recents, notifications, quick settings, app drawer, split screen, lock, screenshot, power menu. */
        fun performSystemKey(key: String): Boolean {
            val svc = instance ?: return false
            val action = when (key) {
                "HOME" -> android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_HOME
                "RECENTS" -> android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_RECENTS
                "NOTIFICATIONS" -> android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS
                "QUICK_SETTINGS" -> android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS
                "ALL_APPS" -> if (android.os.Build.VERSION.SDK_INT >= 31) {
                    android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_ACCESSIBILITY_ALL_APPS
                } else return false
                "SPLIT_SCREEN" -> if (android.os.Build.VERSION.SDK_INT >= 24) {
                    android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN
                } else return false
                "LOCK" -> android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN
                "SCREENSHOT" -> android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT
                "POWER" -> android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_POWER_DIALOG
                else -> return false
            }
            return svc.performGlobalAction(action)
        }

        /** Text and descriptions visible in the foreground app. */
        fun visibleTexts(): List<String> {
            val root = appRoot() ?: return emptyList()
            val out = LinkedHashSet<String>()
            try {
                collectTexts(root, out, 0)
            } finally {
                recycleNodes(listOf(root))
            }
            return out.toList()
        }

        private fun collectTexts(node: android.view.accessibility.AccessibilityNodeInfo, out: MutableSet<String>, depth: Int) {
            if (depth > 40 || out.size >= 150) return
            if (node.isVisibleToUser) {
                node.text?.toString()?.trim()?.takeIf { it.length in 2..200 }?.let { out.add(it) }
                node.contentDescription?.toString()?.trim()?.takeIf { it.length in 2..200 }?.let { out.add(it) }
            }
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let {
                    collectTexts(it, out, depth + 1)
                    recycleNodes(listOf(it))
                }
            }
        }

        private fun findEditable(node: android.view.accessibility.AccessibilityNodeInfo): android.view.accessibility.AccessibilityNodeInfo? {
            if (node.isEditable) return node
            for (i in 0 until node.childCount) {
                val child = node.getChild(i) ?: continue
                val found = findEditable(child)
                if (found != null) {
                    if (found !== child) recycleNodes(listOf(child))
                    return found
                }
                recycleNodes(listOf(child))
            }
            return null
        }

        /** Presses the keyboard's enter/search key in the focused field (Android 11+). */
        fun pressEnter(): Boolean {
            if (android.os.Build.VERSION.SDK_INT < 30) return false
            val root = appRoot() ?: return false
            val focus = root.findFocus(android.view.accessibility.AccessibilityNodeInfo.FOCUS_INPUT)
            val field = focus ?: findEditable(root)
            try {
                if (field == null) return false
                return field.performAction(
                    android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id
                )
            } finally {
                recycleNodes(listOfNotNull(focus, field, root))
            }
        }

        /** Taps raw screen coordinates. Needs canPerformGestures in the service config. */
        fun tapAt(x: Float, y: Float): Boolean {
            val svc = instance ?: return false
            val dm = svc.resources.displayMetrics
            if (x < 0f || y < 0f || x > dm.widthPixels || y > dm.heightPixels) return false
            val path = android.graphics.Path().apply { moveTo(x, y) }
            val stroke = android.accessibilityservice.GestureDescription.StrokeDescription(path, 0, 60)
            return svc.dispatchGesture(android.accessibilityservice.GestureDescription.Builder().addStroke(stroke).build(), null, null)
        }

        /** Sets text in the focused editable field, search boxes included. Never a password field. */
        fun typeIntoFocused(text: String): Boolean {
            val root = appRoot() ?: return false
            val target = root.findFocus(android.view.accessibility.AccessibilityNodeInfo.FOCUS_INPUT)
            try {
                if (target == null) return false
                if (!target.isEditable || target.isPassword) return false
                val args = android.os.Bundle().apply {
                    putCharSequence(
                        android.view.accessibility.AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,
                        text
                    )
                }
                return target.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_SET_TEXT, args)
            } finally {
                recycleNodes(listOfNotNull(target, root))
            }
        }

        fun screenSize(): Pair<Int, Int>? {
            val dm = instance?.resources?.displayMetrics ?: return null
            return dm.widthPixels to dm.heightPixels
        }

        /**
         * Centre of the keyboard's action key (magnifier / Go / Enter) for a finger-like tap through Shizuku.
         * Uses the key's own bounds when the keyboard exposes it; otherwise the bottom-right corner of the
         * keyboard window, where every common keyboard puts that key.
         */
        fun imeActionKeyCenter(): Pair<Int, Int>? {
            val svc = instance ?: return null
            val windows = runCatching { svc.windows }.getOrNull().orEmpty()
            val win = windows.firstOrNull { it.type == android.view.accessibility.AccessibilityWindowInfo.TYPE_INPUT_METHOD }
            val bounds = android.graphics.Rect()
            // win.root is a node of its own, so the window is released as soon as its bounds and root are read.
            val imeRoot = win?.let { w -> runCatching { w.getBoundsInScreen(bounds); w.root }.getOrNull() }
            recycleWindows(windows)
            if (win == null || bounds.isEmpty) {
                recycleNodes(listOfNotNull(imeRoot))
                return null
            }
            val all = mutableListOf<android.view.accessibility.AccessibilityNodeInfo>()
            try {
            if (imeRoot != null) {
                collectAll(imeRoot, all, 0)
                val key = all.firstOrNull { n ->
                    n.isVisibleToUser && listOf(n.text, n.contentDescription).any {
                        it?.toString()?.trim()?.lowercase(java.util.Locale.ROOT) in IME_ACTION_LABELS
                    }
                }
                if (key != null) {
                    val r = android.graphics.Rect().also { key.getBoundsInScreen(it) }
                    if (!r.isEmpty) return r.centerX() to r.centerY()
                }
            }
            return (bounds.right - bounds.width() * 8 / 100) to (bounds.bottom - bounds.height() * 11 / 100)
            } finally { recycleNodes(all) }
        }

        private val IME_ACTION_LABELS = setOf("search", "cari", "telusuri", "go", "enter", "return", "done", "selesai")

        /**
         * Taps the keyboard's own action key (magnifier / Go / Enter) through the input-method window.
         * This is the route for apps that ignore ACTION_IME_ENTER. Returns false when the keyboard
         * window is not exposed or has no such key.
         */
        fun tapImeActionKey(): Boolean {
            val svc = instance ?: return false
            val windows = runCatching { svc.windows }.getOrNull().orEmpty()
            val imeRoot = runCatching {
                windows.firstOrNull {
                    it.type == android.view.accessibility.AccessibilityWindowInfo.TYPE_INPUT_METHOD
                }?.root
            }.getOrNull()
            recycleWindows(windows)
            if (imeRoot == null) return false
            val all = mutableListOf<android.view.accessibility.AccessibilityNodeInfo>()
            collectAll(imeRoot, all, 0)
            try {
            val key = all.firstOrNull { n ->
                n.isVisibleToUser && listOf(n.text, n.contentDescription).any {
                    it?.toString()?.trim()?.lowercase(java.util.Locale.ROOT) in IME_ACTION_LABELS
                }
            } ?: return false
            if (clickUpChain(key, stopOnClickable = false) == true) return true
            return tapNode(key)
            } finally { recycleNodes(all) }
        }

        private val SEARCH_WORDS = listOf("cari", "search", "telusuri")

        /** True when the focused input is a search field (by hint, view id, class or label). */
        fun focusedIsSearchField(): Boolean {
            val root = appRoot() ?: return false
            val field = root.findFocus(android.view.accessibility.AccessibilityNodeInfo.FOCUS_INPUT)
            try {
                if (field == null) return false
                if (field.isPassword) return false
                val hint = field.hintText?.toString().orEmpty()
                val id = field.viewIdResourceName.orEmpty()
                val cls = field.className?.toString().orEmpty()
                return SEARCH_WORDS.any { w ->
                    hint.contains(w, true) || id.contains(w, true) || cls.contains(w, true)
                } || looksLikeSearch(field)
            } finally {
                recycleNodes(listOfNotNull(field, root))
            }
        }

        private fun topOf(node: android.view.accessibility.AccessibilityNodeInfo): Int =
            android.graphics.Rect().also { node.getBoundsInScreen(it) }.top

        /** Right screen edge of a node; used by tapSearchButton to prefer the top-right magnifier. */
        private fun rightOf(node: android.view.accessibility.AccessibilityNodeInfo): Int =
            android.graphics.Rect().also { node.getBoundsInScreen(it) }.right

        /** True when a node's label, description, hint or view id names a search control or field. */
        private fun looksLikeSearch(node: android.view.accessibility.AccessibilityNodeInfo): Boolean =
            com.faris.island.ai.SearchControlMatcher.isSearchControl(
                text = node.text?.toString().orEmpty(),
                description = node.contentDescription?.toString().orEmpty(),
                hint = node.hintText?.toString().orEmpty(),
                viewId = node.viewIdResourceName.orEmpty()
            )

        private fun isImageLike(node: android.view.accessibility.AccessibilityNodeInfo): Boolean =
            node.className?.toString()?.contains("Image", ignoreCase = true) == true

        private fun labelOf(node: android.view.accessibility.AccessibilityNodeInfo): String =
            node.text?.toString()?.trim().orEmpty().ifBlank { node.contentDescription?.toString()?.trim().orEmpty() }

        private fun hasClickableAncestor(node: android.view.accessibility.AccessibilityNodeInfo): Boolean {
            var current: android.view.accessibility.AccessibilityNodeInfo? = node
            var owned = false
            var depth = 0
            while (current != null && depth++ < ANCESTOR_WALK_MAX_DEPTH) {
                if (current.isClickable) {
                    releaseIfOwned(current, owned)
                    return true
                }
                val next = current.parent
                releaseIfOwned(current, owned)
                current = next
                owned = true
            }
            return false
        }

        /** Releases [node] only when this code obtained it (the caller's own nodes are never released here). */
        private fun releaseIfOwned(node: android.view.accessibility.AccessibilityNodeInfo, owned: Boolean) {
            if (owned) recycleNodes(listOf(node))
        }

        /**
         * Walks from [start] up through its parents and performs ACTION_CLICK on the first clickable node.
         * [start] belongs to the caller. Every parent obtained here is released.
         * stopOnClickable = false: a failed click keeps walking up; returns true only after a successful click.
         * stopOnClickable = true: the first clickable node decides and its result is returned; null when no
         * ancestor is clickable (the caller then falls back to a gesture tap).
         */
        private fun clickUpChain(start: android.view.accessibility.AccessibilityNodeInfo, stopOnClickable: Boolean): Boolean? {
            var cur: android.view.accessibility.AccessibilityNodeInfo? = start
            var owned = false
            var depth = 0
            while (cur != null && depth++ < ANCESTOR_WALK_MAX_DEPTH) {
                if (cur.isClickable) {
                    val ok = cur.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK)
                    if (ok || stopOnClickable) {
                        releaseIfOwned(cur, owned)
                        return ok
                    }
                }
                val next = cur.parent
                releaseIfOwned(cur, owned)
                cur = next
                owned = true
            }
            return if (stopOnClickable) null else false
        }

        /**
         * API 26-32 need recycle() to return a node to the pool; without it each obtain() allocates again.
         * From API 33 the call is unnecessary and is skipped. Dedupe is by identity, so a list that also
         * holds the root is safe. A failed recycle (already recycled) is ignored.
         */
        /** Window objects from svc.windows are pooled on API 26-32 as well; release them once their roots are read. */
        @Suppress("DEPRECATION")
        private fun recycleWindows(windows: Iterable<android.view.accessibility.AccessibilityWindowInfo>) {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) return
            windows.toSet().forEach { runCatching { it.recycle() } }
        }

        @Suppress("DEPRECATION")
        private fun recycleNodes(nodes: Iterable<android.view.accessibility.AccessibilityNodeInfo>) {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) return
            nodes.toSet().forEach { runCatching { it.recycle() } }
        }

        private fun collectAll(
            node: android.view.accessibility.AccessibilityNodeInfo,
            out: MutableList<android.view.accessibility.AccessibilityNodeInfo>,
            depth: Int
        ) {
            if (depth > 40 || out.size > 500) {
                // Obtained but not kept: release it here or it never returns to the pool.
                recycleNodes(listOf(node))
                return
            }
            out += node
            for (i in 0 until node.childCount) node.getChild(i)?.let { collectAll(it, out, depth + 1) }
        }

        private data class SearchSortKey(
            val band: Int,
            val negRight: Int,
            val idRank: Int,
            val clickRank: Int
        )

        /**
         * Taps the search control of the foreground app. Apps often expose it as an icon whose label is
         * "Search Button" rather than visible text, so labels, descriptions and ids are all checked.
         * The top part of the screen is searched first, so result cards further down are never tapped.
         * [allowBottomBar] also accepts a bottom navigation tab (Instagram, Play Store). When an icon exposes
         * no click action, the centre of the icon is tapped with a gesture instead of giving up.
         */
        fun tapSearchButton(allowBottomBar: Boolean = false): Boolean {
            val svc = instance ?: return false
            val root = appRoot() ?: return false
            val h = svc.resources.displayMetrics.heightPixels
            val topLimit = h * 38 / 100
            val bottomStart = h * 82 / 100
            val all = mutableListOf<android.view.accessibility.AccessibilityNodeInfo>()
            collectAll(root, all, 0)
            try {
            val candidates = all.filter { n ->
                val y = topOf(n)
                n.isVisibleToUser && !n.isEditable && looksLikeSearch(n) &&
                    (y < topLimit || (allowBottomBar && y >= bottomStart)) &&
                    (hasClickableAncestor(n) || isImageLike(n))
            }
            val keys = HashMap<android.view.accessibility.AccessibilityNodeInfo, SearchSortKey>(candidates.size * 2)
            for (n in candidates) {
                val y = topOf(n)
                keys[n] = SearchSortKey(
                    band = if (y < topLimit) 0 else 1,
                    // the app bar (TikTok, YouTube, WhatsApp, Telegram, Facebook). A "Cari" label on
                    // the LEFT of a suggestions/results page must never win over the top-right icon.
                    negRight = if (y < topLimit) -rightOf(n) else 0,
                    idRank = if (n.viewIdResourceName?.contains("search", true) == true) 0 else 1,
                    clickRank = if (hasClickableAncestor(n)) 0 else 1
                )
            }
            val ordered = candidates.sortedWith(compareBy(
                { keys[it]!!.band },
                { keys[it]!!.negRight },
                { keys[it]!!.idRank },
                { keys[it]!!.clickRank }
            ))
            for (node in ordered) {
                if (clickUpChain(node, stopOnClickable = false) == true) return true
                if (tapNode(node)) return true
            }
            return false
            } finally { recycleNodes(all) }
        }

        /** What the foreground app currently offers for searching; read-only, never taps. */
        data class SearchProbe(
            val hasField: Boolean,
            val hasControl: Boolean,
            val hasHomeTab: Boolean,
            val keyboardOpen: Boolean
        )

        fun probeSearch(): SearchProbe? {
            val svc = instance ?: return null
            val root = appRoot() ?: return null
            val h = svc.resources.displayMetrics.heightPixels
            val topLimit = h * 38 / 100
            val bottomStart = h * 82 / 100
            val all = mutableListOf<android.view.accessibility.AccessibilityNodeInfo>()
            collectAll(root, all, 0)
            try {
            val visible = all.filter { it.isVisibleToUser }
            val fields = visible.filter { it.isEditable && !it.isPassword }
            // A focused field only counts as "the search field" when it is search-like or sits in the top area;
            // the chat message box (bottom) must never be mistaken for it.
            val hasField = fields.any { looksLikeSearch(it) || (it.isFocused && topOf(it) < topLimit) }
            val hasControl = visible.any { n ->
                val y = topOf(n)
                !n.isEditable && looksLikeSearch(n) && (y < topLimit || y >= bottomStart) &&
                    (hasClickableAncestor(n) || isImageLike(n))
            }
            val hasHome = visible.any { n ->
                val y = topOf(n)
                !n.isEditable && com.faris.island.ai.SearchControlMatcher.isHomeTab(labelOf(n)) &&
                    (y < h * 20 / 100 || y > h * 75 / 100) && hasClickableAncestor(n)
            }
            return SearchProbe(hasField, hasControl, hasHome, keyboardOpen = fields.any { it.isFocused })
            } finally { recycleNodes(all) }
        }

        /** Taps the app's "Beranda" / "Home" / "Chat" tab, the way back to its main page. */
        fun tapHomeTab(): Boolean {
            val svc = instance ?: return false
            val root = appRoot() ?: return false
            val h = svc.resources.displayMetrics.heightPixels
            val all = mutableListOf<android.view.accessibility.AccessibilityNodeInfo>()
            collectAll(root, all, 0)
            try {
            val tabs = all.filter { n ->
                val y = topOf(n)
                n.isVisibleToUser && !n.isEditable &&
                    com.faris.island.ai.SearchControlMatcher.isHomeTab(labelOf(n)) &&
                    (y < h * 20 / 100 || y > h * 75 / 100)
            }
            for (node in tabs) {
                if (clickUpChain(node, stopOnClickable = false) == true) return true
                if (tapNode(node)) return true
            }
            return false
            } finally { recycleNodes(all) }
        }

        /**
         * Types into a search field. A focused field or one labelled as search is preferred. The topmost
         * field is used only when [allowAny] is set, which the caller does after tapping the search control.
         * Password fields are never used.
         */
        fun typeIntoSearch(text: String, allowAny: Boolean = false): Boolean {
            val root = appRoot() ?: return false
            val fields = mutableListOf<android.view.accessibility.AccessibilityNodeInfo>()
            collectEditable(root, fields)
            try {
            val usable = fields.filter { !it.isPassword }
            // Keep the conditional fallback grouped so the final Elvis operator applies
            // to the entire nullable candidate chain on every Kotlin compiler version.
            // A focused field only qualifies when it is search-like or in the top area, so a chat message box
            // that happens to hold focus never receives the search query.
            val topLimit = (instance?.resources?.displayMetrics?.heightPixels ?: 0) * 38 / 100
            val target: android.view.accessibility.AccessibilityNodeInfo =
                usable.firstOrNull { it.isFocused && (looksLikeSearch(it) || topOf(it) < topLimit) }
                    ?: usable.firstOrNull { looksLikeSearch(it) }
                    ?: (if (allowAny) usable.minByOrNull { topOf(it) } else null)
                    ?: return false
            target.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_FOCUS)
            val args = android.os.Bundle().apply {
                putCharSequence(
                    android.view.accessibility.AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,
                    text
                )
            }
            return target.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_SET_TEXT, args)
            } finally { recycleNodes(fields + root) }
        }

        /**
         * Opens the first actual content card after a search. Do not tap the first text node:
         * TikTok and other feeds expose related-search chips ("Pencarian · ...") before videos,
         * which previously made the agent open a suggestion instead of the first result.
         * Candidates must be clickable content-sized regions; tiny chips and navigation controls
         * are excluded. The uppermost content row wins, with the largest card in that row preferred.
         */
        fun tapFirstResult(): Boolean {
            val svc = instance ?: return false
            val root = appRoot() ?: return false
            val metrics = svc.resources.displayMetrics
            val screenH = metrics.heightPixels
            val screenW = metrics.widthPixels
            val all = mutableListOf<android.view.accessibility.AccessibilityNodeInfo>()
            collectAll(root, all, 0)
            try {
            data class Candidate(
                val node: android.view.accessibility.AccessibilityNodeInfo,
                val bounds: android.graphics.Rect,
                val label: String,
                val area: Long
            )
            val candidates = all.mapNotNull { node ->
                if (!node.isVisibleToUser || !node.isClickable || node.isEditable) return@mapNotNull null
                val bounds = android.graphics.Rect().also(node::getBoundsInScreen)
                if (bounds.isEmpty || bounds.top < screenH * 24 / 100 || bounds.bottom > screenH * 90 / 100) return@mapNotNull null
                val label = listOfNotNull(node.text?.toString(), node.contentDescription?.toString())
                    .joinToString(" ").trim()
                val lower = label.lowercase(java.util.Locale.ROOT)
                val isSearchChrome = lower in setOf("cari", "search", "pencarian", "telusuri", "beranda", "home", "profil", "profile") ||
                    lower.startsWith("pencarian ·") || lower.startsWith("search ·") ||
                    lower.startsWith("cari ·") || lower.contains("related search")
                val area = bounds.width().toLong() * bounds.height().toLong()
                val minArea = (screenW.toLong() * screenH.toLong() * 0.012).toLong()
                val maxArea = (screenW.toLong() * screenH.toLong() * 0.62).toLong()
                if (isSearchChrome || area < minArea || area > maxArea) return@mapNotNull null
                Candidate(node, bounds, label, area)
            }
            if (candidates.isEmpty()) return false
            val firstRowTop = candidates.minOf { it.bounds.top }
            val rowTolerance = (screenH * 0.12f).toInt()
            val firstRow = candidates.filter { it.bounds.top <= firstRowTop + rowTolerance }
            val ordered = firstRow.sortedWith(
                compareByDescending<Candidate> { it.area }
                    .thenBy { it.bounds.left }
            ) + candidates.filterNot { it in firstRow }.sortedBy { it.bounds.top }
            for (candidate in ordered) {
                if (candidate.node.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK)) return true
                // Some apps expose a non-clickable text child inside the clickable result card.
                var parent = candidate.node.parent
                var depth = 0
                while (parent != null && depth++ < 5) {
                    val r = android.graphics.Rect().also(parent::getBoundsInScreen)
                    val parentArea = r.width().toLong() * r.height().toLong()
                    if (parent.isClickable && parentArea <= screenW.toLong() * screenH.toLong() * 0.62 &&
                        parent.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK)) {
                        recycleNodes(listOf(parent))
                        return true
                    }
                    val next = parent.parent
                    recycleNodes(listOf(parent))
                    parent = next
                }
                parent?.let { recycleNodes(listOf(it)) }
            }
            return false
            } finally { recycleNodes(all) }
        }


        /** True when the focused input in the foreground app is a password field. */
        fun focusedIsPassword(): Boolean {
            val root = appRoot() ?: return false
            val field = root.findFocus(android.view.accessibility.AccessibilityNodeInfo.FOCUS_INPUT)
            try {
                return field?.isPassword == true
            } finally {
                recycleNodes(listOfNotNull(field, root))
            }
        }

        /**
         * Types into the message box of the foreground app. Search bars are skipped, so a search query
         * never overwrites the chat text. Returns false when no suitable field is on screen.
         */
        fun typeText(text: String): Boolean {
            val root = appRoot() ?: return false
            val fields = mutableListOf<android.view.accessibility.AccessibilityNodeInfo>()
            collectEditable(root, fields)
            try {
            val infos = fields.map { node ->
                val r = android.graphics.Rect()
                node.getBoundsInScreen(r)
                com.faris.island.ai.InputPicker.Field(
                    top = r.top,
                    hint = (node.hintText ?: node.contentDescription ?: "").toString(),
                    focused = node.isFocused,
                    password = node.isPassword
                )
            }
            val idx = com.faris.island.ai.InputPicker.pick(infos) ?: return false
            val target = fields[idx]
            target.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_FOCUS)
            val args = android.os.Bundle().apply {
                putCharSequence(
                    android.view.accessibility.AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,
                    text
                )
            }
            return target.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_SET_TEXT, args)
            } finally { recycleNodes(fields + root) }
        }

        private fun collectEditable(
            node: android.view.accessibility.AccessibilityNodeInfo,
            out: MutableList<android.view.accessibility.AccessibilityNodeInfo>
        ) {
            if (node.isEditable && node.isVisibleToUser) out += node
            for (i in 0 until node.childCount) node.getChild(i)?.let { child ->
                collectEditable(child, out)
                if (out.none { it === child }) recycleNodes(listOf(child))
            }
        }

        /**
         * On-demand screen capture for the AI assistant (null when the service is not running).
         * The accessibility tree is walked ONLY at this moment — never continuously.
         */
        /**
         * Reads the foreground app while temporarily hiding Aether Island's conversation
         * panel/island overlay. This prevents the assistant UI from covering or becoming the
         * apparent screen content during agent observation. The overlay is always restored.
         */
        suspend fun captureScreenContext(): com.faris.island.ai.ScreenReader.CaptureResult? {
            val svc = instance ?: return null
            return withOverlayHidden(svc) {
                kotlinx.coroutines.delay(HIDE_BEFORE_CAPTURE_MS)
                com.faris.island.ai.ScreenReader.capture(svc, svc.applicationContext)
            }
        }

        /** Captures only the underlying foreground app, never the visible AI conversation panel. */
        suspend fun captureScreenImageJpeg(): ByteArray? {
            val svc = instance ?: return null
            return withOverlayHidden(svc) {
                kotlinx.coroutines.delay(HIDE_BEFORE_CAPTURE_MS)
                com.faris.island.ai.ScreenReader.captureScreenshotJpeg(svc)
            }
        }

        private suspend fun <T> withOverlayHidden(
            svc: IslandAccessibilityService,
            block: suspend () -> T
        ): T {
            val view = svc.overlayView
            val previousAlpha = view?.alpha ?: 1f
            val previousVisibility = view?.visibility ?: android.view.View.VISIBLE
            // Hide visually AND from normal accessibility traversal while observing the target app.
            // The short commit delay prevents a stale frame of the AI panel entering a screenshot.
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main.immediate) {
                view?.alpha = 0f
                view?.visibility = android.view.View.INVISIBLE
            }
            try {
                return block()
            } finally {
                // (Berhenti / request baru / reset sesi). withContext biasa akan melempar
                // CancellationException sebelum menyentuh alpha/visibility dan meninggalkan
                // overlay tersembunyi permanen; NonCancellable menjamin restore selalu jalan.
                kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable + kotlinx.coroutines.Dispatchers.Main.immediate) {
                    if (svc.overlayView === view) {
                        view?.visibility = previousVisibility
                        view?.alpha = previousAlpha
                    }
                }
            }
        }
        private const val HIDE_BEFORE_CAPTURE_MS = 220L
        private const val ANCESTOR_WALK_MAX_DEPTH = 30

        /**
         * Null when the service is not running; true when the running service was granted
         * window-content access (fresh config); false when it still runs with the pre-AI
         * config and needs a manual off/on toggle in system Settings.
         */
        fun canReadScreen(): Boolean? {
            val svc = instance ?: return null
            return runCatching { svc.serviceInfo?.canRetrieveWindowContent }.getOrNull()
        }
    }
}
