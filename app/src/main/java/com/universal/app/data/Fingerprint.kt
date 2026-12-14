package com.universal.app.data

import java.security.MessageDigest

/**
 * Empreinte rapide d'un fichier de jeu : taille + 1 Mo de début + 1 Mo de fin.
 * Assez fiable pour repérer un même jeu importé sous deux noms ou par deux chemins,
 * sans relire des gigaoctets (le SHA-256 complet reste disponible dans « Vérifier le fichier »).
 */
object Fingerprint {
    private const val CHUNK = 1024 * 1024

    fun of(head: ByteArray, size: Long, reader: RangeReader?): String {
        val md = MessageDigest.getInstance("SHA-256")
        md.update(size.toString().toByteArray())
        md.update(head, 0, minOf(head.size, CHUNK))
        if (reader != null && size > CHUNK) {
            reader.read(maxOf(0L, size - CHUNK), CHUNK)?.let { md.update(it) }
        }
        return md.digest().take(16).joinToString("") { "%02x".format(it.toInt() and 0xFF) }
    }
}
