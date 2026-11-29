package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.NexusTab
import com.example.ui.NexusViewModel
import com.example.ui.components.HardwareAuditDialog
import com.example.ui.components.SecurityPinDialog
import com.example.ui.screens.*
import com.example.ui.theme.*

class MainActivity : ComponentActivity() {
    private val viewModel: NexusViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val settings by viewModel.settingsFlow.collectAsState()
            val currentTab by viewModel.currentTab.collectAsState()
            val isAppLocked by viewModel.isAppLocked.collectAsState()
            val hardwareAuditResult by viewModel.hardwareAuditResult.collectAsState()
            val userMessage by viewModel.userMessage.collectAsState()
            val snackbarHostState = remember { SnackbarHostState() }

            // Theme toggle: Dark, Light, or System Default
            val isDark = when (settings.themeMode) {
                "DARK" -> true
                "LIGHT" -> false
                else -> isSystemInDarkTheme()
            }

            LaunchedEffect(userMessage) {
                userMessage?.let {
                    snackbarHostState.showSnackbar(it)
                    viewModel.clearUserMessage()
                }
            }

            // BackHandler: navigate back to Dashboard before exiting app
            BackHandler(enabled = currentTab != NexusTab.DASHBOARD) {
                viewModel.setTab(NexusTab.DASHBOARD)
            }

            NexusOSTheme(darkTheme = isDark) {
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    bottomBar = {
                        NavigationBar(
                            modifier = Modifier.testTag("main_navigation_bar"),
                            containerColor = if (isDark) CyberDark else LightSurface,
                            tonalElevation = 8.dp,
                            windowInsets = WindowInsets.navigationBars
                        ) {
                            NexusTab.values().forEach { tab ->
                                val selected = currentTab == tab
                                val icon = when (tab) {
                                    NexusTab.DASHBOARD -> Icons.Default.Dashboard
                                    NexusTab.REPAIR -> Icons.Default.Healing
                                    NexusTab.VIRTUALIZE -> Icons.Default.Terminal
                                    NexusTab.USB_DEPLOY -> Icons.Default.Usb
                                    NexusTab.ISO_BUILDER -> Icons.Default.Build
                                    NexusTab.DOCS -> Icons.Default.MenuBook
                                    NexusTab.SETTINGS -> Icons.Default.Settings
                                }

                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { viewModel.setTab(tab) },
                                    icon = {
                                        Icon(
                                            imageVector = icon,
                                            contentDescription = tab.title,
                                            tint = if (selected) CyanPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = tab.title,
                                            fontSize = 10.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                            color = if (selected) CyanPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        indicatorColor = CyberSurface
                                    ),
                                    modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                                )
                            }
                        }
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        when (currentTab) {
                            NexusTab.DASHBOARD -> DashboardScreen(viewModel = viewModel)
                            NexusTab.REPAIR -> RepairScreen(viewModel = viewModel)
                            NexusTab.VIRTUALIZE -> VirtualizationScreen(viewModel = viewModel)
                            NexusTab.USB_DEPLOY -> IsoDeployScreen(viewModel = viewModel)
                            NexusTab.ISO_BUILDER -> IsoBuilderScreen(viewModel = viewModel)
                            NexusTab.DOCS -> DocsScreen(viewModel = viewModel)
                            NexusTab.SETTINGS -> SettingsScreen(viewModel = viewModel)
                        }

                        // Security PIN & Biometric Dialog Overlay
                        if (isAppLocked) {
                            SecurityPinDialog(
                                onUnlock = { pin -> viewModel.unlockWithPin(pin) },
                                onDismiss = { /* Non-dismissible without valid PIN */ }
                            )
                        }

                        // Security & Authentication Suite Modal
                        val isAuthModalOpen by viewModel.isAuthModalOpen.collectAsState()
                        if (isAuthModalOpen) {
                            com.example.ui.components.AuthScreenModal(
                                securityEngine = viewModel.securityAuthEngine,
                                currentHashedPassword = settings.hashedPassword,
                                isMfaEnabled = settings.isMfaEnabled,
                                totpSecret = settings.totpSecret,
                                failedAttemptsCount = settings.failedAttemptsCount,
                                lockoutUntilMs = settings.lockoutUntilMs,
                                onLoginSuccess = {
                                    viewModel.closeAuthModal()
                                    viewModel.showMessage("Authenticated session established.")
                                },
                                onSaveNewPassword = { newHash ->
                                    viewModel.saveMasterPassword(newHash)
                                },
                                onEnableMfa = { secret ->
                                    viewModel.enableMfa(secret)
                                },
                                onDisableMfa = {
                                    viewModel.disableMfa()
                                },
                                onRecordFailedAttempt = {
                                    viewModel.recordFailedAuthAttempt()
                                },
                                onResetLockout = {
                                    viewModel.resetAuthLockout()
                                },
                                onDismiss = { viewModel.closeAuthModal() }
                            )
                        }

                        // Hardware Driver Audit Dialog Overlay
                        hardwareAuditResult?.let { audit ->
                            HardwareAuditDialog(
                                result = audit,
                                onDismiss = { viewModel.dismissHardwareAudit() }
                            )
                        }
                    }
                }
            }
        }
    }
}
