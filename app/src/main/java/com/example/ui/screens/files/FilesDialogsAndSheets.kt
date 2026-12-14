package com.example.ui.screens.files

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.ArchiveCompressionLevel
import com.example.domain.model.ArchiveFormatOption
import com.example.domain.model.DiskUsageEntry
import com.example.domain.model.FileCatalog
import com.example.domain.model.FileClipboardMode
import com.example.domain.model.FileEntryItem
import com.example.domain.model.FileHashBundle
import com.example.domain.model.PosixPermissionsModel
import com.example.domain.model.TrashEntryItem
import com.example.ui.FilesViewModel
import com.example.ui.theme.InfinityOnlineGreen
import com.example.ui.theme.LocalInfinityTokens
import com.example.ui.theme.MonoFontFamily

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FilesDialogsAndModals(
    filesViewModel: FilesViewModel,
    showCreateFolder: Boolean,
    onDismissCreateFolder: () -> Unit,
    showCreateFile: Boolean,
    onDismissCreateFile: () -> Unit,
    showCreateArchive: Boolean,
    onDismissCreateArchive: () -> Unit,
    showManualPath: Boolean,
    currentPath: String,
    onDismissManualPath: () -> Unit,
    onNavigateManualPath: (String) -> Unit,
    contextEntry: FileEntryItem?,
    onDismissContextEntry: () -> Unit,
    onRequestRename: (FileEntryItem) -> Unit,
    renameTarget: FileEntryItem?,
    onDismissRename: () -> Unit,
    hashResult: FileHashBundle?,
    diskUsage: List<DiskUsageEntry>?,
    posixTarget: FileEntryItem?,
    trashItems: List<TrashEntryItem>?,
    onOpenTerminal: (currentDir: String, selectedFile: String?) -> Unit,
    onSendToTools: (filePath: String) -> Unit,
    onSendToStudio: (filePath: String) -> Unit,
    onSendToChat: (payload: String) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current

    if (showCreateFolder) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = onDismissCreateFolder,
            containerColor = cs.surface,
            title = { Text("Nueva Carpeta", color = cs.primary) },
            text = { OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nombre") }, singleLine = true) },
            confirmButton = {
                Button(onClick = { if (name.isNotBlank()) filesViewModel.createFolder(name.trim()); onDismissCreateFolder() }) { Text("Crear") }
            },
            dismissButton = { TextButton(onClick = onDismissCreateFolder) { Text("Cancelar") } }
        )
    }

    if (showCreateFile) {
        var name by remember { mutableStateOf("") }
        var body by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = onDismissCreateFile,
            containerColor = cs.surface,
            title = { Text("Nuevo Archivo", color = cs.primary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nombre (ej. notas.txt)") }, singleLine = true)
                    OutlinedTextField(value = body, onValueChange = { body = it }, label = { Text("Contenido inicial (opcional)") }, minLines = 3)
                }
            },
            confirmButton = {
                Button(onClick = { if (name.isNotBlank()) filesViewModel.createFile(name.trim(), body); onDismissCreateFile() }) { Text("Crear") }
            },
            dismissButton = { TextButton(onClick = onDismissCreateFile) { Text("Cancelar") } }
        )
    }

    if (showManualPath) {
        var pathDraft by remember(currentPath) { mutableStateOf(currentPath) }
        AlertDialog(
            onDismissRequest = onDismissManualPath,
            containerColor = cs.surface,
            title = { Text("Ir a Ruta Exacta", color = cs.primary) },
            text = { OutlinedTextField(value = pathDraft, onValueChange = { pathDraft = it }, label = { Text("Ruta absoluta") }, singleLine = true) },
            confirmButton = {
                Button(onClick = { onNavigateManualPath(pathDraft.trim()); onDismissManualPath() }) { Text("Abrir") }
            },
            dismissButton = { TextButton(onClick = onDismissManualPath) { Text("Cancelar") } }
        )
    }

    if (showCreateArchive) {
        var archiveName by remember { mutableStateOf("paquete_infinity") }
        var format by remember { mutableStateOf(ArchiveFormatOption.ZIP) }
        var level by remember { mutableStateOf(ArchiveCompressionLevel.NORMAL) }
        var splitMb by remember { mutableIntStateOf(0) }
        AlertDialog(
            onDismissRequest = onDismissCreateArchive,
            containerColor = cs.surface,
            title = { Text("Comprimir Selección", color = cs.primary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                    OutlinedTextField(value = archiveName, onValueChange = { archiveName = it }, label = { Text("Nombre del archivo") }, singleLine = true)
                    Text("Formato", style = MaterialTheme.typography.labelMedium, color = cs.primary)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        ArchiveFormatOption.entries.forEach { opt ->
                            OutlinedButton(onClick = { format = opt }) {
                                Text((if (format == opt) "✓ " else "") + opt.label, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                    Text("Nivel de compresión", style = MaterialTheme.typography.labelMedium, color = cs.primary)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        ArchiveCompressionLevel.entries.forEach { lv ->
                            OutlinedButton(onClick = { level = lv }) {
                                Text((if (level == lv) "✓ " else "") + lv.label, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                    Text("Dividir en volúmenes (MB)", style = MaterialTheme.typography.labelMedium, color = cs.primary)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        FileCatalog.splitSizePresetsMb.forEach { mb ->
                            OutlinedButton(onClick = { splitMb = mb }) {
                                Text((if (splitMb == mb) "✓ " else "") + if (mb == 0) "Único" else "${mb}MB", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = { filesViewModel.createArchiveFromSelection(archiveName, format, level, splitMb); onDismissCreateArchive() }) {
                    Text("Comprimir")
                }
            },
            dismissButton = { TextButton(onClick = onDismissCreateArchive) { Text("Cancelar") } }
        )
    }

    if (renameTarget != null) {
        var newName by remember(renameTarget.path) { mutableStateOf(renameTarget.name) }
        AlertDialog(
            onDismissRequest = onDismissRename,
            containerColor = cs.surface,
            title = { Text("Renombrar", color = cs.primary) },
            text = { OutlinedTextField(value = newName, onValueChange = { newName = it }, singleLine = true) },
            confirmButton = {
                Button(onClick = { filesViewModel.renameSingle(renameTarget.path, newName.trim()); onDismissRename() }) { Text("Guardar") }
            },
            dismissButton = { TextButton(onClick = onDismissRename) { Text("Cancelar") } }
        )
    }

    if (contextEntry != null) {
        ModalBottomSheet(onDismissRequest = onDismissContextEntry, containerColor = cs.surface) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(16.dp).navigationBarsPadding()) {
                Text(contextEntry.name, style = MaterialTheme.typography.titleMedium, color = cs.primary, fontWeight = FontWeight.Bold)
                Text(contextEntry.path, style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily), color = cs.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { filesViewModel.stageClipboard(FileClipboardMode.COPY, listOf(contextEntry.path)); onDismissContextEntry() }) { Text("Copiar") }
                    OutlinedButton(onClick = { filesViewModel.stageClipboard(FileClipboardMode.MOVE, listOf(contextEntry.path)); onDismissContextEntry() }) { Text("Cortar") }
                    OutlinedButton(onClick = { onRequestRename(contextEntry); onDismissContextEntry() }) { Text("Renombrar") }
                    OutlinedButton(onClick = { filesViewModel.openPosixEditor(contextEntry); onDismissContextEntry() }) { Text("Permisos POSIX") }
                    if (!contextEntry.isDirectory) {
                        OutlinedButton(onClick = { filesViewModel.computeHashesForEntry(contextEntry); onDismissContextEntry() }) { Text("Hashes CRC/SHA") }
                        OutlinedButton(onClick = { filesViewModel.openHexViewer(contextEntry.path, contextEntry.name, contextEntry.sizeBytes); onDismissContextEntry() }) { Text("Visor Hex") }
                    }
                    if (contextEntry.isArchive) {
                        OutlinedButton(onClick = { filesViewModel.openArchiveBrowser(contextEntry); onDismissContextEntry() }) { Text("Explorar Contenedor") }
                        OutlinedButton(onClick = { filesViewModel.extractArchive(contextEntry.path, null); onDismissContextEntry() }) { Text("Extraer aquí") }
                        OutlinedButton(onClick = { filesViewModel.testArchive(contextEntry.path); onDismissContextEntry() }) { Text("Probar CRC") }
                    }
                    if (contextEntry.name.endsWith(".001")) {
                        OutlinedButton(onClick = { filesViewModel.mergeSplitParts(contextEntry.path); onDismissContextEntry() }) { Text("Unir Volúmenes") }
                    }
                    OutlinedButton(onClick = { onOpenTerminal(contextEntry.parentPath, contextEntry.path); onDismissContextEntry() }) { Text(">_ Terminal") }
                    OutlinedButton(onClick = { onSendToTools(contextEntry.path); onDismissContextEntry() }) { Text("Enviar a Tools") }
                    OutlinedButton(onClick = { onSendToStudio(contextEntry.path); onDismissContextEntry() }) { Text("Abrir en Studio") }
                    OutlinedButton(onClick = { onSendToChat("Analiza este archivo de Archivo:\nRuta: ${contextEntry.path}\nTamaño: ${contextEntry.sizeBytes} B"); onDismissContextEntry() }) { Text("Enviar a Chat") }
                    OutlinedButton(onClick = { filesViewModel.deleteEntries(listOf(contextEntry.path), true); onDismissContextEntry() }) { Text("Papelera") }
                }
            }
        }
    }

    if (hashResult != null) {
        var expected by remember { mutableStateOf("") }
        val matches = expected.isNotBlank() && listOf(hashResult.crc32, hashResult.md5, hashResult.sha1, hashResult.sha256, hashResult.sha512)
            .any { it.equals(expected.trim(), ignoreCase = true) }
        AlertDialog(
            onDismissRequest = filesViewModel::clearHashResult,
            containerColor = cs.surface,
            title = { Text("Hashes Criptográficos", color = cs.primary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text("${hashResult.fileName} (${hashResult.sizeBytes} bytes)", style = MaterialTheme.typography.labelMedium, color = cs.onSurface)
                    HashField("CRC32", hashResult.crc32)
                    HashField("MD5", hashResult.md5)
                    HashField("SHA-1", hashResult.sha1)
                    HashField("SHA-256", hashResult.sha256)
                    HashField("SHA-512", hashResult.sha512)
                    OutlinedTextField(value = expected, onValueChange = { expected = it }, label = { Text("Comparar checksum esperado") }, singleLine = true)
                    if (expected.isNotBlank()) {
                        Text(
                            text = if (matches) "COINCIDE" else "NO COINCIDE",
                            color = if (matches) InfinityOnlineGreen else cs.error,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onSendToChat("Hashes de ${hashResult.fileName}:\nSHA-256: ${hashResult.sha256}\nMD5: ${hashResult.md5}")
                    filesViewModel.clearHashResult()
                }) { Text("Enviar a Chat") }
            },
            dismissButton = { TextButton(onClick = filesViewModel::clearHashResult) { Text("Cerrar") } }
        )
    }

    if (posixTarget != null) {
        var model by remember(posixTarget.path) {
            mutableStateOf(PosixPermissionsModel.fromOctal(posixTarget.permissionsOctal, posixTarget.owner, posixTarget.group))
        }
        var recursive by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = filesViewModel::clearPosixTarget,
            containerColor = cs.surface,
            title = { Text("Editor POSIX (chmod / chown)", color = cs.primary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text("${posixTarget.name} · ${model.toSymbolicString(posixTarget.isDirectory)} (${model.toOctalString()})", style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily), color = cs.primary)
                    PosixTripleRow("Owner", model.ownerRead, model.ownerWrite, model.ownerExec, { model = model.copy(ownerRead = it) }, { model = model.copy(ownerWrite = it) }, { model = model.copy(ownerExec = it) })
                    PosixTripleRow("Group", model.groupRead, model.groupWrite, model.groupExec, { model = model.copy(groupRead = it) }, { model = model.copy(groupWrite = it) }, { model = model.copy(groupExec = it) })
                    PosixTripleRow("Other", model.otherRead, model.otherWrite, model.otherExec, { model = model.copy(otherRead = it) }, { model = model.copy(otherWrite = it) }, { model = model.copy(otherExec = it) })
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = model.suid, onCheckedChange = { model = model.copy(suid = it) }); Text("SUID", style = MaterialTheme.typography.labelSmall)
                        Checkbox(checked = model.sgid, onCheckedChange = { model = model.copy(sgid = it) }); Text("SGID", style = MaterialTheme.typography.labelSmall)
                        Checkbox(checked = model.sticky, onCheckedChange = { model = model.copy(sticky = it) }); Text("Sticky", style = MaterialTheme.typography.labelSmall)
                    }
                    OutlinedTextField(value = model.owner, onValueChange = { model = model.copy(owner = it) }, label = { Text("Owner (uid)") }, singleLine = true)
                    OutlinedTextField(value = model.group, onValueChange = { model = model.copy(group = it) }, label = { Text("Group (gid)") }, singleLine = true)
                    if (posixTarget.isDirectory) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = recursive, onCheckedChange = { recursive = it })
                            Text("Aplicar recursivamente (-R)", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = { filesViewModel.applyPosix(posixTarget, model, recursive) }) { Text("Aplicar") }
            },
            dismissButton = { TextButton(onClick = filesViewModel::clearPosixTarget) { Text("Cancelar") } }
        )
    }

    if (diskUsage != null) {
        AlertDialog(
            onDismissRequest = filesViewModel::clearDiskUsage,
            containerColor = cs.surface,
            title = { Text("Analizador de Espacio en Disco", color = cs.primary) },
            text = {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.height(340.dp)) {
                    items(diskUsage, key = { it.path }) { item ->
                        Column {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(item.name, style = MaterialTheme.typography.labelMedium, color = cs.onSurface)
                                Text("${item.sizeBytes / 1024} KB (${(item.percentOfParent * 100).toInt()}%)", style = MaterialTheme.typography.labelSmall, color = cs.primary)
                            }
                            LinearProgressIndicator(progress = { item.percentOfParent }, color = cs.primary, modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            },
            confirmButton = { Button(onClick = filesViewModel::clearDiskUsage) { Text("Cerrar") } }
        )
    }

    if (trashItems != null) {
        AlertDialog(
            onDismissRequest = filesViewModel::clearTrashSheet,
            containerColor = cs.surface,
            title = { Text("Papelera Local (${trashItems.size})", color = cs.primary) },
            text = {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.height(300.dp)) {
                    if (trashItems.isEmpty()) {
                        item { Text("La papelera está vacía.", color = cs.onSurfaceVariant) }
                    } else {
                        items(trashItems, key = { it.trashName }) { t ->
                            Surface(color = tokens.cardColor, shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, tokens.borderColor)) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(8.dp)) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(t.originalPath.substringAfterLast('/'), style = MaterialTheme.typography.labelMedium, color = cs.onSurface)
                                        Text("${t.sizeBytes / 1024} KB · ${t.originalPath}", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                                    }
                                    TextButton(onClick = { filesViewModel.restoreTrashItem(t) }) { Text("Restaurar") }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = filesViewModel::emptyTrash, colors = ButtonDefaults.buttonColors(containerColor = cs.error)) { Text("Vaciar") }
            },
            dismissButton = { TextButton(onClick = filesViewModel::clearTrashSheet) { Text("Cerrar") } }
        )
    }
}

@Composable
private fun HashField(label: String, hex: String) {
    val cs = MaterialTheme.colorScheme
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = cs.primary)
        Text(hex, style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily), color = cs.onSurface)
    }
}

@Composable
private fun PosixTripleRow(
    title: String,
    r: Boolean, w: Boolean, x: Boolean,
    onR: (Boolean) -> Unit, onW: (Boolean) -> Unit, onX: (Boolean) -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(title, style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(60.dp))
        Checkbox(checked = r, onCheckedChange = onR); Text("R", style = MaterialTheme.typography.labelSmall)
        Checkbox(checked = w, onCheckedChange = onW); Text("W", style = MaterialTheme.typography.labelSmall)
        Checkbox(checked = x, onCheckedChange = onX); Text("X", style = MaterialTheme.typography.labelSmall)
    }
}
