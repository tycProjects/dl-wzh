package com.irham.gamepadmapper

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Intent
import android.graphics.Path
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent

class GamepadAccessibilityService : AccessibilityService() {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var activePackage: String? = null

    // Keep consuming key-up events even if the user edits a mapping while the key is held.
    private val consumedKeys = mutableSetOf<Pair<Int, Int>>()

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        when (event.eventType) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED,
            AccessibilityEvent.TYPE_WINDOWS_CHANGED -> {
                event.packageName?.toString()?.takeIf { it.isNotBlank() }?.let {
                    activePackage = it
                }
            }
        }
    }

    override fun onInterrupt() {
        mainHandler.removeCallbacksAndMessages(null)
        consumedKeys.clear()
    }

    override fun onDestroy() {
        mainHandler.removeCallbacksAndMessages(null)
        consumedKeys.clear()
        super.onDestroy()
    }

    override fun onKeyEvent(event: KeyEvent): Boolean {
        val keyIdentity = event.deviceId to event.keyCode

        return when (event.action) {
            KeyEvent.ACTION_DOWN -> {
                if (keyIdentity in consumedKeys) {
                    true // Ignore key-repeat events after the first down event.
                } else {
                    val mapping = MappingStore.forPackage(this, activePackage)
                        .firstOrNull { it.keyCode == event.keyCode }
                        ?: return false

                    consumedKeys.add(keyIdentity)
                    if (event.repeatCount == 0 && !event.isCanceled) execute(mapping)
                    true
                }
            }

            KeyEvent.ACTION_UP -> consumedKeys.remove(keyIdentity)
            else -> false
        }
    }

    private fun execute(rawMapping: Mapping) {
        val mapping = rawMapping.normalized()
        when (mapping.action) {
            "TAP" -> tap(mapping.x, mapping.y, 60L)
            "DOUBLE_TAP" -> {
                tap(mapping.x, mapping.y, 55L)
                mainHandler.postDelayed({ tap(mapping.x, mapping.y, 55L) }, 150L)
            }
            "LONG_PRESS" -> tap(mapping.x, mapping.y, mapping.duration.coerceIn(300L, 2500L))
            "SWIPE_UP", "SWIPE_DOWN", "SWIPE_LEFT", "SWIPE_RIGHT" -> {
                val end = swipeEnd(mapping)
                gesture(mapping.x, mapping.y, end.first, end.second, mapping.duration)
            }
            "SCROLL_UP" -> gesture(0.5f, 0.68f, 0.5f, 0.30f, 220L)
            "SCROLL_DOWN" -> gesture(0.5f, 0.30f, 0.5f, 0.68f, 220L)
            "BACK" -> performGlobalAction(GLOBAL_ACTION_BACK)
            "HOME" -> performGlobalAction(GLOBAL_ACTION_HOME)
            "RECENTS" -> performGlobalAction(GLOBAL_ACTION_RECENTS)
            "NOTIFICATIONS" -> performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS)
            "QUICK_SETTINGS" -> performGlobalAction(GLOBAL_ACTION_QUICK_SETTINGS)
            "POWER_MENU" -> performGlobalAction(GLOBAL_ACTION_POWER_DIALOG)
            "SCREENSHOT" -> if (Build.VERSION.SDK_INT >= 28) performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT)
            "LOCK_SCREEN" -> if (Build.VERSION.SDK_INT >= 28) performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)
            "SPLIT_SCREEN" -> if (Build.VERSION.SDK_INT >= 24) performGlobalAction(GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN)
            "VOLUME_UP" -> adjustVolume(AudioManager.ADJUST_RAISE)
            "VOLUME_DOWN" -> adjustVolume(AudioManager.ADJUST_LOWER)
            "VOLUME_MUTE" -> adjustVolume(AudioManager.ADJUST_TOGGLE_MUTE)
            "MEDIA_PLAY_PAUSE" -> dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
            "MEDIA_NEXT" -> dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)
            "MEDIA_PREVIOUS" -> dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
            "OPEN_SETTINGS" -> launch(
                Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            "OPEN_APP" -> activePackage?.let { packageName ->
                val launchIntent = packageManager.getLaunchIntentForPackage(packageName)
                    ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
                launch(launchIntent)
            }
        }
    }

    /** Older saved profiles used only X/Y; retain directional swipe behavior for those records. */
    private fun swipeEnd(mapping: Mapping): Pair<Float, Float> {
        if (mapping.x2 != mapping.x || mapping.y2 != mapping.y) {
            return mapping.x2 to mapping.y2
        }
        val offset = 0.25f
        return when (mapping.action) {
            "SWIPE_UP" -> mapping.x to (mapping.y - offset).coerceAtLeast(0.02f)
            "SWIPE_DOWN" -> mapping.x to (mapping.y + offset).coerceAtMost(0.98f)
            "SWIPE_LEFT" -> (mapping.x - offset).coerceAtLeast(0.02f) to mapping.y
            else -> (mapping.x + offset).coerceAtMost(0.98f) to mapping.y
        }
    }

    private fun tap(x: Float, y: Float, duration: Long) {
        gesture(x, y, x, y, duration)
    }

    private fun gesture(x: Float, y: Float, x2: Float, y2: Float, duration: Long) {
        val metrics = resources.displayMetrics
        val maxX = (metrics.widthPixels - 1).coerceAtLeast(1).toFloat()
        val maxY = (metrics.heightPixels - 1).coerceAtLeast(1).toFloat()

        fun px(value: Float, max: Float): Float = (value.coerceIn(0f, 1f) * max).coerceIn(1f, max)

        val startX = px(x, maxX)
        val startY = px(y, maxY)
        val endX = px(x2, maxX)
        val endY = px(y2, maxY)
        val path = Path().apply {
            moveTo(startX, startY)
            lineTo(endX, endY)
        }

        try {
            val stroke = GestureDescription.StrokeDescription(
                path,
                0L,
                duration.coerceIn(40L, 2500L)
            )
            dispatchGesture(GestureDescription.Builder().addStroke(stroke).build(), null, null)
        } catch (_: IllegalArgumentException) {
            // Invalid display geometry should not crash the accessibility service.
        } catch (_: SecurityException) {
            // Android/OEM policy may reject a gesture even when the service is enabled.
        }
    }

    private fun adjustVolume(direction: Int) {
        try {
            val audio = getSystemService(AUDIO_SERVICE) as AudioManager
            audio.adjustVolume(direction, AudioManager.FLAG_SHOW_UI)
        } catch (_: Exception) {
            // Keep hardware input handling alive if an OEM audio service rejects the request.
        }
    }

    private fun dispatchMediaKey(keyCode: Int) {
        try {
            val audio = getSystemService(AUDIO_SERVICE) as AudioManager
            audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
            audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
        } catch (_: Exception) {
            // Media routing is owned by Android and may be unavailable on some devices.
        }
    }

    private fun launch(intent: Intent?) {
        if (intent == null) return
        try {
            startActivity(intent)
        } catch (_: Exception) {
            // Background activity restrictions vary by Android version and OEM.
        }
    }
}
