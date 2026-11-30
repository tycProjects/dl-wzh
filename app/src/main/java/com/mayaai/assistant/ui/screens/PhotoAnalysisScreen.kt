package com.mayaai.assistant.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mayaai.assistant.ui.components.GlassCard
import com.mayaai.assistant.ui.components.ScreenScaffold
import com.mayaai.assistant.ui.components.StatusMessage
import com.mayaai.assistant.ui.components.mayaFieldColors
import com.mayaai.assistant.ui.theme.MayaColors
import com.mayaai.assistant.vision.VisionViewModel

@Composable
fun PhotoAnalysisScreen(onBack: () -> Unit, vm: VisionViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    var prompt by remember { mutableStateOf("") }
    var speak by remember { mutableStateOf(true) }

    // Android Photo Picker: no storage permission needed.
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.loadFromUri(uri)
    }

    ScreenScaffold(title = "Photo Analysis", onBack = onBack) {
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Choose photo from gallery") }

        ui.bitmap?.let { bmp ->
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = "Selected photo preview",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxWidth().heightIn(max = 340.dp).padding(vertical = 10.dp)
            )
            OutlinedTextField(
                value = prompt, onValueChange = { prompt = it },
                modifier = Modifier.fillMaxWidth(), label = { Text("Question about the photo (optional)") },
                colors = mayaFieldColors()
            )
            Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Switch(checked = speak, onCheckedChange = { speak = it })
                Text("  Speak the answer (ElevenLabs)", color = MayaColors.TextPrimary)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Button(onClick = { vm.analyze(prompt, speak) }, enabled = !ui.analyzing) { Text("Analyze with Gemini") }
                OutlinedButton(onClick = vm::stopSpeaking, enabled = ui.analyzing || ui.speaking) { Text("Stop") }
                if (ui.analyzing) CircularProgressIndicator(Modifier.padding(start = 4.dp), color = MayaColors.Cyan)
            }
        }
        ui.error?.let { StatusMessage(it.uiMessage, true, Modifier.padding(top = 8.dp)) }
        ui.notice?.let { StatusMessage(it, false, Modifier.padding(top = 8.dp)) }
        ui.result?.let {
            GlassCard(Modifier.fillMaxWidth().padding(top = 10.dp)) {
                Text("MAYA AI", style = MaterialTheme.typography.labelMedium, color = MayaColors.Cyan)
                Text(it, color = MayaColors.TextPrimary, style = MaterialTheme.typography.bodyMedium)
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}
