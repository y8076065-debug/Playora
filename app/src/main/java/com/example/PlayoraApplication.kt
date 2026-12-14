package com.example

import android.app.Application
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import com.example.data.local.PlayoraDatabase
import com.example.data.prefs.PreferencesRepository
import com.example.data.repo.PlayoraRepository
import com.example.tracking.ReconciliationJobService
import com.example.tracking.UsageTrackingEngine
import com.example.widget.PlayoraFavouriteGameWidgetProvider
import com.example.widget.PlayoraLifetimeWidgetProvider
import com.example.widget.PlayoraMultiStatWidgetProvider
import com.example.widget.PlayoraRecentGameWidgetProvider
import com.example.widget.PlayoraTodayWidgetProvider
import com.example.widget.PlayoraWeekWidgetProvider

class PlayoraApplication : Application() {

    val database: PlayoraDatabase by lazy { PlayoraDatabase.create(this) }
    val preferencesRepository: PreferencesRepository by lazy { PreferencesRepository(this) }
    val repository: PlayoraRepository by lazy { PlayoraRepository(database) }
    val trackingEngine: UsageTrackingEngine by lazy { UsageTrackingEngine(this, repository) }

    override fun onCreate() {
        super.onCreate()
        ReconciliationJobService.schedulePeriodic(this)
    }

    fun refreshWidgets() {
        val manager = AppWidgetManager.getInstance(this)
        val providers = listOf(
            PlayoraLifetimeWidgetProvider::class.java,
            PlayoraTodayWidgetProvider::class.java,
            PlayoraWeekWidgetProvider::class.java,
            PlayoraFavouriteGameWidgetProvider::class.java,
            PlayoraMultiStatWidgetProvider::class.java,
            PlayoraRecentGameWidgetProvider::class.java
        )
        for (cls in providers) {
            val ids = manager.getAppWidgetIds(ComponentName(this, cls))
            if (ids.isNotEmpty()) {
                val intent = Intent(this, cls).apply {
                    action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                }
                sendBroadcast(intent)
            }
        }
    }
}
