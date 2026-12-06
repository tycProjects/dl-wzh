package com.example.engine

import android.content.Context
import java.io.File

/**
 * Manages the app's persistent RSA-2048 signing identity in app-private storage.
 */
class KeystoreManager(private val context: Context) {

    private val keystoreDir: File
        get() = File(context.filesDir, "keystore").apply { mkdirs() }

    private val privateKeyFile: File
        get() = File(keystoreDir, "forge_rsa2048.pk8")

    private val certFile: File
        get() = File(keystoreDir, "forge_cert.der")

    fun getOrCreateIdentity(): Asn1Der.SigningIdentity {
        if (privateKeyFile.exists() && certFile.exists()) {
            return runCatching {
                Asn1Der.loadIdentity(privateKeyFile.readBytes(), certFile.readBytes())
            }.getOrElse {
                rotateIdentity()
            }
        }
        return rotateIdentity()
    }

    fun rotateIdentity(): Asn1Der.SigningIdentity {
        val identity = Asn1Der.generateRsaIdentity()
        privateKeyFile.writeBytes(identity.privateKey.encoded)
        certFile.writeBytes(identity.certificate.encoded)
        return identity
    }
}
