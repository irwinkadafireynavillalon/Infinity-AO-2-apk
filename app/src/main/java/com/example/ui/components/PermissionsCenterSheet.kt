package com.example.ui.components

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.permissions.AuditedPermissionEntry
import com.example.permissions.InfinityPermissionsAudit
import com.example.permissions.PermissionGrantStatus
import com.example.permissions.PermissionRequestMechanism
import com.example.ui.theme.InfinityOnlineGreen
import com.example.ui.theme.InfinityWarningAmber
import com.example.ui.theme.LocalInfinityTokens
import com.example.ui.theme.MonoFontFamily
import rikka.shizuku.Shizuku

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PermissionsCenterSheet(
    settings: InfinitySettings,
    onDismiss: () -> Unit,
    onContinueToApp: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current
    var refreshTick by remember { mutableIntStateOf(0) }
    var feedbackMessage by remember { mutableStateOf<String?>(null) }

    val audited = remember(settings, refreshTick) {
        InfinityPermissionsAudit.auditAll(context, settings)
    }

    val runtimePermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        refreshTick++
        feedbackMessage = if (granted) {
            "Permiso concedido mediante diálogo oficial de Android."
        } else {
            "Permiso denegado. La función afectada permanecerá deshabilitada hasta concederlo en Ajustes."
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = cs.surface
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .testTag("permissions_center_sheet")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.Security, contentDescription = null, tint = cs.primary)
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Auditoría de Permisos Android",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = cs.primary
                        )
                        Text(
                            text = "Solicitud bajo demanda · Sin permisos innecesarios",
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.onSurfaceVariant
                        )
                    }
                }
                IconButton(onClick = { refreshTick++ }) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Actualizar estado de permisos", tint = cs.primary)
                }
            }

            feedbackMessage?.let { msg ->
                Surface(
                    color = cs.primary.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, cs.primary.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurface,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            HorizontalDivider(color = tokens.borderColor)

            LazyColumn(
                contentPadding = PaddingValues(bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(440.dp)
                    .testTag("permissions_list")
            ) {
                items(audited, key = { it.id }) { entry ->
                    PermissionAuditRow(
                        entry = entry,
                        onRequestPermission = {
                            when (entry.mechanism) {
                                PermissionRequestMechanism.RUNTIME_DIALOG -> {
                                    val perm = entry.runtimePermissionName
                                    if (perm != null) runtimePermLauncher.launch(perm)
                                }
                                PermissionRequestMechanism.SHIZUKU_PROMPT -> {
                                    val ok = runCatching {
                                        if (Shizuku.pingBinder()) {
                                            Shizuku.requestPermission(1001)
                                            true
                                        } else false
                                    }.getOrDefault(false)
                                    if (ok) {
                                        feedbackMessage = "Solicitud enviada a Shizuku (autoriza en el diálogo)."
                                    } else {
                                        feedbackMessage = "Shizuku no está activo en este dispositivo. Abre la app Shizuku si deseas funciones uid=2000."
                                    }
                                    refreshTick++
                                }
                                else -> Unit
                            }
                        },
                        onOpenSettings = {
                            val intent = if (entry.id == "post_notifications") {
                                InfinityPermissionsAudit.buildNotificationSettingsIntent(context)
                            } else {
                                InfinityPermissionsAudit.buildAppDetailsIntent(context)
                            }
                            runCatching { context.startActivity(intent) }
                        }
                    )
                }
            }

            if (onContinueToApp != null) {
                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = {
                        onDismiss()
                        onContinueToApp()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("permissions_continue_app_button")
                ) {
                    Text("Continuar a Infinity", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun PermissionAuditRow(
    entry: AuditedPermissionEntry,
    onRequestPermission: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current
    val (accent, icon) = when (entry.status) {
        PermissionGrantStatus.GRANTED, PermissionGrantStatus.INSTALL_TIME -> InfinityOnlineGreen to Icons.Rounded.CheckCircle
        PermissionGrantStatus.DENIED -> InfinityWarningAmber to Icons.Rounded.WarningAmber
        PermissionGrantStatus.UNAVAILABLE -> cs.onSurfaceVariant to Icons.Rounded.Info
    }

    Surface(
        color = tokens.cardColor,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("perm_card_${entry.id}")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Icon(icon, contentDescription = entry.status.label, tint = accent, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = entry.title,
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
                        text = entry.status.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = accent,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }

            Text(
                text = entry.manifestOrScope,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                color = cs.primary
            )
            Text(
                text = "Uso: ${entry.requiredByFeature}",
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurface
            )
            if (entry.statusDetail.isNotBlank()) {
                Text(
                    text = entry.statusDetail,
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurfaceVariant
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                val canRequest = (entry.mechanism == PermissionRequestMechanism.RUNTIME_DIALOG ||
                    entry.mechanism == PermissionRequestMechanism.SHIZUKU_PROMPT) &&
                    entry.status == PermissionGrantStatus.DENIED
                if (canRequest) {
                    Button(
                        onClick = onRequestPermission,
                        colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("perm_request_${entry.id}")
                    ) {
                        Text("Solicitar ahora")
                    }
                }
                OutlinedButton(
                    onClick = onOpenSettings,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("perm_settings_${entry.id}")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Abrir Ajustes")
                }
            }
        }
    }
}
