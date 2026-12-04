package com.masrify.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Penyimpanan lokal ringan (SharedPreferences + JSON) — tanpa Room agar APK kecil. */
class Store(ctx: Context) {
    private val sp = ctx.getSharedPreferences("masrify", Context.MODE_PRIVATE)

    var name: String
        get() = sp.getString("name", "Pengguna")!!
        set(v) = sp.edit().putString("name", v).apply()
    val joinedAt: Long get() = sp.getLong("joined", System.currentTimeMillis().also { sp.edit().putLong("joined", it).apply() })
    var totalMs: Long
        get() = sp.getLong("total", 0)
        private set(v) = sp.edit().putLong("total", v).apply()

    private fun enc(t: Track) = JSONObject().put("id", t.id).put("t", t.title).put("a", t.artist)
        .put("al", t.album).put("d", t.durationSec).put("th", t.thumb)
    private fun dec(o: JSONObject) = Track(o.getString("id"), o.getString("t"), o.optString("a"),
        o.optString("al"), o.optInt("d"), o.optString("th"))
    private fun readList(key: String): MutableList<Track> {
        val arr = JSONArray(sp.getString(key, "[]")); return MutableList(arr.length()) { dec(arr.getJSONObject(it)) }
    }
    private fun writeList(key: String, l: List<Track>) =
        sp.edit().putString(key, JSONArray().also { a -> l.forEach { a.put(enc(it)) } }.toString()).apply()

    fun history(): List<Track> = readList("history")
    fun liked(): List<Track> = readList("liked")
    fun isLiked(id: String) = liked().any { it.id == id }
    fun toggleLike(t: Track): Boolean {
        val l = liked(); val had = l.removeAll { it.id == t.id }
        if (!had) l.add(0, t); writeList("liked", l); return !had
    }

    /** Dipanggil saat lagu mulai diputar. */
    fun onPlay(t: Track) {
        val h = readList("history"); h.removeAll { it.id == t.id }; h.add(0, t)
        writeList("history", h.take(60))
        val c = JSONObject(sp.getString("counts", "{}")); c.put(t.id, c.optInt(t.id) + 1)
        sp.edit().putString("counts", c.toString()).apply()
        val meta = JSONObject(sp.getString("meta", "{}")); meta.put(t.id, enc(t))
        sp.edit().putString("meta", meta.toString()).apply()
    }
    fun addListened(ms: Long) { if (ms in 1..60_000) totalMs += ms }

    /** Lagu paling sering diputar. */
    fun topTracks(n: Int): List<Track> {
        val c = JSONObject(sp.getString("counts", "{}")); val m = JSONObject(sp.getString("meta", "{}"))
        return c.keys().asSequence().sortedByDescending { c.getInt(it) }
            .mapNotNull { m.optJSONObject(it)?.let(::dec) }.take(n).toList()
    }
    /** Artis paling sering diputar (berdasarkan jumlah putar). */
    fun topArtists(n: Int): List<String> {
        val c = JSONObject(sp.getString("counts", "{}")); val m = JSONObject(sp.getString("meta", "{}"))
        val score = HashMap<String, Int>()
        c.keys().forEach { id -> m.optJSONObject(id)?.optString("a")?.takeIf { it.isNotBlank() }
            ?.let { a -> score[a] = (score[a] ?: 0) + c.getInt(id) } }
        return score.entries.sortedByDescending { it.value }.map { it.key }.take(n)
    }
    fun topAlbums(n: Int): List<Track> {
        val seen = HashSet<String>()
        return topTracks(60).filter { it.album.isNotBlank() && seen.add(it.album) }.take(n)
    }
}
