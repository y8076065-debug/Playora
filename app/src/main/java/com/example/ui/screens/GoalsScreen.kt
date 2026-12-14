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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.GameEntity
import com.example.data.local.GameGoalEntity
import com.example.data.local.GoalStatus
import com.example.data.local.GoalType
import com.example.domain.time.TimeAccountingEngine
import com.example.domain.time.TimeFormatter
import com.example.ui.PlayoraMainState
import com.example.ui.components.GlassBottomSheet
import com.example.ui.components.GlassDialog
import com.example.ui.components.GlassEmptyState
import com.example.ui.components.GlassFilterChip
import com.example.ui.components.PlayoraGlassCard
import com.example.ui.theme.LocalPlayoraExtended
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@Composable
fun GoalsScreen(
    state: PlayoraMainState,
    onBack: () -> Unit,
    onUpsertGoal: (GameGoalEntity) -> Unit,
    onSetGoalStatus: (GameGoalEntity, GoalStatus) -> Unit,
    onIncrementManual: (GameGoalEntity, Int) -> Unit,
    onDeleteGoal: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val gameMap = remember(state.games) { state.games.associateBy { it.id } }
    var statusFilter by remember { mutableStateOf(GoalStatus.ACTIVE) }
    var showSheet by remember { mutableStateOf(false) }
    var editingGoal by remember { mutableStateOf<GameGoalEntity?>(null) }
    var deletingGoal by remember { mutableStateOf<GameGoalEntity?>(null) }

    val filtered = remember(state.evaluatedGoals, statusFilter) {
        state.evaluatedGoals.filter { it.goal.status == statusFilter }
    }

    Scaffold(
        containerColor = Color.Transparent,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingGoal = null
                    showSheet = true
                },
                modifier = Modifier.testTag("goals_add_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Create goal")
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("goals_screen_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "goals_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("goals_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                    Spacer(Modifier.width(4.dp))
                    Column {
                        Text("Custom Goals", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            "Personal milestones on your terms · pause or archive anytime",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item(key = "goals_status_filter") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GoalStatus.entries.forEach { st ->
                        val count = state.goals.count { it.status == st }
                        GlassFilterChip(
                            selected = statusFilter == st,
                            onClick = { statusFilter = st },
                            label = "${st.label} ($count)"
                        )
                    }
                }
            }

            if (state.goals.isEmpty()) {
                item(key = "goals_empty") {
                    GlassEmptyState(
                        icon = Icons.Rounded.Flag,
                        title = "Set optional personal goals",
                        message = "Track completing a game, trimming your backlog, finishing chapters, writing journal reflections, or custom milestones. No guilt trips or forced streaks.",
                        primaryButtonLabel = "Create a goal",
                        onPrimaryClick = {
                            editingGoal = null
                            showSheet = true
                        }
                    )
                }
            } else if (filtered.isEmpty()) {
                item(key = "goals_empty_tab") {
                    PlayoraGlassCard(useSoftTint = true) {
                        Text(
                            text = "No ${statusFilter.label.lowercase()} goals right now.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(filtered, key = { it.goal.id }) { evaluated ->
                    GoalCard(
                        evaluated = evaluated,
                        linkedGame = evaluated.goal.gameId?.let { gameMap[it] },
                        onIncrementManual = { delta -> onIncrementManual(evaluated.goal, delta) },
                        onSetStatus = { newStatus -> onSetGoalStatus(evaluated.goal, newStatus) },
                        onEdit = {
                            editingGoal = evaluated.goal
                            showSheet = true
                        },
                        onDelete = { deletingGoal = evaluated.goal }
                    )
                }
            }
        }
    }

    if (showSheet) {
        GoalEditorSheet(
            existing = editingGoal,
            games = state.games,
            onSave = { goal ->
                onUpsertGoal(goal)
                showSheet = false
                editingGoal = null
            },
            onDismiss = {
                showSheet = false
                editingGoal = null
            }
        )
    }

    deletingGoal?.let { g ->
        GlassDialog(
            onDismissRequest = { deletingGoal = null },
            title = { Text("Delete goal?") },
            text = { Text("Remove \"${g.title}\"? Recorded playtime and library items are unaffected.") },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteGoal(g.id)
                    deletingGoal = null
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { deletingGoal = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun GoalCard(
    evaluated: TimeAccountingEngine.EvaluatedGoal,
    linkedGame: GameEntity?,
    onIncrementManual: (Int) -> Unit,
    onSetStatus: (GoalStatus) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val ext = LocalPlayoraExtended.current
    val goal = evaluated.goal

    PlayoraGlassCard(
        useSoftTint = evaluated.isSatisfiedBySource || goal.status == GoalStatus.COMPLETED,
        modifier = Modifier.testTag("goal_card_${goal.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(goal.title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                Text(
                    text = buildString {
                        append(goal.goalType.label)
                        linkedGame?.let { append(" · ${it.name}") }
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row {
                IconButton(onClick = onEdit) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Edit goal", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete goal", tint = MaterialTheme.colorScheme.error)
                }
            }
        }

        if (goal.description.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(goal.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = evaluated.progressLabel,
                style = MaterialTheme.typography.labelLarge,
                color = if (evaluated.isSatisfiedBySource) ext.success else MaterialTheme.colorScheme.primary
            )
            if (evaluated.isSatisfiedBySource && goal.status == GoalStatus.ACTIVE) {
                Surface(shape = RoundedCornerShape(8.dp), color = ext.successContainer) {
                    Text(
                        "Target met",
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.success,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { evaluated.progressFraction },
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(RoundedCornerShape(4.dp))
        )

        goal.targetEpochDay?.let { epoch ->
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Target date: ${TimeFormatter.formatFullDate(LocalDate.ofEpochDay(epoch))}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (goal.goalType == GoalType.CUSTOM_MILESTONE && goal.status == GoalStatus.ACTIVE) {
                OutlinedButton(onClick = { onIncrementManual(-1) }) { Text("-1") }
                OutlinedButton(onClick = { onIncrementManual(1) }) { Text("+1") }
            }
            if (goal.status == GoalStatus.ACTIVE) {
                TextButton(onClick = { onSetStatus(GoalStatus.COMPLETED) }) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Complete")
                }
                TextButton(onClick = { onSetStatus(GoalStatus.PAUSED) }) {
                    Icon(Icons.Rounded.PauseCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Pause")
                }
            } else {
                TextButton(onClick = { onSetStatus(GoalStatus.ACTIVE) }) {
                    Icon(Icons.Rounded.PlayCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Activate")
                }
            }
            if (goal.status != GoalStatus.ARCHIVED) {
                TextButton(onClick = { onSetStatus(GoalStatus.ARCHIVED) }) {
                    Icon(Icons.Rounded.Archive, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Archive")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GoalEditorSheet(
    existing: GameGoalEntity?,
    games: List<GameEntity>,
    onSave: (GameGoalEntity) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember(existing) { mutableStateOf(existing?.title ?: "") }
    var description by remember(existing) { mutableStateOf(existing?.description ?: "") }
    var goalType by remember(existing) { mutableStateOf(existing?.goalType ?: GoalType.COMPLETE_GAME) }
    var gameId by remember(existing) { mutableStateOf(existing?.gameId ?: games.firstOrNull { !it.isArchived }?.id) }
    var targetValueText by remember(existing) {
        mutableStateOf(
            existing?.targetValue?.toString() ?: when (goalType) {
                GoalType.COMPLETION_PERCENT -> "100"
                GoalType.REDUCE_BACKLOG -> "5"
                GoalType.COMPLETE_GAMES_COUNT -> "3"
                GoalType.PLAYTIME_TARGET -> "20"
                else -> "1"
            }
        )
    }
    var targetEpochDay by remember(existing) { mutableStateOf(existing?.targetEpochDay) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showGameMenu by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val needsGame = goalType == GoalType.COMPLETE_GAME ||
        goalType == GoalType.COMPLETION_PERCENT ||
        goalType == GoalType.FINISH_CHECKLIST

    GlassBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (existing == null) "Create Personal Goal" else "Edit Goal",
                style = MaterialTheme.typography.titleLarge
            )

            Text("Goal type", style = MaterialTheme.typography.titleSmall)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GoalType.entries.forEach { t ->
                    FilterChip(
                        selected = goalType == t,
                        onClick = {
                            goalType = t
                            if (existing == null) {
                                targetValueText = when (t) {
                                    GoalType.COMPLETION_PERCENT -> "100"
                                    GoalType.REDUCE_BACKLOG -> "5"
                                    GoalType.COMPLETE_GAMES_COUNT -> "3"
                                    GoalType.PLAYTIME_TARGET -> "20"
                                    GoalType.CUSTOM_MILESTONE -> "5"
                                    else -> "1"
                                }
                            }
                        },
                        label = { Text(t.label) }
                    )
                }
            }

            if (goalType == GoalType.PLAYTIME_TARGET) {
                PlayoraGlassCard(useSoftTint = true) {
                    Text(
                        "Optional playtime goal: target value is measured in hours.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it; errorMsg = null },
                label = { Text("Goal title *") },
                placeholder = { Text("e.g. Finish Elden Ring main story") },
                isError = errorMsg != null,
                supportingText = errorMsg?.let { { Text(it) } },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("goal_title_input")
            )

            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Motivation / note (optional)") },
                maxLines = 2,
                modifier = Modifier.fillMaxWidth()
            )

            if (needsGame || goalType == GoalType.WRITE_JOURNAL || goalType == GoalType.PLAYTIME_TARGET) {
                Column {
                    val selectedName = gameId?.let { id -> games.firstOrNull { it.id == id }?.name }
                        ?: if (needsGame) "Select a game" else "All games"
                    OutlinedButton(onClick = { showGameMenu = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("Game: $selectedName", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    DropdownMenu(expanded = showGameMenu, onDismissRequest = { showGameMenu = false }) {
                        if (!needsGame) {
                            DropdownMenuItem(
                                text = { Text("All games") },
                                onClick = { gameId = null; showGameMenu = false }
                            )
                        }
                        games.filter { !it.isArchived }.forEach { g ->
                            DropdownMenuItem(
                                text = { Text(g.name) },
                                onClick = { gameId = g.id; showGameMenu = false }
                            )
                        }
                    }
                }
            }

            if (goalType != GoalType.COMPLETE_GAME && goalType != GoalType.FINISH_CHECKLIST) {
                val targetLabel = when (goalType) {
                    GoalType.COMPLETION_PERCENT -> "Target completion % (1-100)"
                    GoalType.REDUCE_BACKLOG -> "Target max backlog size (e.g. 5)"
                    GoalType.PLAYTIME_TARGET -> "Target hours"
                    else -> "Target count"
                }
                OutlinedTextField(
                    value = targetValueText,
                    onValueChange = { targetValueText = it.filter { ch -> ch.isDigit() }.take(5) },
                    label = { Text(targetLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(onClick = { showDatePicker = true }, modifier = Modifier.weight(1f)) {
                    Text(
                        targetEpochDay?.let { "Target: ${TimeFormatter.formatShortDate(LocalDate.ofEpochDay(it))}" }
                            ?: "Optional target date"
                    )
                }
                if (targetEpochDay != null) {
                    TextButton(onClick = { targetEpochDay = null }) { Text("Clear") }
                }
            }

            Button(
                onClick = {
                    val trimmedTitle = title.trim()
                    if (trimmedTitle.isEmpty()) {
                        errorMsg = "Please enter a goal title."
                        return@Button
                    }
                    val target = (targetValueText.toIntOrNull() ?: 1).let {
                        if (goalType == GoalType.REDUCE_BACKLOG) it.coerceAtLeast(0) else it.coerceAtLeast(1)
                    }
                    val resolvedGameId = if (needsGame) gameId ?: games.firstOrNull()?.id else gameId
                    val now = System.currentTimeMillis()
                    val goal = (existing ?: GameGoalEntity(title = trimmedTitle, goalType = goalType)).copy(
                        title = trimmedTitle,
                        description = description.trim(),
                        goalType = goalType,
                        gameId = resolvedGameId,
                        targetValue = target,
                        targetEpochDay = targetEpochDay,
                        updatedAt = now
                    )
                    onSave(goal)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp)
                    .testTag("goal_save_button")
            ) {
                Text(if (existing == null) "Save Goal" else "Update Goal")
            }
        }
    }

    if (showDatePicker) {
        val initial = targetEpochDay?.let { LocalDate.ofEpochDay(it) } ?: LocalDate.now().plusMonths(1)
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = initial.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { ms ->
                        targetEpochDay = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay()
                    }
                    showDatePicker = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) { DatePicker(state = pickerState) }
    }
}
