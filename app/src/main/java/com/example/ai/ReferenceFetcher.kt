package com.example.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/** Mengambil ringkasan teks sebuah halaman web untuk dijadikan referensi bagi AI. */
object ReferenceFetcher {

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    suspend fun fetchSummary(rawUrl: String, maxChars: Int = 6000): String = withContext(Dispatchers.IO) {
        val url = rawUrl.trim().let {
            if (it.startsWith("http://", true) || it.startsWith("https://", true)) it else "https://$it"
        }
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/126.0 Mobile Safari/537.36")
            .build()
        val html = client.newCall(req).execute().use { r ->
            if (!r.isSuccessful) throw AiException("Gagal mengambil URL referensi (HTTP ${r.code}).")
            val src = r.body?.source() ?: throw AiException("URL referensi kosong.")
            src.request(1_500_000L)
            src.buffer.readUtf8(minOf(src.buffer.size, 1_500_000L))
        }
        summarizeHtml(url, html, maxChars)
    }

    internal fun summarizeHtml(url: String, html: String, maxChars: Int): String {
        val opts = setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
        val title = Regex("<title[^>]*>(.*?)</title>", opts).find(html)?.groupValues?.get(1)?.trim().orEmpty()
        val desc = Regex("""<meta[^>]+name=["']description["'][^>]+content=["']([^"']*)["']""", RegexOption.IGNORE_CASE)
            .find(html)?.groupValues?.get(1)?.trim().orEmpty()
        val headings = Regex("<h[1-3][^>]*>(.*?)</h[1-3]>", opts).findAll(html)
            .map { stripTags(it.groupValues[1]) }.filter { it.isNotBlank() }.take(25).toList()
        val colors = Regex("#[0-9a-fA-F]{6}\\b").findAll(html).map { it.value.lowercase() }
            .groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.take(6).map { it.key }
        val body = stripTags(
            html.replace(Regex("<(script|style|svg|noscript)[^>]*>.*?</\\1>", opts), " ")
        )
        return buildString {
            appendLine("URL: $url")
            if (title.isNotBlank()) appendLine("Judul: $title")
            if (desc.isNotBlank()) appendLine("Deskripsi: $desc")
            if (headings.isNotEmpty()) appendLine("Heading: " + headings.joinToString(" | "))
            if (colors.isNotEmpty()) appendLine("Warna dominan: " + colors.joinToString(", "))
            appendLine("Teks halaman: " + body.take(maxChars))
        }.take(maxChars + 1200)
    }

    private fun stripTags(s: String): String =
        s.replace(Regex("<[^>]+>"), " ")
            .replace("&nbsp;", " ").replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">")
            .replace("&quot;", "\"").replace("&#39;", "'")
            .replace(Regex("\\s+"), " ").trim()
}
