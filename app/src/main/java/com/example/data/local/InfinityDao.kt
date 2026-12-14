package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface InfinityDao {
    @Query("SELECT * FROM chat_sessions ORDER BY isPinned DESC, updatedAt DESC")
    fun observeSessions(): Flow<List<ChatSessionEntity>>

    @Query("SELECT * FROM chat_sessions WHERE id = :sessionId LIMIT 1")
    suspend fun getSessionById(sessionId: String): ChatSessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSession(session: ChatSessionEntity)

    @Query("DELETE FROM chat_sessions WHERE id = :sessionId")
    suspend fun deleteSession(sessionId: String)

    @Query("DELETE FROM chat_sessions")
    suspend fun clearAllSessions()

    @Query("SELECT * FROM chat_messages WHERE sessionId = :sessionId ORDER BY createdAt ASC")
    fun observeMessages(sessionId: String): Flow<List<ChatMessageEntity>>

    @Query("SELECT * FROM chat_messages WHERE sessionId = :sessionId ORDER BY createdAt ASC")
    suspend fun getMessagesOnce(sessionId: String): List<ChatMessageEntity>

    @Query("SELECT DISTINCT sessionId FROM chat_messages WHERE text LIKE '%' || :query || '%'")
    suspend fun findSessionIdsContainingText(query: String): List<String>

    @Query("DELETE FROM chat_messages WHERE sessionId = :sessionId AND createdAt > :afterCreatedAt")
    suspend fun deleteMessagesAfter(sessionId: String, afterCreatedAt: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: ChatMessageEntity)

    // Assistant Memory, Rules & Native Skills
    @Query("SELECT * FROM assistant_memories ORDER BY isPinned DESC, updatedAt DESC")
    fun observeAssistantMemories(): Flow<List<AssistantMemoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAssistantMemory(memory: AssistantMemoryEntity)

    @Query("DELETE FROM assistant_memories WHERE id = :id")
    suspend fun deleteAssistantMemory(id: String)

    @Query("SELECT COUNT(*) FROM assistant_memories")
    suspend fun countAssistantMemories(): Int

    @Query("SELECT * FROM assistant_rules ORDER BY createdAt DESC")
    fun observeAssistantRules(): Flow<List<AssistantRuleEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAssistantRule(rule: AssistantRuleEntity)

    @Query("DELETE FROM assistant_rules WHERE id = :id")
    suspend fun deleteAssistantRule(id: String)

    @Query("SELECT COUNT(*) FROM assistant_rules")
    suspend fun countAssistantRules(): Int

    @Query("SELECT * FROM assistant_skills ORDER BY isBuiltIn DESC, name ASC")
    fun observeAssistantSkills(): Flow<List<AssistantSkillEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAssistantSkill(skill: AssistantSkillEntity)

    @Query("DELETE FROM assistant_skills WHERE id = :id")
    suspend fun deleteAssistantSkill(id: String)

    @Query("SELECT COUNT(*) FROM assistant_skills")
    suspend fun countAssistantSkills(): Int

    // Browser Bookmarks, History, Downloads & Per-Site Permissions
    @Query("SELECT * FROM browser_bookmarks ORDER BY folderName ASC, createdAt DESC")
    fun observeBrowserBookmarks(): Flow<List<BrowserBookmarkEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBrowserBookmark(bookmark: BrowserBookmarkEntity)

    @Query("DELETE FROM browser_bookmarks WHERE id = :id")
    suspend fun deleteBrowserBookmark(id: String)

    @Query("SELECT * FROM browser_history ORDER BY visitedAt DESC LIMIT 500")
    fun observeBrowserHistory(): Flow<List<BrowserHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBrowserHistory(entry: BrowserHistoryEntity)

    @Query("DELETE FROM browser_history")
    suspend fun clearBrowserHistory()

    @Query("SELECT * FROM browser_downloads ORDER BY createdAt DESC")
    fun observeBrowserDownloads(): Flow<List<BrowserDownloadEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBrowserDownload(download: BrowserDownloadEntity)

    @Query("DELETE FROM browser_downloads WHERE id = :id")
    suspend fun deleteBrowserDownload(id: String)

    @Query("SELECT * FROM browser_site_permissions ORDER BY domain ASC")
    fun observeBrowserSitePermissions(): Flow<List<BrowserSitePermissionEntity>>

    @Query("SELECT * FROM browser_site_permissions WHERE domain = :domain LIMIT 1")
    suspend fun getBrowserSitePermission(domain: String): BrowserSitePermissionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBrowserSitePermission(perm: BrowserSitePermissionEntity)

    @Query("DELETE FROM browser_site_permissions")
    suspend fun clearBrowserSitePermissions()

    @Query("SELECT * FROM studio_projects ORDER BY updatedAt DESC")
    fun observeProjects(): Flow<List<StudioProjectEntity>>

    @Query("SELECT * FROM studio_projects WHERE id = :projectId LIMIT 1")
    suspend fun getProjectById(projectId: String): StudioProjectEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProject(project: StudioProjectEntity)

    @Query("DELETE FROM studio_projects WHERE id = :projectId")
    suspend fun deleteProject(projectId: String)

    @Query("DELETE FROM studio_files WHERE projectId = :projectId")
    suspend fun deleteFilesByProject(projectId: String)

    @Query("SELECT COUNT(*) FROM studio_projects")
    suspend fun countProjects(): Int

    @Query("SELECT * FROM studio_files WHERE projectId = :projectId ORDER BY relativePath ASC")
    fun observeStudioFilesByProject(projectId: String): Flow<List<StudioFileEntity>>

    @Query("SELECT * FROM studio_files WHERE projectId = :projectId ORDER BY relativePath ASC")
    suspend fun getStudioFilesByProjectOnce(projectId: String): List<StudioFileEntity>

    @Query("SELECT * FROM studio_files ORDER BY updatedAt DESC")
    fun observeStudioFiles(): Flow<List<StudioFileEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStudioFile(file: StudioFileEntity)

    @Query("SELECT COUNT(*) FROM studio_files")
    suspend fun countStudioFiles(): Int

    @Query("SELECT * FROM studio_snapshots WHERE fileId = :fileId ORDER BY createdAt DESC LIMIT 20")
    fun observeSnapshots(fileId: String): Flow<List<StudioSnapshotEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSnapshot(snapshot: StudioSnapshotEntity)

    @Query("SELECT * FROM saved_schematic_templates ORDER BY createdAt DESC")
    fun observeSavedTemplates(): Flow<List<SavedSchematicTemplateEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSavedTemplate(template: SavedSchematicTemplateEntity)

    @Query("DELETE FROM saved_schematic_templates WHERE id = :id")
    suspend fun deleteSavedTemplate(id: String)

    @Query("SELECT * FROM studio_event_history ORDER BY createdAt DESC LIMIT 120")
    fun observeEventHistory(): Flow<List<StudioEventHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEventHistory(event: StudioEventHistoryEntity)

    @Query("DELETE FROM studio_event_history")
    suspend fun clearEventHistory()

    @Query("SELECT * FROM app_automation_rules ORDER BY createdAt DESC")
    fun observeAutomationRules(): Flow<List<AppAutomationRuleEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAutomationRule(rule: AppAutomationRuleEntity)

    @Query("DELETE FROM app_automation_rules WHERE id = :ruleId")
    suspend fun deleteAutomationRule(ruleId: String)

    @Query("SELECT * FROM server_connectors ORDER BY name ASC")
    fun observeConnectors(): Flow<List<ServerConnectorEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertConnector(connector: ServerConnectorEntity)

    @Query("SELECT COUNT(*) FROM server_connectors")
    suspend fun countConnectors(): Int

    @Query("SELECT * FROM workshop_tools ORDER BY isFavorite DESC, createdAt DESC")
    fun observeWorkshopTools(): Flow<List<WorkshopToolEntity>>

    @Query("SELECT COUNT(*) FROM workshop_tools")
    suspend fun countWorkshopTools(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWorkshopTool(tool: WorkshopToolEntity)

    @Query("DELETE FROM workshop_tools WHERE id = :id")
    suspend fun deleteWorkshopTool(id: String)

    @Query("SELECT * FROM workshop_vault_items ORDER BY createdAt DESC")
    fun observeWorkshopVaultItems(): Flow<List<WorkshopVaultItemEntity>>

    @Query("SELECT COUNT(*) FROM workshop_vault_items")
    suspend fun countWorkshopVaultItems(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWorkshopVaultItem(item: WorkshopVaultItemEntity)

    @Query("DELETE FROM workshop_vault_items WHERE id = :id")
    suspend fun deleteWorkshopVaultItem(id: String)

    @Query("SELECT * FROM workshop_service_logs ORDER BY createdAt DESC LIMIT 200")
    fun observeWorkshopServiceLogs(): Flow<List<WorkshopServiceLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWorkshopServiceLog(log: WorkshopServiceLogEntity)

    @Query("DELETE FROM workshop_service_logs")
    suspend fun clearWorkshopServiceLogs()

    @Query("SELECT * FROM system_audit_logs ORDER BY createdAt DESC LIMIT 250")
    fun observeSystemAuditLogs(): Flow<List<SystemAuditLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSystemAuditLog(log: SystemAuditLogEntity)

    @Query("DELETE FROM system_audit_logs")
    suspend fun clearSystemAuditLogs()

    // RMEE (Registro Maestro de Estado y Evolución)
    @Query("SELECT * FROM rmee_records ORDER BY moduleId ASC, componentId ASC")
    fun observeRmeeRecords(): Flow<List<RmeeRecordEntity>>

    @Query("SELECT * FROM rmee_records ORDER BY moduleId ASC, componentId ASC")
    suspend fun getRmeeRecordsOnce(): List<RmeeRecordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRmeeRecord(record: RmeeRecordEntity)

    // Task Continuity Queue (Orquestador Central)
    @Query("SELECT * FROM task_continuity_queue ORDER BY updatedAt DESC LIMIT 100")
    fun observeTaskContinuityQueue(): Flow<List<TaskContinuityEntity>>

    @Query("SELECT * FROM task_continuity_queue WHERE state14 NOT IN ('COMPLETED', 'CANCELLED', 'FAILED') ORDER BY updatedAt ASC")
    suspend fun getPendingContinuityTasksOnce(): List<TaskContinuityEntity>

    @Query("SELECT * FROM task_continuity_queue WHERE idempotencyKey = :key LIMIT 1")
    suspend fun getTaskByIdempotencyKey(key: String): TaskContinuityEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTaskContinuity(task: TaskContinuityEntity)

    // Offline RAG Knowledge Base (Protegida por Regla de No Eliminación)
    @Query("SELECT * FROM rag_documents ORDER BY createdAt DESC")
    fun observeRagDocuments(): Flow<List<RagDocumentEntity>>

    @Query("SELECT * FROM rag_documents")
    suspend fun getAllRagDocumentsOnce(): List<RagDocumentEntity>

    @Query("SELECT COUNT(*) FROM rag_documents")
    suspend fun countRagDocuments(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRagDocument(doc: RagDocumentEntity)

    @Query("DELETE FROM rag_documents WHERE id = :id AND isProtectedMemory = 0")
    suspend fun deleteNonProtectedRagDocument(id: String)

    // Centro Universal de Conexiones
    @Query("SELECT * FROM connection_accounts ORDER BY displayName ASC")
    fun observeConnectionAccounts(): Flow<List<ConnectionAccountEntity>>

    @Query("SELECT * FROM connection_accounts ORDER BY displayName ASC")
    suspend fun getConnectionAccountsOnce(): List<ConnectionAccountEntity>

    @Query("SELECT COUNT(*) FROM connection_accounts")
    suspend fun countConnectionAccounts(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertConnectionAccount(account: ConnectionAccountEntity)
}
