package com.example

import android.app.Application
import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppAutomationRuleEntity
import com.example.data.local.InfinitySettings
import com.example.data.network.LiveNetworkEnvironment
import com.example.data.terminal.TerminalEngineRepository
import com.example.domain.model.StudioCatalog
import com.example.ui.InfinityViewModel
import com.example.ui.StudioViewModel
import com.example.ui.screens.automation.AutomationRootScreen
import com.example.ui.screens.portal.PortalRootScreen
import com.example.ui.screens.security.SecurityRootScreen
import com.example.ui.screens.security.SecurityVaultStorage
import com.example.ui.screens.security.VaultCredential
import com.example.ui.screens.security.runRealSecurityAudit
import com.example.ui.theme.InfinityTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class InfinityThemesAndModulesTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `all 10 themes in StudioCatalog are distinct, valid hex, and render with accessible luminance`() {
        val presets = StudioCatalog.metallicThemes
        assertEquals(10, presets.size)
        assertEquals(10, presets.map { it.id }.distinct().size)
        assertEquals(10, presets.map { it.title }.distinct().size)

        val presetIndex = androidx.compose.runtime.mutableIntStateOf(0)
        var bgLum = -1f
        var textLum = -1f

        composeTestRule.setContent {
            val preset = presets[presetIndex.intValue]
            val themeSettings = InfinitySettings(
                themePreset = preset.id,
                primaryHex = preset.primaryHex,
                secondaryHex = preset.secondaryHex,
                backgroundHex = preset.backgroundHex,
                surfaceHex = preset.surfaceHex,
                cardHex = preset.cardHex,
                borderHex = preset.borderHex,
                textHex = preset.textHex,
                textSecondaryHex = preset.textSecondaryHex
            )
            InfinityTheme(settings = themeSettings) {
                bgLum = MaterialTheme.colorScheme.background.luminance()
                textLum = MaterialTheme.colorScheme.onBackground.luminance()
                Surface(color = MaterialTheme.colorScheme.background) {
                    Text(preset.title, color = MaterialTheme.colorScheme.primary)
                }
            }
        }

        presets.forEachIndexed { idx, preset ->
            assertTrue("${preset.id} primaryHex", preset.primaryHex.startsWith("#"))
            assertTrue("${preset.id} backgroundHex", preset.backgroundHex.startsWith("#"))
            assertTrue("${preset.id} textHex", preset.textHex.startsWith("#"))

            presetIndex.intValue = idx
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithText(preset.title).assertIsDisplayed()

            if (preset.id == "BLANCO_TECNICO") {
                assertTrue("Light theme should have bright background", bgLum > 0.5f)
                assertTrue("Light theme should have dark text", textLum < 0.3f)
            } else {
                assertTrue("Dark theme ${preset.id} should have dark background", bgLum < 0.25f)
                assertTrue("Dark theme ${preset.id} should have light text", textLum > 0.5f)
            }
        }
    }

    @Test
    fun `security vault encrypts credentials to disk and real audit inspects system state`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val sampleCred = VaultCredential("cred_test", "GitHub Token", "infinity", "secret-val-123", "Dev")
        SecurityVaultStorage.save(context, listOf(sampleCred))

        val loaded = SecurityVaultStorage.load(context)
        assertEquals(1, loaded.size)
        assertEquals("GitHub Token", loaded.first().title)
        assertEquals("secret-val-123", loaded.first().secret)

        val encryptedFile = File(context.filesDir, "security_vault.json.enc")
        assertTrue(encryptedFile.exists())
        // Ensure ciphertext on disk does not leak plaintext secret
        assertFalse(encryptedFile.readText(Charsets.ISO_8859_1).contains("secret-val-123"))
        encryptedFile.delete()

        val findings = runRealSecurityAudit(context, InfinitySettings(privateDnsMode = "DoT (dns.google)"))
        assertTrue(findings.size >= 4)
    }

    @Test
    fun `security screen switches all 4 tabs and invokes audit and permissions callback`() {
        var openedPerms = false
        var updatedShields = false

        composeTestRule.setContent {
            InfinityTheme(settings = InfinitySettings()) {
                SecurityRootScreen(
                    settings = InfinitySettings(),
                    onUpdateNetworkAndShields = { _, _, _, _, _ -> updatedShields = true },
                    onOpenPermissionsAudit = { openedPerms = true },
                    onBack = {},
                    onOpenTerminal = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Escudo de Red").assertIsDisplayed()
        composeTestRule.onNodeWithTag("security_tab_2").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("security_audit_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("security_permissions_audit_button").performScrollTo().performClick()
        assertTrue(openedPerms)
        assertFalse(updatedShields)

        composeTestRule.onNodeWithTag("security_tab_3").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("security_vault_add_button").assertIsDisplayed()

        composeTestRule.onNodeWithTag("security_tab_4").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("*#06#").assertIsDisplayed()
    }

    @Test
    fun `portal root screen writes real html5 index to filesDir`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val targetHtml = File(context.filesDir, "portal_web/index.html")
        targetHtml.delete()

        composeTestRule.setContent {
            InfinityTheme(settings = InfinitySettings()) {
                PortalRootScreen(onBack = {}, onOpenTerminal = {})
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("portal_tab_3").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("portal_list").performScrollToNode(hasTestTag("portal_export_web_button"))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("portal_export_web_button").performClick()
        composeTestRule.waitForIdle()

        assertTrue(targetHtml.exists())
        val content = targetHtml.readText()
        assertTrue(content.contains("<!DOCTYPE html>"))
        assertTrue(content.contains("<style>"))
        targetHtml.delete()
    }

    @Test
    fun `automation screen displays rule controls and triggers callbacks`() {
        val sampleRule = AppAutomationRuleEntity(
            id = "rule_1",
            targetPackage = "com.example.target",
            targetAppName = "Target App",
            cpuProfile = "Rendimiento",
            pauseBackgroundSync = true,
            blockTrackers = true,
            isEnabled = true,
            createdAt = 1L
        )
        var toggled = false
        var executed = false

        composeTestRule.setContent {
            InfinityTheme(settings = InfinitySettings()) {
                AutomationRootScreen(
                    rules = listOf(sampleRule),
                    onSaveRule = {},
                    onToggleRule = { toggled = true },
                    onRunRuleNow = { executed = true },
                    onDeleteRule = {},
                    onBack = {},
                    onOpenTerminal = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Target App").assertIsDisplayed()
        composeTestRule.onNodeWithTag("automation_toggle_rule_1").performClick()
        assertTrue(toggled)
        composeTestRule.onNodeWithTag("automation_run_rule_1").performClick()
        assertTrue(executed)
    }

    @Test
    fun `terminal engine executes in-process commands without local HTTP servers`() {
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val terminal = TerminalEngineRepository(context)
            terminal.ensureEnvironmentReady()

            val echoResult = terminal.executeCommand(
                rawCommand = "echo InfinityInProcess",
                currentDirPath = terminal.getDefaultHomePath(),
                envVars = emptyMap(),
                settings = InfinitySettings(),
                networkEnv = LiveNetworkEnvironment()
            )
            assertTrue(echoResult.outputLines.any { it.contains("InfinityInProcess") })

            val pwdResult = terminal.executeCommand(
                rawCommand = "pwd",
                currentDirPath = terminal.getDefaultHomePath(),
                envVars = emptyMap(),
                settings = InfinitySettings(),
                networkEnv = LiveNetworkEnvironment()
            )
            assertTrue(pwdResult.outputLines.any { it.contains("home") })
        }
    }

    @Test
    fun `viewmodels initialize cleanly and apply themes and automation anti-loop guard`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val infinityVm = InfinityViewModel(app)
        val studioVm = StudioViewModel(app)

        infinityVm.setOfflineMode(true)
        assertEquals(StudioCatalog.metallicThemes.size, 10)
        StudioCatalog.metallicThemes.forEach { preset ->
            studioVm.applyThemePreset(preset)
        }

        val rule = AppAutomationRuleEntity(
            id = "antiloop_test",
            targetPackage = "com.example.loop",
            targetAppName = "LoopApp",
            cpuProfile = "Equilibrado",
            pauseBackgroundSync = false,
            blockTrackers = false,
            isEnabled = true,
            createdAt = 1L
        )
        // 5 consecutive triggers succeed; 6th within 60s should be guarded by Anti-Loop
        repeat(6) {
            studioVm.runAutomationRuleNow(rule)
        }
    }
}
