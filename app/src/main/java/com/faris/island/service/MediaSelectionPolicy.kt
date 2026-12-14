package com.faris.island.service

/**
 * Aturan pemilihan sesi media untuk kapsul. Fungsi murni (tanpa Android) supaya bisa diuji di JVM.
 * Nilai state di bawah adalah konstanta android.media.session.PlaybackState.STATE_*.
 */
object MediaSelectionPolicy {
    const val NONE = 0
    const val STOPPED = 1
    const val PAUSED = 2
    const val PLAYING = 3
    const val FAST_FORWARDING = 4
    const val REWINDING = 5
    const val BUFFERING = 6
    const val ERROR = 7
    const val CONNECTING = 8
    const val SKIPPING_TO_PREVIOUS = 9
    const val SKIPPING_TO_NEXT = 10
    const val SKIPPING_TO_QUEUE_ITEM = 11

    /** Keadaan yang muncul saat lagu berganti. Sesinya sama, jadi tetap dianggap musik yang hidup. */
    private val TRANSITIONAL = setOf(
        BUFFERING, CONNECTING, SKIPPING_TO_PREVIOUS, SKIPPING_TO_NEXT, SKIPPING_TO_QUEUE_ITEM,
        FAST_FORWARDING, REWINDING
    )

    /** Sesi yang dianggap musik hidup dan boleh tampil di kapsul. */
    fun isLive(state: Int, dismissed: Boolean): Boolean {
        if (state == PLAYING) return true
        if (dismissed) return false
        return state == PAUSED || state in TRANSITIONAL
    }

    /** Peringkat saat beberapa sesi hidup bersamaan. Sesi dengan judul lebih diutamakan. */
    fun rank(state: Int, hasTitle: Boolean): Int {
        val base = when (state) {
            PLAYING -> 500
            in TRANSITIONAL -> 400
            PAUSED -> 250
            STOPPED -> 100
            else -> 0
        }
        return base + if (hasTitle) 500 else 0
    }

    /**
     * Sesi aktif sebelumnya tetap dipakai saat tidak ada sesi hidup, selama sesi itu masih ada, tidak
     * di-dismiss, dan sedang NONE. Sesi yang STOPPED atau ERROR tetap dilepas karena itu tanda berakhir.
     */
    fun keepPrevious(prevState: Int, prevDismissed: Boolean, prevStillPresent: Boolean): Boolean =
        prevStillPresent && !prevDismissed && prevState == NONE
}
