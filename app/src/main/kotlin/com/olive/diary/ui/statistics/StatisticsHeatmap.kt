package com.olive.diary.ui.statistics

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.olive.diary.ui.components.HairlineDivider
import com.olive.diary.ui.components.OliveDate2027
import com.olive.diary.ui.components.PaperCard
import com.olive.diary.ui.theme.LocalOlivePalette
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

/**
 * GitHub-inspired 2027 Year Activity Heatmap with activity filters, no-data vs active distinction,
 * interactive day tap inspection, and responsive horizontal scrolling.
 */
@Composable
fun YearlyActivityHeatmapCard(
    summary: StatisticsSummary,
    onOpenDailyEntry: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalOlivePalette.current
    var filter by remember { mutableStateOf(HeatmapActivityFilter.ALL) }
    var selectedDate by remember { mutableStateOf(OliveDate2027.todayClampedTo2027()) }
    val dateFmt = remember { DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.getDefault()) }

    val weekColumns = remember { build2027HeatmapWeeks() }
    val scrollState = rememberScrollState()

    // Scroll automatically so the current week around `todayClampedTo2027` is visible on open
    LaunchedEffect(weekColumns) {
        val today = OliveDate2027.todayClampedTo2027()
        val weekIdx = weekColumns.indexOfFirst { col -> col.any { it == today } }.coerceAtLeast(0)
        if (weekIdx > 12) {
            scrollState.scrollTo(((weekIdx - 6) * 44).coerceAtLeast(0))
        }
    }

    PaperCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "2027 Year Activity",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.ink,
                    )
                    val activeCount = remember(summary.dayDetailsByDate, filter) {
                        summary.dayDetailsByDate.entries.count { (date, detail) ->
                            date.year == 2027 && dayHasRecordedMetricForFilter(detail, filter)
                        }
                    }
                    Text(
                        text = "$activeCount day(s) recorded · Tap any square",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.mutedInk,
                    )
                }
            }

            // Activity type filter pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                HeatmapActivityFilter.entries.forEach { item ->
                    CompactFilterChip(
                        label = item.label,
                        selected = filter == item,
                        onClick = { filter = item },
                        modifier = Modifier.weight(1f),
                        subtle = true,
                    )
                }
            }

            // Calendar contribution matrix: weekday labels + horizontally scrollable week columns
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
            ) {
                // Sticky weekday markers (Sun..Sat showing M, W, F cleanly)
                Column(
                    modifier = Modifier.padding(top = 18.dp, end = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    listOf("", "M", "", "W", "", "F", "").forEach { dow ->
                        Box(
                            modifier = Modifier.height(13.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            Text(
                                text = dow,
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.mutedInk,
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(scrollState),
                ) {
                    // Month header ticks aligned to first week of each month
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        weekColumns.forEachIndexed { colIdx, weekDates ->
                            val firstOfMonth = weekDates.firstOrNull { d ->
                                d != null && d.year == 2027 && (d.dayOfMonth == 1 || (colIdx == 0 && d == LocalDate.of(2027, 1, 1)))
                            }
                            Box(
                                modifier = Modifier
                                    .width(13.dp)
                                    .height(16.dp),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                if (firstOfMonth != null) {
                                    Text(
                                        text = OliveDate2027.shortMonthName(YearMonth.from(firstOfMonth)).take(1),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.mutedInk,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    // 53 columns × 7 weekday cells
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        weekColumns.forEach { weekDates ->
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                weekDates.forEach { date ->
                                    if (date == null) {
                                        Spacer(modifier = Modifier.size(13.dp))
                                    } else {
                                        val detail = summary.dayDetailsByDate[date]
                                        val hasData = dayHasRecordedMetricForFilter(detail, filter)
                                        val level = if (hasData) heatmapIntensityForFilter(detail, filter) else 0
                                        val isSelected = date == selectedDate
                                        val cellColor by animateColorAsState(
                                            targetValue = when {
                                                !hasData -> palette.background
                                                level >= 4 -> palette.primary
                                                level == 3 -> palette.primary.copy(alpha = 0.74f)
                                                level == 2 -> palette.primary.copy(alpha = 0.48f)
                                                else -> palette.primary.copy(alpha = 0.24f)
                                            },
                                            animationSpec = tween(160),
                                            label = "ym_cell_${date.dayOfYear}",
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(13.dp)
                                                .clip(RoundedCornerShape(3.dp))
                                                .background(cellColor)
                                                .border(
                                                    width = if (isSelected) 1.5.dp else if (hasData) 0.5.dp else 0.75.dp,
                                                    color = when {
                                                        isSelected -> palette.ink
                                                        hasData -> palette.primary.copy(alpha = 0.35f)
                                                        else -> palette.border.copy(alpha = 0.8f)
                                                    },
                                                    shape = RoundedCornerShape(3.dp),
                                                )
                                                .clickable { selectedDate = date },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Legend clearly distinguishing No Data vs Activity Intensity
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(palette.background)
                            .border(0.75.dp, palette.border, RoundedCornerShape(2.dp)),
                    )
                    Text(
                        text = "No data",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.mutedInk,
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "Less",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.mutedInk,
                    )
                    listOf(0.24f, 0.48f, 0.74f, 1f).forEach { alpha ->
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(palette.primary.copy(alpha = alpha)),
                        )
                    }
                    Text(
                        text = "More",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.mutedInk,
                    )
                }
            }

            HairlineDivider()

            // Selected Day Inspector Strip
            val selectedDetail = summary.dayDetailsByDate[selectedDate]
            AnimatedContent(
                targetState = selectedDate to selectedDetail,
                transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(110)) },
                label = "heatmap_day_inspector",
            ) { (date, detail) ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = date.format(dateFmt),
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.ink,
                        )
                        val desc = if (detail == null || !detail.hasAnyActivity) {
                            "No data recorded on this day"
                        } else {
                            buildList {
                                if (detail.hasWriting) add("${detail.wordCount} words")
                                detail.dayRating?.let { add("Day $it/5") }
                                detail.habitAvgStars?.let {
                                    add(String.format(Locale.US, "Habits %.1f★", it))
                                }
                                detail.goalAvgStars?.let {
                                    add(String.format(Locale.US, "Goals %.1f★", it))
                                }
                                if (detail.expenseCount > 0) {
                                    add("Spend ${formatStatAmount(detail.expenseTotal)}")
                                }
                            }.joinToString(" · ")
                        }
                        Text(
                            text = desc,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.mutedInk,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Open →",
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.primary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(palette.surfaceCard)
                            .border(1.dp, palette.border, RoundedCornerShape(6.dp))
                            .clickable { onOpenDailyEntry(OliveDate2027.formatIso(date)) }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            }
        }
    }
}

private fun build2027HeatmapWeeks(): List<List<LocalDate?>> {
    val jan1 = LocalDate.of(2027, 1, 1)
    val dec31 = LocalDate.of(2027, 12, 31)
    val firstSunday = jan1.with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY))
    val lastSaturday = dec31.with(TemporalAdjusters.nextOrSame(DayOfWeek.SATURDAY))

    val weeks = mutableListOf<List<LocalDate?>>()
    var cursor = firstSunday
    while (!cursor.isAfter(lastSaturday)) {
        val col = (0 until 7).map { offset ->
            val d = cursor.plusDays(offset.toLong())
            if (d.year == 2027) d else null
        }
        weeks.add(col)
        cursor = cursor.plusWeeks(1)
    }
    return weeks
}
