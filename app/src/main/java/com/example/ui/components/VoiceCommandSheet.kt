package com.example.ui.components

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.domain.model.AiCoreStatus
import com.example.ui.theme.LocalJarvisColors
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceCommandSheet(
    aiStatus: AiCoreStatus,
    onDismiss: () -> Unit,
    onSetStatus: (AiCoreStatus, String?) -> Unit,
    onSubmitCommand: (String) -> Unit,
) {
    val context = LocalContext.current
    val jarvisColors = LocalJarvisColors.current

    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    var recognitionAvailable by remember {
        mutableStateOf(runCatching { SpeechRecognizer.isRecognitionAvailable(context) }.getOrDefault(false))
    }
    var isRecognizing by remember { mutableStateOf(false) }
    var voiceStatusNote by remember {
        mutableStateOf(
            if (hasAudioPermission) {
                "Tap Start Voice Capture to speak, or enter a command below."
            } else {
                "Microphone permission is required for live voice capture."
            },
        )
    }
    var commandText by remember { mutableStateOf("") }

    val speechRecognizer = remember(context) {
        if (recognitionAvailable) {
            runCatching { SpeechRecognizer.createSpeechRecognizer(context) }.getOrNull()
        } else {
            null
        }
    }

    DisposableEffect(speechRecognizer) {
        onDispose {
            runCatching { speechRecognizer?.destroy() }
        }
    }

    fun startSpeechCapture() {
        val recognizer = speechRecognizer
        if (recognizer == null) {
            recognitionAvailable = false
            voiceStatusNote = "On-device SpeechRecognizer is unavailable on this device. Use manual command entry below."
            onSetStatus(AiCoreStatus.LISTENING, "Voice sheet opened (manual fallback)")
            return
        }

        onSetStatus(AiCoreStatus.LISTENING, "Microphone capture started")
        isRecognizing = true
        voiceStatusNote = "Listening for voice input..."

        recognizer.setRecognitionListener(
            object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {
                    isRecognizing = false
                }

                override fun onError(error: Int) {
                    isRecognizing = false
                    voiceStatusNote = "Voice capture ended (code $error). Try again or enter command below."
                    onSetStatus(AiCoreStatus.IDLE, "Voice capture ended")
                }

                override fun onResults(results: Bundle?) {
                    isRecognizing = false
                    val spoken = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        .orEmpty()
                    if (spoken.isNotBlank()) {
                        commandText = spoken
                        voiceStatusNote = "Captured: \"$spoken\""
                        onSetStatus(AiCoreStatus.THINKING, "Processing captured voice command")
                    } else {
                        voiceStatusNote = "No speech detected. Try again or type below."
                        onSetStatus(AiCoreStatus.IDLE, null)
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                    if (!partial.isNullOrBlank()) {
                        commandText = partial
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            },
        )

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        }
        runCatching { recognizer.startListening(intent) }
            .onFailure {
                isRecognizing = false
                voiceStatusNote = "Unable to start speech recognizer. Enter command manually below."
                onSetStatus(AiCoreStatus.IDLE, null)
            }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasAudioPermission = granted
        if (granted) {
            startSpeechCapture()
        } else {
            voiceStatusNote = "Microphone permission denied. You can still type commands below."
            onSetStatus(AiCoreStatus.IDLE, "Microphone permission denied")
        }
    }

    ModalBottomSheet(
        onDismissRequest = {
            if (isRecognizing) {
                runCatching { speechRecognizer?.cancel() }
            }
            onDismiss()
        },
        containerColor = jarvisColors.glassSurfaceElevated,
        contentColor = jarvisColors.textPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .testTag("voice_command_sheet"),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "VOICE COMMAND CHANNEL",
                    style = MaterialTheme.typography.titleLarge,
                    color = jarvisColors.electricAccent,
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = jarvisColors.electricAccent.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, jarvisColors.glassBorder),
                ) {
                    Text(
                        text = aiStatus.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = jarvisColors.electricAccent,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }

            VoiceWaveformStrip(active = isRecognizing || aiStatus == AiCoreStatus.LISTENING)

            Text(
                text = voiceStatusNote,
                style = MaterialTheme.typography.bodyMedium,
                color = jarvisColors.textSecondary,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        if (isRecognizing) {
                            runCatching { speechRecognizer?.stopListening() }
                            isRecognizing = false
                            onSetStatus(AiCoreStatus.IDLE, "Voice capture stopped")
                        } else if (hasAudioPermission) {
                            startSpeechCapture()
                        } else {
                            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("voice_capture_toggle_button"),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, jarvisColors.electricAccent),
                ) {
                    Icon(
                        imageVector = if (isRecognizing) Icons.Filled.MicOff else Icons.Filled.Mic,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = when {
                            isRecognizing -> "Stop Mic"
                            hasAudioPermission -> "Start Voice"
                            else -> "Grant Mic"
                        },
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }

            OutlinedTextField(
                value = commandText,
                onValueChange = { commandText = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("voice_command_text_input"),
                label = { Text("Command text") },
                placeholder = { Text("e.g., Run device diagnostics") },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = jarvisColors.electricAccent,
                    unfocusedBorderColor = jarvisColors.glassBorder,
                    focusedLabelColor = jarvisColors.electricAccent,
                    unfocusedLabelColor = jarvisColors.textSecondary,
                ),
            )

            Button(
                onClick = {
                    val trimmed = commandText.trim()
                    if (trimmed.isNotEmpty()) {
                        onSubmitCommand(trimmed)
                        commandText = ""
                        onDismiss()
                    }
                },
                enabled = commandText.isNotBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("voice_command_submit_button"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = jarvisColors.electricAccent,
                    contentColor = jarvisColors.backgroundStart,
                ),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Send,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "LOG COMMAND",
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@Composable
private fun VoiceWaveformStrip(active: Boolean) {
    val jarvisColors = LocalJarvisColors.current
    val transition = rememberInfiniteTransition(label = "voiceWave")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 6.283f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200),
            repeatMode = RepeatMode.Restart,
        ),
        label = "wavePhase",
    )

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp),
        shape = RoundedCornerShape(12.dp),
        color = jarvisColors.backgroundStart.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, jarvisColors.glassBorder),
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            val bars = 32
            val step = size.width / bars
            val centerY = size.height / 2f
            for (i in 0 until bars) {
                val x = i * step + step / 2f
                val amp = if (active) {
                    (0.25f + 0.7f * ((sin(phase + i * 0.55f) + 1f) * 0.5f))
                } else {
                    0.18f
                }
                val halfH = (size.height * 0.45f) * amp
                drawLine(
                    color = if (active) jarvisColors.onlineGreen else jarvisColors.electricAccent.copy(alpha = 0.5f),
                    start = Offset(x, centerY - halfH),
                    end = Offset(x, centerY + halfH),
                    strokeWidth = 3.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
        }
    }
}
