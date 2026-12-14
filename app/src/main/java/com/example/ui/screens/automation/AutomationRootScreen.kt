package com.example.ui.screens.automation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.AppAutomationRuleEntity
import com.example.data.local.StudioEventHistoryEntity
import com.example.ui.theme.InfinityOnlineGreen
import com.example.ui.theme.InfinityWarningAmber
import com.example.ui.theme.LocalInfinityTokens
import com.example.ui.theme.MonoFontFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AutomationRootScreen(
    rules: List<AppAutomationRuleEntity>,
    eventHistory: List<StudioEventHistoryEntity> = emptyList(),
    onSaveRule: (AppAutomationRuleEntity) -> Unit,
    onToggleRule: (AppAutomationRuleEntity) -> Unit = {},
    onRunRuleNow: (AppAutomationRuleEntity) -> Unit = {},
    onDeleteRule: (String) -> Unit,
    onOpenModuleSettings: () -> Unit = {},
    onBack: () -> Unit,
    onOpenTerminal: () -> Unit
) {
    BackHandler(onBack = onBack)
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current
    var selectedTab by remember { mutableStateOf(0) }
    val tabs = listOf("Constructor de Flujos", "Guardián Anti-Bucles", "Historial de Ejecución")
    var antiLoopEnabled by remember { mutableStateOf(true) }
    var showCreateDialog by remember { mutableStateOf(false) }

    val timeFmt = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }

    Scaffold(
        containerColor = cs.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Automatización de Flujos", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = cs.primary)
                        Text("Triggers -> Conditions -> Actions · Guardián Anti-Bucles", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("automation_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Volver", tint = cs.primary)
                    }
                },
                actions = {
                    Surface(
                        color = InfinityOnlineGreen.copy(alpha = 0.16f),
                        shape = CircleShape,
                        border = BorderStroke(1.dp, InfinityOnlineGreen)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
                            Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(InfinityOnlineGreen))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("WorkManager", style = MaterialTheme.typography.labelSmall, color = InfinityOnlineGreen, fontWeight = FontWeight.Bold)
                        }
                    }
                    IconButton(onClick = onOpenTerminal) {
                        Icon(Icons.Rounded.Terminal, contentDescription = "Terminal", tint = cs.primary)
                    }
                    IconButton(
                        onClick = onOpenModuleSettings,
                        modifier = Modifier.testTag("module_settings_btn_automation")
                    ) {
                        Icon(Icons.Rounded.Settings, contentDescription = "Ajustes de Automatización", tint = cs.primary)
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
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(tabs.size) { index ->
                        val selected = selectedTab == index
                        Surface(
                            color = if (selected) cs.primary else tokens.cardColor,
                            shape = RoundedCornerShape(20.dp),
                            border = BorderStroke(1.dp, if (selected) cs.primary else tokens.borderColor),
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .clickable { selectedTab = index }
                                .testTag("automation_tab_$index")
                        ) {
                            Text(
                                text = tabs[index],
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                color = if (selected) cs.onPrimary else cs.onSurface,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }

            when (selectedTab) {
                0 -> {
                    item {
                        Surface(
                            color = tokens.cardColor,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, cs.primary.copy(alpha = 0.5f))
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Reglas de Automatización", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = cs.primary)
                                        Text("${rules.count { it.isEnabled }}/${rules.size} activas en Room Database", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                                    }
                                    Button(
                                        onClick = { showCreateDialog = true },
                                        colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary),
                                        modifier = Modifier.testTag("automation_create_button")
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Crear Flujo")
                                    }
                                }

                                HorizontalDivider(color = tokens.borderColor)

                                if (rules.isEmpty()) {
                                    Text("No hay reglas aún. Toca 'Crear Flujo' para agregar una rutina.", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                                } else {
                                    rules.forEach { rule ->
                                        Surface(
                                            color = cs.surface,
                                            shape = RoundedCornerShape(12.dp),
                                            border = BorderStroke(1.dp, if (rule.isEnabled) cs.primary.copy(alpha = 0.4f) else tokens.borderColor)
                                        ) {
                                            Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                                            Text(rule.targetAppName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = cs.onSurface)
                                                            Spacer(modifier = Modifier.width(8.dp))
                                                            Surface(color = cs.primary.copy(alpha = 0.16f), shape = RoundedCornerShape(6.dp)) {
                                                                Text(rule.cpuProfile, style = MaterialTheme.typography.labelSmall, color = cs.primary, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                                            }
                                                        }
                                                        Spacer(modifier = Modifier.height(4.dp))
                                                        Text("Paquete: ${rule.targetPackage}", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                                                        Text("Pausar sync: ${if (rule.pauseBackgroundSync) "Sí" else "No"} · Anti-rastreadores: ${if (rule.blockTrackers) "Sí" else "No"}", style = MaterialTheme.typography.bodySmall, color = InfinityOnlineGreen)
                                                    }
                                                    Switch(
                                                        checked = rule.isEnabled,
                                                        onCheckedChange = { onToggleRule(rule) },
                                                        colors = SwitchDefaults.colors(checkedThumbColor = cs.onPrimary, checkedTrackColor = cs.primary),
                                                        modifier = Modifier.testTag("automation_toggle_${rule.id}")
                                                    )
                                                }
                                                Spacer(modifier = Modifier.height(8.dp))
                                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    OutlinedButton(
                                                        onClick = { onRunRuleNow(rule) },
                                                        enabled = rule.isEnabled,
                                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                                        modifier = Modifier.testTag("automation_run_${rule.id}")
                                                    ) {
                                                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp), tint = cs.primary)
                                                        Spacer(modifier = Modifier.width(4.dp))
                                                        Text("Ejecutar ahora", style = MaterialTheme.typography.labelSmall, color = cs.primary)
                                                    }
                                                    Spacer(modifier = Modifier.weight(1f))
                                                    IconButton(onClick = { onDeleteRule(rule.id) }) {
                                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Eliminar", tint = cs.error)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                1 -> {
                    item {
                        Surface(
                            color = tokens.cardColor,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, cs.primary.copy(alpha = 0.5f))
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Guardián Anti-Bucles de Ejecución", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = cs.primary)
                                        Text("Limita cada regla a máximo 5 ejecuciones por minuto en StudioViewModel.", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                                    }
                                    Switch(
                                        checked = antiLoopEnabled,
                                        onCheckedChange = { antiLoopEnabled = it },
                                        colors = SwitchDefaults.colors(checkedThumbColor = cs.onPrimary, checkedTrackColor = cs.primary)
                                    )
                                }

                                HorizontalDivider(color = tokens.borderColor)

                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                    Surface(color = cs.surface, shape = RoundedCornerShape(10.dp), modifier = Modifier.weight(1f)) {
                                        Column(modifier = Modifier.padding(10.dp)) {
                                            Text("Límite Frecuencia", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                                            Text("Máx. 5 / min", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = InfinityOnlineGreen)
                                        }
                                    }
                                    Surface(color = cs.surface, shape = RoundedCornerShape(10.dp), modifier = Modifier.weight(1f)) {
                                        Column(modifier = Modifier.padding(10.dp)) {
                                            Text("Estado Guardián", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                                            Text(
                                                text = if (antiLoopEnabled) "Protegido" else "Manual",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = if (antiLoopEnabled) cs.primary else InfinityWarningAmber
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                2 -> {
                    item {
                        Surface(
                            color = tokens.cardColor,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, tokens.borderColor)
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Historial Real de Eventos (Room)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = cs.primary)
                                if (eventHistory.isEmpty()) {
                                    Text(
                                        text = "Sin ejecuciones registradas aún en esta sesión. Ejecuta un flujo para auditar eventos reales.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = cs.onSurfaceVariant
                                    )
                                } else {
                                    eventHistory.take(25).forEach { ev ->
                                        Surface(color = cs.surface, shape = RoundedCornerShape(8.dp), border = BorderStroke(1.dp, tokens.borderColor), modifier = Modifier.fillMaxWidth()) {
                                            Column(modifier = Modifier.padding(10.dp)) {
                                                Text(
                                                    text = "[${timeFmt.format(Date(ev.createdAt))}] ${ev.category} · ${ev.title}",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                                    color = cs.primary,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = ev.detail,
                                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                                                    color = cs.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        var appName by remember { mutableStateOf("App de Alto Rendimiento") }
        var pkgName by remember { mutableStateOf("com.example") }
        var profile by remember { mutableStateOf("Bestia / Turbo") }
        var pauseSync by remember { mutableStateOf(true) }
        var blockTrackers by remember { mutableStateOf(true) }

        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            containerColor = cs.surface,
            title = { Text("Nuevo Flujo de Automatización", color = cs.primary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = appName, onValueChange = { appName = it }, label = { Text("Nombre de la Regla / App") }, singleLine = true)
                    OutlinedTextField(value = pkgName, onValueChange = { pkgName = it }, label = { Text("Paquete Objetivo") }, singleLine = true)
                    Text("Perfil CPU al Iniciar:", style = MaterialTheme.typography.labelSmall, color = cs.primary)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Bestia / Turbo", "Balanceado", "Ahorro Batería").forEach { p ->
                            FilterChip(selected = profile == p, onClick = { profile = p }, label = { Text(p, style = MaterialTheme.typography.labelSmall) })
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Pausar sincronización en 2º plano", style = MaterialTheme.typography.bodySmall, color = cs.onSurface)
                        Switch(checked = pauseSync, onCheckedChange = { pauseSync = it })
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Activar bloqueo anti-rastreadores", style = MaterialTheme.typography.bodySmall, color = cs.onSurface)
                        Switch(checked = blockTrackers, onCheckedChange = { blockTrackers = it })
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (appName.isNotBlank() && pkgName.isNotBlank()) {
                            val newRule = AppAutomationRuleEntity(
                                id = UUID.randomUUID().toString(),
                                targetPackage = pkgName.trim(),
                                targetAppName = appName.trim(),
                                cpuProfile = profile,
                                pauseBackgroundSync = pauseSync,
                                blockTrackers = blockTrackers,
                                isEnabled = true,
                                createdAt = System.currentTimeMillis()
                            )
                            onSaveRule(newRule)
                            showCreateDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary)
                ) { Text("Guardar Flujo") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("Cancelar", color = cs.onSurfaceVariant) }
            }
        )
    }
}
