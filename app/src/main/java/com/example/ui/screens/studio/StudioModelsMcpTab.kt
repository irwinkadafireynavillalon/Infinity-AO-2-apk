package com.example.ui.screens.studio

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.InfinitySettings
import com.example.data.local.StudioProjectEntity
import com.example.domain.model.MotorCentralCatalog
import com.example.domain.model.StudioCatalog
import com.example.ui.theme.InfinityOnGold
import com.example.ui.theme.InfinityOnlineGreen
import com.example.ui.theme.LocalInfinityTokens
import com.example.ui.theme.MonoFontFamily

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudioModelsMcpTab(
    settings: InfinitySettings,
    activeProject: StudioProjectEntity?,
    mcpOutput: String,
    onSelectModel: (String) -> Unit,
    onSaveAiConfig: (Int, Int, Int, Float, Float, String, String, Int) -> Unit,
    onToggleSkill: (String) -> Unit,
    onRunMcpTool: (String, String) -> Unit,
    onGenerateUtility: (String) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current

    var contextSize by remember(settings.contextSize) { mutableIntStateOf(settings.contextSize) }
    var cpuThreads by remember(settings.cpuThreads) { mutableIntStateOf(settings.cpuThreads) }
    var topK by remember(settings.topK) { mutableIntStateOf(settings.topK) }
    var topP by remember(settings.topP) { mutableFloatStateOf(settings.topP) }
    var repeatPenalty by remember(settings.repeatPenalty) { mutableFloatStateOf(settings.repeatPenalty) }
    var hardwareDelegate by remember(settings.hardwareDelegate) { mutableStateOf(settings.hardwareDelegate) }
    var basePrompt by remember(settings.baseSystemPrompt) { mutableStateOf(settings.baseSystemPrompt) }
    var cycleHours by remember(settings.autonomousCycleHours) { mutableIntStateOf(settings.autonomousCycleHours) }

    var mcpParam by remember { mutableStateOf("") }
    var utilityInstruction by remember { mutableStateOf("") }

    val activeSkills = remember(settings.enabledSkillsCsv) {
        settings.enabledSkillsCsv.split(",").filter { it.isNotBlank() }.toSet()
    }

    LazyColumn(
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            StudioSectionCard(title = "5.1 · Modelos Locales (.gguf/.tflite/.task/.bin)") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Política estricta: solo 1 modelo cargado en RAM nativa a la vez con descarga completa al alternar.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    MotorCentralCatalog.ggufModels.forEach { spec ->
                        val active = settings.activeLocalModel == spec.fileName
                        Surface(
                            color = if (active) cs.surfaceVariant else cs.background,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, if (active) cs.primary else tokens.borderColor),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelectModel(spec.fileName) }
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(12.dp)) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(spec.fileName, style = MaterialTheme.typography.labelLarge, color = cs.primary)
                                    Text("${spec.role} · ~${spec.approxSizeMb} MB", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (active) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = "Modelo activo", tint = InfinityOnlineGreen)
                                }
                            }
                        }
                    }

                    Text("Delegado Hardware (MediaPipe / LiteRT)", style = MaterialTheme.typography.labelMedium, color = cs.onSurface)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("CPU", "GPU Delegate", "CPU + GPU", "NPU / NNAPI").forEach { del ->
                            FilterChip(selected = hardwareDelegate == del, onClick = { hardwareDelegate = del }, label = { Text(del) })
                        }
                    }

                    Text("Contexto: $contextSize tokens · Hilos CPU: $cpuThreads", style = MaterialTheme.typography.labelMedium, color = cs.onSurface)
                    Slider(value = contextSize.toFloat(), onValueChange = { contextSize = it.toInt() }, valueRange = 1024f..16384f)
                    Slider(value = cpuThreads.toFloat(), onValueChange = { cpuThreads = it.toInt() }, valueRange = 1f..8f)

                    Text("Top-K: $topK · Top-P: ${String.format("%.2f", topP)} · Repetición: ${String.format("%.2f", repeatPenalty)}", style = MaterialTheme.typography.labelMedium, color = cs.onSurface)
                    Slider(value = topK.toFloat(), onValueChange = { topK = it.toInt() }, valueRange = 10f..100f)
                    Slider(value = topP, onValueChange = { topP = it }, valueRange = 0.5f..1.0f)
                    Slider(value = repeatPenalty, onValueChange = { repeatPenalty = it }, valueRange = 1.0f..1.6f)

                    OutlinedTextField(
                        value = basePrompt,
                        onValueChange = { basePrompt = it },
                        label = { Text("System Prompt Base (En Proceso)") },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text("Ciclo Silencioso WorkManager", style = MaterialTheme.typography.labelMedium, color = cs.onSurface)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(1, 6, 12, 24).forEach { hrs ->
                            FilterChip(selected = cycleHours == hrs, onClick = { cycleHours = hrs }, label = { Text("Cada ${hrs}h") })
                        }
                    }

                    Button(
                        onClick = { onSaveAiConfig(contextSize, cpuThreads, topK, topP, repeatPenalty, hardwareDelegate, basePrompt, cycleHours) },
                        colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = InfinityOnGold),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text("Aplicar Hiperparámetros del Motor", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        item {
            StudioSectionCard(title = "5.4 · Skills Modulares & Herramientas MCP en Proceso") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Paquetes de Skills activos en proceso (sin sockets/HTTP):", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    StudioCatalog.inProcessSkills.forEach { skill ->
                        val enabled = skill.id in activeSkills
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onToggleSkill(skill.id) }
                        ) {
                            Checkbox(checked = enabled, onCheckedChange = { onToggleSkill(skill.id) })
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${skill.name} [${skill.schemaTag}]", style = MaterialTheme.typography.labelLarge, color = cs.onSurface)
                                Text(skill.description, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }

                    OutlinedTextField(
                        value = mcpParam,
                        onValueChange = { mcpParam = it },
                        label = { Text("Parámetro para herramienta MCP (ej: ViewModel o .kt)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        StudioCatalog.mcpTools.forEach { tool ->
                            OutlinedButton(
                                onClick = { onRunMcpTool(tool.id, mcpParam) },
                                border = BorderStroke(tokens.borderWidth, cs.primary),
                                modifier = Modifier.height(44.dp).testTag("mcp_btn_${tool.id}")
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = cs.primary, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(tool.name, style = MaterialTheme.typography.labelMedium, color = cs.primary)
                            }
                        }
                    }

                    Surface(
                        color = cs.background,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, tokens.borderColor),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = mcpOutput,
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                            color = cs.onSurface,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }
        }

        item {
            StudioSectionCard(title = "4.3 · Constructor de Utilidades por Instrucción") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Proyecto destino: ${activeProject?.name ?: "N/D"}. Describe un parser XML/JSON, validador o detector USB OTG:",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = utilityInstruction,
                        onValueChange = { utilityInstruction = it },
                        label = { Text("Instrucción en lenguaje natural") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            if (utilityInstruction.isNotBlank()) {
                                onGenerateUtility(utilityInstruction)
                                utilityInstruction = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = InfinityOnGold),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Construir Utilidad Kotlin en Proyecto", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
