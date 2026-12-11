package com.mayaai.assistant

import android.Manifest
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.*
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.activity.viewModels
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp

class MainActivity : ComponentActivity() {
    private val vm: VoiceViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(darkColorScheme(primary = Color(0xFF00E5FF), background = Color.Black)) {
                Surface(Modifier.fillMaxSize(), color = Color.Black) { App(vm) }
            }
        }
    }

    override fun onStop() { vm.stop(); super.onStop() }
}

@Composable
fun App(vm: VoiceViewModel) {
    var settings by remember { mutableStateOf(false) }
    val mic = rememberLauncherForActivityResult(RequestPermission()) { if (it) vm.start() }
    BackHandler(settings) { settings = false }
    Column(Modifier.safeDrawingPadding().padding(20.dp).verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("MAYA AI", style = MaterialTheme.typography.headlineLarge)
        TextButton({ vm.stop(); settings = !settings }) { Text(if (settings) "Back" else "Settings") }
        if (settings) {
            Field(vm, "gemini", "Gemini API key", true)
            Field(vm, "model", "Gemini model (blank = latest Flash)", false)
            Field(vm, "eleven", "ElevenLabs API key", true)
            Field(vm, "voice", "ElevenLabs Voice ID", false)
        } else {
            Surface(Modifier.size(180.dp), shape = CircleShape, color = Color(0xFF071826),
                border = BorderStroke(4.dp, if (vm.state == State.ERROR) Color.Red else Color(0xFF00E5FF))) {
                Box(contentAlignment = Alignment.Center) { Text(vm.state.name) }
            }
            if (vm.error.isNotEmpty()) Text(vm.error, color = Color.Red)
            Button({ mic.launch(Manifest.permission.RECORD_AUDIO) }) { Text("Start conversation") }
            OutlinedButton({ vm.stop() }) { Text("Stop") }
            vm.turns.forEach { (role, text) ->
                Text((if (role == "user") "You: " else "MAYA AI: ") + text, Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
fun Field(vm: VoiceViewModel, name: String, label: String, secret: Boolean) {
    var value by remember { mutableStateOf(vm.store.load(name)) }
    var saved by remember { mutableStateOf(false) }
    OutlinedTextField(value, { value = it; saved = false }, Modifier.fillMaxWidth(),
        label = { Text(label) }, singleLine = true,
        visualTransformation = if (secret) PasswordVisualTransformation()
        else androidx.compose.ui.text.input.VisualTransformation.None)
    Row {
        TextButton({ vm.store.save(name, value); saved = true }) { Text(if (saved) "Saved" else "Save") }
        TextButton({ value = ""; vm.store.save(name, ""); saved = false }) { Text("Delete") }
    }
}
