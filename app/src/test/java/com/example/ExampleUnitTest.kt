package com.example

import com.example.model.TargetOsType
import com.example.service.SystemRepairEngine
import com.example.service.repair.DiskContext
import com.example.service.repair.RepairHandlerRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun repairHandlerRegistry_coversAllTargetOperatingSystems() {
        TargetOsType.values().forEach { osType ->
            val handler = RepairHandlerRegistry.getHandler(osType)
            assertNotNull("Handler for $osType should not be null", handler)
            assertEquals("Handler should match target OS", osType, handler.targetOs)
        }
    }

    @Test
    fun repairHandlers_verifyBootSectorMagicSignature() = runBlocking {
        val diskContext = DiskContext()
        TargetOsType.values().forEach { osType ->
            val handler = RepairHandlerRegistry.getHandler(osType)
            val bootResult = handler.verifyBootSector(diskContext)
            assertTrue("Boot sector signature should be valid for $osType", bootResult.isSignatureValid)
            assertTrue("Magic signature string should be present for $osType", bootResult.magicSignatureHex.isNotBlank())
            assertNotNull("Bootloader path should be defined for $osType", bootResult.bootloaderPath)
            assertTrue("Details should be provided for $osType", bootResult.details.isNotBlank())
        }
    }

    @Test
    fun repairHandlers_inspectPartitionsAndVerifyHealth() = runBlocking {
        val diskContext = DiskContext()
        TargetOsType.values().forEach { osType ->
            val handler = RepairHandlerRegistry.getHandler(osType)
            val partResult = handler.checkPartitions(diskContext)
            assertTrue("Partition count should be greater than 0 for $osType", partResult.partitionCount > 0)
            assertTrue("Partition table type should be populated for $osType", partResult.partitionTableType.isNotBlank())
            assertTrue("Filesystem health must be CLEAN or ERRORS_REPAIRED",
                partResult.fileSystemHealth in listOf("CLEAN", "ERRORS_REPAIRED", "SUPERBLOCK_RESTORED"))
            assertTrue("Inspected volumes must not be empty for $osType", partResult.inspectedVolumes.isNotEmpty())
        }
    }

    @Test
    fun repairHandlers_restoreEssentialFilesWithIntegrityCheck() = runBlocking {
        val diskContext = DiskContext()
        TargetOsType.values().forEach { osType ->
            val handler = RepairHandlerRegistry.getHandler(osType)
            val fileResult = handler.restoreEssentialFiles(diskContext)
            assertTrue("Integrity must be verified for $osType", fileResult.integrityVerified)
            assertTrue("Restored files list should be non-empty for $osType", fileResult.restoredFiles.isNotEmpty())
            assertTrue("Total bytes restored must be greater than zero", fileResult.totalBytesRestored > 0)
            fileResult.restoredFiles.forEach { file ->
                assertTrue("File path should not be blank", file.path.isNotBlank())
                assertTrue("Action taken should be specified", file.actionTaken.isNotBlank())
                assertTrue("Checksum should be present", file.sha256Checksum.isNotBlank())
            }
        }
    }

    @Test
    fun systemRepairEngine_initialVolumesAndFilesSeededForAllOs() {
        val engine = SystemRepairEngine(
            onNotification = { _, _ -> },
            onAuditLog = { _, _, _, _ -> }
        )

        TargetOsType.values().forEach { osType ->
            val volumes = engine.getInitialVolumesFor(osType)
            val files = engine.getInitialFilesFor(osType)

            assertTrue("Initial volumes for $osType should be populated", volumes.isNotEmpty())
            assertTrue("Initial files for $osType should be populated", files.isNotEmpty())
            volumes.forEach { vol ->
                assertTrue("Volume label should be set", vol.volumeLabel.isNotBlank())
                assertTrue("FileSystem should be set", vol.fileSystem.isNotBlank())
            }
            files.forEach { file ->
                assertTrue("File path should be set", file.path.isNotBlank())
                assertTrue("Total bytes should be greater than 0", file.totalBytes > 0)
            }
        }
    }

    @Test
    fun systemMetrics_calculatesRamPercentageAndIoSpeedsCorrectly() {
        val metrics = com.example.model.SystemMetrics(
            cpuUsagePercent = 45,
            ramUsedMb = 4096L,
            ramTotalMb = 8192L,
            storageFreeGb = 32.0f,
            storageTotalGb = 128.0f,
            networkDownloadSpeedKbps = 1024f,
            networkUploadSpeedKbps = 512f
        )

        val ramPct = (metrics.ramUsedMb.toFloat() / metrics.ramTotalMb.toFloat() * 100).toInt()
        assertEquals(50, ramPct)

        val totalIo = metrics.networkDownloadSpeedKbps + metrics.networkUploadSpeedKbps
        assertEquals(1536f, totalIo, 0.01f)

        val sample = com.example.ui.components.MetricHistorySample(
            cpuPercent = metrics.cpuUsagePercent,
            ramPercent = ramPct,
            diskIoKbps = totalIo,
            batteryTemp = metrics.batteryTempCelsius
        )

        assertEquals(45, sample.cpuPercent)
        assertEquals(50, sample.ramPercent)
        assertEquals(1536f, sample.diskIoKbps, 0.01f)
    }
}
