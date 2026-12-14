package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.core.storage.StorageTiersReport
import com.example.core.updater.UpdaterStateReport
import com.example.data.local.InfinitySettings
import com.example.domain.model.CoreModuleId
import com.example.domain.model.MetallicThemePreset
import com.example.domain.model.StudioCatalog
import com.example.ui.components.ModuleSettingsCatalog
import com.example.ui.theme.*
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: InfinitySettings,
    onToggleOffline: (Boolean) -> Unit,
    onTemperatureChange: (Float) -> Unit,
    onMaxTokensChange: (Int) -> Unit,
    onToggleForegroundNotifications: (Boolean) -> Unit,
    onToggleBackgroundNotifications: (Boolean) -> Unit,
    onTestBackgroundNotification: () -> Unit,
    onClearHistory: () -> Unit,
    onApplyThemePreset: (MetallicThemePreset) -> Unit,
    onApplyCustomTheme: (String, String, String, String, String, String, String, String, String) -> Unit,
    onUpdateAppearance: (Float?, Float?, Float?, Float?, String?, String?, Float?) -> Unit,
    onOpenPermissionsAudit: () -> Unit = {},
    onOpenBootDiagnostics: () -> Unit = {},
    onOpenModuleSettings: (CoreModuleId) -> Unit = {},
    onBack: () -> Unit,
    storageTiersReport: StorageTiersReport? = null,
    updaterReport: UpdaterStateReport? = null,
    onCreateTier4Backup: () -> Unit = {},
    onVerifyUpdater: () -> Unit = {},
    onStageUpdate: () -> Unit = {},
    onRollbackUpdate: () -> Unit = {}
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current
    var pendingAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    var customPrimary by remember(settings.primaryHex) { mutableStateOf(settings.primaryHex) }
    var customText by remember(settings.textHex) { mutableStateOf(settings.textHex) }
    var customBorder by remember(settings.borderHex) { mutableStateOf(settings.borderHex) }

    val wallpaperPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onUpdateAppearance(null, null, null, null, null, uri.toString(), null)
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            pendingAction?.invoke()
        }
        pendingAction = null
    }

    fun runWithNotificationPermission(action: () -> Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) {
                action()
            } else {
                pendingAction = action
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        } else {
            action()
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(cs.surface.copy(alpha = tokens.glassAlpha))
                    .statusBarsPadding()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(60.dp)
                        .padding(horizontal = 8.dp)
                ) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                            tint = cs.primary
                        )
                    }
                    Text(
                        text = stringResource(R.string.settings_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = cs.primary
                    )
                }
                HorizontalDivider(color = tokens.borderColor)
            }
        }
    ) { innerPadding ->
        LazyColumn(
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
        ) {
            item {
                SettingsCard(title = "Temas y Personalización Visual") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Selecciona uno de los ${StudioCatalog.metallicThemes.size} temas predeterminados:",
                            style = MaterialTheme.typography.labelLarge,
                            color = cs.onSurface,
                            fontWeight = FontWeight.Bold
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            StudioCatalog.metallicThemes.forEach { preset ->
                                val selected = settings.themePreset == preset.id
                                FilterChip(
                                    selected = selected,
                                    onClick = { onApplyThemePreset(preset) },
                                    label = { Text(preset.title, style = MaterialTheme.typography.labelMedium) },
                                    modifier = Modifier.testTag("theme_chip_${preset.id}"),
                                    leadingIcon = {
                                        Icon(
                                            Icons.Rounded.Palette,
                                            contentDescription = null,
                                            tint = if (selected) cs.onPrimary else cs.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))
                        HorizontalDivider(color = tokens.borderColor)
                        Spacer(modifier = Modifier.height(4.dp))

                        Text(
                            text = "Fondo de Imagen y Opacidad",
                            style = MaterialTheme.typography.labelLarge,
                            color = cs.onSurface,
                            fontWeight = FontWeight.Bold
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = { wallpaperPicker.launch(androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                                colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Elegir Fondo")
                            }
                            if (settings.wallpaperUri.isNotBlank()) {
                                OutlinedButton(
                                    onClick = { onUpdateAppearance(null, null, null, null, null, "", null) },
                                    border = BorderStroke(1.dp, cs.error),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Quitar Fondo", color = cs.error)
                                }
                            }
                        }

                        Text(
                            text = "Opacidad / Trasparencia de Fondo: ${(settings.wallpaperDimAlpha * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = cs.onSurfaceVariant
                        )
                        Slider(
                            value = settings.wallpaperDimAlpha,
                            onValueChange = { onUpdateAppearance(null, null, null, null, null, null, it) },
                            valueRange = 0.2f..0.98f,
                            colors = SliderDefaults.colors(thumbColor = cs.primary, activeTrackColor = cs.primary)
                        )

                        Spacer(modifier = Modifier.height(4.dp))
                        HorizontalDivider(color = tokens.borderColor)
                        Spacer(modifier = Modifier.height(4.dp))

                        Text(
                            text = "Color de Letra, Contorno y Barras",
                            style = MaterialTheme.typography.labelLarge,
                            color = cs.onSurface,
                            fontWeight = FontWeight.Bold
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(
                                value = customPrimary,
                                onValueChange = { customPrimary = it },
                                label = { Text("Color Primario") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = customText,
                                onValueChange = { customText = it },
                                label = { Text("Color de Letra") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(
                                value = customBorder,
                                onValueChange = { customBorder = it },
                                label = { Text("Color Contorno") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = {
                                    onApplyCustomTheme(
                                        customPrimary,
                                        settings.secondaryHex,
                                        settings.accentHex,
                                        settings.backgroundHex,
                                        settings.surfaceHex,
                                        settings.cardHex,
                                        customBorder,
                                        customText,
                                        settings.textSecondaryHex
                                    )
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = tokens.cardColor),
                                modifier = Modifier.align(Alignment.CenterVertically).height(50.dp)
                            ) {
                                Text("Aplicar Colores", color = cs.primary)
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Escala de Tamaño y Contornos de Barras: ${String.format("%.2f", settings.fontScale)}x",
                            style = MaterialTheme.typography.labelMedium,
                            color = cs.onSurfaceVariant
                        )
                        Slider(
                            value = settings.fontScale,
                            onValueChange = { onUpdateAppearance(null, it, null, null, null, null, null) },
                            valueRange = 0.80f..1.40f,
                            colors = SliderDefaults.colors(thumbColor = cs.primary, activeTrackColor = cs.primary)
                        )

                        Text(
                            text = "Grosor de Contornos (Border): ${String.format("%.1f", settings.borderThicknessDp)} dp",
                            style = MaterialTheme.typography.labelMedium,
                            color = cs.onSurfaceVariant
                        )
                        Slider(
                            value = settings.borderThicknessDp,
                            onValueChange = { onUpdateAppearance(null, null, null, it, null, null, null) },
                            valueRange = 0.5f..3.0f,
                            colors = SliderDefaults.colors(thumbColor = cs.primary, activeTrackColor = cs.primary)
                        )
                    }
                }
            }

            item {
                SettingsCard(title = "Orquestación y Modo") {
                    SettingsSwitchRow(
                        title = "Modo Offline (IA local prioritaria)",
                        subtitle = "Usa perfil local ${settings.activeLocalModel} en filesDir",
                        checked = settings.isOfflineMode,
                        onCheckedChange = onToggleOffline,
                        tag = "settings_offline_switch"
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Temperatura: ${String.format("%.2f", settings.temperature)}",
                        style = MaterialTheme.typography.labelLarge,
                        color = cs.onSurface
                    )
                    Slider(
                        value = settings.temperature,
                        onValueChange = onTemperatureChange,
                        valueRange = 0.0f..1.5f,
                        colors = SliderDefaults.colors(thumbColor = cs.primary, activeTrackColor = cs.primary)
                    )
                    Text(
                        text = "Máximo de tokens: ${settings.maxTokens}",
                        style = MaterialTheme.typography.labelLarge,
                        color = cs.onSurface
                    )
                    Slider(
                        value = settings.maxTokens.toFloat(),
                        onValueChange = { onMaxTokensChange((it / 128f).roundToInt() * 128) },
                        valueRange = 256f..8192f,
                        colors = SliderDefaults.colors(thumbColor = cs.primary, activeTrackColor = cs.primary)
                    )
                }
            }

            item {
                SettingsCard(title = "Permisos de Android e Inicialización") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Revisa qué permisos usa cada módulo, solicita permisos bajo demanda o abre el diagnóstico completo de arranque.",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant
                        )
                        Button(
                            onClick = onOpenPermissionsAudit,
                            colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary),
                            modifier = Modifier.fillMaxWidth().testTag("settings_permissions_audit_button")
                        ) {
                            Icon(Icons.Rounded.Security, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Auditar Permisos Android", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = onOpenBootDiagnostics,
                            border = BorderStroke(1.dp, cs.primary),
                            modifier = Modifier.fillMaxWidth().testTag("settings_boot_diagnostics_button")
                        ) {
                            Icon(Icons.Rounded.Verified, contentDescription = null, tint = cs.primary, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Re-verificar Inicialización y Descargas", color = cs.primary)
                        }
                    }
                }
            }

            item {
                SettingsCard(title = "Notificaciones (Primer y Segundo Plano)") {
                    SettingsSwitchRow(
                        title = "Notificación en primer plano",
                        subtitle = "Servicio persistente para estado de Infinity AOS",
                        checked = settings.foregroundNotificationsEnabled,
                        onCheckedChange = { enabled ->
                            if (enabled) {
                                runWithNotificationPermission { onToggleForegroundNotifications(true) }
                            } else {
                                onToggleForegroundNotifications(false)
                            }
                        },
                        tag = "settings_fg_notif_switch"
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    SettingsSwitchRow(
                        title = "Alertas en segundo plano (WorkManager)",
                        subtitle = "Reporta verificaciones de memoria y conectores",
                        checked = settings.backgroundNotificationsEnabled,
                        onCheckedChange = { enabled ->
                            if (enabled) {
                                runWithNotificationPermission { onToggleBackgroundNotifications(true) }
                            } else {
                                onToggleBackgroundNotifications(false)
                            }
                        },
                        tag = "settings_bg_notif_switch"
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = {
                            runWithNotificationPermission { onTestBackgroundNotification() }
                        },
                        border = BorderStroke(1.dp, cs.primary),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = cs.primary, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Probar Notificación Push Inmediata", color = cs.primary)
                    }
                }
            }

            item {
                SettingsCard(title = "Ajustes Individuales por Módulo") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Configura opciones independientes, conectividad Online/Offline y parámetros específicos para cada una de las 13 áreas de Infinity.",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant
                        )
                        CoreModuleId.entries.forEach { module ->
                            val optsCount = ModuleSettingsCatalog.optionsFor(module).size
                            Surface(
                                color = tokens.cardColor,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, tokens.borderColor),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onOpenModuleSettings(module) }
                                    .testTag("settings_module_entry_${module.route}")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                        Text(
                                            text = module.title,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = cs.onSurface
                                        )
                                        Text(
                                            text = "${module.subtitle} · $optsCount parámetros",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = cs.onSurfaceVariant
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Rounded.Tune,
                                        contentDescription = "Configurar ${module.title}",
                                        tint = cs.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                SettingsCard(title = "Actualizador Seguro & Respaldo Nivel 4") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = updaterReport?.let {
                                "Versión: ${it.installedVersionName} (${it.installedVersionCode}) · Estado: ${it.lastStatus}"
                            } ?: "Estado del actualizador: ${settings.lastUpdaterStatus}",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurface
                        )
                        if (storageTiersReport != null) {
                            Text(
                                text = storageTiersReport.conciseSummary(),
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.primary
                            )
                        }
                        if (updaterReport?.rollbackAvailable == true) {
                            Text(
                                text = "Snapshot rollback disponible: ${updaterReport.rollbackVersion}",
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.onSurfaceVariant
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = onVerifyUpdater,
                                border = BorderStroke(1.dp, cs.primary),
                                modifier = Modifier.weight(1f).testTag("settings_verify_updater_btn")
                            ) {
                                Text("Verificar Integridad", color = cs.primary, style = MaterialTheme.typography.labelMedium)
                            }
                            OutlinedButton(
                                onClick = onStageUpdate,
                                border = BorderStroke(1.dp, cs.primary),
                                modifier = Modifier.weight(1f).testTag("settings_stage_update_btn")
                            ) {
                                Text("Crear Staging SHA-256", color = cs.primary, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = onRollbackUpdate,
                                border = BorderStroke(1.dp, InfinityWarningAmber),
                                modifier = Modifier.weight(1f).testTag("settings_rollback_btn")
                            ) {
                                Text("Rollback Seguro", color = InfinityWarningAmber, style = MaterialTheme.typography.labelMedium)
                            }
                            Button(
                                onClick = onCreateTier4Backup,
                                colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary),
                                modifier = Modifier.weight(1f).testTag("settings_tier4_backup_btn")
                            ) {
                                Text("Respaldo Cifrado Nivel 4", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }

            item {
                SettingsCard(title = "Datos y Almacenamiento") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Elimina sesiones y Nivel 2 (work_cache); conserva intacto Nivel 3 (RAG, memorias y Studio).",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant
                        )
                        OutlinedButton(
                            onClick = onClearHistory,
                            border = BorderStroke(1.dp, cs.error),
                            modifier = Modifier.fillMaxWidth().testTag("settings_clear_history_btn")
                        ) {
                            Icon(Icons.Rounded.DeleteSweep, contentDescription = null, tint = cs.error, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Purgar Historial de Sesiones y Caché", color = cs.error)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current
    Surface(
        color = cs.surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(tokens.borderWidth, tokens.borderColor),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = cs.primary
            )
            Spacer(modifier = Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    tag: String
) {
    val cs = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = cs.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = cs.onPrimary,
                checkedTrackColor = cs.primary
            ),
            modifier = Modifier.testTag(tag)
        )
    }
}
