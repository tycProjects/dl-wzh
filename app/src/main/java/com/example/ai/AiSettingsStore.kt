package com.example.ai

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Menyimpan pengaturan AI. API key dienkripsi AES-256-GCM dengan kunci yang
 * terkunci di Android Keystore (tidak bisa diekspor), lalu disimpan di
 * SharedPreferences privat. File ini dikecualikan dari backup (lihat backup_rules.xml).
 */
class AiSettingsStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences("forge_ai_secure", Context.MODE_PRIVATE)

    fun load(): AiSettings {
        val provider = runCatching {
            AiProvider.valueOf(prefs.getString(K_PROVIDER, null) ?: "")
        }.getOrDefault(AiProvider.GEMINI)
        return AiSettings(
            provider = provider,
            model = prefs.getString(K_MODEL, null) ?: provider.defaultModel,
            baseUrl = prefs.getString(K_BASE_URL, null) ?: provider.defaultBaseUrl,
            apiKey = prefs.getString(K_KEY, null)?.let { SecretBox.decrypt(it) }.orEmpty()
        )
    }

    /** @throws AiException bila kunci tidak bisa dienkripsi di perangkat ini. */
    fun save(settings: AiSettings) {
        val encrypted = if (settings.apiKey.isBlank()) {
            ""
        } else {
            SecretBox.encrypt(settings.apiKey.trim())
                ?: throw AiException("API key tidak dapat disimpan dengan aman di perangkat ini.")
        }
        prefs.edit()
            .putString(K_PROVIDER, settings.provider.name)
            .putString(K_MODEL, settings.model.trim())
            .putString(K_BASE_URL, settings.baseUrl.trim())
            .putString(K_KEY, encrypted)
            .apply()
    }

    private companion object {
        const val K_PROVIDER = "provider"
        const val K_MODEL = "model"
        const val K_BASE_URL = "base_url"
        const val K_KEY = "api_key_enc"
    }
}

private object SecretBox {
    private const val ALIAS = "forgeapk_ai_key_v1"
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val TRANSFORM = "AES/GCM/NoPadding"
    private const val IV_SIZE = 12

    private fun secretKey(): SecretKey {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (ks.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        gen.init(
            KeyGenParameterSpec.Builder(
                ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return gen.generateKey()
    }

    fun encrypt(plain: String): String? = runCatching {
        val cipher = Cipher.getInstance(TRANSFORM)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val ct = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        Base64.encodeToString(cipher.iv + ct, Base64.NO_WRAP)
    }.getOrNull()

    fun decrypt(encoded: String): String = runCatching {
        if (encoded.isBlank()) return ""
        val all = Base64.decode(encoded, Base64.NO_WRAP)
        val iv = all.copyOfRange(0, IV_SIZE)
        val ct = all.copyOfRange(IV_SIZE, all.size)
        val cipher = Cipher.getInstance(TRANSFORM)
        cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(128, iv))
        String(cipher.doFinal(ct), Charsets.UTF_8)
    }.getOrDefault("")
}
