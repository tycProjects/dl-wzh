package com.aiscreentranslator.ui.translate

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.aiscreentranslator.domain.model.TranslationStyle
import com.aiscreentranslator.ui.theme.CyanGlow
import com.aiscreentranslator.ui.theme.ElectricBlue
import com.aiscreentranslator.ui.theme.GamingIndigo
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

@Composable
fun TranslationScreen(
    viewModel: TranslatorViewModel,
    onOpenSettingsTab: () -> Unit
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsState()
    val inputText by viewModel.manualInputText.collectAsState()
    val latestResult by viewModel.latestResult.collectAsState()
    val latestError by viewModel.latestError.collectAsState()
    val isBusy by viewModel.isBusy.collectAsState()
    val contextCount by viewModel.contextTurnCount.collectAsState()
    val glossary by viewModel.glossaryEntries.collectAsState()

    var showAlternatives by remember { mutableStateOf(true) }
    var showGlossaryDialog by remember { mutableStateOf(false) }

    if (showGlossaryDialog) {
        GamingGlossaryDialog(
            entries = glossary,
            onAdd = { src, tgt, cat, game -> viewModel.addGlossaryTerm(src, tgt, cat, game) },
            onDelete = { viewModel.deleteGlossaryTerm(it) },
            onDismiss = { showGlossaryDialog = false }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionHeader(
                    title = "หน้าแปลข้อความ (AI Translation)",
                    icon = Icons.Rounded.Translate,
                    subtitle = "แปลอังกฤษ / จีนตัวย่อ / จีนตัวเต็ม เป็นภาษาไทยอย่างเป็นธรรมชาติ",
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { showGlossaryDialog = true }) {
                    Icon(Icons.Rounded.Book, contentDescription = "Gaming Glossary", tint = CyanGlow)
                }
            }
        }

        // Translation Style Chips + Context Memory Bar
        item {
            GlassCard(contentPadding = 14.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("สไตล์การแปล", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        StatusPill(
                            label = "Context: $contextCount ประโยค",
                            color = if (contextCount > 0) CyanGlow else TextSecondary
                        )
                        if (contextCount > 0) {
                            Spacer(modifier = Modifier.width(6.dp))
                            IconButton(
                                onClick = {
                                    viewModel.clearContext()
                                    Toast.makeText(context, "ล้างบริบทบทสนทนาแล้ว", Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(Icons.Rounded.DeleteSweep, contentDescription = "ล้างบริบท", tint = StatusWarning, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TranslationStyle.entries.forEach { style ->
                        FilterChip(
                            selected = settings.translationStyle == style,
                            onClick = { viewModel.setTranslationStyle(style) },
                            label = { Text("${style.displayName} (${style.thaiLabel})") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ElectricBlue.copy(alpha = 0.30f),
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }
            }
        }

        // Original Text Card
        item {
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Original Text (ต้นฉบับ)", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    if (inputText.isNotEmpty()) {
                        TextButton(onClick = { viewModel.setManualInputText("") }) {
                            Text("ล้างข้อความ", color = TextSecondary)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { viewModel.setManualInputText(it) },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                    maxLines = 7,
                    placeholder = {
                        Text(
                            "วางข้อความภาษาอังกฤษหรือภาษาจีน หรือข้อความจาก Screen OCR จะมาแสดงที่นี่...",
                            color = TextSecondary
                        )
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CyanGlow,
                        unfocusedBorderColor = GlassBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { viewModel.translateManualText(forceBypassCache = false) },
                        enabled = !isBusy && inputText.isNotBlank(),
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue)
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("กำลังแปล...")
                        } else {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("แปลเป็นภาษาไทย")
                        }
                    }
                    OutlinedButton(
                        onClick = { viewModel.translateManualText(forceBypassCache = true) },
                        enabled = !isBusy && inputText.isNotBlank(),
                        border = BorderStroke(1.dp, CyanGlow.copy(alpha = 0.6f))
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "แปลใหม่", tint = CyanGlow, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("แปลใหม่", color = CyanGlow)
                    }
                }
            }
        }

        // Error Banner (including API Key missing setup instructions)
        latestError?.let { error ->
            item {
                GlassCard(borderColor = StatusError, glowTint = StatusError.copy(alpha = 0.12f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Warning, contentDescription = null, tint = StatusError)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("ไม่สามารถแปลได้", style = MaterialTheme.typography.titleMedium, color = Color(0xFFFCA5A5))
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(error.userMessage, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onOpenSettingsTab,
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue)
                        ) {
                            Text("ตั้งค่า AI API")
                        }
                        TextButton(onClick = { viewModel.clearLatestError() }) {
                            Text("ปิดแจ้งเตือน", color = TextSecondary)
                        }
                    }
                }
            }
        }

        // Thai Translation Output Card
        latestResult?.let { result ->
            item {
                GlassCard(borderColor = CyanGlow.copy(alpha = 0.7f), glowTint = ElectricBlue.copy(alpha = 0.10f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Thai Translation (คำแปลภาษาไทย)", style = MaterialTheme.typography.titleMedium, color = CyanGlow)
                        StatusPill(
                            label = if (result.isDemoResult) "DEMO MODE" else result.detectedLanguage.thaiLabel,
                            color = if (result.isDemoResult) StatusWarning else StatusSuccess
                        )
                    }

                    result.confidenceWarning?.let { warning ->
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "⚠ $warning",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFFFDE047)
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = result.translatedText,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Medium
                    )

                    result.toneNote?.let { note ->
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "💡 บริบท / น้ำเสียง: $note",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFFA5B4FC)
                        )
                    }

                    if (result.preservedTerms.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "คำศัพท์เฉพาะที่คงไว้: ${result.preservedTerms.joinToString(", ")}",
                            style = MaterialTheme.typography.labelMedium,
                            color = CyanGlow
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("Thai Translation", result.translatedText))
                                Toast.makeText(context, "คัดลอกคำแปลแล้ว", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue)
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("คัดลอก")
                        }
                        OutlinedButton(
                            onClick = { viewModel.retranslateLatest() },
                            border = BorderStroke(1.dp, CyanGlow.copy(alpha = 0.6f))
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, tint = CyanGlow, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("แปลใหม่", color = CyanGlow)
                        }
                        OutlinedButton(
                            onClick = { showAlternatives = !showAlternatives },
                            border = BorderStroke(1.dp, GamingIndigo)
                        ) {
                            Icon(
                                imageVector = if (showAlternatives) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = null,
                                tint = Color(0xFFC4B5FD),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("ทางเลือก (${result.alternatives.size})", color = Color(0xFFC4B5FD))
                        }
                    }

                    // Alternative Translations Panel
                    if (showAlternatives && result.alternatives.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0xFF0A1020))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("คำแปลทางเลือก", style = MaterialTheme.typography.labelLarge, color = CyanGlow)
                            result.alternatives.forEachIndexed { idx, alt ->
                                Text(
                                    text = "${idx + 1}. $alt",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextPrimary
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "${result.providerName} • ${result.latencyMs}ms • ใช้บริบท ${result.usedContextCount} ประโยค" +
                            if (result.fromCache) " • Cache" else "",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun GamingGlossaryDialog(
    entries: List<com.aiscreentranslator.data.local.db.GlossaryEntity>,
    onAdd: (String, String, String, String) -> Unit,
    onDelete: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    var sourceTerm by remember { mutableStateOf("") }
    var targetTerm by remember { mutableStateOf("") }
    var gameTitle by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF0F182C),
        title = { Text("พจนานุกรมคำศัพท์เกม (Smart Gaming Glossary)", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "เพิ่มชื่อตัวละคร สกิล หรือศัพท์เฉพาะในเกม เพื่อให้ AI คงความหมายและแปลสม่ำเสมอทุกครั้ง",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                OutlinedTextField(
                    value = sourceTerm,
                    onValueChange = { sourceTerm = it },
                    label = { Text("คำต้นฉบับ (EN/ZH)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = targetTerm,
                    onValueChange = { targetTerm = it },
                    label = { Text("คำแปลภาษาไทยที่ต้องการ") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = gameTitle,
                    onValueChange = { gameTitle = it },
                    label = { Text("ชื่อเกม (ไม่บังคับ)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        if (sourceTerm.isNotBlank() && targetTerm.isNotBlank()) {
                            onAdd(sourceTerm, targetTerm, "Custom", gameTitle)
                            sourceTerm = ""
                            targetTerm = ""
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("เพิ่มคำศัพท์")
                }

                if (entries.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    LazyColumn(modifier = Modifier.height(160.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(entries, key = { it.id }) { item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFF17233B))
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${item.sourceTerm} → ${item.targetTerm}", color = TextPrimary, style = MaterialTheme.typography.bodyMedium)
                                    if (item.gameTitle.isNotBlank()) {
                                        Text(item.gameTitle, color = CyanGlow, style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                                IconButton(onClick = { onDelete(item.id) }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "ลบ", tint = StatusError, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("ปิด", color = CyanGlow) }
        }
    )
}
