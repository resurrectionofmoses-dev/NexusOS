package com.example.service.repair

import com.example.model.TargetOsType

data class DiskContext(
    val devicePath: String = "/dev/sda",
    val diskSizeBytes: Long = 512L * 1024 * 1024 * 1024, // 512 GB standard
    val isUefi: Boolean = true,
    val firmwareType: String = "UEFI 2.8 (x86_64)",
    val detectedPartitions: List<String> = listOf("EFI (FAT32)", "Primary OS", "Recovery")
)

data class BootSectorVerificationResult(
    val targetOs: TargetOsType,
    val isSignatureValid: Boolean,
    val magicSignatureHex: String, // e.g. "0x55AA"
    val bootloaderPath: String,
    val bootloaderStatus: String, // "HEALTHY", "CORRUPTED", "MISSING", "RESTORED"
    val details: String,
    val hexDumpSnippet: String
)

data class PartitionCheckResult(
    val targetOs: TargetOsType,
    val partitionTableType: String, // "GPT (GUID Partition Table)" or "MBR"
    val partitionCount: Int,
    val dirtyBitDetected: Boolean,
    val fileSystemHealth: String, // "CLEAN", "ERRORS_REPAIRED", "SUPERBLOCK_RESTORED"
    val inspectedVolumes: List<VolumeInspectionInfo>
)

data class VolumeInspectionInfo(
    val volumeLabel: String,
    val fileSystem: String,
    val sizeDisplay: String,
    val status: String,
    val issuesFixed: List<String>
)

data class EssentialFileRestorationResult(
    val targetOs: TargetOsType,
    val restoredFiles: List<RestoredFileInfo>,
    val totalBytesRestored: Long,
    val integrityVerified: Boolean,
    val summary: String
)

data class RestoredFileInfo(
    val path: String,
    val originalStatus: String, // "MISSING", "CORRUPTED_HASH", "OUTDATED"
    val actionTaken: String, // "REBUILT_FROM_WIM", "EXTRACTED_FROM_SNAPSHOT", "RE-SIGNED"
    val sha256Checksum: String
)

data class FullRepairPipelineResult(
    val targetOs: TargetOsType,
    val bootSectorResult: BootSectorVerificationResult,
    val partitionResult: PartitionCheckResult,
    val fileRestorationResult: EssentialFileRestorationResult,
    val success: Boolean,
    val overallSummary: String,
    val executionTimeMs: Long
)

interface OsRepairHandler {
    val targetOs: TargetOsType

    suspend fun verifyBootSector(diskContext: DiskContext): BootSectorVerificationResult

    suspend fun checkPartitions(diskContext: DiskContext): PartitionCheckResult

    suspend fun restoreEssentialFiles(diskContext: DiskContext): EssentialFileRestorationResult

    suspend fun executeFullPipeline(
        diskContext: DiskContext,
        onProgress: (stage: String, progressPercent: Int, log: String) -> Unit
    ): FullRepairPipelineResult
}
