package com.saveme.app
import android.content.ContentValues
import android.content.Context
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import java.io.File

@RequiresApi(29)
fun copyToDownloads(c: Context, file: File, name: String, mime: String): Boolean {
    val cr = c.contentResolver
    val values = ContentValues().apply {
        put(MediaStore.Downloads.DISPLAY_NAME, safe(name))
        put(MediaStore.Downloads.MIME_TYPE, mime)
        put(MediaStore.Downloads.RELATIVE_PATH, "Download/Save Me")
        put(MediaStore.Downloads.IS_PENDING, 1)
    }
    val uri = runCatching { cr.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) }.getOrNull() ?: return false
    return runCatching {
        cr.openOutputStream(uri)!!.use { out -> file.inputStream().use { it.copyTo(out) } }
        cr.update(uri, ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }, null, null)
    }.onFailure { cr.delete(uri, null, null) }.isSuccess
}
