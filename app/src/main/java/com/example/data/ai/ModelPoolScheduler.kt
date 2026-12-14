package com.example.data.ai

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import com.example.data.local.InfinitySettings
import com.example.domain.model.MotorCentralCatalog
import java.io.File

data class DeviceHardwareQuota(
    val availableRamMb: Long,
    val totalRamMb: Long,
    val batteryPct: Int,
    val isCharging: Boolean,
    val thermalStatusLabel: String,
    val canLoadHeavyModel: Boolean,
    val allowMultipleModels: Boolean
)

data class LocalRuntimeHonestReport(
    val hasNativeJniRuntime: Boolean,
    val nativeLibrariesFound: List<String>,
    val installedWeightFiles: List<File>,
    val activeSelectedFile: File?,
    val hardwareQuota: DeviceHardwareQuota,
    val honestCapabilitySummary: String
)

/**
 * Pool de Modelos Locales (ModelPoolScheduler):
 * - Aplica la política de máximo 1 modelo pesado en RAM (salvo RAM libre >= 3072 MB).
 * - Verifica RAM, batería y estado térmico real del sistema antes de permitir carga.
 * - Cumple la Política de Honestidad: verifica presencia real de librerías JNI .so y pesos en filesDir.
 */
class ModelPoolScheduler(private val context: Context) {

    fun inspectHardwareQuota(): DeviceHardwareQuota {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(memInfo)
        val availMb = (memInfo.availMem / (1024L * 1024L)).coerceAtLeast(128L)
        val totalMb = (memInfo.totalMem / (1024L * 1024L)).coerceAtLeast(512L)

        val batteryIntent = runCatching {
            context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull()
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: 85
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100)?.takeIf { it > 0 } ?: 100
        val batteryPct = if (level >= 0) ((level * 100f) / scale).toInt().coerceIn(0, 100) else 85
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL

        val thermalLabel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            when (pm?.currentThermalStatus) {
                PowerManager.THERMAL_STATUS_NONE -> "Normal"
                PowerManager.THERMAL_STATUS_LIGHT -> "Tibio"
                PowerManager.THERMAL_STATUS_MODERATE -> "Moderado"
                PowerManager.THERMAL_STATUS_SEVERE -> "Alto (restringir)"
                PowerManager.THERMAL_STATUS_CRITICAL,
                PowerManager.THERMAL_STATUS_EMERGENCY,
                PowerManager.THERMAL_STATUS_SHUTDOWN -> "Crítico"
                else -> "Normal"
            }
        } else {
            "Normal"
        }

        val thermalOk = !thermalLabel.startsWith("Alto") && !thermalLabel.startsWith("Crítico")
        val batteryOk = batteryPct >= 15 || isCharging
        return DeviceHardwareQuota(
            availableRamMb = availMb,
            totalRamMb = totalMb,
            batteryPct = batteryPct,
            isCharging = isCharging,
            thermalStatusLabel = thermalLabel,
            canLoadHeavyModel = availMb >= 650L && thermalOk && batteryOk,
            allowMultipleModels = availMb >= 3072L && thermalOk
        )
    }

    fun inspectLocalRuntime(settings: InfinitySettings): LocalRuntimeHonestReport {
        val nativeDir = context.applicationInfo.nativeLibraryDir
        val soFiles = if (!nativeDir.isNullOrBlank()) {
            File(nativeDir).listFiles()?.filter { it.extension == "so" }?.map { it.name }.orEmpty()
        } else {
            emptyList()
        }
        val hasJni = soFiles.any {
            val n = it.lowercase()
            n.contains("llama") || n.contains("llm") || n.contains("mediapipe") || n.contains("litert")
        }

        val modelsDir = File(context.filesDir, "motor_central/ia_locales/modelos").apply { mkdirs() }
        val embedDir = File(context.filesDir, "motor_central/embeddings").apply { mkdirs() }
        val weights = (modelsDir.listFiles()?.filter { it.isFile && !it.name.endsWith(".part") }.orEmpty() +
            embedDir.listFiles()?.filter { it.isFile && !it.name.endsWith(".part") }.orEmpty())
            .sortedBy { it.name }

        val activeFile = weights.firstOrNull { it.name == settings.activeLocalModel }
        val quota = inspectHardwareQuota()

        val summary = when {
            hasJni && activeFile != null ->
                "Runtime JNI (${soFiles.joinToString()}) + pesos verificados: ${activeFile.name} (${activeFile.length() / (1024 * 1024)} MB)"
            activeFile != null ->
                "Pesos locales encontrados (${activeFile.name}), pero el APK actual no empaqueta librería nativa C++ (.so) para decodificación GGUF/MediaPipe; modo offline usa RAG + motor Kotlin determinístico en proceso."
            else ->
                "Sin pesos locales importados ni librería C++ .so empaquetada (${MotorCentralCatalog.ggufModels.size} referencias documentales en catálogo). Modo offline opera con RAG Offline verificado y herramientas en proceso."
        }

        return LocalRuntimeHonestReport(
            hasNativeJniRuntime = hasJni,
            nativeLibrariesFound = soFiles,
            installedWeightFiles = weights,
            activeSelectedFile = activeFile,
            hardwareQuota = quota,
            honestCapabilitySummary = summary
        )
    }
}
