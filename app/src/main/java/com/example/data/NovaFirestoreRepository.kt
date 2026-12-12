package com.example.data

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.model.ErrorCategory
import com.example.model.NovaErrorDoc
import com.example.model.NovaErrorItem
import com.example.model.NovaJsonCodec
import com.example.model.NovaProject
import com.example.model.NovaProjectDoc
import com.example.model.SavedPrompt
import com.example.model.SavedPromptDoc
import com.example.model.UserMetricsDoc
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class NovaFirestoreRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun sanitizeDocId(raw: String): String {
        val cleaned = raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        return cleaned.take(120).ifBlank { UUID.randomUUID().toString() }
    }

    fun observeProjects(userId: String): Flow<List<NovaProject>> = flow {
        require(userId.isNotBlank()) { "userId must not be blank" }
        emitAll(
            db.collection("users").document(userId).collection("projects")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        NovaProjectDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).map { doc ->
                        NovaProject(
                            id = doc.id,
                            userId = doc.userId,
                            name = doc.name,
                            description = doc.description,
                            category = doc.category,
                            prompt = doc.prompt,
                            analysis = NovaJsonCodec.decodeAnalysis(doc.analysisJson),
                            architecture = NovaJsonCodec.decodeArchitecture(doc.architectureJson),
                            files = NovaJsonCodec.decodeFiles(doc.filesJson),
                            chatHistory = NovaJsonCodec.decodeChat(doc.chatJson),
                            versions = NovaJsonCodec.decodeVersions(doc.versionsJson),
                            activeModel = doc.activeModel,
                            generationStage = doc.generationStage,
                            createdAtMs = doc.createdAt?.toDate()?.time ?: System.currentTimeMillis(),
                            updatedAtMs = doc.updatedAt?.toDate()?.time ?: System.currentTimeMillis()
                        )
                    }.sortedByDescending { it.updatedAtMs }
                }
        )
    }

    fun observeSavedPrompts(userId: String): Flow<List<SavedPrompt>> = flow {
        require(userId.isNotBlank()) { "userId must not be blank" }
        emitAll(
            db.collection("users").document(userId).collection("savedPrompts")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SavedPromptDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).map { doc ->
                        SavedPrompt(
                            id = doc.id,
                            title = doc.title,
                            promptText = doc.promptText,
                            templateCategory = doc.templateCategory,
                            updatedAtMs = doc.updatedAt?.toDate()?.time ?: System.currentTimeMillis()
                        )
                    }.sortedByDescending { it.updatedAtMs }
                }
        )
    }

    fun observeErrorLogs(userId: String): Flow<List<NovaErrorItem>> = flow {
        require(userId.isNotBlank()) { "userId must not be blank" }
        emitAll(
            db.collection("users").document(userId).collection("errorLogs")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        NovaErrorDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).map { doc ->
                        val cat = ErrorCategory.entries.firstOrNull { it.label == doc.category }
                            ?: ErrorCategory.UNEXPECTED_ERROR
                        NovaErrorItem(
                            id = doc.id,
                            title = doc.title,
                            category = cat,
                            stage = doc.stage,
                            httpStatus = doc.httpStatus.toInt(),
                            modelName = doc.modelName,
                            explanation = doc.explanation,
                            technicalDetails = doc.technicalDetails,
                            suggestedResolution = doc.suggestedResolution,
                            timestampLabel = doc.timestampLabel,
                            retryable = true
                        )
                    }.sortedByDescending { it.timestampLabel }
                }
        )
    }

    fun observeMetrics(userId: String): Flow<UserMetricsDoc> = flow {
        require(userId.isNotBlank()) { "userId must not be blank" }
        emitAll(
            db.collection("users").document(userId).collection("metrics").document("summary")
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserMetricsDoc::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ) ?: UserMetricsDoc(userId = userId)
                    } else {
                        UserMetricsDoc(userId = userId)
                    }
                }
        )
    }

    suspend fun saveProject(project: NovaProject): Result<String> {
        val docId = sanitizeDocId(project.id.ifBlank { "proj_${System.currentTimeMillis()}" })
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/projects/$docId"
        return try {
            val uid = requireUserId()
            val colRef = db.collection("users").document(uid).collection("projects")
            val docRef = colRef.document(docId)
            docPath = docRef.path

            val safeName = project.name.trim().ifBlank { "Untitled App" }.take(120)
            val safeDesc = project.description.take(4000)
            val safeCat = project.category.trim().ifBlank { "Web App" }.take(60)
            val safePrompt = project.prompt.take(8000)
            val analysisJson = NovaJsonCodec.encodeAnalysis(project.analysis).take(40_000)
            val archJson = NovaJsonCodec.encodeArchitecture(project.architecture).take(40_000)
            val filesJson = NovaJsonCodec.encodeFiles(project.files).take(295_000)
            val chatJson = NovaJsonCodec.encodeChat(project.chatHistory).take(79_000)
            val versionsJson = NovaJsonCodec.encodeVersions(project.versions).take(295_000)
            val safeModel = project.activeModel.ifBlank { "gemini-4-hydrogen" }.take(100)
            val safeStage = project.generationStage.ifBlank { "Ready" }.take(80)

            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "name" to safeName,
                        "description" to safeDesc,
                        "category" to safeCat,
                        "prompt" to safePrompt,
                        "analysisJson" to analysisJson,
                        "architectureJson" to archJson,
                        "filesJson" to filesJson,
                        "chatJson" to chatJson,
                        "versionsJson" to versionsJson,
                        "activeModel" to safeModel,
                        "generationStage" to safeStage,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "name" to safeName,
                        "description" to safeDesc,
                        "category" to safeCat,
                        "prompt" to safePrompt,
                        "analysisJson" to analysisJson,
                        "architectureJson" to archJson,
                        "filesJson" to filesJson,
                        "chatJson" to chatJson,
                        "versionsJson" to versionsJson,
                        "activeModel" to safeModel,
                        "generationStage" to safeStage,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteProject(projectId: String): Result<Unit> {
        val cleanId = sanitizeDocId(projectId)
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/projects/$cleanId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("projects").document(cleanId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun clearAllProjects(): Result<Unit> {
        var colPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/projects"
        return try {
            val uid = requireUserId()
            val colRef = db.collection("users").document(uid).collection("projects")
            colPath = colRef.path
            val snap = colRef.get().await()
            for (doc in snap.documents) {
                doc.reference.delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, colPath)
            Result.failure(e)
        }
    }

    suspend fun savePrompt(title: String, promptText: String, category: String): Result<Unit> {
        val docId = sanitizeDocId("prompt_${System.currentTimeMillis()}")
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/savedPrompts/$docId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("savedPrompts").document(docId)
            docPath = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "title" to title.trim().ifBlank { "Saved Prompt" }.take(120),
                    "promptText" to promptText.trim().take(8000),
                    "templateCategory" to category.take(60),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deletePrompt(promptId: String): Result<Unit> {
        val cleanId = sanitizeDocId(promptId)
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/savedPrompts/$cleanId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("savedPrompts").document(cleanId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun logError(item: NovaErrorItem): Result<Unit> {
        val docId = sanitizeDocId(item.id.ifBlank { "err_${System.currentTimeMillis()}" })
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/errorLogs/$docId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("errorLogs").document(docId)
            docPath = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "title" to item.title.ifBlank { "Application Error" }.take(200),
                    "category" to item.category.label.take(60),
                    "stage" to item.stage.ifBlank { "Runtime" }.take(100),
                    "httpStatus" to item.httpStatus.coerceIn(0, 999).toLong(),
                    "modelName" to item.modelName.take(100),
                    "explanation" to item.explanation.ifBlank { "No details provided." }.take(2000),
                    "technicalDetails" to item.technicalDetails.take(12000),
                    "suggestedResolution" to item.suggestedResolution.take(2000),
                    "timestampLabel" to item.timestampLabel.ifBlank { "Just now" }.take(64),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun clearErrors(): Result<Unit> {
        var colPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/errorLogs"
        return try {
            val uid = requireUserId()
            val colRef = db.collection("users").document(uid).collection("errorLogs")
            colPath = colRef.path
            val snap = colRef.get().await()
            for (doc in snap.documents) {
                doc.reference.delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, colPath)
            Result.failure(e)
        }
    }

    suspend fun recordAiMetric(success: Boolean): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/metrics/summary"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("metrics").document("summary")
            docPath = docRef.path
            val snap = docRef.get().await()
            if (snap.exists()) {
                val updates = mutableMapOf<String, Any>(
                    "aiRequests" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (success) {
                    updates["successfulGenerations"] = FieldValue.increment(1L)
                } else {
                    updates["failedGenerations"] = FieldValue.increment(1L)
                }
                docRef.update(updates).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "aiRequests" to 1L,
                        "successfulGenerations" to if (success) 1L else 0L,
                        "failedGenerations" to if (success) 0L else 1L,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }
}
