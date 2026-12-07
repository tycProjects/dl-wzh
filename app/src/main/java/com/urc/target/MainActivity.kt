package com.urc.target

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.random.Random

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(
                primary = Color(0xFFFF3434),
                background = Color(0xFF090909),
                surface = Color(0xFF191919)
            )) {
                val context = this
                Surface(Modifier.fillMaxSize(), color = Color(0xFF090909)) {
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                        
            var code by remember { mutableStateOf("") }
            var approved by remember { mutableStateOf(false) }
            Column(Modifier.fillMaxSize().background(Color(0xFF090909)).padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text("URC // TARGET", color = Color(0xFFFF3434), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text("Perangkat Target", color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.Bold)
                Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF1B1111)), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("PAIRING", color = Color.LightGray, fontSize = 12.sp)
                        Text("Masukkan kode Controller", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        OutlinedTextField(value = code, onValueChange = { code = it.uppercase() }, label = { Text("Kode koneksi") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                        Button(onClick = { approved = code.trim().length >= 6 }, enabled = code.trim().length >= 6, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF9E1717))) { Text("Ajukan koneksi demo") }
                    }
                }
                if (approved) {
                    Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF211616)), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Permintaan koneksi", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                            Text("Controller meminta sesi demo. Pastikan kamu mengenali perangkat yang meminta akses.", color = Color.LightGray)
                            Button(onClick = { approved = false }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF9E1717))) { Text("Setujui demo lokal") }
                            Text("Persetujuan ini hanya mengubah tampilan demo; belum membuka akses perangkat.", color = Color.Gray, fontSize = 11.sp)
                        }
                    }
                }
                Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF171717)), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Privasi & izin", color = Color.White, fontWeight = FontWeight.Bold)
                        Text("Tidak ada kamera, mikrofon, layar, file, atau data pribadi yang diakses dalam versi demo ini.", color = Color.LightGray)
                    }
                }
                Spacer(Modifier.weight(1f))
                Text("Aplikasi tetap terlihat saat sesi aktif. Izin Android diberikan satu per satu oleh pemilik HP.", color = Color.Gray, fontSize = 11.sp)
            }
        
                    }
                }
            }
        }
    }
}

private fun makeCode(): String {
    val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    return (1..3).joinToString("-") { (1..4).map { chars[Random.nextInt(chars.length)] }.joinToString("") }
}

private fun copyCode(context: Context, code: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText("URC pairing code", code))
}
