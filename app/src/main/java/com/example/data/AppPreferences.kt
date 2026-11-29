package com.example.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class UserSettings(
    val storageLocation: String = "Internal Storage: /NexusOS/os_images",
    val storageLocationType: String = "INTERNAL", // INTERNAL, DOCUMENTS, EXTERNAL_SD
    val customSubDirectory: String = "NexusOS/os_images",
    val organizeByArchSubfolders: Boolean = false,
    val namingConvention: String = "{distro}-{version}-{arch}.iso", // or "{distro}-{arch}-{date}.iso"
    val autoVerifyChecksums: Boolean = true,
    val hashAlgorithm: String = "SHA-256", // SHA-256, SHA-512
    val themeMode: String = "DARK", // "DARK", "LIGHT", "SYSTEM"
    val isE2eeEnabled: Boolean = true,
    val e2eeCipher: String = "AES-256-GCM (Hardware Keystore Backed)",
    val cloudSyncUrl: String = "https://api.github.com/repos/nexus-os/deployments",
    val cloudSyncApiKey: String = "",
    val isOfflineMode: Boolean = false,
    val isPinLockEnabled: Boolean = false,
    val userPin: String = "1337",
    val isNotificationsEnabled: Boolean = true,
    val isHealthAlertsEnabled: Boolean = true,
    val cpuAlertThresholdPercent: Int = 80,
    val ramAlertThresholdPercent: Int = 85,
    val defaultArchitecture: String = "x86_64",
    // Enterprise Security & Auth Suite
    val isMfaEnabled: Boolean = false,
    val totpSecret: String = "",
    val hashedPassword: String = "",
    val failedAttemptsCount: Int = 0,
    val lockoutUntilMs: Long = 0L,
    // PC / Termux Companion Bridge
    val pcTargetEndpointUrl: String = "http://127.0.0.1:8000",
    val termuxEndpointUrl: String = "http://127.0.0.1:8000",
    val hostBridgePort: Int = 8080
)

class AppPreferences(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("nexus_os_prefs", Context.MODE_PRIVATE)

    private val _settingsFlow = MutableStateFlow(loadSettings())
    val settingsFlow: StateFlow<UserSettings> = _settingsFlow.asStateFlow()

    private fun loadSettings(): UserSettings {
        return UserSettings(
            storageLocation = prefs.getString("storage_loc", "Internal Storage: /NexusOS/os_images") ?: "Internal Storage: /NexusOS/os_images",
            storageLocationType = prefs.getString("storage_type", "INTERNAL") ?: "INTERNAL",
            customSubDirectory = prefs.getString("custom_sub_dir", "NexusOS/os_images") ?: "NexusOS/os_images",
            organizeByArchSubfolders = prefs.getBoolean("org_arch_subfolders", false),
            namingConvention = prefs.getString("naming_conv", "{distro}-{version}-{arch}.iso") ?: "{distro}-{version}-{arch}.iso",
            autoVerifyChecksums = prefs.getBoolean("auto_verify_checksums", true),
            hashAlgorithm = prefs.getString("hash_algorithm", "SHA-256") ?: "SHA-256",
            themeMode = prefs.getString("theme_mode", "DARK") ?: "DARK",
            isE2eeEnabled = prefs.getBoolean("e2ee_enabled", true),
            cloudSyncUrl = prefs.getString("cloud_sync_url", "https://api.github.com/repos/nexus-os/deployments") ?: "",
            cloudSyncApiKey = prefs.getString("cloud_sync_key", "") ?: "",
            isOfflineMode = prefs.getBoolean("offline_mode", false),
            isPinLockEnabled = prefs.getBoolean("pin_lock", false),
            userPin = prefs.getString("pin_code", "1337") ?: "1337",
            isNotificationsEnabled = prefs.getBoolean("notif_enabled", true),
            isHealthAlertsEnabled = prefs.getBoolean("health_alerts_enabled", true),
            cpuAlertThresholdPercent = prefs.getInt("cpu_alert", 80),
            ramAlertThresholdPercent = prefs.getInt("ram_alert", 85),
            defaultArchitecture = prefs.getString("default_arch", "x86_64") ?: "x86_64",
            isMfaEnabled = prefs.getBoolean("mfa_enabled", false),
            totpSecret = prefs.getString("totp_secret", "") ?: "",
            hashedPassword = prefs.getString("hashed_password", "") ?: "",
            failedAttemptsCount = prefs.getInt("failed_attempts", 0),
            lockoutUntilMs = prefs.getLong("lockout_until", 0L),
            pcTargetEndpointUrl = prefs.getString("pc_target_endpoint_url", "http://127.0.0.1:8000") ?: "http://127.0.0.1:8000",
            termuxEndpointUrl = prefs.getString("termux_endpoint_url", "http://127.0.0.1:8000") ?: "http://127.0.0.1:8000",
            hostBridgePort = prefs.getInt("host_bridge_port", 8080)
        )
    }

    fun updateSettings(newSettings: UserSettings) {
        prefs.edit()
            .putString("storage_loc", newSettings.storageLocation)
            .putString("storage_type", newSettings.storageLocationType)
            .putString("custom_sub_dir", newSettings.customSubDirectory)
            .putBoolean("org_arch_subfolders", newSettings.organizeByArchSubfolders)
            .putString("naming_conv", newSettings.namingConvention)
            .putBoolean("auto_verify_checksums", newSettings.autoVerifyChecksums)
            .putString("hash_algorithm", newSettings.hashAlgorithm)
            .putString("theme_mode", newSettings.themeMode)
            .putBoolean("e2ee_enabled", newSettings.isE2eeEnabled)
            .putString("cloud_sync_url", newSettings.cloudSyncUrl)
            .putString("cloud_sync_key", newSettings.cloudSyncApiKey)
            .putBoolean("offline_mode", newSettings.isOfflineMode)
            .putBoolean("pin_lock", newSettings.isPinLockEnabled)
            .putString("pin_code", newSettings.userPin)
            .putBoolean("notif_enabled", newSettings.isNotificationsEnabled)
            .putBoolean("health_alerts_enabled", newSettings.isHealthAlertsEnabled)
            .putInt("cpu_alert", newSettings.cpuAlertThresholdPercent)
            .putInt("ram_alert", newSettings.ramAlertThresholdPercent)
            .putString("default_arch", newSettings.defaultArchitecture)
            .putBoolean("mfa_enabled", newSettings.isMfaEnabled)
            .putString("totp_secret", newSettings.totpSecret)
            .putString("hashed_password", newSettings.hashedPassword)
            .putInt("failed_attempts", newSettings.failedAttemptsCount)
            .putLong("lockout_until", newSettings.lockoutUntilMs)
            .putString("pc_target_endpoint_url", newSettings.pcTargetEndpointUrl)
            .putString("termux_endpoint_url", newSettings.termuxEndpointUrl)
            .putInt("host_bridge_port", newSettings.hostBridgePort)
            .apply()

        _settingsFlow.value = newSettings
    }
}
