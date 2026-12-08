package com.kiwii.browser.browser

import android.net.Uri
import android.util.Patterns
import com.kiwii.browser.data.SearchEngine
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

const val NEW_TAB_URL = "kiwii://newtab"

object UrlUtils {

    fun isNewTab(url: String?) = url.isNullOrBlank() || url == NEW_TAB_URL || url == "about:blank"

    /** Turns whatever the user typed into a URL: a site, "keyword query", or a search with [default]. */
    fun resolve(input: String, engines: List<SearchEngine>, default: SearchEngine, forced: SearchEngine? = null): String {
        val t = input.trim()
        if (t.isEmpty()) return NEW_TAB_URL
        if (t.startsWith("kiwii://")) return t
        if (forced == null) {
            // "yt cats" -> YouTube search for "cats"
            val first = t.substringBefore(' ')
            if (t.contains(' ')) {
                engines.firstOrNull { it.enabled && it.keyword.equals(first, ignoreCase = true) }?.let {
                    return searchUrl(it, t.substringAfter(' ').trim())
                }
            }
            if (looksLikeUrl(t)) return normalize(t)
        } else if (looksLikeUrl(t) && !t.contains(' ')) {
            return normalize(t)
        }
        return searchUrl(forced ?: default, t)
    }

    fun searchUrl(engine: SearchEngine, query: String): String = engine.url.replace("{q}", Uri.encode(query))

    fun looksLikeUrl(t: String): Boolean {
        if (t.contains(' ')) return false
        if (t.startsWith("http://") || t.startsWith("https://") || t.startsWith("file://") || t.startsWith("about:")) return true
        if (t.startsWith("localhost")) return true
        return Patterns.WEB_URL.matcher(t).matches() && (t.contains('.') || t.contains(':'))
    }

    fun normalize(t: String): String =
        if (t.startsWith("http://") || t.startsWith("https://") || t.startsWith("file://") || t.startsWith("about:")) t
        else "https://$t"

    fun host(url: String): String = runCatching { Uri.parse(url).host.orEmpty().removePrefix("www.") }.getOrDefault("")

    /** What the address bar shows. */
    fun display(url: String, mode: String): String {
        if (isNewTab(url)) return ""
        return when (mode) {
            "full" -> url
            "hostPath" -> runCatching {
                val u = Uri.parse(url)
                (u.host.orEmpty().removePrefix("www.") + (u.encodedPath ?: "")).trimEnd('/')
            }.getOrDefault(url)
            else -> host(url).ifEmpty { url }
        }
    }

    /** Fetches OpenSearch-format suggestions (["query",["a","b"]]); returns [] on any failure. */
    fun fetchSuggestions(engine: SearchEngine, query: String): List<String> {
        val template = engine.suggestUrl ?: return emptyList()
        return runCatching {
            val conn = (URL(template.replace("{q}", Uri.encode(query))).openConnection() as HttpURLConnection).apply {
                connectTimeout = 2500
                readTimeout = 2500
                setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) KiWii")
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()
            val arr = JSONArray(body)
            val list = arr.optJSONArray(1) ?: return emptyList()
            (0 until list.length()).mapNotNull { i ->
                when (val v = list.opt(i)) {
                    is String -> v
                    is JSONObject -> v.optString("phrase").ifBlank { null }
                    else -> null
                }
            }.take(8)
        }.getOrDefault(emptyList())
    }
}
