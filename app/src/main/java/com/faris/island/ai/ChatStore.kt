package com.faris.island.ai

import android.content.ContentValues
import android.content.Context
import android.database.DatabaseUtils
import android.database.sqlite.SQLiteDatabase
import org.json.JSONArray
import java.io.File

/**
 * Chat history and the topic digest in SQLite (see AiDatabase). Full CRUD for both:
 * create (insertMessage, addTopics), read (messages, topicRows), update (updateMessageText, updateTopic),
 * delete (deleteMessage, deleteTopic, clearMessages, clearTopics).
 */
object ChatStore {
    private const val LEGACY_HISTORY = "ai_history.json"
    private const val LEGACY_TOPICS = "ai_topics.json"
    private const val MAX_TOPICS = 200

    // ---- messages: read --------------------------------------------------------

    @Synchronized
    fun messages(context: Context, limit: Int = AiSession.MAX_HISTORY): List<AiSession.ChatMessage> {
        val db = AiDatabase.get(context).readableDatabase
        val out = ArrayList<AiSession.ChatMessage>()
        db.query("chat_messages", arrayOf("id", "role", "text", "attachments"), null, null, null, null, "id ASC").use { c ->
            while (c.moveToNext()) {
                val role = c.getString(1)
                val text = c.getString(2)
                // Older versions saved shell output; never load it back.
                if (role == "assistant" && text.contains("Bukti terminal asli:")) continue
                out += AiSession.ChatMessage(
                    id = c.getLong(0),
                    role = role,
                    text = text,
                    attachmentNames = namesOf(c.getString(3))
                )
            }
        }
        return out.takeLast(limit)
    }

    // ---- messages: create / update / delete ------------------------------------

    @Synchronized
    fun insertMessage(context: Context, message: AiSession.ChatMessage): Long =
        AiDatabase.get(context).writableDatabase
            .insertWithOnConflict("chat_messages", null, messageValues(message), SQLiteDatabase.CONFLICT_REPLACE)

    @Synchronized
    fun updateMessageText(context: Context, id: Long, text: String): Boolean =
        AiDatabase.get(context).writableDatabase.update(
            "chat_messages",
            ContentValues().apply { put("text", text) },
            "id = ?",
            arrayOf(id.toString())
        ) > 0

    @Synchronized
    fun deleteMessage(context: Context, id: Long): Boolean =
        AiDatabase.get(context).writableDatabase.delete("chat_messages", "id = ?", arrayOf(id.toString())) > 0

    /** Stores the visible window in one transaction; used after every change to the chat. */
    @Synchronized
    fun replaceMessages(context: Context, messages: List<AiSession.ChatMessage>) {
        val db = AiDatabase.get(context).writableDatabase
        db.beginTransaction()
        try {
            db.delete("chat_messages", null, null)
            for (m in messages) {
                db.insertWithOnConflict("chat_messages", null, messageValues(m), SQLiteDatabase.CONFLICT_REPLACE)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    @Synchronized
    fun clearMessages(context: Context) {
        AiDatabase.get(context).writableDatabase.delete("chat_messages", null, null)
    }

    // ---- topic digest: create / read / update / delete --------------------------

    @Synchronized
    fun addTopics(context: Context, lines: List<String>) {
        if (lines.isEmpty()) return
        val db = AiDatabase.get(context).writableDatabase
        db.beginTransaction()
        try {
            for (line in lines) {
                db.insert("chat_topics", null, ContentValues().apply {
                    put("line", line)
                    put("created_at", System.currentTimeMillis())
                })
            }
            val excess = DatabaseUtils.queryNumEntries(db, "chat_topics").toInt() - MAX_TOPICS
            if (excess > 0) {
                db.execSQL(
                    "DELETE FROM chat_topics WHERE id IN (SELECT id FROM chat_topics ORDER BY id ASC LIMIT ?)",
                    arrayOf<Any>(excess)
                )
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    @Synchronized
    fun topicRows(context: Context): List<Pair<Long, String>> {
        val db = AiDatabase.get(context).readableDatabase
        val out = ArrayList<Pair<Long, String>>()
        db.query("chat_topics", arrayOf("id", "line"), null, null, null, null, "id ASC").use { c ->
            while (c.moveToNext()) out += c.getLong(0) to c.getString(1)
        }
        return out
    }

    @Synchronized
    fun topics(context: Context): List<String> = topicRows(context).map { it.second }

    @Synchronized
    fun updateTopic(context: Context, id: Long, line: String): Boolean =
        AiDatabase.get(context).writableDatabase.update(
            "chat_topics",
            ContentValues().apply { put("line", line) },
            "id = ?",
            arrayOf(id.toString())
        ) > 0

    @Synchronized
    fun deleteTopic(context: Context, id: Long): Boolean =
        AiDatabase.get(context).writableDatabase.delete("chat_topics", "id = ?", arrayOf(id.toString())) > 0

    @Synchronized
    fun clearTopics(context: Context) {
        AiDatabase.get(context).writableDatabase.delete("chat_topics", null, null)
    }

    // ---- one-time import of the older JSON files ----------------------------------

    /** Imports the JSON files of earlier versions. A file is removed only after its import succeeded. */
    @Synchronized
    fun migrateLegacyFiles(context: Context) {
        val app = context.applicationContext
        val db = AiDatabase.get(app).writableDatabase

        val history = File(app.filesDir, LEGACY_HISTORY)
        if (history.exists()) {
            parseLegacyHistory(history.readText(Charsets.UTF_8))?.let { imported ->
                if (DatabaseUtils.queryNumEntries(db, "chat_messages") == 0L) replaceMessages(app, imported)
                history.delete()
            }
        }

        val topics = File(app.filesDir, LEGACY_TOPICS)
        if (topics.exists()) {
            runCatching {
                JSONArray(topics.readText(Charsets.UTF_8)).let { a ->
                    List(a.length()) { i -> a.optString(i) }.filter { it.isNotBlank() }
                }
            }.getOrNull()?.let { imported ->
                if (DatabaseUtils.queryNumEntries(db, "chat_topics") == 0L) addTopics(app, imported)
                topics.delete()
            }
        }
    }

    private fun parseLegacyHistory(text: String): List<AiSession.ChatMessage>? = runCatching {
        val arr = JSONArray(text)
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val names = o.optJSONArray("a")?.let { a -> List(a.length()) { j -> a.optString(j) } }.orEmpty()
            val role = o.optString("r").ifEmpty { "assistant" }
            val t = o.optString("t")
            if (role == "assistant" && t.contains("Bukti terminal asli:")) return@mapNotNull null
            AiSession.ChatMessage(id = i + 1L, role = role, text = t, attachmentNames = names)
        }
    }.getOrNull()

    private fun messageValues(m: AiSession.ChatMessage): ContentValues = ContentValues().apply {
        put("id", m.id)
        put("role", m.role)
        put("text", m.text)
        put("attachments", JSONArray(m.attachmentNames).toString())
        put("created_at", System.currentTimeMillis())
    }

    private fun namesOf(json: String?): List<String> = runCatching {
        val a = JSONArray(json ?: "[]")
        List(a.length()) { a.optString(it) }
    }.getOrDefault(emptyList())
}
