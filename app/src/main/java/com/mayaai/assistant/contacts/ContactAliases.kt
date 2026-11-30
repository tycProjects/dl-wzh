package com.mayaai.assistant.contacts

/**
 * Spoken relationship names often differ from how they are saved ("Mummy" vs "Mom").
 * [variants] returns the spoken name first, then plausible saved names, in search order.
 */
object ContactAliases {
    private val GROUPS: List<List<String>> = listOf(
        listOf("mummy", "mom", "mother", "maa", "ma", "amma", "ammi", "mama"),
        listOf("papa", "dad", "father", "baba", "abbu", "pita"),
        listOf("bhai", "bhaiya", "brother"),
        listOf("didi", "behen", "bahan", "sister", "apu"),
        listOf("dada", "grandpa", "dadu"),
        listOf("dadi", "grandma"),
    )

    fun variants(spoken: String): List<String> {
        val q = spoken.trim()
        if (q.isEmpty()) return emptyList()
        val group = GROUPS.firstOrNull { g -> g.any { it.equals(q, ignoreCase = true) } }
        return if (group == null) listOf(q) else (listOf(q) + group.filterNot { it.equals(q, ignoreCase = true) })
    }
}
