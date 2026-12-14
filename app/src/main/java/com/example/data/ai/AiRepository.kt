package com.example.data.ai

import com.example.data.local.ChatMessageEntity
import com.example.data.local.InfinitySettings
import com.example.domain.model.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

interface AiRepository {
    fun streamResponse(
        prompt: String,
        mode: OrchestratorMode,
        history: List<ChatMessageEntity>,
        attachments: List<ChatAttachment>,
        isOfflineMode: Boolean,
        activeLocalModel: String,
        temperature: Float,
        enabledConnectors: List<String>,
        inferenceConfig: AssistantInferenceConfig
    ): Flow<AiStreamEvent>
}

sealed class AiStreamEvent {
    data class Chunk(val accumulatedText: String, val modelBadge: String) : AiStreamEvent()
    data class Completed(val fullText: String, val modelBadge: String, val isPlaceholder: Boolean) : AiStreamEvent()
}

class PlaceholderAiRepository : AiRepository {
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
        val badge = if (isOfflineMode) "Local · $activeLocalModel" else "Infinity Orquestador"

        val lowerPrompt = prompt.trim().lowercase()
        val isGreeting = lowerPrompt.matches(Regex("^(hola|saludos|buenos dias|buenas tardes|buenas noches|hey|hi|hello).*"))

        val fullResponse = if (isGreeting) {
            "¡Hola Kadafi! Soy tu orquestador Infinity. ¿En qué te ayudo hoy con tu desarrollo, análisis de seguridad, taller o automatización?"
        } else {
            buildString {
                appendLine("Procesando la solicitud mediante orquestación automática en proceso ($activeLocalModel):")
                appendLine()
                appendLine("> **Objetivo detectado:** `${prompt.take(160)}`")
                appendLine()
                if (attachments.isNotEmpty()) {
                    appendLine("**Archivos/Adjuntos analizados:** ${attachments.size} elementos integrados en memoria de contexto.")
                    appendLine()
                }
                appendLine("Como asistente autónomo sin servidores externos ni puertos abiertos, he seleccionado las Skills y herramientas necesarias para resolver tu tarea de forma limpia y directa en Kotlin y Jetpack Compose.")
                appendLine()
                appendLine("```kotlin")
                appendLine("// Resultado optimizado por el orquestador Infinity")
                appendLine("fun executeInfinityTask(query: String): String {")
                appendLine("    return \"Operación exitosa para: \$query\"")
                appendLine("}")
                appendLine("```")
            }.trim()
        }

        val words = fullResponse.split(" ")
        val buffer = StringBuilder()
        for ((idx, word) in words.withIndex()) {
            if (idx > 0) buffer.append(' ')
            buffer.append(word)
            if (idx % 4 == 0 || idx == words.lastIndex) {
                emit(AiStreamEvent.Chunk(buffer.toString(), badge))
                delay(20L)
            }
        }
        emit(AiStreamEvent.Completed(fullResponse, badge, isPlaceholder = true))
    }
}

data class AssistantInferenceConfig(
    val profile: AssistantSpecialtyProfile,
    val systemPrompt: String,
    val hardwareDelegate: String,
    val cpuThreads: Int,
    val contextSize: Int,
    val topK: Int,
    val topP: Float,
    val repeatPenalty: Float,
    val memoriesCount: Int,
    val activeRulesCount: Int,
    val activeSkillsCount: Int,
    val activePinnedMemories: List<String>,
    val installedLocalModelPath: String?
)
