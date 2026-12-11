package com.liquidglass.controlcenter.ui.overlay

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AirplanemodeActive
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Screenshot
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.liquidglass.controlcenter.data.GlassSettings
import com.liquidglass.controlcenter.data.ShadeStyle
import com.liquidglass.controlcenter.services.ControlCenterAccessibilityService
import com.liquidglass.controlcenter.services.GlassNotificationListener
import com.liquidglass.controlcenter.services.MediaPlaybackInfo
import com.liquidglass.controlcenter.system.RingerState
import com.liquidglass.controlcenter.system.SystemController
import com.liquidglass.controlcenter.system.SystemState
import com.liquidglass.controlcenter.ui.components.GlassModeSwitcher
import com.liquidglass.controlcenter.ui.components.GlassTileButton
import com.liquidglass.controlcenter.ui.components.GlassVerticalSlider
import com.liquidglass.controlcenter.ui.components.M3EColors
import com.liquidglass.controlcenter.ui.components.shadeSurface
import com.liquidglass.controlcenter.ui.theme.GlassColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ControlCenterSheet(
    state: SystemState,
    mediaInfo: MediaPlaybackInfo,
    settings: GlassSettings,
    controller: SystemController,
    onSwitchToNotifications: () -> Unit,
    onDismiss: () -> Unit
) {
    val timeString = remember {
        SimpleDateFormat("h:mm", Locale.getDefault()).format(Date())
    }
    val dateString = remember {
        SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(Date())
    }
    val cardCorner = if (settings.shadeStyle == ShadeStyle.MATERIAL_3_EXPRESSIVE) 32.dp else 28.dp

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 18.dp, vertical = 12.dp)
            .verticalScroll(rememberScrollState())
            .pointerInput(Unit) {
                detectTapGestures { /* Consume taps inside sheet */ }
            },
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Top Header: Mode Switcher + Status Pills
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = timeString,
                    color = Color.White,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = dateString,
                    color = Color.White.copy(alpha = 0.72f),
                    fontSize = 12.sp
                )
            }

            GlassModeSwitcher(
                isControlCenter = true,
                onSelectControlCenter = {},
                onSelectNotifications = onSwitchToNotifications,
                settings = settings
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .shadeSurface(shape = CircleShape, settings = settings)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = if (state.isCharging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryStd,
                        contentDescription = "Battery",
                        tint = if (state.isCharging) GlassColors.AccentGreen else Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "${state.batteryLevel}%",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .shadeSurface(shape = CircleShape, settings = settings)
                        .clickable { onDismiss() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        // Row 1: Connectivity Cluster (Left) + Now Playing Media Card (Right)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            ConnectivityClusterCard(
                state = state,
                settings = settings,
                controller = controller,
                onDismiss = onDismiss,
                modifier = Modifier.weight(1f)
            )

            NowPlayingGlassCard(
                mediaInfo = mediaInfo,
                settings = settings,
                onOpenApp = {
                    GlassNotificationListener.openMediaApp()
                    onDismiss()
                },
                modifier = Modifier.weight(1f)
            )
        }

        // Row 2: 2x2 Quick Action Grid (Left) + Dual Vertical Sliders (Right)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .shadeSurface(shape = RoundedCornerShape(cardCorner), settings = settings)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    GlassTileButton(
                        icon = Icons.Rounded.FlashlightOn,
                        label = "Torch",
                        isActive = state.flashlightOn,
                        activeColor = GlassColors.AccentOrange,
                        settings = settings,
                        onClick = { controller.toggleFlashlight() }
                    )
                    GlassTileButton(
                        icon = Icons.Rounded.DoNotDisturbOn,
                        label = "Focus",
                        isActive = state.dndEnabled,
                        activeColor = GlassColors.AccentPurple,
                        settings = settings,
                        onClick = { controller.toggleDnd() }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    GlassTileButton(
                        icon = Icons.Rounded.ScreenRotation,
                        label = "Rotate",
                        isActive = state.autoRotate,
                        activeColor = GlassColors.AccentBlue,
                        settings = settings,
                        onClick = { controller.toggleAutoRotate() }
                    )
                    GlassTileButton(
                        icon = Icons.Rounded.DarkMode,
                        label = "Dark",
                        isActive = state.darkMode,
                        activeColor = GlassColors.AccentPurple,
                        settings = settings,
                        onClick = {
                            controller.openDisplaySettings()
                            onDismiss()
                        }
                    )
                }
            }

            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                GlassVerticalSlider(
                    value = state.brightness / 255f,
                    onValueChange = { fraction ->
                        controller.setBrightness((fraction * 255).toInt())
                    },
                    icon = if (state.autoBrightness) Icons.Rounded.BrightnessAuto else Icons.Rounded.BrightnessHigh,
                    label = "Brightness",
                    settings = settings,
                    accentColor = Color.White,
                    onIconClick = { controller.toggleAutoBrightness() },
                    modifier = Modifier.weight(1f)
                )

                GlassVerticalSlider(
                    value = state.mediaVolume.toFloat() / state.maxVolume.coerceAtLeast(1),
                    onValueChange = { fraction ->
                        controller.setMediaVolume((fraction * state.maxVolume).toInt())
                    },
                    icon = if (state.mediaVolume == 0) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                    label = "Volume",
                    settings = settings,
                    accentColor = GlassColors.AccentTeal,
                    onIconClick = {
                        controller.setMediaVolume(if (state.mediaVolume == 0) state.maxVolume / 2 else 0)
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Row 3: Utility Action Tiles
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .shadeSurface(shape = RoundedCornerShape(cardCorner), settings = settings)
                .padding(vertical = 16.dp, horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                val (ringerIcon, ringerLabel, ringerActive) = when (state.ringerState) {
                    RingerState.NORMAL -> Triple(Icons.Rounded.NotificationsActive, "Ring", true)
                    RingerState.VIBRATE -> Triple(Icons.Rounded.Vibration, "Vibrate", true)
                    RingerState.SILENT -> Triple(Icons.Rounded.NotificationsOff, "Silent", false)
                }
                GlassTileButton(
                    icon = ringerIcon,
                    label = ringerLabel,
                    isActive = ringerActive,
                    activeColor = GlassColors.AccentBlue,
                    settings = settings,
                    onClick = { controller.cycleRingerMode() }
                )
                GlassTileButton(
                    icon = Icons.Rounded.Screenshot,
                    label = "Capture",
                    isActive = false,
                    activeColor = GlassColors.AccentTeal,
                    settings = settings,
                    onClick = {
                        onDismiss()
                        ControlCenterAccessibilityService.takeScreenshot()
                    }
                )
                GlassTileButton(
                    icon = Icons.Rounded.LocationOn,
                    label = "Location",
                    isActive = state.locationEnabled,
                    activeColor = GlassColors.AccentGreen,
                    settings = settings,
                    onClick = {
                        controller.openLocationSettings()
                        onDismiss()
                    }
                )
                GlassTileButton(
                    icon = Icons.Rounded.BatterySaver,
                    label = "Battery",
                    isActive = state.powerSaveMode,
                    activeColor = GlassColors.AccentOrange,
                    settings = settings,
                    onClick = {
                        controller.openBatterySaverSettings()
                        onDismiss()
                    }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                GlassTileButton(
                    icon = Icons.Rounded.Lock,
                    label = "Lock",
                    isActive = false,
                    activeColor = GlassColors.AccentBlue,
                    settings = settings,
                    onClick = {
                        onDismiss()
                        ControlCenterAccessibilityService.lockScreen()
                    }
                )
                GlassTileButton(
                    icon = Icons.Rounded.PowerSettingsNew,
                    label = "Power",
                    isActive = false,
                    activeColor = GlassColors.AccentRed,
                    settings = settings,
                    onClick = {
                        onDismiss()
                        ControlCenterAccessibilityService.openPowerDialog()
                    }
                )
            }
        }

        // Bottom Grabber Pill
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp, bottom = 12.dp)
                .clickable { onDismiss() },
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .width(48.dp)
                    .height(5.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.48f))
            )
        }
    }
}

@Composable
private fun ConnectivityClusterCard(
    state: SystemState,
    settings: GlassSettings,
    controller: SystemController,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val corner = if (settings.shadeStyle == ShadeStyle.MATERIAL_3_EXPRESSIVE) 32.dp else 28.dp
    Column(
        modifier = modifier
            .height(172.dp)
            .shadeSurface(shape = RoundedCornerShape(corner), settings = settings)
            .padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            ConnectivityCircle(
                icon = Icons.Rounded.AirplanemodeActive,
                active = state.airplaneMode,
                activeColor = GlassColors.AccentOrange,
                settings = settings,
                onClick = {
                    controller.openAirplaneSettings()
                    onDismiss()
                }
            )
            ConnectivityCircle(
                icon = Icons.Rounded.SignalCellularAlt,
                active = state.mobileDataEnabled,
                activeColor = GlassColors.AccentGreen,
                settings = settings,
                onClick = {
                    controller.openInternetPanel()
                    onDismiss()
                }
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            ConnectivityCircle(
                icon = Icons.Rounded.Wifi,
                active = state.wifiEnabled,
                activeColor = GlassColors.AccentBlue,
                settings = settings,
                onClick = {
                    controller.openWifiPanel()
                    onDismiss()
                }
            )
            ConnectivityCircle(
                icon = Icons.Rounded.Bluetooth,
                active = state.bluetoothEnabled,
                activeColor = GlassColors.AccentBlue,
                settings = settings,
                onClick = {
                    controller.openBluetoothSettings()
                    onDismiss()
                }
            )
        }
    }
}

@Composable
private fun ConnectivityCircle(
    icon: ImageVector,
    active: Boolean,
    activeColor: Color,
    settings: GlassSettings,
    onClick: () -> Unit
) {
    val isM3E = settings.shadeStyle == ShadeStyle.MATERIAL_3_EXPRESSIVE
    val shape = if (isM3E && active) RoundedCornerShape(16.dp) else CircleShape
    val m3eFill = if (active) activeColor else M3EColors.SurfaceContainerHigh
    Box(
        modifier = Modifier
            .size(56.dp)
            .then(
                if (isM3E) {
                    Modifier.clip(shape).background(m3eFill, shape)
                } else {
                    Modifier.shadeSurface(
                        shape = shape,
                        settings = settings,
                        activeGlow = if (active) activeColor else null
                    )
                }
            )
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(24.dp)
        )
    }
}

@Composable
private fun NowPlayingGlassCard(
    mediaInfo: MediaPlaybackInfo,
    settings: GlassSettings,
    onOpenApp: () -> Unit,
    modifier: Modifier = Modifier
) {
    val corner = if (settings.shadeStyle == ShadeStyle.MATERIAL_3_EXPRESSIVE) 32.dp else 28.dp
    Column(
        modifier = modifier
            .height(172.dp)
            .shadeSurface(shape = RoundedCornerShape(corner), settings = settings)
            .clickable { onOpenApp() }
            .padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                val art = mediaInfo.albumArt
                if (art != null) {
                    Image(
                        bitmap = art.asImageBitmap(),
                        contentDescription = "Album art",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = mediaInfo.title,
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = mediaInfo.artist,
                    color = Color.White.copy(alpha = 0.65f),
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.SkipPrevious,
                contentDescription = "Previous",
                tint = Color.White,
                modifier = Modifier
                    .size(28.dp)
                    .clickable { GlassNotificationListener.skipPrevious() }
            )
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.22f))
                    .clickable { GlassNotificationListener.togglePlayPause() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (mediaInfo.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = "Play or Pause",
                    tint = Color.White,
                    modifier = Modifier.size(26.dp)
                )
            }
            Icon(
                imageVector = Icons.Rounded.SkipNext,
                contentDescription = "Next",
                tint = Color.White,
                modifier = Modifier
                    .size(28.dp)
                    .clickable { GlassNotificationListener.skipNext() }
            )
        }
    }
}
