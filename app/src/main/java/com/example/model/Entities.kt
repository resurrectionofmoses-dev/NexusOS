package com.example.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "iso_records")
data class IsoRecord(
    @PrimaryKey val id: String,
    val name: String,
    val distroId: String,
    val version: String,
    val architecture: String,
    val sizeBytes: Long,
    val localFilePath: String?,
    val sha256Expected: String,
    val sha256Computed: String?,
    val isVerified: Boolean = false,
    val downloadProgress: Int = 0, // 0 - 100
    val status: String = "AVAILABLE", // AVAILABLE, DOWNLOADING, COMPLETED, FAILED, BUILT_CUSTOM
    val isBuiltCustom: Boolean = false,
    val dateAdded: Long = System.currentTimeMillis()
)

@Entity(tableName = "snapshot_records")
data class SnapshotRecord(
    @PrimaryKey val id: String,
    val vmId: String,
    val vmName: String,
    val name: String,
    val description: String,
    val timestamp: Long = System.currentTimeMillis(),
    val sizeMb: Int,
    val baseDistro: String,
    val checksum: String,
    val status: String = "ACTIVE"
)

@Entity(tableName = "audit_log_records")
data class AuditLogRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val category: String, // "SECURITY", "DEPLOYMENT", "VIRTUALIZATION", "ISO_BUILD", "STORAGE"
    val action: String,
    val details: String,
    val status: String = "SUCCESS", // SUCCESS, WARNING, ERROR, INFO
    val isEncrypted: Boolean = true
)

@Entity(tableName = "custom_iso_records")
data class CustomIsoRecord(
    @PrimaryKey val id: String,
    val name: String,
    val baseDistro: String,
    val architecture: String,
    val desktopProfile: String,
    val packagesList: String, // comma-separated
    val customScript: String,
    val driversList: String, // comma-separated
    val outputPath: String,
    val sha256Checksum: String,
    val sizeBytes: Long,
    val createdDate: Long = System.currentTimeMillis()
)

data class UsbDeviceRecord(
    val id: String,
    val name: String,
    val capacityMb: Long,
    val isWriteable: Boolean,
    val vendorId: Int = 0,
    val productId: Int = 0,
    val devicePath: String = "",
    val manufacturer: String = "USB Mass Storage",
    val sectorSizeBytes: Int = 512,
    val totalSectors: Long = 0L,
    val hasPermission: Boolean = false,
    val usbSpeedLabel: String = "USB Mass Storage (BOT)",
    val isMountedVolume: Boolean = false
)

@Entity(
    tableName = "system_health_metrics",
    indices = [androidx.room.Index(value = ["timestamp"])]
)
data class SystemHealthMetricEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val cpuUsagePercent: Int,
    val ramUsedMb: Long,
    val ramTotalMb: Long,
    val ramLoadPercent: Int,
    val storageFreeGb: Float,
    val storageTotalGb: Float,
    val diskActivityKbps: Float,
    val diskReadSpeedKbps: Float = 0f,
    val diskWriteSpeedKbps: Float = 0f,
    val batteryPercent: Int = 100,
    val batteryTempCelsius: Float = 25f,
    val activeVmProcesses: Int = 0
)
