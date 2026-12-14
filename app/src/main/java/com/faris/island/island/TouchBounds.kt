package com.faris.island.island

/**
 * Pengecekan titik di dalam persegi, dipisah dari Android dan Compose supaya bisa diuji di JVM.
 */
object TouchBounds {
    /**
     * [dx] dan [dy] memindahkan titik dari koordinat jendela sentuh ke koordinat jendela gambar.
     * Tepi persegi termasuk di dalam.
     */
    fun pointInRect(
        x: Float, y: Float,
        left: Float, top: Float, right: Float, bottom: Float,
        dx: Float, dy: Float,
    ): Boolean {
        val px = x + dx
        val py = y + dy
        return px >= left && px <= right && py >= top && py <= bottom
    }
}
