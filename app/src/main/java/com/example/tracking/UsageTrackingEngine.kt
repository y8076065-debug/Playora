package com.example.tracking

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.os.SystemClock
import android.provider.Settings
import com.example.data.local.GameEntity
import com.example.data.local.TrackingCheckpointEntity
import com.example.data.local.TrackingConfidence
import com.example.data.repo.PlayoraRepository
import java.time.ZoneId
import kotlin.math.max

enum class TrackingPermissionState {
    GRANTED,
    DENIED
}

enum class TrackingEngineStatus(val label: String) {
    TRACKING("Tracking"),
    PERMISSION_NEEDED("Permission needed"),
    PAUSED("Paused"),
    MANUAL_MODE("Manual mode")
}

data class TrackingDiagnostics(
    val permissionState: TrackingPermissionState,
    val engineStatus: TrackingEngineStatus,
    val trackedPackageGamesCount: Int,
    val lastSuccessfulCheckMillis: Long,
    val activeGameName: String?,
    val isBatteryOptimizationIgnored: Boolean,
    val statusDetail: String,
    val eventsInspectedCount: Int = 0
)

/**
 * Honest, battery-respecting UsageStatsManager / UsageEvents reconciliation engine.
 *
 * Design guarantees:
 * - Only processes packages explicitly selected by the user for tracking.
 * - Does not collect or store unrelated app usage.
 * - Handles multi-activity games without splitting sessions unnecessarily (2.5s intra-package grace).
 * - Ends active sessions on screen-off, lock screen, device shutdown, or foreground switch to another app.
 * - Reconstructs boundaries after process death or reboot and marks uncertain boundaries as ESTIMATED.
 */
class UsageTrackingEngine(
    private val context: Context,
    private val repository: PlayoraRepository
) {

    fun hasUsageAccessPermission(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun isBatteryOptimizationIgnored(): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    fun openUsageAccessSettingsIntent(): Intent =
        Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

    suspend fun getDiagnostics(trackingPaused: Boolean): TrackingDiagnostics {
        val hasPerm = hasUsageAccessPermission()
        val trackedGames = repository.getTrackedPackageGames()
        val checkpoint = repository.getCheckpoint()
        val activeGame = checkpoint?.activeGameId?.let { id ->
            trackedGames.firstOrNull { it.id == id }?.name
        }

        val status = when {
            trackingPaused -> TrackingEngineStatus.PAUSED
            !hasPerm -> TrackingEngineStatus.PERMISSION_NEEDED
            trackedGames.isEmpty() -> TrackingEngineStatus.MANUAL_MODE
            else -> TrackingEngineStatus.TRACKING
        }

        val detail = when (status) {
            TrackingEngineStatus.TRACKING ->
                "Watching ${trackedGames.size} selected package(s) via Android UsageEvents."
            TrackingEngineStatus.PERMISSION_NEEDED ->
                "Usage Access is not granted. Manual tracking still works anytime."
            TrackingEngineStatus.PAUSED ->
                "Automatic tracking is paused by you. Resume whenever ready."
            TrackingEngineStatus.MANUAL_MODE ->
                "Permission granted, but no installed games have auto-tracking enabled yet."
        }

        return TrackingDiagnostics(
            permissionState = if (hasPerm) TrackingPermissionState.GRANTED else TrackingPermissionState.DENIED,
            engineStatus = status,
            trackedPackageGamesCount = trackedGames.size,
            lastSuccessfulCheckMillis = checkpoint?.lastSuccessfulCheckMillis ?: 0L,
            activeGameName = activeGame,
            isBatteryOptimizationIgnored = isBatteryOptimizationIgnored(),
            statusDetail = detail
        )
    }

    /**
     * Reconciles Playora's session table with Android UsageEvents since the last checkpoint.
     * Safe to invoke on app launch, resume, manual refresh, or periodic JobScheduler run.
     */
    suspend fun reconcileNow(trackingPaused: Boolean): TrackingDiagnostics {
        val nowMillis = System.currentTimeMillis()
        val hasPerm = hasUsageAccessPermission()
        val trackedGames = repository.getTrackedPackageGames()

        if (!hasPerm || trackingPaused || trackedGames.isEmpty()) {
            // If permission was revoked or paused while an active session existed, finalize it safely
            val activeSessions = repository.getActiveSessions()
            for (active in activeSessions) {
                val estEnd = max(active.startEpochMillis, nowMillis)
                val elapsed = if (active.monotonicStartMillis != null) {
                    ((SystemClock.elapsedRealtime() - active.monotonicStartMillis) / 1000L)
                        .coerceAtLeast(active.durationSeconds)
                } else {
                    ((estEnd - active.startEpochMillis) / 1000L).coerceAtLeast(active.durationSeconds)
                }
                repository.finalizeActiveSession(
                    sessionId = active.id,
                    endEpochMillis = estEnd,
                    durationSeconds = elapsed,
                    confidence = TrackingConfidence.ESTIMATED,
                    note = active.note ?: "Session closed when tracking paused or permission unavailable"
                )
            }
            return getDiagnostics(trackingPaused)
        }

        val usageStatsManager = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            ?: return getDiagnostics(trackingPaused)

        val checkpoint = repository.getCheckpoint() ?: TrackingCheckpointEntity()
        // Query at most last 48 hours on cold start to stay fast and respect Android event retention
        val minWindowStart = nowMillis - 48L * 3600L * 1000L
        val queryStart = if (checkpoint.lastProcessedEventMillis > 0L) {
            max(checkpoint.lastProcessedEventMillis - 5_000L, minWindowStart)
        } else {
            nowMillis - 24L * 3600L * 1000L
        }

        val pkgToGame: Map<String, GameEntity> = trackedGames
            .filter { !it.packageName.isNullOrBlank() }
            .associateBy { it.packageName!! }

        val usageEvents = runCatching {
            usageStatsManager.queryEvents(queryStart, nowMillis)
        }.getOrNull() ?: return getDiagnostics(trackingPaused)

        val zoneId = ZoneId.systemDefault().id
        var currentActiveGameId: Long? = checkpoint.activeGameId
        var currentActivePkg: String? = checkpoint.activePackageName
        var currentSessionStart: Long? = null
        var currentSessionId: Long? = checkpoint.activeSessionId

        if (currentSessionId != null) {
            val activeRow = repository.getActiveSessions().firstOrNull { it.id == currentSessionId }
            if (activeRow != null) {
                currentSessionStart = activeRow.startEpochMillis
            } else {
                currentSessionId = null
                currentActiveGameId = null
                currentActivePkg = null
            }
        }

        var pendingPausePkg: String? = null
        var pendingPauseTimestamp: Long = 0L
        var lastEventTimestamp = checkpoint.lastProcessedEventMillis
        var inspectedCount = 0

        val event = UsageEvents.Event()
        while (usageEvents.hasNextEvent()) {
            usageEvents.getNextEvent(event)
            inspectedCount++
            val ts = event.timeStamp
            if (ts > lastEventTimestamp) lastEventTimestamp = ts

            val pkg = event.packageName
            val eventType = event.eventType

            val isForegroundResume = eventType == UsageEvents.Event.ACTIVITY_RESUMED ||
                (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
                    @Suppress("DEPRECATION") (eventType == UsageEvents.Event.MOVE_TO_FOREGROUND))

            val isBackgroundPause = eventType == UsageEvents.Event.ACTIVITY_PAUSED ||
                (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
                    @Suppress("DEPRECATION") (eventType == UsageEvents.Event.MOVE_TO_BACKGROUND))

            val isScreenOrDeviceOff = (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
                (eventType == UsageEvents.Event.SCREEN_NON_INTERACTIVE ||
                    eventType == UsageEvents.Event.KEYGUARD_SHOWN)) ||
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                    eventType == UsageEvents.Event.DEVICE_SHUTDOWN)

            if (isScreenOrDeviceOff) {
                if (currentActiveGameId != null && currentSessionStart != null) {
                    val endTs = if (pendingPausePkg == currentActivePkg && pendingPauseTimestamp > currentSessionStart) {
                        pendingPauseTimestamp
                    } else ts
                    val durSecs = ((endTs - currentSessionStart) / 1000L).coerceAtLeast(0L)
                    if (durSecs >= 10L) {
                        if (currentSessionId != null) {
                            repository.finalizeActiveSession(
                                sessionId = currentSessionId,
                                endEpochMillis = endTs,
                                durationSeconds = durSecs,
                                confidence = TrackingConfidence.EXACT
                            )
                        } else {
                            repository.recordAutomaticSessionTransaction(
                                gameId = currentActiveGameId,
                                startEpochMillis = currentSessionStart,
                                endEpochMillis = endTs,
                                durationSeconds = durSecs,
                                confidence = TrackingConfidence.EXACT,
                                timeZoneId = zoneId,
                                isActive = false,
                                monotonicStartMillis = null,
                                note = null
                            )
                        }
                    }
                    currentActiveGameId = null
                    currentActivePkg = null
                    currentSessionStart = null
                    currentSessionId = null
                }
                pendingPausePkg = null
                pendingPauseTimestamp = 0L
                continue
            }

            if (isForegroundResume && pkg != null) {
                val matchedGame = pkgToGame[pkg]
                if (matchedGame != null) {
                    // Check if same game resumed quickly (multi-activity transition)
                    if (currentActivePkg == pkg && currentSessionStart != null) {
                        pendingPausePkg = null
                        pendingPauseTimestamp = 0L
                        continue
                    }

                    // Close any previously active tracked game first
                    if (currentActiveGameId != null && currentSessionStart != null) {
                        val endTs = if (pendingPausePkg == currentActivePkg && pendingPauseTimestamp > currentSessionStart) {
                            pendingPauseTimestamp
                        } else ts
                        val durSecs = ((endTs - currentSessionStart) / 1000L).coerceAtLeast(0L)
                        if (durSecs >= 10L) {
                            if (currentSessionId != null) {
                                repository.finalizeActiveSession(
                                    sessionId = currentSessionId,
                                    endEpochMillis = endTs,
                                    durationSeconds = durSecs,
                                    confidence = TrackingConfidence.EXACT
                                )
                            } else {
                                repository.recordAutomaticSessionTransaction(
                                    gameId = currentActiveGameId,
                                    startEpochMillis = currentSessionStart,
                                    endEpochMillis = endTs,
                                    durationSeconds = durSecs,
                                    confidence = TrackingConfidence.EXACT,
                                    timeZoneId = zoneId,
                                    isActive = false,
                                    monotonicStartMillis = null,
                                    note = null
                                )
                            }
                        }
                    }

                    // Start new active session for matchedGame
                    currentActiveGameId = matchedGame.id
                    currentActivePkg = pkg
                    currentSessionStart = ts
                    currentSessionId = null
                    pendingPausePkg = null
                    pendingPauseTimestamp = 0L
                } else {
                    // A non-tracked app moved to foreground -> end active tracked game session
                    if (currentActiveGameId != null && currentSessionStart != null) {
                        val endTs = if (pendingPausePkg == currentActivePkg &&
                            pendingPauseTimestamp > currentSessionStart &&
                            ts - pendingPauseTimestamp <= 3_000L
                        ) {
                            pendingPauseTimestamp
                        } else ts
                        val durSecs = ((endTs - currentSessionStart) / 1000L).coerceAtLeast(0L)
                        if (durSecs >= 10L) {
                            if (currentSessionId != null) {
                                repository.finalizeActiveSession(
                                    sessionId = currentSessionId,
                                    endEpochMillis = endTs,
                                    durationSeconds = durSecs,
                                    confidence = TrackingConfidence.EXACT
                                )
                            } else {
                                repository.recordAutomaticSessionTransaction(
                                    gameId = currentActiveGameId,
                                    startEpochMillis = currentSessionStart,
                                    endEpochMillis = endTs,
                                    durationSeconds = durSecs,
                                    confidence = TrackingConfidence.EXACT,
                                    timeZoneId = zoneId,
                                    isActive = false,
                                    monotonicStartMillis = null,
                                    note = null
                                )
                            }
                        }
                        currentActiveGameId = null
                        currentActivePkg = null
                        currentSessionStart = null
                        currentSessionId = null
                    }
                    pendingPausePkg = null
                    pendingPauseTimestamp = 0L
                }
            } else if (isBackgroundPause && pkg != null && pkg == currentActivePkg) {
                pendingPausePkg = pkg
                pendingPauseTimestamp = ts
            }
        }

        // If a session paused without a follow-up resume for > 2.5 seconds before nowMillis, close it
        if (currentActiveGameId != null && currentSessionStart != null) {
            if (pendingPausePkg == currentActivePkg &&
                pendingPauseTimestamp > currentSessionStart &&
                nowMillis - pendingPauseTimestamp > 2_500L
            ) {
                val durSecs = ((pendingPauseTimestamp - currentSessionStart) / 1000L).coerceAtLeast(0L)
                if (durSecs >= 10L) {
                    if (currentSessionId != null) {
                        repository.finalizeActiveSession(
                            sessionId = currentSessionId,
                            endEpochMillis = pendingPauseTimestamp,
                            durationSeconds = durSecs,
                            confidence = TrackingConfidence.EXACT
                        )
                    } else {
                        repository.recordAutomaticSessionTransaction(
                            gameId = currentActiveGameId,
                            startEpochMillis = currentSessionStart,
                            endEpochMillis = pendingPauseTimestamp,
                            durationSeconds = durSecs,
                            confidence = TrackingConfidence.EXACT,
                            timeZoneId = zoneId,
                            isActive = false,
                            monotonicStartMillis = null,
                            note = null
                        )
                    }
                }
                currentActiveGameId = null
                currentActivePkg = null
                currentSessionStart = null
                currentSessionId = null
            } else {
                // Still active right now -> persist active session safely
                val durSecs = ((nowMillis - currentSessionStart) / 1000L).coerceAtLeast(0L)
                val persistedId = repository.recordAutomaticSessionTransaction(
                    gameId = currentActiveGameId,
                    startEpochMillis = currentSessionStart,
                    endEpochMillis = null,
                    durationSeconds = durSecs,
                    confidence = TrackingConfidence.ESTIMATED,
                    timeZoneId = zoneId,
                    isActive = true,
                    monotonicStartMillis = SystemClock.elapsedRealtime(),
                    note = "In progress via UsageEvents"
                )
                currentSessionId = persistedId
            }
        }

        repository.upsertCheckpoint(
            TrackingCheckpointEntity(
                id = 1,
                lastProcessedEventMillis = max(lastEventTimestamp, queryStart),
                lastSuccessfulCheckMillis = nowMillis,
                activePackageName = currentActivePkg,
                activeGameId = currentActiveGameId,
                activeSessionId = currentSessionId,
                lastStatusMessage = "Inspected $inspectedCount usage events"
            )
        )

        return getDiagnostics(trackingPaused).copy(eventsInspectedCount = inspectedCount)
    }
}
