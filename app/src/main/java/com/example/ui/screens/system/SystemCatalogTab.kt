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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.SystemAppCategoryFilter
import com.example.domain.model.SystemAppPrivilegeFilter
import com.example.domain.model.SystemAppSafetyLevel
import com.example.domain.model.SystemAppStatusFilter
import com.example.domain.model.SystemPackageRecord
import com.example.domain.model.SystemSortOption
import com.example.ui.SystemViewModel
import com.example.ui.theme.InfinityOnlineGreen
import com.example.ui.theme.InfinityWarningAmber
import com.example.ui.theme.LocalInfinityTokens
import com.example.ui.theme.MonoFontFamily

@Composable
fun SystemCatalogTab(
    systemViewModel: SystemViewModel,
    packages: List<SystemPackageRecord>,
    onRequestActionWithSafetyCheck: (SystemPackageRecord, String) -> Unit
) {
    val searchQuery by systemViewModel.searchQuery.collectAsStateWithLifecycle()
    val categoryFilter by systemViewModel.categoryFilter.collectAsStateWithLifecycle()
    val statusFilter by systemViewModel.statusFilter.collectAsStateWithLifecycle()
    val privilegeFilter by systemViewModel.privilegeFilter.collectAsStateWithLifecycle()
    val sortOption by systemViewModel.sortOption.collectAsStateWithLifecycle()
    val batchMode by systemViewModel.batchMode.collectAsStateWithLifecycle()
    val batchSelected by systemViewModel.selectedBatchPackages.collectAsStateWithLifecycle()

    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = systemViewModel::updateSearchQuery,
                placeholder = { Text("Buscar app, package, UID, instalador o permiso...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = cs.primary) },
                trailingIcon = {
                    if (searchQuery.isNotBlank()) {
                        IconButton(onClick = { systemViewModel.updateSearchQuery("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Limpiar búsqueda")
                        }
                    }
                },
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("system_search_input")
            )
            Spacer(modifier = Modifier.width(6.dp))
            IconButton(onClick = systemViewModel::toggleBatchMode, modifier = Modifier.testTag("system_batch_toggle")) {
                Icon(Icons.Rounded.Checklist, contentDescription = "Modo Lote", tint = if (batchMode) cs.primary else cs.onSurfaceVariant)
            }
            IconButton(onClick = systemViewModel::trimAppCaches, modifier = Modifier.testTag("system_trim_cache_button")) {
                Icon(Icons.Rounded.CleaningServices, contentDescription = "Limpiar Cachés", tint = cs.primary)
            }
        }

        if (batchMode) {
            LazyRow(contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    FilterPill(label = "Sel. Bloatware Seguro", selected = false, onClick = { systemViewModel.selectBatchPreset("SAFE_BLOAT") })
                }
                item {
                    FilterPill(label = "Sel. Detenibles", selected = false, onClick = { systemViewModel.selectBatchPreset("STOPPABLE") })
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.testTag("system_single_filter_bar")
        ) {
            items(SystemAppCategoryFilter.entries, key = { it.name }) { cat ->
                FilterPill(label = cat.label, selected = categoryFilter == cat, onClick = { systemViewModel.setCategoryFilter(cat) })
            }
            items(SystemAppStatusFilter.entries.drop(1), key = { "st_${it.name}" }) { st ->
                FilterPill(
                    label = st.label,
                    selected = statusFilter == st,
                    onClick = { systemViewModel.setStatusFilter(if (statusFilter == st) SystemAppStatusFilter.ALL else st) }
                )
            }
            items(SystemAppPrivilegeFilter.entries.drop(1), key = { "pr_${it.name}" }) { pr ->
                FilterPill(
                    label = pr.label,
                    selected = privilegeFilter == pr,
                    onClick = { systemViewModel.setPrivilegeFilter(if (privilegeFilter == pr) SystemAppPrivilegeFilter.ALL else pr) }
                )
            }
            items(SystemSortOption.entries, key = { "so_${it.name}" }) { so ->
                FilterPill(label = "↕ ${so.label}", selected = sortOption == so, onClick = { systemViewModel.setSortOption(so) })
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            if (packages.isEmpty()) {
                item {
                    Text("No hay paquetes que coincidan con los filtros activos.", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, modifier = Modifier.padding(16.dp))
                }
            } else {
                items(packages, key = { it.packageName }) { pkg ->
                    val safetyColor = when (pkg.safetyLevel) {
                        SystemAppSafetyLevel.SAFE_TO_DISABLE -> InfinityOnlineGreen
                        SystemAppSafetyLevel.CAUTION -> InfinityWarningAmber
                        SystemAppSafetyLevel.CRITICAL_SYSTEM -> cs.error
                    }
                    val isChecked = pkg.packageName in batchSelected
                    Surface(
                        color = tokens.cardColor,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, if (isChecked) cs.primary else tokens.borderColor),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                if (batchMode) systemViewModel.toggleBatchPackageSelection(pkg.packageName)
                                else systemViewModel.inspectPackage(pkg.packageName)
                            }
                            .testTag("system_pkg_card_${pkg.packageName}")
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                            if (batchMode) {
                                Checkbox(checked = isChecked, onCheckedChange = { systemViewModel.toggleBatchPackageSelection(pkg.packageName) }, colors = CheckboxDefaults.colors(checkedColor = cs.primary))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(pkg.appName, style = MaterialTheme.typography.titleSmall, color = cs.onSurface, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Surface(color = safetyColor.copy(alpha = 0.16f), shape = RoundedCornerShape(6.dp)) {
                                        Text(pkg.safetyLevel.label, style = MaterialTheme.typography.labelSmall, color = safetyColor, modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp))
                                    }
                                }
                                Text(pkg.packageName, style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily), color = cs.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                val badges = buildList {
                                    add(if (pkg.isSystem) "Sistema" else "Usuario")
                                    add("v${pkg.versionName}")
                                    add("UID ${pkg.uid}")
                                    add("${pkg.totalSizeBytes / 1024} KB")
                                    if (pkg.isSplitApk) add("Splits:${pkg.splitPaths.size}")
                                    if (pkg.isApex) add("APEX")
                                    if (pkg.isOverlay) add("RRO")
                                    if (pkg.isSuspended) add("SUSPENDIDA")
                                    if (!pkg.isEnabled) add("DESHABILITADA")
                                    if (pkg.isUninstalledUser0) add("SIN USER 0")
                                }.joinToString(" · ")
                                Text(badges, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            IconButton(onClick = { onRequestActionWithSafetyCheck(pkg, "FORCE_STOP") }, modifier = Modifier.size(36.dp)) {
                                Icon(Icons.Rounded.StopCircle, contentDescription = "Forzar detención", tint = InfinityWarningAmber, modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { onRequestActionWithSafetyCheck(pkg, "DISABLE") }, modifier = Modifier.size(36.dp)) {
                                Icon(Icons.Rounded.PauseCircle, contentDescription = "Deshabilitar/Habilitar", tint = if (pkg.isEnabled) cs.onSurfaceVariant else InfinityOnlineGreen, modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { systemViewModel.extractAndShareApk(pkg, pkg.isSplitApk, true) }, modifier = Modifier.size(36.dp)) {
                                Icon(Icons.Rounded.Share, contentDescription = "Compartir APK", tint = cs.primary, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FilterPill(label: String, selected: Boolean, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current
    Surface(
        color = if (selected) cs.primary.copy(alpha = 0.2f) else tokens.cardColor,
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, if (selected) cs.primary else tokens.borderColor),
        modifier = Modifier.clip(RoundedCornerShape(50)).clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) cs.primary else cs.onSurface,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }
}
