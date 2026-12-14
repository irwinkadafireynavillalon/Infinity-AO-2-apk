package com.example.core.orchestrator

import android.content.Context
import com.example.data.local.AssistantRuleEntity
import com.example.data.local.InfinityDao
import com.example.data.local.InfinitySettings
import com.example.data.local.TaskContinuityEntity
import com.example.domain.model.CoreModuleId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * Bus tipado central en proceso (sin puertos HTTP ni sockets) que coordina
 * el ciclo de vida de 14 estados, auditoría del ReguladorRefutador,
 * idempotencia y cola de continuidad persistente en Room.
 */
class CentralOrchestratorBus(
    private val context: Context,
    private val dao: InfinityDao,
    private val regulador: ReguladorRefutador = ReguladorRefutador(context)
) {
    private val workerScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _currentTaskStatus = MutableStateFlow<TaskStatus?>(
        TaskStatus(
            taskId = "boot",
            state = OrchestratorLifecycleState.IDLE,
            detail = "Bus tipado en proceso listo",
            progressFraction = 0f
        )
    )
    val currentTaskStatus: StateFlow<TaskStatus?> = _currentTaskStatus.asStateFlow()

    private val _auditEvents = MutableStateFlow<List<AuditEvent>>(emptyList())
    val auditEvents: StateFlow<List<AuditEvent>> = _auditEvents.asStateFlow()

    private val _capabilities = MutableStateFlow(buildDefaultCapabilities())
    val capabilities: StateFlow<List<CapabilityDescriptor>> = _capabilities.asStateFlow()

    @Volatile
    private var cancelledTaskIds = mutableSetOf<String>()

    fun recordAuditEvent(event: AuditEvent) {
        _auditEvents.value = (listOf(event) + _auditEvents.value).take(120)
    }

    fun requestCancelTask(taskId: String) {
        cancelledTaskIds.add(taskId)
        val cur = _currentTaskStatus.value
        if (cur?.taskId == taskId) {
            updateStatus(taskId, OrchestratorLifecycleState.CANCELLED, "Cancelado por el usuario", 1f)
        }
    }

    suspend fun recoverInterruptedTasksOnBoot(): Int = withContext(Dispatchers.IO) {
        val pending = runCatching { dao.getPendingContinuityTasksOnce() }.getOrDefault(emptyList())
        val now = System.currentTimeMillis()
        pending.forEach { task ->
            val recoveredState = if (task.attempts < 2) {
                OrchestratorLifecycleState.INTERRUPTED.name
            } else {
                OrchestratorLifecycleState.FAILED.name
            }
            dao.upsertTaskContinuity(
                task.copy(
                    state14 = recoveredState,
                    lastError = "Sesión previa interrumpida antes de concluir; lista para reanudar o auditar.",
                    updatedAt = now
                )
            )
        }
        pending.size
    }

    fun updateStateExternal(
        taskId: String,
        state: OrchestratorLifecycleState,
        detail: String,
        progressFraction: Float
    ) {
        updateStatus(taskId, state, detail, progressFraction)
    }

    suspend fun dispatchTask(
        request: TaskRequest,
        settings: InfinitySettings,
        activeRules: List<AssistantRuleEntity>,
        isConnectedOnline: Boolean,
        bypassConfirmation: Boolean = false,
        onExecute: suspend (RegulatorAuditDecision) -> TaskResult
    ): TaskResult {
        val startedAt = System.currentTimeMillis()
        val existingByKey = withContext(Dispatchers.IO) {
            dao.getTaskByIdempotencyKey(request.idempotencyKey)
        }
        if (existingByKey != null && existingByKey.state14 == OrchestratorLifecycleState.COMPLETED.name) {
            val cached = runCatching {
                JSONObject(existingByKey.checkpointJson).optString("outputText")
            }.getOrNull().orEmpty()
            if (cached.isNotBlank()) {
                return TaskResult(
                    taskId = existingByKey.taskId,
                    success = true,
                    finalState = OrchestratorLifecycleState.COMPLETED,
                    outputText = cached
                )
            }
        }

        try {
            persistCheckpoint(request, OrchestratorLifecycleState.RECEIVING, 0, "")
            updateStatus(request.id, OrchestratorLifecycleState.RECEIVING, "Recibiendo solicitud desde ${request.originModule}", 0.08f)

            updateStatus(request.id, OrchestratorLifecycleState.ANALYZING, "Analizando intención, contexto y adjuntos", 0.18f)
            persistCheckpoint(request, OrchestratorLifecycleState.ANALYZING, 0, "")

            updateStatus(request.id, OrchestratorLifecycleState.PLANNING, "Planificando ruta (${settings.aiRoutingMode})", 0.28f)
            persistCheckpoint(request, OrchestratorLifecycleState.PLANNING, 0, "")

            updateStatus(request.id, OrchestratorLifecycleState.CHECKING, "Auditando ReguladorRefutador, RAM y políticas", 0.40f)
            val decision = regulador.auditRequest(request, settings, activeRules, isConnectedOnline)
            recordAuditEvent(
                AuditEvent(
                    moduleId = request.originModule,
                    action = request.targetCapability,
                    verdict = decision.verdict,
                    detail = decision.reason
                )
            )

            when (decision.verdict) {
                SecurityVerdict.DENY -> {
                    persistCheckpoint(request, OrchestratorLifecycleState.FAILED, 1, decision.reason)
                    updateStatus(request.id, OrchestratorLifecycleState.FAILED, decision.reason, 1f)
                    return TaskResult(
                        taskId = request.id,
                        success = false,
                        finalState = OrchestratorLifecycleState.FAILED,
                        outputText = decision.reason,
                        durationMs = System.currentTimeMillis() - startedAt
                    )
                }
                SecurityVerdict.CONFIRM -> if (!bypassConfirmation) {
                    persistCheckpoint(request, OrchestratorLifecycleState.WAITING, 0, decision.reason)
                    updateStatus(request.id, OrchestratorLifecycleState.WAITING, decision.reason, 0.45f)
                    return TaskResult(
                        taskId = request.id,
                        success = false,
                        finalState = OrchestratorLifecycleState.WAITING,
                        outputText = decision.reason,
                        durationMs = System.currentTimeMillis() - startedAt
                    )
                }
                SecurityVerdict.ALLOW -> Unit
            }

            if (cancelledTaskIds.contains(request.id)) {
                persistCheckpoint(request, OrchestratorLifecycleState.CANCELLED, 1, "Cancelado antes de ejecutar")
                return TaskResult(
                    taskId = request.id,
                    success = false,
                    finalState = OrchestratorLifecycleState.CANCELLED,
                    outputText = "Tarea cancelada por el usuario.",
                    durationMs = System.currentTimeMillis() - startedAt
                )
            }

            updateStatus(request.id, OrchestratorLifecycleState.EXECUTING, "Ejecutando en proceso (${decision.recommendedRoute})", 0.62f)
            persistCheckpoint(request, OrchestratorLifecycleState.EXECUTING, 1, "")

            val result = try {
                onExecute(decision)
            } catch (e: CancellationException) {
                persistCheckpoint(request, OrchestratorLifecycleState.CANCELLED, 1, "Cancelación cooperativa")
                updateStatus(request.id, OrchestratorLifecycleState.CANCELLED, "Cancelado", 1f)
                throw e
            } catch (e: Exception) {
                updateStatus(request.id, OrchestratorLifecycleState.RECOVERING, "Intentando recuperación tras error: ${e.localizedMessage}", 0.78f)
                persistCheckpoint(request, OrchestratorLifecycleState.RECOVERING, 2, e.localizedMessage ?: "Error de ejecución")
                throw e
            }

            val finalState = result.finalState
            persistCheckpoint(
                request = request,
                state = finalState,
                attempts = 1,
                error = if (result.success) "" else result.outputText,
                outputPreview = result.outputText.take(400)
            )
            updateStatus(
                request.id,
                finalState,
                if (result.success) "Completado (${result.durationMs} ms)" else result.outputText.take(120),
                1f
            )
            return result
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = e.localizedMessage ?: e.javaClass.simpleName
            persistCheckpoint(request, OrchestratorLifecycleState.FAILED, 2, msg)
            updateStatus(request.id, OrchestratorLifecycleState.FAILED, msg, 1f)
            return TaskResult(
                taskId = request.id,
                success = false,
                finalState = OrchestratorLifecycleState.FAILED,
                outputText = msg,
                durationMs = System.currentTimeMillis() - startedAt
            )
        }
    }

    private fun updateStatus(
        taskId: String,
        state: OrchestratorLifecycleState,
        detail: String,
        progressFraction: Float
    ) {
        _currentTaskStatus.value = TaskStatus(
            taskId = taskId,
            state = state,
            detail = detail,
            progressFraction = progressFraction.coerceIn(0f, 1f)
        )
    }

    private fun persistCheckpoint(
        request: TaskRequest,
        state: OrchestratorLifecycleState,
        attempts: Int,
        error: String,
        outputPreview: String = ""
    ) {
        workerScope.launch(Dispatchers.IO) {
            runCatching {
                val now = System.currentTimeMillis()
                val cp = JSONObject().apply {
                    put("route", request.targetCapability)
                    put("state14", state.name)
                    if (outputPreview.isNotBlank()) put("outputText", outputPreview)
                }.toString()
                dao.upsertTaskContinuity(
                    TaskContinuityEntity(
                        taskId = request.id,
                        originModule = request.originModule,
                        targetCapability = request.targetCapability,
                        state14 = state.name,
                        idempotencyKey = request.idempotencyKey,
                        payloadSanitized = regulador.redactSecrets(request.payload.take(400)),
                        checkpointJson = cp,
                        attempts = attempts,
                        lastError = error.take(240),
                        createdAt = request.createdAt,
                        updatedAt = now
                    )
                )
            }
        }
    }

    private fun buildDefaultCapabilities(): List<CapabilityDescriptor> = listOf(
        CapabilityDescriptor("chat.hybrid", CoreModuleId.CHATBOT.route, "Chat Multimodal Híbrido", "Enrutamiento AUTO/Offline/Online con RAG", supportsOffline = true),
        CapabilityDescriptor("studio.build", CoreModuleId.STUDIO.route, "Studio IDE & Linter AST", "Edición, sandbox, linter AST y pipeline de 7 etapas", supportsOffline = true),
        CapabilityDescriptor("tools.taller", CoreModuleId.TOOLS.route, "Taller Universal & Modelos", "Gestión de GGUF, bóveda OTG y RAM", supportsOffline = true),
        CapabilityDescriptor("system.shizuku", CoreModuleId.SYSTEM.route, "Sistema & Shizuku", "Auditoría de paquetes, APKs y Binder UID 2000", supportsOffline = true, requiresUserConfirmationOnWrite = true),
        CapabilityDescriptor("files.vault", CoreModuleId.FILES.route, "Archivo & 4 Niveles", "Explorador dual, ZIP/HEX y almacenamiento protegido", supportsOffline = true),
        CapabilityDescriptor("browser.portal", CoreModuleId.BROWSER.route, "Navegador Privado", "AdBlock, HTTPS-Only y anti-huella", supportsOffline = false),
        CapabilityDescriptor("terminal.inproc", CoreModuleId.TERMINAL.route, "Terminal Local en Proceso", "Sesiones interactivas Bash/Nix/Shizuku sin puertos", supportsOffline = true),
        CapabilityDescriptor("mcp.skills", CoreModuleId.MCP_SKILLS.route, "MCP Skills & Conectores", "Puentes GitHub, Google, Copilot, Codex, Supabase", supportsOffline = true),
        CapabilityDescriptor("security.policy", CoreModuleId.SECURITY.route, "Seguridad & Bóveda AES", "ReguladorRefutador, DNS/VPN y KeyStore AES-256-GCM", supportsOffline = true),
        CapabilityDescriptor("media.mx", CoreModuleId.MEDIA.route, "Media & Voz", "Reproductor Media3, EXIF cleaner y grabadora", supportsOffline = true),
        CapabilityDescriptor("portal.web", CoreModuleId.PORTAL.route, "Portal HTML5", "Exportación estática offline en filesDir/portal_web", supportsOffline = true),
        CapabilityDescriptor("automation.wm", CoreModuleId.AUTOMATION.route, "Automatización WorkManager", "Reglas locales con guardia anti-bucle", supportsOffline = true),
        CapabilityDescriptor("alpha.lab", CoreModuleId.ALPHA.route, "Alpha Ω Lab", "Laboratorio autónomo de análisis y sondas", supportsOffline = true)
    )
}
