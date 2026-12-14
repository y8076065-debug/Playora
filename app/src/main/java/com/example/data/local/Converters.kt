package com.example.data.local

import androidx.room.TypeConverter

class Converters {
    @TypeConverter
    fun fromSessionSource(value: SessionSource): String = value.name

    @TypeConverter
    fun toSessionSource(value: String): SessionSource =
        runCatching { SessionSource.valueOf(value) }.getOrDefault(SessionSource.MANUAL)

    @TypeConverter
    fun fromTrackingConfidence(value: TrackingConfidence): String = value.name

    @TypeConverter
    fun toTrackingConfidence(value: String): TrackingConfidence =
        runCatching { TrackingConfidence.valueOf(value) }.getOrDefault(TrackingConfidence.EXACT)

    @TypeConverter
    fun fromAdjustmentScope(value: AdjustmentScope): String = value.name

    @TypeConverter
    fun toAdjustmentScope(value: String): AdjustmentScope =
        runCatching { AdjustmentScope.valueOf(value) }.getOrDefault(AdjustmentScope.DATED)

    @TypeConverter
    fun fromCollectionStatus(value: CollectionStatus): String = value.name

    @TypeConverter
    fun toCollectionStatus(value: String): CollectionStatus =
        runCatching { CollectionStatus.valueOf(value) }.getOrDefault(CollectionStatus.BACKLOG)

    @TypeConverter
    fun fromProgressItemType(value: ProgressItemType): String = value.name

    @TypeConverter
    fun toProgressItemType(value: String): ProgressItemType =
        runCatching { ProgressItemType.valueOf(value) }.getOrDefault(ProgressItemType.CHAPTER)

    @TypeConverter
    fun fromGoalType(value: GoalType): String = value.name

    @TypeConverter
    fun toGoalType(value: String): GoalType =
        runCatching { GoalType.valueOf(value) }.getOrDefault(GoalType.CUSTOM_MILESTONE)

    @TypeConverter
    fun fromGoalStatus(value: GoalStatus): String = value.name

    @TypeConverter
    fun toGoalStatus(value: String): GoalStatus =
        runCatching { GoalStatus.valueOf(value) }.getOrDefault(GoalStatus.ACTIVE)
}
