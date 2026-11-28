package com.example.domain.model

enum class ConnectionTransport(val label: String) {
    WIFI("WI-FI"),
    CELLULAR("CELLULAR"),
    ETHERNET("ETHERNET"),
    VPN("VPN"),
    OTHER("CONNECTED"),
    NONE("OFFLINE"),
}

data class NetworkStatus(
    val isOnline: Boolean = false,
    val transport: ConnectionTransport = ConnectionTransport.NONE,
)

data class BatteryStatus(
    val levelPercent: Int? = null,
    val isCharging: Boolean = false,
)

data class MemoryStatus(
    val usedMb: Long = 0L,
    val totalMb: Long = 0L,
    val usedPercent: Int = 0,
)

data class StorageStatus(
    val usedGb: Float = 0f,
    val totalGb: Float = 0f,
    val usedPercent: Int = 0,
)

data class DeviceTelemetry(
    val network: NetworkStatus = NetworkStatus(),
    val battery: BatteryStatus = BatteryStatus(),
    val memory: MemoryStatus = MemoryStatus(),
    val storage: StorageStatus = StorageStatus(),
    val uptimeFormatted: String = "0m",
    val deviceModel: String = "",
    val androidVersion: String = "",
)
