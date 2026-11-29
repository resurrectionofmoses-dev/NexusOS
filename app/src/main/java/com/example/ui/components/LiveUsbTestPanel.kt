package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import com.example.model.DeploymentMode
import com.example.model.IsoRecord
import com.example.model.UsbDeploymentState
import com.example.model.UsbMode
import com.example.ui.theme.*

enum class LiveUsbTestMode(val label: String, val description: String) {
    BOOT_SEQUENCE("Boot Sequence Test", "Verifies UEFI/BIOS handshake and tests direct USB-C OS boot stream"),
    DATA_TRANSFER("Data Transfer Benchmark", "Tests 10Gbps SuperSpeed payload streaming and block hash checksum integrity")
}

@Composable
fun LiveUsbTestPanel(
    usbState: UsbDeploymentState,
    availableIsos: List<IsoRecord>,
    onStartTest: (iso: IsoRecord, mode: LiveUsbTestMode) -> Unit,
    onStopTest: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTestMode by remember { mutableStateOf(LiveUsbTestMode.BOOT_SEQUENCE) }
    var selectedIsoId by remember { mutableStateOf(availableIsos.firstOrNull()?.id ?: "iso-ubuntu-lts") }

    val defaultIso = remember(selectedIsoId, availableIsos) {
        availableIsos.find { it.id == selectedIsoId } ?: IsoRecord(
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
    }

    val isRunningTest = usbState.deploymentMode != DeploymentMode.IDLE && usbState.usbMode == UsbMode.TYPE_C_SUPER_SPEED

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("live_usb_test_card"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = CyberDark),
        border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(CyberBorder))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Header Row with C-to-C Status Indicator
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .background(CyanPrimary.copy(alpha = 0.15f), CircleShape)
                            .border(1.dp, CyanPrimary.copy(alpha = 0.5f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.Cable,
                            contentDescription = "USB Type-C",
                            tint = CyanPrimary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Live USB Type-C to Type-C Diagnostic",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = "Direct C-to-C Hardware Telemetry & Boot Test",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = if (isRunningTest) EmeraldDark.copy(alpha = 0.3f) else CyberSurface,
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp,
                        if (isRunningTest) EmeraldSuccess else CyanPrimary.copy(alpha = 0.4f)
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .background(if (isRunningTest) EmeraldSuccess else CyanPrimary, CircleShape)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isRunningTest) "TEST RUNNING" else "C-to-C LINK READY",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isRunningTest) EmeraldSuccess else CyanPrimary,
                            letterSpacing = 0.5.sp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Detected Hardware Telemetry Grid
            Text(
                text = "DETECTED HARDWARE & CABLE PARAMETERS:",
                style = MaterialTheme.typography.labelSmall,
                color = CyanSecondary,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.5.sp
            )
            Spacer(modifier = Modifier.height(8.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CyberSurface, RoundedCornerShape(12.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    HardwareSpecChip(
                        icon = Icons.Default.Computer,
                        label = "Connected Host",
                        value = usbState.clientHostName ?: "Target PC (x86_64 UEFI)",
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    HardwareSpecChip(
                        icon = Icons.Default.Speed,
                        label = "PHY Link Rate",
                        value = "10 Gbps (USB 3.1 Gen 2)",
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    HardwareSpecChip(
                        icon = Icons.Default.ElectricBolt,
                        label = "Power Delivery",
                        value = "15W PD (5.0V / 3.0A)",
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    HardwareSpecChip(
                        icon = Icons.Default.SettingsEthernet,
                        label = "CC Orientation",
                        value = "Channel 1 Active (Dual-Role)",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Test Mode Selection Tabs
            Text(
                text = "SELECT TEST PROFILE:",
                style = MaterialTheme.typography.labelSmall,
                color = CyanSecondary,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.5.sp
            )
            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LiveUsbTestMode.values().forEach { mode ->
                    val isSelected = selectedTestMode == mode
                    Surface(
                        onClick = { if (!isRunningTest) selectedTestMode = mode },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("test_mode_${mode.name}"),
                        shape = RoundedCornerShape(10.dp),
                        color = if (isSelected) CyberSurfaceVariant else CyberSurface,
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            if (isSelected) CyanPrimary else Color.Transparent
                        )
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                RadioButton(
                                    selected = isSelected,
                                    onClick = { if (!isRunningTest) selectedTestMode = mode },
                                    colors = RadioButtonDefaults.colors(selectedColor = CyanPrimary),
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = mode.label,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) Color.White else Color.Gray
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = mode.description,
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                lineHeight = 13.sp
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Select Target ISO Payload
            Text(
                text = "TEST OS IMAGE PAYLOAD:",
                style = MaterialTheme.typography.labelSmall,
                color = CyanSecondary,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.5.sp
            )
            Spacer(modifier = Modifier.height(6.dp))

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                color = CyberSurface
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.DiscFull, contentDescription = null, tint = CyanPrimary, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = defaultIso.name,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = "Arch: ${defaultIso.architecture} | Size: ${defaultIso.sizeBytes / (1024 * 1024)} MB",
                                fontSize = 10.sp,
                                color = Color.Gray
                            )
                        }
                    }

                    if (availableIsos.size > 1 && !isRunningTest) {
                        TextButton(onClick = {
                            val nextIndex = (availableIsos.indexOfFirst { it.id == selectedIsoId } + 1) % availableIsos.size
                            selectedIsoId = availableIsos[nextIndex].id
                        }) {
                            Text("Change", fontSize = 11.sp, color = CyanPrimary)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Action Buttons: Start C-to-C Test Button & Stop Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!isRunningTest) {
                    Button(
                        onClick = { onStartTest(defaultIso, selectedTestMode) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("start_c_to_c_test_btn"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CyanPrimary,
                            contentColor = CyberBlack
                        )
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "START C-TO-C LIVE TEST",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            letterSpacing = 0.5.sp
                        )
                    }
                } else {
                    Button(
                        onClick = { onStartTest(defaultIso, selectedTestMode) },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("restart_c_to_c_test_btn"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EmeraldDark,
                            contentColor = Color.White
                        )
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("RESTART TEST", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }

                    OutlinedButton(
                        onClick = onStopTest,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("stop_c_to_c_test_btn"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = CrimsonError),
                        border = androidx.compose.foundation.BorderStroke(1.dp, CrimsonError)
                    ) {
                        Icon(Icons.Default.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("STOP TEST", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            }

            // Real-Time Test Telemetry Gauge & Progress Visualization
            AnimatedVisibility(visible = isRunningTest) {
                Column(modifier = Modifier.padding(top = 16.dp)) {
                    Divider(color = CyberBorder)
                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = "LIVE C-TO-C TRANSMISSION TELEMETRY",
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldSuccess,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    val progressFraction = if (usbState.totalSizeBytes > 0) {
                        (usbState.bytesTransferred.toFloat() / usbState.totalSizeBytes.toFloat()).coerceIn(0f, 1f)
                    } else 0f

                    LinearProgressIndicator(
                        progress = { progressFraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .testTag("c_to_c_test_progress"),
                        color = EmeraldSuccess,
                        trackColor = CyberSurface
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${usbState.bytesTransferred / (1024 * 1024)} MB / ${usbState.totalSizeBytes / (1024 * 1024)} MB (${(progressFraction * 100).toInt()}%)",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            color = Color.White
                        )

                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = CyberSurfaceVariant
                        ) {
                            Text(
                                text = "${"%.1f".format(usbState.transferSpeedMBps)} MB/s",
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = CyanPrimary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Log output console box
                    Text(
                        text = "DIAGNOSTIC LOG STREAM:",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.Gray,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(110.dp)
                            .background(CyberBlack, RoundedCornerShape(8.dp))
                            .border(1.dp, CyberBorder, RoundedCornerShape(8.dp))
                            .padding(8.dp)
                    ) {
                        LazyColumn(reverseLayout = true) {
                            items(usbState.logMessages.takeLast(10).reversed()) { log ->
                                Text(
                                    text = log,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.sp,
                                    color = if (log.contains("Passed") || log.contains("ACK")) EmeraldSuccess else Color.LightGray,
                                    lineHeight = 13.sp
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
private fun HardwareSpecChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = CyanSecondary, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Column {
            Text(label, fontSize = 9.sp, color = Color.Gray)
            Text(value, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
        }
    }
}
