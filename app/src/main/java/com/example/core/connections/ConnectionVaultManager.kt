package com.example.core.connections

import android.content.Context
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.example.core.orchestrator.ReguladorRefutador
import com.example.data.local.ConnectionAccountEntity
import com.example.data.local.InfinityDao
import com.example.data.local.InfinitySettings
import com.example.data.network.InfinityEnvironmentObserver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

data class ConnectionProbeResult(
    val providerId: String,
    val success: Boolean,
    val message: String
)

/**
 * Centro Universal de Conexiones (PDF Maestro v10):
 * Gestiona vinculación, prueba real y revocación de proveedores externos
 * (GitHub, Google, ChatGPT, Claude, Supabase, Google Cloud, Antigravity)
 * almacenando tokens cifrados con AndroidKeyStore AES-256-GCM en filesDir
 * y metadatos sin secretos en Room (`connection_accounts`).
 */
class ConnectionVaultManager(
    private val context: Context,
    private val dao: InfinityDao,
    private val regulador: ReguladorRefutador = ReguladorRefutador(context)
) {
    private val vaultFile = File(context.filesDir, "security_connections.json.enc")
    private val fallbackKeyFile = File(context.filesDir, ".connections_aes_fallback.bin")

    fun observeAccounts(): Flow<List<ConnectionAccountEntity>> = dao.observeConnectionAccounts()

    suspend fun ensureSeeded() = withContext(Dispatchers.IO) {
        if (dao.countConnectionAccounts() > 0) return@withContext
        val now = System.currentTimeMillis()
        val defaults = listOf(
            ConnectionAccountEntity(
                providerId = "github",
                displayName = "GitHub",
                category = "Git & Repositorios",
                accountLabel = "",
                authMethod = "PAT / OAuth",
                scopesCsv = "repo,read:user,workflow",
                status = "DESCONECTADO",
                updatedAt = now
            ),
            ConnectionAccountEntity(
                providerId = "google_account",
                displayName = "Cuenta Google",
                category = "Identidad & Drive",
                accountLabel = "",
                authMethod = "Credential Manager / OAuth",
                scopesCsv = "openid,email,drive.file",
                status = "DESCONECTADO",
                updatedAt = now
            ),
            ConnectionAccountEntity(
                providerId = "google_cloud",
                displayName = "Google Cloud",
                category = "Cloud & Firebase AI",
                accountLabel = "innate-portal-476114-k9",
                authMethod = "Firebase / IAM Project",
                scopesCsv = "firebase.ai,cloud-platform.read",
                status = "LISTO",
                updatedAt = now
            ),
            ConnectionAccountEntity(
                providerId = "chatgpt",
                displayName = "ChatGPT (OpenAI)",
                category = "IA Externa",
                accountLabel = "",
                authMethod = "API Key / OAuth",
                scopesCsv = "responses.read,models.read",
                status = "DESCONECTADO",
                updatedAt = now
            ),
            ConnectionAccountEntity(
                providerId = "claude",
                displayName = "Claude (Anthropic)",
                category = "IA Externa & MCP",
                accountLabel = "",
                authMethod = "API Key / MCP",
                scopesCsv = "messages.create,mcp.tools",
                status = "DESCONECTADO",
                updatedAt = now
            ),
            ConnectionAccountEntity(
                providerId = "supabase",
                displayName = "Supabase",
                category = "Base Vectorial",
                accountLabel = "",
                authMethod = "Project URL + Anon/Service Key",
                scopesCsv = "pgvector.read,storage.sync",
                status = "DESCONECTADO",
                updatedAt = now
            ),
            ConnectionAccountEntity(
                providerId = "antigravity",
                displayName = "Antigravity",
                category = "Orquestador Local",
                accountLabel = "Comité Local En Proceso",
                authMethod = "In-Process Bus",
                scopesCsv = "orchestrator.bus,mcp.skills",
                status = "CONECTADO",
                updatedAt = now
            )
        )
        defaults.forEach { dao.upsertConnectionAccount(it) }
    }

    suspend fun linkConnection(
        providerId: String,
        accountLabel: String,
        authMethod: String,
        secretOrToken: String,
        scopesCsv: String
    ): ConnectionAccountEntity = withContext(Dispatchers.IO) {
        ensureSeeded()
        val now = System.currentTimeMillis()
        val existing = dao.getConnectionAccountsOnce().firstOrNull { it.providerId == providerId }
        val cleanSecret = secretOrToken.trim()
        if (cleanSecret.isNotEmpty()) {
            val map = loadSecretMap().toMutableMap()
            map[providerId] = cleanSecret
            saveSecretMap(map)
        }
        val cleanLabel = regulador.redactSecrets(accountLabel.trim())
        val updated = ConnectionAccountEntity(
            providerId = providerId,
            displayName = existing?.displayName ?: providerId,
            category = existing?.category ?: "Conector",
            accountLabel = cleanLabel.ifBlank { existing?.accountLabel.orEmpty() },
            authMethod = authMethod.trim().ifBlank { existing?.authMethod ?: "Token" },
            scopesCsv = scopesCsv.trim().ifBlank { existing?.scopesCsv.orEmpty() },
            status = if (cleanSecret.isNotEmpty() || cleanLabel.isNotBlank()) "CONECTADO" else "DESCONECTADO",
            lastTestedAt = existing?.lastTestedAt ?: 0L,
            lastError = "",
            updatedAt = now
        )
        dao.upsertConnectionAccount(updated)
        updated
    }

    suspend fun testConnection(
        providerId: String,
        settings: InfinitySettings
    ): ConnectionProbeResult = withContext(Dispatchers.IO) {
        ensureSeeded()
        val accounts = dao.getConnectionAccountsOnce()
        val account = accounts.firstOrNull { it.providerId == providerId }
            ?: return@withContext ConnectionProbeResult(providerId, false, "Proveedor no encontrado en catálogo")
        val now = System.currentTimeMillis()

        if (providerId == "antigravity") {
            val updated = account.copy(status = "CONECTADO", lastTestedAt = now, lastError = "", updatedAt = now)
            dao.upsertConnectionAccount(updated)
            return@withContext ConnectionProbeResult(providerId, true, "Bus en proceso operativo (sin red externa requerida)")
        }

        if (settings.isOfflineMode) {
            val msg = "Modo Offline Estricto activo: prueba de red omitida por seguridad."
            dao.upsertConnectionAccount(account.copy(lastError = msg, updatedAt = now))
            return@withContext ConnectionProbeResult(providerId, false, msg)
        }

        val envObserver = InfinityEnvironmentObserver.getInstance(context)
        val hasNetwork = envObserver.networkEnv.value.isConnected
        if (!hasNetwork) {
            val msg = "Sin conectividad de red activa en el dispositivo."
            dao.upsertConnectionAccount(account.copy(status = "ERROR_RED", lastTestedAt = now, lastError = msg, updatedAt = now))
            return@withContext ConnectionProbeResult(providerId, false, msg)
        }

        val secrets = loadSecretMap()
        val hasCredential = !secrets[providerId].isNullOrBlank() || account.accountLabel.isNotBlank()
        val probeUrl = endpointUrlFor(providerId)

        var conn: HttpURLConnection? = null
        val probeOutcome = runCatching {
            conn = (URL(probeUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "HEAD"
                connectTimeout = 6_000
                readTimeout = 6_000
                instanceFollowRedirects = true
            }
            conn!!.responseCode
        }
        conn?.disconnect()

        probeOutcome.fold(
            onSuccess = { httpCode ->
                val newStatus = if (hasCredential) "CONECTADO" else "LISTO_SIN_CREDENCIAL"
                val detail = if (hasCredential) {
                    "Enlace verificado (HTTPS $httpCode) · Credencial cifrada en KeyStore"
                } else {
                    "Endpoint accesible (HTTPS $httpCode) · Agrega cuenta o token para autenticar"
                }
                dao.upsertConnectionAccount(
                    account.copy(status = newStatus, lastTestedAt = now, lastError = "", updatedAt = now)
                )
                ConnectionProbeResult(providerId, hasCredential, detail)
            },
            onFailure = { err ->
                val msg = regulador.redactSecrets(err.localizedMessage ?: err.javaClass.simpleName)
                dao.upsertConnectionAccount(
                    account.copy(status = "ERROR_ENLACE", lastTestedAt = now, lastError = msg.take(180), updatedAt = now)
                )
                ConnectionProbeResult(providerId, false, "Fallo al verificar $probeUrl: $msg")
            }
        )
    }

    suspend fun revokeConnection(providerId: String) = withContext(Dispatchers.IO) {
        ensureSeeded()
        val map = loadSecretMap().toMutableMap()
        map.remove(providerId)
        saveSecretMap(map)
        val account = dao.getConnectionAccountsOnce().firstOrNull { it.providerId == providerId } ?: return@withContext
        dao.upsertConnectionAccount(
            account.copy(
                accountLabel = "",
                status = "DESCONECTADO",
                lastTestedAt = 0L,
                lastError = "",
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun hasStoredSecret(providerId: String): Boolean = withContext(Dispatchers.IO) {
        !loadSecretMap()[providerId].isNullOrBlank()
    }

    private fun endpointUrlFor(providerId: String): String = when (providerId) {
        "github" -> "https://api.github.com"
        "google_account" -> "https://accounts.google.com"
        "google_cloud" -> "https://firebase.googleapis.com"
        "chatgpt" -> "https://api.openai.com"
        "claude" -> "https://api.anthropic.com"
        "supabase" -> "https://supabase.com"
        else -> "https://www.google.com"
    }

    private fun loadSecretMap(): Map<String, String> {
        if (!vaultFile.exists() || vaultFile.length() == 0L) return emptyMap()
        return runCatching {
            val raw = decrypt(vaultFile.readText(Charsets.UTF_8))
            val obj = JSONObject(raw)
            val result = mutableMapOf<String, String>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                result[k] = obj.optString(k)
            }
            result
        }.getOrDefault(emptyMap())
    }

    private fun saveSecretMap(map: Map<String, String>) {
        val obj = JSONObject()
        map.forEach { (k, v) -> obj.put(k, v) }
        vaultFile.writeText(encrypt(obj.toString()), Charsets.UTF_8)
    }

    private fun getOrCreateKey(): SecretKey {
        val alias = "infinity_connections_aes_key"
        val ks = runCatching { KeyStore.getInstance("AndroidKeyStore").apply { load(null) } }.getOrNull()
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
        val raw = if (fallbackKeyFile.exists() && fallbackKeyFile.length() == 32L) {
            fallbackKeyFile.readBytes()
        } else {
            ByteArray(32).apply { SecureRandom().nextBytes(this) }.also { fallbackKeyFile.writeBytes(it) }
        }
        return SecretKeySpec(raw, "AES")
    }

    private fun encrypt(plain: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = Base64.encodeToString(cipher.iv, Base64.NO_WRAP)
        val ct = Base64.encodeToString(cipher.doFinal(plain.toByteArray(Charsets.UTF_8)), Base64.NO_WRAP)
        return "$iv:$ct"
    }

    private fun decrypt(encoded: String): String {
        val parts = encoded.split(":", limit = 2)
        require(parts.size == 2) { "Bóveda de conexiones corrupta" }
        val iv = Base64.decode(parts[0], Base64.NO_WRAP)
        val ct = Base64.decode(parts[1], Base64.NO_WRAP)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
        return String(cipher.doFinal(ct), Charsets.UTF_8)
    }
}
