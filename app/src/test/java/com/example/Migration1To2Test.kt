package com.example

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.CollectionStatus
import com.example.data.local.ComparisonPresetEntity
import com.example.data.local.GameCollectionMetadataEntity
import com.example.data.local.GameGoalEntity
import com.example.data.local.GameProgressItemEntity
import com.example.data.local.GoalType
import com.example.data.local.JournalEntryEntity
import com.example.data.local.PlayoraDatabase
import com.example.data.local.ProgressItemType
import com.example.data.local.WidgetConfigurationEntity
import java.io.File
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Migration1To2Test {

    private lateinit var context: Context
    private val testDbName = "playora_migration_1_2_test.db"

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        context.deleteDatabase(testDbName)
    }

    @After
    fun teardown() {
        context.deleteDatabase(testDbName)
    }

    @Test
    fun `migrate 1 to 2 preserves all v1 rows and validates schema for all 2_0 entities`() = runTest {
        val dbFile: File = context.getDatabasePath(testDbName)
        dbFile.parentFile?.mkdirs()

        // 1. Create an authentic Playora v1 database using SQLite directly
        val helperConfig = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbFile.absolutePath)
            .callback(object : SupportSQLiteOpenHelper.Callback(1) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `games` (
                            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            `name` TEXT NOT NULL,
                            `packageName` TEXT,
                            `category` TEXT NOT NULL,
                            `platform` TEXT NOT NULL,
                            `coverUri` TEXT,
                            `accentColorHex` INTEGER NOT NULL,
                            `notes` TEXT NOT NULL,
                            `isInstalled` INTEGER NOT NULL,
                            `isFavourite` INTEGER NOT NULL,
                            `isArchived` INTEGER NOT NULL,
                            `trackingEnabled` INTEGER NOT NULL,
                            `isDemo` INTEGER NOT NULL,
                            `createdAt` INTEGER NOT NULL,
                            `updatedAt` INTEGER NOT NULL
                        )
                        """.trimIndent()
                    )
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_games_packageName` ON `games` (`packageName`)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_games_isArchived_isFavourite` ON `games` (`isArchived`, `isFavourite`)")

                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `play_sessions` (
                            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            `gameId` INTEGER NOT NULL,
                            `startEpochMillis` INTEGER NOT NULL,
                            `endEpochMillis` INTEGER,
                            `durationSeconds` INTEGER NOT NULL,
                            `source` TEXT NOT NULL,
                            `confidence` TEXT NOT NULL,
                            `timeZoneId` TEXT NOT NULL,
                            `isActive` INTEGER NOT NULL,
                            `monotonicStartMillis` INTEGER,
                            `note` TEXT,
                            `createdAt` INTEGER NOT NULL,
                            `updatedAt` INTEGER NOT NULL,
                            FOREIGN KEY(`gameId`) REFERENCES `games`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                        )
                        """.trimIndent()
                    )
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_play_sessions_gameId_startEpochMillis` ON `play_sessions` (`gameId`, `startEpochMillis`)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_play_sessions_startEpochMillis` ON `play_sessions` (`startEpochMillis`)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_play_sessions_isActive` ON `play_sessions` (`isActive`)")

                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `time_adjustments` (
                            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            `gameId` INTEGER NOT NULL,
                            `scope` TEXT NOT NULL,
                            `periodStartEpochDay` INTEGER,
                            `periodEndEpochDay` INTEGER,
                            `durationSeconds` INTEGER NOT NULL,
                            `note` TEXT NOT NULL,
                            `sourceLabel` TEXT NOT NULL,
                            `createdAt` INTEGER NOT NULL,
                            `updatedAt` INTEGER NOT NULL,
                            FOREIGN KEY(`gameId`) REFERENCES `games`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                        )
                        """.trimIndent()
                    )
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_time_adjustments_gameId_scope` ON `time_adjustments` (`gameId`, `scope`)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_time_adjustments_periodStartEpochDay` ON `time_adjustments` (`periodStartEpochDay`)")

                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `tracking_checkpoint` (
                            `id` INTEGER NOT NULL,
                            `lastProcessedEventMillis` INTEGER NOT NULL,
                            `lastSuccessfulCheckMillis` INTEGER NOT NULL,
                            `activePackageName` TEXT,
                            `activeGameId` INTEGER,
                            `activeSessionId` INTEGER,
                            `lastStatusMessage` TEXT NOT NULL,
                            PRIMARY KEY(`id`)
                        )
                        """.trimIndent()
                    )
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()

        val v1Helper = FrameworkSQLiteOpenHelperFactory().create(helperConfig)
        val v1Db = v1Helper.writableDatabase
        v1Db.execSQL(
            """
            INSERT INTO games (id, name, packageName, category, platform, coverUri, accentColorHex, notes, isInstalled, isFavourite, isArchived, trackingEnabled, isDemo, createdAt, updatedAt)
            VALUES (42, 'Elden Ring', NULL, 'RPG', 'PC', NULL, 4286606560, 'Lands Between', 0, 1, 0, 0, 0, 1700000000000, 1700000000000)
            """.trimIndent()
        )
        v1Db.execSQL(
            """
            INSERT INTO play_sessions (id, gameId, startEpochMillis, endEpochMillis, durationSeconds, source, confidence, timeZoneId, isActive, monotonicStartMillis, note, createdAt, updatedAt)
            VALUES (99, 42, 1700010000000, 1700017200000, 7200, 'MANUAL', 'EXACT', 'UTC', 0, NULL, 'Limgrave', 1700017200000, 1700017200000)
            """.trimIndent()
        )
        v1Db.execSQL(
            """
            INSERT INTO time_adjustments (id, gameId, scope, periodStartEpochDay, periodEndEpochDay, durationSeconds, note, sourceLabel, createdAt, updatedAt)
            VALUES (7, 42, 'LIFETIME_BASELINE', NULL, NULL, 36000, 'Prior save', 'Steam import', 1700005000000, 1700005000000)
            """.trimIndent()
        )
        v1Db.execSQL(
            """
            INSERT INTO tracking_checkpoint (id, lastProcessedEventMillis, lastSuccessfulCheckMillis, activePackageName, activeGameId, activeSessionId, lastStatusMessage)
            VALUES (1, 1700020000000, 1700020000000, NULL, NULL, NULL, 'Ready')
            """.trimIndent()
        )
        v1Db.close()
        v1Helper.close()

        // 2. Open migrated Room v2 database using MIGRATION_1_2 (Room validates exact schema!)
        val migratedDb = Room.databaseBuilder(context, PlayoraDatabase::class.java, testDbName)
            .addMigrations(PlayoraDatabase.MIGRATION_1_2)
            .allowMainThreadQueries()
            .build()

        try {
            // Assert all v1 data and IDs survived cleanly
            val games = migratedDb.gameDao().getAllGamesOnce()
            assertEquals(1, games.size)
            assertEquals(42L, games.first().id)
            assertEquals("Elden Ring", games.first().name)
            assertTrue(games.first().isFavourite)

            val sessions = migratedDb.playSessionDao().getAllSessionsOnce()
            assertEquals(1, sessions.size)
            assertEquals(99L, sessions.first().id)
            assertEquals(7200L, sessions.first().durationSeconds)

            val adjustments = migratedDb.timeAdjustmentDao().getAllAdjustmentsOnce()
            assertEquals(1, adjustments.size)
            assertEquals(7L, adjustments.first().id)
            assertEquals(36000L, adjustments.first().durationSeconds)

            val checkpoint = migratedDb.trackingCheckpointDao().getCheckpoint()
            assertNotNull(checkpoint)
            assertEquals(1700020000000L, checkpoint?.lastProcessedEventMillis)

            // Assert every Playora 2.0 table works cleanly post-migration
            migratedDb.gameCollectionMetadataDao().upsertMetadata(
                GameCollectionMetadataEntity(
                    gameId = 42L,
                    collectionStatus = CollectionStatus.COMPLETED,
                    completionPercent = 95,
                    personalRating = 9.5f,
                    developer = "FromSoftware"
                )
            )
            assertEquals(
                "FromSoftware",
                migratedDb.gameCollectionMetadataDao().getMetadataForGame(42L)?.developer
            )

            migratedDb.gameProgressItemDao().insertProgressItem(
                GameProgressItemEntity(
                    gameId = 42L,
                    title = "Defeat Malenia",
                    itemType = ProgressItemType.ACHIEVEMENT,
                    isCompleted = true
                )
            )
            assertEquals(1, migratedDb.gameProgressItemDao().getProgressItemsForGame(42L).size)

            val journalId = migratedDb.journalEntryDao().insertJournalEntry(
                JournalEntryEntity(
                    gameId = 42L,
                    title = "Beat Stormveil",
                    body = "Finally cleared the castle.",
                    isPinned = true
                )
            )
            assertTrue(journalId > 0L)

            val goalId = migratedDb.gameGoalDao().insertGoal(
                GameGoalEntity(
                    title = "Finish DLC",
                    goalType = GoalType.COMPLETE_GAME,
                    gameId = 42L
                )
            )
            assertTrue(goalId > 0L)

            migratedDb.comparisonPresetDao().insertPreset(
                ComparisonPresetEntity(name = "Souls Run", gameIdsCsv = "42")
            )
            assertEquals(1, migratedDb.comparisonPresetDao().getAllPresetsOnce().size)

            migratedDb.widgetConfigurationDao().upsertWidgetConfig(
                WidgetConfigurationEntity(appWidgetId = 555, widgetType = "FAVOURITE_GAME", selectedGameId = 42L)
            )
            assertEquals(42L, migratedDb.widgetConfigurationDao().getWidgetConfig(555)?.selectedGameId)

            // Verify FK ON DELETE SET NULL preserves journal entry when game is deleted
            migratedDb.gameDao().deleteGameById(42L)
            val journalsAfterDelete = migratedDb.journalEntryDao().getAllJournalEntriesOnce()
            assertEquals(1, journalsAfterDelete.size)
            assertNull(journalsAfterDelete.first().gameId)
        } finally {
            migratedDb.close()
        }
    }
}
