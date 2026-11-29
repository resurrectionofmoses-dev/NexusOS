package com.example.model

data class DistroInfo(
    val id: String,
    val name: String,
    val version: String,
    val tagLine: String,
    val architectures: List<String>,
    val approxSizeBytes: Long,
    val downloadUrl: String,
    val sha256Checksum: String,
    val category: String, // "General", "Security", "Lightweight", "Privacy", "Development"
    val defaultPackages: List<String>,
    val supportsRootlessVm: Boolean = true,
    val supportsUsbBoot: Boolean = true
)

object DistroCatalog {
    val DISTROS = listOf(
        DistroInfo(
            id = "alpine-linux",
            name = "Alpine Linux",
            version = "3.20.0 Extended",
            tagLine = "Ultra-lightweight, musl and BusyBox-based security-oriented Linux",
            architectures = listOf("x86_64", "aarch64", "armhf", "riscv64"),
            approxSizeBytes = 850L * 1024 * 1024,
            downloadUrl = "https://dl-cdn.alpinelinux.org/alpine/v3.20/releases/x86_64/alpine-extended-3.20.0-x86_64.iso",
            sha256Checksum = "e2b1f8c37d890145a5d429f9e2b1a8d56b02fa88390b1e4c77609a1f28b4c2e1",
            category = "Lightweight",
            defaultPackages = listOf("busybox", "apk-tools", "musl", "openrc", "eudev")
        ),
        DistroInfo(
            id = "ubuntu-server",
            name = "Ubuntu 24.04 LTS",
            version = "24.04 Noble Numbat",
            tagLine = "Enterprise-grade LTS Linux distribution for workstations and servers",
            architectures = listOf("x86_64", "aarch64"),
            approxSizeBytes = 2600L * 1024 * 1024,
            downloadUrl = "https://releases.ubuntu.com/24.04/ubuntu-24.04-live-server-amd64.iso",
            sha256Checksum = "8762f7e74e4d64d72f4f8f50f782e4b141574fa72d154f338212f861b0f83382",
            category = "General",
            defaultPackages = listOf("systemd", "cloud-init", "apt", "openssh-server", "netplan")
        ),
        DistroInfo(
            id = "arch-linux",
            name = "Arch Linux",
            version = "2025.04 Rolling",
            tagLine = "Bleeding-edge, minimalist rolling-release distribution with Pacman",
            architectures = listOf("x86_64"),
            approxSizeBytes = 1100L * 1024 * 1024,
            downloadUrl = "https://geo.mirror.pkgbuild.com/iso/latest/archlinux-x86_64.iso",
            sha256Checksum = "4c5b3671f654b1a37c09f3d9aa32057d1588631bc2a44bb4e339e144a9918239",
            category = "Development",
            defaultPackages = listOf("pacman", "linux-firmware", "systemd", "iptables", "zsh")
        ),
        DistroInfo(
            id = "debian-bookworm",
            name = "Debian 12",
            version = "12.5 Bookworm Netinst",
            tagLine = "The universal operating system renowned for rock-solid stability",
            architectures = listOf("x86_64", "aarch64", "armhf", "riscv64"),
            approxSizeBytes = 650L * 1024 * 1024,
            downloadUrl = "https://cdimage.debian.org/debian-cd/current/amd64/iso-cd/debian-12.5.0-amd64-netinst.iso",
            sha256Checksum = "6d82ea8110b1067b8a7c29e46a7820ebfaefcb6f1947bca8f1df4df0d3e528f1",
            category = "General",
            defaultPackages = listOf("dpkg", "apt", "coreutils", "systemd", "util-linux")
        ),
        DistroInfo(
            id = "kali-linux",
            name = "Kali Linux",
            version = "2025.1 Live",
            tagLine = "Advanced penetration testing and ethical security assessment OS",
            architectures = listOf("x86_64", "aarch64"),
            approxSizeBytes = 3800L * 1024 * 1024,
            downloadUrl = "https://cdimage.kali.org/kali-2025.1/kali-linux-2025.1-live-amd64.iso",
            sha256Checksum = "a9484b9c1d34c25f778901be8c2810ff456e30b91df6395bcf799011ea347910",
            category = "Security",
            defaultPackages = listOf("nmap", "wireshark", "metasploit-framework", "aircrack-ng", "john")
        ),
        DistroInfo(
            id = "tails-os",
            name = "Tails OS",
            version = "6.2 Amnesic",
            tagLine = "Privacy-focused live OS preserving privacy and anonymity via Tor",
            architectures = listOf("x86_64"),
            approxSizeBytes = 1350L * 1024 * 1024,
            downloadUrl = "https://download.tails.net/tails/stable/tails-amd64-6.2/tails-amd64-6.2.img",
            sha256Checksum = "73d4e0e560d26881261cbca098d5a1bc1b43928eb2adcfd193d5673059ef3012",
            category = "Privacy",
            defaultPackages = listOf("tor", "torbrowser-launcher", "keepassxc", "gnupg", "onionshare")
        ),
        DistroInfo(
            id = "fedora-workstation",
            name = "Fedora 40",
            version = "40 Workstation",
            tagLine = "Innovative, polished developer OS with cutting-edge GNOME desktop",
            architectures = listOf("x86_64", "aarch64"),
            approxSizeBytes = 2200L * 1024 * 1024,
            downloadUrl = "https://download.fedoraproject.org/pub/fedora/linux/releases/40/Workstation/x86_64/iso/Fedora-Workstation-Live-x86_64-40-1.14.iso",
            sha256Checksum = "9e5c7a213904ddc2ea98ff48203c94f58c4fbe29a7372cf5f84d468165b6f387",
            category = "Development",
            defaultPackages = listOf("dnf", "gnome-shell", "flatpak", "pipewire", "wayland")
        ),
        DistroInfo(
            id = "nixos-minimal",
            name = "NixOS",
            version = "24.05 Minimal",
            tagLine = "Purely functional Linux OS with reproducible declarative builds",
            architectures = listOf("x86_64", "aarch64"),
            approxSizeBytes = 980L * 1024 * 1024,
            downloadUrl = "https://channels.nixos.org/nixos-24.05/latest-nixos-minimal-x86_64-linux.iso",
            sha256Checksum = "b3287f394628d6c4e09f58ea9cc594ad47be6632f534fa8ec53e5e407153b054",
            category = "Development",
            defaultPackages = listOf("nix", "nixpkgs", "systemd", "bash", "iproute2")
        )
    )
}
