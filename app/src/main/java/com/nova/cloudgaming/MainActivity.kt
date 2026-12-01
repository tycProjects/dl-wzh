package com.nova.cloudgaming

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private data class GamingService(
    val name: String,
    val description: String,
    val url: String,
    val category: String
)

private val services = listOf(
    GamingService("Xbox Cloud Gaming", "Stream supported Xbox games with Game Pass Ultimate.", "https://www.xbox.com/play", "CLOUD"),
    GamingService("NVIDIA GeForce NOW", "Stream games you own from supported PC game stores.", "https://play.geforcenow.com/", "CLOUD"),
    GamingService("PlayStation Remote Play", "Play from your own PS5 or PS4 using Sony Remote Play.", "https://play.google.com/store/apps/details?id=com.playstation.remoteplay", "REMOTE PLAY"),
    GamingService("Boosteroid", "Cloud PC gaming on supported devices and regions.", "https://cloud.boosteroid.com/", "CLOUD"),
    GamingService("Steam Link", "Stream games from your own PC running Steam.", "https://play.google.com/store/apps/details?id=com.valvesoftware.steamlink", "REMOTE PLAY"),
    GamingService("Amazon Luna", "Cloud gaming service; availability depends on your region.", "https://luna.amazon.com/", "CLOUD")
)

private val bg = Color(0xFF080B14)
private val panel = Color(0xFF151B2B)
private val accent = Color(0xFF7C5CFF)
private val muted = Color(0xFFAAB3C7)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { NovaApp() }
    }
}

@Composable
private fun NovaApp() {
    val context = LocalContext.current
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = accent,
            background = bg,
            surface = panel,
            onBackground = Color.White,
            onSurface = Color.White
        )
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = bg) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 28.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.SportsEsports, contentDescription = null, tint = accent, modifier = Modifier.size(34.dp))
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("NOVA", fontSize = 28.sp, fontWeight = FontWeight.Black, color = Color.White, letterSpacing = 3.sp)
                            Text("CLOUD GAMING HUB", fontSize = 10.sp, color = muted, letterSpacing = 2.sp)
                        }
                        Spacer(Modifier.weight(1f))
                        Surface(color = Color(0xFF17382F), shape = RoundedCornerShape(50)) {
                            Text("ANDROID", color = Color(0xFF78E0B5), modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                item {
                    Surface(color = panel, shape = RoundedCornerShape(22.dp)) {
                        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Cloud, contentDescription = null, tint = accent)
                                Spacer(Modifier.width(8.dp))
                                Text("Your gaming hub", fontSize = 19.sp, fontWeight = FontWeight.Bold)
                            }
                            Text(
                                "Choose a service to start cloud gaming or remote play. Games run on the provider's servers or your own console/PC and stream to this phone.",
                                color = muted, fontSize = 13.sp, lineHeight = 19.sp
                            )
                        }
                    }
                }
                item {
                    Text("GAMING SERVICES", color = muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                }
                items(services) { service ->
                    ServiceCard(service = service) {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(service.url))
                        context.startActivity(intent)
                    }
                }
                item {
                    Surface(color = panel, shape = RoundedCornerShape(20.dp)) {
                        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Gamepad, contentDescription = null, tint = accent)
                                Spacer(Modifier.width(8.dp))
                                Text("Controller support", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                            }
                            Text(
                                "Connect a Bluetooth or USB-C controller in Android Settings. The selected gaming service handles controller input during play. Compatibility varies by service, game and controller.",
                                color = muted, fontSize = 13.sp, lineHeight = 19.sp
                            )
                        }
                    }
                }
                item {
                    Surface(color = Color(0xFF28233B), shape = RoundedCornerShape(18.dp)) {
                        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.Top) {
                            Icon(Icons.Default.Info, contentDescription = null, tint = Color(0xFFC7B9FF))
                            Spacer(Modifier.width(10.dp))
                            Text(
                                "NOVA is a launcher, not a PS5/Xbox hardware emulator. Each provider may require its own app, account, subscription, compatible games and a strong internet connection. Service availability varies by country.",
                                color = Color(0xFFD8D0F2), fontSize = 12.sp, lineHeight = 18.sp
                            )
                        }
                    }
                }
                item {
                    Text("NOVA • Version 1.0.0", color = muted, fontSize = 11.sp, modifier = Modifier.fillMaxWidth())
                }
            }
        }
    }
}

@Composable
private fun ServiceCard(service: GamingService, onOpen: () -> Unit) {
    Surface(color = panel, shape = RoundedCornerShape(18.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(color = Color(0xFF282342), shape = RoundedCornerShape(14.dp), modifier = Modifier.size(48.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.SportsEsports, contentDescription = null, tint = Color(0xFFC7B9FF), modifier = Modifier.size(25.dp))
                }
            }
            Spacer(Modifier.width(13.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(service.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Text(service.description, color = muted, fontSize = 11.sp, lineHeight = 15.sp)
                Text(service.category, color = Color(0xFFB9A8FF), fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.3.sp)
            }
            Spacer(Modifier.width(8.dp))
            FilledTonalButton(onClick = onOpen, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)) {
                Text("OPEN", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(4.dp))
                Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(14.dp))
            }
        }
    }
}
