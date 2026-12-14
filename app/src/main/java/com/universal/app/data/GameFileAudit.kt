package com.universal.app.data

import android.content.ContentResolver
import android.net.Uri
import java.security.MessageDigest

/** Vérifie l'accès au fichier et calcule son empreinte sans charger le jeu entier en mémoire. */
data class GameFileAudit(
    val bytesRead: Long,
    val sha256: String,
    val detectedConsole: GameConsole?,
    val detectionNote: String?,
    val matchesLibraryConsole: Boolean,
)

object GameFileAuditor {
    fun inspect(
        resolver: ContentResolver,
        uri: Uri,
        fileName: String,
        expectedConsole: GameConsole,
    ): GameFileAudit {
        val digest = MessageDigest.getInstance("SHA-256")
        val head = ByteArray(GameDetector.HEAD_SIZE)
        var headCount = 0
        var total = 0L
        val buffer = ByteArray(64 * 1024)

        resolver.openInputStream(uri)?.use { input ->
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                if (count == 0) continue
                digest.update(buffer, 0, count)
                val copyCount = minOf(count, head.size - headCount)
                if (copyCount > 0) {
                    System.arraycopy(buffer, 0, head, headCount, copyCount)
                    headCount += copyCount
                }
                total += count
            }
        } ?: error("Fichier inaccessible")

        check(total > 0L) { "Le fichier est vide" }
        val detection = DiscProbe.refine(
            fileName,
            GameDetector.detect(fileName, head.copyOf(headCount), total),
            total,
            UriRangeReader(resolver, uri),
        )
        return GameFileAudit(
            bytesRead = total,
            sha256 = digest.digest().joinToString("") { "%02x".format(it.toInt() and 0xff) },
            detectedConsole = detection.console,
            detectionNote = detection.note ?: detection.rejection,
            matchesLibraryConsole = detection.console == null || detection.console == expectedConsole ||
                expectedConsole in detection.candidates,
        )
    }
}
