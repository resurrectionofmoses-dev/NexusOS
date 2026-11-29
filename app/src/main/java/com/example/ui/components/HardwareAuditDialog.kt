package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.service.HardwareAuditResult
import com.example.ui.theme.*

@Composable
fun HardwareAuditDialog(
    result: HardwareAuditResult,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.85f)
                .testTag("hardware_audit_dialog"),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = CyberDark),
            border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(CyberBorder))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Memory,
                            contentDescription = "Hardware",
                            tint = CyanPrimary,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Hardware Driver Audit",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = "PC Workstation Compatibility",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("close_audit_btn")) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.LightGray)
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Score banner
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = when (result.compatibilityRating) {
                            "EXCELLENT" -> EmeraldDark.copy(alpha = 0.25f)
                            "GOOD" -> CyanPrimary.copy(alpha = 0.15f)
                            "WARNING" -> AmberWarning.copy(alpha = 0.2f)
                            else -> CrimsonError.copy(alpha = 0.2f)
                        }
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Compatibility Rating: ${result.compatibilityRating}",
                                fontWeight = FontWeight.Bold,
                                color = when (result.compatibilityRating) {
                                    "EXCELLENT" -> EmeraldSuccess
                                    "GOOD" -> CyanPrimary
                                    "WARNING" -> AmberWarning
                                    else -> CrimsonError
                                },
                                fontSize = 14.sp
                            )
                            Text(
                                text = result.summary,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                        }
                        Text(
                            text = "${result.overallScorePercent}%",
                            fontSize = 32.sp,
                            fontWeight = FontWeight.Black,
                            fontFamily = FontFamily.Monospace,
                            color = when (result.compatibilityRating) {
                                "EXCELLENT" -> EmeraldSuccess
                                "GOOD" -> CyanPrimary
                                "WARNING" -> AmberWarning
                                else -> CrimsonError
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Recommended kernel params if any
                if (result.recommendedKernelParams.isNotEmpty()) {
                    Text(
                        text = "RECOMMENDED KERNEL BOOT PARAMETERS:",
                        style = MaterialTheme.typography.labelSmall,
                        color = CyanSecondary,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(CyberSurface, RoundedCornerShape(8.dp))
                            .padding(10.dp)
                    ) {
                        Text(
                            text = result.recommendedKernelParams.joinToString(" "),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            color = TerminalText
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                }

                Text(
                    text = "COMPONENT BREAKDOWN:",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(6.dp))

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(result.checks) { check ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            colors = CardDefaults.cardColors(containerColor = CyberSurface)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    imageVector = when (check.status) {
                                        "PASS" -> Icons.Default.CheckCircle
                                        "WARNING" -> Icons.Default.Warning
                                        else -> Icons.Default.Error
                                    },
                                    contentDescription = check.status,
                                    tint = when (check.status) {
                                        "PASS" -> EmeraldSuccess
                                        "WARNING" -> AmberWarning
                                        else -> CrimsonError
                                    },
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = check.component,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color.White,
                                            fontSize = 13.sp
                                        )
                                        Text(
                                            text = check.inspectedValue,
                                            fontSize = 11.sp,
                                            fontFamily = FontFamily.Monospace,
                                            color = CyanSecondary
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = check.details,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.LightGray,
                                        fontSize = 12.sp
                                    )
                                    if (check.requiredPackage != null) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = "Required firmware: ${check.requiredPackage}",
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 11.sp,
                                            color = AmberWarning
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Button(
                    onClick = onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("audit_confirm_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = CyanPrimary, contentColor = CyberBlack)
                ) {
                    Text("Done / Close Audit", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
