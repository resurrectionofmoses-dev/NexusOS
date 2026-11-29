package com.example.ui.screens

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AuditLogRecord
import com.example.model.DeploymentMode
import com.example.model.SystemMetrics
import com.example.model.VmStatus
import com.example.service.HardwareProfile
import com.example.ui.NexusTab
import com.example.ui.NexusViewModel
import com.example.ui.components.DashboardRepairProgressWidget
import com.example.ui.theme.*

@Composable
fun DashboardScreen(
    viewModel: NexusViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val metrics by viewModel.metrics.collectAsState()
    val usbState by viewModel.usbBootServer.deploymentState.collectAsState()
    val vms by viewModel.vmEngine.availableVms.collectAsState()
    val auditLogs by viewModel.auditLogFlow.collectAsState()
    val settings by viewModel.settingsFlow.collectAsState()
    val repairState by viewModel.repairEngine.repairState.collectAsState()
    val healthHistory by viewModel.healthMetricsHistoryFlow.collectAsState()

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // App Header & Security Posture Badge
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("security_status_card"),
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
                                    .background(CyberSurface, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Security,
                                    contentDescription = "Security",
                                    tint = CyanPrimary,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "NexusOS System Hub",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Text(
                                    text = "Moto G (2025) • Rootless Deployment",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        // Encryption chip
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (settings.isE2eeEnabled) EmeraldDark.copy(alpha = 0.2f) else CyberSurface
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .background(if (settings.isE2eeEnabled) EmeraldSuccess else AmberWarning, CircleShape)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (settings.isE2eeEnabled) "E2EE AES-256" else "Standard",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (settings.isE2eeEnabled) EmeraldSuccess else AmberWarning
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = "Hardware keystore encryption active. Zero root privileges required. Rootless PRoot sandboxing enforces application isolation.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.LightGray
                    )
                }
            }
        }

        // Real-Time System Health Telemetry Dashboard (Canvas Charts & Gauges)
        item {
            com.example.ui.components.SystemHealthDashboard(
                metrics = metrics,
                historicalMetrics = healthHistory,
                userSettings = settings,
                onUpdateSettings = { viewModel.updateSettings(it) }
            )
        }

        // Real-Time System Repair Progress Tracking on Dashboard
        if (repairState.isRunning || repairState.isCompleted) {
            item {
                DashboardRepairProgressWidget(
                    repairState = repairState,
                    onViewRepair = { viewModel.setTab(NexusTab.REPAIR) }
                )
            }
        }

        // Multi-OS Emergency System Repair Banner
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dashboard_repair_banner"),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = CyberDark),
                border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(AmberWarning.copy(alpha = 0.5f)))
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
                                    .size(36.dp)
                                    .background(AmberWarning.copy(alpha = 0.2f), RoundedCornerShape(10.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Healing, contentDescription = null, tint = AmberWarning, modifier = Modifier.size(20.dp))
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Universal System Repair",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Text(
                                    text = "Windows • Apple • Linux • IGEL • Unknown",
                                    fontSize = 11.sp,
                                    color = CyanSecondary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        Button(
                            onClick = { viewModel.setTab(NexusTab.REPAIR) },
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = CyberSurfaceVariant, contentColor = AmberWarning),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            modifier = Modifier.testTag("dashboard_open_repair_btn")
                        ) {
                            Text("Launch Doctor", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Automated bootloader repair (BCD/GRUB), APFS/NTFS filesystem doctors, DFU recovery, and raw GPT/MBR sector reconstructor.",
                        fontSize = 11.sp,
                        color = Color.LightGray
                    )
                }
            }
        }

        // Active USB Deployment Banner
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("usb_deployment_dashboard_card"),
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
                            Icon(
                                imageVector = Icons.Default.Usb,
                                contentDescription = "USB",
                                tint = if (usbState.deploymentMode != DeploymentMode.IDLE) EmeraldSuccess else CyanPrimary,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "USB PC Deployment Engine",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }

                        AssistChip(
                            onClick = { viewModel.setTab(NexusTab.USB_DEPLOY) },
                            label = { Text(usbState.usbMode.label, fontSize = 11.sp, color = CyanPrimary) },
                            modifier = Modifier.height(28.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    if (usbState.deploymentMode != DeploymentMode.IDLE) {
                        val progress = if (usbState.totalSizeBytes > 0) {
                            (usbState.bytesTransferred.toFloat() / usbState.totalSizeBytes.toFloat()).coerceIn(0f, 1f)
                        } else 0f

                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Streaming: ${usbState.currentIsoName ?: "ISO"}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = EmeraldSuccess
                                )
                                Text(
                                    text = "${"%.1f".format(usbState.transferSpeedMBps)} MB/s",
                                    fontFamily = FontFamily.Monospace,
                                    color = CyanPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp),
                                color = EmeraldSuccess,
                                trackColor = CyberSurface
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${usbState.bytesTransferred / (1024 * 1024)} MB / ${usbState.totalSizeBytes / (1024 * 1024)} MB transferred to ${usbState.clientHostName ?: "PC"}",
                                fontSize = 11.sp,
                                color = Color.LightGray,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    } else {
                        Text(
                            text = "Connect Moto G to PC via USB cable. Select any downloaded ISO to install Linux without CD/USB thumb drive.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.LightGray
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = { viewModel.setTab(NexusTab.USB_DEPLOY) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("open_usb_deploy_btn"),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = CyanPrimary)
                        ) {
                            Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Open ISO Downloader & USB Deployer")
                        }
                    }
                }
            }
        }

        // Quick Launch Rootless VM Section
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "VIRTUAL ENVIRONMENTS",
                    style = MaterialTheme.typography.labelSmall,
                    color = CyanSecondary,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
                TextButton(
                    onClick = { viewModel.setTab(NexusTab.VIRTUALIZE) },
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Text("View Shell & Snaps", fontSize = 12.sp, color = CyanPrimary)
                }
            }
            Spacer(modifier = Modifier.height(4.dp))

            vms.take(2).forEach { vm ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = CyberDark),
                    border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(CyberBorder))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .background(
                                            if (vm.status == VmStatus.RUNNING) EmeraldSuccess else Color.Gray,
                                            CircleShape
                                        )
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = vm.name,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    fontSize = 14.sp
                                )
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "${vm.distro} • ${vm.architecture} • ${vm.allocatedRamMb}MB RAM",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Button(
                            onClick = {
                                viewModel.vmEngine.toggleVmPower(vm.id)
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (vm.status == VmStatus.RUNNING) CyberSurfaceVariant else EmeraldDark
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = if (vm.status == VmStatus.RUNNING) "Stop" else "Boot",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
        }

        // Action Hub (Hardware Audit & Export Reports: PDF, JSON, CSV)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "SYSTEM TOOLS & DATA EXPORT",
                    style = MaterialTheme.typography.labelSmall,
                    color = CyanSecondary,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(
                        onClick = {
                            viewModel.runHardwareAudit(
                                HardwareProfile(architecture = "x86_64", ramGb = 16),
                                "Ubuntu 24.04 LTS"
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .testTag("run_hardware_audit_btn"),
                        colors = ButtonDefaults.filledTonalButtonColors(containerColor = CyberDark, contentColor = CyanPrimary),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) {
                        Icon(Icons.Default.Memory, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Audit Drivers", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }

                    FilledTonalButton(
                        onClick = { viewModel.exportPdfReport(context) },
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .testTag("export_pdf_report_btn"),
                        colors = ButtonDefaults.filledTonalButtonColors(containerColor = CyberDark, contentColor = EmeraldSuccess),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("PDF Report", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(
                        onClick = { viewModel.exportDataAsJson(context) },
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .testTag("export_json_btn"),
                        colors = ButtonDefaults.filledTonalButtonColors(containerColor = CyberDark, contentColor = AmberWarning),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) {
                        Icon(Icons.Default.Code, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Export JSON", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }

                    FilledTonalButton(
                        onClick = { viewModel.exportDataAsCsv(context) },
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .testTag("export_csv_btn"),
                        colors = ButtonDefaults.filledTonalButtonColors(containerColor = CyberDark, contentColor = CyanSecondary),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) {
                        Icon(Icons.Default.TableChart, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Export CSV", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        // Recent Audit Activity Log Snippet
        item {
            Text(
                text = "RECENT SYSTEM AUDIT LOG",
                style = MaterialTheme.typography.labelSmall,
                color = CyanSecondary,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )
            Spacer(modifier = Modifier.height(6.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = CyberDark)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    if (auditLogs.isEmpty()) {
                        Text("No audit events recorded yet.", fontSize = 12.sp, color = Color.Gray)
                    } else {
                        auditLogs.take(3).forEach { log ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .background(
                                                when (log.status) {
                                                    "SUCCESS" -> EmeraldSuccess
                                                    "WARNING" -> AmberWarning
                                                    else -> CyanPrimary
                                                },
                                                CircleShape
                                            )
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "${log.action}: ${log.details}",
                                        fontSize = 11.sp,
                                        color = Color.LightGray,
                                        maxLines = 1
                                    )
                                }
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
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricMiniCard(
    title: String,
    value: String,
    progress: Float,
    icon: ImageVector,
    color: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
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
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Icon(imageVector = icon, contentDescription = title, tint = color, modifier = Modifier.size(16.dp))
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                color = Color.White
            )
            Spacer(modifier = Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp),
                color = color,
                trackColor = CyberSurface
            )
        }
    }
}
