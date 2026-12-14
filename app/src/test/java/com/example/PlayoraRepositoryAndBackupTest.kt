package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.backup.BackupExportManager
import com.example.data.local.AdjustmentScope
import com.example.data.local.PlayoraDatabase
import com.example.data.local.TrackingConfidence
import com.example.data.prefs.WeekStartOption
import com.example.data.repo.PlayoraRepository
import com.example.domain.time.TimeAccountingEngine
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PlayoraRepositoryAndBackupTest {

    private lateinit var db: PlayoraDatabase
    private lateinit var repo: PlayoraRepository

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = PlayoraDatabase.createInMemory(context)
        repo = PlayoraRepository(db)
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun `game crud, archive preserves history, and session edit-delete recalculates`() = runTest {
        val gameId = repo.addGame(
            name = "Celeste",
            packageName = null,
            category = "Action",
            platform = "PC",
            coverUri = null,
            notes = "Indie platformer",
            isInstalled = false,
            trackingEnabled = false
        )

        val zone = ZoneId.of("UTC")
        val today = LocalDate.now(zone)
        val start = today.atTime(18, 0).atZone(zone).toInstant().toEpochMilli()
        val sessionId = repo.addManualSession(gameId, start, start + 3600_000L, 3600L, "Chapter 1", zone.id)
        repo.addTimeAdjustment(gameId, AdjustmentScope.LIFETIME_BASELINE, null, null, 7200L, "Prior PC save")

        // Archive game -> history must remain intact
        repo.setArchived(gameId, true)
        val games = repo.getAllGamesOnce()
        val sessions = repo.getAllSessionsOnce()
        val adjustments = repo.getAllAdjustmentsOnce()

        val summaryAfterArchive = TimeAccountingEngine.summarizeGlobal(games, sessions, adjustments, today, WeekStartOption.MONDAY, zone)
        assertEquals(0, summaryAfterArchive.activeGamesCount)
        assertEquals(1, summaryAfterArchive.archivedGamesCount)
        assertEquals(10800L, summaryAfterArchive.lifetimeSeconds)

        // Delete session -> recalculates immediately
        val deleted = repo.deleteSession(sessionId)
        assertNotNull(deleted)
        val summaryAfterDelete = TimeAccountingEngine.summarizeGlobal(
            repo.getAllGamesOnce(),
            repo.getAllSessionsOnce(),
            repo.getAllAdjustmentsOnce(),
            today,
            WeekStartOption.MONDAY,
            zone
        )
        assertEquals(7200L, summaryAfterDelete.lifetimeSeconds)
        assertEquals(0, summaryAfterDelete.totalSessionsCount)

        // Undo restore session
        repo.restoreSession(deleted!!)
        assertEquals(1, repo.getAllSessionsOnce().size)
    }

    @Test
    fun `automatic active session prevents duplicates for same game`() = runTest {
        val gameId = repo.addGame("Hades", "com.example.hades", "Action", "Android", null, "", true, true)
        val id1 = repo.recordAutomaticSessionTransaction(
            gameId = gameId,
            startEpochMillis = 100_000L,
            endEpochMillis = null,
            durationSeconds = 120L,
            confidence = TrackingConfidence.ESTIMATED,
            timeZoneId = "UTC",
            isActive = true,
            monotonicStartMillis = 5000L,
            note = "Running"
        )
        val id2 = repo.recordAutomaticSessionTransaction(
            gameId = gameId,
            startEpochMillis = 101_000L,
            endEpochMillis = null,
            durationSeconds = 300L,
            confidence = TrackingConfidence.ESTIMATED,
            timeZoneId = "UTC",
            isActive = true,
            monotonicStartMillis = 5000L,
            note = "Still running"
        )

        assertEquals(id1, id2)
        val active = repo.getActiveSessions()
        assertEquals(1, active.size)
        assertEquals(300L, active.first().durationSeconds)
    }

    @Test
    fun `json backup and csv export round-trip preserves all records and detects duplicates on merge`() = runTest {
        val gameId = repo.addGame("Hollow Knight", null, "Adventure", "PC", null, "Hallownest", false, false)
        val start = System.currentTimeMillis() - 3600_000L
        repo.addManualSession(gameId, start, start + 1800_000L, 1800L, "Greenpath")
        repo.addTimeAdjustment(gameId, AdjustmentScope.LIFETIME_BASELINE, null, null, 36000L, "Previous run")

        val games = repo.getAllGamesOnce()
        val sessions = repo.getAllSessionsOnce()
        val adjustments = repo.getAllAdjustmentsOnce()

        val json = BackupExportManager.buildJsonBackup(games, sessions, adjustments)
        val csv = BackupExportManager.buildCsvExport(games, sessions, adjustments)
        assertTrue(csv.contains("Hollow Knight"))
        assertTrue(csv.contains("SESSION"))
        assertTrue(csv.contains("ADJUSTMENT"))

        // Preview against existing data -> should flag 1 duplicate game & 1 duplicate session
        val previewRes = BackupExportManager.parseAndValidateJson(json, games, sessions)
        assertTrue(previewRes.isSuccess)
        val preview = previewRes.getOrThrow()
        assertEquals(1, preview.gamesCount)
        assertEquals(1, preview.sessionsCount)
        assertEquals(1, preview.adjustmentsCount)
        assertEquals(1, preview.possibleDuplicateGames)
        assertEquals(1, preview.possibleDuplicateSessions)

        // Merge should skip duplicates
        val mergeMsg = BackupExportManager.applyImport(repo, preview, replaceExisting = false).getOrThrow()
        assertTrue(mergeMsg.contains("Merged 0 new games"))
        assertEquals(1, repo.getAllGamesOnce().size)
        assertEquals(1, repo.getAllSessionsOnce().size)

        // Reset and Replace restore -> recovers all 3 records
        repo.resetAllData()
        assertEquals(0, repo.getAllGamesOnce().size)
        BackupExportManager.applyImport(repo, preview, replaceExisting = true).getOrThrow()
        assertEquals(1, repo.getAllGamesOnce().size)
        assertEquals(1, repo.getAllSessionsOnce().size)
        assertEquals(1, repo.getAllAdjustmentsOnce().size)
    }
}
