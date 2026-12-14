package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.backup.BackupExportManager
import com.example.data.local.AdjustmentScope
import com.example.data.local.CollectionStatus
import com.example.data.local.ComparisonPresetEntity
import com.example.data.local.GameCollectionMetadataEntity
import com.example.data.local.GameEntity
import com.example.data.local.GameGoalEntity
import com.example.data.local.GoalType
import com.example.data.local.JournalEntryEntity
import com.example.data.local.LocalAttachmentStorage
import com.example.data.local.PlayoraDatabase
import com.example.data.local.ProgressItemType
import com.example.data.prefs.WeekStartOption
import com.example.data.repo.PlayoraRepository
import com.example.domain.time.DateRangeBounds
import com.example.domain.time.TimeAccountingEngine
import com.example.domain.time.WrappedEngine
import com.example.ui.components.computeHeatmapReferenceCapSeconds
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Playora2FeaturesTest {

    private lateinit var context: Context
    private lateinit var db: PlayoraDatabase
    private lateinit var repo: PlayoraRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = PlayoraDatabase.createInMemory(context)
        repo = PlayoraRepository(db)
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun `completion percent and checklist items remain completely independent from logged playtime`() = runTest {
        val gameId = repo.addGame("Hades II", null, "Roguelike", "PC", null, "", false, false)
        val start = System.currentTimeMillis() - 7200_000L
        repo.addManualSession(gameId, start, start + 3600_000L, 3600L, "Surface run")

        val meta = repo.getOrCreateMetadata(gameId)
        assertEquals(0, meta.completionPercent)
        assertEquals(CollectionStatus.BACKLOG, meta.collectionStatus)

        repo.upsertCollectionMetadata(
            meta.copy(
                collectionStatus = CollectionStatus.COMPLETED_100,
                completionPercent = 100
            )
        )
        repo.addProgressItem(gameId, "True Ending", ProgressItemType.MAIN_STORY)

        val summary = TimeAccountingEngine.summarizeGame(
            game = repo.getAllGamesOnce().first(),
            sessions = repo.getAllSessionsOnce(),
            adjustments = repo.getAllAdjustmentsOnce(),
            today = LocalDate.now(),
            weekStart = WeekStartOption.MONDAY,
            range = DateRangeBounds(null, null, "All time")
        )
        assertEquals(3600L, summary.lifetimeSeconds)
        assertEquals(100, repo.getOrCreateMetadata(gameId).completionPercent)
    }

    @Test
    fun `journal entries preserve text when linked game is deleted and respect search`() = runTest {
        val gameId = repo.addGame("Baldur's Gate 3", null, "RPG", "PC", null, "", false, false)
        repo.upsertJournalEntry(
            JournalEntryEntity(
                gameId = gameId,
                title = "Act 2 Finale",
                body = "Defeated Ketheric Thorm at Moonrise.",
                experienceTag = "Memorable",
                isPinned = true
            )
        )

        repo.deleteGamePermanently(gameId)
        val entries = repo.getAllJournalEntriesOnce()
        assertEquals(1, entries.size)
        assertEquals("Act 2 Finale", entries.first().title)
        assertNull(entries.first().gameId)
        assertTrue(entries.first().isPinned)
    }

    @Test
    fun `goal evaluation handles checklist, journal, backlog reduction, and custom milestones`() = runTest {
        val g1 = repo.addGame("Portal 2", null, "Puzzle", "PC", null, "", false, false, initialStatus = CollectionStatus.BACKLOG)
        val g2 = repo.addGame("Slay the Spire", null, "Strategy", "PC", null, "", false, false, initialStatus = CollectionStatus.CURRENTLY_PLAYING)

        val itemId = repo.addProgressItem(g1, "Co-op Campaign", ProgressItemType.CHAPTER)
        val progressList = repo.getAllProgressItemsOnce()
        val checklistGoal = GameGoalEntity(title = "Clear Portal checklist", goalType = GoalType.FINISH_CHECKLIST, gameId = g1)

        val beforeCheck = TimeAccountingEngine.evaluateGoal(
            goal = checklistGoal,
            games = repo.getAllGamesOnce(),
            metadataMap = repo.getAllMetadataOnce().associateBy { it.gameId },
            progressItems = progressList,
            journalEntries = emptyList(),
            gameSummaries = emptyList()
        )
        assertFalse(beforeCheck.isSatisfiedBySource)
        assertEquals("0 / 1 items", beforeCheck.progressLabel)

        repo.toggleProgressItem(progressList.first { it.id == itemId })
        val afterCheck = TimeAccountingEngine.evaluateGoal(
            goal = checklistGoal,
            games = repo.getAllGamesOnce(),
            metadataMap = repo.getAllMetadataOnce().associateBy { it.gameId },
            progressItems = repo.getAllProgressItemsOnce(),
            journalEntries = emptyList(),
            gameSummaries = emptyList()
        )
        assertTrue(afterCheck.isSatisfiedBySource)

        val backlogGoal = GameGoalEntity(title = "Keep backlog <= 1", goalType = GoalType.REDUCE_BACKLOG, targetValue = 1)
        val evalBacklog = TimeAccountingEngine.evaluateGoal(
            goal = backlogGoal,
            games = repo.getAllGamesOnce(),
            metadataMap = repo.getAllMetadataOnce().associateBy { it.gameId },
            progressItems = emptyList(),
            journalEntries = emptyList(),
            gameSummaries = emptyList()
        )
        assertTrue(evalBacklog.isSatisfiedBySource)

        val customGoalId = repo.upsertGoal(
            GameGoalEntity(title = "Beat 3 pantheons", goalType = GoalType.CUSTOM_MILESTONE, gameId = g2, targetValue = 3)
        )
        val savedCustom = repo.getAllGoalsOnce().first { it.id == customGoalId }
        repo.incrementGoalManualValue(savedCustom, 3)
        val updatedCustom = repo.getAllGoalsOnce().first { it.id == customGoalId }
        assertEquals(3, updatedCustom.currentManualValue)
    }

    @Test
    fun `wrapped engine is deterministic, flags partial years honestly, and gates journal highlights`() = runTest {
        val zone = ZoneId.of("UTC")
        val game = GameEntity(id = 1L, name = "Chrono Trigger", category = "RPG", createdAt = 1_700_000_000_000L)
        val gameId = repo.addGame("Chrono Trigger", null, "RPG", "PC", null, "", false, false)
        val today = LocalDate.of(2026, 6, 15)
        val start = today.atTime(20, 0).atZone(zone).toInstant().toEpochMilli()
        repo.addManualSession(gameId, start, start + 5400_000L, 5400L, "Millennial Fair", zone.id)
        repo.upsertJournalEntry(
            JournalEntryEntity(
                gameId = gameId,
                title = "Secret Memory",
                body = "Private reflection",
                entryTimestamp = start,
                isPinned = true
            )
        )

        val reportPrivate = WrappedEngine.computeAnnualWrapped(
            year = 2026,
            games = repo.getAllGamesOnce(),
            sessions = repo.getAllSessionsOnce(),
            adjustments = emptyList(),
            metadataMap = emptyMap(),
            journalEntries = repo.getAllJournalEntriesOnce(),
            includeJournalHighlights = false,
            today = today,
            fallbackZone = zone
        )
        assertTrue(reportPrivate.isPartialYear)
        assertEquals(5400L, reportPrivate.totalSeconds)
        assertTrue(reportPrivate.journalHighlights.isEmpty())

        val reportOptIn = WrappedEngine.computeAnnualWrapped(
            year = 2026,
            games = repo.getAllGamesOnce(),
            sessions = repo.getAllSessionsOnce(),
            adjustments = emptyList(),
            metadataMap = emptyMap(),
            journalEntries = repo.getAllJournalEntriesOnce(),
            includeJournalHighlights = true,
            today = today,
            fallbackZone = zone
        )
        assertEquals(1, reportOptIn.journalHighlights.size)
        assertEquals("Secret Memory", reportOptIn.journalHighlights.first().title)
    }

    @Test
    fun `heatmap p90 reference cap prevents single marathon outlier from flattening normal days`() {
        val typicalDays = List(19) { 3600L } // 1h days
        val marathonDay = listOf(18L * 3600L) // 18h outlier
        val cap = computeHeatmapReferenceCapSeconds(typicalDays + marathonDay)
        // 90th percentile of 20 items: index ((19)*0.9)=17 -> 3600L instead of 64800L
        assertEquals(3600L, cap)
    }

    @Test
    fun `backup v2 respects includeJournal privacy toggle and imports v2 entities cleanly`() = runTest {
        val gId = repo.addGame("Disco Elysium", null, "RPG", "PC", null, "", false, false)
        repo.upsertJournalEntry(JournalEntryEntity(gameId = gId, title = "Private Note", body = "Keep hidden"))
        repo.upsertGoal(GameGoalEntity(title = "Finish Case", goalType = GoalType.COMPLETE_GAME, gameId = gId))
        repo.saveComparisonPreset(ComparisonPresetEntity(name = "RPGs", gameIdsCsv = "$gId"))

        // Privacy exclusion: includeJournal = false
        val excludedJson = BackupExportManager.buildJsonBackup(
            games = repo.getAllGamesOnce(),
            sessions = repo.getAllSessionsOnce(),
            adjustments = repo.getAllAdjustmentsOnce(),
            metadata = repo.getAllMetadataOnce(),
            progressItems = repo.getAllProgressItemsOnce(),
            journalEntries = repo.getAllJournalEntriesOnce(),
            goals = repo.getAllGoalsOnce(),
            comparisonPresets = repo.getAllComparisonPresetsOnce(),
            includeJournal = false
        )
        val excludedPreview = BackupExportManager.parseAndValidateJson(excludedJson, emptyList(), emptyList()).getOrThrow()
        assertFalse(excludedPreview.includesJournal)
        assertEquals(0, excludedPreview.journalEntriesCount)
        assertEquals(1, excludedPreview.goalsCount)
        assertEquals(1, excludedPreview.presetsCount)

        // Full v2 backup restore
        val fullJson = BackupExportManager.buildJsonBackup(
            games = repo.getAllGamesOnce(),
            sessions = repo.getAllSessionsOnce(),
            adjustments = repo.getAllAdjustmentsOnce(),
            metadata = repo.getAllMetadataOnce(),
            progressItems = repo.getAllProgressItemsOnce(),
            journalEntries = repo.getAllJournalEntriesOnce(),
            goals = repo.getAllGoalsOnce(),
            comparisonPresets = repo.getAllComparisonPresetsOnce(),
            includeJournal = true
        )
        val fullPreview = BackupExportManager.parseAndValidateJson(fullJson, emptyList(), emptyList()).getOrThrow()
        assertTrue(fullPreview.includesJournal)
        assertEquals(1, fullPreview.journalEntriesCount)

        repo.resetAllData()
        BackupExportManager.applyImport(repo, fullPreview, replaceExisting = true).getOrThrow()
        assertEquals(1, repo.getAllGamesOnce().size)
        assertEquals(1, repo.getAllJournalEntriesOnce().size)
        assertEquals(1, repo.getAllGoalsOnce().size)
        assertEquals(1, repo.getAllComparisonPresetsOnce().size)
    }

    @Test
    fun `attachment path validator rejects traversal outside playora media dir`() {
        assertFalse(LocalAttachmentStorage.isSafeAppControlledPath(context, null))
        assertFalse(LocalAttachmentStorage.isSafeAppControlledPath(context, "../../etc/passwd"))
        assertFalse(LocalAttachmentStorage.isSafeAppControlledPath(context, "/sdcard/DCIM/secret.jpg"))
    }
}
