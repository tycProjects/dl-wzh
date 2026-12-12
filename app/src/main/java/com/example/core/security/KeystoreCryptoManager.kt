package com.example.core.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.nio.ByteBuffer
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

interface CryptoManager {
  fun encrypt(plaintext: String): String

  fun decrypt(ciphertext: String): String?
}

@Singleton
class KeystoreCryptoManager @Inject constructor() : CryptoManager {

  companion object {
    private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
    private const val KEY_ALIAS = "zipexplorer_session_master_key"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_LENGTH_BITS = 128
    private const val IV_LENGTH_BYTES = 12
    private const val PREFIX_KEYSTORE = "ks1:"
  }

  private val fallbackRandom = SecureRandom()

  override fun encrypt(plaintext: String): String {
    if (plaintext.isEmpty()) return ""
    val key = getOrCreateKeystoreKey()
    val cipher = Cipher.getInstance(TRANSFORMATION)
    cipher.init(Cipher.ENCRYPT_MODE, key)
    val iv = cipher.iv
    val encrypted = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))

    val packed =
      ByteBuffer.allocate(4 + iv.size + encrypted.size)
        .putInt(iv.size)
        .put(iv)
        .put(encrypted)
        .array()
    return PREFIX_KEYSTORE + Base64.encodeToString(packed, Base64.NO_WRAP)
  }

  override fun decrypt(ciphertext: String): String? {
    if (ciphertext.isEmpty()) return null
    if (!ciphertext.startsWith(PREFIX_KEYSTORE)) return null
    return runCatching {
        val raw = Base64.decode(ciphertext.removePrefix(PREFIX_KEYSTORE), Base64.NO_WRAP)
        val buffer = ByteBuffer.wrap(raw)
        val ivLen = buffer.int
        if (ivLen <= 0 || ivLen > 32) return null
        val iv = ByteArray(ivLen)
        buffer.get(iv)
        val encrypted = ByteArray(buffer.remaining())
        buffer.get(encrypted)

        val key = getOrCreateKeystoreKey()
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
        String(cipher.doFinal(encrypted), Charsets.UTF_8)
      }
      .getOrNull()
  }

  private fun getOrCreateKeystoreKey(): SecretKey {
    val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
    val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
    if (existing != null) return existing

    val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
    val spec =
      KeyGenParameterSpec.Builder(
          KEY_ALIAS,
          KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
        .setKeySize(256)
        .setRandomizedEncryptionRequired(true)
        .build()
    keyGen.init(spec)
    return keyGen.generateKey()
  }

  fun generateSecureRandomHex(byteCount: Int = 32): String {
    val bytes = ByteArray(byteCount)
    fallbackRandom.nextBytes(bytes)
    return bytes.joinToString("") { "%02x".format(it) }
  }
}
