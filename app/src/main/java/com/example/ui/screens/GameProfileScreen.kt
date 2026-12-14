package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.HistoryEdu
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.MoreTime
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.AdjustmentScope
import com.example.data.local.CollectionStatus
import com.example.data.local.GameCollectionMetadataEntity
import com.example.data.local.GameEntity
import com.example.data.local.GameProgressItemEntity
import com.example.data.local.PlaySessionEntity
import com.example.data.local.ProgressItemType
import com.example.data.local.SessionSource
import com.example.domain.time.DateRangePreset
import com.example.domain.time.TimeAccountingEngine
import com.example.domain.time.TimeFormatter
import com.example.ui.PlayoraMainState
import com.example.ui.components.BarDatum
import com.example.ui.components.ComparisonBarDatum
import com.example.ui.components.GameAvatar
import com.example.ui.components.GlassFilterChip
import com.example.ui.components.GlassSectionHeader
import com.example.ui.components.MetricPillTile
import com.example.ui.components.PlayoraCard
import com.example.ui.components.PlayoraConfirmDialog
import com.example.ui.components.PlayoraGlassCard
import com.example.ui.components.PlaytimeBarChart
import com.example.ui.components.PlaytimeTrendLineChart
import com.example.ui.components.SectionHeader
import com.example.ui.components.YearlyComparisonChart
import com.example.ui.theme.LocalPlayoraExtended
import java.time.Instant
import java.time.LocalDate
import java.time.Month
import java.time.ZoneOffset
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

private enum class GameProfileSection(val label: String) {
    OVERVIEW("Overview"),
    STATISTICS("Statistics"),
    PROGRESS("Progress"),
    SESSIONS("Sessions"),
    JOURNAL("Journal"),
    NOTES("Notes & Info")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GameProfileScreen(
    gameId: Long,
    state: PlayoraMainState,
    onBack: () -> Unit,
    onEditGame: (GameEntity) -> Unit,
    onUpdateGame: (GameEntity) -> Unit = {},
    onUpsertMetadata: (GameCollectionMetadataEntity) -> Unit = {},
    onAddProgressItem: (Long, String, ProgressItemType) -> Unit = { _, _, _ -> },
    onToggleProgressItem: (GameProgressItemEntity) -> Unit = {},
    onDeleteProgressItem: (Long) -> Unit = {},
    onOpenJournalForGame: (Long) -> Unit = {},
    onToggleFavourite: (Long, Boolean) -> Unit,
    onSetArchived: (Long, Boolean) -> Unit,
    onSetTrackingEnabled: (Long, Boolean) -> Unit,
    onDeleteGamePermanently: (GameEntity) -> Unit,
    onAddManualSession: (Long) -> Unit,
    onAddAdjustment: (Long) -> Unit,
    onEditOrCorrectSession: (PlaySessionEntity) -> Unit,
    onDeleteSession: (Long) -> Unit,
    onDeleteAdjustment: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val ext = LocalPlayoraExtended.current
    val game = state.games.firstOrNull { it.id == gameId }

    if (game == null) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Game Profile") },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                        }
                    }
                )
            }
        ) { pad ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(pad)
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("This game entry was removed.", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(12.dp))
                Button(onClick = onBack) { Text("Back to library") }
            }
        }
        return
    }

    val today = state.today
    val metadata = state.metadataMap[gameId] ?: GameCollectionMetadataEntity(gameId = gameId)
    val progressItems = state.progressItemsByGame[gameId].orEmpty()
    val linkedJournalEntries = remember(state.journalEntries, gameId) {
        state.journalEntries.filter { it.gameId == gameId }
    }

    var activeSection by remember { mutableStateOf(GameProfileSection.OVERVIEW) }
    var selectedPreset by remember { mutableStateOf(DateRangePreset.ALL_TIME) }
    var customStart by remember { mutableStateOf(today.minusDays(13)) }
    var customEnd by remember { mutableStateOf(today) }
    var showCustomPicker by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var pickingDateTarget by remember { mutableStateOf<String?>(null) } // "start" or "complete"

    val rangeBounds = remember(selectedPreset, customStart, customEnd, today) {
        TimeAccountingEngine.resolveDateRange(selectedPreset, today, customStart, customEnd)
    }

    val summary = remember(game, state.sessions, state.adjustments, rangeBounds, state.preferences.weekStart, today) {
        TimeAccountingEngine.summarizeGame(
            game = game,
            sessions = state.sessions,
            adjustments = state.adjustments,
            today = today,
            weekStart = state.preferences.weekStart,
            range = rangeBounds
        )
    }

    val gameSessions = remember(state.sessions, gameId, rangeBounds) {
        state.sessions
            .filter { it.gameId == gameId }
            .filter { s ->
                val d = TimeFormatter.epochMillisToLocalDate(s.startEpochMillis, s.timeZoneId)
                (rangeBounds.startDate == null || !d.isBefore(rangeBounds.startDate)) &&
                    (rangeBounds.endDate == null || !d.isAfter(rangeBounds.endDate))
            }
    }

    val gameAdjustments = remember(state.adjustments, gameId) {
        state.adjustments.filter { it.gameId == gameId }
    }

    val gameDailyMap = remember(state.sessions, state.adjustments, gameId) {
        TimeAccountingEngine.buildDailyMap(
            sessions = state.sessions.filter { it.gameId == gameId },
            adjustments = state.adjustments.filter { it.gameId == gameId }
        )
    }

    val gameAccent = Color(game.accentColorHex.toInt())

    Scaffold(
        modifier = modifier.testTag("game_profile_screen"),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                title = {
                    Text(
                        text = game.name,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("profile_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { onToggleFavourite(game.id, game.isFavourite) }) {
                        Icon(
                            imageVector = if (game.isFavourite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                            contentDescription = "Toggle favourite",
                            tint = if (game.isFavourite) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { onEditGame(game) }) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Edit game")
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Persistent Compact Header
            item(key = "profile_header") {
                PlayoraGlassCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        GameAvatar(game = game, size = 60.dp)
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(game.name, style = MaterialTheme.typography.headlineSmall)
                            Text(
                                text = "${game.category} · ${game.platform} · ${metadata.collectionStatus.label}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = TimeFormatter.formatFull(summary.lifetimeSeconds) +
                                    (metadata.personalRating?.let { " · ★ ${String.format("%.1f", it)}" } ?: ""),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { onAddManualSession(game.id) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.MoreTime, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Log session", maxLines = 1)
                        }
                        FilledTonalButton(
                            onClick = { onAddAdjustment(game.id) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.HistoryEdu, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Import total", maxLines = 1)
                        }
                    }
                }
            }

            // Section Switcher Tabs
            item(key = "profile_section_tabs") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GameProfileSection.entries.forEach { sec ->
                        GlassFilterChip(
                            selected = activeSection == sec,
                            onClick = { activeSection = sec },
                            label = sec.label,
                            modifier = Modifier.testTag("profile_tab_${sec.name.lowercase()}")
                        )
                    }
                }
            }

            when (activeSection) {
                GameProfileSection.OVERVIEW -> {
                    item(key = "overview_status_rating") {
                        PlayoraGlassCard {
                            GlassSectionHeader(title = "Collection status", subtitle = "Manually curated status & rating")
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CollectionStatus.entries.forEach { st ->
                                    GlassFilterChip(
                                        selected = metadata.collectionStatus == st,
                                        onClick = {
                                            val completedDay = if (
                                                (st == CollectionStatus.COMPLETED || st == CollectionStatus.COMPLETED_100) &&
                                                metadata.completedAtEpochDay == null
                                            ) {
                                                today.toEpochDay()
                                            } else {
                                                metadata.completedAtEpochDay
                                            }
                                            onUpsertMetadata(
                                                metadata.copy(
                                                    collectionStatus = st,
                                                    completedAtEpochDay = completedDay,
                                                    updatedAt = System.currentTimeMillis()
                                                )
                                            )
                                        },
                                        label = st.label
                                    )
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            HorizontalDivider(color = ext.divider)
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Personal rating: " + (metadata.personalRating?.let { "${String.format("%.1f", it)} / 10" } ?: "Not rated"),
                                    style = MaterialTheme.typography.titleSmall
                                )
                                if (metadata.personalRating != null) {
                                    TextButton(
                                        onClick = {
                                            onUpsertMetadata(
                                                metadata.copy(personalRating = null, updatedAt = System.currentTimeMillis())
                                            )
                                        }
                                    ) { Text("Clear") }
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                (1..10).forEach { score ->
                                    FilterChip(
                                        selected = metadata.personalRating?.roundToInt() == score,
                                        onClick = {
                                            onUpsertMetadata(
                                                metadata.copy(personalRating = score.toFloat(), updatedAt = System.currentTimeMillis())
                                            )
                                        },
                                        label = { Text("$score") }
                                    )
                                }
                            }
                        }
                    }

                    if (!game.packageName.isNullOrBlank()) {
                        item(key = "overview_tracking") {
                            PlayoraGlassCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Automatic tracking", style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            text = if (game.platform.equals("Emulator", ignoreCase = true)) {
                                                "Emulator host packages report host time only, not individual ROMs inside."
                                            } else {
                                                "Uses Android UsageEvents when Usage Access is granted."
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Switch(
                                        checked = game.trackingEnabled,
                                        onCheckedChange = { onSetTrackingEnabled(game.id, it) }
                                    )
                                }
                            }
                        }
                    }

                    item(key = "profile_totals") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                MetricPillTile("Lifetime total", TimeFormatter.formatFull(summary.lifetimeSeconds), ext.softLavender, Modifier.weight(1f))
                                MetricPillTile("Today", TimeFormatter.formatFull(summary.todaySeconds), ext.skyBlue, Modifier.weight(1f))
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                MetricPillTile("Yesterday", TimeFormatter.formatFull(summary.yesterdaySeconds), MaterialTheme.colorScheme.surface, Modifier.weight(1f))
                                MetricPillTile("This week", TimeFormatter.formatFull(summary.thisWeekSeconds), ext.softCyan, Modifier.weight(1f))
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                MetricPillTile("This month", TimeFormatter.formatFull(summary.thisMonthSeconds), ext.peach, Modifier.weight(1f))
                                MetricPillTile("This year", TimeFormatter.formatFull(summary.thisYearSeconds), MaterialTheme.colorScheme.surface, Modifier.weight(1f))
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                MetricPillTile("Sessions", "${summary.sessionCount}", MaterialTheme.colorScheme.surface, Modifier.weight(1f))
                                MetricPillTile("Avg session", TimeFormatter.formatFull(summary.averageSessionSeconds), MaterialTheme.colorScheme.surface, Modifier.weight(1f))
                                MetricPillTile("Longest", TimeFormatter.formatFull(summary.longestSessionSeconds), MaterialTheme.colorScheme.surface, Modifier.weight(1f))
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                MetricPillTile(
                                    "First activity",
                                    summary.firstPlayedDate?.let { TimeFormatter.formatFullDate(it) } ?: "None yet",
                                    MaterialTheme.colorScheme.surface,
                                    Modifier.weight(1f)
                                )
                                MetricPillTile(
                                    "Last played",
                                    summary.lastPlayedDate?.let { TimeFormatter.formatFullDate(it) } ?: "None yet",
                                    MaterialTheme.colorScheme.surface,
                                    Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    item(key = "profile_danger_zone") {
                        PlayoraCard {
                            SectionHeader(title = "Library management")
                            Spacer(Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { onSetArchived(game.id, !game.isArchived) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        if (game.isArchived) Icons.Rounded.Unarchive else Icons.Rounded.Archive,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (game.isArchived) "Restore" else "Archive")
                                }
                                OutlinedButton(
                                    onClick = { showDeleteConfirm = true },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        Icons.Rounded.DeleteForever,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text("Remove", color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }

                GameProfileSection.STATISTICS -> {
                    item(key = "profile_range_filters") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SectionHeader(
                                title = "History & charts",
                                subtitle = "Filter: ${rangeBounds.label}"
                            )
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
                                            if (preset == DateRangePreset.CUSTOM) showCustomPicker = true
                                        },
                                        label = preset.label
                                    )
                                }
                            }
                            if (selectedPreset == DateRangePreset.CUSTOM) {
                                OutlinedButton(onClick = { showCustomPicker = true }) {
                                    Text("Change dates: ${TimeFormatter.formatShortDate(customStart)} – ${TimeFormatter.formatShortDate(customEnd)}")
                                }
                            }
                            if (summary.lifetimeBaselineSeconds > 0L || summary.periodAdjustmentsInRangeSeconds > 0L) {
                                PlayoraGlassCard(useSoftTint = true) {
                                    Text(
                                        text = buildString {
                                            append("Dated range total: ${TimeFormatter.formatFull(summary.datedRangeSeconds)}")
                                            if (summary.lifetimeBaselineSeconds > 0L) {
                                                append("\nLifetime baseline (unallocated): ${TimeFormatter.formatFull(summary.lifetimeBaselineSeconds)}")
                                            }
                                            if (summary.periodAdjustmentsInRangeSeconds > 0L) {
                                                append("\nPeriod-only adjustments: ${TimeFormatter.formatFull(summary.periodAdjustmentsInRangeSeconds)}")
                                            }
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    item(key = "profile_weekly_chart") {
                        val weekStart = TimeAccountingEngine.startOfWeek(today, state.preferences.weekStart)
                        val weekBars = (0..6).map { off ->
                            val d = weekStart.plusDays(off.toLong())
                            BarDatum(
                                label = d.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                                fullLabel = TimeFormatter.formatFullDate(d),
                                seconds = gameDailyMap[d]?.totalSeconds ?: 0L
                            )
                        }
                        PlayoraCard {
                            SectionHeader(title = "This week (daily)")
                            Spacer(Modifier.height(8.dp))
                            PlaytimeBarChart(bars = weekBars, barColor = gameAccent)
                        }
                    }

                    item(key = "profile_monthly_trend") {
                        val start = today.minusDays(29)
                        val points = (0..29).map { off ->
                            val d = start.plusDays(off.toLong())
                            BarDatum(
                                label = TimeFormatter.formatShortDate(d),
                                fullLabel = TimeFormatter.formatFullDate(d),
                                seconds = gameDailyMap[d]?.totalSeconds ?: 0L
                            )
                        }
                        PlayoraCard {
                            SectionHeader(title = "30-day trend")
                            Spacer(Modifier.height(8.dp))
                            PlaytimeTrendLineChart(points = points, lineColor = gameAccent)
                        }
                    }

                    item(key = "profile_yearly_chart") {
                        val y1 = today.year
                        val y0 = y1 - 1
                        val comp = Month.entries.map { m ->
                            ComparisonBarDatum(
                                label = m.getDisplayName(TextStyle.SHORT, Locale.getDefault()),
                                primarySeconds = gameDailyMap.entries.filter { it.key.year == y1 && it.key.month == m }.sumOf { it.value.totalSeconds },
                                secondarySeconds = gameDailyMap.entries.filter { it.key.year == y0 && it.key.month == m }.sumOf { it.value.totalSeconds }
                            )
                        }
                        PlayoraCard {
                            SectionHeader(title = "Yearly comparison")
                            Spacer(Modifier.height(8.dp))
                            YearlyComparisonChart(items = comp, primaryLabel = "$y1", secondaryLabel = "$y0")
                        }
                    }
                }

                GameProfileSection.PROGRESS -> {
                    item(key = "progress_completion_card") {
                        var sliderVal by remember(metadata.completionPercent) {
                            mutableFloatStateOf(metadata.completionPercent.toFloat())
                        }
                        var completionNote by remember(metadata.completionNotes) {
                            mutableStateOf(metadata.completionNotes)
                        }

                        PlayoraGlassCard {
                            GlassSectionHeader(
                                title = "Manual completion (${sliderVal.roundToInt()}%)",
                                subtitle = "Always user-controlled—never guessed from playtime"
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Has conventional ending", style = MaterialTheme.typography.bodyMedium)
                                Switch(
                                    checked = metadata.hasConventionalEnding,
                                    onCheckedChange = {
                                        onUpsertMetadata(
                                            metadata.copy(hasConventionalEnding = it, updatedAt = System.currentTimeMillis())
                                        )
                                    }
                                )
                            }
                            if (metadata.hasConventionalEnding) {
                                Slider(
                                    value = sliderVal,
                                    onValueChange = { sliderVal = it },
                                    valueRange = 0f..100f,
                                    onValueChangeFinished = {
                                        onUpsertMetadata(
                                            metadata.copy(
                                                completionPercent = sliderVal.roundToInt().coerceIn(0, 100),
                                                updatedAt = System.currentTimeMillis()
                                            )
                                        )
                                    }
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    OutlinedButton(onClick = {
                                        val next = (metadata.completionPercent - 5).coerceIn(0, 100)
                                        sliderVal = next.toFloat()
                                        onUpsertMetadata(metadata.copy(completionPercent = next, updatedAt = System.currentTimeMillis()))
                                    }) { Text("-5%") }
                                    OutlinedButton(onClick = {
                                        val next = (metadata.completionPercent + 5).coerceIn(0, 100)
                                        sliderVal = next.toFloat()
                                        onUpsertMetadata(metadata.copy(completionPercent = next, updatedAt = System.currentTimeMillis()))
                                    }) { Text("+5%") }
                                    Button(onClick = {
                                        sliderVal = 100f
                                        onUpsertMetadata(
                                            metadata.copy(
                                                completionPercent = 100,
                                                collectionStatus = CollectionStatus.COMPLETED_100,
                                                completedAtEpochDay = metadata.completedAtEpochDay ?: today.toEpochDay(),
                                                updatedAt = System.currentTimeMillis()
                                            )
                                        )
                                    }) { Text("100%") }
                                }
                            } else {
                                Text(
                                    "Endless / sandbox / multiplayer game — track custom milestones below.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Spacer(Modifier.height(10.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { pickingDateTarget = "start" },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        metadata.startedAtEpochDay?.let { "Started ${TimeFormatter.formatShortDate(LocalDate.ofEpochDay(it))}" }
                                            ?: "Start date",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                OutlinedButton(
                                    onClick = { pickingDateTarget = "complete" },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        metadata.completedAtEpochDay?.let { "Finished ${TimeFormatter.formatShortDate(LocalDate.ofEpochDay(it))}" }
                                            ?: "Finish date",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = completionNote,
                                onValueChange = { completionNote = it },
                                label = { Text("Completion / playthrough notes") },
                                maxLines = 3,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(6.dp))
                            Button(
                                onClick = {
                                    onUpsertMetadata(
                                        metadata.copy(
                                            completionNotes = completionNote.trim(),
                                            updatedAt = System.currentTimeMillis()
                                        )
                                    )
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Save Progress Note")
                            }
                        }
                    }

                    // Chapter / Achievement / Side-content Checklist
                    item(key = "progress_checklist_card") {
                        var newItemTitle by remember { mutableStateOf("") }
                        var newItemType by remember { mutableStateOf(ProgressItemType.CHAPTER) }
                        val doneCount = progressItems.count { it.isCompleted }

                        PlayoraGlassCard {
                            GlassSectionHeader(
                                title = "Completion checklist",
                                subtitle = if (progressItems.isEmpty()) "Track chapters, achievements, collectibles, or side quests"
                                else "$doneCount / ${progressItems.size} checked"
                            )
                            if (progressItems.isNotEmpty()) {
                                Spacer(Modifier.height(6.dp))
                                LinearProgressIndicator(
                                    progress = { doneCount.toFloat() / progressItems.size.toFloat() },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                ProgressItemType.entries.forEach { t ->
                                    FilterChip(
                                        selected = newItemType == t,
                                        onClick = { newItemType = t },
                                        label = { Text(t.label) }
                                    )
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = newItemTitle,
                                    onValueChange = { newItemTitle = it },
                                    label = { Text("Add ${newItemType.label.lowercase()}") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                Button(
                                    onClick = {
                                        val t = newItemTitle.trim()
                                        if (t.isNotEmpty()) {
                                            onAddProgressItem(gameId, t, newItemType)
                                            newItemTitle = ""
                                        }
                                    }
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = "Add checklist item")
                                }
                            }
                        }
                    }

                    items(progressItems, key = { "prog_${it.id}" }) { item ->
                        PlayoraGlassCard(useSoftTint = item.isCompleted) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = item.isCompleted,
                                    onCheckedChange = { onToggleProgressItem(item) }
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            textDecoration = if (item.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                                        )
                                    )
                                    Text(
                                        text = item.itemType.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { onDeleteProgressItem(item.id) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove checklist item", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }

                GameProfileSection.SESSIONS -> {
                    if (gameAdjustments.isNotEmpty()) {
                        item(key = "profile_adjustments_header") {
                            SectionHeader(title = "Historical baselines & adjustments")
                        }
                        items(gameAdjustments, key = { "adj_${it.id}" }) { adj ->
                            PlayoraCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(adj.scope.label, style = MaterialTheme.typography.titleSmall)
                                        val span = when (adj.scope) {
                                            AdjustmentScope.LIFETIME_BASELINE -> "Unallocated lifetime baseline"
                                            AdjustmentScope.DATED -> adj.periodStartEpochDay?.let { TimeFormatter.formatFullDate(LocalDate.ofEpochDay(it)) } ?: ""
                                            else -> {
                                                val s = adj.periodStartEpochDay?.let { TimeFormatter.formatShortDate(LocalDate.ofEpochDay(it)) } ?: ""
                                                val e = adj.periodEndEpochDay?.let { TimeFormatter.formatShortDate(LocalDate.ofEpochDay(it)) } ?: ""
                                                "$s – $e"
                                            }
                                        }
                                        Text(
                                            text = listOf(span, adj.note).filter { it.isNotBlank() }.joinToString(" · "),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = TimeFormatter.formatFull(adj.durationSeconds),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        TextButton(onClick = { onDeleteAdjustment(adj.id) }) {
                                            Text("Delete", color = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item(key = "profile_sessions_header") {
                        SectionHeader(
                            title = "Sessions (${gameSessions.size})",
                            subtitle = "Tap a session to inspect, edit, or correct"
                        )
                    }
                    if (gameSessions.isEmpty()) {
                        item(key = "profile_sessions_empty") {
                            PlayoraCard {
                                Text(
                                    text = "No recorded sessions for this game in \"${rangeBounds.label}\". Use Log session above to add playtime anytime.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        items(gameSessions, key = { "sess_${it.id}" }) { s ->
                            PlayoraCard(onClick = { onEditOrCorrectSession(s) }) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        val d = TimeFormatter.epochMillisToLocalDate(s.startEpochMillis, s.timeZoneId)
                                        val startClock = TimeFormatter.formatClock(s.startEpochMillis, s.timeZoneId)
                                        val endClock = s.endEpochMillis?.let { TimeFormatter.formatClock(it, s.timeZoneId) } ?: "Active"
                                        Text(
                                            text = "${TimeFormatter.formatFullDate(d)} · $startClock – $endClock",
                                            style = MaterialTheme.typography.titleSmall
                                        )
                                        Text(
                                            text = "${s.source.label} · ${s.confidence.label}" +
                                                (s.note?.let { " · $it" } ?: ""),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = TimeFormatter.formatFull(s.durationSeconds),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        if (s.source == SessionSource.MANUAL) {
                                            TextButton(onClick = { onDeleteSession(s.id) }) {
                                                Text("Delete", color = MaterialTheme.colorScheme.error)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                GameProfileSection.JOURNAL -> {
                    item(key = "profile_journal_header") {
                        PlayoraGlassCard {
                            GlassSectionHeader(
                                title = "Game Journal (${linkedJournalEntries.size})",
                                subtitle = "Private entries linked to ${game.name}",
                                actionLabel = "Open Journal",
                                onAction = { onOpenJournalForGame(gameId) }
                            )
                            Spacer(Modifier.height(8.dp))
                            Button(
                                onClick = { onOpenJournalForGame(gameId) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Rounded.MenuBook, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Write or Browse Journal Entries")
                            }
                        }
                    }
                    items(linkedJournalEntries, key = { "gj_${it.id}" }) { entry ->
                        val d = TimeFormatter.epochMillisToLocalDate(entry.entryTimestamp)
                        PlayoraGlassCard(useSoftTint = entry.isPinned) {
                            Text(entry.title, style = MaterialTheme.typography.titleSmall)
                            Text(
                                TimeFormatter.formatFullDate(d) +
                                    (entry.experienceTag.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (entry.body.isNotBlank()) {
                                Spacer(Modifier.height(6.dp))
                                Text(entry.body, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }

                GameProfileSection.NOTES -> {
                    item(key = "profile_notes_metadata") {
                        var developer by remember(metadata.developer) { mutableStateOf(metadata.developer) }
                        var publisher by remember(metadata.publisher) { mutableStateOf(metadata.publisher) }
                        var releaseYearText by remember(metadata.releaseYear) { mutableStateOf(metadata.releaseYear?.toString() ?: "") }
                        var tagsCsv by remember(metadata.tagsCsv) { mutableStateOf(metadata.tagsCsv) }
                        var description by remember(metadata.description) { mutableStateOf(metadata.description) }
                        var notes by remember(game.notes) { mutableStateOf(game.notes) }

                        PlayoraGlassCard {
                            GlassSectionHeader(
                                title = "Library metadata & personal notes",
                                subtitle = "All fields are offline & user-editable"
                            )
                            Spacer(Modifier.height(10.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = developer,
                                    onValueChange = { developer = it },
                                    label = { Text("Developer") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = publisher,
                                    onValueChange = { publisher = it },
                                    label = { Text("Publisher") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = releaseYearText,
                                    onValueChange = { releaseYearText = it.filter { ch -> ch.isDigit() }.take(4) },
                                    label = { Text("Release year") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = tagsCsv,
                                    onValueChange = { tagsCsv = it },
                                    label = { Text("Custom tags") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1.5f)
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = description,
                                onValueChange = { description = it },
                                label = { Text("Game description / synopsis") },
                                minLines = 2,
                                maxLines = 4,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = notes,
                                onValueChange = { notes = it },
                                label = { Text("Personal notes") },
                                minLines = 3,
                                maxLines = 6,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(10.dp))
                            Button(
                                onClick = {
                                    onUpdateGame(game.copy(notes = notes.trim()))
                                    onUpsertMetadata(
                                        metadata.copy(
                                            developer = developer.trim(),
                                            publisher = publisher.trim(),
                                            releaseYear = releaseYearText.toIntOrNull()?.takeIf { it in 1970..2100 },
                                            tagsCsv = tagsCsv.trim(),
                                            description = description.trim(),
                                            updatedAt = System.currentTimeMillis()
                                        )
                                    )
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Save Details & Notes")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCustomPicker) {
        CustomDateRangeDialog(
            initialStart = customStart,
            initialEnd = customEnd,
            onApply = { s, e ->
                customStart = s
                customEnd = e
                showCustomPicker = false
            },
            onDismiss = { showCustomPicker = false }
        )
    }

    if (pickingDateTarget != null) {
        val initial = if (pickingDateTarget == "start") {
            metadata.startedAtEpochDay?.let { LocalDate.ofEpochDay(it) } ?: today
        } else {
            metadata.completedAtEpochDay?.let { LocalDate.ofEpochDay(it) } ?: today
        }
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = initial.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { pickingDateTarget = null },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { ms ->
                        val pickedDay = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay()
                        onUpsertMetadata(
                            if (pickingDateTarget == "start") {
                                metadata.copy(startedAtEpochDay = pickedDay, updatedAt = System.currentTimeMillis())
                            } else {
                                metadata.copy(completedAtEpochDay = pickedDay, updatedAt = System.currentTimeMillis())
                            }
                        )
                    }
                    pickingDateTarget = null
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { pickingDateTarget = null }) { Text("Cancel") }
            }
        ) { DatePicker(state = datePickerState) }
    }

    if (showDeleteConfirm) {
        PlayoraConfirmDialog(
            title = "Remove \"${game.name}\"?",
            body = "Removing permanently deletes this game and all ${summary.sessionCount} recorded sessions and adjustments. Consider Archive if you want to keep its history.",
            confirmLabel = "Remove permanently",
            onConfirm = {
                showDeleteConfirm = false
                onDeleteGamePermanently(game)
                onBack()
            },
            onDismiss = { showDeleteConfirm = false },
            isDestructive = true
        )
    }
}
