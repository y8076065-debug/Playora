package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.CollectionStatus
import com.example.domain.time.DateRangePreset
import com.example.domain.time.TimeAccountingEngine
import com.example.domain.time.TimeFormatter
import com.example.ui.PlayoraMainState
import com.example.ui.components.ActivityHeatmap
import com.example.ui.components.BarDatum
import com.example.ui.components.ComparisonBarDatum
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GameDistributionDonutChart
import com.example.ui.components.GlassFilterChip
import com.example.ui.components.GlassMetricCard
import com.example.ui.components.HorizontalBreakdownBars
import com.example.ui.components.MetricPillTile
import com.example.ui.components.PieSlice
import com.example.ui.components.PlayoraCard
import com.example.ui.components.PlayoraGlassCard
import com.example.ui.components.PlaytimeBarChart
import com.example.ui.components.PlaytimeTrendLineChart
import com.example.ui.components.SectionHeader
import com.example.ui.components.YearlyComparisonChart
import com.example.ui.theme.ChartPalette
import com.example.ui.theme.LocalPlayoraExtended
import java.time.Month
import java.time.format.TextStyle
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsScreen(
    state: PlayoraMainState,
    onOpenGameProfile: (Long) -> Unit,
    onOpenManualEntry: (Long?) -> Unit,
    onOpenComparisonLab: () -> Unit = {},
    onOpenWrapped: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val ext = LocalPlayoraExtended.current
    val today = state.today

    var selectedPreset by remember { mutableStateOf(DateRangePreset.LAST_30_DAYS) }
    var customStart by remember { mutableStateOf(today.minusDays(13)) }
    var customEnd by remember { mutableStateOf(today) }
    var showCustomDialog by remember { mutableStateOf(false) }
    var rankingLimit by remember { mutableIntStateOf(5) } // 5, 10, or Int.MAX_VALUE

    var filterCategory by remember { mutableStateOf<String?>(null) }
    var filterPlatform by remember { mutableStateOf<String?>(null) }
    var filterStatus by remember { mutableStateOf<CollectionStatus?>(null) }

    var compareGameAId by remember(state.games) { mutableStateOf(state.games.firstOrNull()?.id) }
    var compareGameBId by remember(state.games) { mutableStateOf(state.games.getOrNull(1)?.id) }

    val categories = remember(state.games) { state.games.map { it.category }.distinct().sorted() }
    val platforms = remember(state.games) { state.games.map { it.platform }.distinct().sorted() }

    val filteredGames = remember(state.games, state.metadataMap, filterCategory, filterPlatform, filterStatus) {
        state.games.filter { g ->
            val st = state.metadataMap[g.id]?.collectionStatus ?: CollectionStatus.BACKLOG
            (filterCategory == null || g.category == filterCategory) &&
                (filterPlatform == null || g.platform == filterPlatform) &&
                (filterStatus == null || st == filterStatus)
        }
    }
    val filteredGameIds = remember(filteredGames) { filteredGames.map { it.id }.toSet() }
    val filteredSessions = remember(state.sessions, filteredGameIds) {
        state.sessions.filter { it.gameId in filteredGameIds }
    }
    val filteredAdjustments = remember(state.adjustments, filteredGameIds) {
        state.adjustments.filter { it.gameId in filteredGameIds }
    }

    val rangeBounds = remember(selectedPreset, customStart, customEnd, today) {
        TimeAccountingEngine.resolveDateRange(selectedPreset, today, customStart, customEnd)
    }

    val rangeGameSummaries = remember(filteredGames, filteredSessions, filteredAdjustments, rangeBounds, state.preferences.weekStart, today) {
        filteredGames.map { game ->
            TimeAccountingEngine.summarizeGame(
                game = game,
                sessions = filteredSessions,
                adjustments = filteredAdjustments,
                today = today,
                weekStart = state.preferences.weekStart,
                range = rangeBounds
            )
        }
    }

    val rangeSessions = remember(filteredSessions, rangeBounds) {
        filteredSessions.filter { s ->
            val d = TimeFormatter.epochMillisToLocalDate(s.startEpochMillis, s.timeZoneId)
            (rangeBounds.startDate == null || !d.isBefore(rangeBounds.startDate)) &&
                (rangeBounds.endDate == null || !d.isAfter(rangeBounds.endDate))
        }
    }

    val filteredDailyMap = remember(filteredSessions, filteredAdjustments) {
        TimeAccountingEngine.buildDailyMap(filteredSessions, filteredAdjustments)
    }

    val insights = remember(filteredGames, filteredSessions, filteredAdjustments, state.globalSummary, rangeBounds) {
        TimeAccountingEngine.computeInsights(
            games = filteredGames,
            sessions = filteredSessions,
            adjustments = filteredAdjustments,
            global = state.globalSummary,
            range = rangeBounds
        )
    }

    val gameMap = remember(state.games) { state.games.associateBy { it.id } }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("stats_screen_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "stats_header") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Analytics & Charts", style = MaterialTheme.typography.headlineMedium)
                Text(
                    text = "Range: ${rangeBounds.label} · ${state.globalSummary.weekStartConventionLabel}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Playora 2.0 Quick Links to Comparison Lab & Wrapped
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(
                        onClick = onOpenComparisonLab,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("stats_open_compare_button")
                    ) {
                        Icon(Icons.Rounded.CompareArrows, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Compare Lab", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    FilledTonalButton(
                        onClick = onOpenWrapped,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("stats_open_wrapped_button")
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Wrapped", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }

                // Date range chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DateRangePreset.entries.forEach { preset ->
                        GlassFilterChip(
                            selected = selectedPreset == preset,
                            onClick = {
                                selectedPreset = preset
                                if (preset == DateRangePreset.CUSTOM) showCustomDialog = true
                            },
                            label = preset.label
                        )
                    }
                }
                if (selectedPreset == DateRangePreset.CUSTOM) {
                    OutlinedButton(onClick = { showCustomDialog = true }) {
                        Text("Custom: ${TimeFormatter.formatFullDate(customStart)} – ${TimeFormatter.formatFullDate(customEnd)}")
                    }
                }

                // Category, Platform & Status filters
                if (state.games.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (filterCategory != null || filterPlatform != null || filterStatus != null) {
                            GlassFilterChip(
                                selected = true,
                                onClick = {
                                    filterCategory = null
                                    filterPlatform = null
                                    filterStatus = null
                                },
                                label = "Clear filters ✕"
                            )
                        }
                        CollectionStatus.entries.forEach { st ->
                            GlassFilterChip(
                                selected = filterStatus == st,
                                onClick = { filterStatus = if (filterStatus == st) null else st },
                                label = st.label
                            )
                        }
                        categories.forEach { cat ->
                            GlassFilterChip(
                                selected = filterCategory == cat,
                                onClick = { filterCategory = if (filterCategory == cat) null else cat },
                                label = cat
                            )
                        }
                        platforms.forEach { plat ->
                            GlassFilterChip(
                                selected = filterPlatform == plat,
                                onClick = { filterPlatform = if (filterPlatform == plat) null else plat },
                                label = plat
                            )
                        }
                    }
                }
            }
        }

        if (state.sessions.isEmpty() && state.adjustments.isEmpty()) {
            item(key = "stats_empty") {
                EmptyStateCard(
                    icon = Icons.Rounded.Analytics,
                    title = "No gaming statistics yet",
                    message = "Once you record automatic or manual playtime, Playora builds interactive distribution, trend, heatmap, and comparison charts here.",
                    primaryButtonLabel = "Log first session",
                    onPrimaryClick = { onOpenManualEntry(null) }
                )
            }
        } else {
            // Range Key Metrics
            item(key = "stats_metrics") {
                val rangeTotalDated = rangeGameSummaries.sumOf { it.datedRangeSeconds }
                val rangePeriodAdj = rangeGameSummaries.sumOf { it.periodAdjustmentsInRangeSeconds }
                val rangeBaseline = if (selectedPreset == DateRangePreset.ALL_TIME) {
                    rangeGameSummaries.sumOf { it.lifetimeBaselineSeconds }
                } else 0L
                val longestInRange = rangeSessions.maxByOrNull { it.durationSeconds }
                val shortestInRange = rangeSessions.minByOrNull { it.durationSeconds }
                val g = state.globalSummary

                PlayoraCard {
                    SectionHeader(title = "Range overview")
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MetricPillTile(
                            label = if (selectedPreset == DateRangePreset.ALL_TIME) "Lifetime total" else "Dated in range",
                            value = TimeFormatter.formatFull(rangeTotalDated + rangePeriodAdj + rangeBaseline),
                            tint = ext.softLavender,
                            modifier = Modifier.weight(1f)
                        )
                        MetricPillTile(
                            label = "Sessions",
                            value = "${rangeSessions.size}",
                            tint = ext.skyBlue,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MetricPillTile(
                            label = "Avg daily (all time)",
                            value = TimeFormatter.formatFull(g.averageDailySeconds),
                            tint = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        MetricPillTile(
                            label = "Avg active day",
                            value = TimeFormatter.formatFull(g.averageActiveDaySeconds),
                            tint = ext.softCyan,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MetricPillTile(
                            label = "Longest session",
                            value = TimeFormatter.formatFull(longestInRange?.durationSeconds ?: 0L),
                            sublabel = longestInRange?.let { gameMap[it.gameId]?.name },
                            tint = ext.peach,
                            modifier = Modifier.weight(1f)
                        )
                        MetricPillTile(
                            label = "Shortest session",
                            value = TimeFormatter.formatFull(shortestInRange?.durationSeconds ?: 0L),
                            sublabel = shortestInRange?.let { gameMap[it.gameId]?.name },
                            tint = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (rangeBaseline > 0L || rangePeriodAdj > 0L) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Note: Includes ${TimeFormatter.formatFull(rangeBaseline + rangePeriodAdj)} from historical baselines / period-only adjustments (kept separate from daily bars).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Collection Status & Completion Breakdown (2.0)
            item(key = "stats_collection_status") {
                val statusSlices = remember(state.collectionOverview) {
                    CollectionStatus.entries.mapIndexedNotNull { idx, st ->
                        val secs = state.collectionOverview.playtimeByStatusSeconds[st] ?: 0L
                        if (secs <= 0L) null else PieSlice(st.label, secs, ChartPalette[idx % ChartPalette.size])
                    }
                }
                PlayoraGlassCard {
                    SectionHeader(
                        title = "Collection status & completion",
                        subtitle = "Average manual completion: ${state.collectionOverview.averageCompletionPercent}%"
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GlassMetricCard("Completed", "${state.collectionOverview.completedCount}", ext.softCyan, Modifier.weight(1f))
                        GlassMetricCard("Playing", "${state.collectionOverview.currentlyPlayingCount}", ext.softLavender, Modifier.weight(1f))
                        GlassMetricCard("Backlog", "${state.collectionOverview.backlogCount}", ext.peach, Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(10.dp))
                    HorizontalBreakdownBars(
                        entries = statusSlices,
                        emptyMessage = "Record playtime to see breakdown by collection status."
                    )
                }
            }

            // Personal Insights
            item(key = "stats_insights") {
                PlayoraGlassCard(useSoftTint = true) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Insights, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("Personal insights", style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(Modifier.height(8.dp))
                    val lines = buildList {
                        insights.mostPlayedGameName?.let {
                            add("Top game in range: $it (${TimeFormatter.formatFull(insights.mostPlayedGameSeconds)})")
                        }
                        insights.mostActiveWeekday?.let {
                            add("Most active weekday: ${it.getDisplayName(TextStyle.FULL, Locale.getDefault())}")
                        }
                        insights.weekChangePercent?.let { pct ->
                            val sign = if (pct >= 0) "+" else ""
                            add("Week-over-week change: $sign$pct% vs previous week")
                        }
                        insights.topCategory?.let {
                            add("Leading category: $it")
                        }
                    }
                    if (lines.isEmpty()) {
                        Text("Not enough dated sessions in this range for insights yet.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        lines.forEach { line ->
                            Text(
                                text = "• $line",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(vertical = 2.dp)
                            )
                        }
                    }
                }
            }

            // Donut chart by game
            item(key = "stats_donut") {
                val slices = remember(rangeGameSummaries, selectedPreset) {
                    rangeGameSummaries.mapIndexedNotNull { idx, s ->
                        val secs = if (selectedPreset == DateRangePreset.ALL_TIME) {
                            s.lifetimeSeconds
                        } else {
                            s.datedRangeSeconds + s.periodAdjustmentsInRangeSeconds
                        }
                        if (secs <= 0L) null
                        else PieSlice(
                            label = s.game.name,
                            seconds = secs,
                            color = Color(s.game.accentColorHex.toInt()).takeIf { s.game.accentColorHex != 0L }
                                ?: ChartPalette[idx % ChartPalette.size]
                        )
                    }
                }
                PlayoraCard {
                    SectionHeader(
                        title = "Share by game",
                        subtitle = if (selectedPreset == DateRangePreset.ALL_TIME) "Includes lifetime baselines" else "Dated & period entries in ${rangeBounds.label}"
                    )
                    Spacer(Modifier.height(10.dp))
                    GameDistributionDonutChart(slices = slices)
                }
            }

            // Weekly bar chart
            item(key = "stats_weekly_bar") {
                val weekStart = TimeAccountingEngine.startOfWeek(today, state.preferences.weekStart)
                val weekBars = (0..6).map { off ->
                    val d = weekStart.plusDays(off.toLong())
                    BarDatum(
                        label = d.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                        fullLabel = TimeFormatter.formatFullDate(d),
                        seconds = filteredDailyMap[d]?.totalSeconds ?: 0L
                    )
                }
                PlayoraCard {
                    SectionHeader(
                        title = "Weekly playtime",
                        subtitle = state.globalSummary.weekStartConventionLabel
                    )
                    Spacer(Modifier.height(10.dp))
                    PlaytimeBarChart(bars = weekBars)
                }
            }

            // Daily trend chart
            item(key = "stats_monthly_trend") {
                val trendStart = rangeBounds.startDate ?: today.minusDays(29)
                val trendEnd = rangeBounds.endDate ?: today
                val daySpan = (trendEnd.toEpochDay() - trendStart.toEpochDay()).coerceIn(1L, 90L).toInt()
                val actualStart = trendEnd.minusDays(daySpan.toLong())
                val trendPoints = (0..daySpan).map { off ->
                    val d = actualStart.plusDays(off.toLong())
                    BarDatum(
                        label = TimeFormatter.formatShortDate(d),
                        fullLabel = TimeFormatter.formatFullDate(d),
                        seconds = filteredDailyMap[d]?.totalSeconds ?: 0L
                    )
                }
                PlayoraCard {
                    SectionHeader(
                        title = "Daily trend",
                        subtitle = "${TimeFormatter.formatShortDate(actualStart)} – ${TimeFormatter.formatShortDate(trendEnd)}"
                    )
                    Spacer(Modifier.height(10.dp))
                    PlaytimeTrendLineChart(points = trendPoints)
                }
            }

            // Yearly comparison
            item(key = "stats_yearly_comp") {
                val y1 = today.year
                val y0 = y1 - 1
                val comp = Month.entries.map { m ->
                    ComparisonBarDatum(
                        label = m.getDisplayName(TextStyle.SHORT, Locale.getDefault()),
                        primarySeconds = filteredDailyMap.entries.filter { it.key.year == y1 && it.key.month == m }.sumOf { it.value.totalSeconds },
                        secondarySeconds = filteredDailyMap.entries.filter { it.key.year == y0 && it.key.month == m }.sumOf { it.value.totalSeconds }
                    )
                }
                PlayoraCard {
                    SectionHeader(title = "Yearly comparison", subtitle = "Dated sessions by month ($y1 vs $y0)")
                    Spacer(Modifier.height(10.dp))
                    YearlyComparisonChart(items = comp, primaryLabel = "$y1", secondaryLabel = "$y0")
                }
            }

            // Category distribution
            item(key = "stats_categories") {
                val catEntries = insights.categorySeconds.entries.mapIndexed { idx, (cat, secs) ->
                    PieSlice(cat, secs, ChartPalette[idx % ChartPalette.size])
                }
                PlayoraCard {
                    SectionHeader(title = "Playtime by category")
                    Spacer(Modifier.height(10.dp))
                    HorizontalBreakdownBars(
                        entries = catEntries,
                        emptyMessage = "No category data in this range."
                    )
                }
            }

            // Session-duration distribution
            item(key = "stats_duration_buckets") {
                PlayoraCard {
                    SectionHeader(
                        title = "Session length distribution",
                        subtitle = "Session counts by duration bucket (${rangeSessions.size} sessions)"
                    )
                    Spacer(Modifier.height(10.dp))
                    val rawCounts = listOf(
                        "Under 15m" to rangeSessions.count { it.durationSeconds < 15 * 60L },
                        "15–45m" to rangeSessions.count { it.durationSeconds in (15 * 60L) until (45 * 60L) },
                        "45–90m" to rangeSessions.count { it.durationSeconds in (45 * 60L) until (90 * 60L) },
                        "1.5–3h" to rangeSessions.count { it.durationSeconds in (90 * 60L) until (180 * 60L) },
                        "3h+" to rangeSessions.count { it.durationSeconds >= 180 * 60L }
                    )
                    if (rangeSessions.isEmpty()) {
                        Text("No sessions in this range.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        val maxCount = rawCounts.maxOf { it.second }.coerceAtLeast(1)
                        rawCounts.forEachIndexed { idx, (label, count) ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.width(84.dp))
                                LinearProgressIndicator(
                                    progress = { count.toFloat() / maxCount.toFloat() },
                                    color = ChartPalette[idx % ChartPalette.size],
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                )
                                Spacer(Modifier.width(10.dp))
                                Text("$count", style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(28.dp))
                            }
                        }
                    }
                }
            }

            // Game-vs-Game Comparison + link to full Comparison Lab
            if (state.games.size >= 2) {
                item(key = "stats_game_comparison") {
                    val sumA = state.gameSummaries.firstOrNull { it.game.id == compareGameAId }
                    val sumB = state.gameSummaries.firstOrNull { it.game.id == compareGameBId }
                    PlayoraCard {
                        SectionHeader(
                            title = "Quick comparison",
                            actionLabel = "Multi-game Lab",
                            onAction = onOpenComparisonLab
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            GamePickerDropdown(
                                label = "Game A",
                                games = state.games,
                                selectedId = compareGameAId,
                                onSelect = { compareGameAId = it },
                                modifier = Modifier.weight(1f)
                            )
                            GamePickerDropdown(
                                label = "Game B",
                                games = state.games,
                                selectedId = compareGameBId,
                                onSelect = { compareGameBId = it },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (sumA != null && sumB != null) {
                            Spacer(Modifier.height(12.dp))
                            CompareRow("Lifetime", TimeFormatter.formatCompact(sumA.lifetimeSeconds), TimeFormatter.formatCompact(sumB.lifetimeSeconds))
                            HorizontalDivider(color = ext.divider)
                            CompareRow("This week", TimeFormatter.formatCompact(sumA.thisWeekSeconds), TimeFormatter.formatCompact(sumB.thisWeekSeconds))
                            HorizontalDivider(color = ext.divider)
                            CompareRow("Sessions", "${sumA.sessionCount}", "${sumB.sessionCount}")
                            HorizontalDivider(color = ext.divider)
                            CompareRow("Avg session", TimeFormatter.formatCompact(sumA.averageSessionSeconds), TimeFormatter.formatCompact(sumB.averageSessionSeconds))
                            HorizontalDivider(color = ext.divider)
                            CompareRow("Longest", TimeFormatter.formatCompact(sumA.longestSessionSeconds), TimeFormatter.formatCompact(sumB.longestSessionSeconds))
                        }
                    }
                }
            }

            // Top 5 / Top 10 / All Ranking
            item(key = "stats_ranking") {
                val ranked = remember(rangeGameSummaries, rankingLimit, selectedPreset) {
                    rangeGameSummaries
                        .map { s ->
                            val secs = if (selectedPreset == DateRangePreset.ALL_TIME) s.lifetimeSeconds
                            else s.datedRangeSeconds + s.periodAdjustmentsInRangeSeconds
                            s to secs
                        }
                        .filter { it.second > 0L }
                        .sortedByDescending { it.second }
                        .take(rankingLimit)
                }
                PlayoraCard {
                    SectionHeader(title = "Game ranking")
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(5 to "Top 5", 10 to "Top 10", Int.MAX_VALUE to "All").forEach { (limit, lbl) ->
                            FilterChip(
                                selected = rankingLimit == limit,
                                onClick = { rankingLimit = limit },
                                label = { Text(lbl) }
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    if (ranked.isEmpty()) {
                        Text("No games with playtime in this range.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        ranked.forEachIndexed { idx, (summary, secs) ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenGameProfile(summary.game.id) }
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "#${idx + 1}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.width(34.dp)
                                )
                                Text(
                                    text = summary.game.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = TimeFormatter.formatFull(secs),
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }
                }
            }

            // Activity Heatmap
            item(key = "stats_heatmap") {
                PlayoraCard {
                    SectionHeader(title = "Activity heatmap", subtitle = "Last 12 weeks")
                    Spacer(Modifier.height(10.dp))
                    ActivityHeatmap(dailyMap = filteredDailyMap, endDate = today)
                }
            }

            // Milestones (optional)
            if (state.preferences.achievementsEnabled) {
                item(key = "stats_milestones") {
                    PlayoraCard {
                        SectionHeader(title = "Personal milestones")
                        Spacer(Modifier.height(10.dp))
                        state.milestones.forEach { m ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Rounded.EmojiEvents,
                                    contentDescription = null,
                                    tint = if (m.achieved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(m.title, style = MaterialTheme.typography.titleSmall)
                                        Text(m.detailLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Text(m.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCustomDialog) {
        CustomDateRangeDialog(
            initialStart = customStart,
            initialEnd = customEnd,
            onApply = { s, e ->
                customStart = s
                customEnd = e
                showCustomDialog = false
            },
            onDismiss = { showCustomDialog = false }
        )
    }
}

@Composable
private fun CompareRow(label: String, a: String, b: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(a, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            b,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.weight(1f),
            textAlign = androidx.compose.ui.text.style.TextAlign.End
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GamePickerDropdown(
    label: String,
    games: List<com.example.data.local.GameEntity>,
    selectedId: Long?,
    onSelect: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedName = games.firstOrNull { it.id == selectedId }?.name ?: "Choose game"
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded },
        modifier = modifier
    ) {
        OutlinedTextField(
            value = selectedName,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            singleLine = true,
            modifier = Modifier
                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                .fillMaxWidth()
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            games.forEach { g ->
                DropdownMenuItem(
                    text = { Text(g.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    onClick = {
                        onSelect(g.id)
                        expanded = false
                    }
                )
            }
        }
    }
}
