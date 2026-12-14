package com.example.data.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import com.example.core.orchestrator.AiRoutingMode
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ConnectionAccountEntity
import com.example.data.local.InfinityDao
import com.example.data.local.InfinitySettings
import com.example.data.local.PreferencesRepository
import com.example.data.network.InfinityEnvironmentObserver
import com.example.data.rag.OfflineRagEngine
import com.example.data.rag.RagSearchHit
import com.example.domain.model.AttachmentType
import com.example.domain.model.ChatAttachment
import com.example.domain.model.OrchestratorMode
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

private const val TAG = "HybridAiRepository"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

/**
 * Router IA Híbrido real (sin respuestas placeholder simuladas):
 * - Modo ONLINE_PRIORITY / AUTO con red: Firebase AI Logic (`gemini-4-hydrogen` + failover `gemini-3.5-flash-lite`)
 *   con App Check, inyección de memorias fijadas + citas RAG Offline + adjuntos multimodales.
 * - Modo OFFLINE_STRICT o sin red en AUTO: pipeline local en proceso (RAG Offline + ModelPoolScheduler + análisis determinístico honesto).
 */
class HybridAiRepository(
    private val context: Context,
    private val dao: InfinityDao,
    private val ragEngine: OfflineRagEngine,
    private val modelPool: ModelPoolScheduler,
    private val preferences: PreferencesRepository
) : AiRepository {

    private fun createCloudModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = content {
                text(
                    "Eres Infinity AOS, orquestador técnico nativo en Android (Kotlin, Jetpack Compose, Material 3, Room, DataStore, Shizuku, Terminal en proceso sin puertos). " +
                        "Responde en español claro, preciso y verificable. Respeta la Política de Honestidad: nunca inventes pruebas, archivos ni ejecución en hardware ausente. " +
                        "Cuando el contexto incluya fragmentos de Biblioteca RAG Local, cita explícitamente las fuentes relevantes con el formato [Fuente: ...]."
                )
            }
        )

    private val primaryCloudModel by lazy {
        // gemini-4-hydrogen usa ThinkingLevel.LOW (MINIMAL provoca HTTP 400).
        createCloudModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackCloudModel by lazy {
        createCloudModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    override fun streamResponse(
        prompt: String,
        mode: OrchestratorMode,
        history: List<ChatMessageEntity>,
        attachments: List<ChatAttachment>,
        isOfflineMode: Boolean,
        activeLocalModel: String,
        temperature: Float,
        enabledConnectors: List<String>,
        inferenceConfig: AssistantInferenceConfig
    ): Flow<AiStreamEvent> = flow {
        val settings = preferences.settingsFlow.first()
        val routingMode = AiRoutingMode.entries.firstOrNull { it.name == settings.aiRoutingMode }
            ?: AiRoutingMode.AUTO
        val envObserver = InfinityEnvironmentObserver.getInstance(context)
        val netEnv = envObserver.networkEnv.value
        val hasOnlineNetwork = !isOfflineMode && netEnv.isConnected

        val ragHits = ragEngine.search(prompt, limit = 3)
        val linkedAccounts = withContext(Dispatchers.IO) {
            runCatching { dao.getConnectionAccountsOnce() }.getOrDefault(emptyList())
        }

        val shouldUseLocalOnly = isOfflineMode ||
            routingMode == AiRoutingMode.OFFLINE_STRICT ||
            (routingMode == AiRoutingMode.AUTO && !hasOnlineNetwork)

        if (shouldUseLocalOnly) {
            val localReport = buildHonestOfflineResponse(
                prompt = prompt,
                mode = mode,
                attachments = attachments,
                settings = settings,
                inferenceConfig = inferenceConfig,
                ragHits = ragHits,
                linkedAccounts = linkedAccounts,
                routingMode = routingMode,
                hasOnlineNetwork = hasOnlineNetwork
            )
            val badge = "Local Offline · RAG (${ragHits.size} citas)"
            emit(AiStreamEvent.Chunk(localReport, badge))
            emit(AiStreamEvent.Completed(localReport, badge, isPlaceholder = false))
            return@flow
        }

        // Ruta Online: Firebase AI Logic (gemini-4-hydrogen -> fallback gemini-3.5-flash-lite)
        val chatHistory = buildGeminiHistory(history)
        val userContent = buildEnrichedUserContent(
            prompt = prompt,
            mode = mode,
            attachments = attachments,
            inferenceConfig = inferenceConfig,
            ragHits = ragHits,
            enabledConnectors = enabledConnectors,
            linkedAccounts = linkedAccounts
        )

        var usedFallback = false
        val primaryTargetModel = primaryCloudModel
        val fullText = try {
            withTimeout(PRIMARY_TIMEOUT_MS) {
                streamWithModel(
                    model = primaryTargetModel,
                    badge = "Infinity · gemini-4-hydrogen",
                    history = chatHistory,
                    userContent = userContent,
                    onChunk = { accumulated, badge -> emit(AiStreamEvent.Chunk(accumulated, badge)) }
                )
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            usedFallback = true
            Log.w(TAG, "Primary gemini-4-hydrogen timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over", e)
            withTimeout(FALLBACK_TIMEOUT_MS) {
                streamWithModel(
                    model = fallbackCloudModel,
                    badge = "Infinity · gemini-3.5-flash-lite (respaldo)",
                    history = chatHistory,
                    userContent = userContent,
                    onChunk = { accumulated, badge -> emit(AiStreamEvent.Chunk(accumulated, badge)) }
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                Log.e(TAG, "Non-transient Firebase AI Logic error", e)
                throw e
            }
            currentCoroutineContext().ensureActive()
            usedFallback = true
            Log.w(TAG, "Primary gemini-4-hydrogen transient error; failing over to gemini-3.5-flash-lite", e)
            withTimeout(FALLBACK_TIMEOUT_MS) {
                streamWithModel(
                    model = fallbackCloudModel,
                    badge = "Infinity · gemini-3.5-flash-lite (respaldo)",
                    history = chatHistory,
                    userContent = userContent,
                    onChunk = { accumulated, badge -> emit(AiStreamEvent.Chunk(accumulated, badge)) }
                )
            }
        }

        if (fullText.isBlank()) {
            throw IllegalStateException("El modelo Gemini devolvió una respuesta vacía.")
        }

        val finalBadge = if (usedFallback) "Infinity · gemini-3.5-flash-lite" else "Infinity · gemini-4-hydrogen"
        emit(AiStreamEvent.Completed(fullText, finalBadge, isPlaceholder = false))
    }

    private suspend fun streamWithModel(
        model: GenerativeModel,
        badge: String,
        history: List<Content>,
        userContent: Content,
        onChunk: suspend (String, String) -> Unit
    ): String {
        val chat = model.startChat(history = history)
        val accumulated = StringBuilder()
        chat.sendMessageStream(userContent).collect { chunk ->
            val delta = chunk.text
            if (!delta.isNullOrEmpty()) {
                accumulated.append(delta)
                onChunk(accumulated.toString(), badge)
            }
        }
        return accumulated.toString()
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private fun buildGeminiHistory(history: List<ChatMessageEntity>): List<Content> {
        // Excluir el último turno si ya es el mensaje actual del usuario guardado antes de llamar al stream
        val trimmed = if (history.lastOrNull()?.role == "user") history.dropLast(1) else history
        return trimmed.takeLast(12).map { msg ->
            val role = if (msg.role == "user") "user" else "model"
            content(role) { text(msg.text.take(3500)) }
        }
    }

    private suspend fun buildEnrichedUserContent(
        prompt: String,
        mode: OrchestratorMode,
        attachments: List<ChatAttachment>,
        inferenceConfig: AssistantInferenceConfig,
        ragHits: List<RagSearchHit>,
        enabledConnectors: List<String>,
        linkedAccounts: List<ConnectionAccountEntity>
    ): Content {
        val bitmaps = withContext(Dispatchers.IO) {
            attachments.filter { it.type == AttachmentType.IMAGE }.take(3).mapNotNull { att ->
                decodeDownsampledBitmap(att.uriString)
            }
        }

        val textContext = buildString {
            appendLine("[Perfil activo: ${inferenceConfig.profile.label} · Modo Orquestador: ${mode.label}]")
            if (inferenceConfig.systemPrompt.isNotBlank()) {
                appendLine("[Directriz usuario: ${inferenceConfig.systemPrompt.take(350)}]")
            }
            if (inferenceConfig.activePinnedMemories.isNotEmpty()) {
                appendLine("[Memorias fijadas:]")
                inferenceConfig.activePinnedMemories.take(5).forEach { appendLine("- $it") }
            }
            if (ragHits.isNotEmpty()) {
                appendLine("[Conocimiento verificado RAG Offline — cita cuando aplique:]")
                ragHits.forEach { hit ->
                    appendLine("${hit.formattedCitation} ${hit.document.title}: ${hit.document.contentChunk.take(380)}")
                }
            }
            val linkedNames = linkedAccounts.filter { it.status == "CONECTADO" }.map { it.displayName }
            if (linkedNames.isNotEmpty() || enabledConnectors.isNotEmpty()) {
                appendLine("[MCP/Conexiones activas: ${(linkedNames + enabledConnectors).distinct().joinToString(", ")}]")
            }
            attachments.filter { it.type == AttachmentType.TEXT_DOCUMENT }.forEach { doc ->
                appendLine("[Archivo adjunto '${doc.displayName}' (${doc.sizeBytes} bytes):]")
                appendLine(doc.extractedText.take(3000))
            }
            attachments.filter { it.type == AttachmentType.VIDEO }.forEach { vid ->
                appendLine("[Video adjunto: ${vid.displayName} (${vid.mimeType}, ${vid.sizeBytes} bytes)]")
            }
            appendLine()
            append("Solicitud del usuario: ")
            append(prompt.ifBlank { "Analiza los adjuntos proporcionados." })
        }

        return content("user") {
            bitmaps.forEach { bmp -> image(bmp) }
            text(textContext)
        }
    }

    private fun decodeDownsampledBitmap(uriString: String): Bitmap? {
        return runCatching {
            val uri = Uri.parse(uriString)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            val maxDim = 1280
            var sample = 1
            while (bounds.outWidth / sample > maxDim || bounds.outHeight / sample > maxDim) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, opts)
            }
        }.getOrNull()
    }

    private fun buildHonestOfflineResponse(
        prompt: String,
        mode: OrchestratorMode,
        attachments: List<ChatAttachment>,
        settings: InfinitySettings,
        inferenceConfig: AssistantInferenceConfig,
        ragHits: List<RagSearchHit>,
        linkedAccounts: List<ConnectionAccountEntity>,
        routingMode: AiRoutingMode,
        hasOnlineNetwork: Boolean
    ): String {
        val runtime = modelPool.inspectLocalRuntime(settings)
        val reason = when {
            settings.isOfflineMode -> "Modo Offline Estricto activado (tráfico saliente bloqueado)"
            routingMode == AiRoutingMode.OFFLINE_STRICT -> "Router configurado en Offline Estricto"
            !hasOnlineNetwork -> "Sin conectividad de red activa (failover automático local)"
            else -> "Ejecución local en proceso"
        }

        return buildString {
            appendLine("### Respuesta Local Verificada (${mode.label})")
            appendLine("- **Motivo de ruta local:** $reason")
            appendLine("- **Estado real de motor IA local:** ${runtime.honestCapabilitySummary}")
            appendLine("- **Cuota de hardware:** RAM libre `${runtime.hardwareQuota.availableRamMb}/${runtime.hardwareQuota.totalRamMb} MB` · Batería `${runtime.hardwareQuota.batteryPct}%` · Térmica `${runtime.hardwareQuota.thermalStatusLabel}`")
            appendLine()

            if (attachments.isNotEmpty()) {
                appendLine("**Adjuntos procesados localmente (${attachments.size}):**")
                attachments.forEach { att ->
                    appendLine("- `${att.displayName}` (${att.type.name}, ${att.sizeBytes} bytes)")
                    if (att.extractedText.isNotBlank()) {
                        appendLine("  > Extracto: `${att.extractedText.take(220).replace("\n", " ")}`")
                    }
                }
                appendLine()
            }

            if (inferenceConfig.activePinnedMemories.isNotEmpty()) {
                appendLine("**Memorias fijadas activas:** ${inferenceConfig.activePinnedMemories.take(3).joinToString(" | ")}")
                appendLine()
            }

            if (ragHits.isNotEmpty()) {
                appendLine("**Conocimiento recuperado de Biblioteca RAG Offline:**")
                ragHits.forEach { hit ->
                    appendLine("- **${hit.document.title}** ${hit.formattedCitation}")
                    appendLine("  ${hit.document.contentChunk}")
                }
                appendLine()
            }

            val connected = linkedAccounts.filter { it.status == "CONECTADO" }.map { it.displayName }
            if (connected.isNotEmpty()) {
                appendLine("**Cuentas vinculadas en bóveda (en espera hasta volver a Online):** ${connected.joinToString(", ")}")
                appendLine()
            }

            appendLine("**Siguiente paso accionable para tu consulta (`${prompt.take(100)}`):**")
            if (!runtime.hasNativeJniRuntime) {
                appendLine("Este APK ejecuta análisis determinístico + RAG Offline en proceso sin librería C++ `.so` empaquetada. Si deseas inferencia generativa completa con Gemini (`gemini-4-hydrogen`), desactiva Modo Offline o cambia a **AUTO / Online Prioritario** con conexión a internet.")
            } else if (runtime.activeSelectedFile == null) {
                appendLine("El runtime JNI está listo, pero falta importar pesos `.gguf`/`.task` en `Tools -> Modelos Locales` (`filesDir/motor_central/ia_locales/modelos/`).")
            } else {
                appendLine("Modelo `${runtime.activeSelectedFile.name}` verificado con RAG aplicado (${ragHits.size} citas). Puedes ejecutar comandos en Terminal local o abrir Studio para aplicar cambios.")
            }
        }.trim()
    }
}
