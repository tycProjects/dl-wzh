package com.mayaai.assistant.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ConversationDao {
    @Insert
    suspend fun insert(conversation: ConversationEntity): Long

    @Query("UPDATE conversations SET updatedAt = :time WHERE id = :id")
    suspend fun touch(id: Long, time: Long)

    @Query("SELECT * FROM conversations ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<ConversationEntity>>

    @Query(
        "SELECT DISTINCT c.* FROM conversations c " +
            "LEFT JOIN messages m ON m.conversationId = c.id " +
            "WHERE c.title LIKE '%' || :query || '%' OR m.text LIKE '%' || :query || '%' " +
            "ORDER BY c.updatedAt DESC",
    )
    fun search(query: String): Flow<List<ConversationEntity>>

    @Query("SELECT * FROM conversations WHERE id = :id")
    suspend fun get(id: Long): ConversationEntity?

    @Query("DELETE FROM conversations WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM conversations")
    suspend fun deleteAll()
}

@Dao
interface MessageDao {
    @Insert
    suspend fun insertAll(messages: List<MessageEntity>)

    @Query("SELECT * FROM messages WHERE conversationId = :conversationId ORDER BY timestamp ASC, id ASC")
    fun observeByConversation(conversationId: Long): Flow<List<MessageEntity>>
}

@Dao
interface MemoryFactDao {
    @Insert
    suspend fun insert(fact: MemoryFactEntity): Long

    @Query("SELECT * FROM memory_facts ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<MemoryFactEntity>>

    @Query("SELECT * FROM memory_facts ORDER BY createdAt ASC")
    suspend fun getAll(): List<MemoryFactEntity>

    @Query("DELETE FROM memory_facts WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM memory_facts")
    suspend fun deleteAll()
}
