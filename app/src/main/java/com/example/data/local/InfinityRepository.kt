package com.example.data.local

import android.app.ActivityManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.os.StatFs
import android.provider.OpenableColumns
import com.example.domain.model.AttachmentType
import com.example.domain.model.ChatAttachment
import com.example.domain.model.MotorCentralCatalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

data class DeviceDiagnostics(
    val totalRamMb: Long,
    val availableRamMb: Long,
    val freeStorageMb: Long,
    val filesDirPath: String,
    val motorCentralDirsCount: Int,
    val installedGgufFiles: List<String>
)

class InfinityRepository(
    private val context: Context,
    private val dao: InfinityDao
) {
    fun observeSessions(): Flow<List<ChatSessionEntity>> = dao.observeSessions()

    fun observeMessages(sessionId: String): Flow<List<ChatMessageEntity>> =
        dao.observeMessages(sessionId)

    fun observeStudioFiles(): Flow<List<StudioFileEntity>> = dao.observeStudioFiles()

    fun observeConnectors(): Flow<List<ServerConnectorEntity>> = dao.observeConnectors()

    fun observeMemories(): Flow<List<AssistantMemoryEntity>> = dao.observeAssistantMemories()

    fun observeRules(): Flow<List<AssistantRuleEntity>> = dao.observeAssistantRules()

    fun observeSkills(): Flow<List<AssistantSkillEntity>> = dao.observeAssistantSkills()

    suspend fun ensureSeeded() = withContext(Dispatchers.IO) {
        ensureMotorCentralDirectories()

        if (dao.countConnectors() == 0) {
            val now = System.currentTimeMillis()
            val defaults = listOf(
                ServerConnectorEntity(
                    id = "github",
                    name = "GitHub",
                    category = "Repositorios & CI",
                    mcpEndpoint = "mcp://github/copilot-repos",
                    skillsSummary = "pull-requests, code-search, descargador_github",
                    isEnabled = true,
                    statusLabel = "Skill lista",
                    updatedAt = now
                ),
                ServerConnectorEntity(
                    id = "google_cloud",
                    name = "Google Cloud",
                    category = "Infraestructura",
                    mcpEndpoint = "mcp://gcloud/cloud-shell-admin",
                    skillsSummary = "consola_admin, cloud_shell_puente, logs",
                    isEnabled = true,
                    statusLabel = "Configuración local",
                    updatedAt = now
                ),
                ServerConnectorEntity(
                    id = "google_account",
                    name = "Cuenta Google",
                    category = "Identidad & Workspace",
                    mcpEndpoint = "mcp://google/workspace-oauth",
                    skillsSummary = "vinculacion_google, drive-docs-sync",
                    isEnabled = false,
                    statusLabel = "Requiere OAuth / Firebase",
                    updatedAt = now
                ),
                ServerConnectorEntity(
                    id = "copilot",
                    name = "Copilot",
                    category = "Agente Código",
                    mcpEndpoint = "mcp://copilot/agent-bridge",
                    skillsSummary = "code-review, inline-patch, pruebas",
                    isEnabled = true,
                    statusLabel = "Skill activa",
                    updatedAt = now
                ),
                ServerConnectorEntity(
                    id = "codex",
                    name = "Codex",
                    category = "Agente Código",
                    mcpEndpoint = "mcp://openai/codex-cli-mcp",
                    skillsSummary = "refactorizador, sandbox-diff, cli-tasks",
                    isEnabled = true,
                    statusLabel = "Skill activa",
                    updatedAt = now
                ),
                ServerConnectorEntity(
                    id = "claude",
                    name = "Claude",
                    category = "Proveedor IA / MCP",
                    mcpEndpoint = "mcp://anthropic/claude-tools",
                    skillsSummary = "razonamiento, redaccion, mcp-resources",
                    isEnabled = false,
                    statusLabel = "Sin token configurado",
                    updatedAt = now
                ),
                ServerConnectorEntity(
                    id = "chatgpt",
                    name = "ChatGPT",
                    category = "Proveedor IA",
                    mcpEndpoint = "mcp://openai/chatgpt-connector",
                    skillsSummary = "busqueda_investigacion, memoria-externa",
                    isEnabled = false,
                    statusLabel = "Sin token configurado",
                    updatedAt = now
                ),
                ServerConnectorEntity(
                    id = "supabase",
                    name = "Supabase",
                    category = "Base Vectorial & SQL",
                    mcpEndpoint = "mcp://supabase/pgvector-prisma",
                    skillsSummary = "cliente_supabase, sincronizador_vectores, prisma",
                    isEnabled = true,
                    statusLabel = "Esquema listo",
                    updatedAt = now
                ),
                ServerConnectorEntity(
                    id = "antigravity",
                    name = "Antigravity",
                    category = "Orquestación Agentes",
                    mcpEndpoint = "mcp://antigravity/orchestrator-hub",
                    skillsSummary = "comite_agentes, regulador, vigia, mcp-bridge",
                    isEnabled = true,
                    statusLabel = "Skill activa",
                    updatedAt = now
                )
            )
            defaults.forEach { dao.upsertConnector(it) }
        }

        if (dao.countStudioFiles() == 0) {
            val now = System.currentTimeMillis()
            val files = listOf(
                StudioFileEntity(
                    id = "config_motor",
                    name = "configuracion.py",
                    relativePath = "motor_central/configuracion.py",
                    language = "Python",
                    content = """
                        # Configuración principal de motor_central/
                        MODO_UNA_CARGA_RAM = True
                        DIRECTORIO_MODELOS = "ia_locales/modelos/"
                        MODELO_RAPIDO = "gemma-3-270m-it-Q4_K_M.gguf"
                        MODELO_RAZONAMIENTO = "qwen2.5-1.5b-instruct-q4_k_m.gguf"
                        MODELO_CODIGO = "qwen2.5-coder-1.5b-instruct-q4_k_m.gguf"
                        MODELO_VISION = "SmolVLM-256M-Instruct-Q8_0.gguf"
                        MODELO_EMBEDDINGS = "paraphrase-multilingual-MiniLM-L12-v2-Q8_0.gguf"
                    """.trimIndent(),
                    updatedAt = now
                ),
                StudioFileEntity(
                    id = "prisma_schema",
                    name = "prisma.config.ts",
                    relativePath = "motor_central/prisma.config.ts",
                    language = "TypeScript",
                    content = """
                        // Esquema vectorial / ORM para base_vectorial_supabase
                        export const vectorStoreConfig = {
                          provider: "supabase-pgvector",
                          embeddingDimensions: 384,
                          embeddingModel: "paraphrase-multilingual-MiniLM-L12-v2-Q8_0.gguf",
                          table: "infinity_rag_chunks"
                        };
                    """.trimIndent(),
                    updatedAt = now
                ),
                StudioFileEntity(
                    id = "selector_modelo",
                    name = "selector_modelo.py",
                    relativePath = "motor_central/modelos_fundacionales/selector_modelo.py",
                    language = "Python",
                    content = """
                        # Política estricta: liberar modelo previo antes de cargar el siguiente
                        def seleccionar_por_tarea(tarea: str, ram_libre_mb: int) -> str:
                            if tarea == "codigo":
                                return "qwen2.5-coder-1.5b-instruct-q4_k_m.gguf"
                            if tarea == "vision":
                                return "SmolVLM-256M-Instruct-Q8_0.gguf"
                            if ram_libre_mb < 1400 or tarea == "rapido":
                                return "gemma-3-270m-it-Q4_K_M.gguf"
                            return "qwen2.5-1.5b-instruct-q4_k_m.gguf"
                    """.trimIndent(),
                    updatedAt = now
                ),
                StudioFileEntity(
                    id = "regulador_agente",
                    name = "regulador.py",
                    relativePath = "motor_central/comite_agentes/regulador.py",
                    language = "Python",
                    content = """
                        # Agente Refutador del comité de agentes
                        def auditar_respuesta(borrador: str, fuentes_rag: list[str]) -> dict:
                            return {
                                "aprobado": bool(borrador.strip()),
                                "fuentes_verificadas": len(fuentes_rag),
                                "nota": "Validación local completada sin puertos externos."
                            }
                    """.trimIndent(),
                    updatedAt = now
                )
            )
            files.forEach { dao.upsertStudioFile(it) }
        }
    }

    private fun ensureMotorCentralDirectories() {
        val root = File(context.filesDir, "motor_central")
        val subdirs = listOf(
            "orquestador/nix_droid",
            "modelos_fundacionales",
            "ia_locales/modelos",
            "inferencia",
            "embeddings",
            "rag",
            "base_vectorial_supabase",
            "mcp",
            "comite_agentes",
            "verificacion",
            "programacion",
            "busqueda_investigacion",
            "multimedia_imagen",
            "multimedia_video",
            "productividad_contenido",
            "automatizacion",
            "terminal",
            "seguridad",
            "observabilidad",
            "audio_voz",
            "memoria",
            "acceso_root/shizuku",
            "google_cloud",
            "estudios",
            "taller",
            "integraciones",
            "permisos",
            "biblioteca/cache_conocimiento/mi_zona",
            "utilidades"
        )
        subdirs.forEach { File(root, it).mkdirs() }
    }

    suspend fun createSession(
        title: String,
        modeName: String,
        folderName: String = "General",
        tagsCsv: String = ""
    ): ChatSessionEntity =
        withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            val id = UUID.randomUUID().toString()
            val session = ChatSessionEntity(
                id = id,
                title = title.take(64).ifBlank { "Nueva charla" },
                modeName = modeName,
                folderName = folderName.ifBlank { "General" },
                tagsCsv = tagsCsv,
                isPinned = false,
                folioTag = "INF-${id.take(4).uppercase()}",
                createdAt = now,
                updatedAt = now
            )
            dao.upsertSession(session)
            session
        }

    suspend fun touchSession(sessionId: String, titleIfEmpty: String, modeName: String) =
        withContext(Dispatchers.IO) {
            val existing = dao.getSessionById(sessionId)
            val now = System.currentTimeMillis()
            if (existing == null) {
                dao.upsertSession(
                    ChatSessionEntity(
                        id = sessionId,
                        title = titleIfEmpty.take(64).ifBlank { "Charla Infinity" },
                        modeName = modeName,
                        folioTag = "INF-${sessionId.take(4).uppercase()}",
                        createdAt = now,
                        updatedAt = now
                    )
                )
            } else {
                val updatedTitle = if (existing.title == "Nueva charla" && titleIfEmpty.isNotBlank()) {
                    titleIfEmpty.take(64)
                } else {
                    existing.title
                }
                dao.upsertSession(
                    existing.copy(title = updatedTitle, modeName = modeName, updatedAt = now)
                )
            }
        }

    suspend fun getSessionById(sessionId: String): ChatSessionEntity? = withContext(Dispatchers.IO) {
        dao.getSessionById(sessionId)
    }

    suspend fun togglePinSession(sessionId: String) = withContext(Dispatchers.IO) {
        val existing = dao.getSessionById(sessionId) ?: return@withContext
        dao.upsertSession(existing.copy(isPinned = !existing.isPinned))
    }

    suspend fun updateSessionMetadata(sessionId: String, folderName: String, tagsCsv: String) =
        withContext(Dispatchers.IO) {
            val existing = dao.getSessionById(sessionId) ?: return@withContext
            dao.upsertSession(
                existing.copy(
                    folderName = folderName.trim().ifBlank { "General" },
                    tagsCsv = tagsCsv.trim()
                )
            )
        }

    suspend fun findSessionIdsMatching(query: String): Set<String> = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext emptySet()
        dao.findSessionIdsContainingText(query.trim()).toSet()
    }

    suspend fun branchSessionFromMessage(
        sourceSessionId: String,
        targetMessageId: String,
        modeName: String
    ): ChatSessionEntity? = withContext(Dispatchers.IO) {
        val source = dao.getSessionById(sourceSessionId) ?: return@withContext null
        val messages = dao.getMessagesOnce(sourceSessionId)
        val idx = messages.indexOfFirst { it.id == targetMessageId }
        val slice = if (idx >= 0) messages.take(idx + 1) else messages
        val now = System.currentTimeMillis()
        val newId = UUID.randomUUID().toString()
        val branch = ChatSessionEntity(
            id = newId,
            title = "Rama · ${source.title}".take(64),
            modeName = modeName,
            folderName = source.folderName,
            tagsCsv = source.tagsCsv,
            isPinned = false,
            folioTag = "BR-${newId.take(4).uppercase()}",
            createdAt = now,
            updatedAt = now
        )
        dao.upsertSession(branch)
        slice.forEachIndexed { i, m ->
            dao.insertMessage(
                m.copy(
                    id = UUID.randomUUID().toString(),
                    sessionId = newId,
                    createdAt = now - (slice.size - i) * 10L
                )
            )
        }
        branch
    }

    suspend fun replaceMessageAndTruncateAfter(sessionId: String, messageId: String, newText: String): Boolean =
        withContext(Dispatchers.IO) {
            val messages = dao.getMessagesOnce(sessionId)
            val target = messages.firstOrNull { it.id == messageId } ?: return@withContext false
            dao.deleteMessagesAfter(sessionId, target.createdAt)
            dao.insertMessage(target.copy(text = newText))
            true
        }

    suspend fun deleteSession(sessionId: String) = withContext(Dispatchers.IO) {
        dao.deleteSession(sessionId)
    }

    suspend fun clearAllHistory() = withContext(Dispatchers.IO) {
        dao.clearAllSessions()
    }

    suspend fun clearWorkCacheOnly(): Long = withContext(Dispatchers.IO) {
        com.example.core.storage.TieredStorageManager(context, dao).clearWorkCacheOnly()
    }

    suspend fun saveMessage(message: ChatMessageEntity) = withContext(Dispatchers.IO) {
        dao.insertMessage(message)
    }

    suspend fun getMessagesOnce(sessionId: String): List<ChatMessageEntity> =
        withContext(Dispatchers.IO) { dao.getMessagesOnce(sessionId) }

    suspend fun upsertMemory(memory: AssistantMemoryEntity) = withContext(Dispatchers.IO) {
        dao.upsertAssistantMemory(memory)
    }

    suspend fun deleteMemory(id: String) = withContext(Dispatchers.IO) {
        dao.deleteAssistantMemory(id)
    }

    suspend fun upsertRule(rule: AssistantRuleEntity) = withContext(Dispatchers.IO) {
        dao.upsertAssistantRule(rule)
    }

    suspend fun deleteRule(id: String) = withContext(Dispatchers.IO) {
        dao.deleteAssistantRule(id)
    }

    suspend fun upsertSkill(skill: AssistantSkillEntity) = withContext(Dispatchers.IO) {
        dao.upsertAssistantSkill(skill)
    }

    suspend fun deleteSkill(id: String) = withContext(Dispatchers.IO) {
        dao.deleteAssistantSkill(id)
    }

    suspend fun saveStudioFile(file: StudioFileEntity) = withContext(Dispatchers.IO) {
        dao.upsertStudioFile(file)
        val diskFile = File(context.filesDir, file.relativePath)
        diskFile.parentFile?.mkdirs()
        diskFile.writeText(file.content)
    }

    suspend fun updateConnector(connector: ServerConnectorEntity) = withContext(Dispatchers.IO) {
        dao.upsertConnector(connector.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun readAttachment(uri: Uri, forcedType: AttachmentType? = null): ChatAttachment =
        withContext(Dispatchers.IO) {
            val resolver = context.contentResolver
            val mimeType = resolver.getType(uri) ?: "application/octet-stream"
            var displayName = uri.lastPathSegment ?: "archivo"
            var sizeBytes = 0L

            resolver.query(uri, null, null, null, null)?.use { cursor ->
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (cursor.moveToFirst()) {
                    if (nameIndex >= 0) displayName = cursor.getString(nameIndex) ?: displayName
                    if (sizeIndex >= 0) sizeBytes = cursor.getLong(sizeIndex)
                }
            }

            val resolvedType = forcedType ?: when {
                mimeType.startsWith("image/") -> AttachmentType.IMAGE
                mimeType.startsWith("video/") -> AttachmentType.VIDEO
                else -> AttachmentType.TEXT_DOCUMENT
            }

            val extractedText = if (resolvedType == AttachmentType.TEXT_DOCUMENT) {
                try {
                    resolver.openInputStream(uri)?.bufferedReader()?.use { reader ->
                        val chars = CharArray(8192)
                        val count = reader.read(chars)
                        if (count > 0) String(chars, 0, count) else ""
                    }.orEmpty()
                } catch (_: Exception) {
                    ""
                }
            } else {
                ""
            }

            ChatAttachment(
                id = UUID.randomUUID().toString(),
                uriString = uri.toString(),
                displayName = displayName,
                mimeType = mimeType,
                type = resolvedType,
                sizeBytes = sizeBytes,
                extractedText = extractedText
            )
        }

    suspend fun importLocalGgufModel(uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        try {
            val resolver = context.contentResolver
            var displayName = "modelo.gguf"
            resolver.query(uri, null, null, null, null)?.use { cursor ->
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (cursor.moveToFirst() && idx >= 0) {
                    displayName = cursor.getString(idx) ?: displayName
                }
            }
            val modelsDir = File(context.filesDir, "motor_central/ia_locales/modelos")
            modelsDir.mkdirs()
            val outFile = File(modelsDir, displayName)
            resolver.openInputStream(uri)?.use { input ->
                outFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            } ?: return@withContext Result.failure(IllegalStateException("No se pudo abrir el archivo"))
            Result.success(displayName)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getDiagnostics(): DeviceDiagnostics = withContext(Dispatchers.IO) {
        ensureMotorCentralDirectories()
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am.getMemoryInfo(memInfo)

        val stat = StatFs(Environment.getDataDirectory().path)
        val freeStorageMb = (stat.availableBlocksLong * stat.blockSizeLong) / (1024L * 1024L)

        val motorRoot = File(context.filesDir, "motor_central")
        val dirCount = motorRoot.walkTopDown().count { it.isDirectory }
        val modelsDir = File(motorRoot, "ia_locales/modelos")
        val ggufs = modelsDir.listFiles()?.filter { it.isFile }?.map { it.name } ?: emptyList()

        DeviceDiagnostics(
            totalRamMb = memInfo.totalMem / (1024L * 1024L),
            availableRamMb = memInfo.availMem / (1024L * 1024L),
            freeStorageMb = freeStorageMb,
            filesDirPath = motorRoot.absolutePath,
            motorCentralDirsCount = dirCount,
            installedGgufFiles = ggufs
        )
    }

    suspend fun executeSafeTerminalCommand(rawCommand: String): String = withContext(Dispatchers.IO) {
        ensureMotorCentralDirectories()
        val cmd = rawCommand.trim()
        val motorRoot = File(context.filesDir, "motor_central")
        val parts = cmd.split(Regex("\\s+")).filter { it.isNotBlank() }
        if (parts.isEmpty()) return@withContext "Escribe un comando (ej: help, tree, ram, models, ls)"

        when (parts[0].lowercase()) {
            "help", "ayuda" -> """
                Comandos permitidos en Terminal Local (en proceso, sin puertos):
                • help / ayuda      — Muestra esta lista
                • status / estado   — Estado del orquestador y RAM disponible
                • tree              — Árbol motor_central/ en filesDir
                • ls [subcarpeta]   — Lista archivos en motor_central/
                • models            — Catálogo de modelos .gguf registrados
                • connectors        — Lista conectores MCP & Skills en Room
                • pwd               — Ruta interna filesDir
                • clear             — Limpia la consola
            """.trimIndent()
            "pwd" -> motorRoot.absolutePath
            "status", "estado" -> {
                val diag = getDiagnostics()
                "Infinity AOS Local · RAM libre: ${diag.availableRamMb} MB / ${diag.totalRamMb} MB · Almacenamiento libre: ${diag.freeStorageMb} MB · Carpetas motor_central/: ${diag.motorCentralDirsCount}"
            }
            "tree" -> MotorCentralCatalog.motorCentralTree
            "models" -> MotorCentralCatalog.ggufModels.joinToString("\n") {
                "• ${it.fileName} (${it.approxSizeMb} MB) -> ${it.role}"
            }
            "connectors" -> {
                "Conectores MCP/Skills configurados en Room: GitHub, Google Cloud, Cuenta Google, Copilot, Codex, Claude, ChatGPT, Supabase, Antigravity."
            }
            "ls" -> {
                val targetRel = parts.getOrNull(1)?.replace("..", "") ?: ""
                val targetDir = if (targetRel.isBlank()) motorRoot else File(motorRoot, targetRel)
                if (!targetDir.exists() || !targetDir.isDirectory) {
                    "Directorio no encontrado: $targetRel"
                } else {
                    val items = targetDir.listFiles()?.sortedBy { it.name } ?: emptyList()
                    if (items.isEmpty()) "(carpeta vacía)" else items.joinToString("\n") {
                        if (it.isDirectory) "[DIR]  ${it.name}/" else "[FILE] ${it.name} (${it.length()} B)"
                    }
                }
            }
            else -> "Comando bloqueado por lista_permitidos.py: '${parts[0]}'. Ejecuta 'help' para ver comandos seguros."
        }
    }
}
