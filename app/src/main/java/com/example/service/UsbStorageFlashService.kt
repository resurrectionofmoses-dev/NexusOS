package com.example.service

import android.app.Application
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbDeviceConnection
import android.hardware.usb.UsbEndpoint
import android.hardware.usb.UsbInterface
import android.hardware.usb.UsbManager
import android.net.Uri
import android.os.Build
import android.os.storage.StorageManager
import androidx.core.content.ContextCompat
import com.example.model.IsoRecord
import com.example.model.UsbDeviceRecord
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class UsbFlashStage(val label: String) {
    IDLE("Ready"),
    VERIFYING_SOURCE("Validating ISO Source"),
    AWAITING_PERMISSION("Awaiting USB Permission"),
    INITIALIZING_SCSI("Initializing SCSI / BOT Link"),
    FLASHING_SECTORS("Flashing Sectors to Drive"),
    SYNCING_CACHE("Flushing Drive Write Cache"),
    VERIFYING_WRITTEN_SECTORS("Verifying Written Sectors"),
    COMPLETED("Bootable Drive Ready"),
    FAILED("Flash Failed"),
    CANCELLED("Flash Aborted")
}

data class IsoBootSignatureInfo(
    val hasIso9660Signature: Boolean = false,
    val volumeLabel: String = "",
    val hasMbrBootSignature: Boolean = false,
    val hasGptHeader: Boolean = false,
    val partitionScheme: String = "Unknown / Raw Image",
    val sha256Preview: String = ""
)

data class UsbFlashState(
    val stage: UsbFlashStage = UsbFlashStage.IDLE,
    val targetDeviceName: String? = null,
    val targetDeviceId: String? = null,
    val isoName: String? = null,
    val bytesWritten: Long = 0L,
    val totalBytes: Long = 0L,
    val currentLba: Long = 0L,
    val totalSectors: Long = 0L,
    val writeSpeedMBps: Float = 0f,
    val etaSeconds: Long = 0L,
    val isDryRun: Boolean = false,
    val bootSignatureInfo: IsoBootSignatureInfo? = null,
    val logMessages: List<String> = emptyList(),
    val errorMessage: String? = null
) {
    val isActive: Boolean
        get() = stage in listOf(
            UsbFlashStage.VERIFYING_SOURCE,
            UsbFlashStage.AWAITING_PERMISSION,
            UsbFlashStage.INITIALIZING_SCSI,
            UsbFlashStage.FLASHING_SECTORS,
            UsbFlashStage.SYNCING_CACHE,
            UsbFlashStage.VERIFYING_WRITTEN_SECTORS
        )
}

/**
 * USB Mass Storage Bulk-Only Transport (BOT) & SCSI Transparent Command Set Builder.
 * Implements CBW (31 bytes), CSW (13 bytes), READ CAPACITY (10), READ (10), WRITE (10), and SYNCHRONIZE CACHE (10).
 */
object UsbScsiBotProtocol {
    const val CBW_SIGNATURE = 0x43425355 // "USBC" little-endian
    const val CSW_SIGNATURE = 0x53425355 // "USBS" little-endian
    const val CBW_SIZE = 31
    const val CSW_SIZE = 13

    const val DIR_OUT: Byte = 0x00
    const val DIR_IN: Byte = 0x80.toByte()

    fun buildCbw(
        tag: Int,
        transferLength: Int,
        directionFlag: Byte,
        lun: Byte = 0,
        cdb: ByteArray
    ): ByteArray {
        val cbw = ByteBuffer.allocate(CBW_SIZE).order(ByteOrder.LITTLE_ENDIAN)
        cbw.putInt(CBW_SIGNATURE)
        cbw.putInt(tag)
        cbw.putInt(transferLength)
        cbw.put(directionFlag)
        cbw.put(lun)
        cbw.put(cdb.size.coerceAtMost(16).toByte())
        val paddedCdb = ByteArray(16)
        System.arraycopy(cdb, 0, paddedCdb, 0, cdb.size.coerceAtMost(16))
        cbw.put(paddedCdb)
        return cbw.array()
    }

    fun buildTestUnitReadyCdb(): ByteArray = ByteArray(6) { 0x00 }

    fun buildReadCapacity10Cdb(): ByteArray = ByteArray(10).apply {
        this[0] = 0x25 // READ CAPACITY (10)
    }

    fun buildWrite10Cdb(lba: Int, sectorCount: Int): ByteArray {
        return ByteBuffer.allocate(10).order(ByteOrder.BIG_ENDIAN).apply {
            put(0x2A.toByte()) // WRITE (10)
            put(0x00.toByte())
            putInt(lba)
            put(0x00.toByte())
            putShort(sectorCount.toShort())
            put(0x00.toByte())
        }.array()
    }

    fun buildRead10Cdb(lba: Int, sectorCount: Int): ByteArray {
        return ByteBuffer.allocate(10).order(ByteOrder.BIG_ENDIAN).apply {
            put(0x28.toByte()) // READ (10)
            put(0x00.toByte())
            putInt(lba)
            put(0x00.toByte())
            putShort(sectorCount.toShort())
            put(0x00.toByte())
        }.array()
    }

    fun buildSynchronizeCache10Cdb(): ByteArray = ByteArray(10).apply {
        this[0] = 0x35 // SYNCHRONIZE CACHE (10)
    }

    fun parseCswStatus(csw: ByteArray): Pair<Boolean, Int> {
        if (csw.size < CSW_SIZE) return false to -1
        val buf = ByteBuffer.wrap(csw).order(ByteOrder.LITTLE_ENDIAN)
        val signature = buf.int
        buf.int // tag
        val residue = buf.int
        val status = buf.get().toInt() and 0xFF
        return (signature == CSW_SIGNATURE && status == 0) to residue
    }

    fun parseReadCapacity10(response: ByteArray): Pair<Long, Int> {
        if (response.size < 8) return 0L to 512
        val buf = ByteBuffer.wrap(response).order(ByteOrder.BIG_ENDIAN)
        val lastLba = buf.int.toLong() and 0xFFFFFFFFL
        val blockSize = buf.int
        val totalBlocks = lastLba + 1L
        return totalBlocks to if (blockSize in 512..4096) blockSize else 512
    }
}

/**
 * Service that detects real connected USB Mass Storage devices via Android UsbManager & StorageManager
 * and flashes selected bootable ISO/IMG files directly over USB Bulk-Only Transport (SCSI).
 */
class UsbStorageFlashService(
    private val application: Application,
    private val onNotification: (title: String, message: String) -> Unit,
    private val onAuditLog: (category: String, action: String, details: String, status: String) -> Unit
) {
    companion object {
        const val ACTION_USB_PERMISSION = "com.example.USB_STORAGE_FLASH_PERMISSION"
        private const val TRANSFER_TIMEOUT_MS = 10_000
        private const val FLASH_CHUNK_SECTORS = 64 // 32 KB per SCSI WRITE(10) batch at 512B sectors

        fun inspectBootHeaderBytes(headerBytes: ByteArray): IsoBootSignatureInfo {
            val hasMbr = headerBytes.size >= 512 &&
                (headerBytes[510].toInt() and 0xFF) == 0x55 &&
                (headerBytes[511].toInt() and 0xFF) == 0xAA

            val hasGpt = headerBytes.size >= 520 &&
                String(headerBytes, 512, 8, Charsets.US_ASCII) == "EFI PART"

            val hasIso9660 = headerBytes.size >= 32774 &&
                String(headerBytes, 32769, 5, Charsets.US_ASCII) == "CD001"

            val volumeLabel = if (hasIso9660 && headerBytes.size >= 32840) {
                String(headerBytes, 32808, 32, Charsets.US_ASCII)
                    .substringBefore('\u0000')
                    .trim { it <= ' ' }
            } else ""

            val scheme = when {
                hasIso9660 && hasMbr && hasGpt -> "ISO9660 + GPT/MBR Hybrid (El Torito UEFI)"
                hasIso9660 && hasMbr -> "ISO9660 Hybrid Bootable (El Torito + MBR)"
                hasIso9660 -> "ISO9660 Optical Boot Image"
                hasGpt -> "GPT / UEFI Raw Disk Image"
                hasMbr -> "MBR / BIOS Bootable Disk Image"
                else -> "Raw Block Image (.img / .iso)"
            }

            return IsoBootSignatureInfo(
                hasIso9660Signature = hasIso9660,
                volumeLabel = volumeLabel,
                hasMbrBootSignature = hasMbr,
                hasGptHeader = hasGpt,
                partitionScheme = scheme
            )
        }
    }

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var flashJob: Job? = null
    private var isReceiverRegistered = false

    private val usbManager: UsbManager? by lazy {
        application.getSystemService(Context.USB_SERVICE) as? UsbManager
    }

    private val storageManager: StorageManager? by lazy {
        application.getSystemService(Context.STORAGE_SERVICE) as? StorageManager
    }

    private val _detectedDrives = MutableStateFlow<List<UsbDeviceRecord>>(emptyList())
    val detectedDrives: StateFlow<List<UsbDeviceRecord>> = _detectedDrives.asStateFlow()

    private val _flashState = MutableStateFlow(UsbFlashState())
    val flashState: StateFlow<UsbFlashState> = _flashState.asStateFlow()

    private val usbReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                UsbManager.ACTION_USB_DEVICE_ATTACHED -> {
                    val device = extractUsbDevice(intent)
                    scanConnectedUsbDrives()
                    val name = device?.productName ?: device?.deviceName ?: "USB Storage Device"
                    onAuditLog("DEPLOYMENT", "USB_DRIVE_ATTACHED", "Detected USB device attachment: $name", "INFO")
                }
                UsbManager.ACTION_USB_DEVICE_DETACHED -> {
                    val device = extractUsbDevice(intent)
                    scanConnectedUsbDrives()
                    val detachedId = device?.let { "usb-host-${it.deviceId}" }
                    if (_flashState.value.isActive && _flashState.value.targetDeviceId == detachedId) {
                        cancelFlash("Target USB drive was disconnected during flashing.")
                    }
                    onAuditLog("DEPLOYMENT", "USB_DRIVE_DETACHED", "USB device detached: ${device?.deviceName ?: "unknown"}", "WARNING")
                }
                ACTION_USB_PERMISSION -> {
                    val device = extractUsbDevice(intent)
                    val granted = intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false)
                    scanConnectedUsbDrives()
                    onAuditLog(
                        "SECURITY",
                        "USB_PERMISSION_RESULT",
                        "USB host permission ${if (granted) "GRANTED" else "DENIED"} for ${device?.productName ?: device?.deviceName ?: "device"}",
                        if (granted) "SUCCESS" else "WARNING"
                    )
                }
            }
        }
    }

    init {
        startMonitoring()
        scanConnectedUsbDrives()
    }

    fun startMonitoring() {
        if (isReceiverRegistered) return
        try {
            val filter = IntentFilter().apply {
                addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED)
                addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
                addAction(ACTION_USB_PERMISSION)
            }
            ContextCompat.registerReceiver(application, usbReceiver, filter, ContextCompat.RECEIVER_EXPORTED)
            isReceiverRegistered = true
        } catch (_: Exception) {
            isReceiverRegistered = false
        }
    }

    fun close() {
        cancelFlash()
        if (isReceiverRegistered) {
            try {
                application.unregisterReceiver(usbReceiver)
            } catch (_: Exception) {
            }
            isReceiverRegistered = false
        }
        scope.cancel()
    }

    fun scanConnectedUsbDrives(): List<UsbDeviceRecord> {
        val manager = usbManager
        val discovered = mutableListOf<UsbDeviceRecord>()

        if (manager != null) {
            val deviceMap = try {
                manager.deviceList ?: emptyMap()
            } catch (_: Exception) {
                emptyMap()
            }

            deviceMap.values.forEach { device ->
                val massStoragePair = findMassStorageInterface(device)
                if (massStoragePair != null) {
                    val (_, inEp, outEp) = massStoragePair
                    val hasPerm = try { manager.hasPermission(device) } catch (_: Exception) { false }
                    val speed = when {
                        outEp.maxPacketSize >= 1024 || inEp.maxPacketSize >= 1024 -> "USB 3.x SuperSpeed"
                        else -> "USB 2.0 High-Speed"
                    }

                    var capacityMb = 0L
                    var sectorSize = 512
                    var totalSectors = 0L
                    if (hasPerm) {
                        probeScsiCapacity(manager, device)?.let { (blocks, blkSize) ->
                            totalSectors = blocks
                            sectorSize = blkSize
                            capacityMb = (blocks * blkSize.toLong()) / (1024L * 1024L)
                        }
                    }

                    val mfg = try { device.manufacturerName?.takeIf { it.isNotBlank() } } catch (_: Exception) { null }
                        ?: mapVendorName(device.vendorId)
                    val prod = try { device.productName?.takeIf { it.isNotBlank() } } catch (_: Exception) { null }
                        ?: "USB Mass Storage"

                    discovered.add(
                        UsbDeviceRecord(
                            id = "usb-host-${device.deviceId}",
                            name = "$mfg $prod".trim(),
                            capacityMb = capacityMb,
                            isWriteable = true,
                            vendorId = device.vendorId,
                            productId = device.productId,
                            devicePath = device.deviceName,
                            manufacturer = mfg,
                            sectorSizeBytes = sectorSize,
                            totalSectors = totalSectors,
                            hasPermission = hasPerm,
                            usbSpeedLabel = speed,
                            isMountedVolume = false
                        )
                    )
                }
            }
        }

        // Also include mounted removable USB OTG volumes reported by StorageManager if not already matched
        try {
            val volumes = storageManager?.storageVolumes ?: emptyList()
            volumes.filter { it.isRemovable && !it.isPrimary }.forEachIndexed { idx, vol ->
                val desc = vol.getDescription(application).ifBlank { "Removable USB Volume ${idx + 1}" }
                val totalMb = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    (vol.directory?.totalSpace ?: 0L) / (1024L * 1024L)
                } else 0L

                val alreadyMatched = discovered.any {
                    it.name.contains(desc, ignoreCase = true) ||
                        (totalMb > 0 && it.capacityMb == 0L)
                }

                if (alreadyMatched && totalMb > 0) {
                    val idxToPatch = discovered.indexOfFirst { it.capacityMb == 0L }
                    if (idxToPatch >= 0) {
                        val existing = discovered[idxToPatch]
                        discovered[idxToPatch] = existing.copy(capacityMb = totalMb, isMountedVolume = true)
                    }
                } else if (!alreadyMatched) {
                    discovered.add(
                        UsbDeviceRecord(
                            id = "storage-vol-${vol.uuid ?: idx}",
                            name = "$desc (Mounted OTG)",
                            capacityMb = totalMb,
                            isWriteable = false, // Mounted filesystem volumes require raw UsbHost access for sector flashing
                            devicePath = vol.uuid ?: "mounted_otg_$idx",
                            manufacturer = "Android StorageVolume",
                            hasPermission = false,
                            usbSpeedLabel = "Mounted OTG Filesystem",
                            isMountedVolume = true
                        )
                    )
                }
            }
        } catch (_: Exception) {
        }

        _detectedDrives.value = discovered
        return discovered
    }

    fun requestUsbPermission(deviceId: String): Boolean {
        val manager = usbManager ?: return false
        val rawDevId = deviceId.removePrefix("usb-host-").toIntOrNull() ?: return false
        val device = manager.deviceList?.values?.firstOrNull { it.deviceId == rawDevId } ?: return false

        if (manager.hasPermission(device)) {
            scanConnectedUsbDrives()
            return true
        }

        val explicitIntent = Intent(ACTION_USB_PERMISSION).setPackage(application.packageName)
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        val permissionIntent = PendingIntent.getBroadcast(application, rawDevId, explicitIntent, flags)
        manager.requestPermission(device, permissionIntent)
        return true
    }

    suspend fun inspectIsoSource(localFilePath: String?, sourceUri: Uri?): IsoBootSignatureInfo =
        withContext(Dispatchers.IO) {
            val header = ByteArray(64 * 1024)
            var bytesRead = 0
            openIsoInputStream(localFilePath, sourceUri)?.use { input ->
                while (bytesRead < header.size) {
                    val n = input.read(header, bytesRead, header.size - bytesRead)
                    if (n <= 0) break
                    bytesRead += n
                }
            } ?: return@withContext IsoBootSignatureInfo()

            val slice = if (bytesRead < header.size) header.copyOf(bytesRead) else header
            inspectBootHeaderBytes(slice)
        }

    fun flashIsoToDrive(
        iso: IsoRecord,
        sourceUri: Uri?,
        targetDevice: UsbDeviceRecord,
        dryRunOnly: Boolean = false,
        verifyAfterWrite: Boolean = true
    ) {
        if (_flashState.value.isActive) return

        flashJob = scope.launch {
            val logs = mutableListOf<String>()
            fun pushLog(msg: String, stage: UsbFlashStage = _flashState.value.stage) {
                val ts = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
                logs.add("[$ts] $msg")
                _flashState.value = _flashState.value.copy(
                    stage = stage,
                    logMessages = logs.toList()
                )
            }

            try {
                _flashState.value = UsbFlashState(
                    stage = UsbFlashStage.VERIFYING_SOURCE,
                    targetDeviceName = targetDevice.name,
                    targetDeviceId = targetDevice.id,
                    isoName = iso.name,
                    totalBytes = iso.sizeBytes,
                    isDryRun = dryRunOnly
                )
                pushLog("Preparing to flash '${iso.name}' -> '${targetDevice.name}'", UsbFlashStage.VERIFYING_SOURCE)

                val sourceLength = resolveSourceSize(iso, sourceUri)
                if (sourceLength <= 0L) {
                    throw IllegalStateException("Source ISO file is empty or unreadable.")
                }

                val bootSig = inspectIsoSource(iso.localFilePath, sourceUri)
                _flashState.value = _flashState.value.copy(
                    totalBytes = sourceLength,
                    totalSectors = (sourceLength + 511L) / 512L,
                    bootSignatureInfo = bootSig
                )
                pushLog("Boot table detected: ${bootSig.partitionScheme}")

                if (dryRunOnly) {
                    // Stream entire source to compute SHA-256 and validate sector alignment without modifying USB drive
                    val digest = MessageDigest.getInstance("SHA-256")
                    val buffer = ByteArray(64 * 1024)
                    var processed = 0L
                    val startMs = System.currentTimeMillis()
                    pushLog("Dry-Run Verify active: streaming sectors without altering target drive.", UsbFlashStage.FLASHING_SECTORS)

                    openIsoInputStream(iso.localFilePath, sourceUri)?.use { input ->
                        var read = 0
                        while (isActive && input.read(buffer).also { read = it } != -1) {
                            digest.update(buffer, 0, read)
                            processed += read
                            val elapsedSec = ((System.currentTimeMillis() - startMs).coerceAtLeast(1L)) / 1000f
                            val mbps = (processed / (1024f * 1024f)) / elapsedSec
                            _flashState.value = _flashState.value.copy(
                                bytesWritten = processed,
                                currentLba = processed / 512L,
                                writeSpeedMBps = mbps
                            )
                        }
                    } ?: throw IllegalStateException("Unable to open ISO stream.")

                    if (!isActive) return@launch
                    val computedHash = digest.digest().joinToString("") { "%02x".format(it) }
                    pushLog("Dry-Run verification complete. SHA-256=${computedHash.take(16)}...", UsbFlashStage.COMPLETED)
                    _flashState.value = _flashState.value.copy(
                        stage = UsbFlashStage.COMPLETED,
                        bytesWritten = sourceLength,
                        writeSpeedMBps = 0f,
                        bootSignatureInfo = bootSig.copy(sha256Preview = computedHash)
                    )
                    onAuditLog("DEPLOYMENT", "USB_FLASH_DRY_RUN", "Dry-run verified '${iso.name}' (${computedHash.take(16)}...) for ${targetDevice.name}", "SUCCESS")
                    onNotification("ISO Flash Pre-Check Complete", "'${iso.name}' verified (${bootSig.partitionScheme}).")
                    return@launch
                }

                // Real Physical USB Mass Storage Sector Write via Android UsbManager + SCSI BOT
                val manager = usbManager ?: throw IllegalStateException("Android USB Host service is unavailable on this device.")
                val rawDevId = targetDevice.id.removePrefix("usb-host-").toIntOrNull()
                    ?: throw IllegalStateException("Selected target '${targetDevice.name}' does not expose raw USB block endpoints.")
                val usbDevice = manager.deviceList?.values?.firstOrNull { it.deviceId == rawDevId }
                    ?: throw IllegalStateException("Target USB drive '${targetDevice.name}' is no longer connected.")

                if (!manager.hasPermission(usbDevice)) {
                    pushLog("Requesting Android USB Host permission for ${targetDevice.name}...", UsbFlashStage.AWAITING_PERMISSION)
                    requestUsbPermission(targetDevice.id)
                    throw IllegalStateException("USB permission required. Approve the system prompt and tap Flash again.")
                }

                val (usbIntf, inEp, outEp) = findMassStorageInterface(usbDevice)
                    ?: throw IllegalStateException("Target device does not expose a Bulk-Only Mass Storage interface.")

                val connection = manager.openDevice(usbDevice)
                    ?: throw IllegalStateException("Failed to open USB device connection.")

                try {
                    if (!connection.claimInterface(usbIntf, true)) {
                        throw IllegalStateException("Could not claim exclusive USB Mass Storage interface.")
                    }

                    pushLog("Claimed USB interface #${usbIntf.id}. Negotiating SCSI BOT LUN 0...", UsbFlashStage.INITIALIZING_SCSI)
                    var tag = 1
                    val (totalBlocks, sectorSize) = queryScsiCapacityOrThrow(connection, inEp, outEp, tag++)
                    val driveCapacityBytes = totalBlocks * sectorSize.toLong()
                    if (driveCapacityBytes < sourceLength) {
                        throw IllegalStateException(
                            "Drive capacity (${driveCapacityBytes / (1024 * 1024)} MB) is smaller than ISO (${sourceLength / (1024 * 1024)} MB)."
                        )
                    }

                    val totalSectorsToWrite = (sourceLength + sectorSize - 1L) / sectorSize
                    _flashState.value = _flashState.value.copy(
                        totalSectors = totalSectorsToWrite,
                        stage = UsbFlashStage.FLASHING_SECTORS
                    )
                    pushLog("Target ready: $totalBlocks sectors @ ${sectorSize}B/sector. Writing LBA 0..$totalSectorsToWrite...", UsbFlashStage.FLASHING_SECTORS)

                    val chunkSize = FLASH_CHUNK_SECTORS * sectorSize
                    val buffer = ByteArray(chunkSize)
                    var currentLba = 0
                    var bytesWritten = 0L
                    val startMs = System.currentTimeMillis()
                    var firstSectorHeader: ByteArray? = null

                    openIsoInputStream(iso.localFilePath, sourceUri)?.use { input ->
                        while (isActive) {
                            val read = readFullyChunk(input, buffer)
                            if (read <= 0) break

                            val sectorCount = (read + sectorSize - 1) / sectorSize
                            val paddedLength = sectorCount * sectorSize
                            if (read < paddedLength) {
                                buffer.fill(0, read, paddedLength)
                            }
                            if (currentLba == 0 && paddedLength >= sectorSize) {
                                firstSectorHeader = buffer.copyOfRange(0, sectorSize)
                            }

                            val writeCdb = UsbScsiBotProtocol.buildWrite10Cdb(currentLba, sectorCount)
                            val cbw = UsbScsiBotProtocol.buildCbw(
                                tag = tag++,
                                transferLength = paddedLength,
                                directionFlag = UsbScsiBotProtocol.DIR_OUT,
                                cdb = writeCdb
                            )
                            executeScsiOut(connection, outEp, inEp, cbw, buffer, paddedLength)

                            currentLba += sectorCount
                            bytesWritten += read
                            val elapsedSec = ((System.currentTimeMillis() - startMs).coerceAtLeast(1L)) / 1000f
                            val mbps = (bytesWritten / (1024f * 1024f)) / elapsedSec
                            val remainingBytes = (sourceLength - bytesWritten).coerceAtLeast(0L)
                            val etaSec = if (mbps > 0.05f) (remainingBytes / (mbps * 1024f * 1024f)).toLong() else 0L

                            _flashState.value = _flashState.value.copy(
                                bytesWritten = bytesWritten,
                                currentLba = currentLba.toLong(),
                                writeSpeedMBps = mbps,
                                etaSeconds = etaSec
                            )
                        }
                    } ?: throw IllegalStateException("Unable to open ISO input stream.")

                    if (!isActive) return@launch

                    pushLog("Synchronizing drive write cache (SCSI SYNCHRONIZE CACHE 10)...", UsbFlashStage.SYNCING_CACHE)
                    val syncCbw = UsbScsiBotProtocol.buildCbw(
                        tag = tag++,
                        transferLength = 0,
                        directionFlag = UsbScsiBotProtocol.DIR_OUT,
                        cdb = UsbScsiBotProtocol.buildSynchronizeCache10Cdb()
                    )
                    executeScsiNoData(connection, outEp, inEp, syncCbw)

                    if (verifyAfterWrite && firstSectorHeader != null) {
                        pushLog("Verifying written MBR/boot sector at LBA 0...", UsbFlashStage.VERIFYING_WRITTEN_SECTORS)
                        val readCbw = UsbScsiBotProtocol.buildCbw(
                            tag = tag++,
                            transferLength = sectorSize,
                            directionFlag = UsbScsiBotProtocol.DIR_IN,
                            cdb = UsbScsiBotProtocol.buildRead10Cdb(0, 1)
                        )
                        val readBack = executeScsiIn(connection, outEp, inEp, readCbw, sectorSize)
                        if (!readBack.contentEquals(firstSectorHeader)) {
                            throw IllegalStateException("Post-flash boot sector readback verification mismatch at LBA 0!")
                        }
                        pushLog("Boot sector readback verified (100% bit-exact match).")
                    }

                    pushLog("Flash complete! ${bytesWritten / (1024 * 1024)} MB written to ${targetDevice.name}.", UsbFlashStage.COMPLETED)
                    _flashState.value = _flashState.value.copy(
                        stage = UsbFlashStage.COMPLETED,
                        bytesWritten = bytesWritten,
                        writeSpeedMBps = 0f,
                        etaSeconds = 0L
                    )
                    onAuditLog("DEPLOYMENT", "USB_FLASH_SUCCESS", "Flashed '${iso.name}' to USB drive '${targetDevice.name}' ($bytesWritten bytes).", "SUCCESS")
                    onNotification("USB Drive Flashed", "'${iso.name}' is ready on '${targetDevice.name}' for bootable PC installation!")
                } finally {
                    try { connection.releaseInterface(usbIntf) } catch (_: Exception) {}
                    try { connection.close() } catch (_: Exception) {}
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = e.message ?: "USB flash failed"
                logs.add("[ERROR] $msg")
                _flashState.value = _flashState.value.copy(
                    stage = UsbFlashStage.FAILED,
                    writeSpeedMBps = 0f,
                    errorMessage = msg,
                    logMessages = logs.toList()
                )
                onAuditLog("DEPLOYMENT", "USB_FLASH_FAILED", "Failed flashing '${iso.name}': $msg", "ERROR")
                onNotification("USB Flash Failed", msg)
            }
        }
    }

    fun cancelFlash(reason: String = "Flashing aborted by user.") {
        flashJob?.cancel()
        flashJob = null
        if (_flashState.value.isActive) {
            _flashState.value = _flashState.value.copy(
                stage = UsbFlashStage.CANCELLED,
                writeSpeedMBps = 0f,
                errorMessage = reason,
                logMessages = _flashState.value.logMessages + "[ABORT] $reason"
            )
            onAuditLog("DEPLOYMENT", "USB_FLASH_CANCELLED", reason, "WARNING")
        }
    }

    fun resetFlashState() {
        cancelFlash()
        _flashState.value = UsbFlashState()
    }

    private fun openIsoInputStream(localFilePath: String?, sourceUri: Uri?): InputStream? {
        if (sourceUri != null) {
            return application.contentResolver.openInputStream(sourceUri)
        }
        val file = localFilePath?.let { File(it) }
        return if (file != null && file.exists()) file.inputStream() else null
    }

    private fun resolveSourceSize(iso: IsoRecord, sourceUri: Uri?): Long {
        if (sourceUri != null) {
            application.contentResolver.openAssetFileDescriptor(sourceUri, "r")?.use { afd ->
                if (afd.length > 0) return afd.length
            }
        }
        val file = iso.localFilePath?.let { File(it) }
        if (file != null && file.exists() && file.length() > 0L) return file.length()
        return iso.sizeBytes
    }

    private fun readFullyChunk(input: InputStream, buffer: ByteArray): Int {
        var totalRead = 0
        while (totalRead < buffer.size) {
            val n = input.read(buffer, totalRead, buffer.size - totalRead)
            if (n <= 0) break
            totalRead += n
        }
        return totalRead
    }

    private fun findMassStorageInterface(device: UsbDevice): Triple<UsbInterface, UsbEndpoint, UsbEndpoint>? {
        for (i in 0 until device.interfaceCount) {
            val intf = device.getInterface(i)
            if (intf.interfaceClass == UsbConstants.USB_CLASS_MASS_STORAGE) {
                var inEp: UsbEndpoint? = null
                var outEp: UsbEndpoint? = null
                for (e in 0 until intf.endpointCount) {
                    val ep = intf.getEndpoint(e)
                    if (ep.type == UsbConstants.USB_ENDPOINT_XFER_BULK) {
                        if (ep.direction == UsbConstants.USB_DIR_IN) inEp = ep
                        else if (ep.direction == UsbConstants.USB_DIR_OUT) outEp = ep
                    }
                }
                if (inEp != null && outEp != null) return Triple(intf, inEp, outEp)
            }
        }
        return null
    }

    private fun probeScsiCapacity(manager: UsbManager, device: UsbDevice): Pair<Long, Int>? {
        val (intf, inEp, outEp) = findMassStorageInterface(device) ?: return null
        val conn = try { manager.openDevice(device) } catch (_: Exception) { null } ?: return null
        return try {
            if (!conn.claimInterface(intf, true)) return null
            queryScsiCapacityOrThrow(conn, inEp, outEp, 1)
        } catch (_: Exception) {
            null
        } finally {
            try { conn.releaseInterface(intf) } catch (_: Exception) {}
            try { conn.close() } catch (_: Exception) {}
        }
    }

    private fun queryScsiCapacityOrThrow(
        conn: UsbDeviceConnection,
        inEp: UsbEndpoint,
        outEp: UsbEndpoint,
        tag: Int
    ): Pair<Long, Int> {
        val cbw = UsbScsiBotProtocol.buildCbw(
            tag = tag,
            transferLength = 8,
            directionFlag = UsbScsiBotProtocol.DIR_IN,
            cdb = UsbScsiBotProtocol.buildReadCapacity10Cdb()
        )
        val data = executeScsiIn(conn, outEp, inEp, cbw, 8)
        return UsbScsiBotProtocol.parseReadCapacity10(data)
    }

    private fun executeScsiOut(
        conn: UsbDeviceConnection,
        outEp: UsbEndpoint,
        inEp: UsbEndpoint,
        cbw: ByteArray,
        payload: ByteArray,
        length: Int
    ) {
        if (conn.bulkTransfer(outEp, cbw, cbw.size, TRANSFER_TIMEOUT_MS) < 0) {
            throw IllegalStateException("USB bulk transfer failed sending SCSI CBW.")
        }
        if (conn.bulkTransfer(outEp, payload, length, TRANSFER_TIMEOUT_MS) < 0) {
            throw IllegalStateException("USB bulk transfer failed writing sector payload.")
        }
        val csw = ByteArray(UsbScsiBotProtocol.CSW_SIZE)
        if (conn.bulkTransfer(inEp, csw, csw.size, TRANSFER_TIMEOUT_MS) < UsbScsiBotProtocol.CSW_SIZE) {
            throw IllegalStateException("USB bulk transfer failed reading SCSI CSW.")
        }
        val (ok, _) = UsbScsiBotProtocol.parseCswStatus(csw)
        if (!ok) throw IllegalStateException("SCSI WRITE command returned non-zero device status.")
    }

    private fun executeScsiIn(
        conn: UsbDeviceConnection,
        outEp: UsbEndpoint,
        inEp: UsbEndpoint,
        cbw: ByteArray,
        expectedBytes: Int
    ): ByteArray {
        if (conn.bulkTransfer(outEp, cbw, cbw.size, TRANSFER_TIMEOUT_MS) < 0) {
            throw IllegalStateException("USB bulk transfer failed sending SCSI READ CBW.")
        }
        val data = ByteArray(expectedBytes)
        if (conn.bulkTransfer(inEp, data, expectedBytes, TRANSFER_TIMEOUT_MS) < 0) {
            throw IllegalStateException("USB bulk transfer failed reading SCSI data.")
        }
        val csw = ByteArray(UsbScsiBotProtocol.CSW_SIZE)
        if (conn.bulkTransfer(inEp, csw, csw.size, TRANSFER_TIMEOUT_MS) < UsbScsiBotProtocol.CSW_SIZE) {
            throw IllegalStateException("USB bulk transfer failed reading SCSI CSW.")
        }
        val (ok, _) = UsbScsiBotProtocol.parseCswStatus(csw)
        if (!ok) throw IllegalStateException("SCSI READ command returned non-zero device status.")
        return data
    }

    private fun executeScsiNoData(
        conn: UsbDeviceConnection,
        outEp: UsbEndpoint,
        inEp: UsbEndpoint,
        cbw: ByteArray
    ) {
        if (conn.bulkTransfer(outEp, cbw, cbw.size, TRANSFER_TIMEOUT_MS) < 0) {
            throw IllegalStateException("USB bulk transfer failed sending SCSI command.")
        }
        val csw = ByteArray(UsbScsiBotProtocol.CSW_SIZE)
        if (conn.bulkTransfer(inEp, csw, csw.size, TRANSFER_TIMEOUT_MS) < UsbScsiBotProtocol.CSW_SIZE) {
            throw IllegalStateException("USB bulk transfer failed reading SCSI CSW.")
        }
        val (ok, _) = UsbScsiBotProtocol.parseCswStatus(csw)
        if (!ok) throw IllegalStateException("SCSI command returned non-zero status.")
    }

    private fun extractUsbDevice(intent: Intent): UsbDevice? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(UsbManager.EXTRA_DEVICE, UsbDevice::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(UsbManager.EXTRA_DEVICE)
        }
    }

    private fun mapVendorName(vendorId: Int): String = when (vendorId) {
        0x0781 -> "SanDisk"
        0x0951 -> "Kingston"
        0x04E8 -> "Samsung"
        0x090C -> "Silicon Motion"
        0x154B -> "PNY"
        0x05DC -> "Lexar"
        0x13FE -> "Phison"
        0x1B1C -> "Corsair"
        0x8564 -> "Transcend"
        0x0BC2 -> "Seagate"
        0x1058 -> "Western Digital"
        else -> "USB Drive (0x${vendorId.toString(16).uppercase()})"
    }
}
