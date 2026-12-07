package com.hyouken.ai.ui

import android.annotation.SuppressLint
import android.webkit.WebView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.hyouken.ai.data.BuildItem
import com.hyouken.ai.data.Builds
import com.hyouken.ai.data.Store

@Composable
fun BuildScreen() {
    var prompt by remember { mutableStateOf("") }
    var playing by remember { mutableStateOf<BuildItem?>(null) }
    val ideas = listOf(
        "Game simulator kota 3D warna-warni",
        "Kalkulator patungan makan malam",
        "Game ular dengan gerak halus",
        "Timer fokus dengan animasi napas",
    )
    Box(Modifier.fillMaxSize()) {
        if (Builds.items.isEmpty()) {
            Column(Modifier.fillMaxSize().padding(horizontal = 24.dp), verticalArrangement = Arrangement.Center) {
                Text("Ubah ide jadi aplikasi", color = HC.Text, fontSize = 32.sp, fontWeight = FontWeight.Medium, lineHeight = 40.sp)
                Spacer(Modifier.height(18.dp))
                ideas.forEach { s ->
                    Box(
                        Modifier.padding(bottom = 8.dp).clip(RoundedCornerShape(16.dp))
                            .border(1.dp, HC.Line, RoundedCornerShape(16.dp))
                            .clickable { prompt = s }.padding(horizontal = 16.dp, vertical = 12.dp)
                    ) { Text(s, color = HC.Text, fontSize = 15.sp) }
                }
                Spacer(Modifier.height(120.dp))
            }
        } else {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 130.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                items(Builds.items, key = { it.id }) { b -> BuildCard(b, onPlay = { playing = b }) }
            }
        }

        val shape = RoundedCornerShape(28.dp)
        Row(
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().imePadding()
                .padding(12.dp).fillMaxWidth().clip(shape).background(HC.Surface)
                .border(1.dp, HC.Line, shape).padding(start = 18.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BasicTextField(
                value = prompt, onValueChange = { prompt = it },
                textStyle = TextStyle(color = HC.Text, fontSize = 16.sp),
                cursorBrush = SolidColor(HC.Accent), maxLines = 4,
                modifier = Modifier.weight(1f),
                decorationBox = { inner ->
                    Box { if (prompt.isEmpty()) Text("Bangun dengan Hyouken", color = HC.Muted, fontSize = 16.sp); inner() }
                }
            )
            Spacer(Modifier.width(8.dp))
            Box(
                Modifier.size(42.dp).clip(CircleShape).background(if (prompt.isBlank()) HC.Surface2 else HC.Text)
                    .clickable { if (prompt.isNotBlank()) { Builds.generate(prompt); prompt = "" } },
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Rounded.ArrowUpward, null, tint = if (prompt.isBlank()) HC.Muted else HC.Bg, modifier = Modifier.size(22.dp)) }
        }
    }

    playing?.let { PlayDialog(it) { playing = null } }
}

@Composable
private fun BuildCard(b: BuildItem, onPlay: () -> Unit) {
    val ctx = LocalContext.current
    val st = remember { MutableTransitionState(false).apply { targetState = true } }
    AnimatedVisibility(st, enter = fadeIn(tween(300)) + slideInVertically(tween(400, easing = Natural)) { it / 6 }) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(HC.Surface)) {
            Box(Modifier.fillMaxWidth().height(170.dp)) {
                MotifTile(if (b.generating) 1 else b.kind, Modifier.fillMaxSize())
                if (b.generating) {
                    Text(
                        "Merakit...  ${b.chars} karakter", color = HC.Cream, fontSize = 14.sp,
                        modifier = Modifier.align(Alignment.BottomStart).padding(16.dp)
                    )
                }
            }
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(b.title, color = HC.Text, fontSize = 16.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        when {
                            b.generating -> "Sedang dibuat"
                            b.publishing -> "Mempublikasikan..."
                            b.url != null -> b.url!!
                            else -> "Belum dipublikasikan"
                        },
                        color = if (b.url != null) HC.Teal else HC.Muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
                if (!b.generating) {
                    IconCircle(Icons.Rounded.Delete, { Builds.delete(b) }, size = 38, tint = HC.Muted)
                    Spacer(Modifier.width(6.dp))
                    if (b.url == null) {
                        IconCircle(Icons.Rounded.CloudUpload, {
                            if (Store.githubToken.isBlank()) com.hyouken.ai.data.Session.error = "Hubungkan GitHub dulu: menu, Plugin, GitHub"
                            else Builds.publish(b)
                        }, size = 38)
                    } else {
                        IconCircle(Icons.Rounded.Share, { shareText(ctx, b.url!!) }, size = 38)
                    }
                    Spacer(Modifier.width(6.dp))
                    Box(
                        Modifier.size(42.dp).clip(CircleShape).background(HC.Accent).clickable(onClick = onPlay),
                        contentAlignment = Alignment.Center
                    ) { Icon(Icons.Rounded.PlayArrow, null, tint = HC.Cream, modifier = Modifier.size(24.dp)) }
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun PlayDialog(b: BuildItem, onClose: () -> Unit) {
    val html = remember(b.id) { b.file.readText() }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(Modifier.fillMaxSize().background(HC.Bg)) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { c ->
                    WebView(c).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.allowFileAccess = false
                        settings.allowContentAccess = false
                        setBackgroundColor(0xFF0F0F10.toInt())
                        loadDataWithBaseURL("https://app.hyouken.local/", html, "text/html", "utf-8", null)
                    }
                },
                onRelease = { it.destroy() }
            )
            Box(Modifier.statusBarsPadding().padding(12.dp).align(Alignment.TopEnd)) {
                IconCircle(Icons.Rounded.Close, onClose, size = 42)
            }
        }
    }
}
