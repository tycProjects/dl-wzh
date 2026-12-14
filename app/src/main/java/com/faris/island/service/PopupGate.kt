package com.faris.island.service

/**
 * Aturan kapan notifikasi boleh menyembunyikan kapsul sebentar (mode hanya musik).
 * Fungsi murni supaya bisa diuji tanpa perangkat.
 */
object PopupGate {
    /** Android menampilkan pop-up (heads-up) mulai dari IMPORTANCE_HIGH (4). */
    const val HEADS_UP_IMPORTANCE = 4

    /**
     * Hanya notifikasi yang tampil sebagai pop-up yang boleh menyembunyikan kapsul.
     * Notifikasi senyap (importance di bawah HIGH) atau yang diblokir DND tidak menyembunyikan apa pun.
     */
    fun isPopup(importance: Int, passesInterruptionFilter: Boolean): Boolean =
        importance >= HEADS_UP_IMPORTANCE && passesInterruptionFilter

    /**
     * Notifikasi pemutar musik (kategori transport, membawa media session, atau dari aplikasi
     * pemutar yang sedang aktif) tidak pernah menyembunyikan kapsul, termasuk saat ganti lagu.
     */
    fun isMediaNotification(category: String?, hasMediaSessionExtra: Boolean, fromActivePlayer: Boolean): Boolean =
        category == TRANSPORT_CATEGORY || hasMediaSessionExtra || fromActivePlayer

    /** Nilai android.app.Notification.CATEGORY_TRANSPORT. */
    const val TRANSPORT_CATEGORY = "transport"
}
