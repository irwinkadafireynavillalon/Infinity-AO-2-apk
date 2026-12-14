package com.example.ui.screens.system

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.SystemAuditLogEntity
import com.example.domain.model.BatteryProfileMode
import com.example.domain.model.StandbyBucketMode
import com.example.domain.model.SystemPackageRecord
import com.example.ui.SystemViewModel
import com.example.ui.theme.InfinityOnlineGreen
import com.example.ui.theme.InfinityWarningAmber
import com.example.ui.theme.LocalInfinityTokens
import com.example.ui.theme.MonoFontFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SystemBatteryTab(
    systemViewModel: SystemViewModel,
    packages: List<SystemPackageRecord>
) {
    val highDrainOnly by systemViewModel.highDrainOnly.collectAsStateWithLifecycle()
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current

    val displayed = remember(packages, highDrainOnly) {
        if (highDrainOnly) {
            packages.filter { it.batteryMode == BatteryProfileMode.UNRESTRICTED }
        } else {
            packages.sortedByDescending { it.batteryMode == BatteryProfileMode.UNRESTRICTED }
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Surface(
                color = tokens.cardColor,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, cs.primary.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(12.dp)
                ) {
                    Icon(Icons.Rounded.BatteryAlert, contentDescription = null, tint = InfinityWarningAmber)
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Control de Batería, Doze Whitelist & Standby", style = MaterialTheme.typography.titleSmall, color = cs.primary, fontWeight = FontWeight.Bold)
                        Text(
                            text = "${packages.count { it.batteryMode == BatteryProfileMode.UNRESTRICTED }} apps sin restricción de Doze detectadas",
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.onSurfaceVariant
                        )
                    }
                    FilterChip(
                        selected = highDrainOnly,
                        onClick = systemViewModel::toggleHighDrainOnly,
                        label = { Text("Alto consumo") }
                    )
                }
            }
        }

        items(displayed.take(120), key = { it.packageName }) { pkg ->
            val modeColor = when (pkg.batteryMode) {
                BatteryProfileMode.UNRESTRICTED -> InfinityWarningAmber
                BatteryProfileMode.OPTIMIZED -> InfinityOnlineGreen
                BatteryProfileMode.RESTRICTED -> cs.primary
            }
            Surface(
                color = tokens.cardColor,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, tokens.borderColor),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(pkg.appName, style = MaterialTheme.typography.titleSmall, color = cs.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${pkg.packageName} · Bucket: ${pkg.standbyBucket.cliName}", style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily), color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Surface(color = modeColor.copy(alpha = 0.16f), shape = RoundedCornerShape(6.dp)) {
                            Text(pkg.batteryMode.label, style = MaterialTheme.typography.labelSmall, color = modeColor, modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp))
                        }
                    }

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = { systemViewModel.applyBatteryProfile(pkg, BatteryProfileMode.UNRESTRICTED, StandbyBucketMode.ACTIVE) },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                        ) { Text("Sin restricción", style = MaterialTheme.typography.labelSmall) }
                        OutlinedButton(
                            onClick = { systemViewModel.applyBatteryProfile(pkg, BatteryProfileMode.OPTIMIZED, StandbyBucketMode.WORKING_SET) },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                        ) { Text("Optimizada", style = MaterialTheme.typography.labelSmall) }
                        OutlinedButton(
                            onClick = { systemViewModel.applyBatteryProfile(pkg, BatteryProfileMode.RESTRICTED, StandbyBucketMode.RESTRICTED) },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                        ) { Text("Restringida", style = MaterialTheme.typography.labelSmall) }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SystemAuditAndBackupTab(
    systemViewModel: SystemViewModel,
    logs: List<SystemAuditLogEntity>
) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current
    val dateFmt = remember { SimpleDateFormat("dd/MM HH:mm:ss", Locale("es", "MX")) }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) systemViewModel.exportBackup(uri, asJson = true)
    }
    val exportTxtLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null) systemViewModel.exportBackup(uri, asJson = false)
    }
    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) systemViewModel.importBackupRestoreList(uri)
    }

    LazyColumn(
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Surface(
                color = tokens.cardColor,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, cs.primary.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(12.dp)) {
                    Text("Respaldo y Replicación de Configuración (.json / .txt)", style = MaterialTheme.typography.titleSmall, color = cs.primary, fontWeight = FontWeight.Bold)
                    Text(
                        text = "Exporta tu lista de paquetes deshabilitados, restauraciones y auditoría en Room, o importa una lista para aplicarla con Shizuku.",
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { exportJsonLauncher.launch("infinity_sistema_backup.json") },
                            colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary),
                            modifier = Modifier.testTag("system_export_json_button")
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Exportar .json")
                        }
                        OutlinedButton(onClick = { exportTxtLauncher.launch("infinity_paquetes.txt") }) {
                            Text("Exportar .txt")
                        }
                        OutlinedButton(onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) }) {
                            Icon(Icons.Rounded.UploadFile, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Importar Lista")
                        }
                        OutlinedButton(onClick = systemViewModel::clearAuditLogs) {
                            Icon(Icons.Rounded.DeleteSweep, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Limpiar")
                        }
                    }
                }
            }
        }

        if (logs.isEmpty()) {
            item {
                Text(
                    text = "Sin eventos registrados en la bitácora de Sistema todavía.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onSurfaceVariant,
                    modifier = Modifier.padding(12.dp)
                )
            }
        } else {
            items(logs, key = { it.id }) { log ->
                Surface(
                    color = tokens.cardColor,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, tokens.borderColor),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "[${log.folioCode}] ${log.actionType}",
                                style = MaterialTheme.typography.labelMedium,
                                color = cs.primary,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            Text(dateFmt.format(Date(log.createdAt)), style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                        }
                        Text("${log.appName} (${log.packageName}) · ${log.privilegeMode}", style = MaterialTheme.typography.labelSmall, color = cs.onSurface)
                        Text(log.commandExecuted, style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily), color = cs.onSurfaceVariant)
                        if (log.sha256.isNotBlank()) {
                            Text("SHA-256: ${log.sha256}", style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily), color = InfinityOnlineGreen)
                        }
                        Text("${log.resultStatus}: ${log.details}", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
