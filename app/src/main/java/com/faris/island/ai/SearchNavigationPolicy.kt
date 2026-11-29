package com.faris.island.ai

/**
 * Decides the next navigation move when the agent must reach an app's search UI.
 *
 * STAGE 133 (permintaan pengguna: "layaknya manusia"): untuk menuju pencarian, agen dilarang
 * mengetuk ikon cari dari halaman dalam. Urutannya seperti manusia: bila kolom pencarian sudah
 * terbuka, langsung dipakai; kalau belum, agen KEMBALI DULU ke halaman utama aplikasi (tab
 * Beranda, lalu back), dan baru menekan kolom/ikon pencarian dari halaman utama. Membuka ulang
 * aplikasi adalah jalan terakhir.
 *
 * Pure logic, unit tested; the Android side only executes the returned [Move].
 */
object SearchNavigationPolicy {
    enum class Move { USE_SEARCH_FIELD, TAP_HOME_TAB, TAP_SEARCH_CONTROL, PRESS_BACK, RELAUNCH_APP, GIVE_UP }

    const val MAX_BACKS = 4
    const val MAX_ATTEMPTS = 10

    data class Observed(
        val inTargetApp: Boolean,
        val hasSearchField: Boolean,
        val hasSearchControl: Boolean,
        val hasHomeTab: Boolean,
        val keyboardOpen: Boolean = false
    )

    data class Progress(
        val attempts: Int = 0,
        val backs: Int = 0,
        val homeTabTapped: Boolean = false,
        val relaunched: Boolean = false
    )

    fun next(seen: Observed, done: Progress): Move = when {
        done.attempts >= MAX_ATTEMPTS -> Move.GIVE_UP
        !seen.inTargetApp -> if (!done.relaunched) Move.RELAUNCH_APP else Move.GIVE_UP
        // Kolom pencarian terbuka berarti kita sudah berada di lingkungan pencarian: pakai langsung.
        seen.hasSearchField -> Move.USE_SEARCH_FIELD
        // Rute manusia: belum di halaman utama (tab Beranda masih terlihat dan belum diketuk)
        // -> pulang dulu, baru menekan kolom/ikon cari di sana. Mengetuk tab Beranda saat sudah
        // di beranda adalah no-op yang aman, jadi langkah ini tidak pernah merusak.
        seen.hasHomeTab && !done.homeTabTapped -> Move.TAP_HOME_TAB
        seen.hasSearchControl -> Move.TAP_SEARCH_CONTROL
        // Tanpa tab Beranda (mis. aplikasi satu halaman), back adalah cara pulang yang benar.
        // An open keyboard hides the toolbar of many apps; closing it is also what Back does first.
        done.backs < MAX_BACKS -> Move.PRESS_BACK
        !done.relaunched -> Move.RELAUNCH_APP
        else -> Move.GIVE_UP
    }

    fun progressAfter(move: Move, p: Progress): Progress {
        val n = p.copy(attempts = p.attempts + 1)
        return when (move) {
            Move.PRESS_BACK -> n.copy(backs = n.backs + 1)
            Move.TAP_HOME_TAB -> n.copy(homeTabTapped = true)
            Move.RELAUNCH_APP -> n.copy(relaunched = true, backs = 0, homeTabTapped = false)
            else -> n
        }
    }
}
