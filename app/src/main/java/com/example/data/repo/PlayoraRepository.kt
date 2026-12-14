package com.example.data.repo

import androidx.room.withTransaction
import com.example.data.local.AdjustmentScope
import com.example.data.local.CollectionStatus
import com.example.data.local.ComparisonPresetEntity
import com.example.data.local.GameCollectionMetadataEntity
import com.example.data.local.GameEntity
import com.example.data.local.GameGoalEntity
import com.example.data.local.GameProgressItemEntity
import com.example.data.local.GoalStatus
import com.example.data.local.JournalEntryEntity
import com.example.data.local.PlaySessionEntity
import com.example.data.local.PlayoraDatabase
import com.example.data.local.ProgressItemType
import com.example.data.local.SessionSource
import com.example.data.local.TimeAdjustmentEntity
import com.example.data.local.TrackingCheckpointEntity
import com.example.data.local.TrackingConfidence
import com.example.data.local.WidgetConfigurationEntity
import com.example.domain.time.TimeAccountingEngine
import com.example.domain.time.TimeFormatter
import com.example.ui.theme.ChartPalette
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.Flow

class PlayoraRepository(
    private val db: PlayoraDatabase
) {
    private val gameDao = db.gameDao()
    private val sessionDao = db.playSessionDao()
    private val adjustmentDao = db.timeAdjustmentDao()
    private val checkpointDao = db.trackingCheckpointDao()
    private val metadataDao = db.gameCollectionMetadataDao()
    private val progressItemDao = db.gameProgressItemDao()
    private val journalDao = db.journalEntryDao()
    private val goalDao = db.gameGoalDao()
    private val presetDao = db.comparisonPresetDao()
    private val widgetConfigDao = db.widgetConfigurationDao()

    val gamesFlow: Flow<List<GameEntity>> = gameDao.observeAllGames()
    val sessionsFlow: Flow<List<PlaySessionEntity>> = sessionDao.observeAllSessions()
    val adjustmentsFlow: Flow<List<TimeAdjustmentEntity>> = adjustmentDao.observeAllAdjustments()
    val checkpointFlow: Flow<TrackingCheckpointEntity?> = checkpointDao.observeCheckpoint()
    val metadataFlow: Flow<List<GameCollectionMetadataEntity>> = metadataDao.observeAllMetadata()
    val progressItemsFlow: Flow<List<GameProgressItemEntity>> = progressItemDao.observeAllProgressItems()
    val journalEntriesFlow: Flow<List<JournalEntryEntity>> = journalDao.observeAllJournalEntries()
    val goalsFlow: Flow<List<GameGoalEntity>> = goalDao.observeAllGoals()
    val comparisonPresetsFlow: Flow<List<ComparisonPresetEntity>> = presetDao.observeAllPresets()
    val widgetConfigsFlow: Flow<List<WidgetConfigurationEntity>> = widgetConfigDao.observeAllWidgetConfigs()

    fun observeGame(gameId: Long): Flow<GameEntity?> = gameDao.observeGame(gameId)
    fun observeSessionsForGame(gameId: Long): Flow<List<PlaySessionEntity>> = sessionDao.observeSessionsForGame(gameId)
    fun observeAdjustmentsForGame(gameId: Long): Flow<List<TimeAdjustmentEntity>> = adjustmentDao.observeAdjustmentsForGame(gameId)

    suspend fun getAllGamesOnce(): List<GameEntity> = gameDao.getAllGamesOnce()
    suspend fun getAllSessionsOnce(): List<PlaySessionEntity> = sessionDao.getAllSessionsOnce()
    suspend fun getAllAdjustmentsOnce(): List<TimeAdjustmentEntity> = adjustmentDao.getAllAdjustmentsOnce()
    suspend fun getCheckpoint(): TrackingCheckpointEntity? = checkpointDao.getCheckpoint()
    suspend fun getAllMetadataOnce(): List<GameCollectionMetadataEntity> = metadataDao.getAllMetadataOnce()
    suspend fun getAllProgressItemsOnce(): List<GameProgressItemEntity> = progressItemDao.getAllProgressItemsOnce()
    suspend fun getAllJournalEntriesOnce(): List<JournalEntryEntity> = journalDao.getAllJournalEntriesOnce()
    suspend fun getAllGoalsOnce(): List<GameGoalEntity> = goalDao.getAllGoalsOnce()
    suspend fun getAllComparisonPresetsOnce(): List<ComparisonPresetEntity> = presetDao.getAllPresetsOnce()
    suspend fun getAllWidgetConfigsOnce(): List<WidgetConfigurationEntity> = widgetConfigDao.getAllWidgetConfigsOnce()
    suspend fun getWidgetConfig(appWidgetId: Int): WidgetConfigurationEntity? = widgetConfigDao.getWidgetConfig(appWidgetId)

    suspend fun upsertCheckpoint(checkpoint: TrackingCheckpointEntity) {
        checkpointDao.upsertCheckpoint(checkpoint)
    }

    suspend fun addGame(
        name: String,
        packageName: String?,
        category: String,
        platform: String,
        coverUri: String?,
        notes: String,
        isInstalled: Boolean,
        trackingEnabled: Boolean,
        accentColorHex: Long? = null,
        initialStatus: CollectionStatus = CollectionStatus.BACKLOG,
        developer: String = "",
        publisher: String = "",
        releaseYear: Int? = null,
        description: String = "",
        personalRating: Float? = null,
        tagsCsv: String = ""
    ): Long = db.withTransaction {
        val trimmed = name.trim()
        require(trimmed.isNotEmpty()) { "Game name cannot be empty." }
        val existingCount = gameDao.getAllGamesOnce().size
        val chosenColor = accentColorHex ?: ChartPalette[existingCount % ChartPalette.size].value.toLong()
        val now = System.currentTimeMillis()
        val newId = gameDao.insertGame(
            GameEntity(
                name = trimmed,
                packageName = packageName?.takeIf { it.isNotBlank() },
                category = category.ifBlank { "Other" },
                platform = platform.ifBlank { "Android" },
                coverUri = coverUri,
                accentColorHex = chosenColor,
                notes = notes.trim(),
                isInstalled = isInstalled,
                isFavourite = false,
                isArchived = false,
                trackingEnabled = trackingEnabled && !packageName.isNullOrBlank(),
                createdAt = now,
                updatedAt = now
            )
        )
        metadataDao.upsertMetadata(
            GameCollectionMetadataEntity(
                gameId = newId,
                collectionStatus = initialStatus,
                completionPercent = if (initialStatus == CollectionStatus.COMPLETED_100) 100 else 0,
                personalRating = personalRating,
                developer = developer.trim(),
                publisher = publisher.trim(),
                releaseYear = releaseYear,
                description = description.trim(),
                tagsCsv = tagsCsv.trim(),
                updatedAt = now
            )
        )
        newId
    }

    suspend fun updateGame(game: GameEntity) {
        gameDao.updateGame(game.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun upsertCollectionMetadata(metadata: GameCollectionMetadataEntity) {
        val clamped = metadata.copy(
            completionPercent = metadata.completionPercent.coerceIn(0, 100),
            personalRating = metadata.personalRating?.coerceIn(0.5f, 10f),
            updatedAt = System.currentTimeMillis()
        )
        metadataDao.upsertMetadata(clamped)
    }

    suspend fun getOrCreateMetadata(gameId: Long): GameCollectionMetadataEntity {
        return metadataDao.getMetadataForGame(gameId)
            ?: GameCollectionMetadataEntity(gameId = gameId)
    }

    suspend fun setFavourite(gameId: Long, favourite: Boolean) {
        gameDao.setFavourite(gameId, favourite, System.currentTimeMillis())
    }

    suspend fun setArchived(gameId: Long, archived: Boolean) {
        gameDao.setArchived(gameId, archived, System.currentTimeMillis())
    }

    suspend fun setTrackingEnabled(gameId: Long, enabled: Boolean) {
        gameDao.setTrackingEnabled(gameId, enabled, System.currentTimeMillis())
    }

    suspend fun deleteGamePermanently(gameId: Long) {
        gameDao.deleteGameById(gameId)
    }

    suspend fun findGameByPackage(packageName: String): GameEntity? =
        gameDao.getGameByPackage(packageName)

    suspend fun getTrackedPackageGames(): List<GameEntity> =
        gameDao.getTrackedPackageGames()

    suspend fun syncInstalledStatus(installedPackages: Set<String>) {
        val games = gameDao.getAllGamesOnce()
        val now = System.currentTimeMillis()
        db.withTransaction {
            for (g in games) {
                val pkg = g.packageName ?: continue
                val installedNow = pkg in installedPackages
                if (g.isInstalled != installedNow) {
                    gameDao.setInstalled(g.id, installedNow, now)
                }
            }
        }
    }

    // ==================== PROGRESS CHECKLIST ====================

    suspend fun addProgressItem(
        gameId: Long,
        title: String,
        itemType: ProgressItemType
    ): Long {
        val trimmed = title.trim()
        require(trimmed.isNotEmpty()) { "Checklist item title cannot be empty." }
        val existing = progressItemDao.getProgressItemsForGame(gameId)
        val nextOrder = (existing.maxOfOrNull { it.sortOrder } ?: -1) + 1
        val now = System.currentTimeMillis()
        return progressItemDao.insertProgressItem(
            GameProgressItemEntity(
                gameId = gameId,
                title = trimmed,
                itemType = itemType,
                isCompleted = false,
                sortOrder = nextOrder,
                createdAt = now,
                updatedAt = now
            )
        )
    }

    suspend fun toggleProgressItem(item: GameProgressItemEntity) {
        progressItemDao.updateProgressItem(
            item.copy(
                isCompleted = !item.isCompleted,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteProgressItem(itemId: Long) {
        progressItemDao.deleteProgressItemById(itemId)
    }

    // ==================== JOURNAL ====================

    suspend fun upsertJournalEntry(entry: JournalEntryEntity): Long {
        val now = System.currentTimeMillis()
        val clean = entry.copy(
            title = entry.title.trim().ifEmpty { "Untitled Session Note" },
            body = entry.body.trim(),
            experienceTag = entry.experienceTag.trim(),
            tagsCsv = entry.tagsCsv.trim(),
            updatedAt = now,
            createdAt = if (entry.id == 0L) now else entry.createdAt
        )
        return journalDao.insertJournalEntry(clean)
    }

    suspend fun toggleJournalPinned(entry: JournalEntryEntity) {
        journalDao.updateJournalEntry(
            entry.copy(
                isPinned = !entry.isPinned,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteJournalEntry(entryId: Long) {
        journalDao.deleteJournalEntryById(entryId)
    }

    // ==================== GOALS ====================

    suspend fun upsertGoal(goal: GameGoalEntity): Long {
        val now = System.currentTimeMillis()
        val clean = goal.copy(
            title = goal.title.trim(),
            description = goal.description.trim(),
            targetValue = goal.targetValue.coerceAtLeast(1),
            currentManualValue = goal.currentManualValue.coerceAtLeast(0),
            updatedAt = now,
            createdAt = if (goal.id == 0L) now else goal.createdAt
        )
        require(clean.title.isNotEmpty()) { "Goal title cannot be empty." }
        return goalDao.insertGoal(clean)
    }

    suspend fun setGoalStatus(goal: GameGoalEntity, status: GoalStatus) {
        goalDao.updateGoal(goal.copy(status = status, updatedAt = System.currentTimeMillis()))
    }

    suspend fun incrementGoalManualValue(goal: GameGoalEntity, delta: Int) {
        val next = (goal.currentManualValue + delta).coerceAtLeast(0)
        val nextStatus = if (next >= goal.targetValue && goal.status == GoalStatus.ACTIVE) {
            GoalStatus.COMPLETED
        } else {
            goal.status
        }
        goalDao.updateGoal(
            goal.copy(
                currentManualValue = next,
                status = nextStatus,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteGoal(goalId: Long) {
        goalDao.deleteGoalById(goalId)
    }

    // ==================== COMPARISON PRESETS & WIDGET CONFIG ====================

    suspend fun saveComparisonPreset(preset: ComparisonPresetEntity): Long {
        val now = System.currentTimeMillis()
        return presetDao.insertPreset(
            preset.copy(
                name = preset.name.trim(),
                updatedAt = now,
                createdAt = if (preset.id == 0L) now else preset.createdAt
            )
        )
    }

    suspend fun deleteComparisonPreset(presetId: Long) {
        presetDao.deletePresetById(presetId)
    }

    suspend fun upsertWidgetConfig(config: WidgetConfigurationEntity) {
        widgetConfigDao.upsertWidgetConfig(config.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun deleteWidgetConfig(appWidgetId: Int) {
        widgetConfigDao.deleteWidgetConfig(appWidgetId)
    }

    // ==================== SESSIONS & ADJUSTMENTS ====================

    suspend fun addManualSession(
        gameId: Long,
        startEpochMillis: Long,
        endEpochMillis: Long,
        durationSeconds: Long,
        note: String?,
        timeZoneId: String = ZoneId.systemDefault().id
    ): Long {
        require(durationSeconds > 0L) { "Session duration must be greater than 0 minutes." }
        require(endEpochMillis >= startEpochMillis) { "End time must be after start time." }
        val now = System.currentTimeMillis()
        return sessionDao.insertSession(
            PlaySessionEntity(
                gameId = gameId,
                startEpochMillis = startEpochMillis,
                endEpochMillis = endEpochMillis,
                durationSeconds = durationSeconds,
                source = SessionSource.MANUAL,
                confidence = TrackingConfidence.EXACT,
                timeZoneId = timeZoneId,
                isActive = false,
                monotonicStartMillis = null,
                note = note?.trim()?.takeIf { it.isNotEmpty() },
                createdAt = now,
                updatedAt = now
            )
        )
    }

    suspend fun updateSession(session: PlaySessionEntity) {
        require(session.durationSeconds >= 0L) { "Session duration cannot be negative." }
        sessionDao.updateSession(session.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun correctSession(
        sessionId: Long,
        newStartEpochMillis: Long,
        newEndEpochMillis: Long,
        newDurationSeconds: Long,
        newNote: String?
    ) {
        val existing = sessionDao.getSessionById(sessionId) ?: return
        require(newDurationSeconds > 0L) { "Corrected duration must be greater than zero." }
        sessionDao.updateSession(
            existing.copy(
                startEpochMillis = newStartEpochMillis,
                endEpochMillis = newEndEpochMillis,
                durationSeconds = newDurationSeconds,
                confidence = TrackingConfidence.USER_CORRECTED,
                isActive = false,
                note = newNote?.trim()?.takeIf { it.isNotEmpty() },
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteSession(sessionId: Long): PlaySessionEntity? {
        val existing = sessionDao.getSessionById(sessionId) ?: return null
        sessionDao.deleteSessionById(sessionId)
        return existing
    }

    suspend fun restoreSession(session: PlaySessionEntity): Long {
        return sessionDao.insertSession(session.copy(id = 0L, updatedAt = System.currentTimeMillis()))
    }

    suspend fun findOverlappingSessions(
        gameId: Long,
        startEpochMillis: Long,
        endEpochMillis: Long,
        excludeSessionId: Long? = null
    ): List<PlaySessionEntity> {
        val existing = sessionDao.getSessionsForGameOnce(gameId)
        return TimeAccountingEngine.findOverlappingSessions(
            gameId = gameId,
            startMillis = startEpochMillis,
            endMillis = endEpochMillis,
            existingSessions = existing,
            excludeSessionId = excludeSessionId
        )
    }

    suspend fun addTimeAdjustment(
        gameId: Long,
        scope: AdjustmentScope,
        periodStart: LocalDate?,
        periodEnd: LocalDate?,
        durationSeconds: Long,
        note: String
    ): Long {
        require(durationSeconds > 0L) { "Adjustment duration must be greater than zero." }
        val now = System.currentTimeMillis()
        return adjustmentDao.insertAdjustment(
            TimeAdjustmentEntity(
                gameId = gameId,
                scope = scope,
                periodStartEpochDay = periodStart?.toEpochDay(),
                periodEndEpochDay = (periodEnd ?: periodStart)?.toEpochDay(),
                durationSeconds = durationSeconds,
                note = note.trim(),
                sourceLabel = "Manual import",
                createdAt = now,
                updatedAt = now
            )
        )
    }

    suspend fun updateTimeAdjustment(adjustment: TimeAdjustmentEntity) {
        require(adjustment.durationSeconds > 0L) { "Adjustment duration must be greater than zero." }
        adjustmentDao.updateAdjustment(
            adjustment.copy(
                sourceLabel = "Edited",
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteTimeAdjustment(adjustmentId: Long): TimeAdjustmentEntity? {
        val existing = adjustmentDao.getAdjustmentById(adjustmentId) ?: return null
        adjustmentDao.deleteAdjustmentById(adjustmentId)
        return existing
    }

    suspend fun restoreTimeAdjustment(adjustment: TimeAdjustmentEntity): Long {
        return adjustmentDao.insertAdjustment(adjustment.copy(id = 0L, updatedAt = System.currentTimeMillis()))
    }

    suspend fun recordAutomaticSessionTransaction(
        gameId: Long,
        startEpochMillis: Long,
        endEpochMillis: Long?,
        durationSeconds: Long,
        confidence: TrackingConfidence,
        timeZoneId: String,
        isActive: Boolean,
        monotonicStartMillis: Long?,
        note: String?
    ): Long = db.withTransaction {
        val existingForGame = sessionDao.getSessionsForGameOnce(gameId)
        val activeForGame = existingForGame.firstOrNull { it.isActive }

        if (isActive && activeForGame != null) {
            val updated = activeForGame.copy(
                durationSeconds = maxOf(activeForGame.durationSeconds, durationSeconds),
                confidence = confidence,
                monotonicStartMillis = activeForGame.monotonicStartMillis ?: monotonicStartMillis,
                updatedAt = System.currentTimeMillis()
            )
            sessionDao.updateSession(updated)
            return@withTransaction activeForGame.id
        }

        val duplicate = existingForGame.firstOrNull { s ->
            s.source == SessionSource.AUTOMATIC &&
                kotlin.math.abs(s.startEpochMillis - startEpochMillis) <= 5_000L
        }
        if (duplicate != null) {
            val updated = duplicate.copy(
                endEpochMillis = endEpochMillis ?: duplicate.endEpochMillis,
                durationSeconds = maxOf(duplicate.durationSeconds, durationSeconds),
                isActive = isActive,
                confidence = confidence,
                note = note ?: duplicate.note,
                updatedAt = System.currentTimeMillis()
            )
            sessionDao.updateSession(updated)
            return@withTransaction duplicate.id
        }

        val now = System.currentTimeMillis()
        sessionDao.insertSession(
            PlaySessionEntity(
                gameId = gameId,
                startEpochMillis = startEpochMillis,
                endEpochMillis = endEpochMillis,
                durationSeconds = durationSeconds.coerceAtLeast(0L),
                source = SessionSource.AUTOMATIC,
                confidence = confidence,
                timeZoneId = timeZoneId,
                isActive = isActive,
                monotonicStartMillis = monotonicStartMillis,
                note = note,
                createdAt = now,
                updatedAt = now
            )
        )
    }

    suspend fun finalizeActiveSession(
        sessionId: Long,
        endEpochMillis: Long,
        durationSeconds: Long,
        confidence: TrackingConfidence,
        note: String? = null
    ) = db.withTransaction {
        val existing = sessionDao.getSessionById(sessionId) ?: return@withTransaction
        sessionDao.updateSession(
            existing.copy(
                endEpochMillis = endEpochMillis,
                durationSeconds = durationSeconds.coerceAtLeast(0L),
                isActive = false,
                confidence = confidence,
                note = note ?: existing.note,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun getActiveSessions(): List<PlaySessionEntity> = sessionDao.getActiveSessions()

    // ==================== BACKUP RESTORE / MERGE (v1 & v2) ====================

    suspend fun replaceAllData(
        games: List<GameEntity>,
        sessions: List<PlaySessionEntity>,
        adjustments: List<TimeAdjustmentEntity>,
        metadata: List<GameCollectionMetadataEntity> = emptyList(),
        progressItems: List<GameProgressItemEntity> = emptyList(),
        journalEntries: List<JournalEntryEntity> = emptyList(),
        goals: List<GameGoalEntity> = emptyList(),
        presets: List<ComparisonPresetEntity> = emptyList(),
        widgetConfigs: List<WidgetConfigurationEntity> = emptyList()
    ) = db.withTransaction {
        checkpointDao.clearCheckpoint()
        widgetConfigDao.deleteAllWidgetConfigs()
        presetDao.deleteAllPresets()
        goalDao.deleteAllGoals()
        journalDao.deleteAllJournalEntries()
        progressItemDao.deleteAllProgressItems()
        metadataDao.deleteAllMetadata()
        adjustmentDao.deleteAllAdjustments()
        sessionDao.deleteAllSessions()
        gameDao.deleteAllGames()

        val oldToNewGameId = mutableMapOf<Long, Long>()
        for (g in games) {
            val newId = gameDao.insertGame(g.copy(id = 0L))
            oldToNewGameId[g.id] = newId
        }
        for (s in sessions) {
            val mappedGameId = oldToNewGameId[s.gameId] ?: continue
            sessionDao.insertSession(s.copy(id = 0L, gameId = mappedGameId, isActive = false))
        }
        for (a in adjustments) {
            val mappedGameId = oldToNewGameId[a.gameId] ?: continue
            adjustmentDao.insertAdjustment(a.copy(id = 0L, gameId = mappedGameId))
        }
        for (m in metadata) {
            val mappedGameId = oldToNewGameId[m.gameId] ?: continue
            metadataDao.upsertMetadata(m.copy(gameId = mappedGameId))
        }
        for (p in progressItems) {
            val mappedGameId = oldToNewGameId[p.gameId] ?: continue
            progressItemDao.insertProgressItem(p.copy(id = 0L, gameId = mappedGameId))
        }
        for (j in journalEntries) {
            val mappedGameId = j.gameId?.let { oldToNewGameId[it] }
            journalDao.insertJournalEntry(j.copy(id = 0L, gameId = mappedGameId))
        }
        for (goal in goals) {
            val mappedGameId = goal.gameId?.let { oldToNewGameId[it] }
            goalDao.insertGoal(goal.copy(id = 0L, gameId = mappedGameId))
        }
        for (preset in presets) {
            val mappedIds = preset.gameIdsCsv.split(",")
                .mapNotNull { it.trim().toLongOrNull() }
                .mapNotNull { oldToNewGameId[it] }
            if (mappedIds.isNotEmpty()) {
                presetDao.insertPreset(preset.copy(id = 0L, gameIdsCsv = mappedIds.joinToString(",")))
            }
        }
        for (wc in widgetConfigs) {
            val mappedGameId = wc.selectedGameId?.let { oldToNewGameId[it] }
            widgetConfigDao.upsertWidgetConfig(wc.copy(selectedGameId = mappedGameId))
        }
    }

    suspend fun mergeImportedData(
        games: List<GameEntity>,
        sessions: List<PlaySessionEntity>,
        adjustments: List<TimeAdjustmentEntity>,
        metadata: List<GameCollectionMetadataEntity> = emptyList(),
        progressItems: List<GameProgressItemEntity> = emptyList(),
        journalEntries: List<JournalEntryEntity> = emptyList(),
        goals: List<GameGoalEntity> = emptyList(),
        presets: List<ComparisonPresetEntity> = emptyList()
    ): Pair<Int, Int> = db.withTransaction {
        val existingGames = gameDao.getAllGamesOnce()
        val existingSessions = sessionDao.getAllSessionsOnce()
        val existingAdjustments = adjustmentDao.getAllAdjustmentsOnce()
        val existingMetadataIds = metadataDao.getAllMetadataOnce().map { it.gameId }.toHashSet()
        val existingProgress = progressItemDao.getAllProgressItemsOnce()
        val existingJournals = journalDao.getAllJournalEntriesOnce()
        val existingGoals = goalDao.getAllGoalsOnce()
        val existingPresets = presetDao.getAllPresetsOnce()

        val oldToTargetGameId = mutableMapOf<Long, Long>()
        var addedGames = 0
        var addedRecords = 0

        for (g in games) {
            val match = existingGames.firstOrNull { eg ->
                (!g.packageName.isNullOrBlank() && eg.packageName == g.packageName) ||
                    eg.name.equals(g.name, ignoreCase = true)
            }
            if (match != null) {
                oldToTargetGameId[g.id] = match.id
            } else {
                val newId = gameDao.insertGame(g.copy(id = 0L))
                oldToTargetGameId[g.id] = newId
                addedGames++
            }
        }

        for (s in sessions) {
            val targetGameId = oldToTargetGameId[s.gameId] ?: continue
            val isDup = existingSessions.any { es ->
                es.gameId == targetGameId &&
                    kotlin.math.abs(es.startEpochMillis - s.startEpochMillis) <= 5_000L &&
                    es.durationSeconds == s.durationSeconds
            }
            if (!isDup) {
                sessionDao.insertSession(s.copy(id = 0L, gameId = targetGameId, isActive = false))
                addedRecords++
            }
        }

        for (a in adjustments) {
            val targetGameId = oldToTargetGameId[a.gameId] ?: continue
            val isDup = existingAdjustments.any { ea ->
                ea.gameId == targetGameId &&
                    ea.scope == a.scope &&
                    ea.periodStartEpochDay == a.periodStartEpochDay &&
                    ea.durationSeconds == a.durationSeconds
            }
            if (!isDup) {
                adjustmentDao.insertAdjustment(a.copy(id = 0L, gameId = targetGameId))
                addedRecords++
            }
        }

        for (m in metadata) {
            val targetGameId = oldToTargetGameId[m.gameId] ?: continue
            if (targetGameId !in existingMetadataIds) {
                metadataDao.upsertMetadata(m.copy(gameId = targetGameId))
                existingMetadataIds.add(targetGameId)
                addedRecords++
            }
        }

        for (p in progressItems) {
            val targetGameId = oldToTargetGameId[p.gameId] ?: continue
            val isDup = existingProgress.any { ep ->
                ep.gameId == targetGameId && ep.title.equals(p.title, ignoreCase = true)
            }
            if (!isDup) {
                progressItemDao.insertProgressItem(p.copy(id = 0L, gameId = targetGameId))
                addedRecords++
            }
        }

        for (j in journalEntries) {
            val targetGameId = j.gameId?.let { oldToTargetGameId[it] }
            val isDup = existingJournals.any { ej ->
                ej.title == j.title && kotlin.math.abs(ej.entryTimestamp - j.entryTimestamp) <= 5_000L
            }
            if (!isDup) {
                journalDao.insertJournalEntry(j.copy(id = 0L, gameId = targetGameId))
                addedRecords++
            }
        }

        for (goal in goals) {
            val targetGameId = goal.gameId?.let { oldToTargetGameId[it] }
            val isDup = existingGoals.any { eg ->
                eg.title.equals(goal.title, ignoreCase = true) && eg.goalType == goal.goalType
            }
            if (!isDup) {
                goalDao.insertGoal(goal.copy(id = 0L, gameId = targetGameId))
                addedRecords++
            }
        }

        for (preset in presets) {
            val mappedIds = preset.gameIdsCsv.split(",")
                .mapNotNull { it.trim().toLongOrNull() }
                .mapNotNull { oldToTargetGameId[it] }
            if (mappedIds.isNotEmpty() && existingPresets.none { it.name.equals(preset.name, ignoreCase = true) }) {
                presetDao.insertPreset(preset.copy(id = 0L, gameIdsCsv = mappedIds.joinToString(",")))
                addedRecords++
            }
        }

        addedGames to addedRecords
    }

    suspend fun resetAllData() = db.withTransaction {
        checkpointDao.clearCheckpoint()
        widgetConfigDao.deleteAllWidgetConfigs()
        presetDao.deleteAllPresets()
        goalDao.deleteAllGoals()
        journalDao.deleteAllJournalEntries()
        progressItemDao.deleteAllProgressItems()
        metadataDao.deleteAllMetadata()
        adjustmentDao.deleteAllAdjustments()
        sessionDao.deleteAllSessions()
        gameDao.deleteAllGames()
    }

    suspend fun insertDemoData() = db.withTransaction {
        if (gameDao.getAllGamesOnce().any { it.isDemo }) return@withTransaction
        val now = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)

        val g1 = gameDao.insertGame(
            GameEntity(
                name = "Stardew Valley (Demo)",
                category = "Simulation",
                platform = "Android",
                accentColorHex = ChartPalette[0].value.toLong(),
                notes = "Sample preview entry — safe to remove anytime",
                isFavourite = true,
                trackingEnabled = false,
                isDemo = true,
                createdAt = now,
                updatedAt = now
            )
        )
        val g2 = gameDao.insertGame(
            GameEntity(
                name = "Hollow Knight (Demo)",
                category = "Adventure",
                platform = "PC",
                accentColorHex = ChartPalette[1].value.toLong(),
                notes = "Sample preview entry — safe to remove anytime",
                trackingEnabled = false,
                isDemo = true,
                createdAt = now,
                updatedAt = now
            )
        )
        val g3 = gameDao.insertGame(
            GameEntity(
                name = "Balatro (Demo)",
                category = "Strategy",
                platform = "Android",
                accentColorHex = ChartPalette[2].value.toLong(),
                notes = "Sample preview entry — safe to remove anytime",
                trackingEnabled = false,
                isDemo = true,
                createdAt = now,
                updatedAt = now
            )
        )

        metadataDao.upsertMetadata(
            GameCollectionMetadataEntity(
                gameId = g1,
                collectionStatus = CollectionStatus.CURRENTLY_PLAYING,
                completionPercent = 65,
                personalRating = 9.5f,
                developer = "ConcernedApe",
                releaseYear = 2016,
                hasConventionalEnding = false,
                startedAtEpochDay = today.minusDays(20).toEpochDay(),
                tagsCsv = "cozy, farming, sandbox",
                updatedAt = now
            )
        )
        metadataDao.upsertMetadata(
            GameCollectionMetadataEntity(
                gameId = g2,
                collectionStatus = CollectionStatus.COMPLETED,
                completionPercent = 92,
                personalRating = 9.8f,
                developer = "Team Cherry",
                releaseYear = 2017,
                startedAtEpochDay = today.minusDays(45).toEpochDay(),
                completedAtEpochDay = today.minusDays(5).toEpochDay(),
                tagsCsv = "metroidvania, indie",
                updatedAt = now
            )
        )
        metadataDao.upsertMetadata(
            GameCollectionMetadataEntity(
                gameId = g3,
                collectionStatus = CollectionStatus.CURRENTLY_PLAYING,
                completionPercent = 40,
                personalRating = 9.0f,
                developer = "LocalThunk",
                releaseYear = 2024,
                hasConventionalEnding = false,
                tagsCsv = "roguelike, deckbuilder",
                updatedAt = now
            )
        )

        progressItemDao.insertProgressItem(
            GameProgressItemEntity(
                gameId = g2,
                title = "Restore Community Center / Main Story",
                itemType = ProgressItemType.MAIN_STORY,
                isCompleted = true,
                sortOrder = 0
            )
        )
        progressItemDao.insertProgressItem(
            GameProgressItemEntity(
                gameId = g2,
                title = "Pantheon Challenge",
                itemType = ProgressItemType.SIDE_CONTENT,
                isCompleted = false,
                sortOrder = 1
            )
        )

        val demoSessions = listOf(
            Triple(g1, today to 5400L, 19),
            Triple(g3, today to 2700L, 13),
            Triple(g2, today.minusDays(1) to 7200L, 20),
            Triple(g1, today.minusDays(2) to 4500L, 18),
            Triple(g3, today.minusDays(3) to 3600L, 21),
            Triple(g2, today.minusDays(5) to 8100L, 17),
            Triple(g1, today.minusDays(6) to 6300L, 16)
        )
        for ((gId, dateDur, hour) in demoSessions) {
            val (date, dur) = dateDur
            val start = date.atTime(hour, 0).atZone(zone).toInstant().toEpochMilli()
            sessionDao.insertSession(
                PlaySessionEntity(
                    gameId = gId,
                    startEpochMillis = start,
                    endEpochMillis = start + dur * 1000L,
                    durationSeconds = dur,
                    source = SessionSource.MANUAL,
                    confidence = TrackingConfidence.EXACT,
                    timeZoneId = zone.id,
                    note = "Sample demo session"
                )
            )
        }
        adjustmentDao.insertAdjustment(
            TimeAdjustmentEntity(
                gameId = g2,
                scope = AdjustmentScope.LIFETIME_BASELINE,
                durationSeconds = TimeFormatter.normalizeDhm(2, 4, 30).totalSeconds,
                note = "Sample prior PC playtime baseline",
                sourceLabel = "Demo baseline"
            )
        )
    }

    suspend fun removeDemoData() = db.withTransaction {
        gameDao.deleteDemoGames()
    }
}
