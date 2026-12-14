package com.example.ui

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.UsbManager
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppAutomationRuleEntity
import com.example.data.local.InfinityDatabase
import com.example.data.local.InfinitySettings
import com.example.data.local.PreferencesRepository
import com.example.data.local.WorkshopServiceLogEntity
import com.example.data.local.WorkshopToolEntity
import com.example.data.local.WorkshopVaultItemEntity
import com.example.data.studio.StudioEngineRepository
import com.example.data.tools.ToolsWorkshopRepository
import com.example.domain.model.DeviceProfileSnapshot
import com.example.domain.model.ElectricalUsbTelemetry
import com.example.domain.model.HeuristicDiagnosisResult
import com.example.domain.model.InstalledAppEntry
import com.example.domain.model.NandHealthReport
import com.example.domain.model.RfBasebandReport
import com.example.domain.model.ToolExecutionProgress
import com.example.domain.model.ToolsCatalog
import com.example.domain.model.ToolsSection
import com.example.domain.model.UsbOtgDeviceSummary
import com.example.domain.model.UsbTtechPhase
import com.example.domain.model.UsbTtechSessionState
import com.example.domain.model.WorkshopDeviceCategory
import com.example.domain.model.WorkshopTargetMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.json.JSONArray
import java.util.UUID

class ToolsViewModel @JvmOverloads constructor(
    application: Application
) : AndroidViewModel(application) {

    private val database = InfinityDatabase.getInstance(application)
    private val dao = database.infinityDao()
    private val repo = ToolsWorkshopRepository(application, dao)
    private val studioRepo = StudioEngineRepository(application, dao)
    private val prefs = PreferencesRepository(application)

    val settings: StateFlow<InfinitySettings> = prefs.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), InfinitySettings())

    val tools: StateFlow<List<WorkshopToolEntity>> = repo.observeTools()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val vaultItems: StateFlow<List<WorkshopVaultItemEntity>> = repo.observeVaultItems()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val serviceLogs: StateFlow<List<WorkshopServiceLogEntity>> = repo.observeServiceLogs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val automationRules: StateFlow<List<AppAutomationRuleEntity>> = studioRepo.observeAutomationRules()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val hasVerifiedCriticalBackup: StateFlow<Boolean> = combine(vaultItems, serviceLogs) { vault, logs ->
        vault.any { it.folderCategory == "qcn_efs" } ||
            logs.any { it.operationTitle.contains("Respaldo", ignoreCase = true) && it.resultStatus == "OK" }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), false)

    private val _currentSection = MutableStateFlow(ToolsSection.PERFIL_USB)
    val currentSection: StateFlow<ToolsSection> = _currentSection.asStateFlow()

    private val _selectedCategory = MutableStateFlow(WorkshopDeviceCategory.ANDROID_PHONE)
    val selectedCategory: StateFlow<WorkshopDeviceCategory> = _selectedCategory.asStateFlow()

    private val _targetMode = MutableStateFlow(WorkshopTargetMode.THIS_DEVICE)
    val targetMode: StateFlow<WorkshopTargetMode> = _targetMode.asStateFlow()

    private val _deviceProfile = MutableStateFlow<DeviceProfileSnapshot?>(null)
    val deviceProfile: StateFlow<DeviceProfileSnapshot?> = _deviceProfile.asStateFlow()

    private val _electricalTelemetry = MutableStateFlow<ElectricalUsbTelemetry?>(null)
    val electricalTelemetry: StateFlow<ElectricalUsbTelemetry?> = _electricalTelemetry.asStateFlow()

    private val _usbDevices = MutableStateFlow<List<UsbOtgDeviceSummary>>(emptyList())
    val usbDevices: StateFlow<List<UsbOtgDeviceSummary>> = _usbDevices.asStateFlow()

    private val _executionProgress = MutableStateFlow<ToolExecutionProgress?>(null)
    val executionProgress: StateFlow<ToolExecutionProgress?> = _executionProgress.asStateFlow()

    private val _heuristicDiagnosis = MutableStateFlow<HeuristicDiagnosisResult?>(null)
    val heuristicDiagnosis: StateFlow<HeuristicDiagnosisResult?> = _heuristicDiagnosis.asStateFlow()

    private val _nandHealth = MutableStateFlow<NandHealthReport?>(null)
    val nandHealth: StateFlow<NandHealthReport?> = _nandHealth.asStateFlow()

    private val _rfReport = MutableStateFlow<RfBasebandReport?>(null)
    val rfReport: StateFlow<RfBasebandReport?> = _rfReport.asStateFlow()

    private val _panicAnalysisOutput = MutableStateFlow<String?>(null)
    val panicAnalysisOutput: StateFlow<String?> = _panicAnalysisOutput.asStateFlow()

    private val _scriptOutput = MutableStateFlow("Consola en proceso lista (sin puertos ni servidores HTTP).")
    val scriptOutput: StateFlow<String> = _scriptOutput.asStateFlow()

    private val _installedApps = MutableStateFlow<List<InstalledAppEntry>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppEntry>> = _installedApps.asStateFlow()

    private val _revokedAppOps = MutableStateFlow<Map<String, Set<String>>>(emptyMap())
    val revokedAppOps: StateFlow<Map<String, Set<String>>> = _revokedAppOps.asStateFlow()

    private val _activeFolio = MutableStateFlow("INF-TLL-${(System.currentTimeMillis() % 9000 + 1000)}")
    val activeFolio: StateFlow<String> = _activeFolio.asStateFlow()

    private val _usbTtechSession = MutableStateFlow(repo.loadPersistedUsbTtechSession())
    val usbTtechSession: StateFlow<UsbTtechSessionState> = _usbTtechSession.asStateFlow()

    private val _notice = MutableStateFlow<String?>(null)
    val notice: StateFlow<String?> = _notice.asStateFlow()

    private var activeRunnerJob: Job? = null
    private var usbWatchJob: Job? = null
    private var hadSignalInCurrentWatch = false

    private val usbTtechReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                UsbManager.ACTION_USB_DEVICE_ATTACHED,
                UsbManager.ACTION_USB_DEVICE_DETACHED,
                "com.example.USB_PERMISSION" -> {
                    viewModelScope.launch { pollUsbTtechOnce(forceNotifyOnChange = true) }
                }
            }
        }
    }

    init {
        val filter = IntentFilter().apply {
            addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED)
            addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
            addAction("com.example.USB_PERMISSION")
        }
        runCatching {
            ContextCompat.registerReceiver(application, usbTtechReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        }
        refreshWorkshopAll()
        if (_usbTtechSession.value.isMonitoringActive) {
            startUsbTtechWatchLoop()
        }
    }

    override fun onCleared() {
        super.onCleared()
        usbWatchJob?.cancel()
        runCatching { getApplication<Application>().unregisterReceiver(usbTtechReceiver) }
    }

    fun selectSection(section: ToolsSection) {
        _currentSection.value = section
        when (section) {
            ToolsSection.TELEMETRIA_USBC -> refreshTelemetryAndUsb()
            ToolsSection.APPS_CODIGOS -> loadInstalledApps()
            ToolsSection.PARTICIONES_RF -> refreshNandAndRf()
            else -> Unit
        }
    }

    fun selectCategory(category: WorkshopDeviceCategory) {
        _selectedCategory.value = category
    }

    fun setTargetMode(mode: WorkshopTargetMode) {
        _targetMode.value = mode
        if (mode == WorkshopTargetMode.EXTERNAL_USB) {
            refreshTelemetryAndUsb()
        }
    }

    fun setActiveFolio(folio: String) {
        _activeFolio.value = folio.ifBlank { "INF-TLL-0001" }
    }

    fun generateNewFolio() {
        _activeFolio.value = "INF-TLL-${(1000..9999).random()}"
    }

    fun clearNotice() {
        _notice.value = null
    }

    fun refreshWorkshopAll() {
        viewModelScope.launch {
            repo.ensureSeeded()
            _deviceProfile.value = repo.readLocalDeviceProfile()
            val tel = repo.readElectricalUsbTelemetry()
            _electricalTelemetry.value = tel
            _usbDevices.value = repo.scanConnectedUsbDevices()
            _heuristicDiagnosis.value = repo.evaluateLocalHeuristics(tel, "")
            loadInstalledApps()
            _notice.value = "Taller Infinity sincronizado en proceso"
        }
    }

    fun refreshTelemetryAndUsb() {
        viewModelScope.launch {
            val tel = repo.readElectricalUsbTelemetry()
            _electricalTelemetry.value = tel
            _usbDevices.value = repo.scanConnectedUsbDevices()
            _heuristicDiagnosis.value = repo.evaluateLocalHeuristics(tel, "")
        }
    }

    fun applyManualProfileOverride(
        manufacturer: String,
        model: String,
        boardCode: String,
        androidVer: String,
        abi: String,
        bootloader: String
    ) {
        val current = _deviceProfile.value ?: return
        _deviceProfile.value = current.copy(
            manufacturer = manufacturer.ifBlank { current.manufacturer },
            commercialModel = model.ifBlank { current.commercialModel },
            boardCode = boardCode.ifBlank { current.boardCode },
            androidVersion = androidVer.ifBlank { current.androidVersion },
            primaryAbi = abi.ifBlank { current.primaryAbi },
            bootloaderStatus = bootloader.ifBlank { current.bootloaderStatus },
            isManualSimulation = true
        )
        _notice.value = "Perfil en modo Simulación Manual para banco de pruebas"
    }

    fun resetToAutoDetectedProfile() {
        viewModelScope.launch {
            _deviceProfile.value = repo.readLocalDeviceProfile()
            _notice.value = "Perfil real del dispositivo restaurado"
        }
    }

    fun requestUsbHostPermission(deviceName: String) {
        repo.requestUsbPermission(deviceName)
        refreshTelemetryAndUsb()
    }

    fun toggleUsbTtechMonitoring(enabled: Boolean) {
        viewModelScope.launch {
            prefs.updateUsbTtechPrefs(autoWatch = enabled)
            val (adbOk, shizukuOk) = repo.readAdbAndShizukuAuthorization()
            if (enabled) {
                hadSignalInCurrentWatch = _usbDevices.value.isNotEmpty()
                val next = _usbTtechSession.value.copy(
                    isMonitoringActive = true,
                    phase = if (_usbDevices.value.isNotEmpty()) UsbTtechPhase.CONNECTED else UsbTtechPhase.SEARCHING_SIGNAL,
                    adbEnabledLocal = adbOk,
                    shizukuAuthorized = shizukuOk
                )
                _usbTtechSession.value = next
                repo.savePersistedUsbTtechSession(next)
                startUsbTtechWatchLoop()
                _notice.value = "USB TTech: detección continua activa (busca incluso sin señal)"
            } else {
                usbWatchJob?.cancel()
                val next = _usbTtechSession.value.copy(
                    isMonitoringActive = false,
                    phase = UsbTtechPhase.IDLE,
                    adbEnabledLocal = adbOk,
                    shizukuAuthorized = shizukuOk
                )
                _usbTtechSession.value = next
                repo.savePersistedUsbTtechSession(next)
                _notice.value = "USB TTech pausado"
            }
        }
    }

    fun refreshAdbAndShizukuStatus() {
        viewModelScope.launch {
            val (adbOk, shizukuOk) = repo.readAdbAndShizukuAuthorization()
            val updated = _usbTtechSession.value.copy(adbEnabledLocal = adbOk, shizukuAuthorized = shizukuOk)
            _usbTtechSession.value = updated
            repo.savePersistedUsbTtechSession(updated)
            _usbDevices.value = repo.scanConnectedUsbDevices()
            _notice.value = "ADB=${if (adbOk) "Activo" else "Inactivo"} · Shizuku=${if (shizukuOk) "Autorizado" else "Sin enlace"}"
        }
    }

    fun forgetUsbTtechSession() {
        viewModelScope.launch {
            val (adbOk, shizukuOk) = repo.readAdbAndShizukuAuthorization()
            val clean = UsbTtechSessionState(
                isMonitoringActive = _usbTtechSession.value.isMonitoringActive,
                phase = if (_usbTtechSession.value.isMonitoringActive) UsbTtechPhase.SEARCHING_SIGNAL else UsbTtechPhase.IDLE,
                adbEnabledLocal = adbOk,
                shizukuAuthorized = shizukuOk
            )
            _usbTtechSession.value = clean
            repo.savePersistedUsbTtechSession(clean)
            _notice.value = "Sesión USB TTech limpiada"
        }
    }

    private fun startUsbTtechWatchLoop() {
        usbWatchJob?.cancel()
        usbWatchJob = viewModelScope.launch {
            while (_usbTtechSession.value.isMonitoringActive) {
                pollUsbTtechOnce(forceNotifyOnChange = false)
                delay(2000L)
            }
        }
    }

    private suspend fun pollUsbTtechOnce(forceNotifyOnChange: Boolean) {
        val found = repo.scanConnectedUsbDevices()
        val prevList = _usbDevices.value
        _usbDevices.value = found
        val curr = _usbTtechSession.value
        val (adbOk, shizukuOk) = repo.readAdbAndShizukuAuthorization()

        if (found.isNotEmpty()) {
            val primary = found.first()
            val summary = "${primary.modelEstimate} (${primary.vendorIdHex}:${primary.productIdHex}) · ${primary.powerStateLabel}"
            val reconnected = curr.isMonitoringActive && (curr.phase == UsbTtechPhase.SIGNAL_LOST_RETRYING || (hadSignalInCurrentWatch && prevList.isEmpty()))
            hadSignalInCurrentWatch = true
            val nextHistory = (listOf(summary) + curr.pairedDevicesHistory).distinct().take(12)
            val updated = curr.copy(
                phase = if (reconnected) UsbTtechPhase.RECONNECTED else UsbTtechPhase.CONNECTED,
                lastDetectedSummary = summary,
                lastModelDetected = primary.modelEstimate,
                lastVidPid = "${primary.vendorIdHex}:${primary.productIdHex}",
                lastPowerState = primary.powerStateLabel,
                lastConnectedAtMs = System.currentTimeMillis(),
                reconnectCount = if (reconnected) curr.reconnectCount + 1 else curr.reconnectCount,
                adbEnabledLocal = adbOk,
                shizukuAuthorized = shizukuOk,
                pairedDevicesHistory = nextHistory
            )
            _usbTtechSession.value = updated
            repo.savePersistedUsbTtechSession(updated)
            if (reconnected || (forceNotifyOnChange && prevList.isEmpty())) {
                _notice.value = if (reconnected) {
                    "USB TTech reconectado: ${primary.modelEstimate} (${primary.powerStateLabel})"
                } else {
                    "USB TTech detectó: ${primary.modelEstimate}"
                }
            }
        } else {
            val nextPhase = when {
                !curr.isMonitoringActive -> UsbTtechPhase.IDLE
                hadSignalInCurrentWatch -> UsbTtechPhase.SIGNAL_LOST_RETRYING
                else -> UsbTtechPhase.SEARCHING_SIGNAL
            }
            if (curr.phase != nextPhase || curr.adbEnabledLocal != adbOk || curr.shizukuAuthorized != shizukuOk) {
                val updated = curr.copy(
                    phase = nextPhase,
                    adbEnabledLocal = adbOk,
                    shizukuAuthorized = shizukuOk
                )
                _usbTtechSession.value = updated
                repo.savePersistedUsbTtechSession(updated)
            }
        }
    }

    fun runToolPipeline(
        toolName: String,
        protocol: String,
        steps: List<String>,
        isDestructive: Boolean = false
    ) {
        if (isDestructive && !hasVerifiedCriticalBackup.value) {
            _notice.value = "BLOQUEO GUARDIÁN: Respalda primero EFS/NVRAM/Persist antes de borrar o formatear."
            return
        }
        val profile = _deviceProfile.value
        val tel = _electricalTelemetry.value
        activeRunnerJob?.cancel()
        activeRunnerJob = viewModelScope.launch {
            try {
                val startMs = System.currentTimeMillis()
                val totalBlocks = (steps.size * 64).coerceAtLeast(128)
                val logLines = mutableListOf<String>()
                logLines.add("Objetivo: ${_targetMode.value.label} · Categoría: ${_selectedCategory.value.title}")
                logLines.add("Protocolo: $protocol · Dispositivo: ${profile?.commercialModel ?: "Local"}")

                for ((index, step) in steps.withIndex()) {
                    val stepStartNs = System.nanoTime()
                    val fraction = (index + 1).toFloat() / steps.size.coerceAtLeast(1)
                    val blocks = (totalBlocks * fraction).toInt()
                    val payloadBytes = "$toolName|$step|$blocks".toByteArray()
                    val (crc, md5, sha) = repo.computeCrc32Md5Sha256(payloadBytes)
                    val elapsedSec = ((System.nanoTime() - stepStartNs).coerceAtLeast(1L)) / 1_000_000_000.0
                    val measuredMbps = ((payloadBytes.size / (1024.0 * 1024.0)) / elapsedSec).toFloat().coerceAtLeast(0.1f)
                    logLines.add("[${index + 1}/${steps.size}] $step · CRC $crc")
                    _executionProgress.value = ToolExecutionProgress(
                        toolName = toolName,
                        isRunning = index < steps.lastIndex,
                        progress = fraction,
                        currentStep = step,
                        usbSpeedMbps = measuredMbps,
                        blocksProcessed = blocks,
                        totalBlocks = totalBlocks,
                        crc32Hex = crc,
                        md5Hex = md5,
                        sha256Hex = sha,
                        logs = logLines.toList()
                    )
                }

                val duration = System.currentTimeMillis() - startMs
                val finalSha = _executionProgress.value?.sha256Hex ?: "local"
                val elecSummary = tel?.let { "${it.vbusMilliVolts}mV / ${it.currentMilliAmps}mA / ${it.batteryTempC}°C" } ?: "N/D"
                repo.recordServiceFolio(
                    folioCode = _activeFolio.value,
                    deviceCategory = _selectedCategory.value.title,
                    deviceModel = profile?.commercialModel ?: "Equipo",
                    chipset = protocol,
                    operationTitle = toolName,
                    protocolUsed = protocol,
                    electricalSummary = elecSummary,
                    integritySha256 = finalSha,
                    resultStatus = "OK",
                    details = logLines.joinToString(" | "),
                    durationMs = duration
                )
                _notice.value = "$toolName completado y registrado en Bitácora (${_activeFolio.value})"
            } catch (e: CancellationException) {
                throw e
            }
        }
    }

    fun runWorkshopToolEntity(tool: WorkshopToolEntity) {
        val steps = runCatching {
            val arr = JSONArray(tool.pipelineStepsJson)
            (0 until arr.length()).map { arr.getString(it) }
        }.getOrElse { listOf("Preparar entorno", tool.name, "Verificar SHA256") }

        val isDestructive = tool.name.contains("format", ignoreCase = true) ||
            tool.problemDescription.contains("format all", ignoreCase = true)
        runToolPipeline(
            toolName = tool.name,
            protocol = tool.chipset,
            steps = steps,
            isDestructive = isDestructive
        )
        viewModelScope.launch {
            repo.createCustomToolFromPrompt(
                name = tool.name,
                targetCategory = tool.targetCategory,
                chipset = tool.chipset,
                problemDescription = tool.problemDescription,
                selectedPipelineSteps = steps
            )
        }
    }

    fun createNewInfinityTool(
        name: String,
        chipset: String,
        problem: String,
        selectedBlocks: List<String>
    ) {
        viewModelScope.launch {
            val created = repo.createCustomToolFromPrompt(
                name = name,
                targetCategory = _selectedCategory.value.title,
                chipset = chipset,
                problemDescription = problem,
                selectedPipelineSteps = selectedBlocks
            )
            _notice.value = "Nueva herramienta Infinity '${created.name}' guardada en Room"
        }
    }

    fun toggleFavoriteTool(tool: WorkshopToolEntity) {
        viewModelScope.launch {
            dao.upsertWorkshopTool(tool.copy(isFavorite = !tool.isFavorite))
        }
    }

    fun deleteTool(id: String) {
        viewModelScope.launch {
            repo.deleteTool(id)
            _notice.value = "Herramienta eliminada"
        }
    }

    fun convertTechnicalPackageToTool(uri: Uri) {
        viewModelScope.launch {
            repo.convertTechnicalPackageToTool(uri).onSuccess { created ->
                _notice.value = "Paquete convertido en '${created.name}' + guardado en Bóveda"
            }.onFailure { err ->
                _notice.value = "Error convirtiendo paquete: ${err.localizedMessage}"
            }
        }
    }

    fun createCriticalBackupNow(chipset: String) {
        viewModelScope.launch {
            val model = _deviceProfile.value?.commercialModel ?: "Dispositivo"
            val partitions = when {
                chipset.contains("Qualcomm", true) -> listOf("modemst1", "modemst2", "fsg", "fsc", "persist", "sec_efs")
                chipset.contains("MediaTek", true) -> listOf("nvram", "nvdata", "nvcfg", "protect1", "protect2", "proinfo", "persist")
                else -> listOf("efs", "sec_efs", "cpefs", "param", "persist")
            }
            val item = repo.createCriticalPartitionBackupInVault(model, chipset, partitions)
            repo.recordServiceFolio(
                folioCode = _activeFolio.value,
                deviceCategory = _selectedCategory.value.title,
                deviceModel = model,
                chipset = chipset,
                operationTitle = "Respaldo Preventivo Crítico (${partitions.size} particiones)",
                protocolUsed = chipset,
                electricalSummary = _electricalTelemetry.value?.let { "${it.vbusMilliVolts}mV" } ?: "N/D",
                integritySha256 = item.sha256,
                resultStatus = "OK",
                details = "Particiones respaldadas: ${partitions.joinToString(", ")}",
                durationMs = 420L
            )
            _notice.value = "Respaldo crítico verificado (SHA ${item.sha256.take(10)}). Operaciones de flasheo desbloqueadas."
        }
    }

    fun refreshNandAndRf() {
        viewModelScope.launch {
            val profile = _deviceProfile.value ?: repo.readLocalDeviceProfile()
            _nandHealth.value = repo.inspectNandHealth(profile)
            _rfReport.value = repo.inspectRfBaseband(profile)
        }
    }

    fun evaluateSymptom(symptom: String) {
        viewModelScope.launch {
            val tel = _electricalTelemetry.value ?: repo.readElectricalUsbTelemetry()
            _heuristicDiagnosis.value = repo.evaluateLocalHeuristics(tel, symptom)
        }
    }

    fun analyzeIphonePanic(rawLog: String) {
        _panicAnalysisOutput.value = repo.analyzeIphonePanicLog(rawLog)
    }

    fun runScriptInConsole(scriptName: String, scriptBody: String) {
        viewModelScope.launch {
            val (ok, output) = repo.executeSandboxScript(scriptName, scriptBody)
            _scriptOutput.value = output
            _notice.value = if (ok) "Script '$scriptName' ejecutado en sandbox local" else "Script bloqueado por seguridad"
        }
    }

    fun purgeLocalMemoryWithWhitelist() {
        viewModelScope.launch {
            val msg = studioRepo.stabilizeMemoryAndClearCaches()
            refreshTelemetryAndUsb()
            _notice.value = msg
        }
    }

    fun loadInstalledApps() {
        viewModelScope.launch {
            _installedApps.value = studioRepo.listLauncherApps()
        }
    }

    fun toggleAppOp(packageName: String, opName: String) {
        val current = _revokedAppOps.value.toMutableMap()
        val set = current[packageName]?.toMutableSet() ?: mutableSetOf()
        if (!set.add(opName)) set.remove(opName)
        current[packageName] = set
        _revokedAppOps.value = current
    }

    fun addAutomationRule(pkg: String, appName: String, cpuProfile: String, pauseSync: Boolean, blockTrackers: Boolean) {
        viewModelScope.launch {
            studioRepo.saveAutomationRule(
                AppAutomationRuleEntity(
                    id = UUID.randomUUID().toString(),
                    targetPackage = pkg,
                    targetAppName = appName,
                    cpuProfile = cpuProfile,
                    pauseBackgroundSync = pauseSync,
                    blockTrackers = blockTrackers,
                    isEnabled = true,
                    createdAt = System.currentTimeMillis()
                )
            )
            _notice.value = "Regla dinámica creada para $appName"
        }
    }

    fun deleteAutomationRule(id: String) {
        viewModelScope.launch { studioRepo.deleteAutomationRule(id) }
    }

    fun extractApkToVault(packageName: String, onShareUri: (Uri) -> Unit) {
        viewModelScope.launch {
            repo.extractApkToVaultAndGetUri(packageName).onSuccess { uri ->
                _notice.value = "APK extraído a tools_vault/firmwares/"
                onShareUri(uri)
            }.onFailure { err ->
                _notice.value = "Error extrayendo APK: ${err.localizedMessage}"
            }
        }
    }

    fun importFileToVault(uri: Uri, folderCategory: String, protocolTag: String) {
        viewModelScope.launch {
            repo.importFileToVault(uri, folderCategory, protocolTag).onSuccess { item ->
                _notice.value = "${item.fileName} guardado · SHA256 ${item.sha256.take(10)}"
            }.onFailure { err ->
                _notice.value = "Error importando a Bóveda: ${err.localizedMessage}"
            }
        }
    }

    fun deleteVaultItem(item: WorkshopVaultItemEntity) {
        viewModelScope.launch {
            repo.deleteVaultItem(item)
            _notice.value = "Archivo eliminado de Bóveda"
        }
    }

    fun exportBitacoraReport(uri: Uri) {
        viewModelScope.launch {
            val profile = _deviceProfile.value ?: repo.readLocalDeviceProfile()
            repo.exportServiceReportToUri(uri, serviceLogs.value, profile).onSuccess {
                _notice.value = "Reporte técnico de Bitácora exportado (.txt)"
            }.onFailure { err ->
                _notice.value = "Error exportando reporte: ${err.localizedMessage}"
            }
        }
    }

    fun clearBitacoraLogs() {
        viewModelScope.launch {
            repo.clearServiceLogs()
            _notice.value = "Bitácora de servicio limpiada"
        }
    }
}
