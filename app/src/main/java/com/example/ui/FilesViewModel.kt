package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.files.FileExplorerRepository
import com.example.domain.model.ActiveFileViewer
import com.example.domain.model.ArchiveCompressionLevel
import com.example.domain.model.ArchiveFormatOption
import com.example.domain.model.DiskUsageEntry
import com.example.domain.model.FileBookmark
import com.example.domain.model.FileCatalog
import com.example.domain.model.FileCategoryFilter
import com.example.domain.model.FileClipboardMode
import com.example.domain.model.FileClipboardState
import com.example.domain.model.FileConflictPolicy
import com.example.domain.model.FileEntryItem
import com.example.domain.model.FileHashBundle
import com.example.domain.model.FilePaneTab
import com.example.domain.model.FilePrivilegeTier
import com.example.domain.model.FileSortMode
import com.example.domain.model.FileTransferProgress
import com.example.domain.model.FileViewLayout
import com.example.domain.model.PosixPermissionsModel
import com.example.domain.model.TrashEntryItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

class FilesViewModel @JvmOverloads constructor(
    application: Application
) : AndroidViewModel(application) {

    private val repo = FileExplorerRepository(application)

    private val _rootEnabled = MutableStateFlow(false)
    val rootEnabled: StateFlow<Boolean> = _rootEnabled.asStateFlow()

    private val _privilegeTier = MutableStateFlow(repo.detectCurrentPrivilegeTier(false))
    val privilegeTier: StateFlow<FilePrivilegeTier> = _privilegeTier.asStateFlow()

    private val _bookmarks = MutableStateFlow(repo.getBookmarks())
    val bookmarks: StateFlow<List<FileBookmark>> = _bookmarks.asStateFlow()

    private val _tabs = MutableStateFlow<List<FilePaneTab>>(emptyList())
    val tabs: StateFlow<List<FilePaneTab>> = _tabs.asStateFlow()

    private val _primaryTabId = MutableStateFlow("")
    val primaryTabId: StateFlow<String> = _primaryTabId.asStateFlow()

    private val _secondaryTabId = MutableStateFlow("")
    val secondaryTabId: StateFlow<String> = _secondaryTabId.asStateFlow()

    private val _dualPaneEnabled = MutableStateFlow(false)
    val dualPaneEnabled: StateFlow<Boolean> = _dualPaneEnabled.asStateFlow()

    private val _activePaneIndex = MutableStateFlow(0)
    val activePaneIndex: StateFlow<Int> = _activePaneIndex.asStateFlow()

    private val _sortMode = MutableStateFlow(FileSortMode.NAME_ASC)
    val sortMode: StateFlow<FileSortMode> = _sortMode.asStateFlow()

    private val _viewLayout = MutableStateFlow(FileViewLayout.LIST)
    val viewLayout: StateFlow<FileViewLayout> = _viewLayout.asStateFlow()

    private val _categoryFilter = MutableStateFlow(FileCategoryFilter.ALL)
    val categoryFilter: StateFlow<FileCategoryFilter> = _categoryFilter.asStateFlow()

    private val _selectedPaths = MutableStateFlow<Set<String>>(emptySet())
    val selectedPaths: StateFlow<Set<String>> = _selectedPaths.asStateFlow()

    private val _clipboard = MutableStateFlow<FileClipboardState?>(null)
    val clipboard: StateFlow<FileClipboardState?> = _clipboard.asStateFlow()

    private val _conflictPolicy = MutableStateFlow(FileConflictPolicy.ASK)
    val conflictPolicy: StateFlow<FileConflictPolicy> = _conflictPolicy.asStateFlow()

    private val _transferProgress = MutableStateFlow<FileTransferProgress?>(null)
    val transferProgress: StateFlow<FileTransferProgress?> = _transferProgress.asStateFlow()

    private val _searchResults = MutableStateFlow<List<FileEntryItem>?>(null)
    val searchResults: StateFlow<List<FileEntryItem>?> = _searchResults.asStateFlow()

    private val _activeViewer = MutableStateFlow<ActiveFileViewer?>(null)
    val activeViewer: StateFlow<ActiveFileViewer?> = _activeViewer.asStateFlow()

    private val _hashResult = MutableStateFlow<FileHashBundle?>(null)
    val hashResult: StateFlow<FileHashBundle?> = _hashResult.asStateFlow()

    private val _diskUsage = MutableStateFlow<List<DiskUsageEntry>?>(null)
    val diskUsage: StateFlow<List<DiskUsageEntry>?> = _diskUsage.asStateFlow()

    private val _posixTarget = MutableStateFlow<FileEntryItem?>(null)
    val posixTarget: StateFlow<FileEntryItem?> = _posixTarget.asStateFlow()

    private val _trashItems = MutableStateFlow<List<TrashEntryItem>?>(null)
    val trashItems: StateFlow<List<TrashEntryItem>?> = _trashItems.asStateFlow()

    private val _notice = MutableStateFlow<String?>(null)
    val notice: StateFlow<String?> = _notice.asStateFlow()

    init {
        val startPath = repo.getDefaultSandboxPath()
        val vaultPath = File(startPath, "tools_vault").apply { mkdirs() }.absolutePath
        val tab1 = FilePaneTab(UUID.randomUUID().toString(), "filesDir", startPath)
        val tab2 = FilePaneTab(UUID.randomUUID().toString(), "tools_vault", vaultPath)
        _tabs.value = listOf(tab1, tab2)
        _primaryTabId.value = tab1.id
        _secondaryTabId.value = tab2.id
        refreshTab(tab1.id)
        refreshTab(tab2.id)
    }

    fun clearNotice() { _notice.value = null }
    fun closeViewer() { _activeViewer.value = null }
    fun clearHashResult() { _hashResult.value = null }
    fun clearDiskUsage() { _diskUsage.value = null }
    fun clearPosixTarget() { _posixTarget.value = null }
    fun clearTrashSheet() { _trashItems.value = null }
    fun clearSearchResults() { _searchResults.value = null }

    fun toggleDualPane() { _dualPaneEnabled.value = !_dualPaneEnabled.value }
    fun setActivePane(paneIdx: Int) { _activePaneIndex.value = paneIdx.coerceIn(0, 1) }
    fun toggleViewLayout() {
        _viewLayout.value = if (_viewLayout.value == FileViewLayout.LIST) FileViewLayout.GRID else FileViewLayout.LIST
    }

    fun setSortMode(mode: FileSortMode) {
        _sortMode.value = mode
        _tabs.value = _tabs.value.map { it.copy(entries = sortEntries(it.entries, mode)) }
    }

    fun setCategoryFilter(filter: FileCategoryFilter) {
        _categoryFilter.value = filter
    }

    fun filterEntries(
        entries: List<FileEntryItem>,
        filter: FileCategoryFilter = _categoryFilter.value
    ): List<FileEntryItem> = entries.filter { FileCatalog.matchesCategory(it, filter) }

    fun setConflictPolicy(policy: FileConflictPolicy) { _conflictPolicy.value = policy }

    fun toggleRootEscalation() {
        val next = !_rootEnabled.value
        _rootEnabled.value = next
        _privilegeTier.value = repo.detectCurrentPrivilegeTier(next)
        _notice.value = "Privilegio activo: ${_privilegeTier.value.label}"
        refreshActiveTabs()
    }

    fun refreshPrivilegeAndTabs() {
        _privilegeTier.value = repo.detectCurrentPrivilegeTier(_rootEnabled.value)
        refreshActiveTabs()
    }

    fun refreshActiveTabs() {
        refreshTab(_primaryTabId.value)
        if (_dualPaneEnabled.value) refreshTab(_secondaryTabId.value)
    }

    fun getCurrentActivePath(): String {
        val tabId = if (_activePaneIndex.value == 1 && _dualPaneEnabled.value) _secondaryTabId.value else _primaryTabId.value
        return _tabs.value.firstOrNull { it.id == tabId }?.currentPath ?: repo.getDefaultSandboxPath()
    }

    fun openWorkspaceSubdir(subdirName: String) {
        val dir = File(repo.getDefaultSandboxPath(), subdirName).apply { mkdirs() }.absolutePath
        val tabId = if (_activePaneIndex.value == 1 && _dualPaneEnabled.value) _secondaryTabId.value else _primaryTabId.value
        navigateTabTo(tabId, dir)
    }

    fun selectTab(tabId: String) {
        if (_activePaneIndex.value == 1 && _dualPaneEnabled.value) _secondaryTabId.value = tabId
        else _primaryTabId.value = tabId
        refreshTab(tabId)
    }

    fun addNewTab(path: String = getCurrentActivePath()) {
        val newTab = FilePaneTab(
            id = UUID.randomUUID().toString(),
            title = path.substringAfterLast('/').ifBlank { "/" },
            currentPath = path
        )
        _tabs.value = _tabs.value + newTab
        _primaryTabId.value = newTab.id
        _activePaneIndex.value = 0
        refreshTab(newTab.id)
    }

    fun closeTab(tabId: String) {
        if (_tabs.value.size <= 1) return
        val remaining = _tabs.value.filterNot { it.id == tabId }
        _tabs.value = remaining
        if (_primaryTabId.value == tabId) _primaryTabId.value = remaining.first().id
        if (_secondaryTabId.value == tabId) _secondaryTabId.value = remaining.last().id
    }

    fun navigateTabTo(tabId: String, path: String) {
        _searchResults.value = null
        _selectedPaths.value = emptySet()
        viewModelScope.launch {
            val tier = repo.detectCurrentPrivilegeTier(_rootEnabled.value)
            _privilegeTier.value = tier
            val mount = repo.getMountSummaryForPath(path)
            repo.listDirectory(path, tier).onSuccess { raw ->
                val sorted = sortEntries(raw, _sortMode.value)
                _tabs.value = _tabs.value.map {
                    if (it.id == tabId) {
                        it.copy(
                            currentPath = path,
                            title = path.substringAfterLast('/').ifBlank { "/" },
                            entries = sorted,
                            mountSummary = mount
                        )
                    } else it
                }
            }.onFailure { err ->
                _notice.value = err.localizedMessage ?: "No se pudo abrir $path"
            }
        }
    }

    private fun refreshTab(tabId: String) {
        val target = _tabs.value.firstOrNull { it.id == tabId } ?: return
        navigateTabTo(tabId, target.currentPath)
    }

    fun navigateUp(tabId: String) {
        val current = _tabs.value.firstOrNull { it.id == tabId }?.currentPath ?: return
        val parent = File(current).parent ?: "/"
        navigateTabTo(tabId, parent)
    }

    fun toggleSelectPath(path: String) {
        val cur = _selectedPaths.value.toMutableSet()
        if (!cur.add(path)) cur.remove(path)
        _selectedPaths.value = cur
    }

    fun clearSelection() { _selectedPaths.value = emptySet() }

    fun stageClipboard(mode: FileClipboardMode, paths: List<String> = _selectedPaths.value.toList()) {
        if (paths.isEmpty()) return
        _clipboard.value = FileClipboardState(mode, paths)
        _selectedPaths.value = emptySet()
        _notice.value = "${paths.size} elementos en portapapeles (${if (mode == FileClipboardMode.MOVE) "Cortar" else "Copiar"})."
    }

    fun pasteClipboardTo(destDirPath: String) {
        val cb = _clipboard.value ?: return
        viewModelScope.launch {
            val tier = _privilegeTier.value
            val total = cb.sourcePaths.size.coerceAtLeast(1)
            val startMs = System.currentTimeMillis()
            cb.sourcePaths.forEachIndexed { idx, srcPath ->
                _transferProgress.value = FileTransferProgress(
                    title = if (cb.mode == FileClipboardMode.MOVE) "Moviendo..." else "Copiando...",
                    currentFile = srcPath.substringAfterLast('/'),
                    progressFraction = (idx + 1).toFloat() / total.toFloat(),
                    bytesPerSecKb = 1024L
                )
                repo.copyOrMoveEntry(
                    sourcePath = srcPath,
                    destDirPath = destDirPath,
                    isMove = cb.mode == FileClipboardMode.MOVE,
                    tier = tier,
                    autoRenameIfExists = _conflictPolicy.value == FileConflictPolicy.RENAME_AUTO
                )
            }
            _transferProgress.value = null
            if (cb.mode == FileClipboardMode.MOVE) _clipboard.value = null
            refreshActiveTabs()
            _notice.value = "Operación completada (${System.currentTimeMillis() - startMs} ms)."
        }
    }

    fun createFolder(name: String) {
        val dir = getCurrentActivePath()
        viewModelScope.launch {
            repo.createFolder(dir, name, _privilegeTier.value)
                .onSuccess { refreshActiveTabs(); _notice.value = "Carpeta creada: $name" }
                .onFailure { _notice.value = it.localizedMessage }
        }
    }

    fun createFile(name: String, content: String = "") {
        val dir = getCurrentActivePath()
        viewModelScope.launch {
            repo.createEmptyFile(dir, name, content, _privilegeTier.value)
                .onSuccess { refreshActiveTabs(); _notice.value = "Archivo creado: $name" }
                .onFailure { _notice.value = it.localizedMessage }
        }
    }

    fun createSymlink(targetPath: String, linkName: String) {
        val linkPath = File(getCurrentActivePath(), linkName).absolutePath
        viewModelScope.launch {
            repo.createSymlink(targetPath, linkPath, _privilegeTier.value)
                .onSuccess { refreshActiveTabs(); _notice.value = "Enlace simbólico creado." }
                .onFailure { _notice.value = it.localizedMessage }
        }
    }

    fun renameSingle(path: String, newName: String) {
        viewModelScope.launch {
            repo.renameEntry(path, newName, _privilegeTier.value)
                .onSuccess { refreshActiveTabs(); _notice.value = "Renombrado a $newName" }
                .onFailure { _notice.value = it.localizedMessage }
        }
    }

    fun batchRenameSelected(prefix: String) {
        val paths = _selectedPaths.value.toList()
        if (paths.isEmpty()) return
        viewModelScope.launch {
            paths.forEachIndexed { idx, p ->
                val f = File(p)
                val ext = if (f.extension.isNotBlank()) ".${f.extension}" else ""
                repo.renameEntry(p, "${prefix}_${idx + 1}$ext", _privilegeTier.value)
            }
            _selectedPaths.value = emptySet()
            refreshActiveTabs()
            _notice.value = "${paths.size} elementos renombrados por patrón."
        }
    }

    fun deleteEntries(paths: List<String>, moveToTrash: Boolean) {
        viewModelScope.launch {
            var count = 0
            paths.forEach { p ->
                repo.deleteOrMoveToTrash(p, moveToTrash, _privilegeTier.value).onSuccess { count++ }
            }
            _selectedPaths.value = emptySet()
            refreshActiveTabs()
            _notice.value = if (moveToTrash) "$count movidos a Papelera local." else "$count eliminados permanentemente."
        }
    }

    fun openTrashSheet() {
        viewModelScope.launch { _trashItems.value = repo.listTrashItems() }
    }

    fun restoreTrashItem(item: TrashEntryItem) {
        viewModelScope.launch {
            repo.restoreFromTrash(item).onSuccess {
                _trashItems.value = repo.listTrashItems()
                refreshActiveTabs()
                _notice.value = "Restaurado en ${item.originalPath}"
            }
        }
    }

    fun emptyTrash() {
        viewModelScope.launch {
            repo.emptyTrash()
            _trashItems.value = emptyList()
            _notice.value = "Papelera local vaciada."
        }
    }

    fun runRecursiveSearch(query: String, insideText: Boolean) {
        if (query.isBlank()) { _searchResults.value = null; return }
        viewModelScope.launch {
            val found = repo.searchRecursive(getCurrentActivePath(), query, insideText, _privilegeTier.value)
            _searchResults.value = found
            _notice.value = "${found.size} coincidencias encontradas."
        }
    }

    fun openEntry(entry: FileEntryItem, tabId: String) {
        if (entry.isDirectory) {
            navigateTabTo(tabId, entry.path)
            return
        }
        val ext = entry.extension.lowercase()
        viewModelScope.launch {
            when {
                ext in setOf("apk", "apks", "xapk") -> {
                    repo.inspectApkArchiveFile(entry.path).onSuccess { (info, uri) ->
                        _activeViewer.value = ActiveFileViewer.ApkInspector(info, uri)
                    }.onFailure { openArchiveBrowser(entry) }
                }
                entry.isArchive -> openArchiveBrowser(entry)
                ext in FileCatalog.textExtensions || entry.sizeBytes < 128_000L -> {
                    repo.readTextFile(entry.path).onSuccess { txt ->
                        _activeViewer.value = ActiveFileViewer.TextEditor(entry.path, entry.name, txt)
                    }.onFailure { openHexViewer(entry.path, entry.name, entry.sizeBytes) }
                }
                ext in FileCatalog.imageExtensions -> {
                    val (dims, exif) = repo.readImageDimensions(entry.path)
                    _activeViewer.value = ActiveFileViewer.MediaPreview(entry.path, entry.name, false, dims, exif)
                }
                ext in FileCatalog.mediaVideoAudioExtensions -> {
                    _activeViewer.value = ActiveFileViewer.MediaPreview(
                        entry.path,
                        entry.name,
                        true,
                        "${entry.sizeBytes / 1024} KB · Multimedia local",
                        "Ruta: ${entry.path}"
                    )
                }
                else -> openHexViewer(entry.path, entry.name, entry.sizeBytes)
            }
        }
    }

    fun openArchiveBrowser(entry: FileEntryItem) {
        viewModelScope.launch {
            repo.inspectArchiveEntries(entry.path).onSuccess { (items, note) ->
                _activeViewer.value = ActiveFileViewer.ArchiveBrowser(entry.path, entry.name, items, note)
            }.onFailure { _notice.value = it.localizedMessage }
        }
    }

    fun openHexViewer(path: String, name: String, totalSize: Long, offset: Long = 0L) {
        viewModelScope.launch {
            repo.readHexDump(path, offset).onSuccess { lines ->
                _activeViewer.value = ActiveFileViewer.HexViewer(path, name, totalSize, offset, lines)
            }.onFailure { _notice.value = it.localizedMessage }
        }
    }

    fun saveTextEditor(path: String, newContent: String) {
        viewModelScope.launch {
            repo.saveTextFile(path, newContent)
                .onSuccess { refreshActiveTabs(); _notice.value = "Archivo guardado." }
                .onFailure { _notice.value = it.localizedMessage }
        }
    }

    fun extractArchive(archivePath: String, selectedEntries: Set<String>?) {
        val dest = getCurrentActivePath()
        viewModelScope.launch {
            repo.extractArchiveSelective(archivePath, dest, selectedEntries)
                .onSuccess { count ->
                    refreshActiveTabs()
                    _activeViewer.value = null
                    _notice.value = "$count archivos extraídos en $dest"
                }
                .onFailure { _notice.value = it.localizedMessage }
        }
    }

    fun testArchive(archivePath: String) {
        viewModelScope.launch {
            repo.testZipIntegrity(archivePath)
                .onSuccess { _notice.value = it }
                .onFailure { _notice.value = it.localizedMessage ?: "No se pudo verificar CRC." }
        }
    }

    fun modifyZipEntries(archivePath: String, deleteSet: Set<String>, addFilePath: String?) {
        viewModelScope.launch {
            repo.modifyZipArchive(archivePath, deleteSet, addFilePath)
                .onSuccess {
                    repo.inspectArchiveEntries(archivePath).onSuccess { (items, note) ->
                        _activeViewer.value = ActiveFileViewer.ArchiveBrowser(archivePath, File(archivePath).name, items, note)
                    }
                    _notice.value = "Contenedor actualizado sin reextracción."
                }
                .onFailure { _notice.value = it.localizedMessage }
        }
    }

    fun createArchiveFromSelection(
        archiveName: String,
        format: ArchiveFormatOption,
        level: ArchiveCompressionLevel,
        splitSizeMb: Int
    ) {
        val sources = _selectedPaths.value.toList()
        val dest = getCurrentActivePath()
        viewModelScope.launch {
            repo.createArchive(sources, dest, archiveName, format, level, splitSizeMb)
                .onSuccess { files ->
                    _selectedPaths.value = emptySet()
                    refreshActiveTabs()
                    _notice.value = "Comprimido en ${files.size} archivo(s): ${files.first().name}"
                }
                .onFailure { _notice.value = it.localizedMessage }
        }
    }

    fun mergeSplitParts(firstPartPath: String) {
        viewModelScope.launch {
            repo.mergeSplitParts(firstPartPath)
                .onSuccess { out -> refreshActiveTabs(); _notice.value = "Volúmenes unidos: ${out.name}" }
                .onFailure { _notice.value = it.localizedMessage }
        }
    }

    fun openPosixEditor(entry: FileEntryItem) { _posixTarget.value = entry }

    fun applyPosix(entry: FileEntryItem, model: PosixPermissionsModel, recursive: Boolean) {
        viewModelScope.launch {
            repo.applyPosixPermissions(entry.path, model, recursive, _privilegeTier.value)
                .onSuccess { msg ->
                    _posixTarget.value = null
                    refreshActiveTabs()
                    _notice.value = msg
                }
                .onFailure { _notice.value = it.localizedMessage }
        }
    }

    fun computeHashesForEntry(entry: FileEntryItem) {
        viewModelScope.launch {
            repo.computeAllHashes(entry.path)
                .onSuccess { _hashResult.value = it }
                .onFailure { _notice.value = it.localizedMessage }
        }
    }

    fun openDiskUsageAnalyzer() {
        viewModelScope.launch {
            _diskUsage.value = repo.analyzeDiskUsage(getCurrentActivePath())
        }
    }

    fun handleSafTreePicked(uri: Uri) {
        _notice.value = "Árbol SAF autorizado: ${uri.lastPathSegment ?: uri}"
    }

    private fun sortEntries(list: List<FileEntryItem>, mode: FileSortMode): List<FileEntryItem> {
        val dirs = list.filter { it.isDirectory }
        val files = list.filterNot { it.isDirectory }
        fun sortPart(part: List<FileEntryItem>) = when (mode) {
            FileSortMode.NAME_ASC -> part.sortedBy { it.name.lowercase() }
            FileSortMode.SIZE_DESC -> part.sortedByDescending { it.sizeBytes }
            FileSortMode.DATE_DESC -> part.sortedByDescending { it.lastModifiedMs }
            FileSortMode.TYPE_ASC -> part.sortedBy { it.extension.lowercase() }
        }
        return sortPart(dirs) + sortPart(files)
    }
}
