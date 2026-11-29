package com.faris.island.island

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import kotlinx.coroutines.delay
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.ArrowDropUp
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Reply
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.zIndex
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.faris.island.core.Controls
import com.faris.island.core.GlassConfig
import com.faris.island.core.IslandActivity
import com.faris.island.core.IslandBus
import com.faris.island.service.IslandAccessibilityService
import kotlinx.coroutines.launch

/**
 * WhatsApp banner. Only notifications carrying a RemoteInput reply action show the reply control;
 * channel/status notifications remain open-only. Tapping the card opens the originating chat.
 */
@Composable
fun WhatsAppBanner(
    activity: IslandActivity.WhatsApp,
    glassConfig: GlassConfig,
    showAlbumBackground: Boolean = true,
    /** False when a parent (the expanded stack) already draws the glass and artwork. */
    drawSurface: Boolean = true,
    compactMode: Boolean = false,
    compactWidthDp: Int = 420,
    compactHeightDp: Int = 58,
    lowPowerMode: Boolean = false,
    standardWidthDp: Int = 360,
    standardHeightDp: Int = 88,
    bannerFontSize: Int = 14,
    bannerFontWeight: Int = 600,
    backgroundOpacity: Float = 1.0f,
    edgeLensStrength: Float = 0.85f,
    themeMode: String = "ADAPTIVE",
    modifier: Modifier = Modifier,
    onTap: () -> Unit,
    onDismiss: () -> Unit,
    onSwipeUp: () -> Unit = {},
    /** Per-card delay used to make a notification stack unfold in a flowing sequence. */
    entryDelayMs: Long = 0L,
    /** How far (dp) the card travels up while it is tucked into the capsule. */
    collapseTravelDp: Float = 30f,
    /** Non-interactive fading copy (timeout exit). Skips entrance pops and all gestures. */
    isGhost: Boolean = false,
    /** Manual replay disables expiry; horizontal swipe now DELETES the notification too (STAGE 163). */
    replayMode: Boolean = false
) {
    val shape = RoundedCornerShape(if (compactMode) 20.dp else 24.dp)
    val accent = androidx.compose.runtime.remember(activity.packageName) { accentForPackage(activity.packageName) }
    // If a WhatsApp contact avatar is unavailable, use the WhatsApp app icon as
    // the banner artwork fallback. The card surface remains fully opaque.
    val artContext = androidx.compose.ui.platform.LocalContext.current
    val lowEndStatic = com.faris.island.core.DeviceProfile.staticGlass
    // Match the expanded panel's reduced-motion glass tuning as well as its material pipeline.
    val effectiveGlassConfig = if (lowPowerMode) glassConfig.copy(ambientReflection = 0.28f) else glassConfig
    val isWhatsAppApp = activity.packageName == "com.whatsapp" || activity.packageName == "com.whatsapp.w4b"
    val contactAvatar = activity.avatar?.takeUnless { it.isRecycled }
    val whatsappAvatarMissing = isWhatsAppApp && contactAvatar == null
    // The icon is a PackageManager IPC on a cache miss, so it loads on Dispatchers.IO. A cache hit still
    // draws in the first frame (initialValue), and the banner waits for it before baking (see artExpected).
    val waIconAppCtx = artContext.applicationContext
    val waIconState = androidx.compose.runtime.produceState<android.graphics.Bitmap?>(
        cachedAppIcon(activity.packageName, 128),
        artContext, lowEndStatic, activity.packageName
    ) {
        value = cachedAppIcon(activity.packageName, 128)
            ?: kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                appIconBitmap(waIconAppCtx, activity.packageName, 128)
            }
    }
    val waIconBitmap = waIconState.value
    // Label follows the posting app (TikTok, Telegram, ...), not a hardcoded WhatsApp string.
    val appCtx = LocalContext.current
    val appName = remember(activity.packageName) { appLabelFor(appCtx, activity.packageName) }
    val backdropBitmap = contactAvatar ?: waIconBitmap
    // Premium mode uses the bounded art cache; Low-End draws the same bounded bitmap directly.
    val art = rememberArtBackdrop(
        if (lowEndStatic) null else backdropBitmap,
        enabled = (showAlbumBackground || whatsappAvatarMissing) && backdropBitmap != null
    ).value
    // ADAPTIVE memakai teks putih (sama seperti WHITE).
    val useLightInk = if (whatsappAvatarMissing) true else when (themeMode) {
        "WHITE" -> true
        "BLACK" -> false
        "OUTLINE" -> false
        else -> true
    }
    val useOutlineInk = themeMode == "OUTLINE" && !whatsappAvatarMissing
    // Missing WhatsApp avatar always uses white text, independent of the selected palette.
    val ink = if (whatsappAvatarMissing || useOutlineInk || useLightInk) Color.White else Color.Black
    val inkSoft = ink.copy(alpha = 0.85f)
    val replyTint = ink
    val enter = remember(activity.id) { Animatable(if (isGhost) 1f else 0f) }
    LaunchedEffect(activity.id, entryDelayMs) {
        if (entryDelayMs > 0L) delay(entryDelayMs.coerceAtMost(900L))
        // Durasi masuk dari referensi Dynamic Island (370 ms pada 35 %); fade selesai di awal (~120–155 ms).
        if (enter.value < 1f) enter.animateTo(1f, tween(if (lowPowerMode) 300 else DiMotion.durationMs(), easing = ExpoOut))
    }
    val badgePop = remember(activity.id) { Animatable(1f) }
    LaunchedEffect(activity.messageCount) {
        if (!lowPowerMode && activity.messageCount > 1) {
            badgePop.snapTo(0.5f)
            badgePop.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = Spring.StiffnessMedium))
        }
    }
    val openSource = remember { MutableInteractionSource() }
    val replySource = remember { MutableInteractionSource() }
    val context = LocalContext.current
    var replyText by remember(activity.id) { mutableStateOf("") }
    var showReply by remember(activity.id) { mutableStateOf(false) }
    val replyCloseRequest by IslandBus.replyCloseRequests.collectAsState()
    var lastHandledReplyClose by remember(activity.id) { mutableLongStateOf(0L) }
    LaunchedEffect(replyCloseRequest) {
        if (replyCloseRequest > lastHandledReplyClose) {
            lastHandledReplyClose = replyCloseRequest
            if (showReply) showReply = false
        }
    }
    var showFullMessage by remember(activity.id) { mutableStateOf(false) }
    // The fading exit-copy is deliberately non-interactive. It must never mutate the
    // process-wide reading flag: a ghost can overlap a newly arrived live banner during
    // AnimatedContent/exit choreography and otherwise clear that banner's reading state.
    LaunchedEffect(showFullMessage, isGhost) {
        if (!isGhost) IslandBus.bannerReading = showFullMessage
    }
    DisposableEffect(activity.id, isGhost) {
        onDispose { if (!isGhost) IslandBus.bannerReading = false }
    }
    var messageCanExpand by remember(activity.id) { mutableStateOf(false) }
    var swipeOffset by remember(activity.id) { mutableFloatStateOf(0f) }
    // STAGE172: the overlay window is narrower than the screen (landscape). Keep a swiped card inside it.
    val hostView = LocalView.current
    val gestureScope = rememberCoroutineScope()
    val systemDismissAlpha = remember(activity.id) { Animatable(1f) }
    LaunchedEffect(activity.isSystemRemoving, showReply) {
        // Keep the reply surface alive while the user is composing, even if Android
        // reports that the source notification was removed during the interaction.
        if (activity.isSystemRemoving && !showReply) {
            systemDismissAlpha.animateTo(0f, tween(190, easing = androidx.compose.animation.core.FastOutSlowInEasing))
            onDismiss()
        }
    }
    val focusRequester = remember(activity.id) { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    // Finger-tracked vertical drag (px, negative = up) and the "tuck into capsule" progress.
    // Both are only read in the graphics layer, so dragging never recomposes the card.
    val dens = LocalDensity.current.density
    var dragY by remember(activity.id) { mutableFloatStateOf(0f) }
    val tuck = remember(activity.id) { Animatable(0f) }
    val cardSource = remember { MutableInteractionSource() }
    // STAGE170 press feedback: the whole card gently squeezes while pressed and springs back on
    // release — same layer-only pattern as the capsule press dip. One-shot spring, no clock, no
    // blur (press only changes the layer transform).
    val cardPressed by cardSource.collectIsPressedAsState()
    val cardPressScale by animateFloatAsState(
        targetValue = if (cardPressed) 0.985f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 900f),
        label = "bannerPressScale"
    )
    // Stage 68 aura, STAGE 72: now a CONSTANT glow (no drift clock at all) — the user asked
    // breathing animations to be replaced with a plain glow. Zero wakeups while the banner rests.
    val auraCornerPx = (if (compactMode) 20f else 24f) * dens
    val dragState = rememberDraggableState { delta ->
        if (tuck.value == 0f) dragY = (dragY + delta).coerceIn(-300f * dens, 72f * dens)
    }

    LaunchedEffect(showReply, isGhost) {
        // Ghost cards are visual-only. In particular, their initial false state and disposal
        // must not close a quick-reply editor belonging to a newer live notification.
        if (!isGhost) {
            IslandBus.replyOpen = showReply
            IslandAccessibilityService.setFocusable(showReply)
            if (showReply) {
                runCatching { focusRequester.requestFocus() }
                keyboard?.show()
            } else {
                keyboard?.hide()
            }
        }
    }
    DisposableEffect(activity.id, isGhost) {
        onDispose {
            if (!isGhost) {
                IslandBus.replyOpen = false
                IslandAccessibilityService.setFocusable(false)
            }
        }
    }

    val width = if (compactMode) {
        compactWidthDp.coerceAtLeast(180).dp
    } else {
        standardWidthDp.coerceAtLeast(240).dp
    }

    Box(
        modifier = modifier.zIndex(-1f)
            .width(width)
            // Transform FIRST, clip second. The old order (clip -> graphicsLayer) clipped the
            // moving content against the card's ORIGINAL bounds, so the card was cut off while
            // sliding and a full copy re-appeared when the offset was reset. Now the whole
            // clipped card travels as one piece.
            .graphicsLayer {
                shadowElevation = 0f
                transformOrigin = TransformOrigin(0.5f, 0f)
                val e = tuck.value
                val w = size.width.coerceAtLeast(1f)
                val h = size.height.coerceAtLeast(1f)
                // Downward drag resists; upward follows the finger 1:1. The finger offset is
                // blended out as the tuck takes over, so there is no jump at release.
                val finger = if (dragY > 0f) dragY * 0.18f else dragY
                translationY = finger * (1f - e) - collapseTravelDp * density * e
                val swipeCap = BannerSwipe.capPx(hostView.width, hostView.resources.displayMetrics.widthPixels, w)
                translationX = BannerSwipe.renderOffset(swipeOffset, swipeCap)
                val fx = (kotlin.math.abs(swipeOffset) / w).coerceIn(0f, 1f)
                val up = (-dragY / (h * 1.4f)).coerceIn(0f, 1f)
                val calm = if (lowPowerMode) 0f else 1f
                // Entrance: the card itself now fades/grows in with the drop (it used to pop in
                // at full opacity and only its contents were staggered).
                val en = androidx.compose.animation.core.FastOutSlowInEasing.transform((enter.value / 0.42f).coerceIn(0f, 1f))
                val enterScale = 1f - (1f - en) * 0.07f * calm
                scaleX = (1f - fx * 0.12f * calm - up * 0.04f * calm) * (1f - (1f - tuckScaleX(e)) * calm) * enterScale * cardPressScale
                scaleY = (1f - fx * 0.06f * calm - up * 0.05f * calm) * (1f - (1f - tuckScaleY(e)) * calm) * enterScale * cardPressScale
                val a = systemDismissAlpha.value * (1f - fx * fx) * (1f - up * 0.12f) * tuckAlpha(e) * en
                alpha = a
                // STAGE383: ModulateAlpha instead of Offscreen while fading. No full-card buffer per frame.
                // Trade-off: overlapping translucent layers (photo, glass, text) can show slightly during the fade.
                compositingStrategy = if (a < 0.999f) CompositingStrategy.ModulateAlpha else CompositingStrategy.Auto
            }
            // Constant aura drawn behind the glass surface; the card itself never clips it
            // (no outer clip on this Box) and the window lane keeps >= 8 dp of margin for it.
            .then(
                if (!lowEndStatic && !isGhost) Modifier.staticAura(
                    color = accent,
                    maxAlpha = 0.30f,
                    spreadDp = 5f,
                    cornerRadiusPx = auraCornerPx,
                    skipWhen = { enter.value < 1f || systemDismissAlpha.value < 0.999f || tuck.value > 0.001f }
                ) else Modifier
            )
            // No outer clip: a clip after graphicsLayer cut the stagger overshoot (jelly) at the
            // card edge. The glass and artwork below clip themselves to the same shape.
            .then(
                if (isGhost) Modifier else Modifier
                    .draggable(
                        state = dragState,
                        orientation = Orientation.Vertical,
                        // Saat membaca pesan penuh atau membalas, gesture vertikal milik isi (scroll),
                        // bukan milik kartu: tidak ada tuck yang tidak disengaja.
                        enabled = !showFullMessage && !showReply,
                        onDragStopped = { velocity ->
                            val commit = dragY < -(34f * dens) || (velocity < -1100f && dragY < -(8f * dens))
                            if (commit) {
                                val fast = velocity < -2200f
                                tuck.animateTo(
                                    1f,
                                    tween(
                                        durationMillis = if (lowPowerMode) 200 else if (fast) 340 else BANNER_TUCK_MS,
                                        easing = BannerTuckEasing
                                    )
                                )
                                dragY = 0f // invisible now (tuck = 1), so no visual jump
                                onSwipeUp()
                                // If nothing took over (state unchanged), bring the card back
                                // rather than leaving an invisible, untouchable banner.
                                delay(600)
                                tuck.animateTo(0f, spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow))
                            } else {
                                Animatable(dragY).animateTo(
                                    0f,
                                    spring(dampingRatio = 0.72f, stiffness = 300f),
                                    initialVelocity = velocity
                                ) { dragY = value }
                            }
                        }
                    )
                    .pointerInput(activity.id) {
                        detectHorizontalDragGestures(
                            onHorizontalDrag = { change, amount ->
                                change.consume()
                                // Finger-tracked, both directions. snapTo avoids per-frame spring lag.
                                // Pointer movement is already delivered on the UI thread.
                                // Do not launch one coroutine per motion event: that backlog
                                // caused visible lag when battery saver and Ultra were active.
                                val limit = size.width * 0.55f
                                swipeOffset = (swipeOffset + amount).coerceIn(-limit, limit)
                            },
                            onDragEnd = {
                                if (kotlin.math.abs(swipeOffset) > size.width * 0.28f) {
                                    gestureScope.launch {
                                        val direction = if (swipeOffset < 0f) -1f else 1f
                                        val anim = Animatable(swipeOffset)
                                        val dismissCap = BannerSwipe.capPx(hostView.width, hostView.resources.displayMetrics.widthPixels, size.width.toFloat())
                                        anim.animateTo(
                                            BannerSwipe.dismissTarget(direction, size.width.toFloat(), dismissCap),
                                            spring(dampingRatio = 1f, stiffness = 320f)
                                        ) { swipeOffset = value }
                                        onDismiss()
                                    }
                                } else {
                                    gestureScope.launch {
                                        val anim = Animatable(swipeOffset)
                                        anim.animateTo(
                                            0f,
                                            spring(dampingRatio = 0.74f, stiffness = 300f)
                                        ) { swipeOffset = value }
                                    }
                                }
                            },
                            onDragCancel = {
                                gestureScope.launch {
                                    val anim = Animatable(swipeOffset)
                                    anim.animateTo(
                                        0f,
                                        spring(dampingRatio = 0.74f, stiffness = 300f)
                                    ) { swipeOffset = value }
                                }
                            }
                        )
                    }
                    // No indication: the default ripple painted a pale rectangle over the whole
                    // card whenever a swipe started, which is the "faint white box" on dismiss.
                    .clickable(interactionSource = cardSource, indication = null) { onTap() }
            )
    ) {
        // Seluruh permukaan (latar artwork + kaca + tepi) digambar langsung tiap frame (tanpa bake).
        // Teks dan tombol tetap digambar di atasnya.
        // STAGE 166: in Normal mode the banner surface is the SAME stack as the expanded media panel,
        // in the same order and with the same parameters: no opaque substrate, no extra dark veil;
        // artwork (photoAlpha 0.72, opacity = backgroundOpacity) + haze veil + lens, then glassBody and
        // glassEdge. The whole stack is baked into one bitmap. Only Low-End keeps its old flat surface.
        val artExpected = (showAlbumBackground || whatsappAvatarMissing) && (backdropBitmap != null || contactAvatar == null)
        if (drawSurface) Box(Modifier.matchParentSize()) {
            if (lowEndStatic) {
                // Low-End: solid AMOLED black. One flat fill, no artwork, veil or glass layers, so
                // CPU, GPU and RAM cost stay minimal on low-end devices.
                Box(Modifier.matchParentSize().clip(shape).background(Color.Black))
            } else {
                Box(Modifier.matchParentSize().clip(shape)) {
                    if (art != null) FluidGlassBackdrop(
                        owner = "banner:${activity.packageName.replace('|', '_')}",
                        art = art,
                        accent = accent,
                        photoAlpha = 0.72f,
                        animate = false,
                        modifier = Modifier.matchParentSize(),
                        opacity = backgroundOpacity,
                        lensStrength = edgeLensStrength,
                        lensCornerDp = (if (compactMode) 20f else 24f),
                        frostStrength = effectiveGlassConfig.frostStrength,
                        waveStrength = 0f,
                        haze = 1f
                    )
                    Box(
                        Modifier.matchParentSize()
                            .glassBody(
                                GlassProfile.EXPANDED,
                                effectiveGlassConfig,
                                accent,
                                shape,
                                edgeLensStrength,
                                themeMode == "WHITE"
                            )
                            .glassEdge(
                                GlassProfile.EXPANDED,
                                if (compactMode) 20f else 24f
                            )
                    )
                }
            }
        }
        Column(
            Modifier
                .fillMaxWidth()
                // STAGE169: height changes (expand "lihat pesan sebelumnya", open thread, reply bar)
                // glide instead of jumping. Layout-phase only while a change is in flight; at rest
                // this costs nothing.
                .animateContentSize(animationSpec = tween(190, easing = androidx.compose.animation.core.FastOutSlowInEasing))
                .then(if (compactMode) Modifier.heightIn(min = compactHeightDp.dp) else Modifier.heightIn(min = standardHeightDp.dp))
                .padding(horizontal = if (compactMode) 12.dp else 18.dp, vertical = if (compactMode) 8.dp else 14.dp),
            verticalArrangement = Arrangement.spacedBy(if (compactMode) 4.dp else 8.dp)
        ) {
            // STAGE 70: app identity strip on the standard banner — asal pesan terlihat jelas
            // sekali lirik ("dari WhatsApp"). Mode compact (minimalis) tidak menampilkannya.
            if (!compactMode) Row(
                Modifier.fillMaxWidth().staggerIn(enter, 0),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (waIconBitmap != null) {
                    Image(
                        painter = rememberSafeBitmapPainter(waIconBitmap),
                        contentDescription = appName,
                        modifier = Modifier.size(13.dp)
                    )
                }
                Spacer(Modifier.width(5.dp))
                OutlinedText(
                    appName,
                    color = ink.copy(alpha = 0.62f),
                    outlineEnabled = false,
                    contrastAssist = true,
                    fontSize = if (compactMode) 11.sp else 10.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.weight(1f))
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.staggerIn(enter, if (compactMode) 0 else 1)) {
                Avatar(activity, accent, compact = compactMode, animate = !isGhost)
                Spacer(Modifier.width(if (compactMode) 8.dp else 10.dp))
                Column(
                    Modifier
                        .weight(1f)
                        .then(
                            if (showFullMessage) Modifier
                                .heightIn(max = 240.dp)
                                .verticalScroll(rememberScrollState())
                            else Modifier
                        )
                ) {
                    // Expanded thread: earlier messages, each marked with its sender's profile name.
                    val threadOpen = showFullMessage && !compactMode && activity.history.isNotEmpty()
                    OutlinedText(
                        text = if (activity.isGroup) {
                            if (threadOpen) (activity.groupName ?: "Grup")
                            else "${activity.groupName ?: "Grup"} · ${activity.senderName}"
                        } else activity.senderName,
                        color = if (useOutlineInk) OutlineTextFill else ink,
                        outlineEnabled = useOutlineInk,
                        contrastAssist = !useOutlineInk,
                        fontSize = bannerFontSize.coerceIn(10, 22).sp,
                        fontWeight = FontWeight(bannerFontWeight.coerceIn(300, 900)),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (threadOpen) {
                        activity.history.forEach { line ->
                            ThreadLine(line, showName = activity.isGroup || line.fromMe, ink = ink, outline = useOutlineInk,
                                fontSize = bannerFontSize, weight = bannerFontWeight, latest = false)
                        }
                        ThreadLine(
                            com.faris.island.core.WaLine(activity.senderName, activity.message),
                            showName = activity.isGroup, ink = ink, outline = useOutlineInk,
                            fontSize = bannerFontSize, weight = bannerFontWeight, latest = true
                        )
                    } else OutlinedText(
                        text = activity.message,
                        color = if (useOutlineInk) OutlineTextFill else ink,
                        outlineEnabled = useOutlineInk,
                        contrastAssist = !useOutlineInk,
                        fontSize = (bannerFontSize - 1).coerceIn(10, 20).sp,
                        fontWeight = FontWeight((bannerFontWeight - 100).coerceIn(300, 900)),
                        maxLines = when {
                            showFullMessage -> Int.MAX_VALUE
                            compactMode -> 1
                            showReply -> 4
                            else -> 2
                        },
                        overflow = TextOverflow.Ellipsis,
                        onTextLayout = { messageCanExpand = it.hasVisualOverflow }
                    )
                }
                if (!compactMode && (messageCanExpand || showFullMessage || activity.history.isNotEmpty())) {
                    PressIconButton(
                        onClick = { showFullMessage = !showFullMessage },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            if (showFullMessage) Icons.Rounded.ArrowDropUp else Icons.Rounded.ArrowDropDown,
                            contentDescription = if (showFullMessage) "Ringkas pesan" else "Lihat pesan sebelumnya",
                            tint = inkSoft
                        )
                    }
                }
                if (activity.messageCount > 1) {
                    Box(
                        Modifier.size(22.dp).graphicsLayer { scaleX = badgePop.value; scaleY = badgePop.value }.clip(CircleShape).background(accent),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(activity.messageCount.toString(), color = ink, fontSize = (bannerFontSize - 3).coerceIn(8, 17).sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (!compactMode) Row(
                Modifier.fillMaxWidth().staggerIn(enter, 2),
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (activity.markReadAction != null) {
                    // STAGE 70: labeled chips instead of an icon-only button —
                    // setiap aksi sekarang terbaca tanpa menebak arti ikon.
                    BannerActionChip(
                        label = com.faris.island.core.Lang.t("Dibaca"),
                        icon = Icons.Rounded.DoneAll,
                        ink = inkSoft,
                        outlineEnabled = useOutlineInk
                    ) {
                        Controls.fireAction(context, activity.markReadAction)
                        IslandBus.clearWhatsApp(activity.id)
                        if (!replayMode) onDismiss()
                    }
                }
                if (activity.replyAction != null) {
                    // STAGE169: the Balas chip folds away horizontally while the reply field expands.
                    AnimatedVisibility(
                        visible = !showReply,
                        enter = androidx.compose.animation.fadeIn(tween(150)) + androidx.compose.animation.expandHorizontally(tween(180)),
                        exit = androidx.compose.animation.fadeOut(tween(120)) + androidx.compose.animation.shrinkHorizontally(tween(150))
                    ) {
                    BannerActionChip(
                        label = com.faris.island.core.Lang.t("Balas"),
                        icon = Icons.Rounded.Reply,
                        ink = replyTint,
                        outlineEnabled = useOutlineInk
                    ) {
                        IslandBus.replyOpen = true
                        showReply = true
                    }
                    }
                }
            }

            AnimatedVisibility(
                visible = showReply && activity.replyAction != null,
                enter = fadeIn(tween(180)) + expandVertically(spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)),
                exit = fadeOut(tween(120)) + shrinkVertically(spring(dampingRatio = 1f, stiffness = Spring.StiffnessMedium))
            ) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 52.dp).animateContentSize(animationSpec = tween(180))
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (useLightInk) Color.Black.copy(0.28f) else Color.White.copy(0.34f))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BasicTextField(
                        value = replyText,
                        onValueChange = { replyText = it },
                        singleLine = true,
                        textStyle = TextStyle(color = ink, fontSize = bannerFontSize.coerceIn(10, 20).sp),
                        cursorBrush = SolidColor(accent),
                        modifier = Modifier.weight(1f).heightIn(min = 40.dp).focusRequester(focusRequester),
                        decorationBox = { inner ->
                            if (replyText.isEmpty()) Text(com.faris.island.core.Lang.t("Balas pesan…"), color = ink.copy(0.48f), fontSize = bannerFontSize.coerceIn(10, 20).sp)
                            inner()
                        }
                    )
                    PressIconButton(
                        onClick = {
                            val ok = Controls.sendReply(context, activity.replyAction, activity.replyRemoteInputs, replyText)
                            if (ok) {
                                replyText = ""
                                showReply = false
                                // A successful inline reply resolves the WhatsApp notification
                                // stack as a whole. Clear all mirrored WA cards; message-level
                                // fingerprints in the listener prevent the source repost from
                                // resurrecting this reply or older cards. New messages still pass.
                                IslandBus.clearWhatsApp(activity.id)
                                if (!replayMode) onDismiss()
                            }
                        },
                        enabled = replyText.isNotBlank()
                    ) {
                        Icon(Icons.Rounded.Send, "Kirim balasan", tint = if (replyText.isNotBlank()) accent else Color.Gray)
                    }
                }
            }
        }
    }
}

/** One message of the expanded thread. The sender name is tinted per person so group members are easy to tell apart. */
@Composable
private fun ThreadLine(
    line: com.faris.island.core.WaLine,
    showName: Boolean,
    ink: Color,
    outline: Boolean,
    fontSize: Int,
    weight: Int,
    latest: Boolean
) {
    val name = if (line.fromMe) "Anda" else line.sender
    val nameColor = if (line.fromMe) ink.copy(alpha = 0.7f) else remember(line.sender, ink) {
        val v = if (ink == Color.White) 0.98f else 0.50f
        Color(android.graphics.Color.HSVToColor(floatArrayOf(com.faris.island.core.WaHistory.senderHue(line.sender), 0.55f, v)))
    }
    Column(Modifier.fillMaxWidth().padding(top = 3.dp).graphicsLayer { alpha = if (latest) 1f else 0.78f }) {
        if (showName && name.isNotBlank()) {
            OutlinedText(
                text = name,
                color = if (outline) OutlineTextFill else nameColor,
                outlineEnabled = outline,
                contrastAssist = !outline,
                fontSize = (fontSize - 2).coerceIn(9, 18).sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        OutlinedText(
            text = line.text,
            color = if (outline) OutlineTextFill else ink,
            outlineEnabled = outline,
                contrastAssist = !outline,
            fontSize = (fontSize - 1).coerceIn(10, 20).sp,
            fontWeight = FontWeight((weight - 100).coerceIn(300, 900))
        )
    }
}

@Composable
private fun Avatar(activity: IslandActivity.WhatsApp, accent: Color, compact: Boolean, animate: Boolean = true) {
    val pop = remember(activity.id) { Animatable(if (animate) 0.7f else 1f) }
    LaunchedEffect(activity.id) {
        if (animate) pop.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMediumLow))
    }
    if (activity.avatar != null) {
        Image(
            painter = rememberSafeBitmapPainter(activity.avatar),
            contentDescription = null,
            modifier = Modifier.size(if (compact) 30.dp else 42.dp).graphicsLayer { scaleX = pop.value; scaleY = pop.value }.clip(CircleShape),
            contentScale = ContentScale.Crop
        )
    } else {
        Box(
            Modifier.size(if (compact) 30.dp else 42.dp).graphicsLayer { scaleX = pop.value; scaleY = pop.value }.clip(CircleShape).background(accent),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.Chat, null, tint = Color.White, modifier = Modifier.size(18.dp))
        }
    }
}

/** STAGE 70: labeled, quiet action chip for the standard banner (Dibaca / Balas). */
@Composable
private fun BannerActionChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    ink: Color,
    outlineEnabled: Boolean,
    onClick: () -> Unit
) {
    val source = remember { MutableInteractionSource() }
    Row(
        Modifier
            .pressScaleWith(source)
            .clip(RoundedCornerShape(16.dp))
            .clickable(interactionSource = source, indication = null, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(icon, contentDescription = null, tint = if (outlineEnabled) OutlineTextFill else ink, modifier = Modifier.size(14.dp))
        OutlinedText(
            label,
            color = if (outlineEnabled) OutlineTextFill else ink,
            outlineEnabled = outlineEnabled,
            contrastAssist = !outlineEnabled,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

/** Localised app name of the posting app; falls back to the package name. */
private fun appLabelFor(ctx: android.content.Context, pkg: String): String =
    if (pkg.isBlank()) "Notifikasi" else runCatching {
        val pm = ctx.packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
    }.getOrDefault(pkg)
