package com.example.ui.screens.browser

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.net.http.SslError
import android.os.Build
import android.speech.RecognizerIntent
import android.view.WindowManager
import android.webkit.ConsoleMessage
import android.webkit.CookieManager
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.BubbleChart
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.browser.BrowserFilterAndSecurityEngine
import com.example.domain.model.BrowserStorageEntry
import com.example.ui.BrowserViewModel
import com.example.ui.theme.InfinityOnlineGreen
import com.example.ui.theme.LocalInfinityTokens
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.ByteArrayInputStream

@SuppressLint("SetJavaScriptEnabled")
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BrowserRootScreen(
    browserViewModel: BrowserViewModel,
    onAnalyzeWithInfinity: (String) -> Unit,
    onOpenInTerminal: (String) -> Unit,
    onOpenDownloadsInFiles: (String) -> Unit,
    onOpenModuleSettings: () -> Unit = {},
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current

    val settings by browserViewModel.settings.collectAsStateWithLifecycle()
    val netEnv by browserViewModel.networkEnv.collectAsStateWithLifecycle()
    val tabs by browserViewModel.tabs.collectAsStateWithLifecycle()
    val activeTabId by browserViewModel.activeTabId.collectAsStateWithLifecycle()
    val activeTab = tabs.firstOrNull { it.id == activeTabId } ?: tabs.first()
    val omniboxText by browserViewModel.omniboxText.collectAsStateWithLifecycle()
    val bookmarks by browserViewModel.bookmarks.collectAsStateWithLifecycle()
    val history by browserViewModel.history.collectAsStateWithLifecycle()
    val downloads by browserViewModel.downloads.collectAsStateWithLifecycle()
    val sitePermissions by browserViewModel.sitePermissions.collectAsStateWithLifecycle()
    val networkLogs by browserViewModel.networkLogs.collectAsStateWithLifecycle()
    val consoleLogs by browserViewModel.consoleLogs.collectAsStateWithLifecycle()
    val storageEntries by browserViewModel.storageEntries.collectAsStateWithLifecycle()
    val incognitoUnlocked by browserViewModel.incognitoUnlocked.collectAsStateWithLifecycle()
    val uiNotice by browserViewModel.uiNotice.collectAsStateWithLifecycle()
    val pendingNavCommand by browserViewModel.pendingNavCommand.collectAsStateWithLifecycle()

    var showTabsSheet by remember { mutableStateOf(false) }
    var showBookmarksSheet by remember { mutableStateOf(false) }
    var showHistorySheet by remember { mutableStateOf(false) }
    var showDownloadsSheet by remember { mutableStateOf(false) }
    var showDevToolsSheet by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showSslDialog by remember { mutableStateOf(false) }
    var showQrDialog by remember { mutableStateOf(false) }
    var qrInput by remember { mutableStateOf("") }
    var pendingExternalAppUrl by remember { mutableStateOf<String?>(null) }
    var omniboxFocused by remember { mutableStateOf(false) }
    var readerTheme by remember { mutableStateOf("OLED") }

    val webViewRef = remember { mutableStateOf<WebView?>(null) }

    LaunchedEffect(Unit) {
        browserViewModel.markBrowserOpened()
    }

    val currentHost = remember(activeTab.url) {
        runCatching { Uri.parse(activeTab.url).host.orEmpty() }.getOrDefault("")
    }
    val sitePerm = remember(sitePermissions, currentHost) {
        sitePermissions.firstOrNull { it.domain == currentHost }
    }
    val isBookmarked = remember(bookmarks, activeTab.url) { bookmarks.any { it.url == activeTab.url } }

    DisposableEffect(activeTab.isIncognito) {
        val window = (context as? Activity)?.window
        if (activeTab.isIncognito) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        onDispose { window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE) }
    }

    LaunchedEffect(uiNotice) {
        if (!uiNotice.isNullOrBlank()) {
            snackbarHostState.showSnackbar(uiNotice!!)
            browserViewModel.clearNotice()
        }
    }

    LaunchedEffect(pendingNavCommand) {
        val cmd = pendingNavCommand
        if (cmd != null && !settings.isOfflineMode) {
            val targetWv = browserViewModel.getRetainedWebView(cmd.first) ?: webViewRef.value
            targetWv?.loadUrl(cmd.second)
            browserViewModel.clearPendingNavCommand()
        }
    }

    val voiceUrlLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        val spoken = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (!spoken.isNullOrBlank()) {
            browserViewModel.setOmniboxText(spoken)
            browserViewModel.navigateFromOmnibox(spoken)
        }
    }

    fun launchSpeechSearch() {
        runCatching {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_WEB_SEARCH)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-MX")
            }
            voiceUrlLauncher.launch(intent)
        }.onFailure {
            scope.launch { snackbarHostState.showSnackbar("Dictado por voz no disponible en este dispositivo") }
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            launchSpeechSearch()
        } else {
            scope.launch { snackbarHostState.showSnackbar("Permiso de micrófono denegado para búsqueda por voz") }
        }
    }

    val keyguardLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            browserViewModel.unlockIncognitoSession()
            browserViewModel.openUrlInNewTab("about:blank", incognito = true, container = "Anónimo")
            showTabsSheet = false
        }
    }

    BackHandler {
        val wv = webViewRef.value
        if (activeTab.url != "about:blank" && wv?.canGoBack() == true) {
            wv.goBack()
        } else {
            browserViewModel.minimizeToBubble()
            onBack()
        }
    }

    val omniboxAndBar: @Composable () -> Unit = {
        BrowserOmniboxBar(
            tab = activeTab,
            omniboxText = omniboxText,
            isBookmarked = isBookmarked,
            onOmniboxChange = { browserViewModel.setOmniboxText(it); omniboxFocused = true },
            onSubmit = {
                omniboxFocused = false
                browserViewModel.navigateFromOmnibox(omniboxText)
            },
            onMinimizeToBubble = {
                browserViewModel.minimizeToBubble()
                onBack()
            },
            onSslClick = { showSslDialog = true },
            onToggleBookmark = { browserViewModel.toggleBookmarkForCurrentTab() },
            onReloadOrStop = {
                val wv = webViewRef.value
                if (activeTab.isLoading) wv?.stopLoading() else wv?.reload()
            },
            onOpenMenu = { showOverflowMenu = true },
            overflowMenuContent = {
                DropdownMenu(
                    expanded = showOverflowMenu,
                    onDismissRequest = { showOverflowMenu = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Buscar por voz") },
                        leadingIcon = { Icon(Icons.Rounded.Mic, contentDescription = null) },
                        onClick = {
                            showOverflowMenu = false
                            val hasMic = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                            if (hasMic) launchSpeechSearch() else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Escanear / Pegar URL QR") },
                        leadingIcon = { Icon(Icons.Rounded.QrCodeScanner, contentDescription = null) },
                        onClick = { showOverflowMenu = false; showQrDialog = true }
                    )
                    DropdownMenuItem(
                        text = { Text("Descargas (${downloads.size})") },
                        leadingIcon = { Icon(Icons.Rounded.Download, contentDescription = null) },
                        onClick = { showOverflowMenu = false; showDownloadsSheet = true }
                    )
                    DropdownMenuItem(
                        text = { Text("Marcadores (${bookmarks.size})") },
                        leadingIcon = { Icon(Icons.Rounded.Bookmark, contentDescription = null) },
                        onClick = { showOverflowMenu = false; showBookmarksSheet = true }
                    )
                    DropdownMenuItem(
                        text = { Text("Historial") },
                        leadingIcon = { Icon(Icons.Rounded.History, contentDescription = null) },
                        onClick = { showOverflowMenu = false; showHistorySheet = true }
                    )
                    DropdownMenuItem(
                        text = { Text(if (activeTab.readerModeEnabled) "Salir Modo Lectura" else "Modo Lectura") },
                        leadingIcon = { Icon(Icons.Rounded.MenuBook, contentDescription = null) },
                        onClick = {
                            showOverflowMenu = false
                            browserViewModel.toggleReaderModeForActiveTab()
                            webViewRef.value?.evaluateJavascript(
                                BrowserFilterAndSecurityEngine.readerModeJs(!activeTab.readerModeEnabled, readerTheme),
                                null
                            )
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(if (activeTab.darkReaderEnabled) "Desactivar Dark Reader" else "Dark Reader") },
                        leadingIcon = { Icon(Icons.Rounded.DarkMode, contentDescription = null) },
                        onClick = {
                            showOverflowMenu = false
                            browserViewModel.toggleDarkReaderForActiveTab()
                            webViewRef.value?.evaluateJavascript(
                                BrowserFilterAndSecurityEngine.darkReaderCssJs(!activeTab.darkReaderEnabled),
                                null
                            )
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("DevTools e Inspector DOM") },
                        leadingIcon = { Icon(Icons.Rounded.Code, contentDescription = null) },
                        onClick = { showOverflowMenu = false; showDevToolsSheet = true }
                    )
                    DropdownMenuItem(
                        text = { Text("Ajustes del Navegador") },
                        leadingIcon = { Icon(Icons.Rounded.Tune, contentDescription = null) },
                        onClick = { showOverflowMenu = false; showSettingsSheet = true }
                    )
                    DropdownMenuItem(
                        text = { Text("Ajustes individuales de módulo") },
                        leadingIcon = { Icon(Icons.Rounded.Settings, contentDescription = null) },
                        onClick = { showOverflowMenu = false; onOpenModuleSettings() }
                    )
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text("Minimizar en burbuja") },
                        leadingIcon = { Icon(Icons.Rounded.BubbleChart, contentDescription = null, tint = cs.primary) },
                        onClick = {
                            showOverflowMenu = false
                            browserViewModel.minimizeToBubble()
                            onBack()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Cerrar navegador por completo", color = cs.error, fontWeight = FontWeight.Bold) },
                        leadingIcon = { Icon(Icons.Rounded.PowerSettingsNew, contentDescription = null, tint = cs.error) },
                        onClick = {
                            showOverflowMenu = false
                            browserViewModel.closeBrowserSessionCompletely()
                            onBack()
                        },
                        modifier = Modifier.testTag("browser_close_completely_btn")
                    )
                }
            }
        )
    }

    Scaffold(
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Column(modifier = Modifier.fillMaxWidth().background(cs.surface).statusBarsPadding()) {
                if (!settings.browserAddressBarBottom) {
                    omniboxAndBar()
                }
                if (activeTab.isLoading) {
                    LinearProgressIndicator(progress = { activeTab.progress / 100f }, color = cs.primary, modifier = Modifier.fillMaxWidth().height(2.dp))
                }
                HorizontalDivider(color = tokens.borderColor)
            }
        },
        bottomBar = {
            Column(modifier = Modifier.fillMaxWidth().background(cs.surface).navigationBarsPadding()) {
                HorizontalDivider(color = tokens.borderColor)
                if (settings.browserAddressBarBottom) {
                    omniboxAndBar()
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    modifier = Modifier.fillMaxWidth().height(42.dp).padding(horizontal = 4.dp)
                ) {
                    IconButton(onClick = { webViewRef.value?.goBack() }, modifier = Modifier.size(38.dp)) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Atrás", tint = cs.onSurface, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = { webViewRef.value?.goForward() }, modifier = Modifier.size(38.dp)) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "Adelante", tint = cs.onSurface, modifier = Modifier.size(18.dp))
                    }
                    Surface(
                        color = tokens.cardColor,
                        shape = RoundedCornerShape(7.dp),
                        border = BorderStroke(1.dp, cs.primary),
                        modifier = Modifier.clip(RoundedCornerShape(7.dp)).clickable { showTabsSheet = true }.testTag("browser_tabs_btn")
                    ) {
                        Text("${tabs.size}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = cs.primary, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                    }
                    IconButton(
                        onClick = { browserViewModel.minimizeToBubble(); onBack() },
                        modifier = Modifier.size(38.dp).testTag("browser_back_to_app")
                    ) {
                        Icon(Icons.Rounded.BubbleChart, contentDescription = "Minimizar en burbuja", tint = cs.primary, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = { showDownloadsSheet = true }, modifier = Modifier.size(38.dp).testTag("browser_downloads_btn")) {
                        Icon(Icons.Rounded.Download, contentDescription = "Descargas", tint = cs.onSurface, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = { showDevToolsSheet = true }, modifier = Modifier.size(38.dp).testTag("browser_devtools_btn")) {
                        Icon(Icons.Rounded.Code, contentDescription = "DevTools", tint = cs.onSurface, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = { showSettingsSheet = true }, modifier = Modifier.size(38.dp).testTag("browser_settings_btn")) {
                        Icon(Icons.Rounded.Settings, contentDescription = "Ajustes Navegador", tint = cs.onSurface, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            if (settings.isOfflineMode && activeTab.url.startsWith("http", true)) {
                OfflineBrowserNotice(
                    url = activeTab.url,
                    onGoHome = { browserViewModel.navigateFromOmnibox("about:blank") }
                )
            } else if (activeTab.url == "about:blank") {
                BrowserHomeLaunchpad(
                    bookmarks = bookmarks,
                    netSummary = netEnv.shortSummary(),
                    adBlockLabel = browserViewModel.activeAdBlockLevel().label,
                    onOpenUrl = { browserViewModel.navigateFromOmnibox(it) },
                    onOpenDownloads = { showDownloadsSheet = true },
                    onOpenDevTools = { showDevToolsSheet = true },
                    onOpenTerminal = { onOpenInTerminal("about:blank") }
                )
            } else {
                androidx.compose.runtime.key(activeTab.id) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            browserViewModel.getOrCreateWebView(activeTab.id) {
                                WebView(ctx).apply {
                                    setDownloadListener { url, _, contentDisp, mime, _ ->
                                        val guessed = android.webkit.URLUtil.guessFileName(url, contentDisp, mime)
                                        browserViewModel.enqueueDownload(url, guessed)
                                    }
                                    webChromeClient = object : WebChromeClient() {
                                        override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                            browserViewModel.onPageProgress(activeTab.id, newProgress)
                                        }
                                        override fun onReceivedTitle(view: WebView?, title: String?) {
                                            browserViewModel.onPageTitleOrUrlChanged(activeTab.id, view?.url ?: activeTab.url, title, true)
                                        }
                                        override fun onConsoleMessage(cm: ConsoleMessage?): Boolean {
                                            if (cm != null) {
                                                browserViewModel.recordConsoleLog(cm.messageLevel().name, cm.message(), "${cm.sourceId()}:${cm.lineNumber()}")
                                            }
                                            return super.onConsoleMessage(cm)
                                        }
                                    }
                                    webViewClient = object : WebViewClient() {
                                        override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?): WebResourceResponse? {
                                            val reqUrl = request?.url?.toString() ?: return null
                                            val match = BrowserFilterAndSecurityEngine.evaluateRequest(
                                                requestUrl = reqUrl,
                                                pageHost = currentHost,
                                                level = browserViewModel.activeAdBlockLevel(),
                                                customRulesRaw = settings.browserCustomFilterRules,
                                                whitelistRaw = settings.browserWhitelistDomains
                                            )
                                            browserViewModel.recordNetworkInterception(activeTab.id, reqUrl, match.blocked, match.category)
                                            return if (match.blocked) {
                                                WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
                                            } else null
                                        }

                                        override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                                            val url = request?.url?.toString() ?: return false
                                            if (BrowserFilterAndSecurityEngine.isExternalAppScheme(url)) {
                                                pendingExternalAppUrl = url
                                                return true
                                            }
                                            val clean = BrowserFilterAndSecurityEngine.sanitizeAndUpgradeUrl(url, settings.browserHttpsOnly)
                                            if (clean != url) {
                                                view?.loadUrl(clean)
                                                return true
                                            }
                                            return false
                                        }

                                        override fun onReceivedSslError(view: WebView?, handler: SslErrorHandler?, error: SslError?) {
                                            handler?.cancel()
                                            browserViewModel.onPageTitleOrUrlChanged(activeTab.id, view?.url ?: activeTab.url, view?.title, false)
                                            scope.launch { snackbarHostState.showSnackbar("Certificado SSL bloqueado por seguridad") }
                                        }

                                        override fun onPageFinished(view: WebView?, url: String?) {
                                            if (url != null) {
                                                browserViewModel.onPageTitleOrUrlChanged(activeTab.id, url, view?.title, true)
                                            }
                                            if (settings.browserAntiFingerprint) {
                                                view?.evaluateJavascript(BrowserFilterAndSecurityEngine.antiFingerprintJs(), null)
                                            }
                                            if (activeTab.darkReaderEnabled) {
                                                view?.evaluateJavascript(BrowserFilterAndSecurityEngine.darkReaderCssJs(true), null)
                                            }
                                            extractPageInspection(view, activeTab.id, url.orEmpty(), browserViewModel)
                                        }
                                    }
                                    loadUrl(activeTab.url)
                                }
                            }.also { wv ->
                                webViewRef.value = wv
                                if (wv.url.isNullOrBlank() && activeTab.url != "about:blank") {
                                    wv.loadUrl(activeTab.url)
                                }
                            }
                        },
                        update = { wv ->
                            webViewRef.value = wv
                            wv.settings.apply {
                                javaScriptEnabled = (sitePerm?.jsEnabled ?: true) && !settings.securityWebStrictMode
                                domStorageEnabled = true
                                textZoom = settings.browserTextZoomPct.coerceIn(50, 200)
                                builtInZoomControls = settings.browserForceZoom
                                displayZoomControls = false
                                loadsImagesAutomatically = !settings.browserDataSaver
                                userAgentString = browserViewModel.activeUserAgentString()
                                mixedContentMode = if (settings.securityBlockMixedContent || settings.securityWebStrictMode) {
                                    WebSettings.MIXED_CONTENT_NEVER_ALLOW
                                } else {
                                    WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                                }
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                    safeBrowsingEnabled = true
                                }
                            }
                            CookieManager.getInstance().setAcceptCookie((sitePerm?.cookiesEnabled ?: true) && !activeTab.isIncognito)
                        }
                    )
                }
            }

            if (omniboxFocused && omniboxText.isNotBlank()) {
                val suggestions = remember(omniboxText, bookmarks, history) {
                    (bookmarks.map { it.title to it.url } + history.map { it.title to it.url })
                        .distinctBy { it.second }
                        .filter { it.first.contains(omniboxText, true) || it.second.contains(omniboxText, true) }
                        .take(5)
                }
                if (suggestions.isNotEmpty()) {
                    Surface(
                        color = tokens.cardColor,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, cs.primary),
                        modifier = Modifier.fillMaxWidth().padding(12.dp).align(if (settings.browserAddressBarBottom) Alignment.BottomCenter else Alignment.TopCenter)
                    ) {
                        Column(modifier = Modifier.padding(6.dp)) {
                            suggestions.forEach { (title, url) ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth().clickable {
                                        omniboxFocused = false
                                        browserViewModel.setOmniboxText(url)
                                        browserViewModel.navigateFromOmnibox(url)
                                    }.padding(8.dp)
                                ) {
                                    Icon(Icons.Rounded.Public, contentDescription = null, tint = cs.primary, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column {
                                        Text(title, style = MaterialTheme.typography.labelMedium, color = cs.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(url, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showTabsSheet) {
        BrowserTabsSheet(
            tabs = tabs,
            activeTabId = activeTab.id,
            incognitoLocked = settings.browserBiometricIncognito && !incognitoUnlocked,
            onUnlockIncognito = {
                val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
                @Suppress("DEPRECATION")
                val intent = km?.createConfirmDeviceCredentialIntent("Modo Incógnito Infinity", "Confirma tu identidad para abrir pestañas privadas")
                if (intent != null) keyguardLauncher.launch(intent) else browserViewModel.unlockIncognitoSession()
            },
            onSelectTab = {
                browserViewModel.selectTab(it)
                val target = tabs.firstOrNull { t -> t.id == it }
                if (target != null && target.url != "about:blank") webViewRef.value?.loadUrl(target.url)
            },
            onCloseTab = browserViewModel::closeTab,
            onTogglePin = browserViewModel::togglePinTab,
            onAssignGroupContainer = browserViewModel::assignTabGroupAndContainer,
            onNewTab = { inc, cont -> browserViewModel.openUrlInNewTab("about:blank", inc, cont) },
            onDismiss = { showTabsSheet = false }
        )
    }

    if (showBookmarksSheet) {
        BrowserBookmarksSheet(
            bookmarks = bookmarks,
            currentUrl = activeTab.url,
            onOpenUrl = { browserViewModel.navigateFromOmnibox(it) },
            onToggleCurrentBookmark = browserViewModel::toggleBookmarkForCurrentTab,
            onDeleteBookmark = browserViewModel::deleteBookmark,
            onExportBookmarks = browserViewModel::exportBookmarksToUri,
            onImportBookmarks = browserViewModel::importBookmarksFromUri,
            onDismiss = { showBookmarksSheet = false }
        )
    }

    if (showHistorySheet) {
        BrowserHistorySheet(
            history = history,
            onOpenUrl = { browserViewModel.navigateFromOmnibox(it) },
            onClearHistory = { browserViewModel.clearSelectiveData(true, false, false, false) },
            onDismiss = { showHistorySheet = false }
        )
    }

    if (showDownloadsSheet) {
        BrowserDownloadsSheet(
            downloads = downloads,
            onStartManualDownload = { browserViewModel.enqueueDownload(it, null) },
            onPauseOrDelete = browserViewModel::pauseOrDeleteDownload,
            onOpenInFiles = { path -> onOpenDownloadsInFiles(path) },
            onDismiss = { showDownloadsSheet = false }
        )
    }

    if (showDevToolsSheet) {
        BrowserDevToolsSheet(
            tab = activeTab,
            settings = settings,
            networkLogs = networkLogs,
            consoleLogs = consoleLogs,
            storageEntries = storageEntries,
            onEvalJs = { code ->
                webViewRef.value?.evaluateJavascript(code) { res ->
                    browserViewModel.recordConsoleLog("EVAL", res ?: "null", "DevTools")
                }
            },
            onRefreshStorageAndDom = { extractPageInspection(webViewRef.value, activeTab.id, activeTab.url, browserViewModel) },
            onUpdateUserAgent = { preset, custom ->
                browserViewModel.updateBrowserSettings(uaPreset = preset, customUa = custom)
                webViewRef.value?.reload()
            },
            onSaveOfflineHtml = browserViewModel::saveOfflinePageHtml,
            onAnalyzeWithInfinity = onAnalyzeWithInfinity,
            onOpenInTerminal = onOpenInTerminal,
            onDismiss = { showDevToolsSheet = false }
        )
    }

    if (showSettingsSheet) {
        BrowserSettingsSheet(
            settings = settings,
            currentHost = currentHost,
            sitePermissions = sitePermissions,
            onUpdateSettings = browserViewModel::updateBrowserSettings,
            onUpsertSitePermission = browserViewModel::upsertSitePermission,
            onClearSelective = browserViewModel::clearSelectiveData,
            onExportBackup = browserViewModel::exportBrowserSettingsBackup,
            onImportBackup = browserViewModel::importBrowserSettingsBackup,
            onResetDefaults = browserViewModel::resetBrowserDefaults,
            onDismiss = { showSettingsSheet = false }
        )
    }

    if (showSslDialog) {
        AlertDialog(
            onDismissRequest = { showSslDialog = false },
            title = { Text("Seguridad e Identidad TLS", color = cs.primary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(activeTab.sslSummary, style = MaterialTheme.typography.bodyMedium, color = if (activeTab.isHttps) InfinityOnlineGreen else cs.error)
                    Text("Host: ${currentHost.ifBlank { "Local" }}\nAds bloqueados: ${activeTab.blockedAdsCount}\nRastreadores bloqueados: ${activeTab.blockedTrackersCount}", style = MaterialTheme.typography.bodySmall)
                    OutlinedButton(onClick = {
                        webViewRef.value?.evaluateJavascript(BrowserFilterAndSecurityEngine.elementPickerJs()) { msg ->
                            scope.launch { snackbarHostState.showSnackbar(msg.trim('"')) }
                        }
                        showSslDialog = false
                    }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Rounded.CleaningServices, contentDescription = null, tint = cs.primary)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Selector visual: ocultar banner/elemento")
                    }
                    Button(
                        onClick = {
                            showSslDialog = false
                            onAnalyzeWithInfinity("Analiza la seguridad y contenido de esta URL (${activeTab.url}):\n${activeTab.pageTextPreview.take(1200)}")
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Analizar con Infinity")
                    }
                    OutlinedButton(
                        onClick = { showSslDialog = false; onOpenInTerminal(activeTab.url) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Terminal, contentDescription = null, tint = cs.primary)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Abrir en Terminal (\$CURRENT_URL)")
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showSslDialog = false }) { Text("Cerrar") } }
        )
    }

    if (showQrDialog) {
        AlertDialog(
            onDismissRequest = { showQrDialog = false },
            title = { Text("Abrir URL / Payload QR", color = cs.primary) },
            text = {
                OutlinedTextField(
                    value = qrInput,
                    onValueChange = { qrInput = it },
                    label = { Text("Pega URL o texto de código QR") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (qrInput.isNotBlank()) {
                            browserViewModel.navigateFromOmnibox(qrInput.trim())
                            qrInput = ""
                        }
                        showQrDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary)
                ) { Text("Navegar") }
            },
            dismissButton = { TextButton(onClick = { showQrDialog = false }) { Text("Cancelar") } }
        )
    }

    if (pendingExternalAppUrl != null) {
        AlertDialog(
            onDismissRequest = { pendingExternalAppUrl = null },
            title = { Text("Enlace a Aplicación Externa", color = cs.primary) },
            text = { Text("¿Permitir abrir este enlace externo?\n${pendingExternalAppUrl}") },
            confirmButton = {
                Button(onClick = {
                    val target = pendingExternalAppUrl
                    pendingExternalAppUrl = null
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(target))) }
                }, colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary)) {
                    Text("Abrir App")
                }
            },
            dismissButton = { TextButton(onClick = { pendingExternalAppUrl = null }) { Text("Bloquear") } }
        )
    }
}

@Composable
private fun BrowserOmniboxBar(
    tab: com.example.domain.model.BrowserTabState,
    omniboxText: String,
    isBookmarked: Boolean,
    onOmniboxChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onMinimizeToBubble: () -> Unit,
    onSslClick: () -> Unit,
    onToggleBookmark: () -> Unit,
    onReloadOrStop: () -> Unit,
    onOpenMenu: () -> Unit,
    overflowMenuContent: @Composable () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current
    Surface(
        color = cs.background,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, if (tab.isIncognito) Color(0xFFA855F7) else tokens.borderColor),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.height(40.dp).padding(horizontal = 4.dp)) {
            IconButton(onClick = onMinimizeToBubble, modifier = Modifier.size(30.dp).testTag("browser_minimize_bubble_btn")) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Minimizar en burbuja",
                    tint = cs.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
            }
            IconButton(onClick = onSslClick, modifier = Modifier.size(30.dp).testTag("browser_ssl_btn")) {
                Icon(
                    imageVector = if (tab.isHttps) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                    contentDescription = "Estado TLS / Herramientas página",
                    tint = if (tab.isHttps) InfinityOnlineGreen else cs.primary,
                    modifier = Modifier.size(16.dp)
                )
            }
            Box(modifier = Modifier.weight(1f).padding(horizontal = 4.dp)) {
                if (omniboxText.isEmpty()) {
                    Text(
                        if (tab.isIncognito) "Incógnito · Buscar o URL…" else "Buscar o escribir URL…",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = omniboxText,
                    onValueChange = onOmniboxChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodySmall.copy(color = cs.onSurface),
                    cursorBrush = SolidColor(cs.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = { onSubmit() }),
                    modifier = Modifier.fillMaxWidth().testTag("browser_omnibox_input")
                )
            }
            IconButton(onClick = onToggleBookmark, modifier = Modifier.size(30.dp)) {
                Icon(if (isBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder, contentDescription = "Marcador", tint = cs.primary, modifier = Modifier.size(16.dp))
            }
            IconButton(onClick = onReloadOrStop, modifier = Modifier.size(30.dp)) {
                Icon(if (tab.isLoading) Icons.Rounded.Close else Icons.Rounded.Refresh, contentDescription = "Recargar", tint = cs.onSurface, modifier = Modifier.size(16.dp))
            }
            Box {
                IconButton(onClick = onOpenMenu, modifier = Modifier.size(30.dp).testTag("browser_overflow_menu_btn")) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = "Menú del navegador", tint = cs.onSurface, modifier = Modifier.size(17.dp))
                }
                overflowMenuContent()
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BrowserHomeLaunchpad(
    bookmarks: List<com.example.data.local.BrowserBookmarkEntity>,
    netSummary: String,
    adBlockLabel: String,
    onOpenUrl: (String) -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenDevTools: () -> Unit,
    onOpenTerminal: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Surface(color = tokens.cardColor, shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, cs.primary.copy(alpha = 0.5f)), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Shield, contentDescription = null, tint = cs.primary, modifier = Modifier.size(22.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Portal Web Infinity · Escudo Activo", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = cs.primary)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Red: $netSummary\nAdBlock: $adBlockLabel · HTTPS-Only · Anti-Fingerprinting", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                }
            }
        }
        item {
            Text("Accesos Técnicos Rápidos", style = MaterialTheme.typography.titleSmall, color = cs.primary)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
                listOf(
                    "DuckDuckGo" to "https://duckduckgo.com",
                    "Android Docs" to "https://developer.android.com",
                    "GitHub" to "https://github.com",
                    "Kotlin" to "https://kotlinlang.org"
                ).forEach { (lbl, url) ->
                    Button(
                        onClick = { onOpenUrl(url) },
                        colors = ButtonDefaults.buttonColors(containerColor = tokens.cardColor, contentColor = cs.primary),
                        border = BorderStroke(1.dp, cs.primary.copy(alpha = 0.45f))
                    ) { Text(lbl) }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = onOpenDownloads, modifier = Modifier.weight(1f)) { Text("Descargas", style = MaterialTheme.typography.labelSmall) }
                OutlinedButton(onClick = onOpenDevTools, modifier = Modifier.weight(1f)) { Text("DevTools", style = MaterialTheme.typography.labelSmall) }
                OutlinedButton(onClick = onOpenTerminal, modifier = Modifier.weight(1f)) { Text(">_ Terminal", style = MaterialTheme.typography.labelSmall) }
            }
        }
        if (bookmarks.isNotEmpty()) {
            item { Text("Tus Marcadores", style = MaterialTheme.typography.titleSmall, color = cs.primary) }
            items(bookmarks.take(10), key = { it.id }) { bm ->
                Surface(color = tokens.cardColor, shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, tokens.borderColor), modifier = Modifier.fillMaxWidth().clickable { onOpenUrl(bm.url) }) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(10.dp)) {
                        Icon(Icons.Rounded.Bookmark, contentDescription = null, tint = cs.primary, modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(bm.title, style = MaterialTheme.typography.labelLarge, color = cs.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(bm.url, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OfflineBrowserNotice(url: String, onGoHome: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize().padding(24.dp)) {
        Surface(color = cs.surface, shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, cs.primary)) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(20.dp)) {
                Icon(Icons.Rounded.Shield, contentDescription = null, tint = cs.primary, modifier = Modifier.size(34.dp))
                Spacer(modifier = Modifier.height(10.dp))
                Text("Modo Offline de Infinity Activo", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = cs.primary)
                Spacer(modifier = Modifier.height(6.dp))
                Text("Se bloqueó la navegación saliente hacia $url. Desactiva Offline en Ajustes para navegar.", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                Spacer(modifier = Modifier.height(12.dp))
                Button(onClick = onGoHome, colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary)) {
                    Text("Volver al Portal Local")
                }
            }
        }
    }
}

private fun extractPageInspection(
    view: WebView?,
    tabId: String,
    url: String,
    browserViewModel: BrowserViewModel
) {
    if (view == null) return
    view.evaluateJavascript(
        "(function(){ return JSON.stringify({ html: (document.documentElement.outerHTML || '').slice(0, 60000), text: (document.body ? document.body.innerText : '').slice(0, 8000), ls: JSON.stringify(localStorage), ss: JSON.stringify(sessionStorage) }); })();"
    ) { raw ->
        runCatching {
            val cleanJson = raw?.removeSurrounding("\"")
                ?.replace("\\\"", "\"")
                ?.replace("\\\\", "\\")
                ?.replace("\\n", "\n")
                ?: return@runCatching
            val obj = JSONObject(cleanJson)
            browserViewModel.updateDomAndPreview(tabId, obj.optString("html"), obj.optString("text"))

            val entries = mutableListOf<BrowserStorageEntry>()
            val cookies = runCatching { CookieManager.getInstance().getCookie(url).orEmpty() }.getOrDefault("")
            if (cookies.isNotBlank()) {
                cookies.split(";").forEach { c ->
                    val k = c.substringBefore("=").trim()
                    val v = c.substringAfter("=", "").trim()
                    if (k.isNotBlank()) entries.add(BrowserStorageEntry("Cookie", k, v))
                }
            }
            fun parseStore(type: String, rawMap: String) {
                runCatching {
                    val m = JSONObject(rawMap)
                    val keys = m.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        entries.add(BrowserStorageEntry(type, k, m.optString(k)))
                    }
                }
            }
            parseStore("localStorage", obj.optString("ls"))
            parseStore("sessionStorage", obj.optString("ss"))
            browserViewModel.updateStorageEntries(entries)
        }
    }
}
