package com.aiscreentranslator.ui.history

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.aiscreentranslator.domain.model.SourceLanguage
import com.aiscreentranslator.domain.model.TranslationStyle
import com.aiscreentranslator.ui.theme.CyanGlow
import com.aiscreentranslator.ui.theme.ElectricBlue
import com.aiscreentranslator.ui.theme.GlassBorder
import com.aiscreentranslator.ui.theme.GlassCard
import com.aiscreentranslator.ui.theme.SectionHeader
import com.aiscreentranslator.ui.theme.StatusError
import com.aiscreentranslator.ui.theme.StatusWarning
import com.aiscreentranslator.ui.theme.TextPrimary
import com.aiscreentranslator.ui.theme.TextSecondary
import com.aiscreentranslator.ui.viewmodel.TranslatorViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HistoryScreen(viewModel: TranslatorViewModel) {
    val context = LocalContext.current
    val historyItems by viewModel.filteredHistory.collectAsState()
    val query by viewModel.historyQuery.collectAsState()
    val favoritesOnly by viewModel.favoritesOnly.collectAsState()

    var showDeleteAllConfirm by remember { mutableStateOf(false) }
    val dateFormatter = remember { SimpleDateFormat("dd MMM HH:mm", Locale.getDefault()) }

    if (showDeleteAllConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteAllConfirm = false },
            containerColor = Color(0xFF10192D),
            title = { Text("ลบประวัติการแปลทั้งหมด?", color = TextPrimary) },
            text = { Text("รายการประวัติทั้งหมดในฐานข้อมูลเครื่องจะถูกลบอย่างถาวร", color = TextSecondary) },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.clearAllHistory()
                        showDeleteAllConfirm = false
                        Toast.makeText(context, "ลบประวัติทั้งหมดแล้ว", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusError)
                ) { Text("ลบทั้งหมด") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteAllConfirm = false }) { Text("ยกเลิก", color = TextSecondary) }
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionHeader(
                    title = "ประวัติการแปล (Room DB)",
                    icon = Icons.Rounded.History,
                    subtitle = "ค้นหา คัดลอก ปักดาวรายการโปรด และจัดการข้อมูลของคุณเอง",
                    modifier = Modifier.weight(1f)
                )
                if (historyItems.isNotEmpty()) {
                    IconButton(onClick = { showDeleteAllConfirm = true }) {
                        Icon(Icons.Rounded.DeleteForever, contentDescription = "ลบทั้งหมด", tint = StatusError)
                    }
                }
            }
        }

        item {
            OutlinedTextField(
                value = query,
                onValueChange = { viewModel.setHistoryQuery(it) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = CyanGlow) },
                placeholder = { Text("ค้นหาข้อความต้นฉบับหรือคำแปลภาษาไทย...", color = TextSecondary) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = CyanGlow,
                    unfocusedBorderColor = GlassBorder,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                )
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = !favoritesOnly,
                    onClick = { viewModel.setFavoritesOnly(false) },
                    label = { Text("ทั้งหมด") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ElectricBlue.copy(alpha = 0.28f),
                        selectedLabelColor = Color.White
                    )
                )
                FilterChip(
                    selected = favoritesOnly,
                    onClick = { viewModel.setFavoritesOnly(true) },
                    leadingIcon = { Icon(Icons.Rounded.Star, contentDescription = null, modifier = Modifier.size(16.dp), tint = StatusWarning) },
                    label = { Text("รายการโปรด") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = StatusWarning.copy(alpha = 0.22f),
                        selectedLabelColor = Color.White
                    )
                )
            }
        }

        if (historyItems.isEmpty()) {
            item {
                GlassCard {
                    Text(
                        text = if (query.isNotBlank()) "ไม่พบรายการที่ตรงกับ \"$query\"" else "ยังไม่มีประวัติการแปลที่บันทึกไว้",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }
        } else {
            items(historyItems, key = { it.id }) { item ->
                GlassCard(contentPadding = 14.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val langLabel = SourceLanguage.fromCode(item.sourceLanguage).thaiLabel
                        val styleLabel = TranslationStyle.fromId(item.translationStyle).displayName
                        val timeText = dateFormatter.format(Date(item.timestampMs))
                        Text(
                            text = "$langLabel • $styleLabel • $timeText",
                            style = MaterialTheme.typography.labelMedium,
                            color = CyanGlow
                        )
                        Row {
                            IconButton(
                                onClick = { viewModel.toggleFavorite(item) },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = if (item.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                                    contentDescription = "Favorite",
                                    tint = if (item.isFavorite) StatusWarning else TextSecondary,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            IconButton(
                                onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("Thai Translation", item.translatedText))
                                    Toast.makeText(context, "คัดลอกคำแปลแล้ว", Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy", tint = TextSecondary, modifier = Modifier.size(18.dp))
                            }
                            IconButton(
                                onClick = { viewModel.deleteHistoryItem(item.id) },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = StatusError, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = item.originalText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = item.translatedText,
                        style = MaterialTheme.typography.bodyLarge,
                        color = TextPrimary
                    )
                }
            }
        }
    }
}
