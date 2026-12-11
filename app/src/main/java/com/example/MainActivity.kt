package com.example

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.PixelCopy
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.overlay.OverlayService
import com.example.overlay.OverlayStateHolder
import com.example.ui.HistoryScreen
import com.example.ui.HomeScreen
import com.example.ui.InAppPreviewState
import com.example.ui.MainViewModel
import com.example.ui.components.FormattedAiResponseText
import com.example.ui.theme.CoralError
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.EmeraldTertiary
import com.example.ui.theme.LayarAITheme
import com.example.ui.theme.ObsidianBackground
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateSurfaceVariant
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before any UI, ViewModels, or Firebase calls
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        setContent {
            LayarAITheme(darkTheme = true) {
                LayarAIApp(
                    onCaptureCurrentWindow = { onBitmapReady ->
                        captureCurrentActivityWindow(onBitmapReady)
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        configureAppCheck(this, intent)
    }

    private fun captureCurrentActivityWindow(onCaptured: (Bitmap?) -> Unit) {
        val rootView = window.decorView.rootView
        val width = rootView.width
        val height = rootView.height
        if (width <= 0 || height <= 0) {
            onCaptured(null)
            return
        }

        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                PixelCopy.request(
                    window,
                    bitmap,
                    { result ->
                        if (result == PixelCopy.SUCCESS) {
                            onCaptured(bitmap)
                        } else {
                            bitmap.recycle()
                            onCaptured(fallbackDrawView(rootView))
                        }
                    },
                    Handler(Looper.getMainLooper())
                )
            } catch (_: Exception) {
                bitmap.recycle()
                onCaptured(fallbackDrawView(rootView))
            }
        } else {
            bitmap.recycle()
            onCaptured(fallbackDrawView(rootView))
        }
    }

    private fun fallbackDrawView(view: android.view.View): Bitmap? {
        return try {
            val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            view.draw(canvas)
            bitmap
        } catch (_: Exception) {
            null
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LayarAIApp(
    onCaptureCurrentWindow: ((Bitmap?) -> Unit) -> Unit,
    viewModel: MainViewModel = viewModel()
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val isServiceRunning by viewModel.isServiceRunning.collectAsStateWithLifecycle()
    val isBubbleHidden by viewModel.isBubbleHidden.collectAsStateWithLifecycle()
    val hasActiveProjection by viewModel.hasActiveProjection.collectAsStateWithLifecycle()
    val isAccessibilityConnected by viewModel.isAccessibilityConnected.collectAsStateWithLifecycle()
    val automationStatus by viewModel.automationStatus.collectAsStateWithLifecycle()
    val statusBannerMessage by viewModel.statusBannerMessage.collectAsStateWithLifecycle()
    val inAppPreviewState by viewModel.inAppPreviewState.collectAsStateWithLifecycle()
    val apiKeyTestState by viewModel.apiKeyTestState.collectAsStateWithLifecycle()

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var showAccessibilityDisclosure by remember { mutableStateOf(false) }
    var hasOverlayPermission by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    var hasNotificationPermission by remember {
        mutableStateOf(checkNotificationPermission(context))
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasOverlayPermission = Settings.canDrawOverlays(context)
                hasNotificationPermission = checkNotificationPermission(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.setCustomBubbleImageFromUri(uri) { success ->
                scope.launch {
                    snackbarHostState.showSnackbar(
                        if (success) {
                            "Gambar gelembung floating berhasil diperbarui."
                        } else {
                            "Gagal memuat gambar yang dipilih."
                        }
                    )
                }
            }
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPermission = granted
        if (!granted) {
            scope.launch {
                snackbarHostState.showSnackbar("Izin notifikasi ditolak; kontrol cepat di notifikasi tidak akan tampil.")
            }
        }
    }

    val projectionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val data = result.data
        if (result.resultCode == Activity.RESULT_OK && data != null) {
            val intent = Intent(context, OverlayService::class.java).apply {
                action = OverlayService.ACTION_START_PROJECTION
                putExtra(OverlayService.EXTRA_RESULT_CODE, result.resultCode)
                putExtra(OverlayService.EXTRA_RESULT_DATA, data)
                putExtra(OverlayService.EXTRA_TRIGGER_CAPTURE, false)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
            OverlayStateHolder.setStatusBannerMessage(null)
            scope.launch {
                snackbarHostState.showSnackbar("Floating AI aktif! Ketuk gelembung mengambang di layar mana pun.")
            }
        } else {
            OverlayStateHolder.setStatusBannerMessage(
                "Izin tangkap layar dibatalkan. Izinkan agar LayarAI bisa membaca layar."
            )
        }
    }

    val openOverlaySettings: () -> Unit = {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    val openAccessibilitySettings: () -> Unit = {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    val requestProjectionFlow: () -> Unit = {
        val manager =
            context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        projectionLauncher.launch(manager.createScreenCaptureIntent())
    }

    val toggleOverlayService: () -> Unit = {
        if (isServiceRunning) {
            val stopIntent = Intent(context, OverlayService::class.java).apply {
                action = OverlayService.ACTION_STOP_SERVICE
            }
            context.startService(stopIntent)
        } else {
            if (!Settings.canDrawOverlays(context)) {
                OverlayStateHolder.setStatusBannerMessage(
                    "Berikan izin 'Tampil di atas aplikasi lain' terlebih dahulu agar gelembung dapat muncul."
                )
                openOverlaySettings()
            } else {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotificationPermission) {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
                requestProjectionFlow()
            }
        }
    }

    val toggleBubbleVisibility: () -> Unit = {
        if (isServiceRunning) {
            val action = if (isBubbleHidden) {
                OverlayService.ACTION_SHOW_BUBBLE
            } else {
                OverlayService.ACTION_HIDE_BUBBLE
            }
            context.startService(Intent(context, OverlayService::class.java).apply {
                this.action = action
            })
        }
    }

    val cancelAutomation: () -> Unit = {
        if (isServiceRunning) {
            context.startService(Intent(context, OverlayService::class.java).apply {
                action = OverlayService.ACTION_CANCEL_AUTO_ACTION
            })
        }
    }

    val copyToClipboard: (String) -> Unit = { text ->
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("LayarAI Jawaban", text))
        scope.launch {
            snackbarHostState.showSnackbar("Jawaban disalin ke clipboard")
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = ObsidianBackground,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                CenterAlignedTopAppBar(
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(CyanPrimary.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = CyanPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Text(
                                text = "LayarAI",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    },
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                        containerColor = ObsidianBackground
                    )
                )
            },
            bottomBar = {
                if (!useNavigationRail) {
                    NavigationBar(
                        containerColor = SlateSurface,
                        tonalElevation = 0.dp
                    ) {
                        NavigationBarItem(
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            modifier = Modifier.testTag("nav_home"),
                            icon = {
                                Icon(
                                    imageVector = if (selectedTab == 0) Icons.Rounded.Home else Icons.Outlined.Home,
                                    contentDescription = "Beranda"
                                )
                            },
                            label = { Text("Beranda") },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = CyanPrimary,
                                selectedTextColor = CyanPrimary,
                                indicatorColor = CyanPrimary.copy(alpha = 0.16f)
                            )
                        )
                        NavigationBarItem(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            modifier = Modifier.testTag("nav_history"),
                            icon = {
                                Icon(
                                    imageVector = if (selectedTab == 1) Icons.Rounded.History else Icons.Outlined.History,
                                    contentDescription = "Riwayat"
                                )
                            },
                            label = { Text("Riwayat") },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = CyanPrimary,
                                selectedTextColor = CyanPrimary,
                                indicatorColor = CyanPrimary.copy(alpha = 0.16f)
                            )
                        )
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavigationRail) {
                    NavigationRail(
                        containerColor = SlateSurface
                    ) {
                        NavigationRailItem(
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            icon = {
                                Icon(
                                    imageVector = if (selectedTab == 0) Icons.Rounded.Home else Icons.Outlined.Home,
                                    contentDescription = "Beranda"
                                )
                            },
                            label = { Text("Beranda") },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = CyanPrimary,
                                selectedTextColor = CyanPrimary,
                                indicatorColor = CyanPrimary.copy(alpha = 0.16f)
                            )
                        )
                        NavigationRailItem(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            icon = {
                                Icon(
                                    imageVector = if (selectedTab == 1) Icons.Rounded.History else Icons.Outlined.History,
                                    contentDescription = "Riwayat"
                                )
                            },
                            label = { Text("Riwayat") },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = CyanPrimary,
                                selectedTextColor = CyanPrimary,
                                indicatorColor = CyanPrimary.copy(alpha = 0.16f)
                            )
                        )
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    when (selectedTab) {
                        0 -> HomeScreen(
                            preferences = preferences,
                            hasOverlayPermission = hasOverlayPermission,
                            hasNotificationPermission = hasNotificationPermission,
                            hasAccessibilityPermission = isAccessibilityConnected,
                            isServiceRunning = isServiceRunning,
                            isBubbleHidden = isBubbleHidden,
                            hasActiveProjection = hasActiveProjection,
                            automationStatus = automationStatus,
                            apiKeyTestState = apiKeyTestState,
                            statusBannerMessage = statusBannerMessage,
                            onDismissBanner = viewModel::dismissStatusBanner,
                            onSaveGeminiApiKey = viewModel::saveAndVerifyGeminiApiKey,
                            onClearGeminiApiKey = viewModel::clearGeminiApiKey,
                            onResetApiKeyTestState = viewModel::resetApiKeyTestState,
                            onToggleOverlayService = toggleOverlayService,
                            onToggleBubbleVisibility = toggleBubbleVisibility,
                            onCancelAutomation = cancelAutomation,
                            onRefreshProjection = {
                                if (!Settings.canDrawOverlays(context)) {
                                    openOverlaySettings()
                                } else {
                                    requestProjectionFlow()
                                }
                            },
                            onRequestOverlayPermission = openOverlaySettings,
                            onRequestNotificationPermission = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notificationPermissionLauncher.launch(
                                        Manifest.permission.POST_NOTIFICATIONS
                                    )
                                }
                            },
                            onRequestAccessibilityPermission = {
                                showAccessibilityDisclosure = true
                            },
                            onRunInAppTest = {
                                onCaptureCurrentWindow { bitmap ->
                                    if (bitmap != null) {
                                        viewModel.runInAppScreenAnalysis(bitmap)
                                    } else {
                                        scope.launch {
                                            snackbarHostState.showSnackbar("Gagal menangkap layar uji coba.")
                                        }
                                    }
                                }
                            },
                            onSelectDefaultMode = viewModel::setDefaultMode,
                            onSelectAutoActionMode = viewModel::setAutoActionMode,
                            onChangeAutoActionDelay = viewModel::setAutoActionDelayMs,
                            onPickBubbleImage = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            onResetBubbleImage = {
                                viewModel.resetCustomBubbleImage()
                                scope.launch {
                                    snackbarHostState.showSnackbar("Ikon gelembung dikembalikan ke default.")
                                }
                            },
                            onSelectBubbleSize = viewModel::setBubbleSize,
                            onChangeBubbleOpacity = viewModel::setBubbleOpacity,
                            onSelectLanguage = viewModel::setOutputLanguage,
                            onToggleAutoCopy = viewModel::setAutoCopy,
                            onToggleHaptic = viewModel::setHapticFeedback
                        )

                        1 -> HistoryScreen(
                            historyItems = history,
                            onCopyItem = copyToClipboard,
                            onDeleteItem = viewModel::deleteHistoryItem,
                            onClearAll = viewModel::clearHistory
                        )
                    }
                }
            }
        }
    }

    if (showAccessibilityDisclosure) {
        AlertDialog(
            onDismissRequest = { showAccessibilityDisclosure = false },
            containerColor = SlateSurface,
            icon = {
                Icon(
                    imageVector = Icons.Rounded.AccessibilityNew,
                    contentDescription = null,
                    tint = CyanPrimary
                )
            },
            title = {
                Text(
                    text = "Izin Layanan Aksesibilitas",
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Text(
                    text = "LayarAI menggunakan AccessibilityService secara jujur dan terbatas hanya untuk:\n\n" +
                        "1. Membaca posisi tombol dan kolom input non-sandi saat Anda mengetuk gelembung.\n" +
                        "2. Mengetuk opsi jawaban, mengisi teks, dan menekan tombol Lanjut saat mode Auto-Jawab aktif.\n\n" +
                        "LayarAI tidak memantau aktivitas di luar perintah Anda, tidak membaca kolom kata sandi, dan selalu menyediakan tombol STOP darurat.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showAccessibilityDisclosure = false
                        openAccessibilitySettings()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CyanPrimary,
                        contentColor = Color(0xFF041C24)
                    )
                ) {
                    Text("Buka Pengaturan")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAccessibilityDisclosure = false }) {
                    Text("Batal")
                }
            }
        )
    }

    if (inAppPreviewState !is InAppPreviewState.Idle) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = viewModel::dismissInAppPreview,
            sheetState = sheetState,
            containerColor = SlateSurface,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
        ) {
            InAppAnalysisSheetContent(
                state = inAppPreviewState,
                onCopy = copyToClipboard,
                onClose = viewModel::dismissInAppPreview
            )
        }
    }
}

@Composable
private fun InAppAnalysisSheetContent(
    state: InAppPreviewState,
    onCopy: (String) -> Unit,
    onClose: () -> Unit
) {
    var copied by remember { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(1800L)
            copied = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = CyanPrimary
                )
                Text(
                    text = "Hasil Uji Baca Layar",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            IconButton(
                onClick = onClose,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Tutup"
                )
            }
        }

        when (state) {
            is InAppPreviewState.Loading -> {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(CircleShape),
                    color = CyanPrimary,
                    trackColor = SlateSurfaceVariant
                )
                Text(
                    text = "Membaca layar & memproses dengan Gemini AI...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            is InAppPreviewState.Streaming -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    FormattedAiResponseText(rawText = state.text)
                }
            }

            is InAppPreviewState.Success -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    FormattedAiResponseText(rawText = state.text)
                }
                Button(
                    onClick = {
                        onCopy(state.text)
                        copied = true
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (copied) EmeraldTertiary else CyanPrimary,
                        contentColor = Color(0xFF041C24)
                    )
                ) {
                    Icon(
                        imageVector = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (copied) "Tersalin" else "Salin Jawaban")
                }
            }

            is InAppPreviewState.Error -> {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = CoralError.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, CoralError.copy(alpha = 0.4f))
                ) {
                    Text(
                        text = state.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }

            InAppPreviewState.Idle -> Unit
        }
    }
}

private fun checkNotificationPermission(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    } else {
        true
    }
}
