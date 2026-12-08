package com.faris.island.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.faris.island.security.AccessGate
import com.faris.island.ui.theme.Ui
import kotlinx.coroutines.launch

/** Shown instead of the app until the admin's code has been accepted (once per phone). */
@Composable
fun AccessScreen(onUnlocked: () -> Unit) {
    val ctx = LocalContext.current
    var code by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    var wait by remember { mutableIntStateOf(AccessGate.secondsLocked(ctx)) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    // Countdown only while a lockout is active; nothing runs otherwise.
    LaunchedEffect(wait > 0) {
        while (wait > 0) {
            kotlinx.coroutines.delay(1000)
            wait = AccessGate.secondsLocked(ctx)
        }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp).statusBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Spacer(Modifier.height(24.dp))
        Text("Aether Island", color = Ui.Text, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Text(
            com.faris.island.core.Lang.t("Aplikasi ini terkunci. Masukkan kode akses yang Anda terima dari penjual. Tempel kode lengkap, lalu ketuk Buka."),
            color = Ui.Sub, fontSize = 14.sp, lineHeight = 20.sp
        )
        Text(
            com.faris.island.core.Lang.t("Kode tersimpan aman di HP ini. Kalau aplikasi dihapus dan dipasang ulang, Anda perlu memasukkan kode itu lagi."),
            color = Ui.Sub, fontSize = 13.sp, lineHeight = 19.sp
        )
        OutlinedTextField(
            value = code,
            onValueChange = { code = it.take(400); message = null },
            label = { Text(com.faris.island.core.Lang.t("Kode akses")) },
            minLines = 3,
            maxLines = 6,
            modifier = Modifier.fillMaxWidth()
        )
        message?.let { Text(it, color = androidx.compose.ui.graphics.Color(0xFFFF6B6B), fontSize = 13.sp, lineHeight = 18.sp) }
        if (wait > 0) {
            Text(com.faris.island.core.Lang.tr("Terlalu banyak percobaan salah. Coba lagi dalam $wait detik.", "Too many wrong attempts. Try again in $wait seconds."), color = Ui.Sub, fontSize = 13.sp)
        }
        Button(
            enabled = wait == 0 && code.isNotBlank() && !busy,
            onClick = {
                scope.launch {
                    busy = true
                    val r = AccessGate.tryUnlockOnline(ctx, code)
                    busy = false
                    when (r) {
                        is AccessGate.Attempt.Success -> { code = ""; onUnlocked() }
                        is AccessGate.Attempt.Rejected -> { message = r.message; wait = AccessGate.secondsLocked(ctx) }
                        is AccessGate.Attempt.Throttled -> wait = r.seconds
                    }
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text(if (busy) com.faris.island.core.Lang.tr("Memeriksa…", "Checking…") else com.faris.island.core.Lang.tr("Buka", "Open")) }
    }
}
