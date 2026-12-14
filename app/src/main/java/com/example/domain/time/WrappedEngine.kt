package com.example.domain.time

import com.example.data.local.AdjustmentScope
import com.example.data.local.CollectionStatus
import com.example.data.local.GameCollectionMetadataEntity
import com.example.data.local.GameEntity
import com.example.data.local.JournalEntryEntity
import com.example.data.local.PlaySessionEntity
import com.example.data.local.TimeAdjustmentEntity
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.Month
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

data class WrappedGameRank(
    val game: GameEntity,
    val totalSeconds: Long,
    val sessionCount: Int
)

data class WrappedMonthStat(
    val month: Month,
    val label: String,
    val seconds: Long
)

data class AnnualWrappedReport(
    val year: Int,
    val totalSeconds: Long,
    val datedSessionsSeconds: Long,
    val periodAdjustmentsSeconds: Long,
    val gamesPlayedCount: Int,
    val topGame: WrappedGameRank?,
    val topFiveGames: List<WrappedGameRank>,
    val favouriteGenre: String?,
    val favouriteGenreSeconds: Long,
    val mostActiveMonth: WrappedMonthStat?,
    val mostActiveWeekday: DayOfWeek?,
    val totalSessions: Int,
    val averageSessionSeconds: Long,
    val longestSessionSeconds: Long,
    val longestSessionGameName: String?,
    val newGamesAddedCount: Int,
    val completedGamesCount: Int,
    val completedGameNames: List<String>,
    val monthlyTimeline: List<WrappedMonthStat>,
    val previousYearSeconds: Long?,
    val yearOverYearDeltaSeconds: Long?,
    val isPartialYear: Boolean,
    val coverageDescription: String,
    val journalHighlights: List<JournalEntryEntity>,
    val hasAnyData: Boolean
)

/**
 * Deterministic, reproducible Annual Gaming Wrapped calculator.
 * Uses only real recorded data for the requested calendar year.
 * Never fabricates missing days, never marks an ongoing/partial year as complete,
 * and never includes journal entries unless explicitly opted in.
 */
object WrappedEngine {

    fun availableYears(
        games: List<GameEntity>,
        sessions: List<PlaySessionEntity>,
        adjustments: List<TimeAdjustmentEntity>,
        today: LocalDate = LocalDate.now(),
        fallbackZone: ZoneId = ZoneId.systemDefault()
    ): List<Int> {
        val years = sortedSetOf(today.year)
        sessions.forEach { s ->
            years.add(TimeFormatter.epochMillisToLocalDate(s.startEpochMillis, s.timeZoneId).year)
        }
        adjustments.forEach { adj ->
            adj.periodStartEpochDay?.let { years.add(LocalDate.ofEpochDay(it).year) }
        }
        games.forEach { g ->
            val addedDate = Instant.ofEpochMilli(g.createdAt).atZone(fallbackZone).toLocalDate()
            years.add(addedDate.year)
        }
        return years.toList().sortedDescending()
    }

    fun computeAnnualWrapped(
        year: Int,
        games: List<GameEntity>,
        sessions: List<PlaySessionEntity>,
        adjustments: List<TimeAdjustmentEntity>,
        metadataMap: Map<Long, GameCollectionMetadataEntity>,
        journalEntries: List<JournalEntryEntity>,
        includeJournalHighlights: Boolean,
        today: LocalDate = LocalDate.now(),
        fallbackZone: ZoneId = ZoneId.systemDefault()
    ): AnnualWrappedReport {
        val yearStart = LocalDate.of(year, 1, 1)
        val yearEnd = LocalDate.of(year, 12, 31)
        val gameMap = games.associateBy { it.id }

        val gameTotals = mutableMapOf<Long, Long>()
        val gameSessionCounts = mutableMapOf<Long, Int>()
        val monthTotals = mutableMapOf<Month, Long>()
        val weekdayTotals = mutableMapOf<DayOfWeek, Long>()

        var datedTotal = 0L
        var totalSessions = 0
        var longestSessionSecs = 0L
        var longestSessionGame: String? = null
        var firstActivityDay: LocalDate? = null
        var lastActivityDay: LocalDate? = null

        for (session in sessions) {
            val split = TimeAccountingEngine.splitSessionByLocalDay(session, fallbackZone)
            val secsInYear = split.entries
                .filter { (d, _) -> d.year == year }
                .sumOf { it.value }
            if (secsInYear > 0L) {
                totalSessions++
                gameSessionCounts[session.gameId] = (gameSessionCounts[session.gameId] ?: 0) + 1
                if (secsInYear > longestSessionSecs) {
                    longestSessionSecs = secsInYear
                    longestSessionGame = gameMap[session.gameId]?.name
                }
            }
            for ((d, secs) in split) {
                if (d.year == year && secs > 0L) {
                    datedTotal += secs
                    gameTotals[session.gameId] = (gameTotals[session.gameId] ?: 0L) + secs
                    monthTotals[d.month] = (monthTotals[d.month] ?: 0L) + secs
                    weekdayTotals[d.dayOfWeek] = (weekdayTotals[d.dayOfWeek] ?: 0L) + secs
                    if (firstActivityDay == null || d.isBefore(firstActivityDay)) firstActivityDay = d
                    if (lastActivityDay == null || d.isAfter(lastActivityDay)) lastActivityDay = d
                }
            }
        }

        var periodAdjustmentsSecs = 0L
        for (adj in adjustments) {
            when (adj.scope) {
                AdjustmentScope.LIFETIME_BASELINE -> Unit // Never attributed to a specific calendar year
                AdjustmentScope.DATED -> {
                    val d = adj.periodStartEpochDay?.let { LocalDate.ofEpochDay(it) }
                    if (d != null && d.year == year && adj.durationSeconds > 0L) {
                        datedTotal += adj.durationSeconds
                        gameTotals[adj.gameId] = (gameTotals[adj.gameId] ?: 0L) + adj.durationSeconds
                        monthTotals[d.month] = (monthTotals[d.month] ?: 0L) + adj.durationSeconds
                        weekdayTotals[d.dayOfWeek] = (weekdayTotals[d.dayOfWeek] ?: 0L) + adj.durationSeconds
                        if (firstActivityDay == null || d.isBefore(firstActivityDay)) firstActivityDay = d
                        if (lastActivityDay == null || d.isAfter(lastActivityDay)) lastActivityDay = d
                    }
                }
                AdjustmentScope.WEEK_PERIOD,
                AdjustmentScope.MONTH_PERIOD,
                AdjustmentScope.YEAR_PERIOD -> {
                    if (TimeAccountingEngine.adjustmentAppliesToRange(adj, yearStart, yearEnd) && adj.durationSeconds > 0L) {
                        periodAdjustmentsSecs += adj.durationSeconds
                        gameTotals[adj.gameId] = (gameTotals[adj.gameId] ?: 0L) + adj.durationSeconds
                    }
                }
            }
        }

        val totalSeconds = datedTotal + periodAdjustmentsSecs

        val rankedGames = gameTotals.entries
            .filter { it.value > 0L }
            .mapNotNull { (gId, secs) ->
                val game = gameMap[gId] ?: return@mapNotNull null
                WrappedGameRank(
                    game = game,
                    totalSeconds = secs,
                    sessionCount = gameSessionCounts[gId] ?: 0
                )
            }
            .sortedByDescending { it.totalSeconds }

        val topGame = rankedGames.firstOrNull()
        val topFive = rankedGames.take(5)

        val genreTotals = mutableMapOf<String, Long>()
        for ((gId, secs) in gameTotals) {
            if (secs > 0L) {
                val cat = gameMap[gId]?.category ?: "Other"
                genreTotals[cat] = (genreTotals[cat] ?: 0L) + secs
            }
        }
        val favGenreEntry = genreTotals.maxByOrNull { it.value }

        val timeline = Month.entries.map { m ->
            WrappedMonthStat(
                month = m,
                label = m.getDisplayName(TextStyle.SHORT, Locale.getDefault()),
                seconds = monthTotals[m] ?: 0L
            )
        }
        val mostActiveMonth = timeline.filter { it.seconds > 0L }.maxByOrNull { it.seconds }
        val mostActiveWeekday = weekdayTotals.filterValues { it > 0L }.maxByOrNull { it.value }?.key

        val newGamesAdded = games.count { g ->
            Instant.ofEpochMilli(g.createdAt).atZone(fallbackZone).toLocalDate().year == year
        }

        val completedGames = games.filter { g ->
            val meta = metadataMap[g.id]
            val statusDone = meta?.collectionStatus == CollectionStatus.COMPLETED ||
                meta?.collectionStatus == CollectionStatus.COMPLETED_100
            val completedDay = meta?.completedAtEpochDay?.let { LocalDate.ofEpochDay(it) }
            statusDone && completedDay?.year == year
        }

        // Prior calendar year comparison (strictly using prior year's real data)
        val prevYear = year - 1
        var prevYearSecs = 0L
        var prevYearHasData = false
        for (session in sessions) {
            val split = TimeAccountingEngine.splitSessionByLocalDay(session, fallbackZone)
            val secs = split.entries.filter { it.key.year == prevYear }.sumOf { it.value }
            if (secs > 0L) {
                prevYearSecs += secs
                prevYearHasData = true
            }
        }
        for (adj in adjustments) {
            if (adj.scope != AdjustmentScope.LIFETIME_BASELINE &&
                TimeAccountingEngine.adjustmentAppliesToRange(adj, LocalDate.of(prevYear, 1, 1), LocalDate.of(prevYear, 12, 31))
            ) {
                prevYearSecs += adj.durationSeconds.coerceAtLeast(0L)
                prevYearHasData = true
            }
        }

        val isCurrentYear = year == today.year
        val isPartial = isCurrentYear && (today.monthValue < 12 || today.dayOfMonth < 31) ||
            (firstActivityDay != null && firstActivityDay.monthValue > 1)
        val coverageDesc = buildString {
            if (isCurrentYear) {
                append("Partial year-to-date recap: Jan 1 – ${TimeFormatter.formatShortDate(today)} ($year).")
            } else {
                append("Calendar year $year")
                if (firstActivityDay != null && lastActivityDay != null) {
                    append(" · Activity recorded ${TimeFormatter.formatShortDate(firstActivityDay)} – ${TimeFormatter.formatShortDate(lastActivityDay)}")
                }
            }
            if (periodAdjustmentsSecs > 0L) {
                append(" · Includes ${TimeFormatter.formatCompact(periodAdjustmentsSecs)} period-only entries.")
            }
        }

        val highlights = if (includeJournalHighlights) {
            journalEntries
                .filter { e ->
                    Instant.ofEpochMilli(e.entryTimestamp).atZone(fallbackZone).toLocalDate().year == year
                }
                .sortedWith(compareByDescending<JournalEntryEntity> { it.isPinned }.thenByDescending { it.entryTimestamp })
                .take(4)
        } else emptyList()

        return AnnualWrappedReport(
            year = year,
            totalSeconds = totalSeconds,
            datedSessionsSeconds = datedTotal,
            periodAdjustmentsSeconds = periodAdjustmentsSecs,
            gamesPlayedCount = rankedGames.size,
            topGame = topGame,
            topFiveGames = topFive,
            favouriteGenre = favGenreEntry?.key,
            favouriteGenreSeconds = favGenreEntry?.value ?: 0L,
            mostActiveMonth = mostActiveMonth,
            mostActiveWeekday = mostActiveWeekday,
            totalSessions = totalSessions,
            averageSessionSeconds = if (totalSessions > 0) datedTotal / totalSessions else 0L,
            longestSessionSeconds = longestSessionSecs,
            longestSessionGameName = longestSessionGame,
            newGamesAddedCount = newGamesAdded,
            completedGamesCount = completedGames.size,
            completedGameNames = completedGames.map { it.name },
            monthlyTimeline = timeline,
            previousYearSeconds = if (prevYearHasData) prevYearSecs else null,
            yearOverYearDeltaSeconds = if (prevYearHasData) (totalSeconds - prevYearSecs) else null,
            isPartialYear = isPartial,
            coverageDescription = coverageDesc,
            journalHighlights = highlights,
            hasAnyData = totalSeconds > 0L || newGamesAdded > 0 || completedGames.isNotEmpty()
        )
    }
}
