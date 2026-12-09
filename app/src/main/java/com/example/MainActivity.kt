package com.example

import android.app.Activity
import android.content.ClipData
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ai.configureAppCheck
import com.example.data.BuildRecordEntity
import com.example.engine.ApkInstallEvent
import com.example.engine.ApkInstallerHelper
import com.example.ui.ForgeViewModel
import com.example.ui.components.AiCreditMonitorSheet
import com.example.ui.components.ApkPreBuildPreviewSheet
import com.example.ui.components.ArtifactInspectorDialog
import com.example.ui.components.LiquidBackdrop
import com.example.ui.components.RealTimeCreditPill
import com.example.ui.components.ThemeAndDeviceSheet
import com.example.ui.screens.AiStudioScreen
import com.example.ui.screens.StoreScreen
import com.example.ui.screens.VaultScreen
import com.example.ui.screens.WebBuilderScreen
import com.example.ui.screens.ZipBuilderScreen
import com.example.ui.theme.ForgeApkTheme
import com.example.ui.theme.LocalForgeGlassTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

object ForgeRoutes {
    const val ZIP_BUILDER = "zip_builder"
    const val WEB_BUILDER = "web_builder"
    const val STORE = "store"
    const val AI_STUDIO = "ai_studio"
    const val VAULT = "vault"
}

private data class NavDest(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
    val isCenterHighlight: Boolean = false
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent before any UI or Firebase operations
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            ForgeApkApp()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ForgeApkApp(viewModel: ForgeViewModel = viewModel()) {
    val themeStyle by viewModel.themeStyle.collectAsStateWithLifecycle()
    val deviceProfile by viewModel.deviceProfile.collectAsStateWithLifecycle()
    val zipState by viewModel.zipState.collectAsStateWithLifecycle()
    val webState by viewModel.webState.collectAsStateWithLifecycle()
    val aiState by viewModel.aiState.collectAsStateWithLifecycle()
    val storeState by viewModel.storeState.collectAsStateWithLifecycle()
    val records by viewModel.buildRecords.collectAsStateWithLifecycle()
    val fingerprint by viewModel.keystoreFingerprint.collectAsStateWithLifecycle()
    val inspection by viewModel.inspection.collectAsStateWithLifecycle()
    val preBuildPreview by viewModel.preBuildPreview.collectAsStateWithLifecycle()
    val snackbarMsg by viewModel.snackbarMessage.collectAsStateWithLifecycle()
    val aiCreditState by viewModel.aiCreditState.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var pendingSaveRecord by remember { mutableStateOf<BuildRecordEntity?>(null) }
    var pendingInstallRecord by remember { mutableStateOf<BuildRecordEntity?>(null) }
    var showUnknownSourcesDialog by remember { mutableStateOf(false) }
    var awaitingInstallPermission by remember { mutableStateOf(false) }
    var showThemeDeviceSheet by remember { mutableStateOf(false) }
    var showCreditMonitorSheet by remember { mutableStateOf(false) }

    LaunchedEffect(context) {
        ApkInstallerHelper.events.collect { event ->
            when (event) {
                is ApkInstallEvent.PendingUserAction -> {
                    val launchIntent = event.confirmIntent.also {
                        if (context !is Activity) {
                            it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                    }
                    runCatching {
                        context.startActivity(launchIntent)
                    }.onFailure {
                        val fallbackFile = File(event.filePath)
                        if (fallbackFile.exists()) {
                            ApkInstallerHelper.launchFileProviderInstaller(context, fallbackFile, event.displayName)
                                .onFailure {
                                    snackbarHostState.showSnackbar("Gagal membuka dialog installer sistem. Coba pasang manual via Simpan Ke.")
                                }
                        } else {
                            snackbarHostState.showSnackbar("Gagal membuka konfirmasi pemasangan APK.")
                        }
                    }
                }

                is ApkInstallEvent.InstallSuccess -> {
                    snackbarHostState.showSnackbar("${event.displayName} berhasil dipasang.")
                }

                is ApkInstallEvent.InstallFailure -> {
                    val fallbackFile = File(event.filePath)
                    if (event.allowFileProviderFallback && fallbackFile.exists()) {
                        ApkInstallerHelper.launchFileProviderInstaller(context, fallbackFile, event.displayName)
                            .onFailure {
                                snackbarHostState.showSnackbar(event.message)
                            }
                    } else {
                        snackbarHostState.showSnackbar(event.message)
                    }
                }
            }
        }
    }

    val launchInstallerIntent: (BuildRecordEntity) -> Unit = remember(context) {
        { rec ->
            scope.launch {
                val file = File(rec.filePath)
                val validationError = withContext(Dispatchers.IO) {
                    ApkInstallerHelper.validateApkBeforeInstall(context, file)
                }
                if (validationError != null) {
                    snackbarHostState.showSnackbar(validationError)
                    return@launch
                }

                val sessionResult = ApkInstallerHelper.installWithPackageInstallerSession(
                    context = context,
                    file = file,
                    displayName = rec.fileName
                )
                if (sessionResult.isFailure) {
                    ApkInstallerHelper.launchFileProviderInstaller(
                        context = context,
                        file = file,
                        displayName = rec.fileName
                    ).onFailure {
                        snackbarHostState.showSnackbar("Installer paket tidak tersedia. Gunakan Simpan Ke atau Bagikan.")
                    }
                }
            }
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && awaitingInstallPermission) {
                awaitingInstallPermission = false
                val pending = pendingInstallRecord
                pendingInstallRecord = null
                if (pending != null) {
                    scope.launch {
                        var granted = Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
                            context.packageManager.canRequestPackageInstalls()
                        if (!granted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            repeat(2) {
                                delay(350L)
                                if (context.packageManager.canRequestPackageInstalls()) {
                                    granted = true
                                    return@repeat
                                }
                            }
                        }
                        if (granted) {
                            launchInstallerIntent(pending)
                        } else {
                            snackbarHostState.showSnackbar("Aktifkan 'Izinkan dari sumber ini' di Setelan untuk memasang APK.")
                        }
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val saveDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { destUri ->
        val rec = pendingSaveRecord
        pendingSaveRecord = null
        if (destUri != null && rec != null) {
            viewModel.exportRecordToUri(rec, destUri)
        }
    }

    val onSaveRecord: (BuildRecordEntity) -> Unit = { rec ->
        pendingSaveRecord = rec
        saveDocumentLauncher.launch(rec.fileName)
    }

    val onShareRecord: (BuildRecordEntity) -> Unit = { rec ->
        val file = File(rec.filePath)
        if (file.exists()) {
            val uri = runCatching {
                FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    file
                )
            }.getOrElse { err ->
                scope.launch {
                    snackbarHostState.showSnackbar("Gagal membagikan file: ${err.localizedMessage ?: "akses ditolak"}")
                }
                null
            }
            if (uri != null) {
                val mime = if (rec.fileName.endsWith(".apk", true)) {
                    "application/vnd.android.package-archive"
                } else {
                    "application/zip"
                }
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = mime
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(shareIntent, rec.fileName))
            }
        }
    }

    val onOpenApk: (BuildRecordEntity) -> Unit = { rec ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            pendingInstallRecord = rec
            showUnknownSourcesDialog = true
        } else {
            launchInstallerIntent(rec)
        }
    }

    LaunchedEffect(snackbarMsg) {
        val msg = snackbarMsg
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    val destinations = remember {
        listOf(
            NavDest(
                route = ForgeRoutes.ZIP_BUILDER,
                labelRes = R.string.nav_build,
                selectedIcon = Icons.Filled.Home,
                unselectedIcon = Icons.Outlined.Home,
                testTag = "nav_zip_builder"
            ),
            NavDest(
                route = ForgeRoutes.AI_STUDIO,
                labelRes = R.string.nav_code,
                selectedIcon = Icons.Filled.AutoAwesome,
                unselectedIcon = Icons.Outlined.AutoAwesome,
                testTag = "nav_ai_studio"
            ),
            NavDest(
                route = ForgeRoutes.STORE,
                labelRes = R.string.nav_store,
                selectedIcon = Icons.Filled.Storefront,
                unselectedIcon = Icons.Outlined.Storefront,
                testTag = "nav_store",
                isCenterHighlight = true
            ),
            NavDest(
                route = ForgeRoutes.WEB_BUILDER,
                labelRes = R.string.nav_web_builder,
                selectedIcon = Icons.Filled.Language,
                unselectedIcon = Icons.Outlined.Language,
                testTag = "nav_web_builder"
            ),
            NavDest(
                route = ForgeRoutes.VAULT,
                labelRes = R.string.nav_vault,
                selectedIcon = Icons.Filled.Inventory2,
                unselectedIcon = Icons.Outlined.Inventory2,
                testTag = "nav_vault"
            )
        )
    }

    ForgeApkTheme(
        themeStyle = themeStyle,
        enableHardwareBlur = deviceProfile.enableHardwareBlur
    ) {
        val navController = rememberNavController()
        val navBackStackEntry by navController.currentBackStackEntryAsState()
        val currentRoute = navBackStackEntry?.destination?.route ?: ForgeRoutes.STORE

        if (inspection != null) {
            ArtifactInspectorDialog(
                inspection = inspection!!,
                onDismiss = viewModel::dismissInspection
            )
        }

        if (preBuildPreview != null) {
            ApkPreBuildPreviewSheet(
                preview = preBuildPreview!!,
                onDismiss = viewModel::dismissPreBuildPreview
            )
        }

        if (showThemeDeviceSheet) {
            ThemeAndDeviceSheet(
                currentStyle = themeStyle,
                deviceProfile = deviceProfile,
                onSelectStyle = viewModel::setThemeStyle,
                onOptimizeMemory = { viewModel.refreshDeviceProfile(optimizeMemory = true) },
                onDismiss = { showThemeDeviceSheet = false }
            )
        }

        if (showCreditMonitorSheet) {
            AiCreditMonitorSheet(
                state = aiCreditState,
                onSelectPlan = viewModel::setAiQuotaPlan,
                onResetToday = viewModel::resetTodayAiCredits,
                onDismiss = { showCreditMonitorSheet = false }
            )
        }

        if (showUnknownSourcesDialog) {
            AlertDialog(
                onDismissRequest = {
                    showUnknownSourcesDialog = false
                    pendingInstallRecord = null
                },
                title = { Text("Izinkan Installer Paket") },
                text = {
                    Text("Aktifkan 'Izinkan dari sumber ini' di setelan Android satu kali agar installer paket APK bisa langsung terbuka.")
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            showUnknownSourcesDialog = false
                            awaitingInstallPermission = true
                            val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                Intent(
                                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                    Uri.parse("package:${context.packageName}")
                                )
                            } else {
                                Intent(Settings.ACTION_SECURITY_SETTINGS)
                            }
                            runCatching { context.startActivity(intent) }.onFailure {
                                awaitingInstallPermission = false
                                pendingInstallRecord?.let(launchInstallerIntent)
                                pendingInstallRecord = null
                            }
                        }
                    ) {
                        Text("Buka Setelan")
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            showUnknownSourcesDialog = false
                            pendingInstallRecord = null
                        }
                    ) {
                        Text("Batal")
                    }
                }
            )
        }

        LiquidBackdrop {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useRail = maxWidth >= 600.dp

                Scaffold(
                    containerColor = Color.Transparent,
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    topBar = {
                        CenterAlignedTopAppBar(
                            navigationIcon = {
                                IconButton(
                                    onClick = {
                                        viewModel.refreshDeviceProfile(optimizeMemory = false)
                                        showThemeDeviceSheet = true
                                    },
                                    modifier = Modifier.testTag("toggle_theme_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Settings,
                                        contentDescription = stringResource(R.string.cd_settings)
                                    )
                                }
                            },
                            title = {
                                Text(
                                    text = stringResource(R.string.app_name),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            actions = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(end = 10.dp)
                                ) {
                                    RealTimeCreditPill(
                                        state = aiCreditState,
                                        onClick = { showCreditMonitorSheet = true }
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = LocalForgeGlassTokens.current.glassFillElevated,
                                        border = BorderStroke(
                                            0.75.dp,
                                            LocalForgeGlassTokens.current.borderTop.copy(alpha = 0.42f)
                                        ),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(999.dp))
                                            .clickable {
                                                viewModel.refreshDeviceProfile(optimizeMemory = true)
                                            }
                                            .minimumInteractiveComponentSize()
                                            .testTag("quick_optimize_pill")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                Icons.Default.Memory,
                                                contentDescription = null,
                                                tint = Color(0xFF3EF2C8),
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = "${deviceProfile.availRamMb} MB",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                }
                            },
                            colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                                containerColor = Color.Transparent
                            )
                        )
                    },
                    bottomBar = {
                        if (!useRail) {
                            FloatingGlassBottomBar(
                                destinations = destinations,
                                currentRoute = currentRoute,
                                vaultCount = records.size,
                                onNavigate = { route ->
                                    navController.navigate(route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            )
                        }
                    }
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = innerPadding.calculateTopPadding())
                    ) {
                        if (useRail) {
                            NavigationRail(
                                containerColor = LocalForgeGlassTokens.current.navPillFill
                            ) {
                                destinations.forEach { dest ->
                                    val selected = currentRoute == dest.route
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = {
                                            navController.navigate(dest.route) {
                                                popUpTo(navController.graph.findStartDestination().id) {
                                                    saveState = true
                                                }
                                                launchSingleTop = true
                                                restoreState = true
                                            }
                                        },
                                        icon = {
                                            if (dest.route == ForgeRoutes.VAULT && records.isNotEmpty()) {
                                                BadgedBox(badge = { Badge { Text("${records.size}") } }) {
                                                    Icon(
                                                        if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                        contentDescription = stringResource(dest.labelRes)
                                                    )
                                                }
                                            } else {
                                                Icon(
                                                    if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                    contentDescription = stringResource(dest.labelRes)
                                                )
                                            }
                                        },
                                        label = { Text(stringResource(dest.labelRes)) },
                                        modifier = Modifier.testTag(dest.testTag)
                                    )
                                }
                            }
                        }

                        Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                            NavHost(
                                navController = navController,
                                startDestination = ForgeRoutes.STORE
                            ) {
                                composable(ForgeRoutes.STORE) {
                                    StoreScreen(
                                        state = storeState,
                                        onSearchQueryChange = viewModel::updateStoreSearch,
                                        onSearchGithubLive = viewModel::searchGithubLive,
                                        onSelectChannel = viewModel::selectStoreChannel,
                                        onSelectCategory = viewModel::selectStoreCategory,
                                        onSyncCatalog = { viewModel.syncStoreCatalog(force = true) },
                                        onInstallStoreApp = { item ->
                                            viewModel.downloadAndInstallStoreApp(item, onOpenApk)
                                        }
                                    )
                                }
                                composable(ForgeRoutes.ZIP_BUILDER) {
                                    ZipBuilderScreen(
                                        state = zipState,
                                        creditState = aiCreditState,
                                        onOpenCreditMonitor = { showCreditMonitorSheet = true },
                                        onSetMode = viewModel::setZipBuilderMode,
                                        onZipUriPicked = viewModel::onZipSelected,
                                        onSourceFilePicked = viewModel::loadSingleSourceFileIntoZipBuilder,
                                        onCreateSampleZip = viewModel::createAndLoadSampleWebZip,
                                        onSelectFile = viewModel::selectZipFile,
                                        onUpdateFileContent = viewModel::updateZipFileContent,
                                        onAiInstructionChange = viewModel::updateZipAiInstruction,
                                        onApplyAiEdit = viewModel::applyAiEditToZipWorkspace,
                                        onReferencePromptChange = viewModel::updateZipAiReferencePrompt,
                                        onGenerateAndBuildAi = viewModel::generateAndBuildInZipTab,
                                        onChatInputChange = viewModel::updateZipChatInput,
                                        onSendChatMessage = viewModel::sendZipMultimodalChatMessage,
                                        onClearChatHistory = viewModel::clearZipChatHistory,
                                        onPromoteChatToReference = viewModel::promoteZipChatToReference,
                                        onAddAttachments = viewModel::addZipAttachments,
                                        onAddCameraPhoto = viewModel::addZipCameraPhotoFile,
                                        onRemoveAttachment = viewModel::removeZipAttachment,
                                        onClearAttachments = viewModel::clearZipAttachments,
                                        onNotifyMessage = viewModel::showAiMessage,
                                        onRefreshLivePreview = viewModel::refreshZipLivePreview,
                                        onPreviewApkClick = viewModel::openZipPreBuildPreview,
                                        onAuditZip = viewModel::auditZipBeforeBuild,
                                        onAutoFixZip = viewModel::autoFixZipIssuesInPlace,
                                        onExportWorkspaceZip = viewModel::exportZipBuildWorkspace,
                                        onUpdateFields = viewModel::updateZipFields,
                                        onBuildApk = viewModel::buildZipToApk,
                                        onSaveRecord = onSaveRecord,
                                        onShareRecord = onShareRecord,
                                        onInspectRecord = viewModel::inspectArtifact,
                                        onOpenApk = onOpenApk,
                                        onPreviewRecord = viewModel::previewBuiltRecord
                                    )
                                }
                                composable(ForgeRoutes.WEB_BUILDER) {
                                    WebBuilderScreen(
                                        state = webState,
                                        onUpdateFields = viewModel::updateWebFields,
                                        onSuggestPackageFromUrl = viewModel::suggestPackageFromUrl,
                                        onPreviewApkClick = viewModel::openWebPreBuildPreview,
                                        onBuildClick = viewModel::buildFromWeb,
                                        onSaveRecord = onSaveRecord,
                                        onShareRecord = onShareRecord,
                                        onInspectRecord = viewModel::inspectArtifact,
                                        onOpenApk = onOpenApk,
                                        onPreviewRecord = viewModel::previewBuiltRecord
                                    )
                                }
                                composable(ForgeRoutes.AI_STUDIO) {
                                    AiStudioScreen(
                                        state = aiState,
                                        creditState = aiCreditState,
                                        onOpenCreditMonitor = { showCreditMonitorSheet = true },
                                        availableZipUri = zipState.analyzedZip?.sourceUri,
                                        availableZipName = zipState.analyzedZip?.sourceName,
                                        onSetMode = viewModel::setAiMode,
                                        onChatInputChange = viewModel::updateAiChatInput,
                                        onSendChatMessage = viewModel::sendMultimodalChatMessage,
                                        onClearChatHistory = viewModel::clearAiChatHistory,
                                        onPromoteToApkBuilder = viewModel::promoteTextToApkReference,
                                        onAddAttachments = viewModel::addAiAttachments,
                                        onAddCameraPhoto = viewModel::addCameraPhotoFile,
                                        onRemoveAttachment = viewModel::removeAiAttachment,
                                        onClearAttachments = viewModel::clearAiAttachments,
                                        onNotifyMessage = viewModel::showAiMessage,
                                        onReferencePromptChange = viewModel::updateAiReferencePrompt,
                                        onEditInstructionChange = viewModel::updateAiEditInstruction,
                                        onUpdateAppMeta = viewModel::updateAiAppMeta,
                                        onGenerateAndBuildFromReference = viewModel::generateAndBuildApkFromReference,
                                        onZipPickedForAi = viewModel::loadZipIntoAiWorkspace,
                                        onSourceFilePickedForAi = viewModel::loadSingleSourceFileIntoAi,
                                        onSelectFile = viewModel::selectAiFile,
                                        onUpdateFileContent = viewModel::updateSelectedFileContent,
                                        onApplyAiModification = viewModel::applyAiModificationToWorkspace,
                                        onAuditWorkspace = viewModel::auditAiWorkspaceBeforeBuild,
                                        onAutoFixWorkspace = viewModel::autoFixAiWorkspaceAuditIssues,
                                        onRefreshLivePreview = viewModel::refreshAiLivePreview,
                                        onPreviewWorkspaceClick = viewModel::openAiPreBuildPreview,
                                        onBuildWorkspaceApk = viewModel::buildAiWorkspaceToApk,
                                        onExportWorkspaceZip = viewModel::exportAiWorkspaceToZip,
                                        onSaveRecord = onSaveRecord,
                                        onShareRecord = onShareRecord,
                                        onOpenApk = onOpenApk,
                                        onInspectRecord = viewModel::inspectArtifact,
                                        onPreviewRecord = viewModel::previewBuiltRecord
                                    )
                                }
                                composable(ForgeRoutes.VAULT) {
                                    VaultScreen(
                                        records = records,
                                        keystoreFingerprint = fingerprint,
                                        onRotateKeystore = viewModel::rotateKeystore,
                                        onSaveRecord = onSaveRecord,
                                        onShareRecord = onShareRecord,
                                        onInspectRecord = viewModel::inspectArtifact,
                                        onDeleteRecord = viewModel::deleteRecord,
                                        onOpenApk = onOpenApk,
                                        onPreviewRecord = viewModel::previewBuiltRecord
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FloatingGlassBottomBar(
    destinations: List<NavDest>,
    currentRoute: String,
    vaultCount: Int,
    onNavigate: (String) -> Unit
) {
    val tokens = LocalForgeGlassTokens.current
    val pillShape = RoundedCornerShape(26.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(pillShape)
                .background(tokens.navPillFill)
                .border(
                    width = 0.75.dp,
                    brush = Brush.linearGradient(
                        listOf(tokens.borderTop.copy(alpha = 0.5f), tokens.borderBottom.copy(alpha = 0.25f))
                    ),
                    shape = pillShape
                )
                .padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            destinations.forEach { dest ->
                val selected = currentRoute == dest.route
                val itemShape = RoundedCornerShape(20.dp)
                val tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant

                if (dest.isCenterHighlight) {
                    val centerBg = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
                    val centerTint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(itemShape)
                            .clickable { onNavigate(dest.route) }
                            .minimumInteractiveComponentSize()
                            .padding(vertical = 3.dp, horizontal = 2.dp)
                            .testTag(dest.testTag),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(androidx.compose.foundation.shape.CircleShape)
                                .background(centerBg)
                                .border(0.75.dp, tokens.borderTop.copy(alpha = 0.45f), androidx.compose.foundation.shape.CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                contentDescription = stringResource(dest.labelRes),
                                tint = centerTint,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Text(
                            text = stringResource(dest.labelRes),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                } else {
                    val itemBg = if (selected) {
                        MaterialTheme.colorScheme.primary.copy(alpha = if (tokens.isGlass) 0.18f else 0.12f)
                    } else {
                        Color.Transparent
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(itemShape)
                            .background(itemBg)
                            .clickable { onNavigate(dest.route) }
                            .minimumInteractiveComponentSize()
                            .padding(vertical = 6.dp, horizontal = 2.dp)
                            .testTag(dest.testTag),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        if (dest.route == ForgeRoutes.VAULT && vaultCount > 0) {
                            BadgedBox(badge = { Badge { Text("$vaultCount") } }) {
                                Icon(
                                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                    contentDescription = stringResource(dest.labelRes),
                                    tint = tint,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        } else {
                            Icon(
                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                contentDescription = stringResource(dest.labelRes),
                                tint = tint,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Text(
                            text = stringResource(dest.labelRes),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = tint,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
