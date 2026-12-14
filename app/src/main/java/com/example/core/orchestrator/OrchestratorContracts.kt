package com.example.core.orchestrator

import java.util.UUID

/**
 * Estados estandarizados del Orquestador Central según especificación Maestra v10 (14 estados).
 */
enum class OrchestratorLifecycleState(val label: String) {
    IDLE("Idle"),
    RECEIVING("Receiving"),
    ANALYZING("Analyzing"),
    PLANNING("Planning"),
    CHECKING("Checking"),
    WAITING("Waiting"),
    EXECUTING("Executing"),
    DELEGATING("Delegating"),
    RECOVERING("Recovering"),
    PARTIALLY_COMPLETED("Partially completed"),
    COMPLETED("Completed"),
    FAILED("Failed"),
    CANCELLED("Cancelled"),
    INTERRUPTED("Interrupted")
}

enum class AiRoutingMode(val label: String, val description: String) {
    AUTO("AUTO (Híbrido)", "Enruta automáticamente entre IA local y nube según red, RAM y complejidad"),
    OFFLINE_STRICT("Offline Estricto", "Bloquea toda salida de red; usa solo modelos locales, RAG y herramientas en proceso"),
    ONLINE_PRIORITY("Online Prioritario", "Prioriza Gemini vía Firebase AI Logic con respaldo local ante fallo")
}

enum class SecurityVerdict {
    ALLOW,
    CONFIRM,
    DENY
}

data class TaskRequest(
    val id: String = UUID.randomUUID().toString(),
    val originModule: String,
    val targetCapability: String,
    val payload: String,
    val metadata: Map<String, String> = emptyMap(),
    val requiresNetwork: Boolean = false,
    val idempotencyKey: String = UUID.randomUUID().toString(),
    val createdAt: Long = System.currentTimeMillis()
)

data class TaskStatus(
    val taskId: String,
    val state: OrchestratorLifecycleState,
    val detail: String,
    val progressFraction: Float = 0f,
    val updatedAt: Long = System.currentTimeMillis()
)

data class TaskResult(
    val taskId: String,
    val success: Boolean,
    val finalState: OrchestratorLifecycleState,
    val outputText: String,
    val citations: List<String> = emptyList(),
    val artifacts: List<String> = emptyList(),
    val durationMs: Long = 0L
)

data class CapabilityDescriptor(
    val id: String,
    val moduleId: String,
    val title: String,
    val description: String,
    val supportsOffline: Boolean,
    val requiresUserConfirmationOnWrite: Boolean = false
)

data class AuditEvent(
    val id: String = UUID.randomUUID().toString(),
    val moduleId: String,
    val action: String,
    val verdict: SecurityVerdict,
    val detail: String,
    val timestampMs: Long = System.currentTimeMillis()
)

data class RegulatorAuditDecision(
    val verdict: SecurityVerdict,
    val reason: String,
    val sanitizedPayload: String,
    val availableRamMb: Long,
    val recommendedRoute: String
)
