package com.example.data.files

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import androidx.core.content.FileProvider
import com.example.domain.model.ApkArchivePreviewInfo
import com.example.domain.model.ArchiveCompressionLevel
import com.example.domain.model.ArchiveEntryItem
import com.example.domain.model.ArchiveFormatOption
import com.example.domain.model.DiskUsageEntry
import com.example.domain.model.FileBookmark
import com.example.domain.model.FileCatalog
import com.example.domain.model.FileEntryItem
import com.example.domain.model.FileHashBundle
import com.example.domain.model.FilePrivilegeTier
import com.example.domain.model.PosixPermissionsModel
import com.example.domain.model.TrashEntryItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import rikka.shizuku.Shizuku
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.security.MessageDigest
import java.util.zip.CRC32
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class FileExplorerRepository(private val context: Context) {

    private val trashDir = File(context.filesDir, "archivo_trash").apply { mkdirs() }

    fun getDefaultSandboxPath(): String = context.filesDir.absolutePath

    fun getBookmarks(): List<FileBookmark> {
        val sdcard = Environment.getExternalStorageDirectory()?.absolutePath ?: "/storage/emulated/0"
        val downloads = File(sdcard, "Download").absolutePath
        return listOf(
            FileBookmark("sandbox", "Infinity filesDir", context.filesDir.absolutePath, false),
            FileBookmark("apks", "APKs Sistema", File(context.filesDir, "system_apks").absolutePath, false),
            FileBookmark("vault", "Bóveda Taller", File(context.filesDir, "tools_vault").absolutePath, false),
            FileBookmark("studio", "Studio Workspace", File(context.filesDir, "studio_workspace").absolutePath, false),
            FileBookmark("motor", "motor_central/", File(context.filesDir, "motor_central").absolutePath, false),
            FileBookmark("sdcard", "Interno /sdcard", sdcard, false),
            FileBookmark("downloads", "Descargas", downloads, false),
            FileBookmark("android_data", "/Android/data", "$sdcard/Android/data", true),
            FileBookmark("android_obb", "/Android/obb", "$sdcard/Android/obb", true),
            FileBookmark("root_fs", "Raíz /", "/", true),
            FileBookmark("system", "/system", "/system", true),
            FileBookmark("data_tmp", "/data/local/tmp", "/data/local/tmp", true)
        )
    }

    fun detectCurrentPrivilegeTier(rootEnabled: Boolean): FilePrivilegeTier {
        if (rootEnabled && isSuAvailable()) return FilePrivilegeTier.ROOT
        val shizukuReady = runCatching {
            Shizuku.pingBinder() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)
        return if (shizukuReady) FilePrivilegeTier.SHIZUKU else FilePrivilegeTier.STANDARD
    }

    fun isSuAvailable(): Boolean {
        return listOf("/system/bin/su", "/system/xbin/su", "/sbin/su", "/vendor/bin/su").any { File(it).exists() }
    }

    suspend fun getMountSummaryForPath(path: String): String = withContext(Dispatchers.IO) {
        runCatching {
            val mounts = File("/proc/mounts").takeIf { it.canRead() }?.readLines().orEmpty()
            val best = mounts.mapNotNull { line ->
                val parts = line.split(" ")
                if (parts.size >= 4) parts[1] to parts[3] else null
            }.filter { (mp, _) -> path == mp || path.startsWith(if (mp == "/") "/" else "$mp/") }
                .maxByOrNull { it.first.length }
            val opts = best?.second.orEmpty()
            when {
                opts.startsWith("ro") || opts.contains(",ro,") -> "ro (Solo Lectura) · ${best?.first ?: "/"}"
                opts.startsWith("rw") || opts.contains(",rw,") -> "rw (Lectura/Escritura) · ${best?.first ?: "/"}"
                else -> "rw (Sandbox/Local)"
            }
        }.getOrDefault("rw (Local)")
    }

    suspend fun listDirectory(
        path: String,
        tier: FilePrivilegeTier
    ): Result<List<FileEntryItem>> = withContext(Dispatchers.IO) {
        val dir = File(path)
        val localFiles = runCatching {
            if (dir.exists() && dir.isDirectory && dir.canRead()) dir.listFiles()?.toList() else null
        }.getOrNull()

        if (localFiles != null) {
            val entries = localFiles.map { file ->
                val ext = file.extension.lowercase()
                val canonical = runCatching { file.canonicalPath }.getOrDefault(file.absolutePath)
                val isSym = canonical != file.absolutePath
                val permSym = buildString {
                    append(if (file.isDirectory) 'd' else '-')
                    append(if (file.canRead()) 'r' else '-')
                    append(if (file.canWrite()) 'w' else '-')
                    append(if (file.canExecute()) 'x' else '-')
                    append("------")
                }
                FileEntryItem(
                    name = file.name,
                    path = file.absolutePath,
                    parentPath = file.parent ?: "/",
                    isDirectory = file.isDirectory,
                    isSymlink = isSym,
                    symlinkTarget = if (isSym) canonical else "",
                    sizeBytes = if (file.isFile) file.length() else 0L,
                    lastModifiedMs = file.lastModified(),
                    permissionsSymbolic = permSym,
                    permissionsOctal = if (file.isDirectory) "0755" else if (file.canExecute()) "0755" else "0644",
                    owner = "u0_a",
                    group = "u0_a",
                    extension = ext,
                    isArchive = !file.isDirectory && ext in FileCatalog.archiveExtensions,
                    isPrivilegedListing = false
                )
            }
            return@withContext Result.success(entries)
        }

        if (tier != FilePrivilegeTier.STANDARD) {
            val shellOut = runPrivilegedShell("ls -la \"${escapePath(path)}\"", tier)
            if (shellOut.first) {
                val parsed = parseLsLaOutput(path, shellOut.second)
                return@withContext Result.success(parsed)
            }
        }

        Result.failure(
            IllegalStateException(
                "Acceso restringido a $path en modo Estándar. Vincula Shizuku, Root o usa 'Selector SAF' para almacenamiento externo."
            )
        )
    }

    private fun parseLsLaOutput(parentPath: String, output: String): List<FileEntryItem> {
        val cleanParent = if (parentPath == "/") "/" else parentPath.trimEnd('/')
        val results = mutableListOf<FileEntryItem>()
        output.lineSequence().forEach { raw ->
            val line = raw.trim()
            if (line.isEmpty() || line.startsWith("total ")) return@forEach
            val parts = line.split(Regex("\\s+"), limit = 8)
            if (parts.size < 7) return@forEach
            val perms = parts[0]
            if (perms.length < 10) return@forEach
            val owner = parts.getOrNull(2) ?: "root"
            val group = parts.getOrNull(3) ?: "root"
            val size = parts.getOrNull(4)?.toLongOrNull() ?: 0L
            val rawName = parts.last()
            val (name, symTarget) = if (rawName.contains(" -> ")) {
                rawName.substringBefore(" -> ") to rawName.substringAfter(" -> ")
            } else {
                rawName to ""
            }
            if (name == "." || name == "..") return@forEach
            val isDir = perms.startsWith("d")
            val isSym = perms.startsWith("l")
            val fullPath = if (cleanParent == "/") "/$name" else "$cleanParent/$name"
            val ext = name.substringAfterLast('.', "").lowercase()
            results.add(
                FileEntryItem(
                    name = name,
                    path = fullPath,
                    parentPath = cleanParent,
                    isDirectory = isDir,
                    isSymlink = isSym,
                    symlinkTarget = symTarget,
                    sizeBytes = size,
                    lastModifiedMs = System.currentTimeMillis(),
                    permissionsSymbolic = perms,
                    permissionsOctal = symbolicToOctal(perms),
                    owner = owner,
                    group = group,
                    extension = ext,
                    isArchive = !isDir && ext in FileCatalog.archiveExtensions,
                    isPrivilegedListing = true
                )
            )
        }
        return results
    }

    suspend fun searchRecursive(
        rootPath: String,
        query: String,
        searchInsideText: Boolean,
        tier: FilePrivilegeTier
    ): List<FileEntryItem> = withContext(Dispatchers.IO) {
        val results = mutableListOf<FileEntryItem>()
        val isWildcard = query.contains("*") || query.contains("?")
        val regex = if (isWildcard) {
            Regex(
                "^" + query.replace(".", "\\.").replace("*", ".*").replace("?", ".") + "$",
                RegexOption.IGNORE_CASE
            )
        } else null

        val root = File(rootPath)
        if (root.exists() && root.canRead()) {
            root.walkTopDown().maxDepth(6).take(2500).forEach { f ->
                if (f.absolutePath == rootPath) return@forEach
                val nameMatch = if (regex != null) regex.matches(f.name) else f.name.contains(query, ignoreCase = true)
                val textMatch = if (!nameMatch && searchInsideText && f.isFile && f.length() < 512_000L && f.extension.lowercase() in FileCatalog.textExtensions) {
                    runCatching { f.readText().contains(query, ignoreCase = true) }.getOrDefault(false)
                } else false
                if (nameMatch || textMatch) {
                    val ext = f.extension.lowercase()
                    results.add(
                        FileEntryItem(
                            name = f.name,
                            path = f.absolutePath,
                            parentPath = f.parent ?: "/",
                            isDirectory = f.isDirectory,
                            sizeBytes = if (f.isFile) f.length() else 0L,
                            lastModifiedMs = f.lastModified(),
                            extension = ext,
                            isArchive = !f.isDirectory && ext in FileCatalog.archiveExtensions
                        )
                    )
                }
            }
        } else if (tier != FilePrivilegeTier.STANDARD) {
            val out = runPrivilegedShell("find \"${escapePath(rootPath)}\" -maxdepth 4 -iname \"*$query*\" 2>/dev/null | head -n 120", tier)
            if (out.first) {
                out.second.lineSequence().filter { it.isNotBlank() }.forEach { p ->
                    val name = p.substringAfterLast('/')
                    val ext = name.substringAfterLast('.', "").lowercase()
                    results.add(
                        FileEntryItem(
                            name = name,
                            path = p,
                            parentPath = p.substringBeforeLast('/', "/"),
                            isDirectory = !name.contains('.'),
                            extension = ext,
                            isArchive = ext in FileCatalog.archiveExtensions,
                            isPrivilegedListing = true
                        )
                    )
                }
            }
        }
        results.take(300)
    }

    suspend fun createFolder(parentPath: String, name: String, tier: FilePrivilegeTier): Result<Unit> = withContext(Dispatchers.IO) {
        val target = File(parentPath, name)
        if (runCatching { target.mkdirs() }.getOrDefault(false)) return@withContext Result.success(Unit)
        if (tier != FilePrivilegeTier.STANDARD) {
            val res = runPrivilegedShell("mkdir -p \"${escapePath(target.absolutePath)}\"", tier)
            if (res.first) return@withContext Result.success(Unit)
        }
        Result.failure(IllegalStateException("No se pudo crear carpeta $name"))
    }

    suspend fun createEmptyFile(parentPath: String, name: String, initialContent: String, tier: FilePrivilegeTier): Result<Unit> = withContext(Dispatchers.IO) {
        val target = File(parentPath, name)
        val ok = runCatching {
            target.parentFile?.mkdirs()
            target.writeText(initialContent)
            true
        }.getOrDefault(false)
        if (ok) return@withContext Result.success(Unit)
        if (tier != FilePrivilegeTier.STANDARD) {
            val res = runPrivilegedShell("touch \"${escapePath(target.absolutePath)}\"", tier)
            if (res.first) return@withContext Result.success(Unit)
        }
        Result.failure(IllegalStateException("No se pudo crear archivo $name"))
    }

    suspend fun createSymlink(targetPath: String, linkPath: String, tier: FilePrivilegeTier): Result<Unit> = withContext(Dispatchers.IO) {
        val res = runPrivilegedShell("ln -sf \"${escapePath(targetPath)}\" \"${escapePath(linkPath)}\"", tier)
        if (res.first) Result.success(Unit)
        else Result.failure(IllegalStateException("Crear symlink requiere permisos Shizuku/Root o shell en ruta escribible."))
    }

    suspend fun renameEntry(path: String, newName: String, tier: FilePrivilegeTier): Result<Unit> = withContext(Dispatchers.IO) {
        val src = File(path)
        val dst = File(src.parentFile, newName)
        if (runCatching { src.renameTo(dst) }.getOrDefault(false)) return@withContext Result.success(Unit)
        if (tier != FilePrivilegeTier.STANDARD) {
            val res = runPrivilegedShell("mv \"${escapePath(path)}\" \"${escapePath(dst.absolutePath)}\"", tier)
            if (res.first) return@withContext Result.success(Unit)
        }
        Result.failure(IllegalStateException("Error al renombrar $newName"))
    }

    suspend fun copyOrMoveEntry(
        sourcePath: String,
        destDirPath: String,
        isMove: Boolean,
        tier: FilePrivilegeTier,
        autoRenameIfExists: Boolean = false
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val src = File(sourcePath)
        var dst = File(destDirPath, src.name)
        if (dst.exists() && autoRenameIfExists) {
            val base = dst.nameWithoutExtension
            val ext = if (dst.extension.isNotBlank()) ".${dst.extension}" else ""
            dst = File(destDirPath, "${base}_${System.currentTimeMillis() % 10000}$ext")
        }

        val localOk = runCatching {
            if (src.exists() && src.canRead() && File(destDirPath).canWrite()) {
                if (src.isDirectory) src.copyRecursively(dst, overwrite = true) else src.copyTo(dst, overwrite = true)
                if (isMove) src.deleteRecursively()
                true
            } else false
        }.getOrDefault(false)

        if (localOk) return@withContext Result.success(Unit)

        if (tier != FilePrivilegeTier.STANDARD) {
            val cmd = if (isMove) {
                "mv \"${escapePath(sourcePath)}\" \"${escapePath(dst.absolutePath)}\""
            } else {
                "cp -r \"${escapePath(sourcePath)}\" \"${escapePath(dst.absolutePath)}\""
            }
            val res = runPrivilegedShell(cmd, tier)
            if (res.first) return@withContext Result.success(Unit)
        }
        Result.failure(IllegalStateException("Sin permisos para ${if (isMove) "mover" else "copiar"} ${src.name}"))
    }

    suspend fun deleteOrMoveToTrash(
        path: String,
        moveToTrash: Boolean,
        tier: FilePrivilegeTier
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val src = File(path)
        if (moveToTrash && src.exists() && src.canRead()) {
            val id = "${System.currentTimeMillis()}_${src.name}"
            val trashPayload = File(trashDir, id)
            val metaFile = File(trashDir, "$id.meta.json")
            val copied = runCatching {
                if (src.isDirectory) src.copyRecursively(trashPayload, overwrite = true) else src.copyTo(trashPayload, overwrite = true)
                metaFile.writeText(
                    JSONObject().apply {
                        put("originalPath", src.absolutePath)
                        put("sizeBytes", if (src.isFile) src.length() else 0L)
                        put("deletedAtMs", System.currentTimeMillis())
                    }.toString()
                )
                src.deleteRecursively()
            }.getOrDefault(false)
            if (copied) return@withContext Result.success(Unit)
        }

        if (runCatching { src.exists() && src.deleteRecursively() }.getOrDefault(false)) {
            return@withContext Result.success(Unit)
        }
        if (tier != FilePrivilegeTier.STANDARD) {
            val res = runPrivilegedShell("rm -rf \"${escapePath(path)}\"", tier)
            if (res.first) return@withContext Result.success(Unit)
        }
        Result.failure(IllegalStateException("No se pudo eliminar $path"))
    }

    suspend fun listTrashItems(): List<TrashEntryItem> = withContext(Dispatchers.IO) {
        trashDir.listFiles()
            ?.filter { it.name.endsWith(".meta.json") }
            ?.mapNotNull { metaFile ->
                runCatching {
                    val obj = JSONObject(metaFile.readText())
                    val trashName = metaFile.name.removeSuffix(".meta.json")
                    TrashEntryItem(
                        trashName = trashName,
                        trashPath = File(trashDir, trashName).absolutePath,
                        originalPath = obj.getString("originalPath"),
                        sizeBytes = obj.optLong("sizeBytes", 0L),
                        deletedAtMs = obj.optLong("deletedAtMs", metaFile.lastModified())
                    )
                }.getOrNull()
            }
            ?.sortedByDescending { it.deletedAtMs }
            .orEmpty()
    }

    suspend fun restoreFromTrash(item: TrashEntryItem): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val src = File(item.trashPath)
            val dst = File(item.originalPath)
            dst.parentFile?.mkdirs()
            if (src.isDirectory) src.copyRecursively(dst, overwrite = true) else src.copyTo(dst, overwrite = true)
            src.deleteRecursively()
            File(trashDir, "${item.trashName}.meta.json").delete()
        }.mapCatching { }
    }

    suspend fun emptyTrash() = withContext(Dispatchers.IO) {
        trashDir.listFiles()?.forEach { it.deleteRecursively() }
    }

    suspend fun applyPosixPermissions(
        path: String,
        model: PosixPermissionsModel,
        recursive: Boolean,
        tier: FilePrivilegeTier
    ): Result<String> = withContext(Dispatchers.IO) {
        val octal = model.toOctalString()
        val recFlag = if (recursive) "-R " else ""
        val chmodCmd = "chmod $recFlag$octal \"${escapePath(path)}\""
        val chownCmd = if (model.owner.isNotBlank() && model.group.isNotBlank()) {
            " && chown $recFlag${model.owner}:${model.group} \"${escapePath(path)}\""
        } else ""
        val fullCmd = chmodCmd + chownCmd

        if (tier != FilePrivilegeTier.STANDARD) {
            val res = runPrivilegedShell(fullCmd, tier)
            if (res.first) return@withContext Result.success("Aplicado (${tier.label}): $fullCmd")
        }
        // Standard sandbox fallback for app-owned files
        val f = File(path)
        if (f.exists()) {
            f.setReadable(model.ownerRead, !model.otherRead)
            f.setWritable(model.ownerWrite, !model.otherWrite)
            f.setExecutable(model.ownerExec, !model.otherExec)
            return@withContext Result.success("Permisos locales actualizados (chmod $octal en filesDir)")
        }
        Result.failure(IllegalStateException("Cambiar permisos POSIX en rutas del sistema requiere Shizuku o Root."))
    }

    suspend fun computeAllHashes(path: String): Result<FileHashBundle> = withContext(Dispatchers.IO) {
        val f = File(path)
        if (!f.exists() || !f.isFile || !f.canRead()) {
            return@withContext Result.failure(IllegalStateException("Archivo no legible para calcular hash."))
        }
        runCatching {
            val crc = CRC32()
            val md5 = MessageDigest.getInstance("MD5")
            val sha1 = MessageDigest.getInstance("SHA-1")
            val sha256 = MessageDigest.getInstance("SHA-256")
            val sha512 = MessageDigest.getInstance("SHA-512")
            val buf = ByteArray(16384)
            BufferedInputStream(FileInputStream(f)).use { input ->
                var read: Int
                while (input.read(buf).also { read = it } != -1) {
                    crc.update(buf, 0, read)
                    md5.update(buf, 0, read)
                    sha1.update(buf, 0, read)
                    sha256.update(buf, 0, read)
                    sha512.update(buf, 0, read)
                }
            }
            fun ByteArray.toHex() = joinToString("") { "%02x".format(it) }
            FileHashBundle(
                fileName = f.name,
                filePath = f.absolutePath,
                sizeBytes = f.length(),
                crc32 = "%08x".format(crc.value),
                md5 = md5.digest().toHex(),
                sha1 = sha1.digest().toHex(),
                sha256 = sha256.digest().toHex(),
                sha512 = sha512.digest().toHex()
            )
        }
    }

    suspend fun analyzeDiskUsage(dirPath: String): List<DiskUsageEntry> = withContext(Dispatchers.IO) {
        val root = File(dirPath)
        if (!root.exists() || !root.isDirectory || !root.canRead()) return@withContext emptyList()
        val children = root.listFiles()?.toList().orEmpty()
        val sizes = children.map { child ->
            val bytes = if (child.isFile) child.length() else {
                child.walkTopDown().maxDepth(4).take(1500).filter { it.isFile }.sumOf { it.length() }
            }
            child to bytes
        }.sortedByDescending { it.second }
        val total = sizes.sumOf { it.second }.coerceAtLeast(1L)
        sizes.take(40).map { (f, bytes) ->
            DiskUsageEntry(
                name = f.name,
                path = f.absolutePath,
                isDirectory = f.isDirectory,
                sizeBytes = bytes,
                percentOfParent = (bytes.toFloat() / total.toFloat()).coerceIn(0f, 1f)
            )
        }
    }

    suspend fun inspectArchiveEntries(archivePath: String): Result<Pair<List<ArchiveEntryItem>, String>> = withContext(Dispatchers.IO) {
        val f = File(archivePath)
        val ext = f.extension.lowercase()
        val lowerName = f.name.lowercase()
        if (!f.exists() || !f.canRead()) {
            return@withContext Result.failure(IllegalStateException("Contenedor no accesible directamente."))
        }

        if (ext in setOf("zip", "apk", "apks", "xapk", "aab", "jar")) {
            return@withContext runCatching {
                ZipFile(f).use { zip ->
                    val list = zip.entries().asSequence().take(800).map { e ->
                        ArchiveEntryItem(
                            entryPath = e.name,
                            name = e.name.trimEnd('/').substringAfterLast('/'),
                            isDirectory = e.isDirectory,
                            uncompressedSize = e.size.coerceAtLeast(0L),
                            compressedSize = e.compressedSize.coerceAtLeast(0L),
                            crcHex = "%08x".format(e.crc.coerceAtLeast(0L))
                        )
                    }.toList()
                    list to "ZIP/APK nativo · ${list.size} entradas listadas"
                }
            }
        }

        if (ext == "tar" || lowerName.endsWith(".tar.gz") || ext == "tgz" || ext == "gz") {
            return@withContext runCatching {
                val rawStream = FileInputStream(f)
                val tarStream = if (ext == "gz" || ext == "tgz" || lowerName.endsWith(".tar.gz")) {
                    GZIPInputStream(BufferedInputStream(rawStream))
                } else {
                    BufferedInputStream(rawStream)
                }
                val entries = readTarHeaders(tarStream)
                tarStream.close()
                entries to "TAR/GZIP POSIX · ${entries.size} entradas"
            }
        }

        // Check device CLI tools (tar / unzip / 7z) if present or report header inspection
        val headerHex = readHexLines(f, 0L, 64)
        Result.success(
            emptyList<ArchiveEntryItem>() to "Formato .$ext (${f.length() / 1024} KB). Cabecera inspeccionada (${headerHex.firstOrNull().orEmpty()})."
        )
    }

    suspend fun extractArchiveSelective(
        archivePath: String,
        destDirPath: String,
        selectedEntryPaths: Set<String>? = null
    ): Result<Int> = withContext(Dispatchers.IO) {
        val f = File(archivePath)
        val ext = f.extension.lowercase()
        val lower = f.name.lowercase()
        val destDir = File(destDirPath).apply { mkdirs() }

        if (ext in setOf("zip", "apk", "apks", "xapk", "aab", "jar")) {
            return@withContext runCatching {
                var count = 0
                ZipInputStream(BufferedInputStream(FileInputStream(f))).use { zis ->
                    var entry = zis.nextEntry
                    while (entry != null) {
                        val include = selectedEntryPaths == null || selectedEntryPaths.isEmpty() ||
                            selectedEntryPaths.any { entry!!.name == it || entry!!.name.startsWith("$it/") }
                        if (include) {
                            val outFile = File(destDir, entry.name).canonicalFile
                            if (outFile.path.startsWith(destDir.canonicalPath)) {
                                if (entry.isDirectory) {
                                    outFile.mkdirs()
                                } else {
                                    outFile.parentFile?.mkdirs()
                                    FileOutputStream(outFile).use { fos -> zis.copyTo(fos) }
                                    count++
                                }
                            }
                        }
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }
                count
            }
        }

        if (ext == "tar" || lower.endsWith(".tar.gz") || ext == "tgz") {
            return@withContext runCatching {
                val baseIn = FileInputStream(f)
                val stream = if (lower.endsWith(".tar.gz") || ext == "tgz") GZIPInputStream(BufferedInputStream(baseIn)) else BufferedInputStream(baseIn)
                var count = 0
                stream.use { input ->
                    val header = ByteArray(512)
                    while (true) {
                        val read = readExact(input, header)
                        if (read < 512 || header.all { it == 0.toByte() }) break
                        val name = String(header, 0, 100).trim('\u0000', ' ')
                        val sizeStr = String(header, 124, 12).trim('\u0000', ' ')
                        val size = sizeStr.toLongOrNull(8) ?: 0L
                        val typeFlag = header[156].toInt().toChar()
                        val include = selectedEntryPaths == null || selectedEntryPaths.isEmpty() || selectedEntryPaths.contains(name)
                        val outFile = File(destDir, name).canonicalFile
                        if (typeFlag == '5') {
                            if (include && outFile.path.startsWith(destDir.canonicalPath)) outFile.mkdirs()
                        } else if (size >= 0) {
                            if (include && outFile.path.startsWith(destDir.canonicalPath)) {
                                outFile.parentFile?.mkdirs()
                                FileOutputStream(outFile).use { fos -> copyFixedBytes(input, fos, size) }
                                count++
                            } else {
                                skipFixedBytes(input, size)
                            }
                            val pad = (512 - (size % 512)) % 512
                            if (pad > 0) skipFixedBytes(input, pad)
                        }
                    }
                }
                count
            }
        }

        Result.failure(IllegalStateException("Extracción nativa integrada disponible para .zip/.apk/.apks/.tar/.tar.gz."))
    }

    suspend fun createArchive(
        sourcePaths: List<String>,
        destDirPath: String,
        archiveName: String,
        format: ArchiveFormatOption,
        level: ArchiveCompressionLevel,
        splitSizeMb: Int
    ): Result<List<File>> = withContext(Dispatchers.IO) {
        if (sourcePaths.isEmpty()) return@withContext Result.failure(IllegalStateException("Selecciona archivos para comprimir."))
        runCatching {
            val destDir = File(destDirPath).apply { mkdirs() }
            val cleanBase = archiveName.substringBeforeLast('.').ifBlank { "archivo_infinity" }
            val rawOut = File(destDir, "$cleanBase.${format.ext}")

            when (format) {
                ArchiveFormatOption.ZIP -> {
                    ZipOutputStream(BufferedOutputStream(FileOutputStream(rawOut))).use { zos ->
                        zos.setLevel(level.zipLevel)
                        sourcePaths.forEach { p ->
                            val f = File(p)
                            if (f.exists()) addFileToZip(zos, f, f.name)
                        }
                    }
                }
                ArchiveFormatOption.TAR, ArchiveFormatOption.TAR_GZ -> {
                    val baseOut = BufferedOutputStream(FileOutputStream(rawOut))
                    val out = if (format == ArchiveFormatOption.TAR_GZ) GZIPOutputStream(baseOut) else baseOut
                    out.use { stream ->
                        sourcePaths.forEach { p ->
                            val f = File(p)
                            if (f.exists()) addFileToTar(stream, f, f.name)
                        }
                        stream.write(ByteArray(1024)) // EOF two 512-byte zero blocks
                    }
                }
            }

            if (splitSizeMb > 0 && rawOut.length() > splitSizeMb.toLong() * 1024L * 1024L) {
                val chunkBytes = splitSizeMb.toLong() * 1024L * 1024L
                val parts = mutableListOf<File>()
                BufferedInputStream(FileInputStream(rawOut)).use { input ->
                    val buf = ByteArray(65536)
                    var partIdx = 1
                    var remainingInPart = chunkBytes
                    var currentPart = File(destDir, "${rawOut.name}.%03d".format(partIdx))
                    var partOut = BufferedOutputStream(FileOutputStream(currentPart))
                    parts.add(currentPart)
                    while (true) {
                        val toRead = minOf(buf.size.toLong(), remainingInPart).toInt()
                        val r = input.read(buf, 0, toRead)
                        if (r == -1) break
                        partOut.write(buf, 0, r)
                        remainingInPart -= r
                        if (remainingInPart <= 0L) {
                            partOut.close()
                            partIdx++
                            remainingInPart = chunkBytes
                            currentPart = File(destDir, "${rawOut.name}.%03d".format(partIdx))
                            partOut = BufferedOutputStream(FileOutputStream(currentPart))
                            parts.add(currentPart)
                        }
                    }
                    partOut.close()
                }
                rawOut.delete()
                parts
            } else {
                listOf(rawOut)
            }
        }
    }

    suspend fun modifyZipArchive(
        archivePath: String,
        deleteEntries: Set<String> = emptySet(),
        addFilePath: String? = null
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val srcZip = File(archivePath)
        if (!srcZip.exists()) return@withContext Result.failure(IllegalStateException("ZIP no encontrado"))
        runCatching {
            val tmpZip = File(srcZip.parentFile, "${srcZip.name}.tmp")
            ZipInputStream(BufferedInputStream(FileInputStream(srcZip))).use { zis ->
                ZipOutputStream(BufferedOutputStream(FileOutputStream(tmpZip))).use { zos ->
                    var entry = zis.nextEntry
                    while (entry != null) {
                        if (entry.name !in deleteEntries) {
                            zos.putNextEntry(ZipEntry(entry.name))
                            zis.copyTo(zos)
                            zos.closeEntry()
                        }
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                    if (!addFilePath.isNullOrBlank()) {
                        val extra = File(addFilePath)
                        if (extra.exists() && extra.isFile) {
                            zos.putNextEntry(ZipEntry(extra.name))
                            FileInputStream(extra).use { it.copyTo(zos) }
                            zos.closeEntry()
                        }
                    }
                }
            }
            srcZip.delete()
            tmpZip.renameTo(srcZip)
            Unit
        }
    }

    suspend fun testZipIntegrity(archivePath: String): Result<String> = withContext(Dispatchers.IO) {
        val f = File(archivePath)
        runCatching {
            var count = 0
            ZipInputStream(BufferedInputStream(FileInputStream(f))).use { zis ->
                val buf = ByteArray(8192)
                var e = zis.nextEntry
                while (e != null) {
                    while (zis.read(buf) != -1) { /* verify CRC on stream read */ }
                    count++
                    zis.closeEntry()
                    e = zis.nextEntry
                }
            }
            "Integridad verificada OK: $count entradas sin errores CRC."
        }
    }

    suspend fun mergeSplitParts(firstPartPath: String): Result<File> = withContext(Dispatchers.IO) {
        val first = File(firstPartPath)
        val basePath = first.absolutePath.replace(Regex("\\.(001|z01|part1\\.rar)$", RegexOption.IGNORE_CASE), "")
        runCatching {
            val out = File("${basePath}_unido")
            BufferedOutputStream(FileOutputStream(out)).use { fos ->
                var idx = 1
                while (true) {
                    val candidate = File("$basePath.%03d".format(idx))
                    if (!candidate.exists()) break
                    FileInputStream(candidate).use { it.copyTo(fos) }
                    idx++
                }
            }
            out
        }
    }

    suspend fun readTextFile(path: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val f = File(path)
            if (!f.exists() || f.length() > 2_000_000L) {
                throw IllegalStateException("Archivo demasiado grande (>2MB) para editor de texto; usa Visor Hex.")
            }
            f.readText()
        }
    }

    suspend fun saveTextFile(path: String, content: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching { File(path).writeText(content) }
    }

    suspend fun readHexDump(path: String, offset: Long = 0L): Result<List<String>> = withContext(Dispatchers.IO) {
        val f = File(path)
        if (!f.exists() || !f.canRead()) return@withContext Result.failure(IllegalStateException("Archivo no legible"))
        runCatching { readHexLines(f, offset, 2048) }
    }

    suspend fun inspectApkArchiveFile(path: String): Result<Pair<ApkArchivePreviewInfo, Uri?>> = withContext(Dispatchers.IO) {
        val f = File(path)
        if (!f.exists()) return@withContext Result.failure(IllegalStateException("APK no encontrado"))
        runCatching {
            val pm = context.packageManager
            val flags = PackageManager.GET_PERMISSIONS or PackageManager.GET_SIGNING_CERTIFICATES
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageArchiveInfo(path, PackageManager.PackageInfoFlags.of(flags.toLong()))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageArchiveInfo(path, flags)
            }
            val appInfo = info?.applicationInfo?.apply {
                sourceDir = path
                publicSourceDir = path
            }
            val label = appInfo?.let { runCatching { it.loadLabel(pm).toString() }.getOrNull() } ?: f.nameWithoutExtension
            val sha = computeAllHashes(path).getOrNull()?.sha256 ?: "N/D"
            val shareUri = runCatching {
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", f)
            }.getOrNull()
            val vCode = if (info != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.longVersionCode else (info?.versionCode?.toLong() ?: 1L)
            ApkArchivePreviewInfo(
                filePath = path,
                appName = label,
                packageName = info?.packageName ?: f.nameWithoutExtension,
                versionName = info?.versionName ?: "N/D",
                versionCode = vCode,
                minSdk = if (appInfo != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) appInfo.minSdkVersion else 24,
                targetSdk = appInfo?.targetSdkVersion ?: Build.VERSION.SDK_INT,
                permissions = info?.requestedPermissions?.toList().orEmpty(),
                sha256 = sha
            ) to shareUri
        }
    }

    suspend fun readImageDimensions(path: String): Pair<String, String> = withContext(Dispatchers.IO) {
        val f = File(path)
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, opts)
        val dims = if (opts.outWidth > 0) "${opts.outWidth} x ${opts.outHeight} px · ${f.length() / 1024} KB" else "${f.length() / 1024} KB"
        val mime = opts.outMimeType ?: "image/${f.extension}"
        dims to "MIME: $mime · Modificado: ${java.util.Date(f.lastModified())}"
    }

    private fun readHexLines(file: File, offset: Long, maxBytes: Int): List<String> {
        val lines = mutableListOf<String>()
        RandomAccessFile(file, "r").use { raf ->
            raf.seek(offset.coerceAtLeast(0L))
            val buf = ByteArray(maxBytes)
            val totalRead = raf.read(buf).coerceAtLeast(0)
            var idx = 0
            while (idx < totalRead) {
                val end = minOf(idx + 16, totalRead)
                val hex = (idx until end).joinToString(" ") { "%02X".format(buf[it]) }.padEnd(47, ' ')
                val ascii = (idx until end).map { b ->
                    val c = b.toInt() and 0xFF
                    if (c in 32..126) c.toChar() else '.'
                }.joinToString("")
                lines.add("%08X  %s  |%s|".format(offset + idx, hex, ascii))
                idx += 16
            }
        }
        return if (lines.isEmpty()) listOf("(archivo vacío)") else lines
    }

    private fun addFileToZip(zos: ZipOutputStream, file: File, entryName: String) {
        if (file.isDirectory) {
            val clean = if (entryName.endsWith("/")) entryName else "$entryName/"
            zos.putNextEntry(ZipEntry(clean))
            zos.closeEntry()
            file.listFiles()?.forEach { child -> addFileToZip(zos, child, "$clean${child.name}") }
        } else {
            zos.putNextEntry(ZipEntry(entryName))
            BufferedInputStream(FileInputStream(file)).use { it.copyTo(zos) }
            zos.closeEntry()
        }
    }

    private fun addFileToTar(out: java.io.OutputStream, file: File, entryName: String) {
        val cleanName = if (file.isDirectory && !entryName.endsWith("/")) "$entryName/" else entryName
        val header = ByteArray(512)
        val nameBytes = cleanName.toByteArray(Charsets.UTF_8)
        nameBytes.copyInto(header, 0, 0, minOf(nameBytes.size, 100))
        val mode = if (file.isDirectory) "0000755\u0000" else "0000644\u0000"
        mode.toByteArray().copyInto(header, 100)
        "0000000\u0000".toByteArray().copyInto(header, 108)
        "0000000\u0000".toByteArray().copyInto(header, 116)
        val size = if (file.isDirectory) 0L else file.length()
        val sizeOct = "%011o\u0000".format(size)
        sizeOct.toByteArray().copyInto(header, 124)
        "%011o\u0000".format(file.lastModified() / 1000L).toByteArray().copyInto(header, 136)
        for (i in 148 until 156) header[i] = ' '.code.toByte()
        header[156] = if (file.isDirectory) '5'.code.toByte() else '0'.code.toByte()
        "ustar\u000000".toByteArray().copyInto(header, 257)
        var sum = 0
        for (b in header) sum += (b.toInt() and 0xFF)
        "%06o\u0000 ".format(sum).toByteArray().copyInto(header, 148)
        out.write(header)
        if (file.isFile) {
            BufferedInputStream(FileInputStream(file)).use { it.copyTo(out) }
            val pad = (512 - (size % 512)) % 512
            if (pad > 0) out.write(ByteArray(pad.toInt()))
        } else {
            file.listFiles()?.forEach { addFileToTar(out, it, "$cleanName${it.name}") }
        }
    }

    private fun readTarHeaders(input: java.io.InputStream): List<ArchiveEntryItem> {
        val list = mutableListOf<ArchiveEntryItem>()
        val header = ByteArray(512)
        while (list.size < 600) {
            val r = readExact(input, header)
            if (r < 512 || header.all { it == 0.toByte() }) break
            val name = String(header, 0, 100).trim('\u0000', ' ')
            val sizeStr = String(header, 124, 12).trim('\u0000', ' ')
            val size = sizeStr.toLongOrNull(8) ?: 0L
            val isDir = header[156].toInt().toChar() == '5'
            if (name.isNotBlank()) {
                list.add(
                    ArchiveEntryItem(
                        entryPath = name,
                        name = name.trimEnd('/').substringAfterLast('/'),
                        isDirectory = isDir,
                        uncompressedSize = size,
                        compressedSize = size,
                        crcHex = "tar"
                    )
                )
            }
            if (!isDir && size > 0) {
                val blocks = ((size + 511) / 512) * 512
                skipFixedBytes(input, blocks)
            }
        }
        return list
    }

    private fun readExact(input: java.io.InputStream, buf: ByteArray): Int {
        var total = 0
        while (total < buf.size) {
            val r = input.read(buf, total, buf.size - total)
            if (r == -1) break
            total += r
        }
        return total
    }

    private fun copyFixedBytes(input: java.io.InputStream, out: java.io.OutputStream, total: Long) {
        val buf = ByteArray(8192)
        var left = total
        while (left > 0) {
            val r = input.read(buf, 0, minOf(buf.size.toLong(), left).toInt())
            if (r == -1) break
            out.write(buf, 0, r)
            left -= r
        }
    }

    private fun skipFixedBytes(input: java.io.InputStream, total: Long) {
        var left = total
        val buf = ByteArray(4096)
        while (left > 0) {
            val r = input.read(buf, 0, minOf(buf.size.toLong(), left).toInt())
            if (r == -1) break
            left -= r
        }
    }

    private fun runPrivilegedShell(command: String, tier: FilePrivilegeTier): Pair<Boolean, String> {
        if (tier == FilePrivilegeTier.ROOT && isSuAvailable()) {
            val rootRes = runCatching {
                val proc = ProcessBuilder("su", "-c", command).redirectErrorStream(true).start()
                val out = proc.inputStream.bufferedReader().readText()
                val code = proc.waitFor()
                (code == 0) to out
            }.getOrNull()
            if (rootRes != null && rootRes.first) return rootRes
        }
        if (tier == FilePrivilegeTier.SHIZUKU || tier == FilePrivilegeTier.ROOT) {
            val shizukuRes = runCatching {
                val method = Shizuku::class.java.getDeclaredMethod(
                    "newProcess",
                    Array<String>::class.java,
                    Array<String>::class.java,
                    String::class.java
                ).apply { isAccessible = true }
                val proc = method.invoke(null, arrayOf("sh", "-c", command), null, null) as Process
                val out = proc.inputStream.bufferedReader().readText()
                val code = proc.waitFor()
                (code == 0) to out
            }.getOrNull()
            if (shizukuRes != null) return shizukuRes
        }
        return false to ""
    }

    private fun symbolicToOctal(sym: String): String {
        if (sym.length < 10) return "0644"
        fun trio(offset: Int): Int {
            val r = if (sym[offset] == 'r') 4 else 0
            val w = if (sym[offset + 1] == 'w') 2 else 0
            val x = if (sym[offset + 2] in listOf('x', 's', 't')) 1 else 0
            return r + w + x
        }
        val special = (if (sym[3] in listOf('s', 'S')) 4 else 0) +
            (if (sym[6] in listOf('s', 'S')) 2 else 0) +
            (if (sym[9] in listOf('t', 'T')) 1 else 0)
        return "$special${trio(1)}${trio(4)}${trio(7)}"
    }

    private fun escapePath(p: String): String = p.replace("\"", "\\\"")
}
