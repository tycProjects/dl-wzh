package com.universal.app.data

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import org.apache.commons.compress.archivers.sevenz.SevenZFile
import java.io.File
import java.io.FileInputStream
import java.util.UUID
import java.util.zip.GZIPInputStream
import java.util.zip.ZipInputStream

/**
 * Import d'archives (ZIP, 7z, GZ) et de fichiers partagés : les jeux reconnus sont écrits dans le
 * stockage privé de l'app (files/games/<id>/<fichier>) puis exposés par un FileProvider, ce qui permet
 * aussi de les transmettre aux émulateurs externes. L'archive d'origine n'est jamais modifiée.
 */
object ZipImporter {
    data class Extracted(val name: String, val file: File, val size: Long) {
        fun delete() { file.parentFile?.deleteRecursively() }
    }

    enum class Kind { ZIP, SEVEN_Z, GZIP }

    private const val MAX_FILES = 200
    private const val BUFFER = 256 * 1024
    private const val MIN_FREE = 64L * 1024 * 1024
    private const val ORPHAN_AGE_MS = 60L * 60 * 1000
    private const val REPORT_STEP = 4L * 1024 * 1024

    /** Extensions de jeux connues (utilisées aussi pour filtrer l'import d'un dossier). */
    val GAME_EXT = setOf(
        // Nintendo
        "nes", "fds", "qd", "sfc", "smc", "swc", "fig", "gb", "gbc", "gba", "vb", "vboy", "nds", "dsi",
        "3ds", "cci", "cxi", "cia", "3dsx", "n64", "z64", "v64", "ndd",
        "gcm", "gcz", "tgc", "wbfs", "rvz", "wia", "wad", "wud", "wux", "rpx", "wua",
        "nsp", "xci", "nro", "nso", "nca", "nsz", "xcz",
        // SEGA
        "sms", "gg", "md", "gen", "smd", "gdi", "cdi",
        // Microsoft
        "xex", "xbe", "xiso",
        // Disques et conteneurs Sony / divers
        "iso", "bin", "img", "mdf", "nrg", "chd", "cso", "zso", "pbp",
    )

    /** Archives gérées à l'import. */
    val ARCHIVE_EXT = setOf("zip", "7z", "gz")

    fun isZip(fileName: String) = fileName.substringAfterLast('.', "").equals("zip", ignoreCase = true)

    /** Signature locale d'un ZIP (« PK\u0003\u0004 ») : repère un ZIP renommé. */
    fun looksLikeZip(head: ByteArray) =
        head.size >= 4 && head[0] == 0x50.toByte() && head[1] == 0x4B.toByte() &&
            head[2] == 0x03.toByte() && head[3] == 0x04.toByte()

    /** Signature d'un 7z : « 7z\u00BC\u00AF\u0027\u001C ». */
    fun looksLike7z(head: ByteArray) =
        head.size >= 6 && head[0] == 0x37.toByte() && head[1] == 0x7A.toByte() &&
            head[2] == 0xBC.toByte() && head[3] == 0xAF.toByte() &&
            head[4] == 0x27.toByte() && head[5] == 0x1C.toByte()

    /** Type d'archive d'après le nom, puis d'après la signature (ZIP et 7z renommés). */
    fun kindOf(fileName: String, head: ByteArray): Kind? {
        return when (fileName.substringAfterLast('.', "").lowercase()) {
            "zip" -> Kind.ZIP
            "7z" -> Kind.SEVEN_Z
            "gz" -> Kind.GZIP
            else -> when {
                looksLikeZip(head) -> Kind.ZIP
                looksLike7z(head) -> Kind.SEVEN_Z
                else -> null
            }
        }
    }

    private fun gamesDir(context: Context) = File(context.filesDir, "games")

    fun uriFor(context: Context, file: File): Uri =
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

    private fun safeName(name: String) = name.replace(Regex("""[\\/:*?\"<>|]"""), "_").ifEmpty { "jeu" }

    /**
     * Reçoit les fichiers d'une archive, un par un, et extrait ceux qui sont des jeux.
     * Tout ce qui a été écrit est supprimé en cas d'échec ou d'annulation (voir [collect]).
     */
    private class Collector(
        private val context: Context,
        private val onProgress: (Long) -> Unit,
        private val checkCancelled: () -> Unit,
    ) {
        val out = mutableListOf<Extracted>()
        private var cues = 0
        private var currentDir: File? = null
        private var written = 0L
        private var lastReport = 0L

        fun accept(entryName: String, isDir: Boolean, declared: Long, read: (ByteArray) -> Int) {
            checkCancelled()
            val base = entryName.substringAfterLast('/').substringAfterLast('\\')
            val ext = base.substringAfterLast('.', "").lowercase()
            val junk = isDir || entryName.startsWith("__MACOSX") || base.isEmpty() || base.startsWith(".")
            if (junk) return
            if (ext == "cue") cues++
            if (ext !in GAME_EXT) return
            check(out.size < MAX_FILES) { "Archive trop volumineuse (plus de $MAX_FILES jeux)." }
            // Nom aplati : aucun risque de sortie du dossier (zip-slip).
            val safe = safeName(base)
            check(declared <= 0L || declared < context.filesDir.usableSpace - MIN_FREE) {
                "Espace de stockage insuffisant pour « $safe »."
            }
            val dir = File(gamesDir(context), UUID.randomUUID().toString()).also { it.mkdirs() }
            currentDir = dir
            val file = File(dir, safe)
            file.outputStream().use { os ->
                val buf = ByteArray(BUFFER)
                while (true) {
                    val n = read(buf)
                    if (n < 0) break
                    os.write(buf, 0, n)
                    written += n
                    if (written - lastReport >= REPORT_STEP) {
                        lastReport = written
                        onProgress(written / (1024 * 1024))
                        checkCancelled()
                    }
                }
            }
            currentDir = null
            out += Extracted(safe, file, file.length())
        }

        /** Disque en plusieurs pistes (un CUE + plusieurs BIN) : on ne garde que la plus grosse piste. */
        fun finish() {
            if (cues != 1) return
            val bins = out.filter { it.name.endsWith(".bin", ignoreCase = true) }
            if (bins.size > 1) {
                val keep = bins.maxBy { it.size }
                bins.filter { it !== keep }.forEach { it.delete(); out.remove(it) }
            }
        }

        fun rollback() {
            currentDir?.deleteRecursively()
            out.forEach { it.delete() }
        }
    }

    private fun collect(
        context: Context,
        onProgress: (Long) -> Unit,
        checkCancelled: () -> Unit,
        body: (Collector) -> Unit,
    ): List<Extracted> {
        val c = Collector(context, onProgress, checkCancelled)
        try {
            check(context.filesDir.usableSpace > MIN_FREE) { "Espace de stockage insuffisant." }
            body(c)
            c.finish()
            return c.out
        } catch (t: Throwable) {
            c.rollback()
            throw t
        }
    }

    /**
     * Extrait tous les fichiers de jeu de l'archive.
     * [onProgress] reçoit le volume écrit en Mo ; [checkCancelled] doit lever une exception si l'import est annulé.
     */
    fun extract(
        context: Context,
        zip: Uri,
        onProgress: (Long) -> Unit = {},
        checkCancelled: () -> Unit = {},
    ): List<Extracted> = collect(context, onProgress, checkCancelled) { c ->
        context.contentResolver.openInputStream(zip)?.buffered(BUFFER)?.use { raw ->
            ZipInputStream(raw).use { zin ->
                var entry = zin.nextEntry
                while (entry != null) {
                    c.accept(entry.name, entry.isDirectory, entry.size) { buf -> zin.read(buf) }
                    entry = zin.nextEntry
                }
            }
        } ?: error("Fichier inaccessible")
    }

    /** Fichier compressé seul (« jeu.nes.gz ») : le nom intérieur est le nom sans « .gz ». */
    fun extractGzip(
        context: Context,
        gz: Uri,
        displayName: String,
        onProgress: (Long) -> Unit = {},
        checkCancelled: () -> Unit = {},
    ): List<Extracted> = collect(context, onProgress, checkCancelled) { c ->
        val inner = if (displayName.endsWith(".gz", ignoreCase = true)) displayName.dropLast(3) else displayName
        context.contentResolver.openInputStream(gz)?.buffered(BUFFER)?.use { raw ->
            GZIPInputStream(raw, BUFFER).use { g ->
                c.accept(inner, false, -1L) { buf -> g.read(buf) }
            }
        } ?: error("Fichier inaccessible")
    }

    /** Archive 7z (lecture par descripteur de fichier : l'accès doit être « seekable »). */
    @Suppress("DEPRECATION")
    fun extract7z(
        context: Context,
        sevenZ: Uri,
        onProgress: (Long) -> Unit = {},
        checkCancelled: () -> Unit = {},
    ): List<Extracted> = collect(context, onProgress, checkCancelled) { c ->
        val pfd = context.contentResolver.openFileDescriptor(sevenZ, "r") ?: error("Fichier inaccessible")
        pfd.use {
            FileInputStream(it.fileDescriptor).use { input ->
                SevenZFile(input.channel).use { sz ->
                    var e = sz.nextEntry
                    while (e != null) {
                        c.accept(e.name ?: "", e.isDirectory, e.size) { buf -> sz.read(buf) }
                        e = sz.nextEntry
                    }
                }
            }
        }
    }

    /**
     * Copie un fichier reçu d'une autre application (partage, « Ouvrir avec ») dans le stockage de l'app :
     * ces accès sont temporaires, la copie garantit que le jeu reste lisible après redémarrage.
     */
    fun copyIn(
        context: Context,
        src: Uri,
        name: String,
        expectedSize: Long,
        onProgress: (Long) -> Unit = {},
        checkCancelled: () -> Unit = {},
    ): Extracted {
        val safe = safeName(name)
        check(context.filesDir.usableSpace > MIN_FREE + expectedSize.coerceAtLeast(0L)) {
            "Espace de stockage insuffisant pour « $safe »."
        }
        val dir = File(gamesDir(context), UUID.randomUUID().toString()).also { it.mkdirs() }
        try {
            val file = File(dir, safe)
            var written = 0L
            var lastReport = 0L
            context.contentResolver.openInputStream(src)?.buffered(BUFFER)?.use { input ->
                file.outputStream().use { os ->
                    val buf = ByteArray(BUFFER)
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        os.write(buf, 0, n)
                        written += n
                        if (written - lastReport >= REPORT_STEP) {
                            lastReport = written
                            onProgress(written / (1024 * 1024))
                            checkCancelled()
                        }
                    }
                }
            } ?: error("Fichier inaccessible")
            return Extracted(safe, file, file.length())
        } catch (t: Throwable) {
            dir.deleteRecursively()
            throw t
        }
    }

    /** Si l'URI pointe vers un jeu extrait par UNIVERSAL, renvoie son fichier. */
    fun ownedFile(context: Context, uri: Uri): File? {
        if (uri.authority != "${context.packageName}.fileprovider") return null
        val rest = uri.pathSegments.drop(1)
        if (rest.isEmpty()) return null
        val base = gamesDir(context).canonicalFile
        val f = File(base, rest.joinToString("/")).canonicalFile
        return if (f.path.startsWith(base.path + File.separator)) f else null
    }

    fun isOwned(context: Context, uri: String) = ownedFile(context, Uri.parse(uri)) != null

    /** Supprime la copie extraite d'un jeu. Renvoie true si une copie existait. */
    fun deleteOwned(context: Context, uri: String): Boolean {
        val f = ownedFile(context, Uri.parse(uri)) ?: return false
        (f.parentFile ?: f).deleteRecursively()
        return true
    }

    /** Espace occupé par les copies extraites : (octets, nombre de fichiers). */
    fun usage(context: Context): Pair<Long, Int> {
        var bytes = 0L
        var count = 0
        gamesDir(context).walkTopDown().filter { it.isFile }.forEach { bytes += it.length(); count++ }
        return bytes to count
    }

    /**
     * Supprime les dossiers extraits qu'aucun jeu n'utilise (import interrompu, app tuée).
     * [minAgeMs] protège les imports en cours ; 0 pour un nettoyage manuel complet.
     * Renvoie le nombre de dossiers supprimés.
     */
    fun cleanOrphans(context: Context, libraryUris: List<String>, minAgeMs: Long = ORPHAN_AGE_MS): Int {
        val keep = libraryUris
            .mapNotNull { ownedFile(context, Uri.parse(it))?.parentFile?.canonicalPath }
            .toSet()
        val now = System.currentTimeMillis()
        var removed = 0
        gamesDir(context).listFiles()?.forEach { d ->
            if (d.isDirectory && d.canonicalPath !in keep && now - d.lastModified() >= minAgeMs) {
                if (d.deleteRecursively()) removed++
            }
        }
        return removed
    }
}