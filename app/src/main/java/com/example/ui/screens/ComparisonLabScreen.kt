package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.CollectionStatus
import com.example.data.local.ComparisonPresetEntity
import com.example.domain.time.DateRangePreset
import com.example.domain.time.TimeAccountingEngine
import com.example.domain.time.TimeFormatter
import com.example.ui.PlayoraMainState
import com.example.ui.components.BarDatum
import com.example.ui.components.ComparisonSeries
import com.example.ui.components.GlassChartContainer
import com.example.ui.components.GlassDialog
import com.example.ui.components.GlassEmptyState
import com.example.ui.components.GlassFilterChip
import com.example.ui.components.GlassSectionHeader
import com.example.ui.components.MultiSeriesTrendChart
import com.example.ui.components.PlayoraGlassCard
import com.example.ui.theme.ChartPalette
import com.example.ui.theme.LocalPlayoraExtended
import java.time.LocalDate

@Composable
fun ComparisonLabScreen(
    state: PlayoraMainState,
    onBack: () -> Unit,
    onOpenGameProfile: (Long) -> Unit,
    onSavePreset: (ComparisonPresetEntity) -> Unit,
    onDeletePreset: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val ext = LocalPlayoraExtended.current
    val today = state.today
    val activeGames = remember(state.games) { state.games.filter { !it.isArchived } }
    val selectedIds = remember(state.games) {
        mutableStateListOf<Long>().apply {
            activeGames.take(2).forEach { add(it.id) }
        }
    }

    var preset by remember { mutableStateOf(DateRangePreset.LAST_30_DAYS) }
    var customStart by remember { mutableStateOf(today.minusDays(29)) }
    var customEnd by remember { mutableStateOf(today) }
    var showCustomDialog by remember { mutableStateOf(false) }
    var showSavePresetDialog by remember { mutableStateOf(false) }

    val range = remember(preset, customStart, customEnd, today) {
        TimeAccountingEngine.resolveDateRange(preset, today, customStart, customEnd)
    }

    val selectedSummaries = remember(selectedIds.toList(), state.games, state.sessions, state.adjustments, range, today, state.preferences.weekStart) {
        selectedIds.mapNotNull { id ->
            val g = state.games.firstOrNull { it.id == id } ?: return@mapNotNull null
            TimeAccountingEngine.summarizeGame(
                game = g,
                sessions = state.sessions,
                adjustments = state.adjustments,
                today = today,
                weekStart = state.preferences.weekStart,
                range = range
            )
        }
    }

    val dailySeries = remember(selectedIds.toList(), state.games, state.dailyMap, range, today) {
        val chartEnd = range.endDate ?: today
        val chartStart = range.startDate ?: chartEnd.minusDays(29)
        val totalDays = (chartEnd.toEpochDay() - chartStart.toEpochDay() + 1L).coerceIn(1L, 365L)
        val dates = if (totalDays <= 45L) {
            (0 until totalDays.toInt()).map { chartStart.plusDays(it.toLong()) }
        } else {
            // Sample evenly into 24 buckets across large ranges so lines stay crisp
            val step = (totalDays / 24L).coerceAtLeast(1L)
            (0L until totalDays step step).map { chartStart.plusDays(it) }
        }

        selectedIds.mapIndexedNotNull { idx, id ->
            val g = state.games.firstOrNull { it.id == id } ?: return@mapIndexedNotNull null
            val color = Color(g.accentColorHex.toInt()).takeIf { g.accentColorHex != 0L }
                ?: ChartPalette[idx % ChartPalette.size]
            val pts = if (totalDays <= 45L) {
                dates.map { d ->
                    BarDatum(
                        label = TimeFormatter.formatShortDate(d),
                        fullLabel = TimeFormatter.formatFullDate(d),
                        seconds = state.dailyMap[d]?.gameBreakdownSeconds?.get(id) ?: 0L
                    )
                }
            } else {
                val bucketDays = (totalDays / dates.size.coerceAtLeast(1)).coerceAtLeast(1L)
                dates.map { bucketStart ->
                    val bucketEnd = minOf(bucketStart.plusDays(bucketDays - 1L), chartEnd)
                    var sum = 0L
                    var cur = bucketStart
                    while (!cur.isAfter(bucketEnd)) {
                        sum += state.dailyMap[cur]?.gameBreakdownSeconds?.get(id) ?: 0L
                        cur = cur.plusDays(1)
                    }
                    BarDatum(
                        label = TimeFormatter.formatShortDate(bucketStart),
                        fullLabel = "${TimeFormatter.formatShortDate(bucketStart)} – ${TimeFormatter.formatShortDate(bucketEnd)}",
                        seconds = sum
                    )
                }
            }
            ComparisonSeries(label = g.name, color = color, points = pts)
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("comparison_lab_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "compare_topbar") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("compare_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                    Spacer(Modifier.width(4.dp))
                    Column {
                        Text("Comparison Lab", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            "Compare 2 to 5 games side-by-side",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row {
                    IconButton(
                        onClick = { showSavePresetDialog = true },
                        enabled = selectedIds.size >= 2
                    ) {
                        Icon(Icons.Rounded.BookmarkAdd, contentDescription = "Save comparison preset")
                    }
                    IconButton(
                        onClick = {
                            selectedIds.clear()
                            activeGames.take(2).forEach { selectedIds.add(it.id) }
                        }
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Reset selection")
                    }
                }
            }
        }

        // Saved Presets strip
        if (state.comparisonPresets.isNotEmpty()) {
            item(key = "compare_presets") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    GlassSectionHeader(title = "Saved presets")
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        state.comparisonPresets.forEach { p ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                GlassFilterChip(
                                    selected = false,
                                    onClick = {
                                        val ids = p.gameIdsCsv.split(",").mapNotNull { it.trim().toLongOrNull() }
                                            .filter { id -> state.games.any { it.id == id } }
                                            .take(5)
                                        selectedIds.clear()
                                        selectedIds.addAll(ids)
                                        runCatching { DateRangePreset.valueOf(p.dateRangePreset) }.getOrNull()?.let {
                                            preset = it
                                        }
                                        if (p.customStartEpochDay != null && p.customEndEpochDay != null) {
                                            customStart = LocalDate.ofEpochDay(p.customStartEpochDay)
                                            customEnd = LocalDate.ofEpochDay(p.customEndEpochDay)
                                        }
                                    },
                                    label = p.name
                                )
                                IconButton(onClick = { onDeletePreset(p.id) }, modifier = Modifier.size(32.dp)) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete preset ${p.name}", modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        if (activeGames.size < 2) {
            item(key = "compare_empty") {
                GlassEmptyState(
                    icon = Icons.Rounded.CompareArrows,
                    title = "Need at least 2 games",
                    message = "Add at least two games to your library to compare their playtime, sessions, completion, and ratings side-by-side."
                )
            }
        } else {
            item(key = "compare_game_picker") {
                PlayoraGlassCard {
                    GlassSectionHeader(
                        title = "Select games (${selectedIds.size}/5)",
                        subtitle = "Pick 2 to 5 games to inspect together"
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        activeGames.forEach { g ->
                            val isSelected = g.id in selectedIds
                            GlassFilterChip(
                                selected = isSelected,
                                onClick = {
                                    if (isSelected) {
                                        selectedIds.remove(g.id)
                                    } else if (selectedIds.size < 5) {
                                        selectedIds.add(g.id)
                                    }
                                },
                                label = g.name
                            )
                        }
                    }
                }
            }

            item(key = "compare_range_chips") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DateRangePreset.entries.forEach { p ->
                        GlassFilterChip(
                            selected = preset == p,
                            onClick = {
                                preset = p
                                if (p == DateRangePreset.CUSTOM) showCustomDialog = true
                            },
                            label = if (p == DateRangePreset.CUSTOM && preset == DateRangePreset.CUSTOM) range.label else p.label
                        )
                    }
                }
            }

            if (selectedSummaries.size < 2) {
                item(key = "compare_select_more") {
                    PlayoraGlassCard(useSoftTint = true) {
                        Text(
                            "Select at least 2 games above to view comparative trends and metrics.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                // Multi-series chart
                item(key = "compare_chart") {
                    GlassChartContainer(
                        title = "Playtime trend comparison",
                        subtitle = range.label
                    ) {
                        MultiSeriesTrendChart(seriesList = dailySeries)
                    }
                }

                // Honesty notice if any selected game has 0 sessions or relies on baseline
                val baselineGames = selectedSummaries.filter { it.lifetimeBaselineSeconds > 0L }
                val zeroSessionGames = selectedSummaries.filter { it.sessionCount == 0 }
                if (baselineGames.isNotEmpty() || zeroSessionGames.isNotEmpty()) {
                    item(key = "compare_honesty_notice") {
                        PlayoraGlassCard(containerColor = ext.softLavender) {
                            Text(
                                text = buildString {
                                    if (baselineGames.isNotEmpty()) {
                                        append("Note: ${baselineGames.joinToString { it.game.name }} includes unallocated lifetime baseline hours (excluded from dated trend lines). ")
                                    }
                                    if (zeroSessionGames.isNotEmpty()) {
                                        append("No dated sessions recorded yet for: ${zeroSessionGames.joinToString { it.game.name }}.")
                                    }
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                // Side-by-side comparison cards
                item(key = "compare_table") {
                    PlayoraGlassCard {
                        GlassSectionHeader(
                            title = "Side-by-side metrics",
                            subtitle = "Consistent accounting across ${range.label}"
                        )
                        Spacer(Modifier.height(10.dp))
                        selectedSummaries.forEachIndexed { idx, s ->
                            val meta = state.metadataMap[s.game.id]
                            val color = Color(s.game.accentColorHex.toInt()).takeIf { s.game.accentColorHex != 0L }
                                ?: ChartPalette[idx % ChartPalette.size]
                            val rangeTotal = s.datedRangeSeconds + s.periodAdjustmentsInRangeSeconds
                            val status = meta?.collectionStatus ?: CollectionStatus.BACKLOG
                            val completion = meta?.completionPercent ?: 0

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(color)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            s.game.name,
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    TextButton(onClick = { onOpenGameProfile(s.game.id) }) {
                                        Text("Profile")
                                    }
                                }

                                MetricPairRow("Lifetime", TimeFormatter.formatFull(s.lifetimeSeconds), "In range", TimeFormatter.formatFull(rangeTotal))
                                MetricPairRow("Sessions", "${s.sessionCount}", "Avg session", TimeFormatter.formatFull(s.averageSessionSeconds))
                                MetricPairRow("Longest", TimeFormatter.formatFull(s.longestSessionSeconds), "Completion", "$completion% · ${status.label}")
                                MetricPairRow(
                                    "First / Last",
                                    listOfNotNull(s.firstPlayedDate?.let { TimeFormatter.formatShortDate(it) }, s.lastPlayedDate?.let { TimeFormatter.formatShortDate(it) })
                                        .joinToString(" – ").ifBlank { "No sessions" },
                                    "Rating",
                                    meta?.personalRating?.let { "${String.format("%.1f", it)} / 10" } ?: "Unrated"
                                )
                            }
                            if (idx < selectedSummaries.lastIndex) {
                                HorizontalDivider(color = ext.divider)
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
                preset = DateRangePreset.CUSTOM
                showCustomDialog = false
            },
            onDismiss = { showCustomDialog = false }
        )
    }

    if (showSavePresetDialog) {
        var presetName by remember { mutableStateOf("") }
        GlassDialog(
            onDismissRequest = { showSavePresetDialog = false },
            title = { Text("Save Comparison Preset") },
            text = {
                OutlinedTextField(
                    value = presetName,
                    onValueChange = { presetName = it },
                    label = { Text("Preset name") },
                    placeholder = { Text("e.g. RPG Showdown") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = presetName.trim().ifBlank { "Comparison (${selectedIds.size} games)" }
                        onSavePreset(
                            ComparisonPresetEntity(
                                name = trimmed,
                                gameIdsCsv = selectedIds.joinToString(","),
                                dateRangePreset = preset.name,
                                customStartEpochDay = if (preset == DateRangePreset.CUSTOM) customStart.toEpochDay() else null,
                                customEndEpochDay = if (preset == DateRangePreset.CUSTOM) customEnd.toEpochDay() else null
                            )
                        )
                        showSavePresetDialog = false
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showSavePresetDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun MetricPairRow(
    leftLabel: String,
    leftValue: String,
    rightLabel: String,
    rightValue: String
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(modifier = Modifier.weight(1f)) {
            Text(leftLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(leftValue, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(rightLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(rightValue, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
