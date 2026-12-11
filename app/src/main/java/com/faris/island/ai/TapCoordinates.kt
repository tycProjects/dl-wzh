package com.faris.island.ai

/**
 * Maps a tap requested in model coordinates to real screen pixels. Model coordinates are 0..1000 over the
 * full screen (0,0 top-left, 1000,1000 bottom-right), so the screenshot's own scaling never changes where a
 * tap lands. Results are clamped to the screen. Pure logic, unit tested.
 */
object TapCoordinates {
    const val NORM_MAX = 1000

    fun toScreen(x: Int, y: Int, normalized: Boolean, screenW: Int, screenH: Int): Pair<Int, Int> {
        if (screenW <= 0 || screenH <= 0) return x to y
        val sx = if (normalized) Math.round(x.toDouble() * screenW / NORM_MAX).toInt() else x
        val sy = if (normalized) Math.round(y.toDouble() * screenH / NORM_MAX).toInt() else y
        return sx.coerceIn(0, screenW - 1) to sy.coerceIn(0, screenH - 1)
    }
}
