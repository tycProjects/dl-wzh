package com.example.ui.screens

import android.net.Uri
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BuildRecordEntity
import com.example.ui.WebBuildMode
import com.example.ui.WebBuilderUiState
import com.example.ui.components.AppIdentityFormCard
import com.example.ui.components.BuildConsoleCard
import com.example.ui.components.BuildSuccessResultCard
import com.example.ui.components.HeroStudioBanner
import com.example.ui.components.WebPreviewBottomSheet
import com.example.ui.components.WebViewRuntimeFlagsCard
import com.example.ui.theme.MonoFontFamily

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WebBuilderScreen(
    state: WebBuilderUiState,
    onUpdateFields: (
        mode: WebBuildMode?,
        targetUrl: String?,
        appName: String?,
        packageName: String?,
        versionName: String?,
        versionCode: String?,
        iconUri: Uri?,
        clearIcon: Boolean,
        accentColorArgb: Int?,
        jsEnabled: Boolean?,
        domEnabled: Boolean?,
        zoomEnabled: Boolean?,
        cleartext: Boolean?,
        showPreview: Boolean?
    ) -> Unit,
    onSuggestPackageFromUrl: (String) -> Unit,
    onBuildClick: () -> Unit,
    onSaveRecord: (BuildRecordEntity) -> Unit,
    onShareRecord: (BuildRecordEntity) -> Unit,
    onInspectRecord: (BuildRecordEntity) -> Unit,
    onInstallRecord: (BuildRecordEntity) -> Unit = {},
    modifier: Modifier = Modifier
) {
    if (state.showWebPreview) {
        WebPreviewBottomSheet(
            url = state.targetUrl,
            jsEnabled = state.javaScriptEnabled,
            onDismiss = {
                onUpdateFields(null, null, null, null, null, null, state.iconUri, false, null, null, null, null, null, false)
            }
        )
    }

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
                badge = "WEB TO APK • WEB TO ZIP",
                title = stringResource(R.string.web_hero_title),
                subtitle = stringResource(R.string.web_hero_desc)
            )

            // Mode & Target URL Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Mode Output", style = MaterialTheme.typography.titleMedium)

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = state.mode == WebBuildMode.WEB_TO_APK,
                            onClick = { onUpdateFields(WebBuildMode.WEB_TO_APK, null, null, null, null, null, state.iconUri, false, null, null, null, null, null, null) },
                            label = { Text(stringResource(R.string.mode_web_to_apk)) },
                            leadingIcon = { Icon(Icons.Default.Android, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            modifier = Modifier.testTag("chip_web_to_apk")
                        )
                        FilterChip(
                            selected = state.mode == WebBuildMode.WEB_TO_GRADLE_ZIP,
                            onClick = { onUpdateFields(WebBuildMode.WEB_TO_GRADLE_ZIP, null, null, null, null, null, state.iconUri, false, null, null, null, null, null, null) },
                            label = { Text(stringResource(R.string.mode_web_to_gradle_zip)) },
                            leadingIcon = { Icon(Icons.Default.FolderZip, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            modifier = Modifier.testTag("chip_web_to_gradle_zip")
                        )
                        FilterChip(
                            selected = state.mode == WebBuildMode.WEB_TO_OFFLINE_ZIP,
                            onClick = { onUpdateFields(WebBuildMode.WEB_TO_OFFLINE_ZIP, null, null, null, null, null, state.iconUri, false, null, null, null, null, null, null) },
                            label = { Text(stringResource(R.string.mode_web_to_offline_zip)) },
                            leadingIcon = { Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            modifier = Modifier.testTag("chip_web_to_offline_zip")
                        )
                    }

                    Text(
                        text = when (state.mode) {
                            WebBuildMode.WEB_TO_APK -> "Menghasilkan file .apk bertanda tangan digital (v1+v2) yang langsung memuat situs web Anda."
                            WebBuildMode.WEB_TO_GRADLE_ZIP -> "Menghasilkan source code proyek Android Studio lengkap (.zip) beserta workflow GitHub Actions."
                            WebBuildMode.WEB_TO_OFFLINE_ZIP -> "Mengunduh HTML & aset halaman web menjadi arsip .zip portabel (bisa di-build ke APK offline)."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    OutlinedTextField(
                        value = state.targetUrl,
                        onValueChange = { onUpdateFields(null, it, null, null, null, null, state.iconUri, false, null, null, null, null, null, null) },
                        label = { Text(stringResource(R.string.label_target_url)) },
                        placeholder = { Text("https://situsanda.com") },
                        leadingIcon = { Icon(Icons.Default.Language, contentDescription = null) },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("target_url_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                onUpdateFields(null, null, null, null, null, null, state.iconUri, false, null, null, null, null, null, true)
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("preview_web_button")
                        ) {
                            Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.btn_preview_web))
                        }

                        TextButton(
                            onClick = { onSuggestPackageFromUrl(state.targetUrl) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("auto_pkg_button")
                        ) {
                            Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Auto Package ID")
                        }
                    }
                }
            }

            if (state.mode != WebBuildMode.WEB_TO_OFFLINE_ZIP) {
                AppIdentityFormCard(
                    appName = state.appName,
                    packageName = state.packageName,
                    versionName = state.versionName,
                    versionCode = state.versionCode,
                    iconUri = state.iconUri,
                    accentColorArgb = state.accentColorArgb,
                    onAppNameChange = { onUpdateFields(null, null, it, null, null, null, state.iconUri, false, null, null, null, null, null, null) },
                    onPackageNameChange = { onUpdateFields(null, null, null, it, null, null, state.iconUri, false, null, null, null, null, null, null) },
                    onVersionNameChange = { onUpdateFields(null, null, null, null, it, null, state.iconUri, false, null, null, null, null, null, null) },
                    onVersionCodeChange = { onUpdateFields(null, null, null, null, null, it, state.iconUri, false, null, null, null, null, null, null) },
                    onIconSelected = { uri ->
                        onUpdateFields(null, null, null, null, null, null, uri, uri == null, null, null, null, null, null, null)
                    },
                    onAccentSelected = { color ->
                        onUpdateFields(null, null, null, null, null, null, null, true, color, null, null, null, null, null)
                    }
                )

                WebViewRuntimeFlagsCard(
                    jsEnabled = state.javaScriptEnabled,
                    domStorageEnabled = state.domStorageEnabled,
                    zoomEnabled = state.zoomEnabled,
                    cleartextEnabled = state.usesCleartextTraffic,
                    onJsChange = { onUpdateFields(null, null, null, null, null, null, state.iconUri, false, null, it, null, null, null, null) },
                    onDomChange = { onUpdateFields(null, null, null, null, null, null, state.iconUri, false, null, null, it, null, null, null) },
                    onZoomChange = { onUpdateFields(null, null, null, null, null, null, state.iconUri, false, null, null, null, it, null, null) },
                    onCleartextChange = { onUpdateFields(null, null, null, null, null, null, state.iconUri, false, null, null, null, null, it, null) }
                )
            }

            Button(
                onClick = onBuildClick,
                enabled = !state.isBuilding,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("build_web_button")
            ) {
                Icon(
                    imageVector = if (state.mode == WebBuildMode.WEB_TO_APK) Icons.Default.Android else Icons.Default.Archive,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = when (state.mode) {
                        WebBuildMode.WEB_TO_APK -> "Build & Sign Web ke APK"
                        WebBuildMode.WEB_TO_GRADLE_ZIP -> "Generate Proyek Android Studio (.zip)"
                        WebBuildMode.WEB_TO_OFFLINE_ZIP -> "Unduh & Kemas Web Offline (.zip)"
                    },
                    fontWeight = FontWeight.Bold
                )
            }

            BuildConsoleCard(
                logs = state.logs,
                isBuilding = state.isBuilding,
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
