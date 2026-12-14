package com.example.domain.time

import com.example.data.local.AdjustmentScope
import com.example.data.local.GameEntity
import com.example.data.local.PlaySessionEntity
import com.example.data.local.TimeAdjustmentEntity
import com.example.data.prefs.WeekStartOption
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import kotlin.math.min

enum class DateRangePreset(val label: String) {
    TODAY("Today"),
    YESTERDAY("Yesterday"),
    LAST_7_DAYS("Last 7 days"),
    LAST_30_DAYS("Last 30 days"),
    LAST_90_DAYS("Last 90 days"),
    LAST_6_MONTHS("Last 6 months"),
    THIS_YEAR("This year"),
    PREVIOUS_YEAR("Previous year"),
    ALL_TIME("All time"),
    CUSTOM("Custom range")
}

data class DateRangeBounds(
    val startDate: LocalDate?,
    val endDate: LocalDate?,
    val label: String
)

data class GameAggregateSummary(
    val game: GameEntity,
    val lifetimeSeconds: Long,
    val todaySeconds: Long,
    val yesterdaySeconds: Long,
    val thisWeekSeconds: Long,
    val thisMonthSeconds: Long,
    val thisYearSeconds: Long,
    val datedRangeSeconds: Long,
    val periodAdjustmentsInRangeSeconds: Long,
    val lifetimeBaselineSeconds: Long,
    val sessionCount: Int,
    val averageSessionSeconds: Long,
    val longestSessionSeconds: Long,
    val shortestSessionSeconds: Long,
    val firstPlayedDate: LocalDate?,
    val lastPlayedDate: LocalDate?
)

data class GlobalAggregateSummary(
    val lifetimeSeconds: Long,
    val todaySeconds: Long,
    val yesterdaySeconds: Long,
    val thisWeekSeconds: Long,
    val previousWeekSeconds: Long,
    val thisMonthSeconds: Long,
    val previousMonthSeconds: Long,
    val thisYearSeconds: Long,
    val activeGamesCount: Int,
    val archivedGamesCount: Int,
    val totalSessionsCount: Int,
    val averageDailySeconds: Long,
    val averageActiveDaySeconds: Long,
    val averageSessionSeconds: Long,
    val longestSessionSeconds: Long,
    val longestSessionGameName: String?,
    val shortestSessionSeconds: Long,
    val lifetimeBaselineSeconds: Long,
    val periodOnlyAdjustmentsSeconds: Long,
    val weekStartConventionLabel: String
)

data class DayActivity(
    val date: LocalDate,
    val totalSeconds: Long,
    val hasRecordedSessions: Boolean,
    val gameBreakdownSeconds: Map<Long, Long>
)

data class MilestoneItem(
    val id: String,
    val title: String,
    val description: String,
    val achieved: Boolean,
    val progressFraction: Float,
    val detailLabel: String
)

data class PersonalInsights(
    val mostPlayedGameName: String?,
    val mostPlayedGameSeconds: Long,
    val mostActiveWeekday: DayOfWeek?,
    val weekChangePercent: Int?,
    val topCategory: String?,
    val categorySeconds: Map<String, Long>
)

/**
 * Single authoritative time-accounting and aggregation engine shared by
 * Home, Games, Game Profile, Stats, History, Calendar, and Widgets.
 *
 * Rules enforced:
 * - All durations are stored and summed as integer seconds.
 * - Sessions crossing midnight are split across local calendar days while keeping one session row.
 * - DST transitions use exact ZonedDateTime midnight instants so 23h/25h days never produce negative
 *   or duplicated seconds.
 * - Time-zone changes preserve elapsed durationSeconds and allocate using the recorded session zone.
 * - LIFETIME_BASELINE adjustments contribute only to lifetime totals (never fabricated into daily bars).
 * - WEEK_PERIOD / MONTH_PERIOD / YEAR_PERIOD adjustments contribute to lifetime and matching period
 *   totals as separate "period adjustments" without inventing daily sessions.
 */
object TimeAccountingEngine {

    fun resolveDateRange(
        preset: DateRangePreset,
        today: LocalDate,
        customStart: LocalDate? = null,
        customEnd: LocalDate? = null
    ): DateRangeBounds = when (preset) {
        DateRangePreset.TODAY -> DateRangeBounds(today, today, "Today")
        DateRangePreset.YESTERDAY -> {
            val y = today.minusDays(1)
            DateRangeBounds(y, y, "Yesterday")
        }
        DateRangePreset.LAST_7_DAYS -> DateRangeBounds(today.minusDays(6), today, "Last 7 days")
        DateRangePreset.LAST_30_DAYS -> DateRangeBounds(today.minusDays(29), today, "Last 30 days")
        DateRangePreset.LAST_90_DAYS -> DateRangeBounds(today.minusDays(89), today, "Last 90 days")
        DateRangePreset.LAST_6_MONTHS -> DateRangeBounds(today.minusMonths(6).plusDays(1), today, "Last 6 months")
        DateRangePreset.THIS_YEAR -> DateRangeBounds(LocalDate.of(today.year, 1, 1), today, "This year (${today.year})")
        DateRangePreset.PREVIOUS_YEAR -> {
            val prev = today.year - 1
            DateRangeBounds(LocalDate.of(prev, 1, 1), LocalDate.of(prev, 12, 31), "Previous year ($prev)")
        }
        DateRangePreset.ALL_TIME -> DateRangeBounds(null, null, "All time")
        DateRangePreset.CUSTOM -> {
            val s = customStart ?: today.minusDays(6)
            val e = customEnd ?: today
            val orderedStart = if (s.isAfter(e)) e else s
            val orderedEnd = if (e.isBefore(s)) s else e
            DateRangeBounds(
                orderedStart,
                orderedEnd,
                "${TimeFormatter.formatShortDate(orderedStart)} – ${TimeFormatter.formatShortDate(orderedEnd)}"
            )
        }
    }

    /**
     * Splits a single session's authoritative elapsed `durationSeconds` across local calendar days.
     * Guarantees sum(values) == session.durationSeconds.coerceAtLeast(0L).
     */
    fun splitSessionByLocalDay(
        session: PlaySessionEntity,
        fallbackZone: ZoneId = ZoneId.systemDefault()
    ): Map<LocalDate, Long> {
        val totalSecs = session.durationSeconds.coerceAtLeast(0L)
        if (totalSecs == 0L) {
            val date = TimeFormatter.epochMillisToLocalDate(session.startEpochMillis, session.timeZoneId)
            return mapOf(date to 0L)
        }

        val zone = runCatching {
            if (session.timeZoneId.isBlank()) fallbackZone else ZoneId.of(session.timeZoneId)
        }.getOrDefault(fallbackZone)

        val startMillis = session.startEpochMillis
        val startZdt = Instant.ofEpochMilli(startMillis).atZone(zone)
        var currentDate = startZdt.toLocalDate()

        // Use exact elapsed duration anchored at startMillis so total allocated seconds always matches durationSeconds
        val effectiveEndMillis = startMillis + totalSecs * 1000L
        var cursorMillis = startMillis
        var remainingSeconds = totalSecs
        val result = linkedMapOf<LocalDate, Long>()

        while (remainingSeconds > 0L) {
            val nextMidnightMillis = currentDate.plusDays(1)
                .atStartOfDay(zone)
                .toInstant()
                .toEpochMilli()

            val segmentEndMillis = min(effectiveEndMillis, nextMidnightMillis)
            val segmentMillis = (segmentEndMillis - cursorMillis).coerceAtLeast(0L)
            val segmentSeconds = if (nextMidnightMillis >= effectiveEndMillis) {
                remainingSeconds
            } else {
                (segmentMillis / 1000L).coerceIn(0L, remainingSeconds)
            }

            if (segmentSeconds > 0L) {
                result[currentDate] = (result[currentDate] ?: 0L) + segmentSeconds
                remainingSeconds -= segmentSeconds
            }

            if (segmentEndMillis >= effectiveEndMillis || nextMidnightMillis <= cursorMillis) {
                if (remainingSeconds > 0L) {
                    result[currentDate] = (result[currentDate] ?: 0L) + remainingSeconds
                    remainingSeconds = 0L
                }
                break
            }

            cursorMillis = nextMidnightMillis
            currentDate = currentDate.plusDays(1)
        }

        return result
    }

    fun startOfWeek(date: LocalDate, weekStart: WeekStartOption): LocalDate {
        val firstDay = weekStart.resolveDayOfWeek()
        return date.with(TemporalAdjusters.previousOrSame(firstDay))
    }

    /**
     * Checks whether a candidate [startMillis, endMillis) overlaps existing sessions for the same game.
     */
    fun findOverlappingSessions(
        gameId: Long,
        startMillis: Long,
        endMillis: Long,
        existingSessions: List<PlaySessionEntity>,
        excludeSessionId: Long? = null
    ): List<PlaySessionEntity> {
        if (endMillis <= startMillis) return emptyList()
        return existingSessions.filter { s ->
            s.gameId == gameId &&
                s.id != excludeSessionId &&
                run {
                    val sEnd = s.endEpochMillis ?: (s.startEpochMillis + s.durationSeconds * 1000L)
                    s.startEpochMillis < endMillis && startMillis < sEnd
                }
        }
    }

    fun buildDailyMap(
        sessions: List<PlaySessionEntity>,
        adjustments: List<TimeAdjustmentEntity>,
        fallbackZone: ZoneId = ZoneId.systemDefault()
    ): Map<LocalDate, DayActivity> {
        val dayTotals = mutableMapOf<LocalDate, Long>()
        val dayGameTotals = mutableMapOf<LocalDate, MutableMap<Long, Long>>()
        val dayHasSessions = mutableMapOf<LocalDate, Boolean>()

        for (session in sessions) {
            val split = splitSessionByLocalDay(session, fallbackZone)
            for ((date, secs) in split) {
                dayTotals[date] = (dayTotals[date] ?: 0L) + secs
                val perGame = dayGameTotals.getOrPut(date) { mutableMapOf() }
                perGame[session.gameId] = (perGame[session.gameId] ?: 0L) + secs
                dayHasSessions[date] = true
            }
        }

        for (adj in adjustments) {
            if (adj.scope == AdjustmentScope.DATED && adj.periodStartEpochDay != null) {
                val date = LocalDate.ofEpochDay(adj.periodStartEpochDay)
                val secs = adj.durationSeconds.coerceAtLeast(0L)
                dayTotals[date] = (dayTotals[date] ?: 0L) + secs
                val perGame = dayGameTotals.getOrPut(date) { mutableMapOf() }
                perGame[adj.gameId] = (perGame[adj.gameId] ?: 0L) + secs
                dayHasSessions[date] = true
            }
        }

        return dayTotals.keys.associateWith { date ->
            DayActivity(
                date = date,
                totalSeconds = dayTotals[date] ?: 0L,
                hasRecordedSessions = dayHasSessions[date] ?: false,
                gameBreakdownSeconds = dayGameTotals[date]?.toMap() ?: emptyMap()
            )
        }
    }

    fun adjustmentAppliesToRange(
        adjustment: TimeAdjustmentEntity,
        rangeStart: LocalDate?,
        rangeEnd: LocalDate?
    ): Boolean {
        if (rangeStart == null && rangeEnd == null) return true
        return when (adjustment.scope) {
            AdjustmentScope.LIFETIME_BASELINE -> false // Never mapped to bounded date ranges
            AdjustmentScope.DATED -> {
                val day = adjustment.periodStartEpochDay?.let { LocalDate.ofEpochDay(it) } ?: return false
                (rangeStart == null || !day.isBefore(rangeStart)) &&
                    (rangeEnd == null || !day.isAfter(rangeEnd))
            }
            AdjustmentScope.WEEK_PERIOD,
            AdjustmentScope.MONTH_PERIOD,
            AdjustmentScope.YEAR_PERIOD -> {
                val s = adjustment.periodStartEpochDay?.let { LocalDate.ofEpochDay(it) } ?: return false
                val e = adjustment.periodEndEpochDay?.let { LocalDate.ofEpochDay(it) } ?: s
                // Period adjustment is included if its period lies within or overlaps the selected range
                val afterStart = rangeStart == null || !e.isBefore(rangeStart)
                val beforeEnd = rangeEnd == null || !s.isAfter(rangeEnd)
                afterStart && beforeEnd
            }
        }
    }

    fun summarizeGame(
        game: GameEntity,
        sessions: List<PlaySessionEntity>,
        adjustments: List<TimeAdjustmentEntity>,
        today: LocalDate,
        weekStart: WeekStartOption,
        range: DateRangeBounds = DateRangeBounds(null, null, "All time"),
        fallbackZone: ZoneId = ZoneId.systemDefault()
    ): GameAggregateSummary {
        val gameSessions = sessions.filter { it.gameId == game.id }
        val gameAdjustments = adjustments.filter { it.gameId == game.id }

        val yesterday = today.minusDays(1)
        val weekStartDate = startOfWeek(today, weekStart)
        val monthStartDate = today.withDayOfMonth(1)
        val yearStartDate = LocalDate.of(today.year, 1, 1)

        var todaySec = 0L
        var yesterdaySec = 0L
        var weekSec = 0L
        var monthSec = 0L
        var yearSec = 0L
        var sessionLifetimeSec = 0L
        var datedRangeSec = 0L

        var longest = 0L
        var shortest = Long.MAX_VALUE
        var firstDate: LocalDate? = null
        var lastDate: LocalDate? = null

        for (session in gameSessions) {
            val dur = session.durationSeconds.coerceAtLeast(0L)
            sessionLifetimeSec += dur
            if (dur > longest) longest = dur
            if (dur < shortest) shortest = dur

            val split = splitSessionByLocalDay(session, fallbackZone)
            for ((date, secs) in split) {
                if (firstDate == null || date.isBefore(firstDate)) firstDate = date
                if (lastDate == null || date.isAfter(lastDate)) lastDate = date

                if (date == today) todaySec += secs
                if (date == yesterday) yesterdaySec += secs
                if (!date.isBefore(weekStartDate) && !date.isAfter(today)) weekSec += secs
                if (!date.isBefore(monthStartDate) && !date.isAfter(today)) monthSec += secs
                if (!date.isBefore(yearStartDate) && !date.isAfter(today)) yearSec += secs

                val inStart = range.startDate == null || !date.isBefore(range.startDate)
                val inEnd = range.endDate == null || !date.isAfter(range.endDate)
                if (inStart && inEnd) {
                    datedRangeSec += secs
                }
            }
        }

        var baselineSec = 0L
        var datedAdjLifetimeSec = 0L
        var periodAdjLifetimeSec = 0L
        var periodAdjRangeSec = 0L

        for (adj in gameAdjustments) {
            val secs = adj.durationSeconds.coerceAtLeast(0L)
            when (adj.scope) {
                AdjustmentScope.LIFETIME_BASELINE -> baselineSec += secs
                AdjustmentScope.DATED -> {
                    datedAdjLifetimeSec += secs
                    val date = adj.periodStartEpochDay?.let { LocalDate.ofEpochDay(it) }
                    if (date != null) {
                        if (firstDate == null || date.isBefore(firstDate)) firstDate = date
                        if (lastDate == null || date.isAfter(lastDate)) lastDate = date

                        if (date == today) todaySec += secs
                        if (date == yesterday) yesterdaySec += secs
                        if (!date.isBefore(weekStartDate) && !date.isAfter(today)) weekSec += secs
                        if (!date.isBefore(monthStartDate) && !date.isAfter(today)) monthSec += secs
                        if (!date.isBefore(yearStartDate) && !date.isAfter(today)) yearSec += secs

                        val inStart = range.startDate == null || !date.isBefore(range.startDate)
                        val inEnd = range.endDate == null || !date.isAfter(range.endDate)
                        if (inStart && inEnd) datedRangeSec += secs
                    }
                }
                AdjustmentScope.WEEK_PERIOD,
                AdjustmentScope.MONTH_PERIOD,
                AdjustmentScope.YEAR_PERIOD -> {
                    periodAdjLifetimeSec += secs
                    val s = adj.periodStartEpochDay?.let { LocalDate.ofEpochDay(it) }
                    val e = adj.periodEndEpochDay?.let { LocalDate.ofEpochDay(it) } ?: s
                    if (s != null && e != null) {
                        if (!e.isBefore(weekStartDate) && !s.isAfter(today)) weekSec += secs
                        if (!e.isBefore(monthStartDate) && !s.isAfter(today)) monthSec += secs
                        if (!e.isBefore(yearStartDate) && !s.isAfter(today)) yearSec += secs
                        if (adjustmentAppliesToRange(adj, range.startDate, range.endDate)) {
                            periodAdjRangeSec += secs
                        }
                    }
                }
            }
        }

        val lifetime = sessionLifetimeSec + baselineSec + datedAdjLifetimeSec + periodAdjLifetimeSec
        val sessionCount = gameSessions.size
        val avgSession = if (sessionCount > 0) sessionLifetimeSec / sessionCount else 0L

        return GameAggregateSummary(
            game = game,
            lifetimeSeconds = lifetime,
            todaySeconds = todaySec,
            yesterdaySeconds = yesterdaySec,
            thisWeekSeconds = weekSec,
            thisMonthSeconds = monthSec,
            thisYearSeconds = yearSec,
            datedRangeSeconds = datedRangeSec,
            periodAdjustmentsInRangeSeconds = periodAdjRangeSec,
            lifetimeBaselineSeconds = baselineSec,
            sessionCount = sessionCount,
            averageSessionSeconds = avgSession,
            longestSessionSeconds = longest,
            shortestSessionSeconds = if (sessionCount > 0) shortest else 0L,
            firstPlayedDate = firstDate,
            lastPlayedDate = lastDate
        )
    }

    fun summarizeGlobal(
        games: List<GameEntity>,
        sessions: List<PlaySessionEntity>,
        adjustments: List<TimeAdjustmentEntity>,
        today: LocalDate,
        weekStart: WeekStartOption,
        fallbackZone: ZoneId = ZoneId.systemDefault()
    ): GlobalAggregateSummary {
        val gameMap = games.associateBy { it.id }
        val weekStartDate = startOfWeek(today, weekStart)
        val prevWeekStart = weekStartDate.minusWeeks(1)
        val prevWeekEnd = weekStartDate.minusDays(1)
        val monthStart = today.withDayOfMonth(1)
        val prevMonth = YearMonth.from(today).minusMonths(1)
        val prevMonthStart = prevMonth.atDay(1)
        val prevMonthEnd = prevMonth.atEndOfMonth()

        val perGameSummaries = games.map { game ->
            summarizeGame(game, sessions, adjustments, today, weekStart, DateRangeBounds(null, null, "All time"), fallbackZone)
        }

        val dailyMap = buildDailyMap(sessions, adjustments, fallbackZone)
        val prevWeekDatedSec = dailyMap.entries
            .filter { (d, _) -> !d.isBefore(prevWeekStart) && !d.isAfter(prevWeekEnd) }
            .sumOf { it.value.totalSeconds }
        val prevWeekPeriodAdj = adjustments
            .filter { adj ->
                (adj.scope == AdjustmentScope.WEEK_PERIOD ||
                    adj.scope == AdjustmentScope.MONTH_PERIOD ||
                    adj.scope == AdjustmentScope.YEAR_PERIOD) &&
                    adjustmentAppliesToRange(adj, prevWeekStart, prevWeekEnd)
            }
            .sumOf { it.durationSeconds.coerceAtLeast(0L) }
        val prevWeekSec = prevWeekDatedSec + prevWeekPeriodAdj

        val prevMonthDatedSec = dailyMap.entries
            .filter { (d, _) -> !d.isBefore(prevMonthStart) && !d.isAfter(prevMonthEnd) }
            .sumOf { it.value.totalSeconds }
        val prevMonthPeriodAdj = adjustments
            .filter { adj ->
                (adj.scope == AdjustmentScope.WEEK_PERIOD ||
                    adj.scope == AdjustmentScope.MONTH_PERIOD ||
                    adj.scope == AdjustmentScope.YEAR_PERIOD) &&
                    adjustmentAppliesToRange(adj, prevMonthStart, prevMonthEnd)
            }
            .sumOf { it.durationSeconds.coerceAtLeast(0L) }
        val prevMonthSec = prevMonthDatedSec + prevMonthPeriodAdj

        val longestSession = sessions.maxByOrNull { it.durationSeconds }
        val shortestSession = sessions.minByOrNull { it.durationSeconds }
        val totalSessionSecs = sessions.sumOf { it.durationSeconds.coerceAtLeast(0L) }
        val totalSessionsCount = sessions.size

        val activeDays = dailyMap.values.filter { it.totalSeconds > 0L }
        val datedTotalSecs = activeDays.sumOf { it.totalSeconds }
        val firstDay = dailyMap.keys.minOrNull()
        val spanDays = if (firstDay != null && !firstDay.isAfter(today)) {
            (today.toEpochDay() - firstDay.toEpochDay() + 1L).coerceAtLeast(1L)
        } else 1L

        val avgDaily = if (dailyMap.isNotEmpty()) datedTotalSecs / spanDays else 0L
        val avgActiveDay = if (activeDays.isNotEmpty()) datedTotalSecs / activeDays.size else 0L

        val baselineSecs = adjustments.filter { it.scope == AdjustmentScope.LIFETIME_BASELINE }
            .sumOf { it.durationSeconds.coerceAtLeast(0L) }
        val periodOnlySecs = adjustments.filter {
            it.scope == AdjustmentScope.WEEK_PERIOD ||
                it.scope == AdjustmentScope.MONTH_PERIOD ||
                it.scope == AdjustmentScope.YEAR_PERIOD
        }.sumOf { it.durationSeconds.coerceAtLeast(0L) }

        val conventionLabel = "Week starts ${weekStart.resolveDayOfWeek().name.lowercase().replaceFirstChar { it.uppercase() }}"

        return GlobalAggregateSummary(
            lifetimeSeconds = perGameSummaries.sumOf { it.lifetimeSeconds },
            todaySeconds = perGameSummaries.sumOf { it.todaySeconds },
            yesterdaySeconds = perGameSummaries.sumOf { it.yesterdaySeconds },
            thisWeekSeconds = perGameSummaries.sumOf { it.thisWeekSeconds },
            previousWeekSeconds = prevWeekSec,
            thisMonthSeconds = perGameSummaries.sumOf { it.thisMonthSeconds },
            previousMonthSeconds = prevMonthSec,
            thisYearSeconds = perGameSummaries.sumOf { it.thisYearSeconds },
            activeGamesCount = games.count { !it.isArchived },
            archivedGamesCount = games.count { it.isArchived },
            totalSessionsCount = totalSessionsCount,
            averageDailySeconds = avgDaily,
            averageActiveDaySeconds = avgActiveDay,
            averageSessionSeconds = if (totalSessionsCount > 0) totalSessionSecs / totalSessionsCount else 0L,
            longestSessionSeconds = longestSession?.durationSeconds ?: 0L,
            longestSessionGameName = longestSession?.let { gameMap[it.gameId]?.name },
            shortestSessionSeconds = shortestSession?.durationSeconds ?: 0L,
            lifetimeBaselineSeconds = baselineSecs,
            periodOnlyAdjustmentsSeconds = periodOnlySecs,
            weekStartConventionLabel = conventionLabel
        )
    }

    fun computeMilestones(
        global: GlobalAggregateSummary,
        gameSummaries: List<GameAggregateSummary>
    ): List<MilestoneItem> {
        val topGameSecs = gameSummaries.maxOfOrNull { it.lifetimeSeconds } ?: 0L
        val h10 = 10L * 3600L
        val h50 = 50L * 3600L
        val h100 = 100L * 3600L
        val h500 = 500L * 3600L
        val h1000 = 1000L * 3600L
        val h2Session = 2L * 3600L

        return listOf(
            MilestoneItem(
                id = "first_session",
                title = "First Recorded Session",
                description = "Log or track your very first gaming session in Playora.",
                achieved = global.totalSessionsCount > 0 || global.lifetimeSeconds > 0L,
                progressFraction = if (global.totalSessionsCount > 0 || global.lifetimeSeconds > 0L) 1f else 0f,
                detailLabel = if (global.totalSessionsCount > 0) "${global.totalSessionsCount} sessions logged" else "Waiting for first session"
            ),
            MilestoneItem(
                id = "first_10h",
                title = "First 10 Hours",
                description = "Reach 10 hours of total recorded playtime.",
                achieved = global.lifetimeSeconds >= h10,
                progressFraction = (global.lifetimeSeconds.toFloat() / h10.toFloat()).coerceIn(0f, 1f),
                detailLabel = "${TimeFormatter.formatCompact(global.lifetimeSeconds)} / 10h"
            ),
            MilestoneItem(
                id = "game_50h",
                title = "50 Hours in One Game",
                description = "Accumulate 50 hours in any single title.",
                achieved = topGameSecs >= h50,
                progressFraction = (topGameSecs.toFloat() / h50.toFloat()).coerceIn(0f, 1f),
                detailLabel = "${TimeFormatter.formatCompact(topGameSecs)} / 50h"
            ),
            MilestoneItem(
                id = "game_100h",
                title = "100 Hours in One Game",
                description = "Accumulate 100 hours in a single favourite game.",
                achieved = topGameSecs >= h100,
                progressFraction = (topGameSecs.toFloat() / h100.toFloat()).coerceIn(0f, 1f),
                detailLabel = "${TimeFormatter.formatCompact(topGameSecs)} / 100h"
            ),
            MilestoneItem(
                id = "lifetime_500h",
                title = "500 Lifetime Hours",
                description = "Build a 500-hour personal gaming archive.",
                achieved = global.lifetimeSeconds >= h500,
                progressFraction = (global.lifetimeSeconds.toFloat() / h500.toFloat()).coerceIn(0f, 1f),
                detailLabel = "${TimeFormatter.formatCompact(global.lifetimeSeconds)} / 500h"
            ),
            MilestoneItem(
                id = "lifetime_1000h",
                title = "1,000 Lifetime Hours",
                description = "Reach 1,000 hours of documented gaming history.",
                achieved = global.lifetimeSeconds >= h1000,
                progressFraction = (global.lifetimeSeconds.toFloat() / h1000.toFloat()).coerceIn(0f, 1f),
                detailLabel = "${TimeFormatter.formatCompact(global.lifetimeSeconds)} / 1,000h"
            ),
            MilestoneItem(
                id = "long_session",
                title = "Deep Dive Session",
                description = "Complete a single recorded session lasting at least 2 hours.",
                achieved = global.longestSessionSeconds >= h2Session,
                progressFraction = (global.longestSessionSeconds.toFloat() / h2Session.toFloat()).coerceIn(0f, 1f),
                detailLabel = "Best: ${TimeFormatter.formatCompact(global.longestSessionSeconds)}"
            )
        )
    }

    fun computeInsights(
        games: List<GameEntity>,
        sessions: List<PlaySessionEntity>,
        adjustments: List<TimeAdjustmentEntity>,
        global: GlobalAggregateSummary,
        range: DateRangeBounds,
        fallbackZone: ZoneId = ZoneId.systemDefault()
    ): PersonalInsights {
        val dailyMap = buildDailyMap(sessions, adjustments, fallbackZone)
        val filteredDays = dailyMap.filterKeys { date ->
            (range.startDate == null || !date.isBefore(range.startDate)) &&
                (range.endDate == null || !date.isAfter(range.endDate))
        }

        val gameTotals = mutableMapOf<Long, Long>()
        val weekdayTotals = mutableMapOf<DayOfWeek, Long>()
        for ((date, activity) in filteredDays) {
            weekdayTotals[date.dayOfWeek] = (weekdayTotals[date.dayOfWeek] ?: 0L) + activity.totalSeconds
            for ((gId, secs) in activity.gameBreakdownSeconds) {
                gameTotals[gId] = (gameTotals[gId] ?: 0L) + secs
            }
        }

        if (range.startDate == null && range.endDate == null) {
            for (adj in adjustments) {
                if (adj.scope != AdjustmentScope.DATED) {
                    gameTotals[adj.gameId] = (gameTotals[adj.gameId] ?: 0L) + adj.durationSeconds.coerceAtLeast(0L)
                }
            }
        }

        val gameMap = games.associateBy { it.id }
        val topGameEntry = gameTotals.maxByOrNull { it.value }
        val mostPlayedName = topGameEntry?.let { gameMap[it.key]?.name }
        val mostPlayedSecs = topGameEntry?.value ?: 0L

        val mostActiveWeekday = weekdayTotals.filterValues { it > 0L }.maxByOrNull { it.value }?.key

        val weekChange = if (global.previousWeekSeconds > 0L) {
            (((global.thisWeekSeconds - global.previousWeekSeconds).toDouble() / global.previousWeekSeconds.toDouble()) * 100.0).toInt()
        } else null

        val catTotals = mutableMapOf<String, Long>()
        for ((gId, secs) in gameTotals) {
            if (secs > 0L) {
                val cat = gameMap[gId]?.category ?: "Other"
                catTotals[cat] = (catTotals[cat] ?: 0L) + secs
            }
        }
        val topCategory = catTotals.maxByOrNull { it.value }?.key

        return PersonalInsights(
            mostPlayedGameName = mostPlayedName,
            mostPlayedGameSeconds = mostPlayedSecs,
            mostActiveWeekday = mostActiveWeekday,
            weekChangePercent = weekChange,
            topCategory = topCategory,
            categorySeconds = catTotals.toSortedMap()
        )
    }

    data class CollectionOverviewSummary(
        val statusCounts: Map<com.example.data.local.CollectionStatus, Int>,
        val playtimeByStatusSeconds: Map<com.example.data.local.CollectionStatus, Long>,
        val averageCompletionPercent: Int,
        val completedCount: Int,
        val backlogCount: Int,
        val currentlyPlayingCount: Int
    )

    fun computeCollectionOverview(
        gameSummaries: List<GameAggregateSummary>,
        metadataMap: Map<Long, com.example.data.local.GameCollectionMetadataEntity>
    ): CollectionOverviewSummary {
        val activeSummaries = gameSummaries.filter { !it.game.isArchived }
        val statusCounts = mutableMapOf<com.example.data.local.CollectionStatus, Int>()
        val statusPlaytime = mutableMapOf<com.example.data.local.CollectionStatus, Long>()
        var pctSum = 0
        for (s in activeSummaries) {
            val meta = metadataMap[s.game.id]
            val status = meta?.collectionStatus ?: com.example.data.local.CollectionStatus.BACKLOG
            statusCounts[status] = (statusCounts[status] ?: 0) + 1
            statusPlaytime[status] = (statusPlaytime[status] ?: 0L) + s.lifetimeSeconds
            pctSum += (meta?.completionPercent ?: 0).coerceIn(0, 100)
        }
        val avgPct = if (activeSummaries.isNotEmpty()) pctSum / activeSummaries.size else 0
        val completed = (statusCounts[com.example.data.local.CollectionStatus.COMPLETED] ?: 0) +
            (statusCounts[com.example.data.local.CollectionStatus.COMPLETED_100] ?: 0)
        val backlog = statusCounts[com.example.data.local.CollectionStatus.BACKLOG] ?: 0
        val playing = statusCounts[com.example.data.local.CollectionStatus.CURRENTLY_PLAYING] ?: 0

        return CollectionOverviewSummary(
            statusCounts = statusCounts,
            playtimeByStatusSeconds = statusPlaytime,
            averageCompletionPercent = avgPct,
            completedCount = completed,
            backlogCount = backlog,
            currentlyPlayingCount = playing
        )
    }

    data class EvaluatedGoal(
        val goal: com.example.data.local.GameGoalEntity,
        val currentValue: Int,
        val targetValue: Int,
        val progressFraction: Float,
        val progressLabel: String,
        val isSatisfiedBySource: Boolean
    )

    fun evaluateGoal(
        goal: com.example.data.local.GameGoalEntity,
        games: List<GameEntity>,
        metadataMap: Map<Long, com.example.data.local.GameCollectionMetadataEntity>,
        progressItems: List<com.example.data.local.GameProgressItemEntity>,
        journalEntries: List<com.example.data.local.JournalEntryEntity>,
        gameSummaries: List<GameAggregateSummary>
    ): EvaluatedGoal {
        val target = goal.targetValue.coerceAtLeast(1)
        val activeGames = games.filter { !it.isArchived }

        return when (goal.goalType) {
            com.example.data.local.GoalType.COMPLETE_GAME -> {
                val meta = goal.gameId?.let { metadataMap[it] }
                val done = meta?.collectionStatus == com.example.data.local.CollectionStatus.COMPLETED ||
                    meta?.collectionStatus == com.example.data.local.CollectionStatus.COMPLETED_100 ||
                    goal.status == com.example.data.local.GoalStatus.COMPLETED
                val pct = meta?.completionPercent ?: if (done) 100 else 0
                EvaluatedGoal(
                    goal = goal,
                    currentValue = if (done) 1 else 0,
                    targetValue = 1,
                    progressFraction = if (done) 1f else (pct / 100f).coerceIn(0f, 0.99f),
                    progressLabel = if (done) "Completed" else "${pct}% completion",
                    isSatisfiedBySource = done
                )
            }
            com.example.data.local.GoalType.COMPLETION_PERCENT -> {
                val meta = goal.gameId?.let { metadataMap[it] }
                val pct = (meta?.completionPercent ?: 0).coerceIn(0, 100)
                val boundedTarget = target.coerceIn(1, 100)
                val frac = (pct.toFloat() / boundedTarget.toFloat()).coerceIn(0f, 1f)
                EvaluatedGoal(
                    goal = goal,
                    currentValue = pct,
                    targetValue = boundedTarget,
                    progressFraction = frac,
                    progressLabel = "$pct% / $boundedTarget%",
                    isSatisfiedBySource = pct >= boundedTarget
                )
            }
            com.example.data.local.GoalType.FINISH_CHECKLIST -> {
                val items = if (goal.gameId != null) {
                    progressItems.filter { it.gameId == goal.gameId }
                } else emptyList()
                val doneCount = items.count { it.isCompleted }
                val total = items.size.coerceAtLeast(1)
                val frac = if (items.isNotEmpty()) (doneCount.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
                EvaluatedGoal(
                    goal = goal,
                    currentValue = doneCount,
                    targetValue = items.size,
                    progressFraction = frac,
                    progressLabel = if (items.isEmpty()) "No checklist items yet" else "$doneCount / ${items.size} items",
                    isSatisfiedBySource = items.isNotEmpty() && doneCount >= items.size
                )
            }
            com.example.data.local.GoalType.REDUCE_BACKLOG -> {
                val backlogNow = activeGames.count {
                    (metadataMap[it.id]?.collectionStatus ?: com.example.data.local.CollectionStatus.BACKLOG) ==
                        com.example.data.local.CollectionStatus.BACKLOG
                }
                val satisfied = backlogNow <= goal.targetValue.coerceAtLeast(0)
                val frac = if (satisfied) 1f else (goal.targetValue.coerceAtLeast(1).toFloat() / backlogNow.coerceAtLeast(1).toFloat()).coerceIn(0f, 0.99f)
                EvaluatedGoal(
                    goal = goal,
                    currentValue = backlogNow,
                    targetValue = goal.targetValue.coerceAtLeast(0),
                    progressFraction = frac,
                    progressLabel = "$backlogNow in backlog (goal ≤ ${goal.targetValue.coerceAtLeast(0)})",
                    isSatisfiedBySource = satisfied
                )
            }
            com.example.data.local.GoalType.COMPLETE_GAMES_COUNT -> {
                val completedNow = activeGames.count {
                    val st = metadataMap[it.id]?.collectionStatus
                    st == com.example.data.local.CollectionStatus.COMPLETED ||
                        st == com.example.data.local.CollectionStatus.COMPLETED_100
                }
                val frac = (completedNow.toFloat() / target.toFloat()).coerceIn(0f, 1f)
                EvaluatedGoal(
                    goal = goal,
                    currentValue = completedNow,
                    targetValue = target,
                    progressFraction = frac,
                    progressLabel = "$completedNow / $target completed",
                    isSatisfiedBySource = completedNow >= target
                )
            }
            com.example.data.local.GoalType.WRITE_JOURNAL -> {
                val entriesCount = if (goal.gameId != null) {
                    journalEntries.count { it.gameId == goal.gameId }
                } else {
                    journalEntries.size
                }
                val frac = (entriesCount.toFloat() / target.toFloat()).coerceIn(0f, 1f)
                EvaluatedGoal(
                    goal = goal,
                    currentValue = entriesCount,
                    targetValue = target,
                    progressFraction = frac,
                    progressLabel = "$entriesCount / $target journal ${if (target == 1) "entry" else "entries"}",
                    isSatisfiedBySource = entriesCount >= target
                )
            }
            com.example.data.local.GoalType.CUSTOM_MILESTONE -> {
                val cur = goal.currentManualValue.coerceAtLeast(0)
                val frac = (cur.toFloat() / target.toFloat()).coerceIn(0f, 1f)
                EvaluatedGoal(
                    goal = goal,
                    currentValue = cur,
                    targetValue = target,
                    progressFraction = frac,
                    progressLabel = "$cur / $target steps",
                    isSatisfiedBySource = cur >= target
                )
            }
            com.example.data.local.GoalType.PLAYTIME_TARGET -> {
                // targetValue stored in hours for PLAYTIME_TARGET
                val targetSecs = target.toLong() * 3600L
                val actualSecs = if (goal.gameId != null) {
                    gameSummaries.firstOrNull { it.game.id == goal.gameId }?.lifetimeSeconds ?: 0L
                } else {
                    gameSummaries.sumOf { it.lifetimeSeconds }
                }
                val actualHours = (actualSecs / 3600L).toInt()
                val frac = (actualSecs.toFloat() / targetSecs.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
                EvaluatedGoal(
                    goal = goal,
                    currentValue = actualHours,
                    targetValue = target,
                    progressFraction = frac,
                    progressLabel = "${TimeFormatter.formatCompact(actualSecs)} / ${target}h",
                    isSatisfiedBySource = actualSecs >= targetSecs
                )
            }
        }
    }
}

