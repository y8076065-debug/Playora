package com.example

import com.example.data.local.AdjustmentScope
import com.example.data.local.GameEntity
import com.example.data.local.PlaySessionEntity
import com.example.data.local.SessionSource
import com.example.data.local.TimeAdjustmentEntity
import com.example.data.prefs.WeekStartOption
import com.example.domain.time.DateRangeBounds
import com.example.domain.time.TimeAccountingEngine
import com.example.domain.time.TimeFormatter
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TimeAccountingEngineTest {

    @Test
    fun `normalizeDhm rolls over minutes and hours properly`() {
        val norm = TimeFormatter.normalizeDhm(days = 0, hours = 25, minutes = 90)
        assertEquals(1L, norm.days)
        assertEquals(2L, norm.hours)
        assertEquals(30L, norm.minutes)
        assertEquals((26L * 3600L) + (30L * 60L), norm.totalSeconds)
        assertEquals("1d 2h 30m", TimeFormatter.formatFull(norm.totalSeconds))
    }

    @Test
    fun `formatFull handles zero, sub-minute, and very large lifetime totals`() {
        assertEquals("0m", TimeFormatter.formatFull(0L))
        assertEquals("< 1m", TimeFormatter.formatFull(45L))
        assertEquals("42m", TimeFormatter.formatFull(42L * 60L))
        val largeSecs = TimeFormatter.normalizeDhm(128, 14, 32).totalSeconds
        assertEquals("128d 14h 32m", TimeFormatter.formatFull(largeSecs))
    }

    @Test
    fun `session crossing midnight splits accurately across both local days`() {
        val zone = ZoneId.of("UTC")
        val day1 = LocalDate.of(2026, 6, 10)
        val start = day1.atTime(23, 30).atZone(zone).toInstant().toEpochMilli()
        val duration = 3600L // 1 hour -> 30m on June 10, 30m on June 11
        val session = PlaySessionEntity(
            id = 1L,
            gameId = 1L,
            startEpochMillis = start,
            endEpochMillis = start + duration * 1000L,
            durationSeconds = duration,
            source = SessionSource.AUTOMATIC,
            timeZoneId = zone.id
        )

        val split = TimeAccountingEngine.splitSessionByLocalDay(session, zone)
        assertEquals(1800L, split[day1])
        assertEquals(1800L, split[day1.plusDays(1)])
        assertEquals(duration, split.values.sum())
    }

    @Test
    fun `dst transition preserves exact elapsed seconds with no negative values`() {
        val zone = ZoneId.of("America/New_York")
        // Spring forward: 2026-03-08 02:00 jumps to 03:00 (23-hour day)
        val springDay = LocalDate.of(2026, 3, 7)
        val start = springDay.atTime(23, 0).atZone(zone).toInstant().toEpochMilli()
        val duration = 4L * 3600L // 4 elapsed hours across midnight and DST gap
        val session = PlaySessionEntity(
            id = 2L,
            gameId = 1L,
            startEpochMillis = start,
            endEpochMillis = start + duration * 1000L,
            durationSeconds = duration,
            source = SessionSource.AUTOMATIC,
            timeZoneId = zone.id
        )

        val split = TimeAccountingEngine.splitSessionByLocalDay(session, zone)
        assertEquals(3600L, split[springDay])
        assertEquals(3L * 3600L, split[springDay.plusDays(1)])
        assertTrue(split.values.all { it >= 0L })
        assertEquals(duration, split.values.sum())
    }

    @Test
    fun `lifetime baseline and period adjustments do not double-count or fabricate daily entries`() {
        val zone = ZoneId.of("UTC")
        val today = LocalDate.of(2026, 8, 12) // Wednesday
        val game = GameEntity(id = 1L, name = "Chrono")
        val session = PlaySessionEntity(
            id = 1L,
            gameId = 1L,
            startEpochMillis = today.atTime(15, 0).atZone(zone).toInstant().toEpochMilli(),
            endEpochMillis = today.atTime(16, 0).atZone(zone).toInstant().toEpochMilli(),
            durationSeconds = 3600L,
            source = SessionSource.MANUAL,
            timeZoneId = zone.id
        )
        val baseline = TimeAdjustmentEntity(
            id = 1L,
            gameId = 1L,
            scope = AdjustmentScope.LIFETIME_BASELINE,
            durationSeconds = 10L * 3600L,
            note = "Prior Steam hours"
        )
        val datedAdj = TimeAdjustmentEntity(
            id = 2L,
            gameId = 1L,
            scope = AdjustmentScope.DATED,
            periodStartEpochDay = today.minusDays(1).toEpochDay(),
            periodEndEpochDay = today.minusDays(1).toEpochDay(),
            durationSeconds = 1800L,
            note = "Yesterday handheld"
        )
        val weekPeriodAdj = TimeAdjustmentEntity(
            id = 3L,
            gameId = 1L,
            scope = AdjustmentScope.WEEK_PERIOD,
            periodStartEpochDay = LocalDate.of(2026, 8, 10).toEpochDay(),
            periodEndEpochDay = LocalDate.of(2026, 8, 16).toEpochDay(),
            durationSeconds = 7200L,
            note = "Unallocated week time"
        )

        val summary = TimeAccountingEngine.summarizeGame(
            game = game,
            sessions = listOf(session),
            adjustments = listOf(baseline, datedAdj, weekPeriodAdj),
            today = today,
            weekStart = WeekStartOption.MONDAY,
            range = DateRangeBounds(today.minusDays(6), today, "Last 7 days"),
            fallbackZone = zone
        )

        assertEquals(3600L, summary.todaySeconds)
        assertEquals(1800L, summary.yesterdaySeconds)
        assertEquals(3600L + 1800L + 7200L, summary.thisWeekSeconds)
        assertEquals(3600L + 1800L + 7200L + 36000L, summary.lifetimeSeconds)
        assertEquals(36000L, summary.lifetimeBaselineSeconds)
        assertEquals(3600L + 1800L, summary.datedRangeSeconds)
        assertEquals(7200L, summary.periodAdjustmentsInRangeSeconds)

        val dailyMap = TimeAccountingEngine.buildDailyMap(listOf(session), listOf(baseline, datedAdj, weekPeriodAdj), zone)
        assertEquals(3600L, dailyMap[today]?.totalSeconds)
        assertEquals(1800L, dailyMap[today.minusDays(1)]?.totalSeconds)
        // Week-only and lifetime baseline must NOT appear in dailyMap
        assertEquals(2, dailyMap.size)
    }

    @Test
    fun `overlap detection catches intersecting intervals for same game only`() {
        val existing = listOf(
            PlaySessionEntity(
                id = 10L,
                gameId = 1L,
                startEpochMillis = 1_000_000L,
                endEpochMillis = 2_000_000L,
                durationSeconds = 1000L,
                source = SessionSource.AUTOMATIC,
                timeZoneId = "UTC"
            ),
            PlaySessionEntity(
                id = 11L,
                gameId = 2L,
                startEpochMillis = 1_000_000L,
                endEpochMillis = 2_000_000L,
                durationSeconds = 1000L,
                source = SessionSource.AUTOMATIC,
                timeZoneId = "UTC"
            )
        )

        val overlapping = TimeAccountingEngine.findOverlappingSessions(
            gameId = 1L,
            startMillis = 1_500_000L,
            endMillis = 2_500_000L,
            existingSessions = existing
        )
        assertEquals(1, overlapping.size)
        assertEquals(10L, overlapping.first().id)

        val nonOverlapping = TimeAccountingEngine.findOverlappingSessions(
            gameId = 1L,
            startMillis = 2_000_000L,
            endMillis = 3_000_000L,
            existingSessions = existing
        )
        assertEquals(0, nonOverlapping.size)
    }

    @Test
    fun `empty dataset produces safe zero global summary`() {
        val summary = TimeAccountingEngine.summarizeGlobal(
            games = emptyList(),
            sessions = emptyList(),
            adjustments = emptyList(),
            today = LocalDate.of(2026, 8, 12),
            weekStart = WeekStartOption.MONDAY
        )
        assertEquals(0L, summary.lifetimeSeconds)
        assertEquals(0L, summary.todaySeconds)
        assertEquals(0, summary.totalSessionsCount)
        assertEquals(0, summary.activeGamesCount)
    }
}
