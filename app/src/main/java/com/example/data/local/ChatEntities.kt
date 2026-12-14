package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "chat_sessions")
data class ChatSessionEntity(
    @PrimaryKey val id: String,
    val title: String,
    val modeName: String,
    val folderName: String = "General",
    val tagsCsv: String = "",
    val isPinned: Boolean = false,
    val folioTag: String = "INF-GEN",
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(
    tableName = "chat_messages",
    foreignKeys = [
        ForeignKey(
            entity = ChatSessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("sessionId")]
)
data class ChatMessageEntity(
    @PrimaryKey val id: String,
    val sessionId: String,
    val role: String,
    val text: String,
    val modelBadge: String,
    val attachmentsSummary: String = "",
    val attachmentUrisCsv: String = "",
    val isPlaceholderNotice: Boolean = false,
    val createdAt: Long
)

@Entity(tableName = "assistant_memories")
data class AssistantMemoryEntity(
    @PrimaryKey val id: String,
    val category: String,
    val title: String,
    val content: String,
    val isPinned: Boolean = false,
    val updatedAt: Long
)

@Entity(tableName = "assistant_rules")
data class AssistantRuleEntity(
    @PrimaryKey val id: String,
    val title: String,
    val ruleText: String,
    val requiresConfirmation: Boolean = true,
    val isEnabled: Boolean = true,
    val createdAt: Long
)

@Entity(tableName = "assistant_skills")
data class AssistantSkillEntity(
    @PrimaryKey val id: String,
    val name: String,
    val category: String,
    val description: String,
    val scriptOrJson: String,
    val isBuiltIn: Boolean = false,
    val isEnabled: Boolean = true,
    val updatedAt: Long
)

@Entity(tableName = "browser_bookmarks")
data class BrowserBookmarkEntity(
    @PrimaryKey val id: String,
    val title: String,
    val url: String,
    val folderName: String = "Marcadores",
    val tagsCsv: String = "",
    val createdAt: Long
)

@Entity(tableName = "browser_history")
data class BrowserHistoryEntity(
    @PrimaryKey val id: String,
    val title: String,
    val url: String,
    val visitedAt: Long
)

@Entity(tableName = "browser_downloads")
data class BrowserDownloadEntity(
    @PrimaryKey val id: String,
    val fileName: String,
    val url: String,
    val localPath: String,
    val folderCategory: String,
    val totalBytes: Long,
    val downloadedBytes: Long,
    val threads: Int,
    val status: String,
    val sha256: String = "",
    val md5: String = "",
    val sha1: String = "",
    val createdAt: Long
)

@Entity(tableName = "browser_site_permissions")
data class BrowserSitePermissionEntity(
    @PrimaryKey val domain: String,
    val jsEnabled: Boolean = true,
    val cookiesEnabled: Boolean = true,
    val locationAllowed: Boolean = false,
    val cameraAllowed: Boolean = false,
    val micAllowed: Boolean = false,
    val notificationsAllowed: Boolean = false,
    val autoplayAllowed: Boolean = false,
    val popupAllowed: Boolean = false,
    val updatedAt: Long
)

@Entity(tableName = "studio_projects")
data class StudioProjectEntity(
    @PrimaryKey val id: String,
    val name: String,
    val packageId: String,
    val minSdk: Int,
    val targetSdk: Int,
    val architecture: String,
    val templateType: String,
    val enabledSdksCsv: String,
    val schematicJson: String,
    val lastBuildHash: String = "",
    val lastBuildSizeBytes: Long = 0L,
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(
    tableName = "studio_files",
    indices = [Index("projectId")]
)
data class StudioFileEntity(
    @PrimaryKey val id: String,
    val projectId: String = "motor_central_core",
    val name: String,
    val relativePath: String,
    val language: String,
    val content: String,
    val isExecutable: Boolean = false,
    val updatedAt: Long
)

@Entity(
    tableName = "studio_snapshots",
    indices = [Index("fileId")]
)
data class StudioSnapshotEntity(
    @PrimaryKey val id: String,
    val fileId: String,
    val fileName: String,
    val content: String,
    val note: String,
    val createdAt: Long
)

@Entity(tableName = "saved_schematic_templates")
data class SavedSchematicTemplateEntity(
    @PrimaryKey val id: String,
    val title: String,
    val category: String,
    val description: String,
    val schematicJson: String,
    val createdAt: Long
)

@Entity(tableName = "studio_event_history")
data class StudioEventHistoryEntity(
    @PrimaryKey val id: String,
    val category: String,
    val title: String,
    val detail: String,
    val createdAt: Long
)

@Entity(tableName = "app_automation_rules")
data class AppAutomationRuleEntity(
    @PrimaryKey val id: String,
    val targetPackage: String,
    val targetAppName: String,
    val cpuProfile: String,
    val pauseBackgroundSync: Boolean,
    val blockTrackers: Boolean,
    val isEnabled: Boolean,
    val createdAt: Long
)

@Entity(tableName = "server_connectors")
data class ServerConnectorEntity(
    @PrimaryKey val id: String,
    val name: String,
    val category: String,
    val mcpEndpoint: String,
    val skillsSummary: String,
    val isEnabled: Boolean,
    val statusLabel: String,
    val updatedAt: Long
)

@Entity(tableName = "workshop_tools")
data class WorkshopToolEntity(
    @PrimaryKey val id: String,
    val name: String,
    val targetCategory: String,
    val chipset: String,
    val problemDescription: String,
    val pipelineStepsJson: String,
    val scriptContent: String,
    val isPrebuilt: Boolean,
    val isFavorite: Boolean,
    val lastExecutedAt: Long,
    val createdAt: Long
)

@Entity(tableName = "workshop_vault_items")
data class WorkshopVaultItemEntity(
    @PrimaryKey val id: String,
    val fileName: String,
    val folderCategory: String,
    val protocolTag: String,
    val localPath: String,
    val sizeBytes: Long,
    val md5: String,
    val sha256: String,
    val createdAt: Long
)

@Entity(tableName = "workshop_service_logs")
data class WorkshopServiceLogEntity(
    @PrimaryKey val id: String,
    val folioCode: String,
    val deviceCategory: String,
    val deviceModel: String,
    val chipset: String,
    val operationTitle: String,
    val protocolUsed: String,
    val electricalSummary: String,
    val integritySha256: String,
    val resultStatus: String,
    val details: String,
    val durationMs: Long,
    val createdAt: Long
)

@Entity(tableName = "system_audit_logs")
data class SystemAuditLogEntity(
    @PrimaryKey val id: String,
    val folioCode: String,
    val actionType: String,
    val packageName: String,
    val appName: String,
    val privilegeMode: String,
    val commandExecuted: String,
    val sha256: String = "",
    val resultStatus: String,
    val details: String,
    val createdAt: Long
)

@Entity(tableName = "rmee_records")
data class RmeeRecordEntity(
    @PrimaryKey val componentId: String,
    val moduleId: String,
    val componentType: String,
    val installed: Boolean,
    val configured: Boolean,
    val tested: Boolean,
    val loadedInRam: Boolean,
    val ready: Boolean,
    val verificationNote: String,
    val updatedAt: Long
)

@Entity(tableName = "task_continuity_queue")
data class TaskContinuityEntity(
    @PrimaryKey val taskId: String,
    val originModule: String,
    val targetCapability: String,
    val state14: String,
    val idempotencyKey: String,
    val payloadSanitized: String,
    val checkpointJson: String,
    val attempts: Int = 0,
    val lastError: String = "",
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(tableName = "rag_documents")
data class RagDocumentEntity(
    @PrimaryKey val id: String,
    val sourceModule: String,
    val title: String,
    val sourceCitation: String,
    val contentChunk: String,
    val keywordsCsv: String,
    val isProtectedMemory: Boolean = true,
    val sizeBytes: Long = 0L,
    val createdAt: Long
)

@Entity(tableName = "connection_accounts")
data class ConnectionAccountEntity(
    @PrimaryKey val providerId: String,
    val displayName: String,
    val category: String,
    val authMethod: String,
    val accountLabel: String,
    val status: String,
    val scopesCsv: String,
    val lastTestedAt: Long = 0L,
    val lastError: String = "",
    val updatedAt: Long
)
