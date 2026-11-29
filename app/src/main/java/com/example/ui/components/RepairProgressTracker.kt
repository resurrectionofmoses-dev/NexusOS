package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.*
import com.example.ui.theme.*

@Composable
fun RealTimeRepairProgressTracker(
    repairState: RepairExecutionState,
    onCancel: () -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val live = repairState.liveProgress
    var viewMode by remember { mutableStateOf("VISUAL") } // "VISUAL" or "TERMINAL"

    val statusColor = when {
        !repairState.success -> CrimsonError
        repairState.isCompleted -> EmeraldSuccess
        else -> CyanPrimary
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("real_time_repair_tracker_card"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = CyberDark),
        border = CardDefaults.outlinedCardBorder().copy(brush = SolidColor(statusColor))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Header Row: OS Badge & Current Activity
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .background(statusColor.copy(alpha = 0.15f), RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = getOsIcon(repairState.targetOs ?: live.targetOs),
                            contentDescription = null,
                            tint = statusColor,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = (repairState.targetOs ?: live.targetOs).label,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = if (repairState.isRunning) CyanPrimary.copy(alpha = 0.2f) else EmeraldSuccess.copy(alpha = 0.2f)
                            ) {
                                Text(
                                    text = if (repairState.isRunning) "LIVE" else "COMPLETE",
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (repairState.isRunning) CyanPrimary else EmeraldSuccess
                                )
                            }
                        }
                        Text(
                            text = repairState.currentStep.ifEmpty { live.currentActivity },
                            fontSize = 11.sp,
                            color = Color.LightGray,
                            maxLines = 1
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (repairState.isRunning) {
                        OutlinedButton(
                            onClick = onCancel,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = CrimsonError),
                            modifier = Modifier.testTag("abort_repair_button")
                        ) {
                            Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Abort", fontSize = 11.sp)
                        }
                    } else {
                        FilledTonalButton(
                            onClick = onReset,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(containerColor = CyberSurface, contentColor = CyanPrimary),
                            modifier = Modifier.testTag("done_repair_button")
                        ) {
                            Text("Done", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Stepper: 3 Pipeline Stages
            PipelineStageStepper(
                activeStage = live.activeStage,
                isCompleted = repairState.isCompleted,
                success = repairState.success
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Overall Progress Bar & Percentage
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = live.activeStage.title,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = statusColor
                )
                Text(
                    text = "${repairState.progressPercent}%",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { repairState.progressPercent / 100f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = statusColor,
                trackColor = CyberSurface
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Telemetry Ticker Ribbon
            TelemetryTickerRibbon(live = live)

            Spacer(modifier = Modifier.height(12.dp))

            // View Mode Switcher: Visual Breakdown vs Terminal Output
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CyberSurface, RoundedCornerShape(8.dp))
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                TabButton(
                    title = "Visual Inspection",
                    icon = Icons.Default.Analytics,
                    isSelected = viewMode == "VISUAL",
                    onClick = { viewMode = "VISUAL" },
                    modifier = Modifier.weight(1f)
                )
                TabButton(
                    title = "Diagnostic Terminal",
                    icon = Icons.Default.Terminal,
                    isSelected = viewMode == "TERMINAL",
                    onClick = { viewMode = "TERMINAL" },
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (viewMode == "VISUAL") {
                // Section 1: Partition Integrity & Filesystem Scan Status
                PartitionIntegritySection(volumes = live.liveVolumes)

                Spacer(modifier = Modifier.height(14.dp))

                // Section 2: Essential Boot File Restoration Status
                FileRestorationSection(
                    files = live.liveFiles,
                    filesRestored = live.filesRestoredCount,
                    totalFiles = live.totalFilesToRestore,
                    totalBytes = live.totalBytesRestored,
                    onCopyHash = { hash ->
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("SHA256 Hash", hash))
                    }
                )
            } else {
                // Raw Diagnostic Console
                TerminalOutputBox(logs = repairState.logOutput)
            }

            if (repairState.isCompleted && repairState.summaryReport != null) {
                Spacer(modifier = Modifier.height(12.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = EmeraldDark.copy(alpha = 0.25f),
                    border = CardDefaults.outlinedCardBorder().copy(brush = SolidColor(EmeraldSuccess.copy(alpha = 0.5f)))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = EmeraldSuccess, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = repairState.summaryReport ?: "",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = EmeraldSuccess
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PipelineStageStepper(
    activeStage: LiveRepairStage,
    isCompleted: Boolean,
    success: Boolean
) {
    val stages = listOf(
        Pair("1. Boot Sector", LiveRepairStage.BOOT_SECTOR_VERIFY),
        Pair("2. Partitions", LiveRepairStage.PARTITION_CHECK),
        Pair("3. Boot Files", LiveRepairStage.FILE_RESTORATION),
        Pair("4. Verified", LiveRepairStage.COMPLETED)
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        stages.forEachIndexed { index, (label, stage) ->
            val isPassed = isCompleted || stage.stepIndex < activeStage.stepIndex
            val isCurrent = !isCompleted && stage == activeStage

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .background(
                            when {
                                isPassed -> EmeraldSuccess
                                isCurrent -> CyanPrimary
                                else -> CyberSurface
                            },
                            CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (isPassed) {
                        Icon(Icons.Default.Check, contentDescription = null, tint = CyberBlack, modifier = Modifier.size(14.dp))
                    } else {
                        Text(
                            text = "${index + 1}",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isCurrent) CyberBlack else Color.Gray
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = label,
                    fontSize = 9.sp,
                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                    color = if (isCurrent) CyanPrimary else if (isPassed) EmeraldSuccess else Color.Gray
                )
            }

            if (index < stages.size - 1) {
                Box(
                    modifier = Modifier
                        .height(2.dp)
                        .weight(0.4f)
                        .background(
                            if (isPassed || (isCurrent && index < activeStage.stepIndex)) EmeraldSuccess else CyberSurface
                        )
                )
            }
        }
    }
}

@Composable
private fun TelemetryTickerRibbon(live: RealTimeRepairProgress) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(CyberSurfaceVariant, RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        TelemetryItem(label = "THROUGHPUT", value = "${"%.1f".format(live.throughputMBps)} MB/s", icon = Icons.Default.Speed)
        TelemetryItem(label = "SECTORS", value = "${live.sectorsScanned} LBA", icon = Icons.Default.Storage)
        TelemetryItem(label = "DIRTY FLAGS", value = "${live.dirtyFlagsCleared} Cleared", icon = Icons.Default.CleaningServices)
        TelemetryItem(label = "MAGIC", value = if (live.bootSectorVerified) "0x55AA OK" else "Pending", icon = Icons.Default.VpnKey)
    }
}

@Composable
private fun TelemetryItem(label: String, value: String, icon: ImageVector) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = CyanSecondary, modifier = Modifier.size(12.dp))
        Spacer(modifier = Modifier.width(4.dp))
        Column {
            Text(label, fontSize = 7.sp, color = Color.Gray, fontWeight = FontWeight.Bold)
            Text(value, fontSize = 10.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, color = Color.White)
        }
    }
}

@Composable
private fun PartitionIntegritySection(volumes: List<LiveVolumeCheckState>) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Dns, contentDescription = null, tint = CyanPrimary, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "PARTITION INTEGRITY & FILESYSTEM SCAN",
                    style = MaterialTheme.typography.labelSmall,
                    color = CyanSecondary,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp
                )
            }
            Text(
                text = "${volumes.count { it.status == "HEALTHY" || it.status == "REPAIRED" }}/${volumes.size} Verified",
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                color = EmeraldSuccess,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            volumes.forEach { volume ->
                VolumeCheckItemCard(volume = volume)
            }
        }
    }
}

@Composable
private fun VolumeCheckItemCard(volume: LiveVolumeCheckState) {
    val isScanning = volume.status == "SCANNING"
    val isClean = volume.status == "HEALTHY" || volume.status == "REPAIRED"

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = CyberSurface,
        border = CardDefaults.outlinedCardBorder().copy(
            brush = SolidColor(if (isScanning) CyanPrimary else if (isClean) EmeraldSuccess.copy(alpha = 0.4f) else CyberBorder)
        )
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .background(CyberDark, RoundedCornerShape(6.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isClean) Icons.Default.CheckCircle else if (isScanning) Icons.Default.Sync else Icons.Default.Storage,
                            contentDescription = null,
                            tint = if (isClean) EmeraldSuccess else if (isScanning) CyanPrimary else Color.Gray,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = volume.volumeLabel,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = Color.White
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "${volume.fileSystem} • ${volume.sizeDisplay}",
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                color = CyanSecondary
                            )
                        }
                    }
                }

                // Status Chip
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = when (volume.status) {
                        "REPAIRED" -> EmeraldDark.copy(alpha = 0.3f)
                        "HEALTHY" -> CyanPrimary.copy(alpha = 0.15f)
                        "SCANNING" -> AmberWarning.copy(alpha = 0.2f)
                        else -> CyberDark
                    }
                ) {
                    Text(
                        text = when (volume.status) {
                            "REPAIRED" -> "REPAIRED (Clean)"
                            "HEALTHY" -> "HEALTHY"
                            "SCANNING" -> "SCANNING..."
                            else -> "PENDING"
                        },
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = when (volume.status) {
                            "REPAIRED" -> EmeraldSuccess
                            "HEALTHY" -> CyanPrimary
                            "SCANNING" -> AmberWarning
                            else -> Color.Gray
                        }
                    )
                }
            }

            if (isScanning || volume.scanProgress > 0) {
                Spacer(modifier = Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { volume.scanProgress / 100f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp)),
                    color = if (isClean) EmeraldSuccess else CyanPrimary,
                    trackColor = CyberDark
                )
            }

            if (volume.dirtyBitCleared || volume.journalReplayed) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (volume.dirtyBitCleared) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Done, contentDescription = null, tint = EmeraldSuccess, modifier = Modifier.size(10.dp))
                            Spacer(modifier = Modifier.width(3.dp))
                            Text("Dirty bit cleared", fontSize = 9.sp, color = EmeraldSuccess, fontFamily = FontFamily.Monospace)
                        }
                    }
                    if (volume.journalReplayed) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Done, contentDescription = null, tint = CyanSecondary, modifier = Modifier.size(10.dp))
                            Spacer(modifier = Modifier.width(3.dp))
                            Text("Journal replayed", fontSize = 9.sp, color = CyanSecondary, fontFamily = FontFamily.Monospace)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FileRestorationSection(
    files: List<LiveFileRestoreState>,
    filesRestored: Int,
    totalFiles: Int,
    totalBytes: Long,
    onCopyHash: (String) -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.FolderSpecial, contentDescription = null, tint = CyanPrimary, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "ESSENTIAL BOOT FILE RESTORATION",
                    style = MaterialTheme.typography.labelSmall,
                    color = CyanSecondary,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp
                )
            }
            Text(
                text = "$filesRestored/$totalFiles Restored (${formatBytes(totalBytes)})",
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                color = if (filesRestored == totalFiles && totalFiles > 0) EmeraldSuccess else CyanPrimary,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            files.forEach { file ->
                FileRestoreItemCard(file = file, onCopyHash = onCopyHash)
            }
        }
    }
}

@Composable
private fun FileRestoreItemCard(file: LiveFileRestoreState, onCopyHash: (String) -> Unit) {
    val isSuccess = file.status == "SUCCESS"
    val isRestoring = file.status == "RESTORING"

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = CyberSurface,
        border = CardDefaults.outlinedCardBorder().copy(
            brush = SolidColor(if (isSuccess) EmeraldSuccess.copy(alpha = 0.4f) else if (isRestoring) AmberWarning.copy(alpha = 0.5f) else CyberBorder)
        )
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .background(CyberDark, RoundedCornerShape(6.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isSuccess) Icons.Default.CheckCircle else if (isRestoring) Icons.Default.Downloading else Icons.Default.InsertDriveFile,
                            contentDescription = null,
                            tint = if (isSuccess) EmeraldSuccess else if (isRestoring) AmberWarning else Color.Gray,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = file.path,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            color = Color.White,
                            maxLines = 1
                        )
                        Text(
                            text = "${formatBytes(file.bytesWritten)} / ${formatBytes(file.totalBytes)}",
                            fontSize = 9.sp,
                            fontFamily = FontFamily.Monospace,
                            color = Color.LightGray
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = when (file.status) {
                        "SUCCESS" -> EmeraldDark.copy(alpha = 0.3f)
                        "RESTORING" -> AmberWarning.copy(alpha = 0.2f)
                        else -> CyberDark
                    }
                ) {
                    Text(
                        text = when (file.status) {
                            "SUCCESS" -> "RESTORED"
                            "RESTORING" -> "WRITING..."
                            else -> "PENDING"
                        },
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = when (file.status) {
                            "SUCCESS" -> EmeraldSuccess
                            "RESTORING" -> AmberWarning
                            else -> Color.Gray
                        }
                    )
                }
            }

            if (file.sha256Checksum.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CyberDark, RoundedCornerShape(4.dp))
                        .clickable { onCopyHash(file.sha256Checksum) }
                        .padding(horizontal = 6.dp, vertical = 3.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("SHA-256: ", fontSize = 8.sp, color = Color.Gray, fontWeight = FontWeight.Bold)
                        Text(
                            text = "${file.sha256Checksum.take(16)}...${file.sha256Checksum.takeLast(8)}",
                            fontSize = 9.sp,
                            fontFamily = FontFamily.Monospace,
                            color = EmeraldSuccess
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Check, contentDescription = null, tint = EmeraldSuccess, modifier = Modifier.size(10.dp))
                        Spacer(modifier = Modifier.width(2.dp))
                        Text("Verified", fontSize = 8.sp, color = EmeraldSuccess, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun TerminalOutputBox(logs: List<String>) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 240.dp)
            .background(TerminalBg, RoundedCornerShape(8.dp))
            .border(1.dp, CyberBorder, RoundedCornerShape(8.dp))
            .padding(10.dp)
    ) {
        LazyColumn {
            items(logs) { logLine ->
                val color = when {
                    logLine.startsWith("[NEXUS-REPAIR]") || logLine.startsWith("[NEXUS-PIPELINE]") -> CyanPrimary
                    logLine.startsWith("[STAGE") || logLine.startsWith("[STEP") -> AmberWarning
                    logLine.startsWith("[OK]") || logLine.contains("SUCCESS") -> EmeraldSuccess
                    logLine.startsWith("[ERROR]") -> CrimsonError
                    else -> TerminalText
                }
                Text(
                    text = logLine,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    color = color
                )
            }
        }
    }
}

@Composable
private fun TabButton(
    title: String,
    icon: ImageVector,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(6.dp),
        color = if (isSelected) CyberDark else Color.Transparent,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isSelected) CyanPrimary else Color.Gray,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = title,
                fontSize = 11.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                color = if (isSelected) Color.White else Color.Gray
            )
        }
    }
}

// -------------------------------------------------------------
// COMPACT DASHBOARD REPAIR PROGRESS WIDGET
// -------------------------------------------------------------
@Composable
fun DashboardRepairProgressWidget(
    repairState: RepairExecutionState,
    onViewRepair: () -> Unit,
    modifier: Modifier = Modifier
) {
    val live = repairState.liveProgress
    val targetOs = repairState.targetOs ?: live.targetOs
    val isRunning = repairState.isRunning
    val isComplete = repairState.isCompleted

    val statusColor = if (!repairState.success) CrimsonError else if (isComplete) EmeraldSuccess else CyanPrimary

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("dashboard_repair_progress_card"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = CyberDark),
        border = CardDefaults.outlinedCardBorder().copy(brush = SolidColor(statusColor))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .background(statusColor.copy(alpha = 0.15f), RoundedCornerShape(8.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = getOsIcon(targetOs),
                            contentDescription = null,
                            tint = statusColor,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "System Repair: ${targetOs.label}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = if (isRunning) CyanPrimary.copy(alpha = 0.2f) else EmeraldSuccess.copy(alpha = 0.2f)
                            ) {
                                Text(
                                    text = if (isRunning) "ACTIVE" else "READY",
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isRunning) CyanPrimary else EmeraldSuccess
                                )
                            }
                        }
                        Text(
                            text = live.currentActivity.ifEmpty { repairState.currentStep },
                            fontSize = 11.sp,
                            color = Color.LightGray,
                            maxLines = 1
                        )
                    }
                }

                Button(
                    onClick = onViewRepair,
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = CyberSurface, contentColor = statusColor),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                    modifier = Modifier.testTag("dashboard_view_repair_btn")
                ) {
                    Text("Telemetry", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(12.dp))
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Linear Progress Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = live.activeStage.title,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = statusColor
                )
                Text(
                    text = "${repairState.progressPercent}%",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            LinearProgressIndicator(
                progress = { repairState.progressPercent / 100f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = statusColor,
                trackColor = CyberSurface
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Status Chips: Partitions & Files Restored
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val healthyVols = live.liveVolumes.count { it.status == "HEALTHY" || it.status == "REPAIRED" }
                val totalVols = live.liveVolumes.size

                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = CyberSurface,
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Dns, contentDescription = null, tint = CyanPrimary, modifier = Modifier.size(12.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Column {
                            Text("Partitions Checked", fontSize = 8.sp, color = Color.Gray, fontWeight = FontWeight.Bold)
                            Text("$healthyVols/$totalVols Clean", fontSize = 10.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, color = EmeraldSuccess)
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = CyberSurface,
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.FolderSpecial, contentDescription = null, tint = EmeraldSuccess, modifier = Modifier.size(12.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Column {
                            Text("Boot Files Restored", fontSize = 8.sp, color = Color.Gray, fontWeight = FontWeight.Bold)
                            Text("${live.filesRestoredCount}/${live.totalFilesToRestore} Verified", fontSize = 10.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, color = EmeraldSuccess)
                        }
                    }
                }
            }
        }
    }
}

fun getOsIcon(osType: TargetOsType): ImageVector {
    return when (osType) {
        TargetOsType.WINDOWS -> Icons.Default.Window
        TargetOsType.APPLE -> Icons.Default.LaptopMac
        TargetOsType.LINUX -> Icons.Default.Terminal
        TargetOsType.IGEL -> Icons.Default.DevicesOther
        TargetOsType.UNKNOWN -> Icons.Default.Hardware
    }
}

private fun formatBytes(bytes: Long): String {
    return when {
        bytes >= 1024L * 1024 * 1024 -> "%.1f GB".format(bytes / (1024.0 * 1024 * 1024))
        bytes >= 1024L * 1024 -> "%.1f MB".format(bytes / (1024.0 * 1024))
        bytes >= 1024L -> "%.1f KB".format(bytes / 1024.0)
        else -> "$bytes B"
    }
}
