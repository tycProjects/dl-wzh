package com.hyouken.ai.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hyouken.ai.data.ChatMsg
import com.hyouken.ai.data.Kind
import com.hyouken.ai.data.Session

@Composable
fun IconCircle(icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit, size: Int = 42, tint: Color = HC.Text) {
    Box(
        Modifier.size(size.dp).clip(CircleShape).background(HC.Surface2).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Icon(icon, null, tint = tint, modifier = Modifier.size((size * 0.5f).dp)) }
}

// ---------------------------------------------------------------- daftar pesan

@Composable
fun MessageList(modifier: Modifier = Modifier) {
    val list = Session.messages.toList().asReversed()
    val showTyping = Session.busy && (list.firstOrNull()?.let { it.role == "assistant" && it.text.isEmpty() } ?: true)
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        reverseLayout = true,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (showTyping) item(key = "typing") { Typing() }
        items(list, key = { System.identityHashCode(it) }) { m ->
            if (!(m.role == "assistant" && m.text.isEmpty())) MessageItem(m)
        }
    }
}

@Composable
private fun MessageItem(m: ChatMsg) {
    val st = remember { MutableTransitionState(false).apply { targetState = true } }
    AnimatedVisibility(
        st,
        enter = fadeIn(tween(260)) + slideInVertically(tween(340, easing = Natural)) { it / 5 }
    ) {
        when {
            m.kind == Kind.TOOL -> ToolCard(m)
            m.role == "user" -> Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                Column(
                    Modifier.widthIn(max = 300.dp).clip(RoundedCornerShape(20.dp))
                        .border(1.dp, HC.Line, RoundedCornerShape(20.dp)).padding(horizontal = 16.dp, vertical = 11.dp)
                ) {
                    if (m.imageB64 != null) Text("Foto terlampir", color = HC.Muted, fontSize = 12.sp)
                    Text(m.text, color = HC.Text, fontSize = 16.sp)
                }
            }
            else -> MessageText(m.text)
        }
    }
}

@Composable
private fun Typing() {
    val tr = rememberInfiniteTransition(label = "typing")
    Row(Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (i in 0 until 3) {
            val y by tr.animateFloat(
                0f, 0f,
                infiniteRepeatable(
                    keyframes {
                        durationMillis = 1000
                        0f at 0 + i * 140
                        -7f at 200 + i * 140
                        0f at 420 + i * 140
                        0f at 1000
                    },
                    RepeatMode.Restart
                ),
                label = "d$i"
            )
            Box(Modifier.size(8.dp).graphicsLayer { translationY = y * density }.clip(CircleShape).background(HC.Accent))
        }
    }
}

// ---------------------------------------------------------------- teks ringan (markdown minimal)

private val fence = Regex("```(\\w*)\\n?(.*?)(```|\$)", RegexOption.DOT_MATCHES_ALL)

private fun inline(raw: String): AnnotatedString {
    val s = raw.replace(Regex("(?m)^#{1,6}\\s*(.+)\$"), "**\$1**")
    return buildAnnotatedString {
        var i = 0
        while (i < s.length) {
            if (s.startsWith("**", i)) {
                val e = s.indexOf("**", i + 2)
                if (e > 0) {
                    pushStyle(SpanStyle(fontWeight = FontWeight.Bold))
                    append(s.substring(i + 2, e)); pop(); i = e + 2; continue
                }
            }
            if (s[i] == '`') {
                val e = s.indexOf('`', i + 1)
                if (e > 0) {
                    pushStyle(SpanStyle(fontFamily = FontFamily.Monospace, background = HC.Surface2, fontSize = 14.sp))
                    append(s.substring(i + 1, e)); pop(); i = e + 1; continue
                }
            }
            append(s[i]); i++
        }
    }
}

@Composable
fun MessageText(text: String) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        var pos = 0
        for (m in fence.findAll(text)) {
            val before = text.substring(pos, m.range.first).trim()
            if (before.isNotEmpty()) Text(inline(before), color = HC.Text, fontSize = 16.sp, lineHeight = 24.sp)
            val lang = m.groupValues[1]
            if (lang == "tool") ToolChip(m.groupValues[2]) else CodeBlock(lang, m.groupValues[2].trimEnd())
            pos = m.range.last + 1
        }
        val rest = if (pos <= text.length) text.substring(pos).trim() else ""
        if (rest.isNotEmpty()) Text(inline(rest), color = HC.Text, fontSize = 16.sp, lineHeight = 24.sp)
    }
}

@Composable
private fun ToolChip(json: String) {
    val name = Regex("\"name\"\\s*:\\s*\"(\\w+)\"").find(json)?.groupValues?.get(1) ?: "alat"
    Row(
        Modifier.clip(RoundedCornerShape(12.dp)).background(HC.Surface2).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Rounded.Build, null, tint = HC.Accent, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(8.dp))
        Text("Menjalankan $name", color = HC.Muted, fontSize = 13.sp)
    }
}

@Composable
private fun CodeBlock(lang: String, code: String) {
    val clip = LocalClipboardManager.current
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(HC.Surface)) {
        Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 6.dp, top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(lang.ifEmpty { "kode" }, color = HC.Muted, fontSize = 12.sp, modifier = Modifier.weight(1f))
            Box(
                Modifier.size(34.dp).clip(CircleShape).clickable { clip.setText(AnnotatedString(code)) },
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Rounded.ContentCopy, null, tint = HC.Muted, modifier = Modifier.size(16.dp)) }
        }
        Text(
            code, color = HC.Text, fontFamily = FontFamily.Monospace, fontSize = 12.5.sp, lineHeight = 18.sp,
            modifier = Modifier.horizontalScroll(rememberScrollState()).padding(start = 14.dp, end = 14.dp, bottom = 12.dp)
        )
    }
}

@Composable
private fun ToolCard(m: ChatMsg) {
    val ctx = LocalContext.current
    val failed = m.text.startsWith("Error")
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(HC.Surface)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            if (failed) Icons.Rounded.Close else Icons.Rounded.Check, null,
            tint = if (failed) HC.Accent else HC.Moss, modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(m.title, color = HC.Text, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(m.text.take(160), color = HC.Muted, fontSize = 12.sp, maxLines = 3)
        }
        if (m.file != null) {
            Spacer(Modifier.width(8.dp))
            IconCircle(Icons.Rounded.Share, { shareFile(ctx, m.file, "application/zip") }, size = 38)
        }
    }
}

// ---------------------------------------------------------------- sapaan kosong

@Composable
fun Greeting(onPick: (String) -> Unit, compact: Boolean = false) {
    val ideas = listOf(
        "Buat video Remotion intro 5 detik",
        "Buat landing page kedai kopi",
        "Tampilkan repo GitHub saya",
        "Jelaskan cara kerja mesin roket",
    )
    Column(
        Modifier.fillMaxSize().padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.Center
    ) {
        val st = remember { MutableTransitionState(false).apply { targetState = true } }
        AnimatedVisibility(st, enter = fadeIn(tween(500)) + slideInVertically(tween(600, easing = Natural)) { it / 6 }) {
            Text(
                "Mau bikin apa hari ini?", color = HC.Text,
                fontSize = if (compact) 22.sp else 32.sp, fontWeight = FontWeight.Medium,
                lineHeight = if (compact) 28.sp else 40.sp
            )
        }
        Spacer(Modifier.height(18.dp))
        ideas.forEachIndexed { i, s ->
            val vis = remember { MutableTransitionState(false).apply { targetState = true } }
            AnimatedVisibility(
                vis,
                enter = fadeIn(tween(400, delayMillis = 200 + i * 90)) +
                    slideInVertically(tween(450, delayMillis = 200 + i * 90, easing = Natural)) { it / 3 }
            ) {
                Box(
                    Modifier.padding(bottom = 8.dp).clip(RoundedCornerShape(16.dp))
                        .border(1.dp, HC.Line, RoundedCornerShape(16.dp))
                        .clickable { onPick(s) }.padding(horizontal = 16.dp, vertical = 12.dp)
                ) { Text(s, color = HC.Text, fontSize = if (compact) 13.sp else 15.sp) }
            }
        }
    }
}

// ---------------------------------------------------------------- composer

@Composable
fun Composer(onAttach: (() -> Unit)? = null, onSpeak: (() -> Unit)? = null) {
    val shape = RoundedCornerShape(26.dp)
    val canSend = Session.draft.isNotBlank() || Session.attached != null
    Column(
        Modifier.fillMaxWidth().navigationBarsPadding().imePadding()
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .clip(shape).background(HC.Surface).border(1.dp, HC.Line, shape).padding(14.dp)
    ) {
        Session.attached?.let { bmp ->
            Box(Modifier.padding(bottom = 10.dp)) {
                Image(
                    bmp.asImageBitmap(), null, contentScale = ContentScale.Crop,
                    modifier = Modifier.size(64.dp).clip(RoundedCornerShape(12.dp))
                )
                Box(
                    Modifier.align(Alignment.TopEnd).size(22.dp).clip(CircleShape).background(HC.Bg)
                        .clickable { Session.clearAttachment() },
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Rounded.Close, null, tint = HC.Text, modifier = Modifier.size(14.dp)) }
            }
        }
        BasicTextField(
            value = Session.draft,
            onValueChange = { Session.draft = it },
            textStyle = TextStyle(color = HC.Text, fontSize = 16.sp),
            cursorBrush = SolidColor(HC.Accent),
            maxLines = 5,
            decorationBox = { inner ->
                Box {
                    if (Session.draft.isEmpty()) Text("Tanya apa saja...", color = HC.Muted, fontSize = 16.sp)
                    inner()
                }
            }
        )
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (onAttach != null) {
                IconCircle(Icons.Rounded.Add, onAttach, size = 38)
                Spacer(Modifier.width(8.dp))
            }
            ModelChip()
            Spacer(Modifier.weight(1f))
            AnimatedContent(
                targetState = when {
                    Session.busy -> 0
                    canSend -> 1
                    onSpeak != null -> 2
                    else -> 3
                },
                transitionSpec = {
                    (fadeIn(tween(180)) + scaleIn(tween(240, easing = Natural), initialScale = 0.8f)) togetherWith
                        (fadeOut(tween(120)) + scaleOut(tween(120), targetScale = 0.8f))
                },
                label = "action"
            ) { s ->
                when (s) {
                    0 -> Box(
                        Modifier.size(40.dp).clip(CircleShape).background(HC.Accent).clickable { Session.stop() },
                        contentAlignment = Alignment.Center
                    ) { Icon(Icons.Rounded.Stop, null, tint = Color.White, modifier = Modifier.size(20.dp)) }
                    1 -> Box(
                        Modifier.size(40.dp).clip(CircleShape).background(HC.Text).clickable { Session.send(Session.draft) },
                        contentAlignment = Alignment.Center
                    ) { Icon(Icons.Rounded.ArrowUpward, null, tint = HC.Bg, modifier = Modifier.size(22.dp)) }
                    2 -> Row(
                        Modifier.height(40.dp).clip(RoundedCornerShape(20.dp)).background(HC.Text)
                            .clickable { onSpeak?.invoke() }.padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.GraphicEq, null, tint = HC.Bg, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Bicara", color = HC.Bg, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    }
                    else -> Spacer(Modifier.size(40.dp))
                }
            }
        }
    }
}

@Composable
private fun ModelChip() {
    var open by remember { mutableStateOf(false) }
    Box {
        Row(
            Modifier.height(38.dp).clip(RoundedCornerShape(19.dp)).background(HC.Surface2)
                .clickable { open = true }.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.Bolt, null, tint = HC.Accent, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text((Session.model ?: "Auto").take(16), color = HC.Text, fontSize = 14.sp, maxLines = 1)
            Icon(Icons.Rounded.ExpandMore, null, tint = HC.Muted, modifier = Modifier.size(18.dp))
        }
        DropdownMenu(open, { open = false }, modifier = Modifier.background(HC.Surface2)) {
            DropdownMenuItem(
                text = { Text("Auto (model gratis)", color = HC.Text) },
                onClick = { Session.model = null; open = false }
            )
            Session.models.forEach { id ->
                DropdownMenuItem(text = { Text(id, color = HC.Text, fontSize = 14.sp) }, onClick = { Session.model = id; open = false })
            }
        }
    }
}
