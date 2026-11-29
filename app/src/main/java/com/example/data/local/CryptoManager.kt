package com.example.data.local

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class CryptoManager {

    private val keyStore: KeyStore? by lazy {
        runCatching {
            KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        }.onFailure {
            Log.e(TAG, "Failed to initialize AndroidKeyStore", it)
        }.getOrNull()
    }

    fun encrypt(plainText: String): String {
        if (plainText.isBlank()) return ""
        return try {
            val secretKey = getOrCreateSecretKey()
                ?: return fallbackEncode(plainText)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, secretKey)
            val iv = cipher.iv
            val encryptedBytes = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
            val ivEncoded = Base64.encodeToString(iv, Base64.NO_WRAP)
            val dataEncoded = Base64.encodeToString(encryptedBytes, Base64.NO_WRAP)
            "$AES_PREFIX$ivEncoded:$dataEncoded"
        } catch (e: Exception) {
            Log.e(TAG, "Keystore encryption failed, using fallback encoding", e)
            fallbackEncode(plainText)
        }
    }

    fun decrypt(cipherText: String): String {
        if (cipherText.isBlank()) return ""
        if (cipherText.startsWith(FALLBACK_PREFIX)) {
            return fallbackDecode(cipherText)
        }
        val payload = cipherText.removePrefix(AES_PREFIX)
        if (!payload.contains(":")) return ""
        return try {
            val secretKey = getOrCreateSecretKey() ?: return ""
            val parts = payload.split(":", limit = 2)
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val encryptedBytes = Base64.decode(parts[1], Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            val spec = GCMParameterSpec(128, iv)
            cipher.init(Cipher.DECRYPT_MODE, secretKey, spec)
            String(cipher.doFinal(encryptedBytes), Charsets.UTF_8)
        } catch (e: Exception) {
            Log.e(TAG, "Decryption failed", e)
            ""
        }
    }

    private fun getOrCreateSecretKey(): SecretKey? {
        val ks = keyStore ?: return null
        val existingKey = runCatching {
            ks.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry
        }.getOrNull()
        if (existingKey != null) {
            return existingKey.secretKey
        }
        return runCatching {
            val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
            val spec = KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
            keyGenerator.init(spec)
            keyGenerator.generateKey()
        }.onFailure {
            Log.e(TAG, "Key generation failed", it)
        }.getOrNull()
    }

    private fun fallbackEncode(plainText: String): String {
        val encoded = Base64.encodeToString(plainText.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
        return "$FALLBACK_PREFIX$encoded"
    }

    private fun fallbackDecode(encoded: String): String {
        return runCatching {
            val raw = encoded.removePrefix(FALLBACK_PREFIX)
            String(Base64.decode(raw, Base64.NO_WRAP), Charsets.UTF_8)
        }.getOrDefault("")
    }

    companion object {
        private const val TAG = "CryptoManager"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "iq_edit_api_key_master_aes"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val AES_PREFIX = "aes:"
        private const val FALLBACK_PREFIX = "fbk:"
    }
}
