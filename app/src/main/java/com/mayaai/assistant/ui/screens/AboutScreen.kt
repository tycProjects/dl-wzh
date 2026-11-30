package com.mayaai.assistant.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.mayaai.assistant.R
import com.mayaai.assistant.ui.components.GlassCard
import com.mayaai.assistant.ui.components.GradientTitle
import com.mayaai.assistant.ui.components.ScreenScaffold
import com.mayaai.assistant.ui.theme.MayaColors

@Composable
fun AboutScreen(onBack: () -> Unit) {
    ScreenScaffold(title = "About MAYA AI", onBack = onBack) {
        Spacer(Modifier.height(12.dp))
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Image(
                painter = painterResource(R.drawable.maya_avatar),
                contentDescription = "MAYA AI",
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(120.dp).clip(CircleShape)
            )
            GradientTitle("MAYA AI")
            Text("Version 1.0.0", color = MayaColors.TextSecondary)
        }
        Spacer(Modifier.height(16.dp))
        GlassCard(Modifier.fillMaxWidth()) {
            Text("What it is", style = MaterialTheme.typography.titleMedium, color = MayaColors.Cyan)
            Text(
                "A voice assistant: speech recognition → Google Gemini → ElevenLabs voice. Your own API keys are used; " +
                    "they are stored encrypted on this device with Android Keystore.",
                color = MayaColors.TextPrimary, style = MaterialTheme.typography.bodyMedium
            )
        }
        Spacer(Modifier.height(12.dp))
        GlassCard(Modifier.fillMaxWidth(), accent = MayaColors.Purple) {
            Text("What it does not do", style = MaterialTheme.typography.titleMedium, color = MayaColors.Purple)
            Text(
                "No background listening or wake word. No sending WhatsApp messages without you pressing Send. " +
                    "No automatic video playback on YouTube. No answering incoming calls.",
                color = MayaColors.TextPrimary, style = MaterialTheme.typography.bodyMedium
            )
        }
        Spacer(Modifier.height(12.dp))
        GlassCard(Modifier.fillMaxWidth(), accent = MayaColors.Blue) {
            Text("Privacy", style = MaterialTheme.typography.titleMedium, color = MayaColors.Blue)
            Text(
                "Text you say or type, and images you analyze, are sent to Google Gemini. Replies are sent to ElevenLabs " +
                    "to generate speech. Conversation history and memory stay on this device.",
                color = MayaColors.TextPrimary, style = MaterialTheme.typography.bodyMedium
            )
        }
        Spacer(Modifier.height(24.dp))
    }
}
