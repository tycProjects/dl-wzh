package com.aiscreentranslator

import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext\nimport androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight\nimport androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.aiscreentranslator.capture.ScreenCaptureService
import com.aiscreentranslator.ui.TranslatorTheme

class MainActivity : ComponentActivity() {
    private var selectedMode = ScreenCaptureService.MODE_LIVE

    private val captureLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK && result.data != null) {
            val service = Intent(this, ScreenCaptureService::class.java).apply {
                action = ScreenCaptureService.ACTION_START
                putExtra(ScreenCaptureService.EXTRA_RESULT_CODE, result.resultCode)
                putExtra(ScreenCaptureService.EXTRA_DATA, result.data)
                putExtra(ScreenCaptureService.EXTRA_MODE, selectedMode)
            }
            startForegroundService(service)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            TranslatorTheme {
                TranslatorHome(
                    onRequestCapture = { mode ->
                        selectedMode = mode
                        if (!Settings.canDrawOverlays(this)) {
                            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:$packageName")))
                        } else {
                            showAndroidCaptureConsent()
                        }
                    },
                    onOverlayPermission = {
                        if (!Settings.canDrawOverlays(this)) {
                            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:$packageName")))
                        }
                    },
                    onStop = {
                        startService(Intent(this, ScreenCaptureService::class.java).apply {
                            action = ScreenCaptureService.ACTION_STOP
                        })
                    }
                )
            }
        }
    }

    private fun showAndroidCaptureConsent() {
        val manager = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        captureLauncher.launch(manager.createScreenCaptureIntent())
    }
}

@Composable
private fun TranslatorHome(
    onRequestCapture: (String) -> Unit,
    onOverlayPermission: () -> Unit,
    onStop: () -> Unit
) {
    val context = LocalContext.current
    var mode by remember { mutableStateOf(ScreenCaptureService.MODE_LIVE) }
    var showConsent by remember { mutableStateOf(false) }
    var showApiSettings by remember { mutableStateOf(false) }
    var apiKey by remember { mutableStateOf(context.getPrefs().getString("gemini_key", "").orEmpty()) }
    var model by remember { mutableStateOf(context.getPrefs().getString("gemini_model", "gemini-2.5-flash").orEmpty()) }

    if (showConsent) {
        AlertDialog(
            onDismissRequest = { showConsent = false },
            title = { Text("อนุญาตแชร์หน้าจอเพื่อแปล") },
            text = {
                Text(
                    "AI Screen Translator จะใช้ภาพหน้าจอที่คุณเลือกแชร์เพื่ออ่านข้อความจากซับไตเติลอนิเมะจีน " +
                    "และแปลเป็นภาษาไทยผ่านหน้าต่างลอย ภาพจะถูกประมวลผลบนอุปกรณ์เพื่ออ่านข้อความ " +
                    "และส่งเฉพาะข้อความที่ตรวจพบไปยัง AI เมื่อมีการตั้งค่า API เท่านั้น " +
                    "คุณสามารถหยุดการแชร์หน้าจอได้ทุกเมื่อจากแอปหรือการแจ้งเตือน"
                )
            },
            confirmButton = {
                Button(onClick = {
                    showConsent = false
                    onRequestCapture(mode)
                }) { Text("ดำเนินการและขออนุญาต Android") }
            },
            dismissButton = {
                TextButton(onClick = { showConsent = false }) { Text("ยกเลิก") }
            }
        )
    }

    if (showApiSettings) {
        AlertDialog(
            onDismissRequest = { showApiSettings = false },
            title = { Text("ตั้งค่า Gemini API") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("ใส่ API Key ของคุณ ระบบจะเก็บไว้ใน SharedPreferences ของแอปนี้เท่านั้น")
                    OutlinedTextField(
                        value = apiKey,
                        onValueChange = { apiKey = it },
                        label = { Text("Gemini API Key") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation()
                    )
                    OutlinedTextField(
                        value = model,
                        onValueChange = { model = it },
                        label = { Text("Model") },
                        singleLine = true
                    )
                    Text("ไม่ควรแชร์ APK ที่มี API Key ของคุณกับผู้อื่น",
                        style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                Button(onClick = {
                    context.getPrefs().edit().putString("gemini_key", apiKey.trim())
                        .putString("gemini_model", model.trim()).apply()
                    showApiSettings = false
                }) { Text("บันทึก") }
            },
            dismissButton = {
                TextButton(onClick = { showApiSettings = false }) { Text("ปิด") }
            }
        )
    }

    Scaffold(containerColor = Color(0xFF080B12)) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = RoundedCornerShape(16.dp), color = Color(0xFF142B50)) {
                    Icon(Icons.Default.Translate, null, tint = Color(0xFF66A9FF),
                        modifier = Modifier.padding(12.dp).size(28.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("AI Screen Translator", color = Color.White,
                        style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("Chinese anime • English • Thai", color = Color(0xFF9BA8BC))
                }
            }

            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF111A2A)),
                shape = RoundedCornerShape(24.dp)) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("แปลซับอนิเมะจีนบนหน้าจอ", color = Color(0xFF75B4FF),
                        style = MaterialTheme.typography.labelLarge)
                    Text("ดูอนิเมะต่อ แปลไทยไปพร้อมกัน", color = Color.White,
                        style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text("แชร์หน้าจอให้แอปอ่านข้อความจีนจากซับ แล้วแสดงคำแปลไทยเป็นหน้าต่างลอย",
                        color = Color(0xFFB8C4D8))
                    Button(onClick = { showConsent = true }, modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2678E8))) {
                        Icon(Icons.Default.ScreenShare, null)
                        Spacer(Modifier.width(8.dp))
                        Text("อนุญาตแชร์หน้าจอและเริ่มแปล")
                    }
                    OutlinedButton(onClick = onStop, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.Stop, null)
                        Spacer(Modifier.width(8.dp))
                        Text("หยุดแปล / หยุดแชร์หน้าจอ")
                    }
                    OutlinedButton(onClick = onOverlayPermission, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.Layers, null)
                        Spacer(Modifier.width(8.dp))
                        Text("ตั้งค่าสิทธิ์แสดงหน้าต่างลอย")
                    }
                }
            }

            Text("รูปแบบการแปล", color = Color.White, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ModeCard("Instant", "แปลหนึ่งภาพหน้าจอ", mode == ScreenCaptureService.MODE_INSTANT,
                    Modifier.weight(1f)) { mode = ScreenCaptureService.MODE_INSTANT }
                ModeCard("Live", "แปลซับต่อเนื่อง", mode == ScreenCaptureService.MODE_LIVE,
                    Modifier.weight(1f)) { mode = ScreenCaptureService.MODE_LIVE }
            }

            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF111A2A)),
                shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("การแปลอนิเมะจีน", color = Color.White, fontWeight = FontWeight.SemiBold)
                    Text("ระบบจะพยายามอ่านข้อความซับที่มองเห็นบนหน้าจอ เช่น 字幕 ภาษาจีนตัวย่อ/ตัวเต็ม",
                        color = Color(0xFFB8C4D8))
                    Text("เหมาะกับซับที่คมชัดและไม่ถูกบัง หากแอปเล่นวิดีโอป้องกันการจับภาพ (DRM / FLAG_SECURE) จะไม่สามารถอ่านซับได้",
                        color = Color(0xFFFFC66D), style = MaterialTheme.typography.bodySmall)
                }
            }

            OutlinedButton(onClick = { showApiSettings = true }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Key, null)
                Spacer(Modifier.width(8.dp))
                Text("ตั้งค่า Gemini API")
            }
            Text("ข้อควรทราบ: Android จะแสดงหน้าต่างยืนยันการแชร์หน้าจอของระบบทุกครั้งที่เริ่มเซสชัน",
                color = Color(0xFF77869D), style = MaterialTheme.typography.bodySmall)
        }
    }
}

private fun android.content.Context.getPrefs() =
    getSharedPreferences("translator_settings", android.content.Context.MODE_PRIVATE)

@Composable
private fun ModeCard(title: String, subtitle: String, selected: Boolean,
                     modifier: Modifier = Modifier, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = modifier,
        colors = CardDefaults.cardColors(containerColor =
            if (selected) Color(0xFF18345A) else Color(0xFF111A2A)),
        shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, color = Color.White, fontWeight = FontWeight.Bold)
            Text(subtitle, color = Color(0xFF9BA8BC), style = MaterialTheme.typography.bodySmall)
        }
    }
}
