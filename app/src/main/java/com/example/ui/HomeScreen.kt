package com.example.ui

import android.graphics.BitmapFactory
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Summarize
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ai.GeminiDirectClient
import com.example.model.AnalysisMode
import com.example.model.AutoActionMode
import com.example.model.AutomationExecutionStatus
import com.example.model.AutomationPhase
import com.example.model.BubbleSizeOption
import com.example.model.OutputLanguage
import com.example.model.UserPreferences
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralError
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.EmeraldTertiary
import com.example.ui.theme.IndigoSecondary
import com.example.ui.theme.ObsidianBackground
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateSurfaceVariant
import java.io.File
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun HomeScreen(
    preferences: UserPreferences,
    hasOverlayPermission: Boolean,
    hasNotificationPermission: Boolean,
    hasAccessibilityPermission: Boolean,
    isServiceRunning: Boolean,
    isBubbleHidden: Boolean,
    hasActiveProjection: Boolean,
    automationStatus: AutomationExecutionStatus,
    apiKeyTestState: ApiKeyTestState,
    statusBannerMessage: String?,
    onDismissBanner: () -> Unit,
    onSaveGeminiApiKey: (String) -> Unit,
    onClearGeminiApiKey: () -> Unit,
    onResetApiKeyTestState: () -> Unit,
    onToggleOverlayService: () -> Unit,
    onToggleBubbleVisibility: () -> Unit,
    onCancelAutomation: () -> Unit,
    onRefreshProjection: () -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onRequestAccessibilityPermission: () -> Unit,
    onRunInAppTest: () -> Unit,
    onSelectDefaultMode: (AnalysisMode) -> Unit,
    onSelectAutoActionMode: (AutoActionMode) -> Unit,
    onChangeAutoActionDelay: (Long) -> Unit,
    onPickBubbleImage: () -> Unit,
    onResetBubbleImage: () -> Unit,
    onSelectBubbleSize: (BubbleSizeOption) -> Unit,
    onChangeBubbleOpacity: (Float) -> Unit,
    onSelectLanguage: (OutputLanguage) -> Unit,
    onToggleAutoCopy: (Boolean) -> Unit,
    onToggleHaptic: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp)
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            AnimatedVisibility(visible = !statusBannerMessage.isNullOrBlank()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = AmberWarning.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.4f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = AmberWarning
                        )
                        Text(
                            text = statusBannerMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = onDismissBanner,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Tutup peringatan",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Hero Control Card
            HeroOverlayCard(
                hasOverlayPermission = hasOverlayPermission,
                isServiceRunning = isServiceRunning,
                isBubbleHidden = isBubbleHidden,
                hasActiveProjection = hasActiveProjection,
                onToggleOverlayService = onToggleOverlayService,
                onToggleBubbleVisibility = onToggleBubbleVisibility,
                onRefreshProjection = onRefreshProjection,
                onRunInAppTest = onRunInAppTest
            )

            // Gemini API Key Configuration Card
            SectionHeader(
                title = "Gemini API Key",
                subtitle = "Jalankan AI langsung di HP fisik tanpa terkendala Firebase App Check (HTTP 403)"
            )
            GeminiApiKeyCard(
                savedUserKey = preferences.geminiApiKey,
                apiKeyTestState = apiKeyTestState,
                onSaveAndVerify = onSaveGeminiApiKey,
                onClearKey = onClearGeminiApiKey,
                onInputChanged = onResetApiKeyTestState
            )

            // Auto-Answer & Next Automation Card
            SectionHeader(
                title = "Otomatisasi Jawab & Lanjut",
                subtitle = "Pilih apakah AI hanya membaca, mengisi jawaban saja, atau otomatis klik Lanjut"
            )
            AutoActionSettingsCard(
                preferences = preferences,
                hasAccessibilityPermission = hasAccessibilityPermission,
                automationStatus = automationStatus,
                onSelectAutoActionMode = onSelectAutoActionMode,
                onChangeDelay = onChangeAutoActionDelay,
                onRequestAccessibilityPermission = onRequestAccessibilityPermission,
                onCancelAutomation = onCancelAutomation
            )

            // Custom Floating Bubble Appearance Card
            SectionHeader(
                title = "Kustomisasi Gelembung Floating",
                subtitle = "Ganti gambar gelembung sesuka hati, atur ukuran, atau sembunyikan saat tidak dipakai"
            )
            CustomBubbleAppearanceCard(
                preferences = preferences,
                hasActiveProjection = hasActiveProjection,
                onPickImage = onPickBubbleImage,
                onResetImage = onResetBubbleImage,
                onSelectSize = onSelectBubbleSize,
                onChangeOpacity = onChangeBubbleOpacity
            )

            // Quick Modes Card
            SectionHeader(
                title = "Mode Cepat Default",
                subtitle = "Pilih gaya jawaban otomatis saat gelembung diketuk"
            )
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                AnalysisMode.entries.forEach { mode ->
                    ModeOptionCard(
                        mode = mode,
                        selected = preferences.defaultMode == mode,
                        onClick = { onSelectDefaultMode(mode) }
                    )
                }
            }

            // Permissions & Security Checklist
            SectionHeader(
                title = "Izin & Keamanan",
                subtitle = "Panduan jujur izin overlay, tangkap layar, aksesibilitas, dan proteksi AI"
            )
            PermissionsGuideCard(
                hasOverlayPermission = hasOverlayPermission,
                hasNotificationPermission = hasNotificationPermission,
                hasAccessibilityPermission = hasAccessibilityPermission,
                hasActiveProjection = hasActiveProjection,
                isServiceRunning = isServiceRunning,
                hasConfiguredApiKey = GeminiDirectClient.resolveEffectiveApiKey(preferences.geminiApiKey) != null,
                onRequestOverlayPermission = onRequestOverlayPermission,
                onRequestNotificationPermission = onRequestNotificationPermission,
                onRequestAccessibilityPermission = onRequestAccessibilityPermission,
                onRequestProjectionPermission = onRefreshProjection
            )

            // Output Language & Behavior Preferences
            SectionHeader(
                title = "Preferensi Respons",
                subtitle = "Atur bahasa keluaran dan kenyamanan interaksi"
            )
            PreferencesCard(
                preferences = preferences,
                onSelectLanguage = onSelectLanguage,
                onToggleAutoCopy = onToggleAutoCopy,
                onToggleHaptic = onToggleHaptic
            )

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun HeroOverlayCard(
    hasOverlayPermission: Boolean,
    isServiceRunning: Boolean,
    isBubbleHidden: Boolean,
    hasActiveProjection: Boolean,
    onToggleOverlayService: () -> Unit,
    onToggleBubbleVisibility: () -> Unit,
    onRefreshProjection: () -> Unit,
    onRunInAppTest: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = SlateSurface),
        border = BorderStroke(
            1.dp,
            Brush.linearGradient(
                colors = listOf(
                    CyanPrimary.copy(alpha = 0.5f),
                    IndigoSecondary.copy(alpha = 0.3f)
                )
            )
        )
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(168.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_overlay_hero_1796874720646),
                    contentDescription = stringResource(R.string.cd_hero_illustration),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    ObsidianBackground.copy(alpha = 0.25f),
                                    SlateSurface.copy(alpha = 0.96f)
                                )
                            )
                        )
                )

                val (statusLabel, statusColor) = when {
                    isServiceRunning && isBubbleHidden -> "Gelembung Disembunyikan" to IndigoSecondary
                    isServiceRunning && hasActiveProjection -> "Overlay Aktif & Siap" to EmeraldTertiary
                    isServiceRunning -> "Perlu Izin Layar" to AmberWarning
                    hasOverlayPermission -> "Siap Diaktifkan" to CyanPrimary
                    else -> "Perlu Izin Overlay" to AmberWarning
                }

                Surface(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(14.dp),
                    shape = CircleShape,
                    color = ObsidianBackground.copy(alpha = 0.8f),
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.55f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(statusColor)
                        )
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = statusColor
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(horizontal = 18.dp, vertical = 12.dp)
                ) {
                    Text(
                        text = "Baca Layar Seketika",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Satu ketuk pada gelembung mengambang untuk menangkap soal, error kode, atau artikel lalu langsung menjawab.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onToggleOverlayService,
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("toggle_overlay_button"),
                    shape = RoundedCornerShape(16.dp),
                    contentPadding = PaddingValues(vertical = 14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isServiceRunning) CoralError else CyanPrimary,
                        contentColor = if (isServiceRunning) Color.White else Color(0xFF041C24)
                    )
                ) {
                    Icon(
                        imageVector = if (isServiceRunning) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isServiceRunning) {
                            "Matikan Floating AI"
                        } else {
                            "Aktifkan Floating AI"
                        },
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                if (isServiceRunning) {
                    FilledTonalButton(
                        onClick = onToggleBubbleVisibility,
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("toggle_bubble_visibility_button"),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(vertical = 12.dp)
                    ) {
                        Icon(
                            imageVector = if (isBubbleHidden) {
                                Icons.Rounded.Visibility
                            } else {
                                Icons.Rounded.VisibilityOff
                            },
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isBubbleHidden) {
                                "Tampilkan Gelembung Floating"
                            } else {
                                "Sembunyikan Gelembung Sementara"
                            },
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (isServiceRunning && !hasActiveProjection) {
                        FilledTonalButton(
                            onClick = onRefreshProjection,
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("refresh_projection_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Security,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Izinkan Layar")
                        }
                    }

                    OutlinedButton(
                        onClick = onRunInAppTest,
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("test_in_app_button"),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, SlateBorder)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = CyanPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Uji Baca Layar Ini",
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AutoActionSettingsCard(
    preferences: UserPreferences,
    hasAccessibilityPermission: Boolean,
    automationStatus: AutomationExecutionStatus,
    onSelectAutoActionMode: (AutoActionMode) -> Unit,
    onChangeDelay: (Long) -> Unit,
    onRequestAccessibilityPermission: () -> Unit,
    onCancelAutomation: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = SlateSurface,
        border = BorderStroke(1.dp, SlateBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AutoActionMode.entries.forEach { mode ->
                val selected = preferences.autoActionMode == mode
                val accent = when (mode) {
                    AutoActionMode.MANUAL -> CyanPrimary
                    AutoActionMode.FILL_ONLY -> AmberWarning
                    AutoActionMode.AUTO_ANSWER_AND_NEXT -> EmeraldTertiary
                }
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onSelectAutoActionMode(mode) }
                        .testTag("home_auto_mode_${mode.id}"),
                    shape = RoundedCornerShape(14.dp),
                    color = if (selected) accent.copy(alpha = 0.14f) else SlateSurfaceVariant.copy(alpha = 0.7f),
                    border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) accent else SlateBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.TouchApp,
                            contentDescription = null,
                            tint = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (selected) accent else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = mode.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (selected) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Aktif",
                                tint = accent
                            )
                        }
                    }
                }
            }

            // Delay slider
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Jeda Sebelum Klik Lanjut",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = String.format(Locale.US, "%.1f detik", preferences.autoActionDelayMs / 1000f),
                        style = MaterialTheme.typography.labelSmall,
                        color = CyanPrimary
                    )
                }
                Slider(
                    value = preferences.autoActionDelayMs.toFloat(),
                    onValueChange = { raw ->
                        val stepped = ((raw / 250f).roundToInt() * 250L).coerceIn(500L, 2500L)
                        onChangeDelay(stepped)
                    },
                    valueRange = 500f..2500f,
                    steps = 7,
                    modifier = Modifier.testTag("auto_action_delay_slider"),
                    colors = SliderDefaults.colors(
                        thumbColor = CyanPrimary,
                        activeTrackColor = CyanPrimary,
                        inactiveTrackColor = SlateSurfaceVariant
                    )
                )
            }

            if (preferences.autoActionMode != AutoActionMode.MANUAL && !hasAccessibilityPermission) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = AmberWarning.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AccessibilityNew,
                            contentDescription = null,
                            tint = AmberWarning
                        )
                        Text(
                            text = "Aktifkan Layanan Aksesibilitas agar LayarAI bisa mengetuk jawaban & tombol Lanjut.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        FilledTonalButton(
                            onClick = onRequestAccessibilityPermission,
                            modifier = Modifier.minimumInteractiveComponentSize(),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Aktifkan")
                        }
                    }
                }
            }

            if (automationStatus.phase == AutomationPhase.RUNNING) {
                Button(
                    onClick = onCancelAutomation,
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("home_kill_switch_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CoralError,
                        contentColor = Color.White
                    )
                ) {
                    Icon(imageVector = Icons.Rounded.Stop, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("STOP / Batalkan Aksi Otomatis Sekarang")
                }
            } else if (automationStatus.logs.isNotEmpty()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = SlateSurfaceVariant.copy(alpha = 0.7f),
                    border = BorderStroke(1.dp, SlateBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Log Aksi Terakhir",
                            style = MaterialTheme.typography.labelSmall,
                            color = CyanPrimary
                        )
                        automationStatus.logs.takeLast(4).forEach { log ->
                            Text(
                                text = "• $log",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CustomBubbleAppearanceCard(
    preferences: UserPreferences,
    hasActiveProjection: Boolean,
    onPickImage: () -> Unit,
    onResetImage: () -> Unit,
    onSelectSize: (BubbleSizeOption) -> Unit,
    onChangeOpacity: (Float) -> Unit
) {
    val customBitmap = remember(
        preferences.customBubbleImagePath,
        preferences.customBubbleImageRevision
    ) {
        val path = preferences.customBubbleImagePath
        if (!path.isNullOrBlank() && File(path).exists()) {
            BitmapFactory.decodeFile(path)?.asImageBitmap()
        } else {
            null
        }
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = SlateSurface,
        border = BorderStroke(1.dp, SlateBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(ObsidianBackground)
                        .border(1.dp, SlateBorder, RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    val previewSize = preferences.bubbleSize.sizeDp.dp
                    Box(
                        modifier = Modifier
                            .size(previewSize)
                            .alpha(preferences.bubbleOpacity)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(Color(0xFF0E2942), Color(0xFF17204D))
                                )
                            )
                            .border(
                                2.dp,
                                Brush.linearGradient(colors = listOf(CyanPrimary, IndigoSecondary)),
                                CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (customBitmap != null) {
                            Image(
                                bitmap = customBitmap,
                                contentDescription = stringResource(R.string.cd_custom_bubble_preview),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = stringResource(R.string.cd_custom_bubble_preview),
                                tint = CyanPrimary,
                                modifier = Modifier.size((preferences.bubbleSize.sizeDp * 0.45f).dp)
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(if (hasActiveProjection) EmeraldTertiary else AmberWarning)
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (customBitmap != null) {
                            "Gambar Kustom Aktif"
                        } else {
                            "Ikon AI Bawaan"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(
                            onClick = onPickImage,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("pick_bubble_image_button"),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Image,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (customBitmap != null) "Ganti" else "Pilih Gambar",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }

                        if (customBitmap != null) {
                            OutlinedButton(
                                onClick = onResetImage,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("reset_bubble_image_button"),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, SlateBorder),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.RestartAlt,
                                    contentDescription = "Reset ikon bawaan",
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Reset",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Ukuran Gelembung",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BubbleSizeOption.entries.forEach { option ->
                        val selected = preferences.bubbleSize == option
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelectSize(option) }
                                .testTag("bubble_size_${option.id}"),
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) CyanPrimary.copy(alpha = 0.18f) else SlateSurfaceVariant,
                            border = BorderStroke(1.dp, if (selected) CyanPrimary else SlateBorder)
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${option.label} (${option.sizeDp}dp)",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (selected) CyanPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Transparansi Gelembung",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${(preferences.bubbleOpacity * 100).roundToInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = CyanPrimary
                    )
                }
                Slider(
                    value = preferences.bubbleOpacity,
                    onValueChange = onChangeOpacity,
                    valueRange = 0.4f..1.0f,
                    modifier = Modifier.testTag("bubble_opacity_slider"),
                    colors = SliderDefaults.colors(
                        thumbColor = CyanPrimary,
                        activeTrackColor = CyanPrimary,
                        inactiveTrackColor = SlateSurfaceVariant
                    )
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(SlateSurfaceVariant.copy(alpha = 0.7f))
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.VisibilityOff,
                    contentDescription = null,
                    tint = CyanPrimary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Tips sembunyikan: Seret gelembung ke bagian bawah layar, tekan ikon sembunyikan di kartu jawaban, atau atur dari panel notifikasi.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ModeOptionCard(
    mode: AnalysisMode,
    selected: Boolean,
    onClick: () -> Unit
) {
    val icon: ImageVector = when (mode) {
        AnalysisMode.DIRECT -> Icons.Rounded.Bolt
        AnalysisMode.SUMMARIZE -> Icons.Rounded.Summarize
        AnalysisMode.EXPLAIN -> Icons.Rounded.Psychology
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("home_mode_${mode.id}"),
        shape = RoundedCornerShape(18.dp),
        color = if (selected) CyanPrimary.copy(alpha = 0.12f) else SlateSurface,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) CyanPrimary else SlateBorder
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (selected) CyanPrimary.copy(alpha = 0.2f) else SlateSurfaceVariant
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (selected) CyanPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = mode.label,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (selected) CyanPrimary else MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = mode.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "Mode terpilih",
                    tint = CyanPrimary
                )
            }
        }
    }
}

@Composable
private fun PermissionsGuideCard(
    hasOverlayPermission: Boolean,
    hasNotificationPermission: Boolean,
    hasAccessibilityPermission: Boolean,
    hasActiveProjection: Boolean,
    isServiceRunning: Boolean,
    hasConfiguredApiKey: Boolean,
    onRequestOverlayPermission: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onRequestAccessibilityPermission: () -> Unit,
    onRequestProjectionPermission: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = SlateSurface,
        border = BorderStroke(1.dp, SlateBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            PermissionStepRow(
                icon = Icons.Rounded.Layers,
                title = "1. Tampil di Atas Aplikasi Lain",
                description = "Diperlukan agar gelembung AI & kartu jawaban bisa melayang di atas aplikasi lain.",
                isGranted = hasOverlayPermission,
                actionLabel = "Izinkan",
                testTag = "grant_overlay_permission_button",
                onAction = onRequestOverlayPermission
            )

            PermissionStepRow(
                icon = Icons.Rounded.NotificationsActive,
                title = "2. Notifikasi Layanan Aktif",
                description = "Menjaga layanan tetap berjalan & menyediakan tombol Tampilkan/STOP di notifikasi.",
                isGranted = hasNotificationPermission,
                actionLabel = "Izinkan",
                testTag = "grant_notification_permission_button",
                onAction = onRequestNotificationPermission
            )

            PermissionStepRow(
                icon = Icons.Rounded.CameraAlt,
                title = "3. Tangkap Layar (MediaProjection)",
                description = "Android meminta persetujuan tangkap layar per sesi saat tombol Aktifkan ditekan.",
                isGranted = hasActiveProjection,
                actionLabel = if (isServiceRunning) "Perbarui" else "Aktifkan",
                testTag = "grant_projection_permission_button",
                onAction = onRequestProjectionPermission
            )

            PermissionStepRow(
                icon = Icons.Rounded.AccessibilityNew,
                title = "4. Aksesibilitas (Auto-Jawab & Lanjut)",
                description = "Opsional untuk mode otomatis: membaca tombol non-sandi & mengetuk jawaban serta Lanjut.",
                isGranted = hasAccessibilityPermission,
                actionLabel = "Izinkan",
                testTag = "grant_accessibility_permission_button",
                onAction = onRequestAccessibilityPermission
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        (if (hasConfiguredApiKey) EmeraldTertiary else CyanPrimary).copy(alpha = 0.08f)
                    )
                    .border(
                        1.dp,
                        (if (hasConfiguredApiKey) EmeraldTertiary else CyanPrimary).copy(alpha = 0.3f),
                        RoundedCornerShape(14.dp)
                    )
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = null,
                    tint = if (hasConfiguredApiKey) EmeraldTertiary else CyanPrimary,
                    modifier = Modifier.size(20.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (hasConfiguredApiKey) {
                            "Mode Gemini API Key Aktif"
                        } else {
                            "Firebase AI Logic / Gemini API Key"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        color = if (hasConfiguredApiKey) EmeraldTertiary else CyanPrimary
                    )
                    Text(
                        text = if (hasConfiguredApiKey) {
                            "Inferensi multimodal terhubung langsung ke Google Gemini API melalui HTTPS tanpa kendala App Check."
                        } else {
                            "Emulator memakai Firebase AI Logic; untuk APK di HP fisik, masukkan Gemini API Key di kartu Pengaturan di atas."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun PermissionStepRow(
    icon: ImageVector,
    title: String,
    description: String,
    isGranted: Boolean,
    actionLabel: String,
    testTag: String,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(
                    if (isGranted) EmeraldTertiary.copy(alpha = 0.14f)
                    else AmberWarning.copy(alpha = 0.14f)
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isGranted) EmeraldTertiary else AmberWarning,
                modifier = Modifier.size(20.dp)
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (isGranted) {
            Surface(
                shape = CircleShape,
                color = EmeraldTertiary.copy(alpha = 0.16f)
            ) {
                Text(
                    text = "Aktif",
                    style = MaterialTheme.typography.labelSmall,
                    color = EmeraldTertiary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        } else {
            FilledTonalButton(
                onClick = onAction,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag(testTag),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text(text = actionLabel, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun PreferencesCard(
    preferences: UserPreferences,
    onSelectLanguage: (OutputLanguage) -> Unit,
    onToggleAutoCopy: (Boolean) -> Unit,
    onToggleHaptic: (Boolean) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = SlateSurface,
        border = BorderStroke(1.dp, SlateBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Bahasa Jawaban AI",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutputLanguage.entries.forEach { lang ->
                        val selected = preferences.outputLanguage == lang
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelectLanguage(lang) }
                                .testTag("language_${lang.id}"),
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) CyanPrimary.copy(alpha = 0.18f) else SlateSurfaceVariant,
                            border = BorderStroke(1.dp, if (selected) CyanPrimary else SlateBorder)
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = lang.label,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (selected) CyanPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = "Salin Jawaban Otomatis",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Langsung salin hasil ke clipboard setelah AI selesai.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = preferences.autoCopyEnabled,
                    onCheckedChange = onToggleAutoCopy,
                    modifier = Modifier.testTag("switch_auto_copy"),
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color(0xFF041C24),
                        checkedTrackColor = CyanPrimary
                    )
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = "Getar Saat Ketuk Gelembung",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Beri umpan balik getar ringan ketika layar ditangkap.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = preferences.hapticEnabled,
                    onCheckedChange = onToggleHaptic,
                    modifier = Modifier.testTag("switch_haptic"),
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color(0xFF041C24),
                        checkedTrackColor = CyanPrimary
                    )
                )
            }
        }
    }
}

@Composable
private fun GeminiApiKeyCard(
    savedUserKey: String,
    apiKeyTestState: ApiKeyTestState,
    onSaveAndVerify: (String) -> Unit,
    onClearKey: () -> Unit,
    onInputChanged: () -> Unit
) {
    var apiKeyInput by remember { mutableStateOf(savedUserKey) }
    var showApiKey by remember { mutableStateOf(false) }

    LaunchedEffect(savedUserKey) {
        if (savedUserKey != apiKeyInput && (apiKeyInput.isBlank() || savedUserKey.isBlank())) {
            apiKeyInput = savedUserKey
        }
    }

    val hasUserKey = GeminiDirectClient.isUsableApiKey(savedUserKey)
    val hasBuildKey = GeminiDirectClient.hasBuildConfigApiKey()
    val (statusLabel, statusColor) = when {
        hasUserKey -> "API Key Pengguna Aktif" to EmeraldTertiary
        hasBuildKey -> "API Key Build Aktif" to CyanPrimary
        else -> "Belum Diatur" to AmberWarning
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = SlateSurface,
        border = BorderStroke(1.dp, SlateBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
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
                        imageVector = Icons.Rounded.Key,
                        contentDescription = null,
                        tint = CyanPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Mode Koneksi Langsung",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = statusColor.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Text(
                text = "Tempel Gemini API Key dari Google AI Studio (aistudio.google.com/apikey) agar LayarAI bekerja langsung di HP fisik tanpa error Firebase App Check.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = apiKeyInput,
                onValueChange = {
                    apiKeyInput = it
                    onInputChanged()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("gemini_api_key_input"),
                singleLine = true,
                label = { Text("Gemini API Key") },
                placeholder = { Text("Tempel kunci API (misal AIza...)") },
                visualTransformation = if (showApiKey) {
                    VisualTransformation.None
                } else {
                    PasswordVisualTransformation()
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done
                ),
                trailingIcon = {
                    IconButton(
                        onClick = { showApiKey = !showApiKey },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = if (showApiKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = if (showApiKey) "Sembunyikan API Key" else "Tampilkan API Key"
                        )
                    }
                },
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = CyanPrimary,
                    unfocusedBorderColor = SlateBorder,
                    focusedContainerColor = SlateSurfaceVariant.copy(alpha = 0.6f),
                    unfocusedContainerColor = SlateSurfaceVariant.copy(alpha = 0.4f),
                    focusedLabelColor = CyanPrimary
                )
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { onSaveAndVerify(apiKeyInput) },
                    enabled = apiKeyTestState !is ApiKeyTestState.Verifying,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("save_gemini_api_key_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CyanPrimary,
                        contentColor = Color(0xFF041C24)
                    )
                ) {
                    if (apiKeyTestState is ApiKeyTestState.Verifying) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = Color(0xFF041C24)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Memverifikasi...")
                    } else {
                        Text("Simpan & Uji Key")
                    }
                }

                if (hasUserKey) {
                    OutlinedButton(
                        onClick = {
                            apiKeyInput = ""
                            onClearKey()
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("clear_gemini_api_key_button"),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, CoralError.copy(alpha = 0.55f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = CoralError)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Hapus API Key",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Hapus")
                    }
                }
            }

            when (apiKeyTestState) {
                is ApiKeyTestState.Valid -> {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = EmeraldTertiary.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, EmeraldTertiary.copy(alpha = 0.4f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = EmeraldTertiary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Gemini API Key valid dan siap dipakai!",
                                style = MaterialTheme.typography.bodySmall,
                                color = EmeraldTertiary
                            )
                        }
                    }
                }

                is ApiKeyTestState.Invalid -> {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = CoralError.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, CoralError.copy(alpha = 0.4f))
                    ) {
                        Text(
                            text = apiKeyTestState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp)
                        )
                    }
                }

                else -> Unit
            }

            Text(
                text = "Kunci disimpan secara lokal di perangkat Anda. Jangan bagikan APK yang berisi API Key bawaan secara publik.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    subtitle: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
