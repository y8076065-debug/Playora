package com.example.tracking

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import com.example.PlayoraApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Battery-friendly deferrable reconciliation job using Android's native JobScheduler.
 * Runs at most ~every 30 minutes when idle/unrestricted without holding wake locks or polling aggressively.
 */
class ReconciliationJobService : JobService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onStartJob(params: JobParameters?): Boolean {
        val app = application as? PlayoraApplication ?: return false
        scope.launch {
            try {
                val prefs = app.preferencesRepository.preferencesFlow.first()
                app.trackingEngine.reconcileNow(prefs.trackingPaused)
                app.refreshWidgets()
            } finally {
                jobFinished(params, false)
            }
        }
        return true
    }

    override fun onStopJob(params: JobParameters?): Boolean {
        scope.cancel()
        return true
    }

    companion object {
        private const val JOB_ID = 4102

        fun schedulePeriodic(context: Context) {
            val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler ?: return
            val component = ComponentName(context, ReconciliationJobService::class.java)
            val existing = scheduler.allPendingJobs.any { it.id == JOB_ID }
            if (existing) return

            val info = JobInfo.Builder(JOB_ID, component)
                .setPeriodic(30L * 60L * 1000L)
                .setPersisted(false)
                .setRequiresBatteryNotLow(true)
                .build()
            scheduler.schedule(info)
        }
    }
}
