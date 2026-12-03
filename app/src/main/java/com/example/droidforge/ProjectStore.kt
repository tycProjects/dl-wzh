package com.example.droidforge

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Хранилище проектов и истории в приватной папке приложения. Данные переживают перезапуск. */
object ProjectStore {
    private lateinit var base: File
    private val lock = Any()

    fun init(context: Context) {
        base = File(context.filesDir, "projects")
        base.mkdirs()
    }

    fun projectDir(id: String): File = File(base, id)
    fun siteDir(id: String): File = File(projectDir(id), "site")

    private fun projectsFile() = File(base.parentFile, "projects.json")
    private fun historyFile() = File(base.parentFile, "history.json")

    fun list(): List<Project> = synchronized(lock) {
        val f = projectsFile()
        if (!f.exists()) return@synchronized emptyList<Project>()
        try {
            val arr = JSONArray(f.readText())
            (0 until arr.length()).map { fromJson(arr.getJSONObject(it)) }
                .sortedByDescending { it.updatedAt }
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun saveAll(items: List<Project>) {
        val arr = JSONArray()
        items.forEach { arr.put(toJson(it)) }
        projectsFile().writeText(arr.toString())
    }

    fun add(p: Project) = synchronized(lock) { saveAll(list() + p) }

    fun update(p: Project) = synchronized(lock) {
        saveAll(list().map { if (it.id == p.id) p else it })
    }

    fun remove(id: String) = synchronized(lock) {
        saveAll(list().filter { it.id != id })
        projectDir(id).deleteRecursively()
    }

    fun history(): List<HistoryEntry> = synchronized(lock) {
        val f = historyFile()
        if (!f.exists()) return@synchronized emptyList<HistoryEntry>()
        try {
            val arr = JSONArray(f.readText())
            (0 until arr.length()).map {
                val o = arr.getJSONObject(it)
                HistoryEntry(
                    o.getString("project"), o.getString("action"), o.getString("result"),
                    o.getLong("at"), o.getBoolean("success")
                )
            }.sortedByDescending { it.at }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun addHistory(entry: HistoryEntry) = synchronized(lock) {
        val all = (history() + entry).sortedBy { it.at }.takeLast(200)
        val arr = JSONArray()
        all.forEach {
            arr.put(JSONObject().apply {
                put("project", it.projectName); put("action", it.action)
                put("result", it.result); put("at", it.at); put("success", it.success)
            })
        }
        historyFile().writeText(arr.toString())
    }

    private fun toJson(p: Project) = JSONObject().apply {
        put("id", p.id); put("name", p.name); put("type", p.type.name)
        put("source", p.source); put("url", p.url ?: JSONObject.NULL)
        put("fileCount", p.fileCount); put("createdAt", p.createdAt)
        put("updatedAt", p.updatedAt); put("lastStatus", p.lastStatus)
    }

    private fun fromJson(o: JSONObject) = Project(
        id = o.getString("id"),
        name = o.getString("name"),
        type = try { ProjectType.valueOf(o.getString("type")) } catch (e: Exception) { ProjectType.UNKNOWN },
        source = o.optString("source", ""),
        url = if (o.isNull("url")) null else o.getString("url"),
        fileCount = o.optInt("fileCount", 0),
        createdAt = o.optLong("createdAt", 0),
        updatedAt = o.optLong("updatedAt", 0),
        lastStatus = o.optString("lastStatus", "")
    )
}
