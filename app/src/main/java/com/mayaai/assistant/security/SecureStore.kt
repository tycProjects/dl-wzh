package com.mayaai.assistant.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

sealed interface SecureRead {
    data object Missing : SecureRead
    data class Value(val value: String) : SecureRead

    /** Stored bytes exist but cannot be decrypted (key lost/invalidated or data damaged). */
    data object Corrupted : SecureRead
}

class SecureStoreException(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * Encrypted key/value store.
 *
 * Values are encrypted with AES-256-GCM using a non-exportable key held in the Android Keystore.
 * Only "IV || ciphertext" (Base64) is written to SharedPreferences, never plain text.
 * This class never logs values.
 */
class SecureStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val lock = Any()

    fun put(name: String, value: String) {
        synchronized(lock) {
            val encrypted = try {
                encrypt(value.toByteArray(Charsets.UTF_8))
            } catch (first: Exception) {
                // A broken/invalidated key: recreate it once and retry.
                resetKey()
                try {
                    encrypt(value.toByteArray(Charsets.UTF_8))
                } catch (second: Exception) {
                    throw SecureStoreException("Secure storage is unavailable on this device", second)
                }
            }
            val ok = prefs.edit().putString(name, Base64.encodeToString(encrypted, Base64.NO_WRAP)).commit()
            if (!ok) throw SecureStoreException("Could not write secure storage")
        }
    }

    fun read(name: String): SecureRead = synchronized(lock) {
        val stored = prefs.getString(name, null) ?: return SecureRead.Missing
        try {
            val bytes = Base64.decode(stored, Base64.NO_WRAP)
            SecureRead.Value(String(decrypt(bytes), Charsets.UTF_8))
        } catch (e: Exception) {
            Log.w(TAG, "Stored entry '$name' could not be decrypted") // name only, never the value
            SecureRead.Corrupted
        }
    }

    fun remove(name: String) {
        synchronized(lock) { prefs.edit().remove(name).commit() }
    }

    // ---- crypto ----

    private fun encrypt(plain: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = cipher.iv
        return iv + cipher.doFinal(plain)
    }

    private fun decrypt(data: ByteArray): ByteArray {
        require(data.size > IV_SIZE) { "ciphertext too short" }
        val iv = data.copyOfRange(0, IV_SIZE)
        val body = data.copyOfRange(IV_SIZE, data.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(TAG_BITS, iv))
        return cipher.doFinal(body)
    }

    private fun keyStore(): KeyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }

    private fun getOrCreateKey(): SecretKey {
        val ks = keyStore()
        (ks.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return generator.generateKey()
    }

    private fun resetKey() {
        try {
            keyStore().deleteEntry(KEY_ALIAS)
        } catch (e: Exception) {
            Log.w(TAG, "Could not reset keystore key")
        }
    }

    private companion object {
        const val TAG = "SecureStore"
        const val PREFS_NAME = "maya_secure_store"
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val KEY_ALIAS = "maya_ai_master_key"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_SIZE = 12
        const val TAG_BITS = 128
    }
}
