package com.example.ui.screens.tools

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.rounded.BuildCircle
import androidx.compose.material.icons.rounded.CellTower
import androidx.compose.material.icons.rounded.Hardware
import androidx.compose.material.icons.rounded.Loop
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SdStorage
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.DeviceProfileSnapshot
import com.example.domain.model.NandHealthReport
import com.example.domain.model.RfBasebandReport
import com.example.domain.model.ToolsCatalog
import com.example.domain.model.UsbOtgDeviceSummary
import com.example.ui.theme.InfinityErrorRed
import com.example.ui.theme.InfinityOnlineGreen
import com.example.ui.theme.InfinityWarningAmber
import com.example.ui.theme.LocalInfinityTokens
import com.example.ui.theme.MonoFontFamily

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ToolsDesbrickAndBootloopTab(
    usbDevices: List<UsbOtgDeviceSummary>,
    onRunPipeline: (String, String, List<String>, Boolean) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current
    var selectedGuide by remember { mutableStateOf(ToolsCatalog.testPointGuides.first()) }
    var activeBootSlot by remember { mutableStateOf("_a") }
    var bootloopLogSample by remember { mutableStateOf("last_kmsg / pstore: dm-verity corruption en slot $activeBootSlot o caché corrupta") }

    val detectedBrickLevel = when {
        usbDevices.any { it.classifiedServiceMode.contains("9008") || it.classifiedServiceMode.contains("BROM") || it.classifiedServiceMode.contains("COM 1.0") } ->
            "HARD-BRICK (Dead-Boot detectado vía puerto de emergencia USB)"
        usbDevices.any { it.classifiedServiceMode.contains("Fastboot") || it.classifiedServiceMode.contains("Odin") || it.classifiedServiceMode.contains("Recovery") } ->
            "SOFT-BRICK (Equipo entra en Fastboot/Download/Recovery)"
        else -> "Esperando USB OTG (o usa el protocolo escalonado local)"
    }

    LazyColumn(
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            ToolsSectionCard(title = "Diagnóstico Automático de Brick & Rescate Dead-Boot", icon = Icons.Rounded.Hardware) {
                ToolsMetricTile("Clasificación Actual", detectedBrickLevel, modifier = Modifier.fillMaxWidth())
                Text(
                    text = "• Soft-Brick: enciende en logo/Recovery/Fastboot/Download.\n• Hard-Brick (Dead-Boot): pantalla negra; detectado como 9008 / BROM / SPD / COM 1.0.\n• Fallo NAND: errores I/O o bloqueo Read-Only.",
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            onRunPipeline(
                                "Reconstrucción GPT & unbrick_recovery.sh",
                                "Dead-Boot Rescue",
                                listOf("Validar PrimaryGPT y BackupGPT", "Escribir preloader/xbl/xbl_config/sbl1/tz/rpm/aboot", "Restaurar acceso Fastboot/Odin", "Verificar SHA256"),
                                false
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary),
                        modifier = Modifier.weight(1f)
                    ) { Text("Reconstruir GPT + Boot") }
                }
            }
        }

        item {
            ToolsSectionCard(title = "Visor Offline: Test Points & Pinout ISP Directo", icon = Icons.Rounded.Memory) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ToolsCatalog.testPointGuides.forEach { guide ->
                        FilterChip(
                            selected = selectedGuide.id == guide.id,
                            onClick = { selectedGuide = guide },
                            label = { Text(guide.brandModel, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                Text(
                    text = "${selectedGuide.chipset} -> ${selectedGuide.targetMode}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = cs.primary
                )
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(155.dp)
                ) {
                    // PCB base outline
                    drawRoundRect(
                        color = Color(0xFF10281E),
                        topLeft = Offset(12f, 8f),
                        size = Size(size.width - 24f, size.height - 16f),
                        cornerRadius = CornerRadius(18f, 18f)
                    )
                    drawRoundRect(
                        color = Color(0xFF2D6A4F),
                        topLeft = Offset(12f, 8f),
                        size = Size(size.width - 24f, size.height - 16f),
                        cornerRadius = CornerRadius(18f, 18f),
                        style = Stroke(width = 3f)
                    )
                    // SoC IC block
                    drawRect(
                        color = Color(0xFF1E1E24),
                        topLeft = Offset(size.width * 0.16f, size.height * 0.24f),
                        size = Size(size.width * 0.16f, size.height * 0.36f)
                    )
                    // NAND / eMMC IC block
                    drawRect(
                        color = Color(0xFF262630),
                        topLeft = Offset(size.width * 0.72f, size.height * 0.22f),
                        size = Size(size.width * 0.16f, size.height * 0.32f)
                    )
                    // Test Points + jumper highlight
                    val pA = Offset(size.width * selectedGuide.padAX, size.height * selectedGuide.padAY)
                    val pB = Offset(size.width * selectedGuide.padBX, size.height * selectedGuide.padBY)
                    drawLine(color = Color(0xFFFFD400), start = pA, end = pB, strokeWidth = 5f)
                    drawCircle(color = Color(0xFFFF4D4F), radius = 12f, center = pA)
                    drawCircle(color = Color(0xFFFFD400), radius = 12f, center = pB)
                }
                Text(
                    text = "Instrucciones TP: ${selectedGuide.shortInstructions}\n${selectedGuide.ispPinoutNotes}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                    color = cs.onSurface
                )
            }
        }

        item {
            ToolsSectionCard(title = "Escáner Bootloop & Protocolo Escalonado (Preserva Datos)", icon = Icons.Rounded.Loop) {
                OutlinedTextField(
                    value = bootloopLogSample,
                    onValueChange = { bootloopLogSample = it },
                    label = { Text("Registro last_kmsg / pstore / ramoops / Recovery Log") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                val causeText = when {
                    bootloopLogSample.contains("dm-verity", true) || bootloopLogSample.contains("vbmeta", true) ->
                        "Causa raíz: Error criptográfico AVB / dm-verity (Red/Orange State). Recomendado Nivel 4 o parche vbmeta."
                    bootloopLogSample.contains("slot", true) || bootloopLogSample.contains("ota", true) ->
                        "Causa raíz: Actualización OTA incompleta en ranura activa. Recomendado Nivel 1 (Conmutar Slot A/B)."
                    else -> "Causa raíz probable: Caché/metadata o módulo SystemUI conflictivo. Iniciar por Nivel 2/3."
                }
                Text(causeText, style = MaterialTheme.typography.labelMedium, color = InfinityWarningAmber)
                HorizontalDivider(color = tokens.borderColor)
                ToolsCatalog.bootloopLevels.forEach { (level, title, desc) ->
                    Surface(
                        color = tokens.cardColor,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, if (level == 5) InfinityErrorRed.copy(alpha = 0.6f) else tokens.borderColor),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(10.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = if (level == 5) InfinityErrorRed else cs.primary)
                                Text(desc, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            OutlinedButton(
                                onClick = {
                                    if (level == 1) activeBootSlot = if (activeBootSlot == "_a") "_b" else "_a"
                                    onRunPipeline(
                                        title,
                                        "Bootloop Protocol L$level",
                                        listOf("Analizar pstore/ramoops", title, if (level < 5) "Verificar integridad userdata intacta" else "Verificar respaldo EFS/NVRAM antes de format"),
                                        level == 5
                                    )
                                }
                            ) { Text("Aplicar") }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ToolsPartitionsAndRfTab(
    profile: DeviceProfileSnapshot?,
    nandHealth: NandHealthReport?,
    rfReport: RfBasebandReport?,
    onRefreshNandAndRf: () -> Unit,
    onCreateCriticalBackupNow: (String) -> Unit,
    onRunPipeline: (String, String, List<String>, Boolean) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    var hexStartSector by remember { mutableStateOf("0x00004000") }
    var hexSectorCount by remember { mutableStateOf("0x00000800") }
    var selectedPartition by remember { mutableStateOf("persist") }

    LazyColumn(
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            ToolsSectionCard(title = "Read Info Unificado & Guardián Anti-Rollback (ARB)", icon = Icons.Rounded.BuildCircle) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    ToolsMetricTile("Modelo / Marca", "${profile?.brand ?: "-"} ${profile?.commercialModel ?: "-"}", modifier = Modifier.weight(1f))
                    ToolsMetricTile("ARB / Binary", "Índice ARB ${rfReport?.antiRollbackIndex ?: 1} (Protegido)", accent = InfinityOnlineGreen, modifier = Modifier.weight(1f))
                }
                Text(
                    text = "Bootloader / AVB / Knox: ${rfReport?.knoxOrBootState ?: profile?.bootloaderStatus ?: "Verificando..."}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                    color = cs.onSurface
                )
                Button(
                    onClick = onRefreshNandAndRf,
                    colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Ejecutar Read Info + NAND + Baseband")
                }
            }
        }

        item {
            ToolsSectionCard(title = "Diagnóstico Salud Física NAND (UFS / eMMC)", icon = Icons.Rounded.SdStorage) {
                if (nandHealth != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        ToolsMetricTile("Controlador", nandHealth.controllerType, modifier = Modifier.weight(1f))
                        ToolsMetricTile("Acceso Escritura", nandHealth.writeAccessStatus, accent = InfinityOnlineGreen, modifier = Modifier.weight(1f))
                    }
                    Text(
                        text = "• Life Time Est A: ${nandHealth.lifeTimeEstA}\n• Life Time Est B: ${nandHealth.lifeTimeEstB}\n• Bloques Reservados: ${nandHealth.reservedBlocksPercent}% | Bad Blocks: ${nandHealth.badBlocksDetected}\n• ${nandHealth.diagnosisSummary}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                        color = cs.onSurface
                    )
                }
            }
        }

        item {
            ToolsSectionCard(title = "Señal RF, Baseband, IMEI, QCN / NVRAM & Persist", icon = Icons.Rounded.CellTower) {
                if (rfReport != null) {
                    Text(
                        text = "• Baseband: ${rfReport.basebandVersion}\n• IMEI / Módem: ${rfReport.imeiSlot1Status}\n• Cert Status: ${rfReport.certStatus} | Carrier: ${rfReport.carrierLockState}\n• Sensores Persist: ${rfReport.persistSensorsStatus}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                        color = cs.onSurface
                    )
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Button(
                        onClick = { onCreateCriticalBackupNow("Qualcomm / MTK / Samsung RF") },
                        colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary)
                    ) { Text("Backup QCN / EFS / NVRAM") }
                    OutlinedButton(
                        onClick = {
                            onRunPipeline(
                                "Reparar Partición Persist (Sensores/Wi-Fi/Huella)",
                                "Persist Calibrator",
                                listOf("Respaldar persist actual", "Verificar calibración sensores/WLAN MAC", "Restaurar estructura persist"),
                                false
                            )
                        }
                    ) { Text("Reparar Persist") }
                    OutlinedButton(
                        onClick = {
                            onRunPipeline(
                                "Restaurar Calibración .qcn / NVRAM",
                                "Qualcomm Diag / MTK Meta",
                                listOf("Validar archivo .qcn/NVRAM en tools_vault/qcn_efs", "Escribir calibración RF 4G/5G y MAC BT/Wi-Fi", "Reiniciar módem"),
                                false
                            )
                        }
                    ) { Text("Restaurar .QCN / NVRAM") }
                }
            }
        }

        item {
            ToolsSectionCard(title = "Gestión Granular de Particiones & Seguridad Autorizada", icon = Icons.Rounded.Security) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("persist", "frp", "vbmeta", "efs", "nvram", "modemst1", "proinfo").forEach { part ->
                        FilterChip(
                            selected = selectedPartition == part,
                            onClick = { selectedPartition = part },
                            label = { Text(part, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(value = hexStartSector, onValueChange = { hexStartSector = it }, label = { Text("Start Sector Hex") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = hexSectorCount, onValueChange = { hexSectorCount = it }, label = { Text("Sector Count Hex") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = {
                            onRunPipeline(
                                "Dump Bit-a-Bit '$selectedPartition' (backup_partitions.sh)",
                                "Partition Dumper",
                                listOf("Leer GPT rango $hexStartSector + $hexSectorCount", "Guardar dump en tools_vault/dumps", "Calcular MD5/SHA256"),
                                false
                            )
                        }
                    ) { Text("Dump '$selectedPartition'") }
                    OutlinedButton(
                        onClick = {
                            onRunPipeline(
                                "Parche vbmeta (--disable-verity --disable-verification)",
                                "AVB Header Patcher",
                                listOf("Leer cabecera AVB2.0 en vbmeta", "Aplicar flags de verificación controlada", "Verificar hash"),
                                false
                            )
                        }
                    ) { Text("Parche vbmeta AVB") }
                    OutlinedButton(
                        onClick = {
                            onRunPipeline(
                                "Auditoría SLA/DAA, KG/MDM & FRP Autorizado",
                                "Authorized Workshop Security",
                                listOf("Leer estado KG/MDM/Mi/Huawei/FRP", "Validar token de servicio autorizado", "Limpiar rango $hexStartSector ($hexSectorCount)"),
                                true
                            )
                        }
                    ) { Text("Servicio Autorizado FRP/KG") }
                }
            }
        }
    }
}
