package com.universal.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.File

/** Jaquettes personnalisées : image choisie par l'utilisateur, recadrée en carré et réduite (files/covers/<id>.jpg). */
object CoverStore {
    private const val SIDE = 512
    private const val MAX_DECODE = 1536

    private fun dir(context: Context) = File(context.filesDir, "covers")

    fun file(context: Context, id: String) = File(dir(context), "$id.jpg")

    /** Copie réduite de l'image dans le stockage de l'app. Renvoie false si l'image est illisible. */
    fun save(context: Context, id: String, src: Uri): Boolean {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(src)?.use { BitmapFactory.decodeStream(it, null, bounds) } ?: return false
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return false

        var sample = 1
        while (bounds.outWidth / sample > MAX_DECODE || bounds.outHeight / sample > MAX_DECODE) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val bmp = resolver.openInputStream(src)?.use { BitmapFactory.decodeStream(it, null, opts) } ?: return false

        val side = minOf(bmp.width, bmp.height)
        val square = Bitmap.createBitmap(bmp, (bmp.width - side) / 2, (bmp.height - side) / 2, side, side)
        val target = minOf(side, SIDE)
        val scaled = if (target == side) square else Bitmap.createScaledBitmap(square, target, target, true)

        val out = file(context, id)
        out.parentFile?.mkdirs()
        val tmp = File(out.parentFile, "$id.tmp")
        tmp.outputStream().use { scaled.compress(Bitmap.CompressFormat.JPEG, 88, it) }
        if (!tmp.renameTo(out)) {
            out.delete()
            if (!tmp.renameTo(out)) return false
        }
        return true
    }

    fun load(context: Context, id: String): ImageBitmap? {
        val f = file(context, id)
        if (!f.exists()) return null
        return BitmapFactory.decodeFile(f.path)?.asImageBitmap()
    }

    fun delete(context: Context, id: String) {
        file(context, id).delete()
    }
}
