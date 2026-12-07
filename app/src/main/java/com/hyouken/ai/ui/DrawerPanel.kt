package com.hyouken.ai.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hyouken.ai.data.GitHub
import com.hyouken.ai.data.Skill
import com.hyouken.ai.data.Store
import com.hyouken.ai.data.Tools
import com.hyouken.ai.overlay.FloatingService
import kotlinx.coroutines.launch

@Composable
private fun Label(t: String) =
    Text(t, color = HC.Muted, fontSize = 12.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 14.dp, bottom = 2.dp))

@Composable
private fun Card(content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(HC.Surface2).padding(14.dp)
    ) { content() }
}

@Composable
private fun Field(value: String, onChange: (String) -> Unit, hint: String, singleLine: Boolean = true, secret: Boolean = false) {
    Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).border(1.dp, HC.Line, RoundedCornerShape(12.dp)).padding(12.dp)
    ) {
        BasicTextField(
            value, onChange, singleLine = singleLine, maxLines = if (singleLine) 1 else 6,
            textStyle = TextStyle(color = HC.Text, fontSize = 14.sp),
            cursorBrush = SolidColor(HC.Accent),
            visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
            decorationBox = { inner ->
                Box { if (value.isEmpty()) Text(hint, color = HC.Muted, fontSize = 14.sp); inner() }
            }
        )
    }
}

@Composable
private fun switchColors() = SwitchDefaults.colors(
    checkedTrackColor = HC.Accent, checkedThumbColor = Color.White,
    uncheckedTrackColor = HC.Surface, uncheckedThumbColor = HC.Muted, uncheckedBorderColor = HC.Line,
)

@Composable
fun DrawerPanel() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var showAdd by remember { mutableStateOf(false) }
    var showGh by remember { mutableStateOf(false) }
    var ghStatus by remember { mutableStateOf(if (Store.githubToken.isBlank()) "Belum terhubung" else "Token tersimpan") }
    var wsCount by remember { mutableIntStateOf(Store.workspace.walkTopDown().count { it.isFile }) }

    LazyColumn(
        Modifier.fillMaxHeight().statusBarsPadding(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                HyoukenLogo(1f, Modifier.size(40.dp))
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("Hyouken AI", color = HC.Text, fontSize = 22.sp, fontWeight = FontWeight.Medium)
                    Text("Agen AI di sakumu", color = HC.Muted, fontSize = 13.sp)
                }
            }
        }

        item { Label("SKILL") }
        items(Store.skills, key = { it.id }) { s -> SkillRow(s) }
        item {
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).border(1.dp, HC.Line, RoundedCornerShape(14.dp))
                    .clickable { showAdd = true }.padding(14.dp)
            ) { Text("+ Skill baru", color = HC.Text, fontSize = 14.sp) }
        }

        item { Label("PLUGIN") }
        item {
            Card {
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("GitHub", color = HC.Text, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                        Text(ghStatus, color = HC.Muted, fontSize = 12.sp)
                    }
                    TextButton(onClick = { showGh = true }) { Text("Atur", color = HC.Accent) }
                }
            }
        }
        item {
            Card {
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("App melayang", color = HC.Text, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                        Text("Gelembung di atas aplikasi lain", color = HC.Muted, fontSize = 12.sp)
                    }
                    Switch(
                        checked = FloatingService.running, colors = switchColors(),
                        onCheckedChange = { on ->
                            if (on) {
                                if (!Settings.canDrawOverlays(ctx)) {
                                    ctx.startActivity(
                                        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${ctx.packageName}"))
                                    )
                                } else {
                                    ctx.startForegroundService(Intent(ctx, FloatingService::class.java))
                                }
                            } else {
                                ctx.stopService(Intent(ctx, FloatingService::class.java))
                            }
                        }
                    )
                }
            }
        }
        item {
            Card {
                Text("Workspace proyek", color = HC.Text, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                Text("$wsCount berkas (hasil skill Remotion dan HyperFrames)", color = HC.Muted, fontSize = 12.sp)
                Row {
                    TextButton(onClick = {
                        wsCount = Store.workspace.walkTopDown().count { it.isFile }
                        if (wsCount > 0) shareFile(ctx, Tools.zipWorkspace().first.absolutePath, "application/zip")
                    }) { Text("Ekspor ZIP", color = HC.Accent) }
                    TextButton(onClick = {
                        Store.workspace.deleteRecursively(); Store.workspace; wsCount = 0
                    }) { Text("Kosongkan", color = HC.Muted) }
                }
            }
        }

        item { Label("MESIN") }
        item {
            Card {
                Text("runcomputer.id", color = HC.Text, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                Text(
                    "Mode Auto memakai model gratis. API key tertanam di aplikasi dan hanya bisa diganti lewat build ulang.",
                    color = HC.Muted, fontSize = 12.sp, lineHeight = 17.sp
                )
            }
        }
    }

    if (showAdd) {
        var n by remember { mutableStateOf("") }
        var d by remember { mutableStateOf("") }
        var p by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAdd = false },
            containerColor = HC.Surface,
            title = { Text("Skill baru", color = HC.Text) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Field(n, { n = it }, "Nama")
                    Field(d, { d = it }, "Deskripsi singkat")
                    Field(p, { p = it }, "Instruksi untuk AI", singleLine = false)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (n.isNotBlank() && p.isNotBlank()) { Store.addSkill(n.trim(), d.trim(), p.trim()); showAdd = false }
                }) { Text("Simpan", color = HC.Accent) }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Batal", color = HC.Muted) } }
        )
    }

    if (showGh) {
        var tok by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showGh = false },
            containerColor = HC.Surface,
            title = { Text("Hubungkan GitHub", color = HC.Text) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Tempel Personal Access Token (izin repo). Token disimpan di perangkat ini saja.",
                        color = HC.Muted, fontSize = 13.sp
                    )
                    Field(tok, { tok = it }, "ghp_... atau github_pat_...", secret = true)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (tok.isNotBlank()) Store.githubToken = tok
                    showGh = false
                    ghStatus = "Memeriksa..."
                    scope.launch {
                        ghStatus = try { "Terhubung sebagai ${GitHub.login()}" } catch (e: Exception) { "Gagal: ${e.message}" }
                    }
                }) { Text("Simpan dan tes", color = HC.Accent) }
            },
            dismissButton = {
                TextButton(onClick = { Store.githubToken = ""; ghStatus = "Belum terhubung"; showGh = false }) {
                    Text("Putuskan", color = HC.Muted)
                }
            }
        )
    }
}

@Composable
private fun SkillRow(s: Skill) {
    Card {
        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(s.name, color = HC.Text, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                if (s.desc.isNotBlank()) Text(s.desc, color = HC.Muted, fontSize = 12.sp, lineHeight = 16.sp)
            }
            Switch(checked = s.enabled, onCheckedChange = { Store.toggleSkill(s.id) }, colors = switchColors())
        }
        if (!s.builtin) {
            TextButton(onClick = { Store.removeSkill(s.id) }) { Text("Hapus", color = HC.Muted) }
        }
    }
}
