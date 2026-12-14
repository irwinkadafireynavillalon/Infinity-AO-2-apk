package com.example.ui.screens.tools

import android.content.Intent
import android.provider.Settings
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
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.DeviceProfileSnapshot
import com.example.domain.model.ElectricalUsbTelemetry
import com.example.domain.model.UsbOtgDeviceSummary
import com.example.domain.model.UsbTtechPhase
import com.example.domain.model.UsbTtechSessionState
import com.example.domain.model.WorkshopDeviceCategory
import com.example.domain.model.WorkshopTargetMode
import com.example.ui.theme.InfinityErrorRed
import com.example.ui.theme.InfinityOnlineGreen
import com.example.ui.theme.InfinityWarningAmber
import com.example.ui.theme.LocalInfinityTokens
import com.example.ui.theme.MonoFontFamily

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ToolsProfileAndUsbTab(
    selectedCategory: WorkshopDeviceCategory,
    targetMode: WorkshopTargetMode,
    profile: DeviceProfileSnapshot?,
    usbDevices: List<UsbOtgDeviceSummary>,
    usbTtechSession: UsbTtechSessionState = UsbTtechSessionState(),
    onSelectCategory: (WorkshopDeviceCategory) -> Unit,
    onSelectTargetMode: (WorkshopTargetMode) -> Unit,
    onScanUsb: () -> Unit,
    onRequestUsbPermission: (String) -> Unit,
    onToggleUsbTtechMonitoring: (Boolean) -> Unit = {},
    onRefreshAdbStatus: () -> Unit = {},
    onForgetUsbSession: () -> Unit = {},
    onApplyManualOverride: (String, String, String, String, String, String) -> Unit,
    onResetAutoProfile: () -> Unit
) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current
    var showEditDialog by remember { mutableStateOf(false) }

    LazyColumn(
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            ToolsSectionCard(title = "Objetivo de Operación (Local vs. Externo)", icon = Icons.Rounded.Devices) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    WorkshopTargetMode.entries.forEach { mode ->
                        val active = targetMode == mode
                        Surface(
                            color = if (active) cs.primary.copy(alpha = 0.16f) else tokens.cardColor,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, if (active) cs.primary else tokens.borderColor),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelectTargetMode(mode) }
                                .testTag("target_mode_${mode.name}")
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (active) cs.primary else cs.onSurface
                                )
                                Text(
                                    text = mode.subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = cs.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            ToolsSectionCard(title = "Matriz Universal de Categorías de Taller", icon = Icons.Rounded.PhoneAndroid) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    WorkshopDeviceCategory.entries.forEach { cat ->
                        val selected = selectedCategory == cat
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectCategory(cat) },
                            label = { Text(cat.title, style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = cs.primary,
                                selectedLabelColor = cs.onPrimary
                            )
                        )
                    }
                }
                Text(
                    text = "Protocolos activos para ${selectedCategory.title}: ${selectedCategory.protocolsHint}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                    color = cs.primary
                )
            }
        }

        item {
            ToolsSectionCard(
                title = if (profile?.isManualSimulation == true) "Perfil Simulado (Modo Edición Taller)" else "Perfil Autodetectado · Este Dispositivo",
                icon = Icons.Rounded.Security
            ) {
                if (profile == null) {
                    Text("Leyendo sensores y Build nativo...", color = cs.onSurfaceVariant)
                } else {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        ToolsMetricTile("Fabricante / Modelo", "${profile.manufacturer} ${profile.commercialModel}", modifier = Modifier.weight(1f))
                        ToolsMetricTile("Placa / Board", profile.boardCode, modifier = Modifier.weight(1f))
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        ToolsMetricTile("Sistema / Parche", "${profile.androidVersion} (API ${profile.apiLevel}) · ${profile.securityPatch}", modifier = Modifier.weight(1f))
                        ToolsMetricTile("Kernel / ABI", "${profile.kernelVersion} · ${profile.primaryAbi}", modifier = Modifier.weight(1f))
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        ToolsMetricTile("RAM & Presión", "${profile.usedRamMb}/${profile.totalRamMb} MB (${profile.ramPressurePercent}%)", modifier = Modifier.weight(1f))
                        ToolsMetricTile("ZRAM & Storage", "ZRAM ${profile.zramTotalMb}MB · Libre ${profile.freeStorageMb}MB", modifier = Modifier.weight(1f))
                    }
                    Text(
                        text = "Núcleos: ${profile.cpuCores} | Freq MHz: ${profile.activeFreqMhz.joinToString("/")} | Bootloader: ${profile.bootloaderStatus} | AVB: ${profile.verifiedBootStatus} | ADB USB: ${if (profile.usbDebuggingEnabled) "Activo" else "Inactivo"} | Privilegio: ${profile.privilegeTier}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                        color = cs.onSurface
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedButton(
                            onClick = { showEditDialog = true },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Simular / Editar Equipo")
                        }
                        if (profile.isManualSimulation) {
                            Button(
                                onClick = onResetAutoProfile,
                                colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Restaurar Real")
                            }
                        }
                    }
                }
            }
        }

        item {
            val phaseColor = when (usbTtechSession.phase) {
                UsbTtechPhase.CONNECTED, UsbTtechPhase.RECONNECTED -> InfinityOnlineGreen
                UsbTtechPhase.SIGNAL_LOST_RETRYING, UsbTtechPhase.SEARCHING_SIGNAL -> InfinityWarningAmber
                UsbTtechPhase.IDLE -> cs.onSurfaceVariant
            }
            ToolsSectionCard(title = "USB TTech · Diagnóstico Activo OTG y ADB", icon = Icons.Rounded.Usb, accent = phaseColor) {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Detección continua USB TTech", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = cs.onSurface)
                        Text(
                            text = "Estado: ${usbTtechSession.phase.label} · Reconexiones: ${usbTtechSession.reconnectCount}",
                            style = MaterialTheme.typography.labelSmall,
                            color = phaseColor
                        )
                    }
                    Switch(
                        checked = usbTtechSession.isMonitoringActive,
                        onCheckedChange = onToggleUsbTtechMonitoring,
                        colors = SwitchDefaults.colors(checkedThumbColor = cs.onPrimary, checkedTrackColor = cs.primary),
                        modifier = Modifier.testTag("usb_ttech_watchdog_switch")
                    )
                }

                Surface(
                    color = cs.background,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, tokens.borderColor),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Última sesión persistida (sobrevive reinicios):", style = MaterialTheme.typography.labelMedium, color = cs.primary, fontWeight = FontWeight.Bold)
                        Text(usbTtechSession.lastDetectedSummary, style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily), color = cs.onSurface)
                        Text(
                            text = "ADB local: ${if (usbTtechSession.adbEnabledLocal) "ACTIVO" else "INACTIVO"} · Shizuku Binder: ${if (usbTtechSession.shizukuAuthorized) "AUTORIZADO" else "NO AUTORIZADO"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (usbTtechSession.adbEnabledLocal || usbTtechSession.shizukuAuthorized) InfinityOnlineGreen else InfinityWarningAmber
                        )
                        Text(
                            text = "Vinculación rápida: ${usbTtechSession.pairingGuideStep}",
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.onSurfaceVariant
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = onScanUsb,
                        colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary),
                        modifier = Modifier.weight(1f).testTag("usb_ttech_scan_btn")
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Escanear OTG (${usbDevices.size})")
                    }
                    OutlinedButton(
                        onClick = onRefreshAdbStatus,
                        modifier = Modifier.weight(1f).testTag("usb_ttech_adb_btn")
                    ) {
                        Text("Verificar ADB")
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Ajustes ADB/Dev")
                    }
                    OutlinedButton(
                        onClick = onForgetUsbSession,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Limpiar Sesión")
                    }
                }

                if (usbDevices.isEmpty()) {
                    Text(
                        text = if (usbTtechSession.isMonitoringActive) {
                            "Sin señal OTG en este instante — USB TTech continúa buscando en segundo plano y detectará automáticamente cuando el equipo vuelva a responder (Encendido, Fastboot/Bootloader, EDL 9008, BROM, Odin o DFU)."
                        } else {
                            "No hay dispositivos USB OTG conectados. Activa el monitoreo continuo USB TTech o conecta un equipo por cable OTG para identificar modelo, carga/alimentación, encendido/apagado y modo Bootloader/Fastboot."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant
                    )
                } else {
                    usbDevices.forEach { dev ->
                        Surface(
                            color = tokens.cardColor,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, InfinityOnlineGreen),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(10.dp)
                            ) {
                                Text(
                                    text = "${dev.modelEstimate} · ${dev.powerStateLabel}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = cs.primary
                                )
                                Text(
                                    text = "${dev.classifiedServiceMode} (${dev.chipsetFamily})",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = InfinityOnlineGreen
                                )
                                Text(
                                    text = "VID ${dev.vendorIdHex} : PID ${dev.productIdHex} · ${dev.powerFeedLabel}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                    color = cs.onSurface
                                )
                                if (!dev.hasPermission) {
                                    OutlinedButton(onClick = { onRequestUsbPermission(dev.deviceName) }) {
                                        Text("Autorizar Permiso USB Host")
                                    }
                                } else {
                                    Text("Permiso USB Host autorizado", style = MaterialTheme.typography.labelSmall, color = InfinityOnlineGreen)
                                }
                            }
                        }
                    }
                }

                if (usbTtechSession.pairedDevicesHistory.isNotEmpty()) {
                    HorizontalDivider(color = tokens.borderColor)
                    Text("Historial USB TTech:", style = MaterialTheme.typography.labelSmall, color = cs.primary)
                    usbTtechSession.pairedDevicesHistory.take(4).forEach { entry ->
                        Text("• $entry", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                    }
                }
            }
        }
    }

    if (showEditDialog && profile != null) {
        var mfg by remember { mutableStateOf(profile.manufacturer) }
        var mdl by remember { mutableStateOf(profile.commercialModel) }
        var brd by remember { mutableStateOf(profile.boardCode) }
        var ver by remember { mutableStateOf(profile.androidVersion) }
        var abi by remember { mutableStateOf(profile.primaryAbi) }
        var bl by remember { mutableStateOf(profile.bootloaderStatus) }
        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            containerColor = cs.surface,
            title = { Text("Simular Equipo en Banco de Pruebas", color = cs.primary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = mfg, onValueChange = { mfg = it }, label = { Text("Fabricante") }, singleLine = true)
                    OutlinedTextField(value = mdl, onValueChange = { mdl = it }, label = { Text("Modelo comercial") }, singleLine = true)
                    OutlinedTextField(value = brd, onValueChange = { brd = it }, label = { Text("Board / SoC") }, singleLine = true)
                    OutlinedTextField(value = ver, onValueChange = { ver = it }, label = { Text("SO / Versión") }, singleLine = true)
                    OutlinedTextField(value = abi, onValueChange = { abi = it }, label = { Text("Arquitectura ABI") }, singleLine = true)
                    OutlinedTextField(value = bl, onValueChange = { bl = it }, label = { Text("Estado Bootloader") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onApplyManualOverride(mfg, mdl, brd, ver, abi, bl)
                        showEditDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary)
                ) { Text("Aplicar Simulación") }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) { Text("Cancelar") }
            }
        )
    }
}

@Composable
fun ToolsTelemetryAndUsbCTab(
    telemetry: ElectricalUsbTelemetry?,
    onRefreshAll: () -> Unit,
    onRunShortDetector: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current

    LazyColumn(
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = onRefreshAll,
                    colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary),
                    modifier = Modifier.weight(1f).testTag("tools_clean_reload_button")
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Recarga Limpia Taller")
                }
                OutlinedButton(
                    onClick = onRunShortDetector,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("usb_short_detector")
                }
            }
        }

        if (telemetry != null) {
            if (telemetry.shortCircuitAlert || telemetry.thermalAlert) {
                item {
                    Surface(
                        color = InfinityErrorRed.copy(alpha = 0.16f),
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.5.dp, InfinityErrorRed),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Icon(Icons.Rounded.Warning, contentDescription = null, tint = InfinityErrorRed)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "ALERTA ELÉCTRICA / TÉRMICA: ${telemetry.shortCircuitReason}",
                                style = MaterialTheme.typography.labelLarge,
                                color = InfinityErrorRed
                            )
                        }
                    }
                }
            }

            item {
                ToolsSectionCard(
                    title = "Multímetro USB / Type-C en Tiempo Real",
                    icon = Icons.Rounded.BatteryChargingFull,
                    accent = if (telemetry.shortCircuitAlert) InfinityErrorRed else cs.primary
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        ToolsMetricTile(
                            "Voltaje VBUS",
                            "${"%.2f".format(telemetry.vbusMilliVolts / 1000f)} V (${telemetry.vbusMilliVolts} mV)",
                            accent = if (telemetry.vbusMilliVolts < 4350 && telemetry.isChargingOrPowered) InfinityErrorRed else cs.primary,
                            modifier = Modifier.weight(1f)
                        )
                        ToolsMetricTile(
                            "Corriente (mA / A)",
                            "${telemetry.currentMilliAmps} mA (${"%.2f".format(telemetry.currentMilliAmps / 1000f)} A)",
                            accent = if (kotlin.math.abs(telemetry.currentMilliAmps) > 5000) InfinityErrorRed else InfinityOnlineGreen,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        ToolsMetricTile("Potencia Real", "${"%.2f".format(telemetry.powerWatts)} W", modifier = Modifier.weight(1f))
                        ToolsMetricTile("Impedancia Est.", "${"%.2f".format(telemetry.estimatedImpedanceOhm)} Ω", modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        ToolsMetricTile("Temp. Batería / SoC", "${telemetry.batteryTempC}°C · SoC ${telemetry.socTempC}", accent = if (telemetry.thermalAlert) InfinityWarningAmber else cs.primary, modifier = Modifier.weight(1f))
                        ToolsMetricTile("Batería & Ciclos", "${telemetry.batteryTech} · ${telemetry.batteryHealthLabel} (~${telemetry.estimatedCycles} ciclos)", modifier = Modifier.weight(1f))
                    }
                    HorizontalDivider(color = tokens.borderColor)
                    Text(
                        text = "• Negociación PD/QC: ${telemetry.pdNegotiationLabel}\n• Líneas D+ / D-: ${telemetry.dataLinesStatus}\n• Pines CC1 / CC2: ${telemetry.ccPinsStatus}\n• Diagnóstico corto: ${telemetry.shortCircuitReason}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                        color = cs.onSurface
                    )
                }
            }

            item {
                ToolsSectionCard(title = "Telemetría de Hardware, Heap y Red", icon = Icons.Rounded.Memory) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        ToolsMetricTile("RAM Sistema", "${telemetry.ramUsedMb} / ${telemetry.ramAvailMb + telemetry.ramUsedMb} MB (${telemetry.ramPercent}%)", modifier = Modifier.weight(1f))
                        ToolsMetricTile("Heap ART / Nativo", "ART ${telemetry.artHeapMb} MB · Nativo ${telemetry.nativeHeapMb} MB", modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        ToolsMetricTile("Almacenamiento", "Libre ${telemetry.freeStorageMb} / ${telemetry.totalStorageMb} MB", modifier = Modifier.weight(1f))
                        ToolsMetricTile("Estado I/O", telemetry.ioThroughputHint, modifier = Modifier.weight(1f))
                    }
                    Text(
                        text = "Red: ${telemetry.networkSummary}",
                        style = MaterialTheme.typography.labelMedium,
                        color = cs.primary
                    )
                }
            }
        }
    }
}
