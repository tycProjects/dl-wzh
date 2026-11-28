package com.androidemulator.vm.data.model

import java.util.UUID

enum class VmState {
    STOPPED,
    RUNNING,
    PAUSED,
    STARTING,
    ERROR
}

enum class AndroidArch {
    ARM,
    ARM64,
    X86,
    X86_64,
    UNKNOWN
}

data class VirtualMachine(
    val id: String = UUID.randomUUID().toString(),
    var name: String,
    var androidVersion: String = "Unknown",
    var architecture: AndroidArch = AndroidArch.UNKNOWN,
    var state: VmState = VmState.STOPPED,
    var cpuCores: Int = 2,
    var ramMb: Int = 2048,
    var storageGb: Int = 8,
    var resolution: String = "1080x1920",
    var dpi: Int = 420,
    var useHardwareGpu: Boolean = true,
    var networkEnabled: Boolean = true,
    var systemImagePath: String? = null,
    var bootImagePath: String? = null,
    var kernelPath: String? = null,
    var dataDir: String? = null,
    var lastError: String? = null,
    var createdAt: Long = System.currentTimeMillis()
)

data class DeviceCapabilities(
    val hasKvm: Boolean = false,
    val hasVulkan: Boolean = false,
    val totalRamMb: Long = 0,
    val availableRamMb: Long = 0,
    val cpuCores: Int = 0,
    val supportedArchs: List<AndroidArch> = emptyList(),
    val androidVersion: Int = 0
)
