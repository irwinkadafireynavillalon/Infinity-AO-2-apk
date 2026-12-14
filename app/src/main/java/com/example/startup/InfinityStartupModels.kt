package com.example.startup

enum class ComponentCheckStatus(val label: String) {
    PENDIENTE("Pendiente"),
    VERIFICANDO("Verificando"),
    LISTO("Listo"),
    DESCARGANDO("Descargando"),
    DESCARGADO("Descargado"),
    PARCIAL("Opcional / Faltante"),
    ERROR("Error")
}

data class StartupComponentStatus(
    val id: String,
    val title: String,
    val category: String,
    val status: ComponentCheckStatus,
    val detail: String,
    val isEssential: Boolean = true,
    val actionHint: String? = null
)

data class AuthorizedDownloadTask(
    val id: String,
    val displayName: String,
    val url: String,
    val targetRelativePath: String,
    val expectedSha256: String? = null,
    val authorizedByUser: Boolean = true,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = -1L,
    val status: String = "PENDIENTE",
    val errorMessage: String? = null
) {
    val progressPercent: Int?
        get() = if (totalBytes > 0L) {
            ((downloadedBytes.toDouble() / totalBytes.toDouble()) * 100.0).toInt().coerceIn(0, 100)
        } else null
}

data class StartupBootState(
    val isRunning: Boolean = true,
    val isCompleted: Boolean = false,
    val canContinueToApp: Boolean = false,
    val currentTaskTitle: String = "Iniciando verificación real del sistema…",
    val progressFraction: Float = 0f,
    val calculablePercent: Int? = 0,
    val completedSteps: Int = 0,
    val totalSteps: Int = 10,
    val components: List<StartupComponentStatus> = emptyList(),
    val warnings: List<String> = emptyList(),
    val activeDownload: AuthorizedDownloadTask? = null,
    val downloadQueue: List<AuthorizedDownloadTask> = emptyList(),
    val downloadLogs: List<String> = emptyList(),
    val totalElapsedMs: Long = 0L,
    val fatalError: String? = null
)
