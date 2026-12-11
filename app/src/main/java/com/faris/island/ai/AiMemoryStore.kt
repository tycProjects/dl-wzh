package com.faris.island.ai

import android.content.ContentValues
import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONArray
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Opt-in local memory in SQLite (table ai_memories). Every value is AES-256-GCM encrypted with a
 * non-exportable Android Keystore key. CRUD: add (create), list (read), update, remove, clear.
 */
object AiMemoryStore {
    private const val LEGACY_PREFS = "ai_memory_v1"
    private const val LEGACY_BLOB = "encrypted_items"
    private const val ALIAS = "android_island_ai_memory_v1"
    private const val MAX_ITEMS = 50
    private const val MAX_ITEM_CHARS = 500

    @Synchronized
    fun add(context: Context, value: String): Boolean {
        val clean = value.trim().take(MAX_ITEM_CHARS)
        if (clean.isBlank()) return false
        val rows = rows(context)
        if (rows.any { it.second.equals(clean, ignoreCase = true) }) return true
        val db = AiDatabase.get(context).writableDatabase
        db.insert("ai_memories", null, ContentValues().apply {
            put("value", seal(clean))
            put("created_at", System.currentTimeMillis())
        })
        // Keep only the newest MAX_ITEMS.
        val excess = rows.size + 1 - MAX_ITEMS
        rows.take(maxOf(excess, 0)).forEach { (id, _) ->
            db.delete("ai_memories", "id = ?", arrayOf(id.toString()))
        }
        return true
    }

    @Synchronized
    fun list(context: Context): List<String> = rows(context).map { it.second }

    @Synchronized
    fun remove(context: Context, index: Int): Boolean {
        val rows = rows(context)
        if (index !in rows.indices) return false
        AiDatabase.get(context).writableDatabase.delete("ai_memories", "id = ?", arrayOf(rows[index].first.toString()))
        return true
    }

    @Synchronized
    fun update(context: Context, index: Int, value: String): Boolean {
        val clean = value.trim().take(MAX_ITEM_CHARS)
        if (clean.isBlank()) return false
        val rows = rows(context)
        if (index !in rows.indices) return false
        val target = rows[index].first
        val db = AiDatabase.get(context).writableDatabase
        // The same text stored elsewhere already: drop this row instead of keeping a duplicate.
        if (rows.any { it.first != target && it.second.equals(clean, ignoreCase = true) }) {
            db.delete("ai_memories", "id = ?", arrayOf(target.toString()))
            return true
        }
        db.update(
            "ai_memories",
            ContentValues().apply { put("value", seal(clean)) },
            "id = ?",
            arrayOf(target.toString())
        )
        return true
    }

    @Synchronized
    fun clear(context: Context) {
        AiDatabase.get(context).writableDatabase.delete("ai_memories", null, null)
    }

    /** True when the memory key can be created or loaded from the Keystore. */
    fun keystoreOk(): Boolean = runCatching { key(); true }.getOrDefault(false)

    /** One-time move from the old encrypted SharedPreferences blob. The blob is removed only after the move. */
    @Synchronized
    fun migrateLegacy(context: Context) {
        val app = context.applicationContext
        val prefs = app.getSharedPreferences(LEGACY_PREFS, Context.MODE_PRIVATE)
        val encoded = prefs.getString(LEGACY_BLOB, null) ?: return
        val legacy = legacyItems(encoded) ?: return
        val db = AiDatabase.get(app).writableDatabase
        db.beginTransaction()
        try {
            for (item in legacy) {
                db.insert("ai_memories", null, ContentValues().apply {
                    put("value", seal(item))
                    put("created_at", System.currentTimeMillis())
                })
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        prefs.edit().remove(LEGACY_BLOB).apply()
    }

    /** Decrypted rows in insertion order. An unreadable row is skipped, not deleted. */
    private fun rows(context: Context): List<Pair<Long, String>> {
        val db = AiDatabase.get(context).readableDatabase
        val out = ArrayList<Pair<Long, String>>()
        db.query("ai_memories", arrayOf("id", "value"), null, null, null, null, "id ASC").use { c ->
            while (c.moveToNext()) {
                open(c.getString(1))?.let { out += c.getLong(0) to it }
            }
        }
        return out.takeLast(MAX_ITEMS)
    }

    private fun legacyItems(encoded: String): List<String>? = runCatching {
        val packed = Base64.decode(encoded, Base64.NO_WRAP)
        require(packed.size > 12)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, packed.copyOfRange(0, 12)))
        val json = JSONArray(String(cipher.doFinal(packed.copyOfRange(12, packed.size)), Charsets.UTF_8))
        (0 until json.length()).mapNotNull { json.optString(it).takeIf(String::isNotBlank) }
    }.getOrNull()

    private fun seal(plain: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val iv = cipher.iv
        return Base64.encodeToString(iv + cipher.doFinal(plain.toByteArray(Charsets.UTF_8)), Base64.NO_WRAP)
    }

    private fun open(stored: String): String? = runCatching {
        val packed = Base64.decode(stored, Base64.NO_WRAP)
        require(packed.size > 12)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, packed.copyOfRange(0, 12)))
        String(cipher.doFinal(packed.copyOfRange(12, packed.size)), Charsets.UTF_8)
    }.getOrNull()

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .build())
        return generator.generateKey()
    }
}
