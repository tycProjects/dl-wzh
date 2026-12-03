package com.example.ronaldobongo

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.accessibility.AccessibilityEvent

/**
 * Observes unconsumed physical key codes and text-change event types only. Never reads text,
 * source nodes, or window content; never consumes key input. Relative mouse events stay unrequested.
 */
class InputMonitorService : AccessibilityService() {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var lastPhysicalKeyAt = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        current = this
        applyConfig()
    }

    override fun onKeyEvent(event: KeyEvent): Boolean {
        try {
            if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                lastPhysicalKeyAt = android.os.SystemClock.uptimeMillis()
                FloatingCatService.keyPressed(event.keyCode)
            }
        } catch (_: Throwable) {
        }
        // false = not handled here: the key goes on to the game / Key Mapper unchanged.
        return false
    }

    /**
     * Key Mapper's text-input action may expose only a text-change accessibility event, not the
     * physical key. We use the event type alone as a generic animation signal and never inspect
     * event.text, source nodes, or window content. Game keymaps should use the app's broadcast action.
     */
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED) return
        if (!FloatingCatService.isRunning() || !getSharedPreferences("bongo", MODE_PRIVATE).getBoolean("keyCapture", true)) return
        val now = android.os.SystemClock.uptimeMillis()
        if (now - lastPhysicalKeyAt < 90L) return
        FloatingCatService.typedInput()
    }

    /** Relative mouse observation consumes that source on Android; never request it in pass-through mode. */
    override fun onMotionEvent(event: MotionEvent) = Unit

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        if (current === this) current = null
        super.onDestroy()
    }

    /** Key/text signals are registered only while the overlay is running and capture is enabled. */
    private fun applyConfig() {
        val prefs = getSharedPreferences("bongo", MODE_PRIVATE)
        val running = FloatingCatService.isRunning()
        val wantKeys = running && prefs.getBoolean("keyCapture", true)
        val info = serviceInfo ?: return
        info.flags = if (wantKeys) info.flags or AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS
                     else info.flags and AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS.inv()
        info.eventTypes = if (wantKeys) AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED else 0
        if (Build.VERSION.SDK_INT >= 34) info.setMotionEventSources(0)
        serviceInfo = info
    }

    companion object {
        @Volatile private var current: InputMonitorService? = null
        fun refresh() {
            current?.let { service -> service.mainHandler.post { service.applyConfig() } }
        }
    }
}
