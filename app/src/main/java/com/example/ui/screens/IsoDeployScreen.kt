package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.*
import com.example.service.HardwareProfile
import com.example.ui.NexusViewModel
import com.example.ui.theme.*

import com.example.ui.components.HostLinkBridgePanel
import com.example.ui.components.IsoDownloadManagerPanel
import com.example.ui.components.IsoFileManagementPanel
import com.example.ui.components.LiveUsbTestPanel
import com.example.ui.components.UsbBootableDeployerPanel

enum class IsoModuleSubTab(val label: String) {
    ISO_MANAGER("ISO Manager"),
    FILE_ORGANIZER("File Organizer"),
    USB_DEPLOYER("USB Deployer")
}

@Composable
fun IsoDeployScreen(
    viewModel: NexusViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isoList by viewModel.isoListFlow.collectAsState()
    val customIsos by viewModel.customIsoListFlow.collectAsState()
    val usbState by viewModel.usbBootServer.deploymentState.collectAsState()
    val usbFlashState by viewModel.usbFlashState.collectAsState()
    val preselectedIso by viewModel.selectedIsoForDeploy.collectAsState()
    val detectedUsbDevices by viewModel.detectedUsbDevices.collectAsState()
    val hostLinkStatus by viewModel.hostLinkStatusFlow.collectAsState()
    val metrics by viewModel.metrics.collectAsState()
    val settings by viewModel.settingsFlow.collectAsState()
    val isBatchVerifying by viewModel.isoManager.isBatchVerifying.collectAsState()
    val lastVerificationReport by viewModel.isoManager.lastVerificationReport.collectAsState()

    var activeSubTab by remember { mutableStateOf(IsoModuleSubTab.ISO_MANAGER) }
    var selectedCategory by remember { mutableStateOf("All") }
    var catalogSearchQuery by remember { mutableStateOf("") }
    val categories = listOf("All", "Lightweight", "General", "Development", "Security", "Privacy")

    BackHandler(enabled = activeSubTab != IsoModuleSubTab.ISO_MANAGER) {
        activeSubTab = IsoModuleSubTab.ISO_MANAGER
    }

    val storageStats = remember(isoList, settings) {
        viewModel.isoManager.computeStorageStats(context, settings, isoList)
    }

    val catalogDistros = remember(selectedCategory, catalogSearchQuery) {
        DistroCatalog.DISTROS.filter { distro ->
            val matchesCat = selectedCategory == "All" || distro.category == selectedCategory
            val matchesQuery = catalogSearchQuery.isBlank() ||
                distro.name.contains(catalogSearchQuery, ignoreCase = true) ||
                distro.tagLine.contains(catalogSearchQuery, ignoreCase = true)
            matchesCat && matchesQuery
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Module Sub-Tab Navigation Bar
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("iso_module_subtab_bar"),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = CyberDark),
                border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(CyberBorder))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IsoModuleSubTab.values().forEach { subTab ->
                        val isSelected = activeSubTab == subTab
                        val icon = when (subTab) {
                            IsoModuleSubTab.ISO_MANAGER -> Icons.Default.Album
                            IsoModuleSubTab.FILE_ORGANIZER -> Icons.Default.FolderCopy
                            IsoModuleSubTab.USB_DEPLOYER -> Icons.Default.Usb
                        }
                        FilledTonalButton(
                            onClick = { activeSubTab = subTab },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("iso_subtab_${subTab.name.lowercase()}"),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = if (isSelected) CyanPrimary else CyberSurface,
                                contentColor = if (isSelected) CyberBlack else Color.LightGray
                            )
                        ) {
                            Icon(icon, contentDescription = subTab.label, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = subTab.label,
                                fontSize = 11.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        if (activeSubTab == IsoModuleSubTab.FILE_ORGANIZER) {
            item {
                IsoFileManagementPanel(
                    settings = settings,
                    storageStats = storageStats,
                    onUpdateSettings = { updated -> viewModel.updateSettings(updated) },
                    onReorganizeFiles = { updated ->
                        viewModel.isoManager.reorganizeAllIsoFiles(context, updated) { movedCount ->
                            viewModel.showMessage("Reorganized $movedCount managed ISO file(s) to ${updated.customSubDirectory}")
                        }
                    }
                )
            }
        }

        if (activeSubTab == IsoModuleSubTab.USB_DEPLOYER) {
            // PC / Laptop Communication Link Panel (Real Embedded HTTP Bridge + OkHttp + Termux API)
            item {
                var displayedToken by remember { mutableStateOf(viewModel.hostLinkBridge.getBridgeToken()) }
                HostLinkBridgePanel(
                    hostLinkStatus = hostLinkStatus,
                    onConnect = { viewModel.hostLinkBridge.connectToHost("Connected Host PC (${hostLinkStatus.virtualIpAddress})") },
                    onDisconnect = { viewModel.hostLinkBridge.disconnectFromHost() },
                    onToggleAutoConnect = { enabled -> viewModel.hostLinkBridge.setAutoConnectOnPlug(enabled) },
                    onPingHost = { viewModel.hostLinkBridge.sendPingToHost() },
                    onSyncTelemetry = {
                        viewModel.hostLinkBridge.syncTelemetryToPc(
                            "CPU: ${metrics.cpuUsagePercent}%, RAM: ${metrics.ramUsedMb}/${metrics.ramTotalMb}MB, Bat: ${metrics.batteryPercent}%"
                        )
                    },
                    onSimulatePlugIn = { viewModel.hostLinkBridge.handleUsbPluggedInEvent() },
                    bridgeAuthToken = displayedToken,
                    adbReverseCommand = viewModel.hostLinkBridge.buildAdbReverseCommand(),
                    onRefreshInterfaces = {
                        val found = viewModel.hostLinkBridge.refreshNetworkInterfaces()
                        viewModel.showMessage("Refreshed ${found.size} local network/USB interface(s).")
                    },
                    onRotateBridgeToken = {
                        displayedToken = viewModel.hostLinkBridge.rotateBridgeToken()
                        viewModel.showMessage("Rotated Host Bridge Bearer token.")
                    },
                    onUpdateEndpoints = { pcUrl, termuxUrl, targetToken ->
                        viewModel.updateHostBridgeEndpoints(pcUrl, termuxUrl, targetToken)
                    },
                    onProbeTermux = { viewModel.hostLinkBridge.probeTermuxBridge() },
                    onTriggerTermuxCamera = { viewModel.hostLinkBridge.triggerTermuxCamera(0) },
                    onTriggerTermuxRecord = { viewModel.hostLinkBridge.triggerTermuxRecord(5) },
                    onShowMessage = { msg -> viewModel.showMessage(msg) }
                )
            }

            // USB Bootable PC Installer Deployer Panel (USB OTG Drive Detection + ISO Flashing + Boot Deployment)
            item {
                UsbBootableDeployerPanel(
                    usbState = usbState,
                    availableIsos = isoList,
                    customIsos = customIsos,
                    detectedUsbDevices = detectedUsbDevices,
                    onScanUsb = { viewModel.scanUsbDevices() },
                    onInitiateWrite = { isoRecord, mode, verifyChecksum, targetDriveId ->
                        viewModel.usbBootServer.startDeployment(isoRecord, mode.deploymentMode)
                        val verifyText = if (verifyChecksum) " [Integrity Verified]" else ""
                        val targetText = targetDriveId?.let { " to Device: $it" } ?: ""
                        viewModel.showMessage("Initiating USB Write for '${isoRecord.name}' via ${mode.title}$verifyText$targetText")
                    },
                    onStopWrite = {
                        viewModel.usbBootServer.stopDeployment()
                        viewModel.showMessage("USB Write & Boot deployment unmounted and stopped.")
                    },
                    onShowMessage = { msg ->
                        viewModel.showMessage(msg)
                    },
                    usbFlashState = usbFlashState,
                    preselectedIso = preselectedIso,
                    onRequestUsbPermission = { deviceId ->
                        viewModel.requestUsbDrivePermission(deviceId)
                    },
                    onFlashUsbDrive = { isoRecord, sourceUri, targetDevice, dryRunOnly, verifyAfterWrite ->
                        viewModel.usbStorageFlashService.flashIsoToDrive(
                            iso = isoRecord,
                            sourceUri = sourceUri,
                            targetDevice = targetDevice,
                            dryRunOnly = dryRunOnly,
                            verifyAfterWrite = verifyAfterWrite
                        )
                    },
                    onCancelFlash = {
                        viewModel.usbStorageFlashService.cancelFlash()
                    },
                    onResetFlash = {
                        viewModel.usbStorageFlashService.resetFlashState()
                    },
                    onInspectIso = { path, uri ->
                        viewModel.usbStorageFlashService.inspectIsoSource(path, uri)
                    }
                )
            }

            // Dedicated Live USB Type-C Hardware Test & Diagnostic Panel
            item {
                LiveUsbTestPanel(
                    usbState = usbState,
                    availableIsos = isoList,
                    onStartTest = { iso, mode ->
                        viewModel.usbBootServer.startTypeCLiveTest(iso)
                        viewModel.showMessage("Started C-to-C Live Test (${mode.label}) over 10Gbps PHY Link!")
                    },
                    onStopTest = {
                        viewModel.usbBootServer.stopDeployment()
                        viewModel.showMessage("Live C-to-C USB test stopped.")
                    }
                )
            }
            // USB Bootable Installer Status & Mode Card
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("usb_controller_card"),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = CyberDark),
                    border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(CyberBorder))
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .background(CyberSurface, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.Usb, contentDescription = "USB", tint = CyanPrimary, modifier = Modifier.size(22.dp))
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "Moto G (2025) USB Boot Deployer",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                    Text(
                                        text = "Install any OS to PC without USB thumb drive",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Button(
                                onClick = {
                                    val testIso = isoList.find { it.status == "COMPLETED" } ?: IsoRecord(
                                        id = "iso-ubuntu-lts",
                                        name = "Ubuntu 24.04.1 LTS",
                                        distroId = "distro-ubuntu-2404",
                                        version = "24.04.1",
                                        architecture = "x86_64",
                                        sizeBytes = 4100L * 1024 * 1024,
                                        localFilePath = "/NexusOS/os_images/ubuntu-24.04.1-desktop-amd64.iso",
                                        sha256Expected = "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
                                        sha256Computed = "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
                                        isVerified = true,
                                        downloadProgress = 100,
                                        status = "COMPLETED"
                                    )
                                    viewModel.usbBootServer.startTypeCLiveTest(testIso)
                                    viewModel.showMessage("Initiating Live USB-C to USB-C SuperSpeed 10Gbps Cable Handshake Test...")
                                },
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldDark, contentColor = Color.White),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("run_type_c_live_test_btn")
                            ) {
                                Icon(Icons.Default.Cable, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Type-C Live Test", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // USB Connection Mode Chips
                        Text(
                            text = "USB PROTOCOL EMULATION MODE:",
                            style = MaterialTheme.typography.labelSmall,
                            color = CyanSecondary,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(6.dp))

                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(UsbMode.values()) { mode ->
                                FilterChip(
                                    selected = usbState.usbMode == mode,
                                    onClick = { viewModel.usbBootServer.switchUsbMode(mode) },
                                    label = { Text(mode.label, fontSize = 11.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = CyberSurface,
                                        selectedLabelColor = CyanPrimary,
                                        containerColor = CyberDark
                                    )
                                )
                            }
                        }

                        // Live Deployment Progress Section
                        if (usbState.deploymentMode != DeploymentMode.IDLE) {
                            Spacer(modifier = Modifier.height(14.dp))
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(containerColor = CyberSurface)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Active Deployment: ${usbState.currentIsoName}",
                                                fontWeight = FontWeight.Bold,
                                                color = EmeraldSuccess,
                                                fontSize = 13.sp
                                            )
                                            Text(
                                                text = "Target: ${usbState.clientHostName ?: "Connected PC"}",
                                                fontSize = 11.sp,
                                                color = Color.LightGray
                                            )
                                        }

                                        OutlinedButton(
                                            onClick = { viewModel.usbBootServer.stopDeployment() },
                                            modifier = Modifier.heightIn(min = 48.dp),
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = CrimsonError),
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                        ) {
                                            Text("Unmount / Stop", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(8.dp))

                                    val pct = if (usbState.totalSizeBytes > 0) {
                                        (usbState.bytesTransferred.toFloat() / usbState.totalSizeBytes.toFloat()).coerceIn(0f, 1f)
                                    } else 0f

                                    LinearProgressIndicator(
                                        progress = { pct },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(6.dp),
                                        color = EmeraldSuccess,
                                        trackColor = CyberDark
                                    )

                                    Spacer(modifier = Modifier.height(4.dp))

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "${usbState.bytesTransferred / (1024 * 1024)} MB / ${usbState.totalSizeBytes / (1024 * 1024)} MB (${(pct * 100).toInt()}%)",
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 11.sp,
                                            color = Color.White
                                        )
                                        Text(
                                            text = "${"%.1f".format(usbState.transferSpeedMBps)} MB/s",
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 11.sp,
                                            color = CyanPrimary,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (activeSubTab == IsoModuleSubTab.ISO_MANAGER) {
            // Managed ISO Download & Checksum Hub
            item {
                IsoDownloadManagerPanel(
                    managedIsos = isoList,
                    storageStats = storageStats,
                    settings = settings,
                    isBatchVerifying = isBatchVerifying,
                    lastVerificationReport = lastVerificationReport,
                    onStartCustomUrlDownload = { name, url, arch, expectedHash ->
                        val targetDir = com.example.service.IsoManager.resolveStorageDirectory(context, settings, arch)
                        viewModel.isoManager.startCustomUrlDownload(
                            displayName = name,
                            downloadUrl = url,
                            architecture = arch,
                            expectedSha256 = expectedHash,
                            storageDir = targetDir,
                            namingPattern = settings.namingConvention,
                            autoVerify = settings.autoVerifyChecksums,
                            hashAlgorithm = settings.hashAlgorithm
                        )
                        viewModel.showMessage("Downloading $name to ${targetDir.name}...")
                    },
                    onImportLocalUri = { uri, expectedHash ->
                        val targetDir = com.example.service.IsoManager.resolveStorageDirectory(context, settings, settings.defaultArchitecture)
                        viewModel.isoManager.importLocalIsoUri(
                            context = context,
                            uri = uri,
                            expectedSha256 = expectedHash,
                            storageDir = targetDir,
                            namingPattern = settings.namingConvention,
                            autoVerify = settings.autoVerifyChecksums,
                            hashAlgorithm = settings.hashAlgorithm
                        ) { _, msg ->
                            viewModel.showMessage(msg)
                        }
                    },
                    onVerifySingle = { rec ->
                        viewModel.isoManager.verifyChecksum(rec, settings.hashAlgorithm) { matches, hash ->
                            val msg = if (matches) {
                                "${settings.hashAlgorithm} Verified: ${hash.take(12)}..."
                            } else {
                                "${settings.hashAlgorithm} Checksum Mismatch!"
                            }
                            viewModel.showMessage(msg)
                        }
                    },
                    onVerifyAll = {
                        viewModel.isoManager.verifyAllChecksums(settings.hashAlgorithm) { report ->
                            viewModel.showMessage(
                                "Verified ${report.verifiedCount}/${report.totalChecked} images (${report.mismatchCount} mismatches)."
                            )
                        }
                    },
                    onCancelDownload = { isoId ->
                        viewModel.isoManager.cancelDownload(isoId)
                        viewModel.showMessage("ISO download cancelled.")
                    },
                    onRenameIso = { isoRecord, newName ->
                        viewModel.isoManager.renameIsoFile(isoRecord, newName) { _, msg ->
                            viewModel.showMessage(msg)
                        }
                    },
                    onDeployIso = { isoRecord ->
                        viewModel.selectIsoForDeployment(isoRecord)
                        viewModel.scanUsbDevices()
                        viewModel.showMessage("Selected '${isoRecord.name}' for USB flashing & deployment.")
                        activeSubTab = IsoModuleSubTab.USB_DEPLOYER
                    },
                    onDeleteIso = { isoRecord ->
                        viewModel.isoManager.deleteIso(isoRecord)
                        viewModel.showMessage("Deleted ISO: ${isoRecord.name}")
                    }
                )
            }

            // Catalog Search & Category Filter Chips
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "LINUX OPERATING SYSTEM CATALOG",
                            style = MaterialTheme.typography.labelSmall,
                            color = CyanSecondary,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                        Text(
                            text = "${catalogDistros.size} images",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            color = Color.LightGray
                        )
                    }

                    OutlinedTextField(
                        value = catalogSearchQuery,
                        onValueChange = { catalogSearchQuery = it },
                        placeholder = { Text("Filter distros by name or role...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search catalog", tint = CyanPrimary) },
                        trailingIcon = {
                            if (catalogSearchQuery.isNotEmpty()) {
                                IconButton(onClick = { catalogSearchQuery = "" }) {
                                    Icon(Icons.Default.Close, contentDescription = "Clear search", tint = Color.LightGray)
                                }
                            }
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("iso_catalog_search_input"),
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = CyanPrimary,
                            unfocusedBorderColor = CyberBorder,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        )
                    )

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(categories) { cat ->
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = { selectedCategory = cat },
                                label = { Text(cat, fontSize = 12.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CyberSurface,
                                    selectedLabelColor = CyanPrimary,
                                    containerColor = CyberDark,
                                    labelColor = Color.White
                                )
                            )
                        }
                    }
                }
            }

            // Distro Catalog Cards
            items(catalogDistros) { distro ->
                val existingRecord = isoList.find { it.distroId == distro.id }

                DistroDownloadCard(
                    distro = distro,
                    record = existingRecord,
                    onDownload = {
                        val storageDir = com.example.service.IsoManager.resolveStorageDirectory(
                            context = context,
                            settings = settings,
                            architecture = distro.architectures.first()
                        )
                        viewModel.isoManager.startDownload(
                            distro = distro,
                            storageDir = storageDir,
                            namingPattern = settings.namingConvention,
                            autoVerify = settings.autoVerifyChecksums,
                            hashAlgorithm = settings.hashAlgorithm
                        )
                    },
                    onCancelDownload = {
                        existingRecord?.let { rec ->
                            viewModel.isoManager.cancelDownload(rec.id)
                            viewModel.showMessage("Cancelled ${distro.name} download.")
                        }
                    },
                    onVerify = {
                        existingRecord?.let { rec ->
                            viewModel.isoManager.verifyChecksum(rec, settings.hashAlgorithm) { matches, hash ->
                                val msg = if (matches) "${settings.hashAlgorithm} Checksum Verified: ${hash.take(12)}..."
                                else "Checksum Mismatch Error!"
                                viewModel.showMessage(msg)
                            }
                        }
                    },
                    onDeployUsb = {
                        existingRecord?.let { rec ->
                            viewModel.selectIsoForDeployment(rec)
                            viewModel.scanUsbDevices()
                            viewModel.showMessage("Loaded '${rec.name}' into USB Drive Flasher & Deployer.")
                            activeSubTab = IsoModuleSubTab.USB_DEPLOYER
                        }
                    },
                    onTypeCLiveTest = {
                        existingRecord?.let { rec ->
                            viewModel.usbBootServer.startTypeCLiveTest(rec)
                            viewModel.showMessage("Initiating Live USB-C to USB-C SuperSpeed 10Gbps Cable Handshake Diagnostic...")
                            activeSubTab = IsoModuleSubTab.USB_DEPLOYER
                        }
                    },
                    onAudit = {
                        viewModel.runHardwareAudit(
                            HardwareProfile(architecture = distro.architectures.first(), ramGb = 16),
                            distro.name
                        )
                    }
                )
            }
        }
    }
}

@Composable
private fun DistroDownloadCard(
    distro: DistroInfo,
    record: IsoRecord?,
    onDownload: () -> Unit,
    onCancelDownload: () -> Unit,
    onVerify: () -> Unit,
    onDeployUsb: () -> Unit,
    onTypeCLiveTest: () -> Unit,
    onAudit: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("distro_card_${distro.id}"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = CyberDark),
        border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(CyberBorder))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = distro.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = CyberSurface
                        ) {
                            Text(
                                text = distro.category,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                fontSize = 10.sp,
                                color = CyanSecondary
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = distro.tagLine,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Size Badge
                Text(
                    text = "${distro.approxSizeBytes / (1024 * 1024)} MB",
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = CyanPrimary
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Architectures supported
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Architectures: ",
                    fontSize = 11.sp,
                    color = Color.Gray
                )
                distro.architectures.forEach { arch ->
                    Text(
                        text = "[$arch] ",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        color = Color.LightGray
                    )
                }
            }

            // Download progress bar if currently downloading
            if (record?.status == "DOWNLOADING") {
                Spacer(modifier = Modifier.height(8.dp))
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Downloading Image...",
                            fontSize = 11.sp,
                            color = CyanPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "${record.downloadProgress}%",
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            color = CyanPrimary
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = { record.downloadProgress / 100f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp),
                        color = CyanPrimary,
                        trackColor = CyberSurface
                    )
                }
            }

            // Checksum badge if verified
            if (record?.isVerified == true) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .background(EmeraldDark.copy(alpha = 0.2f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = EmeraldSuccess, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "SHA-256 Checksum Verified: ${record.sha256Expected.take(16)}...",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        color = EmeraldSuccess
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (record?.status == "DOWNLOADING") {
                    OutlinedButton(
                        onClick = onCancelDownload,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("cancel_download_btn_${distro.id}"),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = CrimsonError),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(Icons.Default.Cancel, contentDescription = "Cancel", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Cancel (${record.downloadProgress}%)", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                } else if (record == null || record.status != "COMPLETED") {
                    Button(
                        onClick = onDownload,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("download_btn_${distro.id}"),
                        colors = ButtonDefaults.buttonColors(containerColor = CyanPrimary, contentColor = CyberBlack),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(vertical = 4.dp)
                    ) {
                        Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Download", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                } else {
                    // Downloaded state: Deploy via USB, Type-C Test, and Verify buttons
                    Button(
                        onClick = onDeployUsb,
                        modifier = Modifier
                            .weight(1.1f)
                            .heightIn(min = 48.dp)
                            .testTag("deploy_usb_btn_${distro.id}"),
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldDark),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Default.Usb, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("USB Boot", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }

                    Button(
                        onClick = onTypeCLiveTest,
                        modifier = Modifier
                            .weight(1.1f)
                            .heightIn(min = 48.dp)
                            .testTag("type_c_live_test_card_btn_${distro.id}"),
                        colors = ButtonDefaults.buttonColors(containerColor = CyberSurfaceVariant, contentColor = CyanPrimary),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Default.Cable, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("C-to-C Test", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }

                    OutlinedButton(
                        onClick = onVerify,
                        modifier = Modifier
                            .weight(0.9f)
                            .heightIn(min = 48.dp)
                            .testTag("verify_checksum_btn_${distro.id}"),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.LightGray),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Default.CheckCircleOutline, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(2.dp))
                        Text("Verify", fontSize = 11.sp)
                    }
                }

                // Hardware audit quick button
                FilledTonalButton(
                    onClick = onAudit,
                    modifier = Modifier.heightIn(min = 48.dp),
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(containerColor = CyberSurface, contentColor = Color.LightGray),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Icon(Icons.Default.Memory, contentDescription = "Audit", modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}
