package com.bangunweb.musicapp.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Lagu terakhir diputar, disimpan agar kartu "Lanjutkan" tetap ada setelah app ditutup. */
object Recents {

    private const val FILE = "music_recents"
    private const val KEY = "list"
    private const val MAX = 8

    fun add(context: Context, t: Track) {
        val list = load(context).filter { it.id != t.id }.toMutableList()
        list.add(0, t)
        save(context, list.take(MAX))
    }

    fun load(context: Context): List<Track> {
        return try {
            val raw = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
                .getString(KEY, null) ?: return emptyList()
            val arr = JSONArray(raw)
            (0 until arr.length()).map {
                val o = arr.getJSONObject(it)
                Track(
                    o.getLong("id"), o.getString("title"), o.getString("artist"),
                    o.getString("album"), o.getLong("duration"), o.getString("uri")
                )
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun save(context: Context, list: List<Track>) {
        try {
            val arr = JSONArray()
            for (t in list) {
                arr.put(
                    JSONObject()
                        .put("id", t.id).put("title", t.title).put("artist", t.artist)
                        .put("album", t.album).put("duration", t.duration).put("uri", t.uri)
                )
            }
            context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
                .edit().putString(KEY, arr.toString()).apply()
        } catch (ignored: Exception) {
        }
    }
}
