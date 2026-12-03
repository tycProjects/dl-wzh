package com.example.ronaldobongo

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.view.KeyEvent

/**
 * Lets other apps (e.g. Key Mapper "Send intent" action) tell Ronaldo about a key or click that
 * they consumed themselves and that the accessibility key filter therefore never sees.
 *
 *  PRESS: extra "key" = "W", "SPACE", "SHIFT_LEFT"... (or int extra "keycode"); no extra = generic keystroke
 *  CLICK: Ronaldo's mouse hand slams down
 */
class BongoReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_PRESS -> {
                val byCode = intent.getIntExtra("keycode", 0).takeIf { it > 0 }
                val byName = intent.getStringExtra("key")?.let { n ->
                    val name = n.trim().uppercase().replace(' ', '_')
                    val keyCodeName = if (name.startsWith("KEYCODE_")) name else "KEYCODE_$name"
                    KeyEvent.keyCodeFromString(keyCodeName).takeIf { it != KeyEvent.KEYCODE_UNKNOWN }
                }
                FloatingCatService.keyPressedFromBroadcast(byCode ?: byName ?: KeyEvent.KEYCODE_UNKNOWN)
            }
            ACTION_CLICK -> FloatingCatService.clicked()
        }
    }

    companion object {
        const val ACTION_PRESS = "com.example.ronaldobongo.PRESS"
        const val ACTION_CLICK = "com.example.ronaldobongo.CLICK"
    }
}
