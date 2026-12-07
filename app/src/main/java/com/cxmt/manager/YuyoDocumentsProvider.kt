package com.cxmt.manager

import android.database.Cursor
import android.database.MatrixCursor
import android.os.CancellationSignal
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract.Document
import android.provider.DocumentsContract.Root
import android.provider.DocumentsProvider
import android.webkit.MimeTypeMap
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException

/**
 * Faz o YuyoManager aparecer como uma "origem" na tela de escolher arquivos do sistema
 * (o seletor com a barra lateral: Recentes, Downloads, ...).
 */
class YuyoDocumentsProvider : DocumentsProvider() {

    private val base: File get() = Environment.getExternalStorageDirectory()

    private val rootCols = arrayOf(
        Root.COLUMN_ROOT_ID, Root.COLUMN_FLAGS, Root.COLUMN_ICON, Root.COLUMN_TITLE,
        Root.COLUMN_SUMMARY, Root.COLUMN_DOCUMENT_ID, Root.COLUMN_AVAILABLE_BYTES, Root.COLUMN_MIME_TYPES
    )
    private val docCols = arrayOf(
        Document.COLUMN_DOCUMENT_ID, Document.COLUMN_MIME_TYPE, Document.COLUMN_DISPLAY_NAME,
        Document.COLUMN_LAST_MODIFIED, Document.COLUMN_FLAGS, Document.COLUMN_SIZE
    )

    override fun onCreate() = true

    private fun cursor(p: Array<out String>?, def: Array<String>) = MatrixCursor(arrayOf(*(p ?: def)))

    private fun fileFor(id: String): File {
        val c = try { File(id).canonicalFile } catch (e: Exception) { throw FileNotFoundException(id) }
        val b = base.canonicalPath
        if (c.path != b && !c.path.startsWith(b + File.separator)) throw FileNotFoundException("Fora do armazenamento: $id")
        return c
    }

    private fun include(c: MatrixCursor, f: File) {
        var flags = Document.FLAG_SUPPORTS_DELETE or Document.FLAG_SUPPORTS_RENAME
        val mime: String
        if (f.isDirectory) {
            flags = flags or Document.FLAG_DIR_SUPPORTS_CREATE
            mime = Document.MIME_TYPE_DIR
        } else {
            flags = flags or Document.FLAG_SUPPORTS_WRITE
            mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(f.extension.lowercase()) ?: "application/octet-stream"
        }
        val name = if (f.absolutePath == base.absolutePath) "Armazenamento interno" else f.name
        c.newRow()
            .add(Document.COLUMN_DOCUMENT_ID, f.absolutePath)
            .add(Document.COLUMN_DISPLAY_NAME, name)
            .add(Document.COLUMN_SIZE, f.length())
            .add(Document.COLUMN_MIME_TYPE, mime)
            .add(Document.COLUMN_LAST_MODIFIED, f.lastModified())
            .add(Document.COLUMN_FLAGS, flags)
    }

    override fun queryRoots(projection: Array<out String>?): Cursor {
        val c = cursor(projection, rootCols)
        c.newRow()
            .add(Root.COLUMN_ROOT_ID, "yuyomanager")
            .add(Root.COLUMN_FLAGS, Root.FLAG_SUPPORTS_CREATE or Root.FLAG_SUPPORTS_IS_CHILD or Root.FLAG_LOCAL_ONLY)
            .add(Root.COLUMN_ICON, R.mipmap.ic_launcher)
            .add(Root.COLUMN_TITLE, "YuyoManager")
            .add(Root.COLUMN_SUMMARY, "Todos os arquivos")
            .add(Root.COLUMN_DOCUMENT_ID, base.absolutePath)
            .add(Root.COLUMN_AVAILABLE_BYTES, base.freeSpace)
            .add(Root.COLUMN_MIME_TYPES, "*/*")
        return c
    }

    override fun queryDocument(documentId: String, projection: Array<out String>?): Cursor {
        val c = cursor(projection, docCols)
        include(c, fileFor(documentId))
        return c
    }

    override fun queryChildDocuments(parentDocumentId: String, projection: Array<out String>?, sortOrder: String?): Cursor {
        val c = cursor(projection, docCols)
        fileFor(parentDocumentId).listFiles()?.forEach { include(c, it) }
        return c
    }

    override fun openDocument(documentId: String, mode: String, signal: CancellationSignal?): ParcelFileDescriptor =
        ParcelFileDescriptor.open(fileFor(documentId), ParcelFileDescriptor.parseMode(mode))

    override fun createDocument(parentDocumentId: String, mimeType: String, displayName: String): String {
        val f = FileOps.unique(File(fileFor(parentDocumentId), displayName))
        try {
            val ok = if (mimeType == Document.MIME_TYPE_DIR) f.mkdir() else f.createNewFile()
            if (!ok) throw FileNotFoundException("Não foi possível criar $displayName")
        } catch (e: IOException) {
            throw FileNotFoundException(e.message)
        }
        return f.absolutePath
    }

    override fun deleteDocument(documentId: String) {
        if (!fileFor(documentId).deleteRecursively()) throw FileNotFoundException("Falha ao excluir")
    }

    override fun renameDocument(documentId: String, displayName: String): String {
        val f = fileFor(documentId)
        val t = File(f.parentFile, displayName)
        if (!f.renameTo(t)) throw FileNotFoundException("Falha ao renomear")
        return t.absolutePath
    }

    override fun isChildDocument(parentDocumentId: String, documentId: String): Boolean = try {
        val p = fileFor(parentDocumentId).path
        val c = fileFor(documentId).path
        c == p || c.startsWith(p + File.separator)
    } catch (e: Exception) {
        false
    }
}
