package com.masrify.app.data

import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

data class Track(
    val id: String, val title: String, val artist: String,
    val album: String = "", val durationSec: Int = 0, val thumb: String = ""
)
data class LyricLine(val text: String, val startMs: Long)
data class Shelf(val title: String, val tracks: List<Track>)

/**
 * Port Kotlin dari ts-npm-ytmusic-api 6.0.0 (zS1L3NT, GPL-3.0):
 * YTMusic.ts (initialize/constructRequest/retry/search/getUpNexts/getLyrics/getHomeSections),
 * parsers/Parser.ts + SongParser.ts + LyricsParser.ts + HomeSectionParser.ts,
 * utils/traverse.ts dan utils/filters.ts. Hanya bagian yang dipakai MASRIFY.
 */
object YtMusic {
    private const val ORIGIN = "https://music.youtube.com"
    private const val UA = "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130.0.0.0 Safari/537.36"
    private const val FE_MUSIC_HOME = "FEmusic_home"
    private const val SONGS_PARAMS = "Eg-KAQwIARAAGAAgACgAMABqChAEEAMQCRAFEAo%3D"
    private val TRANSIENT = setOf(429, 500, 502, 503, 504)

    // ---------- HTTP (cookie jar in-memory seperti CookieJar di TS) ----------
    private val jar = object : CookieJar {
        private val store = HashMap<String, MutableList<Cookie>>()
        @Synchronized override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
            val l = store.getOrPut(url.host) { mutableListOf() }
            cookies.forEach { c -> l.removeAll { it.name == c.name }; l.add(c) }
        }
        @Synchronized override fun loadForRequest(url: HttpUrl) = store[url.host]?.toList().orEmpty()
    }
    private val http = OkHttpClient.Builder().cookieJar(jar)
        .connectTimeout(15, TimeUnit.SECONDS).readTimeout(30, TimeUnit.SECONDS).build()

    // ---------- utils/traverse.ts ----------
    private fun deep(d: Any?, key: String, deadEnd: Boolean): List<Any?> {
        val res = ArrayList<Any?>()
        if (d is JSONObject && d.has(key)) { res.add(d.get(key)); if (deadEnd) return res }
        if (d is JSONArray) for (i in 0 until d.length()) res += deep(d.get(i), key, false)
        else if (d is JSONObject) { val it = d.keys(); while (it.hasNext()) res += deep(d.get(it.next()), key, false) }
        return res
    }
    private fun tl(data: Any?, vararg keys: String): List<Any?> {
        var cur: List<Any?> = listOf(data)
        keys.forEachIndexed { i, k -> cur = cur.flatMap { deep(it, k, i == keys.lastIndex) } }
        return cur.flatMap { if (it is JSONArray) List(it.length()) { n -> it.get(n) } else listOf(it) }
    }
    private fun tobj(data: Any?, vararg keys: String) = tl(data, *keys).filterIsInstance<JSONObject>()
    private fun ts(data: Any?, vararg keys: String) = tl(data, *keys).firstOrNull { it is String } as? String ?: ""

    // ---------- YTMusic.initialize ----------
    @Volatile private var config: Map<String, String>? = null
    private fun cfg(): Map<String, String> {
        config?.let { return it }
        synchronized(this) {
            config?.let { return it }
            val map = HashMap<String, String>()
            runCatching {
                val req = Request.Builder().url("$ORIGIN/").header("User-Agent", UA)
                    .header("Accept-Language", "en-US,en;q=0.5").build()
                val html = http.newCall(req).execute().use { it.body?.string().orEmpty() }
                Regex("ytcfg\\.set\\((.*?)\\);", RegexOption.DOT_MATCHES_ALL).findAll(html).forEach { m ->
                    runCatching { val o = JSONObject(m.groupValues[1]); o.keys().forEach { k -> map[k] = o.get(k).toString() } }
                }
            }
            val ok = listOf("INNERTUBE_API_KEY", "INNERTUBE_API_VERSION", "INNERTUBE_CLIENT_NAME", "INNERTUBE_CLIENT_VERSION").all { map[it] != null }
            if (!ok) { // cadangan bila halaman gagal dibaca (nilai dari ytmusicapi)
                val d = SimpleDateFormat("yyyyMMdd", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }.format(Date())
                map.putAll(mapOf("INNERTUBE_API_KEY" to "AIzaSyC9XL3ZjWddXya6X74dJoCTL-WEYFDNX30", "INNERTUBE_API_VERSION" to "v1",
                    "INNERTUBE_CLIENT_NAME" to "WEB_REMIX", "INNERTUBE_CLIENT_VERSION" to "1.$d.01.00", "INNERTUBE_CONTEXT_CLIENT_NAME" to "67"))
            } else config = map
            map["GL"] = "ID"; map["HL"] = "id"
            return map
        }
    }

    // ---------- YTMusic.constructRequest + retry ----------
    private fun request(endpoint: String, body: JSONObject = JSONObject(), query: Map<String, String> = emptyMap(),
                        client: Map<String, String> = emptyMap()): JSONObject {
        val c = cfg()
        val offsetMin = TimeZone.getDefault().getOffset(System.currentTimeMillis()) / 60000
        val clientJson = JSONObject().put("clientName", c["INNERTUBE_CLIENT_NAME"]).put("clientVersion", c["INNERTUBE_CLIENT_VERSION"])
            .put("experimentIds", JSONArray()).put("experimentsToken", "").put("gl", c["GL"]).put("hl", c["HL"])
            .put("locationInfo", JSONObject().put("locationPermissionAuthorizationStatus", "LOCATION_PERMISSION_AUTHORIZATION_STATUS_UNSUPPORTED"))
            .put("musicAppInfo", JSONObject().put("musicActivityMasterSwitch", "MUSIC_ACTIVITY_MASTER_SWITCH_INDETERMINATE")
                .put("musicLocationMasterSwitch", "MUSIC_LOCATION_MASTER_SWITCH_INDETERMINATE").put("pwaInstallabilityStatus", "PWA_INSTALLABILITY_STATUS_UNKNOWN"))
            .put("utcOffsetMinutes", offsetMin)
        client.forEach { (k, v) -> clientJson.put(k, v) }
        val flags = JSONArray().apply { listOf("force_music_enable_outertube_tastebuilder_browse", "force_music_enable_outertube_playlist_detail_browse",
            "force_music_enable_outertube_search_suggestions").forEach { put(JSONObject().put("key", it).put("value", "true")) } }
        val data = JSONObject().put("context", JSONObject().put("capabilities", JSONObject()).put("client", clientJson)
            .put("request", JSONObject().put("internalExperimentFlags", flags).put("sessionIndex", JSONObject()))
            .put("user", JSONObject().put("enableSafetyMode", false)))
        body.keys().forEach { data.put(it, body.get(it)) }

        val url = HttpUrl.Builder().scheme("https").host("music.youtube.com")
            .addPathSegments("youtubei/${c["INNERTUBE_API_VERSION"]}/$endpoint")
            .addQueryParameter("alt", "json").addQueryParameter("key", c["INNERTUBE_API_KEY"])
            .apply { query.forEach { (k, v) -> addQueryParameter(k, v) } }.build()
        val rb = Request.Builder().url(url).header("User-Agent", UA).header("Accept-Language", "en-US,en;q=0.5")
            .header("Origin", ORIGIN).header("X-Origin", ORIGIN)
            .header("X-Goog-Visitor-Id", c["VISITOR_DATA"] ?: "")
            .header("X-YouTube-Client-Name", c["INNERTUBE_CONTEXT_CLIENT_NAME"] ?: "67")
            .header("X-YouTube-Client-Version", client["clientVersion"] ?: c["INNERTUBE_CLIENT_VERSION"]!!)
            .header("X-YouTube-Utc-Offset", offsetMin.toString()).header("X-YouTube-Time-Zone", TimeZone.getDefault().id)
            .post(data.toString().toRequestBody("application/json".toMediaType())).build()

        var attempt = 0
        while (true) {
            try {
                http.newCall(rb).execute().use { r ->
                    val txt = r.body?.string().orEmpty()
                    if (r.isSuccessful) return JSONObject(txt)
                    if (r.code !in TRANSIENT || attempt >= 2) error("HTTP ${r.code}: ${ts(runCatching { JSONObject(txt) }.getOrNull(), "error", "message")}")
                }
            } catch (e: java.io.IOException) { if (attempt >= 2) throw e }
            Thread.sleep((1000L shl attempt) * 1)   // 1s, 2s
            attempt++
        }
    }

    // ---------- utils/filters.ts ----------
    private fun isArtist(d: Any?) = ts(d, "pageType").let { it == "MUSIC_PAGE_TYPE_USER_CHANNEL" || it == "MUSIC_PAGE_TYPE_ARTIST" }
    private fun isAlbum(d: Any?) = ts(d, "pageType") == "MUSIC_PAGE_TYPE_ALBUM"
    private val durRe = Regex("^(\\d{1,2}:)?\\d{1,2}:\\d{2}\$")
    private fun isDuration(d: Any?) = durRe.matches(ts(d, "text"))
    private fun isYear(d: Any?) = Regex("^\\d{4}\$").matches(ts(d, "text"))

    // ---------- parsers/Parser.ts ----------
    private class Fields(val title: JSONObject?, val segments: List<List<JSONObject>>, val endpoint: Any?, val thumbs: List<JSONObject>)

    private fun parseSegments(runs: List<JSONObject>): List<List<JSONObject>> {
        val segs = mutableListOf(mutableListOf<JSONObject>())
        for (r in runs) if (r.optString("text") == " • ") segs.add(mutableListOf()) else segs.last().add(r)
        return segs
    }
    private fun parseFields(item: JSONObject): Fields {
        val cols: List<Any?> = if (item.has("flexColumns"))
            tl(item.get("flexColumns")) + (item.opt("fixedColumns")?.let { tl(it) } ?: emptyList())
        else listOfNotNull(item.opt("title"), item.opt("subtitle") ?: item.opt("longBylineText"), item.opt("lengthText"))
        val runs = cols.map { tobj(it, "runs") }
        val title = runs.firstOrNull()?.firstOrNull()
        return Fields(title, runs.drop(1).flatMap(::parseSegments),
            title?.opt("navigationEndpoint") ?: item.opt("navigationEndpoint"),
            tobj(item.opt("thumbnailRenderer") ?: item.opt("thumbnail"), "thumbnails"))
    }
    private fun parseArtist(segments: List<List<JSONObject>>): String {
        val seg = segments.firstOrNull { s -> s.any(::isArtist) } ?: segments.firstOrNull() ?: return ""
        val names = seg.filter { r ->
            isArtist(r) || (!r.has("navigationEndpoint") && r.opt("text") is String &&
                r.getString("text") == r.getString("text").trim() && !isDuration(r) && !isYear(r)) }
        return names.joinToString(", ") { ts(it, "text") }
    }
    private fun parseDuration(t: String): Int {
        if (t.isBlank()) return 0
        return t.split(":").fold(0) { a, b -> a * 60 + (b.toIntOrNull() ?: 0) }
    }

    // ---------- parsers/SongParser.parseItem (+ SearchParser: lewati podcast) ----------
    private fun parseSong(item: JSONObject): Track? {
        val f = parseFields(item)
        if (ts(f.endpoint, "musicVideoType") == "MUSIC_VIDEO_TYPE_PODCAST_EPISODE") return null
        val id = ts(f.endpoint, "videoId").ifEmpty { ts(item, "videoId") }
        val name = ts(f.title, "text")
        if (id.isEmpty() || name.isEmpty()) return null
        val flat = f.segments.flatten()
        val thumb = f.thumbs.maxByOrNull { it.optInt("width") }?.optString("url").orEmpty()
        return Track(id, name, parseArtist(f.segments), flat.firstOrNull(::isAlbum)?.let { ts(it, "text") }.orEmpty(),
            parseDuration(flat.firstOrNull(::isDuration)?.let { ts(it, "text") }.orEmpty()), thumb)
    }

    /** Sampul resolusi lebih besar untuk pemutar penuh (Parser.parseThumbnails). */
    fun bigThumb(url: String): String =
        if (Regex("^https://(lh3|yt3)\\.googleusercontent\\.com/").containsMatchIn(url))
            url.replace(Regex("=(w|s)\\d+[^/]*\$"), "=w800-h800") else url

    // ---------- API publik ----------
    fun searchSongs(query: String, limit: Int = 25): List<Track> {
        if (query.isBlank()) return emptyList()
        var data = request("search", JSONObject().put("query", query).put("params", SONGS_PARAMS))
        val out = LinkedHashMap<String, Track>()
        val tokens = HashSet<String>()
        while (true) {
            tobj(data, "musicResponsiveListItemRenderer").forEach { parseSong(it)?.let { t -> out.putIfAbsent(t.id, t) } }
            val next = ts(data, "nextContinuationData", "continuation")
            if (out.size >= limit || next.isEmpty() || !tokens.add(next)) break
            data = request("search", query = mapOf("continuation" to next))
        }
        return out.values.take(limit)
    }

    fun searchSuggestions(query: String): List<String> =
        if (query.isBlank()) emptyList()
        else tl(request("music/get_search_suggestions", JSONObject().put("input", query)), "query").filterIsInstance<String>().distinct()

    /** Lagu setelah [videoId] (autoplay / radio). */
    fun upNexts(videoId: String): List<Track> {
        val data = request("next", JSONObject().put("videoId", videoId).put("playlistId", "RDAMVM$videoId")
            .put("isAudioOnly", true).put("enablePersistentPlaylistPanel", true))
        val panel = tobj(data, "musicQueueRenderer", "playlistPanelRenderer").firstOrNull() ?: return emptyList()
        val vids = tobj(panel, "contents", "playlistPanelVideoRenderer")
        val cur = vids.indexOfFirst { it.optBoolean("selected") || it.optString("videoId") == videoId }
        return vids.drop(cur + 1).mapNotNull(::parseSong)
    }

    private fun lyricsData(videoId: String, client: Map<String, String> = emptyMap()): JSONObject? {
        val next = request("next", JSONObject().put("videoId", videoId))
        val tab = tobj(next, "tabs", "tabRenderer").firstOrNull { ts(it, "pageType") == "MUSIC_PAGE_TYPE_TRACK_LYRICS" }
        val browseId = ts(tab, "browseId")
        return if (browseId.isNotEmpty()) request("browse", JSONObject().put("browseId", browseId), client = client) else null
    }

    /** Lirik bertanda waktu (hanya dilayani untuk klien ANDROID_MUSIC, lihat LYRICS_CLIENT di constants.ts). */
    fun timedLyrics(videoId: String): List<LyricLine> {
        val d = lyricsData(videoId, mapOf("clientName" to "ANDROID_MUSIC", "clientVersion" to "7.21.50")) ?: return emptyList()
        val model = tobj(d, "timedLyricsModel").firstOrNull() ?: return emptyList()
        return tobj(model, "timedLyricsData").mapNotNull { l ->
            val t = l.optString("lyricLine"); if (t.isBlank()) null
            else LyricLine(t, l.optJSONObject("cueRange")?.optString("startTimeMilliseconds")?.toLongOrNull() ?: 0L) }
    }

    /** Beranda YouTube Music: carousel berisi lagu saja. */
    fun homeSections(maxPages: Int = 2): List<Shelf> {
        var data = request("browse", JSONObject().put("browseId", FE_MUSIC_HOME))
        val pages = mutableListOf(data)
        val seen = HashSet<String>()
        while (pages.size < maxPages) {
            val next = ts(data, "nextContinuationData", "continuation")
            if (next.isEmpty() || !seen.add(next)) break
            data = request("browse", query = mapOf("continuation" to next)); pages.add(data)
        }
        return pages.flatMap { p -> tobj(p, "sectionListRenderer", "contents") + tobj(p, "sectionListContinuation", "contents") }
            .flatMap { tobj(it, "musicCarouselShelfRenderer") }
            .map { shelf ->
                Shelf(ts(shelf, "header", "title", "text"), tl(shelf, "contents").filterIsInstance<JSONObject>()
                    .flatMap { o -> o.keys().asSequence().mapNotNull { o.optJSONObject(it) }.toList() }
                    .mapNotNull(::parseSong))
            }.filter { it.tracks.isNotEmpty() }
    }
}
