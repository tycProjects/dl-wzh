@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package com.shinobi.planner

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.MediaPlayer
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject
import java.time.*
import java.time.format.DateTimeFormatter

data class Task(val id: Long, val title: String, val rank: String, val at: Long, val done: Boolean)

val RANKS = listOf("D", "C", "B", "A", "S")
fun xp(r: String) = when (r) { "D" -> 10; "C" -> 20; "B" -> 40; "A" -> 70; else -> 120 }
fun rankColor(r: String) = when (r) {
    "D" -> Color(0xFF9AA4B2); "C" -> Color(0xFF3DDC97); "B" -> Color(0xFF4DA3FF)
    "A" -> Color(0xFFB76CFF); else -> Color(0xFFFF7A18)
}
val ET: ZoneId = ZoneId.of("Africa/Addis_Ababa")

class Store(c: Context) {
    private val p = c.getSharedPreferences("shinobi", Context.MODE_PRIVATE)
    fun load(): List<Task> = runCatching {
        val a = JSONArray(p.getString("t", "[]"))
        (0 until a.length()).map {
            val o = a.getJSONObject(it)
            Task(o.getLong("id"), o.getString("t"), o.getString("r"), o.getLong("a"), o.getBoolean("d"))
        }
    }.getOrDefault(emptyList())
    fun save(l: List<Task>) {
        val a = JSONArray()
        l.forEach { a.put(JSONObject().put("id", it.id).put("t", it.title).put("r", it.rank).put("a", it.at).put("d", it.done)) }
        p.edit().putString("t", a.toString()).apply()
    }
    fun flag(k: String, d: Boolean) = p.getBoolean(k, d)
    fun setFlag(k: String, v: Boolean) = p.edit().putBoolean(k, v).apply()
}

class Reminder : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (!Store(c).flag("notif", true)) return
        val nm = c.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("m", "Missions", NotificationManager.IMPORTANCE_HIGH))
        nm.notify(i.getIntExtra("id", 0), Notification.Builder(c, "m")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Mission time!").setContentText(i.getStringExtra("t")).build())
    }
}

fun pend(c: Context, t: Task): PendingIntent {
    val k = (t.id % 1000000000).toInt()
    return PendingIntent.getBroadcast(c, k, Intent(c, Reminder::class.java).putExtra("t", t.title).putExtra("id", k),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
}
fun schedule(c: Context, t: Task) {
    if (t.at > System.currentTimeMillis())
        c.getSystemService(AlarmManager::class.java).setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t.at, pend(c, t))
}
fun cancel(c: Context, t: Task) = c.getSystemService(AlarmManager::class.java).cancel(pend(c, t))

fun label(t: Long, h24: Boolean): String {
    val z = Instant.ofEpochMilli(t).atZone(ET)
    val d = z.toLocalDate(); val today = LocalDate.now(ET)
    val day = when (d) { today -> "Today"; today.plusDays(1) -> "Tomorrow"; else -> d.format(DateTimeFormatter.ofPattern("MMM d")) }
    return day + " · " + z.format(DateTimeFormatter.ofPattern(if (h24) "HH:mm" else "h:mm a"))
}

fun Modifier.glass(r: Int = 24): Modifier {
    val s = RoundedCornerShape(r.dp)
    return clip(s)
        .background(Brush.linearGradient(listOf(Color(0x33FFFFFF), Color(0x0FFFFFFF))))
        .border(1.dp, Brush.linearGradient(listOf(Color(0x66FFFFFF), Color(0x10FFFFFF))), s)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= 33)
            registerForActivityResult(ActivityResultContracts.RequestPermission()) {}.launch(Manifest.permission.POST_NOTIFICATIONS)
        setContent { MaterialTheme(colorScheme = darkColorScheme(primary = Color(0xFFFF7A18))) { App(Store(this)) } }
    }
}

@Composable
fun Sw(l: String, v: Boolean, f: (Boolean) -> Unit) = Row(
    Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically
) { Text(l, Modifier.weight(1f), Color.White); Switch(v, f) }

@Composable
fun App(st: Store) {
    val ctx = LocalContext.current
    var tasks by remember { mutableStateOf(st.load()) }
    var tab by remember { mutableIntStateOf(0) }
    var h24 by remember { mutableStateOf(st.flag("h24", false)) }
    var notif by remember { mutableStateOf(st.flag("notif", true)) }
    var music by remember { mutableStateOf(st.flag("music", false)) }
    var adding by remember { mutableStateOf(false) }
    fun commit(l: List<Task>) { tasks = l; st.save(l) }
    val xpTotal = tasks.filter { it.done }.sumOf { xp(it.rank) }
    val prog by animateFloatAsState((xpTotal % 100) / 100f, label = "xp")
    val glow by rememberInfiniteTransition(label = "g").animateFloat(0.2f, 0.45f, infiniteRepeatable(tween(3000), RepeatMode.Reverse), label = "a")
    val bg = ctx.resources.getIdentifier("bg_naruto", "drawable", ctx.packageName)
    val mp = remember {
        val id = ctx.resources.getIdentifier("theme_song", "raw", ctx.packageName)
        if (id != 0) MediaPlayer.create(ctx, id)?.apply { isLooping = true } else null
    }
    LaunchedEffect(music) { if (music) mp?.start() else if (mp?.isPlaying == true) mp.pause() }
    DisposableEffect(Unit) { onDispose { mp?.release() } }
    val dim = Color(0xB3FFFFFF)

    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF070B1F), Color(0xFF1A0F3A), Color(0xFF2B1208))))) {
        if (bg != 0) Image(painterResource(bg), null, Modifier.fillMaxSize().alpha(0.35f), contentScale = ContentScale.Crop)
        Box(Modifier.offset((-100).dp, (-80).dp).size(380.dp)
            .background(Brush.radialGradient(listOf(Color(0xFFFF7A18).copy(alpha = glow), Color.Transparent)), CircleShape))
        Box(Modifier.align(Alignment.BottomEnd).offset(80.dp, 60.dp).size(340.dp)
            .background(Brush.radialGradient(listOf(Color(0xFF4DA3FF).copy(alpha = glow), Color.Transparent)), CircleShape))

        Column(Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 16.dp)) {
            Text("SHINOBI PLANNER", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Black,
                letterSpacing = 3.sp, modifier = Modifier.padding(vertical = 14.dp))
            if (tab == 0) {
                Column(Modifier.glass().fillMaxWidth().padding(16.dp)) {
                    Text("Level ${xpTotal / 100 + 1}", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text("$xpTotal XP · ${tasks.count { it.done }}/${tasks.size} missions done", color = dim, fontSize = 13.sp)
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(progress = { prog }, modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
                        color = Color(0xFFFF7A18), trackColor = Color(0x33FFFFFF))
                }
                Spacer(Modifier.height(12.dp))
                LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 170.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(tasks.sortedBy { it.at }, key = { it.id }) { t ->
                        val rc = rankColor(t.rank)
                        Row(Modifier.animateItem().glass(20).fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(44.dp).shadow(10.dp, CircleShape, ambientColor = rc, spotColor = rc)
                                .background(Brush.linearGradient(listOf(rc, rc.copy(alpha = 0.5f))), CircleShape), contentAlignment = Alignment.Center) {
                                Text(t.rank, color = Color.White, fontWeight = FontWeight.Black)
                            }
                            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                                Text(t.title, color = Color.White, fontWeight = FontWeight.SemiBold,
                                    textDecoration = if (t.done) TextDecoration.LineThrough else null)
                                Text(label(t.at, h24) + " · +${xp(t.rank)} XP", color = dim, fontSize = 12.sp)
                            }
                            Text("✕", color = Color(0x99FFFFFF), modifier = Modifier.clickable { cancel(ctx, t); commit(tasks - t) }.padding(8.dp))
                            Box(Modifier.size(34.dp).border(2.dp, Color(0xFFFF7A18), CircleShape)
                                .background(if (t.done) Color(0xFFFF7A18) else Color.Transparent, CircleShape)
                                .clickable {
                                    val n = t.copy(done = !t.done)
                                    if (n.done) cancel(ctx, n) else if (notif) schedule(ctx, n)
                                    commit(tasks.map { if (it.id == t.id) n else it })
                                }, contentAlignment = Alignment.Center) {
                                if (t.done) Text("✓", color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            } else {
                Column(Modifier.glass().fillMaxWidth().padding(16.dp)) {
                    Sw("24-hour time", h24) { v -> h24 = v; st.setFlag("h24", v) }
                    Sw("Mission reminders", notif) { v ->
                        notif = v; st.setFlag("notif", v)
                        tasks.forEach { t -> if (!v) cancel(ctx, t) else if (!t.done) schedule(ctx, t) }
                    }
                    Sw("Theme music", music) { v -> music = v; st.setFlag("music", v) }
                    Text("Time zone: Ethiopia (Africa/Addis_Ababa)", color = dim, fontSize = 13.sp, modifier = Modifier.padding(top = 12.dp))
                }
            }
        }

        Row(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(16.dp).glass(32).padding(6.dp)) {
            listOf("Missions", "Settings").forEachIndexed { i, n ->
                Text(n, color = Color.White, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clip(CircleShape).background(if (tab == i) Color(0x55FF7A18) else Color.Transparent)
                        .clickable { tab = i }.padding(horizontal = 28.dp, vertical = 12.dp))
            }
        }
        if (tab == 0) Box(Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(end = 20.dp, bottom = 96.dp).size(58.dp)
            .shadow(16.dp, CircleShape, spotColor = Color(0xFFFF7A18))
            .background(Brush.linearGradient(listOf(Color(0xFFFF7A18), Color(0xFFFF3D00))), CircleShape)
            .clickable { adding = true }, contentAlignment = Alignment.Center) { Text("+", color = Color.White, fontSize = 30.sp) }
    }

    if (adding) {
        var title by remember { mutableStateOf("") }
        var rank by remember { mutableStateOf("D") }
        val ts = rememberTimePickerState(is24Hour = h24)
        AlertDialog(onDismissRequest = { adding = false }, title = { Text("New mission") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    OutlinedTextField(title, { title = it }, label = { Text("Mission") }, singleLine = true)
                    Row(Modifier.padding(vertical = 8.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        RANKS.forEach { r -> FilterChip(rank == r, { rank = r }, { Text(r) }) }
                    }
                    TimeInput(ts)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (title.isNotBlank()) {
                        val now = ZonedDateTime.now(ET)
                        var z = now.withHour(ts.hour).withMinute(ts.minute).withSecond(0).withNano(0)
                        if (z.isBefore(now)) z = z.plusDays(1)
                        val t = Task(System.currentTimeMillis(), title.trim(), rank, z.toInstant().toEpochMilli(), false)
                        if (notif) schedule(ctx, t)
                        commit(tasks + t); adding = false
                    }
                }) { Text("Add") }
            },
            dismissButton = { TextButton({ adding = false }) { Text("Cancel") } })
    }
}
