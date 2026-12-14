package com.universal.app.data

import android.content.Context
import org.json.JSONArray
import java.io.File

class LibraryRepository(context: Context) {
    private val file = File(context.filesDir, "library.json")

    fun load(): List<Game> {
        if (!file.exists()) return emptyList()
        return try {
            val arr = JSONArray(file.readText())
            (0 until arr.length()).mapNotNull { i ->
                runCatching { Game.fromJson(arr.getJSONObject(i)) }.getOrNull()
            }
        } catch (e: Exception) {
            runCatching { file.copyTo(File(file.parentFile, "library.corrupt.json"), true) }
            emptyList()
        }
    }

    @Synchronized
    fun save(games: List<Game>) {
        val arr = JSONArray()
        games.forEach { arr.put(it.toJson()) }
        val tmp = File(file.parentFile, "library.json.tmp")
        tmp.writeText(arr.toString())
        if (!tmp.renameTo(file)) {
            file.delete()
            tmp.renameTo(file)
        }
    }
}
