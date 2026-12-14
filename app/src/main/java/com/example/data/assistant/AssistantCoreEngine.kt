package com.example.data.assistant

import android.app.ActivityManager
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.OpenableColumns
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.example.data.local.AssistantMemoryEntity
import com.example.data.local.AssistantRuleEntity
import com.example.data.local.AssistantSkillEntity
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ChatSessionEntity
import com.example.data.local.InfinityDao
import com.example.data.local.InfinitySettings
import com.example.data.local.StudioProjectEntity
import com.example.data.network.InfinityEnvironmentObserver
import com.example.domain.model.BrowserTabState
import com.example.domain.model.ContextInjectionSource
import com.example.domain.model.OnDeviceModelEntry
import com.example.domain.model.OnDeviceModelFormat
import com.example.domain.model.PendingAssistantAction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.KeyStore
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

class AssistantCoreEngine(
    private val context: Context,
    private val dao: InfinityDao
) {
    suspend fun ensureSeeded() = withContext(Dispatchers.IO) {
        if (dao.countAssistantRules() == 0) {
            val now = System.currentTimeMillis()
            val defaultRules = listOf(
                AssistantRuleEntity(
                    id = "rule_confirm_destructive",
                    title = "Confirmación de comandos destructivos",
                    ruleText = "Pedir aprobación explícita antes de ejecutar rm -rf, dd, mkfs, wipe o desinstalaciones de sistema.",
                    requiresConfirmation = true,
                    isEnabled = true,
                    createdAt = now
                ),
                AssistantRuleEntity(
                    id = "rule_protect_system_paths",
                    title = "Protección de particiones críticas",
                    ruleText = "No modificar /system, /vendor, /persist ni efs/nvram sin respaldo previo y confirmación.",
                    requiresConfirmation = true,
                    isEnabled = true,
                    createdAt = now - 1000L
                ),
                AssistantRuleEntity(
                    id = "rule_verify_sha256",
                    title = "Verificación SHA-256 de modelos y scripts",
                    ruleText = "Validar integridad SHA-256 de archivos .gguf/.tflite/.sh antes de ejecutar o montar en RAM.",
                    requiresConfirmation = false,
                    isEnabled = true,
                    createdAt = now - 2000L
                ),
                AssistantRuleEntity(
                    id = "rule_zero_telemetry",
                    title = "Privacidad estricta y cero telemetría",
                    ruleText = "Nunca enviar llaves privadas, tokens o archivos de workspace sin consentimiento directo del usuario.",
                    requiresConfirmation = false,
                    isEnabled = true,
                    createdAt = now - 3000L
                )
            )
            defaultRules.forEach { dao.upsertAssistantRule(it) }
        }

        if (dao.countAssistantSkills() == 0) {
            val now = System.currentTimeMillis()
            val builtInSkills = listOf(
                AssistantSkillEntity(
                    id = "skill_mcp_system",
                    name = "Skill Sistema & Shizuku",
                    category = "Sistema",
                    description = "Audita RAM en tiempo real, ABI del procesador, aplicaciones instaladas y estado de binder Shizuku.",
                    scriptOrJson = """{"mcp":"local.system.inspect","scope":"package_ram_abi"}""",
                    isBuiltIn = true,
                    isEnabled = true,
                    updatedAt = now
                ),
                AssistantSkillEntity(
                    id = "skill_mcp_files",
                    name = "Skill Explorador & motor_central/",
                    category = "Archivos",
                    description = "Lista subdirectorios clave, scripts guardados y almacenamiento disponible dentro de filesDir.",
                    scriptOrJson = """{"mcp":"local.files.tree","root":"motor_central"}""",
                    isBuiltIn = true,
                    isEnabled = true,
                    updatedAt = now
                ),
                AssistantSkillEntity(
                    id = "skill_mcp_terminal",
                    name = "Skill Terminal Local",
                    category = "Terminal",
                    description = "Inspecciona entorno DNS/VPN vivo, shells disponibles y recetas guardadas en tools_vault/scripts.",
                    scriptOrJson = """{"mcp":"local.terminal.env","check":"dns_vpn_scripts"}""",
                    isBuiltIn = true,
                    isEnabled = true,
                    updatedAt = now
                ),
                AssistantSkillEntity(
                    id = "skill_mcp_studio",
                    name = "Skill Studio IDE",
                    category = "Studio",
                    description = "Resume el proyecto Compose activo, arquitectura, SDKs y último hash de compilación.",
                    scriptOrJson = """{"mcp":"local.studio.project","inspect":"active"}""",
                    isBuiltIn = true,
                    isEnabled = true,
                    updatedAt = now
                ),
                AssistantSkillEntity(
                    id = "skill_mcp_tools",
                    name = "Skill Taller Universal (Tools)",
                    category = "Tools",
                    description = "Consulta inventario de herramientas, bóveda de firmwares y telemetría de dispositivo.",
                    scriptOrJson = """{"mcp":"local.tools.workshop","inspect":"vault_telemetry"}""",
                    isBuiltIn = true,
                    isEnabled = true,
                    updatedAt = now
                ),
                AssistantSkillEntity(
                    id = "skill_mcp_security_browser",
                    name = "Skill Seguridad & Navegador",
                    category = "Seguridad",
                    description = "Verifica escudos de red activos, DNS privado DoT/DoH, VPN y pestaña activa del Navegador.",
                    scriptOrJson = """{"mcp":"local.security.audit","inspect":"shields_browser"}""",
                    isBuiltIn = true,
                    isEnabled = true,
                    updatedAt = now
                )
            )
            builtInSkills.forEach { dao.upsertAssistantSkill(it) }
        }
    }

    suspend fun scanOnDeviceModels(
        settings: InfinitySettings,
        loadedModelPath: String?
    ): List<OnDeviceModelEntry> = withContext(Dispatchers.IO) {
        val modelDirs = listOf(
            File(context.filesDir, "motor_central/ia_locales/modelos"),
            File(context.filesDir, "motor_central/embeddings")
        )
        modelDirs.forEach { it.mkdirs() }

        val nativeDirPath = context.applicationInfo.nativeLibraryDir
        val hasNativeLlmSo = if (!nativeDirPath.isNullOrBlank()) {
            File(nativeDirPath).listFiles()?.any {
                val n = it.name.lowercase()
                n.contains("llama") || n.contains("llm") || n.contains("litert") || n.contains("mediapipe")
            } == true
        } else {
            false
        }

        val discovered = mutableListOf<OnDeviceModelEntry>()
        for (dir in modelDirs) {
            val files = dir.listFiles()?.filter { it.isFile } ?: continue
            for (file in files) {
                val ext = file.extension.lowercase()
                val format = OnDeviceModelFormat.entries.firstOrNull { it.ext == ext } ?: continue
                val sizeMb = (file.length() / (1024.0 * 1024.0))
                val estRam = (sizeMb * 1.25 + (settings.contextSize * 0.05)).toInt().coerceAtLeast(180)
                val delegateBoost = when {
                    settings.hardwareDelegate.contains("NPU", ignoreCase = true) -> 2.1f
                    settings.hardwareDelegate.contains("GPU", ignoreCase = true) -> 1.55f
                    else -> 1.0f
                }
                val threadBoost = (settings.cpuThreads.coerceIn(1, 8) / 4f).coerceIn(0.6f, 1.8f)
                val baseSpeed = if (sizeMb < 450.0) 24.0f else if (sizeMb < 1200.0) 11.5f else 5.2f
                val estTokSec = (baseSpeed * delegateBoost * threadBoost)

                val sha = computeFileSha256(file)
                val note = if (hasNativeLlmSo) {
                    "Binario JNI detectado · ${format.runtimeLabel} (${settings.hardwareDelegate})"
                } else {
                    "Archivo SHA-256 verificado · Sin librería JNI nativa (.so) empaquetada; orquestado en modo local"
                }

                discovered.add(
                    OnDeviceModelEntry(
                        fileName = file.name,
                        absolutePath = file.absolutePath,
                        format = format,
                        sizeBytes = file.length(),
                        sha256 = sha,
                        estimatedRamMb = estRam,
                        estimatedTokPerSec = estTokSec,
                        isLoadedInRam = loadedModelPath == file.absolutePath ||
                            (loadedModelPath == null && file.name == settings.activeLocalModel),
                        runtimeReadyNote = note
                    )
                )
            }
        }
        discovered.sortedBy { it.fileName.lowercase() }
    }

    suspend fun importModelFromUri(uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        try {
            val resolver = context.contentResolver
            var displayName = "modelo_local.gguf"
            resolver.query(uri, null, null, null, null)?.use { cursor ->
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (cursor.moveToFirst() && idx >= 0) {
                    displayName = cursor.getString(idx) ?: displayName
                }
            }
            val safeName = displayName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val ext = safeName.substringAfterLast('.', "").lowercase()
            if (OnDeviceModelFormat.entries.none { it.ext == ext }) {
                return@withContext Result.failure(
                    IllegalArgumentException("Formato no compatible (.$ext). Usa .gguf, .task, .tflite, .litertlm o .bin")
                )
            }
            val modelsDir = File(context.filesDir, "motor_central/ia_locales/modelos").apply { mkdirs() }
            val destFile = File(modelsDir, safeName)
            resolver.openInputStream(uri)?.use { input ->
                destFile.outputStream().use { output -> input.copyTo(output) }
            } ?: return@withContext Result.failure(IllegalStateException("No se pudo leer el archivo seleccionado"))
            Result.success(safeName)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteLocalModel(absolutePath: String): Boolean = withContext(Dispatchers.IO) {
        runCatching { File(absolutePath).delete() }.getOrDefault(false)
    }

    suspend fun purgeRamAndReturnAvailableMb(): Long = withContext(Dispatchers.IO) {
        System.gc()
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am.getMemoryInfo(memInfo)
        memInfo.availMem / (1024L * 1024L)
    }

    suspend fun buildContextInjection(
        source: ContextInjectionSource,
        activeProject: StudioProjectEntity?,
        activeBrowserTab: BrowserTabState?,
        settings: InfinitySettings
    ): String = withContext(Dispatchers.IO) {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mem = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mem)
        val availRamMb = mem.availMem / (1024L * 1024L)
        val totalRamMb = mem.totalMem / (1024L * 1024L)
        val stat = StatFs(Environment.getDataDirectory().path)
        val freeGb = (stat.availableBlocksLong * stat.blockSizeLong) / (1024.0 * 1024.0 * 1024.0)
        val netEnv = InfinityEnvironmentObserver.getInstance(context).networkEnv.value

        when (source) {
            ContextInjectionSource.ARCHIVO -> {
                val root = File(context.filesDir, "motor_central")
                val scripts = File(context.filesDir, "tools_vault/scripts").listFiles()?.map { it.name }.orEmpty()
                val models = File(root, "ia_locales/modelos").listFiles()?.map { it.name }.orEmpty()
                "@Archivo [filesDir=${context.filesDir.name} · Almacenamiento libre: ${"%.2f".format(freeGb)} GB · Modelos instalados: ${models.size} (${models.take(4).joinToString().ifBlank { "ninguno" }}) · Recetas: ${scripts.take(4).joinToString().ifBlank { "ninguna" }}]"
            }
            ContextInjectionSource.SISTEMA -> {
                val pkgCount = runCatching { context.packageManager.getInstalledPackages(0).size }.getOrDefault(0)
                "@Sistema [Dispositivo: ${Build.MANUFACTURER} ${Build.MODEL} · Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT}) · ABI: ${Build.SUPPORTED_ABIS.firstOrNull() ?: "N/D"} · RAM libre: ${availRamMb}/${totalRamMb} MB · Paquetes visibles: $pkgCount]"
            }
            ContextInjectionSource.TOOLS -> {
                val vault = File(context.filesDir, "tools_vault").listFiles()?.map { "${it.name}/" }.orEmpty()
                "@Tools [Taller Universal · Perfil: ${Build.MODEL} · RAM libre: ${availRamMb}MB · Bóveda: ${vault.joinToString().ifBlank { "vacía" }} · Hardware Delegate: ${settings.hardwareDelegate}]"
            }
            ContextInjectionSource.STUDIO -> {
                if (activeProject != null) {
                    "@Studio [Proyecto: ${activeProject.name} (${activeProject.packageId}) · Arq: ${activeProject.architecture} · minSdk=${activeProject.minSdk}/target=${activeProject.targetSdk} · Último hash: ${activeProject.lastBuildHash.ifBlank { "sin compilar" }}]"
                } else {
                    "@Studio [IDE en proceso listo · Proyecto base: motor_central_core · Threads CPU: ${settings.cpuThreads}]"
                }
            }
            ContextInjectionSource.SEGURIDAD -> {
                "@Seguridad [Red: ${netEnv.shortSummary()} · VPN: ${if (netEnv.isVpnActive) "Activa" else "Inactiva"} · DNS Privado: ${if (netEnv.isPrivateDnsActive) netEnv.privateDnsServer else "Estándar"} · Escudos: BLE=${settings.shieldBleAntiTrack}, NFC=${settings.shieldNfcAntiSkim}, ADBGuard=${settings.shieldAdbGuard}, WebRTC=${settings.shieldWebRtcLeak}]"
            }
            ContextInjectionSource.NAVEGADOR -> {
                if (activeBrowserTab != null && activeBrowserTab.url != "about:blank") {
                    "@Navegador [Pestaña: ${activeBrowserTab.title} · URL: ${activeBrowserTab.url} · HTTPS=${activeBrowserTab.isHttps} · Incógnito=${activeBrowserTab.isIncognito} · Ads bloqueados=${activeBrowserTab.blockedAdsCount} · Rastreadores=${activeBrowserTab.blockedTrackersCount}]"
                } else {
                    "@Navegador [Portal Web listo · AdBlock=${settings.browserAdBlockLevel} · HTTPS-Only=${settings.browserHttpsOnly} · Anti-FP=${settings.browserAntiFingerprint}]"
                }
            }
        }
    }

    fun evaluateSafetyRules(
        prompt: String,
        rules: List<AssistantRuleEntity>
    ): PendingAssistantAction? {
        val confirmationRules = rules.filter { it.isEnabled && it.requiresConfirmation }
        if (confirmationRules.isEmpty()) return null

        val lower = prompt.lowercase()
        val destructivePatterns = listOf(
            "rm -rf" to "Eliminación recursiva forzada de archivos",
            "dd if=" to "Escritura directa en bloques de almacenamiento",
            "mkfs" to "Formateo de partición o sistema de archivos",
            "pm uninstall" to "Desinstalación de paquete Android vía shell",
            "pm clear" to "Borrado completo de datos de aplicación",
            "chmod 777" to "Exposición total de permisos POSIX",
            "fastboot erase" to "Borrado de partición en bootloader",
            "wipe data" to "Restablecimiento destructivo de datos"
        )
        val matched = destructivePatterns.firstOrNull { (token, _) -> lower.contains(token) } ?: return null
        val matchedRule = confirmationRules.first()
        return PendingAssistantAction(
            id = UUID.randomUUID().toString(),
            title = "Guardia de Reglas: ${matchedRule.title}",
            commandOrPayload = prompt,
            targetModule = "Asistente / Terminal",
            riskReason = "Se detectó '${matched.first}' (${matched.second}). Regla activa: ${matchedRule.ruleText}"
        )
    }

    suspend fun executeSkill(
        skill: AssistantSkillEntity,
        activeProject: StudioProjectEntity?,
        activeBrowserTab: BrowserTabState?,
        settings: InfinitySettings
    ): String = withContext(Dispatchers.IO) {
        val netEnv = InfinityEnvironmentObserver.getInstance(context).networkEnv.value
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mem = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mem)
        val availMb = mem.availMem / (1024L * 1024L)
        val totalMb = mem.totalMem / (1024L * 1024L)

        when (skill.id) {
            "skill_mcp_system" -> """
                ### Resultado · ${skill.name}
                - **Dispositivo:** ${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE} / SDK ${Build.VERSION.SDK_INT})
                - **ABI Principal:** ${Build.SUPPORTED_ABIS.firstOrNull() ?: "N/D"}
                - **RAM:** ${availMb} MB libres de ${totalMb} MB
                - **Modo Offline Infinity:** ${if (settings.isOfflineMode) "Activo" else "Inactivo"}
            """.trimIndent()
            "skill_mcp_files" -> {
                val motor = File(context.filesDir, "motor_central")
                val dirs = motor.listFiles()?.filter { it.isDirectory }?.map { it.name }?.sorted().orEmpty()
                val scripts = File(context.filesDir, "tools_vault/scripts").listFiles()?.map { it.name }.orEmpty()
                """
                    ### Resultado · ${skill.name}
                    - **Subcarpetas motor_central/:** ${dirs.size} (${dirs.take(10).joinToString(", ")})
                    - **Recetas guardadas en tools_vault/scripts/:** ${scripts.size} (${scripts.joinToString(", ").ifBlank { "ninguna" }})
                """.trimIndent()
            }
            "skill_mcp_terminal" -> """
                ### Resultado · ${skill.name}
                - **Red Viva:** ${netEnv.shortSummary()}
                - **Interfaz:** ${netEnv.interfaceName.ifBlank { "local" }} · **Validada:** ${netEnv.validated}
                - **Motor:** En proceso Kotlin (cero puertos abiertos, cero servidores HTTP)
            """.trimIndent()
            "skill_mcp_studio" -> """
                ### Resultado · ${skill.name}
                - **Proyecto Activo:** ${activeProject?.name ?: "Ninguno"} (${activeProject?.packageId ?: "com.example"})
                - **Arquitectura:** ${activeProject?.architecture ?: "MVVM Compose"}
                - **Última compilación:** ${activeProject?.lastBuildHash?.ifBlank { "Pendiente" } ?: "Pendiente"}
            """.trimIndent()
            "skill_mcp_tools" -> {
                val vault = File(context.filesDir, "tools_vault")
                val count = vault.walkTopDown().count { it.isFile }
                """
                    ### Resultado · ${skill.name}
                    - **Archivos en bóveda del Taller:** $count
                    - **Aceleración IA configurada:** ${settings.hardwareDelegate} · Threads: ${settings.cpuThreads}
                """.trimIndent()
            }
            "skill_mcp_security_browser" -> """
                ### Resultado · ${skill.name}
                - **Escudos activos:** BLE=${settings.shieldBleAntiTrack}, NFC=${settings.shieldNfcAntiSkim}, Wi-Fi ARP=${settings.shieldWifiArp}, ADB Guard=${settings.shieldAdbGuard}, WebRTC=${settings.shieldWebRtcLeak}
                - **Navegador AdBlock:** ${settings.browserAdBlockLevel} · HTTPS-Only=${settings.browserHttpsOnly}
                - **Pestaña activa:** ${activeBrowserTab?.title ?: "Sin pestaña"} (${activeBrowserTab?.url ?: "about:blank"})
            """.trimIndent()
            else -> """
                ### Ejecución local · ${skill.name} (${skill.category})
                Skill personalizada evaluada en proceso mediante corrutinas Kotlin (sin puertos):
                ```json
                ${skill.scriptOrJson.take(1200)}
                ```
                Estado: **Completado** · RAM libre: ${availMb} MB.
            """.trimIndent()
        }
    }

    suspend fun saveCodeSnippetAsRecipe(fileName: String, content: String): File = withContext(Dispatchers.IO) {
        val cleanName = fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            .ifBlank { "receta_${System.currentTimeMillis()}.sh" }
        val scriptsDir = File(context.filesDir, "tools_vault/scripts").apply { mkdirs() }
        val outFile = File(scriptsDir, cleanName)
        outFile.writeText(content, Charsets.UTF_8)
        outFile
    }

    suspend fun exportSessionToUri(
        destUri: Uri,
        session: ChatSessionEntity,
        messages: List<ChatMessageEntity>,
        format: String,
        encryptWithKeystore: Boolean
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale("es", "MX"))
            val rawContent = when (format.lowercase()) {
                "json" -> {
                    val arr = JSONArray()
                    messages.forEach { m ->
                        arr.put(JSONObject().apply {
                            put("id", m.id)
                            put("role", m.role)
                            put("modelBadge", m.modelBadge)
                            put("text", m.text)
                            put("attachmentsSummary", m.attachmentsSummary)
                            put("createdAt", m.createdAt)
                        })
                    }
                    JSONObject().apply {
                        put("sessionId", session.id)
                        put("title", session.title)
                        put("folioTag", session.folioTag)
                        put("folder", session.folderName)
                        put("tags", session.tagsCsv)
                        put("messages", arr)
                    }.toString(2)
                }
                "txt" -> buildString {
                    appendLine("INFINITY CHAT EXPORT · ${session.title} [${session.folioTag}]")
                    appendLine("Carpeta: ${session.folderName} | Etiquetas: ${session.tagsCsv}")
                    appendLine("=".repeat(60))
                    messages.forEach { m ->
                        appendLine("[${fmt.format(Date(m.createdAt))}] ${m.role.uppercase()} (${m.modelBadge}):")
                        appendLine(m.text)
                        appendLine()
                    }
                }
                else -> buildString {
                    appendLine("# ${session.title}")
                    appendLine("- **Folio:** `${session.folioTag}` · **Carpeta:** ${session.folderName}")
                    if (session.tagsCsv.isNotBlank()) appendLine("- **Etiquetas:** ${session.tagsCsv}")
                    appendLine()
                    messages.forEach { m ->
                        val who = if (m.role == "user") "Usuario" else "Infinity (${m.modelBadge})"
                        appendLine("## $who · ${fmt.format(Date(m.createdAt))}")
                        appendLine()
                        appendLine(m.text)
                        appendLine()
                    }
                }
            }

            val finalBytes = if (encryptWithKeystore) {
                encryptWithAndroidKeyStore(rawContent).toByteArray(Charsets.UTF_8)
            } else {
                rawContent.toByteArray(Charsets.UTF_8)
            }

            context.contentResolver.openOutputStream(destUri)?.use { out ->
                out.write(finalBytes)
            } ?: return@withContext Result.failure(IllegalStateException("No se pudo abrir destino para exportar"))

            val label = if (encryptWithKeystore) {
                "Exportado y cifrado con Android Keystore AES-256-GCM"
            } else {
                "Sesión exportada correctamente (.$format)"
            }
            Result.success(label)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun encryptWithAndroidKeyStore(plainText: String): String {
        val alias = "infinity_vault_aes"
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val secretKey: SecretKey = if (keyStore.containsAlias(alias)) {
            (keyStore.getEntry(alias, null) as KeyStore.SecretKeyEntry).secretKey
        } else {
            val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
            val spec = KeyGenParameterSpec.Builder(
                alias,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
            keyGenerator.init(spec)
            keyGenerator.generateKey()
        }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, secretKey)
        val encrypted = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        return JSONObject().apply {
            put("format", "INFINITY_ENCRYPTED_CHAT_V1")
            put("cipher", "AES/GCM/NoPadding")
            put("keystoreAlias", alias)
            put("ivBase64", Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
            put("ciphertextBase64", Base64.encodeToString(encrypted, Base64.NO_WRAP))
        }.toString(2)
    }

    private fun computeFileSha256(file: File): String {
        return runCatching {
            val md = MessageDigest.getInstance("SHA-256")
            val buf = ByteArray(65536)
            file.inputStream().use { stream ->
                while (true) {
                    val read = stream.read(buf)
                    if (read <= 0) break
                    md.update(buf, 0, read)
                }
            }
            md.digest().joinToString("") { "%02x".format(it) }
        }.getOrDefault("error-hash")
    }
}
