package com.example.domain.model

enum class TerminalShellProfile(val label: String, val promptTag: String) {
    BASH("Bash", "u0_a1@infinity:~$"),
    ZSH("Zsh", "infinity%"),
    FISH("Fish", "infinity ~>"),
    NIX_SHELL("Nix-Shell", "[nix-shell:/nix/store]$"),
    SHIZUKU_RISH("Shizuku rish", "shell@shizuku:/ $"),
    TALLER_OTG("Taller OTG", "taller@usb-otg:~$")
}

data class TerminalTabSession(
    val id: String,
    val title: String,
    val profile: TerminalShellProfile,
    val workingDir: String,
    val lines: List<String>,
    val history: List<String> = emptyList(),
    val envVars: Map<String, String> = emptyMap()
)

data class ShizukuBridgeStatus(
    val isAppInstalled: Boolean,
    val isAdbDebugActive: Boolean,
    val isRishProvisioned: Boolean,
    val binderPingOk: Boolean,
    val statusSummary: String
)

data class TerminalPackageSpec(
    val id: String,
    val commandName: String,
    val category: String,
    val description: String,
    val installCmd: String
)

object TerminalCatalog {
    val quickKeysRow1 = listOf("ESC", "/", "-", "HOME", "UP", "END", "PGUP", "|", "~")
    val quickKeysRow2 = listOf("CTRL", "ALT", "TAB", "DOWN", "LEFT", "RIGHT", "PGDN", "&&")

    val basicCliPackages = listOf(
        "python", "python2", "fish", "ruby", "git", "php", "perl", "bash", "clang", "nano",
        "w3m", "figlet", "cowsay", "curl", "tar", "zip", "unzip", "wget", "wcalc", "bmon",
        "golang", "openssl", "cmatrix", "openssh", "toilet", "sl", "vim", "zsh", "fortune"
    )

    val installCatalog: List<TerminalPackageSpec> = listOf(
        // Paquete Básico
        TerminalPackageSpec(
            id = "pkg_basic_bundle",
            commandName = "Paquete Básico Completo (29 CLI)",
            category = "Paquete Básico",
            description = "python, fish, zsh, bash, git, clang, vim, nano, curl, wget, openssh, openssl, tar, zip, golang, ruby, php, perl, bmon...",
            installCmd = "pkg update -y && pkg upgrade -y && pkg install -y " + basicCliPackages.joinToString(" ")
        ),
        // Nix-on-Droid
        TerminalPackageSpec("nix_core", "nix / nix-shell / nix develop", "Nix-on-Droid", "Entornos declarativos reproducibles con Flakes en /nix/store", "nix-env -iA nixpkgs.nixFlakes"),
        TerminalPackageSpec("nix_arm64_cache", "cachix-arm64 & nixpkgs-unstable", "Nix-on-Droid", "Cachés binarias ARM64 y canal nixpkgs", "nix profile install nixpkgs#cachix"),
        // Toolchains C/C++ & Lenguajes
        TerminalPackageSpec("cpp_toolchain", "clang, gcc, cmake, make, ninja, gdb, lldb, binutils", "Toolchain C/C++", "Compilación y depuración nativa ARM64/NDK", "pkg install -y clang gcc cmake make ninja gdb lldb binutils"),
        TerminalPackageSpec("cpp_libs", "openssl, libcurl, libusb, zlib, sqlite3, libxml2, boost, eigen", "Toolchain C/C++", "Librerías de sistema y criptografía C/C++", "pkg install -y openssl libcurl libusb zlib sqlite libxml2 libffi ncurses boost eigen"),
        TerminalPackageSpec("jvm_multi", "d8, aapt2, apksigner, nodejs, rust, lua", "Lenguajes", "Compilación Android DEX y runtimes Node/Rust/Lua", "pkg install -y aapt2 apksigner d8 nodejs rust lua"),
        // Binarios Taller Móvil
        TerminalPackageSpec("taller_usb_bins", "adb, fastboot, edl, mtkclient, heimdall, spd_dump", "Taller Móvil", "Binarios de servicio OTG multi-chipset", "pkg install -y android-tools edl mtkclient heimdall spd_dump"),
        TerminalPackageSpec("taller_img_bins", "lpunpack, lpmake, simg2img, mkbootimg, avbtool, payload-dumper", "Taller Móvil", "Manipulación de particiones super/boot/vbmeta/OTA", "pkg install -y lpunpack lpmake simg2img mkbootimg avbtool payload-dumper"),
        // Asistentes CLI y SDKs
        TerminalPackageSpec("ai_clis", "agy (Antigravity), codex, claude, copilot, gemini", "Asistentes CLI & API", "Clientes CLI de agentes de código y orquestación", "npm i -g agy codex claude-code copilot-cli gemini-cli"),
        TerminalPackageSpec("api_sdks", "httpie, jq, yq, openai, google-genai, anthropic, httpx", "Asistentes CLI & API", "Herramientas JSON/YAML/HTTP y SDKs Python", "pkg install -y httpie jq yq && pip install openai google-genai anthropic requests httpx"),
        // Office / PowerPoint CLI
        TerminalPackageSpec("office_cli", "python-pptx, python-docx, openpyxl, pandoc, qpdf", "Documentos & PPTX", "Generación real de .pptx/.docx/.xlsx/.pdf por consola", "pip install python-pptx python-docx openpyxl && pkg install -y pandoc qpdf"),
        // Utilidades Pasivas y Contenedores
        TerminalPackageSpec("passive_diag", "whois, exiftool, luhn-check, pdf-meta, alpine-rootfs, qemu", "Utilidades & Sandbox", "Diagnóstico pasivo DNS/EXIF, validador Luhn, Alpine y QEMU", "pkg install -y whois exiftool proot-distro qemu-system-x86_64")
    )
}
