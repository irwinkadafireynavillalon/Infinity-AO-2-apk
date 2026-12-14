package com.example.ui.screens.terminal

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.model.TerminalCatalog
import com.example.domain.model.TerminalPackageSpec
import com.example.domain.model.TerminalShellProfile
import com.example.ui.TerminalViewModel
import com.example.ui.theme.InfinityOnlineGreen
import com.example.ui.theme.MonoFontFamily

private val TermuxCanvasBg = Color(0xFF0C0D0D)
private val TermuxBarBg = Color(0xFF151718)
private val TermuxKeyBg = Color(0xFF212426)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TerminalRootScreen(
    terminalViewModel: TerminalViewModel,
    onOpenModuleSettings: () -> Unit = {},
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val tabs by terminalViewModel.tabs.collectAsStateWithLifecycle()
    val activeTabId by terminalViewModel.activeTabId.collectAsStateWithLifecycle()
    val commandInput by terminalViewModel.commandInput.collectAsStateWithLifecycle()
    val fontSizeSp by terminalViewModel.fontSizeSp.collectAsStateWithLifecycle()
    val ctrlActive by terminalViewModel.ctrlActive.collectAsStateWithLifecycle()
    val altActive by terminalViewModel.altActive.collectAsStateWithLifecycle()
    val shizukuStatus by terminalViewModel.shizukuStatus.collectAsStateWithLifecycle()
    val installedPackages by terminalViewModel.installedPackages.collectAsStateWithLifecycle()
    val generatedFileUri by terminalViewModel.generatedFileUri.collectAsStateWithLifecycle()
    val notice by terminalViewModel.notice.collectAsStateWithLifecycle()
    val liveNetworkEnv by terminalViewModel.liveNetworkEnv.collectAsStateWithLifecycle()
    val activeSettings by terminalViewModel.activeSettings.collectAsStateWithLifecycle()

    val activeTab = tabs.firstOrNull { it.id == activeTabId } ?: tabs.firstOrNull()
    val snackbarHostState = remember { SnackbarHostState() }
    val listState = rememberLazyListState()
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme

    var showNewTabMenu by remember { mutableStateOf(false) }
    var showQuickInstallSheet by remember { mutableStateOf(false) }

    LaunchedEffect(notice) {
        if (!notice.isNullOrBlank()) {
            snackbarHostState.showSnackbar(notice!!)
            terminalViewModel.clearNotice()
        }
    }

    LaunchedEffect(activeTab?.lines?.size) {
        val count = activeTab?.lines?.size ?: 0
        if (count > 0) listState.animateScrollToItem(count - 1)
    }

    Scaffold(
        containerColor = TermuxCanvasBg,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(TermuxBarBg)
                    .statusBarsPadding()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp)
                        .padding(horizontal = 6.dp)
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("terminal_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.cd_back), tint = cs.primary)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Terminal Termux + Nix + Shizuku",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = cs.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = activeTab?.workingDir ?: "\$HOME",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                            color = Color(0xFF9EA6AD),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = { terminalViewModel.adjustFontSize(-1f) }) {
                        Icon(Icons.Rounded.ZoomOut, contentDescription = "Reducir zoom", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = { terminalViewModel.adjustFontSize(1f) }) {
                        Icon(Icons.Rounded.ZoomIn, contentDescription = "Aumentar zoom", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                    if (generatedFileUri != null) {
                        IconButton(
                            onClick = {
                                val share = Intent(Intent.ACTION_SEND).apply {
                                    type = "*/*"
                                    putExtra(Intent.EXTRA_STREAM, generatedFileUri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(share, "Compartir archivo generado"))
                            }
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = "Compartir archivo", tint = InfinityOnlineGreen)
                        }
                    }
                    OutlinedButton(
                        onClick = { showQuickInstallSheet = true },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("terminal_quick_install_button")
                    ) {
                        Icon(Icons.Rounded.DownloadForOffline, contentDescription = null, tint = cs.primary, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Paquetes", style = MaterialTheme.typography.labelSmall, color = cs.primary)
                    }
                    IconButton(
                        onClick = onOpenModuleSettings,
                        modifier = Modifier.testTag("module_settings_btn_terminal")
                    ) {
                        Icon(Icons.Rounded.Settings, contentDescription = "Ajustes de Terminal", tint = cs.onSurfaceVariant, modifier = Modifier.size(18.dp))
                    }
                }

                // Shizuku rish live strip
                shizukuStatus?.let { shz ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF111518))
                            .padding(horizontal = 12.dp, vertical = 5.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(
                                Icons.Rounded.Security,
                                contentDescription = null,
                                tint = if (shz.isAppInstalled) InfinityOnlineGreen else cs.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = shz.statusSummary,
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                color = Color(0xFFC8D0D8),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = "Inyectar rish",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = cs.primary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { terminalViewModel.provisionShizukuRish() }
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }

                // Live DNS / VPN / Infinity Config adaptation strip
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF0E1216))
                        .clickable { terminalViewModel.refreshNetworkEnvironment() }
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    val modeText = if (activeSettings.isOfflineMode) "OFFLINE" else "ONLINE"
                    val vpnText = if (liveNetworkEnv.isVpnActive) "VPN OS (${activeSettings.vpnProtocol})" else activeSettings.vpnProtocol
                    val dnsText = if (liveNetworkEnv.isPrivateDnsActive && liveNetworkEnv.privateDnsServer.isNotBlank()) {
                        liveNetworkEnv.privateDnsServer
                    } else {
                        liveNetworkEnv.dnsServers.firstOrNull() ?: activeSettings.privateDnsMode
                    }
                    Text(
                        text = "$modeText · ${liveNetworkEnv.transportLabel} · $vpnText · DNS: $dnsText",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                        color = if (activeSettings.isOfflineMode) Color(0xFFF59E0B) else InfinityOnlineGreen,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Sync",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = cs.primary
                    )
                }

                // Multi-session tabs bar
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        items(tabs, key = { it.id }) { tab ->
                            val selected = tab.id == activeTab?.id
                            Surface(
                                color = if (selected) cs.primary else TermuxKeyBg,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { terminalViewModel.selectTab(tab.id) }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 5.dp, bottom = 5.dp)
                                ) {
                                    Text(
                                        text = tab.title,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selected) cs.onPrimary else Color.White
                                    )
                                    if (tabs.size > 1) {
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Cerrar pestaña",
                                            tint = if (selected) cs.onPrimary else Color(0xFF9EA6AD),
                                            modifier = Modifier
                                                .size(14.dp)
                                                .clickable { terminalViewModel.closeTab(tab.id) }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Box {
                        IconButton(
                            onClick = { showNewTabMenu = true },
                            modifier = Modifier.size(34.dp).testTag("terminal_new_tab_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Nueva sesión", tint = cs.primary)
                        }
                        DropdownMenu(
                            expanded = showNewTabMenu,
                            onDismissRequest = { showNewTabMenu = false }
                        ) {
                            TerminalShellProfile.entries.forEach { profile ->
                                DropdownMenuItem(
                                    text = { Text("Nueva sesión ${profile.label}") },
                                    onClick = {
                                        terminalViewModel.createTab(profile)
                                        showNewTabMenu = false
                                    }
                                )
                            }
                        }
                    }
                }
                HorizontalDivider(color = Color(0xFF23272A))
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .navigationBarsPadding()
        ) {
            // Termux ANSI canvas with pinch-to-zoom
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(TermuxCanvasBg)
                    .pointerInput(Unit) {
                        detectTransformGestures { _, _, zoom, _ ->
                            if (zoom > 1.04f) terminalViewModel.adjustFontSize(0.4f)
                            else if (zoom < 0.96f) terminalViewModel.adjustFontSize(-0.4f)
                        }
                    }
            ) {
                items(activeTab?.lines.orEmpty()) { rawLine ->
                    Text(
                        text = parseAnsiToAnnotatedString(rawLine),
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = MonoFontFamily,
                            fontSize = fontSizeSp.sp,
                            lineHeight = (fontSizeSp + 4f).sp
                        )
                    )
                }
            }

            // Double row Termux extra-keys bar
            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .background(TermuxBarBg)
                    .padding(horizontal = 6.dp, vertical = 6.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                    TerminalCatalog.quickKeysRow1.forEach { key ->
                        TermuxExtraKeyButton(
                            label = key,
                            active = false,
                            onClick = { terminalViewModel.handleQuickKey(key) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                    TerminalCatalog.quickKeysRow2.forEach { key ->
                        val active = (key == "CTRL" && ctrlActive) || (key == "ALT" && altActive)
                        TermuxExtraKeyButton(
                            label = key,
                            active = active,
                            onClick = { terminalViewModel.handleQuickKey(key) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Command input line
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp)
                ) {
                    Text(
                        text = activeTab?.profile?.promptTag ?: "$",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                        color = InfinityOnlineGreen,
                        modifier = Modifier.padding(end = 6.dp)
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .background(TermuxCanvasBg, RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 10.dp)
                    ) {
                        if (commandInput.isEmpty()) {
                            Text(
                                text = "pkg, nix-shell, rish, adb, python-pptx...",
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                                color = Color(0xFF6B7280),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = commandInput,
                            onValueChange = terminalViewModel::updateCommandInput,
                            textStyle = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = MonoFontFamily,
                                fontSize = fontSizeSp.sp,
                                color = Color.White
                            ),
                            cursorBrush = SolidColor(cs.primary),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(onSend = { terminalViewModel.runCommand() }),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("terminal_command_input")
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Button(
                        onClick = { terminalViewModel.runCommand() },
                        colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("terminal_run_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Ejecutar", modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }

    if (showQuickInstallSheet) {
        val selectedSpecs = remember { mutableStateListOf<TerminalPackageSpec>() }
        var categoryFilter by remember { mutableStateOf("Todos") }
        val categories = remember { listOf("Todos") + TerminalCatalog.installCatalog.map { it.category }.distinct() }
        val visibleSpecs = TerminalCatalog.installCatalog.filter { categoryFilter == "Todos" || it.category == categoryFilter }

        ModalBottomSheet(
            onDismissRequest = { showQuickInstallSheet = false },
            containerColor = TermuxBarBg,
            contentColor = Color.White
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Text(
                    text = "Instalación Rápida Multi-Selección (\$PREFIX & Nix)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = cs.primary
                )
                Text(
                    text = "Paquetes registrados actualmente: ${installedPackages.size}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF9EA6AD)
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(categories) { cat ->
                        FilterChip(
                            selected = categoryFilter == cat,
                            onClick = { categoryFilter = cat },
                            label = { Text(cat, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.height(270.dp)
                ) {
                    items(visibleSpecs, key = { it.id }) { spec ->
                        val checked = selectedSpecs.any { it.id == spec.id }
                        Surface(
                            color = TermuxKeyBg,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, if (checked) cs.primary else Color(0xFF33383C)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    if (checked) selectedSpecs.removeAll { it.id == spec.id } else selectedSpecs.add(spec)
                                }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(8.dp)
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { isChecked ->
                                        if (isChecked) selectedSpecs.add(spec) else selectedSpecs.removeAll { it.id == spec.id }
                                    }
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(spec.commandName, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = cs.primary)
                                    Text("${spec.category} · ${spec.description}", style = MaterialTheme.typography.labelSmall, color = Color(0xFFC8D0D8))
                                }
                            }
                        }
                    }
                }
                Button(
                    onClick = {
                        terminalViewModel.installSelectedPackages(selectedSpecs.toList())
                        showQuickInstallSheet = false
                    },
                    enabled = selectedSpecs.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Instalar Seleccionados (${selectedSpecs.size})")
                }
            }
        }
    }
}

@Composable
private fun TermuxExtraKeyButton(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        color = if (active) cs.primary else TermuxKeyBg,
        shape = RoundedCornerShape(6.dp),
        modifier = modifier
            .height(32.dp)
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily, fontSize = 10.sp),
                fontWeight = FontWeight.Bold,
                color = if (active) cs.onPrimary else Color.White,
                maxLines = 1
            )
        }
    }
}

private fun parseAnsiToAnnotatedString(raw: String): AnnotatedString {
    val regex = Regex("\u001B\\[([0-9;]+)m")
    return buildAnnotatedString {
        var currentColor = Color(0xFFE5E7EB)
        var lastIdx = 0
        for (match in regex.findAll(raw)) {
            if (match.range.first > lastIdx) {
                withStyle(SpanStyle(color = currentColor)) {
                    append(raw.substring(lastIdx, match.range.first))
                }
            }
            val code = match.groupValues[1]
            currentColor = when (code) {
                "0" -> Color(0xFFE5E7EB)
                "31" -> Color(0xFFF87171)
                "32" -> Color(0xFF4ADE80)
                "33" -> Color(0xFFFACC15)
                "36" -> Color(0xFF38BDF8)
                else -> Color(0xFFE5E7EB)
            }
            lastIdx = match.range.last + 1
        }
        if (lastIdx < raw.length) {
            withStyle(SpanStyle(color = currentColor)) {
                append(raw.substring(lastIdx))
            }
        }
    }
}
