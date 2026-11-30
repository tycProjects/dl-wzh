package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.data.model.AgentRole
import com.example.data.model.AuditLog
import com.example.data.model.CanvasDoc
import com.example.data.model.ChatMessage
import com.example.data.model.Conversation
import com.example.data.model.KnowledgeDoc
import com.example.data.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class NexusFirestoreRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(expectedUserId: String? = null): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        if (expectedUserId != null) {
            check(uid == expectedUserId) { "Signed-in user mismatch; refusing cross-user operation." }
        }
        return uid
    }

    private fun <T> Flow<T>.logFirestoreErrors(
        uid: String,
        operationType: OperationType,
        path: String
    ): Flow<T> = catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
        throw error
    }

    // --- User Profile ---

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        null
                    }
                }
                .logFirestoreErrors(uid, OperationType.GET, path)
        )
    }

    suspend fun saveUserProfile(
        userId: String,
        displayName: String,
        roleTitle: String,
        customInstructions: String,
        preferredLanguage: String
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val safeName = displayName.trim().take(100)
            val safeRole = roleTitle.trim().take(100)
            val safeInstructions = customInstructions.trim().take(2000)
            val safeLang = preferredLanguage.trim().ifBlank { "Auto" }.take(40)

            val docRef = db.collection("users").document(uid)
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "displayName" to safeName,
                        "roleTitle" to safeRole,
                        "customInstructions" to safeInstructions,
                        "preferredLanguage" to safeLang,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "displayName" to safeName,
                        "roleTitle" to safeRole,
                        "customInstructions" to safeInstructions,
                        "preferredLanguage" to safeLang,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- Conversations ---

    fun observeConversations(userId: String): Flow<List<Conversation>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/conversations"
        emitAll(
            db.collection("users").document(uid).collection("conversations")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Conversation::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun createConversation(
        userId: String,
        title: String,
        agentRole: AgentRole,
        engineId: String,
        initialPreview: String = ""
    ): Result<String> {
        val path = "users/$userId/conversations"
        return try {
            val uid = requireUserId(userId)
            val docRef = db.collection("users").document(uid)
                .collection("conversations").document()
            val payload = mapOf(
                "userId" to uid,
                "title" to title.trim().ifBlank { "New Enterprise Session" }.take(160),
                "agentRole" to agentRole.name,
                "engineId" to engineId.trim().ifBlank { "gemini-3.8-flash" }.take(64),
                "lastMessagePreview" to initialPreview.trim().take(300),
                "messageCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateConversationMeta(
        userId: String,
        conversationId: String,
        title: String? = null,
        agentRole: AgentRole? = null,
        engineId: String? = null,
        lastMessagePreview: String? = null,
        incrementMessagesBy: Long = 0L
    ): Result<Unit> {
        val path = "users/$userId/conversations/$conversationId"
        return try {
            val uid = requireUserId(userId)
            require(conversationId.isNotBlank()) { "Conversation ID cannot be blank." }
            val updates = mutableMapOf<String, Any>(
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (title != null && title.isNotBlank()) {
                updates["title"] = title.trim().take(160)
            }
            if (agentRole != null) {
                updates["agentRole"] = agentRole.name
            }
            if (engineId != null && engineId.isNotBlank()) {
                updates["engineId"] = engineId.trim().take(64)
            }
            if (lastMessagePreview != null) {
                updates["lastMessagePreview"] = lastMessagePreview.trim().take(300)
            }
            if (incrementMessagesBy > 0L) {
                updates["messageCount"] = FieldValue.increment(incrementMessagesBy)
            }
            db.collection("users").document(uid)
                .collection("conversations").document(conversationId)
                .update(updates)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteConversation(userId: String, conversationId: String): Result<Unit> {
        val path = "users/$userId/conversations/$conversationId"
        return try {
            val uid = requireUserId(userId)
            require(conversationId.isNotBlank())
            val convRef = db.collection("users").document(uid)
                .collection("conversations").document(conversationId)
            val msgs = convRef.collection("messages").get().await()
            for (doc in msgs.documents) {
                doc.reference.delete().await()
            }
            convRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Messages ---

    fun observeMessages(userId: String, conversationId: String): Flow<List<ChatMessage>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/conversations/$conversationId/messages"
        emitAll(
            db.collection("users").document(uid)
                .collection("conversations").document(conversationId)
                .collection("messages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ChatMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun addMessage(
        userId: String,
        conversationId: String,
        role: String,
        content: String,
        engineLabel: String,
        agentRole: AgentRole,
        latencyMs: Long = 0L,
        ragSourcesCount: Int = 0,
        piiScrubbedCount: Int = 0
    ): Result<String> {
        val path = "users/$userId/conversations/$conversationId/messages"
        return try {
            val uid = requireUserId(userId)
            require(conversationId.isNotBlank())
            val safeRole = if (role in listOf("user", "assistant", "system")) role else "user"
            val safeContent = content.trim().ifBlank { "(empty)" }.take(30000)

            val docRef = db.collection("users").document(uid)
                .collection("conversations").document(conversationId)
                .collection("messages").document()

            val payload = mapOf(
                "userId" to uid,
                "role" to safeRole,
                "content" to safeContent,
                "engineLabel" to engineLabel.trim().take(80),
                "agentRole" to agentRole.name,
                "latencyMs" to latencyMs.coerceIn(0L, 600000L),
                "ragSourcesCount" to ragSourcesCount.coerceIn(0, 100).toLong(),
                "piiScrubbedCount" to piiScrubbedCount.coerceIn(0, 500).toLong(),
                "createdAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- Canvas Workspace Docs ---

    fun observeCanvasDocs(userId: String): Flow<List<CanvasDoc>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/canvasDocs"
        emitAll(
            db.collection("users").document(uid).collection("canvasDocs")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CanvasDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun saveCanvasDoc(
        userId: String,
        docId: String?,
        title: String,
        language: String,
        content: String,
        summary: String
    ): Result<String> {
        val path = "users/$userId/canvasDocs/${docId ?: "new"}"
        return try {
            val uid = requireUserId(userId)
            val safeTitle = title.trim().ifBlank { "Untitled Canvas" }.take(160)
            val safeLang = language.trim().ifBlank { "Markdown" }.take(40)
            val safeContent = content.take(50000)
            val safeSummary = summary.trim().take(300)

            val col = db.collection("users").document(uid).collection("canvasDocs")
            if (!docId.isNullOrBlank()) {
                col.document(docId).update(
                    mapOf(
                        "title" to safeTitle,
                        "language" to safeLang,
                        "content" to safeContent,
                        "summary" to safeSummary,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(docId)
            } else {
                val docRef = col.document()
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "title" to safeTitle,
                        "language" to safeLang,
                        "content" to safeContent,
                        "summary" to safeSummary,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(docRef.id)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCanvasDoc(userId: String, docId: String): Result<Unit> {
        val path = "users/$userId/canvasDocs/$docId"
        return try {
            val uid = requireUserId(userId)
            require(docId.isNotBlank())
            db.collection("users").document(uid)
                .collection("canvasDocs").document(docId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- RAG Knowledge Base Docs ---

    fun observeKnowledgeDocs(userId: String): Flow<List<KnowledgeDoc>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/knowledgeDocs"
        emitAll(
            db.collection("users").document(uid).collection("knowledgeDocs")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        KnowledgeDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun saveKnowledgeDoc(
        userId: String,
        docId: String?,
        title: String,
        category: String,
        content: String,
        tags: List<String>,
        active: Boolean = true
    ): Result<String> {
        val path = "users/$userId/knowledgeDocs/${docId ?: "new"}"
        return try {
            val uid = requireUserId(userId)
            val safeTitle = title.trim().ifBlank { "Knowledge Note" }.take(160)
            val safeCategory = category.trim().ifBlank { "Notes" }.take(50)
            val safeContent = content.trim().ifBlank { " " }.take(30000)
            val safeTags = tags.map { it.trim().take(32) }.filter { it.isNotBlank() }.distinct().take(10)

            val col = db.collection("users").document(uid).collection("knowledgeDocs")
            if (!docId.isNullOrBlank()) {
                col.document(docId).update(
                    mapOf(
                        "title" to safeTitle,
                        "category" to safeCategory,
                        "content" to safeContent,
                        "tags" to safeTags,
                        "active" to active,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(docId)
            } else {
                val docRef = col.document()
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "title" to safeTitle,
                        "category" to safeCategory,
                        "content" to safeContent,
                        "tags" to safeTags,
                        "active" to active,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(docRef.id)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleKnowledgeDocActive(
        userId: String,
        docId: String,
        active: Boolean
    ): Result<Unit> {
        val path = "users/$userId/knowledgeDocs/$docId"
        return try {
            val uid = requireUserId(userId)
            require(docId.isNotBlank())
            db.collection("users").document(uid)
                .collection("knowledgeDocs").document(docId)
                .update(
                    mapOf(
                        "active" to active,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteKnowledgeDoc(userId: String, docId: String): Result<Unit> {
        val path = "users/$userId/knowledgeDocs/$docId"
        return try {
            val uid = requireUserId(userId)
            require(docId.isNotBlank())
            db.collection("users").document(uid)
                .collection("knowledgeDocs").document(docId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Observability Audit Logs ---

    fun observeAuditLogs(userId: String): Flow<List<AuditLog>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/auditLogs"
        emitAll(
            db.collection("users").document(uid).collection("auditLogs")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(50)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        AuditLog::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun addAuditLog(
        userId: String,
        engine: String,
        modelName: String,
        agentRole: AgentRole,
        actionType: String,
        status: String,
        latencyMs: Long,
        piiRedacted: Int
    ): Result<Unit> {
        val path = "users/$userId/auditLogs"
        return try {
            val uid = requireUserId(userId)
            val docRef = db.collection("users").document(uid)
                .collection("auditLogs").document()
            val payload = mapOf(
                "userId" to uid,
                "engine" to engine.trim().ifBlank { "Unknown" }.take(80),
                "modelName" to modelName.trim().ifBlank { "unknown" }.take(100),
                "agentRole" to agentRole.name,
                "actionType" to actionType.trim().ifBlank { "chat" }.take(40),
                "status" to if (status == "error") "error" else "success",
                "latencyMs" to latencyMs.coerceIn(0L, 600000L),
                "piiRedacted" to piiRedacted.coerceIn(0, 500).toLong(),
                "createdAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun clearAuditLogs(userId: String): Result<Unit> {
        val path = "users/$userId/auditLogs"
        return try {
            val uid = requireUserId(userId)
            val snap = db.collection("users").document(uid).collection("auditLogs").get().await()
            for (doc in snap.documents) {
                doc.reference.delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
