package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.overlay.CrosshairOverlayService
import com.example.ui.components.CutoutStudioSheet
import com.example.ui.components.TacticalPreviewStage
import com.example.ui.screens.CustomImportTab
import com.example.ui.screens.DesignStudioTab
import com.example.ui.screens.SoundAndSequenceTab
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.ElevatedCard
import com.example.ui.theme.IceWhite
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.AimForgeTheme
import com.example.viewmodel.AimForgeViewModel
import kotlinx.coroutines.launch

private enum class AimForgeTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
) {
    DESIGN("แต่งเป้า", Icons.Rounded.Tune, Icons.Outlined.Tune, "tab_design"),
    IMPORT("นำเข้าเป้า", Icons.Rounded.AutoFixHigh, Icons.Outlined.AutoFixHigh, "tab_import"),
    SOUND_SEQ("เสียง & ลำดับ", Icons.Rounded.GraphicEq, Icons.Outlined.GraphicEq, "tab_sound_seq")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AimForgeTheme {
                AimForgeApp(
                    onMinimizeApp = { moveTaskToBack(true) },
                    onOpenFreeFire = { launchFreeFireOrMinimize() }
                )
            }
        }
    }

    private fun launchFreeFireOrMinimize() {
        val packages = listOf("com.dts.freefiremax", "com.dts.freefireth")
        for (pkg in packages) {
            val intent = packageManager.getLaunchIntentForPackage(pkg)
            if (intent != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                startActivity(intent)
                return
            }
        }
        moveTaskToBack(true)
    }
}

@Composable
private fun AimForgeApp(
    onMinimizeApp: () -> Unit,
    onOpenFreeFire: () -> Unit,
    viewModel: AimForgeViewModel = viewModel()
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val config by viewModel.config.collectAsStateWithLifecycle()
    val cutoutDraft by viewModel.cutoutDraft.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var hasOverlayPermission by remember { mutableStateOf(Settings.canDrawOverlays(context)) }

    val freeFirePackage = remember(context) {
        listOf("com.dts.freefiremax", "com.dts.freefireth").firstOrNull { pkg ->
            runCatching {
                context.packageManager.getPackageInfo(pkg, 0)
            }.isSuccess
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        // Proceed with overlay launch regardless; notification is optional on Android 13+ if denied
        if (Settings.canDrawOverlays(context)) {
            CrosshairOverlayService.start(context)
            if (config.autoMinimizeOnLaunch) {
                onMinimizeApp()
            }
        }
    }

    val overlaySettingsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        hasOverlayPermission = Settings.canDrawOverlays(context)
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.importImageUri(uri)
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasOverlayPermission = Settings.canDrawOverlays(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun requestOverlayPermission() {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}")
        )
        overlaySettingsLauncher.launch(intent)
    }

    fun startOverlayFlow(launchFreeFireAfter: Boolean = false) {
        if (!Settings.canDrawOverlays(context)) {
            requestOverlayPermission()
            coroutineScope.launch {
                snackbarHostState.showSnackbar("กรุณาเปิดอนุญาต 'แสดงทับแอปอื่น' ให้ AimForge")
            }
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            return
        }

        CrosshairOverlayService.start(context)
        if (launchFreeFireAfter) {
            onOpenFreeFire()
        } else if (config.autoMinimizeOnLaunch) {
            onMinimizeApp()
        }
    }

    val customBitmap = remember(config.activeCustomId, config.customItems) {
        viewModel.loadCustomBitmap(config.activeCustomId)
    }

    Scaffold(
        containerColor = ObsidianBg,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            NavigationBar(
                containerColor = CarbonSurface,
                contentColor = IceWhite
            ) {
                AimForgeTab.entries.forEachIndexed { idx, tab ->
                    val isSelected = selectedTab == idx
                    NavigationBarItem(
                        selected = isSelected,
                        onClick = { selectedTab = idx },
                        icon = {
                            Icon(
                                imageVector = if (isSelected) tab.selectedIcon else tab.unselectedIcon,
                                contentDescription = tab.label
                            )
                        },
                        label = {
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = NeonCyan,
                            selectedTextColor = NeonCyan,
                            indicatorColor = ElevatedCard,
                            unselectedIconColor = MutedSteel,
                            unselectedTextColor = MutedSteel
                        ),
                        modifier = Modifier.testTag(tab.tag)
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianBg)
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp)
            ) {
                // Header Bar
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.GpsFixed,
                            contentDescription = null,
                            tint = NeonCyan,
                            modifier = Modifier.size(26.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "AIMFORGE",
                                style = MaterialTheme.typography.headlineMedium,
                                color = IceWhite
                            )
                            Text(
                                text = "เป้าลอยเกม & ตัดพื้นหลังอัตโนมัติ",
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedSteel
                            )
                        }
                    }
                }

                // Live Interactive Tactical Preview Stage
                TacticalPreviewStage(
                    config = config,
                    customBitmap = customBitmap,
                    onTogglePreview = viewModel::previewToggleCrosshair,
                    onCycleNext = viewModel::previewCycleNext,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )

                // Tab Content
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    when (AimForgeTab.entries[selectedTab]) {
                        AimForgeTab.DESIGN -> DesignStudioTab(
                            config = config,
                            hasOverlayPermission = hasOverlayPermission,
                            isFreeFireInstalled = freeFirePackage != null,
                            viewModel = viewModel,
                            onRequestOverlayPermission = ::requestOverlayPermission,
                            onLaunchOverlay = { startOverlayFlow(launchFreeFireAfter = false) },
                            onStopOverlay = { CrosshairOverlayService.stop(context) },
                            onMinimizeToGame = onMinimizeApp,
                            onLaunchFreeFire = { startOverlayFlow(launchFreeFireAfter = true) }
                        )

                        AimForgeTab.IMPORT -> CustomImportTab(
                            config = config,
                            viewModel = viewModel,
                            onPickImage = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            onOpenGoogleImages = {
                                val searchUri = Uri.parse("https://www.google.com/search?tbm=isch&q=crosshair+reticle+png")
                                context.startActivity(Intent(Intent.ACTION_VIEW, searchUri))
                            }
                        )

                        AimForgeTab.SOUND_SEQ -> SoundAndSequenceTab(
                            config = config,
                            viewModel = viewModel
                        )
                    }
                }
            }
        }
    }

    cutoutDraft?.let { draft ->
        CutoutStudioSheet(
            draft = draft,
            onNameChange = viewModel::updateDraftName,
            onModeChange = viewModel::updateDraftMode,
            onThresholdChange = viewModel::updateDraftThreshold,
            onSave = viewModel::saveDraft,
            onDismiss = viewModel::dismissDraft
        )
    }
}
