package com.mayaai.assistant.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.mayaai.assistant.ui.components.GlassCard
import com.mayaai.assistant.ui.components.ScreenScaffold
import com.mayaai.assistant.ui.theme.MayaColors

private data class PermissionInfo(val permission: String, val title: String, val why: String)

@Composable
fun PermissionsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var refresh by remember { mutableIntStateOf(0) }

    // Re-check when returning from system settings.
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) refresh++ }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { refresh++ }

    val items = buildList {
        add(PermissionInfo(Manifest.permission.RECORD_AUDIO, "Microphone", "Voice conversation. Only used while the app is open and you started listening."))
        add(PermissionInfo(Manifest.permission.CAMERA, "Camera", "Camera Vision. Only used while that screen is open."))
        add(PermissionInfo(Manifest.permission.READ_CONTACTS, "Contacts", "Find a contact by name for call / WhatsApp commands. Nothing is uploaded except what you ask Gemini."))
        add(PermissionInfo(Manifest.permission.CALL_PHONE, "Phone calls", "Not required: MAYA AI opens the dialer with the number ready and you press call."))
        if (Build.VERSION.SDK_INT >= 33) add(PermissionInfo(Manifest.permission.POST_NOTIFICATIONS, "Notifications", "Reserved for optional alerts. Not needed for core features."))
    }

    ScreenScaffold(title = "App Permissions", onBack = onBack) {
        Spacer(Modifier.height(8.dp))
        key(refresh) {
            items.forEach { info ->
                val granted = ContextCompat.checkSelfPermission(context, info.permission) == android.content.pm.PackageManager.PERMISSION_GRANTED
                GlassCard(Modifier.fillMaxWidth().padding(bottom = 10.dp), accent = if (granted) MayaColors.Ok else MayaColors.Warn) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(info.title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, color = MayaColors.TextPrimary)
                        Text(if (granted) "GRANTED" else "NOT GRANTED", color = if (granted) MayaColors.Ok else MayaColors.Warn, style = MaterialTheme.typography.labelMedium)
                    }
                    Text(info.why, color = MayaColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
                    if (!granted) Button(onClick = { launcher.launch(info.permission) }, modifier = Modifier.padding(top = 6.dp)) { Text("Request") }
                }
            }
        }
        OutlinedButton(
            onClick = {
                context.startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Open Android app settings") }

        Spacer(Modifier.height(12.dp))
        GlassCard(Modifier.fillMaxWidth(), accent = MayaColors.Purple) {
            Text("Android limitations", style = MaterialTheme.typography.titleMedium, color = MayaColors.Purple)
            Text(
                "• Listening works only while MAYA AI is on screen. Android blocks background microphone use without a foreground " +
                    "service, and there is no background wake-word detection in this version.\n" +
                    "• Incoming calls cannot be answered by an app unless it is the default phone app; MAYA AI does not take that role.\n" +
                    "• WhatsApp: MAYA AI opens the chat with your message prepared. You must press Send yourself.\n" +
                    "• YouTube: MAYA AI opens search results; it does not auto-play a video.",
                color = MayaColors.TextSecondary, style = MaterialTheme.typography.bodySmall
            )
        }
        Spacer(Modifier.height(24.dp))
    }
}
