package com.example.startup

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.StatFs
import android.speech.SpeechRecognizer
import androidx.core.content.ContextCompat
import androidx.work.WorkManager
import com.example.core.connections.ConnectionVaultManager
import com.example.core.rmee.RmeeRegistry
import com.example.core.storage.TieredStorageManager
import com.example.core.updater.InfinityUpdaterManager
import com.example.data.assistant.AssistantCoreEngine
import com.example.data.local.InfinityDatabase
import com.example.data.local.PreferencesRepository
import com.example.data.network.InfinityEnvironmentObserver
import com.example.data.rag.OfflineRagEngine
import com.example.data.studio.StudioEngineRepository
import com.example.data.terminal.TerminalEngineRepository
import com.example.data.tools.ToolsWorkshopRepository
import com.example.domain.model.StudioCatalog
import com.example.service.InfinityNotificationHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import org.json.JSONArray
import org.json.JSONObject
import rikka.shizuku.Shizuku
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.KeyStore
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Ejecuta comprobaciones y descargas reales (sin temporizadores fijos ni mocks)
 * para preparar almacenamiento, librerías, modelos locales, Room, DataStore,
 * servicios y conectividad antes de entrar a Infinity.
 */
class InfinityStartupManager(private val context: Context) {

    private val appContext = context.applicationContext
    private val queueFile = File(appContext.filesDir, "motor_central/authorized_downloads.json")
    private val verificationLogFile = File(appContext.filesDir, "motor_central/startup_verification.log")
    private val timeFmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)

    fun loadDownloadQueue(): List<AuthorizedDownloadTask> {
        if (!queueFile.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(queueFile.readText())
            (0 until arr.length()).map { idx ->
                val obj = arr.getJSONObject(idx)
                AuthorizedDownloadTask(
                    id = obj.getString("id"),
                    displayName = obj.getString("displayName"),
                    url = obj.getString("url"),
                    targetRelativePath = obj.getString("targetRelativePath"),
                    expectedSha256 = obj.optString("expectedSha256").takeIf { it.isNotBlank() },
                    authorizedByUser = obj.optBoolean("authorizedByUser", true),
                    downloadedBytes = obj.optLong("downloadedBytes", 0L),
                    totalBytes = obj.optLong("totalBytes", -1L),
                    status = obj.optString("status", "PENDIENTE"),
                    errorMessage = obj.optString("errorMessage").takeIf { it.isNotBlank() }
                )
            }
        }.getOrDefault(emptyList())
    }

    fun saveDownloadQueue(tasks: List<AuthorizedDownloadTask>) {
        queueFile.parentFile?.mkdirs()
        val arr = JSONArray()
        tasks.forEach { t ->
            arr.put(JSONObject().apply {
                put("id", t.id)
                put("displayName", t.displayName)
                put("url", t.url)
                put("targetRelativePath", t.targetRelativePath)
                put("expectedSha256", t.expectedSha256 ?: "")
                put("authorizedByUser", t.authorizedByUser)
                put("downloadedBytes", t.downloadedBytes)
                put("totalBytes", t.totalBytes)
                put("status", t.status)
                put("errorMessage", t.errorMessage ?: "")
            })
        }
        queueFile.writeText(arr.toString(2))
    }

    fun enqueueAuthorizedDownload(
        displayName: String,
        url: String,
        targetRelativePath: String,
        expectedSha256: String? = null
    ): List<AuthorizedDownloadTask> {
        val cleanUrl = url.trim()
        require(cleanUrl.startsWith("https://") || cleanUrl.startsWith("http://")) {
            "URL inválida: debe iniciar con https:// o http://"
        }
        val cleanRel = targetRelativePath.trim().trimStart('/')
        require(!cleanRel.contains("..") && cleanRel.isNotBlank()) {
            "Ruta relativa inválida"
        }
        val existing = loadDownloadQueue().toMutableList()
        val task = AuthorizedDownloadTask(
            id = "dl_${System.currentTimeMillis()}",
            displayName = displayName.ifBlank { cleanRel.substringAfterLast('/') },
            url = cleanUrl,
            targetRelativePath = cleanRel,
            expectedSha256 = expectedSha256?.trim()?.lowercase()?.takeIf { it.length == 64 },
            authorizedByUser = true,
            status = "AUTORIZADO"
        )
        existing.removeAll { it.targetRelativePath == cleanRel }
        existing.add(task)
        saveDownloadQueue(existing)
        return existing
    }

    fun removeDownloadTask(id: String): List<AuthorizedDownloadTask> {
        val list = loadDownloadQueue()
        val target = list.firstOrNull { it.id == id }
        if (target != null) {
            val partFile = File(appContext.filesDir, "${target.targetRelativePath}.part")
            if (partFile.exists()) partFile.delete()
        }
        val remaining = list.filterNot { it.id == id }
        saveDownloadQueue(remaining)
        return remaining
    }

    fun readVerificationLogs(): List<String> {
        if (!verificationLogFile.exists()) return emptyList()
        return runCatching {
            verificationLogFile.readLines().takeLast(60).reversed()
        }.getOrDefault(emptyList())
    }

    private fun appendLog(line: String) {
        runCatching {
            verificationLogFile.parentFile?.mkdirs()
            verificationLogFile.appendText("[${timeFmt.format(Date())}] $line\n")
        }
    }

    fun runInitializationFlow(): Flow<StartupBootState> = flow {
        val startedMs = System.currentTimeMillis()
        val totalSteps = 10
        val components = mutableListOf<StartupComponentStatus>()
        val warnings = mutableListOf<String>()
        val sessionLogs = mutableListOf<String>()

        // Emisor directo dentro del Flow builder usando emit
        suspend fun publish(
            stepIndex: Int,
            taskTitle: String,
            activeDl: AuthorizedDownloadTask? = null,
            dlQueue: List<AuthorizedDownloadTask> = loadDownloadQueue(),
            customFraction: Float? = null,
            percentOverride: Int? = null,
            completed: Boolean = false,
            canContinue: Boolean = false,
            fatal: String? = null
        ) {
            val fraction = (customFraction ?: (stepIndex.toFloat() / totalSteps.toFloat())).coerceIn(0f, 1f)
            val pct = if (activeDl != null && activeDl.totalBytes <= 0L) {
                percentOverride
            } else {
                percentOverride ?: (fraction * 100f).toInt().coerceIn(0, 100)
            }
            emit(
                StartupBootState(
                    isRunning = !completed,
                    isCompleted = completed,
                    canContinueToApp = canContinue,
                    currentTaskTitle = taskTitle,
                    progressFraction = fraction,
                    calculablePercent = pct,
                    completedSteps = stepIndex.coerceIn(0, totalSteps),
                    totalSteps = totalSteps,
                    components = components.toList(),
                    warnings = warnings.distinct(),
                    activeDownload = activeDl,
                    downloadQueue = dlQueue,
                    downloadLogs = (sessionLogs + readVerificationLogs()).distinct().take(40),
                    totalElapsedMs = System.currentTimeMillis() - startedMs,
                    fatalError = fatal
                )
            )
        }

        try {
            InfinityCrashTracker.install(appContext)
            publish(0, "Verificando almacenamiento interno y rutas críticas…")

            // 1. Almacenamiento y directorios
            val requiredDirs = listOf(
                "motor_central/ia_locales/modelos",
                "motor_central/ia_locales/embeddings",
                "studio_workspace",
                "tools_vault",
                "portal_web",
                "voice_notes",
                "media_sanitized",
                "archivo_downloads",
                "system_apks",
                "home"
            )
            var dirErrors = 0
            requiredDirs.forEach { rel ->
                val d = File(appContext.filesDir, rel)
                if (!d.exists() && !d.mkdirs()) dirErrors++
            }
            val stat = StatFs(appContext.filesDir.absolutePath)
            val freeMb = stat.availableBytes / (1024L * 1024L)
            if (dirErrors == 0) {
                components += StartupComponentStatus(
                    id = "storage_dirs",
                    title = "Almacenamiento y directorios internos",
                    category = "Almacenamiento",
                    status = if (freeMb < 64L) ComponentCheckStatus.PARCIAL else ComponentCheckStatus.LISTO,
                    detail = "${requiredDirs.size} rutas verificadas · ${freeMb} MB libres en filesDir",
                    isEssential = true,
                    actionHint = if (freeMb < 64L) "Espacio bajo (<64 MB); libera espacio antes de descargar modelos." else null
                )
                if (freeMb < 64L) warnings += "Espacio interno bajo: ${freeMb} MB disponibles."
            } else {
                components += StartupComponentStatus(
                    id = "storage_dirs",
                    title = "Almacenamiento interno",
                    category = "Almacenamiento",
                    status = ComponentCheckStatus.ERROR,
                    detail = "No se pudieron crear $dirErrors subdirectorios en filesDir",
                    isEssential = true
                )
            }
            appendLog("Almacenamiento verificado: ${freeMb} MB libres")
            publish(1, "Comprobando librerías AndroidX, Kotlin y nativas JNI…")

            // 2. Librerías, dependencias y nativos (.so)
            val coreClasses = listOf(
                "Room" to "androidx.room.Room",
                "DataStore" to "androidx.datastore.preferences.core.Preferences",
                "WorkManager" to "androidx.work.WorkManager",
                "Coil" to "coil.Coil",
                "ShizukuAPI" to "rikka.shizuku.Shizuku",
                "Coroutines" to "kotlinx.coroutines.Dispatchers"
            )
            val presentCore = coreClasses.filter { (_, cls) ->
                runCatching { Class.forName(cls) }.isSuccess
            }.map { it.first }
            val missingCore = coreClasses.map { it.first } - presentCore.toSet()

            val nativeDirPath = appContext.applicationInfo.nativeLibraryDir
            val nativeSoFiles = if (!nativeDirPath.isNullOrBlank()) {
                File(nativeDirPath).listFiles()?.filter { it.extension == "so" }?.map { it.name }.orEmpty()
            } else {
                emptyList()
            }
            val hasAiNativeJni = nativeSoFiles.any {
                it.contains("mediapipe", true) || it.contains("llm", true) ||
                    it.contains("llama", true) || it.contains("litert", true) ||
                    it.contains("tensorflowlite", true)
            }

            components += StartupComponentStatus(
                id = "libraries_deps",
                title = "Librerías base (${presentCore.size}/${coreClasses.size})",
                category = "Librerías",
                status = if (missingCore.isEmpty()) ComponentCheckStatus.LISTO else ComponentCheckStatus.ERROR,
                detail = if (missingCore.isEmpty()) {
                    "Activas: ${presentCore.joinToString(", ")}"
                } else {
                    "Faltan: ${missingCore.joinToString(", ")}"
                },
                isEssential = true
            )
            components += StartupComponentStatus(
                id = "native_ai_jni",
                title = "Runtime JNI local (MediaPipe / LiteRT / llama.cpp)",
                category = "IA Local",
                status = if (hasAiNativeJni) ComponentCheckStatus.LISTO else ComponentCheckStatus.PARCIAL,
                detail = if (hasAiNativeJni) {
                    "Librerías .so detectadas: ${nativeSoFiles.joinToString(", ")}"
                } else {
                    "Sin binarios .so C++ JNI empaquetados (${nativeSoFiles.size} .so presentes). El asistente usa pipeline Kotlin local sin puertos."
                },
                isEssential = false,
                actionHint = if (!hasAiNativeJni) "Opcional: la app funciona con orquestación Kotlin local sin runtime C++." else null
            )
            if (!hasAiNativeJni) {
                warnings += "Motor C++ MediaPipe/LiteRT (.so) no incluido en este APK: se usará orquestación local determinística."
            }
            publish(2, "Inicializando Room Database y preferencias DataStore…")

            // 3. Base de datos Room y DataStore
            val prefsRepo = PreferencesRepository(appContext)
            val settings = prefsRepo.settingsFlow.first()
            val db = InfinityDatabase.getInstance(appContext)
            val dao = db.infinityDao()
            val existingSessionsCount = dao.observeSessions().first().size
            val studioProjectsCount = dao.countProjects()
            components += StartupComponentStatus(
                id = "database_datastore",
                title = "Base de datos Room y DataStore",
                category = "Persistencia",
                status = ComponentCheckStatus.LISTO,
                detail = "Room operativo ($existingSessionsCount sesiones, $studioProjectsCount proyectos) · Tema '${settings.themePreset}'",
                isEssential = true
            )
            publish(3, "Preparando repositorios, WorkManager y canales de notificación…")

            // 4. Servicios, repositorios y orquestador
            InfinityNotificationHelper.ensureChannels(appContext)
            val studioRepo = StudioEngineRepository(appContext, dao)
            studioRepo.ensureStudioSeeded()
            val toolsRepo = ToolsWorkshopRepository(appContext, dao)
            toolsRepo.ensureSeeded()
            val termRepo = TerminalEngineRepository(appContext)
            termRepo.ensureEnvironmentReady()
            val assistantEngine = AssistantCoreEngine(appContext, dao)
            assistantEngine.ensureSeeded()
            val ragEngine = OfflineRagEngine(appContext, dao)
            ragEngine.ensureSeeded()
            val connVault = ConnectionVaultManager(appContext, dao)
            connVault.ensureSeeded()
            val storageTiers = TieredStorageManager(appContext, dao, prefsRepo)
            storageTiers.ensureTierDirectories()
            val rmeeRegistry = RmeeRegistry(appContext, dao)
            rmeeRegistry.refreshAll(settings)
            val wmReady = runCatching { WorkManager.getInstance(appContext); true }.getOrDefault(false)

            val am = appContext.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            val memInfo = ActivityManager.MemoryInfo()
            am.getMemoryInfo(memInfo)
            val availRamMb = memInfo.availMem / (1024L * 1024L)
            val totalRamMb = memInfo.totalMem / (1024L * 1024L)

            components += StartupComponentStatus(
                id = "orchestrator_services",
                title = "Orquestador Infinity, Studio, Tools y WorkManager",
                category = "Servicios",
                status = if (wmReady) ComponentCheckStatus.LISTO else ComponentCheckStatus.PARCIAL,
                detail = "RAM libre ${availRamMb}/${totalRamMb} MB · WorkManager=${if (wmReady) "OK" else "N/D"}",
                isEssential = true
            )
            publish(4, "Verificando descargas autorizadas de librerías y modelos…")

            // 5. Descargas reales autorizadas (reanudables, omite archivos completos verificados)
            val queue = loadDownloadQueue().toMutableList()
            val activeQueueTasks = queue.filter { it.authorizedByUser && it.status != "COMPLETADO" }
            if (activeQueueTasks.isEmpty()) {
                val verifiedCount = queue.count { it.status == "COMPLETADO" }
                val msg = if (verifiedCount > 0) {
                    "$verifiedCount archivo(s) verificados completos (sin re-descarga innecesaria)."
                } else {
                    "Sin descargas pendientes en cola."
                }
                sessionLogs += msg
                components += StartupComponentStatus(
                    id = "authorized_downloads",
                    title = "Cola de descargas autorizadas",
                    category = "Descargas",
                    status = ComponentCheckStatus.LISTO,
                    detail = msg,
                    isEssential = false
                )
            } else {
                var allDlOk = true
                for (index in queue.indices) {
                    val item = queue[index]
                    if (!item.authorizedByUser || item.status == "COMPLETADO") continue
                    if (settings.isOfflineMode) {
                        val paused = item.copy(status = "PAUSADO_OFFLINE", errorMessage = "Modo Offline activo")
                        queue[index] = paused
                        saveDownloadQueue(queue)
                        allDlOk = false
                        warnings += "Descarga '${item.displayName}' pausada porque el Modo Offline está activado."
                        continue
                    }

                    val targetFile = File(appContext.filesDir, item.targetRelativePath)
                    targetFile.parentFile?.mkdirs()
                    // Evita re-descargar si ya está completo y verificado
                    if (targetFile.exists() && targetFile.length() > 0L && verifyFileSha256(targetFile, item.expectedSha256)) {
                        val skipped = item.copy(
                            downloadedBytes = targetFile.length(),
                            totalBytes = targetFile.length(),
                            status = "COMPLETADO",
                            errorMessage = null
                        )
                        queue[index] = skipped
                        saveDownloadQueue(queue)
                        val logMsg = "Omitida descarga '${item.displayName}': archivo ya completo y verificado (${targetFile.length() / 1024} KB)."
                        sessionLogs += logMsg
                        appendLog(logMsg)
                        continue
                    }

                    val dlResult = performResumableDownload(item, targetFile) { updated ->
                        queue[index] = updated
                        val pct = updated.progressPercent
                        val base = 4f / totalSteps.toFloat()
                        val dlSpan = 1f / totalSteps.toFloat()
                        val stepFraction = if (pct != null) base + dlSpan * (pct / 100f) else base + dlSpan * 0.5f
                        publish(
                            stepIndex = 4,
                            taskTitle = "Descargando ${updated.displayName}…",
                            activeDl = updated,
                            dlQueue = queue.toList(),
                            customFraction = stepFraction,
                            percentOverride = pct
                        )
                    }
                    queue[index] = dlResult
                    saveDownloadQueue(queue)
                    if (dlResult.status == "COMPLETADO") {
                        val logMsg = "Descargado '${dlResult.displayName}' (${dlResult.downloadedBytes / 1024} KB)"
                        sessionLogs += logMsg
                        appendLog(logMsg)
                    } else {
                        allDlOk = false
                        val errMsg = "Fallo en '${dlResult.displayName}': ${dlResult.errorMessage ?: dlResult.status}"
                        sessionLogs += errMsg
                        appendLog(errMsg)
                        warnings += errMsg
                    }
                }
                components += StartupComponentStatus(
                    id = "authorized_downloads",
                    title = "Descargas autorizadas (${queue.size})",
                    category = "Descargas",
                    status = if (allDlOk) ComponentCheckStatus.DESCARGADO else ComponentCheckStatus.PARCIAL,
                    detail = if (allDlOk) "Descargas completadas y verificadas." else "Algunas descargas requieren reanudación o red.",
                    isEssential = false
                )
            }
            publish(5, "Escaneando modelos de IA locales y embeddings en filesDir…", activeDl = null)

            // 6. Verificación de modelos de IA locales
            val detectedModels = assistantEngine.scanOnDeviceModels(settings, null)
            val modelDirFiles = File(appContext.filesDir, "motor_central/ia_locales/modelos")
                .listFiles()?.filter { it.isFile && !it.name.endsWith(".part") }.orEmpty()
            val embedDirFiles = File(appContext.filesDir, "motor_central/ia_locales/embeddings")
                .listFiles()?.filter { it.isFile && !it.name.endsWith(".part") }.orEmpty()
            val selectedExists = modelDirFiles.any { it.name == settings.activeLocalModel }
            val hasAnyWeights = modelDirFiles.isNotEmpty()

            components += StartupComponentStatus(
                id = "local_ai_models",
                title = "Modelos de IA locales (${modelDirFiles.size} pesos, ${embedDirFiles.size} embeddings)",
                category = "IA Local",
                status = if (hasAnyWeights && selectedExists) ComponentCheckStatus.LISTO else ComponentCheckStatus.PARCIAL,
                detail = when {
                    hasAnyWeights && selectedExists -> "Modelo '${settings.activeLocalModel}' verificado (${detectedModels.size} registrados)"
                    hasAnyWeights -> "${modelDirFiles.size} archivo(s) encontrados, pero falta '${settings.activeLocalModel}'"
                    else -> "No hay archivos .gguf/.tflite/.task importados en filesDir/motor_central/ia_locales/modelos"
                },
                isEssential = false,
                actionHint = if (!hasAnyWeights) "Importa un modelo desde Chat -> Workbench (Modelos) o agrega una URL en Cola de Descargas." else null
            )
            if (!hasAnyWeights) {
                warnings += "Sin pesos de modelo IA local importados todavía (puedes importarlos cuando quieras desde Workbench)."
            }
            publish(6, "Comprobando conectividad, red y conectores MCP…")

            // 7. Conexiones e integraciones
            val envObs = InfinityEnvironmentObserver.getInstance(appContext)
            envObs.refreshSnapshot("Inicialización Infinity")
            val netEnv = envObs.networkEnv.value
            val connectors = dao.observeConnectors().first()
            val enabledConnectors = connectors.count { it.isEnabled }
            val shizukuInstalled = runCatching {
                appContext.packageManager.getPackageInfo("moe.shizuku.privileged.api", 0)
                true
            }.getOrDefault(false)
            val shizukuAlive = runCatching { Shizuku.pingBinder() }.getOrDefault(false)

            components += StartupComponentStatus(
                id = "network_integrations",
                title = "Conectividad e integraciones (${enabledConnectors}/${connectors.size} MCP)",
                category = "Conexiones",
                status = when {
                    settings.isOfflineMode -> ComponentCheckStatus.LISTO
                    netEnv.isConnected -> ComponentCheckStatus.LISTO
                    else -> ComponentCheckStatus.PARCIAL
                },
                detail = "${netEnv.shortSummary()} · ${if (settings.isOfflineMode) "Aislamiento Offline" else "Online controlado"} · Shizuku=${if (shizukuAlive) "Binder activo" else if (shizukuInstalled) "Instalado (inactivo)" else "No instalado"}",
                isEssential = false
            )
            publish(7, "Verificando permisos y sensores/voz del dispositivo…")

            // 8. Permisos y hardware auxiliar
            val speechAvailable = SpeechRecognizer.isRecognitionAvailable(appContext)
            val notifGranted = InfinityNotificationHelper.hasNotificationPermission(appContext)
            val micGranted = ContextCompat.checkSelfPermission(
                appContext,
                android.Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            val usbHostFeature = appContext.packageManager.hasSystemFeature(PackageManager.FEATURE_USB_HOST)

            components += StartupComponentStatus(
                id = "permissions_capabilities",
                title = "Permisos esenciales y capacidades nativas",
                category = "Permisos",
                status = ComponentCheckStatus.LISTO,
                detail = "Notificaciones=${if (notifGranted) "Concedido" else "Pendiente"} · Micrófono=${if (micGranted) "Concedido" else "Bajo demanda"} · Reconocimiento voz=${if (speechAvailable) "Sí" else "No"} · USB Host=${if (usbHostFeature) "Sí" else "No"}",
                isEssential = true,
                actionHint = if (!notifGranted) "Concede notificaciones en Ajustes cuando actives alertas." else null
            )
            publish(8, "Verificando temas visuales, KeyStore y registro de fallos…")

            // 9. Temas visuales, KeyStore y CrashTracker
            val keystoreReady = runCatching {
                KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
                true
            }.getOrDefault(false)
            val lastCrash = InfinityCrashTracker.readLastCrash(appContext)
            val activeThemeValid = StudioCatalog.metallicThemes.any { it.id == settings.themePreset } || settings.themePreset == "CUSTOM"

            components += StartupComponentStatus(
                id = "themes_security",
                title = "10 Temas metálicos y KeyStore local",
                category = "Seguridad & UI",
                status = if (keystoreReady && activeThemeValid) ComponentCheckStatus.LISTO else ComponentCheckStatus.PARCIAL,
                detail = "${StudioCatalog.metallicThemes.size} temas listos (activo: ${settings.themePreset}) · AndroidKeyStore=${if (keystoreReady) "OK" else "Software fallback"}",
                isEssential = true
            )
            if (lastCrash != null) {
                warnings += "Se detectó una traza real de cierre previo guardada para análisis en Studio -> QA."
            }
            publish(9, "Comprobando actualizaciones locales e integridad final…")

            // 10. Verificación final de versión y actualizaciones locales
            val pkgInfo = appContext.packageManager.getPackageInfo(appContext.packageName, 0)
            val versionName = pkgInfo.versionName ?: "1.0"
            val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) pkgInfo.longVersionCode else @Suppress("DEPRECATION") pkgInfo.versionCode.toLong()
            val lastVersionFile = File(appContext.filesDir, "motor_central/last_boot_version.txt")
            val prevVersion = if (lastVersionFile.exists()) lastVersionFile.readText().trim() else null
            val currentTag = "$versionName ($versionCode)"
            lastVersionFile.writeText(currentTag)
            val updateMsg = when {
                prevVersion == null -> "Primera inicialización v$currentTag"
                prevVersion != currentTag -> "Actualizado de $prevVersion a v$currentTag"
                else -> "Versión v$currentTag íntegra"
            }

            val updaterMgr = InfinityUpdaterManager(appContext, prefsRepo)
            val updaterState = updaterMgr.verifyInstalledIntegrity()
            val tierReport = storageTiers.inspectAllTiers()

            components += StartupComponentStatus(
                id = "updates_integrity",
                title = "Integridad de versión, RMEE y 4 Niveles",
                category = "Sistema",
                status = ComponentCheckStatus.LISTO,
                detail = "$updateMsg · ${updaterState.lastStatus} · ${tierReport.conciseSummary()} · ${CoreSystemSummary(components)}",
                isEssential = true
            )
            appendLog("Inicialización completada en ${System.currentTimeMillis() - startedMs} ms ($updateMsg)")

            val hasEssentialFailure = components.any { it.isEssential && it.status == ComponentCheckStatus.ERROR }
            publish(
                stepIndex = 10,
                taskTitle = if (hasEssentialFailure) {
                    "Inicialización con errores esenciales"
                } else {
                    "Infinity listo (${System.currentTimeMillis() - startedMs} ms)"
                },
                customFraction = 1f,
                percentOverride = 100,
                completed = true,
                canContinue = !hasEssentialFailure
            )
        } catch (t: Throwable) {
            appendLog("Error crítico durante inicialización: ${t.localizedMessage}")
            emit(
                StartupBootState(
                    isRunning = false,
                    isCompleted = true,
                    canContinueToApp = true,
                    currentTaskTitle = "Error durante verificación inicial",
                    progressFraction = 1f,
                    calculablePercent = 100,
                    completedSteps = totalSteps,
                    totalSteps = totalSteps,
                    components = components,
                    warnings = warnings + (t.localizedMessage ?: t.javaClass.simpleName),
                    downloadQueue = loadDownloadQueue(),
                    downloadLogs = readVerificationLogs(),
                    totalElapsedMs = System.currentTimeMillis() - startedMs,
                    fatalError = t.localizedMessage ?: t.javaClass.simpleName
                )
            )
        }
    }.flowOn(Dispatchers.IO)

    private fun CoreSystemSummary(list: List<StartupComponentStatus>): String {
        val ok = list.count { it.status == ComponentCheckStatus.LISTO || it.status == ComponentCheckStatus.DESCARGADO }
        val opt = list.count { it.status == ComponentCheckStatus.PARCIAL }
        return "$ok listos, $opt opcionales"
    }

    private suspend fun performResumableDownload(
        task: AuthorizedDownloadTask,
        targetFile: File,
        onProgress: suspend (AuthorizedDownloadTask) -> Unit
    ): AuthorizedDownloadTask {
        val partFile = File(targetFile.parentFile, "${targetFile.name}.part")
        var existingBytes = if (partFile.exists()) partFile.length() else 0L
        var conn: HttpURLConnection? = null
        return try {
            val urlObj = URL(task.url)
            conn = (urlObj.openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 25_000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "InfinityAOS/1.0 Android")
                if (existingBytes > 0L) {
                    setRequestProperty("Range", "bytes=$existingBytes-")
                }
            }
            val code = conn.responseCode
            val appendMode = (code == HttpURLConnection.HTTP_PARTIAL && existingBytes > 0L)
            if (!appendMode) {
                existingBytes = 0L
            }
            if (code !in listOf(HttpURLConnection.HTTP_OK, HttpURLConnection.HTTP_PARTIAL)) {
                if (code == 416 && partFile.exists() && partFile.length() > 0L) {
                    // Range already satisfied -> finalize
                    partFile.renameTo(targetFile)
                    return task.copy(
                        downloadedBytes = targetFile.length(),
                        totalBytes = targetFile.length(),
                        status = "COMPLETADO"
                    )
                }
                return task.copy(status = "ERROR_HTTP_$code", errorMessage = "HTTP $code al descargar")
            }

            val contentLen = conn.contentLengthLongCompat()
            val totalExpected = if (contentLen > 0L) existingBytes + contentLen else -1L
            var downloaded = existingBytes
            var lastEmitMs = 0L

            onProgress(
                task.copy(
                    downloadedBytes = downloaded,
                    totalBytes = totalExpected,
                    status = "DESCARGANDO"
                )
            )

            conn.inputStream.use { input ->
                FileOutputStream(partFile, appendMode).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        val now = System.currentTimeMillis()
                        if (now - lastEmitMs >= 150L) {
                            lastEmitMs = now
                            onProgress(
                                task.copy(
                                    downloadedBytes = downloaded,
                                    totalBytes = totalExpected,
                                    status = "DESCARGANDO"
                                )
                            )
                        }
                    }
                    output.fd.sync()
                }
            }

            if (task.expectedSha256 != null && !verifyFileSha256(partFile, task.expectedSha256)) {
                partFile.delete()
                return task.copy(
                    downloadedBytes = 0L,
                    totalBytes = totalExpected,
                    status = "ERROR_SHA256",
                    errorMessage = "Hash SHA-256 inválido tras descarga"
                )
            }

            if (targetFile.exists()) targetFile.delete()
            if (!partFile.renameTo(targetFile)) {
                partFile.copyTo(targetFile, overwrite = true)
                partFile.delete()
            }

            val finalTask = task.copy(
                downloadedBytes = targetFile.length(),
                totalBytes = targetFile.length(),
                status = "COMPLETADO",
                errorMessage = null
            )
            onProgress(finalTask)
            finalTask
        } catch (e: Exception) {
            task.copy(
                downloadedBytes = if (partFile.exists()) partFile.length() else existingBytes,
                status = "REANUDABLE_ERROR",
                errorMessage = e.localizedMessage ?: "Error de red al descargar"
            )
        } finally {
            conn?.disconnect()
        }
    }

    private fun HttpURLConnection.contentLengthLongCompat(): Long {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            contentLengthLong
        } else {
            contentLength.toLong()
        }
    }

    fun verifyFileSha256(file: File, expectedSha256: String?): Boolean {
        if (expectedSha256.isNullOrBlank()) return file.exists() && file.length() > 0L
        if (!file.exists()) return false
        val actual = sha256OfFile(file) ?: return false
        return actual.equals(expectedSha256.trim(), ignoreCase = true)
    }

    fun sha256OfFile(file: File): String? {
        if (!file.exists() || !file.isFile) return null
        return runCatching {
            val md = MessageDigest.getInstance("SHA-256")
            file.inputStream().use { input ->
                val buf = ByteArray(16 * 1024)
                while (true) {
                    val r = input.read(buf)
                    if (r == -1) break
                    md.update(buf, 0, r)
                }
            }
            md.digest().joinToString("") { "%02x".format(it) }
        }.getOrNull()
    }

}
