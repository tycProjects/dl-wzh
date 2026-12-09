package com.example.ui.components

import android.annotation.SuppressLint
import android.net.Uri
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.ui.theme.LocalForgeGlassTokens
import com.example.ui.theme.MonoFontFamily

enum class InlineStudioTab {
    PREVIEW,
    CODE
}

/**
 * Split-pane IDE Phone Preview card matching AI Studio's live preview panel:
 * - Header bar: [Pratinjau | <> Kode] switch + Refresh / Expand / Build-Install actions
 * - Realistic rounded phone frame with live WebView + right-side floating device controls
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun InlinePhonePreviewStudioCard(
    appName: String,
    packageName: String,
    versionName: String,
    iconUri: Uri?,
    accentColorArgb: Int,
    previewUrl: String?,
    previewRevision: Int,
    jsEnabled: Boolean = true,
    domStorageEnabled: Boolean = true,
    zoomEnabled: Boolean = true,
    isBuiltApkReady: Boolean = false,
    codeTabLabel: String = "Kode",
    actionButtonLabel: String? = null,
    onActionButtonClick: (() -> Unit)? = null,
    onRefreshStage: (() -> Unit)? = null,
    onExpandFullscreen: () -> Unit,
    fillPaneHeight: Boolean = false,
    phoneViewportHeight: Dp = 390.dp,
    modifier: Modifier = Modifier,
    codeOrSpecContent: @Composable ColumnScope.() -> Unit
) {
    val tokens = LocalForgeGlassTokens.current
    var activeTab by remember { mutableStateOf(InlineStudioTab.PREVIEW) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var lastLoadedKey by remember { mutableStateOf("") }
    var manualReloadNonce by remember { mutableIntStateOf(0) }

    val cardShape = RoundedCornerShape(24.dp)

    Surface(
        shape = cardShape,
        color = tokens.glassFill,
        border = BorderStroke(0.75.dp, tokens.borderTop.copy(alpha = 0.45f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .then(if (fillPaneHeight) Modifier.fillMaxSize() else Modifier.fillMaxWidth())
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top Studio Toolbar: [Pratinjau | <>] ... [Refresh] [Expand] [Install/Build]
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                        .border(0.75.dp, tokens.borderTop.copy(alpha = 0.3f), RoundedCornerShape(14.dp))
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    StudioTopTogglePill(
                        selected = activeTab == InlineStudioTab.PREVIEW,
                        icon = Icons.Default.Visibility,
                        label = "Pratinjau",
                        onClick = { activeTab = InlineStudioTab.PREVIEW },
                        testTag = "inline_tab_preview"
                    )
                    StudioTopTogglePill(
                        selected = activeTab == InlineStudioTab.CODE,
                        icon = Icons.Default.Code,
                        label = codeTabLabel,
                        onClick = { activeTab = InlineStudioTab.CODE },
                        testTag = "inline_tab_code"
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    IconButton(
                        onClick = {
                            manualReloadNonce++
                            onRefreshStage?.invoke()
                            webViewRef?.reload()
                        },
                        modifier = Modifier.testTag("inline_preview_refresh")
                    ) {
                        Icon(
                            Icons.Default.Refresh,
                            contentDescription = "Muat ulang pratinjau",
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    IconButton(
                        onClick = onExpandFullscreen,
                        modifier = Modifier.testTag("inline_preview_expand")
                    ) {
                        Icon(
                            Icons.Default.OpenInFull,
                            contentDescription = "Perbesar pratinjau layar penuh",
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    if (actionButtonLabel != null && onActionButtonClick != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                            border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onActionButtonClick() }
                                .minimumInteractiveComponentSize()
                                .testTag("inline_preview_action_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    Icons.Default.Download,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = actionButtonLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            if (activeTab == InlineStudioTab.PREVIEW) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (fillPaneHeight) Modifier.weight(1f) else Modifier.height(phoneViewportHeight)),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Phone Device Bezel
                    Box(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .widthIn(max = 310.dp)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(30.dp))
                            .background(Color(0xFF0A0D12))
                            .border(
                                width = 1.5.dp,
                                color = tokens.borderTop.copy(alpha = 0.55f),
                                shape = RoundedCornerShape(30.dp)
                            )
                            .padding(6.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(24.dp))
                                .background(Color(0xFF0F141C))
                        ) {
                            // Top phone status & camera pill
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color(0xFF131924))
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "9:41",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFB8C4D4),
                                    fontWeight = FontWeight.SemiBold
                                )
                                Box(
                                    modifier = Modifier
                                        .width(42.dp)
                                        .height(10.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF05070A))
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(if (previewUrl != null) Color(0xFF3EF2C8) else Color(0xFF64748B))
                                    )
                                    Text(
                                        text = when {
                                            previewUrl == null -> "IDLE"
                                            isBuiltApkReady -> "APK AKTIF"
                                            else -> "LIVE"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (previewUrl != null) Color(0xFF3EF2C8) else Color(0xFF64748B)
                                    )
                                }
                            }

                            if (previewUrl != null) {
                                val loadKey = "$previewUrl|$previewRevision|$manualReloadNonce"
                                AndroidView(
                                    factory = { ctx ->
                                        WebView(ctx).apply {
                                            settings.javaScriptEnabled = jsEnabled
                                            settings.domStorageEnabled = domStorageEnabled
                                            settings.builtInZoomControls = zoomEnabled
                                            settings.displayZoomControls = false
                                            settings.allowFileAccess = true
                                            settings.allowContentAccess = true
                                            settings.mediaPlaybackRequiresUserGesture = false
                                            webChromeClient = WebChromeClient()
                                            webViewClient = WebViewClient()
                                            lastLoadedKey = loadKey
                                            loadUrl(previewUrl)
                                            webViewRef = this
                                        }
                                    },
                                    update = { wv ->
                                        webViewRef = wv
                                        wv.settings.javaScriptEnabled = jsEnabled
                                        wv.settings.domStorageEnabled = domStorageEnabled
                                        wv.settings.builtInZoomControls = zoomEnabled
                                        if (lastLoadedKey != loadKey) {
                                            lastLoadedKey = loadKey
                                            wv.loadUrl(previewUrl)
                                        }
                                    },
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                // Standby app card inside the phone frame
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(18.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        AppLauncherIconBox(
                                            appName = appName,
                                            iconUri = iconUri,
                                            accentColorArgb = accentColorArgb,
                                            size = 64.dp
                                        )
                                        Text(
                                            text = appName.ifBlank { "ForgeAPK App" },
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "$packageName • v$versionName",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                            color = Color(0xFF94A3B8),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = Color(0xFF1A2230),
                                            border = BorderStroke(0.75.dp, Color(0xFF2D3A4F))
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Icon(
                                                    Icons.Default.PhoneAndroid,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Text(
                                                    text = "Tampilan langsung muncul di sini",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = Color(0xFFCBD5E1),
                                                    textAlign = TextAlign.Center
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.width(8.dp))

                    // Vertical Phone Emulator Controls Strip right beside the phone bezel (matches screenshot)
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = Color(0xFF141922),
                        border = BorderStroke(0.75.dp, tokens.borderTop.copy(alpha = 0.35f))
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 6.dp, horizontal = 2.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            EmulatorRailIcon(
                                icon = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Kembali di pratinjau",
                                enabled = previewUrl != null,
                                onClick = {
                                    if (webViewRef?.canGoBack() == true) {
                                        webViewRef?.goBack()
                                    }
                                }
                            )
                            EmulatorRailIcon(
                                icon = Icons.Default.Home,
                                contentDescription = "Halaman awal pratinjau",
                                enabled = previewUrl != null,
                                onClick = {
                                    if (previewUrl != null) {
                                        webViewRef?.loadUrl(previewUrl)
                                    }
                                }
                            )
                            EmulatorRailIcon(
                                icon = Icons.Default.Refresh,
                                contentDescription = "Muat ulang halaman",
                                enabled = true,
                                onClick = {
                                    manualReloadNonce++
                                    onRefreshStage?.invoke()
                                    webViewRef?.reload()
                                }
                            )
                            EmulatorRailIcon(
                                icon = Icons.Default.Code,
                                contentDescription = "Lihat $codeTabLabel",
                                enabled = true,
                                onClick = { activeTab = InlineStudioTab.CODE }
                            )
                            EmulatorRailIcon(
                                icon = Icons.Default.OpenInFull,
                                contentDescription = "Perbesar layar penuh",
                                enabled = true,
                                onClick = onExpandFullscreen
                            )
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (fillPaneHeight) Modifier.weight(1f) else Modifier),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    content = codeOrSpecContent
                )
            }
        }
    }
}

@Composable
private fun StudioTopTogglePill(
    selected: Boolean,
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(11.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                else Color.Transparent
            )
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(15.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

@Composable
private fun EmulatorRailIcon(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(40.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
            modifier = Modifier.size(18.dp)
        )
    }
}
