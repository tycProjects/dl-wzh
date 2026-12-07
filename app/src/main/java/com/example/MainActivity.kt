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
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import com.example.ui.ForgeViewModel
import com.example.ui.components.ApkPreBuildPreviewSheet
import com.example.ui.components.ArtifactInspectorDialog
import com.example.ui.components.LiquidBackdrop
import com.example.ui.components.ThemeAndDeviceSheet
import com.example.ui.screens.AiStudioScreen
import com.example.ui.screens.VaultScreen
import com.example.ui.screens.WebBuilderScreen
import com.example.ui.screens.ZipBuilderScreen
import com.example.ui.theme.ForgeApkTheme
import com.example.ui.theme.LocalForgeGlassTokens
import kotlinx.coroutines.launch
import java.io.File

object ForgeRoutes {
    const val ZIP_BUILDER = "zip_builder"
    const val WEB_BUILDER = "web_builder"
    const val AI_STUDIO = "ai_studio"
    const val VAULT = "vault"
}

private data class NavDest(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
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
    val records by viewModel.buildRecords.collectAsStateWithLifecycle()
    val fingerprint by viewModel.keystoreFingerprint.collectAsStateWithLifecycle()
    val inspection by viewModel.inspection.collectAsStateWithLifecycle()
    val preBuildPreview by viewModel.preBuildPreview.collectAsStateWithLifecycle()
    val snackbarMsg by viewModel.snackbarMessage.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var pendingSaveRecord by remember { mutableStateOf<BuildRecordEntity?>(null) }
    var pendingInstallRecord by remember { mutableStateOf<BuildRecordEntity?>(null) }
    var showUnknownSourcesDialog by remember { mutableStateOf(false) }
    var awaitingInstallPermission by remember { mutableStateOf(false) }
    var showThemeDeviceSheet by remember { mutableStateOf(false) }

    val launchInstallerIntent: (BuildRecordEntity) -> Unit = remember(context) {
        { rec ->
            val file = File(rec.filePath)
            if (!file.exists() || file.length() == 0L) {
                scope.launch {
                    snackbarHostState.showSnackbar("File APK tidak ditemukan atau kosong.")
                }
            } else {
                val uri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    file
                )
                val primaryIntent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, "application/vnd.android.package-archive")
                    clipData = ClipData.newRawUri(rec.fileName, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    if (context !is Activity) {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                }
                val fallbackInstallIntent = Intent(Intent.ACTION_INSTALL_PACKAGE).apply {
                    data = uri
                    clipData = ClipData.newRawUri(rec.fileName, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    putExtra(Intent.EXTRA_NOT_UNKNOWN_SOURCE, true)
                    if (context !is Activity) {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                }
                val chosenIntent = when {
                    primaryIntent.resolveActivity(context.packageManager) != null -> primaryIntent
                    fallbackInstallIntent.resolveActivity(context.packageManager) != null -> fallbackInstallIntent
                    else -> primaryIntent
                }
                runCatching {
                    context.startActivity(chosenIntent)
                }.onFailure {
                    runCatching {
                        context.startActivity(Intent.createChooser(primaryIntent, "Pasang ${rec.fileName}"))
                    }.onFailure {
                        scope.launch {
                            snackbarHostState.showSnackbar("Installer paket tidak tersedia. Gunakan Simpan Ke atau Bagikan.")
                        }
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
                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O || context.packageManager.canRequestPackageInstalls()) {
                        launchInstallerIntent(pending)
                    } else {
                        scope.launch {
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
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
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
                labelRes = R.string.nav_zip_to_apk,
                selectedIcon = Icons.Filled.FolderZip,
                unselectedIcon = Icons.Outlined.FolderZip,
                testTag = "nav_zip_builder"
            ),
            NavDest(
                route = ForgeRoutes.WEB_BUILDER,
                labelRes = R.string.nav_web_builder,
                selectedIcon = Icons.Filled.Language,
                unselectedIcon = Icons.Outlined.Language,
                testTag = "nav_web_builder"
            ),
            NavDest(
                route = ForgeRoutes.AI_STUDIO,
                labelRes = R.string.nav_ai_studio,
                selectedIcon = Icons.Filled.AutoAwesome,
                unselectedIcon = Icons.Outlined.AutoAwesome,
                testTag = "nav_ai_studio"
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
        val currentRoute = navBackStackEntry?.destination?.route ?: ForgeRoutes.ZIP_BUILDER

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
                        TopAppBar(
                            title = {
                                Text(
                                    text = stringResource(R.string.app_name),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            actions = {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = LocalForgeGlassTokens.current.glassFillElevated,
                                    border = BorderStroke(
                                        0.75.dp,
                                        LocalForgeGlassTokens.current.borderTop.copy(alpha = 0.42f)
                                    ),
                                    modifier = Modifier
                                        .padding(end = 12.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .clickable {
                                            viewModel.refreshDeviceProfile(optimizeMemory = false)
                                            showThemeDeviceSheet = true
                                        }
                                        .minimumInteractiveComponentSize()
                                        .testTag("toggle_theme_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Memory,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = "${deviceProfile.availRamMb} MB",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Icon(
                                            imageVector = Icons.Default.Palette,
                                            contentDescription = stringResource(R.string.cd_theme_studio),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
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
                                startDestination = ForgeRoutes.ZIP_BUILDER
                            ) {
                                composable(ForgeRoutes.ZIP_BUILDER) {
                                    ZipBuilderScreen(
                                        state = zipState,
                                        onZipUriPicked = viewModel::onZipSelected,
                                        onCreateSampleZip = viewModel::createAndLoadSampleWebZip,
                                        onPreviewApkClick = viewModel::openZipPreBuildPreview,
                                        onAuditZip = viewModel::auditZipBeforeBuild,
                                        onFixZipWithAi = {
                                            viewModel.loadZipAndAutoFixInAi()
                                            navController.navigate(ForgeRoutes.AI_STUDIO) {
                                                popUpTo(navController.graph.findStartDestination().id) {
                                                    saveState = true
                                                }
                                                launchSingleTop = true
                                                restoreState = true
                                            }
                                        },
                                        onUpdateFields = viewModel::updateZipFields,
                                        onBuildApk = viewModel::buildZipToApk,
                                        onSaveRecord = onSaveRecord,
                                        onShareRecord = onShareRecord,
                                        onInspectRecord = viewModel::inspectArtifact,
                                        onOpenApk = onOpenApk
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
                                        onOpenApk = onOpenApk
                                    )
                                }
                                composable(ForgeRoutes.AI_STUDIO) {
                                    AiStudioScreen(
                                        state = aiState,
                                        availableZipUri = zipState.analyzedZip?.sourceUri,
                                        availableZipName = zipState.analyzedZip?.sourceName,
                                        onSetMode = viewModel::setAiMode,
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
                                        onPreviewWorkspaceClick = viewModel::openAiPreBuildPreview,
                                        onBuildWorkspaceApk = viewModel::buildAiWorkspaceToApk,
                                        onExportWorkspaceZip = viewModel::exportAiWorkspaceToZip,
                                        onSaveRecord = onSaveRecord,
                                        onShareRecord = onShareRecord,
                                        onOpenApk = onOpenApk,
                                        onInspectRecord = viewModel::inspectArtifact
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
                                        onOpenApk = onOpenApk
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
                val itemBg = if (selected) {
                    MaterialTheme.colorScheme.primary.copy(alpha = if (tokens.isGlass) 0.20f else 0.15f)
                } else {
                    Color.Transparent
                }
                val tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(itemShape)
                        .background(itemBg)
                        .clickable { onNavigate(dest.route) }
                        .minimumInteractiveComponentSize()
                        .padding(vertical = 6.dp, horizontal = 4.dp)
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
