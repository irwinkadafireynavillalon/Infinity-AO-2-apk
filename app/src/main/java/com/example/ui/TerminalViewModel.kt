package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.InfinitySettings
import com.example.data.local.PreferencesRepository
import com.example.data.network.InfinityEnvironmentObserver
import com.example.data.network.LiveNetworkEnvironment
import com.example.data.terminal.ActiveTerminalJobInfo
import com.example.data.terminal.TerminalEngineRepository
import com.example.data.terminal.TerminalSessionManager
import com.example.domain.model.ShizukuBridgeStatus
import com.example.domain.model.TerminalCatalog
import com.example.domain.model.TerminalPackageSpec
import com.example.domain.model.TerminalShellProfile
import com.example.domain.model.TerminalTabSession
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

class TerminalViewModel @JvmOverloads constructor(
    application: Application
) : AndroidViewModel(application) {

    private val repo = TerminalEngineRepository(application)
    private val prefs = PreferencesRepository(application)
    private val envObserver = InfinityEnvironmentObserver.getInstance(application)
    private val sessionManager = TerminalSessionManager()

    val runningJobs: StateFlow<Map<String, ActiveTerminalJobInfo>> = sessionManager.runningJobs
    val liveNetworkEnv: StateFlow<LiveNetworkEnvironment> = envObserver.networkEnv
    val activeSettings: StateFlow<InfinitySettings> = prefs.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), InfinitySettings())

    private val _tabs = MutableStateFlow<List<TerminalTabSession>>(emptyList())
    val tabs: StateFlow<List<TerminalTabSession>> = _tabs.asStateFlow()

    private val _activeTabId = MutableStateFlow("")
    val activeTabId: StateFlow<String> = _activeTabId.asStateFlow()

    private val _commandInput = MutableStateFlow("")
    val commandInput: StateFlow<String> = _commandInput.asStateFlow()

    private val _fontSizeSp = MutableStateFlow(13f)
    val fontSizeSp: StateFlow<Float> = _fontSizeSp.asStateFlow()

    private val _ctrlActive = MutableStateFlow(false)
    val ctrlActive: StateFlow<Boolean> = _ctrlActive.asStateFlow()

    private val _altActive = MutableStateFlow(false)
    val altActive: StateFlow<Boolean> = _altActive.asStateFlow()

    private val _shizukuStatus = MutableStateFlow<ShizukuBridgeStatus?>(null)
    val shizukuStatus: StateFlow<ShizukuBridgeStatus?> = _shizukuStatus.asStateFlow()

    private val _installedPackages = MutableStateFlow<Set<String>>(emptySet())
    val installedPackages: StateFlow<Set<String>> = _installedPackages.asStateFlow()

    private val _generatedFileUri = MutableStateFlow<Uri?>(null)
    val generatedFileUri: StateFlow<Uri?> = _generatedFileUri.asStateFlow()

    private val _notice = MutableStateFlow<String?>(null)
    val notice: StateFlow<String?> = _notice.asStateFlow()

    private var historyCursor = -1
    private var lastSignature: String? = null

    init {
        viewModelScope.launch {
            repo.ensureEnvironmentReady()
            _shizukuStatus.value = repo.checkShizukuStatus()
            _installedPackages.value = repo.getInstalledPackagesList()
            val net = liveNetworkEnv.value
            val initialEnv = buildDynamicEnvVars(activeSettings.value, net)
            val initialTab = TerminalTabSession(
                id = UUID.randomUUID().toString(),
                title = "Bash #1",
                profile = TerminalShellProfile.BASH,
                workingDir = repo.getDefaultHomePath(),
                lines = listOf(
                    "\u001B[32mInfinity Termux + Nix-on-Droid + Shizuku rish\u001B[0m",
                    "\u001B[36mEntorno en proceso (sin puertos HTTP) · ${net.shortSummary()}\u001B[0m",
                    "Escribe \u001B[33mhelp\u001B[0m, \u001B[33mifconfig\u001B[0m, \u001B[33mnslookup\u001B[0m o \u001B[33minfinity-config\u001B[0m."
                ),
                envVars = initialEnv
            )
            _tabs.value = listOf(initialTab)
            _activeTabId.value = initialTab.id
        }

        viewModelScope.launch {
            combine(prefs.settingsFlow, envObserver.networkEnv) { s, net -> s to net }
                .collect { (s, net) ->
                    val dynamicEnv = buildDynamicEnvVars(s, net)
                    val sig = "${s.isOfflineMode}|${s.privateDnsMode}|${s.vpnProtocol}|${s.apnProfile}|${s.activeLocalModel}|${net.transportLabel}|${net.isVpnActive}|${net.isPrivateDnsActive}|${net.privateDnsServer}|${net.dnsServers.joinToString(",")}"
                    val changed = lastSignature != null && lastSignature != sig
                    lastSignature = sig
                    if (changed) {
                        envObserver.flushJvmDnsCacheSafely()
                    }
                    _tabs.value = _tabs.value.map { tab ->
                        val updatedVars = tab.envVars + dynamicEnv
                        val updatedLines = if (changed && tab.id == _activeTabId.value) {
                            val modeTag = if (s.isOfflineMode) "OFFLINE" else "ONLINE"
                            val logLine = "\u001B[36m[Adaptación Auto]\u001B[0m $modeTag · ${net.shortSummary()} · DNS=${s.privateDnsMode} · VPN=${s.vpnProtocol}"
                            (tab.lines + logLine).takeLast(300)
                        } else {
                            tab.lines
                        }
                        tab.copy(envVars = updatedVars, lines = updatedLines)
                    }
                }
        }
    }

    fun refreshNetworkEnvironment() {
        envObserver.flushJvmDnsCacheSafely()
        envObserver.refreshSnapshot("Sincronización manual Terminal")
        _notice.value = "Red/DNS/VPN sincronizado: ${liveNetworkEnv.value.shortSummary()}"
    }

    private fun buildDynamicEnvVars(s: InfinitySettings, net: LiveNetworkEnvironment): Map<String, String> = mapOf(
        "INFINITY_OFFLINE" to s.isOfflineMode.toString(),
        "INFINITY_DNS" to s.privateDnsMode,
        "INFINITY_VPN" to s.vpnProtocol,
        "INFINITY_APN" to s.apnProfile,
        "INFINITY_MODEL" to s.activeLocalModel,
        "SHIELD_WEBRTC" to s.shieldWebRtcLeak.toString(),
        "SHIELD_ADB" to s.shieldAdbGuard.toString(),
        "NET_TRANSPORT" to net.transportLabel,
        "NET_IFACE" to net.interfaceName.ifBlank { if (net.isVpnActive) "tun0" else "wlan0" },
        "NET_VPN" to net.isVpnActive.toString(),
        "NET_PRIVATE_DNS" to if (net.isPrivateDnsActive) net.privateDnsServer.ifBlank { "active" } else "off",
        "NET_DNS_SERVERS" to net.dnsServers.joinToString(","),
        "NET_VALIDATED" to net.validated.toString()
    )

    fun updateCommandInput(value: String) {
        _commandInput.value = value
    }

    fun clearNotice() {
        _notice.value = null
    }

    fun adjustFontSize(delta: Float) {
        _fontSizeSp.value = (_fontSizeSp.value + delta).coerceIn(10f, 22f)
    }

    fun toggleCtrl() {
        _ctrlActive.value = !_ctrlActive.value
    }

    fun toggleAlt() {
        _altActive.value = !_altActive.value
    }

    fun selectTab(tabId: String) {
        _activeTabId.value = tabId
        historyCursor = -1
    }

    fun createTab(
        profile: TerminalShellProfile,
        customDir: String? = null,
        bannerLine: String? = null,
        envVars: Map<String, String> = emptyMap()
    ): String {
        val dir = customDir ?: when (profile) {
            TerminalShellProfile.NIX_SHELL -> repo.getNixStorePath()
            TerminalShellProfile.TALLER_OTG -> repo.getWorkspacePath("tools_vault")
            else -> repo.getDefaultHomePath()
        }
        val num = _tabs.value.size + 1
        val mergedEnv = buildDynamicEnvVars(activeSettings.value, liveNetworkEnv.value) + envVars
        val tab = TerminalTabSession(
            id = UUID.randomUUID().toString(),
            title = "${profile.label} #$num",
            profile = profile,
            workingDir = dir,
            lines = listOfNotNull(
                "\u001B[32mSesión ${profile.label} iniciada en $dir\u001B[0m",
                bannerLine
            ),
            envVars = mergedEnv
        )
        _tabs.value = _tabs.value + tab
        _activeTabId.value = tab.id
        historyCursor = -1
        return tab.id
    }

    fun closeTab(tabId: String) {
        if (_tabs.value.size <= 1) return
        val remaining = _tabs.value.filterNot { it.id == tabId }
        _tabs.value = remaining
        if (_activeTabId.value == tabId) {
            _activeTabId.value = remaining.last().id
        }
    }

    fun openFromEcosystem(
        profile: TerminalShellProfile,
        workingSubdir: String,
        banner: String,
        envVars: Map<String, String>,
        commandToRun: String? = null
    ) {
        val dir = repo.getWorkspacePath(workingSubdir)
        createTab(profile = profile, customDir = dir, bannerLine = banner, envVars = envVars)
        if (!commandToRun.isNullOrBlank()) {
            runCommand(commandToRun)
        }
    }

    fun runCommand(overrideCommand: String? = null) {
        val cmd = (overrideCommand ?: _commandInput.value).trim()
        if (cmd.isBlank()) return
        if (overrideCommand == null) {
            _commandInput.value = ""
        }
        historyCursor = -1

        val currentTab = _tabs.value.firstOrNull { it.id == _activeTabId.value } ?: return
        val job = viewModelScope.launch {
            val result = try {
                repo.executeCommand(
                    rawCommand = cmd,
                    currentDirPath = currentTab.workingDir,
                    envVars = currentTab.envVars,
                    settings = activeSettings.value,
                    networkEnv = liveNetworkEnv.value,
                    sessionManager = sessionManager,
                    tabId = currentTab.id
                )
            } catch (c: kotlinx.coroutines.CancellationException) {
                throw c
            } catch (t: Throwable) {
                com.example.data.terminal.TerminalExecResult(
                    outputLines = listOf("\u001B[33m[Recuperado]\u001B[0m ${t.localizedMessage ?: t.javaClass.simpleName}"),
                    newWorkingDir = currentTab.workingDir
                )
            }
            if (result.generatedFileUri != null) {
                _generatedFileUri.value = result.generatedFileUri
            }
            _tabs.value = _tabs.value.map { tab ->
                if (tab.id != currentTab.id) {
                    tab
                } else {
                    val promptHeader = "\u001B[33m${tab.profile.promptTag}\u001B[0m $cmd"
                    val updatedLines = if (result.shouldClear) {
                        listOf("\u001B[32mConsola limpiada.\u001B[0m")
                    } else {
                        (tab.lines + promptHeader + result.outputLines).takeLast(300)
                    }
                    tab.copy(
                        workingDir = result.newWorkingDir,
                        lines = updatedLines,
                        history = (listOf(cmd) + tab.history).take(60)
                    )
                }
            }
        }
        sessionManager.registerJob(currentTab.id, cmd, job)
    }

    fun handleQuickKey(key: String) {
        val currentTab = _tabs.value.firstOrNull { it.id == _activeTabId.value }
        when (key) {
            "CTRL" -> toggleCtrl()
            "ALT" -> toggleAlt()
            "UP" -> {
                val hist = currentTab?.history.orEmpty()
                if (hist.isNotEmpty()) {
                    historyCursor = (historyCursor + 1).coerceAtMost(hist.lastIndex)
                    _commandInput.value = hist[historyCursor]
                }
            }
            "DOWN" -> {
                val hist = currentTab?.history.orEmpty()
                if (historyCursor > 0) {
                    historyCursor--
                    _commandInput.value = hist[historyCursor]
                } else {
                    historyCursor = -1
                    _commandInput.value = ""
                }
            }
            "TAB" -> {
                val prefix = _commandInput.value.trim()
                val candidates = listOf("pkg ", "nix-shell", "rish ", "adb ", "fastboot ", "python-pptx ", "pandoc ", "luhn-check ", "help", "clear", "env")
                val match = candidates.firstOrNull { it.startsWith(prefix, ignoreCase = true) }
                if (match != null) _commandInput.value = match
            }
            "ESC" -> {
                _ctrlActive.value = false
                _altActive.value = false
            }
            "HOME", "END", "LEFT", "RIGHT", "PGUP", "PGDN" -> Unit
            else -> {
                if (_ctrlActive.value && key.equals("C", true)) {
                    val interrupted = currentTab != null && sessionManager.cancelTabExecution(currentTab.id)
                    if (interrupted && currentTab != null) {
                        _tabs.value = _tabs.value.map { tab ->
                            if (tab.id == currentTab.id) tab.copy(lines = (tab.lines + "^C (proceso cancelado)").takeLast(300)) else tab
                        }
                    }
                    _commandInput.value = ""
                    _ctrlActive.value = false
                } else {
                    _commandInput.value += key
                }
            }
        }
    }

    fun provisionShizukuRish() {
        viewModelScope.launch {
            val msg = repo.provisionRishBridge()
            _shizukuStatus.value = repo.checkShizukuStatus()
            val currentTab = _tabs.value.firstOrNull { it.id == _activeTabId.value }
            if (currentTab != null) {
                _tabs.value = _tabs.value.map {
                    if (it.id == currentTab.id) it.copy(lines = it.lines + msg) else it
                }
            }
            _notice.value = "Puente Shizuku rish inyectado en \$PREFIX/bin"
        }
    }

    fun installSelectedPackages(specs: List<TerminalPackageSpec>) {
        if (specs.isEmpty()) return
        val currentTab = _tabs.value.firstOrNull { it.id == _activeTabId.value } ?: return
        viewModelScope.launch {
            val logs = repo.installPackagesFromSpecs(specs)
            _installedPackages.value = repo.getInstalledPackagesList()
            _tabs.value = _tabs.value.map {
                if (it.id == currentTab.id) it.copy(lines = (it.lines + logs).takeLast(300)) else it
            }
            _notice.value = "${specs.size} módulos instalados en \$PREFIX y /nix/store"
        }
    }
}
