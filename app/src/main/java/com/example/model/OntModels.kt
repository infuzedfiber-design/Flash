package com.example.model

enum class AppTab(val route: String) {
    FIRMWARE("firmware"),
    CONSOLE("console"),
    VAULT("vault")
}

data class ApkArchiveMetadata(
    val packageName: String,
    val appLabel: String,
    val versionName: String,
    val versionCode: Long,
    val minSdk: Int?,
    val targetSdk: Int,
    val requestedPermissions: List<String>
)

data class FirmwareImageInfo(
    val uriString: String,
    val fileName: String,
    val sizeBytes: Long,
    val sha256: String,
    val md5: String,
    val detectedFormat: String,
    val magicHexPreview: String,
    val asciiHeaderPreview: String,
    val detectedSignatures: List<String>,
    val isSizeSanityOk: Boolean,
    val warnings: List<String>,
    val apkMetadata: ApkArchiveMetadata? = null
)

data class LanAddressInfo(
    val interfaceName: String,
    val ipAddress: String
)

data class ServerLogEntry(
    val id: Long,
    val timestamp: String,
    val protocol: String,
    val message: String,
    val isError: Boolean = false
)

data class ServerRuntimeState(
    val httpRunning: Boolean = false,
    val httpPort: Int = 8080,
    val httpDownloads: Int = 0,
    val httpBytesServed: Long = 0L,
    val tftpRunning: Boolean = false,
    val tftpPort: Int = 6969,
    val tftpTransfers: Int = 0,
    val tftpBlocksSent: Long = 0L,
    val logs: List<ServerLogEntry> = emptyList()
)

data class PortProbeResult(
    val port: Int,
    val serviceName: String,
    val isOpen: Boolean,
    val latencyMs: Long?,
    val statusText: String
)

data class UsbSerialDeviceInfo(
    val deviceName: String,
    val vendorIdHex: String,
    val productIdHex: String,
    val manufacturer: String,
    val product: String,
    val chipFamily: String,
    val interfaceCount: Int,
    val hasPermission: Boolean
)

data class OntBackupProfile(
    val ponSerial: String = "",
    val loid: String = "",
    val ploamPassword: String = "",
    val wanVlanId: String = "1030",
    val macAddress: String = "",
    val superAdminUser: String = "adminpldt",
    val notes: String = "",
    val targetRouterIp: String = "192.168.1.1",
    val httpPort: Int = 8080,
    val tftpPort: Int = 6969,
    val completedChecklistIds: Set<String> = emptySet()
)

data class FlashChecklistItem(
    val id: String,
    val title: String,
    val detail: String,
    val isCritical: Boolean = false
)

data class FlashMethodGuide(
    val id: String,
    val title: String,
    val badge: String,
    val summary: String,
    val prerequisites: List<String>,
    val steps: List<String>,
    val caution: String
)
