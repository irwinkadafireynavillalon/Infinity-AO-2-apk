package com.example

import android.content.Context
import android.provider.Settings
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.InfinitySettings
import com.example.permissions.InfinityPermissionsAudit
import com.example.startup.ComponentCheckStatus
import com.example.startup.InfinityCrashTracker
import com.example.startup.InfinityStartupManager
import com.example.startup.StartupBootState
import com.example.startup.StartupComponentStatus
import com.example.ui.components.PermissionsCenterSheet
import com.example.ui.screens.startup.InfinityBootScreen
import com.example.ui.theme.InfinityTheme
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.security.MessageDigest

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class InfinityBootAndPermissionsTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }

    @Test
    fun `startup manager runs real verification without fixed delays and skips already-verified downloads`() {
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val manager = InfinityStartupManager(context)

            // Pre-seed a complete verified file matching SHA-256 so startup skips re-downloading
            val relPath = "motor_central/ia_locales/modelos/test_verified_model.gguf"
            val targetFile = File(context.filesDir, relPath)
            targetFile.parentFile?.mkdirs()
            val payload = "INFINITY_VERIFIED_GGUF_PAYLOAD_BYTES".repeat(64).toByteArray()
            targetFile.writeBytes(payload)
            val expectedSha = sha256Hex(payload)

            manager.enqueueAuthorizedDownload(
                displayName = "Modelo Verificado",
                url = "https://example.invalid/never_hit.gguf",
                targetRelativePath = relPath,
                expectedSha256 = expectedSha
            )

            val states = manager.runInitializationFlow().toList()
            val finalState = states.last()
            assertNull(
                "fatalError=${finalState.fatalError}, title=${finalState.currentTaskTitle}, warnings=${finalState.warnings}, count=${states.size}",
                finalState.fatalError
            )
            assertTrue("Expected >=10 states, got ${states.size} (last=${finalState.currentTaskTitle})", states.size >= 10)
            assertTrue(finalState.isCompleted)
            assertTrue(finalState.canContinueToApp)
            assertEquals(100, finalState.calculablePercent)
            assertEquals(10, finalState.completedSteps)
            val storageComp = finalState.components.first { it.id == "storage_dirs" }
            assertTrue(
                storageComp.status == ComponentCheckStatus.LISTO ||
                    storageComp.status == ComponentCheckStatus.PARCIAL
            )
            assertTrue(finalState.components.any { it.id == "libraries_deps" && it.status == ComponentCheckStatus.LISTO })
            assertTrue(finalState.components.any { it.id == "database_datastore" && it.status == ComponentCheckStatus.LISTO })
            assertTrue(finalState.components.any { it.id == "updates_integrity" })
            // Already-verified file must be skipped instead of hitting the unreachable URL
            assertTrue(finalState.downloadLogs.any { it.contains("Omitida descarga") })
            val taskEntry = finalState.downloadQueue.first { it.targetRelativePath == relPath }
            assertEquals("COMPLETADO", taskEntry.status)
            assertEquals(payload.size.toLong(), taskEntry.downloadedBytes)

            // Clean up test file
            manager.removeDownloadTask(taskEntry.id)
            targetFile.delete()
        }
    }

    @Test
    fun `startup manager rejects invalid URLs and path traversal`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = InfinityStartupManager(context)

        val badUrl = runCatching {
            manager.enqueueAuthorizedDownload("Bad", "ftp://example.com/a.bin", "home/a.bin")
        }
        assertTrue(badUrl.isFailure)

        val badPath = runCatching {
            manager.enqueueAuthorizedDownload("Traversal", "https://example.com/a.bin", "../etc/passwd")
        }
        assertTrue(badPath.isFailure)
    }

    @Test
    fun `crash tracker persists and clears last exception`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        InfinityCrashTracker.clearLastCrash(context)
        assertNull(InfinityCrashTracker.readLastCrash(context))

        InfinityCrashTracker.install(context)
        val crashFile = File(context.filesDir, "last_crash.txt")
        crashFile.writeText("TIMESTAMP: 2026-12-12 04:00:00\nEXCEPTION:\njava.lang.IllegalStateException: Test crash trace")
        val recorded = InfinityCrashTracker.readLastCrash(context)
        assertNotNull(recorded)
        assertTrue(recorded!!.contains("Test crash trace"))

        assertTrue(InfinityCrashTracker.clearLastCrash(context))
        assertNull(InfinityCrashTracker.readLastCrash(context))
    }

    @Test
    fun `permissions audit lists all 8 real scopes without broad storage permissions`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val entries = InfinityPermissionsAudit.auditAll(context, InfinitySettings())

        assertEquals(8, entries.size)
        val ids = entries.map { it.id }.toSet()
        assertTrue("internet_connectivity" in ids)
        assertTrue("post_notifications" in ids)
        assertTrue("microphone_audio" in ids)
        assertTrue("camera_media_picker" in ids)
        assertTrue("files_documents_saf" in ids)
        assertTrue("foreground_background_services" in ids)
        assertTrue("boot_completed" in ids)
        assertTrue("shizuku_special" in ids)

        // Ensure zero legacy broad storage runtime permissions are requested
        assertFalse(entries.any { it.runtimePermissionName?.contains("READ_EXTERNAL_STORAGE") == true })
        assertFalse(entries.any { it.runtimePermissionName?.contains("READ_MEDIA_") == true })

        val detailsIntent = InfinityPermissionsAudit.buildAppDetailsIntent(context)
        assertEquals(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, detailsIntent.action)
        val notifIntent = InfinityPermissionsAudit.buildNotificationSettingsIntent(context)
        assertNotNull(notifIntent.action)
    }

    @Test
    fun `boot screen displays real component progress and triggers continue and permissions actions`() {
        var continued = false
        var openedPermissions = false
        var enqueuedName = ""

        val sampleState = StartupBootState(
            isRunning = false,
            isCompleted = true,
            canContinueToApp = true,
            currentTaskTitle = "Inicialización completada",
            progressFraction = 1f,
            calculablePercent = 100,
            completedSteps = 10,
            totalSteps = 10,
            components = listOf(
                StartupComponentStatus(
                    id = "room_db",
                    title = "Base de datos Room y DataStore",
                    category = "Persistencia",
                    status = ComponentCheckStatus.LISTO,
                    detail = "Room operativo (1 sesión, 1 proyecto)"
                )
            ),
            warnings = listOf("Sin pesos de modelo IA local importados todavía"),
            totalElapsedMs = 42L
        )

        composeTestRule.setContent {
            InfinityTheme(settings = InfinitySettings()) {
                InfinityBootScreen(
                    bootState = sampleState,
                    notice = null,
                    onClearNotice = {},
                    onRetryVerification = {},
                    onContinueToApp = { continued = true },
                    onOpenPermissionsAudit = { openedPermissions = true },
                    onEnqueueDownload = { name, _, _, _ -> enqueuedName = name },
                    onRemoveDownload = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("INFINITY").assertIsDisplayed()
        composeTestRule.onNodeWithTag("boot_infinity_canvas").assertIsDisplayed()
        composeTestRule.onNodeWithTag("boot_percent_label").assertIsDisplayed()
        composeTestRule.onNodeWithTag("boot_continue_button").assertIsEnabled().performClick()
        assertTrue(continued)

        composeTestRule.onNodeWithTag("boot_screen_list").performScrollToNode(hasTestTag("boot_open_permissions_button"))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("boot_open_permissions_button").performClick()
        assertTrue(openedPermissions)

        // Open authorized download modal
        composeTestRule.onNodeWithTag("boot_screen_list").performScrollToNode(hasTestTag("boot_add_download_button"))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("boot_add_download_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Autorizar Descarga de Componente").assertIsDisplayed()
        assertEquals("", enqueuedName)
    }

    @Test
    fun `permissions center sheet renders audited scopes and actions`() {
        composeTestRule.setContent {
            InfinityTheme(settings = InfinitySettings()) {
                PermissionsCenterSheet(
                    settings = InfinitySettings(),
                    onDismiss = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("permissions_center_sheet").assertIsDisplayed()
        composeTestRule.onNodeWithTag("perm_card_internet_connectivity").assertIsDisplayed()
        composeTestRule.onNodeWithTag("permissions_list").performScrollToNode(hasTestTag("perm_card_post_notifications"))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("perm_card_post_notifications").assertIsDisplayed()
    }
}
