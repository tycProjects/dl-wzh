package com.aiscreentranslator.ui.dashboard

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aiscreentranslator.domain.model.CaptureMode
import com.aiscreentranslator.domain.model.ServiceStatus
import com.aiscreentranslator.domain.model.SourceLanguage
import com.aiscreentranslator.ui.theme.AppBrandLogo
import com.aiscreentranslator.ui.theme.CyanGlow
import com.aiscreentranslator.ui.theme.ElectricBlue
import com.aiscreentranslator.ui.theme.GamingIndigo
import com.aiscreentranslator.ui.theme.GlassBorder
import com.aiscreentranslator.ui.theme.GlassCard
import com.aiscreentranslator.ui.theme.LiveViolet
import com.aiscreentranslator.ui.theme.SectionHeader
import com.aiscreentranslator.ui.theme.StatusError
import com.aiscreentranslator.ui.theme.StatusSuccess
import com.aiscreentranslator.ui.theme.StatusWarning
import com.aiscreentranslator.ui.theme.StatusPill
import com.aiscreentranslator.ui.theme.TextPrimary
import com.aiscreentranslator.ui.theme.TextSecondary
import com.aiscreentranslator.ui.viewmodel.TranslatorViewModel

@Composable
fun DashboardScreen(
    viewModel: TranslatorViewModel,
    hasOverlayPermission: Boolean,
    hasNotificationPermission: Boolean,
    onRequestOverlayPermission: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onStartCapture: (CaptureMode) -> Unit,
    onStopCapture: () -> Unit,
    onSwitchLiveMode: (CaptureMode) -> Unit,
    onOpenTranslateTab: () -> Unit,
    onOpenSettingsTab: () -> Unit
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsState()
    val hasApiKey by viewModel.hasApiKey.collectAsState()
    val serviceStatus by viewModel.serviceStatus.collectAsState()
    val captureMode by viewModel.captureMode.collectAsState()
    val latestResult by viewModel.latestResult.collectAsState()
    val recentHistory by viewModel.recentHistory.collectAsState()
    val protectedNotice by viewModel.protectedScreenNotice.collectAsState()
    val quotaWarning by viewModel.quotaWarning.collectAsState()
    val contextCount by viewModel.contextTurnCount.collectAsState()

    var showPrivacyDialog by remember { mutableStateOf(false) }
    var pendingCaptureMode by remember { mutableStateOf<CaptureMode?>(null) }

    val isServiceRunning = serviceStatus == ServiceStatus.ACTIVE_INSTANT ||
        serviceStatus == ServiceStatus.ACTIVE_LIVE ||
        serviceStatus == ServiceStatus.PROTECTED_SCREEN

    fun initiateStart(mode: CaptureMode) {
        if (!settings.privacyNoticeAccepted) {
            pendingCaptureMode = mode
            showPrivacyDialog = true
            return
        }
        if (!hasOverlayPermission) {
            onRequestOverlayPermission()
            return
        }
        onStartCapture(mode)
    }

    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            containerColor = Color(0xFF10192D),
            icon = { Icon(Icons.Rounded.Security, contentDescription = null, tint = CyanGlow) },
            title = { Text("ความเป็นส่วนตัวก่อนเริ่มจับภาพหน้าจอ", color = TextPrimary) },
            text = {
                Text(
                    text = "• แอปจะขออนุญาต MediaProjection ทุกครั้งก่อนจับภาพหน้าจอ\n" +
                        "• ภาพหน้าจอถูกประมวลผลในหน่วยความจำด้วย ML Kit OCR บนเครื่องและไม่บันทึกภาพลงเครื่องอัตโนมัติ\n" +
                        "• เฉพาะข้อความที่ OCR อ่านได้เท่านั้นที่จะถูกส่งไปยังผู้ให้บริการ AI ที่คุณตั้งค่าไว้\n" +
                        "• ระบบไม่ข้ามหน้าจอที่ป้องกันด้วย FLAG_SECURE และมีปุ่มหยุดทันทีตลอดเวลา",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.acceptPrivacyNotice()
                        showPrivacyDialog = false
                        val mode = pendingCaptureMode ?: CaptureMode.INSTANT
                        if (!hasOverlayPermission) onRequestOverlayPermission() else onStartCapture(mode)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue)
                ) {
                    Text("รับทราบและดำเนินการต่อ")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPrivacyDialog = false }) {
                    Text("ยกเลิก", color = TextSecondary)
                }
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Header with App Logo, AI Status, and Quick Settings button
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppBrandLogo(size = 44.dp)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "AI Screen Translator",
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary
                        )
                        Text(
                            text = "OCR + Natural Thai AI",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary
                        )
                    }
                }
                IconButton(onClick = onOpenSettingsTab) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "AI Settings",
                        tint = CyanGlow
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Status Badges Row
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val (aiLabel, aiColor) = when {
                    settings.aiConfig.demoModeEnabled -> "Demo Mode (Offline)" to StatusWarning
                    hasApiKey || settings.aiConfig.useBackendProxy ->
                        "AI Ready: ${settings.aiConfig.providerType.displayName}" to StatusSuccess
                    else -> "ต้องตั้งค่า API Key" to StatusError
                }
                StatusPill(label = aiLabel, color = aiColor, pulsing = false)

                val (svcLabel, svcColor, pulse) = when (serviceStatus) {
                    ServiceStatus.ACTIVE_INSTANT -> Triple("กำลังทำงาน • Instant", ElectricBlue, true)
                    ServiceStatus.ACTIVE_LIVE -> Triple("กำลังแปลสด • Live", LiveViolet, true)
                    ServiceStatus.PROTECTED_SCREEN -> Triple("หน้าจอถูกป้องกัน (FLAG_SECURE)", StatusWarning, true)
                    ServiceStatus.ERROR -> Triple("เกิดข้อผิดพลาด", StatusError, false)
                    else -> Triple("พร้อมเริ่มการทำงาน", TextSecondary, false)
                }
                StatusPill(label = svcLabel, color = svcColor, pulsing = pulse)
            }
        }

        // Protected screen or API Quota alerts
        if (!protectedNotice.isNullOrBlank()) {
            item {
                GlassCard(borderColor = StatusWarning, glowTint = StatusWarning.copy(alpha = 0.12f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Warning, contentDescription = null, tint = StatusWarning)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(protectedNotice ?: "", style = MaterialTheme.typography.bodyMedium, color = Color(0xFFFEF08A))
                    }
                }
            }
        }

        if (!quotaWarning.isNullOrBlank()) {
            item {
                GlassCard(borderColor = StatusError, glowTint = StatusError.copy(alpha = 0.12f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Warning, contentDescription = null, tint = StatusError)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(quotaWarning ?: "", style = MaterialTheme.typography.bodyMedium, color = Color(0xFFFCA5A5))
                    }
                }
            }
        }

        // Missing API Key Setup Guidance Banner
        if (!hasApiKey && !settings.aiConfig.useBackendProxy && !settings.aiConfig.demoModeEnabled) {
            item {
                GlassCard(borderColor = StatusWarning.copy(alpha = 0.7f), glowTint = StatusWarning.copy(alpha = 0.08f)) {
                    Text(
                        text = "ยังไม่ได้ตั้งค่า AI API Key",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color(0xFFFDE68A)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "1. กดปุ่ม 'ตั้งค่า AI' ด้านล่าง\n2. เลือกผู้ให้บริการ (Gemini / OpenAI / Custom Proxy)\n3. ใส่ API Key ของคุณแล้วกดบันทึก (คีย์จะถูกเข้ารหัสด้วย Android Keystore)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onOpenSettingsTab,
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue)
                        ) {
                            Text("ไปที่หน้าตั้งค่า AI")
                        }
                        OutlinedButton(
                            onClick = { viewModel.setDemoMode(true) },
                            border = BorderStroke(1.dp, StatusWarning.copy(alpha = 0.6f))
                        ) {
                            Text("เปิด Demo Mode", color = Color(0xFFFDE68A))
                        }
                    }
                }
            }
        }

        // 2. Hero Start / Stop Screen Translation Card
        item {
            GlassCard(
                borderColor = if (isServiceRunning) CyanGlow else ElectricBlue.copy(alpha = 0.6f),
                glowTint = (if (isServiceRunning) LiveViolet else ElectricBlue).copy(alpha = 0.14f)
            ) {
                Text(
                    text = if (isServiceRunning) "ระบบแปลหน้าจอกำลังทำงาน" else "เริ่มการแปลหน้าจอแบบเรียลไทม์",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (isServiceRunning) {
                        "ใช้ปุ่มลอยบนหน้าจอเพื่อแปลทันที เลือกเฉพาะพื้นที่ หรือสลับเป็นโหมดแปลสดได้ตลอดเวลา"
                    } else {
                        "รองรับทั้งปุ่มลอยกดแปล (Instant + Select Area) และซับไตเติลแปลอัตโนมัติ (Continuous Live)"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                Spacer(modifier = Modifier.height(14.dp))

                // Primary CTA
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            Brush.horizontalGradient(
                                colors = if (isServiceRunning) {
                                    listOf(Color(0xFFDC2626), Color(0xFFEF4444))
                                } else {
                                    listOf(ElectricBlue, CyanGlow)
                                }
                            )
                        )
                        .clickable {
                            if (isServiceRunning) onStopCapture() else initiateStart(captureMode)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (isServiceRunning) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isServiceRunning) "หยุดการจับภาพและแปลหน้าจอ" else "Start Translation",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Instant Mode & Live Mode selector buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ModeCardButton(
                        modifier = Modifier.weight(1f),
                        title = "Instant Mode",
                        subtitle = "ปุ่มลอย + เลือกพื้นที่",
                        icon = Icons.Rounded.TouchApp,
                        selected = captureMode == CaptureMode.INSTANT,
                        accent = ElectricBlue,
                        onClick = {
                            if (isServiceRunning) onSwitchLiveMode(CaptureMode.INSTANT)
                            else initiateStart(CaptureMode.INSTANT)
                        }
                    )
                    ModeCardButton(
                        modifier = Modifier.weight(1f),
                        title = "Live Mode",
                        subtitle = "แปลต่อเนื่องอัตโนมัติ",
                        icon = Icons.Rounded.Subtitles,
                        selected = captureMode == CaptureMode.LIVE,
                        accent = LiveViolet,
                        onClick = {
                            if (isServiceRunning) onSwitchLiveMode(CaptureMode.LIVE)
                            else initiateStart(CaptureMode.LIVE)
                        }
                    )
                }
            }
        }

        // 3. Permissions Readiness Checklist
        if (!hasOverlayPermission || !hasNotificationPermission) {
            item {
                GlassCard(borderColor = GlassBorder) {
                    SectionHeader(
                        title = "สิทธิ์ที่จำเป็นสำหรับ Android",
                        icon = Icons.Rounded.Layers,
                        subtitle = "อนุญาตเพื่อให้ปุ่มลอยและระบบแจ้งเตือนทำงานได้อย่างสมบูรณ์"
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    if (!hasOverlayPermission) {
                        PermissionRow(
                            title = "สิทธิ์หน้าต่างลอย (Display over other apps)",
                            granted = false,
                            onGrant = onRequestOverlayPermission
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                    if (!hasNotificationPermission) {
                        PermissionRow(
                            title = "สิทธิ์การแจ้งเตือน (Foreground Service)",
                            granted = false,
                            onGrant = onRequestNotificationPermission
                        )
                    }
                }
            }
        }

        // 4. Language Selector (Source -> Thai) + Smart Gaming Mode Toggle
        item {
            GlassCard {
                SectionHeader(
                    title = "ภาษาต้นทาง → ภาษาปลายทาง (ภาษาไทย)",
                    icon = Icons.Rounded.Translate
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SourceLanguage.entries.forEach { lang ->
                        FilterChip(
                            selected = settings.sourceLanguage == lang,
                            onClick = { viewModel.setSourceLanguage(lang) },
                            label = { Text(lang.nativeLabel) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ElectricBlue.copy(alpha = 0.28f),
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(GamingIndigo.copy(alpha = 0.14f))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.SportsEsports, contentDescription = null, tint = CyanGlow)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Smart Gaming Translator",
                                style = MaterialTheme.typography.labelLarge,
                                color = TextPrimary
                            )
                            Text(
                                text = "รักษาชื่อเฉพาะ ศัพท์เกม RPG/MOBA และคำอธิบายสกิลครบถ้วน",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextSecondary
                            )
                        }
                    }
                    Switch(
                        checked = settings.gamingModeEnabled,
                        onCheckedChange = { viewModel.setGamingMode(it) },
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = GamingIndigo)
                    )
                }
            }
        }

        // 5. Latest Translation Preview + Context Counter
        item {
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionHeader(
                        title = "Translation Preview",
                        icon = Icons.Rounded.AutoFixHigh,
                        modifier = Modifier.weight(1f)
                    )
                    if (contextCount > 0) {
                        TextButton(onClick = {
                            viewModel.clearContext()
                            Toast.makeText(context, "ล้าง Context Memory แล้ว", Toast.LENGTH_SHORT).show()
                        }) {
                            Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp), tint = CyanGlow)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("ล้างบริบท ($contextCount)", color = CyanGlow, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                val preview = latestResult
                if (preview != null) {
                    Text(
                        text = preview.originalText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = preview.translatedText,
                        style = MaterialTheme.typography.bodyLarge,
                        color = TextPrimary,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${preview.detectedLanguage.thaiLabel} • ${preview.style.displayName} • ${preview.latencyMs}ms",
                            style = MaterialTheme.typography.labelMedium,
                            color = CyanGlow
                        )
                        Row {
                            IconButton(onClick = { copyText(context, preview.translatedText) }) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = "คัดลอก", tint = TextSecondary, modifier = Modifier.size(18.dp))
                            }
                            TextButton(onClick = onOpenTranslateTab) {
                                Text("ดูรายละเอียด", color = CyanGlow)
                            }
                        }
                    }
                } else {
                    Text(
                        text = "ยังไม่มีคำแปลล่าสุด กด Start Translation หรือไปที่แท็บ 'แปลข้อความ' เพื่อเริ่มใช้งาน",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    TextButton(onClick = onOpenTranslateTab) {
                        Text("เปิดหน้าแปลข้อความ →", color = CyanGlow)
                    }
                }
            }
        }

        // 6. Recent History
        item {
            SectionHeader(
                title = "ประวัติการแปลล่าสุด",
                icon = Icons.Rounded.History
            )
        }

        if (recentHistory.isEmpty()) {
            item {
                GlassCard {
                    Text(
                        text = "ยังไม่มีประวัติการแปล ข้อความที่คุณแปลจะปรากฏที่นี่โดยอัตโนมัติ (สามารถปิดการบันทึกได้ในหน้าตั้งค่า)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }
        } else {
            items(recentHistory.take(4), key = { it.id }) { entry ->
                GlassCard(contentPadding = 12.dp) {
                    Text(
                        text = entry.originalText,
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = entry.translatedText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { copyText(context, entry.translatedText) }) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "คัดลอก", tint = CyanGlow, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModeCardButton(
    modifier: Modifier,
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = if (selected) accent.copy(alpha = 0.22f) else Color(0xFF0C1322),
        border = BorderStroke(1.dp, if (selected) accent else GlassBorder)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Icon(imageVector = icon, contentDescription = null, tint = if (selected) accent else TextSecondary)
            Spacer(modifier = Modifier.height(6.dp))
            Text(text = title, style = MaterialTheme.typography.labelLarge, color = TextPrimary)
            Text(text = subtitle, style = MaterialTheme.typography.labelMedium, color = TextSecondary)
        }
    }
}

@Composable
private fun PermissionRow(
    title: String,
    granted: Boolean,
    onGrant: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Icon(
                imageVector = if (granted) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
                contentDescription = null,
                tint = if (granted) StatusSuccess else StatusWarning,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(text = title, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
        }
        if (!granted) {
            TextButton(onClick = onGrant) {
                Text("อนุญาต", color = CyanGlow)
            }
        }
    }
}

private fun copyText(context: Context, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("Thai Translation", text))
    Toast.makeText(context, "คัดลอกคำแปลแล้ว", Toast.LENGTH_SHORT).show()
}
