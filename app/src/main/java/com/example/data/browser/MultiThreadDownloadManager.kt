package com.example.data.browser

import android.content.Context
import android.net.Uri
import android.webkit.MimeTypeMap
import com.example.data.local.BrowserDownloadEntity
import com.example.data.local.InfinityDao
import com.example.data.local.InfinitySettings
import com.example.data.network.InfinityEnvironmentObserver
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

class MultiThreadDownloadManager(
    private val context: Context,
    private val dao: InfinityDao
) {
    private val activeJobs = ConcurrentHashMap<String, Job>()

    fun resolveFolderCategory(fileName: String): String {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        return when (ext) {
            "apk", "apks", "xapk", "zip" -> "apks"
            "img", "bin", "mbn", "elf", "tar", "md5", "iso" -> "firmwares"
            else -> "docs"
        }
    }

    fun enqueueDownload(
        scope: CoroutineScope,
        rawUrl: String,
        suggestedFileName: String?,
        userAgent: String,
        settings: InfinitySettings,
        onStatusNotice: (String) -> Unit
    ) {
        if (settings.isOfflineMode) {
            onStatusNotice("Modo Offline activo: descargas externas deshabilitadas")
            return
        }
        val netEnv = InfinityEnvironmentObserver.getInstance(context).networkEnv.value
        if (settings.browserWifiOnlyDownloads && netEnv.transportLabel != "Wi-Fi") {
            onStatusNotice("Descarga bloqueada: modo 'Solo Wi-Fi' activo (red actual: ${netEnv.transportLabel})")
            return
        }

        val resolvedName = sanitizeFileName(suggestedFileName, rawUrl)
        val category = resolveFolderCategory(resolvedName)
        val destDir = File(context.filesDir, "archivo_downloads/$category").apply { mkdirs() }
        val destFile = File(destDir, resolvedName)
        val id = UUID.randomUUID().toString()
        val threads = settings.browserMaxThreads.coerceIn(1, 16)

        val job = scope.launch(Dispatchers.IO) {
            val initial = BrowserDownloadEntity(
                id = id,
                fileName = resolvedName,
                url = rawUrl,
                localPath = destFile.absolutePath,
                folderCategory = category,
                totalBytes = 0L,
                downloadedBytes = 0L,
                threads = threads,
                status = "DESCARGANDO",
                createdAt = System.currentTimeMillis()
            )
            dao.upsertBrowserDownload(initial)

            try {
                val (totalLen, supportsRange) = probeHead(rawUrl, userAgent)
                val effectiveThreads = if (supportsRange && totalLen > 256 * 1024L && threads > 1) threads else 1
                dao.upsertBrowserDownload(initial.copy(totalBytes = totalLen, threads = effectiveThreads))

                val progressCounter = AtomicLong(0L)
                if (effectiveThreads > 1) {
                    downloadSegmented(id, rawUrl, destFile, totalLen, effectiveThreads, userAgent, initial, progressCounter)
                } else {
                    downloadSingleStream(id, rawUrl, destFile, totalLen, userAgent, initial, progressCounter)
                }

                val md5 = if (settings.browserAutoVerifySha256) computeDigest(destFile, "MD5") else ""
                val sha1 = if (settings.browserAutoVerifySha256) computeDigest(destFile, "SHA-1") else ""
                val sha256 = if (settings.browserAutoVerifySha256) computeDigest(destFile, "SHA-256") else ""
                val finalSize = destFile.length()

                dao.upsertBrowserDownload(
                    initial.copy(
                        totalBytes = finalSize,
                        downloadedBytes = finalSize,
                        threads = effectiveThreads,
                        status = "COMPLETADO",
                        md5 = md5,
                        sha1 = sha1,
                        sha256 = sha256
                    )
                )
                withContext(Dispatchers.Main) {
                    onStatusNotice("Descarga completada ($category): $resolvedName")
                }
            } catch (e: CancellationException) {
                dao.upsertBrowserDownload(initial.copy(status = "PAUSADO", downloadedBytes = destFile.length()))
                throw e
            } catch (e: Exception) {
                dao.upsertBrowserDownload(initial.copy(status = "ERROR: ${e.javaClass.simpleName}"))
                withContext(Dispatchers.Main) {
                    onStatusNotice("Error descargando $resolvedName: ${e.localizedMessage}")
                }
            } finally {
                activeJobs.remove(id)
            }
        }
        activeJobs[id] = job
    }

    fun pauseOrCancel(download: BrowserDownloadEntity) {
        activeJobs[download.id]?.cancel()
        activeJobs.remove(download.id)
    }

    private fun probeHead(urlStr: String, userAgent: String): Pair<Long, Boolean> {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "HEAD"
            setRequestProperty("User-Agent", userAgent)
            connectTimeout = 8000
            readTimeout = 8000
            instanceFollowRedirects = true
        }
        return try {
            val len = conn.contentLengthLong.coerceAtLeast(0L)
            val acceptRanges = conn.getHeaderField("Accept-Ranges")?.contains("bytes", ignoreCase = true) == true
            len to acceptRanges
        } finally {
            conn.disconnect()
        }
    }

    private suspend fun downloadSegmented(
        id: String,
        urlStr: String,
        destFile: File,
        totalLen: Long,
        threads: Int,
        userAgent: String,
        template: BrowserDownloadEntity,
        counter: AtomicLong
    ) = coroutineScope {
        RandomAccessFile(destFile, "rw").use { raf -> raf.setLength(totalLen) }
        val chunkSize = totalLen / threads
        val jobs = (0 until threads).map { idx ->
            val start = idx * chunkSize
            val end = if (idx == threads - 1) totalLen - 1 else ((idx + 1) * chunkSize - 1)
            async(Dispatchers.IO) {
                val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                    setRequestProperty("User-Agent", userAgent)
                    setRequestProperty("Range", "bytes=$start-$end")
                    connectTimeout = 10000
                    readTimeout = 15000
                    instanceFollowRedirects = true
                }
                try {
                    val buf = ByteArray(16384)
                    var writePos = start
                    conn.inputStream.use { input ->
                        RandomAccessFile(destFile, "rw").use { raf ->
                            raf.seek(writePos)
                            while (true) {
                                val n = input.read(buf)
                                if (n <= 0) break
                                raf.write(buf, 0, n)
                                writePos += n
                                val acc = counter.addAndGet(n.toLong())
                                if (acc % (256 * 1024L) < 16384L) {
                                    dao.upsertBrowserDownload(template.copy(totalBytes = totalLen, downloadedBytes = acc, threads = threads, status = "DESCARGANDO"))
                                }
                            }
                        }
                    }
                } finally {
                    conn.disconnect()
                }
            }
        }
        jobs.awaitAll()
    }

    private suspend fun downloadSingleStream(
        id: String,
        urlStr: String,
        destFile: File,
        totalLen: Long,
        userAgent: String,
        template: BrowserDownloadEntity,
        counter: AtomicLong
    ) {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            setRequestProperty("User-Agent", userAgent)
            connectTimeout = 10000
            readTimeout = 15000
            instanceFollowRedirects = true
        }
        try {
            val realLen = conn.contentLengthLong.takeIf { it > 0 } ?: totalLen
            val buf = ByteArray(16384)
            conn.inputStream.use { input ->
                destFile.outputStream().use { out ->
                    while (true) {
                        val n = input.read(buf)
                        if (n <= 0) break
                        out.write(buf, 0, n)
                        val acc = counter.addAndGet(n.toLong())
                        if (acc % (128 * 1024L) < 16384L) {
                            dao.upsertBrowserDownload(template.copy(totalBytes = realLen, downloadedBytes = acc, threads = 1, status = "DESCARGANDO"))
                        }
                    }
                }
            }
        } finally {
            conn.disconnect()
        }
    }

    private fun sanitizeFileName(suggested: String?, urlStr: String): String {
        val candidate = suggested?.takeIf { it.isNotBlank() }
            ?: Uri.parse(urlStr).lastPathSegment
            ?: "descarga_${System.currentTimeMillis()}.bin"
        val clean = candidate.replace(Regex("[^a-zA-Z0-9._-]"), "_").take(80)
        return if (clean.contains(".")) clean else {
            val ext = MimeTypeMap.getFileExtensionFromUrl(urlStr).ifBlank { "bin" }
            "$clean.$ext"
        }
    }

    private fun computeDigest(file: File, alg: String): String = runCatching {
        val md = MessageDigest.getInstance(alg)
        val buf = ByteArray(65536)
        file.inputStream().use { stream ->
            while (true) {
                val read = stream.read(buf)
                if (read <= 0) break
                md.update(buf, 0, read)
            }
        }
        md.digest().joinToString("") { "%02x".format(it) }
    }.getOrDefault("")
}
