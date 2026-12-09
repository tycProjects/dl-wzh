package com.example.ui.screens

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Language
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.ui.WebBuildMode
import com.example.ui.WebBuilderUiState
import com.example.ui.components.BuildConsoleCard
import com.example.ui.components.BuildSuccessResultCard
import com.example.ui.components.CollapsibleAdvancedConfigCard
import com.example.ui.components.GlassCard
import com.example.ui.components.InlinePhonePreviewStudioCard
import com.example.ui.components.MinimalScreenHeader
import com.example.ui.components.MinimalSegmentedSwitch
import com.example.ui.components.SegmentedTabOption
import com.example.ui.theme.MonoFontFamily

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
    onPreviewApkClick: () -> Unit,
    onBuildClick: () -> Unit,
    onSaveRecord: (BuildRecordEntity) -> Unit,
    onShareRecord: (BuildRecordEntity) -> Unit,
    onInspectRecord: (BuildRecordEntity) -> Unit,
    onOpenApk: (BuildRecordEntity) -> Unit,
    onPreviewRecord: (BuildRecordEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    var previewRevision by remember { mutableIntStateOf(0) }
    val normalizedPreviewUrl = remember(state.targetUrl) {
        val raw = state.targetUrl.trim()
        when {
            raw.isBlank() -> null
            raw.startsWith("http://", true) || raw.startsWith("https://", true) -> raw
            '.' in raw -> "https://$raw"
            else -> null
        }
    }

    val formPane: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            MinimalScreenHeader(
                title = stringResource(R.string.web_hero_title),
                subtitle = stringResource(R.string.web_hero_desc)
            )

            MinimalSegmentedSwitch(
                options = listOf(
                    SegmentedTabOption(WebBuildMode.WEB_TO_APK, "APK", Icons.Default.Android, "chip_web_to_apk"),
                    SegmentedTabOption(WebBuildMode.WEB_TO_GRADLE_ZIP, "Gradle ZIP", Icons.Default.FolderZip, "chip_web_to_gradle_zip"),
                    SegmentedTabOption(WebBuildMode.WEB_TO_OFFLINE_ZIP, "Offline ZIP", Icons.Default.CloudDownload, "chip_web_to_offline_zip")
                ),
                selected = state.mode,
                onSelect = { mode ->
                    onUpdateFields(mode, null, null, null, null, null, state.iconUri, false, null, null, null, null, null, null)
                }
            )

            GlassCard(elevated = true) {
                OutlinedTextField(
                    value = state.targetUrl,
                    onValueChange = { onUpdateFields(null, it, null, null, null, null, state.iconUri, false, null, null, null, null, null, null) },
                    label = { Text(stringResource(R.string.label_target_url)) },
                    placeholder = { Text("https://situsanda.com") },
                    leadingIcon = { Icon(Icons.Default.Language, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("target_url_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = when (state.mode) {
                            WebBuildMode.WEB_TO_APK -> "APK WebView bertanda tangan v1+v2"
                            WebBuildMode.WEB_TO_GRADLE_ZIP -> "Proyek Android Studio + CI"
                            WebBuildMode.WEB_TO_OFFLINE_ZIP -> "Arsip web offline portabel"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = { onSuggestPackageFromUrl(state.targetUrl) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("auto_pkg_button")
                    ) {
                        Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Auto ID")
                    }
                }
            }

            if (state.mode != WebBuildMode.WEB_TO_OFFLINE_ZIP) {
                CollapsibleAdvancedConfigCard(
                    appName = state.appName,
                    packageName = state.packageName,
                    versionName = state.versionName,
                    versionCode = state.versionCode,
                    iconUri = state.iconUri,
                    accentColorArgb = state.accentColorArgb,
                    jsEnabled = state.javaScriptEnabled,
                    domStorageEnabled = state.domStorageEnabled,
                    zoomEnabled = state.zoomEnabled,
                    cleartextEnabled = state.usesCleartextTraffic,
                    onAppNameChange = { onUpdateFields(null, null, it, null, null, null, state.iconUri, false, null, null, null, null, null, null) },
                    onPackageNameChange = { onUpdateFields(null, null, null, it, null, null, state.iconUri, false, null, null, null, null, null, null) },
                    onVersionNameChange = { onUpdateFields(null, null, null, null, it, null, state.iconUri, false, null, null, null, null, null, null) },
                    onVersionCodeChange = { onUpdateFields(null, null, null, null, null, it, state.iconUri, false, null, null, null, null, null, null) },
                    onIconSelected = { uri ->
                        onUpdateFields(null, null, null, null, null, null, uri, uri == null, null, null, null, null, null, null)
                    },
                    onAccentSelected = { color ->
                        onUpdateFields(null, null, null, null, null, null, null, true, color, null, null, null, null, null)
                    },
                    onJsChange = { onUpdateFields(null, null, null, null, null, null, state.iconUri, false, null, it, null, null, null, null) },
                    onDomChange = { onUpdateFields(null, null, null, null, null, null, state.iconUri, false, null, null, it, null, null, null) },
                    onZoomChange = { onUpdateFields(null, null, null, null, null, null, state.iconUri, false, null, null, null, it, null, null) },
                    onCleartextChange = { onUpdateFields(null, null, null, null, null, null, state.iconUri, false, null, null, null, null, it, null) }
                )
            }

            Button(
                onClick = onBuildClick,
                enabled = !state.isBuilding,
                shape = RoundedCornerShape(18.dp),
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
                        WebBuildMode.WEB_TO_GRADLE_ZIP -> "Generate Proyek Gradle (.zip)"
                        WebBuildMode.WEB_TO_OFFLINE_ZIP -> "Unduh Web Offline (.zip)"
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
                    onOpenApk = onOpenApk,
                    onPreviewApk = onPreviewRecord
                )
            }
        }
    }

    val previewPane: @Composable (Boolean) -> Unit = { fillHeight ->
        val actionLabel = if (state.lastBuiltRecord != null) "Pasang" else "Build"
        InlinePhonePreviewStudioCard(
            appName = state.appName,
            packageName = state.packageName,
            versionName = state.versionName,
            iconUri = state.iconUri,
            accentColorArgb = state.accentColorArgb,
            previewUrl = normalizedPreviewUrl,
            previewRevision = previewRevision,
            jsEnabled = state.javaScriptEnabled,
            domStorageEnabled = state.domStorageEnabled,
            zoomEnabled = state.zoomEnabled,
            isBuiltApkReady = state.lastBuiltRecord != null,
            codeTabLabel = "Rincian",
            actionButtonLabel = actionLabel,
            onActionButtonClick = {
                val built = state.lastBuiltRecord
                if (built != null) onOpenApk(built) else onBuildClick()
            },
            onRefreshStage = { previewRevision++ },
            onExpandFullscreen = onPreviewApkClick,
            fillPaneHeight = fillHeight,
            phoneViewportHeight = 360.dp
        ) {
            val projected = when (state.mode) {
                WebBuildMode.WEB_TO_APK -> listOf(
                    "AndroidManifest.xml",
                    "resources.arsc",
                    "classes.dex",
                    "res/drawable/ic_app.png",
                    "META-INF/MANIFEST.MF"
                )
                WebBuildMode.WEB_TO_GRADLE_ZIP -> listOf(
                    "settings.gradle.kts",
                    "app/build.gradle.kts",
                    "app/src/main/AndroidManifest.xml",
                    "app/src/main/java/.../MainActivity.kt",
                    ".github/workflows/build-apk.yml"
                )
                WebBuildMode.WEB_TO_OFFLINE_ZIP -> listOf(
                    "index.html",
                    "manifest.json",
                    "assets/res_*"
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (fillHeight) Modifier.verticalScroll(rememberScrollState()) else Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState())),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "URL Target: ${normalizedPreviewUrl ?: "-"}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                projected.forEach { entry ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(entry, style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily))
                    }
                }
            }
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isSplitWide = maxWidth >= 700.dp

        if (isSplitWide) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(0.48f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                ) {
                    formPane()
                    Spacer(Modifier.height(96.dp))
                }
                Box(
                    modifier = Modifier
                        .weight(0.52f)
                        .fillMaxHeight()
                        .padding(bottom = 90.dp)
                ) {
                    previewPane(true)
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(
                    modifier = Modifier.widthIn(max = 680.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    formPane()
                    previewPane(false)
                    Spacer(Modifier.height(104.dp))
                }
            }
        }
    }
}
