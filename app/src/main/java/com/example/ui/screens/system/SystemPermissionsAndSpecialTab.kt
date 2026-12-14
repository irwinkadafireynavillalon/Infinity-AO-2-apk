package com.example.ui.screens.system

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.model.SystemCatalog
import com.example.domain.model.SystemPackageRecord
import com.example.ui.SystemViewModel
import com.example.ui.theme.LocalInfinityTokens
import com.example.ui.theme.MonoFontFamily

@Composable
fun SystemPermissionsAndSpecialTab(
    systemViewModel: SystemViewModel,
    allPackages: List<SystemPackageRecord>,
    selectedPackage: SystemPackageRecord?
) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current

    LazyColumn(
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Text(
                text = "Aplicación Objetivo para Permisos y AppOps",
                style = MaterialTheme.typography.titleSmall,
                color = cs.primary,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(allPackages.take(40), key = { it.packageName }) { pkg ->
                    val selected = pkg.packageName == selectedPackage?.packageName
                    Surface(
                        color = if (selected) cs.primary else tokens.cardColor,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, if (selected) cs.primary else tokens.borderColor),
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { systemViewModel.selectPermissionsTargetPackage(pkg.packageName) }
                    ) {
                        Text(
                            text = pkg.appName,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) cs.onPrimary else cs.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                        )
                    }
                }
            }
        }

        if (selectedPackage == null) {
            item {
                Text("Cargando catálogo de aplicaciones...", color = cs.onSurfaceVariant)
            }
        } else {
            item {
                Surface(
                    color = tokens.cardColor,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, cs.primary.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(selectedPackage.appName, style = MaterialTheme.typography.titleSmall, color = cs.primary, fontWeight = FontWeight.Bold)
                        Text(selectedPackage.packageName, style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily), color = cs.onSurfaceVariant)
                        Text(
                            text = "${selectedPackage.grantedPermissions.size} concedidos / ${selectedPackage.requestedPermissions.size} declarados",
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.onSurface
                        )
                    }
                }
            }

            item {
                Text(
                    text = "Matriz Runtime & Control Operativo AppOps",
                    style = MaterialTheme.typography.titleSmall,
                    color = cs.primary,
                    fontWeight = FontWeight.Bold
                )
            }

            items(SystemCatalog.appOpMatrixList, key = { it.id }) { spec ->
                val isDeclared = selectedPackage.requestedPermissions.contains(spec.permissionOrOp)
                val isGranted = selectedPackage.grantedPermissions.contains(spec.permissionOrOp)

                Surface(
                    color = tokens.cardColor,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, tokens.borderColor),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(spec.title, style = MaterialTheme.typography.labelLarge, color = cs.onSurface)
                            Text(
                                text = "${spec.group} · ${spec.permissionOrOp.substringAfterLast('.')}" +
                                    if (spec.isRuntimePermission && !isDeclared) " (No declarado)" else "",
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.onSurfaceVariant
                            )
                        }
                        if (spec.isRuntimePermission) {
                            Switch(
                                checked = isGranted,
                                onCheckedChange = { checked ->
                                    systemViewModel.setRuntimePermission(selectedPackage, spec.permissionOrOp, checked)
                                },
                                colors = SwitchDefaults.colors(checkedThumbColor = cs.onPrimary, checkedTrackColor = cs.primary)
                            )
                        } else {
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                OutlinedButton(
                                    onClick = { systemViewModel.setAppOpMode(selectedPackage, spec.permissionOrOp, "allow") },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text("Allow", style = MaterialTheme.typography.labelSmall)
                                }
                                OutlinedButton(
                                    onClick = { systemViewModel.setAppOpMode(selectedPackage, spec.permissionOrOp, "ignore") },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text("Ignore", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }

            item {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Permisos Especiales del Sistema (Special App Access)",
                    style = MaterialTheme.typography.titleSmall,
                    color = cs.primary,
                    fontWeight = FontWeight.Bold
                )
            }

            items(SystemCatalog.specialAppAccessList, key = { it.id }) { spec ->
                val declared = selectedPackage.requestedPermissions.contains(spec.permissionName)
                Surface(
                    color = tokens.cardColor,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, if (declared) cs.primary.copy(alpha = 0.55f) else tokens.borderColor),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(spec.title, style = MaterialTheme.typography.labelLarge, color = cs.onSurface)
                                Text(spec.riskNote, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                            }
                            if (declared) {
                                Text("Declarado", style = MaterialTheme.typography.labelSmall, color = cs.primary, fontWeight = FontWeight.Bold)
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Button(
                                onClick = { systemViewModel.openOrToggleSpecialAccess(spec.id, spec.appOpName, selectedPackage, true) },
                                colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text("Permitir / Abrir", style = MaterialTheme.typography.labelSmall)
                            }
                            Spacer(Modifier.width(4.dp))
                            OutlinedButton(
                                onClick = { systemViewModel.openOrToggleSpecialAccess(spec.id, spec.appOpName, selectedPackage, false) },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text("Denegar (Shizuku)", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }
    }
}
