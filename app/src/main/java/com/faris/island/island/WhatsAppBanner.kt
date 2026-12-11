package com.faris.island.island

import kotlin.math.roundToInt
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.material.icons.rounded.Close
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.SolidColor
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
import androidx.compose.runtime.collectAsState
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
    /** Tahan lalu seret, lalu lepas: membuka chat di jendela melayang di titik lepas (koordinat layar). */
    onFloatOpen: (Int, Int) -> Unit = { _, _ -> },
    /** Dipanggil true saat seretan ke jendela melayang dimulai, dan false setelah kartu kembali. */
    onFloatDragState: (Boolean) -> Unit = {},
    /** Per-card delay used to make a notification stack unfold in a flowing sequence. */
    entryDelayMs: Long = 0L,
    /** How far (dp) the card travels up while it is tucked into the capsule. */
    collapseTravelDp: Float = 30f,
    /** Non-interactive fading copy (timeout exit). Skips entrance pops and all gestures. */
    isGhost: Boolean = false,
    replayMode: Boolean = false
) {
    val shape = RoundedCornerShape(if (compactMode) 20.dp else 24.dp)
    // If a WhatsApp contact avatar is unavailable, use the WhatsApp app icon as
    // the banner artwork fallback. The card surface remains fully opaque.
    val artContext = androidx.compose.ui.platform.LocalContext.current
    val lowEndStatic = com.faris.island.core.DeviceProfile.lowEndRender
    // Match the expanded panel's reduced-motion glass tuning as well as its material pipeline.
    val effectiveGlassConfig = if (lowPowerMode) glassConfig.copy(ambientReflection = 0.28f) else glassConfig
    val isWhatsAppApp = activity.packageName == "com.whatsapp" || activity.packageName == "com.whatsapp.w4b"
    val contactAvatar = activity.avatar?.takeUnless { it.isRecycled }
    // Accent adaptif: warna dominan avatar (sampel 16x16). Tanpa avatar atau avatar tanpa warna,
    // pakai warna tetap per aplikasi.
    val accent = androidx.compose.runtime.remember(activity.packageName, contactAvatar) {
        contactAvatar?.let { com.faris.island.media.DominantColor.fromBitmap(it) }?.let { Color(it) }
            ?: accentForPackage(activity.packageName)
    }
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
                appIconBitmap(waIconAppCtx, activity.packageName, 96)
            }
    }
    val waIconBitmap = waIconState.value
    // Label follows the posting app (TikTok, Telegram, ...), not a hardcoded WhatsApp string.
    val appCtx = LocalContext.current
    val appName = remember(activity.packageName) { appLabelFor(appCtx, activity.packageName) }
    val backdropBitmap = contactAvatar ?: waIconBitmap
    // Low-End is a solid black surface; do not sample artwork colours or observe media state here.
    // Premium mode uses the bounded art cache; Low-End draws the same bounded bitmap directly.
    val art = rememberArtBackdrop(
        if (lowEndStatic) null else backdropBitmap,
        enabled = (showAlbumBackground || whatsappAvatarMissing) && backdropBitmap != null
    )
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
    // Satu polaritas tepi untuk seluruh banner (nama dan pesan), dari tinta, bukan dari warna per orang.
    val bannerEdgeDark = inkNeedsDarkEdge(ink.toArgb())
    val inkSoft = ink.copy(alpha = 0.85f)
    val replyTint = ink
    val enter = remember(activity.id) { Animatable(if (isGhost) 1f else 0f) }
    LaunchedEffect(activity.id, entryDelayMs, lowPowerMode) {
        if (entryDelayMs > 0L) delay(entryDelayMs.coerceAtMost(900L))
        // Satu progress pegas mengatur fade dan stagger isi; tidak ada spring terpisah per anak.
        if (enter.value < 1f) {
            enter.animateTo(1f, spring(dampingRatio = 1f, stiffness = if (lowPowerMode) 520f else 360f))
        }
    }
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
    // Seret-untuk-jendela-melayang: posisi kartu mengikuti jari dan kembali saat dilepas.
    var floatDrag by remember(activity.id) { mutableStateOf(Offset.Zero) }
    var floatActive by remember(activity.id) { mutableStateOf(false) }
    // Koordinat kartu disimpan tanpa state Compose: hanya dibaca saat jari dilepas, tidak perlu recompose.
    val bannerCoords = remember(activity.id) { arrayOfNulls<LayoutCoordinates>(1) }
    val hostView = LocalView.current
    val gestureScope = rememberCoroutineScope()
    val systemDismissAlpha = remember(activity.id) { Animatable(1f) }
    LaunchedEffect(activity.isSystemRemoving, showReply, showFullMessage) {
        // Kartu tetap hidup selama pesan penuh terbuka atau balasan sedang diketik: penghapusan
        // notifikasi dari sistem tidak boleh menutup kartu di tengah interaksi. Penutupan ditunda
        // sampai kartu kembali ringkas.
        if (activity.isSystemRemoving && !showReply && !showFullMessage) {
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
    // release — same layer-only pattern as the capsule press dip. One-shot spring, no clock, no
    // blur (press only changes the layer transform).
    val cardPressed by cardSource.collectIsPressedAsState()
    val cardPressScale by animateFloatAsState(
        // Hanya saat kartu ringkas. Saat diperluas, sentuhan untuk scroll tidak boleh memicu
        // pengecilan: tiap scroll akan memantulkan kartu (kedut).
        targetValue = if (cardPressed && !showFullMessage && !showReply) 0.985f else 1f,
        animationSpec = spring(dampingRatio = 1f, stiffness = 900f),
        label = "bannerPressScale"
    )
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
                translationY = finger * (1f - e) - collapseTravelDp * density * e + floatDrag.y
                // Kartu sedikit mengecil saat sedang diseret ke jendela melayang.
                val lift = if (floatActive) 0.94f else 1f
                val swipeCap = BannerSwipe.capPx(hostView.width, hostView.resources.displayMetrics.widthPixels, w)
                translationX = BannerSwipe.renderOffset(swipeOffset, swipeCap) + floatDrag.x
                val fx = (kotlin.math.abs(swipeOffset) / w).coerceIn(0f, 1f)
                val up = (-dragY / (h * 1.4f)).coerceIn(0f, 1f)
                val calm = if (lowPowerMode) 0f else 1f
                // The surface fades with the drop; only its contents stagger/scale in. This
                // avoids stacking a shell-scale animation over each child's entrance scale.
                val en = androidx.compose.animation.core.FastOutSlowInEasing.transform((enter.value / 0.42f).coerceIn(0f, 1f))
                // Entrance scale belongs to the content stagger only. The shell does not scale
                // independently, avoiding a nested parent/child scale that shrinks twice.
                scaleX = (1f - fx * 0.12f * calm - up * 0.04f * calm) * (1f - (1f - tuckScaleX(e)) * calm) * cardPressScale
                scaleY = (1f - fx * 0.06f * calm - up * 0.05f * calm) * (1f - (1f - tuckScaleY(e)) * calm) * cardPressScale
                scaleX *= lift
                scaleY *= lift
                val a = systemDismissAlpha.value * (1f - fx * fx) * (1f - up * 0.12f) * tuckAlpha(e) * en
                alpha = a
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
            // No outer clip: the glass and artwork clip to the same shape internally, while
            // translations remain free to enter/exit without being cut at the card's old bounds.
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
                                tuck.animateTo(0f, spring(dampingRatio = 1f, stiffness = Spring.StiffnessMediumLow))
                            } else {
                                Animatable(dragY).animateTo(
                                    0f,
                                    spring(dampingRatio = 1f, stiffness = 300f),
                                    initialVelocity = velocity
                                ) { dragY = value }
                            }
                        }
                    )
                    .pointerInput(activity.id, showFullMessage, showReply) {
                        if (showFullMessage || showReply) return@pointerInput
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
                                            spring(dampingRatio = 1f, stiffness = 300f)
                                        ) { swipeOffset = value }
                                    }
                                }
                            },
                            onDragCancel = {
                                gestureScope.launch {
                                    val anim = Animatable(swipeOffset)
                                    anim.animateTo(
                                        0f,
                                        spring(dampingRatio = 1f, stiffness = 300f)
                                    ) { swipeOffset = value }
                                }
                            }
                        )
                    }
                    // No indication: the default ripple painted a pale rectangle over the whole
                    // card whenever a swipe started, which is the "faint white box" on dismiss.
                    .clickable(interactionSource = cardSource, indication = null) { onTap() }
            )
            .then(
                if (isGhost) Modifier else Modifier
                    .onGloballyPositioned { bannerCoords[0] = it }
                    .pointerInput(activity.id, showFullMessage, showReply) {
                        if (showFullMessage || showReply) return@pointerInput
                        var startWindow = Offset.Zero
                        // Area kartu saat seret dimulai (window coords). Melepas jari di dalamnya = batal.
                        var originWindow = Offset.Zero
                        var cardSize = IntSize.Zero
                        var total = Offset.Zero
                        // Satu-satunya tempat kartu kembali ke posisi awal, dipakai oleh lepas dan batal.
                        fun settleCard(from: Offset) {
                            gestureScope.launch {
                                Animatable(1f).animateTo(0f, spring(dampingRatio = 1f, stiffness = 320f)) {
                                    floatDrag = from * value
                                }
                                floatDrag = Offset.Zero
                                // Window layar penuh baru dipulihkan setelah kartu benar-benar kembali.
                                onFloatDragState(false)
                            }
                        }
                        detectDragGesturesAfterLongPress(
                            onDragStart = { local ->
                                val coords = bannerCoords[0]
                                val attached = coords != null && coords.isAttached
                                startWindow = if (attached) coords!!.localToWindow(local) else Offset.Zero
                                originWindow = if (attached) coords!!.localToWindow(Offset.Zero) else Offset.Zero
                                cardSize = if (attached) coords!!.size else IntSize.Zero
                                total = Offset.Zero
                                floatActive = true
                                onFloatDragState(true)
                            },
                            onDrag = { change, amount ->
                                change.consume()
                                total += amount
                                floatDrag = total
                            },
                            onDragEnd = {
                                // Titik lepas di layar = origin jendela host + posisi jari (awal + total seret).
                                val loc = IntArray(2)
                                hostView.getLocationOnScreen(loc)
                                val drop = startWindow + total
                                val dropX = loc[0] + drop.x.roundToInt()
                                val dropY = loc[1] + drop.y.roundToInt()
                                floatActive = false
                                settleCard(total)
                                val released = startWindow + total
                                val cancelled = released.x in originWindow.x..(originWindow.x + cardSize.width) &&
                                    released.y in originWindow.y..(originWindow.y + cardSize.height)
                                // Seretan pendek (tidak sengaja) tidak membuka apa-apa: di bawah 24 dp dianggap batal.
                                val dragged = kotlin.math.hypot(total.x, total.y) >= 24f * dens
                                if (!cancelled && dragged) onFloatOpen(dropX, dropY)
                            },
                            onDragCancel = {
                                floatActive = false
                                // The banner can be removed by Android during a drag. Release
                                // fullscreen drag-window ownership immediately; do not let a
                                // disposed pointer coroutine leave a transparent touch window.
                                onFloatDragState(false)
                                settleCard(total)
                            }
                        )
                    }
            )
    ) {
        // Seluruh permukaan (latar artwork + kaca + tepi) digambar langsung tiap frame (tanpa bake).
        // Teks dan tombol tetap digambar di atasnya.
        // Normal mode shares the expanded panel's static glass material stack. Low-End skips
        // artwork, tint sampling, and edge effects and draws only a solid black substrate.
        val artExpected = (showAlbumBackground || whatsappAvatarMissing) && (backdropBitmap != null || contactAvatar == null)
        if (drawSurface) Box(Modifier.matchParentSize().clip(shape)) {
            // Normal mode uses the static glass language; Low-End is pure black with no backdrop.
            if (lowEndStatic) {
                Box(Modifier.matchParentSize().background(Color.Black))
            }
            if (!lowEndStatic && art != null) FluidGlassBackdrop(
                art = art,
                photoAlpha = 0.72f,
                modifier = Modifier.matchParentSize(),
                opacity = backgroundOpacity
            )
            Box(
                Modifier.matchParentSize()
                    .then(
                        if (lowEndStatic) Modifier.background(Color.Black)
                        else Modifier
                            .glassBody(
                                GlassProfile.EXPANDED,
                                effectiveGlassConfig,
                                accent,
                                shape,
                                edgeLensStrength,
                                themeMode == "WHITE"
                            )
                    )
            )
        }
        Column(
            Modifier
                .fillMaxWidth()
                // glide instead of jumping. Layout-phase only while a change is in flight; at rest
                // this costs nothing.
                .animateContentSize(animationSpec = spring(dampingRatio = 1f, stiffness = 380f))
                .then(if (compactMode) Modifier.heightIn(min = compactHeightDp.dp) else Modifier.heightIn(min = standardHeightDp.dp))
                .padding(horizontal = if (compactMode) 12.dp else 18.dp, vertical = if (compactMode) 8.dp else 14.dp),
            verticalArrangement = Arrangement.spacedBy(if (compactMode) 4.dp else 8.dp)
        ) {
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
                    edgeDark = bannerEdgeDark,
                    fontSize = if (compactMode) 11.sp else 10.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.weight(1f))
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.staggerIn(enter, if (compactMode) 0 else 1)) {
                Avatar(activity, accent, compact = compactMode)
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
                            if (threadOpen) (activity.groupName ?: com.faris.island.core.Lang.tr("Grup", "Group"))
                            else "${activity.groupName ?: com.faris.island.core.Lang.tr("Grup", "Group")} · ${activity.senderName}"
                        } else activity.senderName,
                        color = if (useOutlineInk) OutlineTextFill else ink,
                        outlineEnabled = useOutlineInk,
                        contrastAssist = !useOutlineInk,
                        edgeDark = bannerEdgeDark,
                        fontSize = bannerFontSize.coerceIn(10, 22).sp,
                        fontWeight = FontWeight(bannerFontWeight.coerceIn(300, 900)),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (threadOpen) {
                        activity.history.forEach { line ->
                            ThreadLine(line, showName = activity.isGroup || line.fromMe, ink = ink, edgeDark = bannerEdgeDark, outline = useOutlineInk,
                                fontSize = bannerFontSize, weight = bannerFontWeight, latest = false)
                        }
                        ThreadLine(
                            com.faris.island.core.WaLine(activity.senderName, activity.message),
                            showName = activity.isGroup, ink = ink, edgeDark = bannerEdgeDark, outline = useOutlineInk,
                            fontSize = bannerFontSize, weight = bannerFontWeight, latest = true
                        )
                    } else OutlinedText(
                        text = activity.message,
                        color = if (useOutlineInk) OutlineTextFill else ink,
                        outlineEnabled = useOutlineInk,
                        contrastAssist = !useOutlineInk,
                        edgeDark = bannerEdgeDark,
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
                            contentDescription = if (showFullMessage)
                                com.faris.island.core.Lang.tr("Ringkas pesan", "Collapse message")
                            else com.faris.island.core.Lang.tr("Lihat pesan sebelumnya", "View earlier messages"),
                            tint = inkSoft
                        )
                    }
                }
                if (activity.messageCount > 1) {
                    Box(
                        Modifier.size(22.dp).clip(CircleShape).background(accent),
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
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(120))
            ) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 52.dp)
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
                            // Batal: tutup kolom balas tanpa mengirim. Teks yang sudah diketik dibuang.
                            replyText = ""
                            showReply = false
                        }
                    ) {
                        Icon(Icons.Rounded.Close, com.faris.island.core.Lang.t("Batal"), tint = ink)
                    }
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
                        Icon(Icons.Rounded.Send, com.faris.island.core.Lang.t("Kirim balasan"), tint = if (replyText.isNotBlank()) accent else Color.Gray)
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
    edgeDark: Boolean,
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
                edgeDark = edgeDark,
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
                edgeDark = edgeDark,
            fontSize = (fontSize - 1).coerceIn(10, 20).sp,
            fontWeight = FontWeight((weight - 100).coerceIn(300, 900))
        )
    }
}

@Composable
private fun Avatar(activity: IslandActivity.WhatsApp, accent: Color, compact: Boolean) {
    if (activity.avatar != null) {
        Image(
            painter = rememberSafeBitmapPainter(activity.avatar),
            contentDescription = null,
            modifier = Modifier.size(if (compact) 30.dp else 42.dp).clip(CircleShape),
            contentScale = ContentScale.Crop
        )
    } else {
        Box(
            Modifier.size(if (compact) 30.dp else 42.dp).clip(CircleShape).background(accent),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.Chat, null, tint = Color.White, modifier = Modifier.size(18.dp))
        }
    }
}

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
            edgeDark = inkNeedsDarkEdge(ink.toArgb()),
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
