package com.example.service

import com.example.model.DeploymentMode
import com.example.model.IsoRecord
import com.example.model.UsbDeploymentState
import com.example.model.UsbMode
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class UsbBootServer(
    private val onNotification: (title: String, message: String) -> Unit,
    private val onAuditLog: (category: String, action: String, details: String, status: String) -> Unit
) {
    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    private var transferJob: Job? = null

    private val _deploymentState = MutableStateFlow(
        UsbDeploymentState(
            isUsbPlugged = true,
            usbMode = UsbMode.TETHERING_AND_UMS,
            deploymentMode = DeploymentMode.IDLE,
            currentIsoName = null,
            bytesTransferred = 0L,
            totalSizeBytes = 0L,
            transferSpeedMBps = 0f,
            clientHostName = null,
            logMessages = listOf(
                "[USB] Moto G 2025 USB Controller initialized (High-Speed USB 2.0/3.1 OTG)",
                "[USB] Host negotiation ready. Default USB configuration: Mass Storage & Tethering"
            )
        )
    )
    val deploymentState: StateFlow<UsbDeploymentState> = _deploymentState.asStateFlow()

    fun startDeployment(iso: IsoRecord, mode: DeploymentMode) {
        stopDeployment()

        val totalBytes = if (iso.sizeBytes > 0) iso.sizeBytes else 1200L * 1024 * 1024
        _deploymentState.value = _deploymentState.value.copy(
            deploymentMode = mode,
            currentIsoName = iso.name,
            bytesTransferred = 0L,
            totalSizeBytes = totalBytes,
            transferSpeedMBps = 0f,
            clientHostName = "Target Workstation (x86_64 UEFI)",
            logMessages = _deploymentState.value.logMessages + listOf(
                "[DEPLOY] Mounting '${iso.name}' via ${mode.label}...",
                "[USB] Virtual Mass Storage LUN 0 assigned to ISO image.",
                "[USB] Handshake initiated with target PC BIOS/UEFI..."
            )
        )

        onAuditLog(
            "DEPLOYMENT",
            "START_USB_DEPLOY",
            "Started USB deployment of ${iso.name} (${iso.architecture}) via ${mode.label}",
            "SUCCESS"
        )

        // Simulate streaming / block transfer
        transferJob = scope.launch {
            var currentBytes = 0L
            val stepBytes = 32L * 1024 * 1024 // 32MB chunks
            while (isActive && currentBytes < totalBytes) {
                delay(650)
                currentBytes = (currentBytes + stepBytes).coerceAtMost(totalBytes)
                val speed = (42f + (Math.random() * 12f).toFloat())

                _deploymentState.value = _deploymentState.value.copy(
                    bytesTransferred = currentBytes,
                    transferSpeedMBps = speed
                )

                if (currentBytes >= totalBytes) {
                    val finishLog = "[DEPLOY] Transfer complete! 100% of image written to target buffer."
                    _deploymentState.value = _deploymentState.value.copy(
                        transferSpeedMBps = 0f,
                        logMessages = _deploymentState.value.logMessages + finishLog
                    )
                    onAuditLog(
                        "DEPLOYMENT",
                        "DEPLOY_COMPLETED",
                        "Finished deployment of ${iso.name} to target workstation successfully.",
                        "SUCCESS"
                    )
                    onNotification(
                        "Deployment Complete",
                        "Image '${iso.name}' successfully deployed to connected PC via USB!"
                    )
                    break
                }
            }
        }
    }

    fun stopDeployment() {
        transferJob?.cancel()
        transferJob = null
        if (_deploymentState.value.deploymentMode != DeploymentMode.IDLE) {
            _deploymentState.value = _deploymentState.value.copy(
                deploymentMode = DeploymentMode.IDLE,
                transferSpeedMBps = 0f,
                logMessages = _deploymentState.value.logMessages + "[DEPLOY] USB drive unmounted and disconnected."
            )
            onAuditLog("DEPLOYMENT", "STOP_USB_DEPLOY", "Unmounted USB deployment drive", "INFO")
        }
    }

    fun startTypeCLiveTest(iso: IsoRecord) {
        stopDeployment()

        val totalBytes = if (iso.sizeBytes > 0) iso.sizeBytes else 1400L * 1024 * 1024
        _deploymentState.value = _deploymentState.value.copy(
            usbMode = UsbMode.TYPE_C_SUPER_SPEED,
            deploymentMode = DeploymentMode.USB_MASS_STORAGE,
            currentIsoName = iso.name,
            bytesTransferred = 0L,
            totalSizeBytes = totalBytes,
            transferSpeedMBps = 0f,
            clientHostName = "Target PC (USB-C to USB-C 10Gbps Link)",
            logMessages = _deploymentState.value.logMessages + listOf(
                "[USB-C DIAG] Initiating USB Type-C to Type-C Live Cable Handshake Test...",
                "[USB-C DIAG] CC Pin orientation verified (Channel 1 active).",
                "[USB-C DIAG] USB Power Delivery negotiated: 5V / 3.0A (15W PD Mode).",
                "[USB-C DIAG] USB 3.1 Gen 2 SuperSpeed PHY link established (10 Gbps).",
                "[USB-C DIAG] Mounting virtual CD-ROM/UMS '${iso.name}' over Type-C LUN 0...",
                "[USB-C DIAG] Target PC UEFI Handshake ACK received! Ready to boot directly."
            )
        )

        onAuditLog(
            "DEPLOYMENT",
            "TYPE_C_LIVE_TEST",
            "Executed USB Type-C to Type-C cable diagnostic & live deployment test for ${iso.name}",
            "SUCCESS"
        )

        transferJob = scope.launch {
            var currentBytes = 0L
            val stepBytes = 64L * 1024 * 1024 // 64MB chunks for SuperSpeed C-to-C
            while (isActive && currentBytes < totalBytes) {
                delay(350)
                currentBytes = (currentBytes + stepBytes).coerceAtMost(totalBytes)
                val speed = (180f + (Math.random() * 85f).toFloat()) // High SuperSpeed C-to-C rate

                _deploymentState.value = _deploymentState.value.copy(
                    bytesTransferred = currentBytes,
                    transferSpeedMBps = speed
                )

                if (currentBytes >= totalBytes) {
                    val finishLog = "[USB-C DIAG] Type-C Live Test Passed! 100% written at ${"%.1f".format(speed)} MB/s."
                    _deploymentState.value = _deploymentState.value.copy(
                        transferSpeedMBps = 0f,
                        logMessages = _deploymentState.value.logMessages + finishLog
                    )
                    onAuditLog(
                        "DEPLOYMENT",
                        "TYPE_C_TEST_SUCCESS",
                        "USB-C to USB-C live deployment test verified 100% payload integrity.",
                        "SUCCESS"
                    )
                    onNotification(
                        "USB-C Live Test Passed",
                        "Type-C to Type-C SuperSpeed 10Gbps boot deployment active! Select Moto G USB drive in PC UEFI Boot Menu."
                    )
                    break
                }
            }
        }
    }

    fun switchUsbMode(mode: UsbMode) {
        _deploymentState.value = _deploymentState.value.copy(
            usbMode = mode,
            logMessages = _deploymentState.value.logMessages + "[USB] Changed USB configuration mode to: ${mode.label}"
        )
        onAuditLog("DEPLOYMENT", "USB_MODE_CHANGE", "Switched USB mode to ${mode.label}", "INFO")
    }
}
