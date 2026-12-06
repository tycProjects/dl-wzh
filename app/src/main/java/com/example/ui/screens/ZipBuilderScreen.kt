package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BuildRecordEntity
import com.example.engine.RawZipKind
import com.example.ui.ZipBuilderUiState
import com.example.ui.components.AppIdentityFormCard
import com.example.ui.components.BuildConsoleCard
import com.example.ui.components.BuildSuccessResultCard
import com.example.ui.components.HeroStudioBanner
import com.example.ui.components.WebViewRuntimeFlagsCard
import com.example.ui.components.formatBytes

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ZipBuilderScreen(
    state: ZipBuilderUiState,
    onZipUriPicked: (android.net.Uri) -> Unit,
    onCreateSampleZip: () -> Unit,
    onUpdateFields: (
        appName: String?,
        packageName: String?,
        versionName: String?,
        versionCode: String?,
        iconUri: android.net.Uri?,
        clearIcon: Boolean,
        accentColorArgb: Int?,
        jsEnabled: Boolean?,
        domEnabled: Boolean?,
        zoomEnabled: Boolean?
    ) -> Unit,
    onBuildApk: (exportGradleOnly: Boolean) -> Unit,
    onSaveRecord: (BuildRecordEntity) -> Unit,
    onShareRecord: (BuildRecordEntity) -> Unit,
    onInspectRecord: (BuildRecordEntity) -> Unit,
    onInstallRecord: (BuildRecordEntity) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val zipPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onZipUriPicked(uri)
    }

    var showFileList by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier.widthIn(max = 680.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            HeroStudioBanner(
                badge = "ON-DEVICE APK COMPILER & SIGNER",
                title = stringResource(R.string.zip_hero_title),
                subtitle = stringResource(R.string.zip_hero_desc)
            )

            // File Selection Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Sumber File ZIP Mentah", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Mendukung ZIP HTML5/Web (index.html), Raw APK Bundle (classes.dex + AndroidManifest.xml), atau Proyek Gradle Android.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                zipPickerLauncher.launch(
                                    arrayOf(
                                        "application/zip",
                                        "application/x-zip-compressed",
                                        "application/octet-stream",
                                        "*/*"
                                    )
                                )
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("pick_zip_button")
                        ) {
                            Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.btn_pick_zip))
                        }

                        OutlinedButton(
                            onClick = onCreateSampleZip,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("create_sample_zip_button")
                        ) {
                            Icon(Icons.Default.FolderZip, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.btn_create_sample_web_zip))
                        }
                    }

                    state.analyzedZip?.let { analyzed ->
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        analyzed.sourceName,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer
                                    ) {
                                        Text(
                                            analyzed.kind.labelId,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                                Text(
                                    "${analyzed.totalFiles} file • ${formatBytes(analyzed.totalUncompressedBytes)}" +
                                        (analyzed.entryHtmlPath?.let { " • Entry: $it" } ?: ""),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                if (analyzed.kind == RawZipKind.GRADLE_ANDROID_PROJECT) {
                                    Text(
                                        "Proyek Gradle terdeteksi: dapat mengekspor ZIP proyek siap CI/Android Studio atau membungkus aset web menjadi APK cepat.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }

                                TextButton(
                                    onClick = { showFileList = !showFileList },
                                    modifier = Modifier.testTag("toggle_zip_entries")
                                ) {
                                    Icon(
                                        if (showFileList) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (showFileList) "Sembunyikan Struktur File" else "Lihat Struktur File (${analyzed.entriesPreview.size})")
                                }

                                AnimatedVisibility(visible = showFileList) {
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        analyzed.entriesPreview.take(20).forEach { e ->
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(MaterialTheme.colorScheme.surface)
                                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    e.path,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    formatBytes(e.sizeBytes),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (state.analyzedZip != null) {
                if (state.analyzedZip.kind != RawZipKind.RAW_APK_BUNDLE) {
                    AppIdentityFormCard(
                        appName = state.appName,
                        packageName = state.packageName,
                        versionName = state.versionName,
                        versionCode = state.versionCode,
                        iconUri = state.iconUri,
                        accentColorArgb = state.accentColorArgb,
                        onAppNameChange = { onUpdateFields(it, null, null, null, state.iconUri, false, null, null, null, null) },
                        onPackageNameChange = { onUpdateFields(null, it, null, null, state.iconUri, false, null, null, null, null) },
                        onVersionNameChange = { onUpdateFields(null, null, it, null, state.iconUri, false, null, null, null, null) },
                        onVersionCodeChange = { onUpdateFields(null, null, null, it, state.iconUri, false, null, null, null, null) },
                        onIconSelected = { uri ->
                            onUpdateFields(null, null, null, null, uri, uri == null, null, null, null, null)
                        },
                        onAccentSelected = { color ->
                            onUpdateFields(null, null, null, null, null, true, color, null, null, null)
                        }
                    )

                    WebViewRuntimeFlagsCard(
                        jsEnabled = state.javaScriptEnabled,
                        domStorageEnabled = state.domStorageEnabled,
                        zoomEnabled = state.zoomEnabled,
                        onJsChange = { onUpdateFields(null, null, null, null, state.iconUri, false, null, it, null, null) },
                        onDomChange = { onUpdateFields(null, null, null, null, state.iconUri, false, null, null, it, null) },
                        onZoomChange = { onUpdateFields(null, null, null, null, state.iconUri, false, null, null, null, it) }
                    )
                }

                // Primary Build Action(s)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { onBuildApk(false) },
                        enabled = !state.isBuilding && !state.isAnalyzing,
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("build_zip_apk_button")
                    ) {
                        Icon(Icons.Default.Build, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.btn_build_apk), fontWeight = FontWeight.Bold)
                    }

                    if (state.analyzedZip.kind == RawZipKind.GRADLE_ANDROID_PROJECT) {
                        FilledTonalButton(
                            onClick = { onBuildApk(true) },
                            enabled = !state.isBuilding && !state.isAnalyzing,
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .testTag("export_gradle_zip_button")
                        ) {
                            Icon(Icons.Default.RocketLaunch, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.btn_export_gradle_zip), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }

            BuildConsoleCard(
                logs = state.logs,
                isBuilding = state.isBuilding || state.isAnalyzing,
                errorMessage = state.errorMessage
            )

            state.lastBuiltRecord?.let { rec ->
                BuildSuccessResultCard(
                    record = rec,
                    onSaveAs = onSaveRecord,
                    onShare = onShareRecord,
                    onInspect = onInspectRecord,
                    onInstall = onInstallRecord
                )
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}
