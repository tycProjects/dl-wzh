package com.mayaai.assistant.memory

import android.util.Log
import com.mayaai.assistant.database.ConversationEntity
import com.mayaai.assistant.database.MayaDatabase
import com.mayaai.assistant.database.MemoryFactEntity
import com.mayaai.assistant.database.MessageEntity
import com.mayaai.assistant.network.MayaError
import com.mayaai.assistant.settings.AppSettings
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Local memory, in two clearly separate parts:
 *  1. Conversation history (what was said) - saved only while "Save conversations" is enabled.
 *  2. Long-term facts - saved only when the user explicitly adds them (Memory screen or "remember ...").
 *
 * Gemini does not remember anything by itself. Facts are sent as part of the system prompt only while enabled.
 * Every database operation is wrapped so a storage error never crashes the app.
 */
class MemoryRepository(
    private val db: MayaDatabase,
    private val settings: AppSettings,
) {
    private val mutex = Mutex()
    private var currentConversationId: Long? = null

    /** Called when a new voice session starts, so its messages go into a fresh conversation. */
    fun beginSession() {
        currentConversationId = null
    }

    /** Persists one user/assistant exchange. Returns an error to surface, or null on success/disabled. */
    suspend fun saveExchange(userText: String, reply: String): MayaError? {
        if (!settings.value.memoryEnabled) return null
        return guarded {
            mutex.withLock {
                val now = System.currentTimeMillis()
                var id = currentConversationId
                if (id == null) {
                    id = db.conversationDao().insert(
                        ConversationEntity(title = userText.take(60), createdAt = now, updatedAt = now),
                    )
                    currentConversationId = id
                } else {
                    db.conversationDao().touch(id, now)
                }
                db.messageDao().insertAll(
                    listOf(
                        MessageEntity(conversationId = id, role = "user", text = userText, timestamp = now),
                        MessageEntity(conversationId = id, role = "model", text = reply, timestamp = now + 1),
                    ),
                )
            }
        }
    }

    // ---- conversation history ----

    fun observeConversations(): Flow<List<ConversationEntity>> =
        db.conversationDao().observeAll().catch { logDb(it); emit(emptyList()) }

    fun search(query: String): Flow<List<ConversationEntity>> =
        if (query.isBlank()) emptyFlow() else db.conversationDao().search(query).catch { logDb(it); emit(emptyList()) }

    fun observeMessages(conversationId: Long): Flow<List<MessageEntity>> =
        db.messageDao().observeByConversation(conversationId).catch { logDb(it); emit(emptyList()) }

    suspend fun getConversation(id: Long): ConversationEntity? = try {
        db.conversationDao().get(id)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        logDb(e)
        null
    }

    suspend fun deleteConversation(id: Long): MayaError? = guarded {
        db.conversationDao().delete(id)
        if (currentConversationId == id) currentConversationId = null
    }

    suspend fun clearHistory(): MayaError? = guarded {
        db.conversationDao().deleteAll()
        currentConversationId = null
    }

    // ---- long-term facts ----

    fun observeFacts(): Flow<List<MemoryFactEntity>> =
        db.memoryFactDao().observeAll().catch { logDb(it); emit(emptyList()) }

    /** Facts to include in the prompt. Empty when memory is disabled. */
    suspend fun activeFacts(): List<String> {
        if (!settings.value.memoryEnabled) return emptyList()
        return try {
            db.memoryFactDao().getAll().map { it.text }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logDb(e)
            emptyList()
        }
    }

    suspend fun addFact(text: String): MayaError? {
        val clean = text.trim().take(MAX_FACT_LENGTH)
        if (clean.isEmpty()) return null
        return guarded {
            db.memoryFactDao().insert(MemoryFactEntity(text = clean, createdAt = System.currentTimeMillis()))
        }
    }

    suspend fun deleteFact(id: Long): MayaError? = guarded { db.memoryFactDao().delete(id) }

    suspend fun clearFacts(): MayaError? = guarded { db.memoryFactDao().deleteAll() }

    private suspend fun guarded(block: suspend () -> Unit): MayaError? = try {
        block()
        null
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        logDb(e)
        MayaError.Database(e.javaClass.simpleName)
    }

    private fun logDb(t: Throwable) {
        Log.w(TAG, "Database operation failed: ${t.javaClass.simpleName}")
    }

    private companion object {
        const val TAG = "MemoryRepository"
        const val MAX_FACT_LENGTH = 300
    }
}
