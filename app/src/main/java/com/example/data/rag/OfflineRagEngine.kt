package com.example.data.rag

import android.content.Context
import com.example.data.local.InfinityDao
import com.example.data.local.RagDocumentEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import java.util.UUID

data class RagSearchHit(
    val document: RagDocumentEntity,
    val score: Double,
    val formattedCitation: String
)

data class RagStatsSummary(
    val documentCount: Int,
    val protectedCount: Int,
    val totalBytes: Long,
    val libraryDirPath: String
)

/**
 * Base de Conocimiento RAG Offline persistente (Room + filesDir/motor_central/biblioteca).
 * Protegida por la Regla de No Eliminación (isProtectedMemory = true):
 * ninguna limpieza de caché de trabajo puede borrar memorias o documentación protegida.
 */
class OfflineRagEngine(
    private val context: Context,
    private val dao: InfinityDao
) {
    private val libraryDir = File(context.filesDir, "motor_central/biblioteca/cache_conocimiento")

    fun observeDocuments(): Flow<List<RagDocumentEntity>> = dao.observeRagDocuments()

    suspend fun ensureSeeded() = withContext(Dispatchers.IO) {
        libraryDir.mkdirs()
        if (dao.countRagDocuments() > 0) return@withContext
        val now = System.currentTimeMillis()
        val initialDocs = listOf(
            RagDocumentEntity(
                id = "rag_arch_orchestrator",
                sourceModule = "motor_central",
                title = "Arquitectura del Orquestador de 14 Estados y Bus Tipado",
                sourceCitation = "PDF Maestro Infinity AOS v10 · Secc. Orquestador Central",
                contentChunk = "Infinity opera 100% en proceso Kotlin/Compose sin servidores HTTP locales ni puertos 127.0.0.1 o localhost. El Bus tipado gestiona 14 estados: IDLE, RECEIVING, ANALYZING, PLANNING, CHECKING, WAITING, EXECUTING, DELEGATING, RECOVERING, PARTIALLY_COMPLETED, COMPLETED, FAILED, CANCELLED, INTERRUPTED, persistidos en task_continuity_queue con idempotencia.",
                keywordsCsv = "orquestador,bus,14 estados,offline,puertos,localhost,continuidad,idempotencia,kotlin",
                isProtectedMemory = true,
                sizeBytes = 420L,
                createdAt = now
            ),
            RagDocumentEntity(
                id = "rag_security_regulador",
                sourceModule = "security",
                title = "ReguladorRefutador, KeyStore AES-256-GCM y Redacción",
                sourceCitation = "PDF Maestro Infinity AOS v10 · Secc. Seguridad y Bóveda",
                contentChunk = "ReguladorRefutador audita RAM libre real, bloquea puertos locales prohibidos, redacta tokens (ghp_, sk-, AIza, JWT) antes de cualquier log o diagnóstico Rayos X, y exige confirmación del usuario ante comandos destructivos (rm -rf, dd, mkfs, pm uninstall). Las credenciales se cifran con AndroidKeyStore AES/GCM/NoPadding en filesDir.",
                keywordsCsv = "seguridad,regulador,refutador,keystore,aes,gcm,tokens,secretos,rayos x,firewall",
                isProtectedMemory = true,
                sizeBytes = 410L,
                createdAt = now - 1000L
            ),
            RagDocumentEntity(
                id = "rag_storage_4_tiers",
                sourceModule = "files",
                title = "Almacenamiento en 4 Niveles y Regla de No Eliminación",
                sourceCitation = "PDF Maestro Infinity AOS v10 · Secc. Almacenamiento 4 Niveles",
                contentChunk = "Nivel 1: RAM activa (máx 4 módulos simultáneos, 1 modelo pesado). Nivel 2: Caché de trabajo en filesDir/work_cache (tope 1 GB, nunca cacheDir). Nivel 3: Memoria Protegida a largo plazo (RAG, memorias fijadas, Studio Workspace), inmune a borrado por caché. Nivel 4: Respaldo cifrado redundante hasta 3 GB con exportación SAF.",
                keywordsCsv = "almacenamiento,4 niveles,cache,memoria protegida,rag,respaldo,work_cache,cuota",
                isProtectedMemory = true,
                sizeBytes = 390L,
                createdAt = now - 2000L
            ),
            RagDocumentEntity(
                id = "rag_taller_repair",
                sourceModule = "tools",
                title = "Protocolo Taller Móvil USB OTG, EDL, MTK y Odin",
                sourceCitation = "Infinity Taller Universal · Manual Técnico OTG",
                contentChunk = "Para diagnóstico y reparación en Taller: verificar VID/PID USB OTG real, comprobar integridad SHA-256 de imágenes/firmwares antes de operar, respaldar particiones críticas (efs, nvram, persist) antes de modificaciones, y respetar modos EDL 9008 (Qualcomm), BROM (MediaTek) y Download (Odin) sin simulaciones.",
                keywordsCsv = "taller,tools,usb,otg,edl,mtk,odin,fastboot,firmware,sha256,efs,nvram",
                isProtectedMemory = true,
                sizeBytes = 385L,
                createdAt = now - 3000L
            ),
            RagDocumentEntity(
                id = "rag_rmee_honesty",
                sourceModule = "motor_central",
                title = "Política RMEE de Verificabilidad y Honestidad Técnica",
                sourceCitation = "PDF Maestro Infinity AOS v10 · Política de Honestidad",
                contentChunk = "RMEE separa estrictamente installed, configured, tested, loadedInRam y ready. Los modelos GGUF documentados permanecen en estado REFERENCIA_DOCUMENTAL_NO_VERIFICADA hasta comprobar archivo físico en filesDir, SHA-256 válido y librería JNI nativa (.so) compatible. Nunca afirmar capacidades inexistentes.",
                keywordsCsv = "rmee,rayos x,honestidad,gguf,jni,verificado,installed,ready,modelos",
                isProtectedMemory = true,
                sizeBytes = 370L,
                createdAt = now - 4000L
            ),
            RagDocumentEntity(
                id = "rag_android_compose_studio",
                sourceModule = "studio",
                title = "Studio IDE, Linter AST y Sandboxes Kotlin/Compose",
                sourceCitation = "Infinity Studio · Guía de Arquitectura Modular",
                contentChunk = "Studio gestiona proyectos Kotlin/Jetpack Compose Material 3 en filesDir/studio_workspace con snapshots previos a cada parche, linter AST de llaves/sintaxis y pipeline de compilación en 7 etapas sin abrir puertos externos.",
                keywordsCsv = "studio,kotlin,compose,ast,linter,snapshot,proyecto,ide,compilar",
                isProtectedMemory = true,
                sizeBytes = 320L,
                createdAt = now - 5000L
            )
        )
        initialDocs.forEach { doc ->
            dao.upsertRagDocument(doc)
            runCatching {
                File(libraryDir, "${doc.id}.txt").writeText(
                    "${doc.title}\n${doc.sourceCitation}\n\n${doc.contentChunk}",
                    Charsets.UTF_8
                )
            }
        }
    }

    suspend fun ingestDocument(
        sourceModule: String,
        title: String,
        content: String,
        citation: String,
        isProtected: Boolean = true
    ): Int = withContext(Dispatchers.IO) {
        libraryDir.mkdirs()
        val cleanContent = content.trim()
        if (cleanContent.isBlank()) return@withContext 0
        val chunkSize = 700
        val chunks = cleanContent.chunked(chunkSize)
        val now = System.currentTimeMillis()
        chunks.forEachIndexed { idx, chunk ->
            val id = "rag_${UUID.randomUUID().toString().take(8)}_$idx"
            val keywords = extractKeywords("$title $chunk")
            val doc = RagDocumentEntity(
                id = id,
                sourceModule = sourceModule,
                title = if (chunks.size > 1) "$title (parte ${idx + 1})" else title,
                sourceCitation = citation.ifBlank { "Biblioteca Local · $sourceModule" },
                contentChunk = chunk,
                keywordsCsv = keywords,
                isProtectedMemory = isProtected,
                sizeBytes = chunk.toByteArray(Charsets.UTF_8).size.toLong(),
                createdAt = now + idx
            )
            dao.upsertRagDocument(doc)
            runCatching {
                File(libraryDir, "$id.txt").writeText("${doc.title}\n${doc.sourceCitation}\n\n$chunk")
            }
        }
        chunks.size
    }

    suspend fun deleteDocumentIfUnprotected(id: String): Boolean = withContext(Dispatchers.IO) {
        val docs = dao.getAllRagDocumentsOnce()
        val target = docs.firstOrNull { it.id == id } ?: return@withContext false
        if (target.isProtectedMemory) return@withContext false
        dao.deleteNonProtectedRagDocument(id)
        File(libraryDir, "$id.txt").delete()
        true
    }

    suspend fun search(query: String, limit: Int = 4): List<RagSearchHit> = withContext(Dispatchers.IO) {
        ensureSeeded()
        val docs = dao.getAllRagDocumentsOnce()
        if (docs.isEmpty()) return@withContext emptyList()
        val queryTokens = tokenize(query)
        if (queryTokens.isEmpty()) {
            return@withContext docs.take(limit).map {
                RagSearchHit(it, 0.5, "[Fuente: ${it.sourceCitation}]")
            }
        }

        val scored = docs.mapNotNull { doc ->
            val titleTokens = tokenize(doc.title).toSet()
            val keyTokens = tokenize(doc.keywordsCsv.replace(',', ' ')).toSet()
            val bodyTokens = tokenize(doc.contentChunk)
            var score = 0.0
            for (qt in queryTokens) {
                if (qt in titleTokens) score += 3.0
                if (qt in keyTokens) score += 2.2
                val bodyFreq = bodyTokens.count { it == qt || it.contains(qt) || qt.contains(it) }
                if (bodyFreq > 0) score += 1.0 + kotlin.math.ln(1.0 + bodyFreq)
            }
            if (score <= 0.0) null else RagSearchHit(
                document = doc,
                score = score,
                formattedCitation = "[Fuente: ${doc.sourceCitation}]"
            )
        }.sortedByDescending { it.score }

        if (scored.isNotEmpty()) scored.take(limit)
        else docs.take(2).map { RagSearchHit(it, 0.25, "[Fuente: ${it.sourceCitation}]") }
    }

    suspend fun getStatsSummary(): RagStatsSummary = withContext(Dispatchers.IO) {
        ensureSeeded()
        val docs = dao.getAllRagDocumentsOnce()
        RagStatsSummary(
            documentCount = docs.size,
            protectedCount = docs.count { it.isProtectedMemory },
            totalBytes = docs.sumOf { it.sizeBytes },
            libraryDirPath = libraryDir.absolutePath
        )
    }

    private fun tokenize(text: String): List<String> {
        val stopWords = setOf(
            "el", "la", "los", "las", "de", "del", "en", "y", "o", "un", "una", "que",
            "para", "con", "por", "como", "es", "son", "se", "al", "lo", "su", "the", "and", "for"
        )
        return text.lowercase(Locale.ROOT)
            .split(Regex("[^a-z0-9áéíóúñ_.-]+"))
            .map { it.trim() }
            .filter { it.length >= 2 && it !in stopWords }
    }

    private fun extractKeywords(text: String): String {
        return tokenize(text)
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .take(12)
            .joinToString(",") { it.key }
    }
}
