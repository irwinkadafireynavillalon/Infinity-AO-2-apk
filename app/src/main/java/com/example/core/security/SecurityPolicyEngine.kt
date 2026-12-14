package com.example.core.security

import android.content.Context
import android.os.Build
import com.example.core.orchestrator.ReguladorRefutador
import com.example.core.orchestrator.SecurityVerdict
import com.example.core.orchestrator.TaskRequest
import com.example.data.local.ConnectionAccountEntity
import com.example.data.local.InfinitySettings
import com.example.ui.screens.security.SecurityAuditFinding
import com.example.ui.screens.security.runRealSecurityAudit
import java.security.KeyStore

data class SecurityPolicySnapshot(
    val overallScorePct: Int,
    val activeShieldsCount: Int,
    val totalShieldsCount: Int,
    val keystoreReady: Boolean,
    val localPortBlockerActive: Boolean,
    val connectedAccountsCount: Int,
    val riskLevelLabel: String,
    val findings: List<SecurityAuditFinding>,
    val sanitizedPolicySummary: String
)

/**
 * Motor Transversal de Políticas de Seguridad (PDF Maestro v10).
 * Conecta el análisis del dispositivo, escudos activos, bloqueo de puertos de ReguladorRefutador,
 * salud de AndroidKeyStore y cuentas vinculadas sin exponer secretos.
 */
class SecurityPolicyEngine(
    private val context: Context,
    private val regulador: ReguladorRefutador = ReguladorRefutador(context)
) {

    fun evaluatePolicySnapshot(
        settings: InfinitySettings,
        accounts: List<ConnectionAccountEntity> = emptyList()
    ): SecurityPolicySnapshot {
        val shields = listOf(
            settings.shieldBleAntiTrack,
            settings.shieldNfcAntiSkim,
            settings.shieldWifiArp,
            settings.shieldBaseband,
            settings.shieldAdbGuard,
            settings.shieldAntiBadUsb,
            settings.shieldWebRtcLeak,
            settings.securityWebStrictMode,
            settings.securityBlockMixedContent,
            settings.securityTrafficShield
        )
        val activeShields = shields.count { it }
        val keystoreReady = runCatching {
            KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            true
        }.getOrDefault(false)

        val probeBlockDecision = regulador.auditRequest(
            request = TaskRequest(
                originModule = "security_self_test",
                targetCapability = "port_policy",
                payload = "check http://127.0.0.1:8080"
            ),
            settings = settings,
            activeRules = emptyList(),
            isConnectedOnline = !settings.isOfflineMode
        )
        val portBlockerActive = probeBlockDecision.verdict == SecurityVerdict.DENY
        val findings = runRealSecurityAudit(context, settings)
        val okFindings = findings.count { it.isOk }
        val connectedAccounts = accounts.count { it.status == "CONECTADO" }

        val shieldWeight = (activeShields.toFloat() / shields.size.toFloat()) * 55f
        val auditWeight = (okFindings.toFloat() / findings.size.coerceAtLeast(1).toFloat()) * 30f
        val policyWeight = (if (portBlockerActive) 10f else 0f) + (if (keystoreReady) 5f else 2f)
        val score = (shieldWeight + auditWeight + policyWeight).toInt().coerceIn(0, 100)

        val riskLabel = when {
            score >= 85 -> "Blindaje Óptimo"
            score >= 65 -> "Protección Estándar"
            else -> "Atención Requerida"
        }

        val summary = buildString {
            append("Política Infinity AOS ($riskLabel · $score/100) · ")
            append("Escudos $activeShields/${shields.size} · ")
            append("Puertos locales=${if (portBlockerActive) "BLOQUEADOS" else "REVISAR"} · ")
            append("KeyStore=${if (keystoreReady) "Hardware/OS" else "Fallback"} · ")
            append("Android ${Build.VERSION.RELEASE} · Conexiones activas=$connectedAccounts")
        }

        return SecurityPolicySnapshot(
            overallScorePct = score,
            activeShieldsCount = activeShields,
            totalShieldsCount = shields.size,
            keystoreReady = keystoreReady,
            localPortBlockerActive = portBlockerActive,
            connectedAccountsCount = connectedAccounts,
            riskLevelLabel = riskLabel,
            findings = findings,
            sanitizedPolicySummary = regulador.redactSecrets(summary)
        )
    }
}
