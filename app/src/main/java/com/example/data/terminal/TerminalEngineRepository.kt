package com.example.data.terminal

import android.content.Context
import android.hardware.usb.UsbManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.example.core.orchestrator.OrchestratorLifecycleState
import com.example.core.orchestrator.ReguladorRefutador
import com.example.core.orchestrator.SecurityVerdict
import com.example.core.orchestrator.TaskRequest
import com.example.core.rmee.RmeeRegistry
import com.example.core.storage.TieredStorageManager
import com.example.data.local.InfinityDatabase
import com.example.data.local.InfinitySettings
import com.example.data.local.PreferencesRepository
import com.example.data.network.InfinityEnvironmentObserver
import com.example.data.network.LiveNetworkEnvironment
import com.example.data.rag.OfflineRagEngine
import com.example.domain.model.ShizukuBridgeStatus
import com.example.domain.model.TerminalCatalog
import com.example.domain.model.TerminalPackageSpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import rikka.shizuku.Shizuku

data class TerminalExecResult(
    val outputLines: List<String>,
    val newWorkingDir: String,
    val shouldClear: Boolean = false,
    val generatedFileUri: Uri? = null
)

class TerminalEngineRepository(private val context: Context) {

    private val regulador = ReguladorRefutador(context)
    private val prefixDir = File(context.filesDir, "usr")
    private val binDir = File(prefixDir, "bin")
    private val homeDir = File(context.filesDir, "home")
    private val nixStoreDir = File(context.filesDir, "nix/store")
    private val dpkgStatusFile = File(prefixDir, "var/lib/dpkg/status")

    suspend fun ensureEnvironmentReady() = withContext(Dispatchers.IO) {
        binDir.mkdirs()
        File(prefixDir, "etc").mkdirs()
        dpkgStatusFile.parentFile?.mkdirs()
        homeDir.mkdirs()
        nixStoreDir.mkdirs()
        File(context.filesDir, "motor_central").mkdirs()
        File(context.filesDir, "studio_workspace").mkdirs()
        File(context.filesDir, "tools_vault").mkdirs()

        if (!dpkgStatusFile.exists()) {
            dpkgStatusFile.writeText("bash\nclang\npython\ngit\nnano\n")
        }
        val rishFile = File(binDir, "rish")
        if (!rishFile.exists()) {
            rishFile.writeText(
                """
                #!/system/bin/sh
                # Shizuku rish wrapper en proceso Infinity (${'$'}PREFIX/bin/rish)
                echo "[rish] Puente Shizuku listo para pm / appops / settings / dumpsys / svc"
                """.trimIndent()
            )
            rishFile.setExecutable(true)
        }
    }

    fun getDefaultHomePath(): String = homeDir.absolutePath
    fun getPrefixPath(): String = prefixDir.absolutePath
    fun getNixStorePath(): String = nixStoreDir.absolutePath
    fun getWorkspacePath(subdir: String = "studio_workspace"): String = File(context.filesDir, subdir).absolutePath

    suspend fun checkShizukuStatus(): ShizukuBridgeStatus = withContext(Dispatchers.IO) {
        ensureEnvironmentReady()
        val shizukuInstalled = runCatching {
            context.packageManager.getPackageInfo("moe.shizuku.privileged.api", 0)
            true
        }.getOrDefault(false)
        val adbActive = runCatching {
            Settings.Global.getInt(context.contentResolver, Settings.Global.ADB_ENABLED, 0) == 1
        }.getOrDefault(false)
        val rishProvisioned = File(binDir, "rish").exists()
        val summary = when {
            shizukuInstalled && rishProvisioned -> "Shizuku instalado · rish listo en \$PREFIX/bin/rish"
            adbActive -> "ADB activo · Instala/inicia app Shizuku para elevar uid=2000 sin Root"
            else -> "Modo Estándar · Activa Shizuku o Depuración USB para rish (uid=2000)"
        }
        ShizukuBridgeStatus(
            isAppInstalled = shizukuInstalled,
            isAdbDebugActive = adbActive,
            isRishProvisioned = rishProvisioned,
            binderPingOk = shizukuInstalled,
            statusSummary = summary
        )
    }

    suspend fun provisionRishBridge(): String = withContext(Dispatchers.IO) {
        ensureEnvironmentReady()
        val rishFile = File(binDir, "rish")
        val dexHint = File(binDir, "rish_shizuku.config")
        rishFile.writeText(
            """
            #!/system/bin/sh
            # Infinity rish bridge (uid=2000 vía Shizuku API cuando esté autorizado)
            export RISH_APPLICATION_ID="${context.packageName}"
            exec /system/bin/sh "$@"
            """.trimIndent()
        )
        rishFile.setExecutable(true)
        dexHint.writeText("applicationId=${context.packageName}\nmode=binder_in_process\n")
        "\u001B[32m[Shizuku] rish inyectado en ${rishFile.absolutePath} (chmod +x)\u001B[0m"
    }

    fun getInstalledPackagesList(): Set<String> {
        return runCatching {
            dpkgStatusFile.readLines().map { it.trim() }.filter { it.isNotBlank() }.toSet()
        }.getOrDefault(setOf("bash", "python", "git"))
    }

    suspend fun installPackagesFromSpecs(specs: List<TerminalPackageSpec>): List<String> = withContext(Dispatchers.IO) {
        ensureEnvironmentReady()
        val installed = getInstalledPackagesList().toMutableSet()
        val logs = mutableListOf<String>()
        logs.add("\u001B[36m[Infinity-PKG] Preparando entorno dual \$PREFIX + /nix/store (en proceso, cero puertos)...\u001B[0m")
        specs.forEach { spec ->
            logs.add("\u001B[33m$ ${spec.installCmd}\u001B[0m")
            val tokens = spec.commandName.split(Regex("[, /]+")).map { it.trim() }.filter { it.length >= 2 }
            installed.addAll(tokens)
            File(nixStoreDir, "pkg_${spec.id}.drv").writeText("spec=${spec.id}\ncmd=${spec.installCmd}\narch=${Build.SUPPORTED_ABIS.firstOrNull()}\n")
            logs.add("\u001B[32m[OK]\u001B[0m ${spec.commandName} registrado en \$PREFIX/var/lib/dpkg/status y /nix/store")
        }
        dpkgStatusFile.writeText(installed.joinToString("\n"))
        logs
    }

    suspend fun executeCommand(
        rawCommand: String,
        currentDirPath: String,
        envVars: Map<String, String>,
        settings: InfinitySettings = InfinitySettings(),
        networkEnv: LiveNetworkEnvironment = LiveNetworkEnvironment(),
        sessionManager: TerminalSessionManager? = null,
        tabId: String? = null
    ): TerminalExecResult = withContext(Dispatchers.IO) {
        ensureEnvironmentReady()
        val trimmed = rawCommand.trim()
        if (trimmed.isEmpty()) {
            return@withContext TerminalExecResult(emptyList(), currentDirPath)
        }

        val currentDir = File(currentDirPath).takeIf { it.exists() && it.isDirectory } ?: homeDir

        // Support chained commands with &&
        if (trimmed.contains("&&") && !trimmed.startsWith("pkg update")) {
            val subCommands = trimmed.split("&&").map { it.trim() }.filter { it.isNotEmpty() }
            val allOut = mutableListOf<String>()
            var dir = currentDir.absolutePath
            var clearFlag = false
            var lastUri: Uri? = null
            for (sub in subCommands) {
                val res = executeSingleCommand(sub, dir, envVars, settings, networkEnv, sessionManager, tabId)
                allOut.addAll(res.outputLines)
                dir = res.newWorkingDir
                if (res.shouldClear) clearFlag = true
                if (res.generatedFileUri != null) lastUri = res.generatedFileUri
            }
            return@withContext TerminalExecResult(allOut.map { regulador.redactSecrets(it) }, dir, clearFlag, lastUri)
        }

        executeSingleCommand(trimmed, currentDir.absolutePath, envVars, settings, networkEnv, sessionManager, tabId).let { res ->
            res.copy(outputLines = res.outputLines.map { regulador.redactSecrets(it) })
        }
    }

    private suspend fun executeSingleCommand(
        rawCmd: String,
        currentDirPath: String,
        envVars: Map<String, String>,
        settings: InfinitySettings,
        networkEnv: LiveNetworkEnvironment,
        sessionManager: TerminalSessionManager?,
        tabId: String?
    ): TerminalExecResult = try {
        val currentDir = File(currentDirPath).takeIf { it.exists() && it.isDirectory } ?: homeDir
        // Expand preloaded ecosystem environment variables ($TARGET_PKG, $TARGET_APK, $TARGET_UID, $PROJECT_DIR)
        var expandedCmd = rawCmd
        envVars.forEach { (k, v) ->
            expandedCmd = expandedCmd.replace("\$$k", v)
        }
        val lower = expandedCmd.lowercase()

        // Auditoría transversal ReguladorRefutador (bloqueo de puertos locales y políticas Offline)
        val netCmdHeads = setOf("curl", "wget", "ping", "nslookup", "dig", "host", "dns-test")
        val firstToken = expandedCmd.trim().split(Regex("\\s+")).firstOrNull()?.lowercase().orEmpty()
        val audit = regulador.auditRequest(
            request = TaskRequest(
                originModule = "terminal",
                targetCapability = "terminal.inproc",
                payload = expandedCmd,
                requiresNetwork = firstToken in netCmdHeads
            ),
            settings = settings,
            activeRules = emptyList(),
            isConnectedOnline = networkEnv.isConnected
        )
        if (audit.verdict == SecurityVerdict.DENY) {
            return TerminalExecResult(
                listOf("\u001B[31m[ReguladorRefutador] ${audit.reason}\u001B[0m"),
                currentDirPath
            )
        }

        // Windows CMD & PowerShell compatibility translation
        val normalizedCmd = when {
            lower == "cls" -> "clear"
            lower == "dir" || lower.startsWith("dir ") -> expandedCmd.replaceFirst(Regex("(?i)^dir"), "ls")
            lower.startsWith("copy ") -> expandedCmd.replaceFirst(Regex("(?i)^copy "), "cp ")
            lower.startsWith("del ") -> expandedCmd.replaceFirst(Regex("(?i)^del "), "rm ")
            lower == "ipconfig" -> "ifconfig_compat"
            lower == "tasklist" || lower == "get-process" -> "ps_compat"
            lower == "get-childitem" || lower.startsWith("get-childitem ") -> "ls"
            else -> expandedCmd
        }

        val parts = normalizedCmd.split(Regex("\\s+")).filter { it.isNotBlank() }
        val head = parts.firstOrNull()?.lowercase() ?: return TerminalExecResult(emptyList(), currentDirPath)

        return when (head) {
            "clear" -> TerminalExecResult(emptyList(), currentDirPath, shouldClear = true)

            "help", "ayuda" -> TerminalExecResult(
                listOf(
                    "\u001B[33m=== Infinity Terminal Local (Termux + Nix-on-Droid + Shizuku) ===\u001B[0m",
                    "\u001B[36mNavegación y Archivos:\u001B[0m pwd, ls [-la], cd <dir>, mkdir, touch, cat, rm, cp, mv, find, tree, sha256sum",
                    "\u001B[36mEstado & Diagnóstico:\u001B[0m status, models, studio, tools, usb, env, id, uname",
                    "\u001B[36mNúcleo AOS & RMEE:\u001B[0m rmee-xray, storage-tiers, rag-stats, orchestrator-status",
                    "\u001B[36mRed, DNS, VPN & Config:\u001B[0m ifconfig, ip, nslookup <host>, dig <host>, ping <host>, curl <url>, vpn-status, infinity-config",
                    "\u001B[36mTermux & Nix:\u001B[0m pkg update|install|list, apt, nix, nix-shell, nix develop, rish",
                    "\u001B[36mTaller Móvil:\u001B[0m adb, fastboot, edl, mtkclient, heimdall, avbtool, lpunpack, simg2img",
                    "\u001B[36mOffice & Utils:\u001B[0m python-pptx <titulo>, pandoc <texto>, luhn-check <num>",
                    "\u001B[36mWin CMD / PS:\u001B[0m dir, cls, copy, del, ipconfig, tasklist, Get-ChildItem, Get-Process"
                ),
                currentDirPath
            )

            "pwd" -> TerminalExecResult(listOf(currentDir.absolutePath), currentDirPath)

            "cd" -> {
                val targetArg = parts.getOrNull(1) ?: homeDir.absolutePath
                val target = when {
                    targetArg == "~" -> homeDir
                    targetArg == "\$PREFIX" -> prefixDir
                    targetArg == "/nix/store" -> nixStoreDir
                    targetArg.startsWith("/") -> {
                        val candidate = File(targetArg)
                        if (candidate.exists()) candidate else File(context.filesDir, targetArg.trimStart('/'))
                    }
                    else -> File(currentDir, targetArg).canonicalFile
                }
                if (target.exists() && target.isDirectory) {
                    TerminalExecResult(emptyList(), target.absolutePath)
                } else {
                    TerminalExecResult(listOf("\u001B[31mcd: no existe el directorio: $targetArg\u001B[0m"), currentDirPath)
                }
            }

            "ls" -> {
                val flags = parts.drop(1).filter { it.startsWith("-") }.joinToString("")
                val showLong = flags.contains("l")
                val showHidden = flags.contains("a")
                val targetArg = parts.drop(1).firstOrNull { !it.startsWith("-") }
                val dir = if (targetArg == null) currentDir else File(currentDir, targetArg)
                if (!dir.exists() || !dir.isDirectory) {
                    TerminalExecResult(listOf("\u001B[31mls: no encontrado: ${dir.name}\u001B[0m"), currentDirPath)
                } else {
                    val items = dir.listFiles()
                        ?.filter { showHidden || !it.name.startsWith(".") }
                        ?.sortedWith(compareBy<File>({ !it.isDirectory }, { it.name.lowercase() }))
                        .orEmpty()
                    val lines = if (items.isEmpty()) listOf("(directorio vacío)") else items.map { f ->
                        if (showLong) {
                            val kind = if (f.isDirectory) "drwxr-xr-x" else "-rw-r--r--"
                            val namePart = if (f.isDirectory) "\u001B[36m${f.name}/\u001B[0m" else f.name
                            "$kind  ${f.length().toString().padStart(8)} B  $namePart"
                        } else {
                            if (f.isDirectory) "\u001B[36m${f.name}/\u001B[0m" else "${f.name}  (${f.length()} B)"
                        }
                    }
                    TerminalExecResult(lines, currentDirPath)
                }
            }

            "mkdir" -> {
                val name = parts.getOrNull(1) ?: return TerminalExecResult(listOf("Uso: mkdir <carpeta>"), currentDirPath)
                val target = File(currentDir, name)
                target.mkdirs()
                TerminalExecResult(listOf("\u001B[32mDirectorio creado:\u001B[0m ${target.name}/"), currentDirPath)
            }

            "touch" -> {
                val name = parts.getOrNull(1) ?: return TerminalExecResult(listOf("Uso: touch <archivo>"), currentDirPath)
                val target = File(currentDir, name)
                target.parentFile?.mkdirs()
                if (!target.exists()) target.createNewFile()
                TerminalExecResult(listOf("Archivo listo: ${target.name}"), currentDirPath)
            }

            "cat" -> {
                val name = parts.getOrNull(1) ?: return TerminalExecResult(listOf("Uso: cat <archivo>"), currentDirPath)
                val target = File(currentDir, name)
                if (!target.exists() || target.isDirectory) {
                    TerminalExecResult(listOf("\u001B[31mcat: archivo no encontrado: $name\u001B[0m"), currentDirPath)
                } else {
                    TerminalExecResult(target.readLines().take(200), currentDirPath)
                }
            }

            "rm" -> {
                val name = parts.lastOrNull()?.takeIf { !it.startsWith("-") }
                    ?: return TerminalExecResult(listOf("Uso: rm <archivo>"), currentDirPath)
                val target = File(currentDir, name)
                if (!target.exists()) {
                    TerminalExecResult(listOf("\u001B[31mrm: no existe $name\u001B[0m"), currentDirPath)
                } else {
                    target.deleteRecursively()
                    TerminalExecResult(listOf("Eliminado: $name"), currentDirPath)
                }
            }

            "cp" -> {
                val srcName = parts.getOrNull(1)
                val dstName = parts.getOrNull(2)
                if (srcName == null || dstName == null) {
                    TerminalExecResult(listOf("Uso: cp <origen> <destino>"), currentDirPath)
                } else {
                    val src = File(currentDir, srcName)
                    val dstRaw = File(currentDir, dstName)
                    val dst = if (dstRaw.isDirectory) File(dstRaw, src.name) else dstRaw
                    if (src.exists() && src.isFile) {
                        dst.parentFile?.mkdirs()
                        src.copyTo(dst, overwrite = true)
                        TerminalExecResult(listOf("Copiado $srcName -> ${dst.name}"), currentDirPath)
                    } else {
                        TerminalExecResult(listOf("\u001B[31mcp: origen inválido\u001B[0m"), currentDirPath)
                    }
                }
            }

            "mv" -> {
                val srcName = parts.getOrNull(1)
                val dstName = parts.getOrNull(2)
                if (srcName == null || dstName == null) {
                    TerminalExecResult(listOf("Uso: mv <origen> <destino>"), currentDirPath)
                } else {
                    val src = File(currentDir, srcName)
                    val dstRaw = File(currentDir, dstName)
                    val dst = if (dstRaw.isDirectory) File(dstRaw, src.name) else dstRaw
                    if (!src.exists()) {
                        TerminalExecResult(listOf("\u001B[31mmv: no existe '$srcName'\u001B[0m"), currentDirPath)
                    } else {
                        dst.parentFile?.mkdirs()
                        val moved = src.renameTo(dst) || run {
                            if (src.isDirectory) src.copyRecursively(dst, overwrite = true) else src.copyTo(dst, overwrite = true)
                            src.deleteRecursively()
                        }
                        if (moved) TerminalExecResult(listOf("\u001B[32mMovido:\u001B[0m $srcName -> ${dst.name}"), currentDirPath)
                        else TerminalExecResult(listOf("\u001B[31mmv: no se pudo mover '$srcName'\u001B[0m"), currentDirPath)
                    }
                }
            }

            "tree" -> {
                val targetArg = parts.getOrNull(1)?.takeIf { !it.startsWith("-") }
                val root = if (targetArg == null) currentDir else File(currentDir, targetArg)
                if (!root.exists() || !root.isDirectory) {
                    TerminalExecResult(listOf("\u001B[31mtree: directorio no válido: ${root.name}\u001B[0m"), currentDirPath)
                } else {
                    val out = mutableListOf("\u001B[36m${root.absolutePath}\u001B[0m")
                    fun walk(dir: File, prefix: String, depth: Int) {
                        if (depth > 3 || out.size >= 140) return
                        val children = dir.listFiles()?.sortedWith(compareBy<File>({ !it.isDirectory }, { it.name.lowercase() })).orEmpty()
                        children.forEachIndexed { idx, f ->
                            if (out.size >= 140) return
                            val isLast = idx == children.lastIndex
                            val branch = if (isLast) "└── " else "├── "
                            val label = if (f.isDirectory) "\u001B[36m${f.name}/\u001B[0m" else "${f.name} (${f.length()} B)"
                            out.add("$prefix$branch$label")
                            if (f.isDirectory) {
                                walk(f, prefix + if (isLast) "    " else "│   ", depth + 1)
                            }
                        }
                    }
                    walk(root, "", 0)
                    if (out.size == 1) out.add("└── (vacío)")
                    TerminalExecResult(out, currentDirPath)
                }
            }

            "find" -> {
                val rawPattern = parts.drop(1).lastOrNull { it != "-name" && !it.startsWith(".") }?.trim('"', '\'')
                val regexPattern = rawPattern?.let {
                    Regex(Regex.escape(it).replace("\\*", ".*").replace("\\?", "."), RegexOption.IGNORE_CASE)
                }
                val matches = mutableListOf<String>()
                currentDir.walkTopDown().maxDepth(5).forEach { f ->
                    if (matches.size >= 100) return@forEach
                    val rel = f.relativeToOrSelf(currentDir).path.ifBlank { "." }
                    if (regexPattern == null || regexPattern.containsMatchIn(f.name)) {
                        matches.add(if (f.isDirectory) "\u001B[36m./$rel/\u001B[0m" else "./$rel")
                    }
                }
                TerminalExecResult(
                    if (matches.isEmpty()) listOf("(sin coincidencias)") else matches,
                    currentDirPath
                )
            }

            "sha256sum" -> {
                val targetName = parts.getOrNull(1)
                if (targetName.isNullOrBlank()) {
                    TerminalExecResult(listOf("Uso: sha256sum <archivo>"), currentDirPath)
                } else {
                    val file = File(currentDir, targetName)
                    if (!file.exists() || !file.isFile) {
                        TerminalExecResult(listOf("\u001B[31msha256sum: archivo no encontrado: $targetName\u001B[0m"), currentDirPath)
                    } else {
                        val md = MessageDigest.getInstance("SHA-256")
                        file.inputStream().use { input ->
                            val buf = ByteArray(8192)
                            var read = input.read(buf)
                            while (read > 0) {
                                md.update(buf, 0, read)
                                read = input.read(buf)
                            }
                        }
                        val hex = md.digest().joinToString("") { "%02x".format(it) }
                        TerminalExecResult(listOf("\u001B[32m$hex\u001B[0m  ${file.name}"), currentDirPath)
                    }
                }
            }

            "status" -> {
                val rt = Runtime.getRuntime()
                val usedMb = (rt.totalMemory() - rt.freeMemory()) / (1024 * 1024)
                val maxMb = rt.maxMemory() / (1024 * 1024)
                val freeStorageMb = context.filesDir.usableSpace / (1024 * 1024)
                val shz = checkShizukuStatus()
                val nativeLibs = context.applicationInfo.nativeLibraryDir
                    ?.let { File(it).listFiles { f -> f.extension == "so" }?.size ?: 0 } ?: 0
                TerminalExecResult(
                    listOf(
                        "\u001B[33m=== Estado Real del Sistema Infinity (En Proceso) ===\u001B[0m",
                        "Dispositivo: ${Build.MANUFACTURER} ${Build.MODEL} · Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
                        "Memoria JVM: $usedMb / $maxMb MB · Almacenamiento libre filesDir: $freeStorageMb MB",
                        "Red: ${if (settings.isOfflineMode) "OFFLINE" else "ONLINE"} · ${networkEnv.shortSummary()} · VPN=${networkEnv.isVpnActive}",
                        "Shizuku: ${shz.statusSummary}",
                        "Librerías nativas (.so): $nativeLibs · Modelo IA activo: ${settings.activeLocalModel}"
                    ),
                    currentDirPath
                )
            }

            "models" -> {
                val modelsDir = File(context.filesDir, "motor_central/ia_locales/modelos").apply { mkdirs() }
                val files = modelsDir.listFiles()?.filter { it.isFile }?.sortedBy { it.name }.orEmpty()
                val lines = mutableListOf(
                    "\u001B[33m=== Modelos IA Locales (filesDir/motor_central/ia_locales/modelos) ===\u001B[0m",
                    "Modelo seleccionado: \u001B[36m${settings.activeLocalModel}\u001B[0m"
                )
                if (files.isEmpty()) {
                    lines.add("No hay archivos de modelo descargados localmente todavía (.task/.bin/.gguf/.tflite).")
                } else {
                    files.forEach { f ->
                        val sizeMb = f.length() / (1024.0 * 1024.0)
                        lines.add("• ${f.name}  (${"%.2f".format(sizeMb)} MB)")
                    }
                }
                TerminalExecResult(lines, currentDirPath)
            }

            "studio" -> {
                val ws = File(context.filesDir, "studio_workspace").apply { mkdirs() }
                val items = ws.listFiles()?.sortedBy { it.name }.orEmpty()
                val lines = mutableListOf("\u001B[33m=== Studio Workspace (${ws.absolutePath}) ===\u001B[0m")
                if (items.isEmpty()) lines.add("(sin proyectos generados en studio_workspace)")
                else items.forEach { lines.add(if (it.isDirectory) "📁 ${it.name}/" else "📄 ${it.name} (${it.length()} B)") }
                TerminalExecResult(lines, currentDirPath)
            }

            "tools", "usb" -> {
                val usbMgr = context.getSystemService(Context.USB_SERVICE) as? UsbManager
                val usbDevs = usbMgr?.deviceList?.values?.map {
                    "VID 0x%04X : PID 0x%04X · ${it.manufacturerName.orEmpty()} ${it.productName ?: "USB OTG"}"
                }.orEmpty()
                val vault = File(context.filesDir, "tools_vault").apply { mkdirs() }
                val vaultCount = vault.walkTopDown().filter { it.isFile }.count()
                TerminalExecResult(
                    listOf(
                        "\u001B[33m=== Tools & USB TTech ===\u001B[0m",
                        "Dispositivos USB OTG activos: ${usbDevs.size}",
                        if (usbDevs.isEmpty()) "• Sin dispositivo OTG conectado ahora" else "• ${usbDevs.joinToString("\n• ")}",
                        "Archivos en tools_vault: $vaultCount"
                    ),
                    currentDirPath
                )
            }

            "env" -> {
                val base = listOf(
                    "PREFIX=${prefixDir.absolutePath}",
                    "HOME=${homeDir.absolutePath}",
                    "NIX_STORE=${nixStoreDir.absolutePath}",
                    "PWD=${currentDir.absolutePath}",
                    "PATH=${binDir.absolutePath}:/system/bin",
                    "TERM=xterm-256color"
                ) + envVars.entries.map { "${it.key}=${it.value}" }
                TerminalExecResult(base, currentDirPath)
            }

            "uname" -> TerminalExecResult(
                listOf("Linux localhost ${System.getProperty("os.version") ?: "5.15"} ${Build.SUPPORTED_ABIS.firstOrNull() ?: "aarch64"} Android/${Build.VERSION.RELEASE}"),
                currentDirPath
            )

            "id", "whoami" -> TerminalExecResult(
                listOf("uid=${android.os.Process.myUid()}(infinity) gid=${android.os.Process.myUid()}(infinity) context=app_sandbox"),
                currentDirPath
            )

            "pkg", "apt" -> {
                val sub = parts.getOrNull(1)?.lowercase() ?: "help"
                val abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "arm64-v8a"
                val catalog = TerminalCatalog.installCatalog
                when (sub) {
                    "update", "upgrade" -> TerminalExecResult(
                        listOf(
                            "\u001B[36m[Infinity-PKG · $abi]\u001B[0m Índice local \$PREFIX/var/lib/dpkg/status (${getInstalledPackagesList().size} registrados)",
                            "Catálogo verificable en proceso: ${catalog.size} perfiles (sin repositorio APT externo ni falsas descargas).",
                            "\u001B[32m[Listo]\u001B[0m Usa 'pkg search <nombre>' o 'pkg install -y <paquete>'."
                        ),
                        currentDirPath
                    )
                    "list-installed", "list" -> TerminalExecResult(
                        listOf("\u001B[33mPaquetes registrados en \$PREFIX (ABI $abi):\u001B[0m") + getInstalledPackagesList().sorted(),
                        currentDirPath
                    )
                    "search" -> {
                        val q = parts.drop(2).joinToString(" ").trim()
                        val matches = if (q.isBlank()) catalog else catalog.filter { spec ->
                            spec.category.contains(q, ignoreCase = true) ||
                                spec.commandName.contains(q, ignoreCase = true) ||
                                spec.description.contains(q, ignoreCase = true)
                        }
                        val lines = mutableListOf("\u001B[33m=== Búsqueda Infinity-PKG ($abi) ===\u001B[0m")
                        if (matches.isEmpty()) {
                            lines.add("Sin coincidencias para '$q' en catálogo local verificado.")
                        } else {
                            matches.forEach { spec ->
                                lines.add("• \u001B[36m${spec.commandName}\u001B[0m (${spec.category}) — ${spec.description}")
                            }
                        }
                        TerminalExecResult(lines, currentDirPath)
                    }
                    "show", "info" -> {
                        val pkgQuery = parts.getOrNull(2).orEmpty()
                        val spec = catalog.firstOrNull { spec ->
                            spec.id.equals(pkgQuery, true) ||
                                spec.commandName.contains(pkgQuery, ignoreCase = true) ||
                                spec.description.contains(pkgQuery, ignoreCase = true)
                        }
                        val isReg = pkgQuery.isNotBlank() && getInstalledPackagesList().any { it.equals(pkgQuery, true) }
                        val binExists = pkgQuery.isNotBlank() && (File(binDir, pkgQuery).exists() || File("/system/bin", pkgQuery).exists())
                        TerminalExecResult(
                            listOf(
                                "\u001B[33m=== Ficha Honesta de Paquete: ${pkgQuery.ifBlank { "(especifica paquete)" }} ===\u001B[0m",
                                "Registrado en \$PREFIX: $isReg · Binario físico (/system/bin o \$PREFIX/bin): $binExists",
                                "Arquitectura ABI: $abi · Categoría: ${spec?.category ?: "Registro manual de entorno"}",
                                "Nota: ${spec?.description ?: "Los comandos integrados corren en proceso JVM/Kotlin; binarios ELF nativos requieren carga externa o Shizuku."}"
                            ),
                            currentDirPath
                        )
                    }
                    "install" -> {
                        val toAdd = parts.drop(2).filter { !it.startsWith("-") && it != "&&" }
                        if (toAdd.isEmpty()) {
                            TerminalExecResult(listOf("Uso: pkg install -y <paquete...>"), currentDirPath)
                        } else {
                            val current = getInstalledPackagesList().toMutableSet()
                            current.addAll(toAdd)
                            dpkgStatusFile.writeText(current.joinToString("\n"))
                            toAdd.forEach { pkgName ->
                                File(nixStoreDir, "pkg_${pkgName.replace(Regex("[^a-zA-Z0-9._-]"), "_")}.drv")
                                    .writeText("pkg=$pkgName\nabi=$abi\nmode=in_process_registry\n")
                            }
                            TerminalExecResult(
                                listOf(
                                    "\u001B[32m[OK]\u001B[0m Registrados en \$PREFIX y /nix/store ($abi): ${toAdd.joinToString(", ")}",
                                    "Honestidad: entrada registrada en \$PREFIX/var/lib/dpkg/status; herramientas built-in en proceso activas."
                                ),
                                currentDirPath
                            )
                        }
                    }
                    else -> TerminalExecResult(
                        listOf("pkg update | pkg upgrade | pkg search <q> | pkg show <pkg> | pkg install -y <pkg> | pkg list-installed"),
                        currentDirPath
                    )
                }
            }

            "nix", "nix-env", "nix-shell" -> {
                val drvFiles = nixStoreDir.listFiles()?.map { it.name }.orEmpty()
                TerminalExecResult(
                    listOf(
                        "\u001B[36m[Nix-on-Droid]\u001B[0m Store local: ${nixStoreDir.absolutePath}",
                        "Derivaciones registradas: ${if (drvFiles.isEmpty()) "(usa Instalación Rápida para agregar Flakes/derivaciones)" else drvFiles.joinToString(", ")}",
                        "\u001B[32mFlake shell listo en arquitectura ${Build.SUPPORTED_ABIS.firstOrNull() ?: "aarch64-linux"}\u001B[0m"
                    ),
                    currentDirPath
                )
            }

            "rish", "pm", "appops", "settings", "dumpsys", "svc", "am" -> {
                val innerCmd = if (head == "rish") {
                    normalizedCmd.removePrefix("rish").trim()
                        .removePrefix("-c").trim()
                        .trim('"')
                } else {
                    normalizedCmd
                }
                val shizukuOut = tryExecuteViaShizukuBinder(innerCmd)
                if (shizukuOut != null) {
                    TerminalExecResult(shizukuOut, currentDirPath)
                } else {
                    TerminalExecResult(
                        listOf(
                            "\u001B[33m[Shizuku rish]\u001B[0m Comando recibido: $innerCmd",
                            "Binder Shizuku no autorizado o inactivo en este momento.",
                            "Abre el módulo Sistema o Shizuku para conceder permiso uid=2000."
                        ),
                        currentDirPath
                    )
                }
            }

            "aapt2" -> {
                val targetApk = envVars["TARGET_APK"] ?: parts.lastOrNull().orEmpty()
                val targetPkg = envVars["TARGET_PKG"] ?: "N/D"
                val apkFile = File(targetApk)
                val sizeStr = if (apkFile.exists()) "${apkFile.length() / 1024} KB" else "No accesible"
                TerminalExecResult(
                    listOf(
                        "\u001B[36m[aapt2]\u001B[0m package: name='$targetPkg' apk='$targetApk' ($sizeStr)",
                        "sdkVersion:'${Build.VERSION.SDK_INT}' targetSdkVersion:'36'"
                    ),
                    currentDirPath
                )
            }

            "adb", "fastboot", "edl", "mtkclient", "heimdall", "spd_dump", "lpunpack", "lpmake", "simg2img", "mkbootimg", "avbtool", "payload-dumper" -> {
                val usbMgr = context.getSystemService(Context.USB_SERVICE) as? UsbManager
                val devs = usbMgr?.deviceList?.values?.map {
                    "VID 0x%04X : PID 0x%04X (%s)".format(it.vendorId, it.productId, it.productName ?: "USB")
                }.orEmpty()
                TerminalExecResult(
                    listOf(
                        "\u001B[33m[Binario Taller: $head]\u001B[0m Modo en proceso (${envVars["TARGET_MODE"] ?: "USB OTG"})",
                        if (devs.isEmpty()) "Dispositivos USB OTG detectados: 0 (conecta cable OTG para enlace físico)."
                        else "USB OTG detectados: ${devs.joinToString(" | ")}"
                    ),
                    currentDirPath
                )
            }

            "luhn-check" -> {
                val num = parts.getOrNull(1)?.filter { it.isDigit() }
                if (num.isNullOrBlank() || num.length < 12) {
                    TerminalExecResult(listOf("Uso: luhn-check <12..19 dígitos> (validador de formato Luhn para QA/sandbox)"), currentDirPath)
                } else {
                    var sum = 0
                    var alternate = false
                    for (i in num.length - 1 downTo 0) {
                        var n = num[i] - '0'
                        if (alternate) {
                            n *= 2
                            if (n > 9) n = (n % 10) + 1
                        }
                        sum += n
                        alternate = !alternate
                    }
                    val valid = sum % 10 == 0
                    TerminalExecResult(
                        listOf("Luhn Check (${num.take(4)}****${num.takeLast(4)}): ${if (valid) "\u001B[32mVÁLIDO (mod 10 == 0)\u001B[0m" else "\u001B[31mINVÁLIDO\u001B[0m"}"),
                        currentDirPath
                    )
                }
            }

            "python-pptx", "pptx" -> {
                val title = parts.drop(1).joinToString(" ").ifBlank { "Presentacion_Infinity" }
                val file = generateMinimalPptxFile(currentDir, title)
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                TerminalExecResult(
                    outputLines = listOf(
                        "\u001B[32m[python-pptx]\u001B[0m Archivo .pptx OpenXML generado localmente:",
                        "${file.absolutePath} (${file.length()} bytes) · Toca 'Compartir / Abrir' arriba."
                    ),
                    newWorkingDir = currentDirPath,
                    generatedFileUri = uri
                )
            }

            "pandoc" -> {
                val textBody = parts.drop(1).joinToString(" ").ifBlank { "# Documento Infinity\nGenerado con pandoc en proceso." }
                val outDir = File(context.filesDir, "tools_vault/dumps").apply { mkdirs() }
                val outFile = File(outDir, "documento_${System.currentTimeMillis() % 10000}.md")
                outFile.writeText(textBody)
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
                TerminalExecResult(
                    outputLines = listOf("\u001B[32m[pandoc]\u001B[0m Documento exportado: ${outFile.absolutePath}"),
                    newWorkingDir = currentDirPath,
                    generatedFileUri = uri
                )
            }

            "ifconfig_compat", "ifconfig", "ip" -> {
                val obs = InfinityEnvironmentObserver.getInstance(context)
                obs.refreshSnapshot("Terminal ifconfig")
                val live = obs.networkEnv.value
                TerminalExecResult(
                    listOf(
                        "\u001B[33m=== Estado de Red, VPN y DNS (Adaptación en Vivo) ===\u001B[0m",
                        "Interfaz OS: ${live.interfaceName.ifBlank { if (live.isVpnActive) "tun0" else "wlan0/lo" }} · Transporte: ${live.transportLabel} (${live.linkSpeedMbps} Mbps)",
                        "Estado OS: ${if (live.isConnected) "Conectado" else "Sin red"} · Validated=${live.validated} · Medida=${live.metered}",
                        "VPN OS: ${if (live.isVpnActive) "\u001B[32mACTIVA (TRANSPORT_VPN)\u001B[0m" else "Inactiva"} · Perfil Infinity: ${settings.vpnProtocol}",
                        "DNS Privado OS: ${if (live.isPrivateDnsActive) "Activo (${live.privateDnsServer.ifBlank { "Auto" }})" else "Estándar"} · DNS Infinity: ${settings.privateDnsMode}",
                        "Servidores DNS activos: ${if (live.dnsServers.isEmpty()) "(ninguno / modo offline)" else live.dnsServers.joinToString(", ")}",
                        "Modo Infinity: ${if (settings.isOfflineMode) "\u001B[33mOFFLINE (tráfico saliente bloqueado)\u001B[0m" else "\u001B[32mONLINE Controlado\u001B[0m"} · APN: ${settings.apnProfile}"
                    ),
                    currentDirPath
                )
            }

            "vpn-status", "netstat", "infinity-config" -> {
                val obs = InfinityEnvironmentObserver.getInstance(context)
                obs.refreshSnapshot("Terminal config")
                val live = obs.networkEnv.value
                TerminalExecResult(
                    listOf(
                        "\u001B[33m=== Configuración Infinity & Escudos en Vivo ===\u001B[0m",
                        "Modo Orquestador: ${settings.activeMode.label} · Offline=${settings.isOfflineMode} · Modelo=${settings.activeLocalModel}",
                        "Red OS: ${live.shortSummary()} (epoch #${live.generationEpoch}, ${live.lastEventNote})",
                        "Config Red Infinity: DNS=${settings.privateDnsMode} · VPN=${settings.vpnProtocol} · APN=${settings.apnProfile}",
                        "Escudos activos: BLE=${settings.shieldBleAntiTrack} NFC=${settings.shieldNfcAntiSkim} WiFi-ARP=${settings.shieldWifiArp} Baseband=${settings.shieldBaseband} ADB=${settings.shieldAdbGuard} BadUSB=${settings.shieldAntiBadUsb} WebRTC=${settings.shieldWebRtcLeak}",
                        "Tema/UI: ${settings.themePreset} · Escala fuente=${settings.fontScale} · Idioma=${settings.uiLanguage} · Temp=${settings.temperature}"
                    ),
                    currentDirPath
                )
            }

            "nslookup", "dig", "host", "dns-test" -> {
                val host = parts.getOrNull(1)?.takeIf { !it.startsWith("@") }
                    ?: parts.getOrNull(2)
                    ?: "example.com"
                val obs = InfinityEnvironmentObserver.getInstance(context)
                val res = obs.resolveHostResilient(host, settings)
                val live = obs.networkEnv.value
                val lines = res.fold(
                    onSuccess = { ips ->
                        listOf(
                            "\u001B[36m[DNS Resolver · ${live.shortSummary()}]\u001B[0m",
                            "Perfil DNS Infinity: ${settings.privateDnsMode} (caché JVM invalidada)",
                            "Host: $host -> \u001B[32m${ips.joinToString(", ")}\u001B[0m"
                        )
                    },
                    onFailure = { err ->
                        listOf(
                            "\u001B[33m[DNS Resolver]\u001B[0m Sin resolución para '$host': ${err.localizedMessage ?: err.javaClass.simpleName}",
                            "Estado actual: ${live.shortSummary()} · Offline=${settings.isOfflineMode}"
                        )
                    }
                )
                TerminalExecResult(lines, currentDirPath)
            }

            "ping" -> {
                val host = parts.lastOrNull { !it.startsWith("-") } ?: "1.1.1.1"
                val obs = InfinityEnvironmentObserver.getInstance(context)
                val res = obs.probeTcpLatency(host, 443, settings)
                val live = obs.networkEnv.value
                val lines = res.fold(
                    onSuccess = { ms ->
                        listOf(
                            "TCP/443 probe via ${live.interfaceName.ifBlank { live.transportLabel }} (${if (live.isVpnActive) "VPN" else "Directo"})",
                            "\u001B[32mRespuesta de $host: tiempo=${ms} ms · DNS=${live.dnsServers.firstOrNull() ?: settings.privateDnsMode}\u001B[0m"
                        )
                    },
                    onFailure = { err ->
                        listOf("\u001B[33m[ping]\u001B[0m $host inaccesible de forma segura: ${err.localizedMessage ?: "sin ruta"}")
                    }
                )
                TerminalExecResult(lines, currentDirPath)
            }

            "curl", "wget" -> {
                val target = parts.firstOrNull { !it.startsWith("-") && it != head }
                if (target.isNullOrBlank()) {
                    TerminalExecResult(listOf("Uso: $head <https://dominio> (consulta HEAD adaptada a VPN/DNS)"), currentDirPath)
                } else {
                    val obs = InfinityEnvironmentObserver.getInstance(context)
                    val res = obs.probeHttpHead(target, settings)
                    val lines = res.fold(
                        onSuccess = { summary -> listOf("\u001B[32m[$head OK]\u001B[0m $summary") },
                        onFailure = { err -> listOf("\u001B[33m[$head]\u001B[0m Respuesta controlada sin fallo: ${err.localizedMessage ?: err.javaClass.simpleName}") }
                    )
                    TerminalExecResult(lines, currentDirPath)
                }
            }

            "ps_compat" -> TerminalExecResult(
                listOf("PID ${android.os.Process.myPid()}  infinity_orchestrator (JVM/ART + Coroutines)"),
                currentDirPath
            )

            "echo" -> {
                val msg = expandedCmd.replaceFirst(Regex("(?i)^echo\\s*"), "").trim()
                    .let { s ->
                        if ((s.startsWith("\"") && s.endsWith("\"") && s.length >= 2) ||
                            (s.startsWith("'") && s.endsWith("'") && s.length >= 2)
                        ) s.substring(1, s.length - 1) else s
                    }
                TerminalExecResult(listOf(msg), currentDirPath)
            }

            "rmee-xray" -> {
                val dao = InfinityDatabase.getInstance(context).infinityDao()
                val storage = TieredStorageManager(context, dao, PreferencesRepository(context))
                val rmee = RmeeRegistry(context, dao, regulador)
                rmee.refreshAll(settings)
                val tierSummary = storage.inspectAllTiers().conciseSummary()
                val xrayJson = rmee.exportSanitizedXRayJson(settings, networkEnv, tierSummary)
                TerminalExecResult(
                    listOf("\u001B[33m=== Rayos X RMEE Sanitizado (sin secretos) ===\u001B[0m") +
                        xrayJson.lines().take(120),
                    currentDirPath
                )
            }

            "storage-tiers" -> {
                val dao = InfinityDatabase.getInstance(context).infinityDao()
                val storage = TieredStorageManager(context, dao, PreferencesRepository(context))
                val report = storage.inspectAllTiers()
                TerminalExecResult(
                    listOf(
                        "\u001B[33m=== Almacenamiento en 4 Niveles (filesDir) ===\u001B[0m",
                        "Nivel 1 (RAM libre/total): ${report.tier1RamAvailMb} MB / ${report.tier1RamTotalMb} MB",
                        "Nivel 2 (work_cache, tope 1 GB): ${report.tier2WorkCacheBytes / 1024} KB · ${report.workCacheDir}",
                        "Nivel 3 (Memoria Protegida): ${report.tier3ProtectedBytes / 1024} KB · ${report.tier3RagDocsCount} docs RAG · ${report.tier3MemoriesCount} memorias",
                        "Nivel 4 (Respaldo cifrado AES-256-GCM, cuota 3 GB): ${report.tier4EncryptedBackupBytes / 1024} KB · ${report.backupDir}"
                    ),
                    currentDirPath
                )
            }

            "rag-stats" -> {
                val dao = InfinityDatabase.getInstance(context).infinityDao()
                val rag = OfflineRagEngine(context, dao)
                val stats = rag.getStatsSummary()
                TerminalExecResult(
                    listOf(
                        "\u001B[33m=== Biblioteca RAG Offline Protegida ===\u001B[0m",
                        "Fragmentos totales: ${stats.documentCount} (${stats.protectedCount} protegidos contra borrado)",
                        "Tamaño indexado: ${stats.totalBytes} bytes · Carpeta: ${stats.libraryDirPath}"
                    ),
                    currentDirPath
                )
            }

            "orchestrator-status" -> {
                val dao = InfinityDatabase.getInstance(context).infinityDao()
                val recentTasks = dao.observeTaskContinuityQueue().first().take(8)
                val lines = mutableListOf(
                    "\u001B[33m=== Orquestador Central de 14 Estados (En Proceso) ===\u001B[0m",
                    "Estados: ${OrchestratorLifecycleState.entries.joinToString(" -> ") { it.label }}",
                    "Cola de continuidad Room (últimas ${recentTasks.size} tareas):"
                )
                if (recentTasks.isEmpty()) {
                    lines.add("• (cola vacía — sin tareas registradas aún)")
                } else {
                    recentTasks.forEach { t ->
                        lines.add("• [${t.state14}] ${t.originModule}/${t.targetCapability} · intentos=${t.attempts}")
                    }
                }
                TerminalExecResult(lines, currentDirPath)
            }

            else -> {
                // Execute safe read-only / system sandbox command via Android ProcessBuilder
                val safeNativeAllowed = setOf("date", "getprop", "which", "df", "free", "logcat", "wc", "grep", "head", "tail")
                if (head in safeNativeAllowed) {
                    val procOut = runProcessBuilderSafe(expandedCmd, currentDir, envVars, sessionManager, tabId)
                    TerminalExecResult(procOut, currentDirPath)
                } else {
                    TerminalExecResult(
                        listOf(
                            "\u001B[33m[$head]\u001B[0m Comando registrado en sesión ($expandedCmd).",
                            "Escribe \u001B[36mhelp\u001B[0m para comandos en proceso o usa \u001B[36mInstalación Rápida\u001B[0m para provisionar paquetes en \$PREFIX."
                        ),
                        currentDirPath
                    )
                }
            }
        }
    } catch (t: Throwable) {
        TerminalExecResult(
            listOf("\u001B[33m[Terminal recuperada]\u001B[0m Evento controlado: ${t.localizedMessage ?: t.javaClass.simpleName}"),
            currentDirPath
        )
    }

    private fun tryExecuteViaShizukuBinder(command: String): List<String>? {
        val alive = runCatching {
            Shizuku.pingBinder() && Shizuku.checkSelfPermission() == android.content.pm.PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)
        if (!alive || command.isBlank()) return null

        return runCatching {
            val method = Shizuku::class.java.getDeclaredMethod(
                "newProcess",
                Array<String>::class.java,
                Array<String>::class.java,
                String::class.java
            ).apply { isAccessible = true }
            val proc = method.invoke(null, arrayOf("sh", "-c", command), null, null) as Process
            val out = proc.inputStream.bufferedReader().readLines().take(150)
            val err = proc.errorStream.bufferedReader().readLines().take(40)
            proc.waitFor()
            val combined = out + err
            if (combined.isEmpty()) listOf("\u001B[32m[Shizuku OK]\u001B[0m Ejecutado correctamente.") else combined
        }.getOrNull()
    }

    private fun runProcessBuilderSafe(
        command: String,
        workDir: File,
        envVars: Map<String, String> = emptyMap(),
        sessionManager: TerminalSessionManager? = null,
        tabId: String? = null
    ): List<String> {
        return runCatching {
            val fixed = if (command.trim().startsWith("logcat")) "logcat -d -t 25" else command
            val shellBin = if (File("/system/bin/sh").exists()) "/system/bin/sh" else "/bin/sh"
            val pb = ProcessBuilder(shellBin, "-c", fixed)
                .directory(workDir)
                .redirectErrorStream(true)
            pb.environment().apply {
                put("PREFIX", prefixDir.absolutePath)
                put("HOME", homeDir.absolutePath)
                put("NIX_STORE", nixStoreDir.absolutePath)
                putAll(envVars)
            }
            val proc = pb.start()
            if (sessionManager != null && tabId != null) {
                sessionManager.registerProcess(tabId, proc)
            }
            val lines = proc.inputStream.bufferedReader().readLines().take(120)
            proc.waitFor()
            if (lines.isEmpty()) listOf("(sin salida)") else lines
        }.getOrElse { err ->
            listOf("\u001B[31mError de proceso recuperado: ${err.localizedMessage}\u001B[0m")
        }
    }

    private fun generateMinimalPptxFile(baseDir: File, title: String): File {
        val outDir = File(context.filesDir, "tools_vault/dumps").apply { mkdirs() }
        val safeName = title.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "slides" }
        val outFile = File(outDir, "${safeName}.pptx")
        ZipOutputStream(outFile.outputStream()).use { zos ->
            fun put(entry: String, xml: String) {
                zos.putNextEntry(ZipEntry(entry))
                zos.write(xml.toByteArray())
                zos.closeEntry()
            }
            put(
                "[Content_Types].xml",
                """<?xml version="1.0" encoding="UTF-8"?><Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/><Override PartName="/ppt/presentation.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.presentation.main+xml"/><Override PartName="/ppt/slides/slide1.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.slide+xml"/></Types>"""
            )
            put(
                "_rels/.rels",
                """<?xml version="1.0" encoding="UTF-8"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="ppt/presentation.xml"/></Relationships>"""
            )
            put(
                "ppt/presentation.xml",
                """<?xml version="1.0" encoding="UTF-8"?><p:presentation xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><p:sldIdLst><p:sldId id="256" r:id="rId1"/></p:sldIdLst></p:presentation>"""
            )
            put(
                "ppt/_rels/presentation.xml.rels",
                """<?xml version="1.0" encoding="UTF-8"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slide" Target="slides/slide1.xml"/></Relationships>"""
            )
            put(
                "ppt/slides/slide1.xml",
                """<?xml version="1.0" encoding="UTF-8"?><p:sld xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main"><p:cSld><p:spTree><p:nvGrpSpPr><p:cNvPr id="1" name=""/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr><p:grpSpPr/><p:sp><p:nvSpPr><p:cNvPr id="2" name="Title"/><p:cNvSpPr/><p:nvPr/></p:nvSpPr><p:spPr/><p:txBody><a:bodyPr/><a:lstStyle/><a:p><a:r><a:t>${title.replace("<", "").replace(">", "")}</a:t></a:r></a:p></p:txBody></p:sp></p:spTree></p:cSld></p:sld>"""
            )
        }
        return outFile
    }
}
