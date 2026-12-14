package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.PlayoraApplication
import com.example.R
import com.example.data.local.CollectionStatus
import com.example.data.local.GameCollectionMetadataEntity
import com.example.domain.time.DateRangeBounds
import com.example.domain.time.GameAggregateSummary
import com.example.domain.time.TimeAccountingEngine
import com.example.domain.time.TimeFormatter
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private data class WidgetSnapshot(
    val todayText: String,
    val weekText: String,
    val monthText: String,
    val lifetimeText: String,
    val gamesAndSessionsSub: String,
    val favSummary: GameAggregateSummary?,
    val recentSummary: GameAggregateSummary?,
    val allSummariesById: Map<Long, GameAggregateSummary>,
    val metadataByGameId: Map<Long, GameCollectionMetadataEntity>
) {
    val favLabel: String
        get() = favSummary?.let { "${it.game.name} · ${TimeFormatter.formatCompact(it.lifetimeSeconds)}" }
            ?: "No games added yet"
}

private suspend fun loadSnapshot(context: Context): WidgetSnapshot {
    val app = context.applicationContext as PlayoraApplication
    val games = app.repository.getAllGamesOnce()
    val sessions = app.repository.getAllSessionsOnce()
    val adjustments = app.repository.getAllAdjustmentsOnce()
    val metadata = app.repository.getAllMetadataOnce().associateBy { it.gameId }
    val prefs = app.preferencesRepository.preferencesFlow.first()
    val today = LocalDate.now()

    val global = TimeAccountingEngine.summarizeGlobal(
        games = games,
        sessions = sessions,
        adjustments = adjustments,
        today = today,
        weekStart = prefs.weekStart
    )

    val gameSummaries = games.map { g ->
        TimeAccountingEngine.summarizeGame(
            game = g,
            sessions = sessions,
            adjustments = adjustments,
            today = today,
            weekStart = prefs.weekStart,
            range = DateRangeBounds(null, null, "All time")
        )
    }
    val nonArchived = gameSummaries.filter { !it.game.isArchived }
    val fav = nonArchived.firstOrNull { it.game.isFavourite }
        ?: nonArchived.maxByOrNull { it.lifetimeSeconds }
        ?: gameSummaries.firstOrNull { it.game.isFavourite }
        ?: gameSummaries.maxByOrNull { it.lifetimeSeconds }

    val latestSessionGameId = sessions
        .filter { !it.isActive }
        .maxByOrNull { it.endEpochMillis ?: it.startEpochMillis }
        ?.gameId
    val recent = latestSessionGameId?.let { gid -> gameSummaries.firstOrNull { it.game.id == gid } }
        ?: gameSummaries
            .filter { it.lastPlayedDate != null }
            .maxByOrNull { it.lastPlayedDate?.toEpochDay() ?: Long.MIN_VALUE }
        ?: nonArchived.firstOrNull()

    val sub = "${global.activeGamesCount} active games · ${global.totalSessionsCount} sessions"

    return WidgetSnapshot(
        todayText = TimeFormatter.formatCompact(global.todaySeconds),
        weekText = TimeFormatter.formatCompact(global.thisWeekSeconds),
        monthText = TimeFormatter.formatCompact(global.thisMonthSeconds),
        lifetimeText = TimeFormatter.formatCompact(global.lifetimeSeconds),
        gamesAndSessionsSub = sub,
        favSummary = fav,
        recentSummary = recent,
        allSummariesById = gameSummaries.associateBy { it.game.id },
        metadataByGameId = metadata
    )
}

private fun launchPlayoraIntent(
    context: Context,
    destinationRoute: String? = null,
    gameId: Long? = null,
    requestCode: Int
): PendingIntent {
    val intent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        if (!destinationRoute.isNullOrBlank()) {
            putExtra(MainActivity.EXTRA_START_TAB, destinationRoute)
        }
        if (gameId != null && gameId > 0L) {
            putExtra(MainActivity.EXTRA_GAME_ID, gameId)
        }
    }
    return PendingIntent.getActivity(
        context,
        requestCode,
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
}

class PlayoraLifetimeWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val snap = loadSnapshot(context)
                for (id in appWidgetIds) {
                    val views = RemoteViews(context.packageName, R.layout.widget_playora_lifetime)
                    views.setTextViewText(R.id.widget_lifetime_value, snap.lifetimeText)
                    views.setTextViewText(R.id.widget_lifetime_sub, snap.gamesAndSessionsSub)
                    views.setOnClickPendingIntent(
                        R.id.widget_lifetime_root,
                        launchPlayoraIntent(context, destinationRoute = "home", requestCode = 1000 + id)
                    )
                    appWidgetManager.updateAppWidget(id, views)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}

class PlayoraTodayWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val snap = loadSnapshot(context)
                for (id in appWidgetIds) {
                    val views = RemoteViews(context.packageName, R.layout.widget_playora_today)
                    views.setTextViewText(R.id.widget_today_value, snap.todayText)
                    views.setTextViewText(R.id.widget_today_lifetime, "Lifetime: ${snap.lifetimeText}")
                    views.setOnClickPendingIntent(
                        R.id.widget_today_root,
                        launchPlayoraIntent(context, destinationRoute = "home", requestCode = 2000 + id)
                    )
                    appWidgetManager.updateAppWidget(id, views)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}

class PlayoraWeekWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val snap = loadSnapshot(context)
                for (id in appWidgetIds) {
                    val views = RemoteViews(context.packageName, R.layout.widget_playora_week)
                    views.setTextViewText(R.id.widget_week_value, snap.weekText)
                    views.setTextViewText(R.id.widget_fav_game_label, "Top: ${snap.favLabel}")
                    views.setOnClickPendingIntent(
                        R.id.widget_week_root,
                        launchPlayoraIntent(context, destinationRoute = "stats", requestCode = 3000 + id)
                    )
                    appWidgetManager.updateAppWidget(id, views)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}

class PlayoraFavouriteGameWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val app = context.applicationContext as PlayoraApplication
                val snap = loadSnapshot(context)
                for (id in appWidgetIds) {
                    val config = app.repository.getWidgetConfig(id)
                    updateRemoteViews(context, appWidgetManager, id, snap, config?.selectedGameId, config?.showSecondaryStat ?: true)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val app = context.applicationContext as PlayoraApplication
                for (id in appWidgetIds) {
                    app.repository.deleteWidgetConfig(id)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        suspend fun updateWidget(context: Context, appWidgetId: Int) {
            val app = context.applicationContext as PlayoraApplication
            val manager = AppWidgetManager.getInstance(context)
            val snap = loadSnapshot(context)
            val config = app.repository.getWidgetConfig(appWidgetId)
            updateRemoteViews(
                context = context,
                appWidgetManager = manager,
                appWidgetId = appWidgetId,
                snap = snap,
                selectedGameId = config?.selectedGameId,
                showSecondaryStat = config?.showSecondaryStat ?: true
            )
        }

        private fun updateRemoteViews(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int,
            snap: WidgetSnapshot,
            selectedGameId: Long?,
            showSecondaryStat: Boolean
        ) {
            val chosen = selectedGameId?.let { snap.allSummariesById[it] } ?: snap.favSummary
            val views = RemoteViews(context.packageName, R.layout.widget_playora_fav_game)
            if (chosen != null) {
                val meta = snap.metadataByGameId[chosen.game.id]
                val statusLabel = (meta?.collectionStatus ?: CollectionStatus.BACKLOG).label
                val secondaryText = if (showSecondaryStat) {
                    "$statusLabel · ${meta?.completionPercent ?: 0}% complete · ${chosen.sessionCount} sessions"
                } else {
                    chosen.game.platform
                }
                views.setTextViewText(R.id.widget_fav_title, chosen.game.name)
                views.setTextViewText(R.id.widget_fav_time, TimeFormatter.formatCompact(chosen.lifetimeSeconds))
                views.setTextViewText(R.id.widget_fav_meta, secondaryText)
                views.setOnClickPendingIntent(
                    R.id.widget_fav_root,
                    launchPlayoraIntent(context, gameId = chosen.game.id, requestCode = 4000 + appWidgetId)
                )
            } else {
                views.setTextViewText(R.id.widget_fav_title, "No game selected")
                views.setTextViewText(R.id.widget_fav_time, "0m")
                views.setTextViewText(R.id.widget_fav_meta, "Tap to add or pick a game")
                views.setOnClickPendingIntent(
                    R.id.widget_fav_root,
                    launchPlayoraIntent(context, destinationRoute = "games", requestCode = 4000 + appWidgetId)
                )
            }
            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}

class PlayoraMultiStatWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val snap = loadSnapshot(context)
                for (id in appWidgetIds) {
                    val views = RemoteViews(context.packageName, R.layout.widget_playora_multi)
                    views.setTextViewText(R.id.widget_multi_today, snap.todayText)
                    views.setTextViewText(R.id.widget_multi_week, snap.weekText)
                    views.setTextViewText(R.id.widget_multi_month, snap.monthText)
                    views.setTextViewText(R.id.widget_multi_lifetime, snap.lifetimeText)
                    views.setTextViewText(R.id.widget_multi_fav, "Top game: ${snap.favLabel}")
                    views.setOnClickPendingIntent(
                        R.id.widget_multi_root,
                        launchPlayoraIntent(context, destinationRoute = "home", requestCode = 5000 + id)
                    )
                    appWidgetManager.updateAppWidget(id, views)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}

class PlayoraRecentGameWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val snap = loadSnapshot(context)
                val formatter = DateTimeFormatter.ofPattern("MMM d")
                for (id in appWidgetIds) {
                    val views = RemoteViews(context.packageName, R.layout.widget_playora_recent_game)
                    val recent = snap.recentSummary
                    if (recent != null) {
                        val lastDateLabel = recent.lastPlayedDate?.format(formatter)?.let { "Last active $it" }
                            ?: "No dated sessions yet"
                        views.setTextViewText(R.id.widget_recent_title, recent.game.name)
                        views.setTextViewText(
                            R.id.widget_recent_time,
                            "${TimeFormatter.formatCompact(recent.lifetimeSeconds)} lifetime"
                        )
                        views.setTextViewText(
                            R.id.widget_recent_meta,
                            "$lastDateLabel · ${recent.game.platform}"
                        )
                        views.setOnClickPendingIntent(
                            R.id.widget_recent_root,
                            launchPlayoraIntent(context, gameId = recent.game.id, requestCode = 6000 + id)
                        )
                    } else {
                        views.setTextViewText(R.id.widget_recent_title, "No recent activity")
                        views.setTextViewText(R.id.widget_recent_time, "0m")
                        views.setTextViewText(R.id.widget_recent_meta, "Log a session to display here")
                        views.setOnClickPendingIntent(
                            R.id.widget_recent_root,
                            launchPlayoraIntent(context, destinationRoute = "history", requestCode = 6000 + id)
                        )
                    }
                    appWidgetManager.updateAppWidget(id, views)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
