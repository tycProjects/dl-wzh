package com.faris.island.island

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import com.faris.island.core.IslandActivity
import com.faris.island.util.HttpGate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Suasana lagu: genre pemutar lebih dulu, lalu genre dari iTunes Search API bila pemutar tidak mengisinya,
 * lalu kata kunci. Huruf Arab di judul atau artis langsung dianggap nasyid atau Quran.
 */
@Composable
fun rememberSongMood(media: IslandActivity.Media): SongMood {
    val storeGenre by produceState<String?>(
        initialValue = null, media.id, media.title, media.artist, media.genre,
    ) {
        value = if (media.genre.isNullOrBlank() &&
            !SongMoodClassifier.hasArabicScript(media.title + media.artist)
        ) ItunesGenre.lookup(media.title, media.artist) else null
    }
    return remember(media.id, media.title, media.artist, media.genre, media.lyrics.size, storeGenre) {
        SongMoodClassifier.of(media.title, media.artist, media.lyrics.map { it.text }, media.genre ?: storeGenre)
    }
}

/** Genre dari iTunes Search API. Hasil disimpan di memori; kegagalan jaringan dianggap tidak ada genre. */
object ItunesGenre {
    private const val MAX_ENTRIES = 96
    private val cache = object : LinkedHashMap<String, String>(MAX_ENTRIES, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?) = size > MAX_ENTRIES
    }

    /** Buang cache genre; lagu yang diputar lagi akan diambil ulang saat dibutuhkan. */
    fun trimCache() = synchronized(cache) { cache.clear() }

    suspend fun lookup(title: String, artist: String): String? {
        val key = "${artist.trim()}|${title.trim()}".lowercase()
        if (title.isBlank()) return null
        synchronized(cache) { cache[key] }?.let { return it.ifEmpty { null } }
        val genre = withContext(Dispatchers.IO) { fetch(title, artist) }.orEmpty()
        synchronized(cache) { cache[key] = genre }
        return genre.ifEmpty { null }
    }

    private fun fetch(title: String, artist: String): String? {
        val term = URLEncoder.encode("$artist $title".trim(), "UTF-8")
        val conn = URL("https://itunes.apple.com/search?term=$term&entity=song&limit=1")
            .openConnection() as HttpURLConnection
        HttpGate.track(conn)
        return try {
            conn.connectTimeout = 4_000
            conn.readTimeout = 4_000
            if (conn.responseCode != 200) return null
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val first = JSONObject(body).optJSONArray("results")?.optJSONObject(0) ?: return null
            // Pencarian iTunes bisa mengembalikan lagu lain yang mirip; pastikan judulnya cocok.
            val t = title.trim().lowercase()
            val tn = first.optString("trackName").trim().lowercase()
            if (tn.isEmpty() || !(tn.contains(t) || t.contains(tn))) return null
            first.optString("primaryGenreName").takeIf { it.isNotBlank() }
        } catch (e: Exception) {
            null
        } finally {
            HttpGate.untrack(conn)
            conn.disconnect()
        }
    }
}
