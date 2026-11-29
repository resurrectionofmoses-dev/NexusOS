package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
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
import com.example.ui.NexusTab
import com.example.ui.NexusViewModel
import com.example.ui.theme.*
import java.io.File

@Composable
fun IsoBuilderScreen(
    viewModel: NexusViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val packagingState by viewModel.isoBuilder.packagingState.collectAsState()
    val customIsos by viewModel.customIsoListFlow.collectAsState()
    val snapshots by viewModel.snapshotListFlow.collectAsState()

    // Config parameter state
    var configParams by remember { mutableStateOf(SystemConfigParams()) }
    var activeConfigTab by remember { mutableStateOf("BASE") } // BASE, USERS, PACKAGES, BOOT, SCRIPT
    var customPackageInput by remember { mutableStateOf("") }
    var showTemplateModal by remember { mutableStateOf(false) }

    val logListState = rememberLazyListState()

    // Auto-scroll build log to newest output
    LaunchedEffect(packagingState.logMessages.size) {
        if (packagingState.logMessages.isNotEmpty()) {
            logListState.animateScrollToItem(packagingState.logMessages.size - 1)
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Builder Header
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("iso_builder_header_card"),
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
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .background(CyberSurface, RoundedCornerShape(10.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Build, contentDescription = "Build", tint = CyanPrimary, modifier = Modifier.size(24.dp))
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Custom ISO Builder Engine",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Text(
                                    text = "Tailored installation image packager",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CyanSecondary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        AssistChip(
                            onClick = { showTemplateModal = !showTemplateModal },
                            label = { Text(if (showTemplateModal) "Hide Presets" else "Load Presets", fontSize = 11.sp, color = CyanPrimary) },
                            leadingIcon = { Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(14.dp), tint = CyanPrimary) },
                            colors = AssistChipDefaults.assistChipColors(containerColor = CyberSurface)
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Customize architecture, bootloader, packages, drivers, and user credentials, then trigger background packaging into an El Torito bootable ISO.",
                        fontSize = 11.sp,
                        color = Color.LightGray
                    )
                }
            }
        }

        // Template Presets Carousel (if expanded)
        if (showTemplateModal) {
            item {
                Text(
                    text = "SELECT CONFIGURATION PRESET TEMPLATE",
                    style = MaterialTheme.typography.labelSmall,
                    color = CyanSecondary,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    IsoConfigPresets.TEMPLATES.forEach { template ->
                        Card(
                            onClick = {
                                configParams = template.params
                                showTemplateModal = false
                                viewModel.showMessage("Loaded preset: ${template.title}")
                            },
                            modifier = Modifier
                                .width(220.dp)
                                .testTag("template_card_${template.id}"),
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = CyberDark),
                            border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(CyberBorder))
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(template.title, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = CyanPrimary)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(template.description, fontSize = 11.sp, color = Color.LightGray, maxLines = 3)
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.DownloadDone, contentDescription = null, tint = EmeraldSuccess, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("One-Tap Load", fontSize = 10.sp, color = EmeraldSuccess, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Real-Time Background Packaging Monitor Panel
        if (packagingState.isBuilding || packagingState.stage == IsoPackagingStage.COMPLETED || packagingState.stage == IsoPackagingStage.FAILED) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("packaging_monitor_panel"),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = CyberDark),
                    border = CardDefaults.outlinedCardBorder().copy(
                        brush = androidx.compose.ui.graphics.SolidColor(
                            when (packagingState.stage) {
                                IsoPackagingStage.COMPLETED -> EmeraldSuccess
                                IsoPackagingStage.FAILED -> CrimsonError
                                else -> CyanPrimary
                            }
                        )
                    )
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (packagingState.isBuilding) {
                                    CircularProgressIndicator(
                                        progress = { packagingState.progressPercent / 100f },
                                        modifier = Modifier.size(24.dp),
                                        color = CyanPrimary,
                                        trackColor = CyberSurface
                                    )
                                } else {
                                    Icon(
                                        imageVector = if (packagingState.stage == IsoPackagingStage.COMPLETED) Icons.Default.CheckCircle else Icons.Default.Error,
                                        contentDescription = null,
                                        tint = if (packagingState.stage == IsoPackagingStage.COMPLETED) EmeraldSuccess else CrimsonError,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = packagingState.stage.label,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                    Text(
                                        text = packagingState.currentFile,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.LightGray,
                                        maxLines = 1
                                    )
                                }
                            }

                            Row {
                                if (packagingState.isBuilding) {
                                    OutlinedButton(
                                        onClick = { viewModel.isoBuilder.cancelPackaging() },
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = CrimsonError),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                    ) {
                                        Text("Abort", fontSize = 11.sp)
                                    }
                                } else {
                                    FilledTonalButton(
                                        onClick = { viewModel.isoBuilder.resetPackagingState() },
                                        colors = ButtonDefaults.filledTonalButtonColors(containerColor = CyberSurface, contentColor = CyanPrimary),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                                    ) {
                                        Text("Dismiss", fontSize = 11.sp)
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Progress Gauge & ETA
                        LinearProgressIndicator(
                            progress = { packagingState.progressPercent / 100f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp),
                            color = when (packagingState.stage) {
                                IsoPackagingStage.COMPLETED -> EmeraldSuccess
                                IsoPackagingStage.FAILED -> CrimsonError
                                else -> CyanPrimary
                            },
                            trackColor = CyberSurface
                        )

                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Step ${packagingState.stage.stepIndex} of ${packagingState.stage.totalSteps} (${packagingState.progressPercent}%)",
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                color = Color.Gray
                            )
                            if (packagingState.isBuilding && packagingState.estimatedRemainingSeconds > 0) {
                                Text(
                                    text = "ETA: ~${packagingState.estimatedRemainingSeconds}s",
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = CyanSecondary
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Background Process Live Terminal Logs
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 130.dp)
                                .background(TerminalBg, RoundedCornerShape(8.dp))
                                .padding(8.dp)
                        ) {
                            LazyColumn(state = logListState) {
                                items(packagingState.logMessages) { log ->
                                    val color = when {
                                        log.contains("SUCCESS", ignoreCase = true) -> EmeraldSuccess
                                        log.contains("ERROR", ignoreCase = true) || log.contains("FAILED", ignoreCase = true) -> CrimsonError
                                        log.contains("VALIDATION") || log.contains("STAGE") -> AmberWarning
                                        else -> TerminalText
                                    }
                                    Text(
                                        text = log,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 11.sp,
                                        color = color
                                    )
                                }
                            }
                        }

                        // Completed Action: Deploy to USB
                        if (packagingState.stage == IsoPackagingStage.COMPLETED && packagingState.outputRecord != null) {
                            val record = packagingState.outputRecord!!
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(
                                onClick = {
                                    val deployRecord = IsoRecord(
                                        id = record.id,
                                        name = record.name,
                                        distroId = "custom",
                                        version = record.desktopProfile,
                                        architecture = record.architecture,
                                        sizeBytes = record.sizeBytes,
                                        localFilePath = record.outputPath,
                                        sha256Expected = record.sha256Checksum,
                                        sha256Computed = record.sha256Checksum,
                                        isVerified = true,
                                        downloadProgress = 100,
                                        status = "COMPLETED",
                                        isBuiltCustom = true
                                    )
                                    viewModel.usbBootServer.startDeployment(deployRecord, DeploymentMode.USB_MASS_STORAGE)
                                    viewModel.setTab(NexusTab.USB_DEPLOY)
                                },
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldDark),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Icon(Icons.Default.Usb, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Mount Packaged ISO to USB for PC Boot", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }

        // Live Configuration Summary & Footprint Estimate Banner
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("config_summary_card"),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = CyberDark),
                border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(CyberBorder))
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "IMAGE FOOTPRINT ESTIMATE",
                                style = MaterialTheme.typography.labelSmall,
                                color = CyanSecondary,
                                fontWeight = FontWeight.Bold
                            )
                            val estMb = 380 + (configParams.selectedPackages.size * 28) + (configParams.selectedDrivers.size * 35)
                            Text(
                                text = "~$estMb MB",
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Black,
                                fontFamily = FontFamily.Monospace,
                                color = EmeraldSuccess
                            )
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            Text("Arch: ${configParams.architecture}", fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = Color.White)
                            Text("Base: ${configParams.baseDistro}", fontSize = 11.sp, color = Color.LightGray)
                            Text("Packages: ${configParams.selectedPackages.size} | Drivers: ${configParams.selectedDrivers.size}", fontSize = 11.sp, color = CyanSecondary)
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Button(
                        onClick = {
                            val storageDir = File(context.filesDir, "custom_isos")
                            viewModel.isoBuilder.startBackgroundPackaging(
                                params = configParams,
                                storageDir = storageDir,
                                onComplete = {
                                    viewModel.showMessage("Custom ISO '${configParams.isoName}.iso' packaged successfully in background!")
                                }
                            )
                            viewModel.showMessage("Background packaging initiated. You can navigate the app freely.")
                        },
                        enabled = !packagingState.isBuilding,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("trigger_background_build_btn"),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = CyanPrimary, contentColor = CyberBlack)
                    ) {
                        Icon(Icons.Default.Layers, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (packagingState.isBuilding) "Background Process Packaging..." else "Package Installation Image",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }

        // Configuration Parameters Tab Bar
        item {
            ScrollableTabRow(
                selectedTabIndex = when (activeConfigTab) {
                    "BASE" -> 0
                    "USERS" -> 1
                    "PACKAGES" -> 2
                    "BOOT" -> 3
                    else -> 4
                },
                edgePadding = 0.dp,
                containerColor = Color.Transparent,
                divider = {},
                indicator = {}
            ) {
                listOf(
                    "BASE" to "1. Base & Profile",
                    "USERS" to "2. Users & Hostname",
                    "PACKAGES" to "3. Packages & Drivers",
                    "BOOT" to "4. Boot & Compression",
                    "SCRIPT" to "5. Init Script"
                ).forEach { (id, label) ->
                    val isSelected = activeConfigTab == id
                    FilterChip(
                        selected = isSelected,
                        onClick = { activeConfigTab = id },
                        label = { Text(label, fontSize = 11.sp, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal) },
                        modifier = Modifier
                            .padding(end = 6.dp)
                            .testTag("config_tab_$id"),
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

        // Tab Content 1: Base & Profile
        if (activeConfigTab == "BASE") {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = CyberDark),
                    border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(CyberBorder))
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("IMAGE NAME & IDENTITY:", style = MaterialTheme.typography.labelSmall, color = CyanSecondary, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(6.dp))

                        OutlinedTextField(
                            value = configParams.isoName,
                            onValueChange = { configParams = configParams.copy(isoName = it) },
                            label = { Text("Output Image Name (.iso)") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("iso_name_field"),
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = CyanPrimary, unfocusedBorderColor = CyberBorder)
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        // Base Distro selector
                        Text("Base Distribution:", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf("Alpine Linux 3.20", "Debian 12", "Arch Linux", "Ubuntu 24.04", "Fedora 40", "Kali Linux").forEach { distro ->
                                FilterChip(
                                    selected = configParams.baseDistro == distro,
                                    onClick = { configParams = configParams.copy(baseDistro = distro) },
                                    label = { Text(distro, fontSize = 11.sp) },
                                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = CyberSurface, selectedLabelColor = CyanPrimary)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Target Architecture
                        Text("Target Architecture:", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("x86_64", "aarch64", "riscv64", "armhf").forEach { arch ->
                                FilterChip(
                                    selected = configParams.architecture == arch,
                                    onClick = { configParams = configParams.copy(architecture = arch) },
                                    label = { Text(arch, fontSize = 11.sp, fontFamily = FontFamily.Monospace) },
                                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = CyberSurface, selectedLabelColor = CyanPrimary)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Workstation Profile
                        Text("Deployment & Workstation Profile:", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                "DevOps Container Host",
                                "Minimal Headless Server",
                                "Lightweight XFCE Desktop",
                                "Security & Forensic Suite",
                                "Cloud-Init DevOps Node"
                            ).forEach { profile ->
                                FilterChip(
                                    selected = configParams.desktopProfile == profile,
                                    onClick = { configParams = configParams.copy(desktopProfile = profile) },
                                    label = { Text(profile, fontSize = 11.sp) },
                                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = CyberSurface, selectedLabelColor = CyanPrimary)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Build Source mode
                        Text("Build Source Mode:", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = configParams.buildSource == "REPOSITORY",
                                onClick = { configParams = configParams.copy(buildSource = "REPOSITORY") },
                                label = { Text("Distro Repository (Clean)", fontSize = 11.sp) },
                                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = CyberSurface, selectedLabelColor = CyanPrimary)
                            )
                            FilterChip(
                                selected = configParams.buildSource == "SNAPSHOT",
                                onClick = { configParams = configParams.copy(buildSource = "SNAPSHOT") },
                                label = { Text("Snapshot Archive (${snapshots.size})", fontSize = 11.sp) },
                                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = CyberSurface, selectedLabelColor = CyanPrimary)
                            )
                        }
                    }
                }
            }
        }

        // Tab Content 2: Users & Identity
        if (activeConfigTab == "USERS") {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = CyberDark),
                    border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(CyberBorder))
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("SYSTEM IDENTITY & CREDENTIALS:", style = MaterialTheme.typography.labelSmall, color = CyanSecondary, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(8.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = configParams.hostname,
                                onValueChange = { configParams = configParams.copy(hostname = it) },
                                label = { Text("Hostname") },
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = CyanPrimary, unfocusedBorderColor = CyberBorder)
                            )

                            OutlinedTextField(
                                value = configParams.defaultUsername,
                                onValueChange = { configParams = configParams.copy(defaultUsername = it) },
                                label = { Text("User Account") },
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = CyanPrimary, unfocusedBorderColor = CyberBorder)
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        OutlinedTextField(
                            value = configParams.userPassword,
                            onValueChange = { configParams = configParams.copy(userPassword = it) },
                            label = { Text("Default Password") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = CyanPrimary, unfocusedBorderColor = CyberBorder)
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Grant Passwordless Sudo Privileges", fontSize = 12.sp, color = Color.White)
                            Switch(
                                checked = configParams.enableSudoPrivileges,
                                onCheckedChange = { configParams = configParams.copy(enableSudoPrivileges = it) },
                                colors = SwitchDefaults.colors(checkedThumbColor = EmeraldSuccess)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Enable OpenSSH Remote Daemon", fontSize = 12.sp, color = Color.White)
                            Switch(
                                checked = configParams.enableRootSsh,
                                onCheckedChange = { configParams = configParams.copy(enableRootSsh = it) },
                                colors = SwitchDefaults.colors(checkedThumbColor = CyanPrimary)
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        OutlinedTextField(
                            value = configParams.sshPublicKey,
                            onValueChange = { configParams = configParams.copy(sshPublicKey = it) },
                            label = { Text("Inject SSH Authorized Public Key (optional)") },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = { Text("ssh-ed25519 AAAAC3NzaC1lZDI1NTE5...") },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = CyanPrimary, unfocusedBorderColor = CyberBorder)
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        // Localization
                        Text("Localization (Keyboard & Timezone):", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("US (QWERTY)", "UK", "DE", "FR", "ES").forEach { kbd ->
                                FilterChip(
                                    selected = configParams.keyboardLayout == kbd,
                                    onClick = { configParams = configParams.copy(keyboardLayout = kbd) },
                                    label = { Text(kbd, fontSize = 11.sp) },
                                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = CyberSurface, selectedLabelColor = CyanPrimary)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Tab Content 3: Packages & Drivers
        if (activeConfigTab == "PACKAGES") {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = CyberDark),
                    border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(CyberBorder))
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("BUNDLED PACKAGES & REPOSITORIES:", style = MaterialTheme.typography.labelSmall, color = CyanSecondary, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(8.dp))

                        // Category by category package chips
                        IsoConfigPresets.PACKAGE_CATEGORIES.forEach { (categoryName, pkgList) ->
                            Text(categoryName, fontSize = 11.sp, color = Color.Gray, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                pkgList.forEach { pkg ->
                                    val isSelected = configParams.selectedPackages.contains(pkg)
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = {
                                            val current = configParams.selectedPackages.toMutableList()
                                            if (isSelected) current.remove(pkg) else current.add(pkg)
                                            configParams = configParams.copy(selectedPackages = current)
                                        },
                                        label = { Text(pkg, fontFamily = FontFamily.Monospace, fontSize = 10.sp) },
                                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = CyberSurface, selectedLabelColor = EmeraldSuccess)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                        }

                        // Custom Package Input
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = customPackageInput,
                                onValueChange = { customPackageInput = it },
                                placeholder = { Text("Add custom package name (e.g. clang, zfs)...") },
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = CyanPrimary, unfocusedBorderColor = CyberBorder)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = {
                                    val trimmed = customPackageInput.trim().lowercase()
                                    if (trimmed.isNotEmpty() && !configParams.selectedPackages.contains(trimmed)) {
                                        configParams = configParams.copy(selectedPackages = configParams.selectedPackages + trimmed)
                                        customPackageInput = ""
                                    }
                                },
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = CyanPrimary, contentColor = CyberBlack)
                            ) {
                                Text("Add")
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Hardware Drivers
                        Text("HARDWARE DRIVERS & FIRMWARE INJECTION:", style = MaterialTheme.typography.labelSmall, color = CyanSecondary, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(6.dp))

                        IsoConfigPresets.HARDWARE_DRIVERS.forEach { (driverName, driverDesc) ->
                            val isSelected = configParams.selectedDrivers.contains(driverName)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = isSelected,
                                    onCheckedChange = { checked ->
                                        val current = configParams.selectedDrivers.toMutableList()
                                        if (checked) {
                                            if (!current.contains(driverName)) current.add(driverName)
                                        } else {
                                            current.remove(driverName)
                                        }
                                        configParams = configParams.copy(selectedDrivers = current)
                                    },
                                    colors = CheckboxDefaults.colors(checkedColor = AmberWarning)
                                )
                                Column {
                                    Text(driverName, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                    Text(driverDesc, fontSize = 10.sp, color = Color.LightGray)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Tab Content 4: Bootloader & Storage
        if (activeConfigTab == "BOOT") {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = CyberDark),
                    border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(CyberBorder))
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("BOOTLOADER & KERNEL CONFIGURATION:", style = MaterialTheme.typography.labelSmall, color = CyanSecondary, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(8.dp))

                        // Bootloader
                        Text("Bootloader Architecture:", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("GRUB2 Hybrid (UEFI + BIOS)", "ISOLINUX MBR", "systemd-boot").forEach { bl ->
                                FilterChip(
                                    selected = configParams.bootloaderType == bl,
                                    onClick = { configParams = configParams.copy(bootloaderType = bl) },
                                    label = { Text(bl, fontSize = 11.sp) },
                                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = CyberSurface, selectedLabelColor = CyanPrimary)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Kernel Flavor
                        Text("Kernel Flavor:", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf("LTS Stable (Linux 6.6)", "Hardened Security", "Real-Time (PREEMPT_RT)", "Zen Low-Latency").forEach { kernel ->
                                FilterChip(
                                    selected = configParams.kernelFlavor == kernel,
                                    onClick = { configParams = configParams.copy(kernelFlavor = kernel) },
                                    label = { Text(kernel, fontSize = 11.sp) },
                                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = CyberSurface, selectedLabelColor = CyanPrimary)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Compression Strategy
                        Text("RootFS SquashFS Compression Strategy:", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf("XZ (Level 9 - Ultra)", "Zstandard (Fast Decompress)", "Gzip (Standard)", "LZO").forEach { comp ->
                                FilterChip(
                                    selected = configParams.compressionAlgorithm == comp,
                                    onClick = { configParams = configParams.copy(compressionAlgorithm = comp) },
                                    label = { Text(comp, fontSize = 11.sp) },
                                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = CyberSurface, selectedLabelColor = EmeraldSuccess)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        OutlinedTextField(
                            value = configParams.kernelBootArgs,
                            onValueChange = { configParams = configParams.copy(kernelBootArgs = it) },
                            label = { Text("Kernel Boot Arguments") },
                            modifier = Modifier.fillMaxWidth(),
                            textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace, color = TerminalText),
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = CyanPrimary, unfocusedBorderColor = CyberBorder)
                        )
                    }
                }
            }
        }

        // Tab Content 5: Init & Automation Script
        if (activeConfigTab == "SCRIPT") {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = CyberDark),
                    border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(CyberBorder))
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("POST-INSTALL AUTOMATION SCRIPT (init.sh):", style = MaterialTheme.typography.labelSmall, color = CyanSecondary, fontWeight = FontWeight.Bold)
                            Text("Shell Script", fontSize = 10.sp, fontFamily = FontFamily.Monospace, color = Color.Gray)
                        }
                        Spacer(modifier = Modifier.height(8.dp))

                        OutlinedTextField(
                            value = configParams.customScript,
                            onValueChange = { configParams = configParams.copy(customScript = it) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                                .testTag("custom_script_editor"),
                            textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace, color = TerminalText),
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = CyanPrimary, unfocusedBorderColor = CyberBorder)
                        )

                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "This script is executed automatically at first boot inside the live installation target environment.",
                            fontSize = 11.sp,
                            color = Color.LightGray
                        )
                    }
                }
            }
        }

        // Previously Built Custom ISOs Gallery
        item {
            Text(
                text = "PACKAGED INSTALLATION IMAGES (${customIsos.size})",
                style = MaterialTheme.typography.labelSmall,
                color = CyanSecondary,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )
            Spacer(modifier = Modifier.height(6.dp))

            if (customIsos.isEmpty()) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = CyberDark)
                ) {
                    Box(modifier = Modifier.padding(20.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = "No installation images packaged yet. Adjust configuration parameters above and tap 'Package Installation Image' to launch the background process.",
                            fontSize = 12.sp,
                            color = Color.LightGray,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                }
            } else {
                customIsos.forEach { iso ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .testTag("custom_iso_item_${iso.id}"),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = CyberDark),
                        border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(CyberBorder))
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = iso.name,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        fontSize = 14.sp
                                    )
                                    Text(
                                        text = "Base: ${iso.baseDistro} • Arch: ${iso.architecture} • ${iso.desktopProfile}",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "SHA-256: ${iso.sha256Checksum.take(20)}...",
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 10.sp,
                                        color = EmeraldSuccess
                                    )
                                }

                                Button(
                                    onClick = {
                                        val deployRecord = IsoRecord(
                                            id = iso.id,
                                            name = iso.name,
                                            distroId = "custom",
                                            version = iso.desktopProfile,
                                            architecture = iso.architecture,
                                            sizeBytes = iso.sizeBytes,
                                            localFilePath = iso.outputPath,
                                            sha256Expected = iso.sha256Checksum,
                                            sha256Computed = iso.sha256Checksum,
                                            isVerified = true,
                                            downloadProgress = 100,
                                            status = "COMPLETED",
                                            isBuiltCustom = true
                                        )
                                        viewModel.usbBootServer.startDeployment(deployRecord, DeploymentMode.USB_MASS_STORAGE)
                                        viewModel.setTab(NexusTab.USB_DEPLOY)
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldDark),
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Icon(Icons.Default.Usb, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Deploy USB", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
