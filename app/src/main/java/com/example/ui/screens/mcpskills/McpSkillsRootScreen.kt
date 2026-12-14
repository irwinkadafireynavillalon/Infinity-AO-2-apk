package com.example.ui.screens.mcpskills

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.orchestrator.AuditEvent
import com.example.core.orchestrator.CapabilityDescriptor
import com.example.core.orchestrator.SecurityVerdict
import com.example.core.orchestrator.TaskStatus
import com.example.data.local.AssistantSkillEntity
import com.example.data.local.ConnectionAccountEntity
import com.example.data.local.ServerConnectorEntity
import com.example.data.local.TaskContinuityEntity
import com.example.ui.theme.InfinityOnlineGreen
import com.example.ui.theme.InfinityWarningAmber
import com.example.ui.theme.LocalInfinityTokens
import com.example.ui.theme.MonoFontFamily

@Composable
fun McpSkillsRootScreen(
    skills: List<AssistantSkillEntity>,
    connectors: List<ServerConnectorEntity>,
    connectionAccounts: List<ConnectionAccountEntity>,
    orchestratorStatus: TaskStatus?,
    auditEvents: List<AuditEvent>,
    taskQueue: List<TaskContinuityEntity>,
    capabilities: List<CapabilityDescriptor>,
    onToggleSkill: (AssistantSkillEntity) -> Unit,
    onExecuteSkill: (AssistantSkillEntity) -> Unit,
    onCreateSkill: (name: String, category: String, description: String, script: String) -> Unit,
    onToggleConnector: (ServerConnectorEntity) -> Unit,
    onUpdateConnector: (ServerConnectorEntity, String, String) -> Unit,
    onOpenConnectionsCenter: () -> Unit,
    onOpenModuleSettings: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Skills Activas", "Conectores & Cuentas", "Auditoría del Bus", "Catálogo MCP")

    var editingConnector by remember { mutableStateOf<ServerConnectorEntity?>(null) }
    var showNewSkillDialog by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = Color.Transparent,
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
                    IconButton(onClick = onBack, modifier = Modifier.testTag("mcp_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.cd_back), tint = cs.primary)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "MCP Skills & Bus en Proceso",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = cs.primary
                        )
                        Text(
                            text = "${skills.count { it.isEnabled }} skills activas · ${connectionAccounts.count { it.status == "CONECTADO" }} cuentas · Sin puertos HTTP",
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onOpenConnectionsCenter, modifier = Modifier.testTag("mcp_open_connections_button")) {
                        Icon(Icons.Rounded.Link, contentDescription = "Centro de Conexiones", tint = cs.primary)
                    }
                    IconButton(onClick = onOpenModuleSettings, modifier = Modifier.testTag("module_settings_btn_mcp_skills")) {
                        Icon(Icons.Rounded.Settings, contentDescription = "Ajustes MCP Skills", tint = cs.onSurfaceVariant)
                    }
                }
                HorizontalDivider(color = tokens.borderColor)
            }
        }
    ) { innerPadding ->
        LazyColumn(
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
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
                                .testTag("mcp_tab_$index")
                        ) {
                            Text(
                                text = tabs[index],
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                color = if (selected) cs.onPrimary else cs.onSurface,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }

            when (selectedTab) {
                0 -> {
                    item {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Skills Ejecutables en Proceso", style = MaterialTheme.typography.titleSmall, color = cs.primary, fontWeight = FontWeight.Bold)
                            Button(
                                onClick = { showNewSkillDialog = true },
                                colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary),
                                modifier = Modifier.testTag("mcp_add_skill_button")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Nueva Skill")
                            }
                        }
                    }
                    items(skills, key = { it.id }) { skill ->
                        Surface(
                            color = cs.surface,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, if (skill.isEnabled) cs.primary.copy(alpha = 0.5f) else tokens.borderColor),
                            modifier = Modifier.fillMaxWidth().testTag("mcp_skill_${skill.id}")
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                    Icon(Icons.Rounded.Extension, contentDescription = null, tint = cs.primary, modifier = Modifier.size(20.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(skill.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = cs.onSurface)
                                        Text("${skill.category} · ${if (skill.isBuiltIn) "Integrada" else "Personalizada"}", style = MaterialTheme.typography.labelSmall, color = cs.primary)
                                    }
                                    Switch(
                                        checked = skill.isEnabled,
                                        onCheckedChange = { onToggleSkill(skill) },
                                        colors = SwitchDefaults.colors(checkedThumbColor = cs.onPrimary, checkedTrackColor = cs.primary)
                                    )
                                }
                                Text(skill.description, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                                OutlinedButton(
                                    onClick = { onExecuteSkill(skill) },
                                    border = BorderStroke(1.dp, cs.primary),
                                    modifier = Modifier.fillMaxWidth().testTag("mcp_run_skill_${skill.id}")
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = cs.primary, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Ejecutar Skill hacia Chat", color = cs.primary)
                                }
                            }
                        }
                    }
                }

                1 -> {
                    item {
                        Surface(
                            color = tokens.cardColor,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, cs.primary.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.padding(14.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                    Text("Centro de Conexiones Cifrado", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = cs.primary)
                                    Text(
                                        text = "${connectionAccounts.count { it.status == "CONECTADO" }} conectadas de ${connectionAccounts.size} proveedores",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = cs.onSurfaceVariant
                                    )
                                }
                                Button(
                                    onClick = onOpenConnectionsCenter,
                                    colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary)
                                ) {
                                    Text("Gestionar")
                                }
                            }
                        }
                    }
                    items(connectors, key = { it.id }) { conn ->
                        Surface(
                            color = cs.surface,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, if (conn.isEnabled) cs.primary.copy(alpha = 0.45f) else tokens.borderColor),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(conn.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = cs.onSurface)
                                        Text("${conn.category} · ${conn.statusLabel}", style = MaterialTheme.typography.labelSmall, color = if (conn.isEnabled) InfinityOnlineGreen else cs.onSurfaceVariant)
                                    }
                                    Switch(
                                        checked = conn.isEnabled,
                                        onCheckedChange = { onToggleConnector(conn) },
                                        colors = SwitchDefaults.colors(checkedThumbColor = cs.onPrimary, checkedTrackColor = cs.primary)
                                    )
                                }
                                Text(conn.mcpEndpoint, style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily), color = cs.primary)
                                Text("Skills MCP: ${conn.skillsSummary}", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                                OutlinedButton(onClick = { editingConnector = conn }) {
                                    Text("Editar endpoint / skills")
                                }
                            }
                        }
                    }
                }

                2 -> {
                    item {
                        Surface(
                            color = tokens.cardColor,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, cs.primary.copy(alpha = 0.55f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Bolt, contentDescription = null, tint = cs.primary, modifier = Modifier.size(20.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "Estado Actual del Orquestador (14 Estados)",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = cs.primary
                                    )
                                }
                                Text(
                                    text = "${orchestratorStatus?.state?.label ?: "Idle"} · ${orchestratorStatus?.detail ?: "En espera"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurface
                                )
                                LinearProgressIndicator(
                                    progress = { orchestratorStatus?.progressFraction ?: 0f },
                                    color = cs.primary,
                                    trackColor = cs.background,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                    item {
                        Text("Eventos Recientes de Auditoría (${auditEvents.size})", style = MaterialTheme.typography.titleSmall, color = cs.primary, fontWeight = FontWeight.Bold)
                    }
                    if (auditEvents.isEmpty() && taskQueue.isEmpty()) {
                        item {
                            Surface(color = cs.surface, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, tokens.borderColor), modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = "Sin eventos registrados en esta sesión todavía. Envía un mensaje o ejecuta un comando para ver la auditoría del Bus en vivo.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurfaceVariant,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }
                    } else {
                        items(auditEvents.take(20), key = { it.id }) { ev ->
                            val verdictColor = when (ev.verdict) {
                                SecurityVerdict.ALLOW -> InfinityOnlineGreen
                                SecurityVerdict.CONFIRM -> InfinityWarningAmber
                                SecurityVerdict.DENY -> cs.error
                            }
                            Surface(color = cs.surface, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, verdictColor.copy(alpha = 0.45f)), modifier = Modifier.fillMaxWidth()) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(12.dp)) {
                                    Icon(Icons.Rounded.Shield, contentDescription = null, tint = verdictColor, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${ev.moduleId} · ${ev.action} [${ev.verdict.name}]", style = MaterialTheme.typography.labelLarge, color = cs.onSurface)
                                        Text(ev.detail, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                        if (taskQueue.isNotEmpty()) {
                            item {
                                Text("Cola de Continuidad Persistente (${taskQueue.size})", style = MaterialTheme.typography.titleSmall, color = cs.primary, fontWeight = FontWeight.Bold)
                            }
                            items(taskQueue.take(15), key = { it.taskId }) { task ->
                                Surface(color = tokens.cardColor, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, tokens.borderColor), modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text("[${task.state14}] ${task.originModule} -> ${task.targetCapability}", style = MaterialTheme.typography.labelLarge, color = cs.onSurface)
                                        if (task.lastError.isNotBlank()) {
                                            Text(task.lastError, style = MaterialTheme.typography.labelSmall, color = InfinityWarningAmber)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                else -> {
                    item {
                        Text("Capacidades Declaradas del Bus Tipado (${capabilities.size})", style = MaterialTheme.typography.titleSmall, color = cs.primary, fontWeight = FontWeight.Bold)
                    }
                    items(capabilities, key = { it.id }) { cap ->
                        Surface(color = cs.surface, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, tokens.borderColor), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                    Text(cap.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = cs.onSurface)
                                    Text(
                                        text = if (cap.supportsOffline) "Offline OK" else "Requiere Red",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (cap.supportsOffline) InfinityOnlineGreen else InfinityWarningAmber
                                    )
                                }
                                Text("${cap.id} · Módulo: ${cap.moduleId}", style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily), color = cs.primary)
                                Text(cap.description, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }

    editingConnector?.let { conn ->
        var endpointDraft by remember(conn.id) { mutableStateOf(conn.mcpEndpoint) }
        var skillsDraft by remember(conn.id) { mutableStateOf(conn.skillsSummary) }
        AlertDialog(
            onDismissRequest = { editingConnector = null },
            containerColor = cs.surface,
            title = { Text("Configurar ${conn.name}", color = cs.primary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = endpointDraft, onValueChange = { endpointDraft = it }, label = { Text("Endpoint MCP en proceso") }, singleLine = true)
                    OutlinedTextField(value = skillsDraft, onValueChange = { skillsDraft = it }, label = { Text("Skills asociadas") })
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateConnector(conn, endpointDraft, skillsDraft)
                        editingConnector = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary)
                ) { Text("Guardar") }
            },
            dismissButton = {
                TextButton(onClick = { editingConnector = null }) { Text("Cancelar") }
            }
        )
    }

    if (showNewSkillDialog) {
        var sName by remember { mutableStateOf("") }
        var sCategory by remember { mutableStateOf("Automatización") }
        var sDesc by remember { mutableStateOf("") }
        var sScript by remember { mutableStateOf("status") }
        AlertDialog(
            onDismissRequest = { showNewSkillDialog = false },
            containerColor = cs.surface,
            title = { Text("Registrar Skill MCP Local", color = cs.primary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = sName, onValueChange = { sName = it }, label = { Text("Nombre de skill") }, singleLine = true)
                    OutlinedTextField(value = sCategory, onValueChange = { sCategory = it }, label = { Text("Categoría") }, singleLine = true)
                    OutlinedTextField(value = sDesc, onValueChange = { sDesc = it }, label = { Text("Descripción") })
                    OutlinedTextField(value = sScript, onValueChange = { sScript = it }, label = { Text("Acción / Script en proceso") })
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (sName.isNotBlank()) {
                            onCreateSkill(sName, sCategory, sDesc.ifBlank { "Skill MCP personalizada" }, sScript)
                            showNewSkillDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary)
                ) { Text("Crear") }
            },
            dismissButton = {
                TextButton(onClick = { showNewSkillDialog = false }) { Text("Cancelar") }
            }
        )
    }
}
