package com.example

import android.content.res.Configuration
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.data.media.MediaPlaybackController
import com.example.data.network.InfinityEnvironmentObserver
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Preview
import androidx.compose.material.icons.rounded.QuestionAnswer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import coil.compose.AsyncImage
import com.example.data.local.StudioProjectEntity
import com.example.domain.model.CoreModuleId
import com.example.domain.model.TerminalShellProfile
import com.example.service.InfinityNotificationHelper
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.luminance
import com.example.ui.BrowserViewModel
import com.example.ui.FilesViewModel
import com.example.ui.InfinityViewModel
import com.example.ui.StartupViewModel
import com.example.ui.StudioViewModel
import com.example.ui.SystemViewModel
import com.example.ui.TerminalViewModel
import com.example.ui.ToolsViewModel
import com.example.core.orchestrator.AiRoutingMode
import com.example.ui.components.ConnectionCenterSheet
import com.example.ui.components.FloatingBrowserBubbleOverlay
import com.example.ui.components.InfinityDrawerContent
import com.example.ui.components.ModuleSettingsSheet
import com.example.ui.components.PermissionsCenterSheet
import com.example.ui.screens.ChatbotScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.automation.AutomationRootScreen
import com.example.ui.screens.browser.BrowserRootScreen
import com.example.ui.screens.files.FilesRootScreen
import com.example.ui.screens.mcpskills.McpSkillsRootScreen
import com.example.ui.screens.media.MediaRootScreen
import com.example.ui.screens.portal.PortalRootScreen
import com.example.ui.screens.security.SecurityRootScreen
import com.example.ui.screens.startup.InfinityBootScreen
import com.example.ui.screens.studio.StudioRootScreen
import com.example.ui.screens.system.SystemRootScreen
import com.example.ui.screens.terminal.TerminalRootScreen
import com.example.ui.screens.tools.ToolsRootScreen
import com.example.ui.theme.InfinityTheme
import com.example.ui.theme.LocalInfinityTokens
import com.example.ui.theme.MonoFontFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject
import kotlin.math.roundToInt

private const val ROUTE_SETTINGS = "settings"

class MainActivity : ComponentActivity() {
    @Volatile
    private var mediaVolumeSkipEnabledFlag: Boolean = false

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (mediaVolumeSkipEnabledFlag && event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            if (MediaPlaybackController.getInstance(applicationContext).onHardwareVolumeKey(event.keyCode, true)) {
                return true
            }
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        com.example.service.AppCheckInitializer.configureAppCheck(this, intent)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        InfinityNotificationHelper.ensureChannels(this)
        InfinityEnvironmentObserver.getInstance(applicationContext)
        setContent {
            val startupViewModel: StartupViewModel = viewModel()
            val viewModel: InfinityViewModel = viewModel()
            val studioViewModel: StudioViewModel = viewModel()
            val toolsViewModel: ToolsViewModel = viewModel()
            val systemViewModel: SystemViewModel = viewModel()
            val filesViewModel: FilesViewModel = viewModel()
            val terminalViewModel: TerminalViewModel = viewModel()
            val browserViewModel: BrowserViewModel = viewModel()
            val settings by viewModel.settings.collectAsStateWithLifecycle()

            LaunchedEffect(settings.mediaVolumeSkipEnabled, settings.mediaShowCoverNotification) {
                mediaVolumeSkipEnabledFlag = settings.mediaVolumeSkipEnabled
                MediaPlaybackController.getInstance(applicationContext).syncPreferences(
                    showCoverNotification = settings.mediaShowCoverNotification,
                    volumeSkipEnabled = settings.mediaVolumeSkipEnabled
                )
            }

            val bootState by startupViewModel.bootState.collectAsStateWithLifecycle()
            val enteredMainApp by startupViewModel.enteredMainApp.collectAsStateWithLifecycle()
            val inspectBootDiagnostics by startupViewModel.inspectBootDiagnostics.collectAsStateWithLifecycle()
            val bootNotice by startupViewModel.notice.collectAsStateWithLifecycle()
            var showPermissionsSheet by remember { mutableStateOf(false) }

            LaunchedEffect(bootState.isCompleted, settings.onboardingPermissionsCompleted, enteredMainApp) {
                if (bootState.isCompleted && !settings.onboardingPermissionsCompleted && !enteredMainApp) {
                    showPermissionsSheet = true
                }
            }

            InfinityTheme(settings = settings) {
                val isLightBg = MaterialTheme.colorScheme.background.luminance() > 0.5f
                SideEffect {
                    enableEdgeToEdge(
                        statusBarStyle = if (isLightBg) {
                            SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                        } else {
                            SystemBarStyle.dark(Color.TRANSPARENT)
                        },
                        navigationBarStyle = if (isLightBg) {
                            SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                        } else {
                            SystemBarStyle.dark(Color.TRANSPARENT)
                        }
                    )
                }

                if (!enteredMainApp || inspectBootDiagnostics) {
                    InfinityBootScreen(
                        bootState = bootState,
                        notice = bootNotice,
                        onClearNotice = startupViewModel::clearNotice,
                        onRetryVerification = { startupViewModel.startRealInitialization(autoEnterWhenReady = false) },
                        onContinueToApp = startupViewModel::enterAppNow,
                        onOpenPermissionsAudit = { showPermissionsSheet = true },
                        onEnqueueDownload = startupViewModel::enqueueAuthorizedDownload,
                        onRemoveDownload = startupViewModel::removeDownload
                    )
                } else {
                    InfinityAppRoot(
                        viewModel = viewModel,
                        studioViewModel = studioViewModel,
                        toolsViewModel = toolsViewModel,
                        systemViewModel = systemViewModel,
                        filesViewModel = filesViewModel,
                        terminalViewModel = terminalViewModel,
                        browserViewModel = browserViewModel,
                        onOpenPermissionsAudit = { showPermissionsSheet = true },
                        onOpenBootDiagnostics = startupViewModel::openBootDiagnosticsOverlay
                    )
                }

                if (showPermissionsSheet) {
                    PermissionsCenterSheet(
                        settings = settings,
                        onDismiss = {
                            showPermissionsSheet = false
                            viewModel.markOnboardingPermissionsCompleted()
                        },
                        onContinueToApp = if (!enteredMainApp) {
                            {
                                viewModel.markOnboardingPermissionsCompleted()
                                startupViewModel.enterAppNow()
                            }
                        } else null
                    )
                }
            }
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        runCatching {
            InfinityEnvironmentObserver.getInstance(applicationContext)
                .refreshSnapshot("Configuración Android actualizada")
        }
    }
}

@Composable
fun InfinityAppRoot(
    viewModel: InfinityViewModel,
    studioViewModel: StudioViewModel,
    toolsViewModel: ToolsViewModel,
    systemViewModel: SystemViewModel,
    filesViewModel: FilesViewModel,
    terminalViewModel: TerminalViewModel,
    browserViewModel: BrowserViewModel,
    onOpenPermissionsAudit: () -> Unit = {},
    onOpenBootDiagnostics: () -> Unit = {}
) {
    val navController = rememberNavController()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: CoreModuleId.CHATBOT.route

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val sessions by viewModel.sessions.collectAsStateWithLifecycle()
    val activeSessionId by viewModel.activeSessionId.collectAsStateWithLifecycle()
    val messages by viewModel.activeMessages.collectAsStateWithLifecycle()
    val streamState by viewModel.streamState.collectAsStateWithLifecycle()
    val composerText by viewModel.composerText.collectAsStateWithLifecycle()
    val stagedAttachments by viewModel.stagedAttachments.collectAsStateWithLifecycle()
    val uiNotice by viewModel.uiNotice.collectAsStateWithLifecycle()
    val connectors by viewModel.connectors.collectAsStateWithLifecycle()
    val memories by viewModel.memories.collectAsStateWithLifecycle()
    val rules by viewModel.rules.collectAsStateWithLifecycle()
    val skills by viewModel.skills.collectAsStateWithLifecycle()
    val onDeviceModels by viewModel.onDeviceModels.collectAsStateWithLifecycle()
    val pendingAction by viewModel.pendingAction.collectAsStateWithLifecycle()
    val matchingMessageSessionIds by viewModel.matchingMessageSessionIds.collectAsStateWithLifecycle()
    val hardwareTelemetry by studioViewModel.hardwareTelemetry.collectAsStateWithLifecycle()
    val activeProject by studioViewModel.activeProject.collectAsStateWithLifecycle()
    val automationRules by studioViewModel.automationRules.collectAsStateWithLifecycle()
    val eventHistory by studioViewModel.eventHistory.collectAsStateWithLifecycle()
    val browserSessionActive by browserViewModel.isSessionActive.collectAsStateWithLifecycle()
    val browserTabs by browserViewModel.tabs.collectAsStateWithLifecycle()
    val browserActiveTabId by browserViewModel.activeTabId.collectAsStateWithLifecycle()
    val orchestratorStatus by viewModel.orchestratorStatus.collectAsStateWithLifecycle()
    val auditEvents by viewModel.auditEvents.collectAsStateWithLifecycle()
    val capabilities by viewModel.capabilities.collectAsStateWithLifecycle()
    val taskQueue by viewModel.taskQueue.collectAsStateWithLifecycle()
    val connectionAccounts by viewModel.connectionAccounts.collectAsStateWithLifecycle()
    val storageTiersReport by viewModel.storageTiersReport.collectAsStateWithLifecycle()
    val updaterReport by viewModel.updaterReport.collectAsStateWithLifecycle()
    val activeModules by viewModel.activeModules.collectAsStateWithLifecycle()
    val pendingModuleLimitPrompt by viewModel.pendingModuleLimitPrompt.collectAsStateWithLifecycle()
    val ragDocuments by viewModel.ragDocuments.collectAsStateWithLifecycle()
    val rmeeRecords by viewModel.rmeeRecords.collectAsStateWithLifecycle()
    val ragSearchHits by viewModel.ragSearchHits.collectAsStateWithLifecycle()
    var activeModuleSettings by remember { mutableStateOf<CoreModuleId?>(null) }
    var showMcpConnectionsSheet by remember { mutableStateOf(false) }

    LaunchedEffect(settings.miniHudEnabled) {
        while (settings.miniHudEnabled) {
            studioViewModel.refreshHardwareTelemetry()
            delay(3000L)
        }
    }

    fun navigateSingleTop(route: String) {
        navController.navigate(route) {
            launchSingleTop = true
            popUpTo(CoreModuleId.CHATBOT.route) { saveState = true }
            restoreState = true
        }
    }

    fun navigateToModule(module: CoreModuleId) {
        if (viewModel.requestOpenModule(module)) {
            navigateSingleTop(module.route)
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = currentRoute == CoreModuleId.CHATBOT.route,
        drawerContent = {
            InfinityDrawerContent(
                sessions = sessions,
                activeSessionId = activeSessionId,
                currentRoute = currentRoute,
                settings = settings,
                activeModules = activeModules,
                matchingMessageSessionIds = matchingMessageSessionIds,
                onSearchFullText = viewModel::searchHistoryFullText,
                onTogglePinSession = viewModel::togglePinSession,
                onNewChat = {
                    viewModel.startNewChat()
                    scope.launch { drawerState.close() }
                    navigateSingleTop(CoreModuleId.CHATBOT.route)
                },
                onSelectSession = { id ->
                    viewModel.selectSession(id)
                    scope.launch { drawerState.close() }
                    navigateSingleTop(CoreModuleId.CHATBOT.route)
                },
                onDeleteSession = { id -> viewModel.deleteSession(id) },
                onNavigateModule = { module ->
                    scope.launch { drawerState.close() }
                    navigateToModule(module)
                },
                onCloseActiveModule = { module ->
                    viewModel.closeActiveModule(module)
                    if (currentRoute == module.route) {
                        navigateSingleTop(CoreModuleId.CHATBOT.route)
                    }
                },
                onOpenSettings = {
                    scope.launch { drawerState.close() }
                    navigateSingleTop(ROUTE_SETTINGS)
                },
                onOpenBootDiagnostics = {
                    scope.launch { drawerState.close() }
                    onOpenBootDiagnostics()
                }
            )
        }
    ) {
        val cs = MaterialTheme.colorScheme
        val backgroundModifier = if (settings.backgroundMode == "Degradado Metálico") {
            Modifier.background(
                Brush.verticalGradient(
                    colors = listOf(
                        cs.surface,
                        cs.background,
                        cs.surfaceVariant.copy(alpha = 0.65f),
                        cs.background
                    )
                )
            )
        } else {
            Modifier.background(cs.background)
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(backgroundModifier)
        ) {
            if (settings.wallpaperUri.isNotBlank()) {
                AsyncImage(
                    model = Uri.parse(settings.wallpaperUri),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            cs.background.copy(
                                alpha = settings.wallpaperDimAlpha.coerceIn(0.2f, 0.96f)
                            )
                        )
                )
            }

            NavHost(
                navController = navController,
                startDestination = CoreModuleId.CHATBOT.route
            ) {
                composable(CoreModuleId.CHATBOT.route) {
                    ChatbotScreen(
                        settings = settings,
                        messages = messages,
                        streamState = streamState,
                        composerText = composerText,
                        stagedAttachments = stagedAttachments,
                        uiNotice = uiNotice,
                        memories = memories,
                        rules = rules,
                        skills = skills,
                        onDeviceModels = onDeviceModels,
                        pendingAction = pendingAction,
                        onConfirmPendingAction = viewModel::confirmOrDismissPendingAction,
                        onClearNotice = viewModel::clearNotice,
                        onOpenDrawer = { scope.launch { drawerState.open() } },
                        onSelectMode = viewModel::setMode,
                        onComposerChange = viewModel::updateComposerText,
                        onAppendDictation = viewModel::appendDictatedText,
                        onAttachMedia = viewModel::attachMedia,
                        onAttachTextDocuments = viewModel::attachTextDocuments,
                        onRemoveAttachment = viewModel::removeAttachment,
                        onSendMessage = viewModel::sendMessage,
                        onCancelGeneration = { viewModel.cancelActiveGeneration() },
                        onRegenerate = viewModel::regenerateLastResponse,
                        onBranchFromMessage = viewModel::branchFromMessage,
                        onEditMessageAndRegenerate = viewModel::editPromptAndRegenerate,
                        onExportSession = viewModel::exportActiveSession,
                        onInjectContext = { src -> viewModel.injectContextSnippet(src, activeProject) },
                        onSaveCodeAsRecipe = viewModel::saveCodeAsRecipe,
                        onSendCodeToStudio = { title, code ->
                            studioViewModel.createSnippetInStudio(title, code)
                            navigateSingleTop(CoreModuleId.STUDIO.route)
                        },
                        onOpenModule = { mod -> navigateToModule(mod) },
                        onSendToTerminal = { cmdPayload, needsShizuku ->
                            terminalViewModel.openFromEcosystem(
                                profile = if (needsShizuku) TerminalShellProfile.SHIZUKU_RISH else TerminalShellProfile.BASH,
                                workingSubdir = "home",
                                banner = "Snippet enviado desde Infinity Chat",
                                envVars = mapOf("SOURCE" to "INFINITY_CHAT"),
                                commandToRun = cmdPayload
                            )
                            navigateToModule(CoreModuleId.TERMINAL)
                        },
                        onSelectProfile = { profileId -> viewModel.updateAssistantPrefs(profileId = profileId) },
                        onUpsertRule = viewModel::upsertRule,
                        onDeleteRule = viewModel::deleteRule,
                        onUpsertMemory = viewModel::upsertMemory,
                        onDeleteMemory = viewModel::deleteMemory,
                        ragDocuments = ragDocuments,
                        rmeeRecords = rmeeRecords,
                        ragSearchHits = ragSearchHits,
                        onIngestRagNote = { title, content, isProtected ->
                            viewModel.ingestRagNote(title, content, "workbench", isProtected)
                        },
                        onDeleteRagDocument = viewModel::deleteRagDocument,
                        onSearchRag = viewModel::searchRagLibrary,
                        onRefreshRmee = viewModel::refreshRmeeAndStorage,
                        onUpsertSkill = viewModel::upsertSkill,
                        onDeleteSkill = viewModel::deleteSkill,
                        onExecuteSkill = { skill -> viewModel.executeSkillIntoChat(skill, activeProject) },
                        onImportModel = viewModel::importOnDeviceModel,
                        onSelectModel = viewModel::selectOnDeviceModel,
                        onDeleteModel = viewModel::deleteOnDeviceModel,
                        onUpdateInference = viewModel::updateInferenceConfig,
                        onUpdateAssistantPrefs = viewModel::updateAssistantPrefs,
                        onOpenBootDiagnostics = onOpenBootDiagnostics,
                        onOpenModuleSettings = { activeModuleSettings = CoreModuleId.CHATBOT },
                        orchestratorStatus = orchestratorStatus,
                        connectionAccounts = connectionAccounts,
                        onSelectRoutingMode = viewModel::setAiRoutingMode,
                        onLinkConnection = viewModel::linkConnection,
                        onTestConnection = viewModel::testConnection,
                        onRevokeConnection = viewModel::revokeConnection
                    )
                }
                composable(CoreModuleId.STUDIO.route) {
                    StudioRootScreen(
                        studioViewModel = studioViewModel,
                        onInjectToChat = { injectedText ->
                            val existing = viewModel.composerText.value
                            val combined = if (existing.isBlank()) injectedText else "$existing\n\n$injectedText"
                            viewModel.updateComposerText(combined)
                            navigateSingleTop(CoreModuleId.CHATBOT.route)
                        },
                        onOpenTerminal = {
                            val projName = activeProject?.name ?: "studio"
                            terminalViewModel.openFromEcosystem(
                                profile = TerminalShellProfile.BASH,
                                workingSubdir = "studio_workspace",
                                banner = "Entorno \$PROJECT_DIR cargado ($projName)",
                                envVars = mapOf("PROJECT_DIR" to "studio_workspace", "PROJECT_NAME" to projName)
                            )
                            navigateSingleTop(CoreModuleId.TERMINAL.route)
                        },
                        onOpenModuleSettings = { activeModuleSettings = CoreModuleId.STUDIO },
                        onBack = { navController.popBackStack() }
                    )
                }
                composable(CoreModuleId.TOOLS.route) {
                    ToolsRootScreen(
                        toolsViewModel = toolsViewModel,
                        onOpenTerminal = {
                            val target = toolsViewModel.targetMode.value.label
                            terminalViewModel.openFromEcosystem(
                                profile = TerminalShellProfile.TALLER_OTG,
                                workingSubdir = "tools_vault",
                                banner = "Consola Taller OTG activa ($target)",
                                envVars = mapOf("TARGET_MODE" to target, "VAULT_DIR" to "tools_vault")
                            )
                            navigateSingleTop(CoreModuleId.TERMINAL.route)
                        },
                        onOpenModuleSettings = { activeModuleSettings = CoreModuleId.TOOLS },
                        onBack = { navController.popBackStack() }
                    )
                }
                composable(CoreModuleId.SYSTEM.route) {
                    SystemRootScreen(
                        systemViewModel = systemViewModel,
                        onOpenTerminalForPackage = { pkgName, apkPath, dataDir, uid ->
                            terminalViewModel.openFromEcosystem(
                                profile = TerminalShellProfile.SHIZUKU_RISH,
                                workingSubdir = "system_apks",
                                banner = "Contexto Sistema: \$TARGET_PKG=$pkgName | \$TARGET_UID=$uid",
                                envVars = mapOf(
                                    "TARGET_PKG" to pkgName,
                                    "TARGET_APK" to apkPath,
                                    "TARGET_DATA" to dataDir,
                                    "TARGET_UID" to uid.toString()
                                ),
                                commandToRun = "rish -c \"dumpsys package $pkgName\""
                            )
                            navigateSingleTop(CoreModuleId.TERMINAL.route)
                        },
                        onOpenInFileExplorer = { subDir ->
                            filesViewModel.openWorkspaceSubdir(subDir)
                            navigateSingleTop(CoreModuleId.FILES.route)
                        },
                        onOpenModuleSettings = { activeModuleSettings = CoreModuleId.SYSTEM },
                        onBack = { navController.popBackStack() }
                    )
                }
                composable(CoreModuleId.FILES.route) {
                    FilesRootScreen(
                        filesViewModel = filesViewModel,
                        onOpenTerminal = { currentDir, selectedFile ->
                            terminalViewModel.openFromEcosystem(
                                profile = if (filesViewModel.rootEnabled.value || currentDir.startsWith("/system") || currentDir.startsWith("/data")) {
                                    TerminalShellProfile.SHIZUKU_RISH
                                } else {
                                    TerminalShellProfile.BASH
                                },
                                workingSubdir = "home",
                                banner = "Archivo -> Terminal: \$PWD=$currentDir",
                                envVars = buildMap {
                                    put("PWD", currentDir)
                                    put("SELECTED_DIR", currentDir)
                                    if (!selectedFile.isNullOrBlank()) put("SELECTED_FILE", selectedFile)
                                },
                                commandToRun = "cd \"$currentDir\" && ls -la"
                            )
                            navigateSingleTop(CoreModuleId.TERMINAL.route)
                        },
                        onSendToTools = { filePath ->
                            val file = java.io.File(filePath)
                            val ext = file.extension.lowercase()
                            val folder = when (ext) {
                                "img", "bin", "mbn", "elf", "tar", "md5" -> "firmwares"
                                "apk", "apks", "xapk", "zip" -> "apks"
                                "sh" -> "scripts"
                                else -> "backups"
                            }
                            toolsViewModel.importFileToVault(Uri.fromFile(file), folder, "ARCHIVO")
                            navigateSingleTop(CoreModuleId.TOOLS.route)
                        },
                        onSendToStudio = { filePath ->
                            studioViewModel.openExternalFileInStudio(filePath)
                            navigateSingleTop(CoreModuleId.STUDIO.route)
                        },
                        onSendToChat = { payload ->
                            val existing = viewModel.composerText.value
                            val combined = if (existing.isBlank()) payload else "$existing\n\n$payload"
                            viewModel.updateComposerText(combined)
                            navigateSingleTop(CoreModuleId.CHATBOT.route)
                        },
                        onOpenModuleSettings = { activeModuleSettings = CoreModuleId.FILES },
                        onBack = { navController.popBackStack() }
                    )
                }
                composable(CoreModuleId.TERMINAL.route) {
                    TerminalRootScreen(
                        terminalViewModel = terminalViewModel,
                        onOpenModuleSettings = { activeModuleSettings = CoreModuleId.TERMINAL },
                        onBack = { navController.popBackStack() }
                    )
                }
                composable(CoreModuleId.MCP_SKILLS.route) {
                    McpSkillsRootScreen(
                        skills = skills,
                        connectors = connectors,
                        connectionAccounts = connectionAccounts,
                        orchestratorStatus = orchestratorStatus,
                        auditEvents = auditEvents,
                        taskQueue = taskQueue,
                        capabilities = capabilities,
                        onToggleSkill = { sk ->
                            viewModel.upsertSkill(sk.id, sk.name, sk.category, sk.description, sk.scriptOrJson, !sk.isEnabled, sk.isBuiltIn)
                        },
                        onExecuteSkill = { sk ->
                            viewModel.executeSkillIntoChat(sk, activeProject)
                            navigateToModule(CoreModuleId.CHATBOT)
                        },
                        onCreateSkill = { name, cat, desc, script ->
                            viewModel.upsertSkill(null, name, cat, desc, script, enabled = true, isBuiltIn = false)
                        },
                        onToggleConnector = viewModel::toggleConnector,
                        onUpdateConnector = viewModel::updateConnectorEndpoint,
                        onOpenConnectionsCenter = { showMcpConnectionsSheet = true },
                        onOpenModuleSettings = { activeModuleSettings = CoreModuleId.MCP_SKILLS },
                        onBack = { navController.popBackStack() }
                    )
                }
                composable(CoreModuleId.BROWSER.route) {
                    BrowserRootScreen(
                        browserViewModel = browserViewModel,
                        onAnalyzeWithInfinity = { payload ->
                            val existing = viewModel.composerText.value
                            val combined = if (existing.isBlank()) payload else "$existing\n\n$payload"
                            viewModel.updateComposerText(combined)
                            navigateSingleTop(CoreModuleId.CHATBOT.route)
                        },
                        onOpenInTerminal = { cmd ->
                            terminalViewModel.openFromEcosystem(
                                profile = TerminalShellProfile.BASH,
                                workingSubdir = "downloads",
                                banner = "Consola Navegador: $cmd",
                                envVars = mapOf("SOURCE" to "BROWSER"),
                                commandToRun = cmd
                            )
                            navigateSingleTop(CoreModuleId.TERMINAL.route)
                        },
                        onOpenDownloadsInFiles = {
                            filesViewModel.openWorkspaceSubdir("downloads")
                            navigateSingleTop(CoreModuleId.FILES.route)
                        },
                        onOpenModuleSettings = { activeModuleSettings = CoreModuleId.BROWSER },
                        onBack = { navController.popBackStack() }
                    )
                }
                composable(CoreModuleId.SECURITY.route) {
                    SecurityRootScreen(
                        settings = settings,
                        onUpdateNetworkAndShields = studioViewModel::updateNetworkAndShields,
                        onUpdateSecurityShieldPrefs = viewModel::updateSecurityShieldPreferences,
                        onOpenPermissionsAudit = onOpenPermissionsAudit,
                        onOpenModuleSettings = { activeModuleSettings = CoreModuleId.SECURITY },
                        onBack = { navController.popBackStack() },
                        onOpenTerminal = {
                            terminalViewModel.openFromEcosystem(
                                profile = TerminalShellProfile.SHIZUKU_RISH,
                                workingSubdir = "home",
                                banner = "Consola de Seguridad y Auditoría",
                                envVars = mapOf("SOURCE" to "SECURITY"),
                                commandToRun = "getprop | grep -E \"dns|vpn|secure\""
                            )
                            navigateSingleTop(CoreModuleId.TERMINAL.route)
                        }
                    )
                }
                composable(CoreModuleId.MEDIA.route) {
                    MediaRootScreen(
                        settings = settings,
                        onUpdateMediaPrefs = viewModel::updateMediaPreferences,
                        onOpenModuleSettings = { activeModuleSettings = CoreModuleId.MEDIA },
                        onBack = { navController.popBackStack() },
                        onOpenTerminal = {
                            terminalViewModel.openFromEcosystem(
                                profile = TerminalShellProfile.BASH,
                                workingSubdir = "home",
                                banner = "Consola Media3 / Multimedia",
                                envVars = mapOf("SOURCE" to "MEDIA"),
                                commandToRun = "dumpsys media_session"
                            )
                            navigateSingleTop(CoreModuleId.TERMINAL.route)
                        }
                    )
                }
                composable(CoreModuleId.PORTAL.route) {
                    PortalRootScreen(
                        onBack = { navController.popBackStack() },
                        onOpenTerminal = {
                            terminalViewModel.openFromEcosystem(
                                profile = TerminalShellProfile.BASH,
                                workingSubdir = "portal_web",
                                banner = "Consola Portal & Repositorios",
                                envVars = mapOf("SOURCE" to "PORTAL"),
                                commandToRun = "ls -la"
                            )
                            navigateSingleTop(CoreModuleId.TERMINAL.route)
                        },
                        onOpenModuleSettings = { activeModuleSettings = CoreModuleId.PORTAL }
                    )
                }
                composable(CoreModuleId.AUTOMATION.route) {
                    AutomationRootScreen(
                        rules = automationRules,
                        eventHistory = eventHistory,
                        onSaveRule = { r ->
                            studioViewModel.saveAutomationRule(
                                r.targetPackage,
                                r.targetAppName,
                                r.cpuProfile,
                                r.pauseBackgroundSync,
                                r.blockTrackers
                            )
                        },
                        onToggleRule = studioViewModel::toggleAutomationRule,
                        onRunRuleNow = studioViewModel::runAutomationRuleNow,
                        onDeleteRule = studioViewModel::deleteAutomationRule,
                        onOpenModuleSettings = { activeModuleSettings = CoreModuleId.AUTOMATION },
                        onBack = { navController.popBackStack() },
                        onOpenTerminal = {
                            terminalViewModel.openFromEcosystem(
                                profile = TerminalShellProfile.BASH,
                                workingSubdir = "home",
                                banner = "Consola Automatización WorkManager",
                                envVars = mapOf("SOURCE" to "AUTOMATION"),
                                commandToRun = "dumpsys jobscheduler | grep -i infinity"
                            )
                            navigateSingleTop(CoreModuleId.TERMINAL.route)
                        }
                    )
                }
                composable(CoreModuleId.ALPHA.route) {
                    com.example.ui.screens.alpha.AlphaRootScreen(
                        eventHistory = eventHistory,
                        onOpenModule = { mod -> navigateSingleTop(mod.route) },
                        onOpenTerminal = {
                            terminalViewModel.openFromEcosystem(
                                profile = com.example.domain.model.TerminalShellProfile.BASH,
                                workingSubdir = "home",
                                banner = "Terminal Alpha Ω integrada",
                                envVars = mapOf("SOURCE" to "ALPHA_DASHBOARD"),
                                commandToRun = "echo 'Alpha Ω Security Daemon active'"
                            )
                            navigateSingleTop(CoreModuleId.TERMINAL.route)
                        },
                        onOpenModuleSettings = { activeModuleSettings = CoreModuleId.ALPHA }
                    )
                }
                composable(ROUTE_SETTINGS) {
                    SettingsScreen(
                        settings = settings,
                        onToggleOffline = viewModel::setOfflineMode,
                        onTemperatureChange = viewModel::setTemperature,
                        onMaxTokensChange = viewModel::setMaxTokens,
                        onToggleForegroundNotifications = viewModel::setForegroundNotification,
                        onToggleBackgroundNotifications = viewModel::setBackgroundNotification,
                        onTestBackgroundNotification = viewModel::triggerBackgroundNotification,
                        onClearHistory = viewModel::clearHistoryAndWorkCacheOnly,
                        onApplyThemePreset = studioViewModel::applyThemePreset,
                        onApplyCustomTheme = studioViewModel::applyCustomHexColors,
                        onUpdateAppearance = { glass, scale, corner, border, mode, uri, dim ->
                            studioViewModel.updateAppearance(
                                glassAlpha = glass,
                                fontScale = scale,
                                cornerRadiusDp = corner,
                                borderThickness = border,
                                backgroundMode = mode,
                                wallpaperUri = uri,
                                wallpaperDim = dim
                            )
                        },
                        onOpenPermissionsAudit = onOpenPermissionsAudit,
                        onOpenBootDiagnostics = onOpenBootDiagnostics,
                        onOpenModuleSettings = { target -> activeModuleSettings = target },
                        onBack = { navController.popBackStack() },
                        storageTiersReport = storageTiersReport,
                        updaterReport = updaterReport,
                        onCreateTier4Backup = viewModel::createTier4EncryptedBackup,
                        onVerifyUpdater = viewModel::runUpdaterVerification,
                        onStageUpdate = { viewModel.stageLocalUpdateBundle() },
                        onRollbackUpdate = viewModel::rollbackUpdater
                    )
                }
            }

            if (settings.miniHudEnabled) {
                DraggableMiniHud(
                    cpuProfile = settings.cpuProfile,
                    availRamMb = hardwareTelemetry?.availRamMb ?: 0L,
                    artUsedMb = hardwareTelemetry?.artHeapUsedMb ?: 0L,
                    thermal = hardwareTelemetry?.thermalCelsius ?: "N/D"
                )
            }

            val activeBrowserTab = browserTabs.firstOrNull { it.id == browserActiveTabId } ?: browserTabs.firstOrNull()
            if (browserSessionActive && currentRoute != CoreModuleId.BROWSER.route && activeBrowserTab != null) {
                FloatingBrowserBubbleOverlay(
                    activeTab = activeBrowserTab,
                    tabsCount = browserTabs.size,
                    onRestoreBrowser = {
                        browserViewModel.restoreFromBubble()
                        navigateSingleTop(CoreModuleId.BROWSER.route)
                    },
                    onCloseBrowserCompletely = {
                        browserViewModel.closeBrowserSessionCompletely()
                    }
                )
            }

            if (settings.floatingBubbleEnabled) {
                FloatingInfinityBubble(
                    currentRoute = currentRoute,
                    activeProject = activeProject,
                    activeModel = settings.activeLocalModel,
                    onQuickPrompt = { prompt ->
                        viewModel.updateComposerText(prompt)
                        navigateSingleTop(CoreModuleId.CHATBOT.route)
                    },
                    onCaptureContext = {
                        val projInfo = if (activeProject != null) {
                            "[Contexto Infinity · Ruta: $currentRoute | Proyecto: ${activeProject!!.name} (${activeProject!!.packageId}) | Arquitectura: ${activeProject!!.architecture} | Modelo: ${settings.activeLocalModel}]\nAnaliza el estado actual y sugiere mejoras:"
                        } else {
                            "[Contexto Infinity · Ruta: $currentRoute | Modelo: ${settings.activeLocalModel}]\nRevisa la pantalla actual:"
                        }
                        viewModel.updateComposerText(projInfo)
                        navigateSingleTop(CoreModuleId.CHATBOT.route)
                    },
                    onCompileBuild = {
                        studioViewModel.run7StageBuildPipeline()
                    },
                    onPurgeRam = {
                        studioViewModel.stabilizeRamAndRebuildCache()
                    },
                    onOpenStudio = {
                        navigateSingleTop(CoreModuleId.STUDIO.route)
                    }
                )
            }

            activeModuleSettings?.let { targetModule ->
                ModuleSettingsSheet(
                    module = targetModule,
                    settings = settings,
                    onUpdateModuleOnline = { online ->
                        if (targetModule == CoreModuleId.CHATBOT) {
                            viewModel.setOfflineMode(!online)
                        } else {
                            viewModel.toggleModule(targetModule.route, online)
                        }
                    },
                    onUpdateCustomSetting = { key, value ->
                        viewModel.setModuleCustomSetting(targetModule.name, key, value)
                    },
                    onResetModule = {
                        viewModel.resetModuleCustomSettings(targetModule.name)
                    },
                    onDismiss = { activeModuleSettings = null }
                )
            }

            if (showMcpConnectionsSheet) {
                ConnectionCenterSheet(
                    accounts = connectionAccounts,
                    settings = settings,
                    onLinkConnection = viewModel::linkConnection,
                    onTestConnection = viewModel::testConnection,
                    onRevokeConnection = viewModel::revokeConnection,
                    onDismiss = { showMcpConnectionsSheet = false }
                )
            }

            pendingModuleLimitPrompt?.let { prompt ->
                AlertDialog(
                    onDismissRequest = viewModel::dismissModuleLimitPrompt,
                    containerColor = cs.surface,
                    title = { Text("Límite de 4 Módulos Activos", color = cs.primary) },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Para proteger la RAM al intentar abrir ${prompt.requestedModule.title}, elige qué módulo activo cerrar:",
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurface
                            )
                            prompt.activeModules.forEach { activeMod ->
                                OutlinedButton(
                                    onClick = {
                                        viewModel.replaceActiveModuleAndOpen(activeMod, prompt.requestedModule)
                                        navigateSingleTop(prompt.requestedModule.route)
                                    },
                                    modifier = Modifier.fillMaxWidth().testTag("replace_module_${activeMod.route}")
                                ) {
                                    Text("Cerrar ${activeMod.title} y abrir ${prompt.requestedModule.title}", color = cs.primary)
                                }
                            }
                        }
                    },
                    confirmButton = {},
                    dismissButton = {
                        TextButton(onClick = viewModel::dismissModuleLimitPrompt) {
                            Text("Cancelar")
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun DraggableMiniHud(
    cpuProfile: String,
    availRamMb: Long,
    artUsedMb: Long,
    thermal: String
) {
    val cs = MaterialTheme.colorScheme
    var offsetX by remember { mutableFloatStateOf(24f) }
    var offsetY by remember { mutableFloatStateOf(160f) }

    Surface(
        color = cs.surface.copy(alpha = 0.92f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, cs.primary),
        shadowElevation = 6.dp,
        modifier = Modifier
            .statusBarsPadding()
            .offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
            .pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    offsetX += dragAmount.x
                    offsetY += dragAmount.y
                }
            }
            .testTag("studio_mini_hud_overlay")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Memory,
                contentDescription = "Mini-HUD de telemetría",
                tint = cs.primary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Column {
                Text(
                    text = "HUD · $cpuProfile · $thermal",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                    color = cs.primary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "RAM libre ${availRamMb}MB · ART ${artUsedMb}MB",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                    color = cs.onSurface
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FloatingInfinityBubble(
    currentRoute: String,
    activeProject: StudioProjectEntity?,
    activeModel: String,
    onQuickPrompt: (String) -> Unit,
    onCaptureContext: () -> Unit,
    onCompileBuild: () -> Unit,
    onPurgeRam: () -> Unit,
    onOpenStudio: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current
    var expanded by remember { mutableStateOf(false) }
    var isDocked by remember { mutableStateOf(true) }
    var dockedSide by remember { mutableStateOf("right") }
    var showComposePreview by remember { mutableStateOf(false) }
    var quickQuery by remember { mutableStateOf("") }
    var offsetX by remember { mutableFloatStateOf(880f) }
    var offsetY by remember { mutableFloatStateOf(440f) }

    LaunchedEffect(expanded, isDocked) {
        if (!expanded && !isDocked) {
            delay(5000L) // auto-dock back to lateral edge after 5s of inactivity
            isDocked = true
        }
    }

    Box(
        modifier = Modifier
            .statusBarsPadding()
            .offset {
                if (isDocked) {
                    IntOffset(if (dockedSide == "left") 0 else 980, offsetY.roundToInt().coerceIn(120, 1600))
                } else {
                    IntOffset(offsetX.roundToInt(), offsetY.roundToInt())
                }
            }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragEnd = {
                        if (offsetX < 120f) {
                            isDocked = true
                            dockedSide = "left"
                        } else if (offsetX > 700f) {
                            isDocked = true
                            dockedSide = "right"
                        }
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        offsetX += dragAmount.x
                        offsetY += dragAmount.y
                    }
                )
            }
            .testTag("floating_infinity_bubble")
    ) {
        if (isDocked && !expanded) {
            // Sleek luminous vertical golden lateral line
            Surface(
                color = cs.primary.copy(alpha = 0.92f),
                shape = RoundedCornerShape(
                    topStart = if (dockedSide == "left") 0.dp else 6.dp,
                    bottomStart = if (dockedSide == "left") 0.dp else 6.dp,
                    topEnd = if (dockedSide == "left") 6.dp else 0.dp,
                    bottomEnd = if (dockedSide == "left") 6.dp else 0.dp
                ),
                border = BorderStroke(1.2.dp, cs.primary),
                shadowElevation = 8.dp,
                modifier = Modifier
                    .width(7.dp)
                    .height(76.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .clickable {
                        isDocked = false
                        expanded = true
                    }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Box(modifier = Modifier.size(3.dp, 32.dp).clip(CircleShape).background(cs.onPrimary.copy(alpha = 0.85f)))
                }
            }
        } else if (!expanded) {
            Surface(
                color = cs.surface.copy(alpha = tokens.glassAlpha),
                shape = CircleShape,
                border = BorderStroke(1.5.dp, cs.primary),
                shadowElevation = 8.dp,
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .clickable { expanded = true }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Image(
                        painter = painterResource(id = R.drawable.infinity_logo),
                        contentDescription = "Burbuja flotante Infinity",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                    )
                }
            }
        } else {
            Surface(
                color = cs.surface.copy(alpha = 0.96f),
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.2.dp, cs.primary),
                shadowElevation = 12.dp,
                modifier = Modifier.widthIn(min = 270.dp, max = 320.dp)
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = cs.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Column {
                                Text(
                                    text = "Burbuja Infinity",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = cs.primary
                                )
                                Text(
                                    text = "${activeProject?.name ?: "Sin proyecto"} · $currentRoute",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = cs.onSurfaceVariant
                                )
                            }
                        }
                        IconButton(
                            onClick = { expanded = false },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Minimizar burbuja",
                                tint = cs.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    HorizontalDivider(color = tokens.borderColor)

                    OutlinedTextField(
                        value = quickQuery,
                        onValueChange = { quickQuery = it },
                        label = { Text("Consulta rápida ($activeModel)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Button(
                            onClick = {
                                val textToSend = quickQuery.ifBlank { "Asiste con $currentRoute" }
                                quickQuery = ""
                                expanded = false
                                onQuickPrompt(textToSend)
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = cs.primary,
                                contentColor = cs.onPrimary
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Rounded.QuestionAnswer, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Consultar", style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = {
                                expanded = false
                                onCaptureContext()
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Rounded.Code, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Capturar", style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = { showComposePreview = !showComposePreview },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Rounded.Preview, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Compose", style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = onCompileBuild,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Compilar", style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = onPurgeRam,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Rounded.CleaningServices, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Purgar RAM", style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = {
                                expanded = false
                                onOpenStudio()
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Rounded.Build, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Studio", style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    if (showComposePreview) {
                        val previewSummary = remember(activeProject?.schematicJson) {
                            runCatching {
                                val root = JSONObject(activeProject?.schematicJson ?: "{}")
                                val screens = root.optJSONArray("screens")
                                val count = screens?.length() ?: 0
                                "Esquemático Compose: $count pantallas · ${activeProject?.name ?: "N/D"}"
                            }.getOrDefault("Vista previa Compose en proceso lista")
                        }
                        Surface(
                            color = tokens.cardColor,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, tokens.borderColor),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = previewSummary,
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                color = cs.onSurface,
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
