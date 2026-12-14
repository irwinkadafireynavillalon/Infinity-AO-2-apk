package com.example.ui.screens.studio

import android.content.Intent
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.InfinitySettings
import com.example.data.local.StudioProjectEntity
import com.example.data.studio.PackagedBuildArtifact
import com.example.domain.model.BuildStageState
import com.example.domain.model.HardwareTelemetry
import com.example.domain.model.StageStatus
import com.example.ui.theme.InfinityOnGold
import com.example.ui.theme.InfinityOnlineGreen
import com.example.ui.theme.InfinityWarningAmber
import com.example.ui.theme.LocalInfinityTokens
import com.example.ui.theme.MonoFontFamily
import java.io.File

@Composable
fun StudioBuildTab(
    activeProject: StudioProjectEntity?,
    stages: List<BuildStageState>,
    lastArtifact: PackagedBuildArtifact?,
    getShareableUri: (String) -> Uri,
    onRunPipeline: () -> Unit
) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current

    val safApkExporter = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/vnd.android.package-archive")
    ) { uri ->
        val art = lastArtifact ?: return@rememberLauncherForActivityResult
        if (uri != null) {
            runCatching {
                val bytes = File(art.apkPath).readBytes()
                context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
            }
        }
    }

    val safAabExporter = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        val art = lastArtifact ?: return@rememberLauncherForActivityResult
        if (uri != null) {
            runCatching {
                val bytes = File(art.aabPath).readBytes()
                context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
            }
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            StudioSectionCard(title = "2.1 · Compilación Nativa On-Device (APK & AAB)") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Cadena local en proceso: generación de tabla R/AAPT2, bytecode Kotlin/Java -> D8/R8 classes.dex, zipalign y firma local.",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurface
                    )
                    Text(
                        "Proyecto destino: ${activeProject?.name ?: "N/D"} (${activeProject?.packageId ?: "-"})",
                        style = MaterialTheme.typography.labelMedium,
                        color = cs.primary
                    )
                    Button(
                        onClick = onRunPipeline,
                        colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = InfinityOnGold),
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("studio_run_build_button")
                    ) {
                        Icon(Icons.Rounded.Build, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Ejecutar Pipeline Completo (APK + AAB)", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        item {
            StudioSectionCard(title = "Pipeline de 7 Etapas en Proceso") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    stages.forEach { st ->
                        val icon = when (st.status) {
                            StageStatus.PASSED -> Icons.Rounded.CheckCircle
                            StageStatus.RUNNING -> Icons.Rounded.HourglassTop
                            else -> Icons.Rounded.Build
                        }
                        val tint = when (st.status) {
                            StageStatus.PASSED -> InfinityOnlineGreen
                            StageStatus.RUNNING -> cs.primary
                            StageStatus.WARNING -> InfinityWarningAmber
                            StageStatus.PENDING -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        Surface(
                            color = cs.background,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, tokens.borderColor),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(10.dp)
                            ) {
                                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(st.title, style = MaterialTheme.typography.labelLarge, color = cs.onSurface)
                                    if (st.detail.isNotBlank()) {
                                        Text("${st.detail} (${st.durationMs} ms)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (lastArtifact != null) {
            item {
                StudioSectionCard(title = "Contenedores .APK y .AAB Generados + SHA-256") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("APK: ${lastArtifact.apkFileName} (${lastArtifact.apkSizeBytes / 1024} KB)", style = MaterialTheme.typography.titleSmall, color = cs.primary, fontWeight = FontWeight.Bold)
                        Text("AAB: ${lastArtifact.aabFileName} (${lastArtifact.aabSizeBytes / 1024} KB)", style = MaterialTheme.typography.bodySmall, color = cs.onSurface)
                        Text("SHA-256: ${lastArtifact.sha256}", style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = if (lastArtifact.checklistPassed) "Integridad estructural: 100% APROBADO" else "Integridad: Faltan archivos base",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (lastArtifact.checklistPassed) InfinityOnlineGreen else InfinityWarningAmber
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = { safApkExporter.launch(lastArtifact.apkFileName) },
                                colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = InfinityOnGold),
                                modifier = Modifier.weight(1f).height(46.dp)
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Export .APK", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = { safAabExporter.launch(lastArtifact.aabFileName) },
                                border = BorderStroke(tokens.borderWidth, cs.primary),
                                modifier = Modifier.weight(1f).height(46.dp)
                            ) {
                                Text("Export .AAB", color = cs.primary)
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = {
                                    runCatching {
                                        val contentUri = getShareableUri(lastArtifact.apkPath)
                                        val openIntent = Intent(Intent.ACTION_VIEW).apply {
                                            setDataAndType(contentUri, "application/vnd.android.package-archive")
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                                        }
                                        context.startActivity(openIntent)
                                    }
                                },
                                border = BorderStroke(tokens.borderWidth, InfinityOnlineGreen),
                                modifier = Modifier.weight(1f).height(46.dp)
                            ) {
                                Icon(Icons.Rounded.InstallMobile, contentDescription = null, tint = InfinityOnlineGreen, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Abrir con Instalador Android", color = InfinityOnlineGreen)
                            }
                            OutlinedButton(
                                onClick = {
                                    val share = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(
                                            Intent.EXTRA_TEXT,
                                            "Infinity Studio Build\nAPK: ${lastArtifact.apkFileName}\nAAB: ${lastArtifact.aabFileName}\nSHA-256: ${lastArtifact.sha256}"
                                        )
                                    }
                                    context.startActivity(Intent.createChooser(share, "Compartir reporte de compilación"))
                                },
                                border = BorderStroke(tokens.borderWidth, tokens.borderColor),
                                modifier = Modifier.height(46.dp)
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = "Compartir reporte", tint = cs.primary)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudioHardwareTab(
    settings: InfinitySettings,
    telemetry: HardwareTelemetry?,
    onRefresh: () -> Unit,
    onStabilize: () -> Unit,
    onUpdatePrefs: (
        largeHeap: Boolean?,
        l1Cache: Boolean?,
        oomShield: Boolean?,
        zramQuotaMb: Int?,
        studioQuotaMb: Int?,
        iconQuotaMb: Int?,
        gpuBackend: String?,
        npuDelegate: Boolean?,
        qualityScale: Float?,
        sharpnessScale: Float?,
        contrastEdges: Boolean?,
        textureCompaction: Boolean?,
        cpuProfile: String?,
        miniHud: Boolean?,
        whitelistCsv: String?
    ) -> Unit,
    onExportTxt: (Uri) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current
    var whitelistDraft by remember(settings.processWhitelistCsv) { mutableStateOf(settings.processWhitelistCsv) }

    val txtExporter = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri -> if (uri != null) onExportTxt(uri) }

    LazyColumn(
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            StudioSectionCard(title = "3.2 · Telemetría RAM, ZRAM y Caché L1/L2 en Vivo") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Memory, contentDescription = null, tint = cs.primary)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Estado Real de Memoria & Térmica", style = MaterialTheme.typography.titleSmall, color = cs.onSurface)
                        }
                        IconButton(onClick = onRefresh) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Actualizar telemetría", tint = cs.primary)
                        }
                    }

                    if (telemetry != null) {
                        Text("RAM Física: ${telemetry.availRamMb} MB libre / ${telemetry.totalRamMb} MB total", style = MaterialTheme.typography.bodySmall, color = cs.onSurface)
                        Text("ZRAM / Swap: ${telemetry.zramFreeMb} MB libre / ${telemetry.zramTotalMb} MB total", style = MaterialTheme.typography.bodySmall, color = cs.onSurface)
                        Text("ART Heap: ${telemetry.artHeapUsedMb} MB / ${telemetry.artHeapMaxMb} MB · Native C/C++: ${telemetry.nativeHeapMb} MB", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("Caché L2 Disco: ${telemetry.l2DiskCacheKb} KB · CodeCache JIT: ${telemetry.codeCacheKb} KB", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("Disco Libre: ${telemetry.freeStorageMb} MB · Workspace: ${telemetry.workspaceSizeKb} KB", style = MaterialTheme.typography.labelSmall, color = InfinityOnlineGreen)
                        Text("CPU: ${telemetry.cpuCores} núcleos · Térmica: ${telemetry.thermalCelsius} · IA: ${telemetry.activeModelName}", style = MaterialTheme.typography.labelSmall, color = cs.primary)
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp).fillMaxWidth()) {
                        Button(
                            onClick = onStabilize,
                            colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = InfinityOnGold),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Icon(Icons.Rounded.CleaningServices, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Purgar y Reconstruir Cachés", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = { txtExporter.launch("telemetria_infinity.txt") },
                            border = BorderStroke(tokens.borderWidth, cs.primary),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text("Exportar .TXT", color = cs.primary)
                        }
                    }
                }
            }
        }

        item {
            StudioSectionCard(title = "3.1 & 3.3 · Memoria Multinivel & Optimización Visual") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    HwSwitchRow("Modo LargeHeap para Compilaciones", settings.largeHeapMode) {
                        onUpdatePrefs(it, null, null, null, null, null, null, null, null, null, null, null, null, null, null)
                    }
                    HwSwitchRow("Caché L1 de AST en RAM", settings.l1RamCacheEnabled) {
                        onUpdatePrefs(null, it, null, null, null, null, null, null, null, null, null, null, null, null, null)
                    }
                    HwSwitchRow("Escudo Anti-Fugas OOM (Auto-GC)", settings.oomShieldEnabled) {
                        onUpdatePrefs(null, null, it, null, null, null, null, null, null, null, null, null, null, null, null)
                    }
                    HwSwitchRow("Realce de Contraste y Bordes", settings.contrastBoostEdges) {
                        onUpdatePrefs(null, null, null, null, null, null, null, null, null, null, it, null, null, null, null)
                    }
                    HwSwitchRow("Compactación de Buffers de Textura (Gama Baja)", settings.textureCompaction) {
                        onUpdatePrefs(null, null, null, null, null, null, null, null, null, null, null, it, null, null, null)
                    }

                    Text("Cuota ZRAM: ${settings.zramQuotaMb} MB · Nitidez Adaptativa: ${String.format("%.2f", settings.sharpnessScale)}x", style = MaterialTheme.typography.labelMedium, color = cs.onSurface)
                    Slider(
                        value = settings.zramQuotaMb.toFloat(),
                        onValueChange = { onUpdatePrefs(null, null, null, it.toInt(), null, null, null, null, null, null, null, null, null, null, null) },
                        valueRange = 128f..2048f
                    )
                    Slider(
                        value = settings.sharpnessScale,
                        onValueChange = { onUpdatePrefs(null, null, null, null, null, null, null, null, null, it, null, null, null, null, null) },
                        valueRange = 0.7f..1.3f
                    )
                }
            }
        }

        item {
            StudioSectionCard(title = "3.4 · GPU, NPU, Modo Bestia / Turbo y Mini-HUD") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Backend Gráfico de Renderizado", style = MaterialTheme.typography.labelMedium, color = cs.onSurface)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Vulkan", "OpenGL ES 3.2").forEach { gpu ->
                            FilterChip(
                                selected = settings.gpuBackend == gpu,
                                onClick = { onUpdatePrefs(null, null, null, null, null, null, gpu, null, null, null, null, null, null, null, null) },
                                label = { Text(gpu) }
                            )
                        }
                    }
                    HwSwitchRow("Delegado Hardware NPU/NNAPI para Inferencia", settings.npuDelegateEnabled) {
                        onUpdatePrefs(null, null, null, null, null, null, null, it, null, null, null, null, null, null, null)
                    }
                    Text("Perfil Energético y Prioridad CPU", style = MaterialTheme.typography.labelMedium, color = cs.onSurface)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Ahorro", "Balanceado", "Bestia / Turbo").forEach { prof ->
                            FilterChip(
                                selected = settings.cpuProfile == prof,
                                onClick = { onUpdatePrefs(null, null, null, null, null, null, null, null, null, null, null, null, prof, null, null) },
                                label = { Text(prof) }
                            )
                        }
                    }
                    HwSwitchRow("Mini-HUD Flotante (Telemetría en Pantalla)", settings.miniHudEnabled) {
                        onUpdatePrefs(null, null, null, null, null, null, null, null, null, null, null, null, null, it, null)
                    }
                    OutlinedTextField(
                        value = whitelistDraft,
                        onValueChange = { whitelistDraft = it },
                        label = { Text("Lista Blanca de Procesos (CSV)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(
                        onClick = { onUpdatePrefs(null, null, null, null, null, null, null, null, null, null, null, null, null, null, whitelistDraft) },
                        border = BorderStroke(tokens.borderWidth, cs.primary),
                        modifier = Modifier.fillMaxWidth().height(46.dp)
                    ) {
                        Text("Guardar Lista Blanca", color = cs.primary)
                    }
                }
            }
        }
    }
}

@Composable
private fun HwSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = cs.onSurface, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedThumbColor = InfinityOnGold, checkedTrackColor = cs.primary)
        )
    }
}
