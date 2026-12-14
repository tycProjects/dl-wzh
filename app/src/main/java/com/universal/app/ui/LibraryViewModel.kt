package com.universal.app.ui

import android.app.Application
import android.content.ContentResolver
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.universal.app.data.Confidence
import com.universal.app.data.CoverStore
import com.universal.app.data.Detection
import com.universal.app.data.DiscProbe
import com.universal.app.data.FileRangeReader
import com.universal.app.data.Fingerprint
import com.universal.app.data.FolderScanner
import com.universal.app.data.Game
import com.universal.app.data.GameConsole
import com.universal.app.data.GameDetector
import com.universal.app.data.LibraryRepository
import com.universal.app.data.TitleCleaner
import com.universal.app.data.UriRangeReader
import com.universal.app.data.ZipImporter
import com.universal.app.data.ZipImporter.Extracted
import com.universal.app.data.ZipImporter.Kind
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.UUID
import java.util.zip.ZipException

enum class SortMode { NAME, RECENT }

data class PendingImport(
    val uri: Uri,
    val name: String,
    val size: Long,
    val detection: Detection,
    /** Copie extraite d'un ZIP, à supprimer si l'import est annulé. */
    val owned: Extracted? = null,
    val fingerprint: String = "",
)

/** Bilan d'un import (un ou plusieurs fichiers) affiché en un seul message. */
private class Report {
    var added = 0
    var lastTitle: String? = null
    var lastConsole: String? = null
    var duplicates = 0
    var unpersisted = 0
    var cueSkipped = 0
    val rejected = mutableListOf<String>()
}

class LibraryViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = LibraryRepository(app)
    private val _games = MutableStateFlow<List<Game>>(emptyList())
    val games: StateFlow<List<Game>> = _games.asStateFlow()

    var query by mutableStateOf("")
    var consoleFilter by mutableStateOf<GameConsole?>(null)
    var favoritesOnly by mutableStateOf(false)
    var sort by mutableStateOf(SortMode.RECENT)
    var pending by mutableStateOf<PendingImport?>(null)
    var message by mutableStateOf<String?>(null)
    var busy by mutableStateOf<String?>(null)

    private val prefs = app.getSharedPreferences("library_prefs", android.content.Context.MODE_PRIVATE)

    /** Affichage en grille (sinon liste), mémorisé. */
    var grid by mutableStateOf(prefs.getBoolean("grid", false))
        private set

    /** Dernier dossier de jeux analysé (pour « Rescanner »). */
    var lastFolder by mutableStateOf(prefs.getString("folder", null))
        private set

    private val queue = ArrayDeque<PendingImport>()
    private var importJob: Job? = null

    // Les écritures disque ne doivent jamais se doubler ni être annulées avec le ViewModel :
    // chaque sauvegarde écrit l'état le plus récent, dans l'ordre.
    private val saveScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val saveMutex = Mutex()

    init {
        viewModelScope.launch(Dispatchers.IO) {
            val loaded = repo.load()
            // Fusion : un import fait avant la fin du chargement ne doit pas être écrasé.
            _games.update { current -> loaded + current.filter { c -> loaded.none { it.id == c.id } } }
            runCatching { ZipImporter.cleanOrphans(app, _games.value.map { it.uri }) }
        }
    }

    fun filtered(all: List<Game>): List<Game> {
        val q = query.trim().lowercase()
        val cf = consoleFilter
        val list = all.filter {
            (cf == null || it.consoleId == cf.name) &&
                (!favoritesOnly || it.favorite) &&
                (q.isEmpty() || it.title.lowercase().contains(q) || it.console.label.lowercase().contains(q))
        }
        return when (sort) {
            SortMode.NAME -> list.sortedBy { it.title.lowercase() }
            SortMode.RECENT -> list.sortedWith(
                compareByDescending<Game> { it.lastPlayed }.thenByDescending { it.addedAt },
            )
        }
    }

    /* ------------------------------------------------------------------------------------- *
     * Import
     * ----------------------------------------------------------------------------------- */

    fun import(uri: Uri) = import(listOf(uri))

    /** Importe une ou plusieurs sélections, l'une après l'autre (jamais en parallèle). */
    fun import(uris: List<Uri>, viaTree: Boolean = false) {
        if (uris.isEmpty()) return
        val previous = importJob
        importJob = viewModelScope.launch {
            previous?.join()
            val report = Report()
            try {
                for (uri in uris) {
                    try {
                        importOne(uri, report, viaTree)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Throwable) {
                        report.rejected += "${uri.lastPathSegment ?: "fichier"} : ${friendly(e)}"
                    }
                }
            } catch (e: CancellationException) {
                message = "Import annulé."
                throw e
            } finally {
                busy = null
            }
            summarize(report)
        }
    }

    fun cancelImport() {
        importJob?.cancel()
    }

    private suspend fun importOne(uri: Uri, r: Report, viaTree: Boolean) {
        val app = getApplication<Application>()
        val resolver = app.contentResolver
        if (_games.value.any { it.uri == uri.toString() }) {
            r.duplicates++
            return
        }
        val meta = withContext(Dispatchers.IO) {
            runCatching {
                // Fichier d'un dossier : l'accès est déjà conservé par la permission du dossier.
                val persisted = viaTree || runCatching {
                    resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }.isSuccess
                val (name, size) = queryMeta(resolver, uri)
                Triple(name, size, persisted)
            }
        }
        val (name, size, persisted) = meta.getOrElse {
            r.rejected += "${uri.lastPathSegment ?: "fichier"} : lecture impossible"
            return
        }
        ZipImporter.kindOf(name, ByteArray(0))?.let { kind ->
            importArchive(uri, name, kind, r)
            return
        }
        val head = withContext(Dispatchers.IO) { runCatching { readHead(resolver, uri) } }.getOrElse {
            r.rejected += "$name : lecture impossible"
            return
        }
        ZipImporter.kindOf(name, head)?.let { kind ->
            importArchive(uri, name, kind, r)
            return
        }
        val realSize = if (size > 0) size else head.size.toLong()
        val reader = UriRangeReader(resolver, uri)
        val (det, fp) = withContext(Dispatchers.IO) {
            DiscProbe.refine(name, GameDetector.detect(name, head, realSize), realSize, reader) to
                Fingerprint.of(head, realSize, reader)
        }
        if (_games.value.any { it.fingerprint == fp }) {
            r.duplicates++
            return
        }
        if (!persisted) r.unpersisted++
        handleDetection(uri, name, realSize, det, null, r, fp)
    }

    /** Ajoute directement si la console est sûre, sinon met le fichier en attente de confirmation. */
    private fun handleDetection(
        uri: Uri, name: String, size: Long, det: Detection, owned: Extracted?, r: Report, fp: String,
    ) {
        if (det.rejection != null) {
            // Un CUE sélectionné avec son BIN n'est pas une erreur : on le signale seulement s'il est seul.
            if (name.endsWith(".cue", ignoreCase = true)) r.cueSkipped++
            else r.rejected += "$name : ${det.rejection}"
            owned?.delete()
            return
        }
        val c = det.console
        if (c != null && (det.confidence == Confidence.CERTAIN || det.confidence == Confidence.PROBABLE)) {
            val g = addGame(uri, name, size, c, det.confidence.name, fp)
            r.added++
            r.lastTitle = g.title
            r.lastConsole = c.label
        } else {
            val p = PendingImport(uri, name, size, det, owned, fp)
            if (pending == null) pending = p else queue.addLast(p)
        }
    }

    /** Import d'une archive (ZIP, 7z, GZ) : extraction des jeux, puis reconnaissance de chaque fichier. */
    private suspend fun importArchive(src: Uri, archiveName: String, kind: Kind, r: Report) {
        val app = getApplication<Application>()
        busy = "Extraction de $archiveName…"
        val files = try {
            withContext(Dispatchers.IO) {
                val progress = { mb: Long -> busy = "Extraction de $archiveName… ($mb Mo)" }
                val cancelled = { ensureActive() }
                when (kind) {
                    Kind.ZIP -> ZipImporter.extract(app, src, progress, cancelled)
                    Kind.SEVEN_Z -> ZipImporter.extract7z(app, src, progress, cancelled)
                    Kind.GZIP -> ZipImporter.extractGzip(app, src, archiveName, progress, cancelled)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            r.rejected += "$archiveName : ${friendly(e)}"
            return
        } finally {
            busy = null
        }
        if (files.isEmpty()) {
            r.rejected += "$archiveName : aucun jeu reconnu dans cette archive"
            return
        }
        processExtracted(files, r)
    }

    /** Reconnaît chaque fichier extrait (ou copié) dans le stockage de l'app, puis l'ajoute ou le met en attente. */
    private suspend fun processExtracted(files: List<Extracted>, r: Report) {
        val app = getApplication<Application>()
        for (x in files) {
            val already = _games.value.any {
                it.fileName == x.name && it.size == x.size && ZipImporter.isOwned(app, it.uri)
            }
            if (already) {
                x.delete()
                r.duplicates++
                continue
            }
            val analysed = withContext(Dispatchers.IO) {
                runCatching {
                    val head = readHeadFile(x.file)
                    val reader = FileRangeReader(x.file)
                    DiscProbe.refine(x.name, GameDetector.detect(x.name, head, x.size), x.size, reader) to
                        Fingerprint.of(head, x.size, reader)
                }
            }.getOrNull()
            if (analysed == null) {
                x.delete()
                r.rejected += "${x.name} : lecture impossible"
                continue
            }
            val (det, fp) = analysed
            if (_games.value.any { it.fingerprint == fp }) {
                x.delete()
                r.duplicates++
                continue
            }
            handleDetection(ZipImporter.uriFor(app, x.file), x.name, x.size, det, x, r, fp)
        }
    }

    /**
     * Fichiers reçus d'une autre application (« Ouvrir avec », « Partager »). L'accès est temporaire :
     * les jeux sont copiés dans le stockage de l'app ; les archives sont extraites tout de suite.
     */
    fun importShared(uris: List<Uri>) {
        if (uris.isEmpty()) return
        val previous = importJob
        importJob = viewModelScope.launch {
            previous?.join()
            val report = Report()
            try {
                for (uri in uris) {
                    try {
                        importSharedOne(uri, report)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Throwable) {
                        report.rejected += "${uri.lastPathSegment ?: "fichier"} : ${friendly(e)}"
                    }
                }
            } catch (e: CancellationException) {
                message = "Import annulé."
                throw e
            } finally {
                busy = null
            }
            summarize(report)
        }
    }

    private suspend fun importSharedOne(uri: Uri, r: Report) {
        val app = getApplication<Application>()
        val resolver = app.contentResolver
        val (name, size) = withContext(Dispatchers.IO) { runCatching { queryMeta(resolver, uri) } }.getOrElse {
            r.rejected += "${uri.lastPathSegment ?: "fichier"} : lecture impossible"
            return
        }
        val head = withContext(Dispatchers.IO) { runCatching { readHead(resolver, uri) } }.getOrElse {
            r.rejected += "$name : lecture impossible"
            return
        }
        ZipImporter.kindOf(name, head)?.let { kind ->
            importArchive(uri, name, kind, r)
            return
        }
        busy = "Copie de $name…"
        val copy = try {
            withContext(Dispatchers.IO) {
                ZipImporter.copyIn(
                    app, uri, name, size,
                    onProgress = { mb -> busy = "Copie de $name… ($mb Mo)" },
                    checkCancelled = { ensureActive() },
                )
            }
        } finally {
            busy = null
        }
        processExtracted(listOf(copy), r)
    }

    private fun friendly(e: Throwable): String {
        val msg = e.message ?: ""
        return when {
            e is OutOfMemoryError -> "mémoire insuffisante pour cette archive"
            e.javaClass.simpleName.contains("Password", ignoreCase = true) ||
                (e is ZipException && msg.contains("encrypt", ignoreCase = true)) ->
                "archive protégée par mot de passe (non prise en charge)"
            e is IOException && (msg.contains("ENOSPC", ignoreCase = true) || msg.contains("No space", ignoreCase = true)) ->
                "espace de stockage insuffisant"
            e is ZipException || e.javaClass.name.startsWith("org.apache.commons.compress") ->
                "archive illisible, corrompue ou d'un format non géré"
            e is SecurityException -> "accès refusé (réimporte le fichier)"
            else -> msg.ifEmpty { "erreur inconnue" }
        }
    }

    private fun summarize(r: Report) {
        val parts = mutableListOf<String>()
        when {
            r.added == 1 && r.lastTitle != null -> parts += "${r.lastTitle} ajouté (${r.lastConsole})."
            r.added > 1 -> parts += "${r.added} jeux ajoutés."
        }
        if (r.duplicates == 1) parts += "1 fichier déjà présent."
        if (r.duplicates > 1) parts += "${r.duplicates} fichiers déjà présents."
        if (r.rejected.isNotEmpty()) {
            val shown = r.rejected.take(2).joinToString(" · ")
            parts += if (r.rejected.size > 2) "$shown (+${r.rejected.size - 2})" else shown
        }
        if (r.cueSkipped > 0 && r.added == 0 && r.rejected.isEmpty()) {
            parts += "Fichier CUE seul : importe aussi le BIN, l'ISO ou le CHD associé."
        }
        if (r.unpersisted > 0) {
            parts += "Accès au fichier non conservé : il faudra peut-être le réimporter après un redémarrage."
        }
        if (parts.isNotEmpty()) message = parts.joinToString("\n")
    }

    fun confirmPending(console: GameConsole) {
        val p = pending ?: return
        pending = queue.removeFirstOrNull()
        val g = addGame(p.uri, p.name, p.size, console, "MANUAL", p.fingerprint)
        message = "${g.title} ajouté (${console.label})."
    }

    fun cancelPending() {
        pending?.owned?.delete()
        pending = queue.removeFirstOrNull()
    }

    /** Analyse un dossier (sous-dossiers compris) et importe tous les jeux et ZIP trouvés. */
    fun scanFolder(tree: Uri) {
        val app = getApplication<Application>()
        runCatching {
            app.contentResolver.takePersistableUriPermission(tree, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        prefs.edit().putString("folder", tree.toString()).apply()
        lastFolder = tree.toString()
        val previous = importJob
        importJob = viewModelScope.launch {
            previous?.join()
            busy = "Analyse du dossier…"
            val found = try {
                withContext(Dispatchers.IO) { FolderScanner.scan(app.contentResolver, tree) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                message = "Dossier illisible : ${e.message ?: "erreur inconnue"}"
                return@launch
            } finally {
                busy = null
            }
            if (found.isEmpty()) {
                message = "Aucun jeu trouvé dans ce dossier."
                return@launch
            }
            val fresh = found.filter { u -> _games.value.none { it.uri == u.toString() } }
            if (fresh.isEmpty()) {
                message = "Rien de nouveau dans ce dossier (${found.size} fichier${if (found.size > 1) "s" else ""} déjà présent${if (found.size > 1) "s" else ""})."
                return@launch
            }
            if (found.size >= FolderScanner.MAX_FILES) {
                message = "Dossier très rempli : seuls les ${FolderScanner.MAX_FILES} premiers fichiers sont analysés. " +
                    "Relance « Rescanner » pour la suite."
            }
            import(fresh, viaTree = true)
        }
    }

    fun rescanLastFolder() {
        lastFolder?.let { scanFolder(Uri.parse(it)) }
    }

    fun toggleGrid() {
        grid = !grid
        prefs.edit().putBoolean("grid", grid).apply()
    }

    /** Supprime les copies extraites qu'aucun jeu n'utilise. */
    fun cleanStorage() {
        val app = getApplication<Application>()
        viewModelScope.launch {
            val removed = withContext(Dispatchers.IO) {
                runCatching { ZipImporter.cleanOrphans(app, _games.value.map { it.uri }, minAgeMs = 0L) }.getOrDefault(0)
            }
            message = if (removed == 0) "Rien à nettoyer."
            else "$removed copie${if (removed > 1) "s" else ""} inutile${if (removed > 1) "s" else ""} supprimée${if (removed > 1) "s" else ""}."
        }
    }

    /* ------------------------------------------------------------------------------------- *
     * Bibliothèque
     * ----------------------------------------------------------------------------------- */

    fun toggleFavorite(id: String) = mutate { list ->
        list.map { if (it.id == id) it.copy(favorite = !it.favorite) else it }
    }

    /** Enregistre une session de jeu : dernière partie et temps de jeu cumulé. */
    fun recordSession(id: String, playedMs: Long) = mutate { list ->
        list.map {
            if (it.id == id) it.copy(
                lastPlayed = System.currentTimeMillis(),
                playTimeMs = it.playTimeMs + playedMs.coerceAtLeast(0L),
            ) else it
        }
    }

    fun remove(game: Game) {
        val app = getApplication<Application>()
        mutate { list -> list.filterNot { it.id == game.id } }
        val extracted = ZipImporter.isOwned(app, game.uri)
        saveScope.launch {
            runCatching { CoverStore.delete(app, game.id) }
            if (extracted) {
                ZipImporter.deleteOwned(app, game.uri)
            } else {
                runCatching {
                    app.contentResolver.releasePersistableUriPermission(
                        Uri.parse(game.uri),
                        Intent.FLAG_GRANT_READ_URI_PERMISSION,
                    )
                }
            }
        }
        message = if (extracted) "Retiré. La copie extraite est supprimée, l'archive est conservée."
        else "Retiré de la bibliothèque. Fichier conservé."
    }

    /* ------------------------------------------------------------------------------------- *
     * Jaquettes et vérification
     * ----------------------------------------------------------------------------------- */

    /** Choisit une image comme jaquette (recadrée en carré, copiée dans le stockage de l'app). */
    fun setCover(id: String, image: Uri) {
        val app = getApplication<Application>()
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) { runCatching { CoverStore.save(app, id, image) }.getOrDefault(false) }
            if (ok) {
                mutate { list -> list.map { if (it.id == id) it.copy(coverRev = System.currentTimeMillis()) else it } }
                message = "Jaquette enregistrée."
            } else {
                message = "Image illisible : choisis un fichier JPG, PNG ou WebP."
            }
        }
    }

    fun clearCover(id: String) {
        val app = getApplication<Application>()
        mutate { list -> list.map { if (it.id == id) it.copy(coverRev = 0L) else it } }
        saveScope.launch { runCatching { CoverStore.delete(app, id) } }
    }

    /** Retire de la bibliothèque les jeux dont le fichier est introuvable ou dont l'accès a été perdu. */
    fun removeUnreachable() {
        val app = getApplication<Application>()
        val previous = importJob
        importJob = viewModelScope.launch {
            previous?.join()
            busy = "Vérification de la bibliothèque…"
            try {
                val gone = withContext(Dispatchers.IO) {
                    _games.value.filter { g ->
                        ensureActive()
                        val readable = runCatching {
                            app.contentResolver.openFileDescriptor(Uri.parse(g.uri), "r")?.use { true } ?: false
                        }.getOrDefault(false)
                        !readable
                    }
                }
                if (gone.isEmpty()) {
                    message = "Tous les fichiers sont accessibles."
                } else {
                    val ids = gone.map { it.id }.toSet()
                    mutate { list -> list.filterNot { it.id in ids } }
                    saveScope.launch {
                        gone.forEach { g ->
                            runCatching { CoverStore.delete(app, g.id) }
                            runCatching { ZipImporter.deleteOwned(app, g.uri) }
                        }
                    }
                    message = "${gone.size} jeu${if (gone.size > 1) "x" else ""} introuvable${if (gone.size > 1) "s" else ""} " +
                        "retiré${if (gone.size > 1) "s" else ""} de la bibliothèque."
                }
            } catch (e: CancellationException) {
                message = "Vérification annulée."
                throw e
            } finally {
                busy = null
            }
        }
    }

    private fun addGame(
        uri: Uri, name: String, size: Long, console: GameConsole, confidence: String, fp: String,
    ): Game {
        val game = Game(
            id = UUID.randomUUID().toString(),
            uri = uri.toString(),
            title = TitleCleaner.clean(name),
            fileName = name,
            consoleId = console.name,
            format = name.substringAfterLast('.', "").uppercase().ifEmpty { "?" },
            size = size,
            addedAt = System.currentTimeMillis(),
            confidence = confidence,
            fingerprint = fp,
        )
        mutate { it + game }
        return game
    }

    private fun mutate(f: (List<Game>) -> List<Game>) {
        _games.update(f)
        saveScope.launch { saveMutex.withLock { repo.save(_games.value) } }
    }
}

private fun queryMeta(r: ContentResolver, uri: Uri): Pair<String, Long> {
    var name = uri.lastPathSegment ?: "jeu"
    var size = 0L
    r.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
        if (c.moveToFirst()) {
            val n = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (n >= 0 && !c.isNull(n)) name = c.getString(n)
            val s = c.getColumnIndex(OpenableColumns.SIZE)
            if (s >= 0 && !c.isNull(s)) size = c.getLong(s)
        }
    }
    return name to size
}

private fun readHead(r: ContentResolver, uri: Uri): ByteArray {
    val max = GameDetector.HEAD_SIZE
    val buf = ByteArray(max)
    var n = 0
    r.openInputStream(uri)?.use { input ->
        while (n < max) {
            val read = input.read(buf, n, max - n)
            if (read < 0) break
            n += read
        }
    } ?: error("Fichier inaccessible")
    return buf.copyOf(n)
}

private fun readHeadFile(f: File): ByteArray {
    val buf = ByteArray(GameDetector.HEAD_SIZE)
    var n = 0
    f.inputStream().use { input ->
        while (n < buf.size) {
            val read = input.read(buf, n, buf.size - n)
            if (read < 0) break
            n += read
        }
    }
    return buf.copyOf(n)
}
