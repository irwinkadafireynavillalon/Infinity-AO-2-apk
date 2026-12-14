package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.local.ConnectionAccountEntity
import com.example.data.local.InfinitySettings
import com.example.ui.theme.InfinityOnlineGreen
import com.example.ui.theme.InfinityWarningAmber
import com.example.ui.theme.LocalInfinityTokens

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ConnectionCenterSheet(
    accounts: List<ConnectionAccountEntity>,
    settings: InfinitySettings,
    onLinkConnection: (providerId: String, accountLabel: String, authMethod: String, secretOrToken: String, scopesCsv: String) -> Unit,
    onTestConnection: (providerId: String) -> Unit,
    onRevokeConnection: (providerId: String) -> Unit,
    onDismiss: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current
    var editingAccount by remember { mutableStateOf<ConnectionAccountEntity?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = cs.surface,
        modifier = Modifier.testTag("connection_center_sheet")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 20.dp)
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.Link, contentDescription = null, tint = cs.primary, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Centro Universal de Conexiones",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = cs.primary
                    )
                    Text(
                        text = if (settings.isOfflineMode) {
                            "Offline Estricto activo · Bóveda KeyStore local accesible, pruebas de red bloqueadas"
                        } else {
                            "Tokens cifrados en AndroidKeyStore AES-256-GCM · Red Online permitida"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant
                    )
                }
            }

            HorizontalDivider(color = tokens.borderColor)

            accounts.forEach { acc ->
                val isConnected = acc.status == "CONECTADO" || acc.status == "LISTO"
                val badgeColor = when {
                    acc.status == "CONECTADO" -> InfinityOnlineGreen
                    acc.status.startsWith("ERROR") -> cs.error
                    acc.status == "LISTO" -> cs.primary
                    else -> InfinityWarningAmber
                }

                Surface(
                    color = tokens.cardColor,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, if (isConnected) badgeColor.copy(alpha = 0.5f) else tokens.borderColor),
                    modifier = Modifier.fillMaxWidth().testTag("connection_card_${acc.providerId}")
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(acc.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = cs.onSurface)
                                Text(
                                    text = if (acc.accountLabel.isNotBlank()) {
                                        "${acc.authMethod} · ${acc.accountLabel}"
                                    } else {
                                        acc.authMethod
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = cs.onSurfaceVariant
                                )
                            }
                            Surface(
                                color = badgeColor.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.55f))
                            ) {
                                Text(
                                    text = acc.status,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = badgeColor,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }

                        if (acc.scopesCsv.isNotBlank()) {
                            Text(
                                text = "Alcances: ${acc.scopesCsv}",
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.onSurfaceVariant
                            )
                        }
                        if (acc.lastError.isNotBlank()) {
                            Text(
                                text = acc.lastError,
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.error
                            )
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Button(
                                onClick = { editingAccount = acc },
                                colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("conn_link_${acc.providerId}")
                            ) {
                                Icon(Icons.Rounded.VpnKey, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Vincular", style = MaterialTheme.typography.labelMedium)
                            }
                            OutlinedButton(
                                onClick = { onTestConnection(acc.providerId) },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("conn_test_${acc.providerId}")
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Probar", style = MaterialTheme.typography.labelMedium)
                            }
                            if (acc.providerId != "antigravity" && (acc.status == "CONECTADO" || acc.accountLabel.isNotBlank())) {
                                OutlinedButton(
                                    onClick = { onRevokeConnection(acc.providerId) },
                                    border = BorderStroke(1.dp, cs.error.copy(alpha = 0.6f)),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("conn_revoke_${acc.providerId}")
                                ) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = cs.error, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Revocar", color = cs.error, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = onDismiss,
                border = BorderStroke(1.dp, cs.primary),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = cs.primary, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Cerrar", color = cs.primary)
            }
        }
    }

    editingAccount?.let { acc ->
        var accountLabel by remember(acc.providerId) { mutableStateOf(acc.accountLabel) }
        var authMethod by remember(acc.providerId) { mutableStateOf(acc.authMethod.ifBlank { "Token / API Key" }) }
        var secretOrToken by remember(acc.providerId) { mutableStateOf("") }
        var scopesCsv by remember(acc.providerId) { mutableStateOf(acc.scopesCsv) }

        AlertDialog(
            onDismissRequest = { editingAccount = null },
            containerColor = cs.surface,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Security, contentDescription = null, tint = cs.primary, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Vincular ${acc.displayName}", color = cs.primary)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Token / API Key", "OAuth / Cuenta").forEach { m ->
                            FilterChip(
                                selected = authMethod == m,
                                onClick = { authMethod = m },
                                label = { Text(m, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = accountLabel,
                        onValueChange = { accountLabel = it },
                        label = { Text("Usuario, proyecto o correo") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = secretOrToken,
                        onValueChange = { secretOrToken = it },
                        label = { Text("Token / API Key (se cifra con KeyStore)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = scopesCsv,
                        onValueChange = { scopesCsv = it },
                        label = { Text("Permisos / Scopes") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onLinkConnection(acc.providerId, accountLabel, authMethod, secretOrToken, scopesCsv)
                        editingAccount = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary)
                ) { Text("Guardar Cifrado") }
            },
            dismissButton = {
                TextButton(onClick = { editingAccount = null }) { Text("Cancelar") }
            }
        )
    }
}
