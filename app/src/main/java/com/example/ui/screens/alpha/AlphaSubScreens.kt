package com.example.ui.screens.alpha

import android.os.Build
import android.os.Process
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.StudioEventHistoryEntity
import com.example.data.network.InfinityEnvironmentObserver
import com.example.data.terminal.TerminalEngineRepository
import com.example.ui.theme.InfinityOnlineGreen
import com.example.ui.theme.InfinityWarningAmber
import com.example.ui.theme.LocalInfinityTokens
import com.example.ui.theme.MonoFontFamily
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class AlphaSubModule(val title: String, val subtitle: String, val icon: ImageVector, val accent: Color) {
    METASPLOIT("Metasploit Framework", "ALPHA Ω • Auditoría de Red", Icons.Rounded.Security, Color(0xFF3B82F6)),
    NETHUNTER("Kali / NetHunter", "ALPHA Ω • Diagnóstico Sistema", Icons.Rounded.Terminal, Color(0xFF10B981)),
    OSINT("OSINT e Inteligencia", "ALPHA Ω • Inspección DNS/Host", Icons.Rounded.NetworkCheck, Color(0xFF06B6D4)),
    PENTESTING("Pentesting y Auditoría", "ALPHA Ω • Auditoría Local", Icons.Rounded.BugReport, Color(0xFF3B82F6)),
    FORENSIK("Forense Digital", "ALPHA Ω • Evidencias y Hashes", Icons.Rounded.Fingerprint, Color(0xFF22C55E)),
    ANDROID_FORENSIC("Forense Móvil Android", "ALPHA Ω • Binder & APKs", Icons.Rounded.PhoneAndroid, Color(0xFF10B981)),
    REVERSE("Ingeniería Inversa", "ALPHA Ω • DEX & Manifiestos", Icons.Rounded.Code, Color(0xFF6366F1)),
    MALWARE("Análisis de Malware", "ALPHA Ω • Firmas y Permisos", Icons.Rounded.WarningAmber, Color(0xFFEF4444)),
    NETWORK("Redes y Comunicaciones", "ALPHA Ω • DNS / DoT / VPN", Icons.Rounded.DataObject, Color(0xFF3B82F6)),
    AI_AGENTS("IA y Agentes", "ALPHA Ω • Modelos Locales", Icons.Rounded.Memory, Color(0xFFA855F7)),
    HYDRA("Hydra (Autenticación)", "ALPHA Ω • Auditoría Contraseñas", Icons.Rounded.VpnKey, Color(0xFFF59E0B)),
    TOOLS_MGR("Gestor de Herramientas", "ALPHA Ω • Librerías Nativas", Icons.Rounded.Build, Color(0xFF06B6D4))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlphaModuleDetailScreen(
    module: AlphaSubModule,
    eventHistory: List<StudioEventHistoryEntity> = emptyList(),
    onBack: () -> Unit,
    onOpenTerminal: () -> Unit,
    onOpenModuleSettings: () -> Unit = {}
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current
    val scope = rememberCoroutineScope()
    val terminalRepo = remember(context) { TerminalEngineRepository(context) }

    var activeTab by remember { mutableStateOf(0) }
    var consoleOutput by remember(module) {
        mutableStateOf("[+] Submódulo ${module.title} en proceso (UID ${Process.myUid()})\n[+] Sin puertos locales expuestos\nalpha@infinity:~$ ")
    }
    var commandInput by remember { mutableStateOf("") }
    var actionStatus by remember { mutableStateOf("Listo para ejecutar inspección real") }

    suspend fun runInProcessCommand(cmd: String) {
        val netEnv = InfinityEnvironmentObserver.getInstance(context).networkEnv.value
        val out = terminalRepo.executeCommand(
            rawCommand = cmd,
            currentDirPath = terminalRepo.getDefaultHomePath(),
            envVars = mapOf("ALPHA_MODULE" to module.name),
            networkEnv = netEnv
        ).outputLines.joinToString("\n")
        consoleOutput += "\nalpha@infinity:~$ $cmd\n$out\n"
    }

    Scaffold(
        containerColor = cs.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(module.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = cs.primary)
                        Text(module.subtitle, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Volver", tint = cs.primary)
                    }
                },
                actions = {
                    Surface(
                        color = InfinityOnlineGreen.copy(alpha = 0.16f),
                        shape = CircleShape,
                        border = BorderStroke(1.dp, InfinityOnlineGreen)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)) {
                            Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(InfinityOnlineGreen))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("En Proceso", style = MaterialTheme.typography.labelSmall, color = InfinityOnlineGreen, fontWeight = FontWeight.Bold)
                        }
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    IconButton(onClick = onOpenTerminal) {
                        Icon(Icons.Rounded.Terminal, contentDescription = "Terminal", tint = cs.primary)
                    }
                    IconButton(onClick = onOpenModuleSettings) {
                        Icon(Icons.Rounded.Settings, contentDescription = "Ajustes Alpha", tint = cs.onSurfaceVariant)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = cs.surface)
            )
        }
    ) { innerPadding ->
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxSize().padding(innerPadding)
        ) {
            item {
                Surface(
                    color = tokens.cardColor,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.2.dp, module.accent.copy(alpha = 0.6f))
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                color = module.accent.copy(alpha = 0.18f),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, module.accent)
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(42.dp)) {
                                    Icon(module.icon, contentDescription = null, tint = module.accent, modifier = Modifier.size(24.dp))
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(module.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = cs.onSurface)
                                Text(actionStatus, style = MaterialTheme.typography.bodySmall, color = InfinityOnlineGreen)
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = {
                                    val probeCmd = when (module) {
                                        AlphaSubModule.NETWORK, AlphaSubModule.OSINT -> "uname -a"
                                        AlphaSubModule.AI_AGENTS -> "models"
                                        AlphaSubModule.FORENSIK, AlphaSubModule.REVERSE -> "tree"
                                        else -> "status"
                                    }
                                    actionStatus = "Ejecutando '$probeCmd' en proceso..."
                                    scope.launch {
                                        runInProcessCommand(probeCmd)
                                        actionStatus = "Inspección '$probeCmd' completada"
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = module.accent, contentColor = Color.White),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Ejecutar Sonda")
                            }
                            OutlinedButton(
                                onClick = {
                                    consoleOutput = "alpha@infinity:~$ "
                                    actionStatus = "Consola restablecida"
                                },
                                border = BorderStroke(1.dp, module.accent),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, tint = module.accent, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Limpiar", color = cs.onSurface)
                            }
                        }
                    }
                }
            }

            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val tabs = listOf("Dashboard", "Entorno", "Registros", "Ajustes")
                    items(tabs.size) { idx ->
                        val selected = activeTab == idx
                        Surface(
                            color = if (selected) module.accent else tokens.cardColor,
                            shape = RoundedCornerShape(20.dp),
                            border = BorderStroke(1.dp, if (selected) module.accent else tokens.borderColor),
                            modifier = Modifier.clickable { activeTab = idx }
                        ) {
                            Text(
                                text = tabs[idx],
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                color = if (selected) Color.White else cs.onSurface,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }

            item {
                when (activeTab) {
                    0 -> DashboardTabContent(module)
                    1 -> ToolsTabContent()
                    2 -> LogsTabContent(eventHistory)
                    3 -> SettingsTabContent()
                }
            }

            item {
                Surface(
                    color = tokens.cardColor,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, cs.primary.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Terminal, contentDescription = null, tint = cs.primary, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Consola ${module.title}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = cs.primary)
                            }
                            IconButton(onClick = { consoleOutput = "alpha@infinity:~$ " }, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Rounded.DeleteSweep, contentDescription = "Limpiar", tint = cs.onSurfaceVariant, modifier = Modifier.size(16.dp))
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Surface(
                            color = cs.background,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, tokens.borderColor),
                            modifier = Modifier.fillMaxWidth().height(170.dp)
                        ) {
                            Box(modifier = Modifier.padding(10.dp).verticalScroll(rememberScrollState())) {
                                Text(
                                    text = consoleOutput,
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                                    color = InfinityOnlineGreen
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = commandInput,
                                onValueChange = { commandInput = it },
                                placeholder = { Text("Comando (ej: help, ls, tree, models)", color = cs.onSurfaceVariant) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                                keyboardActions = KeyboardActions(onSend = {
                                    val cmd = commandInput.trim()
                                    if (cmd.isNotBlank()) {
                                        commandInput = ""
                                        scope.launch { runInProcessCommand(cmd) }
                                    }
                                }),
                                textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = {
                                    val cmd = commandInput.trim()
                                    if (cmd.isNotBlank()) {
                                        commandInput = ""
                                        scope.launch { runInProcessCommand(cmd) }
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = module.accent, contentColor = Color.White)
                            ) {
                                Text("Enviar")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DashboardTabContent(module: AlphaSubModule) {
    val cs = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Telemetría de Subsistema", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = cs.primary)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            InfoMetricCard("API Android", "API ${Build.VERSION.SDK_INT}", InfinityOnlineGreen, Modifier.weight(1f))
            InfoMetricCard("UID Proceso", "UID ${Process.myUid()}", module.accent, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            InfoMetricCard("ABI Principal", Build.SUPPORTED_ABIS.firstOrNull() ?: "N/D", cs.primary, Modifier.weight(1f))
            InfoMetricCard("Aislamiento", "Sin puertos locales", InfinityOnlineGreen, Modifier.weight(1f))
        }
    }
}

@Composable
private fun ToolsTabContent() {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current
    val nativeDirPath = context.applicationInfo.nativeLibraryDir
    val nativeCount = remember(nativeDirPath) {
        if (!nativeDirPath.isNullOrBlank()) {
            File(nativeDirPath).listFiles { f -> f.extension == "so" }?.size ?: 0
        } else 0
    }
    val modelsDir = File(context.filesDir, "motor_central/ia_locales/modelos")
    val modelsCount = remember { modelsDir.listFiles { f -> f.isFile }?.size ?: 0 }
    val shizukuInstalled = remember {
        runCatching { context.packageManager.getPackageInfo("moe.shizuku.privileged.api", 0); true }.getOrDefault(false)
    }

    val checks = listOf(
        Triple("TerminalEngineRepository", "Ejecutor in-process listo (help, ls, tree, sha256)", true),
        Triple("Librerías Nativas (.so)", "$nativeCount binarios en nativeLibraryDir", nativeCount > 0),
        Triple("Modelos IA Locales", "$modelsCount archivo(s) en ia_locales/modelos/", modelsCount > 0),
        Triple("Puente Shizuku (Binder)", if (shizukuInstalled) "Paquete Shizuku detectado" else "Shizuku no instalado", shizukuInstalled)
    )
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Componentes Reales Verificados", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = cs.primary)
        checks.forEach { (name, desc, ok) ->
            Surface(
                color = tokens.cardColor,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, tokens.borderColor)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(if (ok) InfinityOnlineGreen else InfinityWarningAmber))
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = cs.onSurface)
                            Text(desc, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                        }
                    }
                    Text(if (ok) "Listo" else "Opcional", style = MaterialTheme.typography.labelMedium, color = if (ok) InfinityOnlineGreen else InfinityWarningAmber)
                }
            }
        }
    }
}

@Composable
private fun LogsTabContent(eventHistory: List<StudioEventHistoryEntity>) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current
    val timeFmt = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Eventos Reales (Room)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = cs.primary)
        if (eventHistory.isEmpty()) {
            Text("No hay registros almacenados todavía.", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
        } else {
            eventHistory.take(10).forEach { ev ->
                Surface(
                    color = cs.surface,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, tokens.borderColor),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "[${timeFmt.format(Date(ev.createdAt))}] ${ev.category}: ${ev.title} — ${ev.detail}",
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                        color = cs.onSurfaceVariant,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsTabContent() {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Configuración del Módulo", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = cs.primary)
        Surface(
            color = tokens.cardColor,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, tokens.borderColor)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text("Modo de Ejecución Estricto en Proceso", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = cs.onSurface)
                Spacer(modifier = Modifier.height(2.dp))
                Text("Las sondas de Alpha ejecutan comandos locales en TerminalEngineRepository dentro de filesDir sin abrir sockets ni puertos.", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun InfoMetricCard(title: String, value: String, color: Color, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current
    Surface(
        color = tokens.cardColor,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, color.copy(alpha = 0.5f)),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(title, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
            Spacer(modifier = Modifier.height(4.dp))
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
