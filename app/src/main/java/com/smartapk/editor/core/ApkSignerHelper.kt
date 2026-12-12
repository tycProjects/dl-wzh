package com.smartapk.editor.core

import android.content.Context
import com.android.apksig.ApkSigner
import com.android.apksig.ApkVerifier
import org.bouncycastle.asn1.x500.X500Name
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder
import org.bouncycastle.jce.provider.BouncyCastleProvider
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder
import java.io.File
import java.math.BigInteger
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.Security
import java.security.cert.X509Certificate
import java.util.Date

object ApkSignerHelper {

    init {
        if (Security.getProvider(BouncyCastleProvider.PROVIDER_NAME) == null) {
            Security.addProvider(BouncyCastleProvider())
        }
    }

    fun signApkWithProfile(
        context: Context,
        inputApk: File,
        outputApk: File,
        keyAliasName: String = "smartkey",
        enableV1: Boolean = true,
        enableV2: Boolean = true,
        enableV3: Boolean = true
    ) {
        val ksFile = File(context.filesDir, "${keyAliasName}_v3.p12")
        val password = "smartapk123".toCharArray()

        val ks = KeyStore.getInstance("PKCS12")
        if (ksFile.exists()) {
            ksFile.inputStream().use { ks.load(it, password) }
        } else {
            ks.load(null, null)
            val kpg = KeyPairGenerator.getInstance("RSA")
            kpg.initialize(2048)
            val kp = kpg.generateKeyPair()
            val cert = generateSelfSignedCert(kp, keyAliasName)
            ks.setKeyEntry(keyAliasName, kp.private, password, arrayOf(cert))
            ksFile.outputStream().use { ks.store(it, password) }
        }

        val privateKey = ks.getKey(keyAliasName, password) as PrivateKey
        val cert = ks.getCertificate(keyAliasName) as X509Certificate

        val signerConfig = ApkSigner.SignerConfig.Builder(
            keyAliasName,
            privateKey,
            listOf(cert)
        ).build()

        ApkSigner.Builder(listOf(signerConfig))
            .setInputApk(inputApk)
            .setOutputApk(outputApk)
            .setV1SigningEnabled(enableV1)
            .setV2SigningEnabled(enableV2)
            .setV3SigningEnabled(enableV3)
            .build()
            .sign()
    }

    fun signApkWithDebugKey(context: Context, inputApk: File, outputApk: File) {
        signApkWithProfile(context, inputApk, outputApk, "smartkey", true, true, true)
    }

    private fun generateSelfSignedCert(kp: KeyPair, cn: String): X509Certificate {
        val now = System.currentTimeMillis()
        val owner = X500Name("CN=$cn, O=AbiAlMiqdad, C=YE")
        val builder = JcaX509v3CertificateBuilder(
            owner,
            BigInteger.valueOf(now),
            Date(now - 86_400_000L),
            Date(now + 1000L * 60 * 60 * 24 * 365 * 25),
            owner,
            kp.public
        )
        val signer = JcaContentSignerBuilder("SHA256WithRSAEncryption").build(kp.private)
        return JcaX509CertificateConverter().getCertificate(builder.build(signer))
    }

    fun verifyApk(apkFile: File): String {
        val result = ApkVerifier.Builder(apkFile).build().verify()
        val sb = StringBuilder()
        sb.append("حالة التحقق: ${if (result.isVerified) "صالح (Verified) ✓" else "غيرصالح ✗"}\n")
        sb.append("V1: ${result.isVerifiedUsingV1Scheme} | V2: ${result.isVerifiedUsingV2Scheme} | V3: ${result.isVerifiedUsingV3Scheme}\n\n")
        result.signerCertificates.forEachIndexed { idx, cert ->
            sb.append("الشهادة #${idx + 1}:\n")
            sb.append("Subject: ${cert.subjectDN}\n")
            sb.append("Issuer: ${cert.issuerDN}\n")
            sb.append("SHA-256: ${fingerprint(cert.encoded, "SHA-256")}\n")
            sb.append("SHA-1: ${fingerprint(cert.encoded, "SHA-1")}\n")
            sb.append("MD5: ${fingerprint(cert.encoded, "MD5")}\n\n")
        }
        if (result.errors.isNotEmpty()) {
            sb.append("الأخطاء:\n")
            result.errors.forEach { sb.append("- $it\n") }
        }
        return sb.toString()
    }

    fun fingerprint(bytes: ByteArray, algo: String): String {
        val digest = MessageDigest.getInstance(algo).digest(bytes)
        return digest.joinToString(":") { "%02X".format(it) }
    }
}
