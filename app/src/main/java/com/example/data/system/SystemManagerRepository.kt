package com.example.data.system

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.FileProvider
import com.example.data.local.InfinityDao
import com.example.data.local.SystemAuditLogEntity
import com.example.domain.model.BatteryProfileMode
import com.example.domain.model.StandbyBucketMode
import com.example.domain.model.SystemCatalog
import com.example.domain.model.SystemPackageRecord
import com.example.domain.model.SystemShizukuInfo
import com.example.domain.model.SystemShizukuState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import rikka.shizuku.Shizuku
import java.io.ByteArrayInputStream
import java.io.File
import java.security.MessageDigest
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class ShizukuCommandOutcome(
    val executedViaShizuku: Boolean,
    val privilegeUsed: String,
    val success: Boolean,
    val output: String
)

data class ExtractedApkResult(
    val file: File,
    val uri: Uri,
    val sha256: String,
    val sizeBytes: Long,
    val isBundleApks: Boolean
)

class SystemManagerRepository(
    private val context: Context,
    private val dao: InfinityDao
) {
    fun observeAuditLogs(): Flow<List<SystemAuditLogEntity>> = dao.observeSystemAuditLogs()

    fun isRootBinaryPresent(): Boolean {
        return listOf("/system/bin/su", "/system/xbin/su", "/sbin/su", "/vendor/bin/su").any { File(it).exists() }
    }

    fun getShizukuInfo(rootEscalationEnabled: Boolean = false): SystemShizukuInfo {
        val shizukuInstalled = runCatching {
            context.packageManager.getPackageInfo("moe.shizuku.privileged.api", 0)
            true
        }.getOrDefault(false)

        val adbEnabled = runCatching {
            Settings.Global.getInt(context.contentResolver, Settings.Global.ADB_ENABLED, 0) == 1
        }.getOrDefault(false)

        val rootPresent = isRootBinaryPresent()
        val binderAlive = runCatching { Shizuku.pingBinder() }.getOrDefault(false)

        if (!binderAlive) {
            return SystemShizukuInfo(
                state = SystemShizukuState.INACTIVE,
                uid = if (rootEscalationEnabled && rootPresent) 0 else -1,
                isShizukuAppInstalled = shizukuInstalled,
                isAdbDebugActive = adbEnabled,
                isRootAvailable = rootPresent,
                isRootEscalationEnabled = rootEscalationEnabled,
                detail = when {
                    rootEscalationEnabled && rootPresent -> "Modo Root opcional (su / uid=0) habilitado."
                    shizukuInstalled -> "App Shizuku detectada · Inicia el servicio ADB en Shizuku para activar Binder."
                    else -> "Modo Estándar activo · Respaldo mediante intents nativos de Android."
                }
            )
        }

        val permissionGranted = runCatching {
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)

        val uid = runCatching { Shizuku.getUid() }.getOrDefault(2000)

        return if (permissionGranted) {
            SystemShizukuInfo(
                state = SystemShizukuState.ACTIVE,
                uid = uid,
                isShizukuAppInstalled = true,
                isAdbDebugActive = adbEnabled,
                isRootAvailable = rootPresent,
                isRootEscalationEnabled = rootEscalationEnabled,
                detail = "Binder conectado (uid=$uid)" + if (rootEscalationEnabled && rootPresent) " + Escalado Root activo" else " · Control ADB sin Root."
            )
        } else {
            SystemShizukuInfo(
                state = SystemShizukuState.NO_PERMISSION,
                uid = uid,
                isShizukuAppInstalled = true,
                isAdbDebugActive = adbEnabled,
                isRootAvailable = rootPresent,
                isRootEscalationEnabled = rootEscalationEnabled,
                detail = "Servicio Shizuku conectado · Toca 'Autorizar' para conceder permiso Binder."
            )
        }
    }

    fun requestShizukuPermission(requestCode: Int = 1001): Boolean {
        return runCatching {
            if (Shizuku.pingBinder() && Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
                Shizuku.requestPermission(requestCode)
                true
            } else {
                false
            }
        }.getOrDefault(false)
    }

    suspend fun executePrivilegedShell(
        command: String,
        rootEscalationEnabled: Boolean = false
    ): ShizukuCommandOutcome = withContext(Dispatchers.IO) {
        if (rootEscalationEnabled && isRootBinaryPresent()) {
            val rootRes = runCatching {
                val proc = ProcessBuilder("su", "-c", command).redirectErrorStream(false).start()
                val out = proc.inputStream.bufferedReader().readText().trim()
                val err = proc.errorStream.bufferedReader().readText().trim()
                val code = proc.waitFor()
                val combined = listOf(out, err).filter { it.isNotBlank() }.joinToString("\n").ifBlank {
                    if (code == 0) "OK (su exit 0)" else "Código su $code"
                }
                ShizukuCommandOutcome(true, "Root (su)", code == 0, combined)
            }.getOrNull()
            if (rootRes != null && rootRes.success) return@withContext rootRes
        }

        val info = getShizukuInfo(rootEscalationEnabled)
        if (info.state != SystemShizukuState.ACTIVE) {
            return@withContext ShizukuCommandOutcome(
                executedViaShizuku = false,
                privilegeUsed = "Estándar",
                success = false,
                output = "Shizuku inactivo o sin permiso (${info.state.badge})."
            )
        }

        runCatching {
            val method = Shizuku::class.java.getDeclaredMethod(
                "newProcess",
                Array<String>::class.java,
                Array<String>::class.java,
                String::class.java
            ).apply { isAccessible = true }
            val process = method.invoke(null, arrayOf("sh", "-c", command), null, null) as Process
            val stdout = process.inputStream.bufferedReader().readText().trim()
            val stderr = process.errorStream.bufferedReader().readText().trim()
            val exitCode = process.waitFor()
            val combined = listOf(stdout, stderr).filter { it.isNotBlank() }.joinToString("\n").ifBlank {
                if (exitCode == 0) "OK (exit 0)" else "Código de salida $exitCode"
            }
            ShizukuCommandOutcome(
                executedViaShizuku = true,
                privilegeUsed = "Shizuku",
                success = exitCode == 0,
                output = combined
            )
        }.getOrElse { err ->
            ShizukuCommandOutcome(
                executedViaShizuku = false,
                privilegeUsed = "Estándar",
                success = false,
                output = "Error al invocar Binder Shizuku: ${err.localizedMessage ?: err.javaClass.simpleName}"
            )
        }
    }

    suspend fun loadAllPackages(shizukuInfo: SystemShizukuInfo): List<SystemPackageRecord> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val baseFlags = PackageManager.MATCH_UNINSTALLED_PACKAGES or
            PackageManager.MATCH_DISABLED_COMPONENTS or
            PackageManager.GET_PERMISSIONS or
            PackageManager.GET_ACTIVITIES or
            PackageManager.GET_SERVICES or
            PackageManager.GET_RECEIVERS or
            PackageManager.GET_PROVIDERS or
            PackageManager.GET_META_DATA
        val sigFlag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            @Suppress("DEPRECATION")
            PackageManager.GET_SIGNATURES
        }
        val apexFlag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) PackageManager.MATCH_APEX else 0

        val launcherPkgs = runCatching {
            val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            pm.queryIntentActivities(launcherIntent, 0).mapNotNull { it.activityInfo?.packageName }.toSet()
        }.getOrDefault(emptySet())

        val pmPackages = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getInstalledPackages(PackageManager.PackageInfoFlags.of((baseFlags or sigFlag or apexFlag).toLong()))
            } else {
                @Suppress("DEPRECATION")
                pm.getInstalledPackages(baseFlags or sigFlag)
            }
        }.getOrElse {
            runCatching {
                @Suppress("DEPRECATION")
                pm.getInstalledPackages(PackageManager.GET_PERMISSIONS or sigFlag)
            }.getOrDefault(emptyList())
        }

        val shizukuExtraMap = mutableMapOf<String, Pair<String, String>>()
        if (shizukuInfo.state == SystemShizukuState.ACTIVE || shizukuInfo.isRootEscalationEnabled) {
            val res = executePrivilegedShell("pm list packages -f -u -i", shizukuInfo.isRootEscalationEnabled)
            if (res.success) {
                res.output.lineSequence().forEach { line ->
                    val cleaned = line.removePrefix("package:").trim()
                    val eqIdx = cleaned.lastIndexOf('=')
                    if (eqIdx > 0) {
                        val path = cleaned.substring(0, eqIdx)
                        val rest = cleaned.substring(eqIdx + 1).trim()
                        val pkg = rest.substringBefore(' ').trim()
                        val installer = rest.substringAfter("installer=", "N/D").trim()
                        if (pkg.isNotBlank()) shizukuExtraMap[pkg] = path to installer
                    }
                }
            }
        }

        val pmByName = pmPackages.associateBy { it.packageName }
        val records = mutableListOf<SystemPackageRecord>()

        pmPackages.forEach { pkgInfo ->
            val appInfo = pkgInfo.applicationInfo ?: return@forEach
            val pkg = pkgInfo.packageName
            val appName = runCatching { appInfo.loadLabel(pm).toString() }.getOrDefault(pkg)
            val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            val isUpdatedSystem = (appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
            val isStopped = (appInfo.flags and ApplicationInfo.FLAG_STOPPED) != 0
            val isSuspended = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                (appInfo.flags and ApplicationInfo.FLAG_SUSPENDED) != 0
            } else false
            val isInstalledFlag = (appInfo.flags and ApplicationInfo.FLAG_INSTALLED) != 0
            val isApex = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) pkgInfo.isApex else false
            val isOverlay = pkg.contains("overlay", ignoreCase = true) ||
                (appInfo.sourceDir?.contains("/overlay/", ignoreCase = true) == true)

            val splitPaths = appInfo.splitSourceDirs?.toList().orEmpty()
            val splitNames = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                appInfo.splitNames?.toList().orEmpty()
            } else {
                splitPaths.map { File(it).nameWithoutExtension }
            }
            val splitSizes = splitPaths.map { p -> runCatching { File(p).takeIf { it.exists() }?.length() ?: 0L }.getOrDefault(0L) }

            val basePath = appInfo.sourceDir ?: shizukuExtraMap[pkg]?.first ?: ""
            val baseSize = runCatching { File(basePath).takeIf { it.exists() }?.length() ?: 0L }.getOrDefault(0L)
            val apkBytes = baseSize + splitSizes.sum()
            val dataEstBytes = (apkBytes / 3L).coerceAtLeast(128L * 1024L)
            val cacheEstBytes = (apkBytes / 10L).coerceAtLeast(32L * 1024L)

            val nativeDir = appInfo.nativeLibraryDir ?: ""
            val nativeLibs = runCatching {
                File(nativeDir).takeIf { it.exists() && it.isDirectory }
                    ?.listFiles()
                    ?.filter { it.name.endsWith(".so") }
                    ?.map { it.name }
                    .orEmpty()
            }.getOrDefault(emptyList())
            val is64Bit = nativeDir.contains("arm64") || nativeDir.contains("x86_64") ||
                splitNames.any { it.contains("arm64") }

            val flagsList = buildList {
                if (isSystem) add("SYSTEM")
                if (isUpdatedSystem) add("UPDATED_SYS")
                if ((appInfo.flags and ApplicationInfo.FLAG_PERSISTENT) != 0) add("PERSISTENT")
                if ((appInfo.flags and ApplicationInfo.FLAG_TEST_ONLY) != 0) add("TEST_ONLY")
                if ((appInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0) add("DEBUGGABLE")
                if ((appInfo.flags and ApplicationInfo.FLAG_LARGE_HEAP) != 0) add("LARGE_HEAP")
                if (isApex) add("APEX")
                if (isOverlay) add("RRO_OVERLAY")
            }

            val installer = shizukuExtraMap[pkg]?.second ?: runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    pm.getInstallSourceInfo(pkg).installingPackageName ?: "Sistema / Local"
                } else {
                    @Suppress("DEPRECATION")
                    pm.getInstallerPackageName(pkg) ?: "Sistema / Local"
                }
            }.getOrDefault("Sistema / Local")

            val sigInfo = extractSigningDetails(pkgInfo)
            val requestedPerms = pkgInfo.requestedPermissions?.toList().orEmpty()
            val grantedPerms = buildSet {
                val flags = pkgInfo.requestedPermissionsFlags
                if (flags != null) {
                    requestedPerms.forEachIndexed { idx, perm ->
                        if (idx < flags.size && (flags[idx] and PackageInfo.REQUESTED_PERMISSION_GRANTED) != 0) {
                            add(perm)
                        }
                    }
                }
            }

            val ignoringBattery = runCatching {
                powerManager?.isIgnoringBatteryOptimizations(pkg) ?: false
            }.getOrDefault(false)

            val batteryMode = when {
                ignoringBattery -> BatteryProfileMode.UNRESTRICTED
                isStopped -> BatteryProfileMode.RESTRICTED
                else -> BatteryProfileMode.OPTIMIZED
            }

            val standbyBucket = when (batteryMode) {
                BatteryProfileMode.UNRESTRICTED -> StandbyBucketMode.ACTIVE
                BatteryProfileMode.OPTIMIZED -> StandbyBucketMode.WORKING_SET
                BatteryProfileMode.RESTRICTED -> StandbyBucketMode.RESTRICTED
            }

            val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pkgInfo.longVersionCode
            } else {
                @Suppress("DEPRECATION")
                pkgInfo.versionCode.toLong()
            }
            val minSdk = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) appInfo.minSdkVersion else 21
            val compileSdk = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) appInfo.compileSdkVersion else appInfo.targetSdkVersion
            val devProtDir = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) appInfo.deviceProtectedDataDir ?: "" else ""

            val allActs = pkgInfo.activities.orEmpty()
            val exportedActs = allActs.filter { it.exported }.map { it.name.substringAfterLast('.') }
            val metaKeys = appInfo.metaData?.keySet()?.toList().orEmpty()

            records.add(
                SystemPackageRecord(
                    appName = appName,
                    packageName = pkg,
                    uid = appInfo.uid,
                    userId = appInfo.uid / 100000,
                    versionName = pkgInfo.versionName ?: "1.0",
                    versionCode = versionCode,
                    minSdk = minSdk,
                    targetSdk = appInfo.targetSdkVersion,
                    compileSdk = compileSdk,
                    isSystem = isSystem,
                    isUpdatedSystem = isUpdatedSystem,
                    isApex = isApex,
                    isOverlay = isOverlay,
                    hasLauncherIcon = pkg in launcherPkgs,
                    isEnabled = appInfo.enabled,
                    isStopped = isStopped,
                    isSuspended = isSuspended,
                    isHidden = !appInfo.enabled && isSystem,
                    isUninstalledUser0 = !isInstalledFlag,
                    isSplitApk = splitPaths.isNotEmpty(),
                    splitNames = splitNames,
                    baseApkPath = basePath,
                    splitPaths = splitPaths,
                    splitSizesBytes = splitSizes,
                    dataDir = appInfo.dataDir ?: "/data/data/$pkg",
                    deviceProtectedDataDir = devProtDir,
                    nativeLibDir = nativeDir,
                    nativeLibs = nativeLibs,
                    is64BitNative = is64Bit,
                    systemFlagsSummary = flagsList.joinToString(", ").ifBlank { "ESTÁNDAR" },
                    apkSizeBytes = apkBytes,
                    dataSizeEstBytes = dataEstBytes,
                    cacheSizeEstBytes = cacheEstBytes,
                    totalSizeBytes = apkBytes + dataEstBytes + cacheEstBytes,
                    firstInstallTime = pkgInfo.firstInstallTime,
                    lastUpdateTime = pkgInfo.lastUpdateTime,
                    installerPackage = installer,
                    signatureScheme = sigInfo.scheme,
                    signingSha256 = sigInfo.sha256,
                    signingSha1 = sigInfo.sha1,
                    signingMd5 = sigInfo.md5,
                    signingIssuerDn = sigInfo.issuerDn,
                    activities = allActs.map { it.name.substringAfterLast('.') },
                    exportedActivities = exportedActs,
                    services = pkgInfo.services?.map { it.name.substringAfterLast('.') }.orEmpty(),
                    receivers = pkgInfo.receivers?.map { it.name.substringAfterLast('.') }.orEmpty(),
                    providers = pkgInfo.providers?.map { it.authority ?: it.name.substringAfterLast('.') }.orEmpty(),
                    metaDataKeys = metaKeys,
                    requestedPermissions = requestedPerms,
                    grantedPermissions = grantedPerms,
                    batteryMode = batteryMode,
                    standbyBucket = standbyBucket,
                    hasSpecialAccess = requestedPerms.any { p -> SystemCatalog.specialAppAccessList.any { it.permissionName == p } },
                    hasAutoStart = requestedPerms.contains("android.permission.RECEIVE_BOOT_COMPLETED"),
                    safetyLevel = SystemCatalog.classifySafety(pkg, isSystem, isApex),
                    isFromShizukuQuery = false
                )
            )
        }

        shizukuExtraMap.forEach { (pkg, pathAndInstaller) ->
            if (!pmByName.containsKey(pkg)) {
                val (apkPath, installer) = pathAndInstaller
                val isSys = apkPath.startsWith("/system") || apkPath.startsWith("/vendor") || apkPath.startsWith("/product") || apkPath.startsWith("/apex")
                records.add(
                    SystemPackageRecord(
                        appName = pkg.substringAfterLast('.'),
                        packageName = pkg,
                        uid = 1000,
                        userId = 0,
                        versionName = "Shizuku",
                        versionCode = 1L,
                        minSdk = 24,
                        targetSdk = Build.VERSION.SDK_INT,
                        compileSdk = Build.VERSION.SDK_INT,
                        isSystem = isSys,
                        isUpdatedSystem = false,
                        isApex = apkPath.startsWith("/apex"),
                        isOverlay = apkPath.contains("overlay"),
                        hasLauncherIcon = false,
                        isEnabled = true,
                        isStopped = true,
                        isSuspended = false,
                        isHidden = true,
                        isUninstalledUser0 = true,
                        isSplitApk = false,
                        splitNames = emptyList(),
                        baseApkPath = apkPath,
                        splitPaths = emptyList(),
                        splitSizesBytes = emptyList(),
                        dataDir = "/data/data/$pkg",
                        deviceProtectedDataDir = "/data/user_de/0/$pkg",
                        nativeLibDir = "",
                        nativeLibs = emptyList(),
                        is64BitNative = true,
                        systemFlagsSummary = "SHIZUKU_UNINSTALLED_USER0",
                        apkSizeBytes = 0L,
                        dataSizeEstBytes = 0L,
                        cacheSizeEstBytes = 0L,
                        totalSizeBytes = 0L,
                        firstInstallTime = 0L,
                        lastUpdateTime = 0L,
                        installerPackage = installer,
                        signatureScheme = "APK Sig v2/v3",
                        signingSha256 = "Consulta vía Shizuku",
                        signingSha1 = "Consulta vía Shizuku",
                        signingMd5 = "Consulta vía Shizuku",
                        signingIssuerDn = "Sistema / Shizuku",
                        activities = emptyList(),
                        exportedActivities = emptyList(),
                        services = emptyList(),
                        receivers = emptyList(),
                        providers = emptyList(),
                        metaDataKeys = emptyList(),
                        requestedPermissions = emptyList(),
                        grantedPermissions = emptySet(),
                        batteryMode = BatteryProfileMode.OPTIMIZED,
                        standbyBucket = StandbyBucketMode.WORKING_SET,
                        hasSpecialAccess = false,
                        hasAutoStart = false,
                        safetyLevel = SystemCatalog.classifySafety(pkg, isSys, apkPath.startsWith("/apex")),
                        isFromShizukuQuery = true
                    )
                )
            }
        }

        records.sortedBy { it.appName.lowercase() }
    }

    suspend fun extractPackageApkOrBundle(
        record: SystemPackageRecord,
        asApksBundle: Boolean
    ): Result<ExtractedApkResult> = withContext(Dispatchers.IO) {
        try {
            val outDir = File(context.filesDir, "system_apks").apply { mkdirs() }
            val safeApp = record.appName.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "App" }
            val safeVer = record.versionName.replace(Regex("[^A-Za-z0-9._-]"), "_")
            val baseSrc = File(record.baseApkPath)
            if (!baseSrc.exists() || !baseSrc.canRead()) {
                return@withContext Result.failure(
                    IllegalStateException("Ruta APK inaccesible por sandbox (${record.baseApkPath}).")
                )
            }

            val outFile: File
            if (asApksBundle && record.splitPaths.isNotEmpty()) {
                outFile = File(outDir, "${safeApp}_v${safeVer}_${record.versionCode}_${record.packageName}.apks")
                ZipOutputStream(outFile.outputStream()).use { zos ->
                    fun addFile(file: File, entryName: String) {
                        if (file.exists() && file.canRead()) {
                            zos.putNextEntry(ZipEntry(entryName))
                            file.inputStream().use { it.copyTo(zos) }
                            zos.closeEntry()
                        }
                    }
                    addFile(baseSrc, "base.apk")
                    record.splitPaths.forEach { splitPath ->
                        val f = File(splitPath)
                        addFile(f, f.name)
                    }
                }
            } else {
                outFile = File(outDir, "${safeApp}_v${safeVer}_${record.versionCode}_${record.packageName}.apk")
                baseSrc.copyTo(outFile, overwrite = true)
            }

            val sha256 = computeFileSha256(outFile)
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
            Result.success(
                ExtractedApkResult(
                    file = outFile,
                    uri = uri,
                    sha256 = sha256,
                    sizeBytes = outFile.length(),
                    isBundleApks = asApksBundle && record.splitPaths.isNotEmpty()
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun recordAudit(
        folioCode: String,
        actionType: String,
        packageName: String,
        appName: String,
        privilegeMode: String,
        commandExecuted: String,
        sha256: String = "",
        resultStatus: String,
        details: String
    ) = withContext(Dispatchers.IO) {
        dao.insertSystemAuditLog(
            SystemAuditLogEntity(
                id = UUID.randomUUID().toString(),
                folioCode = folioCode,
                actionType = actionType,
                packageName = packageName,
                appName = appName,
                privilegeMode = privilegeMode,
                commandExecuted = commandExecuted,
                sha256 = sha256,
                resultStatus = resultStatus,
                details = details,
                createdAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun clearAuditLogs() = withContext(Dispatchers.IO) {
        dao.clearSystemAuditLogs()
    }

    suspend fun exportConfigBackup(
        destUri: Uri,
        packages: List<SystemPackageRecord>,
        logs: List<SystemAuditLogEntity>,
        asJson: Boolean
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val disabledPkgs = packages.filter { !it.isEnabled || it.isUninstalledUser0 || it.isSuspended }
            val text = if (asJson) {
                val arrDisabled = JSONArray().apply {
                    disabledPkgs.forEach {
                        put(JSONObject().apply {
                            put("packageName", it.packageName)
                            put("appName", it.appName)
                            put("disabled", !it.isEnabled)
                            put("suspended", it.isSuspended)
                            put("uninstalledUser0", it.isUninstalledUser0)
                        })
                    }
                }
                val arrLogs = JSONArray().apply {
                    logs.take(100).forEach {
                        put(JSONObject().apply {
                            put("folio", it.folioCode)
                            put("action", it.actionType)
                            put("packageName", it.packageName)
                            put("command", it.commandExecuted)
                            put("status", it.resultStatus)
                        })
                    }
                }
                JSONObject().apply {
                    put("app", "Infinity AOS - Módulo Sistema")
                    put("exportedAt", System.currentTimeMillis())
                    put("disabledPackages", arrDisabled)
                    put("auditLogs", arrLogs)
                }.toString(2)
            } else {
                buildString {
                    appendLine("# Infinity AOS - Lista de paquetes deshabilitados/restaurables")
                    disabledPkgs.forEach {
                        val mode = when {
                            it.isUninstalledUser0 -> "uninstall_user0"
                            it.isSuspended -> "suspend"
                            else -> "disable"
                        }
                        appendLine("${it.packageName}|${it.appName}|$mode")
                    }
                }
            }
            context.contentResolver.openOutputStream(destUri)?.use {
                it.write(text.toByteArray(Charsets.UTF_8))
            } ?: return@withContext Result.failure(IllegalStateException("No se pudo escribir respaldo"))
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun parseImportedPackageList(srcUri: Uri): Result<List<String>> = withContext(Dispatchers.IO) {
        try {
            val raw = context.contentResolver.openInputStream(srcUri)?.bufferedReader()?.use { it.readText() }
                ?: return@withContext Result.failure(IllegalStateException("Archivo vacío"))
            val pkgs = mutableListOf<String>()
            if (raw.trimStart().startsWith("{")) {
                val root = JSONObject(raw)
                val arr = root.optJSONArray("disabledPackages")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val p = arr.optJSONObject(i)?.optString("packageName").orEmpty()
                        if (p.isNotBlank()) pkgs.add(p)
                    }
                }
            } else {
                raw.lineSequence().forEach { line ->
                    val clean = line.trim()
                    if (clean.isNotBlank() && !clean.startsWith("#")) {
                        pkgs.add(clean.substringBefore('|').trim())
                    }
                }
            }
            Result.success(pkgs.distinct())
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun launchSystemAppDetailsIntent(packageName: String) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:$packageName")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun launchStandardUninstallIntent(packageName: String) {
        val intent = Intent(Intent.ACTION_DELETE).apply {
            data = Uri.parse("package:$packageName")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun launchSpecialAccessSettingsIntent(specId: String, packageName: String) {
        val action = when (specId) {
            "overlay" -> Settings.ACTION_MANAGE_OVERLAY_PERMISSION
            "write_settings" -> Settings.ACTION_MANAGE_WRITE_SETTINGS
            "install_unknown" -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES else Settings.ACTION_SECURITY_SETTINGS
            "notif_listener" -> Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS
            "usage_stats" -> Settings.ACTION_USAGE_ACCESS_SETTINGS
            "all_files" -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION else Settings.ACTION_APPLICATION_DETAILS_SETTINGS
            "exact_alarm" -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM else Settings.ACTION_APPLICATION_DETAILS_SETTINGS
            "dnd_access" -> Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS
            "accessibility" -> Settings.ACTION_ACCESSIBILITY_SETTINGS
            else -> Settings.ACTION_SECURITY_SETTINGS
        }
        val withPackageData = setOf("overlay", "write_settings", "install_unknown", "all_files", "exact_alarm")
        val intent = Intent(action).apply {
            if (specId in withPackageData) data = Uri.parse("package:$packageName")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }.onFailure { launchSystemAppDetailsIntent(packageName) }
    }

    fun launchBatterySettingsIntent() {
        val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun launchShizukuApp() {
        val intent = context.packageManager.getLaunchIntentForPackage("moe.shizuku.privileged.api")?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (intent != null) {
            runCatching { context.startActivity(intent) }
        } else {
            val web = Intent(Intent.ACTION_VIEW, Uri.parse("https://shizuku.rikka.app/")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(web) }
        }
    }

    private data class SigDigestInfo(
        val scheme: String,
        val sha256: String,
        val sha1: String,
        val md5: String,
        val issuerDn: String
    )

    private fun extractSigningDetails(pkgInfo: PackageInfo): SigDigestInfo {
        return runCatching {
            val sigBytes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pkgInfo.signingInfo?.apkContentsSigners?.firstOrNull()?.toByteArray()
            } else {
                @Suppress("DEPRECATION")
                pkgInfo.signatures?.firstOrNull()?.toByteArray()
            } ?: return@runCatching SigDigestInfo("N/D", "N/D", "N/D", "N/D", "N/D")

            val sha256 = MessageDigest.getInstance("SHA-256").digest(sigBytes).joinToString(":") { "%02X".format(it) }
            val sha1 = MessageDigest.getInstance("SHA-1").digest(sigBytes).joinToString(":") { "%02X".format(it) }
            val md5 = MessageDigest.getInstance("MD5").digest(sigBytes).joinToString(":") { "%02X".format(it) }
            val cert = runCatching {
                CertificateFactory.getInstance("X.509").generateCertificate(ByteArrayInputStream(sigBytes)) as? X509Certificate
            }.getOrNull()
            val issuer = cert?.subjectX500Principal?.name ?: "Certificado APK"
            val scheme = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) "APK Sig v2 / v3 / v4" else "APK Sig v1 / v2"
            SigDigestInfo(scheme, sha256, sha1, md5, issuer)
        }.getOrDefault(SigDigestInfo("N/D", "N/D", "N/D", "N/D", "N/D"))
    }

    private fun computeFileSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(8192)
            var read: Int
            while (input.read(buf).also { read = it } != -1) {
                digest.update(buf, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
