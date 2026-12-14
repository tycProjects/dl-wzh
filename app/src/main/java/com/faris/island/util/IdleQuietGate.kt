package com.faris.island.util

/**
 * Gerbang waktu untuk pemicu idle: pembersihan boleh jalan setelah animasi berhenti dan panel tenang
 * selama [QUIET_MS]. Murni (tanpa Android), supaya bisa diuji di JVM.
 */
object IdleQuietGate {
    const val QUIET_MS = 3_000L

    /** Hasil: pemicu dibatalkan (panel terbuka). */
    const val CANCEL = -1L

    /** Hasil: morph masih berjalan. Tidak ada jadwal ulang; menunggu event morph berhenti. */
    const val MORPHING = -2L

    /** Hasil: pemicu boleh jalan sekarang. */
    const val RUN_NOW = 0L

    /**
     * Berapa lama lagi harus menunggu, atau salah satu konstanta di atas.
     *  - panel terbuka: [CANCEL]
     *  - morph berjalan: [MORPHING]
     *  - morph sudah berhenti: sisa [QUIET_MS] sejak sibuk terakhir, atau [RUN_NOW]
     */
    fun nextWaitMs(morphing: Boolean, expanded: Boolean, lastBusyAt: Long, now: Long): Long {
        if (expanded) return CANCEL
        if (morphing) return MORPHING
        val left = QUIET_MS - (now - lastBusyAt)
        return if (left > 0) left else RUN_NOW
    }
}
