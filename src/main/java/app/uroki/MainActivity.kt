package app.uroki

import android.Manifest
import android.app.NotificationManager
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    private val askNotif = registerForActivityResult(ActivityResultContracts.RequestPermission()) { ScheduleWidget.refresh(this) }
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        if (Build.VERSION.SDK_INT >= 33) askNotif.launch(Manifest.permission.POST_NOTIFICATIONS)
        setContent { App() }
    }
    override fun onResume() { super.onResume(); ScheduleWidget.refresh(this) }
}

fun Modifier.glass(r: Int) = clip(RoundedCornerShape(r.dp))
    .background(Brush.linearGradient(listOf(Color(0x40FFFFFF), Color(0x0AFFFFFF))))
    .border(1.dp, Brush.linearGradient(listOf(Color(0x99FFFFFF), Color(0x11FFFFFF))), RoundedCornerShape(r.dp))

@Composable
fun Opt(t: String, v: Boolean, f: (Boolean) -> Unit) =
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Text(t, color = Color.White, fontSize = 14.sp); Switch(v, f)
    }

@Composable
fun App() {
    val ctx = LocalContext.current
    val prefs = remember { ctx.getSharedPreferences("p", 0) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(1000); now = System.currentTimeMillis() } }
    val s = Schedule.state(now)
    var sel by remember { mutableIntStateOf(Schedule.today()) }
    var live by remember { mutableStateOf(prefs.getBoolean("live", true)) }
    var dnd by remember { mutableStateOf(prefs.getBoolean("dnd", false)) }
    val gray = Color(0xFFA0A0A6)

    MaterialTheme(colorScheme = darkColorScheme()) {
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF303034), Color.Black)))) {
            Column(Modifier.fillMaxSize().systemBarsPadding().padding(14.dp)) {
                // маленькая шапка
                Row(Modifier.fillMaxWidth().glass(22).padding(horizontal = 16.dp, vertical = 10.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text("Уроки", color = Color.White, fontWeight = FontWeight.SemiBold)
                    // простая функция 1: сколько осталось до конца учебного дня
                    Text(s.dayEndMs?.let { "конец дня · ${Schedule.hms(it - now)}" } ?: "на сегодня всё", color = gray, fontSize = 13.sp)
                }
                Spacer(Modifier.height(12.dp))
                // дашборд
                Column(Modifier.weight(1f).fillMaxWidth().glass(32).padding(16.dp)) {
                    Text(s.label, color = gray, fontSize = 13.sp)
                    Text(s.title, color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                    Text(s.timerLabel + Schedule.hms(s.targetMs - now), color = Color.White, fontSize = 16.sp)
                    Spacer(Modifier.height(12.dp))
                    // простая функция 2: расписание на любой день недели
                    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(6.dp)) {
                        Schedule.DAYS.forEachIndexed { i, d ->
                            Box(Modifier.weight(1f).glass(14).background(if (i == sel) Color(0x55FFFFFF) else Color.Transparent).clickable { sel = i }.padding(vertical = 8.dp), Alignment.Center) { Text(d, color = Color.White) }
                        }
                    }
                    LazyColumn(Modifier.weight(1f).padding(top = 8.dp)) {
                        items(Schedule.day(sel)) { l ->
                            val on = s.current == l && s.day == sel
                            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp).glass(18).background(if (on) Color(0x33FFFFFF) else Color.Transparent).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Image(remember(l.name) { Texture.make(l.name, 160, 160).asImageBitmap() }, null, Modifier.size(44.dp))
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(l.name, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                                    Text(Schedule.fmt(l.start) + "–" + Schedule.fmt(l.end), color = gray, fontSize = 12.sp)
                                }
                                if (on) Text("идёт", color = Color.White, fontSize = 12.sp)
                            }
                        }
                    }
                    Opt("Таймер на экране блокировки", live) { live = it; prefs.edit().putBoolean("live", it).apply(); ScheduleWidget.refresh(ctx) }
                    Opt("Тихий режим на уроках", dnd) {
                        dnd = it; prefs.edit().putBoolean("dnd", it).apply()
                        if (it && !ctx.getSystemService(NotificationManager::class.java).isNotificationPolicyAccessGranted)
                            ctx.startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
                        ScheduleWidget.refresh(ctx)
                    }
                }
            }
        }
    }
}
