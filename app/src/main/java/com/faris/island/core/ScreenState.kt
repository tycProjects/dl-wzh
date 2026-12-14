package com.faris.island.core

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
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

    // True only while the AccessibilityService has successfully attached the drawing window.
    // Screen-on/unlocked is not sufficient: the overlay may be disposed while the service remains alive.
    private val _overlayAttached = MutableStateFlow(false)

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

    private val refreshScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    /**
     * Sama dengan [refresh], tetapi dua panggilan sistem (PowerManager, KeyguardManager) dibaca di thread
     * latar. Dipakai di jalur yang berjalan setiap perubahan state dari thread UI, agar tidak menahan
     * frame morph. Perubahan nilai tetap sampai ke pemakai lewat [interactive] dan [locked].
     */
    fun refreshAsync(context: android.content.Context) {
        val app = context.applicationContext
        refreshScope.launch { refresh(app) }
    }

    /**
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
     * Jalur cepat hanya membaca satu StateFlow dan tidak mengalokasikan apa pun.
     */
    suspend fun awaitVisible() {
        if (_renderActive.value) return
        _renderActive.first { it }
    }
}
