package com.example.ui.screens

import android.annotation.SuppressLint
import android.webkit.ConsoleMessage
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.TabletMac
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.export.NovaExportManager
import com.example.model.NovaSection
import com.example.model.PreviewViewport
import com.example.ui.components.NovaGlassCard
import com.example.ui.components.NovaSectionHeader
import com.example.ui.theme.NovaAmber
import com.example.ui.theme.NovaRose
import com.example.viewmodel.StudioUiState

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun LivePreviewScreen(
    ui: StudioUiState,
    onSetViewport: (PreviewViewport) -> Unit,
    onRefresh: () -> Unit,
    onConsoleError: (String) -> Unit,
    onFixPreviewError: (String) -> Unit,
    onNavigate: (NovaSection) -> Unit
) {
    val project = ui.activeProject

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        NovaSectionHeader(
            title = "Sandboxed Live Preview",
            subtitle = "Isolated WebView execution with responsive device frames",
            icon = Icons.Filled.PlayArrow,
            trailing = {
                OutlinedButton(
                    onClick = onRefresh,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("refresh_preview_button")
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Refresh Preview", modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Reload")
                }
            }
        )

        if (project == null || project.files.isEmpty()) {
            NovaGlassCard {
                Text("No Project to Preview", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Generate a project or load one of the 12 templates in App Builder to preview it live.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                Button(onClick = { onNavigate(NovaSection.APP_BUILDER) }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("Open App Builder")
                }
            }
            return
        }

        // Viewport Switcher
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PreviewViewport.entries.forEach { vp ->
                val icon = when (vp) {
                    PreviewViewport.MOBILE -> Icons.Filled.PhoneAndroid
                    PreviewViewport.TABLET -> Icons.Filled.TabletMac
                    PreviewViewport.DESKTOP -> Icons.Filled.DesktopWindows
                }
                FilterChip(
                    selected = ui.previewViewport == vp,
                    onClick = { onSetViewport(vp) },
                    leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text(vp.label.substringBefore(" ")) }
                )
            }
        }

        // Honest Limitations Notice
        if (project.analysis.potentialLimitations.isNotEmpty() || project.analysis.apiRequirements.contains("backend", ignoreCase = true)) {
            NovaGlassCard(accentBorder = NovaAmber.copy(alpha = 0.55f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.WarningAmber, contentDescription = null, tint = NovaAmber, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Sandboxed Preview Notice", style = MaterialTheme.typography.titleSmall, color = NovaAmber)
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = project.analysis.potentialLimitations.firstOrNull()
                        ?: "Runs inside an isolated client sandbox. Server-side APIs or databases require a backend proxy.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        val combinedHtml = remember(project.files, ui.previewReloadCounter) {
            NovaExportManager.bundleStandaloneHtml(project)
        }

        BoxWithConstraints(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            val targetWidth = when (ui.previewViewport) {
                PreviewViewport.MOBILE -> minOf(maxWidth, 390.dp)
                PreviewViewport.TABLET -> minOf(maxWidth, 768.dp)
                PreviewViewport.DESKTOP -> maxWidth
            }
            Surface(
                modifier = Modifier
                    .width(targetWidth)
                    .height(500.dp),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                color = MaterialTheme.colorScheme.background
            ) {
                AndroidView(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(18.dp))
                        .testTag("sandboxed_preview_webview"),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.allowFileAccess = false
                            settings.allowContentAccess = false
                            settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    request: WebResourceRequest?
                                ): Boolean {
                                    // Keep preview isolated from external navigation
                                    return request?.url?.scheme != "https" && request?.url?.scheme != "about"
                                }
                            }
                            webChromeClient = object : WebChromeClient() {
                                override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                                    if (consoleMessage?.messageLevel() == ConsoleMessage.MessageLevel.ERROR) {
                                        onConsoleError("Line ${consoleMessage.lineNumber()}: ${consoleMessage.message()}")
                                    }
                                    return super.onConsoleMessage(consoleMessage)
                                }
                            }
                            loadDataWithBaseURL(
                                "https://preview.nova.local/",
                                combinedHtml,
                                "text/html",
                                "UTF-8",
                                null
                            )
                            tag = combinedHtml.hashCode() to ui.previewReloadCounter
                        }
                    },
                    update = { webView ->
                        val nextTag = combinedHtml.hashCode() to ui.previewReloadCounter
                        if (webView.tag != nextTag) {
                            webView.tag = nextTag
                            webView.loadDataWithBaseURL(
                                "https://preview.nova.local/",
                                combinedHtml,
                                "text/html",
                                "UTF-8",
                                null
                            )
                        }
                    }
                )
            }
        }

        if (ui.previewConsoleLogs.isNotEmpty()) {
            NovaGlassCard(accentBorder = NovaRose.copy(alpha = 0.6f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Preview Console Errors (${ui.previewConsoleLogs.size})", style = MaterialTheme.typography.titleSmall, color = NovaRose)
                    Button(
                        onClick = { onFixPreviewError(ui.previewConsoleLogs.joinToString("\n")) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Filled.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Fix with AI")
                    }
                }
                Spacer(Modifier.height(6.dp))
                ui.previewConsoleLogs.forEach { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.labelSmall,
                        color = NovaRose,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.background, RoundedCornerShape(8.dp))
                            .padding(8.dp)
                    )
                    Spacer(Modifier.height(4.dp))
                }
            }
        }
    }
}
