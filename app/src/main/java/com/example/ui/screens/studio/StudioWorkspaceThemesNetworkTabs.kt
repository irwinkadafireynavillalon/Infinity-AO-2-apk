package com.example.ui.screens.studio

import android.net.Uri
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.AppAutomationRuleEntity
import com.example.data.local.InfinitySettings
import com.example.data.local.StudioEventHistoryEntity
import com.example.data.network.InfinityEnvironmentObserver
import com.example.domain.model.InstalledAppEntry
import com.example.domain.model.MetallicThemePreset
import com.example.domain.model.StudioCatalog
import com.example.domain.model.WorkspaceEntry
import com.example.ui.theme.InfinityErrorRed
import com.example.ui.theme.InfinityOnGold
import com.example.ui.theme.InfinityOnlineGreen
import com.example.ui.theme.InfinityWarningAmber
import com.example.ui.theme.LocalInfinityTokens
import com.example.ui.theme.MonoFontFamily
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudioWorkspaceAppsTab(
    workspacePath: String,
    workspaceEntries: List<WorkspaceEntry>,
    clipboardPath: String?,
    installedApps: List<InstalledAppEntry>,
    revokedAppOps: Map<String, Set<String>>,
    automationRules: List<AppAutomationRuleEntity>,
    onNavigatePath: (String) -> Unit,
    onCreateFolder: (String) -> Unit,
    onCopyFile: (String) -> Unit,
    onPasteFile: () -> Unit,
    onRefreshApps: () -> Unit,
    onToggleAppOp: (String, String) -> Unit,
    onSaveRule: (String, String, String, Boolean, Boolean) -> Unit,
    onDeleteRule: (String) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current

    var showMkdirDialog by remember { mutableStateOf(false) }
    var appFilter by remember { mutableStateOf("Todas") }
    var selectedAppForOps by remember { mutableStateOf<InstalledAppEntry?>(null) }
    var showRuleDialogForApp by remember { mutableStateOf<InstalledAppEntry?>(null) }

    val filteredApps = remember(installedApps, appFilter) {
        when (appFilter) {
            "Sistema" -> installedApps.filter { it.isSystemApp }
            "Usuario" -> installedApps.filter { !it.isSystemApp }
            "Alto consumo" -> installedApps.filter { it.apkSizeMb > 80f || it.riskLabel == "Alto consumo" }
            else -> installedApps
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            StudioSectionCard(title = "Explorador Interno (filesDir)") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Ruta actual: /filesDir/${workspacePath.ifBlank { "" }}",
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.primary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        if (workspacePath.isNotBlank()) {
                            OutlinedButton(
                                onClick = {
                                    val parent = workspacePath.substringBeforeLast('/', "")
                                    onNavigatePath(parent)
                                },
                                border = BorderStroke(tokens.borderWidth, tokens.borderColor),
                                modifier = Modifier.height(46.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Subir", tint = cs.primary, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Subir", color = cs.onSurface)
                            }
                        }
                        OutlinedButton(
                            onClick = { showMkdirDialog = true },
                            border = BorderStroke(tokens.borderWidth, cs.primary),
                            modifier = Modifier.weight(1f).height(46.dp)
                        ) {
                            Icon(Icons.Rounded.CreateNewFolder, contentDescription = null, tint = cs.primary, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Nueva Carpeta", color = cs.primary)
                        }
                        if (clipboardPath != null) {
                            Button(
                                onClick = onPasteFile,
                                colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = InfinityOnGold),
                                modifier = Modifier.height(46.dp)
                            ) {
                                Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Pegar")
                            }
                        }
                    }

                    workspaceEntries.take(25).forEach { entry ->
                        Surface(
                            color = cs.background,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, tokens.borderColor),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(enabled = entry.isDirectory) {
                                    val next = if (workspacePath.isBlank()) entry.name else "$workspacePath/${entry.name}"
                                    onNavigatePath(next)
                                }
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(10.dp)) {
                                Icon(
                                    imageVector = if (entry.isDirectory) Icons.Rounded.Folder else Icons.Rounded.Description,
                                    contentDescription = null,
                                    tint = if (entry.isDirectory) cs.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(entry.name, style = MaterialTheme.typography.bodySmall, color = cs.onSurface)
                                    Text(
                                        if (entry.isDirectory) "Directorio" else "${entry.sizeBytes} bytes",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (!entry.isDirectory) {
                                    IconButton(onClick = { onCopyFile(entry.absolutePath) }) {
                                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Copiar archivo", tint = cs.primary, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            StudioSectionCard(title = "Inventario Apps Launcher & Matriz AppOps") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Apps, contentDescription = null, tint = cs.primary)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Apps detectadas (${filteredApps.size})", style = MaterialTheme.typography.titleSmall, color = cs.onSurface)
                        }
                        IconButton(onClick = onRefreshApps) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Actualizar apps", tint = cs.primary)
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Todas", "Usuario", "Sistema", "Alto consumo").forEach { f ->
                            FilterChip(selected = appFilter == f, onClick = { appFilter = f }, label = { Text(f) })
                        }
                    }

                    filteredApps.take(20).forEach { app ->
                        val revokedCount = revokedAppOps[app.packageName]?.size ?: 0
                        Surface(
                            color = cs.background,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, tokens.borderColor),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(10.dp)) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(app.appName, style = MaterialTheme.typography.labelLarge, color = cs.onSurface)
                                    Text(
                                        "${app.packageName} · ${String.format("%.1f", app.apkSizeMb)} MB · ${app.riskLabel}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (revokedCount > 0) {
                                        Text("$revokedCount permisos AppOps restringidos", style = MaterialTheme.typography.labelSmall, color = InfinityWarningAmber)
                                    }
                                }
                                TextButton(onClick = { selectedAppForOps = app }) { Text("AppOps", color = cs.primary) }
                                TextButton(onClick = { showRuleDialogForApp = app }) { Text("Regla", color = InfinityOnlineGreen) }
                            }
                        }
                    }
                }
            }
        }

        item {
            StudioSectionCard(title = "Reglas Dinámicas por Aplicación (${automationRules.size})") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (automationRules.isEmpty()) {
                        Text("Sin reglas activas. Selecciona 'Regla' en cualquier app del inventario superior.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        automationRules.forEach { rule ->
                            Surface(
                                color = cs.background,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, tokens.borderColor),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(10.dp)) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(rule.targetAppName, style = MaterialTheme.typography.labelLarge, color = cs.primary)
                                        Text(
                                            "Perfil CPU: ${rule.cpuProfile} · Sync Pausa: ${rule.pauseBackgroundSync} · Anti-Trackers: ${rule.blockTrackers}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(onClick = { onDeleteRule(rule.id) }) {
                                        Icon(Icons.Rounded.Delete, contentDescription = "Eliminar regla", tint = InfinityErrorRed)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showMkdirDialog) {
        var folderName by remember { mutableStateOf("nuevo_modulo") }
        AlertDialog(
            onDismissRequest = { showMkdirDialog = false },
            containerColor = cs.surfaceVariant,
            title = { Text("Crear Carpeta en Workspace", color = cs.primary) },
            text = { OutlinedTextField(value = folderName, onValueChange = { folderName = it }, label = { Text("Nombre") }, singleLine = true) },
            confirmButton = {
                Button(
                    onClick = {
                        onCreateFolder(folderName)
                        showMkdirDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = InfinityOnGold)
                ) { Text("Crear") }
            },
            dismissButton = { TextButton(onClick = { showMkdirDialog = false }) { Text("Cancelar") } }
        )
    }

    val opsApp = selectedAppForOps
    if (opsApp != null) {
        val revoked = revokedAppOps[opsApp.packageName].orEmpty()
        AlertDialog(
            onDismissRequest = { selectedAppForOps = null },
            containerColor = cs.surfaceVariant,
            title = { Text("AppOps · ${opsApp.appName}", color = cs.primary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Marca los permisos sensibles a restringir en la matriz de Studio:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    StudioCatalog.sensitiveAppOps.forEach { op ->
                        val isRevoked = op in revoked
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth().clickable { onToggleAppOp(opsApp.packageName, op) }
                        ) {
                            Checkbox(checked = isRevoked, onCheckedChange = { onToggleAppOp(opsApp.packageName, op) })
                            Text("$op ${if (isRevoked) "(Restringido)" else "(Permitido)"}", style = MaterialTheme.typography.bodySmall, color = cs.onSurface)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedAppForOps = null }) { Text("Listo", color = cs.primary) }
            }
        )
    }

    val ruleApp = showRuleDialogForApp
    if (ruleApp != null) {
        var cpuProf by remember { mutableStateOf("Ahorro") }
        var pauseSync by remember { mutableStateOf(true) }
        var blockTrack by remember { mutableStateOf(true) }
        AlertDialog(
            onDismissRequest = { showRuleDialogForApp = null },
            containerColor = cs.surfaceVariant,
            title = { Text("Nueva Regla para ${ruleApp.appName}", color = cs.primary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Ahorro", "Balanceado", "Bestia / Turbo").forEach { p ->
                            FilterChip(selected = cpuProf == p, onClick = { cpuProf = p }, label = { Text(p) })
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = pauseSync, onCheckedChange = { pauseSync = it })
                        Text("Pausar sincronización al salir", style = MaterialTheme.typography.bodySmall, color = cs.onSurface)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = blockTrack, onCheckedChange = { blockTrack = it })
                        Text("Bloquear rastreadores en red", style = MaterialTheme.typography.bodySmall, color = cs.onSurface)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveRule(ruleApp.packageName, ruleApp.appName, cpuProf, pauseSync, blockTrack)
                        showRuleDialogForApp = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = InfinityOnGold)
                ) { Text("Guardar Regla") }
            },
            dismissButton = { TextButton(onClick = { showRuleDialogForApp = null }) { Text("Cancelar") } }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudioThemesAccountTab(
    settings: InfinitySettings,
    eventHistory: List<StudioEventHistoryEntity>,
    onApplyPreset: (MetallicThemePreset) -> Unit,
    onApplyCustomHex: (String, String, String, String, String, String, String, String, String) -> Unit,
    onUpdateAppearance: (
        glassAlpha: Float?,
        fontScale: Float?,
        cornerRadiusDp: Float?,
        borderThickness: Float?,
        uiFontFamily: String?,
        backgroundMode: String?,
        appEmblemStyle: String?,
        wallpaperUri: String?,
        wallpaperDim: Float?,
        highContrast: Boolean?,
        language: String?,
        ttsVolume: Float?,
        ttsPitch: Float?,
        ttsRate: Float?,
        ttsLocaleTag: String?
    ) -> Unit,
    onUpdateAccount: (String, String, String, String, Boolean) -> Unit,
    onExportBackup: (Uri) -> Unit,
    onImportBackup: (Uri) -> Unit,
    onClearEventHistory: () -> Unit
) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current

    var email by remember(settings.devAccountEmail) { mutableStateOf(settings.devAccountEmail) }
    var alias by remember(settings.devAlias) { mutableStateOf(settings.devAlias) }
    var rank by remember(settings.devRank) { mutableStateOf(settings.devRank) }
    var folio by remember(settings.devFolio) { mutableStateOf(settings.devFolio) }
    var cloudSync by remember(settings.cloudSyncAuthorized) { mutableStateOf(settings.cloudSyncAuthorized) }

    var hexPrimary by remember(settings.primaryHex) { mutableStateOf(settings.primaryHex) }
    var hexSecondary by remember(settings.secondaryHex) { mutableStateOf(settings.secondaryHex) }
    var hexAccent by remember(settings.accentHex) { mutableStateOf(settings.accentHex) }
    var hexBg by remember(settings.backgroundHex) { mutableStateOf(settings.backgroundHex) }
    var hexSurface by remember(settings.surfaceHex) { mutableStateOf(settings.surfaceHex) }
    var hexCard by remember(settings.cardHex) { mutableStateOf(settings.cardHex) }
    var hexBorder by remember(settings.borderHex) { mutableStateOf(settings.borderHex) }
    var hexText by remember(settings.textHex) { mutableStateOf(settings.textHex) }
    var hexTextSec by remember(settings.textSecondaryHex) { mutableStateOf(settings.textSecondaryHex) }

    var historySearch by remember { mutableStateOf("") }
    val filteredEvents = remember(eventHistory, historySearch) {
        if (historySearch.isBlank()) eventHistory else eventHistory.filter {
            it.title.contains(historySearch, ignoreCase = true) ||
                it.category.contains(historySearch, ignoreCase = true) ||
                it.detail.contains(historySearch, ignoreCase = true)
        }
    }

    var ttsReady by remember { mutableStateOf(false) }
    val tts = remember(context) {
        var engine: TextToSpeech? = null
        engine = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                ttsReady = true
            }
        }
        engine
    }
    DisposableEffect(tts) {
        onDispose {
            tts.stop()
            tts.shutdown()
        }
    }

    val wallpaperPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onUpdateAppearance(null, null, null, null, null, "Galería", null, uri.toString(), null, null, null, null, null, null, null)
        }
    }

    val backupExporter = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> if (uri != null) onExportBackup(uri) }

    val backupImporter = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) onImportBackup(uri) }

    LazyColumn(
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            StudioSectionCard(title = "6.1 · Motor de Temas Metálicos y Variables Cromáticas") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        StudioCatalog.metallicThemes.forEach { preset ->
                            FilterChip(
                                selected = settings.themePreset == preset.id,
                                onClick = { onApplyPreset(preset) },
                                label = { Text(preset.title) },
                                leadingIcon = { Icon(Icons.Rounded.Palette, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(value = hexPrimary, onValueChange = { hexPrimary = it }, label = { Text("Primario") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = hexSecondary, onValueChange = { hexSecondary = it }, label = { Text("Secundario") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = hexAccent, onValueChange = { hexAccent = it }, label = { Text("Acento") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(value = hexBg, onValueChange = { hexBg = it }, label = { Text("Fondo") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = hexSurface, onValueChange = { hexSurface = it }, label = { Text("Superficie") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = hexCard, onValueChange = { hexCard = it }, label = { Text("Tarjeta") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(value = hexBorder, onValueChange = { hexBorder = it }, label = { Text("Borde") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = hexText, onValueChange = { hexText = it }, label = { Text("Texto") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = hexTextSec, onValueChange = { hexTextSec = it }, label = { Text("Txt Sec") }, singleLine = true, modifier = Modifier.weight(1f))
                    }

                    Button(
                        onClick = { onApplyCustomHex(hexPrimary, hexSecondary, hexAccent, hexBg, hexSurface, hexCard, hexBorder, hexText, hexTextSec) },
                        colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = InfinityOnGold),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text("Aplicar Variables en Toda la App", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        item {
            StudioSectionCard(title = "6.2 · Fondo, Emblema, Esquinas y Transparencia") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Estilo de Fondo", style = MaterialTheme.typography.labelMedium, color = cs.onSurface)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Sólido", "Degradado Metálico", "Galería").forEach { mode ->
                            FilterChip(
                                selected = settings.backgroundMode == mode,
                                onClick = {
                                    onUpdateAppearance(null, null, null, null, null, mode, null, null, null, null, null, null, null, null, null)
                                },
                                label = { Text(mode) }
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { wallpaperPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                            border = BorderStroke(tokens.borderWidth, cs.primary),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Icon(Icons.Rounded.Image, contentDescription = null, tint = cs.primary, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Galería Photo Picker", color = cs.primary)
                        }
                        if (settings.wallpaperUri.isNotBlank()) {
                            OutlinedButton(
                                onClick = { onUpdateAppearance(null, null, null, null, null, "Degradado Metálico", null, "", null, null, null, null, null, null, null) },
                                border = BorderStroke(tokens.borderWidth, InfinityErrorRed),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text("Quitar", color = InfinityErrorRed)
                            }
                        }
                    }

                    Text("Emblema Alternativo de Identidad", style = MaterialTheme.typography.labelMedium, color = cs.onSurface)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Oro Imperial", "Plata Titanio", "Escudo Cyber", "Obsidiana").forEach { emb ->
                            FilterChip(
                                selected = settings.appEmblemStyle == emb,
                                onClick = { onUpdateAppearance(null, null, null, null, null, null, emb, null, null, null, null, null, null, null, null) },
                                label = { Text(emb) }
                            )
                        }
                    }

                    Text("Opacidad Tarjetas: ${String.format("%.2f", settings.glassAlpha)} · Atenuación Fondo: ${String.format("%.2f", settings.wallpaperDimAlpha)}", style = MaterialTheme.typography.labelMedium, color = cs.onSurface)
                    Slider(value = settings.glassAlpha, onValueChange = { onUpdateAppearance(it, null, null, null, null, null, null, null, null, null, null, null, null, null, null) }, valueRange = 0.55f..1.0f)
                    Slider(value = settings.wallpaperDimAlpha, onValueChange = { onUpdateAppearance(null, null, null, null, null, null, null, null, it, null, null, null, null, null, null) }, valueRange = 0.2f..0.95f)

                    Text("Radio Esquinas: ${settings.cornerRadiusDp.toInt()} dp · Borde: ${String.format("%.1f", settings.borderThicknessDp)} dp", style = MaterialTheme.typography.labelMedium, color = cs.onSurface)
                    Slider(value = settings.cornerRadiusDp, onValueChange = { onUpdateAppearance(null, null, it, null, null, null, null, null, null, null, null, null, null, null, null) }, valueRange = 4f..28f)
                    Slider(value = settings.borderThicknessDp, onValueChange = { onUpdateAppearance(null, null, null, it, null, null, null, null, null, null, null, null, null, null, null) }, valueRange = 0.5f..3.0f)
                }
            }
        }

        item {
            StudioSectionCard(title = "6.3 · Tipografía Universal y Síntesis de Voz (TTS)") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Familia Tipográfica Principal", style = MaterialTheme.typography.labelMedium, color = cs.onSurface)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Grotesk", "Sans", "Mono").forEach { fam ->
                            FilterChip(
                                selected = settings.uiFontFamily == fam,
                                onClick = { onUpdateAppearance(null, null, null, null, fam, null, null, null, null, null, null, null, null, null, null) },
                                label = { Text(fam) }
                            )
                        }
                    }

                    Text("Escala Tipográfica: ${String.format("%.2f", settings.fontScale)}x", style = MaterialTheme.typography.labelMedium, color = cs.onSurface)
                    Slider(value = settings.fontScale, onValueChange = { onUpdateAppearance(null, it, null, null, null, null, null, null, null, null, null, null, null, null, null) }, valueRange = 0.85f..1.35f)

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Alto Contraste de Lectura", style = MaterialTheme.typography.bodySmall, color = cs.onSurface)
                        Switch(
                            checked = settings.highContrastBoost,
                            onCheckedChange = { onUpdateAppearance(null, null, null, null, null, null, null, null, null, it, null, null, null, null, null) }
                        )
                    }

                    Text("Voz TTS e Idioma", style = MaterialTheme.typography.labelMedium, color = cs.primary)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("es-MX", "es-ES", "en-US").forEach { loc ->
                            FilterChip(
                                selected = settings.ttsLocaleTag == loc,
                                onClick = { onUpdateAppearance(null, null, null, null, null, null, null, null, null, null, loc.uppercase(), null, null, null, loc) },
                                label = { Text(loc) }
                            )
                        }
                    }
                    Text("Tono: ${String.format("%.2f", settings.ttsPitch)} · Velocidad: ${String.format("%.2f", settings.ttsRate)} · Vol: ${String.format("%.2f", settings.ttsVolume)}", style = MaterialTheme.typography.labelMedium, color = cs.onSurface)
                    Slider(value = settings.ttsPitch, onValueChange = { onUpdateAppearance(null, null, null, null, null, null, null, null, null, null, null, null, it, null, null) }, valueRange = 0.6f..1.6f)
                    Slider(value = settings.ttsRate, onValueChange = { onUpdateAppearance(null, null, null, null, null, null, null, null, null, null, null, null, null, it, null) }, valueRange = 0.6f..1.8f)
                    Slider(value = settings.ttsVolume, onValueChange = { onUpdateAppearance(null, null, null, null, null, null, null, null, null, null, null, it, null, null, null) }, valueRange = 0.2f..1.0f)

                    OutlinedButton(
                        onClick = {
                            if (ttsReady) {
                                tts.language = Locale.forLanguageTag(settings.ttsLocaleTag)
                                tts.setPitch(settings.ttsPitch)
                                tts.setSpeechRate(settings.ttsRate)
                                val params = android.os.Bundle().apply {
                                    putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, settings.ttsVolume)
                                }
                                tts.speak("Infinity Studio listo en proceso, cero puertos locales.", TextToSpeech.QUEUE_FLUSH, params, "studio_test_tts")
                            }
                        },
                        border = BorderStroke(tokens.borderWidth, cs.primary),
                        modifier = Modifier.fillMaxWidth().height(46.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = null, tint = cs.primary)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Probar Voz TTS Ahora", color = cs.primary)
                    }
                }
            }
        }

        item {
            StudioSectionCard(title = "6.4 · Cuenta, Respaldos JSON y Eventos en Room") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Badge, contentDescription = null, tint = cs.primary)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Credencial Local del Arquitecto", style = MaterialTheme.typography.labelLarge, color = cs.primary)
                    }
                    OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Correo") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = alias, onValueChange = { alias = it }, label = { Text("Alias / Firma") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = rank, onValueChange = { rank = it }, label = { Text("Rango") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = folio, onValueChange = { folio = it }, label = { Text("Folio") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Sincronización Cloud Opcional Autorizada", style = MaterialTheme.typography.bodySmall, color = cs.onSurface)
                        Switch(checked = cloudSync, onCheckedChange = { cloudSync = it })
                    }
                    Button(
                        onClick = { onUpdateAccount(email, alias, rank, folio, cloudSync) },
                        colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = InfinityOnGold),
                        modifier = Modifier.fillMaxWidth().height(46.dp)
                    ) {
                        Text("Guardar Credencial y Folio", fontWeight = FontWeight.Bold)
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { backupExporter.launch("infinity_studio_backup.json") },
                            border = BorderStroke(tokens.borderWidth, cs.primary),
                            modifier = Modifier.weight(1f).height(46.dp)
                        ) {
                            Icon(Icons.Rounded.Backup, contentDescription = null, tint = cs.primary, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Exportar Config", color = cs.primary)
                        }
                        OutlinedButton(
                            onClick = { backupImporter.launch(arrayOf("application/json", "*/*")) },
                            border = BorderStroke(tokens.borderWidth, cs.primary),
                            modifier = Modifier.weight(1f).height(46.dp)
                        ) {
                            Icon(Icons.Rounded.Restore, contentDescription = null, tint = cs.primary, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Restaurar Config", color = cs.primary)
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.History, contentDescription = null, tint = cs.primary, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Historial de Eventos Room (${filteredEvents.size})", style = MaterialTheme.typography.labelLarge, color = cs.onSurface)
                        }
                        TextButton(onClick = onClearEventHistory) { Text("Vaciar", color = InfinityErrorRed) }
                    }
                    OutlinedTextField(
                        value = historySearch,
                        onValueChange = { historySearch = it },
                        label = { Text("Buscar en generaciones, compilaciones o MCP") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    filteredEvents.take(15).forEach { ev ->
                        Surface(
                            color = cs.background,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, tokens.borderColor),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(8.dp)) {
                                Text("[${ev.category}] ${ev.title}", style = MaterialTheme.typography.labelMedium, color = cs.primary)
                                Text(ev.detail, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudioNetworkShieldsTab(
    settings: InfinitySettings,
    onToggleOffline: (Boolean) -> Unit,
    onUpdateNetworkAndShield: (String?, String?, String?, String?, Boolean?) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val context = LocalContext.current
    val envObserver = remember(context) { InfinityEnvironmentObserver.getInstance(context) }
    val liveNet by envObserver.networkEnv.collectAsStateWithLifecycle()

    LazyColumn(
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Surface(
                color = if (settings.isOfflineMode) InfinityWarningAmber.copy(alpha = 0.16f) else InfinityOnlineGreen.copy(alpha = 0.14f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, if (settings.isOfflineMode) InfinityWarningAmber else InfinityOnlineGreen),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(12.dp)) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = if (settings.isOfflineMode) InfinityWarningAmber else InfinityOnlineGreen)
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            if (settings.isOfflineMode) "Aislamiento OFFLINE Activo" else "Modo ONLINE Controlado Activo",
                            style = MaterialTheme.typography.labelLarge,
                            color = cs.onSurface
                        )
                        Text(
                            if (settings.isOfflineMode) "Configuraciones de red en espera hasta activar modo Online." else "DNS privado, VPN y 8 escudos protegiendo tráfico saliente.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = !settings.isOfflineMode, onCheckedChange = { onToggleOffline(!it) })
                }
            }
        }

        item {
            StudioSectionCard(title = "Estado OS en Tiempo Real (Adaptación VPN / DNS)") {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Transporte: ${liveNet.transportLabel} (${liveNet.interfaceName.ifBlank { "auto" }}) · ${liveNet.linkSpeedMbps} Mbps",
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                        color = cs.onSurface
                    )
                    Text(
                        text = "VPN OS: ${if (liveNet.isVpnActive) "ACTIVA (TRANSPORT_VPN)" else "Inactiva"} · DNS Privado OS: ${if (liveNet.isPrivateDnsActive) liveNet.privateDnsServer.ifBlank { "Activo" } else "Estándar"}",
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                        color = if (liveNet.isVpnActive) InfinityOnlineGreen else cs.onSurfaceVariant
                    )
                    Text(
                        text = "Servidores DNS: ${if (liveNet.dnsServers.isEmpty()) "Ninguno" else liveNet.dnsServers.joinToString(", ")} · Evento: ${liveNet.lastEventNote}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedButton(onClick = {
                        envObserver.flushJvmDnsCacheSafely()
                        envObserver.refreshSnapshot("Sincronizado desde Studio")
                    }) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Resincronizar DNS y VPN")
                    }
                }
            }
        }

        item {
            StudioSectionCard(title = "4.4 · APN, VPN Local y DNS Privado (DoT/DoH)") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Perfil APN", style = MaterialTheme.typography.labelMedium, color = cs.onSurface)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Estándar IPv4/IPv6", "Privado Cero-Log", "IPv6 Estricto").forEach { apn ->
                            FilterChip(
                                selected = settings.apnProfile == apn,
                                enabled = !settings.isOfflineMode,
                                onClick = { onUpdateNetworkAndShield(apn, null, null, null, null) },
                                label = { Text(apn) }
                            )
                        }
                    }

                    Text("Protocolo VPN Local", style = MaterialTheme.typography.labelMedium, color = cs.onSurface)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("WireGuard", "OpenVPN", "IKEv2").forEach { vpn ->
                            FilterChip(
                                selected = settings.vpnProtocol == vpn,
                                enabled = !settings.isOfflineMode,
                                onClick = { onUpdateNetworkAndShield(null, vpn, null, null, null) },
                                label = { Text(vpn) }
                            )
                        }
                    }

                    Text("DNS Privado Encriptado", style = MaterialTheme.typography.labelMedium, color = cs.onSurface)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("DoT (dns.google)", "DoH (Cloudflare 1.1.1.1)", "Quad9 Anti-Malware").forEach { dns ->
                            FilterChip(
                                selected = settings.privateDnsMode == dns,
                                enabled = !settings.isOfflineMode,
                                onClick = { onUpdateNetworkAndShield(null, null, dns, null, null) },
                                label = { Text(dns) }
                            )
                        }
                    }
                }
            }
        }

        item {
            StudioSectionCard(title = "8 Escudos de Hardware, Buses e Interfaces") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ShieldToggleRow("BLE Anti-Track (Rotación MAC / Bloqueo Beacons)", settings.shieldBleAntiTrack) {
                        onUpdateNetworkAndShield(null, null, null, "ble", it)
                    }
                    ShieldToggleRow("NFC Anti-Skimming (Bloqueo pasivo NFC)", settings.shieldNfcAntiSkim) {
                        onUpdateNetworkAndShield(null, null, null, "nfc", it)
                    }
                    ShieldToggleRow("Quick Share Stealth (Modo oculto)", settings.shieldQuickShare) {
                        onUpdateNetworkAndShield(null, null, null, "quickshare", it)
                    }
                    ShieldToggleRow("Wi-Fi Anti-ARP Spoofing & Deauth Guard", settings.shieldWifiArp) {
                        onUpdateNetworkAndShield(null, null, null, "wifi", it)
                    }
                    ShieldToggleRow("Baseband & Anti-IMSI Catcher 2G/Downgrade", settings.shieldBaseband) {
                        onUpdateNetworkAndShield(null, null, null, "baseband", it)
                    }
                    ShieldToggleRow("ADB Guard (Bloqueo depuración USB no fiable)", settings.shieldAdbGuard) {
                        onUpdateNetworkAndShield(null, null, null, "adb", it)
                    }
                    ShieldToggleRow("Anti-BadUSB (Bloqueo HID no autorizados)", settings.shieldAntiBadUsb) {
                        onUpdateNetworkAndShield(null, null, null, "badusb", it)
                    }
                    ShieldToggleRow("WebRTC IP Leak Shield", settings.shieldWebRtcLeak) {
                        onUpdateNetworkAndShield(null, null, null, "webrtc", it)
                    }
                }
            }
        }
    }
}

@Composable
private fun ShieldToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Icon(
                Icons.Rounded.Shield,
                contentDescription = null,
                tint = if (checked) InfinityOnlineGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(label, style = MaterialTheme.typography.bodySmall, color = cs.onSurface)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedThumbColor = InfinityOnGold, checkedTrackColor = cs.primary)
        )
    }
}
