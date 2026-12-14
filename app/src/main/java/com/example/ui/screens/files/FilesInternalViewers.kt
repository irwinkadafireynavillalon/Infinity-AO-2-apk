package com.example.ui.screens.files

import android.content.Intent
import android.media.MediaMetadataRetriever
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ZoomIn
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.domain.model.ActiveFileViewer
import com.example.ui.FilesViewModel
import com.example.ui.theme.InfinityOnlineGreen
import com.example.ui.theme.LocalInfinityTokens
import com.example.ui.theme.MonoFontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun FilesInternalViewerDialog(
    viewer: ActiveFileViewer,
    filesViewModel: FilesViewModel,
    onSendToChat: (payload: String) -> Unit,
    onSendToStudio: (filePath: String) -> Unit,
    onSendToTools: (filePath: String) -> Unit
) {
    Dialog(
        onDismissRequest = filesViewModel::closeViewer,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        val cs = MaterialTheme.colorScheme
        Surface(
            color = cs.background,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            when (viewer) {
                is ActiveFileViewer.TextEditor -> TextEditorViewer(
                    viewer = viewer,
                    onSave = { newText -> filesViewModel.saveTextEditor(viewer.filePath, newText) },
                    onSendToStudio = { onSendToStudio(viewer.filePath) },
                    onSendToChat = onSendToChat,
                    onClose = filesViewModel::closeViewer
                )

                is ActiveFileViewer.HexViewer -> HexDumpViewer(
                    viewer = viewer,
                    onChangeOffset = { nextOffset ->
                        filesViewModel.openHexViewer(
                            path = viewer.filePath,
                            name = viewer.fileName,
                            totalSize = viewer.totalSizeBytes,
                            offset = nextOffset
                        )
                    },
                    onSendToChat = onSendToChat,
                    onClose = filesViewModel::closeViewer
                )

                is ActiveFileViewer.ApkInspector -> ApkArchiveViewer(
                    viewer = viewer,
                    onInspectZip = {
                        filesViewModel.extractArchive(viewer.info.filePath, emptySet())
                    },
                    onSendToTools = { onSendToTools(viewer.info.filePath) },
                    onSendToChat = onSendToChat,
                    onClose = filesViewModel::closeViewer
                )

                is ActiveFileViewer.MediaPreview -> MediaFilePreviewViewer(
                    viewer = viewer,
                    onSendToTools = { onSendToTools(viewer.filePath) },
                    onSendToChat = onSendToChat,
                    onClose = filesViewModel::closeViewer
                )

                is ActiveFileViewer.ArchiveBrowser -> ArchiveBrowserViewer(
                    viewer = viewer,
                    onExtract = { selected -> filesViewModel.extractArchive(viewer.archivePath, selected) },
                    onTestCrc = { filesViewModel.testArchive(viewer.archivePath) },
                    onDeleteZipEntries = { selected ->
                        filesViewModel.modifyZipEntries(viewer.archivePath, selected, null)
                    },
                    onSendToTools = { onSendToTools(viewer.archivePath) },
                    onSendToChat = onSendToChat,
                    onClose = filesViewModel::closeViewer
                )
            }
        }
    }
}

@Composable
private fun ViewerTopHeader(
    title: String,
    subtitle: String,
    onClose: () -> Unit,
    trailing: @Composable () -> Unit = {}
) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current
    Column(modifier = Modifier.fillMaxWidth().background(cs.surface)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = cs.primary, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily), color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            trailing()
            IconButton(onClick = onClose, modifier = Modifier.testTag("files_viewer_close_button")) {
                Icon(Icons.Rounded.Close, contentDescription = "Cerrar visor", tint = cs.primary)
            }
        }
        HorizontalDivider(color = tokens.borderColor)
    }
}

@Composable
private fun TextEditorViewer(
    viewer: ActiveFileViewer.TextEditor,
    onSave: (String) -> Unit,
    onSendToStudio: () -> Unit,
    onSendToChat: (String) -> Unit,
    onClose: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current
    var text by remember(viewer.filePath, viewer.content) { mutableStateOf(viewer.content) }
    var wrapLines by remember { mutableStateOf(false) }
    var showSearch by remember { mutableStateOf(false) }
    var findQuery by remember { mutableStateOf("") }

    val lineCount = remember(text) { text.count { it == '\n' } + 1 }
    val matchCount = remember(text, findQuery) {
        if (findQuery.isBlank()) 0
        else Regex(Regex.escape(findQuery), RegexOption.IGNORE_CASE).findAll(text).count()
    }
    val verticalScroll = rememberScrollState()
    val horizontalScroll = rememberScrollState()

    Column(modifier = Modifier.fillMaxSize()) {
        ViewerTopHeader(
            title = viewer.fileName,
            subtitle = "$lineCount líneas · ${text.length} chars · ${viewer.filePath}",
            onClose = onClose
        ) {
            FilterChip(
                selected = wrapLines,
                onClick = { wrapLines = !wrapLines },
                label = { Text("Wrap", style = MaterialTheme.typography.labelSmall) }
            )
            IconButton(onClick = { showSearch = !showSearch }) {
                Icon(Icons.Rounded.Search, contentDescription = "Buscar en archivo", tint = if (showSearch) cs.primary else cs.onSurfaceVariant)
            }
            IconButton(onClick = { onSave(text) }, modifier = Modifier.testTag("files_text_save_button")) {
                Icon(Icons.Rounded.Save, contentDescription = "Guardar cambios", tint = InfinityOnlineGreen)
            }
        }

        if (showSearch) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().background(cs.surface).padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                OutlinedTextField(
                    value = findQuery,
                    onValueChange = { findQuery = it },
                    placeholder = { Text("Buscar texto...") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Text("$matchCount coin.", style = MaterialTheme.typography.labelMedium, color = cs.primary)
            }
        }

        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(verticalScroll)
                .padding(8.dp)
        ) {
            val gutterText = remember(lineCount) { (1..lineCount).joinToString("\n") }
            Text(
                text = gutterText,
                style = TextStyle(
                    fontFamily = MonoFontFamily,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    color = cs.onSurfaceVariant.copy(alpha = 0.7f)
                ),
                modifier = Modifier.padding(end = 10.dp)
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .then(if (!wrapLines) Modifier.horizontalScroll(horizontalScroll) else Modifier)
            ) {
                BasicTextField(
                    value = text,
                    onValueChange = { text = it },
                    textStyle = TextStyle(
                        fontFamily = MonoFontFamily,
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        color = cs.onSurface
                    ),
                    cursorBrush = SolidColor(cs.primary),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        HorizontalDivider(color = tokens.borderColor)
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().background(cs.surface).padding(10.dp)
        ) {
            Button(
                onClick = { onSave(text) },
                colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Guardar")
            }
            OutlinedButton(onClick = onSendToStudio, modifier = Modifier.weight(1f)) {
                Icon(Icons.Rounded.Code, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Studio")
            }
            OutlinedButton(
                onClick = { onSendToChat("Archivo `${viewer.fileName}` (${viewer.filePath}):\n```\n${text.take(2500)}\n```") },
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.ChatBubbleOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Chat")
            }
        }
    }
}

@Composable
private fun HexDumpViewer(
    viewer: ActiveFileViewer.HexViewer,
    onChangeOffset: (Long) -> Unit,
    onSendToChat: (String) -> Unit,
    onClose: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current
    val horizontalScroll = rememberScrollState()

    Column(modifier = Modifier.fillMaxSize()) {
        ViewerTopHeader(
            title = "Visor Hex · ${viewer.fileName}",
            subtitle = "Offset 0x${viewer.offset.toString(16)} · Total ${viewer.totalSizeBytes} bytes",
            onClose = onClose
        )

        LazyColumn(
            contentPadding = PaddingValues(10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
            modifier = Modifier.weight(1f).fillMaxWidth().horizontalScroll(horizontalScroll)
        ) {
            items(viewer.hexLines) { line ->
                Text(
                    text = line,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = MonoFontFamily,
                        fontSize = 11.5.sp
                    ),
                    color = cs.onSurface
                )
            }
        }

        HorizontalDivider(color = tokens.borderColor)
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().background(cs.surface).padding(10.dp)
        ) {
            OutlinedButton(onClick = { onChangeOffset(0L) }, enabled = viewer.offset > 0L) {
                Text("Inicio")
            }
            OutlinedButton(
                onClick = { onChangeOffset((viewer.offset - 2048L).coerceAtLeast(0L)) },
                enabled = viewer.offset > 0L
            ) {
                Text("-2 KB")
            }
            OutlinedButton(
                onClick = { onChangeOffset(viewer.offset + 2048L) },
                enabled = viewer.offset + 2048L < viewer.totalSizeBytes
            ) {
                Text("+2 KB")
            }
            Spacer(Modifier.weight(1f))
            Button(
                onClick = {
                    val sample = viewer.hexLines.take(24).joinToString("\n")
                    onSendToChat("Volcado Hex de `${viewer.fileName}` (offset 0x${viewer.offset.toString(16)}):\n```\n$sample\n```")
                },
                colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary)
            ) {
                Text("Analizar en Chat")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ApkArchiveViewer(
    viewer: ActiveFileViewer.ApkInspector,
    onInspectZip: () -> Unit,
    onSendToTools: () -> Unit,
    onSendToChat: (String) -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current
    val info = viewer.info

    Column(modifier = Modifier.fillMaxSize()) {
        ViewerTopHeader(
            title = info.appName,
            subtitle = "${info.packageName} · v${info.versionName} (${info.versionCode})",
            onClose = onClose
        )

        LazyColumn(
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f).fillMaxWidth()
        ) {
            item {
                Surface(
                    color = tokens.cardColor,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, tokens.borderColor),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Android, contentDescription = null, tint = InfinityOnlineGreen, modifier = Modifier.size(22.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Manifiesto APK / Paquete", style = MaterialTheme.typography.titleSmall, color = cs.primary, fontWeight = FontWeight.Bold)
                        }
                        Text("Paquete: ${info.packageName}", style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily), color = cs.onSurface)
                        Text("Versión: ${info.versionName} (Code ${info.versionCode})", style = MaterialTheme.typography.bodySmall, color = cs.onSurface)
                        Text("minSdk ${info.minSdk} · targetSdk ${info.targetSdk}", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                        Text("SHA-256: ${info.sha256}", style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily), color = cs.primary)
                    }
                }
            }

            item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (viewer.shareUri != null) {
                        Button(
                            onClick = {
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "application/vnd.android.package-archive"
                                    putExtra(Intent.EXTRA_STREAM, viewer.shareUri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(intent, "Compartir / Instalar APK"))
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary)
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Compartir APK")
                        }
                    }
                    OutlinedButton(onClick = onSendToTools) {
                        Icon(Icons.Rounded.Build, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Bóveda Tools")
                    }
                    OutlinedButton(
                        onClick = {
                            onSendToChat("APK analizado: ${info.appName} (${info.packageName}) v${info.versionName}, targetSdk ${info.targetSdk}, ${info.permissions.size} permisos. SHA-256: ${info.sha256}")
                        }
                    ) {
                        Icon(Icons.Rounded.ChatBubbleOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Enviar a Chat")
                    }
                }
            }

            item {
                Text("Permisos solicitados (${info.permissions.size})", style = MaterialTheme.typography.titleSmall, color = cs.primary, fontWeight = FontWeight.Bold)
            }

            items(info.permissions) { perm ->
                Surface(
                    color = cs.surface,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, tokens.borderColor),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = perm,
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
                        color = cs.onSurface,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun MediaFilePreviewViewer(
    viewer: ActiveFileViewer.MediaPreview,
    onSendToTools: () -> Unit,
    onSendToChat: (String) -> Unit,
    onClose: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current
    var zoom by remember { mutableFloatStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }
    var mediaDetails by remember(viewer.filePath) { mutableStateOf(viewer.dimensionsOrInfo) }

    LaunchedEffect(viewer.filePath, viewer.isVideo) {
        if (viewer.isVideo) {
            mediaDetails = withContext(Dispatchers.IO) {
                runCatching {
                    val mmr = MediaMetadataRetriever()
                    mmr.setDataSource(viewer.filePath)
                    val durMs = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                    val w = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                    val h = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                    val mime = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE) ?: "multimedia"
                    mmr.release()
                    val secs = durMs / 1000L
                    val res = if (!w.isNullOrBlank() && !h.isNullOrBlank()) "${w}x${h} px · " else ""
                    "$res$mime · Duración ${secs}s"
                }.getOrDefault(viewer.dimensionsOrInfo)
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        ViewerTopHeader(
            title = viewer.fileName,
            subtitle = mediaDetails,
            onClose = onClose
        ) {
            if (!viewer.isVideo) {
                IconButton(onClick = { zoom = if (zoom >= 2.5f) 1f else zoom + 0.75f; if (zoom == 1f) panOffset = Offset.Zero }) {
                    Icon(Icons.Rounded.ZoomIn, contentDescription = "Alternar zoom", tint = cs.primary)
                }
            }
        }

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(cs.background)
                .pointerInput(viewer.filePath, viewer.isVideo) {
                    if (!viewer.isVideo) {
                        detectTransformGestures { _, pan, gestureZoom, _ ->
                            val nextZoom = (zoom * gestureZoom).coerceIn(1f, 5f)
                            zoom = nextZoom
                            panOffset = if (nextZoom > 1f) panOffset + pan else Offset.Zero
                        }
                    }
                }
        ) {
            if (!viewer.isVideo) {
                AsyncImage(
                    model = File(viewer.filePath),
                    contentDescription = viewer.fileName,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer(
                            scaleX = zoom,
                            scaleY = zoom,
                            translationX = panOffset.x,
                            translationY = panOffset.y
                        )
                )
            } else {
                val isAudio = viewer.fileName.substringAfterLast('.', "").lowercase() in setOf("mp3", "wav", "ogg", "m4a", "flac")
                Surface(
                    color = tokens.cardColor,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, tokens.borderColor),
                    modifier = Modifier.padding(20.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(24.dp)
                    ) {
                        Icon(
                            imageVector = if (isAudio) Icons.Rounded.AudioFile else Icons.Rounded.Movie,
                            contentDescription = null,
                            tint = cs.primary,
                            modifier = Modifier.size(56.dp)
                        )
                        Text(viewer.fileName, style = MaterialTheme.typography.titleMedium, color = cs.onSurface, fontWeight = FontWeight.Bold)
                        Text(mediaDetails, style = MaterialTheme.typography.bodyMedium, color = cs.primary)
                        Text(viewer.exifSummary, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                    }
                }
            }
        }

        HorizontalDivider(color = tokens.borderColor)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().background(cs.surface).padding(10.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(viewer.exifSummary, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (!viewer.isVideo) {
                    Text("Zoom ${String.format("%.1f", zoom)}x (pellizca para acercar)", style = MaterialTheme.typography.labelSmall, color = cs.primary)
                }
            }
            OutlinedButton(onClick = onSendToTools) { Text("Tools") }
            Button(
                onClick = { onSendToChat("Multimedia `${viewer.fileName}` (${mediaDetails}): ${viewer.filePath}") },
                colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary)
            ) {
                Text("Chat")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ArchiveBrowserViewer(
    viewer: ActiveFileViewer.ArchiveBrowser,
    onExtract: (Set<String>?) -> Unit,
    onTestCrc: () -> Unit,
    onDeleteZipEntries: (Set<String>) -> Unit,
    onSendToTools: () -> Unit,
    onSendToChat: (String) -> Unit,
    onClose: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current
    var selectedEntries by remember(viewer.archivePath, viewer.entries) { mutableStateOf<Set<String>>(emptySet()) }
    val isZipFamily = remember(viewer.archiveName) {
        val ext = viewer.archiveName.substringAfterLast('.', "").lowercase()
        ext in setOf("zip", "apk", "apks", "xapk", "aab", "jar")
    }

    Column(modifier = Modifier.fillMaxSize()) {
        ViewerTopHeader(
            title = viewer.archiveName,
            subtitle = "${viewer.entries.size} entradas · ${viewer.archivePath}",
            onClose = onClose
        )

        if (viewer.note.isNotBlank()) {
            Surface(
                color = tokens.cardColor,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, cs.primary.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Text(viewer.note, style = MaterialTheme.typography.bodySmall, color = cs.onSurface, modifier = Modifier.padding(10.dp))
            }
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            if (viewer.entries.isNotEmpty()) {
                Button(
                    onClick = { onExtract(null) },
                    colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Rounded.FolderZip, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Extraer Todo", style = MaterialTheme.typography.labelMedium)
                }
                if (selectedEntries.isNotEmpty()) {
                    OutlinedButton(
                        onClick = { onExtract(selectedEntries) },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text("Extraer Sel. (${selectedEntries.size})", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
            if (isZipFamily) {
                OutlinedButton(
                    onClick = onTestCrc,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Test CRC", style = MaterialTheme.typography.labelMedium)
                }
                if (selectedEntries.isNotEmpty()) {
                    OutlinedButton(
                        onClick = {
                            onDeleteZipEntries(selectedEntries)
                            selectedEntries = emptySet()
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Rounded.Delete, contentDescription = null, tint = cs.error, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Eliminar del ZIP", style = MaterialTheme.typography.labelMedium, color = cs.error)
                    }
                }
            }
            OutlinedButton(onClick = onSendToTools, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)) {
                Text("Tools", style = MaterialTheme.typography.labelMedium)
            }
            OutlinedButton(
                onClick = { onSendToChat("Contenedor `${viewer.archiveName}` (${viewer.entries.size} entradas): ${viewer.archivePath}") },
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Text("Chat", style = MaterialTheme.typography.labelMedium)
            }
        }

        HorizontalDivider(color = tokens.borderColor)

        LazyColumn(
            contentPadding = PaddingValues(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.weight(1f).fillMaxWidth()
        ) {
            if (viewer.entries.isEmpty()) {
                item {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth().padding(24.dp)
                    ) {
                        Icon(Icons.Rounded.Archive, contentDescription = null, tint = cs.primary, modifier = Modifier.size(44.dp))
                        Spacer(Modifier.height(8.dp))
                        Text("Sin lista interna de entradas", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                    }
                }
            } else {
                items(viewer.entries, key = { it.entryPath }) { entry ->
                    val checked = entry.entryPath in selectedEntries
                    Surface(
                        color = if (checked) cs.primary.copy(alpha = 0.14f) else tokens.cardColor,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, if (checked) cs.primary else tokens.borderColor),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                selectedEntries = if (checked) selectedEntries - entry.entryPath else selectedEntries + entry.entryPath
                            }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = {
                                    selectedEntries = if (checked) selectedEntries - entry.entryPath else selectedEntries + entry.entryPath
                                }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(entry.entryPath, style = MaterialTheme.typography.bodySmall, color = cs.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    text = if (entry.isDirectory) "Directorio" else "${entry.uncompressedSize} B -> ${entry.compressedSize} B · CRC ${entry.crcHex}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                    color = cs.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
