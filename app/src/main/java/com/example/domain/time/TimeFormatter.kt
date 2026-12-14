package com.example.domain.time

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class NormalizedDuration(
    val days: Long,
    val hours: Long,
    val minutes: Long,
    val totalSeconds: Long
)

object TimeFormatter {

    private val clockFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault())
    private val shortDateFormatter = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault())
    private val fullDateFormatter = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault())
    private val monthYearFormatter = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault())

    const val SECONDS_PER_MINUTE = 60L
    const val SECONDS_PER_HOUR = 3600L
    const val SECONDS_PER_DAY = 86400L

    /**
     * Normalizes user-entered non-negative days, hours, and minutes into canonical DHM and total seconds.
     * For example: 0d 0h 90m -> 0d 1h 30m (5400 seconds).
     */
    fun normalizeDhm(days: Long, hours: Long, minutes: Long): NormalizedDuration {
        require(days >= 0 && hours >= 0 && minutes >= 0) {
            "Duration components must be non-negative."
        }
        val totalMinutes = Math.addExact(
            Math.addExact(Math.multiplyExact(days, 24L * 60L), Math.multiplyExact(hours, 60L)),
            minutes
        )
        val totalSeconds = Math.multiplyExact(totalMinutes, SECONDS_PER_MINUTE)
        val normDays = totalMinutes / (24L * 60L)
        val remMinutesAfterDays = totalMinutes % (24L * 60L)
        val normHours = remMinutesAfterDays / 60L
        val normMinutes = remMinutesAfterDays % 60L
        return NormalizedDuration(
            days = normDays,
            hours = normHours,
            minutes = normMinutes,
            totalSeconds = totalSeconds
        )
    }

    /**
     * Converts raw seconds into DHM breakdown using safe integer arithmetic.
     * Rounds down to minutes for DHM display without mutating underlying seconds.
     */
    fun toDhm(totalSeconds: Long): NormalizedDuration {
        val safeSeconds = totalSeconds.coerceAtLeast(0L)
        val totalMinutes = safeSeconds / SECONDS_PER_MINUTE
        val days = totalMinutes / (24L * 60L)
        val remAfterDays = totalMinutes % (24L * 60L)
        val hours = remAfterDays / 60L
        val minutes = remAfterDays % 60L
        return NormalizedDuration(days, hours, minutes, safeSeconds)
    }

    /**
     * Formats duration in Playora's canonical readable style, e.g.:
     * - 128d 14h 32m
     * - 2d 5h 08m
     * - 3h 05m
     * - 42m
     * - < 1m (when 1..59 seconds)
     * - 0m (when 0 seconds)
     */
    fun formatFull(totalSeconds: Long): String {
        val safe = totalSeconds.coerceAtLeast(0L)
        if (safe == 0L) return "0m"
        if (safe < SECONDS_PER_MINUTE) return "< 1m"
        val (days, hours, minutes, _) = toDhm(safe)
        return when {
            days > 0 -> String.format(Locale.US, "%dd %dh %02dm", days, hours, minutes)
            hours > 0 -> String.format(Locale.US, "%dh %02dm", hours, minutes)
            else -> String.format(Locale.US, "%dm", minutes)
        }
    }

    /**
     * Compact format for small cards, chart tooltips, and widgets.
     */
    fun formatCompact(totalSeconds: Long): String {
        val safe = totalSeconds.coerceAtLeast(0L)
        if (safe == 0L) return "0m"
        if (safe < SECONDS_PER_MINUTE) return "<1m"
        val (days, hours, minutes, _) = toDhm(safe)
        return when {
            days >= 10 -> "${days}d ${hours}h"
            days > 0 -> "${days}d ${hours}h ${minutes}m"
            hours > 0 && minutes > 0 -> "${hours}h ${minutes}m"
            hours > 0 -> "${hours}h"
            else -> "${minutes}m"
        }
    }

    /**
     * Total hours decimal string (e.g. "12.5h") for chart axes or concise labels.
     */
    fun formatHoursDecimal(totalSeconds: Long): String {
        val hours = totalSeconds.coerceAtLeast(0L) / 3600.0
        return if (hours >= 10.0) {
            String.format(Locale.US, "%.0fh", hours)
        } else {
            String.format(Locale.US, "%.1fh", hours)
        }
    }

    fun formatClock(epochMillis: Long, zoneIdStr: String? = null): String {
        val zone = runCatching {
            if (zoneIdStr.isNullOrBlank()) ZoneId.systemDefault() else ZoneId.of(zoneIdStr)
        }.getOrDefault(ZoneId.systemDefault())
        return Instant.ofEpochMilli(epochMillis).atZone(zone).format(clockFormatter)
    }

    fun formatShortDate(date: LocalDate): String = date.format(shortDateFormatter)

    fun formatFullDate(date: LocalDate): String = date.format(fullDateFormatter)

    fun formatMonthYear(date: LocalDate): String = date.format(monthYearFormatter)

    fun epochMillisToLocalDate(epochMillis: Long, zoneIdStr: String? = null): LocalDate {
        val zone = runCatching {
            if (zoneIdStr.isNullOrBlank()) ZoneId.systemDefault() else ZoneId.of(zoneIdStr)
        }.getOrDefault(ZoneId.systemDefault())
        return Instant.ofEpochMilli(epochMillis).atZone(zone).toLocalDate()
    }
}
