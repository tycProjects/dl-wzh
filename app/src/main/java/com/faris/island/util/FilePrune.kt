package com.faris.island.util

import java.io.File

/** Menjaga folder cache tetap kecil. Pilihan file yang dihapus murni, penghapusan dilakukan [prune]. */
object FilePrune {
    /** File di luar [keep] terbaru, kecuali yang ada di [protectedPaths] (misalnya gambar yang masih dirujuk pesan). */
    fun victims(files: List<File>, keep: Int, protectedPaths: Set<String> = emptySet()): List<File> =
        files.filter { it.isFile && it.absolutePath !in protectedPaths }
            .sortedByDescending { it.lastModified() }
            .drop(keep)

    fun prune(dir: File, keep: Int, protectedPaths: Set<String> = emptySet()) {
        victims(dir.listFiles()?.toList().orEmpty(), keep, protectedPaths).forEach { it.delete() }
    }
}
