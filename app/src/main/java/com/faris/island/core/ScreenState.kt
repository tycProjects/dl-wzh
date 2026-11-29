package com.faris.island.core

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first

/**
 * Whether the screen is on. Repeating animation loops (waveform, lyric ticker, call timer, drift)
 * wait here while the screen is off, so they do not wake the CPU for nothing.
 * Updated by a SCREEN_ON / SCREEN_OFF receiver registered in IslandApplication.
 */
object ScreenState {
    private val _interactive = MutableStateFlow(true)
    val interactive: StateFlow<Boolean> = _interactive.asStateFlow()

    fun set(on: Boolean) {
        _interactive.value = on
        recomputeRenderActive()
    }

    private val _powerSave = MutableStateFlow(false)

    /** True while Android's battery saver is on. Decorative animation clocks then run at a
     *  lower tick rate (see DeviceProfile.setPowerSave); rendering features are unchanged. */
    val powerSave: StateFlow<Boolean> = _powerSave.asStateFlow()

    fun refreshPowerSave(context: android.content.Context) {
        val pm = context.getSystemService(android.content.Context.POWER_SERVICE) as? android.os.PowerManager
        val on = pm?.isPowerSaveMode == true
        _powerSave.value = on
        // Decorative loops read DeviceProfile.tickMs on every iteration, so mirroring the
        // system Battery Saver here slows ambient animation clocks without touching any
        // feature, layout or interaction timing.
        DeviceProfile.setPowerSave(on)
    }

    // True only while the AccessibilityService has successfully attached the drawing window.
    // Screen-on/unlocked is not sufficient: the overlay may be disposed while the service remains alive.
    private val _overlayAttached = MutableStateFlow(false)
    val overlayAttached: StateFlow<Boolean> = _overlayAttached.asStateFlow()

    fun setOverlayAttached(attached: Boolean) {
        _overlayAttached.value = attached
        recomputeRenderActive()
    }

    private val _locked = MutableStateFlow(false)

    /** True while the keyguard (lock screen) is showing. The island and every banner are hidden then. */
    val locked: StateFlow<Boolean> = _locked.asStateFlow()

    /** Re-reads the keyguard state from the system. Safe to call often; no permission needed. */
    fun refreshLocked(context: android.content.Context) {
        val km = context.getSystemService(android.content.Context.KEYGUARD_SERVICE) as? android.app.KeyguardManager
        _locked.value = km?.isKeyguardLocked == true
        recomputeRenderActive()
    }

    /**
     * Re-reads both flags from the system. Gates call this before deciding, so a missed broadcast can no
     * longer leave the island or the notification listener stuck on a stale "locked" or "not interactive".
     */
    fun refresh(context: android.content.Context) {
        val pm = context.getSystemService(android.content.Context.POWER_SERVICE) as? android.os.PowerManager
        _interactive.value = pm?.isInteractive ?: true
        recomputeRenderActive()
        refreshLocked(context)
    }

    /**
     * STAGE 178 — single source of truth for "may anything animate/render right now".
     * True only while the display is interactive, the keyguard is unlocked AND the overlay window
     * is attached to WindowManager. Derived once here; every decorative clock reads this flag
     * instead of re-deriving it.
     */
    private val _renderActive = MutableStateFlow(false)
    val renderActive: StateFlow<Boolean> = _renderActive.asStateFlow()

    // The three inputs are written from different threads (main handler, receiver, service), so the
    // derived value is recomputed under a lock; a plain `value =` from two threads could leave a
    // stale "true" after the overlay was detached.
    private val renderLock = Any()
    private fun recomputeRenderActive() {
        synchronized(renderLock) {
            _renderActive.value = _interactive.value && !_locked.value && _overlayAttached.value
        }
    }

    /**
     * Returns at once while rendering is allowed; otherwise suspends (no CPU, no timer) until it is.
     * Before stage 178 this built a new `combine(...)` flow on EVERY call — three collector
     * coroutines plus a channel per tick, per animation loop, at ~30 Hz while the overlay was
     * visible. The fast path is now one volatile read and allocates nothing.
     */
    suspend fun awaitVisible() {
        if (_renderActive.value) return
        _renderActive.first { it }
    }
}
