package com.tradepilot.ai

import android.os.Handler
import android.os.Looper
import java.util.concurrent.CopyOnWriteArrayList

/** Tiny change bus: anything that mutates prices, trades or bot state calls fire(); visible screens re-render. */
object Bus {
    private val listeners = CopyOnWriteArrayList<() -> Unit>()
    private val main = Handler(Looper.getMainLooper())

    fun add(f: () -> Unit) { listeners.add(f) }
    fun remove(f: () -> Unit) { listeners.remove(f) }
    fun fire() { main.post { for (l in listeners) l() } }
}
