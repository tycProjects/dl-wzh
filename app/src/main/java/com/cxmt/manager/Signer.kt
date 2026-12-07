package com.cxmt.manager

import android.content.Context
import com.android.apksig.ApkSigner
import java.io.File
import java.security.KeyStore
import java.security.PrivateKey
import java.security.cert.X509Certificate

/** Assina APKs (v1 + v2 + v3) com a chave embutida em res/raw/yuyo_key.p12. */
object Signer {
    private const val PASS = "yuyomanager"
    private const val ALIAS = "yuyo"

    fun sign(ctx: Context, input: File, output: File) {
        val ks = KeyStore.getInstance("PKCS12")
        ctx.resources.openRawResource(R.raw.yuyo_key).use { ks.load(it, PASS.toCharArray()) }
        val key = ks.getKey(ALIAS, PASS.toCharArray()) as PrivateKey
        val cert = ks.getCertificate(ALIAS) as X509Certificate
        val cfg = ApkSigner.SignerConfig.Builder("yuyo", key, listOf(cert)).build()
        ApkSigner.Builder(listOf(cfg))
            .setInputApk(input)
            .setOutputApk(output)
            .setMinSdkVersion(21)
            .setV1SigningEnabled(true)
            .setV2SigningEnabled(true)
            .setV3SigningEnabled(true)
            .build()
            .sign()
    }
}
