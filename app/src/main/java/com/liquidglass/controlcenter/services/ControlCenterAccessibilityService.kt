package com.liquidglass.controlcenter.services

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Build
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import com.liquidglass.controlcenter.data.PrefsManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class ControlCenterAccessibilityService : AccessibilityService() {

    private var windowManager: WindowManager? = null
    private var leftTriggerView: View? = null
    private var rightTriggerView: View? = null
    private val serviceScope = CoroutineScope(Dispatchers.Main.immediate + SupervisorJob())

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        isRunning = true
        PrefsManager.init(this)
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager

        serviceScope.launch {
            PrefsManager.settings
                .map { Triple(it.edgeTriggerEnabled, it.triggerHeightDp, it.splitRatio) }
                .distinctUntilChanged()
                .collectLatest { (enabled, heightDp, splitRatio) ->
                    removeTriggers()
                    if (enabled) {
                        addTriggers(heightDp, splitRatio)
                    }
                }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Edge swipe triggers handle opening without window content retrieval.
    }

    override fun onInterrupt() {
        removeTriggers()
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
        removeTriggers()
        OverlayWindowController.dismiss()
        isRunning = false
        if (instance === this) {
            instance = null
        }
    }

    private fun addTriggers(heightDp: Int, splitRatio: Float) {
        val wm = windowManager ?: return
        val metrics = DisplayMetrics()
        @Suppress("DEPRECATION")
        wm.defaultDisplay.getRealMetrics(metrics)
        val screenWidth = metrics.widthPixels
        val triggerHeightPx = (heightDp * metrics.density).toInt().coerceAtLeast(48)
        val leftWidth = (screenWidth * splitRatio.coerceIn(0.25f, 0.75f)).toInt()
        val rightWidth = (screenWidth - leftWidth).coerceAtLeast(100)

        leftTriggerView = createTriggerView(OverlayMode.NOTIFICATIONS).also { view ->
            val params = createTriggerParams(leftWidth, triggerHeightPx, Gravity.TOP or Gravity.START)
            try {
                wm.addView(view, params)
            } catch (_: Exception) {
            }
        }

        rightTriggerView = createTriggerView(OverlayMode.CONTROL_CENTER).also { view ->
            val params = createTriggerParams(rightWidth, triggerHeightPx, Gravity.TOP or Gravity.END)
            try {
                wm.addView(view, params)
            } catch (_: Exception) {
            }
        }
    }

    private fun createTriggerParams(width: Int, height: Int, gravityValue: Int): WindowManager.LayoutParams {
        return WindowManager.LayoutParams(
            width,
            height,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = gravityValue
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun createTriggerView(mode: OverlayMode): View {
        val touchSlop = ViewConfiguration.get(this).scaledTouchSlop
        return View(this).apply {
            setBackgroundColor(Color.TRANSPARENT)
            var downY = 0f
            var triggered = false
            setOnTouchListener { _, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        downY = event.rawY
                        triggered = false
                        false
                    }
                    MotionEvent.ACTION_MOVE -> {
                        if (!triggered && (event.rawY - downY) > touchSlop * 2f) {
                            triggered = true
                            OverlayWindowController.show(
                                context = this@ControlCenterAccessibilityService,
                                mode = mode,
                                useAccessibilityOverlay = true
                            )
                        }
                        triggered
                    }
                    else -> false
                }
            }
        }
    }

    private fun removeTriggers() {
        val wm = windowManager ?: return
        leftTriggerView?.let {
            try {
                wm.removeViewImmediate(it)
            } catch (_: Exception) {
            }
        }
        rightTriggerView?.let {
            try {
                wm.removeViewImmediate(it)
            } catch (_: Exception) {
            }
        }
        leftTriggerView = null
        rightTriggerView = null
    }

    companion object {
        @Volatile
        var isRunning: Boolean = false
            private set

        @Volatile
        private var instance: ControlCenterAccessibilityService? = null

        fun takeScreenshot() {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                instance?.performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT)
            }
        }

        fun lockScreen() {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                instance?.performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)
            }
        }

        fun openPowerDialog() {
            instance?.performGlobalAction(GLOBAL_ACTION_POWER_DIALOG)
        }
    }
}
