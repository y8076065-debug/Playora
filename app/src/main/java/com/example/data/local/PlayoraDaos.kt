package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface GameDao {
    @Query("SELECT * FROM games ORDER BY name COLLATE NOCASE ASC")
    fun observeAllGames(): Flow<List<GameEntity>>

    @Query("SELECT * FROM games ORDER BY name COLLATE NOCASE ASC")
    suspend fun getAllGamesOnce(): List<GameEntity>

    @Query("SELECT * FROM games WHERE id = :id")
    fun observeGame(id: Long): Flow<GameEntity?>

    @Query("SELECT * FROM games WHERE id = :id")
    suspend fun getGameById(id: Long): GameEntity?

    @Query("SELECT * FROM games WHERE packageName = :packageName LIMIT 1")
    suspend fun getGameByPackage(packageName: String): GameEntity?

    @Query("SELECT * FROM games WHERE packageName IS NOT NULL AND trackingEnabled = 1 AND isArchived = 0")
    suspend fun getTrackedPackageGames(): List<GameEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertGame(game: GameEntity): Long

    @Update
    suspend fun updateGame(game: GameEntity)

    @Query("UPDATE games SET isFavourite = :favourite, updatedAt = :updatedAt WHERE id = :id")
    suspend fun setFavourite(id: Long, favourite: Boolean, updatedAt: Long)

    @Query("UPDATE games SET isArchived = :archived, updatedAt = :updatedAt WHERE id = :id")
    suspend fun setArchived(id: Long, archived: Boolean, updatedAt: Long)

    @Query("UPDATE games SET trackingEnabled = :enabled, updatedAt = :updatedAt WHERE id = :id")
    suspend fun setTrackingEnabled(id: Long, enabled: Boolean, updatedAt: Long)

    @Query("UPDATE games SET isInstalled = :installed, updatedAt = :updatedAt WHERE id = :id")
    suspend fun setInstalled(id: Long, installed: Boolean, updatedAt: Long)

    @Query("DELETE FROM games WHERE id = :id")
    suspend fun deleteGameById(id: Long)

    @Query("DELETE FROM games WHERE isDemo = 1")
    suspend fun deleteDemoGames()

    @Query("DELETE FROM games")
    suspend fun deleteAllGames()
}

@Dao
interface PlaySessionDao {
    @Query("SELECT * FROM play_sessions ORDER BY startEpochMillis DESC")
    fun observeAllSessions(): Flow<List<PlaySessionEntity>>

    @Query("SELECT * FROM play_sessions ORDER BY startEpochMillis DESC")
    suspend fun getAllSessionsOnce(): List<PlaySessionEntity>

    @Query("SELECT * FROM play_sessions WHERE gameId = :gameId ORDER BY startEpochMillis DESC")
    fun observeSessionsForGame(gameId: Long): Flow<List<PlaySessionEntity>>

    @Query("SELECT * FROM play_sessions WHERE gameId = :gameId ORDER BY startEpochMillis DESC")
    suspend fun getSessionsForGameOnce(gameId: Long): List<PlaySessionEntity>

    @Query("SELECT * FROM play_sessions WHERE id = :id")
    suspend fun getSessionById(id: Long): PlaySessionEntity?

    @Query("SELECT * FROM play_sessions WHERE isActive = 1 ORDER BY startEpochMillis DESC")
    suspend fun getActiveSessions(): List<PlaySessionEntity>

    @Query("SELECT * FROM play_sessions WHERE gameId = :gameId AND isActive = 1 LIMIT 1")
    suspend fun getActiveSessionForGame(gameId: Long): PlaySessionEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSession(session: PlaySessionEntity): Long

    @Update
    suspend fun updateSession(session: PlaySessionEntity)

    @Query("DELETE FROM play_sessions WHERE id = :id")
    suspend fun deleteSessionById(id: Long)

    @Query("DELETE FROM play_sessions")
    suspend fun deleteAllSessions()
}

@Dao
interface TimeAdjustmentDao {
    @Query("SELECT * FROM time_adjustments ORDER BY createdAt DESC")
    fun observeAllAdjustments(): Flow<List<TimeAdjustmentEntity>>

    @Query("SELECT * FROM time_adjustments ORDER BY createdAt DESC")
    suspend fun getAllAdjustmentsOnce(): List<TimeAdjustmentEntity>

    @Query("SELECT * FROM time_adjustments WHERE gameId = :gameId ORDER BY createdAt DESC")
    fun observeAdjustmentsForGame(gameId: Long): Flow<List<TimeAdjustmentEntity>>

    @Query("SELECT * FROM time_adjustments WHERE id = :id")
    suspend fun getAdjustmentById(id: Long): TimeAdjustmentEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAdjustment(adjustment: TimeAdjustmentEntity): Long

    @Update
    suspend fun updateAdjustment(adjustment: TimeAdjustmentEntity)

    @Query("DELETE FROM time_adjustments WHERE id = :id")
    suspend fun deleteAdjustmentById(id: Long)

    @Query("DELETE FROM time_adjustments")
    suspend fun deleteAllAdjustments()
}

@Dao
interface TrackingCheckpointDao {
    @Query("SELECT * FROM tracking_checkpoint WHERE id = 1")
    fun observeCheckpoint(): Flow<TrackingCheckpointEntity?>

    @Query("SELECT * FROM tracking_checkpoint WHERE id = 1")
    suspend fun getCheckpoint(): TrackingCheckpointEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCheckpoint(checkpoint: TrackingCheckpointEntity)

    @Query("DELETE FROM tracking_checkpoint")
    suspend fun clearCheckpoint()
}

// ==================== PLAYORA 2.0 DAOs ====================

@Dao
interface GameCollectionMetadataDao {
    @Query("SELECT * FROM game_collection_metadata")
    fun observeAllMetadata(): Flow<List<GameCollectionMetadataEntity>>

    @Query("SELECT * FROM game_collection_metadata")
    suspend fun getAllMetadataOnce(): List<GameCollectionMetadataEntity>

    @Query("SELECT * FROM game_collection_metadata WHERE gameId = :gameId")
    suspend fun getMetadataForGame(gameId: Long): GameCollectionMetadataEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMetadata(metadata: GameCollectionMetadataEntity)

    @Query("DELETE FROM game_collection_metadata")
    suspend fun deleteAllMetadata()
}

@Dao
interface GameProgressItemDao {
    @Query("SELECT * FROM game_progress_items ORDER BY sortOrder ASC, id ASC")
    fun observeAllProgressItems(): Flow<List<GameProgressItemEntity>>

    @Query("SELECT * FROM game_progress_items ORDER BY sortOrder ASC, id ASC")
    suspend fun getAllProgressItemsOnce(): List<GameProgressItemEntity>

    @Query("SELECT * FROM game_progress_items WHERE gameId = :gameId ORDER BY sortOrder ASC, id ASC")
    suspend fun getProgressItemsForGame(gameId: Long): List<GameProgressItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProgressItem(item: GameProgressItemEntity): Long

    @Update
    suspend fun updateProgressItem(item: GameProgressItemEntity)

    @Query("DELETE FROM game_progress_items WHERE id = :id")
    suspend fun deleteProgressItemById(id: Long)

    @Query("DELETE FROM game_progress_items")
    suspend fun deleteAllProgressItems()
}

@Dao
interface JournalEntryDao {
    @Query("SELECT * FROM journal_entries ORDER BY isPinned DESC, entryTimestamp DESC")
    fun observeAllJournalEntries(): Flow<List<JournalEntryEntity>>

    @Query("SELECT * FROM journal_entries ORDER BY isPinned DESC, entryTimestamp DESC")
    suspend fun getAllJournalEntriesOnce(): List<JournalEntryEntity>

    @Query("SELECT * FROM journal_entries WHERE id = :id")
    suspend fun getJournalEntryById(id: Long): JournalEntryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertJournalEntry(entry: JournalEntryEntity): Long

    @Update
    suspend fun updateJournalEntry(entry: JournalEntryEntity)

    @Query("DELETE FROM journal_entries WHERE id = :id")
    suspend fun deleteJournalEntryById(id: Long)

    @Query("DELETE FROM journal_entries")
    suspend fun deleteAllJournalEntries()
}

@Dao
interface GameGoalDao {
    @Query("SELECT * FROM game_goals ORDER BY createdAt DESC")
    fun observeAllGoals(): Flow<List<GameGoalEntity>>

    @Query("SELECT * FROM game_goals ORDER BY createdAt DESC")
    suspend fun getAllGoalsOnce(): List<GameGoalEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGoal(goal: GameGoalEntity): Long

    @Update
    suspend fun updateGoal(goal: GameGoalEntity)

    @Query("DELETE FROM game_goals WHERE id = :id")
    suspend fun deleteGoalById(id: Long)

    @Query("DELETE FROM game_goals")
    suspend fun deleteAllGoals()
}

@Dao
interface ComparisonPresetDao {
    @Query("SELECT * FROM comparison_presets ORDER BY updatedAt DESC")
    fun observeAllPresets(): Flow<List<ComparisonPresetEntity>>

    @Query("SELECT * FROM comparison_presets ORDER BY updatedAt DESC")
    suspend fun getAllPresetsOnce(): List<ComparisonPresetEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPreset(preset: ComparisonPresetEntity): Long

    @Query("DELETE FROM comparison_presets WHERE id = :id")
    suspend fun deletePresetById(id: Long)

    @Query("DELETE FROM comparison_presets")
    suspend fun deleteAllPresets()
}

@Dao
interface WidgetConfigurationDao {
    @Query("SELECT * FROM widget_configurations")
    fun observeAllWidgetConfigs(): Flow<List<WidgetConfigurationEntity>>

    @Query("SELECT * FROM widget_configurations")
    suspend fun getAllWidgetConfigsOnce(): List<WidgetConfigurationEntity>

    @Query("SELECT * FROM widget_configurations WHERE appWidgetId = :appWidgetId")
    suspend fun getWidgetConfig(appWidgetId: Int): WidgetConfigurationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWidgetConfig(config: WidgetConfigurationEntity)

    @Query("DELETE FROM widget_configurations WHERE appWidgetId = :appWidgetId")
    suspend fun deleteWidgetConfig(appWidgetId: Int)

    @Query("DELETE FROM widget_configurations")
    suspend fun deleteAllWidgetConfigs()
}
