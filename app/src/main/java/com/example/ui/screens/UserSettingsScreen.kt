package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.PreferredLanguage
import com.example.domain.model.ResponseTone
import com.example.domain.model.ThemeMode
import com.example.domain.model.UserPreferences
import com.example.ui.components.AnimatedGradientBorderBox
import com.example.ui.components.AuroraAmbientBackground
import com.example.ui.components.IqEditBrandHeader
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.LocalIqEditColors
import com.example.ui.theme.PrimaryGreen
import com.example.ui.theme.PrimaryGreenGlow
import com.example.ui.theme.PureBlack
import com.example.ui.theme.VioletAccent

@Composable
fun UserSettingsScreen(
    preferences: UserPreferences,
    showDrawerButton: Boolean,
    onOpenDrawer: () -> Unit,
    onSavePreferences: (UserPreferences) -> Unit,
    onClearChatHistory: () -> Unit,
    onClearImageHistory: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val extra = LocalIqEditColors.current

    var displayName by remember { mutableStateOf(preferences.displayName) }
    var themeMode by remember { mutableStateOf(preferences.themeMode) }
    var preferredLanguage by remember { mutableStateOf(preferences.preferredLanguage) }
    var responseTone by remember { mutableStateOf(preferences.responseTone) }
    var customNote by remember { mutableStateOf(preferences.customSystemNote) }
    var confirmClearChats by remember { mutableStateOf(false) }
    var confirmClearImages by remember { mutableStateOf(false) }

    LaunchedEffect(preferences) {
        displayName = preferences.displayName
        themeMode = preferences.themeMode
        preferredLanguage = preferences.preferredLanguage
        responseTone = preferences.responseTone
        customNote = preferences.customSystemNote
    }

    AuroraAmbientBackground(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showDrawerButton) {
                    IconButton(onClick = onOpenDrawer, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(Icons.Filled.Menu, contentDescription = stringResource(R.string.cd_open_drawer))
                    }
                }
                Column(modifier = Modifier.padding(start = 4.dp)) {
                    Text(
                        text = "User Settings",
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "Personalize IQ Edit theme, language & tone",
                        style = MaterialTheme.typography.bodySmall.copy(color = extra.mutedText)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                AnimatedGradientBorderBox(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 18.dp,
                    borderWidth = 1.4.dp,
                    containerColor = extra.cardElevated,
                    colors = listOf(PrimaryGreen, CyanGlow, VioletAccent, PrimaryGreenGlow, PrimaryGreen)
                ) {
                    IqEditBrandHeader(modifier = Modifier.padding(16.dp))
                }

            OutlinedTextField(
                value = displayName,
                onValueChange = { displayName = it },
                label = { Text("Your Name") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = PrimaryGreen,
                    unfocusedBorderColor = extra.subtleBorder,
                    focusedContainerColor = extra.cardElevated,
                    unfocusedContainerColor = extra.cardElevated
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Text(
                text = "Appearance Theme",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ThemeMode.entries.forEach { mode ->
                    FilterChip(
                        selected = themeMode == mode,
                        onClick = {
                            themeMode = mode
                            onSavePreferences(
                                UserPreferences(displayName, mode, preferredLanguage, responseTone, customNote)
                            )
                        },
                        label = { Text(mode.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PrimaryGreen.copy(alpha = 0.2f),
                            selectedLabelColor = PrimaryGreen
                        ),
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Text(
                text = "Preferred Language",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                PreferredLanguage.entries.forEach { lang ->
                    FilterChip(
                        selected = preferredLanguage == lang,
                        onClick = { preferredLanguage = lang },
                        label = { Text(lang.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PrimaryGreen.copy(alpha = 0.2f),
                            selectedLabelColor = PrimaryGreen
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Text(
                text = "Assistant Tone",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ResponseTone.entries.take(2).forEach { tone ->
                    FilterChip(
                        selected = responseTone == tone,
                        onClick = { responseTone = tone },
                        label = { Text(tone.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PrimaryGreen.copy(alpha = 0.2f),
                            selectedLabelColor = PrimaryGreen
                        ),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ResponseTone.entries.drop(2).forEach { tone ->
                    FilterChip(
                        selected = responseTone == tone,
                        onClick = { responseTone = tone },
                        label = { Text(tone.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PrimaryGreen.copy(alpha = 0.2f),
                            selectedLabelColor = PrimaryGreen
                        ),
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            OutlinedTextField(
                value = customNote,
                onValueChange = { customNote = it },
                label = { Text("Custom Instructions (optional)") },
                placeholder = { Text("e.g., Always explain code with real-world analogies", color = extra.mutedText) },
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = PrimaryGreen,
                    unfocusedBorderColor = extra.subtleBorder,
                    focusedContainerColor = extra.cardElevated,
                    unfocusedContainerColor = extra.cardElevated
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = {
                    onSavePreferences(
                        UserPreferences(displayName, themeMode, preferredLanguage, responseTone, customNote)
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("save_user_settings_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreen, contentColor = PureBlack)
            ) {
                Icon(Icons.Outlined.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Save Preferences", fontWeight = FontWeight.Bold)
            }

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = "Data & History",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { confirmClearChats = true },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = ErrorRed)
                ) {
                    Icon(Icons.Outlined.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Clear Chats")
                }
                OutlinedButton(
                    onClick = { confirmClearImages = true },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = ErrorRed)
                ) {
                    Icon(Icons.Outlined.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Clear Images")
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
        }
        }
    }

    if (confirmClearChats) {
        AlertDialog(
            onDismissRequest = { confirmClearChats = false },
            title = { Text("Clear All Chat History?") },
            text = { Text("This permanently removes all saved conversations from this device.") },
            confirmButton = {
                Button(
                    onClick = {
                        onClearChatHistory()
                        confirmClearChats = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorRed)
                ) { Text("Clear All") }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearChats = false }) { Text("Cancel") }
            }
        )
    }

    if (confirmClearImages) {
        AlertDialog(
            onDismissRequest = { confirmClearImages = false },
            title = { Text("Clear Image Studio History?") },
            text = { Text("This deletes all generated image history stored inside IQ Edit.") },
            confirmButton = {
                Button(
                    onClick = {
                        onClearImageHistory()
                        confirmClearImages = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorRed)
                ) { Text("Clear Images") }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearImages = false }) { Text("Cancel") }
            }
        )
    }
}
