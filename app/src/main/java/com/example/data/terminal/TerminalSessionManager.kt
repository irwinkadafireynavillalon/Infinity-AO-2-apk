package com.example.data.terminal

import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ConcurrentHashMap

data class ActiveTerminalJobInfo(
    val tabId: String,
    val command: String,
    val startedAtMs: Long
)

/**
 * Gestor de aislamiento y ciclo de vida de sesiones interactivas de Terminal Local en proceso.
 * Permite ejecutar, rastrear y cancelar trabajos activos por pestaña sin bloquear otras pestañas.
 */
class TerminalSessionManager {
    private val jobs = ConcurrentHashMap<String, Job>()
    private val activeProcesses = ConcurrentHashMap<String, Process>()

    private val _runningJobs = MutableStateFlow<Map<String, ActiveTerminalJobInfo>>(emptyMap())
    val runningJobs: StateFlow<Map<String, ActiveTerminalJobInfo>> = _runningJobs.asStateFlow()

    fun registerJob(tabId: String, command: String, job: Job) {
        jobs[tabId]?.cancel()
        jobs[tabId] = job
        _runningJobs.value = _runningJobs.value + (tabId to ActiveTerminalJobInfo(tabId, command, System.currentTimeMillis()))
        job.invokeOnCompletion {
            jobs.remove(tabId, job)
            activeProcesses.remove(tabId)?.destroy()
            _runningJobs.value = _runningJobs.value - tabId
        }
    }

    fun registerProcess(tabId: String, process: Process) {
        activeProcesses[tabId] = process
    }

    fun cancelTabExecution(tabId: String): Boolean {
        var interrupted = false
        activeProcesses.remove(tabId)?.let { proc ->
            runCatching { proc.destroyForcibly() }
            interrupted = true
        }
        jobs.remove(tabId)?.let { job ->
            job.cancel()
            interrupted = true
        }
        _runningJobs.value = _runningJobs.value - tabId
        return interrupted
    }
}
