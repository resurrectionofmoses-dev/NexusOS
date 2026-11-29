package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.UserSettings
import com.example.service.IsoManager
import com.example.service.IsoStorageStats
import com.example.ui.theme.*

/**
 * File Management Interface for configuring ISO storage paths, organizing file naming conventions,
 * and setting automated checksum validation policies.
 */
@Composable
fun IsoFileManagementPanel(
    settings: UserSettings,
    storageStats: IsoStorageStats,
    onUpdateSettings: (UserSettings) -> Unit,
    onReorganizeFiles: (UserSettings) -> Unit,
    modifier: Modifier = Modifier
) {
    var storageType by remember(settings.storageLocationType) { mutableStateOf(settings.storageLocationType) }
    var subDirectory by remember(settings.customSubDirectory) { mutableStateOf(settings.customSubDirectory) }
    var organizeByArch by remember(settings.organizeByArchSubfolders) { mutableStateOf(settings.organizeByArchSubfolders) }
    var namingPattern by remember(settings.namingConvention) { mutableStateOf(settings.namingConvention) }
    var autoVerify by remember(settings.autoVerifyChecksums) { mutableStateOf(settings.autoVerifyChecksums) }
    var hashAlgorithm by remember(settings.hashAlgorithm) { mutableStateOf(settings.hashAlgorithm) }

    val previewFile = remember(namingPattern) {
        IsoManager.previewFileName(namingPattern)
    }

    val previewPath = remember(storageType, subDirectory, organizeByArch, previewFile) {
        val baseLabel = when (storageType) {
            "DOCUMENTS" -> "AppDocuments"
            "EXTERNAL_SD" -> "ExternalAppStorage"
            else -> "AppVault"
        }
        val cleanSub = IsoManager.sanitizeSubDirectory(subDirectory)
        val archFolder = if (organizeByArch) "/x86_64" else ""
        "/$baseLabel/$cleanSub$archFolder/$previewFile"
    }

    fun buildUpdatedSettings(): UserSettings {
        val labelPrefix = when (storageType) {
            "DOCUMENTS" -> "System Documents"
            "EXTERNAL_SD" -> "External Storage"
            else -> "Internal Storage"
        }
        val cleanSub = IsoManager.sanitizeSubDirectory(subDirectory)
        return settings.copy(
            storageLocationType = storageType,
            customSubDirectory = cleanSub,
            storageLocation = "$labelPrefix: /$cleanSub",
            organizeByArchSubfolders = organizeByArch,
            namingConvention = namingPattern.ifBlank { "{distro}-{version}-{arch}.iso" },
            autoVerifyChecksums = autoVerify,
            hashAlgorithm = hashAlgorithm
        )
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("iso_file_management_panel"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = CyberDark),
        border = CardDefaults.outlinedCardBorder().copy(
            brush = Brush.horizontalGradient(listOf(CyanPrimary.copy(alpha = 0.7f), CyberBorder))
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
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
                        Icon(
                            imageVector = Icons.Default.FolderCopy,
                            contentDescription = "ISO File Manager",
                            tint = CyanPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "ISO Storage & File Organizer",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = "Configure storage directories & naming conventions",
                            style = MaterialTheme.typography.bodySmall,
                            color = CyanSecondary
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = CyberSurface
                ) {
                    Text(
                        text = "${storageStats.managedIsosFootprintMb} MB Used",
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = EmeraldSuccess
                    )
                }
            }

            // Storage Health & Resolved Location Summary
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = CyberSurface
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "ACTIVE STORAGE VOLUME",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = CyanSecondary
                        )
                        Text(
                            text = "${"%.1f".format(storageStats.freeSpaceGb)} GB Free / ${"%.1f".format(storageStats.totalSpaceGb)} GB",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            color = Color.LightGray
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    val usedRatio = if (storageStats.totalSpaceGb > 0f) {
                        ((storageStats.totalSpaceGb - storageStats.freeSpaceGb) / storageStats.totalSpaceGb).coerceIn(0f, 1f)
                    } else 0.4f
                    LinearProgressIndicator(
                        progress = { usedRatio },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp),
                        color = CyanPrimary,
                        trackColor = CyberDark
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = storageStats.resolvedDirectoryPath.ifBlank { "/data/user/0/NexusOS/files/os_images" },
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        color = TerminalText
                    )
                }
            }

            // Section 1: Storage Root & Path
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "1. STORAGE ROOT & DIRECTORY PATH",
                    style = MaterialTheme.typography.labelSmall,
                    color = CyanSecondary,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        Triple("INTERNAL", "App Internal Vault", Icons.Default.PhoneAndroid),
                        Triple("DOCUMENTS", "App Documents", Icons.Default.Description),
                        Triple("EXTERNAL_SD", "External App Storage", Icons.Default.SdStorage)
                    ).forEach { (typeKey, label, icon) ->
                        val selected = storageType == typeKey
                        FilterChip(
                            selected = selected,
                            onClick = {
                                storageType = typeKey
                                onUpdateSettings(buildUpdatedSettings().copy(storageLocationType = typeKey))
                            },
                            leadingIcon = {
                                Icon(icon, contentDescription = null, modifier = Modifier.size(15.dp))
                            },
                            label = { Text(label, fontSize = 11.sp) },
                            modifier = Modifier.testTag("storage_root_chip_${typeKey.lowercase()}"),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CyberSurfaceVariant,
                                selectedLabelColor = CyanPrimary,
                                containerColor = CyberSurface,
                                labelColor = Color.LightGray
                            )
                        )
                    }
                }

                OutlinedTextField(
                    value = subDirectory,
                    onValueChange = { subDirectory = it },
                    label = { Text("Relative Storage Subdirectory") },
                    placeholder = { Text("NexusOS/os_images") },
                    leadingIcon = {
                        Icon(Icons.Default.FolderOpen, contentDescription = null, tint = CyanPrimary)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("iso_subdirectory_input"),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CyanPrimary,
                        unfocusedBorderColor = CyberBorder,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    )
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Group into Architecture Subfolders",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                        Text(
                            text = "Automatically sort files into /x86_64, /aarch64 folders",
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = organizeByArch,
                        onCheckedChange = {
                            organizeByArch = it
                            onUpdateSettings(buildUpdatedSettings().copy(organizeByArchSubfolders = it))
                        },
                        modifier = Modifier.testTag("organize_arch_switch"),
                        colors = SwitchDefaults.colors(checkedThumbColor = CyanPrimary)
                    )
                }
            }

            HorizontalDivider(color = CyberBorder.copy(alpha = 0.5f))

            // Section 2: File Naming Convention Organizer
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "2. FILE NAMING CONVENTION ORGANIZER",
                    style = MaterialTheme.typography.labelSmall,
                    color = CyanSecondary,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp
                )

                // Preset templates
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IsoManager.NAMING_PRESETS.forEach { preset ->
                        FilterChip(
                            selected = namingPattern == preset,
                            onClick = { namingPattern = preset },
                            label = {
                                Text(
                                    text = preset,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.sp
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CyberSurfaceVariant,
                                selectedLabelColor = EmeraldSuccess,
                                containerColor = CyberSurface,
                                labelColor = Color.LightGray
                            )
                        )
                    }
                }

                OutlinedTextField(
                    value = namingPattern,
                    onValueChange = { namingPattern = it },
                    label = { Text("Custom Naming Pattern") },
                    leadingIcon = {
                        Icon(Icons.Default.DriveFileRenameOutline, contentDescription = null, tint = CyanPrimary)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("iso_naming_pattern_input"),
                    singleLine = true,
                    textStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace, fontSize = 12.sp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CyanPrimary,
                        unfocusedBorderColor = CyberBorder,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    )
                )

                // Token Insertion Chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Tokens:", fontSize = 10.sp, color = Color.Gray)
                    IsoManager.AVAILABLE_TOKENS.forEach { token ->
                        AssistChip(
                            onClick = {
                                val base = namingPattern.removeSuffix(".iso").removeSuffix(".img")
                                namingPattern = if (base.isBlank()) "$token.iso" else "$base-$token.iso"
                            },
                            label = { Text(token, fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = CyanPrimary) },
                            colors = AssistChipDefaults.assistChipColors(containerColor = CyberSurface)
                        )
                    }
                }

                // Live Preview Box
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp),
                    color = TerminalBg
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = "LIVE OUTPUT PATH PREVIEW:",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = TerminalDim
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = previewPath,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            color = TerminalText
                        )
                    }
                }
            }

            HorizontalDivider(color = CyberBorder.copy(alpha = 0.5f))

            // Section 3: Automated Checksum Policy
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "3. AUTOMATED INTEGRITY & CHECKSUM POLICY",
                    style = MaterialTheme.typography.labelSmall,
                    color = CyanSecondary,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Auto-Verify Hash After Download / Import",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                        Text(
                            text = "Automatically validate disk image digest on completion",
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = autoVerify,
                        onCheckedChange = {
                            autoVerify = it
                            onUpdateSettings(buildUpdatedSettings().copy(autoVerifyChecksums = it))
                        },
                        modifier = Modifier.testTag("auto_verify_checksum_switch"),
                        colors = SwitchDefaults.colors(checkedThumbColor = EmeraldSuccess)
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Digest Algorithm:", fontSize = 11.sp, color = Color.LightGray)
                    listOf("SHA-256", "SHA-512").forEach { algo ->
                        FilterChip(
                            selected = hashAlgorithm == algo,
                            onClick = {
                                hashAlgorithm = algo
                                onUpdateSettings(buildUpdatedSettings().copy(hashAlgorithm = algo))
                            },
                            label = { Text(algo, fontFamily = FontFamily.Monospace, fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CyberSurfaceVariant,
                                selectedLabelColor = CyanPrimary,
                                containerColor = CyberSurface,
                                labelColor = Color.LightGray
                            )
                        )
                    }
                }
            }

            // Action Buttons: Save Settings & Reorganize Existing Managed Files
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { onUpdateSettings(buildUpdatedSettings()) },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("save_iso_storage_config_btn"),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = CyanPrimary)
                ) {
                    Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Save Config", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }

                Button(
                    onClick = {
                        val updated = buildUpdatedSettings()
                        onUpdateSettings(updated)
                        onReorganizeFiles(updated)
                    },
                    modifier = Modifier
                        .weight(1.3f)
                        .height(48.dp)
                        .testTag("apply_reorganize_isos_btn"),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CyanPrimary,
                        contentColor = CyberBlack
                    )
                ) {
                    Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Apply & Reorganize", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        }
    }
}
