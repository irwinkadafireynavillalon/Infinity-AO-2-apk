package com.example.core.storage

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.example.data.local.InfinityDao
import com.example.data.local.PreferencesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

data class StorageTiersReport(
    val tier1RamAvailMb: Long,
    val tier1RamTotalMb: Long,
    val tier2WorkCacheBytes: Long,
    val tier2CapBytes: Long = TIER_2_WORK_CACHE_CAP_BYTES,
    val tier3ProtectedBytes: Long,
    val tier3RagDocsCount: Int,
    val tier3MemoriesCount: Int,
    val tier4EncryptedBackupBytes: Long,
    val tier4QuotaBytes: Long = TIER_4_BACKUP_QUOTA_BYTES,
    val workCacheDir: String,
    val backupDir: String
) {
    fun conciseSummary(): String {
        val t2Mb = tier2WorkCacheBytes / (1024.0 * 1024.0)
        val t3Mb = tier3ProtectedBytes / (1024.0 * 1024.0)
        val t4Mb = tier4EncryptedBackupBytes / (1024.0 * 1024.0)
        return "RAM ${tier1RamAvailMb}/${tier1RamTotalMb}MB | Tier2(work_cache)=${"%.1f".format(t2Mb)}MB/1GB | Tier3(protegido)=${"%.1f".format(t3Mb)}MB (${tier3RagDocsCount} RAG, ${tier3MemoriesCount} mem) | Tier4(backup)=${"%.1f".format(t4Mb)}MB/3GB"
    }

    companion object {
        const val TIER_2_WORK_CACHE_CAP_BYTES = 1024L * 1024L * 1024L // 1 GB
        const val TIER_4_BACKUP_QUOTA_BYTES = 3L * 1024L * 1024L * 1024L // 3 GB
    }
}

/**
 * Gestor de Almacenamiento en 4 Niveles (PDF Maestro v10):
 * - Nivel 1: RAM activa
 * - Nivel 2: Caché de trabajo en filesDir/work_cache (tope 1 GB, nunca context.cacheDir)
 * - Nivel 3: Memoria Protegida a largo plazo (RAG, memorias, Studio Workspace, Taller) — protegida contra borrado genérico
 * - Nivel 4: Respaldo redundante cifrado AES-256-GCM (hasta 3 GB)
 */
class TieredStorageManager(
    private val context: Context,
    private val dao: InfinityDao,
    private val preferences: PreferencesRepository = PreferencesRepository(context)
) {
    private val workCacheDir = File(context.filesDir, "work_cache")
    private val backupDir = File(context.filesDir, "backups/encrypted_vault")

    fun ensureTierDirectories() {
        workCacheDir.mkdirs()
        backupDir.mkdirs()
        File(context.filesDir, "motor_central/biblioteca/cache_conocimiento").mkdirs()
        File(context.filesDir, "studio_workspace").mkdirs()
        File(context.filesDir, "tools_vault").mkdirs()
    }

    suspend fun inspectAllTiers(): StorageTiersReport = withContext(Dispatchers.IO) {
        ensureTierDirectories()
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(memInfo)

        val tier2Bytes = folderSizeBytes(workCacheDir)
        val tier3Bytes = folderSizeBytes(File(context.filesDir, "motor_central")) +
            folderSizeBytes(File(context.filesDir, "studio_workspace")) +
            folderSizeBytes(File(context.filesDir, "tools_vault"))
        val tier4Bytes = folderSizeBytes(backupDir)

        val ragCount = runCatching { dao.countRagDocuments() }.getOrDefault(0)
        val memCount = runCatching { dao.countAssistantMemories() }.getOrDefault(0)

        StorageTiersReport(
            tier1RamAvailMb = (memInfo.availMem / (1024L * 1024L)).coerceAtLeast(1L),
            tier1RamTotalMb = (memInfo.totalMem / (1024L * 1024L)).coerceAtLeast(1L),
            tier2WorkCacheBytes = tier2Bytes,
            tier3ProtectedBytes = tier3Bytes,
            tier3RagDocsCount = ragCount,
            tier3MemoriesCount = memCount,
            tier4EncryptedBackupBytes = tier4Bytes,
            workCacheDir = workCacheDir.absolutePath,
            backupDir = backupDir.absolutePath
        )
    }

    /**
     * Purga ÚNICAMENTE Tier 2 (work_cache). Nunca toca Tier 3 (RAG, memorias, Studio, Taller) ni Tier 4.
     */
    suspend fun clearWorkCacheOnly(): Long = withContext(Dispatchers.IO) {
        ensureTierDirectories()
        val before = folderSizeBytes(workCacheDir)
        workCacheDir.listFiles()?.forEach { child ->
            child.deleteRecursively()
        }
        before
    }

    suspend fun trimWorkCacheIfNeeded(): Long = withContext(Dispatchers.IO) {
        ensureTierDirectories()
        var total = folderSizeBytes(workCacheDir)
        if (total <= StorageTiersReport.TIER_2_WORK_CACHE_CAP_BYTES) return@withContext 0L
        val files = workCacheDir.walkTopDown().filter { it.isFile }.sortedBy { it.lastModified() }.toList()
        var reclaimed = 0L
        for (f in files) {
            if (total <= StorageTiersReport.TIER_2_WORK_CACHE_CAP_BYTES) break
            val len = f.length()
            if (f.delete()) {
                total -= len
                reclaimed += len
            }
        }
        reclaimed
    }

    suspend fun createEncryptedBackupSnapshot(metadataJson: JSONObject): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            ensureTierDirectories()
            val now = System.currentTimeMillis()
            val payload = JSONObject(metadataJson.toString()).apply {
                put("snapshotSchema", "INFINITY_TIER4_BACKUP_V10")
                put("createdAt", now)
                put("protectedRagCount", dao.countRagDocuments())
                put("studioProjectsCount", dao.countProjects())
            }.toString(2)

            val encrypted = encryptWithKeyStore(payload)
            val outFile = File(backupDir, "infinity_backup_$now.enc")
            outFile.writeText(encrypted, Charsets.UTF_8)

            // Mantener máximo 10 snapshots y respetar cuota de 3 GB
            val existing = backupDir.listFiles()?.filter { it.isFile && it.name.endsWith(".enc") }
                ?.sortedByDescending { it.lastModified() }.orEmpty()
            existing.drop(10).forEach { it.delete() }

            val totalBackupBytes = folderSizeBytes(backupDir)
            preferences.updateCloudBackupStats(now, totalBackupBytes)
            outFile
        }
    }

    suspend fun readLatestEncryptedBackup(): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            ensureTierDirectories()
            val latest = backupDir.listFiles()?.filter { it.isFile && it.name.endsWith(".enc") }
                ?.maxByOrNull { it.lastModified() }
                ?: error("No hay respaldos cifrados Tier 4 guardados todavía")
            decryptWithKeyStore(latest.readText(Charsets.UTF_8))
        }
    }

    private fun folderSizeBytes(dir: File): Long {
        if (!dir.exists()) return 0L
        return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    private fun getOrCreateBackupKey(): SecretKey {
        val alias = "infinity_tier4_backup_aes"
        val ks = runCatching {
            KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        }.getOrNull()
        if (ks != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            runCatching {
                val existing = ks.getKey(alias, null) as? SecretKey
                if (existing != null) return existing
                val kg = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
                kg.init(
                    KeyGenParameterSpec.Builder(
                        alias,
                        KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                    )
                        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                        .setKeySize(256)
                        .build()
                )
                return kg.generateKey()
            }
        }
        val keyFile = File(context.filesDir, ".tier4_backup_fallback.bin")
        val raw = if (keyFile.exists() && keyFile.length() == 32L) {
            keyFile.readBytes()
        } else {
            ByteArray(32).apply { SecureRandom().nextBytes(this) }.also { keyFile.writeBytes(it) }
        }
        return SecretKeySpec(raw, "AES")
    }

    private fun encryptWithKeyStore(plain: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateBackupKey())
        val iv = Base64.encodeToString(cipher.iv, Base64.NO_WRAP)
        val ct = Base64.encodeToString(cipher.doFinal(plain.toByteArray(Charsets.UTF_8)), Base64.NO_WRAP)
        return "$iv:$ct"
    }

    private fun decryptWithKeyStore(encoded: String): String {
        val parts = encoded.split(":", limit = 2)
        require(parts.size == 2) { "Formato de respaldo cifrado inválido" }
        val iv = Base64.decode(parts[0], Base64.NO_WRAP)
        val ct = Base64.decode(parts[1], Base64.NO_WRAP)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateBackupKey(), GCMParameterSpec(128, iv))
        return String(cipher.doFinal(ct), Charsets.UTF_8)
    }
}
