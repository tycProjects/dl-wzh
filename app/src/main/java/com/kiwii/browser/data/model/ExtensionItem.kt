package com.kiwii.browser.data.model

import kotlinx.serialization.Serializable

@Serializable
enum class ExtensionRunAt { DOCUMENT_START, DOCUMENT_END }

@Serializable
data class ExtensionItem(
    val id: String,
    val name: String,
    val version: String,
    val author: String,
    val description: String,
    val enabled: Boolean,
    val matchPattern: String = "*://*/*",
    val jsPayload: String = "",
    val cssPayload: String = "",
    val runAt: ExtensionRunAt = ExtensionRunAt.DOCUMENT_END,
    val isBuiltIn: Boolean = false
) {
    fun matchesUrl(url: String): Boolean {
        if (matchPattern == "*://*/*" || matchPattern == "<all_urls>") return true
        val cleaned = matchPattern
            .replace(".", "\\.")
            .replace("*", ".*")
        return runCatching { Regex(cleaned, RegexOption.IGNORE_CASE).containsMatchIn(url) }
            .getOrDefault(false)
    }

    companion object {
        val builtInExtensions = listOf(
            ExtensionItem(
                id = "kiwii_adblock",
                name = "KiWii Shield (Ad & Tracker Blocker)",
                version = "2.4.0",
                author = "KiWii Team",
                description = "Blocks known ad networks, analytics trackers, and cosmetic ad containers.",
                enabled = true,
                cssPayload = "[class*='ad-banner'],[id*='google_ads'],.sponsored-post{display:none!important;}",
                runAt = ExtensionRunAt.DOCUMENT_END,
                isBuiltIn = true
            ),
            ExtensionItem(
                id = "kiwii_dark_reader",
                name = "Universal Dark Reader",
                version = "1.8.2",
                author = "KiWii Community",
                description = "Applies adaptive dark surfaces and readable contrast to bright websites.",
                enabled = false,
                cssPayload = "html{filter:invert(90%) hue-rotate(180deg)!important;background:#111!important;}img,video,picture{filter:invert(100%) hue-rotate(180deg)!important;}",
                runAt = ExtensionRunAt.DOCUMENT_END,
                isBuiltIn = true
            ),
            ExtensionItem(
                id = "kiwii_cookie_dismiss",
                name = "Cookie Banner Auto-Dismiss",
                version = "1.3.0",
                author = "KiWii Community",
                description = "Automatically hides intrusive GDPR/cookie consent overlays.",
                enabled = true,
                jsPayload = """
                    (function(){
                        const selectors = ['#onetrust-banner-sdk','.cc-window','[aria-label*="cookie" i]','.cookie-banner'];
                        selectors.forEach(s => document.querySelectorAll(s).forEach(el => el.style.display='none'));
                    })();
                """.trimIndent(),
                runAt = ExtensionRunAt.DOCUMENT_END,
                isBuiltIn = true
            ),
            ExtensionItem(
                id = "kiwii_reader_enhance",
                name = "Focus Reader Typography",
                version = "1.1.0",
                author = "KiWii Team",
                description = "Improves line height and max-width on article pages for effortless reading.",
                enabled = false,
                cssPayload = "article,main{line-height:1.75!important;letter-spacing:0.01em!important;}",
                runAt = ExtensionRunAt.DOCUMENT_END,
                isBuiltIn = true
            ),
            ExtensionItem(
                id = "kiwii_video_controls",
                name = "HTML5 Video Speed Booster",
                version = "1.0.5",
                author = "KiWii Community",
                description = "Enables double-tap speed boost & picture-in-picture hooks on HTML5 videos.",
                enabled = false,
                jsPayload = """
                    (function(){
                        document.querySelectorAll('video').forEach(v => { v.playbackRate = 1.0; v.setAttribute('playsinline','true'); });
                    })();
                """.trimIndent(),
                runAt = ExtensionRunAt.DOCUMENT_END,
                isBuiltIn = true
            )
        )
    }
}
