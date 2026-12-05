package com.nexplay.launcher

import android.content.Intent
import android.content.pm.ActivityInfo
import android.os.Bundle
import android.os.SystemClock
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.lifecycleScope
import com.nexplay.launcher.ui.NexApp
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val vm: MainVM by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { NexApp(vm) }
        lifecycleScope.launch {
            vm.prefs.filterNotNull().collect {
                requestedOrientation = if (it.lockLandscape)
                    ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE else ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
    }

    private var lastNav = 0L
    private var lastDir = 0

    /** El stick analógico se traduce a cruceta (con repetición limitada) para navegar como en una consola. */
    override fun onGenericMotionEvent(e: MotionEvent): Boolean {
        if ((e.source and InputDevice.SOURCE_JOYSTICK) != 0 && e.action == MotionEvent.ACTION_MOVE) {
            val x = e.getAxisValue(MotionEvent.AXIS_X)
            val y = e.getAxisValue(MotionEvent.AXIS_Y)
            val code = when {
                x > 0.6f -> KeyEvent.KEYCODE_DPAD_RIGHT
                x < -0.6f -> KeyEvent.KEYCODE_DPAD_LEFT
                y > 0.6f -> KeyEvent.KEYCODE_DPAD_DOWN
                y < -0.6f -> KeyEvent.KEYCODE_DPAD_UP
                else -> 0
            }
            if (code == 0) lastDir = 0
            else {
                val now = SystemClock.uptimeMillis()
                if (code != lastDir || now - lastNav > 170) {
                    lastDir = code; lastNav = now
                    dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
                    dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
                }
                return true
            }
        }
        return super.onGenericMotionEvent(e)
    }

    // Al pulsar Home estando abierto, volver a la pantalla principal
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == Intent.ACTION_MAIN) vm.screen = Screen.Home
    }
}
