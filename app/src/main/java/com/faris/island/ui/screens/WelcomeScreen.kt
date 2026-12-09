package com.faris.island.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.faris.island.core.Lang
import com.faris.island.ui.AppLinks
import com.faris.island.ui.theme.Tile
import com.faris.island.ui.theme.Ui

/**
 * Layar sekali setelah instalasi. Tombol "Lanjut" baru aktif setelah kedua tautan
 * (saluran WhatsApp dan Instagram) berhasil dibuka. Status dibuka disimpan saat rotasi layar.
 */
@Composable
fun WelcomeScreen(onContinue: () -> Unit) {
    val context = LocalContext.current
    var channelOpened by rememberSaveable { mutableStateOf(false) }
    var instagramOpened by rememberSaveable { mutableStateOf(false) }
    val doneCount = (if (channelOpened) 1 else 0) + (if (instagramOpened) 1 else 0)
    val canContinue = doneCount == 2
    val progress by animateFloatAsState(doneCount / 2f, tween(420), label = "welcomeProgress")

    Column(
        Modifier
            .fillMaxSize()
            .background(Ui.Bg)
            .drawBehind {
                // Cahaya lembut dari atas: satu gradasi statis, tanpa animasi, hemat GPU.
                drawRect(
                    Brush.radialGradient(
                        colors = listOf(Ui.Primary.copy(alpha = 0.20f), Color.Transparent),
                        center = Offset(size.width * 0.5f, 0f),
                        radius = size.width * 0.95f,
                    ),
                )
            }
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        WelcomeHero()
        Spacer(Modifier.height(28.dp))
        Text(
            Lang.tr("Selamat datang", "Welcome"),
            color = Ui.Primary,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            Lang.tr("Aether Island", "Aether Island"),
            color = Ui.Text,
            fontSize = 30.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            Lang.tr(
                "Dua langkah singkat sebelum mulai. Ketuk kedua tautan di bawah untuk bergabung dan follow.",
                "Two quick steps before you start. Tap both links below to join and follow.",
            ),
            color = Ui.Sub,
            fontSize = 14.sp,
            lineHeight = 21.sp,
            textAlign = TextAlign.Center,
        )

        Spacer(Modifier.height(26.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(CircleShape)
                .background(Ui.IconBg),
        ) {
            Box(
                Modifier
                    .fillMaxWidth(progress)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(Brush.horizontalGradient(listOf(Tile.WhatsApp, Ui.Primary))),
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            Lang.tr("$doneCount dari 2 langkah selesai", "$doneCount of 2 steps done"),
            color = Ui.Sub,
            fontSize = 12.sp,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.End,
        )

        Spacer(Modifier.height(16.dp))
        WelcomeLinkCard(
            icon = Icons.Rounded.Chat,
            iconColor = Tile.WhatsApp,
            title = Lang.tr("Gabung saluran WhatsApp", "Join the WhatsApp channel"),
            subtitle = Lang.tr("Info update dan rilis baru", "Updates and new releases"),
            done = channelOpened,
            onClick = {
                channelOpened = AppLinks.openInApp(
                    context,
                    AppLinks.WHATSAPP_PACKAGE,
                    appUrl = null,
                    webUrl = AppLinks.WHATSAPP_CHANNEL,
                ) || channelOpened
            },
        )
        Spacer(Modifier.height(12.dp))
        WelcomeLinkCard(
            icon = Icons.Rounded.CameraAlt,
            iconColor = Tile.Pink,
            title = Lang.tr("Follow di Instagram", "Follow on Instagram"),
            subtitle = "@audahfaris23",
            done = instagramOpened,
            onClick = {
                instagramOpened = AppLinks.openInApp(
                    context,
                    AppLinks.INSTAGRAM_PACKAGE,
                    AppLinks.INSTAGRAM_APP,
                    AppLinks.INSTAGRAM,
                ) || instagramOpened
            },
        )

        Spacer(Modifier.height(28.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(54.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(
                    if (canContinue) Brush.horizontalGradient(listOf(Ui.Primary, Color(0xFFB4BDFF)))
                    else Brush.horizontalGradient(listOf(Ui.Card, Ui.Card)),
                )
                .border(
                    1.dp,
                    if (canContinue) Color.Transparent else Ui.IconBg,
                    RoundedCornerShape(18.dp),
                )
                .clickable(enabled = canContinue, onClick = onContinue),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                Lang.tr("Lanjut", "Continue"),
                color = if (canContinue) Ui.OnPrimary else Ui.Sub,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            if (canContinue) Lang.tr("Terima kasih sudah bergabung!", "Thanks for joining!")
            else Lang.tr("Buka kedua tautan untuk melanjutkan", "Open both links to continue"),
            color = Ui.Sub,
            fontSize = 12.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** Ikon kapsul Aether Island: pil hitam dengan titik aksen, di atas kotak kaca bergradasi. */
@Composable
private fun WelcomeHero() {
    Box(
        Modifier
            .size(88.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(Brush.linearGradient(listOf(Ui.Primary, Color(0xFF4B5BD6))))
            .border(
                1.dp,
                Brush.linearGradient(listOf(Color(0x80FFFFFF), Color(0x10FFFFFF))),
                RoundedCornerShape(28.dp),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(width = 56.dp, height = 22.dp)) {
            val radius = size.height / 2f
            drawRoundRect(color = Color.Black, cornerRadius = CornerRadius(radius, radius))
            drawCircle(
                color = Ui.Primary,
                radius = size.height * 0.20f,
                center = Offset(size.width * 0.76f, size.height / 2f),
            )
        }
    }
}

@Composable
private fun WelcomeLinkCard(
    icon: ImageVector,
    iconColor: Color,
    title: String,
    subtitle: String,
    done: Boolean,
    onClick: () -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.975f else 1f, tween(120), label = "cardPress")
    val shape = RoundedCornerShape(20.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(Ui.Card)
            .border(1.dp, if (done) iconColor.copy(alpha = 0.5f) else Ui.IconBg, shape)
            .clickable(interactionSource = source, indication = null, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(iconColor.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = iconColor, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = Ui.Text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, color = Ui.Sub, fontSize = 12.sp)
        }
        Spacer(Modifier.width(10.dp))
        Box(
            Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(if (done) iconColor else Color.Transparent)
                .border(1.dp, if (done) iconColor else Ui.Outline, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (done) Icons.Rounded.Check else Icons.Rounded.ArrowForward,
                contentDescription = if (done) Lang.tr("Sudah dibuka", "Opened") else null,
                tint = if (done) Ui.Bg else Ui.Sub,
                modifier = Modifier.size(15.dp),
            )
        }
    }
}
