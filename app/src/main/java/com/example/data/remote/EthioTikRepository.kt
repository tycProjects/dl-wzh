package com.example.data.remote

import com.example.data.local.EthioTikDatabase
import com.example.data.local.SearchHistoryEntity
import com.example.data.local.VideoDraftEntity
import com.example.data.local.WatchHistoryEntity
import com.example.data.model.Conversation
import com.example.data.model.DirectMessage
import com.example.data.model.FollowRelation
import com.example.data.model.LiveSession
import com.example.data.model.ModerationReport
import com.example.data.model.SoundTrack
import com.example.data.model.UserInteraction
import com.example.data.model.UserNotification
import com.example.data.model.UserPrivateSettings
import com.example.data.model.UserProfile
import com.example.data.model.VideoComment
import com.example.data.model.VideoPost
import com.example.data.model.WalletTransaction
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class EthioTikRepository(
    private val db: FirebaseFirestore,
    private val localDb: EthioTikDatabase,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    private val estimate = DocumentSnapshot.ServerTimestampBehavior.ESTIMATE

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun <T> Flow<T>.logFirestoreErrors(uid: String, operation: OperationType, path: String): Flow<T> =
        catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val exceptionToLog = firestoreError ?: (error as? Exception)
            if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(exceptionToLog, operation, path)
            }
            throw error
        }

    // region User Profile & Private Settings

    suspend fun ensureUserInitialized(): Result<UserProfile> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Not authenticated"))
        val uid = user.uid
        val profileRef = db.collection("users").document(uid)
        val settingsRef = profileRef.collection("private").document("settings")
        return try {
            val snap = profileRef.get().await()
            val profile = if (snap.exists()) {
                snap.toObject(UserProfile::class.java, estimate) ?: UserProfile(id = uid, userId = uid)
            } else {
                val baseName = (user.displayName ?: user.email?.substringBefore("@") ?: "ethio_creator")
                    .lowercase()
                    .replace(Regex("[^a-z0-9_]"), "_")
                    .take(18)
                    .ifBlank { "creator" }
                val suffix = uid.take(4).lowercase()
                val username = "${baseName}_$suffix".take(30)
                val displayName = (user.displayName?.takeIf { it.isNotBlank() } ?: "Ethio Creator").take(60)
                val avatarUrl = user.photoUrl?.toString()?.take(500) ?: ""
                val profilePayload = mapOf(
                    "userId" to uid,
                    "username" to username,
                    "displayName" to displayName,
                    "bio" to "Creating on Ethio Tik",
                    "avatarUrl" to avatarUrl,
                    "visibility" to "public",
                    "verified" to false,
                    "followersCount" to 0L,
                    "followingCount" to 0L,
                    "likesCount" to 0L,
                    "videosCount" to 0L,
                    "language" to "am",
                    "category" to "Music",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                profileRef.set(profilePayload).await()
                UserProfile(
                    id = uid,
                    userId = uid,
                    username = username,
                    displayName = displayName,
                    bio = "Creating on Ethio Tik",
                    avatarUrl = avatarUrl,
                )
            }

            val settingsSnap = settingsRef.get().await()
            if (!settingsSnap.exists()) {
                val settingsPayload = mapOf(
                    "userId" to uid,
                    "email" to (user.email?.take(120) ?: ""),
                    "privateAccount" to false,
                    "allowComments" to true,
                    "allowDuet" to true,
                    "allowMessages" to true,
                    "preferredLanguage" to "am",
                    "preferredCategories" to listOf("Music", "Dance", "Culture"),
                    "coinBalance" to 150L,
                    "creatorEarningsEtb" to 0.0,
                    "blockedUserIds" to emptyList<String>(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                settingsRef.set(settingsPayload).await()
            }
            Result.success(profile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid")
            Result.failure(e)
        }
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { it.toObject(UserProfile::class.java, estimate) }
                .logFirestoreErrors(uid, OperationType.GET, "users/$userId")
        )
    }

    fun observePublicCreators(): Flow<List<UserProfile>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("users")
                .whereEqualTo("visibility", "public")
                .snapshots()
                .map { it.toObjects(UserProfile::class.java, estimate) }
                .logFirestoreErrors(uid, OperationType.LIST, "users")
        )
    }

    fun observePrivateSettings(userId: String): Flow<UserPrivateSettings?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-user private settings read." }
        emitAll(
            db.collection("users").document(uid).collection("private").document("settings")
                .snapshots()
                .map { it.toObject(UserPrivateSettings::class.java, estimate) }
                .logFirestoreErrors(uid, OperationType.GET, "users/$uid/private/settings")
        )
    }

    suspend fun updateProfile(
        username: String,
        displayName: String,
        bio: String,
        language: String,
        category: String,
        visibility: String,
    ): Result<Unit> {
        val cleanUsername = username.trim().lowercase().replace(Regex("[^a-z0-9_]"), "_")
        if (cleanUsername.length < 3 || cleanUsername.length > 30) {
            return Result.failure(IllegalArgumentException("Username must be 3–30 alphanumeric/underscore characters."))
        }
        val cleanDisplay = displayName.trim().take(60)
        if (cleanDisplay.isEmpty()) {
            return Result.failure(IllegalArgumentException("Display name cannot be empty."))
        }
        val path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            db.collection("users").document(uid).update(
                mapOf(
                    "username" to cleanUsername,
                    "displayName" to cleanDisplay,
                    "bio" to bio.trim().take(220),
                    "language" to language.take(20).ifBlank { "am" },
                    "category" to category.take(40).ifBlank { "Music" },
                    "visibility" to if (visibility == "private") "private" else "public",
                    "updatedAt" to FieldValue.serverTimestamp(),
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

    suspend fun updatePrivacySettings(
        privateAccount: Boolean,
        allowComments: Boolean,
        allowDuet: Boolean,
        allowMessages: Boolean,
        preferredLanguage: String,
        preferredCategories: List<String>,
    ): Result<Unit> {
        val path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/private/settings"
        return try {
            val uid = requireUserId()
            val batch = db.batch()
            val settingsRef = db.collection("users").document(uid).collection("private").document("settings")
            batch.update(
                settingsRef,
                mapOf(
                    "privateAccount" to privateAccount,
                    "allowComments" to allowComments,
                    "allowDuet" to allowDuet,
                    "allowMessages" to allowMessages,
                    "preferredLanguage" to preferredLanguage.take(20).ifBlank { "am" },
                    "preferredCategories" to preferredCategories.take(10),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.update(
                db.collection("users").document(uid),
                mapOf(
                    "visibility" to if (privateAccount) "private" else "public",
                    "language" to preferredLanguage.take(20).ifBlank { "am" },
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // endregion

    // region Videos, Publishing, Likes, Favorites, Views, Shares

    fun observePublicVideos(): Flow<List<VideoPost>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("videos")
                .whereEqualTo("visibility", "public")
                .whereEqualTo("status", "published")
                .snapshots()
                .map { snap ->
                    snap.toObjects(VideoPost::class.java, estimate)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(uid, OperationType.LIST, "videos")
        )
    }

    fun observeUserVideos(creatorId: String): Flow<List<VideoPost>> = flow {
        val uid = requireUserId()
        val query = if (creatorId == uid) {
            db.collection("videos").whereEqualTo("creatorId", uid)
        } else {
            db.collection("videos")
                .whereEqualTo("creatorId", creatorId)
                .whereEqualTo("visibility", "public")
                .whereEqualTo("status", "published")
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(VideoPost::class.java, estimate)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(uid, OperationType.LIST, "videos")
        )
    }

    suspend fun publishVideo(
        profile: UserProfile,
        caption: String,
        videoUrl: String,
        thumbnailUrl: String,
        soundId: String,
        soundTitle: String,
        hashtags: List<String>,
        category: String,
        language: String,
        filterName: String,
        durationSec: Long,
        resolution: String,
        visibility: String,
    ): Result<String> {
        val cleanCaption = caption.trim().take(500)
        val cleanUrl = videoUrl.trim().take(1000)
        if (cleanCaption.isEmpty()) return Result.failure(IllegalArgumentException("Please enter a caption."))
        if (cleanUrl.isEmpty()) return Result.failure(IllegalArgumentException("Please record, pick, or enter a video URL."))
        return try {
            val uid = requireUserId()
            val docRef = db.collection("videos").document()
            val cleanTags = hashtags
                .map { it.trim().removePrefix("#").lowercase() }
                .filter { it.isNotBlank() }
                .distinct()
                .take(10)
            val payload = mapOf(
                "creatorId" to uid,
                "creatorUsername" to profile.username.ifBlank { "creator" }.take(40),
                "creatorDisplayName" to profile.displayName.ifBlank { "Creator" }.take(60),
                "creatorAvatarUrl" to profile.avatarUrl.take(500),
                "caption" to cleanCaption,
                "videoUrl" to cleanUrl,
                "thumbnailUrl" to thumbnailUrl.take(1000),
                "soundId" to soundId.take(128),
                "soundTitle" to soundTitle.ifBlank { "Original Sound - @${profile.username}" }.take(120),
                "hashtags" to cleanTags,
                "category" to category.ifBlank { "Music" }.take(40),
                "language" to language.ifBlank { "am" }.take(20),
                "filterName" to filterName.ifBlank { "Original" }.take(40),
                "durationSec" to durationSec.coerceIn(1L, 600L),
                "resolution" to resolution.ifBlank { "1080x1920" }.take(30),
                "visibility" to if (visibility in listOf("public", "friends", "private")) visibility else "public",
                "status" to "published",
                "likesCount" to 0L,
                "commentsCount" to 0L,
                "sharesCount" to 0L,
                "viewsCount" to 0L,
                "favoritesCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            val batch = db.batch()
            batch.set(docRef, payload)
            batch.update(
                db.collection("users").document(uid),
                mapOf(
                    "videosCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            if (soundId.isNotBlank()) {
                val soundRef = db.collection("sounds").document(soundId)
                val soundSnap = soundRef.get().await()
                if (soundSnap.exists()) {
                    batch.update(
                        soundRef,
                        mapOf(
                            "usesCount" to FieldValue.increment(1L),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                }
            }
            batch.commit().await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "videos")
            Result.failure(e)
        }
    }

    suspend fun deleteVideo(videoId: String): Result<Unit> {
        return try {
            val uid = requireUserId()
            val videoRef = db.collection("videos").document(videoId)
            val batch = db.batch()
            batch.delete(videoRef)
            batch.update(
                db.collection("users").document(uid),
                mapOf(
                    "videosCount" to FieldValue.increment(-1L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "videos/$videoId")
            Result.failure(e)
        }
    }

    fun observeLikedVideos(userId: String): Flow<Set<String>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        emitAll(
            db.collection("users").document(uid).collection("likes")
                .snapshots()
                .map { snap -> snap.documents.map { it.id }.toSet() }
                .logFirestoreErrors(uid, OperationType.LIST, "users/$uid/likes")
        )
    }

    fun observeFavoriteVideos(userId: String): Flow<Set<String>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        emitAll(
            db.collection("users").document(uid).collection("favorites")
                .snapshots()
                .map { snap -> snap.documents.map { it.id }.toSet() }
                .logFirestoreErrors(uid, OperationType.LIST, "users/$uid/favorites")
        )
    }

    suspend fun toggleLike(video: VideoPost, currentlyLiked: Boolean, actorUsername: String): Result<Unit> {
        return try {
            val uid = requireUserId()
            val likeRef = db.collection("users").document(uid).collection("likes").document(video.id)
            val videoRef = db.collection("videos").document(video.id)
            val batch = db.batch()
            val delta = if (currentlyLiked) -1L else 1L
            if (currentlyLiked) {
                batch.delete(likeRef)
            } else {
                batch.set(
                    likeRef,
                    mapOf(
                        "videoId" to video.id,
                        "creatorId" to video.creatorId,
                        "createdAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }
            batch.update(
                videoRef,
                mapOf(
                    "likesCount" to FieldValue.increment(delta),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            if (video.creatorId.isNotBlank()) {
                val creatorRef = db.collection("users").document(video.creatorId)
                batch.update(
                    creatorRef,
                    mapOf(
                        "likesCount" to FieldValue.increment(delta),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }
            batch.commit().await()

            if (!currentlyLiked && video.creatorId != uid && video.creatorId.isNotBlank()) {
                sendNotification(
                    recipientId = video.creatorId,
                    actorId = uid,
                    actorUsername = actorUsername,
                    type = "like",
                    title = "New Like",
                    body = "@$actorUsername liked your video",
                    targetVideoId = video.id,
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "videos/${video.id}")
            Result.failure(e)
        }
    }

    suspend fun toggleFavorite(video: VideoPost, currentlySaved: Boolean): Result<Unit> {
        return try {
            val uid = requireUserId()
            val favRef = db.collection("users").document(uid).collection("favorites").document(video.id)
            val videoRef = db.collection("videos").document(video.id)
            val batch = db.batch()
            val delta = if (currentlySaved) -1L else 1L
            if (currentlySaved) {
                batch.delete(favRef)
            } else {
                batch.set(
                    favRef,
                    mapOf(
                        "videoId" to video.id,
                        "creatorId" to video.creatorId,
                        "createdAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }
            batch.update(
                videoRef,
                mapOf(
                    "favoritesCount" to FieldValue.increment(delta),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/favorites/${video.id}")
            Result.failure(e)
        }
    }

    suspend fun recordVideoView(videoId: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("videos").document(videoId).update(
                mapOf(
                    "viewsCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "videos/$videoId")
            Result.failure(e)
        }
    }

    suspend fun recordVideoShare(videoId: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("videos").document(videoId).update(
                mapOf(
                    "sharesCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "videos/$videoId")
            Result.failure(e)
        }
    }

    // endregion

    // region Comments

    fun observeComments(videoId: String): Flow<List<VideoComment>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("videos").document(videoId).collection("comments")
                .whereEqualTo("videoId", videoId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(VideoComment::class.java, estimate)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(uid, OperationType.LIST, "videos/$videoId/comments")
        )
    }

    suspend fun addComment(
        video: VideoPost,
        authorProfile: UserProfile,
        text: String,
    ): Result<Unit> {
        val cleanText = text.trim().take(500)
        if (cleanText.isEmpty()) return Result.failure(IllegalArgumentException("Comment cannot be empty."))
        return try {
            val uid = requireUserId()
            val commentRef = db.collection("videos").document(video.id).collection("comments").document()
            val videoRef = db.collection("videos").document(video.id)
            val batch = db.batch()
            batch.set(
                commentRef,
                mapOf(
                    "videoId" to video.id,
                    "authorId" to uid,
                    "authorUsername" to authorProfile.username.ifBlank { "creator" }.take(40),
                    "authorAvatarUrl" to authorProfile.avatarUrl.take(500),
                    "text" to cleanText,
                    "likesCount" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.update(
                videoRef,
                mapOf(
                    "commentsCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.commit().await()

            if (video.creatorId != uid && video.creatorId.isNotBlank()) {
                sendNotification(
                    recipientId = video.creatorId,
                    actorId = uid,
                    actorUsername = authorProfile.username,
                    type = "comment",
                    title = "New Comment",
                    body = "@${authorProfile.username}: ${cleanText.take(120)}",
                    targetVideoId = video.id,
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "videos/${video.id}/comments")
            Result.failure(e)
        }
    }

    suspend fun likeComment(videoId: String, commentId: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("videos").document(videoId).collection("comments").document(commentId)
                .update(
                    mapOf(
                        "likesCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "videos/$videoId/comments/$commentId")
            Result.failure(e)
        }
    }

    // endregion

    // region Following

    fun observeFollowing(userId: String): Flow<List<FollowRelation>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        emitAll(
            db.collection("users").document(uid).collection("following")
                .snapshots()
                .map { it.toObjects(FollowRelation::class.java, estimate) }
                .logFirestoreErrors(uid, OperationType.LIST, "users/$uid/following")
        )
    }

    suspend fun toggleFollow(
        targetUserId: String,
        targetUsername: String,
        targetDisplayName: String,
        targetAvatarUrl: String,
        currentlyFollowing: Boolean,
        actorUsername: String,
    ): Result<Unit> {
        return try {
            val uid = requireUserId()
            if (targetUserId == uid) return Result.failure(IllegalArgumentException("Cannot follow yourself."))
            val followRef = db.collection("users").document(uid).collection("following").document(targetUserId)
            val myRef = db.collection("users").document(uid)
            val targetRef = db.collection("users").document(targetUserId)
            val batch = db.batch()
            val delta = if (currentlyFollowing) -1L else 1L
            if (currentlyFollowing) {
                batch.delete(followRef)
            } else {
                batch.set(
                    followRef,
                    mapOf(
                        "targetUserId" to targetUserId,
                        "targetUsername" to targetUsername.ifBlank { "creator" }.take(40),
                        "targetDisplayName" to targetDisplayName.ifBlank { "Creator" }.take(60),
                        "targetAvatarUrl" to targetAvatarUrl.take(500),
                        "createdAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }
            batch.update(
                myRef,
                mapOf(
                    "followingCount" to FieldValue.increment(delta),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.update(
                targetRef,
                mapOf(
                    "followersCount" to FieldValue.increment(delta),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.commit().await()

            if (!currentlyFollowing) {
                sendNotification(
                    recipientId = targetUserId,
                    actorId = uid,
                    actorUsername = actorUsername,
                    type = "follow",
                    title = "New Follower",
                    body = "@$actorUsername started following you",
                    targetVideoId = "",
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/following/$targetUserId")
            Result.failure(e)
        }
    }

    // endregion

    // region Notifications

    fun observeNotifications(userId: String): Flow<List<UserNotification>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        emitAll(
            db.collection("users").document(uid).collection("notifications")
                .snapshots()
                .map { snap ->
                    snap.toObjects(UserNotification::class.java, estimate)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(uid, OperationType.LIST, "users/$uid/notifications")
        )
    }

    private suspend fun sendNotification(
        recipientId: String,
        actorId: String,
        actorUsername: String,
        type: String,
        title: String,
        body: String,
        targetVideoId: String,
    ) {
        try {
            val payload = mapOf(
                "recipientId" to recipientId,
                "actorId" to actorId,
                "actorUsername" to actorUsername.ifBlank { "creator" }.take(40),
                "type" to type,
                "title" to title.take(120),
                "body" to body.take(300),
                "targetVideoId" to targetVideoId.take(128),
                "unread" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            db.collection("users").document(recipientId).collection("notifications")
                .document().set(payload).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "users/$recipientId/notifications")
        }
    }

    suspend fun markNotificationRead(notificationId: String): Result<Unit> {
        return try {
            val uid = requireUserId()
            db.collection("users").document(uid).collection("notifications").document(notificationId)
                .update(
                    mapOf(
                        "unread" to false,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/notifications/$notificationId")
            Result.failure(e)
        }
    }

    // endregion

    // region Direct Messages

    fun observeConversations(userId: String): Flow<List<Conversation>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        emitAll(
            db.collection("conversations")
                .whereArrayContains("participantIds", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Conversation::class.java, estimate)
                        .sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(uid, OperationType.LIST, "conversations")
        )
    }

    fun observeMessages(conversationId: String): Flow<List<DirectMessage>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("conversations").document(conversationId).collection("messages")
                .whereArrayContains("participantIds", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(DirectMessage::class.java, estimate)
                        .sortedBy { it.createdAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(uid, OperationType.LIST, "conversations/$conversationId/messages")
        )
    }

    suspend fun startOrGetConversation(
        myProfile: UserProfile,
        otherProfile: UserProfile,
    ): Result<String> {
        return try {
            val uid = requireUserId()
            val sortedIds = listOf(uid, otherProfile.userId).sorted()
            val convId = "${sortedIds[0]}_${sortedIds[1]}"
            val convRef = db.collection("conversations").document(convId)
            val snap = convRef.get().await()
            if (!snap.exists()) {
                convRef.set(
                    mapOf(
                        "participantIds" to sortedIds,
                        "participantNames" to mapOf(
                            uid to myProfile.displayName.ifBlank { myProfile.username },
                            otherProfile.userId to otherProfile.displayName.ifBlank { otherProfile.username },
                        ),
                        "lastMessage" to "",
                        "lastSenderId" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            }
            Result.success(convId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "conversations")
            Result.failure(e)
        }
    }

    suspend fun sendDirectMessage(
        conversation: Conversation,
        senderProfile: UserProfile,
        text: String,
    ): Result<Unit> {
        val cleanText = text.trim().take(1000)
        if (cleanText.isEmpty()) return Result.failure(IllegalArgumentException("Message cannot be empty."))
        return try {
            val uid = requireUserId()
            val convRef = db.collection("conversations").document(conversation.id)
            val msgRef = convRef.collection("messages").document()
            val batch = db.batch()
            batch.set(
                msgRef,
                mapOf(
                    "conversationId" to conversation.id,
                    "senderId" to uid,
                    "senderUsername" to senderProfile.username.ifBlank { "creator" }.take(40),
                    "participantIds" to conversation.participantIds,
                    "text" to cleanText,
                    "createdAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.update(
                convRef,
                mapOf(
                    "lastMessage" to cleanText.take(500),
                    "lastSenderId" to uid,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.commit().await()

            val recipientId = conversation.participantIds.firstOrNull { it != uid }
            if (!recipientId.isNullOrBlank()) {
                sendNotification(
                    recipientId = recipientId,
                    actorId = uid,
                    actorUsername = senderProfile.username,
                    type = "message",
                    title = "New Message",
                    body = "@${senderProfile.username}: ${cleanText.take(120)}",
                    targetVideoId = "",
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "conversations/${conversation.id}/messages")
            Result.failure(e)
        }
    }

    // endregion

    // region Music Library (Sounds)

    fun observeSounds(): Flow<List<SoundTrack>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("sounds")
                .whereEqualTo("visibility", "public")
                .snapshots()
                .map { snap ->
                    snap.toObjects(SoundTrack::class.java, estimate)
                        .sortedByDescending { it.usesCount }
                }
                .logFirestoreErrors(uid, OperationType.LIST, "sounds")
        )
    }

    suspend fun addSoundTrack(
        title: String,
        artist: String,
        category: String,
        durationSec: Long,
        bpm: Long,
        audioUrl: String,
    ): Result<Unit> {
        val cleanTitle = title.trim().take(100)
        val cleanArtist = artist.trim().take(80)
        if (cleanTitle.isEmpty() || cleanArtist.isEmpty()) {
            return Result.failure(IllegalArgumentException("Title and artist are required."))
        }
        return try {
            val uid = requireUserId()
            val payload = mapOf(
                "title" to cleanTitle,
                "artist" to cleanArtist,
                "category" to category.ifBlank { "Music" }.take(40),
                "durationSec" to durationSec.coerceIn(1L, 300L),
                "bpm" to bpm.coerceIn(40L, 240L),
                "audioUrl" to audioUrl.trim().take(1000),
                "creatorId" to uid,
                "usesCount" to 0L,
                "visibility" to "public",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            db.collection("sounds").document().set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "sounds")
            Result.failure(e)
        }
    }

    // endregion

    // region LIVE Streaming Sessions

    fun observeActiveLiveSessions(): Flow<List<LiveSession>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("liveSessions")
                .whereEqualTo("status", "live")
                .snapshots()
                .map { snap ->
                    snap.toObjects(LiveSession::class.java, estimate)
                        .sortedByDescending { it.viewerCount }
                }
                .logFirestoreErrors(uid, OperationType.LIST, "liveSessions")
        )
    }

    suspend fun startLiveSession(
        hostProfile: UserProfile,
        title: String,
        category: String,
    ): Result<String> {
        val cleanTitle = title.trim().take(140)
        if (cleanTitle.isEmpty()) return Result.failure(IllegalArgumentException("Enter a LIVE title."))
        return try {
            val uid = requireUserId()
            val ref = db.collection("liveSessions").document()
            ref.set(
                mapOf(
                    "hostId" to uid,
                    "hostUsername" to hostProfile.username.ifBlank { "creator" }.take(40),
                    "hostDisplayName" to hostProfile.displayName.ifBlank { "Host" }.take(60),
                    "title" to cleanTitle,
                    "category" to category.ifBlank { "Music" }.take(40),
                    "status" to "live",
                    "viewerCount" to 1L,
                    "likesCount" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "liveSessions")
            Result.failure(e)
        }
    }

    suspend fun endLiveSession(sessionId: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("liveSessions").document(sessionId).update(
                mapOf(
                    "status" to "ended",
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "liveSessions/$sessionId")
            Result.failure(e)
        }
    }

    suspend fun sendLiveHeart(sessionId: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("liveSessions").document(sessionId).update(
                mapOf(
                    "likesCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "liveSessions/$sessionId")
            Result.failure(e)
        }
    }

    suspend fun updateLiveViewerCount(sessionId: String, delta: Long): Result<Unit> {
        return try {
            requireUserId()
            db.collection("liveSessions").document(sessionId).update(
                mapOf(
                    "viewerCount" to FieldValue.increment(delta),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "liveSessions/$sessionId")
            Result.failure(e)
        }
    }

    // endregion

    // region Wallet & Creator Payout Ledger

    fun observeWalletTransactions(userId: String): Flow<List<WalletTransaction>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        emitAll(
            db.collection("users").document(uid).collection("transactions")
                .snapshots()
                .map { snap ->
                    snap.toObjects(WalletTransaction::class.java, estimate)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(uid, OperationType.LIST, "users/$uid/transactions")
        )
    }

    suspend fun recordWalletTopUp(coins: Long, etbCost: Double, label: String): Result<Unit> {
        return try {
            val uid = requireUserId()
            val settingsRef = db.collection("users").document(uid).collection("private").document("settings")
            val txRef = db.collection("users").document(uid).collection("transactions").document()
            val batch = db.batch()
            batch.update(
                settingsRef,
                mapOf(
                    "coinBalance" to FieldValue.increment(coins),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.set(
                txRef,
                mapOf(
                    "userId" to uid,
                    "type" to "topup",
                    "amountCoins" to coins,
                    "amountEtb" to etbCost,
                    "description" to label.take(200),
                    "createdAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/transactions")
            Result.failure(e)
        }
    }

    // endregion

    // region Moderation Reports & Admin Actions

    fun observeMyReports(userId: String, adminMode: Boolean): Flow<List<ModerationReport>> = flow {
        val uid = requireUserId()
        val query = if (adminMode) {
            db.collection("reports")
        } else {
            db.collection("reports").whereEqualTo("reporterId", uid)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(ModerationReport::class.java, estimate)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(uid, OperationType.LIST, "reports")
        )
    }

    suspend fun submitReport(
        targetType: String,
        targetId: String,
        reason: String,
        details: String,
    ): Result<Unit> {
        if (reason.isBlank()) return Result.failure(IllegalArgumentException("Select a report reason."))
        return try {
            val uid = requireUserId()
            db.collection("reports").document().set(
                mapOf(
                    "reporterId" to uid,
                    "targetType" to targetType,
                    "targetId" to targetId,
                    "reason" to reason.take(80),
                    "details" to details.trim().take(500),
                    "status" to "open",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "reports")
            Result.failure(e)
        }
    }

    suspend fun updateReportStatus(reportId: String, status: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("reports").document(reportId).update(
                mapOf(
                    "status" to status,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "reports/$reportId")
            Result.failure(e)
        }
    }

    suspend fun adminModerateVideo(videoId: String, status: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("videos").document(videoId).update(
                mapOf(
                    "status" to status,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "videos/$videoId")
            Result.failure(e)
        }
    }

    suspend fun adminToggleVerifyUser(targetUserId: String, verified: Boolean): Result<Unit> {
        return try {
            requireUserId()
            db.collection("users").document(targetUserId).update(
                mapOf(
                    "verified" to verified,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$targetUserId")
            Result.failure(e)
        }
    }

    // endregion

    // region Local Room Persistence (Drafts, Watch History, Search History)

    fun observeDrafts(userId: String): Flow<List<VideoDraftEntity>> =
        localDb.videoDraftDao().observeDrafts(userId)

    suspend fun saveDraft(draft: VideoDraftEntity): Long =
        localDb.videoDraftDao().upsertDraft(draft)

    suspend fun deleteDraft(draftId: Long, userId: String) =
        localDb.videoDraftDao().deleteDraft(draftId, userId)

    fun observeWatchHistory(userId: String): Flow<List<WatchHistoryEntity>> =
        localDb.watchHistoryDao().observeWatchHistory(userId)

    suspend fun saveWatchHistory(entry: WatchHistoryEntity) =
        localDb.watchHistoryDao().upsertWatch(entry)

    suspend fun clearLocalWatchHistory(userId: String) =
        localDb.watchHistoryDao().clearHistory(userId)

    fun observeRecentSearches(userId: String): Flow<List<SearchHistoryEntity>> =
        localDb.searchHistoryDao().observeRecentSearches(userId)

    suspend fun saveSearchQuery(query: String, userId: String) {
        val clean = query.trim()
        if (clean.isNotEmpty()) {
            localDb.searchHistoryDao().upsertSearch(SearchHistoryEntity(query = clean, userId = userId))
        }
    }

    suspend fun clearSearchHistory(userId: String) =
        localDb.searchHistoryDao().clearSearches(userId)

    // endregion
}
