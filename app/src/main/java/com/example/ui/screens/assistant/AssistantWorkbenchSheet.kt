package com.example.ui.screens.assistant

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.AssistantMemoryEntity
import com.example.data.local.AssistantRuleEntity
import com.example.data.local.AssistantSkillEntity
import com.example.data.local.InfinitySettings
import com.example.data.local.RagDocumentEntity
import com.example.data.local.RmeeRecordEntity
import com.example.data.rag.RagSearchHit
import com.example.domain.model.AssistantSpecialtyProfile
import com.example.domain.model.OnDeviceModelEntry
import com.example.ui.theme.InfinityOnlineGreen
import com.example.ui.theme.InfinityWarningAmber
import com.example.ui.theme.LocalInfinityTokens
import com.example.ui.theme.MonoFontFamily

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AssistantWorkbenchSheet(
    settings: InfinitySettings,
    memories: List<AssistantMemoryEntity>,
    rules: List<AssistantRuleEntity>,
    skills: List<AssistantSkillEntity>,
    onDeviceModels: List<OnDeviceModelEntry>,
    ragDocuments: List<RagDocumentEntity> = emptyList(),
    rmeeRecords: List<RmeeRecordEntity> = emptyList(),
    ragSearchHits: List<RagSearchHit> = emptyList(),
    onDismiss: () -> Unit,
    onSelectProfile: (String) -> Unit,
    onUpsertRule: (String?, String, String, Boolean, Boolean) -> Unit,
    onDeleteRule: (String) -> Unit,
    onUpsertMemory: (String?, String, String, String, Boolean) -> Unit,
    onDeleteMemory: (String) -> Unit,
    onIngestRagNote: (String, String, Boolean) -> Unit = { _, _, _ -> },
    onDeleteRagDocument: (String) -> Unit = {},
    onSearchRag: (String) -> Unit = {},
    onRefreshRmee: () -> Unit = {},
    onUpsertSkill: (String?, String, String, String, String, Boolean, Boolean) -> Unit,
    onDeleteSkill: (String) -> Unit,
    onExecuteSkill: (AssistantSkillEntity) -> Unit,
    onImportModel: (Uri) -> Unit,
    onSelectModel: (OnDeviceModelEntry) -> Unit,
    onDeleteModel: (OnDeviceModelEntry) -> Unit,
    onUpdateInference: (Int, Int, Int, Float, Float, String, String) -> Unit,
    onUpdateAssistantPrefs: (String?, Boolean?, Float?, Boolean?) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Perfiles", "Memoria", "RAG & RMEE", "Skills MCP", "Modelos IA", "Voz & HUD")
    val modelPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onImportModel(uri)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = cs.surface,
        contentColor = cs.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.86f)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
        ) {
            Text(
                text = "Workbench del Asistente Infinity",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = cs.primary
            )
            Text(
                text = "Perfiles, memoria persistente, guardia de reglas, Skills MCP en proceso y modelos locales",
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))

            ScrollableTabRow(
                selectedTabIndex = selectedTab,
                containerColor = tokens.cardColor,
                contentColor = cs.primary,
                edgePadding = 4.dp
            ) {
                tabs.forEachIndexed { idx, label ->
                    Tab(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        text = { Text(label, style = MaterialTheme.typography.labelLarge) }
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))

            when (selectedTab) {
                0 -> ProfilesAndRulesTab(
                    activeProfileId = settings.assistantProfileId,
                    rules = rules,
                    onSelectProfile = onSelectProfile,
                    onUpsertRule = onUpsertRule,
                    onDeleteRule = onDeleteRule
                )
                1 -> MemoryTab(
                    memories = memories,
                    onUpsertMemory = onUpsertMemory,
                    onDeleteMemory = onDeleteMemory
                )
                2 -> RagAndRmeeTab(
                    ragDocuments = ragDocuments,
                    rmeeRecords = rmeeRecords,
                    ragSearchHits = ragSearchHits,
                    onIngestRagNote = onIngestRagNote,
                    onDeleteRagDocument = onDeleteRagDocument,
                    onSearchRag = onSearchRag,
                    onRefreshRmee = onRefreshRmee
                )
                3 -> SkillsTab(
                    skills = skills,
                    onUpsertSkill = onUpsertSkill,
                    onDeleteSkill = onDeleteSkill,
                    onExecuteSkill = {
                        onExecuteSkill(it)
                        onDismiss()
                    }
                )
                4 -> ModelsAndParamsTab(
                    settings = settings,
                    models = onDeviceModels,
                    onPickModel = { modelPicker.launch(arrayOf("*/*")) },
                    onSelectModel = onSelectModel,
                    onDeleteModel = onDeleteModel,
                    onUpdateInference = onUpdateInference
                )
                5 -> VoiceAndBubbleTab(
                    settings = settings,
                    onUpdateAssistantPrefs = onUpdateAssistantPrefs
                )
            }
        }
    }
}

@Composable
private fun ProfilesAndRulesTab(
    activeProfileId: String,
    rules: List<AssistantRuleEntity>,
    onSelectProfile: (String) -> Unit,
    onUpsertRule: (String?, String, String, Boolean, Boolean) -> Unit,
    onDeleteRule: (String) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current
    var newRuleTitle by remember { mutableStateOf("") }
    var newRuleText by remember { mutableStateOf("") }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            Text("Perfiles de Especialidad", style = MaterialTheme.typography.titleSmall, color = cs.primary)
        }
        items(AssistantSpecialtyProfile.entries, key = { it.id }) { profile ->
            val selected = profile.id == activeProfileId
            Surface(
                color = if (selected) tokens.cardColor else cs.surface,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, if (selected) cs.primary else tokens.borderColor),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelectProfile(profile.id) }
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text(profile.label, style = MaterialTheme.typography.labelLarge, color = if (selected) cs.primary else cs.onSurface, fontWeight = FontWeight.Bold)
                        if (selected) Text("ACTIVO", style = MaterialTheme.typography.labelSmall, color = InfinityOnlineGreen)
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(profile.systemPrompt, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                }
            }
        }

        item {
            HorizontalDivider(color = tokens.borderColor, modifier = Modifier.padding(vertical = 4.dp))
            Text("Guardia de Reglas de Seguridad", style = MaterialTheme.typography.titleSmall, color = cs.primary)
        }
        items(rules, key = { it.id }) { rule ->
            Surface(
                color = tokens.cardColor,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, tokens.borderColor),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(10.dp)) {
                    Icon(Icons.Rounded.Shield, contentDescription = null, tint = cs.primary, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(rule.title, style = MaterialTheme.typography.labelLarge, color = cs.onSurface)
                        Text(rule.ruleText, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                        Text(if (rule.requiresConfirmation) "Requiere confirmación interactiva" else "Regla pasiva", style = MaterialTheme.typography.labelSmall, color = cs.primary)
                    }
                    Switch(
                        checked = rule.isEnabled,
                        onCheckedChange = { onUpsertRule(rule.id, rule.title, rule.ruleText, rule.requiresConfirmation, it) }
                    )
                    IconButton(onClick = { onDeleteRule(rule.id) }) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Eliminar regla", tint = cs.onSurfaceVariant)
                    }
                }
            }
        }
        item {
            OutlinedTextField(value = newRuleTitle, onValueChange = { newRuleTitle = it }, label = { Text("Título de nueva regla") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(value = newRuleText, onValueChange = { newRuleText = it }, label = { Text("Descripción / restricción") }, modifier = Modifier.fillMaxWidth())
            Spacer(modifier = Modifier.height(6.dp))
            Button(
                onClick = {
                    if (newRuleTitle.isNotBlank() && newRuleText.isNotBlank()) {
                        onUpsertRule(null, newRuleTitle, newRuleText, true, true)
                        newRuleTitle = ""; newRuleText = ""
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Agregar regla al Guardián")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MemoryTab(
    memories: List<AssistantMemoryEntity>,
    onUpsertMemory: (String?, String, String, String, Boolean) -> Unit,
    onDeleteMemory: (String) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current
    var category by remember { mutableStateOf("Proyecto") }
    var title by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }
    val categories = listOf("Preferencia", "Proyecto", "Dispositivo", "Seguridad")

    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            Text("Nueva memoria a largo plazo", style = MaterialTheme.typography.titleSmall, color = cs.primary)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                categories.forEach { cat ->
                    FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat) })
                }
            }
            OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Título corto") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(value = content, onValueChange = { content = it }, label = { Text("Contenido recordado por Infinity") }, modifier = Modifier.fillMaxWidth())
            Spacer(modifier = Modifier.height(6.dp))
            Button(
                onClick = {
                    if (title.isNotBlank() && content.isNotBlank()) {
                        onUpsertMemory(null, category, title, content, true)
                        title = ""; content = ""
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Guardar y anclar memoria")
            }
        }
        items(memories, key = { it.id }) { mem ->
            Surface(
                color = tokens.cardColor,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, if (mem.isPinned) cs.primary else tokens.borderColor),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(10.dp)) {
                    Icon(Icons.Rounded.Psychology, contentDescription = null, tint = cs.primary, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${mem.title} · [${mem.category}]", style = MaterialTheme.typography.labelLarge, color = cs.onSurface)
                        Text(mem.content, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                    }
                    IconButton(onClick = { onUpsertMemory(mem.id, mem.category, mem.title, mem.content, !mem.isPinned) }) {
                        Icon(Icons.Rounded.PushPin, contentDescription = "Anclar memoria", tint = if (mem.isPinned) cs.primary else cs.onSurfaceVariant)
                    }
                    IconButton(onClick = { onDeleteMemory(mem.id) }) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Eliminar memoria", tint = cs.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun SkillsTab(
    skills: List<AssistantSkillEntity>,
    onUpsertSkill: (String?, String, String, String, String, Boolean, Boolean) -> Unit,
    onDeleteSkill: (String) -> Unit,
    onExecuteSkill: (AssistantSkillEntity) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current
    var name by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Personalizada") }
    var desc by remember { mutableStateOf("") }
    var payload by remember { mutableStateOf("{\"mcp\":\"custom.task\"}") }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
        items(skills, key = { it.id }) { skill ->
            Surface(
                color = tokens.cardColor,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, tokens.borderColor),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Extension, contentDescription = null, tint = cs.primary, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(skill.name, style = MaterialTheme.typography.labelLarge, color = cs.onSurface)
                            Text("${skill.category} · ${if (skill.isBuiltIn) "Integrada" else "Personalizada"}", style = MaterialTheme.typography.labelSmall, color = cs.primary)
                        }
                        Switch(checked = skill.isEnabled, onCheckedChange = { onUpsertSkill(skill.id, skill.name, skill.category, skill.description, skill.scriptOrJson, it, skill.isBuiltIn) })
                    }
                    Text(skill.description, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onExecuteSkill(skill) },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary)
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Ejecutar", style = MaterialTheme.typography.labelMedium)
                        }
                        if (!skill.isBuiltIn) {
                            OutlinedButton(onClick = { onDeleteSkill(skill.id) }, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)) {
                                Text("Eliminar", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }
        }
        item {
            HorizontalDivider(color = tokens.borderColor)
            Text("Crear Skill MCP Local (.json / .sh)", style = MaterialTheme.typography.titleSmall, color = cs.primary)
            OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nombre de skill") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Descripción") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(value = payload, onValueChange = { payload = it }, label = { Text("Definición JSON / Script") }, modifier = Modifier.fillMaxWidth())
            Spacer(modifier = Modifier.height(6.dp))
            Button(
                onClick = {
                    if (name.isNotBlank()) {
                        onUpsertSkill(null, name, category, desc.ifBlank { "Skill definida por el usuario" }, payload, true, false)
                        name = ""; desc = ""
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Registrar Skill MCP")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ModelsAndParamsTab(
    settings: InfinitySettings,
    models: List<OnDeviceModelEntry>,
    onPickModel: () -> Unit,
    onSelectModel: (OnDeviceModelEntry) -> Unit,
    onDeleteModel: (OnDeviceModelEntry) -> Unit,
    onUpdateInference: (Int, Int, Int, Float, Float, String, String) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current
    var delegate by remember(settings.hardwareDelegate) { mutableStateOf(settings.hardwareDelegate) }
    var threads by remember(settings.cpuThreads) { mutableFloatStateOf(settings.cpuThreads.toFloat()) }
    var ctx by remember(settings.contextSize) { mutableFloatStateOf(settings.contextSize.toFloat()) }
    var topK by remember(settings.topK) { mutableFloatStateOf(settings.topK.toFloat()) }
    var topP by remember(settings.topP) { mutableFloatStateOf(settings.topP) }
    var repeatPen by remember(settings.repeatPenalty) { mutableFloatStateOf(settings.repeatPenalty) }
    var sysPrompt by remember(settings.baseSystemPrompt) { mutableStateOf(settings.baseSystemPrompt) }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            OutlinedButton(
                onClick = onPickModel,
                modifier = Modifier.fillMaxWidth().testTag("workbench_import_model_btn")
            ) {
                Icon(Icons.Rounded.UploadFile, contentDescription = null, tint = cs.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Importar modelo (.gguf, .task, .tflite, .litertlm, .bin)")
            }
        }
        if (models.isEmpty()) {
            item {
                Surface(color = tokens.cardColor, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, tokens.borderColor)) {
                    Text(
                        text = "No hay binarios de modelo importados en motor_central/ia_locales/modelos/. Importa un archivo local para verificar SHA-256 y estimar consumo RAM.",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        } else {
            items(models, key = { it.absolutePath }) { model ->
                Surface(
                    color = tokens.cardColor,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, if (model.isLoadedInRam) cs.primary else tokens.borderColor),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Memory, contentDescription = null, tint = cs.primary, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(model.fileName, style = MaterialTheme.typography.labelLarge, color = cs.onSurface)
                                Text("${model.format.runtimeLabel} · ${model.sizeBytes / (1024 * 1024)} MB · ~${model.estimatedRamMb} MB RAM · ~${"%.1f".format(model.estimatedTokPerSec)} tok/s", style = MaterialTheme.typography.labelSmall, color = cs.primary)
                            }
                            IconButton(onClick = { onDeleteModel(model) }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Borrar modelo", tint = cs.onSurfaceVariant)
                            }
                        }
                        Text("SHA-256: ${model.sha256.take(24)}…", style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily), color = cs.onSurfaceVariant)
                        Text(model.runtimeReadyNote, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                        Spacer(modifier = Modifier.height(6.dp))
                        Button(
                            onClick = { onSelectModel(model) },
                            colors = ButtonDefaults.buttonColors(containerColor = if (model.isLoadedInRam) InfinityOnlineGreen else cs.primary, contentColor = cs.onPrimary),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(if (model.isLoadedInRam) "Activo en RAM (1 modelo)" else "Cargar y purgar RAM previa")
                        }
                    }
                }
            }
        }
        item {
            HorizontalDivider(color = tokens.borderColor)
            Text("Hiperparámetros y Delegado Hardware", style = MaterialTheme.typography.titleSmall, color = cs.primary)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("CPU", "CPU + GPU", "NPU / NNAPI").forEach { d ->
                    FilterChip(selected = delegate == d, onClick = { delegate = d }, label = { Text(d) })
                }
            }
            Text("Hilos CPU: ${threads.toInt()} · Ventana Contexto: ${ctx.toInt()}", style = MaterialTheme.typography.labelMedium)
            Slider(value = threads, onValueChange = { threads = it }, valueRange = 1f..8f, steps = 6)
            Slider(value = ctx, onValueChange = { ctx = it }, valueRange = 512f..8192f, steps = 14)
            Text("Top-K: ${topK.toInt()} · Top-P: ${"%.2f".format(topP)} · Repeat Penalty: ${"%.2f".format(repeatPen)}", style = MaterialTheme.typography.labelMedium)
            Slider(value = topK, onValueChange = { topK = it }, valueRange = 1f..100f)
            Slider(value = topP, onValueChange = { topP = it }, valueRange = 0.1f..1.0f)
            Slider(value = repeatPen, onValueChange = { repeatPen = it }, valueRange = 1.0f..1.5f)
            OutlinedTextField(value = sysPrompt, onValueChange = { sysPrompt = it }, label = { Text("System Prompt personalizado") }, modifier = Modifier.fillMaxWidth())
            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = { onUpdateInference(ctx.toInt(), threads.toInt(), topK.toInt(), topP, repeatPen, delegate, sysPrompt) },
                colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Aplicar hiperparámetros")
            }
        }
    }
}

@Composable
private fun VoiceAndBubbleTab(
    settings: InfinitySettings,
    onUpdateAssistantPrefs: (String?, Boolean?, Float?, Boolean?) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current
    var opacity by remember(settings.assistantBubbleOpacity) { mutableFloatStateOf(settings.assistantBubbleOpacity) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(bottom = 24.dp)) {
        Surface(color = tokens.cardColor, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, tokens.borderColor)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                Icon(Icons.Rounded.RecordVoiceOver, contentDescription = null, tint = cs.primary)
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Modo Manos Libres", style = MaterialTheme.typography.labelLarge, color = cs.onSurface)
                    Text("Lee respuestas automáticamente por TTS y relanza dictado por turno", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                }
                Switch(checked = settings.assistantHandsFree, onCheckedChange = { onUpdateAssistantPrefs(null, it, null, null) })
            }
        }
        Surface(color = tokens.cardColor, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, tokens.borderColor)) {
            Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                Text("Burbuja Flotante Infinity · Opacidad ${(opacity * 100).toInt()}%", style = MaterialTheme.typography.labelLarge, color = cs.primary)
                Slider(
                    value = opacity,
                    onValueChange = { opacity = it },
                    onValueChangeFinished = { onUpdateAssistantPrefs(null, null, opacity, null) },
                    valueRange = 0.45f..1.0f
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("Ajuste magnético a bordes", style = MaterialTheme.typography.bodyMedium, color = cs.onSurface)
                    Switch(checked = settings.assistantBubbleMagneticSnap, onCheckedChange = { onUpdateAssistantPrefs(null, null, null, it) })
                }
            }
        }
    }
}

@Composable
private fun RagAndRmeeTab(
    ragDocuments: List<RagDocumentEntity>,
    rmeeRecords: List<RmeeRecordEntity>,
    ragSearchHits: List<RagSearchHit>,
    onIngestRagNote: (String, String, Boolean) -> Unit,
    onDeleteRagDocument: (String) -> Unit,
    onSearchRag: (String) -> Unit,
    onRefreshRmee: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current
    var searchQuery by remember { mutableStateOf("") }
    var docTitle by remember { mutableStateOf("") }
    var docContent by remember { mutableStateOf("") }
    var isProtectedDoc by remember { mutableStateOf(true) }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 24.dp),
        modifier = Modifier.testTag("rag_rmee_tab_list")
    ) {
        item {
            Text("Biblioteca RAG Offline (Nivel 3)", style = MaterialTheme.typography.titleSmall, color = cs.primary, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(
                value = searchQuery,
                onValueChange = {
                    searchQuery = it
                    onSearchRag(it)
                },
                label = { Text("Buscar conocimiento local sin red...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = cs.primary) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("rag_search_input")
            )
        }

        if (ragSearchHits.isNotEmpty()) {
            item {
                Text("Resultados locales (${ragSearchHits.size})", style = MaterialTheme.typography.labelLarge, color = InfinityOnlineGreen)
            }
            items(ragSearchHits, key = { "hit_${it.document.id}" }) { hit ->
                Surface(
                    color = tokens.cardColor,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, InfinityOnlineGreen.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("${hit.document.title} (score ${"%.1f".format(hit.score)})", style = MaterialTheme.typography.labelLarge, color = cs.primary)
                        Text(hit.document.contentChunk, style = MaterialTheme.typography.bodySmall, color = cs.onSurface)
                        Text(hit.formattedCitation, style = MaterialTheme.typography.labelSmall, color = InfinityOnlineGreen)
                    }
                }
            }
        }

        item {
            HorizontalDivider(color = tokens.borderColor)
            Text("Indexar nuevo fragmento en RAG", style = MaterialTheme.typography.titleSmall, color = cs.primary)
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(
                value = docTitle,
                onValueChange = { docTitle = it },
                label = { Text("Título del documento") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("rag_ingest_title")
            )
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(
                value = docContent,
                onValueChange = { docContent = it },
                label = { Text("Contenido técnico / memoria") },
                modifier = Modifier.fillMaxWidth().testTag("rag_ingest_content")
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Text("Proteger contra borrado (Nivel 3)", style = MaterialTheme.typography.bodySmall, color = cs.onSurface)
                Switch(checked = isProtectedDoc, onCheckedChange = { isProtectedDoc = it })
            }
            Button(
                onClick = {
                    if (docTitle.isNotBlank() && docContent.isNotBlank()) {
                        onIngestRagNote(docTitle.trim(), docContent.trim(), isProtectedDoc)
                        docTitle = ""
                        docContent = ""
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary),
                modifier = Modifier.fillMaxWidth().testTag("rag_ingest_submit")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Indexar en Biblioteca RAG")
            }
        }

        item {
            Text(
                text = "Fragmentos guardados (${ragDocuments.size} · ${ragDocuments.count { it.isProtectedMemory }} protegidos)",
                style = MaterialTheme.typography.labelLarge,
                color = cs.primary
            )
        }
        items(ragDocuments, key = { it.id }) { doc ->
            Surface(
                color = tokens.cardColor,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, if (doc.isProtectedMemory) cs.primary.copy(alpha = 0.55f) else tokens.borderColor),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(10.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = if (doc.isProtectedMemory) InfinityOnlineGreen else cs.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(doc.title, style = MaterialTheme.typography.labelLarge, color = cs.onSurface)
                        Text("${doc.sourceCitation} · ${doc.sizeBytes} B", style = MaterialTheme.typography.labelSmall, color = cs.primary)
                        Text(
                            text = if (doc.isProtectedMemory) "Protegido (Regla de No Eliminación)" else "Temporal (eliminable)",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (doc.isProtectedMemory) InfinityOnlineGreen else cs.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = { onDeleteRagDocument(doc.id) },
                        modifier = Modifier.testTag("rag_delete_${doc.id}")
                    ) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Intentar eliminar fragmento", tint = cs.onSurfaceVariant)
                    }
                }
            }
        }

        item {
            HorizontalDivider(color = tokens.borderColor, modifier = Modifier.padding(vertical = 4.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Registro RMEE Verificable (${rmeeRecords.size})", style = MaterialTheme.typography.titleSmall, color = cs.primary, fontWeight = FontWeight.Bold)
                    Text("Estados reales sin afirmaciones falsas", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                }
                IconButton(onClick = onRefreshRmee, modifier = Modifier.testTag("rmee_refresh_btn")) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Actualizar RMEE", tint = cs.primary)
                }
            }
        }

        items(rmeeRecords, key = { it.componentId }) { rec ->
            val badgeColor = when {
                rec.ready -> InfinityOnlineGreen
                rec.configured || rec.installed -> InfinityWarningAmber
                else -> cs.onSurfaceVariant
            }
            Surface(
                color = cs.surface,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("${rec.componentId} (${rec.moduleId})", style = MaterialTheme.typography.labelLarge, color = cs.onSurface, modifier = Modifier.weight(1f))
                        Text(
                            text = if (rec.ready) "READY" else rec.componentType.uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                            color = badgeColor
                        )
                    }
                    Text(
                        text = "installed=${rec.installed} · configured=${rec.configured} · tested=${rec.tested} · ram=${rec.loadedInRam} · ready=${rec.ready}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                        color = cs.primary
                    )
                    if (rec.verificationNote.isNotBlank()) {
                        Text(rec.verificationNote, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

