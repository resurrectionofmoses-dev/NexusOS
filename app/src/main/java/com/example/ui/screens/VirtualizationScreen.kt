package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.SnapshotRecord
import com.example.model.VmStatus
import com.example.ui.NexusViewModel
import com.example.ui.components.SnapshotDialog
import com.example.ui.components.TerminalView
import com.example.ui.theme.*

@Composable
fun VirtualizationScreen(
    viewModel: NexusViewModel,
    modifier: Modifier = Modifier
) {
    val vms by viewModel.vmEngine.availableVms.collectAsState()
    val selectedVmId by viewModel.vmEngine.selectedVmId.collectAsState()
    val terminalLines by viewModel.vmEngine.terminalLines.collectAsState()
    val snapshots by viewModel.snapshotListFlow.collectAsState()

    var showSnapshotDialog by remember { mutableStateOf(false) }
    var activeSubTab by remember { mutableStateOf("TERMINAL") } // "TERMINAL" or "SNAPSHOTS"

    val currentVm = vms.find { it.id == selectedVmId } ?: vms.first()

    if (showSnapshotDialog) {
        SnapshotDialog(
            vmName = currentVm.name,
            onConfirm = { name, desc ->
                viewModel.vmEngine.createSnapshot(name, desc)
                showSnapshotDialog = false
            },
            onDismiss = { showSnapshotDialog = false }
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .padding(top = 12.dp, bottom = 80.dp)
    ) {
        // VM Selector Carousel Tabs
        ScrollableTabRow(
            selectedTabIndex = vms.indexOfFirst { it.id == selectedVmId }.coerceAtLeast(0),
            edgePadding = 0.dp,
            containerColor = Color.Transparent,
            divider = {},
            indicator = {}
        ) {
            vms.forEach { vm ->
                val isSelected = vm.id == selectedVmId
                FilterChip(
                    selected = isSelected,
                    onClick = { viewModel.vmEngine.selectVm(vm.id) },
                    label = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .background(
                                        if (vm.status == VmStatus.RUNNING) EmeraldSuccess else Color.Gray,
                                        CircleShape
                                    )
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(vm.name, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal)
                        }
                    },
                    modifier = Modifier
                        .padding(end = 8.dp)
                        .testTag("vm_tab_${vm.id}"),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CyberSurface,
                        selectedLabelColor = CyanPrimary,
                        containerColor = CyberDark,
                        labelColor = Color.White
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // VM Specs & Hardware Control Card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("vm_control_card"),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = CyberDark),
            border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(CyberBorder))
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = currentVm.distro,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = if (currentVm.status == VmStatus.RUNNING) EmeraldDark.copy(alpha = 0.25f) else CyberSurface
                            ) {
                                Text(
                                    text = currentVm.status.label.uppercase(),
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = if (currentVm.status == VmStatus.RUNNING) EmeraldSuccess else AmberWarning
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Arch: ${currentVm.architecture} • IP: ${currentVm.ipAddress} • Uptime: ${currentVm.uptimeSeconds}s",
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    // Power & Pause Buttons
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { viewModel.vmEngine.pauseVm(currentVm.id) },
                            modifier = Modifier
                                .size(36.dp)
                                .testTag("pause_vm_btn")
                        ) {
                            Icon(
                                imageVector = if (currentVm.status == VmStatus.PAUSED) Icons.Default.PlayArrow else Icons.Default.Pause,
                                contentDescription = "Pause",
                                tint = CyanPrimary
                            )
                        }

                        Spacer(modifier = Modifier.width(4.dp))

                        Button(
                            onClick = { viewModel.vmEngine.toggleVmPower(currentVm.id) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (currentVm.status == VmStatus.RUNNING) CrimsonError else EmeraldDark
                            ),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            modifier = Modifier.testTag("power_vm_btn")
                        ) {
                            Icon(
                                imageVector = if (currentVm.status == VmStatus.RUNNING) Icons.Default.PowerSettingsNew else Icons.Default.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (currentVm.status == VmStatus.RUNNING) "Stop" else "Boot",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Sub-tab toggles: Terminal Console vs Snapshot Manager
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TabRow(
                        selectedTabIndex = if (activeSubTab == "TERMINAL") 0 else 1,
                        modifier = Modifier.width(220.dp),
                        containerColor = Color.Transparent,
                        divider = {},
                        indicator = {}
                    ) {
                        Tab(
                            selected = activeSubTab == "TERMINAL",
                            onClick = { activeSubTab = "TERMINAL" },
                            text = { Text("Shell Console", fontSize = 12.sp, fontWeight = FontWeight.SemiBold) },
                            selectedContentColor = CyanPrimary,
                            unselectedContentColor = Color.Gray
                        )
                        Tab(
                            selected = activeSubTab == "SNAPSHOTS",
                            onClick = { activeSubTab = "SNAPSHOTS" },
                            text = { Text("Snapshots (${snapshots.size})", fontSize = 12.sp, fontWeight = FontWeight.SemiBold) },
                            selectedContentColor = CyanPrimary,
                            unselectedContentColor = Color.Gray
                        )
                    }

                    FilledTonalButton(
                        onClick = { showSnapshotDialog = true },
                        modifier = Modifier
                            .height(30.dp)
                            .testTag("take_snapshot_btn"),
                        colors = ButtonDefaults.filledTonalButtonColors(containerColor = CyberSurface, contentColor = CyanPrimary),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Snapshot", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Content Area: Either Terminal or Snapshots
        if (activeSubTab == "TERMINAL") {
            TerminalView(
                lines = terminalLines,
                onExecuteCommand = { cmd -> viewModel.vmEngine.executeCommand(cmd) },
                modifier = Modifier.weight(1f)
            )
        } else {
            // Snapshot Manager List
            Card(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("snapshot_manager_card"),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = CyberDark),
                border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(CyberBorder))
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "VM STATE SNAPSHOTS & RECOVERY POINTS",
                        style = MaterialTheme.typography.labelSmall,
                        color = CyanSecondary,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    if (snapshots.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Default.History, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(48.dp))
                                Spacer(modifier = Modifier.height(10.dp))
                                Text("No State Snapshots Yet", fontWeight = FontWeight.Bold, color = Color.White)
                                Text(
                                    "Tap 'Snapshot' above to capture a zero-downtime recovery point of the current virtual environment.",
                                    fontSize = 12.sp,
                                    color = Color.LightGray,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(snapshots) { snap ->
                                SnapshotItemCard(
                                    snapshot = snap,
                                    onRestore = { viewModel.vmEngine.restoreSnapshot(snap) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SnapshotItemCard(
    snapshot: SnapshotRecord,
    onRestore: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(containerColor = CyberSurface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = snapshot.name,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    fontSize = 13.sp
                )
                Text(
                    text = snapshot.description,
                    fontSize = 11.sp,
                    color = Color.LightGray,
                    maxLines = 1
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${snapshot.baseDistro} • ${snapshot.sizeMb}MB • SHA: ${snapshot.checksum.take(12)}...",
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    color = CyanSecondary
                )
            }

            OutlinedButton(
                onClick = onRestore,
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = AmberWarning),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                modifier = Modifier.testTag("restore_snapshot_${snapshot.id}")
            ) {
                Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Restore", fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}
