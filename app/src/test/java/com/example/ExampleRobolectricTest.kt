package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.model.DistroCatalog
import com.example.service.HardwareChecker
import com.example.service.HardwareProfile
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("NexusOS", appName)
  }

  @Test
  fun `verify distro catalog count and attributes`() {
    val distros = DistroCatalog.DISTROS
    assertTrue(distros.isNotEmpty())
    distros.forEach { distro ->
      assertNotNull(distro.name)
      assertNotNull(distro.sha256Checksum)
      assertTrue(distro.sha256Checksum.length >= 32)
      assertTrue(distro.architectures.isNotEmpty())
    }
  }

  @Test
  fun `verify hardware audit compatibility for standard workstation`() {
    val profile = HardwareProfile(
      architecture = "x86_64",
      ramGb = 16,
      bootMode = "UEFI (Standard)",
      wifiChipset = "Intel Wi-Fi 6E AX210"
    )
    val result = HardwareChecker.auditCompatibility(profile, "Ubuntu 24.04 LTS")
    assertTrue(result.overallScorePercent >= 90)
    assertEquals("EXCELLENT", result.compatibilityRating)
    assertTrue(result.checks.any { it.component == "System RAM" && it.status == "PASS" })
  }

  @Test
  fun `verify system repair catalog covers Windows Apple Linux IGEL and Unknown systems`() {
    val tools = com.example.model.SystemRepairCatalog.TOOLS
    assertTrue("Repair tools must not be empty", tools.isNotEmpty())

    // Verify all 5 OS target types are supported with at least one dedicated tool
    com.example.model.TargetOsType.values().forEach { osType ->
      val osTools = tools.filter { it.targetOs == osType }
      assertTrue("Must have tools for ${osType.name}", osTools.isNotEmpty())
    }

    // Verify tools contain executable diagnostic commands and step instructions
    tools.forEach { tool ->
      assertNotNull(tool.title)
      assertNotNull(tool.summary)
      assertTrue("Tool ${tool.id} must have commands", tool.commands.isNotEmpty())
      assertTrue("Tool ${tool.id} must have steps", tool.steps.isNotEmpty())
    }
  }

  @Test
  fun `verify diagnostic symptoms map to valid tools`() {
    val symptoms = com.example.model.SystemRepairCatalog.SYMPTOMS
    val tools = com.example.model.SystemRepairCatalog.TOOLS
    assertTrue(symptoms.isNotEmpty())
    symptoms.forEach { symptom ->
      val targetTool = tools.find { it.id == symptom.recommendedToolId }
      assertNotNull("Symptom ${symptom.id} must map to valid tool", targetTool)
    }
  }

  @Test
  fun `verify OS repair handlers for boot sector partition check and file restoration`() = kotlinx.coroutines.runBlocking {
    val diskContext = com.example.service.repair.DiskContext()

    com.example.model.TargetOsType.values().forEach { osType ->
      val handler = com.example.service.repair.RepairHandlerRegistry.getHandler(osType)
      assertEquals(osType, handler.targetOs)

      // 1. Boot-sector verification
      val bootSector = handler.verifyBootSector(diskContext)
      assertTrue("Boot sector signature must be valid for ${osType.name}", bootSector.isSignatureValid)
      assertNotNull(bootSector.magicSignatureHex)
      assertNotNull(bootSector.bootloaderPath)
      assertTrue(bootSector.hexDumpSnippet.isNotEmpty())

      // 2. Partition checking
      val partitions = handler.checkPartitions(diskContext)
      assertTrue("Must have partitions for ${osType.name}", partitions.partitionCount > 0)
      assertNotNull(partitions.partitionTableType)
      assertTrue(partitions.inspectedVolumes.isNotEmpty())

      // 3. Essential file restoration
      val files = handler.restoreEssentialFiles(diskContext)
      assertTrue("Must restore files for ${osType.name}", files.restoredFiles.isNotEmpty())
      assertTrue("Restored bytes must be > 0", files.totalBytesRestored > 0)
      assertTrue("Integrity must be verified", files.integrityVerified)

      // 4. Full pipeline execution
      val pipeline = handler.executeFullPipeline(diskContext) { _, _, _ -> }
      assertTrue("Pipeline must succeed for ${osType.name}", pipeline.success)
      assertNotNull(pipeline.overallSummary)
    }
  }

  @Test
  fun `verify system config parameters and template presets`() {
    val templates = com.example.model.IsoConfigPresets.TEMPLATES
    assertTrue("Must have config templates", templates.isNotEmpty())
    templates.forEach { template ->
      assertNotNull(template.title)
      assertNotNull(template.description)
      assertTrue(template.params.selectedPackages.isNotEmpty())
      assertTrue(template.params.selectedDrivers.isNotEmpty())
      assertTrue(template.params.hostname.isNotEmpty())
    }

    val packageCats = com.example.model.IsoConfigPresets.PACKAGE_CATEGORIES
    assertTrue("Must have package categories", packageCats.isNotEmpty())

    val drivers = com.example.model.IsoConfigPresets.HARDWARE_DRIVERS
    assertTrue("Must have hardware drivers", drivers.isNotEmpty())
  }

  @Test
  fun `exportHealthAndLogsAsJson creates valid JSON file containing metrics and repair logs`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val metrics = com.example.model.SystemMetrics(
      cpuUsagePercent = 38,
      ramUsedMb = 3500L,
      ramTotalMb = 8192L,
      storageFreeGb = 42.5f,
      storageTotalGb = 128.0f,
      batteryPercent = 90,
      batteryTempCelsius = 32.5f
    )
    val repairState = com.example.model.RepairExecutionState(
      activeToolId = "tool-win-bcd",
      targetOs = com.example.model.TargetOsType.WINDOWS,
      currentStep = "BCD Rebuilt",
      progressPercent = 100,
      isCompleted = true,
      success = true,
      logOutput = listOf("Rebuilding BCD...", "Done!")
    )
    val auditLogs = listOf(
      com.example.model.AuditLogRecord(category = "REPAIR", action = "START", details = "BCD repair started", status = "INFO")
    )

    val jsonFile = com.example.service.DataExportService.exportHealthAndLogsAsJson(
      context = context,
      metrics = metrics,
      repairState = repairState,
      auditLogs = auditLogs
    )

    assertTrue("JSON export file must exist", jsonFile.exists())
    assertTrue("JSON export file must not be empty", jsonFile.length() > 0)

    val jsonText = jsonFile.readText()
    val jsonObj = org.json.JSONObject(jsonText)
    assertEquals("Motorola Moto G (2025)", jsonObj.getString("deviceModel"))
    assertTrue("JSON must contain currentSystemMetrics", jsonObj.has("currentSystemMetrics"))
    val metricsObj = jsonObj.getJSONObject("currentSystemMetrics")
    assertEquals(38, metricsObj.getInt("cpuUsagePercent"))

    assertTrue("JSON must contain systemRepairState", jsonObj.has("systemRepairState"))
    val repairObj = jsonObj.getJSONObject("systemRepairState")
    assertEquals("tool-win-bcd", repairObj.getString("activeToolId"))

    assertTrue("JSON must contain auditLogs", jsonObj.has("auditLogs"))
    val auditArray = jsonObj.getJSONArray("auditLogs")
    assertEquals(1, auditArray.length())
  }

  @Test
  fun `exportHealthAndLogsAsCsv creates valid CSV file containing structured tables`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val metrics = com.example.model.SystemMetrics(
      cpuUsagePercent = 52,
      ramUsedMb = 4100L,
      ramTotalMb = 8192L,
      storageFreeGb = 20.0f,
      storageTotalGb = 128.0f
    )
    val repairState = com.example.model.RepairExecutionState(
      targetOs = com.example.model.TargetOsType.LINUX,
      currentStep = "GRUB Reinstalled",
      progressPercent = 100,
      isCompleted = true,
      success = true
    )
    val auditLogs = listOf(
      com.example.model.AuditLogRecord(category = "SECURITY", action = "LOGIN", details = "User authenticated", status = "SUCCESS")
    )

    val csvFile = com.example.service.DataExportService.exportHealthAndLogsAsCsv(
      context = context,
      metrics = metrics,
      repairState = repairState,
      auditLogs = auditLogs
    )

    assertTrue("CSV export file must exist", csvFile.exists())
    assertTrue("CSV export file must not be empty", csvFile.length() > 0)

    val csvText = csvFile.readText()
    assertTrue("CSV must contain header title", csvText.contains("NEXUS-OS DATA EXPORT REPORT"))
    assertTrue("CSV must contain system metrics section", csvText.contains("CURRENT SYSTEM HEALTH METRICS"))
    assertTrue("CSV must contain CPU Usage", csvText.contains("CPU Usage,52,%"))
    assertTrue("CSV must contain repair state section", csvText.contains("REPAIR TASK STATE & CONSOLE LOGS"))
    assertTrue("CSV must contain audit log section", csvText.contains("SYSTEM & SECURITY AUDIT LOGS"))
    assertTrue("CSV must contain audit record details", csvText.contains("User authenticated"))
  }

  @Test
  fun `verify system health notification alert triggering and cooldown logic`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val preferences = com.example.data.AppPreferences(context)

    // Initial default settings check
    val initialSettings = preferences.settingsFlow.value
    assertTrue("Health alerts must be enabled by default", initialSettings.isHealthAlertsEnabled)
    assertEquals(80, initialSettings.cpuAlertThresholdPercent)
    assertEquals(85, initialSettings.ramAlertThresholdPercent)

    // Update settings via AppPreferences
    val updatedSettings = initialSettings.copy(
      cpuAlertThresholdPercent = 75,
      ramAlertThresholdPercent = 80,
      isHealthAlertsEnabled = true
    )
    preferences.updateSettings(updatedSettings)
    assertEquals(75, preferences.settingsFlow.value.cpuAlertThresholdPercent)
    assertEquals(80, preferences.settingsFlow.value.ramAlertThresholdPercent)

    // Test ViewModel health threshold check logic
    val app = context as android.app.Application
    val viewModel = com.example.ui.NexusViewModel(app)
    viewModel.preferences.updateSettings(updatedSettings)

    // Reset cooldown timestamps for predictable testing
    viewModel.lastCpuAlertTimeMs = 0L
    viewModel.lastRamAlertTimeMs = 0L

    // Metrics below threshold -> no alert
    val normalMetrics = com.example.model.SystemMetrics(
      cpuUsagePercent = 50,
      ramUsedMb = 4000L,
      ramTotalMb = 8192L
    )
    viewModel.checkHealthThresholds(normalMetrics)

    // Metrics breaching CPU threshold (85% >= 75%)
    val highCpuMetrics = com.example.model.SystemMetrics(
      cpuUsagePercent = 85,
      ramUsedMb = 4000L,
      ramTotalMb = 8192L
    )
    viewModel.checkHealthThresholds(highCpuMetrics)
    assertTrue("CPU alert cooldown timestamp must update", viewModel.lastCpuAlertTimeMs > 0L)
    val firstCpuAlertTime = viewModel.lastCpuAlertTimeMs

    // Second immediate call -> cooldown prevents updating timestamp
    viewModel.checkHealthThresholds(highCpuMetrics)
    assertEquals("Cooldown must prevent immediate re-trigger", firstCpuAlertTime, viewModel.lastCpuAlertTimeMs)

    // Disabled alerts test -> when isHealthAlertsEnabled is false, no check triggers
    viewModel.preferences.updateSettings(updatedSettings.copy(isHealthAlertsEnabled = false))
    viewModel.lastRamAlertTimeMs = 0L
    val highRamMetrics = com.example.model.SystemMetrics(
      cpuUsagePercent = 50,
      ramUsedMb = 7000L,
      ramTotalMb = 8192L
    )
    viewModel.checkHealthThresholds(highRamMetrics)
    assertEquals("Disabled health alerts must not trigger RAM alert timestamp", 0L, viewModel.lastRamAlertTimeMs)
  }

  @Test
  fun `verify usb type c to type c live test execution and protocol mode switching`() {
    var notifTitle: String? = null
    var notifMsg: String? = null
    var auditAction: String? = null

    val server = com.example.service.UsbBootServer(
      onNotification = { title, msg ->
        notifTitle = title
        notifMsg = msg
      },
      onAuditLog = { _, action, _, _ ->
        auditAction = action
      }
    )

    val testIso = com.example.model.IsoRecord(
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

    // Trigger Type-C Live Test
    server.startTypeCLiveTest(testIso)
    val state = server.deploymentState.value

    assertEquals(com.example.model.UsbMode.TYPE_C_SUPER_SPEED, state.usbMode)
    assertEquals(com.example.model.DeploymentMode.USB_MASS_STORAGE, state.deploymentMode)
    assertEquals("Ubuntu 24.04.1 LTS", state.currentIsoName)
    assertTrue("Target host must reflect USB-C link", state.clientHostName?.contains("USB-C") == true)
    assertTrue("Log messages must contain CC Pin & PD negotiation logs", state.logMessages.any { it.contains("CC Pin") })
    assertEquals("TYPE_C_LIVE_TEST", auditAction)

    // Clean up
    server.stopDeployment()
    assertEquals(com.example.model.DeploymentMode.IDLE, server.deploymentState.value.deploymentMode)
  }

  @Test
  fun `verify live usb test mode profiles contain valid labels and descriptions`() {
    val modes = com.example.ui.components.LiveUsbTestMode.values()
    assertEquals(2, modes.size)
    modes.forEach { mode ->
      assertTrue("Mode ${mode.name} label must not be blank", mode.label.isNotBlank())
      assertTrue("Mode ${mode.name} description must not be blank", mode.description.isNotBlank())
    }
  }

  @Test
  fun `verify host link bridge auto-plug detection and PC communication negotiation`() {
    var notifTitle: String? = null
    var notifMsg: String? = null
    var auditAction: String? = null

    val bridge = com.example.service.HostLinkBridge(
      onNotification = { title, msg ->
        notifTitle = title
        notifMsg = msg
      },
      onAuditLog = { _, action, _, _ ->
        auditAction = action
      }
    )

    // Initial state: connected by default
    val initialState = bridge.linkStatus.value
    assertTrue("Initial state must be connected or active", initialState.isConnectedToHost)
    assertTrue("Virtual IP must be assigned", initialState.virtualIpAddress.isNotBlank())

    // Simulate USB unplug event
    bridge.handleUsbUnpluggedEvent()
    val unpluggedState = bridge.linkStatus.value
    assertTrue("State must reflect unplugged", !unpluggedState.isConnectedToHost)
    assertEquals("USB_CABLE_UNPLUGGED", auditAction)

    // Simulate USB plug-in event with auto-connect enabled
    bridge.handleUsbPluggedInEvent()
    val reconnectedState = bridge.linkStatus.value
    assertTrue("Auto-connect must reconnect to PC host", reconnectedState.isConnectedToHost)
    assertEquals("CONNECT_SUCCESS", auditAction)

    // Test ping probe execution
    bridge.sendPingToHost()
    val pingState = bridge.linkStatus.value
    assertTrue("Packets sent counter must increase", pingState.packetsSent > reconnectedState.packetsSent)
    assertEquals("PING_HOST", auditAction)

    // Test telemetry sync
    bridge.syncTelemetryToPc("CPU: 12%, RAM: 3200MB")
    assertEquals("SYNC_TELEMETRY", auditAction)
    assertNotNull("Notification must be sent on telemetry sync", notifTitle)
  }

  @Test
  fun `verify password policy TOTP 2FA E2EE encryption and rate limiting lockout`() {
    val securityEngine = com.example.service.SecurityAuthEngine()

    // 1. Password Policy & Entropy Evaluation
    val weakResult = securityEngine.evaluatePassword("123456")
    assertTrue("Weak password must fail policy", !weakResult.isValidPolicy)
    assertTrue("Weak password score must be low", weakResult.score < 30)
    assertTrue("Weak password must report missing requirements", weakResult.feedbackMessages.isNotEmpty())

    val strongResult = securityEngine.evaluatePassword("NexusOS#2025!SecuredKey")
    assertTrue("Strong password must pass policy", strongResult.isValidPolicy)
    assertTrue("Strong password entropy must be >= 60 bits", strongResult.entropyBits >= 60.0)
    assertTrue("Strong password score must be high", strongResult.score >= 80)
    assertEquals(com.example.service.PasswordRating.ENTERPRISE, strongResult.rating)

    // 2. TOTP 2FA (RFC 6238)
    val secret = securityEngine.generateTotpSecret()
    assertTrue("TOTP secret must not be blank", secret.isNotBlank())

    val now = System.currentTimeMillis()
    val validOtp = securityEngine.generateTotpCode(secret, now)
    assertEquals(6, validOtp.length)
    assertTrue(validOtp.all { it.isDigit() })

    val isValid = securityEngine.verifyTotpCode(secret, validOtp, now)
    assertTrue("Generated OTP must verify correctly", isValid)

    val isInvalid = securityEngine.verifyTotpCode(secret, "000000", now)
    assertTrue("Invalid OTP must be rejected", !isInvalid)

    val uri = securityEngine.buildOtpauthUri("user@nexusos.local", secret)
    assertTrue("OTP URI must start with otpauth://totp", uri.startsWith("otpauth://totp/NexusOS:user@nexusos.local"))

    // 3. Hardware / Software E2EE Encryption (AES-256-GCM)
    val plainText = "CONFIDENTIAL_DEPLOYMENT_SECRET_KEY_9988"
    val encrypted = securityEngine.encryptPayload(plainText)
    assertNotNull(encrypted.ciphertextBase64)
    assertNotNull(encrypted.ivBase64)
    assertEquals("AES-256-GCM", encrypted.cipherAlgorithm)

    val decrypted = securityEngine.decryptPayload(encrypted)
    assertEquals(plainText, decrypted)

    // 4. Rate Limiting & Lockout Calculation
    val futureLockout = System.currentTimeMillis() + 30_000L
    val remainingSecs = securityEngine.checkLockoutState(futureLockout)
    assertTrue("Remaining seconds must be ~30s", remainingSecs in 28..31)

    val expiredLockout = System.currentTimeMillis() - 1000L
    val expiredSecs = securityEngine.checkLockoutState(expiredLockout)
    assertEquals(0L, expiredSecs)
  }

  @Test
  fun `verify usb bootable pc installer deployer modes and deployment initiation`() {
    val modes = com.example.ui.components.UsbTargetWriteMode.values()
    assertEquals(3, modes.size)

    val virtualCdrom = com.example.ui.components.UsbTargetWriteMode.VIRTUAL_CDROM
    assertEquals(com.example.model.DeploymentMode.USB_MASS_STORAGE, virtualCdrom.deploymentMode)
    assertTrue(virtualCdrom.title.contains("Virtual Boot Drive"))

    val rawStream = com.example.ui.components.UsbTargetWriteMode.RAW_BLOCK_STREAM
    assertEquals(com.example.model.DeploymentMode.OTG_DIRECT_FLASH, rawStream.deploymentMode)

    val pxeBoot = com.example.ui.components.UsbTargetWriteMode.PXE_NETWORK_BOOT
    assertEquals(com.example.model.DeploymentMode.HTTP_PXE_STREAM, pxeBoot.deploymentMode)

    // Verify custom ISO selection model
    val customIso = com.example.ui.components.SelectedIsoImage(
      id = "custom-test-iso",
      displayName = "ArchLinux-2026.01-x86_64.iso",
      sizeBytes = 1100L * 1024 * 1024,
      localFilePath = "/NexusOS/os_images/custom.iso",
      sha256Checksum = "a1b2c3d4e5f60718293a4b5c6d7e8f90123456789abcdef0123456789abcdef0",
      isCustomPicked = true,
      architecture = "x86_64",
      partitionScheme = "GPT / UEFI Hybrid (El Torito)"
    )
    assertTrue(customIso.isCustomPicked)
    assertEquals(1100L * 1024 * 1024, customIso.sizeBytes)
    assertEquals("x86_64", customIso.architecture)
  }

  @Test
  fun `verify system health metrics room database schema and dao operations`() = kotlinx.coroutines.runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val database = androidx.room.Room.inMemoryDatabaseBuilder(context, com.example.data.AppDatabase::class.java)
      .allowMainThreadQueries()
      .build()
    val dao = database.systemHealthMetricDao()
    val repository = com.example.data.SystemHealthRepository(dao)

    // Verify initial count is zero
    assertEquals(0, dao.getCount())

    // Insert sample metrics
    val sample = com.example.model.SystemHealthMetricEntity(
      timestamp = System.currentTimeMillis(),
      cpuUsagePercent = 28,
      ramUsedMb = 4120L,
      ramTotalMb = 8192L,
      ramLoadPercent = 50,
      storageFreeGb = 64.2f,
      storageTotalGb = 128f,
      diskActivityKbps = 1420.5f,
      diskReadSpeedKbps = 1000f,
      diskWriteSpeedKbps = 420.5f,
      batteryPercent = 95,
      batteryTempCelsius = 32.1f,
      activeVmProcesses = 1
    )
    val insertedId = dao.insertMetric(sample)
    assertTrue("Inserted ID must be > 0", insertedId > 0)

    val countAfter = dao.getCount()
    assertEquals(1, countAfter)

    // Verify retrieval
    val recent = dao.getRecentMetricsList(10)
    assertEquals(1, recent.size)
    assertEquals(28, recent[0].cpuUsagePercent)
    assertEquals(4120L, recent[0].ramUsedMb)
    assertEquals(50, recent[0].ramLoadPercent)
    assertEquals(1420.5f, recent[0].diskActivityKbps, 0.01f)

    // Test Repository recordMetric
    val metricsObj = com.example.model.SystemMetrics(
      cpuUsagePercent = 45,
      ramUsedMb = 5200L,
      ramTotalMb = 8192L,
      networkDownloadSpeedKbps = 800f,
      networkUploadSpeedKbps = 200f
    )
    val repoInsertedId = repository.recordMetric(metricsObj)
    assertTrue("Repository insert ID must be > 0", repoInsertedId > 0)
    assertEquals(2, dao.getCount())

    val repoRecent = repository.getRecentMetricsList(10)
    assertEquals(2, repoRecent.size)
    assertEquals(45, repoRecent[0].cpuUsagePercent)
    assertEquals(1000f, repoRecent[0].diskActivityKbps, 0.01f)

    database.close()
  }

  @Test
  fun `verify iso naming convention formatter and storage path resolver`() {
    val context = ApplicationProvider.getApplicationContext<Context>()

    val formatted = com.example.service.IsoManager.formatIsoFileName(
      pattern = "{distro}-{version}-{arch}-{hash8}.iso",
      distroId = "Ubuntu 24.04",
      version = "24.04.1 LTS",
      arch = "x86_64",
      sha256 = "abcdef1234567890"
    )
    assertEquals("ubuntu-24.04-24.04.1-lts-x86_64-abcdef12.iso", formatted)

    val imgFormatted = com.example.service.IsoManager.formatIsoFileName(
      pattern = "Nexus-{distro}-{arch}",
      distroId = "debian",
      version = "12",
      arch = "aarch64",
      defaultExtension = ".img"
    )
    assertEquals("Nexus-debian-aarch64.img", imgFormatted)

    val sanitized = com.example.service.IsoManager.sanitizeSubDirectory("Internal Storage: /NexusOS/../custom_isos/")
    assertEquals("NexusOS/custom_isos", sanitized)

    val settings = com.example.data.UserSettings(
      storageLocationType = "INTERNAL",
      customSubDirectory = "NexusOS/test_vault",
      organizeByArchSubfolders = true
    )
    val resolvedDir = com.example.service.IsoManager.resolveStorageDirectory(context, settings, "x86_64")
    assertTrue(resolvedDir.exists())
    assertTrue(resolvedDir.absolutePath.endsWith("NexusOS/test_vault/x86_64"))
    resolvedDir.deleteRecursively()
  }

  @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
  @Test
  fun `verify iso checksum computation batch audit rename and file reorganization`() = kotlinx.coroutines.runBlocking {
    kotlinx.coroutines.Dispatchers.setMain(kotlinx.coroutines.Dispatchers.Unconfined)
    try {
      val context = ApplicationProvider.getApplicationContext<Context>()
      val database = androidx.room.Room.inMemoryDatabaseBuilder(context, com.example.data.AppDatabase::class.java)
        .allowMainThreadQueries()
        .build()
      val isoDao = database.isoDao()
      val isoManager = com.example.service.IsoManager(
        isoDao = isoDao,
        onNotification = { _, _ -> },
        onAuditLog = { _, _, _, _ -> }
      )

      val tempDir = java.io.File(context.filesDir, "iso_test_vault").apply { mkdirs() }
      val sampleFile = java.io.File(tempDir, "sample-test.iso")
      sampleFile.writeBytes("NexusOS Bootable Image Payload 2026".toByteArray())

      val actualSha256 = isoManager.computeFileHash(sampleFile, "SHA-256")
      assertEquals(64, actualSha256.length)
      val actualSha512 = isoManager.computeFileHash(sampleFile, "SHA-512")
      assertEquals(128, actualSha512.length)

      val validIso = com.example.model.IsoRecord(
        id = "iso-valid",
        name = "Valid OS",
        distroId = "valid-os",
        version = "1.0",
        architecture = "x86_64",
        sizeBytes = sampleFile.length(),
        localFilePath = sampleFile.absolutePath,
        sha256Expected = actualSha256,
        sha256Computed = null,
        isVerified = false,
        downloadProgress = 100,
        status = "COMPLETED"
      )
      val corruptedFile = java.io.File(tempDir, "corrupted-test.iso").apply {
        writeBytes("Corrupted Payload".toByteArray())
      }
      val mismatchIso = com.example.model.IsoRecord(
        id = "iso-mismatch",
        name = "Corrupted OS",
        distroId = "corrupt-os",
        version = "1.0",
        architecture = "aarch64",
        sizeBytes = corruptedFile.length(),
        localFilePath = corruptedFile.absolutePath,
        sha256Expected = "0000000000000000000000000000000000000000000000000000000000000000",
        sha256Computed = null,
        isVerified = false,
        downloadProgress = 100,
        status = "COMPLETED"
      )

      isoDao.insertOrUpdate(validIso)
      isoDao.insertOrUpdate(mismatchIso)

      // Verify single checksum
      val singleLatch = kotlinx.coroutines.CompletableDeferred<Pair<Boolean, String>>()
      isoManager.verifyChecksum(validIso, "SHA-256") { matches, hash ->
        singleLatch.complete(matches to hash)
      }
      val (singleMatched, singleHash) = kotlinx.coroutines.withTimeout(10_000L) { singleLatch.await() }
      assertTrue("Valid ISO must match real SHA-256 hash", singleMatched)
      assertEquals(actualSha256, singleHash)

      // Verify batch audit
      val batchLatch = kotlinx.coroutines.CompletableDeferred<com.example.service.IsoBatchVerificationReport>()
      isoManager.verifyAllChecksums("SHA-256") { report ->
        batchLatch.complete(report)
      }
      val report = kotlinx.coroutines.withTimeout(10_000L) { batchLatch.await() }
      assertEquals(2, report.totalChecked)
      assertEquals(1, report.verifiedCount)
      assertEquals(1, report.mismatchCount)

      // Verify file rename
      val renameLatch = kotlinx.coroutines.CompletableDeferred<Boolean>()
      isoManager.renameIsoFile(validIso, "renamed-os-image") { ok, _ ->
        renameLatch.complete(ok)
      }
      assertTrue("Rename must succeed", kotlinx.coroutines.withTimeout(10_000L) { renameLatch.await() })
      val updatedValidIso = isoDao.getIsoById("iso-valid")!!
      assertTrue(updatedValidIso.localFilePath!!.endsWith("renamed-os-image.iso"))
      assertTrue(java.io.File(updatedValidIso.localFilePath!!).exists())

      // Verify file reorganization according to naming pattern & arch subfolders
      val reorgSettings = com.example.data.UserSettings(
        storageLocationType = "INTERNAL",
        customSubDirectory = "NexusOS/reorg_vault",
        organizeByArchSubfolders = true,
        namingConvention = "Nexus-{distro}-{version}.iso"
      )
      val reorgLatch = kotlinx.coroutines.CompletableDeferred<Int>()
      isoManager.reorganizeAllIsoFiles(context, reorgSettings) { moved ->
        reorgLatch.complete(moved)
      }
      val movedCount = kotlinx.coroutines.withTimeout(10_000L) { reorgLatch.await() }
      assertEquals(2, movedCount)

      val movedValid = isoDao.getIsoById("iso-valid")!!
      assertTrue(movedValid.localFilePath!!.contains("NexusOS/reorg_vault/x86_64/Nexus-valid-os-1.0.iso"))
      assertTrue(java.io.File(movedValid.localFilePath!!).exists())

      tempDir.deleteRecursively()
      java.io.File(context.filesDir, "NexusOS").deleteRecursively()
      database.close()
    } finally {
      kotlinx.coroutines.Dispatchers.resetMain()
    }
  }

  @Test
  fun `verify app preferences persistence for iso storage path naming and checksum settings`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val prefs = com.example.data.AppPreferences(context)
    val updated = prefs.settingsFlow.value.copy(
      storageLocationType = "DOCUMENTS",
      customSubDirectory = "NexusOS/custom_vault",
      organizeByArchSubfolders = true,
      namingConvention = "{distro}-{arch}-{hash8}.iso",
      autoVerifyChecksums = false,
      hashAlgorithm = "SHA-512"
    )
    prefs.updateSettings(updated)

    val reloaded = com.example.data.AppPreferences(context).settingsFlow.value
    assertEquals("DOCUMENTS", reloaded.storageLocationType)
    assertEquals("NexusOS/custom_vault", reloaded.customSubDirectory)
    assertEquals(true, reloaded.organizeByArchSubfolders)
    assertEquals("{distro}-{arch}-{hash8}.iso", reloaded.namingConvention)
    assertEquals(false, reloaded.autoVerifyChecksums)
    assertEquals("SHA-512", reloaded.hashAlgorithm)
  }

  @Test
  fun `verify usb scsi bot protocol packet encoding and capacity parsing`() {
    val writeCdb = com.example.service.UsbScsiBotProtocol.buildWrite10Cdb(lba = 2048, sectorCount = 64)
    assertEquals(10, writeCdb.size)
    assertEquals(0x2A.toByte(), writeCdb[0])

    val cbw = com.example.service.UsbScsiBotProtocol.buildCbw(
      tag = 7,
      transferLength = 32768,
      directionFlag = com.example.service.UsbScsiBotProtocol.DIR_OUT,
      cdb = writeCdb
    )
    assertEquals(31, cbw.size)
    // "USBC" little-endian bytes: 0x55, 0x53, 0x42, 0x43
    assertEquals(0x55.toByte(), cbw[0])
    assertEquals(0x53.toByte(), cbw[1])
    assertEquals(0x42.toByte(), cbw[2])
    assertEquals(0x43.toByte(), cbw[3])

    // Valid CSW ("USBS" + status=0)
    val validCsw = java.nio.ByteBuffer.allocate(13).order(java.nio.ByteOrder.LITTLE_ENDIAN).apply {
      putInt(com.example.service.UsbScsiBotProtocol.CSW_SIGNATURE)
      putInt(7)
      putInt(0)
      put(0.toByte())
    }.array()
    val (ok, residue) = com.example.service.UsbScsiBotProtocol.parseCswStatus(validCsw)
    assertTrue("Valid CSW must parse true", ok)
    assertEquals(0, residue)

    // READ CAPACITY (10): lastLba = 124999999 -> totalBlocks = 125000000, blockSize = 512 (~64GB)
    val capResp = java.nio.ByteBuffer.allocate(8).order(java.nio.ByteOrder.BIG_ENDIAN).apply {
      putInt(124_999_999)
      putInt(512)
    }.array()
    val (blocks, blkSize) = com.example.service.UsbScsiBotProtocol.parseReadCapacity10(capResp)
    assertEquals(125_000_000L, blocks)
    assertEquals(512, blkSize)
  }

  @Test
  fun `verify usb storage flash service iso header inspection drive scan and dry run flash`(): Unit = kotlinx.coroutines.runBlocking {
    val app = ApplicationProvider.getApplicationContext<android.app.Application>()
    var auditAction: String? = null
    val service = com.example.service.UsbStorageFlashService(
      application = app,
      onNotification = { _, _ -> },
      onAuditLog = { _, action, _, _ -> auditAction = action }
    )

    try {
      // With no physical USB OTG device attached in Robolectric, drive list should be empty (no fake drives)
      val drives = service.scanConnectedUsbDrives()
      assertTrue("Drive scan without attached hardware must return only real devices", drives.isEmpty())

      // Craft a 64KB hybrid ISO9660 + MBR + GPT header
      val header = ByteArray(64 * 1024)
      header[510] = 0x55.toByte()
      header[511] = 0xAA.toByte()
      "EFI PART".toByteArray(Charsets.US_ASCII).copyInto(header, destinationOffset = 512)
      "CD001".toByteArray(Charsets.US_ASCII).copyInto(header, destinationOffset = 32769)
      "NEXUS_LINUX_LIVE".toByteArray(Charsets.US_ASCII).copyInto(header, destinationOffset = 32808)

      val tempIso = java.io.File(app.filesDir, "hybrid_test_boot.iso").apply {
        writeBytes(header)
      }

      val sigInfo = service.inspectIsoSource(tempIso.absolutePath, null)
      assertTrue("Must detect ISO9660 signature", sigInfo.hasIso9660Signature)
      assertTrue("Must detect MBR 0x55AA signature", sigInfo.hasMbrBootSignature)
      assertTrue("Must detect GPT EFI PART header", sigInfo.hasGptHeader)
      assertEquals("NEXUS_LINUX_LIVE", sigInfo.volumeLabel)
      assertTrue(sigInfo.partitionScheme.contains("Hybrid"))

      val isoRecord = com.example.model.IsoRecord(
        id = "iso-flash-test",
        name = "Hybrid Linux Test",
        distroId = "nexus-linux",
        version = "1.0",
        architecture = "x86_64",
        sizeBytes = tempIso.length(),
        localFilePath = tempIso.absolutePath,
        sha256Expected = "",
        sha256Computed = null,
        status = "COMPLETED"
      )
      val targetDrive = com.example.model.UsbDeviceRecord(
        id = "dry-run-target",
        name = "Dry-Run Pre-Flight Check",
        capacityMb = 0L,
        isWriteable = false
      )

      service.flashIsoToDrive(
        iso = isoRecord,
        sourceUri = null,
        targetDevice = targetDrive,
        dryRunOnly = true,
        verifyAfterWrite = true
      )

      // Wait up to 5s for completion
      kotlinx.coroutines.withTimeout(5_000L) {
        while (service.flashState.value.stage != com.example.service.UsbFlashStage.COMPLETED &&
          service.flashState.value.stage != com.example.service.UsbFlashStage.FAILED
        ) {
          kotlinx.coroutines.delay(50)
        }
      }

      val finalState = service.flashState.value
      assertEquals(com.example.service.UsbFlashStage.COMPLETED, finalState.stage)
      assertEquals(tempIso.length(), finalState.bytesWritten)
      assertTrue(finalState.bootSignatureInfo?.sha256Preview?.length == 64)
      assertEquals("USB_FLASH_DRY_RUN", auditAction)

      tempIso.delete()
      Unit
    } finally {
      service.close()
    }
  }

  @Test
  fun `verify host link bridge real http server auth ping and termux probe`(): Unit = kotlinx.coroutines.runBlocking {
    val app = ApplicationProvider.getApplicationContext<android.app.Application>()
    val liveMetrics = com.example.model.SystemMetrics(
      cpuUsagePercent = 37,
      ramUsedMb = 4096L,
      ramTotalMb = 8192L,
      batteryPercent = 88
    )
    val bridge = com.example.service.HostLinkBridge(
      context = app,
      metricsProvider = { liveMetrics },
      onNotification = { _, _ -> },
      onAuditLog = { _, _, _, _ -> }
    )

    // Mock real PC / Termux HTTP FastAPI listener on 127.0.0.1 ephemeral port
    val mockPcServer = java.net.ServerSocket(0, 10, java.net.InetAddress.getByName("127.0.0.1"))
    val mockPcPort = mockPcServer.localPort
    val receivedTelemetryJson = java.util.concurrent.atomic.AtomicReference("")
    val receivedAuthHeader = java.util.concurrent.atomic.AtomicReference("")
    val serverThread = Thread {
      try {
        while (!mockPcServer.isClosed) {
          val sock = try { mockPcServer.accept() } catch (_: Exception) { break }
          val reader = sock.getInputStream().bufferedReader()
          val reqLine = reader.readLine() ?: ""
          var contentLength = 0
          while (true) {
            val h = reader.readLine() ?: break
            if (h.isEmpty()) break
            if (h.startsWith("Content-Length:", ignoreCase = true)) {
              contentLength = h.substringAfter(":").trim().toIntOrNull() ?: 0
            }
            if (h.startsWith("Authorization:", ignoreCase = true)) {
              receivedAuthHeader.set(h.substringAfter(":").trim())
            }
          }
          if (contentLength > 0) {
            val chars = CharArray(contentLength)
            var total = 0
            while (total < contentLength) {
              val n = reader.read(chars, total, contentLength - total)
              if (n <= 0) break
              total += n
            }
            receivedTelemetryJson.set(String(chars, 0, total))
          }
          val respBody = when {
            reqLine.startsWith("GET /battery") -> """{"percentage":88,"temperature":30.5,"plugged":"PLUGGED_USB"}"""
            reqLine.startsWith("POST /telemetry") -> """{"received":true}"""
            else -> """{"status":"online","system":"Moto G 2025"}"""
          }
          val bytes = respBody.toByteArray()
          val httpResp = "HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n"
          sock.getOutputStream().apply {
            write(httpResp.toByteArray())
            write(bytes)
            flush()
          }
          sock.close()
        }
      } catch (_: Exception) {}
    }.apply { isDaemon = true; start() }

    try {
      // 1. Start embedded phone HTTP companion server
      val boundPort = bridge.startBridgeServer(0)
      assertNotNull("Phone companion ServerSocket must bind cleanly", boundPort)
      assertTrue(bridge.linkStatus.value.serverListening)

      val client = okhttp3.OkHttpClient()
      // Unauthenticated GET /health succeeds
      client.newCall(
        okhttp3.Request.Builder().url("http://127.0.0.1:$boundPort/health").get().build()
      ).execute().use { resp ->
        assertEquals(200, resp.code)
        assertTrue(resp.body?.string()?.contains("Moto G 2025") == true)
      }

      // Unauthenticated GET /status is rejected with 401
      client.newCall(
        okhttp3.Request.Builder().url("http://127.0.0.1:$boundPort/status").get().build()
      ).execute().use { resp ->
        assertEquals(401, resp.code)
      }

      // Authenticated GET /status returns live telemetry
      val token = bridge.getBridgeToken()
      client.newCall(
        okhttp3.Request.Builder()
          .url("http://127.0.0.1:$boundPort/status")
          .header("Authorization", "Bearer $token")
          .get()
          .build()
      ).execute().use { resp ->
        assertEquals(200, resp.code)
        val json = org.json.JSONObject(resp.body!!.string())
        assertEquals(37, json.getInt("cpuUsagePercent"))
        assertEquals(4096L, json.getLong("ramUsedMb"))
      }

      // 2. Test URL validation & outbound OkHttp ping/telemetry/Termux probe
      assertTrue("Non-http scheme must be rejected", !bridge.updateTargetEndpoint("file:///etc/passwd"))
      assertTrue(
        "Valid localhost HTTP URL must be accepted",
        bridge.updateTargetEndpoint(
          pcEndpointUrl = "http://127.0.0.1:$mockPcPort",
          termuxEndpointUrl = "http://127.0.0.1:$mockPcPort",
          bearerToken = "pc-secret-token"
        )
      )

      val pingOk = bridge.executePingProbe()
      assertTrue("Real HTTP ping must succeed", pingOk)
      assertEquals("Moto G 2025", bridge.linkStatus.value.hostName)
      assertTrue("Measured latency must be >= 1ms", bridge.linkStatus.value.latencyMs >= 1)

      val postOk = bridge.executeTelemetryPost(summary = "live-test")
      assertTrue("Real telemetry POST must succeed", postOk)
      assertEquals("Bearer pc-secret-token", receivedAuthHeader.get())
      val postedJson = org.json.JSONObject(receivedTelemetryJson.get())
      assertEquals(37, postedJson.getInt("cpuUsagePercent"))
      assertEquals("live-test", postedJson.getString("summary"))

      val termuxOk = bridge.executeTermuxProbe()
      assertTrue("Real Termux FastAPI probe must succeed", termuxOk)
      assertTrue(bridge.linkStatus.value.termuxOnline)
      assertTrue(bridge.linkStatus.value.termuxBatterySummary.contains("88%"))
      Unit
    } finally {
      bridge.close()
      try { mockPcServer.close() } catch (_: Exception) {}
      serverThread.interrupt()
    }
  }
}
