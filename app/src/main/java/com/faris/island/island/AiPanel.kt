package com.faris.island.island

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import android.widget.Toast
import android.content.Context
import android.content.ClipboardManager
import android.content.ClipData
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Attachment
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.LinkInteractionListener
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.withLink
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.shape.CircleShape
import com.faris.island.ai.ImageGallery
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.faris.island.IslandApplication
import com.faris.island.ai.AiFilePickerActivity
import com.faris.island.ai.AiTextSelectActivity
import com.faris.island.ai.AiSession
import com.faris.island.core.IslandBus
import com.faris.island.data.IslandSettings
import com.faris.island.service.IslandAccessibilityService
import com.faris.island.ui.theme.Tile
import com.faris.island.ui.theme.Ui
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.conflate
import kotlin.math.PI
import kotlin.math.sin
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalSoftwareKeyboardController

/** High-contrast ink for the AI panel only. Liquid glass and other screens keep their own palette. */
private val AiInk = Color(0xFFEDF1FF)
private val AiSub = Color(0xFFA7B0CC)

/**
 * Robotic neon identity (requested: kesan robotik, neon, bercahaya).
 * Everything is panel-scoped so the rest of the island keeps Liquid Glass untouched.
 */
private val NeonCyan = Color(0xFF35E6FF)
private val NeonViolet = Color(0xFF8F7BFF)
private val NeonMagenta = Color(0xFFFA6ED5)
private val NeonGreen = Color(0xFF3DF0A8)
private val NeonBgTop = Color(0xFF12172A)
private val NeonBgDeep = Color(0xFF0A0D16)
private val NeonSurface = Color(0xFF151A2C)
private val NeonSurface2 = Color(0xFF1A2036)
private val NeonBorder = Color(0xFF2C3354)
private val NeonDanger = Color(0xFFFF7A6E)

/** Reduce-motion gate for the panel's message animations. Neon looks are the same in every mode. */
@Composable
private fun neonMotionAllowed(reduceMotion: Boolean): Boolean {
    return !reduceMotion
}


/**
 * The AI assistant card, shown only inside the EXPANDED island.
 *
 * UX rules:
 *  - Summoning the AI grabs the keyboard once, so summon-to-type is one gesture.
 *  - The card is dismissed by the close button or an outside tap, which also drops the
 *    keyboard; typing or picking a file guards against an accidental outside-close.
 *  - "Screenshot Layar" stages a real foreground-app screenshot in the composer; the user writes the prompt before sending.
 */
@Composable
fun AiPanel(
    open: Boolean,
    widthDp: Int,
    cornerRadiusDp: Int,
    /**
     * STAGE 72: shared height cap (dp) from WindowTuning.aiPanelCapDp — the same number the host
     * window and the touch window use. 0 = uncapped. The panel clamps its measured height to this
     * value so the chip row and command field can never fall outside the touchable surface, no
     * matter how far the height slider is pushed ("mentok").
     */
    maxHeightDp: Int = 0,
    onHeightDp: (Int) -> Unit,
    /** STAGE 144: shared open/close progress (1 = expanded). Read only in the layer phase. */
    openProgress: () -> Float = { 1f },
    onCollapse: () -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val settingsRepo = remember {
        (context.applicationContext as? IslandApplication)?.settingsRepository
    }
    val settingsFallback = remember { MutableStateFlow(IslandSettings()) }
    // settingsRepo.settings is a cold Flow: collectAsState needs an initial snapshot here.
    val settings by (settingsRepo?.settings ?: settingsFallback)
        .collectAsState(initial = IslandSettings())

    val messages by AiSession.messages.collectAsState()
    val rawStreamText by AiSession.streamText.collectAsState()
    // Streaming text is shown at most ~8 times a second: each chunk used to re-render the whole bubble
    // (formatting, link parsing, step split) over the full text, so the cost grew with every token.
    val streamText = rememberThrottledText(rawStreamText)
    val status by AiSession.status.collectAsState()
    val pending by AiSession.pending.collectAsState()
    val typing by IslandBus.aiTyping.collectAsState()
    // STAGE224: draft & agent-busy dibaca dari sesi (state owner bukan UI), jadi tidak hilang
    // saat panel ditutup/dipindah halaman dan tombol stop selalu mencerminkan pekerjaan nyata.
    val draft by AiSession.draft.collectAsState()
    val replyText = draft
    val agentBusy by AiSession.agentBusy.collectAsState()
    val busy = status != AiSession.Status.IDLE

    // Give the panel a real bounded height. The message list takes only the
    // remaining space; header, actions and the command field remain pinned.
    val screenHdp = LocalConfiguration.current.screenHeightDp
    // Space really free: screen minus status bar, nav bar and the keyboard (when open).
    val topInsetDp = with(density) { WindowInsets.statusBars.getTop(this).toDp().value.toInt() }
    val bottomInsetDp = with(density) { WindowInsets.navigationBars.getBottom(this).toDp().value.toInt() }
    val imeDp = with(density) { WindowInsets.ime.getBottom(this).toDp().value.toInt() }
    val freeHdp = (screenHdp - topInsetDp - bottomInsetDp - imeDp - 24).coerceAtLeast(200)
    // The assistant is a full reading/work surface. Use nearly all usable screen
    // height so users can read longer answers without repeatedly scrolling the small panel.
    // Insets and IME are excluded; the root overlay applies the final capsule/offset safety cap.
    // STAGE 72: the final height is clamped to the shared cap (maxHeightDp), which is exactly the
    // height IslandRoot gives the host window and the accessibility service gives the touch
    // window. This fixes the bug where a maxed-out panel measured ~0.94 of the screen while the
    // touch window stopped at 0.78 — the chips were visible but could not receive touches.
    val computedPanelHdp = (freeHdp * 0.94f)
        .toInt()
        .coerceAtMost(900)
    val hostCapDp = maxHeightDp.takeIf { it > 0 } ?: computedPanelHdp
    val panelHeightDp = computedPanelHdp
        .coerceAtMost(hostCapDp)
        .coerceAtLeast(minOf(320, freeHdp).coerceAtMost(hostCapDp))

    val listState = rememberLazyListState()
    // Kolom balas langsung di panel (seperti balasan WhatsApp): teks diketik di sini dan dikirim
    // lewat AiSession.send. Fokus overlay hanya diaktifkan selama kolom sedang diedit.
    // STAGE224: isi draft kini milik AiSession (lihat `replyText = draft` di atas).
    var replyEditing by remember { mutableStateOf(false) }
    val replyFocus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(replyEditing) {
        // replyOpen menahan penutupan karena "sentuhan di luar": tombol keyboard berada di window lain.
        IslandBus.replyOpen = replyEditing
        IslandAccessibilityService.setFocusable(replyEditing)
        if (replyEditing) {
            // Window overlay baru mendapat fokus setelah beberapa frame, jadi fokus diminta ulang.
            for (waitMs in listOf(60L, 180L, 400L)) {
                delay(waitMs)
                runCatching { replyFocus.requestFocus() }
                keyboard?.show()
            }
        }
    }
    val sendReply: () -> Unit = {
        val t = replyText.trim()
        // STAGE224: kirim saat sibuk dibolehkan — request terbaru menggantikan request lama
        // (latest-wins di AiSession.send). Teks tidak pernah hilang.
        if (t.isNotEmpty()) {
            AiSession.send(t, settings)
            replyEditing = false
        }
    }
    var confirmClear by remember { mutableStateOf(false) }
    // STAGE172: a visible in-panel confirmation for "Simpan" (a Toast alone is easy to miss behind the
    // overlay). first = success?, second = message. Fades in, stays ~3.2 s, fades out.
    var saveNotice by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    var lastNotice by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    LaunchedEffect(saveNotice) {
        if (saveNotice != null) {
            lastNotice = saveNotice
            delay(3200)
            saveNotice = null
        }
    }
    val reduceMotion = remember {
        android.provider.Settings.Global.getFloat(
            context.contentResolver,
            android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        ) == 0f
    }
    // STAGE 72: the panel's breathing animations are retired per the user's request. Glow stays,
    // but constant (aiStaticRim, static header core). Indicator dots lost their pulse entirely.
    // No drift clock remains; the whole loop battery cost of the old rim/header clocks is gone.
    val motionAlive = neonMotionAllowed(reduceMotion)

    LaunchedEffect(Unit) {
        AiSession.ensureLoaded(context.applicationContext)
    }
    DisposableEffect(Unit) {
        IslandBus.setAiTyping(true)
        onDispose {
            // Keep the typing flag while the composer or file picker is still open on top.
            if (!IslandBus.externalAiActive) IslandBus.setAiTyping(false)
            IslandBus.replyOpen = false
            IslandAccessibilityService.setFocusable(false)
        }
    }

    // AI panel is taller/narrower than media cards; high radius clips header, chips and input.
    // Cap more tightly and give content a larger inset so UI never sits under the curve.
    val r = cornerRadiusDp.coerceIn(12, 28)
    val shape = RoundedCornerShape(r.dp)
    val contentInsetDp = (r * 0.42f).toInt().coerceIn(12, 16)
    Column(
        modifier = Modifier
            .width(widthDp.dp)
            .height(panelHeightDp.dp)
            .clip(shape)
            // STAGE 144: the whole neon chrome (opaque AMOLED gradient, edge glow, rim) is ONE
            // cached draw node instead of background + glow + rim + border (four nodes/brushes).
            // It is the shrinking shell on close, so it stays opaque; only the inner content fades.
            .aiNeonChrome(r)
            .onSizeChanged { size ->
                onHeightDp(with(density) { size.height.toDp() }.value.toInt())
            }
    ) {
      // Inner content layer: on close it fades out FIRST (the card holds its size), while the
      // chrome above keeps shrinking. ModulateAlpha avoids a full-panel offscreen buffer.
      Column(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.ModulateAlpha
                alpha = if (open) 1f else closeContentProgress(openProgress())
            }
            // Geometric cut of a rounded rect is ~0.29r; use a bit more so text/icons stay clear.
            .padding(contentInsetDp.dp)
      ) {
        // ---- Header ----------------------------------------------------------
        AiHeader(busy = busy, modelName = settings.aiModel, onCollapse = onCollapse)
        Spacer(Modifier.height(8.dp))
        AnimatedVisibility(
            visible = saveNotice != null,
            enter = fadeIn(tween(180)) + expandVertically(tween(200)),
            exit = fadeOut(tween(220)) + shrinkVertically(tween(220))
        ) {
            // lastNotice keeps the text while the fade-out runs after saveNotice is cleared.
            val notice = saveNotice ?: lastNotice
            val ok = notice?.first != false
            Text(
                text = notice?.second.orEmpty(),
                color = if (ok) NeonGreen else Tile.Red,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp)
                    .background((if (ok) NeonGreen else Tile.Red).copy(alpha = 0.12f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }
        // STAGE169: the action row fades/expands away while the AI is busy and comes back softly,
        // instead of vanishing in one frame (it used to be `if (busy) return`).
        AnimatedContent(
            targetState = busy,
            transitionSpec = {
                (fadeIn(tween(160)) + expandVertically(tween(180))) togetherWith
                    (fadeOut(tween(120)) + shrinkVertically(tween(140)))
            },
            label = "headerActions"
        ) { isBusy ->
            if (isBusy) {
                Spacer(Modifier.height(0.dp))
            } else {
            HeaderActions(
            busy = busy,
            screenOn = settings.aiScreenAnalysis,
            confirmClear = confirmClear,
            onScreen = {
                if (settings.aiScreenAnalysis) AiSession.captureScreenToPending()
                else AiSession.explainScreenAnalysisOff()
            },
            onAttach = {
                IslandBus.beginExternalAi()
                val ok = runCatching {
                    val appCtx = context.applicationContext
                    appCtx.startActivity(
                        android.content.Intent(appCtx, AiFilePickerActivity::class.java)
                            .addFlags(
                                android.content.Intent.FLAG_ACTIVITY_NEW_TASK or
                                    android.content.Intent.FLAG_ACTIVITY_NO_ANIMATION
                            )
                    )
                }.isSuccess
                if (!ok) {
                    IslandBus.endExternalAi()
                    android.widget.Toast.makeText(context, "Gagal membuka pemilih file.", android.widget.Toast.LENGTH_SHORT).show()
                }
            },
            onClear = {
                if (confirmClear) {
                    AiSession.clearHistory()
                    confirmClear = false
                } else {
                    confirmClear = true
                }
            },
            onExport = {
                runCatching {
                    val exportFile = AiSession.writeChatExport(context.applicationContext)
                    val contentUri = androidx.core.content.FileProvider.getUriForFile(
                        context,
                        "${context.packageName}.fileprovider",
                        exportFile
                    )
                    val sendIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                        type = "application/json"
                        putExtra(android.content.Intent.EXTRA_STREAM, contentUri)
                        putExtra(android.content.Intent.EXTRA_SUBJECT, "Percakapan Aether Island")
                        putExtra(android.content.Intent.EXTRA_TEXT, "Ekspor percakapan AI Aether Island dalam format JSON.")
                        addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(android.content.Intent.createChooser(sendIntent, "Bagikan percakapan").addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
                }.onFailure { error ->
                    android.widget.Toast.makeText(context, "Ekspor gagal: ${error.message ?: error.javaClass.simpleName}", android.widget.Toast.LENGTH_LONG).show()
                }
            },
            onExportSave = {
                runCatching {
                    AiSession.saveChatExportToDownloads(context.applicationContext)
                }.onSuccess { message ->
                    saveNotice = true to "Percakapan berhasil disimpan. $message"
                    android.widget.Toast.makeText(context, "Percakapan berhasil disimpan. $message", android.widget.Toast.LENGTH_LONG).show()
                }.onFailure { error ->
                    val failed = "Gagal menyimpan: ${error.message ?: error.javaClass.simpleName}"
                    saveNotice = false to failed
                    android.widget.Toast.makeText(context, failed, android.widget.Toast.LENGTH_LONG).show()
                }
            }
            )
            }
        }

        // One UI-style fluid wave under the header (draw-phase only, one slow clock).
        NeonWaveDivider()

        Spacer(Modifier.height(8.dp))

        // ---- Not configured hint ---------------------------------------------
        // STAGE169: the hint joins/leaves with a soft expand+fade instead of a hard swap.
        AnimatedVisibility(
            visible = settings.aiApiKey.isBlank() &&
                !settings.aiBaseUrl.contains("127.0.0.1") && !settings.aiBaseUrl.contains("localhost") &&
                !settings.aiBaseUrl.contains("192.168.") && !settings.aiBaseUrl.contains("10.") &&
                messages.isEmpty() && !busy,
            enter = fadeIn(tween(180)) + expandVertically(tween(180)),
            exit = fadeOut(tween(140)) + shrinkVertically(tween(140))
        ) {
            Column {
            HintBubble(
                text = "Asisten AI belum terhubung.\n\nBuka Aether Island → bagian Asisten AI → pilih penyedia → masukkan API key → tekan ‘Uji koneksi’. Setelah tersambung, kamu bisa langsung mulai bertanya.\n\nUntuk penyedia yang tersedia, alamat server dan nama model disiapkan otomatis. Analisis layar bersifat opsional; chat biasa tidak memerlukannya."
            )
            Spacer(Modifier.height(10.dp))
            }
        }

        // ---- Chat --------------------------------------------------------------
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(14.dp))
                .background(NeonSurface.copy(alpha = 0.72f)),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (messages.isEmpty() && !busy && streamText.isEmpty()) {
                item(key = "welcome") {
                    HintBubble(
                        text = "Halo! Tanyakan apa saja.\n\n• \"Berita hari ini\" — daftar rapi dengan jam WIB dan tombol Baca Sumber.\n• \"Cari lebih dalam tentang X\" — telusuri multi-ronde, lengkap dengan kutipan sumber.\n• Ketuk \"Tulis perintah\" untuk mengetik, atau pakai chip di bawah untuk screenshot dan lampiran. Riwayat chat disimpan otomatis (maks 30 pesan).",
                        animateIn = motionAlive
                    )
                }
            }
            items(count = messages.size, key = { i -> messages[i].id }) { i ->
                MessageBubble(message = messages[i], animateIn = motionAlive)
            }
            if (streamText.isNotEmpty()) {
                item(key = "streaming") {
                    // Live step trail: the steps of the running request appear as they finish.
                    val (liveSteps, liveBody) = splitSteps(streamText)
                    Column {
                        if (liveSteps.isNotEmpty()) {
                            StepTrail(StepTrailModel.from(liveSteps, running = busy))
                            Spacer(Modifier.height(6.dp))
                        }
                        if (liveBody.isNotBlank() || liveSteps.isEmpty()) {
                            Bubble(text = if (liveSteps.isEmpty()) streamText else liveBody, isUser = false, streaming = true)
                        }
                    }
                }
            } else if (busy) {
                item(key = "thinking") {
                    // STAGE224: label status berasal dari event nyata pekerjaan (Status enum), bukan timer.
                    BusyLine(text = statusLabel(status), reduceMotion = reduceMotion)
                }
            }
        }

        // ---- Stop button (hanya saat ada pekerjaan yang bisa dihentikan) ----
        // STAGE224 (Bagian 2C & 3E): tombol stop TIDAK menggantikan kolom balas — keduanya tampil.
        // Label & aksi berbeda untuk chat vs agent (dua fungsi pembatalan berbeda di AiSession).
        AnimatedVisibility(
            visible = busy,
            enter = fadeIn(tween(160)) + expandVertically(tween(180)),
            exit = fadeOut(tween(120)) + shrinkVertically(tween(140))
        ) {
            Column {
                Chip(
                    text = if (agentBusy) "Hentikan Agen" else "Berhenti",
                    icon = Icons.Rounded.Stop,
                    color = NeonDanger,
                    onClick = {
                        if (agentBusy) AiSession.cancelAgentWork() else AiSession.cancelChatWork()
                    }
                )
                Spacer(Modifier.height(6.dp))
            }
        }

        // ---- Reply bar (ala balasan WhatsApp): selalu tersedia, kirim saat sibuk = latest-wins ----
        Spacer(Modifier.height(8.dp))
        ReplyBar(
            text = replyText,
            onTextChange = { AiSession.updateDraft(it) },
            hint = if (pending.any { !it.contextText.isNullOrBlank() }) {
                "Tulis perintah untuk screenshot…"
            } else {
                "Tanya apa saja…"
            },
            focusRequester = replyFocus,
            onFieldTap = { replyEditing = true },
            onSend = sendReply
        )
        // ---- Pending attachments ------------------------------------------------
        // STAGE169: muncul/lepas dengan expand+fade, bukan muncul mendadak.
        AnimatedVisibility(
            visible = pending.isNotEmpty(),
            enter = fadeIn(tween(180)) + expandVertically(tween(180)),
            exit = fadeOut(tween(140)) + shrinkVertically(tween(140))
        ) {
            Column {
            Spacer(Modifier.height(6.dp))
            Text(
                "Lampiran (ketuk × untuk hapus):",
                color = AiSub,
                fontSize = 10.sp,
                modifier = Modifier.padding(start = 2.dp, bottom = 4.dp)
            )
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                userScrollEnabled = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 40.dp)
            ) {
                items(count = pending.size, key = { i -> pending[i].name + i }) { i ->
                    val p = pending[i]
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(NeonSurface2)
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            if (p.isImage) Icons.Rounded.Visibility else Icons.Rounded.Attachment,
                            contentDescription = null,
                            tint = NeonCyan,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            p.name,
                            color = AiInk,
                            fontSize = 11.sp,
                            maxLines = 1,
                            modifier = Modifier.widthIn(max = 110.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(Ui.IconBg)
                                .clickable { AiSession.removePending(p.name) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = com.faris.island.core.Lang.t("Hapus lampiran"),
                                tint = AiSub,
                                modifier = Modifier.size(10.dp)
                            )
                        }
                    }
                }
            }
            }
        }


        LaunchedEffect(confirmClear) {
            if (confirmClear) {
                delay(2600)
                confirmClear = false
            }
        }

      }
    }

    // Keep the newest message visible.
    LaunchedEffect(messages.size, streamText.isNotEmpty()) {
        val target = messages.size + (if (streamText.isNotEmpty()) 1 else 0) - 1
        if (target >= 0) runCatching { listState.animateScrollToItem(target) }
    }
}

/** Deretan aksi di bawah header; digeser mendatar. Tahan Ekspor untuk menyimpan ke Downloads. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HeaderActions(
    busy: Boolean,
    screenOn: Boolean,
    confirmClear: Boolean,
    onScreen: () -> Unit,
    onAttach: () -> Unit,
    onClear: () -> Unit,
    onExport: () -> Unit,
    onExportSave: () -> Unit,
) {
    // Saat AI sibuk, tombol Berhenti sudah tampil di bawah; header kosong agar tidak ganda.
    if (busy) return
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
    ) {
        ActionPill("Layar", Icons.Rounded.Visibility, if (screenOn) NeonCyan else Tile.Gray, onScreen)
        ActionPill("Lampiran", Icons.Rounded.Attachment, NeonGreen, onAttach)
        ActionPill(if (confirmClear) "Yakin?" else "Hapus", Icons.Rounded.DeleteOutline, if (confirmClear) Tile.Red else Tile.Gray, onClear)
        ActionPill("Ekspor", Icons.Rounded.Download, NeonViolet, onExport, onLongClick = onExportSave)
        // STAGE172: saving is a visible button now (it used to be a hidden long-press on "Ekspor").
        ActionPill("Simpan", Icons.Rounded.Save, NeonCyan, onExportSave)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ActionPill(
    text: String,
    icon: ImageVector,
    color: Color,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null
) {
    val source = remember { MutableInteractionSource() }
    // STAGE169: state changes (Layar on/off, Hapus -> "Yakin?") cross-fade instead of snapping.
    val bg by animateColorAsState(color.copy(alpha = 0.12f), tween(220), label = "pillBg")
    val border by animateColorAsState(color.copy(alpha = 0.55f), tween(220), label = "pillBorder")
    val tint by animateColorAsState(color, tween(220), label = "pillTint")
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .wrapContentWidth()
            .heightIn(min = 32.dp)
            .pressScaleWith(source, pressedScale = 0.94f)
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(12.dp))
            .combinedClickable(
                interactionSource = source,
                indication = null,
                onClick = {
                    IslandBus.setAiTyping(true)
                    onClick()
                },
                onLongClick = onLongClick?.let {
                    {
                        IslandBus.setAiTyping(true)
                        it()
                    }
                }
            )
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(13.dp))
        Spacer(Modifier.width(5.dp))
        Text(text, color = AiInk, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

/** Kolom balasan di panel AI: diketik langsung, dikirim dengan panah atau tombol Send keyboard. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ReplyBar(
    text: String,
    onTextChange: (String) -> Unit,
    hint: String,
    focusRequester: FocusRequester,
    onFieldTap: () -> Unit,
    onSend: () -> Unit
) {
    val sendEnabled = text.isNotBlank()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(NeonSurface.copy(alpha = 0.92f))
            .border(1.dp, NeonCyan.copy(alpha = 0.45f), RoundedCornerShape(24.dp))
            .padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp)
    ) {
        Box(
            Modifier
                .weight(1f)
                .heightIn(min = 36.dp)
                .clickable { onFieldTap() },
            contentAlignment = Alignment.CenterStart
        ) {
            BasicTextField(
                value = text,
                onValueChange = onTextChange,
                singleLine = true,
                textStyle = TextStyle(color = AiInk, fontSize = 14.sp),
                cursorBrush = SolidColor(NeonCyan),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { onSend() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
                    .onFocusChanged { if (it.isFocused) onFieldTap() },
                decorationBox = { inner ->
                    if (text.isEmpty()) {
                        Text(hint, color = AiSub, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    inner()
                }
            )
        }
        Spacer(Modifier.width(4.dp))
        // STAGE169: enable/disable of Kirim is a color cross-fade, not a hard swap.
        val sendBg by animateColorAsState(
            if (sendEnabled) NeonCyan.copy(alpha = 0.9f) else NeonSurface2,
            tween(200), label = "sendBg"
        )
        val sendInk by animateColorAsState(
            if (sendEnabled) NeonBgDeep else AiSub,
            tween(200), label = "sendInk"
        )
        Box(
            Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(sendBg)
                .clickable(enabled = sendEnabled) { onSend() },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Rounded.ArrowUpward,
                contentDescription = com.faris.island.core.Lang.t("Kirim"),
                tint = sendInk,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun RowScope.ChipSlot(content: @Composable () -> Unit) {
    Box(Modifier.weight(1f)) { content() }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Chip(
    text: String,
    icon: ImageVector,
    color: Color,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null
) {
    // Neon outline chip: translucent fill, glowing border, springy press scale (no overlap risk:
    // every chip stays inside its equal-width ChipSlot, feedback is a draw/graphics-layer only).
    val source = remember { MutableInteractionSource() }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 32.dp)
            .pressScaleWith(source, pressedScale = 0.94f)
            .clip(RoundedCornerShape(12.dp))
            .background(color.copy(alpha = 0.12f))
            .border(1.dp, color.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
            .combinedClickable(
                interactionSource = source,
                indication = null,
                onClick = {
                    // Keep the AI card from collapsing while the chip action runs.
                    IslandBus.setAiTyping(true)
                    onClick()
                },
                onLongClick = onLongClick?.let {
                    {
                        IslandBus.setAiTyping(true)
                        it()
                    }
                }
            )
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(13.dp))
        Spacer(Modifier.width(5.dp))
        Text(text, color = AiInk, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageBubble(message: AiSession.ChatMessage, animateIn: Boolean = false) {
    val context = LocalContext.current
    // CRUD in the chat: a long press opens Ubah/Hapus; Ubah shows an inline editor.
    var actionsOpen by remember(message.id) { mutableStateOf(false) }
    var editing by remember(message.id) { mutableStateOf(false) }
    var draft by remember(message.id) { mutableStateOf(message.text) }
    val exportScope = rememberCoroutineScope()
    val (stepLines, bodyText) = remember(message.text) { splitSteps(message.text) }
    // Stage 68: every message arrives with a small lift-and-settle pop (one soft spring, once).
    Column(
        Modifier.enterOnce(
            key = message.id,
            enabled = animateIn,
            distanceDp = 10f,
            fromScale = 0.92f
        ).combinedClickable(onClick = {}, onLongClick = { actionsOpen = !actionsOpen })
    ) {
        if (stepLines.isNotEmpty()) {
            StepTrail(StepTrailModel.from(stepLines, running = false))
            Spacer(Modifier.height(6.dp))
        }
        if (bodyText.isNotBlank() || stepLines.isEmpty()) Bubble(
            text = if (stepLines.isEmpty()) message.text else bodyText,
            isUser = message.role == "user",
            streaming = false,
            isError = message.isError,
            onCopy = {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                cm?.setPrimaryClip(ClipData.newPlainText("AI Island", message.text))
                Toast.makeText(context, "Disalin", Toast.LENGTH_SHORT).show()
            }
        )
        message.imagePath?.let { path ->
            // Decode off the main thread: BitmapFactory on a generated picture is slow enough to stall composition.
            // A local val (not `by`) keeps the smart cast below working for Image(bitmap = bitmap).
            val bitmapState = androidx.compose.runtime.produceState<android.graphics.Bitmap?>(null, path) {
                val decoded = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { decodeSampledImage(path) }
                // The bubble left composition while decoding: nothing will ever draw this bitmap.
                val alive = kotlin.coroutines.coroutineContext[kotlinx.coroutines.Job]?.isActive ?: true
                if (alive) value = decoded else decoded?.recycle()
            }
            val bitmap = bitmapState.value
            // This bubble owns the decoded picture. When it leaves composition or the path changes, the
            // bitmap is retired (recycled after any draw lease ends) instead of waiting for GC.
            androidx.compose.runtime.DisposableEffect(bitmap) {
                onDispose { bitmap?.let { com.faris.island.util.BitmapRelease.retire(it, "ai_image") { false } } }
            }
            if (bitmap != null) {
                Spacer(Modifier.height(6.dp))
                androidx.compose.foundation.Image(
                    painter = rememberSafeBitmapPainter(bitmap),
                    contentDescription = com.faris.island.core.Lang.t("Gambar yang dibuat asisten"),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp)
                        .clip(RoundedCornerShape(14.dp))
                )
                Text(
                    "Simpan ke galeri",
                    color = NeonCyan,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .padding(top = 4.dp)
                        .clickable {
                            val ok = ImageGallery.save(context, path)
                            Toast.makeText(
                                context,
                                if (ok) "Gambar disimpan ke galeri" else "Gagal menyimpan gambar",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                )
            }
        }
        if (message.attachmentNames.isNotEmpty()) {
            Spacer(Modifier.height(4.dp))
            Text(
                message.attachmentNames.joinToString(", "),
                color = AiSub,
                fontSize = 10.sp,
                maxLines = 2
            )
        }
        if (message.files.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            message.files.forEach { f ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .padding(bottom = 4.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Ui.IconBg)
                        .clickable {
                            val msg = AiSession.saveDownloadable(context.applicationContext, f)
                            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                        }
                        .padding(horizontal = 8.dp, vertical = 5.dp)
                ) {
                    Icon(Icons.Rounded.Attachment, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(13.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Simpan ${f.name}", color = NeonCyan, fontSize = 11.sp, maxLines = 1)
                }
            }
            if (message.files.size > 1) {
                Text(
                    "Simpan semua ke Download (ZIP)",
                    color = NeonViolet,
                    fontSize = 11.sp,
                    modifier = Modifier
                        .clickable {
                            exportScope.launch {
                                val msg = AiSession.saveAsZip(context.applicationContext, message.files)
                                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                            }
                        }
                        .padding(top = 2.dp, bottom = 2.dp)
                )
            }
        }

        if (actionsOpen && !editing) {
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.End) {
                Text(
                    "Ubah", color = NeonViolet,
                    modifier = Modifier.clickable { editing = true; actionsOpen = false }.padding(horizontal = 10.dp, vertical = 6.dp)
                )
                Text(
                    com.faris.island.core.Lang.t("Hapus"), color = Color(0xFFFF6B6B),
                    modifier = Modifier.clickable {
                        AiSession.deleteMessage(context, message.id)
                        actionsOpen = false
                    }.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
        if (editing) {
            BasicTextField(
                value = draft,
                onValueChange = { draft = it },
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Text(
                    com.faris.island.core.Lang.t("Batal"),
                    modifier = Modifier.clickable { draft = message.text; editing = false }.padding(10.dp)
                )
                Text(
                    com.faris.island.core.Lang.t("Simpan"), color = NeonViolet,
                    modifier = Modifier.clickable {
                        AiSession.editMessage(context, message.id, draft)
                        editing = false
                    }.padding(10.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Bubble(
    text: String,
    isUser: Boolean,
    streaming: Boolean,
    isError: Boolean = false,
    onCopy: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val bg = when {
        isUser -> Ui.Primary
        isError -> Color(0xFF3B2025)
        else -> NeonSurface2
    }
    val ink = if (isUser) Ui.OnPrimary else if (isError) Tile.Red else AiInk
    // Normalize assistant output only; user text and code-like error payloads remain untouched.
    val displayText = remember(text, isUser, isError) {
        if (!isUser && !isError) com.faris.island.ai.AssistantTextFormatter.format(text) else text
    }
    // Markdown links ("[Baca Sumber](url)") become short tappable labels; long URLs stay hidden.
    val annotated = remember(displayText, streaming) {
        buildLinkedText(if (streaming) "$displayText ▍" else displayText) { url -> openSourceUrl(context, url) }
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Bottom
    ) {
        Box(
            Modifier
                .weight(1f, fill = false)
                .clip(
                    RoundedCornerShape(
                        topStart = 12.dp,
                        topEnd = 12.dp,
                        bottomStart = if (isUser) 12.dp else 4.dp,
                        bottomEnd = if (isUser) 4.dp else 12.dp
                    )
                )
                .background(bg)
                .then(
                    if (!isUser && !isError) Modifier.border(
                        1.dp,
                        NeonBorder.copy(alpha = 0.7f),
                        RoundedCornerShape(
                            topStart = 12.dp,
                            topEnd = 12.dp,
                            bottomStart = 4.dp,
                            bottomEnd = 12.dp
                        )
                    ) else Modifier
                )
                .padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            // Word-by-word selection: long-press a word, drag the handles, copy exactly that part.
            // Not while streaming, because the text changes on every chunk. The copy icon beside the
            // bubble still copies the whole message.
            val messageText: @Composable () -> Unit = {
                if (annotated != null) {
                    Text(
                        annotated,
                        color = ink,
                        fontSize = if (isUser || isError) 13.sp else 15.sp,
                        lineHeight = if (isUser || isError) 17.sp else 23.sp,
                        fontFamily = if (isUser || isError) null else FontFamily.Serif
                    )
                } else {
                    Text(
                        if (streaming) "$displayText ▍" else displayText,
                        color = ink,
                        fontSize = if (isUser || isError) 13.sp else 15.sp,
                        lineHeight = if (isUser || isError) 17.sp else 23.sp,
                        fontFamily = if (isUser || isError) null else FontFamily.Serif
                    )
                }
            }
            if (streaming) messageText() else SelectionContainer { messageText() }
        }
        if (onCopy != null && !streaming && text.isNotBlank()) {
            Spacer(Modifier.width(4.dp))
            Icon(
                Icons.Rounded.ContentCopy,
                contentDescription = com.faris.island.core.Lang.t("Salin"),
                tint = AiSub,
                modifier = Modifier
                    .size(16.dp)
                    .clickable { onCopy() }
            )
            Spacer(Modifier.width(10.dp))
            Icon(
                Icons.Rounded.TextFields,
                contentDescription = com.faris.island.core.Lang.t("Pilih kata"),
                tint = AiSub,
                modifier = Modifier
                    .size(16.dp)
                    .clickable {
                        IslandBus.setAiTyping(true)
                        AiTextSelectActivity.open(context, text)
                    }
            )
        }
    }
}

/** One tap on "Baca Sumber" opens the publisher page; only https links pass. */
private fun openSourceUrl(context: Context, url: String) {
    if (!url.startsWith("https://")) return
    runCatching {
        context.applicationContext.startActivity(
            android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))
                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }.onFailure {
        Toast.makeText(context, "Tidak ada browser untuk membuka sumber.", Toast.LENGTH_SHORT).show()
    }
}

/**
 * Turns `[label](url)` markdown into a styled tappable span. Returns null when the text has no
 * links, so ordinary messages keep the exact previous rendering path (and its long-press copy).
 */
private fun buildLinkedText(text: String, onOpen: (String) -> Unit): AnnotatedString? {
    if (!text.contains("[")) return null
    val link = Regex("""\[([^\]]+)]\((https?://[^)\s]+)\)""")
    val matches = link.findAll(text).toList()
    if (matches.isEmpty()) return null
    val linkStyle = TextLinkStyles(SpanStyle(color = NeonCyan, fontWeight = FontWeight.SemiBold))
    return buildAnnotatedString {
        var cursor = 0
        for (m in matches) {
            append(text.substring(cursor, m.range.first))
            val url = m.groupValues[2]
            // A real link annotation: a tap opens it, and the text around it stays selectable.
            withLink(LinkAnnotation.Url(url, linkStyle, LinkInteractionListener { onOpen(url) })) {
                append(m.groupValues[1])
            }
            cursor = m.range.last + 1
        }
        append(text.substring(cursor))
    }
}

/** Separates the "Langkah n: ..." lines of a reply from the rest of its text. */
private fun splitSteps(text: String): Pair<List<String>, String> {
    val lines = text.lines()
    val steps = lines.filter { it.startsWith("Langkah ") }
    val body = lines.filterNot { it.startsWith("Langkah ") }.joinToString("\n").trim()
    return steps to body
}

/**
 * STAGE224: teks status diterjemahkan 1:1 dari event pekerjaan yang sebenarnya
 * (AiSession.Status), bukan dari timer atau kesan palsu "AI sedang berpikir".
 */
private fun statusLabel(status: AiSession.Status): String = when (status) {
    AiSession.Status.PREPARING -> "Menyiapkan pesan"
    AiSession.Status.READING_SCREEN -> "Membaca layar"
    AiSession.Status.UNDERSTANDING -> "Memahami perintah"
    AiSession.Status.CONNECTING -> "Menghubungkan ke provider"
    AiSession.Status.THINKING -> "AI sedang berpikir"
    AiSession.Status.FETCHING -> "Mengambil informasi"
    AiSession.Status.EXECUTING -> "Menjalankan tindakan"
    AiSession.Status.STREAMING -> "Menghasilkan jawaban"
    AiSession.Status.IDLE -> ""
}

/**
 * Jejak langkah: one vertical thread through the steps. STAGE 72: the active dot no longer
 * breathes (the user asked indicator animations to be removed) — a calm solid dot marks the
 * active step; done/failed dots keep their colors.
 */
@Composable
private fun StepTrail(steps: List<StepTrailModel.Step>) {
    val ember = Color(0xFFFF8A65)
    Column(Modifier.fillMaxWidth().padding(start = 4.dp)) {
        steps.forEachIndexed { i, step ->
            val failed = step.state == StepTrailModel.State.FAILED
            Row(verticalAlignment = Alignment.Top) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(14.dp)) {
                    val active = step.state == StepTrailModel.State.ACTIVE
                    val dotColor = if (failed) ember else NeonCyan
                    Box(
                        Modifier
                            .size(9.dp)
                            .drawBehind {
                                if (active) {
                                    // Static emphasis: solid core plus one constant soft ring.
                                    drawCircle(dotColor.copy(alpha = 0.28f), radius = size.minDimension / 2f * 1.9f)
                                }
                                drawCircle(dotColor, radius = size.minDimension / 2f)
                            }
                    )
                    if (i < steps.lastIndex) {
                        Box(Modifier.width(1.5.dp).height(18.dp).background(NeonCyan.copy(alpha = 0.30f)))
                    }
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    step.text,
                    color = if (failed) ember else AiInk,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    modifier = Modifier.padding(bottom = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun HintBubble(text: String, animateIn: Boolean = false) {
    Text(
        text,
        color = AiSub,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        textAlign = TextAlign.Start,
        modifier = Modifier
            .enterOnce(key = "hint", enabled = animateIn, distanceDp = 10f)
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(NeonSurface2)
            .padding(horizontal = 10.dp, vertical = 8.dp)
    )
}

/**
 * Neon header: robotic core cell (static glow), monospace identity, live status dot and the
 * close button with its own jelly press. STAGE 72: the breathing pulse is removed per the
 * user's request — the core keeps a constant glow and the indicator dot is a plain solid dot
 * with no halo animation at all.
 */
@Composable
private fun AiHeader(
    busy: Boolean,
    modelName: String,
    onCollapse: () -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(20.dp)
                .drawBehind {
                    // Constant glow: the same pooled light the breathing version peaked at.
                    drawCircle(NeonCyan.copy(alpha = 0.20f), radius = size.width / 2f)
                    drawCircle(NeonCyan.copy(alpha = 0.16f), radius = size.width * 0.36f)
                    drawCircle(NeonCyan, radius = size.width * 0.21f)
                }
        )
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "ASISTEN AI",
                    color = AiInk,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 1.6.sp
                )
                Spacer(Modifier.width(8.dp))
                // Penanda status fitur: AI masih eksperimental (dipaparkan juga di pengaturan).
                Text(
                    "EKSPERIMENTAL",
                    color = NeonViolet,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 0.7.sp,
                    maxLines = 1,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(NeonViolet.copy(alpha = 0.14f))
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                // STAGE169: the status dot cross-fades between SIAP (green) and MEMPROSES (magenta).
                val dotColor by animateColorAsState(if (busy) NeonMagenta else NeonGreen, tween(240), label = "aiStatusDot")
                Box(
                    Modifier
                        .size(5.dp)
                        .drawBehind {
                            // Indicator: no breathing, no halo — just the solid status dot.
                            drawCircle(dotColor, radius = size.minDimension / 2f)
                        }
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    if (busy) "MEMPROSES" else modelName.ifBlank { "SIAP" },
                    color = AiSub,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1
                )
            }
        }
        val closeSource = remember { MutableInteractionSource() }
        Box(
            Modifier
                .size(30.dp)
                .pressScaleWith(closeSource, pressedScale = 0.88f)
                .pressHalo(closeSource, NeonCyan)
                .clip(RoundedCornerShape(10.dp))
                .background(NeonSurface2)
                .border(1.dp, NeonBorder.copy(alpha = 0.8f), RoundedCornerShape(10.dp))
                .clickable(interactionSource = closeSource, indication = null) { onCollapse() },
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.Close, "Tutup", tint = AiInk, modifier = Modifier.size(16.dp))
        }
    }
}

/**
 * One UI-style fluid wave divider under the header: two slow sine layers (cyan over violet).
 * Static: the wave is drawn at a fixed phase with no clock, so it costs nothing per frame.
 * Drawn strictly inside its own 12dp lane.
 */
@Composable
private fun NeonWaveDivider() {
    val phase = 0f
    // One reusable Path for both sine layers: drawing used to allocate two Path objects
    // per frame (120 short-lived objects per minute at the 30 Hz tick) that the GC had
    // to collect while the panel is open. reset() rebuilds the same geometry for free.
    val wavePath = remember { Path() }
    Box(
        Modifier
            .fillMaxWidth()
            .height(12.dp)
            .drawBehind {
                val midY = size.height / 2f
                drawSine(wavePath, midY, size.height * 0.30f, size.width / 1.6f, phase * 2f * PI.toFloat(), NeonCyan, 0.32f, 1.6.dp.toPx())
                drawSine(wavePath, midY, size.height * 0.42f, size.width / 2.3f, (phase * 1.35f + 0.4f) * 2f * PI.toFloat(), NeonViolet, 0.22f, 1.1.dp.toPx())
            }
    )
}

private fun DrawScope.drawSine(
    path: Path,
    midY: Float,
    amp: Float,
    lambda: Float,
    phase: Float,
    color: Color,
    alpha: Float,
    strokePx: Float
) {
    path.reset()
    val step = (size.width / 60f).coerceAtLeast(4f)
    var x = 0f
    path.moveTo(0f, midY + amp * sin(2f * PI.toFloat() * x / lambda + phase))
    while (x < size.width) {
        x = (x + step).coerceAtMost(size.width)
        path.lineTo(x, midY + amp * sin(2f * PI.toFloat() * x / lambda + phase))
    }
    drawPath(path, color.copy(alpha = alpha), style = Stroke(width = strokePx, cap = StrokeCap.Round))
}

/**
 * STAGE 144: the entire neon card chrome in ONE draw node: opaque gradient substrate, the two
 * edge glows pooled inside the corners, and a 1 dp cyan->violet rim. Brushes are built once per
 * size (drawWithCache); nothing is allocated per frame, no offscreen layer, no shader blur, and
 * everything stays inside the clipped rounded bounds (so it can never overhang the shrinking card).
 */
private fun Modifier.aiNeonChrome(cornerDp: Int): Modifier {
    return this.drawWithCache {
        val corner = CornerRadius(cornerDp.dp.toPx())
        val base = Brush.verticalGradient(listOf(NeonBgTop, NeonBgDeep), startY = 0f, endY = size.height)
        val topGlow = Brush.verticalGradient(
            listOf(NeonCyan.copy(alpha = 0.16f), Color.Transparent),
            startY = 0f,
            endY = size.height * 0.14f
        )
        val bottomGlow = Brush.verticalGradient(
            listOf(Color.Transparent, NeonViolet.copy(alpha = 0.12f)),
            startY = size.height * 0.86f,
            endY = size.height
        )
        val rim = Brush.horizontalGradient(
            listOf(NeonCyan.copy(alpha = 0.55f), NeonViolet.copy(alpha = 0.55f)),
            startX = 0f,
            endX = size.width
        )
        val rimStroke = Stroke(width = 1.dp.toPx())
        val half = rimStroke.width / 2f
        onDrawBehind {
            drawRect(base)
            drawRoundRect(brush = topGlow, cornerRadius = corner)
            drawRoundRect(brush = bottomGlow, cornerRadius = corner)
            drawRoundRect(
                brush = rim,
                topLeft = Offset(half, half),
                size = Size(size.width - rimStroke.width, size.height - rimStroke.width),
                cornerRadius = CornerRadius((corner.x - half).coerceAtLeast(0f)),
                style = rimStroke
            )
        }
    }
}

/** Busy line: text plus three static neon dots (STAGE 72: the pulse is gone, glow stays). */
@Composable
private fun BusyLine(text: String, reduceMotion: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        NeonTypingDots()
        Spacer(Modifier.width(8.dp))
        Text(
            "$text…",
            color = AiSub,
            fontSize = 13.sp,
            lineHeight = 17.sp,
            fontFamily = FontFamily.Serif
        )
    }
}

/** Three neon dots with a constant soft glow (no breathing clock — indicator stays calm). */
@Composable
private fun NeonTypingDots() {
    Box(
        Modifier
            .size(width = 30.dp, height = 10.dp)
            .drawBehind {
                val r = 2.2.dp.toPx()
                val gap = 9.dp.toPx()
                repeat(3) { i ->
                    drawCircle(
                        NeonCyan.copy(alpha = 0.28f),
                        radius = r * 1.9f,
                        center = Offset(r + i * gap, size.height / 2f)
                    )
                    drawCircle(
                        NeonCyan,
                        radius = r,
                        center = Offset(r + i * gap, size.height / 2f)
                    )
                }
            }
    )
}

/**
 * Decodes a generated picture at a screen-sized resolution in RGB_565. Full-size ARGB decoding of a
 * model image costs many megabytes per bubble, and every bubble that has been composed keeps its copy.
 */
private fun decodeSampledImage(path: String, maxEdge: Int = 720): android.graphics.Bitmap? {
    val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
    android.graphics.BitmapFactory.decodeFile(path, bounds)
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxEdge) sample *= 2
    val opts = android.graphics.BitmapFactory.Options().apply {
        inSampleSize = sample
        inPreferredConfig = android.graphics.Bitmap.Config.RGB_565
    }
    return android.graphics.BitmapFactory.decodeFile(path, opts)
}

/** Minimum gap between two visible updates of the streaming text. */
private const val STREAM_FRAME_MS = 120L

/**
 * Conflated throttle for a fast-changing text. The latest value is always shown after at most one
 * frame gap, and nothing ticks while the text is unchanged. The collector lives with the composition,
 * so it stops when the panel leaves composition.
 */
@Composable
private fun rememberThrottledText(source: String): String {
    val latest = rememberUpdatedState(source)
    val shown = remember { mutableStateOf(source) }
    LaunchedEffect(Unit) {
        snapshotFlow { latest.value }
            .conflate()
            .collect { value ->
                shown.value = value
                delay(STREAM_FRAME_MS)
            }
    }
    return shown.value
}
