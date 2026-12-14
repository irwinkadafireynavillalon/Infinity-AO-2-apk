package com.example

import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.example.core.connections.ConnectionVaultManager
import com.example.core.orchestrator.CentralOrchestratorBus
import com.example.core.orchestrator.ModuleActivityCoordinator
import com.example.core.orchestrator.OrchestratorLifecycleState
import com.example.core.orchestrator.ReguladorRefutador
import com.example.core.orchestrator.SecurityVerdict
import com.example.core.orchestrator.TaskRequest
import com.example.core.orchestrator.TaskResult
import com.example.core.rmee.RmeeRegistry
import com.example.core.storage.TieredStorageManager
import com.example.core.updater.InfinityUpdaterManager
import com.example.data.ai.AiRepository
import com.example.data.ai.AiStreamEvent
import com.example.data.ai.AssistantInferenceConfig
import com.example.data.ai.HybridAiRepository
import com.example.data.ai.ModelPoolScheduler
import com.example.data.local.AssistantRuleEntity
import com.example.data.local.ChatMessageEntity
import com.example.data.local.InfinityDatabase
import com.example.data.local.InfinitySettings
import com.example.data.local.PreferencesRepository
import com.example.data.network.LiveNetworkEnvironment
import com.example.data.rag.OfflineRagEngine
import com.example.data.terminal.TerminalEngineRepository
import com.example.domain.model.AssistantSpecialtyProfile
import com.example.domain.model.ChatAttachment
import com.example.domain.model.CoreModuleId
import com.example.domain.model.OrchestratorMode
import com.example.ui.ChatStreamState
import com.example.ui.InfinityViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class InfinityMasterSpecTest {

    @Test
    fun `room v7 opens cleanly and protects Tier 3 RAG documents from deletion`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = InfinityDatabase.getInstance(context)
        val dao = db.infinityDao()
        val rag = OfflineRagEngine(context, dao)
        rag.ensureSeeded()

        val docs = dao.getAllRagDocumentsOnce()
        assertTrue(docs.any { it.isProtectedMemory })

        val protectedId = docs.first { it.isProtectedMemory }.id
        assertFalse(rag.deleteDocumentIfUnprotected(protectedId))
        dao.deleteNonProtectedRagDocument(protectedId)
        assertTrue(dao.getAllRagDocumentsOnce().any { it.id == protectedId })

        rag.ingestDocument(
            sourceModule = "test",
            title = "Documento Temporal Desprotegido",
            content = "Contenido de prueba no protegido para validar borrado selectivo.",
            citation = "Test Unitario",
            isProtected = false
        )
        val unprotected = dao.getAllRagDocumentsOnce().first { !it.isProtectedMemory }
        assertTrue(rag.deleteDocumentIfUnprotected(unprotected.id))
        assertFalse(dao.getAllRagDocumentsOnce().any { it.id == unprotected.id })
    }

    @Test
    fun `regulador refutador denies local HTTP ports, redacts secrets, and enforces confirmation`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val regulador = ReguladorRefutador(context)
        val settings = InfinitySettings()

        val portRequests = listOf(
            "Inicia servidor en 127.0.0.1:8080",
            "Conecta a localhost:3000 para previsualizar",
            "python -m http.server 8000"
        )
        portRequests.forEach { payload ->
            val decision = regulador.auditRequest(
                request = TaskRequest(originModule = "terminal", targetCapability = "terminal.inproc", payload = payload),
                settings = settings,
                activeRules = emptyList(),
                isConnectedOnline = false
            )
            assertEquals("Expected DENY for $payload", SecurityVerdict.DENY, decision.verdict)
            assertEquals("BLOCKED_PORT_POLICY", decision.recommendedRoute)
        }

        val rule = AssistantRuleEntity(
            id = "rule_confirm",
            title = "Confirmar destructivos",
            ruleText = "Pedir permiso antes de borrar",
            requiresConfirmation = true,
            isEnabled = true,
            createdAt = 1L
        )
        val destructiveDecision = regulador.auditRequest(
            request = TaskRequest(originModule = "terminal", targetCapability = "terminal.inproc", payload = "rm -rf build_tmp"),
            settings = settings,
            activeRules = listOf(rule),
            isConnectedOnline = true
        )
        assertEquals(SecurityVerdict.CONFIRM, destructiveDecision.verdict)

        val rawSecrets = "token ghp_1234567890abcdef1234567890 openai sk-abcdefghijklmnopqrstuv123456 google AIzaSyDummyKeyValue1234567890123456"
        val redacted = regulador.redactSecrets(rawSecrets)
        assertFalse(redacted.contains("ghp_1234567890abcdef1234567890"))
        assertFalse(redacted.contains("sk-abcdefghijklmnopqrstuv123456"))
        assertFalse(redacted.contains("AIzaSyDummyKeyValue1234567890123456"))
        assertTrue(redacted.contains("REDACTADO_POR_SEGURIDAD"))
    }

    @Test
    fun `central orchestrator bus executes 14-state lifecycle and deduplicates by idempotency key`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dao = InfinityDatabase.getInstance(context).infinityDao()
        val bus = CentralOrchestratorBus(context, dao)
        val settings = InfinitySettings(isOfflineMode = true)

        var executions = 0
        val req = TaskRequest(
            originModule = CoreModuleId.CHATBOT.route,
            targetCapability = "chat.hybrid",
            payload = "Auditar bus de 14 estados",
            idempotencyKey = "idem_master_test_${System.currentTimeMillis()}"
        )
        val res1 = bus.dispatchTask(req, settings, emptyList(), isConnectedOnline = false) {
            executions++
            TaskResult(
                taskId = req.id,
                success = true,
                finalState = OrchestratorLifecycleState.COMPLETED,
                outputText = "OK_BUS_14"
            )
        }
        assertTrue(res1.success)
        assertEquals(OrchestratorLifecycleState.COMPLETED, res1.finalState)
        assertEquals(OrchestratorLifecycleState.COMPLETED, bus.currentTaskStatus.value?.state)
        assertEquals(1, executions)
        assertTrue(bus.auditEvents.value.isNotEmpty())
        assertEquals(14, OrchestratorLifecycleState.entries.size)

        // Wait briefly for checkpoint write and test idempotent replay
        kotlinx.coroutines.delay(150L)
        val res2 = bus.dispatchTask(req, settings, emptyList(), isConnectedOnline = false) {
            executions++
            TaskResult(req.id, true, OrchestratorLifecycleState.COMPLETED, "SHOULD_NOT_RUN")
        }
        assertTrue(res2.success)
        assertEquals("OK_BUS_14", res2.outputText)
        assertEquals(1, executions)
    }

    @Test
    fun `module activity coordinator enforces max 4 concurrent modules and swaps on prompt`() {
        val coord = ModuleActivityCoordinator()
        assertTrue(coord.requestOpenModule(CoreModuleId.CHATBOT))
        assertTrue(coord.requestOpenModule(CoreModuleId.STUDIO))
        assertTrue(coord.requestOpenModule(CoreModuleId.TOOLS))
        assertTrue(coord.requestOpenModule(CoreModuleId.TERMINAL))
        assertEquals(4, coord.activeModules.value.size)

        // Attempting 5th distinct module must return false and raise prompt
        assertFalse(coord.requestOpenModule(CoreModuleId.MCP_SKILLS))
        val prompt = coord.pendingLimitPrompt.value
        assertNotNull(prompt)
        assertEquals(CoreModuleId.MCP_SKILLS, prompt?.requestedModule)
        assertEquals(4, prompt?.activeModules?.size)

        coord.replaceActiveModuleAndOpen(CoreModuleId.TOOLS, CoreModuleId.MCP_SKILLS)
        assertNull(coord.pendingLimitPrompt.value)
        assertTrue(CoreModuleId.MCP_SKILLS in coord.activeModules.value)
        assertFalse(CoreModuleId.TOOLS in coord.activeModules.value)
        assertEquals(4, coord.activeModules.value.size)
    }

    @Test
    fun `rmee registry enforces honesty policy and exports sanitized x-ray json`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dao = InfinityDatabase.getInstance(context).infinityDao()
        val rag = OfflineRagEngine(context, dao)
        rag.ensureSeeded()
        val rmee = RmeeRegistry(context, dao)
        val settings = InfinitySettings(isOfflineMode = true)

        rmee.refreshAll(settings, loadedModelPath = null)
        val records = dao.getRmeeRecordsOnce()
        val unverifiedModel = records.firstOrNull { it.componentId.startsWith("model_") }
        assertNotNull(unverifiedModel)
        assertFalse(unverifiedModel!!.ready)
        assertTrue(unverifiedModel.verificationNote.contains("REFERENCIA_DOCUMENTAL_NO_VERIFICADA"))

        val xray = rmee.exportSanitizedXRayJson(
            settings = settings,
            networkEnv = LiveNetworkEnvironment(),
            storageSummary = "Tier3 OK"
        )
        val obj = JSONObject(xray)
        assertEquals("INFINITY_RMEE_XRAY_V10", obj.getString("schema"))
        assertTrue(obj.getJSONArray("components").length() >= 13)
        assertFalse(xray.contains("ghp_"))
        assertFalse(xray.contains("sk-"))
    }

    @Test
    fun `tiered storage purges tier 2 work_cache without touching tier 3 and roundtrips encrypted tier 4 backup`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dao = InfinityDatabase.getInstance(context).infinityDao()
        val prefs = PreferencesRepository(context)
        val rag = OfflineRagEngine(context, dao)
        rag.ensureSeeded()

        val storage = TieredStorageManager(context, dao, prefs)
        storage.ensureTierDirectories()

        val tempCacheFile = File(context.filesDir, "work_cache/temp_build.tmp")
        tempCacheFile.writeText("TEMPORAL_WORK_CACHE")
        assertTrue(tempCacheFile.exists())

        val initialRagCount = dao.countRagDocuments()
        assertTrue(initialRagCount > 0)

        val reclaimed = storage.clearWorkCacheOnly()
        assertTrue(reclaimed > 0L)
        assertFalse(tempCacheFile.exists())
        assertEquals(initialRagCount, dao.countRagDocuments())

        val backupRes = storage.createEncryptedBackupSnapshot(JSONObject().put("source", "unit_test"))
        assertTrue(backupRes.isSuccess)
        val encFile = backupRes.getOrThrow()
        assertTrue(encFile.exists())
        assertFalse(encFile.readText().contains("INFINITY_TIER4_BACKUP_V10"))

        val decoded = storage.readLatestEncryptedBackup()
        assertTrue(decoded.isSuccess)
        assertTrue(decoded.getOrThrow().contains("INFINITY_TIER4_BACKUP_V10"))
    }

    @Test
    fun `hybrid ai repository produces grounded offline rag response without throwing`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dao = InfinityDatabase.getInstance(context).infinityDao()
        val prefs = PreferencesRepository(context)
        prefs.setOfflineMode(true)
        val rag = OfflineRagEngine(context, dao)
        rag.ensureSeeded()
        val pool = ModelPoolScheduler(context)
        val repo = HybridAiRepository(context, dao, rag, pool, prefs)

        val events = repo.streamResponse(
            prompt = "Cómo funciona el orquestador de 14 estados y la política RMEE?",
            mode = OrchestratorMode.CONSTRUCTOR,
            history = emptyList(),
            attachments = emptyList(),
            isOfflineMode = true,
            activeLocalModel = "gemma-3-270m-it-Q4_K_M.gguf",
            temperature = 0.7f,
            enabledConnectors = emptyList(),
            inferenceConfig = AssistantInferenceConfig(
                profile = AssistantSpecialtyProfile.GENERAL,
                systemPrompt = "Test offline",
                hardwareDelegate = "CPU",
                cpuThreads = 4,
                contextSize = 2048,
                topK = 40,
                topP = 0.9f,
                repeatPenalty = 1.1f,
                memoriesCount = 1,
                activeRulesCount = 0,
                activeSkillsCount = 1,
                activePinnedMemories = emptyList(),
                installedLocalModelPath = null
            )
        ).toList()

        val completed = events.filterIsInstance<AiStreamEvent.Completed>().lastOrNull()
        assertNotNull(completed)
        assertTrue(completed!!.fullText.contains("[Fuente:"))
        assertTrue(completed.modelBadge.contains("Offline") || completed.modelBadge.contains("RAG"))
    }

    @Test
    fun `connection vault encrypts secrets and updater manages sha256 staging and rollback`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dao = InfinityDatabase.getInstance(context).infinityDao()
        val prefs = PreferencesRepository(context)
        val vault = ConnectionVaultManager(context, dao)
        vault.ensureSeeded()

        val token = "ghp_superSecretTokenForEncryptionTest999999"
        val linked = vault.linkConnection(
            providerId = "github",
            accountLabel = "kadafi-dev",
            authMethod = "PAT",
            secretOrToken = token,
            scopesCsv = "repo,read:user"
        )
        assertEquals("CONECTADO", linked.status)
        assertTrue(vault.hasStoredSecret("github"))

        val encVaultFile = File(context.filesDir, "security_connections.json.enc")
        assertTrue(encVaultFile.exists())
        assertFalse(encVaultFile.readText(Charsets.ISO_8859_1).contains(token))

        val offlineProbe = vault.testConnection("github", InfinitySettings(isOfflineMode = true))
        assertFalse(offlineProbe.success)
        assertTrue(offlineProbe.message.contains("Offline"))

        vault.revokeConnection("github")
        assertFalse(vault.hasStoredSecret("github"))

        val updater = InfinityUpdaterManager(context, prefs)
        val staged = updater.verifyAndStageBundle(
            candidateVersion = "1.2.0-test",
            bundleBytes = "PAYLOAD_UPDATE_PACKAGE_V12".toByteArray()
        )
        assertTrue(staged.isSuccess)
        assertEquals("1.2.0-test", staged.getOrThrow().stagedVersion)
        assertTrue(staged.getOrThrow().rollbackAvailable)

        val rolledBack = updater.rollbackToLastSnapshot()
        assertTrue(rolledBack.isSuccess)
        assertEquals("", rolledBack.getOrThrow().stagedVersion)
    }

    @Test
    fun `terminal engine supports honest pkg wrapper and redacts secrets from output`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val terminal = TerminalEngineRepository(context)
        terminal.ensureEnvironmentReady()

        val searchRes = terminal.executeCommand(
            rawCommand = "pkg search python",
            currentDirPath = terminal.getDefaultHomePath(),
            envVars = emptyMap()
        )
        assertTrue(searchRes.outputLines.any { it.contains("Búsqueda Infinity-PKG") })
        assertTrue(searchRes.outputLines.any { it.contains("python") })

        val showRes = terminal.executeCommand(
            rawCommand = "pkg show python",
            currentDirPath = terminal.getDefaultHomePath(),
            envVars = emptyMap()
        )
        assertTrue(showRes.outputLines.any { it.contains("Ficha Honesta de Paquete") })
        assertTrue(showRes.outputLines.any { it.contains("Binario físico") })

        val echoSecretRes = terminal.executeCommand(
            rawCommand = "echo ghp_1234567890abcdef1234567890",
            currentDirPath = terminal.getDefaultHomePath(),
            envVars = emptyMap()
        )
        assertFalse(echoSecretRes.outputLines.joinToString("\n").contains("ghp_1234567890abcdef1234567890"))
        assertTrue(echoSecretRes.outputLines.joinToString("\n").contains("REDACTADO_POR_SEGURIDAD"))
    }

    @Test
    fun `infinity viewmodel cancels active generation cleanly and transitions orchestrator to CANCELLED`() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val slowFakeRepo = object : AiRepository {
            override fun streamResponse(
                prompt: String,
                mode: OrchestratorMode,
                history: List<ChatMessageEntity>,
                attachments: List<ChatAttachment>,
                isOfflineMode: Boolean,
                activeLocalModel: String,
                temperature: Float,
                enabledConnectors: List<String>,
                inferenceConfig: AssistantInferenceConfig
            ): Flow<AiStreamEvent> = flow {
                emit(AiStreamEvent.Chunk("Parcial ", "Test"))
                delay(5000L)
                emit(AiStreamEvent.Completed("Final", "Test", isPlaceholder = false))
            }
        }
        val vm = InfinityViewModel(app, aiRepositoryOverride = slowFakeRepo)
        repeat(10) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(20L)
        }

        vm.sendMessage(overridePrompt = "Generación larga de prueba", bypassSafetyCheck = true)
        val deadline = System.currentTimeMillis() + 4000L
        while (System.currentTimeMillis() < deadline && vm.streamState.value !is ChatStreamState.Streaming) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(25L)
        }
        assertTrue(vm.streamState.value is ChatStreamState.Streaming)

        vm.cancelActiveGeneration()
        repeat(6) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(20L)
        }

        assertEquals(ChatStreamState.Idle, vm.streamState.value)
        assertEquals(OrchestratorLifecycleState.CANCELLED, vm.orchestratorStatus.value?.state)
    }
}
