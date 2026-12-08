package com.faris.island.security

import java.security.KeyFactory
import java.security.MessageDigest
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import java.util.Base64

/**
 * Pure (Android-free) verifier for admin-issued access codes.
 *
 * Code = Base32( payload || ECDSA-P256-SHA256 signature ).
 *   Version 2 (current, NOT device-bound), payload = 7 bytes:
 *     [0] version (2) | [1..4] random serial (identifies the buyer in the admin's history) |
 *     [5..6] expiry day, big-endian, days since 1970-01-01 (0 = never expires)
 *   Version 1 (legacy, device-bound), payload = 11 bytes:
 *     [0] version (1) | [1..8] device id | [9..10] expiry day
 * The signature covers DOMAIN || payload. Only the admin's PRIVATE key (never in the app) can make
 * a valid code; the app only holds the PUBLIC key, so reading or repackaging the app does not let
 * anyone create codes. A v2 code works on any phone (the admin sends it to the buyer); a v1 code
 * only works on the device id it was made for.
 */
object LicenseCodec {
    private val DOMAIN = "ISLAND-ACCESS-v1".toByteArray(Charsets.US_ASCII)
    const val PAYLOAD_LEN_V1 = 11
    const val PAYLOAD_LEN_V2 = 7
    const val DEVICE_ID_LEN = 8

    sealed class Result {
        data class Valid(val expiryDay: Int) : Result()
        object Malformed : Result()
        object WrongDevice : Result()
        object Expired : Result()
        object BadSignature : Result()
        object NotConfigured : Result()
    }

    private const val ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"

    /** Uppercase, drop separators, and fix the look-alikes 0->O and 1->I that Base32 never uses. */
    /** True untuk kode v2 (tanpa ID perangkat), yang perlu diaktifkan di server aktivasi. */
    fun isDeviceFree(input: String): Boolean = base32Decode(normalize(input))?.firstOrNull()?.toInt() == 2

    fun normalize(input: String): String = buildString {
        for (c in input.uppercase()) {
            when {
                c == '-' || c.isWhitespace() -> {}
                c == '0' -> append('O')
                c == '1' -> append('I')
                else -> append(c)
            }
        }
    }

    fun base32Decode(text: String): ByteArray? {
        var buffer = 0
        var bits = 0
        val out = java.io.ByteArrayOutputStream()
        for (c in text) {
            val v = ALPHABET.indexOf(c)
            if (v < 0) return null
            buffer = (buffer shl 5) or v
            bits += 5
            if (bits >= 8) {
                bits -= 8
                out.write((buffer shr bits) and 0xFF)
            }
        }
        return out.toByteArray()
    }

    fun deviceIdFromSeed(seed: String): ByteArray =
        MessageDigest.getInstance("SHA-256").digest(("island-device-v1|$seed").toByteArray(Charsets.UTF_8))
            .copyOfRange(0, DEVICE_ID_LEN)

    fun formatDeviceId(id: ByteArray): String =
        id.joinToString("") { "%02X".format(it) }.chunked(4).joinToString("-")

    /** @param nowDay days since 1970-01-01 (UTC). */
    fun verify(code: String, deviceId: ByteArray, nowDay: Int, publicKeyBase64: String): Result {
        if (publicKeyBase64.isBlank()) return Result.NotConfigured
        val raw = base32Decode(normalize(code)) ?: return Result.Malformed
        if (raw.isEmpty()) return Result.Malformed
        val version = raw[0].toInt()
        val payloadLen = when (version) {
            1 -> PAYLOAD_LEN_V1
            2 -> PAYLOAD_LEN_V2
            else -> return Result.Malformed
        }
        if (raw.size < payloadLen + 8 || raw.size > 200) return Result.Malformed
        val payload = raw.copyOfRange(0, payloadLen)
        val sig = raw.copyOfRange(payloadLen, raw.size)
        val ok = runCatching {
            val key = KeyFactory.getInstance("EC")
                .generatePublic(X509EncodedKeySpec(Base64.getDecoder().decode(publicKeyBase64.trim())))
            Signature.getInstance("SHA256withECDSA").run {
                initVerify(key)
                update(DOMAIN)
                update(payload)
                verify(sig)
            }
        }.getOrDefault(false)
        if (!ok) return Result.BadSignature
        // Signature is genuine: only now look at what it says.
        if (version == 1) {
            val codeDevice = payload.copyOfRange(1, 1 + DEVICE_ID_LEN)
            if (!MessageDigest.isEqual(codeDevice, deviceId)) return Result.WrongDevice
        }
        val at = payloadLen - 2
        val expiry = ((payload[at].toInt() and 0xFF) shl 8) or (payload[at + 1].toInt() and 0xFF)
        if (expiry != 0 && nowDay > expiry) return Result.Expired
        return Result.Valid(expiry)
    }
}
