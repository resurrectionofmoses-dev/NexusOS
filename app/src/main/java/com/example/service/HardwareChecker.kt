package com.example.service

data class HardwareProfile(
    val architecture: String = "x86_64",
    val ramGb: Int = 16,
    val bootMode: String = "UEFI (Secure Boot Enabled)",
    val wifiChipset: String = "Intel Wi-Fi 6E AX210",
    val ethernetChipset: String = "Realtek RTL8125 2.5GbE",
    val gpuChipset: String = "Intel Iris Xe Graphics",
    val storageController: String = "NVMe PCIe 4.0 SSD"
)

data class HardwareAuditResult(
    val overallScorePercent: Int,
    val compatibilityRating: String, // "EXCELLENT", "GOOD", "WARNING", "INCOMPATIBLE"
    val summary: String,
    val checks: List<HardwareCheckItem>,
    val recommendedKernelParams: List<String>
)

data class HardwareCheckItem(
    val component: String,
    val inspectedValue: String,
    val status: String, // "PASS", "WARNING", "FAIL"
    val details: String,
    val requiredPackage: String? = null
)

object HardwareChecker {
    fun auditCompatibility(profile: HardwareProfile, targetDistro: String): HardwareAuditResult {
        val checks = mutableListOf<HardwareCheckItem>()
        var score = 100

        // 1. Architecture check
        if (profile.architecture == "x86_64" || profile.architecture == "aarch64") {
            checks.add(
                HardwareCheckItem(
                    component = "CPU Architecture",
                    inspectedValue = profile.architecture,
                    status = "PASS",
                    details = "Full 64-bit kernel instructions and SMP multi-threading supported."
                )
            )
        } else if (profile.architecture == "riscv64") {
            checks.add(
                HardwareCheckItem(
                    component = "CPU Architecture",
                    inspectedValue = profile.architecture,
                    status = "WARNING",
                    details = "RISC-V 64 requires experimental base rootfs and u-boot payload.",
                    requiredPackage = "u-boot-riscv64"
                )
            )
            score -= 15
        } else {
            checks.add(
                HardwareCheckItem(
                    component = "CPU Architecture",
                    inspectedValue = profile.architecture,
                    status = "FAIL",
                    details = "Legacy 32-bit architecture is deprecated by most modern distributions."
                )
            )
            score -= 40
        }

        // 2. RAM & Memory configuration
        val minRam = when {
            targetDistro.contains("Alpine", ignoreCase = true) -> 1
            targetDistro.contains("Debian", ignoreCase = true) -> 2
            targetDistro.contains("Arch", ignoreCase = true) -> 2
            else -> 4
        }
        if (profile.ramGb >= minRam) {
            checks.add(
                HardwareCheckItem(
                    component = "System RAM",
                    inspectedValue = "${profile.ramGb} GB RAM",
                    status = "PASS",
                    details = "Sufficient memory for desktop installer, initramfs caching, and multitasking."
                )
            )
        } else {
            checks.add(
                HardwareCheckItem(
                    component = "System RAM",
                    inspectedValue = "${profile.ramGb} GB RAM",
                    status = "WARNING",
                    details = "Low RAM for $targetDistro. Minimum recommended is $minRam GB. Low-memory zram profile advised."
                )
            )
            score -= 20
        }

        // 3. Boot Mode & UEFI Secure Boot
        if (profile.bootMode.contains("Secure Boot Enabled")) {
            if (targetDistro.contains("Ubuntu", ignoreCase = true) || targetDistro.contains("Fedora", ignoreCase = true)) {
                checks.add(
                    HardwareCheckItem(
                        component = "UEFI Boot & Secure Boot",
                        inspectedValue = profile.bootMode,
                        status = "PASS",
                        details = "Distribution includes Microsoft signed shim bootloader (SHIMx64.EFI)."
                    )
                )
            } else {
                checks.add(
                    HardwareCheckItem(
                        component = "UEFI Boot & Secure Boot",
                        inspectedValue = profile.bootMode,
                        status = "WARNING",
                        details = "$targetDistro does not ship pre-signed keys. Secure Boot must be disabled in PC BIOS.",
                        requiredPackage = "shim-signed"
                    )
                )
                score -= 10
            }
        } else {
            checks.add(
                HardwareCheckItem(
                    component = "UEFI Boot",
                    inspectedValue = profile.bootMode,
                    status = "PASS",
                    details = "Standard UEFI mode active without digital signature verification barriers."
                )
            )
        }

        // 4. Wi-Fi Chipset
        if (profile.wifiChipset.contains("Intel", ignoreCase = true)) {
            checks.add(
                HardwareCheckItem(
                    component = "Wireless Network",
                    inspectedValue = profile.wifiChipset,
                    status = "PASS",
                    details = "Intel AX200/AX210 natively supported via in-tree iwlwifi driver.",
                    requiredPackage = "linux-firmware"
                )
            )
        } else if (profile.wifiChipset.contains("Broadcom", ignoreCase = true)) {
            checks.add(
                HardwareCheckItem(
                    component = "Wireless Network",
                    inspectedValue = profile.wifiChipset,
                    status = "WARNING",
                    details = "Broadcom chipset requires proprietary broadcom-wl-dkms firmware.",
                    requiredPackage = "broadcom-wl"
                )
            )
            score -= 12
        } else {
            checks.add(
                HardwareCheckItem(
                    component = "Wireless Network",
                    inspectedValue = profile.wifiChipset,
                    status = "PASS",
                    details = "Standard generic 802.11ax/ac stack loaded."
                )
            )
        }

        // 5. GPU & Display
        if (profile.gpuChipset.contains("NVIDIA", ignoreCase = true)) {
            checks.add(
                HardwareCheckItem(
                    component = "Graphics Adapter",
                    inspectedValue = profile.gpuChipset,
                    status = "WARNING",
                    details = "NVIDIA GPU requires 'nouveau.modeset=0' boot argument or proprietary nvidia-driver.",
                    requiredPackage = "nvidia-dkms"
                )
            )
            score -= 10
        } else {
            checks.add(
                HardwareCheckItem(
                    component = "Graphics Adapter",
                    inspectedValue = profile.gpuChipset,
                    status = "PASS",
                    details = "Mesa DRI open-source kernel modesetting (KMS) enabled."
                )
            )
        }

        val rating = when {
            score >= 90 -> "EXCELLENT"
            score >= 75 -> "GOOD"
            score >= 50 -> "WARNING"
            else -> "INCOMPATIBLE"
        }

        val kernelParams = mutableListOf("quiet", "splash")
        if (profile.gpuChipset.contains("NVIDIA")) kernelParams.add("nouveau.modeset=0")
        if (profile.ramGb <= 2) kernelParams.add("zram.num_devices=1")

        return HardwareAuditResult(
            overallScorePercent = score.coerceIn(0, 100),
            compatibilityRating = rating,
            summary = "Hardware audit completed with $score% compatibility for $targetDistro on ${profile.architecture}.",
            checks = checks,
            recommendedKernelParams = kernelParams
        )
    }
}
