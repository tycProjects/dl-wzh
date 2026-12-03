package com.example.ronaldobongo

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.view.KeyEvent

/**
 * Lets other apps (e.g. Key Mapper "Send intent" action) tell Ronaldo to type or click,
 * even when they swallow the real key before Android's accessibility layer sees it.
 *   action com.example.ronaldobongo.KEY   extra "key" = "W" / "SPACE" / ...   (or int extra "keyCode")
 *   action com.example.ronaldobongo.CLICK
 */
class KeyBroadcastReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_CLICK -> FloatingCatService.clicked()
            ACTION_KEY -> {
                var code = intent.getIntExtra("keyCode", KeyEvent.KEYCODE_UNKNOWN)
                if (code == KeyEvent.KEYCODE_UNKNOWN) {
                    val name = intent.getStringExtra("key")?.trim().orEmpty()
                    if (name.isNotEmpty()) {
                        code = KeyEvent.keyCodeFromString(name)
                        if (code == KeyEvent.KEYCODE_UNKNOWN) code = KeyEvent.keyCodeFromString("KEYCODE_" + name.uppercase())
                    }
                }
                FloatingCatService.keyPressedFromBroadcast(code)
            }
        }
    }

    companion object {
        const val ACTION_KEY = "com.example.ronaldobongo.KEY"
        const val ACTION_CLICK = "com.example.ronaldobongo.CLICK"
    }
}
