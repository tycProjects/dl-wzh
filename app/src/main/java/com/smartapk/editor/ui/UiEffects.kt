package com.smartapk.editor.ui

import android.view.View

fun View.attachBounceClick(action: () -> Unit) {
    setOnClickListener { v ->
        v.animate().scaleX(0.94f).scaleY(0.94f).setDuration(70).withEndAction {
            v.animate().scaleX(1f).scaleY(1f).setDuration(90).start()
            action()
        }.start()
    }
}
