package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.HostLinkStatus
import com.example.ui.theme.*

@Composable
fun HostLinkBridgePanel(
    hostLinkStatus: HostLinkStatus,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    onToggleAutoConnect: (Boolean) -> Unit,
    onPingHost: () -> Unit,
    onSyncTelemetry: () -> Unit,
    onSimulatePlugIn: () -> Unit,
    modifier: Modifier = Modifier,
    bridgeAuthToken: String = "",
    adbReverseCommand: String = "adb reverse tcp:8000 tcp:8000 && adb forward tcp:8080 tcp:8080",
    onRefreshInterfaces: () -> Unit = {},
    onRotateBridgeToken: () -> Unit = {},
    onUpdateEndpoints: (pcUrl: String, termuxUrl: String, targetToken: String) -> Unit = { _, _, _ -> },
    onProbeTermux: () -> Unit = {},
    onTriggerTermuxCamera: () -> Unit = {},
    onTriggerTermuxRecord: () -> Unit = {},
    onShowMessage: (String) -> Unit = {}
) {
    val clipboard = LocalClipboardManager.current
    var targetUrlInput by remember(hostLinkStatus.targetEndpointUrl) {
        mutableStateOf(hostLinkStatus.targetEndpointUrl)
    }
    var targetTokenInput by remember { mutableStateOf("") }
    var showTargetToken by remember { mutableStateOf(false) }
    var showBridgeToken by remember { mutableStateOf(false) }
    var showSetupGuide by remember { mutableStateOf(false) }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("host_link_bridge_card"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = CyberDark),
        border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(CyberBorder))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Header Row with Host Link & Phone HTTP Server Status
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
                            .size(40.dp)
                            .background(
                                if (hostLinkStatus.isConnectedToHost) EmeraldDark.copy(alpha = 0.3f) else CyberSurface,
                                CircleShape
                            )
                            .border(
                                1.dp,
                                if (hostLinkStatus.isConnectedToHost) EmeraldSuccess else CyanPrimary.copy(alpha = 0.4f),
                                CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.Lan,
                            contentDescription = "Host Link",
                            tint = if (hostLinkStatus.isConnectedToHost) EmeraldSuccess else CyanPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "PC / Laptop & Termux Bridge",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = if (hostLinkStatus.serverListening) {
                                "Phone Server: http://${hostLinkStatus.virtualIpAddress}:${hostLinkStatus.port}"
                            } else if (hostLinkStatus.isConnectedToHost) {
                                "Active Link: ${hostLinkStatus.activeInterfaceName} (${hostLinkStatus.virtualIpAddress})"
                            } else {
                                "Disconnected: Plug USB cable or enable bridge"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = if (hostLinkStatus.serverListening || hostLinkStatus.isConnectedToHost) {
                        EmeraldDark.copy(alpha = 0.3f)
                    } else CyberSurface,
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp,
                        if (hostLinkStatus.serverListening) EmeraldSuccess
                        else if (hostLinkStatus.isConnectedToHost) CyanPrimary
                        else CrimsonError.copy(alpha = 0.6f)
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .background(
                                    when {
                                        hostLinkStatus.serverListening -> EmeraldSuccess
                                        hostLinkStatus.isConnectedToHost -> CyanPrimary
                                        else -> CrimsonError
                                    },
                                    CircleShape
                                )
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = when {
                                hostLinkStatus.serverListening -> "PORT ${hostLinkStatus.port} LIVE"
                                hostLinkStatus.isConnectedToHost -> "PC LINKED"
                                else -> "OFFLINE"
                            },
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = when {
                                hostLinkStatus.serverListening -> EmeraldSuccess
                                hostLinkStatus.isConnectedToHost -> CyanPrimary
                                else -> CrimsonError
                            },
                            letterSpacing = 0.5.sp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Detected Network / USB Tethering Interfaces Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "PHONE ENDPOINTS (${hostLinkStatus.activeInterfaceName}):",
                    style = MaterialTheme.typography.labelSmall,
                    color = CyanSecondary,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onRefreshInterfaces,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("refresh_network_interfaces_btn")
                ) {
                    Icon(
                        Icons.Default.Refresh,
                        contentDescription = "Refresh Network Interfaces",
                        tint = CyanPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            if (hostLinkStatus.availableEndpoints.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    hostLinkStatus.availableEndpoints.forEach { endpoint ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = CyberSurface,
                            border = androidx.compose.foundation.BorderStroke(1.dp, CyberBorder)
                        ) {
                            Text(
                                text = endpoint,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                color = if (endpoint.contains("USB Tethering", ignoreCase = true)) EmeraldSuccess else Color.LightGray
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
            }

            // Phone Companion Server Bearer Token Card
            if (bridgeAuthToken.isNotBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CyberSurface, RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "INCOMING BRIDGE BEARER TOKEN",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = CyanSecondary
                        )
                        Text(
                            text = if (showBridgeToken) bridgeAuthToken else "${bridgeAuthToken.take(6)}••••••••••••••••••••",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            color = Color.White
                        )
                    }
                    Row {
                        IconButton(
                            onClick = { showBridgeToken = !showBridgeToken },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = if (showBridgeToken) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = "Toggle Bridge Token Visibility",
                                tint = Color.LightGray,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(bridgeAuthToken))
                                onShowMessage("Copied bridge Bearer token to clipboard")
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("copy_bridge_token_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.ContentCopy,
                                contentDescription = "Copy Bridge Token",
                                tint = CyanPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(
                            onClick = onRotateBridgeToken,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("rotate_bridge_token_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Autorenew,
                                contentDescription = "Rotate Bridge Token",
                                tint = AmberWarning,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
            }

            // Auto-Connect Plug Switch Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CyberSurface, RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.Usb,
                        contentDescription = null,
                        tint = CyanSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Auto-Connect Bridge on Cable Plug-in",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                        Text(
                            text = "Listens for USB_STATE events & RNDIS/NCM tethering",
                            fontSize = 10.sp,
                            color = Color.Gray
                        )
                    }
                }

                Switch(
                    checked = hostLinkStatus.autoConnectOnPlug,
                    onCheckedChange = onToggleAutoConnect,
                    modifier = Modifier.testTag("auto_connect_plug_switch"),
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = CyanPrimary,
                        checkedTrackColor = CyberSurfaceVariant
                    )
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Outbound Target PC / Termux Endpoint Editor
            Text(
                text = "TARGET PC / TERMUX FASTAPI ENDPOINT:",
                style = MaterialTheme.typography.labelSmall,
                color = CyanSecondary,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(6.dp))

            OutlinedTextField(
                value = targetUrlInput,
                onValueChange = { targetUrlInput = it },
                label = { Text("Endpoint URL (e.g. http://127.0.0.1:8000)", fontSize = 11.sp) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("host_target_url_input"),
                shape = RoundedCornerShape(10.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = CyanPrimary,
                    unfocusedBorderColor = CyberBorder,
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White
                )
            )
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = targetTokenInput,
                    onValueChange = { targetTokenInput = it },
                    label = { Text("Remote Bearer Token (optional)", fontSize = 11.sp) },
                    singleLine = true,
                    visualTransformation = if (showTargetToken) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showTargetToken = !showTargetToken }) {
                            Icon(
                                if (showTargetToken) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = "Toggle Target Token",
                                tint = Color.LightGray,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("host_target_token_input"),
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CyanPrimary,
                        unfocusedBorderColor = CyberBorder,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    )
                )
                Button(
                    onClick = { onUpdateEndpoints(targetUrlInput, targetUrlInput, targetTokenInput) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("apply_host_endpoint_btn"),
                    colors = ButtonDefaults.buttonColors(containerColor = CyberSurfaceVariant, contentColor = CyanPrimary),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Save", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Connection Metrics & Real Status Grid
            Text(
                text = "REAL-TIME LINK TELEMETRY:",
                style = MaterialTheme.typography.labelSmall,
                color = CyanSecondary,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.5.sp
            )
            Spacer(modifier = Modifier.height(6.dp))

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
                    MetricTile(
                        icon = Icons.Default.Laptop,
                        label = "Connected Host",
                        value = hostLinkStatus.hostName,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    MetricTile(
                        icon = Icons.Default.Language,
                        label = "Phone Bridge Address",
                        value = "${hostLinkStatus.virtualIpAddress}:${hostLinkStatus.port}",
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    MetricTile(
                        icon = Icons.Default.Timer,
                        label = "Measured RTT",
                        value = if (hostLinkStatus.latencyMs > 0) "${hostLinkStatus.latencyMs} ms" else "—",
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    MetricTile(
                        icon = Icons.AutoMirrored.Filled.CompareArrows,
                        label = "HTTP Packets Tx / Rx",
                        value = "${hostLinkStatus.packetsSent} / ${hostLinkStatus.packetsReceived}",
                        modifier = Modifier.weight(1f)
                    )
                }

                Text(
                    text = "Status: ${hostLinkStatus.lastHttpStatus}",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    color = if (hostLinkStatus.lastHttpStatus.contains("OK") || hostLinkStatus.lastHttpStatus.contains("Online") || hostLinkStatus.lastHttpStatus.contains("200") || hostLinkStatus.lastHttpStatus.contains("listening")) EmeraldSuccess else AmberWarning
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Primary Bridge Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!hostLinkStatus.isConnectedToHost) {
                    Button(
                        onClick = onConnect,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("connect_host_btn"),
                        colors = ButtonDefaults.buttonColors(containerColor = CyanPrimary, contentColor = CyberBlack),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(vertical = 4.dp)
                    ) {
                        Icon(Icons.Default.Power, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Connect Link", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                } else {
                    OutlinedButton(
                        onClick = onDisconnect,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("disconnect_host_btn"),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = CrimsonError),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(vertical = 4.dp)
                    ) {
                        Icon(Icons.Default.PowerOff, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Disconnect", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }

                    Button(
                        onClick = onPingHost,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("ping_host_btn"),
                        colors = ButtonDefaults.buttonColors(containerColor = CyberSurfaceVariant, contentColor = CyanPrimary),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(vertical = 4.dp)
                    ) {
                        Icon(Icons.Default.Radar, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Ping Host", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }
                }

                Button(
                    onClick = onSyncTelemetry,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("sync_telemetry_btn"),
                    enabled = hostLinkStatus.isConnectedToHost,
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldDark, contentColor = Color.White),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(vertical = 4.dp)
                ) {
                    Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Sync POST", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                }

                IconButton(
                    onClick = onSimulatePlugIn,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("simulate_plug_btn")
                ) {
                    Icon(Icons.Default.Usb, contentDescription = "Re-check USB Plug Event", tint = CyanSecondary)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Termux FastAPI Hardware Bridge Section (connects directly to user's api.py / main.py endpoints)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = CyberSurface,
                border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    if (hostLinkStatus.termuxOnline) EmeraldSuccess.copy(alpha = 0.6f) else CyberBorder
                )
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Termux FastAPI Hardware Bridge",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = if (hostLinkStatus.termuxOnline) {
                                    "${hostLinkStatus.termuxSystemName} • Battery: ${hostLinkStatus.termuxBatterySummary.ifBlank { "Online" }}"
                                } else {
                                    "Connects to FastAPI (/ , /battery, /camera, /record) at ${hostLinkStatus.termuxEndpointUrl}"
                                },
                                fontSize = 10.sp,
                                color = if (hostLinkStatus.termuxOnline) EmeraldSuccess else Color.Gray
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onProbeTermux,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("probe_termux_btn"),
                            colors = ButtonDefaults.buttonColors(containerColor = CyberDark, contentColor = CyanPrimary),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                        ) {
                            Icon(Icons.Default.Terminal, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Probe API", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }

                        OutlinedButton(
                            onClick = onTriggerTermuxCamera,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("trigger_termux_camera_btn"),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.LightGray),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                        ) {
                            Icon(Icons.Default.PhotoCamera, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Cam Snap", fontSize = 11.sp)
                        }

                        OutlinedButton(
                            onClick = onTriggerTermuxRecord,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("trigger_termux_record_btn"),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.LightGray),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                        ) {
                            Icon(Icons.Default.Mic, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Rec 5s", fontSize = 11.sp)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Collapsible PC / ADB / Termux Setup Helper
            TextButton(
                onClick = { showSetupGuide = !showSetupGuide },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
            ) {
                Icon(
                    imageVector = if (showSetupGuide) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = "Toggle Setup Commands",
                    tint = CyanSecondary
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (showSetupGuide) "Hide PC & Termux Tunnel Commands" else "Show PC & Termux USB Tunnel Commands",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = CyanSecondary
                )
            }

            AnimatedVisibility(visible = showSetupGuide) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CyberBlack, RoundedCornerShape(10.dp))
                        .border(1.dp, CyberBorder, RoundedCornerShape(10.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "1. USB Cable Tunnel (Run on PC):",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = CyanPrimary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = adbReverseCommand,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            color = TerminalText,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(adbReverseCommand))
                                onShowMessage("Copied ADB tunnel command")
                            },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "Copy ADB command", tint = CyanPrimary, modifier = Modifier.size(16.dp))
                        }
                    }

                    Text(
                        text = "2. Query Phone Bridge from PC (with Bearer token above):",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = CyanPrimary
                    )
                    val curlCmd = "curl -H \"Authorization: Bearer ${bridgeAuthToken.take(10)}...\" http://${hostLinkStatus.virtualIpAddress}:${hostLinkStatus.port}/status"
                    Text(
                        text = curlCmd,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        color = Color.LightGray
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Diagnostic Log Stream
            Text(
                text = "COMMUNICATION LINK LOG STREAM:",
                style = MaterialTheme.typography.labelSmall,
                color = Color.Gray,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(100.dp)
                    .background(CyberBlack, RoundedCornerShape(8.dp))
                    .border(1.dp, CyberBorder, RoundedCornerShape(8.dp))
                    .padding(8.dp)
            ) {
                LazyColumn(reverseLayout = true) {
                    items(hostLinkStatus.logMessages.takeLast(12).reversed()) { log ->
                        Text(
                            text = log,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            color = when {
                                log.contains("ACK") || log.contains("Connected") || log.contains("LIVE") || log.contains("Served") -> EmeraldSuccess
                                log.contains("ERROR") || log.contains("FAIL") || log.contains("Rejected") -> CrimsonError
                                else -> Color.LightGray
                            },
                            lineHeight = 13.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricTile(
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
