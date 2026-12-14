package com.example.domain.model

import android.net.Uri

enum class FilePrivilegeTier(val label: String) {
    STANDARD("ESTÁNDAR"),
    SHIZUKU("SHIZUKU uid=2000"),
    ROOT("ROOT su uid=0")
}

enum class FileSortMode(val label: String) {
    NAME_ASC("Nombre A-Z"),
    SIZE_DESC("Tamaño ↓"),
    DATE_DESC("Fecha ↓"),
    TYPE_ASC("Tipo")
}

enum class FileViewLayout {
    LIST,
    GRID
}

enum class FileClipboardMode {
    COPY,
    MOVE
}

enum class FileConflictPolicy(val label: String) {
    ASK("Preguntar"),
    OVERWRITE("Sobrescribir"),
    SKIP("Omitir"),
    RENAME_AUTO("Renombrar auto"),
    OVERWRITE_IF_NEWER("Si es más reciente")
}

enum class ArchiveCompressionLevel(val label: String, val zipLevel: Int) {
    STORE("Almacenar (0)", 0),
    FASTEST("Más rápido (1)", 1),
    FAST("Rápido (3)", 3),
    NORMAL("Normal (6)", 6),
    MAX("Máximo (8)", 8),
    ULTRA("Ultra (9)", 9)
}

enum class ArchiveFormatOption(val ext: String, val label: String) {
    ZIP("zip", ".zip (Deflate)"),
    TAR("tar", ".tar (Sin compresión)"),
    TAR_GZ("tar.gz", ".tar.gz (.tgz)")
}

data class FileBookmark(
    val id: String,
    val label: String,
    val path: String,
    val requiresPrivileged: Boolean = false
)

data class FileEntryItem(
    val name: String,
    val path: String,
    val parentPath: String,
    val isDirectory: Boolean,
    val isSymlink: Boolean = false,
    val symlinkTarget: String = "",
    val sizeBytes: Long = 0L,
    val lastModifiedMs: Long = 0L,
    val permissionsSymbolic: String = "-rw-r--r--",
    val permissionsOctal: String = "0644",
    val owner: String = "u0_a1",
    val group: String = "u0_a1",
    val extension: String = "",
    val isArchive: Boolean = false,
    val isPrivilegedListing: Boolean = false
)

data class FilePaneTab(
    val id: String,
    val title: String,
    val currentPath: String,
    val entries: List<FileEntryItem> = emptyList(),
    val mountSummary: String = "rw"
)

data class FileClipboardState(
    val mode: FileClipboardMode,
    val sourcePaths: List<String>
)

data class FileTransferProgress(
    val title: String,
    val currentFile: String,
    val progressFraction: Float,
    val bytesPerSecKb: Long
)

data class ArchiveEntryItem(
    val entryPath: String,
    val name: String,
    val isDirectory: Boolean,
    val uncompressedSize: Long,
    val compressedSize: Long,
    val crcHex: String
)

data class PosixPermissionsModel(
    val ownerRead: Boolean,
    val ownerWrite: Boolean,
    val ownerExec: Boolean,
    val groupRead: Boolean,
    val groupWrite: Boolean,
    val groupExec: Boolean,
    val otherRead: Boolean,
    val otherWrite: Boolean,
    val otherExec: Boolean,
    val suid: Boolean = false,
    val sgid: Boolean = false,
    val sticky: Boolean = false,
    val owner: String = "u0_a1",
    val group: String = "u0_a1"
) {
    fun toOctalString(): String {
        val special = (if (suid) 4 else 0) + (if (sgid) 2 else 0) + (if (sticky) 1 else 0)
        val o = (if (ownerRead) 4 else 0) + (if (ownerWrite) 2 else 0) + (if (ownerExec) 1 else 0)
        val g = (if (groupRead) 4 else 0) + (if (groupWrite) 2 else 0) + (if (groupExec) 1 else 0)
        val t = (if (otherRead) 4 else 0) + (if (otherWrite) 2 else 0) + (if (otherExec) 1 else 0)
        return "$special$o$g$t"
    }

    fun toSymbolicString(isDir: Boolean): String {
        val p = if (isDir) 'd' else '-'
        return buildString {
            append(p)
            append(if (ownerRead) 'r' else '-')
            append(if (ownerWrite) 'w' else '-')
            append(if (suid) (if (ownerExec) 's' else 'S') else (if (ownerExec) 'x' else '-'))
            append(if (groupRead) 'r' else '-')
            append(if (groupWrite) 'w' else '-')
            append(if (sgid) (if (groupExec) 's' else 'S') else (if (groupExec) 'x' else '-'))
            append(if (otherRead) 'r' else '-')
            append(if (otherWrite) 'w' else '-')
            append(if (sticky) (if (otherExec) 't' else 'T') else (if (otherExec) 'x' else '-'))
        }
    }

    companion object {
        fun fromOctal(octal: String, owner: String = "u0_a1", group: String = "u0_a1"): PosixPermissionsModel {
            val clean = octal.filter { it in '0'..'7' }.padStart(4, '0').takeLast(4)
            val s = clean[0].digitToInt()
            val o = clean[1].digitToInt()
            val g = clean[2].digitToInt()
            val t = clean[3].digitToInt()
            return PosixPermissionsModel(
                ownerRead = (o and 4) != 0,
                ownerWrite = (o and 2) != 0,
                ownerExec = (o and 1) != 0,
                groupRead = (g and 4) != 0,
                groupWrite = (g and 2) != 0,
                groupExec = (g and 1) != 0,
                otherRead = (t and 4) != 0,
                otherWrite = (t and 2) != 0,
                otherExec = (t and 1) != 0,
                suid = (s and 4) != 0,
                sgid = (s and 2) != 0,
                sticky = (s and 1) != 0,
                owner = owner,
                group = group
            )
        }
    }
}

data class FileHashBundle(
    val fileName: String,
    val filePath: String,
    val sizeBytes: Long,
    val crc32: String,
    val md5: String,
    val sha1: String,
    val sha256: String,
    val sha512: String
)

data class DiskUsageEntry(
    val name: String,
    val path: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val percentOfParent: Float
)

data class ApkArchivePreviewInfo(
    val filePath: String,
    val appName: String,
    val packageName: String,
    val versionName: String,
    val versionCode: Long,
    val minSdk: Int,
    val targetSdk: Int,
    val permissions: List<String>,
    val sha256: String
)

data class TrashEntryItem(
    val trashName: String,
    val trashPath: String,
    val originalPath: String,
    val sizeBytes: Long,
    val deletedAtMs: Long
)

sealed interface ActiveFileViewer {
    data class TextEditor(
        val filePath: String,
        val fileName: String,
        val content: String
    ) : ActiveFileViewer

    data class HexViewer(
        val filePath: String,
        val fileName: String,
        val totalSizeBytes: Long,
        val offset: Long,
        val hexLines: List<String>
    ) : ActiveFileViewer

    data class ApkInspector(
        val info: ApkArchivePreviewInfo,
        val shareUri: Uri?
    ) : ActiveFileViewer

    data class MediaPreview(
        val filePath: String,
        val fileName: String,
        val isVideo: Boolean,
        val dimensionsOrInfo: String,
        val exifSummary: String
    ) : ActiveFileViewer

    data class ArchiveBrowser(
        val archivePath: String,
        val archiveName: String,
        val entries: List<ArchiveEntryItem>,
        val note: String = ""
    ) : ActiveFileViewer
}

object FileCatalog {
    val archiveExtensions = setOf(
        "zip", "7z", "rar", "tar", "gz", "tgz", "bz2", "tbz2", "xz", "txz",
        "lz4", "zst", "lzma", "cab", "arj", "cpio", "lzh", "ace",
        "apk", "apks", "xapk", "aab", "jar", "deb", "rpm", "iso", "img", "bin", "md5"
    )

    val textExtensions = setOf(
        "txt", "log", "xml", "json", "yaml", "yml", "prop", "ini", "conf",
        "sh", "kt", "java", "py", "c", "cpp", "h", "md", "gradle", "kts", "csv", "toml", "cfg"
    )

    val imageExtensions = setOf("png", "jpg", "jpeg", "webp", "gif", "bmp", "heic", "heif")
    val mediaVideoAudioExtensions = setOf("mp4", "mkv", "webm", "3gp", "mp3", "wav", "ogg", "m4a", "flac")
    val apkExtensions = setOf("apk", "apks", "xapk", "aab")

    val splitSizePresetsMb = listOf(0, 10, 50, 100, 500, 1024, 2048, 4096)

    fun matchesCategory(entry: FileEntryItem, filter: FileCategoryFilter): Boolean {
        val ext = entry.extension.lowercase()
        return when (filter) {
            FileCategoryFilter.ALL -> true
            FileCategoryFilter.FOLDERS -> entry.isDirectory
            FileCategoryFilter.IMAGES -> !entry.isDirectory && ext in imageExtensions
            FileCategoryFilter.MEDIA -> !entry.isDirectory && ext in mediaVideoAudioExtensions
            FileCategoryFilter.DOCS -> !entry.isDirectory && ext in textExtensions
            FileCategoryFilter.ARCHIVES -> !entry.isDirectory && (entry.isArchive || ext in archiveExtensions)
            FileCategoryFilter.APKS -> !entry.isDirectory && ext in apkExtensions
        }
    }
}

enum class FileCategoryFilter(val label: String) {
    ALL("Todos"),
    FOLDERS("Carpetas"),
    IMAGES("Imágenes"),
    MEDIA("Audio/Video"),
    DOCS("Docs/Código"),
    ARCHIVES("ZIP/TAR"),
    APKS("APKs")
}
