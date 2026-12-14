package com.example.ui.screens.studio

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.model.StudioSection
import com.example.ui.StudioBootState
import com.example.ui.StudioViewModel
import com.example.ui.theme.InfinityErrorRed
import com.example.ui.theme.InfinityOnGold
import com.example.ui.theme.InfinityOnlineGreen
import com.example.ui.theme.InfinityWarningAmber
import com.example.ui.theme.LocalInfinityTokens
import com.example.ui.theme.MonoFontFamily

@Composable
fun StudioRootScreen(
    studioViewModel: StudioViewModel,
    onInjectToChat: (String) -> Unit,
    onOpenTerminal: () -> Unit = {},
    onOpenModuleSettings: () -> Unit = {},
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val settings by studioViewModel.settings.collectAsStateWithLifecycle()
    val bootState by studioViewModel.bootState.collectAsStateWithLifecycle()
    val currentSection by studioViewModel.currentSection.collectAsStateWithLifecycle()
    val projects by studioViewModel.projects.collectAsStateWithLifecycle()
    val activeProject by studioViewModel.activeProject.collectAsStateWithLifecycle()
    val projectFiles by studioViewModel.projectFiles.collectAsStateWithLifecycle()
    val selectedFileId by studioViewModel.selectedFileId.collectAsStateWithLifecycle()
    val snapshots by studioViewModel.fileSnapshots.collectAsStateWithLifecycle()
    val savedTemplates by studioViewModel.savedTemplates.collectAsStateWithLifecycle()
    val eventHistory by studioViewModel.eventHistory.collectAsStateWithLifecycle()
    val studioLogs by studioViewModel.studioLogs.collectAsStateWithLifecycle()
    val auditIssues by studioViewModel.auditIssues.collectAsStateWithLifecycle()
    val capturedStackTrace by studioViewModel.capturedStackTrace.collectAsStateWithLifecycle()
    val buildStages by studioViewModel.buildStages.collectAsStateWithLifecycle()
    val lastArtifact by studioViewModel.lastArtifact.collectAsStateWithLifecycle()
    val generatedIcon by studioViewModel.generatedIcon.collectAsStateWithLifecycle()
    val telemetry by studioViewModel.hardwareTelemetry.collectAsStateWithLifecycle()
    val workspacePath by studioViewModel.workspacePath.collectAsStateWithLifecycle()
    val workspaceEntries by studioViewModel.workspaceEntries.collectAsStateWithLifecycle()
    val clipboardFilePath by studioViewModel.clipboardFilePath.collectAsStateWithLifecycle()
    val installedApps by studioViewModel.installedApps.collectAsStateWithLifecycle()
    val revokedAppOps by studioViewModel.revokedAppOps.collectAsStateWithLifecycle()
    val automationRules by studioViewModel.automationRules.collectAsStateWithLifecycle()
    val autonomousLogs by studioViewModel.autonomousCycleLogs.collectAsStateWithLifecycle()
    val mcpOutput by studioViewModel.mcpOutput.collectAsStateWithLifecycle()
    val designerSpec by studioViewModel.designerSpec.collectAsStateWithLifecycle()
    val notice by studioViewModel.notice.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val tokens = LocalInfinityTokens.current
    val cs = MaterialTheme.colorScheme

    LaunchedEffect(notice) {
        if (!notice.isNullOrBlank()) {
            snackbarHostState.showSnackbar(notice!!)
            studioViewModel.clearNotice()
        }
    }

    if (!bootState.isReady) {
        StudioBootSplash(bootState = bootState)
        return
    }

    if (!settings.studioPrivacyAccepted) {
        StudioPrivacyManifestScreen(
            onAccept = studioViewModel::acceptPrivacyManifest,
            onBack = onBack
        )
        return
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
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(62.dp)
                        .padding(horizontal = 8.dp)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("studio_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                            tint = cs.primary
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "KDF Studio · ${tokens.appEmblemStyle}",
                            style = MaterialTheme.typography.titleMedium,
                            color = cs.primary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = activeProject?.let { "${it.name} (${it.packageId})" } ?: "Sin proyecto activo",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(if (settings.isOfflineMode) InfinityWarningAmber else InfinityOnlineGreen)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    IconButton(
                        onClick = onOpenTerminal,
                        modifier = Modifier.testTag("studio_open_terminal_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Terminal,
                            contentDescription = "Abrir Terminal en PROJECT_DIR",
                            tint = cs.primary
                        )
                    }
                    IconButton(
                        onClick = onOpenModuleSettings,
                        modifier = Modifier.testTag("module_settings_btn_studio")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Ajustes de Studio",
                            tint = cs.primary
                        )
                    }
                    IconButton(
                        onClick = { studioViewModel.executeKillSwitch(onBack) },
                        modifier = Modifier.testTag("studio_kill_switch_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PowerSettingsNew,
                            contentDescription = "Kill Switch y salida segura",
                            tint = InfinityErrorRed
                        )
                    }
                }

                LazyRow(
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(StudioSection.entries, key = { it.name }) { section ->
                        val active = section == currentSection
                        Surface(
                            color = if (active) cs.primary else cs.surfaceVariant,
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(tokens.borderWidth, if (active) cs.primary else tokens.borderColor),
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable { studioViewModel.selectSection(section) }
                                .testTag("studio_tab_${section.name.lowercase()}")
                        ) {
                            Text(
                                text = section.title,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (active) InfinityOnGold else cs.onSurface,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
                HorizontalDivider(color = tokens.borderColor)
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
        ) {
            when (currentSection) {
                StudioSection.KERNEL -> StudioKernelTab(
                    settings = settings,
                    autonomousLogs = autonomousLogs,
                    onToggleOffline = studioViewModel::toggleOfflineMode,
                    onToggleBootAutoStart = studioViewModel::toggleBootAutoStart,
                    onToggleFloatingBubble = studioViewModel::toggleFloatingBubble,
                    onToggleFlag = studioViewModel::toggleAutonomousFlag,
                    onRunAutonomousCycle = studioViewModel::runAutonomousCycleNow,
                    onKillSwitch = { studioViewModel.executeKillSwitch(onBack) }
                )

                StudioSection.DESIGNER -> StudioAppDesignerTab(
                    spec = designerSpec,
                    onUpdateMeta = studioViewModel::updateDesignerMeta,
                    onToggleTech = studioViewModel::toggleDesignerTech,
                    onAddModule = studioViewModel::addDesignerModule,
                    onUpdateModule = studioViewModel::updateDesignerModule,
                    onRemoveModule = studioViewModel::removeDesignerModule,
                    onAddPage = studioViewModel::addDesignerPage,
                    onUpdatePage = studioViewModel::updateDesignerPage,
                    onRemovePage = studioViewModel::removeDesignerPage,
                    onGenerateApp = studioViewModel::generateAppFromDesigner,
                    onSendSpecToAiChat = { onInjectToChat(studioViewModel.buildDesignerAiBrief()) }
                )

                StudioSection.PROJECTS -> StudioProjectsTab(
                    projects = projects,
                    activeProject = activeProject,
                    savedTemplates = savedTemplates,
                    onCreateProject = studioViewModel::createProject,
                    onDuplicateProject = studioViewModel::duplicateActiveProject,
                    onSaveAsTemplate = studioViewModel::saveActiveProjectAsTemplate,
                    onDeleteTemplate = studioViewModel::deleteSavedTemplate,
                    onUpdateProjectConfig = studioViewModel::updateActiveProjectConfig,
                    onSelectProject = studioViewModel::selectProject,
                    onDeleteProject = studioViewModel::deleteProject,
                    onValidateIntegrity = studioViewModel::validateActiveProjectIntegrity,
                    onExportZip = studioViewModel::exportActiveProjectZip,
                    onImportProject = studioViewModel::importProjectFromUri
                )

                StudioSection.IDE -> StudioIdeTab(
                    settings = settings,
                    activeProject = activeProject,
                    files = projectFiles,
                    selectedFileId = selectedFileId,
                    snapshots = snapshots,
                    savedTemplates = savedTemplates,
                    generatedIcon = generatedIcon,
                    onSelectFile = studioViewModel::selectFile,
                    onSaveFile = studioViewModel::saveFile,
                    onCreateFile = studioViewModel::createFile,
                    onGlobalSearchReplace = studioViewModel::globalSearchReplace,
                    onRevertSnapshot = studioViewModel::revertSnapshot,
                    onSynthesizeSchematic = studioViewModel::synthesizeSchematic,
                    onGenerateIcon = studioViewModel::generate3dIcon,
                    onInjectToChat = onInjectToChat
                )

                StudioSection.QA_SANDBOX -> StudioQaSandboxTab(
                    activeProject = activeProject,
                    auditIssues = auditIssues,
                    capturedStackTrace = capturedStackTrace,
                    logs = studioLogs,
                    onRunAudit = studioViewModel::runAudit,
                    onApplyHotPatch = studioViewModel::applyHotPatch,
                    onCaptureStackTrace = studioViewModel::captureDiagnosticStackTrace,
                    onClearStackTrace = studioViewModel::clearCapturedStackTrace,
                    onClearLogs = studioViewModel::clearLogs,
                    onInjectLogsToChat = onInjectToChat
                )

                StudioSection.BUILD -> StudioBuildTab(
                    activeProject = activeProject,
                    stages = buildStages,
                    lastArtifact = lastArtifact,
                    getShareableUri = studioViewModel::getShareableUriForFile,
                    onRunPipeline = studioViewModel::run7StageBuildPipeline
                )

                StudioSection.MODELS_MCP -> StudioModelsMcpTab(
                    settings = settings,
                    activeProject = activeProject,
                    mcpOutput = mcpOutput,
                    onSelectModel = studioViewModel::selectLocalModel,
                    onSaveAiConfig = studioViewModel::updateLocalAiConfig,
                    onToggleSkill = studioViewModel::toggleSkill,
                    onRunMcpTool = studioViewModel::runMcpTool,
                    onGenerateUtility = studioViewModel::generateUtilityFromInstruction
                )

                StudioSection.HARDWARE -> StudioHardwareTab(
                    settings = settings,
                    telemetry = telemetry,
                    onRefresh = studioViewModel::refreshHardwareTelemetry,
                    onStabilize = studioViewModel::stabilizeRamAndRebuildCache,
                    onUpdatePrefs = studioViewModel::updateHardwarePrefs,
                    onExportTxt = studioViewModel::exportTelemetryTxt
                )

                StudioSection.WORKSPACE_APPS -> StudioWorkspaceAppsTab(
                    workspacePath = workspacePath,
                    workspaceEntries = workspaceEntries,
                    clipboardPath = clipboardFilePath,
                    installedApps = installedApps,
                    revokedAppOps = revokedAppOps,
                    automationRules = automationRules,
                    onNavigatePath = studioViewModel::refreshWorkspace,
                    onCreateFolder = studioViewModel::createWorkspaceFolder,
                    onCopyFile = studioViewModel::copyWorkspaceFile,
                    onPasteFile = studioViewModel::pasteWorkspaceFile,
                    onRefreshApps = studioViewModel::loadInstalledApps,
                    onToggleAppOp = studioViewModel::toggleAppOpRevocation,
                    onSaveRule = studioViewModel::saveAutomationRule,
                    onDeleteRule = studioViewModel::deleteAutomationRule
                )

                StudioSection.THEMES_ACCOUNT -> StudioThemesAccountTab(
                    settings = settings,
                    eventHistory = eventHistory,
                    onApplyPreset = studioViewModel::applyThemePreset,
                    onApplyCustomHex = studioViewModel::applyCustomHexColors,
                    onUpdateAppearance = studioViewModel::updateAppearance,
                    onUpdateAccount = studioViewModel::updateAccount,
                    onExportBackup = studioViewModel::exportSettingsBackup,
                    onImportBackup = studioViewModel::importSettingsBackup,
                    onClearEventHistory = studioViewModel::clearEventHistory
                )

                StudioSection.NETWORK -> StudioNetworkShieldsTab(
                    settings = settings,
                    onToggleOffline = studioViewModel::toggleOfflineMode,
                    onUpdateNetworkAndShield = studioViewModel::updateNetworkAndShields
                )
            }
        }
    }
}

@Composable
private fun StudioBootSplash(bootState: StudioBootState) {
    val cs = MaterialTheme.colorScheme
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(cs.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp)
    ) {
        Image(
            painter = painterResource(id = R.drawable.infinity_logo),
            contentDescription = stringResource(R.string.cd_logo),
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(104.dp)
                .clip(RoundedCornerShape(24.dp))
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "INFINITY STUDIO KERNEL",
            style = MaterialTheme.typography.titleLarge,
            color = cs.primary,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Inicialización autónoma en proceso · Cero puertos HTTP",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(18.dp))
        LinearProgressIndicator(
            progress = { bootState.progress },
            color = cs.primary,
            trackColor = cs.surfaceVariant,
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(50))
        )
        Spacer(modifier = Modifier.height(16.dp))
        Surface(
            color = cs.surface,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, LocalInfinityTokens.current.borderColor),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(14.dp)
            ) {
                bootState.logs.forEach { log ->
                    Text(
                        text = log,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                        color = cs.onSurface
                    )
                }
            }
        }
    }
}

@Composable
private fun StudioPrivacyManifestScreen(
    onAccept: () -> Unit,
    onBack: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current
    Column(
        verticalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxSize()
            .background(cs.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(20.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Shield, contentDescription = null, tint = cs.primary, modifier = Modifier.size(30.dp))
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Manifiesto de Privacidad Cero-Telemetría",
                    style = MaterialTheme.typography.titleLarge,
                    color = cs.primary,
                    fontWeight = FontWeight.Bold
                )
            }
            Surface(
                color = cs.surface,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, tokens.borderColor),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(16.dp)
                ) {
                    Text(
                        text = "1. Garantía de Cero-Telemetría: Infinity Studio opera 100% en proceso dentro de Android (filesDir y Room SQLite). Nunca transmite código fuente, prompts, esquemáticos ni métricas de dispositivo sin tu autorización expresa.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = cs.onSurface
                    )
                    Text(
                        text = "2. Cero Puertos / Servidores HTTP: Toda inferencia local, análisis AST, herramientas MCP, empaquetado APK/AAB y terminal corren sin abrir sockets ni direcciones localhost.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = cs.onSurface
                    )
                    Text(
                        text = "3. Permisos Transparentes: Solo se solicitan permisos mínimos (Internet opcional, Micrófono por demanda, Notificaciones y BootReceiver opcional).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 16.dp)) {
            Button(
                onClick = onAccept,
                colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = InfinityOnGold),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("studio_accept_privacy_button")
            ) {
                Text("Aceptar Manifiesto y Habilitar Studio", fontWeight = FontWeight.Bold)
            }
            Button(
                onClick = onBack,
                colors = ButtonDefaults.buttonColors(containerColor = cs.surfaceVariant, contentColor = cs.onSurface),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text("Volver al Orquestador")
            }
        }
    }
}
