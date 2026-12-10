package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.data.local.SongEntity
import com.example.ui.theme.AppearanceStyle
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
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class AlunCloudRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth,
) {
  constructor(context: Context) : this(
    FirebaseFirestore.getInstance(
      context.applicationContext.getString(R.string.firestore_database_id)
    )
  )

  private fun requireUserId(): String {
    return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
      ?: throw IllegalStateException("Pengguna harus masuk dengan Google sebelum mengakses Firestore.")
  }

  fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
    val uid = requireUserId()
    check(uid == userId) { "Sesi pengguna berubah." }
    val path = "users/$userId"
    emitAll(
      db.collection("users")
        .document(userId)
        .snapshots()
        .map { snapshot ->
          snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }
        .catch { error ->
          val firestoreError =
            generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val toLog = firestoreError ?: (error as? Exception)
          if (toLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(toLog, OperationType.GET, path)
          }
          throw error
        }
    )
  }

  fun observeCloudTracks(userId: String): Flow<List<CloudTrack>> = flow {
    val uid = requireUserId()
    check(uid == userId) { "Sesi pengguna berubah." }
    val path = "users/$userId/tracks"
    emitAll(
      db.collection("users")
        .document(userId)
        .collection("tracks")
        .snapshots()
        .map { snapshot ->
          snapshot.toObjects(CloudTrack::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }
        .catch { error ->
          val firestoreError =
            generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val toLog = firestoreError ?: (error as? Exception)
          if (toLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(toLog, OperationType.LIST, path)
          }
          throw error
        }
    )
  }

  suspend fun ensureUserProfile(
    userId: String,
    displayName: String,
    email: String?,
    photoUrl: String?,
    preferredStyle: AppearanceStyle,
  ): Result<Unit> {
    val path = "users/$userId"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Sesi pengguna tidak cocok." }
      val safeName = displayName.trim().ifBlank { "Pendengar Wavely" }.take(100)
      val safeEmail = email?.trim()?.takeIf { it.isNotEmpty() }?.take(200)
      val safePhoto = photoUrl?.trim()?.takeIf { it.isNotEmpty() }?.take(500)

      val docRef = db.collection("users").document(uid)
      val existing = docRef.get().await()
      if (!existing.exists()) {
        val createPayload =
          mapOf<String, Any?>(
              "userId" to uid,
              "displayName" to safeName,
              "email" to safeEmail,
              "photoUrl" to safePhoto,
              "preferredStyle" to preferredStyle.name,
              "createdAt" to FieldValue.serverTimestamp(),
              "updatedAt" to FieldValue.serverTimestamp(),
            )
            .filterValues { it != null }
        docRef.set(createPayload).await()
      } else {
        val updatePayload =
          mapOf<String, Any?>(
              "displayName" to safeName,
              "email" to safeEmail,
              "photoUrl" to safePhoto,
              "preferredStyle" to preferredStyle.name,
              "updatedAt" to FieldValue.serverTimestamp(),
            )
            .filterValues { it != null }
        docRef.update(updatePayload).await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  suspend fun updatePreferredStyle(userId: String, style: AppearanceStyle): Result<Unit> {
    val path = "users/$userId"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Sesi pengguna tidak cocok." }
      db.collection("users")
        .document(uid)
        .update(
          mapOf(
            "preferredStyle" to style.name,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun syncSongsToCloud(userId: String, songs: List<SongEntity>): Result<Int> {
    val basePath = "users/$userId/tracks"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Sesi pengguna tidak cocok." }
      var synced = 0
      val tracksCol = db.collection("users").document(uid).collection("tracks")
      for (song in songs.take(50)) {
        val trackDocId = "song_${song.id}"
        val docRef = tracksCol.document(trackDocId)
        val safeTitle = song.title.trim().ifBlank { "Tanpa Judul" }.take(150)
        val safeArtist = song.artist.trim().ifBlank { "Artis Tidak Diketahui" }.take(150)
        val safeAlbum = song.album.trim().take(150)
        val safeGenre = song.genre.trim().take(60)
        val safeDuration = song.durationMs.coerceIn(0L, 86_400_000L)
        val safeAudio = song.audioUri?.trim()?.takeIf { it.isNotEmpty() }?.take(1000)
        val safeCover = song.coverUri?.trim()?.takeIf { it.isNotEmpty() }?.take(1000)

        val snapshot = docRef.get().await()
        if (!snapshot.exists()) {
          val payload =
            mapOf<String, Any?>(
                "userId" to uid,
                "title" to safeTitle,
                "artist" to safeArtist,
                "album" to safeAlbum,
                "genre" to safeGenre,
                "durationMs" to safeDuration,
                "favorite" to song.isFavorite,
                "audioUri" to safeAudio,
                "coverUri" to safeCover,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
              )
              .filterValues { it != null }
          docRef.set(payload).await()
        } else {
          val payload =
            mapOf<String, Any?>(
                "title" to safeTitle,
                "artist" to safeArtist,
                "album" to safeAlbum,
                "genre" to safeGenre,
                "durationMs" to safeDuration,
                "favorite" to song.isFavorite,
                "audioUri" to safeAudio,
                "coverUri" to safeCover,
                "updatedAt" to FieldValue.serverTimestamp(),
              )
              .filterValues { it != null }
          docRef.update(payload).await()
        }
        synced++
      }
      Result.success(synced)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, basePath)
      Result.failure(e)
    }
  }
}
