package com.faris.island.ai

/**
 * Numbered, tappable elements of the latest observed screen. The model picks one by index or by
 * coordinates, so icon-only controls (magnifier, send arrow, keyboard action key) are reachable
 * even though they carry no visible text. Pure logic, no Android types, so it is unit tested.
 */
object ScreenElements {
    const val MAX_ELEMENTS = 150

    /**
     * Keeps at most [max] elements. Focused and editable fields always stay: they are where typing and
     * Enter go, and on a chat screen they sit at the bottom, which a plain top-first cut would drop.
     * The rest keep reading order. The result is sorted top to bottom again.
     */
    fun select(elements: List<Element>, max: Int = MAX_ELEMENTS): List<Element> {
        val ordered = elements.sortedWith(compareBy({ it.top }, { it.left }))
        if (ordered.size <= max) return ordered
        val must = ordered.filter { it.editable || it.focused }.take(max)
        val mustSet = must.toSet()
        val rest = ordered.filter { it !in mustSet }.take(max - must.size)
        return (must + rest).sortedWith(compareBy({ it.top }, { it.left }))
    }

    data class Element(
        val index: Int,
        val label: String,
        val editable: Boolean,
        val focused: Boolean,
        val left: Int,
        val top: Int,
        val right: Int,
        val bottom: Int
    ) {
        val centerX: Int get() = (left + right) / 2
        val centerY: Int get() = (top + bottom) / 2
        val area: Long get() = (right - left).toLong() * (bottom - top).toLong()
    }

    fun format(elements: List<Element>): String = elements.joinToString("\n") { e ->
        val kind = when {
            e.editable && e.focused -> "kolom teks, sedang fokus"
            e.editable -> "kolom teks"
            else -> "bisa diketuk"
        }
        "[${e.index}] ${e.label.take(60)} ($kind, tengah ${e.centerX},${e.centerY})"
    }

    fun byIndex(elements: List<Element>, index: Int): Element? = elements.firstOrNull { it.index == index }

    /** Smallest element containing the point, so a tap's label can be checked against ClickGuard. */
    fun labelAt(elements: List<Element>, x: Int, y: Int): String? = elements
        .filter { x in it.left..it.right && y in it.top..it.bottom }
        .minByOrNull { it.area }
        ?.label
}
