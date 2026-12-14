package com.example.ui.screens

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
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.CollectionStatus
import com.example.domain.time.GameAggregateSummary
import com.example.domain.time.TimeFormatter
import com.example.ui.PlayoraMainState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GameAvatar
import com.example.ui.components.GlassFilterChip
import com.example.ui.components.GlassGameCard
import com.example.ui.components.PlayoraGlassCard

enum class GameSortOption(val label: String) {
    LIFETIME("Lifetime"),
    RECENT("Recent activity"),
    ADDED("Recently added"),
    NAME("Name A–Z"),
    RATING("Personal rating"),
    COMPLETION("Completion %"),
    SESSIONS("Most active")
}

enum class GameFilterOption(val label: String) {
    ACTIVE("Active"),
    FAVOURITES("Favourites"),
    INSTALLED("Installed"),
    MANUAL("Manual-only"),
    AUTO_TRACKED("Auto-tracked"),
    ARCHIVED("Archived")
}

@Composable
fun GamesScreen(
    state: PlayoraMainState,
    onOpenGameProfile: (Long) -> Unit,
    onOpenAddGame: () -> Unit,
    onOpenScanApps: () -> Unit,
    onToggleFavourite: (Long, Boolean) -> Unit,
    onSetArchived: (Long, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var query by remember { mutableStateOf("") }
    var sortOption by remember { mutableStateOf(GameSortOption.LIFETIME) }
    var filterOption by remember { mutableStateOf(GameFilterOption.ACTIVE) }
    var selectedStatus by remember { mutableStateOf<CollectionStatus?>(null) }
    var selectedCategory by remember { mutableStateOf<String?>(null) }
    var selectedPlatform by remember { mutableStateOf<String?>(null) }
    var isGridView by remember { mutableStateOf(false) }

    val categories = remember(state.games) {
        state.games.map { it.category }.distinct().sorted()
    }
    val platforms = remember(state.games) {
        state.games.map { it.platform }.distinct().sorted()
    }

    val filteredGames = remember(
        state.gameSummaries,
        state.metadataMap,
        query,
        sortOption,
        filterOption,
        selectedStatus,
        selectedCategory,
        selectedPlatform
    ) {
        state.gameSummaries
            .filter { s ->
                val g = s.game
                val meta = state.metadataMap[g.id]
                val status = meta?.collectionStatus ?: CollectionStatus.BACKLOG
                val matchesQuery = query.isBlank() ||
                    g.name.contains(query, ignoreCase = true) ||
                    g.category.contains(query, ignoreCase = true) ||
                    g.platform.contains(query, ignoreCase = true) ||
                    (meta?.tagsCsv?.contains(query, ignoreCase = true) == true) ||
                    (meta?.developer?.contains(query, ignoreCase = true) == true)
                val matchesFilter = when (filterOption) {
                    GameFilterOption.ACTIVE -> !g.isArchived
                    GameFilterOption.FAVOURITES -> !g.isArchived && g.isFavourite
                    GameFilterOption.INSTALLED -> !g.isArchived && g.isInstalled
                    GameFilterOption.MANUAL -> !g.isArchived && g.packageName.isNullOrBlank()
                    GameFilterOption.AUTO_TRACKED -> !g.isArchived && !g.packageName.isNullOrBlank() && g.trackingEnabled
                    GameFilterOption.ARCHIVED -> g.isArchived
                }
                val matchesStatus = selectedStatus == null || status == selectedStatus
                val matchesCat = selectedCategory == null || g.category == selectedCategory
                val matchesPlat = selectedPlatform == null || g.platform == selectedPlatform
                matchesQuery && matchesFilter && matchesStatus && matchesCat && matchesPlat
            }
            .let { list ->
                when (sortOption) {
                    GameSortOption.LIFETIME -> list.sortedWith(
                        compareByDescending<GameAggregateSummary> { it.game.isFavourite }
                            .thenByDescending { it.lifetimeSeconds }
                            .thenBy { it.game.name.lowercase() }
                    )
                    GameSortOption.RECENT -> list.sortedWith(
                        compareByDescending<GameAggregateSummary> { it.lastPlayedDate?.toEpochDay() ?: -1L }
                            .thenByDescending { it.lifetimeSeconds }
                    )
                    GameSortOption.ADDED -> list.sortedByDescending { it.game.createdAt }
                    GameSortOption.NAME -> list.sortedBy { it.game.name.lowercase() }
                    GameSortOption.RATING -> list.sortedByDescending {
                        state.metadataMap[it.game.id]?.personalRating ?: -1f
                    }
                    GameSortOption.COMPLETION -> list.sortedByDescending {
                        state.metadataMap[it.game.id]?.completionPercent ?: 0
                    }
                    GameSortOption.SESSIONS -> list.sortedByDescending { it.sessionCount }
                }
            }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("games_screen_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "games_header") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Game Library", style = MaterialTheme.typography.headlineMedium)
                        Text(
                            text = "${state.globalSummary.activeGamesCount} active · ${state.collectionOverview.backlogCount} backlog · ${state.collectionOverview.completedCount} completed",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { isGridView = !isGridView },
                            modifier = Modifier.testTag("games_layout_toggle")
                        ) {
                            Icon(
                                imageVector = if (isGridView) Icons.AutoMirrored.Rounded.ViewList else Icons.Rounded.GridView,
                                contentDescription = if (isGridView) "Switch to list layout" else "Switch to grid layout"
                            )
                        }
                        FilledTonalButton(
                            onClick = onOpenScanApps,
                            modifier = Modifier.testTag("games_scan_apps_button")
                        ) {
                            Icon(Icons.Rounded.InstallMobile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Scan")
                        }
                        Button(
                            onClick = onOpenAddGame,
                            modifier = Modifier.testTag("games_add_manual_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add")
                        }
                    }
                }

                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search games, genre, platform, or tag") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Rounded.Clear, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("games_search_input")
                )

                // Library Scope Chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GameFilterOption.entries.forEach { opt ->
                        GlassFilterChip(
                            selected = filterOption == opt,
                            onClick = { filterOption = opt },
                            label = opt.label
                        )
                    }
                }

                // Collection Status Chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GlassFilterChip(
                        selected = selectedStatus == null,
                        onClick = { selectedStatus = null },
                        label = "All statuses"
                    )
                    CollectionStatus.entries.forEach { st ->
                        GlassFilterChip(
                            selected = selectedStatus == st,
                            onClick = { selectedStatus = if (selectedStatus == st) null else st },
                            label = st.label
                        )
                    }
                }

                // Sort, Genre & Platform chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GameSortOption.entries.forEach { s ->
                        GlassFilterChip(
                            selected = sortOption == s,
                            onClick = { sortOption = s },
                            label = "Sort: ${s.label}"
                        )
                    }
                    categories.forEach { cat ->
                        GlassFilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = if (selectedCategory == cat) null else cat },
                            label = cat
                        )
                    }
                    platforms.forEach { plat ->
                        GlassFilterChip(
                            selected = selectedPlatform == plat,
                            onClick = { selectedPlatform = if (selectedPlatform == plat) null else plat },
                            label = plat
                        )
                    }
                }
            }
        }

        if (filteredGames.isEmpty()) {
            item(key = "games_empty") {
                EmptyStateCard(
                    icon = Icons.Rounded.SportsEsports,
                    title = if (state.games.isEmpty()) "No games in your library yet" else "No matching games",
                    message = if (state.games.isEmpty()) {
                        "Scan installed Android apps to choose which ones are games, or add any PC, console, cloud, or emulator game manually."
                    } else {
                        "Try clearing your search or switching library filters."
                    },
                    primaryButtonLabel = if (state.games.isEmpty()) "Scan installed apps" else "Reset filters",
                    onPrimaryClick = {
                        if (state.games.isEmpty()) onOpenScanApps()
                        else {
                            query = ""
                            filterOption = GameFilterOption.ACTIVE
                            selectedStatus = null
                            selectedCategory = null
                            selectedPlatform = null
                        }
                    },
                    secondaryButtonLabel = if (state.games.isEmpty()) "Add manually" else null,
                    onSecondaryClick = if (state.games.isEmpty()) onOpenAddGame else null
                )
            }
        } else if (!isGridView) {
            items(filteredGames, key = { it.game.id }) { summary ->
                val game = summary.game
                val meta = state.metadataMap[game.id]
                GlassGameCard(
                    summary = summary,
                    metadata = meta,
                    onClick = { onOpenGameProfile(game.id) },
                    onToggleFavourite = { onToggleFavourite(game.id, game.isFavourite) },
                    onToggleArchive = { onSetArchived(game.id, !game.isArchived) },
                    modifier = Modifier.testTag("game_card_${game.id}")
                )
            }
        } else {
            val rows = filteredGames.chunked(2)
            items(rows, key = { row -> row.joinToString("_") { it.game.id.toString() } }) { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    pair.forEach { summary ->
                        val game = summary.game
                        val meta = state.metadataMap[game.id]
                        val status = meta?.collectionStatus ?: CollectionStatus.BACKLOG
                        val completion = meta?.completionPercent ?: 0
                        PlayoraGlassCard(
                            onClick = { onOpenGameProfile(game.id) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("game_card_${game.id}")
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    GameAvatar(game = game, size = 44.dp)
                                    Text(
                                        text = TimeFormatter.formatCompact(summary.lifetimeSeconds),
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Text(
                                    text = game.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${game.category} · ${game.platform}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                                    Text(
                                        text = status.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        maxLines = 1
                                    )
                                }
                                if (completion > 0) {
                                    LinearProgressIndicator(
                                        progress = { (completion / 100f).coerceIn(0f, 1f) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(4.dp)
                                            .clip(RoundedCornerShape(2.dp))
                                    )
                                }
                            }
                        }
                    }
                    if (pair.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}
