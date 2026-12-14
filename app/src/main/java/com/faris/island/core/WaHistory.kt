package com.faris.island.core

/** Pure helpers for the WhatsApp banner thread view. No Android types, so they are unit tested. */
object WaHistory {
    /** Earlier messages kept per banner. Small on purpose: every queued banner holds its own copy. */
    const val MAX_PREVIOUS = 6
    const val MAX_LINE_CHARS = 300

    data class Raw(val sender: String?, val text: String, val time: Long)

    data class Result(
        /** Sender of the newest message (the real profile name in a group), or null when unknown. */
        val latestSender: String?,
        val previous: List<WaLine>
    )

    /** [raw] is the notification's message list, oldest first. A blank sender means the user's own message. */
    fun build(raw: List<Raw>): Result {
        val usable = raw.filter { it.text.isNotBlank() }
        if (usable.isEmpty()) return Result(null, emptyList())
        val latest = usable.last()
        val previous = usable.dropLast(1).takeLast(MAX_PREVIOUS).map {
            val name = it.sender?.trim().orEmpty()
            WaLine(
                sender = name,
                text = it.text.trim().take(MAX_LINE_CHARS),
                time = it.time,
                fromMe = name.isEmpty()
            )
        }
        return Result(latest.sender?.trim()?.takeIf { it.isNotEmpty() }, previous)
    }

    /** Same name, same colour, so each person in a group is recognisable at a glance. 0..359. */
    fun senderHue(name: String): Float = ((name.trim().lowercase().hashCode() and 0x7fffffff) % 360).toFloat()
}
