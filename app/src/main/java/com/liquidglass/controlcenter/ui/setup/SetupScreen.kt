package com.liquidglass.controlcenter.ui.setup

import android.app.NotificationManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.liquidglass.controlcenter.data.PrefsManager
import com.liquidglass.controlcenter.data.ShadeStyle
import com.liquidglass.controlcenter.services.ControlCenterAccessibilityService
import com.liquidglass.controlcenter.services.GlassNotificationListener
import com.liquidglass.controlcenter.services.OverlayMode
import com.liquidglass.controlcenter.services.OverlayWindowController
import com.liquidglass.controlcenter.ui.theme.GlassColors
import com.liquidglass.controlcenter.ui.theme.liquidGlass

@Composable
fun SetupScreen(refreshTick: Int) {
    val context = LocalContext.current
    val settings by PrefsManager.settings.collectAsState()
    val notifConnected by GlassNotificationListener.isConnected.collectAsState()

    val hasOverlay = rememberPermissionCheck(refreshTick) { Settings.canDrawOverlays(context) }
    val hasWriteSettings = rememberPermissionCheck(refreshTick) { Settings.System.canWrite(context) }
    val hasDndPolicy = rememberPermissionCheck(refreshTick) {
        (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
            .isNotificationPolicyAccessGranted
    }
    val hasAccessibility = rememberPermissionCheck(refreshTick) {
        ControlCenterAccessibilityService.isRunning
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF0A1224),
                        Color(0xFF0F172A),
                        Color(0xFF090D16)
                    )
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Liquid Glass",
                color = Color.White,
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Switch between iOS Liquid Glass and Material 3 Expressive (M3E) Control Center & Notification Shade.",
                color = Color.White.copy(alpha = 0.72f),
                fontSize = 14.sp
            )

            // Shade Style Toggle (Liquid Glass vs M3E)
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = settings.shadeStyle == ShadeStyle.LIQUID_GLASS,
                    onClick = {
                        PrefsManager.update(context) { it.copy(shadeStyle = ShadeStyle.LIQUID_GLASS) }
                    },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
                ) {
                    Text("Liquid Glass")
                }
                SegmentedButton(
                    selected = settings.shadeStyle == ShadeStyle.MATERIAL_3_EXPRESSIVE,
                    onClick = {
                        PrefsManager.update(context) {
                            it.copy(shadeStyle = ShadeStyle.MATERIAL_3_EXPRESSIVE)
                        }
                    },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
                ) {
                    Text("M3E Expressive")
                }
            }

            // Quick Preview Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = {
                        if (hasOverlay || hasAccessibility) {
                            OverlayWindowController.show(context, OverlayMode.CONTROL_CENTER)
                        } else {
                            openOverlayPermission(context)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GlassColors.AccentBlue),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Control Center")
                }

                FilledTonalButton(
                    onClick = {
                        if (hasOverlay || hasAccessibility) {
                            OverlayWindowController.show(context, OverlayMode.NOTIFICATIONS)
                        } else {
                            openOverlayPermission(context)
                        }
                    },
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Notifications,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Notifications")
                }
            }

            // Permissions Section
            Text(
                text = "System Permissions",
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(
                        shape = RoundedCornerShape(24.dp),
                        opacity = 0.14f,
                        specularHighlight = true
                    )
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                PermissionRow(
                    title = "Display Over Other Apps",
                    subtitle = "Required to show the Control & Notification overlay",
                    granted = hasOverlay,
                    onGrant = { openOverlayPermission(context) }
                )
                PermissionRow(
                    title = "Edge Swipe Triggers (Accessibility)",
                    subtitle = "Top-left = Notifications, Top-right = Control Center",
                    granted = hasAccessibility,
                    onGrant = {
                        context.startActivity(
                            Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }
                )
                PermissionRow(
                    title = "Notification & Media Access",
                    subtitle = "Shows live notifications & Now Playing controls",
                    granted = notifConnected,
                    onGrant = {
                        context.startActivity(
                            Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }
                )
                PermissionRow(
                    title = "Modify System Settings",
                    subtitle = "Allows direct brightness & auto-rotate control",
                    granted = hasWriteSettings,
                    onGrant = {
                        context.startActivity(
                            Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS).apply {
                                data = Uri.parse("package:${context.packageName}")
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                        )
                    }
                )
                PermissionRow(
                    title = "Do Not Disturb Access",
                    subtitle = "Allows toggling Focus / DND & Ringer mode",
                    granted = hasDndPolicy,
                    onGrant = {
                        context.startActivity(
                            Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }
                )
            }

            // Customization Section
            Text(
                text = "Style & Gesture Tuning",
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(
                        shape = RoundedCornerShape(24.dp),
                        opacity = 0.14f,
                        specularHighlight = true
                    )
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (settings.shadeStyle == ShadeStyle.LIQUID_GLASS) {
                    Text(
                        text = "Edge Warp (Refraction): ${settings.refractionStrength.toInt()}px",
                        color = Color.White,
                        fontSize = 14.sp
                    )
                    Slider(
                        value = settings.refractionStrength,
                        onValueChange = { value ->
                            PrefsManager.update(context) { it.copy(refractionStrength = value) }
                        },
                        valueRange = 0f..50f,
                        colors = SliderDefaults.colors(
                            thumbColor = Color.White,
                            activeTrackColor = GlassColors.AccentTeal
                        )
                    )

                    Text(
                        text = "Backdrop Blur Radius: ${settings.blurRadius}px",
                        color = Color.White,
                        fontSize = 14.sp
                    )
                    Slider(
                        value = settings.blurRadius.toFloat(),
                        onValueChange = { value ->
                            PrefsManager.update(context) { it.copy(blurRadius = value.toInt()) }
                        },
                        valueRange = 0f..120f,
                        colors = SliderDefaults.colors(
                            thumbColor = Color.White,
                            activeTrackColor = GlassColors.AccentBlue
                        )
                    )

                    Text(
                        text = "Glass Opacity: ${(settings.glassOpacity * 100).toInt()}%",
                        color = Color.White,
                        fontSize = 14.sp
                    )
                    Slider(
                        value = settings.glassOpacity,
                        onValueChange = { value ->
                            PrefsManager.update(context) { it.copy(glassOpacity = value) }
                        },
                        valueRange = 0.08f..0.45f,
                        colors = SliderDefaults.colors(
                            thumbColor = Color.White,
                            activeTrackColor = GlassColors.AccentTeal
                        )
                    )

                    SettingSwitchRow(
                        title = "Specular Rim Highlights",
                        checked = settings.specularHighlight,
                        onCheckedChange = { checked ->
                            PrefsManager.update(context) { it.copy(specularHighlight = checked) }
                        }
                    )
                }

                Text(
                    text = "Top Edge Trigger Height: ${settings.triggerHeightDp}dp",
                    color = Color.White,
                    fontSize = 14.sp
                )
                Slider(
                    value = settings.triggerHeightDp.toFloat(),
                    onValueChange = { value ->
                        PrefsManager.update(context) { it.copy(triggerHeightDp = value.toInt()) }
                    },
                    valueRange = 24f..64f,
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = GlassColors.AccentPurple
                    )
                )

                SettingSwitchRow(
                    title = "Top-Edge Swipe Triggers",
                    checked = settings.edgeTriggerEnabled,
                    onCheckedChange = { checked ->
                        PrefsManager.update(context) { it.copy(edgeTriggerEnabled = checked) }
                    }
                )
                SettingSwitchRow(
                    title = "Haptic Feedback",
                    checked = settings.hapticFeedback,
                    onCheckedChange = { checked ->
                        PrefsManager.update(context) { it.copy(hapticFeedback = checked) }
                    }
                )
            }

            // Optional ADB Secure Settings Guide
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(
                        shape = RoundedCornerShape(24.dp),
                        opacity = 0.12f,
                        specularHighlight = true
                    )
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Optional: Deeper System Access (ADB)",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Android restricts background apps from toggling Mobile Data or Location directly. Run this via ADB on PC/Shizuku to unlock WRITE_SECURE_SETTINGS:",
                    color = Color.White.copy(alpha = 0.72f),
                    fontSize = 12.sp
                )
                val adbCommand = "adb shell pm grant ${context.packageName} android.permission.WRITE_SECURE_SETTINGS"
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = adbCommand,
                        color = GlassColors.AccentTeal,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = {
                            val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cb.setPrimaryClip(ClipData.newPlainText("ADB Command", adbCommand))
                            Toast.makeText(context, "Copied ADB command", Toast.LENGTH_SHORT).show()
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = "Copy",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun rememberPermissionCheck(tick: Int, check: () -> Boolean): Boolean {
    return check()
}

@Composable
private fun PermissionRow(
    title: String,
    subtitle: String,
    granted: Boolean,
    onGrant: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = if (granted) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
            contentDescription = null,
            tint = if (granted) GlassColors.AccentGreen else Color.White.copy(alpha = 0.45f),
            modifier = Modifier.size(22.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = subtitle,
                color = Color.White.copy(alpha = 0.65f),
                fontSize = 12.sp
            )
        }
        if (!granted) {
            FilledTonalButton(
                onClick = onGrant,
                shape = CircleShape
            ) {
                Text("Grant", fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            color = Color.White,
            fontSize = 14.sp
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}

private fun openOverlayPermission(context: Context) {
    context.startActivity(
        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    )
}
