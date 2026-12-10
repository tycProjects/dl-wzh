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
 * Gaya lirik ala kode VS Code (One Dark Pro). Setiap baris dibungkus menjadi satu statement kode nyata,
 * dan teks lirik utuh tampil di dalam string atau komentar, seperti kode sungguhan.
 * Pola dipilih deterministik dari isi baris, jadi baris yang sama selalu tampil sama tanpa berkedip.
 * Contoh: "datang lagi" bisa tampil sebagai  const lirik = "datang lagi";  atau  // datang lagi
 * Ini hanya tampilan. Teks lirik asli tidak diubah (tanda kutip hanya di-escape seperti kode asli).
 */
object CodeLyric {
    private val KW = Color(0xFFC678DD).copy(alpha = 0.92f)      // const, await, if, return, export
    private val FN = Color(0xFF61AFEF)                          // nama fungsi / method
    private val VAR = Color(0xFFE06C75).copy(alpha = 0.95f)    // variabel dan objek
    private val STR = Color(0xFF98C379).copy(alpha = 0.92f)    // isi string
    private val OP = Color(0xFF56B6C2).copy(alpha = 0.9f)      // =, =>
    private val BRACKET = Color(0xFFE5C07B).copy(alpha = 0.8f) // ( ) { }
    private val PUNCT = Color(0xFF8B949E).copy(alpha = 0.7f)   // ; . ,
    private val COMMENT = Color(0xFF7F848E).copy(alpha = 0.9f) // komentar
    private val PLAIN = Color(0xFFABB2BF)

    /** Warna kursor ketikan, biru One Dark yang sama dengan nama fungsi. */
    val CARET = Color(0xFF61AFEF)

    private class Piece(val text: String, val color: Color)

    /** Escape seperti string kode: backslash dan tanda kutip ganda. */
    private fun escape(s: String) = s.replace("\\", "\\\\").replace("\"", "\\\"")

    private fun pieces(line: String): List<Piece> {
        val raw = line.trim().replace(Regex("\\s+"), " ")
        if (raw.isEmpty()) return emptyList()
        val body = escape(raw)
        val str = listOf(Piece("\"", STR), Piece(body, STR), Piece("\"", STR))
        // Nama identifier mengikuti bahasa aplikasi; string dan komentar tetap teks lirik.
        fun id(idText: String, enText: String) = com.faris.island.core.Lang.tr(idText, enText)
        fun k(t: String) = Piece(t, KW)
        fun f(t: String) = Piece(t, FN)
        fun v(t: String) = Piece(t, VAR)
        fun o(t: String) = Piece(t, OP)
        fun b(t: String) = Piece(t, BRACKET)
        fun p(t: String) = Piece(t, PUNCT)
        val sp = Piece(" ", PLAIN)
        return when (Math.floorMod(raw.hashCode(), 7)) {
            0 -> listOf(k("const"), sp, v(id("lirik", "lyric")), sp, o("="), sp) + str + listOf(p(";"))
            1 -> listOf(k("await"), sp, f(id("nyanyi", "sing")), b("(")) + str + listOf(b(")"), p(";"))
            2 -> listOf(k("if"), sp, b("("), v(id("hati", "heart")), b(")"), sp, k("return"), sp) + str + listOf(p(";"))
            3 -> listOf(v(id("lirik", "lyric")), p("."), f("push"), b("(")) + str + listOf(b(")"), p(";"))
            4 -> listOf(
                k("export"), sp, k("const"), sp, v(id("bait", "verse")), sp, o("="), sp, b("("), b(")"), sp, o("=>"), sp
            ) + str + listOf(p(";"))
            5 -> listOf(v("console"), p("."), f("log"), b("(")) + str + listOf(b(")"), p(";"))
            else -> listOf(Piece("// ", COMMENT), Piece(raw, COMMENT))
        }
    }

    /** Teks yang tampil (panjang dan isinya sama dengan [annotate]), dipakai untuk mengukur lebar. */
    fun display(line: String): String = pieces(line).joinToString("") { it.text }

    /** Teks berwarna untuk ditampilkan. */
    fun annotate(line: String): AnnotatedString = buildAnnotatedString {
        for (p in pieces(line)) {
            pushStyle(SpanStyle(color = p.color))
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
