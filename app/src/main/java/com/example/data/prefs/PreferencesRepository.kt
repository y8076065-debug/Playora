package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.AccentPalette
import com.example.ui.theme.ThemeVariant
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.WeekFields
import java.util.Locale
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.playoraDataStore: DataStore<Preferences> by preferencesDataStore(name = "playora_prefs")

enum class WeekStartOption(val label: String) {
    SYSTEM("System locale"),
    MONDAY("Monday"),
    SUNDAY("Sunday"),
    SATURDAY("Saturday");

    fun resolveDayOfWeek(locale: Locale = Locale.getDefault()): DayOfWeek = when (this) {
        SYSTEM -> WeekFields.of(locale).firstDayOfWeek
        MONDAY -> DayOfWeek.MONDAY
        SUNDAY -> DayOfWeek.SUNDAY
        SATURDAY -> DayOfWeek.SATURDAY
    }
}

enum class ManualEntryDefaultMode(val label: String) {
    DURATION("Duration (days / hours / min)"),
    START_AND_END("Start & end time")
}

enum class DashboardCardId(val title: String, val subtitle: String) {
    LIFETIME_HERO("Lifetime Playtime", "Total gaming time across all tracked games"),
    QUICK_PERIODS("Period Summary", "Today, Yesterday, Week, Month, Year & Counts"),
    RECENT_GAMES("Recent Games", "Recently played games and totals"),
    WEEKLY_BAR("Weekly Playtime", "Daily bars for the current week"),
    PIE_DISTRIBUTION("Game Distribution", "Share of total playtime by game"),
    TOP_RANKING("Most-Played Ranking", "Top games ordered by recorded playtime"),
    SESSION_HIGHLIGHTS("Session Highlights", "Longest session & average session duration"),
    HEATMAP("Activity Heatmap", "Recent daily activity intensity calendar"),
    RECENT_ACTIVITY("Recent Activity", "Latest recorded sessions & manual entries"),
    MONTHLY_TREND("Monthly Trend", "Daily trajectory across the month"),
    YEARLY_COMPARISON("Yearly Comparison", "Monthly breakdown for this year vs last year"),
    COLLECTION_PROGRESS("Collection Progress", "Completion overview across your library"),
    BACKLOG_COUNT("Backlog & Statuses", "Breakdown of Backlog, Playing, and Completed"),
    RECENTLY_COMPLETED("Recently Completed", "Latest titles marked Completed or 100%"),
    ACTIVE_GOALS("Active Goals", "Progress on your active personal goals"),
    RECENT_JOURNAL("Journal Preview (Opt-in)", "Latest journal notes — disabled by default for privacy"),
    ACHIEVEMENTS("Personal Milestones", "Positive personal playtime milestones")
}

data class DashboardCardConfig(
    val id: DashboardCardId,
    val visible: Boolean = true,
    val compactMode: Boolean = false
)

data class JournalDraft(
    val title: String = "",
    val body: String = "",
    val gameId: Long? = null
)

data class UserPreferences(
    val themeVariant: ThemeVariant = ThemeVariant.WARM_IVORY,
    val accentPalette: AccentPalette = AccentPalette.LAVENDER,
    val weekStart: WeekStartOption = WeekStartOption.SYSTEM,
    val trackingPaused: Boolean = false,
    val achievementsEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val reducedMotion: Boolean = false,
    val opaqueGlassFallback: Boolean = false,
    val backupReminderDays: Int = 30,
    val lastBackupEpochMillis: Long = 0L,
    val manualDefaultMode: ManualEntryDefaultMode = ManualEntryDefaultMode.DURATION,
    val onboardingDismissed: Boolean = false,
    val wrappedIncludeJournal: Boolean = false,
    val wrappedSelectedYear: Int = LocalDate.now().year,
    val journalDraft: JournalDraft = JournalDraft(),
    val dashboardCards: List<DashboardCardConfig> = defaultDashboardCards()
)

fun defaultDashboardCards(): List<DashboardCardConfig> = listOf(
    DashboardCardConfig(DashboardCardId.LIFETIME_HERO, visible = true, compactMode = false),
    DashboardCardConfig(DashboardCardId.QUICK_PERIODS, visible = true, compactMode = false),
    DashboardCardConfig(DashboardCardId.RECENT_GAMES, visible = true, compactMode = false),
    DashboardCardConfig(DashboardCardId.COLLECTION_PROGRESS, visible = true, compactMode = false),
    DashboardCardConfig(DashboardCardId.ACTIVE_GOALS, visible = true, compactMode = false),
    DashboardCardConfig(DashboardCardId.WEEKLY_BAR, visible = true, compactMode = false),
    DashboardCardConfig(DashboardCardId.PIE_DISTRIBUTION, visible = true, compactMode = false),
    DashboardCardConfig(DashboardCardId.TOP_RANKING, visible = true, compactMode = false),
    DashboardCardConfig(DashboardCardId.SESSION_HIGHLIGHTS, visible = true, compactMode = false),
    DashboardCardConfig(DashboardCardId.HEATMAP, visible = true, compactMode = false),
    DashboardCardConfig(DashboardCardId.RECENT_ACTIVITY, visible = true, compactMode = false),
    DashboardCardConfig(DashboardCardId.BACKLOG_COUNT, visible = false, compactMode = false),
    DashboardCardConfig(DashboardCardId.RECENTLY_COMPLETED, visible = false, compactMode = false),
    DashboardCardConfig(DashboardCardId.MONTHLY_TREND, visible = false, compactMode = false),
    DashboardCardConfig(DashboardCardId.YEARLY_COMPARISON, visible = false, compactMode = false),
    DashboardCardConfig(DashboardCardId.RECENT_JOURNAL, visible = false, compactMode = false),
    DashboardCardConfig(DashboardCardId.ACHIEVEMENTS, visible = true, compactMode = false)
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_VARIANT = stringPreferencesKey("theme_variant")
        val ACCENT_PALETTE = stringPreferencesKey("accent_palette")
        val WEEK_START = stringPreferencesKey("week_start")
        val TRACKING_PAUSED = booleanPreferencesKey("tracking_paused")
        val ACHIEVEMENTS_ENABLED = booleanPreferencesKey("achievements_enabled")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val REDUCED_MOTION = booleanPreferencesKey("reduced_motion")
        val OPAQUE_GLASS = booleanPreferencesKey("opaque_glass")
        val BACKUP_REMINDER_DAYS = intPreferencesKey("backup_reminder_days")
        val LAST_BACKUP_MILLIS = longPreferencesKey("last_backup_millis")
        val MANUAL_DEFAULT_MODE = stringPreferencesKey("manual_default_mode")
        val ONBOARDING_DISMISSED = booleanPreferencesKey("onboarding_dismissed")
        val WRAPPED_INCLUDE_JOURNAL = booleanPreferencesKey("wrapped_include_journal")
        val WRAPPED_SELECTED_YEAR = intPreferencesKey("wrapped_selected_year")
        val DRAFT_TITLE = stringPreferencesKey("journal_draft_title")
        val DRAFT_BODY = stringPreferencesKey("journal_draft_body")
        val DRAFT_GAME_ID = longPreferencesKey("journal_draft_game_id")
        val DASHBOARD_LAYOUT = stringPreferencesKey("dashboard_layout")
    }

    val preferencesFlow: Flow<UserPreferences> = context.playoraDataStore.data.map { prefs ->
        val draftGameIdRaw = prefs[Keys.DRAFT_GAME_ID] ?: -1L
        UserPreferences(
            themeVariant = prefs[Keys.THEME_VARIANT]?.let {
                runCatching { ThemeVariant.valueOf(it) }.getOrNull()
            } ?: ThemeVariant.WARM_IVORY,
            accentPalette = prefs[Keys.ACCENT_PALETTE]?.let {
                runCatching { AccentPalette.valueOf(it) }.getOrNull()
            } ?: AccentPalette.LAVENDER,
            weekStart = prefs[Keys.WEEK_START]?.let {
                runCatching { WeekStartOption.valueOf(it) }.getOrNull()
            } ?: WeekStartOption.SYSTEM,
            trackingPaused = prefs[Keys.TRACKING_PAUSED] ?: false,
            achievementsEnabled = prefs[Keys.ACHIEVEMENTS_ENABLED] ?: true,
            hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
            reducedMotion = prefs[Keys.REDUCED_MOTION] ?: false,
            opaqueGlassFallback = prefs[Keys.OPAQUE_GLASS] ?: false,
            backupReminderDays = prefs[Keys.BACKUP_REMINDER_DAYS] ?: 30,
            lastBackupEpochMillis = prefs[Keys.LAST_BACKUP_MILLIS] ?: 0L,
            manualDefaultMode = prefs[Keys.MANUAL_DEFAULT_MODE]?.let {
                runCatching { ManualEntryDefaultMode.valueOf(it) }.getOrNull()
            } ?: ManualEntryDefaultMode.DURATION,
            onboardingDismissed = prefs[Keys.ONBOARDING_DISMISSED] ?: false,
            wrappedIncludeJournal = prefs[Keys.WRAPPED_INCLUDE_JOURNAL] ?: false,
            wrappedSelectedYear = prefs[Keys.WRAPPED_SELECTED_YEAR] ?: LocalDate.now().year,
            journalDraft = JournalDraft(
                title = prefs[Keys.DRAFT_TITLE] ?: "",
                body = prefs[Keys.DRAFT_BODY] ?: "",
                gameId = draftGameIdRaw.takeIf { it > 0L }
            ),
            dashboardCards = decodeDashboardLayout(prefs[Keys.DASHBOARD_LAYOUT])
        )
    }

    suspend fun setThemeVariant(variant: ThemeVariant) {
        context.playoraDataStore.edit { it[Keys.THEME_VARIANT] = variant.name }
    }

    suspend fun setAccentPalette(palette: AccentPalette) {
        context.playoraDataStore.edit { it[Keys.ACCENT_PALETTE] = palette.name }
    }

    suspend fun setWeekStart(option: WeekStartOption) {
        context.playoraDataStore.edit { it[Keys.WEEK_START] = option.name }
    }

    suspend fun setTrackingPaused(paused: Boolean) {
        context.playoraDataStore.edit { it[Keys.TRACKING_PAUSED] = paused }
    }

    suspend fun setAchievementsEnabled(enabled: Boolean) {
        context.playoraDataStore.edit { it[Keys.ACHIEVEMENTS_ENABLED] = enabled }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        context.playoraDataStore.edit { it[Keys.HAPTICS_ENABLED] = enabled }
    }

    suspend fun setReducedMotion(enabled: Boolean) {
        context.playoraDataStore.edit { it[Keys.REDUCED_MOTION] = enabled }
    }

    suspend fun setOpaqueGlassFallback(enabled: Boolean) {
        context.playoraDataStore.edit { it[Keys.OPAQUE_GLASS] = enabled }
    }

    suspend fun setBackupReminderDays(days: Int) {
        context.playoraDataStore.edit { it[Keys.BACKUP_REMINDER_DAYS] = days }
    }

    suspend fun recordBackupTimestamp(epochMillis: Long) {
        context.playoraDataStore.edit { it[Keys.LAST_BACKUP_MILLIS] = epochMillis }
    }

    suspend fun setManualDefaultMode(mode: ManualEntryDefaultMode) {
        context.playoraDataStore.edit { it[Keys.MANUAL_DEFAULT_MODE] = mode.name }
    }

    suspend fun setOnboardingDismissed(dismissed: Boolean) {
        context.playoraDataStore.edit { it[Keys.ONBOARDING_DISMISSED] = dismissed }
    }

    suspend fun setWrappedIncludeJournal(include: Boolean) {
        context.playoraDataStore.edit { it[Keys.WRAPPED_INCLUDE_JOURNAL] = include }
    }

    suspend fun setWrappedSelectedYear(year: Int) {
        context.playoraDataStore.edit { it[Keys.WRAPPED_SELECTED_YEAR] = year }
    }

    suspend fun saveJournalDraft(title: String, body: String, gameId: Long?) {
        context.playoraDataStore.edit {
            it[Keys.DRAFT_TITLE] = title
            it[Keys.DRAFT_BODY] = body
            it[Keys.DRAFT_GAME_ID] = gameId ?: -1L
        }
    }

    suspend fun clearJournalDraft() {
        context.playoraDataStore.edit {
            it.remove(Keys.DRAFT_TITLE)
            it.remove(Keys.DRAFT_BODY)
            it.remove(Keys.DRAFT_GAME_ID)
        }
    }

    suspend fun saveDashboardCards(cards: List<DashboardCardConfig>) {
        context.playoraDataStore.edit { it[Keys.DASHBOARD_LAYOUT] = encodeDashboardLayout(cards) }
    }

    suspend fun resetAllPreferences() {
        context.playoraDataStore.edit { it.clear() }
    }

    fun encodeDashboardLayout(cards: List<DashboardCardConfig>): String =
        cards.distinctBy { it.id }.joinToString(",") {
            "${it.id.name}:${if (it.visible) "1" else "0"}:${if (it.compactMode) "1" else "0"}"
        }

    fun decodeDashboardLayout(raw: String?): List<DashboardCardConfig> {
        if (raw.isNullOrBlank()) return defaultDashboardCards()
        val seenIds = mutableSetOf<DashboardCardId>()
        val parsed = raw.split(",").mapNotNull { token ->
            val parts = token.split(":")
            if (parts.size < 2) return@mapNotNull null
            val id = runCatching { DashboardCardId.valueOf(parts[0]) }.getOrNull() ?: return@mapNotNull null
            if (!seenIds.add(id)) return@mapNotNull null
            val visible = parts[1] == "1"
            val compact = parts.getOrNull(2) == "1"
            DashboardCardConfig(id = id, visible = visible, compactMode = compact)
        }
        if (parsed.isEmpty()) return defaultDashboardCards()
        val missing = defaultDashboardCards().filter { it.id !in seenIds }
        return parsed + missing
    }
}
