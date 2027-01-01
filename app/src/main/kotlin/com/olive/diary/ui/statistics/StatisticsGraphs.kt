package com.olive.diary.ui.statistics

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.olive.diary.ui.components.HairlineDivider
import com.olive.diary.ui.components.OliveDate2027
import com.olive.diary.ui.components.PaperCard
import com.olive.diary.ui.theme.LocalOlivePalette
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

enum class OverviewGraphMetric(val label: String) {
    WRITING("Writing"),
    DAY_RATING("Day"),
    HABITS("Habits"),
    GOALS("Goals"),
    EXPENSES("Spend"),
}

enum class GraphVisualMode(val label: String) {
    BARS("Bars"),
    LINE("Line"),
    BREAKDOWN("Compare"),
}

data class GraphPoint(
    val shortLabel: String,
    val value: Float?,
    val detailTitle: String,
    val detailSubtitle: String,
)

data class DonutSlice(
    val label: String,
    val value: Float,
    val valueText: String,
    val color: Color,
)

/** Unified single-place graph hub on Statistics Overview supporting Week/Month/Year periods & metric-appropriate visuals. */
@Composable
fun OverviewGraphStudioCard(
    summary: StatisticsSummary,
    selectedMetric: OverviewGraphMetric,
    onSelectMetric: (OverviewGraphMetric) -> Unit,
    onOpenRatingsChart: () -> Unit,
    onJumpToTab: (OverviewGraphMetric) -> Unit,
) {
    val palette = LocalOlivePalette.current
    var visualMode by remember { mutableStateOf(GraphVisualMode.BARS) }
    var period by remember { mutableStateOf(TrendPeriod.YEAR) }
    var animateIn by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { animateIn = true }

    val points = remember(summary, selectedMetric, period) {
        buildSeriesForPeriod(summary, selectedMetric, period)
    }
    var selectedIdx by remember(selectedMetric, visualMode, period, points.size) {
        mutableIntStateOf(defaultSelectedIndexForPeriod(points, period))
    }

    PaperCard {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "Interactive Trends",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.ink,
                    )
                    val subtitle = when (period) {
                        TrendPeriod.WEEK -> "Last 7 days · Tap points for values"
                        TrendPeriod.MONTH -> "${OliveDate2027.formatMonthYear(YearMonth.from(summary.referenceDate))} · Daily"
                        TrendPeriod.YEAR -> "Dec '26 – Jan '28 · Monthly"
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.mutedInk,
                    )
                }
                val actionLabel = when (selectedMetric) {
                    OverviewGraphMetric.WRITING -> "Days →"
                    OverviewGraphMetric.DAY_RATING -> "Full Chart →"
                    OverviewGraphMetric.HABITS -> "Habits →"
                    OverviewGraphMetric.GOALS -> "Goals →"
                    OverviewGraphMetric.EXPENSES -> "Spend →"
                }
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable {
                            if (selectedMetric == OverviewGraphMetric.DAY_RATING) {
                                onOpenRatingsChart()
                            } else {
                                onJumpToTab(selectedMetric)
                            }
                        }
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }

            // Dataset selector pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                OverviewGraphMetric.entries.forEach { metric ->
                    CompactFilterChip(
                        label = metric.label,
                        selected = selectedMetric == metric,
                        onClick = {
                            onSelectMetric(metric)
                            visualMode = recommendedVisualMode(metric)
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // Period selector (Week | Month | Year) + Visualization style (Bars | Line | Compare)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                TrendPeriod.entries.forEach { p ->
                    CompactFilterChip(
                        label = p.label,
                        selected = period == p,
                        onClick = { period = p },
                        modifier = Modifier.weight(1f),
                        subtle = true,
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                GraphVisualMode.entries.forEach { mode ->
                    CompactFilterChip(
                        label = mode.label,
                        selected = visualMode == mode,
                        onClick = { visualMode = mode },
                        modifier = Modifier.weight(1f),
                        subtle = true,
                    )
                }
            }

            HairlineDivider()

            AnimatedContent(
                targetState = Triple(selectedMetric, visualMode, period),
                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                label = "overview_graph_content",
            ) { (metric, mode, _) ->
                val isRatingScale = metric == OverviewGraphMetric.DAY_RATING ||
                    metric == OverviewGraphMetric.HABITS ||
                    metric == OverviewGraphMetric.GOALS
                val maxVal = if (isRatingScale) 5f else {
                    (points.mapNotNull { it.value }.maxOrNull() ?: 1f).coerceAtLeast(1f)
                }

                when (mode) {
                    GraphVisualMode.BARS -> {
                        OliveAnimatedBarGraph(
                            points = points,
                            maxValue = maxVal,
                            minValue = 0f,
                            selectedIndex = selectedIdx.coerceIn(0, (points.size - 1).coerceAtLeast(0)),
                            onSelectIndex = { selectedIdx = it },
                            animateIn = animateIn,
                            emptyMessage = "No ${metric.label.lowercase()} records yet.",
                        )
                    }

                    GraphVisualMode.LINE -> {
                        OliveAnimatedLineGraph(
                            points = points,
                            minValue = if (isRatingScale) 1f else 0f,
                            maxValue = maxVal,
                            selectedIndex = selectedIdx.coerceIn(0, (points.size - 1).coerceAtLeast(0)),
                            onSelectIndex = { selectedIdx = it },
                            yAxisLabels = if (isRatingScale) listOf("5", "3", "1") else {
                                listOf(
                                    maxVal.roundToInt().toString(),
                                    (maxVal / 2f).roundToInt().toString(),
                                    "0",
                                )
                            },
                            animateIn = animateIn,
                            emptyMessage = "No ${metric.label.lowercase()} data to plot yet.",
                        )
                    }

                    GraphVisualMode.BREAKDOWN -> {
                        MetricBreakdownView(
                            summary = summary,
                            metric = metric,
                            animateIn = animateIn,
                        )
                    }
                }
            }
        }
    }
}

private fun recommendedVisualMode(metric: OverviewGraphMetric): GraphVisualMode = when (metric) {
    OverviewGraphMetric.DAY_RATING,
    OverviewGraphMetric.HABITS,
    -> GraphVisualMode.LINE
    OverviewGraphMetric.GOALS -> GraphVisualMode.BREAKDOWN
    OverviewGraphMetric.WRITING,
    OverviewGraphMetric.EXPENSES,
    -> GraphVisualMode.BARS
}

private fun defaultSelectedIndexForPeriod(
    points: List<GraphPoint>,
    period: TrendPeriod,
): Int {
    if (points.isEmpty()) return 0
    return when (period) {
        TrendPeriod.WEEK -> points.lastIndex
        TrendPeriod.MONTH -> points.indexOfLast { it.value != null && it.value > 0f }
            .takeIf { it >= 0 } ?: points.lastIndex
        TrendPeriod.YEAR -> OliveDate2027.ALL_MONTHS.indexOf(OliveDate2027.defaultMonth2027())
            .coerceIn(0, points.lastIndex)
    }
}

fun buildSeriesForPeriod(
    summary: StatisticsSummary,
    metric: OverviewGraphMetric,
    period: TrendPeriod,
): List<GraphPoint> {
    if (period == TrendPeriod.YEAR) {
        return buildMonthlyPoints(summary, metric)
    }

    val dates: List<LocalDate> = when (period) {
        TrendPeriod.WEEK -> (6L downTo 0L).map { offset -> summary.referenceDate.minusDays(offset) }
        TrendPeriod.MONTH -> {
            val ym = YearMonth.from(summary.referenceDate)
            (1..ym.lengthOfMonth()).map { day -> ym.atDay(day) }
        }
        TrendPeriod.YEAR -> emptyList()
    }
    val dateFmt = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault())
    val showAllLabels = period == TrendPeriod.WEEK

    return dates.map { date ->
        val detail = summary.dayDetailsByDate[date]
        val shortLabel = when {
            showAllLabels -> date.dayOfWeek.getDisplayName(
                java.time.format.TextStyle.SHORT,
                Locale.getDefault(),
            ).take(2)
            date.dayOfMonth == 1 || date.dayOfMonth % 5 == 0 -> date.dayOfMonth.toString()
            else -> ""
        }
        val title = date.format(dateFmt)
        when (metric) {
            OverviewGraphMetric.WRITING -> {
                val words = detail?.wordCount ?: 0
                GraphPoint(
                    shortLabel = shortLabel,
                    value = if (detail?.hasWriting == true) words.toFloat() else null,
                    detailTitle = title,
                    detailSubtitle = if (detail?.hasWriting == true) "$words words" else "No writing",
                )
            }
            OverviewGraphMetric.DAY_RATING -> GraphPoint(
                shortLabel = shortLabel,
                value = detail?.dayRating?.toFloat(),
                detailTitle = title,
                detailSubtitle = detail?.dayRating?.let { "$it / 5" } ?: "No day rating",
            )
            OverviewGraphMetric.HABITS -> GraphPoint(
                shortLabel = shortLabel,
                value = detail?.habitAvgStars,
                detailTitle = title,
                detailSubtitle = detail?.habitAvgStars?.let {
                    String.format(Locale.US, "%.1f ★ (%d rated)", it, detail.habitRatingsCount)
                } ?: "No habit ratings",
            )
            OverviewGraphMetric.GOALS -> GraphPoint(
                shortLabel = shortLabel,
                value = detail?.goalAvgStars,
                detailTitle = title,
                detailSubtitle = detail?.goalAvgStars?.let {
                    String.format(Locale.US, "%.1f ★ (%d rated)", it, detail.goalRatingsCount)
                } ?: "No goal ratings",
            )
            OverviewGraphMetric.EXPENSES -> GraphPoint(
                shortLabel = shortLabel,
                value = if ((detail?.expenseCount ?: 0) > 0) detail?.expenseTotal?.toFloat() else null,
                detailTitle = title,
                detailSubtitle = if ((detail?.expenseCount ?: 0) > 0) {
                    "${formatStatAmount(detail!!.expenseTotal)} · ${detail.expenseCount} item(s)"
                } else {
                    "No expenses"
                },
            )
        }
    }
}

private fun buildMonthlyPoints(
    summary: StatisticsSummary,
    metric: OverviewGraphMetric,
): List<GraphPoint> = summary.monthlyStats.map { stat ->
    val ymLabel = OliveDate2027.formatMonthYear(stat.yearMonth)
    val short = OliveDate2027.shortMonthName(stat.yearMonth).take(1)
    when (metric) {
        OverviewGraphMetric.WRITING -> GraphPoint(
            shortLabel = short,
            value = stat.writtenDays.toFloat(),
            detailTitle = ymLabel,
            detailSubtitle = "${stat.writtenDays}/${stat.totalDays} days · ${stat.totalWords} words",
        )
        OverviewGraphMetric.DAY_RATING -> GraphPoint(
            shortLabel = short,
            value = stat.avgDayRating,
            detailTitle = ymLabel,
            detailSubtitle = stat.avgDayRating?.let {
                String.format(Locale.US, "Avg %.1f / 5", it)
            } ?: "No day ratings",
        )
        OverviewGraphMetric.HABITS -> GraphPoint(
            shortLabel = short,
            value = stat.avgHabitStars,
            detailTitle = ymLabel,
            detailSubtitle = stat.avgHabitStars?.let {
                String.format(Locale.US, "Avg %.1f ★ · %d rating(s)", it, stat.habitRatingsCount)
            } ?: "No habit ratings",
        )
        OverviewGraphMetric.GOALS -> GraphPoint(
            shortLabel = short,
            value = stat.avgGoalStars,
            detailTitle = ymLabel,
            detailSubtitle = stat.avgGoalStars?.let {
                String.format(Locale.US, "Avg %.1f ★ · %d rating(s)", it, stat.goalRatingsCount)
            } ?: "No goal ratings",
        )
        OverviewGraphMetric.EXPENSES -> GraphPoint(
            shortLabel = short,
            value = if (stat.expenseCount > 0) stat.expenseTotal.toFloat() else null,
            detailTitle = ymLabel,
            detailSubtitle = if (stat.expenseCount > 0) {
                "${formatStatAmount(stat.expenseTotal)} · ${stat.expenseCount} item(s)"
            } else {
                "No expenses"
            },
        )
    }
}

@Composable
private fun MetricBreakdownView(
    summary: StatisticsSummary,
    metric: OverviewGraphMetric,
    animateIn: Boolean,
) {
    val palette = LocalOlivePalette.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        when (metric) {
            OverviewGraphMetric.WRITING -> {
                Text(
                    text = "Monthly Words Comparison",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.ink,
                )
                val topMonths = summary.monthlyStats
                    .filter { it.totalWords > 0 || it.writtenDays > 0 }
                    .ifEmpty { summary.monthlyStats.take(4) }
                val maxWords = (topMonths.maxOfOrNull { it.totalWords } ?: 1).coerceAtLeast(1)
                topMonths.forEach { stat ->
                    OliveLabeledBarRow(
                        label = "${OliveDate2027.shortMonthName(stat.yearMonth)} '${stat.yearMonth.year % 100}",
                        valueText = "${stat.totalWords}w (${stat.writtenDays}d)",
                        fraction = (stat.totalWords.toFloat() / maxWords.toFloat()).coerceIn(0f, 1f),
                        animateIn = animateIn,
                    )
                }
            }

            OverviewGraphMetric.DAY_RATING -> {
                Text(
                    text = "Day Score Distribution (1–5)",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.ink,
                )
                val total = summary.ratedDaysCount.coerceAtLeast(1)
                for (score in 5 downTo 1) {
                    val count = summary.dayRatingDistribution[score] ?: 0
                    OliveLabeledBarRow(
                        label = "$score / 5",
                        valueText = "$count day(s)",
                        fraction = if (count > 0) (count.toFloat() / total).coerceIn(0.04f, 1f) else 0f,
                        animateIn = animateIn,
                    )
                }
            }

            OverviewGraphMetric.HABITS -> {
                Text(
                    text = "Habits Comparison (Avg Stars)",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.ink,
                )
                if (summary.habitStats.isEmpty()) {
                    Text(
                        text = "No habits created yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.mutedInk,
                    )
                } else {
                    summary.habitStats.forEach { habit ->
                        val avg = habit.averageStars ?: 0f
                        OliveLabeledBarRow(
                            label = habit.title,
                            valueText = habit.averageStars?.let {
                                String.format(Locale.US, "%.1f★ (%dd)", it, habit.ratedDaysCount)
                            } ?: "No ratings",
                            fraction = (avg / 5f).coerceIn(0f, 1f),
                            animateIn = animateIn,
                        )
                    }
                }
            }

            OverviewGraphMetric.GOALS -> {
                Text(
                    text = "Goals Comparison (Span Progress)",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.ink,
                )
                if (summary.goalStats.isEmpty()) {
                    Text(
                        text = "No goals created yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.mutedInk,
                    )
                } else {
                    summary.goalStats.forEach { goal ->
                        val pct = (goal.coverageFraction * 100f).roundToInt()
                        val avgSuffix = goal.averageStars?.let {
                            String.format(Locale.US, " · %.1f★", it)
                        }.orEmpty()
                        OliveLabeledBarRow(
                            label = goal.title,
                            valueText = "$pct%$avgSuffix",
                            fraction = goal.coverageFraction,
                            animateIn = animateIn,
                        )
                    }
                }
            }

            OverviewGraphMetric.EXPENSES -> {
                Text(
                    text = "Top Expense Items",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.ink,
                )
                if (summary.topExpenseItems.isEmpty()) {
                    Text(
                        text = "No expenses logged yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.mutedInk,
                    )
                } else {
                    val top = summary.topExpenseItems.take(8)
                    val maxItem = (top.maxOfOrNull { it.totalAmount } ?: 1.0).coerceAtLeast(1.0)
                    top.forEach { itemStat ->
                        OliveLabeledBarRow(
                            label = itemStat.itemName,
                            valueText = "${formatStatAmount(itemStat.totalAmount)} (${itemStat.entryCount}x)",
                            fraction = (itemStat.totalAmount / maxItem).toFloat().coerceIn(0f, 1f),
                            animateIn = animateIn,
                        )
                    }
                }
            }
        }
    }
}

fun formatStatAmount(amount: Double): String {
    return if (amount % 1.0 == 0.0) {
        String.format(Locale.getDefault(), "%,.0f", amount)
    } else {
        String.format(Locale.getDefault(), "%,.2f", amount)
    }
}

/** Shared interactive vertical bar graph with animated growth and tap-to-inspect detail footer. */
@Composable
fun OliveAnimatedBarGraph(
    points: List<GraphPoint>,
    maxValue: Float,
    minValue: Float,
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit,
    animateIn: Boolean,
    emptyMessage: String,
    modifier: Modifier = Modifier,
) {
    val palette = LocalOlivePalette.current
    if (points.isEmpty() || points.all { it.value == null }) {
        Text(
            text = emptyMessage,
            style = MaterialTheme.typography.bodySmall,
            color = palette.mutedInk,
        )
        return
    }

    val safeMax = maxValue.coerceAtLeast(minValue + 0.1f)
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(124.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            points.forEachIndexed { idx, pt ->
                val isSelected = idx == selectedIndex
                val rawNorm = pt.value?.let {
                    ((it - minValue) / (safeMax - minValue)).coerceIn(0f, 1f)
                } ?: 0f
                val targetFrac = if (!animateIn || pt.value == null || rawNorm == 0f) {
                    0.05f
                } else {
                    rawNorm.coerceIn(0.08f, 1f)
                }
                val animFrac by animateFloatAsState(
                    targetValue = targetFrac,
                    animationSpec = tween(480 + (idx.coerceAtMost(12) * 25), easing = FastOutSlowInEasing),
                    label = "bar_frac_$idx",
                )
                val barColor by animateColorAsState(
                    targetValue = when {
                        isSelected && (pt.value ?: 0f) > 0f -> palette.primary
                        isSelected -> palette.primaryMuted
                        (pt.value ?: 0f) > 0f -> palette.primaryMuted.copy(alpha = 0.6f)
                        else -> palette.border
                    },
                    animationSpec = tween(180),
                    label = "bar_color_$idx",
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable { onSelectIndex(idx) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom,
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.74f)
                                .fillMaxHeight(animFrac)
                                .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                .background(barColor),
                        )
                    }
                    Spacer(modifier = Modifier.height(5.dp))
                    Text(
                        text = pt.shortLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                        ),
                        color = if (isSelected) palette.primary else palette.mutedInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        val current = points.getOrNull(selectedIndex)
        if (current != null) {
            HairlineDivider()
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = current.detailTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = current.detailSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.mutedInk,
                )
            }
        }
    }
}

/** Shared interactive Canvas line graph with animated sweep reveal and point selection. */
@Composable
fun OliveAnimatedLineGraph(
    points: List<GraphPoint>,
    minValue: Float,
    maxValue: Float,
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit,
    yAxisLabels: List<String>,
    animateIn: Boolean,
    emptyMessage: String,
    modifier: Modifier = Modifier,
) {
    val palette = LocalOlivePalette.current
    val hasAnyValue = points.any { it.value != null }
    if (points.isEmpty() || !hasAnyValue) {
        Text(
            text = emptyMessage,
            style = MaterialTheme.typography.bodySmall,
            color = palette.mutedInk,
        )
        return
    }

    val reveal by animateFloatAsState(
        targetValue = if (animateIn) 1f else 0f,
        animationSpec = tween(680, easing = FastOutSlowInEasing),
        label = "line_reveal",
    )
    val safeMax = maxValue.coerceAtLeast(minValue + 0.1f)

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(126.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .padding(end = 6.dp, top = 4.dp, bottom = 4.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End,
            ) {
                yAxisLabels.forEach { lbl ->
                    Text(
                        text = lbl,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.mutedInk,
                    )
                }
            }

            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(vertical = 8.dp)
                    .pointerInput(points.size) {
                        detectTapGestures { offset ->
                            if (points.isNotEmpty() && size.width > 0) {
                                val frac = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                                val idx = if (points.size == 1) 0 else {
                                    (frac * (points.size - 1)).roundToInt().coerceIn(0, points.lastIndex)
                                }
                                onSelectIndex(idx)
                            }
                        }
                    },
            ) {
                val gridStroke = 1.dp.toPx()
                val lineStroke = 2.2.dp.toPx()
                val dotRadius = 3.5.dp.toPx()

                for (lvl in 0..2) {
                    val y = size.height * (lvl / 2f)
                    drawLine(
                        color = palette.border,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = gridStroke,
                    )
                }

                val count = points.size
                fun xAt(i: Int): Float =
                    if (count == 1) size.width / 2f
                    else size.width * (i.toFloat() / (count - 1).toFloat())

                fun yAt(v: Float): Float {
                    val norm = ((v - minValue) / (safeMax - minValue)).coerceIn(0f, 1f)
                    return size.height * (1f - norm)
                }

                val linePath = Path()
                var started = false
                val dotCoords = mutableListOf<Pair<Int, Offset>>()
                points.forEachIndexed { i, p ->
                    val v = p.value
                    if (v != null) {
                        val pt = Offset(xAt(i), yAt(v))
                        dotCoords.add(i to pt)
                        if (!started) {
                            linePath.moveTo(pt.x, pt.y)
                            started = true
                        } else {
                            linePath.lineTo(pt.x, pt.y)
                        }
                    } else {
                        started = false
                    }
                }

                clipRect(right = size.width * reveal.coerceIn(0f, 1f)) {
                    if (dotCoords.size >= 2) {
                        drawPath(
                            path = linePath,
                            color = palette.primary,
                            style = Stroke(
                                width = lineStroke,
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round,
                            ),
                        )
                    }
                    dotCoords.forEach { (idx, pt) ->
                        val isSel = idx == selectedIndex
                        drawCircle(
                            color = palette.background,
                            radius = if (isSel) dotRadius + 2.5.dp.toPx() else dotRadius + 1.2.dp.toPx(),
                            center = pt,
                        )
                        drawCircle(
                            color = if (isSel) palette.primary else palette.primaryMuted,
                            radius = if (isSel) dotRadius + 1.2.dp.toPx() else dotRadius,
                            center = pt,
                        )
                    }
                }
            }
        }

        // X-axis labels
        val labelIndices = if (points.size <= 14) {
            points.indices.toList()
        } else {
            listOf(0, points.lastIndex / 2, points.lastIndex).distinct()
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 22.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            labelIndices.forEach { idx ->
                val isSel = idx == selectedIndex
                Text(
                    text = points[idx].shortLabel,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal,
                    ),
                    color = if (isSel) palette.primary else palette.mutedInk,
                    modifier = Modifier.clickable { onSelectIndex(idx) },
                )
            }
        }

        val current = points.getOrNull(selectedIndex)
        if (current != null) {
            HairlineDivider()
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = current.detailTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = current.detailSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.mutedInk,
                )
            }
        }
    }
}

/** Compact chronological 1..5 star sparkline chart embedded directly inside Habit/Goal cards. */
@Composable
fun OliveCompactSparklineChart(
    series: List<Pair<LocalDate, Int>>,
    animateIn: Boolean,
    modifier: Modifier = Modifier,
) {
    val palette = LocalOlivePalette.current
    if (series.isEmpty()) return

    val fmt = remember { DateTimeFormatter.ofPattern("MMM d", Locale.getDefault()) }
    val reveal by animateFloatAsState(
        targetValue = if (animateIn) 1f else 0f,
        animationSpec = tween(600, easing = FastOutSlowInEasing),
        label = "sparkline_reveal",
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(palette.background)
            .border(1.dp, palette.border, RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Rating Trend",
                style = MaterialTheme.typography.labelSmall,
                color = palette.mutedInk,
            )
            Text(
                text = if (series.size == 1) {
                    series.first().first.format(fmt)
                } else {
                    "${series.first().first.format(fmt)} – ${series.last().first.format(fmt)}"
                },
                style = MaterialTheme.typography.labelSmall,
                color = palette.mutedInk,
            )
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .padding(vertical = 4.dp),
        ) {
            val gridColor = palette.border
            val stroke = 0.8.dp.toPx()
            for (lvl in 0..2) {
                val y = size.height * (lvl / 2f)
                drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = stroke)
            }

            val n = series.size
            fun xAt(i: Int) = if (n == 1) size.width / 2f else size.width * (i.toFloat() / (n - 1).toFloat())
            fun yAt(stars: Int): Float {
                val norm = ((stars - 1f) / 4f).coerceIn(0f, 1f)
                return size.height * (1f - norm)
            }

            val path = Path()
            val coords = series.mapIndexed { idx, (_, stars) ->
                val pt = Offset(xAt(idx), yAt(stars))
                if (idx == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y)
                pt
            }

            clipRect(right = size.width * reveal.coerceIn(0f, 1f)) {
                if (coords.size >= 2) {
                    drawPath(
                        path = path,
                        color = palette.primary,
                        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                }
                coords.forEach { pt ->
                    drawCircle(color = palette.background, radius = 3.5.dp.toPx(), center = pt)
                    drawCircle(color = palette.primary, radius = 2.4.dp.toPx(), center = pt)
                }
            }
        }
    }
}

/** Restrained animated Donut chart with center callout and interactive legend. */
@Composable
fun OliveDonutChart(
    slices: List<DonutSlice>,
    centerLabel: String,
    centerValue: String,
    animateIn: Boolean,
    emptyMessage: String,
    modifier: Modifier = Modifier,
) {
    val palette = LocalOlivePalette.current
    val nonZero = remember(slices) { slices.filter { it.value > 0f } }
    if (nonZero.isEmpty()) {
        Text(
            text = emptyMessage,
            style = MaterialTheme.typography.bodySmall,
            color = palette.mutedInk,
        )
        return
    }
    var selectedIdx by remember(nonZero) { mutableIntStateOf(0) }
    val sweepReveal by animateFloatAsState(
        targetValue = if (animateIn) 1f else 0f,
        animationSpec = tween(700, easing = FastOutSlowInEasing),
        label = "donut_sweep",
    )
    val total = nonZero.sumOf { it.value.toDouble() }.toFloat().coerceAtLeast(0.001f)
    val activeSlice = nonZero.getOrNull(selectedIdx)

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(
            modifier = Modifier.size(114.dp),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokePx = 14.dp.toPx()
                val inset = strokePx / 2f
                val arcSize = Size(size.width - strokePx, size.height - strokePx)
                var startAngle = -90f
                val maxSweep = 360f * sweepReveal
                var swept = 0f

                nonZero.forEachIndexed { idx, slice ->
                    val rawSweep = (slice.value / total) * 360f
                    val avail = (maxSweep - swept).coerceAtLeast(0f)
                    val drawSweep = minOf(rawSweep, avail)
                    if (drawSweep > 0.5f) {
                        val isSel = idx == selectedIdx
                        drawArc(
                            color = slice.color,
                            startAngle = startAngle,
                            sweepAngle = (drawSweep - 2f).coerceAtLeast(0.5f),
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = arcSize,
                            style = Stroke(
                                width = if (isSel) strokePx + 3.dp.toPx() else strokePx,
                                cap = StrokeCap.Butt,
                            ),
                        )
                    }
                    startAngle += rawSweep
                    swept += rawSweep
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = activeSlice?.valueText ?: centerValue,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.ink,
                    maxLines = 1,
                )
                Text(
                    text = activeSlice?.label ?: centerLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.mutedInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            nonZero.forEachIndexed { idx, slice ->
                val isSel = idx == selectedIdx
                val pct = ((slice.value / total) * 100f).roundToInt()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (isSel) palette.surfaceCard else Color.Transparent)
                        .clickable { selectedIdx = idx }
                        .padding(horizontal = 6.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(slice.color),
                        )
                        Text(
                            text = slice.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Normal,
                            ),
                            color = palette.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = "$pct%",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.mutedInk,
                    )
                }
            }
        }
    }
}

@Composable
fun OliveLabeledBarRow(
    label: String,
    valueText: String,
    fraction: Float,
    animateIn: Boolean,
) {
    val palette = LocalOlivePalette.current
    val animFrac by animateFloatAsState(
        targetValue = if (animateIn) fraction.coerceIn(0f, 1f) else 0f,
        animationSpec = tween(520, easing = FastOutSlowInEasing),
        label = "labeled_bar_$label",
    )
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = palette.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelSmall,
                color = palette.mutedInk,
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(palette.background)
                .border(0.5.dp, palette.border, RoundedCornerShape(4.dp)),
        ) {
            if (animFrac > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animFrac)
                        .fillMaxHeight()
                        .background(palette.primary),
                )
            }
        }
    }
}

@Composable
fun CompactFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtle: Boolean = false,
) {
    val palette = LocalOlivePalette.current
    val bg by animateColorAsState(
        targetValue = when {
            selected && subtle -> palette.primaryMuted.copy(alpha = 0.22f)
            selected -> palette.primary
            else -> palette.background
        },
        animationSpec = tween(160),
        label = "chip_bg_$label",
    )
    val border by animateColorAsState(
        targetValue = if (selected) palette.primary else palette.border,
        animationSpec = tween(160),
        label = "chip_border_$label",
    )
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(7.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(7.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            ),
            color = when {
                selected && subtle -> palette.primary
                selected -> palette.onPrimary
                else -> palette.ink
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
