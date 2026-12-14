package com.example.ui.screens.studio

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.domain.model.DesignerAppStructure
import com.example.domain.model.DesignerAppType
import com.example.domain.model.DesignerModuleConfig
import com.example.domain.model.DesignerPageConfig
import com.example.domain.model.DesignerTargetPlatform
import com.example.domain.model.DesignerTechCategory
import com.example.domain.model.StudioAppDesignerSpec
import com.example.domain.model.StudioCatalog
import com.example.ui.theme.InfinityErrorRed
import com.example.ui.theme.InfinityOnGold
import com.example.ui.theme.InfinityOnlineGreen
import com.example.ui.theme.LocalInfinityTokens

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudioAppDesignerTab(
    spec: StudioAppDesignerSpec,
    onUpdateMeta: (
        appName: String?,
        packageId: String?,
        iconUri: String?,
        iconMotif: String?,
        appType: DesignerAppType?,
        structure: DesignerAppStructure?,
        targetPlatform: DesignerTargetPlatform?,
        aiPrompt: String?
    ) -> Unit,
    onToggleTech: (String) -> Unit,
    onAddModule: (String, String) -> Unit,
    onUpdateModule: (String, String, String, List<String>) -> Unit,
    onRemoveModule: (String) -> Unit,
    onAddPage: (String, String, String) -> Unit,
    onUpdatePage: (String, String, String, String, String, Boolean, Boolean) -> Unit,
    onRemovePage: (String) -> Unit,
    onGenerateApp: (Boolean) -> Unit,
    onSendSpecToAiChat: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current

    var editingModule by remember { mutableStateOf<DesignerModuleConfig?>(null) }
    var editingPage by remember { mutableStateOf<DesignerPageConfig?>(null) }
    var showAddModuleDialog by remember { mutableStateOf(false) }
    var showAddPageDialog by remember { mutableStateOf(false) }

    val iconPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            onUpdateMeta(null, null, uri.toString(), null, null, null, null, null)
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize().testTag("studio_app_designer_list")
    ) {
        // 1. Identidad: Nombre, Paquete, Imagen / Icono
        item {
            StudioSectionCard(title = "1 · Identidad, Imagen e Icono de la Aplicación") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Surface(
                            color = cs.background,
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.5.dp, cs.primary),
                            modifier = Modifier
                                .size(68.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .clickable {
                                    iconPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                }
                                .testTag("designer_pick_icon_box")
                        ) {
                            if (spec.iconUri.isNotBlank()) {
                                AsyncImage(
                                    model = Uri.parse(spec.iconUri),
                                    contentDescription = "Icono seleccionado",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                    Icon(Icons.Rounded.Image, contentDescription = "Elegir icono", tint = cs.primary, modifier = Modifier.size(28.dp))
                                }
                            }
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(
                                value = spec.appName,
                                onValueChange = { onUpdateMeta(it, null, null, null, null, null, null, null) },
                                label = { Text("Nombre de la aplicación") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("designer_app_name_input")
                            )
                            OutlinedTextField(
                                value = spec.packageId,
                                onValueChange = { onUpdateMeta(null, it, null, null, null, null, null, null) },
                                label = { Text("Package ID / Bundle ID") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = { iconPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                            border = BorderStroke(1.dp, cs.primary)
                        ) {
                            Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(16.dp), tint = cs.primary)
                            Spacer(Modifier.width(6.dp))
                            Text("Elegir Imagen/Icono", color = cs.primary)
                        }
                        listOf("∞ Oro Metálico", "⚡ Titanio Azul", "🛡 Escudo Neon", "▲ Minimal Tech").forEach { motif ->
                            FilterChip(
                                selected = spec.iconMotif == motif,
                                onClick = { onUpdateMeta(null, null, null, motif, null, null, null, null) },
                                label = { Text(motif, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }
            }
        }

        // 2. Tipo de aplicación & Estructura
        item {
            StudioSectionCard(title = "2 · Tipo de Aplicación y Estructura") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Tipo de aplicación:", style = MaterialTheme.typography.labelLarge, color = cs.onSurface, fontWeight = FontWeight.Bold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        DesignerAppType.entries.forEach { t ->
                            FilterChip(
                                selected = spec.appType == t,
                                onClick = { onUpdateMeta(null, null, null, null, t, null, null, null) },
                                label = { Text(t.label, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = cs.primary, selectedLabelColor = InfinityOnGold),
                                modifier = Modifier.testTag("designer_type_${t.name}")
                            )
                        }
                    }
                    HorizontalDivider(color = tokens.borderColor)
                    Text("Estructura arquitectónica:", style = MaterialTheme.typography.labelLarge, color = cs.onSurface, fontWeight = FontWeight.Bold)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        DesignerAppStructure.entries.forEach { st ->
                            val selected = spec.structure == st
                            Surface(
                                color = if (selected) cs.primary.copy(alpha = 0.14f) else cs.background,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, if (selected) cs.primary else tokens.borderColor),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onUpdateMeta(null, null, null, null, null, st, null, null) }
                                    .testTag("designer_struct_${st.name}")
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(st.label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = if (selected) cs.primary else cs.onSurface)
                                    Text(st.description, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Plataforma de Destino
        item {
            StudioSectionCard(title = "3 · Plataforma de Destino") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    DesignerTargetPlatform.entries.forEach { plat ->
                        val selected = spec.targetPlatform == plat
                        FilterChip(
                            selected = selected,
                            onClick = { onUpdateMeta(null, null, null, null, null, null, plat, null) },
                            leadingIcon = { Icon(Icons.Rounded.PhoneAndroid, contentDescription = null, modifier = Modifier.size(15.dp)) },
                            label = { Text(plat.label, style = MaterialTheme.typography.labelMedium) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = cs.primary, selectedLabelColor = InfinityOnGold),
                            modifier = Modifier.testTag("designer_platform_${plat.name}")
                        )
                    }
                }
            }
        }

        // 4. Módulos Individuales y sus Funciones
        item {
            StudioSectionCard(title = "4 · Módulos Individuales (${spec.modules.size}) y Funciones") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    spec.modules.forEach { mod ->
                        Surface(
                            color = cs.background,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, tokens.borderColor),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Layers, contentDescription = null, tint = cs.primary, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(mod.name, style = MaterialTheme.typography.labelLarge, color = cs.primary, fontWeight = FontWeight.Bold)
                                        Text(mod.description, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                                    }
                                    IconButton(onClick = { editingModule = mod }) {
                                        Icon(Icons.Rounded.Edit, contentDescription = "Configurar módulo", tint = cs.primary, modifier = Modifier.size(18.dp))
                                    }
                                    if (spec.modules.size > 1) {
                                        IconButton(onClick = { onRemoveModule(mod.id) }) {
                                            Icon(Icons.Rounded.Delete, contentDescription = "Quitar módulo", tint = InfinityErrorRed, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                                Text(
                                    text = "Funciones: ${mod.selectedFunctions.joinToString(" · ").ifBlank { "Sin funciones asignadas" }}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = InfinityOnlineGreen
                                )
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = { showAddModuleDialog = true },
                        border = BorderStroke(1.dp, cs.primary),
                        modifier = Modifier.fillMaxWidth().testTag("designer_add_module_btn")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, tint = cs.primary)
                        Spacer(Modifier.width(6.dp))
                        Text("Agregar y Configurar Módulo", color = cs.primary)
                    }
                }
            }
        }

        // 5. Páginas e Interfaces Individuales
        item {
            StudioSectionCard(title = "5 · Páginas e Interfaces (${spec.pages.size})") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    spec.pages.forEach { pg ->
                        val linkedModName = spec.modules.firstOrNull { it.id == pg.moduleId }?.name ?: "Independiente"
                        Surface(
                            color = cs.background,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, tokens.borderColor),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(10.dp)) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${pg.title} (/${pg.route})", style = MaterialTheme.typography.labelLarge, color = cs.primary, fontWeight = FontWeight.Bold)
                                    Text("Módulo: $linkedModName · Layout: ${pg.layoutStyle} · TopBar=${if (pg.showTopBar) "Sí" else "No"} · FAB=${if (pg.showFab) "Sí" else "No"}", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                                }
                                IconButton(onClick = { editingPage = pg }) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "Configurar interfaz", tint = cs.primary, modifier = Modifier.size(18.dp))
                                }
                                if (spec.pages.size > 1) {
                                    IconButton(onClick = { onRemovePage(pg.id) }) {
                                        Icon(Icons.Rounded.Delete, contentDescription = "Quitar página", tint = InfinityErrorRed, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                    if (spec.structure != DesignerAppStructure.SINGLE_INTERFACE) {
                        OutlinedButton(
                            onClick = { showAddPageDialog = true },
                            border = BorderStroke(1.dp, cs.primary),
                            modifier = Modifier.fillMaxWidth().testTag("designer_add_page_btn")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, tint = cs.primary)
                            Spacer(Modifier.width(6.dp))
                            Text("Agregar Página / Interfaz", color = cs.primary)
                        }
                    } else {
                        Text("Modo de una sola interfaz activo: pantalla única configurada.", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                    }
                }
            }
        }

        // 6. Herramientas, Lenguajes, Frameworks y Compilación
        item {
            StudioSectionCard(title = "6 · Herramientas, SDKs, Lenguajes y Frameworks (${spec.selectedTechIds.size})") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    DesignerTechCategory.entries.forEach { cat ->
                        val items = StudioCatalog.designerTechTools.filter { it.category == cat }
                        Text(cat.title, style = MaterialTheme.typography.labelLarge, color = cs.onSurface, fontWeight = FontWeight.Bold)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            items.forEach { tool ->
                                val active = tool.id in spec.selectedTechIds
                                FilterChip(
                                    selected = active,
                                    onClick = { onToggleTech(tool.id) },
                                    label = { Text(tool.label, style = MaterialTheme.typography.labelSmall) },
                                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = cs.primary, selectedLabelColor = InfinityOnGold),
                                    modifier = Modifier.testTag("designer_tech_${tool.id}")
                                )
                            }
                        }
                    }
                }
            }
        }

        // 7. Inteligencia Artificial para Crear Aplicaciones
        item {
            StudioSectionCard(title = "7 · Inteligencia Artificial Generadora de Apps") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = spec.aiPromptInstruction,
                        onValueChange = { onUpdateMeta(null, null, null, null, null, null, null, it) },
                        label = { Text("Directriz arquitectónica y reglas para la IA") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = { onGenerateApp(true) },
                        colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = InfinityOnGold),
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("designer_generate_app_btn")
                    ) {
                        Icon(Icons.Rounded.RocketLaunch, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Generar App y Código Fuente en Studio", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = onSendSpecToAiChat,
                        border = BorderStroke(1.dp, cs.primary),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("designer_send_to_ai_btn")
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = cs.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("Enviar Diseño a IA Infinity para Expandir", color = cs.primary)
                    }
                }
            }
        }
    }

    if (showAddModuleDialog) {
        var name by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddModuleDialog = false },
            containerColor = cs.surface,
            title = { Text("Nuevo Módulo Individual", color = cs.primary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nombre del módulo") }, singleLine = true)
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Responsabilidad") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    onAddModule(name, desc)
                    showAddModuleDialog = false
                }, colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = InfinityOnGold)) {
                    Text("Agregar")
                }
            },
            dismissButton = { TextButton(onClick = { showAddModuleDialog = false }) { Text("Cancelar") } }
        )
    }

    editingModule?.let { mod ->
        var modName by remember(mod.id) { mutableStateOf(mod.name) }
        var modDesc by remember(mod.id) { mutableStateOf(mod.description) }
        var funcs by remember(mod.id) { mutableStateOf(mod.selectedFunctions.toSet()) }
        AlertDialog(
            onDismissRequest = { editingModule = null },
            containerColor = cs.surface,
            title = { Text("Configurar Módulo", color = cs.primary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = modName, onValueChange = { modName = it }, label = { Text("Nombre") }, singleLine = true)
                    OutlinedTextField(value = modDesc, onValueChange = { modDesc = it }, label = { Text("Descripción") })
                    Text("Funciones del módulo:", style = MaterialTheme.typography.labelLarge, color = cs.onSurface)
                    StudioCatalog.designerModuleFunctions.forEach { fn ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable {
                            funcs = if (fn in funcs) funcs - fn else funcs + fn
                        }) {
                            Checkbox(checked = fn in funcs, onCheckedChange = { funcs = if (it) funcs + fn else funcs - fn })
                            Text(fn, style = MaterialTheme.typography.bodySmall, color = cs.onSurface)
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onUpdateModule(mod.id, modName, modDesc, funcs.toList())
                    editingModule = null
                }, colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = InfinityOnGold)) {
                    Text("Guardar")
                }
            },
            dismissButton = { TextButton(onClick = { editingModule = null }) { Text("Cancelar") } }
        )
    }

    if (showAddPageDialog) {
        var title by remember { mutableStateOf("") }
        var selectedMod by remember { mutableStateOf(spec.modules.firstOrNull()?.id.orEmpty()) }
        var layout by remember { mutableStateOf("Dashboard Tarjetas") }
        AlertDialog(
            onDismissRequest = { showAddPageDialog = false },
            containerColor = cs.surface,
            title = { Text("Nueva Página / Interfaz", color = cs.primary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Título de interfaz") }, singleLine = true)
                    Text("Módulo asociado:", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        spec.modules.forEach { m ->
                            FilterChip(selected = selectedMod == m.id, onClick = { selectedMod = m.id }, label = { Text(m.name) })
                        }
                    }
                    Text("Estilo de interfaz:", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Dashboard Tarjetas", "Lista + Detalle", "Formulario / Wizard", "Consola / Terminal", "Visor Multimedia").forEach { st ->
                            FilterChip(selected = layout == st, onClick = { layout = st }, label = { Text(st) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onAddPage(title, selectedMod, layout)
                    showAddPageDialog = false
                }, colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = InfinityOnGold)) {
                    Text("Agregar")
                }
            },
            dismissButton = { TextButton(onClick = { showAddPageDialog = false }) { Text("Cancelar") } }
        )
    }

    editingPage?.let { pg ->
        var title by remember(pg.id) { mutableStateOf(pg.title) }
        var route by remember(pg.id) { mutableStateOf(pg.route) }
        var modId by remember(pg.id) { mutableStateOf(pg.moduleId) }
        var layout by remember(pg.id) { mutableStateOf(pg.layoutStyle) }
        var topBar by remember(pg.id) { mutableStateOf(pg.showTopBar) }
        var fab by remember(pg.id) { mutableStateOf(pg.showFab) }
        AlertDialog(
            onDismissRequest = { editingPage = null },
            containerColor = cs.surface,
            title = { Text("Configurar Página / Interfaz", color = cs.primary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Nombre de página") }, singleLine = true)
                    OutlinedTextField(value = route, onValueChange = { route = it }, label = { Text("Ruta") }, singleLine = true)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        spec.modules.forEach { m ->
                            FilterChip(selected = modId == m.id, onClick = { modId = m.id }, label = { Text(m.name) })
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Dashboard Tarjetas", "Lista + Detalle", "Formulario / Wizard", "Consola / Terminal", "Visor Multimedia").forEach { st ->
                            FilterChip(selected = layout == st, onClick = { layout = st }, label = { Text(st) })
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = topBar, onCheckedChange = { topBar = it })
                        Text("Mostrar barra superior", style = MaterialTheme.typography.bodySmall)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = fab, onCheckedChange = { fab = it })
                        Text("Botón flotante (FAB)", style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onUpdatePage(pg.id, title, route, modId, layout, topBar, fab)
                    editingPage = null
                }, colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = InfinityOnGold)) {
                    Text("Guardar")
                }
            },
            dismissButton = { TextButton(onClick = { editingPage = null }) { Text("Cancelar") } }
        )
    }
}
