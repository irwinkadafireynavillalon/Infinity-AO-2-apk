package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        ChatSessionEntity::class,
        ChatMessageEntity::class,
        AssistantMemoryEntity::class,
        AssistantRuleEntity::class,
        AssistantSkillEntity::class,
        BrowserBookmarkEntity::class,
        BrowserHistoryEntity::class,
        BrowserDownloadEntity::class,
        BrowserSitePermissionEntity::class,
        StudioProjectEntity::class,
        StudioFileEntity::class,
        StudioSnapshotEntity::class,
        SavedSchematicTemplateEntity::class,
        StudioEventHistoryEntity::class,
        AppAutomationRuleEntity::class,
        ServerConnectorEntity::class,
        WorkshopToolEntity::class,
        WorkshopVaultItemEntity::class,
        WorkshopServiceLogEntity::class,
        SystemAuditLogEntity::class,
        RmeeRecordEntity::class,
        TaskContinuityEntity::class,
        RagDocumentEntity::class,
        ConnectionAccountEntity::class
    ],
    version = 7,
    exportSchema = false
)
abstract class InfinityDatabase : RoomDatabase() {
    abstract fun infinityDao(): InfinityDao

    companion object {
        @Volatile
        private var INSTANCE: InfinityDatabase? = null

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `rmee_records` (
                        `componentId` TEXT NOT NULL,
                        `moduleId` TEXT NOT NULL,
                        `componentType` TEXT NOT NULL,
                        `installed` INTEGER NOT NULL,
                        `configured` INTEGER NOT NULL,
                        `tested` INTEGER NOT NULL,
                        `loadedInRam` INTEGER NOT NULL,
                        `ready` INTEGER NOT NULL,
                        `verificationNote` TEXT NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`componentId`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `task_continuity_queue` (
                        `taskId` TEXT NOT NULL,
                        `originModule` TEXT NOT NULL,
                        `targetCapability` TEXT NOT NULL,
                        `state14` TEXT NOT NULL,
                        `idempotencyKey` TEXT NOT NULL,
                        `payloadSanitized` TEXT NOT NULL,
                        `checkpointJson` TEXT NOT NULL,
                        `attempts` INTEGER NOT NULL,
                        `lastError` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`taskId`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `rag_documents` (
                        `id` TEXT NOT NULL,
                        `sourceModule` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `sourceCitation` TEXT NOT NULL,
                        `contentChunk` TEXT NOT NULL,
                        `keywordsCsv` TEXT NOT NULL,
                        `isProtectedMemory` INTEGER NOT NULL,
                        `sizeBytes` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `connection_accounts` (
                        `providerId` TEXT NOT NULL,
                        `displayName` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `authMethod` TEXT NOT NULL,
                        `accountLabel` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `scopesCsv` TEXT NOT NULL,
                        `lastTestedAt` INTEGER NOT NULL,
                        `lastError` TEXT NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`providerId`)
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): InfinityDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    InfinityDatabase::class.java,
                    "infinity_aos.db"
                )
                    .addMigrations(MIGRATION_6_7)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
