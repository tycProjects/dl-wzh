package com.hoangsub.app.network

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/** Stores the self-hosted backend URL/token encrypted on-device. Provider keys remain server-side. */
class SecureApiSettings(context: Context) {
    private val masterKey = MasterKey.Builder(context)
        .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
        .build()
    private val prefs = EncryptedSharedPreferences.create(
        context,
        "hoang_sub_secure_settings",
        masterKey,
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )

    var backendUrl: String
        get() = prefs.getString("backend_url", "") ?: ""
        set(value) { prefs.edit().putString("backend_url", value.trim()).apply() }

    var appToken: String
        get() = prefs.getString("app_token", "") ?: ""
        set(value) { prefs.edit().putString("app_token", value).apply() }
}
