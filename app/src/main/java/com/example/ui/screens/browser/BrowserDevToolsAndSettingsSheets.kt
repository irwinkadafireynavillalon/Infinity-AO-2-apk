package com.example.ui.screens.browser

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.BrowserSitePermissionEntity
import com.example.data.local.InfinitySettings
import com.example.domain.model.BrowserAdBlockLevel
import com.example.domain.model.BrowserConsoleLogEntry
import com.example.domain.model.BrowserNetworkLogEntry
import com.example.domain.model.BrowserSearchEngine
import com.example.domain.model.BrowserStorageEntry
import com.example.domain.model.BrowserTabState
import com.example.domain.model.BrowserUserAgentPreset
import com.example.ui.theme.InfinityOnlineGreen
import com.example.ui.theme.LocalInfinityTokens
import com.example.ui.theme.MonoFontFamily

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BrowserDevToolsSheet(
    tab: BrowserTabState,
    settings: InfinitySettings,
    networkLogs: List<BrowserNetworkLogEntry>,
    consoleLogs: List<BrowserConsoleLogEntry>,
    storageEntries: List<BrowserStorageEntry>,
    onEvalJs: (String) -> Unit,
    onRefreshStorageAndDom: () -> Unit,
    onUpdateUserAgent: (String, String) -> Unit,
    onSaveOfflineHtml: (String, String) -> Unit,
    onAnalyzeWithInfinity: (String) -> Unit,
    onOpenInTerminal: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var domSearch by remember { mutableStateOf("") }
    var jsInput by remember { mutableStateOf("document.title") }
    var customUa by remember(settings.browserCustomUserAgent) { mutableStateOf(settings.browserCustomUserAgent) }
    var onlyBlocked by remember { mutableStateOf(false) }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = cs.surface, contentColor = cs.onSurface) {
        Column(modifier = Modifier.fillMaxWidth().fillMaxHeight(0.86f).navigationBarsPadding().padding(horizontal = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Text("DevTools En-Dispositivo", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = cs.primary)
                OutlinedButton(onClick = onRefreshStorageAndDom, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                    Text("Refrescar", style = MaterialTheme.typography.labelSmall)
                }
            }
            ScrollableTabRow(selectedTabIndex = selectedTab, containerColor = tokens.cardColor, contentColor = cs.primary, edgePadding = 4.dp) {
                listOf("DOM / HTML", "Consola JS", "Red (${networkLogs.size})", "Cookies / UA").forEachIndexed { idx, lbl ->
                    Tab(selected = selectedTab == idx, onClick = { selectedTab = idx }, text = { Text(lbl, style = MaterialTheme.typography.labelMedium) })
                }
            }
            Spacer(modifier = Modifier.height(8.dp))

            when (selectedTab) {
                0 -> {
                    val filteredLines = remember(tab.domHtmlSource, domSearch) {
                        val lines = tab.domHtmlSource.lines()
                        if (domSearch.isBlank()) lines.take(120) else lines.filter { it.contains(domSearch, true) }.take(120)
                    }
                    OutlinedTextField(value = domSearch, onValueChange = { domSearch = it }, label = { Text("Buscar etiqueta o texto en DOM...") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 8.dp)) {
                        Button(
                            onClick = { onAnalyzeWithInfinity("Analiza esta página web (${tab.url}):\nTítulo: ${tab.title}\nExtracto:\n${tab.pageTextPreview.take(1400)}"); onDismiss() },
                            colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Analizar IA", style = MaterialTheme.typography.labelSmall)
                        }
                        OutlinedButton(onClick = { onSaveOfflineHtml(tab.title, tab.domHtmlSource) }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Guardar HTML", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    Surface(color = cs.background, shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, tokens.borderColor), modifier = Modifier.weight(1f).fillMaxWidth()) {
                        LazyColumn(modifier = Modifier.padding(8.dp).horizontalScroll(rememberScrollState())) {
                            items(filteredLines) { line ->
                                Text(line, style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily), color = cs.onBackground)
                            }
                        }
                    }
                }
                1 -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(value = jsInput, onValueChange = { jsInput = it }, label = { Text("Evaluar JavaScript...") }, singleLine = true, modifier = Modifier.weight(1f))
                        Button(onClick = { onEvalJs(jsInput) }, colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary)) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = "Ejecutar JS")
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                        items(consoleLogs, key = { it.id }) { log ->
                            Surface(color = tokens.cardColor, shape = RoundedCornerShape(8.dp), border = BorderStroke(1.dp, tokens.borderColor), modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(8.dp)) {
                                    Text("[${log.level}] ${log.source}", style = MaterialTheme.typography.labelSmall, color = if (log.level.contains("ERROR", true)) cs.error else cs.primary)
                                    Text(log.message, style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily), color = cs.onSurface)
                                }
                            }
                        }
                    }
                }
                2 -> {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Ads bloqueados: ${tab.blockedAdsCount} · Trackers: ${tab.blockedTrackersCount}", style = MaterialTheme.typography.labelMedium, color = cs.primary)
                        FilterChip(selected = onlyBlocked, onClick = { onlyBlocked = !onlyBlocked }, label = { Text("Solo bloqueados") })
                    }
                    val shown = remember(networkLogs, onlyBlocked) { if (onlyBlocked) networkLogs.filter { it.blocked } else networkLogs }
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                        items(shown, key = { it.id }) { req ->
                            Surface(color = tokens.cardColor, shape = RoundedCornerShape(8.dp), border = BorderStroke(1.dp, if (req.blocked) cs.error.copy(alpha = 0.5f) else tokens.borderColor), modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(8.dp)) {
                                    Text("${req.method} · ${req.statusNote}", style = MaterialTheme.typography.labelSmall, color = if (req.blocked) cs.error else InfinityOnlineGreen)
                                    Text(req.url, style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily), color = cs.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
                3 -> {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
                        item {
                            OutlinedButton(onClick = { onOpenInTerminal(tab.url); onDismiss() }, modifier = Modifier.fillMaxWidth()) {
                                Icon(Icons.Rounded.Terminal, contentDescription = null, tint = cs.primary)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Abrir Terminal con \$CURRENT_URL")
                            }
                        }
                        item {
                            Text("User-Agent Activo", style = MaterialTheme.typography.titleSmall, color = cs.primary)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                BrowserUserAgentPreset.entries.forEach { preset ->
                                    FilterChip(
                                        selected = settings.browserUserAgentPreset == preset.name,
                                        onClick = { onUpdateUserAgent(preset.name, customUa) },
                                        label = { Text(preset.label, style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }
                            OutlinedTextField(value = customUa, onValueChange = { customUa = it }, label = { Text("User-Agent personalizado") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            Button(onClick = { onUpdateUserAgent("CUSTOM", customUa) }, colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary), modifier = Modifier.padding(top = 4.dp)) {
                                Text("Aplicar UA personalizado")
                            }
                        }
                        item { HorizontalDivider(color = tokens.borderColor) }
                        items(storageEntries) { entry ->
                            Surface(color = tokens.cardColor, shape = RoundedCornerShape(8.dp), border = BorderStroke(1.dp, tokens.borderColor), modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(8.dp)) {
                                    Text("${entry.storeType} · ${entry.key}", style = MaterialTheme.typography.labelSmall, color = cs.primary)
                                    Text(entry.value, style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily), color = cs.onSurface, maxLines = 3, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BrowserSettingsSheet(
    settings: InfinitySettings,
    currentHost: String,
    sitePermissions: List<BrowserSitePermissionEntity>,
    onUpdateSettings: (
        searchEngine: String?, customSearchUrl: String?, homeMode: String?, customHomeUrl: String?,
        addressBarBottom: Boolean?, adBlockLevel: String?, customRules: String?, whitelistDomains: String?,
        httpsOnly: Boolean?, darkReader: Boolean?, antiFingerprint: Boolean?, textZoomPct: Int?,
        forceZoom: Boolean?, maxThreads: Int?, wifiOnlyDl: Boolean?, autoSha256: Boolean?,
        clearOnExit: Boolean?, biometricIncognito: Boolean?, uaPreset: String?, customUa: String?,
        dohProvider: String?, dataSaver: Boolean?, diskCacheMb: Int?
    ) -> Unit,
    onUpsertSitePermission: (BrowserSitePermissionEntity) -> Unit,
    onClearSelective: (Boolean, Boolean, Boolean, Boolean) -> Unit,
    onExportBackup: (Uri) -> Unit,
    onImportBackup: (Uri) -> Unit,
    onResetDefaults: () -> Unit,
    onDismiss: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current
    var customSearch by remember(settings.browserCustomSearchUrl) { mutableStateOf(settings.browserCustomSearchUrl) }
    var customHome by remember(settings.browserCustomHomeUrl) { mutableStateOf(settings.browserCustomHomeUrl) }
    var customRules by remember(settings.browserCustomFilterRules) { mutableStateOf(settings.browserCustomFilterRules) }
    var whitelist by remember(settings.browserWhitelistDomains) { mutableStateOf(settings.browserWhitelistDomains) }
    var zoomFloat by remember(settings.browserTextZoomPct) { mutableFloatStateOf(settings.browserTextZoomPct.toFloat()) }
    var threadsFloat by remember(settings.browserMaxThreads) { mutableFloatStateOf(settings.browserMaxThreads.toFloat()) }
    var clearHist by remember { mutableStateOf(true) }
    var clearCookies by remember { mutableStateOf(true) }
    var clearCache by remember { mutableStateOf(true) }
    var clearPerms by remember { mutableStateOf(false) }

    val activeSitePerm = remember(sitePermissions, currentHost) {
        sitePermissions.firstOrNull { it.domain == currentHost }
            ?: BrowserSitePermissionEntity(domain = currentHost.ifBlank { "sitio.actual" }, updatedAt = 0L)
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) onExportBackup(uri)
    }
    val importBackupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onImportBackup(uri)
    }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = cs.surface, contentColor = cs.onSurface) {
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
            modifier = Modifier.fillMaxWidth().fillMaxHeight(0.88f).navigationBarsPadding()
        ) {
            item {
                Text("Ajustes del Navegador Portal Web", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = cs.primary)
            }

            item {
                Text("Motor de Búsqueda y Página de Inicio", style = MaterialTheme.typography.titleSmall, color = cs.primary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BrowserSearchEngine.entries.forEach { eng ->
                        FilterChip(
                            selected = settings.browserSearchEngine == eng.name,
                            onClick = { onUpdateSettings(eng.name, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null) },
                            label = { Text(eng.label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                if (settings.browserSearchEngine == BrowserSearchEngine.CUSTOM.name) {
                    OutlinedTextField(value = customSearch, onValueChange = { customSearch = it }, label = { Text("URL búsqueda (%s)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Button(onClick = { onUpdateSettings(null, customSearch, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null) }) { Text("Guardar buscador") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("MARCADORES", "BLANCO", "URL").forEach { m ->
                        FilterChip(selected = settings.browserHomeMode == m, onClick = { onUpdateSettings(null, null, m, customHome, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null) }, label = { Text(m) })
                    }
                }
            }

            item {
                HorizontalDivider(color = tokens.borderColor)
                SettingToggleRow("Barra de direcciones abajo (ergonómica)", settings.browserAddressBarBottom) {
                    onUpdateSettings(null, null, null, null, it, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null)
                }
                SettingToggleRow("Dark Reader adaptativo", settings.browserDarkReader) {
                    onUpdateSettings(null, null, null, null, null, null, null, null, null, it, null, null, null, null, null, null, null, null, null, null, null, null, null)
                }
                SettingToggleRow("HTTPS-Only automático", settings.browserHttpsOnly) {
                    onUpdateSettings(null, null, null, null, null, null, null, null, it, null, null, null, null, null, null, null, null, null, null, null, null, null, null)
                }
                SettingToggleRow("Escudo Anti-Fingerprinting / WebRTC", settings.browserAntiFingerprint) {
                    onUpdateSettings(null, null, null, null, null, null, null, null, null, null, it, null, null, null, null, null, null, null, null, null, null, null, null)
                }
                SettingToggleRow("Forzar zoom táctil (pinch-to-zoom)", settings.browserForceZoom) {
                    onUpdateSettings(null, null, null, null, null, null, null, null, null, null, null, null, it, null, null, null, null, null, null, null, null, null, null)
                }
                SettingToggleRow("Ahorro de datos (pausar carga auto de imágenes)", settings.browserDataSaver) {
                    onUpdateSettings(null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, it, null)
                }
                SettingToggleRow("Borrar datos al salir", settings.browserClearOnExit) {
                    onUpdateSettings(null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, it, null, null, null, null, null, null)
                }
                SettingToggleRow("Bloqueo biométrico/PIN para Incógnito", settings.browserBiometricIncognito) {
                    onUpdateSettings(null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, it, null, null, null, null, null)
                }
            }

            item {
                HorizontalDivider(color = tokens.borderColor)
                Text("Bloqueador AdBlock & Anti-Rastreo", style = MaterialTheme.typography.titleSmall, color = cs.primary)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BrowserAdBlockLevel.entries.forEach { lvl ->
                        FilterChip(
                            selected = settings.browserAdBlockLevel == lvl.name,
                            onClick = { onUpdateSettings(null, null, null, null, null, lvl.name, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null) },
                            label = { Text(lvl.label) }
                        )
                    }
                }
                OutlinedTextField(value = customRules, onValueChange = { customRules = it }, label = { Text("Reglas personalizadas (1 por línea)") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = whitelist, onValueChange = { whitelist = it }, label = { Text("Lista blanca de dominios") }, modifier = Modifier.fillMaxWidth())
                Button(onClick = { onUpdateSettings(null, null, null, null, null, null, customRules, whitelist, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null) }, modifier = Modifier.padding(top = 4.dp)) {
                    Text("Guardar reglas y lista blanca")
                }
            }

            item {
                HorizontalDivider(color = tokens.borderColor)
                Text("Zoom de texto (${zoomFloat.toInt()}%) y Descargas (${threadsFloat.toInt()} hilos)", style = MaterialTheme.typography.titleSmall, color = cs.primary)
                Slider(value = zoomFloat, onValueChange = { zoomFloat = it }, onValueChangeFinished = {
                    onUpdateSettings(null, null, null, null, null, null, null, null, null, null, null, zoomFloat.toInt(), null, null, null, null, null, null, null, null, null, null, null)
                }, valueRange = 50f..200f)
                Slider(value = threadsFloat, onValueChange = { threadsFloat = it }, onValueChangeFinished = {
                    onUpdateSettings(null, null, null, null, null, null, null, null, null, null, null, null, null, threadsFloat.toInt(), null, null, null, null, null, null, null, null, null)
                }, valueRange = 1f..16f, steps = 14)
                SettingToggleRow("Descargar solo con Wi-Fi", settings.browserWifiOnlyDownloads) {
                    onUpdateSettings(null, null, null, null, null, null, null, null, null, null, null, null, null, null, it, null, null, null, null, null, null, null, null)
                }
                SettingToggleRow("Verificación SHA-256/MD5/SHA-1 automática", settings.browserAutoVerifySha256) {
                    onUpdateSettings(null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, it, null, null, null, null, null, null, null)
                }
            }

            if (currentHost.isNotBlank()) {
                item {
                    HorizontalDivider(color = tokens.borderColor)
                    Text("Permisos por Sitio: $currentHost", style = MaterialTheme.typography.titleSmall, color = cs.primary)
                    SettingToggleRow("JavaScript habilitado", activeSitePerm.jsEnabled) { onUpsertSitePermission(activeSitePerm.copy(jsEnabled = it)) }
                    SettingToggleRow("Cookies permitidas", activeSitePerm.cookiesEnabled) { onUpsertSitePermission(activeSitePerm.copy(cookiesEnabled = it)) }
                    SettingToggleRow("Ubicación GPS", activeSitePerm.locationAllowed) { onUpsertSitePermission(activeSitePerm.copy(locationAllowed = it)) }
                    SettingToggleRow("Cámara y Micrófono", activeSitePerm.cameraAllowed) { onUpsertSitePermission(activeSitePerm.copy(cameraAllowed = it, micAllowed = it)) }
                    SettingToggleRow("Ventanas emergentes (Popups)", activeSitePerm.popupAllowed) { onUpsertSitePermission(activeSitePerm.copy(popupAllowed = it)) }
                }
            }

            item {
                HorizontalDivider(color = tokens.borderColor)
                Text("Borrado Selectivo y Respaldo", style = MaterialTheme.typography.titleSmall, color = cs.primary)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = clearHist, onCheckedChange = { clearHist = it }); Text("Historial", style = MaterialTheme.typography.bodySmall)
                    Checkbox(checked = clearCookies, onCheckedChange = { clearCookies = it }); Text("Cookies", style = MaterialTheme.typography.bodySmall)
                    Checkbox(checked = clearCache, onCheckedChange = { clearCache = it }); Text("Caché", style = MaterialTheme.typography.bodySmall)
                    Checkbox(checked = clearPerms, onCheckedChange = { clearPerms = it }); Text("Sitios", style = MaterialTheme.typography.bodySmall)
                }
                OutlinedButton(onClick = { onClearSelective(clearHist, clearCookies, clearCache, clearPerms) }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Rounded.DeleteSweep, contentDescription = null, tint = cs.error)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Borrar datos seleccionados")
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
                    OutlinedButton(onClick = { exportBackupLauncher.launch("infinity_browser_backup.json") }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Exportar JSON", style = MaterialTheme.typography.labelSmall)
                    }
                    OutlinedButton(onClick = { importBackupLauncher.launch(arrayOf("application/json")) }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Importar JSON", style = MaterialTheme.typography.labelSmall)
                    }
                }
                OutlinedButton(onClick = onResetDefaults, modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
                    Icon(Icons.Rounded.RestartAlt, contentDescription = null, tint = cs.primary)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Restablecer ajustes de fábrica")
                }
            }
        }
    }
}

@Composable
private fun SettingToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = cs.onSurface, modifier = Modifier.weight(1f).padding(end = 8.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
