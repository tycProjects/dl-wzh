package com.bangunweb.musicapp.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.LruCache
import android.widget.ImageView
import com.bangunweb.musicapp.R
import java.util.concurrent.Executors

/** Artwork dari tag file audio, dengan cache. Gagal = placeholder, tidak pernah crash. */
object Art {

    private val cache = LruCache<String, Bitmap>(60)
    private val pool = Executors.newFixedThreadPool(2)
    private val main = Handler(Looper.getMainLooper())

    fun load(context: Context, uri: String, target: ImageView) {
        target.tag = uri
        target.setImageResource(R.drawable.ic_music_note)
        val hit = cache.get(uri)
        if (hit != null) {
            target.setImageBitmap(hit)
            return
        }
        val app = context.applicationContext
        pool.execute {
            val bmp = decode(app, uri)
            if (bmp != null) {
                cache.put(uri, bmp)
                main.post { if (target.tag == uri) target.setImageBitmap(bmp) }
            }
        }
    }

    private fun decode(context: Context, uri: String): Bitmap? {
        val r = MediaMetadataRetriever()
        return try {
            r.setDataSource(context, Uri.parse(uri))
            val bytes = r.embeddedPicture ?: return null
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = 2 })
        } catch (e: Exception) {
            null
        } finally {
            try {
                r.release()
            } catch (ignored: Exception) {
            }
        }
    }
}
