package com.example.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.UserSettings
import com.example.model.IsoRecord
import com.example.service.IsoBatchVerificationReport
import com.example.service.IsoStorageStats
import com.example.ui.theme.*
import java.io.File

/**
 * Disk Image Download & Integrity Management Hub:
 * - Overview of managed ISO inventory & verification status
 * - Batch automated checksum validation ("Verify All")
 * - Custom HTTP/HTTPS ISO URL downloader dialog
 * - Zero-permission SAF local ISO importer with automatic SHA-256 verification
 * - Individual managed ISO cards with live progress, expected vs computed hash details, rename, verify, deploy, and delete
 */
@Composable
fun IsoDownloadManagerPanel(
    managedIsos: List<IsoRecord>,
    storageStats: IsoStorageStats,
    settings: UserSettings,
    isBatchVerifying: Boolean,
    lastVerificationReport: IsoBatchVerificationReport?,
    onStartCustomUrlDownload: (name: String, url: String, arch: String, expectedHash: String) -> Unit,
    onImportLocalUri: (uri: Uri, expectedHash: String) -> Unit,
    onVerifySingle: (IsoRecord) -> Unit,
    onVerifyAll: () -> Unit,
    onCancelDownload: (String) -> Unit,
    onRenameIso: (IsoRecord, String) -> Unit,
    onDeployIso: (IsoRecord) -> Unit,
    onDeleteIso: (IsoRecord) -> Unit,
    modifier: Modifier = Modifier
) {
    var showCustomUrlDialog by remember { mutableStateOf(false) }
    var showImportHashDialog by remember { mutableStateOf(false) }
    var pendingImportUri by remember { mutableStateOf<Uri?>(null) }
    var renameTargetIso by remember { mutableStateOf<IsoRecord?>(null) }
    var expandedIsoId by remember { mutableStateOf<String?>(null) }

    val localIsoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            pendingImportUri = uri
            showImportHashDialog = true
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("iso_download_manager_panel"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Hub Header & Automated Integrity Actions
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = CyberDark),
            border = CardDefaults.outlinedCardBorder().copy(
                brush = Brush.horizontalGradient(listOf(EmeraldSuccess.copy(alpha = 0.7f), CyberBorder))
            )
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .background(CyberSurface, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.VerifiedUser,
                                contentDescription = "ISO Integrity & Downloads",
                                tint = EmeraldSuccess,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Managed ISO Vault & Checksums",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = "${storageStats.verifiedCount}/${storageStats.totalManagedCount} images verified (${settings.hashAlgorithm})",
                                style = MaterialTheme.typography.bodySmall,
                                color = EmeraldSuccess
                            )
                        }
                    }

                    // Batch Verify Button
                    FilledTonalButton(
                        onClick = onVerifyAll,
                        enabled = !isBatchVerifying && managedIsos.any { it.status == "COMPLETED" || it.status == "BUILT_CUSTOM" },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("verify_all_isos_btn"),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = EmeraldDark.copy(alpha = 0.35f),
                            contentColor = EmeraldSuccess
                        ),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        if (isBatchVerifying) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = EmeraldSuccess,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Verifying...", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        } else {
                            Icon(Icons.Default.FactCheck, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Verify All", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // Quick Import & Custom URL Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { showCustomUrlDialog = true },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("open_custom_url_download_btn"),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = CyanPrimary, contentColor = CyberBlack)
                    ) {
                        Icon(Icons.Default.AddLink, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Download URL", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }

                    OutlinedButton(
                        onClick = {
                            localIsoPickerLauncher.launch(
                                arrayOf("application/x-iso9660-image", "application/octet-stream", "*/*")
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("import_local_iso_btn"),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = CyanPrimary)
                    ) {
                        Icon(Icons.Default.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Import Local ISO", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }

                // Batch Verification Report Banner
                AnimatedVisibility(visible = lastVerificationReport != null) {
                    lastVerificationReport?.let { report ->
                        val allPassed = report.mismatchCount == 0
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            color = if (allPassed) EmeraldDark.copy(alpha = 0.2f) else CrimsonError.copy(alpha = 0.2f)
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (allPassed) Icons.Default.CheckCircle else Icons.Default.Warning,
                                    contentDescription = null,
                                    tint = if (allPassed) EmeraldSuccess else CrimsonError,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "${report.algorithm} Audit Complete: ${report.verifiedCount}/${report.totalChecked} matched, ${report.mismatchCount} mismatches",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (allPassed) EmeraldSuccess else CrimsonError
                                )
                            }
                        }
                    }
                }
            }
        }

        // Managed Downloaded & Imported ISO Inventory
        if (managedIsos.isNotEmpty()) {
            Text(
                text = "MANAGED DISK IMAGES (${managedIsos.size})",
                style = MaterialTheme.typography.labelSmall,
                color = CyanSecondary,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )

            managedIsos.forEach { iso ->
                ManagedIsoInventoryCard(
                    iso = iso,
                    isExpanded = expandedIsoId == iso.id,
                    onToggleExpand = {
                        expandedIsoId = if (expandedIsoId == iso.id) null else iso.id
                    },
                    onVerify = { onVerifySingle(iso) },
                    onCancel = { onCancelDownload(iso.id) },
                    onRename = { renameTargetIso = iso },
                    onDeploy = { onDeployIso(iso) },
                    onDelete = { onDeleteIso(iso) }
                )
            }
        } else {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = CyberDark),
                border = CardDefaults.outlinedCardBorder().copy(brush = Brush.horizontalGradient(listOf(CyberBorder, CyberBorder)))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Default.Album,
                        contentDescription = null,
                        tint = CyanSecondary,
                        modifier = Modifier.size(36.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "No Bootable ISOs Downloaded Yet",
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        fontSize = 14.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Download an image from the catalog below, paste a custom URL, or import an existing .iso/.img file.",
                        fontSize = 11.sp,
                        color = Color.LightGray,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
            }
        }
    }

    // Custom URL Download Dialog
    if (showCustomUrlDialog) {
        CustomUrlDownloadDialog(
            defaultArch = settings.defaultArchitecture,
            onDismiss = { showCustomUrlDialog = false },
            onStartDownload = { name, url, arch, expectedHash ->
                showCustomUrlDialog = false
                onStartCustomUrlDownload(name, url, arch, expectedHash)
            }
        )
    }

    // Optional Expected SHA-256 Dialog for Local ISO Import
    if (showImportHashDialog && pendingImportUri != null) {
        ImportExpectedHashDialog(
            hashAlgorithm = settings.hashAlgorithm,
            onDismiss = {
                showImportHashDialog = false
                pendingImportUri = null
            },
            onConfirm = { expectedHash ->
                val uri = pendingImportUri
                showImportHashDialog = false
                pendingImportUri = null
                if (uri != null) {
                    onImportLocalUri(uri, expectedHash)
                }
            }
        )
    }

    // Rename Managed ISO File Dialog
    renameTargetIso?.let { target ->
        RenameIsoFileDialog(
            iso = target,
            onDismiss = { renameTargetIso = null },
            onConfirm = { newFileName ->
                onRenameIso(target, newFileName)
                renameTargetIso = null
            }
        )
    }
}

@Composable
private fun ManagedIsoInventoryCard(
    iso: IsoRecord,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    onVerify: () -> Unit,
    onCancel: () -> Unit,
    onRename: () -> Unit,
    onDeploy: () -> Unit,
    onDelete: () -> Unit
) {
    val fileName = remember(iso.localFilePath) {
        iso.localFilePath?.let { File(it).name } ?: "${iso.distroId}.iso"
    }
    val hasMismatch = iso.status == "COMPLETED" && !iso.isVerified && !iso.sha256Computed.isNullOrBlank()

    Card(
        onClick = onToggleExpand,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("managed_iso_card_${iso.id}"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = CyberDark),
        border = CardDefaults.outlinedCardBorder().copy(
            brush = Brush.horizontalGradient(
                listOf(
                    when {
                        iso.status == "DOWNLOADING" -> CyanPrimary
                        hasMismatch -> CrimsonError
                        iso.isVerified -> EmeraldSuccess.copy(alpha = 0.6f)
                        else -> CyberBorder
                    },
                    CyberBorder
                )
            )
        )
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = iso.name,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(shape = RoundedCornerShape(4.dp), color = CyberSurface) {
                            Text(
                                text = iso.architecture,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                                fontFamily = FontFamily.Monospace,
                                fontSize = 9.sp,
                                color = CyanSecondary
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = fileName,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        color = CyanPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Status Badge
                val (badgeBg, badgeTextColor, badgeLabel) = when {
                    iso.status == "DOWNLOADING" -> Triple(CyberSurfaceVariant, CyanPrimary, "${iso.downloadProgress}%")
                    iso.status == "FAILED" -> Triple(CrimsonError.copy(alpha = 0.2f), CrimsonError, "FAILED")
                    hasMismatch -> Triple(CrimsonError.copy(alpha = 0.2f), CrimsonError, "MISMATCH")
                    iso.isVerified -> Triple(EmeraldDark.copy(alpha = 0.25f), EmeraldSuccess, "VERIFIED")
                    else -> Triple(AmberWarning.copy(alpha = 0.2f), AmberWarning, "UNVERIFIED")
                }

                Surface(shape = RoundedCornerShape(6.dp), color = badgeBg) {
                    Text(
                        text = badgeLabel,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = badgeTextColor
                    )
                }
            }

            if (iso.status == "DOWNLOADING") {
                Spacer(modifier = Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { iso.downloadProgress / 100f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp),
                    color = CyanPrimary,
                    trackColor = CyberSurface
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onCancel,
                    modifier = Modifier.height(48.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = CrimsonError)
                ) {
                    Icon(Icons.Default.Cancel, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Cancel Download", fontSize = 12.sp)
                }
            } else {
                // Expanded Checksum & Storage Path Details
                AnimatedVisibility(visible = isExpanded) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp)
                            .background(TerminalBg, RoundedCornerShape(8.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "PATH: ${iso.localFilePath ?: "N/A"}",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            color = Color.LightGray
                        )
                        Text(
                            text = "SIZE: ${iso.sizeBytes / (1024 * 1024)} MB",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            color = CyanSecondary
                        )
                        Text(
                            text = "EXPECTED: ${iso.sha256Expected}",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            color = Color.Gray
                        )
                        Text(
                            text = "COMPUTED: ${iso.sha256Computed ?: "Not yet hashed"}",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            color = if (iso.isVerified) EmeraldSuccess else if (hasMismatch) CrimsonError else AmberWarning
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Action Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onDeploy,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("managed_deploy_btn_${iso.id}"),
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldDark),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(Icons.Default.Usb, contentDescription = "Deploy", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Deploy USB", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = onVerify,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("managed_verify_btn_${iso.id}"),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = CyanPrimary),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(Icons.Default.Fingerprint, contentDescription = "Verify Hash", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Verify Hash", fontSize = 11.sp)
                    }

                    OutlinedButton(
                        onClick = onRename,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("managed_rename_btn_${iso.id}"),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.LightGray),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = "Rename", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Rename", fontSize = 11.sp)
                    }

                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("managed_delete_btn_${iso.id}")
                    ) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete ISO", tint = CrimsonError)
                    }
                }
            }
        }
    }
}

@Composable
private fun CustomUrlDownloadDialog(
    defaultArch: String,
    onDismiss: () -> Unit,
    onStartDownload: (name: String, url: String, arch: String, expectedHash: String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("https://") }
    var arch by remember { mutableStateOf(defaultArch) }
    var expectedHash by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Download Custom Disk Image", color = Color.White) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("OS / Image Name") },
                    placeholder = { Text("e.g. Alpine 3.20 Minimal") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("Direct .iso / .img HTTPS URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("x86_64", "aarch64", "armhf", "riscv64").forEach { option ->
                        FilterChip(
                            selected = arch == option,
                            onClick = { arch = option },
                            label = { Text(option, fontSize = 11.sp) }
                        )
                    }
                }
                OutlinedTextField(
                    value = expectedHash,
                    onValueChange = { expectedHash = it },
                    label = { Text("Expected SHA-256 Checksum (optional)") },
                    placeholder = { Text("Paste hex digest for automated validation") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onStartDownload(name.ifBlank { "Custom Disk Image" }, url, arch, expectedHash) },
                enabled = url.startsWith("http://") || url.startsWith("https://"),
                colors = ButtonDefaults.buttonColors(containerColor = CyanPrimary, contentColor = CyberBlack)
            ) {
                Text("Start Download", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
        containerColor = CyberDark
    )
}

@Composable
private fun ImportExpectedHashDialog(
    hashAlgorithm: String,
    onDismiss: () -> Unit,
    onConfirm: (expectedHash: String) -> Unit
) {
    var expectedHash by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Import & Validate Local ISO", color = Color.White) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "The file will be imported into your configured ISO directory using your active naming convention and hashed with $hashAlgorithm.",
                    fontSize = 12.sp,
                    color = Color.LightGray
                )
                OutlinedTextField(
                    value = expectedHash,
                    onValueChange = { expectedHash = it },
                    label = { Text("Expected $hashAlgorithm Digest (optional)") },
                    placeholder = { Text("Leave blank to record computed digest") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(expectedHash) },
                colors = ButtonDefaults.buttonColors(containerColor = CyanPrimary, contentColor = CyberBlack)
            ) {
                Text("Import & Verify", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
        containerColor = CyberDark
    )
}

@Composable
private fun RenameIsoFileDialog(
    iso: IsoRecord,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val currentFileName = remember(iso.localFilePath) {
        iso.localFilePath?.let { File(it).name } ?: "${iso.distroId}.iso"
    }
    var newFileName by remember(currentFileName) { mutableStateOf(currentFileName) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rename ISO File", color = Color.White) },
        text = {
            OutlinedTextField(
                value = newFileName,
                onValueChange = { newFileName = it },
                label = { Text("Filename (.iso / .img)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(newFileName) },
                enabled = newFileName.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = CyanPrimary, contentColor = CyberBlack)
            ) {
                Text("Rename", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
        containerColor = CyberDark
    )
}
