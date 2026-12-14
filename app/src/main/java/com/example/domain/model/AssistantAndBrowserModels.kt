package com.example.domain.model

enum class AssistantSpecialtyProfile(
    val id: String,
    val label: String,
    val systemPrompt: String
) {
    GENERAL(
        id = "general",
        label = "General",
        systemPrompt = "Eres Infinity, asistente técnico y cotidiano rápido, claro y verificable en proceso."
    ),
    ARCHITECT_KOTLIN(
        id = "architect_kotlin",
        label = "Arquitecto Kotlin / Studio",
        systemPrompt = "Prioriza arquitectura MVVM limpia, Jetpack Compose Material 3, Room, Coroutines y depuración AST sin WebViews innecesarios ni servidores HTTP."
    ),
    WORKSHOP_TOOLS(
        id = "workshop_tools",
        label = "Técnico Taller / Tools",
        systemPrompt = "Especialista en diagnóstico hardware/USB, particiones, protocolos EDL/BROM/Fastboot, NAND/RF y mantenimiento seguro."
    ),
    SECURITY_AUDITOR(
        id = "security_auditor",
        label = "Auditor Seguridad / Red",
        systemPrompt = "Prioriza hardening, revisión de permisos Android, DNS DoT/DoH, VPN, prevención de fugas y comandos reversibles con confirmación."
    )
}

enum class ContextInjectionSource(val tag: String, val label: String) {
    ARCHIVO("@Archivo", "Archivo"),
    SISTEMA("@Sistema", "Sistema"),
    TOOLS("@Tools", "Tools"),
    STUDIO("@Studio", "Studio"),
    SEGURIDAD("@Seguridad", "Seguridad"),
    NAVEGADOR("@Navegador", "Navegador")
}

enum class OnDeviceModelFormat(val ext: String, val runtimeLabel: String) {
    GGUF("gguf", "llama.cpp JNI"),
    TASK("task", "MediaPipe LLM"),
    TFLITE("tflite", "LiteRT / TFLite"),
    LITERTLM("litertlm", "LiteRT-LM"),
    BIN("bin", "Binario cuantizado")
}

data class OnDeviceModelEntry(
    val fileName: String,
    val absolutePath: String,
    val format: OnDeviceModelFormat,
    val sizeBytes: Long,
    val sha256: String,
    val estimatedRamMb: Int,
    val estimatedTokPerSec: Float,
    val isLoadedInRam: Boolean,
    val runtimeReadyNote: String
)

data class PendingAssistantAction(
    val id: String,
    val title: String,
    val commandOrPayload: String,
    val targetModule: String,
    val riskReason: String
)

enum class BrowserAdBlockLevel(val label: String) {
    OFF("Desactivado"),
    STANDARD("Estándar"),
    STRICT("Estricto")
}

enum class BrowserSearchEngine(val label: String, val searchUrlTemplate: String) {
    DUCKDUCKGO("DuckDuckGo", "https://duckduckgo.com/?q=%s"),
    BRAVE("Brave Search", "https://search.brave.com/search?q=%s"),
    STARTPAGE("Startpage", "https://www.startpage.com/do/search?q=%s"),
    QWANT("Qwant", "https://www.qwant.com/?q=%s"),
    GOOGLE("Google", "https://www.google.com/search?q=%s"),
    BING("Bing", "https://www.bing.com/search?q=%s"),
    CUSTOM("Personalizado", "https://duckduckgo.com/?q=%s")
}

enum class BrowserUserAgentPreset(val label: String, val uaString: String) {
    ANDROID_MOBILE("Android Móvil", "Mozilla/5.0 (Linux; Android 15; Pixel 9 Pro) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"),
    DESKTOP_LINUX("Escritorio Linux", "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"),
    DESKTOP_WINDOWS("Escritorio Windows", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"),
    IPHONE_SAFARI("iPhone / Safari", "Mozilla/5.0 (iPhone; CPU iPhone OS 18_0 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.0 Mobile/15E148 Safari/604.1"),
    GOOGLEBOT("Googlebot", "Mozilla/5.0 (compatible; Googlebot/2.1; +http://www.google.com/bot.html)")
}

data class BrowserTabState(
    val id: String,
    val title: String = "Nueva pestaña",
    val url: String = "about:blank",
    val isIncognito: Boolean = false,
    val isPinned: Boolean = false,
    val groupName: String = "General",
    val groupColorHex: String = "#FFD400",
    val containerProfile: String = "Personal",
    val isLoading: Boolean = false,
    val progress: Int = 0,
    val isHttps: Boolean = false,
    val sslSummary: String = "Página local / vacía",
    val readerModeEnabled: Boolean = false,
    val darkReaderEnabled: Boolean = false,
    val blockedAdsCount: Int = 0,
    val blockedTrackersCount: Int = 0,
    val pageTextPreview: String = "",
    val domHtmlSource: String = ""
)

data class BrowserNetworkLogEntry(
    val id: String,
    val method: String,
    val url: String,
    val resourceType: String,
    val statusNote: String,
    val blocked: Boolean,
    val timestampMs: Long
)

data class BrowserConsoleLogEntry(
    val id: String,
    val level: String,
    val message: String,
    val source: String,
    val timestampMs: Long
)

data class BrowserStorageEntry(
    val storeType: String,
    val key: String,
    val value: String
)
