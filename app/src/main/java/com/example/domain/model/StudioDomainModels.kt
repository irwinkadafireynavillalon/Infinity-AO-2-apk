package com.example.domain.model

enum class StudioSection(val title: String) {
    KERNEL("Núcleo & Autónomo"),
    DESIGNER("Diseñador Apps"),
    PROJECTS("Proyectos"),
    IDE("IDE & Iconos"),
    QA_SANDBOX("AST & Logcat"),
    BUILD("Compilar APK/AAB"),
    MODELS_MCP("IA Local & MCP"),
    HARDWARE("Hardware & RAM"),
    WORKSPACE_APPS("Workspace & Apps"),
    THEMES_ACCOUNT("Temas & Cuenta"),
    NETWORK("Red & Escudos")
}

enum class ProjectTemplate(val label: String, val description: String, val defaultPackageSuffix: String) {
    SCRATCH("Desde Cero", "Arquitectura limpia MVVM + Compose + Room", "cleanapp"),
    ECOMMERCE("E-Commerce & Pagos", "Catálogo, carrito, checkout y recibos", "shoppay"),
    SECURITY_SUITE("Suite de Seguridad y Red", "Auditoría local, escudos y registros", "secsuite"),
    SAAS_AUTOMATION("Plataforma SaaS + Automatización", "Flujos WorkManager, métricas y panel", "saasflow"),
    DIGITAL_WALLET_POS("Billetera Digital / POS", "Cobros QR, ledger SQLite y arqueo", "walletpos")
}

enum class ProjectEngine(val label: String) {
    ANDROID_KOTLIN_COMPOSE("Android Nativo (Kotlin + Compose + Gradle)"),
    DUAL_MULTIPLATFORM("Multiplataforma Dual (KMP Shared)"),
    PWA_HYBRID("Web Progresiva Empaquetada")
}

enum class SdkModuleOption(
    val id: String,
    val label: String,
    val gradleLine: String
) {
    COMPOSE_M3("compose_m3", "Jetpack Compose + Material 3", "implementation(libs.androidx.compose.material3)"),
    NAV_ROOM_WORK("nav_room_work", "Navigation, Room, Lifecycle, Coroutines & WorkManager", "implementation(libs.androidx.room.ktx)\nimplementation(libs.androidx.work.runtime.ktx)"),
    NDK_SIGN("ndk_sign", "Puente Nativo C/C++ (NDK) + Firma V2/V3", "externalNativeBuild { cmake { path = file(\"src/main/cpp/CMakeLists.txt\") } }"),
    NETWORK_KTOR("network_ktor", "Capa de Red Opcional (Retrofit2 / Ktor)", "implementation(libs.retrofit)"),
    CLOUD_SYNC("cloud_sync", "Persistencia Local / Sync Cloud Opcional", "implementation(libs.androidx.datastore.preferences)"),
    AST_REPAIR("ast_repair", "Núcleo Auto-Reparación y Linter AST", "// Studio AST Self-Healing Analyzer enabled"),
    CAMERAX_SENSORS("camerax_sensors", "CámaraX y Sensores Nativos Android", "implementation(libs.androidx.camera.camera2)")
}

enum class LogLevel(val label: String) {
    VERBOSE("Verbose"),
    DEBUG("Debug"),
    INFO("Info"),
    WARN("Warning"),
    ERROR("Error"),
    FATAL("Fatal"),
    NET("Red")
}

data class StudioLogEntry(
    val id: String,
    val timestamp: String,
    val level: LogLevel,
    val tag: String,
    val packageName: String = "com.example",
    val message: String,
    val affectedFileName: String? = null
)

data class AuditIssue(
    val id: String,
    val fileId: String,
    val fileName: String,
    val lineNumber: Int,
    val severity: String,
    val description: String,
    val originalSnippet: String,
    val patchedSnippet: String
)

enum class StageStatus {
    PENDING,
    RUNNING,
    PASSED,
    WARNING
}

data class BuildStageState(
    val index: Int,
    val title: String,
    val status: StageStatus = StageStatus.PENDING,
    val durationMs: Long = 0L,
    val detail: String = ""
)

data class PromptVaultItem(
    val id: String,
    val title: String,
    val category: String,
    val promptText: String,
    val schematicJson: String
)

data class MetallicThemePreset(
    val id: String,
    val title: String,
    val primaryHex: String,
    val secondaryHex: String,
    val accentHex: String,
    val backgroundHex: String,
    val surfaceHex: String,
    val cardHex: String,
    val borderHex: String,
    val textHex: String,
    val textSecondaryHex: String
)

data class InProcessSkill(
    val id: String,
    val name: String,
    val description: String,
    val schemaTag: String
)

data class McpToolDefinition(
    val id: String,
    val name: String,
    val description: String,
    val defaultParamHint: String
)

data class HardwareTelemetry(
    val totalRamMb: Long,
    val availRamMb: Long,
    val artHeapUsedMb: Long,
    val artHeapMaxMb: Long,
    val nativeHeapMb: Long,
    val internalCacheKb: Long,
    val codeCacheKb: Long,
    val externalCacheKb: Long,
    val l2DiskCacheKb: Long,
    val zramTotalMb: Long,
    val zramFreeMb: Long,
    val freeStorageMb: Long,
    val workspaceSizeKb: Long,
    val cpuCores: Int,
    val thermalCelsius: String,
    val activeModelName: String
)

data class InstalledAppEntry(
    val packageName: String,
    val appName: String,
    val isSystemApp: Boolean,
    val apkSizeMb: Float,
    val riskLabel: String
)

data class WorkspaceEntry(
    val name: String,
    val absolutePath: String,
    val isDirectory: Boolean,
    val sizeBytes: Long
)

object StudioCatalog {
    val metallicThemes = listOf(
        MetallicThemePreset(
            id = "ORO_METALICO",
            title = "Oro Metálico",
            primaryHex = "#FFD400",
            secondaryHex = "#C5CAD6",
            accentHex = "#22C55E",
            backgroundHex = "#0C0910",
            surfaceHex = "#15101D",
            cardHex = "#231B30",
            borderHex = "#2E2440",
            textHex = "#F5F2FA",
            textSecondaryHex = "#9F96B5"
        ),
        MetallicThemePreset(
            id = "PLATA_TITANIO",
            title = "Plata Titanio",
            primaryHex = "#D8DFE9",
            secondaryHex = "#E5B800",
            accentHex = "#38BDF8",
            backgroundHex = "#12141A",
            surfaceHex = "#1B1F29",
            cardHex = "#252B38",
            borderHex = "#3F485E",
            textHex = "#F8FAFC",
            textSecondaryHex = "#AEB8CB"
        ),
        MetallicThemePreset(
            id = "CIAN_NEON",
            title = "Cian Neón",
            primaryHex = "#00F0B5",
            secondaryHex = "#FFD400",
            accentHex = "#38BDF8",
            backgroundHex = "#070B14",
            surfaceHex = "#0F1726",
            cardHex = "#152238",
            borderHex = "#1E3A5F",
            textHex = "#E6F4FF",
            textSecondaryHex = "#8CA8C8"
        ),
        MetallicThemePreset(
            id = "OBSIDIANA_OSCURA",
            title = "Obsidiana Oscura",
            primaryHex = "#E5B800",
            secondaryHex = "#A78BFA",
            accentHex = "#34D399",
            backgroundHex = "#050507",
            surfaceHex = "#0D0D12",
            cardHex = "#16161F",
            borderHex = "#272736",
            textHex = "#FAFAFA",
            textSecondaryHex = "#A1A1AA"
        ),
        MetallicThemePreset(
            id = "BLANCO_TECNICO",
            title = "Blanco Técnico",
            primaryHex = "#9A6B00",
            secondaryHex = "#475569",
            accentHex = "#0F766E",
            backgroundHex = "#F3F4F6",
            surfaceHex = "#FFFFFF",
            cardHex = "#E5E7EB",
            borderHex = "#CBD5E1",
            textHex = "#0F172A",
            textSecondaryHex = "#475569"
        ),
        MetallicThemePreset(
            id = "ALTO_CONTRASTE",
            title = "Alto Contraste",
            primaryHex = "#FFEE00",
            secondaryHex = "#00FFFF",
            accentHex = "#00FF66",
            backgroundHex = "#000000",
            surfaceHex = "#0B0B0B",
            cardHex = "#141414",
            borderHex = "#FFFFFF",
            textHex = "#FFFFFF",
            textSecondaryHex = "#E5E7EB"
        ),
        MetallicThemePreset(
            id = "ESMERALDA_MATRIX",
            title = "Esmeralda Matrix",
            primaryHex = "#10B981",
            secondaryHex = "#A7F3D0",
            accentHex = "#34D399",
            backgroundHex = "#040F0A",
            surfaceHex = "#091B13",
            cardHex = "#11291D",
            borderHex = "#1E4B35",
            textHex = "#ECFDF5",
            textSecondaryHex = "#86EFAC"
        ),
        MetallicThemePreset(
            id = "RUBI_IMPERIAL",
            title = "Rubí Imperial",
            primaryHex = "#F43F5E",
            secondaryHex = "#E2E8F0",
            accentHex = "#FB7185",
            backgroundHex = "#12060B",
            surfaceHex = "#1E0B13",
            cardHex = "#2D121E",
            borderHex = "#4C1D32",
            textHex = "#FFF1F2",
            textSecondaryHex = "#FDA4AF"
        ),
        MetallicThemePreset(
            id = "AMBAR_SOLAR",
            title = "Ámbar Solar",
            primaryHex = "#F59E0B",
            secondaryHex = "#FDE68A",
            accentHex = "#38BDF8",
            backgroundHex = "#110B04",
            surfaceHex = "#1C1308",
            cardHex = "#2A1E0E",
            borderHex = "#4A3418",
            textHex = "#FFFBEB",
            textSecondaryHex = "#FCD34D"
        ),
        MetallicThemePreset(
            id = "COBALTO_PROFUNDO",
            title = "Cobalto Profundo",
            primaryHex = "#60A5FA",
            secondaryHex = "#CBD5E1",
            accentHex = "#2DD4BF",
            backgroundHex = "#060B18",
            surfaceHex = "#0C152B",
            cardHex = "#142242",
            borderHex = "#23396B",
            textHex = "#EFF6FF",
            textSecondaryHex = "#93C5FD"
        )
    )

    val promptVault = listOf(
        PromptVaultItem(
            id = "chat_inference",
            title = "Conversación e Inferencia + Historial",
            category = "IA Local",
            promptText = "Genera pantallas de conversación IA en proceso con streaming Flow e historial en Room.",
            schematicJson = """{"screens":["InferenceChatScreen","SessionHistoryScreen","ModelConfigScreen"],"entities":["ChatSession","ChatMessage"],"permissions":["RECORD_AUDIO"]}"""
        ),
        PromptVaultItem(
            id = "hw_telemetry",
            title = "Panel Telemetría Hardware & Sensores",
            category = "Hardware",
            promptText = "Genera tablero de telemetría en tiempo real con RAM, CPU térmica y sensores Android.",
            schematicJson = """{"screens":["TelemetryDashboard","ThermalGraphScreen","RamShieldScreen"],"entities":["MetricSnapshot"],"permissions":[]}"""
        ),
        PromptVaultItem(
            id = "service_boot",
            title = "Servicio Persistente & BootReceiver",
            category = "Segundo Plano",
            promptText = "Genera arquitectura con Foreground Service, WorkManager y receptor de arranque BootReceiver.",
            schematicJson = """{"screens":["ServiceWatchdogScreen","ScheduledAuditScreen"],"entities":["WorkerTaskLog"],"permissions":["FOREGROUND_SERVICE","RECEIVE_BOOT_COMPLETED"]}"""
        ),
        PromptVaultItem(
            id = "files_xml_usb",
            title = "Gestor Local + Parser XML/JSON + USB OTG",
            category = "Utilidades",
            promptText = "Genera gestor de archivos en filesDir, parser XML/JSON nativo y detector USB OTG.",
            schematicJson = """{"screens":["LocalFilesScreen","XmlJsonParserScreen","UsbOtgInspectorScreen"],"entities":["ParsedDocument"],"permissions":[]}"""
        )
    )

    val inProcessSkills = listOf(
        InProcessSkill("skill_kotlin_ast", "Kotlin AST & Refactor", "Detección de NPE, fugas de Context, hilos bloqueantes y parches", "AST/Linter"),
        InProcessSkill("skill_compose_ui", "Jetpack Compose M3", "Síntesis de pantallas adaptativas, insets y temas metálicos", "UI/Compose"),
        InProcessSkill("skill_room_sql", "Room & DataStore Local", "Inspección de tablas SQLite, migraciones y respaldos JSON", "Persistencia"),
        InProcessSkill("skill_aapt_dex", "Empaquetado APK/AAB", "Generación de recursos R, DEX y firma SHA-256 sin PC", "Build Engine"),
        InProcessSkill("skill_sec_audit", "Auditoría Cero-Puertos", "Verificación estricta sin sockets, HTTP ni permisos invasivos", "Seguridad")
    )

    val mcpTools = listOf(
        McpToolDefinition("mcp_list_tree", "project.tree", "Lista el árbol completo de archivos del proyecto activo en filesDir y Room", "Filtro opcional (ej: .kt)"),
        McpToolDefinition("mcp_grep_project", "project.search", "Busca un símbolo o texto exacto en todos los archivos del proyecto", "Texto a buscar (ej: ViewModel)"),
        McpToolDefinition("mcp_ast_lint", "analyzer.ast_lint", "Ejecuta el analizador AST sobre sintaxis, permisos, fugas y UI Thread", "Sin parámetro"),
        McpToolDefinition("mcp_room_schema", "database.inspect_room", "Inspecciona conteo y esquema actual de tablas Room SQLite", "Sin parámetro"),
        McpToolDefinition("mcp_diag_ram", "system.diagnostics", "Consulta RAM libre, ART Heap, ZRAM y almacenamiento interno", "Sin parámetro")
    )

    val sensitiveAppOps = listOf(
        "Cámara",
        "Ubicación",
        "Micrófono",
        "Almacenamiento",
        "Sensores corporales",
        "Portapapeles",
        "Inicio automático",
        "Wake Locks",
        "Superposición"
    )

    val designerModuleFunctions = listOf(
        "Base de datos Room / SQLite",
        "Red / API REST (Ktor/Retrofit)",
        "Autenticación y Biometría",
        "USB OTG / Hardware",
        "Cámara y Multimedia",
        "Notificaciones y WorkManager",
        "Terminal / Motor Scripts",
        "Exportación ZIP / JSON / PDF"
    )

    val designerTechTools = listOf(
        DesignerTechOption("android_studio", "Android Studio", DesignerTechCategory.PLATFORM_IDE),
        DesignerTechOption("android_sdk", "Android SDK (API 24-36)", DesignerTechCategory.PLATFORM_IDE),
        DesignerTechOption("android_cli", "Android CLI", DesignerTechCategory.PLATFORM_IDE),
        DesignerTechOption("ia_studio_tools", "Herramientas de IA Studio", DesignerTechCategory.PLATFORM_IDE),
        DesignerTechOption("kotlin", "Kotlin", DesignerTechCategory.LANGUAGES),
        DesignerTechOption("swift", "Swift", DesignerTechCategory.LANGUAGES),
        DesignerTechOption("dart", "Dart", DesignerTechCategory.LANGUAGES),
        DesignerTechOption("typescript", "TypeScript", DesignerTechCategory.LANGUAGES),
        DesignerTechOption("python", "Python", DesignerTechCategory.LANGUAGES),
        DesignerTechOption("cpp_ndk", "C / C++ (NDK)", DesignerTechCategory.LANGUAGES),
        DesignerTechOption("compose_m3", "Jetpack Compose M3", DesignerTechCategory.FRAMEWORKS),
        DesignerTechOption("swiftui", "SwiftUI", DesignerTechCategory.FRAMEWORKS),
        DesignerTechOption("flutter", "Flutter", DesignerTechCategory.FRAMEWORKS),
        DesignerTechOption("kmp", "Kotlin Multiplatform (KMP)", DesignerTechCategory.FRAMEWORKS),
        DesignerTechOption("react_next", "React / Web Components", DesignerTechCategory.FRAMEWORKS),
        DesignerTechOption("room_coroutines", "Room + Coroutines + Flow", DesignerTechCategory.FRAMEWORKS),
        DesignerTechOption("gradle_kts", "Gradle Kotlin DSL", DesignerTechCategory.BUILD_TOOLS),
        DesignerTechOption("agp", "Android Gradle Plugin", DesignerTechCategory.BUILD_TOOLS),
        DesignerTechOption("xcode_spm", "Xcode / SwiftPM", DesignerTechCategory.BUILD_TOOLS),
        DesignerTechOption("cmake_ninja", "CMake / Ninja", DesignerTechCategory.BUILD_TOOLS),
        DesignerTechOption("vite_bundler", "Vite / Bundler Web", DesignerTechCategory.BUILD_TOOLS)
    )
}

enum class DesignerAppType(val label: String, val summary: String) {
    UTILITY_TECH("Herramienta Técnica", "Diagnóstico, automatización y control"),
    PRODUCTIVITY("Productividad / Notas", "Flujos, tareas y documentos locales"),
    ECOMMERCE_POS("E-Commerce / POS", "Catálogo, carrito, pagos y recibos"),
    MEDIA_STREAM("Multimedia / Audio-Video", "Reproductor, listas y transmisión"),
    SECURITY_AUDIT("Seguridad y Auditoría", "Escudos, red, firewall y registros"),
    IOT_HARDWARE("IoT / Hardware OTG", "Sensores, USB OTG, BLE y telemetría"),
    SOCIAL_CHAT("Social / Mensajería", "Canales, perfiles y chat en vivo")
}

enum class DesignerAppStructure(val label: String, val description: String) {
    MODULAR("Aplicación con módulos", "Arquitectura dividida por módulos funcionales reutilizables"),
    MULTI_INTERFACE("Aplicación con varias interfaces", "Navegación multipantalla conectada con flujo unificado"),
    SINGLE_INTERFACE("Aplicación de una sola interfaz", "Experiencia directa enfocada en una única pantalla principal"),
    MODULAR_INDEPENDENT("Aplicación con módulos e interfaces independientes", "Cada módulo e interfaz opera desacoplado con su propio estado")
}

enum class DesignerTargetPlatform(val label: String, val fileExtensionHint: String) {
    ANDROID_NATIVE("Android nativo", "kt"),
    IOS_IPHONE("iPhone (iOS)", "swift"),
    SMART_TV("Smart TV", "kt"),
    SMART_WATCH("Smart Watch", "kt"),
    MULTIPLATFORM("Multiplataforma", "kt"),
    WEB_APP("Aplicaciones web", "tsx")
}

enum class DesignerTechCategory(val title: String) {
    PLATFORM_IDE("Entornos, SDK, CLI e IA Studio"),
    LANGUAGES("Lenguajes de programación"),
    FRAMEWORKS("Frameworks y bibliotecas"),
    BUILD_TOOLS("Compilación y desarrollo")
}

data class DesignerTechOption(
    val id: String,
    val label: String,
    val category: DesignerTechCategory
)

data class DesignerModuleConfig(
    val id: String,
    val name: String,
    val description: String,
    val selectedFunctions: List<String>
)

data class DesignerPageConfig(
    val id: String,
    val title: String,
    val route: String,
    val moduleId: String,
    val layoutStyle: String,
    val showTopBar: Boolean = true,
    val showFab: Boolean = false
)

data class StudioAppDesignerSpec(
    val appName: String = "Infinity Nova App",
    val packageId: String = "com.infinity.novaapp",
    val iconUri: String = "",
    val iconMotif: String = "∞ Oro Metálico",
    val appType: DesignerAppType = DesignerAppType.UTILITY_TECH,
    val structure: DesignerAppStructure = DesignerAppStructure.MODULAR_INDEPENDENT,
    val targetPlatform: DesignerTargetPlatform = DesignerTargetPlatform.ANDROID_NATIVE,
    val modules: List<DesignerModuleConfig> = listOf(
        DesignerModuleConfig(
            id = "mod_core",
            name = "Núcleo Principal",
            description = "Estado central, navegación y persistencia",
            selectedFunctions = listOf("Base de datos Room / SQLite", "Exportación ZIP / JSON / PDF")
        ),
        DesignerModuleConfig(
            id = "mod_net",
            name = "Conectividad & Servicios",
            description = "Sincronización controlada y notificaciones",
            selectedFunctions = listOf("Red / API REST (Ktor/Retrofit)", "Notificaciones y WorkManager")
        )
    ),
    val pages: List<DesignerPageConfig> = listOf(
        DesignerPageConfig("pg_home", "Inicio / Panel", "home", "mod_core", "Dashboard Tarjetas", showTopBar = true, showFab = true),
        DesignerPageConfig("pg_detail", "Detalle & Control", "detail", "mod_net", "Lista + Detalle", showTopBar = true, showFab = false)
    ),
    val selectedTechIds: Set<String> = setOf(
        "android_studio", "android_sdk", "android_cli", "ia_studio_tools",
        "kotlin", "compose_m3", "room_coroutines", "gradle_kts", "agp"
    ),
    val aiPromptInstruction: String = "Genera código limpio, modular y listo para compilar con validaciones reales."
)

