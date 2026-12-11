package com.faris.island.ai

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Pure rules for skill memory. Kept free of Android types so they are unit-tested on the JVM.
 * A note is a UI fact such as "tombol kirim ada di kanan bawah". It must never carry personal data.
 */
object AppSkillNotePolicy {
    const val MAX_NOTES_PER_APP = 8
    const val MAX_APPS = 16
    const val MAX_NOTE_CHARS = 160

    // Numbers that look like phone numbers or ids, e-mail addresses, and links are refused.
    private val personalData = Regex("""\d{5,}|@|https?://|www\.""", RegexOption.IGNORE_CASE)
    private val spaces = Regex("\\s+")

    /** Returns the cleaned note, or null when it is too short or may hold personal data. */
    fun sanitize(note: String): String? {
        val clean = note.replace(spaces, " ").trim()
        if (clean.length < 4) return null
        if (personalData.containsMatchIn(clean)) return null
        return clean.take(MAX_NOTE_CHARS)
    }

    /** Adds [note] as the newest entry, drops duplicates, and keeps at most [MAX_NOTES_PER_APP]. */
    fun merge(existing: List<String>, note: String): List<String> =
        (existing.filterNot { it.equals(note, ignoreCase = true) } + note).takeLast(MAX_NOTES_PER_APP)
}

/**
 * Skill memory store: a private JSON file, ordered by last update. Only the app's own storage is used.
 * The notes are UI hints, not secrets, so they are not encrypted (AiMemoryStore covers user facts).
 */
object AppSkillNotes {
    private const val FILE = "app_skill_notes.json"

    // Parsed copy kept in memory (the file is tiny: at most 16 apps x 8 notes). Refreshed only on change.
    private var memory: List<Pair<String, MutableList<String>>>? = null
    private var memoryStamp: Long = -1L

    @Synchronized
    fun notesFor(context: Context, pkg: String): List<String> {
        if (!AppSkills.isValidPackage(pkg)) return emptyList()
        return load(context).firstOrNull { it.first == pkg }?.second?.toList() ?: emptyList()
    }

    /** Stores [note] for [pkg] after sanitising it. Returns false when the note is refused. */
    @Synchronized
    fun add(context: Context, pkg: String, note: String): Boolean {
        if (!AppSkills.isValidPackage(pkg)) return false
        val clean = AppSkillNotePolicy.sanitize(note) ?: return false
        val entries = load(context).toMutableList()
        val index = entries.indexOfFirst { it.first == pkg }
        val current = if (index >= 0) entries.removeAt(index).second else mutableListOf()
        // Most recently updated app goes last; the oldest app is dropped beyond the cap.
        entries += pkg to AppSkillNotePolicy.merge(current, clean).toMutableList()
        while (entries.size > AppSkillNotePolicy.MAX_APPS) entries.removeAt(0)
        save(context, entries)
        return true
    }

    private fun file(context: Context): File = File(context.filesDir, FILE)

    private fun load(context: Context): List<Pair<String, MutableList<String>>> {
        val f = file(context)
        val stamp = if (f.exists()) f.lastModified() else 0L
        memory?.let { if (stamp == memoryStamp) return it }
        val parsed = parse(f)
        memory = parsed
        memoryStamp = stamp
        return parsed
    }

    private fun parse(f: File): List<Pair<String, MutableList<String>>> {
        if (!f.exists()) return emptyList()
        return runCatching {
            val array = JSONArray(f.readText())
            (0 until array.length()).map { i ->
                val item = array.getJSONObject(i)
                val notes = item.getJSONArray("notes")
                item.getString("pkg") to MutableList(notes.length()) { notes.getString(it) }
            }
        }.getOrDefault(emptyList())
    }

    private fun save(context: Context, entries: List<Pair<String, List<String>>>) {
        val array = JSONArray()
        entries.forEach { (pkg, notes) ->
            array.put(JSONObject().put("pkg", pkg).put("notes", JSONArray(notes)))
        }
        runCatching {
            val f = file(context)
            f.writeText(array.toString())
            memory = null // next read re-parses the new content
        }
    }
}
