package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.startup.AuthorizedDownloadTask
import com.example.startup.InfinityStartupManager
import com.example.startup.StartupBootState
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class StartupViewModel @JvmOverloads constructor(
    application: Application
) : AndroidViewModel(application) {

    private val manager = InfinityStartupManager(application)

    private val _bootState = MutableStateFlow(StartupBootState())
    val bootState: StateFlow<StartupBootState> = _bootState.asStateFlow()

    private val _enteredMainApp = MutableStateFlow(false)
    val enteredMainApp: StateFlow<Boolean> = _enteredMainApp.asStateFlow()

    private val _inspectBootDiagnostics = MutableStateFlow(false)
    val inspectBootDiagnostics: StateFlow<Boolean> = _inspectBootDiagnostics.asStateFlow()

    private val _notice = MutableStateFlow<String?>(null)
    val notice: StateFlow<String?> = _notice.asStateFlow()

    private var initJob: Job? = null

    init {
        startRealInitialization(autoEnterWhenReady = true)
    }

    fun startRealInitialization(autoEnterWhenReady: Boolean = false) {
        initJob?.cancel()
        if (!autoEnterWhenReady) {
            _inspectBootDiagnostics.value = true
        }
        initJob = viewModelScope.launch {
            manager.runInitializationFlow().collect { state ->
                _bootState.value = state
                if (state.isCompleted &&
                    state.canContinueToApp &&
                    state.fatalError == null &&
                    autoEnterWhenReady &&
                    !_inspectBootDiagnostics.value
                ) {
                    val hasDownloadFailures = state.downloadQueue.any {
                        it.authorizedByUser && it.status != "COMPLETADO" && it.status != "PAUSADO_OFFLINE"
                    }
                    if (!hasDownloadFailures) {
                        _enteredMainApp.value = true
                    }
                }
            }
        }
    }

    fun enterAppNow() {
        _inspectBootDiagnostics.value = false
        _enteredMainApp.value = true
    }

    fun openBootDiagnosticsOverlay() {
        _inspectBootDiagnostics.value = true
        startRealInitialization(autoEnterWhenReady = false)
    }

    fun enqueueAuthorizedDownload(
        displayName: String,
        url: String,
        targetRelativePath: String,
        expectedSha256: String?
    ) {
        runCatching {
            val updated = manager.enqueueAuthorizedDownload(displayName, url, targetRelativePath, expectedSha256)
            _bootState.value = _bootState.value.copy(downloadQueue = updated)
            _notice.value = "Descarga autorizada agregada a la cola"
            startRealInitialization(autoEnterWhenReady = false)
        }.onFailure { err ->
            _notice.value = err.localizedMessage ?: "No se pudo agregar la descarga"
        }
    }

    fun removeDownload(id: String) {
        val updated = manager.removeDownloadTask(id)
        _bootState.value = _bootState.value.copy(downloadQueue = updated)
    }

    fun clearNotice() {
        _notice.value = null
    }
}
