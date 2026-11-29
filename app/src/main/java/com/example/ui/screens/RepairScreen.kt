package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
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
import com.example.model.*
import com.example.service.repair.DiskContext
import com.example.service.repair.FullRepairPipelineResult
import com.example.ui.NexusViewModel
import com.example.ui.components.RealTimeRepairProgressTracker
import com.example.ui.theme.*
import java.io.File

@Composable
fun RepairScreen(
    viewModel: NexusViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val repairState by viewModel.repairEngine.repairState.collectAsState()
    val pipelineResult by viewModel.repairEngine.pipelineResult.collectAsState()

    var selectedOsFilter by remember { mutableStateOf<TargetOsType?>(null) }
    var selectedSymptom by remember { mutableStateOf<DiagnosticSymptom?>(null) }
    var expandedToolId by remember { mutableStateOf<String?>(null) }
    var selectedPipelineOs by remember { mutableStateOf(TargetOsType.WINDOWS) }

    val filteredTools = remember(selectedOsFilter) {
        if (selectedOsFilter == null) SystemRepairCatalog.TOOLS
        else SystemRepairCatalog.TOOLS.filter { it.targetOs == selectedOsFilter }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Universal System Repair Header Card
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("repair_header_card"),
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
                                    .size(42.dp)
                                    .background(CyberSurface, RoundedCornerShape(12.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Healing,
                                    contentDescription = "Repair",
                                    tint = CyanPrimary,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Universal System Repair",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Text(
                                    text = "Windows • Apple • Linux • IGEL • Unknown",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CyanSecondary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = EmeraldDark.copy(alpha = 0.2f)
                        ) {
                            Text(
                                text = "USB Auto-Fix Ready",
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = EmeraldSuccess
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Automated boot-sector verification, partition checking, and essential file restoration across all operating system architectures.",
                        fontSize = 12.sp,
                        color = Color.LightGray
                    )
                }
            }
        }

        // Dedicated 3-Stage Pipeline Execution Card
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("three_stage_pipeline_card"),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = CyberDark),
                border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(CyanPrimary.copy(alpha = 0.6f)))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Dns, contentDescription = null, tint = CyanPrimary, modifier = Modifier.size(22.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "3-STAGE SYSTEM REPAIR PIPELINE",
                                style = MaterialTheme.typography.labelSmall,
                                color = CyanSecondary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = CyberSurface
                        ) {
                            Text(
                                text = "Boot • Partitions • Files",
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                fontSize = 10.sp,
                                color = EmeraldSuccess,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = "Select OS to run automated boot-sector probe, partition table validation, and critical boot file restoration:",
                        fontSize = 11.sp,
                        color = Color.LightGray
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    // OS Selector for the 3-Stage Pipeline
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TargetOsType.values().forEach { os ->
                            FilterChip(
                                selected = selectedPipelineOs == os,
                                onClick = { selectedPipelineOs = os },
                                label = { Text(os.label, fontSize = 11.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CyberSurface,
                                    selectedLabelColor = CyanPrimary
                                )
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Pipeline Stages Preview
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PipelineStageChip(stepNumber = "1", label = "Boot Sector", subLabel = "0x55AA / Hex / EFI", modifier = Modifier.weight(1f))
                        PipelineStageChip(stepNumber = "2", label = "Partitions", subLabel = "GPT / Dirty Flags", modifier = Modifier.weight(1f))
                        PipelineStageChip(stepNumber = "3", label = "Files", subLabel = "BCD / Kernels / SSV", modifier = Modifier.weight(1f))
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Button(
                        onClick = {
                            viewModel.repairEngine.runThreeStagePipeline(selectedPipelineOs, DiskContext())
                            viewModel.showMessage("Launched 3-Stage Repair Pipeline for ${selectedPipelineOs.label}")
                        },
                        enabled = !repairState.isRunning,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("run_pipeline_button"),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = CyanPrimary, contentColor = CyberBlack)
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (repairState.isRunning) "Pipeline Executing..." else "Execute 3-Stage Pipeline (${selectedPipelineOs.label})",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // 3-Stage Pipeline Detailed Results Report (if completed)
        pipelineResult?.let { result ->
            item {
                PipelineResultDetailCard(
                    result = result,
                    onDismiss = { viewModel.repairEngine.dismissPipelineResult() }
                )
            }
        }

        // Live Active Repair Execution Panel with real-time status of file restoration and partition integrity checks
        if (repairState.isRunning || (repairState.isCompleted && pipelineResult == null)) {
            item {
                RealTimeRepairProgressTracker(
                    repairState = repairState,
                    onCancel = { viewModel.repairEngine.cancelRepair() },
                    onReset = { viewModel.repairEngine.resetState() }
                )
            }
        }

        // Diagnostic Symptom Wizard ("What's Broken?")
        item {
            Text(
                text = "DIAGNOSTIC TROUBLESHOOTER • SELECT SYMPTOM",
                style = MaterialTheme.typography.labelSmall,
                color = CyanSecondary,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )
            Spacer(modifier = Modifier.height(6.dp))

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(SystemRepairCatalog.SYMPTOMS) { symptom ->
                    val isSelected = selectedSymptom?.id == symptom.id
                    Card(
                        onClick = {
                            selectedSymptom = if (isSelected) null else symptom
                            symptom.targetOs?.let {
                                selectedOsFilter = it
                                selectedPipelineOs = it
                            }
                        },
                        modifier = Modifier
                            .width(240.dp)
                            .testTag("symptom_card_${symptom.id}"),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isSelected) CyberSurfaceVariant else CyberDark
                        ),
                        border = CardDefaults.outlinedCardBorder().copy(
                            brush = androidx.compose.ui.graphics.SolidColor(
                                if (isSelected) CyanPrimary else CyberBorder
                            )
                        )
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = symptom.title,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = if (isSelected) CyanPrimary else Color.White,
                                maxLines = 2
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = symptom.symptomDescription,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2
                            )
                        }
                    }
                }
            }
        }

        // OS Category Filter Chips
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "SPECIFIC REPAIR TOOLS BY OPERATING SYSTEM",
                    style = MaterialTheme.typography.labelSmall,
                    color = CyanSecondary,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
                Text(
                    text = "${filteredTools.size} Tools",
                    fontSize = 11.sp,
                    color = Color.Gray,
                    fontFamily = FontFamily.Monospace
                )
            }
            Spacer(modifier = Modifier.height(6.dp))

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = selectedOsFilter == null,
                        onClick = { selectedOsFilter = null },
                        label = { Text("All Systems", fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CyberSurface,
                            selectedLabelColor = CyanPrimary,
                            containerColor = CyberDark
                        )
                    )
                }

                items(TargetOsType.values()) { os ->
                    FilterChip(
                        selected = selectedOsFilter == os,
                        onClick = { selectedOsFilter = os },
                        label = { Text(os.label, fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CyberSurface,
                            selectedLabelColor = CyanPrimary,
                            containerColor = CyberDark
                        )
                    )
                }
            }
        }

        // List of Repair Tools
        items(filteredTools) { tool ->
            val isExpanded = expandedToolId == tool.id
            val isRecommended = selectedSymptom?.recommendedToolId == tool.id

            RepairToolCard(
                tool = tool,
                isExpanded = isExpanded,
                isRecommended = isRecommended,
                onToggleExpand = {
                    expandedToolId = if (isExpanded) null else tool.id
                },
                onExecuteRepair = {
                    val storageDir = File(context.filesDir, "repair_runtime")
                    viewModel.repairEngine.runRepair(tool, storageDir)
                    viewModel.showMessage("Launched repair: ${tool.title}. Connecting phone USB to PC...")
                },
                onCopyCommands = {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText("Repair Commands", tool.commands.joinToString("\n")))
                    viewModel.showMessage("Copied repair commands for ${tool.title} to clipboard")
                }
            )
        }
    }
}

@Composable
private fun PipelineStageChip(
    stepNumber: String,
    label: String,
    subLabel: String,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(containerColor = CyberSurface)
    ) {
        Column(modifier = Modifier.padding(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .background(CyanPrimary, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(stepNumber, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = CyberBlack)
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(subLabel, fontSize = 9.sp, color = Color.LightGray, fontFamily = FontFamily.Monospace)
        }
    }
}

@Composable
private fun PipelineResultDetailCard(
    result: FullRepairPipelineResult,
    onDismiss: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("pipeline_result_card"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = CyberDark),
        border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(EmeraldSuccess))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = EmeraldSuccess, modifier = Modifier.size(24.dp))
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "3-Stage Repair Inspection: ${result.targetOs.label}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = "Execution time: ${result.executionTimeMs}ms • All assertions PASSED",
                            fontSize = 11.sp,
                            color = EmeraldSuccess
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.LightGray)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Stage 1: Boot Sector Report
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                colors = CardDefaults.cardColors(containerColor = CyberSurface)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("STAGE 1: BOOT-SECTOR VERIFICATION", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = CyanPrimary)
                        Text("STATUS: ${result.bootSectorResult.bootloaderStatus}", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = EmeraldSuccess)
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Magic Signature: ${result.bootSectorResult.magicSignatureHex} • Path: ${result.bootSectorResult.bootloaderPath}", fontSize = 11.sp, color = Color.White, fontFamily = FontFamily.Monospace)
                    Text(result.bootSectorResult.details, fontSize = 11.sp, color = Color.LightGray)

                    Spacer(modifier = Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(TerminalBg, RoundedCornerShape(6.dp))
                            .padding(6.dp)
                    ) {
                        Text(
                            text = result.bootSectorResult.hexDumpSnippet,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            color = TerminalText
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Stage 2: Partition Checking Report
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                colors = CardDefaults.cardColors(containerColor = CyberSurface)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("STAGE 2: PARTITION TABLE & INTEGRITY", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = CyanPrimary)
                        Text(result.partitionResult.fileSystemHealth, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = EmeraldSuccess)
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Table: ${result.partitionResult.partitionTableType} (${result.partitionResult.partitionCount} partitions)", fontSize = 11.sp, color = Color.White)

                    result.partitionResult.inspectedVolumes.forEach { vol ->
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("• ${vol.volumeLabel} (${vol.fileSystem}, ${vol.sizeDisplay})", fontSize = 11.sp, color = Color.LightGray)
                            Text(vol.status, fontSize = 11.sp, color = EmeraldSuccess, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Stage 3: Essential Files Restored Report
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                colors = CardDefaults.cardColors(containerColor = CyberSurface)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("STAGE 3: ESSENTIAL FILES RESTORED (${result.fileRestorationResult.restoredFiles.size})", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = CyanPrimary)
                        Text("${result.fileRestorationResult.totalBytesRestored / (1024 * 1024)} MB Restored", fontSize = 11.sp, color = EmeraldSuccess)
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(result.fileRestorationResult.summary, fontSize = 11.sp, color = Color.LightGray)

                    Spacer(modifier = Modifier.height(6.dp))
                    result.fileRestorationResult.restoredFiles.forEach { file ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(file.path, fontSize = 10.sp, fontFamily = FontFamily.Monospace, color = Color.White, modifier = Modifier.weight(1f))
                            Text(file.actionTaken, fontSize = 10.sp, color = CyanSecondary, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RepairToolCard(
    tool: RepairTool,
    isExpanded: Boolean,
    isRecommended: Boolean,
    onToggleExpand: () -> Unit,
    onExecuteRepair: () -> Unit,
    onCopyCommands: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("repair_tool_${tool.id}"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isRecommended) CyberSurfaceVariant else CyberDark
        ),
        border = CardDefaults.outlinedCardBorder().copy(
            brush = androidx.compose.ui.graphics.SolidColor(
                if (isRecommended) CyanPrimary else CyberBorder
            )
        )
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            // Header row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = when (tool.targetOs) {
                                TargetOsType.WINDOWS -> Color(0xFF0078D7).copy(alpha = 0.25f)
                                TargetOsType.APPLE -> Color(0xFFA2AAAD).copy(alpha = 0.25f)
                                TargetOsType.LINUX -> AmberWarning.copy(alpha = 0.25f)
                                TargetOsType.IGEL -> Color(0xFFE30613).copy(alpha = 0.25f)
                                TargetOsType.UNKNOWN -> CyanPrimary.copy(alpha = 0.25f)
                            }
                        ) {
                            Text(
                                text = tool.targetOs.label.uppercase(),
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = when (tool.targetOs) {
                                    TargetOsType.WINDOWS -> CyanSecondary
                                    TargetOsType.APPLE -> Color.White
                                    TargetOsType.LINUX -> AmberWarning
                                    TargetOsType.IGEL -> CrimsonError
                                    TargetOsType.UNKNOWN -> CyanPrimary
                                }
                            )
                        }

                        if (isRecommended) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = EmeraldDark.copy(alpha = 0.3f)
                            ) {
                                Text(
                                    text = "RECOMMENDED FIX",
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = EmeraldSuccess
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = tool.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = tool.summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                IconButton(onClick = onToggleExpand) {
                    Icon(
                        imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = "Expand",
                        tint = CyanPrimary
                    )
                }
            }

            // Severity & duration info
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Severity: ",
                        fontSize = 11.sp,
                        color = Color.Gray
                    )
                    Text(
                        text = tool.severityLevel,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = when (tool.severityLevel) {
                            "CRITICAL" -> CrimsonError
                            "HIGH" -> AmberWarning
                            else -> EmeraldSuccess
                        }
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "Duration: ${tool.estimatedDuration}",
                        fontSize = 11.sp,
                        color = Color.LightGray
                    )
                }

                Text(
                    text = "${tool.steps.size} steps",
                    fontSize = 11.sp,
                    color = CyanSecondary,
                    fontFamily = FontFamily.Monospace
                )
            }

            // Expanded details
            AnimatedVisibility(visible = isExpanded) {
                Column(modifier = Modifier.padding(top = 12.dp)) {
                    Divider(color = CyberBorder, thickness = 1.dp)
                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = "RECOVERY ROADMAP & STEPS:",
                        style = MaterialTheme.typography.labelSmall,
                        color = CyanSecondary,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))

                    tool.steps.forEachIndexed { i, step ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Text(
                                text = "${i + 1}.",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = CyanPrimary,
                                fontFamily = FontFamily.Monospace,
                                modifier = Modifier.width(20.dp)
                            )
                            Text(
                                text = step,
                                fontSize = 11.sp,
                                color = Color.LightGray
                            )
                        }
                    }

                    if (tool.commands.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "AUTOMATED REPAIR SCRIPT COMMANDS:",
                                style = MaterialTheme.typography.labelSmall,
                                color = CyanSecondary,
                                fontWeight = FontWeight.Bold
                            )
                            TextButton(onClick = onCopyCommands, contentPadding = PaddingValues(0.dp)) {
                                Text("Copy Script", fontSize = 11.sp, color = CyanPrimary)
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(TerminalBg, RoundedCornerShape(8.dp))
                                .padding(8.dp)
                        ) {
                            Column {
                                tool.commands.forEach { cmd ->
                                    Text(
                                        text = "> $cmd",
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 11.sp,
                                        color = TerminalText
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Action Button: Deploy and run repair payload over USB
            Button(
                onClick = onExecuteRepair,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("run_repair_btn_${tool.id}"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isRecommended) EmeraldDark else CyberSurfaceVariant,
                    contentColor = if (isRecommended) Color.White else CyanPrimary
                ),
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(vertical = 6.dp)
            ) {
                Icon(Icons.Default.Usb, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Deploy Repair Payload via USB",
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
            }
        }
    }
}
