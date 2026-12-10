package com.example.data.local

import android.content.Context
import android.util.Base64
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.accountDataStore: DataStore<Preferences> by
  preferencesDataStore(name = "alun_accounts")

@JsonClass(generateAdapter = true)
data class StoredLocalAccount(
  val uid: String,
  val displayName: String,
  val email: String,
  val saltBase64: String,
  val passwordHashBase64: String,
  val createdAt: Long = System.currentTimeMillis(),
)

@JsonClass(generateAdapter = true)
data class ActiveAccountSession(
  val uid: String,
  val displayName: String,
  val email: String?,
  val photoUrl: String? = null,
  val providerId: String = "local",
  val isFirebaseBacked: Boolean = false,
)

object PasswordHasher {
  private const val ITERATIONS = 120_000
  private const val KEY_LENGTH_BITS = 256
  private val secureRandom = SecureRandom()

  fun generateSalt(): ByteArray = ByteArray(16).also { secureRandom.nextBytes(it) }

  fun hashPassword(password: String, salt: ByteArray): ByteArray {
    val spec = PBEKeySpec(password.toCharArray(), salt, ITERATIONS, KEY_LENGTH_BITS)
    return try {
      val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
      factory.generateSecret(spec).encoded
    } finally {
      spec.clearPassword()
    }
  }

  fun verifyPassword(password: String, salt: ByteArray, expectedHash: ByteArray): Boolean {
    val candidate = hashPassword(password, salt)
    return MessageDigest.isEqual(candidate, expectedHash)
  }

  fun encodeBase64(bytes: ByteArray): String =
    Base64.encodeToString(bytes, Base64.NO_WRAP)

  fun decodeBase64(encoded: String): ByteArray =
    Base64.decode(encoded, Base64.NO_WRAP)
}

sealed interface LocalAuthResult {
  data class Success(val session: ActiveAccountSession) : LocalAuthResult
  data object EmailAlreadyRegistered : LocalAuthResult
  data object AccountNotFound : LocalAuthResult
  data object InvalidPassword : LocalAuthResult
}

class LocalAccountStore(private val context: Context) {
  private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
  private val accountsListType =
    Types.newParameterizedType(List::class.java, StoredLocalAccount::class.java)
  private val accountsAdapter = moshi.adapter<List<StoredLocalAccount>>(accountsListType)
  private val sessionAdapter = moshi.adapter(ActiveAccountSession::class.java)

  private val keyAccountsJson = stringPreferencesKey("registered_accounts_json")
  private val keyActiveSessionJson = stringPreferencesKey("active_session_json")

  val activeSession: Flow<ActiveAccountSession?> =
    context.accountDataStore.data.map { prefs ->
      val raw = prefs[keyActiveSessionJson] ?: return@map null
      runCatching { sessionAdapter.fromJson(raw) }.getOrNull()
    }

  suspend fun registerAccount(
    displayName: String,
    email: String,
    password: String,
  ): LocalAuthResult {
    val normalizedEmail = email.trim().lowercase()
    val cleanName = displayName.trim().ifBlank { "Pengguna Wavely" }.take(100)
    val prefs = context.accountDataStore.data.first()
    val existingList = parseAccounts(prefs[keyAccountsJson])
    if (existingList.any { it.email.equals(normalizedEmail, ignoreCase = true) }) {
      return LocalAuthResult.EmailAlreadyRegistered
    }

    val salt = PasswordHasher.generateSalt()
    val hash = PasswordHasher.hashPassword(password, salt)
    val uid = "local_${normalizedEmail.hashCode().toUInt().toString(16)}_${System.currentTimeMillis()}"
    val record =
      StoredLocalAccount(
        uid = uid,
        displayName = cleanName,
        email = normalizedEmail,
        saltBase64 = PasswordHasher.encodeBase64(salt),
        passwordHashBase64 = PasswordHasher.encodeBase64(hash),
      )
    val session =
      ActiveAccountSession(
        uid = uid,
        displayName = cleanName,
        email = normalizedEmail,
        photoUrl = null,
        providerId = "email",
        isFirebaseBacked = false,
      )

    context.accountDataStore.edit { mutable ->
      mutable[keyAccountsJson] = accountsAdapter.toJson(existingList + record)
      mutable[keyActiveSessionJson] = sessionAdapter.toJson(session)
    }
    return LocalAuthResult.Success(session)
  }

  suspend fun signInAccount(email: String, password: String): LocalAuthResult {
    val normalizedEmail = email.trim().lowercase()
    val prefs = context.accountDataStore.data.first()
    val existingList = parseAccounts(prefs[keyAccountsJson])
    val account =
      existingList.firstOrNull { it.email.equals(normalizedEmail, ignoreCase = true) }
        ?: return LocalAuthResult.AccountNotFound

    val salt = PasswordHasher.decodeBase64(account.saltBase64)
    val expectedHash = PasswordHasher.decodeBase64(account.passwordHashBase64)
    if (!PasswordHasher.verifyPassword(password, salt, expectedHash)) {
      return LocalAuthResult.InvalidPassword
    }

    val session =
      ActiveAccountSession(
        uid = account.uid,
        displayName = account.displayName,
        email = account.email,
        photoUrl = null,
        providerId = "email",
        isFirebaseBacked = false,
      )
    context.accountDataStore.edit { mutable ->
      mutable[keyActiveSessionJson] = sessionAdapter.toJson(session)
    }
    return LocalAuthResult.Success(session)
  }

  suspend fun setActiveSession(session: ActiveAccountSession?) {
    context.accountDataStore.edit { mutable ->
      if (session == null) mutable.remove(keyActiveSessionJson)
      else mutable[keyActiveSessionJson] = sessionAdapter.toJson(session)
    }
  }

  suspend fun clearActiveSession() {
    context.accountDataStore.edit { mutable ->
      mutable.remove(keyActiveSessionJson)
    }
  }

  private fun parseAccounts(raw: String?): List<StoredLocalAccount> {
    if (raw.isNullOrBlank()) return emptyList()
    return runCatching { accountsAdapter.fromJson(raw) }.getOrNull().orEmpty()
  }
}
