package com.example.core.orchestrator

import android.app.ActivityManager
import android.content.Context
import com.example.data.local.AssistantRuleEntity
import com.example.data.local.InfinitySettings

/**
 * ReguladorRefutador + Motor Transversal de Políticas de Seguridad.
 * Audita riesgos, puertos prohibidos, fuga de secretos, RAM real y reglas antes de ejecutar tareas.
 */
class ReguladorRefutador(private val context: Context) {

    private val prohibitedServerTokens = listOf(
        "127.0.0.1:",
        "localhost:",
        "0.0.0.0:",
        "python -m http",
        "python3 -m http",
        "nc -l",
        "ncat -l",
        "socat tcp-listen",
        "serversocket("
    )

    private val destructiveCommandPatterns = listOf(
        "rm -rf /" to "Eliminación recursiva en raíz",
        "rm -rf" to "Eliminación recursiva forzada",
        "dd if=" to "Escritura directa por bloques",
        "mkfs" to "Formateo de partición",
        "fastboot erase" to "Borrado de partición en bootloader",
        "pm uninstall" to "Desinstalación de paquete Android",
        "pm clear" to "Borrado de datos de aplicación",
        "chmod 777" to "Exposición total de permisos POSIX",
        "wipe data" to "Restablecimiento destructivo de datos"
    )

    private val secretPatterns = listOf(
        Regex("""ghp_[A-Za-z0-9]{20,}"""),
        Regex("""github_pat_[A-Za-z0-9_]{20,}"""),
        Regex("""sk-[A-Za-z0-9_-]{20,}"""),
        Regex("""AIza[0-9A-Za-z_-]{25,}"""),
        Regex("""eyJ[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+"""),
        Regex("""(?i)(api_key|apikey|secret|password|token)\s*[:=]\s*['"]?([^\s'"]{8,})['"]?""")
    )

    fun readAvailableRamMb(): Long {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return 1024L
        val memInfo = ActivityManager.MemoryInfo()
        am.getMemoryInfo(memInfo)
        return (memInfo.availMem / (1024L * 1024L)).coerceAtLeast(1L)
    }

    fun redactSecrets(input: String): String {
        var result = input
        secretPatterns.forEach { regex ->
            result = regex.replace(result) { match ->
                val head = match.value.take(6)
                "$head***[REDACTADO_POR_SEGURIDAD]"
            }
        }
        return result
    }

    fun auditRequest(
        request: TaskRequest,
        settings: InfinitySettings,
        activeRules: List<AssistantRuleEntity>,
        isConnectedOnline: Boolean
    ): RegulatorAuditDecision {
        val availRamMb = readAvailableRamMb()
        val lower = request.payload.lowercase()
        val sanitized = redactSecrets(request.payload)

        // 1. Prohibición estricta de puertos locales o servidores HTTP embebidos
        val blockedServerToken = prohibitedServerTokens.firstOrNull { lower.contains(it) }
        if (blockedServerToken != null) {
            return RegulatorAuditDecision(
                verdict = SecurityVerdict.DENY,
                reason = "Bloqueado por arquitectura en proceso: no se permiten servidores HTTP ni puertos locales ($blockedServerToken).",
                sanitizedPayload = sanitized,
                availableRamMb = availRamMb,
                recommendedRoute = "BLOCKED_PORT_POLICY"
            )
        }

        // 2. Política Offline estricta / Firewall Estricto
        if (request.requiresNetwork && settings.isOfflineMode) {
            return RegulatorAuditDecision(
                verdict = SecurityVerdict.DENY,
                reason = "Modo Offline Estricto activo: tráfico saliente bloqueado por política de red.",
                sanitizedPayload = sanitized,
                availableRamMb = availRamMb,
                recommendedRoute = "OFFLINE_LOCAL"
            )
        }

        // 3. Evaluación de reglas destructivas activas del Guardián
        val confirmationEnabled = activeRules.any { it.isEnabled && it.requiresConfirmation }
        if (confirmationEnabled) {
            val riskMatch = destructiveCommandPatterns.firstOrNull { (token, _) -> lower.contains(token) }
            if (riskMatch != null) {
                return RegulatorAuditDecision(
                    verdict = SecurityVerdict.CONFIRM,
                    reason = "Acción de alto riesgo detectada ('${riskMatch.first}': ${riskMatch.second}). Requiere confirmación explícita.",
                    sanitizedPayload = sanitized,
                    availableRamMb = availRamMb,
                    recommendedRoute = "USER_CONFIRMATION_REQUIRED"
                )
            }
        }

        // 4. Alerta de memoria baja para carga de modelos pesados
        val route = when {
            settings.isOfflineMode || !isConnectedOnline -> "LOCAL_IN_PROCESS"
            availRamMb < 450L -> "ONLINE_CLOUD_LOW_RAM"
            else -> "HYBRID_AUTO"
        }

        return RegulatorAuditDecision(
            verdict = SecurityVerdict.ALLOW,
            reason = "Auditoría aprobada · RAM libre ${availRamMb} MB · Ruta: $route",
            sanitizedPayload = sanitized,
            availableRamMb = availRamMb,
            recommendedRoute = route
        )
    }
}
