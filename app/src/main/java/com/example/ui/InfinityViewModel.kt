package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.connections.ConnectionVaultManager
import com.example.core.orchestrator.AiRoutingMode
import com.example.core.orchestrator.AuditEvent
import com.example.core.orchestrator.CapabilityDescriptor
import com.example.core.orchestrator.CentralOrchestratorBus
import com.example.core.orchestrator.ModuleActivityCoordinator
import com.example.core.orchestrator.OrchestratorLifecycleState
import com.example.core.orchestrator.PendingModuleLimitPrompt
import com.example.core.orchestrator.ReguladorRefutador
import com.example.core.orchestrator.TaskRequest
import com.example.core.orchestrator.TaskResult
import com.example.core.orchestrator.TaskStatus
import com.example.core.rmee.RmeeRegistry
import com.example.core.storage.StorageTiersReport
import com.example.core.storage.TieredStorageManager
import com.example.core.updater.InfinityUpdaterManager
import com.example.core.updater.UpdaterStateReport
import com.example.data.ai.AiRepository
import com.example.data.ai.AiStreamEvent
import com.example.data.ai.AssistantInferenceConfig
import com.example.data.ai.HybridAiRepository
import com.example.data.ai.ModelPoolScheduler
import com.example.data.assistant.AssistantCoreEngine
import com.example.data.local.AssistantMemoryEntity
import com.example.data.local.AssistantRuleEntity
import com.example.data.local.AssistantSkillEntity
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ChatSessionEntity
import com.example.data.local.ConnectionAccountEntity
import com.example.data.local.DeviceDiagnostics
import com.example.data.local.InfinityDatabase
import com.example.data.local.InfinityRepository
import com.example.data.local.InfinitySettings
import com.example.data.local.PreferencesRepository
import com.example.data.local.RagDocumentEntity
import com.example.data.local.RmeeRecordEntity
import com.example.data.local.ServerConnectorEntity
import com.example.data.local.StudioFileEntity
import com.example.data.local.StudioProjectEntity
import com.example.data.local.TaskContinuityEntity
import com.example.data.network.InfinityEnvironmentObserver
import com.example.data.rag.OfflineRagEngine
import com.example.data.rag.RagSearchHit
import com.example.domain.model.AssistantSpecialtyProfile
import com.example.domain.model.AttachmentType
import com.example.domain.model.BrowserTabState
import com.example.domain.model.ChatAttachment
import com.example.domain.model.ContextInjectionSource
import com.example.domain.model.CoreModuleId
import com.example.domain.model.OnDeviceModelEntry
import com.example.domain.model.OrchestratorMode
import com.example.domain.model.PendingAssistantAction
import com.example.service.BackgroundSyncWorker
import com.example.service.OrchestratorForegroundService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.util.UUID

sealed interface ChatStreamState {
    data object Idle : ChatStreamState
    data object Loading : ChatStreamState
    data class Streaming(val text: String, val modelBadge: String) : ChatStreamState
    data class Error(val message: String) : ChatStreamState
}

data class TerminalEntry(
    val id: String = UUID.randomUUID().toString(),
    val command: String,
    val output: String
)

class InfinityViewModel @JvmOverloads constructor(
    application: Application,
    aiRepositoryOverride: AiRepository? = null
) : AndroidViewModel(application) {

    private val database = InfinityDatabase.getInstance(application)
    private val dao = database.infinityDao()
    private val repository = InfinityRepository(application, dao)
    private val assistantEngine = AssistantCoreEngine(application, dao)
    private val preferences = PreferencesRepository(application)
    private val regulador = ReguladorRefutador(application)
    private val ragEngine = OfflineRagEngine(application, dao)
    private val modelPool = ModelPoolScheduler(application)
    private val tieredStorage = TieredStorageManager(application, dao, preferences)
    private val rmeeRegistry = RmeeRegistry(application, dao, regulador)
    private val orchestratorBus = CentralOrchestratorBus(application, dao, regulador)
    private val moduleCoordinator = ModuleActivityCoordinator()
    private val connectionVault = ConnectionVaultManager(application, dao, regulador)
    private val updaterManager = InfinityUpdaterManager(application, preferences)
    private val envObserver = InfinityEnvironmentObserver.getInstance(application)

    private val aiRepository: AiRepository = aiRepositoryOverride ?: HybridAiRepository(
        context = application,
        dao = dao,
        ragEngine = ragEngine,
        modelPool = modelPool,
        preferences = preferences
    )

    val settings: StateFlow<InfinitySettings> = preferences.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), InfinitySettings())

    val sessions: StateFlow<List<ChatSessionEntity>> = repository.observeSessions()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val studioFiles: StateFlow<List<StudioFileEntity>> = repository.observeStudioFiles()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val connectors: StateFlow<List<ServerConnectorEntity>> = repository.observeConnectors()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val memories: StateFlow<List<AssistantMemoryEntity>> = repository.observeMemories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val rules: StateFlow<List<AssistantRuleEntity>> = repository.observeRules()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val skills: StateFlow<List<AssistantSkillEntity>> = repository.observeSkills()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val orchestratorStatus: StateFlow<TaskStatus?> = orchestratorBus.currentTaskStatus
    val auditEvents: StateFlow<List<AuditEvent>> = orchestratorBus.auditEvents
    val capabilities: StateFlow<List<CapabilityDescriptor>> = orchestratorBus.capabilities

    val taskQueue: StateFlow<List<TaskContinuityEntity>> = dao.observeTaskContinuityQueue()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val rmeeRecords: StateFlow<List<RmeeRecordEntity>> = rmeeRegistry.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val ragDocuments: StateFlow<List<RagDocumentEntity>> = ragEngine.observeDocuments()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val connectionAccounts: StateFlow<List<ConnectionAccountEntity>> = connectionVault.observeAccounts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val activeModules: StateFlow<List<CoreModuleId>> = moduleCoordinator.activeModules
    val pendingModuleLimitPrompt: StateFlow<PendingModuleLimitPrompt?> = moduleCoordinator.pendingLimitPrompt

    private val _storageTiersReport = MutableStateFlow<StorageTiersReport?>(null)
    val storageTiersReport: StateFlow<StorageTiersReport?> = _storageTiersReport.asStateFlow()

    private val _updaterReport = MutableStateFlow<UpdaterStateReport?>(null)
    val updaterReport: StateFlow<UpdaterStateReport?> = _updaterReport.asStateFlow()

    private val _activeSessionId = MutableStateFlow<String?>(null)
    val activeSessionId: StateFlow<String?> = _activeSessionId.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val activeMessages: StateFlow<List<ChatMessageEntity>> = _activeSessionId
        .flatMapLatest { id -> if (id == null) flowOf(emptyList()) else repository.observeMessages(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _streamState = MutableStateFlow<ChatStreamState>(ChatStreamState.Idle)
    val streamState: StateFlow<ChatStreamState> = _streamState.asStateFlow()

    private val _composerText = MutableStateFlow("")
    val composerText: StateFlow<String> = _composerText.asStateFlow()

    private val _stagedAttachments = MutableStateFlow<List<ChatAttachment>>(emptyList())
    val stagedAttachments: StateFlow<List<ChatAttachment>> = _stagedAttachments.asStateFlow()

    private val _uiNotice = MutableStateFlow<String?>(null)
    val uiNotice: StateFlow<String?> = _uiNotice.asStateFlow()

    private val _diagnostics = MutableStateFlow<DeviceDiagnostics?>(null)
    val diagnostics: StateFlow<DeviceDiagnostics?> = _diagnostics.asStateFlow()

    private val _onDeviceModels = MutableStateFlow<List<OnDeviceModelEntry>>(emptyList())
    val onDeviceModels: StateFlow<List<OnDeviceModelEntry>> = _onDeviceModels.asStateFlow()

    private val _loadedModelPath = MutableStateFlow<String?>(null)
    private val _pendingAction = MutableStateFlow<PendingAssistantAction?>(null)
    val pendingAction: StateFlow<PendingAssistantAction?> = _pendingAction.asStateFlow()

    private val _activeBrowserTab = MutableStateFlow<BrowserTabState?>(null)
    val activeBrowserTab: StateFlow<BrowserTabState?> = _activeBrowserTab.asStateFlow()

    private val _matchingMessageSessionIds = MutableStateFlow<Set<String>>(emptySet())
    val matchingMessageSessionIds: StateFlow<Set<String>> = _matchingMessageSessionIds.asStateFlow()

    private val _ragSearchHits = MutableStateFlow<List<RagSearchHit>>(emptyList())
    val ragSearchHits: StateFlow<List<RagSearchHit>> = _ragSearchHits.asStateFlow()

    private val _terminalHistory = MutableStateFlow(
        listOf(TerminalEntry(command = "status", output = "Infinity Terminal Local inicializada (en proceso dentro de filesDir, cero puertos)."))
    )
    val terminalHistory: StateFlow<List<TerminalEntry>> = _terminalHistory.asStateFlow()

    private var generationJob: Job? = null
    @Volatile
    private var activeTaskId: String? = null

    init {
        viewModelScope.launch {
            repository.ensureSeeded()
            assistantEngine.ensureSeeded()
            ragEngine.ensureSeeded()
            connectionVault.ensureSeeded()
            tieredStorage.ensureTierDirectories()
            val recoveredCount = orchestratorBus.recoverInterruptedTasksOnBoot()
            if (recoveredCount > 0) {
                _uiNotice.value = "$recoveredCount tarea(s) interrumpida(s) registrada(s) en cola de continuidad"
            }
            refreshDiagnostics()
            refreshOnDeviceModels()
            refreshRmeeAndStorage()
            _updaterReport.value = updaterManager.inspectState()
        }
    }

    fun refreshRmeeAndStorage() {
        viewModelScope.launch {
            val s = settings.value
            rmeeRegistry.refreshAll(s, _loadedModelPath.value)
            _storageTiersReport.value = tieredStorage.inspectAllTiers()
        }
    }

    fun requestOpenModule(module: CoreModuleId): Boolean = moduleCoordinator.requestOpenModule(module)

    fun replaceActiveModuleAndOpen(moduleToClose: CoreModuleId, moduleToOpen: CoreModuleId) {
        moduleCoordinator.replaceActiveModuleAndOpen(moduleToClose, moduleToOpen)
    }

    fun dismissModuleLimitPrompt() {
        moduleCoordinator.dismissLimitPrompt()
    }

    fun closeActiveModule(module: CoreModuleId) {
        moduleCoordinator.closeModule(module)
    }

    fun updateActiveBrowserTab(tab: BrowserTabState?) { _activeBrowserTab.value = tab }
    fun updateComposerText(value: String) { _composerText.value = value }
    fun clearNotice() { _uiNotice.value = null }

    fun appendDictatedText(spoken: String) {
        if (spoken.isBlank()) return
        val current = _composerText.value
        _composerText.value = if (current.isBlank()) spoken.trim() else "${current.trimEnd()} ${spoken.trim()}"
    }

    fun startNewChat() {
        cancelActiveGeneration(silent = true)
        _activeSessionId.value = null
        _stagedAttachments.value = emptyList()
        _composerText.value = ""
    }

    fun selectSession(sessionId: String) {
        cancelActiveGeneration(silent = true)
        _activeSessionId.value = sessionId
    }

    fun cancelActiveGeneration(silent: Boolean = false) {
        val currentTask = activeTaskId
        activeTaskId = null
        generationJob?.cancel()
        generationJob = null
        if (currentTask != null) {
            orchestratorBus.requestCancelTask(currentTask)
        }
        _streamState.value = ChatStreamState.Idle
        if (!silent) {
            _uiNotice.value = "Generación detenida por el usuario"
        }
    }

    fun togglePinSession(sessionId: String) {
        viewModelScope.launch { repository.togglePinSession(sessionId) }
    }

    fun updateSessionMetadata(sessionId: String, folderName: String, tagsCsv: String) {
        viewModelScope.launch {
            repository.updateSessionMetadata(sessionId, folderName, tagsCsv)
            _uiNotice.value = "Sesión organizada en carpeta '$folderName'"
        }
    }

    fun searchHistoryFullText(query: String) {
        viewModelScope.launch {
            _matchingMessageSessionIds.value = repository.findSessionIdsMatching(query)
        }
    }

    fun branchFromMessage(messageId: String) {
        val currentId = _activeSessionId.value ?: return
        viewModelScope.launch {
            val branch = repository.branchSessionFromMessage(currentId, messageId, settings.value.activeMode.name)
            if (branch != null) {
                _activeSessionId.value = branch.id
                _uiNotice.value = "Conversación bifurcada (${branch.folioTag})"
            }
        }
    }

    fun editPromptAndRegenerate(messageId: String, newPrompt: String) {
        val currentId = _activeSessionId.value ?: return
        val clean = newPrompt.trim()
        if (clean.isBlank()) return
        viewModelScope.launch {
            if (repository.replaceMessageAndTruncateAfter(currentId, messageId, clean)) {
                sendMessage(overridePrompt = clean, appendUserBubble = false, bypassSafetyCheck = true)
            }
        }
    }

    fun deleteSession(sessionId: String) {
        viewModelScope.launch {
            if (_activeSessionId.value == sessionId) _activeSessionId.value = null
            repository.deleteSession(sessionId)
        }
    }

    fun clearAllHistory() {
        clearHistoryAndWorkCacheOnly()
    }

    fun clearHistoryAndWorkCacheOnly() {
        viewModelScope.launch {
            _activeSessionId.value = null
            repository.clearAllHistory()
            val reclaimed = tieredStorage.clearWorkCacheOnly()
            _storageTiersReport.value = tieredStorage.inspectAllTiers()
            _uiNotice.value = "Sesiones y work_cache purgados (${reclaimed / 1024} KB). Nivel 3 protegido intacto."
        }
    }

    fun createTier4EncryptedBackup() {
        viewModelScope.launch {
            val s = settings.value
            val meta = JSONObject().apply {
                put("mode", s.activeMode.name)
                put("routingMode", s.aiRoutingMode)
                put("activeModel", s.activeLocalModel)
                put("theme", s.themePreset)
            }
            tieredStorage.createEncryptedBackupSnapshot(meta)
                .onSuccess { file ->
                    _storageTiersReport.value = tieredStorage.inspectAllTiers()
                    _uiNotice.value = "Respaldo cifrado Nivel 4 guardado: ${file.name}"
                }
                .onFailure { err ->
                    _uiNotice.value = "Error al crear respaldo Nivel 4: ${err.localizedMessage}"
                }
        }
    }

    fun runUpdaterVerification() {
        viewModelScope.launch {
            val report = updaterManager.verifyInstalledIntegrity()
            _updaterReport.value = report
            _uiNotice.value = "Integridad verificada: ${report.lastStatus}"
        }
    }

    fun stageLocalUpdateBundle(candidateVersion: String = "1.1.0-staging") {
        viewModelScope.launch {
            val report = updaterManager.verifyInstalledIntegrity()
            val payload = "INFINITY_STAGE_MANIFEST|base=${report.installedVersionName}(${report.installedVersionCode})|target=$candidateVersion|ts=${System.currentTimeMillis()}".toByteArray()
            updaterManager.verifyAndStageBundle(candidateVersion, payload)
                .onSuccess { updated ->
                    _updaterReport.value = updated
                    _uiNotice.value = "Staging SHA-256 listo: ${updated.stagedVersion}"
                }
                .onFailure { err ->
                    _uiNotice.value = "Error en staging: ${err.localizedMessage}"
                }
        }
    }

    fun rollbackUpdater() {
        viewModelScope.launch {
            updaterManager.rollbackToLastSnapshot()
                .onSuccess { updated ->
                    _updaterReport.value = updated
                    _uiNotice.value = "Rollback aplicado sin pérdida de memorias Nivel 3"
                }
                .onFailure { err ->
                    _uiNotice.value = err.localizedMessage ?: "No hay snapshot de rollback disponible"
                }
        }
    }

    fun linkConnection(
        providerId: String,
        accountLabel: String,
        authMethod: String,
        secretOrToken: String,
        scopesCsv: String
    ) {
        viewModelScope.launch {
            val acc = connectionVault.linkConnection(providerId, accountLabel, authMethod, secretOrToken, scopesCsv)
            rmeeRegistry.refreshAll(settings.value, _loadedModelPath.value)
            _uiNotice.value = "${acc.displayName} guardado de forma cifrada (${acc.status})"
        }
    }

    fun testConnection(providerId: String) {
        viewModelScope.launch {
            val res = connectionVault.testConnection(providerId, settings.value)
            rmeeRegistry.refreshAll(settings.value, _loadedModelPath.value)
            _uiNotice.value = res.message
        }
    }

    fun revokeConnection(providerId: String) {
        viewModelScope.launch {
            connectionVault.revokeConnection(providerId)
            rmeeRegistry.refreshAll(settings.value, _loadedModelPath.value)
            _uiNotice.value = "Credencial de $providerId revocada y eliminada"
        }
    }

    fun ingestRagNote(
        title: String,
        content: String,
        sourceModule: String = "chatbot",
        isProtected: Boolean = true
    ) {
        viewModelScope.launch {
            val chunks = ragEngine.ingestDocument(
                sourceModule = sourceModule,
                title = title,
                content = content,
                citation = if (isProtected) "Memoria Protegida Usuario · $title" else "Nota Temporal RAG · $title",
                isProtected = isProtected
            )
            refreshRmeeAndStorage()
            _uiNotice.value = if (isProtected) {
                "$chunks fragmento(s) indexados y protegidos en RAG Offline (Nivel 3)"
            } else {
                "$chunks fragmento(s) indexados en RAG Offline"
            }
        }
    }

    fun deleteRagDocument(id: String) {
        viewModelScope.launch {
            val deleted = ragEngine.deleteDocumentIfUnprotected(id)
            if (deleted) {
                _ragSearchHits.value = _ragSearchHits.value.filterNot { it.document.id == id }
                refreshRmeeAndStorage()
                _uiNotice.value = "Documento eliminado del índice RAG"
            } else {
                _uiNotice.value = "Bloqueado por Regla de No Eliminación (Memoria Protegida Nivel 3)"
            }
        }
    }

    fun searchRagLibrary(query: String) {
        val clean = query.trim()
        if (clean.isBlank()) {
            _ragSearchHits.value = emptyList()
            return
        }
        viewModelScope.launch {
            _ragSearchHits.value = ragEngine.search(clean, limit = 6)
        }
    }

    fun clearRagSearch() {
        _ragSearchHits.value = emptyList()
    }

    fun attachMedia(uri: Uri, type: AttachmentType) {
        viewModelScope.launch {
            _stagedAttachments.value = _stagedAttachments.value + repository.readAttachment(uri, type)
        }
    }

    fun attachTextDocuments(uris: List<Uri>) {
        viewModelScope.launch {
            val currentDocs = _stagedAttachments.value.count { it.type == AttachmentType.TEXT_DOCUMENT }
            val remainingSlots = (MAX_TEXT_DOCUMENTS - currentDocs).coerceAtLeast(0)
            if (remainingSlots == 0) {
                _uiNotice.value = "Máximo 5 documentos de texto por mensaje"
                return@launch
            }
            val selected = uris.take(remainingSlots)
            val newAttachments = mutableListOf<ChatAttachment>()
            var rejectedNonText = false
            for (uri in selected) {
                val item = repository.readAttachment(uri, AttachmentType.TEXT_DOCUMENT)
                if (isSupportedTextDocument(item.displayName, item.mimeType)) newAttachments.add(item) else rejectedNonText = true
            }
            if (newAttachments.isNotEmpty()) _stagedAttachments.value = _stagedAttachments.value + newAttachments
            if (uris.size > remainingSlots) {
                _uiNotice.value = "Solo se adjuntaron $remainingSlots documentos (máximo 5 documentos de texto)"
            } else if (rejectedNonText) {
                _uiNotice.value = "Solo se permiten documentos de texto (.txt, .md, .kt, .py, .json, .csv, .log)"
            }
        }
    }

    fun removeAttachment(id: String) {
        _stagedAttachments.value = _stagedAttachments.value.filterNot { it.id == id }
    }

    fun injectContextSnippet(source: ContextInjectionSource, activeProject: StudioProjectEntity?) {
        viewModelScope.launch {
            val snippet = assistantEngine.buildContextInjection(
                source = source,
                activeProject = activeProject,
                activeBrowserTab = _activeBrowserTab.value,
                settings = settings.value
            )
            val current = _composerText.value
            _composerText.value = if (current.isBlank()) snippet else "$current\n$snippet"
        }
    }

    fun confirmOrDismissPendingAction(approved: Boolean) {
        val pending = _pendingAction.value ?: return
        _pendingAction.value = null
        if (approved) {
            sendMessage(overridePrompt = pending.commandOrPayload, bypassSafetyCheck = true)
        } else {
            _uiNotice.value = "Acción bloqueada por ReguladorRefutador"
        }
    }

    fun sendMessage(
        overridePrompt: String? = null,
        appendUserBubble: Boolean = true,
        bypassSafetyCheck: Boolean = false
    ) {
        val rawPrompt = (overridePrompt ?: _composerText.value).trim()
        val attachments = _stagedAttachments.value
        if (rawPrompt.isBlank() && attachments.isEmpty()) return

        if (!bypassSafetyCheck && rawPrompt.isNotBlank()) {
            val guarded = assistantEngine.evaluateSafetyRules(rawPrompt, rules.value)
            if (guarded != null) {
                _pendingAction.value = guarded
                return
            }
        }

        if (overridePrompt == null) _composerText.value = ""
        _stagedAttachments.value = emptyList()

        generationJob?.cancel()
        generationJob = viewModelScope.launch {
            try {
                val s = settings.value
                val sessionId = _activeSessionId.value ?: run {
                    val title = rawPrompt.ifBlank { attachments.firstOrNull()?.displayName ?: "Nueva charla" }
                    val created = repository.createSession(title, s.activeMode.name)
                    _activeSessionId.value = created.id
                    created.id
                }

                repository.touchSession(
                    sessionId = sessionId,
                    titleIfEmpty = rawPrompt.ifBlank { attachments.firstOrNull()?.displayName ?: "Charla" },
                    modeName = s.activeMode.name
                )

                if (appendUserBubble) {
                    val attachSummary = attachments.joinToString(" · ") {
                        val icon = when (it.type) {
                            AttachmentType.IMAGE -> "Imagen"
                            AttachmentType.VIDEO -> "Video"
                            AttachmentType.TEXT_DOCUMENT -> "Doc"
                        }
                        "$icon: ${it.displayName}"
                    }
                    repository.saveMessage(
                        ChatMessageEntity(
                            id = UUID.randomUUID().toString(),
                            sessionId = sessionId,
                            role = "user",
                            text = rawPrompt.ifBlank { "Adjuntos enviados para análisis" },
                            modelBadge = s.activeMode.label,
                            attachmentsSummary = attachSummary,
                            attachmentUrisCsv = attachments.filter { it.type != AttachmentType.TEXT_DOCUMENT }
                                .joinToString("|") { it.uriString },
                            createdAt = System.currentTimeMillis()
                        )
                    )
                }

                val netEnv = envObserver.networkEnv.value
                val lowerPrompt = rawPrompt.lowercase()
                val isXRayRequest = lowerPrompt.contains("rayos x") &&
                    (lowerPrompt.contains("infinity") || lowerPrompt.contains("rmee") || lowerPrompt.contains("estado"))

                _streamState.value = ChatStreamState.Loading

                val taskReq = TaskRequest(
                    originModule = CoreModuleId.CHATBOT.route,
                    targetCapability = if (isXRayRequest) "rmee.xray" else "chat.hybrid",
                    payload = rawPrompt,
                    requiresNetwork = false
                )
                activeTaskId = taskReq.id

                val dispatchResult = orchestratorBus.dispatchTask(
                    request = taskReq,
                    settings = s,
                    activeRules = rules.value,
                    isConnectedOnline = netEnv.isConnected,
                    bypassConfirmation = bypassSafetyCheck
                ) { _ ->
                    val startedMs = System.currentTimeMillis()
                    if (isXRayRequest) {
                        rmeeRegistry.refreshAll(s, _loadedModelPath.value)
                        val tierReport = tieredStorage.inspectAllTiers()
                        _storageTiersReport.value = tierReport
                        val xrayJson = rmeeRegistry.exportSanitizedXRayJson(s, netEnv, tierReport.conciseSummary())
                        val markdown = buildString {
                            appendLine("### Rayos X RMEE de Infinity AOS (Sanitizado)")
                            appendLine("- **Almacenamiento 4 Niveles:** `${tierReport.conciseSummary()}`")
                            appendLine("- **Router IA:** `${s.aiRoutingMode}` · **Offline:** `${s.isOfflineMode}` · **Red:** `${netEnv.shortSummary()}`")
                            appendLine("- **Política:** Cero secretos expuestos · Verificación estricta `installed/configured/tested/loadedInRam/ready`")
                            appendLine()
                            appendLine("```json")
                            appendLine(xrayJson)
                            appendLine("```")
                        }
                        repository.saveMessage(
                            ChatMessageEntity(
                                id = UUID.randomUUID().toString(),
                                sessionId = sessionId,
                                role = "model",
                                text = markdown,
                                modelBadge = "RMEE · Rayos X Verificado",
                                createdAt = System.currentTimeMillis()
                            )
                        )
                        return@dispatchTask TaskResult(
                            taskId = taskReq.id,
                            success = true,
                            finalState = OrchestratorLifecycleState.COMPLETED,
                            outputText = markdown,
                            durationMs = System.currentTimeMillis() - startedMs
                        )
                    }

                    val history = repository.getMessagesOnce(sessionId)
                    val activeConnectors = connectors.value.filter { it.isEnabled }.map { it.name }
                    val profile = AssistantSpecialtyProfile.entries.firstOrNull { it.id == s.assistantProfileId }
                        ?: AssistantSpecialtyProfile.GENERAL
                    val pinnedMems = memories.value.filter { it.isPinned }.map { "${it.title}: ${it.content}" }
                    val installedPath = _onDeviceModels.value.firstOrNull { it.isLoadedInRam || it.fileName == s.activeLocalModel }?.absolutePath

                    val config = AssistantInferenceConfig(
                        profile = profile,
                        systemPrompt = s.baseSystemPrompt,
                        hardwareDelegate = s.hardwareDelegate,
                        cpuThreads = s.cpuThreads,
                        contextSize = s.contextSize,
                        topK = s.topK,
                        topP = s.topP,
                        repeatPenalty = s.repeatPenalty,
                        memoriesCount = memories.value.size,
                        activeRulesCount = rules.value.count { it.isEnabled },
                        activeSkillsCount = skills.value.count { it.isEnabled },
                        activePinnedMemories = pinnedMems,
                        installedLocalModelPath = installedPath
                    )

                    var finalOutput = ""
                    aiRepository.streamResponse(
                        prompt = rawPrompt,
                        mode = s.activeMode,
                        history = history,
                        attachments = attachments,
                        isOfflineMode = s.isOfflineMode,
                        activeLocalModel = s.activeLocalModel,
                        temperature = s.temperature,
                        enabledConnectors = activeConnectors,
                        inferenceConfig = config
                    ).collect { event ->
                        when (event) {
                            is AiStreamEvent.Chunk -> {
                                _streamState.value = ChatStreamState.Streaming(event.accumulatedText, event.modelBadge)
                            }
                            is AiStreamEvent.Completed -> {
                                finalOutput = event.fullText
                                repository.saveMessage(
                                    ChatMessageEntity(
                                        id = UUID.randomUUID().toString(),
                                        sessionId = sessionId,
                                        role = "model",
                                        text = event.fullText,
                                        modelBadge = event.modelBadge,
                                        isPlaceholderNotice = event.isPlaceholder,
                                        createdAt = System.currentTimeMillis()
                                    )
                                )
                            }
                        }
                    }

                    TaskResult(
                        taskId = taskReq.id,
                        success = finalOutput.isNotBlank(),
                        finalState = if (finalOutput.isNotBlank()) OrchestratorLifecycleState.COMPLETED else OrchestratorLifecycleState.FAILED,
                        outputText = finalOutput,
                        durationMs = System.currentTimeMillis() - startedMs
                    )
                }

                when (dispatchResult.finalState) {
                    OrchestratorLifecycleState.WAITING -> {
                        _streamState.value = ChatStreamState.Idle
                        _pendingAction.value = PendingAssistantAction(
                            id = taskReq.id,
                            title = "Confirmación de ReguladorRefutador",
                            commandOrPayload = rawPrompt,
                            targetModule = CoreModuleId.CHATBOT.route,
                            riskReason = dispatchResult.outputText
                        )
                    }
                    OrchestratorLifecycleState.FAILED -> {
                        _streamState.value = ChatStreamState.Error(dispatchResult.outputText)
                    }
                    else -> {
                        _streamState.value = ChatStreamState.Idle
                    }
                }
            } catch (e: CancellationException) {
                _streamState.value = ChatStreamState.Idle
                throw e
            } catch (e: Exception) {
                _streamState.value = ChatStreamState.Error(e.localizedMessage ?: "No se pudo completar la respuesta")
            } finally {
                activeTaskId = null
            }
        }
    }

    fun regenerateLastResponse() {
        val lastUserMessage = activeMessages.value.lastOrNull { it.role == "user" } ?: return
        sendMessage(overridePrompt = lastUserMessage.text, appendUserBubble = true, bypassSafetyCheck = true)
    }

    fun exportActiveSession(destUri: Uri, format: String, encryptWithKeystore: Boolean) {
        val sid = _activeSessionId.value ?: return
        viewModelScope.launch {
            val session = repository.getSessionById(sid) ?: return@launch
            val msgs = repository.getMessagesOnce(sid)
            assistantEngine.exportSessionToUri(destUri, session, msgs, format, encryptWithKeystore)
                .onSuccess { _uiNotice.value = it }
                .onFailure { _uiNotice.value = "Error al exportar: ${it.localizedMessage}" }
        }
    }

    fun saveCodeAsRecipe(fileName: String, content: String) {
        viewModelScope.launch {
            val out = assistantEngine.saveCodeSnippetAsRecipe(fileName, content)
            _uiNotice.value = "Receta guardada en Taller: ${out.name}"
        }
    }

    fun upsertMemory(id: String?, category: String, title: String, content: String, pinned: Boolean) {
        viewModelScope.launch {
            repository.upsertMemory(
                AssistantMemoryEntity(
                    id = id ?: UUID.randomUUID().toString(),
                    category = category.ifBlank { "Preferencia" },
                    title = title.trim().ifBlank { "Nota" },
                    content = content.trim(),
                    isPinned = pinned,
                    updatedAt = System.currentTimeMillis()
                )
            )
            _storageTiersReport.value = tieredStorage.inspectAllTiers()
            _uiNotice.value = "Memoria guardada"
        }
    }

    fun deleteMemory(id: String) = viewModelScope.launch {
        repository.deleteMemory(id)
        _storageTiersReport.value = tieredStorage.inspectAllTiers()
    }

    fun upsertRule(id: String?, title: String, ruleText: String, requiresConfirmation: Boolean, enabled: Boolean) {
        viewModelScope.launch {
            repository.upsertRule(
                AssistantRuleEntity(
                    id = id ?: UUID.randomUUID().toString(),
                    title = title.trim().ifBlank { "Regla" },
                    ruleText = ruleText.trim(),
                    requiresConfirmation = requiresConfirmation,
                    isEnabled = enabled,
                    createdAt = System.currentTimeMillis()
                )
            )
            _uiNotice.value = "Regla de guardia actualizada"
        }
    }

    fun deleteRule(id: String) = viewModelScope.launch { repository.deleteRule(id) }

    fun upsertSkill(id: String?, name: String, category: String, description: String, scriptOrJson: String, enabled: Boolean, isBuiltIn: Boolean = false) {
        viewModelScope.launch {
            repository.upsertSkill(
                AssistantSkillEntity(
                    id = id ?: UUID.randomUUID().toString(),
                    name = name.trim().ifBlank { "Skill local" },
                    category = category.trim().ifBlank { "Personalizada" },
                    description = description.trim(),
                    scriptOrJson = scriptOrJson.trim(),
                    isBuiltIn = isBuiltIn,
                    isEnabled = enabled,
                    updatedAt = System.currentTimeMillis()
                )
            )
            _uiNotice.value = "Skill MCP guardada"
        }
    }

    fun deleteSkill(id: String) = viewModelScope.launch { repository.deleteSkill(id) }

    fun executeSkillIntoChat(skill: AssistantSkillEntity, activeProject: StudioProjectEntity?) {
        viewModelScope.launch {
            val mdOutput = assistantEngine.executeSkill(skill, activeProject, _activeBrowserTab.value, settings.value)
            val s = settings.value
            val sid = _activeSessionId.value ?: repository.createSession("Skill · ${skill.name}", s.activeMode.name).id.also {
                _activeSessionId.value = it
            }
            repository.saveMessage(
                ChatMessageEntity(
                    id = UUID.randomUUID().toString(),
                    sessionId = sid,
                    role = "model",
                    text = mdOutput,
                    modelBadge = "MCP Skill · ${skill.category}",
                    createdAt = System.currentTimeMillis()
                )
            )
            _uiNotice.value = "Skill '${skill.name}' ejecutada en proceso"
        }
    }

    fun refreshOnDeviceModels() {
        viewModelScope.launch {
            _onDeviceModels.value = assistantEngine.scanOnDeviceModels(settings.value, _loadedModelPath.value)
            rmeeRegistry.refreshAll(settings.value, _loadedModelPath.value)
        }
    }

    fun selectOnDeviceModel(model: OnDeviceModelEntry) {
        viewModelScope.launch {
            val availMb = assistantEngine.purgeRamAndReturnAvailableMb()
            _loadedModelPath.value = model.absolutePath
            preferences.setActiveLocalModel(model.fileName)
            refreshOnDeviceModels()
            _uiNotice.value = "RAM purgada (${availMb}MB libres) · Seleccionado ${model.fileName}"
        }
    }

    fun importOnDeviceModel(uri: Uri) {
        viewModelScope.launch {
            assistantEngine.importModelFromUri(uri).onSuccess { name ->
                refreshDiagnostics()
                refreshOnDeviceModels()
                _uiNotice.value = "Modelo importado: $name"
            }.onFailure { _uiNotice.value = it.localizedMessage ?: "Error al importar modelo" }
        }
    }

    fun deleteOnDeviceModel(model: OnDeviceModelEntry) {
        viewModelScope.launch {
            assistantEngine.deleteLocalModel(model.absolutePath)
            if (_loadedModelPath.value == model.absolutePath) _loadedModelPath.value = null
            refreshOnDeviceModels()
            _uiNotice.value = "Modelo eliminado de almacenamiento interno"
        }
    }

    fun purgeRamQuick() {
        viewModelScope.launch {
            val avail = assistantEngine.purgeRamAndReturnAvailableMb()
            _uiNotice.value = "RAM optimizada · $avail MB disponibles"
        }
    }

    fun setMode(mode: OrchestratorMode) = viewModelScope.launch { preferences.setActiveMode(mode) }

    fun setOfflineMode(offline: Boolean) = viewModelScope.launch {
        preferences.setOfflineMode(offline)
        preferences.setAiRoutingMode(if (offline) AiRoutingMode.OFFLINE_STRICT.name else AiRoutingMode.AUTO.name)
        refreshRmeeAndStorage()
    }

    fun setAiRoutingMode(mode: AiRoutingMode) = viewModelScope.launch {
        preferences.setAiRoutingMode(mode.name)
        when (mode) {
            AiRoutingMode.OFFLINE_STRICT -> preferences.setOfflineMode(true)
            AiRoutingMode.ONLINE_PRIORITY -> preferences.setOfflineMode(false)
            AiRoutingMode.AUTO -> preferences.setOfflineMode(false)
        }
        refreshRmeeAndStorage()
        _uiNotice.value = "Modo de enrutamiento IA: ${mode.label}"
    }

    fun markOnboardingPermissionsCompleted() = viewModelScope.launch {
        preferences.setOnboardingPermissionsCompleted(true)
    }

    fun setTemperature(value: Float) = viewModelScope.launch { preferences.setTemperature(value) }
    fun setMaxTokens(tokens: Int) = viewModelScope.launch { preferences.setMaxTokens(tokens) }
    fun toggleModule(moduleId: String, online: Boolean) = viewModelScope.launch {
        preferences.setModuleOnline(moduleId, online)
        refreshRmeeAndStorage()
    }

    fun setModuleCustomSetting(moduleId: String, key: String, value: Any) {
        viewModelScope.launch {
            preferences.setModuleCustomSetting(moduleId, key, value)
            when {
                moduleId == "TOOLS" && key == "usb_ttech_watchdog" && value is Boolean ->
                    preferences.updateUsbTtechPrefs(autoWatch = value)
                moduleId == "TOOLS" && key == "usb_ttech_boot_resume" && value is Boolean ->
                    preferences.updateUsbTtechPrefs(persistReboot = value)
                moduleId == "MEDIA" && key == "volume_skip_tracks" && value is Boolean ->
                    preferences.updateMediaPrefs(volumeSkipEnabled = value)
                moduleId == "MEDIA" && key == "notif_cover_art" && value is Boolean ->
                    preferences.updateMediaPrefs(showCoverNotification = value)
                moduleId == "SECURITY" && key == "web_mixed_block" && value is Boolean ->
                    preferences.updateSecurityShieldPrefs(blockMixed = value, webStrict = value)
                moduleId == "SECURITY" && key == "net_scan_alerts" && value is Boolean ->
                    preferences.updateSecurityShieldPrefs(scanDetection = value)
            }
        }
    }

    fun resetModuleCustomSettings(moduleId: String) {
        viewModelScope.launch {
            preferences.resetModuleCustomSettings(moduleId)
            _uiNotice.value = "Ajustes de módulo restablecidos"
        }
    }

    fun updateMediaPreferences(volumeSkip: Boolean? = null, showCoverNotif: Boolean? = null) {
        viewModelScope.launch { preferences.updateMediaPrefs(volumeSkip, showCoverNotif) }
    }

    fun updateSecurityShieldPreferences(
        webStrict: Boolean? = null,
        blockMixed: Boolean? = null,
        trafficShield: Boolean? = null,
        scanDetection: Boolean? = null
    ) {
        viewModelScope.launch {
            preferences.updateSecurityShieldPrefs(webStrict, blockMixed, trafficShield, scanDetection)
        }
    }

    fun setActiveLocalModel(modelName: String) {
        viewModelScope.launch {
            preferences.setActiveLocalModel(modelName)
            refreshOnDeviceModels()
            _uiNotice.value = "Modelo activo: $modelName (política 1 modelo en RAM)"
        }
    }

    fun updateAssistantPrefs(profileId: String? = null, handsFree: Boolean? = null, bubbleOpacity: Float? = null, bubbleSnap: Boolean? = null) {
        viewModelScope.launch { preferences.updateAssistantPrefs(profileId, handsFree, bubbleOpacity, bubbleSnap) }
    }

    fun updateInferenceConfig(contextSize: Int, cpuThreads: Int, topK: Int, topP: Float, repeatPenalty: Float, delegate: String, systemPrompt: String) {
        viewModelScope.launch {
            preferences.updateLocalAiConfig(contextSize, cpuThreads, topK, topP, repeatPenalty, delegate, systemPrompt, settings.value.autonomousCycleHours)
            refreshOnDeviceModels()
            _uiNotice.value = "Hiperparámetros de inferencia aplicados"
        }
    }

    fun setForegroundNotification(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setForegroundNotifications(enabled)
            val app = getApplication<Application>()
            if (enabled) {
                runCatching { OrchestratorForegroundService.start(app) }
                    .onSuccess { _uiNotice.value = "Notificación en primer plano activada" }
                    .onFailure { _uiNotice.value = "No se pudo iniciar servicio en primer plano: ${it.localizedMessage}" }
            } else {
                runCatching { OrchestratorForegroundService.stop(app) }
                _uiNotice.value = "Notificación en primer plano desactivada"
            }
        }
    }

    fun setBackgroundNotification(enabled: Boolean) = viewModelScope.launch { preferences.setBackgroundNotifications(enabled) }

    fun triggerBackgroundNotification() {
        runCatching {
            BackgroundSyncWorker.enqueueDiagnosticNotification(getApplication(), delaySeconds = 1L)
            _uiNotice.value = "Tarea en segundo plano programada con WorkManager"
        }.onFailure { _uiNotice.value = "WorkManager en espera: ${it.localizedMessage}" }
    }

    fun saveStudioFile(file: StudioFileEntity, newContent: String) {
        viewModelScope.launch {
            repository.saveStudioFile(file.copy(content = newContent, updatedAt = System.currentTimeMillis()))
            _uiNotice.value = "Guardado en Room y filesDir/${file.relativePath}"
        }
    }

    fun toggleConnector(connector: ServerConnectorEntity) {
        viewModelScope.launch {
            val nextEnabled = !connector.isEnabled
            repository.updateConnector(connector.copy(isEnabled = nextEnabled, statusLabel = if (nextEnabled) "Skill activa" else "Desconectado"))
        }
    }

    fun updateConnectorEndpoint(connector: ServerConnectorEntity, endpoint: String, skills: String) {
        viewModelScope.launch {
            repository.updateConnector(connector.copy(mcpEndpoint = endpoint.trim(), skillsSummary = skills.trim()))
            _uiNotice.value = "Conector ${connector.name} actualizado"
        }
    }

    fun importGgufModel(uri: Uri) = importOnDeviceModel(uri)

    fun refreshDiagnostics() {
        viewModelScope.launch { _diagnostics.value = repository.getDiagnostics() }
    }

    fun runTerminalCommand(command: String) {
        val trimmed = command.trim()
        if (trimmed.isBlank()) return
        if (trimmed.equals("clear", ignoreCase = true)) {
            _terminalHistory.value = emptyList()
            return
        }
        viewModelScope.launch {
            val output = repository.executeSafeTerminalCommand(trimmed)
            _terminalHistory.value = _terminalHistory.value + TerminalEntry(command = trimmed, output = output)
        }
    }

    private fun isSupportedTextDocument(fileName: String, mimeType: String): Boolean {
        val lowerName = fileName.lowercase()
        val allowedExts = listOf(".txt", ".md", ".kt", ".kts", ".java", ".py", ".ts", ".tsx", ".js", ".json", ".yaml", ".yml", ".xml", ".csv", ".log", ".sql", ".sh", ".env")
        return mimeType.startsWith("text/") || mimeType == "application/json" || mimeType == "application/xml" || allowedExts.any { lowerName.endsWith(it) }
    }

    companion object {
        const val MAX_TEXT_DOCUMENTS = 5
    }
}

