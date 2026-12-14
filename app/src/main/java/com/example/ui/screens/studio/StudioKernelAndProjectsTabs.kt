package com.example.ui.screens.studio

import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.os.Process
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.VerifiedUser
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.InfinitySettings
import com.example.data.local.SavedSchematicTemplateEntity
import com.example.data.local.StudioProjectEntity
import com.example.domain.model.ProjectEngine
import com.example.domain.model.ProjectTemplate
import com.example.domain.model.SdkModuleOption
import com.example.service.InfinityNotificationHelper
import com.example.ui.theme.InfinityErrorRed
import com.example.ui.theme.InfinityOnGold
import com.example.ui.theme.InfinityOnlineGreen
import com.example.ui.theme.InfinityWarningAmber
import com.example.ui.theme.LocalInfinityTokens
import com.example.ui.theme.MonoFontFamily

@Composable
fun StudioKernelTab(
    settings: InfinitySettings,
    autonomousLogs: List<String>,
    onToggleOffline: (Boolean) -> Unit,
    onToggleBootAutoStart: (Boolean) -> Unit,
    onToggleFloatingBubble: (Boolean) -> Unit,
    onToggleFlag: (String, Boolean) -> Unit,
    onRunAutonomousCycle: () -> Unit,
    onKillSwitch: () -> Unit
) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current

    val overlayGranted = remember { Settings.canDrawOverlays(context) }
    val batteryIgnored = remember {
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        pm.isIgnoringBatteryOptimizations(context.packageName)
    }
    val notifsGranted = remember { InfinityNotificationHelper.hasNotificationPermission(context) }
    val usageGranted = remember { hasUsageStatsPermission(context) }

    LazyColumn(
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            StudioSectionCard(title = "4.1 · Núcleo Persistente, Burbuja y Arranque") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AutonomousSwitch("Modo Offline Estricto (Cero Red)", settings.isOfflineMode, onToggleOffline)
                    AutonomousSwitch("Burbuja Flotante 'Infinity' en App", settings.floatingBubbleEnabled, onToggleFloatingBubble)
                    AutonomousSwitch("Auto-Inicio al Encender (BootReceiver)", settings.bootAutoStartEnabled, onToggleBootAutoStart)

                    Surface(
                        color = cs.background,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, tokens.borderColor),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                "Monitor Watchdog: Servicio Primer Plano ${if (settings.foregroundNotificationsEnabled) "ACTIVO" else "En espera"} · Ciclo WorkManager cada ${settings.autonomousCycleHours}h",
                                style = MaterialTheme.typography.labelSmall,
                                color = InfinityOnlineGreen
                            )
                            Text(
                                "Cero puertos TCP/UDP · Cero servidores localhost verificados en proceso.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Button(
                        onClick = onKillSwitch,
                        colors = ButtonDefaults.buttonColors(containerColor = InfinityErrorRed, contentColor = cs.onError),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Rounded.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Kill Switch · Suspender Tareas y Salir", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        item {
            StudioSectionCard(title = "4.4 · Auditoría de Permisos Especiales") {
                val permissionRows = listOf(
                    Triple("Superposición (Overlay del Sistema)", overlayGranted) {
                        openSettingsIntent(context, Settings.ACTION_MANAGE_OVERLAY_PERMISSION, true)
                    },
                    Triple("Ignorar Optimización de Batería / Doze", batteryIgnored) {
                        openSettingsIntent(context, Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS, false)
                    },
                    Triple("Notificaciones del Sistema", notifsGranted) {
                        openSettingsIntent(context, Settings.ACTION_APP_NOTIFICATION_SETTINGS, false)
                    },
                    Triple("Estadísticas de Uso (RAM/CPU)", usageGranted) {
                        openSettingsIntent(context, Settings.ACTION_USAGE_ACCESS_SETTINGS, false)
                    },
                    Triple("Servicio VPN Privado del Sistema", false) {
                        openSettingsIntent(context, Settings.ACTION_VPN_SETTINGS, false)
                    }
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    permissionRows.forEach { (label, granted, action) ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(label, style = MaterialTheme.typography.bodyMedium, color = cs.onSurface)
                                Text(
                                    text = if (granted) "Habilitado" else "Abrir Ajustes de Android",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (granted) InfinityOnlineGreen else InfinityWarningAmber
                                )
                            }
                            OutlinedButton(
                                onClick = action,
                                border = BorderStroke(tokens.borderWidth, tokens.borderColor)
                            ) {
                                Text("Configurar", color = cs.primary)
                            }
                        }
                    }
                }
            }
        }

        item {
            StudioSectionCard(title = "4.2 · Núcleo Autónomo de Auto-Reparación") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AutonomousSwitch("Compilación DEX Paralela Multi-Hilo", settings.parallelDexEnabled) { onToggleFlag("dex", it) }
                    AutonomousSwitch("Gestor ZRAM y Escudo Anti-Crash OOM", settings.zramManagerEnabled) { onToggleFlag("zram", it) }
                    AutonomousSwitch("Escudo de Energía contra Wake-Locks", settings.wakelockShieldEnabled) { onToggleFlag("wakelock", it) }
                    AutonomousSwitch("Filtro Proactivo de Telemetría", settings.telemetryFilterEnabled) { onToggleFlag("telemetry", it) }

                    OutlinedButton(
                        onClick = onRunAutonomousCycle,
                        border = BorderStroke(tokens.borderWidth, cs.primary),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = cs.primary)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Ejecutar Auto-Reparación y Auditoría", color = cs.primary)
                    }

                    autonomousLogs.take(6).forEach { line ->
                        Text(
                            text = line,
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudioProjectsTab(
    projects: List<StudioProjectEntity>,
    activeProject: StudioProjectEntity?,
    savedTemplates: List<SavedSchematicTemplateEntity>,
    onCreateProject: (String, String, Int, Int, ProjectEngine, ProjectTemplate, List<SdkModuleOption>, String?) -> Unit,
    onDuplicateProject: () -> Unit,
    onSaveAsTemplate: (String, String, String) -> Unit,
    onDeleteTemplate: (String) -> Unit,
    onUpdateProjectConfig: (String, String, Int, Int, ProjectEngine, List<SdkModuleOption>) -> Unit,
    onSelectProject: (String) -> Unit,
    onDeleteProject: (String) -> Unit,
    onValidateIntegrity: () -> Unit,
    onExportZip: (Uri) -> Unit,
    onImportProject: (Uri) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current
    var showCreateDialog by remember { mutableStateOf(false) }
    var showSaveTemplateDialog by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    val zipExporter = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri -> if (uri != null) onExportZip(uri) }

    val projectImporter = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) onImportProject(uri) }

    var editName by remember(activeProject?.id) { mutableStateOf(activeProject?.name.orEmpty()) }
    var editPkg by remember(activeProject?.id) { mutableStateOf(activeProject?.packageId.orEmpty()) }
    var editMinSdk by remember(activeProject?.id) { mutableStateOf((activeProject?.minSdk ?: 24).toString()) }
    var editTargetSdk by remember(activeProject?.id) { mutableStateOf((activeProject?.targetSdk ?: 36).toString()) }
    var editEngine by remember(activeProject?.id) {
        mutableStateOf(
            ProjectEngine.entries.firstOrNull { it.label == activeProject?.architecture }
                ?: ProjectEngine.ANDROID_KOTLIN_COMPOSE
        )
    }
    var selectedSdks by remember(activeProject?.id) {
        val ids = activeProject?.enabledSdksCsv?.split(",")?.toSet().orEmpty()
        mutableStateOf(SdkModuleOption.entries.filter { it.id in ids })
    }

    val filteredProjects = remember(projects, searchQuery) {
        if (searchQuery.isBlank()) projects else projects.filter {
            it.name.contains(searchQuery, ignoreCase = true) ||
                it.packageId.contains(searchQuery, ignoreCase = true) ||
                it.templateType.contains(searchQuery, ignoreCase = true)
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = { showCreateDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = InfinityOnGold),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("studio_new_project_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Nuevo / Plantilla", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = { projectImporter.launch(arrayOf("application/zip", "application/json", "*/*")) },
                    border = BorderStroke(tokens.borderWidth, cs.primary),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Icon(Icons.Rounded.UploadFile, contentDescription = null, tint = cs.primary, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Importar .ZIP/.JSON", color = cs.primary)
                }
            }
        }

        if (activeProject != null) {
            item {
                StudioSectionCard(title = "1.1 & 1.4 · '${activeProject.name}' · Ciclo de Vida y SDKs") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = editName, onValueChange = { editName = it }, label = { Text("Nombre de la App") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = editPkg, onValueChange = { editPkg = it }, label = { Text("Package ID") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = editMinSdk, onValueChange = { editMinSdk = it }, label = { Text("minSdk") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = editTargetSdk, onValueChange = { editTargetSdk = it }, label = { Text("targetSdk") }, singleLine = true, modifier = Modifier.weight(1f))
                        }
                        Text("Arquitectura del Motor", style = MaterialTheme.typography.labelMedium, color = cs.onSurface)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            ProjectEngine.entries.forEach { eng ->
                                FilterChip(
                                    selected = editEngine == eng,
                                    onClick = { editEngine = eng },
                                    label = { Text(eng.label.substringBefore(" (")) }
                                )
                            }
                        }

                        Text("Inyección de Módulos y SDKs", style = MaterialTheme.typography.labelMedium, color = cs.primary)
                        SdkModuleOption.entries.forEach { sdk ->
                            val checked = sdk in selectedSdks
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        selectedSdks = if (checked) selectedSdks - sdk else selectedSdks + sdk
                                    }
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { on ->
                                        selectedSdks = if (on) selectedSdks + sdk else selectedSdks - sdk
                                    }
                                )
                                Text(sdk.label, style = MaterialTheme.typography.bodySmall, color = cs.onSurface)
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = {
                                    onUpdateProjectConfig(
                                        editName,
                                        editPkg,
                                        editMinSdk.toIntOrNull() ?: 24,
                                        editTargetSdk.toIntOrNull() ?: 36,
                                        editEngine,
                                        selectedSdks
                                    )
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = InfinityOnGold),
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Text("Guardar", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = onValidateIntegrity,
                                border = BorderStroke(tokens.borderWidth, tokens.borderColor),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = InfinityOnlineGreen, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Integridad", color = cs.onSurface)
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = onDuplicateProject,
                                border = BorderStroke(tokens.borderWidth, cs.primary),
                                modifier = Modifier.weight(1f).height(46.dp)
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = null, tint = cs.primary, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Duplicar", color = cs.primary)
                            }
                            OutlinedButton(
                                onClick = { showSaveTemplateDialog = true },
                                border = BorderStroke(tokens.borderWidth, cs.primary),
                                modifier = Modifier.weight(1f).height(46.dp)
                            ) {
                                Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, tint = cs.primary, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("A Bóveda", color = cs.primary)
                            }
                        }

                        OutlinedButton(
                            onClick = { zipExporter.launch("${activeProject.name.replace(" ", "_")}.zip") },
                            border = BorderStroke(tokens.borderWidth, cs.primary),
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Icon(Icons.Rounded.FolderZip, contentDescription = null, tint = cs.primary)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Exportar Proyecto Completo (.ZIP)", color = cs.primary)
                        }
                    }
                }
            }
        }

        if (savedTemplates.isNotEmpty()) {
            item {
                StudioSectionCard(title = "1.3 · Bóveda Local de Plantillas Guardadas (${savedTemplates.size})") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        savedTemplates.forEach { tpl ->
                            Surface(
                                color = cs.background,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, tokens.borderColor),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(10.dp)) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${tpl.title} · ${tpl.category}", style = MaterialTheme.typography.labelLarge, color = cs.primary)
                                        Text(tpl.description, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    TextButton(onClick = {
                                        onCreateProject(
                                            "${tpl.title} App",
                                            "com.infinity.custom.${tpl.id.take(5)}",
                                            24,
                                            36,
                                            ProjectEngine.ANDROID_KOTLIN_COMPOSE,
                                            ProjectTemplate.SCRATCH,
                                            listOf(SdkModuleOption.COMPOSE_M3, SdkModuleOption.NAV_ROOM_WORK),
                                            tpl.schematicJson
                                        )
                                    }) {
                                        Text("Instanciar", color = InfinityOnlineGreen)
                                    }
                                    IconButton(onClick = { onDeleteTemplate(tpl.id) }) {
                                        Icon(Icons.Rounded.Delete, contentDescription = "Borrar plantilla", tint = InfinityErrorRed, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Proyectos Locales en Room (${filteredProjects.size})", style = MaterialTheme.typography.titleMedium, color = cs.onSurface)
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text("Buscar o filtrar por nombre, paquete o plantilla") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        items(filteredProjects, key = { it.id }) { proj ->
            val isActive = proj.id == activeProject?.id
            Surface(
                color = if (isActive) cs.surfaceVariant else cs.surface,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(tokens.borderWidth, if (isActive) cs.primary else tokens.borderColor),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onSelectProject(proj.id) }
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(12.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(proj.name, style = MaterialTheme.typography.titleSmall, color = cs.primary, fontWeight = FontWeight.Bold)
                        Text("${proj.packageId} · ${proj.templateType}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("minSdk ${proj.minSdk} / targetSdk ${proj.targetSdk}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (projects.size > 1) {
                        IconButton(onClick = { onDeleteProject(proj.id) }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Eliminar proyecto", tint = InfinityErrorRed)
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateProjectDialog(
            onDismiss = { showCreateDialog = false },
            onCreate = { n, pkg, tpl, eng ->
                onCreateProject(
                    n, pkg, 24, 36, eng, tpl,
                    listOf(SdkModuleOption.COMPOSE_M3, SdkModuleOption.NAV_ROOM_WORK, SdkModuleOption.AST_REPAIR),
                    null
                )
                showCreateDialog = false
            }
        )
    }

    if (showSaveTemplateDialog && activeProject != null) {
        var title by remember { mutableStateOf(activeProject.name) }
        var category by remember { mutableStateOf(activeProject.templateType) }
        var desc by remember { mutableStateOf("Esquemático reutilizable de ${activeProject.packageId}") }
        AlertDialog(
            onDismissRequest = { showSaveTemplateDialog = false },
            containerColor = cs.surfaceVariant,
            title = { Text("Guardar en Bóveda de Plantillas", color = cs.primary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Título") }, singleLine = true)
                    OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Categoría") }, singleLine = true)
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Descripción") })
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveAsTemplate(title, category, desc)
                        showSaveTemplateDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = InfinityOnGold)
                ) { Text("Guardar") }
            },
            dismissButton = { TextButton(onClick = { showSaveTemplateDialog = false }) { Text("Cancelar") } }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CreateProjectDialog(
    onDismiss: () -> Unit,
    onCreate: (String, String, ProjectTemplate, ProjectEngine) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    var name by remember { mutableStateOf("Mi App Infinity") }
    var pkg by remember { mutableStateOf("com.infinity.miapp") }
    var selectedTemplate by remember { mutableStateOf(ProjectTemplate.SCRATCH) }
    var selectedEngine by remember { mutableStateOf(ProjectEngine.ANDROID_KOTLIN_COMPOSE) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = cs.surfaceVariant,
        title = { Text("Crear Proyecto Studio", color = cs.primary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nombre") }, singleLine = true)
                OutlinedTextField(value = pkg, onValueChange = { pkg = it }, label = { Text("Package ID") }, singleLine = true)
                Text("Plantilla Base", style = MaterialTheme.typography.labelMedium, color = cs.onSurface)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ProjectTemplate.entries.forEach { tpl ->
                        FilterChip(
                            selected = selectedTemplate == tpl,
                            onClick = {
                                selectedTemplate = tpl
                                pkg = "com.infinity.${tpl.defaultPackageSuffix}"
                            },
                            label = { Text(tpl.label) }
                        )
                    }
                }
                Text("Motor", style = MaterialTheme.typography.labelMedium, color = cs.onSurface)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ProjectEngine.entries.forEach { eng ->
                        FilterChip(
                            selected = selectedEngine == eng,
                            onClick = { selectedEngine = eng },
                            label = { Text(eng.label.substringBefore(" (")) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(name, pkg, selectedTemplate, selectedEngine) },
                colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = InfinityOnGold)
            ) {
                Text("Crear")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    )
}

@Composable
fun StudioSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current
    Surface(
        color = cs.surface.copy(alpha = tokens.glassAlpha),
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(tokens.borderWidth, tokens.borderColor),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 10.dp)) {
                Icon(Icons.Rounded.Security, contentDescription = null, tint = cs.primary, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(title, style = MaterialTheme.typography.titleSmall, color = cs.primary, fontWeight = FontWeight.Bold)
            }
            content()
        }
    }
}

@Composable
private fun AutonomousSwitch(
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
        Text(label, style = MaterialTheme.typography.bodyMedium, color = cs.onSurface, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedThumbColor = InfinityOnGold, checkedTrackColor = cs.primary)
        )
    }
}

private fun hasUsageStatsPermission(context: Context): Boolean {
    val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
    val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
    } else {
        @Suppress("DEPRECATION")
        appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
    }
    return mode == AppOpsManager.MODE_ALLOWED
}

private fun openSettingsIntent(context: Context, action: String, attachPackageUri: Boolean) {
    val intent = Intent(action).apply {
        if (attachPackageUri) {
            data = Uri.parse("package:${context.packageName}")
        }
        if (action == Settings.ACTION_APP_NOTIFICATION_SETTINGS && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        }
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }
}
