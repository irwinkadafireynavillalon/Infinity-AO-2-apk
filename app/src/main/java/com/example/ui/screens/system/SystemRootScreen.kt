package com.example.ui.screens.system

import android.content.Intent
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.example.domain.model.SystemAppSafetyLevel
import com.example.domain.model.SystemInspectTab
import com.example.domain.model.SystemPackageRecord
import com.example.domain.model.SystemShizukuState
import com.example.domain.model.SystemTab
import com.example.ui.SystemViewModel
import com.example.ui.theme.InfinityOnlineGreen
import com.example.ui.theme.InfinityWarningAmber
import com.example.ui.theme.LocalInfinityTokens
import com.example.ui.theme.MonoFontFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SystemRootScreen(
    systemViewModel: SystemViewModel,
    onOpenTerminalForPackage: (pkgName: String, apkPath: String, dataDir: String, uid: Int) -> Unit,
    onOpenInFileExplorer: (subDir: String) -> Unit = {},
    onOpenModuleSettings: () -> Unit = {},
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val shizukuInfo by systemViewModel.shizukuInfo.collectAsStateWithLifecycle()
    val rootEnabled by systemViewModel.rootEscalationEnabled.collectAsStateWithLifecycle()
    val selectedTab by systemViewModel.selectedTab.collectAsStateWithLifecycle()
    val filteredPackages by systemViewModel.filteredPackages.collectAsStateWithLifecycle()
    val allPackages by systemViewModel.allPackagesSnapshot.collectAsStateWithLifecycle()
    val inspectedPackage by systemViewModel.inspectedPackage.collectAsStateWithLifecycle()
    val targetPermsPkg by systemViewModel.targetPermissionsPackage.collectAsStateWithLifecycle()
    val batchMode by systemViewModel.batchMode.collectAsStateWithLifecycle()
    val batchSelected by systemViewModel.selectedBatchPackages.collectAsStateWithLifecycle()
    val isLoading by systemViewModel.isLoading.collectAsStateWithLifecycle()
    val notice by systemViewModel.notice.collectAsStateWithLifecycle()
    val sharePayload by systemViewModel.sharePayload.collectAsStateWithLifecycle()
    val auditLogs by systemViewModel.auditLogs.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current

    var criticalWarningAction by remember { mutableStateOf<Pair<SystemPackageRecord, String>?>(null) }

    LaunchedEffect(notice) {
        if (!notice.isNullOrBlank()) {
            snackbarHostState.showSnackbar(notice!!)
            systemViewModel.clearNotice()
        }
    }

    LaunchedEffect(sharePayload) {
        val payload = sharePayload ?: return@LaunchedEffect
        val shareIntent = if (payload.uris.size <= 1) {
            Intent(Intent.ACTION_SEND).apply {
                type = payload.mimeType
                putExtra(Intent.EXTRA_STREAM, payload.uris.first())
                putExtra(Intent.EXTRA_SUBJECT, payload.title)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = payload.mimeType
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(payload.uris))
                putExtra(Intent.EXTRA_SUBJECT, payload.title)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
        runCatching { context.startActivity(Intent.createChooser(shareIntent, payload.title)) }
        systemViewModel.clearSharePayload()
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
                        .height(60.dp)
                        .padding(horizontal = 8.dp)
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("system_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.cd_back), tint = cs.primary)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Sistema · Control & Shizuku", style = MaterialTheme.typography.titleMedium, color = cs.primary, fontWeight = FontWeight.Bold)
                        Text("${allPackages.size} paquetes (${filteredPackages.size} visibles)", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                    }
                    FilterChip(
                        selected = rootEnabled,
                        onClick = systemViewModel::toggleRootEscalation,
                        label = { Text(if (rootEnabled) "su ON" else "su", style = MaterialTheme.typography.labelSmall) }
                    )
                    IconButton(
                        onClick = {
                            val pkg = inspectedPackage ?: targetPermsPkg
                            onOpenTerminalForPackage(
                                pkg?.packageName ?: "android",
                                pkg?.baseApkPath ?: "/system/framework/framework-res.apk",
                                pkg?.dataDir ?: "/data/data/android",
                                pkg?.uid ?: 1000
                            )
                        },
                        modifier = Modifier.testTag("system_open_terminal_button")
                    ) {
                        Icon(Icons.Rounded.Terminal, contentDescription = "Abrir Terminal con contexto", tint = cs.primary)
                    }
                    IconButton(onClick = systemViewModel::refreshShizukuAndPackages, modifier = Modifier.testTag("system_refresh_button")) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Recargar paquetes y Shizuku", tint = cs.primary)
                    }
                    IconButton(onClick = onOpenModuleSettings, modifier = Modifier.testTag("module_settings_btn_system")) {
                        Icon(Icons.Rounded.Settings, contentDescription = "Ajustes de Sistema", tint = cs.primary)
                    }
                }

                val shizukuColor = when {
                    rootEnabled && shizukuInfo.isRootAvailable -> cs.primary
                    shizukuInfo.state == SystemShizukuState.ACTIVE -> InfinityOnlineGreen
                    shizukuInfo.state == SystemShizukuState.NO_PERMISSION -> InfinityWarningAmber
                    else -> cs.error
                }
                Surface(
                    color = shizukuColor.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, shizukuColor.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { systemViewModel.requestShizukuAuthorizationOrOpen() }
                        .testTag("system_shizuku_banner")
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
                        Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(shizukuColor))
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "[${shizukuInfo.state.badge}]" + if (rootEnabled && shizukuInfo.isRootAvailable) " + [ROOT su]" else "",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = shizukuColor
                            )
                            Text(shizukuInfo.detail, style = MaterialTheme.typography.labelSmall, color = cs.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (shizukuInfo.state != SystemShizukuState.ACTIVE) {
                            Text(
                                text = if (shizukuInfo.state == SystemShizukuState.NO_PERMISSION) "Autorizar" else "Abrir Shizuku",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = cs.primary,
                                modifier = Modifier.padding(start = 6.dp)
                            )
                        }
                    }
                }

                LazyRow(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(SystemTab.entries, key = { it.name }) { tab ->
                        val active = selectedTab == tab
                        Surface(
                            color = if (active) cs.primary else tokens.cardColor,
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, if (active) cs.primary else tokens.borderColor),
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable { systemViewModel.selectTab(tab) }
                                .testTag("system_tab_${tab.name}")
                        ) {
                            Text(
                                text = tab.title,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                color = if (active) cs.onPrimary else cs.onSurface,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
                if (isLoading) LinearProgressIndicator(color = cs.primary, modifier = Modifier.fillMaxWidth())
                HorizontalDivider(color = tokens.borderColor)
            }
        },
        bottomBar = {
            if (batchMode && batchSelected.isNotEmpty()) {
                Surface(
                    color = cs.surface.copy(alpha = 0.96f),
                    border = BorderStroke(1.dp, cs.primary),
                    modifier = Modifier.fillMaxWidth().navigationBarsPadding()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text("${batchSelected.size} sel.", style = MaterialTheme.typography.labelLarge, color = cs.primary, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            IconButton(onClick = { systemViewModel.runBatchAction("FORCE_STOP") }) {
                                Icon(Icons.Rounded.StopCircle, contentDescription = "Detener lote", tint = InfinityWarningAmber)
                            }
                            IconButton(onClick = { systemViewModel.runBatchAction("DISABLE") }) {
                                Icon(Icons.Rounded.PauseCircle, contentDescription = "Deshabilitar lote", tint = cs.primary)
                            }
                            IconButton(onClick = { systemViewModel.runBatchAction("ENABLE") }) {
                                Icon(Icons.Rounded.PowerSettingsNew, contentDescription = "Habilitar lote", tint = InfinityOnlineGreen)
                            }
                            IconButton(onClick = { systemViewModel.runBatchAction("BATTERY_RESTRICT") }) {
                                Icon(Icons.Rounded.BatteryAlert, contentDescription = "Restringir batería lote", tint = InfinityWarningAmber)
                            }
                            IconButton(onClick = { systemViewModel.runBatchAction("EXTRACT_APK") }) {
                                Icon(Icons.Rounded.Share, contentDescription = "Extraer APKs lote", tint = cs.primary)
                            }
                            IconButton(onClick = { systemViewModel.runBatchAction("UNINSTALL") }) {
                                Icon(Icons.Rounded.DeleteForever, contentDescription = "Desinstalar lote", tint = cs.error)
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .then(if (!(batchMode && batchSelected.isNotEmpty())) Modifier.navigationBarsPadding() else Modifier)
        ) {
            when (selectedTab) {
                SystemTab.CATALOGO -> SystemCatalogTab(
                    systemViewModel = systemViewModel,
                    packages = filteredPackages,
                    onRequestActionWithSafetyCheck = { pkg, action ->
                        if (pkg.safetyLevel == SystemAppSafetyLevel.CRITICAL_SYSTEM && (action == "DISABLE" || action == "UNINSTALL")) {
                            criticalWarningAction = pkg to action
                        } else {
                            when (action) {
                                "FORCE_STOP" -> systemViewModel.forceStopApp(pkg)
                                "DISABLE" -> systemViewModel.toggleDisableEnableApp(pkg)
                                "UNINSTALL" -> systemViewModel.uninstallPackage(pkg, keepDataUser0 = pkg.isSystem)
                            }
                        }
                    }
                )
                SystemTab.PERMISOS_APPOPS -> SystemPermissionsAndSpecialTab(
                    systemViewModel = systemViewModel,
                    allPackages = allPackages,
                    selectedPackage = targetPermsPkg
                )
                SystemTab.BATERIA_STANDBY -> SystemBatteryTab(
                    systemViewModel = systemViewModel,
                    packages = allPackages
                )
                SystemTab.BITACORA_RESPALDO -> SystemAuditAndBackupTab(
                    systemViewModel = systemViewModel,
                    logs = auditLogs
                )
            }
        }
    }

    val activeDetail = inspectedPackage
    if (activeDetail != null) {
        ModalBottomSheet(onDismissRequest = { systemViewModel.inspectPackage(null) }, containerColor = cs.surface) {
            SystemPackageInspectionSheet(
                pkg = activeDetail,
                onForceStop = { soft -> systemViewModel.forceStopApp(activeDetail, soft) },
                onClearCacheOrData = { dataToo -> systemViewModel.clearPackageCacheOrData(activeDetail, dataToo) },
                onToggleDisable = {
                    if (activeDetail.safetyLevel == SystemAppSafetyLevel.CRITICAL_SYSTEM && activeDetail.isEnabled) {
                        criticalWarningAction = activeDetail to "DISABLE"
                    } else systemViewModel.toggleDisableEnableApp(activeDetail)
                },
                onToggleSuspend = { systemViewModel.toggleSuspendApp(activeDetail) },
                onToggleHide = { systemViewModel.toggleHideApp(activeDetail) },
                onUninstall = { keepData, reinstall, revertUpdates ->
                    if (activeDetail.safetyLevel == SystemAppSafetyLevel.CRITICAL_SYSTEM && !reinstall && !revertUpdates) {
                        criticalWarningAction = activeDetail to "UNINSTALL"
                    } else systemViewModel.uninstallPackage(activeDetail, keepData, reinstall, revertUpdates)
                },
                onExtractApk = { asBundle, share -> systemViewModel.extractAndShareApk(activeDetail, asBundle, share) },
                onOpenInFiles = {
                    systemViewModel.inspectPackage(null)
                    onOpenInFileExplorer("system_apks")
                },
                onOpenTerminal = {
                    systemViewModel.inspectPackage(null)
                    onOpenTerminalForPackage(activeDetail.packageName, activeDetail.baseApkPath, activeDetail.dataDir, activeDetail.uid)
                },
                onOpenPermissions = {
                    systemViewModel.selectPermissionsTargetPackage(activeDetail.packageName)
                    systemViewModel.inspectPackage(null)
                    systemViewModel.selectTab(SystemTab.PERMISOS_APPOPS)
                }
            )
        }
    }

    val warning = criticalWarningAction
    if (warning != null) {
        val (pkg, action) = warning
        AlertDialog(
            onDismissRequest = { criticalWarningAction = null },
            containerColor = cs.surface,
            title = { Text("Alerta Anti-Bootloop", color = cs.error, fontWeight = FontWeight.Bold) },
            text = {
                Text("${pkg.appName} (${pkg.packageName}) está marcada como ${pkg.safetyLevel.label}. Modificar un componente crítico del arranque/SystemUI puede causar bootloop.", color = cs.onSurface)
            },
            confirmButton = {
                Button(
                    onClick = {
                        criticalWarningAction = null
                        if (action == "DISABLE") systemViewModel.toggleDisableEnableApp(pkg)
                        else systemViewModel.uninstallPackage(pkg, keepDataUser0 = true)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = cs.error, contentColor = Color.White)
                ) { Text("Ejecutar bajo mi riesgo") }
            },
            dismissButton = {
                TextButton(onClick = { criticalWarningAction = null }) { Text("Cancelar", color = cs.primary) }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SystemPackageInspectionSheet(
    pkg: SystemPackageRecord,
    onForceStop: (softKillOnly: Boolean) -> Unit,
    onClearCacheOrData: (dataToo: Boolean) -> Unit,
    onToggleDisable: () -> Unit,
    onToggleSuspend: () -> Unit,
    onToggleHide: () -> Unit,
    onUninstall: (keepDataUser0: Boolean, reinstallExisting: Boolean, revertUpdates: Boolean) -> Unit,
    onExtractApk: (asBundle: Boolean, triggerShare: Boolean) -> Unit,
    onOpenInFiles: () -> Unit,
    onOpenTerminal: () -> Unit,
    onOpenPermissions: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current
    var inspectTab by remember(pkg.packageName) { mutableStateOf(SystemInspectTab.GENERAL) }
    var confirmClearData by remember { mutableStateOf(false) }
    val dateFmt = remember { SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("es", "MX")) }

    val safetyColor = when (pkg.safetyLevel) {
        SystemAppSafetyLevel.SAFE_TO_DISABLE -> InfinityOnlineGreen
        SystemAppSafetyLevel.CAUTION -> InfinityWarningAmber
        SystemAppSafetyLevel.CRITICAL_SYSTEM -> cs.error
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .navigationBarsPadding()
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.weight(1f)) {
                Text(pkg.appName, style = MaterialTheme.typography.titleMedium, color = cs.primary, fontWeight = FontWeight.Bold)
                Text(pkg.packageName, style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily), color = cs.onSurfaceVariant)
            }
            Surface(color = safetyColor.copy(alpha = 0.16f), shape = RoundedCornerShape(8.dp), border = BorderStroke(1.dp, safetyColor)) {
                Text(pkg.safetyLevel.label, style = MaterialTheme.typography.labelSmall, color = safetyColor, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
            }
        }

        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Button(onClick = { onExtractApk(pkg.isSplitApk, true) }, colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary)) {
                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (pkg.isSplitApk) "Compartir .APKS" else "Compartir .APK")
            }
            OutlinedButton(onClick = { onExtractApk(false, false) }) {
                Icon(Icons.Rounded.Archive, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Extraer base.apk")
            }
            OutlinedButton(onClick = onOpenInFiles) {
                Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Ver en Archivo")
            }
            OutlinedButton(onClick = { onForceStop(false) }) { Text("Force Stop") }
            OutlinedButton(onClick = { onForceStop(true) }) { Text("am kill") }
            OutlinedButton(onClick = { onClearCacheOrData(false) }) { Text("Limpiar Caché") }
            OutlinedButton(onClick = { confirmClearData = true }) { Text("Borrar Datos") }
            OutlinedButton(onClick = onToggleDisable) { Text(if (pkg.isEnabled) "Deshabilitar" else "Habilitar") }
            OutlinedButton(onClick = onToggleSuspend) { Text(if (pkg.isSuspended) "Reanudar" else "Suspender") }
            OutlinedButton(onClick = onToggleHide) { Text(if (pkg.isHidden) "Mostrar" else "Ocultar") }
            OutlinedButton(onClick = onOpenPermissions) {
                Icon(Icons.Rounded.Security, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Permisos")
            }
            OutlinedButton(onClick = onOpenTerminal) {
                Icon(Icons.Rounded.Terminal, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(">_ Terminal")
            }
        }

        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(onClick = { onUninstall(true, false, false) }) { Text(if (pkg.isSystem) "Desinstalar User 0 (-k)" else "Desinstalar App") }
            if (pkg.isSystem) {
                OutlinedButton(onClick = { onUninstall(false, true, false) }) { Text("install-existing") }
                if (pkg.isUpdatedSystem) OutlinedButton(onClick = { onUninstall(false, false, true) }) { Text("Quitar actualizaciones") }
            }
        }

        // 4 Inspection Tabs (General / Almacenamiento / Firmas / Componentes)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(SystemInspectTab.entries, key = { it.name }) { t ->
                val active = inspectTab == t
                Surface(
                    color = if (active) cs.primary else tokens.cardColor,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, if (active) cs.primary else tokens.borderColor),
                    modifier = Modifier.clip(RoundedCornerShape(50)).clickable { inspectTab = t }
                ) {
                    Text(t.title, style = MaterialTheme.typography.labelMedium, color = if (active) cs.onPrimary else cs.onSurface, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                }
            }
        }

        Surface(color = tokens.cardColor, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, tokens.borderColor), modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(12.dp)) {
                when (inspectTab) {
                    SystemInspectTab.GENERAL -> {
                        DetailRow("UID / Usuario", "${pkg.uid} / user_${pkg.userId}")
                        DetailRow("Versión", "${pkg.versionName} (${pkg.versionCode})")
                        DetailRow("SDKs", "minSdk ${pkg.minSdk} · targetSdk ${pkg.targetSdk} · compileSdk ${pkg.compileSdk}")
                        DetailRow("Instalador", pkg.installerPackage)
                        DetailRow("Flags del Sistema", pkg.systemFlagsSummary)
                        DetailRow("Fechas", "Instalada: ${if (pkg.firstInstallTime > 0) dateFmt.format(Date(pkg.firstInstallTime)) else "Sistema"} | Act.: ${if (pkg.lastUpdateTime > 0) dateFmt.format(Date(pkg.lastUpdateTime)) else "Sistema"}")
                    }
                    SystemInspectTab.ALMACENAMIENTO -> {
                        DetailRow("Desglose", "Total ${pkg.totalSizeBytes / 1024} KB (APK ${pkg.apkSizeBytes / 1024} KB · Datos est. ${pkg.dataSizeEstBytes / 1024} KB · Caché ${pkg.cacheSizeEstBytes / 1024} KB)")
                        DetailRow("base.apk", pkg.baseApkPath)
                        if (pkg.splitPaths.isNotEmpty()) {
                            pkg.splitPaths.forEachIndexed { i, path ->
                                DetailRow("Split ${pkg.splitNames.getOrNull(i) ?: i}", "$path (${(pkg.splitSizesBytes.getOrNull(i) ?: 0L) / 1024} KB)")
                            }
                        }
                        DetailRow("DataDir", pkg.dataDir)
                        DetailRow("DeviceProtectedDataDir", pkg.deviceProtectedDataDir.ifBlank { "N/D" })
                        DetailRow("Native Libs (${if (pkg.is64BitNative) "64-bit" else "32-bit/APK"})", pkg.nativeLibs.take(12).joinToString(", ").ifBlank { "Sin .so extraídas (${pkg.nativeLibDir})" })
                    }
                    SystemInspectTab.FIRMAS -> {
                        DetailRow("Esquema", pkg.signatureScheme)
                        DetailRow("Sujeto / Emisor DN", pkg.signingIssuerDn)
                        DetailRow("SHA-256", pkg.signingSha256)
                        DetailRow("SHA-1", pkg.signingSha1)
                        DetailRow("MD5", pkg.signingMd5)
                    }
                    SystemInspectTab.COMPONENTES -> {
                        DetailRow("Activities (${pkg.activities.size}) / Exported (${pkg.exportedActivities.size})", pkg.exportedActivities.take(8).joinToString(", ").ifBlank { "Ninguna exportada" })
                        DetailRow("Services (${pkg.services.size})", pkg.services.take(8).joinToString(", ").ifBlank { "Ninguno" })
                        DetailRow("Receivers (${pkg.receivers.size})", pkg.receivers.take(8).joinToString(", ").ifBlank { "Ninguno" })
                        DetailRow("Providers (${pkg.providers.size})", pkg.providers.take(8).joinToString(", ").ifBlank { "Ninguno" })
                        DetailRow("Meta-Data (${pkg.metaDataKeys.size})", pkg.metaDataKeys.take(8).joinToString(", ").ifBlank { "Ninguno" })
                        DetailRow("Permisos", "${pkg.grantedPermissions.size} concedidos / ${pkg.requestedPermissions.size} declarados")
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }

    if (confirmClearData) {
        AlertDialog(
            onDismissRequest = { confirmClearData = false },
            containerColor = cs.surface,
            title = { Text("Confirmar pm clear", color = cs.error, fontWeight = FontWeight.Bold) },
            text = { Text("¿Eliminar todos los datos locales y sesiones de ${pkg.appName}? Esta acción no se puede deshacer.", color = cs.onSurface) },
            confirmButton = {
                Button(
                    onClick = {
                        confirmClearData = false
                        onClearCacheOrData(true)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = cs.error, contentColor = Color.White)
                ) { Text("Borrar Datos") }
            },
            dismissButton = { TextButton(onClick = { confirmClearData = false }) { Text("Cancelar") } }
        )
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    val cs = MaterialTheme.colorScheme
    Column(modifier = Modifier.padding(vertical = 2.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = cs.primary)
        Text(value, style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily), color = cs.onSurface)
    }
}
