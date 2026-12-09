package com.faris.island.security

import android.content.Context
import android.content.SharedPreferences
import android.provider.Settings
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Access gate DISABLED — always unlocked so the app can be used directly
 * without requiring an access code / kartu akses.
 * Original license verification is bypassed.
 */
object AccessGate {
    private const val PREFS = "access_v1"
    private const val KEY_ALIAS = "island_access_v1"
    private const val K_CODE = "code"
    private const val K_FAILS = "fails"
    private const val K_LOCK_UNTIL = "lock_until"
    private const val K_LAST_SEEN = "last_seen_ms"
    private const val DAY_MS = 86_400_000L

    @Volatile private var unlocked = true   // always unlocked
    @Volatile private var expiryDay = 0
    @Volatile private var deviceId: ByteArray? = null

    private fun prefs(ctx: Context): SharedPreferences =
        ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun deviceId(ctx: Context): ByteArray = deviceId ?: run {
        val aid = Settings.Secure.getString(ctx.contentResolver, Settings.Secure.ANDROID_ID).orEmpty()
        LicenseCodec.deviceIdFromSeed(aid + "|" + ctx.packageName).also { deviceId = it }
    }

    fun deviceIdText(ctx: Context): String = LicenseCodec.formatDeviceId(deviceId(ctx))

    /** Always returns true — access gate disabled. */
    fun isUnlocked(): Boolean = true

    /** No-op: access gate disabled, always unlocked. */
    fun init(ctx: Context) {
        unlocked = true
        expiryDay = 0
    }

    sealed class Attempt {
        object Success : Attempt()
        data class Rejected(val message: String) : Attempt()
        data class Throttled(val seconds: Int) : Attempt()
    }

    fun secondsLocked(ctx: Context): Int =
        ((prefs(ctx).getLong(K_LOCK_UNTIL, 0L) - System.currentTimeMillis()) / 1000L).toInt().coerceAtLeast(0)

    /**
     * Seperti [tryUnlock], tetapi untuk kode v2 lebih dulu meminta server aktivasi mengikat kode ke HP ini
     * (bila ACTIVATION_URL diisi). Kode yang tanda tangannya salah tidak pernah dikirim ke server.
     */
    suspend fun tryUnlockOnline(ctx: Context, input: String): Attempt {
        val wait = secondsLocked(ctx)
        if (wait > 0) return Attempt.Throttled(wait)
        if (ACTIVATION_URL.isNotBlank() && LicenseCodec.isDeviceFree(input)) {
            val now = System.currentTimeMillis()
            val local = LicenseCodec.verify(input, deviceId(ctx), (now / DAY_MS).toInt(), LICENSE_PUBLIC_KEY_B64)
            if (local is LicenseCodec.Result.Valid) {
                val outcome = withContext(Dispatchers.IO) {
                    ActivationClient.claim(ACTIVATION_URL, LicenseCodec.normalize(input), deviceIdText(ctx))
                }
                if (outcome is ActivationClient.Outcome.Denied) return Attempt.Rejected(outcome.message)
            }
        }
        return tryUnlock(ctx, input)
    }

    fun tryUnlock(ctx: Context, input: String): Attempt {
        val wait = secondsLocked(ctx)
        if (wait > 0) return Attempt.Throttled(wait)
        val now = System.currentTimeMillis()
        val result = LicenseCodec.verify(input, deviceId(ctx), (now / DAY_MS).toInt(), LICENSE_PUBLIC_KEY_B64)
        if (result is LicenseCodec.Result.Valid) {
            val saved = runCatching {
                prefs(ctx).edit()
                    .putString(K_CODE, encrypt(LicenseCodec.normalize(input)))
                    .putInt(K_FAILS, 0).putLong(K_LOCK_UNTIL, 0L)
                    .putLong(K_LAST_SEEN, now)
                    .commit()
            }.getOrDefault(false)
            if (!saved) return Attempt.Rejected("Kode benar, tetapi tidak dapat disimpan dengan aman di HP ini (Keystore bermasalah). Coba lagi atau mulai ulang HP.")
            expiryDay = result.expiryDay
            unlocked = true
            return Attempt.Success
        }
        if (result is LicenseCodec.Result.NotConfigured) {
            return Attempt.Rejected("Aplikasi ini belum disiapkan oleh admin (kunci publik kosong).")
        }
        // Wrong code: slow down guessing. 3 free tries, then 30 s, doubling up to 1 hour.
        val p = prefs(ctx)
        val fails = p.getInt(K_FAILS, 0) + 1
        val lockMs = if (fails >= 3) minOf(30_000L shl (fails - 3).coerceAtMost(7), 3_600_000L) else 0L
        p.edit().putInt(K_FAILS, fails).putLong(K_LOCK_UNTIL, if (lockMs > 0) now + lockMs else 0L).apply()
        val msg = when (result) {
            LicenseCodec.Result.WrongDevice -> "Kode lama ini dibuat untuk HP lain. Minta kode akses baru ke penjual."
            LicenseCodec.Result.Expired -> "Kode ini sudah kedaluwarsa. Minta kode baru ke penjual."
            LicenseCodec.Result.Malformed -> "Format kode salah. Periksa apakah kode tersalin utuh."
            else -> "Kode tidak valid."
        }
        return Attempt.Rejected(msg)
    }

    // ---- Keystore-backed storage (key never leaves the secure hardware/OS) ----------------------
    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return gen.generateKey()
    }

    private fun encrypt(plain: String): String {
        val c = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key()) }
        val ct = c.doFinal(plain.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(c.iv + ct, Base64.NO_WRAP)
    }

    private fun decrypt(stored: String?): String? {
        if (stored.isNullOrEmpty()) return null
        val all = Base64.decode(stored, Base64.NO_WRAP)
        if (all.size < 13) return null
        val c = Cipher.getInstance("AES/GCM/NoPadding")
            .apply { init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, all, 0, 12)) }
        return String(c.doFinal(all, 12, all.size - 12), Charsets.UTF_8)
    }
}
