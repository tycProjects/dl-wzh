package com.example.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.AppLanguage
import com.example.core.LocalStudioStrings
import com.example.data.StudioSettings
import com.example.model.ExportFps
import com.example.model.ExportResolution
import com.example.ui.theme.EmeraldMint
import java.util.Locale

@Composable
fun SettingsDialog(
    settings: StudioSettings,
    cacheSizeBytes: Long,
    onLanguageChange: (AppLanguage) -> Unit,
    onDarkThemeChange: (Boolean) -> Unit,
    onResolutionChange: (ExportResolution) -> Unit,
    onFpsChange: (ExportFps) -> Unit,
    onClearCache: () -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalStudioStrings.current
    val cacheMb = String.format(Locale.US, "%.2f MB", cacheSizeBytes / (1024f * 1024f))

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.settingsTitle, style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Surface(
                    color = EmeraldMint.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "All video editing, multi-track compositing, voiceover recording, and H.264 MP4 rendering run 100% locally on your phone with zero mobile data.",
                        style = MaterialTheme.typography.bodySmall,
                        color = EmeraldMint,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                // Bilingual English / Amharic switcher
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(strings.languageLabel, style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppLanguage.entries.forEach { lang ->
                            FilterChip(
                                selected = settings.language == lang,
                                onClick = { onLanguageChange(lang) },
                                label = { Text(lang.label) },
                                modifier = Modifier.testTag("lang_${lang.code}")
                            )
                        }
                    }
                }

                HorizontalDivider()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(strings.darkStudioTheme, style = MaterialTheme.typography.titleSmall)
                    Switch(
                        checked = settings.darkTheme,
                        onCheckedChange = onDarkThemeChange,
                        modifier = Modifier.testTag("dark_theme_switch")
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(strings.defaultResolution, style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ExportResolution.entries.forEach { res ->
                            FilterChip(
                                selected = settings.defaultResolution == res,
                                onClick = { onResolutionChange(res) },
                                label = { Text(res.label.substringBefore(" ")) }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ExportFps.entries.forEach { fps ->
                            FilterChip(
                                selected = settings.defaultFps == fps,
                                onClick = { onFpsChange(fps) },
                                label = { Text(fps.label) }
                            )
                        }
                    }
                }

                HorizontalDivider()

                OutlinedButton(
                    onClick = onClearCache,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("clear_cache_button")
                ) {
                    Text("${strings.clearCache} ($cacheMb)")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        }
    )
}
