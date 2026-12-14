package com.example.ui

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.PlayoraApplication
import com.example.data.local.GameEntity
import com.example.data.local.PlaySessionEntity
import com.example.ui.components.GlassNavigationBar
import com.example.ui.screens.AddOrEditGameSheet
import com.example.ui.screens.BackupImportPreviewDialog
import com.example.ui.screens.ComparisonLabScreen
import com.example.ui.screens.EditOrCorrectSessionSheet
import com.example.ui.screens.GameProfileScreen
import com.example.ui.screens.GamesScreen
import com.example.ui.screens.GoalsScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.JournalScreen
import com.example.ui.screens.ManualTimeEntrySheet
import com.example.ui.screens.ScanInstalledAppsSheet
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StatsScreen
import com.example.ui.screens.TrackingTroubleshootingSheet
import com.example.ui.screens.WrappedScreen
import com.example.ui.theme.PlayoraTheme
import java.time.LocalDate

object PlayoraRoutes {
    const val HOME = "home"
    const val GAMES = "games"
    const val STATS = "stats"
    const val HISTORY = "history"
    const val SETTINGS = "settings"
    const val GAME_PROFILE = "game_profile"
    const val GAME_PROFILE_PATTERN = "game_profile/{gameId}"
    const val JOURNAL = "journal"
    const val JOURNAL_PATTERN = "journal?gameId={gameId}"
    const val GOALS = "goals"
    const val COMPARISON = "comparison"
    const val WRAPPED = "wrapped"

    fun gameProfile(gameId: Long) = "$GAME_PROFILE/$gameId"
    fun journal(gameId: Long? = null) = if (gameId != null) "$JOURNAL?gameId=$gameId" else JOURNAL
}

private enum class BottomTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME(PlayoraRoutes.HOME, "Home", Icons.Rounded.Home, Icons.Outlined.Home),
    GAMES(PlayoraRoutes.GAMES, "Games", Icons.Rounded.SportsEsports, Icons.Outlined.SportsEsports),
    STATS(PlayoraRoutes.STATS, "Stats", Icons.Rounded.BarChart, Icons.Outlined.BarChart),
    HISTORY(PlayoraRoutes.HISTORY, "History", Icons.Rounded.History, Icons.Outlined.History),
    SETTINGS(PlayoraRoutes.SETTINGS, "Settings", Icons.Rounded.Settings, Icons.Outlined.Settings)
}

@Composable
fun PlayoraApp(
    viewModel: PlayoraViewModel,
    initialTabRoute: String? = null,
    initialGameId: Long? = null
) {
    val context = LocalContext.current
    val app = context.applicationContext as PlayoraApplication
    val haptics = LocalHapticFeedback.current

    val state by viewModel.mainState.collectAsStateWithLifecycle()
    val diagnostics by viewModel.diagnostics.collectAsStateWithLifecycle()
    val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()
    val isScanningApps by viewModel.isScanningApps.collectAsStateWithLifecycle()
    val importPreview by viewModel.importPreview.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val navController = rememberNavController()

    // Modal sheet states
    var showAddGameSheet by remember { mutableStateOf(false) }
    var editingGame by remember { mutableStateOf<GameEntity?>(null) }
    var showScanAppsSheet by remember { mutableStateOf(false) }
    var manualEntryGameId by remember { mutableStateOf<Long?>(null) }
    var showManualEntrySheet by remember { mutableStateOf(false) }
    var editingSession by remember { mutableStateOf<PlaySessionEntity?>(null) }
    var showTrackingSheet by remember { mutableStateOf(false) }
    var pendingIncludeJournalBackup by remember { mutableStateOf(true) }

    // Reconcile UsageEvents whenever Playora resumes (e.g., returning from Settings or a game)
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshTrackingAndInstalled()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Handle widget deep-links (tab or specific game profile)
    LaunchedEffect(initialTabRoute, initialGameId) {
        if (initialGameId != null && initialGameId > 0L) {
            navController.navigate(PlayoraRoutes.gameProfile(initialGameId)) {
                launchSingleTop = true
            }
        } else if (!initialTabRoute.isNullOrBlank() && initialTabRoute in BottomTab.entries.map { it.route }) {
            navController.navigate(initialTabRoute) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    // Collect snackbar messages & Undo actions
    LaunchedEffect(Unit) {
        viewModel.messages.collect { msg ->
            when (msg) {
                is PlayoraUiMessage.Info -> {
                    snackbarHostState.showSnackbar(msg.message, duration = SnackbarDuration.Short)
                }
                is PlayoraUiMessage.UndoSessionDelete -> {
                    val res = snackbarHostState.showSnackbar(
                        message = msg.message,
                        actionLabel = "Undo",
                        duration = SnackbarDuration.Long
                    )
                    if (res == SnackbarResult.ActionPerformed) {
                        viewModel.undoDeleteSession(msg.deletedSession)
                    }
                }
                is PlayoraUiMessage.UndoAdjustmentDelete -> {
                    val res = snackbarHostState.showSnackbar(
                        message = msg.message,
                        actionLabel = "Undo",
                        duration = SnackbarDuration.Long
                    )
                    if (res == SnackbarResult.ActionPerformed) {
                        viewModel.undoDeleteAdjustment(msg.deletedAdjustment)
                    }
                }
            }
        }
    }

    // Storage Access Framework launchers for completely offline backup & export
    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) viewModel.exportJsonBackup(uri, includeJournal = pendingIncludeJournalBackup)
    }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) viewModel.exportCsv(uri)
    }

    val exportJournalTextLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null) viewModel.exportJournalText(uri)
    }

    val exportJournalCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) viewModel.exportJournalCsv(uri)
    }

    val importJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.previewImportJson(uri)
    }

    fun performHaptic() {
        if (state.preferences.hapticsEnabled) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    PlayoraTheme(
        themeVariant = state.preferences.themeVariant,
        accentPalette = state.preferences.accentPalette,
        reducedMotion = state.preferences.reducedMotion,
        opaqueGlassFallback = state.preferences.opaqueGlassFallback
    ) {
        val navBackStackEntry by navController.currentBackStackEntryAsState()
        val currentRoute = navBackStackEntry?.destination?.route
        val primaryRoutes = remember { BottomTab.entries.map { it.route }.toSet() }
        val showPrimaryNav = currentRoute == null || currentRoute in primaryRoutes

        fun navigateToTab(route: String) {
            performHaptic()
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                bottomBar = {
                    if (showPrimaryNav && !useRail) {
                        GlassNavigationBar {
                            BottomTab.entries.forEach { tab ->
                                val selected = currentRoute == tab.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateToTab(tab.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label
                                        )
                                    },
                                    label = { Text(tab.label, maxLines = 1) },
                                    modifier = Modifier.testTag("nav_${tab.route}")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .statusBarsPadding()
                ) {
                    if (showPrimaryNav && useRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            BottomTab.entries.forEach { tab ->
                                val selected = currentRoute == tab.route
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateToTab(tab.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label
                                        )
                                    },
                                    label = { Text(tab.label) },
                                    modifier = Modifier.testTag("rail_${tab.route}")
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        NavHost(
                            navController = navController,
                            startDestination = PlayoraRoutes.HOME,
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 760.dp)
                        ) {
                            composable(PlayoraRoutes.HOME) {
                                HomeScreen(
                                    state = state,
                                    diagnostics = diagnostics,
                                    onOpenTrackingSheet = { showTrackingSheet = true },
                                    onOpenAddGame = { showAddGameSheet = true },
                                    onOpenScanApps = { showScanAppsSheet = true },
                                    onOpenManualEntry = { gId ->
                                        manualEntryGameId = gId
                                        showManualEntrySheet = true
                                    },
                                    onOpenGameProfile = { gId ->
                                        navController.navigate(PlayoraRoutes.gameProfile(gId))
                                    },
                                    onOpenStats = { navigateToTab(PlayoraRoutes.STATS) },
                                    onOpenHistory = { navigateToTab(PlayoraRoutes.HISTORY) },
                                    onOpenJournal = { navController.navigate(PlayoraRoutes.journal()) },
                                    onOpenGoals = { navController.navigate(PlayoraRoutes.GOALS) },
                                    onOpenComparisonLab = { navController.navigate(PlayoraRoutes.COMPARISON) },
                                    onOpenWrapped = { navController.navigate(PlayoraRoutes.WRAPPED) },
                                    onSaveDashboardCards = { viewModel.saveDashboardCards(it) },
                                    onLoadDemoData = { viewModel.loadDemoData() },
                                    onRemoveDemoData = { viewModel.removeDemoData() }
                                )
                            }

                            composable(PlayoraRoutes.GAMES) {
                                GamesScreen(
                                    state = state,
                                    onOpenGameProfile = { gId ->
                                        navController.navigate(PlayoraRoutes.gameProfile(gId))
                                    },
                                    onOpenAddGame = { showAddGameSheet = true },
                                    onOpenScanApps = { showScanAppsSheet = true },
                                    onToggleFavourite = { id, cur ->
                                        performHaptic()
                                        viewModel.toggleFavourite(id, cur)
                                    },
                                    onSetArchived = { id, arch ->
                                        performHaptic()
                                        viewModel.setArchived(id, arch)
                                    }
                                )
                            }

                            composable(PlayoraRoutes.STATS) {
                                StatsScreen(
                                    state = state,
                                    onOpenGameProfile = { gId ->
                                        navController.navigate(PlayoraRoutes.gameProfile(gId))
                                    },
                                    onOpenManualEntry = { gId ->
                                        manualEntryGameId = gId
                                        showManualEntrySheet = true
                                    },
                                    onOpenComparisonLab = { navController.navigate(PlayoraRoutes.COMPARISON) },
                                    onOpenWrapped = { navController.navigate(PlayoraRoutes.WRAPPED) }
                                )
                            }

                            composable(PlayoraRoutes.HISTORY) {
                                HistoryScreen(
                                    state = state,
                                    onOpenManualEntry = { gId ->
                                        manualEntryGameId = gId
                                        showManualEntrySheet = true
                                    },
                                    onEditOrCorrectSession = { editingSession = it },
                                    onDeleteSession = { viewModel.deleteSessionWithUndo(it) },
                                    onDeleteAdjustment = { viewModel.deleteAdjustmentWithUndo(it) },
                                    onOpenGameProfile = { gId ->
                                        navController.navigate(PlayoraRoutes.gameProfile(gId))
                                    }
                                )
                            }

                            composable(PlayoraRoutes.SETTINGS) {
                                SettingsScreen(
                                    state = state,
                                    diagnostics = diagnostics,
                                    onOpenTrackingSheet = { showTrackingSheet = true },
                                    onOpenScanApps = { showScanAppsSheet = true },
                                    onToggleTrackingPaused = { viewModel.toggleTrackingPaused() },
                                    onSetWeekStart = { viewModel.setWeekStart(it) },
                                    onSetThemeVariant = { viewModel.setThemeVariant(it) },
                                    onSetAccentPalette = { viewModel.setAccentPalette(it) },
                                    onSetManualDefaultMode = { viewModel.setManualDefaultMode(it) },
                                    onSetAchievementsEnabled = { viewModel.setAchievementsEnabled(it) },
                                    onSetHapticsEnabled = { viewModel.setHapticsEnabled(it) },
                                    onSetReducedMotion = { viewModel.setReducedMotion(it) },
                                    onSetOpaqueGlassFallback = { viewModel.setOpaqueGlassFallback(it) },
                                    onSetBackupReminderDays = { viewModel.setBackupReminderDays(it) },
                                    onExportJson = { includeJournal ->
                                        pendingIncludeJournalBackup = includeJournal
                                        exportJsonLauncher.launch("playora_v2_backup_${LocalDate.now()}.json")
                                    },
                                    onExportCsv = {
                                        exportCsvLauncher.launch("playora_export_${LocalDate.now()}.csv")
                                    },
                                    onImportJson = {
                                        importJsonLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                                    },
                                    onResetAllData = { viewModel.resetAllData() },
                                    onOpenJournal = { navController.navigate(PlayoraRoutes.journal()) },
                                    onOpenGoals = { navController.navigate(PlayoraRoutes.GOALS) },
                                    onOpenComparisonLab = { navController.navigate(PlayoraRoutes.COMPARISON) },
                                    onOpenWrapped = { navController.navigate(PlayoraRoutes.WRAPPED) }
                                )
                            }

                            composable(
                                route = PlayoraRoutes.GAME_PROFILE_PATTERN,
                                arguments = listOf(navArgument("gameId") { type = NavType.LongType })
                            ) { backStackEntry ->
                                val gameId = backStackEntry.arguments?.getLong("gameId") ?: -1L
                                GameProfileScreen(
                                    gameId = gameId,
                                    state = state,
                                    onBack = { navController.popBackStack() },
                                    onEditGame = { editingGame = it },
                                    onUpdateGame = { viewModel.updateGame(it) },
                                    onUpsertMetadata = { viewModel.upsertCollectionMetadata(it) },
                                    onAddProgressItem = { gId, t, type -> viewModel.addProgressItem(gId, t, type) },
                                    onToggleProgressItem = { viewModel.toggleProgressItem(it) },
                                    onDeleteProgressItem = { viewModel.deleteProgressItem(it) },
                                    onOpenJournalForGame = { gId ->
                                        navController.navigate(PlayoraRoutes.journal(gId))
                                    },
                                    onToggleFavourite = { id, cur ->
                                        performHaptic()
                                        viewModel.toggleFavourite(id, cur)
                                    },
                                    onSetArchived = { id, arch -> viewModel.setArchived(id, arch) },
                                    onSetTrackingEnabled = { id, en -> viewModel.setGameTrackingEnabled(id, en) },
                                    onDeleteGamePermanently = { viewModel.deleteGamePermanently(it) },
                                    onAddManualSession = { id ->
                                        manualEntryGameId = id
                                        showManualEntrySheet = true
                                    },
                                    onAddAdjustment = { id ->
                                        manualEntryGameId = id
                                        showManualEntrySheet = true
                                    },
                                    onEditOrCorrectSession = { editingSession = it },
                                    onDeleteSession = { viewModel.deleteSessionWithUndo(it) },
                                    onDeleteAdjustment = { viewModel.deleteAdjustmentWithUndo(it) }
                                )
                            }

                            composable(
                                route = PlayoraRoutes.JOURNAL_PATTERN,
                                arguments = listOf(
                                    navArgument("gameId") {
                                        type = NavType.LongType
                                        defaultValue = -1L
                                    }
                                )
                            ) { backStackEntry ->
                                val rawGameId = backStackEntry.arguments?.getLong("gameId") ?: -1L
                                JournalScreen(
                                    state = state,
                                    initialGameFilterId = rawGameId.takeIf { it > 0L },
                                    onBack = { navController.popBackStack() },
                                    onCopyPickedImage = { uri, sub -> viewModel.copyPickedImageToAppStorage(uri, sub) },
                                    onUpsertEntry = { viewModel.upsertJournalEntry(it) },
                                    onTogglePinned = { viewModel.toggleJournalPinned(it) },
                                    onDeleteEntry = { viewModel.deleteJournalEntry(it) },
                                    onSaveDraft = { t, b, g -> viewModel.saveJournalDraft(t, b, g) },
                                    onClearDraft = { viewModel.clearJournalDraft() },
                                    onExportText = {
                                        exportJournalTextLauncher.launch("playora_journal_${LocalDate.now()}.txt")
                                    },
                                    onExportCsv = {
                                        exportJournalCsvLauncher.launch("playora_journal_${LocalDate.now()}.csv")
                                    }
                                )
                            }

                            composable(PlayoraRoutes.GOALS) {
                                GoalsScreen(
                                    state = state,
                                    onBack = { navController.popBackStack() },
                                    onUpsertGoal = { viewModel.upsertGoal(it) },
                                    onSetGoalStatus = { goal, status -> viewModel.setGoalStatus(goal, status) },
                                    onIncrementManual = { goal, delta -> viewModel.incrementGoalManual(goal, delta) },
                                    onDeleteGoal = { viewModel.deleteGoal(it) }
                                )
                            }

                            composable(PlayoraRoutes.COMPARISON) {
                                ComparisonLabScreen(
                                    state = state,
                                    onBack = { navController.popBackStack() },
                                    onOpenGameProfile = { gId ->
                                        navController.navigate(PlayoraRoutes.gameProfile(gId))
                                    },
                                    onSavePreset = { viewModel.saveComparisonPreset(it) },
                                    onDeletePreset = { viewModel.deleteComparisonPreset(it) }
                                )
                            }

                            composable(PlayoraRoutes.WRAPPED) {
                                WrappedScreen(
                                    state = state,
                                    onBack = { navController.popBackStack() },
                                    onSelectYear = { viewModel.setWrappedSelectedYear(it) },
                                    onSetIncludeJournal = { viewModel.setWrappedIncludeJournal(it) },
                                    onOpenGameProfile = { gId ->
                                        navController.navigate(PlayoraRoutes.gameProfile(gId))
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Sheets & Dialogs
        if (showAddGameSheet || editingGame != null) {
            val editMeta = editingGame?.let { state.metadataMap[it.id] }
            AddOrEditGameSheet(
                existingGame = editingGame,
                existingMetadata = editMeta,
                onCopyPickedImage = { uri, sub -> viewModel.copyPickedImageToAppStorage(uri, sub) },
                onSaveNew = { name, pkg, cat, plat, cover, notes, track ->
                    viewModel.addManualGame(
                        name = name,
                        packageName = pkg,
                        category = cat,
                        platform = plat,
                        coverUri = cover,
                        notes = notes,
                        isInstalled = false,
                        trackingEnabled = track
                    )
                    showAddGameSheet = false
                },
                onSaveNewWithMetadata = { name, pkg, cat, plat, cover, notes, track, status, dev, pub, year, rating, tags ->
                    viewModel.addManualGame(
                        name = name,
                        packageName = pkg,
                        category = cat,
                        platform = plat,
                        coverUri = cover,
                        notes = notes,
                        isInstalled = false,
                        trackingEnabled = track,
                        initialStatus = status,
                        developer = dev,
                        publisher = pub,
                        releaseYear = year,
                        personalRating = rating,
                        tagsCsv = tags
                    )
                    showAddGameSheet = false
                },
                onUpdateExisting = { updated ->
                    viewModel.updateGame(updated)
                    editingGame = null
                },
                onUpdateMetadata = { updatedMeta ->
                    viewModel.upsertCollectionMetadata(updatedMeta)
                },
                onDismiss = {
                    showAddGameSheet = false
                    editingGame = null
                }
            )
        }

        if (showScanAppsSheet) {
            val existingPkgs = remember(state.games) {
                state.games.mapNotNull { it.packageName }.toSet()
            }
            ScanInstalledAppsSheet(
                apps = installedApps,
                isScanning = isScanningApps,
                existingPackages = existingPkgs,
                onRescan = { viewModel.scanInstalledApps() },
                onAddSelected = { selected -> viewModel.addSelectedInstalledApps(selected) },
                onDismiss = { showScanAppsSheet = false }
            )
        }

        if (showManualEntrySheet) {
            ManualTimeEntrySheet(
                games = state.games,
                initialGameId = manualEntryGameId,
                defaultMode = state.preferences.manualDefaultMode,
                onCheckOverlaps = { gId, start, end ->
                    viewModel.checkOverlappingSessions(gId, start, end)
                },
                onSaveSession = { gId, start, end, dur, note ->
                    performHaptic()
                    viewModel.addManualSession(gId, start, end, dur, note)
                },
                onSaveAdjustment = { gId, scope, pStart, pEnd, dur, note ->
                    performHaptic()
                    viewModel.addTimeAdjustment(gId, scope, pStart, pEnd, dur, note)
                },
                onDismiss = { showManualEntrySheet = false }
            )
        }

        editingSession?.let { sess ->
            val gameName = state.games.firstOrNull { it.id == sess.gameId }?.name ?: "Game"
            EditOrCorrectSessionSheet(
                session = sess,
                gameName = gameName,
                onSaveManualEdit = { viewModel.updateManualSession(it) },
                onSaveAutomaticCorrection = { id, s, e, d, n ->
                    viewModel.correctAutomaticSession(id, s, e, d, n)
                },
                onDismiss = { editingSession = null }
            )
        }

        if (showTrackingSheet) {
            TrackingTroubleshootingSheet(
                diagnostics = diagnostics,
                trackingPaused = state.preferences.trackingPaused,
                onTogglePaused = { viewModel.toggleTrackingPaused() },
                onReconcileNow = { viewModel.refreshTrackingAndInstalled() },
                onOpenUsageAccessSettings = {
                    val intent: Intent = app.trackingEngine.openUsageAccessSettingsIntent()
                    runCatching { context.startActivity(intent) }
                },
                onDismiss = { showTrackingSheet = false }
            )
        }

        importPreview?.let { preview ->
            BackupImportPreviewDialog(
                preview = preview,
                onMerge = { viewModel.confirmImport(replaceExisting = false) },
                onReplaceAll = { viewModel.confirmImport(replaceExisting = true) },
                onDismiss = { viewModel.clearImportPreview() }
            )
        }
    }
}
