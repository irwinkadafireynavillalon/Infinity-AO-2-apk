package com.example.permissions

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.speech.SpeechRecognizer
import androidx.core.content.ContextCompat
import com.example.data.local.InfinitySettings
import com.example.service.InfinityNotificationHelper
import rikka.shizuku.Shizuku

enum class PermissionGrantStatus(val label: String) {
    GRANTED("Concedido"),
    DENIED("Denegado"),
    UNAVAILABLE("No disponible"),
    INSTALL_TIME("Concedido al instalar")
}

enum class PermissionRequestMechanism {
    RUNTIME_DIALOG,
    SHIZUKU_PROMPT,
    SETTINGS_INTENT,
    ZERO_PERMISSION_PICKER,
    INSTALL_TIME_AUTOMATIC
}

data class AuditedPermissionEntry(
    val id: String,
    val title: String,
    val manifestOrScope: String,
    val requiredByFeature: String,
    val status: PermissionGrantStatus,
    val mechanism: PermissionRequestMechanism,
    val runtimePermissionName: String? = null,
    val statusDetail: String = ""
)

object InfinityPermissionsAudit {

    fun auditAll(context: Context, settings: InfinitySettings): List<AuditedPermissionEntry> {
        val appContext = context.applicationContext
        val pm = appContext.packageManager
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val activeNet = cm?.activeNetwork
        val caps = activeNet?.let { cm.getNetworkCapabilities(it) }
        val hasNet = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true

        val notifStatus = when {
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU -> PermissionGrantStatus.INSTALL_TIME
            InfinityNotificationHelper.hasNotificationPermission(appContext) -> PermissionGrantStatus.GRANTED
            else -> PermissionGrantStatus.DENIED
        }

        val micGranted = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        val hasMicHardware = pm.hasSystemFeature(PackageManager.FEATURE_MICROPHONE)
        val micStatus = when {
            !hasMicHardware && !SpeechRecognizer.isRecognitionAvailable(appContext) -> PermissionGrantStatus.UNAVAILABLE
            micGranted -> PermissionGrantStatus.GRANTED
            else -> PermissionGrantStatus.DENIED
        }

        val hasCameraHw = pm.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)
        val cameraStatus = if (hasCameraHw) PermissionGrantStatus.GRANTED else PermissionGrantStatus.UNAVAILABLE

        val shizukuInstalled = runCatching {
            pm.getPackageInfo("moe.shizuku.privileged.api", 0)
            true
        }.getOrDefault(false)
        val shizukuAlive = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
        val shizukuPermitted = shizukuAlive && runCatching {
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)
        val shizukuStatus = when {
            !shizukuInstalled && !shizukuAlive -> PermissionGrantStatus.UNAVAILABLE
            shizukuPermitted -> PermissionGrantStatus.GRANTED
            else -> PermissionGrantStatus.DENIED
        }

        val powerMgr = appContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val ignoringBattery = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && powerMgr != null) {
            powerMgr.isIgnoringBatteryOptimizations(appContext.packageName)
        } else {
            true
        }

        val internetGranted = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.INTERNET
        ) == PackageManager.PERMISSION_GRANTED
        val networkStateGranted = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_NETWORK_STATE
        ) == PackageManager.PERMISSION_GRANTED

        return listOf(
            AuditedPermissionEntry(
                id = "internet_connectivity",
                title = "Internet y Estado de Red",
                manifestOrScope = "INTERNET · ACCESS_NETWORK_STATE",
                requiredByFeature = "Navegador, descargas autorizadas al iniciar, verificador DNS/VPN y conectores Online.",
                status = if (internetGranted && networkStateGranted) PermissionGrantStatus.INSTALL_TIME else PermissionGrantStatus.DENIED,
                mechanism = PermissionRequestMechanism.INSTALL_TIME_AUTOMATIC,
                statusDetail = "Red activa: ${if (hasNet) "Conectado" else "Sin enlace"} · Modo app: ${if (settings.isOfflineMode) "Offline estricto" else "Online controlado"}"
            ),
            AuditedPermissionEntry(
                id = "post_notifications",
                title = "Notificaciones",
                manifestOrScope = "POST_NOTIFICATIONS",
                requiredByFeature = "Servicio persistente del Orquestador y alertas en segundo plano (WorkManager).",
                status = notifStatus,
                mechanism = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) PermissionRequestMechanism.RUNTIME_DIALOG else PermissionRequestMechanism.INSTALL_TIME_AUTOMATIC,
                runtimePermissionName = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) Manifest.permission.POST_NOTIFICATIONS else null,
                statusDetail = if (notifStatus == PermissionGrantStatus.DENIED) {
                    "Necesario en Android 13+ solo si activas notificaciones o servicio persistente."
                } else {
                    "Activo en ajustes: primer plano=${settings.foregroundNotificationsEnabled}, segundo plano=${settings.backgroundNotificationsEnabled}"
                }
            ),
            AuditedPermissionEntry(
                id = "microphone_audio",
                title = "Micrófono y Grabación de Voz",
                manifestOrScope = "RECORD_AUDIO",
                requiredByFeature = "Dictado por voz en Chat y Grabadora real de notas de voz en Multimedia.",
                status = micStatus,
                mechanism = PermissionRequestMechanism.RUNTIME_DIALOG,
                runtimePermissionName = Manifest.permission.RECORD_AUDIO,
                statusDetail = "Solo se solicita al pulsar Micrófono o Grabar Voz."
            ),
            AuditedPermissionEntry(
                id = "camera_media_picker",
                title = "Cámara e Imágenes / Video (Photo Picker)",
                manifestOrScope = "ActivityResultContracts.PickVisualMedia (sin permiso amplio)",
                requiredByFeature = "Adjuntar fotos/videos en Chat, Sanitizador EXIF en Multimedia y fondos en Ajustes.",
                status = cameraStatus,
                mechanism = PermissionRequestMechanism.ZERO_PERMISSION_PICKER,
                statusDetail = "Cumple Google Play: usa Photo Picker oficial del sistema sin READ_MEDIA_IMAGES/VIDEO ni CAMERA innecesario."
            ),
            AuditedPermissionEntry(
                id = "files_documents_saf",
                title = "Archivos y Documentos (SAF / filesDir)",
                manifestOrScope = "OpenDocument · OpenDocumentTree · FileProvider",
                requiredByFeature = "Adjuntar documentos al chat, importar modelos GGUF/TFLite, explorar carpetas y exportar respaldos/ZIP/HTML.",
                status = PermissionGrantStatus.GRANTED,
                mechanism = PermissionRequestMechanism.ZERO_PERMISSION_PICKER,
                statusDetail = "Acceso explícito archivo-por-archivo o carpeta-por-carpeta sin READ_EXTERNAL_STORAGE."
            ),
            AuditedPermissionEntry(
                id = "foreground_background_services",
                title = "Servicios en Primer y Segundo Plano",
                manifestOrScope = "FOREGROUND_SERVICE · FOREGROUND_SERVICE_DATA_SYNC",
                requiredByFeature = "Orquestador en primer plano y ciclos de auditoría periódica con WorkManager.",
                status = PermissionGrantStatus.INSTALL_TIME,
                mechanism = PermissionRequestMechanism.SETTINGS_INTENT,
                statusDetail = if (ignoringBattery) "Exención de batería activa" else "Optimización de batería estándar (revisable en Ajustes)"
            ),
            AuditedPermissionEntry(
                id = "boot_completed",
                title = "Inicio Tras Reinicio del Dispositivo",
                manifestOrScope = "RECEIVE_BOOT_COMPLETED",
                requiredByFeature = "Reactivación automática de monitoreo/WorkManager si activas 'Auto-inicio al encender' en Studio.",
                status = PermissionGrantStatus.INSTALL_TIME,
                mechanism = PermissionRequestMechanism.INSTALL_TIME_AUTOMATIC,
                statusDetail = if (settings.bootAutoStartEnabled) "Habilitado por el usuario" else "Desactivado por defecto en Ajustes de Studio"
            ),
            AuditedPermissionEntry(
                id = "shizuku_special",
                title = "Acceso Especial vía Shizuku (uid=2000)",
                manifestOrScope = "moe.shizuku.privileged.api · INTERACT_BETWEEN_USERS",
                requiredByFeature = "Acciones avanzadas en Sistema (AppOps, Freeze, Standby) y Terminal rish sin Root.",
                status = shizukuStatus,
                mechanism = PermissionRequestMechanism.SHIZUKU_PROMPT,
                statusDetail = when {
                    shizukuStatus == PermissionGrantStatus.GRANTED -> "Binder Shizuku activo y autorizado"
                    shizukuAlive -> "Servicio Shizuku en ejecución; requiere autorización explícita"
                    shizukuInstalled -> "App Shizuku instalada pero inactiva; iníciala antes de autorizar"
                    else -> "App Shizuku no instalada en este dispositivo (opcional)"
                }
            )
        )
    }

    fun buildAppDetailsIntent(context: Context): Intent {
        return Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun buildNotificationSettingsIntent(context: Context): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            buildAppDetailsIntent(context)
        }
    }
}
