package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.PlayoraApplication
import com.example.data.backup.BackupExportManager
import com.example.data.backup.BackupImportPreview
import com.example.data.local.AdjustmentScope
import com.example.data.local.CollectionStatus
import com.example.data.local.ComparisonPresetEntity
import com.example.data.local.GameCollectionMetadataEntity
import com.example.data.local.GameEntity
import com.example.data.local.GameGoalEntity
import com.example.data.local.GameProgressItemEntity
import com.example.data.local.GoalStatus
import com.example.data.local.JournalEntryEntity
import com.example.data.local.LocalAttachmentStorage
import com.example.data.local.PlaySessionEntity
import com.example.data.local.ProgressItemType
import com.example.data.local.TimeAdjustmentEntity
import com.example.data.local.TrackingCheckpointEntity
import com.example.data.prefs.DashboardCardConfig
import com.example.data.prefs.ManualEntryDefaultMode
import com.example.data.prefs.UserPreferences
import com.example.data.prefs.WeekStartOption
import com.example.domain.time.DateRangeBounds
import com.example.domain.time.DayActivity
import com.example.domain.time.GameAggregateSummary
import com.example.domain.time.GlobalAggregateSummary
import com.example.domain.time.MilestoneItem
import com.example.domain.time.TimeAccountingEngine
import com.example.tracking.InstalledAppInfo
import com.example.tracking.InstalledAppsScanner
import com.example.tracking.TrackingDiagnostics
import com.example.tracking.TrackingEngineStatus
import com.example.tracking.TrackingPermissionState
import com.example.ui.theme.AccentPalette
import com.example.ui.theme.ThemeVariant
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed class PlayoraUiMessage {
    data class Info(val message: String) : PlayoraUiMessage()
    data class UndoSessionDelete(val message: String, val deletedSession: PlaySessionEntity) : PlayoraUiMessage()
    data class UndoAdjustmentDelete(val message: String, val deletedAdjustment: TimeAdjustmentEntity) : PlayoraUiMessage()
}

data class PlayoraMainState(
    val isLoading: Boolean = true,
    val today: LocalDate = LocalDate.now(),
    val preferences: UserPreferences = UserPreferences(),
    val games: List<GameEntity> = emptyList(),
    val sessions: List<PlaySessionEntity> = emptyList(),
    val adjustments: List<TimeAdjustmentEntity> = emptyList(),
    val checkpoint: TrackingCheckpointEntity? = null,
    val metadataMap: Map<Long, GameCollectionMetadataEntity> = emptyMap(),
    val progressItemsByGame: Map<Long, List<GameProgressItemEntity>> = emptyMap(),
    val journalEntries: List<JournalEntryEntity> = emptyList(),
    val goals: List<GameGoalEntity> = emptyList(),
    val evaluatedGoals: List<TimeAccountingEngine.EvaluatedGoal> = emptyList(),
    val comparisonPresets: List<ComparisonPresetEntity> = emptyList(),
    val collectionOverview: TimeAccountingEngine.CollectionOverviewSummary =
        TimeAccountingEngine.CollectionOverviewSummary(emptyMap(), emptyMap(), 0, 0, 0, 0),
    val globalSummary: GlobalAggregateSummary = TimeAccountingEngine.summarizeGlobal(
        emptyList(), emptyList(), emptyList(), LocalDate.now(), WeekStartOption.SYSTEM
    ),
    val gameSummaries: List<GameAggregateSummary> = emptyList(),
    val dailyMap: Map<LocalDate, DayActivity> = emptyMap(),
    val milestones: List<MilestoneItem> = emptyList(),
    val hasDemoData: Boolean = false
)

private data class CoreTrackingTuple(
    val games: List<GameEntity>,
    val sessions: List<PlaySessionEntity>,
    val adjustments: List<TimeAdjustmentEntity>,
    val checkpoint: TrackingCheckpointEntity?,
    val prefs: UserPreferences
)

private data class CompanionDataTuple(
    val metadata: List<GameCollectionMetadataEntity>,
    val progressItems: List<GameProgressItemEntity>,
    val journals: List<JournalEntryEntity>,
    val goals: List<GameGoalEntity>,
    val presets: List<ComparisonPresetEntity>
)

class PlayoraViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as PlayoraApplication
    private val repository = app.repository
    private val prefsRepo = app.preferencesRepository
    private val trackingEngine = app.trackingEngine

    private val _todayFlow = MutableStateFlow(LocalDate.now())

    private val _diagnostics = MutableStateFlow(
        TrackingDiagnostics(
            permissionState = TrackingPermissionState.DENIED,
            engineStatus = TrackingEngineStatus.PERMISSION_NEEDED,
            trackedPackageGamesCount = 0,
            lastSuccessfulCheckMillis = 0L,
            activeGameName = null,
            isBatteryOptimizationIgnored = false,
            statusDetail = "Checking tracking state…"
        )
    )
    val diagnostics: StateFlow<TrackingDiagnostics> = _diagnostics.asStateFlow()

    private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppInfo>> = _installedApps.asStateFlow()

    private val _isScanningApps = MutableStateFlow(false)
    val isScanningApps: StateFlow<Boolean> = _isScanningApps.asStateFlow()

    private val _importPreview = MutableStateFlow<BackupImportPreview?>(null)
    val importPreview: StateFlow<BackupImportPreview?> = _importPreview.asStateFlow()

    private val _messages = MutableSharedFlow<PlayoraUiMessage>(extraBufferCapacity = 8)
    val messages: SharedFlow<PlayoraUiMessage> = _messages.asSharedFlow()

    private val coreFlow = combine(
        repository.gamesFlow,
        repository.sessionsFlow,
        repository.adjustmentsFlow,
        repository.checkpointFlow,
        prefsRepo.preferencesFlow
    ) { games, sessions, adjustments, checkpoint, prefs ->
        CoreTrackingTuple(games, sessions, adjustments, checkpoint, prefs)
    }

    private val companionFlow = combine(
        repository.metadataFlow,
        repository.progressItemsFlow,
        repository.journalEntriesFlow,
        repository.goalsFlow,
        repository.comparisonPresetsFlow
    ) { metadata, progressItems, journals, goals, presets ->
        CompanionDataTuple(metadata, progressItems, journals, goals, presets)
    }

    val mainState: StateFlow<PlayoraMainState> = combine(
        coreFlow,
        companionFlow,
        _todayFlow
    ) { core, companion, today ->
        val gameSummaries = core.games.map { game ->
            TimeAccountingEngine.summarizeGame(
                game = game,
                sessions = core.sessions,
                adjustments = core.adjustments,
                today = today,
                weekStart = core.prefs.weekStart,
                range = DateRangeBounds(null, null, "All time")
            )
        }
        val global = TimeAccountingEngine.summarizeGlobal(
            games = core.games,
            sessions = core.sessions,
            adjustments = core.adjustments,
            today = today,
            weekStart = core.prefs.weekStart
        )
        val dailyMap = TimeAccountingEngine.buildDailyMap(core.sessions, core.adjustments)
        val milestones = TimeAccountingEngine.computeMilestones(global, gameSummaries)
        val metaMap = companion.metadata.associateBy { it.gameId }
        val progressByGame = companion.progressItems.groupBy { it.gameId }
        val collectionOverview = TimeAccountingEngine.computeCollectionOverview(gameSummaries, metaMap)
        val evaluatedGoals = companion.goals.map { goal ->
            TimeAccountingEngine.evaluateGoal(
                goal = goal,
                games = core.games,
                metadataMap = metaMap,
                progressItems = companion.progressItems,
                journalEntries = companion.journals,
                gameSummaries = gameSummaries
            )
        }

        PlayoraMainState(
            isLoading = false,
            today = today,
            preferences = core.prefs,
            games = core.games,
            sessions = core.sessions,
            adjustments = core.adjustments,
            checkpoint = core.checkpoint,
            metadataMap = metaMap,
            progressItemsByGame = progressByGame,
            journalEntries = companion.journals,
            goals = companion.goals,
            evaluatedGoals = evaluatedGoals,
            comparisonPresets = companion.presets,
            collectionOverview = collectionOverview,
            globalSummary = global,
            gameSummaries = gameSummaries,
            dailyMap = dailyMap,
            milestones = milestones,
            hasDemoData = core.games.any { it.isDemo }
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = PlayoraMainState()
    )

    init {
        refreshTrackingAndInstalled()
    }

    fun refreshTrackingAndInstalled() {
        val currentDay = LocalDate.now()
        if (_todayFlow.value != currentDay) {
            _todayFlow.value = currentDay
        }
        viewModelScope.launch(Dispatchers.IO) {
            val prefs = prefsRepo.preferencesFlow.first()
            val installedPkgs = InstalledAppsScanner.getInstalledPackageSet(app)
            repository.syncInstalledStatus(installedPkgs)
            val diag = trackingEngine.reconcileNow(prefs.trackingPaused)
            _diagnostics.value = diag
            app.refreshWidgets()
        }
    }

    fun checkDiagnosticsOnly() {
        viewModelScope.launch(Dispatchers.IO) {
            val prefs = prefsRepo.preferencesFlow.first()
            _diagnostics.value = trackingEngine.getDiagnostics(prefs.trackingPaused)
        }
    }

    fun scanInstalledApps() {
        if (_isScanningApps.value) return
        viewModelScope.launch {
            _isScanningApps.value = true
            val scanned = withContext(Dispatchers.IO) {
                InstalledAppsScanner.scanLaunchableApps(app)
            }
            _installedApps.value = scanned
            _isScanningApps.value = false
        }
    }

    suspend fun copyPickedImageToAppStorage(uri: Uri, subfolder: String): String? =
        withContext(Dispatchers.IO) {
            val res = LocalAttachmentStorage.copyPickedImageToAppStorage(app, uri, subfolder)
            if (res.isFailure) {
                _messages.tryEmit(
                    PlayoraUiMessage.Info(
                        res.exceptionOrNull()?.message ?: "Could not copy selected image locally."
                    )
                )
            }
            res.getOrNull()
        }

    fun addManualGame(
        name: String,
        packageName: String?,
        category: String,
        platform: String,
        coverUri: String?,
        notes: String,
        isInstalled: Boolean,
        trackingEnabled: Boolean,
        initialStatus: CollectionStatus = CollectionStatus.BACKLOG,
        developer: String = "",
        publisher: String = "",
        releaseYear: Int? = null,
        description: String = "",
        personalRating: Float? = null,
        tagsCsv: String = ""
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val existing = packageName?.takeIf { it.isNotBlank() }?.let { repository.findGameByPackage(it) }
            if (existing != null) {
                _messages.tryEmit(PlayoraUiMessage.Info("\"${existing.name}\" is already linked to this package."))
                return@launch
            }
            repository.addGame(
                name = name,
                packageName = packageName,
                category = category,
                platform = platform,
                coverUri = coverUri,
                notes = notes,
                isInstalled = isInstalled,
                trackingEnabled = trackingEnabled,
                initialStatus = initialStatus,
                developer = developer,
                publisher = publisher,
                releaseYear = releaseYear,
                description = description,
                personalRating = personalRating,
                tagsCsv = tagsCsv
            )
            _messages.tryEmit(PlayoraUiMessage.Info("Added \"$name\" to your Playora library."))
            checkDiagnosticsOnly()
            app.refreshWidgets()
        }
    }

    fun addSelectedInstalledApps(selectedApps: List<InstalledAppInfo>) {
        if (selectedApps.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            var addedCount = 0
            var skippedCount = 0
            for (item in selectedApps) {
                val existing = repository.findGameByPackage(item.packageName)
                if (existing != null) {
                    skippedCount++
                    continue
                }
                repository.addGame(
                    name = item.appName,
                    packageName = item.packageName,
                    category = if (item.isSuggestedGame) "Action" else "Other",
                    platform = "Android",
                    coverUri = null,
                    notes = "",
                    isInstalled = true,
                    trackingEnabled = true
                )
                addedCount++
            }
            val msg = buildString {
                append("Added $addedCount game(s) to library.")
                if (skippedCount > 0) append(" Skipped $skippedCount already added.")
            }
            _messages.tryEmit(PlayoraUiMessage.Info(msg))
            refreshTrackingAndInstalled()
        }
    }

    fun updateGame(game: GameEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.updateGame(game)
            cleanupOrphanMedia()
            _messages.tryEmit(PlayoraUiMessage.Info("Saved changes to \"${game.name}\"."))
            checkDiagnosticsOnly()
            app.refreshWidgets()
        }
    }

    fun upsertCollectionMetadata(metadata: GameCollectionMetadataEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.upsertCollectionMetadata(metadata)
            app.refreshWidgets()
        }
    }

    fun toggleFavourite(gameId: Long, current: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.setFavourite(gameId, !current)
            app.refreshWidgets()
        }
    }

    fun setArchived(gameId: Long, archived: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.setArchived(gameId, archived)
            _messages.tryEmit(
                PlayoraUiMessage.Info(
                    if (archived) "Game archived. Recorded history is safely preserved."
                    else "Game restored to your active library."
                )
            )
            checkDiagnosticsOnly()
            app.refreshWidgets()
        }
    }

    fun setGameTrackingEnabled(gameId: Long, enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.setTrackingEnabled(gameId, enabled)
            checkDiagnosticsOnly()
        }
    }

    fun deleteGamePermanently(game: GameEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteGamePermanently(game.id)
            cleanupOrphanMedia()
            _messages.tryEmit(PlayoraUiMessage.Info("Removed \"${game.name}\" and its records."))
            checkDiagnosticsOnly()
            app.refreshWidgets()
        }
    }

    private suspend fun cleanupOrphanMedia() {
        val games = repository.getAllGamesOnce()
        val journals = repository.getAllJournalEntriesOnce()
        val referenced = buildSet {
            games.mapNotNullTo(this) { it.coverUri }
            journals.mapNotNullTo(this) { it.localAttachmentPath }
        }
        LocalAttachmentStorage.cleanupUnreferencedFiles(app, referenced)
    }

    // Checklist items
    fun addProgressItem(gameId: Long, title: String, itemType: ProgressItemType) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.addProgressItem(gameId, title, itemType)
        }
    }

    fun toggleProgressItem(item: GameProgressItemEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.toggleProgressItem(item)
        }
    }

    fun deleteProgressItem(itemId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteProgressItem(itemId)
        }
    }

    // Journal
    fun upsertJournalEntry(entry: JournalEntryEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.upsertJournalEntry(entry)
            prefsRepo.clearJournalDraft()
            cleanupOrphanMedia()
            _messages.tryEmit(PlayoraUiMessage.Info("Journal entry saved."))
        }
    }

    fun toggleJournalPinned(entry: JournalEntryEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.toggleJournalPinned(entry)
        }
    }

    fun deleteJournalEntry(entryId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteJournalEntry(entryId)
            cleanupOrphanMedia()
            _messages.tryEmit(PlayoraUiMessage.Info("Journal entry deleted."))
        }
    }

    fun saveJournalDraft(title: String, body: String, gameId: Long?) {
        viewModelScope.launch(Dispatchers.IO) {
            prefsRepo.saveJournalDraft(title, body, gameId)
        }
    }

    fun clearJournalDraft() {
        viewModelScope.launch(Dispatchers.IO) {
            prefsRepo.clearJournalDraft()
        }
    }

    fun exportJournalText(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val entries = repository.getAllJournalEntriesOnce()
            val games = repository.getAllGamesOnce()
            val text = BackupExportManager.buildJournalTextExport(entries, games)
            BackupExportManager.writeTextToUri(app, uri, text)
                .onSuccess {
                    _messages.tryEmit(PlayoraUiMessage.Info("Exported ${entries.size} journal entries to text."))
                }
                .onFailure { err ->
                    _messages.tryEmit(PlayoraUiMessage.Info("Journal export failed: ${err.message}"))
                }
        }
    }

    fun exportJournalCsv(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val entries = repository.getAllJournalEntriesOnce()
            val games = repository.getAllGamesOnce()
            val csv = BackupExportManager.buildJournalCsvExport(entries, games)
            BackupExportManager.writeTextToUri(app, uri, csv)
                .onSuccess {
                    _messages.tryEmit(PlayoraUiMessage.Info("Exported ${entries.size} journal entries to CSV."))
                }
                .onFailure { err ->
                    _messages.tryEmit(PlayoraUiMessage.Info("Journal CSV export failed: ${err.message}"))
                }
        }
    }

    // Goals
    fun upsertGoal(goal: GameGoalEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.upsertGoal(goal)
            _messages.tryEmit(PlayoraUiMessage.Info("Goal saved."))
        }
    }

    fun setGoalStatus(goal: GameGoalEntity, status: GoalStatus) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.setGoalStatus(goal, status)
        }
    }

    fun incrementGoalManual(goal: GameGoalEntity, delta: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.incrementGoalManualValue(goal, delta)
        }
    }

    fun deleteGoal(goalId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteGoal(goalId)
            _messages.tryEmit(PlayoraUiMessage.Info("Goal deleted."))
        }
    }

    // Comparison Presets
    fun saveComparisonPreset(preset: ComparisonPresetEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.saveComparisonPreset(preset)
            _messages.tryEmit(PlayoraUiMessage.Info("Saved comparison preset \"${preset.name}\"."))
        }
    }

    fun deleteComparisonPreset(presetId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteComparisonPreset(presetId)
        }
    }

    // Sessions & Adjustments
    suspend fun checkOverlappingSessions(
        gameId: Long,
        startEpochMillis: Long,
        endEpochMillis: Long,
        excludeSessionId: Long? = null
    ): List<PlaySessionEntity> = withContext(Dispatchers.IO) {
        repository.findOverlappingSessions(gameId, startEpochMillis, endEpochMillis, excludeSessionId)
    }

    fun addManualSession(
        gameId: Long,
        startEpochMillis: Long,
        endEpochMillis: Long,
        durationSeconds: Long,
        note: String?
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.addManualSession(
                gameId = gameId,
                startEpochMillis = startEpochMillis,
                endEpochMillis = endEpochMillis,
                durationSeconds = durationSeconds,
                note = note
            )
            _messages.tryEmit(PlayoraUiMessage.Info("Manual session saved."))
            app.refreshWidgets()
        }
    }

    fun updateManualSession(session: PlaySessionEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.updateSession(session)
            _messages.tryEmit(PlayoraUiMessage.Info("Session updated."))
            app.refreshWidgets()
        }
    }

    fun correctAutomaticSession(
        sessionId: Long,
        newStartEpochMillis: Long,
        newEndEpochMillis: Long,
        newDurationSeconds: Long,
        newNote: String?
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.correctSession(sessionId, newStartEpochMillis, newEndEpochMillis, newDurationSeconds, newNote)
            _messages.tryEmit(PlayoraUiMessage.Info("Automatic session corrected and marked as user-verified."))
            app.refreshWidgets()
        }
    }

    fun deleteSessionWithUndo(sessionId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            val deleted = repository.deleteSession(sessionId) ?: return@launch
            _messages.tryEmit(PlayoraUiMessage.UndoSessionDelete("Session deleted.", deleted))
            app.refreshWidgets()
        }
    }

    fun undoDeleteSession(session: PlaySessionEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.restoreSession(session)
            _messages.tryEmit(PlayoraUiMessage.Info("Session restored."))
            app.refreshWidgets()
        }
    }

    fun addTimeAdjustment(
        gameId: Long,
        scope: AdjustmentScope,
        periodStart: LocalDate?,
        periodEnd: LocalDate?,
        durationSeconds: Long,
        note: String
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.addTimeAdjustment(gameId, scope, periodStart, periodEnd, durationSeconds, note)
            _messages.tryEmit(PlayoraUiMessage.Info("Historical time entry saved."))
            app.refreshWidgets()
        }
    }

    fun updateTimeAdjustment(adjustment: TimeAdjustmentEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.updateTimeAdjustment(adjustment)
            _messages.tryEmit(PlayoraUiMessage.Info("Time adjustment updated."))
            app.refreshWidgets()
        }
    }

    fun deleteAdjustmentWithUndo(adjustmentId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            val deleted = repository.deleteTimeAdjustment(adjustmentId) ?: return@launch
            _messages.tryEmit(PlayoraUiMessage.UndoAdjustmentDelete("Time entry deleted.", deleted))
            app.refreshWidgets()
        }
    }

    fun undoDeleteAdjustment(adjustment: TimeAdjustmentEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.restoreTimeAdjustment(adjustment)
            _messages.tryEmit(PlayoraUiMessage.Info("Time entry restored."))
            app.refreshWidgets()
        }
    }

    // Preferences & Tracking Controls
    fun toggleTrackingPaused() {
        viewModelScope.launch(Dispatchers.IO) {
            val current = prefsRepo.preferencesFlow.first().trackingPaused
            prefsRepo.setTrackingPaused(!current)
            val diag = trackingEngine.reconcileNow(!current)
            _diagnostics.value = diag
            _messages.tryEmit(
                PlayoraUiMessage.Info(
                    if (!current) "Automatic tracking paused." else "Automatic tracking resumed."
                )
            )
        }
    }

    fun dismissOnboarding() {
        viewModelScope.launch(Dispatchers.IO) { prefsRepo.setOnboardingDismissed(true) }
    }

    fun setThemeVariant(variant: ThemeVariant) {
        viewModelScope.launch(Dispatchers.IO) { prefsRepo.setThemeVariant(variant) }
    }

    fun setAccentPalette(palette: AccentPalette) {
        viewModelScope.launch(Dispatchers.IO) { prefsRepo.setAccentPalette(palette) }
    }

    fun setWeekStart(option: WeekStartOption) {
        viewModelScope.launch(Dispatchers.IO) { prefsRepo.setWeekStart(option) }
    }

    fun setAchievementsEnabled(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) { prefsRepo.setAchievementsEnabled(enabled) }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) { prefsRepo.setHapticsEnabled(enabled) }
    }

    fun setReducedMotion(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) { prefsRepo.setReducedMotion(enabled) }
    }

    fun setOpaqueGlassFallback(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) { prefsRepo.setOpaqueGlassFallback(enabled) }
    }

    fun setWrappedIncludeJournal(include: Boolean) {
        viewModelScope.launch(Dispatchers.IO) { prefsRepo.setWrappedIncludeJournal(include) }
    }

    fun setWrappedSelectedYear(year: Int) {
        viewModelScope.launch(Dispatchers.IO) { prefsRepo.setWrappedSelectedYear(year) }
    }

    fun setBackupReminderDays(days: Int) {
        viewModelScope.launch(Dispatchers.IO) { prefsRepo.setBackupReminderDays(days) }
    }

    fun setManualDefaultMode(mode: ManualEntryDefaultMode) {
        viewModelScope.launch(Dispatchers.IO) { prefsRepo.setManualDefaultMode(mode) }
    }

    fun saveDashboardCards(cards: List<DashboardCardConfig>) {
        viewModelScope.launch(Dispatchers.IO) { prefsRepo.saveDashboardCards(cards) }
    }

    // Offline Export & Import
    fun exportJsonBackup(uri: Uri, includeJournal: Boolean = true) {
        viewModelScope.launch(Dispatchers.IO) {
            val games = repository.getAllGamesOnce()
            val sessions = repository.getAllSessionsOnce()
            val adjustments = repository.getAllAdjustmentsOnce()
            val metadata = repository.getAllMetadataOnce()
            val progressItems = repository.getAllProgressItemsOnce()
            val journals = if (includeJournal) repository.getAllJournalEntriesOnce() else emptyList()
            val goals = repository.getAllGoalsOnce()
            val presets = repository.getAllComparisonPresetsOnce()
            val widgets = repository.getAllWidgetConfigsOnce()

            val json = BackupExportManager.buildJsonBackup(
                games = games,
                sessions = sessions,
                adjustments = adjustments,
                metadata = metadata,
                progressItems = progressItems,
                journalEntries = journals,
                goals = goals,
                comparisonPresets = presets,
                widgetConfigs = widgets,
                includeJournal = includeJournal,
                context = app
            )
            BackupExportManager.writeTextToUri(app, uri, json)
                .onSuccess {
                    prefsRepo.recordBackupTimestamp(System.currentTimeMillis())
                    _messages.tryEmit(
                        PlayoraUiMessage.Info(
                            "Playora v2 backup exported (${games.size} games, ${sessions.size} sessions)."
                        )
                    )
                }
                .onFailure { err ->
                    _messages.tryEmit(PlayoraUiMessage.Info("Export failed: ${err.message ?: "Could not write file."}"))
                }
        }
    }

    fun exportCsv(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val games = repository.getAllGamesOnce()
            val sessions = repository.getAllSessionsOnce()
            val adjustments = repository.getAllAdjustmentsOnce()
            val metadata = repository.getAllMetadataOnce()
            val csv = BackupExportManager.buildCsvExport(games, sessions, adjustments, metadata)
            BackupExportManager.writeTextToUri(app, uri, csv)
                .onSuccess {
                    _messages.tryEmit(PlayoraUiMessage.Info("CSV exported successfully."))
                }
                .onFailure { err ->
                    _messages.tryEmit(PlayoraUiMessage.Info("CSV export failed: ${err.message ?: "Could not write file."}"))
                }
        }
    }

    fun previewImportJson(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val textRes = BackupExportManager.readTextFromUri(app, uri)
            if (textRes.isFailure) {
                _messages.tryEmit(PlayoraUiMessage.Info("Could not read file: ${textRes.exceptionOrNull()?.message}"))
                return@launch
            }
            val existingGames = repository.getAllGamesOnce()
            val existingSessions = repository.getAllSessionsOnce()
            val parsed = BackupExportManager.parseAndValidateJson(
                rawJson = textRes.getOrThrow(),
                existingGames = existingGames,
                existingSessions = existingSessions,
                context = app
            )
            parsed
                .onSuccess { preview -> _importPreview.value = preview }
                .onFailure { err ->
                    _messages.tryEmit(PlayoraUiMessage.Info("Invalid backup file: ${err.message ?: "Unsupported format."}"))
                }
        }
    }

    fun clearImportPreview() {
        _importPreview.value = null
    }

    fun confirmImport(replaceExisting: Boolean) {
        val preview = _importPreview.value ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val result = BackupExportManager.applyImport(repository, preview, replaceExisting)
            _importPreview.value = null
            result
                .onSuccess { msg ->
                    _messages.tryEmit(PlayoraUiMessage.Info(msg))
                    refreshTrackingAndInstalled()
                }
                .onFailure { err ->
                    _messages.tryEmit(PlayoraUiMessage.Info("Restore failed: ${err.message}"))
                }
        }
    }

    fun resetAllData() {
        viewModelScope.launch(Dispatchers.IO) {
            repository.resetAllData()
            prefsRepo.resetAllPreferences()
            cleanupOrphanMedia()
            _messages.tryEmit(PlayoraUiMessage.Info("All Playora data has been cleared from this device."))
            checkDiagnosticsOnly()
            app.refreshWidgets()
        }
    }

    fun loadDemoData() {
        viewModelScope.launch(Dispatchers.IO) {
            repository.insertDemoData()
            _messages.tryEmit(PlayoraUiMessage.Info("Sample preview data loaded (clearly marked Demo)."))
            app.refreshWidgets()
        }
    }

    fun removeDemoData() {
        viewModelScope.launch(Dispatchers.IO) {
            repository.removeDemoData()
            _messages.tryEmit(PlayoraUiMessage.Info("Sample demo games removed."))
            app.refreshWidgets()
        }
    }
}
