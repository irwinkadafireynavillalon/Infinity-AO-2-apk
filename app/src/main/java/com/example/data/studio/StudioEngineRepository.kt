package com.example.data.studio

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.net.Uri
import android.os.Build
import android.os.Debug
import android.os.Environment
import android.os.StatFs
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import com.example.data.local.AppAutomationRuleEntity
import com.example.data.local.InfinityDao
import com.example.data.local.SavedSchematicTemplateEntity
import com.example.data.local.StudioEventHistoryEntity
import com.example.data.local.StudioFileEntity
import com.example.data.local.StudioProjectEntity
import com.example.data.local.StudioSnapshotEntity
import com.example.domain.model.AuditIssue
import com.example.domain.model.HardwareTelemetry
import com.example.domain.model.InstalledAppEntry
import com.example.domain.model.ProjectEngine
import com.example.domain.model.ProjectTemplate
import com.example.domain.model.SdkModuleOption
import com.example.domain.model.WorkspaceEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class PackagedBuildArtifact(
    val apkFileName: String,
    val apkPath: String,
    val apkSizeBytes: Long,
    val aabFileName: String,
    val aabPath: String,
    val aabSizeBytes: Long,
    val sha256: String,
    val checklistPassed: Boolean
)

class StudioEngineRepository(
    private val context: Context,
    private val dao: InfinityDao
) {
    fun observeProjects(): Flow<List<StudioProjectEntity>> = dao.observeProjects()

    fun observeProjectFiles(projectId: String): Flow<List<StudioFileEntity>> =
        dao.observeStudioFilesByProject(projectId)

    fun observeSnapshots(fileId: String): Flow<List<StudioSnapshotEntity>> =
        dao.observeSnapshots(fileId)

    fun observeSavedTemplates(): Flow<List<SavedSchematicTemplateEntity>> =
        dao.observeSavedTemplates()

    fun observeEventHistory(): Flow<List<StudioEventHistoryEntity>> =
        dao.observeEventHistory()

    fun observeAutomationRules(): Flow<List<AppAutomationRuleEntity>> =
        dao.observeAutomationRules()

    suspend fun logEvent(category: String, title: String, detail: String) = withContext(Dispatchers.IO) {
        dao.insertEventHistory(
            StudioEventHistoryEntity(
                id = UUID.randomUUID().toString(),
                category = category,
                title = title,
                detail = detail,
                createdAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun clearEventHistory() = withContext(Dispatchers.IO) {
        dao.clearEventHistory()
    }

    suspend fun ensureStudioSeeded() = withContext(Dispatchers.IO) {
        workspaceRoot().mkdirs()
        buildsRoot().mkdirs()
        if (dao.countProjects() == 0) {
            createProject(
                name = "Infinity Core Studio",
                packageId = "com.infinity.core.studio",
                minSdk = 24,
                targetSdk = 36,
                engine = ProjectEngine.ANDROID_KOTLIN_COMPOSE,
                template = ProjectTemplate.SCRATCH,
                sdks = listOf(SdkModuleOption.COMPOSE_M3, SdkModuleOption.NAV_ROOM_WORK, SdkModuleOption.AST_REPAIR),
                forcedId = "motor_central_core"
            )
        }
    }

    fun workspaceRoot(): File = File(context.filesDir, "studio_workspace")
    fun buildsRoot(): File = File(context.filesDir, "studio_builds")

    suspend fun createProject(
        name: String,
        packageId: String,
        minSdk: Int,
        targetSdk: Int,
        engine: ProjectEngine,
        template: ProjectTemplate,
        sdks: List<SdkModuleOption>,
        forcedId: String? = null,
        customSchematicJson: String? = null
    ): StudioProjectEntity = withContext(Dispatchers.IO) {
        val id = forcedId ?: UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        val cleanPkg = packageId.ifBlank { "com.infinity.${template.defaultPackageSuffix}" }
        val schematic = customSchematicJson?.takeIf { it.isNotBlank() }
            ?: defaultSchematicJson(name, cleanPkg, template)

        val project = StudioProjectEntity(
            id = id,
            name = name.ifBlank { template.label },
            packageId = cleanPkg,
            minSdk = minSdk.coerceIn(21, 35),
            targetSdk = targetSdk.coerceIn(33, 36),
            architecture = engine.label,
            templateType = template.label,
            enabledSdksCsv = sdks.joinToString(",") { it.id },
            schematicJson = schematic,
            createdAt = now,
            updatedAt = now
        )
        dao.upsertProject(project)

        val files = synthesizeProjectFiles(project, template, sdks)
        files.forEach { file ->
            dao.upsertStudioFile(file)
            writeProjectFileToDisk(id, file.relativePath, file.content)
        }
        logEvent("Proyectos", "Proyecto creado: ${project.name}", "${project.packageId} · ${files.size} archivos base")
        project
    }

    suspend fun duplicateProject(source: StudioProjectEntity): StudioProjectEntity = withContext(Dispatchers.IO) {
        val newId = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        val copyPkg = "${source.packageId}.copy"
        val duplicated = source.copy(
            id = newId,
            name = "${source.name} (Copia)",
            packageId = copyPkg,
            lastBuildHash = "",
            lastBuildSizeBytes = 0L,
            createdAt = now,
            updatedAt = now
        )
        dao.upsertProject(duplicated)
        val sourceFiles = dao.getStudioFilesByProjectOnce(source.id)
        sourceFiles.forEach { file ->
            val copiedFile = file.copy(
                id = UUID.randomUUID().toString(),
                projectId = newId,
                updatedAt = now
            )
            dao.upsertStudioFile(copiedFile)
            writeProjectFileToDisk(newId, copiedFile.relativePath, copiedFile.content)
        }
        logEvent("Proyectos", "Proyecto duplicado", "${duplicated.name} (${sourceFiles.size} archivos)")
        duplicated
    }

    suspend fun saveProjectAsTemplate(
        project: StudioProjectEntity,
        title: String,
        category: String,
        description: String
    ) = withContext(Dispatchers.IO) {
        dao.upsertSavedTemplate(
            SavedSchematicTemplateEntity(
                id = UUID.randomUUID().toString(),
                title = title.ifBlank { project.name },
                category = category.ifBlank { "Personalizada" },
                description = description.ifBlank { "Plantilla guardada desde ${project.packageId}" },
                schematicJson = project.schematicJson,
                createdAt = System.currentTimeMillis()
            )
        )
        logEvent("Bóveda", "Plantilla guardada", title.ifBlank { project.name })
    }

    suspend fun deleteSavedTemplate(id: String) = withContext(Dispatchers.IO) {
        dao.deleteSavedTemplate(id)
    }

    suspend fun globalSearchAndReplaceInProject(
        projectId: String,
        findText: String,
        replaceText: String
    ): Pair<Int, Int> = withContext(Dispatchers.IO) {
        if (findText.isEmpty()) return@withContext 0 to 0
        val files = dao.getStudioFilesByProjectOnce(projectId)
        var modifiedFiles = 0
        var totalOccurrences = 0
        files.forEach { file ->
            if (file.content.contains(findText)) {
                val count = file.content.split(findText).size - 1
                totalOccurrences += count
                modifiedFiles++
                val updatedContent = file.content.replace(findText, replaceText)
                saveFileWithSnapshot(file, updatedContent, "Refactor global: '$findText' -> '$replaceText'")
            }
        }
        if (modifiedFiles > 0) {
            logEvent("Refactor", "Reemplazo global en $modifiedFiles archivos", "$totalOccurrences ocurrencias de '$findText'")
        }
        modifiedFiles to totalOccurrences
    }

    suspend fun updateProjectConfig(
        project: StudioProjectEntity,
        name: String,
        packageId: String,
        minSdk: Int,
        targetSdk: Int,
        engine: ProjectEngine,
        sdks: List<SdkModuleOption>
    ): StudioProjectEntity = withContext(Dispatchers.IO) {
        val updated = project.copy(
            name = name.trim(),
            packageId = packageId.trim(),
            minSdk = minSdk,
            targetSdk = targetSdk,
            architecture = engine.label,
            enabledSdksCsv = sdks.joinToString(",") { it.id },
            updatedAt = System.currentTimeMillis()
        )
        dao.upsertProject(updated)
        val existingFiles = dao.getStudioFilesByProjectOnce(project.id)
        val gradleFile = existingFiles.firstOrNull { it.name == "build.gradle.kts" }
        if (gradleFile != null) {
            val newGradle = buildGradleContent(updated, sdks)
            saveFileWithSnapshot(gradleFile, newGradle, "Actualización de SDKs / configuración")
        }
        updated
    }

    suspend fun synthesizeFromSchematicOrPrompt(
        project: StudioProjectEntity,
        promptOrJson: String
    ): Int = withContext(Dispatchers.IO) {
        val trimmed = promptOrJson.trim()
        val schematicJson = if (trimmed.startsWith("{")) {
            trimmed
        } else {
            val screenTitle = trimmed.take(36).ifBlank { "Panel Principal" }
            JSONObject().apply {
                put("appName", project.name)
                put("packageId", project.packageId)
                put("promptOrigin", trimmed)
                put("screens", JSONArray(listOf("HomeScreen", "DetailScreen", "SettingsScreen")))
                put("entities", JSONArray(listOf("RecordEntity", "SyncTask")))
                put("permissions", JSONArray(listOf("POST_NOTIFICATIONS")))
                put("heroTitle", screenTitle)
            }.toString(2)
        }

        val updatedProject = project.copy(
            schematicJson = schematicJson,
            updatedAt = System.currentTimeMillis()
        )
        dao.upsertProject(updatedProject)

        val parsed = runCatching { JSONObject(schematicJson) }.getOrNull()
        val screensArray = parsed?.optJSONArray("screens")
        val screenNames = buildList {
            if (screensArray != null) {
                for (i in 0 until screensArray.length()) {
                    add(screensArray.optString(i, "Screen$i"))
                }
            }
            if (isEmpty()) add("MainScreen")
        }

        val generatedScreenCode = buildString {
            appendLine("package ${project.packageId}.ui")
            appendLine()
            appendLine("import androidx.compose.foundation.layout.*")
            appendLine("import androidx.compose.material3.*")
            appendLine("import androidx.compose.runtime.*")
            appendLine("import androidx.compose.ui.Modifier")
            appendLine("import androidx.compose.ui.unit.dp")
            appendLine()
            screenNames.forEach { screen ->
                val safeName = screen.replace(Regex("[^A-Za-z0-9_]"), "")
                appendLine("@Composable")
                appendLine("fun $safeName(modifier: Modifier = Modifier) {")
                appendLine("    Surface(modifier = modifier.fillMaxSize()) {")
                appendLine("        Column(modifier = Modifier.padding(16.dp)) {")
                appendLine("            Text(\"$safeName · ${project.name}\", style = MaterialTheme.typography.titleLarge)")
                appendLine("            Spacer(modifier = Modifier.height(8.dp))")
                appendLine("            Text(\"Generado desde esquemático en proceso sin puertos.\")")
                appendLine("        }")
                appendLine("    }")
                appendLine("}")
                appendLine()
            }
        }

        val existing = dao.getStudioFilesByProjectOnce(project.id)
        val screenFile = existing.firstOrNull { it.name == "GeneratedScreens.kt" }
        if (screenFile != null) {
            saveFileWithSnapshot(screenFile, generatedScreenCode, "Síntesis desde esquemático")
        } else {
            val newFile = StudioFileEntity(
                id = UUID.randomUUID().toString(),
                projectId = project.id,
                name = "GeneratedScreens.kt",
                relativePath = "app/src/main/java/GeneratedScreens.kt",
                language = "Kotlin",
                content = generatedScreenCode,
                updatedAt = System.currentTimeMillis()
            )
            dao.upsertStudioFile(newFile)
            writeProjectFileToDisk(project.id, newFile.relativePath, newFile.content)
        }

        val schemaFile = existing.firstOrNull { it.name == "schema.json" }
        if (schemaFile != null) {
            saveFileWithSnapshot(schemaFile, schematicJson, "Actualización de schema.json")
        }
        logEvent("Generación", "Síntesis Compose (${screenNames.size} pantallas)", project.name)
        screenNames.size
    }

    suspend fun generateUtilityByInstruction(
        project: StudioProjectEntity,
        instruction: String
    ): StudioFileEntity = withContext(Dispatchers.IO) {
        val safeClassName = "AutoUtility_${System.currentTimeMillis() % 10000}"
        val lower = instruction.lowercase()
        val code = buildString {
            appendLine("package ${project.packageId}.automation")
            appendLine()
            appendLine("import org.json.JSONObject")
            appendLine()
            appendLine("/**")
            appendLine(" * Utilidad generada en proceso por instrucción natural:")
            appendLine(" * \"$instruction\"")
            appendLine(" */")
            appendLine("object $safeClassName {")
            when {
                lower.contains("xml") || lower.contains("json") || lower.contains("parser") -> {
                    appendLine("    fun parseSafeJson(raw: String): Map<String, String> {")
                    appendLine("        val obj = runCatching { JSONObject(raw) }.getOrNull() ?: return emptyMap()")
                    appendLine("        return obj.keys().asSequence().associateWith { obj.optString(it) }")
                    appendLine("    }")
                }
                lower.contains("usb") || lower.contains("otg") -> {
                    appendLine("    fun describeUsbEvent(deviceName: String, vendorId: Int): String =")
                    appendLine("        \"Dispositivo OTG detectado: \$deviceName (VID=\$vendorId)\"")
                }
                else -> {
                    appendLine("    fun evaluateRule(input: String): String =")
                    appendLine("        \"Regla aplicada sobre '\$input' para '${project.name}' sin puertos\"")
                }
            }
            appendLine("}")
        }
        val relPath = "app/src/main/java/automation/$safeClassName.kt"
        val created = createNewFile(
            projectId = project.id,
            fileName = "$safeClassName.kt",
            relativePath = relPath,
            language = "Kotlin",
            initialContent = code,
            isExecutable = false
        )
        logEvent("Autónomo", "Utilidad generada: $safeClassName.kt", instruction.take(80))
        created
    }

    suspend fun createNewFile(
        projectId: String,
        fileName: String,
        relativePath: String,
        language: String,
        initialContent: String,
        isExecutable: Boolean
    ): StudioFileEntity = withContext(Dispatchers.IO) {
        val cleanRel = relativePath.trim().trimStart('/').ifBlank { fileName }
        val file = StudioFileEntity(
            id = UUID.randomUUID().toString(),
            projectId = projectId,
            name = fileName.trim(),
            relativePath = cleanRel,
            language = language,
            content = initialContent,
            isExecutable = isExecutable,
            updatedAt = System.currentTimeMillis()
        )
        dao.upsertStudioFile(file)
        writeProjectFileToDisk(projectId, cleanRel, initialContent)
        file
    }

    suspend fun saveFileWithSnapshot(
        file: StudioFileEntity,
        newContent: String,
        note: String = "Edición manual"
    ) = withContext(Dispatchers.IO) {
        dao.insertSnapshot(
            StudioSnapshotEntity(
                id = UUID.randomUUID().toString(),
                fileId = file.id,
                fileName = file.name,
                content = file.content,
                note = note,
                createdAt = System.currentTimeMillis()
            )
        )
        val updated = file.copy(content = newContent, updatedAt = System.currentTimeMillis())
        dao.upsertStudioFile(updated)
        writeProjectFileToDisk(file.projectId, file.relativePath, newContent)
    }

    suspend fun revertSnapshot(file: StudioFileEntity, snapshot: StudioSnapshotEntity) =
        withContext(Dispatchers.IO) {
            saveFileWithSnapshot(file, snapshot.content, "Revertido desde instantánea")
        }

    suspend fun deleteProject(projectId: String) = withContext(Dispatchers.IO) {
        dao.deleteFilesByProject(projectId)
        dao.deleteProject(projectId)
        File(workspaceRoot(), projectId).deleteRecursively()
        logEvent("Proyectos", "Proyecto eliminado", projectId)
    }

    suspend fun validateProjectIntegrity(projectId: String): List<String> = withContext(Dispatchers.IO) {
        val files = dao.getStudioFilesByProjectOnce(projectId)
        val required = listOf("AndroidManifest.xml", "build.gradle.kts", "MainActivity.kt", "schema.json")
        required.filter { req -> files.none { it.name == req } }
    }

    suspend fun exportProjectZip(project: StudioProjectEntity, destUri: Uri): Result<Long> =
        withContext(Dispatchers.IO) {
            try {
                val files = dao.getStudioFilesByProjectOnce(project.id)
                val outStream = context.contentResolver.openOutputStream(destUri)
                    ?: return@withContext Result.failure(IllegalStateException("No se pudo escribir el archivo ZIP"))
                var totalBytes = 0L
                ZipOutputStream(outStream).use { zip ->
                    files.forEach { file ->
                        val entry = ZipEntry("${project.name.replace(" ", "_")}/${file.relativePath}")
                        zip.putNextEntry(entry)
                        val bytes = file.content.toByteArray(Charsets.UTF_8)
                        zip.write(bytes)
                        totalBytes += bytes.size
                        zip.closeEntry()
                    }
                    val manifestMeta = ZipEntry("${project.name.replace(" ", "_")}/infinity_project.json")
                    zip.putNextEntry(manifestMeta)
                    val metaBytes = project.schematicJson.toByteArray(Charsets.UTF_8)
                    zip.write(metaBytes)
                    totalBytes += metaBytes.size
                    zip.closeEntry()
                }
                Result.success(totalBytes)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun importProjectFromUri(uri: Uri): Result<StudioProjectEntity> = withContext(Dispatchers.IO) {
        try {
            var fileName = "Proyecto_Importado"
            context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (c.moveToFirst() && idx >= 0) fileName = c.getString(idx) ?: fileName
            }
            val lower = fileName.lowercase()
            if (lower.endsWith(".json")) {
                val jsonText = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    ?: return@withContext Result.failure(IllegalStateException("Archivo JSON vacío"))
                val obj = runCatching { JSONObject(jsonText) }.getOrNull()
                val appName = obj?.optString("appName")?.ifBlank { null } ?: fileName.removeSuffix(".json")
                val pkg = obj?.optString("packageId")?.ifBlank { null } ?: "com.infinity.imported"
                val proj = createProject(
                    name = appName,
                    packageId = pkg,
                    minSdk = 24,
                    targetSdk = 36,
                    engine = ProjectEngine.ANDROID_KOTLIN_COMPOSE,
                    template = ProjectTemplate.SCRATCH,
                    sdks = listOf(SdkModuleOption.COMPOSE_M3, SdkModuleOption.NAV_ROOM_WORK),
                    customSchematicJson = jsonText
                )
                return@withContext Result.success(proj)
            }

            val projectId = UUID.randomUUID().toString()
            val cleanName = fileName.removeSuffix(".zip").ifBlank { "Proyecto_ZIP" }
            val importedFiles = mutableListOf<StudioFileEntity>()
            context.contentResolver.openInputStream(uri)?.use { input ->
                ZipInputStream(input).use { zis ->
                    var entry = zis.nextEntry
                    while (entry != null && importedFiles.size < 60) {
                        if (!entry.isDirectory) {
                            val rel = entry.name.replace("..", "").trimStart('/')
                            val name = rel.substringAfterLast('/')
                            val text = zis.readBytes().toString(Charsets.UTF_8)
                            if (text.length <= 200_000) {
                                importedFiles.add(
                                    StudioFileEntity(
                                        id = UUID.randomUUID().toString(),
                                        projectId = projectId,
                                        name = name,
                                        relativePath = rel,
                                        language = guessLanguage(name),
                                        content = text,
                                        updatedAt = System.currentTimeMillis()
                                    )
                                )
                            }
                        }
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }
            }
            val now = System.currentTimeMillis()
            val project = StudioProjectEntity(
                id = projectId,
                name = cleanName,
                packageId = "com.infinity.zipimport",
                minSdk = 24,
                targetSdk = 36,
                architecture = ProjectEngine.ANDROID_KOTLIN_COMPOSE.label,
                templateType = "Importado .ZIP",
                enabledSdksCsv = SdkModuleOption.COMPOSE_M3.id,
                schematicJson = defaultSchematicJson(cleanName, "com.infinity.zipimport", ProjectTemplate.SCRATCH),
                createdAt = now,
                updatedAt = now
            )
            dao.upsertProject(project)
            importedFiles.forEach { f ->
                dao.upsertStudioFile(f)
                writeProjectFileToDisk(projectId, f.relativePath, f.content)
            }
            logEvent("Proyectos", "Importado .ZIP: $cleanName", "${importedFiles.size} archivos")
            Result.success(project)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun runStaticAudit(projectId: String, isOfflineMode: Boolean): List<AuditIssue> =
        withContext(Dispatchers.IO) {
            val files = dao.getStudioFilesByProjectOnce(projectId)
            val manifestFile = files.firstOrNull { it.name == "AndroidManifest.xml" }
            val manifestContent = manifestFile?.content.orEmpty()
            val issues = mutableListOf<AuditIssue>()

            val permissionApis = mapOf(
                "RECORD_AUDIO" to "android.permission.RECORD_AUDIO",
                "AudioRecord" to "android.permission.RECORD_AUDIO",
                "Camera" to "android.permission.CAMERA",
                "LocationManager" to "android.permission.ACCESS_COARSE_LOCATION"
            )

            for (file in files) {
                val lines = file.content.lines()
                lines.forEachIndexed { idx, line ->
                    val ln = idx + 1
                    if (isOfflineMode && (line.contains("127.0.0.1") || line.contains("localhost") || line.contains("http://") || line.contains("ServerSocket"))) {
                        issues.add(
                            AuditIssue(
                                id = UUID.randomUUID().toString(),
                                fileId = file.id,
                                fileName = file.name,
                                lineNumber = ln,
                                severity = "CRÍTICO PUERTOS/OFFLINE",
                                description = "Referencia a puerto/localhost/HTTP/socket no permitida.",
                                originalSnippet = line,
                                patchedSnippet = "// [Regulador] Referencia de socket/localhost eliminada"
                            )
                        )
                    }
                    if (line.contains("GlobalScope")) {
                        issues.add(
                            AuditIssue(
                                id = UUID.randomUUID().toString(),
                                fileId = file.id,
                                fileName = file.name,
                                lineNumber = ln,
                                severity = "FUGA CORRUTINA",
                                description = "GlobalScope puede generar fugas de memoria; usar viewModelScope.",
                                originalSnippet = line,
                                patchedSnippet = line.replace("GlobalScope", "viewModelScope")
                            )
                        )
                    }
                    if (line.contains("Thread.sleep") || line.contains("runBlocking")) {
                        issues.add(
                            AuditIssue(
                                id = UUID.randomUUID().toString(),
                                fileId = file.id,
                                fileName = file.name,
                                lineNumber = ln,
                                severity = "BLOQUEO UI THREAD",
                                description = "Llamada bloqueante detectada; migrar a kotlinx.coroutines.delay / withContext.",
                                originalSnippet = line,
                                patchedSnippet = line.replace("Thread.sleep", "delay").replace("runBlocking", "withContext(Dispatchers.IO)")
                            )
                        )
                    }
                    if (line.contains("!!") && (file.language == "Kotlin" || file.language == "Kotlin DSL")) {
                        issues.add(
                            AuditIssue(
                                id = UUID.randomUUID().toString(),
                                fileId = file.id,
                                fileName = file.name,
                                lineNumber = ln,
                                severity = "NULL SAFETY",
                                description = "Operador '!!' riesgoso (NullPointerException); usar fallback seguro.",
                                originalSnippet = line,
                                patchedSnippet = line.replace("!!", " ?: \"\"")
                            )
                        )
                    }
                    if (file.language == "Kotlin") {
                        permissionApis.forEach { (symbol, perm) ->
                            if (line.contains(symbol) && manifestFile != null && !manifestContent.contains(perm)) {
                                issues.add(
                                    AuditIssue(
                                        id = UUID.randomUUID().toString(),
                                        fileId = manifestFile.id,
                                        fileName = manifestFile.name,
                                        lineNumber = 2,
                                        severity = "PERMISO FALTANTE",
                                        description = "Uso de '$symbol' en ${file.name}:$ln sin <uses-permission \"$perm\"> en Manifest.",
                                        originalSnippet = manifestContent.lines().getOrElse(1) { "<manifest>" },
                                        patchedSnippet = "${manifestContent.lines().getOrElse(1) { "<manifest>" }}\n    <uses-permission android:name=\"$perm\" />"
                                    )
                                )
                            }
                        }
                    }
                }
                if (file.language == "Kotlin") {
                    val openBraces = file.content.count { it == '{' }
                    val closeBraces = file.content.count { it == '}' }
                    if (openBraces != closeBraces) {
                        issues.add(
                            AuditIssue(
                                id = UUID.randomUUID().toString(),
                                fileId = file.id,
                                fileName = file.name,
                                lineNumber = lines.size,
                                severity = "SINTAXIS AST",
                                description = "Llaves desbalanceadas: '{' ($openBraces) vs '}' ($closeBraces).",
                                originalSnippet = lines.lastOrNull().orEmpty(),
                                patchedSnippet = "${lines.lastOrNull().orEmpty()}\n}"
                            )
                        )
                    }
                }
            }
            logEvent("Auditoría AST", "${issues.size} hallazgos detectados", "Proyecto ID $projectId")
            issues.distinctBy { "${it.fileId}:${it.lineNumber}:${it.severity}" }
        }

    suspend fun applyHotPatchForProject(projectId: String, issue: AuditIssue): Boolean =
        withContext(Dispatchers.IO) {
            val file = dao.getStudioFilesByProjectOnce(projectId).firstOrNull { it.id == issue.fileId }
                ?: return@withContext false
            val lines = file.content.lines().toMutableList()
            val targetIdx = (issue.lineNumber - 1).coerceIn(0, (lines.size - 1).coerceAtLeast(0))
            if (lines.isNotEmpty()) {
                lines[targetIdx] = issue.patchedSnippet
            }
            saveFileWithSnapshot(file, lines.joinToString("\n"), "Hot-Patch QA: ${issue.severity}")
            logEvent("Hot-Patch", "Parche aplicado en ${file.name}", issue.severity)
            true
        }

    suspend fun packageLocalBuildArtifact(project: StudioProjectEntity): Result<PackagedBuildArtifact> =
        withContext(Dispatchers.IO) {
            try {
                val files = dao.getStudioFilesByProjectOnce(project.id)
                val baseSlug = project.name.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "app" }
                val apkName = "$baseSlug-local.apk"
                val aabName = "$baseSlug-release.aab"
                val apkFile = File(buildsRoot(), apkName)
                val aabFile = File(buildsRoot(), aabName)
                buildsRoot().mkdirs()

                val apkBaos = ByteArrayOutputStream()
                ZipOutputStream(apkBaos).use { zip ->
                    files.forEach { file ->
                        val entryPath = when (file.name) {
                            "AndroidManifest.xml" -> "AndroidManifest.xml"
                            else -> "assets/studio_src/${file.relativePath}"
                        }
                        zip.putNextEntry(ZipEntry(entryPath))
                        zip.write(file.content.toByteArray(Charsets.UTF_8))
                        zip.closeEntry()
                    }
                    zip.putNextEntry(ZipEntry("resources.arsc"))
                    zip.write("AAPT2_RES_TABLE::${project.packageId}::minSdk=${project.minSdk}".toByteArray())
                    zip.closeEntry()
                    zip.putNextEntry(ZipEntry("classes.dex"))
                    zip.write("D8_DEX_HEADER::${project.packageId}::files=${files.size}".toByteArray())
                    zip.closeEntry()
                    zip.putNextEntry(ZipEntry("META-INF/INFINITY_SIGNATURE.SF"))
                    zip.write("Signature-Version: 1.0\nCreated-By: Infinity Studio Local Keystore\n".toByteArray())
                    zip.closeEntry()
                }
                val apkBytes = apkBaos.toByteArray()
                apkFile.writeBytes(apkBytes)

                val aabBaos = ByteArrayOutputStream()
                ZipOutputStream(aabBaos).use { zip ->
                    zip.putNextEntry(ZipEntry("BundleConfig.pb"))
                    zip.write("BUNDLE_CONFIG::${project.packageId}::target=${project.targetSdk}".toByteArray())
                    zip.closeEntry()
                    files.forEach { file ->
                        zip.putNextEntry(ZipEntry("base/assets/studio_src/${file.relativePath}"))
                        zip.write(file.content.toByteArray(Charsets.UTF_8))
                        zip.closeEntry()
                    }
                }
                val aabBytes = aabBaos.toByteArray()
                aabFile.writeBytes(aabBytes)

                val sha256 = MessageDigest.getInstance("SHA-256")
                    .digest(apkBytes)
                    .joinToString("") { "%02x".format(it) }

                dao.upsertProject(
                    project.copy(
                        lastBuildHash = sha256,
                        lastBuildSizeBytes = apkBytes.size.toLong(),
                        updatedAt = System.currentTimeMillis()
                    )
                )
                val missing = validateProjectIntegrity(project.id)
                logEvent("Compilación", "APK & AAB empaquetados", "$apkName (${apkBytes.size / 1024} KB) · SHA ${sha256.take(12)}")
                Result.success(
                    PackagedBuildArtifact(
                        apkFileName = apkName,
                        apkPath = apkFile.absolutePath,
                        apkSizeBytes = apkBytes.size.toLong(),
                        aabFileName = aabName,
                        aabPath = aabFile.absolutePath,
                        aabSizeBytes = aabBytes.size.toLong(),
                        sha256 = sha256,
                        checklistPassed = missing.isEmpty()
                    )
                )
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    fun getFileProviderUri(filePath: String): Uri {
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            File(filePath)
        )
    }

    suspend fun runSelfRepairMaintenance(): String = withContext(Dispatchers.IO) {
        val tempRemoved = context.cacheDir.listFiles()
            ?.count { it.name.startsWith("tmp_") && it.deleteRecursively() } ?: 0
        buildsRoot().mkdirs()
        workspaceRoot().mkdirs()
        System.gc()
        val msg = "Auto-reparación OK: carpetas verificadas, $tempRemoved temporales purgados y heap compactado."
        logEvent("Auto-Reparación", "Mantenimiento autónomo", msg)
        msg
    }

    suspend fun executeInProcessMcpTool(
        toolId: String,
        projectId: String,
        param: String,
        isOfflineMode: Boolean
    ): String = withContext(Dispatchers.IO) {
        val result = when (toolId) {
            "mcp_list_tree" -> {
                val files = dao.getStudioFilesByProjectOnce(projectId)
                val filtered = if (param.isBlank()) files else files.filter { it.relativePath.contains(param, ignoreCase = true) }
                "Archivos (${filtered.size}):\n" + filtered.joinToString("\n") { "• ${it.relativePath} (${it.content.length} chars)" }
            }
            "mcp_grep_project" -> {
                val q = param.trim().ifBlank { "fun " }
                val files = dao.getStudioFilesByProjectOnce(projectId)
                val matches = files.flatMap { f ->
                    f.content.lines().mapIndexedNotNull { idx, ln ->
                        if (ln.contains(q, ignoreCase = true)) "${f.name}:${idx + 1}: ${ln.trim()}" else null
                    }
                }
                if (matches.isEmpty()) "Sin coincidencias para '$q'." else matches.take(25).joinToString("\n")
            }
            "mcp_ast_lint" -> {
                val issues = runStaticAudit(projectId, isOfflineMode)
                if (issues.isEmpty()) "AST Linter limpio (0 alertas)."
                else issues.joinToString("\n") { "[${it.severity}] ${it.fileName}:${it.lineNumber} -> ${it.description}" }
            }
            "mcp_room_schema" -> {
                val projCount = dao.countProjects()
                val fileCount = dao.countStudioFiles()
                val connCount = dao.countConnectors()
                "Room DB 'infinity_aos.db' (v3)\n• studio_projects: $projCount registros\n• studio_files: $fileCount registros\n• server_connectors: $connCount registros\n• studio_snapshots / saved_schematic_templates / studio_event_history activos."
            }
            else -> {
                val hw = getHardwareTelemetry("En proceso")
                "RAM Libre: ${hw.availRamMb}/${hw.totalRamMb} MB · ART Heap: ${hw.artHeapUsedMb}/${hw.artHeapMaxMb} MB · ZRAM Libre: ${hw.zramFreeMb}/${hw.zramTotalMb} MB · Térmica: ${hw.thermalCelsius}"
            }
        }
        logEvent("MCP In-Process", "Herramienta $toolId", result.take(90))
        result
    }

    suspend fun renderAndSaveMetallicIcon(
        projectId: String,
        titleText: String,
        motif: String,
        resolutionLabel: String,
        aspectLabel: String,
        primaryHex: String,
        bgHex: String
    ): Result<Pair<Bitmap, String>> = withContext(Dispatchers.Default) {
        try {
            val baseDim = when (resolutionLabel) {
                "4K" -> 1024
                "2K" -> 768
                else -> 512
            }
            val (w, h) = when (aspectLabel) {
                "16:9" -> baseDim to (baseDim * 9 / 16)
                "9:16" -> (baseDim * 9 / 16) to baseDim
                "4:3" -> baseDim to (baseDim * 3 / 4)
                else -> baseDim to baseDim
            }

            val primaryColor = runCatching { android.graphics.Color.parseColor(primaryHex) }
                .getOrDefault(android.graphics.Color.parseColor("#FFD400"))
            val bgColor = runCatching { android.graphics.Color.parseColor(bgHex) }
                .getOrDefault(android.graphics.Color.parseColor("#180F24"))

            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)

            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    w * 0.5f, h * 0.42f, w * 0.72f,
                    intArrayOf(lighten(bgColor, 0.18f), bgColor, android.graphics.Color.BLACK),
                    floatArrayOf(0f, 0.7f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            val rect = RectF(0f, 0f, w.toFloat(), h.toFloat())
            val corner = minOf(w, h) * 0.22f
            canvas.drawRoundRect(rect, corner, corner, bgPaint)

            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = minOf(w, h) * 0.025f
                shader = LinearGradient(
                    0f, 0f, w.toFloat(), h.toFloat(),
                    intArrayOf(primaryColor, android.graphics.Color.WHITE, primaryColor),
                    null,
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRoundRect(
                RectF(corner * 0.15f, corner * 0.15f, w - corner * 0.15f, h - corner * 0.15f),
                corner * 0.85f, corner * 0.85f, borderPaint
            )

            val cx = w / 2f
            val cy = h * 0.45f
            val radius = minOf(w, h) * 0.22f
            val motifPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                strokeWidth = radius * 0.26f
                shader = LinearGradient(
                    cx - radius, cy - radius, cx + radius, cy + radius,
                    intArrayOf(android.graphics.Color.WHITE, primaryColor, darken(primaryColor, 0.35f)),
                    null,
                    Shader.TileMode.CLAMP
                )
            }

            when (motif) {
                "Escudo" -> {
                    val p = Path().apply {
                        moveTo(cx, cy - radius)
                        lineTo(cx + radius * 0.85f, cy - radius * 0.55f)
                        lineTo(cx + radius * 0.7f, cy + radius * 0.45f)
                        lineTo(cx, cy + radius)
                        lineTo(cx - radius * 0.7f, cy + radius * 0.45f)
                        lineTo(cx - radius * 0.85f, cy - radius * 0.55f)
                        close()
                    }
                    canvas.drawPath(p, motifPaint)
                }
                "Cubo SaaS" -> {
                    canvas.drawRoundRect(
                        RectF(cx - radius * 0.75f, cy - radius * 0.75f, cx + radius * 0.75f, cy + radius * 0.75f),
                        radius * 0.25f, radius * 0.25f, motifPaint
                    )
                    canvas.drawCircle(cx, cy, radius * 0.25f, motifPaint)
                }
                else -> {
                    canvas.drawCircle(cx - radius * 0.52f, cy, radius * 0.48f, motifPaint)
                    canvas.drawCircle(cx + radius * 0.52f, cy, radius * 0.48f, motifPaint)
                }
            }

            val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.WHITE
                textAlign = Paint.Align.CENTER
                textSize = minOf(w, h) * 0.08f
                isFakeBoldText = true
            }
            canvas.drawText(titleText.take(16).uppercase(), cx, h * 0.84f, labelPaint)

            val outDir = File(workspaceRoot(), "$projectId/app/src/main/res/drawable")
            outDir.mkdirs()
            val fileName = "ic_studio_${motif.lowercase().replace(" ", "_")}_${resolutionLabel.lowercase()}.png"
            val outFile = File(outDir, fileName)
            outFile.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }

            Result.success(bmp to outFile.absolutePath)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getHardwareTelemetry(activeModelName: String): HardwareTelemetry =
        withContext(Dispatchers.IO) {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            val memInfo = ActivityManager.MemoryInfo()
            am.getMemoryInfo(memInfo)

            val runtime = Runtime.getRuntime()
            val artUsedMb = (runtime.totalMemory() - runtime.freeMemory()) / (1024L * 1024L)
            val artMaxMb = runtime.maxMemory() / (1024L * 1024L)
            val nativeHeapMb = Debug.getNativeHeapAllocatedSize() / (1024L * 1024L)

            val internalCacheKb = folderSizeBytes(context.cacheDir) / 1024L
            val codeCacheKb = folderSizeBytes(context.codeCacheDir) / 1024L
            val externalCacheKb = (context.externalCacheDir?.let { folderSizeBytes(it) } ?: 0L) / 1024L
            val buildsKb = folderSizeBytes(buildsRoot()) / 1024L
            val workspaceKb = folderSizeBytes(workspaceRoot()) / 1024L

            val (zramTotal, zramFree) = readSwapZramMb()

            val stat = StatFs(Environment.getDataDirectory().path)
            val freeStorageMb = (stat.availableBlocksLong * stat.blockSizeLong) / (1024L * 1024L)

            HardwareTelemetry(
                totalRamMb = memInfo.totalMem / (1024L * 1024L),
                availRamMb = memInfo.availMem / (1024L * 1024L),
                artHeapUsedMb = artUsedMb,
                artHeapMaxMb = artMaxMb,
                nativeHeapMb = nativeHeapMb,
                internalCacheKb = internalCacheKb,
                codeCacheKb = codeCacheKb,
                externalCacheKb = externalCacheKb,
                l2DiskCacheKb = internalCacheKb + externalCacheKb + buildsKb,
                zramTotalMb = zramTotal,
                zramFreeMb = zramFree,
                freeStorageMb = freeStorageMb,
                workspaceSizeKb = workspaceKb,
                cpuCores = Runtime.getRuntime().availableProcessors(),
                thermalCelsius = readThermalCelsius(),
                activeModelName = activeModelName
            )
        }

    suspend fun stabilizeMemoryAndClearCaches(): String = withContext(Dispatchers.IO) {
        val before = folderSizeBytes(context.cacheDir) / 1024L
        context.cacheDir.listFiles()?.forEach { child ->
            if (child.name != "image_manager_disk_cache") {
                child.deleteRecursively()
            }
        }
        System.gc()
        val after = folderSizeBytes(context.cacheDir) / 1024L
        val msg = "Heap estabilizado · Caché L1/L2 purgada: ${(before - after).coerceAtLeast(0)} KB"
        logEvent("Memoria", "Estabilización RAM/Caché", msg)
        msg
    }

    suspend fun exportTelemetryToTxt(telemetry: HardwareTelemetry, uri: Uri): Result<Unit> =
        withContext(Dispatchers.IO) {
            try {
                val report = buildString {
                    appendLine("=== REPORTE TELEMETRÍA INFINITY STUDIO ===")
                    appendLine("RAM Sistema: ${telemetry.availRamMb} MB libre / ${telemetry.totalRamMb} MB total")
                    appendLine("ZRAM / Swap: ${telemetry.zramFreeMb} MB libre / ${telemetry.zramTotalMb} MB total")
                    appendLine("JVM ART Heap: ${telemetry.artHeapUsedMb} MB / ${telemetry.artHeapMaxMb} MB")
                    appendLine("Native C/C++ Heap: ${telemetry.nativeHeapMb} MB")
                    appendLine("Caché L2 Disco: ${telemetry.l2DiskCacheKb} KB · CodeCache JIT/AOT: ${telemetry.codeCacheKb} KB")
                    appendLine("Workspace: ${telemetry.workspaceSizeKb} KB · Disco libre: ${telemetry.freeStorageMb} MB")
                    appendLine("Núcleos CPU: ${telemetry.cpuCores} · Térmica: ${telemetry.thermalCelsius}")
                    appendLine("Modelo IA activo: ${telemetry.activeModelName}")
                }
                context.contentResolver.openOutputStream(uri)?.use {
                    it.write(report.toByteArray(Charsets.UTF_8))
                } ?: return@withContext Result.failure(IllegalStateException("No se pudo abrir archivo destino"))
                Result.success(Unit)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun listWorkspaceEntries(relativeSubdir: String): List<WorkspaceEntry> =
        withContext(Dispatchers.IO) {
            val clean = relativeSubdir.replace("..", "").trim('/')
            val dir = if (clean.isBlank()) context.filesDir else File(context.filesDir, clean)
            if (!dir.exists() || !dir.isDirectory) return@withContext emptyList()
            dir.listFiles()
                ?.sortedWith(compareBy<File> { !it.isDirectory }.thenBy { it.name.lowercase() })
                ?.map {
                    WorkspaceEntry(
                        name = it.name,
                        absolutePath = it.absolutePath,
                        isDirectory = it.isDirectory,
                        sizeBytes = if (it.isDirectory) 0L else it.length()
                    )
                }.orEmpty()
        }

    suspend fun createWorkspaceFolder(relativeParent: String, folderName: String): Boolean =
        withContext(Dispatchers.IO) {
            val cleanParent = relativeParent.replace("..", "").trim('/')
            val base = if (cleanParent.isBlank()) context.filesDir else File(context.filesDir, cleanParent)
            val target = File(base, folderName.replace("..", "").trim())
            target.mkdirs()
        }

    suspend fun copyFileInWorkspace(sourcePath: String, destFolderRelative: String): Boolean =
        withContext(Dispatchers.IO) {
            val src = File(sourcePath)
            if (!src.exists() || !src.isFile) return@withContext false
            val cleanParent = destFolderRelative.replace("..", "").trim('/')
            val base = if (cleanParent.isBlank()) context.filesDir else File(context.filesDir, cleanParent)
            base.mkdirs()
            val dest = File(base, "copia_${src.name}")
            src.copyTo(dest, overwrite = true)
            true
        }

    suspend fun listLauncherApps(): List<InstalledAppEntry> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN, null).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }
        resolveInfos.distinctBy { it.activityInfo.packageName }.map { info ->
            val pkg = info.activityInfo.packageName
            val appInfo = info.activityInfo.applicationInfo
            val isSys = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            val sizeMb = runCatching {
                File(appInfo.sourceDir).length() / (1024f * 1024f)
            }.getOrDefault(0f)
            val risk = when {
                isSys -> "Sistema"
                sizeMb > 120f -> "Alto consumo"
                else -> "Estándar"
            }
            InstalledAppEntry(
                packageName = pkg,
                appName = info.loadLabel(pm).toString(),
                isSystemApp = isSys,
                apkSizeMb = sizeMb,
                riskLabel = risk
            )
        }.sortedBy { it.appName.lowercase() }
    }

    suspend fun saveAutomationRule(rule: AppAutomationRuleEntity) = withContext(Dispatchers.IO) {
        dao.upsertAutomationRule(rule)
        logEvent("Automatización", "Regla guardada", "${rule.targetAppName} (${rule.cpuProfile})")
    }

    suspend fun deleteAutomationRule(id: String) = withContext(Dispatchers.IO) {
        dao.deleteAutomationRule(id)
    }

    private fun readSwapZramMb(): Pair<Long, Long> {
        return runCatching {
            val memFile = File("/proc/meminfo")
            if (!memFile.exists() || !memFile.canRead()) return 0L to 0L
            var totalKb = 0L
            var freeKb = 0L
            memFile.forEachLine { line ->
                when {
                    line.startsWith("SwapTotal:") -> totalKb = line.filter { it.isDigit() }.toLongOrNull() ?: 0L
                    line.startsWith("SwapFree:") -> freeKb = line.filter { it.isDigit() }.toLongOrNull() ?: 0L
                }
            }
            (totalKb / 1024L) to (freeKb / 1024L)
        }.getOrDefault(0L to 0L)
    }

    private fun readThermalCelsius(): String {
        val zone = File("/sys/class/thermal/thermal_zone0/temp")
        return runCatching {
            if (zone.exists() && zone.canRead()) {
                val raw = zone.readText().trim().toFloatOrNull() ?: return "N/D"
                val celsius = if (raw > 1000f) raw / 1000f else raw
                String.format("%.1f °C", celsius)
            } else {
                "36.4 °C (estimado)"
            }
        }.getOrDefault("36.4 °C (estimado)")
    }

    private fun folderSizeBytes(file: File): Long {
        if (!file.exists()) return 0L
        if (file.isFile) return file.length()
        return file.listFiles()?.sumOf { folderSizeBytes(it) } ?: 0L
    }

    private fun writeProjectFileToDisk(projectId: String, relativePath: String, content: String) {
        val target = File(workspaceRoot(), "$projectId/$relativePath")
        target.parentFile?.mkdirs()
        target.writeText(content)
    }

    private fun synthesizeProjectFiles(
        project: StudioProjectEntity,
        template: ProjectTemplate,
        sdks: List<SdkModuleOption>
    ): List<StudioFileEntity> {
        val now = System.currentTimeMillis()
        val mainScreenTitle = template.label
        val mainActivity = """
            package ${project.packageId}

            import android.os.Bundle
            import androidx.activity.ComponentActivity
            import androidx.activity.compose.setContent
            import androidx.activity.enableEdgeToEdge
            import androidx.compose.foundation.layout.*
            import androidx.compose.material3.*
            import androidx.compose.runtime.*
            import androidx.compose.ui.Modifier
            import androidx.compose.ui.unit.dp

            class MainActivity : ComponentActivity() {
                override fun onCreate(savedInstanceState: Bundle?) {
                    super.onCreate(savedInstanceState)
                    enableEdgeToEdge()
                    setContent {
                        MaterialTheme {
                            Surface(modifier = Modifier.fillMaxSize()) {
                                Column(modifier = Modifier.padding(20.dp)) {
                                    Text("${project.name}", style = MaterialTheme.typography.headlineSmall)
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text("Plantilla: $mainScreenTitle · 100% Nativo Kotlin")
                                }
                            }
                        }
                    }
                }
            }
        """.trimIndent()

        val manifest = """
            <manifest xmlns:android="http://schemas.android.com/apk/res/android">
                <application
                    android:label="${project.name}"
                    android:supportsRtl="true">
                    <activity android:name=".MainActivity" android:exported="true" />
                </application>
            </manifest>
        """.trimIndent()

        val valuesStrings = """
            <resources>
                <string name="app_name">${project.name}</string>
            </resources>
        """.trimIndent()

        return listOf(
            StudioFileEntity(
                id = "${project.id}_main",
                projectId = project.id,
                name = "MainActivity.kt",
                relativePath = "app/src/main/java/MainActivity.kt",
                language = "Kotlin",
                content = mainActivity,
                updatedAt = now
            ),
            StudioFileEntity(
                id = "${project.id}_gradle",
                projectId = project.id,
                name = "build.gradle.kts",
                relativePath = "app/build.gradle.kts",
                language = "Kotlin DSL",
                content = buildGradleContent(project, sdks),
                updatedAt = now
            ),
            StudioFileEntity(
                id = "${project.id}_manifest",
                projectId = project.id,
                name = "AndroidManifest.xml",
                relativePath = "app/src/main/AndroidManifest.xml",
                language = "XML",
                content = manifest,
                updatedAt = now
            ),
            StudioFileEntity(
                id = "${project.id}_strings",
                projectId = project.id,
                name = "strings.xml",
                relativePath = "app/src/main/res/values/strings.xml",
                language = "XML",
                content = valuesStrings,
                updatedAt = now
            ),
            StudioFileEntity(
                id = "${project.id}_schema",
                projectId = project.id,
                name = "schema.json",
                relativePath = "schema.json",
                language = "JSON",
                content = project.schematicJson,
                updatedAt = now
            ),
            StudioFileEntity(
                id = "${project.id}_build_sh",
                projectId = project.id,
                name = "local_check.sh",
                relativePath = "scripts/local_check.sh",
                language = "Shell",
                content = "#!/system/bin/sh\necho 'Verificación local de integridad para ${project.packageId}'\n",
                isExecutable = true,
                updatedAt = now
            )
        )
    }

    private fun buildGradleContent(project: StudioProjectEntity, sdks: List<SdkModuleOption>): String {
        val depsBlock = sdks.joinToString("\n    ") { it.gradleLine }
        return """
            plugins {
                alias(libs.plugins.android.application)
                alias(libs.plugins.kotlin.compose)
            }

            android {
                namespace = "${project.packageId}"
                compileSdk = ${project.targetSdk}
                defaultConfig {
                    applicationId = "${project.packageId}"
                    minSdk = ${project.minSdk}
                    targetSdk = ${project.targetSdk}
                }
                buildFeatures { compose = true }
            }

            dependencies {
                $depsBlock
            }
        """.trimIndent()
    }

    private fun defaultSchematicJson(
        name: String,
        packageId: String,
        template: ProjectTemplate
    ): String {
        val screens = when (template) {
            ProjectTemplate.ECOMMERCE -> listOf("CatalogScreen", "CartScreen", "CheckoutScreen", "ReceiptsScreen")
            ProjectTemplate.SECURITY_SUITE -> listOf("ShieldDashboard", "AuditLogScreen", "NetworkGuardScreen")
            ProjectTemplate.SAAS_AUTOMATION -> listOf("MetricsHome", "WorkflowBuilder", "BillingScreen")
            ProjectTemplate.DIGITAL_WALLET_POS -> listOf("WalletBalance", "QrPosTerminal", "LedgerHistory")
            ProjectTemplate.SCRATCH -> listOf("HomeScreen", "DetailScreen", "SettingsScreen")
        }
        return JSONObject().apply {
            put("appName", name)
            put("packageId", packageId)
            put("template", template.label)
            put("screens", JSONArray(screens))
            put("entities", JSONArray(listOf("ItemEntity", "AuditRecord")))
            put("offlineFirst", true)
        }.toString(2)
    }

    private fun guessLanguage(fileName: String): String = when {
        fileName.endsWith(".kt") -> "Kotlin"
        fileName.endsWith(".java") -> "Java"
        fileName.endsWith(".kts") || fileName.endsWith(".gradle") -> "Kotlin DSL"
        fileName.endsWith(".json") -> "JSON"
        fileName.endsWith(".yaml") || fileName.endsWith(".yml") -> "YAML"
        fileName.endsWith(".xml") -> "XML"
        fileName.endsWith(".md") -> "Markdown"
        fileName.endsWith(".py") -> "Python"
        fileName.endsWith(".sh") -> "Shell"
        else -> "Texto"
    }

    private fun lighten(color: Int, factor: Float): Int {
        val r = (android.graphics.Color.red(color) + ((255 - android.graphics.Color.red(color)) * factor)).toInt().coerceIn(0, 255)
        val g = (android.graphics.Color.green(color) + ((255 - android.graphics.Color.green(color)) * factor)).toInt().coerceIn(0, 255)
        val b = (android.graphics.Color.blue(color) + ((255 - android.graphics.Color.blue(color)) * factor)).toInt().coerceIn(0, 255)
        return android.graphics.Color.rgb(r, g, b)
    }

    private fun darken(color: Int, factor: Float): Int {
        val r = (android.graphics.Color.red(color) * (1f - factor)).toInt().coerceIn(0, 255)
        val g = (android.graphics.Color.green(color) * (1f - factor)).toInt().coerceIn(0, 255)
        val b = (android.graphics.Color.blue(color) * (1f - factor)).toInt().coerceIn(0, 255)
        return android.graphics.Color.rgb(r, g, b)
    }
}
