package com.faris.island.ai

import java.util.Locale

/**
 * STAGE 166: deterministic understanding of WHEN a command is finished.
 *
 * The planner (an LLM) can be wrong or verbose, so the stop rule is also derived from the user's own
 * words, with no model call: the LAST verb of the command decides which on-screen evidence ends the
 * task. The contract is injected into every observation prompt and used for one safe auto-stop
 * ("buka X" finished as soon as X is in front). Pure logic, no Android types, unit tested.
 */
object AgentGoal {
    enum class Kind {
        OPEN_APP, SEARCH, SUBMIT, OPEN_RESULT, OPEN_CHAT, PLAY, SETTINGS, TYPE, SCROLL, BACK,
        /** STAGE198: "tekan/klik/ketuk <objek>" = one tap on a named element. */
        TAP_OBJECT,
        /** STAGE198: "tekan lama", "tahan" = press and hold. */
        LONG_PRESS,
        /** STAGE198: "seret X ke Y" = drag from one element to another. */
        DRAG,
        /** STAGE198: "geser ke kiri/kanan/atas/bawah" = one swipe in a direction. */
        SWIPE,
        GENERIC
    }

    /** Clause separators that make a command multi-step. */
    /** Words that start a new action. "dan"/"and" only split a command when such a verb follows it. */
    private const val ACTION_VERBS =
        "buka|open|jalankan|cari|carikan|telusuri|temukan|search|tekan|klik|ketuk|tap|pilih|ketik|tulis|isi|" +
        "putar|mainkan|play|setel|kirim|send|nyalakan|matikan|aktifkan|nonaktifkan|scroll|gulir|geser|" +
        "kembali|back|tutup|ambil|masuk|enter"

    private val SPLIT = Regex(
        "(?i)\\s*(?:,|\\blalu\\b|\\bkemudian\\b|\\blantas\\b|\\bsetelah itu\\b|\\bsetelah\\b|\\bhabis itu\\b|" +
            "\\bterus\\b|\\bsambil\\b|\\bthen\\b|\\band then\\b|\\bafter that\\b|" +
            "\\b(?:dan|and)\\b(?=\\s+(?:$ACTION_VERBS)\\b))\\s*"
    )

    /** Compiled patterns are cached: kindOf runs for every clause of every step. */
    private val compiled = java.util.concurrent.ConcurrentHashMap<String, Regex>()
    private fun rx(pattern: String): Regex = compiled.getOrPut(pattern) { Regex(pattern) }

    private val POLITE = Regex("(?i)^(?:tolong|coba|bisa|mohon|ayo|please)\\s+")

    fun clauses(userText: String): List<String> =
        userText.trim().trim('.', ' ').split(SPLIT).map { it.trim().replace(POLITE, "") }.filter { it.isNotEmpty() }

    fun lastClause(userText: String): String = clauses(userText).lastOrNull().orEmpty()

    /**
     * Order matters: the first rule that matches wins. Specific multi-word gestures (tekan lama, seret,
     * geser ke arah) come before the general verbs, and "tekan <objek>" comes after the contact/chat and
     * settings rules so "tekan kontaknya" still means OPEN_CHAT, but before SEARCH so "tekan tombol cari"
     * taps the magnifier instead of starting a search.
     */
    fun kindOf(clause: String): Kind {
        val c = clause.lowercase(Locale.ROOT)
        val t = c.trim()
        return when {
            rx("\\b(putar|mainkan|play|setel lagu)\\b").containsMatchIn(c) -> Kind.PLAY
            rx("\\b(pertama|first|teratas|paling atas)\\b").containsMatchIn(c) &&
                rx("\\b(klik|ketuk|tekan|buka|pilih|tap)\\b").containsMatchIn(c) -> Kind.OPEN_RESULT
            rx("^(?:tekan\\s+|klik\\s+)?(?:enter|search|go)\$").containsMatchIn(t) -> Kind.SUBMIT
            rx("^(?:tekan|klik|ketuk|pilih|buka|tap)(?:\\s+(?:itu|hasilnya|hasil|nya|yang itu|yang paling atas))?\$").containsMatchIn(t) -> Kind.OPEN_RESULT
            rx("\\b(tekan lama|tap lama|tekan dan tahan|tahan|long press)\\b").containsMatchIn(c) -> Kind.LONG_PRESS
            rx("\\b(seret|drag)\\b").containsMatchIn(c) -> Kind.DRAG
            rx("\\b(pengaturan|setelan|settings|wifi|bluetooth)\\b").containsMatchIn(c) &&
                rx("\\b(buka|masuk|open)\\b").containsMatchIn(c) -> Kind.SETTINGS
            rx("\\b(kontak\\w*|chat\\w*|percakapan\\w*|obrolan\\w*|room)\\b").containsMatchIn(c) &&
                rx("\\b(tekan|ketuk|klik|buka|masuk|pilih)\\b").containsMatchIn(c) -> Kind.OPEN_CHAT
            rx("^(?:tekan|klik|ketuk|tap|pilih)\\s+\\S").containsMatchIn(t) -> Kind.TAP_OBJECT
            rx("\\b(geser|swipe|slide)\\b").containsMatchIn(c) &&
                rx("\\b(kiri|kanan|atas|bawah|left|right|up|down)\\b").containsMatchIn(c) -> Kind.SWIPE
            rx("\\b(cari|carikan|telusuri|search|temukan)\\b").containsMatchIn(c) -> Kind.SEARCH
            rx("\\b(scroll|gulir|geser|swipe)\\b").containsMatchIn(c) -> Kind.SCROLL
            rx("\\b(ketik|tulis|isi)\\b").containsMatchIn(c) -> Kind.TYPE
            rx("\\b(kembali|back|pulang)\\b").containsMatchIn(c) -> Kind.BACK
            rx("^(?:buka|open|jalankan|launch|masuk ke|masuk)\\b").containsMatchIn(c) -> Kind.OPEN_APP
            else -> Kind.GENERIC
        }
    }

    /** One-paragraph stop contract for the model: what the screen must show for the task to be finished. */
    fun stopContract(userText: String): String {
        val clauses = clauses(userText)
        if (clauses.isEmpty()) return ""
        val last = clauses.last()
        val evidence = when (kindOf(last)) {
            Kind.OPEN_APP -> "aplikasi yang diminta sudah ada di depan (nama aplikasi/paket cocok); jangan klik apa pun lagi"
            Kind.SEARCH -> "kata kunci terlihat di kolom cari DAN daftar hasil sudah tampil; jangan membuka hasil kecuali diminta"
            Kind.SUBMIT -> "layar benar-benar berubah menampilkan hasil setelah Enter (bukan hanya tombol terkirim); bila belum berubah coba rute lain, bila sudah berubah berhenti"
            Kind.OPEN_RESULT -> "halaman item yang dituju (percakapan, video, atau profil dari hasil pencarian) sudah terbuka dan tampil di depan, BUKAN lagi daftar hasil pencarian; jangan memutar, menyukai, mengetik, atau menggulir lagi kecuali diminta. Pada hasil kontak/chat ketuk BARIS nama kontak, bukan elemen \"Gambar <nama>\" (foto profil)"
            Kind.OPEN_CHAT -> "header percakapan menampilkan nama kontak/grup yang diminta (kotak pesan terlihat), BUKAN daftar hasil pencarian; ketuk BARIS nama kontak, bukan elemen \"Gambar <nama>\" (foto profil); jangan mengetik atau mengirim apa pun kecuali diminta"
            Kind.PLAY -> "pemutar menunjukkan lagu/video berjalan (ikon jeda, progres bergerak, atau judul di pemutar)"
            Kind.SETTINGS -> "halaman pengaturan yang diminta sedang tampil; jangan mengubah pengaturan kecuali diminta"
            Kind.TYPE -> "teks yang diminta sudah terlihat di kolom; JANGAN menekan kirim/enter kecuali pengguna memintanya"
            Kind.SCROLL -> "jumlah gulir yang diminta sudah dilakukan; jangan menggulir lagi"
            Kind.BACK -> "layar sebelumnya sudah tampil; jangan kembali lagi"
            Kind.TAP_OBJECT -> "elemen yang diminta sudah ditekan dan layar TERBARU menampilkan akibatnya; jangan menekan elemen itu lagi"
            Kind.LONG_PRESS -> "menu atau aksi dari tekan lama yang diminta sudah tampil; jangan mengulang tekan lama"
            Kind.DRAG -> "elemen sudah berpindah ke tujuan pada layar TERBARU; jangan menyeret lagi"
            Kind.SWIPE -> "geseran ke arah yang diminta sudah dilakukan dan layar berubah; jangan menggeser lagi"
            Kind.GENERIC -> "layar atau hasil aksi sudah memenuhi kata kerja terakhir dalam perintah"
        }
        val steps = if (clauses.size > 1) "Perintah ini ${clauses.size} tahap; tahap TERAKHIR (\"${last.take(80)}\") menentukan titik berhenti." else "Perintah ini satu tahap."
        return "KONTRAK BERHENTI: $steps Selesai bila $evidence. " +
            "Begitu bukti itu terlihat di layar TERBARU: actions kosong, done true, satu kalimat reply. Jangan menambah langkah di luar kata kerja pengguna."
    }

    private val SEARCH_STAGE = setOf("SearchInApp", "TypeText", "PressEnter", "SearchScreen")
    private val OPEN_STAGE = setOf("ClickIndex", "Click", "TapXY", "TapFirstResult", "PlayInApp", "PlaySong")

    /**
     * STAGE172: true when the command's FINAL stage is "open what was found" (tekan / klik hasil pertama /
     * buka chat kontak) but no tap-type action has run since the last search/type/enter. A model that
     * says "done" at the search-results screen is wrong in that case; the loop pushes it on.
     * [executed] holds the simple class names of the actions that really ran (successful ones).
     */
    fun finalStagePending(userText: String, executed: List<String>): Boolean {
        val cl = clauses(userText)
        if (cl.size < 2) return false
        val kind = kindOf(cl.last())
        if (kind !in FINAL_ACTION_KINDS) return false
        // Open-the-result / open-the-chat only counts as pending after a search really ran.
        if ((kind == Kind.OPEN_RESULT || kind == Kind.OPEN_CHAT) && executed.none { it in SEARCH_STAGE }) return false
        // STAGE199: a tap, long press, drag or swipe that is the final stage stays pending until one of
        // those actions has run after the last search/type/enter step.
        return executed.indexOfLast { it in OPEN_STAGE || it in GESTURE_STAGE } <=
            executed.indexOfLast { it in SEARCH_STAGE }
    }

    /** STAGE199: final stages that must be performed on screen before a command counts as finished. */
    private val FINAL_ACTION_KINDS = setOf(
        Kind.OPEN_RESULT, Kind.OPEN_CHAT, Kind.TAP_OBJECT, Kind.LONG_PRESS, Kind.DRAG, Kind.SWIPE
    )

    /** STAGE199: gesture actions that can satisfy a final stage (simple class names). */
    private val GESTURE_STAGE = setOf("LongPress", "Drag", "Swipe", "Pinch")

    /** Message sent back when the model declared done while the final open-the-result stage is still pending. */
    fun pendingStagePrompt(userText: String, screenBlock: String, nudge: Int): String = buildString {
        append("BELUM SELESAI (tidak ada yang dihentikan): perintah pengguna \"").append(userText.take(2000)).append("\" ")
        when (kindOf(lastClause(userText))) {
            Kind.OPEN_RESULT, Kind.OPEN_CHAT -> {
                append("berakhir dengan tahap membuka hasil, tetapi sejauh ini baru pencarian/Enter yang dilakukan. ")
                append("Layar di bawah masih daftar hasil, bukan halaman tujuan. ")
                append("Ketuk hasil yang cocok SEKARANG: pilih BARIS nama kontak/judul dari daftar Elemen interaktif (bukan elemen \"Gambar <nama>\" yang hanya membuka foto profil), ")
                append("tulis target=[nomor] \"label persis\" di thought, dengan tepat satu aksi click_index. ")
                append("Berhenti hanya setelah halaman tujuan terbuka (percakapan: header nama dan kotak pesan terlihat). ")
            }
            Kind.TAP_OBJECT -> append("berakhir dengan tahap menekan elemen, dan tahap itu belum dilakukan. ")
                .append("Cari elemen yang disebut perintah di Elemen interaktif TERBARU, tulis target=[nomor] \"label persis\" di thought, lalu tepat satu aksi click_index. ")
            Kind.LONG_PRESS -> append("berakhir dengan tahap tekan lama, dan tahap itu belum dilakukan. ")
                .append("Lakukan long_press pada elemen yang disebut perintah, tepat satu aksi. ")
            Kind.DRAG -> append("berakhir dengan tahap seret, dan tahap itu belum dilakukan. ")
                .append("Lakukan drag dari elemen sumber ke elemen tujuan yang disebut perintah, tepat satu aksi. ")
            Kind.SWIPE -> append("berakhir dengan tahap geser, dan tahap itu belum dilakukan. ")
                .append("Lakukan swipe ke arah yang disebut perintah, tepat satu aksi. ")
            else -> append("berakhir dengan satu tahap yang belum terbukti. ")
        }
        append("Percobaan ke-").append(nudge).append(".\n\n")
        append(if (screenBlock.isBlank()) "Layar belum terbaca; panggil read_screen dulu." else "Layar sekarang:\n$screenBlock")
    }

    private val OPEN_ONLY = Regex("(?i)^(?:tolong\\s+|coba\\s+)?(?:buka|open|jalankan|launch)\\s+(?:aplikasi\\s+)?(.+)\$")

    /**
     * True only for a single-clause "buka X" command whose X is now the foreground app. Conservative on
     * purpose: any extra clause, or an X that does not appear in the foreground label/package, is false.
     */
    fun openAppReached(userText: String, foregroundLabel: String, foregroundPackage: String): Boolean {
        val clauses = clauses(userText)
        if (clauses.size != 1) return false
        val target = OPEN_ONLY.find(clauses.first())?.groupValues?.get(1)?.trim()?.lowercase(Locale.ROOT) ?: return false
        val tokens = target.split(Regex("\\s+")).filter { it.length >= 3 }
        if (tokens.isEmpty()) return false
        val label = foregroundLabel.lowercase(Locale.ROOT)
        val pkg = foregroundPackage.lowercase(Locale.ROOT)
        if (pkg.startsWith(com.faris.island.BuildConfig.APPLICATION_ID)) return false
        return tokens.all { it in label || it in pkg }
    }
}
