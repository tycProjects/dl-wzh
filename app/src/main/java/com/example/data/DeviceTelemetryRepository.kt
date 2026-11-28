package com.example.data

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.SystemClock
import com.example.domain.model.BatteryStatus
import com.example.domain.model.ConnectionTransport
import com.example.domain.model.DeviceTelemetry
import com.example.domain.model.MemoryStatus
import com.example.domain.model.NetworkStatus
import com.example.domain.model.StorageStatus
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlin.math.roundToInt

interface DeviceTelemetryRepository {
    fun observeTelemetry(): Flow<DeviceTelemetry>
    fun readSnapshot(): DeviceTelemetry
}

class AndroidDeviceTelemetryRepository(
    private val context: Context,
) : DeviceTelemetryRepository {

    private val connectivityManager: ConnectivityManager? =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

    private val activityManager: ActivityManager? =
        context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager

    override fun observeTelemetry(): Flow<DeviceTelemetry> {
        val networkFlow = observeNetworkStatus()
        val tickerFlow = flow {
            while (true) {
                emit(Unit)
                delay(5_000L)
            }
        }
        return combine(networkFlow, tickerFlow) { network, _ ->
            readSnapshot(networkOverride = network)
        }
    }

    override fun readSnapshot(): DeviceTelemetry = readSnapshot(networkOverride = readNetworkStatus())

    private fun readSnapshot(networkOverride: NetworkStatus): DeviceTelemetry {
        return DeviceTelemetry(
            network = networkOverride,
            battery = readBatteryStatus(),
            memory = readMemoryStatus(),
            storage = readStorageStatus(),
            uptimeFormatted = formatUptime(SystemClock.elapsedRealtime()),
            deviceModel = buildDeviceModelLabel(),
            androidVersion = "Android ${Build.VERSION.RELEASE ?: "Unknown"}",
        )
    }

    private fun observeNetworkStatus(): Flow<NetworkStatus> = callbackFlow {
        trySend(readNetworkStatus())
        val cm = connectivityManager
        if (cm == null) {
            awaitClose { }
            return@callbackFlow
        }

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                trySend(readNetworkStatus())
            }

            override fun onLost(network: Network) {
                trySend(readNetworkStatus())
            }

            override fun onCapabilitiesChanged(
                network: Network,
                networkCapabilities: NetworkCapabilities,
            ) {
                trySend(mapCapabilities(networkCapabilities))
            }
        }

        runCatching { cm.registerDefaultNetworkCallback(callback) }
        awaitClose {
            runCatching { cm.unregisterNetworkCallback(callback) }
        }
    }

    private fun readNetworkStatus(): NetworkStatus {
        val cm = connectivityManager ?: return NetworkStatus()
        val activeNetwork = cm.activeNetwork ?: return NetworkStatus()
        val capabilities = cm.getNetworkCapabilities(activeNetwork) ?: return NetworkStatus()
        return mapCapabilities(capabilities)
    }

    private fun mapCapabilities(capabilities: NetworkCapabilities): NetworkStatus {
        val hasInternet = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        if (!hasInternet) {
            return NetworkStatus(isOnline = false, transport = ConnectionTransport.NONE)
        }
        val transport = when {
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> ConnectionTransport.WIFI
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> ConnectionTransport.CELLULAR
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> ConnectionTransport.ETHERNET
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> ConnectionTransport.VPN
            else -> ConnectionTransport.OTHER
        }
        return NetworkStatus(isOnline = true, transport = transport)
    }

    private fun readBatteryStatus(): BatteryStatus {
        val batteryIntent = runCatching {
            context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull() ?: return BatteryStatus()

        val level = batteryIntent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = batteryIntent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        val percent = if (level >= 0 && scale > 0) {
            ((level.toFloat() / scale.toFloat()) * 100f).roundToInt().coerceIn(0, 100)
        } else {
            null
        }
        val status = batteryIntent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL

        return BatteryStatus(levelPercent = percent, isCharging = isCharging)
    }

    private fun readMemoryStatus(): MemoryStatus {
        val am = activityManager ?: return MemoryStatus()
        val info = ActivityManager.MemoryInfo()
        am.getMemoryInfo(info)
        if (info.totalMem <= 0L) return MemoryStatus()

        val totalMb = info.totalMem / (1024L * 1024L)
        val availMb = info.availMem / (1024L * 1024L)
        val usedMb = (totalMb - availMb).coerceAtLeast(0L)
        val percent = ((usedMb.toFloat() / totalMb.toFloat()) * 100f).roundToInt().coerceIn(0, 100)
        return MemoryStatus(usedMb = usedMb, totalMb = totalMb, usedPercent = percent)
    }

    private fun readStorageStatus(): StorageStatus {
        return runCatching {
            val stat = StatFs(Environment.getDataDirectory().path)
            val totalBytes = stat.totalBytes
            val availBytes = stat.availableBytes
            if (totalBytes <= 0L) return StorageStatus()

            val bytesPerGb = 1024f * 1024f * 1024f
            val totalGb = totalBytes / bytesPerGb
            val usedBytes = (totalBytes - availBytes).coerceAtLeast(0L)
            val usedGb = usedBytes / bytesPerGb
            val percent = ((usedBytes.toFloat() / totalBytes.toFloat()) * 100f).roundToInt().coerceIn(0, 100)
            StorageStatus(usedGb = usedGb, totalGb = totalGb, usedPercent = percent)
        }.getOrDefault(StorageStatus())
    }

    private fun buildDeviceModelLabel(): String {
        val manufacturer = Build.MANUFACTURER?.trim().orEmpty()
        val model = Build.MODEL?.trim().orEmpty()
        return when {
            model.isEmpty() -> "Android Device"
            manufacturer.isEmpty() -> model
            model.startsWith(manufacturer, ignoreCase = true) -> model
            else -> "$manufacturer $model"
        }
    }

    private fun formatUptime(elapsedMillis: Long): String {
        val totalMinutes = (elapsedMillis / 60_000L).coerceAtLeast(0L)
        val days = totalMinutes / (60L * 24L)
        val hours = (totalMinutes % (60L * 24L)) / 60L
        val minutes = totalMinutes % 60L
        return when {
            days > 0 -> "${days}d ${hours}h"
            hours > 0 -> "${hours}h ${minutes}m"
            else -> "${minutes}m"
        }
    }
}
