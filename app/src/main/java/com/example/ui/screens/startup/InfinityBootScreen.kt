package com.example.ui.screens.startup

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.WarningAmber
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.startup.ComponentCheckStatus
import com.example.startup.StartupBootState
import com.example.startup.StartupComponentStatus
import com.example.ui.theme.InfinityOnlineGreen
import com.example.ui.theme.InfinityWarningAmber
import com.example.ui.theme.LocalInfinityTokens
import com.example.ui.theme.MonoFontFamily
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun InfinityBootScreen(
    bootState: StartupBootState,
    notice: String?,
    onClearNotice: () -> Unit,
    onRetryVerification: () -> Unit,
    onContinueToApp: () -> Unit,
    onOpenPermissionsAudit: () -> Unit,
    onEnqueueDownload: (displayName: String, url: String, relativePath: String, sha256: String?) -> Unit,
    onRemoveDownload: (String) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current
    val snackbarHostState = remember { SnackbarHostState() }
    var showAddDownloadDialog by remember { mutableStateOf(false) }

    LaunchedEffect(notice) {
        if (!notice.isNullOrBlank()) {
            snackbarHostState.showSnackbar(notice)
            onClearNotice()
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "infinity_boot_anim")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "infinity_phase"
    )
    val glowPulse by infiniteTransition.animateFloat(
        initialValue = 0.65f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "infinity_pulse"
    )

    Scaffold(
        containerColor = cs.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            Surface(
                color = cs.surface.copy(alpha = 0.96f),
                border = BorderStroke(1.dp, tokens.borderColor),
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    OutlinedButton(
                        onClick = onRetryVerification,
                        enabled = !bootState.isRunning,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("boot_retry_button")
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Re-verificar")
                    }
                    Button(
                        onClick = onContinueToApp,
                        enabled = bootState.canContinueToApp || bootState.isCompleted,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = cs.primary,
                            contentColor = cs.onPrimary
                        ),
                        modifier = Modifier
                            .weight(1.3f)
                            .testTag("boot_continue_button")
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (bootState.isRunning) "Preparando…" else "Entrar a Infinity",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(cs.surface, cs.background, cs.surfaceVariant.copy(alpha = 0.4f))
                    )
                )
                .statusBarsPadding()
                .padding(innerPadding)
        ) {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .widthIn(max = 620.dp)
                    .align(Alignment.TopCenter)
                    .fillMaxSize()
                    .testTag("boot_screen_list")
            ) {
                item {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp, bottom = 4.dp)
                    ) {
                        // Animated ∞ Infinity emblem
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(144.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.radialGradient(
                                        colors = listOf(
                                            cs.primary.copy(alpha = 0.25f * glowPulse),
                                            Color.Transparent
                                        )
                                    )
                                )
                        ) {
                            Canvas(
                                modifier = Modifier
                                    .size(124.dp)
                                    .testTag("boot_infinity_canvas")
                            ) {
                                val cx = size.width / 2f
                                val cy = size.height / 2f
                                val a = size.width * 0.36f
                                val path = Path()
                                val steps = 120
                                for (i in 0..steps) {
                                    val t = (i.toFloat() / steps) * (2f * PI.toFloat())
                                    val denom = 1f + sin(t) * sin(t)
                                    val x = cx + (a * cos(t)) / denom
                                    val y = cy + (a * sin(t) * cos(t)) / denom
                                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                                }
                                drawPath(
                                    path = path,
                                    color = cs.primary.copy(alpha = 0.26f),
                                    style = Stroke(width = 14f, cap = StrokeCap.Round)
                                )
                                drawPath(
                                    path = path,
                                    color = cs.primary,
                                    style = Stroke(width = 6f, cap = StrokeCap.Round)
                                )

                                // Orbiting metallic pulse along the lemniscate tied to real animation
                                val denom = 1f + sin(phase) * sin(phase)
                                val px = cx + (a * cos(phase)) / denom
                                val py = cy + (a * sin(phase) * cos(phase)) / denom
                                drawCircle(
                                    color = cs.tertiary,
                                    radius = 9f,
                                    center = Offset(px, py)
                                )
                            }
                        }

                        Text(
                            text = "INFINITY",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = cs.primary,
                            letterSpacing = androidx.compose.ui.unit.TextUnit(4f, androidx.compose.ui.unit.TextUnitType.Sp)
                        )
                        Text(
                            text = "Inicialización Real del Sistema · Paso ${bootState.completedSteps}/${bootState.totalSteps}",
                            style = MaterialTheme.typography.labelMedium,
                            color = cs.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                // Real-task progress card
                item {
                    Surface(
                        color = tokens.cardColor,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(tokens.borderWidth, cs.primary.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(14.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = bootState.currentTaskTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = cs.onSurface,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("boot_current_task_label")
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = bootState.calculablePercent?.let { "$it%" } ?: "Calculando…",
                                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily),
                                    fontWeight = FontWeight.Bold,
                                    color = cs.primary,
                                    modifier = Modifier.testTag("boot_percent_label")
                                )
                            }

                            val activeDl = bootState.activeDownload
                            if (activeDl != null && activeDl.totalBytes <= 0L) {
                                LinearProgressIndicator(
                                    color = cs.primary,
                                    trackColor = cs.surfaceVariant,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(7.dp)
                                        .clip(CircleShape)
                                )
                            } else {
                                LinearProgressIndicator(
                                    progress = { bootState.progressFraction },
                                    color = cs.primary,
                                    trackColor = cs.surfaceVariant,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(7.dp)
                                        .clip(CircleShape)
                                        .testTag("boot_progress_bar")
                                )
                            }

                            if (activeDl != null) {
                                Text(
                                    text = "Descarga activa: ${activeDl.displayName} · ${activeDl.downloadedBytes / 1024} KB" +
                                        if (activeDl.totalBytes > 0L) " / ${activeDl.totalBytes / 1024} KB" else " (tamaño total desconocido)",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                    color = cs.tertiary
                                )
                            }

                            if (bootState.totalElapsedMs > 0L && bootState.isCompleted) {
                                Text(
                                    text = "Tiempo real de verificación: ${bootState.totalElapsedMs} ms · ${bootState.components.size} componentes auditados",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = cs.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Clear warnings banner when missing model, permission, or optional library
                if (bootState.warnings.isNotEmpty() || bootState.fatalError != null) {
                    item {
                        Surface(
                            color = (if (bootState.fatalError != null) cs.error else InfinityWarningAmber).copy(alpha = 0.14f),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(
                                1.dp,
                                if (bootState.fatalError != null) cs.error else InfinityWarningAmber
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(12.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = if (bootState.fatalError != null) Icons.Rounded.ErrorOutline else Icons.Rounded.WarningAmber,
                                        contentDescription = null,
                                        tint = if (bootState.fatalError != null) cs.error else InfinityWarningAmber,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = if (bootState.fatalError != null) "Incidencia detectada" else "Avisos no bloqueantes",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = cs.onSurface
                                    )
                                }
                                bootState.fatalError?.let {
                                    Text(it, style = MaterialTheme.typography.bodySmall, color = cs.error)
                                }
                                bootState.warnings.forEach { warn ->
                                    Text("• $warn", style = MaterialTheme.typography.bodySmall, color = cs.onSurface)
                                }
                                OutlinedButton(
                                    onClick = onOpenPermissionsAudit,
                                    modifier = Modifier.testTag("boot_open_permissions_button")
                                ) {
                                    Icon(Icons.Rounded.Security, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Revisar Permisos de Android")
                                }
                            }
                        }
                    }
                }

                // Component real states
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Estado Real de Componentes",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = cs.primary
                        )
                        Text(
                            text = "${bootState.components.size} comprobados",
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.onSurfaceVariant
                        )
                    }
                }

                items(bootState.components, key = { it.id }) { comp ->
                    BootComponentCard(comp = comp)
                }

                // User-authorized resumable downloads queue
                item {
                    Surface(
                        color = tokens.cardColor,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(tokens.borderWidth, tokens.borderColor),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.CloudDownload, contentDescription = null, tint = cs.primary, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "Descargas Autorizadas (${bootState.downloadQueue.size})",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = cs.primary
                                    )
                                }
                                OutlinedButton(
                                    onClick = { showAddDownloadDialog = true },
                                    modifier = Modifier.testTag("boot_add_download_button")
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Agregar")
                                }
                            }
                            if (bootState.downloadQueue.isEmpty()) {
                                Text(
                                    text = "No hay descargas configuradas. Agrega un archivo o modelo autorizado (HTTPS) con ruta destino en filesDir si deseas descargarlo con reanudación (.part) y verificación SHA-256.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurfaceVariant
                                )
                            } else {
                                bootState.downloadQueue.forEach { dl ->
                                    HorizontalDivider(color = tokens.borderColor)
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(dl.displayName, style = MaterialTheme.typography.labelLarge, color = cs.onSurface)
                                            Text(
                                                text = "${dl.status} · ${dl.targetRelativePath}" +
                                                    if (dl.downloadedBytes > 0L) " · ${dl.downloadedBytes / 1024} KB" else "",
                                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                                color = cs.onSurfaceVariant
                                            )
                                            dl.errorMessage?.let {
                                                Text(it, style = MaterialTheme.typography.labelSmall, color = cs.error)
                                            }
                                        }
                                        IconButton(onClick = { onRemoveDownload(dl.id) }) {
                                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Quitar descarga", tint = cs.error)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (bootState.downloadLogs.isNotEmpty()) {
                    item {
                        Surface(
                            color = cs.surface,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, tokens.borderColor),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                                modifier = Modifier.padding(10.dp)
                            ) {
                                Text(
                                    text = "Registro de Verificación y Descargas",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = cs.primary
                                )
                                bootState.downloadLogs.take(8).forEach { logLine ->
                                    Text(
                                        text = logLine,
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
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

    if (showAddDownloadDialog) {
        var dlName by remember { mutableStateOf("") }
        var dlUrl by remember { mutableStateOf("") }
        var dlTargetPath by remember { mutableStateOf("motor_central/ia_locales/modelos/modelo_local.gguf") }
        var dlSha by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showAddDownloadDialog = false },
            containerColor = cs.surface,
            title = { Text("Autorizar Descarga de Componente", color = cs.primary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = dlName,
                        onValueChange = { dlName = it },
                        label = { Text("Nombre legible") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = dlUrl,
                        onValueChange = { dlUrl = it },
                        label = { Text("URL HTTPS directa") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = dlTargetPath,
                        onValueChange = { dlTargetPath = it },
                        label = { Text("Ruta en filesDir") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = dlSha,
                        onValueChange = { dlSha = it },
                        label = { Text("SHA-256 esperado (opcional, 64 hex)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showAddDownloadDialog = false
                        onEnqueueDownload(dlName, dlUrl, dlTargetPath, dlSha.takeIf { it.isNotBlank() })
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary)
                ) { Text("Autorizar y Descargar") }
            },
            dismissButton = {
                TextButton(onClick = { showAddDownloadDialog = false }) { Text("Cancelar") }
            }
        )
    }
}

@Composable
private fun BootComponentCard(comp: StartupComponentStatus) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current
    val (accent, icon) = when (comp.status) {
        ComponentCheckStatus.LISTO, ComponentCheckStatus.DESCARGADO -> InfinityOnlineGreen to Icons.Rounded.CheckCircle
        ComponentCheckStatus.PARCIAL -> InfinityWarningAmber to Icons.Rounded.Info
        ComponentCheckStatus.ERROR -> cs.error to Icons.Rounded.ErrorOutline
        ComponentCheckStatus.DESCARGANDO -> cs.tertiary to Icons.Rounded.CloudDownload
        else -> cs.onSurfaceVariant to Icons.Rounded.Info
    }

    Surface(
        color = tokens.cardColor,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.4f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("boot_component_${comp.id}")
    ) {
        Row(
            verticalAlignment = Alignment.Top,
            modifier = Modifier.padding(12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = comp.status.label,
                tint = accent,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(18.dp)
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = comp.title,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = cs.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        color = accent.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.5f))
                    ) {
                        Text(
                            text = comp.status.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = accent,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = comp.detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant
                )
                comp.actionHint?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.primary
                    )
                }
            }
        }
    }
}
