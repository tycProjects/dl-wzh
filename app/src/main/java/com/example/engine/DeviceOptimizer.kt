package com.example.engine

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.StatFs

enum class OptimizationTier(val label: String) {
    TURBO("Performa Tinggi"),
    BALANCED("Seimbang"),
    MEMORY_SAVER("Hemat RAM (Anti-Force Close)")
}

data class DeviceProfile(
    val deviceName: String,
    val androidVersion: String,
    val sdkInt: Int,
    val primaryAbi: String,
    val cpuCores: Int,
    val totalRamMb: Long,
    val availRamMb: Long,
    val freeStorageMb: Long,
    val isLowRamDevice: Boolean,
    val tier: OptimizationTier,
    val ioBufferBytes: Int,
    val maxZipTotalBytes: Long,
    val maxSingleEntryBytes: Long,
    val maxEditorChars: Int,
    val enableHardwareBlur: Boolean
)

/**
 * Inspects real device hardware & memory state so ForgeAPK dynamically scales I/O buffers,
 * ZIP allocation limits, editor preview caps, and visual blur effects to prevent lag or OOM crashes.
 */
object DeviceOptimizer {

    fun inspect(context: Context): DeviceProfile {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(memInfo)

        val totalRamMb = (memInfo.totalMem / (1024L * 1024L)).coerceAtLeast(512L)
        val availRamMb = (memInfo.availMem / (1024L * 1024L)).coerceAtLeast(128L)
        val isLowRam = (am?.isLowRamDevice == true) || memInfo.lowMemory || totalRamMb <= 3072L || availRamMb < 450L

        val statFs = runCatching { StatFs(context.filesDir.absolutePath) }.getOrNull()
        val freeStorageMb = statFs?.let { (it.availableBytes / (1024L * 1024L)) } ?: 512L
        val cpuCores = Runtime.getRuntime().availableProcessors().coerceAtLeast(2)

        val tier = when {
            isLowRam -> OptimizationTier.MEMORY_SAVER
            totalRamMb >= 6144L && availRamMb >= 1400L && cpuCores >= 6 -> OptimizationTier.TURBO
            else -> OptimizationTier.BALANCED
        }

        val ioBufferBytes = when (tier) {
            OptimizationTier.MEMORY_SAVER -> 4096
            OptimizationTier.BALANCED -> 16384
            OptimizationTier.TURBO -> 32768
        }

        val maxZipTotalBytes = when (tier) {
            OptimizationTier.MEMORY_SAVER -> 32L * 1024L * 1024L
            OptimizationTier.BALANCED -> 64L * 1024L * 1024L
            OptimizationTier.TURBO -> 96L * 1024L * 1024L
        }

        val maxSingleEntryBytes = when (tier) {
            OptimizationTier.MEMORY_SAVER -> 8L * 1024L * 1024L
            OptimizationTier.BALANCED -> 16L * 1024L * 1024L
            OptimizationTier.TURBO -> 24L * 1024L * 1024L
        }

        val maxEditorChars = when (tier) {
            OptimizationTier.MEMORY_SAVER -> 18_000
            OptimizationTier.BALANCED -> 45_000
            OptimizationTier.TURBO -> 80_000
        }

        val manufacturer = Build.MANUFACTURER.orEmpty().replaceFirstChar { it.uppercaseChar() }
        val model = Build.MODEL.orEmpty()
        val deviceName = if (model.startsWith(manufacturer, ignoreCase = true)) model else "$manufacturer $model".trim()

        val primaryAbi = Build.SUPPORTED_ABIS.firstOrNull() ?: "arm64-v8a"
        val enableHardwareBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && tier != OptimizationTier.MEMORY_SAVER

        return DeviceProfile(
            deviceName = deviceName.ifBlank { "Android Device" },
            androidVersion = Build.VERSION.RELEASE ?: "14",
            sdkInt = Build.VERSION.SDK_INT,
            primaryAbi = primaryAbi,
            cpuCores = cpuCores,
            totalRamMb = totalRamMb,
            availRamMb = availRamMb,
            freeStorageMb = freeStorageMb,
            isLowRamDevice = isLowRam,
            tier = tier,
            ioBufferBytes = ioBufferBytes,
            maxZipTotalBytes = maxZipTotalBytes,
            maxSingleEntryBytes = maxSingleEntryBytes,
            maxEditorChars = maxEditorChars,
            enableHardwareBlur = enableHardwareBlur
        )
    }
}
