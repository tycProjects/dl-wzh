package com.universal.app.data

import android.content.ContentResolver
import android.net.Uri
import android.provider.DocumentsContract

/** Parcourt un dossier choisi par l'utilisateur (accès par arborescence) et liste les fichiers de jeu et ZIP. */
object FolderScanner {
    private const val MAX_DEPTH = 5
    const val MAX_FILES = 500

    private fun wanted(name: String): Boolean {
        val ext = name.substringAfterLast('.', "").lowercase()
        return ext in ZipImporter.ARCHIVE_EXT || ext in ZipImporter.GAME_EXT
    }

    fun scan(resolver: ContentResolver, tree: Uri): List<Uri> {
        val out = mutableListOf<Uri>()
        val rootId = DocumentsContract.getTreeDocumentId(tree)
        walk(resolver, tree, rootId, 0, out)
        return out
    }

    private fun walk(resolver: ContentResolver, tree: Uri, docId: String, depth: Int, out: MutableList<Uri>) {
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, docId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
        )
        resolver.query(children, projection, null, null, null)?.use { c ->
            while (c.moveToNext() && out.size < MAX_FILES) {
                val id = c.getString(0) ?: continue
                val name = c.getString(1) ?: continue
                val mime = c.getString(2)
                if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                    if (depth < MAX_DEPTH) walk(resolver, tree, id, depth + 1, out)
                } else if (wanted(name)) {
                    out += DocumentsContract.buildDocumentUriUsingTree(tree, id)
                }
            }
        }
    }
}
