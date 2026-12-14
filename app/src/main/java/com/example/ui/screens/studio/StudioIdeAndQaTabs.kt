package com.example.ui.screens.studio

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.FindReplace
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.InfinitySettings
import com.example.data.local.SavedSchematicTemplateEntity
import com.example.data.local.StudioFileEntity
import com.example.data.local.StudioProjectEntity
import com.example.data.local.StudioSnapshotEntity
import com.example.domain.model.AuditIssue
import com.example.domain.model.LogLevel
import com.example.domain.model.StudioCatalog
import com.example.domain.model.StudioLogEntry
import com.example.ui.theme.InfinityErrorRed
import com.example.ui.theme.InfinityOnGold
import com.example.ui.theme.InfinityOnlineGreen
import com.example.ui.theme.InfinityWarningAmber
import com.example.ui.theme.LocalInfinityTokens
import com.example.ui.theme.MonoFontFamily
import org.json.JSONObject

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudioIdeTab(
    settings: InfinitySettings,
    activeProject: StudioProjectEntity?,
    files: List<StudioFileEntity>,
    selectedFileId: String?,
    snapshots: List<StudioSnapshotEntity>,
    savedTemplates: List<SavedSchematicTemplateEntity>,
    generatedIcon: Pair<Bitmap, String>?,
    onSelectFile: (String) -> Unit,
    onSaveFile: (StudioFileEntity, String) -> Unit,
    onCreateFile: (String, String, String, Boolean) -> Unit,
    onGlobalSearchReplace: (String, String) -> Unit,
    onRevertSnapshot: (StudioFileEntity, StudioSnapshotEntity) -> Unit,
    onSynthesizeSchematic: (String) -> Unit,
    onGenerateIcon: (String, String, String, String, String, String) -> Unit,
    onInjectToChat: (String) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current

    var folderFilter by remember { mutableStateOf("Todos") }
    val visibleFiles = remember(files, folderFilter) {
        when (folderFilter) {
            "Kotlin/Java" -> files.filter { it.relativePath.contains("src/main/java") || it.name.endsWith(".kt") || it.name.endsWith(".java") }
            "Res/XML" -> files.filter { it.relativePath.contains("res/") || it.name.endsWith(".xml") }
            "Gradle/Scripts" -> files.filter { it.name.endsWith(".kts") || it.name.endsWith(".gradle") || it.name.endsWith(".sh") || it.name.endsWith(".json") }
            else -> files
        }
    }

    val activeFile = visibleFiles.firstOrNull { it.id == selectedFileId } ?: visibleFiles.firstOrNull() ?: files.firstOrNull()
    LaunchedEffect(activeFile?.id) {
        if (activeFile != null && selectedFileId == null) onSelectFile(activeFile.id)
    }

    var editorText by remember(activeFile?.id, activeFile?.updatedAt) {
        mutableStateOf(activeFile?.content.orEmpty())
    }
    var searchQuery by remember { mutableStateOf("") }
    var showCreateFileDialog by remember { mutableStateOf(false) }
    var showSnapshotsDialog by remember { mutableStateOf(false) }
    var showGlobalReplaceDialog by remember { mutableStateOf(false) }

    var schematicInput by remember { mutableStateOf("") }

    var iconTitle by remember(activeProject?.id) { mutableStateOf(activeProject?.name ?: "Infinity") }
    var iconMotif by remember { mutableStateOf("Infinito") }
    var iconResolution by remember { mutableStateOf("2K") }
    var iconAspect by remember { mutableStateOf("1:1") }

    val searchHits = remember(editorText, searchQuery) {
        if (searchQuery.isBlank()) 0 else editorText.lines().count { it.contains(searchQuery, ignoreCase = true) }
    }

    LazyColumn(
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            StudioSectionCard(title = "1.2 · Árbol del Proyecto, Editor & Refactor Global") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Todos", "Kotlin/Java", "Res/XML", "Gradle/Scripts").forEach { dir ->
                            FilterChip(selected = folderFilter == dir, onClick = { folderFilter = dir }, label = { Text(dir) })
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { showCreateFileDialog = true },
                            border = BorderStroke(tokens.borderWidth, cs.primary),
                            modifier = Modifier.weight(1f).height(46.dp)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, tint = cs.primary, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Archivo", color = cs.primary)
                        }
                        OutlinedButton(
                            onClick = { showGlobalReplaceDialog = true },
                            border = BorderStroke(tokens.borderWidth, cs.primary),
                            modifier = Modifier.weight(1f).height(46.dp)
                        ) {
                            Icon(Icons.Rounded.FindReplace, contentDescription = null, tint = cs.primary, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Reemplazo", color = cs.primary)
                        }
                        OutlinedButton(
                            onClick = { showSnapshotsDialog = true },
                            border = BorderStroke(tokens.borderWidth, tokens.borderColor),
                            modifier = Modifier.weight(1f).height(46.dp)
                        ) {
                            Icon(Icons.Rounded.History, contentDescription = null, tint = cs.onSurface, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("(${snapshots.size})", color = cs.onSurface)
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(visibleFiles, key = { it.id }) { f ->
                            val selected = f.id == activeFile?.id
                            Surface(
                                color = if (selected) cs.primary else cs.surfaceVariant,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, if (selected) cs.primary else tokens.borderColor),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onSelectFile(f.id) }
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
                                    Icon(Icons.Rounded.Code, contentDescription = null, tint = if (selected) InfinityOnGold else cs.primary, modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(f.name, style = MaterialTheme.typography.labelMedium, color = if (selected) InfinityOnGold else cs.onSurface)
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        label = {
                            Text(
                                if (searchQuery.isBlank()) "Buscar clases, funciones o símbolos en archivo"
                                else "Coincidencias encontradas: $searchHits líneas"
                            )
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (activeFile != null) {
                        Text(
                            text = "${activeFile.relativePath} · ${activeFile.language} · ${editorText.lines().size} líneas" +
                                if (activeFile.isExecutable) " · [Ejecutable]" else "",
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.primary
                        )
                        OutlinedTextField(
                            value = editorText,
                            onValueChange = { editorText = it },
                            textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily, color = cs.onSurface),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(270.dp)
                                .testTag("studio_ide_code_editor")
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = { onSaveFile(activeFile, editorText) },
                                colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = InfinityOnGold),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("studio_ide_save_button")
                            ) {
                                Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Guardar + Snapshot", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = {
                                    onInjectToChat(
                                        "Revisa y refactoriza este archivo de Studio (${activeFile.relativePath}):\n```kotlin\n${editorText.take(2800)}\n```"
                                    )
                                },
                                border = BorderStroke(tokens.borderWidth, cs.primary),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Inyectar archivo al Chat IA", tint = cs.primary, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Al Chat", color = cs.primary)
                            }
                        }
                    }
                }
            }
        }

        item {
            StudioSectionCard(title = "1.3 · Bóveda de Esquemáticos Reutilizables") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        StudioCatalog.promptVault.forEach { item ->
                            FilterChip(
                                selected = false,
                                onClick = { schematicInput = item.schematicJson },
                                label = { Text("${item.category}: ${item.title}") }
                            )
                        }
                        savedTemplates.forEach { custom ->
                            FilterChip(
                                selected = false,
                                onClick = { schematicInput = custom.schematicJson },
                                label = { Text("Guardada: ${custom.title}") }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = schematicInput,
                        onValueChange = { schematicInput = it },
                        label = { Text("Describe pantallas o pega esquemático .JSON") },
                        modifier = Modifier.fillMaxWidth().height(115.dp)
                    )
                    Button(
                        onClick = { if (schematicInput.isNotBlank()) onSynthesizeSchematic(schematicInput) },
                        colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = InfinityOnGold),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Sintetizar Pantallas en GeneratedScreens.kt", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        item {
            StudioSectionCard(title = "Estudio de Iconos 3D Metálicos (Canvas Nativo)") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = iconTitle,
                        onValueChange = { iconTitle = it },
                        label = { Text("Texto grabado en emblema") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Infinito", "Escudo", "Cubo SaaS").forEach { m ->
                            FilterChip(selected = iconMotif == m, onClick = { iconMotif = m }, label = { Text(m) })
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("1K", "2K", "4K").forEach { r ->
                            FilterChip(selected = iconResolution == r, onClick = { iconResolution = r }, label = { Text(r) })
                        }
                        listOf("1:1", "16:9", "9:16", "4:3").forEach { a ->
                            FilterChip(selected = iconAspect == a, onClick = { iconAspect = a }, label = { Text(a) })
                        }
                    }
                    Button(
                        onClick = {
                            onGenerateIcon(
                                iconTitle, iconMotif, iconResolution, iconAspect,
                                settings.primaryHex, settings.surfaceHex
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = InfinityOnGold),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("studio_generate_icon_button")
                    ) {
                        Icon(Icons.Rounded.Brush, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Renderizar PNG e Inyectar en drawable/", fontWeight = FontWeight.Bold)
                    }

                    if (generatedIcon != null) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                            Image(
                                bitmap = generatedIcon.first.asImageBitmap(),
                                contentDescription = "Vista previa de icono metálico",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .size(150.dp)
                                    .clip(RoundedCornerShape(20.dp))
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Guardado: ${generatedIcon.second}",
                                style = MaterialTheme.typography.labelSmall,
                                color = InfinityOnlineGreen
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreateFileDialog) {
        var name by remember { mutableStateOf("CustomHelper.kt") }
        var path by remember { mutableStateOf("app/src/main/java/CustomHelper.kt") }
        var lang by remember { mutableStateOf("Kotlin") }
        var exec by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showCreateFileDialog = false },
            containerColor = cs.surfaceVariant,
            title = { Text("Crear Archivo (.kt/.java/.xml/.json/.yaml/.kts/.sh/.md)", color = cs.primary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nombre") }, singleLine = true)
                    OutlinedTextField(value = path, onValueChange = { path = it }, label = { Text("Ruta relativa") }, singleLine = true)
                    OutlinedTextField(value = lang, onValueChange = { lang = it }, label = { Text("Lenguaje") }, singleLine = true)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = exec, onCheckedChange = { exec = it })
                        Text("Marcar como script ejecutable", color = cs.onSurface)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCreateFile(name, path, lang, exec)
                        showCreateFileDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = InfinityOnGold)
                ) { Text("Crear") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateFileDialog = false }) { Text("Cancelar", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        )
    }

    if (showGlobalReplaceDialog) {
        var findText by remember { mutableStateOf("") }
        var replaceText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showGlobalReplaceDialog = false },
            containerColor = cs.surfaceVariant,
            title = { Text("Búsqueda y Reemplazo Global Multi-Archivo", color = cs.primary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Reemplaza en todos los archivos del proyecto creando instantáneas automáticas:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedTextField(value = findText, onValueChange = { findText = it }, label = { Text("Texto / Símbolo a buscar") }, singleLine = true)
                    OutlinedTextField(value = replaceText, onValueChange = { replaceText = it }, label = { Text("Reemplazar con") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onGlobalSearchReplace(findText, replaceText)
                        showGlobalReplaceDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = InfinityOnGold)
                ) { Text("Reemplazar Todo") }
            },
            dismissButton = { TextButton(onClick = { showGlobalReplaceDialog = false }) { Text("Cancelar") } }
        )
    }

    if (showSnapshotsDialog && activeFile != null) {
        AlertDialog(
            onDismissRequest = { showSnapshotsDialog = false },
            containerColor = cs.surfaceVariant,
            title = { Text("Instantáneas de ${activeFile.name}", color = cs.primary) },
            text = {
                if (snapshots.isEmpty()) {
                    Text("Aún no hay instantáneas guardadas para este archivo.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        snapshots.take(6).forEach { snap ->
                            Surface(
                                color = cs.surface,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, tokens.borderColor),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.padding(10.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(snap.note, style = MaterialTheme.typography.labelMedium, color = cs.onSurface)
                                        Text("${snap.content.length} caracteres", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    TextButton(onClick = {
                                        onRevertSnapshot(activeFile, snap)
                                        showSnapshotsDialog = false
                                    }) {
                                        Text("Revertir", color = cs.primary)
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSnapshotsDialog = false }) { Text("Cerrar", color = cs.primary) }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudioQaSandboxTab(
    activeProject: StudioProjectEntity?,
    auditIssues: List<AuditIssue>,
    capturedStackTrace: String?,
    logs: List<StudioLogEntry>,
    onRunAudit: () -> Unit,
    onApplyHotPatch: (AuditIssue) -> Unit,
    onCaptureStackTrace: () -> Unit,
    onClearStackTrace: () -> Unit,
    onClearLogs: () -> Unit,
    onInjectLogsToChat: (String) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current
    var logFilter by remember { mutableStateOf<LogLevel?>(null) }
    var tagPackageFilter by remember { mutableStateOf("") }

    val schemaScreens = remember(activeProject?.schematicJson) {
        val list = mutableListOf<String>()
        runCatching {
            val obj = JSONObject(activeProject?.schematicJson.orEmpty())
            val arr = obj.optJSONArray("screens")
            if (arr != null) {
                for (i in 0 until arr.length()) list.add(arr.optString(i))
            }
        }
        list.ifEmpty { listOf("HomeScreen", "DetailScreen", "SettingsScreen") }
    }
    var sandboxScreenIdx by remember(activeProject?.id) { mutableIntStateOf(0) }

    val filteredLogs = remember(logs, logFilter, tagPackageFilter) {
        logs.filter { entry ->
            (logFilter == null || entry.level == logFilter) &&
                (tagPackageFilter.isBlank() ||
                    entry.tag.contains(tagPackageFilter, ignoreCase = true) ||
                    entry.packageName.contains(tagPackageFilter, ignoreCase = true) ||
                    entry.message.contains(tagPackageFilter, ignoreCase = true))
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            StudioSectionCard(title = "2.2 & 2.3 · Linter AST, Diff Viewer y Hot-Patch") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = onRunAudit,
                        colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = InfinityOnGold),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("studio_run_audit_button")
                    ) {
                        Icon(Icons.Rounded.BugReport, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Ejecutar Linter AST (Sintaxis, NPE, Permisos, UI Thread)", fontWeight = FontWeight.Bold)
                    }

                    if (auditIssues.isEmpty()) {
                        Text(
                            "AST limpio (0 alertas). Detecta sintaxis, !!, GlobalScope, bloqueos UI Thread, puertos HTTP y permisos faltantes en Manifest.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        auditIssues.forEach { issue ->
                            Surface(
                                color = cs.background,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, InfinityWarningAmber.copy(alpha = 0.6f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(10.dp)) {
                                    Text("${issue.severity} · ${issue.fileName}:${issue.lineNumber}", style = MaterialTheme.typography.labelMedium, color = InfinityWarningAmber)
                                    Text(issue.description, style = MaterialTheme.typography.bodySmall, color = cs.onSurface)
                                    Text("- ${issue.originalSnippet.trim()}", style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily), color = InfinityErrorRed)
                                    Text("+ ${issue.patchedSnippet.trim()}", style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily), color = InfinityOnlineGreen)
                                    Button(
                                        onClick = { onApplyHotPatch(issue) },
                                        colors = ButtonDefaults.buttonColors(containerColor = InfinityOnlineGreen, contentColor = InfinityOnGold),
                                        modifier = Modifier.height(42.dp)
                                    ) {
                                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Aplicar Hot-Patch en Caliente", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            StudioSectionCard(title = "2.4 · Simulación Interna Compose (Sin WebView)") {
                Surface(
                    color = cs.background,
                    shape = RoundedCornerShape(28.dp),
                    border = BorderStroke(2.dp, cs.primary),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.PhoneAndroid, contentDescription = null, tint = cs.primary, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(activeProject?.name ?: "Sandbox", style = MaterialTheme.typography.labelLarge, color = cs.primary)
                            }
                            Text("${activeProject?.packageId}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            color = cs.surfaceVariant,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, tokens.borderColor),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                val currentScreen = schemaScreens.getOrElse(sandboxScreenIdx) { schemaScreens.first() }
                                Text(currentScreen, style = MaterialTheme.typography.titleMedium, color = cs.primary, fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    "Plantilla: ${activeProject?.templateType ?: "Nativa"} · Flujo renderizado en proceso Android nativo.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurface
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Button(
                                    onClick = { sandboxScreenIdx = (sandboxScreenIdx + 1) % schemaScreens.size },
                                    colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = InfinityOnGold),
                                    modifier = Modifier.height(42.dp)
                                ) {
                                    Text("Simular Flujo (${sandboxScreenIdx + 1}/${schemaScreens.size})", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            schemaScreens.forEachIndexed { idx, screen ->
                                FilterChip(
                                    selected = idx == sandboxScreenIdx,
                                    onClick = { sandboxScreenIdx = idx },
                                    label = { Text(screen) }
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            StudioSectionCard(title = "2.4 · Visor Logcat & Captura de StackTrace") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = tagPackageFilter,
                        onValueChange = { tagPackageFilter = it },
                        label = { Text("Filtrar por paquete, etiqueta o texto") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = logFilter == null, onClick = { logFilter = null }, label = { Text("Todos") })
                        LogLevel.entries.forEach { lvl ->
                            FilterChip(selected = logFilter == lvl, onClick = { logFilter = lvl }, label = { Text(lvl.label) })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = onCaptureStackTrace,
                            border = BorderStroke(tokens.borderWidth, InfinityWarningAmber),
                            modifier = Modifier.weight(1f).height(46.dp)
                        ) {
                            Icon(Icons.Rounded.Warning, contentDescription = null, tint = InfinityWarningAmber, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("StackTrace", color = InfinityWarningAmber)
                        }
                        OutlinedButton(
                            onClick = {
                                val dump = filteredLogs.take(20).joinToString("\n") { "[${it.level.label}/${it.packageName}] ${it.tag}: ${it.message}" }
                                onInjectLogsToChat("Diagnostica estas trazas Logcat de Studio y sugiere parche exacto:\n```\n$dump\n```")
                            },
                            border = BorderStroke(tokens.borderWidth, cs.primary),
                            modifier = Modifier.weight(1f).height(46.dp)
                        ) {
                            Text("Al Chat IA", color = cs.primary)
                        }
                        OutlinedButton(
                            onClick = onClearLogs,
                            border = BorderStroke(tokens.borderWidth, tokens.borderColor),
                            modifier = Modifier.height(46.dp)
                        ) {
                            Text("Limpiar", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }

                    if (!capturedStackTrace.isNullOrBlank()) {
                        Surface(
                            color = InfinityErrorRed.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, InfinityErrorRed),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(10.dp)) {
                                Text("StackTrace Capturado", style = MaterialTheme.typography.labelLarge, color = InfinityErrorRed)
                                Text(capturedStackTrace, style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily), color = cs.onSurface)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = {
                                            onInjectLogsToChat("Propón corrección directa en el archivo afectado para este StackTrace:\n```\n$capturedStackTrace\n```")
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = InfinityErrorRed, contentColor = cs.onError),
                                        modifier = Modifier.height(40.dp)
                                    ) {
                                        Text("Diagnosticar en Chat")
                                    }
                                    TextButton(onClick = onClearStackTrace) { Text("Descartar", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = tokens.borderColor)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        filteredLogs.take(30).forEach { log ->
                            val tint = when (log.level) {
                                LogLevel.ERROR, LogLevel.FATAL -> InfinityErrorRed
                                LogLevel.WARN -> InfinityWarningAmber
                                LogLevel.NET -> cs.primary
                                else -> cs.onSurface
                            }
                            Text(
                                text = "${log.timestamp} [${log.level.label}/${log.tag}] (${log.packageName}) ${log.message}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                color = tint
                            )
                        }
                    }
                }
            }
        }
    }
}
