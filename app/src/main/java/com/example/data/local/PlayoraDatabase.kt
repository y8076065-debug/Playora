package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        GameEntity::class,
        PlaySessionEntity::class,
        TimeAdjustmentEntity::class,
        TrackingCheckpointEntity::class,
        GameCollectionMetadataEntity::class,
        GameProgressItemEntity::class,
        JournalEntryEntity::class,
        GameGoalEntity::class,
        ComparisonPresetEntity::class,
        WidgetConfigurationEntity::class
    ],
    version = 2,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class PlayoraDatabase : RoomDatabase() {
    abstract fun gameDao(): GameDao
    abstract fun playSessionDao(): PlaySessionDao
    abstract fun timeAdjustmentDao(): TimeAdjustmentDao
    abstract fun trackingCheckpointDao(): TrackingCheckpointDao
    abstract fun gameCollectionMetadataDao(): GameCollectionMetadataDao
    abstract fun gameProgressItemDao(): GameProgressItemDao
    abstract fun journalEntryDao(): JournalEntryDao
    abstract fun gameGoalDao(): GameGoalDao
    abstract fun comparisonPresetDao(): ComparisonPresetDao
    abstract fun widgetConfigurationDao(): WidgetConfigurationDao

    companion object {
        const val DATABASE_NAME = "playora_local.db"

        /**
         * Explicit non-destructive migration from Playora v1 (schema v1) to Playora 2.0 (schema v2).
         * Preserves all existing games, play_sessions, time_adjustments, and tracking_checkpoint rows.
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `game_collection_metadata` (
                        `gameId` INTEGER NOT NULL,
                        `collectionStatus` TEXT NOT NULL DEFAULT 'BACKLOG',
                        `completionPercent` INTEGER NOT NULL DEFAULT 0,
                        `personalRating` REAL,
                        `developer` TEXT NOT NULL DEFAULT '',
                        `publisher` TEXT NOT NULL DEFAULT '',
                        `releaseYear` INTEGER,
                        `description` TEXT NOT NULL DEFAULT '',
                        `tagsCsv` TEXT NOT NULL DEFAULT '',
                        `hasConventionalEnding` INTEGER NOT NULL DEFAULT 1,
                        `startedAtEpochDay` INTEGER,
                        `completedAtEpochDay` INTEGER,
                        `completionNotes` TEXT NOT NULL DEFAULT '',
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`gameId`),
                        FOREIGN KEY(`gameId`) REFERENCES `games`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `game_progress_items` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `gameId` INTEGER NOT NULL,
                        `title` TEXT NOT NULL,
                        `itemType` TEXT NOT NULL,
                        `isCompleted` INTEGER NOT NULL DEFAULT 0,
                        `sortOrder` INTEGER NOT NULL DEFAULT 0,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        FOREIGN KEY(`gameId`) REFERENCES `games`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_game_progress_items_gameId_sortOrder` ON `game_progress_items` (`gameId`, `sortOrder`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `journal_entries` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `gameId` INTEGER,
                        `title` TEXT NOT NULL,
                        `body` TEXT NOT NULL,
                        `entryTimestamp` INTEGER NOT NULL,
                        `experienceTag` TEXT NOT NULL DEFAULT '',
                        `personalRating` REAL,
                        `tagsCsv` TEXT NOT NULL DEFAULT '',
                        `localAttachmentPath` TEXT,
                        `isPinned` INTEGER NOT NULL DEFAULT 0,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        FOREIGN KEY(`gameId`) REFERENCES `games`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_journal_entries_gameId` ON `journal_entries` (`gameId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_journal_entries_entryTimestamp` ON `journal_entries` (`entryTimestamp`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_journal_entries_isPinned` ON `journal_entries` (`isPinned`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `game_goals` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `description` TEXT NOT NULL DEFAULT '',
                        `goalType` TEXT NOT NULL,
                        `gameId` INTEGER,
                        `targetValue` INTEGER NOT NULL DEFAULT 1,
                        `currentManualValue` INTEGER NOT NULL DEFAULT 0,
                        `startEpochDay` INTEGER NOT NULL,
                        `targetEpochDay` INTEGER,
                        `status` TEXT NOT NULL DEFAULT 'ACTIVE',
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        FOREIGN KEY(`gameId`) REFERENCES `games`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_game_goals_gameId` ON `game_goals` (`gameId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_game_goals_status` ON `game_goals` (`status`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `comparison_presets` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `gameIdsCsv` TEXT NOT NULL,
                        `dateRangePreset` TEXT NOT NULL,
                        `customStartEpochDay` INTEGER,
                        `customEndEpochDay` INTEGER,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `widget_configurations` (
                        `appWidgetId` INTEGER NOT NULL,
                        `widgetType` TEXT NOT NULL,
                        `selectedGameId` INTEGER,
                        `showSecondaryStat` INTEGER NOT NULL DEFAULT 1,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`appWidgetId`)
                    )
                    """.trimIndent()
                )
            }
        }

        fun create(context: Context): PlayoraDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                PlayoraDatabase::class.java,
                DATABASE_NAME
            )
                .addMigrations(MIGRATION_1_2)
                // Never use fallbackToDestructiveMigration() — preserve all user history across upgrades.
                .build()
        }

        fun createInMemory(context: Context): PlayoraDatabase {
            return Room.inMemoryDatabaseBuilder(
                context.applicationContext,
                PlayoraDatabase::class.java
            ).allowMainThreadQueries().build()
        }
    }
}
