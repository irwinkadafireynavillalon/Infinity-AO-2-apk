package com.example.ui.screens.tools

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Laptop
import androidx.compose.material.icons.rounded.PhoneIphone
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.domain.model.ToolsCatalog
import com.example.ui.theme.LocalInfinityTokens
import com.example.ui.theme.MonoFontFamily

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ToolsDisplaysAndMultiPlatformTab(
    panicOutput: String?,
    onAnalyzePanic: (String) -> Unit,
    onRunPipeline: (String, String, List<String>, Boolean) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current
    val context = LocalContext.current
    val refreshRateHz = remember {
        runCatching {
            @Suppress("DEPRECATION")
            val wm = context.getSystemService(android.content.Context.WINDOW_SERVICE) as android.view.WindowManager
            wm.defaultDisplay.refreshRate.toInt()
        }.getOrDefault(60)
    }

    var showFullScreenDisplayTest by remember { mutableStateOf(false) }
    var fullScreenTouchMode by remember { mutableStateOf(false) }
    var panicLogInput by remember {
        mutableStateOf("panicString: ThermalMonitor / PRS0 barometer missing · Reset Counter 180s")
    }

    LazyColumn(
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            ToolsSectionCard(title = "Diagnóstico & Calibración de Pantallas y Digitalizadores", icon = Icons.Rounded.BrightnessHigh) {
                ToolsMetricTile(
                    label = "Tasa de Refresco Nativa Detectada",
                    value = "$refreshRateHz Hz · Panel OLED / AMOLED / LTPO / IPS / Mini-LED",
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            fullScreenTouchMode = false
                            showFullScreenDisplayTest = true
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary),
                        modifier = Modifier.weight(1f)
                    ) { Text("Test Píxeles / Color") }
                    OutlinedButton(
                        onClick = {
                            fullScreenTouchMode = true
                            showFullScreenDisplayTest = true
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.TouchApp, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Multi-Touch 10+ Dedos")
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = {
                            onRunPipeline(
                                "Calibración True Tone / ALS / Proximidad & Touch IC",
                                "Display EEPROM Calibrator",
                                listOf("Leer serial EEPROM de pantalla original", "Respaldar True Tone en tools_vault/display_truetone", "Recalibrar sensor ALS/proximidad y reiniciar Touch IC"),
                                false
                            )
                        }
                    ) { Text("Calibrar True Tone / ALS") }
                }
                Text(
                    text = "Guía Backlight & MIPI DSI: Verificar línea Ánodo (+16V..+28V boost), Cátodo retorno, bobina elevadora y diodo Schottky antes de reemplazar panel.",
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurfaceVariant
                )
            }
        }

        item {
            ToolsSectionCard(title = "Smart TV & TV Box (USB Rescue, Service Menu & Blink Codes)", icon = Icons.Rounded.Tv) {
                ToolsCatalog.smartTvGuides.forEach { tv ->
                    Surface(
                        color = tokens.cardColor,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, tokens.borderColor),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(10.dp)) {
                            Text(tv.platform, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = cs.primary)
                            Text(
                                text = "• USB Rescate: ${tv.usbFolderStructure} (${tv.rescueFileFormat})\n• Menú Servicio: ${tv.remoteServiceSequence}\n• Panel/LVDS: ${tv.panelSettingsNotes}\n• Códigos LED: ${tv.blinkCodesSummary}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                color = cs.onSurface
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = {
                            onRunPipeline(
                                "Preparar Paquete USB Rescate Smart TV",
                                "Smart TV USB Builder",
                                listOf("Verificar formato FAT32", "Validar estructura /LG_DTV o /update.zip", "Comprobar MD5/SHA256"),
                                false
                            )
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text("Paquete USB TV") }
                    OutlinedButton(
                        onClick = {
                            onRunPipeline(
                                "Limpieza Bloatware & Caché Android TV (ADB)",
                                "ADB Smart TV",
                                listOf("Conectar ADB USB/TCP controlado", "Limpiar caché eMMC saturada", "Deshabilitar telemetría bloatware"),
                                false
                            )
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text("ADB Android TV") }
                }
            }
        }

        item {
            ToolsSectionCard(title = "iPhone & iPad (VID 0x05AC · Parts Pairing · Panic Full Analyzer)", icon = Icons.Rounded.PhoneIphone) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = {
                            onRunPipeline(
                                "Entrar / Salir Modo Recovery iOS (0x05AC)",
                                "Apple USB Recovery",
                                listOf("Detectar VID 0x05AC", "Enviar comando exit-recovery sin borrar datos", "Verificar boot normal"),
                                false
                            )
                        }
                    ) { Text("Salir Recovery iOS") }
                    OutlinedButton(
                        onClick = {
                            onRunPipeline(
                                "Auditoría Parts Pairing (Pantalla/Batería/Cámara/Face ID)",
                                "Apple Diagnostics / Purple",
                                listOf("Leer seriales TrueDepth/Batería/Display", "Consultar ciclos y salud real de celda", "Registrar folio"),
                                false
                            )
                        }
                    ) { Text("Parts Pairing Audit") }
                    OutlinedButton(
                        onClick = {
                            onRunPipeline(
                                "Actualización .ipsw (Retain User Data)",
                                "Apple IPSW Flow",
                                listOf("Validar firma SHA256 de .ipsw", "Actualizar conservando datos del usuario", "Verificar arranque"),
                                false
                            )
                        }
                    ) { Text(".IPSW Conservar Datos") }
                }
                HorizontalDivider(color = tokens.borderColor)
                OutlinedTextField(
                    value = panicLogInput,
                    onValueChange = { panicLogInput = it },
                    label = { Text("Pegar registro Panic Full / Reset Counter (reinicios 3 min)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = { onAnalyzePanic(panicLogInput) },
                    colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary),
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Analizar Panic Full / Reinicios 3 Min") }
                if (!panicOutput.isNullOrBlank()) {
                    Text(
                        text = panicOutput,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                        color = cs.primary
                    )
                }
            }
        }

        item {
            ToolsSectionCard(title = "Tablets, Laptops/PC & Programador SPI BIOS / EEPROM", icon = Icons.Rounded.Laptop) {
                Text(
                    text = "• Tablets: Calibración baterías multicelda, perfil carga lenta y giroscopio.\n• Laptops & PC: Salud S.M.A.R.T. SSD/NVMe, reparación GPT/MBR y USB de rescate.\n• EEPROM/SPI BIOS: Lectura/escritura por adaptador USB-OTG CH341A/FTDI.",
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant
                )
                OutlinedButton(
                    onClick = {
                        onRunPipeline(
                            "Rutina Tablet / PC S.M.A.R.T. & SPI EEPROM",
                            "USB-OTG SPI / NVMe Diag",
                            listOf("Detectar adaptador USB-OTG / SPI", "Leer cabecera JEDEC / tabla GPT-MBR", "Respaldar dump BIOS en tools_vault/dumps", "Verificar SHA256"),
                            false
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Ejecutar Diagnóstico Tablets / PC / EEPROM") }
            }
        }
    }

    if (showFullScreenDisplayTest) {
        FullScreenDisplayAndTouchDialog(
            initialTouchMode = fullScreenTouchMode,
            onDismiss = { showFullScreenDisplayTest = false }
        )
    }
}

@Composable
private fun FullScreenDisplayAndTouchDialog(
    initialTouchMode: Boolean,
    onDismiss: () -> Unit
) {
    val patterns = listOf(
        "Rojo Puro (Subpíxel R)" to Color.Red,
        "Verde Puro (Subpíxel G)" to Color.Green,
        "Azul Puro (Subpíxel B)" to Color.Blue,
        "Blanco (Uniformidad / Tinte)" to Color.White,
        "Negro (Fugas de luz / OLED)" to Color.Black,
        "Gris 50% (Retención / Burn-in)" to Color(0xFF808080)
    )
    var patternIndex by remember { mutableIntStateOf(0) }
    var touchMode by remember { mutableStateOf(initialTouchMode) }
    val activeTouches = remember { mutableStateMapOf<Long, Offset>() }
    val touchTrails = remember { mutableStateMapOf<Long, List<Offset>>() }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        val (patternLabel, patternColor) = patterns[patternIndex]
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(if (touchMode) Color(0xFF0A0A0E) else patternColor)
                .then(
                    if (touchMode) {
                        Modifier.pointerInput(Unit) {
                            awaitPointerEventScope {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    event.changes.forEach { change ->
                                        val id = change.id.value
                                        if (change.pressed) {
                                            activeTouches[id] = change.position
                                            val old = touchTrails[id].orEmpty()
                                            touchTrails[id] = (old + change.position).takeLast(60)
                                        } else if (event.type == PointerEventType.Release) {
                                            activeTouches.remove(id)
                                        }
                                        change.consume()
                                    }
                                }
                            }
                        }
                    } else {
                        Modifier.clickable { patternIndex = (patternIndex + 1) % patterns.size }
                    }
                )
        ) {
            if (touchMode) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cols = 6
                    val rows = 10
                    for (c in 1 until cols) {
                        val x = size.width * c / cols
                        drawLine(Color(0xFF262634), Offset(x, 0f), Offset(x, size.height), strokeWidth = 1.5f)
                    }
                    for (r in 1 until rows) {
                        val y = size.height * r / rows
                        drawLine(Color(0xFF262634), Offset(0f, y), Offset(size.width, y), strokeWidth = 1.5f)
                    }
                    touchTrails.values.forEach { pts ->
                        for (i in 1 until pts.size) {
                            drawLine(Color(0xFFFFD400), pts[i - 1], pts[i], strokeWidth = 4f)
                        }
                    }
                    activeTouches.values.forEach { pos ->
                        drawCircle(Color(0xFF22C55E), radius = 36f, center = pos)
                    }
                }
            }

            Surface(
                color = Color(0xCC12101A),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = if (touchMode) "Multi-Touch: ${activeTouches.size} dedos activos" else "$patternLabel (Toca para cambiar)",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White
                    )
                    OutlinedButton(onClick = { touchMode = !touchMode }) {
                        Text(if (touchMode) "Modo Píxel" else "Modo Touch", color = Color(0xFFFFD400))
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Cerrar prueba", tint = Color.White)
                    }
                }
            }
        }
    }
}
