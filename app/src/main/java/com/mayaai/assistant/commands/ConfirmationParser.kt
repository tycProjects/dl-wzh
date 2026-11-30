package com.mayaai.assistant.commands

/** Interprets spoken yes/no answers for sensitive-action confirmations. "No" always wins over "yes". */
object ConfirmationParser {
    enum class Decision { YES, NO, UNKNOWN }

    private val PUNCT = Regex("[^\\p{L}\\p{M}\\p{N}\\s'-]")
    private val SPACES = Regex("\\s+")

    private val YES = setOf(
        "yes", "yeah", "yep", "yup", "sure", "ok", "okay", "confirm", "go",
        "haan", "han", "haa", "ha", "haanji", "ji", "jee", "theek", "thik", "sahi", "kar", "karo", "kardo",
        "हाँ", "हां", "हा", "जी", "ठीक", "करो", "कर",
        "হ্যাঁ", "হ্যা", "হাঁ", "ঠিক", "করো", "কর",
    )
    private val NO = setOf(
        "no", "nope", "nah", "cancel", "stop", "dont", "don't", "nahi", "nahin", "nai", "mat", "ruko",
        "रुको", "नहीं", "नही", "मत",
        "না", "নাহ", "নয়", "থামো", "বাদ",
    )

    fun parse(text: String): Decision {
        val tokens = tokens(text)
        return when {
            tokens.any { it in NO } -> Decision.NO
            tokens.any { it in YES } -> Decision.YES
            else -> Decision.UNKNOWN
        }
    }

    internal fun tokens(text: String): List<String> =
        text.lowercase().replace(PUNCT, " ").trim().split(SPACES).filter { it.isNotEmpty() }
}

/** Picks one of several candidates from a spoken answer ("pehla", "2", "second", or part of a name). */
object ChoiceParser {
    private val NUMBERS: Map<String, Int> = buildMap {
        fun add(n: Int, vararg words: String) = words.forEach { put(it, n) }
        add(1, "1", "one", "ek", "pehla", "pehle", "first", "१", "१", "১", "এক", "पहला", "प्रथम")
        add(2, "2", "two", "dusra", "doosra", "second", "दो", "दूसरा", "२", "২", "দুই", "দ্বিতীয়")
        add(3, "3", "three", "teen", "teesra", "third", "तीन", "तीसरा", "३", "৩", "তিন", "তৃতীয়")
        add(4, "4", "four", "chaar", "chautha", "fourth", "चार", "चौथा", "४", "৪", "চার")
        add(5, "5", "five", "paanch", "panchva", "fifth", "पांच", "पाँच", "५", "৫", "পাঁচ")
    }

    /** Returns a zero-based index into [labels], or null if the answer is unclear or ambiguous. */
    fun parse(text: String, labels: List<String>): Int? {
        val tokens = ConfirmationParser.tokens(text)
        for (t in tokens) {
            val n = NUMBERS[t] ?: continue
            if (n in 1..labels.size) return n - 1
        }
        val hits = labels.indices.filter { i ->
            val label = labels[i].lowercase()
            tokens.any { it.length > 2 && label.contains(it) }
        }
        return hits.singleOrNull()
    }
}
