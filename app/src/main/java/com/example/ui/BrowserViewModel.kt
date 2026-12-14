package com.example.ui

import android.app.Application
import android.net.Uri
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebStorage
import android.webkit.WebView
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.browser.BrowserFilterAndSecurityEngine
import com.example.data.browser.MultiThreadDownloadManager
import com.example.data.local.BrowserBookmarkEntity
import com.example.data.local.BrowserDownloadEntity
import com.example.data.local.BrowserHistoryEntity
import com.example.data.local.BrowserSitePermissionEntity
import com.example.data.local.InfinityDatabase
import com.example.data.local.InfinitySettings
import com.example.data.local.PreferencesRepository
import com.example.data.network.InfinityEnvironmentObserver
import com.example.data.network.LiveNetworkEnvironment
import com.example.domain.model.BrowserAdBlockLevel
import com.example.domain.model.BrowserConsoleLogEntry
import com.example.domain.model.BrowserNetworkLogEntry
import com.example.domain.model.BrowserSearchEngine
import com.example.domain.model.BrowserStorageEntry
import com.example.domain.model.BrowserTabState
import com.example.domain.model.BrowserUserAgentPreset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

class BrowserViewModel(application: Application) : AndroidViewModel(application) {
    private val dao = InfinityDatabase.getInstance(application).infinityDao()
    private val preferences = PreferencesRepository(application)
    private val downloader = MultiThreadDownloadManager(application, dao)
    private val envObserver = InfinityEnvironmentObserver.getInstance(application)

    val settings: StateFlow<InfinitySettings> = preferences.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), InfinitySettings())

    val networkEnv: StateFlow<LiveNetworkEnvironment> = envObserver.networkEnv

    val bookmarks: StateFlow<List<BrowserBookmarkEntity>> = dao.observeBrowserBookmarks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val history: StateFlow<List<BrowserHistoryEntity>> = dao.observeBrowserHistory()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val downloads: StateFlow<List<BrowserDownloadEntity>> = dao.observeBrowserDownloads()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val sitePermissions: StateFlow<List<BrowserSitePermissionEntity>> = dao.observeBrowserSitePermissions()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val initialTab = BrowserTabState(
        id = UUID.randomUUID().toString(),
        title = "Portal Web Infinity",
        url = "about:blank",
        groupName = "General"
    )

    private val _tabs = MutableStateFlow(listOf(initialTab))
    val tabs: StateFlow<List<BrowserTabState>> = _tabs.asStateFlow()

    private val _activeTabId = MutableStateFlow(initialTab.id)
    val activeTabId: StateFlow<String> = _activeTabId.asStateFlow()

    private val _omniboxText = MutableStateFlow("")
    val omniboxText: StateFlow<String> = _omniboxText.asStateFlow()

    private val _networkLogs = MutableStateFlow<List<BrowserNetworkLogEntry>>(emptyList())
    val networkLogs: StateFlow<List<BrowserNetworkLogEntry>> = _networkLogs.asStateFlow()

    private val _consoleLogs = MutableStateFlow<List<BrowserConsoleLogEntry>>(emptyList())
    val consoleLogs: StateFlow<List<BrowserConsoleLogEntry>> = _consoleLogs.asStateFlow()

    private val _storageEntries = MutableStateFlow<List<BrowserStorageEntry>>(emptyList())
    val storageEntries: StateFlow<List<BrowserStorageEntry>> = _storageEntries.asStateFlow()

    private val _incognitoUnlocked = MutableStateFlow(false)
    val incognitoUnlocked: StateFlow<Boolean> = _incognitoUnlocked.asStateFlow()

    private val _uiNotice = MutableStateFlow<String?>(null)
    val uiNotice: StateFlow<String?> = _uiNotice.asStateFlow()

    private val _pendingNavCommand = MutableStateFlow<Pair<String, String>?>(null)
    val pendingNavCommand: StateFlow<Pair<String, String>?> = _pendingNavCommand.asStateFlow()

    // Navegador persistente en segundo plano hasta cierre explicito (Area 6)
    private val _isSessionActive = MutableStateFlow(false)
    val isSessionActive: StateFlow<Boolean> = _isSessionActive.asStateFlow()

    private val _isSessionMinimized = MutableStateFlow(false)
    val isSessionMinimized: StateFlow<Boolean> = _isSessionMinimized.asStateFlow()

    private val retainedWebViews = mutableMapOf<String, WebView>()

    fun clearNotice() { _uiNotice.value = null }
    fun clearPendingNavCommand() { _pendingNavCommand.value = null }
    fun setOmniboxText(text: String) { _omniboxText.value = text }
    fun unlockIncognitoSession() { _incognitoUnlocked.value = true }

    fun markBrowserOpened() {
        _isSessionActive.value = true
        _isSessionMinimized.value = false
    }

    fun minimizeToBubble() {
        _isSessionActive.value = true
        _isSessionMinimized.value = true
    }

    fun restoreFromBubble() {
        _isSessionActive.value = true
        _isSessionMinimized.value = false
    }

    fun getOrCreateWebView(tabId: String, creator: () -> WebView): WebView {
        val existing = retainedWebViews[tabId]
        val wv = existing ?: creator().also { retainedWebViews[tabId] = it }
        (wv.parent as? ViewGroup)?.removeView(wv)
        return wv
    }

    fun getRetainedWebView(tabId: String): WebView? = retainedWebViews[tabId]

    fun closeBrowserSessionCompletely() {
        val clearOnExit = settings.value.browserClearOnExit
        retainedWebViews.values.forEach { wv ->
            runCatching {
                (wv.parent as? ViewGroup)?.removeView(wv)
                wv.stopLoading()
                wv.destroy()
            }
        }
        retainedWebViews.clear()
        if (clearOnExit || _tabs.value.any { it.isIncognito }) {
            clearIncognitoEphemeralData()
        }
        val fresh = BrowserTabState(
            id = UUID.randomUUID().toString(),
            title = "Portal Web Infinity",
            url = "about:blank",
            groupName = "General"
        )
        _tabs.value = listOf(fresh)
        _activeTabId.value = fresh.id
        _omniboxText.value = ""
        _pendingNavCommand.value = null
        _isSessionMinimized.value = false
        _isSessionActive.value = false
        _uiNotice.value = "Navegador cerrado completamente."
    }

    override fun onCleared() {
        super.onCleared()
        retainedWebViews.values.forEach { wv ->
            runCatching {
                (wv.parent as? ViewGroup)?.removeView(wv)
                wv.destroy()
            }
        }
        retainedWebViews.clear()
    }

    fun activeTab(): BrowserTabState = _tabs.value.firstOrNull { it.id == _activeTabId.value } ?: _tabs.value.first()

    fun activeSearchEngine(): BrowserSearchEngine =
        BrowserSearchEngine.entries.firstOrNull { it.name == settings.value.browserSearchEngine } ?: BrowserSearchEngine.DUCKDUCKGO

    fun activeAdBlockLevel(): BrowserAdBlockLevel =
        BrowserAdBlockLevel.entries.firstOrNull { it.name == settings.value.browserAdBlockLevel } ?: BrowserAdBlockLevel.STANDARD

    fun activeUserAgentString(): String {
        val s = settings.value
        if (s.browserUserAgentPreset == "CUSTOM" && s.browserCustomUserAgent.isNotBlank()) return s.browserCustomUserAgent
        return BrowserUserAgentPreset.entries.firstOrNull { it.name == s.browserUserAgentPreset }?.uaString
            ?: BrowserUserAgentPreset.ANDROID_MOBILE.uaString
    }

    fun navigateFromOmnibox(rawInput: String) {
        _isSessionActive.value = true
        val s = settings.value
        val resolved = BrowserFilterAndSecurityEngine.resolveOmniboxInput(
            input = rawInput,
            engine = activeSearchEngine(),
            customSearchUrl = s.browserCustomSearchUrl,
            httpsOnly = s.browserHttpsOnly
        )
        val tab = activeTab()
        updateTab(tab.id) {
            it.copy(
                url = resolved,
                isHttps = resolved.startsWith("https://", true),
                sslSummary = if (resolved.startsWith("https://", true)) "TLS/HTTPS cifrado activo" else "Conexión sin cifrado o página local"
            )
        }
        _omniboxText.value = resolved
        if (resolved != "about:blank") {
            _pendingNavCommand.value = tab.id to resolved
        }
    }

    fun openUrlInNewTab(rawUrl: String, incognito: Boolean = false, container: String = "Personal") {
        val s = settings.value
        val resolved = BrowserFilterAndSecurityEngine.resolveOmniboxInput(
            rawUrl, activeSearchEngine(), s.browserCustomSearchUrl, s.browserHttpsOnly
        )
        val newTab = BrowserTabState(
            id = UUID.randomUUID().toString(),
            title = if (incognito) "Incógnito" else "Nueva pestaña",
            url = resolved,
            isIncognito = incognito,
            groupName = if (incognito) "Privado" else "General",
            groupColorHex = if (incognito) "#A855F7" else "#FFD400",
            containerProfile = container,
            isHttps = resolved.startsWith("https://", true),
            darkReaderEnabled = s.browserDarkReader
        )
        _tabs.value = _tabs.value + newTab
        _activeTabId.value = newTab.id
        _omniboxText.value = if (resolved == "about:blank") "" else resolved
        if (resolved != "about:blank") {
            _pendingNavCommand.value = newTab.id to resolved
        }
    }

    fun selectTab(tabId: String) {
        val target = _tabs.value.firstOrNull { it.id == tabId } ?: return
        _activeTabId.value = target.id
        _omniboxText.value = if (target.url == "about:blank") "" else target.url
    }

    fun closeTab(tabId: String) {
        val closing = _tabs.value.firstOrNull { it.id == tabId } ?: return
        retainedWebViews.remove(tabId)?.let { wv ->
            runCatching {
                (wv.parent as? ViewGroup)?.removeView(wv)
                wv.stopLoading()
                wv.destroy()
            }
        }
        val remaining = _tabs.value.filterNot { it.id == tabId }
        if (closing.isIncognito && remaining.none { it.isIncognito }) {
            clearIncognitoEphemeralData()
        }
        if (remaining.isEmpty()) {
            val fresh = BrowserTabState(id = UUID.randomUUID().toString(), title = "Portal Web Infinity", url = "about:blank")
            _tabs.value = listOf(fresh)
            _activeTabId.value = fresh.id
            _omniboxText.value = ""
        } else {
            _tabs.value = remaining
            if (_activeTabId.value == tabId) {
                val next = remaining.last()
                _activeTabId.value = next.id
                _omniboxText.value = if (next.url == "about:blank") "" else next.url
            }
        }
    }

    fun togglePinTab(tabId: String) {
        updateTab(tabId) { it.copy(isPinned = !it.isPinned) }
    }

    fun assignTabGroupAndContainer(tabId: String, groupName: String, groupColorHex: String, container: String) {
        updateTab(tabId) {
            it.copy(
                groupName = groupName.trim().ifBlank { "General" },
                groupColorHex = groupColorHex,
                containerProfile = container
            )
        }
    }

    fun onPageProgress(tabId: String, progress: Int) {
        updateTab(tabId) { it.copy(progress = progress, isLoading = progress in 1..99) }
    }

    fun onPageTitleOrUrlChanged(tabId: String, url: String, title: String?, isSslOk: Boolean) {
        val tab = _tabs.value.firstOrNull { it.id == tabId } ?: return
        val isHttps = url.startsWith("https://", true)
        updateTab(tabId) {
            it.copy(
                url = url,
                title = title?.takeIf { t -> t.isNotBlank() } ?: it.title,
                isHttps = isHttps,
                sslSummary = when {
                    url == "about:blank" -> "Página inicial local"
                    isHttps && isSslOk -> "Certificado TLS verificado · HTTPS seguro"
                    isHttps -> "Advertencia TLS en certificado"
                    else -> "HTTP sin cifrado de transporte"
                }
            )
        }
        if (_activeTabId.value == tabId) {
            _omniboxText.value = if (url == "about:blank") "" else url
        }
        if (!tab.isIncognito && url.startsWith("http", true)) {
            viewModelScope.launch {
                dao.insertBrowserHistory(
                    BrowserHistoryEntity(
                        id = UUID.randomUUID().toString(),
                        title = title?.takeIf { it.isNotBlank() } ?: url,
                        url = url,
                        visitedAt = System.currentTimeMillis()
                    )
                )
            }
        }
    }

    fun updateDomAndPreview(tabId: String, html: String, textPreview: String) {
        updateTab(tabId) { it.copy(domHtmlSource = html, pageTextPreview = textPreview) }
    }

    fun recordNetworkInterception(tabId: String, url: String, blocked: Boolean, category: String) {
        if (blocked) {
            updateTab(tabId) {
                val isTracker = category.contains("Rastreador", true)
                it.copy(
                    blockedAdsCount = if (isTracker) it.blockedAdsCount else it.blockedAdsCount + 1,
                    blockedTrackersCount = if (isTracker) it.blockedTrackersCount + 1 else it.blockedTrackersCount
                )
            }
        }
        val entry = BrowserNetworkLogEntry(
            id = UUID.randomUUID().toString(),
            method = "GET",
            url = url,
            resourceType = if (url.contains(".js")) "script" else if (url.contains(".css")) "style" else "req",
            statusNote = category,
            blocked = blocked,
            timestampMs = System.currentTimeMillis()
        )
        _networkLogs.value = (listOf(entry) + _networkLogs.value).take(120)
    }

    fun recordConsoleLog(level: String, message: String, source: String) {
        val entry = BrowserConsoleLogEntry(
            id = UUID.randomUUID().toString(),
            level = level,
            message = message,
            source = source,
            timestampMs = System.currentTimeMillis()
        )
        _consoleLogs.value = (listOf(entry) + _consoleLogs.value).take(150)
    }

    fun updateStorageEntries(entries: List<BrowserStorageEntry>) {
        _storageEntries.value = entries
    }

    fun toggleBookmarkForCurrentTab(folder: String = "Marcadores", tags: String = "") {
        val tab = activeTab()
        if (tab.url == "about:blank") return
        viewModelScope.launch {
            val existing = bookmarks.value.firstOrNull { it.url == tab.url }
            if (existing != null) {
                dao.deleteBrowserBookmark(existing.id)
                _uiNotice.value = "Marcador eliminado"
            } else {
                dao.upsertBrowserBookmark(
                    BrowserBookmarkEntity(
                        id = UUID.randomUUID().toString(),
                        title = tab.title,
                        url = tab.url,
                        folderName = folder,
                        tagsCsv = tags,
                        createdAt = System.currentTimeMillis()
                    )
                )
                _uiNotice.value = "Guardado en Marcadores ($folder)"
            }
        }
    }

    fun deleteBookmark(id: String) = viewModelScope.launch { dao.deleteBrowserBookmark(id) }

    fun exportBookmarksToUri(uri: Uri, asHtml: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val list = bookmarks.value
                val content = if (asHtml) {
                    BrowserFilterAndSecurityEngine.exportBookmarksAsNetscapeHtml(list)
                } else {
                    val arr = JSONArray()
                    list.forEach { b ->
                        arr.put(JSONObject().apply {
                            put("title", b.title)
                            put("url", b.url)
                            put("folder", b.folderName)
                            put("tags", b.tagsCsv)
                        })
                    }
                    arr.toString(2)
                }
                getApplication<Application>().contentResolver.openOutputStream(uri)?.use {
                    it.write(content.toByteArray(Charsets.UTF_8))
                }
            }.onSuccess { _uiNotice.value = "Marcadores exportados (${bookmarks.value.size})" }
                .onFailure { _uiNotice.value = "Error exportando marcadores: ${it.localizedMessage}" }
        }
    }

    fun importBookmarksFromUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val raw = getApplication<Application>().contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                val parsed = BrowserFilterAndSecurityEngine.parseBookmarksFromText(raw)
                parsed.forEach { dao.upsertBrowserBookmark(it) }
                parsed.size
            }.onSuccess { count -> _uiNotice.value = "$count marcadores importados" }
                .onFailure { _uiNotice.value = "Error importando marcadores: ${it.localizedMessage}" }
        }
    }

    fun enqueueDownload(url: String, fileName: String? = null) {
        downloader.enqueueDownload(
            scope = viewModelScope,
            rawUrl = url,
            suggestedFileName = fileName,
            userAgent = activeUserAgentString(),
            settings = settings.value,
            onStatusNotice = { _uiNotice.value = it }
        )
    }

    fun pauseOrDeleteDownload(download: BrowserDownloadEntity, deleteEntry: Boolean) {
        downloader.pauseOrCancel(download)
        if (deleteEntry) {
            viewModelScope.launch(Dispatchers.IO) {
                runCatching { File(download.localPath).delete() }
                dao.deleteBrowserDownload(download.id)
            }
        }
    }

    fun saveOfflinePageHtml(title: String, htmlContent: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val clean = title.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "pagina_offline" }
            val dir = File(getApplication<Application>().filesDir, "archivo_downloads/docs").apply { mkdirs() }
            val file = File(dir, "$clean.html")
            file.writeText(htmlContent, Charsets.UTF_8)
            withContext(Dispatchers.Main) {
                _uiNotice.value = "Página guardada offline: archivo_downloads/docs/${file.name}"
            }
        }
    }

    fun upsertSitePermission(perm: BrowserSitePermissionEntity) {
        viewModelScope.launch {
            dao.upsertBrowserSitePermission(perm.copy(updatedAt = System.currentTimeMillis()))
            _uiNotice.value = "Permisos de ${perm.domain} guardados"
        }
    }

    fun clearSelectiveData(clearHistory: Boolean, clearCookies: Boolean, clearCache: Boolean, clearPermissions: Boolean) {
        viewModelScope.launch {
            if (clearHistory) dao.clearBrowserHistory()
            if (clearPermissions) dao.clearBrowserSitePermissions()
            if (clearCookies) {
                runCatching { CookieManager.getInstance().removeAllCookies(null) }
                runCatching { WebStorage.getInstance().deleteAllData() }
            }
            if (clearCache) {
                runCatching { getApplication<Application>().cacheDir.deleteRecursively() }
            }
            _uiNotice.value = "Datos seleccionados eliminados"
        }
    }

    fun clearIncognitoEphemeralData() {
        runCatching { CookieManager.getInstance().removeSessionCookies(null) }
        runCatching { WebStorage.getInstance().deleteAllData() }
        _uiNotice.value = "Sesión Incógnito purgada de RAM y almacenamiento"
    }

    fun updateBrowserSettings(
        searchEngine: String? = null,
        customSearchUrl: String? = null,
        homeMode: String? = null,
        customHomeUrl: String? = null,
        addressBarBottom: Boolean? = null,
        adBlockLevel: String? = null,
        customRules: String? = null,
        whitelistDomains: String? = null,
        httpsOnly: Boolean? = null,
        darkReader: Boolean? = null,
        antiFingerprint: Boolean? = null,
        textZoomPct: Int? = null,
        forceZoom: Boolean? = null,
        maxThreads: Int? = null,
        wifiOnlyDl: Boolean? = null,
        autoSha256: Boolean? = null,
        clearOnExit: Boolean? = null,
        biometricIncognito: Boolean? = null,
        uaPreset: String? = null,
        customUa: String? = null,
        dohProvider: String? = null,
        dataSaver: Boolean? = null,
        diskCacheMb: Int? = null
    ) {
        viewModelScope.launch {
            preferences.updateBrowserSettings(
                searchEngine, customSearchUrl, homeMode, customHomeUrl, addressBarBottom,
                adBlockLevel, customRules, whitelistDomains, httpsOnly, darkReader, antiFingerprint,
                textZoomPct, forceZoom, maxThreads, wifiOnlyDl, autoSha256, clearOnExit,
                biometricIncognito, uaPreset, customUa, dohProvider, dataSaver, diskCacheMb
            )
        }
    }

    fun resetBrowserDefaults() {
        viewModelScope.launch {
            preferences.resetBrowserDefaults()
            _uiNotice.value = "Ajustes del Navegador restablecidos de fábrica"
        }
    }

    fun exportBrowserSettingsBackup(uri: Uri) {
        viewModelScope.launch {
            preferences.exportBackupToUri(uri)
                .onSuccess { _uiNotice.value = "Configuración exportada en JSON" }
                .onFailure { _uiNotice.value = "Error exportando respaldo: ${it.localizedMessage}" }
        }
    }

    fun importBrowserSettingsBackup(uri: Uri) {
        viewModelScope.launch {
            preferences.importBackupFromUri(uri)
                .onSuccess { _uiNotice.value = "Respaldo JSON restaurado" }
                .onFailure { _uiNotice.value = "Error importando respaldo: ${it.localizedMessage}" }
        }
    }

    fun toggleReaderModeForActiveTab() {
        val tab = activeTab()
        updateTab(tab.id) { it.copy(readerModeEnabled = !it.readerModeEnabled) }
    }

    fun toggleDarkReaderForActiveTab() {
        val tab = activeTab()
        updateTab(tab.id) { it.copy(darkReaderEnabled = !it.darkReaderEnabled) }
    }

    private fun updateTab(tabId: String, transform: (BrowserTabState) -> BrowserTabState) {
        _tabs.value = _tabs.value.map { if (it.id == tabId) transform(it) else it }
    }
}
