package com.example.ui.screens.files

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Splitscreen
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.ViewList
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.model.FileCategoryFilter
import com.example.domain.model.FileClipboardMode
import com.example.domain.model.FileEntryItem
import com.example.domain.model.FilePrivilegeTier
import com.example.domain.model.FileSortMode
import com.example.domain.model.FileViewLayout
import com.example.ui.FilesViewModel
import com.example.ui.theme.InfinityOnlineGreen
import com.example.ui.theme.InfinityWarningAmber
import com.example.ui.theme.LocalInfinityTokens
import com.example.ui.theme.MonoFontFamily

@Composable
fun FilesRootScreen(
    filesViewModel: FilesViewModel,
    onOpenTerminal: (currentDir: String, selectedFile: String?) -> Unit,
    onSendToTools: (filePath: String) -> Unit,
    onSendToStudio: (filePath: String) -> Unit,
    onSendToChat: (payload: String) -> Unit,
    onOpenModuleSettings: () -> Unit = {},
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val privilegeTier by filesViewModel.privilegeTier.collectAsStateWithLifecycle()
    val rootEnabled by filesViewModel.rootEnabled.collectAsStateWithLifecycle()
    val bookmarks by filesViewModel.bookmarks.collectAsStateWithLifecycle()
    val tabs by filesViewModel.tabs.collectAsStateWithLifecycle()
    val primaryTabId by filesViewModel.primaryTabId.collectAsStateWithLifecycle()
    val secondaryTabId by filesViewModel.secondaryTabId.collectAsStateWithLifecycle()
    val dualPane by filesViewModel.dualPaneEnabled.collectAsStateWithLifecycle()
    val activePane by filesViewModel.activePaneIndex.collectAsStateWithLifecycle()
    val sortMode by filesViewModel.sortMode.collectAsStateWithLifecycle()
    val viewLayout by filesViewModel.viewLayout.collectAsStateWithLifecycle()
    val categoryFilter by filesViewModel.categoryFilter.collectAsStateWithLifecycle()
    val selectedPaths by filesViewModel.selectedPaths.collectAsStateWithLifecycle()
    val clipboard by filesViewModel.clipboard.collectAsStateWithLifecycle()
    val transferProgress by filesViewModel.transferProgress.collectAsStateWithLifecycle()
    val searchResults by filesViewModel.searchResults.collectAsStateWithLifecycle()
    val activeViewer by filesViewModel.activeViewer.collectAsStateWithLifecycle()
    val hashResult by filesViewModel.hashResult.collectAsStateWithLifecycle()
    val diskUsage by filesViewModel.diskUsage.collectAsStateWithLifecycle()
    val posixTarget by filesViewModel.posixTarget.collectAsStateWithLifecycle()
    val trashItems by filesViewModel.trashItems.collectAsStateWithLifecycle()
    val notice by filesViewModel.notice.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current

    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var showCreateFileDialog by remember { mutableStateOf(false) }
    var showCreateArchiveDialog by remember { mutableStateOf(false) }
    var showManualPathDialog by remember { mutableStateOf(false) }
    var showSearchBar by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var searchInsideText by remember { mutableStateOf(false) }
    var contextEntry by remember { mutableStateOf<FileEntryItem?>(null) }
    var renameEntryTarget by remember { mutableStateOf<FileEntryItem?>(null) }

    val safTreeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }
            filesViewModel.handleSafTreePicked(uri)
        }
    }

    LaunchedEffect(notice) {
        if (!notice.isNullOrBlank()) {
            snackbarHostState.showSnackbar(notice!!)
            filesViewModel.clearNotice()
        }
    }

    val tierColor = when (privilegeTier) {
        FilePrivilegeTier.ROOT -> cs.primary
        FilePrivilegeTier.SHIZUKU -> InfinityOnlineGreen
        FilePrivilegeTier.STANDARD -> InfinityWarningAmber
    }

    Scaffold(
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(cs.surface.copy(alpha = tokens.glassAlpha))
                    .statusBarsPadding()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().height(58.dp).padding(horizontal = 6.dp)
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("files_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.cd_back), tint = cs.primary)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Archivo · ZArchiver Pro", style = MaterialTheme.typography.titleMedium, color = cs.primary, fontWeight = FontWeight.Bold)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(tierColor))
                            Spacer(Modifier.width(5.dp))
                            Text(privilegeTier.label, style = MaterialTheme.typography.labelSmall, color = tierColor, fontWeight = FontWeight.Bold)
                        }
                    }
                    FilterChip(
                        selected = rootEnabled,
                        onClick = filesViewModel::toggleRootEscalation,
                        label = { Text("su", style = MaterialTheme.typography.labelSmall) }
                    )
                    IconButton(onClick = filesViewModel::toggleDualPane, modifier = Modifier.testTag("files_dual_pane_toggle")) {
                        Icon(Icons.Rounded.Splitscreen, contentDescription = "Doble Panel", tint = if (dualPane) cs.primary else cs.onSurfaceVariant)
                    }
                    IconButton(onClick = filesViewModel::toggleViewLayout) {
                        Icon(if (viewLayout == FileViewLayout.LIST) Icons.Rounded.GridView else Icons.Rounded.ViewList, contentDescription = "Cambiar vista", tint = cs.primary)
                    }
                    IconButton(onClick = { showSearchBar = !showSearchBar }) {
                        Icon(Icons.Rounded.Search, contentDescription = "Buscar archivos", tint = if (showSearchBar) cs.primary else cs.onSurfaceVariant)
                    }
                    IconButton(
                        onClick = {
                            onOpenTerminal(filesViewModel.getCurrentActivePath(), selectedPaths.firstOrNull())
                        },
                        modifier = Modifier.testTag("files_open_terminal_button")
                    ) {
                        Icon(Icons.Rounded.Terminal, contentDescription = "Abrir Terminal aquí", tint = cs.primary)
                    }
                    IconButton(
                        onClick = onOpenModuleSettings,
                        modifier = Modifier.testTag("module_settings_btn_files")
                    ) {
                        Icon(Icons.Rounded.Settings, contentDescription = "Ajustes de Archivo", tint = cs.onSurfaceVariant)
                    }
                }

                // Multi-Tab strip
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items(tabs, key = { it.id }) { tab ->
                        val isActive = tab.id == (if (activePane == 1 && dualPane) secondaryTabId else primaryTabId)
                        Surface(
                            color = if (isActive) cs.primary else tokens.cardColor,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, if (isActive) cs.primary else tokens.borderColor),
                            modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { filesViewModel.selectTab(tab.id) }
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 5.dp, bottom = 5.dp)) {
                                Text(tab.title, style = MaterialTheme.typography.labelMedium, color = if (isActive) cs.onPrimary else cs.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (tabs.size > 1) {
                                    IconButton(onClick = { filesViewModel.closeTab(tab.id) }, modifier = Modifier.size(20.dp)) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Cerrar pestaña", tint = if (isActive) cs.onPrimary else cs.onSurfaceVariant, modifier = Modifier.size(13.dp))
                                    }
                                }
                            }
                        }
                    }
                    item {
                        IconButton(onClick = { filesViewModel.addNewTab() }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Rounded.Add, contentDescription = "Nueva pestaña", tint = cs.primary, modifier = Modifier.size(18.dp))
                        }
                    }
                }

                // Bookmarks + Tools shortcuts strip
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    item {
                        BookmarkPill("SAF Carpeta") { safTreeLauncher.launch(null) }
                    }
                    items(bookmarks, key = { it.id }) { bm ->
                        BookmarkPill(bm.label) {
                            val targetTab = if (activePane == 1 && dualPane) secondaryTabId else primaryTabId
                            filesViewModel.navigateTabTo(targetTab, bm.path)
                        }
                    }
                    item { BookmarkPill("Espacio") { filesViewModel.openDiskUsageAnalyzer() } }
                    item { BookmarkPill("Papelera") { filesViewModel.openTrashSheet() } }
                }

                // Category Filter Bar (Area 5: organizacion limpia por tipo)
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.testTag("files_category_filter_bar")
                ) {
                    items(FileCategoryFilter.entries, key = { it.name }) { cat ->
                        FilterChip(
                            selected = categoryFilter == cat,
                            onClick = { filesViewModel.setCategoryFilter(cat) },
                            label = { Text(cat.label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                if (showSearchBar) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = {
                                searchQuery = it
                                filesViewModel.runRecursiveSearch(it, searchInsideText)
                            },
                            placeholder = { Text("Buscar *.apk, nombre o texto...") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(6.dp))
                        FilterChip(
                            selected = searchInsideText,
                            onClick = {
                                searchInsideText = !searchInsideText
                                filesViewModel.runRecursiveSearch(searchQuery, searchInsideText)
                            },
                            label = { Text("Contenido", style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                transferProgress?.let { prog ->
                    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)) {
                        Text("${prog.title} ${prog.currentFile} (${prog.bytesPerSecKb} KB/s)", style = MaterialTheme.typography.labelSmall, color = cs.primary)
                        LinearProgressIndicator(progress = { prog.progressFraction }, color = cs.primary, modifier = Modifier.fillMaxWidth())
                    }
                }
                HorizontalDivider(color = tokens.borderColor)
            }
        },
        bottomBar = {
            Surface(
                color = cs.surface.copy(alpha = 0.96f),
                border = BorderStroke(1.dp, tokens.borderColor),
                modifier = Modifier.fillMaxWidth().navigationBarsPadding()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                ) {
                    if (selectedPaths.isNotEmpty()) {
                        IconButton(onClick = { filesViewModel.stageClipboard(FileClipboardMode.COPY) }) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Copiar", tint = cs.primary)
                        }
                        IconButton(onClick = { filesViewModel.stageClipboard(FileClipboardMode.MOVE) }) {
                            Icon(Icons.Rounded.ContentCut, contentDescription = "Cortar", tint = InfinityWarningAmber)
                        }
                        IconButton(onClick = { showCreateArchiveDialog = true }) {
                            Icon(Icons.Rounded.Archive, contentDescription = "Comprimir selección", tint = cs.primary)
                        }
                        IconButton(onClick = { filesViewModel.deleteEntries(selectedPaths.toList(), moveToTrash = true) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Mover a papelera", tint = cs.error)
                        }
                        IconButton(onClick = filesViewModel::clearSelection) {
                            Icon(Icons.Rounded.Close, contentDescription = "Deseleccionar", tint = cs.onSurfaceVariant)
                        }
                    } else {
                        IconButton(onClick = { showCreateFolderDialog = true }) {
                            Icon(Icons.Rounded.CreateNewFolder, contentDescription = "Nueva carpeta", tint = cs.primary)
                        }
                        IconButton(onClick = { showCreateFileDialog = true }) {
                            Icon(Icons.Rounded.Add, contentDescription = "Nuevo archivo", tint = cs.primary)
                        }
                        if (clipboard != null) {
                            IconButton(onClick = { filesViewModel.pasteClipboardTo(filesViewModel.getCurrentActivePath()) }) {
                                Icon(Icons.Rounded.ContentPaste, contentDescription = "Pegar aquí", tint = InfinityOnlineGreen)
                            }
                        }
                        IconButton(onClick = { showManualPathDialog = true }) {
                            Icon(Icons.Rounded.FolderOpen, contentDescription = "Ir a ruta", tint = cs.primary)
                        }
                        IconButton(onClick = filesViewModel::openDiskUsageAnalyzer) {
                            Icon(Icons.Rounded.PieChart, contentDescription = "Analizador disco", tint = cs.primary)
                        }
                        IconButton(onClick = filesViewModel::refreshPrivilegeAndTabs) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Refrescar", tint = cs.primary)
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        val primaryTab = tabs.firstOrNull { it.id == primaryTabId }
        val secondaryTab = tabs.firstOrNull { it.id == secondaryTabId }

        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            if (searchResults != null) {
                FilesSearchResultsList(
                    entries = searchResults.orEmpty(),
                    onCloseSearch = { searchQuery = ""; filesViewModel.clearSearchResults() },
                    onOpenEntry = { e -> filesViewModel.openEntry(e, primaryTabId) },
                    onMoreEntry = { e -> contextEntry = e }
                )
            } else if (dualPane && primaryTab != null && secondaryTab != null) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        FilesSinglePaneView(
                            tab = primaryTab,
                            isFocusedPane = activePane == 0,
                            sortMode = sortMode,
                            viewLayout = viewLayout,
                            selectedPaths = selectedPaths,
                            categoryFilter = categoryFilter,
                            onFocusPane = { filesViewModel.setActivePane(0) },
                            onCycleSort = {
                                val next = FileSortMode.entries[(sortMode.ordinal + 1) % FileSortMode.entries.size]
                                filesViewModel.setSortMode(next)
                            },
                            onNavigateUp = { filesViewModel.navigateUp(primaryTab.id) },
                            onNavigatePath = { p -> filesViewModel.navigateTabTo(primaryTab.id, p) },
                            onToggleSelect = filesViewModel::toggleSelectPath,
                            onOpenEntry = { e -> filesViewModel.openEntry(e, primaryTab.id) },
                            onMoreEntry = { e -> contextEntry = e }
                        )
                    }
                    HorizontalDivider(thickness = 2.dp, color = cs.primary)
                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        FilesSinglePaneView(
                            tab = secondaryTab,
                            isFocusedPane = activePane == 1,
                            sortMode = sortMode,
                            viewLayout = viewLayout,
                            selectedPaths = selectedPaths,
                            categoryFilter = categoryFilter,
                            onFocusPane = { filesViewModel.setActivePane(1) },
                            onCycleSort = {
                                val next = FileSortMode.entries[(sortMode.ordinal + 1) % FileSortMode.entries.size]
                                filesViewModel.setSortMode(next)
                            },
                            onNavigateUp = { filesViewModel.navigateUp(secondaryTab.id) },
                            onNavigatePath = { p -> filesViewModel.navigateTabTo(secondaryTab.id, p) },
                            onToggleSelect = filesViewModel::toggleSelectPath,
                            onOpenEntry = { e -> filesViewModel.openEntry(e, secondaryTab.id) },
                            onMoreEntry = { e -> contextEntry = e }
                        )
                    }
                }
            } else if (primaryTab != null) {
                FilesSinglePaneView(
                    tab = primaryTab,
                    isFocusedPane = true,
                    sortMode = sortMode,
                    viewLayout = viewLayout,
                    selectedPaths = selectedPaths,
                    categoryFilter = categoryFilter,
                    onFocusPane = { filesViewModel.setActivePane(0) },
                    onCycleSort = {
                        val next = FileSortMode.entries[(sortMode.ordinal + 1) % FileSortMode.entries.size]
                        filesViewModel.setSortMode(next)
                    },
                    onNavigateUp = { filesViewModel.navigateUp(primaryTab.id) },
                    onNavigatePath = { p -> filesViewModel.navigateTabTo(primaryTab.id, p) },
                    onToggleSelect = filesViewModel::toggleSelectPath,
                    onOpenEntry = { e -> filesViewModel.openEntry(e, primaryTab.id) },
                    onMoreEntry = { e -> contextEntry = e }
                )
            }
        }
    }

    // Dialogs, Context Sheets & Viewers
    FilesDialogsAndModals(
        filesViewModel = filesViewModel,
        showCreateFolder = showCreateFolderDialog,
        onDismissCreateFolder = { showCreateFolderDialog = false },
        showCreateFile = showCreateFileDialog,
        onDismissCreateFile = { showCreateFileDialog = false },
        showCreateArchive = showCreateArchiveDialog,
        onDismissCreateArchive = { showCreateArchiveDialog = false },
        showManualPath = showManualPathDialog,
        currentPath = filesViewModel.getCurrentActivePath(),
        onDismissManualPath = { showManualPathDialog = false },
        onNavigateManualPath = { p ->
            val targetTab = if (activePane == 1 && dualPane) secondaryTabId else primaryTabId
            filesViewModel.navigateTabTo(targetTab, p)
        },
        contextEntry = contextEntry,
        onDismissContextEntry = { contextEntry = null },
        onRequestRename = { e -> renameEntryTarget = e },
        renameTarget = renameEntryTarget,
        onDismissRename = { renameEntryTarget = null },
        hashResult = hashResult,
        diskUsage = diskUsage,
        posixTarget = posixTarget,
        trashItems = trashItems,
        onOpenTerminal = onOpenTerminal,
        onSendToTools = onSendToTools,
        onSendToStudio = onSendToStudio,
        onSendToChat = onSendToChat
    )

    activeViewer?.let { viewer ->
        FilesInternalViewerDialog(
            viewer = viewer,
            filesViewModel = filesViewModel,
            onSendToChat = onSendToChat,
            onSendToStudio = onSendToStudio,
            onSendToTools = onSendToTools
        )
    }
}

@Composable
private fun BookmarkPill(label: String, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current
    Surface(
        color = tokens.cardColor,
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, tokens.borderColor),
        modifier = Modifier.clip(RoundedCornerShape(50)).clickable(onClick = onClick)
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = cs.onSurface, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp))
    }
}
