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
    private val handler = Handler(Looper.getMainLooper())
    private var activePackage: String? = null
    private val held = mutableSetOf<Int>()

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            activePackage = event.packageName?.toString()
        }
    }
    override fun onInterrupt() {}

    override fun onKeyEvent(event: KeyEvent): Boolean {
        // Jangan membatasi SOURCE_GAMEPAD: keyboard USB/Bluetooth, tombol media,
        // tombol volume (jika diteruskan Android), dan perangkat fisik lain juga valid.
        val mapping = MappingStore.forPackage(this, activePackage).firstOrNull { it.keyCode == event.keyCode } ?: return false
        if (event.action == KeyEvent.ACTION_DOWN) {
            if (event.repeatCount == 0) execute(mapping)
            held.add(event.keyCode)
            return true
        }
        if (event.action == KeyEvent.ACTION_UP) {
            held.remove(event.keyCode)
            return true
        }
        return false
    }

    private fun execute(m: Mapping) {
        when (m.action) {
            "TAP" -> gesture(m.x, m.y, m.x, m.y, 60)
            "DOUBLE_TAP" -> { gesture(m.x, m.y, m.x, m.y, 55); handler.postDelayed({ gesture(m.x, m.y, m.x, m.y, 55) }, 130) }
            "LONG_PRESS" -> gesture(m.x, m.y, m.x, m.y, m.duration.coerceIn(300, 2000))
            "SWIPE_UP" -> gesture(m.x, m.y, m.x, (m.y - .25f).coerceAtLeast(.02f), m.duration)
            "SWIPE_DOWN" -> gesture(m.x, m.y, m.x, (m.y + .25f).coerceAtMost(.98f), m.duration)
            "SWIPE_LEFT" -> gesture(m.x, m.y, (m.x - .25f).coerceAtLeast(.02f), m.y, m.duration)
            "SWIPE_RIGHT" -> gesture(m.x, m.y, (m.x + .25f).coerceAtMost(.98f), m.y, m.duration)
            "SCROLL_UP" -> gesture(.5f, .65f, .5f, .30f, 220)
            "SCROLL_DOWN" -> gesture(.5f, .30f, .5f, .65f, 220)
            "BACK" -> globalAction(GLOBAL_ACTION_BACK)
            "HOME" -> globalAction(GLOBAL_ACTION_HOME)
            "RECENTS" -> globalAction(GLOBAL_ACTION_RECENTS)
            "NOTIFICATIONS" -> globalAction(GLOBAL_ACTION_NOTIFICATIONS)
            "QUICK_SETTINGS" -> globalAction(GLOBAL_ACTION_QUICK_SETTINGS)
            "POWER_MENU" -> globalAction(GLOBAL_ACTION_POWER_DIALOG)
            "SCREENSHOT" -> if (Build.VERSION.SDK_INT >= 28) globalAction(GLOBAL_ACTION_TAKE_SCREENSHOT)
            "LOCK_SCREEN" -> if (Build.VERSION.SDK_INT >= 28) globalAction(GLOBAL_ACTION_LOCK_SCREEN)
            "SPLIT_SCREEN" -> if (Build.VERSION.SDK_INT >= 24) globalAction(GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN)
            "VOLUME_UP" -> volume(AudioManager.ADJUST_RAISE)
            "VOLUME_DOWN" -> volume(AudioManager.ADJUST_LOWER)
            "VOLUME_MUTE" -> volume(AudioManager.ADJUST_TOGGLE_MUTE)
            "MEDIA_PLAY_PAUSE" -> media(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
            "MEDIA_NEXT" -> media(KeyEvent.KEYCODE_MEDIA_NEXT)
            "MEDIA_PREVIOUS" -> media(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
            "OPEN_SETTINGS" -> launch(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            "OPEN_APP" -> activePackage?.let { launch(packageManager.getLaunchIntentForPackage(it)?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
    }
    private fun globalAction(action: Int) { performGlobalAction(action) }
    private fun volume(direction: Int) { (getSystemService(AUDIO_SERVICE) as AudioManager).adjustVolume(direction, AudioManager.FLAG_SHOW_UI) }
    private fun media(code: Int) {
        val down = KeyEvent(KeyEvent.ACTION_DOWN, code); val up = KeyEvent(KeyEvent.ACTION_UP, code)
        (getSystemService(AUDIO_SERVICE) as AudioManager).dispatchMediaKeyEvent(down)
        (getSystemService(AUDIO_SERVICE) as AudioManager).dispatchMediaKeyEvent(up)
    }
    private fun launch(intent: Intent?) { if (intent != null) try { startActivity(intent) } catch (_: Exception) {} }
    private fun gesture(x: Float, y: Float, x2: Float, y2: Float, duration: Long) {
        val dm = resources.displayMetrics
        val path = Path().apply { moveTo(x.coerceIn(0f, 1f) * dm.widthPixels, y.coerceIn(0f, 1f) * dm.heightPixels); lineTo(x2.coerceIn(0f, 1f) * dm.widthPixels, y2.coerceIn(0f, 1f) * dm.heightPixels) }
        val stroke = GestureDescription.StrokeDescription(path, 0, duration.coerceIn(40, 2500))
        dispatchGesture(GestureDescription.Builder().addStroke(stroke).build(), null, null)
    }
}
