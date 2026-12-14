package com.faris.island.media

import android.graphics.Bitmap
import android.os.SystemClock
import com.faris.island.util.IslandDiagnostics

/**
 * Satu-satunya pemilik referensi artwork sumber per lagu (hasil decode dari media provider).
 * Backdrop turunan tetap dikelola di island/FluidGlass.kt karena merupakan produk bitmap berbeda.
 *
 * Bitmap lama yang diganti atau dilepas di-recycle lewat BitmapRelease setelah masa tenggang, dan hanya
 * bila tidak lagi dipegang cache backdrop, ArtStore, atau artwork aktif. Painter yang masih menampilkannya
 * melewati gambar yang sudah di-recycle (SafeBitmapPainter), jadi tidak crash.
 */
object ArtStore {
    private var trackKey: String? = null
    private var bitmap: Bitmap? = null

    /** Waktu (elapsedRealtime) artwork terakhir disimpan. Dibaca ArtworkPolicy untuk masa tahan. */
    @Volatile var storedAtMs: Long = 0L
        private set

    @Synchronized
    fun hasArt(): Boolean = bitmap?.isRecycled == false

    /** Artwork untuk lagu ini, atau null bila belum ada / sudah dihapus. */
    @Synchronized
    fun hit(key: String): Bitmap? = if (trackKey == key) bitmap?.takeUnless { it.isRecycled } else null

    /** Menyimpan artwork baru dan melepas referensi sumber sebelumnya. */
    @Synchronized
    fun put(key: String, value: Bitmap) {
        val old = bitmap
        trackKey = key
        bitmap = value.takeUnless { it.isRecycled }
        IslandDiagnostics.recordLazy("ART_STORE_PUT") {
            "bytes=${bitmap?.allocationByteCount ?: 0} replacedBytes=${old?.allocationByteCount ?: 0} px=${value.width}x${value.height}"
        }
        storedAtMs = SystemClock.elapsedRealtime()
        if (old != null && old !== bitmap) {
            com.faris.island.util.BitmapRelease.retire(old, "art_store") {
                // ArtStore may receive the same bitmap instance again before the queued retirement
                // runs. Re-check this owner dynamically so a reused image cannot be recycled.
                holds(old) || com.faris.island.core.IslandBus.isArtworkReferenced(old)
            }
        }
    }

    /** Lagu berganti: artwork lagu lama dilepas sekarang, bukan menunggu artwork lagu baru (yang mungkin tidak ada). */
    @Synchronized
    fun keepOnly(key: String) {
        if (bitmap != null && trackKey != key) clear()
    }

    /** True bila bitmap ini masih dipegang sebagai artwork aktif; tidak boleh di-recycle. */
    @Synchronized
    fun holds(value: Bitmap): Boolean = bitmap === value

    /** Melepas referensi; BitmapRelease akan recycle setelah semua owner dan draw lease selesai. */
    @Synchronized
    fun clear() {
        val old = bitmap
        trackKey = null
        bitmap = null
        IslandDiagnostics.recordLazy("ART_STORE_CLEAR") { "freedBytes=${old?.allocationByteCount ?: 0}" }
        if (old != null) {
            com.faris.island.util.BitmapRelease.retire(old, "art_store") {
                // ArtStore may receive the same bitmap instance again before the queued retirement
                // runs. Re-check this owner dynamically so a reused image cannot be recycled.
                holds(old) || com.faris.island.core.IslandBus.isArtworkReferenced(old)
            }
        }
    }
}
