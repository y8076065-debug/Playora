package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.AdjustmentScope
import com.example.data.local.PlaySessionEntity
import com.example.data.local.SessionSource
import com.example.data.local.TimeAdjustmentEntity
import com.example.data.local.TrackingConfidence
import com.example.domain.time.TimeFormatter
import com.example.ui.PlayoraMainState
import com.example.ui.components.ActivityHeatmap
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GameAvatar
import com.example.ui.components.PlayoraCard
import com.example.ui.components.PlayoraGlassCard
import com.example.ui.components.SectionHeader
import com.example.ui.theme.LocalPlayoraExtended
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

private enum class HistoryTab(val label: String) {
    TIMELINE("Session Log"),
    CALENDAR("Calendar")
}

private enum class SourceFilter(val label: String) {
    ALL("All sources"),
    AUTOMATIC("Automatic"),
    MANUAL("Manual")
}

@Composable
fun HistoryScreen(
    state: PlayoraMainState,
    onOpenManualEntry: (Long?) -> Unit,
    onEditOrCorrectSession: (PlaySessionEntity) -> Unit,
    onDeleteSession: (Long) -> Unit,
    onDeleteAdjustment: (Long) -> Unit,
    onOpenGameProfile: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalPlayoraExtended.current
    var activeTab by remember { mutableStateOf(HistoryTab.TIMELINE) }
    var searchQuery by remember { mutableStateOf("") }
    var sourceFilter by remember { mutableStateOf(SourceFilter.ALL) }
    var selectedGameId by remember { mutableStateOf<Long?>(null) }

    var currentMonth by remember(state.today) { mutableStateOf(YearMonth.from(state.today)) }
    var selectedDate by remember(state.today) { mutableStateOf(state.today) }
    var showYearHeatmap by remember { mutableStateOf(false) }

    val gameMap = remember(state.games) { state.games.associateBy { it.id } }

    val filteredSessions = remember(state.sessions, searchQuery, sourceFilter, selectedGameId, gameMap) {
        state.sessions.filter { s ->
            val gameName = gameMap[s.gameId]?.name ?: ""
            val matchesSearch = searchQuery.isBlank() ||
                gameName.contains(searchQuery, ignoreCase = true) ||
                (s.note?.contains(searchQuery, ignoreCase = true) == true)
            val matchesSource = when (sourceFilter) {
                SourceFilter.ALL -> true
                SourceFilter.AUTOMATIC -> s.source == SessionSource.AUTOMATIC
                SourceFilter.MANUAL -> s.source == SessionSource.MANUAL
            }
            val matchesGame = selectedGameId == null || s.gameId == selectedGameId
            matchesSearch && matchesSource && matchesGame
        }
    }

    val groupedSessions = remember(filteredSessions) {
        filteredSessions.groupBy { s ->
            TimeFormatter.epochMillisToLocalDate(s.startEpochMillis, s.timeZoneId)
        }
    }

    val nonDatedAdjustments = remember(state.adjustments, selectedGameId) {
        state.adjustments.filter { adj ->
            adj.scope != AdjustmentScope.DATED &&
                (selectedGameId == null || adj.gameId == selectedGameId)
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("history_screen_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "history_header") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("History & Calendar", style = MaterialTheme.typography.headlineMedium)
                    Button(
                        onClick = { onOpenManualEntry(selectedGameId) },
                        modifier = Modifier.testTag("history_log_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Log")
                    }
                }

                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    HistoryTab.entries.forEachIndexed { index, tab ->
                        SegmentedButton(
                            selected = activeTab == tab,
                            onClick = { activeTab = tab },
                            shape = SegmentedButtonDefaults.itemShape(index, HistoryTab.entries.size),
                            icon = {
                                Icon(
                                    imageVector = if (tab == HistoryTab.TIMELINE) Icons.Rounded.History else Icons.Rounded.CalendarMonth,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        ) {
                            Text(tab.label)
                        }
                    }
                }
            }
        }

        if (activeTab == HistoryTab.TIMELINE) {
            item(key = "history_filters") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search sessions by game or note") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Rounded.Clear, contentDescription = "Clear search")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SourceFilter.entries.forEach { sf ->
                            FilterChip(
                                selected = sourceFilter == sf,
                                onClick = { sourceFilter = sf },
                                label = { Text(sf.label) }
                            )
                        }
                        if (selectedGameId != null) {
                            FilterChip(
                                selected = true,
                                onClick = { selectedGameId = null },
                                label = { Text("Game: ${gameMap[selectedGameId]?.name ?: "Selected"} ×") }
                            )
                        }
                    }

                    if (state.games.isNotEmpty() && selectedGameId == null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            state.games.take(10).forEach { g ->
                                FilterChip(
                                    selected = false,
                                    onClick = { selectedGameId = g.id },
                                    label = { Text(g.name) }
                                )
                            }
                        }
                    }
                }
            }

            if (groupedSessions.isEmpty() && nonDatedAdjustments.isEmpty()) {
                item(key = "history_empty") {
                    EmptyStateCard(
                        icon = Icons.Rounded.History,
                        title = "No session history found",
                        message = if (state.sessions.isEmpty()) {
                            "Recorded automatic sessions and manual time entries will appear here grouped by date."
                        } else {
                            "No sessions match your current search or filter."
                        },
                        primaryButtonLabel = "Log manual session",
                        onPrimaryClick = { onOpenManualEntry(selectedGameId) }
                    )
                }
            } else {
                groupedSessions.forEach { (date, daySessions) ->
                    val dayTotal = state.dailyMap[date]?.totalSeconds ?: daySessions.sumOf { it.durationSeconds }
                    item(key = "date_hdr_$date") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = TimeFormatter.formatFullDate(date),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = TimeFormatter.formatFull(dayTotal),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    items(daySessions, key = { "hist_s_${it.id}" }) { session ->
                        val game = gameMap[session.gameId]
                        PlayoraCard(onClick = { game?.let { onOpenGameProfile(it.id) } }) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (game != null) {
                                    GameAvatar(game = game, size = 40.dp)
                                    Spacer(Modifier.width(12.dp))
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = game?.name ?: "Unknown game",
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val startStr = TimeFormatter.formatClock(session.startEpochMillis, session.timeZoneId)
                                    val endStr = session.endEpochMillis?.let { TimeFormatter.formatClock(it, session.timeZoneId) } ?: "In progress"
                                    Text(
                                        text = "$startStr – $endStr · ${session.source.label}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(top = 3.dp)
                                    ) {
                                        if (session.confidence != TrackingConfidence.EXACT) {
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = ext.warningContainer
                                            ) {
                                                Text(
                                                    text = session.confidence.label,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = ext.warning,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        if (!session.note.isNullOrBlank()) {
                                            Text(
                                                text = session.note,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = TimeFormatter.formatFull(session.durationSeconds),
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Row {
                                        IconButton(onClick = { onEditOrCorrectSession(session) }) {
                                            Icon(
                                                Icons.Rounded.Edit,
                                                contentDescription = if (session.source == SessionSource.AUTOMATIC) "Correct automatic session" else "Edit manual session",
                                                modifier = Modifier.size(18.dp),
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        if (session.source == SessionSource.MANUAL) {
                                            IconButton(onClick = { onDeleteSession(session.id) }) {
                                                Icon(
                                                    Icons.Rounded.DeleteOutline,
                                                    contentDescription = "Delete manual session",
                                                    modifier = Modifier.size(18.dp),
                                                    tint = MaterialTheme.colorScheme.error
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (nonDatedAdjustments.isNotEmpty()) {
                    item(key = "history_period_adjustments_hdr") {
                        SectionHeader(
                            title = "Historical baselines & period totals",
                            subtitle = "Stored separately when exact calendar days are unknown"
                        )
                    }
                    items(nonDatedAdjustments, key = { "hist_a_${it.id}" }) { adj ->
                        AdjustmentRowCard(
                            adj = adj,
                            gameName = gameMap[adj.gameId]?.name ?: "Unknown game",
                            onDelete = { onDeleteAdjustment(adj.id) }
                        )
                    }
                }
            }
        } else {
            // GAMING CALENDAR VIEW
            item(key = "calendar_grid") {
                PlayoraCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { currentMonth = currentMonth.minusMonths(1) }) {
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous month")
                        }
                        Text(
                            text = "${currentMonth.month.getDisplayName(TextStyle.FULL, Locale.getDefault())} ${currentMonth.year}",
                            style = MaterialTheme.typography.titleLarge
                        )
                        IconButton(onClick = { currentMonth = currentMonth.plusMonths(1) }) {
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next month")
                        }
                    }
                    Spacer(Modifier.height(8.dp))

                    // Weekday headers Mon..Sun
                    Row(modifier = Modifier.fillMaxWidth()) {
                        listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun").forEach { d ->
                            Box(
                                modifier = Modifier.weight(1f),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(d, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))

                    val firstOfMonth = currentMonth.atDay(1)
                    val leadingBlanks = (firstOfMonth.dayOfWeek.value - 1)
                    val daysInMonth = currentMonth.lengthOfMonth()
                    val totalCells = leadingBlanks + daysInMonth
                    val rows = (totalCells + 6) / 7
                    val monthMax = (1..daysInMonth).maxOfOrNull { day ->
                        state.dailyMap[currentMonth.atDay(day)]?.totalSeconds ?: 0L
                    }?.coerceAtLeast(3600L) ?: 3600L

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        for (r in 0 until rows) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                for (c in 0..6) {
                                    val cellIdx = r * 7 + c
                                    val dayNum = cellIdx - leadingBlanks + 1
                                    if (dayNum < 1 || dayNum > daysInMonth) {
                                        Spacer(modifier = Modifier.weight(1f).aspectRatio(1f))
                                    } else {
                                        val date = currentMonth.atDay(dayNum)
                                        val activity = state.dailyMap[date]
                                        val secs = activity?.totalSeconds ?: 0L
                                        val hasZeroSessions = activity?.hasRecordedSessions == true && secs == 0L
                                        val isSelected = date == selectedDate
                                        val bg = when {
                                            secs <= 0L -> MaterialTheme.colorScheme.surfaceVariant
                                            secs < monthMax * 0.25f -> MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                                            secs < monthMax * 0.6f -> MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                                            else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.72f)
                                        }
                                        val textColor = if (secs >= monthMax * 0.6f) Color.White else MaterialTheme.colorScheme.onSurface
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .aspectRatio(1f)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(bg)
                                                .then(
                                                    if (isSelected) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(10.dp))
                                                    else Modifier
                                                )
                                                .clickable { selectedDate = date }
                                                .semantics {
                                                    contentDescription = "${TimeFormatter.formatFullDate(date)}, ${TimeFormatter.formatCompact(secs)}"
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                Text(
                                                    text = "$dayNum",
                                                    style = MaterialTheme.typography.labelMedium.copy(
                                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                                    ),
                                                    color = textColor
                                                )
                                                if (secs > 0L) {
                                                    Text(
                                                        text = TimeFormatter.formatCompact(secs),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = textColor,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Clip
                                                    )
                                                } else if (hasZeroSessions) {
                                                    Text("0m", style = MaterialTheme.typography.labelSmall, color = textColor)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item(key = "calendar_year_heatmap") {
                PlayoraGlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Year overview heatmap", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "52-week intensity overview (tappable)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = { showYearHeatmap = !showYearHeatmap }) {
                            Text(if (showYearHeatmap) "Hide" else "Show")
                        }
                    }
                    if (showYearHeatmap) {
                        Spacer(Modifier.height(10.dp))
                        ActivityHeatmap(
                            dailyMap = state.dailyMap,
                            endDate = state.today,
                            weeksCount = 52,
                            onDaySelected = { d ->
                                selectedDate = d
                                currentMonth = YearMonth.from(d)
                            }
                        )
                    }
                }
            }

            // Selected Day Breakdown
            item(key = "calendar_selected_day") {
                val activity = state.dailyMap[selectedDate]
                val dayTotal = activity?.totalSeconds ?: 0L
                val breakdown = activity?.gameBreakdownSeconds?.entries?.sortedByDescending { it.value }.orEmpty()

                PlayoraCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(TimeFormatter.formatFullDate(selectedDate), style = MaterialTheme.typography.titleLarge)
                            Text(
                                text = when {
                                    dayTotal > 0L -> "Recorded dated playtime"
                                    activity?.hasRecordedSessions == true -> "Zero-minute activity logged"
                                    else -> "No recorded data for this day"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = TimeFormatter.formatFull(dayTotal),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (breakdown.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        HorizontalDivider(color = ext.divider)
                        Spacer(Modifier.height(8.dp))
                        breakdown.forEach { (gId, secs) ->
                            val game = gameMap[gId]
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { game?.let { onOpenGameProfile(it.id) } }
                                    .padding(vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = game?.name ?: "Unknown game",
                                    style = MaterialTheme.typography.bodyMedium,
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

            if (nonDatedAdjustments.isNotEmpty()) {
                item(key = "calendar_period_adjustments") {
                    PlayoraCard(containerColor = MaterialTheme.colorScheme.surfaceVariant) {
                        SectionHeader(
                            title = "Period-only & baseline totals",
                            subtitle = "Shown separately because exact daily dates were not specified"
                        )
                        Spacer(Modifier.height(8.dp))
                        nonDatedAdjustments.forEach { adj ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${gameMap[adj.gameId]?.name ?: "Game"} · ${adj.scope.label}",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = TimeFormatter.formatFull(adj.durationSeconds),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdjustmentRowCard(
    adj: TimeAdjustmentEntity,
    gameName: String,
    onDelete: () -> Unit
) {
    PlayoraCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(gameName, style = MaterialTheme.typography.titleSmall)
                Text(
                    text = "${adj.scope.label} · ${adj.sourceLabel}" +
                        if (adj.note.isNotBlank()) " · ${adj.note}" else "",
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
                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete adjustment",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
