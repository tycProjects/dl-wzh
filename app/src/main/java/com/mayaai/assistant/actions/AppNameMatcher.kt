package com.mayaai.assistant.actions

data class AppInfo(val label: String, val packageName: String)

/** Matches a spoken app name against installed launcher apps. Pure logic, unit tested. */
object AppNameMatcher {
    /** Hindi/Bangla spellings of common apps -> Latin name used by launcher labels. */
    private val SCRIPT_ALIASES = mapOf(
        "क्रोम" to "chrome", "ক্রোম" to "chrome",
        "यूट्यूब" to "youtube", "ইউটিউব" to "youtube",
        "व्हाट्सएप" to "whatsapp", "হোয়াটসঅ্যাপ" to "whatsapp",
        "जीमेल" to "gmail", "জিমেইল" to "gmail",
        "मैप्स" to "maps", "ম্যাপস" to "maps",
        "कैमरा" to "camera", "ক্যামেরা" to "camera",
        "गैलरी" to "gallery", "গ্যালারি" to "gallery",
        "कैलकुलेटर" to "calculator", "ক্যালকুলেটর" to "calculator",
        "फेसबुक" to "facebook", "ফেসবুক" to "facebook",
        "टेलीग्राम" to "telegram", "টেলিগ্রাম" to "telegram",
    )

    fun normalize(name: String): String {
        val lower = name.trim().lowercase()
        val aliased = SCRIPT_ALIASES[lower] ?: lower
        return aliased.filter { it.isLetterOrDigit() }
    }

    /** Best candidate: exact label > label starts with query > label contains query. */
    fun bestMatch(query: String, candidates: List<AppInfo>): AppInfo? {
        val q = normalize(query)
        if (q.length < 2) return null
        var best: AppInfo? = null
        var bestScore = 0
        for (c in candidates) {
            val l = normalize(c.label)
            val score = when {
                l == q -> 3
                l.startsWith(q) -> 2
                l.contains(q) -> 1
                else -> 0
            }
            // Prefer shorter labels on ties ("Chrome" over "Chrome Beta Dev").
            if (score > bestScore || (score == bestScore && score > 0 && best != null && l.length < normalize(best.label).length)) {
                best = c
                bestScore = score
            }
        }
        return best
    }
}
