package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.DeviceDiagnostics
import com.example.data.local.InfinitySettings
import com.example.domain.model.MotorCentralCatalog
import com.example.ui.TerminalEntry
import com.example.ui.theme.InfinityOnlineGreen
import com.example.ui.theme.LocalInfinityTokens
import com.example.ui.theme.MonoFontFamily

@Composable
private fun ModuleTopBar(
    title: String,
    subtitle: String,
    trailingActions: @Composable RowScope.() -> Unit = {},
    onBack: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(cs.surface)
            .statusBarsPadding()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp)
                .padding(horizontal = 8.dp)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("module_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.cd_back),
                    tint = cs.primary
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = cs.primary
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = cs.onSurfaceVariant
                )
            }
            trailingActions()
        }
        HorizontalDivider(color = tokens.borderColor)
    }
}

@Composable
fun ToolsWorkshopScreen(
    settings: InfinitySettings,
    diagnostics: DeviceDiagnostics?,
    onSelectLocalModel: (String) -> Unit,
    onImportGguf: (Uri) -> Unit,
    onRefreshDiagnostics: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current
    val modelPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onImportGguf(uri)
    }

    Scaffold(
        containerColor = cs.background,
        topBar = {
            ModuleTopBar(
                title = "Tools (Taller) · Modelos & RAM",
                subtitle = "Un modelo GGUF cargado a la vez en filesDir",
                onBack = onBack
            )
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
                Surface(
                    color = cs.surface,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, cs.primary.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Memory, contentDescription = null, tint = cs.primary)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Telemetría Real del Dispositivo", style = MaterialTheme.typography.titleMedium, color = cs.primary)
                            }
                            IconButton(onClick = onRefreshDiagnostics) {
                                Icon(Icons.Rounded.Refresh, contentDescription = "Actualizar diagnóstico", tint = cs.primary)
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        if (diagnostics != null) {
                            Text(
                                text = "RAM disponible: ${diagnostics.availableRamMb} MB / ${diagnostics.totalRamMb} MB",
                                style = MaterialTheme.typography.bodyMedium,
                                color = cs.onSurface
                            )
                            Text(
                                text = "Almacenamiento libre: ${diagnostics.freeStorageMb} MB · Carpetas motor_central/: ${diagnostics.motorCentralDirsCount}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = cs.onSurfaceVariant
                            )
                            Text(
                                text = "Archivos .gguf importados en filesDir: ${diagnostics.installedGgufFiles.size}",
                                style = MaterialTheme.typography.labelMedium,
                                color = InfinityOnlineGreen,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = { modelPicker.launch(arrayOf("*/*")) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = cs.primary,
                                contentColor = cs.onPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("tools_import_gguf_button")
                        ) {
                            Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Importar archivo .gguf a filesDir", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            item {
                Text(
                    text = "Catálogo de modelos fundacionales (.gguf)",
                    style = MaterialTheme.typography.titleMedium,
                    color = cs.onBackground
                )
            }

            items(MotorCentralCatalog.ggufModels, key = { it.fileName }) { spec ->
                val isSelected = settings.activeLocalModel == spec.fileName
                Surface(
                    color = if (isSelected) tokens.cardColor else cs.surface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, if (isSelected) cs.primary else tokens.borderColor),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onSelectLocalModel(spec.fileName) }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = spec.fileName,
                                style = MaterialTheme.typography.labelLarge,
                                color = cs.primary
                            )
                            Text(
                                text = spec.role,
                                style = MaterialTheme.typography.bodyMedium,
                                color = cs.onSurface
                            )
                            Text(
                                text = "${spec.folderPath} · ~${spec.approxSizeMb} MB" +
                                    (spec.companionFile?.let { " + $it" } ?: ""),
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.onSurfaceVariant
                            )
                        }
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Modelo activo",
                                tint = InfinityOnlineGreen
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LocalTerminalScreen(
    entries: List<TerminalEntry>,
    onRunCommand: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current
    var commandInput by remember { mutableStateOf("") }

    Scaffold(
        containerColor = cs.background,
        topBar = {
            ModuleTopBar(
                title = "Terminal local",
                subtitle = "Ejecutor seguro en proceso · Cero puertos ni localhost",
                onBack = onBack
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .navigationBarsPadding()
                .padding(12.dp)
        ) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(bottom = 8.dp)
            ) {
                items(listOf("help", "status", "tree", "models", "ls", "clear")) { quick ->
                    Surface(
                        color = tokens.cardColor,
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, cs.primary.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable { onRunCommand(quick) }
                    ) {
                        Text(
                            text = quick,
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.primary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }
                }
            }

            Surface(
                color = cs.surface,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, tokens.borderColor),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                LazyColumn(
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(entries, key = { it.id }) { entry ->
                        Column {
                            Text(
                                text = "$ ${entry.command}",
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.primary
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = entry.output,
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.onSurface
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = commandInput,
                    onValueChange = { commandInput = it },
                    placeholder = { Text("Comando permitido (ej: help, tree, status)") },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = MonoFontFamily,
                        color = cs.onSurface
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("terminal_command_input")
                )
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = {
                        onRunCommand(commandInput)
                        commandInput = ""
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = cs.primary,
                        contentColor = cs.onPrimary
                    ),
                    modifier = Modifier.testTag("terminal_run_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Ejecutar")
                }
            }
        }
    }
}

