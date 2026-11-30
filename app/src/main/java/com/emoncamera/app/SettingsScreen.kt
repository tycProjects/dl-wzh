package com.emoncamera.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Yellow = Color(0xFFFFD60A)
private val Green = Color(0xFF34C759)

private fun versionName(c: Context): String = try {
    c.packageManager.getPackageInfo(c.packageName, 0).versionName ?: "1.0"
} catch (e: Exception) { "1.0" }

@Composable
fun SettingsScreen(settings: AppSettings, stabInfo: String = "-", onClose: () -> Unit) {
    val context = LocalContext.current
    BackHandler(onBack = onClose)

    Box(
        Modifier.fillMaxSize().background(
            BrandBg
        )
    ) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
                .verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                GlassButton(onClick = onClose) { Text("‹", color = Color.White, fontSize = 28.sp) }
                Text("Pengaturan", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            }

            SectionTitle("KAMERA")
            GlassCard {
                ToggleRow("Garis grid", "Bantu komposisi (aturan sepertiga)", settings.showGrid) { settings.setGrid(it) }
                Divider()
                ToggleRow("Indikator level", "Garis horizon agar foto tidak miring", settings.showLevel) { settings.setLevel(it) }
                Divider()
                ToggleRow("Prioritaskan kualitas foto", "Matikan untuk jepret lebih cepat", settings.maxQuality) { settings.setMaxQuality(it) }
            }

            SectionTitle("KONTROL")
            GlassCard {
                ToggleRow("Getaran rana", "Haptic saat menekan tombol rana", settings.haptic) { settings.setHaptic(it) }
                Divider()
                ToggleRow("Suara rana", "Bunyi klik saat foto dan rekam video", settings.sound) { settings.setSound(it) }
                Divider()
                ToggleRow("Tombol volume sebagai rana", "Tekan volume untuk jepret / rekam", settings.volumeShutter) { settings.setVolumeShutter(it) }
            }

            SectionTitle("PENJERNIH")
            GlassCard {
                ChipSetting(
                    "Tingkat penjernih", "Pertajam detail, kontras, dan warna foto (juga foto Live)",
                    listOf("Mati" to 0, "Lembut" to 1, "Standar" to 2, "Kuat" to 3), settings.clarity
                ) { settings.setClarity(it) }
                Divider()
                InfoRow("Cara kerja", "ISP kamera + tajam lokal")
            }
            Text(
                "Standar & Kuat juga mengaktifkan mode tepi dan peredam noise kualitas tinggi dari kamera (jika HP mendukung). " +
                    "Foto di atas 26 MP memakai hasil kamera apa adanya. Tombol JERNIH di layar kamera mengganti tingkat dengan cepat.",
                color = Color.White.copy(0.5f), fontSize = 12.sp,
                modifier = Modifier.padding(horizontal = 6.dp)
            )

            SectionTitle("POTRET")
            GlassCard {
                ToggleRow(
                    "Simpan foto asli", "Salinan tanpa blur ikut disimpan agar blur bisa diubah lagi di galeri",
                    settings.portraitKeepOriginal
                ) { settings.setPortraitKeepOriginal(it) }
                Divider()
                InfoRow("Kekuatan blur", "${settings.blur}% (atur di mode Potret)")
            }

            SectionTitle("LIVE PHOTO")
            GlassCard {
                ChipSetting(
                    "Durasi klip", "Panjang video yang direkam bersama foto",
                    listOf("2 dtk" to 2, "3 dtk" to 3, "4 dtk" to 4, "5 dtk" to 5), settings.liveSeconds
                ) { settings.setLiveSeconds(it) }
                Divider()
                ToggleRow(
                    "Pra-rekam (ala iPhone)",
                    "Ikut merekam sebelum rana ditekan. Sedikit lebih boros baterai",
                    settings.livePreroll
                ) { settings.setLivePreroll(it) }
                Divider()
                ChipSetting(
                    "Momen foto", "Posisi foto di dalam klip (jumlah detik sebelum jepret)",
                    listOf("Awal" to 0, "Tengah" to 1, "Akhir" to 2), settings.liveMoment
                ) { settings.setLiveMoment(it) }
                Divider()
                ToggleRow("Rekam suara", "Ikut merekam suara di klip Live", settings.liveAudio) { settings.setLiveAudio(it) }
                Divider()
                ToggleRow("Putar otomatis di galeri", "Live berputar sekali saat dibuka", settings.liveAutoPlay) { settings.setLiveAutoPlay(it) }
                Divider()
                ToggleRow("Getar saat selesai", "Tanda Live sudah selesai direkam", settings.liveHaptic) { settings.setLiveHaptic(it) }
                Divider()
                ToggleRow("Simpan juga klip video", "Salinan MP4 di Movies/EmonCamera", settings.liveSaveClip) { settings.setLiveSaveClip(it) }
                Divider()
                InfoRow("Format", "Motion Photo (JPEG + MP4)")
            }
            Text(
                "Tahan HP diam sampai cincin di tombol rana penuh. Di galeri, tahan layar untuk memutar. " +
                    "Untuk TikTok / Instagram, bagikan sebagai \"Video MP4\".",
                color = Color.White.copy(0.5f), fontSize = 12.sp,
                modifier = Modifier.padding(horizontal = 6.dp)
            )

            SectionTitle("VIDEO")
            GlassCard {
                ChipSetting(
                    "Resolusi", "Jika HP tidak mendukung, otomatis turun",
                    listOf("HD" to 0, "Full HD" to 1, "4K" to 2), settings.videoQuality
                ) { settings.setVideoQuality(it) }
                Divider()
                ToggleRow("Stabilizer", "Kurangi getaran tangan di video & Live Photo", settings.stabilizer) { settings.setStabilizer(it) }
                Divider()
                Divider()
                InfoRow("Jenis stabilizer", stabInfo)
            }

            SectionTitle("PENYIMPANAN")
            GlassCard {
                InfoRow("Foto & Live", "Pictures/EmonCamera")
                Divider()
                InfoRow("Video", "Movies/EmonCamera")
            }

            SectionTitle("TENTANG")
            GlassCard {
                Column(
                    Modifier.fillMaxWidth().padding(vertical = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    EmonLogo(72.dp)
                    Box(Modifier.size(8.dp))
                    Text("EmonCamera", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text("Kamera liquid glass dengan Live Photo", color = Color.White.copy(0.6f), fontSize = 12.sp)
                }
                Divider()
                InfoRow("Developer", "fasszk")
                Divider()
                InfoRow("TikTok", "@raichutuber", link = true) {
                    context.startActivity(
                        Intent(Intent.ACTION_VIEW, Uri.parse("https://www.tiktok.com/@raichutuber"))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }
                Divider()
                InfoRow("Version", versionName(context))
                Divider()
                InfoRow("Minimum Android", "10 (API 29)")
            }

            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(50))
                    .background(Color.White.copy(0.10f))
                    .clickable { settings.reset() }
                    .padding(vertical = 14.dp),
                contentAlignment = Alignment.Center
            ) { Text("Reset pengaturan", color = Color(0xFFFF453A), fontWeight = FontWeight.SemiBold) }

            Text(
                "© 2026 fasszk. Semua hak dilindungi.",
                color = Color.White.copy(0.45f), fontSize = 12.sp,
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 20.dp),
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun SectionTitle(t: String) =
    Text(t, color = Color.White.copy(0.55f), fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 6.dp))

@Composable
private fun GlassCard(content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().liquidGlass(RoundedCornerShape(24.dp), 0.8f)) { content() }
}

@Composable
private fun Divider() {
    Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(0.6.dp).background(Color.White.copy(0.15f)))
}

@Composable
private fun InfoRow(label: String, value: String, link: Boolean = false, onClick: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = Color.White, fontWeight = FontWeight.Medium)
        Text(
            value,
            color = if (link) Yellow else Color.White.copy(0.7f),
            fontWeight = if (link) FontWeight.Bold else FontWeight.Normal,
            fontSize = 14.sp
        )
    }
}

@Composable
private fun ChipSetting(title: String, sub: String, options: List<Pair<String, Int>>, selected: Int, onSelect: (Int) -> Unit) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(title, color = Color.White, fontWeight = FontWeight.SemiBold)
        Text(sub, color = Color.White.copy(0.6f), fontSize = 12.sp)
        Row(
            Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            options.forEach { (label, value) ->
                val sel = selected == value
                Box(
                    Modifier.clip(RoundedCornerShape(50))
                        .background(if (sel) Color.White.copy(0.28f) else Color.White.copy(0.08f))
                        .clickable { onSelect(value) }
                        .padding(horizontal = 20.dp, vertical = 9.dp)
                ) {
                    Text(label, color = if (sel) Yellow else Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
private fun ToggleRow(title: String, sub: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = Color.White, fontWeight = FontWeight.SemiBold)
            Text(sub, color = Color.White.copy(0.6f), fontSize = 12.sp)
        }
        GlassSwitch(checked)
    }
}

@Composable
private fun GlassSwitch(on: Boolean) {
    val knob by animateDpAsState(if (on) 22.dp else 2.dp, label = "k")
    val track by animateColorAsState(if (on) Green.copy(0.85f) else Color.White.copy(0.18f), label = "t")
    Box(Modifier.size(width = 52.dp, height = 30.dp).clip(CircleShape).background(track)) {
        Box(Modifier.padding(start = knob, top = 2.dp).size(26.dp).liquidGlass(CircleShape, 2.4f))
    }
}
