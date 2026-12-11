package com.faris.island.island

import androidx.compose.ui.Modifier
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import com.faris.island.core.ScreenState
import kotlinx.coroutines.delay

/**
 * Durasi panggilan yang berjalan. Hemat resource:
 *  - Hanya satu wake-up per detik, dan hanya saat layar menyala. Saat layar mati loop berhenti total,
 *    jadi tidak ada CPU yang terpakai sama sekali.
 *  - Recomposition hanya terjadi di komponen ini (state-nya primitif, tanpa boxing).
 *  - Tidak ada alokasi per tick selain string teks yang memang berubah.
 */
@Composable
fun CallElapsed(
    connectedAt: Long,
    color: Color,
    fontSize: TextUnit,
    modifier: Modifier = Modifier
) {
    val screenOn by ScreenState.interactive.collectAsState()
    var now by remember(connectedAt) { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(connectedAt, screenOn) {
        if (!screenOn) return@LaunchedEffect
        while (true) {
            now = System.currentTimeMillis()
            // Bangun tepat di batas detik berikutnya, bukan setiap 1000 ms dari titik acak.
            delay(1000L - (now % 1000L))
        }
    }
    Text(
        text = formatCallDuration(now - connectedAt),
        color = color,
        fontSize = fontSize,
        fontWeight = FontWeight.Medium,
        maxLines = 1,
        modifier = modifier
    )
}

/** m:ss, atau h:mm:ss setelah satu jam. Tanpa String.format supaya tidak ada Formatter per tik. */
fun formatCallDuration(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) "$h:${pad2(m)}:${pad2(s)}" else "${pad2(m)}:${pad2(s)}"
}

private fun pad2(v: Long): String = if (v < 10) "0$v" else v.toString()
