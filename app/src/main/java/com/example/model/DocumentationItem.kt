package com.example.model

data class DocArticle(
    val id: String,
    val title: String,
    val category: String, // "Boot & BIOS", "Troubleshooting", "Rootless Virtualization", "Custom ISO", "Hardware & Drivers"
    val summary: String,
    val contentMarkdown: String,
    val tags: List<String>,
    val terminalCommands: List<String> = emptyList()
)

object OfflineDocumentationRepo {
    val ARTICLES = listOf(
        DocArticle(
            id = "doc-uefi-boot",
            title = "PC Won't Boot from Phone USB: UEFI vs Legacy BIOS Checklist",
            category = "Boot & BIOS",
            summary = "Step-by-step diagnostic for enabling PC boot from Android USB without physical flash drives.",
            contentMarkdown = """
                ### UEFI & Legacy BIOS Configuration
                When using the Moto G 2025 or any Android device as a portable bootable installer, target workstations must recognize the phone's emulated block storage interface.
                
                #### Key Boot Keys by Manufacturer:
                * **Dell:** Tap **F12** immediately upon powering on.
                * **Lenovo / ThinkPad:** Tap **F12** or **Enter**, then select Temporary Startup Device.
                * **HP:** Tap **F9** or **Esc** then F9 (Boot Device Options).
                * **ASUS / Acer:** Tap **F8** or **F12**.
                
                #### BIOS Settings Checklist:
                1. **Disable Secure Boot:** Temporarily switch Secure Boot to 'Disabled' if booting custom kernels or distributions lacking Microsoft third-party signatures.
                2. **Fast Startup:** Disable 'Windows Fast Startup' in Windows Control Panel -> Power Options to prevent locked NTFS partitions.
                3. **USB Emulation:** Ensure 'Legacy USB Support' and 'XHCI Hand-off' are set to Enabled in Advanced BIOS settings.
                4. **Phone USB Settings:** In Android Developer Options, ensure Default USB Configuration is set to 'USB Tethering' or 'File Transfer / MIDI'.
            """.trimIndent(),
            tags = listOf("UEFI", "BIOS", "Boot Key", "Secure Boot", "USB"),
            terminalCommands = listOf("lsblk -f", "efibootmgr -v", "cat /sys/firmware/efi")
        ),
        DocArticle(
            id = "doc-grub-recovery",
            title = "GRUB Rescue & Broken EFI Partition Manual Repair",
            category = "Troubleshooting",
            summary = "Recover from 'error: no such partition' or broken dual-boot bootloaders quickly.",
            contentMarkdown = """
                ### Emergency GRUB Shell Repair
                If booting your target system results in a `grub rescue>` or `grub>` prompt:
                
                #### 1. Identify your Linux partition
                Type `ls` in the prompt to list available disks and partitions:
                `grub rescue> ls`
                Output example: `(hd0) (hd0,gpt1) (hd0,gpt2) (hd0,gpt3)`
                
                #### 2. Probe partition contents
                Inspect each until you find `/boot/grub`:
                `ls (hd0,gpt2)/`
                `ls (hd0,gpt2)/boot/grub`
                
                #### 3. Set root and prefix variables
                Once the root filesystem is found:
                `set root=(hd0,gpt2)`
                `set prefix=(hd0,gpt2)/boot/grub`
                `insmod normal`
                `normal`
                
                #### 4. Reinstall GRUB inside live environment
                Once booted into live desktop or terminal:
                `sudo mount /dev/nvme0n1p2 /mnt`
                `sudo mount /dev/nvme0n1p1 /mnt/boot/efi`
                `sudo grub-install --target=x86_64-efi --efi-directory=/mnt/boot/efi --bootloader-id=GRUB`
                `sudo update-grub`
            """.trimIndent(),
            tags = listOf("GRUB", "Rescue", "EFI", "Dual-Boot", "Linux"),
            terminalCommands = listOf(
                "grub-install --target=x86_64-efi /dev/sda",
                "update-grub",
                "bootctl status"
            )
        ),
        DocArticle(
            id = "doc-rootless-proot",
            title = "Rootless Virtualization: PRoot & Sandboxed Linux Execution",
            category = "Rootless Virtualization",
            summary = "Understanding how PRoot transparently intercepts syscalls without kernel root privileges.",
            contentMarkdown = """
                ### Sandboxed Rootless Deployment Engine
                NexusOS provides isolated Linux execution within Android's strict user application sandbox without needing Magisk, KernelSU, or root privileges.
                
                #### Technical Architecture:
                * **Syscall Interception:** Uses `ptrace` or native ELF interception to emulate `chroot`, `mount`, `mknod`, and user id translation (`uid=0`, `gid=0`).
                * **Alpine Musl Base:** Highly optimized userspace memory footprint (< 15 MB RAM idle).
                * **Virtual Storage Bindings:** Android internal storage directories (`/sdcard`, `app/files`) are mapped seamlessly to `/root` and `/home`.
                * **Networking:** Uses user-mode TCP/IP stack (`slirp4netns` or socket relay) allowing package managers (`apk`, `apt`, `pacman`) to fetch packages through phone Wi-Fi/cellular.
                
                #### Shell Quick Tips:
                * Run `apk update && apk add curl git python3` inside Alpine.
                * Test local web services by binding to `127.0.0.1:8080`.
            """.trimIndent(),
            tags = listOf("PRoot", "Rootless", "Sandbox", "Alpine", "Syscalls"),
            terminalCommands = listOf(
                "apk update && apk upgrade",
                "apk add bash htop curl neofetch",
                "neofetch"
            )
        ),
        DocArticle(
            id = "doc-kernel-panic",
            title = "Fixing Kernel Panic: VFS Unable to Mount Root FS",
            category = "Troubleshooting",
            summary = "Resolving missing storage drivers, UUID mismatches, and initramfs corruption.",
            contentMarkdown = """
                ### Root Cause Analysis:
                This error typically occurs when the Linux kernel boots successfully, but is unable to locate or decrypt the root partition specified by `root=UUID=...`.
                
                #### Common Triggers:
                1. **NVMe / AHCI Driver Missing in Initramfs:** Modern NVMe SSDs require `nvme` and `vmd` modules loaded prior to root mounting.
                2. **Incorrect UUID:** The partition UUID in `/etc/fstab` does not match the actual device UUID after disk cloning.
                3. **Corrupted Initramfs:** An interrupted kernel upgrade left an empty or partial initrd file.
                
                #### Resolution in Live Installer:
                1. Boot into live environment.
                2. Run `blkid` to get actual UUID of the target disk.
                3. Mount partition and verify `/etc/fstab`.
                4. Chroot and regenerate initramfs:
                   `update-initramfs -u -k all` (Debian/Ubuntu)
                   `mkinitcpio -P` (Arch Linux)
                   `dracut --force` (Fedora)
            """.trimIndent(),
            tags = listOf("Kernel Panic", "Initramfs", "NVMe", "UUID", "Fstab"),
            terminalCommands = listOf("blkid -o list", "mkinitcpio -P", "update-initramfs -u -k all")
        ),
        DocArticle(
            id = "doc-custom-iso",
            title = "Building Custom Bootable ISOs: Architecture & Recipes",
            category = "Custom ISO",
            summary = "Structure of an ISO9660 El Torito bootable image and unattended kickstart configuration.",
            contentMarkdown = """
                ### Custom ISO Anatomy
                Bootable ISOs generated by NexusOS combine:
                * **El Torito Boot Catalog:** Allows BIOS/UEFI to execute ISOLINUX or GRUB EFI directly.
                * **SquashFS Compressed RootFS:** Read-only compressed filesystem containing userspace binaries, customized scripts, and pre-installed packages.
                * **Unattended Kickstart / Preseed:** Automates keyboard layout, user credentials, disk partitioning, and pre-installed developer tools without interactive prompts.
                
                #### Offline Distribution:
                The generated ISO can be tested directly within the virtual environment or deployed to target physical machines over USB.
            """.trimIndent(),
            tags = listOf("ISO9660", "El Torito", "SquashFS", "Kickstart", "Automation"),
            terminalCommands = listOf(
                "xorriso -as mkisofs -o custom.iso -b isolinux/isolinux.bin -c isolinux/boot.cat /source",
                "sha256sum custom.iso"
            )
        ),
        DocArticle(
            id = "doc-hardware-drivers",
            title = "Hardware Compatibility: Intel/AMD Wi-Fi & GPU Firmware",
            category = "Hardware & Drivers",
            summary = "Guide to checking Wi-Fi cards, Realtek NICs, and proprietary graphics compatibility.",
            contentMarkdown = """
                ### Hardware Driver Auditing
                Physical deployment requires matching kernel firmware to target hardware:
                * **Intel Wi-Fi (AX200 / AX210 / BE200):** Requires `iwlwifi` firmware. Included in standard kernel firmware packages.
                * **Realtek Ethernet (RTL8125 2.5GbE):** Requires `r8169` or `r8125-dkms` for full throughput.
                * **NVIDIA GPUs (RTX 30/40/50 series):** Open-source `nouveau` boots live desktops, but gaming/compute requires `nvidia-driver` or `nouveau.modeset=0` boot parameter if screen stays black.
                * **Audio Codecs:** Modern laptops use Intel SOF (Sound Open Firmware) or AMD ACP; verify `sof-firmware` is bundled.
            """.trimIndent(),
            tags = listOf("Drivers", "Firmware", "Wi-Fi", "GPU", "NVIDIA"),
            terminalCommands = listOf("lspci -nnk", "dmesg | grep -i firmware", "rfkill list")
        ),
        DocArticle(
            id = "doc-windows-bcd-repair",
            title = "Windows 11/10 Bootloader Rebuild & Offline DISM Servicing",
            category = "Troubleshooting",
            summary = "Resolve 0xc000000e, 0xc0000001, missing BCD, and failed Windows update reboot loops.",
            contentMarkdown = """
                ### Windows Boot Environment Recovery
                When target PC displays 'Your PC couldn't turn on properly' or boots to blue screen:
                
                #### 1. Rebuild BCD and EFI Boot Records:
                * Boot into NexusOS WinPE rescue mode over phone USB.
                * Run `diskpart`, locate volume with FAT32 EFI partition (e.g., Volume 3), and assign letter S: `assign letter=S`.
                * Locate Windows installation volume (e.g., C:).
                * Format damaged BCD store: `bcdedit /export C:\bcdbackup`.
                * Reinstall UEFI boot code: `bcdboot C:\Windows /s S: /f UEFI /v`.
                
                #### 2. Revert Broken Windows Update Loops:
                `dism /image:C:\ /cleanup-image /revertpendingactions`
                `sfc /scannow /offbootdir=C:\ /offwindir=C:\Windows`
            """.trimIndent(),
            tags = listOf("Windows", "BCD", "DISM", "BSOD", "WinPE", "EFI"),
            terminalCommands = listOf(
                "bcdboot C:\\Windows /s S: /f UEFI",
                "bootrec /rebuildbcd",
                "dism /image:C:\\ /cleanup-image /revertpendingactions"
            )
        ),
        DocArticle(
            id = "doc-apple-apfs-repair",
            title = "Apple macOS APFS Recovery & DFU Firmware Restore",
            category = "Troubleshooting",
            summary = "Fix flashing folder (?), unblessed boot containers, and Apple Silicon DFU recovery.",
            contentMarkdown = """
                ### Apple APFS & Firmware Rescue
                When Intel or Apple Silicon Macs fail to boot into macOS:
                
                #### 1. APFS Filesystem & Sealed System Volume (SSV):
                * Connect Moto G and boot Mac holding **Option ⌥** (Intel) or **Power** (Apple Silicon).
                * Verify APFS container: `/sbin/fsck_apfs -y /dev/disk1s1`.
                * If root volume failed cryptographic seal verification, list local snapshots:
                  `diskutil apfs listSnapshots /dev/disk1s1`
                * Roll back to previous verified Apple signed snapshot.
                
                #### 2. Re-bless Boot Loader:
                `bless --mount /Volumes/Macintosh\ HD --setBoot --nextonly`
                
                #### 3. Apple Silicon DFU Restore:
                Connect phone to Mac's DFU port with USB-C cable and stream signed IPSW recovery payload.
            """.trimIndent(),
            tags = listOf("Apple", "macOS", "APFS", "DFU", "Apple Silicon", "Bless"),
            terminalCommands = listOf(
                "fsck_apfs -y -o /dev/disk1s1",
                "bless --mount /Volumes/Macintosh\\ HD --setBoot",
                "diskutil apfs listSnapshots /dev/disk1s1"
            )
        ),
        DocArticle(
            id = "doc-igel-os-repair",
            title = "IGEL OS Thin Client Firmware Flash & UMS Recovery",
            category = "Troubleshooting",
            summary = "Reinstall corrupted IGEL OS endpoints and resync expired UMS SSL certificates.",
            contentMarkdown = """
                ### Enterprise IGEL Thin Client Recovery
                When IGEL endpoints fail during boot or lose connection with the Universal Management Suite (UMS):
                
                #### 1. Factory Reset / Clean Re-flash:
                * Boot endpoint from NexusOS USB installer (F12 or F10 boot menu).
                * Execute automated IGEL silent recovery: `igel_recovery_tool --format-system`.
                * Re-partition flash memory and install official signed IGEL OS firmware image.
                
                #### 2. Universal Management Suite (UMS) Certificate Resync:
                * Expired root certificates prevent endpoint communication with UMS server.
                * Inject updated root CA certificate into `/wfs/ca-certs/`.
                * Restart IGEL agent daemon: `systemctl restart igel-ums-agent`.
            """.trimIndent(),
            tags = listOf("IGEL", "Thin Client", "UMS", "Enterprise", "Firmware"),
            terminalCommands = listOf(
                "igel_recovery_tool --format-system",
                "systemctl restart igel-ums-agent",
                "wfs_cert_import"
            )
        ),
        DocArticle(
            id = "doc-unknown-systems-repair",
            title = "Recovering Unknown, Custom, and Embedded Partition Tables",
            category = "Troubleshooting",
            summary = "Deep raw disk sector analysis, TestDisk GPT reconstruction, and UEFI fallbacks.",
            contentMarkdown = """
                ### Unknown / Proprietary System Diagnostics
                For proprietary industrial systems, BSD, Solaris, FreeDOS, or custom real-time OS (RTOS):
                
                #### 1. Reconstruct Destroyed GPT / MBR:
                * When partition tables show 0 bytes or RAW unallocated space:
                * Run `testdisk /cmd /dev/sda analyze` to locate orphaned superblocks.
                * Backup cylinder sectors: `dd if=/dev/sda of=raw_mbr_backup.bin bs=512 count=1`.
                * Restore secondary backup GPT header from end of drive: `gdisk /dev/sda` -> `r` (recovery) -> `d` (use backup GPT).
                
                #### 2. Universal UEFI Fallback Loader:
                Inject `\EFI\BOOT\BOOTX64.EFI` and `BOOTAA64.EFI` to ensure standard BIOS auto-detection.
            """.trimIndent(),
            tags = listOf("Unknown OS", "TestDisk", "GPT", "MBR", "Hex Doctor", "Embedded"),
            terminalCommands = listOf(
                "testdisk /cmd /dev/sda analyze",
                "gdisk -l /dev/sda",
                "hexdump -C -n 512 /dev/sda"
            )
        )
    )
}
