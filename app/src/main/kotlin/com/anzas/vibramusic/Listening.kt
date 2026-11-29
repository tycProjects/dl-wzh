package com.anzas.vibramusic

import android.content.SharedPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.math.roundToInt

internal data class ListenEntry(val track: Track, val at: Long, val seconds: Int)
internal class ListeningHistory(private val prefs: SharedPreferences) {
    fun load(): List<ListenEntry> = runCatching {
        JSONArray(prefs.getString("listening_history", "[]")).objects().map { j ->
            ListenEntry(Track(j.getString("id"), j.getString("uri"), j.getString("title"), j.getString("artist"), j.optString("art"), j.optInt("duration"), j.optBoolean("spotify",true)), j.getLong("at"), j.optInt("seconds"))
        }
    }.getOrDefault(emptyList())
    fun save(entries: List<ListenEntry>) { prefs.edit().putString("listening_history",JSONArray().apply { entries.take(500).forEach { e -> val t=e.track; put(JSONObject().put("id",t.id).put("uri",t.uri).put("title",t.title).put("artist",t.artist).put("art",t.art).put("duration",t.duration).put("spotify",t.spotify).put("at",e.at).put("seconds",e.seconds)) } }.toString()).apply() }
}
internal data class LyricLine(val time: Int, val text: String)
internal data class Lyrics(val plain: String = "", val lines: List<LyricLine> = emptyList())
internal suspend fun fetchLyrics(track: Track): Lyrics = withContext(Dispatchers.IO) {
    fun enc(s:String)=URLEncoder.encode(s,"UTF-8")
    val url="https://lrclib.net/api/get?track_name=${enc(track.title)}&artist_name=${enc(track.artist.split(',').first().trim())}" + if(track.duration>0) "&duration=${(track.duration/1000.0).roundToInt()}" else ""
    val c=URL(url).openConnection() as HttpURLConnection
    try {
        c.connectTimeout=12000;c.readTimeout=12000;c.setRequestProperty("User-Agent","VibraMusic/7.1 (Android)")
        if(c.responseCode==404) return@withContext Lyrics()
        check(c.responseCode in 200..299){"Lyrics unavailable (${c.responseCode})"}
        val j=JSONObject(c.inputStream.bufferedReader().use{it.readText()})
        val pattern=Regex("^\\[(\\d{1,3}):(\\d{2})(?:[.:](\\d{1,3}))?]\\s*(.*)\$")
        val lines=j.optString("syncedLyrics", "").lineSequence().mapNotNull { line -> pattern.matchEntire(line.trimEnd())?.let { m -> LyricLine((m.groupValues[1].toInt()*60+m.groupValues[2].toInt())*1000+m.groupValues[3].padEnd(3,'0').toInt(),m.groupValues[4]) } }.sortedBy{it.time}.toList()
        Lyrics(if(j.isNull("plainLyrics")) "" else j.optString("plainLyrics"),lines)
    } finally { c.disconnect() }
}
