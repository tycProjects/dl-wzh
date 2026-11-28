package com.example.data.repository

import android.content.Context
import android.util.Base64
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.media.MediaProcessor
import com.example.data.model.AlbumInvite
import com.example.data.model.AlbumItem
import com.example.data.model.AudienceType
import com.example.data.model.ChatMessage
import com.example.data.model.Conversation
import com.example.data.model.Friendship
import com.example.data.model.MediaKind
import com.example.data.model.NotificationItem
import com.example.data.model.NotificationKind
import com.example.data.model.Post
import com.example.data.model.PostComment
import com.example.data.model.PostReaction
import com.example.data.model.PublicProfile
import com.example.data.model.ReactionType
import com.example.data.model.SharedAlbum
import com.example.data.model.SharedInboxItem
import com.example.data.model.Story
import com.example.data.model.UserAccount
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.TimeoutException

enum class AlbumInviteError {
    INVALID_CODE,
    NOT_FOUND,
    INACTIVE,
    PASSWORD_REQUIRED,
    WRONG_PASSWORD_OR_DISABLED,
    TIMEOUT
}

class AlbumInviteException(
    val reason: AlbumInviteError,
    override val message: String
) : Exception(message)

class SocialRepository(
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

    private fun <T> Flow<T>.guardFirestoreErrors(uid: String, op: OperationType, path: String): Flow<T> =
        this.catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val toLog = firestoreError ?: (error as? Exception)
            if (toLog != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(toLog, op, path)
            }
            throw error
        }

    // --- POSTS & FEED ---

    fun observeVisiblePosts(uid: String): Flow<List<Post>> {
        val publicFlow = db.collection("posts")
            .whereEqualTo("audience", AudienceType.PUBLIC.name)
            .snapshots()
            .map { snap -> snap.toObjects(Post::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .guardFirestoreErrors(uid, OperationType.LIST, "posts[public]")

        val circleFlow = db.collection("posts")
            .whereArrayContains("allowedUids", uid)
            .snapshots()
            .map { snap -> snap.toObjects(Post::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .guardFirestoreErrors(uid, OperationType.LIST, "posts[allowed]")

        return combine(publicFlow, circleFlow) { pub, circle ->
            (pub + circle)
                .distinctBy { it.id }
                .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
        }
    }

    // --- UNCOMPRESSED ORIGINAL PHOTO STORAGE ---

    suspend fun uploadOriginalMediaAsset(
        payload: MediaProcessor.OriginalPhotoPayload,
        audience: AudienceType,
        allowedUids: List<String>,
        albumId: String? = null,
        onProgress: (Float) -> Unit = {}
    ): Result<String> {
        var docPath = "original_media"
        var createdAssetRef: DocumentReference? = null
        return try {
            val uid = requireUserId()
            val finalAllowed = when (audience) {
                AudienceType.PUBLIC, AudienceType.PRIVATE ->
                    (listOf(uid) + allowedUids).distinct().take(250)
                AudienceType.FRIENDS, AudienceType.SPECIFIC ->
                    (listOf(uid) + allowedUids).distinct().take(250)
            }
            val assetRef = db.collection("original_media").document()
            docPath = assetRef.path
            val rawMeta = mutableMapOf<String, Any>(
                "ownerId" to uid,
                "audience" to audience.name,
                "allowedUids" to finalAllowed,
                "mimeType" to payload.mimeType.take(60),
                "byteSize" to payload.byteSize,
                "chunkCount" to payload.base64Chunks.size.toLong(),
                "createdAt" to FieldValue.serverTimestamp()
            )
            if (!albumId.isNullOrBlank()) {
                rawMeta["albumId"] = albumId
            }
            withTimeout(20_000L) {
                assetRef.set(rawMeta).await()
            }
            createdAssetRef = assetRef

            val total = payload.base64Chunks.size.coerceAtLeast(1)
            val indexedChunks = payload.base64Chunks.mapIndexed { idx, chunkB64 -> idx to chunkB64 }
            var uploadedCount = 0
            for (group in indexedChunks.chunked(8)) {
                val batch = db.batch()
                for ((idx, chunkB64) in group) {
                    batch.set(
                        assetRef.collection("chunks").document("chunk_$idx"),
                        mapOf(
                            "index" to idx.toLong(),
                            "data" to chunkB64
                        )
                    )
                }
                withTimeout(30_000L) {
                    batch.commit().await()
                }
                uploadedCount += group.size
                onProgress(uploadedCount.toFloat() / total.toFloat())
            }
            Result.success(assetRef.id)
        } catch (e: TimeoutCancellationException) {
            cleanupPartialOriginalMedia(createdAssetRef)
            val timeoutErr = TimeoutException("Upload timed out. Please check your connection and retry.")
            handleFirestoreError(timeoutErr, OperationType.CREATE, docPath)
            Result.failure(timeoutErr)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            cleanupPartialOriginalMedia(createdAssetRef)
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    private suspend fun cleanupPartialOriginalMedia(assetRef: DocumentReference?) {
        if (assetRef == null) return
        withContext(NonCancellable) {
            withTimeoutOrNull(8_000L) {
                try {
                    val chunksSnap = assetRef.collection("chunks").get().await()
                    val batch = db.batch()
                    chunksSnap.documents.forEach { batch.delete(it.reference) }
                    batch.delete(assetRef)
                    batch.commit().await()
                } catch (_: Exception) {
                }
            }
        }
    }

    suspend fun deleteOriginalMediaAsset(assetId: String) {
        if (assetId.isBlank()) return
        try {
            requireUserId()
            val assetRef = db.collection("original_media").document(assetId)
            val chunksSnap = assetRef.collection("chunks").get().await()
            val batch = db.batch()
            chunksSnap.documents.forEach { batch.delete(it.reference) }
            batch.delete(assetRef)
            batch.commit().await()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        }
    }

    suspend fun resolveOriginalMediaFile(context: Context, assetId: String): File? {
        if (assetId.isBlank()) return null
        return try {
            requireUserId()
            val cacheDir = File(context.cacheDir, "memora_hd_cache").apply { mkdirs() }
            cacheDir.listFiles()?.firstOrNull {
                it.nameWithoutExtension == assetId && it.length() > 0L
            }?.let { return it }

            val assetRef = db.collection("original_media").document(assetId)
            val metaSnap = assetRef.get().await()
            if (!metaSnap.exists()) return null
            val mime = metaSnap.getString("mimeType").orEmpty().lowercase()
            val ext = when {
                mime.contains("png") -> ".png"
                mime.contains("webp") -> ".webp"
                else -> ".jpg"
            }

            val chunksSnap = assetRef.collection("chunks").get().await()
            val orderedChunks = chunksSnap.documents
                .mapNotNull { doc ->
                    val idx = (doc.get("index") as? Number)?.toLong() ?: return@mapNotNull null
                    val data = doc.getString("data") ?: return@mapNotNull null
                    idx to data
                }
                .sortedBy { it.first }
            if (orderedChunks.isEmpty()) return null

            val targetFile = File(cacheDir, "$assetId$ext")
            withContext(Dispatchers.IO) {
                val out = ByteArrayOutputStream()
                orderedChunks.forEach { (_, b64) ->
                    out.write(Base64.decode(b64, Base64.DEFAULT))
                }
                val tempFile = File(cacheDir, "$assetId.tmp")
                tempFile.writeBytes(out.toByteArray())
                tempFile.renameTo(targetFile)
            }
            targetFile.takeIf { it.exists() && it.length() > 0L }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    suspend fun createPost(
        author: UserAccount,
        caption: String,
        hashtags: List<String>,
        location: String,
        mediaTypes: List<String>,
        mediaDataList: List<String>,
        mediaLocalUris: List<String>,
        mediaFilters: List<String>,
        mediaRotations: List<Long>,
        mediaOriginalIds: List<String> = emptyList(),
        audience: AudienceType,
        allowedFriendUids: List<String>
    ): Result<String> {
        var docPath = "posts"
        return try {
            val uid = requireUserId()
            require(mediaTypes.isNotEmpty() && mediaTypes.size == mediaDataList.size) {
                "At least one media item is required"
            }
            val finalAllowed = when (audience) {
                AudienceType.PUBLIC -> listOf(uid)
                AudienceType.PRIVATE -> listOf(uid)
                AudienceType.FRIENDS, AudienceType.SPECIFIC ->
                    (listOf(uid) + allowedFriendUids).distinct().take(250)
            }

            val docRef = db.collection("posts").document()
            docPath = docRef.path
            val rawPayload = mapOf(
                "authorId" to uid,
                "authorName" to author.displayName.take(50),
                "authorHandle" to author.username,
                "authorAvatar" to author.avatarData.takeIf { it.isNotBlank() },
                "caption" to caption.trim().take(1000),
                "hashtags" to hashtags.take(20),
                "location" to location.trim().take(100).takeIf { it.isNotBlank() },
                "mediaTypes" to mediaTypes.take(8),
                "mediaDataList" to mediaDataList.take(8),
                "mediaLocalUris" to mediaLocalUris.take(8),
                "mediaFilters" to mediaFilters.take(8),
                "mediaRotations" to mediaRotations.take(8),
                "mediaOriginalIds" to mediaOriginalIds.take(8).takeIf { it.isNotEmpty() },
                "audience" to audience.name,
                "allowedUids" to finalAllowed,
                "likeCount" to 0L,
                "commentCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            @Suppress("UNCHECKED_CAST")
            val payload = rawPayload.filterValues { it != null } as Map<String, Any>
            withTimeout(25_000L) {
                docRef.set(payload).await()
            }
            Result.success(docRef.id)
        } catch (e: TimeoutCancellationException) {
            val timeoutErr = TimeoutException("Upload timed out. Please check your connection and retry.")
            handleFirestoreError(timeoutErr, OperationType.CREATE, docPath)
            Result.failure(timeoutErr)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deletePost(postId: String): Result<Unit> {
        val docPath = "posts/$postId"
        return try {
            requireUserId()
            val postRef = db.collection("posts").document(postId)
            val snap = postRef.get().await()
            val originalIds = (snap.get("mediaOriginalIds") as? List<*>)
                ?.filterIsInstance<String>()
                .orEmpty()
            postRef.delete().await()
            originalIds.forEach { deleteOriginalMediaAsset(it) }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deletePostPhotoAt(post: Post, photoIndex: Int): Result<Unit> {
        if (post.mediaDataList.size <= 1) {
            return deletePost(post.id)
        }
        val docPath = "posts/${post.id}"
        return try {
            requireUserId()
            require(photoIndex in post.mediaDataList.indices) { "Invalid photo index" }
            val count = post.mediaDataList.size
            val types = List(count) { i -> post.mediaTypes.getOrNull(i) ?: MediaKind.PHOTO.name }
                .filterIndexed { i, _ -> i != photoIndex }
            val data = post.mediaDataList.filterIndexed { i, _ -> i != photoIndex }
            val localUris = List(count) { i -> post.mediaLocalUris.getOrNull(i).orEmpty() }
                .filterIndexed { i, _ -> i != photoIndex }
            val filters = List(count) { i -> post.mediaFilters.getOrNull(i) ?: "ORIGINAL" }
                .filterIndexed { i, _ -> i != photoIndex }
            val rotations = List(count) { i -> post.mediaRotations.getOrNull(i) ?: 0L }
                .filterIndexed { i, _ -> i != photoIndex }
            val removedOrigId = post.mediaOriginalIds.getOrNull(photoIndex).orEmpty()
            val updates = mutableMapOf<String, Any>(
                "mediaTypes" to types,
                "mediaDataList" to data,
                "mediaLocalUris" to localUris,
                "mediaFilters" to filters,
                "mediaRotations" to rotations,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (post.mediaOriginalIds.isNotEmpty()) {
                updates["mediaOriginalIds"] = List(count) { i -> post.mediaOriginalIds.getOrNull(i).orEmpty() }
                    .filterIndexed { i, _ -> i != photoIndex }
            }
            db.collection("posts").document(post.id).update(updates).await()
            if (removedOrigId.isNotBlank()) {
                deleteOriginalMediaAsset(removedOrigId)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // --- REACTIONS & COMMENTS ---

    fun observePostReactions(post: Post, uid: String): Flow<List<PostReaction>> {
        val col = db.collection("posts").document(post.id).collection("reactions")
        val query: Query = when {
            post.audience == AudienceType.PUBLIC.name -> col.whereEqualTo("audience", AudienceType.PUBLIC.name)
            post.authorId == uid -> col.whereEqualTo("postAuthorId", uid)
            else -> col.whereArrayContains("allowedUids", uid)
        }
        return query.snapshots()
            .map { snap -> snap.toObjects(PostReaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .guardFirestoreErrors(uid, OperationType.LIST, "posts/${post.id}/reactions")
    }

    suspend fun toggleReaction(
        post: Post,
        reactionType: ReactionType,
        actor: UserAccount
    ): Result<Unit> {
        val path = "posts/${post.id}/reactions"
        return try {
            val uid = requireUserId()
            val postRef = db.collection("posts").document(post.id)
            val reactRef = postRef.collection("reactions").document(uid)
            val existing = reactRef.get().await()

            val batch = db.batch()
            if (existing.exists()) {
                val currentType = existing.getString("reaction")
                if (currentType == reactionType.name) {
                    batch.delete(reactRef)
                    val newCount = (post.likeCount - 1L).coerceAtLeast(0L)
                    batch.update(postRef, mapOf("likeCount" to newCount, "updatedAt" to FieldValue.serverTimestamp()))
                } else {
                    batch.update(
                        reactRef,
                        mapOf(
                            "reaction" to reactionType.name,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            } else {
                val payload = mapOf(
                    "userId" to uid,
                    "postAuthorId" to post.authorId,
                    "audience" to post.audience,
                    "allowedUids" to post.allowedUids,
                    "reaction" to reactionType.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                batch.set(reactRef, payload)
                batch.update(
                    postRef,
                    mapOf(
                        "likeCount" to FieldValue.increment(1),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                if (post.authorId != uid) {
                    enqueueNotificationInBatch(
                        batch = batch,
                        recipientId = post.authorId,
                        actor = actor,
                        type = NotificationKind.LIKE,
                        targetId = post.id,
                        previewText = post.caption.take(80)
                    )
                }
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeComments(post: Post, uid: String): Flow<List<PostComment>> {
        val col = db.collection("posts").document(post.id).collection("comments")
        val query: Query = when {
            post.audience == AudienceType.PUBLIC.name -> col.whereEqualTo("audience", AudienceType.PUBLIC.name)
            post.authorId == uid -> col.whereEqualTo("postAuthorId", uid)
            else -> col.whereArrayContains("allowedUids", uid)
        }
        return query.snapshots()
            .map { snap ->
                snap.toObjects(PostComment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.createdAt ?: Timestamp(0, 0) }
            }
            .guardFirestoreErrors(uid, OperationType.LIST, "posts/${post.id}/comments")
    }

    suspend fun addComment(
        post: Post,
        author: UserAccount,
        text: String,
        parentCommentId: String?,
        mentionedUids: List<String>
    ): Result<Unit> {
        val path = "posts/${post.id}/comments"
        return try {
            val uid = requireUserId()
            val cleanText = text.trim().take(500)
            require(cleanText.isNotBlank()) { "Comment cannot be empty" }

            val mentions = Regex("@([a-z0-9_.]{3,24})").findAll(cleanText.lowercase())
                .map { it.groupValues[1] }
                .distinct()
                .take(15)
                .toList()

            val postRef = db.collection("posts").document(post.id)
            val commentRef = postRef.collection("comments").document()
            val rawPayload = mapOf(
                "authorId" to uid,
                "authorName" to author.displayName.take(50),
                "authorHandle" to author.username,
                "authorAvatar" to author.avatarData.takeIf { it.isNotBlank() },
                "postAuthorId" to post.authorId,
                "audience" to post.audience,
                "allowedUids" to post.allowedUids,
                "text" to cleanText,
                "parentCommentId" to parentCommentId?.takeIf { it.isNotBlank() },
                "mentions" to mentions,
                "createdAt" to FieldValue.serverTimestamp()
            )
            @Suppress("UNCHECKED_CAST")
            val payload = rawPayload.filterValues { it != null } as Map<String, Any>

            val batch = db.batch()
            batch.set(commentRef, payload)
            batch.update(
                postRef,
                mapOf(
                    "commentCount" to FieldValue.increment(1),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (post.authorId != uid) {
                enqueueNotificationInBatch(
                    batch = batch,
                    recipientId = post.authorId,
                    actor = author,
                    type = NotificationKind.COMMENT,
                    targetId = post.id,
                    previewText = cleanText.take(120)
                )
            }
            mentionedUids.distinct().filter { it != uid && it != post.authorId }.take(5).forEach { mUid ->
                enqueueNotificationInBatch(
                    batch = batch,
                    recipientId = mUid,
                    actor = author,
                    type = NotificationKind.MENTION,
                    targetId = post.id,
                    previewText = cleanText.take(120)
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- STORIES (24H) ---

    fun observeActiveStories(uid: String): Flow<List<Story>> {
        val publicFlow = db.collection("stories")
            .whereEqualTo("audience", AudienceType.PUBLIC.name)
            .snapshots()
            .map { snap -> snap.toObjects(Story::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .guardFirestoreErrors(uid, OperationType.LIST, "stories[public]")

        val circleFlow = db.collection("stories")
            .whereArrayContains("allowedUids", uid)
            .snapshots()
            .map { snap -> snap.toObjects(Story::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .guardFirestoreErrors(uid, OperationType.LIST, "stories[allowed]")

        return combine(publicFlow, circleFlow) { pub, circle ->
            val now = System.currentTimeMillis()
            (pub + circle)
                .distinctBy { it.id }
                .filter { it.expiresAtMillis > now }
                .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
        }
    }

    suspend fun createStory(
        author: UserAccount,
        mediaKind: MediaKind,
        mediaData: String,
        mediaLocalUri: String?,
        originalMediaId: String? = null,
        caption: String,
        audience: AudienceType,
        allowedFriendUids: List<String>
    ): Result<Unit> {
        var path = "stories"
        return try {
            val uid = requireUserId()
            val finalAllowed = when (audience) {
                AudienceType.PUBLIC -> listOf(uid)
                AudienceType.PRIVATE -> listOf(uid)
                AudienceType.FRIENDS, AudienceType.SPECIFIC ->
                    (listOf(uid) + allowedFriendUids).distinct().take(250)
            }
            val docRef = db.collection("stories").document()
            path = docRef.path
            val expires = System.currentTimeMillis() + 24L * 60L * 60L * 1000L
            val rawPayload = mapOf(
                "authorId" to uid,
                "authorName" to author.displayName.take(50),
                "authorHandle" to author.username,
                "authorAvatar" to author.avatarData.takeIf { it.isNotBlank() },
                "mediaType" to mediaKind.name,
                "mediaData" to mediaData,
                "mediaLocalUri" to mediaLocalUri?.take(500)?.takeIf { it.isNotBlank() },
                "originalMediaId" to originalMediaId?.takeIf { it.isNotBlank() },
                "caption" to caption.trim().take(200).takeIf { it.isNotBlank() },
                "audience" to audience.name,
                "allowedUids" to finalAllowed,
                "createdAt" to FieldValue.serverTimestamp(),
                "expiresAtMillis" to expires
            )
            @Suppress("UNCHECKED_CAST")
            val payload = rawPayload.filterValues { it != null } as Map<String, Any>
            withTimeout(25_000L) {
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: TimeoutCancellationException) {
            val timeoutErr = TimeoutException("Upload timed out. Please check your connection and retry.")
            handleFirestoreError(timeoutErr, OperationType.CREATE, path)
            Result.failure(timeoutErr)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- SAVED POSTS ---

    fun observeSavedPostIds(uid: String): Flow<Set<String>> =
        db.collection("users").document(uid).collection("saved")
            .snapshots()
            .map { snap -> snap.documents.map { it.id }.toSet() }
            .guardFirestoreErrors(uid, OperationType.LIST, "users/$uid/saved")

    suspend fun toggleSavePost(postId: String, currentlySaved: Boolean): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("saved").document(postId)
            path = ref.path
            if (currentlySaved) {
                ref.delete().await()
            } else {
                ref.set(mapOf("postId" to postId, "createdAt" to FieldValue.serverTimestamp())).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- SHARED WITH ME & SHARE ---

    fun observeSharedInbox(uid: String): Flow<List<SharedInboxItem>> =
        db.collection("users").document(uid).collection("shared_inbox")
            .snapshots()
            .map { snap ->
                snap.toObjects(SharedInboxItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .guardFirestoreErrors(uid, OperationType.LIST, "users/$uid/shared_inbox")

    suspend fun sharePostToFriend(
        recipientUid: String,
        post: Post,
        note: String,
        sender: UserAccount
    ): Result<Unit> {
        val path = "users/$recipientUid/shared_inbox"
        return try {
            val uid = requireUserId()
            val shareRef = db.collection("users").document(recipientUid)
                .collection("shared_inbox").document()
            val rawPayload = mapOf(
                "recipientId" to recipientUid,
                "senderId" to uid,
                "senderName" to sender.displayName.take(50),
                "senderHandle" to sender.username,
                "postId" to post.id,
                "postCaption" to post.caption.take(250).takeIf { it.isNotBlank() },
                "postThumb" to post.mediaDataList.firstOrNull()?.takeIf { it.isNotBlank() },
                "note" to note.trim().take(200).takeIf { it.isNotBlank() },
                "createdAt" to FieldValue.serverTimestamp()
            )
            @Suppress("UNCHECKED_CAST")
            val payload = rawPayload.filterValues { it != null } as Map<String, Any>

            val batch = db.batch()
            batch.set(shareRef, payload)
            if (recipientUid != uid) {
                enqueueNotificationInBatch(
                    batch = batch,
                    recipientId = recipientUid,
                    actor = sender,
                    type = NotificationKind.SHARED_POST,
                    targetId = post.id,
                    previewText = note.trim().ifBlank { post.caption }.take(100)
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- PUBLIC PROFILES & FRIENDSHIPS ---

    fun observeDiscoverableProfiles(uid: String): Flow<List<PublicProfile>> =
        db.collection("public_profiles")
            .whereEqualTo("discoverable", true)
            .snapshots()
            .map { snap -> snap.toObjects(PublicProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .guardFirestoreErrors(uid, OperationType.LIST, "public_profiles")

    fun observeFriendships(uid: String): Flow<List<Friendship>> =
        db.collection("friendships")
            .whereArrayContains("uids", uid)
            .snapshots()
            .map { snap -> snap.toObjects(Friendship::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .guardFirestoreErrors(uid, OperationType.LIST, "friendships")

    private fun pairId(a: String, b: String): Pair<String, List<String>> {
        val sorted = listOf(a, b).sorted()
        return "${sorted[0]}_${sorted[1]}" to sorted
    }

    suspend fun sendFriendRequest(targetUid: String, sender: UserAccount): Result<Unit> {
        var path = "friendships"
        return try {
            val uid = requireUserId()
            require(targetUid != uid) { "Cannot add yourself" }
            val (id, sortedUids) = pairId(uid, targetUid)
            val ref = db.collection("friendships").document(id)
            path = ref.path
            val batch = db.batch()
            batch.set(
                ref,
                mapOf(
                    "uids" to sortedUids,
                    "requesterId" to uid,
                    "recipientId" to targetUid,
                    "status" to "PENDING",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            enqueueNotificationInBatch(
                batch = batch,
                recipientId = targetUid,
                actor = sender,
                type = NotificationKind.FRIEND_REQUEST,
                targetId = id,
                previewText = "@${sender.username}"
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun acceptFriendRequest(friendship: Friendship, acceptor: UserAccount): Result<Unit> {
        val path = "friendships/${friendship.id}"
        return try {
            val uid = requireUserId()
            val ref = db.collection("friendships").document(friendship.id)
            val batch = db.batch()
            batch.update(
                ref,
                mapOf(
                    "status" to "ACCEPTED",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (friendship.requesterId != uid) {
                enqueueNotificationInBatch(
                    batch = batch,
                    recipientId = friendship.requesterId,
                    actor = acceptor,
                    type = NotificationKind.FRIEND_ACCEPTED,
                    targetId = friendship.id,
                    previewText = "@${acceptor.username}"
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun removeFriendship(friendshipId: String): Result<Unit> {
        val path = "friendships/$friendshipId"
        return try {
            requireUserId()
            db.collection("friendships").document(friendshipId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun blockUser(targetUid: String): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val userRef = db.collection("users").document(uid)
            path = userRef.path
            userRef.update(
                mapOf(
                    "blockedUids" to FieldValue.arrayUnion(targetUid),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            val (pairId, _) = pairId(uid, targetUid)
            val friendRef = db.collection("friendships").document(pairId)
            val snap = friendRef.get().await()
            if (snap.exists()) {
                friendRef.delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun unblockUser(targetUid: String): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val userRef = db.collection("users").document(uid)
            path = userRef.path
            userRef.update(
                mapOf(
                    "blockedUids" to FieldValue.arrayRemove(targetUid),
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

    suspend fun reportUser(targetUid: String, reason: String): Result<Unit> {
        var path = "reports"
        return try {
            val uid = requireUserId()
            val ref = db.collection("reports").document()
            path = ref.path
            ref.set(
                mapOf(
                    "reporterId" to uid,
                    "targetUid" to targetUid,
                    "reason" to reason.trim().take(300).ifBlank { "Inappropriate behavior" },
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- SHARED ALBUMS ---

    fun observeSharedAlbums(uid: String): Flow<List<SharedAlbum>> =
        db.collection("albums")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(SharedAlbum::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
            }
            .guardFirestoreErrors(uid, OperationType.LIST, "albums")

    suspend fun createSharedAlbum(
        title: String,
        description: String,
        invitedFriendUids: List<String>
    ): Result<String> {
        var path = "albums"
        return try {
            val uid = requireUserId()
            val members = (listOf(uid) + invitedFriendUids).distinct().take(50)
            val ref = db.collection("albums").document()
            path = ref.path
            val rawPayload = mapOf(
                "ownerId" to uid,
                "title" to title.trim().take(60),
                "description" to description.trim().take(200).takeIf { it.isNotBlank() },
                "memberUids" to members,
                "itemCount" to 0L,
                "inviteCode" to "",
                "inviteEnabled" to false,
                "passwordProtected" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            @Suppress("UNCHECKED_CAST")
            val payload = rawPayload.filterValues { it != null } as Map<String, Any>
            withTimeout(20_000L) {
                ref.set(payload).await()
            }
            Result.success(ref.id)
        } catch (e: TimeoutCancellationException) {
            val timeoutErr = TimeoutException("Request timed out. Please check your connection and retry.")
            handleFirestoreError(timeoutErr, OperationType.CREATE, path)
            Result.failure(timeoutErr)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeAlbumItems(albumId: String, uid: String): Flow<List<AlbumItem>> =
        db.collection("albums").document(albumId).collection("items")
            .snapshots()
            .map { snap ->
                snap.toObjects(AlbumItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .guardFirestoreErrors(uid, OperationType.LIST, "albums/$albumId/items")

    suspend fun addAlbumItem(
        album: SharedAlbum,
        uploader: UserAccount,
        mediaKind: MediaKind,
        mediaData: String,
        mediaLocalUri: String?,
        originalMediaId: String? = null,
        caption: String
    ): Result<Unit> {
        val path = "albums/${album.id}/items"
        return try {
            val uid = requireUserId()
            val albumRef = db.collection("albums").document(album.id)
            val itemRef = albumRef.collection("items").document()
            val rawPayload = mapOf(
                "albumId" to album.id,
                "uploaderId" to uid,
                "uploaderName" to uploader.displayName.take(50),
                "memberUids" to album.memberUids,
                "mediaType" to mediaKind.name,
                "mediaData" to mediaData,
                "mediaLocalUri" to mediaLocalUri?.take(500)?.takeIf { it.isNotBlank() },
                "originalMediaId" to originalMediaId?.takeIf { it.isNotBlank() },
                "caption" to caption.trim().take(200).takeIf { it.isNotBlank() },
                "createdAt" to FieldValue.serverTimestamp()
            )
            @Suppress("UNCHECKED_CAST")
            val payload = rawPayload.filterValues { it != null } as Map<String, Any>

            val batch = db.batch()
            batch.set(itemRef, payload)
            val albumUpdates = mutableMapOf<String, Any>(
                "itemCount" to FieldValue.increment(1),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (album.coverData.isBlank()) {
                albumUpdates["coverData"] = mediaData
            }
            batch.update(albumRef, albumUpdates)
            album.memberUids.filter { it != uid }.take(10).forEach { memberUid ->
                enqueueNotificationInBatch(
                    batch = batch,
                    recipientId = memberUid,
                    actor = uploader,
                    type = NotificationKind.ALBUM_ADD,
                    targetId = album.id,
                    previewText = album.title
                )
            }
            withTimeout(25_000L) {
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: TimeoutCancellationException) {
            val timeoutErr = TimeoutException("Upload timed out. Please check your connection and retry.")
            handleFirestoreError(timeoutErr, OperationType.CREATE, path)
            Result.failure(timeoutErr)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- SHARED ALBUM INVITES & JOIN ---

    fun extractInviteCode(rawInput: String): String {
        val trimmed = rawInput.trim()
        if (trimmed.isBlank()) return ""
        val uriMatch = Regex("""album/([A-Za-z0-9]{6,16})""", RegexOption.IGNORE_CASE)
            .find(trimmed)
        if (uriMatch != null) {
            return uriMatch.groupValues[1].uppercase()
        }
        val queryMatch = Regex("""[?&]code=([A-Za-z0-9]{6,16})""", RegexOption.IGNORE_CASE)
            .find(trimmed)
        if (queryMatch != null) {
            return queryMatch.groupValues[1].uppercase()
        }
        val cleaned = trimmed.uppercase().replace(Regex("[^A-Z0-9]"), "")
        return if (cleaned.length in 6..16) cleaned else ""
    }

    fun buildInviteLink(inviteCode: String): String =
        if (inviteCode.isBlank()) "" else "https://memoravien.app/album/$inviteCode"

    private fun generateRandomInviteCode(): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val rng = SecureRandom()
        return buildString(8) {
            append("MV")
            repeat(6) {
                append(alphabet[rng.nextInt(alphabet.length)])
            }
        }
    }

    private fun hashAlbumPassword(albumId: String, password: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("$albumId:$password".toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    suspend fun ensureAlbumInvite(album: SharedAlbum): Result<String> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        if (album.ownerId != uid) {
            return Result.success(album.inviteCode)
        }
        if (album.inviteCode.isNotBlank() && album.inviteEnabled) {
            val path = "album_invites/${album.inviteCode}"
            return try {
                val inviteRef = db.collection("album_invites").document(album.inviteCode)
                val snap = withTimeout(12_000L) { inviteRef.get().await() }
                if (!snap.exists() || snap.getBoolean("active") != true) {
                    withTimeout(15_000L) {
                        inviteRef.set(
                            mapOf(
                                "inviteCode" to album.inviteCode,
                                "albumId" to album.id,
                                "albumTitle" to album.title.take(60),
                                "ownerId" to uid,
                                "passwordProtected" to album.passwordProtected,
                                "active" to true,
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                }
                Result.success(album.inviteCode)
            } catch (e: TimeoutCancellationException) {
                Result.failure(AlbumInviteException(AlbumInviteError.TIMEOUT, "Request timed out."))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.WRITE, path)
                Result.failure(e)
            }
        }
        return updateAlbumInviteSettings(
            album = album,
            inviteEnabled = true,
            newPassword = null,
            clearPassword = false,
            regenerateCode = album.inviteCode.isBlank()
        )
    }

    suspend fun updateAlbumInviteSettings(
        album: SharedAlbum,
        inviteEnabled: Boolean,
        newPassword: String?,
        clearPassword: Boolean,
        regenerateCode: Boolean
    ): Result<String> {
        val path = "albums/${album.id}"
        return try {
            val uid = requireUserId()
            require(album.ownerId == uid) { "Only the album owner can manage invite settings." }

            val oldCode = album.inviteCode
            val targetCode = if (regenerateCode || oldCode.isBlank()) {
                generateRandomInviteCode()
            } else {
                oldCode
            }

            val trimmedNewPassword = newPassword?.trim().orEmpty()
            val albumUpdates = mutableMapOf<String, Any>(
                "inviteCode" to targetCode,
                "inviteEnabled" to inviteEnabled,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val nextPasswordProtected: Boolean
            when {
                clearPassword -> {
                    nextPasswordProtected = false
                    albumUpdates["passwordProtected"] = false
                    albumUpdates["passwordHash"] = ""
                }
                trimmedNewPassword.isNotEmpty() -> {
                    nextPasswordProtected = true
                    albumUpdates["passwordProtected"] = true
                    albumUpdates["passwordHash"] = hashAlbumPassword(album.id, trimmedNewPassword)
                }
                else -> {
                    nextPasswordProtected = album.passwordProtected
                }
            }

            val batch = db.batch()
            val albumRef = db.collection("albums").document(album.id)
            batch.update(albumRef, albumUpdates)

            val newInviteRef = db.collection("album_invites").document(targetCode)
            if (oldCode.isNotBlank() && oldCode != targetCode) {
                batch.delete(db.collection("album_invites").document(oldCode))
            }
            val existingInviteSnap = withTimeout(12_000L) { newInviteRef.get().await() }
            if (existingInviteSnap.exists()) {
                batch.update(
                    newInviteRef,
                    mapOf(
                        "albumTitle" to album.title.take(60),
                        "passwordProtected" to nextPasswordProtected,
                        "active" to inviteEnabled,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.set(
                    newInviteRef,
                    mapOf(
                        "inviteCode" to targetCode,
                        "albumId" to album.id,
                        "albumTitle" to album.title.take(60),
                        "ownerId" to uid,
                        "passwordProtected" to nextPasswordProtected,
                        "active" to inviteEnabled,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            withTimeout(20_000L) {
                batch.commit().await()
            }
            Result.success(targetCode)
        } catch (e: TimeoutCancellationException) {
            val err = AlbumInviteException(AlbumInviteError.TIMEOUT, "Request timed out.")
            handleFirestoreError(err, OperationType.UPDATE, path)
            Result.failure(err)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun lookupAlbumInvite(rawInput: String): Result<AlbumInvite?> {
        val code = extractInviteCode(rawInput)
        if (code.isBlank()) {
            return Result.failure(AlbumInviteException(AlbumInviteError.INVALID_CODE, "Invalid invite code or link."))
        }
        val path = "album_invites/$code"
        return try {
            requireUserId()
            val snap = withTimeout(15_000L) {
                db.collection("album_invites").document(code).get().await()
            }
            if (!snap.exists()) {
                return Result.failure(AlbumInviteException(AlbumInviteError.NOT_FOUND, "Invite code not found."))
            }
            val invite = snap.toObject(AlbumInvite::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.failure(AlbumInviteException(AlbumInviteError.NOT_FOUND, "Invite code not found."))
            if (!invite.active) {
                return Result.failure(AlbumInviteException(AlbumInviteError.INACTIVE, "This album invite is disabled."))
            }
            Result.success(invite)
        } catch (e: TimeoutCancellationException) {
            val err = AlbumInviteException(AlbumInviteError.TIMEOUT, "Request timed out.")
            handleFirestoreError(err, OperationType.GET, path)
            Result.failure(err)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun joinAlbumWithInvite(rawInput: String, password: String): Result<String> {
        val lookupRes = lookupAlbumInvite(rawInput)
        val invite = lookupRes.getOrNull() ?: return Result.failure(
            lookupRes.exceptionOrNull() ?: AlbumInviteException(AlbumInviteError.NOT_FOUND, "Invite not found.")
        )
        val path = "albums/${invite.albumId}"
        return try {
            val uid = requireUserId()
            val memberAlbumsSnap = withTimeout(12_000L) {
                db.collection("albums").whereArrayContains("memberUids", uid).get().await()
            }
            if (memberAlbumsSnap.documents.any { it.id == invite.albumId }) {
                return Result.success(invite.albumId)
            }
            val cleanPass = password.trim()
            if (invite.passwordProtected && cleanPass.isEmpty()) {
                return Result.failure(
                    AlbumInviteException(AlbumInviteError.PASSWORD_REQUIRED, "Password required for this album.")
                )
            }
            val updates = mutableMapOf<String, Any>(
                "memberUids" to FieldValue.arrayUnion(uid),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (invite.passwordProtected) {
                updates["lastJoinHash"] = hashAlbumPassword(invite.albumId, cleanPass)
            }
            withTimeout(20_000L) {
                db.collection("albums").document(invite.albumId).update(updates).await()
            }
            Result.success(invite.albumId)
        } catch (e: TimeoutCancellationException) {
            val err = AlbumInviteException(AlbumInviteError.TIMEOUT, "Request timed out.")
            handleFirestoreError(err, OperationType.UPDATE, path)
            Result.failure(err)
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFirestoreException) {
            if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                val reason = if (invite.passwordProtected) {
                    AlbumInviteError.WRONG_PASSWORD_OR_DISABLED
                } else {
                    AlbumInviteError.INACTIVE
                }
                return Result.failure(AlbumInviteException(reason, e.localizedMessage ?: "Permission denied"))
            }
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAlbumItem(album: SharedAlbum, item: AlbumItem): Result<Unit> {
        val path = "albums/${album.id}/items/${item.id}"
        return try {
            requireUserId()
            val albumRef = db.collection("albums").document(album.id)
            val albumSnap = albumRef.get().await()
            val currentCount = albumSnap.getLong("itemCount") ?: album.itemCount
            val nextCount = (currentCount - 1L).coerceAtLeast(0L)
            val itemRef = albumRef.collection("items").document(item.id)

            val batch = db.batch()
            batch.delete(itemRef)
            val albumUpdates = mutableMapOf<String, Any>(
                "itemCount" to nextCount,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (album.coverData == item.mediaData) {
                albumUpdates["coverData"] = ""
            }
            batch.update(albumRef, albumUpdates)
            batch.commit().await()

            if (item.originalMediaId.isNotBlank()) {
                deleteOriginalMediaAsset(item.originalMediaId)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- NOTIFICATIONS ---

    fun observeNotifications(uid: String): Flow<List<NotificationItem>> =
        db.collection("users").document(uid).collection("notifications")
            .snapshots()
            .map { snap ->
                snap.toObjects(NotificationItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .guardFirestoreErrors(uid, OperationType.LIST, "users/$uid/notifications")

    suspend fun markAllNotificationsRead(items: List<NotificationItem>): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            path = "users/$uid/notifications"
            val unread = items.filter { !it.read && it.id.isNotBlank() }
            if (unread.isEmpty()) return Result.success(Unit)
            val batch = db.batch()
            unread.take(50).forEach { item ->
                val ref = db.collection("users").document(uid)
                    .collection("notifications").document(item.id)
                batch.update(ref, mapOf("read" to true))
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private fun enqueueNotificationInBatch(
        batch: com.google.firebase.firestore.WriteBatch,
        recipientId: String,
        actor: UserAccount,
        type: NotificationKind,
        targetId: String,
        previewText: String
    ) {
        val notifRef = db.collection("users").document(recipientId)
            .collection("notifications").document()
        val raw = mapOf(
            "recipientId" to recipientId,
            "actorId" to actor.uid,
            "actorName" to actor.displayName.take(50),
            "actorAvatar" to actor.avatarData.takeIf { it.isNotBlank() },
            "type" to type.name,
            "targetId" to targetId,
            "previewText" to previewText.take(200).takeIf { it.isNotBlank() },
            "read" to false,
            "createdAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        val payload = raw.filterValues { it != null } as Map<String, Any>
        batch.set(notifRef, payload)
    }

    // --- DIRECT MESSAGES ---

    fun observeConversations(uid: String): Flow<List<Conversation>> =
        db.collection("conversations")
            .whereArrayContains("participantUids", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(Conversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
            }
            .guardFirestoreErrors(uid, OperationType.LIST, "conversations")

    fun observeMessages(threadId: String, uid: String): Flow<List<ChatMessage>> =
        db.collection("conversations").document(threadId).collection("messages")
            .whereArrayContains("participantUids", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.createdAt ?: Timestamp(0, 0) }
            }
            .guardFirestoreErrors(uid, OperationType.LIST, "conversations/$threadId/messages")

    suspend fun sendDirectMessage(
        recipient: PublicProfile,
        sender: UserAccount,
        text: String,
        sharedPostId: String? = null,
        sharedPostThumb: String? = null
    ): Result<String> {
        var path = "conversations"
        return try {
            val uid = requireUserId()
            val cleanText = text.trim().take(500)
            require(cleanText.isNotBlank()) { "Message cannot be empty" }
            val (threadId, participants) = pairId(uid, recipient.uid)
            val threadRef = db.collection("conversations").document(threadId)
            path = threadRef.path
            val existing = threadRef.get().await()
            val msgRef = threadRef.collection("messages").document()

            val batch = db.batch()
            val namesMap = mapOf(
                uid to sender.displayName.take(50),
                recipient.uid to recipient.displayName.take(50)
            )
            if (existing.exists()) {
                batch.update(
                    threadRef,
                    mapOf(
                        "participantNames" to namesMap,
                        "lastMessage" to cleanText,
                        "lastSenderId" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.set(
                    threadRef,
                    mapOf(
                        "participantUids" to participants,
                        "participantNames" to namesMap,
                        "lastMessage" to cleanText,
                        "lastSenderId" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            val rawMsg = mapOf(
                "threadId" to threadId,
                "senderId" to uid,
                "participantUids" to participants,
                "text" to cleanText,
                "sharedPostId" to sharedPostId?.takeIf { it.isNotBlank() },
                "sharedPostThumb" to sharedPostThumb?.takeIf { it.isNotBlank() },
                "createdAt" to FieldValue.serverTimestamp()
            )
            @Suppress("UNCHECKED_CAST")
            val msgPayload = rawMsg.filterValues { it != null } as Map<String, Any>
            batch.set(msgRef, msgPayload)
            batch.commit().await()
            Result.success(threadId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeUserPosts(authorUid: String, viewerUid: String): Flow<List<Post>> = flow {
        emit(
            db.collection("posts")
                .whereEqualTo("authorId", authorUid)
                .get()
                .await()
                .toObjects(Post::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        )
    }.guardFirestoreErrors(viewerUid, OperationType.LIST, "posts[author]")
}
