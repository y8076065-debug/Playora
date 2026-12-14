package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class SessionSource(val label: String) {
    AUTOMATIC("Automatic"),
    MANUAL("Manual session")
}

enum class TrackingConfidence(val label: String) {
    EXACT("Verified"),
    ESTIMATED("Estimated"),
    USER_CORRECTED("Corrected")
}

enum class AdjustmentScope(val label: String) {
    LIFETIME_BASELINE("Lifetime baseline"),
    DATED("Specific date"),
    WEEK_PERIOD("Week period"),
    MONTH_PERIOD("Month period"),
    YEAR_PERIOD("Year period")
}

enum class CollectionStatus(val label: String) {
    BACKLOG("Backlog"),
    CURRENTLY_PLAYING("Currently Playing"),
    ON_HOLD("On Hold"),
    COMPLETED("Completed"),
    COMPLETED_100("100% Completed"),
    DROPPED("Dropped"),
    WISHLIST("Wishlist")
}

enum class ProgressItemType(val label: String) {
    MAIN_STORY("Main story"),
    CHAPTER("Chapter / Level"),
    SIDE_CONTENT("Side content"),
    COLLECTIBLE("Collectible"),
    ACHIEVEMENT("Achievement")
}

enum class GoalType(val label: String) {
    COMPLETE_GAME("Complete a game"),
    COMPLETION_PERCENT("Reach completion %"),
    FINISH_CHECKLIST("Finish checklist"),
    REDUCE_BACKLOG("Reduce backlog count"),
    COMPLETE_GAMES_COUNT("Complete N games"),
    WRITE_JOURNAL("Write journal entry"),
    CUSTOM_MILESTONE("Custom milestone"),
    PLAYTIME_TARGET("Optional playtime target")
}

enum class GoalStatus(val label: String) {
    ACTIVE("Active"),
    PAUSED("Paused"),
    COMPLETED("Completed"),
    ARCHIVED("Archived")
}

@Entity(
    tableName = "games",
    indices = [
        Index(value = ["packageName"]),
        Index(value = ["isArchived", "isFavourite"])
    ]
)
data class GameEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val packageName: String? = null,
    val category: String = "Other",
    val platform: String = "Android",
    val coverUri: String? = null,
    val accentColorHex: Long = 0xFF7967D8L,
    val notes: String = "",
    val isInstalled: Boolean = false,
    val isFavourite: Boolean = false,
    val isArchived: Boolean = false,
    val trackingEnabled: Boolean = true,
    val isDemo: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "play_sessions",
    foreignKeys = [
        ForeignKey(
            entity = GameEntity::class,
            parentColumns = ["id"],
            childColumns = ["gameId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["gameId", "startEpochMillis"]),
        Index(value = ["startEpochMillis"]),
        Index(value = ["isActive"])
    ]
)
data class PlaySessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val gameId: Long,
    val startEpochMillis: Long,
    val endEpochMillis: Long? = null,
    val durationSeconds: Long,
    val source: SessionSource,
    val confidence: TrackingConfidence = TrackingConfidence.EXACT,
    val timeZoneId: String,
    val isActive: Boolean = false,
    val monotonicStartMillis: Long? = null,
    val note: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "time_adjustments",
    foreignKeys = [
        ForeignKey(
            entity = GameEntity::class,
            parentColumns = ["id"],
            childColumns = ["gameId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["gameId", "scope"]),
        Index(value = ["periodStartEpochDay"])
    ]
)
data class TimeAdjustmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val gameId: Long,
    val scope: AdjustmentScope,
    val periodStartEpochDay: Long? = null,
    val periodEndEpochDay: Long? = null,
    val durationSeconds: Long,
    val note: String = "",
    val sourceLabel: String = "Manual import",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "tracking_checkpoint")
data class TrackingCheckpointEntity(
    @PrimaryKey val id: Int = 1,
    val lastProcessedEventMillis: Long = 0L,
    val lastSuccessfulCheckMillis: Long = 0L,
    val activePackageName: String? = null,
    val activeGameId: Long? = null,
    val activeSessionId: Long? = null,
    val lastStatusMessage: String = "Ready"
)

// ==================== PLAYORA 2.0 ENTITIES ====================

@Entity(
    tableName = "game_collection_metadata",
    foreignKeys = [
        ForeignKey(
            entity = GameEntity::class,
            parentColumns = ["id"],
            childColumns = ["gameId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class GameCollectionMetadataEntity(
    @PrimaryKey val gameId: Long,
    val collectionStatus: CollectionStatus = CollectionStatus.BACKLOG,
    val completionPercent: Int = 0,
    val personalRating: Float? = null,
    val developer: String = "",
    val publisher: String = "",
    val releaseYear: Int? = null,
    val description: String = "",
    val tagsCsv: String = "",
    val hasConventionalEnding: Boolean = true,
    val startedAtEpochDay: Long? = null,
    val completedAtEpochDay: Long? = null,
    val completionNotes: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "game_progress_items",
    foreignKeys = [
        ForeignKey(
            entity = GameEntity::class,
            parentColumns = ["id"],
            childColumns = ["gameId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["gameId", "sortOrder"])]
)
data class GameProgressItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val gameId: Long,
    val title: String,
    val itemType: ProgressItemType = ProgressItemType.CHAPTER,
    val isCompleted: Boolean = false,
    val sortOrder: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "journal_entries",
    foreignKeys = [
        ForeignKey(
            entity = GameEntity::class,
            parentColumns = ["id"],
            childColumns = ["gameId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["gameId"]),
        Index(value = ["entryTimestamp"]),
        Index(value = ["isPinned"])
    ]
)
data class JournalEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val gameId: Long? = null,
    val title: String,
    val body: String,
    val entryTimestamp: Long = System.currentTimeMillis(),
    val experienceTag: String = "",
    val personalRating: Float? = null,
    val tagsCsv: String = "",
    val localAttachmentPath: String? = null,
    val isPinned: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "game_goals",
    foreignKeys = [
        ForeignKey(
            entity = GameEntity::class,
            parentColumns = ["id"],
            childColumns = ["gameId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["gameId"]),
        Index(value = ["status"])
    ]
)
data class GameGoalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val description: String = "",
    val goalType: GoalType,
    val gameId: Long? = null,
    val targetValue: Int = 1,
    val currentManualValue: Int = 0,
    val startEpochDay: Long = java.time.LocalDate.now().toEpochDay(),
    val targetEpochDay: Long? = null,
    val status: GoalStatus = GoalStatus.ACTIVE,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "comparison_presets")
data class ComparisonPresetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val gameIdsCsv: String,
    val dateRangePreset: String = "ALL_TIME",
    val customStartEpochDay: Long? = null,
    val customEndEpochDay: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "widget_configurations")
data class WidgetConfigurationEntity(
    @PrimaryKey val appWidgetId: Int,
    val widgetType: String,
    val selectedGameId: Long? = null,
    val showSecondaryStat: Boolean = true,
    val updatedAt: Long = System.currentTimeMillis()
)
