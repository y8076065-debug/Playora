package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.local.GameEntity
import com.example.data.local.JournalEntryEntity
import com.example.domain.time.TimeFormatter
import com.example.ui.PlayoraMainState
import com.example.ui.components.GlassBottomSheet
import com.example.ui.components.GlassDialog
import com.example.ui.components.GlassEmptyState
import com.example.ui.components.GlassFilterChip
import com.example.ui.components.GlassSectionHeader
import com.example.ui.components.PlayoraGlassCard
import com.example.ui.theme.LocalPlayoraExtended
import java.io.File
import kotlinx.coroutines.launch

private val JournalExperienceTags = listOf(
    "Story", "Discovery", "Challenge", "Relaxing", "Co-op", "Memorable", "Review", "Milestone"
)

private enum class JournalFilterTab(val label: String) {
    ALL("All"),
    PINNED("Pinned")
}

@Composable
fun JournalScreen(
    state: PlayoraMainState,
    initialGameFilterId: Long? = null,
    onBack: () -> Unit,
    onCopyPickedImage: suspend (Uri, String) -> String?,
    onUpsertEntry: (JournalEntryEntity) -> Unit,
    onTogglePinned: (JournalEntryEntity) -> Unit,
    onDeleteEntry: (Long) -> Unit,
    onSaveDraft: (String, String, Long?) -> Unit,
    onClearDraft: () -> Unit,
    onExportText: () -> Unit,
    onExportCsv: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val ext = LocalPlayoraExtended.current
    val gameMap = remember(state.games) { state.games.associateBy { it.id } }

    var searchQuery by remember { mutableStateOf("") }
    var filterTab by remember { mutableStateOf(JournalFilterTab.ALL) }
    var selectedGameFilter by remember(initialGameFilterId) { mutableStateOf<Long?>(initialGameFilterId) }
    var selectedExpFilter by remember { mutableStateOf<String?>(null) }

    var editingEntry by remember { mutableStateOf<JournalEntryEntity?>(null) }
    var showComposeSheet by remember { mutableStateOf(false) }
    var deletingEntry by remember { mutableStateOf<JournalEntryEntity?>(null) }

    val availableExpTags = remember(state.journalEntries) {
        (JournalExperienceTags + state.journalEntries.map { it.experienceTag }.filter { it.isNotBlank() }).distinct()
    }

    val filteredEntries = remember(
        state.journalEntries,
        searchQuery,
        filterTab,
        selectedGameFilter,
        selectedExpFilter,
        gameMap
    ) {
        state.journalEntries.filter { entry ->
            val tabOk = when (filterTab) {
                JournalFilterTab.ALL -> true
                JournalFilterTab.PINNED -> entry.isPinned
            }
            val gameOk = selectedGameFilter == null || entry.gameId == selectedGameFilter
            val expOk = selectedExpFilter == null || entry.experienceTag.equals(selectedExpFilter, ignoreCase = true)
            val gameName = entry.gameId?.let { gameMap[it]?.name } ?: ""
            val queryOk = searchQuery.isBlank() ||
                entry.title.contains(searchQuery, ignoreCase = true) ||
                entry.body.contains(searchQuery, ignoreCase = true) ||
                entry.tagsCsv.contains(searchQuery, ignoreCase = true) ||
                entry.experienceTag.contains(searchQuery, ignoreCase = true) ||
                gameName.contains(searchQuery, ignoreCase = true)
            tabOk && gameOk && expOk && queryOk
        }
    }

    val pinnedEntries = remember(filteredEntries) { filteredEntries.filter { it.isPinned } }
    val timelineEntries = remember(filteredEntries) { filteredEntries }

    Scaffold(
        containerColor = Color.Transparent,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingEntry = null
                    showComposeSheet = true
                },
                modifier = Modifier.testTag("journal_add_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Write journal entry")
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("journal_screen_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "journal_topbar") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("journal_back_button")) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                        }
                        Spacer(Modifier.width(4.dp))
                        Column {
                            Text("Gaming Journal", style = MaterialTheme.typography.headlineSmall)
                            Text(
                                "100% private & offline · ${state.journalEntries.size} ${if (state.journalEntries.size == 1) "entry" else "entries"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(onClick = onExportText, enabled = state.journalEntries.isNotEmpty()) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("TXT")
                        }
                        TextButton(onClick = onExportCsv, enabled = state.journalEntries.isNotEmpty()) {
                            Text("CSV")
                        }
                    }
                }
            }

            // Draft resume banner if unsaved draft exists
            if (state.preferences.journalDraft.title.isNotBlank() || state.preferences.journalDraft.body.isNotBlank()) {
                item(key = "draft_banner") {
                    PlayoraGlassCard(containerColor = ext.softLavender) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Saved draft ready", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    state.preferences.journalDraft.title.ifBlank { state.preferences.journalDraft.body },
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            TextButton(onClick = {
                                editingEntry = null
                                showComposeSheet = true
                            }) { Text("Resume") }
                            TextButton(onClick = onClearDraft) { Text("Discard") }
                        }
                    }
                }
            }

            item(key = "journal_search_filters") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search title, notes, game, or tag") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("journal_search_input")
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        JournalFilterTab.entries.forEach { tab ->
                            GlassFilterChip(
                                selected = filterTab == tab,
                                onClick = { filterTab = tab },
                                label = tab.label
                            )
                        }
                        if (selectedGameFilter != null) {
                            GlassFilterChip(
                                selected = true,
                                onClick = { selectedGameFilter = null },
                                label = "Game: ${gameMap[selectedGameFilter]?.name ?: "Selected"} ✕"
                            )
                        }
                        availableExpTags.take(6).forEach { tag ->
                            GlassFilterChip(
                                selected = selectedExpFilter == tag,
                                onClick = {
                                    selectedExpFilter = if (selectedExpFilter == tag) null else tag
                                },
                                label = tag
                            )
                        }
                    }

                    if (state.games.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = selectedGameFilter == null,
                                onClick = { selectedGameFilter = null },
                                label = { Text("All games") }
                            )
                            state.games.filter { !it.isArchived }.forEach { g ->
                                FilterChip(
                                    selected = selectedGameFilter == g.id,
                                    onClick = { selectedGameFilter = if (selectedGameFilter == g.id) null else g.id },
                                    label = { Text(g.name, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                                )
                            }
                        }
                    }
                }
            }

            if (state.journalEntries.isEmpty()) {
                item(key = "journal_empty") {
                    GlassEmptyState(
                        icon = Icons.Rounded.MenuBook,
                        title = "Your private gaming journal",
                        message = "Capture story thoughts, memorable moments, boss milestones, and personal ratings. Nothing here is ever shared unless you explicitly choose to.",
                        primaryButtonLabel = "Write first entry",
                        onPrimaryClick = {
                            editingEntry = null
                            showComposeSheet = true
                        }
                    )
                }
            } else if (filteredEntries.isEmpty()) {
                item(key = "journal_no_match") {
                    GlassEmptyState(
                        icon = Icons.Rounded.Search,
                        title = "No matching entries",
                        message = "Try clearing your search or experience tag filter.",
                        primaryButtonLabel = "Clear filters",
                        onPrimaryClick = {
                            searchQuery = ""
                            filterTab = JournalFilterTab.ALL
                            selectedGameFilter = null
                            selectedExpFilter = null
                        }
                    )
                }
            } else {
                if (pinnedEntries.isNotEmpty() && filterTab == JournalFilterTab.ALL) {
                    item(key = "pinned_header") {
                        GlassSectionHeader(title = "Pinned highlights", subtitle = "${pinnedEntries.size} pinned")
                    }
                }
                items(timelineEntries, key = { it.id }) { entry ->
                    val linkedGame = entry.gameId?.let { gameMap[it] }
                    JournalEntryCard(
                        entry = entry,
                        linkedGame = linkedGame,
                        onTogglePin = { onTogglePinned(entry) },
                        onEdit = {
                            editingEntry = entry
                            showComposeSheet = true
                        },
                        onDelete = { deletingEntry = entry }
                    )
                }
            }
        }
    }

    if (showComposeSheet) {
        val draft = state.preferences.journalDraft
        JournalComposeSheet(
            existing = editingEntry,
            games = state.games,
            initialDraftTitle = if (editingEntry == null) draft.title else "",
            initialDraftBody = if (editingEntry == null) draft.body else "",
            initialDraftGameId = if (editingEntry == null) (draft.gameId ?: selectedGameFilter) else editingEntry?.gameId,
            onCopyPickedImage = onCopyPickedImage,
            onSaveDraft = { t, b, g ->
                if (editingEntry == null) onSaveDraft(t, b, g)
            },
            onSave = { entry ->
                onUpsertEntry(entry)
                showComposeSheet = false
                editingEntry = null
            },
            onDismiss = {
                showComposeSheet = false
                editingEntry = null
            }
        )
    }

    deletingEntry?.let { entry ->
        GlassDialog(
            onDismissRequest = { deletingEntry = null },
            title = { Text("Delete journal entry?") },
            text = { Text("\"${entry.title}\" will be permanently removed from this device.") },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteEntry(entry.id)
                    deletingEntry = null
                }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingEntry = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun JournalEntryCard(
    entry: JournalEntryEntity,
    linkedGame: GameEntity?,
    onTogglePin: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val ext = LocalPlayoraExtended.current
    val context = LocalContext.current
    val date = remember(entry.entryTimestamp) { TimeFormatter.epochMillisToLocalDate(entry.entryTimestamp) }
    val clock = remember(entry.entryTimestamp) { TimeFormatter.formatClock(entry.entryTimestamp) }

    PlayoraGlassCard(
        useSoftTint = entry.isPinned,
        modifier = Modifier.testTag("journal_entry_card_${entry.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                )
                Text(
                    text = "${TimeFormatter.formatFullDate(date)} · $clock" +
                        (linkedGame?.let { " · ${it.name}" } ?: ""),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row {
                IconButton(onClick = onTogglePin) {
                    Icon(
                        imageVector = Icons.Rounded.PushPin,
                        contentDescription = if (entry.isPinned) "Unpin entry" else "Pin entry",
                        tint = if (entry.isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onEdit) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Edit entry", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete entry", tint = MaterialTheme.colorScheme.error)
                }
            }
        }

        if (entry.experienceTag.isNotBlank() || entry.personalRating != null) {
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (entry.experienceTag.isNotBlank()) {
                    Surface(shape = RoundedCornerShape(8.dp), color = ext.softCyan) {
                        Text(
                            entry.experienceTag,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                entry.personalRating?.let { rating ->
                    Surface(shape = RoundedCornerShape(8.dp), color = ext.peach) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(Icons.Rounded.Star, contentDescription = null, modifier = Modifier.size(12.dp))
                            Text(String.format("%.1f / 10", rating), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }

        if (entry.body.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = entry.body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        if (!entry.localAttachmentPath.isNullOrBlank()) {
            val model: Any = remember(entry.localAttachmentPath) {
                if (entry.localAttachmentPath.startsWith("/")) File(entry.localAttachmentPath) else entry.localAttachmentPath
            }
            Spacer(Modifier.height(10.dp))
            AsyncImage(
                model = ImageRequest.Builder(context).data(model).crossfade(true).build(),
                contentDescription = "Journal attachment photo",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp)
                    .clip(RoundedCornerShape(14.dp))
            )
        }

        if (entry.tagsCsv.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Tags: ${entry.tagsCsv}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun JournalComposeSheet(
    existing: JournalEntryEntity?,
    games: List<GameEntity>,
    initialDraftTitle: String,
    initialDraftBody: String,
    initialDraftGameId: Long?,
    onCopyPickedImage: suspend (Uri, String) -> String?,
    onSaveDraft: (String, String, Long?) -> Unit,
    onSave: (JournalEntryEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    var title by remember(existing) { mutableStateOf(existing?.title ?: initialDraftTitle) }
    var body by remember(existing) { mutableStateOf(existing?.body ?: initialDraftBody) }
    var selectedGameId by remember(existing) { mutableStateOf(existing?.gameId ?: initialDraftGameId) }
    var experienceTag by remember(existing) { mutableStateOf(existing?.experienceTag ?: "") }
    var ratingText by remember(existing) { mutableStateOf(existing?.personalRating?.toString() ?: "") }
    var tagsCsv by remember(existing) { mutableStateOf(existing?.tagsCsv ?: "") }
    var attachmentPath by remember(existing) { mutableStateOf(existing?.localAttachmentPath) }
    var isPinned by remember(existing) { mutableStateOf(existing?.isPinned ?: false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var showDiscardConfirm by remember { mutableStateOf(false) }
    var showGameMenu by remember { mutableStateOf(false) }

    val hasUnsavedChanges = remember(title, body, attachmentPath, existing) {
        if (existing == null) {
            title.isNotBlank() || body.isNotBlank() || attachmentPath != null
        } else {
            title != existing.title || body != existing.body || attachmentPath != existing.localAttachmentPath
        }
    }

    // Autosave draft for new entries
    LaunchedEffect(title, body, selectedGameId) {
        if (existing == null) {
            onSaveDraft(title, body, selectedGameId)
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val localPath = onCopyPickedImage(uri, "journal")
                if (localPath != null) attachmentPath = localPath
            }
        }
    }

    val handleDismissRequest = {
        if (existing != null && hasUnsavedChanges) {
            showDiscardConfirm = true
        } else {
            onDismiss()
        }
    }

    GlassBottomSheet(onDismissRequest = handleDismissRequest) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (existing == null) "New Journal Entry" else "Edit Journal Entry",
                style = MaterialTheme.typography.titleLarge
            )

            OutlinedTextField(
                value = title,
                onValueChange = {
                    title = it
                    errorMsg = null
                },
                label = { Text("Entry title *") },
                isError = errorMsg != null,
                supportingText = errorMsg?.let { { Text(it) } },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("journal_title_input")
            )

            OutlinedTextField(
                value = body,
                onValueChange = { body = it },
                label = { Text("Thoughts & memories") },
                minLines = 4,
                maxLines = 8,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("journal_body_input")
            )

            // Linked Game Selector
            Column {
                val selectedName = selectedGameId?.let { id -> games.firstOrNull { it.id == id }?.name } ?: "General (no specific game)"
                OutlinedButton(onClick = { showGameMenu = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("Game: $selectedName", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                DropdownMenu(expanded = showGameMenu, onDismissRequest = { showGameMenu = false }) {
                    DropdownMenuItem(
                        text = { Text("General (no specific game)") },
                        onClick = {
                            selectedGameId = null
                            showGameMenu = false
                        }
                    )
                    games.forEach { g ->
                        DropdownMenuItem(
                            text = { Text(g.name) },
                            onClick = {
                                selectedGameId = g.id
                                showGameMenu = false
                            }
                        )
                    }
                }
            }

            Text("Experience mood/tag", style = MaterialTheme.typography.titleSmall)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                JournalExperienceTags.forEach { tag ->
                    FilterChip(
                        selected = experienceTag == tag,
                        onClick = { experienceTag = if (experienceTag == tag) "" else tag },
                        label = { Text(tag) }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = ratingText,
                    onValueChange = { ratingText = it.filter { ch -> ch.isDigit() || ch == '.' }.take(4) },
                    label = { Text("Rating (0-10)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = tagsCsv,
                    onValueChange = { tagsCsv = it },
                    label = { Text("Custom tags") },
                    placeholder = { Text("boss, ending") },
                    singleLine = true,
                    modifier = Modifier.weight(1.4f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = {
                        photoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                ) {
                    Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (attachmentPath == null) "Attach local photo" else "Change photo")
                }
                if (attachmentPath != null) {
                    TextButton(onClick = { attachmentPath = null }) { Text("Remove") }
                }
            }

            if (!attachmentPath.isNullOrBlank()) {
                val model: Any = remember(attachmentPath) {
                    if (attachmentPath!!.startsWith("/")) File(attachmentPath!!) else attachmentPath!!
                }
                AsyncImage(
                    model = ImageRequest.Builder(context).data(model).crossfade(true).build(),
                    contentDescription = "Selected photo preview",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                        .clip(RoundedCornerShape(12.dp))
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Pin highlight", style = MaterialTheme.typography.titleSmall)
                Switch(checked = isPinned, onCheckedChange = { isPinned = it })
            }

            Button(
                onClick = {
                    val trimmedTitle = title.trim()
                    if (trimmedTitle.isEmpty()) {
                        errorMsg = "Please enter an entry title."
                        return@Button
                    }
                    val now = System.currentTimeMillis()
                    val parsedRating = ratingText.toFloatOrNull()?.coerceIn(0f, 10f)
                    val entry = (existing ?: JournalEntryEntity(title = trimmedTitle, body = body.trim())).copy(
                        gameId = selectedGameId,
                        title = trimmedTitle,
                        body = body.trim(),
                        experienceTag = experienceTag.trim(),
                        personalRating = parsedRating,
                        tagsCsv = tagsCsv.trim(),
                        localAttachmentPath = attachmentPath,
                        isPinned = isPinned,
                        updatedAt = now
                    )
                    onSave(entry)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp)
                    .testTag("journal_save_button")
            ) {
                Text("Save Entry")
            }
        }
    }

    if (showDiscardConfirm) {
        GlassDialog(
            onDismissRequest = { showDiscardConfirm = false },
            title = { Text("Discard unsaved edits?") },
            text = { Text("You have unsaved changes to this journal entry.") },
            confirmButton = {
                TextButton(onClick = {
                    showDiscardConfirm = false
                    onDismiss()
                }) { Text("Discard", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardConfirm = false }) { Text("Keep editing") }
            }
        )
    }
}
