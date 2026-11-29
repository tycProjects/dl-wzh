package com.faris.island.ai

import java.util.Locale

/**
 * STAGE 166: stops a tap that does not match what the model SAID it was tapping.
 *
 * Every step the model writes a "thought" naming its target, e.g. `target=[7] "Cari"`. Before click_index
 * runs, the runtime checks that element 7 exists in the newest snapshot and that its label agrees with
 * the quoted name. A mismatch (stale index, shifted list, wrong icon) is sent back to the model with the
 * fresh screen instead of tapping something unintended. Icon-only elements (blank label) are accepted:
 * there is nothing to compare. Pure logic, unit tested.
 */
object AgentStepGuard {
    private val QUOTED = Regex("[\"“”'‘’]([^\"“”'‘’]{2,60})[\"“”'‘’]")
    private val DECLARED_INDEX = Regex("\\[(\\d{1,3})\\]")

    private val AFTER_INDEX = Regex("\\[\\d{1,3}\\]\\s*[:=\\-]?\\s*[\"“”'‘’]([^\"“”'‘’]{2,60})[\"“”'‘’]")

    /**
     * The label the model named as its target. Only an unambiguous name counts: the quote right after
     * `[N]`, or the single quoted string in the thought. Several unrelated quotes ("Beranda" screen,
     * "Cari" target) are not guessed at, so the guard never rejects a correct tap on a hunch.
     */
    fun declaredLabel(thought: String): String? {
        AFTER_INDEX.find(thought)?.let { return it.groupValues[1].trim() }
        val all = QUOTED.findAll(thought).map { it.groupValues[1].trim() }.toList()
        return all.singleOrNull()
    }

    fun declaredIndex(thought: String): Int? = DECLARED_INDEX.find(thought)?.groupValues?.get(1)?.toIntOrNull()

    private fun tokens(text: String): Set<String> =
        text.lowercase(Locale.ROOT).split(Regex("[^\\p{L}\\p{N}]+")).filter { it.length >= 3 }.toSet()

    fun labelsAgree(declared: String, actual: String): Boolean {
        val a = declared.lowercase(Locale.ROOT).trim()
        val b = actual.lowercase(Locale.ROOT).trim()
        if (a.isEmpty() || b.isEmpty()) return true
        if (a in b || b in a) return true
        val ta = tokens(a)
        val tb = tokens(b)
        return ta.isEmpty() || tb.isEmpty() || ta.intersect(tb).isNotEmpty()
    }

    /**
     * Null when the click may run. Otherwise an Indonesian explanation for the model.
     * [element] is the element currently registered under the action's index (null = no such element).
     */
    private val AVATAR_LABEL = Regex("(?i)^\\s*(?:gambar|foto profil|foto kontak|profile photo|profile picture|avatar)\\b")

    fun isAvatarLabel(label: String): Boolean = AVATAR_LABEL.containsMatchIn(label)

    /**
     * [avoidAvatar] is true when the command ends by opening a chat/result: tapping the profile picture
     * ("Gambar Ummi Faris") opens the photo viewer, not the conversation.
     */
    fun verifyClickIndex(index: Int, element: ScreenElements.Element?, thought: String, avoidAvatar: Boolean = false): String? {
        if (element == null) return "Elemen nomor $index tidak ada di layar terbaru (daftar berubah)."
        if (avoidAvatar && isAvatarLabel(element.label)) {
            return "Elemen $index (\"${element.label.take(40)}\") adalah foto profil; mengetuknya membuka foto, bukan percakapan/hasil. Pilih baris nama kontak atau judul hasil."
        }
        val declaredIdx = declaredIndex(thought)
        if (declaredIdx != null && declaredIdx != index) {
            return "Dalam thought Anda target adalah [$declaredIdx] tetapi aksi memakai nomor $index."
        }
        val declared = declaredLabel(thought) ?: return null
        if (!labelsAgree(declared, element.label)) {
            return "Anda menyebut target \"${declared.take(40)}\" tetapi elemen $index berlabel \"${element.label.take(40)}\"."
        }
        return null
    }

    fun mismatchPrompt(reason: String, userGoal: String, screenBlock: String, attempt: Int): String = buildString {
        append("VERIFIKASI TARGET GAGAL (tidak ada yang diketuk): ").append(reason).append("\n")
        append("Baca ulang daftar \"Elemen interaktif\" di layar terbaru, pilih nomor yang labelnya BENAR-BENAR cocok dengan maksud Anda, ")
        append("dan tulis di thought dengan bentuk target=[nomor] \"label persis\". Jangan menebak nomor dari ingatan. ")
        append("Bila elemen yang dimaksud belum terlihat, pakai scroll, app_home, atau back dulu.\n")
        append("Tujuan asli pengguna: \"").append(userGoal.take(400)).append("\". Percobaan ke-").append(attempt).append(".\n\n")
        append(if (screenBlock.isBlank()) "Layar belum terbaca; panggil read_screen dulu." else "Layar sekarang:\n$screenBlock")
        append("\n\nKeluarkan tepat satu objek JSON sesuai protokol dengan satu aksi berikutnya.")
    }

    const val MAX_MISMATCHES = 3
}
