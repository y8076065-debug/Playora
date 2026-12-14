package com.example.data.backup

import android.content.Context
import android.net.Uri
import com.example.data.local.AdjustmentScope
import com.example.data.local.CollectionStatus
import com.example.data.local.ComparisonPresetEntity
import com.example.data.local.GameCollectionMetadataEntity
import com.example.data.local.GameEntity
import com.example.data.local.GameGoalEntity
import com.example.data.local.GameProgressItemEntity
import com.example.data.local.GoalStatus
import com.example.data.local.GoalType
import com.example.data.local.JournalEntryEntity
import com.example.data.local.LocalAttachmentStorage
import com.example.data.local.PlaySessionEntity
import com.example.data.local.ProgressItemType
import com.example.data.local.SessionSource
import com.example.data.local.TimeAdjustmentEntity
import com.example.data.local.TrackingConfidence
import com.example.data.local.WidgetConfigurationEntity
import com.example.data.repo.PlayoraRepository
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.nio.charset.StandardCharsets
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import org.json.JSONArray
import org.json.JSONObject

data class AttachmentManifestItem(
    val relativePath: String,
    val sizeBytes: Long
)

data class BackupPayload(
    val schemaVersion: Int,
    val exportedAtEpochMillis: Long,
    val includesJournal: Boolean,
    val games: List<GameEntity>,
    val sessions: List<PlaySessionEntity>,
    val adjustments: List<TimeAdjustmentEntity>,
    val metadata: List<GameCollectionMetadataEntity> = emptyList(),
    val progressItems: List<GameProgressItemEntity> = emptyList(),
    val journalEntries: List<JournalEntryEntity> = emptyList(),
    val goals: List<GameGoalEntity> = emptyList(),
    val comparisonPresets: List<ComparisonPresetEntity> = emptyList(),
    val widgetConfigurations: List<WidgetConfigurationEntity> = emptyList(),
    val attachments: List<AttachmentManifestItem> = emptyList()
)

data class BackupImportPreview(
    val schemaVersion: Int,
    val exportedAtEpochMillis: Long,
    val includesJournal: Boolean,
    val gamesCount: Int,
    val sessionsCount: Int,
    val adjustmentsCount: Int,
    val metadataCount: Int,
    val progressItemsCount: Int,
    val journalEntriesCount: Int,
    val goalsCount: Int,
    val presetsCount: Int,
    val possibleDuplicateGames: Int,
    val possibleDuplicateSessions: Int,
    val payload: BackupPayload
)

object BackupExportManager {

    const val CURRENT_SCHEMA_VERSION = 2

    fun buildJsonBackup(
        games: List<GameEntity>,
        sessions: List<PlaySessionEntity>,
        adjustments: List<TimeAdjustmentEntity>,
        metadata: List<GameCollectionMetadataEntity> = emptyList(),
        progressItems: List<GameProgressItemEntity> = emptyList(),
        journalEntries: List<JournalEntryEntity> = emptyList(),
        goals: List<GameGoalEntity> = emptyList(),
        comparisonPresets: List<ComparisonPresetEntity> = emptyList(),
        widgetConfigs: List<WidgetConfigurationEntity> = emptyList(),
        includeJournal: Boolean = true,
        context: Context? = null
    ): String {
        val root = JSONObject().apply {
            put("app", "Playora")
            put("schemaVersion", CURRENT_SCHEMA_VERSION)
            put("exportedAtEpochMillis", System.currentTimeMillis())
            put("includesJournal", includeJournal)
        }

        val gamesArr = JSONArray()
        for (g in games) {
            gamesArr.put(
                JSONObject().apply {
                    put("id", g.id)
                    put("name", g.name)
                    put("packageName", g.packageName ?: JSONObject.NULL)
                    put("category", g.category)
                    put("platform", g.platform)
                    put("coverUri", g.coverUri ?: JSONObject.NULL)
                    put("accentColorHex", g.accentColorHex)
                    put("notes", g.notes)
                    put("isInstalled", g.isInstalled)
                    put("isFavourite", g.isFavourite)
                    put("isArchived", g.isArchived)
                    put("trackingEnabled", g.trackingEnabled)
                    put("isDemo", g.isDemo)
                    put("createdAt", g.createdAt)
                    put("updatedAt", g.updatedAt)
                }
            )
        }
        root.put("games", gamesArr)

        val sessionsArr = JSONArray()
        for (s in sessions) {
            sessionsArr.put(
                JSONObject().apply {
                    put("id", s.id)
                    put("gameId", s.gameId)
                    put("startEpochMillis", s.startEpochMillis)
                    put("endEpochMillis", s.endEpochMillis ?: JSONObject.NULL)
                    put("durationSeconds", s.durationSeconds)
                    put("source", s.source.name)
                    put("confidence", s.confidence.name)
                    put("timeZoneId", s.timeZoneId)
                    put("note", s.note ?: JSONObject.NULL)
                    put("createdAt", s.createdAt)
                    put("updatedAt", s.updatedAt)
                }
            )
        }
        root.put("sessions", sessionsArr)

        val adjArr = JSONArray()
        for (a in adjustments) {
            adjArr.put(
                JSONObject().apply {
                    put("id", a.id)
                    put("gameId", a.gameId)
                    put("scope", a.scope.name)
                    put("periodStartEpochDay", a.periodStartEpochDay ?: JSONObject.NULL)
                    put("periodEndEpochDay", a.periodEndEpochDay ?: JSONObject.NULL)
                    put("durationSeconds", a.durationSeconds)
                    put("note", a.note)
                    put("sourceLabel", a.sourceLabel)
                    put("createdAt", a.createdAt)
                    put("updatedAt", a.updatedAt)
                }
            )
        }
        root.put("adjustments", adjArr)

        val metaArr = JSONArray()
        for (m in metadata) {
            metaArr.put(
                JSONObject().apply {
                    put("gameId", m.gameId)
                    put("collectionStatus", m.collectionStatus.name)
                    put("completionPercent", m.completionPercent)
                    put("personalRating", m.personalRating ?: JSONObject.NULL)
                    put("developer", m.developer)
                    put("publisher", m.publisher)
                    put("releaseYear", m.releaseYear ?: JSONObject.NULL)
                    put("description", m.description)
                    put("tagsCsv", m.tagsCsv)
                    put("hasConventionalEnding", m.hasConventionalEnding)
                    put("startedAtEpochDay", m.startedAtEpochDay ?: JSONObject.NULL)
                    put("completedAtEpochDay", m.completedAtEpochDay ?: JSONObject.NULL)
                    put("completionNotes", m.completionNotes)
                    put("updatedAt", m.updatedAt)
                }
            )
        }
        root.put("gameCollectionMetadata", metaArr)

        val progressArr = JSONArray()
        for (p in progressItems) {
            progressArr.put(
                JSONObject().apply {
                    put("id", p.id)
                    put("gameId", p.gameId)
                    put("title", p.title)
                    put("itemType", p.itemType.name)
                    put("isCompleted", p.isCompleted)
                    put("sortOrder", p.sortOrder)
                    put("createdAt", p.createdAt)
                    put("updatedAt", p.updatedAt)
                }
            )
        }
        root.put("gameProgressItems", progressArr)

        val journalArr = JSONArray()
        if (includeJournal) {
            for (j in journalEntries) {
                journalArr.put(
                    JSONObject().apply {
                        put("id", j.id)
                        put("gameId", j.gameId ?: JSONObject.NULL)
                        put("title", j.title)
                        put("body", j.body)
                        put("entryTimestamp", j.entryTimestamp)
                        put("experienceTag", j.experienceTag)
                        put("personalRating", j.personalRating ?: JSONObject.NULL)
                        put("tagsCsv", j.tagsCsv)
                        put("localAttachmentPath", j.localAttachmentPath ?: JSONObject.NULL)
                        put("isPinned", j.isPinned)
                        put("createdAt", j.createdAt)
                        put("updatedAt", j.updatedAt)
                    }
                )
            }
        }
        root.put("journalEntries", journalArr)

        val goalsArr = JSONArray()
        for (goal in goals) {
            goalsArr.put(
                JSONObject().apply {
                    put("id", goal.id)
                    put("title", goal.title)
                    put("description", goal.description)
                    put("goalType", goal.goalType.name)
                    put("gameId", goal.gameId ?: JSONObject.NULL)
                    put("targetValue", goal.targetValue)
                    put("currentManualValue", goal.currentManualValue)
                    put("startEpochDay", goal.startEpochDay)
                    put("targetEpochDay", goal.targetEpochDay ?: JSONObject.NULL)
                    put("status", goal.status.name)
                    put("createdAt", goal.createdAt)
                    put("updatedAt", goal.updatedAt)
                }
            )
        }
        root.put("gameGoals", goalsArr)

        val presetsArr = JSONArray()
        for (preset in comparisonPresets) {
            presetsArr.put(
                JSONObject().apply {
                    put("id", preset.id)
                    put("name", preset.name)
                    put("gameIdsCsv", preset.gameIdsCsv)
                    put("dateRangePreset", preset.dateRangePreset)
                    put("customStartEpochDay", preset.customStartEpochDay ?: JSONObject.NULL)
                    put("customEndEpochDay", preset.customEndEpochDay ?: JSONObject.NULL)
                    put("createdAt", preset.createdAt)
                    put("updatedAt", preset.updatedAt)
                }
            )
        }
        root.put("comparisonPresets", presetsArr)

        val widgetsArr = JSONArray()
        for (w in widgetConfigs) {
            widgetsArr.put(
                JSONObject().apply {
                    put("appWidgetId", w.appWidgetId)
                    put("widgetType", w.widgetType)
                    put("selectedGameId", w.selectedGameId ?: JSONObject.NULL)
                    put("showSecondaryStat", w.showSecondaryStat)
                    put("updatedAt", w.updatedAt)
                }
            )
        }
        root.put("widgetConfigurations", widgetsArr)

        val attachArr = JSONArray()
        val candidatePaths = buildSet {
            games.mapNotNullTo(this) { it.coverUri }
            if (includeJournal) {
                journalEntries.mapNotNullTo(this) { it.localAttachmentPath }
            }
        }
        for (path in candidatePaths) {
            if (context != null && !LocalAttachmentStorage.isSafeAppControlledPath(context, path)) continue
            val file = File(path)
            if (file.exists() && file.isFile) {
                attachArr.put(
                    JSONObject().apply {
                        put("relativePath", path)
                        put("sizeBytes", file.length())
                    }
                )
            }
        }
        root.put("attachments", attachArr)

        return root.toString(2)
    }

    fun buildCsvExport(
        games: List<GameEntity>,
        sessions: List<PlaySessionEntity>,
        adjustments: List<TimeAdjustmentEntity>,
        metadata: List<GameCollectionMetadataEntity> = emptyList()
    ): String {
        val gameMap = games.associateBy { it.id }
        val metaMap = metadata.associateBy { it.gameId }
        val sb = StringBuilder()

        fun esc(v: String?): String {
            val raw = v ?: ""
            val escaped = raw.replace("\"", "\"\"")
            return "\"$escaped\""
        }

        sb.appendLine("# PLAYORA OFFLINE EXPORT (SCHEMA v$CURRENT_SCHEMA_VERSION)")
        sb.appendLine("record_type,game_id,game_name,package_name,category,platform,source_or_scope,start_iso,end_iso,duration_seconds,confidence,timezone,period_start_day,period_end_day,collection_status,completion_percent,rating,note")

        for (g in games) {
            val m = metaMap[g.id]
            sb.appendLine(
                listOf(
                    "GAME",
                    g.id.toString(),
                    esc(g.name),
                    esc(g.packageName),
                    esc(g.category),
                    esc(g.platform),
                    if (g.isArchived) "ARCHIVED" else "ACTIVE",
                    Instant.ofEpochMilli(g.createdAt).toString(),
                    "",
                    "0",
                    "",
                    "",
                    "",
                    "",
                    m?.collectionStatus?.name ?: CollectionStatus.BACKLOG.name,
                    (m?.completionPercent ?: 0).toString(),
                    m?.personalRating?.toString() ?: "",
                    esc(g.notes)
                ).joinToString(",")
            )
        }

        for (s in sessions) {
            val g = gameMap[s.gameId]
            sb.appendLine(
                listOf(
                    "SESSION",
                    s.gameId.toString(),
                    esc(g?.name ?: "Unknown Game"),
                    esc(g?.packageName),
                    esc(g?.category),
                    esc(g?.platform),
                    s.source.name,
                    Instant.ofEpochMilli(s.startEpochMillis).toString(),
                    s.endEpochMillis?.let { Instant.ofEpochMilli(it).toString() } ?: "",
                    s.durationSeconds.toString(),
                    s.confidence.name,
                    esc(s.timeZoneId),
                    "",
                    "",
                    "",
                    "",
                    "",
                    esc(s.note)
                ).joinToString(",")
            )
        }

        for (a in adjustments) {
            val g = gameMap[a.gameId]
            sb.appendLine(
                listOf(
                    "ADJUSTMENT",
                    a.gameId.toString(),
                    esc(g?.name ?: "Unknown Game"),
                    esc(g?.packageName),
                    esc(g?.category),
                    esc(g?.platform),
                    a.scope.name,
                    Instant.ofEpochMilli(a.createdAt).toString(),
                    "",
                    a.durationSeconds.toString(),
                    esc(a.sourceLabel),
                    "",
                    a.periodStartEpochDay?.toString() ?: "",
                    a.periodEndEpochDay?.toString() ?: "",
                    "",
                    "",
                    "",
                    esc(a.note)
                ).joinToString(",")
            )
        }

        return sb.toString()
    }

    fun buildJournalTextExport(
        entries: List<JournalEntryEntity>,
        games: List<GameEntity>
    ): String {
        val gameMap = games.associateBy { it.id }
        val fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneId.systemDefault())
        val sb = StringBuilder()
        sb.appendLine("PLAYORA GAMING JOURNAL (OFFLINE EXPORT)")
        sb.appendLine("=".repeat(44))
        sb.appendLine()
        for (e in entries) {
            val gameName = e.gameId?.let { gameMap[it]?.name } ?: "General"
            sb.appendLine("[${fmt.format(Instant.ofEpochMilli(e.entryTimestamp))}] ${e.title}")
            sb.appendLine("Game: $gameName" + (if (e.experienceTag.isNotBlank()) " · Experience: ${e.experienceTag}" else "") +
                (e.personalRating?.let { " · Rating: $it/10" } ?: ""))
            if (e.tagsCsv.isNotBlank()) {
                sb.appendLine("Tags: ${e.tagsCsv}")
            }
            sb.appendLine(e.body)
            sb.appendLine("-".repeat(44))
            sb.appendLine()
        }
        return sb.toString()
    }

    fun buildJournalCsvExport(
        entries: List<JournalEntryEntity>,
        games: List<GameEntity>
    ): String {
        val gameMap = games.associateBy { it.id }
        fun esc(v: String?): String = "\"${(v ?: "").replace("\"", "\"\"")}\""
        val sb = StringBuilder()
        sb.appendLine("id,timestamp_iso,game_name,title,experience_tag,rating,tags,pinned,body")
        for (e in entries) {
            sb.appendLine(
                listOf(
                    e.id.toString(),
                    Instant.ofEpochMilli(e.entryTimestamp).toString(),
                    esc(e.gameId?.let { gameMap[it]?.name } ?: "General"),
                    esc(e.title),
                    esc(e.experienceTag),
                    e.personalRating?.toString() ?: "",
                    esc(e.tagsCsv),
                    e.isPinned.toString(),
                    esc(e.body)
                ).joinToString(",")
            )
        }
        return sb.toString()
    }

    fun parseAndValidateJson(
        rawJson: String,
        existingGames: List<GameEntity>,
        existingSessions: List<PlaySessionEntity>,
        context: Context? = null
    ): Result<BackupImportPreview> = runCatching {
        val root = JSONObject(rawJson)
        val appTag = root.optString("app", "")
        if (appTag.isNotEmpty() && appTag != "Playora") {
            throw IllegalArgumentException("This JSON file is not a Playora backup.")
        }
        val schemaVersion = root.optInt("schemaVersion", -1)
        if (schemaVersion <= 0 || schemaVersion > CURRENT_SCHEMA_VERSION) {
            throw IllegalArgumentException("Unsupported backup schema version: $schemaVersion.")
        }
        val exportedAt = root.optLong("exportedAtEpochMillis", System.currentTimeMillis())
        val includesJournal = root.optBoolean("includesJournal", true)

        val gamesArr = root.getJSONArray("games")
        val games = mutableListOf<GameEntity>()
        for (i in 0 until gamesArr.length()) {
            val obj = gamesArr.getJSONObject(i)
            val name = obj.getString("name").trim()
            if (name.isEmpty()) throw IllegalArgumentException("Backup contains a game with an empty name.")
            val rawCover = if (obj.isNull("coverUri")) null else obj.optString("coverUri").takeIf { it.isNotBlank() }
            val validatedCover = validateCoverPath(context, rawCover)
            games.add(
                GameEntity(
                    id = obj.getLong("id"),
                    name = name,
                    packageName = if (obj.isNull("packageName")) null else obj.optString("packageName").takeIf { it.isNotBlank() },
                    category = obj.optString("category", "Other"),
                    platform = obj.optString("platform", "Android"),
                    coverUri = validatedCover,
                    accentColorHex = obj.optLong("accentColorHex", 0xFF806CE0L),
                    notes = obj.optString("notes", ""),
                    isInstalled = obj.optBoolean("isInstalled", false),
                    isFavourite = obj.optBoolean("isFavourite", false),
                    isArchived = obj.optBoolean("isArchived", false),
                    trackingEnabled = obj.optBoolean("trackingEnabled", false),
                    isDemo = obj.optBoolean("isDemo", false),
                    createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                    updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
                )
            )
        }

        val sessionsArr = root.getJSONArray("sessions")
        val sessions = mutableListOf<PlaySessionEntity>()
        for (i in 0 until sessionsArr.length()) {
            val obj = sessionsArr.getJSONObject(i)
            val duration = obj.getLong("durationSeconds")
            if (duration < 0L) throw IllegalArgumentException("Backup contains a negative session duration.")
            sessions.add(
                PlaySessionEntity(
                    id = obj.getLong("id"),
                    gameId = obj.getLong("gameId"),
                    startEpochMillis = obj.getLong("startEpochMillis"),
                    endEpochMillis = if (obj.isNull("endEpochMillis")) null else obj.optLong("endEpochMillis"),
                    durationSeconds = duration,
                    source = runCatching { SessionSource.valueOf(obj.optString("source", "MANUAL")) }
                        .getOrDefault(SessionSource.MANUAL),
                    confidence = runCatching { TrackingConfidence.valueOf(obj.optString("confidence", "EXACT")) }
                        .getOrDefault(TrackingConfidence.EXACT),
                    timeZoneId = obj.optString("timeZoneId", "UTC"),
                    isActive = false,
                    note = if (obj.isNull("note")) null else obj.optString("note").takeIf { it.isNotBlank() },
                    createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                    updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
                )
            )
        }

        val adjArr = root.optJSONArray("adjustments") ?: JSONArray()
        val adjustments = mutableListOf<TimeAdjustmentEntity>()
        for (i in 0 until adjArr.length()) {
            val obj = adjArr.getJSONObject(i)
            val duration = obj.getLong("durationSeconds")
            if (duration < 0L) throw IllegalArgumentException("Backup contains a negative adjustment duration.")
            adjustments.add(
                TimeAdjustmentEntity(
                    id = obj.getLong("id"),
                    gameId = obj.getLong("gameId"),
                    scope = runCatching { AdjustmentScope.valueOf(obj.optString("scope", "DATED")) }
                        .getOrDefault(AdjustmentScope.DATED),
                    periodStartEpochDay = if (obj.isNull("periodStartEpochDay")) null else obj.optLong("periodStartEpochDay"),
                    periodEndEpochDay = if (obj.isNull("periodEndEpochDay")) null else obj.optLong("periodEndEpochDay"),
                    durationSeconds = duration,
                    note = obj.optString("note", ""),
                    sourceLabel = obj.optString("sourceLabel", "Backup restore"),
                    createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                    updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
                )
            )
        }

        // Version 2 sections (gracefully empty for schemaVersion == 1)
        val metaArr = root.optJSONArray("gameCollectionMetadata") ?: JSONArray()
        val metadata = mutableListOf<GameCollectionMetadataEntity>()
        for (i in 0 until metaArr.length()) {
            val obj = metaArr.getJSONObject(i)
            metadata.add(
                GameCollectionMetadataEntity(
                    gameId = obj.getLong("gameId"),
                    collectionStatus = runCatching {
                        CollectionStatus.valueOf(obj.optString("collectionStatus", "BACKLOG"))
                    }.getOrDefault(CollectionStatus.BACKLOG),
                    completionPercent = obj.optInt("completionPercent", 0).coerceIn(0, 100),
                    personalRating = if (obj.isNull("personalRating")) null else obj.optDouble("personalRating").toFloat(),
                    developer = obj.optString("developer", ""),
                    publisher = obj.optString("publisher", ""),
                    releaseYear = if (obj.isNull("releaseYear")) null else obj.optInt("releaseYear"),
                    description = obj.optString("description", ""),
                    tagsCsv = obj.optString("tagsCsv", ""),
                    hasConventionalEnding = obj.optBoolean("hasConventionalEnding", true),
                    startedAtEpochDay = if (obj.isNull("startedAtEpochDay")) null else obj.optLong("startedAtEpochDay"),
                    completedAtEpochDay = if (obj.isNull("completedAtEpochDay")) null else obj.optLong("completedAtEpochDay"),
                    completionNotes = obj.optString("completionNotes", ""),
                    updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
                )
            )
        }

        val progArr = root.optJSONArray("gameProgressItems") ?: JSONArray()
        val progressItems = mutableListOf<GameProgressItemEntity>()
        for (i in 0 until progArr.length()) {
            val obj = progArr.getJSONObject(i)
            progressItems.add(
                GameProgressItemEntity(
                    id = obj.optLong("id", 0L),
                    gameId = obj.getLong("gameId"),
                    title = obj.getString("title"),
                    itemType = runCatching {
                        ProgressItemType.valueOf(obj.optString("itemType", "CHAPTER"))
                    }.getOrDefault(ProgressItemType.CHAPTER),
                    isCompleted = obj.optBoolean("isCompleted", false),
                    sortOrder = obj.optInt("sortOrder", i),
                    createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                    updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
                )
            )
        }

        val journalArr = root.optJSONArray("journalEntries") ?: JSONArray()
        val journals = mutableListOf<JournalEntryEntity>()
        for (i in 0 until journalArr.length()) {
            val obj = journalArr.getJSONObject(i)
            val rawPath = if (obj.isNull("localAttachmentPath")) null else obj.optString("localAttachmentPath").takeIf { it.isNotBlank() }
            journals.add(
                JournalEntryEntity(
                    id = obj.optLong("id", 0L),
                    gameId = if (obj.isNull("gameId")) null else obj.optLong("gameId"),
                    title = obj.optString("title", "Journal entry"),
                    body = obj.optString("body", ""),
                    entryTimestamp = obj.optLong("entryTimestamp", System.currentTimeMillis()),
                    experienceTag = obj.optString("experienceTag", ""),
                    personalRating = if (obj.isNull("personalRating")) null else obj.optDouble("personalRating").toFloat(),
                    tagsCsv = obj.optString("tagsCsv", ""),
                    localAttachmentPath = validateCoverPath(context, rawPath),
                    isPinned = obj.optBoolean("isPinned", false),
                    createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                    updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
                )
            )
        }

        val goalsArr = root.optJSONArray("gameGoals") ?: JSONArray()
        val goals = mutableListOf<GameGoalEntity>()
        for (i in 0 until goalsArr.length()) {
            val obj = goalsArr.getJSONObject(i)
            goals.add(
                GameGoalEntity(
                    id = obj.optLong("id", 0L),
                    title = obj.getString("title"),
                    description = obj.optString("description", ""),
                    goalType = runCatching {
                        GoalType.valueOf(obj.optString("goalType", "CUSTOM_MILESTONE"))
                    }.getOrDefault(GoalType.CUSTOM_MILESTONE),
                    gameId = if (obj.isNull("gameId")) null else obj.optLong("gameId"),
                    targetValue = obj.optInt("targetValue", 1).coerceAtLeast(1),
                    currentManualValue = obj.optInt("currentManualValue", 0).coerceAtLeast(0),
                    startEpochDay = obj.optLong("startEpochDay", 0L),
                    targetEpochDay = if (obj.isNull("targetEpochDay")) null else obj.optLong("targetEpochDay"),
                    status = runCatching {
                        GoalStatus.valueOf(obj.optString("status", "ACTIVE"))
                    }.getOrDefault(GoalStatus.ACTIVE),
                    createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                    updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
                )
            )
        }

        val presetsArr = root.optJSONArray("comparisonPresets") ?: JSONArray()
        val presets = mutableListOf<ComparisonPresetEntity>()
        for (i in 0 until presetsArr.length()) {
            val obj = presetsArr.getJSONObject(i)
            presets.add(
                ComparisonPresetEntity(
                    id = obj.optLong("id", 0L),
                    name = obj.getString("name"),
                    gameIdsCsv = obj.optString("gameIdsCsv", ""),
                    dateRangePreset = obj.optString("dateRangePreset", "ALL_TIME"),
                    customStartEpochDay = if (obj.isNull("customStartEpochDay")) null else obj.optLong("customStartEpochDay"),
                    customEndEpochDay = if (obj.isNull("customEndEpochDay")) null else obj.optLong("customEndEpochDay"),
                    createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                    updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
                )
            )
        }

        val widgetsArr = root.optJSONArray("widgetConfigurations") ?: JSONArray()
        val widgetConfigs = mutableListOf<WidgetConfigurationEntity>()
        for (i in 0 until widgetsArr.length()) {
            val obj = widgetsArr.getJSONObject(i)
            widgetConfigs.add(
                WidgetConfigurationEntity(
                    appWidgetId = obj.getInt("appWidgetId"),
                    widgetType = obj.optString("widgetType", "FAVOURITE_GAME"),
                    selectedGameId = if (obj.isNull("selectedGameId")) null else obj.optLong("selectedGameId"),
                    showSecondaryStat = obj.optBoolean("showSecondaryStat", true),
                    updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
                )
            )
        }

        val attachArr = root.optJSONArray("attachments") ?: JSONArray()
        val attachments = mutableListOf<AttachmentManifestItem>()
        for (i in 0 until attachArr.length()) {
            val obj = attachArr.getJSONObject(i)
            val size = obj.optLong("sizeBytes", 0L)
            if (size in 0L..(15L * 1024L * 1024L)) {
                attachments.add(
                    AttachmentManifestItem(
                        relativePath = obj.optString("relativePath", ""),
                        sizeBytes = size
                    )
                )
            }
        }

        val dupGames = games.count { g ->
            existingGames.any { eg ->
                (!g.packageName.isNullOrBlank() && eg.packageName == g.packageName) ||
                    eg.name.equals(g.name, ignoreCase = true)
            }
        }
        val dupSessions = sessions.count { s ->
            existingSessions.any { es ->
                kotlin.math.abs(es.startEpochMillis - s.startEpochMillis) <= 5_000L &&
                    es.durationSeconds == s.durationSeconds
            }
        }

        BackupImportPreview(
            schemaVersion = schemaVersion,
            exportedAtEpochMillis = exportedAt,
            includesJournal = includesJournal,
            gamesCount = games.size,
            sessionsCount = sessions.size,
            adjustmentsCount = adjustments.size,
            metadataCount = metadata.size,
            progressItemsCount = progressItems.size,
            journalEntriesCount = journals.size,
            goalsCount = goals.size,
            presetsCount = presets.size,
            possibleDuplicateGames = dupGames,
            possibleDuplicateSessions = dupSessions,
            payload = BackupPayload(
                schemaVersion = schemaVersion,
                exportedAtEpochMillis = exportedAt,
                includesJournal = includesJournal,
                games = games,
                sessions = sessions,
                adjustments = adjustments,
                metadata = metadata,
                progressItems = progressItems,
                journalEntries = journals,
                goals = goals,
                comparisonPresets = presets,
                widgetConfigurations = widgetConfigs,
                attachments = attachments
            )
        )
    }

    private fun validateCoverPath(context: Context?, rawPath: String?): String? {
        if (rawPath.isNullOrBlank()) return null
        if (rawPath.contains("..")) return null
        return if (context == null || !rawPath.startsWith("/")) {
            rawPath
        } else {
            if (LocalAttachmentStorage.isSafeAppControlledPath(context, rawPath)) rawPath else null
        }
    }

    fun writeTextToUri(context: Context, uri: Uri, content: String): Result<Unit> = runCatching {
        context.contentResolver.openOutputStream(uri)?.use { out ->
            OutputStreamWriter(out, StandardCharsets.UTF_8).use { writer ->
                writer.write(content)
            }
        } ?: error("Unable to open destination file.")
    }

    fun readTextFromUri(context: Context, uri: Uri): Result<String> = runCatching {
        context.contentResolver.openInputStream(uri)?.use { input ->
            BufferedReader(InputStreamReader(input, StandardCharsets.UTF_8)).use { reader ->
                reader.readText()
            }
        } ?: error("Unable to read selected file.")
    }

    suspend fun applyImport(
        repository: PlayoraRepository,
        preview: BackupImportPreview,
        replaceExisting: Boolean
    ): Result<String> = runCatching {
        val p = preview.payload
        if (replaceExisting) {
            repository.replaceAllData(
                games = p.games,
                sessions = p.sessions,
                adjustments = p.adjustments,
                metadata = p.metadata,
                progressItems = p.progressItems,
                journalEntries = p.journalEntries,
                goals = p.goals,
                presets = p.comparisonPresets,
                widgetConfigs = p.widgetConfigurations
            )
            "Restored ${p.games.size} games, ${p.sessions.size} sessions, ${p.adjustments.size} adjustments" +
                (if (p.journalEntries.isNotEmpty()) ", and ${p.journalEntries.size} journal entries" else "") +
                "."
        } else {
            val (addedGames, addedRecords) = repository.mergeImportedData(
                games = p.games,
                sessions = p.sessions,
                adjustments = p.adjustments,
                metadata = p.metadata,
                progressItems = p.progressItems,
                journalEntries = p.journalEntries,
                goals = p.goals,
                presets = p.comparisonPresets
            )
            "Merged $addedGames new games and $addedRecords new records (skipped duplicates)."
        }
    }
}
