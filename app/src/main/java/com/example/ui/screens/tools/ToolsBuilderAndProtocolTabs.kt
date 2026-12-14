package com.example.ui.screens.tools

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.WorkshopToolEntity
import com.example.data.local.WorkshopVaultItemEntity
import com.example.domain.model.ToolsCatalog
import com.example.ui.theme.InfinityErrorRed
import com.example.ui.theme.InfinityOnlineGreen
import com.example.ui.theme.InfinityWarningAmber
import com.example.ui.theme.LocalInfinityTokens
import com.example.ui.theme.MonoFontFamily

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ToolsEngineAndBuilderTab(
    tools: List<WorkshopToolEntity>,
    hasVerifiedCriticalBackup: Boolean,
    onRunToolEntity: (WorkshopToolEntity) -> Unit,
    onCreateCustomTool: (String, String, String, List<String>) -> Unit,
    onConvertPackageUri: (Uri) -> Unit,
    onToggleFavorite: (WorkshopToolEntity) -> Unit,
    onDeleteTool: (String) -> Unit,
    onCreateCriticalBackupNow: (String) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current
    var newName by remember { mutableStateOf("") }
    var newChipset by remember { mutableStateOf("MediaTek BROM / VCOM") }
    var newProblem by remember { mutableStateOf("") }
    val selectedBlocks = remember {
        mutableStateListOf(
            "Detectar VID/PID USB",
            "Leer Info y Anti-Rollback",
            "Respaldar EFS/NVRAM/Persist",
            "Aplicar Bypass / Flasheo",
            "Verificar Hash CRC32/SHA256",
            "Reiniciar a Sistema"
        )
    }

    val packagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) onConvertPackageUri(uri) }

    LazyColumn(
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            ToolsSectionCard(
                title = "Guardián Preventivo de Particiones Críticas",
                icon = Icons.Rounded.Shield,
                accent = if (hasVerifiedCriticalBackup) InfinityOnlineGreen else InfinityWarningAmber
            ) {
                Text(
                    text = if (hasVerifiedCriticalBackup) {
                        "Respaldo verificado activo en Bóveda (EFS / NVRAM / Persist). Operaciones avanzadas habilitadas."
                    } else {
                        "BLOQUEO ACTIVO: Las operaciones destructivas (Format All / borrado completo) están bloqueadas hasta generar respaldo verificado de EFS/NVRAM/Persist."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurface
                )
                Button(
                    onClick = { onCreateCriticalBackupNow(newChipset) },
                    colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Respaldar EFS / NVRAM / Persist Ahora")
                }
            }
        }

        item {
            ToolsSectionCard(title = "Creador Dinámico Infinity (Custom Tool & Pipeline Builder)", icon = Icons.Rounded.AutoFixHigh) {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text("Nombre de la nueva herramienta Infinity") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = newChipset,
                    onValueChange = { newChipset = it },
                    label = { Text("Chipset / Plataforma (Qualcomm, MTK, Odin, Apple, TV)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = newProblem,
                    onValueChange = { newProblem = it },
                    label = { Text("Describe el problema (ej. Quitar bootloop sin borrar datos en MTK)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Pipeline de Bloques Encadenados:", style = MaterialTheme.typography.labelMedium, color = cs.primary)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ToolsCatalog.pipelineBlockTemplates.forEach { block ->
                        val active = selectedBlocks.contains(block)
                        FilterChip(
                            selected = active,
                            onClick = { if (active) selectedBlocks.remove(block) else selectedBlocks.add(block) },
                            label = { Text(block, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            onCreateCustomTool(newName, newChipset, newProblem.ifBlank { "Rutina técnica personalizada" }, selectedBlocks.toList())
                            newName = ""
                            newProblem = ""
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary),
                        modifier = Modifier.weight(1f).testTag("create_custom_tool_button")
                    ) {
                        Icon(Icons.Rounded.Build, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Crear Herramienta")
                    }
                    OutlinedButton(
                        onClick = { packagePicker.launch(arrayOf("*/*")) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("scatter / xml")
                    }
                }
            }
        }

        item {
            Text(
                text = "Herramientas Infinity Pre-Integradas y Creadas (${tools.size})",
                style = MaterialTheme.typography.titleMedium,
                color = cs.primary
            )
        }

        items(tools, key = { it.id }) { tool ->
            Surface(
                color = tokens.cardColor,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, if (tool.isFavorite) cs.primary else tokens.borderColor),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(tool.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = cs.primary)
                            Text("${tool.chipset} · ${tool.targetCategory}", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                        }
                        IconButton(onClick = { onToggleFavorite(tool) }) {
                            Icon(
                                imageVector = if (tool.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                contentDescription = "Favorito",
                                tint = cs.primary
                            )
                        }
                        if (!tool.isPrebuilt) {
                            IconButton(onClick = { onDeleteTool(tool.id) }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Eliminar", tint = InfinityErrorRed)
                            }
                        }
                    }
                    Text(tool.problemDescription, style = MaterialTheme.typography.bodySmall, color = cs.onSurface)
                    Button(
                        onClick = { onRunToolEntity(tool) },
                        colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Ejecutar en Proceso")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ToolsProtocolsAndFlashingTab(
    vaultItems: List<WorkshopVaultItemEntity>,
    hasVerifiedCriticalBackup: Boolean,
    onRunPipeline: (String, String, List<String>, Boolean) -> Unit,
    onImportLoaderToVault: (Uri, String, String) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    var excludeRfPartitions by remember { mutableStateOf(true) }
    var mtkWriteMode by remember { mutableStateOf("Download Only") }
    var samsungKeepData by remember { mutableStateOf(true) }
    var patchBootImg by remember { mutableStateOf(false) }
    var showFormatAllConfirm by remember { mutableStateOf(false) }

    val loaderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) onImportLoaderToVault(uri, "firehose", "Loader Firehose/DA") }

    val loadersCount = vaultItems.count { it.folderCategory == "firehose" || it.folderCategory == "da_loaders" || it.folderCategory == "scatter_xml" }

    LazyColumn(
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            ToolsSectionCard(title = "Matriz de Reinicio y Conmutación de Modos", icon = Icons.Rounded.RestartAlt) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ToolsCatalog.rebootMatrixCommands.forEach { (label, cmd) ->
                        OutlinedButton(
                            onClick = {
                                onRunPipeline(
                                    label,
                                    "RebootMatrix",
                                    listOf("Validar enlace USB OTG / ADB", "Emitir comando '$cmd'", "Esperar re-enumeración VID/PID"),
                                    false
                                )
                            }
                        ) {
                            Text(label, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }

        item {
            ToolsSectionCard(title = "Gestor de Loaders Firehose (.mbn/.elf) & MTK DA", icon = Icons.Rounded.UploadFile) {
                Text(
                    text = "Loaders / Scatter / XML registrados en Bóveda: $loadersCount",
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
                    color = cs.primary
                )
                OutlinedButton(
                    onClick = { loaderPicker.launch(arrayOf("*/*")) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Importar Firehose (.mbn/.elf) o MTK DA (.bin/.auth)")
                }
            }
        }

        item {
            ToolsSectionCard(title = "Flasheo Qualcomm EDL (Modo 9008)", icon = Icons.Rounded.FlashOn) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("Excluir modemst1/2, fsg, persist (Proteger IMEI)", style = MaterialTheme.typography.bodySmall, color = cs.onSurface, modifier = Modifier.weight(1f))
                    Switch(checked = excludeRfPartitions, onCheckedChange = { excludeRfPartitions = it })
                }
                Button(
                    onClick = {
                        onRunPipeline(
                            "Flasheo Qualcomm EDL 9008",
                            "Qualcomm Sahara/Firehose",
                            listOf(
                                "Handshake Sahara (0x05C6:0x9008)",
                                "Cargar Programmer Firehose",
                                "Leer tabla GPT e interpretar rawprogram0.xml / patch0.xml",
                                if (excludeRfPartitions) "Excluir modemst1, modemst2, fsg, persist" else "Escritura completa XML",
                                "Verificar Hash SHA256"
                            ),
                            !excludeRfPartitions
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Ejecutar Secuencia Sahara + Firehose")
                }
            }
        }

        item {
            ToolsSectionCard(title = "Flasheo MediaTek BROM / Preloader (VCOM)", icon = Icons.Rounded.FlashOn) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Download Only", "Firmware Upgrade", "Format All + Download").forEach { mode ->
                        FilterChip(
                            selected = mtkWriteMode == mode,
                            onClick = { mtkWriteMode = mode },
                            label = { Text(mode, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                Button(
                    onClick = {
                        if (mtkWriteMode == "Format All + Download") {
                            showFormatAllConfirm = true
                        } else {
                            onRunPipeline(
                                "Flasheo MTK ($mtkWriteMode)",
                                "MediaTek BROM/VCOM",
                                listOf("Detectar 0x0E8D:0x0003", "Cargar MTK_AllInOne_DA.bin + scatter.txt", "Ejecutar $mtkWriteMode protegiendo NVRAM", "Verificar SHA256"),
                                false
                            )
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Flashear MediaTek ($mtkWriteMode)")
                }
            }
        }

        item {
            ToolsSectionCard(title = "Samsung Odin (4/5 Archivos), FastbootD & Extractores", icon = Icons.Rounded.FlashOn) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("Usar HOME_CSC (Conservar datos y apps)", style = MaterialTheme.typography.bodySmall, color = cs.onSurface, modifier = Modifier.weight(1f))
                    Switch(checked = samsungKeepData, onCheckedChange = { samsungKeepData = it })
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("Parchear boot.img / init_boot.img al vuelo", style = MaterialTheme.typography.bodySmall, color = cs.onSurface, modifier = Modifier.weight(1f))
                    Switch(checked = patchBootImg, onCheckedChange = { patchBootImg = it })
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Button(
                        onClick = {
                            onRunPipeline(
                                "Odin Nativo (BL/AP/CP/${if (samsungKeepData) "HOME_CSC" else "CSC"})",
                                "Samsung Download Mode",
                                listOf("Validar SW REV Binary Bit Anti-Downgrade", "Verificar MD5/SHA256 BL+AP+CP", if (patchBootImg) "Parchear boot/init_boot" else "Escribir bloques tar.md5", "Reiniciar a Sistema"),
                                !samsungKeepData
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary)
                    ) { Text("Odin 4/5 Archivos") }
                    OutlinedButton(
                        onClick = {
                            onRunPipeline(
                                "FastbootD & flash_aosp_gsi.sh",
                                "FastbootD",
                                listOf("Entrar a FastbootD", "Escribir boot, init_boot, dtbo, vbmeta", "Flashear super dinámico", "Verificar CRC32"),
                                false
                            )
                        }
                    ) { Text("FastbootD / GSI") }
                    OutlinedButton(
                        onClick = {
                            onRunPipeline(
                                "Extractor .pac / .ozip / .ofp / payload.bin / super.img",
                                "Firmware Unpacker",
                                listOf("Leer cabecera binaria", "Descomprimir sparse/payload en tools_vault/firmwares", "Calcular MD5/SHA256 de particiones"),
                                false
                            )
                        }
                    ) { Text("Extraer .pac/.ozip/payload") }
                }
            }
        }
    }

    if (showFormatAllConfirm) {
        AlertDialog(
            onDismissRequest = { showFormatAllConfirm = false },
            containerColor = cs.surface,
            title = { Text("Doble Confirmación: Format All + Download", color = InfinityErrorRed) },
            text = {
                Text(
                    if (hasVerifiedCriticalBackup) {
                        "Respaldo NVRAM/Proinfo detectado. ¿Confirmas ejecutar Format All + Download en MediaTek?"
                    } else {
                        "ADVERTENCIA: No tienes un respaldo verificado de NVRAM/NVDATA/Proinfo en Bóveda. El Guardián bloqueará la operación hasta respaldar."
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showFormatAllConfirm = false
                        onRunPipeline(
                            "MTK Format All + Download",
                            "MediaTek BROM",
                            listOf("Verificar respaldo NVRAM", "Formatear bloques GPT", "Escribir DA + scatter completo", "Restaurar nvram/proinfo"),
                            true
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = InfinityErrorRed, contentColor = cs.onError)
                ) { Text("Confirmar") }
            },
            dismissButton = {
                TextButton(onClick = { showFormatAllConfirm = false }) { Text("Cancelar") }
            }
        )
    }
}
