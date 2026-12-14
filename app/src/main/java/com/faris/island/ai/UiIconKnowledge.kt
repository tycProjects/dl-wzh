package com.faris.island.ai

import java.util.Locale

/**
 * Pengetahuan tentang ikon dan tombol di layar Android. Dipakai untuk dua hal:
 * 1) mengenali ikon yang tidak punya deskripsi (berdasarkan nama view id, mis. "btn_play"), dan
 * 2) menandai tombol yang sensitif (telepon dan video call) yang tidak boleh ditekan tanpa persetujuan.
 */
enum class UiIcon(val keywords: List<String>, val sensitive: Boolean = false) {
    // Sensitif: selalu butuh persetujuan pengguna. Dicek lebih dulu.
    VIDEO_CALL(listOf("video call", "videocall", "video_call", "vidcall", "videocam", "video chat", "panggilan video", "google meet"), sensitive = true),
    CALL(listOf("call", "telepon", "telpon", "phone", "dialer", "panggil", "voice_call", "audio_call"), sensitive = true),
    ANSWER(listOf("answer", "angkat", "accept_call", "terima panggilan"), sensitive = true),
    HANG_UP(listOf("hang_up", "hangup", "end_call", "endcall", "akhiri", "tutup panggilan", "decline", "tolak", "reject_call"), sensitive = true),

    // Pemutar media
    PLAY(listOf("play", "putar", "mainkan", "resume", "lanjutkan")),
    PAUSE(listOf("pause", "jeda", "hentikan sementara")),
    NEXT(listOf("skip_next", "next", "berikutnya", "lagu berikut")),
    PREVIOUS(listOf("skip_previous", "previous", "prev", "sebelumnya")),
    REPEAT(listOf("repeat", "ulangi")),
    SHUFFLE(listOf("shuffle", "acak")),

    // Navigasi dan aksi umum
    SEARCH(listOf("search", "cari", "pencarian", "telusuri", "magnif")),
    SEND(listOf("send", "kirim")),
    BACK(listOf("arrow_back", "navigate_up", "navigate_before", "back", "kembali")),
    CLOSE(listOf("close", "tutup", "dismiss", "cancel", "batal")),
    MENU(listOf("overflow", "more_vert", "hamburger", "drawer", "menu", "options")),
    MORE(listOf("more", "lainnya", "selengkapnya")),
    LIKE(listOf("like", "suka", "favorite", "favourite", "heart", "love")),
    SHARE(listOf("share", "bagikan")),
    ADD(listOf("add", "tambah", "plus", "new_", "buat")),
    MIC(listOf("mic", "voice_search", "suara")),
    CAMERA(listOf("camera", "kamera", "photo", "foto")),
    SETTINGS(listOf("setting", "pengaturan", "gear", "cog")),
    HOME(listOf("home", "beranda")),
    NOTIFICATION(listOf("notif", "bell", "lonceng")),
    CHECK(listOf("check", "selesai", "done", "centang"));

    companion object {
        /** Kata yang mirip tapi bukan ikon itu (mis. "Play Store" bukan tombol putar). */
        private val exclusions = mapOf(
            PLAY to listOf("play store", "playstore", "google play"),
            CALL to listOf("callback", "call_to_action"),
            SHUFFLE to emptyList(),
        )

        /** Ikon pertama yang cocok dengan [label] (teks, deskripsi, atau nama view id). Null bila tidak dikenali. */
        fun classify(label: String): UiIcon? {
            val l = label.lowercase(Locale.ROOT)
            return values().firstOrNull { icon ->
                icon.keywords.any { k -> l.contains(k) } &&
                    exclusions[icon].orEmpty().none { l.contains(it) }
            }
        }

        /** True bila label menunjukkan tombol telepon atau video call. */
        fun isSensitiveLabel(label: String): Boolean = classify(label)?.sensitive == true

        /** Penjelasan singkat untuk ditampilkan saat tombol sensitif ditahan. */
        fun sensitiveReason(label: String): String {
            val icon = classify(label)
            return when (icon) {
                UiIcon.VIDEO_CALL -> "tombol video call"
                UiIcon.CALL -> "tombol telepon"
                UiIcon.ANSWER -> "tombol angkat panggilan"
                UiIcon.HANG_UP -> "tombol tutup atau tolak panggilan"
                else -> "tombol panggilan"
            }
        }
    }
}
