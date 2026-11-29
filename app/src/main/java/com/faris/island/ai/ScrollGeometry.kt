package com.faris.island.ai

/** Pure geometry for scroll gestures, kept free of Android types so it can be unit tested. */
object ScrollGeometry {

    /** Pause between two scroll gestures so the feed can settle before the next one. */
    const val GAP_MS = 600L

    /**
     * Vertical start and end (in pixels) of a full-width swipe at the screen centre.
     * "Scroll down" means the content moves up, so the finger travels from the lower part
     * of the screen towards the top. Returned as (fromY, toY).
     */
    fun swipeY(heightPx: Int, down: Boolean): Pair<Int, Int> {
        val high = heightPx * 72 / 100
        val low = heightPx * 28 / 100
        return if (down) high to low else low to high
    }

    /**
     * Start and end points (x1, y1, x2, y2) of a swipe in a named direction, matching the
     * Accessibility fallback: LEFT/RIGHT run across the middle row, UP/other run down the centre column.
     */
    fun swipeFor(direction: String, widthPx: Int, heightPx: Int): IntArray {
        val midY = heightPx / 2
        val cx = widthPx / 2
        return when (direction.uppercase()) {
            "LEFT" -> intArrayOf(widthPx * 78 / 100, midY, widthPx * 22 / 100, midY)
            "RIGHT" -> intArrayOf(widthPx * 22 / 100, midY, widthPx * 78 / 100, midY)
            "UP" -> intArrayOf(cx, heightPx * 72 / 100, cx, heightPx * 28 / 100)
            else -> intArrayOf(cx, heightPx * 28 / 100, cx, heightPx * 72 / 100)
        }
    }
}
