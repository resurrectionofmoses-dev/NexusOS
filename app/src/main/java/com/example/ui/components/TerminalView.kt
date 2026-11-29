package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*

@Composable
fun TerminalView(
    lines: List<String>,
    onExecuteCommand: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var inputCommand by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    // Auto-scroll to bottom on new lines
    LaunchedEffect(lines.size) {
        if (lines.isNotEmpty()) {
            listState.animateScrollToItem(lines.size - 1)
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(TerminalBg, RoundedCornerShape(12.dp))
            .border(1.dp, CyberBorder, RoundedCornerShape(12.dp))
            .padding(10.dp)
            .testTag("terminal_view_container")
    ) {
        // Terminal header bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .background(CrimsonError, RoundedCornerShape(5.dp))
                )
                Spacer(modifier = Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .background(AmberWarning, RoundedCornerShape(5.dp))
                )
                Spacer(modifier = Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .background(EmeraldSuccess, RoundedCornerShape(5.dp))
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "NexusOS Rootless VT100 Shell (PRoot Sandboxed)",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    color = Color.Gray
                )
            }
        }

        // Quick action command chips
        val quickCommands = listOf("neofetch", "apk update", "htop", "uname -a", "df -h", "ip a", "clear", "help")
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            quickCommands.forEach { cmd ->
                AssistChip(
                    onClick = { onExecuteCommand(cmd) },
                    label = {
                        Text(
                            text = cmd,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            color = CyanPrimary
                        )
                    },
                    modifier = Modifier.height(28.dp).testTag("quick_cmd_$cmd"),
                    colors = AssistChipDefaults.assistChipColors(containerColor = CyberSurface)
                )
            }
        }

        // Terminal Output Console
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(Color.Black.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                .padding(8.dp)
        ) {
            items(lines) { line ->
                val textColor = when {
                    line.startsWith("[NEXUS-VIRT]") -> CyanPrimary
                    line.startsWith("[SNAPSHOT]") -> AmberWarning
                    line.startsWith("[DEPLOY]") || line.startsWith("[USB]") -> EmeraldSuccess
                    line.contains("error", ignoreCase = true) -> CrimsonError
                    line.contains("#") -> CyanSecondary
                    else -> TerminalText
                }

                Text(
                    text = line,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    color = textColor
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Virtual modifier key bar (Ctrl, Alt, Tab, Esc, Up, Down)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(bottom = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf("CTRL", "ALT", "TAB", "ESC", "↑", "↓", "|", "/", "-").forEach { key ->
                FilledTonalButton(
                    onClick = {
                        when (key) {
                            "TAB" -> inputCommand += "  "
                            "ESC" -> inputCommand = ""
                            "↑" -> inputCommand = "neofetch"
                            "↓" -> inputCommand = "htop"
                            else -> inputCommand += key.lowercase()
                        }
                    },
                    modifier = Modifier.height(26.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = CyberSurfaceVariant,
                        contentColor = Color.LightGray
                    )
                ) {
                    Text(text = key, fontFamily = FontFamily.Monospace, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Command Input Field
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "$ ",
                fontFamily = FontFamily.Monospace,
                fontSize = 14.sp,
                color = CyanPrimary,
                fontWeight = FontWeight.Bold
            )
            OutlinedTextField(
                value = inputCommand,
                onValueChange = { inputCommand = it },
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
                    .testTag("terminal_input_field"),
                placeholder = {
                    Text(
                        "Enter command...",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        color = Color.DarkGray
                    )
                },
                textStyle = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = FontFamily.Monospace,
                    fontSize = 13.sp,
                    color = Color.White
                ),
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = {
                    if (inputCommand.isNotBlank()) {
                        onExecuteCommand(inputCommand)
                        inputCommand = ""
                    }
                }),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = CyanPrimary,
                    unfocusedBorderColor = CyberBorder,
                    cursorColor = CyanPrimary
                )
            )

            Spacer(modifier = Modifier.width(6.dp))

            IconButton(
                onClick = {
                    if (inputCommand.isNotBlank()) {
                        onExecuteCommand(inputCommand)
                        inputCommand = ""
                    }
                },
                modifier = Modifier
                    .size(44.dp)
                    .background(CyanPrimary, RoundedCornerShape(8.dp))
                    .testTag("send_command_btn")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Send,
                    contentDescription = "Run",
                    tint = CyberBlack,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
