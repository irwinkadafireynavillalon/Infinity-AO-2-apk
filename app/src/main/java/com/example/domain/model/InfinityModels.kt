package com.example.domain.model

enum class OrchestratorMode(
    val label: String,
    val subtitle: String,
    val targetModelLabel: String
) {
    CONSTRUCTOR(
        label = "Constructor",
        subtitle = "Orquestación equilibrada y arquitectura",
        targetModelLabel = "gemini-4-hydrogen · Auto"
    ),
    HIGH_THINKING(
        label = "Razonamiento",
        subtitle = "Análisis profundo paso a paso",
        targetModelLabel = "gemini-4-carbon · Thinking HIGH"
    ),
    FAST(
        label = "Rápido",
        subtitle = "Baja latencia para respuestas inmediatas",
        targetModelLabel = "gemini-3.5-flash-lite"
    ),
    VISION(
        label = "Visión",
        subtitle = "Comprensión de imágenes, video y docs",
        targetModelLabel = "gemini-4-neon · Multimodal"
    )
}

enum class AttachmentType {
    IMAGE,
    VIDEO,
    TEXT_DOCUMENT
}

data class ChatAttachment(
    val id: String,
    val uriString: String,
    val displayName: String,
    val mimeType: String,
    val type: AttachmentType,
    val sizeBytes: Long = 0L,
    val extractedText: String = ""
)

enum class CoreModuleId(
    val route: String,
    val title: String,
    val subtitle: String
) {
    CHATBOT("chat", "Chatbot IA", "Orquestador multimodal, TTS y adjuntos"),
    STUDIO("studio", "Studio", "Espacio de código, plantillas y motor_central/"),
    TOOLS("tools", "Tools (Taller)", "Modelos .gguf, RAM y diagnóstico Android"),
    SYSTEM("system", "Sistema", "Gestión total de apps, permisos, APKs y Shizuku"),
    FILES("files", "Archivo", "Explorador dual, compresor, POSIX, Hex y visores"),
    BROWSER("browser", "Navegador", "Portal Web privado, AdBlock, DevTools y descargas"),
    TERMINAL("terminal", "Terminal local", "Ejecutor seguro en proceso sobre filesDir"),
    MCP_SKILLS("mcp_skills", "MCP Skills", "Conectores GitHub, Cloud, IA, Supabase y Skills en proceso"),
    SECURITY("security", "Seguridad", "Escudo de red, APN/VPN/DNS, bóveda y auditoría"),
    MEDIA("media", "Media (Multimedia)", "Reproductor MX, Spotify bridge, EXIF y grabadora"),
    PORTAL("portal", "Portal", "Hub de repositorios, APKs locales, servidor y constructor"),
    AUTOMATION("automation", "Automatización", "Constructor de flujos y reglas automáticas"),
    ALPHA("alpha", "Alpha Ω", "Laboratorio digital de investigación, análisis y ciberseguridad")
}

data class LocalGgufModelSpec(
    val fileName: String,
    val role: String,
    val approxSizeMb: Int,
    val folderPath: String,
    val companionFile: String? = null
)

object MotorCentralCatalog {
    val ggufModels = listOf(
        LocalGgufModelSpec(
            fileName = "gemma-3-270m-it-Q4_K_M.gguf",
            role = "Chat rápido y tareas ligeras",
            approxSizeMb = 210,
            folderPath = "motor_central/ia_locales/modelos/"
        ),
        LocalGgufModelSpec(
            fileName = "qwen2.5-1.5b-instruct-q4_k_m.gguf",
            role = "Razonamiento general, productividad y redacción",
            approxSizeMb = 980,
            folderPath = "motor_central/ia_locales/modelos/"
        ),
        LocalGgufModelSpec(
            fileName = "qwen2.5-coder-1.5b-instruct-q4_k_m.gguf",
            role = "Programación, refactorización y validación",
            approxSizeMb = 990,
            folderPath = "motor_central/ia_locales/modelos/"
        ),
        LocalGgufModelSpec(
            fileName = "SmolVLM-256M-Instruct-Q8_0.gguf",
            role = "Visión y análisis multimodal ligero",
            approxSizeMb = 340,
            folderPath = "motor_central/ia_locales/modelos/",
            companionFile = "mmproj-SmolVLM-256M-Instruct-Q8_0.gguf"
        ),
        LocalGgufModelSpec(
            fileName = "paraphrase-multilingual-MiniLM-L12-v2-Q8_0.gguf",
            role = "Embeddings locales y buscador RAG",
            approxSizeMb = 135,
            folderPath = "motor_central/embeddings/"
        )
    )

    val motorCentralTree = """
        motor_central/
        ├── configuracion.py
        ├── prisma.config.ts
        ├── orquestador/ (chatbot, asistente, catorce_funciones, nix_droid)
        ├── modelos_fundacionales/ (catalogo_modelos.py, selector_modelo.py)
        ├── ia_locales/modelos/ (.gguf x5 + mmproj)
        ├── inferencia/ (motor_inferencia.py, gestor_procesos.py)
        ├── embeddings/ (motor_embeddings.py)
        ├── rag/ (indexador.py, recuperador.py)
        ├── base_vectorial_supabase/ (cliente_supabase.py, sincronizador_vectores.py)
        ├── mcp/ (cliente_mcp.py, catalogo_servidores.py)
        ├── comite_agentes/ (orquestador, regulador, constructor, vigia, notificador)
        ├── verificacion/ (pruebas_automaticas.py, validador_cambios.py)
        ├── programacion/ (asistente_codigo.py, refactorizador.py)
        ├── busqueda_investigacion/ (buscador_web.py, investigacion_guiada.py)
        ├── multimedia_imagen/ (generador, editor, analizador_vision)
        ├── multimedia_video/ (editor_video.py, generador_video.py)
        ├── productividad_contenido/ (redactor.py, organizador_ideas.py)
        ├── automatizacion/ (motor_automatizacion.py, reglas.py, programador.py)
        ├── terminal/ (ejecutor.py, lista_permitidos.py, supervisor.py)
        ├── acceso_root/ (shizuku, shell_root)
        ├── google_cloud/ (consola_admin.py, cloud_shell_puente.py)
        ├── estudios/ (editor_codigo.py, compilador.py, descargador_github.py)
        ├── taller/ (diagnosticos.py, firmwares, scripts_reparacion)
        ├── integraciones/ (gestor_env, vinculacion_google, vinculacion_github, proveedores_ia)
        └── biblioteca/ (cache_conocimiento, mi_zona, buscador_local)
    """.trimIndent()
}
