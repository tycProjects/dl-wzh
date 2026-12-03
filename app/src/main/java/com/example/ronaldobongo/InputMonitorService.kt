package com.example.ronaldobongo

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.accessibility.AccessibilityEvent

/**
 * Observes key codes and optional mouse motion only; never reads text or app window content.
 * It never consumes anything: keys and mouse events always continue to the game/app untouched.
 */
class InputMonitorService : AccessibilityService() {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var mouseSourceOn = false
    private var keysOn = false

    override fun onServiceConnected() {
        super.onServiceConnected()
        current = this
        // The key filter flag now lives in input_monitor_service.xml, so by default the
        // service config is left exactly as declared. Mouse sources stay OFF unless the user opts in.
        applyConfig()
    }

    override fun onKeyEvent(event: KeyEvent): Boolean {
        try {
            // Ignore keys injected by other apps (Key Mapper etc.): only real hardware keys animate Ronaldo.
            val fromHardware = event.deviceId >= 0 && event.device?.isVirtual != true
            if (fromHardware && event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                FloatingCatService.keyPressed(event.keyCode)
            }
        } catch (_: Throwable) {
            // Never let the animation break typing.
        }
        // false = not handled here: the key goes on to the game unchanged.
        return false
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit

    override fun onDestroy() {
        if (current === this) current = null
        super.onDestroy()
    }

    override fun onMotionEvent(event: MotionEvent) {
        if (Build.VERSION.SDK_INT < 34) return
        if ((event.source and InputDevice.SOURCE_MOUSE) != InputDevice.SOURCE_MOUSE) return
        try {
            when (event.actionMasked) {
                MotionEvent.ACTION_HOVER_MOVE, MotionEvent.ACTION_MOVE -> FloatingCatService.mouseMoved(event.rawX, event.rawY)
                MotionEvent.ACTION_BUTTON_PRESS, MotionEvent.ACTION_DOWN -> FloatingCatService.mouseClicked(event.rawX, event.rawY)
            }
        } catch (_: Throwable) {
        }
    }

    /**
     * The system only routes input through this service while it is actually needed:
     * the overlay is running AND the user left key capture on. Otherwise the key filter and
     * mouse source are switched off, so keyboard and mouse behave exactly as without the app.
     */
    private fun applyConfig() {
        val prefs = getSharedPreferences("bongo", MODE_PRIVATE)
        val running = FloatingCatService.isRunning()
        val wantKeys = running && prefs.getBoolean("keyCapture", true)
        val wantMouse = running && Build.VERSION.SDK_INT >= 34 && prefs.getBoolean("mouseTracking", false)
        if (wantKeys == keysOn && wantMouse == mouseSourceOn) return
        val info = serviceInfo ?: return
        info.flags = if (wantKeys) info.flags or AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS
                     else info.flags and AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS.inv()
        if (Build.VERSION.SDK_INT >= 34) info.setMotionEventSources(if (wantMouse) InputDevice.SOURCE_MOUSE else 0)
        serviceInfo = info
        keysOn = wantKeys
        mouseSourceOn = wantMouse
    }

    companion object {
        @Volatile private var current: InputMonitorService? = null
        fun refresh() {
            current?.let { service -> service.mainHandler.post { service.applyConfig() } }
        }
        fun setMouseTracking(enabled: Boolean) = refresh()
    }
}
