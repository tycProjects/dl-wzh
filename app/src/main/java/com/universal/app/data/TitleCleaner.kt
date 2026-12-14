package com.universal.app.data

/** « Game_Name (USA) [!].iso » → « Game Name » ; les mentions de disque (Disc 1, CD2) sont conservées. */
object TitleCleaner {
    private val BRACKET_TAGS = Regex("""\s*\[[^\]]*\]""")
    private val PAREN_TAGS = Regex("""(?i)\s*\((?![^)]*(?:disc|disk|cd))[^)]*\)""")
    private val SPACES = Regex("""\s+""")

    fun clean(fileName: String): String {
        val base = if (fileName.contains('.')) fileName.substringBeforeLast('.') else fileName
        val spaced = base.replace('_', ' ')
        val cleaned = spaced.replace(BRACKET_TAGS, "").replace(PAREN_TAGS, "").replace(SPACES, " ").trim()
        return cleaned.ifEmpty { spaced.trim().ifEmpty { fileName } }
    }
}
