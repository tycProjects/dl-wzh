package com.kiwii.browser.data.model

import kotlinx.serialization.Serializable

@Serializable
data class SearchEngine(
    val id: String,
    val name: String,
    val searchUrlTemplate: String,
    val bangShortcut: String,
    val description: String,
    val isCustom: Boolean = false
) {
    fun buildUrl(query: String): String {
        val encoded = java.net.URLEncoder.encode(query.trim(), "UTF-8")
        return searchUrlTemplate.replace("{query}", encoded)
    }

    companion object {
        val defaults = listOf(
            SearchEngine("google", "Google", "https://www.google.com/search?q={query}", "!g", "Fast, comprehensive web search"),
            SearchEngine("duckduckgo", "DuckDuckGo", "https://duckduckgo.com/?q={query}", "!ddg", "Privacy-first search without tracking"),
            SearchEngine("brave", "Brave Search", "https://search.brave.com/search?q={query}", "!br", "Independent index with AI summaries"),
            SearchEngine("startpage", "Startpage", "https://www.startpage.com/sp/search?query={query}", "!sp", "Google results with total privacy"),
            SearchEngine("kagi", "Kagi", "https://kagi.com/search?q={query}", "!k", "Ad-free, customizable premium search"),
            SearchEngine("ecosia", "Ecosia", "https://www.ecosia.org/search?q={query}", "!eco", "Search engine that plants trees"),
            SearchEngine("qwant", "Qwant", "https://www.qwant.com/?q={query}", "!qw", "European privacy-focused search"),
            SearchEngine("perplexity", "Perplexity", "https://www.perplexity.ai/search?q={query}", "!pplx", "AI-powered answer engine"),
            SearchEngine("bing", "Microsoft Bing", "https://www.bing.com/search?q={query}", "!b", "Microsoft web & visual search"),
            SearchEngine("wikipedia", "Wikipedia", "https://en.wikipedia.org/wiki/Special:Search?search={query}", "!w", "Direct encyclopedia lookup"),
            SearchEngine("youtube", "YouTube", "https://www.youtube.com/results?search_query={query}", "!yt", "Search videos & channels"),
            SearchEngine("github", "GitHub", "https://github.com/search?q={query}", "!gh", "Search repositories & code")
        )
    }
}
