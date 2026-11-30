package com.mayaai.assistant.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mayaai.assistant.elevenlabs.ElevenLabsViewModel
import com.mayaai.assistant.gemini.GeminiViewModel
import com.mayaai.assistant.settings.SettingsViewModel
import com.mayaai.assistant.ui.components.GlassCard
import com.mayaai.assistant.ui.components.ScreenScaffold
import com.mayaai.assistant.ui.components.StatusMessage
import com.mayaai.assistant.ui.components.mayaFieldColors
import com.mayaai.assistant.ui.theme.MayaColors

@Composable
fun ApiSettingsScreen(
    onBack: () -> Unit,
    gemini: GeminiViewModel = hiltViewModel(),
    eleven: ElevenLabsViewModel = hiltViewModel(),
    settings: SettingsViewModel = hiltViewModel()
) {
    val creds by gemini.snapshot.collectAsStateWithLifecycle()
    val gUi by gemini.ui.collectAsStateWithLifecycle()
    val eUi by eleven.ui.collectAsStateWithLifecycle()
    val prefs by settings.prefs.collectAsStateWithLifecycle()

    var geminiInput by remember { mutableStateOf("") }
    var geminiEditing by remember { mutableStateOf(false) }
    var elevenInput by remember { mutableStateOf("") }
    var elevenEditing by remember { mutableStateOf(false) }
    var voiceInput by remember { mutableStateOf("") }
    var voiceEditing by remember { mutableStateOf(false) }
    var modelInput by remember(prefs.geminiModel) { mutableStateOf(prefs.geminiModel) }
    var langInput by remember(prefs.speechLanguage) { mutableStateOf(prefs.speechLanguage) }
    var ccInput by remember(prefs.defaultCountryCode) { mutableStateOf(prefs.defaultCountryCode) }

    ScreenScaffold(title = "API Settings", onBack = onBack) {
        Spacer(Modifier.height(8.dp))
        creds.corruptedNotice?.let { StatusMessage(it, true, Modifier.padding(bottom = 8.dp)) }

        // ================= Gemini =================
        GlassCard(Modifier.fillMaxWidth()) {
            Text("Gemini", style = MaterialTheme.typography.titleLarge, color = MayaColors.Cyan)
            CredentialStatus(creds.hasGeminiKey, creds.geminiMasked)
            if (!creds.hasGeminiKey || geminiEditing) {
                OutlinedTextField(
                    value = geminiInput, onValueChange = { geminiInput = it },
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp), singleLine = true,
                    label = { Text("Gemini API key") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
                    colors = mayaFieldColors()
                )
            }
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!creds.hasGeminiKey || geminiEditing) {
                    Button(onClick = {
                        gemini.saveKey(geminiInput); geminiInput = ""; geminiEditing = false
                    }, enabled = geminiInput.isNotBlank()) { Text("Save") }
                } else {
                    OutlinedButton(onClick = { geminiEditing = true }) { Text("Edit") }
                }
                OutlinedButton(onClick = { gemini.deleteKey(); geminiEditing = false }, enabled = creds.hasGeminiKey) { Text("Delete") }
            }
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = gemini::testConnection, enabled = !gUi.busy && creds.hasGeminiKey) { Text("Test Connection") }
                OutlinedButton(onClick = gemini::loadModels, enabled = !gUi.busy && creds.hasGeminiKey) { Text("List models") }
            }
            StatusMessage(gUi.message, gUi.isError, Modifier.padding(top = 6.dp))
            if (gUi.models.isNotEmpty()) {
                Text("Available models (tap to select):", color = MayaColors.TextSecondary, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 6.dp))
                gUi.models.take(12).forEach { m ->
                    OutlinedButton(onClick = { gemini.setModel(m); modelInput = m }, modifier = Modifier.fillMaxWidth()) { Text(m, maxLines = 1) }
                }
            }
            OutlinedTextField(
                value = modelInput, onValueChange = { modelInput = it },
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp), singleLine = true,
                label = { Text("Model (default: gemini-flash-latest)") }, colors = mayaFieldColors()
            )
            OutlinedButton(onClick = { gemini.setModel(modelInput) }) { Text("Save model") }
        }

        Spacer(Modifier.height(14.dp))

        // ================= ElevenLabs =================
        GlassCard(Modifier.fillMaxWidth(), accent = MayaColors.Purple) {
            Text("ElevenLabs voice", style = MaterialTheme.typography.titleLarge, color = MayaColors.Purple)
            CredentialStatus(creds.hasElevenKey, creds.elevenMasked)
            if (!creds.hasElevenKey || elevenEditing) {
                OutlinedTextField(
                    value = elevenInput, onValueChange = { elevenInput = it },
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp), singleLine = true,
                    label = { Text("ElevenLabs API key") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
                    colors = mayaFieldColors()
                )
            }
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!creds.hasElevenKey || elevenEditing) {
                    Button(onClick = {
                        eleven.saveKey(elevenInput); elevenInput = ""; elevenEditing = false
                    }, enabled = elevenInput.isNotBlank()) { Text("Save key") }
                } else {
                    OutlinedButton(onClick = { elevenEditing = true }) { Text("Edit key") }
                }
                OutlinedButton(onClick = { eleven.deleteKey(); elevenEditing = false }, enabled = creds.hasElevenKey) { Text("Delete key") }
            }

            Spacer(Modifier.height(10.dp))
            CredentialStatus(creds.voiceId.isNotEmpty(), creds.voiceId, label = "Voice ID")
            if (creds.voiceId.isEmpty() || voiceEditing) {
                OutlinedTextField(
                    value = voiceInput, onValueChange = { voiceInput = it },
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp), singleLine = true,
                    label = { Text("Voice ID") }, colors = mayaFieldColors()
                )
            }
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (creds.voiceId.isEmpty() || voiceEditing) {
                    Button(onClick = {
                        eleven.saveVoiceId(voiceInput); voiceInput = ""; voiceEditing = false
                    }, enabled = voiceInput.isNotBlank()) { Text("Save Voice ID") }
                } else {
                    OutlinedButton(onClick = { voiceEditing = true }) { Text("Edit Voice ID") }
                }
                OutlinedButton(onClick = { eleven.deleteVoiceId(); voiceEditing = false }, enabled = creds.voiceId.isNotEmpty()) { Text("Delete Voice ID") }
            }

            Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = eleven::testVoice,
                    enabled = !eUi.busy && creds.hasElevenKey && creds.voiceId.isNotEmpty()
                ) { Text("Test Voice") }
                OutlinedButton(onClick = eleven::stopTest, enabled = eUi.busy) { Text("Stop") }
            }
            StatusMessage(eUi.message, eUi.isError, Modifier.padding(top = 6.dp))
        }

        Spacer(Modifier.height(14.dp))

        // ================= General =================
        GlassCard(Modifier.fillMaxWidth(), accent = MayaColors.Blue) {
            Text("Voice & language", style = MaterialTheme.typography.titleLarge, color = MayaColors.Blue)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Android voice fallback", color = MayaColors.TextPrimary, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "If ElevenLabs fails, speak with Android's built-in voice. It is clearly reported when this happens.",
                        color = MayaColors.TextSecondary, style = MaterialTheme.typography.bodySmall
                    )
                }
                Switch(checked = prefs.fallbackTtsEnabled, onCheckedChange = settings::setFallbackTts)
            }
            OutlinedTextField(
                value = langInput, onValueChange = { langInput = it },
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp), singleLine = true,
                label = { Text("Recognition language tag (e.g. en-IN, hi-IN, bn-BD)") }, colors = mayaFieldColors()
            )
            OutlinedButton(onClick = { settings.setLanguage(langInput) }) { Text("Save language") }
            OutlinedTextField(
                value = ccInput, onValueChange = { ccInput = it },
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp), singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                label = { Text("Default country code for WhatsApp (digits, e.g. 91)") }, colors = mayaFieldColors()
            )
            OutlinedButton(onClick = { settings.setCountryCode(ccInput) }) { Text("Save country code") }
        }

        Spacer(Modifier.height(14.dp))
        GlassCard(Modifier.fillMaxWidth(), accent = MayaColors.Warn) {
            Text("Security note", style = MaterialTheme.typography.titleMedium, color = MayaColors.Warn)
            Text(
                "API keys are encrypted with an Android Keystore key and never written to logs. A key stored inside any app on a " +
                    "device can still be extracted from a rooted phone, so it cannot be guaranteed secret. For production, route " +
                    "requests through your own backend proxy that holds the keys and authenticates users (see README).",
                color = MayaColors.TextSecondary, style = MaterialTheme.typography.bodySmall
            )
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun CredentialStatus(present: Boolean, masked: String, label: String = "API key") {
    val (text, color) = if (present) "$label saved: $masked" to MayaColors.Ok else "$label not set" to MayaColors.TextSecondary
    Text(text, color = color, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 4.dp))
}
