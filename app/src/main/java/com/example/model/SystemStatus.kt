package com.example.model

data class SystemMetrics(
    val cpuUsagePercent: Int = 14,
    val ramUsedMb: Long = 3420L,
    val ramTotalMb: Long = 8192L,
    val storageFreeGb: Float = 48.5f,
    val storageTotalGb: Float = 128.0f,
    val batteryPercent: Int = 82,
    val batteryTempCelsius: Float = 31.4f,
    val isCharging: Boolean = true,
    val networkDownloadSpeedKbps: Float = 0f,
    val networkUploadSpeedKbps: Float = 0f,
    val activeVmProcesses: Int = 0
)

data class UsbDeploymentState(
    val isUsbPlugged: Boolean = true,
    val usbMode: UsbMode = UsbMode.TETHERING_AND_UMS,
    val deploymentMode: DeploymentMode = DeploymentMode.IDLE,
    val currentIsoName: String? = null,
    val bytesTransferred: Long = 0L,
    val totalSizeBytes: Long = 0L,
    val transferSpeedMBps: Float = 0f,
    val clientHostName: String? = null,
    val logMessages: List<String> = emptyList()
)

enum class UsbMode(val label: String, val description: String) {
    DISCONNECTED("Disconnected", "No active PC connection detected"),
    CHARGING_ONLY("Charging Only", "Standard USB power mode without data transfer"),
    TETHERING_AND_UMS("USB Tethering & UMS", "Virtual disk driver & network boot ready for PC"),
    TYPE_C_SUPER_SPEED("USB-C to USB-C (3.1)", "Direct Type-C SuperSpeed 10Gbps boot deployment & PD"),
    OTG_EXTERNAL_MEDIA("OTG Drive Mode", "Direct flashing to external USB thumb drive")
}

enum class DeploymentMode(val label: String) {
    IDLE("Idle"),
    USB_MASS_STORAGE("USB Mass Storage (UMS Emulation)"),
    HTTP_PXE_STREAM("HTTP/WebDAV Boot Streamer"),
    OTG_DIRECT_FLASH("Direct Flash to External Drive")
}

data class VirtualGuestState(
    val id: String,
    val name: String,
    val distro: String,
    val architecture: String,
    val status: VmStatus,
    val uptimeSeconds: Long,
    val allocatedRamMb: Int,
    val cpuCores: Int,
    val diskUsedMb: Int,
    val ipAddress: String,
    val openPorts: List<Int>
)

enum class VmStatus(val label: String) {
    STOPPED("Stopped"),
    BOOTING("Booting..."),
    RUNNING("Running"),
    PAUSED("Paused"),
    ERROR("Error")
}

data class HostLinkStatus(
    val isPluggedIn: Boolean = true,
    val isConnectedToHost: Boolean = true,
    val autoConnectOnPlug: Boolean = true,
    val hostName: String = "Target PC / Workstation (USB Link)",
    val linkProtocol: String = "USB Tethering (RNDIS/NCM) + OkHttp/HTTP-1.1",
    val virtualIpAddress: String = "127.0.0.1",
    val port: Int = 8080,
    val latencyMs: Int = 0,
    val linkSpeedMbps: Int = 480,
    val packetsSent: Long = 0L,
    val packetsReceived: Long = 0L,
    val connectionUptimeSeconds: Long = 0L,
    val activeChannel: String = "HTTP Companion Server & OkHttp Telemetry Bridge",
    val serverListening: Boolean = false,
    val activeInterfaceName: String = "lo",
    val availableEndpoints: List<String> = emptyList(),
    val targetEndpointUrl: String = "http://127.0.0.1:8000",
    val termuxEndpointUrl: String = "http://127.0.0.1:8000",
    val lastHttpStatus: String = "Bridge initialized (awaiting PC/Termux probe)",
    val termuxOnline: Boolean = false,
    val termuxSystemName: String = "",
    val termuxBatterySummary: String = "",
    val pcClientConnectedIp: String? = null,
    val logMessages: List<String> = listOf(
        "[HOST LINK] NexusOS Companion Bridge initialized on local network stack"
    )
)


