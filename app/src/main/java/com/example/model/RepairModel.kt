package com.example.model

enum class TargetOsType(val label: String, val subtitle: String, val iconName: String) {
    WINDOWS("Microsoft Windows", "Windows 11, 10, 8.1, 7 & Windows Server", "windows"),
    APPLE("Apple macOS", "macOS Sequoia, Sonoma, Ventura, Intel & Apple Silicon", "apple"),
    LINUX("Linux Distributions", "Debian, Ubuntu, Arch, RHEL, Fedora, Alpine, SUSE", "linux"),
    IGEL("IGEL OS Thin Client", "IGEL OS 11 & 12, UMS Enterprise Endpoints", "igel"),
    UNKNOWN("Unknown / Custom / Embedded", "Proprietary RTOS, BSD, Embedded, FreeDOS, Raw UEFI", "generic")
}

data class RepairTool(
    val id: String,
    val targetOs: TargetOsType,
    val title: String,
    val summary: String,
    val severityLevel: String, // "CRITICAL", "HIGH", "MAINTENANCE"
    val estimatedDuration: String,
    val commands: List<String>,
    val steps: List<String>,
    val requiresUsbBoot: Boolean = true,
    val generatesPayload: Boolean = true
)

data class DiagnosticSymptom(
    val id: String,
    val title: String,
    val targetOs: TargetOsType?,
    val symptomDescription: String,
    val recommendedToolId: String,
    val commonCauses: List<String>
)

enum class LiveRepairStage(val title: String, val stepIndex: Int) {
    IDLE("Idle", 0),
    BOOT_SECTOR_VERIFY("Stage 1: Boot-Sector & MBR/GPT Verification", 1),
    PARTITION_CHECK("Stage 2: Partition Integrity & Filesystem Scan", 2),
    FILE_RESTORATION("Stage 3: Essential Boot File Restoration", 3),
    COMPLETED("Repair Pipeline Finished", 4)
}

data class LiveVolumeCheckState(
    val volumeLabel: String,
    val fileSystem: String,
    val sizeDisplay: String,
    val scanProgress: Int = 0, // 0 - 100
    val status: String = "PENDING", // PENDING, SCANNING, REPAIRING_MFT, HEALTHY, REPAIRED
    val dirtyBitCleared: Boolean = false,
    val issuesFound: Int = 0,
    val journalReplayed: Boolean = false
)

data class LiveFileRestoreState(
    val path: String,
    val status: String = "PENDING", // PENDING, VERIFYING, RESTORING, SUCCESS
    val bytesWritten: Long = 0L,
    val totalBytes: Long = 0L,
    val sha256Checksum: String = "",
    val integrityVerified: Boolean = false
)

data class RealTimeRepairProgress(
    val activeStage: LiveRepairStage = LiveRepairStage.IDLE,
    val targetOs: TargetOsType = TargetOsType.WINDOWS,
    val overallPercent: Int = 0,
    val stagePercent: Int = 0,
    val currentActivity: String = "Ready",
    val liveVolumes: List<LiveVolumeCheckState> = emptyList(),
    val liveFiles: List<LiveFileRestoreState> = emptyList(),
    val totalFilesToRestore: Int = 0,
    val filesRestoredCount: Int = 0,
    val totalBytesRestored: Long = 0L,
    val throughputMBps: Float = 0f,
    val sectorsScanned: Long = 0L,
    val badBlocksRemapped: Int = 0,
    val dirtyFlagsCleared: Int = 0,
    val bootSectorVerified: Boolean = false,
    val bootSectorMagic: String = ""
)

data class RepairExecutionState(
    val isRunning: Boolean = false,
    val activeToolId: String? = null,
    val targetOs: TargetOsType? = null,
    val currentStep: String = "",
    val progressPercent: Int = 0,
    val logOutput: List<String> = emptyList(),
    val isCompleted: Boolean = false,
    val success: Boolean = true,
    val summaryReport: String? = null,
    val liveProgress: RealTimeRepairProgress = RealTimeRepairProgress()
)

object SystemRepairCatalog {
    val TOOLS = listOf(
        // WINDOWS REPAIR TOOLS
        RepairTool(
            id = "win-bcd-rebuild",
            targetOs = TargetOsType.WINDOWS,
            title = "BCD Bootloader & EFI Rebuilder",
            summary = "Fixes 'BOOTMGR is missing', 0xc000000e, 0xc0000001, and missing EFI boot records.",
            severityLevel = "CRITICAL",
            estimatedDuration = "2-3 mins",
            commands = listOf(
                "bootrec /fixmbr",
                "bootrec /fixboot",
                "bootrec /rebuildbcd",
                "bcdboot C:\\Windows /s S: /f UEFI /v"
            ),
            steps = listOf(
                "Plug Moto G into PC via USB and boot into NexusOS WinPE Rescue payload (tap F12).",
                "Locate the EFI System Partition (ESP) using diskpart (list volume).",
                "Format damaged BCD store: bcdedit /export C:\\bcdbackup.",
                "Execute bcdboot against Windows directory to write fresh UEFI NVRAM boot entry."
            )
        ),
        RepairTool(
            id = "win-dism-offline",
            targetOs = TargetOsType.WINDOWS,
            title = "Offline DISM & SFC Component Store Fix",
            summary = "Repairs corrupted Windows system files, pending update rollback loops, and blue screens.",
            severityLevel = "HIGH",
            estimatedDuration = "5-8 mins",
            commands = listOf(
                "dism /image:C:\\ /cleanup-image /revertpendingactions",
                "dism /image:C:\\ /cleanup-image /restorehealth /source:WIM:D:\\sources\\install.wim:1",
                "sfc /scannow /offbootdir=C:\\ /offwindir=C:\\Windows"
            ),
            steps = listOf(
                "Revert interrupted Windows Update transactions causing infinite reboot loops.",
                "Verify and restore corrupted WinSxS binaries from clean offline WIM image.",
                "Execute System File Checker across offline offline registry and boot partitions."
            )
        ),
        RepairTool(
            id = "win-ntfs-chkdsk",
            targetOs = TargetOsType.WINDOWS,
            title = "NTFS Master File Table (MFT) & Sector Recovery",
            summary = "Fixes RAW partition errors, unreadable drives, and dirty bit locks preventing boot.",
            severityLevel = "HIGH",
            estimatedDuration = "3-5 mins",
            commands = listOf(
                "chkdsk C: /f /r /x",
                "fsutil dirty query C:"
            ),
            steps = listOf(
                "Dismount dirty NTFS volumes and verify MFT record integrity.",
                "Locate and remap bad physical storage clusters.",
                "Clear dirty volume flags to restore normal Windows startup."
            )
        ),

        // APPLE macOS REPAIR TOOLS
        RepairTool(
            id = "mac-apfs-repair",
            targetOs = TargetOsType.APPLE,
            title = "APFS Container & Snapshot Doctor",
            summary = "Repairs corrupted APFS metadata, sealed system volume (SSV) integrity, and snapshots.",
            severityLevel = "HIGH",
            estimatedDuration = "3-4 mins",
            commands = listOf(
                "/sbin/fsck_apfs -y -o /dev/disk1s1",
                "diskutil apfs listSnapshots /dev/disk1s1",
                "tmutil restore /dev/disk1s1"
            ),
            steps = listOf(
                "Verify APFS Superblock, Object Map (OMAP), and Spaceman container allocator.",
                "Repair damaged B-Tree directory nodes and inode records.",
                "Roll back to previous cryptographic Time Machine or APFS local snapshot if boot failed."
            )
        ),
        RepairTool(
            id = "mac-opencore-efi",
            targetOs = TargetOsType.APPLE,
            title = "Mac EFI / OpenCore & Blessed Boot Loader Fix",
            summary = "Fixes flashing folder with question mark (?) and prohibitory sign on Intel & Hackintosh.",
            severityLevel = "CRITICAL",
            estimatedDuration = "2 mins",
            commands = listOf(
                "bless --mount /Volumes/Macintosh\\ HD --setBoot --nextonly",
                "diskutil mount /dev/disk0s1",
                "nvram -c"
            ),
            steps = listOf(
                "Mount Apple EFI System Partition (disk0s1).",
                "Bless target boot.efi binary to register with Apple Firmware NVRAM.",
                "Clear corrupted NVRAM parameters and reset SIP (System Integrity Protection) status."
            )
        ),
        RepairTool(
            id = "mac-dfu-streamer",
            targetOs = TargetOsType.APPLE,
            title = "Apple Silicon DFU / Recovery Payload Streamer",
            summary = "Restores bricked Apple Silicon M1/M2/M3/M4 Macs via USB-C DFU mode.",
            severityLevel = "CRITICAL",
            estimatedDuration = "6-10 mins",
            commands = listOf(
                "ideviceenterrecovery",
                "idevicerestore -e -y -l latest.ipsw"
            ),
            steps = listOf(
                "Connect Moto G to target Mac's primary DFU port (top left Thunderbolt).",
                "Put Mac into DFU mode (hold Power button for 10 seconds).",
                "Stream IPSW firmware restoration payload to revive Apple T2 or Secure Enclave."
            )
        ),

        // LINUX REPAIR TOOLS
        RepairTool(
            id = "linux-grub-chroot",
            targetOs = TargetOsType.LINUX,
            title = "GRUB2 & Systemd-Boot Chroot Auto-Repair",
            summary = "Recovers from 'grub rescue>', missing kernel, or broken dual-boot with Windows.",
            severityLevel = "CRITICAL",
            estimatedDuration = "2 mins",
            commands = listOf(
                "mount /dev/nvme0n1p2 /mnt",
                "mount /dev/nvme0n1p1 /mnt/boot/efi",
                "for i in /dev /dev/pts /proc /sys /run; do mount -B ${'$'}i /mnt${'$'}i; done",
                "chroot /mnt grub-install --target=x86_64-efi --recheck /dev/nvme0n1",
                "chroot /mnt update-grub"
            ),
            steps = listOf(
                "Auto-detect installed Linux root partition and EFI partition.",
                "Bind hardware virtual filesystems (/dev, /proc, /sys).",
                "Chroot into guest environment, reinstall GRUB binary, and rebuild grub.cfg."
            )
        ),
        RepairTool(
            id = "linux-initramfs-panic",
            targetOs = TargetOsType.LINUX,
            title = "Initramfs & Kernel Panic Rebuilder",
            summary = "Fixes 'Kernel panic - not syncing: VFS: Unable to mount root fs on unknown-block'.",
            severityLevel = "HIGH",
            estimatedDuration = "2-4 mins",
            commands = listOf(
                "blkid",
                "chroot /mnt update-initramfs -u -k all",
                "chroot /mnt mkinitcpio -P"
            ),
            steps = listOf(
                "Check /etc/fstab UUID consistency against blkid block device identifiers.",
                "Inject missing storage driver modules (nvme, ahci, vmd) into initramfs.",
                "Regenerate compressed initrd image across all installed kernel versions."
            )
        ),
        RepairTool(
            id = "linux-fsck-btrfs",
            targetOs = TargetOsType.LINUX,
            title = "Ext4 / Btrfs / XFS Filesystem Doctor",
            summary = "Repairs journal corruption, orphaned inodes, and Btrfs tree imbalances.",
            severityLevel = "HIGH",
            estimatedDuration = "3-5 mins",
            commands = listOf(
                "fsck.ext4 -fy /dev/mapper/rootvg-root",
                "btrfs check --repair /dev/sda2",
                "xfs_repair -v /dev/sdb1"
            ),
            steps = listOf(
                "Inspect superblock backup locations (Block 32768, 98304).",
                "Recover orphaned inodes and truncate corrupted directory blocks.",
                "Replay journal log to restore transactional consistency."
            )
        ),

        // IGEL OS REPAIR TOOLS
        RepairTool(
            id = "igel-factory-restore",
            targetOs = TargetOsType.IGEL,
            title = "IGEL OS Firmware & Thin Client Factory Reset",
            summary = "Restores corrupted IGEL OS 11/12 endpoints to clean factory deployment state.",
            severityLevel = "CRITICAL",
            estimatedDuration = "3-4 mins",
            commands = listOf(
                "igel_recovery_tool --format-system",
                "igel_firmware_flash --source=USB_LUN_0 --silent",
                "ums_sync_reconnect --server=10.0.0.10"
            ),
            steps = listOf(
                "Deploy IGEL OS USB recovery payload from phone to thin client.",
                "Wipe corrupted local configuration and flash signed IGEL firmware partition.",
                "Trigger automatic re-registration with Universal Management Suite (UMS)."
            )
        ),
        RepairTool(
            id = "igel-ums-cert-rescue",
            targetOs = TargetOsType.IGEL,
            title = "IGEL UMS Certificate & Licensing Resync",
            summary = "Resolves endpoint disconnects, expired root CA certificates, and license lockouts.",
            severityLevel = "HIGH",
            estimatedDuration = "2 mins",
            commands = listOf(
                "rm -rf /wfs/ca-certs/*.pem",
                "wfs_cert_import --keystore=phone_keystore",
                "systemctl restart igel-ums-agent"
            ),
            steps = listOf(
                "Purge expired or revoked UMS agent certificates from /wfs partition.",
                "Inject updated root certificate authority from secure phone vault.",
                "Restart IGEL management daemon and confirm endpoint online status."
            )
        ),

        // UNKNOWN / CUSTOM / EMBEDDED OS REPAIR TOOLS
        RepairTool(
            id = "generic-gpt-mbr-recover",
            targetOs = TargetOsType.UNKNOWN,
            title = "Raw GPT / MBR Partition Table Doctor",
            summary = "Recovers missing, damaged, or overwritten partition tables for any operating system.",
            severityLevel = "CRITICAL",
            estimatedDuration = "4-6 mins",
            commands = listOf(
                "testdisk /cmd /dev/sda analyze",
                "gdisk -l /dev/sda",
                "dd if=/dev/sda of=backup_mbr.bin bs=512 count=1"
            ),
            steps = listOf(
                "Scan physical drive cylinders for filesystem superblock signatures.",
                "Reconstruct primary GPT header from backup GPT at end of disk.",
                "Rewrite valid MBR protective header and restore partition boundary alignment."
            )
        ),
        RepairTool(
            id = "generic-uefi-fallback",
            targetOs = TargetOsType.UNKNOWN,
            title = "Universal UEFI Fallback Bootloader Injector",
            summary = "Creates standard \\EFI\\BOOT\\BOOTX64.EFI fallback when BIOS reports no boot device.",
            severityLevel = "HIGH",
            estimatedDuration = "2 mins",
            commands = listOf(
                "mkdir -p /mnt/efi/EFI/BOOT",
                "cp /nexus/bootloaders/universal_shim.efi /mnt/efi/EFI/BOOT/BOOTX64.EFI",
                "cp /nexus/bootloaders/universal_shim_arm64.efi /mnt/efi/EFI/BOOT/BOOTAA64.EFI"
            ),
            steps = listOf(
                "Mount target computer's FAT32 EFI partition.",
                "Inject cross-platform signed fallback bootloaders for x86_64 and ARM64.",
                "Enables BIOS auto-detection without requiring vendor NVRAM entries."
            )
        ),
        RepairTool(
            id = "generic-memtest86-deploy",
            targetOs = TargetOsType.UNKNOWN,
            title = "Hardware Memory & Bus Diagnostic (MemTest)",
            summary = "Tests PC RAM, CPU cache, and motherboard bus stability to diagnose crashes.",
            severityLevel = "MAINTENANCE",
            estimatedDuration = "5-15 mins",
            commands = listOf(
                "deploy_memtest86_usb --pass=2 --interactive",
                "hardware_torture_scan --cpu-cores=all"
            ),
            steps = listOf(
                "Stream standalone MemTest86 diagnostic image over USB to PC.",
                "Execute rigorous DDR4/DDR5 multi-pass memory pattern tests.",
                "Identify failing RAM DIMM sticks and timing instabilities."
            )
        ),
        RepairTool(
            id = "generic-raw-disk-doctor",
            targetOs = TargetOsType.UNKNOWN,
            title = "Raw Disk Sector Hex Inspector & Clone Doctor",
            summary = "Inspects sector 0, clears bad sector locks, and clones readable blocks to image.",
            severityLevel = "HIGH",
            estimatedDuration = "3-5 mins",
            commands = listOf(
                "hexdump -C -n 512 /dev/sda",
                "smartctl -a /dev/sda",
                "dd_rescue -A /dev/sda disk_recovery.img"
            ),
            steps = listOf(
                "Query disk S.M.A.R.T health telemetry for pending and reallocated sectors.",
                "Inspect Master Boot Record (MBR) boot code and magic number (0x55AA).",
                "Execute fault-tolerant sector rescue into raw image file."
            )
        )
    )

    val SYMPTOMS = listOf(
        DiagnosticSymptom(
            id = "sym-black-screen",
            title = "Black Screen / Blinking Cursor / 'No Bootable Device'",
            targetOs = null,
            symptomDescription = "Target PC turns on, but BIOS cannot find an operating system or reports missing boot device.",
            recommendedToolId = "generic-uefi-fallback",
            commonCauses = listOf("Corrupted EFI partition", "Missing NVRAM entry", "Damaged MBR partition table")
        ),
        DiagnosticSymptom(
            id = "sym-win-bsod",
            title = "Windows Blue Screen / Reboot Loop (0xc000000e / INACCESSIBLE_BOOT_DEVICE)",
            targetOs = TargetOsType.WINDOWS,
            symptomDescription = "Windows shows recovery screen or crashes immediately upon spinning dots animation.",
            recommendedToolId = "win-bcd-rebuild",
            commonCauses = listOf("Broken BCD store", "Missing NVMe AHCI driver in registry", "Corrupted SYSTEM hive")
        ),
        DiagnosticSymptom(
            id = "sym-mac-folder",
            title = "Mac Flashing Folder (?) or Prohibitory Symbol (⊘)",
            targetOs = TargetOsType.APPLE,
            symptomDescription = "Mac boots to grey screen with flashing question mark or circle with slash.",
            recommendedToolId = "mac-opencore-efi",
            commonCauses = listOf("Unblessed APFS boot container", "Corrupted NVRAM PRAM", "Damaged Apple EFI")
        ),
        DiagnosticSymptom(
            id = "sym-linux-grub-rescue",
            title = "Linux 'error: no such partition. Entering rescue mode...'",
            targetOs = TargetOsType.LINUX,
            symptomDescription = "Computer boots directly to 'grub rescue>' prompt without loading kernel.",
            recommendedToolId = "linux-grub-chroot",
            commonCauses = listOf("Partition UUID changed after resize", "Deleted /boot/grub directory", "Windows update wiped GRUB")
        ),
        DiagnosticSymptom(
            id = "sym-igel-connect-fail",
            title = "IGEL Thin Client Won't Boot or Fails UMS Server Sync",
            targetOs = TargetOsType.IGEL,
            symptomDescription = "IGEL endpoint hangs during boot or displays certificate validation error.",
            recommendedToolId = "igel-factory-restore",
            commonCauses = listOf("Corrupted local flash partition", "Expired UMS root certificate", "Failed firmware update")
        ),
        DiagnosticSymptom(
            id = "sym-partition-raw",
            title = "Disk Displays as 'RAW' or Unallocated Space",
            targetOs = TargetOsType.UNKNOWN,
            symptomDescription = "Partition table destroyed; disk shows 0 bytes or unformatted RAW filesystem.",
            recommendedToolId = "generic-gpt-mbr-recover",
            commonCauses = listOf("Accidental disk clean", "Power loss during partition resize", "Corrupted GPT header")
        )
    )
}
