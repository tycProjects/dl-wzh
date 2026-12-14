package com.faris.island.ui.screens

import androidx.compose.ui.graphics.graphicsLayer
import android.widget.Toast

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.animateColorAsState
import androidx.compose.ui.draw.shadow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import com.faris.island.ai.AiSession
import com.faris.island.ai.AiClient
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.map
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.setValue
import com.faris.island.util.IslandDiagnostics
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.Modifier
import com.faris.island.core.IslandType
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.border
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.faris.island.core.BounceStyle
import com.faris.island.core.Elasticity
import com.faris.island.core.ExpandStyle
import com.faris.island.core.TapAction
import com.faris.island.core.NewArtworkStyle
import com.faris.island.data.IslandSettings
import com.faris.island.data.GAME_CAPSULE_MAX_DP
import com.faris.island.data.GAME_CAPSULE_MIN_DP
import com.faris.island.data.GAME_CAPSULE_HEIGHT_DEFAULT_DP
import com.faris.island.data.GAME_CAPSULE_HEIGHT_MAX_DP
import com.faris.island.data.GAME_CAPSULE_HEIGHT_MIN_DP
import com.faris.island.island.GameCapsuleSizing
import com.faris.island.data.IslandThemeMode
import com.faris.island.service.IslandAccessibilityService
import com.faris.island.ui.components.*
import com.faris.island.ui.theme.Tile
import com.faris.island.ui.theme.Ui
import com.faris.island.system.ShizukuState
import com.faris.island.system.ShizukuStatus
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue

@Composable
fun HomeScreen(
    settings: IslandSettings,
    onUpdateSettings: ((IslandSettings) -> IslandSettings) -> Unit,
    hasAccessibility: Boolean,
    hasNotifListener: Boolean,
    onRequestAccessibility: () -> Unit,
    onRequestNotificationListener: () -> Unit,
    onRequestShizuku: () -> Unit,
    onRestartIsland: () -> Unit,
    onLowEndToggle: (Boolean) -> Unit,
    onDemoScenario: (String) -> Unit,
    onApplyRecommended: () -> Unit = {}
) {
    val ready = hasAccessibility && hasNotifListener
    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    val maxBannerWidthDp = (screenWidthDp - 8).coerceAtLeast(180)
    val shizukuStatus by ShizukuState.status.collectAsState()
    val diagnosticLines by IslandDiagnostics.snapshot.collectAsState()
    var showDiagnostics by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }
    var showAiDialog by remember { mutableStateOf<AiDialogKind?>(null) }
    var showAiClearConfirm by remember { mutableStateOf(false) }
    // Null = service off; false = the accessibility config predates screen reading (needs re-toggle).
    val a11yCanReadScreen = remember { IslandAccessibilityService.canReadScreen() }
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val aiScope = androidx.compose.runtime.rememberCoroutineScope()
    var aiSetupMessage by remember { mutableStateOf("") }
    var aiSetupBusy by remember { mutableStateOf(false) }
    var aiConnectionVerified by remember { mutableStateOf(false) }
    var showAiAdvancedSettings by remember { mutableStateOf(false) }
    // After a restart the same, already tested setup is still verified: no need to test again.
    LaunchedEffect(settings.aiProvider, settings.aiBaseUrl, settings.aiModel, settings.aiApiKey) {
        if (settings.aiApiKey.isBlank() || settings.aiModel.isBlank()) return@LaunchedEffect
        val fp = com.faris.island.ui.UiPrefs.aiFingerprint(
            settings.aiProvider, settings.aiBaseUrl, settings.aiModel, settings.aiApiKey.trim()
        )
        if (com.faris.island.ui.UiPrefs.isAiVerified(context, fp) && !aiConnectionVerified) {
            aiConnectionVerified = true
            if (aiSetupMessage.isBlank()) aiSetupMessage = com.faris.island.core.Lang.tr("Koneksi AI tetap tersambung setelah mulai ulang. Model: ${settings.aiModel}.", "AI connection is still active after restart. Model: ${settings.aiModel}.")
        }
    }
    var availableAiModels by remember { mutableStateOf<List<String>>(emptyList()) }
    var showAiModelPicker by remember { mutableStateOf(false) }
    fun detectAiProvider(key: String): Triple<String, String, String> {
        val k = key.trim()
        return when {
            // Full ready-to-use chat-completions URL so the Base URL field is immediately usable.
            k.startsWith("gsk_", ignoreCase = true) ->
                Triple("groq", "https://api.groq.com/openai/v1/chat/completions", "")
            k.startsWith("sk-or-v1-") ->
                Triple("openai", "https://openrouter.ai/api/v1/chat/completions", "")
            k.startsWith("AIza") ->
                Triple("gemini", "https://generativelanguage.googleapis.com/v1beta/openai/chat/completions", "")
            else -> Triple(settings.aiProvider, settings.aiBaseUrl, settings.aiModel)
        }
    }
    fun loadAiModels(provider: String, baseUrl: String, key: String, testChat: Boolean = false) {
        val localEndpoint = isLocalAiEndpoint(baseUrl)
        if (key.isBlank() && !localEndpoint) {
            aiConnectionVerified = false
            aiSetupMessage = com.faris.island.core.Lang.tr("Tempel API key dari penyedia AI terlebih dahulu.", "Enter the API key from your AI provider first.")
            return
        }
        aiSetupBusy = true
        aiConnectionVerified = false
        aiSetupMessage = if (testChat) com.faris.island.core.Lang.t("Memeriksa daftar model lalu mengirim tes chat singkat…")
            else com.faris.island.core.Lang.t("Menghubungkan ke penyedia dan mengambil daftar model…")
        aiScope.launch {
            try {
                val models = AiClient.discoverModels(baseUrl, key.trim(), provider)
                availableAiModels = models
                if (models.isEmpty()) {
                    aiConnectionVerified = false
                    aiSetupMessage = com.faris.island.core.Lang.t("Server merespons, tetapi belum memberikan daftar model yang bisa digunakan. Periksa akses akun atau alamat server.")
                } else {
                    val preferred = com.faris.island.ai.ModelPicker.pickDefault(
                        provider, baseUrl, models,
                        AI_PROVIDER_PRESETS.firstOrNull { it.provider == provider && AiClient.canonicalBaseUrl(it.provider, it.baseUrl) == baseUrl }?.familyRegex
                    ) ?: models.first()
                    val selectedModel = settings.aiModel.takeIf {
                        settings.aiProvider == provider && settings.aiBaseUrl == baseUrl && it in models
                    } ?: preferred
                    onUpdateSettings { it.copy(aiModel = selectedModel) }
                    if (testChat) {
                        val endpoint = com.faris.island.ai.AiEndpoint(
                            baseUrl = baseUrl,
                            apiKey = key.trim(),
                            model = selectedModel,
                            temperature = 0f,
                            maxTokens = 16,
                            streaming = false,
                            provider = provider
                        )
                        val answer = AiClient.chatCompletions(
                            endpoint,
                            listOf(
                                com.faris.island.ai.ApiChatMessage.system("Ini hanya tes koneksi. Balas tepat satu kata: OK"),
                                com.faris.island.ai.ApiChatMessage.user("Tes koneksi Aether Island.")
                            ),
                            onDelta = {}
                        )
                        if (answer.isBlank()) throw IllegalStateException(com.faris.island.core.Lang.t("Server menerima tes tetapi tidak mengirim jawaban."))
                        aiConnectionVerified = true
                        aiSetupMessage = com.faris.island.core.Lang.tr("Berhasil! AI dapat menerima dan menjawab pesan. Model: $selectedModel.", "Success! The AI can receive and answer messages. Model: $selectedModel.")
                        com.faris.island.ui.UiPrefs.saveVerifiedAi(
                            context,
                            com.faris.island.ui.UiPrefs.aiFingerprint(provider, baseUrl, selectedModel, key.trim())
                        )
                    } else {
                        aiConnectionVerified = false
                        aiSetupMessage = com.faris.island.core.Lang.tr("Ditemukan ${models.size} model. Pilih model, lalu tekan ‘Uji koneksi’ untuk memastikan chat benar-benar berjalan.", "Found ${models.size} models. Choose a model, then tap ‘Test connection’ to make sure chat really works.")
                        if (models.size > 1) showAiModelPicker = true
                    }
                }
            } catch (error: Exception) {
                if (error is kotlinx.coroutines.CancellationException) throw error
                aiConnectionVerified = false
                availableAiModels = emptyList()
                aiSetupMessage = com.faris.island.core.Lang.tr("Belum berhasil terhubung. ${error.message ?: "Periksa penyedia dan API key, lalu coba lagi."}", "Could not connect. ${error.message ?: "Check the provider and API key, then try again."}")
            } finally {
                aiSetupBusy = false
            }
        }
    }
    fun autoConfigureAi(key: String) {
        val detected = detectAiProvider(key)
        val detectedDefaultUrl = AiClient.canonicalBaseUrl(detected.first, detected.second)
        val currentPresetUrl = AI_PROVIDER_PRESETS.firstOrNull { preset ->
            preset.id != "custom" && AiClient.canonicalBaseUrl(preset.provider, preset.baseUrl) == settings.aiBaseUrl
        }?.baseUrl ?: AI_PROVIDER_PRESETS.firstOrNull {
            it.id != "custom" && it.provider == settings.aiProvider
        }?.baseUrl
        val effectiveUrl = AiClient.baseUrlForProviderChange(
            settings.aiBaseUrl, currentPresetUrl, detected.first, detectedDefaultUrl
        )
        // A user-entered endpoint is authoritative; key detection must never overwrite it.
        // Clear the old model because model IDs are provider-specific.
        onUpdateSettings { it.copy(aiProvider = detected.first, aiBaseUrl = effectiveUrl, aiApiKey = key.trim(), aiModel = "") }
        aiConnectionVerified = false
        availableAiModels = emptyList()
        if (key.isNotBlank()) loadAiModels(detected.first, effectiveUrl, key)
        else aiSetupMessage = com.faris.island.core.Lang.t("API key dihapus. Masukkan key untuk memvalidasi provider.")
    }
    val defaults = remember { IslandSettings() }
    // Scroll position survives the Shizuku restart: restored once the content is tall enough, saved when a scroll ends.
    val savedScroll = remember { com.faris.island.ui.UiPrefs.homeScroll(context) }
    val homeScrollState = rememberScrollState()
    var settingsQuery by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
    var settingsTab by androidx.compose.runtime.saveable.rememberSaveable {
        mutableIntStateOf(com.faris.island.ui.UiPrefs.homeTab(context))
    }
    val tabScope = androidx.compose.runtime.rememberCoroutineScope()
    var scrollRestored by remember { mutableStateOf(savedScroll == 0) }
    LaunchedEffect(homeScrollState.maxValue) {
        if (!scrollRestored && homeScrollState.maxValue >= savedScroll) {
            homeScrollState.scrollTo(savedScroll)
            scrollRestored = true
        }
    }
    LaunchedEffect(scrollRestored) {
        if (scrollRestored) return@LaunchedEffect
        // Settings load a moment after the first frame; if the page never grows that tall, stop waiting.
        kotlinx.coroutines.delay(2_000)
        homeScrollState.scrollTo(savedScroll.coerceAtMost(homeScrollState.maxValue))
        scrollRestored = true
    }
    LaunchedEffect(homeScrollState) {
        snapshotFlow { homeScrollState.isScrollInProgress }.collect { scrolling ->
            if (!scrolling && scrollRestored) {
                com.faris.island.ui.UiPrefs.saveHomeScroll(context, homeScrollState.value)
            }
        }
    }
    CompositionLocalProvider(LocalSliderHaptics provides settings.hapticsEnabled) {
    Box(Modifier.fillMaxSize().background(Ui.Bg)) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(homeScrollState)
            .statusBarsPadding()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Aether Island",
                color = Ui.Text,
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.width(10.dp))
            Text(
                com.faris.island.BuildConfig.VERSION_NAME,
                color = Tile.Teal,
                fontSize = 12.sp,
                fontFamily = IslandType.Body,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(Ui.Card)
                    .border(1.dp, Ui.IconBg.copy(alpha = 0.7f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            )
        }
        Text(
            com.faris.island.core.Lang.t("Pesan, musik, dan asisten AI dalam satu kapsul kecil di atas layar"),
            color = Ui.Sub,
            fontSize = 13.sp
        )
        // Kredit kecil dan samar: hanya terlihat bagi yang memperhatikan.
        Text(
            "developed by Faris",
            color = Ui.Sub.copy(alpha = 0.32f),
            fontSize = 9.sp,
            modifier = Modifier.padding(top = 2.dp)
        )
        Spacer(Modifier.height(16.dp))

        SettingsTabIntro(
            index = settingsTab,
            english = settings.appEnglish,
            onToggleLanguage = { onUpdateSettings { it.copy(appEnglish = !it.appEnglish) } }
        )
        Spacer(Modifier.height(14.dp))
        SettingsSearchField(query = settingsQuery, onQueryChange = { settingsQuery = it })
        // Di luar cabang pencarian, supaya tetap hidup saat hasil pencarian ditutup.
        // Permintaan fokus dihapus setelah sebentar, jadi baris yang tidak pernah tampil tidak berkedip nanti.
        val focusReq = SettingsFocus.request
        LaunchedEffect(focusReq?.id) {
            val f = focusReq ?: return@LaunchedEffect
            kotlinx.coroutines.delay(2_500L)
            SettingsFocus.done(f.id)
        }
        Spacer(Modifier.height(12.dp))
        if (settingsQuery.isNotBlank()) {
            SettingsSearchResults(query = settingsQuery, onPick = { tab, title ->
                settingsTab = tab
                settingsQuery = ""
                // Baris dengan judul ini akan di-scroll ke layar lalu berkedip (lihat settingFocus).
                SettingsFocus.ask(title)
            })
        } else {
        if (settingsTab == 0) {
            QuickGuide()
            Spacer(Modifier.height(12.dp))
            GroupCard {
                SwitchRow(
                    pos = RowPos.Single,
                    icon = Icons.Rounded.PowerSettingsNew,
                    iconColor = Tile.Blue,
                    title = com.faris.island.core.Lang.t("Island aktif"),
                    subtitle = if (ready) com.faris.island.core.Lang.tr("Overlay berjalan", "Overlay is running") else com.faris.island.core.Lang.t("Lengkapi izin dulu"),
                    checked = settings.enabled,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(enabled = v) } }
                )
            }

            GroupCard {
                SettingsRow(
                    pos = RowPos.Single,
                    icon = Icons.Rounded.Replay,
                    iconColor = Tile.Green,
                    title = com.faris.island.core.Lang.t("Restart Island"),
                    subtitle = com.faris.island.core.Lang.tr("Muat ulang overlay jika capsule tidak muncul. Dengan Shizuku siap, aplikasi dihentikan paksa lalu aksesibilitas disambungkan ulang otomatis.", "Reloads the overlay if the capsule does not appear. With Shizuku ready, the app is force-stopped and accessibility reconnects automatically."),
                    onClick = onRestartIsland
                )
            }

            GroupCard {
                SettingsRow(
                    pos = RowPos.First,
                    icon = Icons.Rounded.BugReport,
                    iconColor = Tile.Orange,
                    title = com.faris.island.core.Lang.t("Diagnostik internal"),
                    subtitle = (if (settings.diagnosticsEnabled) com.faris.island.core.Lang.tr("Log detail aktif", "Detailed log on") else com.faris.island.core.Lang.tr("Log error selalu aktif", "Error log always on")) + " · " + com.faris.island.core.Lang.tr("${diagnosticLines.size} log terbaru · salin semua untuk riwayat penuh", "${diagnosticLines.size} latest logs · copy all for full history"),
                    onClick = { showDiagnostics = true }
                )
                SwitchRow(
                    pos = RowPos.Last,
                    icon = Icons.Rounded.FiberManualRecord,
                    iconColor = if (settings.diagnosticsEnabled) Tile.Red else Ui.Sub,
                    title = com.faris.island.core.Lang.t("Perekaman log"),
                    subtitle = if (settings.diagnosticsEnabled) com.faris.island.core.Lang.tr("Merekam aktivitas detail; semua error tetap dicatat", "Recording detailed activity; all errors are still logged") else com.faris.island.core.Lang.t("Mode hemat log aktif; error dan kegagalan tetap dicatat otomatis"),
                    checked = settings.diagnosticsEnabled,
                    onCheckedChange = { enabled ->
                        IslandDiagnostics.setEnabled(enabled)
                        onUpdateSettings { it.copy(diagnosticsEnabled = enabled) }
                    }
                )
            }
        }

        if (settingsTab == 0) {
            Spacer(Modifier.height(18.dp))
            SectionLabel(com.faris.island.core.Lang.t("Izin · Akses sistem"), help = com.faris.island.core.Lang.tr("Dua izin wajib: Aksesibilitas dan Akses notifikasi. Shizuku opsional, hanya untuk fitur tambahan seperti ikon status bar.", "Two required permissions: Accessibility and notification access. Shizuku is optional, only for extras such as status bar icons."))
            GroupCard {
                SettingsRow(
                    pos = RowPos.First,
                    icon = Icons.Rounded.AccessibilityNew,
                    iconColor = Tile.Purple,
                    title = com.faris.island.core.Lang.t("Aksesibilitas"),
                    subtitle = if (hasAccessibility) com.faris.island.core.Lang.tr("Siap menggambar island", "Ready to display the island") else com.faris.island.core.Lang.tr("Wajib diaktifkan", "Required"),
                    onClick = onRequestAccessibility,
                    trailing = { StatusPill(hasAccessibility, if (hasAccessibility) "ON" else "OFF") }
                )
                SettingsRow(
                    pos = RowPos.Middle,
                    icon = Icons.Rounded.NotificationsActive,
                    iconColor = Tile.Orange,
                    title = com.faris.island.core.Lang.t("Akses notifikasi"),
                    subtitle = if (hasNotifListener) com.faris.island.core.Lang.tr("WhatsApp & media terhubung", "WhatsApp & media connected") else com.faris.island.core.Lang.tr("Wajib diaktifkan", "Required"),
                    onClick = onRequestNotificationListener,
                    trailing = { StatusPill(hasNotifListener, if (hasNotifListener) "ON" else "OFF") }
                )
                SettingsRow(
                    pos = RowPos.Last,
                    icon = Icons.Rounded.Adb,
                    iconColor = Tile.Teal,
                    title = "Shizuku",
                    subtitle = when (shizukuStatus) {
                        ShizukuStatus.READY -> com.faris.island.core.Lang.t("Aktif · dipakai untuk membersihkan ikon status bar")
                        ShizukuStatus.NOT_RUNNING -> com.faris.island.core.Lang.tr("Terpasang tetapi belum berjalan · ketuk untuk membuka", "Installed but not running · tap to open")
                        ShizukuStatus.PERMISSION_REQUIRED -> com.faris.island.core.Lang.t("Izin belum diberikan · ketuk untuk mengizinkan")
                        ShizukuStatus.NOT_INSTALLED -> com.faris.island.core.Lang.t("Belum terpasang · opsional, ketuk untuk memasang")
                    },
                    onClick = onRequestShizuku,
                    trailing = { StatusPill(shizukuStatus == ShizukuStatus.READY, if (shizukuStatus == ShizukuStatus.READY) "ON" else "OFF") }
                )
            }
            Spacer(Modifier.height(18.dp))
            SectionLabel(com.faris.island.core.Lang.tr("Izin telepon & notifikasi", "Phone & notification permissions"), help = com.faris.island.core.Lang.tr("Ketuk untuk mengizinkan. Izin yang ditolak permanen dibuka dari Pengaturan. Dengan Shizuku, semua izin bisa diberikan sekaligus tanpa dialog.", "Tap to allow. Permanently denied permissions open in Settings. With Shizuku, all permissions can be granted at once without a dialog."))
            RuntimePermissionsCard()
        }

        if (settingsTab == 0) {
            Spacer(Modifier.height(18.dp))
            SectionLabel(com.faris.island.core.Lang.tr("Performa", "Performance"), help = com.faris.island.core.Lang.tr("Kalau HP terasa panas, lemot, atau baterai cepat habis, aktifkan Mode grafik ringan.", "If the phone feels hot, slow, or drains fast, turn on the low-graphics mode."))
            GroupCard {
                SwitchRow(
                    pos = RowPos.Single,
                    icon = Icons.Rounded.BatterySaver,
                    iconColor = Tile.Teal,
                    title = com.faris.island.core.Lang.t("Mode grafik ringan (Low-End)"),
                    subtitle = com.faris.island.core.Lang.tr("Tampilan paling sederhana: latar hitam, tanpa blur/shader. Memulai ulang aplikasi saat diganti. Pakai hanya bila Mode hemat daya Android masih terasa berat.", "Simplest look: black background, no blur or shaders. The app restarts when toggled. Use only if Android battery saver still feels heavy."),
                    checked = settings.lowEndMode,
                    onCheckedChange = { v -> onLowEndToggle(v) }
                )
            }
        }

        if (settingsTab == 1) {
            Spacer(Modifier.height(18.dp))
            SectionLabel(com.faris.island.core.Lang.t("Warna teks, progress & tombol"), help = com.faris.island.core.Lang.tr("Putih paling jelas di layar gelap, Hitam untuk latar terang, Adaptif mengikuti warna sampul lagu.", "White is clearest on dark screens, Black suits bright backgrounds, Adaptive follows the album cover color."))
            GroupCard {
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp)) {
                    Text(com.faris.island.core.Lang.t("Warna teks & kontrol"), color = Ui.Text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    Spacer(Modifier.height(5.dp))
                    Text(
                        com.faris.island.core.Lang.t("Mengubah warna teks, progress lagu, dan tombol kontrol. Capsule, panel, banner, serta tampilan permukaan tetap seperti bawaan."),
                        color = Ui.Sub, fontSize = 12.sp, lineHeight = 15.sp
                    )
                    Spacer(Modifier.height(12.dp))
                    ChipRow(
                        options = listOf("Adaptive", "Putih", "Hitam", "Outline"),
                        selected = when (settings.islandTheme) {
                            IslandThemeMode.ADAPTIVE -> "Adaptive"
                            IslandThemeMode.WHITE -> "Putih"
                            IslandThemeMode.BLACK -> "Hitam"
                            IslandThemeMode.OUTLINE -> "Outline"
                        },
                        onSelect = { label ->
                            onUpdateSettings {
                                it.copy(islandTheme = when (label) {
                                    "Putih" -> IslandThemeMode.WHITE
                                    "Hitam" -> IslandThemeMode.BLACK
                                    "Outline" -> IslandThemeMode.OUTLINE
                                    else -> IslandThemeMode.ADAPTIVE
                                })
                            }
                        }
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        when (settings.islandTheme) {
                            IslandThemeMode.ADAPTIVE -> com.faris.island.core.Lang.t("Memilih warna teks dan kontrol berdasarkan kontras artwork album atau foto profil yang tersedia.")
                            IslandThemeMode.WHITE -> com.faris.island.core.Lang.tr("Teks, progress, dan tombol kontrol menggunakan warna putih. Permukaan dan tepinya dibuat lebih putih dan terang, seperti widget permukaan referensi.", "Text, progress, and controls use white. The glass and its edges become brighter, like the reference glass widget.")
                            IslandThemeMode.BLACK -> com.faris.island.core.Lang.tr("Teks, progress, dan tombol kontrol menggunakan warna hitam.", "Text, progress, and controls use black.")
                            IslandThemeMode.OUTLINE -> com.faris.island.core.Lang.tr("Teks memakai isi hitam dengan garis tepi putih; progress dan tombol tetap kontras.", "Text uses a black fill with a white outline; progress and controls remain high-contrast.")
                        },
                        color = Ui.Sub, fontSize = 12.sp, lineHeight = 15.sp
                    )
                }
            }
        }

        if (settingsTab == 1) {
            Spacer(Modifier.height(18.dp))
            SectionLabel(com.faris.island.core.Lang.tr("Lirik & latar", "Lyrics & background"), help = com.faris.island.core.Lang.tr("Lirik di panel musik dan gambar latar dari sampul album atau foto profil.", "Lyrics in the music panel and the background image from the album cover or profile photo."))
            GroupCard {
                SwitchRow(
                    pos = RowPos.First,
                    icon = Icons.Rounded.FormatLineSpacing,
                    iconColor = Tile.Pink,
                    title = com.faris.island.core.Lang.t("Tampilkan lirik di panel expand"),
                    subtitle = com.faris.island.core.Lang.t("Menampilkan lirik berjalan saat lagu diputar"),
                    checked = settings.showLyrics,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(showLyrics = v) } }
                )
                Reveal(settings.showLyrics) {
                    SliderGroup("Ukuran & ketebalan lirik") {
                        SettingSlider(
                            title = com.faris.island.core.Lang.t("Ukuran font lirik"), valueText = "${settings.lyricFontSize} sp",
                            value = settings.lyricFontSize.toFloat(), range = 9f..22f, default = defaults.lyricFontSize.toFloat(),
                            onChange = { v -> onUpdateSettings { it.copy(lyricFontSize = v.toInt()) } }
                        )
                        SettingSlider(
                            title = com.faris.island.core.Lang.t("Ketebalan font lirik"), valueText = "${settings.lyricFontWeight}",
                            value = settings.lyricFontWeight.toFloat(), range = 300f..900f, default = defaults.lyricFontWeight.toFloat(),
                            onChange = { v -> onUpdateSettings { it.copy(lyricFontWeight = v.toInt()) } }
                        )
                    }
                }
                SwitchRow(
                    pos = RowPos.Middle,
                    icon = Icons.Rounded.DeveloperMode,
                    iconColor = Tile.Green,
                    title = com.faris.island.core.Lang.t("Lirik gaya kode (Eksperimental)"),
                    subtitle = com.faris.island.core.Lang.t("Lirik tampil seperti kode di VS Code"),
                    checked = settings.codeLyricStyle,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(codeLyricStyle = v) } }
                )
                SwitchRow(
                    pos = RowPos.Middle,
                    icon = Icons.Rounded.Album,
                    iconColor = Tile.Blue,
                    title = com.faris.island.core.Lang.t("Latar album / avatar"),
                    subtitle = com.faris.island.core.Lang.t("Cover lagu & foto profil sebagai background"),
                    checked = settings.showAlbumBackground,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(showAlbumBackground = v) } }
                )
                Reveal(settings.showAlbumBackground) {
                    SliderGroup("Opasitas artwork") {
                        SettingSlider(
                            title = com.faris.island.core.Lang.t("Opasitas artwork"), valueText = "${(settings.backgroundOpacity * 100).toInt()}%",
                            value = settings.backgroundOpacity, range = 0f..1f, default = defaults.backgroundOpacity,
                            onChange = { v -> onUpdateSettings { it.copy(backgroundOpacity = v) } }
                        )
                    }
                }
            }
        }

        if (settingsTab == 1) {
            Spacer(Modifier.height(18.dp))
            SectionLabel(com.faris.island.core.Lang.t("Capsule & posisi"), help = com.faris.island.core.Lang.tr("Mengatur bentuk, ukuran, dan posisi capsule agar pas dengan kamera depan HP Anda. Geser sedikit demi sedikit sambil melihat layar.", "Adjust the capsule shape, size, and position to fit your front camera. Move it slowly while watching the screen."))
            GroupCard {
                Column(Modifier.padding(16.dp)) {
                    Text(com.faris.island.core.Lang.t("Bentuk kapsul"), color = Ui.Text, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(8.dp))
                    ChipRow(
                        options = listOf("Pil", "Notch iPhone", "Atas tajam"),
                        selected = when {
                            settings.iphoneNotchEnabled -> "Notch iPhone"
                            settings.sharpNotch -> "Atas tajam"
                            else -> "Pil"
                        },
                        onSelect = { lbl ->
                            onUpdateSettings { s ->
                                when (lbl) {
                                    "Notch iPhone" -> s.copy(iphoneNotchEnabled = true, sharpNotch = false)
                                    "Atas tajam" -> s.copy(iphoneNotchEnabled = false, sharpNotch = true)
                                    else -> s.copy(iphoneNotchEnabled = false, sharpNotch = false)
                                }
                            }
                        }
                    )
                    Hint(
                        com.faris.island.core.Lang.t("Pil: gaya iPhone 17 / 18 Pro. Notch iPhone: dua telinga di kiri dan kanan. ") +
                            com.faris.island.core.Lang.t("Atas tajam: sudut atas rata menempel ke tepi layar.")
                    )
                }
                SliderGroup("Posisi & ukuran capsule potret") {
                    SettingSlider(
                        title = com.faris.island.core.Lang.t("Geser capsule kiri/kanan (potret, offset X)"), valueText = "${settings.offsetX} dp",
                        value = settings.offsetX.toFloat(), range = -120f..120f, default = defaults.offsetX.toFloat(),
                        onChange = { v -> onUpdateSettings { it.copy(offsetX = v.toInt()) } }
                    )
                    SettingSlider(
                        title = com.faris.island.core.Lang.t("Geser capsule atas/bawah (potret, offset Y)"), valueText = "${settings.offsetY} dp",
                        value = settings.offsetY.toFloat(), range = 0f..48f, default = defaults.offsetY.toFloat(),
                        onChange = { v -> onUpdateSettings { it.copy(offsetY = v.toInt()) } }
                    )
                    SettingSlider(
                        title = com.faris.island.core.Lang.t("Lebar capsule potret"), valueText = "${settings.iphoneNotchWidth} dp",
                        value = settings.iphoneNotchWidth.toFloat(),
                        range = com.faris.island.core.CutoutProfile.PORTRAIT_WIDTH_MIN_DP.toFloat()..com.faris.island.core.CutoutProfile.PORTRAIT_WIDTH_MAX_DP.toFloat(),
                        default = com.faris.island.core.CutoutProfile.PORTRAIT_WIDTH_DEFAULT_DP.toFloat(),
                        onChange = { v -> onUpdateSettings { it.copy(iphoneNotchWidth = v.toInt()) } }
                    )
                    SettingSlider(
                        title = com.faris.island.core.Lang.t("Tinggi capsule potret"), valueText = "${settings.iphoneNotchHeight} dp",
                        value = settings.iphoneNotchHeight.toFloat(),
                        range = com.faris.island.core.CutoutProfile.PORTRAIT_HEIGHT_MIN_DP.toFloat()..com.faris.island.core.CutoutProfile.PORTRAIT_HEIGHT_MAX_DP.toFloat(),
                        default = com.faris.island.core.CutoutProfile.PORTRAIT_HEIGHT_DEFAULT_DP.toFloat(),
                        onChange = { v -> onUpdateSettings { it.copy(iphoneNotchHeight = v.toInt()) } }
                    )
                }
                Reveal(settings.iphoneNotchEnabled) {
                    // AnimatedVisibility menumpuk isinya seperti Box; bungkus Column agar baris tersusun vertikal.
                    Column(Modifier.fillMaxWidth()) {
                    SwitchRow(
                        pos = RowPos.Middle,
                        icon = Icons.Rounded.Bedtime,
                        iconColor = Tile.Orange,
                        title = com.faris.island.core.Lang.t("Sembunyikan saat idle"),
                        subtitle = com.faris.island.core.Lang.t("Capsule hilang saat tidak ada aktivitas. Hemat baterai"),
                        checked = settings.hideNotchWhenIdle,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(hideNotchWhenIdle = v) } }
                    )
                    SwitchRow(
                        pos = RowPos.Last,
                        icon = Icons.Rounded.Visibility,
                        iconColor = Tile.Blue,
                        title = com.faris.island.core.Lang.t("Mata di capsule idle"),
                        subtitle = com.faris.island.core.Lang.t("Saat capsule tampil diam, matanya melirik ke jari di seluruh layar. Butuh Shizuku aktif. Hanya melihat, tidak ada aksi"),
                        checked = settings.idleEyes,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(idleEyes = v) } }
                    )
                    }
                }
            }
        }

        if (settingsTab == 1) {
            Spacer(Modifier.height(18.dp))
            SectionLabel(com.faris.island.core.Lang.tr("Hiasan musik", "Music decorations"), help = com.faris.island.core.Lang.tr("Animasi kecil yang ikut bergerak saat musik diputar. Hanya hiasan.", "Small animations that move while music plays. Decorative only."))
            GroupCard {
                SwitchRow(
                    pos = RowPos.First,
                    icon = Icons.Rounded.GraphicEq,
                    iconColor = Tile.Green,
                    title = com.faris.island.core.Lang.t("Ombak di kapsul"),
                    subtitle = com.faris.island.core.Lang.t("Ombak bergerak saat musik diputar"),
                    checked = settings.musicWave,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(musicWave = v) } }
                )
                SwitchRow(
                    pos = RowPos.Middle,
                    icon = Icons.Rounded.Waves,
                    iconColor = Tile.Green,
                    title = com.faris.island.core.Lang.t("Bar progres bergelombang"),
                    subtitle = com.faris.island.core.Lang.t("Bar progres di panel jadi ombak. Mati = lurus"),
                    checked = settings.progressWave,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(progressWave = v) } }
                )
                SwitchRow(
                    pos = RowPos.Middle,
                    icon = Icons.Rounded.Face,
                    iconColor = Tile.Green,
                    title = com.faris.island.core.Lang.t("Kucing di panel"),
                    subtitle = com.faris.island.core.Lang.t("Kucing headphone di panel expand potret, ekspresinya mengikuti lagu"),
                    checked = settings.catCompanion,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(catCompanion = v) } }
                )
                SwitchRow(
                    pos = RowPos.Last,
                    icon = Icons.Rounded.Apps,
                    iconColor = Tile.Green,
                    title = com.faris.island.core.Lang.t("Pixel di landscape"),
                    subtitle = com.faris.island.core.Lang.t("Pixel slime di lirik kapsul landscape, ikut berjoget saat musik diputar"),
                    checked = settings.pixelCompanion,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(pixelCompanion = v) } }
                )
            }
        }

        if (settingsTab == 1) {
            Spacer(Modifier.height(18.dp))
            SectionLabel(com.faris.island.core.Lang.tr("Panel expand", "Expanded panel"), help = com.faris.island.core.Lang.tr("Ukuran panel besar yang muncul saat capsule dibuka.", "Size of the large panel that opens when the capsule expands."))
            GroupCard {
                SliderGroup("Ukuran panel expand") {
                    SettingSlider(
                        title = com.faris.island.core.Lang.t("Lebar panel expand (potret)"), valueText = "${settings.expandedWidth.coerceAtMost(screenWidthDp)} dp / maks. $screenWidthDp dp",
                        value = settings.expandedWidth.toFloat(), range = 220f..screenWidthDp.toFloat().coerceAtLeast(240f), default = defaults.expandedWidth.toFloat(),
                        onChange = { v -> onUpdateSettings { it.copy(expandedWidth = v.toInt()) } }
                    )
                    SettingSlider(
                        title = com.faris.island.core.Lang.t("Tinggi minimum panel expand (potret)"),
                        valueText = if (settings.expandedMinHeight == 0) "Auto" else "${settings.expandedMinHeight} dp",
                        value = settings.expandedMinHeight.toFloat(), range = 0f..420f, default = defaults.expandedMinHeight.toFloat(),
                        onChange = { v -> onUpdateSettings { it.copy(expandedMinHeight = v.toInt()) } }
                    )
                    SettingSlider(
                        title = com.faris.island.core.Lang.t("Kelengkungan sudut panel expand"), valueText = "${settings.expandedCornerRadius} dp",
                        value = settings.expandedCornerRadius.toFloat(), range = 8f..48f, default = defaults.expandedCornerRadius.toFloat(),
                        onChange = { v -> onUpdateSettings { it.copy(expandedCornerRadius = v.toInt()) } }
                    )
                    SettingSlider(
                        title = com.faris.island.core.Lang.t("Jarak panel expand dari capsule (potret)"), valueText = "${settings.expandedOffsetY} dp",
                        value = settings.expandedOffsetY.toFloat(), range = 0f..80f, default = defaults.expandedOffsetY.toFloat(),
                        onChange = { v -> onUpdateSettings { it.copy(expandedOffsetY = v.toInt()) } }
                    )
                }
            }
        }

        if (settingsTab == 1) {
            Spacer(Modifier.height(18.dp))
            SectionLabel(com.faris.island.core.Lang.tr("Status bar", "Status bar"), help = com.faris.island.core.Lang.tr("Menyembunyikan ikon notifikasi biasa di bilah atas agar tidak bertumpuk dengan capsule. Perlu Shizuku.", "Hides regular notification icons in the top bar so they do not overlap the capsule. Requires Shizuku."))
            GroupCard {
                SwitchRow(
                    pos = RowPos.Single,
                    icon = Icons.Rounded.DoneAll,
                    iconColor = Tile.Purple,
                    title = com.faris.island.core.Lang.t("Bersihkan ikon status bar"),
                    subtitle = when (shizukuStatus) {
                        ShizukuStatus.READY -> com.faris.island.core.Lang.t("Sembunyikan ikon notifikasi biasa via Shizuku. Saat mode hanya musik aktif, ikon tetap tampil dan hanya capsule bawaan ROM (Now Bar, live alert, island) yang disembunyikan, saat musik diputar dan layar tidak terkunci. Indikator privasi, rekam layar, dan cast tetap dikendalikan Android.")
                        ShizukuStatus.NOT_RUNNING -> com.faris.island.core.Lang.t("Shizuku terpasang tetapi belum berjalan · ketuk untuk membukanya")
                        ShizukuStatus.PERMISSION_REQUIRED -> com.faris.island.core.Lang.t("Izin Shizuku belum diberikan · ketuk untuk mengizinkan")
                        ShizukuStatus.NOT_INSTALLED -> com.faris.island.core.Lang.t("Shizuku belum terpasang · ketuk untuk memasang")
                    },
                    checked = settings.hideStatusIcons,
                    onCheckedChange = { v ->
                        if (v) onRequestShizuku()
                        onUpdateSettings { it.copy(hideStatusIcons = v) }
                    }
                )
            }
        }

        if (settingsTab == 2) {
            Spacer(Modifier.height(18.dp))
            SectionLabel(com.faris.island.core.Lang.tr("Cakupan", "Coverage"))
            GroupCard {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        com.faris.island.core.Lang.t("Hanya pemutaran media dan notifikasi WhatsApp yang diproses. Notifikasi dari aplikasi lain serta kategori panggilan, alarm, dan navigasi diabaikan."),
                        color = Ui.Sub,
                        fontSize = 13.sp,
                        lineHeight = 18.sp
                    )
                }
            }
        }

        if (settingsTab == 2) {
            Spacer(Modifier.height(18.dp))
            SectionLabel(com.faris.island.core.Lang.tr("Musik saja", "Music only"))
            GroupCard {
                SwitchRow(
                    pos = RowPos.Single,
                    icon = Icons.Rounded.LibraryMusic,
                    iconColor = Tile.Green,
                    title = com.faris.island.core.Lang.t("Hanya tampil saat ada musik"),
                    subtitle = com.faris.island.core.Lang.tr("Banner, indikator pesan, dan panggilan disembunyikan. Kapsul tetap tampil saat ada notifikasi. Tanpa musik, overlay dilepas.", "Banners, message indicators, and calls are hidden. The capsule stays visible when a notification arrives. Without music, the overlay is removed."),
                    checked = settings.musicOnly,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(musicOnly = v) } }
                )
            }
        }

        if (settingsTab == 2) {
            Spacer(Modifier.height(18.dp))
            SectionLabel(com.faris.island.core.Lang.t("Banner WhatsApp"), help = com.faris.island.core.Lang.tr("Banner pesan masuk. Banner standar lebih besar dan mudah dibaca; compact lebih ringkas.", "Incoming message banners. Standard is larger and easier to read; compact is shorter."))
            GroupCard {
                SwitchRow(
                    pos = RowPos.First,
                    icon = Icons.Rounded.ViewAgenda,
                    iconColor = Tile.Green,
                    title = com.faris.island.core.Lang.t("Compact banner"),
                    subtitle = com.faris.island.core.Lang.t("Banner notifikasi horizontal yang lebih pendek"),
                    checked = settings.compactBanner,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(compactBanner = v) } }
                )
                SwitchRow(
                    pos = RowPos.Middle,
                    icon = Icons.Rounded.AlignHorizontalLeft,
                    iconColor = Tile.Green,
                    title = com.faris.island.core.Lang.t("Indikator WhatsApp di kiri"),
                    subtitle = if (settings.whatsAppIndicatorLeft) com.faris.island.core.Lang.t("Penanda pesan belum dibaca di sisi kiri capsule") else com.faris.island.core.Lang.t("Penanda pesan belum dibaca di sisi kanan capsule"),
                    checked = settings.whatsAppIndicatorLeft,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(whatsAppIndicatorLeft = v) } }
                )
                SliderGroup("Ukuran & durasi banner") {
                    SettingSlider(
                        title = com.faris.island.core.Lang.t("Lebar banner compact"),
                        valueText = "${settings.compactBannerWidth} dp / maks. $maxBannerWidthDp dp",
                        value = settings.compactBannerWidth.coerceIn(180, maxBannerWidthDp).toFloat(),
                        range = 180f..maxBannerWidthDp.toFloat().coerceAtLeast(181f),
                        default = defaults.compactBannerWidth.toFloat().coerceAtMost(maxBannerWidthDp.toFloat()),
                        onChange = { v -> onUpdateSettings { it.copy(compactBannerWidth = v.toInt()) } }
                    )
                    SettingSlider(
                        title = com.faris.island.core.Lang.t("Lebar banner standar"),
                        valueText = "${settings.standardBannerWidth} dp / maks. $maxBannerWidthDp dp",
                        value = settings.standardBannerWidth.coerceIn(200, maxBannerWidthDp).toFloat(),
                        range = 200f..maxBannerWidthDp.toFloat().coerceAtLeast(201f),
                        default = defaults.standardBannerWidth.toFloat().coerceAtMost(maxBannerWidthDp.toFloat()),
                        onChange = { v -> onUpdateSettings { it.copy(standardBannerWidth = v.toInt()) } }
                    )
                    // Height controls are separate because compact and standard banners use different layouts.
                    if (settings.compactBanner) {
                        SettingSlider(
                            title = com.faris.island.core.Lang.t("Tinggi banner compact"), valueText = "${settings.compactBannerHeight} dp",
                            value = settings.compactBannerHeight.toFloat(), range = 48f..104f, default = defaults.compactBannerHeight.toFloat(),
                            onChange = { v -> onUpdateSettings { it.copy(compactBannerHeight = v.toInt()) } }
                        )
                    } else {
                        SettingSlider(
                            title = com.faris.island.core.Lang.t("Tinggi banner standar"), valueText = "${settings.standardBannerHeight} dp",
                            value = settings.standardBannerHeight.toFloat(), range = 64f..180f, default = defaults.standardBannerHeight.toFloat(),
                            onChange = { v -> onUpdateSettings { it.copy(standardBannerHeight = v.toInt()) } }
                        )
                    }
                    SettingSlider(
                        title = com.faris.island.core.Lang.t("Ukuran teks banner"), valueText = "${settings.bannerFontSize} sp",
                        value = settings.bannerFontSize.toFloat(), range = 10f..20f, default = defaults.bannerFontSize.toFloat(),
                        onChange = { v -> onUpdateSettings { it.copy(bannerFontSize = v.toInt()) } }
                    )
                    SettingSlider(
                        title = com.faris.island.core.Lang.t("Ketebalan teks banner"), valueText = "${settings.bannerFontWeight}",
                        value = settings.bannerFontWeight.toFloat(), range = 300f..900f, default = defaults.bannerFontWeight.toFloat(),
                        onChange = { v -> onUpdateSettings { it.copy(bannerFontWeight = v.toInt()) } }
                    )
                    SettingSlider(
                        title = com.faris.island.core.Lang.t("Durasi banner"), valueText = String.format("%.1f detik", settings.whatsAppBannerMs / 1000f),
                        value = settings.whatsAppBannerMs / 1000f, range = 1.5f..10f, default = defaults.whatsAppBannerMs / 1000f,
                        onChange = { v -> onUpdateSettings { it.copy(whatsAppBannerMs = (v * 2).toInt() * 500) } }
                    )
                    Hint(com.faris.island.core.Lang.t("Setelah durasi habis, banner menutup otomatis. Pesan tetap tersimpan pada indikator di samping capsule."))
                }
            }
        }

        if (settingsTab == 2) {
            Spacer(Modifier.height(18.dp))
            SectionLabel(com.faris.island.core.Lang.t("Mode game (landscape)"), help = com.faris.island.core.Lang.tr("Kapsul dan panel saat HP dimiringkan ke landscape, misalnya saat bermain game.", "Capsule and panel when the phone is turned to landscape, for example while gaming."))
            GroupCard {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(com.faris.island.core.Lang.t("Bentuk panel expand (landscape)"), color = Ui.Text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Ui.Bg).padding(4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("NOTCH" to "Notch", "CAPSULE" to "Capsule").forEach { (value, label) ->
                            val selected = settings.gameExpandedStyle == value
                            Box(Modifier.weight(1f).clip(RoundedCornerShape(10.dp))
                                .background(if (selected) Ui.Primary else Ui.IconBg)
                                .clickable { onUpdateSettings { it.copy(gameExpandedStyle = value) } }
                                .padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                                Text(label, color = if (selected) Ui.OnPrimary else Ui.Text, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            }
                        }
                    }
                }
                SliderGroup("Ukuran kapsul & skala game") {
                    SettingSlider(
                        title = com.faris.island.core.Lang.t("Lebar dasar kapsul game"), valueText = "~${GameCapsuleSizing.adaptiveBaseWidthDp(settings.gameCapsuleWidth)} dp",
                        value = settings.gameCapsuleWidth.toFloat(), range = GAME_CAPSULE_MIN_DP.toFloat()..GAME_CAPSULE_MAX_DP.toFloat(),
                        default = defaults.gameCapsuleWidth.toFloat(),
                        onChange = { v -> onUpdateSettings { it.copy(gameCapsuleWidth = v.toInt()) } }
                    )
                    SettingSlider(
                        title = com.faris.island.core.Lang.t("Tinggi kapsul game"), valueText = "${settings.gameCapsuleHeight} dp",
                        value = settings.gameCapsuleHeight.toFloat(), range = GAME_CAPSULE_HEIGHT_MIN_DP.toFloat()..GAME_CAPSULE_HEIGHT_MAX_DP.toFloat(),
                        default = GAME_CAPSULE_HEIGHT_DEFAULT_DP.toFloat(),
                        onChange = { v -> onUpdateSettings { it.copy(gameCapsuleHeight = v.toInt()) } }
                    )
                    SettingSlider(
                        title = com.faris.island.core.Lang.t("Skala UI mode game"), valueText = "${settings.gameUiScalePct}%",
                        value = settings.gameUiScalePct.toFloat(), range = 80f..130f,
                        default = 90f,
                        onChange = { v -> onUpdateSettings { it.copy(gameUiScalePct = (v.toInt() / 5) * 5) } }
                    )
                    Hint(com.faris.island.core.Lang.t("Kapsul melebar sebentar saat lirik panjang, lalu kembali ke lebar pengaturan. Panel expand 1,72× lebar kapsul."))
                }
            }
        }

        if (settingsTab == 2) {
            Spacer(Modifier.height(18.dp))
            SectionLabel(com.faris.island.core.Lang.tr("Kontrol & gesture", "Controls & gestures"), help = com.faris.island.core.Lang.tr("Gerakan jari di capsule: geser kiri/kanan untuk ganti lagu, geser ke atas untuk membuka.", "Finger gestures on the capsule: swipe left/right to change tracks, swipe up to expand."))
            GroupCard {
                SwitchRow(
                    pos = RowPos.First,
                    icon = Icons.Rounded.SkipNext,
                    iconColor = Tile.Blue,
                    title = com.faris.island.core.Lang.t("Swipe ganti lagu"),
                    subtitle = com.faris.island.core.Lang.t("Geser kiri/kanan di capsule musik untuk lagu berikut/sebelumnya"),
                    checked = settings.swipeTracks,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(swipeTracks = v) } }
                )
                SwitchRow(
                    pos = RowPos.Middle,
                    icon = Icons.Rounded.SwipeVertical,
                    iconColor = Tile.Teal,
                    title = com.faris.island.core.Lang.t("Swipe expand"),
                    subtitle = com.faris.island.core.Lang.t("Geser ke atas di capsule untuk membuka island"),
                    checked = settings.swipeExpand,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(swipeExpand = v) } }
                )
                Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(com.faris.island.core.Lang.t("Tap"), color = Ui.Text, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    ChipRow(
                        options = TapAction.entries.map { it.label },
                        selected = settings.tapAction.label,
                        perRow = 3,
                        onSelect = { lbl -> onUpdateSettings { s -> s.copy(tapAction = TapAction.entries.first { it.label == lbl }) } }
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(com.faris.island.core.Lang.t("Double tap"), color = Ui.Text, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    ChipRow(
                        options = TapAction.entries.map { it.label },
                        selected = settings.doubleTapAction.label,
                        perRow = 3,
                        onSelect = { lbl -> onUpdateSettings { s -> s.copy(doubleTapAction = TapAction.entries.first { it.label == lbl }) } }
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(com.faris.island.core.Lang.t("Long press"), color = Ui.Text, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    ChipRow(
                        options = TapAction.entries.map { it.label },
                        selected = settings.longPressAction.label,
                        perRow = 3,
                        onSelect = { lbl -> onUpdateSettings { s -> s.copy(longPressAction = TapAction.entries.first { it.label == lbl }) } }
                    )
                    Hint(
                        buildString {
                            append(com.faris.island.core.Lang.t("Berlaku di semua tampilan capsule. "))
                            if (settings.doubleTapAction == TapAction.NOTHING) append(com.faris.island.core.Lang.t("Double tap mati, jadi tap merespons langsung tanpa jeda. "))
                            append(com.faris.island.core.Lang.t("Putar/Jeda dan Berikutnya hanya untuk musik; pada notifikasi WhatsApp, gesture membuka island."))
                        }
                    )
                }
                SettingsRow(
                    pos = RowPos.Last,
                    icon = Icons.Rounded.TouchApp,
                    iconColor = Tile.Purple,
                    title = com.faris.island.core.Lang.t("Coba gesture di island"),
                    subtitle = com.faris.island.core.Lang.t("Tampilkan demo musik, lalu coba tap, double tap, long press, dan swipe"),
                    onClick = { onDemoScenario("media") }
                )
            }
        }

        if (settingsTab == 3) {
            Spacer(Modifier.height(18.dp))
            SectionLabel(com.faris.island.core.Lang.t("Animasi"), help = com.faris.island.core.Lang.tr("Gaya dan kecepatan gerak buka-tutup panel. Kecepatan lebih kecil berarti gerak lebih santai.", "Style and speed of the panel open and close motion. Lower speed means a calmer motion."))
            GroupCard {
                Column(Modifier.padding(16.dp)) {
                    Hint(com.faris.island.core.Lang.t("Mode langsung mematikan gerak morph"))
                    Spacer(Modifier.height(12.dp))
                    Text(com.faris.island.core.Lang.t("Mesin animasi"), color = Ui.Text, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(8.dp))
                    ChipRow(
                        options = listOf(com.faris.island.core.Lang.t("Bawaan"), com.faris.island.core.Lang.t("Sederhana")),
                        selected = if (settings.motionEngine == com.faris.island.core.MotionEngine.SIMPLE) com.faris.island.core.Lang.t("Sederhana") else com.faris.island.core.Lang.t("Bawaan"),
                        onSelect = { value ->
                            onUpdateSettings { it.copy(motionEngine = if (value == com.faris.island.core.Lang.t("Sederhana")) com.faris.island.core.MotionEngine.SIMPLE else com.faris.island.core.MotionEngine.BUILTIN) }
                        }
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(com.faris.island.core.Lang.t("Gaya transisi"), color = Ui.Text, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(8.dp))
                    ChipRow(
                        options = listOf("Pegas", "Langsung"),
                        selected = if (settings.expandStyle == ExpandStyle.INSTANT) "Langsung" else "Pegas",
                        onSelect = { value ->
                            onUpdateSettings { it.copy(expandStyle = if (value == "Langsung") ExpandStyle.INSTANT else ExpandStyle.SPRING) }
                        }
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(com.faris.island.core.Lang.t("Pantulan"), color = Ui.Text, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(8.dp))
                    ChipRow(
                        options = listOf("Mati", "Tenang", "Sedang", "Jelly"),
                        selected = when (settings.elasticity) {
                            Elasticity.NONE -> "Mati"
                            Elasticity.HIGH -> "Jelly"
                            Elasticity.MEDIUM -> "Sedang"
                            Elasticity.LOW -> "Tenang"
                        },
                        onSelect = { lbl ->
                            val e = when (lbl) {
                                "Mati" -> Elasticity.NONE
                                "Jelly" -> Elasticity.HIGH
                                "Sedang" -> Elasticity.MEDIUM
                                else -> Elasticity.LOW
                            }
                            onUpdateSettings { it.copy(elasticity = e) }
                        }
                    )
                    Spacer(Modifier.height(16.dp))
                    Text(com.faris.island.core.Lang.t("Gaya pantulan"), color = Ui.Text, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Hint(
                        if (settings.bounceStyle == BounceStyle.CLASSIC) "Hanya naik-turun."
                        else "Sisi ikut melar saat memantul."
                    )
                    Spacer(Modifier.height(8.dp))
                    ChipRow(
                        options = listOf("Lama", "Baru"),
                        selected = if (settings.bounceStyle == BounceStyle.CLASSIC) "Lama" else "Baru",
                        onSelect = { value ->
                            onUpdateSettings { it.copy(bounceStyle = if (value == "Lama") BounceStyle.CLASSIC else BounceStyle.SQUASH) }
                        }
                    )
                }
                SliderGroup("Kecepatan & kekuatan gerak") {
                    if (settings.bounceStyle == BounceStyle.SQUASH) {
                        Row(Modifier.fillMaxWidth()) {
                            // Garis aksen tipis agar slider terbaca sebagai bagian dari gaya Baru.
                            Box(
                                Modifier
                                    .padding(start = 2.dp, end = 10.dp)
                                    .width(2.dp)
                                    .height(44.dp)
                                    .clip(RoundedCornerShape(1.dp))
                                    .background(Brush.verticalGradient(listOf(Tile.Teal, Tile.Purple)))
                            )
                            SettingSlider(
                                title = com.faris.island.core.Lang.tr("Kekuatan sisi", "Side strength"),
                                valueText = "%d%%".format((settings.sideSquash * 100f).toInt()),
                                value = settings.sideSquash, range = 0f..1f, default = defaults.sideSquash,
                                onChange = { v -> onUpdateSettings { it.copy(sideSquash = v) } },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    SettingSlider(
                        title = com.faris.island.core.Lang.t("Kecepatan animasi island"), valueText = "%.1fx".format(settings.animationSpeed),
                        value = settings.animationSpeed, range = 0.05f..2f, default = defaults.animationSpeed,
                        onChange = { v -> onUpdateSettings { it.copy(animationSpeed = v) } }
                    )
                    SettingSlider(
                        title = com.faris.island.core.Lang.tr("Kecepatan animasi landscape", "Landscape animation speed"),
                        valueText = "%.1fx".format(settings.landscapeAnimationSpeed),
                        value = settings.landscapeAnimationSpeed, range = 0.05f..2f, default = defaults.landscapeAnimationSpeed,
                        onChange = { v -> onUpdateSettings { it.copy(landscapeAnimationSpeed = v) } }
                    )
                }
            }
        }

        if (settingsTab == 3) {
            Spacer(Modifier.height(18.dp))
            var liquidOpen by rememberSaveable { mutableStateOf(false) }
            SectionAutoOpen("Gerak lentur") { liquidOpen = true }
            CollapsibleHeader(com.faris.island.core.Lang.t("Gerak lentur"), open = liquidOpen, help = com.faris.island.core.Lang.tr("Efek gerak lentur saat panel terbuka. Hanya hiasan; mematikannya menghemat baterai.", "Flexible motion effect when the panel is opens. Decorative only; turning it off saves battery.")) { liquidOpen = !liquidOpen }
            AnimatedVisibility(visible = liquidOpen) {
            GroupCard {
                SwitchRow(
                    pos = RowPos.First,
                    icon = Icons.Rounded.WaterDrop,
                    iconColor = Tile.Teal,
                    title = com.faris.island.core.Lang.t("Ekspansi lentur"),
                    subtitle = com.faris.island.core.Lang.t("Konten tumbuh dari bentuk sebelumnya"),
                    checked = settings.liquidExpand,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(liquidExpand = v) } }
                )
                Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SettingSlider(
                        title = com.faris.island.core.Lang.t("Refraksi tepi (edge lens)"), valueText = "${(settings.edgeLensStrength * 100).toInt()}%",
                        value = settings.edgeLensStrength, range = 0f..1f, default = defaults.edgeLensStrength,
                        onChange = { v -> onUpdateSettings { it.copy(edgeLensStrength = v) } }
                    )
                }
            }
            }

        }

        if (settingsTab == 3) {
            Spacer(Modifier.height(18.dp))
            var glassOpen by rememberSaveable { mutableStateOf(false) }
            CollapsibleHeader(com.faris.island.core.Lang.t("Material permukaan"), open = glassOpen, help = com.faris.island.core.Lang.tr("Kilau, pantulan, dan tepi permukaan. Nilai besar terlihat lebih mewah tetapi lebih berat untuk HP lama.", "Shine, reflection, and surface edges. High values look richer but are heavier on older phones.")) { glassOpen = !glassOpen }
            AnimatedVisibility(visible = glassOpen) {
            GroupCard {
                // performance modes are explained side by side and never confused with glass looks.
                Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        GlassSlider("Kejernihan material", settings.glassConfig.transparency, 0f..1f, defaults.glassConfig.transparency) { v ->
                            onUpdateSettings { it.copy(glassConfig = it.glassConfig.copy(transparency = v)) }
                        },
                        GlassSlider("Lapisan putih", settings.glassConfig.whiteOpacity, 0f..0.85f, defaults.glassConfig.whiteOpacity) { v ->
                            onUpdateSettings { it.copy(glassConfig = it.glassConfig.copy(whiteOpacity = v)) }
                        },
                        GlassSlider("Opasitas permukaan", settings.glassSurfaceOpacity, 0f..1f, defaults.glassSurfaceOpacity) { v ->
                            onUpdateSettings { it.copy(glassSurfaceOpacity = v) }
                        },
                        GlassSlider("Pantulan ambient", settings.glassConfig.ambientReflection, 0f..1f, defaults.glassConfig.ambientReflection) { v ->
                            onUpdateSettings { it.copy(glassConfig = it.glassConfig.copy(ambientReflection = v)) }
                        }
                    ).filter { !com.faris.island.core.DeviceProfile.lowEndRender }.forEach { g ->
                        SettingSlider(
                            title = g.title,
                            valueText = "${(g.value * 100).toInt()}%",
                            value = g.value,
                            range = g.range,
                            default = g.default,
                            onChange = g.onChange
                        )
                    }
                    Text(
                        com.faris.island.core.Lang.t("Kembalikan default permukaan"),
                        color = Ui.Text,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .padding(top = 6.dp)
                            .clickable {
                                onUpdateSettings {
                                    it.copy(
                                        glassConfig = defaults.glassConfig,
                                        glassSurfaceOpacity = defaults.glassSurfaceOpacity,
                                        backgroundOpacity = defaults.backgroundOpacity,
                                        edgeLensStrength = defaults.edgeLensStrength
                                    )
                                }
                            }
                    )
                }
            }
            }

        }

        if (settingsTab == 3) {
            Spacer(Modifier.height(18.dp))
            SectionLabel(com.faris.island.core.Lang.t("Haptik"), help = com.faris.island.core.Lang.tr("Getaran halus saat menyentuh. Matikan bila ingin lebih hemat baterai.", "Light vibration on touch. Turn off to save battery."))
            GroupCard {
                SwitchRow(
                        pos = RowPos.Single,
                        icon = Icons.Rounded.Vibration,
                        iconColor = Tile.Purple,
                        title = com.faris.island.core.Lang.t("Getaran halus"),
                        subtitle = com.faris.island.core.Lang.t("Getar ringan saat berinteraksi"),
                        checked = settings.hapticsEnabled,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(hapticsEnabled = v) } }
                    )
            }
            Spacer(Modifier.height(18.dp))
            SectionLabel(com.faris.island.core.Lang.t("Kartu musik · Gaya Baru"))
            GroupCard {
                SwitchRow(
                    pos = RowPos.First,
                    icon = Icons.Rounded.NewReleases,
                    iconColor = Tile.Purple,
                    title = com.faris.island.core.Lang.t("Gaya Baru (Eksperimental)"),
                    subtitle = com.faris.island.core.Lang.t("Permukaan ikut bergerak saat HP dimiringkan. Butuh Android 13"),
                    checked = settings.newMusicStyle,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(newMusicStyle = v) } }
                )
                Reveal(settings.newMusicStyle) { Column {
                SwitchRow(
                    pos = RowPos.Middle,
                    icon = Icons.Rounded.Image,
                    iconColor = Tile.Purple,
                    title = com.faris.island.core.Lang.t("Latar gambar redup"),
                    subtitle = com.faris.island.core.Lang.t("Gambar album jadi latar redup"),
                    checked = settings.newPlayerWaves,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(newPlayerWaves = v) } }
                )
                SwitchRow(
                    pos = RowPos.Last,
                    icon = Icons.Rounded.Gradient,
                    iconColor = Tile.Purple,
                    title = com.faris.island.core.Lang.t("Gradien warna"),
                    subtitle = com.faris.island.core.Lang.t("Warna diambil dari gambar album"),
                    checked = settings.newPlayerGradient,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(newPlayerGradient = v) } }
                )
                } }
            }
            Reveal(settings.newMusicStyle) {
                SliderGroup(com.faris.island.core.Lang.t("Permukaan gaya baru")) {
                    SettingSlider(
                        title = com.faris.island.core.Lang.t("Blur latar belakang"),
                        valueText = "${settings.newStyleBlurStrength}%",
                        value = settings.newStyleBlurStrength.toFloat(), range = 0f..100f,
                        default = defaults.newStyleBlurStrength.toFloat(),
                        onChange = { v -> onUpdateSettings { it.copy(newStyleBlurStrength = v.toInt()) } }
                    )
                    SettingSlider(
                        title = com.faris.island.core.Lang.t("Kedalaman tepi"),
                        valueText = "${settings.newStyleDepth}%",
                        value = settings.newStyleDepth.toFloat(), range = 0f..100f,
                        default = defaults.newStyleDepth.toFloat(),
                        onChange = { v -> onUpdateSettings { it.copy(newStyleDepth = v.toInt()) } }
                    )
                    SettingSlider(
                        title = com.faris.island.core.Lang.t("Kepekatan permukaan"),
                        valueText = "${settings.newStyleTintOpacity}%",
                        value = settings.newStyleTintOpacity.toFloat(), range = 20f..100f,
                        default = defaults.newStyleTintOpacity.toFloat(),
                        onChange = { v -> onUpdateSettings { it.copy(newStyleTintOpacity = v.toInt()) } }
                    )
                    Text(com.faris.island.core.Lang.t("Warna permukaan"), color = Ui.Text, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    val tintOptions = listOf(
                        "Putih" to 0xFFFFFFFFL,
                        "Asap" to 0xFF2A2A2EL,
                        "Biru" to 0xFF5B8DEFL,
                        "Ungu" to 0xFF9B6BFFL,
                        "Merah" to 0xFFFF5A6AL,
                        "Hijau" to 0xFF45D18BL,
                    )
                    ChipRow(
                        options = tintOptions.map { com.faris.island.core.Lang.t(it.first) },
                        selected = com.faris.island.core.Lang.t(
                            (tintOptions.firstOrNull { it.second == settings.newCardTint } ?: tintOptions[0]).first
                        ),
                        onSelect = { label ->
                            val pick = tintOptions.firstOrNull { com.faris.island.core.Lang.t(it.first) == label } ?: tintOptions[0]
                            onUpdateSettings { it.copy(newCardTint = pick.second) }
                        },
                        perRow = 3
                    )
                    SettingSlider(
                        title = com.faris.island.core.Lang.t("Garis tepi kartu"),
                        valueText = if (settings.newCardOutlineDp == 0) com.faris.island.core.Lang.t("Mati") else "${settings.newCardOutlineDp} dp",
                        value = settings.newCardOutlineDp.toFloat(), range = 0f..4f, default = defaults.newCardOutlineDp.toFloat(),
                        onChange = { v -> onUpdateSettings { it.copy(newCardOutlineDp = v.toInt()) } }
                    )
                    SettingSlider(
                        title = com.faris.island.core.Lang.t("Opasitas garis tepi"),
                        valueText = "${settings.newCardOutlineOpacity}%",
                        value = settings.newCardOutlineOpacity.toFloat(), range = 0f..100f, default = defaults.newCardOutlineOpacity.toFloat(),
                        onChange = { v -> onUpdateSettings { it.copy(newCardOutlineOpacity = v.toInt()) } }
                    )
                }
            }
            Reveal(settings.newMusicStyle) { Column {
            Spacer(Modifier.height(18.dp))
            SectionLabel(com.faris.island.core.Lang.t("Kartu musik · Sampul"))
            GroupCard {
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Text(com.faris.island.core.Lang.t("Bentuk gambar album"), color = Ui.Text, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Hint(com.faris.island.core.Lang.t("Berputar ikut lagu, atau seperti piringan hitam"))
                    Spacer(Modifier.height(8.dp))
                    val artworkOptions = listOf(
                        NewArtworkStyle.STANDARD to com.faris.island.core.Lang.t("Biasa"),
                        NewArtworkStyle.SPIN to com.faris.island.core.Lang.t("Berputar"),
                        NewArtworkStyle.RECORD to com.faris.island.core.Lang.t("Piringan"),
                    )
                    ChipRow(
                        options = artworkOptions.map { it.second },
                        selected = artworkOptions.first { it.first == settings.newArtworkStyle }.second,
                        onSelect = { label ->
                            val pick = artworkOptions.firstOrNull { it.second == label } ?: artworkOptions[0]
                            onUpdateSettings { it.copy(newArtworkStyle = pick.first) }
                        }
                    )
                }
            }
            } }
            Spacer(Modifier.height(18.dp))
            SectionLabel(com.faris.island.core.Lang.t("Kartu musik · Kilau"), help = com.faris.island.core.Lang.tr("Kilau yang menyapu sekali saat panel terbuka.", "A shine that sweeps once when the panel opens."))
            GroupCard {
                SwitchRow(
                        pos = RowPos.Single,
                        icon = Icons.Rounded.BlurCircular,
                        iconColor = Tile.Purple,
                        title = com.faris.island.core.Lang.t("Kilau saat panel dibuka"),
                        subtitle = com.faris.island.core.Lang.t("Efeknya hanya lewat sekali"),
                        checked = settings.glassSweepEnabled,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(glassSweepEnabled = v) } }
                    )
                    Reveal(settings.glassSweepEnabled) {
                        SliderGroup("Kecerahan & lama sapuan") {
                            SettingSlider(
                                title = com.faris.island.core.Lang.t("Kecerahan kilau sapuan"), valueText = "${(settings.glassSweepOpacity * 100).toInt()}%",
                                value = settings.glassSweepOpacity, range = 0f..1f, default = defaults.glassSweepOpacity,
                                onChange = { v -> onUpdateSettings { it.copy(glassSweepOpacity = v) } }
                            )
                            SettingSlider(
                                title = com.faris.island.core.Lang.t("Lama sapuan"), valueText = "%.1fs".format(settings.glassSweepDurationMs / 1000f),
                                value = settings.glassSweepDurationMs.toFloat(), range = 500f..2600f, default = defaults.glassSweepDurationMs.toFloat(),
                                onChange = { v -> onUpdateSettings { it.copy(glassSweepDurationMs = v.toInt()) } }
                            )
                        }
                    }
            }
        }

        if (settingsTab == 3) {
            Spacer(Modifier.height(18.dp))
            SectionLabel(com.faris.island.core.Lang.tr("Preview & demo", "Preview & demo"), help = com.faris.island.core.Lang.tr("Coba tampilan island tanpa harus memutar lagu sungguhan.", "Try the island look without playing real music."))
            GroupCard {
                val demos = listOf(
                    Triple("media", "Demo pemutar media", com.faris.island.core.Lang.t("Compact, expanded, progress, dan lirik")),
                    Triple("media_paused", com.faris.island.core.Lang.tr("Demo media dijeda", "Paused media demo"), com.faris.island.core.Lang.tr("Tampilan saat lagu berhenti", "Appearance while playback is paused")),
                    Triple("whatsapp", "Demo WhatsApp", com.faris.island.core.Lang.tr("Banner satu pesan", "Single-message banner")),
                    Triple("whatsapp_group", com.faris.island.core.Lang.tr("Demo WhatsApp grup", "WhatsApp group demo"), com.faris.island.core.Lang.t("Tumpukan tiga pesan")),
                    Triple("whatsapp_long", com.faris.island.core.Lang.tr("Demo pesan panjang", "Long message demo"), com.faris.island.core.Lang.t("Teks yang memanjang dan terpotong")),
                    Triple("both", com.faris.island.core.Lang.tr("Demo media + WhatsApp", "Media + WhatsApp demo"), com.faris.island.core.Lang.t("Uji prioritas banner di atas media")),
                    Triple("stop", "Hentikan semua demo", com.faris.island.core.Lang.t("Bersihkan semua contoh di island"))
                )
                demos.forEachIndexed { i, (key, title, sub) ->
                    SettingsRow(
                        pos = when {
                            demos.size == 1 -> RowPos.Single
                            i == 0 -> RowPos.First
                            i == demos.lastIndex -> RowPos.Last
                            else -> RowPos.Middle
                        },
                        icon = Icons.Rounded.PlayArrow,
                        iconColor = Tile.Purple,
                        title = title,
                        subtitle = sub,
                        onClick = { onDemoScenario(key) }
                    )
                }
            }
        }

        // ---- Asisten AI --------------------------------------------------------
        if (settingsTab == 4) {
            Spacer(Modifier.height(18.dp))
            SectionLabel(com.faris.island.core.Lang.tr("Asisten AI", "AI assistant"))
            ExperimentalNote(com.faris.island.core.Lang.t("Fitur AI masih eksperimental: hasil jawaban bisa meleset atau berubah sewaktu-waktu. Tidak ada data yang dikirim tanpa Anda memicunya — kunci API dan teks yang Anda kirim hanya berpindah ke penyedia AI yang Anda pilih sendiri."))
            GroupCard {
                SwitchRow(
                    pos = RowPos.First,
                    icon = Icons.Rounded.AutoAwesome,
                    iconColor = Tile.Purple,
                    title = com.faris.island.core.Lang.t("Asisten AI"),
                    subtitle = com.faris.island.core.Lang.t("Tanya AI langsung dari island. Pilih penyedia dan sambungkan sekali dari sini."),
                    checked = settings.aiEnabled,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(aiEnabled = v) } }
                )
                Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                    // Only the essentials are required for normal chat. Screen reading is optional.
                    val isLocalAi = isLocalAiEndpoint(settings.aiBaseUrl)
                    val setupReady = settings.aiProvider.isNotBlank() &&
                        (settings.aiApiKey.isNotBlank() || isLocalAi) && aiConnectionVerified
                    if (!setupReady) {
                        Column(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                                .background(Tile.Purple.copy(alpha = 0.10f))
                                .padding(horizontal = 10.dp, vertical = 9.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(com.faris.island.core.Lang.t("Hubungkan asisten AI"), color = Ui.Text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            Text(
                                when {
                                    settings.aiProvider.isBlank() -> com.faris.island.core.Lang.t("1. Pilih penyedia AI.")
                                    settings.aiApiKey.isBlank() && !isLocalAi -> com.faris.island.core.Lang.tr("2. Tempel API key dari akun penyedia AI.", "2. Enter the API key from your AI provider account.")
                                    aiSetupBusy -> com.faris.island.core.Lang.t("Sedang memeriksa koneksi dan daftar model…")
                                    else -> com.faris.island.core.Lang.t("3. Tekan ‘Uji koneksi’. Setelah berhasil, pilih model yang tersedia.")
                                },
                                color = Ui.Sub, fontSize = 12.sp, lineHeight = 17.sp
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                    } else {
                        Text(com.faris.island.core.Lang.t("Asisten AI sudah terhubung."), color = Tile.Teal, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(6.dp))
                    }
                    Text(com.faris.island.core.Lang.t("Penyedia AI"), color = Ui.Sub, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(8.dp))
                    val selectedPreset = AI_PROVIDER_PRESETS.firstOrNull {
                        it.id != "custom" && AiClient.canonicalBaseUrl(it.provider, it.baseUrl) == settings.aiBaseUrl
                    } ?: AI_PROVIDER_PRESETS.firstOrNull {
                        it.id != "custom" && it.provider == settings.aiProvider
                    } ?: AI_PROVIDER_PRESETS.last()
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AI_PROVIDER_PRESETS.forEach { preset ->
                            ProviderChip(
                                label = preset.label,
                                selected = preset.id == selectedPreset.id,
                                onClick = {
                                    onUpdateSettings {
                                        if (preset.id == "custom") it.copy(aiProvider = "openai")
                                        else {
                                            val currentPresetUrl = AI_PROVIDER_PRESETS.firstOrNull { current ->
                                                current.id != "custom" && AiClient.canonicalBaseUrl(current.provider, current.baseUrl) == it.aiBaseUrl
                                            }?.baseUrl ?: AI_PROVIDER_PRESETS.firstOrNull { candidate ->
                                                candidate.id != "custom" && candidate.provider == it.aiProvider
                                            }?.baseUrl
                                            val nextUrl = AiClient.baseUrlForProviderChange(
                                                it.aiBaseUrl, currentPresetUrl, preset.provider, preset.baseUrl
                                            )
                                            it.copy(aiProvider = preset.provider, aiBaseUrl = nextUrl, aiModel = preset.defaultModel)
                                        }
                                    }
                                    aiConnectionVerified = false
                                    availableAiModels = emptyList()
                                    aiSetupMessage = com.faris.island.core.Lang.t("Penyedia berubah. Uji koneksi untuk memastikan pengaturan baru berfungsi.")
                                }
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        when (selectedPreset.id) {
                            "ollama" -> com.faris.island.core.Lang.t("Untuk Ollama yang berjalan di perangkat ini. Jika Ollama ada di PC, ubah alamat server di Pengaturan lanjutan.")
                            "custom" -> com.faris.island.core.Lang.t("Untuk layanan AI lain. Alamat server dan nama model perlu diisi manual.")
                            "groq" -> com.faris.island.core.Lang.tr("Tempel API key Groq. Batas penggunaan mengikuti paket akun Groq kamu.", "Enter your Groq API key. Usage limits depend on your Groq plan.")
                            "gemini" -> com.faris.island.core.Lang.t("Gunakan API key dari Google AI Studio. Model akan dicari otomatis.")
                            "openrouter" -> com.faris.island.core.Lang.t("Satu akun untuk mengakses berbagai model AI. Gunakan API key OpenRouter.")
                            else -> com.faris.island.core.Lang.t("Endpoint bawaan sudah disiapkan. Cukup masukkan API key; model akan dimuat dari katalog provider dan bisa kamu pilih sendiri.")
                        },
                        color = Ui.Sub, fontSize = 12.sp, lineHeight = 15.sp
                    )
                }
                SettingsRow(
                    pos = RowPos.Middle,
                    icon = Icons.Rounded.Cloud,
                    iconColor = Tile.Orange,
                    title = when (settings.aiProvider) {
                        "gemini" -> com.faris.island.core.Lang.tr("Kunci akses Google AI Studio", "Google AI Studio API key")
                        "groq" -> com.faris.island.core.Lang.tr("Kunci akses Groq", "Groq API key")
                        else -> com.faris.island.core.Lang.tr("Kunci akses AI (API key)", "AI access key (API key)")
                    },
                    subtitle = if (settings.aiApiKey.isBlank()) {
                        if (isLocalAiEndpoint(settings.aiBaseUrl)) com.faris.island.core.Lang.t("Tidak diperlukan untuk server lokal") else com.faris.island.core.Lang.t("Belum diisi · ketuk untuk memasukkan")
                    } else com.faris.island.core.Lang.t("Sudah diisi · ketuk untuk mengganti"),
                    onClick = { showAiDialog = AiDialogKind.API_KEY }
                )
                androidx.compose.foundation.layout.Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            if (aiConnectionVerified) com.faris.island.core.Lang.tr("Koneksi berhasil", "Connected successfully") else com.faris.island.core.Lang.tr("Belum diuji", "Not tested yet"),
                            color = if (aiConnectionVerified) Tile.Teal else Ui.Sub,
                            fontSize = 12.sp, fontWeight = FontWeight.Medium
                        )
                        Text(
                            aiSetupMessage.ifBlank {
                                if (settings.aiApiKey.isNotBlank() && settings.aiModel.isNotBlank())
                                    com.faris.island.core.Lang.t("Pengaturan sudah terisi. Uji koneksi untuk memeriksa apakah layanan tersedia sekarang.")
                                else com.faris.island.core.Lang.tr("Uji koneksi sebelum mulai menggunakan AI.", "Test the connection before using AI.")
                            },
                            color = if (aiSetupMessage.contains("gagal", true) || aiSetupMessage.contains("belum berhasil", true) ||
                                aiSetupMessage.contains("failed", true) || aiSetupMessage.contains("could not connect", true)) Tile.Orange else Ui.Sub,
                            fontSize = 12.sp, lineHeight = 15.sp
                        )
                    }
                    TextButton(
                        enabled = !aiSetupBusy && (settings.aiApiKey.isNotBlank() || isLocalAiEndpoint(settings.aiBaseUrl)),
                        onClick = { loadAiModels(settings.aiProvider, settings.aiBaseUrl, settings.aiApiKey, testChat = true) }
                    ) { Text(if (aiSetupBusy) com.faris.island.core.Lang.tr("Memeriksa…", "Checking…") else com.faris.island.core.Lang.tr("Uji koneksi chat", "Test chat connection")) }
                }
                Text(
                    com.faris.island.core.Lang.t("Tes ini mengirim satu pesan singkat. Penyedia AI mungkin menghitung sedikit penggunaan."),
                    color = Ui.Sub, fontSize = 12.sp, lineHeight = 14.sp,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
                )
                TextButton(
                    onClick = { showAiAdvancedSettings = !showAiAdvancedSettings },
                    modifier = Modifier.padding(horizontal = 8.dp)
                ) {
                    Text(if (showAiAdvancedSettings) com.faris.island.core.Lang.t("Tutup pengaturan lanjutan") else com.faris.island.core.Lang.t("Pengaturan lanjutan"))
                }
                AnimatedVisibility(
                    visible = showAiAdvancedSettings,
                    enter = fadeIn(tween(160)) + expandVertically(tween(160)),
                    exit = fadeOut(tween(120)) + shrinkVertically(tween(120))
                ) {
                    Column {
                        SettingsRow(
                            pos = RowPos.Middle, icon = Icons.Rounded.TravelExplore, iconColor = Tile.Teal,
                            title = com.faris.island.core.Lang.t("Brave Web Search (Eksperimental)"),
                            subtitle = if (settings.aiBraveSearchKey.isBlank()) com.faris.island.core.Lang.tr("Belum dikonfigurasi · gunakan pencarian terbatas sebagai cadangan", "Not configured · limited fallback search will be used") else com.faris.island.core.Lang.t("Kunci tersimpan terenkripsi · pencarian web utama aktif. Hasil pencarian bisa tidak akurat — masih tahap uji."),
                            onClick = { showAiDialog = AiDialogKind.BRAVE_SEARCH_KEY }
                        )
                        SettingsRow(
                            pos = RowPos.Middle, icon = Icons.Rounded.Link, iconColor = Tile.Blue,
                            title = com.faris.island.core.Lang.t("Alamat server (Base URL)"), subtitle = settings.aiBaseUrl,
                            onClick = { showAiDialog = AiDialogKind.BASE_URL }
                        )
                        SettingsRow(
                            pos = RowPos.Middle, icon = Icons.Rounded.VpnKey, iconColor = Tile.Orange,
                            title = com.faris.island.core.Lang.t("Kunci cadangan"),
                            subtitle = settings.aiExtraKeys.lines().count { it.isNotBlank() }.let { n ->
                                if (n == 0) com.faris.island.core.Lang.tr("Belum ada", "None added")
                                else com.faris.island.core.Lang.tr("$n kunci tersimpan", "$n keys saved")
                            },
                            onClick = { showAiDialog = AiDialogKind.EXTRA_KEYS }
                        )
                        SettingsRow(
                            pos = RowPos.Middle, icon = Icons.Rounded.SwapVert, iconColor = Tile.Teal,
                            title = com.faris.island.core.Lang.t("Penyedia cadangan"),
                            subtitle = settings.aiFallbackApis.lines().count { it.isNotBlank() }.let { n ->
                                if (n == 0) com.faris.island.core.Lang.tr("Belum diatur", "Not configured")
                                else com.faris.island.core.Lang.tr("$n penyedia tersimpan", "$n providers saved")
                            },
                            onClick = { showAiDialog = AiDialogKind.FALLBACK_APIS }
                        )
                        SettingsRow(
                            pos = RowPos.Middle, icon = Icons.Rounded.Memory, iconColor = Tile.Teal,
                            title = com.faris.island.core.Lang.t("Model AI"),
                            subtitle = if (availableAiModels.isNotEmpty()) com.faris.island.core.Lang.tr(
                                "${settings.aiModel} · ${availableAiModels.size} tersedia",
                                "${settings.aiModel} · ${availableAiModels.size} available"
                            ) else settings.aiModel.ifBlank { com.faris.island.core.Lang.tr("Belum dipilih", "Not selected") },
                            onClick = { if (availableAiModels.isNotEmpty()) showAiModelPicker = true else showAiDialog = AiDialogKind.MODEL }
                        )
                        SettingsRow(
                            pos = RowPos.Middle, icon = Icons.Rounded.Description, iconColor = Tile.Gray,
                            title = com.faris.island.core.Lang.t("Instruksi khusus AI"),
                            subtitle = settings.aiSystemPrompt.ifBlank { com.faris.island.core.Lang.tr("Opsional · gunakan aturan jawaban sendiri", "Optional · provide your own response rules") },
                            onClick = { showAiDialog = AiDialogKind.SYSTEM_PROMPT }
                        )
                        SettingsRow(
                            pos = RowPos.Middle, icon = Icons.Rounded.ChatBubble, iconColor = Tile.Gray,
                            title = com.faris.island.core.Lang.t("Prompt bawaan AI chat"),
                            subtitle = if (settings.aiBasePrompt.isBlank()) com.faris.island.core.Lang.t("Bawaan island · ketuk untuk mengubah") else com.faris.island.core.Lang.t("Diubah sendiri · ketuk untuk mengubah"),
                            onClick = { showAiDialog = AiDialogKind.BASE_PROMPT }
                        )
                        SliderGroup("Parameter jawaban AI") {
                            SettingSlider(
                                title = com.faris.island.core.Lang.t("Temperature (kreativitas)"),
                                valueText = String.format(java.util.Locale.US, "%.1f", settings.aiTemperature),
                                value = settings.aiTemperature, range = 0f..2f, default = 0.7f,
                                onChange = { v -> onUpdateSettings { it.copy(aiTemperature = v) } }
                            )
                            Spacer(Modifier.height(10.dp))
                            SettingSlider(
                                title = com.faris.island.core.Lang.t("Batas panjang jawaban"),
                                valueText = "${settings.aiMaxTokens} token",
                                // answers (long code, full analyses) are never truncated mid-sentence.
                                value = settings.aiMaxTokens.toFloat(), range = 1024f..32768f, default = 8192f,
                                onChange = { v -> onUpdateSettings { it.copy(aiMaxTokens = v.toInt()) } }
                            )
                        }
                    }
                }
                SwitchRow(
                    pos = RowPos.Middle,
                    icon = Icons.Rounded.History,
                    iconColor = Tile.Teal,
                    title = com.faris.island.core.Lang.t("Memori AI lokal terenkripsi (Eksperimental)"),
                    subtitle = com.faris.island.core.Lang.t("Nonaktif secara default. Saat aktif, AI hanya menyimpan hal yang Anda minta secara eksplisit dengan frasa ‘ingat …’. Data dienkripsi di perangkat. Perintah: ‘apa yang kamu ingat’ atau ‘hapus semua memori’."),
                    checked = settings.aiMemoryEnabled,
                    onCheckedChange = { enabled -> onUpdateSettings { it.copy(aiMemoryEnabled = enabled) } }
                )
                SwitchRow(
                    pos = RowPos.Middle,
                    icon = Icons.Rounded.Screenshot,
                    iconColor = Tile.Purple,
                    title = com.faris.island.core.Lang.t("Analisis layar saat diminta (Eksperimental)"),
                    subtitle = com.faris.island.core.Lang.t("AI membaca app aktif + teks layar HANYA saat Anda memintanya (chip Analisis Layar atau pertanyaan soal layar). Tidak ada pembacaan diam-diam. Hasil pembacaan bisa tidak lengkap pada aplikasi tertentu — masih dalam tahap uji."),
                    checked = settings.aiScreenAnalysis,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(aiScreenAnalysis = v) } }
                )
                SwitchRow(
                    pos = RowPos.Middle,
                    icon = Icons.Rounded.Timelapse,
                    iconColor = Tile.Green,
                    title = com.faris.island.core.Lang.t("Streaming jawaban"),
                    subtitle = com.faris.island.core.Lang.t("Jawaban tampil bertahap seiring token masuk. Matikan bila endpoint tidak mendukung streaming."),
                    checked = settings.aiStreaming,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(aiStreaming = v) } }
                )
                // Isi chat yang lebih tinggi
                // dari nilai ini tetap mengikuti isi, jadi chat panjang tidak pernah terpotong.
                SliderGroup("Panjang panel AI") {
                    SettingSlider(
                        title = com.faris.island.core.Lang.t("Panjang panel AI"),
                        valueText = "${settings.aiPanelMinHeight} dp",
                        value = settings.aiPanelMinHeight.toFloat(), range = 320f..880f, default = 520f,
                        onChange = { v -> onUpdateSettings { it.copy(aiPanelMinHeight = v.toInt()) } }
                    )
                    Hint(com.faris.island.core.Lang.t("Geser ke kanan untuk panel yang lebih tinggi (maksimal sekitar 94% tinggi layar). Panel otomatis tetap membesar bila isi chat lebih panjang."))
                }
                SettingsRow(
                    pos = RowPos.Last,
                    icon = Icons.Rounded.DeleteOutline,
                    iconColor = Tile.Red,
                    title = com.faris.island.core.Lang.t("Hapus riwayat chat"),
                    subtitle = com.faris.island.core.Lang.t("Bersihkan maksimal 30 pesan yang tersimpan di perangkat"),
                    onClick = { showAiClearConfirm = true }
                )
            }
            if (settings.aiEnabled && settings.aiScreenAnalysis && a11yCanReadScreen == false) {
                Spacer(Modifier.height(8.dp))
                GroupCard {
                    Column(Modifier.padding(16.dp)) {
                        Text(
                            com.faris.island.core.Lang.t("Analisis layar butuh pembacaan konten: matikan lalu nyalakan kembali Aksesibilitas \u201CAether Island\u201D di Pengaturan sekali saja, agar izin baru aktif."),
                            color = Tile.Orange,
                            fontSize = 12.sp,
                            lineHeight = 16.sp
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            GroupCard {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        com.faris.island.core.Lang.t("Cara membuka AI Island"),
                        color = Ui.Text,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        com.faris.island.core.Lang.t("1. Ketuk kapsul island lalu ketuk ikon \u2728 AI di panel bawah."),
                        color = Ui.Sub,
                        fontSize = 12.sp,
                        lineHeight = 17.sp
                    )
                    Text(
                        com.faris.island.core.Lang.t("2. Tekan ganda tombol power \u2014 One UI: Pengaturan > Fitur lanjutan > Side button > Tekan dua kali > Buka app > pilih \u201CAI Island\u201D."),
                        color = Ui.Sub,
                        fontSize = 12.sp,
                        lineHeight = 17.sp
                    )
                    Hint(com.faris.island.core.Lang.t("Agar long-press tombol power membuka AI Island: Settings > Aplikasi > Aplikasi default > Asisten digital > pilih AI Island. Pastikan Accessibility Aether Island aktif."))
                }
            }
        }

        if (settingsTab == 0) {
            Spacer(Modifier.height(18.dp))
            SectionLabel(com.faris.island.core.Lang.t("Pemulihan"), help = com.faris.island.core.Lang.tr("Mengembalikan semua pengaturan ke awal bila ada yang terasa salah.", "Restores all settings to default if something feels wrong."))
            GroupCard {
                SettingsRow(
                    pos = RowPos.Single,
                    icon = Icons.Rounded.RestartAlt,
                    iconColor = Tile.Orange,
                    title = com.faris.island.core.Lang.t("Kembalikan semua ke awal"),
                    subtitle = com.faris.island.core.Lang.t("Semua pengaturan dikembalikan ke bawaan, termasuk kunci AI dan model yang tersimpan (perlu diisi ulang). Izin sistem tidak berubah."),
                    onClick = { showResetConfirm = true }
                )
            }
        }

        if (settingsTab == 0) {
            Spacer(Modifier.height(18.dp))
            SectionLabel(com.faris.island.core.Lang.tr("Info pengembang", "Developer"))
            GroupCard {
                SettingsRow(
                    pos = RowPos.Single,
                    icon = Icons.Rounded.Person,
                    iconColor = Tile.Pink,
                    title = "@audahfaris23",
                    subtitle = com.faris.island.core.Lang.tr("Instagram pengembang · ketuk untuk membuka", "Developer's Instagram · tap to open"),
                    onClick = {
                        com.faris.island.ui.AppLinks.openInApp(
                            context,
                            com.faris.island.ui.AppLinks.INSTAGRAM_PACKAGE,
                            com.faris.island.ui.AppLinks.INSTAGRAM_APP,
                            com.faris.island.ui.AppLinks.INSTAGRAM,
                        )
                    }
                )
            }
        }

        Spacer(Modifier.height(28.dp))
        Text(
            if (ready) com.faris.island.core.Lang.tr(
                "Siap · Aether Island ${IslandAccessibilityService.isRunning.let { if (it) "· overlay ON" else "" }}",
                "Ready · Aether Island ${IslandAccessibilityService.isRunning.let { if (it) "· overlay ON" else "" }}"
            ) else com.faris.island.core.Lang.t("Aktifkan izin di atas"),
            color = Ui.Sub,
            fontSize = 12.sp,
            modifier = Modifier.align(Alignment.CenterHorizontally)
        )
        }
        Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
        Spacer(Modifier.height(20.dp))
        Spacer(Modifier.height(88.dp))
    }
    // Pudar ke latar di bawah dock: teks yang digulir tidak bertabrakan dengan bar. Tidak menangkap sentuhan.
    Box(
        Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .height(150.dp)
            .background(Brush.verticalGradient(listOf(Color.Transparent, Ui.Bg)))
    )
    SettingsTabBar(
        selectedIndex = settingsTab,
        onSelect = {
            if (it != settingsTab) tabScope.launch { homeScrollState.scrollTo(0) }
            settingsTab = it
            com.faris.island.ui.UiPrefs.saveHomeTab(context, it)
        },
        modifier = Modifier.align(Alignment.BottomCenter),
    )
    }
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text(com.faris.island.core.Lang.t("Kembalikan semua ke awal?")) },
            text = { Text(com.faris.island.core.Lang.t("Seluruh pengaturan (termasuk kunci AI, model, dan tampilan) dihapus dan kembali ke bawaan. Kamu perlu memasang AI lagi dari bagian Asisten AI. Izin Accessibility dan Notification Listener tidak terpengaruh.")) },
            confirmButton = {
                TextButton(onClick = { showResetConfirm = false; onApplyRecommended() }) { Text(com.faris.island.core.Lang.t("Kembalikan")) }
            },
            dismissButton = { TextButton(onClick = { showResetConfirm = false }) { Text(com.faris.island.core.Lang.t("Batal")) } }
        )
    }

    if (showDiagnostics) {
        AlertDialog(
            onDismissRequest = { showDiagnostics = false },
            title = { Text(com.faris.island.core.Lang.t("Diagnostik Aether Island")) },
            text = {
                Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                    Text(
                        diagnosticLines.joinToString("\n").ifBlank { com.faris.island.core.Lang.t("Belum ada catatan. Error akan direkam otomatis; aktifkan Perekaman log untuk merekam aktivitas detail.") },
                        color = Ui.Sub,
                        fontSize = 12.sp,
                        lineHeight = 13.sp
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    aiScope.launch {
                        val exported = IslandDiagnostics.exportTextAsync()
                        if (exported.isBlank()) {
                            Toast.makeText(context, com.faris.island.core.Lang.t("Log kosong. Aktifkan Perekaman log terlebih dahulu."), Toast.LENGTH_SHORT).show()
                        } else {
                            clipboard.setText(AnnotatedString(exported))
                            Toast.makeText(context, "${com.faris.island.core.Lang.t("Log berhasil disalin (")}${exported.length}${com.faris.island.core.Lang.t("karakter).")}", Toast.LENGTH_SHORT).show()
                        }
                    }
                }) { Text(com.faris.island.core.Lang.t("Salin semua")) }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { IslandDiagnostics.clear() }) { Text(com.faris.island.core.Lang.t("Hapus")) }
                    TextButton(onClick = { showDiagnostics = false }) { Text(com.faris.island.core.Lang.t("Tutup")) }
                }
            }
        )
    }

    if (showAiClearConfirm) {
        AlertDialog(
            onDismissRequest = { showAiClearConfirm = false },
            title = { Text(com.faris.island.core.Lang.t("Hapus riwayat chat AI?")) },
            text = { Text(com.faris.island.core.Lang.t("Semua percakapan yang tersimpan di perangkat (maksimal 30 pesan) akan dihapus permanen.")) },
            confirmButton = {
                TextButton(onClick = { showAiClearConfirm = false; AiSession.clearHistory() }) { Text(com.faris.island.core.Lang.t("Hapus")) }
            },
            dismissButton = { TextButton(onClick = { showAiClearConfirm = false }) { Text(com.faris.island.core.Lang.t("Batal")) } }
        )
    }

    if (showAiModelPicker) {
        AlertDialog(
            onDismissRequest = { showAiModelPicker = false },
            title = { Text(com.faris.island.core.Lang.t("Pilih model AI")) },
            text = {
                Column {
                    Text(com.faris.island.core.Lang.t("Model berikut diambil langsung dari endpoint provider menggunakan API key kamu."), color = Ui.Sub, fontSize = 12.sp)
                    Spacer(Modifier.height(8.dp))
                    LazyColumn(Modifier.heightIn(max = 360.dp)) {
                        items(availableAiModels, key = { it }) { modelId ->
                            TextButton(
                                modifier = Modifier.fillMaxWidth(),
                                onClick = {
                                    onUpdateSettings { it.copy(aiModel = modelId) }
                                    aiConnectionVerified = false
                                    showAiModelPicker = false
                                    aiSetupMessage = com.faris.island.core.Lang.t("Model dipilih. Tekan ‘Uji koneksi chat’ untuk memastikan model ini berfungsi.")
                                }
                            ) {
                                Text(if (settings.aiModel == modelId) "✓  $modelId" else modelId, modifier = Modifier.fillMaxWidth())
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showAiModelPicker = false }) { Text(com.faris.island.core.Lang.t("Tutup")) } },
            dismissButton = { TextButton(onClick = { loadAiModels(settings.aiProvider, settings.aiBaseUrl, settings.aiApiKey) }) { Text(com.faris.island.core.Lang.t("Muat ulang")) } }
        )
    }

    when (showAiDialog) {
        AiDialogKind.BRAVE_SEARCH_KEY -> AiTextDialog(
            title = com.faris.island.core.Lang.t("Brave Search API key"),
            subtitle = com.faris.island.core.Lang.t("Opsional. Digunakan khusus untuk pencarian web AI melalui Brave LLM Context. Kunci dienkripsi di perangkat dan tidak dikirim ke penyedia model AI. Tanpa kunci ini, aplikasi memakai pencarian alternatif terbatas. API key harus berasal dari akun yang sah; jangan bagikan kunci kepada siapa pun."),
            initial = settings.aiBraveSearchKey,
            placeholder = com.faris.island.core.Lang.t("Tempel Brave Search API key"),
            password = true,
            onDismiss = { showAiDialog = null },
            onConfirm = { value ->
                onUpdateSettings { it.copy(aiBraveSearchKey = value.trim()) }
                showAiDialog = null
            }
        )
        AiDialogKind.BASE_URL -> AiTextDialog(
            title = com.faris.island.core.Lang.t("Base URL"),
            subtitle = com.faris.island.core.Lang.t("Base URL dapat kamu ubah kapan saja. URL manual akan dipertahankan dan tidak ditimpa saat model diganti atau provider dipilih ulang. Gemini OpenAI-compatible: https://generativelanguage.googleapis.com/v1beta/openai/."),
            initial = settings.aiBaseUrl,
            placeholder = "https://api.openai.com/v1/chat/completions",
            onDismiss = { showAiDialog = null },
            onConfirm = { v ->
                val canonical = AiClient.canonicalBaseUrl(settings.aiProvider, v)
                onUpdateSettings { it.copy(aiBaseUrl = canonical) }
                aiConnectionVerified = false
                if (settings.aiApiKey.isNotBlank()) loadAiModels(settings.aiProvider, canonical, settings.aiApiKey)
                showAiDialog = null
            }
        )
        AiDialogKind.API_KEY -> AiTextDialog(
            title = com.faris.island.core.Lang.t("API key"),
            subtitle = com.faris.island.core.Lang.t("Tempel kunci dari layanan AI yang dipilih. Kunci disimpan aman di perangkat dan tidak ditampilkan kembali."),
            initial = settings.aiApiKey,
            placeholder = "sk-...",
            password = true,
            onDismiss = { showAiDialog = null },
            onConfirm = { v ->
                autoConfigureAi(v)
                showAiDialog = null
            }
        )
        AiDialogKind.EXTRA_KEYS -> AiTextDialog(
            title = com.faris.island.core.Lang.t("Kunci cadangan"),
            subtitle = com.faris.island.core.Lang.t("Opsional. Tambahkan kunci lain dari akun penyedia yang sama, satu kunci per baris. Aether Island akan mencoba kunci berikutnya jika kunci utama sedang dibatasi."),
            initial = settings.aiExtraKeys,
            placeholder = "kunci-cadangan-1",
            singleLine = false,
            onDismiss = { showAiDialog = null },
            onConfirm = { v ->
                onUpdateSettings { it.copy(aiExtraKeys = v) }
                showAiDialog = null
            }
        )
        AiDialogKind.FALLBACK_APIS -> AiTextDialog(
            title = com.faris.island.core.Lang.t("API cadangan lintas provider"),
            subtitle = com.faris.island.core.Lang.t("Dipakai otomatis saat API utama terkena kuota/batas permintaan, akses ditolak, atau server bermasalah. Format setiap baris: provider|Base URL|model|API key. Provider: openai, gemini, groq, deepseek, openrouter, mistral, together, fireworks, cerebras, xai, ollama, atau custom OpenAI-compatible. Tambahkan minimal satu API cadangan yang aktif dan masih memiliki kuota. Kunci disimpan terenkripsi di perangkat."),
            initial = settings.aiFallbackApis,
            placeholder = "groq|https://api.groq.com/openai/v1|openai/gpt-oss-120b|gsk-KEY",
            singleLine = false,
            password = true,
            onDismiss = { showAiDialog = null },
            onConfirm = { v ->
                onUpdateSettings { it.copy(aiFallbackApis = v) }
                showAiDialog = null
            }
        )
        AiDialogKind.MODEL -> AiTextDialog(
            title = com.faris.island.core.Lang.t("Model"),
            subtitle = com.faris.island.core.Lang.t("Nama model persis seperti di endpoint. Contoh: gpt-5.6-sol (OpenAI) · gemini-3.5-flash-lite (Gemini) · llama3.2 (Ollama)"),
            initial = settings.aiModel,
            placeholder = com.faris.island.core.Lang.t("Pilih dari daftar model atau masukkan ID model yang valid"),
            onDismiss = { showAiDialog = null },
            onConfirm = { v ->
                onUpdateSettings { it.copy(aiModel = v.trim()) }
                showAiDialog = null
            }
        )
        AiDialogKind.SYSTEM_PROMPT -> AiTextDialog(
            title = com.faris.island.core.Lang.t("Instruksi khusus AI"),
            subtitle = com.faris.island.core.Lang.t("Instruksi tambahan untuk AI (kepribadian, aturan, format jawaban). Digabung dengan instruksi bawaan island."),
            initial = settings.aiSystemPrompt,
            placeholder = com.faris.island.core.Lang.t("Contoh: Gunakan bahasa Indonesia yang santai."),
            singleLine = false,
            onDismiss = { showAiDialog = null },
            onConfirm = { v ->
                onUpdateSettings { it.copy(aiSystemPrompt = v.trim()) }
                showAiDialog = null
            }
        )
        AiDialogKind.BASE_PROMPT -> AiTextDialog(
            title = com.faris.island.core.Lang.t("Prompt bawaan AI chat"),
            subtitle = com.faris.island.core.Lang.t("Aturan format, panjang jawaban, dan file. Kosongkan lalu simpan untuk memakai bawaan."),
            initial = settings.aiBasePrompt.ifBlank { com.faris.island.ai.AiBasePrompt.DEFAULT },
            placeholder = "",
            singleLine = false,
            onDismiss = { showAiDialog = null },
            onConfirm = { v ->
                val t = v.trim()
                onUpdateSettings { it.copy(aiBasePrompt = if (t == com.faris.island.ai.AiBasePrompt.DEFAULT.trim()) "" else t) }
                showAiDialog = null
            }
        )
        null -> {}
    }

}

private fun isLocalAiEndpoint(url: String): Boolean {
    val host = runCatching { java.net.URI(url).host?.lowercase() }.getOrNull() ?: return false
    val octets = host.split('.').mapNotNull { it.toIntOrNull() }
    return host == "localhost" || host.endsWith(".local") || host == "::1" ||
        host.startsWith("127.") || host.startsWith("192.168.") || host.startsWith("10.") ||
        (octets.size == 4 && octets[0] == 172 && octets[1] in 16..31)
}

private enum class AiDialogKind { BRAVE_SEARCH_KEY, BASE_URL, API_KEY, EXTRA_KEYS, FALLBACK_APIS, MODEL, SYSTEM_PROMPT, BASE_PROMPT }

/** One tap fills Base URL + Model for a known provider, so only the API key is left to type. */
private data class AiProviderPreset(
    val id: String,
    val label: String,
    val provider: String,
    val baseUrl: String,
    val defaultModel: String,
    /** Family used to pick the newest model automatically; null means the user chooses the model. */
    val familyRegex: Regex? = null
)

private val AI_PROVIDER_PRESETS = listOf(
    // Defaults checked against each provider's own docs in November 2026 (OpenAI, Gemini, DeepSeek).
    // Where a name could not be confirmed the default stays empty and the live /models list decides.
    AiProviderPreset("openai", "OpenAI", "openai", "https://api.openai.com/v1/chat/completions", "", com.faris.island.ai.ModelPicker.GPT_SOL),
    AiProviderPreset("gemini", "Gemini", "gemini", "https://generativelanguage.googleapis.com/v1beta/openai/chat/completions", "gemini-3.5-flash-lite", com.faris.island.ai.ModelPicker.GEMINI_FLASH),
    AiProviderPreset("openrouter", "OpenRouter", "openai", "https://openrouter.ai/api/v1/chat/completions", ""),
    AiProviderPreset("groq", "Groq", "groq", "https://api.groq.com/openai/v1/chat/completions", ""),
    AiProviderPreset("deepseek", "DeepSeek", "deepseek", "https://api.deepseek.com/chat/completions", "deepseek-flash"),
    AiProviderPreset("mistral", "Mistral", "openai", "https://api.mistral.ai/v1/chat/completions", ""),
    AiProviderPreset("together", "Together AI", "openai", "https://api.together.ai/v1/chat/completions", ""),
    AiProviderPreset("fireworks", "Fireworks", "openai", "https://api.fireworks.ai/inference/v1/chat/completions", ""),
    AiProviderPreset("cerebras", "Cerebras", "openai", "https://api.cerebras.ai/v1/chat/completions", ""),
    AiProviderPreset("xai", "xAI", "openai", "https://api.x.ai/v1/chat/completions", "", Regex("""^grok-(\d+(?:\.\d+)*)$""")),
    AiProviderPreset("ollama", "Ollama lokal", "openai", "http://127.0.0.1:11434/v1/chat/completions", ""),
    AiProviderPreset("custom", "Kustom", "openai", "", "")
)

@Composable
private fun ProviderChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val bg by androidx.compose.animation.animateColorAsState(
        if (selected) Tile.Purple.copy(alpha = 0.22f) else Ui.Card,
        androidx.compose.animation.core.tween(200), label = "providerChipBg"
    )
    val ink by androidx.compose.animation.animateColorAsState(
        if (selected) Tile.Purple else Ui.Text,
        androidx.compose.animation.core.tween(200), label = "providerChipInk"
    )
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Text(
            label,
            color = ink,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
    }
}

@Composable
private fun AiTextDialog(
    title: String,
    subtitle: String? = null,
    initial: String,
    placeholder: String,
    singleLine: Boolean = true,
    password: Boolean = false,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var value by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                if (subtitle != null) {
                    Text(subtitle, color = Ui.Sub, fontSize = 12.sp, lineHeight = 16.sp)
                    Spacer(Modifier.height(10.dp))
                }
                OutlinedTextField(
                    value = value,
                    onValueChange = { value = it },
                    placeholder = { Text(placeholder, color = Ui.Sub, fontSize = 13.sp) },
                    singleLine = singleLine,
                    visualTransformation = if (password) PasswordVisualTransformation()
                        else androidx.compose.ui.text.input.VisualTransformation.None,
                    minLines = if (singleLine) 1 else 3,
                    maxLines = if (singleLine) 1 else 6,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(value) }) { Text(com.faris.island.core.Lang.t("Simpan")) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(com.faris.island.core.Lang.t("Batal")) } }
    )
}

@Composable
private fun SettingsTabIntro(index: Int, english: Boolean, onToggleLanguage: () -> Unit) {
    val (title, subtitle) = when (index) {
        0 -> com.faris.island.core.Lang.tr("Sistem", "System") to
            com.faris.island.core.Lang.tr("Status island, izin, performa, diagnostik, dan pemulihan.", "Island status, permissions, performance, diagnostics, and reset.")
        1 -> com.faris.island.core.Lang.tr("Tampilan", "Display") to
            com.faris.island.core.Lang.tr("Warna teks, lirik, latar, dan bentuk capsule.", "Text colors, lyrics, background, and capsule shape.")
        2 -> com.faris.island.core.Lang.tr("Notifikasi", "Notifications") to
            com.faris.island.core.Lang.tr("Banner pesan, mode game, dan kontrol gesture.", "Message banners, game mode, and gesture controls.")
        3 -> com.faris.island.core.Lang.tr("Efek", "Effects") to
            com.faris.island.core.Lang.tr("Animasi, permukaan, kartu musik, dan haptik.", "Animation, surface, music card, and haptics.")
        else -> com.faris.island.core.Lang.tr("Asisten AI", "AI assistant") to
            com.faris.island.core.Lang.tr("Chat AI, memori, dan analisis layar. Fitur eksperimental.", "AI chat, memory, and screen analysis. Experimental features.")
    }
    // Kinetic header: slides and fades in once each time the tab changes (a spring, then it stops).
    // Low-End skips the motion entirely.
    val enter = remember(index) { androidx.compose.animation.core.Animatable(0f) }
    androidx.compose.runtime.LaunchedEffect(index) {
        if (com.faris.island.core.DeviceProfile.lowEndRender) enter.snapTo(1f)
        else enter.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.8f, stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow))
    }
    Column(
        Modifier
            .fillMaxWidth()
            .padding(start = 4.dp, bottom = 2.dp)
            .graphicsLayer {
                alpha = enter.value
                translationY = (1f - enter.value) * 10f * density
            }
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, color = Ui.Text, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text(subtitle, color = Ui.Sub, fontSize = 13.sp, lineHeight = 18.sp)
            }
            // Language switch: Indonesian <-> English. Applies at once and is saved with the other settings.
            IconButton(onClick = onToggleLanguage) {
                Icon(
                    Icons.Rounded.Translate,
                    contentDescription = com.faris.island.core.Lang.t(if (english) "Ganti ke Bahasa Indonesia" else "Ganti ke Bahasa Inggris"),
                    tint = Ui.Sub,
                )
            }
        }
    }
}

/**
 * Kelompok slider yang disembunyikan di balik satu header. Tertutup saat pertama tampil supaya
 * halaman pengaturan tetap rapi; ketuk header untuk membuka. Nilai slider tetap tersimpan
 * langsung ke settings, jadi menutup grup tidak mengubah apa pun.
 */
@Composable
private fun SliderGroup(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    var open by remember(title) { mutableStateOf(false) }
    SectionAutoOpen(title) { open = true }
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable(role = androidx.compose.ui.semantics.Role.Button) { open = !open }
                .semantics { stateDescription = com.faris.island.core.Lang.t(if (open) "Terbuka" else "Tertutup") }
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                com.faris.island.core.Lang.t(title),
                color = if (open) Ui.Text else Ui.Sub,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f)
            )
            Icon(
                if (open) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = null,
                tint = Ui.Sub,
                modifier = Modifier.size(20.dp)
            )
        }
        AnimatedVisibility(
            visible = open,
            enter = expandVertically(androidx.compose.animation.core.spring(dampingRatio = 0.85f, stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow)) + fadeIn(),
            exit = shrinkVertically(androidx.compose.animation.core.spring(dampingRatio = 0.85f, stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow)) + fadeOut()
        ) {
            Column(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                content = content
            )
        }
    }
}

@Composable
private fun CollapsibleHeader(text: String, open: Boolean, help: String? = null, onToggle: () -> Unit) {
    // Judul dan deskripsi (SectionLabel) ditaruh di Column sendiri, sehingga bertumpuk vertikal.
    // Ikon ada di kolom terpisah di kanan, jadi tidak pernah menimpa teks.
    Row(
        verticalAlignment = Alignment.Top,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onToggle)
            .semantics { stateDescription = com.faris.island.core.Lang.t(if (open) "Terbuka" else "Tertutup") }
            .padding(end = 4.dp, top = 4.dp)
    ) {
        Column(Modifier.weight(1f)) { SectionLabel(text, help) }
        Icon(
            if (open) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
            contentDescription = null,
            tint = Ui.Sub,
            modifier = Modifier.size(20.dp).padding(top = 2.dp)
        )
    }
}

@Composable
private fun SectionLabel(text: String, help: String? = null) {
    // Static draw (no animation), so section headers cost nothing while scrolling.
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
    ) {
        Box(
            Modifier
                .size(width = 3.dp, height = 12.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(Brush.verticalGradient(listOf(Tile.Teal, Tile.Purple)))
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text.uppercase(),
            color = Ui.Sub,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = IslandType.Body,
            letterSpacing = 1.1.sp
        )
    }
    if (help != null) {
        Text(
            help,
            color = Ui.Sub,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            modifier = Modifier.padding(start = 4.dp, end = 4.dp, bottom = 8.dp)
        )
    }
}


/** Catatan status fitur (misal "eksperimental"): satu baris statis, tanpa animasi. */
@Composable
private fun ExperimentalNote(text: String) {
    Row(
        Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, bottom = 8.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            com.faris.island.core.Lang.t("EKSPERIMENTAL"),
            color = Tile.Purple,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = IslandType.Body,
            letterSpacing = 0.8.sp,
            modifier = Modifier
                .clip(RoundedCornerShape(4.dp))
                .background(Tile.Purple.copy(alpha = 0.12f))
                .padding(horizontal = 5.dp, vertical = 2.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text,
            color = Ui.Sub,
            fontSize = 12.sp,
            lineHeight = 16.sp
        )
    }
}

private val SLIDER_HELP = mapOf(
    "Kecepatan animasi island" to "Lebih kecil = gerak lebih lambat dan santai.",
    "Lebar dasar kapsul game" to "Lebar efektif sekitar 58% dari nilai slider. Kapsul mengikuti panjang lirik dan melebar otomatis saat diperlukan.",
    "Tinggi kapsul game" to "Samakan dengan tinggi lubang kamera/notch HP Anda.",
    "Durasi banner" to "Berapa lama banner pesan tampil sebelum menghilang sendiri.",
    "Opasitas artwork" to "Seberapa jelas gambar sampul di latar panel. Kecil = lebih gelap dan hemat.",
    "Temperature (kreativitas)" to "Rendah = jawaban tepat dan konsisten. Tinggi = lebih kreatif tapi bisa melantur.",
    "Batas panjang jawaban" to "Batas panjang satu jawaban AI. Lebih panjang = pemakaian kuota API lebih besar.",
    "Panjang panel AI" to "Tinggi panel AI di layar."
)

@Composable
private fun QuickGuide() {
    // rememberSaveable was lost whenever the settings tab changed (the card leaves composition), so the
    // guide re-opened every time. Persist the choice explicitly; it survives tab switches and restarts.
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences("island_ui", android.content.Context.MODE_PRIVATE) }
    var open by remember { mutableStateOf(prefs.getBoolean("quick_guide_open", true)) }
    val steps = listOf(
        com.faris.island.core.Lang.t("1. Izinkan Aksesibilitas, lalu Akses notifikasi, di bagian \"Izin · Akses sistem\" di bawah. Ketuk barisnya, cari Aether Island, nyalakan."),
        com.faris.island.core.Lang.t("2. Nyalakan \"Island aktif\". Capsule hitam kecil akan muncul di atas layar."),
        com.faris.island.core.Lang.t("3. Putar lagu di Spotify/YouTube Music: capsule menampilkan musik. Geser ke atas atau ketuk capsule untuk membuka panel."),
        com.faris.island.core.Lang.t("4. Capsule tidak pas dengan kamera? Buka \"Capsule & posisi\" lalu atur lebar, tinggi, dan geser X/Y sedikit demi sedikit."),
        com.faris.island.core.Lang.t("5. Ingin banner pesan lebih besar atau lebih kecil? Lihat \"Banner WhatsApp\"."),
        com.faris.island.core.Lang.t("6. Shizuku itu opsional: dipakai untuk menyembunyikan ikon status bar dan menjalankan perintah AI."),
        com.faris.island.core.Lang.tr("7. Baterai cepat habis atau HP panas? Di \"Sistem\" nyalakan \"Mode grafik ringan (Low-End)\"; di \"Efek\" matikan kilau dan getaran.", "7. Battery draining fast or the phone is hot? Under \"System\" turn on \"Low-End graphics mode\"; under \"Effects\" turn off the sweep and haptics."),
        com.faris.island.core.Lang.t("8. Ada yang aneh? Ketuk \"Restart Island\", atau pakai \"Kembalikan semua ke awal\" di paling bawah.")
    )
    GroupCard {
        Column(Modifier.padding(16.dp)) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable {
                        open = !open
                        prefs.edit().putBoolean("quick_guide_open", open).apply()
                    },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    com.faris.island.core.Lang.t("Panduan cepat: mulai dari mana?"),
                    color = Ui.Text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    if (open) com.faris.island.core.Lang.tr("Sembunyikan", "Hide")
                    else com.faris.island.core.Lang.tr("Tampilkan", "Show"),
                    color = Ui.Primary, fontSize = 12.sp
                )
            }
            // Spring open/close (same language as the Liquid and Glass cards). Runs only on tap.
            AnimatedVisibility(
                visible = open,
                enter = expandVertically(androidx.compose.animation.core.spring(dampingRatio = 0.85f, stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow)) + fadeIn(),
                exit = shrinkVertically(androidx.compose.animation.core.spring(dampingRatio = 0.85f, stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow)) + fadeOut(),
            ) {
                Column {
                    Spacer(Modifier.height(8.dp))
                    steps.forEach { step ->
                        Text(step, color = Ui.Sub, fontSize = 12.5.sp, lineHeight = 17.sp, modifier = Modifier.padding(bottom = 6.dp))
                    }
                }
            }
        }
    }
}

private val LocalSliderHaptics = compositionLocalOf { true }

@Composable
private fun Hint(text: String, modifier: Modifier = Modifier) {
    Text(
        com.faris.island.core.Lang.t(text),
        color = Ui.Sub,
        fontSize = 12.sp,
        lineHeight = 15.sp,
        modifier = modifier.padding(top = 6.dp)
    )
}

/** Dependent controls fade/slide in and out instead of just sitting there disabled. */
@Composable
private fun Reveal(visible: Boolean, content: @Composable () -> Unit) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(180)) + expandVertically(tween(220)),
        exit = fadeOut(tween(120)) + shrinkVertically(tween(180))
    ) { content() }
}

/** Title + live value + (when changed) a Reset chip, over one slider. */
@Composable
private fun SettingSlider(
    title: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    default: Float,
    onChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val changed = kotlin.math.abs(value - default) > (range.endInclusive - range.start) * 0.005f
    Column(
        modifier.fillMaxWidth().settingFocus(com.faris.island.core.Lang.t(title)),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(com.faris.island.core.Lang.t(title), color = Ui.Text, fontSize = 14.sp, modifier = Modifier.weight(1f))
            if (changed) {
                Text(
                    com.faris.island.core.Lang.t("Reset"),
                    color = Ui.Primary,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { onChange(default.coerceIn(range.start, range.endInclusive)) }
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
                Spacer(Modifier.width(6.dp))
            }
            Text(valueText, color = Ui.Primary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        }
        AestheticSlider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range
        )
        val help = SLIDER_HELP[title] ?: SLIDER_HELP.entries.firstOrNull { com.faris.island.core.Lang.t(it.key) == title }?.value
        help?.let { Text(com.faris.island.core.Lang.t(it), color = Ui.Sub, fontSize = 12.sp, lineHeight = 16.sp) }
    }
}

@Composable
private fun AestheticSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>
) {
    var previewValue by remember(valueRange) { mutableFloatStateOf(value) }
    var dragging by remember { mutableStateOf(false) }
    var lastStep by remember { mutableIntStateOf(-1) }
    // Live writes are capped to ~11 per second while dragging (the overlay redraws on every write).
    val lastSent = remember { LongArray(1) }
    val haptic = LocalHapticFeedback.current
    val hapticsOn = LocalSliderHaptics.current
    LaunchedEffect(value) {
        if (!dragging) previewValue = value
    }
    Slider(
        value = previewValue,
        onValueChange = {
            dragging = true
            previewValue = it
            // A soft tick every ~5% of travel, like a detent.
            val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(1e-6f)
            val step = (((it - valueRange.start) / span) * 20f).toInt()
            if (step != lastStep) {
                if (lastStep != -1 && hapticsOn) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                lastStep = step
            }
            val now = System.nanoTime()
            if (now - lastSent[0] >= 90_000_000L) {
                lastSent[0] = now
                onValueChange(it)
            }
        },
        onValueChangeFinished = {
            dragging = false
            lastStep = -1
            onValueChange(previewValue)
        },
        valueRange = valueRange,
        colors = SliderDefaults.colors(
            thumbColor = Ui.Primary,
            activeTrackColor = Ui.Primary,
            inactiveTrackColor = Ui.IconBg
        ),
        modifier = Modifier.padding(vertical = 2.dp)
    )
}

@Composable
private fun ChipRow(
    options: List<String>,
    selected: String,
    onSelect: (String) -> Unit,
    perRow: Int = options.size.coerceAtLeast(1)
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        options.chunked(perRow).forEach { rowOptions ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                rowOptions.forEach { opt ->
                    val sel = opt == selected
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 36.dp)
                            .background(
                                if (sel) Ui.Primary.copy(0.16f) else Ui.IconBg,
                                RoundedCornerShape(10.dp)
                            )
                            .clickable { onSelect(opt) }
                            .padding(horizontal = 6.dp, vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            com.faris.island.core.Lang.t(opt),
                            color = if (sel) Ui.Primary else Ui.Sub,
                            fontSize = 12.sp,
                            fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
                    }
                }
                repeat(perRow - rowOptions.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** Satu baris slider persen di seksi Material glass. */
private class GlassSlider(
    val title: String,
    val value: Float,
    val range: ClosedFloatingPointRange<Float>,
    val default: Float,
    val onChange: (Float) -> Unit
)

/**
 * Bar tab melayang gaya iOS dock: pill translucent, ikon + label selalu terlihat (tidak perlu menebak),
 * tab aktif diberi pill terang. Tiga aturan: 3-5 tab, state aktif jelas, label di setiap tab.
 * Area sentuh minimum 56 dp (di atas 48 dp). navigationBarsPadding menjaga jarak dari home bar.
 * Tanpa blur (RenderEffect/shader) agar hemat CPU; efek kaca dari warna translucent + garis tepi tipis.
 */
@Composable
private fun SettingsTabBar(selectedIndex: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val titles = listOf(
        com.faris.island.core.Lang.tr("Sistem", "System"),
        com.faris.island.core.Lang.tr("Tampilan", "Display"),
        com.faris.island.core.Lang.tr("Notifikasi", "Alerts"),
        com.faris.island.core.Lang.tr("Efek", "Effects"),
        com.faris.island.core.Lang.tr("Asisten AI", "AI"),
    )
    val icons = listOf(
        Icons.Rounded.Memory, Icons.Rounded.Image, Icons.Rounded.Notifications,
        Icons.Rounded.BlurOn, Icons.Rounded.AutoAwesome,
    )
    val textMeasurer = androidx.compose.ui.text.rememberTextMeasurer()
    val density = androidx.compose.ui.platform.LocalDensity.current
    var barWidthPx by remember { mutableFloatStateOf(0f) }
    // Satu ukuran label untuk semua tab: turun setengah-sp sampai label terpanjang muat di lebar tab
    // (tanpa "..."). Dihitung ulang hanya saat lebar bar atau bahasa berubah.
    val labelSp = remember(titles, barWidthPx, density) {
        val tabPx = (barWidthPx - with(density) { 12.dp.toPx() }) / titles.size
        var sp = 12f
        if (tabPx > 0f) {
            while (sp > 11f) {
                val widest = titles.maxOf {
                    textMeasurer.measure(AnnotatedString(it), androidx.compose.ui.text.TextStyle(fontSize = sp.sp, fontWeight = FontWeight.SemiBold)).size.width
                }
                if (widest <= tabPx) break
                sp -= 0.5f
            }
        }
        sp
    }
    Row(
        modifier
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, bottom = 12.dp)
            .widthIn(max = 480.dp)
            .fillMaxWidth()
            .onSizeChanged { barWidthPx = it.width.toFloat() }
            .shadow(
                12.dp, RoundedCornerShape(30.dp),
                ambientColor = Color.Black.copy(alpha = 0.35f),
                spotColor = Color.Black.copy(alpha = 0.35f),
            )
            .clip(RoundedCornerShape(30.dp))
            .background(Ui.CardElevated.copy(alpha = 0.94f))
            .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(30.dp))
            .padding(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        titles.forEachIndexed { i, title ->
            val on = i == selectedIndex
            val pill by animateColorAsState(
                if (on) Color.White.copy(alpha = 0.14f) else Color.Transparent, tween(200), label = "settingsTab",
            )
            Column(
                Modifier
                    .weight(1f)
                    .heightIn(min = 56.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(pill)
                    .semantics { this.selected = on; this.role = Role.Tab; contentDescription = title }
                    .clickable { onSelect(i) }
                    .padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(icons[i], null, tint = if (on) Ui.Text else Ui.Sub, modifier = Modifier.size(22.dp))
                Spacer(Modifier.height(2.dp))
                Text(
                    text = title,
                    color = if (on) Ui.Text else Ui.Sub,
                    fontSize = labelSp.sp,
                    fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                    softWrap = false,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** Indeks pengaturan untuk pencarian: (tab, judul). Judul memakai teks ID seperti di Settings. */
private val SettingsIndex: List<Pair<Int, String>> = listOf(
    0 to "Island aktif", 0 to "Restart Island", 0 to "Diagnostik internal", 0 to "Perekaman log",
    0 to "Aksesibilitas", 0 to "Akses notifikasi", 0 to "Mode grafik ringan (Low-End)",
    1 to "Tampilkan lirik di panel expand", 1 to "Ukuran font lirik", 1 to "Ketebalan font lirik",
    1 to "Lirik gaya kode (Eksperimental)", 1 to "Latar album / avatar", 1 to "Opasitas artwork",
    1 to "Geser capsule kiri/kanan (potret, offset X)", 1 to "Geser capsule atas/bawah (potret, offset Y)",
    1 to "Lebar capsule potret", 1 to "Tinggi capsule potret", 1 to "Sembunyikan saat idle",
    1 to "Mata di capsule idle", 1 to "Ombak di kapsul", 1 to "Bar progres bergelombang",
    1 to "Kucing di panel", 1 to "Pixel di landscape", 1 to "Lebar panel expand (potret)",
    1 to "Tinggi minimum panel expand (potret)", 1 to "Kelengkungan sudut panel expand",
    1 to "Jarak panel expand dari capsule (potret)", 1 to "Bersihkan ikon status bar",
    2 to "Hanya tampil saat ada musik", 2 to "Compact banner", 2 to "Indikator WhatsApp di kiri",
    2 to "Lebar banner compact", 2 to "Lebar banner standar", 2 to "Tinggi banner compact",
    2 to "Tinggi banner standar", 2 to "Ukuran teks banner", 2 to "Ketebalan teks banner",
    2 to "Durasi banner", 2 to "Lebar dasar kapsul game", 2 to "Tinggi kapsul game",
    2 to "Skala UI mode game", 2 to "Swipe ganti lagu", 2 to "Swipe expand", 2 to "Coba gesture di island",
    3 to "Kecepatan animasi island", 3 to "Ekspansi lentur", 3 to "Refraksi tepi (edge lens)",
    3 to "Getaran halus", 3 to "Gaya Baru (Eksperimental)", 3 to "Latar gambar redup",
    3 to "Gradien warna", 3 to "Blur latar belakang", 3 to "Kedalaman tepi", 3 to "Kepekatan permukaan",
    3 to "Garis tepi kartu", 3 to "Opasitas garis tepi", 3 to "Kilau saat panel dibuka",
    3 to "Kecerahan kilau sapuan", 3 to "Lama sapuan",
    4 to "Asisten AI", 4 to "Brave Web Search (Eksperimental)", 4 to "Alamat server (Base URL)",
    4 to "Kunci cadangan", 4 to "Penyedia cadangan", 4 to "Model AI", 4 to "Instruksi khusus AI",
    4 to "Prompt bawaan AI chat", 4 to "Temperature (kreativitas)", 4 to "Batas panjang jawaban",
    4 to "Memori AI lokal terenkripsi (Eksperimental)", 4 to "Analisis layar saat diminta (Eksperimental)",
    4 to "Streaming jawaban", 4 to "Panjang panel AI", 4 to "Hapus riwayat chat",
    4 to "Kembalikan semua ke awal",
)

private val SettingsTabTitles = listOf("Sistem", "Tampilan", "Notifikasi", "Efek", "Asisten AI")

/** Kolom cari di atas daftar pengaturan. Gaya pill dengan garis tepi tipis (search-input di referensi Apple). */
@Composable
private fun SettingsSearchField(query: String, onQueryChange: (String) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(50))
            .background(Ui.Card)
            .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(50))
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Search, null, tint = Ui.Sub, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        androidx.compose.foundation.text.BasicTextField(
            value = query,
            onValueChange = onQueryChange,
            singleLine = true,
            textStyle = androidx.compose.ui.text.TextStyle(color = Ui.Text, fontSize = 16.sp),
            cursorBrush = androidx.compose.ui.graphics.SolidColor(Ui.Text),
            modifier = Modifier.weight(1f).padding(vertical = 12.dp),
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) {
                        Text(com.faris.island.core.Lang.t("Cari pengaturan"), color = Ui.Sub, fontSize = 16.sp)
                    }
                    inner()
                }
            },
        )
    }
}

/** Hasil pencarian: judul yang cocok + nama tab. Ketuk untuk membuka tab itu. */
@Composable
private fun SettingsSearchResults(query: String, onPick: (Int, String) -> Unit) {
    val q = query.trim()
    val hits = SettingsIndex.filter { (_, title) ->
        com.faris.island.core.Lang.t(title).contains(q, ignoreCase = true) || title.contains(q, ignoreCase = true)
    }
    GroupCard {
        if (hits.isEmpty()) {
            Text(
                com.faris.island.core.Lang.t("Tidak ada pengaturan yang cocok"),
                color = Ui.Sub, fontSize = 14.sp,
                modifier = Modifier.padding(16.dp),
            )
        }
        hits.forEach { (tab, title) ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .clickable { onPick(tab, title) }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(com.faris.island.core.Lang.t(title), color = Ui.Text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Text(com.faris.island.core.Lang.t(SettingsTabTitles[tab]), color = Ui.Sub, fontSize = 12.sp)
                }
                Icon(Icons.Rounded.ChevronRight, null, tint = Ui.Sub, modifier = Modifier.size(20.dp))
            }
        }
    }
}

