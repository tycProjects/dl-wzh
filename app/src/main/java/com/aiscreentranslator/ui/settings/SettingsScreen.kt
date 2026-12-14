package com.aiscreentranslator.ui.settings

import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.aiscreentranslator.BuildConfig
import com.aiscreentranslator.domain.model.AiProviderType
import com.aiscreentranslator.domain.model.AppThemeMode
import com.aiscreentranslator.domain.model.PerformanceMode
import com.aiscreentranslator.domain.model.TranslationStyle
import com.aiscreentranslator.ui.theme.CyanGlow
import com.aiscreentranslator.ui.theme.ElectricBlue
import com.aiscreentranslator.ui.theme.GlassBorder
import com.aiscreentranslator.ui.theme.GlassCard
import com.aiscreentranslator.ui.theme.SectionHeader
import com.aiscreentranslator.ui.theme.StatusError
import com.aiscreentranslator.ui.theme.StatusPill
import com.aiscreentranslator.ui.theme.StatusSuccess
import com.aiscreentranslator.ui.theme.StatusWarning
import com.aiscreentranslator.ui.theme.TextPrimary
import com.aiscreentranslator.ui.theme.TextSecondary
import com.aiscreentranslator.ui.viewmodel.TranslatorViewModel
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(viewModel: TranslatorViewModel) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsState()
    val hasApiKey by viewModel.hasApiKey.collectAsState()
    val testMessage by viewModel.connectionTestMessage.collectAsState()
    val isTesting by viewModel.isTestingConnection.collectAsState()

    var endpointDraft by remember(settings.aiConfig.endpoint) { mutableStateOf(settings.aiConfig.endpoint) }
    var modelDraft by remember(settings.aiConfig.modelName) { mutableStateOf(settings.aiConfig.modelName) }
    var apiKeyDraft by remember { mutableStateOf("") }
    var tempDraft by remember(settings.aiConfig.temperature) { mutableFloatStateOf(settings.aiConfig.temperature) }
    var maxTokensDraft by remember(settings.aiConfig.maxTokens) { mutableIntStateOf(settings.aiConfig.maxTokens) }
    var timeoutDraft by remember(settings.aiConfig.timeoutSeconds) { mutableIntStateOf(settings.aiConfig.timeoutSeconds) }
    var useProxyDraft by remember(settings.aiConfig.useBackendProxy) { mutableStateOf(settings.aiConfig.useBackendProxy) }

    LaunchedEffect(settings.aiConfig) {
        endpointDraft = settings.aiConfig.endpoint
        modelDraft = settings.aiConfig.modelName
        tempDraft = settings.aiConfig.temperature
        maxTokensDraft = settings.aiConfig.maxTokens
        timeoutDraft = settings.aiConfig.timeoutSeconds
        useProxyDraft = settings.aiConfig.useBackendProxy
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. AI Provider & API Configuration
        item {
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionHeader(
                        title = "AI Provider & API Configuration",
                        icon = Icons.Rounded.Key,
                        modifier = Modifier.weight(1f)
                    )
                    StatusPill(
                        label = if (hasApiKey) "บันทึกคีย์แล้ว" else "ยังไม่มีคีย์",
                        color = if (hasApiKey) StatusSuccess else StatusWarning
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AiProviderType.entries.forEach { provider ->
                        FilterChip(
                            selected = settings.aiConfig.providerType == provider,
                            onClick = { viewModel.selectProvider(provider) },
                            label = { Text(provider.displayName) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ElectricBlue.copy(alpha = 0.28f),
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = endpointDraft,
                    onValueChange = { endpointDraft = it },
                    label = { Text("API Endpoint") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = fieldColors()
                )

                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = apiKeyDraft,
                    onValueChange = { apiKeyDraft = it },
                    label = { Text(if (hasApiKey) "API Key ใหม่ (คีย์เดิมเข้ารหัสเก็บไว้แล้ว)" else "API Key (ไม่แสดงบนหน้าจอหรือ Log)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = fieldColors()
                )

                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = modelDraft,
                    onValueChange = { modelDraft = it },
                    label = { Text("Model Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = fieldColors()
                )

                // Model presets
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    settings.aiConfig.providerType.recommendedModels.forEach { preset ->
                        FilterChip(
                            selected = modelDraft == preset,
                            onClick = { modelDraft = preset },
                            label = { Text(preset) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Text("Temperature: ${"%.2f".format(tempDraft)}", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                Slider(
                    value = tempDraft,
                    onValueChange = { tempDraft = it },
                    valueRange = 0f..1f,
                    colors = sliderColors()
                )

                Text("Max Tokens: $maxTokensDraft", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                Slider(
                    value = maxTokensDraft.toFloat(),
                    onValueChange = { maxTokensDraft = (it / 64f).roundToInt() * 64 },
                    valueRange = 256f..2048f,
                    colors = sliderColors()
                )

                Text("Request Timeout: ${timeoutDraft}s", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                Slider(
                    value = timeoutDraft.toFloat(),
                    onValueChange = { timeoutDraft = it.roundToInt() },
                    valueRange = 10f..60f,
                    colors = sliderColors()
                )

                SettingSwitchRow(
                    title = "Backend Proxy Mode",
                    subtitle = "อนุญาตเชื่อมต่อ Custom/Proxy Endpoint โดยไม่ต้องเก็บ Secret ไว้ในเครื่อง",
                    checked = useProxyDraft,
                    onCheckedChange = { useProxyDraft = it }
                )

                SettingSwitchRow(
                    title = "Demo Mode (แยกจาก API Mode ชัดเจน)",
                    subtitle = "ใช้เฉพาะทดลอง UI แบบออฟไลน์ คำแปลทุกบรรทัดจะติดป้าย [DEMO]",
                    checked = settings.aiConfig.demoModeEnabled,
                    onCheckedChange = { viewModel.setDemoMode(it) }
                )

                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            if (apiKeyDraft.isNotBlank()) {
                                viewModel.saveApiKey(apiKeyDraft)
                                apiKeyDraft = ""
                            }
                            viewModel.saveAiConfig(
                                settings.aiConfig.copy(
                                    endpoint = endpointDraft,
                                    modelName = modelDraft,
                                    temperature = tempDraft,
                                    maxTokens = maxTokensDraft,
                                    timeoutSeconds = timeoutDraft,
                                    useBackendProxy = useProxyDraft
                                )
                            )
                            Toast.makeText(context, "บันทึกการตั้งค่า AI แล้ว", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue)
                    ) {
                        Text("บันทึกการตั้งค่า")
                    }
                    OutlinedButton(
                        onClick = { viewModel.testApiConnection() },
                        enabled = !isTesting,
                        border = BorderStroke(1.dp, CyanGlow)
                    ) {
                        if (isTesting) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = CyanGlow)
                        } else {
                            Text("ทดสอบ API", color = CyanGlow)
                        }
                    }
                }

                if (hasApiKey) {
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = {
                            viewModel.clearApiKey()
                            Toast.makeText(context, "ลบ API Key ออกจาก Keystore แล้ว", Toast.LENGTH_SHORT).show()
                        },
                        border = BorderStroke(1.dp, StatusError.copy(alpha = 0.7f))
                    ) {
                        Text("ลบ API Key ที่บันทึกไว้", color = Color(0xFFFCA5A5))
                    }
                }

                testMessage?.let { msg ->
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (msg.startsWith("✓")) StatusSuccess else Color(0xFFFCA5A5)
                    )
                }
            }
        }

        // 2. Translation Style Default
        item {
            GlassCard {
                SectionHeader(title = "Translation Style (ค่าเริ่มต้น)", icon = Icons.Rounded.AutoAwesome)
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TranslationStyle.entries.forEach { style ->
                        FilterChip(
                            selected = settings.translationStyle == style,
                            onClick = { viewModel.setTranslationStyle(style) },
                            label = { Text(style.displayName) }
                        )
                    }
                }
                Text(
                    text = settings.translationStyle.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }
        }

        // 3. OCR Settings
        item {
            GlassCard {
                SectionHeader(
                    title = "OCR Settings (ML Kit Latin + Chinese)",
                    icon = Icons.Rounded.DocumentScanner
                )
                Spacer(modifier = Modifier.height(8.dp))
                SettingSwitchRow(
                    title = "เพิ่มความคมชัดข้อความขนาดเล็ก",
                    subtitle = "ขยายภาพและปรับคอนทราสต์อัตโนมัติสำหรับฟอนต์เกมหรือแชตขนาดเล็ก",
                    checked = settings.ocrSmallTextBoost,
                    onCheckedChange = {
                        viewModel.updateOcrSettings(it, settings.ocrMinConfidence, settings.ocrSuppressDuplicates)
                    }
                )
                SettingSwitchRow(
                    title = "กรองข้อความซ้ำซ้อน",
                    subtitle = "รวมกล่องข้อความซ้อนทับเมื่ออ่านภาษาอังกฤษและภาษาจีนพร้อมกัน",
                    checked = settings.ocrSuppressDuplicates,
                    onCheckedChange = {
                        viewModel.updateOcrSettings(settings.ocrSmallTextBoost, settings.ocrMinConfidence, it)
                    }
                )
                Text(
                    text = "เกณฑ์ความมั่นใจขั้นต่ำของ OCR: ${(settings.ocrMinConfidence * 100).roundToInt()}%",
                    style = MaterialTheme.typography.labelLarge,
                    color = TextPrimary
                )
                Slider(
                    value = settings.ocrMinConfidence,
                    onValueChange = {
                        viewModel.updateOcrSettings(settings.ocrSmallTextBoost, it, settings.ocrSuppressDuplicates)
                    },
                    valueRange = 0.25f..0.80f,
                    colors = sliderColors()
                )
            }
        }

        // 4. Floating Button & Overlay Settings
        item {
            GlassCard {
                SectionHeader(title = "Floating Button & Overlay Settings", icon = Icons.Rounded.Layers)
                Spacer(modifier = Modifier.height(8.dp))
                Text("ขนาดปุ่มลอย: ${settings.floatingButtonSizeDp} dp", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                Slider(
                    value = settings.floatingButtonSizeDp.toFloat(),
                    onValueChange = {
                        viewModel.updateOverlaySettings(
                            sizeDp = it.roundToInt(),
                            buttonOpacity = settings.floatingButtonOpacity,
                            liveOpacity = settings.liveOverlayOpacity,
                            showOriginal = settings.showOriginalInOverlay
                        )
                    },
                    valueRange = 44f..76f,
                    colors = sliderColors()
                )

                Text("ความทึบปุ่มลอย: ${(settings.floatingButtonOpacity * 100).roundToInt()}%", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                Slider(
                    value = settings.floatingButtonOpacity,
                    onValueChange = {
                        viewModel.updateOverlaySettings(
                            sizeDp = settings.floatingButtonSizeDp,
                            buttonOpacity = it,
                            liveOpacity = settings.liveOverlayOpacity,
                            showOriginal = settings.showOriginalInOverlay
                        )
                    },
                    valueRange = 0.35f..1.0f,
                    colors = sliderColors()
                )

                Text("ความทึบหน้าต่าง Live Subtitle: ${(settings.liveOverlayOpacity * 100).roundToInt()}%", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                Slider(
                    value = settings.liveOverlayOpacity,
                    onValueChange = {
                        viewModel.updateOverlaySettings(
                            sizeDp = settings.floatingButtonSizeDp,
                            buttonOpacity = settings.floatingButtonOpacity,
                            liveOpacity = it,
                            showOriginal = settings.showOriginalInOverlay
                        )
                    },
                    valueRange = 0.45f..1.0f,
                    colors = sliderColors()
                )

                SettingSwitchRow(
                    title = "แสดงข้อความต้นฉบับใน Overlay",
                    subtitle = "ช่วยให้ตรวจสอบความแม่นยำของ OCR ควบคู่กับคำแปลภาษาไทย",
                    checked = settings.showOriginalInOverlay,
                    onCheckedChange = {
                        viewModel.updateOverlaySettings(
                            sizeDp = settings.floatingButtonSizeDp,
                            buttonOpacity = settings.floatingButtonOpacity,
                            liveOpacity = settings.liveOverlayOpacity,
                            showOriginal = it
                        )
                    }
                )
            }
        }

        // 5. Live Translation & Battery Optimization
        item {
            GlassCard {
                SectionHeader(
                    title = "Live Translation & Battery Optimization",
                    icon = Icons.Rounded.BatterySaver,
                    subtitle = "ควบคุมความถี่การสุ่มเฟรมและการจำกัดจำนวนคำขอ API เพื่อประหยัดแบตเตอรี่"
                )
                Spacer(modifier = Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PerformanceMode.entries.forEach { mode ->
                        val selected = settings.performanceMode == mode
                        OutlinedButton(
                            onClick = { viewModel.setPerformanceMode(mode) },
                            modifier = Modifier.fillMaxWidth(),
                            border = BorderStroke(1.dp, if (selected) CyanGlow else GlassBorder),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (selected) ElectricBlue.copy(alpha = 0.20f) else Color.Transparent
                            )
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = "${mode.displayName} — ${mode.thaiLabel}",
                                    color = if (selected) Color.White else TextPrimary,
                                    style = MaterialTheme.typography.labelLarge
                                )
                                Text(
                                    text = "สุ่มภาพทุก ${mode.frameIntervalMs}ms • Debounce ${mode.debounceMs}ms • สูงสุด ${mode.maxRequestsPerMinute} req/min",
                                    color = TextSecondary,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }
                }
            }
        }

        // 6. Privacy & Security Settings
        item {
            GlassCard {
                SectionHeader(title = "Privacy & Security", icon = Icons.Rounded.Security)
                Spacer(modifier = Modifier.height(8.dp))
                SettingSwitchRow(
                    title = "บันทึกประวัติการแปลลงเครื่อง (Room DB)",
                    subtitle = "ไม่บันทึกภาพหน้าจอลงเครื่องโดยอัตโนมัติ และคุณสามารถลบประวัติได้ทุกเมื่อ",
                    checked = settings.saveTranslationHistory,
                    onCheckedChange = { viewModel.setSaveHistory(it) }
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        viewModel.clearContext()
                        Toast.makeText(context, "ล้าง Context Memory แล้ว", Toast.LENGTH_SHORT).show()
                    }) {
                        Text("ล้าง Context", color = CyanGlow)
                    }
                    OutlinedButton(
                        onClick = {
                            viewModel.clearAllHistory()
                            Toast.makeText(context, "ลบประวัติการแปลทั้งหมดแล้ว", Toast.LENGTH_SHORT).show()
                        },
                        border = BorderStroke(1.dp, StatusError.copy(alpha = 0.6f))
                    ) {
                        Text("ลบประวัติทั้งหมด", color = Color(0xFFFCA5A5))
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "• ใช้ MediaProjection API ที่ผู้ใช้กดยืนยันทุกครั้ง ไม่ใช้ Accessibility Service\n" +
                        "• ไม่ข้ามการป้องกัน FLAG_SECURE ของแอปธนาคารหรือแอปที่มีการป้องกัน\n" +
                        "• API Key เข้ารหัสด้วย Android Keystore AES-256-GCM และไม่แสดงใน Log",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary
                )
            }
        }

        // 7. Theme Settings
        item {
            GlassCard {
                SectionHeader(title = "Theme Settings", icon = Icons.Rounded.DarkMode)
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.themeMode == mode,
                            onClick = { viewModel.setThemeMode(mode) },
                            label = { Text(mode.thaiLabel) }
                        )
                    }
                }
            }
        }

        // 8. About App
        item {
            GlassCard {
                SectionHeader(title = "About App", icon = Icons.Rounded.Info)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "AI Screen Translator — Android Native Edition v${BuildConfig.VERSION_NAME}\n" +
                        "Architecture: Kotlin • Jetpack Compose • Material 3 • MVVM • Coroutines\n" +
                        "OCR Engine: Google ML Kit Text Recognition (Latin + Chinese Simplified & Traditional)\n" +
                        "Device Android API: ${Build.VERSION.SDK_INT} (รองรับ Android 10–16, ARM64)",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.labelLarge, color = TextPrimary)
            Text(text = subtitle, style = MaterialTheme.typography.labelMedium, color = TextSecondary)
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = ElectricBlue)
        )
    }
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = CyanGlow,
    unfocusedBorderColor = GlassBorder,
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary
)

@Composable
private fun sliderColors() = SliderDefaults.colors(
    thumbColor = CyanGlow,
    activeTrackColor = ElectricBlue
)
