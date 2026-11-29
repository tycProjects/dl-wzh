package com.faris.island.util

import android.graphics.Bitmap
import java.util.ArrayDeque

/**
 * Pool bitmap ARGB_8888 berukuran tetap. Buffer yang sudah dibebaskan oleh BitmapRelease dipakai ulang,
 * sehingga setiap ganti lagu tidak membuat alokasi native baru (dan tidak ada page fault baru untuk halaman itu).
 *
 * Aturan:
 *  - Semua method disinkron: decode artwork berjalan di Dispatchers.Default, sedangkan release dari main thread.
 *  - Hanya bitmap yang sudah lolos pemeriksaan kepemilikan BitmapRelease (tanpa lease, tanpa owner) yang masuk ke pool.
 *  - obtain() mengembalikan bitmap berisi sisa lama; pemanggil wajib menghapusnya (eraseColor) sebelum menggambar.
 *  - clear() dipanggil saat layar mati agar memori kembali ke sistem.
 */
object BitmapPool {
    private const val MAX_IDLE_PER_SIZE = 2
    private val idle = HashMap<Long, ArrayDeque<Bitmap>>()

    private fun key(w: Int, h: Int): Long = (w.toLong() shl 32) or (h.toLong() and 0xFFFFFFFFL)

    @Synchronized
    fun obtain(width: Int, height: Int): Bitmap {
        val w = width.coerceAtLeast(1)
        val h = height.coerceAtLeast(1)
        val queue = idle[key(w, h)]
        while (queue != null && queue.isNotEmpty()) {
            val candidate = queue.pollFirst()
            if (!candidate.isRecycled) return candidate
        }
        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    }

    /** Menyimpan bitmap untuk dipakai ulang, atau membebaskannya bila pool untuk ukuran itu sudah penuh. */
    @Synchronized
    fun release(bitmap: Bitmap) {
        if (bitmap.isRecycled) return
        val queue = idle.getOrPut(key(bitmap.width, bitmap.height)) { ArrayDeque() }
        if (queue.size < MAX_IDLE_PER_SIZE) {
            queue.addFirst(bitmap)
        } else {
            bitmap.recycle()
        }
    }

    @Synchronized
    fun clear() {
        for (queue in idle.values) {
            for (bitmap in queue) {
                if (!bitmap.isRecycled) bitmap.recycle()
            }
        }
        idle.clear()
    }
}
