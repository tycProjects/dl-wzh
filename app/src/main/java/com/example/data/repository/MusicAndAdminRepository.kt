package com.example.data.repository

import android.content.Context
import android.util.Base64
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.media.MediaProcessor
import com.example.data.model.AdminAccess
import com.example.data.model.MusicTrack
import com.example.data.model.Post
import com.example.data.model.PublicProfile
import com.example.data.model.Story
import com.example.data.model.UserReport
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.TimeoutException

class MusicAndAdminRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUser(): Pair<String, String> {
        val user = auth.currentUser
            ?: throw IllegalStateException("User must be signed in before accessing Firestore.")
        return user.uid to (user.email ?: "")
    }

    private fun requireAdmin(): Pair<String, String> {
        val (uid, email) = requireUser()
        if (!AdminAccess.isAdminEmail(email)) {
            throw SecurityException("Admin privileges required.")
        }
        return uid to email
    }

    private fun <T> Flow<T>.guardErrors(uid: String, op: OperationType, path: String): Flow<T> =
        this.catch { error ->
            val fs = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fs == null && error is CancellationException) throw error
            val toLog = fs ?: (error as? Exception)
            if (toLog != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(toLog, op, path)
            }
            throw error
        }

    // --- MP3 MUSIC (PUBLIC READ, ADMIN WRITE) ---

    fun observeMusicTracks(uid: String): Flow<List<MusicTrack>> =
        db.collection("music_tracks")
            .snapshots()
            .map { snap ->
                snap.toObjects(MusicTrack::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .guardErrors(uid, OperationType.LIST, "music_tracks")

    suspend fun uploadMp3Track(
        title: String,
        artist: String,
        payload: MediaProcessor.Mp3UploadPayload,
        onProgress: (Float) -> Unit
    ): Result<String> {
        var docPath = "music_tracks"
        var createdTrackRef: com.google.firebase.firestore.DocumentReference? = null
        return try {
            val (uid, email) = requireAdmin()
            val cleanTitle = title.trim().ifBlank { payload.title }.take(80)
            val cleanArtist = artist.trim().take(60)
            val trackRef = db.collection("music_tracks").document()
            docPath = trackRef.path

            val trackMap = mapOf(
                "title" to cleanTitle,
                "artist" to cleanArtist,
                "durationMs" to payload.durationMs,
                "fileSizeBytes" to payload.fileSizeBytes,
                "chunkCount" to payload.base64Chunks.size.toLong(),
                "uploadedByEmail" to email,
                "uploadedByUid" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            onProgress(0.08f)
            withTimeout(20_000L) {
                trackRef.set(trackMap).await()
            }
            createdTrackRef = trackRef

            val total = payload.base64Chunks.size.coerceAtLeast(1)
            val indexedChunks = payload.base64Chunks.mapIndexed { idx, data -> idx to data }
            var uploadedCount = 0
            for (group in indexedChunks.chunked(8)) {
                val batch = db.batch()
                for ((index, chunkBase64) in group) {
                    val chunkRef = trackRef.collection("chunks").document("chunk_$index")
                    batch.set(
                        chunkRef,
                        mapOf(
                            "index" to index.toLong(),
                            "data" to chunkBase64
                        )
                    )
                }
                withTimeout(30_000L) {
                    batch.commit().await()
                }
                uploadedCount += group.size
                onProgress(0.1f + 0.9f * (uploadedCount.toFloat() / total.toFloat()))
            }
            Result.success(trackRef.id)
        } catch (e: TimeoutCancellationException) {
            cleanupPartialTrack(createdTrackRef)
            val timeoutErr = TimeoutException("Upload timed out. Please check your connection and retry.")
            handleFirestoreError(timeoutErr, OperationType.CREATE, docPath)
            Result.failure(timeoutErr)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            cleanupPartialTrack(createdTrackRef)
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    private suspend fun cleanupPartialTrack(trackRef: com.google.firebase.firestore.DocumentReference?) {
        if (trackRef == null) return
        withContext(NonCancellable) {
            withTimeoutOrNull(8_000L) {
                try {
                    val chunksSnap = trackRef.collection("chunks").get().await()
                    val batch = db.batch()
                    chunksSnap.documents.forEach { batch.delete(it.reference) }
                    batch.delete(trackRef)
                    batch.commit().await()
                } catch (_: Exception) {
                }
            }
        }
    }

    suspend fun deleteMp3Track(track: MusicTrack): Result<Unit> {
        val docPath = "music_tracks/${track.id}"
        return try {
            requireAdmin()
            val trackRef = db.collection("music_tracks").document(track.id)
            val chunksSnap = trackRef.collection("chunks").get().await()
            val batch = db.batch()
            chunksSnap.documents.forEach { batch.delete(it.reference) }
            batch.delete(trackRef)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun resolveCachedMp3File(context: Context, track: MusicTrack): Result<File> {
        val path = "music_tracks/${track.id}/chunks"
        return try {
            requireUser()
            val cacheDir = File(context.cacheDir, "memora_mp3_cache").apply { mkdirs() }
            val targetFile = File(cacheDir, "${track.id}.mp3")
            if (targetFile.exists() && targetFile.length() > 0L) {
                return Result.success(targetFile)
            }

            val snap = db.collection("music_tracks").document(track.id)
                .collection("chunks")
                .get()
                .await()

            val orderedChunks = snap.documents
                .mapNotNull { doc ->
                    val idx = (doc.get("index") as? Number)?.toLong() ?: return@mapNotNull null
                    val data = doc.getString("data") ?: return@mapNotNull null
                    idx to data
                }
                .sortedBy { it.first }

            if (orderedChunks.isEmpty()) {
                return Result.failure(IllegalStateException("Audio chunks missing"))
            }

            withContext(Dispatchers.IO) {
                val out = ByteArrayOutputStream()
                orderedChunks.forEach { (_, b64) ->
                    out.write(Base64.decode(b64, Base64.DEFAULT))
                }
                targetFile.writeBytes(out.toByteArray())
            }
            Result.success(targetFile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    // --- ADMIN MODERATION ---

    fun observeAllProfilesAdmin(uid: String): Flow<List<PublicProfile>> =
        db.collection("public_profiles")
            .snapshots()
            .map { snap ->
                snap.toObjects(PublicProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .guardErrors(uid, OperationType.LIST, "public_profiles[admin]")

    fun observeAllPostsAdmin(uid: String): Flow<List<Post>> =
        db.collection("posts")
            .snapshots()
            .map { snap ->
                snap.toObjects(Post::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .guardErrors(uid, OperationType.LIST, "posts[admin]")

    fun observeAllStoriesAdmin(uid: String): Flow<List<Story>> =
        db.collection("stories")
            .snapshots()
            .map { snap ->
                snap.toObjects(Story::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .guardErrors(uid, OperationType.LIST, "stories[admin]")

    fun observeAllReportsAdmin(uid: String): Flow<List<UserReport>> =
        db.collection("reports")
            .snapshots()
            .map { snap ->
                snap.toObjects(UserReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .guardErrors(uid, OperationType.LIST, "reports[admin]")

    suspend fun setUserSuspended(targetUid: String, suspended: Boolean): Result<Unit> {
        val path = "users/$targetUid"
        return try {
            requireAdmin()
            val batch = db.batch()
            val userRef = db.collection("users").document(targetUid)
            val publicRef = db.collection("public_profiles").document(targetUid)
            val userSnap = userRef.get().await()
            if (userSnap.exists()) {
                batch.update(
                    userRef,
                    mapOf(
                        "suspended" to suspended,
                        "discoverable" to !suspended,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            val pubSnap = publicRef.get().await()
            if (pubSnap.exists()) {
                batch.update(
                    publicRef,
                    mapOf(
                        "suspended" to suspended,
                        "discoverable" to !suspended,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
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

    suspend fun adminDeleteUser(profile: PublicProfile): Result<Unit> {
        val path = "users/${profile.uid}"
        return try {
            requireAdmin()
            val postsSnap = db.collection("posts").whereEqualTo("authorId", profile.uid).get().await()
            val storiesSnap = db.collection("stories").whereEqualTo("authorId", profile.uid).get().await()
            val batch = db.batch()
            postsSnap.documents.forEach { batch.delete(it.reference) }
            storiesSnap.documents.forEach { batch.delete(it.reference) }
            if (profile.username.isNotBlank()) {
                batch.delete(db.collection("usernames").document(profile.username))
            }
            batch.delete(db.collection("public_profiles").document(profile.uid))
            batch.delete(db.collection("users").document(profile.uid))
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun adminDeletePost(postId: String): Result<Unit> {
        val path = "posts/$postId"
        return try {
            requireAdmin()
            db.collection("posts").document(postId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun adminDeleteStory(storyId: String): Result<Unit> {
        val path = "stories/$storyId"
        return try {
            requireAdmin()
            db.collection("stories").document(storyId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun adminDismissReport(reportId: String): Result<Unit> {
        val path = "reports/$reportId"
        return try {
            requireAdmin()
            db.collection("reports").document(reportId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
