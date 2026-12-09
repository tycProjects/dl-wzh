package com.example.ui.components

import android.annotation.SuppressLint
import android.net.Uri
import android.os.Build
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.BuildConfig
import com.example.R
import com.example.ai.DiagnosticSeverity
import com.example.ai.fetchOrReadDebugAppCheckToken
import com.example.ai.saveCustomDebugAppCheckToken
import com.example.data.BuildRecordEntity
import com.example.data.ForgeThemeStyle
import com.example.engine.DeviceProfile
import com.example.engine.OptimizationTier
import com.example.ui.ArtifactInspection
import com.example.ui.CodeAuditUiState
import com.example.ui.PreBuildPreviewData
import com.example.ui.theme.LocalForgeGlassTokens
import com.example.ui.theme.MonoFontFamily

val AccentPaletteOptions = listOf(
    0xFF00B884.toInt(),
    0xFF2563EB.toInt(),
    0xFFD97706.toInt(),
    0xFFDC2626.toInt(),
    0xFF7C3AED.toInt(),
    0xFF0891B2.toInt()
)

data class SegmentedTabOption<T>(
    val value: T,
    val label: String,
    val icon: ImageVector? = null,
    val testTag: String = ""
)

/**
 * Ambient liquid backdrop with subtle diffused gradient orbs.
 */
@Composable
fun LiquidBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val tokens = LocalForgeGlassTokens.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(tokens.backdropGradient))
    ) {
        if (tokens.isGlass) {
            val orbModifier = if (tokens.useHardwareBlur && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Modifier.fillMaxSize().blur(64.dp)
            } else {
                Modifier.fillMaxSize()
            }
            Canvas(modifier = orbModifier) {
                val w = size.width
                val h = size.height
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(tokens.orbPrimary, Color.Transparent),
                        center = Offset(w * 0.14f, h * 0.08f),
                        radius = w * 0.62f
                    ),
                    radius = w * 0.62f,
                    center = Offset(w * 0.14f, h * 0.08f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(tokens.orbSecondary, Color.Transparent),
                        center = Offset(w * 0.88f, h * 0.34f),
                        radius = w * 0.56f
                    ),
                    radius = w * 0.56f,
                    center = Offset(w * 0.88f, h * 0.34f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(tokens.orbAccent, Color.Transparent),
                        center = Offset(w * 0.32f, h * 0.86f),
                        radius = w * 0.60f
                    ),
                    radius = w * 0.60f,
                    center = Offset(w * 0.32f, h * 0.86f)
                )
            }
        }
        content()
    }
}

/**
 * Minimalist translucent glass card with crisp 0.75.dp hairline specular rim.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    elevated: Boolean = false,
    shape: Shape = RoundedCornerShape(24.dp),
    contentPadding: Dp = 18.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val tokens = LocalForgeGlassTokens.current
    val fillColor = if (elevated) tokens.glassFillElevated else tokens.glassFill
    val borderBrush = Brush.linearGradient(
        colors = listOf(tokens.borderTop.copy(alpha = 0.48f), tokens.borderBottom.copy(alpha = 0.28f))
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(fillColor)
            .then(
                if (tokens.isGlass) {
                    Modifier.background(
                        Brush.verticalGradient(
                            colors = listOf(tokens.specularHighlight.copy(alpha = 0.14f), Color.Transparent)
                        )
                    )
                } else {
                    Modifier
                }
            )
            .border(width = 0.75.dp, brush = borderBrush, shape = shape)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(contentPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content
        )
    }
}

/**
 * Clean minimalist editorial page header without heavy boxes or visual clutter.
 */
@Composable
fun MinimalScreenHeader(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 2.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Sleek segmented capsule tabs for minimalist mode switching.
 */
@Composable
fun <T> MinimalSegmentedSwitch(
    options: List<SegmentedTabOption<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalForgeGlassTokens.current
    val capsuleShape = RoundedCornerShape(18.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(capsuleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (tokens.isGlass) 0.45f else 0.7f))
            .border(0.75.dp, tokens.borderTop.copy(alpha = 0.25f), capsuleShape)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        options.forEach { opt ->
            val isSelected = opt.value == selected
            val itemShape = RoundedCornerShape(14.dp)
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(itemShape)
                    .background(
                        if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = if (tokens.isGlass) 0.24f else 0.18f)
                        else Color.Transparent
                    )
                    .then(
                        if (isSelected) Modifier.border(0.75.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f), itemShape)
                        else Modifier
                    )
                    .clickable { onSelect(opt.value) }
                    .minimumInteractiveComponentSize()
                    .padding(horizontal = 8.dp, vertical = 8.dp)
                    .then(if (opt.testTag.isNotEmpty()) Modifier.testTag(opt.testTag) else Modifier),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (opt.icon != null) {
                    Icon(
                        imageVector = opt.icon,
                        contentDescription = null,
                        tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                }
                Text(
                    text = opt.label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Compact live Pre-Build APK Identity & Quick Preview Strip.
 */
@Composable
fun PreBuildApkPreviewStrip(
    appName: String,
    packageName: String,
    versionName: String,
    iconUri: Uri?,
    accentColorArgb: Int,
    onPreviewClick: () -> Unit,
    previewButtonTag: String,
    modifier: Modifier = Modifier
) {
    GlassCard(modifier = modifier, contentPadding = 14.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AppLauncherIconBox(
                appName = appName,
                iconUri = iconUri,
                accentColorArgb = accentColorArgb,
                size = 48.dp
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = appName.ifBlank { "My App" },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$packageName • v$versionName",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            FilledTonalButton(
                onClick = onPreviewClick,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag(previewButtonTag)
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.btn_preview_apk), maxLines = 1)
            }
        }
    }
}

@Composable
fun AppLauncherIconBox(
    appName: String,
    iconUri: Uri?,
    accentColorArgb: Int,
    size: Dp = 54.dp
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.28f))
            .background(Color(accentColorArgb))
            .border(1.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(size * 0.28f)),
        contentAlignment = Alignment.Center
    ) {
        if (iconUri != null) {
            AsyncImage(
                model = iconUri,
                contentDescription = stringResource(R.string.cd_app_icon_preview),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            val initials = appName.trim().split(Regex("\\s+"))
                .filter { it.isNotEmpty() }.take(2)
                .map { it.first().uppercaseChar() }.joinToString("").ifEmpty { "FA" }
            Text(
                text = initials,
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

/**
 * Fullscreen Interactive APK Simulator & Manifest Inspector Dialog.
 * Lets users run synthesized/built APKs edge-to-edge fullscreen on their device
 * and inspect projected APK structure.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun ApkPreBuildPreviewSheet(
    preview: PreBuildPreviewData,
    onDismiss: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var reloadNonce by remember { mutableIntStateOf(0) }
    var isImmersive by remember { mutableStateOf(false) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        BackHandler {
            if (selectedTab == 0 && webViewRef?.canGoBack() == true) {
                webViewRef?.goBack()
            } else if (isImmersive) {
                isImmersive = false
            } else {
                onDismiss()
            }
        }

        val isBuiltApk = preview.modeLabel.contains("APK Jadi", ignoreCase = true)

        Surface(
            modifier = Modifier.fillMaxSize(),
            color = Color(0xFF0A0E17),
            contentColor = Color.White
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (isImmersive && selectedTab == 0 && preview.previewUrl != null) {
                            Modifier
                        } else {
                            Modifier.systemBarsPadding()
                        }
                    )
            ) {
                AnimatedVisibility(visible = !isImmersive || selectedTab != 0 || preview.previewUrl == null) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF101622))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                AppLauncherIconBox(
                                    appName = preview.appName,
                                    iconUri = preview.iconUri,
                                    accentColorArgb = preview.accentColorArgb,
                                    size = 38.dp
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = preview.appName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(if (isBuiltApk) Color(0xFF3EF2C8) else Color(0xFF38BDF8))
                                        )
                                        Text(
                                            text = if (isBuiltApk) {
                                                "APK JADI & BERJALAN • v${preview.versionName}"
                                            } else {
                                                "SIMULASI APK • v${preview.versionName}"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (isBuiltApk) Color(0xFF3EF2C8) else Color(0xFF94A3B8),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                if (preview.previewUrl != null && selectedTab == 0) {
                                    IconButton(
                                        onClick = { reloadNonce++ },
                                        modifier = Modifier.testTag("preview_reload_button")
                                    ) {
                                        Icon(
                                            Icons.Default.Refresh,
                                            contentDescription = "Muat Ulang Preview",
                                            tint = Color.White
                                        )
                                    }
                                    IconButton(
                                        onClick = { isImmersive = true },
                                        modifier = Modifier.testTag("preview_fullscreen_toggle")
                                    ) {
                                        Icon(
                                            Icons.Default.Fullscreen,
                                            contentDescription = "Mode Layar Penuh Imersif",
                                            tint = Color(0xFF3EF2C8)
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = onDismiss,
                                    modifier = Modifier.testTag("preview_close_button")
                                ) {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = stringResource(R.string.cd_close),
                                        tint = Color.White
                                    )
                                }
                            }
                        }

                        MinimalSegmentedSwitch(
                            options = listOf(
                                SegmentedTabOption(0, "Layar APK", Icons.Default.PhoneAndroid, "preview_tab_screen"),
                                SegmentedTabOption(1, "Rincian APK", Icons.Default.Android, "preview_tab_spec")
                            ),
                            selected = selectedTab,
                            onSelect = {
                                selectedTab = it
                                if (it != 0) isImmersive = false
                            }
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    if (selectedTab == 0) {
                        if (preview.previewUrl != null) {
                            var lastLoadedPreviewUrl by remember { mutableStateOf("") }
                            var lastHandledReloadNonce by remember { mutableIntStateOf(0) }
                            AndroidView(
                                factory = { ctx ->
                                    WebView(ctx).apply {
                                        settings.javaScriptEnabled = preview.jsEnabled
                                        settings.domStorageEnabled = preview.domStorageEnabled
                                        settings.builtInZoomControls = preview.zoomEnabled
                                        settings.setSupportZoom(preview.zoomEnabled)
                                        settings.displayZoomControls = false
                                        settings.useWideViewPort = true
                                        settings.loadWithOverviewMode = true
                                        settings.allowFileAccess = true
                                        settings.allowContentAccess = true
                                        settings.mediaPlaybackRequiresUserGesture = false
                                        webChromeClient = WebChromeClient()
                                        webViewClient = WebViewClient()
                                        lastLoadedPreviewUrl = preview.previewUrl
                                        lastHandledReloadNonce = reloadNonce
                                        loadUrl(preview.previewUrl)
                                        webViewRef = this
                                    }
                                },
                                update = { wv ->
                                    webViewRef = wv
                                    wv.settings.javaScriptEnabled = preview.jsEnabled
                                    wv.settings.domStorageEnabled = preview.domStorageEnabled
                                    wv.settings.builtInZoomControls = preview.zoomEnabled
                                    wv.settings.setSupportZoom(preview.zoomEnabled)
                                    if (lastLoadedPreviewUrl != preview.previewUrl) {
                                        lastLoadedPreviewUrl = preview.previewUrl
                                        lastHandledReloadNonce = reloadNonce
                                        wv.loadUrl(preview.previewUrl)
                                    } else if (reloadNonce != lastHandledReloadNonce) {
                                        lastHandledReloadNonce = reloadNonce
                                        wv.reload()
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("fullscreen_preview_webview")
                            )

                            if (isImmersive) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = Color(0xCC0D131F),
                                    border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.24f)),
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .statusBarsPadding()
                                        .padding(10.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        IconButton(
                                            onClick = { isImmersive = false },
                                            modifier = Modifier.testTag("preview_exit_immersive_button")
                                        ) {
                                            Icon(
                                                Icons.Default.FullscreenExit,
                                                contentDescription = "Keluar Layar Penuh",
                                                tint = Color(0xFF3EF2C8)
                                            )
                                        }
                                        IconButton(
                                            onClick = onDismiss,
                                            modifier = Modifier.testTag("preview_immersive_close_button")
                                        ) {
                                            Icon(
                                                Icons.Default.Close,
                                                contentDescription = stringResource(R.string.cd_close),
                                                tint = Color.White
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            // Fullscreen centered card for Raw APK Bundle without HTML screen
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(24.dp),
                                    color = Color(0xFF141C2B),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(28.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        AppLauncherIconBox(
                                            appName = preview.appName,
                                            iconUri = preview.iconUri,
                                            accentColorArgb = preview.accentColorArgb,
                                            size = 84.dp
                                        )
                                        Text(
                                            preview.appName,
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                        Text(
                                            preview.packageName,
                                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                                            color = Color(0xFF3EF2C8)
                                        )
                                        if (preview.note != null) {
                                            Text(
                                                preview.note,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = Color(0xFFCBD5E1),
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        // Projected APK Spec & Entries View filling available fullscreen height
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = Color(0xFF141C2B),
                                border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.16f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    SpecRow("Package ID", preview.packageName)
                                    SpecRow("Versi", "${preview.versionName} (Build ${preview.versionCode})")
                                    SpecRow("JavaScript / DOM", "${if (preview.jsEnabled) "Aktif" else "Mati"} • ${if (preview.domStorageEnabled) "DOM On" else "DOM Off"}")
                                    if (preview.totalProjectedBytes > 0L) {
                                        SpecRow("Ukuran Aset", formatBytes(preview.totalProjectedBytes))
                                    }
                                }
                            }

                            Text(
                                "Struktur Entri yang Akan Dikemas (${preview.projectedEntries.size})",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color(0xFFCBD5E1)
                            )

                            preview.projectedEntries.forEach { entryPath ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color(0xFF151E2E))
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = entryPath,
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                        color = Color.White,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (entryPath.endsWith(".dex") || entryPath.endsWith(".arsc") || entryPath == "AndroidManifest.xml") "BINER" else "ASET",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFF3EF2C8)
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

@Composable
private fun SpecRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            value,
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Clean collapsible section for App Identity, Icon Picker, and WebView Runtime Flags.
 */
@Composable
fun CollapsibleAdvancedConfigCard(
    appName: String,
    packageName: String,
    versionName: String,
    versionCode: String,
    iconUri: Uri?,
    accentColorArgb: Int,
    jsEnabled: Boolean,
    domStorageEnabled: Boolean,
    zoomEnabled: Boolean,
    cleartextEnabled: Boolean? = null,
    onAppNameChange: (String) -> Unit,
    onPackageNameChange: (String) -> Unit,
    onVersionNameChange: (String) -> Unit,
    onVersionCodeChange: (String) -> Unit,
    onIconSelected: (Uri?) -> Unit,
    onAccentSelected: (Int) -> Unit,
    onJsChange: (Boolean) -> Unit,
    onDomChange: (Boolean) -> Unit,
    onZoomChange: (Boolean) -> Unit,
    onCleartextChange: ((Boolean) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }

    GlassCard(modifier = modifier, contentPadding = 14.dp) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .clickable { expanded = !expanded }
                .padding(vertical = 4.dp)
                .testTag("toggle_advanced_config"),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                    modifier = Modifier.size(34.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Default.Tune,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Opsi Lanjutan",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Ikon, Package, Versi & WebView",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Icon(
                imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                contentDescription = if (expanded) "Tutup opsi lanjutan" else "Buka opsi lanjutan",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        AnimatedVisibility(visible = expanded) {
            Column(
                modifier = Modifier.padding(top = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                AppIdentityFormContent(
                    appName = appName,
                    packageName = packageName,
                    versionName = versionName,
                    versionCode = versionCode,
                    iconUri = iconUri,
                    accentColorArgb = accentColorArgb,
                    onAppNameChange = onAppNameChange,
                    onPackageNameChange = onPackageNameChange,
                    onVersionNameChange = onVersionNameChange,
                    onVersionCodeChange = onVersionCodeChange,
                    onIconSelected = onIconSelected,
                    onAccentSelected = onAccentSelected
                )

                WebViewRuntimeFlagsContent(
                    jsEnabled = jsEnabled,
                    domStorageEnabled = domStorageEnabled,
                    zoomEnabled = zoomEnabled,
                    cleartextEnabled = cleartextEnabled,
                    onJsChange = onJsChange,
                    onDomChange = onDomChange,
                    onZoomChange = onZoomChange,
                    onCleartextChange = onCleartextChange
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppIdentityFormContent(
    appName: String,
    packageName: String,
    versionName: String,
    versionCode: String,
    iconUri: Uri?,
    accentColorArgb: Int,
    onAppNameChange: (String) -> Unit,
    onPackageNameChange: (String) -> Unit,
    onVersionNameChange: (String) -> Unit,
    onVersionCodeChange: (String) -> Unit,
    onIconSelected: (Uri?) -> Unit,
    onAccentSelected: (Int) -> Unit
) {
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onIconSelected(uri)
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            AppLauncherIconBox(
                appName = appName,
                iconUri = iconUri,
                accentColorArgb = accentColorArgb,
                size = 54.dp
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilledTonalButton(
                        onClick = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("pick_icon_button")
                    ) {
                        Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.btn_pick_icon))
                    }
                    if (iconUri != null) {
                        TextButton(
                            onClick = { onIconSelected(null) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("reset_icon_button")
                        ) {
                            Text(stringResource(R.string.btn_reset_icon))
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AccentPaletteOptions.forEach { argb ->
                        val selected = argb == accentColorArgb && iconUri == null
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(Color(argb))
                                .border(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.onSurface else Color.White.copy(alpha = 0.25f),
                                    shape = CircleShape
                                )
                                .clickable { onAccentSelected(argb) }
                        )
                    }
                }
            }
        }

        OutlinedTextField(
            value = appName,
            onValueChange = onAppNameChange,
            label = { Text(stringResource(R.string.label_app_name)) },
            singleLine = true,
            shape = MaterialTheme.shapes.small,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("app_name_input")
        )

        OutlinedTextField(
            value = packageName,
            onValueChange = onPackageNameChange,
            label = { Text(stringResource(R.string.label_package_name)) },
            placeholder = { Text("com.contoh.aplikasi") },
            singleLine = true,
            shape = MaterialTheme.shapes.small,
            textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("package_name_input")
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = versionName,
                onValueChange = onVersionNameChange,
                label = { Text(stringResource(R.string.label_version_name)) },
                singleLine = true,
                shape = MaterialTheme.shapes.small,
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily),
                modifier = Modifier
                    .weight(1f)
                    .testTag("version_name_input")
            )
            OutlinedTextField(
                value = versionCode,
                onValueChange = { v -> onVersionCodeChange(v.filter { it.isDigit() }) },
                label = { Text(stringResource(R.string.label_version_code)) },
                singleLine = true,
                shape = MaterialTheme.shapes.small,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily),
                modifier = Modifier
                    .weight(0.75f)
                    .testTag("version_code_input")
            )
        }
    }
}

@Composable
private fun WebViewRuntimeFlagsContent(
    jsEnabled: Boolean,
    domStorageEnabled: Boolean,
    zoomEnabled: Boolean,
    cleartextEnabled: Boolean? = null,
    onJsChange: (Boolean) -> Unit,
    onDomChange: (Boolean) -> Unit,
    onZoomChange: (Boolean) -> Unit,
    onCleartextChange: ((Boolean) -> Unit)? = null
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Default.Code, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            Text("Runtime WebView", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        }

        FlagSwitchRow(
            title = "Aktifkan JavaScript",
            subtitle = "Untuk web aplikasi interaktif modern",
            checked = jsEnabled,
            onCheckedChange = onJsChange,
            testTag = "switch_js"
        )
        FlagSwitchRow(
            title = "DOM LocalStorage",
            subtitle = "Simpan sesi login & state web lokal",
            checked = domStorageEnabled,
            onCheckedChange = onDomChange,
            testTag = "switch_dom"
        )
        FlagSwitchRow(
            title = "Kontrol Zoom Pinch",
            subtitle = "Perbesar halaman dengan dua jari",
            checked = zoomEnabled,
            onCheckedChange = onZoomChange,
            testTag = "switch_zoom"
        )
        if (cleartextEnabled != null && onCleartextChange != null) {
            FlagSwitchRow(
                title = "Izinkan HTTP Cleartext",
                subtitle = "Aktifkan untuk domain lokal / non-HTTPS",
                checked = cleartextEnabled,
                onCheckedChange = onCleartextChange,
                testTag = "switch_cleartext"
            )
        }
    }
}

@Composable
private fun FlagSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
fun BuildConsoleCard(
    logs: List<String>,
    isBuilding: Boolean,
    errorMessage: String?,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(visible = logs.isNotEmpty() || isBuilding || errorMessage != null) {
        GlassCard(modifier = modifier, contentPadding = 14.dp) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    Icons.Default.Terminal,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    stringResource(R.string.label_build_console),
                    style = MaterialTheme.typography.labelLarge
                )
            }
            if (isBuilding) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
            if (errorMessage != null) {
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                    color = MaterialTheme.colorScheme.error
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                logs.takeLast(8).forEach { line ->
                    Text(
                        text = "> $line",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                        color = if (line.startsWith("SUKSES")) MaterialTheme.colorScheme.primary
                        else if (line.startsWith("ERROR") || line.startsWith("OOM Guard")) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BuildSuccessResultCard(
    record: BuildRecordEntity,
    onSaveAs: (BuildRecordEntity) -> Unit,
    onShare: (BuildRecordEntity) -> Unit,
    onInspect: (BuildRecordEntity) -> Unit,
    onOpenApk: ((BuildRecordEntity) -> Unit)? = null,
    onPreviewApk: ((BuildRecordEntity) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val tokens = LocalForgeGlassTokens.current
    val shape = RoundedCornerShape(24.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (tokens.isGlass) 0.42f else 0.35f))
            .border(0.75.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f), shape)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(record.fileName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        "${formatBytes(record.sizeBytes)} • ${record.entryCount} entri • ${record.buildType}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Text(
                text = "SHA-256: ${record.sha256Hex.take(35)}...",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (onOpenApk != null && record.fileName.endsWith(".apk", true)) {
                    Button(
                        onClick = { onOpenApk(record) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("result_open_apk_button")
                    ) {
                        Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.btn_open_apk))
                    }
                }
                if (onPreviewApk != null && (record.fileName.endsWith(".apk", true) || record.fileName.endsWith(".zip", true))) {
                    FilledTonalButton(
                        onClick = { onPreviewApk(record) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("result_preview_apk_button")
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Jalankan Preview")
                    }
                }
                FilledTonalButton(
                    onClick = { onSaveAs(record) },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("result_save_button")
                ) {
                    Icon(Icons.Default.SaveAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.btn_save_as))
                }
                FilledTonalButton(
                    onClick = { onShare(record) },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("result_share_button")
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.btn_share))
                }
                OutlinedButton(
                    onClick = { onInspect(record) },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("result_inspect_button")
                ) {
                    Icon(Icons.Default.FolderZip, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.btn_inspect))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThemeAndDeviceSheet(
    currentStyle: ForgeThemeStyle,
    deviceProfile: DeviceProfile,
    onSelectStyle: (ForgeThemeStyle) -> Unit,
    onOptimizeMemory: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(stringResource(R.string.title_theme_studio), style = MaterialTheme.typography.titleLarge)
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = stringResource(R.string.cd_close))
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Pilih Tema Tampilan", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                ForgeThemeStyle.entries.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        pair.forEach { style ->
                            val selected = style == currentStyle
                            val (previewBg, previewAccent) = when (style) {
                                ForgeThemeStyle.LIQUID_GLASS -> Color(0xFF0B182E) to Color(0xFF3EF2C8)
                                ForgeThemeStyle.AURORA_LIGHT -> Color(0xFFEEF4FC) to Color(0xFF007B63)
                                ForgeThemeStyle.CYBER_AMETHYST -> Color(0xFF140D2B) to Color(0xFF28E7FF)
                                ForgeThemeStyle.OBSIDIAN_PRO -> Color(0xFF141A22) to Color(0xFF00E5A3)
                            }
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                border = BorderStroke(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(MaterialTheme.shapes.medium)
                                    .clickable { onSelectStyle(style) }
                                    .testTag("theme_option_${style.name.lowercase()}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(28.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    Brush.linearGradient(listOf(previewBg, previewAccent))
                                                )
                                                .border(1.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                                        )
                                        if (selected) {
                                            Icon(
                                                Icons.Default.Check,
                                                contentDescription = "Aktif",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                    Text(style.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(
                                        style.subtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Memory, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column {
                                Text("Diagnostik & Anti-Lag Ponsel", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    "${deviceProfile.deviceName} • Android ${deviceProfile.androidVersion}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = deviceProfile.tier.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    val usedRatio = ((deviceProfile.totalRamMb - deviceProfile.availRamMb).toFloat() / deviceProfile.totalRamMb.toFloat())
                        .coerceIn(0.05f, 0.98f)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("RAM Tersedia: ${deviceProfile.availRamMb} MB / ${deviceProfile.totalRamMb} MB", style = MaterialTheme.typography.labelSmall)
                            Text("Storage Bebas: ${deviceProfile.freeStorageMb} MB", style = MaterialTheme.typography.labelSmall)
                        }
                        LinearProgressIndicator(
                            progress = { usedRatio },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(999.dp))
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        MetricBadge(Icons.Default.Bolt, "${deviceProfile.cpuCores} Core • ${deviceProfile.primaryAbi}")
                        MetricBadge(Icons.Default.Shield, "Upload Tanpa Batas • Buf ${deviceProfile.ioBufferBytes / 1024} KB")
                    }

                    Text(
                        text = when (deviceProfile.tier) {
                            OptimizationTier.TURBO -> "Blur kaca penuh aktif, buffer streaming disk ${deviceProfile.ioBufferBytes / 1024} KB & upload 50–200 MB+ tanpa batas."
                            OptimizationTier.BALANCED -> "Blur seimbang, buffer streaming disk ${deviceProfile.ioBufferBytes / 1024} KB & proteksi OOM aktif otomatis."
                            OptimizationTier.MEMORY_SAVER -> "Mode Hemat RAM aktif: blur dinonaktifkan & buffer streaming disk ${deviceProfile.ioBufferBytes / 1024} KB anti-force close."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    FilledTonalButton(
                        onClick = onOptimizeMemory,
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("optimize_memory_button")
                    ) {
                        Icon(Icons.Default.Memory, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.btn_optimize_memory))
                    }
                }
            }

            if (BuildConfig.DEBUG) {
                val context = LocalContext.current
                val clipboard = LocalClipboardManager.current
                var debugToken by remember { mutableStateOf<String?>(null) }
                var customTokenInput by remember { mutableStateOf("") }
                var tokenStatusMsg by remember { mutableStateOf<String?>(null) }

                LaunchedEffect(Unit) {
                    fetchOrReadDebugAppCheckToken(context) { token ->
                        debugToken = token
                    }
                }

                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Key, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("Token Debug App Check (HP Fisik)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        }
                        Text(
                            "Jika AI muncul 'App Check token is invalid' di HP, salin token di bawah lalu tambahkan ke Firebase Console → Security → App Check → Manage debug tokens → Add debug token.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = debugToken ?: "Belum tersedia — jalankan AI sekali atau muat ulang",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedButton(
                                onClick = {
                                    val value = debugToken
                                    if (!value.isNullOrBlank()) {
                                        clipboard.setText(AnnotatedString(value))
                                        tokenStatusMsg = "Token disalin ke clipboard."
                                    } else {
                                        fetchOrReadDebugAppCheckToken(context) { t ->
                                            debugToken = t
                                            if (!t.isNullOrBlank()) {
                                                clipboard.setText(AnnotatedString(t))
                                                tokenStatusMsg = "Token dimuat & disalin."
                                            }
                                        }
                                    }
                                },
                                modifier = Modifier.testTag("copy_appcheck_debug_token")
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Salin")
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = customTokenInput,
                                onValueChange = { customTokenInput = it },
                                label = { Text("Atau tempel token dari Firebase") },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                modifier = Modifier.weight(1f)
                            )
                            FilledTonalButton(
                                onClick = {
                                    if (saveCustomDebugAppCheckToken(context, customTokenInput)) {
                                        debugToken = customTokenInput.trim()
                                        customTokenInput = ""
                                        tokenStatusMsg = "Token disimpan. Tutup paksa & buka ulang aplikasi agar aktif."
                                    } else {
                                        tokenStatusMsg = "Masukkan UUID token yang valid."
                                    }
                                }
                            ) {
                                Text("Simpan")
                            }
                        }

                        tokenStatusMsg?.let { msg ->
                            Text(
                                text = msg,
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

@Composable
private fun MetricBadge(icon: ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
        Text(text, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun ArtifactInspectorDialog(
    inspection: ArtifactInspection,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(inspection.record.fileName, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "${inspection.entries.size} entri ditampilkan (${formatBytes(inspection.record.sizeBytes)})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(inspection.entries) { entry ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = entry.path,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.weight(1f).padding(end = 8.dp),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = formatBytes(entry.sizeBytes),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cd_close))
            }
        }
    )
}

/**
 * Minimalist Glass Card displaying automatic or pre-build AI/static source code diagnostics
 * with a one-tap AI auto-fix CTA when issues are found.
 */
@Composable
fun CodeAuditGlassCard(
    auditState: CodeAuditUiState,
    onRunScan: () -> Unit,
    onAutoFixWithAi: (() -> Unit)?,
    isBusy: Boolean = false,
    scanButtonTag: String = "audit_scan_button",
    fixButtonTag: String = "audit_autofix_button",
    modifier: Modifier = Modifier
) {
    val result = auditState.result
    val errorCount = result?.issues?.count { it.severity == DiagnosticSeverity.ERROR } ?: 0
    val warningCount = result?.issues?.count { it.severity == DiagnosticSeverity.WARNING } ?: 0
    val hasIssues = (result?.issues?.isNotEmpty() == true)

    val (badgeLabel, badgeContainerColor, badgeContentColor) = when {
        auditState.isScanning -> Triple(
            "Memindai...",
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer
        )
        errorCount > 0 -> Triple(
            "$errorCount Error",
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer
        )
        warningCount > 0 -> Triple(
            "$warningCount Peringatan",
            MaterialTheme.colorScheme.tertiaryContainer,
            MaterialTheme.colorScheme.onTertiaryContainer
        )
        result != null -> Triple(
            "Aman",
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer
        )
        else -> Triple(
            "Siap Cek",
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    val headerIcon = when {
        errorCount > 0 -> Icons.Default.ErrorOutline
        warningCount > 0 -> Icons.Default.WarningAmber
        result != null -> Icons.Default.VerifiedUser
        else -> Icons.Default.BugReport
    }

    val headerTint = when {
        errorCount > 0 -> MaterialTheme.colorScheme.error
        warningCount > 0 -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.primary
    }

    GlassCard(modifier = modifier, contentPadding = 14.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = headerTint.copy(alpha = 0.14f),
                    modifier = Modifier.size(34.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = headerIcon,
                            contentDescription = null,
                            tint = headerTint,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.title_ai_code_audit),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = badgeContainerColor
                        ) {
                            Text(
                                text = badgeLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = badgeContentColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = when {
                            auditState.isScanning -> "Memeriksa sintaks & potensi error sebelum build..."
                            result != null -> result.summary
                            else -> "Deteksi otomatis kesalahan HTML/JS/JSON/XML/Gradle."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            TextButton(
                onClick = onRunScan,
                enabled = !auditState.isScanning && !isBusy,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag(scanButtonTag)
            ) {
                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (result == null) "Cek" else "Cek Ulang", maxLines = 1)
            }
        }

        if (auditState.isScanning) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(999.dp))
            )
        }

        if (auditState.errorMessage != null) {
            Text(
                text = auditState.errorMessage,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error
            )
        }

        if (hasIssues && result != null) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                result.issues.take(6).forEach { issue ->
                    val isErr = issue.severity == DiagnosticSeverity.ERROR
                    val issueColor = when (issue.severity) {
                        DiagnosticSeverity.ERROR -> MaterialTheme.colorScheme.error
                        DiagnosticSeverity.WARNING -> MaterialTheme.colorScheme.tertiary
                        DiagnosticSeverity.INFO -> MaterialTheme.colorScheme.primary
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = issueColor.copy(alpha = if (isErr) 0.12f else 0.08f),
                        border = BorderStroke(0.75.dp, issueColor.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = issue.filePath,
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                    fontWeight = FontWeight.Bold,
                                    color = issueColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f).padding(end = 6.dp)
                                )
                                Text(
                                    text = "${issue.severity.name} • ${issue.lineHint}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = issueColor
                                )
                            }
                            Text(
                                text = issue.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (issue.suggestedFix.isNotBlank()) {
                                Text(
                                    text = "Saran: ${issue.suggestedFix}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                if (onAutoFixWithAi != null) {
                    Button(
                        onClick = onAutoFixWithAi,
                        enabled = !auditState.isScanning && !isBusy,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .testTag(fixButtonTag)
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.btn_autofix_code_ai), fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

fun formatBytes(bytes: Long): String {
    return when {
        bytes < 1024L -> "$bytes B"
        bytes < 1024L * 1024L -> String.format("%.1f KB", bytes / 1024.0)
        bytes < 1024L * 1024L * 1024L -> String.format("%.2f MB", bytes / (1024.0 * 1024.0))
        else -> String.format("%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0))
    }
}
