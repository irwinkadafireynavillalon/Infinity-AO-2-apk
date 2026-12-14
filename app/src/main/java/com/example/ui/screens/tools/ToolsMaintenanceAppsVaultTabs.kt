package com.example.ui.screens.tools

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Dialpad
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderSpecial
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.example.data.local.AppAutomationRuleEntity
import com.example.data.local.WorkshopServiceLogEntity
import com.example.data.local.WorkshopVaultItemEntity
import com.example.domain.model.HeuristicDiagnosisResult
import com.example.domain.model.InstalledAppEntry
import com.example.domain.model.StudioCatalog
import com.example.domain.model.ToolsCatalog
import com.example.ui.theme.InfinityErrorRed
import com.example.ui.theme.InfinityOnlineGreen
import com.example.ui.theme.LocalInfinityTokens
import com.example.ui.theme.MonoFontFamily

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ToolsMaintenanceAndScriptsTab(
    heuristicDiagnosis: HeuristicDiagnosisResult?,
    scriptOutput: String,
    onEvaluateSymptom: (String) -> Unit,
    onPurgeMemory: () -> Unit,
    onRunScript: (String, String) -> Unit,
    onRunPipeline: (String, String, List<String>, Boolean) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current
    var symptomInput by remember { mutableStateOf("") }
    var scriptName by remember { mutableStateOf("diagnostico_taller.sh") }
    var scriptBody by remember {
        mutableStateOf("#!/system/bin/sh\necho \"[Infinity] Verificando integridad de scripts...\"\necho \"[Heurística] Sensores y caché OK\"")
    }

    LazyColumn(
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            ToolsSectionCard(title = "Mantenimiento en Proceso, SafeMode, Blocker & Bootloader", icon = Icons.Rounded.CleaningServices) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Button(
                        onClick = onPurgeMemory,
                        colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary)
                    ) { Text("Purgar RAM + Whitelist") }
                    OutlinedButton(
                        onClick = {
                            onRunPipeline(
                                "SafeMode Manager (Aislamiento Apps)",
                                "SafeMode Controller",
                                listOf("Verificar paquetes recientes", "Habilitar arranque Safe Mode / disable-user", "Reiniciar entorno"),
                                false
                            )
                        }
                    ) { Text("SafeMode Manager") }
                    OutlinedButton(
                        onClick = {
                            onRunPipeline(
                                "Bootloader OEM Unlock (Fastboot)",
                                "Fastboot OEM",
                                listOf("Verificar flag OEM Unlocking", "Ejecutar fastboot flashing unlock", "Advertir reseteo userdata"),
                                true
                            )
                        }
                    ) {
                        Icon(Icons.Rounded.LockOpen, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Bootloader Unlock")
                    }
                    OutlinedButton(
                        onClick = {
                            onRunPipeline(
                                "Auto-Reparación de Scripts y Cachés",
                                "Autonomous Self-Repair",
                                listOf("Validar permisos chmod +x en motor_central/taller", "Limpiar cachés desalineadas", "Registrar auditoría"),
                                false
                            )
                        }
                    ) { Text("Auto-Reparación") }
                }
            }
        }

        item {
            ToolsSectionCard(title = "Heurísticas Locales (<1ms), Síntomas & Transparencia Algorítmica", icon = Icons.Rounded.HealthAndSafety) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = symptomInput,
                        onValueChange = { symptomInput = it },
                        label = { Text("Síntoma (bootloop, corto USB, señal, lentitud)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = { onEvaluateSymptom(symptomInput) },
                        colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary)
                    ) { Text("Diagnosticar") }
                }
                if (heuristicDiagnosis != null) {
                    Surface(
                        color = tokens.cardColor,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, cs.primary),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(10.dp)) {
                            Text("${heuristicDiagnosis.title} (${heuristicDiagnosis.evalLatencyMicros} µs)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = cs.primary)
                            Text("Causa: ${heuristicDiagnosis.rootCause}\nAcción: ${heuristicDiagnosis.recommendedAction}", style = MaterialTheme.typography.bodySmall, color = cs.onSurface)
                            HorizontalDivider(color = tokens.borderColor)
                            Text(
                                text = "Transparencia Algorítmica:\n• Sensores API: ${heuristicDiagnosis.sensorSource}\n• Regla Heurística: ${heuristicDiagnosis.heuristicRule}\n• Aceleración HW: ${heuristicDiagnosis.hardwareAccel}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                color = cs.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        item {
            ToolsSectionCard(title = "Editor y Consola Directa de Scripts (.sh / .yaml / .json)", icon = Icons.Rounded.Code) {
                OutlinedTextField(
                    value = scriptName,
                    onValueChange = { scriptName = it },
                    label = { Text("Nombre archivo (.sh / .yaml / .json)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = scriptBody,
                    onValueChange = { scriptBody = it },
                    label = { Text("Contenido del script") },
                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                    minLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = { onRunScript(scriptName, scriptBody) },
                    colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Guardar (chmod +x) y Ejecutar en Proceso")
                }
                Surface(
                    color = tokens.cardColor,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, tokens.borderColor),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = scriptOutput,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                        color = InfinityOnlineGreen,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ToolsAppsAppOpsAndCodesTab(
    apps: List<InstalledAppEntry>,
    revokedAppOps: Map<String, Set<String>>,
    automationRules: List<AppAutomationRuleEntity>,
    onToggleAppOp: (String, String) -> Unit,
    onAddAutomationRule: (String, String, String, Boolean, Boolean) -> Unit,
    onDeleteAutomationRule: (String) -> Unit,
    onExtractAndShareApk: (String, (Uri) -> Unit) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current
    val context = LocalContext.current
    var search by remember { mutableStateOf("") }
    var filterScope by remember { mutableStateOf("Todas") }
    var selectedPkg by remember { mutableStateOf<InstalledAppEntry?>(null) }
    var ispSharpenPreview by remember { mutableStateOf(true) }

    val filtered = remember(apps, search, filterScope) {
        apps.filter { app ->
            val matchScope = when (filterScope) {
                "Sistema" -> app.isSystemApp
                "Usuario" -> !app.isSystemApp
                else -> true
            }
            val matchText = search.isBlank() ||
                app.appName.contains(search, true) ||
                app.packageName.contains(search, true)
            matchScope && matchText
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            ToolsSectionCard(title = "Marcador Directo de Códigos Secretos & Ingeniería", icon = Icons.Rounded.Dialpad) {
                ToolsCatalog.secretEngineeringCodes.forEach { item ->
                    Surface(
                        color = tokens.cardColor,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, tokens.borderColor),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(10.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${item.code} · ${item.title}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = cs.primary)
                                Text("${item.brandScope}: ${item.description}", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                            }
                            if (item.canDialDirectly) {
                                OutlinedButton(
                                    onClick = {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cm.setPrimaryClip(ClipData.newPlainText("Code", item.code))
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(item.code)}")))
                                        }
                                    }
                                ) { Text("Marcar") }
                            } else {
                                OutlinedButton(
                                    onClick = {
                                        runCatching { context.startActivity(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)) }
                                    }
                                ) { Text("Abrir") }
                            }
                        }
                    }
                }
            }
        }

        item {
            ToolsSectionCard(title = "Inspector de Paquetes, AppOps, Doze & Reglas Dinámicas", icon = Icons.Rounded.Apps) {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    label = { Text("Buscar app o packageName (${apps.size} apps)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Todas", "Usuario", "Sistema").forEach { scope ->
                        FilterChip(selected = filterScope == scope, onClick = { filterScope = scope }, label = { Text(scope) })
                    }
                    FilterChip(selected = ispSharpenPreview, onClick = { ispSharpenPreview = !ispSharpenPreview }, label = { Text("ISP/GPU HDR Esquemáticos") })
                }
            }
        }

        items(filtered.take(25), key = { it.packageName }) { app ->
            val selected = selectedPkg?.packageName == app.packageName
            Surface(
                color = if (selected) cs.primary.copy(alpha = 0.12f) else tokens.cardColor,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, if (selected) cs.primary else tokens.borderColor),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { selectedPkg = if (selected) null else app }
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(app.appName, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = cs.onSurface)
                            Text("${app.packageName} · ${"%.1f".format(app.apkSizeMb)} MB · ${app.riskLabel}", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                        }
                        IconButton(
                            onClick = {
                                onExtractAndShareApk(app.packageName) { uri ->
                                    val share = Intent(Intent.ACTION_SEND).apply {
                                        type = "application/vnd.android.package-archive"
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(Intent.createChooser(share, "Compartir .APK ${app.appName}"))
                                }
                            }
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = "Extraer y compartir APK", tint = cs.primary)
                        }
                    }
                    if (selected) {
                        val revoked = revokedAppOps[app.packageName].orEmpty()
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            StudioCatalog.sensitiveAppOps.forEach { op ->
                                val isRevoked = revoked.contains(op)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(checked = isRevoked, onCheckedChange = { onToggleAppOp(app.packageName, op) })
                                    Text(op, style = MaterialTheme.typography.labelSmall, color = if (isRevoked) InfinityErrorRed else cs.onSurface)
                                }
                            }
                        }
                        OutlinedButton(
                            onClick = { onAddAutomationRule(app.packageName, app.appName, "Bestia / Turbo", true, true) },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Crear Regla Dinámica (Restringir Fondo + Turbo)") }
                    }
                }
            }
        }

        if (automationRules.isNotEmpty()) {
            item {
                ToolsSectionCard(title = "Reglas Dinámicas Activas (${automationRules.size})") {
                    automationRules.forEach { r ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Text("${r.targetAppName} -> ${r.cpuProfile}", style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f), color = cs.onSurface)
                            IconButton(onClick = { onDeleteAutomationRule(r.id) }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Borrar regla", tint = InfinityErrorRed)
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
fun ToolsVaultAndBitacoraTab(
    activeFolio: String,
    vaultItems: List<WorkshopVaultItemEntity>,
    serviceLogs: List<WorkshopServiceLogEntity>,
    onChangeFolio: (String) -> Unit,
    onNewFolio: () -> Unit,
    onImportVaultFile: (Uri, String, String) -> Unit,
    onDeleteVaultItem: (WorkshopVaultItemEntity) -> Unit,
    onExportReportUri: (Uri) -> Unit,
    onClearBitacora: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current
    var selectedFolder by remember { mutableStateOf("firmwares") }

    val vaultPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) onImportVaultFile(uri, selectedFolder, "Importación Manual ($selectedFolder)") }

    val reportExporter = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri -> if (uri != null) onExportReportUri(uri) }

    LazyColumn(
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            ToolsSectionCard(title = "Bóveda Organizada de Taller (MD5 / SHA-256)", icon = Icons.Rounded.FolderSpecial) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("firmwares", "firehose", "da_loaders", "scatter_xml", "dumps", "qcn_efs", "display_truetone", "smart_tv_usb")
                        .forEach { folder ->
                            FilterChip(selected = selectedFolder == folder, onClick = { selectedFolder = folder }, label = { Text(folder, style = MaterialTheme.typography.labelSmall) })
                        }
                }
                Button(
                    onClick = { vaultPicker.launch(arrayOf("*/*")) },
                    colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Importar y Validar Hash en /$selectedFolder")
                }
                if (vaultItems.isEmpty()) {
                    Text("Sin archivos aún en Bóveda. Importa loaders, scatter, firmwares o respalda EFS/QCN.", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                } else {
                    vaultItems.forEach { item ->
                        Surface(
                            color = tokens.cardColor,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, tokens.borderColor),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(10.dp)) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${item.fileName} (${item.folderCategory})", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = cs.primary)
                                    Text("SHA256: ${item.sha256.take(18)}… · MD5: ${item.md5.take(12)}… · ${item.sizeBytes} B", style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily), color = cs.onSurfaceVariant)
                                }
                                IconButton(onClick = { onDeleteVaultItem(item) }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Eliminar", tint = InfinityErrorRed)
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            ToolsSectionCard(title = "Bitácora por Equipo & Orden de Servicio", icon = Icons.Rounded.ReceiptLong) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = activeFolio,
                        onValueChange = onChangeFolio,
                        label = { Text("Folio activo") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(onClick = onNewFolio) { Text("Nuevo Folio") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { reportExporter.launch("reporte_${activeFolio}.txt") },
                        colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Exportar Reporte .TXT")
                    }
                    OutlinedButton(onClick = onClearBitacora) { Text("Limpiar") }
                }
                if (serviceLogs.isEmpty()) {
                    Text("Ejecuta cualquier herramienta o respaldo para registrar intervenciones en la Bitácora.", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                }
            }
        }

        items(serviceLogs, key = { it.id }) { log ->
            Surface(
                color = tokens.cardColor,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, tokens.borderColor),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.padding(10.dp)) {
                    Text("[${log.folioCode}] ${log.operationTitle} · ${log.resultStatus}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = cs.primary)
                    Text("${log.deviceCategory} (${log.deviceModel}) · ${log.protocolUsed} · ${log.electricalSummary}", style = MaterialTheme.typography.labelSmall, color = cs.onSurface)
                    Text("SHA ${log.integritySha256.take(16)} · ${log.durationMs}ms", style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily), color = cs.onSurfaceVariant)
                }
            }
        }
    }
}
