package com.example.engine

import java.io.ByteArrayOutputStream
import java.math.BigInteger
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.Signature
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Pure-Kotlin DER ASN.1 builder for generating RSA-2048 self-signed X.509 certificates
 * and PKCS#7 SignedData blocks (for APK v1 + v2 signing) with zero external dependencies.
 */
object Asn1Der {

    fun tag(tag: Int, content: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(tag)
        writeLength(out, content.size)
        out.write(content)
        return out.toByteArray()
    }

    fun sequence(vararg items: ByteArray): ByteArray = tag(0x30, concat(*items))
    fun set(vararg items: ByteArray): ByteArray = tag(0x31, concat(*items))
    fun explicit(contextIndex: Int, content: ByteArray): ByteArray = tag(0xA0 or contextIndex, content)
    fun integer(value: BigInteger): ByteArray = tag(0x02, value.toByteArray())
    fun integer(value: Long): ByteArray = integer(BigInteger.valueOf(value))
    fun octetString(bytes: ByteArray): ByteArray = tag(0x04, bytes)
    fun nullTag(): ByteArray = byteArrayOf(0x05, 0x00)
    fun utf8String(s: String): ByteArray = tag(0x0C, s.toByteArray(Charsets.UTF_8))
    fun printableString(s: String): ByteArray = tag(0x13, s.toByteArray(Charsets.US_ASCII))
    fun utcTime(date: Date): ByteArray {
        val fmt = SimpleDateFormat("yyMMddHHmmss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return tag(0x17, fmt.format(date).toByteArray(Charsets.US_ASCII))
    }

    fun oid(vararg arcs: Int): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(arcs[0] * 40 + arcs[1])
        for (i in 2 until arcs.size) {
            writeBase128(out, arcs[i])
        }
        return tag(0x06, out.toByteArray())
    }

    fun bitString(bytes: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(0) // unused bits = 0
        out.write(bytes)
        return tag(0x03, out.toByteArray())
    }

    private fun writeBase128(out: ByteArrayOutputStream, value: Int) {
        if (value == 0) {
            out.write(0)
            return
        }
        val stack = IntArray(5)
        var n = value
        var count = 0
        while (n > 0) {
            stack[count++] = n and 0x7F
            n = n ushr 7
        }
        for (i in count - 1 downTo 0) {
            var b = stack[i]
            if (i > 0) b = b or 0x80
            out.write(b)
        }
    }

    private fun writeLength(out: ByteArrayOutputStream, len: Int) {
        if (len < 0x80) {
            out.write(len)
        } else {
            val bytes = mutableListOf<Int>()
            var n = len
            while (n > 0) {
                bytes.add(n and 0xFF)
                n = n ushr 8
            }
            out.write(0x80 or bytes.size)
            for (i in bytes.size - 1 downTo 0) {
                out.write(bytes[i])
            }
        }
    }

    fun concat(vararg arrays: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        for (a in arrays) out.write(a)
        return out.toByteArray()
    }

    // Standard OIDs
    val OID_SHA256_WITH_RSA = oid(1, 2, 840, 113549, 1, 1, 11)
    val OID_RSA_ENCRYPTION = oid(1, 2, 840, 113549, 1, 1, 1)
    val OID_SHA256 = oid(2, 16, 840, 1, 101, 3, 4, 2, 1)
    val OID_DATA = oid(1, 2, 840, 113549, 1, 7, 1)
    val OID_SIGNED_DATA = oid(1, 2, 840, 113549, 1, 7, 2)
    val OID_CN = oid(2, 5, 4, 3)
    val OID_O = oid(2, 5, 4, 10)
    val OID_C = oid(2, 5, 4, 6)

    data class SigningIdentity(
        val privateKey: PrivateKey,
        val certificate: X509Certificate,
        val sha256Fingerprint: String
    )

    fun generateRsaIdentity(commonName: String = "ForgeAPK Studio", org: String = "ForgeAPK"): SigningIdentity {
        val kpg = KeyPairGenerator.getInstance("RSA")
        kpg.initialize(2048)
        val kp = kpg.generateKeyPair()
        val cert = buildSelfSignedX509(kp, commonName, org)
        return SigningIdentity(
            privateKey = kp.private,
            certificate = cert,
            sha256Fingerprint = sha256Hex(cert.encoded)
        )
    }

    fun loadIdentity(privateKeyBytes: ByteArray, certBytes: ByteArray): SigningIdentity {
        val kf = KeyFactory.getInstance("RSA")
        val privateKey = kf.generatePrivate(PKCS8EncodedKeySpec(privateKeyBytes))
        val cf = CertificateFactory.getInstance("X.509")
        val cert = cf.generateCertificate(certBytes.inputStream()) as X509Certificate
        return SigningIdentity(
            privateKey = privateKey,
            certificate = cert,
            sha256Fingerprint = sha256Hex(cert.encoded)
        )
    }

    private fun buildSelfSignedX509(kp: KeyPair, cn: String, org: String): X509Certificate {
        val now = System.currentTimeMillis()
        val notBefore = Date(now - 24L * 60 * 60 * 1000)
        val notAfter = Date(now + 365L * 25 * 24 * 60 * 60 * 1000) // 25 years
        val serial = BigInteger.valueOf(now and 0x7FFFFFFFFFFFFFFFL).max(BigInteger.ONE)

        val name = sequence(
            set(sequence(OID_CN, utf8String(cn))),
            set(sequence(OID_O, utf8String(org))),
            set(sequence(OID_C, printableString("ID")))
        )
        val sigAlgId = sequence(OID_SHA256_WITH_RSA, nullTag())
        val validity = sequence(utcTime(notBefore), utcTime(notAfter))
        val spki = kp.public.encoded

        val tbsCert = sequence(
            explicit(0, integer(2)), // v3
            integer(serial),
            sigAlgId,
            name, // issuer
            validity,
            name, // subject
            spki
        )

        val sig = Signature.getInstance("SHA256withRSA").apply {
            initSign(kp.private)
            update(tbsCert)
        }.sign()

        val fullCertBytes = sequence(tbsCert, sigAlgId, bitString(sig))
        val cf = CertificateFactory.getInstance("X.509")
        return cf.generateCertificate(fullCertBytes.inputStream()) as X509Certificate
    }

    /**
     * Generates a DER-encoded PKCS#7 ContentInfo(SignedData) for META-INF/CERT.RSA
     * signing the provided CERT.SF bytes.
     */
    fun createPkcs7Signature(sfBytes: ByteArray, identity: SigningIdentity): ByteArray {
        val certEncoded = identity.certificate.encoded
        val cf = CertificateFactory.getInstance("X.509")
        val x509 = cf.generateCertificate(certEncoded.inputStream()) as X509Certificate

        // Extract issuer & serial from X509Certificate cleanly via principal/serial
        val signerSerial = integer(x509.serialNumber)
        // Parse issuer bytes directly from TBSCertificate (sequence index 3)
        val issuerBytes = extractIssuerFromCert(certEncoded)

        val digestAlgId = sequence(OID_SHA256, nullTag())
        val sigAlgId = sequence(OID_RSA_ENCRYPTION, nullTag())

        val signatureBytes = Signature.getInstance("SHA256withRSA").apply {
            initSign(identity.privateKey)
            update(sfBytes)
        }.sign()

        val signerInfo = sequence(
            integer(1), // version = 1 (IssuerAndSerialNumber)
            sequence(issuerBytes, signerSerial),
            digestAlgId,
            sigAlgId,
            octetString(signatureBytes)
        )

        val signedData = sequence(
            integer(1), // version = 1
            set(digestAlgId),
            sequence(OID_DATA), // detached contentInfo
            explicit(0, certEncoded), // certificates [0] IMPLICIT
            set(signerInfo)
        )

        return sequence(
            OID_SIGNED_DATA,
            explicit(0, signedData)
        )
    }

    private fun extractIssuerFromCert(certBytes: ByteArray): ByteArray {
        // Certificate ::= SEQUENCE { tbsCertificate, signatureAlgorithm, signatureValue }
        var pos = skipTagAndLength(certBytes, 0) // enter Certificate
        pos = skipTagAndLength(certBytes, pos) // enter tbsCertificate
        // Element 0: [0] EXPLICIT Version
        pos = skipElement(certBytes, pos)
        // Element 1: serialNumber
        pos = skipElement(certBytes, pos)
        // Element 2: signature algorithm
        pos = skipElement(certBytes, pos)
        // Element 3: issuer Name
        val start = pos
        val end = skipElement(certBytes, pos)
        return certBytes.copyOfRange(start, end)
    }

    private fun skipTagAndLength(data: ByteArray, offset: Int): Int {
        var pos = offset + 1
        val lenByte = data[pos++].toInt() and 0xFF
        if (lenByte >= 0x80) {
            pos += (lenByte and 0x7F)
        }
        return pos
    }

    private fun skipElement(data: ByteArray, offset: Int): Int {
        var pos = offset + 1
        val lenByte = data[pos++].toInt() and 0xFF
        val len: Int
        if (lenByte < 0x80) {
            len = lenByte
        } else {
            val numBytes = lenByte and 0x7F
            var acc = 0
            for (i in 0 until numBytes) {
                acc = (acc shl 8) or (data[pos++].toInt() and 0xFF)
            }
            len = acc
        }
        return pos + len
    }

    fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString(":") { "%02X".format(it) }
    }
}
