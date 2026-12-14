package com.example.ui

import android.app.Application
import android.content.pm.PackageManager
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.InfinityDatabase
import com.example.data.local.SystemAuditLogEntity
import com.example.data.system.SystemManagerRepository
import com.example.domain.model.BatteryProfileMode
import com.example.domain.model.StandbyBucketMode
import com.example.domain.model.SystemAppCategoryFilter
import com.example.domain.model.SystemAppPrivilegeFilter
import com.example.domain.model.SystemAppSafetyLevel
import com.example.domain.model.SystemAppStatusFilter
import com.example.domain.model.SystemPackageRecord
import com.example.domain.model.SystemSharePayload
import com.example.domain.model.SystemShizukuInfo
import com.example.domain.model.SystemShizukuState
import com.example.domain.model.SystemSortOption
import com.example.domain.model.SystemTab
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import rikka.shizuku.Shizuku

class SystemViewModel @JvmOverloads constructor(
    application: Application
) : AndroidViewModel(application) {

    private val db = InfinityDatabase.getInstance(application)
    private val repo = SystemManagerRepository(application, db.infinityDao())

    private val _rootEscalationEnabled = MutableStateFlow(false)
    val rootEscalationEnabled: StateFlow<Boolean> = _rootEscalationEnabled.asStateFlow()

    private val _shizukuInfo = MutableStateFlow(repo.getShizukuInfo(false))
    val shizukuInfo: StateFlow<SystemShizukuInfo> = _shizukuInfo.asStateFlow()

    private val _selectedTab = MutableStateFlow(SystemTab.CATALOGO)
    val selectedTab: StateFlow<SystemTab> = _selectedTab.asStateFlow()

    private val _allPackages = MutableStateFlow<List<SystemPackageRecord>>(emptyList())

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _categoryFilter = MutableStateFlow(SystemAppCategoryFilter.ALL)
    val categoryFilter: StateFlow<SystemAppCategoryFilter> = _categoryFilter.asStateFlow()

    private val _statusFilter = MutableStateFlow(SystemAppStatusFilter.ALL)
    val statusFilter: StateFlow<SystemAppStatusFilter> = _statusFilter.asStateFlow()

    private val _privilegeFilter = MutableStateFlow(SystemAppPrivilegeFilter.ALL)
    val privilegeFilter: StateFlow<SystemAppPrivilegeFilter> = _privilegeFilter.asStateFlow()

    private val _sortOption = MutableStateFlow(SystemSortOption.NAME_ASC)
    val sortOption: StateFlow<SystemSortOption> = _sortOption.asStateFlow()

    private val _highDrainOnly = MutableStateFlow(false)
    val highDrainOnly: StateFlow<Boolean> = _highDrainOnly.asStateFlow()

    private val _batchMode = MutableStateFlow(false)
    val batchMode: StateFlow<Boolean> = _batchMode.asStateFlow()

    private val _selectedBatchPackages = MutableStateFlow<Set<String>>(emptySet())
    val selectedBatchPackages: StateFlow<Set<String>> = _selectedBatchPackages.asStateFlow()

    private val _inspectedPackageName = MutableStateFlow<String?>(null)
    private val _targetPermissionsPkg = MutableStateFlow<String?>(null)

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _notice = MutableStateFlow<String?>(null)
    val notice: StateFlow<String?> = _notice.asStateFlow()

    private val _sharePayload = MutableStateFlow<SystemSharePayload?>(null)
    val sharePayload: StateFlow<SystemSharePayload?> = _sharePayload.asStateFlow()

    val auditLogs: StateFlow<List<SystemAuditLogEntity>> = repo.observeAuditLogs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val filteredPackages: StateFlow<List<SystemPackageRecord>> = combine(
        _allPackages,
        _searchQuery,
        _categoryFilter,
        _statusFilter,
        _privilegeFilter,
        _sortOption
    ) { arr ->
        @Suppress("UNCHECKED_CAST")
        val list = arr[0] as List<SystemPackageRecord>
        val query = (arr[1] as String).trim()
        val cat = arr[2] as SystemAppCategoryFilter
        val status = arr[3] as SystemAppStatusFilter
        val priv = arr[4] as SystemAppPrivilegeFilter
        val sort = arr[5] as SystemSortOption

        val filtered = list.filter { pkg ->
            val matchesQuery = query.isEmpty() ||
                pkg.appName.contains(query, ignoreCase = true) ||
                pkg.packageName.contains(query, ignoreCase = true) ||
                pkg.uid.toString().contains(query) ||
                pkg.installerPackage.contains(query, ignoreCase = true) ||
                pkg.requestedPermissions.any { it.contains(query, ignoreCase = true) }

            val matchesCat = when (cat) {
                SystemAppCategoryFilter.ALL -> true
                SystemAppCategoryFilter.SYSTEM -> pkg.isSystem
                SystemAppCategoryFilter.SYSTEM_SAFE -> pkg.isSystem && pkg.safetyLevel == SystemAppSafetyLevel.SAFE_TO_DISABLE
                SystemAppCategoryFilter.SYSTEM_UPDATED -> pkg.isUpdatedSystem
                SystemAppCategoryFilter.APEX_OVERLAY -> pkg.isApex || pkg.isOverlay
                SystemAppCategoryFilter.HIDDEN_NO_ICON -> !pkg.hasLauncherIcon
                SystemAppCategoryFilter.USER -> !pkg.isSystem
                SystemAppCategoryFilter.SPLIT_APKS -> pkg.isSplitApk
            }

            val matchesStatus = when (status) {
                SystemAppStatusFilter.ALL -> true
                SystemAppStatusFilter.ACTIVE -> pkg.isEnabled && !pkg.isStopped && !pkg.isUninstalledUser0 && !pkg.isSuspended
                SystemAppStatusFilter.STOPPED -> pkg.isStopped
                SystemAppStatusFilter.DISABLED -> !pkg.isEnabled
                SystemAppStatusFilter.SUSPENDED -> pkg.isSuspended
                SystemAppStatusFilter.HIDDEN -> pkg.isHidden
                SystemAppStatusFilter.UNINSTALLED_USER0 -> pkg.isUninstalledUser0
            }

            val matchesPriv = when (priv) {
                SystemAppPrivilegeFilter.ALL -> true
                SystemAppPrivilegeFilter.SPECIAL_ACCESS -> pkg.hasSpecialAccess
                SystemAppPrivilegeFilter.BATTERY_UNRESTRICTED -> pkg.batteryMode == BatteryProfileMode.UNRESTRICTED
                SystemAppPrivilegeFilter.AUTO_START -> pkg.hasAutoStart
                SystemAppPrivilegeFilter.NATIVE_64 -> pkg.is64BitNative
                SystemAppPrivilegeFilter.NATIVE_32 -> !pkg.is64BitNative
            }

            matchesQuery && matchesCat && matchesStatus && matchesPriv
        }

        when (sort) {
            SystemSortOption.NAME_ASC -> filtered.sortedBy { it.appName.lowercase() }
            SystemSortOption.PKG_ASC -> filtered.sortedBy { it.packageName.lowercase() }
            SystemSortOption.SIZE_DESC -> filtered.sortedByDescending { it.totalSizeBytes }
            SystemSortOption.APK_SIZE_DESC -> filtered.sortedByDescending { it.apkSizeBytes }
            SystemSortOption.INSTALL_DATE_DESC -> filtered.sortedByDescending { it.firstInstallTime }
            SystemSortOption.UPDATE_DATE_DESC -> filtered.sortedByDescending { it.lastUpdateTime }
            SystemSortOption.TARGET_SDK_DESC -> filtered.sortedByDescending { it.targetSdk }
            SystemSortOption.UID_ASC -> filtered.sortedBy { it.uid }
            SystemSortOption.RAM_IMPACT_DESC -> filtered.sortedByDescending {
                (if (it.batteryMode == BatteryProfileMode.UNRESTRICTED) 3 else 0) +
                    (if (it.hasAutoStart) 2 else 0) +
                    (if (!it.isStopped) 2 else 0)
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val inspectedPackage: StateFlow<SystemPackageRecord?> = combine(_allPackages, _inspectedPackageName) { list, name ->
        if (name == null) null else list.firstOrNull { it.packageName == name }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val targetPermissionsPackage: StateFlow<SystemPackageRecord?> = combine(_allPackages, _targetPermissionsPkg) { list, name ->
        if (name != null) list.firstOrNull { it.packageName == name }
        else list.firstOrNull { !it.isSystem } ?: list.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val allPackagesSnapshot: StateFlow<List<SystemPackageRecord>> = _allPackages.asStateFlow()

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener { refreshShizukuAndPackages() }
    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        _shizukuInfo.value = repo.getShizukuInfo(_rootEscalationEnabled.value)
    }
    private val permissionListener = Shizuku.OnRequestPermissionResultListener { _, grantResult ->
        _shizukuInfo.value = repo.getShizukuInfo(_rootEscalationEnabled.value)
        if (grantResult == PackageManager.PERMISSION_GRANTED) {
            _notice.value = "Permiso Shizuku concedido (uid=${_shizukuInfo.value.uid})."
            refreshPackagesOnly()
        } else {
            _notice.value = "Permiso Shizuku denegado por el usuario."
        }
    }

    init {
        runCatching {
            Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
            Shizuku.addBinderDeadListener(binderDeadListener)
            Shizuku.addRequestPermissionResultListener(permissionListener)
        }
        refreshShizukuAndPackages()
    }

    override fun onCleared() {
        super.onCleared()
        runCatching {
            Shizuku.removeBinderReceivedListener(binderReceivedListener)
            Shizuku.removeBinderDeadListener(binderDeadListener)
            Shizuku.removeRequestPermissionResultListener(permissionListener)
        }
    }

    fun selectTab(tab: SystemTab) { _selectedTab.value = tab }
    fun updateSearchQuery(q: String) { _searchQuery.value = q }
    fun setCategoryFilter(f: SystemAppCategoryFilter) { _categoryFilter.value = f }
    fun setStatusFilter(f: SystemAppStatusFilter) { _statusFilter.value = f }
    fun setPrivilegeFilter(f: SystemAppPrivilegeFilter) { _privilegeFilter.value = f }
    fun setSortOption(s: SystemSortOption) { _sortOption.value = s }
    fun toggleHighDrainOnly() { _highDrainOnly.value = !_highDrainOnly.value }

    fun toggleRootEscalation() {
        val next = !_rootEscalationEnabled.value
        _rootEscalationEnabled.value = next
        _shizukuInfo.value = repo.getShizukuInfo(next)
        _notice.value = if (next && !_shizukuInfo.value.isRootAvailable) {
            "Binario su no detectado en el dispositivo; usando Shizuku/Estándar."
        } else if (next) {
            "Escalado Root opcional habilitado (su)."
        } else {
            "Escalado Root desactivado."
        }
    }

    fun toggleBatchMode() {
        val next = !_batchMode.value
        _batchMode.value = next
        if (!next) _selectedBatchPackages.value = emptySet()
    }

    fun toggleBatchPackageSelection(packageName: String) {
        val cur = _selectedBatchPackages.value.toMutableSet()
        if (!cur.add(packageName)) cur.remove(packageName)
        _selectedBatchPackages.value = cur
    }

    fun selectBatchPreset(preset: String) {
        _batchMode.value = true
        val picks = when (preset) {
            "SAFE_BLOAT" -> _allPackages.value.filter { it.isSystem && it.safetyLevel == SystemAppSafetyLevel.SAFE_TO_DISABLE }.map { it.packageName }.toSet()
            "STOPPABLE" -> _allPackages.value.filter { !it.isStopped && it.safetyLevel != SystemAppSafetyLevel.CRITICAL_SYSTEM }.map { it.packageName }.toSet()
            else -> emptySet()
        }
        _selectedBatchPackages.value = picks
        _notice.value = "${picks.size} paquetes seleccionados ($preset)."
    }

    fun inspectPackage(packageName: String?) {
        _inspectedPackageName.value = packageName
        if (packageName != null) _targetPermissionsPkg.value = packageName
    }

    fun selectPermissionsTargetPackage(packageName: String) { _targetPermissionsPkg.value = packageName }
    fun clearNotice() { _notice.value = null }
    fun clearSharePayload() { _sharePayload.value = null }

    fun refreshShizukuAndPackages() {
        _shizukuInfo.value = repo.getShizukuInfo(_rootEscalationEnabled.value)
        refreshPackagesOnly()
    }

    fun refreshPackagesOnly() {
        viewModelScope.launch {
            _isLoading.value = true
            val info = repo.getShizukuInfo(_rootEscalationEnabled.value)
            _shizukuInfo.value = info
            _allPackages.value = repo.loadAllPackages(info)
            _isLoading.value = false
        }
    }

    fun requestShizukuAuthorizationOrOpen() {
        val info = repo.getShizukuInfo(_rootEscalationEnabled.value)
        _shizukuInfo.value = info
        when (info.state) {
            SystemShizukuState.NO_PERMISSION -> if (!repo.requestShizukuPermission()) repo.launchShizukuApp()
            SystemShizukuState.INACTIVE -> repo.launchShizukuApp()
            SystemShizukuState.ACTIVE -> _notice.value = "Shizuku conectado y autorizado (uid=${info.uid})."
        }
    }

    private fun nextFolio(): String = "SYS-${(System.currentTimeMillis() % 9000) + 1000}"

    fun forceStopApp(pkg: SystemPackageRecord, softKillOnly: Boolean = false) {
        viewModelScope.launch {
            val cmd = if (softKillOnly) "am kill ${pkg.packageName}" else "am force-stop ${pkg.packageName}"
            val res = repo.executePrivilegedShell(cmd, _rootEscalationEnabled.value)
            if (res.executedViaShizuku && res.success) {
                repo.recordAudit(nextFolio(), if (softKillOnly) "SOFT_KILL" else "FORCE_STOP", pkg.packageName, pkg.appName, res.privilegeUsed, cmd, resultStatus = "OK", details = res.output)
                _notice.value = "${if (softKillOnly) "am kill" else "Forzado"} (${res.privilegeUsed}): ${pkg.appName}"
                refreshPackagesOnly()
            } else {
                repo.recordAudit(nextFolio(), "FORCE_STOP_FALLBACK", pkg.packageName, pkg.appName, "Estándar Intent", cmd, resultStatus = "FALLBACK", details = "Abriendo Ajustes de app.")
                repo.launchSystemAppDetailsIntent(pkg.packageName)
                _notice.value = "Abierto ajuste nativo de ${pkg.appName}."
            }
        }
    }

    fun clearPackageCacheOrData(pkg: SystemPackageRecord, dataToo: Boolean) {
        viewModelScope.launch {
            val cmd = if (dataToo) "pm clear ${pkg.packageName}" else "pm clear --cache-only ${pkg.packageName}"
            val res = repo.executePrivilegedShell(cmd, _rootEscalationEnabled.value)
            if (res.executedViaShizuku && res.success) {
                repo.recordAudit(nextFolio(), if (dataToo) "CLEAR_DATA" else "CLEAR_CACHE", pkg.packageName, pkg.appName, res.privilegeUsed, cmd, resultStatus = "OK", details = res.output)
                _notice.value = "${if (dataToo) "Datos borrados" else "Caché limpiada"}: ${pkg.appName}"
            } else {
                repo.launchSystemAppDetailsIntent(pkg.packageName)
                _notice.value = "Abierto almacenamiento de ${pkg.appName}."
            }
        }
    }

    fun trimAppCaches() {
        viewModelScope.launch {
            val cmd = "pm trim-caches 512M"
            val res = repo.executePrivilegedShell(cmd, _rootEscalationEnabled.value)
            _notice.value = if (res.executedViaShizuku && res.success) {
                repo.recordAudit(nextFolio(), "TRIM_CACHE", "global", "Sistema", res.privilegeUsed, cmd, resultStatus = "OK", details = res.output)
                "Caché recortada: ${res.output}"
            } else "Recorte global requiere Shizuku o Root activo."
        }
    }

    fun toggleDisableEnableApp(pkg: SystemPackageRecord) {
        viewModelScope.launch {
            val enableAction = !pkg.isEnabled
            val cmd = if (enableAction) "pm enable ${pkg.packageName}" else "pm disable-user --user 0 ${pkg.packageName}"
            val res = repo.executePrivilegedShell(cmd, _rootEscalationEnabled.value)
            if (res.executedViaShizuku && res.success) {
                repo.recordAudit(nextFolio(), if (enableAction) "ENABLE_PKG" else "DISABLE_PKG", pkg.packageName, pkg.appName, res.privilegeUsed, cmd, resultStatus = "OK", details = res.output)
                _notice.value = if (enableAction) "Habilitada: ${pkg.appName}" else "Congelada (User 0): ${pkg.appName}"
                refreshPackagesOnly()
            } else {
                repo.launchSystemAppDetailsIntent(pkg.packageName)
                _notice.value = "Shizuku/Root requerido para congelar; abierta ficha del sistema."
            }
        }
    }

    fun toggleSuspendApp(pkg: SystemPackageRecord) {
        viewModelScope.launch {
            val cmd = if (pkg.isSuspended) "pm unsuspend ${pkg.packageName}" else "pm suspend ${pkg.packageName}"
            val res = repo.executePrivilegedShell(cmd, _rootEscalationEnabled.value)
            if (res.executedViaShizuku && res.success) {
                repo.recordAudit(nextFolio(), if (pkg.isSuspended) "UNSUSPEND" else "SUSPEND", pkg.packageName, pkg.appName, res.privilegeUsed, cmd, resultStatus = "OK", details = res.output)
                _notice.value = "${if (pkg.isSuspended) "Reanudada" else "Suspendida"}: ${pkg.appName}"
                refreshPackagesOnly()
            } else {
                _notice.value = "pm suspend requiere Shizuku/Root activo."
            }
        }
    }

    fun toggleHideApp(pkg: SystemPackageRecord) {
        viewModelScope.launch {
            val cmd = if (pkg.isHidden) "pm unhide ${pkg.packageName}" else "pm hide ${pkg.packageName}"
            val res = repo.executePrivilegedShell(cmd, _rootEscalationEnabled.value)
            if (res.executedViaShizuku && res.success) {
                repo.recordAudit(nextFolio(), if (pkg.isHidden) "UNHIDE" else "HIDE", pkg.packageName, pkg.appName, res.privilegeUsed, cmd, resultStatus = "OK", details = res.output)
                _notice.value = "${if (pkg.isHidden) "Mostrada" else "Ocultada"}: ${pkg.appName}"
                refreshPackagesOnly()
            } else {
                _notice.value = "pm hide requiere Shizuku/Root activo."
            }
        }
    }

    fun uninstallPackage(pkg: SystemPackageRecord, keepDataUser0: Boolean, reinstallExisting: Boolean = false, revertUpdates: Boolean = false) {
        viewModelScope.launch {
            val cmd = when {
                reinstallExisting -> "cmd package install-existing ${pkg.packageName}"
                revertUpdates -> "pm uninstall-system-updates ${pkg.packageName}"
                pkg.isSystem && keepDataUser0 -> "pm uninstall -k --user 0 ${pkg.packageName}"
                pkg.isSystem -> "pm uninstall --user 0 ${pkg.packageName}"
                else -> "pm uninstall ${pkg.packageName}"
            }
            val res = repo.executePrivilegedShell(cmd, _rootEscalationEnabled.value)
            if (res.executedViaShizuku && res.success) {
                repo.recordAudit(nextFolio(), "PACKAGE_UNINSTALL_ACTION", pkg.packageName, pkg.appName, res.privilegeUsed, cmd, resultStatus = "OK", details = res.output)
                _notice.value = "Ejecutado ($cmd): ${res.output}"
                refreshPackagesOnly()
            } else if (!pkg.isSystem && !reinstallExisting) {
                repo.launchStandardUninstallIntent(pkg.packageName)
                _notice.value = "Lanzado diálogo nativo de desinstalación para ${pkg.appName}."
            } else {
                repo.launchSystemAppDetailsIntent(pkg.packageName)
                _notice.value = "Operación en apps de sistema requiere Shizuku o Root activo."
            }
        }
    }

    fun setRuntimePermission(pkg: SystemPackageRecord, permission: String, grant: Boolean) {
        viewModelScope.launch {
            val cmd = if (grant) "pm grant ${pkg.packageName} $permission" else "pm revoke ${pkg.packageName} $permission"
            val res = repo.executePrivilegedShell(cmd, _rootEscalationEnabled.value)
            if (res.executedViaShizuku && res.success) {
                repo.recordAudit(nextFolio(), "PERM_CHANGE", pkg.packageName, pkg.appName, res.privilegeUsed, cmd, resultStatus = "OK", details = if (grant) "Concedido" else "Revocado")
                _notice.value = "Permiso ${permission.substringAfterLast('.')} ${if (grant) "concedido" else "revocado"}."
                refreshPackagesOnly()
            } else {
                repo.launchSystemAppDetailsIntent(pkg.packageName)
                _notice.value = "Abierto panel de permisos nativo para ${pkg.appName}."
            }
        }
    }

    fun setAppOpMode(pkg: SystemPackageRecord, appOp: String, mode: String) {
        viewModelScope.launch {
            val cmd = "cmd appops set ${pkg.packageName} $appOp $mode"
            val res = repo.executePrivilegedShell(cmd, _rootEscalationEnabled.value)
            if (res.executedViaShizuku && res.success) {
                repo.recordAudit(nextFolio(), "APPOPS_SET", pkg.packageName, pkg.appName, res.privilegeUsed, cmd, resultStatus = "OK", details = "$appOp -> $mode")
                _notice.value = "AppOps $appOp -> $mode en ${pkg.appName}"
            } else {
                repo.launchSystemAppDetailsIntent(pkg.packageName)
                _notice.value = "AppOps directo requiere Shizuku o Root; abierto ajuste de app."
            }
        }
    }

    fun openOrToggleSpecialAccess(specId: String, appOp: String, pkg: SystemPackageRecord, allow: Boolean) {
        viewModelScope.launch {
            val mode = if (allow) "allow" else "ignore"
            val cmd = "cmd appops set ${pkg.packageName} $appOp $mode"
            val res = repo.executePrivilegedShell(cmd, _rootEscalationEnabled.value)
            if (res.executedViaShizuku && res.success) {
                repo.recordAudit(nextFolio(), "SPECIAL_ACCESS", pkg.packageName, pkg.appName, res.privilegeUsed, cmd, resultStatus = "OK", details = "$specId -> $mode")
                _notice.value = "Acceso especial $appOp ($mode) actualizado."
            } else {
                repo.launchSpecialAccessSettingsIntent(specId, pkg.packageName)
            }
        }
    }

    fun applyBatteryProfile(pkg: SystemPackageRecord, mode: BatteryProfileMode, bucket: StandbyBucketMode) {
        viewModelScope.launch {
            val whitelistCmd = if (mode == BatteryProfileMode.UNRESTRICTED) "dumpsys deviceidle whitelist +${pkg.packageName}" else "dumpsys deviceidle whitelist -${pkg.packageName}"
            val bucketCmd = "am set-standby-bucket ${pkg.packageName} ${bucket.cliName}"
            val res = repo.executePrivilegedShell("$whitelistCmd && $bucketCmd", _rootEscalationEnabled.value)
            if (res.executedViaShizuku && res.success) {
                repo.recordAudit(nextFolio(), "BATTERY_POLICY", pkg.packageName, pkg.appName, res.privilegeUsed, "$whitelistCmd && $bucketCmd", resultStatus = "OK", details = "Perfil ${mode.label} · Bucket ${bucket.cliName}")
                _allPackages.value = _allPackages.value.map {
                    if (it.packageName == pkg.packageName) it.copy(batteryMode = mode, standbyBucket = bucket) else it
                }
                _notice.value = "Batería ${mode.label} + Bucket ${bucket.cliName} aplicado."
            } else {
                repo.launchBatterySettingsIntent()
                _notice.value = "Abierta configuración de batería de Android para ${pkg.appName}."
            }
        }
    }

    fun extractAndShareApk(pkg: SystemPackageRecord, asApksBundle: Boolean, triggerShare: Boolean) {
        viewModelScope.launch {
            val res = repo.extractPackageApkOrBundle(pkg, asApksBundle)
            res.onSuccess { extracted ->
                repo.recordAudit(
                    nextFolio(),
                    if (extracted.isBundleApks) "EXPORT_APKS" else "EXPORT_APK",
                    pkg.packageName,
                    pkg.appName,
                    "FileProvider Local",
                    extracted.file.name,
                    sha256 = extracted.sha256,
                    resultStatus = "OK",
                    details = "${extracted.sizeBytes / 1024} KB · SHA-256 verificado"
                )
                if (triggerShare) {
                    _sharePayload.value = SystemSharePayload(
                        uris = listOf(extracted.uri),
                        mimeType = if (extracted.isBundleApks) "application/zip" else "application/vnd.android.package-archive",
                        title = "Compartir ${pkg.appName}",
                        sha256 = extracted.sha256
                    )
                }
                _notice.value = "Extraído en system_apks/: ${extracted.file.name} (SHA-256: ${extracted.sha256.take(12)}…)"
            }.onFailure { err ->
                _notice.value = err.localizedMessage ?: "Error al extraer APK"
            }
        }
    }

    fun runBatchAction(action: String) {
        val selectedNames = _selectedBatchPackages.value
        val targets = _allPackages.value.filter { it.packageName in selectedNames }
        if (targets.isEmpty()) return

        viewModelScope.launch {
            when (action) {
                "FORCE_STOP" -> {
                    val res = repo.executePrivilegedShell(targets.joinToString(" && ") { "am force-stop ${it.packageName}" }, _rootEscalationEnabled.value)
                    _notice.value = if (res.success) "Detenidas ${targets.size} apps (${res.privilegeUsed})." else "Requiere Shizuku o Root activo."
                }
                "DISABLE" -> {
                    val safe = targets.filter { it.safetyLevel != SystemAppSafetyLevel.CRITICAL_SYSTEM }
                    val cmds = safe.joinToString(" && ") { "pm disable-user --user 0 ${it.packageName}" }
                    val res = if (cmds.isNotBlank()) repo.executePrivilegedShell(cmds, _rootEscalationEnabled.value) else null
                    _notice.value = if (res?.success == true) "Deshabilitadas ${safe.size} apps (críticas protegidas)." else "Requiere Shizuku o Root activo."
                }
                "ENABLE" -> {
                    val res = repo.executePrivilegedShell(targets.joinToString(" && ") { "pm enable ${it.packageName}" }, _rootEscalationEnabled.value)
                    _notice.value = if (res.success) "Habilitadas ${targets.size} apps." else "Requiere Shizuku o Root activo."
                }
                "BATTERY_RESTRICT" -> {
                    val cmds = targets.joinToString(" && ") { "dumpsys deviceidle whitelist -${it.packageName} && am set-standby-bucket ${it.packageName} restricted" }
                    val res = repo.executePrivilegedShell(cmds, _rootEscalationEnabled.value)
                    _notice.value = if (res.success) "Perfil Restringida aplicado a ${targets.size} apps." else "Requiere Shizuku o Root activo."
                }
                "UNINSTALL" -> {
                    val safe = targets.filter { it.safetyLevel != SystemAppSafetyLevel.CRITICAL_SYSTEM }
                    val cmds = safe.joinToString(" && ") { if (it.isSystem) "pm uninstall -k --user 0 ${it.packageName}" else "pm uninstall ${it.packageName}" }
                    val res = if (cmds.isNotBlank()) repo.executePrivilegedShell(cmds, _rootEscalationEnabled.value) else null
                    _notice.value = if (res?.success == true) "Desinstaladas ${safe.size} apps." else "Requiere Shizuku o Root activo."
                }
                "EXTRACT_APK" -> {
                    val uris = mutableListOf<Uri>()
                    targets.forEach { pkg -> repo.extractPackageApkOrBundle(pkg, pkg.isSplitApk).onSuccess { uris.add(it.uri) } }
                    if (uris.isNotEmpty()) {
                        _sharePayload.value = SystemSharePayload(uris, "application/vnd.android.package-archive", "Compartir ${uris.size} APKs", "Lote (${uris.size})")
                        _notice.value = "${uris.size} APKs extraídos en system_apks/."
                    }
                }
            }
            refreshPackagesOnly()
        }
    }

    fun exportBackup(uri: Uri, asJson: Boolean) {
        viewModelScope.launch {
            repo.exportConfigBackup(uri, _allPackages.value, auditLogs.value, asJson)
                .onSuccess { _notice.value = "Respaldo de Sistema exportado." }
                .onFailure { _notice.value = it.localizedMessage ?: "Error al exportar" }
        }
    }

    fun importBackupRestoreList(uri: Uri) {
        viewModelScope.launch {
            repo.parseImportedPackageList(uri).onSuccess { pkgs ->
                if (pkgs.isEmpty()) {
                    _notice.value = "Lista vacía."
                } else {
                    val cmd = pkgs.joinToString(" && ") { "pm disable-user --user 0 $it" }
                    val res = repo.executePrivilegedShell(cmd, _rootEscalationEnabled.value)
                    repo.recordAudit(nextFolio(), "IMPORT_LIST", "${pkgs.size} pkgs", "Lote JSON/TXT", if (res.success) res.privilegeUsed else "Registro", cmd.take(120), resultStatus = if (res.success) "OK" else "PENDIENTE", details = "Importados: ${pkgs.joinToString(", ").take(100)}")
                    _notice.value = if (res.success) "Aplicada lista de ${pkgs.size} paquetes." else "Lista leída (${pkgs.size} paquetes). Activa Shizuku/Root para aplicar."
                }
            }.onFailure { _notice.value = it.localizedMessage ?: "Error al importar lista" }
        }
    }

    fun clearAuditLogs() {
        viewModelScope.launch {
            repo.clearAuditLogs()
            _notice.value = "Bitácora de Sistema limpiada."
        }
    }
}
