package com.urc.controller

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
                        
            var code by remember { mutableStateOf(makeCode()) }
            var entered by remember { mutableStateOf("") }
            var connected by remember { mutableStateOf(false) }
            Column(Modifier.fillMaxSize().background(Color(0xFF090909)).padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text("URC // CONTROLLER", color = Color(0xFFFF3434), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text("Perangkat saya", color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.Bold)
                Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF1B1111)), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("KODE PAIRING DEMO", color = Color.LightGray, fontSize = 12.sp)
                        Text(code, color = Color(0xFFFF5555), fontSize = 30.sp, fontWeight = FontWeight.Bold)
                        Button(onClick = { copyCode(context, code) }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF9E1717))) { Text("Salin kode") }
                        Text("Kode ini hanya contoh lokal. Belum terhubung ke server.", color = Color.LightGray, fontSize = 12.sp)
                    }
                }
                Text("Sambungkan Target", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                OutlinedTextField(value = entered, onValueChange = { entered = it.uppercase() }, label = { Text("Masukkan kode dari HP Target") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                Button(onClick = { connected = entered.trim() == code }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF9E1717))) { Text("Coba sambungkan") }
                if (connected) {
                    Text("Kode cocok — simulasi berhasil.", color = Color(0xFF8BE28B))
                    Text("Panel kontrol demo", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    listOf("Berbagi layar (belum aktif)", "Kamera dengan izin (belum aktif)", "Berbagi file pilihan (belum aktif)", "Status baterai (belum aktif)", "Putuskan sesi demo").forEach { item ->
                        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF191919)), modifier = Modifier.fillMaxWidth()) { Text(item, color = Color.White, modifier = Modifier.padding(14.dp)) }
                    }
                }
                Spacer(Modifier.weight(1f))
                Text("Akses jarak jauh nyata memerlukan backend aman dan persetujuan Target.", color = Color.Gray, fontSize = 11.sp)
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
