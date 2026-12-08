package com.faris.island.island

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import kotlinx.coroutines.delay

/** Pengaturan "Gaya lirik kode". Dibaca dari SettingsRepository lewat IslandRoot. */
object CodeLyricStyle {
    var enabled: Boolean by mutableStateOf(false)
}

/**
 * Gaya lirik ala kode VS Code, memakai palet One Dark Pro dari video referensi LyricsEnrai.
 * Setiap baris ditampilkan sebagai panggilan fungsi: kata pertama = nama fungsi, sisanya = argumen.
 * Contoh: "datang lagi" tampil sebagai datang(lagi);
 * Ini hanya tampilan. Teks lirik asli tidak diubah.
 */
object CodeLyric {
    // Warna dibuat sedikit redup agar terasa halus dan tidak norak di layar kecil.
    private val FN = Color(0xFF61AFEF)
    private val BRACKET = Color(0xFFE5C07B).copy(alpha = 0.78f)
    private val PUNCT = Color(0xFF8B949E).copy(alpha = 0.55f)
    private val ARG = Color(0xFF98C379).copy(alpha = 0.92f)
    private val KEYWORD = Color(0xFFC678DD).copy(alpha = 0.92f)
    private val PRONOUN = Color(0xFFE06C75).copy(alpha = 0.95f)
    private val NUMBER = Color(0xFFD19A66).copy(alpha = 0.92f)
    private val PLAIN = Color(0xFFE6EDF3).copy(alpha = 0.9f)

    /** Warna kursor ketikan, biru One Dark yang sama dengan nama fungsi. */
    val CARET = Color(0xFF61AFEF)

    private val keywords = setOf(
        "yang", "dan", "di", "ke", "dari", "tak", "tidak", "jangan", "untuk", "dengan", "ini", "itu",
        "akan", "sudah", "belum", "ada", "the", "and", "of", "to", "in", "is", "a", "an"
    )
    private val pronouns = setOf(
        "aku", "ku", "kamu", "kau", "mu", "dia", "kita", "kami", "saya", "engkau", "kalian", "mereka",
        "i", "me", "my", "you", "your", "we", "us", "he", "she", "they"
    )
    private val wordOrPunct = Regex("[\\p{L}\\p{N}_']+|[^\\p{L}\\p{N}_'\\s]+|\\s+")

    private class Piece(val text: String, val color: Color, val weight: FontWeight? = null)

    private fun argPieces(args: String): List<Piece> = wordOrPunct.findAll(args).map { m ->
        val t = m.value
        val lower = t.lowercase()
        when {
            t.isBlank() -> Piece(t, PLAIN)
            !t[0].isLetterOrDigit() && t[0] != '_' && t[0] != '\'' -> Piece(t, PUNCT)
            lower in pronouns -> Piece(t, PRONOUN)
            lower in keywords -> Piece(t, KEYWORD)
            t.all { it.isDigit() } -> Piece(t, NUMBER)
            else -> Piece(t, ARG)
        }
    }.toList()

    private fun pieces(line: String): List<Piece> {
        val words = line.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.isEmpty()) return emptyList()
        val fn = Piece(words.first(), FN)
        val args = words.drop(1).joinToString(" ")
        val out = ArrayList<Piece>()
        out.add(fn)
        out.add(Piece("(", BRACKET))
        out.addAll(argPieces(args))
        out.add(Piece(")", BRACKET))
        out.add(Piece(";", PUNCT))
        return out
    }

    /** Teks yang tampil (panjang dan isinya sama dengan [annotate]), dipakai untuk mengukur lebar. */
    fun display(line: String): String = pieces(line).joinToString("") { it.text }

    /** Teks berwarna untuk ditampilkan. */
    fun annotate(line: String): AnnotatedString = buildAnnotatedString {
        for (p in pieces(line)) {
            pushStyle(SpanStyle(color = p.color, fontWeight = p.weight))
            append(p.text)
            pop()
        }
    }
}

/** Teks berwarna plus satu sel transparan untuk kursor, dipakai saat mengukur lebar agar tidak terpotong. */
fun withCaretCell(a: AnnotatedString): AnnotatedString = buildAnnotatedString {
    append(a)
    pushStyle(SpanStyle(color = Color.Transparent))
    append("|")
    pop()
}

/**
 * Lirik kode yang "diketik" seperti di VS Code: huruf muncul berurutan, lalu kursor tipis
 * berkedip sebentar dan hilang. Kursor tetap solid selama mengetik, sama seperti editor.
 *
 * Hanya mengubah transparansi dan jumlah huruf yang ditampilkan. Lebar teks tetap
 * (monospace), jadi baris tidak bergeser saat kursor berkedip. Dengan [enabled] = false
 * fungsi ini tidak menjalankan animasi dan mengembalikan null.
 */
@Composable
fun rememberCodeTypedLine(line: String, enabled: Boolean): AnnotatedString? {
    // Tidak ada early return sebelum remember: urutan panggilan composable harus tetap sama.
    val full = remember(line) { CodeLyric.annotate(line) }
    val total = full.length
    var shown by remember(line) { mutableIntStateOf(0) }
    var caretOn by remember(line) { mutableStateOf(true) }
    var caretShown by remember(line) { mutableStateOf(true) }

    LaunchedEffect(line, enabled) {
        if (!enabled) return@LaunchedEffect
        shown = 0
        caretOn = true
        caretShown = true
        // Sekitar 30 ms per huruf, dibatasi agar baris panjang tetap selesai dalam ±1,6 detik.
        val stepMs = (1600L / total.coerceAtLeast(1)).coerceIn(18L, 32L)
        while (shown < total) {
            delay(stepMs)
            shown++
        }
        // Setelah selesai, kursor solid sebentar, berkedip beberapa kali, lalu pergi.
        delay(530)
        repeat(4) {
            caretOn = !caretOn
            delay(530)
        }
        caretShown = false
    }

    val built = remember(full, shown, caretOn, caretShown) {
        buildAnnotatedString {
            append(full.subSequence(0, shown.coerceIn(0, total)))
            if (caretShown) {
                // Selalu ada satu sel kursor; saat "mati" hanya transparan, jadi tidak ada reflow.
                val a = if (caretOn) 1f else 0f
                pushStyle(SpanStyle(color = CodeLyric.CARET.copy(alpha = a), fontWeight = FontWeight.Medium))
                append("|")
                pop()
            }
        }
    }
    return if (enabled) built else null
}
