package com.example.ui.editor

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.LocalStudioStrings
import com.example.engine.ExportState
import com.example.model.ExportFps
import com.example.model.ExportResolution
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldMint
import com.example.ui.theme.StudioCoral
import java.util.Locale

@Composable
fun ExportDialog(
    initialResolution: ExportResolution,
    initialFps: ExportFps,
    initialWatermark: Boolean,
    exportState: ExportState,
    onStartExport: (ExportResolution, ExportFps, Boolean) -> Unit,
    onCancelExport: () -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalStudioStrings.current
    val context = LocalContext.current
    var selectedRes by remember { mutableStateOf(initialResolution) }
    var selectedFps by remember { mutableStateOf(initialFps) }
    var includeWatermark by remember { mutableStateOf(initialWatermark) }

    AlertDialog(
        onDismissRequest = {
            if (exportState !is ExportState.Exporting && exportState !is ExportState.Preparing) {
                onDismiss()
            }
        },
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(strings.exportVideoTitle, style = MaterialTheme.typography.titleLarge)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                when (exportState) {
                    is ExportState.Idle -> {
                        Surface(
                            color = EmeraldMint.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Outlined.CloudOff, contentDescription = null, tint = EmeraldMint, modifier = Modifier.size(18.dp))
                                Text(
                                    text = "Hardware H.264 MP4 encoding runs 100% locally — zero internet or data used.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = EmeraldMint
                                )
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Resolution", style = MaterialTheme.typography.titleSmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                ExportResolution.entries.forEach { res ->
                                    FilterChip(
                                        selected = selectedRes == res,
                                        onClick = { selectedRes = res },
                                        label = { Text(res.label.substringBefore(" ")) }
                                    )
                                }
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Frame Rate", style = MaterialTheme.typography.titleSmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                ExportFps.entries.forEach { fps ->
                                    FilterChip(
                                        selected = selectedFps == fps,
                                        onClick = { selectedFps = fps },
                                        label = { Text(fps.label) }
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Include VeloCut Watermark", style = MaterialTheme.typography.bodyMedium)
                            Switch(
                                checked = includeWatermark,
                                onCheckedChange = { includeWatermark = it }
                            )
                        }
                    }

                    is ExportState.Preparing -> {
                        Text(exportState.message, style = MaterialTheme.typography.bodyMedium)
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth(),
                            color = ElectricCyan
                        )
                    }

                    is ExportState.Exporting -> {
                        Text(strings.exportingOffline, style = MaterialTheme.typography.titleSmall)
                        LinearProgressIndicator(
                            progress = { exportState.progressPercent / 100f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp),
                            color = ElectricCyan
                        )
                        Text(
                            text = exportState.stage,
                            style = MaterialTheme.typography.labelMedium,
                            color = ElectricCyan
                        )
                    }

                    is ExportState.Completed -> {
                        val mb = String.format(Locale.US, "%.2f MB", exportState.fileSizeBytes / (1024f * 1024f))
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CheckCircle,
                                contentDescription = "Export complete",
                                tint = EmeraldMint,
                                modifier = Modifier.size(48.dp)
                            )
                            Text(
                                text = strings.exportSavedGallery,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${exportState.resolutionLabel} • ${exportState.fps}fps • $mb",
                                style = MaterialTheme.typography.labelMedium,
                                color = ElectricCyan
                            )
                            Spacer(Modifier.height(4.dp))
                            Button(
                                onClick = {
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "video/mp4"
                                        putExtra(Intent.EXTRA_STREAM, exportState.shareUri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(Intent.createChooser(shareIntent, strings.shareVideo))
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ElectricCyan,
                                    contentColor = Color(0xFF0A0D12)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("export_share_button")
                            ) {
                                Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(strings.shareVideo, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    is ExportState.Error -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = StudioCoral)
                            Text(
                                text = exportState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = StudioCoral
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            when (exportState) {
                is ExportState.Idle, is ExportState.Error -> {
                    Button(
                        onClick = { onStartExport(selectedRes, selectedFps, includeWatermark) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ElectricCyan,
                            contentColor = Color(0xFF0A0D12)
                        ),
                        modifier = Modifier.testTag("start_offline_export_button")
                    ) {
                        Text(strings.startOfflineExport, fontWeight = FontWeight.Bold)
                    }
                }
                is ExportState.Completed -> {
                    TextButton(onClick = onDismiss) { Text("Done") }
                }
                else -> Unit
            }
        },
        dismissButton = {
            if (exportState is ExportState.Exporting || exportState is ExportState.Preparing) {
                TextButton(onClick = onCancelExport) {
                    Text("Cancel Render", color = StudioCoral)
                }
            } else if (exportState !is ExportState.Completed) {
                TextButton(onClick = onDismiss) { Text("Close") }
            }
        }
    )
}
