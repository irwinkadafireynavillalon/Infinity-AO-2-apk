package com.example.domain.model

enum class ToolsSection(val title: String) {
    PERFIL_USB("Perfil & USB OTG"),
    TELEMETRIA_USBC("Telemetría & USB-C"),
    MOTOR_CREADOR("Motor & Creador IA"),
    PROTOCOLOS_FLASH("Protocolos & Flash"),
    DESBRICK_BOOTLOOP("Desbrick & Bootloop"),
    PARTICIONES_RF("Particiones & RF"),
    PANTALLAS_MULTI("Pantallas, TV & iOS"),
    MANTENIMIENTO_SCRIPTS("Mantenimiento & Scripts"),
    APPS_CODIGOS("Apps, AppOps & Códigos"),
    BOVEDA_BITACORA("Bóveda & Bitácora")
}

enum class WorkshopTargetMode(val label: String, val subtitle: String) {
    THIS_DEVICE("ESTE DISPOSITIVO", "Mantenimiento, sensores, caché y auditoría local"),
    EXTERNAL_USB("EQUIPO EXTERNO CONECTADO", "USB OTG / UART / EEPROM / ADB TCP controlado")
}

enum class WorkshopDeviceCategory(
    val id: String,
    val title: String,
    val protocolsHint: String
) {
    ANDROID_PHONE("android_phone", "Smartphones Android", "ADB · FastbootD · EDL 9008 · BROM · Odin · SPD"),
    APPLE_IOS("apple_ios", "iPhone & iPad", "Lightning / USB-C · Recovery · DFU · Purple Diag"),
    TABLETS("tablets", "Tablets", "Android · iPadOS · Fire OS · Windows"),
    DISPLAYS("displays", "Pantallas & Táctil", "OLED · AMOLED · LTPO · IPS · Mini-LED · TrueTone"),
    SMART_TV("smart_tv", "Smart TV & TV Box", "Android TV · Tizen · webOS · Roku · VIDAA · Fire TV"),
    LAPTOP_PC("laptop_pc", "Laptops & PC", "Windows · Linux · macOS · UEFI/BIOS · SPI EEPROM"),
    WEARABLES_CONSOLES("wearables", "Wearables & Consolas", "Wear OS · watchOS · RTOS · Handhelds"),
    AUTOMOTIVE("automotive", "Sistemas Automotrices", "Android Auto · Unidades Head-Unit Infotainment")
}

data class DeviceProfileSnapshot(
    val manufacturer: String,
    val brand: String,
    val commercialModel: String,
    val boardCode: String,
    val deviceCode: String,
    val androidVersion: String,
    val securityPatch: String,
    val apiLevel: Int,
    val kernelVersion: String,
    val primaryAbi: String,
    val supportedAbis: String,
    val cpuCores: Int,
    val activeFreqMhz: List<Int>,
    val totalRamMb: Long,
    val usedRamMb: Long,
    val availRamMb: Long,
    val ramPressurePercent: Int,
    val zramTotalMb: Long,
    val zramFreeMb: Long,
    val totalStorageMb: Long,
    val freeStorageMb: Long,
    val bootloaderStatus: String,
    val verifiedBootStatus: String,
    val usbDebuggingEnabled: Boolean,
    val privilegeTier: String,
    val isManualSimulation: Boolean = false
)

data class ElectricalUsbTelemetry(
    val ramUsedMb: Long,
    val ramAvailMb: Long,
    val ramPercent: Int,
    val artHeapMb: Long,
    val nativeHeapMb: Long,
    val freeStorageMb: Long,
    val totalStorageMb: Long,
    val ioThroughputHint: String,
    val batteryTempC: Float,
    val socTempC: String,
    val thermalAlert: Boolean,
    val vbusMilliVolts: Int,
    val currentMilliAmps: Int,
    val powerWatts: Float,
    val estimatedImpedanceOhm: Float,
    val pdNegotiationLabel: String,
    val dataLinesStatus: String,
    val ccPinsStatus: String,
    val batteryTech: String,
    val batteryHealthLabel: String,
    val estimatedCycles: Int,
    val networkSummary: String,
    val shortCircuitAlert: Boolean,
    val shortCircuitReason: String,
    val isChargingOrPowered: Boolean
)

enum class UsbTtechPhase(val label: String) {
    IDLE("En espera"),
    SEARCHING_SIGNAL("Buscando dispositivo USB OTG..."),
    CONNECTED("Conectado y respondiendo"),
    SIGNAL_LOST_RETRYING("Sin señal · Continuando búsqueda..."),
    RECONNECTED("Reconectado automáticamente")
}

data class UsbTtechSessionState(
    val isMonitoringActive: Boolean = false,
    val phase: UsbTtechPhase = UsbTtechPhase.IDLE,
    val lastDetectedSummary: String = "Sin dispositivo USB TTech vinculado",
    val lastModelDetected: String = "",
    val lastVidPid: String = "",
    val lastPowerState: String = "N/D",
    val lastConnectedAtMs: Long = 0L,
    val reconnectCount: Int = 0,
    val adbEnabledLocal: Boolean = false,
    val shizukuAuthorized: Boolean = false,
    val pairingGuideStep: String = "Conecta cable USB OTG -> Acepta permiso USB Host -> Activa Depuración USB si está encendido",
    val pairedDevicesHistory: List<String> = emptyList()
)

data class UsbOtgDeviceSummary(
    val deviceName: String,
    val vendorIdHex: String,
    val productIdHex: String,
    val productName: String,
    val manufacturerName: String,
    val interfaceCount: Int,
    val classifiedServiceMode: String,
    val chipsetFamily: String,
    val hasPermission: Boolean,
    val modelEstimate: String = "Dispositivo USB OTG",
    val powerStateLabel: String = "Encendido / Datos USB",
    val powerFeedLabel: String = "Alimentación USB Host verificada",
    val interfaceClassesLabel: String = "USB Standard"
)

data class ToolExecutionProgress(
    val toolName: String,
    val isRunning: Boolean,
    val progress: Float,
    val currentStep: String,
    val usbSpeedMbps: Float,
    val blocksProcessed: Int,
    val totalBlocks: Int,
    val crc32Hex: String,
    val md5Hex: String,
    val sha256Hex: String,
    val logs: List<String>
)

data class TestPointGuide(
    val id: String,
    val brandModel: String,
    val chipset: String,
    val targetMode: String,
    val shortInstructions: String,
    val padAX: Float,
    val padAY: Float,
    val padBX: Float,
    val padBY: Float,
    val ispPinoutNotes: String
)

data class SmartTvServiceGuide(
    val platform: String,
    val rescueFileFormat: String,
    val usbFolderStructure: String,
    val remoteServiceSequence: String,
    val panelSettingsNotes: String,
    val blinkCodesSummary: String
)

data class SecretEngineeringCode(
    val code: String,
    val title: String,
    val brandScope: String,
    val description: String,
    val canDialDirectly: Boolean = true
)

data class HeuristicDiagnosisResult(
    val title: String,
    val rootCause: String,
    val recommendedAction: String,
    val evalLatencyMicros: Long,
    val sensorSource: String,
    val heuristicRule: String,
    val hardwareAccel: String
)

data class NandHealthReport(
    val controllerType: String,
    val lifeTimeEstA: String,
    val lifeTimeEstB: String,
    val reservedBlocksPercent: Int,
    val badBlocksDetected: Int,
    val writeAccessStatus: String,
    val diagnosisSummary: String
)

data class RfBasebandReport(
    val basebandVersion: String,
    val imeiSlot1Status: String,
    val certStatus: String,
    val carrierLockState: String,
    val persistSensorsStatus: String,
    val antiRollbackIndex: Int,
    val knoxOrBootState: String
)

object ToolsCatalog {
    val pipelineBlockTemplates = listOf(
        "Detectar VID/PID USB",
        "Leer Info y Anti-Rollback",
        "Respaldar EFS/NVRAM/Persist",
        "Parchear vbmeta / Boot",
        "Aplicar Bypass / Flasheo",
        "Verificar Hash CRC32/SHA256",
        "Reiniciar a Sistema"
    )

    val criticalRadioPartitions = listOf(
        "efs", "sec_efs", "nvram", "nvdata", "persist",
        "modemst1", "modemst2", "fsg", "fsc", "proinfo", "protect1", "protect2"
    )

    val rebootMatrixCommands = listOf(
        "Sistema -> Recovery" to "reboot recovery",
        "Sistema -> Bootloader / Fastboot" to "reboot bootloader",
        "Bootloader -> FastbootD (Dinámico)" to "fastboot reboot fastboot",
        "ADB/Fastboot -> Qualcomm EDL 9008" to "reboot edl",
        "Sistema -> Samsung Download (Odin)" to "reboot download",
        "Salir de Factory / Meta Mode" to "meta_exit --normal"
    )

    val bootloopLevels = listOf(
        Triple(1, "Nivel 1 · Conmutar Ranura A/B", "Alterna slot _a <-> _b sin tocar datos tras OTA fallida."),
        Triple(2, "Nivel 2 · Limpiar Cache & Metadata", "Formatea cache/dalvik/metadata manteniendo userdata intacta."),
        Triple(3, "Nivel 3 · Modo Seguro & Aislamiento", "Fuerza Safe Mode y deshabilita módulos/overlays conflictivos."),
        Triple(4, "Nivel 4 · Reparar System/Boot sin Userdata", "Reescribe boot, init_boot, vbmeta y super conservando fotos/apps."),
        Triple(5, "Nivel 5 · Restauración de Fábrica (Último recurso)", "Exige respaldo previo EFS/NVRAM/Persist antes de formatear userdata.")
    )

    val testPointGuides = listOf(
        TestPointGuide(
            id = "tp_xiaomi_sd",
            brandModel = "Xiaomi / Redmi (Snapdragon)",
            chipset = "Qualcomm SM / SDM Series",
            targetMode = "HS-USB QDLoader 9008 (EDL)",
            shortInstructions = "Desconectar batería, puentear ambos Test Points dorados junto al conector FPC de pantalla y conectar USB-C.",
            padAX = 0.36f, padAY = 0.34f, padBX = 0.44f, padBY = 0.34f,
            ispPinoutNotes = "ISP eMMC/UFS: CLK (R410) · CMD (R411) · DAT0 (TP12 debajo de blindaje PMIC) · VCC 2.9V · VCCQ 1.8V · GND."
        ),
        TestPointGuide(
            id = "tp_samsung_a_mtk",
            brandModel = "Samsung Galaxy A / M (MediaTek)",
            chipset = "MediaTek Helio / Dimensity",
            targetMode = "MediaTek BROM (0x0E8D:0x0003)",
            shortInstructions = "Con batería desconectada, unir pad CLK/KCOLO a masa GND cerca de memoria eMMC y conectar cable USB.",
            padAX = 0.62f, padAY = 0.48f, padBX = 0.70f, padBY = 0.56f,
            ispPinoutNotes = "ISP: CLK (100Ω a placa) · CMD · DAT0 · GND en marco metálico · VCCQ 1.8V externo."
        ),
        TestPointGuide(
            id = "tp_huawei_kirin",
            brandModel = "Huawei / Honor (HiSilicon)",
            chipset = "Kirin 710 / 810 / 980 / 990",
            targetMode = "HiSilicon USB COM 1.0 (0x12D1:0x3609)",
            shortInstructions = "Cortocircuitar pin Test Point TP_BOOT a GND blindaje y conectar USB con batería desconectada.",
            padAX = 0.28f, padAY = 0.64f, padBX = 0.35f, padBY = 0.71f,
            ispPinoutNotes = "UFS/eMMC directo: revisar líneas TX/RX diferenciales en UFS o CLK/CMD/DAT0 en eMMC."
        ),
        TestPointGuide(
            id = "tp_motorola_unisoc",
            brandModel = "Motorola / ZTE / Realme (Unisoc SPD)",
            chipset = "Unisoc Tiger T606 / T616 / SC9863A",
            targetMode = "SPRD U2S Diag / Download",
            shortInstructions = "Mantener Vol- + Vol+ o puentear pad BROM_KEY a GND mientras se inserta cable USB OTG.",
            padAX = 0.52f, padAY = 0.28f, padBX = 0.52f, padBY = 0.38f,
            ispPinoutNotes = "ISP eMMC: CLK, CMD, DAT0 cerca de resistencia pull-up 10K · Alimentación VCCQ 1.8V."
        )
    )

    val smartTvGuides = listOf(
        SmartTvServiceGuide(
            platform = "Android TV / Google TV",
            rescueFileFormat = "update.zip / install.img / *.pkg",
            usbFolderStructure = "Raíz USB FAT32: /update.zip o /install.img (mantener Power físico al enchufar)",
            remoteServiceSequence = "Mute + 1 + 8 + 2 + Power  |  ADB TCP: settings/adb_enabled",
            panelSettingsNotes = "Menú Ingeniería -> Panel Setting -> Mirror/Flip ON-OFF y cambio VESA/JEIDA 8-bit/10-bit.",
            blinkCodesSummary = "2 parpadeos: Falla Backlight LED · 3 parpadeos: T-Con/Panel · 5 parpadeos: Voltaje Main."
        ),
        SmartTvServiceGuide(
            platform = "Samsung Tizen OS",
            rescueFileFormat = "T-xxxx.bin / upgrade.msd",
            usbFolderStructure = "Raíz USB FAT32: carpeta /T-NKLDEUC/image/upgrade.msd",
            remoteServiceSequence = "TV apagada: Info + Menu + Mute + Power  (o Mute + 1 + 8 + 2 + Power)",
            panelSettingsNotes = "Option -> Type / HV Flip -> Reset contador horas en SVC -> Control -> Sub Option.",
            blinkCodesSummary = "Parpadeo doble continuo: Protección cortocircuito tiras LED o fuente BN44."
        ),
        SmartTvServiceGuide(
            platform = "LG webOS",
            rescueFileFormat = "*.epk dentro de /LG_DTV/",
            usbFolderStructure = "USB FAT32: crear carpeta /LG_DTV/ y colocar archivo *.epk oficial",
            remoteServiceSequence = "IN-START (código 0413) o EZ-ADJUST con control de servicio / IR",
            panelSettingsNotes = "Tool Option 1..5 para tipo de panel; EZ-ADJUST -> Mirror Mode / White Balance.",
            blinkCodesSummary = "3 parpadeos rojos: Main Board o fuente standby 3.5V caída."
        ),
        SmartTvServiceGuide(
            platform = "Hisense VIDAA / Roku OS / Fire TV",
            rescueFileFormat = "upgrade_loader.pkg / update.roku / update.bin",
            usbFolderStructure = "Raíz USB FAT32 (<32GB): /upgrade_loader.pkg (desenchufar 10s, mantener Power del mando)",
            remoteServiceSequence = "VIDAA: Ajustes -> Sonido -> Balance -> 1-9-6-9  |  Roku: Home x5, FF x3, RW x2",
            panelSettingsNotes = "Factory Menu -> Project ID / LVDS Format / Clear EEPROM.",
            blinkCodesSummary = "LED fijo sin video: verificar T-Con VGH/VGL o tiras LED abiertas."
        )
    )

    val secretEngineeringCodes = listOf(
        SecretEngineeringCode("*#*#4636#*#*", "Info Teléfono, Red 5G/LTE & Uso", "Universal Android", "Estadísticas de señal, banda LTE/NR, ping y batería"),
        SecretEngineeringCode("*#06#", "Consultar IMEI / MEID / Serial", "Universal", "Muestra identificadores IMEI del módem activo"),
        SecretEngineeringCode("*#0*#", "Hardware Test (RGB, Touch, Sensor)", "Samsung", "Menú LCD RGB, vibración, sensores y touch"),
        SecretEngineeringCode("*#*#64663#*#*", "CIT Hardware & Sensor Cal", "Xiaomi / MIUI / HyperOS", "Diagnóstico de placas, proximidad, giroscopio y pantalla"),
        SecretEngineeringCode("*#*#2486#*#*", "CQATest / Moto Hardware", "Motorola", "Pruebas de fábrica de audio, carga, red y sensores"),
        SecretEngineeringCode("*#800#", "EngineerMode / Feedback Log", "OPPO / OnePlus / Realme", "Logs de kernel, radio RF y calibración"),
        SecretEngineeringCode("*#*#3646633#*#*", "MTK EngineerMode", "MediaTek", "Bandas celulares, NVRAM/Audio y pruebas RF"),
        SecretEngineeringCode("*#9900#", "SysDump (Logs Kernel & RAM)", "Samsung", "Extracción de dumpstate, modem log y limpieza dump"),
        SecretEngineeringCode("ACTION_DEV_SETTINGS", "Abrir Opciones de Desarrollador", "Ajustes Android", "Salto directo a Depuración USB, OEM Unlock y logger", canDialDirectly = false)
    )

data class PrebuiltToolSpec(
    val id: String,
    val name: String,
    val scriptName: String,
    val description: String
)

    val defaultPrebuiltTools = listOf(
        PrebuiltToolSpec("tl_usb_short", "Detector Cortocircuito USB-C", "usb_short_detector.sh", "Escanea VBUS, corriente parásita, caída de tensión e impedancia del conector."),
        PrebuiltToolSpec("tl_unbrick_gpt", "Rescate GPT & Dead-Boot", "unbrick_recovery.sh", "Reconstruye PrimaryGPT/BackupGPT y valida cargadores xbl/preloader."),
        PrebuiltToolSpec("tl_backup_efs", "Respaldo Crítico EFS / NVRAM / Persist", "backup_partitions.sh", "Dump bit a bit con MD5/SHA256 de modemst1/2, nvram, persist y efs."),
        PrebuiltToolSpec("tl_bootloop_fix", "Reparador Bootloop Sin Borrar Datos", "bootloop_safe_repair.sh", "Alterna slot A/B, limpia cache/metadata y valida vbmeta conservando userdata."),
        PrebuiltToolSpec("tl_gsi_flash", "Flasheo FastbootD & AOSP/GSI", "flash_aosp_gsi.sh", "Secuencia segura para super, boot, init_boot, dtbo y vbmeta."),
        PrebuiltToolSpec("tl_ram_purge", "Limpiador Profundo RAM & Whitelist", "memory_whitelist_purge.sh", "Purga cachés y compacta memoria respetando servicios protegidos.")
    )
}
