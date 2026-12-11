package com.liquidglass.controlcenter.system

import android.Manifest
import android.app.NotificationManager
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.location.LocationManager
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class RingerState { NORMAL, VIBRATE, SILENT }

data class SystemState(
    val wifiEnabled: Boolean = false,
    val wifiLabel: String = "Wi-Fi",
    val bluetoothEnabled: Boolean = false,
    val mobileDataEnabled: Boolean = false,
    val airplaneMode: Boolean = false,
    val flashlightOn: Boolean = false,
    val dndEnabled: Boolean = false,
    val ringerState: RingerState = RingerState.NORMAL,
    val autoRotate: Boolean = false,
    val darkMode: Boolean = false,
    val powerSaveMode: Boolean = false,
    val locationEnabled: Boolean = false,
    val brightness: Int = 128,
    val autoBrightness: Boolean = false,
    val mediaVolume: Int = 7,
    val maxVolume: Int = 15,
    val batteryLevel: Int = 100,
    val isCharging: Boolean = false
)

class SystemController(private val context: Context) {

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
    private val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    private val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    private val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    private val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
    private val bluetoothAdapter: BluetoothAdapter? =
        (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter

    private val _state = MutableStateFlow(SystemState())
    val state: StateFlow<SystemState> = _state.asStateFlow()

    private var torchCameraId: String? = null
    private var isTorchOn: Boolean = false

    private val torchCallback = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            if (cameraId == torchCameraId) {
                isTorchOn = enabled
                _state.value = _state.value.copy(flashlightOn = enabled)
            }
        }
    }

    init {
        findTorchCamera()
        try {
            cameraManager.registerTorchCallback(torchCallback, null)
        } catch (_: Exception) {
        }
        refresh()
    }

    fun release() {
        try {
            cameraManager.unregisterTorchCallback(torchCallback)
        } catch (_: Exception) {
        }
    }

    private fun findTorchCamera() {
        try {
            for (id in cameraManager.cameraIdList) {
                val chars = cameraManager.getCameraCharacteristics(id)
                val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val facing = chars.get(CameraCharacteristics.LENS_FACING)
                if (hasFlash && facing == CameraCharacteristics.LENS_FACING_BACK) {
                    torchCameraId = id
                    return
                }
            }
        } catch (_: Exception) {
        }
    }

    fun refresh() {
        val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)

        val brightness = try {
            Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128)
        } catch (_: Exception) {
            128
        }

        val autoBrightness = try {
            Settings.System.getInt(
                context.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS_MODE,
                Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
            ) == Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
        } catch (_: Exception) {
            false
        }

        val autoRotate = try {
            Settings.System.getInt(context.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 0) == 1
        } catch (_: Exception) {
            false
        }

        val airplane = try {
            Settings.Global.getInt(context.contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) == 1
        } catch (_: Exception) {
            false
        }

        val dnd = notificationManager.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL

        val ringer = when (audioManager.ringerMode) {
            AudioManager.RINGER_MODE_VIBRATE -> RingerState.VIBRATE
            AudioManager.RINGER_MODE_SILENT -> RingerState.SILENT
            else -> RingerState.NORMAL
        }

        val nightFlags = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        val darkMode = nightFlags == Configuration.UI_MODE_NIGHT_YES

        val wifiEnabled = try {
            wifiManager.isWifiEnabled
        } catch (_: Exception) {
            false
        }

        val wifiLabel = resolveWifiLabel(wifiEnabled)

        val btEnabled = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
            ) {
                bluetoothAdapter?.isEnabled == true
            } else {
                bluetoothAdapter?.isEnabled == true
            }
        } catch (_: Exception) {
            false
        }

        val mobileData = try {
            Settings.Global.getInt(context.contentResolver, "mobile_data", 0) == 1
        } catch (_: Exception) {
            false
        }

        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val batteryPct = if (level >= 0 && scale > 0) (level * 100) / scale else 100
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL

        _state.value = SystemState(
            wifiEnabled = wifiEnabled,
            wifiLabel = wifiLabel,
            bluetoothEnabled = btEnabled,
            mobileDataEnabled = mobileData,
            airplaneMode = airplane,
            flashlightOn = isTorchOn,
            dndEnabled = dnd,
            ringerState = ringer,
            autoRotate = autoRotate,
            darkMode = darkMode,
            powerSaveMode = powerManager.isPowerSaveMode,
            locationEnabled = locationManager.isLocationEnabled,
            brightness = brightness,
            autoBrightness = autoBrightness,
            mediaVolume = curVol,
            maxVolume = maxVol,
            batteryLevel = batteryPct,
            isCharging = isCharging
        )
    }

    private fun resolveWifiLabel(wifiEnabled: Boolean): String {
        if (!wifiEnabled) return "Off"
        val activeNetwork = connectivityManager.activeNetwork ?: return "On"
        val caps = connectivityManager.getNetworkCapabilities(activeNetwork) ?: return "On"
        if (!caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) return "On"
        return "Connected"
    }

    fun setBrightness(value: Int) {
        val clamped = value.coerceIn(1, 255)
        if (!Settings.System.canWrite(context)) {
            openWriteSettings()
            return
        }
        try {
            Settings.System.putInt(
                context.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS_MODE,
                Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
            )
            Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, clamped)
            _state.value = _state.value.copy(brightness = clamped, autoBrightness = false)
        } catch (_: Exception) {
        }
    }

    fun toggleAutoBrightness() {
        if (!Settings.System.canWrite(context)) {
            openWriteSettings()
            return
        }
        val next = !_state.value.autoBrightness
        try {
            Settings.System.putInt(
                context.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS_MODE,
                if (next) Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
                else Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
            )
            _state.value = _state.value.copy(autoBrightness = next)
        } catch (_: Exception) {
        }
    }

    fun setMediaVolume(value: Int) {
        val clamped = value.coerceIn(0, _state.value.maxVolume)
        try {
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, clamped, 0)
            _state.value = _state.value.copy(mediaVolume = clamped)
        } catch (_: Exception) {
        }
    }

    fun toggleFlashlight() {
        val id = torchCameraId ?: return
        try {
            val next = !isTorchOn
            cameraManager.setTorchMode(id, next)
            isTorchOn = next
            _state.value = _state.value.copy(flashlightOn = next)
        } catch (_: Exception) {
        }
    }

    fun toggleAutoRotate() {
        if (!Settings.System.canWrite(context)) {
            openWriteSettings()
            return
        }
        val next = !_state.value.autoRotate
        try {
            Settings.System.putInt(
                context.contentResolver,
                Settings.System.ACCELEROMETER_ROTATION,
                if (next) 1 else 0
            )
            _state.value = _state.value.copy(autoRotate = next)
        } catch (_: Exception) {
        }
    }

    fun toggleDnd() {
        if (!notificationManager.isNotificationPolicyAccessGranted) {
            launchSettings(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
            return
        }
        val next = !_state.value.dndEnabled
        try {
            notificationManager.setInterruptionFilter(
                if (next) NotificationManager.INTERRUPTION_FILTER_PRIORITY
                else NotificationManager.INTERRUPTION_FILTER_ALL
            )
            _state.value = _state.value.copy(dndEnabled = next)
        } catch (_: Exception) {
        }
    }

    fun cycleRingerMode() {
        if (!notificationManager.isNotificationPolicyAccessGranted) {
            launchSettings(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
            return
        }
        val nextMode = when (_state.value.ringerState) {
            RingerState.NORMAL -> AudioManager.RINGER_MODE_VIBRATE
            RingerState.VIBRATE -> AudioManager.RINGER_MODE_SILENT
            RingerState.SILENT -> AudioManager.RINGER_MODE_NORMAL
        }
        try {
            audioManager.ringerMode = nextMode
            refresh()
        } catch (_: Exception) {
        }
    }

    fun openWifiPanel() {
        launchSettings(Settings.Panel.ACTION_WIFI)
    }

    fun openInternetPanel() {
        launchSettings(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)
    }

    fun openBluetoothSettings() {
        launchSettings(Settings.ACTION_BLUETOOTH_SETTINGS)
    }

    fun openAirplaneSettings() {
        launchSettings(Settings.ACTION_AIRPLANE_MODE_SETTINGS)
    }

    fun openLocationSettings() {
        launchSettings(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
    }

    fun openDisplaySettings() {
        launchSettings(Settings.ACTION_DISPLAY_SETTINGS)
    }

    fun openBatterySaverSettings() {
        launchSettings(Settings.ACTION_BATTERY_SAVER_SETTINGS)
    }

    fun openWriteSettings() {
        val intent = Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS).apply {
            data = android.net.Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    private fun launchSettings(action: String) {
        try {
            val intent = Intent(action).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
        }
    }
}
