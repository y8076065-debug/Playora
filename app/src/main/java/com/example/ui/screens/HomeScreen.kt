package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.MoreTime
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.CollectionStatus
import com.example.data.local.GoalStatus
import com.example.data.prefs.DashboardCardConfig
import com.example.data.prefs.DashboardCardId
import com.example.data.prefs.defaultDashboardCards
import com.example.domain.time.TimeAccountingEngine
import com.example.domain.time.TimeFormatter
import com.example.tracking.TrackingDiagnostics
import com.example.tracking.TrackingEngineStatus
import com.example.ui.PlayoraMainState
import com.example.ui.components.ActivityHeatmap
import com.example.ui.components.BarDatum
import com.example.ui.components.ComparisonBarDatum
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GameAvatar
import com.example.ui.components.GameDistributionDonutChart
import com.example.ui.components.GlassBottomSheet
import com.example.ui.components.GlassMetricCard
import com.example.ui.components.GlassSectionHeader
import com.example.ui.components.MetricPillTile
import com.example.ui.components.PieSlice
import com.example.ui.components.PlayoraCard
import com.example.ui.components.PlayoraGlassCard
import com.example.ui.components.PlayoraWordmark
import com.example.ui.components.PlaytimeBarChart
import com.example.ui.components.PlaytimeTrendLineChart
import com.example.ui.components.SectionHeader
import com.example.ui.components.TrackingStatusPill
import com.example.ui.components.YearlyComparisonChart
import com.example.ui.theme.ChartPalette
import com.example.ui.theme.LocalPlayoraExtended
import java.time.Month
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun HomeScreen(
    state: PlayoraMainState,
    diagnostics: TrackingDiagnostics,
    onOpenTrackingSheet: () -> Unit,
    onOpenAddGame: () -> Unit,
    onOpenScanApps: () -> Unit,
    onOpenManualEntry: (Long?) -> Unit,
    onOpenGameProfile: (Long) -> Unit,
    onOpenStats: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenJournal: () -> Unit = {},
    onOpenGoals: () -> Unit = {},
    onOpenComparisonLab: () -> Unit = {},
    onOpenWrapped: () -> Unit = {},
    onSaveDashboardCards: (List<DashboardCardConfig>) -> Unit,
    onLoadDemoData: () -> Unit,
    onRemoveDemoData: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalPlayoraExtended.current
    var showCustomizeSheet by remember { mutableStateOf(false) }

    val today = state.today
    val gameMap = remember(state.games) { state.games.associateBy { it.id } }
    val visibleCards = remember(state.preferences.dashboardCards) {
        state.preferences.dashboardCards
            .distinctBy { it.id }
            .filter { it.visible }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("home_screen_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Top Brand & Tracking Pill
        item(key = "home_header") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PlayoraWordmark(showTagline = false)
                    TrackingStatusPill(
                        status = diagnostics.engineStatus,
                        onClick = onOpenTrackingSheet
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Your gaming universe",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Offline-first · ${state.globalSummary.weekStartConventionLabel}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = { showCustomizeSheet = true },
                        modifier = Modifier.testTag("customize_dashboard_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DashboardCustomize,
                            contentDescription = "Customize dashboard cards",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                // Quick actions row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(
                        onClick = onOpenAddGame,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_add_game_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Add game", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    FilledTonalButton(
                        onClick = { onOpenManualEntry(null) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_log_time_button")
                    ) {
                        Icon(Icons.Rounded.MoreTime, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Log time", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }

                // Playora 2.0 Companion Tools Strip (secondary destinations without crowding bottom bar)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CompanionToolPill(
                        icon = Icons.Rounded.MenuBook,
                        label = "Journal",
                        tint = ext.softLavender,
                        onClick = onOpenJournal,
                        testTag = "home_open_journal_button"
                    )
                    CompanionToolPill(
                        icon = Icons.Rounded.Flag,
                        label = "Goals",
                        tint = ext.softCyan,
                        onClick = onOpenGoals,
                        testTag = "home_open_goals_button"
                    )
                    CompanionToolPill(
                        icon = Icons.Rounded.CompareArrows,
                        label = "Compare Lab",
                        tint = ext.skyBlue,
                        onClick = onOpenComparisonLab,
                        testTag = "home_open_compare_button"
                    )
                    CompanionToolPill(
                        icon = Icons.Rounded.AutoAwesome,
                        label = "Wrapped",
                        tint = ext.peach,
                        onClick = onOpenWrapped,
                        testTag = "home_open_wrapped_button"
                    )
                }
            }
        }

        // Demo banner if user loaded sample data
        if (state.hasDemoData) {
            item(key = "demo_banner") {
                PlayoraGlassCard(containerColor = ext.peach) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Sample demo data active",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Clearly marked entries for previewing charts. Remove anytime.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = onRemoveDemoData) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Remove")
                        }
                    }
                }
            }
        }

        // Permission or Empty onboarding banner
        if (diagnostics.engineStatus == TrackingEngineStatus.PERMISSION_NEEDED && state.games.isNotEmpty()) {
            item(key = "permission_banner") {
                PlayoraGlassCard(containerColor = ext.warningContainer) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Automatic tracking needs Usage Access",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "Playora only checks packages you pick. Manual logging works either way.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = onOpenTrackingSheet) {
                            Text("Setup")
                        }
                    }
                }
            }
        }

        if (state.games.isEmpty() && !state.isLoading) {
            item(key = "first_run_empty") {
                EmptyStateCard(
                    icon = Icons.Rounded.SportsEsports,
                    title = "Welcome to Playora",
                    message = "Everything stays 100% private on your phone. Add installed Android games for automatic tracking, or create entries for PC, console, and emulator games.",
                    primaryButtonLabel = "Scan installed apps",
                    onPrimaryClick = onOpenScanApps,
                    secondaryButtonLabel = "Add manually",
                    onSecondaryClick = onOpenAddGame
                )
            }
            item(key = "first_run_demo_option") {
                PlayoraGlassCard(useSoftTint = true) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text("Want to preview charts first?", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Load temporary sample games & sessions (one tap to remove).",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        TextButton(onClick = onLoadDemoData) {
                            Text("Try demo")
                        }
                    }
                }
            }
        }

        // Dynamic customized dashboard cards
        items(visibleCards, key = { it.id.name }) { cardConfig ->
            when (cardConfig.id) {
                DashboardCardId.LIFETIME_HERO -> {
                    val g = state.globalSummary
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.large)
                            .background(
                                Brush.linearGradient(
                                    listOf(ext.softLavender, ext.skyBlue)
                                )
                            )
                            .padding(if (cardConfig.compactMode) 16.dp else 20.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "TOTAL LIFETIME GAMING TIME",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = TimeFormatter.formatFull(g.lifetimeSeconds),
                                style = if (cardConfig.compactMode) MaterialTheme.typography.headlineLarge else MaterialTheme.typography.displayMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.testTag("home_lifetime_total")
                            )
                            val note = buildString {
                                append("Across ${g.activeGamesCount} active ${if (g.activeGamesCount == 1) "game" else "games"}")
                                append(" · ${g.totalSessionsCount} recorded ${if (g.totalSessionsCount == 1) "session" else "sessions"}")
                                if (g.lifetimeBaselineSeconds > 0L) {
                                    append(" · includes ${TimeFormatter.formatCompact(g.lifetimeBaselineSeconds)} prior baseline")
                                }
                            }
                            Text(
                                text = note,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                DashboardCardId.QUICK_PERIODS -> {
                    val g = state.globalSummary
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionHeader(title = "Playtime at a glance")
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MetricPillTile("Today", TimeFormatter.formatFull(g.todaySeconds), ext.softLavender, Modifier.weight(1f))
                            MetricPillTile("Yesterday", TimeFormatter.formatFull(g.yesterdaySeconds), ext.skyBlue, Modifier.weight(1f))
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MetricPillTile("This week", TimeFormatter.formatFull(g.thisWeekSeconds), ext.softCyan, Modifier.weight(1f))
                            MetricPillTile("This month", TimeFormatter.formatFull(g.thisMonthSeconds), ext.peach, Modifier.weight(1f))
                        }
                        if (!cardConfig.compactMode) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                MetricPillTile("This year", TimeFormatter.formatFull(g.thisYearSeconds), MaterialTheme.colorScheme.surface, Modifier.weight(1f))
                                MetricPillTile("Daily avg", TimeFormatter.formatFull(g.averageDailySeconds), MaterialTheme.colorScheme.surface, Modifier.weight(1f))
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                MetricPillTile(
                                    "Tracked games",
                                    "${g.activeGamesCount}",
                                    MaterialTheme.colorScheme.surface,
                                    Modifier.weight(1f),
                                    sublabel = if (g.archivedGamesCount > 0) "${g.archivedGamesCount} archived" else null
                                )
                                MetricPillTile("Total sessions", "${g.totalSessionsCount}", MaterialTheme.colorScheme.surface, Modifier.weight(1f))
                            }
                        }
                    }
                }

                DashboardCardId.COLLECTION_PROGRESS -> {
                    val ov = state.collectionOverview
                    PlayoraGlassCard {
                        GlassSectionHeader(
                            title = "Collection progress",
                            subtitle = "Completion is manually curated per game"
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            GlassMetricCard(
                                label = "Avg completion",
                                value = "${ov.averageCompletionPercent}%",
                                tint = ext.softLavender,
                                modifier = Modifier.weight(1f)
                            )
                            GlassMetricCard(
                                label = "Playing now",
                                value = "${ov.currentlyPlayingCount}",
                                tint = ext.skyBlue,
                                modifier = Modifier.weight(1f)
                            )
                            GlassMetricCard(
                                label = "Completed",
                                value = "${ov.completedCount}",
                                tint = ext.softCyan,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                DashboardCardId.BACKLOG_COUNT -> {
                    val ov = state.collectionOverview
                    PlayoraGlassCard {
                        GlassSectionHeader(
                            title = "Backlog & library status",
                            subtitle = "${ov.backlogCount} in backlog"
                        )
                        Spacer(Modifier.height(8.dp))
                        CollectionStatus.entries.forEach { st ->
                            val count = ov.statusCounts[st] ?: 0
                            if (count > 0 || !cardConfig.compactMode) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 3.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(st.label, style = MaterialTheme.typography.bodySmall)
                                    Text(
                                        "$count",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }

                DashboardCardId.RECENTLY_COMPLETED -> {
                    val completed = remember(state.games, state.metadataMap) {
                        state.games
                            .filter { g ->
                                val st = state.metadataMap[g.id]?.collectionStatus
                                st == CollectionStatus.COMPLETED || st == CollectionStatus.COMPLETED_100
                            }
                            .sortedByDescending { state.metadataMap[it.id]?.completedAtEpochDay ?: it.updatedAt }
                            .take(if (cardConfig.compactMode) 2 else 4)
                    }
                    PlayoraGlassCard {
                        GlassSectionHeader(title = "Recently completed")
                        Spacer(Modifier.height(8.dp))
                        if (completed.isEmpty()) {
                            Text(
                                "Mark a game as Completed or 100% Completed in its profile.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            completed.forEach { g ->
                                val meta = state.metadataMap[g.id]
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onOpenGameProfile(g.id) }
                                        .padding(vertical = 5.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(g.name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                    Text(
                                        meta?.collectionStatus?.label ?: "Completed",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ext.success
                                    )
                                }
                            }
                        }
                    }
                }

                DashboardCardId.ACTIVE_GOALS -> {
                    val activeGoals = remember(state.evaluatedGoals) {
                        state.evaluatedGoals.filter { it.goal.status == GoalStatus.ACTIVE }.take(if (cardConfig.compactMode) 2 else 3)
                    }
                    PlayoraGlassCard {
                        GlassSectionHeader(
                            title = "Active personal goals",
                            actionLabel = "Manage",
                            onAction = onOpenGoals
                        )
                        Spacer(Modifier.height(8.dp))
                        if (activeGoals.isEmpty()) {
                            Text(
                                "No active goals set. Tap Manage to create optional goals.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            activeGoals.forEach { ev ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            ev.goal.title,
                                            style = MaterialTheme.typography.labelLarge,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(ev.progressLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                    }
                                    LinearProgressIndicator(
                                        progress = { ev.progressFraction },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(5.dp)
                                            .clip(RoundedCornerShape(3.dp))
                                    )
                                }
                            }
                        }
                    }
                }

                DashboardCardId.RECENT_JOURNAL -> {
                    val previewEntries = remember(state.journalEntries) {
                        state.journalEntries.take(if (cardConfig.compactMode) 1 else 2)
                    }
                    PlayoraGlassCard(useSoftTint = true) {
                        GlassSectionHeader(
                            title = "Journal preview",
                            subtitle = "Opt-in private notes",
                            actionLabel = "Open",
                            onAction = onOpenJournal
                        )
                        Spacer(Modifier.height(8.dp))
                        if (previewEntries.isEmpty()) {
                            Text(
                                "No journal entries yet.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            previewEntries.forEach { entry ->
                                Column(modifier = Modifier.padding(vertical = 4.dp)) {
                                    Text(entry.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    if (entry.body.isNotBlank()) {
                                        Text(
                                            entry.body,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                DashboardCardId.RECENT_GAMES -> {
                    val recent = remember(state.gameSummaries, cardConfig.compactMode) {
                        state.gameSummaries
                            .filter { !it.game.isArchived }
                            .sortedWith(
                                compareByDescending<com.example.domain.time.GameAggregateSummary> {
                                    it.lastPlayedDate?.toEpochDay() ?: -1L
                                }.thenByDescending { it.lifetimeSeconds }
                            )
                            .take(if (cardConfig.compactMode) 3 else 5)
                    }
                    PlayoraCard {
                        SectionHeader(
                            title = "Recent games",
                            actionLabel = if (state.games.isNotEmpty()) "All" else null,
                            onAction = onOpenStats
                        )
                        Spacer(Modifier.height(10.dp))
                        if (recent.isEmpty()) {
                            Text(
                                text = "Add games to see your recent library here.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            recent.forEachIndexed { idx, summary ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { onOpenGameProfile(summary.game.id) }
                                        .padding(vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    GameAvatar(game = summary.game, size = 42.dp)
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = summary.game.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = summary.lastPlayedDate?.let { "Last played ${TimeFormatter.formatShortDate(it)}" }
                                                ?: "${summary.game.platform} · No sessions yet",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = TimeFormatter.formatCompact(summary.lifetimeSeconds),
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                if (idx < recent.lastIndex) {
                                    HorizontalDivider(color = ext.divider)
                                }
                            }
                        }
                    }
                }

                DashboardCardId.WEEKLY_BAR -> {
                    val weekStart = remember(today, state.preferences.weekStart) {
                        TimeAccountingEngine.startOfWeek(today, state.preferences.weekStart)
                    }
                    val bars = remember(state.dailyMap, weekStart) {
                        (0..6).map { offset ->
                            val day = weekStart.plusDays(offset.toLong())
                            BarDatum(
                                label = day.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                                fullLabel = TimeFormatter.formatFullDate(day),
                                seconds = state.dailyMap[day]?.totalSeconds ?: 0L
                            )
                        }
                    }
                    PlayoraCard {
                        SectionHeader(
                            title = "This week",
                            subtitle = state.globalSummary.weekStartConventionLabel,
                            actionLabel = "Stats",
                            onAction = onOpenStats
                        )
                        Spacer(Modifier.height(10.dp))
                        PlaytimeBarChart(bars = bars)
                    }
                }

                DashboardCardId.PIE_DISTRIBUTION -> {
                    val slices = remember(state.gameSummaries) {
                        state.gameSummaries
                            .filter { it.lifetimeSeconds > 0L }
                            .mapIndexed { idx, s ->
                                PieSlice(
                                    label = s.game.name,
                                    seconds = s.lifetimeSeconds,
                                    color = Color(s.game.accentColorHex.toInt()).takeIf { s.game.accentColorHex != 0L }
                                        ?: ChartPalette[idx % ChartPalette.size]
                                )
                            }
                    }
                    PlayoraCard {
                        SectionHeader(
                            title = "Time by game",
                            subtitle = "Lifetime share across your library"
                        )
                        Spacer(Modifier.height(10.dp))
                        GameDistributionDonutChart(slices = slices)
                    }
                }

                DashboardCardId.MONTHLY_TREND -> {
                    val monthDays = remember(today, state.dailyMap) {
                        val start = today.minusDays(29)
                        (0..29).map { offset ->
                            val d = start.plusDays(offset.toLong())
                            BarDatum(
                                label = TimeFormatter.formatShortDate(d),
                                fullLabel = TimeFormatter.formatFullDate(d),
                                seconds = state.dailyMap[d]?.totalSeconds ?: 0L
                            )
                        }
                    }
                    PlayoraCard {
                        SectionHeader(title = "30-day trend")
                        Spacer(Modifier.height(10.dp))
                        PlaytimeTrendLineChart(points = monthDays)
                    }
                }

                DashboardCardId.YEARLY_COMPARISON -> {
                    val thisYear = today.year
                    val prevYear = thisYear - 1
                    val compData = remember(state.dailyMap, thisYear) {
                        Month.entries.map { month ->
                            val thisMonthSecs = state.dailyMap.entries
                                .filter { (d, _) -> d.year == thisYear && d.month == month }
                                .sumOf { it.value.totalSeconds }
                            val prevMonthSecs = state.dailyMap.entries
                                .filter { (d, _) -> d.year == prevYear && d.month == month }
                                .sumOf { it.value.totalSeconds }
                            ComparisonBarDatum(
                                label = month.getDisplayName(TextStyle.SHORT, Locale.getDefault()),
                                primarySeconds = thisMonthSecs,
                                secondarySeconds = prevMonthSecs
                            )
                        }
                    }
                    PlayoraCard {
                        SectionHeader(title = "Yearly comparison")
                        Spacer(Modifier.height(10.dp))
                        YearlyComparisonChart(
                            items = compData,
                            primaryLabel = "$thisYear",
                            secondaryLabel = "$prevYear"
                        )
                    }
                }

                DashboardCardId.TOP_RANKING -> {
                    val top = remember(state.gameSummaries, cardConfig.compactMode) {
                        state.gameSummaries
                            .filter { it.lifetimeSeconds > 0L }
                            .sortedByDescending { it.lifetimeSeconds }
                            .take(if (cardConfig.compactMode) 3 else 5)
                    }
                    PlayoraCard {
                        SectionHeader(title = "Most-played games")
                        Spacer(Modifier.height(10.dp))
                        if (top.isEmpty()) {
                            Text(
                                text = "Log or track playtime to rank your top games.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            top.forEachIndexed { idx, s ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onOpenGameProfile(s.game.id) }
                                        .padding(vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer
                                    ) {
                                        Text(
                                            text = "#${idx + 1}",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = s.game.name,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = TimeFormatter.formatFull(s.lifetimeSeconds),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }

                DashboardCardId.SESSION_HIGHLIGHTS -> {
                    val g = state.globalSummary
                    PlayoraCard {
                        SectionHeader(title = "Session highlights")
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MetricPillTile(
                                label = "Longest session",
                                value = TimeFormatter.formatFull(g.longestSessionSeconds),
                                sublabel = g.longestSessionGameName ?: "No sessions yet",
                                tint = ext.peach,
                                modifier = Modifier.weight(1f)
                            )
                            MetricPillTile(
                                label = "Avg session",
                                value = TimeFormatter.formatFull(g.averageSessionSeconds),
                                sublabel = "${g.totalSessionsCount} total",
                                tint = ext.softCyan,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                DashboardCardId.HEATMAP -> {
                    PlayoraCard {
                        SectionHeader(
                            title = "Activity calendar",
                            subtitle = "Last 12 weeks of dated playtime",
                            actionLabel = "Calendar",
                            onAction = onOpenHistory
                        )
                        Spacer(Modifier.height(10.dp))
                        ActivityHeatmap(dailyMap = state.dailyMap, endDate = today)
                    }
                }

                DashboardCardId.RECENT_ACTIVITY -> {
                    val recentSessions = remember(state.sessions, cardConfig.compactMode) {
                        state.sessions.take(if (cardConfig.compactMode) 2 else 4)
                    }
                    PlayoraCard {
                        SectionHeader(
                            title = "Recent sessions",
                            actionLabel = "History",
                            onAction = onOpenHistory
                        )
                        Spacer(Modifier.height(10.dp))
                        if (recentSessions.isEmpty()) {
                            Text(
                                text = "No sessions recorded yet.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            recentSessions.forEachIndexed { idx, s ->
                                val gName = gameMap[s.gameId]?.name ?: "Unknown game"
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(gName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        val date = TimeFormatter.epochMillisToLocalDate(s.startEpochMillis, s.timeZoneId)
                                        Text(
                                            text = "${TimeFormatter.formatShortDate(date)} · ${s.source.label}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = TimeFormatter.formatFull(s.durationSeconds),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                if (idx < recentSessions.lastIndex) HorizontalDivider(color = ext.divider)
                            }
                        }
                    }
                }

                DashboardCardId.ACHIEVEMENTS -> {
                    if (state.preferences.achievementsEnabled) {
                        val nextOrAchieved = remember(state.milestones, cardConfig.compactMode) {
                            state.milestones.take(if (cardConfig.compactMode) 2 else 4)
                        }
                        PlayoraCard {
                            SectionHeader(
                                title = "Personal milestones",
                                subtitle = "Informational milestones · can be turned off in Settings"
                            )
                            Spacer(Modifier.height(10.dp))
                            nextOrAchieved.forEach { m ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.EmojiEvents,
                                        contentDescription = null,
                                        tint = if (m.achieved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(m.title, style = MaterialTheme.typography.labelLarge)
                                            Text(m.detailLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        LinearProgressIndicator(
                                            progress = { m.progressFraction },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(5.dp)
                                                .clip(RoundedCornerShape(3.dp))
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCustomizeSheet) {
        DashboardCustomizeSheet(
            cards = state.preferences.dashboardCards,
            onSave = { updated ->
                onSaveDashboardCards(updated.distinctBy { it.id })
                showCustomizeSheet = false
            },
            onDismiss = { showCustomizeSheet = false }
        )
    }
}

@Composable
private fun CompanionToolPill(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = tint,
        border = androidx.compose.foundation.BorderStroke(1.dp, LocalPlayoraExtended.current.glassBorder),
        modifier = Modifier.testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DashboardCustomizeSheet(
    cards: List<DashboardCardConfig>,
    onSave: (List<DashboardCardConfig>) -> Unit,
    onDismiss: () -> Unit
) {
    var draft by remember(cards) { mutableStateOf(cards.distinctBy { it.id }) }

    GlassBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Customize Home", style = MaterialTheme.typography.titleLarge)
                TextButton(onClick = { draft = defaultDashboardCards() }) {
                    Text("Reset default")
                }
            }
            Text(
                text = "Reorder cards, toggle visibility, or enable compact mode per card.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(380.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(draft.size, key = { draft[it].id.name }) { idx ->
                    val item = draft[idx]
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.id.title, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        item.id.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        if (idx > 0) {
                                            val mutable = draft.toMutableList()
                                            val moved = mutable.removeAt(idx)
                                            mutable.add(idx - 1, moved)
                                            draft = mutable
                                        }
                                    },
                                    enabled = idx > 0
                                ) {
                                    Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move up")
                                }
                                IconButton(
                                    onClick = {
                                        if (idx < draft.lastIndex) {
                                            val mutable = draft.toMutableList()
                                            val moved = mutable.removeAt(idx)
                                            mutable.add(idx + 1, moved)
                                            draft = mutable
                                        }
                                    },
                                    enabled = idx < draft.lastIndex
                                ) {
                                    Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move down")
                                }
                                Switch(
                                    checked = item.visible,
                                    onCheckedChange = { checked ->
                                        draft = draft.mapIndexed { i, c -> if (i == idx) c.copy(visible = checked) else c }
                                    }
                                )
                            }
                            if (item.visible) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.clickable {
                                        draft = draft.mapIndexed { i, c ->
                                            if (i == idx) c.copy(compactMode = !c.compactMode) else c
                                        }
                                    }
                                ) {
                                    Checkbox(
                                        checked = item.compactMode,
                                        onCheckedChange = { cmp ->
                                            draft = draft.mapIndexed { i, c ->
                                                if (i == idx) c.copy(compactMode = cmp) else c
                                            }
                                        }
                                    )
                                    Text("Compact layout", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }

            Button(
                onClick = { onSave(draft) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp)
            ) {
                Text("Save dashboard layout")
            }
        }
    }
}
