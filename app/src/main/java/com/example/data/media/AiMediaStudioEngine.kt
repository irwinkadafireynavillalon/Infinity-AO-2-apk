package com.example.data.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

object AiMediaStudioEngine {
    private const val TAG = "AiMediaStudioEngine"

    // Primary model for image generation & editing ("Nano Banana" / gemini-nano-banana-2.1)
    private val imageModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MEDIUM
                }
            }
        )
    }

    // Multimodal model for video analysis & editing script generation (gemini-4-hydrogen)
    private val videoModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            }
        )
    }

    suspend fun processImageAiEdit(context: Context, imageUri: Uri?, promptInstruction: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val model = imageModel
            val promptText = if (imageUri != null) {
                val inputStream = context.contentResolver.openInputStream(imageUri)
                val bytes = inputStream?.use { it.readBytes() } ?: error("No se pudo leer la imagen seleccionada")
                val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                
                val content = content {
                    text("Actúa como estudio experto en edición de imágenes y fotografía profesional. Instrucción de edición del usuario: '$promptInstruction'. Analiza la imagen aportada, aplica las transformaciones descritas en detalle fotográfico, sugerencias de color grading, estilo y parámetros de retoque.")
                    image(bmp)
                }
                val response = model.generateContent(content)
                response.text ?: "Sin respuesta del modelo de imagen IA."
            } else {
                val response = model.generateContent("Genera una especificación técnica detallada, prompt optimizado y paleta de color para la siguiente creación visual solicitada: '$promptInstruction'")
                response.text ?: "Sin respuesta del modelo de generación."
            }
            promptText
        }
    }

    suspend fun processVideoAiAnalysis(context: Context, videoUri: Uri?, promptInstruction: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val model = videoModel
            val videoInfo = if (videoUri != null) {
                "URI de video analizada: $videoUri"
            } else {
                "Sin archivo de video adjunto (análisis conceptual)."
            }

            val prompt = """
                Actúa como director de cine, colorista senior y editor de video profesional en Infinity AOS.
                Instrucción del usuario para edición/análisis de video: '$promptInstruction'
                $videoInfo
                
                Proporciona un desglose completo que incluya:
                1. Storyboard y estructura de cortes sugerida.
                2. Especificaciones exactas de Color Grading (LUTs, temperatura de color, contraste, saturación).
                3. Efectos de transición, velocidad y sincronización de audio.
                4. Código o directivas de renderizado para motores de video en proceso.
            """.trimIndent()

            val response = model.generateContent(prompt)
            response.text ?: "Sin análisis de video generado."
        }
    }
}
