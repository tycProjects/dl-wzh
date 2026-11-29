package com.emoncamera.app

import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge

/** Jembatan tombol volume -> rana. */
object ShutterKeys {
    var handler: (() -> Boolean)? = null
}

class MainActivity : ComponentActivity() {
    private var lastConsumed = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { CameraApp() }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if ((keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN)) {
            val h = ShutterKeys.handler
            if (h != null) {
                if (event.repeatCount == 0) lastConsumed = h()
                if (lastConsumed) return true
            }
        }
        return super.onKeyDown(keyCode, event)
    }
}
