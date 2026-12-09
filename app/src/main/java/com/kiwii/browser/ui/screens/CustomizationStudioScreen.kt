package com.kiwii.browser.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.kiwii.browser.data.model.*
import com.kiwii.browser.ui.KiWiiViewModel
import com.kiwii.browser.ui.components.KiWiiIconResolver

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CustomizationStudioScreen(
    viewModel: KiWiiViewModel,
    onBack: () -> Unit
) {
    val cfg by viewModel.customization.collectAsState()
    val clipboard = LocalClipboardManager.current
    var jsonInput by remember { mutableStateOf("") }
    var importFeedback by remember { mutableStateOf<String?>(null) }

    val seedPalette = listOf(
        0xFF64B536L to "KiWii",
        0xFF2962FFL to "Cobalt",
        0xFFD81B60L to "Berry",
        0xFF00BFA5L to "Mint",
        0xFFFF6D00L to "Amber",
        0xFF7C4DFFL to "Violet",
        0xFF00E5FFL to "Cyan"
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("KiWii Customization Studio") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            contentPadding = PaddingValues(bottom = 32.dp)
        ) {
            item {
                Text("Expressive Presets", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(onClick = { viewModel.applyCustomizationPreset(CustomizationConfig.presetKiWiiFresh()) }) {
                        Text("KiWii Fresh")
                    }
                    FilledTonalButton(onClick = { viewModel.applyCustomizationPreset(CustomizationConfig.presetExpressiveBerry()) }) {
                        Text("Expressive Berry")
                    }
                    FilledTonalButton(onClick = { viewModel.applyCustomizationPreset(CustomizationConfig.presetMidnightAmoled()) }) {
                        Text("Midnight AMOLED")
                    }
                    FilledTonalButton(onClick = { viewModel.applyCustomizationPreset(CustomizationConfig.presetRetroSharp()) }) {
                        Text("Retro Sharp")
                    }
                }
            }

            item {
                ElevatedCard(shape = MaterialTheme.shapes.large) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Colors & Surface", style = MaterialTheme.typography.titleMedium)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Material You Dynamic Color")
                            Switch(
                                checked = cfg.useDynamicColor,
                                onCheckedChange = { v -> viewModel.updateCustomization { it.copy(useDynamicColor = v) } }
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("AMOLED Pure Black")
                            Switch(
                                checked = cfg.amoledPureBlack,
                                onCheckedChange = { v -> viewModel.updateCustomization { it.copy(amoledPureBlack = v, darkThemeOverride = if (v) true else null) } }
                            )
                        }
                        Text("Seed Color", style = MaterialTheme.typography.labelLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            seedPalette.forEach { (hex, _) ->
                                val selected = cfg.seedColorHex == hex && !cfg.useDynamicColor
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(Color(hex))
                                        .border(
                                            width = if (selected) 3.dp else 0.dp,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            shape = CircleShape
                                        )
                                        .clickable {
                                            viewModel.updateCustomization {
                                                it.copy(useDynamicColor = false, seedColorHex = hex)
                                            }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (selected) Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }

            item {
                ElevatedCard(shape = MaterialTheme.shapes.large) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Pixel Geometry & Motion", style = MaterialTheme.typography.titleMedium)
                        Text("Corner Radius: ${cfg.cornerRadiusDp.toInt()} dp")
                        Slider(
                            value = cfg.cornerRadiusDp,
                            onValueChange = { v -> viewModel.updateCustomization { it.copy(cornerRadiusDp = v) } },
                            valueRange = 0f..32f
                        )
                        Text("UI Density Scale: ${String.format("%.2f", cfg.uiDensityScale)}x")
                        Slider(
                            value = cfg.uiDensityScale,
                            onValueChange = { v -> viewModel.updateCustomization { it.copy(uiDensityScale = v) } },
                            valueRange = 0.85f..1.25f
                        )
                        Text("Border Stroke: ${String.format("%.1f", cfg.borderStrokeDp)} dp")
                        Slider(
                            value = cfg.borderStrokeDp,
                            onValueChange = { v -> viewModel.updateCustomization { it.copy(borderStrokeDp = v) } },
                            valueRange = 0f..3f
                        )
                        Text("Typography Style", style = MaterialTheme.typography.labelLarge)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FontStyleOption.entries.forEach { font ->
                                FilterChip(
                                    selected = cfg.fontStyle == font,
                                    onClick = { viewModel.updateCustomization { it.copy(fontStyle = font) } },
                                    label = { Text(font.name.replace("_", " ")) }
                                )
                            }
                        }
                    }
                }
            }

            item {
                ElevatedCard(shape = MaterialTheme.shapes.large) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Components & Icons", style = MaterialTheme.typography.titleMedium)

                        Text("Toolbar Position", style = MaterialTheme.typography.labelLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ToolbarPosition.entries.forEach { pos ->
                                FilterChip(
                                    selected = cfg.toolbarPosition == pos,
                                    onClick = { viewModel.updateCustomization { it.copy(toolbarPosition = pos) } },
                                    label = { Text(pos.name.replace("_", " ")) }
                                )
                            }
                        }

                        Text("Omnibox Shape", style = MaterialTheme.typography.labelLarge)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OmniboxStyle.entries.forEach { style ->
                                FilterChip(
                                    selected = cfg.omniboxStyle == style,
                                    onClick = { viewModel.updateCustomization { it.copy(omniboxStyle = style) } },
                                    label = { Text(style.name.replace("_", " ")) }
                                )
                            }
                        }

                        Text("Icon Pack Style", style = MaterialTheme.typography.labelLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            IconPackStyle.entries.forEach { pack ->
                                FilterChip(
                                    selected = cfg.iconPackStyle == pack,
                                    onClick = { viewModel.updateCustomization { it.copy(iconPackStyle = pack) } },
                                    label = { Text(pack.name) }
                                )
                            }
                        }

                        Text("Visible Toolbar Buttons", style = MaterialTheme.typography.labelLarge)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            ToolbarActionButton.entries.forEach { btn ->
                                val active = btn in cfg.visibleToolbarButtons
                                FilterChip(
                                    selected = active,
                                    onClick = {
                                        viewModel.updateCustomization { cur ->
                                            val next = if (active) cur.visibleToolbarButtons - btn
                                            else cur.visibleToolbarButtons + btn
                                            cur.copy(visibleToolbarButtons = next.ifEmpty { listOf(ToolbarActionButton.TABS) })
                                        }
                                    },
                                    leadingIcon = {
                                        Icon(
                                            KiWiiIconResolver.iconFor(btn, cfg.iconPackStyle),
                                            null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    label = { Text(KiWiiIconResolver.labelFor(btn)) }
                                )
                            }
                        }
                    }
                }
            }

            item {
                ElevatedCard(shape = MaterialTheme.shapes.large) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Theme Backup (JSON)", style = MaterialTheme.typography.titleMedium)
                        Button(
                            onClick = {
                                val exported = viewModel.exportThemeJson()
                                clipboard.setText(AnnotatedString(exported))
                                importFeedback = "Theme JSON copied to clipboard!"
                            }
                        ) {
                            Icon(Icons.Rounded.ContentCopy, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Copy Current Theme JSON")
                        }
                        OutlinedTextField(
                            value = jsonInput,
                            onValueChange = { jsonInput = it },
                            label = { Text("Paste Theme JSON to Import") },
                            modifier = Modifier.fillMaxWidth(),
                            maxLines = 4
                        )
                        Button(
                            onClick = {
                                importFeedback = if (viewModel.importThemeJson(jsonInput)) {
                                    "Theme imported!"
                                } else {
                                    "Invalid theme JSON"
                                }
                            }
                        ) {
                            Text("Import Theme")
                        }
                        importFeedback?.let {
                            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }
}
