package com.example.ui.screens.browser

import android.net.Uri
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.List
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.BrowserBookmarkEntity
import com.example.data.local.BrowserDownloadEntity
import com.example.data.local.BrowserHistoryEntity
import com.example.domain.model.BrowserTabState
import com.example.ui.theme.InfinityOnlineGreen
import com.example.ui.theme.LocalInfinityTokens
import com.example.ui.theme.MonoFontFamily

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BrowserTabsSheet(
    tabs: List<BrowserTabState>,
    activeTabId: String,
    incognitoLocked: Boolean,
    onUnlockIncognito: () -> Unit,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onTogglePin: (String) -> Unit,
    onAssignGroupContainer: (String, String, String, String) -> Unit,
    onNewTab: (Boolean, String) -> Unit,
    onDismiss: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    var gridMode by remember { mutableStateOf(false) }
    var selectedContainer by remember { mutableStateOf("Personal") }
    val containers = listOf("Personal", "Trabajo", "Taller", "Anónimo")
    val sortedTabs = remember(tabs) { tabs.sortedByDescending { it.isPinned } }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = cs.surface,
        contentColor = cs.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.84f)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Text("Pestañas Abiertas (${tabs.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = cs.primary)
                IconButton(onClick = { gridMode = !gridMode }) {
                    Icon(if (gridMode) Icons.Rounded.List else Icons.Rounded.GridView, contentDescription = "Cambiar vista", tint = cs.primary)
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(bottom = 8.dp)) {
                items(containers) { c ->
                    FilterChip(selected = selectedContainer == c, onClick = { selectedContainer = c }, label = { Text("Contenedor: $c", style = MaterialTheme.typography.labelSmall) })
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
                Button(
                    onClick = { onNewTab(false, selectedContainer); onDismiss() },
                    colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Nueva Pestaña")
                }
                OutlinedButton(
                    onClick = {
                        if (incognitoLocked) onUnlockIncognito() else {
                            onNewTab(true, "Anónimo")
                            onDismiss()
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.VisibilityOff, contentDescription = null, tint = Color(0xFFC084FC), modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (incognitoLocked) "Desbloquear Incóg." else "Incógnito")
                }
            }

            if (gridMode) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    items(sortedTabs, key = { it.id }) { tab ->
                        TabCard(
                            tab = tab,
                            isSelected = tab.id == activeTabId,
                            onClick = { onSelectTab(tab.id); onDismiss() },
                            onClose = { onCloseTab(tab.id) },
                            onPin = { onTogglePin(tab.id) }
                        )
                    }
                }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
                    items(sortedTabs, key = { it.id }) { tab ->
                        TabCard(
                            tab = tab,
                            isSelected = tab.id == activeTabId,
                            onClick = { onSelectTab(tab.id); onDismiss() },
                            onClose = { onCloseTab(tab.id) },
                            onPin = { onTogglePin(tab.id) },
                            extraContent = {
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf("General" to "#FFD400", "Dev" to "#38BDF8", "Privado" to "#C084FC").forEach { (grp, hex) ->
                                        FilterChip(
                                            selected = tab.groupName == grp,
                                            onClick = { onAssignGroupContainer(tab.id, grp, hex, tab.containerProfile) },
                                            label = { Text(grp, style = MaterialTheme.typography.labelSmall) }
                                        )
                                    }
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TabCard(
    tab: BrowserTabState,
    isSelected: Boolean,
    onClick: () -> Unit,
    onClose: () -> Unit,
    onPin: () -> Unit,
    extraContent: (@Composable () -> Unit)? = null
) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current
    val groupColor = runCatching { Color(android.graphics.Color.parseColor(tab.groupColorHex)) }.getOrDefault(cs.primary)
    Surface(
        color = if (isSelected) tokens.cardColor else cs.surfaceVariant,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, if (isSelected) cs.primary else groupColor.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (tab.isIncognito) {
                    Icon(Icons.Rounded.VisibilityOff, contentDescription = "Incógnito", tint = Color(0xFFC084FC), modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(tab.title, style = MaterialTheme.typography.labelLarge, color = cs.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${tab.groupName} · ${tab.containerProfile} · ${tab.url}", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                IconButton(onClick = onPin, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Rounded.PushPin, contentDescription = "Fijar pestaña", tint = if (tab.isPinned) cs.primary else cs.onSurfaceVariant, modifier = Modifier.size(15.dp))
                }
                IconButton(onClick = onClose, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Cerrar pestaña", tint = cs.onSurfaceVariant, modifier = Modifier.size(16.dp))
                }
            }
            extraContent?.invoke()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowserBookmarksSheet(
    bookmarks: List<BrowserBookmarkEntity>,
    currentUrl: String,
    onOpenUrl: (String) -> Unit,
    onToggleCurrentBookmark: (String, String) -> Unit,
    onDeleteBookmark: (String) -> Unit,
    onExportBookmarks: (Uri, Boolean) -> Unit,
    onImportBookmarks: (Uri) -> Unit,
    onDismiss: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current
    var folderInput by remember { mutableStateOf("Marcadores") }
    var tagsInput by remember { mutableStateOf("") }
    var selectedFolder by remember { mutableStateOf("Todos") }
    var exportAsHtml by remember { mutableStateOf(true) }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/html")) { uri ->
        if (uri != null) onExportBookmarks(uri, exportAsHtml)
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onImportBookmarks(uri)
    }

    val folders = remember(bookmarks) {
        listOf("Todos") + bookmarks.map { it.folderName.ifBlank { "Marcadores" } }.distinct().sorted()
    }
    val visible = remember(bookmarks, selectedFolder) {
        if (selectedFolder == "Todos") bookmarks else bookmarks.filter { it.folderName == selectedFolder }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = cs.surface, contentColor = cs.onSurface) {
        Column(modifier = Modifier.fillMaxWidth().fillMaxHeight(0.8f).navigationBarsPadding().padding(horizontal = 16.dp)) {
            Text("Marcadores (${bookmarks.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = cs.primary)
            Spacer(modifier = Modifier.height(6.dp))
            if (currentUrl.startsWith("http")) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = folderInput, onValueChange = { folderInput = it }, label = { Text("Carpeta") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = tagsInput, onValueChange = { tagsInput = it }, label = { Text("Tags") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Spacer(modifier = Modifier.height(6.dp))
                Button(
                    onClick = { onToggleCurrentBookmark(folderInput.ifBlank { "Marcadores" }, tagsInput) },
                    colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Bookmark, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Guardar o quitar página actual")
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(vertical = 8.dp)) {
                OutlinedButton(onClick = { exportAsHtml = true; exportLauncher.launch("infinity_bookmarks.html") }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Exp .HTML", style = MaterialTheme.typography.labelSmall)
                }
                OutlinedButton(onClick = { exportAsHtml = false; exportLauncher.launch("infinity_bookmarks.json") }, modifier = Modifier.weight(1f)) {
                    Text("Exp .JSON", style = MaterialTheme.typography.labelSmall)
                }
                OutlinedButton(onClick = { importLauncher.launch(arrayOf("text/html", "application/json", "*/*")) }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Importar", style = MaterialTheme.typography.labelSmall)
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(bottom = 8.dp)) {
                items(folders) { f ->
                    FilterChip(selected = selectedFolder == f, onClick = { selectedFolder = f }, label = { Text(f) })
                }
            }

            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
                items(visible, key = { it.id }) { bm ->
                    Surface(color = tokens.cardColor, shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, tokens.borderColor), modifier = Modifier.fillMaxWidth().clickable { onOpenUrl(bm.url); onDismiss() }) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(10.dp)) {
                            Icon(Icons.Rounded.Bookmark, contentDescription = null, tint = cs.primary, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(bm.title, style = MaterialTheme.typography.labelLarge, color = cs.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${bm.folderName} · ${bm.url}", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            IconButton(onClick = { onDeleteBookmark(bm.id) }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Borrar marcador", tint = cs.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowserHistorySheet(
    history: List<BrowserHistoryEntity>,
    onOpenUrl: (String) -> Unit,
    onClearHistory: () -> Unit,
    onDismiss: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current
    var query by remember { mutableStateOf("") }
    val filtered = remember(history, query) {
        if (query.isBlank()) history else history.filter { it.title.contains(query, true) || it.url.contains(query, true) }
    }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = cs.surface, contentColor = cs.onSurface) {
        Column(modifier = Modifier.fillMaxWidth().fillMaxHeight(0.76f).navigationBarsPadding().padding(horizontal = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Text("Historial (${history.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = cs.primary)
                OutlinedButton(onClick = onClearHistory) { Text("Limpiar") }
            }
            OutlinedTextField(value = query, onValueChange = { query = it }, label = { Text("Filtrar historial...") }, singleLine = true, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
                items(filtered, key = { it.id }) { item ->
                    Surface(color = tokens.cardColor, shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, tokens.borderColor), modifier = Modifier.fillMaxWidth().clickable { onOpenUrl(item.url); onDismiss() }) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(10.dp)) {
                            Icon(Icons.Rounded.History, contentDescription = null, tint = cs.primary, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(item.title, style = MaterialTheme.typography.labelLarge, color = cs.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(item.url, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowserDownloadsSheet(
    downloads: List<BrowserDownloadEntity>,
    onStartManualDownload: (String) -> Unit,
    onPauseOrDelete: (BrowserDownloadEntity, Boolean) -> Unit,
    onOpenInFiles: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current
    var manualUrl by remember { mutableStateOf("") }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = cs.surface, contentColor = cs.onSurface) {
        Column(modifier = Modifier.fillMaxWidth().fillMaxHeight(0.82f).navigationBarsPadding().padding(horizontal = 16.dp)) {
            Text("Gestor de Descargas Multihilo", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = cs.primary)
            Text("Segmentación Range 1..16 hilos · Auto-enrutamiento a Archivo/Tools · MD5/SHA-1/SHA-256", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(value = manualUrl, onValueChange = { manualUrl = it }, label = { Text("URL directa a descargar...") }, singleLine = true, modifier = Modifier.weight(1f))
                Button(
                    onClick = {
                        if (manualUrl.isNotBlank()) {
                            onStartManualDownload(manualUrl.trim())
                            manualUrl = ""
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary)
                ) { Text("Bajar") }
            }
            Spacer(modifier = Modifier.height(10.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
                items(downloads, key = { it.id }) { dl ->
                    val progress = if (dl.totalBytes > 0) (dl.downloadedBytes.toFloat() / dl.totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
                    Surface(color = tokens.cardColor, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, cs.primary.copy(alpha = 0.4f)), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(dl.fileName, style = MaterialTheme.typography.labelLarge, color = cs.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${dl.status} · ${dl.threads} hilos · Carpeta: ${dl.folderCategory}", style = MaterialTheme.typography.labelSmall, color = if (dl.status == "COMPLETADO") InfinityOnlineGreen else cs.primary)
                                }
                                if (dl.status == "DESCARGANDO") {
                                    IconButton(onClick = { onPauseOrDelete(dl, false) }) {
                                        Icon(Icons.Rounded.Pause, contentDescription = "Pausar", tint = cs.primary)
                                    }
                                }
                                IconButton(onClick = { onPauseOrDelete(dl, true) }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Eliminar", tint = cs.onSurfaceVariant)
                                }
                            }
                            if (dl.totalBytes > 0 && dl.status != "COMPLETADO") {
                                LinearProgressIndicator(progress = { progress }, color = cs.primary, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp))
                            }
                            if (dl.sha256.isNotBlank()) {
                                HorizontalDivider(color = tokens.borderColor, modifier = Modifier.padding(vertical = 4.dp))
                                Text("SHA-256: ${dl.sha256.take(28)}…", style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily), color = cs.onSurfaceVariant)
                                Text("MD5: ${dl.md5.take(20)}… · SHA-1: ${dl.sha1.take(20)}…", style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily), color = cs.onSurfaceVariant)
                            }
                            if (dl.status == "COMPLETADO") {
                                Spacer(modifier = Modifier.height(6.dp))
                                OutlinedButton(onClick = { onOpenInFiles("archivo_downloads/${dl.folderCategory}"); onDismiss() }) {
                                    Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = cs.primary, modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Abrir en Archivo")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
