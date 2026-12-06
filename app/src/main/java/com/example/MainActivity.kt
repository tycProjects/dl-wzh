package com.example

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.BuildRecordEntity
import com.example.ui.AiStudioViewModel
import com.example.ui.ForgeViewModel
import com.example.ui.components.ArtifactInspectorDialog
import com.example.ui.screens.AiStudioActions
import com.example.ui.screens.AiStudioScreen
import com.example.ui.screens.VaultScreen
import com.example.ui.screens.WebBuilderScreen
import com.example.ui.screens.ZipBuilderScreen
import com.example.ui.theme.ForgeApkTheme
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
        enableEdgeToEdge()
        setContent {
            ForgeApkApp()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ForgeApkApp(
    viewModel: ForgeViewModel = viewModel(),
    aiViewModel: AiStudioViewModel = viewModel()
) {
    val isDark by viewModel.isDarkTheme.collectAsStateWithLifecycle()
    val zipState by viewModel.zipState.collectAsStateWithLifecycle()
    val webState by viewModel.webState.collectAsStateWithLifecycle()
    val records by viewModel.buildRecords.collectAsStateWithLifecycle()
    val fingerprint by viewModel.keystoreFingerprint.collectAsStateWithLifecycle()
    val inspection by viewModel.inspection.collectAsStateWithLifecycle()
    val snackbarMsg by viewModel.snackbarMessage.collectAsStateWithLifecycle()
    val aiState by aiViewModel.state.collectAsStateWithLifecycle()
    val aiSnackbar by aiViewModel.snackbar.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var pendingSaveRecord by remember { mutableStateOf<BuildRecordEntity?>(null) }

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

    val onInstallRecord: (BuildRecordEntity) -> Unit = { rec ->
        val file = File(rec.filePath)
        when {
            !file.exists() -> viewModel.postMessage("File APK tidak ditemukan di penyimpanan lokal.")
            !context.packageManager.canRequestPackageInstalls() -> {
                viewModel.postMessage("Izinkan ForgeAPK memasang aplikasi, lalu kembali dan tekan Pasang lagi.")
                runCatching {
                    context.startActivity(
                        Intent(
                            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                            Uri.parse("package:${context.packageName}")
                        )
                    )
                }
            }
            else -> {
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                val installIntent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, "application/vnd.android.package-archive")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                runCatching { context.startActivity(installIntent) }
                    .onFailure { viewModel.postMessage("Pemasang paket tidak tersedia: ${it.message}") }
            }
        }
    }

    val aiActions = remember(aiViewModel, onInstallRecord) {
        AiStudioActions(
            onProviderChange = { aiViewModel.updateSettings(provider = it) },
            onModelChange = { aiViewModel.updateSettings(model = it) },
            onBaseUrlChange = { aiViewModel.updateSettings(baseUrl = it) },
            onApiKeyChange = { aiViewModel.updateSettings(apiKey = it) },
            onSaveSettings = aiViewModel::saveSettings,
            onTestConnection = aiViewModel::testConnection,
            onPickZip = aiViewModel::loadZip,
            onNewProject = aiViewModel::newProject,
            onAttachImage = aiViewModel::attachImage,
            onReferenceUrlChange = aiViewModel::updateReferenceUrl,
            onAutoBuildChange = aiViewModel::updateAutoBuild,
            onAppNameChange = { aiViewModel.updateIdentity(appName = it) },
            onPackageChange = { aiViewModel.updateIdentity(packageName = it) },
            onSend = aiViewModel::sendPrompt,
            onCancel = aiViewModel::cancel,
            onBuildApk = aiViewModel::buildApk,
            onExportZip = aiViewModel::exportZip,
            onSaveRecord = onSaveRecord,
            onShareRecord = onShareRecord,
            onInspectRecord = viewModel::inspectArtifact,
            onInstallRecord = onInstallRecord
        )
    }

    LaunchedEffect(aiSnackbar) {
        val msg = aiSnackbar
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            aiViewModel.clearSnackbar()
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

    ForgeApkTheme(darkTheme = isDark) {
        val navController = rememberNavController()
        val navBackStackEntry by navController.currentBackStackEntryAsState()
        val currentRoute = navBackStackEntry?.destination?.route ?: ForgeRoutes.ZIP_BUILDER

        if (inspection != null) {
            ArtifactInspectorDialog(
                inspection = inspection!!,
                onDismiss = viewModel::dismissInspection
            )
        }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Scaffold(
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
                            IconButton(
                                onClick = viewModel::toggleTheme,
                                modifier = Modifier.testTag("toggle_theme_button")
                            ) {
                                Icon(
                                    imageVector = if (isDark) Icons.Default.LightMode else Icons.Default.DarkMode,
                                    contentDescription = "Ubah Tema"
                                )
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background
                        )
                    )
                },
                bottomBar = {
                    if (!useRail) {
                        NavigationBar {
                            destinations.forEach { dest ->
                                val selected = currentRoute == dest.route
                                NavigationBarItem(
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
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useRail) {
                        NavigationRail {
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
                                        Icon(
                                            if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = stringResource(dest.labelRes)
                                        )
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
                                    onUpdateFields = viewModel::updateZipFields,
                                    onBuildApk = viewModel::buildZipToApk,
                                    onSaveRecord = onSaveRecord,
                                    onShareRecord = onShareRecord,
                                    onInspectRecord = viewModel::inspectArtifact,
                                    onInstallRecord = onInstallRecord
                                )
                            }
                            composable(ForgeRoutes.WEB_BUILDER) {
                                WebBuilderScreen(
                                    state = webState,
                                    onUpdateFields = viewModel::updateWebFields,
                                    onSuggestPackageFromUrl = viewModel::suggestPackageFromUrl,
                                    onBuildClick = viewModel::buildFromWeb,
                                    onSaveRecord = onSaveRecord,
                                    onShareRecord = onShareRecord,
                                    onInspectRecord = viewModel::inspectArtifact,
                                    onInstallRecord = onInstallRecord
                                )
                            }
                            composable(ForgeRoutes.AI_STUDIO) {
                                AiStudioScreen(state = aiState, actions = aiActions)
                            }
                            composable(ForgeRoutes.VAULT) {
                                VaultScreen(
                                    records = records,
                                    keystoreFingerprint = fingerprint,
                                    onRotateKeystore = viewModel::rotateKeystore,
                                    onSaveRecord = onSaveRecord,
                                    onShareRecord = onShareRecord,
                                    onInspectRecord = viewModel::inspectArtifact,
                                    onInstallRecord = onInstallRecord,
                                    onDeleteRecord = viewModel::deleteRecord
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
