package com.example.ui.screens.portal

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.data.network.InfinityEnvironmentObserver
import com.example.ui.theme.InfinityOnlineGreen
import com.example.ui.theme.LocalInfinityTokens
import com.example.ui.theme.MonoFontFamily
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class LocalApkEntry(val name: String, val sizeLabel: String, val version: String, val packageName: String, val file: File)
data class CuratedRepoResource(val name: String, val author: String, val url: String, val category: String, val note: String)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PortalRootScreen(
    onBack: () -> Unit,
    onOpenTerminal: () -> Unit,
    onOpenModuleSettings: () -> Unit = {}
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current
    var selectedTab by remember { mutableStateOf(0) }
    val tabs = listOf("Hub de Repositorios", "Catálogo de APKs", "Recursos Valiosos", "Constructor Web")

    val netEnv by InfinityEnvironmentObserver.getInstance(context).networkEnv.collectAsState()

    // Web Builder state
    var portalTitle by remember { mutableStateOf("Infinity Portal Services") }
    var portalTagline by remember { mutableStateOf("Plataforma de Soluciones Digitales y Apps Autónomas") }
    var portalTemplate by remember { mutableStateOf("Portafolio Creativo") }
    var contactEmail by remember { mutableStateOf("soporte@infinityaos.dev") }
    var exportNotice by remember { mutableStateOf<String?>(null) }
    var exportedHtmlFile by remember { mutableStateOf<File?>(null) }

    val saveHtmlCopyLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/html")) { uri ->
        val src = exportedHtmlFile ?: return@rememberLauncherForActivityResult
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    src.inputStream().use { it.copyTo(out) }
                }
                exportNotice = "[✓] Copia HTML exportada al directorio elegido."
            }
        }
    }

    // Real APK Scanner across filesDir
    var localApks by remember { mutableStateOf(scanRealLocalApks(context)) }
    val apkImporter = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            importApkIntoFilesDir(context, uri)
            localApks = scanRealLocalApks(context)
        }
    }

    val communityResources = remember {
        listOf(
            CuratedRepoResource("Shizuku Oficial", "RikkaApps", "https://shizuku.rikka.app/", "Sistema / Binder", "Concede acceso ADB sin root para auditorías"),
            CuratedRepoResource("Android Developers Docs", "Google", "https://developer.android.com/docs", "Documentación", "Guías oficiales Jetpack Compose y Material 3"),
            CuratedRepoResource("Kotlin Releases", "JetBrains", "https://github.com/JetBrains/kotlin/releases", "Compilación", "Herramientas y notas de versión de Kotlin"),
            CuratedRepoResource("MediaPipe Tasks GenAI", "Google AI Edge", "https://ai.google.dev/edge/mediapipe/solutions/genai/llm_inference/android", "IA Local", "Modelos .task y runtime en proceso")
        )
    }
    var resourceNote by remember { mutableStateOf<String?>(null) }

    Scaffold(
        containerColor = cs.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Portal · Pendiente", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = cs.primary)
                        Text("Estado: Pendiente · Vista previa de repositorios y HTML5", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("portal_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Volver", tint = cs.primary)
                    }
                },
                actions = {
                    Surface(
                        color = com.example.ui.theme.InfinityWarningAmber.copy(alpha = 0.18f),
                        shape = CircleShape,
                        border = BorderStroke(1.dp, com.example.ui.theme.InfinityWarningAmber),
                        modifier = Modifier.testTag("portal_pending_badge")
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)) {
                            Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(com.example.ui.theme.InfinityWarningAmber))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Pendiente", style = MaterialTheme.typography.labelSmall, color = com.example.ui.theme.InfinityWarningAmber, fontWeight = FontWeight.Bold)
                        }
                    }
                    IconButton(onClick = onOpenTerminal) {
                        Icon(Icons.Rounded.Terminal, contentDescription = "Terminal", tint = cs.primary)
                    }
                    IconButton(onClick = onOpenModuleSettings, modifier = Modifier.testTag("module_settings_btn_portal")) {
                        Icon(Icons.Rounded.Settings, contentDescription = "Ajustes de Portal", tint = cs.primary)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = cs.surface)
            )
        }
    ) { innerPadding ->
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxSize().padding(innerPadding).testTag("portal_list")
        ) {
            item {
                Surface(
                    color = com.example.ui.theme.InfinityWarningAmber.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, com.example.ui.theme.InfinityWarningAmber.copy(alpha = 0.65f)),
                    modifier = Modifier.fillMaxWidth().testTag("portal_pending_banner")
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(12.dp)) {
                        Icon(Icons.Rounded.HourglassTop, contentDescription = null, tint = com.example.ui.theme.InfinityWarningAmber)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Módulo en Estado: Pendiente", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = com.example.ui.theme.InfinityWarningAmber)
                            Text("Portal permanece marcado como Pendiente conforme a la especificación actual. Conserva acceso de prueba local HTML5 y enlaces seguros.", style = MaterialTheme.typography.bodySmall, color = cs.onSurface)
                        }
                    }
                }
            }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(tabs.size) { index ->
                        val selected = selectedTab == index
                        Surface(
                            color = if (selected) cs.primary else tokens.cardColor,
                            shape = RoundedCornerShape(20.dp),
                            border = BorderStroke(1.dp, if (selected) cs.primary else tokens.borderColor),
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .clickable { selectedTab = index }
                                .testTag("portal_tab_$index")
                        ) {
                            Text(
                                text = tabs[index],
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                color = if (selected) cs.onPrimary else cs.onSurface,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }

            when (selectedTab) {
                0 -> {
                    item {
                        Surface(
                            color = tokens.cardColor,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, cs.primary.copy(alpha = 0.5f))
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text("Hub de Repositorios y Documentación", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = cs.primary)
                                Text("Estado actual de conectividad: ${netEnv.shortSummary()}.", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)

                                HorizontalDivider(color = tokens.borderColor)

                                RepoConnectionRow("GitHub Releases & Repositorios", "Acceso externo vía navegador seguro", netEnv.isConnected)
                                RepoConnectionRow("Google AI Studio Workspace", "Sincronización de configuración local", true)
                                RepoConnectionRow("Android Studio / Gradle", "Empaquetador y linter AST en proceso listo", true)

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    Button(
                                        onClick = {
                                            runCatching {
                                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com")))
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Rounded.OpenInBrowser, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("GitHub", fontWeight = FontWeight.Bold)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            runCatching {
                                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://aistudio.google.com")))
                                            }
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("AI Studio", color = cs.primary)
                                    }
                                }
                            }
                        }
                    }
                }
                1 -> {
                    item {
                        Surface(
                            color = tokens.cardColor,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, tokens.borderColor)
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Catálogo de APKs en filesDir", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = cs.primary)
                                        Text("${localApks.size} paquetes reales en system_apks / studio_builds", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                                    }
                                    IconButton(
                                        onClick = { localApks = scanRealLocalApks(context) },
                                        modifier = Modifier.testTag("portal_rescan_apks_button")
                                    ) {
                                        Icon(Icons.Rounded.Refresh, contentDescription = "Re-escanear APKs", tint = cs.primary)
                                    }
                                }

                                OutlinedButton(
                                    onClick = { apkImporter.launch(arrayOf("application/vnd.android.package-archive", "*/*")) },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Rounded.UploadFile, contentDescription = null, tint = cs.primary, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Importar archivo .APK a system_apks/", color = cs.primary)
                                }

                                HorizontalDivider(color = tokens.borderColor)

                                if (localApks.isEmpty()) {
                                    Text(
                                        text = "No se encontraron archivos .apk en system_apks/ ni studio_builds/. Compila un proyecto en Studio o importa un .apk para gestionarlo aquí.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = cs.onSurfaceVariant
                                    )
                                } else {
                                    localApks.forEach { apk ->
                                        Surface(
                                            color = cs.surface,
                                            shape = RoundedCornerShape(12.dp),
                                            border = BorderStroke(1.dp, tokens.borderColor)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                modifier = Modifier.fillMaxWidth().padding(12.dp)
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                                    Surface(color = cs.primary.copy(alpha = 0.16f), shape = RoundedCornerShape(8.dp), modifier = Modifier.size(42.dp)) {
                                                        Box(contentAlignment = Alignment.Center) {
                                                            Icon(Icons.Rounded.Android, contentDescription = null, tint = cs.primary)
                                                        }
                                                    }
                                                    Spacer(modifier = Modifier.width(10.dp))
                                                    Column {
                                                        Text(apk.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = cs.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                        Text("${apk.packageName} · ${apk.version} · ${apk.sizeLabel}", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                    }
                                                }
                                                Button(
                                                    onClick = {
                                                        runCatching {
                                                            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apk.file)
                                                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                                type = "application/vnd.android.package-archive"
                                                                putExtra(Intent.EXTRA_STREAM, uri)
                                                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                            }
                                                            context.startActivity(Intent.createChooser(shareIntent, "Enviar o abrir APK"))
                                                        }
                                                    },
                                                    colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary),
                                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                                ) {
                                                    Text("Compartir", style = MaterialTheme.typography.labelMedium)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                2 -> {
                    item {
                        Surface(
                            color = tokens.cardColor,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, cs.primary.copy(alpha = 0.5f))
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Recursos y Herramientas Recomendadas", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = cs.primary)
                                Text("Abre enlaces oficiales o guarda su ficha de referencia en filesDir/portal_web/.", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)

                                if (resourceNote != null) {
                                    Text(resourceNote!!, style = MaterialTheme.typography.labelSmall, color = InfinityOnlineGreen)
                                }

                                HorizontalDivider(color = tokens.borderColor)

                                communityResources.forEach { res ->
                                    Surface(
                                        color = cs.surface,
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, tokens.borderColor)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier.fillMaxWidth().padding(12.dp)
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                                Surface(color = cs.primary.copy(alpha = 0.16f), shape = RoundedCornerShape(8.dp), modifier = Modifier.size(44.dp)) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        Icon(Icons.Rounded.Apps, contentDescription = null, tint = cs.primary)
                                                    }
                                                }
                                                Spacer(modifier = Modifier.width(10.dp))
                                                Column {
                                                    Text(res.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = cs.onSurface)
                                                    Text("${res.author} · ${res.category}", style = MaterialTheme.typography.labelSmall, color = cs.primary)
                                                    Text(res.note, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                                                }
                                            }
                                            Row {
                                                IconButton(onClick = {
                                                    val outDir = File(context.filesDir, "portal_web/catalog").apply { mkdirs() }
                                                    val slug = res.name.lowercase().replace(Regex("[^a-z0-9]+"), "_")
                                                    val meta = JSONObject().apply {
                                                        put("name", res.name)
                                                        put("author", res.author)
                                                        put("category", res.category)
                                                        put("url", res.url)
                                                        put("savedAt", SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date()))
                                                    }.toString(2)
                                                    File(outDir, "$slug.json").writeText(meta, Charsets.UTF_8)
                                                    resourceNote = "Ficha guardada en portal_web/catalog/$slug.json"
                                                }) {
                                                    Icon(Icons.Rounded.BookmarkAdd, contentDescription = "Guardar ficha", tint = cs.primary)
                                                }
                                                IconButton(onClick = {
                                                    runCatching {
                                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(res.url)))
                                                    }
                                                }) {
                                                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = "Abrir enlace", tint = cs.primary)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                3 -> {
                    item {
                        Surface(
                            color = tokens.cardColor,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.2.dp, cs.primary.copy(alpha = 0.5f))
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text("Constructor Visual de Portal Web", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = cs.primary)
                                Text("Genera un documento HTML5/CSS3 completo y lo guarda en filesDir/portal_web/index.html.", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)

                                OutlinedTextField(
                                    value = portalTitle,
                                    onValueChange = { portalTitle = it },
                                    label = { Text("Título de la Página") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = portalTagline,
                                    onValueChange = { portalTagline = it },
                                    label = { Text("Lema / Descripción de Servicios") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = contactEmail,
                                    onValueChange = { contactEmail = it },
                                    label = { Text("Correo de Atención a Clientes") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Text("Plantilla de Diseño", style = MaterialTheme.typography.labelLarge, color = cs.onSurface, fontWeight = FontWeight.Bold)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf("Portafolio Creativo", "Tienda de Apps", "Taller de Servicios").forEach { tmpl ->
                                        FilterChip(
                                            selected = portalTemplate == tmpl,
                                            onClick = { portalTemplate = tmpl },
                                            label = { Text(tmpl, style = MaterialTheme.typography.labelSmall) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                    item {
                        Surface(
                            color = tokens.cardColor,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, tokens.borderColor)
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Button(
                                    onClick = {
                                        val dir = File(context.filesDir, "portal_web").apply { mkdirs() }
                                        val outFile = File(dir, "index.html")
                                        val html = generatePortalHtml(portalTitle, portalTagline, portalTemplate, contactEmail)
                                        outFile.writeText(html, Charsets.UTF_8)
                                        exportedHtmlFile = outFile
                                        exportNotice = "[✓] Escrito ${outFile.length()} bytes en filesDir/portal_web/index.html"
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary),
                                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("portal_export_web_button")
                                ) {
                                    Icon(Icons.Rounded.Publish, contentDescription = null)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Exportar y Guardar Portal Web", fontWeight = FontWeight.Bold)
                                }

                                if (exportNotice != null) {
                                    Surface(
                                        color = cs.surface,
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, InfinityOnlineGreen)
                                    ) {
                                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Text(
                                                text = exportNotice!!,
                                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                                                color = InfinityOnlineGreen
                                            )
                                            exportedHtmlFile?.let { htmlFile ->
                                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                                    OutlinedButton(
                                                        onClick = { saveHtmlCopyLauncher.launch("infinity_portal.html") },
                                                        modifier = Modifier.weight(1f)
                                                    ) {
                                                        Text("Guardar copia…", style = MaterialTheme.typography.labelSmall)
                                                    }
                                                    OutlinedButton(
                                                        onClick = {
                                                            runCatching {
                                                                val shareUri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", htmlFile)
                                                                val intent = Intent(Intent.ACTION_SEND).apply {
                                                                    type = "text/html"
                                                                    putExtra(Intent.EXTRA_STREAM, shareUri)
                                                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                                }
                                                                context.startActivity(Intent.createChooser(intent, "Compartir Portal HTML"))
                                                            }
                                                        },
                                                        modifier = Modifier.weight(1f)
                                                    ) {
                                                        Text("Compartir", style = MaterialTheme.typography.labelSmall)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun scanRealLocalApks(context: Context): List<LocalApkEntry> {
    val roots = listOf(
        File(context.filesDir, "system_apks"),
        File(context.filesDir, "studio_builds"),
        File(context.filesDir, "archivo_downloads")
    )
    val files = roots.flatMap { root ->
        if (!root.exists()) emptyList()
        else root.walkTopDown().filter { it.isFile && it.extension.equals("apk", ignoreCase = true) }.toList()
    }.distinctBy { it.absolutePath }.sortedByDescending { it.lastModified() }

    return files.map { file ->
        val archiveInfo = runCatching {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageArchiveInfo(file.absolutePath, PackageManager.GET_META_DATA)
        }.getOrNull()
        val pkgName = archiveInfo?.packageName ?: "archivo.apk"
        val version = archiveInfo?.versionName?.let { "v$it" } ?: "local"
        val sizeKb = file.length() / 1024L
        val sizeLabel = if (sizeKb >= 1024L) "${sizeKb / 1024L} MB" else "$sizeKb KB"
        LocalApkEntry(
            name = file.name,
            sizeLabel = sizeLabel,
            version = version,
            packageName = pkgName,
            file = file
        )
    }
}

private fun importApkIntoFilesDir(context: Context, uri: Uri) {
    runCatching {
        val dir = File(context.filesDir, "system_apks").apply { mkdirs() }
        var displayName = "imported_${System.currentTimeMillis()}.apk"
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                displayName = c.getString(0)?.takeIf { it.isNotBlank() } ?: displayName
            }
        }
        val cleanName = if (displayName.endsWith(".apk", true)) displayName else "$displayName.apk"
        val dest = File(dir, cleanName)
        context.contentResolver.openInputStream(uri)?.use { inp ->
            dest.outputStream().use { out -> inp.copyTo(out) }
        }
    }
}

private fun generatePortalHtml(title: String, tagline: String, template: String, email: String): String {
    fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
    val accent = when (template) {
        "Tienda de Apps" -> "#22C55E"
        "Taller de Servicios" -> "#38BDF8"
        else -> "#FFD400"
    }
    return """
        <!DOCTYPE html>
        <html lang="es">
        <head>
          <meta charset="utf-8" />
          <meta name="viewport" content="width=device-width, initial-scale=1.0" />
          <title>${esc(title)}</title>
          <style>
            :root { --accent: $accent; --bg: #0C0910; --card: #15101D; --text: #F5F2FA; --muted: #9F96B5; }
            body { margin: 0; font-family: system-ui, -apple-system, sans-serif; background: var(--bg); color: var(--text); line-height: 1.5; }
            header { padding: 48px 20px; text-align: center; border-bottom: 1px solid #2E2440; background: radial-gradient(circle at top, rgba(255,212,0,0.12), transparent); }
            h1 { color: var(--accent); margin: 0 0 12px; font-size: 2rem; }
            p.tagline { color: var(--muted); max-width: 640px; margin: 0 auto 20px; }
            .badge { display: inline-block; padding: 6px 14px; border-radius: 999px; border: 1px solid var(--accent); color: var(--accent); font-size: 0.85rem; }
            main { max-width: 880px; margin: 32px auto; padding: 0 20px; display: grid; gap: 16px; }
            .card { background: var(--card); border: 1px solid #2E2440; border-radius: 16px; padding: 20px; }
            a.cta { display: inline-block; background: var(--accent); color: #120E18; padding: 10px 18px; border-radius: 10px; font-weight: 700; text-decoration: none; }
            footer { text-align: center; color: var(--muted); padding: 24px; font-size: 0.85rem; }
          </style>
        </head>
        <body>
          <header>
            <span class="badge">${esc(template)}</span>
            <h1>${esc(title)}</h1>
            <p class="tagline">${esc(tagline)}</p>
            <a class="cta" href="mailto:${esc(email)}">Contacto directo</a>
          </header>
          <main>
            <section class="card">
              <h2>Catálogo y Servicios</h2>
              <p>Portal generado localmente desde Infinity OS Studio sin servidores externos.</p>
            </section>
            <section class="card">
              <h2>Atención a Clientes</h2>
              <p>Escríbenos a <strong>${esc(email)}</strong> para soporte o descargas verificadas.</p>
            </section>
          </main>
          <footer>Generado localmente con Infinity Portal Web</footer>
        </body>
        </html>
    """.trimIndent()
}

@Composable
private fun RepoConnectionRow(title: String, subtitle: String, isConnected: Boolean) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current
    Surface(
        color = cs.surface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, tokens.borderColor),
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.padding(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(
                    imageVector = if (isConnected) Icons.Rounded.CheckCircle else Icons.Rounded.Info,
                    contentDescription = null,
                    tint = if (isConnected) InfinityOnlineGreen else cs.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = cs.onSurface)
                    Text(subtitle, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                }
            }
            Surface(
                color = (if (isConnected) InfinityOnlineGreen else cs.primary).copy(alpha = 0.16f),
                shape = RoundedCornerShape(6.dp)
            ) {
                Text(
                    text = if (isConnected) "Disponible" else "Sin red",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isConnected) InfinityOnlineGreen else cs.primary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }
    }
}
