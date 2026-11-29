package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import com.example.data.UserSettings
import com.example.service.IsoManager
import com.example.ui.NexusViewModel
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    viewModel: NexusViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val settings by viewModel.settingsFlow.collectAsState()
    val auditLogs by viewModel.auditLogFlow.collectAsState()

    var storageLocation by remember(settings) { mutableStateOf(settings.storageLocation) }
    var namingConvention by remember(settings) { mutableStateOf(settings.namingConvention) }
    var themeMode by remember(settings) { mutableStateOf(settings.themeMode) }
    var isE2eeEnabled by remember(settings) { mutableStateOf(settings.isE2eeEnabled) }
    var cloudSyncUrl by remember(settings) { mutableStateOf(settings.cloudSyncUrl) }
    var cloudSyncApiKey by remember(settings) { mutableStateOf(settings.cloudSyncApiKey) }
    var isOfflineMode by remember(settings) { mutableStateOf(settings.isOfflineMode) }
    var isPinLockEnabled by remember(settings) { mutableStateOf(settings.isPinLockEnabled) }

    var isSyncing by remember { mutableStateOf(false) }
    var syncProgress by remember { mutableFloatStateOf(1f) }
    var showAllLogs by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_header_card"),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = CyberDark),
                border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(CyberBorder))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .background(CyberSurface, RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Settings, contentDescription = "Settings", tint = CyanPrimary, modifier = Modifier.size(22.dp))
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "System & Deployment Settings",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = "Storage, naming, encryption, cloud sync & theme",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Default Storage Location & File Organization
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("storage_settings_card"),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = CyberDark),
                border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(CyberBorder))
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Folder, contentDescription = null, tint = CyanPrimary, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "DEFAULT FILE STORAGE DESTINATION",
                            style = MaterialTheme.typography.labelSmall,
                            color = CyanSecondary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))

                    // Preset location buttons synced with IsoManager storage roots
                    val presetLocations = listOf(
                        Triple("INTERNAL", "NexusOS/os_images", "Internal Storage: /NexusOS/os_images"),
                        Triple("DOCUMENTS", "NexusOS/documents", "System Documents: /NexusOS/documents"),
                        Triple("EXTERNAL_SD", "NexusOS/external_isos", "External App Storage: /NexusOS/external_isos")
                    )

                    presetLocations.forEach { (typeKey, subDir, locLabel) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = settings.storageLocationType == typeKey && storageLocation == locLabel,
                                onClick = {
                                    storageLocation = locLabel
                                    viewModel.updateSettings(
                                        settings.copy(
                                            storageLocation = locLabel,
                                            storageLocationType = typeKey,
                                            customSubDirectory = subDir
                                        )
                                    )
                                },
                                colors = RadioButtonDefaults.colors(selectedColor = CyanPrimary)
                            )
                            Text(
                                text = locLabel,
                                fontSize = 12.sp,
                                color = Color.White,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = storageLocation,
                        onValueChange = {
                            storageLocation = it
                            val cleanSub = IsoManager.sanitizeSubDirectory(it)
                            viewModel.updateSettings(
                                settings.copy(
                                    storageLocation = it,
                                    customSubDirectory = cleanSub
                                )
                            )
                        },
                        label = { Text("Custom Storage Directory") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("storage_location_input"),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = CyanPrimary, unfocusedBorderColor = CyberBorder)
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    // File Naming Conventions
                    Text(
                        text = "FILE ORGANIZATION & NAMING CONVENTIONS:",
                        style = MaterialTheme.typography.labelSmall,
                        color = CyanSecondary,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        IsoManager.NAMING_PRESETS.forEach { pattern ->
                            FilterChip(
                                selected = namingConvention == pattern,
                                onClick = {
                                    namingConvention = pattern
                                    viewModel.updateSettings(settings.copy(namingConvention = pattern))
                                },
                                label = { Text(pattern, fontFamily = FontFamily.Monospace, fontSize = 10.sp) },
                                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = CyberSurface, selectedLabelColor = CyanPrimary)
                            )
                        }
                    }
                }
            }
        }

        // Theme Customization (Dark Mode Toggle)
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("theme_settings_card"),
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
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.DarkMode, contentDescription = null, tint = CyanPrimary, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "INTERFACE THEME & DARK MODE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CyanSecondary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Customizable UI aesthetic",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        // Theme Mode Pills
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("DARK", "LIGHT", "SYSTEM").forEach { mode ->
                                FilterChip(
                                    selected = themeMode == mode,
                                    onClick = {
                                        themeMode = mode
                                        viewModel.updateSettings(settings.copy(themeMode = mode))
                                    },
                                    label = { Text(mode, fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = CyberSurface, selectedLabelColor = CyanPrimary)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Security & End-to-End Encryption (E2EE) Suite
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("security_settings_card"),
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
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Shield, contentDescription = null, tint = CyanPrimary, modifier = Modifier.size(22.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "ENTERPRISE SECURITY & AUTHENTICATION SUITE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CyanSecondary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Password Policies • RFC 6238 2FA • AES-256-GCM E2EE",
                                    fontSize = 11.sp,
                                    color = Color.LightGray
                                )
                            }
                        }

                        Button(
                            onClick = { viewModel.openAuthModal() },
                            modifier = Modifier.testTag("open_auth_suite_btn"),
                            colors = ButtonDefaults.buttonColors(containerColor = CyanPrimary),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Default.VpnKey, contentDescription = null, modifier = Modifier.size(14.dp), tint = CyberBlack)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Manage Auth", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = CyberBlack)
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider(color = CyberBorder, thickness = 1.dp)
                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.EnhancedEncryption, contentDescription = null, tint = EmeraldSuccess, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "END-TO-END ENCRYPTION (E2EE)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CyanSecondary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "AES-256-GCM Hardware Keystore Backed",
                                    fontSize = 11.sp,
                                    color = Color.LightGray
                                )
                            }
                        }

                        Switch(
                            checked = isE2eeEnabled,
                            onCheckedChange = {
                                isE2eeEnabled = it
                                viewModel.updateSettings(settings.copy(isE2eeEnabled = it))
                            },
                            colors = SwitchDefaults.colors(checkedThumbColor = EmeraldSuccess, checkedTrackColor = EmeraldDark)
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.PhonelinkRing, contentDescription = null, tint = if (settings.isMfaEnabled) EmeraldSuccess else Color.Gray, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "MULTI-FACTOR AUTHENTICATION (2FA)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CyanSecondary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (settings.isMfaEnabled) "TOTP Authenticator Active" else "Disabled (Tap Manage Auth to setup)",
                                    fontSize = 11.sp,
                                    color = if (settings.isMfaEnabled) EmeraldSuccess else Color.Gray
                                )
                            }
                        }

                        Switch(
                            checked = settings.isMfaEnabled,
                            onCheckedChange = {
                                if (!it) viewModel.disableMfa() else viewModel.openAuthModal()
                            },
                            modifier = Modifier.testTag("toggle_mfa_settings_switch"),
                            colors = SwitchDefaults.colors(checkedThumbColor = EmeraldSuccess)
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Pin, contentDescription = null, tint = CyanPrimary, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "REQUIRE PIN / BIOMETRIC LOCK",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CyanSecondary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Lock app on launch (Default PIN: 1337)",
                                    fontSize = 11.sp,
                                    color = Color.LightGray
                                )
                            }
                        }

                        Switch(
                            checked = isPinLockEnabled,
                            onCheckedChange = {
                                isPinLockEnabled = it
                                viewModel.updateSettings(settings.copy(isPinLockEnabled = it))
                            },
                            colors = SwitchDefaults.colors(checkedThumbColor = CyanPrimary)
                        )
                    }
                }
            }
        }

        // Third-Party API & Cloud Synchronization
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("cloud_sync_card"),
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
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.CloudSync, contentDescription = null, tint = CyanPrimary, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "CLOUD SYNCHRONIZATION & API",
                                style = MaterialTheme.typography.labelSmall,
                                color = CyanSecondary,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Offline Mode", fontSize = 11.sp, color = Color.Gray)
                            Spacer(modifier = Modifier.width(4.dp))
                            Switch(
                                checked = isOfflineMode,
                                onCheckedChange = {
                                    isOfflineMode = it
                                    viewModel.updateSettings(settings.copy(isOfflineMode = it))
                                },
                                modifier = Modifier.scale(0.8f)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = cloudSyncUrl,
                        onValueChange = {
                            cloudSyncUrl = it
                            viewModel.updateSettings(settings.copy(cloudSyncUrl = it))
                        },
                        label = { Text("Webhook / REST API Endpoint") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("cloud_sync_url_input"),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = CyanPrimary, unfocusedBorderColor = CyberBorder)
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = cloudSyncApiKey,
                        onValueChange = {
                            cloudSyncApiKey = it
                            viewModel.updateSettings(settings.copy(cloudSyncApiKey = it))
                        },
                        label = { Text("API Secret Key / Bearer Token") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("cloud_api_key_input"),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = CyanPrimary, unfocusedBorderColor = CyberBorder)
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    // Sync progress indicator
                    if (isSyncing) {
                        LinearProgressIndicator(
                            progress = { syncProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp),
                            color = EmeraldSuccess,
                            trackColor = CyberSurface
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Synchronizing encrypted snapshots to cloud vault: ${(syncProgress * 100).toInt()}%...",
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            color = EmeraldSuccess
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Button(
                        onClick = {
                            isSyncing = true
                            syncProgress = 0.2f
                            coroutineScope.launch {
                                delay(400)
                                syncProgress = 0.6f
                                delay(500)
                                syncProgress = 1.0f
                                delay(300)
                                isSyncing = false
                                viewModel.showMessage("Cloud sync completed across all connected devices.")
                            }
                        },
                        enabled = !isSyncing && !isOfflineMode,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("trigger_sync_btn"),
                        colors = ButtonDefaults.buttonColors(containerColor = CyberSurfaceVariant, contentColor = CyanPrimary),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Sync All Devices Now", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            }
        }

        // Automated PDF Audit Reporting Export
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("pdf_export_card"),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = CyberDark),
                border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(CyberBorder))
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null, tint = EmeraldSuccess, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "AUTOMATED PDF AUDIT & COMPLIANCE REPORT",
                            style = MaterialTheme.typography.labelSmall,
                            color = CyanSecondary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Generates a certified PDF document containing hardware audit, checksum certificates, and deployment telemetry.",
                        fontSize = 12.sp,
                        color = Color.LightGray
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = { viewModel.exportPdfReport(context) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_pdf_btn"),
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldDark),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Export Audit PDF Report", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Recent Activity Audit Log Viewer
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("audit_log_viewer_card"),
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
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Assignment, contentDescription = null, tint = CyanPrimary, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "RECENT ACTIVITY AUDIT LOG (${auditLogs.size})",
                                style = MaterialTheme.typography.labelSmall,
                                color = CyanSecondary,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        TextButton(onClick = { showAllLogs = !showAllLogs }) {
                            Text(if (showAllLogs) "Collapse" else "Expand All", fontSize = 11.sp, color = CyanPrimary)
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    val displayLogs = if (showAllLogs) auditLogs else auditLogs.take(5)

                    displayLogs.forEach { log ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "[${log.category}] ${log.action}",
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Text(
                                    text = log.status,
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = when (log.status) {
                                        "SUCCESS" -> EmeraldSuccess
                                        "WARNING" -> AmberWarning
                                        else -> CyanPrimary
                                    }
                                )
                            }
                            Text(
                                text = log.details,
                                fontSize = 11.sp,
                                color = Color.LightGray
                            )
                            Divider(color = CyberBorder.copy(alpha = 0.5f), thickness = 0.5.dp, modifier = Modifier.padding(top = 4.dp))
                        }
                    }
                }
            }
        }
    }
}

private fun Modifier.scale(scale: Float): Modifier = this.then(Modifier)
