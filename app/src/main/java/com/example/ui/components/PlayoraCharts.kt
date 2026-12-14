package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.time.DayActivity
import com.example.domain.time.TimeFormatter
import com.example.ui.theme.ChartPalette
import com.example.ui.theme.LocalPlayoraExtended
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.max

data class PieSlice(
    val label: String,
    val seconds: Long,
    val color: Color
)

data class BarDatum(
    val label: String,
    val fullLabel: String,
    val seconds: Long
)

data class ComparisonBarDatum(
    val label: String,
    val primarySeconds: Long,
    val secondarySeconds: Long
)

@Composable
fun GameDistributionDonutChart(
    slices: List<PieSlice>,
    emptyMessage: String = "No playtime recorded in this range yet.",
    modifier: Modifier = Modifier
) {
    val nonZero = remember(slices) { slices.filter { it.seconds > 0L }.sortedByDescending { it.seconds } }
    if (nonZero.isEmpty()) {
        Text(
            text = emptyMessage,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = modifier.padding(vertical = 12.dp)
        )
        return
    }

    val grouped = remember(nonZero) {
        if (nonZero.size <= 6) nonZero
        else {
            val top5 = nonZero.take(5)
            val otherSum = nonZero.drop(5).sumOf { it.seconds }
            top5 + PieSlice("Other (${nonZero.size - 5})", otherSum, ChartPalette[6])
        }
    }
    val total = remember(grouped) { grouped.sumOf { it.seconds }.coerceAtLeast(1L) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(132.dp)
                    .semantics {
                        contentDescription = "Playtime distribution donut chart, total ${TimeFormatter.formatCompact(total)}"
                    },
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(124.dp)) {
                    val strokeWidth = 22.dp.toPx()
                    val diameter = size.minDimension - strokeWidth
                    val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
                    val arcSize = Size(diameter, diameter)

                    var startAngle = -90f
                    grouped.forEach { slice ->
                        val sweep = (slice.seconds.toFloat() / total.toFloat()) * 360f
                        val gap = if (grouped.size > 1) 2.5f else 0f
                        val drawSweep = (sweep - gap).coerceAtLeast(1f)
                        drawArc(
                            color = slice.color,
                            startAngle = startAngle,
                            sweepAngle = drawSweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )
                        startAngle += sweep
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = TimeFormatter.formatCompact(total),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${grouped.size} ${if (grouped.size == 1) "entry" else "entries"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                grouped.forEach { slice ->
                    val pct = ((slice.seconds.toDouble() / total.toDouble()) * 100.0).toInt()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(slice.color)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = slice.label,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "${TimeFormatter.formatCompact(slice.seconds)} · $pct%",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PlaytimeBarChart(
    bars: List<BarDatum>,
    barColor: Color = MaterialTheme.colorScheme.primary,
    emptyMessage: String = "No recorded sessions in this period.",
    modifier: Modifier = Modifier
) {
    val maxSeconds = remember(bars) { bars.maxOfOrNull { it.seconds } ?: 0L }
    if (bars.isEmpty() || maxSeconds == 0L) {
        Text(
            text = emptyMessage,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = modifier.padding(vertical = 12.dp)
        )
        return
    }

    var selectedIdx by remember(bars) { mutableStateOf<Int?>(null) }
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val dividerColor = LocalPlayoraExtended.current.divider

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val selected = selectedIdx?.let { bars.getOrNull(it) }
        if (selected != null) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Text(
                    text = "${selected.fullLabel}: ${TimeFormatter.formatFull(selected.seconds)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(148.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Column(
                modifier = Modifier
                    .height(124.dp)
                    .padding(bottom = 18.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = TimeFormatter.formatHoursDecimal(maxSeconds),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = TimeFormatter.formatHoursDecimal(maxSeconds / 2L),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "0",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            bars.forEachIndexed { index, bar ->
                val ratio = (bar.seconds.toFloat() / maxSeconds.toFloat()).coerceIn(0f, 1f)
                val isSelected = selectedIdx == index
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { selectedIdx = if (isSelected) null else index },
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = if (bar.seconds > 0) TimeFormatter.formatCompact(bar.seconds) else "",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isSelected) barColor else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Clip
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.68f)
                            .height(100.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(trackColor),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        if (bar.seconds > 0L) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height((100f * max(ratio, 0.06f)).dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isSelected) barColor else barColor.copy(alpha = 0.82f))
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(2.dp)
                                    .background(dividerColor)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = bar.label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                        ),
                        color = if (isSelected) barColor else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun PlaytimeTrendLineChart(
    points: List<BarDatum>,
    lineColor: Color = MaterialTheme.colorScheme.secondary,
    emptyMessage: String = "No daily trend data for this range.",
    modifier: Modifier = Modifier
) {
    val maxSeconds = remember(points) { points.maxOfOrNull { it.seconds } ?: 0L }
    if (points.isEmpty() || maxSeconds == 0L) {
        Text(
            text = emptyMessage,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = modifier.padding(vertical = 12.dp)
        )
        return
    }

    val dividerColor = LocalPlayoraExtended.current.divider
    val peak = remember(points) { points.maxByOrNull { it.seconds } }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Peak: ${peak?.fullLabel ?: ""} (${TimeFormatter.formatCompact(maxSeconds)})",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "${points.count { it.seconds > 0 }} active days",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(120.dp)
                .semantics { contentDescription = "Trend line chart across ${points.size} days" }
        ) {
            val padTop = 8.dp.toPx()
            val padBottom = 8.dp.toPx()
            val usableH = (size.height - padTop - padBottom).coerceAtLeast(1f)
            val stepX = if (points.size > 1) size.width / (points.size - 1).toFloat() else size.width

            // Horizontal baseline & mid guide
            drawLine(dividerColor, Offset(0f, padTop + usableH), Offset(size.width, padTop + usableH), strokeWidth = 1.dp.toPx())
            drawLine(dividerColor.copy(alpha = 0.6f), Offset(0f, padTop + usableH / 2f), Offset(size.width, padTop + usableH / 2f), strokeWidth = 1.dp.toPx())

            val path = Path()
            val fillPath = Path()
            points.forEachIndexed { idx, p ->
                val x = if (points.size == 1) size.width / 2f else idx * stepX
                val y = padTop + usableH * (1f - (p.seconds.toFloat() / maxSeconds.toFloat()).coerceIn(0f, 1f))
                if (idx == 0) {
                    path.moveTo(x, y)
                    fillPath.moveTo(x, padTop + usableH)
                    fillPath.lineTo(x, y)
                } else {
                    path.lineTo(x, y)
                    fillPath.lineTo(x, y)
                }
                if (idx == points.lastIndex) {
                    fillPath.lineTo(x, padTop + usableH)
                    fillPath.close()
                }
            }

            if (points.size > 1) {
                drawPath(fillPath, color = lineColor.copy(alpha = 0.14f))
                drawPath(path, color = lineColor, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round))
            }

            points.forEachIndexed { idx, p ->
                if (p.seconds > 0L) {
                    val x = if (points.size == 1) size.width / 2f else idx * stepX
                    val y = padTop + usableH * (1f - (p.seconds.toFloat() / maxSeconds.toFloat()).coerceIn(0f, 1f))
                    drawCircle(color = lineColor, radius = 3.dp.toPx(), center = Offset(x, y))
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = points.first().label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (points.size > 2) {
                Text(
                    text = points[points.size / 2].label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = points.last().label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun YearlyComparisonChart(
    items: List<ComparisonBarDatum>,
    primaryLabel: String,
    secondaryLabel: String,
    modifier: Modifier = Modifier
) {
    val maxVal = remember(items) {
        items.maxOfOrNull { max(it.primarySeconds, it.secondarySeconds) } ?: 0L
    }
    if (maxVal == 0L) {
        Text(
            text = "No dated sessions recorded in these two years yet.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = modifier.padding(vertical = 12.dp)
        )
        return
    }

    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.tertiary

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(primaryColor))
                Text(primaryLabel, style = MaterialTheme.typography.labelSmall)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(secondaryColor))
                Text(secondaryLabel, style = MaterialTheme.typography.labelSmall)
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            items.forEach { datum ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.width(34.dp)
                ) {
                    Row(
                        modifier = Modifier.height(92.dp),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        val h1 = (90f * (datum.primarySeconds.toFloat() / maxVal.toFloat())).coerceAtLeast(if (datum.primarySeconds > 0) 4f else 2f)
                        val h2 = (90f * (datum.secondarySeconds.toFloat() / maxVal.toFloat())).coerceAtLeast(if (datum.secondarySeconds > 0) 4f else 2f)
                        Box(
                            modifier = Modifier
                                .width(11.dp)
                                .height(h1.dp)
                                .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                .background(if (datum.primarySeconds > 0) primaryColor else primaryColor.copy(alpha = 0.15f))
                        )
                        Box(
                            modifier = Modifier
                                .width(11.dp)
                                .height(h2.dp)
                                .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                .background(if (datum.secondarySeconds > 0) secondaryColor else secondaryColor.copy(alpha = 0.15f))
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = datum.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

data class ComparisonSeries(
    val label: String,
    val color: Color,
    val points: List<BarDatum>
)

@Composable
fun MultiSeriesTrendChart(
    seriesList: List<ComparisonSeries>,
    emptyMessage: String = "No dated sessions across the selected games yet.",
    modifier: Modifier = Modifier
) {
    val maxSeconds = remember(seriesList) {
        seriesList.flatMap { it.points }.maxOfOrNull { it.seconds } ?: 0L
    }
    if (seriesList.isEmpty() || maxSeconds == 0L || seriesList.first().points.isEmpty()) {
        Text(
            text = emptyMessage,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = modifier.padding(vertical = 12.dp)
        )
        return
    }

    val dividerColor = LocalPlayoraExtended.current.divider
    val xPoints = seriesList.first().points

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Accessible Legend
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            seriesList.forEachIndexed { idx, series ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(if (idx % 2 == 0) CircleShape else RoundedCornerShape(2.dp))
                            .background(series.color)
                    )
                    Text(
                        text = series.label,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(144.dp)
                .semantics { contentDescription = "Multi-game playtime comparison chart" }
        ) {
            val padTop = 10.dp.toPx()
            val padBottom = 10.dp.toPx()
            val usableH = (size.height - padTop - padBottom).coerceAtLeast(1f)
            val stepX = if (xPoints.size > 1) size.width / (xPoints.size - 1).toFloat() else size.width

            drawLine(dividerColor, Offset(0f, padTop + usableH), Offset(size.width, padTop + usableH), strokeWidth = 1.dp.toPx())
            drawLine(dividerColor.copy(alpha = 0.6f), Offset(0f, padTop + usableH / 2f), Offset(size.width, padTop + usableH / 2f), strokeWidth = 1.dp.toPx())

            seriesList.forEachIndexed { sIdx, series ->
                val pts = series.points
                if (pts.isNotEmpty()) {
                    val path = Path()
                    pts.forEachIndexed { idx, p ->
                        val x = if (pts.size == 1) size.width / 2f else idx * stepX
                        val y = padTop + usableH * (1f - (p.seconds.toFloat() / maxSeconds.toFloat()).coerceIn(0f, 1f))
                        if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    val stroke = if (sIdx % 2 == 1) {
                        Stroke(
                            width = 2.4.dp.toPx(),
                            cap = StrokeCap.Round,
                            pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(14f, 8f), 0f)
                        )
                    } else {
                        Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
                    }
                    if (pts.size > 1) {
                        drawPath(path, color = series.color, style = stroke)
                    }
                    pts.forEachIndexed { idx, p ->
                        if (p.seconds > 0L) {
                            val x = if (pts.size == 1) size.width / 2f else idx * stepX
                            val y = padTop + usableH * (1f - (p.seconds.toFloat() / maxSeconds.toFloat()).coerceIn(0f, 1f))
                            drawCircle(color = series.color, radius = 3.2.dp.toPx(), center = Offset(x, y))
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("0", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Peak: ${TimeFormatter.formatCompact(maxSeconds)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(xPoints.first().label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (xPoints.size > 2) {
                Text(xPoints[xPoints.size / 2].label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(xPoints.last().label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/**
 * Computes explainable heatmap reference cap using the 90th percentile of positive days
 * so one unusually long marathon session does not flatten all normal gaming days.
 */
fun computeHeatmapReferenceCapSeconds(positiveSeconds: List<Long>): Long {
    if (positiveSeconds.isEmpty()) return 3600L
    val sorted = positiveSeconds.sorted()
    val idx90 = ((sorted.size - 1) * 0.90).toInt().coerceIn(0, sorted.lastIndex)
    return sorted[idx90].coerceAtLeast(1800L)
}

@Composable
fun ActivityHeatmap(
    dailyMap: Map<LocalDate, DayActivity>,
    endDate: LocalDate = LocalDate.now(),
    weeksCount: Int = 12,
    onDaySelected: ((LocalDate) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val startDate = remember(endDate, weeksCount) {
        endDate.minusWeeks((weeksCount - 1).toLong()).let { d ->
            d.minusDays((d.dayOfWeek.value - 1).toLong())
        }
    }
    val weeks = remember(startDate, endDate) {
        val list = mutableListOf<List<LocalDate?>>()
        var cursor = startDate
        while (!cursor.isAfter(endDate)) {
            val col = (0..6).map { offset ->
                val day = cursor.plusDays(offset.toLong())
                if (day.isAfter(endDate)) null else day
            }
            list.add(col)
            cursor = cursor.plusWeeks(1)
        }
        list
    }
    val refCapSecs = remember(dailyMap, startDate, endDate) {
        val positive = dailyMap.entries
            .filter { (d, a) -> !d.isBefore(startDate) && !d.isAfter(endDate) && a.totalSeconds > 0L }
            .map { it.value.totalSeconds }
        computeHeatmapReferenceCapSeconds(positive)
    }

    var inspectedDate by remember { mutableStateOf<LocalDate?>(null) }
    val primary = MaterialTheme.colorScheme.primary
    val emptyBg = MaterialTheme.colorScheme.surfaceVariant
    val zeroSessionBg = LocalPlayoraExtended.current.skyBlue

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(end = 4.dp)
            ) {
                listOf("M", "T", "W", "T", "F", "S", "S").forEach { dLabel ->
                    Box(modifier = Modifier.size(16.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = dLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            weeks.forEach { col ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    col.forEach { day ->
                        if (day == null) {
                            Spacer(modifier = Modifier.size(16.dp))
                        } else {
                            val activity = dailyMap[day]
                            val secs = activity?.totalSeconds ?: 0L
                            val hasZeroLogged = activity?.hasRecordedSessions == true && secs == 0L
                            // Explainable sqrt scaling relative to 90th-percentile day cap
                            val ratio = if (secs > 0L) {
                                kotlin.math.sqrt((secs.toDouble() / refCapSecs.toDouble()).coerceIn(0.0, 1.0)).toFloat()
                            } else 0f
                            val color = when {
                                hasZeroLogged -> zeroSessionBg
                                secs <= 0L -> emptyBg
                                ratio < 0.35f -> primary.copy(alpha = 0.28f)
                                ratio < 0.62f -> primary.copy(alpha = 0.52f)
                                ratio < 0.85f -> primary.copy(alpha = 0.76f)
                                else -> primary
                            }
                            val statusDesc = when {
                                secs > 0L -> TimeFormatter.formatCompact(secs)
                                hasZeroLogged -> "Confirmed 0m activity"
                                else -> "No recorded data"
                            }
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(color)
                                    .clickable {
                                        inspectedDate = day
                                        onDaySelected?.invoke(day)
                                    }
                                    .semantics {
                                        contentDescription = "${TimeFormatter.formatShortDate(day)}: $statusDesc"
                                    }
                            )
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val infoText = inspectedDate?.let { d ->
                val act = dailyMap[d]
                val secs = act?.totalSeconds ?: 0L
                val desc = when {
                    secs > 0L -> TimeFormatter.formatFull(secs)
                    act?.hasRecordedSessions == true -> "0m logged"
                    else -> "No recorded data"
                }
                "${TimeFormatter.formatFullDate(d)}: $desc"
            } ?: "Tap a square to inspect (p90 scale cap: ${TimeFormatter.formatCompact(refCapSecs)})"
            Text(
                text = infoText,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("None", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                listOf(emptyBg, primary.copy(0.28f), primary.copy(0.52f), primary.copy(0.76f), primary).forEach { c ->
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(c)
                    )
                }
                Text("Peak", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun HorizontalBreakdownBars(
    entries: List<PieSlice>,
    emptyMessage: String = "No data yet.",
    modifier: Modifier = Modifier
) {
    val nonZero = remember(entries) { entries.filter { it.seconds > 0L }.sortedByDescending { it.seconds } }
    if (nonZero.isEmpty()) {
        Text(
            text = emptyMessage,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = modifier.padding(vertical = 8.dp)
        )
        return
    }
    val maxSec = nonZero.first().seconds.coerceAtLeast(1L)
    val track = MaterialTheme.colorScheme.surfaceVariant

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        nonZero.forEach { item ->
            val fraction = (item.seconds.toFloat() / maxSec.toFloat()).coerceIn(0.04f, 1f)
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = item.label,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = TimeFormatter.formatCompact(item.seconds),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(track)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(fraction)
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(item.color)
                    )
                }
            }
        }
    }
}

