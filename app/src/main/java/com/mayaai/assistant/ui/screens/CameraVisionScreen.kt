package com.mayaai.assistant.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mayaai.assistant.camera.captureImage
import com.mayaai.assistant.ui.components.GlassCard
import com.mayaai.assistant.ui.components.ScreenScaffold
import com.mayaai.assistant.ui.components.StatusMessage
import com.mayaai.assistant.ui.theme.MayaColors
import com.mayaai.assistant.network.toMayaError
import com.mayaai.assistant.network.MayaError
import com.mayaai.assistant.vision.VisionViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private const val LIVE_INTERVAL_MS = 10_000L

@Composable
fun CameraVisionScreen(onBack: () -> Unit, vm: VisionViewModel = hiltViewModel()) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val ui by vm.ui.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    var hasPermission by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    var permissionDenied by remember { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasPermission = granted
        permissionDenied = !granted
        if (!granted) vm.reportError(MayaError.CameraPermission())
    }

    var cameraReady by remember { mutableStateOf(false) }
    var live by remember { mutableStateOf(false) }
    var speak by remember { mutableStateOf(true) }
    val imageCapture = remember { ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY).build() }
    val executor = remember { ContextCompat.getMainExecutor(context) }
    val previewView = remember { PreviewView(context).apply { scaleType = PreviewView.ScaleType.FILL_CENTER } }

    // The camera is bound only while this screen is on top; leaving unbinds it, so the camera is never silently active.
    DisposableEffect(hasPermission, lifecycleOwner) {
        var provider: ProcessCameraProvider? = null
        if (hasPermission) {
            val future = ProcessCameraProvider.getInstance(context)
            future.addListener({
                try {
                    provider = future.get()
                    val previewUseCase = Preview.Builder().build()
                    previewUseCase.setSurfaceProvider(previewView.surfaceProvider)
                    provider?.unbindAll()
                    provider?.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, previewUseCase, imageCapture)
                    cameraReady = true
                } catch (e: Exception) {
                    cameraReady = false
                    vm.reportError(e.toMayaError())
                }
            }, executor)
        }
        onDispose {
            live = false
            cameraReady = false
            provider?.unbindAll()
            vm.stopSpeaking()
        }
    }

    suspend fun captureAndAnalyze(speakResult: Boolean) {
        try {
            val image = imageCapture.captureImage(executor)
            vm.setImage(image)
            vm.analyze("", speakResult).join()
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            vm.reportError(e.toMayaError())
        }
    }

    // Optional continuous analysis: runs only while the switch is ON and the screen is visible. Never speaks (avoids spam).
    LaunchedEffect(live, cameraReady) {
        if (live && cameraReady) {
            while (isActive) {
                captureAndAnalyze(speakResult = false)
                delay(LIVE_INTERVAL_MS)
            }
        }
    }

    ScreenScaffold(title = "Camera Vision", onBack = onBack) {
        Spacer(Modifier.height(8.dp))
        if (!hasPermission) {
            GlassCard(Modifier.fillMaxWidth()) {
                Text(
                    if (permissionDenied) "Camera permission denied. Enable it in Android Settings > Apps > MAYA AI > Permissions."
                    else "MAYA AI needs the camera permission to see through your camera. It only looks when you open this screen.",
                    color = MayaColors.TextPrimary
                )
                Button(onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }, modifier = Modifier.padding(top = 8.dp)) {
                    Text("Grant camera permission")
                }
            }
        } else {
            GlassCard(Modifier.fillMaxWidth()) {
                AndroidView(
                    modifier = Modifier.fillMaxWidth().height(320.dp),
                    factory = { previewView }
                )
                Text(
                    if (live) "● LIVE ANALYSIS ACTIVE – a frame is sent to Gemini every ${LIVE_INTERVAL_MS / 1000}s" else "Camera preview only – nothing is sent until you press Capture",
                    color = if (live) MayaColors.Warn else MayaColors.TextSecondary,
                    style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 6.dp)
                )
            }
            Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Switch(checked = speak, onCheckedChange = { speak = it })
                Text("  Speak the result (ElevenLabs)", color = MayaColors.TextPrimary)
            }
            Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Switch(checked = live, onCheckedChange = { live = it }, enabled = cameraReady)
                Text("  Continuous analysis (optional)", color = MayaColors.TextPrimary)
            }
            Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Button(
                    onClick = { scope.launch { captureAndAnalyze(speak) } },
                    enabled = cameraReady && !ui.analyzing && !live
                ) { Text("Capture & Analyze") }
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
