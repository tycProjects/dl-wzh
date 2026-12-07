package com.hyouken.ai.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.hyouken.ai.data.Session
import java.io.File

private data class Tpl(val label: String, val prompt: String)

private val styles = listOf(
    Tpl("Cat air", "lukisan cat air lembut, tekstur kertas terlihat, "),
    Tpl("Linocut", "cetak linocut dua warna, garis tegas, "),
    Tpl("Poster retro", "poster retro tahun 70-an, warna datar hangat, "),
    Tpl("Isometrik", "ilustrasi isometrik bersih, warna datar, "),
    Tpl("Foto analog", "foto film analog, butiran halus, cahaya alami, "),
)

private val templates = listOf(
    Tpl("Foto produk", "foto produk botol minum di atas meja beton, cahaya jendela lembut, latar krem"),
    Tpl("Reimagine", "potret orang tersenyum di jalan kota dalam gaya ilustrasi cat air"),
    Tpl("Poster", "poster festival musik, tipografi besar, warna terakota dan krem"),
    Tpl("Stiker", "set stiker kucing lucu, garis tebal, latar putih"),
    Tpl("Mockup", "mockup topi dan tote bag di atas meja kayu, cahaya pagi"),
    Tpl("Logo", "logo sederhana kedai kopi, bentuk geometris, satu warna"),
)

@Composable
fun ImagineScreen() {
    val ctx = LocalContext.current
    var prompt by remember { mutableStateOf("") }
    Box(Modifier.fillMaxSize()) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 130.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column2(title = "Gaya cepat") {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        itemsIndexed(styles) { i, s ->
                            MotifTile(
                                i, label = s.label,
                                modifier = Modifier.size(96.dp).clickable { prompt = s.prompt + prompt }
                            )
                        }
                    }
                }
            }
            if (Session.generating > 0) {
                item { PulseTile() }
            }
            items(Session.images) { path ->
                AsyncImage(
                    model = File(path), contentDescription = null, contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().aspectRatio(0.8f).clip(RoundedCornerShape(20.dp))
                        .clickable { shareFile(ctx, path, "image/png") }
                )
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    "Template unggulan", color = HC.Text, fontSize = 15.sp, fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(start = 4.dp, top = 10.dp)
                )
            }
            items(templates.size) { i ->
                MotifTile(
                    i + 2, label = templates[i].label,
                    modifier = Modifier.fillMaxWidth().aspectRatio(0.85f).clickable { prompt = templates[i].prompt }
                )
            }
        }

        // bilah prompt melayang di bawah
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
                cursorBrush = SolidColor(HC.Accent), maxLines = 3,
                modifier = Modifier.weight(1f),
                decorationBox = { inner ->
                    Box { if (prompt.isEmpty()) Text("Ketik untuk Imagine", color = HC.Muted, fontSize = 16.sp); inner() }
                }
            )
            Spacer(Modifier.width(8.dp))
            Box(
                Modifier.size(42.dp).clip(CircleShape).background(HC.Accent)
                    .clickable { Session.generateImage(prompt); prompt = "" },
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Rounded.AutoAwesome, null, tint = HC.Cream, modifier = Modifier.size(20.dp)) }
        }
    }
}

@Composable
private fun Column2(title: String, content: @Composable () -> Unit) {
    androidx.compose.foundation.layout.Column {
        Text(title, color = HC.Text, fontSize = 15.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(start = 4.dp, bottom = 10.dp))
        content()
    }
}

@Composable
private fun PulseTile() {
    val a by rememberInfiniteTransition(label = "pulse").animateFloat(
        0.35f, 1f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "a"
    )
    Box(
        Modifier.fillMaxWidth().aspectRatio(0.8f).clip(RoundedCornerShape(20.dp)).background(HC.Surface2).alpha(a),
        contentAlignment = Alignment.Center
    ) { Text("Menggambar...", color = HC.Muted, fontSize = 13.sp) }
}
