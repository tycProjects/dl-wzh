package com.example.ui.components

import android.annotation.SuppressLint
import android.net.Uri
import android.os.Build
import android.webkit.WebView
import android.webkit.WebViewClient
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Tune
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import com.example.R
import com.example.data.BuildRecordEntity
import com.example.data.ForgeThemeStyle
import com.example.engine.DeviceProfile
import com.example.engine.OptimizationTier
import com.example.ui.ArtifactInspection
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

/**
 * Ambient liquid backdrop with light-weight gradient orbs. Uses RenderEffect blur only on
 * API 31+ devices with balanced/turbo RAM to stay smooth without lag.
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
                Modifier.fillMaxSize().blur(56.dp)
            } else {
                Modifier.fillMaxSize()
            }
            Canvas(modifier = orbModifier) {
                val w = size.width
                val h = size.height
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(tokens.orbPrimary, Color.Transparent),
                        center = Offset(w * 0.14f, h * 0.10f),
                        radius = w * 0.65f
                    ),
                    radius = w * 0.65f,
                    center = Offset(w * 0.14f, h * 0.10f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(tokens.orbSecondary, Color.Transparent),
                        center = Offset(w * 0.88f, h * 0.36f),
                        radius = w * 0.60f
                    ),
                    radius = w * 0.60f,
                    center = Offset(w * 0.88f, h * 0.36f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(tokens.orbAccent, Color.Transparent),
                        center = Offset(w * 0.32f, h * 0.86f),
                        radius = w * 0.65f
                    ),
                    radius = w * 0.65f,
                    center = Offset(w * 0.32f, h * 0.86f)
                )
            }
        }
        content()
    }
}

/**
 * Translucent glass card with diagonal specular rim highlight and subtle top refraction sheen.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    elevated: Boolean = false,
    shape: Shape = MaterialTheme.shapes.medium,
    contentPadding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val tokens = LocalForgeGlassTokens.current
    val fillColor = if (elevated) tokens.glassFillElevated else tokens.glassFill
    val borderBrush = Brush.linearGradient(
        colors = listOf(tokens.borderTop, tokens.borderBottom)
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
                            colors = listOf(tokens.specularHighlight, Color.Transparent, Color.Transparent)
                        )
                    )
                } else {
                    Modifier
                }
            )
            .border(width = 1.dp, brush = borderBrush, shape = shape)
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

@Composable
fun CompactStudioHeaderBanner(
    badge: String,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    val tokens = LocalForgeGlassTokens.current
    val shape = MaterialTheme.shapes.large
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(tokens.glassFillElevated)
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(listOf(tokens.borderTop, tokens.borderBottom)),
                shape = shape
            )
    ) {
        if (tokens.isDark) {
            Image(
                painter = painterResource(id = R.drawable.img_forge_hero_1796528208964),
                contentDescription = stringResource(R.string.cd_hero_banner),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .matchParentSize()
                    .alpha(0.16f)
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
            ) {
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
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
}

/**
 * Clean collapsible section for App Identity, Icon Picker, and WebView Runtime Flags.
 * Collapsed by default to keep builder screens airy and distraction-free.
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
                .clip(MaterialTheme.shapes.small)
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
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Default.Tune,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Kustomisasi Ikon, Package & WebView",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "$packageName • v$versionName • JS ${if (jsEnabled) "Aktif" else "Mati"}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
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
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(accentColorArgb))
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp)),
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
    modifier: Modifier = Modifier
) {
    val tokens = LocalForgeGlassTokens.current
    val shape = MaterialTheme.shapes.medium
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (tokens.isGlass) 0.42f else 0.35f))
            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f), shape)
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

            // Theme Picker Grid (2x2 clean glass swatches)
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

            // Real Device Inspector & Anti-Lag Optimizer Card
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
                        MetricBadge(Icons.Default.Shield, "Batas ZIP ${deviceProfile.maxZipTotalBytes / (1024 * 1024)} MB • Buf ${deviceProfile.ioBufferBytes / 1024} KB")
                    }

                    Text(
                        text = when (deviceProfile.tier) {
                            OptimizationTier.TURBO -> "Blur kaca penuh aktif, buffer I/O 32 KB & kapasitas workspace hingga 96 MB."
                            OptimizationTier.BALANCED -> "Blur seimbang, buffer I/O 16 KB & proteksi OOM aktif otomatis."
                            OptimizationTier.MEMORY_SAVER -> "Mode Hemat RAM aktif: blur dinonaktifkan & buffer 4 KB untuk mencegah lag/force close."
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
        }
    }
}

@Composable
private fun MetricBadge(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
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

@SuppressLint("SetJavaScriptEnabled")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WebPreviewBottomSheet(
    url: String,
    jsEnabled: Boolean,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Pratinjau Web Langsung", style = MaterialTheme.typography.titleMedium)
                    Text(
                        url,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = stringResource(R.string.cd_close))
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(420.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
            ) {
                AndroidView(
                    factory = { ctx ->
                        WebView(ctx).apply {
                            settings.javaScriptEnabled = jsEnabled
                            settings.domStorageEnabled = true
                            webViewClient = WebViewClient()
                            val normalized = if (url.startsWith("http", true)) url else "https://$url"
                            loadUrl(normalized)
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

fun formatBytes(bytes: Long): String {
    return when {
        bytes < 1024 -> "$bytes B"
        bytes < 1024 * 1024 -> String.format("%.1f KB", bytes / 1024.0)
        else -> String.format("%.2f MB", bytes / (1024.0 * 1024.0))
    }
}
