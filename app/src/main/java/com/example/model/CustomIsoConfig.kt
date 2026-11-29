package com.example.model

enum class IsoPackagingStage(val label: String, val stepIndex: Int, val totalSteps: Int) {
    IDLE("Idle", 0, 9),
    VALIDATING_PARAMETERS("Validating Configuration & Memory Constraints", 1, 9),
    STAGING_WORKSPACE("Staging ISO9660 & El Torito Filesystem", 2, 9),
    RESOLVING_KERNEL_INITRD("Resolving Kernel & Initramfs Modules", 3, 9),
    PACKING_PACKAGES("Resolving & Injecting Repository Packages", 4, 9),
    INJECTING_DRIVERS("Injecting Hardware Firmware & GPU Drivers", 5, 9),
    CONFIGURING_SYSTEM_USER("Configuring Hostname, Users & Cloud-Init", 6, 9),
    COMPRESSING_SQUASHFS("Compressing RootFS with High-Ratio Compression", 7, 9),
    GENERATING_EL_TORITO_ISO("Generating Hybrid UEFI/BIOS ISO Image", 8, 9),
    COMPUTING_CHECKSUM("Computing SHA-256 Digest & Verifying Image", 9, 9),
    COMPLETED("Packaging Completed Successfully", 9, 9),
    CANCELLED("Packaging Aborted by User", 0, 9),
    FAILED("Packaging Failed", 0, 9)
}

data class SystemConfigParams(
    // Base & Distro Identity
    val isoName: String = "nexus-custom-workstation",
    val baseDistro: String = "Alpine Linux 3.20",
    val architecture: String = "x86_64", // x86_64, aarch64, riscv64, armhf
    val desktopProfile: String = "DevOps Container Host",
    val buildSource: String = "REPOSITORY", // REPOSITORY, SNAPSHOT

    // System Identity & Users
    val hostname: String = "nexus-station",
    val defaultUsername: String = "nexus-admin",
    val userPassword: String = "nexus2026",
    val enableSudoPrivileges: Boolean = true,
    val enableRootSsh: Boolean = true,
    val sshPublicKey: String = "",
    val keyboardLayout: String = "US (QWERTY)",
    val timezone: String = "UTC",

    // Bootloader & Kernel Configuration
    val bootloaderType: String = "GRUB2 Hybrid (UEFI + BIOS)", // GRUB2 Hybrid, ISOLINUX MBR, systemd-boot
    val kernelFlavor: String = "LTS Stable (Linux 6.6)", // LTS Stable, Hardened Security, Real-Time (PREEMPT_RT), Zen Low-Latency
    val kernelBootArgs: String = "quiet splash nomodeset console=tty0",

    // Filesystem & Compression Strategy
    val compressionAlgorithm: String = "XZ (Level 9 - Ultra)", // XZ Level 9, Zstandard (Fast Decompress), Gzip, LZO
    val blockSizeKb: Int = 256,
    val partitionScheme: String = "GPT Hybrid MBR",

    // Selected Packages and Drivers
    val selectedPackages: List<String> = listOf("docker-ce", "git", "python3", "curl", "wireguard", "openssh-server", "neovim", "htop"),
    val selectedDrivers: List<String> = listOf("Intel Wi-Fi (iwlwifi)", "Realtek Ethernet (r8125)", "AMD Radeon (amdgpu)"),

    // Automation & Custom Script
    val customScript: String = """
        #!/bin/sh
        # NexusOS Custom Unattended Boot Init Script
        echo '[NEXUS-INIT] Configuring target workstation...'
        hostnamectl set-hostname nexus-station || echo 'nexus-station' > /etc/hostname
        systemctl enable sshd || rc-update add sshd default
        systemctl enable docker || rc-update add docker default
        echo 'nexus-admin ALL=(ALL) NOPASSWD:ALL' >> /etc/sudoers
        echo '[NEXUS-INIT] Deployment ready.'
    """.trimIndent()
)

data class IsoPackagingJobState(
    val jobId: String = "",
    val isBuilding: Boolean = false,
    val stage: IsoPackagingStage = IsoPackagingStage.IDLE,
    val progressPercent: Int = 0,
    val currentFile: String = "",
    val logMessages: List<String> = emptyList(),
    val startTimeMs: Long = 0L,
    val estimatedRemainingSeconds: Int = 0,
    val outputRecord: CustomIsoRecord? = null,
    val error: String? = null
)

data class ConfigTemplate(
    val id: String,
    val title: String,
    val description: String,
    val params: SystemConfigParams
)

object IsoConfigPresets {
    val TEMPLATES = listOf(
        ConfigTemplate(
            id = "template-devops",
            title = "DevOps Container Workstation",
            description = "Docker, K3s, Python3, WireGuard, Git, Neovim, and OpenSSH with GRUB2 Hybrid boot.",
            params = SystemConfigParams(
                isoName = "devops-workstation-amd64",
                baseDistro = "Alpine Linux 3.20",
                architecture = "x86_64",
                desktopProfile = "DevOps Container Host",
                hostname = "devops-node-01",
                defaultUsername = "devops-admin",
                compressionAlgorithm = "XZ (Level 9 - Ultra)",
                selectedPackages = listOf("docker-ce", "git", "python3", "curl", "wireguard", "openssh-server", "neovim", "htop", "tmux", "zsh"),
                selectedDrivers = listOf("Intel Wi-Fi (iwlwifi)", "Realtek Ethernet (r8125)", "AMD Radeon (amdgpu)")
            )
        ),
        ConfigTemplate(
            id = "template-security",
            title = "Hardened Security & Forensic Kiosk",
            description = "Hardened security kernel, nmap, wireshark, tcpdump, Aircrack, and strict read-only squashfs.",
            params = SystemConfigParams(
                isoName = "security-audit-forensic",
                baseDistro = "Debian 12",
                architecture = "x86_64",
                desktopProfile = "Security & Forensic Suite",
                hostname = "audit-kiosk",
                defaultUsername = "sec-auditor",
                kernelFlavor = "Hardened (Security Enhanced)",
                kernelBootArgs = "quiet splash slub_debug=FZP page_poison=1",
                compressionAlgorithm = "Zstandard (Fast Decompress)",
                selectedPackages = listOf("nmap", "tcpdump", "curl", "openssh-server", "wireguard", "htop", "parted", "rsync"),
                selectedDrivers = listOf("Intel Wi-Fi (iwlwifi)", "Realtek Ethernet (r8125)", "Broadcom Wireless")
            )
        ),
        ConfigTemplate(
            id = "template-minimal-server",
            title = "Ultra-Minimal Cloud Micro-Server",
            description = "Ultra-lightweight footprint (< 80 MB RAM), BusyBox, musl libc, OpenRC, and zero telemetry.",
            params = SystemConfigParams(
                isoName = "minimal-micro-server",
                baseDistro = "Alpine Linux 3.20",
                architecture = "x86_64",
                desktopProfile = "Minimal Headless Server",
                hostname = "micro-alpine",
                defaultUsername = "root",
                compressionAlgorithm = "XZ (Level 9 - Ultra)",
                selectedPackages = listOf("curl", "openssh-server", "htop"),
                selectedDrivers = listOf("Intel Wi-Fi (iwlwifi)", "Realtek Ethernet (r8125)")
            )
        ),
        ConfigTemplate(
            id = "template-arm64-cloud",
            title = "ARM64 Edge Cloud Appliance",
            description = "AArch64 optimized image with UEFI systemd-boot for Raspberry Pi 5, Ampere, and Rockchip.",
            params = SystemConfigParams(
                isoName = "arm64-edge-appliance",
                baseDistro = "Ubuntu 24.04",
                architecture = "aarch64",
                desktopProfile = "Cloud-Init DevOps Node",
                hostname = "edge-arm64-01",
                bootloaderType = "systemd-boot",
                compressionAlgorithm = "Zstandard (Fast Decompress)",
                selectedPackages = listOf("docker-ce", "git", "python3", "curl", "openssh-server", "htop"),
                selectedDrivers = listOf("Realtek Ethernet (r8125)", "AMD Radeon (amdgpu)")
            )
        )
    )

    val PACKAGE_CATEGORIES = mapOf(
        "Containers & Cloud" to listOf("docker-ce", "containerd", "podman", "qemu-guest-agent", "k3s-binary"),
        "Development & Shell" to listOf("git", "python3", "gcc", "rustc", "golang", "neovim", "tmux", "zsh"),
        "Networking & Security" to listOf("wireguard", "openssh-server", "nmap", "tcpdump", "curl", "iptables", "ufw"),
        "System & Disk Tools" to listOf("htop", "btop", "smartmontools", "nvme-cli", "parted", "rsync", "util-linux")
    )

    val HARDWARE_DRIVERS = listOf(
        "Intel Wi-Fi (iwlwifi)" to "Intel Wi-Fi 6/6E/7 (AX200, AX210, BE200)",
        "Realtek Ethernet (r8125)" to "Realtek 2.5GbE / 1GbE PCIe NICs (RTL8125/RTL8169)",
        "AMD Radeon (amdgpu)" to "AMD Radeon RDNA2/3 and Vega GPUs (amdgpu DRM)",
        "NVIDIA Graphics" to "NVIDIA GeForce / RTX Proprietary Drivers & CUDA",
        "Broadcom Wireless" to "Broadcom BCM43xx Wi-Fi / Bluetooth (broadcom-wl)",
        "Sound Open Firmware" to "Intel / AMD DSP HD Audio Codecs (sof-firmware)"
    )
}
