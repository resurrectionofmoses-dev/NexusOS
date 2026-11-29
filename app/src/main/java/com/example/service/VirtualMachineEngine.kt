package com.example.service

import com.example.model.SnapshotRecord
import com.example.model.VirtualGuestState
import com.example.model.VmStatus
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.MessageDigest
import java.util.UUID

class VirtualMachineEngine(
    private val onAuditLog: (category: String, action: String, details: String, status: String) -> Unit
) {
    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())

    private val _availableVms = MutableStateFlow(
        listOf(
            VirtualGuestState(
                id = "vm-alpine-default",
                name = "Alpine Musl Core",
                distro = "Alpine Linux 3.20 Extended",
                architecture = "aarch64",
                status = VmStatus.RUNNING,
                uptimeSeconds = 342L,
                allocatedRamMb = 1024,
                cpuCores = 4,
                diskUsedMb = 240,
                ipAddress = "172.16.42.2",
                openPorts = listOf(22, 8080)
            ),
            VirtualGuestState(
                id = "vm-debian-minimal",
                name = "Debian Bookworm Sandboxed",
                distro = "Debian 12 Netinst",
                architecture = "aarch64",
                status = VmStatus.STOPPED,
                uptimeSeconds = 0L,
                allocatedRamMb = 2048,
                cpuCores = 4,
                diskUsedMb = 680,
                ipAddress = "172.16.42.3",
                openPorts = listOf(22)
            ),
            VirtualGuestState(
                id = "vm-arch-arm",
                name = "Arch Linux Rolling",
                distro = "Arch Linux ARM",
                architecture = "aarch64",
                status = VmStatus.STOPPED,
                uptimeSeconds = 0L,
                allocatedRamMb = 2048,
                cpuCores = 6,
                diskUsedMb = 940,
                ipAddress = "172.16.42.4",
                openPorts = listOf(22, 9090)
            )
        )
    )
    val availableVms: StateFlow<List<VirtualGuestState>> = _availableVms.asStateFlow()

    private val _selectedVmId = MutableStateFlow("vm-alpine-default")
    val selectedVmId: StateFlow<String> = _selectedVmId.asStateFlow()

    private val _terminalLines = MutableStateFlow(
        listOf(
            "[NEXUS-VIRT] Initializing rootless PRoot userspace hypervisor v4.2.1...",
            "[NEXUS-VIRT] Binding virtual filesystem: /proc, /sys, /dev, /system",
            "[NEXUS-VIRT] Memory limit locked: 1024 MB RAM, 4 vCPU threads active",
            "[NEXUS-VIRT] Guest rootfs mounted at /data/user/0/nexus.os/rootfs_alpine",
            "[NEXUS-VIRT] Network interface tap0 bridged: 172.16.42.2/24",
            "Welcome to Alpine Linux 3.20 (PRoot Rootless Deployment)!",
            "Kernel: 6.6.21-nexus-arm64 #1 SMP PREEMPT Fri Oct 16 2026",
            "Type 'help', 'neofetch', 'apk update', or 'htop' to get started.",
            "localhost:~# "
        )
    )
    val terminalLines: StateFlow<List<String>> = _terminalLines.asStateFlow()

    init {
        // Start uptime tracker coroutine
        scope.launch {
            while (isActive) {
                delay(1000)
                _availableVms.value = _availableVms.value.map { vm ->
                    if (vm.status == VmStatus.RUNNING) {
                        vm.copy(uptimeSeconds = vm.uptimeSeconds + 1)
                    } else vm
                }
            }
        }
    }

    fun selectVm(id: String) {
        _selectedVmId.value = id
        val vm = _availableVms.value.find { it.id == id }
        appendTerminalLine("\n[SYSTEM] Switched console focus to: ${vm?.name ?: id}")
        appendTerminalLine("${vm?.name?.lowercase()?.replace(" ", "-")}# ")
    }

    fun toggleVmPower(id: String) {
        _availableVms.value = _availableVms.value.map { vm ->
            if (vm.id == id) {
                val newStatus = if (vm.status == VmStatus.RUNNING) VmStatus.STOPPED else VmStatus.RUNNING
                val action = if (newStatus == VmStatus.RUNNING) "BOOT_VM" else "SHUTDOWN_VM"
                onAuditLog(
                    "VIRTUALIZATION",
                    action,
                    "Virtual environment ${vm.name} transitioned to $newStatus",
                    "SUCCESS"
                )
                appendTerminalLine("\n[NEXUS-VIRT] VM '${vm.name}' is now $newStatus.")
                vm.copy(status = newStatus, uptimeSeconds = if (newStatus == VmStatus.RUNNING) 1L else 0L)
            } else vm
        }
    }

    fun pauseVm(id: String) {
        _availableVms.value = _availableVms.value.map { vm ->
            if (vm.id == id) {
                val newStatus = if (vm.status == VmStatus.PAUSED) VmStatus.RUNNING else VmStatus.PAUSED
                appendTerminalLine("\n[NEXUS-VIRT] VM '${vm.name}' is now $newStatus.")
                vm.copy(status = newStatus)
            } else vm
        }
    }

    fun executeCommand(commandStr: String) {
        val trimmed = commandStr.trim()
        if (trimmed.isEmpty()) return

        val currentVm = _availableVms.value.find { it.id == _selectedVmId.value }
        val prompt = "${currentVm?.name?.take(6)?.lowercase() ?: "root"}@nexus:~# $trimmed"
        appendTerminalLine(prompt)

        scope.launch {
            delay(120) // Realistic interactive delay
            val output = processCommand(trimmed, currentVm)
            appendTerminalLine(output)
            appendTerminalLine("${currentVm?.name?.take(6)?.lowercase() ?: "root"}@nexus:~# ")
        }
    }

    private fun processCommand(cmd: String, vm: VirtualGuestState?): String {
        val parts = cmd.split("\\s+".toRegex())
        val root = parts.firstOrNull()?.lowercase() ?: ""

        return when (root) {
            "help" -> """
                NexusOS Rootless Shell Commands:
                  help               - Display this command manual
                  neofetch           - Display distribution ASCII banner & hardware specs
                  uname -a           - Print kernel system architecture and release
                  apk [args]         - Alpine package manager (e.g. apk update, apk add git)
                  apt [args]         - Debian package manager (e.g. apt update, apt install)
                  pacman [args]      - Arch package manager (e.g. pacman -Syu)
                  htop / top / ps    - List live container processes and CPU consumption
                  df -h              - Show virtualized filesystem disk usage
                  free -m            - Display allocated RAM memory utilization
                  ip a / ifconfig    - Print virtual interface and bridge IP configuration
                  cat /etc/os-release- View OS release metadata
                  clear              - Wipe console buffer
                  snapshot create    - Take instant VM state snapshot
            """.trimIndent()

            "clear" -> {
                _terminalLines.value = emptyList()
                ""
            }

            "neofetch" -> """
                       -`                    root@nexus-device
                      .o+`                   -----------------
                     `ooo/                   OS: ${vm?.distro ?: "Alpine Linux 3.20"} aarch64
                    `+oooo:                  Host: Motorola Moto G (2025)
                   `+oooooo:                 Kernel: 6.6.21-nexus-arm64
                   -+oooooo+:                Uptime: ${vm?.uptimeSeconds ?: 0}s
                 `/:-:++oooo+:               Packages: 248 (apk)
                `/++++/+++++++:              Shell: ash / bash 5.2.26
               `/++++++++++++++:             Terminal: NexusOS VT100
              `/+++ooooooooooooo/`           CPU: Qualcomm Kryo Octa-Core (8) @ 2.40GHz
             ./ooosssso++osssssso+`          GPU: Adreno 619 / Mesa 24.1
            .oossssso-````/ossssss+`         Memory: ${vm?.allocatedRamMb ?: 1024}MiB / 8192MiB
           -osssssso.      :ssssssso.        Security: Hardware Keystore E2EE Active
            """.trimIndent()

            "uname" -> "Linux nexus-alpine 6.6.21-nexus-arm64 #1 SMP PREEMPT Fri Oct 16 15:22:24 UTC 2026 aarch64 GNU/Linux"

            "apk" -> {
                if (parts.size > 1 && parts[1] == "update") {
                    """
                    fetch https://dl-cdn.alpinelinux.org/alpine/v3.20/main/aarch64/APKINDEX.tar.gz
                    fetch https://dl-cdn.alpinelinux.org/alpine/v3.20/community/aarch64/APKINDEX.tar.gz
                    v3.20.0-142-g7419e5c [https://dl-cdn.alpinelinux.org/alpine/v3.20/main]
                    v3.20.0-139-g4588df2 [https://dl-cdn.alpinelinux.org/alpine/v3.20/community]
                    OK: 18402 distinct packages available
                    """.trimIndent()
                } else if (parts.size > 2 && parts[1] == "add") {
                    val pkg = parts[2]
                    """
                    (1/2) Installing $pkg (1.4.2-r0)
                    (2/2) Installing $pkg-doc (1.4.2-r0)
                    Executing busybox-1.36.1-r15.trigger
                    OK: ${vm?.diskUsedMb?.plus(18) ?: 258} MiB in 252 packages
                    """.trimIndent()
                } else {
                    "Alpine Package Keeper v2.14.0 - Usage: apk [update|add|del|search|info]"
                }
            }

            "apt" -> {
                """
                Hit:1 http://deb.debian.org/debian bookworm InRelease
                Get:2 http://security.debian.org/debian-security bookworm-security InRelease [48.0 kB]
                Fetched 48.0 kB in 1s (42.5 kB/s)
                Reading package lists... Done
                All packages are up to date.
                """.trimIndent()
            }

            "pacman" -> {
                """
                :: Synchronizing package databases...
                 core [######################] 100%  148.2 KiB   1.8 MiB/s
                 extra [#####################] 100%    8.4 MiB  12.4 MiB/s
                :: Starting full system upgrade...
                 there is nothing to do
                """.trimIndent()
            }

            "ps", "top", "htop" -> """
                PID  USER     PR  NI    VIRT    RES    SHR S  %CPU  %MEM     TIME+ COMMAND
                  1  root     20   0   12.4m   4.2m   2.1m S   0.2   0.4   0:02.14 /sbin/init
                 42  root     20   0   28.1m   8.6m   4.4m S   1.8   0.8   0:08.40 proot-engine
                 98  root     20   0   14.8m   5.1m   3.2m S   0.0   0.5   0:00.82 /usr/sbin/sshd -D
                142  root     20   0   48.2m  18.4m   9.8m S   2.4   1.8   0:14.30 python3 -m http.server 8080
                210  root     20   0   11.2m   3.4m   1.8m R   0.4   0.3   0:00.05 htop
            """.trimIndent()

            "df" -> """
                Filesystem           1K-blocks      Used Available Use% Mounted on
                /dev/rootfs            4194304    245760   3948544   6% /
                devtmpfs               4096000         0   4096000   0% /dev
                tmpfs                  4096000       420   4095580   1% /dev/shm
                /mnt/internal_sd      67108864  18432000  48676864  28% /root/storage
            """.trimIndent()

            "free" -> """
                           total        used        free      shared  buff/cache   available
                Mem:        1024         248         684          12          92         776
                Swap:       2048           0        2048
            """.trimIndent()

            "ip", "ifconfig" -> """
                1: lo: <LOOPBACK,UP,LOWER_UP> mtu 65536 qdisc noqueue state UNKNOWN group default
                    link/loopback 00:00:00:00:00:00 brd 00:00:00:00:00:00
                    inet 127.0.0.1/8 scope host lo
                2: tap0: <BROADCAST,MULTICAST,UP,LOWER_UP> mtu 1500 qdisc pfifo_fast state UP
                    link/ether 52:54:00:12:34:56 brd ff:ff:ff:ff:ff:ff
                    inet ${vm?.ipAddress ?: "172.16.42.2"}/24 brd 172.16.42.255 scope global tap0
            """.trimIndent()

            "cat" -> {
                if (cmd.contains("os-release")) {
                    """
                    NAME="${vm?.distro ?: "Alpine Linux"}"
                    ID=${vm?.name?.take(6)?.lowercase() ?: "alpine"}
                    VERSION_ID="3.20.0"
                    PRETTY_NAME="${vm?.distro ?: "Alpine Linux v3.20"}"
                    HOME_URL="https://alpinelinux.org/"
                    BUG_REPORT_URL="https://gitlab.alpinelinux.org/alpine/aports/-/issues"
                    """.trimIndent()
                } else {
                    "File not found: ${parts.getOrNull(1) ?: ""}"
                }
            }

            else -> "sh: command not found: $root (type 'help' for built-in tools)"
        }
    }

    private fun appendTerminalLine(line: String) {
        val current = _terminalLines.value.toMutableList()
        current.add(line)
        if (current.size > 250) {
            _terminalLines.value = current.takeLast(200)
        } else {
            _terminalLines.value = current
        }
    }

    fun createSnapshot(name: String, description: String): SnapshotRecord {
        val currentVm = _availableVms.value.find { it.id == _selectedVmId.value }
            ?: _availableVms.value.first()
        val id = "snap-" + UUID.randomUUID().toString().take(8)
        val hash = generateMockSha256(name + System.currentTimeMillis())

        val snapshot = SnapshotRecord(
            id = id,
            vmId = currentVm.id,
            vmName = currentVm.name,
            name = name.ifEmpty { "Snapshot-${System.currentTimeMillis() % 10000}" },
            description = description.ifEmpty { "Automated recovery point for ${currentVm.name}" },
            timestamp = System.currentTimeMillis(),
            sizeMb = currentVm.diskUsedMb,
            baseDistro = currentVm.distro,
            checksum = hash,
            status = "ACTIVE"
        )

        onAuditLog(
            "VIRTUALIZATION",
            "CREATE_SNAPSHOT",
            "Created snapshot '${snapshot.name}' (${snapshot.sizeMb}MB) for ${currentVm.name} with hash ${hash.take(12)}...",
            "SUCCESS"
        )
        appendTerminalLine("\n[SNAPSHOT] Saved VM disk checkpoint: ${snapshot.name} (SHA-256: ${hash.take(8)}...)")
        return snapshot
    }

    fun restoreSnapshot(snapshot: SnapshotRecord) {
        onAuditLog(
            "VIRTUALIZATION",
            "RESTORE_SNAPSHOT",
            "Restored VM state to checkpoint '${snapshot.name}' (${snapshot.baseDistro})",
            "SUCCESS"
        )
        appendTerminalLine("\n[SNAPSHOT] Restoring filesystem state to '${snapshot.name}'...")
        appendTerminalLine("[SNAPSHOT] Checksum verified: ${snapshot.checksum.take(16)}... OK")
        appendTerminalLine("[SNAPSHOT] Filesystem synchronized successfully.")
    }

    private fun generateMockSha256(seed: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val bytes = digest.digest(seed.toByteArray())
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
