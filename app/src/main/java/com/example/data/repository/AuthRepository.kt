package com.example.data.repository

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.AudienceType
import com.example.data.model.UserAccount
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

class AuthRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    fun authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            trySend(firebaseAuth.currentUser)
        }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun observeUserAccount(uid: String): Flow<UserAccount?> {
        if (uid.isBlank()) return kotlinx.coroutines.flow.flowOf(null)
        val path = "users/$uid"
        return db.collection("users").document(uid)
            .snapshots()
            .map { snapshot ->
                if (!snapshot.exists()) null
                else snapshot.toObject(UserAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == uid) {
                    handleFirestoreError(firestoreError ?: error, OperationType.GET, path)
                }
                throw error
            }
    }

    suspend fun isUsernameAvailable(rawHandle: String): Result<Boolean> {
        val handle = rawHandle.trim().lowercase()
        return try {
            requireUserId()
            val doc = db.collection("usernames").document(handle).get().await()
            Result.success(!doc.exists() || doc.getString("uid") == auth.currentUser?.uid)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "usernames/$handle")
            Result.failure(e)
        }
    }

    suspend fun claimProfileAndUsername(
        rawHandle: String,
        displayName: String,
        bio: String
    ): Result<Unit> {
        val handle = rawHandle.trim().lowercase()
        val cleanName = displayName.trim()
        val cleanBio = bio.trim()
        var path = "users"
        return try {
            val uid = requireUserId()
            val usernameRef = db.collection("usernames").document(handle)
            val existingClaim = usernameRef.get().await()
            if (existingClaim.exists() && existingClaim.getString("uid") != uid) {
                return Result.failure(IllegalStateException("USERNAME_TAKEN"))
            }

            val batch = db.batch()
            if (!existingClaim.exists()) {
                batch.set(
                    usernameRef,
                    mapOf(
                        "uid" to uid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            val userRef = db.collection("users").document(uid)
            path = userRef.path
            val userPayload = mapOf(
                "uid" to uid,
                "username" to handle,
                "displayName" to cleanName,
                "bio" to cleanBio,
                "defaultAudience" to AudienceType.FRIENDS.name,
                "discoverable" to true,
                "blockedUids" to emptyList<String>(),
                "notifyLikes" to true,
                "notifyComments" to true,
                "notifyFriends" to true,
                "notifyMessages" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            batch.set(userRef, userPayload)

            val publicRef = db.collection("public_profiles").document(uid)
            val publicPayload = mapOf(
                "uid" to uid,
                "username" to handle,
                "displayName" to cleanName,
                "bio" to cleanBio,
                "discoverable" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            batch.set(publicRef, publicPayload)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfile(
        displayName: String,
        bio: String,
        avatarData: String?,
        coverData: String?
    ): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val userRef = db.collection("users").document(uid)
            val publicRef = db.collection("public_profiles").document(uid)
            path = userRef.path

            val updates = mutableMapOf<String, Any>(
                "displayName" to displayName.trim(),
                "bio" to bio.trim(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (avatarData != null) updates["avatarData"] = avatarData
            if (coverData != null) updates["coverData"] = coverData

            val batch = db.batch()
            batch.update(userRef, updates)
            batch.update(publicRef, updates)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateSettings(
        defaultAudience: AudienceType? = null,
        discoverable: Boolean? = null,
        notifyLikes: Boolean? = null,
        notifyComments: Boolean? = null,
        notifyFriends: Boolean? = null,
        notifyMessages: Boolean? = null
    ): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val userRef = db.collection("users").document(uid)
            path = userRef.path
            val updates = mutableMapOf<String, Any>(
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (defaultAudience != null) updates["defaultAudience"] = defaultAudience.name
            if (discoverable != null) updates["discoverable"] = discoverable
            if (notifyLikes != null) updates["notifyLikes"] = notifyLikes
            if (notifyComments != null) updates["notifyComments"] = notifyComments
            if (notifyFriends != null) updates["notifyFriends"] = notifyFriends
            if (notifyMessages != null) updates["notifyMessages"] = notifyMessages

            val batch = db.batch()
            batch.update(userRef, updates)
            if (discoverable != null) {
                batch.update(
                    db.collection("public_profiles").document(uid),
                    mapOf(
                        "discoverable" to discoverable,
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

    suspend fun deleteAccountData(username: String, credentialManager: CredentialManager): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            path = "users/$uid"

            // Delete user's posts and stories
            val postsSnap = db.collection("posts").whereEqualTo("authorId", uid).get().await()
            val storiesSnap = db.collection("stories").whereEqualTo("authorId", uid).get().await()
            val batch = db.batch()
            postsSnap.documents.forEach { batch.delete(it.reference) }
            storiesSnap.documents.forEach { batch.delete(it.reference) }
            if (username.isNotBlank()) {
                batch.delete(db.collection("usernames").document(username))
            }
            batch.delete(db.collection("public_profiles").document(uid))
            batch.delete(db.collection("users").document(uid))
            batch.commit().await()

            withContext(NonCancellable) {
                try {
                    credentialManager.clearCredentialState(ClearCredentialStateRequest())
                } catch (e: Exception) {
                    Log.w("Auth", "Failed to clear credential state on delete: ${e.message}")
                } finally {
                    auth.signOut()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun attemptAutoSignIn(
        context: Context,
        credentialManager: CredentialManager,
        onAuthSuccess: () -> Unit,
        onUnauthenticated: () -> Unit,
        scope: CoroutineScope
    ) {
        if (auth.currentUser != null) {
            onAuthSuccess()
            return
        }
        val clientId = try {
            context.getString(R.string.default_web_client_id)
        } catch (_: Exception) {
            onUnauthenticated()
            return
        }
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(true)
            .setServerClientId(clientId)
            .setAutoSelectEnabled(true)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()
        scope.launch {
            try {
                val cred = credentialManager.getCredential(context, request).credential
                if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                    auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                    onAuthSuccess()
                } else {
                    onUnauthenticated()
                }
            } catch (_: Exception) {
                onUnauthenticated()
            }
        }
    }

    fun onGoogleSignInClicked(
        context: Context,
        credentialManager: CredentialManager,
        onAuthSuccess: () -> Unit,
        onAuthError: (String) -> Unit,
        scope: CoroutineScope,
        onAuthCancelled: () -> Unit = {}
    ) {
        val clientId = try {
            context.getString(R.string.default_web_client_id)
        } catch (_: Exception) {
            onAuthError("Google Sign-In configuration missing: default_web_client_id not found")
            return
        }
        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()
        scope.launch {
            try {
                val activity = context as? Activity
                    ?: run {
                        onAuthError("Activity context required for Google Sign-In")
                        return@launch
                    }
                val cred = credentialManager.getCredential(activity, request).credential
                if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                    auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                    onAuthSuccess()
                } else {
                    onAuthError("Unexpected credential type")
                }
            } catch (e: GetCredentialCancellationException) {
                Log.w("Auth", "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
                onAuthCancelled()
            } catch (e: Exception) {
                Log.e("Auth", "Google Sign-In failed", e)
                onAuthError(e.localizedMessage ?: "Sign in failed")
            }
        }
    }

    fun signOut(
        credentialManager: CredentialManager,
        scope: CoroutineScope,
        onSignOutComplete: () -> Unit = {}
    ) {
        scope.launch {
            withContext(NonCancellable) {
                try {
                    credentialManager.clearCredentialState(ClearCredentialStateRequest())
                } catch (e: Exception) {
                    Log.w("Auth", "Failed to clear credential state: ${e.message}")
                } finally {
                    auth.signOut()
                    onSignOutComplete()
                }
            }
        }
    }
}
