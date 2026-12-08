package com.kiwii.browser.browser

import android.content.Context
import com.kiwii.browser.data.Extension
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/**
 * Turns [Extension]s into JavaScript that is injected into pages, and parses extensions
 * from Greasemonkey/Tampermonkey-style user scripts or KiWii JSON.
 *
 * Each extension becomes its own document-start script, so a broken extension can never
 * break another one (or the page).
 */
object ExtensionEngine {

    @Volatile private var wrapper: String? = null

    private fun wrapperSource(ctx: Context): String =
        wrapper ?: ctx.assets.open("ext_wrapper.js").bufferedReader().use { it.readText() }.also { wrapper = it }

    /** The script that runs automatically on matching pages. */
    fun pageScript(ctx: Context, e: Extension): String {
        val cfg = JSONObject().apply {
            put("id", e.id)
            put("name", e.name)
            put("version", e.version)
            put("matches", JSONArray(e.matches))
            put("excludes", JSONArray(e.excludes))
            put("runAt", e.runAt)
            put("css", e.css)
        }
        return wrapperSource(ctx)
            .replace("/*CFG*/null", cfg.toString())
            .replace("/*JS*/", e.js)
    }

    /** The script behind the extension's menu entry (a "browser action"). */
    fun actionScript(e: Extension): String {
        val id = JSONObject.quote(e.id)
        return "(function(){var kiwii={id:$id," +
            "toast:function(m){try{__KiWiiBridge.toast(String(m))}catch(x){}}," +
            "get:function(k){try{return __KiWiiBridge.get($id,String(k))}catch(x){return ''}}," +
            "set:function(k,v){try{__KiWiiBridge.set($id,String(k),String(v))}catch(x){}}};" +
            "try{(function(){\n${e.actionJs}\n})()}catch(err){console.warn('[KiWii action]',err)}})();"
    }

    /** All scripts for the enabled extensions, in order. */
    fun scripts(ctx: Context, list: List<Extension>): List<String> =
        list.filter { it.enabled && (it.js.isNotBlank() || it.css.isNotBlank()) }.map { pageScript(ctx, it) }

    // ------------------------------------------------------------------ importing

    /** Accepts a KiWii JSON extension, or a .user.js userscript. */
    fun parse(text: String, sourceUrl: String? = null): Extension? {
        val t = text.trim()
        if (t.isEmpty()) return null
        return if (t.startsWith("{")) parseJson(t, sourceUrl) else parseUserScript(t, sourceUrl)
    }

    private fun parseJson(text: String, sourceUrl: String?): Extension? = runCatching {
        val o = JSONObject(text)
        Extension(
            id = o.optString("id").ifBlank { newId(o.optString("name")) },
            name = o.optString("name", "Untitled"),
            description = o.optString("description"),
            version = o.optString("version", "1.0"),
            author = o.optString("author", "You"),
            matches = o.optJSONArray("matches").toList().ifEmpty { listOf("*://*/*") },
            excludes = o.optJSONArray("excludes").toList(),
            runAt = o.optString("runAt", "document-end"),
            js = o.optString("js"),
            css = o.optString("css"),
            actionJs = o.optString("actionJs"),
            actionLabel = o.optString("actionLabel"),
            sourceUrl = sourceUrl,
        )
    }.getOrNull()

    private fun parseUserScript(text: String, sourceUrl: String?): Extension {
        val start = text.indexOf("==UserScript==")
        val end = text.indexOf("==/UserScript==")
        val header = if (start >= 0 && end > start) text.substring(start, end) else ""
        val tags = mutableMapOf<String, MutableList<String>>()
        Regex("""//\s*@([\w:-]+)\s+(.+)""").findAll(header).forEach {
            tags.getOrPut(it.groupValues[1].lowercase(Locale.ROOT)) { mutableListOf() }.add(it.groupValues[2].trim())
        }
        val name = tags["name"]?.firstOrNull() ?: sourceUrl?.substringAfterLast('/')?.substringBefore('?') ?: "User script"
        val matches = ((tags["match"] ?: emptyList()) + (tags["include"] ?: emptyList()))
            .filterNot { it.startsWith("/") } // regex includes are not supported
            .ifEmpty { listOf("*://*/*") }
        val excludes = ((tags["exclude"] ?: emptyList()) + (tags["exclude-match"] ?: emptyList())).filterNot { it.startsWith("/") }
        val runAt = when (tags["run-at"]?.firstOrNull()) {
            "document-start" -> "document-start"
            "document-idle" -> "document-idle"
            else -> "document-end"
        }
        return Extension(
            id = newId(name),
            name = name,
            description = tags["description"]?.firstOrNull().orEmpty(),
            version = tags["version"]?.firstOrNull() ?: "1.0",
            author = tags["author"]?.firstOrNull() ?: "Unknown",
            matches = matches,
            excludes = excludes,
            runAt = runAt,
            js = text,
            sourceUrl = sourceUrl,
        )
    }

    fun toJson(e: Extension): String = JSONObject().apply {
        put("id", e.id); put("name", e.name); put("description", e.description)
        put("version", e.version); put("author", e.author)
        put("matches", JSONArray(e.matches)); put("excludes", JSONArray(e.excludes))
        put("runAt", e.runAt); put("js", e.js); put("css", e.css)
        put("actionJs", e.actionJs); put("actionLabel", e.actionLabel)
    }.toString(2)

    fun newId(name: String): String =
        name.lowercase(Locale.ROOT).filter { it.isLetterOrDigit() }.take(16) + "-" + java.lang.Long.toString(System.nanoTime(), 36).takeLast(5)

    private fun JSONArray?.toList(): List<String> =
        if (this == null) emptyList() else (0 until length()).map { getString(it) }
}
