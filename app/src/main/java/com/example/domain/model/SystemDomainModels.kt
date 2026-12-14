package com.example.domain.model

enum class SystemTab(val title: String) {
    CATALOGO("Catálogo"),
    PERMISOS_APPOPS("Permisos"),
    BATERIA_STANDBY("Batería"),
    BITACORA_RESPALDO("Bitácora")
}

enum class SystemInspectTab(val title: String) {
    GENERAL("General"),
    ALMACENAMIENTO("Almacenamiento"),
    FIRMAS("Firmas"),
    COMPONENTES("Componentes")
}

enum class SystemShizukuState(val badge: String) {
    ACTIVE("SHIZUKU ACTIVO"),
    NO_PERMISSION("SHIZUKU SIN PERMISO"),
    INACTIVE("SHIZUKU INACTIVO / ESTÁNDAR")
}

data class SystemShizukuInfo(
    val state: SystemShizukuState,
    val uid: Int = -1,
    val isShizukuAppInstalled: Boolean = false,
    val isAdbDebugActive: Boolean = false,
    val isRootAvailable: Boolean = false,
    val isRootEscalationEnabled: Boolean = false,
    val detail: String = ""
)

enum class SystemAppSafetyLevel(val label: String) {
    SAFE_TO_DISABLE("Seguro"),
    CAUTION("Precaución"),
    CRITICAL_SYSTEM("Crítico Boot")
}

enum class SystemAppCategoryFilter(val label: String) {
    ALL("Todas"),
    SYSTEM("Sistema"),
    SYSTEM_SAFE("Sistema Seguro"),
    SYSTEM_UPDATED("Sys Actualizadas"),
    APEX_OVERLAY("APEX / RRO"),
    HIDDEN_NO_ICON("Sin Icono"),
    USER("Usuario"),
    SPLIT_APKS("Split APKs")
}

enum class SystemAppStatusFilter(val label: String) {
    ALL("Todos"),
    ACTIVE("Activas"),
    STOPPED("Detenidas"),
    DISABLED("Deshabilitadas"),
    SUSPENDED("Suspendidas"),
    HIDDEN("Ocultas"),
    UNINSTALLED_USER0("Sin User 0")
}

enum class SystemAppPrivilegeFilter(val label: String) {
    ALL("Sin filtro"),
    SPECIAL_ACCESS("Permisos Especiales"),
    BATTERY_UNRESTRICTED("Sin Restricción Batería"),
    AUTO_START("Inicio Automático"),
    NATIVE_64("64-bit JNI"),
    NATIVE_32("32-bit JNI")
}

enum class SystemSortOption(val label: String) {
    NAME_ASC("Nombre A-Z"),
    PKG_ASC("PackageName A-Z"),
    SIZE_DESC("Tamaño Total ↓"),
    APK_SIZE_DESC("Tamaño APK ↓"),
    INSTALL_DATE_DESC("Instalación Reciente"),
    UPDATE_DATE_DESC("Actualización Reciente"),
    TARGET_SDK_DESC("TargetSDK ↓"),
    UID_ASC("UID ↑"),
    RAM_IMPACT_DESC("Consumo / Riesgo ↓")
}

enum class BatteryProfileMode(val label: String, val standbyBucket: String) {
    UNRESTRICTED("Sin restricciones", "active"),
    OPTIMIZED("Optimizada", "working_set"),
    RESTRICTED("Restringida", "restricted")
}

enum class StandbyBucketMode(val cliName: String, val label: String) {
    ACTIVE("active", "Active"),
    WORKING_SET("working_set", "Working Set"),
    FREQUENT("frequent", "Frequent"),
    RARE("rare", "Rare"),
    RESTRICTED("restricted", "Restricted")
}

data class SystemPackageRecord(
    val appName: String,
    val packageName: String,
    val uid: Int,
    val userId: Int,
    val versionName: String,
    val versionCode: Long,
    val minSdk: Int,
    val targetSdk: Int,
    val compileSdk: Int,
    val isSystem: Boolean,
    val isUpdatedSystem: Boolean,
    val isApex: Boolean,
    val isOverlay: Boolean,
    val hasLauncherIcon: Boolean,
    val isEnabled: Boolean,
    val isStopped: Boolean,
    val isSuspended: Boolean,
    val isHidden: Boolean,
    val isUninstalledUser0: Boolean,
    val isSplitApk: Boolean,
    val splitNames: List<String>,
    val baseApkPath: String,
    val splitPaths: List<String>,
    val splitSizesBytes: List<Long>,
    val dataDir: String,
    val deviceProtectedDataDir: String,
    val nativeLibDir: String,
    val nativeLibs: List<String>,
    val is64BitNative: Boolean,
    val systemFlagsSummary: String,
    val apkSizeBytes: Long,
    val dataSizeEstBytes: Long,
    val cacheSizeEstBytes: Long,
    val totalSizeBytes: Long,
    val firstInstallTime: Long,
    val lastUpdateTime: Long,
    val installerPackage: String,
    val signatureScheme: String,
    val signingSha256: String,
    val signingSha1: String,
    val signingMd5: String,
    val signingIssuerDn: String,
    val activities: List<String>,
    val exportedActivities: List<String>,
    val services: List<String>,
    val receivers: List<String>,
    val providers: List<String>,
    val metaDataKeys: List<String>,
    val requestedPermissions: List<String>,
    val grantedPermissions: Set<String>,
    val batteryMode: BatteryProfileMode,
    val standbyBucket: StandbyBucketMode,
    val hasSpecialAccess: Boolean,
    val hasAutoStart: Boolean,
    val safetyLevel: SystemAppSafetyLevel,
    val isFromShizukuQuery: Boolean = false
)

data class SpecialAppAccessSpec(
    val id: String,
    val title: String,
    val permissionName: String,
    val appOpName: String,
    val riskNote: String
)

data class AppOpMatrixSpec(
    val id: String,
    val group: String,
    val title: String,
    val permissionOrOp: String,
    val isRuntimePermission: Boolean
)

data class SystemSharePayload(
    val uris: List<android.net.Uri>,
    val mimeType: String,
    val title: String,
    val sha256: String
)

object SystemCatalog {
    val specialAppAccessList = listOf(
        SpecialAppAccessSpec("overlay", "Mostrar sobre otras apps", "android.permission.SYSTEM_ALERT_WINDOW", "SYSTEM_ALERT_WINDOW", "Puede dibujar ventanas flotantes o capturar toques."),
        SpecialAppAccessSpec("write_settings", "Modificar ajustes del sistema", "android.permission.WRITE_SETTINGS", "WRITE_SETTINGS", "Permite alterar brillo, tiempo de espera o configuración global."),
        SpecialAppAccessSpec("install_unknown", "Instalar apps desconocidas", "android.permission.REQUEST_INSTALL_PACKAGES", "REQUEST_INSTALL_PACKAGES", "Permite lanzar instaladores de archivos APK externos."),
        SpecialAppAccessSpec("notif_listener", "Acceso a notificaciones", "android.permission.BIND_NOTIFICATION_LISTENER_SERVICE", "ACCESS_NOTIFICATIONS", "Lee y descarta notificaciones de todas las apps."),
        SpecialAppAccessSpec("usage_stats", "Acceso a datos de uso", "android.permission.PACKAGE_USAGE_STATS", "GET_USAGE_STATS", "Monitorea historial de apertura de aplicaciones."),
        SpecialAppAccessSpec("all_files", "Acceso a todos los archivos", "android.permission.MANAGE_EXTERNAL_STORAGE", "MANAGE_EXTERNAL_STORAGE", "Lectura y escritura amplia fuera del directorio propio."),
        SpecialAppAccessSpec("device_admin", "Administrador del dispositivo", "android.permission.BIND_DEVICE_ADMIN", "DEVICE_ADMIN", "Puede bloquear pantalla o impedir desinstalación directa."),
        SpecialAppAccessSpec("exact_alarm", "Alarmas y recordatorios exactos", "android.permission.SCHEDULE_EXACT_ALARM", "SCHEDULE_EXACT_ALARM", "Despierta la CPU en horarios precisos."),
        SpecialAppAccessSpec("dnd_access", "Acceso a No Molestar", "android.permission.ACCESS_NOTIFICATION_POLICY", "ACCESS_NOTIFICATIONS", "Controla modo silencio y reglas de interrupción."),
        SpecialAppAccessSpec("accessibility", "Servicios de Accesibilidad", "android.permission.BIND_ACCESSIBILITY_SERVICE", "ACCESSIBILITY", "Riesgo alto: lee contenido en pantalla y simula gestos.")
    )

    val appOpMatrixList = listOf(
        AppOpMatrixSpec("cam", "Sensores y Privacidad", "Cámara", "android.permission.CAMERA", true),
        AppOpMatrixSpec("mic", "Sensores y Privacidad", "Micrófono", "android.permission.RECORD_AUDIO", true),
        AppOpMatrixSpec("loc_fine", "Sensores y Privacidad", "Ubicación precisa", "android.permission.ACCESS_FINE_LOCATION", true),
        AppOpMatrixSpec("loc_bg", "Sensores y Privacidad", "Ubicación en segundo plano", "android.permission.ACCESS_BACKGROUND_LOCATION", true),
        AppOpMatrixSpec("body", "Sensores y Privacidad", "Sensores corporales", "android.permission.BODY_SENSORS", true),
        AppOpMatrixSpec("activity", "Sensores y Privacidad", "Actividad física", "android.permission.ACTIVITY_RECOGNITION", true),
        AppOpMatrixSpec("contacts", "Datos Personales", "Contactos", "android.permission.READ_CONTACTS", true),
        AppOpMatrixSpec("call_log", "Datos Personales", "Registro de llamadas", "android.permission.READ_CALL_LOG", true),
        AppOpMatrixSpec("phone", "Datos Personales", "Teléfono / Estado", "android.permission.READ_PHONE_STATE", true),
        AppOpMatrixSpec("sms", "Datos Personales", "SMS", "android.permission.READ_SMS", true),
        AppOpMatrixSpec("calendar", "Datos Personales", "Calendario", "android.permission.READ_CALENDAR", true),
        AppOpMatrixSpec("storage", "Datos Personales", "Almacenamiento / Fotos y videos", "android.permission.READ_MEDIA_IMAGES", true),
        AppOpMatrixSpec("clip_read", "Control Operativo AppOps", "Leer portapapeles", "READ_CLIPBOARD", false),
        AppOpMatrixSpec("clip_write", "Control Operativo AppOps", "Escribir portapapeles", "WRITE_CLIPBOARD", false),
        AppOpMatrixSpec("boot", "Control Operativo AppOps", "Inicio automático (BOOT_COMPLETED)", "BOOT_COMPLETED", false),
        AppOpMatrixSpec("wakelock", "Control Operativo AppOps", "Mantener pantalla/CPU activa (WAKE_LOCK)", "WAKE_LOCK", false),
        AppOpMatrixSpec("vibrate", "Control Operativo AppOps", "Vibración", "VIBRATE", false),
        AppOpMatrixSpec("shortcut", "Control Operativo AppOps", "Instalar accesos directos", "INSTALL_SHORTCUT", false),
        AppOpMatrixSpec("bg_data", "Control Operativo AppOps", "Ejecución / Datos en segundo plano", "RUN_IN_BACKGROUND", false)
    )

    val criticalBootPrefixes = listOf(
        "android",
        "com.android.systemui",
        "com.android.settings",
        "com.android.phone",
        "com.android.providers.settings",
        "com.android.providers.telephony",
        "com.android.shell",
        "com.android.permissioncontroller",
        "com.google.android.permissioncontroller",
        "com.android.inputmethod",
        "com.android.launcher"
    )

    val cautionPrefixes = listOf(
        "com.google.android.gms",
        "com.google.android.gsf",
        "com.android.vending",
        "com.android.webview",
        "com.google.android.webview",
        "moe.shizuku.privileged.api"
    )

    fun classifySafety(packageName: String, isSystem: Boolean, isApex: Boolean): SystemAppSafetyLevel {
        if (!isSystem) return SystemAppSafetyLevel.SAFE_TO_DISABLE
        if (isApex || criticalBootPrefixes.any { packageName == it || packageName.startsWith("$it.") }) {
            return SystemAppSafetyLevel.CRITICAL_SYSTEM
        }
        if (cautionPrefixes.any { packageName == it || packageName.startsWith("$it.") }) {
            return SystemAppSafetyLevel.CAUTION
        }
        return SystemAppSafetyLevel.SAFE_TO_DISABLE
    }
}
