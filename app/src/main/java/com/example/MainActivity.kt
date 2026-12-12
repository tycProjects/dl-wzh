package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Api
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Help
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai.NovaAiEngine
import com.example.auth.authStateFlow
import com.example.auth.signOut
import com.example.core.configureAppCheck
import com.example.data.NovaFirestoreRepository
import com.example.data.NovaPreferencesRepository
import com.example.data.NovaTemplates
import com.example.model.ErrorCategory
import com.example.model.NovaSection
import com.example.ui.screens.AiAnalysisScreen
import com.example.ui.screens.ApiManagerScreen
import com.example.ui.screens.AppBuilderScreen
import com.example.ui.screens.ArchitecturePlannerScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CodeStudioScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.ErrorCenterScreen
import com.example.ui.screens.ExportCenterScreen
import com.example.ui.screens.FileExplorerScreen
import com.example.ui.screens.HelpDocsScreen
import com.example.ui.screens.LivePreviewScreen
import com.example.ui.screens.ModelManagerScreen
import com.example.ui.screens.ProjectHistoryScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.NovaTheme
import com.example.viewmodel.NovaStudioViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before any UI or ViewModels
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            AppContent()
        }
    }
}

@Composable
fun AppContent(auth: FirebaseAuth = Firebase.auth) {
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        NovaTheme(darkTheme = true) {
            Surface(modifier = Modifier.fillMaxSize()) {
                AuthScreen(onAuthSuccess = {})
            }
        }
    } else {
        key(user.uid) {
            NovaStudioShell(
                currentUserId = user.uid,
                userEmail = user.email.orEmpty()
            )
        }
    }
}

private fun sectionIcon(section: NovaSection): ImageVector = when (section) {
    NovaSection.DASHBOARD -> Icons.Filled.Dashboard
    NovaSection.APP_BUILDER -> Icons.Filled.AutoAwesome
    NovaSection.AI_ANALYSIS -> Icons.Filled.Psychology
    NovaSection.ARCHITECTURE -> Icons.Filled.AccountTree
    NovaSection.CODE_STUDIO -> Icons.Filled.Code
    NovaSection.FILE_EXPLORER -> Icons.Filled.FolderOpen
    NovaSection.LIVE_PREVIEW -> Icons.Filled.PlayArrow
    NovaSection.ERROR_CENTER -> Icons.Filled.ErrorOutline
    NovaSection.API_MANAGER -> Icons.Filled.Api
    NovaSection.MODEL_MANAGER -> Icons.Filled.Memory
    NovaSection.PROJECT_HISTORY -> Icons.Filled.History
    NovaSection.EXPORT_CENTER -> Icons.Filled.FolderZip
    NovaSection.SETTINGS -> Icons.Filled.Settings
    NovaSection.HELP_DOCS -> Icons.Filled.Help
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NovaStudioShell(
    currentUserId: String,
    userEmail: String
) {
    val viewModel: NovaStudioViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val dbId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(dbId)
                NovaStudioViewModel(
                    firestoreRepo = NovaFirestoreRepository(db),
                    prefsRepo = NovaPreferencesRepository(app),
                    aiEngine = NovaAiEngine(),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val settings by viewModel.settingsState.collectAsStateWithLifecycle()
    val projectsState by viewModel.projectsState.collectAsStateWithLifecycle()
    val savedPrompts by viewModel.savedPromptsState.collectAsStateWithLifecycle()
    val recentPrompts by viewModel.recentPrompts.collectAsStateWithLifecycle()
    val errors by viewModel.errorLogsState.collectAsStateWithLifecycle()
    val metrics by viewModel.metricsState.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)

    LaunchedEffect(ui.snackbarMessage) {
        val msg = ui.snackbarMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeMessage()
        }
    }

    if (ui.currentSection != NovaSection.DASHBOARD) {
        BackHandler {
            viewModel.navigateTo(NovaSection.DASHBOARD)
        }
    }

    val primaryBottomSections = listOf(
        NovaSection.DASHBOARD,
        NovaSection.APP_BUILDER,
        NovaSection.CODE_STUDIO,
        NovaSection.LIVE_PREVIEW,
        NovaSection.ERROR_CENTER
    )

    NovaTheme(darkTheme = settings.darkTheme) {
        ModalNavigationDrawer(
            drawerState = drawerState,
            drawerContent = {
                ModalDrawerSheet(modifier = Modifier.width(300.dp)) {
                    Column(
                        modifier = Modifier
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                            .padding(vertical = 12.dp)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                            Text(
                                text = "NOVA AI BUILDER",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = userEmail.ifBlank { "Signed-in Developer" },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))

                        NovaSection.entries.groupBy { it.group }.forEach { (groupName, sections) ->
                            Text(
                                text = groupName.uppercase(),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                            )
                            sections.forEach { section ->
                                val badge = if (section == NovaSection.ERROR_CENTER && errors.isNotEmpty()) {
                                    " (${errors.size})"
                                } else ""
                                NavigationDrawerItem(
                                    label = { Text("${section.title}$badge") },
                                    selected = ui.currentSection == section,
                                    onClick = {
                                        viewModel.navigateTo(section)
                                        scope.launch { drawerState.close() }
                                    },
                                    icon = { Icon(sectionIcon(section), contentDescription = section.title) },
                                    modifier = Modifier
                                        .padding(horizontal = 8.dp)
                                        .testTag("drawer_nav_${section.name.lowercase()}")
                                )
                            }
                        }

                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                        NavigationDrawerItem(
                            label = { Text(stringResource(R.string.sign_out)) },
                            selected = false,
                            onClick = {
                                scope.launch { drawerState.close() }
                                signOut(credentialManager, scope)
                            },
                            icon = { Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Sign out") },
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                        Spacer(Modifier.height(16.dp))
                    }
                }
            }
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val isWide = maxWidth >= 840.dp

                Scaffold(
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    topBar = {
                        TopAppBar(
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.surface
                            ),
                            navigationIcon = {
                                IconButton(
                                    onClick = { scope.launch { drawerState.open() } },
                                    modifier = Modifier.testTag("open_drawer_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Menu,
                                        contentDescription = stringResource(R.string.nav_menu_description)
                                    )
                                }
                            },
                            title = {
                                Column {
                                    Text(
                                        text = ui.currentSection.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = ui.activeProject?.name ?: "No project selected",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            },
                            actions = {
                                IconButton(onClick = { viewModel.navigateTo(NovaSection.EXPORT_CENTER) }) {
                                    Icon(Icons.Filled.FolderZip, contentDescription = "Export Center")
                                }
                                IconButton(onClick = { viewModel.navigateTo(NovaSection.SETTINGS) }) {
                                    Icon(Icons.Filled.Settings, contentDescription = "Settings")
                                }
                            }
                        )
                    },
                    bottomBar = {
                        if (!isWide) {
                            NavigationBar(windowInsets = WindowInsets.navigationBars) {
                                primaryBottomSections.forEach { section ->
                                    NavigationBarItem(
                                        selected = ui.currentSection == section,
                                        onClick = { viewModel.navigateTo(section) },
                                        icon = { Icon(sectionIcon(section), contentDescription = section.title) },
                                        label = {
                                            val lbl = if (section == NovaSection.ERROR_CENTER && errors.isNotEmpty()) {
                                                "${section.shortLabel}(${errors.size})"
                                            } else section.shortLabel
                                            Text(lbl, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        },
                                        modifier = Modifier.testTag("bottom_nav_${section.name.lowercase()}")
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
                        if (isWide) {
                            NavigationRail(
                                modifier = Modifier.fillMaxHeight()
                            ) {
                                primaryBottomSections.forEach { section ->
                                    NavigationRailItem(
                                        selected = ui.currentSection == section,
                                        onClick = { viewModel.navigateTo(section) },
                                        icon = { Icon(sectionIcon(section), contentDescription = section.title) },
                                        label = { Text(section.shortLabel) }
                                    )
                                }
                                NavigationRailItem(
                                    selected = ui.currentSection == NovaSection.API_MANAGER,
                                    onClick = { viewModel.navigateTo(NovaSection.API_MANAGER) },
                                    icon = { Icon(Icons.Filled.Api, contentDescription = "API Manager") },
                                    label = { Text("API") }
                                )
                                NavigationRailItem(
                                    selected = ui.currentSection == NovaSection.EXPORT_CENTER,
                                    onClick = { viewModel.navigateTo(NovaSection.EXPORT_CENTER) },
                                    icon = { Icon(Icons.Filled.FolderZip, contentDescription = "Export") },
                                    label = { Text("Export") }
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        ) {
                            when (ui.currentSection) {
                                NovaSection.DASHBOARD -> DashboardScreen(
                                    ui = ui,
                                    projectsState = projectsState,
                                    errors = errors,
                                    metrics = metrics,
                                    onNavigate = viewModel::navigateTo,
                                    onCreateNewProject = viewModel::startNewBlankProject,
                                    onOpenProject = viewModel::openProject,
                                    onLoadSample = {
                                        viewModel.loadSampleTemplate(NovaTemplates.allTemplates.first(), openPreview = true)
                                    }
                                )
                                NovaSection.APP_BUILDER -> AppBuilderScreen(
                                    ui = ui,
                                    savedPrompts = savedPrompts,
                                    recentPrompts = recentPrompts,
                                    onPromptChange = viewModel::updatePromptDraft,
                                    onAnalyzeAndGenerate = viewModel::analyzeAndGenerateApp,
                                    onCancelGeneration = viewModel::cancelGeneration,
                                    onClearPrompt = viewModel::clearPromptDraft,
                                    onLoadSampleBrief = viewModel::loadSampleBrief,
                                    onSavePrompt = viewModel::saveCurrentPrompt,
                                    onSelectTemplate = viewModel::loadSampleTemplate,
                                    onSendAssistantMessage = viewModel::sendAssistantMessage,
                                    onApplyChatProposal = viewModel::applyChatProposal,
                                    onNavigate = viewModel::navigateTo
                                )
                                NovaSection.AI_ANALYSIS -> AiAnalysisScreen(
                                    project = ui.activeProject,
                                    onNavigate = viewModel::navigateTo
                                )
                                NovaSection.ARCHITECTURE -> ArchitecturePlannerScreen(
                                    project = ui.activeProject,
                                    onNavigate = viewModel::navigateTo
                                )
                                NovaSection.CODE_STUDIO -> CodeStudioScreen(
                                    ui = ui,
                                    settings = settings,
                                    onSelectFile = viewModel::selectFile,
                                    onBufferChange = viewModel::updateEditorBuffer,
                                    onSaveChanges = { viewModel.saveEditorChanges(false) },
                                    onResetFile = viewModel::resetActiveFileToGenerated,
                                    onFindReplace = viewModel::findAndReplaceInEditor,
                                    onCreateFile = { viewModel.createNewFile(it) },
                                    onRenameFile = viewModel::renameFile,
                                    onDeleteFile = viewModel::deleteFile,
                                    onFixWithAi = { viewModel.requestAiFix() },
                                    onApplyPatch = viewModel::applyPendingPatch,
                                    onRejectPatch = viewModel::rejectPendingPatch,
                                    onRestoreBackup = viewModel::restorePreviousVersionBackup,
                                    onNavigate = viewModel::navigateTo,
                                    onMessage = viewModel::showMessage
                                )
                                NovaSection.FILE_EXPLORER -> FileExplorerScreen(
                                    ui = ui,
                                    onOpenInStudio = { path ->
                                        viewModel.selectFile(path)
                                        viewModel.navigateTo(NovaSection.CODE_STUDIO)
                                    },
                                    onCreateFile = { viewModel.createNewFile(it) },
                                    onRenameFile = viewModel::renameFile,
                                    onDuplicateFile = viewModel::duplicateFile,
                                    onDeleteFile = viewModel::deleteFile,
                                    onToggleExportSelection = viewModel::toggleExportFileSelection,
                                    onSaveAll = { viewModel.saveEditorChanges(false) },
                                    onNavigate = viewModel::navigateTo
                                )
                                NovaSection.LIVE_PREVIEW -> LivePreviewScreen(
                                    ui = ui,
                                    onSetViewport = viewModel::setPreviewViewport,
                                    onRefresh = viewModel::refreshPreview,
                                    onConsoleError = viewModel::appendPreviewConsoleError,
                                    onFixPreviewError = { errText ->
                                        viewModel.requestAiFix(targetPath = "scripts/app.js", customErrorText = errText)
                                    },
                                    onNavigate = viewModel::navigateTo
                                )
                                NovaSection.ERROR_CENTER -> ErrorCenterScreen(
                                    ui = ui,
                                    errors = errors,
                                    onClearErrors = viewModel::clearAllErrors,
                                    onRetryFailed = viewModel::retryLastFailedOperation,
                                    onMessage = viewModel::showMessage
                                )
                                NovaSection.API_MANAGER -> ApiManagerScreen(
                                    ui = ui,
                                    onSelectProvider = viewModel::setProviderMode,
                                    onCustomKeyChange = viewModel::updateCustomApiKey,
                                    onRemoveKey = viewModel::removeCustomApiKey,
                                    onTestConnection = viewModel::testAiConnection,
                                    onRefreshModels = viewModel::refreshAvailableModels,
                                    onSelectModel = viewModel::selectModel,
                                    onMessage = viewModel::showMessage
                                )
                                NovaSection.MODEL_MANAGER -> ModelManagerScreen(
                                    ui = ui,
                                    onSelectModel = viewModel::selectModel,
                                    onManualModelChange = viewModel::updateManualModelInput,
                                    onRefreshModels = viewModel::refreshAvailableModels,
                                    onTestModel = viewModel::testAiConnection
                                )
                                NovaSection.PROJECT_HISTORY -> ProjectHistoryScreen(
                                    ui = ui,
                                    onSaveSnapshot = viewModel::saveSnapshot,
                                    onRestoreVersion = viewModel::restoreVersion,
                                    onNavigate = viewModel::navigateTo
                                )
                                NovaSection.EXPORT_CENTER -> ExportCenterScreen(
                                    ui = ui,
                                    settings = settings,
                                    errors = errors,
                                    onLogExportError = { title, detail ->
                                        viewModel.logUiError(
                                            title = title,
                                            category = ErrorCategory.ZIP_EXPORT_ERROR,
                                            stage = "Export Center",
                                            explanation = detail,
                                            technicalDetails = detail,
                                            suggestedResolution = "Select at least one valid project file and retry."
                                        )
                                    },
                                    onSelectAllFiles = viewModel::selectAllExportFiles,
                                    onNavigate = viewModel::navigateTo,
                                    onMessage = viewModel::showMessage
                                )
                                NovaSection.SETTINGS -> SettingsScreen(
                                    settings = settings,
                                    onUpdateSettings = viewModel::updateSettings,
                                    onClearProjectHistory = viewModel::clearProjectHistory,
                                    onResetSettings = viewModel::resetSettings
                                )
                                NovaSection.HELP_DOCS -> HelpDocsScreen(
                                    qaMatrix = remember(context) { viewModel.buildLiveQaMatrix(context) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
