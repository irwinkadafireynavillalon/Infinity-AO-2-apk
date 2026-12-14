package com.example.data.local

import android.content.Context
import android.net.Uri
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.OrchestratorMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONObject

private val Context.infinityDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "infinity_preferences"
)

data class InfinitySettings(
    val isOfflineMode: Boolean = false,
    val activeMode: OrchestratorMode = OrchestratorMode.CONSTRUCTOR,
    val activeLocalModel: String = "gemma-3-270m-it-Q4_K_M.gguf",
    val temperature: Float = 0.7f,
    val maxTokens: Int = 2048,
    val foregroundNotificationsEnabled: Boolean = false,
    val backgroundNotificationsEnabled: Boolean = true,
    val bootAutoStartEnabled: Boolean = false,
    val floatingBubbleEnabled: Boolean = true,
    val moduleStudioOnline: Boolean = true,
    val moduleToolsOnline: Boolean = true,
    val moduleSystemOnline: Boolean = true,
    val moduleFilesOnline: Boolean = true,
    val moduleBrowserOnline: Boolean = true,
    val moduleTerminalOnline: Boolean = true,
    val moduleMcpSkillsOnline: Boolean = true,
    val moduleSecurityOnline: Boolean = true,
    val moduleMediaOnline: Boolean = true,
    val modulePortalOnline: Boolean = true,
    val moduleAutomationOnline: Boolean = true,
    // Master v10: Onboarding, Routing, RAG, Updater & Respaldo Cifrado
    val onboardingPermissionsCompleted: Boolean = false,
    val aiRoutingMode: String = "AUTO",
    val ragOfflinePackReady: Boolean = true,
    val lastUpdaterStagingVersion: String = "",
    val lastUpdaterStatus: String = "Íntegro",
    val lastCloudBackupAt: Long = 0L,
    val lastCloudBackupBytes: Long = 0L,
    // Assistant Infinity settings
    val assistantProfileId: String = "general",
    val assistantHandsFree: Boolean = false,
    val assistantBubbleOpacity: Float = 0.94f,
    val assistantBubbleMagneticSnap: Boolean = true,
    // Browser (Navegador Portal Web) settings
    val browserSearchEngine: String = "DUCKDUCKGO",
    val browserCustomSearchUrl: String = "https://duckduckgo.com/?q=%s",
    val browserHomeMode: String = "MARCADORES",
    val browserCustomHomeUrl: String = "https://duckduckgo.com",
    val browserAddressBarBottom: Boolean = false,
    val browserAdBlockLevel: String = "STANDARD",
    val browserCustomFilterRules: String = "",
    val browserWhitelistDomains: String = "",
    val browserHttpsOnly: Boolean = true,
    val browserDarkReader: Boolean = false,
    val browserAntiFingerprint: Boolean = true,
    val browserTextZoomPct: Int = 100,
    val browserForceZoom: Boolean = true,
    val browserMaxThreads: Int = 8,
    val browserWifiOnlyDownloads: Boolean = false,
    val browserAutoVerifySha256: Boolean = true,
    val browserClearOnExit: Boolean = false,
    val browserBiometricIncognito: Boolean = false,
    val browserUserAgentPreset: String = "ANDROID_MOBILE",
    val browserCustomUserAgent: String = "",
    val browserDohProvider: String = "Sincronizado con Seguridad",
    val browserDataSaver: Boolean = false,
    val browserDiskCacheMb: Int = 128,
    // Studio Kernel & Privacy
    val studioPrivacyAccepted: Boolean = false,
    val studioPrivacyTimestamp: Long = 0L,
    val activeStudioProjectId: String = "motor_central_core",
    // Local AI Engine & Autonomous Pillars
    val contextSize: Int = 4096,
    val cpuThreads: Int = 4,
    val topK: Int = 40,
    val topP: Float = 0.92f,
    val repeatPenalty: Float = 1.12f,
    val hardwareDelegate: String = "CPU + GPU",
    val baseSystemPrompt: String = "Eres Infinity Studio, arquitecto Kotlin/Compose en proceso sin puertos.",
    val autonomousCycleHours: Int = 6,
    val parallelDexEnabled: Boolean = true,
    val zramManagerEnabled: Boolean = true,
    val wakelockShieldEnabled: Boolean = true,
    val telemetryFilterEnabled: Boolean = true,
    val enabledSkillsCsv: String = "skill_kotlin_ast,skill_compose_ui,skill_room_sql",
    // Hardware, RAM & Rendering
    val largeHeapMode: Boolean = true,
    val l1RamCacheEnabled: Boolean = true,
    val oomShieldEnabled: Boolean = true,
    val zramQuotaMb: Int = 512,
    val studioCacheQuotaMb: Int = 256,
    val iconCacheQuotaMb: Int = 128,
    val gpuBackend: String = "Vulkan",
    val npuDelegateEnabled: Boolean = true,
    val adaptiveQualityScale: Float = 1.0f,
    val sharpnessScale: Float = 1.0f,
    val contrastBoostEdges: Boolean = false,
    val textureCompaction: Boolean = true,
    val cpuProfile: String = "Balanceado",
    val miniHudEnabled: Boolean = false,
    val processWhitelistCsv: String = "com.example,com.android.systemui",
    // Developer Account & Metallic Theme Engine
    val devAccountEmail: String = "superluxmax@gmail.com",
    val devAlias: String = "KDF LuX",
    val devRank: String = "Arquitecto Orquestador",
    val devFolio: String = "INF-AOS-2026-01",
    val cloudSyncAuthorized: Boolean = false,
    val themePreset: String = "ORO_METALICO",
    val primaryHex: String = "#FFD400",
    val secondaryHex: String = "#C5CAD6",
    val accentHex: String = "#22C55E",
    val backgroundHex: String = "#0C0910",
    val surfaceHex: String = "#15101D",
    val cardHex: String = "#231B30",
    val borderHex: String = "#2E2440",
    val textHex: String = "#F5F2FA",
    val textSecondaryHex: String = "#9F96B5",
    val glassAlpha: Float = 0.94f,
    val fontScale: Float = 1.0f,
    val cornerRadiusDp: Float = 16.0f,
    val borderThicknessDp: Float = 1.0f,
    val uiFontFamily: String = "Grotesk",
    val backgroundMode: String = "Degradado Metálico",
    val appEmblemStyle: String = "Oro Imperial",
    val wallpaperUri: String = "",
    val wallpaperDimAlpha: Float = 0.72f,
    val highContrastBoost: Boolean = false,
    val uiLanguage: String = "ES-MX",
    val ttsVolume: Float = 1.0f,
    val ttsPitch: Float = 1.0f,
    val ttsRate: Float = 1.0f,
    val ttsLocaleTag: String = "es-MX",
    // Controlled Online Network & Interface Shields
    val apnProfile: String = "Estándar IPv4/IPv6",
    val vpnProtocol: String = "WireGuard",
    val privateDnsMode: String = "DoT (dns.google)",
    val shieldBleAntiTrack: Boolean = true,
    val shieldNfcAntiSkim: Boolean = true,
    val shieldQuickShare: Boolean = false,
    val shieldWifiArp: Boolean = true,
    val shieldBaseband: Boolean = true,
    val shieldAdbGuard: Boolean = true,
    val shieldAntiBadUsb: Boolean = true,
    val shieldWebRtcLeak: Boolean = true,
    // USB TTech, Media Player, Expanded Security & Individual Module Settings
    val usbTtechAutoWatch: Boolean = false,
    val usbTtechPersistAcrossReboot: Boolean = true,
    val mediaVolumeSkipEnabled: Boolean = false,
    val mediaShowCoverNotification: Boolean = true,
    val securityWebStrictMode: Boolean = true,
    val securityBlockMixedContent: Boolean = true,
    val securityTrafficShield: Boolean = true,
    val securityScanDetectionEnabled: Boolean = true,
    val moduleSettingsJson: String = "{}"
)

class PreferencesRepository(private val context: Context) {
    private object Keys {
        val OFFLINE_MODE = booleanPreferencesKey("offline_mode")
        val ACTIVE_MODE = stringPreferencesKey("active_mode")
        val ACTIVE_LOCAL_MODEL = stringPreferencesKey("active_local_model")
        val TEMPERATURE = floatPreferencesKey("temperature")
        val MAX_TOKENS = intPreferencesKey("max_tokens")
        val FG_NOTIFS = booleanPreferencesKey("fg_notifs")
        val BG_NOTIFS = booleanPreferencesKey("bg_notifs")
        val BOOT_AUTO_START = booleanPreferencesKey("boot_auto_start")
        val FLOATING_BUBBLE = booleanPreferencesKey("floating_bubble")
        val MOD_STUDIO = booleanPreferencesKey("mod_studio")
        val MOD_TOOLS = booleanPreferencesKey("mod_tools")
        val MOD_SYSTEM = booleanPreferencesKey("mod_system")
        val MOD_FILES = booleanPreferencesKey("mod_files")
        val MOD_BROWSER = booleanPreferencesKey("mod_browser")
        val MOD_TERMINAL = booleanPreferencesKey("mod_terminal")
        val MOD_SERVER = booleanPreferencesKey("mod_server")
        val MOD_SECURITY = booleanPreferencesKey("mod_security")
        val MOD_MEDIA = booleanPreferencesKey("mod_media")
        val MOD_PORTAL = booleanPreferencesKey("mod_portal")
        val MOD_AUTOMATION = booleanPreferencesKey("mod_automation")
        val ONBOARDING_PERMS_DONE = booleanPreferencesKey("onboarding_perms_done")
        val AI_ROUTING_MODE = stringPreferencesKey("ai_routing_mode")
        val RAG_OFFLINE_PACK_READY = booleanPreferencesKey("rag_offline_pack_ready")
        val UPDATER_STAGING_VER = stringPreferencesKey("updater_staging_ver")
        val UPDATER_STATUS = stringPreferencesKey("updater_status")
        val LAST_BACKUP_AT = longPreferencesKey("last_backup_at")
        val LAST_BACKUP_BYTES = longPreferencesKey("last_backup_bytes")

        val ASST_PROFILE = stringPreferencesKey("asst_profile")
        val ASST_HANDS_FREE = booleanPreferencesKey("asst_hands_free")
        val ASST_BUBBLE_ALPHA = floatPreferencesKey("asst_bubble_alpha")
        val ASST_BUBBLE_SNAP = booleanPreferencesKey("asst_bubble_snap")

        val BR_SEARCH = stringPreferencesKey("br_search")
        val BR_CUSTOM_SEARCH = stringPreferencesKey("br_custom_search")
        val BR_HOME_MODE = stringPreferencesKey("br_home_mode")
        val BR_CUSTOM_HOME = stringPreferencesKey("br_custom_home")
        val BR_BAR_BOTTOM = booleanPreferencesKey("br_bar_bottom")
        val BR_ADBLOCK = stringPreferencesKey("br_adblock")
        val BR_CUSTOM_RULES = stringPreferencesKey("br_custom_rules")
        val BR_WHITELIST = stringPreferencesKey("br_whitelist")
        val BR_HTTPS_ONLY = booleanPreferencesKey("br_https_only")
        val BR_DARK_READER = booleanPreferencesKey("br_dark_reader")
        val BR_ANTI_FP = booleanPreferencesKey("br_anti_fp")
        val BR_TEXT_ZOOM = intPreferencesKey("br_text_zoom")
        val BR_FORCE_ZOOM = booleanPreferencesKey("br_force_zoom")
        val BR_THREADS = intPreferencesKey("br_threads")
        val BR_WIFI_DL = booleanPreferencesKey("br_wifi_dl")
        val BR_AUTO_SHA = booleanPreferencesKey("br_auto_sha")
        val BR_CLEAR_EXIT = booleanPreferencesKey("br_clear_exit")
        val BR_BIO_INC = booleanPreferencesKey("br_bio_inc")
        val BR_UA_PRESET = stringPreferencesKey("br_ua_preset")
        val BR_CUSTOM_UA = stringPreferencesKey("br_custom_ua")
        val BR_DOH = stringPreferencesKey("br_doh")
        val BR_DATA_SAVER = booleanPreferencesKey("br_data_saver")
        val BR_CACHE_MB = intPreferencesKey("br_cache_mb")

        val STUDIO_PRIVACY = booleanPreferencesKey("studio_privacy")
        val STUDIO_PRIVACY_TS = stringPreferencesKey("studio_privacy_ts")
        val ACTIVE_PROJECT_ID = stringPreferencesKey("active_project_id")
        val CONTEXT_SIZE = intPreferencesKey("context_size")
        val CPU_THREADS = intPreferencesKey("cpu_threads")
        val TOP_K = intPreferencesKey("top_k")
        val TOP_P = floatPreferencesKey("top_p")
        val REPEAT_PENALTY = floatPreferencesKey("repeat_penalty")
        val HW_DELEGATE = stringPreferencesKey("hw_delegate")
        val BASE_PROMPT = stringPreferencesKey("base_prompt")
        val AUTO_CYCLE_HOURS = intPreferencesKey("auto_cycle_hours")
        val PARALLEL_DEX = booleanPreferencesKey("parallel_dex")
        val ZRAM_MANAGER = booleanPreferencesKey("zram_manager")
        val WAKELOCK_SHIELD = booleanPreferencesKey("wakelock_shield")
        val TELEMETRY_FILTER = booleanPreferencesKey("telemetry_filter")
        val ENABLED_SKILLS = stringPreferencesKey("enabled_skills")

        val LARGE_HEAP = booleanPreferencesKey("large_heap")
        val L1_CACHE = booleanPreferencesKey("l1_cache")
        val OOM_SHIELD = booleanPreferencesKey("oom_shield")
        val ZRAM_QUOTA = intPreferencesKey("zram_quota")
        val STUDIO_QUOTA = intPreferencesKey("studio_quota")
        val ICON_QUOTA = intPreferencesKey("icon_quota")
        val GPU_BACKEND = stringPreferencesKey("gpu_backend")
        val NPU_DELEGATE = booleanPreferencesKey("npu_delegate")
        val QUALITY_SCALE = floatPreferencesKey("quality_scale")
        val SHARPNESS_SCALE = floatPreferencesKey("sharpness_scale")
        val CONTRAST_EDGES = booleanPreferencesKey("contrast_edges")
        val TEXTURE_COMPACT = booleanPreferencesKey("texture_compact")
        val CPU_PROFILE = stringPreferencesKey("cpu_profile")
        val MINI_HUD = booleanPreferencesKey("mini_hud")
        val WHITELIST = stringPreferencesKey("process_whitelist")

        val DEV_EMAIL = stringPreferencesKey("dev_email")
        val DEV_ALIAS = stringPreferencesKey("dev_alias")
        val DEV_RANK = stringPreferencesKey("dev_rank")
        val DEV_FOLIO = stringPreferencesKey("dev_folio")
        val CLOUD_SYNC = booleanPreferencesKey("cloud_sync")
        val THEME_PRESET = stringPreferencesKey("theme_preset")
        val PRIMARY_HEX = stringPreferencesKey("primary_hex")
        val SECONDARY_HEX = stringPreferencesKey("secondary_hex")
        val ACCENT_HEX = stringPreferencesKey("accent_hex")
        val BG_HEX = stringPreferencesKey("bg_hex")
        val SURFACE_HEX = stringPreferencesKey("surface_hex")
        val CARD_HEX = stringPreferencesKey("card_hex")
        val BORDER_HEX = stringPreferencesKey("border_hex")
        val TEXT_HEX = stringPreferencesKey("text_hex")
        val TEXT_SEC_HEX = stringPreferencesKey("text_sec_hex")
        val GLASS_ALPHA = floatPreferencesKey("glass_alpha")
        val FONT_SCALE = floatPreferencesKey("font_scale")
        val CORNER_RADIUS = floatPreferencesKey("corner_radius")
        val BORDER_THICK = floatPreferencesKey("border_thick")
        val UI_FONT_FAMILY = stringPreferencesKey("ui_font_family")
        val BG_MODE = stringPreferencesKey("bg_mode")
        val EMBLEM_STYLE = stringPreferencesKey("emblem_style")
        val WALLPAPER_URI = stringPreferencesKey("wallpaper_uri")
        val WALLPAPER_DIM = floatPreferencesKey("wallpaper_dim")
        val HIGH_CONTRAST = booleanPreferencesKey("high_contrast")
        val UI_LANG = stringPreferencesKey("ui_lang")
        val TTS_VOL = floatPreferencesKey("tts_vol")
        val TTS_PITCH = floatPreferencesKey("tts_pitch")
        val TTS_RATE = floatPreferencesKey("tts_rate")
        val TTS_LOCALE = stringPreferencesKey("tts_locale")

        val APN_PROFILE = stringPreferencesKey("apn_profile")
        val VPN_PROTOCOL = stringPreferencesKey("vpn_protocol")
        val PRIVATE_DNS = stringPreferencesKey("private_dns")
        val SHIELD_BLE = booleanPreferencesKey("shield_ble")
        val SHIELD_NFC = booleanPreferencesKey("shield_nfc")
        val SHIELD_QUICKSHARE = booleanPreferencesKey("shield_quickshare")
        val SHIELD_WIFI = booleanPreferencesKey("shield_wifi")
        val SHIELD_BASEBAND = booleanPreferencesKey("shield_baseband")
        val SHIELD_ADB = booleanPreferencesKey("shield_adb")
        val SHIELD_BADUSB = booleanPreferencesKey("shield_badusb")
        val SHIELD_WEBRTC = booleanPreferencesKey("shield_webrtc")
        val USB_TTECH_AUTO_WATCH = booleanPreferencesKey("usb_ttech_auto_watch")
        val USB_TTECH_PERSIST_REBOOT = booleanPreferencesKey("usb_ttech_persist_reboot")
        val MEDIA_VOLUME_SKIP = booleanPreferencesKey("media_volume_skip")
        val MEDIA_COVER_NOTIF = booleanPreferencesKey("media_cover_notif")
        val SEC_WEB_STRICT = booleanPreferencesKey("sec_web_strict")
        val SEC_BLOCK_MIXED = booleanPreferencesKey("sec_block_mixed")
        val SEC_TRAFFIC_SHIELD = booleanPreferencesKey("sec_traffic_shield")
        val SEC_SCAN_DETECT = booleanPreferencesKey("sec_scan_detect")
        val MODULE_SETTINGS_JSON = stringPreferencesKey("module_settings_json")
    }

    val settingsFlow: Flow<InfinitySettings> = context.infinityDataStore.data.map { p ->
        val modeName = p[Keys.ACTIVE_MODE] ?: OrchestratorMode.CONSTRUCTOR.name
        val mode = OrchestratorMode.entries.firstOrNull { it.name == modeName }
            ?: OrchestratorMode.CONSTRUCTOR
        InfinitySettings(
            isOfflineMode = p[Keys.OFFLINE_MODE] ?: false,
            activeMode = mode,
            activeLocalModel = p[Keys.ACTIVE_LOCAL_MODEL] ?: "gemma-3-270m-it-Q4_K_M.gguf",
            temperature = p[Keys.TEMPERATURE] ?: 0.7f,
            maxTokens = p[Keys.MAX_TOKENS] ?: 2048,
            foregroundNotificationsEnabled = p[Keys.FG_NOTIFS] ?: false,
            backgroundNotificationsEnabled = p[Keys.BG_NOTIFS] ?: true,
            bootAutoStartEnabled = p[Keys.BOOT_AUTO_START] ?: false,
            floatingBubbleEnabled = p[Keys.FLOATING_BUBBLE] ?: true,
            moduleStudioOnline = p[Keys.MOD_STUDIO] ?: true,
            moduleToolsOnline = p[Keys.MOD_TOOLS] ?: true,
            moduleSystemOnline = p[Keys.MOD_SYSTEM] ?: true,
            moduleFilesOnline = p[Keys.MOD_FILES] ?: true,
            moduleBrowserOnline = p[Keys.MOD_BROWSER] ?: true,
            moduleTerminalOnline = p[Keys.MOD_TERMINAL] ?: true,
            moduleMcpSkillsOnline = p[Keys.MOD_SERVER] ?: true,
            moduleSecurityOnline = p[Keys.MOD_SECURITY] ?: true,
            moduleMediaOnline = p[Keys.MOD_MEDIA] ?: true,
            modulePortalOnline = p[Keys.MOD_PORTAL] ?: true,
            moduleAutomationOnline = p[Keys.MOD_AUTOMATION] ?: true,
            onboardingPermissionsCompleted = p[Keys.ONBOARDING_PERMS_DONE] ?: false,
            aiRoutingMode = p[Keys.AI_ROUTING_MODE] ?: "AUTO",
            ragOfflinePackReady = p[Keys.RAG_OFFLINE_PACK_READY] ?: true,
            lastUpdaterStagingVersion = p[Keys.UPDATER_STAGING_VER] ?: "",
            lastUpdaterStatus = p[Keys.UPDATER_STATUS] ?: "Íntegro",
            lastCloudBackupAt = p[Keys.LAST_BACKUP_AT] ?: 0L,
            lastCloudBackupBytes = p[Keys.LAST_BACKUP_BYTES] ?: 0L,
            assistantProfileId = p[Keys.ASST_PROFILE] ?: "general",
            assistantHandsFree = p[Keys.ASST_HANDS_FREE] ?: false,
            assistantBubbleOpacity = p[Keys.ASST_BUBBLE_ALPHA] ?: 0.94f,
            assistantBubbleMagneticSnap = p[Keys.ASST_BUBBLE_SNAP] ?: true,
            browserSearchEngine = p[Keys.BR_SEARCH] ?: "DUCKDUCKGO",
            browserCustomSearchUrl = p[Keys.BR_CUSTOM_SEARCH] ?: "https://duckduckgo.com/?q=%s",
            browserHomeMode = p[Keys.BR_HOME_MODE] ?: "MARCADORES",
            browserCustomHomeUrl = p[Keys.BR_CUSTOM_HOME] ?: "https://duckduckgo.com",
            browserAddressBarBottom = p[Keys.BR_BAR_BOTTOM] ?: false,
            browserAdBlockLevel = p[Keys.BR_ADBLOCK] ?: "STANDARD",
            browserCustomFilterRules = p[Keys.BR_CUSTOM_RULES] ?: "",
            browserWhitelistDomains = p[Keys.BR_WHITELIST] ?: "",
            browserHttpsOnly = p[Keys.BR_HTTPS_ONLY] ?: true,
            browserDarkReader = p[Keys.BR_DARK_READER] ?: false,
            browserAntiFingerprint = p[Keys.BR_ANTI_FP] ?: true,
            browserTextZoomPct = p[Keys.BR_TEXT_ZOOM] ?: 100,
            browserForceZoom = p[Keys.BR_FORCE_ZOOM] ?: true,
            browserMaxThreads = p[Keys.BR_THREADS] ?: 8,
            browserWifiOnlyDownloads = p[Keys.BR_WIFI_DL] ?: false,
            browserAutoVerifySha256 = p[Keys.BR_AUTO_SHA] ?: true,
            browserClearOnExit = p[Keys.BR_CLEAR_EXIT] ?: false,
            browserBiometricIncognito = p[Keys.BR_BIO_INC] ?: false,
            browserUserAgentPreset = p[Keys.BR_UA_PRESET] ?: "ANDROID_MOBILE",
            browserCustomUserAgent = p[Keys.BR_CUSTOM_UA] ?: "",
            browserDohProvider = p[Keys.BR_DOH] ?: "Sincronizado con Seguridad",
            browserDataSaver = p[Keys.BR_DATA_SAVER] ?: false,
            browserDiskCacheMb = p[Keys.BR_CACHE_MB] ?: 128,
            studioPrivacyAccepted = p[Keys.STUDIO_PRIVACY] ?: false,
            studioPrivacyTimestamp = p[Keys.STUDIO_PRIVACY_TS]?.toLongOrNull() ?: 0L,
            activeStudioProjectId = p[Keys.ACTIVE_PROJECT_ID] ?: "motor_central_core",
            contextSize = p[Keys.CONTEXT_SIZE] ?: 4096,
            cpuThreads = p[Keys.CPU_THREADS] ?: 4,
            topK = p[Keys.TOP_K] ?: 40,
            topP = p[Keys.TOP_P] ?: 0.92f,
            repeatPenalty = p[Keys.REPEAT_PENALTY] ?: 1.12f,
            hardwareDelegate = p[Keys.HW_DELEGATE] ?: "CPU + GPU",
            baseSystemPrompt = p[Keys.BASE_PROMPT] ?: "Eres Infinity Studio, arquitecto Kotlin/Compose en proceso sin puertos.",
            autonomousCycleHours = p[Keys.AUTO_CYCLE_HOURS] ?: 6,
            parallelDexEnabled = p[Keys.PARALLEL_DEX] ?: true,
            zramManagerEnabled = p[Keys.ZRAM_MANAGER] ?: true,
            wakelockShieldEnabled = p[Keys.WAKELOCK_SHIELD] ?: true,
            telemetryFilterEnabled = p[Keys.TELEMETRY_FILTER] ?: true,
            enabledSkillsCsv = p[Keys.ENABLED_SKILLS] ?: "skill_kotlin_ast,skill_compose_ui,skill_room_sql",
            largeHeapMode = p[Keys.LARGE_HEAP] ?: true,
            l1RamCacheEnabled = p[Keys.L1_CACHE] ?: true,
            oomShieldEnabled = p[Keys.OOM_SHIELD] ?: true,
            zramQuotaMb = p[Keys.ZRAM_QUOTA] ?: 512,
            studioCacheQuotaMb = p[Keys.STUDIO_QUOTA] ?: 256,
            iconCacheQuotaMb = p[Keys.ICON_QUOTA] ?: 128,
            gpuBackend = p[Keys.GPU_BACKEND] ?: "Vulkan",
            npuDelegateEnabled = p[Keys.NPU_DELEGATE] ?: true,
            adaptiveQualityScale = p[Keys.QUALITY_SCALE] ?: 1.0f,
            sharpnessScale = p[Keys.SHARPNESS_SCALE] ?: 1.0f,
            contrastBoostEdges = p[Keys.CONTRAST_EDGES] ?: false,
            textureCompaction = p[Keys.TEXTURE_COMPACT] ?: true,
            cpuProfile = p[Keys.CPU_PROFILE] ?: "Balanceado",
            miniHudEnabled = p[Keys.MINI_HUD] ?: false,
            processWhitelistCsv = p[Keys.WHITELIST] ?: "com.example,com.android.systemui",
            devAccountEmail = p[Keys.DEV_EMAIL] ?: "superluxmax@gmail.com",
            devAlias = p[Keys.DEV_ALIAS] ?: "KDF LuX",
            devRank = p[Keys.DEV_RANK] ?: "Arquitecto Orquestador",
            devFolio = p[Keys.DEV_FOLIO] ?: "INF-AOS-2026-01",
            cloudSyncAuthorized = p[Keys.CLOUD_SYNC] ?: false,
            themePreset = p[Keys.THEME_PRESET] ?: "ORO_METALICO",
            primaryHex = p[Keys.PRIMARY_HEX] ?: "#FFD400",
            secondaryHex = p[Keys.SECONDARY_HEX] ?: "#C5CAD6",
            accentHex = p[Keys.ACCENT_HEX] ?: "#22C55E",
            backgroundHex = p[Keys.BG_HEX] ?: "#0C0910",
            surfaceHex = p[Keys.SURFACE_HEX] ?: "#15101D",
            cardHex = p[Keys.CARD_HEX] ?: "#231B30",
            borderHex = p[Keys.BORDER_HEX] ?: "#2E2440",
            textHex = p[Keys.TEXT_HEX] ?: "#F5F2FA",
            textSecondaryHex = p[Keys.TEXT_SEC_HEX] ?: "#9F96B5",
            glassAlpha = p[Keys.GLASS_ALPHA] ?: 0.94f,
            fontScale = p[Keys.FONT_SCALE] ?: 1.0f,
            cornerRadiusDp = p[Keys.CORNER_RADIUS] ?: 16.0f,
            borderThicknessDp = p[Keys.BORDER_THICK] ?: 1.0f,
            uiFontFamily = p[Keys.UI_FONT_FAMILY] ?: "Grotesk",
            backgroundMode = p[Keys.BG_MODE] ?: "Degradado Metálico",
            appEmblemStyle = p[Keys.EMBLEM_STYLE] ?: "Oro Imperial",
            wallpaperUri = p[Keys.WALLPAPER_URI] ?: "",
            wallpaperDimAlpha = p[Keys.WALLPAPER_DIM] ?: 0.72f,
            highContrastBoost = p[Keys.HIGH_CONTRAST] ?: false,
            uiLanguage = p[Keys.UI_LANG] ?: "ES-MX",
            ttsVolume = p[Keys.TTS_VOL] ?: 1.0f,
            ttsPitch = p[Keys.TTS_PITCH] ?: 1.0f,
            ttsRate = p[Keys.TTS_RATE] ?: 1.0f,
            ttsLocaleTag = p[Keys.TTS_LOCALE] ?: "es-MX",
            apnProfile = p[Keys.APN_PROFILE] ?: "Estándar IPv4/IPv6",
            vpnProtocol = p[Keys.VPN_PROTOCOL] ?: "WireGuard",
            privateDnsMode = p[Keys.PRIVATE_DNS] ?: "DoT (dns.google)",
            shieldBleAntiTrack = p[Keys.SHIELD_BLE] ?: true,
            shieldNfcAntiSkim = p[Keys.SHIELD_NFC] ?: true,
            shieldQuickShare = p[Keys.SHIELD_QUICKSHARE] ?: false,
            shieldWifiArp = p[Keys.SHIELD_WIFI] ?: true,
            shieldBaseband = p[Keys.SHIELD_BASEBAND] ?: true,
            shieldAdbGuard = p[Keys.SHIELD_ADB] ?: true,
            shieldAntiBadUsb = p[Keys.SHIELD_BADUSB] ?: true,
            shieldWebRtcLeak = p[Keys.SHIELD_WEBRTC] ?: true,
            usbTtechAutoWatch = p[Keys.USB_TTECH_AUTO_WATCH] ?: false,
            usbTtechPersistAcrossReboot = p[Keys.USB_TTECH_PERSIST_REBOOT] ?: true,
            mediaVolumeSkipEnabled = p[Keys.MEDIA_VOLUME_SKIP] ?: false,
            mediaShowCoverNotification = p[Keys.MEDIA_COVER_NOTIF] ?: true,
            securityWebStrictMode = p[Keys.SEC_WEB_STRICT] ?: true,
            securityBlockMixedContent = p[Keys.SEC_BLOCK_MIXED] ?: true,
            securityTrafficShield = p[Keys.SEC_TRAFFIC_SHIELD] ?: true,
            securityScanDetectionEnabled = p[Keys.SEC_SCAN_DETECT] ?: true,
            moduleSettingsJson = p[Keys.MODULE_SETTINGS_JSON] ?: "{}"
        )
    }

    suspend fun setOfflineMode(offline: Boolean) {
        context.infinityDataStore.edit { it[Keys.OFFLINE_MODE] = offline }
    }

    suspend fun setActiveMode(mode: OrchestratorMode) {
        context.infinityDataStore.edit { it[Keys.ACTIVE_MODE] = mode.name }
    }

    suspend fun setActiveLocalModel(modelName: String) {
        context.infinityDataStore.edit { it[Keys.ACTIVE_LOCAL_MODEL] = modelName }
    }

    suspend fun setTemperature(value: Float) {
        context.infinityDataStore.edit { it[Keys.TEMPERATURE] = value.coerceIn(0f, 1.5f) }
    }

    suspend fun setMaxTokens(tokens: Int) {
        context.infinityDataStore.edit { it[Keys.MAX_TOKENS] = tokens.coerceIn(256, 8192) }
    }

    suspend fun setForegroundNotifications(enabled: Boolean) {
        context.infinityDataStore.edit { it[Keys.FG_NOTIFS] = enabled }
    }

    suspend fun setBackgroundNotifications(enabled: Boolean) {
        context.infinityDataStore.edit { it[Keys.BG_NOTIFS] = enabled }
    }

    suspend fun setBootAutoStart(enabled: Boolean) {
        context.infinityDataStore.edit { it[Keys.BOOT_AUTO_START] = enabled }
    }

    suspend fun setFloatingBubbleEnabled(enabled: Boolean) {
        context.infinityDataStore.edit { it[Keys.FLOATING_BUBBLE] = enabled }
    }

    suspend fun setEnabledSkillsCsv(csv: String) {
        context.infinityDataStore.edit { it[Keys.ENABLED_SKILLS] = csv }
    }

    suspend fun setModuleOnline(moduleId: String, online: Boolean) {
        context.infinityDataStore.edit { prefs ->
            when (moduleId) {
                "studio" -> prefs[Keys.MOD_STUDIO] = online
                "tools" -> prefs[Keys.MOD_TOOLS] = online
                "system" -> prefs[Keys.MOD_SYSTEM] = online
                "files" -> prefs[Keys.MOD_FILES] = online
                "browser" -> prefs[Keys.MOD_BROWSER] = online
                "terminal" -> prefs[Keys.MOD_TERMINAL] = online
                "server", "mcp_skills" -> prefs[Keys.MOD_SERVER] = online
                "security" -> prefs[Keys.MOD_SECURITY] = online
                "media" -> prefs[Keys.MOD_MEDIA] = online
                "portal" -> prefs[Keys.MOD_PORTAL] = online
                "automation" -> prefs[Keys.MOD_AUTOMATION] = online
            }
        }
    }

    suspend fun setOnboardingPermissionsCompleted(completed: Boolean) {
        context.infinityDataStore.edit { it[Keys.ONBOARDING_PERMS_DONE] = completed }
    }

    suspend fun setAiRoutingMode(modeName: String) {
        context.infinityDataStore.edit { it[Keys.AI_ROUTING_MODE] = modeName }
    }

    suspend fun setRagOfflinePackReady(ready: Boolean) {
        context.infinityDataStore.edit { it[Keys.RAG_OFFLINE_PACK_READY] = ready }
    }

    suspend fun updateUpdaterStatus(stagingVersion: String, status: String) {
        context.infinityDataStore.edit {
            it[Keys.UPDATER_STAGING_VER] = stagingVersion
            it[Keys.UPDATER_STATUS] = status
        }
    }

    suspend fun updateCloudBackupStats(timestampMs: Long, bytes: Long) {
        context.infinityDataStore.edit {
            it[Keys.LAST_BACKUP_AT] = timestampMs
            it[Keys.LAST_BACKUP_BYTES] = bytes
        }
    }

    suspend fun updateAssistantPrefs(
        profileId: String? = null,
        handsFree: Boolean? = null,
        bubbleOpacity: Float? = null,
        bubbleSnap: Boolean? = null
    ) {
        context.infinityDataStore.edit { p ->
            profileId?.let { p[Keys.ASST_PROFILE] = it }
            handsFree?.let { p[Keys.ASST_HANDS_FREE] = it }
            bubbleOpacity?.let { p[Keys.ASST_BUBBLE_ALPHA] = it.coerceIn(0.4f, 1.0f) }
            bubbleSnap?.let { p[Keys.ASST_BUBBLE_SNAP] = it }
        }
    }

    suspend fun updateBrowserSettings(
        searchEngine: String? = null,
        customSearchUrl: String? = null,
        homeMode: String? = null,
        customHomeUrl: String? = null,
        addressBarBottom: Boolean? = null,
        adBlockLevel: String? = null,
        customRules: String? = null,
        whitelistDomains: String? = null,
        httpsOnly: Boolean? = null,
        darkReader: Boolean? = null,
        antiFingerprint: Boolean? = null,
        textZoomPct: Int? = null,
        forceZoom: Boolean? = null,
        maxThreads: Int? = null,
        wifiOnlyDl: Boolean? = null,
        autoSha256: Boolean? = null,
        clearOnExit: Boolean? = null,
        biometricIncognito: Boolean? = null,
        uaPreset: String? = null,
        customUa: String? = null,
        dohProvider: String? = null,
        dataSaver: Boolean? = null,
        diskCacheMb: Int? = null
    ) {
        context.infinityDataStore.edit { p ->
            searchEngine?.let { p[Keys.BR_SEARCH] = it }
            customSearchUrl?.let { p[Keys.BR_CUSTOM_SEARCH] = it }
            homeMode?.let { p[Keys.BR_HOME_MODE] = it }
            customHomeUrl?.let { p[Keys.BR_CUSTOM_HOME] = it }
            addressBarBottom?.let { p[Keys.BR_BAR_BOTTOM] = it }
            adBlockLevel?.let { p[Keys.BR_ADBLOCK] = it }
            customRules?.let { p[Keys.BR_CUSTOM_RULES] = it }
            whitelistDomains?.let { p[Keys.BR_WHITELIST] = it }
            httpsOnly?.let { p[Keys.BR_HTTPS_ONLY] = it }
            darkReader?.let { p[Keys.BR_DARK_READER] = it }
            antiFingerprint?.let { p[Keys.BR_ANTI_FP] = it }
            textZoomPct?.let { p[Keys.BR_TEXT_ZOOM] = it.coerceIn(50, 200) }
            forceZoom?.let { p[Keys.BR_FORCE_ZOOM] = it }
            maxThreads?.let { p[Keys.BR_THREADS] = it.coerceIn(1, 16) }
            wifiOnlyDl?.let { p[Keys.BR_WIFI_DL] = it }
            autoSha256?.let { p[Keys.BR_AUTO_SHA] = it }
            clearOnExit?.let { p[Keys.BR_CLEAR_EXIT] = it }
            biometricIncognito?.let { p[Keys.BR_BIO_INC] = it }
            uaPreset?.let { p[Keys.BR_UA_PRESET] = it }
            customUa?.let { p[Keys.BR_CUSTOM_UA] = it }
            dohProvider?.let { p[Keys.BR_DOH] = it }
            dataSaver?.let { p[Keys.BR_DATA_SAVER] = it }
            diskCacheMb?.let { p[Keys.BR_CACHE_MB] = it.coerceIn(16, 1024) }
        }
    }

    suspend fun resetBrowserDefaults() {
        updateBrowserSettings(
            searchEngine = "DUCKDUCKGO",
            customSearchUrl = "https://duckduckgo.com/?q=%s",
            homeMode = "MARCADORES",
            customHomeUrl = "https://duckduckgo.com",
            addressBarBottom = false,
            adBlockLevel = "STANDARD",
            customRules = "",
            whitelistDomains = "",
            httpsOnly = true,
            darkReader = false,
            antiFingerprint = true,
            textZoomPct = 100,
            forceZoom = true,
            maxThreads = 8,
            wifiOnlyDl = false,
            autoSha256 = true,
            clearOnExit = false,
            biometricIncognito = false,
            uaPreset = "ANDROID_MOBILE",
            customUa = "",
            dohProvider = "Sincronizado con Seguridad",
            dataSaver = false,
            diskCacheMb = 128
        )
    }

    suspend fun acceptStudioPrivacy(timestamp: Long) {
        context.infinityDataStore.edit {
            it[Keys.STUDIO_PRIVACY] = true
            it[Keys.STUDIO_PRIVACY_TS] = timestamp.toString()
        }
    }

    suspend fun setActiveStudioProject(projectId: String) {
        context.infinityDataStore.edit { it[Keys.ACTIVE_PROJECT_ID] = projectId }
    }

    suspend fun updateLocalAiConfig(
        contextSize: Int,
        cpuThreads: Int,
        topK: Int,
        topP: Float,
        repeatPenalty: Float,
        hardwareDelegate: String,
        basePrompt: String,
        cycleHours: Int
    ) {
        context.infinityDataStore.edit {
            it[Keys.CONTEXT_SIZE] = contextSize
            it[Keys.CPU_THREADS] = cpuThreads
            it[Keys.TOP_K] = topK
            it[Keys.TOP_P] = topP
            it[Keys.REPEAT_PENALTY] = repeatPenalty
            it[Keys.HW_DELEGATE] = hardwareDelegate
            it[Keys.BASE_PROMPT] = basePrompt
            it[Keys.AUTO_CYCLE_HOURS] = cycleHours
        }
    }

    suspend fun setAutonomousFlag(keyName: String, enabled: Boolean) {
        context.infinityDataStore.edit {
            when (keyName) {
                "dex" -> it[Keys.PARALLEL_DEX] = enabled
                "zram" -> it[Keys.ZRAM_MANAGER] = enabled
                "wakelock" -> it[Keys.WAKELOCK_SHIELD] = enabled
                "telemetry" -> it[Keys.TELEMETRY_FILTER] = enabled
            }
        }
    }

    suspend fun updateHardwareSettings(
        largeHeap: Boolean? = null,
        l1Cache: Boolean? = null,
        oomShield: Boolean? = null,
        zramQuotaMb: Int? = null,
        studioQuotaMb: Int? = null,
        iconQuotaMb: Int? = null,
        gpuBackend: String? = null,
        npuDelegate: Boolean? = null,
        qualityScale: Float? = null,
        sharpnessScale: Float? = null,
        contrastEdges: Boolean? = null,
        textureCompaction: Boolean? = null,
        cpuProfile: String? = null,
        miniHud: Boolean? = null,
        whitelistCsv: String? = null
    ) {
        context.infinityDataStore.edit { p ->
            largeHeap?.let { p[Keys.LARGE_HEAP] = it }
            l1Cache?.let { p[Keys.L1_CACHE] = it }
            oomShield?.let { p[Keys.OOM_SHIELD] = it }
            zramQuotaMb?.let { p[Keys.ZRAM_QUOTA] = it }
            studioQuotaMb?.let { p[Keys.STUDIO_QUOTA] = it }
            iconQuotaMb?.let { p[Keys.ICON_QUOTA] = it }
            gpuBackend?.let { p[Keys.GPU_BACKEND] = it }
            npuDelegate?.let { p[Keys.NPU_DELEGATE] = it }
            qualityScale?.let { p[Keys.QUALITY_SCALE] = it }
            sharpnessScale?.let { p[Keys.SHARPNESS_SCALE] = it }
            contrastEdges?.let { p[Keys.CONTRAST_EDGES] = it }
            textureCompaction?.let { p[Keys.TEXTURE_COMPACT] = it }
            cpuProfile?.let { p[Keys.CPU_PROFILE] = it }
            miniHud?.let { p[Keys.MINI_HUD] = it }
            whitelistCsv?.let { p[Keys.WHITELIST] = it }
        }
    }

    suspend fun applyThemePreset(
        preset: String,
        primary: String,
        secondary: String,
        accent: String,
        background: String,
        surface: String,
        card: String,
        border: String,
        text: String,
        textSecondary: String
    ) {
        context.infinityDataStore.edit {
            it[Keys.THEME_PRESET] = preset
            it[Keys.PRIMARY_HEX] = primary
            it[Keys.SECONDARY_HEX] = secondary
            it[Keys.ACCENT_HEX] = accent
            it[Keys.BG_HEX] = background
            it[Keys.SURFACE_HEX] = surface
            it[Keys.CARD_HEX] = card
            it[Keys.BORDER_HEX] = border
            it[Keys.TEXT_HEX] = text
            it[Keys.TEXT_SEC_HEX] = textSecondary
        }
    }

    suspend fun updateAppearance(
        glassAlpha: Float? = null,
        fontScale: Float? = null,
        cornerRadiusDp: Float? = null,
        borderThickness: Float? = null,
        uiFontFamily: String? = null,
        backgroundMode: String? = null,
        appEmblemStyle: String? = null,
        wallpaperUri: String? = null,
        wallpaperDim: Float? = null,
        highContrast: Boolean? = null,
        language: String? = null,
        ttsVolume: Float? = null,
        ttsPitch: Float? = null,
        ttsRate: Float? = null,
        ttsLocaleTag: String? = null
    ) {
        context.infinityDataStore.edit { p ->
            glassAlpha?.let { p[Keys.GLASS_ALPHA] = it }
            fontScale?.let { p[Keys.FONT_SCALE] = it }
            cornerRadiusDp?.let { p[Keys.CORNER_RADIUS] = it }
            borderThickness?.let { p[Keys.BORDER_THICK] = it }
            uiFontFamily?.let { p[Keys.UI_FONT_FAMILY] = it }
            backgroundMode?.let { p[Keys.BG_MODE] = it }
            appEmblemStyle?.let { p[Keys.EMBLEM_STYLE] = it }
            wallpaperUri?.let { p[Keys.WALLPAPER_URI] = it }
            wallpaperDim?.let { p[Keys.WALLPAPER_DIM] = it }
            highContrast?.let { p[Keys.HIGH_CONTRAST] = it }
            language?.let { p[Keys.UI_LANG] = it }
            ttsVolume?.let { p[Keys.TTS_VOL] = it }
            ttsPitch?.let { p[Keys.TTS_PITCH] = it }
            ttsRate?.let { p[Keys.TTS_RATE] = it }
            ttsLocaleTag?.let { p[Keys.TTS_LOCALE] = it }
        }
    }

    suspend fun updateAccount(email: String, alias: String, rank: String, folio: String, cloudSync: Boolean) {
        context.infinityDataStore.edit {
            it[Keys.DEV_EMAIL] = email
            it[Keys.DEV_ALIAS] = alias
            it[Keys.DEV_RANK] = rank
            it[Keys.DEV_FOLIO] = folio
            it[Keys.CLOUD_SYNC] = cloudSync
        }
    }

    suspend fun updateNetworkAndShields(
        apn: String? = null,
        vpn: String? = null,
        dns: String? = null,
        shieldKey: String? = null,
        shieldValue: Boolean? = null
    ) {
        context.infinityDataStore.edit { p ->
            apn?.let { p[Keys.APN_PROFILE] = it }
            vpn?.let { p[Keys.VPN_PROTOCOL] = it }
            dns?.let { p[Keys.PRIVATE_DNS] = it }
            if (shieldKey != null && shieldValue != null) {
                when (shieldKey) {
                    "ble" -> p[Keys.SHIELD_BLE] = shieldValue
                    "nfc" -> p[Keys.SHIELD_NFC] = shieldValue
                    "quickshare" -> p[Keys.SHIELD_QUICKSHARE] = shieldValue
                    "wifi" -> p[Keys.SHIELD_WIFI] = shieldValue
                    "baseband" -> p[Keys.SHIELD_BASEBAND] = shieldValue
                    "adb" -> p[Keys.SHIELD_ADB] = shieldValue
                    "badusb" -> p[Keys.SHIELD_BADUSB] = shieldValue
                    "webrtc" -> p[Keys.SHIELD_WEBRTC] = shieldValue
                }
            }
        }
    }

    suspend fun updateUsbTtechPrefs(autoWatch: Boolean? = null, persistReboot: Boolean? = null) {
        context.infinityDataStore.edit { p ->
            autoWatch?.let { p[Keys.USB_TTECH_AUTO_WATCH] = it }
            persistReboot?.let { p[Keys.USB_TTECH_PERSIST_REBOOT] = it }
        }
    }

    suspend fun updateMediaPrefs(volumeSkipEnabled: Boolean? = null, showCoverNotification: Boolean? = null) {
        context.infinityDataStore.edit { p ->
            volumeSkipEnabled?.let { p[Keys.MEDIA_VOLUME_SKIP] = it }
            showCoverNotification?.let { p[Keys.MEDIA_COVER_NOTIF] = it }
        }
    }

    suspend fun updateSecurityShieldPrefs(
        webStrict: Boolean? = null,
        blockMixed: Boolean? = null,
        trafficShield: Boolean? = null,
        scanDetection: Boolean? = null
    ) {
        context.infinityDataStore.edit { p ->
            webStrict?.let { p[Keys.SEC_WEB_STRICT] = it }
            blockMixed?.let { p[Keys.SEC_BLOCK_MIXED] = it }
            trafficShield?.let { p[Keys.SEC_TRAFFIC_SHIELD] = it }
            scanDetection?.let { p[Keys.SEC_SCAN_DETECT] = it }
        }
    }

    suspend fun setModuleCustomSetting(moduleId: String, key: String, value: Any) {
        context.infinityDataStore.edit { p ->
            val root = runCatching { JSONObject(p[Keys.MODULE_SETTINGS_JSON] ?: "{}") }.getOrElse { JSONObject() }
            val modObj = root.optJSONObject(moduleId) ?: JSONObject()
            modObj.put(key, value)
            root.put(moduleId, modObj)
            p[Keys.MODULE_SETTINGS_JSON] = root.toString()
        }
    }

    suspend fun resetModuleCustomSettings(moduleId: String) {
        context.infinityDataStore.edit { p ->
            val root = runCatching { JSONObject(p[Keys.MODULE_SETTINGS_JSON] ?: "{}") }.getOrElse { JSONObject() }
            root.remove(moduleId)
            p[Keys.MODULE_SETTINGS_JSON] = root.toString()
        }
    }

    suspend fun exportBackupToUri(destUri: Uri): Result<Unit> {
        return try {
            val s = settingsFlow.first()
            val json = JSONObject().apply {
                put("activeLocalModel", s.activeLocalModel)
                put("themePreset", s.themePreset)
                put("primaryHex", s.primaryHex)
                put("secondaryHex", s.secondaryHex)
                put("accentHex", s.accentHex)
                put("backgroundHex", s.backgroundHex)
                put("surfaceHex", s.surfaceHex)
                put("cardHex", s.cardHex)
                put("borderHex", s.borderHex)
                put("textHex", s.textHex)
                put("textSecondaryHex", s.textSecondaryHex)
                put("cornerRadiusDp", s.cornerRadiusDp.toDouble())
                put("fontScale", s.fontScale.toDouble())
                put("uiFontFamily", s.uiFontFamily)
                put("devAccountEmail", s.devAccountEmail)
                put("devAlias", s.devAlias)
                put("devRank", s.devRank)
                put("devFolio", s.devFolio)
                put("baseSystemPrompt", s.baseSystemPrompt)
                put("cpuProfile", s.cpuProfile)
                put("gpuBackend", s.gpuBackend)
                put("enabledSkillsCsv", s.enabledSkillsCsv)
            }.toString(2)
            context.contentResolver.openOutputStream(destUri)?.use {
                it.write(json.toByteArray(Charsets.UTF_8))
            } ?: return Result.failure(IllegalStateException("No se pudo abrir archivo de respaldo"))
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun importBackupFromUri(srcUri: Uri): Result<Unit> {
        return try {
            val raw = context.contentResolver.openInputStream(srcUri)?.bufferedReader()?.use { it.readText() }
                ?: return Result.failure(IllegalStateException("Respaldo vacío"))
            val obj = JSONObject(raw)
            context.infinityDataStore.edit { p ->
                if (obj.has("activeLocalModel")) p[Keys.ACTIVE_LOCAL_MODEL] = obj.getString("activeLocalModel")
                if (obj.has("themePreset")) p[Keys.THEME_PRESET] = obj.getString("themePreset")
                if (obj.has("primaryHex")) p[Keys.PRIMARY_HEX] = obj.getString("primaryHex")
                if (obj.has("secondaryHex")) p[Keys.SECONDARY_HEX] = obj.getString("secondaryHex")
                if (obj.has("accentHex")) p[Keys.ACCENT_HEX] = obj.getString("accentHex")
                if (obj.has("backgroundHex")) p[Keys.BG_HEX] = obj.getString("backgroundHex")
                if (obj.has("surfaceHex")) p[Keys.SURFACE_HEX] = obj.getString("surfaceHex")
                if (obj.has("cardHex")) p[Keys.CARD_HEX] = obj.getString("cardHex")
                if (obj.has("borderHex")) p[Keys.BORDER_HEX] = obj.getString("borderHex")
                if (obj.has("textHex")) p[Keys.TEXT_HEX] = obj.getString("textHex")
                if (obj.has("textSecondaryHex")) p[Keys.TEXT_SEC_HEX] = obj.getString("textSecondaryHex")
                if (obj.has("cornerRadiusDp")) p[Keys.CORNER_RADIUS] = obj.getDouble("cornerRadiusDp").toFloat()
                if (obj.has("fontScale")) p[Keys.FONT_SCALE] = obj.getDouble("fontScale").toFloat()
                if (obj.has("uiFontFamily")) p[Keys.UI_FONT_FAMILY] = obj.getString("uiFontFamily")
                if (obj.has("devAccountEmail")) p[Keys.DEV_EMAIL] = obj.getString("devAccountEmail")
                if (obj.has("devAlias")) p[Keys.DEV_ALIAS] = obj.getString("devAlias")
                if (obj.has("devRank")) p[Keys.DEV_RANK] = obj.getString("devRank")
                if (obj.has("devFolio")) p[Keys.DEV_FOLIO] = obj.getString("devFolio")
                if (obj.has("baseSystemPrompt")) p[Keys.BASE_PROMPT] = obj.getString("baseSystemPrompt")
                if (obj.has("cpuProfile")) p[Keys.CPU_PROFILE] = obj.getString("cpuProfile")
                if (obj.has("gpuBackend")) p[Keys.GPU_BACKEND] = obj.getString("gpuBackend")
                if (obj.has("enabledSkillsCsv")) p[Keys.ENABLED_SKILLS] = obj.getString("enabledSkillsCsv")
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
