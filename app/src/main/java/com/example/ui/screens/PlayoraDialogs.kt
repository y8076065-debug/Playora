package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.backup.BackupImportPreview
import com.example.data.local.AdjustmentScope
import com.example.data.local.CollectionStatus
import com.example.data.local.GameCollectionMetadataEntity
import com.example.data.local.GameEntity
import com.example.data.local.PlaySessionEntity
import com.example.data.local.SessionSource
import com.example.data.prefs.ManualEntryDefaultMode
import com.example.domain.time.TimeFormatter
import com.example.tracking.InstalledAppInfo
import com.example.tracking.TrackingDiagnostics
import com.example.tracking.TrackingPermissionState
import com.example.ui.components.DhmDurationEditor
import com.example.ui.components.DrawableAvatar
import com.example.ui.components.GlassBottomSheet
import com.example.ui.components.GlassDialog
import com.example.ui.components.PlayoraCard
import com.example.ui.theme.LocalPlayoraExtended
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.launch

private val DefaultCategories = listOf(
    "Action", "Adventure", "RPG", "Strategy", "Simulation",
    "Racing", "Puzzle", "Casual", "Sports", "Shooter", "Other"
)

private val DefaultPlatforms = listOf(
    "Android", "PC", "Console", "Emulator", "Cloud Gaming", "Handheld", "Other"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddOrEditGameSheet(
    existingGame: GameEntity? = null,
    existingMetadata: GameCollectionMetadataEntity? = null,
    onCopyPickedImage: (suspend (Uri, String) -> String?)? = null,
    onSaveNew: (name: String, pkg: String?, category: String, platform: String, coverUri: String?, notes: String, tracking: Boolean) -> Unit,
    onSaveNewWithMetadata: ((
        name: String,
        pkg: String?,
        category: String,
        platform: String,
        coverUri: String?,
        notes: String,
        tracking: Boolean,
        status: CollectionStatus,
        developer: String,
        publisher: String,
        releaseYear: Int?,
        personalRating: Float?,
        tagsCsv: String
    ) -> Unit)? = null,
    onUpdateExisting: (GameEntity) -> Unit,
    onUpdateMetadata: ((GameCollectionMetadataEntity) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var name by remember(existingGame) { mutableStateOf(existingGame?.name ?: "") }
    var category by remember(existingGame) { mutableStateOf(existingGame?.category ?: "Action") }
    var customCategory by remember { mutableStateOf("") }
    var platform by remember(existingGame) { mutableStateOf(existingGame?.platform ?: "Android") }
    var packageName by remember(existingGame) { mutableStateOf(existingGame?.packageName ?: "") }
    var coverUri by remember(existingGame) { mutableStateOf(existingGame?.coverUri) }
    var notes by remember(existingGame) { mutableStateOf(existingGame?.notes ?: "") }
    var trackingEnabled by remember(existingGame) { mutableStateOf(existingGame?.trackingEnabled ?: false) }
    var nameError by remember { mutableStateOf<String?>(null) }

    var showCollectionDetails by remember(existingGame, existingMetadata) { mutableStateOf(false) }
    var collectionStatus by remember(existingMetadata) {
        mutableStateOf(existingMetadata?.collectionStatus ?: CollectionStatus.BACKLOG)
    }
    var developer by remember(existingMetadata) { mutableStateOf(existingMetadata?.developer ?: "") }
    var publisher by remember(existingMetadata) { mutableStateOf(existingMetadata?.publisher ?: "") }
    var releaseYearText by remember(existingMetadata) {
        mutableStateOf(existingMetadata?.releaseYear?.toString() ?: "")
    }
    var ratingText by remember(existingMetadata) {
        mutableStateOf(existingMetadata?.personalRating?.toString() ?: "")
    }
    var tagsCsv by remember(existingMetadata) { mutableStateOf(existingMetadata?.tagsCsv ?: "") }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            if (onCopyPickedImage != null) {
                scope.launch {
                    val localPath = onCopyPickedImage(uri, "covers")
                    if (localPath != null) {
                        coverUri = localPath
                    }
                }
            } else {
                runCatching {
                    context.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
                coverUri = uri.toString()
            }
        }
    }

    GlassBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (existingGame == null) "Add Game" else "Edit Game",
                style = MaterialTheme.typography.titleLarge
            )

            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it
                    nameError = null
                },
                label = { Text("Game title *") },
                isError = nameError != null,
                supportingText = nameError?.let { { Text(it) } },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("game_name_input")
            )

            Text("Platform", style = MaterialTheme.typography.titleSmall)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DefaultPlatforms.forEach { p ->
                    FilterChip(
                        selected = platform == p,
                        onClick = { platform = p },
                        label = { Text(p) }
                    )
                }
            }

            Text("Category", style = MaterialTheme.typography.titleSmall)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DefaultCategories.forEach { c ->
                    FilterChip(
                        selected = category == c && customCategory.isBlank(),
                        onClick = {
                            category = c
                            customCategory = ""
                        },
                        label = { Text(c) }
                    )
                }
            }
            OutlinedTextField(
                value = customCategory,
                onValueChange = { customCategory = it },
                label = { Text("Or custom category (optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            if (existingGame?.packageName != null || platform == "Android" || platform == "Emulator" || platform == "Cloud Gaming") {
                OutlinedTextField(
                    value = packageName,
                    onValueChange = { packageName = it.trim() },
                    label = { Text("Android package name (optional)") },
                    placeholder = { Text("e.g. com.example.game") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (packageName.isNotBlank()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Enable automatic tracking", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Uses Usage Access when granted.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(checked = trackingEnabled, onCheckedChange = { trackingEnabled = it })
                    }
                }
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
                    Text(if (coverUri == null) "Pick cover image" else "Change cover")
                }
                if (coverUri != null) {
                    TextButton(onClick = { coverUri = null }) { Text("Remove cover") }
                }
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Notes (optional)") },
                maxLines = 3,
                modifier = Modifier.fillMaxWidth()
            )

            TextButton(
                onClick = { showCollectionDetails = !showCollectionDetails },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    if (showCollectionDetails) "Hide collection details" else "Collection status, tags & metadata (optional)"
                )
            }

            if (showCollectionDetails) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Collection status", style = MaterialTheme.typography.titleSmall)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CollectionStatus.entries.forEach { st ->
                            FilterChip(
                                selected = collectionStatus == st,
                                onClick = { collectionStatus = st },
                                label = { Text(st.label) }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = releaseYearText,
                            onValueChange = { releaseYearText = it.filter { ch -> ch.isDigit() }.take(4) },
                            label = { Text("Release year") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = ratingText,
                            onValueChange = { ratingText = it.filter { ch -> ch.isDigit() || ch == '.' }.take(4) },
                            label = { Text("Rating (0-10)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = tagsCsv,
                        onValueChange = { tagsCsv = it },
                        label = { Text("Tags (comma-separated)") },
                        placeholder = { Text("cozy, co-op, indie") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Button(
                onClick = {
                    val trimmed = name.trim()
                    if (trimmed.isEmpty()) {
                        nameError = "Please enter a game name."
                        return@Button
                    }
                    val finalCategory = customCategory.trim().ifEmpty { category }
                    val pkg = packageName.trim().takeIf { it.isNotEmpty() }
                    val relYear = releaseYearText.toIntOrNull()?.takeIf { it in 1970..2100 }
                    val parsedRating = ratingText.toFloatOrNull()?.coerceIn(0f, 10f)
                    if (existingGame == null) {
                        if (onSaveNewWithMetadata != null) {
                            onSaveNewWithMetadata(
                                trimmed,
                                pkg,
                                finalCategory,
                                platform,
                                coverUri,
                                notes.trim(),
                                trackingEnabled && pkg != null,
                                collectionStatus,
                                developer.trim(),
                                publisher.trim(),
                                relYear,
                                parsedRating,
                                tagsCsv.trim()
                            )
                        } else {
                            onSaveNew(trimmed, pkg, finalCategory, platform, coverUri, notes, trackingEnabled && pkg != null)
                        }
                    } else {
                        onUpdateExisting(
                            existingGame.copy(
                                name = trimmed,
                                category = finalCategory,
                                platform = platform,
                                packageName = pkg,
                                coverUri = coverUri,
                                notes = notes.trim(),
                                trackingEnabled = trackingEnabled && pkg != null
                            )
                        )
                        if (onUpdateMetadata != null && (showCollectionDetails || existingMetadata != null)) {
                            val base = existingMetadata ?: GameCollectionMetadataEntity(gameId = existingGame.id)
                            onUpdateMetadata(
                                base.copy(
                                    collectionStatus = collectionStatus,
                                    developer = developer.trim(),
                                    publisher = publisher.trim(),
                                    releaseYear = relYear,
                                    personalRating = parsedRating,
                                    tagsCsv = tagsCsv.trim(),
                                    updatedAt = System.currentTimeMillis()
                                )
                            )
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp)
                    .testTag("save_game_button")
            ) {
                Text(if (existingGame == null) "Add to Library" else "Save Changes")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScanInstalledAppsSheet(
    apps: List<InstalledAppInfo>,
    isScanning: Boolean,
    existingPackages: Set<String>,
    onRescan: () -> Unit,
    onAddSelected: (List<InstalledAppInfo>) -> Unit,
    onDismiss: () -> Unit
) {
    LaunchedEffect(Unit) {
        if (apps.isEmpty() && !isScanning) onRescan()
    }

    var search by remember { mutableStateOf("") }
    val selectedPackages = remember { mutableStateListOf<String>() }

    val filtered = remember(apps, search) {
        apps.filter {
            search.isBlank() ||
                it.appName.contains(search, ignoreCase = true) ||
                it.packageName.contains(search, ignoreCase = true)
        }
    }

    GlassBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Select Installed Games", style = MaterialTheme.typography.titleLarge)
                TextButton(onClick = onRescan) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Rescan")
                }
            }
            Text(
                text = "Playora lists launchable apps visible via Android's standard launcher query—no broad package-list permission is used. Pick only the apps you want tracked as games.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Filter installed apps") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            if (isScanning) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator()
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(filtered, key = { it.packageName }) { app ->
                        val alreadyAdded = app.packageName in existingPackages
                        val checked = app.packageName in selectedPackages
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !alreadyAdded) {
                                    if (checked) selectedPackages.remove(app.packageName)
                                    else selectedPackages.add(app.packageName)
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                DrawableAvatar(drawable = app.icon, label = app.appName, size = 38.dp)
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(app.appName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        text = buildString {
                                            if (app.isSuggestedGame) append("Suggested game · ")
                                            append(app.packageName)
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (alreadyAdded) {
                                    Text("Added", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                } else {
                                    Checkbox(
                                        checked = checked,
                                        onCheckedChange = { isChecked ->
                                            if (isChecked) selectedPackages.add(app.packageName)
                                            else selectedPackages.remove(app.packageName)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Button(
                onClick = {
                    val chosen = apps.filter { it.packageName in selectedPackages }
                    onAddSelected(chosen)
                    onDismiss()
                },
                enabled = selectedPackages.isNotEmpty(),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp)
            ) {
                Text("Add ${selectedPackages.size} selected")
            }
        }
    }
}

private enum class ManualEntryTab(val label: String) {
    SESSION("Log session"),
    ADJUSTMENT("Historical total")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManualTimeEntrySheet(
    games: List<GameEntity>,
    initialGameId: Long?,
    defaultMode: ManualEntryDefaultMode,
    onCheckOverlaps: suspend (Long, Long, Long) -> List<PlaySessionEntity>,
    onSaveSession: (Long, Long, Long, Long, String?) -> Unit,
    onSaveAdjustment: (Long, AdjustmentScope, LocalDate?, LocalDate?, Long, String) -> Unit,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val ext = LocalPlayoraExtended.current

    var activeTab by remember { mutableStateOf(ManualEntryTab.SESSION) }
    var selectedGameId by remember(games, initialGameId) {
        mutableStateOf(initialGameId ?: games.firstOrNull { !it.isArchived }?.id ?: games.firstOrNull()?.id)
    }
    var selectedDate by remember { mutableStateOf(LocalDate.now()) }
    var showDatePicker by remember { mutableStateOf(false) }

    var useClockRange by remember { mutableStateOf(defaultMode == ManualEntryDefaultMode.START_AND_END) }
    var startHour by remember { mutableStateOf("19") }
    var startMinute by remember { mutableStateOf("00") }
    var endHour by remember { mutableStateOf("20") }
    var endMinute by remember { mutableStateOf("30") }

    var daysText by remember { mutableStateOf("0") }
    var hoursText by remember { mutableStateOf("1") }
    var minutesText by remember { mutableStateOf("0") }
    var note by remember { mutableStateOf("") }

    var adjScope by remember { mutableStateOf(AdjustmentScope.LIFETIME_BASELINE) }
    var validationError by remember { mutableStateOf<String?>(null) }
    var overlapWarningCount by remember { mutableStateOf(0) }
    var pendingSessionSave by remember { mutableStateOf<(() -> Unit)?>(null) }

    GlassBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Log Playtime", style = MaterialTheme.typography.titleLarge)

            if (games.isEmpty()) {
                Text(
                    "Add a game to your library first before logging playtime.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)) {
                    Text("Close")
                }
                return@GlassBottomSheet
            }

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                ManualEntryTab.entries.forEachIndexed { index, tab ->
                    SegmentedButton(
                        selected = activeTab == tab,
                        onClick = {
                            activeTab = tab
                            validationError = null
                        },
                        shape = SegmentedButtonDefaults.itemShape(index, ManualEntryTab.entries.size)
                    ) {
                        Text(tab.label)
                    }
                }
            }

            GamePickerDropdown(
                label = "Game",
                games = games,
                selectedId = selectedGameId,
                onSelect = { selectedGameId = it }
            )

            if (activeTab == ManualEntryTab.SESSION) {
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Date: ${TimeFormatter.formatFullDate(selectedDate)}")
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !useClockRange,
                        onClick = { useClockRange = false },
                        label = { Text("Enter duration") }
                    )
                    FilterChip(
                        selected = useClockRange,
                        onClick = { useClockRange = true },
                        label = { Text("Start & end time") }
                    )
                }

                if (!useClockRange) {
                    DhmDurationEditor(
                        daysText = daysText,
                        onDaysChange = { daysText = it; validationError = null },
                        hoursText = hoursText,
                        onHoursChange = { hoursText = it; validationError = null },
                        minutesText = minutesText,
                        onMinutesChange = { minutesText = it; validationError = null }
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = startHour,
                            onValueChange = { startHour = it.filter { ch -> ch.isDigit() }.take(2) },
                            label = { Text("Start HH") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = startMinute,
                            onValueChange = { startMinute = it.filter { ch -> ch.isDigit() }.take(2) },
                            label = { Text("Start MM") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = startHour,
                            onValueChange = { startHour = it.filter { ch -> ch.isDigit() }.take(2) },
                            label = { Text("Start HH") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = startMinute,
                            onValueChange = { startMinute = it.filter { ch -> ch.isDigit() }.take(2) },
                            label = { Text("Start MM") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = endHour,
                            onValueChange = { endHour = it.filter { ch -> ch.isDigit() }.take(2) },
                            label = { Text("End HH") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = endMinute,
                            onValueChange = { endMinute = it.filter { ch -> ch.isDigit() }.take(2) },
                            label = { Text("End MM") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Text(
                        "If end time is earlier than start time, Playora assumes it crossed midnight into the next day.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    "Changes both the selected date's totals and Lifetime total.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Text("Import scope", style = MaterialTheme.typography.titleSmall)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AdjustmentScope.entries.forEach { sc ->
                        FilterChip(
                            selected = adjScope == sc,
                            onClick = { adjScope = sc },
                            label = { Text(sc.label) }
                        )
                    }
                }

                if (adjScope != AdjustmentScope.LIFETIME_BASELINE) {
                    OutlinedButton(
                        onClick = { showDatePicker = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Reference date: ${TimeFormatter.formatFullDate(selectedDate)}")
                    }
                }

                DhmDurationEditor(
                    daysText = daysText,
                    onDaysChange = { daysText = it; validationError = null },
                    hoursText = hoursText,
                    onHoursChange = { hoursText = it; validationError = null },
                    minutesText = minutesText,
                    onMinutesChange = { minutesText = it; validationError = null }
                )

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Source / note (e.g. Steam total, PS5 profile)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                PlayoraCard(containerColor = ext.softLavender) {
                    Text(
                        text = when (adjScope) {
                            AdjustmentScope.LIFETIME_BASELINE ->
                                "Adds to Lifetime total only. Kept separate from daily/calendar charts. Avoid entering a baseline that already includes sessions you logged here."
                            AdjustmentScope.DATED ->
                                "Adds a dated adjustment to ${TimeFormatter.formatFullDate(selectedDate)}, updating daily, weekly, monthly, yearly, and lifetime totals."
                            else ->
                                "Stored as a period-only adjustment for the selected ${adjScope.label.lowercase()}. Shown separately on the calendar so daily totals are not fabricated."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            if (validationError != null) {
                Text(
                    text = validationError!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Button(
                onClick = {
                    val gId = selectedGameId ?: return@Button
                    val zone = ZoneId.systemDefault()
                    if (activeTab == ManualEntryTab.SESSION) {
                        val sH = startHour.toIntOrNull()?.coerceIn(0, 23) ?: 12
                        val sM = startMinute.toIntOrNull()?.coerceIn(0, 59) ?: 0
                        val startZdt = selectedDate.atTime(LocalTime.of(sH, sM)).atZone(zone)
                        val startMillis = startZdt.toInstant().toEpochMilli()

                        val (endMillis, durationSecs) = if (!useClockRange) {
                            val d = daysText.toLongOrNull() ?: 0L
                            val h = hoursText.toLongOrNull() ?: 0L
                            val m = minutesText.toLongOrNull() ?: 0L
                            val norm = runCatching { TimeFormatter.normalizeDhm(d, h, m) }.getOrNull()
                            if (norm == null || norm.totalSeconds <= 0L) {
                                validationError = "Please enter at least 1 minute."
                                return@Button
                            }
                            (startMillis + norm.totalSeconds * 1000L) to norm.totalSeconds
                        } else {
                            val eH = endHour.toIntOrNull()?.coerceIn(0, 23) ?: sH
                            val eM = endMinute.toIntOrNull()?.coerceIn(0, 59) ?: sM
                            var endZdt = selectedDate.atTime(LocalTime.of(eH, eM)).atZone(zone)
                            if (!endZdt.isAfter(startZdt)) {
                                endZdt = endZdt.plusDays(1)
                            }
                            val endMs = endZdt.toInstant().toEpochMilli()
                            val secs = ((endMs - startMillis) / 1000L)
                            if (secs <= 0L) {
                                validationError = "Duration must be greater than 0 minutes."
                                return@Button
                            }
                            endMs to secs
                        }

                        scope.launch {
                            val overlaps = onCheckOverlaps(gId, startMillis, endMillis)
                            if (overlaps.isNotEmpty()) {
                                overlapWarningCount = overlaps.size
                                pendingSessionSave = {
                                    onSaveSession(gId, startMillis, endMillis, durationSecs, note)
                                    onDismiss()
                                }
                            } else {
                                onSaveSession(gId, startMillis, endMillis, durationSecs, note)
                                onDismiss()
                            }
                        }
                    } else {
                        val d = daysText.toLongOrNull() ?: 0L
                        val h = hoursText.toLongOrNull() ?: 0L
                        val m = minutesText.toLongOrNull() ?: 0L
                        val norm = runCatching { TimeFormatter.normalizeDhm(d, h, m) }.getOrNull()
                        if (norm == null || norm.totalSeconds <= 0L) {
                            validationError = "Please enter at least 1 minute."
                            return@Button
                        }
                        val (pStart, pEnd) = when (adjScope) {
                            AdjustmentScope.LIFETIME_BASELINE -> null to null
                            AdjustmentScope.DATED -> selectedDate to selectedDate
                            AdjustmentScope.WEEK_PERIOD -> selectedDate.minusDays((selectedDate.dayOfWeek.value - 1).toLong()) to
                                selectedDate.minusDays((selectedDate.dayOfWeek.value - 1).toLong()).plusDays(6)
                            AdjustmentScope.MONTH_PERIOD -> selectedDate.withDayOfMonth(1) to
                                selectedDate.withDayOfMonth(selectedDate.lengthOfMonth())
                            AdjustmentScope.YEAR_PERIOD -> LocalDate.of(selectedDate.year, 1, 1) to
                                LocalDate.of(selectedDate.year, 12, 31)
                        }
                        onSaveAdjustment(gId, adjScope, pStart, pEnd, norm.totalSeconds, note)
                        onDismiss()
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp)
                    .testTag("save_manual_time_button")
            ) {
                Text(if (activeTab == ManualEntryTab.SESSION) "Save Session" else "Save Historical Entry")
            }
        }
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = selectedDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { ms ->
                        selectedDate = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate()
                    }
                    showDatePicker = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }

    if (pendingSessionSave != null) {
        AlertDialog(
            onDismissRequest = { pendingSessionSave = null },
            title = { Text("Overlapping session detected") },
            text = {
                Text("This session overlaps $overlapWarningCount existing session(s) for the same game. Saving both will count both durations. Save anyway?")
            },
            confirmButton = {
                TextButton(onClick = {
                    pendingSessionSave?.invoke()
                    pendingSessionSave = null
                }) { Text("Save anyway") }
            },
            dismissButton = {
                TextButton(onClick = { pendingSessionSave = null }) { Text("Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditOrCorrectSessionSheet(
    session: PlaySessionEntity,
    gameName: String,
    onSaveManualEdit: (PlaySessionEntity) -> Unit,
    onSaveAutomaticCorrection: (sessionId: Long, newStart: Long, newEnd: Long, newDur: Long, note: String?) -> Unit,
    onDismiss: () -> Unit
) {
    val initialDhm = remember(session) { TimeFormatter.toDhm(session.durationSeconds) }
    var daysText by remember(session) { mutableStateOf(initialDhm.days.toString()) }
    var hoursText by remember(session) { mutableStateOf(initialDhm.hours.toString()) }
    var minutesText by remember(session) { mutableStateOf(initialDhm.minutes.toString()) }
    var note by remember(session) { mutableStateOf(session.note ?: "") }
    var errorText by remember { mutableStateOf<String?>(null) }

    GlassBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (session.source == SessionSource.AUTOMATIC) "Correct Automatic Session" else "Edit Manual Session",
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                text = "$gameName · ${TimeFormatter.formatFullDate(TimeFormatter.epochMillisToLocalDate(session.startEpochMillis, session.timeZoneId))}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (session.source == SessionSource.AUTOMATIC) {
                PlayoraCard(containerColor = LocalPlayoraExtended.current.warningContainer) {
                    Text(
                        text = "Automatic records are preserved as UsageEvents logs. Saving changes converts this record's status to \"Corrected\" for transparency.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            DhmDurationEditor(
                daysText = daysText,
                onDaysChange = { daysText = it; errorText = null },
                hoursText = hoursText,
                onHoursChange = { hoursText = it; errorText = null },
                minutesText = minutesText,
                onMinutesChange = { minutesText = it; errorText = null }
            )

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Note") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            if (errorText != null) {
                Text(errorText!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }

            Button(
                onClick = {
                    val norm = runCatching {
                        TimeFormatter.normalizeDhm(
                            daysText.toLongOrNull() ?: 0L,
                            hoursText.toLongOrNull() ?: 0L,
                            minutesText.toLongOrNull() ?: 0L
                        )
                    }.getOrNull()
                    if (norm == null || norm.totalSeconds <= 0L) {
                        errorText = "Duration must be at least 1 minute."
                        return@Button
                    }
                    val newEnd = session.startEpochMillis + norm.totalSeconds * 1000L
                    if (session.source == SessionSource.AUTOMATIC) {
                        onSaveAutomaticCorrection(session.id, session.startEpochMillis, newEnd, norm.totalSeconds, note)
                    } else {
                        onSaveManualEdit(
                            session.copy(
                                endEpochMillis = newEnd,
                                durationSeconds = norm.totalSeconds,
                                note = note.trim().takeIf { it.isNotEmpty() }
                            )
                        )
                    }
                    onDismiss()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp)
            ) {
                Text(if (session.source == SessionSource.AUTOMATIC) "Save Correction" else "Save Changes")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrackingTroubleshootingSheet(
    diagnostics: TrackingDiagnostics,
    trackingPaused: Boolean,
    onTogglePaused: () -> Unit,
    onReconcileNow: () -> Unit,
    onOpenUsageAccessSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val ext = LocalPlayoraExtended.current

    GlassBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Automatic Tracking & Troubleshooting", style = MaterialTheme.typography.titleLarge)

            PlayoraCard(
                containerColor = if (diagnostics.permissionState == TrackingPermissionState.GRANTED) {
                    ext.successContainer
                } else {
                    ext.warningContainer
                }
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (diagnostics.permissionState == TrackingPermissionState.GRANTED) {
                            Icons.Rounded.CheckCircle
                        } else {
                            Icons.Rounded.WarningAmber
                        },
                        contentDescription = null,
                        tint = if (diagnostics.permissionState == TrackingPermissionState.GRANTED) ext.success else ext.warning
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Status: ${diagnostics.engineStatus.label}", style = MaterialTheme.typography.titleSmall)
                        Text(diagnostics.statusDetail, style = MaterialTheme.typography.bodySmall)
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onOpenUsageAccessSettings, modifier = Modifier.weight(1f)) {
                        Text(
                            if (diagnostics.permissionState == TrackingPermissionState.GRANTED) "Review Usage Access"
                            else "Grant Usage Access"
                        )
                    }
                    OutlinedButton(onClick = onReconcileNow) {
                        Text("Check now")
                    }
                }
            }

            PlayoraCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Pause automatic tracking", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Pauses UsageEvents checks while keeping manual logging active.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = trackingPaused, onCheckedChange = { onTogglePaused() })
                }
                Spacer(Modifier.height(8.dp))
                HorizontalDivider(color = ext.divider)
                Spacer(Modifier.height(8.dp))
                val lastCheckText = if (diagnostics.lastSuccessfulCheckMillis > 0L) {
                    val d = TimeFormatter.epochMillisToLocalDate(diagnostics.lastSuccessfulCheckMillis)
                    val t = TimeFormatter.formatClock(diagnostics.lastSuccessfulCheckMillis)
                    "${TimeFormatter.formatShortDate(d)} at $t"
                } else {
                    "Not run yet"
                }
                Text("Last reconciliation: $lastCheckText", style = MaterialTheme.typography.bodySmall)
                Text("Selected auto-tracked packages: ${diagnostics.trackedPackageGamesCount}", style = MaterialTheme.typography.bodySmall)
                Text(
                    "Battery optimization exempt: ${if (diagnostics.isBatteryOptimizationIgnored) "Yes" else "Standard (system-managed)"}",
                    style = MaterialTheme.typography.bodySmall
                )
                if (!diagnostics.isBatteryOptimizationIgnored) {
                    Spacer(Modifier.height(6.dp))
                    TextButton(
                        onClick = {
                            val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            runCatching { context.startActivity(intent) }
                        }
                    ) {
                        Text("Open Android battery settings")
                    }
                }
            }

            PlayoraCard(containerColor = MaterialTheme.colorScheme.surfaceVariant) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text("How Playora protects your privacy & limits", style = MaterialTheme.typography.titleSmall)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "• Playora only reads UsageEvents for packages you explicitly add and toggle on.\n" +
                        "• Screen-off, lock-screen, and home-screen transitions end active sessions automatically.\n" +
                        "• Android UsageEvents are retained by the OS for a limited window and depend on OEM battery rules—sessions with inferred boundaries are marked Estimated so you can review or correct them.\n" +
                        "• Emulator apps only report host app time to Android, not individual ROMs running inside.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomDateRangeDialog(
    initialStart: LocalDate,
    initialEnd: LocalDate,
    onApply: (LocalDate, LocalDate) -> Unit,
    onDismiss: () -> Unit
) {
    var start by remember { mutableStateOf(initialStart) }
    var end by remember { mutableStateOf(initialEnd) }
    var pickingStart by remember { mutableStateOf<Boolean?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Custom Date Range") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = { pickingStart = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("Start: ${TimeFormatter.formatFullDate(start)}")
                }
                OutlinedButton(onClick = { pickingStart = false }, modifier = Modifier.fillMaxWidth()) {
                    Text("End: ${TimeFormatter.formatFullDate(end)}")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val s = if (start.isAfter(end)) end else start
                val e = if (end.isBefore(start)) start else end
                onApply(s, e)
            }) { Text("Apply") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )

    if (pickingStart != null) {
        val initial = if (pickingStart == true) start else end
        val state = rememberDatePickerState(
            initialSelectedDateMillis = initial.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { pickingStart = null },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { ms ->
                        val picked = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate()
                        if (pickingStart == true) start = picked else end = picked
                    }
                    pickingStart = null
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { pickingStart = null }) { Text("Cancel") }
            }
        ) { DatePicker(state = state) }
    }
}

@Composable
fun BackupImportPreviewDialog(
    preview: BackupImportPreview,
    onMerge: () -> Unit,
    onReplaceAll: () -> Unit,
    onDismiss: () -> Unit
) {
    var confirmReplace by remember { mutableStateOf(false) }

    GlassDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (confirmReplace) "Replace all existing data?" else "Restore Preview") },
        text = {
            if (!confirmReplace) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Backup schema v${preview.schemaVersion}")
                    Text("• Games: ${preview.gamesCount} (${preview.possibleDuplicateGames} already in library)")
                    Text("• Sessions: ${preview.sessionsCount} (${preview.possibleDuplicateSessions} possible duplicates)")
                    Text("• Adjustments: ${preview.adjustmentsCount}")
                    if (preview.schemaVersion >= 2) {
                        Text("• Collection metadata: ${preview.metadataCount} · Checklists: ${preview.progressItemsCount}")
                        Text(
                            if (preview.includesJournal) {
                                "• Journal entries: ${preview.journalEntriesCount}"
                            } else {
                                "• Journal entries: excluded from this backup"
                            }
                        )
                        Text("• Goals: ${preview.goalsCount} · Comparison presets: ${preview.presetsCount}")
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Merge keeps your current data and skips matching duplicates. Replace overwrites your local database with this file.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                Text("This will replace all existing games, sessions, adjustments, metadata, checklists, journal entries, and goals on this device with the backup contents. This cannot be undone.")
            }
        },
        confirmButton = {
            if (!confirmReplace) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { confirmReplace = true }) {
                        Text("Replace all", color = MaterialTheme.colorScheme.error)
                    }
                    Button(onClick = onMerge) {
                        Text("Merge")
                    }
                }
            } else {
                Button(onClick = onReplaceAll) {
                    Text("Confirm Replace")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
