package com.mayaai.assistant.utils

object TextCleaner {
    private val markdownChars = Regex("[*_`#>~]+")
    private val links = Regex("\\[([^\\]]+)]\\([^)]*\\)")
    private val spaces = Regex("\\s+")

    /** Strips Markdown so TTS doesn't read symbols aloud, and caps length for the TTS API. */
    fun forSpeech(text: String, maxChars: Int = 2500): String {
        val noLinks = links.replace(text, "\$1")
        val plain = markdownChars.replace(noLinks, " ")
        val collapsed = spaces.replace(plain, " ").trim()
        return if (collapsed.length <= maxChars) collapsed else collapsed.take(maxChars)
    }
}
