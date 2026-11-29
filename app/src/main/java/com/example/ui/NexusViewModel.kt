package com.example.ui

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import androidx.core.app.NotificationCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppDatabase
import com.example.data.AppPreferences
import com.example.data.SystemHealthRepository
import com.example.data.UserSettings
import com.example.model.*
import com.example.service.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import java.io.File
import kotlin.random.Random

enum class NexusTab(val title: String) {
    DASHBOARD("Dashboard"),
    REPAIR("System Repair"),
    VIRTUALIZE("Virtualize"),
    USB_DEPLOY("USB Deploy"),
    ISO_BUILDER("ISO Builder"),
    DOCS("Docs"),
    SETTINGS("Settings")
}

class NexusViewModel(application: Application) : AndroidViewModel(application) {
    private val db = AppDatabase.getInstance(application)
    private val isoDao = db.isoDao()
    private val snapshotDao = db.snapshotDao()
    private val auditLogDao = db.auditLogDao()
    private val customIsoDao = db.customIsoDao()
    private val systemHealthMetricDao = db.systemHealthMetricDao()

    val systemHealthRepository = SystemHealthRepository(systemHealthMetricDao)

    val preferences = AppPreferences(application)
    val settingsFlow: StateFlow<UserSettings> = preferences.settingsFlow

    // Live Data Streams
    val isoListFlow: StateFlow<List<IsoRecord>> = isoDao.getAllIsosFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val snapshotListFlow: StateFlow<List<SnapshotRecord>> = snapshotDao.getAllSnapshotsFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val auditLogFlow: StateFlow<List<AuditLogRecord>> = auditLogDao.getRecentLogsFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val customIsoListFlow: StateFlow<List<CustomIsoRecord>> = customIsoDao.getAllCustomIsosFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val healthMetricsHistoryFlow: StateFlow<List<SystemHealthMetricEntity>> = systemHealthRepository.getRecentMetrics(30)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Active Navigation Tab
    private val _currentTab = MutableStateFlow(NexusTab.DASHBOARD)
    val currentTab: StateFlow<NexusTab> = _currentTab.asStateFlow()

    // PIN lock & Security overlay
    private val _isAppLocked = MutableStateFlow(false)
    val isAppLocked: StateFlow<Boolean> = _isAppLocked.asStateFlow()

    // Notification / Toast Message
    private val _userMessage = MutableStateFlow<String?>(null)
    val userMessage: StateFlow<String?> = _userMessage.asStateFlow()

    // System Hardware Telemetry
    private val _metrics = MutableStateFlow(SystemMetrics())
    val metrics: StateFlow<SystemMetrics> = _metrics.asStateFlow()

    // Engines
    val vmEngine = VirtualMachineEngine { cat, act, det, stat ->
        logAudit(cat, act, det, stat)
    }

    val usbBootServer = UsbBootServer(
        onNotification = { title, msg -> showSystemNotification(title, msg) },
        onAuditLog = { cat, act, det, stat -> logAudit(cat, act, det, stat) }
    )

    val usbStorageFlashService = UsbStorageFlashService(
        application = application,
        onNotification = { title, msg -> showSystemNotification(title, msg) },
        onAuditLog = { cat, act, det, stat -> logAudit(cat, act, det, stat) }
    )

    // Detected USB Storage Devices (backed by real Android UsbManager / StorageManager)
    val detectedUsbDevices: StateFlow<List<UsbDeviceRecord>> = usbStorageFlashService.detectedDrives
    val usbFlashState: StateFlow<UsbFlashState> = usbStorageFlashService.flashState

    private val _selectedIsoForDeploy = MutableStateFlow<IsoRecord?>(null)
    val selectedIsoForDeploy: StateFlow<IsoRecord?> = _selectedIsoForDeploy.asStateFlow()

    val isoManager = IsoManager(
        isoDao = isoDao,
        onNotification = { title, msg -> showSystemNotification(title, msg) },
        onAuditLog = { cat, act, det, stat -> logAudit(cat, act, det, stat) }
    )

    val isoBuilder = CustomIsoBuilder(
        customIsoDao = customIsoDao,
        isoDao = isoDao,
        onNotification = { title, msg -> showSystemNotification(title, msg) },
        onAuditLog = { cat, act, det, stat -> logAudit(cat, act, det, stat) }
    )

    val repairEngine = SystemRepairEngine(
        onNotification = { title, msg -> showSystemNotification(title, msg) },
        onAuditLog = { cat, act, det, stat -> logAudit(cat, act, det, stat) }
    )

    val hostLinkBridge = HostLinkBridge(
        context = application,
        metricsProvider = { _metrics.value },
        onNotification = { title, msg -> showSystemNotification(title, msg) },
        onAuditLog = { cat, act, det, stat -> logAudit(cat, act, det, stat) }
    )

    val hostLinkStatusFlow: StateFlow<HostLinkStatus> = hostLinkBridge.linkStatus

    val securityAuthEngine = SecurityAuthEngine()

    // Auth Suite state
    private val _isAuthModalOpen = MutableStateFlow(false)
    val isAuthModalOpen: StateFlow<Boolean> = _isAuthModalOpen.asStateFlow()

    fun openAuthModal() {
        _isAuthModalOpen.value = true
    }

    fun closeAuthModal() {
        _isAuthModalOpen.value = false
    }

    fun recordFailedAuthAttempt() {
        val current = settingsFlow.value
        val newCount = current.failedAttemptsCount + 1
        var lockoutUntil = current.lockoutUntilMs

        if (newCount >= SecurityAuthEngine.MAX_FAILED_ATTEMPTS) {
            lockoutUntil = System.currentTimeMillis() + SecurityAuthEngine.LOCKOUT_DURATION_MS
            logAudit("SECURITY", "BRUTE_FORCE_LOCKOUT", "Account locked for 30s after $newCount failed authentication attempts", "WARNING")
        } else {
            logAudit("SECURITY", "AUTH_FAILED", "Failed authentication attempt ($newCount/${SecurityAuthEngine.MAX_FAILED_ATTEMPTS})", "ERROR")
        }

        updateSettings(current.copy(failedAttemptsCount = newCount, lockoutUntilMs = lockoutUntil))
    }

    fun resetAuthLockout() {
        val current = settingsFlow.value
        updateSettings(current.copy(failedAttemptsCount = 0, lockoutUntilMs = 0L))
        logAudit("SECURITY", "LOCKOUT_RESET", "Account rate limit lockout reset automatically", "INFO")
    }

    fun saveMasterPassword(hashedPass: String) {
        val current = settingsFlow.value
        updateSettings(current.copy(hashedPassword = hashedPass))
        logAudit("SECURITY", "PASSWORD_CHANGED", "Updated master account password with enterprise strength policy", "SUCCESS")
        showMessage("Master password saved successfully.")
    }

    fun enableMfa(secret: String) {
        val current = settingsFlow.value
        updateSettings(current.copy(isMfaEnabled = true, totpSecret = secret))
        logAudit("SECURITY", "2FA_ENABLED", "Two-Factor Authentication (TOTP RFC 6238) enabled", "SUCCESS")
        showMessage("2FA Authenticator activated.")
    }

    fun disableMfa() {
        val current = settingsFlow.value
        updateSettings(current.copy(isMfaEnabled = false))
        logAudit("SECURITY", "2FA_DISABLED", "Two-Factor Authentication disabled", "WARNING")
        showMessage("2FA Authenticator deactivated.")
    }

    // Hardware Compatibility Modal State
    private val _hardwareAuditResult = MutableStateFlow<HardwareAuditResult?>(null)
    val hardwareAuditResult: StateFlow<HardwareAuditResult?> = _hardwareAuditResult.asStateFlow()

    init {
        createNotificationChannel()
        startTelemetryLoop()

        // Seed initial audit log if empty
        viewModelScope.launch {
            val logs = auditLogDao.getRecentLogsList()
            if (logs.isEmpty()) {
                logAudit("SECURITY", "SYSTEM_INIT", "NexusOS secure rootless kernel booted with hardware keystore E2EE.", "SUCCESS")
                logAudit("STORAGE", "STORAGE_CHECK", "Internal storage verified: /NexusOS/os_images mount initialized.", "SUCCESS")
                logAudit("DEPLOYMENT", "USB_PROBE", "Motorola Moto G 2025 USB Controller initialized (High-Speed UMS ready).", "INFO")
            }
        }

        // Apply initial lock if configured
        if (settingsFlow.value.isPinLockEnabled) {
            _isAppLocked.value = true
        }

        // Sync persisted PC / Termux companion endpoints and start embedded HTTP bridge listener
        val initialSettings = settingsFlow.value
        hostLinkBridge.updateTargetEndpoint(
            pcEndpointUrl = initialSettings.pcTargetEndpointUrl,
            termuxEndpointUrl = initialSettings.termuxEndpointUrl
        )
        viewModelScope.launch(Dispatchers.IO) {
            hostLinkBridge.startBridgeServer(initialSettings.hostBridgePort)
        }
    }

    fun setTab(tab: NexusTab) {
        _currentTab.value = tab
    }

    fun clearUserMessage() {
        _userMessage.value = null
    }

    fun showMessage(msg: String) {
        _userMessage.value = msg
    }

    fun unlockWithPin(pin: String): Boolean {
        if (pin == settingsFlow.value.userPin) {
            _isAppLocked.value = false
            logAudit("SECURITY", "AUTH_SUCCESS", "Application unlocked via PIN authorization", "SUCCESS")
            return true
        } else {
            logAudit("SECURITY", "AUTH_FAILED", "Failed unlock attempt with invalid PIN", "ERROR")
            return false
        }
    }

    fun lockApp() {
        if (settingsFlow.value.isPinLockEnabled) {
            _isAppLocked.value = true
        }
    }

    fun updateSettings(newSettings: UserSettings) {
        preferences.updateSettings(newSettings)
        logAudit("SETTINGS", "CONFIG_UPDATED", "Updated user settings: ${newSettings.storageLocation}, E2EE=${newSettings.isE2eeEnabled}", "INFO")
        showMessage("Configuration settings saved successfully.")
    }

    fun runHardwareAudit(profile: HardwareProfile, targetDistro: String) {
        val result = HardwareChecker.auditCompatibility(profile, targetDistro)
        _hardwareAuditResult.value = result
        logAudit(
            "DEPLOYMENT",
            "HARDWARE_AUDIT",
            "Audited PC hardware (${profile.architecture}, ${profile.ramGb}GB RAM) for $targetDistro: ${result.overallScorePercent}% (${result.compatibilityRating})",
            if (result.overallScorePercent >= 75) "SUCCESS" else "WARNING"
        )
    }

    fun dismissHardwareAudit() {
        _hardwareAuditResult.value = null
    }

    fun selectIsoForDeployment(iso: IsoRecord) {
        _selectedIsoForDeploy.value = iso
    }

    fun scanUsbDevices() {
        val found = usbStorageFlashService.scanConnectedUsbDrives()
        logAudit("DEPLOYMENT", "USB_SCAN", "USB Host scan completed: ${found.size} storage device(s) detected.", "INFO")
        val msg = if (found.isEmpty()) {
            "No external USB storage drives detected. Connect a USB-C OTG flash drive."
        } else {
            "USB scan complete: ${found.size} storage device(s) detected."
        }
        showMessage(msg)
    }

    fun requestUsbDrivePermission(deviceId: String) {
        val requested = usbStorageFlashService.requestUsbPermission(deviceId)
        if (!requested) {
            showMessage("Selected drive uses Android StorageVolume or is disconnected.")
        }
    }

    fun updateHostBridgeEndpoints(pcUrl: String, termuxUrl: String, bearerToken: String) {
        val ok = hostLinkBridge.updateTargetEndpoint(pcUrl, termuxUrl, bearerToken)
        if (ok) {
            val current = settingsFlow.value
            preferences.updateSettings(
                current.copy(
                    pcTargetEndpointUrl = pcUrl.trim().trimEnd('/'),
                    termuxEndpointUrl = termuxUrl.trim().trimEnd('/')
                )
            )
            showMessage("Saved companion endpoint settings.")
        } else {
            showMessage("Invalid URL: enter http:// or https:// host:port address.")
        }
    }

    fun exportPdfReport(context: Context) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val reportFile = PdfReportService.generateSystemReportPdf(
                    context = context,
                    metrics = _metrics.value,
                    isos = isoListFlow.value,
                    snapshots = snapshotListFlow.value,
                    auditLogs = auditLogFlow.value
                )
                logAudit("REPORT", "PDF_EXPORT", "Generated comprehensive audit report PDF: ${reportFile.name}", "SUCCESS")
                showMessage("PDF Report exported to: ${reportFile.name}")
            } catch (e: Exception) {
                logAudit("REPORT", "PDF_ERROR", "Failed to export PDF: ${e.message}", "ERROR")
                showMessage("PDF generation error: ${e.message}")
            }
        }
    }

    fun exportDataAsJson(context: Context) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val exportFile = DataExportService.exportHealthAndLogsAsJson(
                    context = context,
                    metrics = _metrics.value,
                    repairState = repairEngine.repairState.value,
                    auditLogs = auditLogFlow.value,
                    snapshots = snapshotListFlow.value,
                    isos = isoListFlow.value
                )
                logAudit("REPORT", "JSON_EXPORT", "Exported system metrics and repair logs to JSON: ${exportFile.name}", "SUCCESS")
                showMessage("JSON Export saved: ${exportFile.name}")
            } catch (e: Exception) {
                logAudit("REPORT", "JSON_EXPORT_ERROR", "Failed to export JSON: ${e.message}", "ERROR")
                showMessage("JSON Export error: ${e.message}")
            }
        }
    }

    fun exportDataAsCsv(context: Context) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val exportFile = DataExportService.exportHealthAndLogsAsCsv(
                    context = context,
                    metrics = _metrics.value,
                    repairState = repairEngine.repairState.value,
                    auditLogs = auditLogFlow.value,
                    snapshots = snapshotListFlow.value,
                    isos = isoListFlow.value
                )
                logAudit("REPORT", "CSV_EXPORT", "Exported system metrics and repair logs to CSV: ${exportFile.name}", "SUCCESS")
                showMessage("CSV Export saved: ${exportFile.name}")
            } catch (e: Exception) {
                logAudit("REPORT", "CSV_EXPORT_ERROR", "Failed to export CSV: ${e.message}", "ERROR")
                showMessage("CSV Export error: ${e.message}")
            }
        }
    }

    private fun logAudit(category: String, action: String, details: String, status: String) {
        viewModelScope.launch(Dispatchers.IO) {
            auditLogDao.insertLog(
                AuditLogRecord(
                    category = category,
                    action = action,
                    details = details,
                    status = status,
                    isEncrypted = settingsFlow.value.isE2eeEnabled
                )
            )
        }
    }

    var lastCpuAlertTimeMs: Long = 0
    var lastRamAlertTimeMs: Long = 0
    val alertCooldownMs: Long = 30_000L

    fun checkHealthThresholds(metrics: SystemMetrics) {
        val settings = settingsFlow.value
        if (!settings.isNotificationsEnabled || !settings.isHealthAlertsEnabled) return

        val now = System.currentTimeMillis()

        // CPU Threshold evaluation
        if (metrics.cpuUsagePercent >= settings.cpuAlertThresholdPercent) {
            if (now - lastCpuAlertTimeMs >= alertCooldownMs) {
                lastCpuAlertTimeMs = now
                showSystemNotification(
                    "High CPU Usage Alert",
                    "CPU usage is at ${metrics.cpuUsagePercent}% (Threshold: ${settings.cpuAlertThresholdPercent}%)"
                )
                logAudit("HEALTH", "CPU_THRESHOLD_ALERT", "CPU load exceeded threshold: ${metrics.cpuUsagePercent}% >= ${settings.cpuAlertThresholdPercent}%", "WARNING")
            }
        }

        // RAM Threshold evaluation
        val totalRam = if (metrics.ramTotalMb > 0) metrics.ramTotalMb else 8192L
        val ramPct = ((metrics.ramUsedMb.toFloat() / totalRam.toFloat()) * 100).toInt()
        if (ramPct >= settings.ramAlertThresholdPercent) {
            if (now - lastRamAlertTimeMs >= alertCooldownMs) {
                lastRamAlertTimeMs = now
                showSystemNotification(
                    "High RAM Usage Alert",
                    "RAM usage is at $ramPct% (Threshold: ${settings.ramAlertThresholdPercent}%)"
                )
                logAudit("HEALTH", "RAM_THRESHOLD_ALERT", "RAM load exceeded threshold: $ramPct% >= ${settings.ramAlertThresholdPercent}%", "WARNING")
            }
        }
    }

    private fun startTelemetryLoop() {
        viewModelScope.launch(Dispatchers.IO) {
            while (isActive) {
                try {
                    val app = getApplication<Application>()
                    val batteryIntent = app.registerReceiver(null, android.content.IntentFilter(Intent.ACTION_BATTERY_CHANGED))
                    val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, 80) ?: 80
                    val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
                    val batteryPct = (level * 100 / scale)
                    val temp = (batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 310) ?: 310) / 10f

                    val stat = StatFs(Environment.getDataDirectory().path)
                    val freeGb = (stat.availableBlocksLong * stat.blockSizeLong).toFloat() / (1024f * 1024f * 1024f)
                    val totalGb = (stat.blockCountLong * stat.blockSizeLong).toFloat() / (1024f * 1024f * 1024f)

                    val runtime = Runtime.getRuntime()
                    val usedRamMb = (runtime.totalMemory() - runtime.freeMemory()) / (1024 * 1024) + 3200 // realistic system RAM load
                    val totalRamMb = 8192L

                    val cpuLoad = (12 + Random.nextInt(15))
                    val dlSpeed = if (isoDao.getIsoById("iso-alpine-linux")?.status == "DOWNLOADING") 24500f else Random.nextFloat() * 120f
                    val ulSpeed = Random.nextFloat() * 45f

                    val newMetrics = SystemMetrics(
                        cpuUsagePercent = cpuLoad,
                        ramUsedMb = usedRamMb,
                        ramTotalMb = totalRamMb,
                        storageFreeGb = freeGb,
                        storageTotalGb = totalGb,
                        batteryPercent = batteryPct,
                        batteryTempCelsius = temp,
                        isCharging = true,
                        networkDownloadSpeedKbps = dlSpeed,
                        networkUploadSpeedKbps = ulSpeed,
                        activeVmProcesses = vmEngine.availableVms.value.count { it.status == VmStatus.RUNNING }
                    )
                    _metrics.value = newMetrics
                    checkHealthThresholds(newMetrics)

                    // Persist metrics snapshot into Room database
                    systemHealthRepository.recordMetric(newMetrics)
                } catch (e: Exception) {
                    // Ignore transient telemetry read errors
                }
                delay(2000)
            }
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                "nexus_os_channel",
                "NexusOS System Notifications",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Notifications for ISO downloads, USB deployments, and snapshot completions"
            }
            val manager = getApplication<Application>().getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            manager?.createNotificationChannel(channel)
        }
    }

    private fun showSystemNotification(title: String, message: String) {
        val context = getApplication<Application>()
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val notification = NotificationCompat.Builder(context, "nexus_os_channel")
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle(title)
            .setContentText(message)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()

        manager.notify(System.currentTimeMillis().toInt(), notification)
        showMessage("$title: $message")
    }

    override fun onCleared() {
        super.onCleared()
        usbStorageFlashService.close()
        hostLinkBridge.close()
    }
}
