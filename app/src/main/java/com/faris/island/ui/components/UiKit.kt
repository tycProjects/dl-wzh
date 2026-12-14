package com.faris.island.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.faris.island.ui.theme.Tile
import com.faris.island.ui.theme.Ui

enum class RowPos { Single, First, Middle, Last }


@Composable
fun GroupCard(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Ui.Card)
            // flat blocks, without any extra overdraw cost per row.
            .border(1.dp, Ui.IconBg.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
    ) { content() }
}

/**
 * Ubin ikon pengaturan: gradasi halus dari warna aksen, rim kaca tipis di tepi atas, glyph putih.
 * Satu lapis gambar per ubin (tanpa blur atau bayangan), jadi ringan saat daftar di-scroll.
 */
@Composable
fun SettingsIconTile(icon: ImageVector, accent: Color, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier
            .size(34.dp)
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(lerp(accent, Color.White, 0.22f), accent, lerp(accent, Color.Black, 0.18f))
                )
            )
            .border(
                0.6.dp,
                Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.45f), Color.White.copy(alpha = 0.04f))),
                shape
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(19.dp))
    }
}

/** Permintaan dari pencarian pengaturan: judul (teks ID) yang harus di-scroll lalu dikedipkan sekali. */
data class SettingsFocusRequest(val title: String, val id: Int)

object SettingsFocus {
    var request by mutableStateOf<SettingsFocusRequest?>(null)
        private set
    private var nextId = 0

    fun ask(title: String) {
        nextId++
        request = SettingsFocusRequest(title, nextId)
    }

    fun done(id: Int) {
        if (request?.id == id) request = null
    }
}

/**
 * Menandai baris pengaturan sebagai target pencarian. Bila judulnya sama dengan permintaan, baris
 * di-scroll ke layar lalu berkedip sekali (kilau putih tipis). Tidak ada loop atau timer tetap.
 * [displayTitle] adalah judul yang sudah diterjemahkan, persis seperti yang ditampilkan.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Modifier.settingFocus(displayTitle: String): Modifier {
    val focus = SettingsFocus.request?.takeIf { com.faris.island.core.Lang.t(it.title) == displayTitle }
    val requester = remember { BringIntoViewRequester() }
    val flash = remember { Animatable(0f) }
    LaunchedEffect(focus?.id) {
        val f = focus ?: return@LaunchedEffect
        withFrameNanos { }
        requester.bringIntoView()
        flash.animateTo(1f, tween(220))
        flash.animateTo(0f, tween(900))
        SettingsFocus.done(f.id)
    }
    return this
        .bringIntoViewRequester(requester)
        .drawBehind {
            val a = flash.value
            if (a > 0f) {
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.10f * a),
                    cornerRadius = CornerRadius(12.dp.toPx()),
                )
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.55f * a),
                    cornerRadius = CornerRadius(12.dp.toPx()),
                    style = Stroke(width = 1.5.dp.toPx()),
                )
            }
        }
}

/**
 * Section yang menyembunyikan barisnya saat tertutup (SliderGroup atau header yang bisa dilipat),
 * dipetakan ke judul-judul pencarian yang ada di dalamnya. Dipakai agar hasil pencarian bisa membuka
 * section itu dulu sebelum men-scroll dan menyorot barisnya. Hanya judul yang ada di indeks pencarian.
 */
val SettingsSectionMembers: Map<String, Set<String>> = mapOf(
    "Gerak lentur" to setOf("Ekspansi lentur", "Refraksi tepi (edge lens)"),
    "Kecepatan & kekuatan gerak" to setOf("Kecepatan animasi island"),
    "Kecerahan & lama sapuan" to setOf("Kecerahan kilau sapuan", "Lama sapuan"),
    "Opasitas artwork" to setOf("Opasitas artwork"),
    "Panjang panel AI" to setOf("Panjang panel AI"),
    "Parameter jawaban AI" to setOf("Batas panjang jawaban", "Temperature (kreativitas)"),
    "Permukaan gaya baru" to setOf("Blur latar belakang", "Garis tepi kartu", "Kedalaman tepi", "Kepekatan permukaan", "Opasitas garis tepi"),
    "Posisi & ukuran capsule potret" to setOf("Geser capsule atas/bawah (potret, offset Y)", "Geser capsule kiri/kanan (potret, offset X)", "Lebar capsule potret", "Tinggi capsule potret"),
    "Ukuran & durasi banner" to setOf("Durasi banner", "Ketebalan teks banner", "Lebar banner compact", "Lebar banner standar", "Tinggi banner compact", "Tinggi banner standar", "Ukuran teks banner"),
    "Ukuran & ketebalan lirik" to setOf("Ketebalan font lirik", "Ukuran font lirik"),
    "Ukuran kapsul & skala game" to setOf("Lebar dasar kapsul game", "Skala UI mode game", "Tinggi kapsul game"),
    "Ukuran panel expand" to setOf("Jarak panel expand dari capsule (potret)", "Kelengkungan sudut panel expand", "Lebar panel expand (potret)", "Tinggi minimum panel expand (potret)"),
)

/**
 * Membuka section ([onOpen]) bila permintaan pencarian aktif menunjuk judul yang ada di dalamnya.
 * [section] boleh berupa teks ID atau teks yang sudah diterjemahkan.
 */
@Composable
fun SectionAutoOpen(section: String, onOpen: () -> Unit) {
    val req = SettingsFocus.request
    LaunchedEffect(req?.id) {
        val r = req ?: return@LaunchedEffect
        val members = SettingsSectionMembers.entries
            .firstOrNull { (k, _) -> k == section || com.faris.island.core.Lang.t(k) == section }
            ?.value ?: return@LaunchedEffect
        if (r.title in members) onOpen()
    }
}

@Composable
fun SettingsRow(
    pos: RowPos = RowPos.Single,
    icon: ImageVector,
    iconColor: Color = Tile.Blue,
    title: String,
    subtitle: String? = null,
    onClick: (() -> Unit)? = null,
    trailing: @Composable (() -> Unit)? = null
) {
    val shape = when (pos) {
        RowPos.Single -> RoundedCornerShape(12.dp)
        RowPos.First -> RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)
        RowPos.Last -> RoundedCornerShape(bottomStart = 12.dp, bottomEnd = 12.dp)
        RowPos.Middle -> RoundedCornerShape(0.dp)
    }
    // Rows after the first in a card get a hairline on top, starting after the icon column,
    // so each row has a visible boundary instead of blending into its neighbour.
    val hairline = Ui.IconBg.copy(alpha = 0.55f)
    Row(
        Modifier
            .fillMaxWidth()
            .settingFocus(title)
            .clip(shape)
            .drawBehind {
                if (pos == RowPos.Middle || pos == RowPos.Last) {
                    drawLine(hairline, Offset(56.dp.toPx(), 0f), Offset(size.width, 0f), strokeWidth = 1.dp.toPx())
                }
            }
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .heightIn(min = 48.dp)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SettingsIconTile(icon = icon, accent = iconColor)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = Ui.Text, fontSize = 16.sp)
            if (subtitle != null) {
                Text(subtitle, color = Ui.Sub, fontSize = 12.sp, lineHeight = 16.sp)
            }
        }
        if (trailing != null) trailing()
        else if (onClick != null) {
            Icon(
                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                null,
                tint = Ui.Sub,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

/**
 * island's motion language, replacing the default Material switch inside [SwitchRow].
 * Draw-phase glow + two small state animations: no loops and no recomposition while resting.
 * The switch exposes a real Switch accessibility role; SwitchRow also makes the full row tappable.
 */
@Composable
fun IslandSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    label: String,
    modifier: Modifier = Modifier
) {
    val trackColor by animateColorAsState(
        targetValue = if (checked) Tile.Green else Ui.IconBg,
        animationSpec = tween(220),
        label = "island-switch-track"
    )
    val thumbShift by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 420f),
        label = "island-switch-thumb"
    )
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .width(50.dp)
            .height(30.dp)
            .clip(RoundedCornerShape(15.dp))
            .background(trackColor)
            .semantics {
                contentDescription = label
                stateDescription = if (checked) com.faris.island.core.Lang.t("Aktif") else com.faris.island.core.Lang.t("Nonaktif")
            }
            .toggleable(
                value = checked,
                role = Role.Switch,
                interactionSource = interaction,
                indication = null,
                onValueChange = onCheckedChange
            ),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            Modifier
                .padding(start = 3.dp)
                .offset(x = 20.dp * thumbShift)
                .size(24.dp)
                .drawBehind {
                    // Soft green glow pooled around the thumb while ON: drawn behind the thumb,
                    // no extra layer, nothing recomposes while the switch rests.
                    if (checked) {
                        drawCircle(Tile.Green.copy(alpha = 0.28f), radius = size.width / 2f + 5.dp.toPx())
                        drawCircle(Tile.Green.copy(alpha = 0.14f), radius = size.width / 2f + 9.dp.toPx())
                    }
                }
                .clip(CircleShape)
                .background(Color.White)
        ) {
            // ON dot: a tiny accent core so the thumb reads as "powered", not just moved.
            androidx.compose.animation.AnimatedVisibility(
                visible = checked,
                enter = androidx.compose.animation.fadeIn(tween(160)),
                exit = androidx.compose.animation.fadeOut(tween(120))
            ) {
                Box(
                    Modifier
                        .padding(7.dp)
                        .clip(CircleShape)
                        .background(Tile.Green)
                )
            }
        }
    }
}

@Composable
fun SwitchRow(
    pos: RowPos = RowPos.Single,
    icon: ImageVector,
    iconColor: Color,
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    SettingsRow(
        pos = pos,
        icon = icon,
        iconColor = iconColor,
        title = title,
        subtitle = subtitle,
        // The full row is a generous touch target; the switch remains independently
        // accessible as a semantic Switch control.
        onClick = { onCheckedChange(!checked) },
        trailing = { IslandSwitch(checked = checked, onCheckedChange = onCheckedChange, label = title) }
    )
}

@Composable
fun StatusPill(ok: Boolean, text: String) {
    val bg by animateColorAsState(
        if (ok) Tile.Green.copy(0.18f) else Tile.Orange.copy(0.18f),
        tween(220), label = "statusPillBg"
    )
    val ink by animateColorAsState(
        if (ok) Tile.Green else Tile.Orange,
        tween(220), label = "statusPillInk"
    )
    Box(
        Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(bg)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text,
            color = ink,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
        )
    }
}
