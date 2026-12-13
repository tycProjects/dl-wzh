package com.hoangsub.app.data

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.security.GeneralSecurityException

/**
 * Lưu bí mật (token backend, API key nhà cung cấp AI) bằng EncryptedSharedPreferences
 * (Android Keystore). Không có bí mật nào nằm trong mã nguồn.
 */
class SecretStore(context: Context) {

    private val prefs: SharedPreferences? = try {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            context,
            FILE_NAME,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    } catch (e: GeneralSecurityException) {
        null
    } catch (e: Exception) {
        null
    }

    val isAvailable: Boolean get() = prefs != null

    private var cache: MutableMap<String, String> = mutableMapOf()

    fun get(key: String): String = prefs?.getString(key, null) ?: cache[key] ?: ""

    fun put(key: String, value: String) {
        cache[key] = value
        prefs?.edit()?.putString(key, value)?.apply()
    }

    fun remove(key: String) {
        cache.remove(key)
        prefs?.edit()?.remove(key)?.apply()
    }

    fun providerKeys(): Map<String, String> {
        val result = mutableMapOf<String, String>()
        prefs?.all?.forEach { (k, v) ->
            if (k.startsWith(PROVIDER_PREFIX) && v is String && v.isNotBlank()) {
                result[k.removePrefix(PROVIDER_PREFIX)] = v
            }
        }
        return result
    }

    fun setProviderKey(providerId: String, key: String) {
        if (key.isBlank()) remove(PROVIDER_PREFIX + providerId) else put(PROVIDER_PREFIX + providerId, key)
    }

    companion object {
        private const val FILE_NAME = "hoangsub_secrets"
        const val KEY_BACKEND_TOKEN = "backend_token"
        const val KEY_AI_KEY = "ai_key"
        private const val PROVIDER_PREFIX = "provider_key_"
    }
}
