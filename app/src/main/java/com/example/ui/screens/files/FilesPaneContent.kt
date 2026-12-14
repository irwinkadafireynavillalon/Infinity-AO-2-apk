package com.example.ui.screens.files

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.domain.model.FileCatalog
import com.example.domain.model.FileCategoryFilter
import com.example.domain.model.FileEntryItem
import com.example.domain.model.FilePaneTab
import com.example.domain.model.FileSortMode
import com.example.domain.model.FileViewLayout
import com.example.ui.theme.InfinityOnlineGreen
import com.example.ui.theme.LocalInfinityTokens
import com.example.ui.theme.MonoFontFamily
import java.io.File

@Composable
fun FilesSinglePaneView(
    tab: FilePaneTab,
    isFocusedPane: Boolean,
    sortMode: FileSortMode,
    viewLayout: FileViewLayout,
    selectedPaths: Set<String>,
    categoryFilter: FileCategoryFilter = FileCategoryFilter.ALL,
    onFocusPane: () -> Unit,
    onCycleSort: () -> Unit,
    onNavigateUp: () -> Unit,
    onNavigatePath: (String) -> Unit,
    onToggleSelect: (String) -> Unit,
    onOpenEntry: (FileEntryItem) -> Unit,
    onMoreEntry: (FileEntryItem) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current
    val visibleEntries = remember(tab.entries, categoryFilter) {
        tab.entries.filter { FileCatalog.matchesCategory(it, categoryFilter) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .clickable(onClick = onFocusPane)
    ) {
        // Breadcrumbs + Mount ro/rw + Sort bar
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            IconButton(onClick = { onFocusPane(); onNavigateUp() }, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Rounded.ArrowUpward, contentDescription = "Subir carpeta", tint = cs.primary, modifier = Modifier.size(18.dp))
            }
            val segments = buildBreadcrumbs(tab.currentPath)
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(segments, key = { it.second }) { (label, fullPath) ->
                    Surface(
                        color = if (isFocusedPane) cs.primary.copy(alpha = 0.14f) else tokens.cardColor,
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable {
                            onFocusPane()
                            onNavigatePath(fullPath)
                        }
                    ) {
                        Text(label, style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily), color = cs.primary, modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp))
                    }
                }
            }
            Surface(
                color = tokens.cardColor,
                shape = RoundedCornerShape(6.dp),
                border = BorderStroke(1.dp, tokens.borderColor),
                modifier = Modifier.padding(start = 6.dp).clip(RoundedCornerShape(6.dp)).clickable(onClick = onCycleSort)
            ) {
                Text(sortMode.label, style = MaterialTheme.typography.labelSmall, color = cs.onSurface, modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp))
            }
        }
        Text(
            text = "Montaje: ${tab.mountSummary} · ${visibleEntries.size}/${tab.entries.size} elementos (${categoryFilter.label})",
            style = MaterialTheme.typography.labelSmall,
            color = cs.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
        )

        if (tab.entries.isEmpty()) {
            Text(
                text = "Carpeta vacía.",
                style = MaterialTheme.typography.bodyMedium,
                color = cs.onSurfaceVariant,
                modifier = Modifier.padding(20.dp)
            )
        } else if (visibleEntries.isEmpty()) {
            Text(
                text = "Sin elementos para el filtro '${categoryFilter.label}'.",
                style = MaterialTheme.typography.bodyMedium,
                color = cs.onSurfaceVariant,
                modifier = Modifier.padding(20.dp)
            )
        } else if (viewLayout == FileViewLayout.GRID) {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(112.dp),
                contentPadding = PaddingValues(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(visibleEntries, key = { it.path }) { entry ->
                    val isSel = entry.path in selectedPaths
                    Surface(
                        color = if (isSel) cs.primary.copy(alpha = 0.18f) else tokens.cardColor,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, if (isSel) cs.primary else tokens.borderColor),
                        modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable { onFocusPane(); onOpenEntry(entry) }
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(10.dp)
                        ) {
                            FileEntryThumbnailOrIcon(entry = entry, sizeDp = 64.dp, cornerDp = 10.dp)
                            Text(
                                entry.name,
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                if (entry.isDirectory) "Carpeta" else formatReadableBytes(entry.sizeBytes),
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(visibleEntries, key = { it.path }) { entry ->
                    FileEntryListRow(
                        entry = entry,
                        isSelected = entry.path in selectedPaths,
                        onClick = { onFocusPane(); onOpenEntry(entry) },
                        onLongClick = { onFocusPane(); onToggleSelect(entry.path) },
                        onToggleSelect = { onFocusPane(); onToggleSelect(entry.path) },
                        onMoreClick = { onFocusPane(); onMoreEntry(entry) }
                    )
                }
            }
        }
    }
}

@Composable
fun FilesSearchResultsList(
    entries: List<FileEntryItem>,
    onCloseSearch: () -> Unit,
    onOpenEntry: (FileEntryItem) -> Unit,
    onMoreEntry: (FileEntryItem) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    Column(modifier = Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)) {
            Text("Resultados de búsqueda (${entries.size})", style = MaterialTheme.typography.titleSmall, color = cs.primary, modifier = Modifier.weight(1f))
            IconButton(onClick = onCloseSearch) {
                Icon(Icons.Rounded.Close, contentDescription = "Cerrar búsqueda", tint = cs.onSurfaceVariant)
            }
        }
        LazyColumn(contentPadding = PaddingValues(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(entries, key = { it.path }) { entry ->
                FileEntryListRow(
                    entry = entry,
                    isSelected = false,
                    onClick = { onOpenEntry(entry) },
                    onLongClick = { onMoreEntry(entry) },
                    onToggleSelect = {},
                    onMoreClick = { onMoreEntry(entry) }
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FileEntryListRow(
    entry: FileEntryItem,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggleSelect: () -> Unit,
    onMoreClick: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current
    Surface(
        color = if (isSelected) cs.primary.copy(alpha = 0.16f) else tokens.cardColor,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, if (isSelected) cs.primary else tokens.borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) {
            Checkbox(
                checked = isSelected,
                onCheckedChange = { onToggleSelect() },
                colors = CheckboxDefaults.colors(checkedColor = cs.primary),
                modifier = Modifier.size(32.dp)
            )
            Spacer(Modifier.width(4.dp))
            FileEntryThumbnailOrIcon(entry = entry, sizeDp = 42.dp, cornerDp = 8.dp)
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.name + if (entry.isSymlink && entry.symlinkTarget.isNotBlank()) " -> ${entry.symlinkTarget}" else "",
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onSurface,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val sizeLabel = if (entry.isDirectory) "Carpeta" else formatReadableBytes(entry.sizeBytes)
                Text(
                    text = "$sizeLabel · ${entry.permissionsSymbolic} (${entry.permissionsOctal}) · ${entry.owner}:${entry.group}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onMoreClick, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Rounded.MoreVert, contentDescription = "Opciones", tint = cs.onSurfaceVariant, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun FileEntryThumbnailOrIcon(
    entry: FileEntryItem,
    sizeDp: Dp,
    cornerDp: Dp
) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current
    val context = LocalContext.current
    val ext = entry.extension.lowercase()
    val isImage = !entry.isDirectory && ext in FileCatalog.imageExtensions

    if (isImage) {
        val fileObj = remember(entry.path) { File(entry.path) }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(sizeDp)
                .clip(RoundedCornerShape(cornerDp))
                .background(cs.surfaceVariant.copy(alpha = 0.5f))
                .testTag("file_image_thumb_${entry.name}")
        ) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(fileObj)
                    .crossfade(true)
                    .build(),
                contentDescription = "Miniatura de ${entry.name}",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Surface(
                color = Color.Black.copy(alpha = 0.58f),
                shape = RoundedCornerShape(4.dp),
                modifier = Modifier.align(Alignment.BottomEnd).padding(2.dp)
            ) {
                Text(
                    text = ext.uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 3.dp, vertical = 1.dp)
                )
            }
        }
    } else {
        val tint = when {
            entry.isDirectory -> cs.primary
            ext in FileCatalog.apkExtensions -> InfinityOnlineGreen
            ext in setOf("mp4", "mkv", "webm", "3gp") -> Color(0xFF38BDF8)
            ext in setOf("mp3", "wav", "ogg", "m4a", "flac") -> Color(0xFFF472B6)
            entry.isArchive -> cs.primary
            else -> cs.onSurface
        }
        Surface(
            color = tint.copy(alpha = 0.12f),
            shape = RoundedCornerShape(cornerDp),
            border = BorderStroke(1.dp, tokens.borderColor),
            modifier = Modifier.size(sizeDp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = iconForEntry(entry),
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(sizeDp * 0.55f)
                )
            }
        }
    }
}

private fun formatReadableBytes(bytes: Long): String = when {
    bytes >= 1_048_576L -> "${bytes / 1_048_576L} MB"
    bytes >= 1024L -> "${bytes / 1024L} KB"
    else -> "$bytes B"
}

private fun iconForEntry(entry: FileEntryItem): ImageVector {
    val ext = entry.extension.lowercase()
    return when {
        entry.isDirectory -> Icons.Rounded.Folder
        ext in FileCatalog.apkExtensions -> Icons.Rounded.Android
        entry.isArchive || ext in FileCatalog.archiveExtensions -> Icons.Rounded.Archive
        ext in FileCatalog.imageExtensions -> Icons.Rounded.Image
        ext in setOf("mp4", "mkv", "webm", "3gp") -> Icons.Rounded.Movie
        ext in setOf("mp3", "wav", "ogg", "m4a", "flac") -> Icons.Rounded.AudioFile
        ext in FileCatalog.textExtensions -> Icons.Rounded.Code
        else -> Icons.Rounded.InsertDriveFile
    }
}

private fun buildBreadcrumbs(path: String): List<Pair<String, String>> {
    if (path == "/" || path.isBlank()) return listOf("/" to "/")
    val parts = path.trim('/').split('/').filter { it.isNotBlank() }
    val out = mutableListOf("/" to "/")
    var acc = ""
    parts.forEach { p ->
        acc += "/$p"
        out.add(p to acc)
    }
    return out
}
