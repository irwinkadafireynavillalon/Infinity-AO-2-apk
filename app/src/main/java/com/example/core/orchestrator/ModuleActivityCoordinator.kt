package com.example.core.orchestrator

import com.example.domain.model.CoreModuleId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class PendingModuleLimitPrompt(
    val requestedModule: CoreModuleId,
    val activeModules: List<CoreModuleId>
)

/**
 * Regla Maestra de Concurrencia de Módulos (PDF v10):
 * Máximo 4 módulos activos en memoria/navegación simultáneamente para proteger RAM y estabilidad.
 * Si se intenta abrir un 5.º módulo, solicita al usuario elegir qué módulo activo cerrar.
 */
class ModuleActivityCoordinator {
    private val _activeModules = MutableStateFlow(listOf(CoreModuleId.CHATBOT))
    val activeModules: StateFlow<List<CoreModuleId>> = _activeModules.asStateFlow()

    private val _pendingLimitPrompt = MutableStateFlow<PendingModuleLimitPrompt?>(null)
    val pendingLimitPrompt: StateFlow<PendingModuleLimitPrompt?> = _pendingLimitPrompt.asStateFlow()

    fun requestOpenModule(module: CoreModuleId): Boolean {
        val current = _activeModules.value
        if (module in current) {
            _activeModules.value = (listOf(module) + current.filterNot { it == module })
            return true
        }
        if (current.size < MAX_ACTIVE_MODULES) {
            _activeModules.value = (listOf(module) + current)
            return true
        }
        _pendingLimitPrompt.value = PendingModuleLimitPrompt(
            requestedModule = module,
            activeModules = current
        )
        return false
    }

    fun closeModule(module: CoreModuleId) {
        val remaining = _activeModules.value.filterNot { it == module }
        _activeModules.value = if (remaining.isEmpty()) listOf(CoreModuleId.CHATBOT) else remaining
    }

    fun replaceActiveModuleAndOpen(moduleToClose: CoreModuleId, moduleToOpen: CoreModuleId) {
        val updated = _activeModules.value.filterNot { it == moduleToClose }.toMutableList()
        if (moduleToOpen !in updated) {
            updated.add(0, moduleToOpen)
        }
        _activeModules.value = updated.take(MAX_ACTIVE_MODULES)
        _pendingLimitPrompt.value = null
    }

    fun dismissLimitPrompt() {
        _pendingLimitPrompt.value = null
    }

    companion object {
        const val MAX_ACTIVE_MODULES = 4
    }
}
