@file:OptIn(ExperimentalFoundationApi::class)
package com.emoncamera.app

import android.content.ActivityNotFoundException
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.view.HapticFeedbackConstants
import android.view.Surface
import android.view.TextureView
import android.net.Uri
import android.provider.MediaStore
import android.widget.MediaController
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.foundation.ExperimentalFoundationApi

private val Yellow = Color(0xFFFFD60A)
private val Red = Color(0xFFFF453A)

// ======================================================================= data
data class MediaItem(
    val uri: Uri,
    val isVideo: Boolean,
    /** true = Motion Photo (foto + klip menempel di satu file JPEG) */
    val isLive: Boolean,
    val stem: String,
    val date: Long
)

object MediaRepo {
    /** Baca semua foto/video hasil EmonCamera. Nama berawalan LIVE_ = Motion Photo. */
    fun load(context: Context): List<MediaItem> {
        val cr = context.contentResolver
        val out = mutableListOf<MediaItem>()
        try {
            cr.query(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DISPLAY_NAME, MediaStore.MediaColumns.DATE_ADDED),
                "${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?", arrayOf("Pictures/EmonCamera%"),
                "${MediaStore.MediaColumns.DATE_ADDED} DESC"
            )?.use { c ->
                while (c.moveToNext()) {
                    val uri = ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, c.getLong(0))
                    val stem = c.getString(1).substringBeforeLast('.')
                    out += MediaItem(uri, false, stem.startsWith("LIVE_"), stem, c.getLong(2) * 1000)
                }
            }
            cr.query(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DISPLAY_NAME, MediaStore.MediaColumns.DATE_ADDED),
                "${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?", arrayOf("Movies/EmonCamera%"),
                "${MediaStore.MediaColumns.DATE_ADDED} DESC"
            )?.use { c ->
                while (c.moveToNext()) {
                    val uri = ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, c.getLong(0))
                    val stem = c.getString(1).substringBeforeLast('.')
                    out += MediaItem(uri, true, false, stem, c.getLong(2) * 1000)
                }
            }
        } catch (e: Exception) { /* abaikan, tampilkan yang sudah terbaca */ }
        return out.sortedByDescending { it.date }
    }

    /**
     * Cari foto yang sebenarnya Motion Photo walau namanya tidak berawalan LIVE_
     * (mis. file diganti nama atau disalin). Deteksi memakai isi file (XMP), bukan nama.
     */
    fun findHiddenLive(context: Context, list: List<MediaItem>): Set<Uri> {
        val found = mutableSetOf<Uri>()
        for (it in list) {
            if (!it.isVideo && !it.isLive && MotionPhoto.clipLength(context, it.uri) != null) found += it.uri
        }
        return found
    }
}

private fun fmtDate(ms: Long) = SimpleDateFormat("d MMM yyyy, HH:mm", Locale("id", "ID")).format(Date(ms))

private val FILTERS = listOf("Semua", "Live", "Foto", "Video")

// ======================================================================= layar galeri
@Composable
fun GalleryScreen(engine: CameraEngine, onClose: () -> Unit) {
    val context = LocalContext.current
    var items by remember { mutableStateOf<List<MediaItem>?>(null) }
    var selected by remember { mutableStateOf<Int?>(null) }
    var filter by remember { mutableIntStateOf(0) }
    var reloadTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(reloadTick) {
        val l = withContext(Dispatchers.IO) { MediaRepo.load(context) }
        items = l
        if (l.isNotEmpty()) selected = 0
        // koreksi di latar belakang: foto yang isinya Motion Photo ditandai Live
        val hidden = withContext(Dispatchers.IO) { MediaRepo.findHiddenLive(context, l) }
        if (hidden.isNotEmpty()) items = items?.map { if (it.uri in hidden) it.copy(isLive = true) else it }
    }
    BackHandler { if (selected != null) selected = null else onClose() }

    Box(Modifier.fillMaxSize().background(BrandBg)) {
        val all = items
        val list = all?.filter {
            when (filter) {
                1 -> it.isLive
                2 -> !it.isLive && !it.isVideo
                3 -> it.isVideo
                else -> true
            }
        }
        val sel = selected
        when {
            list == null || all == null -> Text(
                "Memuat…", color = Color.White.copy(0.7f), modifier = Modifier.align(Alignment.Center)
            )
            sel != null && list.isNotEmpty() -> Detail(
                engine, list, sel,
                onBack = { selected = null },
                onEdited = { filter = 0; reloadTick++ },
                onDelete = { item ->
                    val ok = try {
                        context.contentResolver.delete(item.uri, null, null)
                        true
                    } catch (e: Exception) { false }
                    if (ok) {
                        MotionPhoto.clipFile(context, item.stem).delete()
                        MotionPhoto.stillFile(context, item.stem).delete()
                        val newAll = all.filter { it.uri != item.uri }
                        items = newAll
                        if (list.size <= 1) selected = null
                    } else engine.message = "Tidak bisa menghapus file ini"
                }
            )
            else -> Grid(
                engine, all, list, filter,
                onFilter = { filter = it },
                onClose = onClose,
                onOpen = { selected = it }
            )
        }
    }
}

@Composable
private fun Grid(
    engine: CameraEngine,
    all: List<MediaItem>,
    list: List<MediaItem>,
    filter: Int,
    onFilter: (Int) -> Unit,
    onClose: () -> Unit,
    onOpen: (Int) -> Unit
) {
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Row(
            Modifier.padding(20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            GlassButton(onClick = onClose) { Text("‹", color = Color.White, fontSize = 28.sp) }
            Text("Galeri", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            Text("${all.size} item", color = Color.White.copy(0.55f), fontSize = 13.sp)
        }
        Row(
            Modifier.padding(start = 20.dp, end = 20.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FILTERS.forEachIndexed { i, label ->
                val sel = filter == i
                Box(
                    Modifier.clip(RoundedCornerShape(50))
                        .background(if (sel) Color.White.copy(0.28f) else Color.White.copy(0.08f))
                        .clickable { onFilter(i) }
                        .padding(horizontal = 16.dp, vertical = 7.dp)
                ) {
                    Text(label, color = if (sel) Yellow else Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }
        }
        if (list.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    if (all.isEmpty()) "Belum ada foto atau video.\nAmbil gambar pertamamu!"
                    else "Tidak ada item di kategori ini.",
                    color = Color.White.copy(0.6f), textAlign = TextAlign.Center
                )
            }
        } else {
            LazyVerticalGrid(
                GridCells.Fixed(3),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(list.size) { i -> Thumb(engine, list[i]) { onOpen(i) } }
            }
        }
    }
}

@Composable
private fun Thumb(engine: CameraEngine, item: MediaItem, onClick: () -> Unit) {
    val bmp by produceState<Bitmap?>(null, item.uri) {
        value = withContext(Dispatchers.IO) { engine.thumbnail(item.uri, 320) }
    }
    Box(
        Modifier.aspectRatio(1f).clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(0.08f)).clickable(onClick = onClick)
    ) {
        bmp?.let { Image(it.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
        if (item.isLive || item.isVideo) {
            Box(
                Modifier.align(Alignment.BottomStart).padding(6.dp)
                    .liquidGlass(RoundedCornerShape(50), 1.2f).padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    if (item.isVideo) "▶ VIDEO" else "LIVE",
                    color = if (item.isVideo) Color.White else Yellow,
                    fontSize = 10.sp, fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

// ======================================================================= detail (geser kiri/kanan)
@Composable
private fun Detail(
    engine: CameraEngine,
    list: List<MediaItem>,
    startIndex: Int,
    onBack: () -> Unit,
    onEdited: () -> Unit,
    onDelete: (MediaItem) -> Unit
) {
    var editing by remember { mutableStateOf(false) }
    val pager = rememberPagerState(initialPage = startIndex.coerceIn(0, list.lastIndex)) { list.size }
    var confirm by remember { mutableStateOf(false) }
    var sharing by remember { mutableStateOf(false) }
    val current = list.getOrNull(pager.currentPage)

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        HorizontalPager(pager, Modifier.fillMaxSize(), key = { list[it].uri.toString() }) { page ->
            MediaPage(engine, list[page], isCurrent = pager.currentPage == page)
        }

        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(20.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlassButton(onClick = onBack) { Text("‹", color = Color.White, fontSize = 28.sp) }
            if (current != null) {
                Box(Modifier.liquidGlass().padding(horizontal = 14.dp, vertical = 8.dp)) {
                    Text(fmtDate(current.date), color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (current != null && !current.isVideo && !current.isLive) {
                    GlassButton(onClick = { editing = true }) {
                        Icon(Icons.Rounded.BlurOn, null, tint = Color.White)
                    }
                }
                GlassButton(onClick = { if (current != null) sharing = true }) {
                    Icon(Icons.Rounded.Share, null, tint = Color.White)
                }
                GlassButton(onClick = { confirm = true }) { Icon(Icons.Rounded.Delete, null, tint = Red) }
            }
        }

        if (sharing && current != null) {
            ShareSheet(engine, current) { sharing = false }
        }

        if (editing && current != null) {
            BlurEditor(
                engine, current,
                onClose = { editing = false },
                onSaved = { editing = false; onEdited() }
            )
        }

        if (confirm && current != null) {
            Box(
                Modifier.fillMaxSize().background(Color.Black.copy(0.55f)).clickable { confirm = false },
                contentAlignment = Alignment.Center
            ) {
                Column(
                    Modifier.padding(32.dp).liquidGlass(RoundedCornerShape(28.dp), 1.3f).padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text("Hapus item ini?", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    if (current.isLive)
                        Text("Foto beserta klip Live-nya akan terhapus.", color = Color.White.copy(0.7f), fontSize = 13.sp, textAlign = TextAlign.Center)
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(
                            Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(0.15f))
                                .clickable { confirm = false }.padding(horizontal = 24.dp, vertical = 11.dp)
                        ) { Text("Batal", color = Color.White, fontWeight = FontWeight.SemiBold) }
                        Box(
                            Modifier.clip(RoundedCornerShape(50)).background(Red.copy(0.85f))
                                .clickable { confirm = false; onDelete(current) }.padding(horizontal = 24.dp, vertical = 11.dp)
                        ) { Text("Hapus", color = Color.White, fontWeight = FontWeight.Bold) }
                    }
                }
            }
        }
    }
}

@Composable
private fun MediaPage(engine: CameraEngine, item: MediaItem, isCurrent: Boolean) {
    val context = LocalContext.current
    val view = LocalView.current
    var holding by remember { mutableStateOf(false) }
    var auto by remember { mutableStateOf(false) }

    val bmp by produceState<Bitmap?>(null, item.uri) {
        value = withContext(Dispatchers.IO) {
            if (item.isVideo) engine.thumbnail(item.uri, 1024) else engine.decode(item.uri, if (item.stem.startsWith("PANO_")) 1 else 2)
        }
    }
    // status Live dicek dari ISI file, jadi tetap Live walau namanya berubah
    val live by produceState(item.isLive, item.uri, item.isLive) {
        value = item.isLive ||
            (!item.isVideo && withContext(Dispatchers.IO) { MotionPhoto.clipLength(context, item.uri) != null })
    }

    // klip Live diekstrak dari file Motion Photo ke cache supaya bisa diputar
    val clip by produceState<File?>(null, item.uri, live) {
        value = if (live) withContext(Dispatchers.IO) {
            MotionPhoto.extractClip(context, item.uri, item.stem)
        } else null
    }

    // putar otomatis sekali saat Live dibuka (bisa dimatikan di Pengaturan)
    LaunchedEffect(isCurrent, clip) {
        if (isCurrent && clip != null && engine.settings.liveAutoPlay) {
            delay(350)
            auto = true
        }
    }

    val c = clip
    // pemutar Live: foto -> (crossfade) -> klip -> (crossfade) -> foto, seperti Live Photo iPhone
    val wantPlay = isCurrent && c != null && (holding || auto)
    var show by remember { mutableStateOf(false) }
    var ready by remember { mutableStateOf(false) }
    LaunchedEffect(wantPlay) {
        if (wantPlay) { ready = false; show = true }
        else { ready = false; delay(260); show = false }
    }
    val playerAlpha by animateFloatAsState(
        if (ready && wantPlay) 1f else 0f,
        tween(if (ready && wantPlay) 140 else 240), label = "live-alpha"
    )

    Box(
        Modifier.fillMaxSize().pointerInput(item.uri, live) {
            if (live) {
                detectTapGestures(onPress = {
                    holding = true
                    view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                    tryAwaitRelease()
                    holding = false
                })
            }
        },
        contentAlignment = Alignment.Center
    ) {
        val b = bmp
        if (item.isVideo) {
            b?.let { Image(it.asImageBitmap(), null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize()) }
            if (isCurrent) Player(item.uri, controls = true)
        } else if (live && b != null) {
            // foto dan klip berbagi satu bingkai berukuran sama supaya peralihannya mulus
            Box(Modifier.aspectRatio(b.width.toFloat() / b.height.toFloat())) {
                Image(b.asImageBitmap(), null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
                if (show && c != null && isCurrent) {
                    LivePlayer(c, playerAlpha, onFirstFrame = { ready = true }, onDone = { auto = false })
                }
            }
        } else if (b != null && b.width.toFloat() / b.height > 2.2f) {
            // panorama: tinggi 70% layar, geser ke samping untuk melihat seluruhnya
            val ratio = b.width.toFloat() / b.height
            Box(
                Modifier.fillMaxSize().horizontalScroll(rememberScrollState()),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    b.asImageBitmap(), null, contentScale = ContentScale.FillHeight,
                    modifier = Modifier.fillMaxHeight(0.7f).aspectRatio(ratio)
                )
            }
        } else {
            b?.let { Image(it.asImageBitmap(), null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize()) }
        }

        if (live) {
            Box(
                Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 28.dp)
                    .liquidGlass().padding(horizontal = 16.dp, vertical = 9.dp)
            ) {
                Text(
                    if (clip == null) "LIVE • menyiapkan klip…" else "LIVE • tahan layar untuk memutar",
                    color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

/**
 * Pemutar klip Live berbasis TextureView (bisa diberi transparansi, jadi crossfade dengan foto mulus).
 * Mulai memudar masuk setelah frame pertama benar-benar tampil, sehingga tidak ada kedip hitam.
 */
@Composable
private fun LivePlayer(file: File, alpha: Float, onFirstFrame: () -> Unit, onDone: () -> Unit) {
    val holder = remember { arrayOfNulls<MediaPlayer>(1) }
    val surfaceHolder = remember { arrayOfNulls<Surface>(1) }
    val firstFrame by rememberUpdatedState(onFirstFrame)
    val done by rememberUpdatedState(onDone)

    DisposableEffect(Unit) {
        onDispose {
            try { holder[0]?.release() } catch (e: Exception) { }
            try { surfaceHolder[0]?.release() } catch (e: Exception) { }
            holder[0] = null
            surfaceHolder[0] = null
        }
    }

    AndroidView(
        factory = { ctx ->
            TextureView(ctx).apply {
                val tv = this
                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) {
                        try {
                            val surface = Surface(st)
                            surfaceHolder[0] = surface
                            val mp = MediaPlayer()
                            holder[0] = mp
                            mp.setSurface(surface)
                            mp.setDataSource(file.absolutePath)
                            mp.isLooping = false
                            mp.setOnVideoSizeChangedListener { _, vw, vh -> fitCrop(tv, vw, vh) }
                            mp.setOnInfoListener { _, what, _ ->
                                if (what == MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START) firstFrame()
                                false
                            }
                            mp.setOnCompletionListener { done() }
                            mp.setOnErrorListener { _, _, _ -> done(); true }
                            mp.setOnPreparedListener { it.start() }
                            mp.prepareAsync()
                        } catch (e: Exception) { done() }
                    }
                    override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) {}
                    override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean = true
                    override fun onSurfaceTextureUpdated(st: SurfaceTexture) {}
                }
            }
        },
        modifier = Modifier.fillMaxSize().graphicsLayer { this.alpha = alpha }
    )
}

/** Skala video agar mengisi bingkai tanpa gepeng (center-crop), bila rasio klip sedikit beda dari foto. */
private fun fitCrop(v: TextureView, vw: Int, vh: Int) {
    val w = v.width.toFloat()
    val h = v.height.toFloat()
    if (w <= 0f || h <= 0f || vw <= 0 || vh <= 0) return
    val va = vw.toFloat() / vh
    val ta = w / h
    val sx: Float
    val sy: Float
    if (va > ta) { sx = 1f; sy = ta / va } else { sx = va / ta; sy = 1f }
    val k = 1f / minOf(sx, sy)
    val m = Matrix()
    m.setScale(sx * k, sy * k, w / 2f, h / 2f)
    v.setTransform(m)
}

@Composable
private fun Player(uri: Uri, controls: Boolean, onDone: () -> Unit = {}) {
    AndroidView(
        factory = { ctx ->
            VideoView(ctx).apply {
                setVideoURI(uri)
                if (controls) setMediaController(MediaController(ctx).also { it.setAnchorView(this) })
                setOnPreparedListener { it.start() }
                setOnCompletionListener { onDone() }
            }
        },
        modifier = Modifier.fillMaxSize()
    )
}

// ======================================================================= bagikan
private val TIKTOK = listOf("com.ss.android.ugc.trill", "com.zhiliaoapp.musically")
private val INSTAGRAM = listOf("com.instagram.android")
private val WHATSAPP = listOf("com.whatsapp")

@Composable
private fun ShareSheet(engine: CameraEngine, item: MediaItem, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // 0 = video MP4, 1 = foto biasa, 2 = Live (Motion Photo)
    var kind by remember { mutableIntStateOf(if (item.isLive) 0 else 1) }
    var working by remember { mutableStateOf(false) }

    fun go(packages: List<String>?, appName: String) {
        if (working) return
        working = true
        scope.launch {
            val prepared = withContext(Dispatchers.IO) { prepareShare(context, item, kind) }
            working = false
            if (prepared == null) {
                engine.message = "Gagal menyiapkan file untuk dibagikan"
            } else {
                val ok = launchShare(context, prepared.first, prepared.second, packages)
                if (ok) onDismiss() else engine.message = "$appName belum terpasang"
            }
        }
    }

    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(0.55f)).clickable { onDismiss() },
        contentAlignment = Alignment.BottomCenter
    ) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(14.dp)
                .liquidGlass(RoundedCornerShape(30.dp), 1.4f)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text("Bagikan", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)

            if (item.isLive) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Video MP4" to 0, "Foto" to 1, "Live" to 2).forEach { (label, k) ->
                        val sel = kind == k
                        Box(
                            Modifier.clip(RoundedCornerShape(50))
                                .background(if (sel) Color.White.copy(0.30f) else Color.White.copy(0.09f))
                                .clickable { kind = k }
                                .padding(horizontal = 18.dp, vertical = 9.dp)
                        ) {
                            Text(label, color = if (sel) Yellow else Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                }
                Text(
                    when (kind) {
                        0 -> "Klip bergerak — terbaik untuk TikTok, Instagram, WhatsApp."
                        1 -> "Foto diam saja, tanpa klip."
                        else -> "Motion Photo — bergerak di Google Foto & galeri yang mendukung."
                    },
                    color = Color.White.copy(0.7f), fontSize = 12.sp, textAlign = TextAlign.Center
                )
            }

            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                AppChip("TT", "TikTok", Brush.linearGradient(listOf(Color(0xFF25F4EE), Color(0xFF111111), Color(0xFFFE2C55)))) {
                    go(TIKTOK, "TikTok")
                }
                AppChip("IG", "Instagram", Brush.linearGradient(listOf(Color(0xFFFEDA75), Color(0xFFFA7E1E), Color(0xFFD62976), Color(0xFF4F5BD5)))) {
                    go(INSTAGRAM, "Instagram")
                }
                AppChip("WA", "WhatsApp", Brush.linearGradient(listOf(Color(0xFF25D366), Color(0xFF128C7E)))) {
                    go(WHATSAPP, "WhatsApp")
                }
                AppChip("•••", "Lainnya", Brush.linearGradient(listOf(Color.White.copy(0.35f), Color.White.copy(0.15f)))) {
                    go(null, "")
                }
            }

            if (item.isLive) {
                Box(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(50))
                        .background(Color.White.copy(0.14f))
                        .clickable {
                            if (working) return@clickable
                            working = true
                            scope.launch {
                                val ok = withContext(Dispatchers.IO) { saveClipToGallery(context, item) }
                                working = false
                                engine.message = if (ok) "Klip tersimpan di Movies/EmonCamera" else "Gagal menyimpan klip"
                                if (ok) onDismiss()
                            }
                        }
                        .padding(vertical = 13.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Simpan klip sebagai video", color = Color.White, fontWeight = FontWeight.SemiBold)
                }
            }

            if (working) Text("Menyiapkan…", color = Color.White.copy(0.7f), fontSize = 12.sp)
        }
    }
}

@Composable
private fun AppChip(letters: String, label: String, brush: Brush, onClick: () -> Unit) {
    Column(
        Modifier.clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            Modifier.size(54.dp).clip(CircleShape).background(brush),
            contentAlignment = Alignment.Center
        ) { Text(letters, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp) }
        Text(label, color = Color.White.copy(0.85f), fontSize = 11.sp)
    }
}

/** Siapkan file + tipe MIME sesuai pilihan. Dipanggil di thread IO. */
private fun prepareShare(context: Context, item: MediaItem, kind: Int): Pair<Uri, String>? {
    if (item.isVideo) return item.uri to "video/mp4"
    if (!item.isLive) return item.uri to "image/jpeg"
    return when (kind) {
        0 -> MotionPhoto.extractClip(context, item.uri, item.stem)?.let { cacheUri(context, it) to "video/mp4" }
        1 -> MotionPhoto.extractStill(context, item.uri, item.stem)?.let { cacheUri(context, it) to "image/jpeg" }
        else -> item.uri to "image/jpeg"
    }
}

private fun cacheUri(context: Context, f: File): Uri =
    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", f)

private fun launchShare(context: Context, uri: Uri, mime: String, packages: List<String>?): Boolean {
    fun send() = Intent(Intent.ACTION_SEND).apply {
        type = mime
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    if (packages == null) {
        return try {
            context.startActivity(Intent.createChooser(send(), "Bagikan").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        } catch (e: Exception) { false }
    }
    for (p in packages) {
        try {
            context.startActivity(send().setPackage(p))
            return true
        } catch (e: ActivityNotFoundException) {
            // coba paket berikutnya
        } catch (e: SecurityException) {
            // coba paket berikutnya
        }
    }
    return false
}

/** Simpan klip Live sebagai video biasa di Movies/EmonCamera. */
private fun saveClipToGallery(context: Context, item: MediaItem): Boolean {
    val clip = MotionPhoto.extractClip(context, item.uri, item.stem) ?: return false
    val cr = context.contentResolver
    val cv = ContentValues().apply {
        put(MediaStore.MediaColumns.DISPLAY_NAME, "CLIP_${item.stem.removePrefix("LIVE_")}.mp4")
        put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
        put(MediaStore.MediaColumns.RELATIVE_PATH, CameraEngine.VIDEO_DIR)
        put(MediaStore.MediaColumns.IS_PENDING, 1)
    }
    val uri = cr.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, cv) ?: return false
    return try {
        val out = cr.openOutputStream(uri) ?: throw IllegalStateException("Tidak bisa menulis file")
        out.use { o -> clip.inputStream().use { it.copyTo(o) } }
        val done = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
        cr.update(uri, done, null, null)
        true
    } catch (e: Exception) {
        cr.delete(uri, null, null)
        false
    }
}
