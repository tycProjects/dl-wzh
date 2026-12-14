package com.faris.island.island

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.faris.island.core.Controls
import com.faris.island.core.GlassConfig
import com.faris.island.core.IslandActivity

internal val CallBannerGreen = Color(0xFF34C759)
internal val CallBannerRed = Color(0xFFFF3B30)

/**
 * Incoming / active call shown as a banner, styled like the WhatsApp banner: liquid glass with the
 * contact photo as a faint backdrop, and the same compact/standard size and text settings.
 * Buttons respond to presses (scale) and fire the notification's own PendingIntents.
 */
@Composable
fun CallBanner(
    call: IslandActivity.Call,
    glassConfig: GlassConfig,
    showAlbumBackground: Boolean,
    compactMode: Boolean,
    compactWidthDp: Int,
    compactHeightDp: Int,
    standardWidthDp: Int,
    standardHeightDp: Int,
    bannerFontSize: Int,
    bannerFontWeight: Int,
    backgroundOpacity: Float,
    edgeLensStrength: Float,
    lowPowerMode: Boolean,
    onOpen: () -> Unit,
    themeMode: String = "ADAPTIVE",
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val shape = RoundedCornerShape(if (compactMode) 20.dp else 24.dp)
    val accent = CallBannerGreen
    val lowEndStatic = com.faris.island.core.DeviceProfile.lowEndRender
    // Stage 68: the call banner enters with the same soft cascade as the WhatsApp banner (it used
    // to appear with no motion at all), carries a breathing green aura while ringing, and the
    // answer button glows in phase. All draw-phase; frozen to a calm static glow under reduced
    // motion and skipped on the static-glass renderer.
    val enter = remember(call.id) { Animatable(if (lowPowerMode) 1f else 0f) }
    LaunchedEffect(call.id, lowPowerMode) {
        if (enter.value < 1f) {
            enter.animateTo(1f, speedSpring(dampingRatio = 1f, stiffness = if (lowPowerMode) 520f else 360f))
        }
    }
    // keeps a static halo instead of pulsing.
    val auraCornerPx = (if (compactMode) 20f else 24f) * androidx.compose.ui.platform.LocalDensity.current.density
    // Low-End never routes the avatar through rememberArtBackdrop; FluidGlassBackdrop/glassBody/
    // glassBody already no-ops under lowEndRender internally, but calling it at all still
    // means extra composable/Modifier indirection for a background that ends up flat either way.
    val art = rememberArtBackdrop(if (lowEndStatic) null else call.avatar, enabled = showAlbumBackground)
    val width: Dp = (if (compactMode) compactWidthDp else standardWidthDp).dp
    val minHeight: Dp = (if (compactMode) compactHeightDp else standardHeightDp).dp
    val ink = Color.White
    val buttonSize: Dp = if (compactMode) 34.dp else 42.dp
    val status = if (call.isIncoming) call.subtitle.ifBlank { "Panggilan masuk" } else "Panggilan berlangsung"

    Box(
        modifier = modifier
            .width(width)
            // Constant aura behind the glass: green while ringing, calm neutral during a call.
            .then(
                if (!lowEndStatic) Modifier.staticAura(
                    color = if (call.isIncoming) accent else accent.copy(alpha = 0.4f),
                    maxAlpha = if (call.isIncoming) 0.34f else 0.18f,
                    spreadDp = 5f,
                    cornerRadiusPx = auraCornerPx
                ) else Modifier
            )
            .clip(shape)
            .clickable(onClick = onOpen)
    ) {
        // Latar datar TANPA shader di semua mode render: dasar sedikit berwarna (aksen) + artwork lembut.
        val op = backgroundOpacity.coerceIn(0f, 1f)
        Box(
            Modifier.matchParentSize().clip(shape)
                .background(androidx.compose.ui.graphics.lerp(Color(0xFF101114), accent, 0.38f).copy(alpha = (0.34f + 0.20f * op).coerceIn(0.34f, 0.54f)))
        )
        val soft = if (showAlbumBackground) (art?.bitmap ?: call.avatar) else null
        if (soft != null) {
            Image(
                painter = rememberSafeBitmapPainter(soft),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize().clip(shape).graphicsLayer { alpha = (0.40f * op).coerceIn(0f, 0.40f) }
            )
        }
        // Static glass finish shared by Normal and Low-End: cached Compose gradients and
        // a thin bevel only; deliberately no blur, RuntimeShader, or generated bitmap.
        Box(
            Modifier.matchParentSize()
                .glassBody(
                    GlassProfile.BANNER,
                    glassConfig,
                    accent,
                    shape,
                    edgeLens = 0f,
                    whiteProfile = false
                )
        )
        Box(Modifier.matchParentSize().border(1.dp, Color.White.copy(alpha = 0.16f), shape))
        Row(
            Modifier
                .fillMaxWidth()
                .staggerIn(enter, 0, distanceDp = 8f)
                .heightIn(min = minHeight)
                .padding(horizontal = if (compactMode) 12.dp else 16.dp, vertical = if (compactMode) 8.dp else 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val avatar = call.avatar
            if (avatar != null) {
                Image(
                    painter = rememberSafeBitmapPainter(avatar),
                    contentDescription = null,
                    modifier = Modifier
                        .size(if (compactMode) 30.dp else 40.dp)
                        .clip(CircleShape),
                    contentScale = ContentScale.Crop
                )
            } else {
                Box(
                    Modifier.size(if (compactMode) 30.dp else 40.dp)
                        .clip(CircleShape).background(accent.copy(alpha = 0.25f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.Call, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                }
            }
            Spacer(Modifier.width(if (compactMode) 8.dp else 10.dp))
            Column(Modifier.weight(1f)) {
                OutlinedText(
                    text = if (call.isConnected) com.faris.island.core.Lang.t("Sedang tersambung") else call.callerName,
                    color = ink,
                    contrastAssist = true,
                    fontSize = bannerFontSize.coerceIn(8, 20).sp,
                    fontWeight = FontWeight(bannerFontWeight.coerceIn(300, 900)),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                OutlinedText(
                    text = status,
                    color = ink.copy(alpha = 0.72f),
                    contrastAssist = true,
                    fontSize = (bannerFontSize - if (compactMode) 3 else 1).coerceIn(8, 18).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (call.isIncoming) {
                    CallBannerButton(CallBannerGreen, Icons.Filled.Call, buttonSize, haloGlow = !lowPowerMode && !lowEndStatic) {
                        Controls.answerCall(context, call)
                    }
                }
                CallBannerButton(CallBannerRed, Icons.Filled.CallEnd, buttonSize) {
                    Controls.endCall(context, call)
                }
            }
        }
    }
}

@Composable
private fun CallBannerButton(
    color: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    size: Dp,
    haloGlow: Boolean = false,
    onClick: () -> Unit
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.84f else 1f,
        animationSpec = speedSpring(dampingRatio = 1f, stiffness = 900f),
        label = "callBtn"
    )
    // Area sentuh minimum 48 dp dengan visual [size]. Jarak antartombol 8 dp, jadi area dua tombol
    // tidak bertabrakan. Halo digambar hanya sampai 1,12x radius visual, jadi tetap di dalam area sentuhnya.
    Box(
        Modifier
            // Area sentuh minimum 48 dp (standar Android) tanpa mengubah ukuran visual di dalamnya.
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .clickable(interactionSource = source, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .size(size)
                .scale(scale)
                .then(
                    if (haloGlow) Modifier.drawBehind {
                        drawCircle(color.copy(alpha = 0.20f), radius = size.toPx() / 2f * 1.12f)
                    } else Modifier
                )
                .clip(CircleShape)
                .background(color),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(size * 0.5f))
        }
    }
}
