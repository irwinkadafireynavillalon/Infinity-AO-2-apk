package com.example.ui.screens.tools

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.model.ToolsSection
import com.example.ui.ToolsViewModel
import com.example.ui.theme.LocalInfinityTokens

@Composable
fun ToolsRootScreen(
    toolsViewModel: ToolsViewModel,
    onOpenTerminal: () -> Unit = {},
    onOpenModuleSettings: () -> Unit = {},
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val currentSection by toolsViewModel.currentSection.collectAsStateWithLifecycle()
    val selectedCategory by toolsViewModel.selectedCategory.collectAsStateWithLifecycle()
    val targetMode by toolsViewModel.targetMode.collectAsStateWithLifecycle()
    val deviceProfile by toolsViewModel.deviceProfile.collectAsStateWithLifecycle()
    val electricalTelemetry by toolsViewModel.electricalTelemetry.collectAsStateWithLifecycle()
    val usbDevices by toolsViewModel.usbDevices.collectAsStateWithLifecycle()
    val usbTtechSession by toolsViewModel.usbTtechSession.collectAsStateWithLifecycle()
    val tools by toolsViewModel.tools.collectAsStateWithLifecycle()
    val vaultItems by toolsViewModel.vaultItems.collectAsStateWithLifecycle()
    val serviceLogs by toolsViewModel.serviceLogs.collectAsStateWithLifecycle()
    val hasVerifiedBackup by toolsViewModel.hasVerifiedCriticalBackup.collectAsStateWithLifecycle()
    val executionProgress by toolsViewModel.executionProgress.collectAsStateWithLifecycle()
    val heuristicDiagnosis by toolsViewModel.heuristicDiagnosis.collectAsStateWithLifecycle()
    val nandHealth by toolsViewModel.nandHealth.collectAsStateWithLifecycle()
    val rfReport by toolsViewModel.rfReport.collectAsStateWithLifecycle()
    val panicOutput by toolsViewModel.panicAnalysisOutput.collectAsStateWithLifecycle()
    val scriptOutput by toolsViewModel.scriptOutput.collectAsStateWithLifecycle()
    val installedApps by toolsViewModel.installedApps.collectAsStateWithLifecycle()
    val revokedAppOps by toolsViewModel.revokedAppOps.collectAsStateWithLifecycle()
    val automationRules by toolsViewModel.automationRules.collectAsStateWithLifecycle()
    val activeFolio by toolsViewModel.activeFolio.collectAsStateWithLifecycle()
    val notice by toolsViewModel.notice.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current

    LaunchedEffect(notice) {
        if (!notice.isNullOrBlank()) {
            snackbarHostState.showSnackbar(notice!!)
            toolsViewModel.clearNotice()
        }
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
                        modifier = Modifier.testTag("tools_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                            tint = cs.primary
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Tools · Taller Universal",
                            style = MaterialTheme.typography.titleMedium,
                            color = cs.primary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${targetMode.label} · ${selectedCategory.title} · $activeFolio",
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = onOpenTerminal,
                        modifier = Modifier.testTag("tools_open_terminal_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Terminal,
                            contentDescription = "Consola Taller",
                            tint = cs.primary
                        )
                    }
                    IconButton(
                        onClick = toolsViewModel::refreshWorkshopAll,
                        modifier = Modifier.testTag("tools_top_refresh_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Recarga limpia del taller",
                            tint = cs.primary
                        )
                    }
                    IconButton(
                        onClick = onOpenModuleSettings,
                        modifier = Modifier.testTag("module_settings_btn_tools")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Ajustes de Tools",
                            tint = cs.primary
                        )
                    }
                }
                HorizontalDivider(color = tokens.borderColor)

                LazyRow(
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(ToolsSection.entries, key = { it.name }) { section ->
                        val active = currentSection == section
                        Surface(
                            color = if (active) cs.primary else tokens.cardColor,
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, if (active) cs.primary else tokens.borderColor),
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable { toolsViewModel.selectSection(section) }
                                .testTag("tools_tab_${section.name}")
                        ) {
                            Text(
                                text = section.title,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                color = if (active) cs.onPrimary else cs.onSurface,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
                HorizontalDivider(color = tokens.borderColor)
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
        ) {
            executionProgress?.let { progress ->
                ToolsPipelineRunnerBanner(progress = progress)
            }

            when (currentSection) {
                ToolsSection.PERFIL_USB -> ToolsProfileAndUsbTab(
                    selectedCategory = selectedCategory,
                    targetMode = targetMode,
                    profile = deviceProfile,
                    usbDevices = usbDevices,
                    usbTtechSession = usbTtechSession,
                    onSelectCategory = toolsViewModel::selectCategory,
                    onSelectTargetMode = toolsViewModel::setTargetMode,
                    onScanUsb = toolsViewModel::refreshTelemetryAndUsb,
                    onRequestUsbPermission = toolsViewModel::requestUsbHostPermission,
                    onToggleUsbTtechMonitoring = toolsViewModel::toggleUsbTtechMonitoring,
                    onRefreshAdbStatus = toolsViewModel::refreshAdbAndShizukuStatus,
                    onForgetUsbSession = toolsViewModel::forgetUsbTtechSession,
                    onApplyManualOverride = toolsViewModel::applyManualProfileOverride,
                    onResetAutoProfile = toolsViewModel::resetToAutoDetectedProfile
                )
                ToolsSection.TELEMETRIA_USBC -> ToolsTelemetryAndUsbCTab(
                    telemetry = electricalTelemetry,
                    onRefreshAll = toolsViewModel::refreshWorkshopAll,
                    onRunShortDetector = {
                        toolsViewModel.runToolPipeline(
                            toolName = "usb_short_detector.sh",
                            protocol = "USB-C Electrical Multimeter",
                            steps = listOf(
                                "Medir VBUS y caída bajo carga",
                                "Medir corriente instantánea mA y potencia W",
                                "Inspeccionar D+/D- y pines CC1/CC2 pull-down Rd",
                                "Verificar umbral térmico SoC/Batería"
                            ),
                            isDestructive = false
                        )
                    }
                )
                ToolsSection.MOTOR_CREADOR -> ToolsEngineAndBuilderTab(
                    tools = tools,
                    hasVerifiedCriticalBackup = hasVerifiedBackup,
                    onRunToolEntity = toolsViewModel::runWorkshopToolEntity,
                    onCreateCustomTool = toolsViewModel::createNewInfinityTool,
                    onConvertPackageUri = toolsViewModel::convertTechnicalPackageToTool,
                    onToggleFavorite = toolsViewModel::toggleFavoriteTool,
                    onDeleteTool = toolsViewModel::deleteTool,
                    onCreateCriticalBackupNow = toolsViewModel::createCriticalBackupNow
                )
                ToolsSection.PROTOCOLOS_FLASH -> ToolsProtocolsAndFlashingTab(
                    vaultItems = vaultItems,
                    hasVerifiedCriticalBackup = hasVerifiedBackup,
                    onRunPipeline = toolsViewModel::runToolPipeline,
                    onImportLoaderToVault = toolsViewModel::importFileToVault
                )
                ToolsSection.DESBRICK_BOOTLOOP -> ToolsDesbrickAndBootloopTab(
                    usbDevices = usbDevices,
                    onRunPipeline = toolsViewModel::runToolPipeline
                )
                ToolsSection.PARTICIONES_RF -> ToolsPartitionsAndRfTab(
                    profile = deviceProfile,
                    nandHealth = nandHealth,
                    rfReport = rfReport,
                    onRefreshNandAndRf = toolsViewModel::refreshNandAndRf,
                    onCreateCriticalBackupNow = toolsViewModel::createCriticalBackupNow,
                    onRunPipeline = toolsViewModel::runToolPipeline
                )
                ToolsSection.PANTALLAS_MULTI -> ToolsDisplaysAndMultiPlatformTab(
                    panicOutput = panicOutput,
                    onAnalyzePanic = toolsViewModel::analyzeIphonePanic,
                    onRunPipeline = toolsViewModel::runToolPipeline
                )
                ToolsSection.MANTENIMIENTO_SCRIPTS -> ToolsMaintenanceAndScriptsTab(
                    heuristicDiagnosis = heuristicDiagnosis,
                    scriptOutput = scriptOutput,
                    onEvaluateSymptom = toolsViewModel::evaluateSymptom,
                    onPurgeMemory = toolsViewModel::purgeLocalMemoryWithWhitelist,
                    onRunScript = toolsViewModel::runScriptInConsole,
                    onRunPipeline = toolsViewModel::runToolPipeline
                )
                ToolsSection.APPS_CODIGOS -> ToolsAppsAppOpsAndCodesTab(
                    apps = installedApps,
                    revokedAppOps = revokedAppOps,
                    automationRules = automationRules,
                    onToggleAppOp = toolsViewModel::toggleAppOp,
                    onAddAutomationRule = toolsViewModel::addAutomationRule,
                    onDeleteAutomationRule = toolsViewModel::deleteAutomationRule,
                    onExtractAndShareApk = toolsViewModel::extractApkToVault
                )
                ToolsSection.BOVEDA_BITACORA -> ToolsVaultAndBitacoraTab(
                    activeFolio = activeFolio,
                    vaultItems = vaultItems,
                    serviceLogs = serviceLogs,
                    onChangeFolio = toolsViewModel::setActiveFolio,
                    onNewFolio = toolsViewModel::generateNewFolio,
                    onImportVaultFile = toolsViewModel::importFileToVault,
                    onDeleteVaultItem = toolsViewModel::deleteVaultItem,
                    onExportReportUri = toolsViewModel::exportBitacoraReport,
                    onClearBitacora = toolsViewModel::clearBitacoraLogs
                )
            }
        }
    }
}
