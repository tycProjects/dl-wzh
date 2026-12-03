package com.modwanz.wanzify.util

import android.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Provides runtime-decrypted API credentials using AES-256-GCM
 * with split XOR key reconstruction so no plaintext key exists in source or DEX strings.
 */
object SecureKeyProvider {

    private val pA = intArrayOf(62, 166, 200, 46, 116, 3, 164, 20, 56, 60, 169, 91, 24, 110, 119, 156, 212, 169, 11, 255, 227, 176, 232, 128, 102, 228, 247, 29, 9, 155, 225, 135)
    private val pB = intArrayOf(182, 105, 135, 31, 104, 237, 19, 15, 47, 31, 77, 89, 241, 33, 138, 153, 95, 140, 148, 209, 207, 18, 67, 177, 108, 102, 161, 236, 151, 153, 118, 164)

    private const val IV_B64 = "V9Iegn79yPSZ+N+X"
    private const val PAYLOAD_B64 = "CCj/aH8wPAxiyx+FIWz4vphAm6Jd3t5bBkRkjeXaXXDSnidMHwm7CPvM+dC7m/DUwMma/OkP7g=="

    @Volatile
    private var cachedKey: String? = null

    fun getYoutubeApiKey(): String {
        cachedKey?.let { return it }
        return synchronized(this) {
            cachedKey?.let { return@synchronized it }
            val keyBytes = ByteArray(pA.size) { i -> (pA[i] xor pB[i]).toByte() }
            val ivBytes = Base64.decode(IV_B64, Base64.NO_WRAP)
            val cipherBytes = Base64.decode(PAYLOAD_B64, Base64.NO_WRAP)

            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            val secretKey = SecretKeySpec(keyBytes, "AES")
            val gcmSpec = GCMParameterSpec(128, ivBytes)
            cipher.init(Cipher.DECRYPT_MODE, secretKey, gcmSpec)

            val plain = String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
            keyBytes.fill(0)
            cachedKey = plain
            plain
        }
    }
}
