package com.example.ui

import android.content.Intent
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.MediaStorageHelper
import com.example.model.ExportBitrate
import com.example.model.ExportFrameRate
import com.example.model.ExportResolution
import com.example.model.VideoProject
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.SuccessMint
import com.example.viewmodel.ExportState
import java.io.File

@Composable
fun ExportSettingsDialog(
    project: VideoProject,
    onSelectResolution: (ExportResolution) -> Unit,
    onSelectFrameRate: (ExportFrameRate) -> Unit,
    onSelectBitrate: (ExportBitrate) -> Unit,
    onToggleWatermark: () -> Unit,
    onStartExport: () -> Unit,
    onDismiss: () -> Unit
) {
    val cs = MaterialTheme.colorScheme

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = cs.surface,
        title = {
            Text(
                text = "এক্সপোর্ট সেটিংস",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("ভিডিও রেজোলিউশন (সর্বোচ্চ 4K)", style = MaterialTheme.typography.titleSmall, color = cs.onSurfaceVariant)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ExportResolution.entries.forEach { res ->
                        val active = project.exportResolution == res
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelectResolution(res) }
                                .testTag("export_res_${res.label.lowercase()}"),
                            color = if (active) NeonEmerald.copy(alpha = 0.2f) else cs.surfaceVariant,
                            shape = RoundedCornerShape(12.dp),
                            border = androidx.compose.foundation.BorderStroke(
                                1.5.dp,
                                if (active) NeonEmerald else cs.outline
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 9.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = res.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (active) NeonEmerald else cs.onSurface
                                )
                                Text(
                                    text = res.subLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = cs.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                Text("ফ্রেম রেট (24 / 30 / 60 FPS)", style = MaterialTheme.typography.titleSmall, color = cs.onSurfaceVariant)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ExportFrameRate.entries.forEach { fps ->
                        val active = project.exportFrameRate == fps
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelectFrameRate(fps) }
                                .testTag("export_fps_${fps.fps}"),
                            color = if (active) NeonEmerald.copy(alpha = 0.2f) else cs.surfaceVariant,
                            shape = RoundedCornerShape(12.dp),
                            border = androidx.compose.foundation.BorderStroke(
                                1.5.dp,
                                if (active) NeonEmerald else cs.outline
                            )
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = fps.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (active) NeonEmerald else cs.onSurface
                                )
                            }
                        }
                    }
                }

                Text("বিটরেট", style = MaterialTheme.typography.titleSmall, color = cs.onSurfaceVariant)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ExportBitrate.entries.forEach { br ->
                        val active = project.exportBitrate == br
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelectBitrate(br) },
                            color = if (active) NeonEmerald.copy(alpha = 0.2f) else cs.surfaceVariant,
                            shape = RoundedCornerShape(12.dp),
                            border = androidx.compose.foundation.BorderStroke(
                                1.5.dp,
                                if (active) NeonEmerald else cs.outline
                            )
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = br.labelBn,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (active) NeonEmerald else cs.onSurface
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, cs.outline, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("ওয়াটারমার্ক যোগ করুন", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = project.includeWatermark,
                        onCheckedChange = { onToggleWatermark() }
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, cs.outline, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Folder, contentDescription = null, tint = NeonEmerald, modifier = Modifier.size(18.dp))
                    Column {
                        Text("সেভ লোকেশন", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                        Text("Phone Storage (Movies/CutCraft)", style = MaterialTheme.typography.bodySmall, color = cs.onSurface)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onStartExport,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("confirm_start_export_button"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = NeonEmerald, contentColor = Color(0xFF04140B))
            ) {
                Icon(Icons.Default.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("এক্সপোর্ট করুন", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("বাতিল")
            }
        }
    )
}

@Composable
fun ExportDialog(
    exportState: ExportState,
    mediaHelper: MediaStorageHelper,
    onCancelExport: () -> Unit,
    onDismiss: () -> Unit
) {
    if (exportState is ExportState.Idle) return
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme

    AlertDialog(
        onDismissRequest = {
            if (exportState !is ExportState.Exporting) onDismiss()
        },
        containerColor = cs.surface,
        title = {
            when (exportState) {
                is ExportState.Exporting -> Text("ভিডিও এক্সপোর্ট হচ্ছে...")
                is ExportState.Success -> Text("ভিডিও প্রস্তুত!", color = SuccessMint)
                is ExportState.Error -> Text("এক্সপোর্ট ব্যর্থ হয়েছে", color = ErrorRed)
                ExportState.Idle -> Unit
            }
        },
        text = {
            when (exportState) {
                is ExportState.Exporting -> {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "অডিও, ওভারলে, ইফেক্ট ও অ্যানিমেশনসহ MP4 রেন্ডার চলছে...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = cs.onSurfaceVariant
                        )
                        LinearProgressIndicator(
                            progress = { (exportState.progressPercent.coerceIn(0, 100)) / 100f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp),
                            color = NeonEmerald
                        )
                        Text(
                            text = "${exportState.progressPercent}% সম্পন্ন",
                            style = MaterialTheme.typography.labelLarge,
                            color = NeonEmerald
                        )
                    }
                }
                is ExportState.Success -> {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = SuccessMint,
                            modifier = Modifier.size(48.dp)
                        )
                        Text(
                            text = "আপনার MP4 ভিডিও সফলভাবে তৈরি হয়েছে (${formatFileSize(exportState.fileSizeBytes)})",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        if (exportState.galleryUriString != null) {
                            Text(
                                text = "গ্যালারিতে সংরক্ষিত: Movies/CutCraft",
                                style = MaterialTheme.typography.bodySmall,
                                color = ElectricCyan
                            )
                        }
                    }
                }
                is ExportState.Error -> {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.ErrorOutline,
                            contentDescription = null,
                            tint = ErrorRed,
                            modifier = Modifier.size(40.dp)
                        )
                        Text(exportState.message, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                ExportState.Idle -> Unit
            }
        },
        confirmButton = {
            when (exportState) {
                is ExportState.Exporting -> {
                    TextButton(onClick = onCancelExport, modifier = Modifier.testTag("cancel_export_button")) {
                        Text("বাতিল করুন", color = ErrorRed)
                    }
                }
                is ExportState.Success -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                val file = File(exportState.outputPath)
                                val shareUri = mediaHelper.getShareUri(file)
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "video/mp4"
                                    putExtra(Intent.EXTRA_STREAM, shareUri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                runCatching { context.startActivity(Intent.createChooser(intent, "ভিডিও শেয়ার করুন")) }
                            },
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("শেয়ার")
                        }
                        Button(
                            onClick = {
                                val file = File(exportState.outputPath)
                                val viewUri = mediaHelper.getShareUri(file)
                                val intent = Intent(Intent.ACTION_VIEW).apply {
                                    setDataAndType(viewUri, "video/mp4")
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                runCatching { context.startActivity(intent) }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = NeonEmerald, contentColor = Color(0xFF04140B)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.testTag("play_exported_video_button")
                        ) {
                            Icon(Icons.Default.PlayCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("দেখুন", fontWeight = FontWeight.Bold)
                        }
                    }
                }
                is ExportState.Error -> {
                    Button(onClick = onDismiss) { Text("ঠিক আছে") }
                }
                ExportState.Idle -> Unit
            }
        },
        dismissButton = {
            if (exportState is ExportState.Success) {
                TextButton(onClick = onDismiss) {
                    Text("সম্পন্ন")
                }
            }
        }
    )
}
