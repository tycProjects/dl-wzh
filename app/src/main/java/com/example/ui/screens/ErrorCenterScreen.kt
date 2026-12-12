package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.export.NovaExportManager
import com.example.model.ErrorCategory
import com.example.model.NovaErrorItem
import com.example.ui.components.NovaGlassCard
import com.example.ui.components.NovaSectionHeader
import com.example.ui.components.NovaStatusPill
import com.example.ui.components.copyToClipboard
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.NovaEmerald
import com.example.ui.theme.NovaRose
import com.example.viewmodel.StudioUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ErrorCenterScreen(
    ui: StudioUiState,
    errors: List<NovaErrorItem>,
    onClearErrors: () -> Unit,
    onRetryFailed: () -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var selectedCategory by remember { mutableStateOf<ErrorCategory?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/markdown")
    ) { uri ->
        if (uri != null) {
            val report = NovaExportManager.buildErrorReportText(errors)
            NovaExportManager.writeBytesToUri(context, uri, report.toByteArray(Charsets.UTF_8))
                .onSuccess { onMessage("Error report exported.") }
                .onFailure { onMessage("Export failed: ${it.message}") }
        }
    }

    val filtered = if (selectedCategory == null) errors else errors.filter { it.category == selectedCategory }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        NovaSectionHeader(
            title = "Error Management Center",
            subtitle = "Transparent error diagnostics with one-tap error & report copying",
            icon = Icons.Filled.ErrorOutline
        )

        NovaGlassCard {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        val all = NovaExportManager.buildErrorReportText(errors)
                        copyToClipboard(context, "All Error Reports", all, onMessage)
                    },
                    enabled = errors.isNotEmpty(),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("copy_all_errors_button")
                ) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Copy All Errors")
                }
                OutlinedButton(
                    onClick = onRetryFailed,
                    enabled = ui.hasRetryableFailure,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("retry_failed_op_button")
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Retry Failed Op")
                }
                OutlinedButton(
                    onClick = { exportLauncher.launch("nova-error-report.md") },
                    enabled = errors.isNotEmpty(),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Export Report")
                }
                OutlinedButton(
                    onClick = onClearErrors,
                    enabled = errors.isNotEmpty(),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Filled.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Clear History")
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = selectedCategory == null,
                    onClick = { selectedCategory = null },
                    label = { Text("All (${errors.size})") }
                )
                ErrorCategory.entries.forEach { cat ->
                    val count = errors.count { it.category == cat }
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text("${cat.label} ($count)") }
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            NovaGlassCard(accentBorder = NovaEmerald.copy(alpha = 0.5f)) {
                Text(
                    text = "No Captured Errors",
                    style = MaterialTheme.typography.titleMedium,
                    color = NovaEmerald
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Any API, model, network, JSON, validation, or export failure is captured here with full copyable technical diagnostics.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            filtered.forEach { err ->
                NovaGlassCard(accentBorder = NovaRose.copy(alpha = 0.55f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        NovaStatusPill(text = err.category.label, color = NovaRose)
                        Text(
                            text = err.timestampLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = err.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Stage: ${err.stage} • HTTP: ${if (err.httpStatus > 0) err.httpStatus else "N/A"} • Model: ${err.modelName.ifBlank { "N/A" }}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = err.explanation,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (err.technicalDetails.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = err.technicalDetails.take(400),
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (err.suggestedResolution.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Suggested Resolution: ${err.suggestedResolution}",
                            style = MaterialTheme.typography.bodySmall,
                            color = NovaEmerald
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { copyToClipboard(context, "Error Summary", err.formatSimple(), onMessage) },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("copy_error_button")
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Copy Error")
                        }
                        OutlinedButton(
                            onClick = { copyToClipboard(context, "Technical Details", err.technicalDetails.ifBlank { err.explanation }, onMessage) },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("copy_tech_details_button")
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Copy Technical Details")
                        }
                        Button(
                            onClick = { copyToClipboard(context, "Full Error Report", err.formatFullReport(), onMessage) },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("copy_full_error_report_button")
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Copy Full Error Report")
                        }
                    }
                }
            }
        }
    }
}
