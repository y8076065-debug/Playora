package com.example.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.time.AnnualWrappedReport
import com.example.domain.time.TimeFormatter
import com.example.domain.time.WrappedEngine
import com.example.ui.PlayoraMainState
import com.example.ui.components.BarDatum
import com.example.ui.components.GlassEmptyState
import com.example.ui.components.GlassFilterChip
import com.example.ui.components.GlassMetricCard
import com.example.ui.components.GlassSectionHeader
import com.example.ui.components.PlayoraGlassCard
import com.example.ui.components.PlaytimeBarChart
import com.example.ui.theme.LocalPlayoraExtended
import java.io.ByteArrayOutputStream
import java.time.format.TextStyle
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun WrappedScreen(
    state: PlayoraMainState,
    onBack: () -> Unit,
    onSelectYear: (Int) -> Unit,
    onSetIncludeJournal: (Boolean) -> Unit,
    onOpenGameProfile: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val ext = LocalPlayoraExtended.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val availableYears = remember(state.games, state.sessions, state.adjustments, state.today) {
        WrappedEngine.availableYears(state.games, state.sessions, state.adjustments, state.today)
    }
    val selectedYear = if (state.preferences.wrappedSelectedYear in availableYears) {
        state.preferences.wrappedSelectedYear
    } else {
        availableYears.firstOrNull() ?: state.today.year
    }

    val report = remember(
        selectedYear,
        state.games,
        state.sessions,
        state.adjustments,
        state.metadataMap,
        state.journalEntries,
        state.preferences.wrappedIncludeJournal,
        state.today
    ) {
        WrappedEngine.computeAnnualWrapped(
            year = selectedYear,
            games = state.games,
            sessions = state.sessions,
            adjustments = state.adjustments,
            metadataMap = state.metadataMap,
            journalEntries = state.journalEntries,
            includeJournalHighlights = state.preferences.wrappedIncludeJournal,
            today = state.today
        )
    }

    var exportStatus by remember { mutableStateOf<String?>(null) }

    val saveCardLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/png")
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val ok = saveWrappedShareCardPng(context, uri, report)
                exportStatus = if (ok) {
                    "Saved Playora $selectedYear share card PNG locally."
                } else {
                    "Could not save PNG share card."
                }
            }
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("wrapped_screen_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "wrapped_topbar") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("wrapped_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                    Spacer(Modifier.width(4.dp))
                    Column {
                        Text("Playora Wrapped", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            "Offline annual recap computed on-device",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Year switcher & privacy opt-in toggle
        item(key = "wrapped_controls") {
            PlayoraGlassCard {
                Text("Select year", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    availableYears.forEach { yr ->
                        GlassFilterChip(
                            selected = yr == selectedYear,
                            onClick = { onSelectYear(yr) },
                            label = "$yr"
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                HorizontalDivider(color = ext.divider)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Include journal highlights", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Private journal entries stay excluded unless you turn this on.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = state.preferences.wrappedIncludeJournal,
                        onCheckedChange = onSetIncludeJournal
                    )
                }
            }
        }

        if (report.isPartialYear) {
            item(key = "wrapped_partial_notice") {
                PlayoraGlassCard(containerColor = ext.softCyan) {
                    Text(
                        text = report.coverageDescription,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        if (!report.hasAnyData) {
            item(key = "wrapped_empty") {
                GlassEmptyState(
                    icon = Icons.Rounded.AutoAwesome,
                    title = "No $selectedYear data yet",
                    message = "Log or track gaming sessions in $selectedYear to build your Playora Wrapped recap."
                )
            }
        } else {
            val pages = buildList {
                add("hero")
                add("top_games")
                add("habits")
                add("timeline")
                if (state.preferences.wrappedIncludeJournal && report.journalHighlights.isNotEmpty()) {
                    add("journal")
                }
            }

            item(key = "wrapped_pager") {
                val pagerState = rememberPagerState(pageCount = { pages.size })
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    HorizontalPager(
                        state = pagerState,
                        pageSpacing = 12.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) { pageIdx ->
                        when (pages[pageIdx]) {
                            "hero" -> WrappedHeroPage(report = report)
                            "top_games" -> WrappedTopGamesPage(report = report, onOpenGameProfile = onOpenGameProfile)
                            "habits" -> WrappedHabitsPage(report = report)
                            "timeline" -> WrappedTimelinePage(report = report)
                            "journal" -> WrappedJournalPage(report = report)
                        }
                    }

                    // Pager indicator dots
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        repeat(pages.size) { idx ->
                            val selected = pagerState.currentPage == idx
                            Box(
                                modifier = Modifier
                                    .padding(horizontal = 4.dp)
                                    .size(if (selected) 10.dp else 7.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (selected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)
                                    )
                            )
                        }
                    }
                }
            }

            item(key = "wrapped_export_card") {
                PlayoraGlassCard {
                    GlassSectionHeader(
                        title = "Export local summary card",
                        subtitle = "Generates a PNG card directly on your device—no journal text is included unless opted in above."
                    )
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = { saveCardLauncher.launch("playora_wrapped_${report.year}.png") },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Save Share Card (PNG)")
                    }
                    exportStatus?.let { msg ->
                        Spacer(Modifier.height(8.dp))
                        Text(msg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
}

@Composable
private fun WrappedHeroPage(report: AnnualWrappedReport) {
    val ext = LocalPlayoraExtended.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(ext.softLavender, ext.skyBlue, ext.softCyan)))
            .padding(22.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = if (report.isPartialYear) "PLAYORA WRAPPED ${report.year} · YEAR TO DATE" else "PLAYORA WRAPPED ${report.year}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = TimeFormatter.formatFull(report.totalSeconds),
                style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "${report.gamesPlayedCount} games played · ${report.totalSessions} sessions · ${report.completedGamesCount} completed",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            report.yearOverYearDeltaSeconds?.let { delta ->
                val sign = if (delta >= 0L) "+" else "-"
                val absFmt = TimeFormatter.formatCompact(kotlin.math.abs(delta))
                Text(
                    text = "Compared to ${report.year - 1}: $sign$absFmt",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Text(
                text = "Swipe cards left/right to explore →",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun WrappedTopGamesPage(
    report: AnnualWrappedReport,
    onOpenGameProfile: (Long) -> Unit
) {
    val ext = LocalPlayoraExtended.current
    PlayoraGlassCard {
        GlassSectionHeader(title = "Top games of ${report.year}", subtitle = "Ranked by recorded ${report.year} time")
        Spacer(Modifier.height(10.dp))
        if (report.topFiveGames.isEmpty()) {
            Text("No game playtime recorded in ${report.year}.", style = MaterialTheme.typography.bodyMedium)
        } else {
            report.topFiveGames.forEachIndexed { idx, rank ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(if (idx == 0) ext.peach else MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("${idx + 1}", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(rank.game.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            "${rank.game.category} · ${rank.sessionCount} sessions",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        TimeFormatter.formatCompact(rank.totalSeconds),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun WrappedHabitsPage(report: AnnualWrappedReport) {
    val ext = LocalPlayoraExtended.current
    PlayoraGlassCard {
        GlassSectionHeader(title = "Highlights & habits", subtitle = "Your ${report.year} rhythms")
        Spacer(Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GlassMetricCard(
                label = "Top genre",
                value = report.favouriteGenre ?: "—",
                sublabel = if (report.favouriteGenreSeconds > 0L) TimeFormatter.formatCompact(report.favouriteGenreSeconds) else null,
                tint = ext.softLavender,
                modifier = Modifier.weight(1f)
            )
            GlassMetricCard(
                label = "Peak month",
                value = report.mostActiveMonth?.label ?: "—",
                sublabel = report.mostActiveMonth?.let { TimeFormatter.formatCompact(it.seconds) },
                tint = ext.skyBlue,
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GlassMetricCard(
                label = "Active weekday",
                value = report.mostActiveWeekday?.getDisplayName(TextStyle.FULL, Locale.getDefault()) ?: "—",
                tint = ext.softCyan,
                modifier = Modifier.weight(1f)
            )
            GlassMetricCard(
                label = "Longest session",
                value = TimeFormatter.formatCompact(report.longestSessionSeconds),
                sublabel = report.longestSessionGameName,
                tint = ext.peach,
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Library growth: +${report.newGamesAddedCount} added · ${report.completedGamesCount} completed",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun WrappedTimelinePage(report: AnnualWrappedReport) {
    PlayoraGlassCard {
        GlassSectionHeader(title = "Monthly timeline (${report.year})", subtitle = "Dated sessions & adjustments")
        Spacer(Modifier.height(10.dp))
        val bars = remember(report.monthlyTimeline) {
            report.monthlyTimeline.map {
                BarDatum(
                    label = it.label.take(1),
                    fullLabel = "${it.label} ${report.year}",
                    seconds = it.seconds
                )
            }
        }
        PlaytimeBarChart(bars = bars)
    }
}

@Composable
private fun WrappedJournalPage(report: AnnualWrappedReport) {
    val ext = LocalPlayoraExtended.current
    PlayoraGlassCard(containerColor = ext.softLavender) {
        GlassSectionHeader(title = "Journal highlights", subtitle = "Opt-in memories from ${report.year}")
        Spacer(Modifier.height(10.dp))
        report.journalHighlights.forEach { entry ->
            Column(modifier = Modifier.padding(vertical = 5.dp)) {
                Text(entry.title, style = MaterialTheme.typography.titleSmall)
                if (entry.body.isNotBlank()) {
                    Text(
                        entry.body,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

private suspend fun saveWrappedShareCardPng(
    context: Context,
    uri: Uri,
    report: AnnualWrappedReport
): Boolean = withContext(Dispatchers.IO) {
    runCatching {
        val width = 1080
        val height = 1350
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Warm light-glass gradient card background
        val bgPaint = Paint().apply { color = android.graphics.Color.parseColor("#F7F6F3") }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.parseColor("#FFFFFF") }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#E5E2ED")
            style = Paint.Style.STROKE
            strokeWidth = 4f
        }
        val rect = RectF(64f, 64f, width - 64f, height - 64f)
        canvas.drawRoundRect(rect, 48f, 48f, cardPaint)
        canvas.drawRoundRect(rect, 48f, 48f, borderPaint)

        val headerAccent = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.parseColor("#806CE0") }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#1D1B29")
            textSize = 54f
            isFakeBoldText = true
        }
        val heroPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#806CE0")
            textSize = 96f
            isFakeBoldText = true
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#6A6879")
            textSize = 36f
        }
        val rowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#1D1B29")
            textSize = 40f
        }

        canvas.drawText(
            if (report.isPartialYear) "PLAYORA WRAPPED ${report.year} (YTD)" else "PLAYORA WRAPPED ${report.year}",
            120f,
            180f,
            headerAccent.apply { textSize = 32f; isFakeBoldText = true }
        )
        canvas.drawText(TimeFormatter.formatFull(report.totalSeconds), 120f, 300f, heroPaint)
        canvas.drawText(
            "${report.gamesPlayedCount} games · ${report.totalSessions} sessions · ${report.completedGamesCount} completed",
            120f,
            370f,
            subPaint
        )

        canvas.drawText("Top Games", 120f, 490f, titlePaint)
        var y = 565f
        report.topFiveGames.take(5).forEachIndexed { idx, rank ->
            val line = "${idx + 1}. ${rank.game.name} — ${TimeFormatter.formatCompact(rank.totalSeconds)}"
            canvas.drawText(line.take(36), 120f, y, rowPaint)
            y += 72f
        }

        canvas.drawText("Top Genre: ${report.favouriteGenre ?: "—"}", 120f, 990f, rowPaint)
        canvas.drawText("Peak Month: ${report.mostActiveMonth?.label ?: "—"}", 120f, 1060f, rowPaint)
        canvas.drawText(
            "Longest Session: ${TimeFormatter.formatCompact(report.longestSessionSeconds)}",
            120f,
            1130f,
            rowPaint
        )
        canvas.drawText("Generated locally on-device by Playora", 120f, 1230f, subPaint)

        val baos = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, baos)
        bitmap.recycle()

        context.contentResolver.openOutputStream(uri)?.use { out ->
            out.write(baos.toByteArray())
            out.flush()
        } ?: error("Could not open output stream")
        true
    }.getOrDefault(false)
}
