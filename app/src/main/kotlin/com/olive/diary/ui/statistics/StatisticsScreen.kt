package com.olive.diary.ui.statistics

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.olive.diary.ui.components.HairlineDivider
import com.olive.diary.ui.components.OliveDate2027
import com.olive.diary.ui.components.OliveIcons
import com.olive.diary.ui.components.OliveSegmentedTabs
import com.olive.diary.ui.components.OliveTopBar
import com.olive.diary.ui.components.PaperCard
import com.olive.diary.ui.theme.LocalOlivePalette
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.roundToInt

private enum class StatsTab(val label: String) {
    OVERVIEW("Overview"),
    DAYS("Days"),
    HABITS("Habits"),
    GOALS("Goals"),
    EXPENSES("Spend"),
}

@Composable
fun StatisticsScreen(
    viewModel: StatisticsViewModel,
    onBack: () -> Unit,
    onOpenDailyEntry: (String) -> Unit,
    onOpenRatingsChart: () -> Unit,
    onOpenHabitsGoals: () -> Unit,
) {
    val summary by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = LocalOlivePalette.current
    var selectedTab by rememberSaveable { mutableStateOf(StatsTab.OVERVIEW) }

    BackHandler(enabled = selectedTab != StatsTab.OVERVIEW) {
        selectedTab = StatsTab.OVERVIEW
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background),
    ) {
        OliveTopBar(
            title = "Statistics",
            subtitle = "Olive 2027 insights",
            onBack = onBack,
        )

        // Unified Segmented Tabs
        OliveSegmentedTabs(
            options = StatsTab.entries.map { it.label },
            selectedIndex = selectedTab.ordinal,
            onSelect = { idx -> selectedTab = StatsTab.entries[idx] },
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
        )

        AnimatedContent(
            targetState = selectedTab,
            transitionSpec = {
                val forward = targetState.ordinal >= initialState.ordinal
                (slideInHorizontally(
                    animationSpec = tween(220, easing = FastOutSlowInEasing),
                    initialOffsetX = { w -> if (forward) w / 6 else -w / 6 },
                ) + fadeIn(tween(180))) togetherWith
                    (slideOutHorizontally(
                        animationSpec = tween(180, easing = FastOutSlowInEasing),
                        targetOffsetX = { w -> if (forward) -w / 6 else w / 6 },
                    ) + fadeOut(tween(140)))
            },
            label = "stats_tab_content",
        ) { tab ->
            when (tab) {
                StatsTab.OVERVIEW -> OverviewTabContent(
                    summary = summary,
                    onOpenDailyEntry = onOpenDailyEntry,
                    onOpenRatingsChart = onOpenRatingsChart,
                    onJumpToTab = { metric ->
                        selectedTab = when (metric) {
                            OverviewGraphMetric.HABITS -> StatsTab.HABITS
                            OverviewGraphMetric.GOALS -> StatsTab.GOALS
                            OverviewGraphMetric.EXPENSES -> StatsTab.EXPENSES
                            OverviewGraphMetric.WRITING,
                            OverviewGraphMetric.DAY_RATING,
                            -> StatsTab.DAYS
                        }
                    },
                )
                StatsTab.DAYS -> DaysTabContent(
                    summary = summary,
                    onOpenDailyEntry = onOpenDailyEntry,
                )
                StatsTab.HABITS -> HabitsTabContent(
                    summary = summary,
                    onOpenDailyEntry = onOpenDailyEntry,
                    onOpenHabitsGoals = onOpenHabitsGoals,
                )
                StatsTab.GOALS -> GoalsTabContent(
                    summary = summary,
                    onOpenDailyEntry = onOpenDailyEntry,
                    onOpenHabitsGoals = onOpenHabitsGoals,
                )
                StatsTab.EXPENSES -> ExpensesTabContent(
                    summary = summary,
                    onOpenDailyEntry = onOpenDailyEntry,
                )
            }
        }
    }
}

@Composable
private fun OverviewTabContent(
    summary: StatisticsSummary,
    onOpenDailyEntry: (String) -> Unit,
    onOpenRatingsChart: () -> Unit,
    onJumpToTab: (OverviewGraphMetric) -> Unit,
) {
    val palette = LocalOlivePalette.current
    var animateIn by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { animateIn = true }

    val targetFraction = (summary.daysWrittenCount / OliveDate2027.TOTAL_DAYS.toFloat()).coerceIn(0f, 1f)
    val animatedRingFraction by animateFloatAsState(
        targetValue = if (animateIn) targetFraction else 0f,
        animationSpec = tween(750, easing = FastOutSlowInEasing),
        label = "year_ring_sweep",
    )
    val animDaysWritten by animateIntAsState(
        targetValue = if (animateIn) summary.daysWrittenCount else 0,
        animationSpec = tween(600, easing = FastOutSlowInEasing),
        label = "anim_days_written",
    )
    val animTotalWords by animateIntAsState(
        targetValue = if (animateIn) summary.totalWords else 0,
        animationSpec = tween(650, easing = FastOutSlowInEasing),
        label = "anim_total_words",
    )

    var selectedGraphMetric by remember { mutableStateOf(OverviewGraphMetric.WRITING) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Year Progress Hero Card
        PaperCard(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onJumpToTab(OverviewGraphMetric.WRITING) },
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier.size(94.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokePx = 7.dp.toPx()
                        drawArc(
                            color = palette.border,
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = Stroke(width = strokePx, cap = StrokeCap.Round),
                        )
                        drawArc(
                            color = palette.primary,
                            startAngle = -90f,
                            sweepAngle = 360f * animatedRingFraction,
                            useCenter = false,
                            style = Stroke(width = strokePx, cap = StrokeCap.Round),
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "$animDaysWritten",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.ink,
                        )
                        Text(
                            text = "/ ${OliveDate2027.TOTAL_DAYS}",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.mutedInk,
                        )
                    }
                }

                Spacer(modifier = Modifier.width(18.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "2027 Journal Summary",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.ink,
                    )
                    Text(
                        text = "$animTotalWords total words · Avg ${summary.avgWordsPerWrittenDay}/entry",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.mutedInk,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "Best run: ${summary.longestWritingRun}d",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.primary,
                        )
                        Text(
                            text = "Locked: ${summary.lockedDaysCount}",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.mutedInk,
                        )
                        if (summary.totalTables + summary.totalImages > 0) {
                            Text(
                                text = "${summary.totalTables}T · ${summary.totalImages}Img",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.mutedInk,
                            )
                        }
                    }
                }
            }
        }

        // 6 Summary Metric Cards (2x3) with comparison deltas when previous month data exists
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                StatMetricBox(
                    title = "Journal Entries",
                    value = "${summary.daysWrittenCount}",
                    sub = summary.writtenDaysMomDelta ?: "${summary.avgWordsPerWrittenDay} avg words",
                    modifier = Modifier
                        .weight(1f)
                        .clickable { selectedGraphMetric = OverviewGraphMetric.WRITING },
                )
                StatMetricBox(
                    title = "Consistency",
                    value = "${summary.writingConsistencyPercent}%",
                    sub = "${summary.daysWrittenCount}/${summary.elapsedDaysInSpan} elapsed d · ${summary.longestWritingRun}d run",
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onJumpToTab(OverviewGraphMetric.WRITING) },
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                StatMetricBox(
                    title = "Avg Day Rating",
                    value = summary.averageDayRating?.let { String.format(Locale.US, "%.1f / 5", it) } ?: "—",
                    sub = summary.dayRatingMomDelta ?: "${summary.ratedDaysCount} day(s) rated",
                    modifier = Modifier
                        .weight(1f)
                        .clickable { selectedGraphMetric = OverviewGraphMetric.DAY_RATING },
                )
                StatMetricBox(
                    title = "Habit Completion",
                    value = summary.habitConsistencyPercent?.let { "$it%" } ?: "—",
                    sub = summary.habitAvgMomDelta ?: summary.overallHabitAvg?.let {
                        String.format(Locale.US, "Avg %.1f★ · %d/%d ≥4★", it, summary.highHabitRatingsCount, summary.totalHabitRatings)
                    } ?: "${summary.habitCount} active habit(s)",
                    modifier = Modifier
                        .weight(1f)
                        .clickable { selectedGraphMetric = OverviewGraphMetric.HABITS },
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                StatMetricBox(
                    title = "Goal Progress",
                    value = summary.overallGoalCoveragePercent?.let { "$it%" } ?: "—",
                    sub = if (summary.goalCount > 0) {
                        "${summary.activeGoalCount} live · ${summary.completedGoalCount} done"
                    } else {
                        "No goals yet"
                    },
                    modifier = Modifier
                        .weight(1f)
                        .clickable { selectedGraphMetric = OverviewGraphMetric.GOALS },
                )
                StatMetricBox(
                    title = "Total Spend",
                    value = if (summary.totalExpenseEntries > 0) formatStatAmount(summary.totalExpensesAmount) else "—",
                    sub = summary.spendMomDelta ?: "${summary.totalExpenseEntries} item(s)",
                    modifier = Modifier
                        .weight(1f)
                        .clickable { selectedGraphMetric = OverviewGraphMetric.EXPENSES },
                )
            }
        }

        // GitHub-style Yearly Activity Heatmap
        YearlyActivityHeatmapCard(
            summary = summary,
            onOpenDailyEntry = onOpenDailyEntry,
        )

        // Interactive Trend Charts (Week | Month | Year)
        OverviewGraphStudioCard(
            summary = summary,
            selectedMetric = selectedGraphMetric,
            onSelectMetric = { selectedGraphMetric = it },
            onOpenRatingsChart = onOpenRatingsChart,
            onJumpToTab = onJumpToTab,
        )

        // Personal Insights (strictly data-backed with sample counts)
        if (summary.personalInsights.isNotEmpty()) {
            PersonalInsightsCard(insights = summary.personalInsights)
        }

        // Habit x Mood & Spend Correlations (pure local statistics)
        HabitMoodSpendCorrelationCard(
            summary = summary,
            animateIn = animateIn,
        )

        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun DaysTabContent(
    summary: StatisticsSummary,
    onOpenDailyEntry: (String) -> Unit,
) {
    val palette = LocalOlivePalette.current
    var selectedMonth by remember { mutableStateOf(OliveDate2027.defaultMonth2027()) }
    var selectedDate by remember { mutableStateOf(OliveDate2027.todayClampedTo2027()) }
    val dateFmt = remember { DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.getDefault()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Month Heatmap Grid
        PaperCard {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    val canBack = OliveDate2027.canStepMonth(selectedMonth, -1)
                    val canForward = OliveDate2027.canStepMonth(selectedMonth, 1)
                    IconButton(
                        onClick = { selectedMonth = OliveDate2027.stepMonth(selectedMonth, -1) },
                        enabled = canBack,
                    ) {
                        Icon(
                            imageVector = OliveIcons.ChevronLeft,
                            contentDescription = "Previous month",
                            tint = if (canBack) palette.ink else palette.border,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Text(
                        text = OliveDate2027.formatMonthYear(selectedMonth),
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.ink,
                    )
                    IconButton(
                        onClick = { selectedMonth = OliveDate2027.stepMonth(selectedMonth, 1) },
                        enabled = canForward,
                    ) {
                        Icon(
                            imageVector = OliveIcons.ChevronRight,
                            contentDescription = "Next month",
                            tint = if (canForward) palette.ink else palette.border,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                val cells = remember(selectedMonth) { OliveDate2027.monthGridCells(selectedMonth) }
                Row(modifier = Modifier.fillMaxWidth()) {
                    listOf("S", "M", "T", "W", "T", "F", "S").forEach { d ->
                        Text(
                            text = d,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.mutedInk,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))

                cells.chunked(7).forEach { week ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        week.forEach { date ->
                            if (date == null) {
                                Spacer(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(1f),
                                )
                            } else {
                                val detail = summary.dayDetailsByDate[date]
                                val intensity = detail?.intensity ?: 0
                                val isSelected = date == selectedDate
                                val cellColor by animateColorAsState(
                                    targetValue = when (intensity) {
                                        4 -> palette.primary
                                        3 -> palette.primary.copy(alpha = 0.72f)
                                        2 -> palette.primary.copy(alpha = 0.45f)
                                        1 -> palette.primary.copy(alpha = 0.22f)
                                        else -> palette.background
                                    },
                                    animationSpec = tween(180),
                                    label = "heat_cell_${date.dayOfMonth}",
                                )
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(1f)
                                        .padding(1.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(cellColor)
                                        .border(
                                            width = if (isSelected) 1.5.dp else 0.5.dp,
                                            color = if (isSelected) palette.ink else palette.border,
                                            shape = RoundedCornerShape(6.dp),
                                        )
                                        .clickable { selectedDate = date },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = date.dayOfMonth.toString(),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = if (intensity > 0 || isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                        ),
                                        color = if (intensity >= 3) palette.onPrimary else palette.ink,
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                }
            }
        }

        // Selected Day Detail Card + Jump Button
        val activeDetail = summary.dayDetailsByDate[selectedDate]
        AnimatedContent(
            targetState = selectedDate to activeDetail,
            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
            label = "selected_day_detail",
        ) { (date, detail) ->
            PaperCard(borderColor = palette.primary.copy(alpha = 0.5f)) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = date.format(dateFmt),
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.ink,
                        )
                        if (detail?.isLocked == true) {
                            Icon(
                                imageVector = OliveIcons.Lock,
                                contentDescription = "Locked",
                                tint = palette.primary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }

                    if (detail == null || !detail.hasAnyActivity) {
                        Text(
                            text = "Nothing written or rated on this day yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.mutedInk,
                        )
                    } else {
                        if (detail.dayTitle.isNotBlank()) {
                            Text(
                                text = detail.dayTitle,
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                color = palette.ink,
                            )
                        }
                        val parts = buildList {
                            if (detail.hasWriting) add("${detail.wordCount} words")
                            if (detail.tableCount > 0) add("${detail.tableCount} table(s)")
                            if (detail.imageCount > 0) add("${detail.imageCount} image(s)")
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
                        }
                        Text(
                            text = parts.joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.mutedInk,
                        )
                    }

                    Button(
                        onClick = { onOpenDailyEntry(OliveDate2027.formatIso(date)) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.primary,
                            contentColor = palette.onPrimary,
                        ),
                        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                        contentPadding = PaddingValues(vertical = 10.dp),
                    ) {
                        Text("Open Day Page →")
                    }
                }
            }
        }

        // Chronological Written / Active Days List (1-tap jump)
        if (summary.ratedDaysCount > 0) {
            var animateDaysDonut by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) { animateDaysDonut = true }
            PaperCard {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "Day Rating Mix",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.ink,
                    )
                    val slices = listOf(
                        5 to palette.primary,
                        4 to palette.primaryMuted,
                        3 to palette.primary.copy(alpha = 0.55f),
                        2 to palette.mutedInk.copy(alpha = 0.65f),
                        1 to palette.error.copy(alpha = 0.78f),
                    ).map { (score, col) ->
                        val count = summary.dayRatingDistribution[score] ?: 0
                        DonutSlice(
                            label = "$score / 5",
                            value = count.toFloat(),
                            valueText = "${count}d",
                            color = col,
                        )
                    }
                    OliveDonutChart(
                        slices = slices,
                        centerLabel = "Rated",
                        centerValue = "${summary.ratedDaysCount}d",
                        animateIn = animateDaysDonut,
                        emptyMessage = "Rate days using the top dial on any daily page.",
                    )
                }
            }
        }

        if (summary.daysWrittenCount > 0) {
            var animateDowWriting by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) { animateDowWriting = true }
            var selectedWriteDowIdx by remember { mutableIntStateOf(0) }
            PaperCard {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "Writing Rhythm by Weekday",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.ink,
                    )
                    val dowWritePoints = remember(summary.weekdayWritingStats) {
                        summary.weekdayWritingStats.map { w ->
                            GraphPoint(
                                shortLabel = w.shortLabel,
                                value = if (w.writtenDays > 0) w.writtenDays.toFloat() else null,
                                detailTitle = w.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, Locale.getDefault()),
                                detailSubtitle = if (w.writtenDays > 0) {
                                    "${w.writtenDays} entry(s) · avg ${w.avgWords} words"
                                } else {
                                    "No entries"
                                },
                            )
                        }
                    }
                    val maxDays = (dowWritePoints.mapNotNull { it.value }.maxOrNull() ?: 1f).coerceAtLeast(1f)
                    OliveAnimatedBarGraph(
                        points = dowWritePoints,
                        maxValue = maxDays,
                        minValue = 0f,
                        selectedIndex = selectedWriteDowIdx.coerceIn(0, (dowWritePoints.size - 1).coerceAtLeast(0)),
                        onSelectIndex = { selectedWriteDowIdx = it },
                        animateIn = animateDowWriting,
                        emptyMessage = "Write entries to see your weekday rhythm.",
                    )
                }
            }
        }

        if (summary.writtenDaysList.isNotEmpty()) {
            Text(
                text = "All Active Days (${summary.writtenDaysList.size})",
                style = MaterialTheme.typography.titleSmall,
                color = palette.mutedInk,
            )
            PaperCard {
                summary.writtenDaysList.forEachIndexed { idx, day ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenDailyEntry(OliveDate2027.formatIso(day.date)) }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = day.date.format(dateFmt),
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = palette.ink,
                            )
                            val subtitle = buildList {
                                if (day.dayTitle.isNotBlank()) add(day.dayTitle)
                                if (day.hasWriting) add("${day.wordCount} words")
                                if (day.habitRatingsCount > 0) add("${day.habitRatingsCount} habit(s)")
                                if (day.goalRatingsCount > 0) add("${day.goalRatingsCount} goal(s)")
                                if (day.expenseCount > 0) add("Spend ${formatStatAmount(day.expenseTotal)}")
                            }.joinToString(" · ")
                            if (subtitle.isNotEmpty()) {
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.mutedInk,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        if (day.dayRating != null) {
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(palette.primary),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = day.dayRating.toString(),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = palette.onPrimary,
                                )
                            }
                        }
                    }
                    if (idx < summary.writtenDaysList.lastIndex) {
                        HairlineDivider()
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun HabitsTabContent(
    summary: StatisticsSummary,
    onOpenDailyEntry: (String) -> Unit,
    onOpenHabitsGoals: () -> Unit,
) {
    val palette = LocalOlivePalette.current
    var animateIn by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { animateIn = true }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (summary.habitStats.isEmpty()) {
            PaperCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "No habits tracked yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.mutedInk,
                    )
                    Button(
                        onClick = onOpenHabitsGoals,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.primary,
                            contentColor = palette.onPrimary,
                        ),
                        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                    ) {
                        Text("Create Habits")
                    }
                }
            }
        } else {
            // Top Habits Summary Graph Card (Comparison Bars vs Monthly Line vs Rating Mix Donut)
            var habitGraphMode by remember { mutableStateOf(GraphVisualMode.BARS) }
            var selectedHabitBarIdx by remember { mutableIntStateOf(0) }
            val defaultMonthIdx = remember {
                OliveDate2027.ALL_MONTHS.indexOf(OliveDate2027.defaultMonth2027()).coerceAtLeast(0)
            }
            var selectedHabitLineIdx by remember { mutableIntStateOf(defaultMonthIdx) }

            PaperCard {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Habits Graph",
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.ink,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            CompactFilterChip(
                                label = "Compare",
                                selected = habitGraphMode == GraphVisualMode.BARS,
                                onClick = { habitGraphMode = GraphVisualMode.BARS },
                                subtle = true,
                            )
                            CompactFilterChip(
                                label = "Line",
                                selected = habitGraphMode == GraphVisualMode.LINE,
                                onClick = { habitGraphMode = GraphVisualMode.LINE },
                                subtle = true,
                            )
                            CompactFilterChip(
                                label = "Mix",
                                selected = habitGraphMode == GraphVisualMode.BREAKDOWN,
                                onClick = { habitGraphMode = GraphVisualMode.BREAKDOWN },
                                subtle = true,
                            )
                        }
                    }

                    when (habitGraphMode) {
                        GraphVisualMode.BARS -> {
                            val habitPoints = remember(summary.habitStats) {
                                summary.habitStats.map { h ->
                                    GraphPoint(
                                        shortLabel = h.title.take(6),
                                        value = h.averageStars,
                                        detailTitle = h.title,
                                        detailSubtitle = h.averageStars?.let {
                                            String.format(Locale.US, "%.1f ★ · %d day(s)", it, h.ratedDaysCount)
                                        } ?: "No ratings yet",
                                    )
                                }
                            }
                            OliveAnimatedBarGraph(
                                points = habitPoints,
                                maxValue = 5f,
                                minValue = 0f,
                                selectedIndex = selectedHabitBarIdx.coerceIn(0, (habitPoints.size - 1).coerceAtLeast(0)),
                                onSelectIndex = { selectedHabitBarIdx = it },
                                animateIn = animateIn,
                                emptyMessage = "Rate habits on daily pages to plot comparison bars.",
                            )
                        }
                        GraphVisualMode.LINE -> {
                            val monthlyHabitPoints = remember(summary.monthlyStats) {
                                summary.monthlyStats.map { m ->
                                    GraphPoint(
                                        shortLabel = OliveDate2027.shortMonthName(m.yearMonth).take(1),
                                        value = m.avgHabitStars,
                                        detailTitle = OliveDate2027.formatMonthYear(m.yearMonth),
                                        detailSubtitle = m.avgHabitStars?.let {
                                            String.format(Locale.US, "Avg %.1f ★ · %d rating(s)", it, m.habitRatingsCount)
                                        } ?: "No habit ratings",
                                    )
                                }
                            }
                            OliveAnimatedLineGraph(
                                points = monthlyHabitPoints,
                                minValue = 1f,
                                maxValue = 5f,
                                selectedIndex = selectedHabitLineIdx.coerceIn(0, (monthlyHabitPoints.size - 1).coerceAtLeast(0)),
                                onSelectIndex = { selectedHabitLineIdx = it },
                                yAxisLabels = listOf("5★", "3★", "1★"),
                                animateIn = animateIn,
                                emptyMessage = "Rate habits on daily pages to plot monthly trend.",
                            )
                        }
                        GraphVisualMode.BREAKDOWN -> {
                            val slices = listOf(
                                5 to palette.primary,
                                4 to palette.primaryMuted,
                                3 to palette.primary.copy(alpha = 0.55f),
                                2 to palette.mutedInk.copy(alpha = 0.65f),
                                1 to palette.error.copy(alpha = 0.78f),
                            ).map { (stars, col) ->
                                val cnt = summary.habitRatingDistribution[stars] ?: 0
                                DonutSlice(
                                    label = "$stars★",
                                    value = cnt.toFloat(),
                                    valueText = "$cnt",
                                    color = col,
                                )
                            }
                            OliveDonutChart(
                                slices = slices,
                                centerLabel = "Total",
                                centerValue = "${summary.totalHabitRatings}",
                                animateIn = animateIn,
                                emptyMessage = "Rate habits on daily pages to see star distribution.",
                            )
                        }
                    }
                }
            }

            val shortFmt = remember { DateTimeFormatter.ofPattern("MMM d", Locale.getDefault()) }
            summary.habitStats.forEach { habit ->
                PaperCard {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = habit.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.ink,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = habit.averageStars?.let {
                                    String.format(Locale.US, "%.1f ★", it)
                                } ?: "No ratings",
                                style = MaterialTheme.typography.titleSmall,
                                color = palette.primary,
                            )
                        }

                        // Animated 5-star progress meter
                        val avgFrac = ((habit.averageStars ?: 0f) / 5f).coerceIn(0f, 1f)
                        val animAvgFrac by animateFloatAsState(
                            targetValue = if (animateIn) avgFrac else 0f,
                            animationSpec = tween(550, easing = FastOutSlowInEasing),
                            label = "habit_bar_${habit.habitId}",
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(palette.background)
                                .border(0.5.dp, palette.border, RoundedCornerShape(4.dp)),
                        ) {
                            if (animAvgFrac > 0f) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(animAvgFrac)
                                        .fillMaxHeight()
                                        .background(palette.primary),
                                )
                            }
                        }

                        Text(
                            text = "${habit.ratedDaysCount} day(s) rated · ${habit.fiveStarCount} five-star day(s)",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.mutedInk,
                        )

                        if (habit.chronologicalSeries.isNotEmpty()) {
                            OliveCompactSparklineChart(
                                series = habit.chronologicalSeries,
                                animateIn = animateIn,
                            )
                        }

                        // Star distribution 5..1
                        val total = habit.ratedDaysCount.coerceAtLeast(1)
                        for (star in 5 downTo 1) {
                            val c = habit.distribution[star] ?: 0
                            AnimatedDistributionRow(
                                label = "$star★",
                                count = c,
                                targetFraction = if (animateIn && c > 0) (c.toFloat() / total).coerceIn(0.03f, 1f) else 0f,
                            )
                        }

                        if (habit.recentRatedDates.isNotEmpty()) {
                            HairlineDivider()
                            Text(
                                text = "Recent days (tap to open)",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.mutedInk,
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                habit.recentRatedDates.forEach { (date, stars) ->
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(palette.background)
                                            .border(1.dp, palette.border, RoundedCornerShape(6.dp))
                                            .clickable {
                                                onOpenDailyEntry(OliveDate2027.formatIso(date))
                                            }
                                            .padding(horizontal = 8.dp, vertical = 5.dp),
                                    ) {
                                        Text(
                                            text = "${date.format(shortFmt)} · $stars★",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.ink,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun GoalsTabContent(
    summary: StatisticsSummary,
    onOpenDailyEntry: (String) -> Unit,
    onOpenHabitsGoals: () -> Unit,
) {
    val palette = LocalOlivePalette.current
    var animateIn by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { animateIn = true }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (summary.goalStats.isEmpty()) {
            PaperCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "No goals created yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.mutedInk,
                    )
                    Button(
                        onClick = onOpenHabitsGoals,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.primary,
                            contentColor = palette.onPrimary,
                        ),
                        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                    ) {
                        Text("Create Goals")
                    }
                }
            }
        } else {
            // Top Goals Summary Graph Card (Progress Bars vs Monthly Line vs Status Mix Donut)
            var goalGraphMode by remember { mutableStateOf(GraphVisualMode.BARS) }
            var statusFilter by remember { mutableStateOf<GoalStatus?>(null) }
            var selectedGoalBarIdx by remember { mutableIntStateOf(0) }
            val defaultMonthIdx = remember {
                OliveDate2027.ALL_MONTHS.indexOf(OliveDate2027.defaultMonth2027()).coerceAtLeast(0)
            }
            var selectedGoalLineIdx by remember { mutableIntStateOf(defaultMonthIdx) }

            PaperCard {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Goals Graph",
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.ink,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            CompactFilterChip(
                                label = "Progress %",
                                selected = goalGraphMode == GraphVisualMode.BARS,
                                onClick = { goalGraphMode = GraphVisualMode.BARS },
                                subtle = true,
                            )
                            CompactFilterChip(
                                label = "Line",
                                selected = goalGraphMode == GraphVisualMode.LINE,
                                onClick = { goalGraphMode = GraphVisualMode.LINE },
                                subtle = true,
                            )
                            CompactFilterChip(
                                label = "Mix",
                                selected = goalGraphMode == GraphVisualMode.BREAKDOWN,
                                onClick = { goalGraphMode = GraphVisualMode.BREAKDOWN },
                                subtle = true,
                            )
                        }
                    }

                    when (goalGraphMode) {
                        GraphVisualMode.BARS -> {
                            val goalPoints = remember(summary.goalStats) {
                                summary.goalStats.map { g ->
                                    val pct = g.coverageFraction * 100f
                                    val avgText = g.averageStars?.let {
                                        String.format(Locale.US, " · %.1f★", it)
                                    }.orEmpty()
                                    GraphPoint(
                                        shortLabel = g.title.take(6),
                                        value = pct,
                                        detailTitle = "${g.title} (${g.status.label})",
                                        detailSubtitle = "${pct.roundToInt()}% (${g.ratedDaysCount}/${g.spanDays}d)$avgText",
                                    )
                                }
                            }
                            OliveAnimatedBarGraph(
                                points = goalPoints,
                                maxValue = 100f,
                                minValue = 0f,
                                selectedIndex = selectedGoalBarIdx.coerceIn(0, (goalPoints.size - 1).coerceAtLeast(0)),
                                onSelectIndex = { selectedGoalBarIdx = it },
                                animateIn = animateIn,
                                emptyMessage = "Create goals to track completion bars.",
                            )
                        }
                        GraphVisualMode.LINE -> {
                            val monthlyGoalPoints = remember(summary.monthlyStats) {
                                summary.monthlyStats.map { m ->
                                    GraphPoint(
                                        shortLabel = OliveDate2027.shortMonthName(m.yearMonth).take(1),
                                        value = m.avgGoalStars,
                                        detailTitle = OliveDate2027.formatMonthYear(m.yearMonth),
                                        detailSubtitle = m.avgGoalStars?.let {
                                            String.format(Locale.US, "Avg %.1f ★ · %d rating(s)", it, m.goalRatingsCount)
                                        } ?: "No goal ratings",
                                    )
                                }
                            }
                            OliveAnimatedLineGraph(
                                points = monthlyGoalPoints,
                                minValue = 1f,
                                maxValue = 5f,
                                selectedIndex = selectedGoalLineIdx.coerceIn(0, (monthlyGoalPoints.size - 1).coerceAtLeast(0)),
                                onSelectIndex = { selectedGoalLineIdx = it },
                                yAxisLabels = listOf("5★", "3★", "1★"),
                                animateIn = animateIn,
                                emptyMessage = "Rate goals on daily pages to plot monthly trend.",
                            )
                        }
                        GraphVisualMode.BREAKDOWN -> {
                            val statusColors = mapOf(
                                GoalStatus.ACTIVE to palette.primary,
                                GoalStatus.COMPLETED to palette.primaryMuted,
                                GoalStatus.UPCOMING to palette.mutedInk.copy(alpha = 0.65f),
                            )
                            val slices = GoalStatus.entries.map { st ->
                                val count = summary.goalStats.count { it.status == st }
                                DonutSlice(
                                    label = st.label,
                                    value = count.toFloat(),
                                    valueText = "$count",
                                    color = statusColors[st] ?: palette.primary,
                                )
                            }
                            OliveDonutChart(
                                slices = slices,
                                centerLabel = "Goals",
                                centerValue = "${summary.goalCount}",
                                animateIn = animateIn,
                                emptyMessage = "No goals created yet.",
                            )
                        }
                    }
                }
            }

            // Status filter chips: All | Active | Completed | Upcoming
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                CompactFilterChip(
                    label = "All (${summary.goalStats.size})",
                    selected = statusFilter == null,
                    onClick = { statusFilter = null },
                    modifier = Modifier.weight(1f),
                    subtle = true,
                )
                GoalStatus.entries.forEach { st ->
                    val cnt = summary.goalStats.count { it.status == st }
                    CompactFilterChip(
                        label = "${st.label} ($cnt)",
                        selected = statusFilter == st,
                        onClick = { statusFilter = st },
                        modifier = Modifier.weight(1f),
                        subtle = true,
                    )
                }
            }

            val visibleGoals = remember(summary.goalStats, statusFilter) {
                if (statusFilter == null) summary.goalStats else summary.goalStats.filter { it.status == statusFilter }
            }
            val shortFmt = remember { DateTimeFormatter.ofPattern("MMM d", Locale.getDefault()) }
            val fullFmt = remember { DateTimeFormatter.ofPattern("MMM d, ''yy", Locale.getDefault()) }
            if (visibleGoals.isEmpty()) {
                PaperCard {
                    Text(
                        text = "No ${statusFilter?.label?.lowercase() ?: ""} goals right now.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.mutedInk,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
            visibleGoals.forEach { goal ->
                PaperCard {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = goal.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.ink,
                                )
                                Text(
                                    text = "${goal.startDate.format(fullFmt)} – ${goal.endDate.format(fullFmt)} (${goal.spanDays}d)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.mutedInk,
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (goal.status == GoalStatus.ACTIVE) palette.primary
                                        else palette.background,
                                    )
                                    .border(1.dp, palette.border, RoundedCornerShape(12.dp))
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                            ) {
                                Text(
                                    text = goal.status.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (goal.status == GoalStatus.ACTIVE) palette.onPrimary else palette.mutedInk,
                                )
                            }
                        }

                        // Coverage bar (rated days out of goal span)
                        val animCov by animateFloatAsState(
                            targetValue = if (animateIn) goal.coverageFraction else 0f,
                            animationSpec = tween(550, easing = FastOutSlowInEasing),
                            label = "goal_cov_${goal.goalId}",
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(palette.background)
                                .border(0.5.dp, palette.border, RoundedCornerShape(4.dp)),
                        ) {
                            if (animCov > 0f) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(animCov)
                                        .fillMaxHeight()
                                        .background(palette.primary),
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "${goal.ratedDaysCount}/${goal.spanDays} days rated",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.mutedInk,
                            )
                            Text(
                                text = goal.averageStars?.let {
                                    String.format(Locale.US, "Avg %.1f ★", it)
                                } ?: "No ratings",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = palette.primary,
                            )
                        }

                        if (goal.chronologicalSeries.isNotEmpty()) {
                            OliveCompactSparklineChart(
                                series = goal.chronologicalSeries,
                                animateIn = animateIn,
                            )
                        }

                        if (goal.recentRatedDates.isNotEmpty()) {
                            HairlineDivider()
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                goal.recentRatedDates.forEach { (date, stars) ->
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(palette.background)
                                            .border(1.dp, palette.border, RoundedCornerShape(6.dp))
                                            .clickable {
                                                onOpenDailyEntry(OliveDate2027.formatIso(date))
                                            }
                                            .padding(horizontal = 8.dp, vertical = 5.dp),
                                    ) {
                                        Text(
                                            text = "${date.format(shortFmt)} · $stars★",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.ink,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
    }
}

private enum class SpendGranularity(val label: String) {
    DAY("Day"),
    WEEK("Week"),
    MONTH("Month"),
    ITEMS("Items"),
}

private enum class SpendLogView(val label: String) {
    DAILY("Daily"),
    WEEKLY("Weekly"),
    MONTHLY("Monthly"),
}

@Composable
private fun ExpensesTabContent(
    summary: StatisticsSummary,
    onOpenDailyEntry: (String) -> Unit,
) {
    val palette = LocalOlivePalette.current
    var animateIn by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { animateIn = true }

    var granularity by remember { mutableStateOf(SpendGranularity.WEEK) }
    var graphMode by remember { mutableStateOf(GraphVisualMode.BARS) }
    var logView by remember { mutableStateOf(SpendLogView.DAILY) }

    val defaultMonth = remember(summary.referenceDate) { YearMonth.from(summary.referenceDate) }
    var dayMonth by remember { mutableStateOf(defaultMonth) }
    var selectedDayIdx by remember(dayMonth) {
        mutableIntStateOf((summary.referenceDate.dayOfMonth - 1).coerceIn(0, dayMonth.lengthOfMonth() - 1))
    }

    val weeksPerPage = 10
    val weekWindows = remember(summary.weeklyExpenseStats) {
        if (summary.weeklyExpenseStats.isEmpty()) emptyList()
        else summary.weeklyExpenseStats.chunked(weeksPerPage)
    }
    val defaultWeekWindowIdx = remember(weekWindows, summary.referenceDate) {
        val refMon = summary.referenceDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        weekWindows.indexOfFirst { win -> win.any { it.weekStart == refMon } }.coerceAtLeast(0)
    }
    var weekWindowIdx by remember { mutableIntStateOf(defaultWeekWindowIdx) }
    var selectedWeekInWindowIdx by remember(weekWindowIdx) { mutableIntStateOf(0) }

    val defaultMonthIdx = remember {
        OliveDate2027.ALL_MONTHS.indexOf(OliveDate2027.defaultMonth2027()).coerceAtLeast(0)
    }
    var selectedMonthIdx by remember { mutableIntStateOf(defaultMonthIdx) }
    var selectedDowIdx by remember { mutableIntStateOf(0) }

    val dateFmt = remember { DateTimeFormatter.ofPattern("EEE, MMM d, ''yy", Locale.getDefault()) }
    val shortFmt = remember { DateTimeFormatter.ofPattern("MMM d", Locale.getDefault()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 2x2 Detailed Spend Summary Cards
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                StatMetricBox(
                    title = "Total Spend",
                    value = formatStatAmount(summary.totalExpensesAmount),
                    sub = "${summary.totalExpenseEntries} item(s) · ${summary.expenseDaysCount}d",
                    modifier = Modifier.weight(1f),
                )
                StatMetricBox(
                    title = "This Month",
                    value = formatStatAmount(summary.thisMonthSpend),
                    sub = spendDeltaLabel(summary.thisMonthSpend, summary.prevMonthSpend, "prev mo"),
                    modifier = Modifier.weight(1f),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                StatMetricBox(
                    title = "This Week",
                    value = formatStatAmount(summary.thisWeekSpend),
                    sub = spendDeltaLabel(summary.thisWeekSpend, summary.prevWeekSpend, "prev wk"),
                    modifier = Modifier.weight(1f),
                )
                StatMetricBox(
                    title = "Avg / Active Day",
                    value = summary.avgSpendPerExpenseDay?.let { formatStatAmount(it) } ?: "—",
                    sub = summary.avgWeeklySpendActive?.let {
                        "Avg ${formatStatAmount(it)} / wk"
                    } ?: "No active weeks",
                    modifier = Modifier.weight(1f),
                )
            }
        }

        summary.highestSpendDay?.let { peak ->
            PaperCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenDailyEntry(OliveDate2027.formatIso(peak.date)) },
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "Peak Spend Day",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.mutedInk,
                        )
                        Text(
                            text = peak.date.format(dateFmt),
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.ink,
                        )
                    }
                    Text(
                        text = "${formatStatAmount(peak.totalAmount)} →",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.primary,
                    )
                }
            }
        }

        // Interactive Day / Week / Month / Items Graph Card
        PaperCard {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Spend Graphs",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.ink,
                    )
                    if (granularity != SpendGranularity.ITEMS) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            CompactFilterChip(
                                label = "Bars",
                                selected = graphMode == GraphVisualMode.BARS,
                                onClick = { graphMode = GraphVisualMode.BARS },
                                subtle = true,
                            )
                            CompactFilterChip(
                                label = "Line",
                                selected = graphMode == GraphVisualMode.LINE,
                                onClick = { graphMode = GraphVisualMode.LINE },
                                subtle = true,
                            )
                        }
                    }
                }

                // Timeframe granularity selector: Day | Week | Month | Items
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    SpendGranularity.entries.forEach { g ->
                        CompactFilterChip(
                            label = g.label,
                            selected = granularity == g,
                            onClick = { granularity = g },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                when (granularity) {
                    SpendGranularity.DAY -> {
                        val canPrevMonth = OliveDate2027.canStepMonth(dayMonth, -1)
                        val canNextMonth = OliveDate2027.canStepMonth(dayMonth, 1)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(
                                onClick = { dayMonth = OliveDate2027.stepMonth(dayMonth, -1) },
                                enabled = canPrevMonth,
                            ) {
                                Icon(
                                    imageVector = OliveIcons.ChevronLeft,
                                    contentDescription = "Previous month",
                                    tint = if (canPrevMonth) palette.ink else palette.border,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Text(
                                text = OliveDate2027.formatMonthYear(dayMonth),
                                style = MaterialTheme.typography.titleSmall,
                                color = palette.ink,
                            )
                            IconButton(
                                onClick = { dayMonth = OliveDate2027.stepMonth(dayMonth, 1) },
                                enabled = canNextMonth,
                            ) {
                                Icon(
                                    imageVector = OliveIcons.ChevronRight,
                                    contentDescription = "Next month",
                                    tint = if (canNextMonth) palette.ink else palette.border,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }

                        val daysInMonth = (1..dayMonth.lengthOfMonth()).map { dayMonth.atDay(it) }
                        val dailyPoints = remember(summary.dayDetailsByDate, dayMonth) {
                            daysInMonth.map { date ->
                                val detail = summary.dayDetailsByDate[date]
                                val count = detail?.expenseCount ?: 0
                                val total = detail?.expenseTotal ?: 0.0
                                GraphPoint(
                                    shortLabel = if (date.dayOfMonth == 1 || date.dayOfMonth % 5 == 0) {
                                        date.dayOfMonth.toString()
                                    } else {
                                        ""
                                    },
                                    value = if (count > 0) total.toFloat() else null,
                                    detailTitle = date.format(dateFmt),
                                    detailSubtitle = if (count > 0) {
                                        "${formatStatAmount(total)} · $count item(s)"
                                    } else {
                                        "No expenses"
                                    },
                                )
                            }
                        }
                        val safeIdx = selectedDayIdx.coerceIn(0, (dailyPoints.size - 1).coerceAtLeast(0))
                        val maxDaySpend = (dailyPoints.mapNotNull { it.value }.maxOrNull() ?: 1f).coerceAtLeast(1f)
                        if (graphMode == GraphVisualMode.LINE) {
                            OliveAnimatedLineGraph(
                                points = dailyPoints,
                                minValue = 0f,
                                maxValue = maxDaySpend,
                                selectedIndex = safeIdx,
                                onSelectIndex = { selectedDayIdx = it },
                                yAxisLabels = listOf(
                                    formatStatAmount(maxDaySpend.toDouble()),
                                    formatStatAmount((maxDaySpend / 2f).toDouble()),
                                    "0",
                                ),
                                animateIn = animateIn,
                                emptyMessage = "No expenses logged in ${OliveDate2027.formatMonthYear(dayMonth)}.",
                            )
                        } else {
                            OliveAnimatedBarGraph(
                                points = dailyPoints,
                                maxValue = maxDaySpend,
                                minValue = 0f,
                                selectedIndex = safeIdx,
                                onSelectIndex = { selectedDayIdx = it },
                                animateIn = animateIn,
                                emptyMessage = "No expenses logged in ${OliveDate2027.formatMonthYear(dayMonth)}.",
                            )
                        }
                        val inspectedDate = daysInMonth.getOrNull(safeIdx)
                        if (inspectedDate != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                            ) {
                                Text(
                                    text = "Open ${inspectedDate.format(shortFmt)} Page →",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.primary,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable { onOpenDailyEntry(OliveDate2027.formatIso(inspectedDate)) }
                                        .padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }

                    SpendGranularity.WEEK -> {
                        val safeWinIdx = weekWindowIdx.coerceIn(0, (weekWindows.size - 1).coerceAtLeast(0))
                        val currentWeeks = weekWindows.getOrNull(safeWinIdx).orEmpty()
                        val canPrevWin = safeWinIdx > 0
                        val canNextWin = safeWinIdx < weekWindows.lastIndex
                        val winLabel = if (currentWeeks.isNotEmpty()) {
                            "${currentWeeks.first().weekStart.format(shortFmt)} – ${currentWeeks.last().weekEnd.format(shortFmt)}"
                        } else {
                            "Weeks"
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(
                                onClick = { weekWindowIdx = (safeWinIdx - 1).coerceAtLeast(0) },
                                enabled = canPrevWin,
                            ) {
                                Icon(
                                    imageVector = OliveIcons.ChevronLeft,
                                    contentDescription = "Previous weeks",
                                    tint = if (canPrevWin) palette.ink else palette.border,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Text(
                                text = winLabel,
                                style = MaterialTheme.typography.titleSmall,
                                color = palette.ink,
                            )
                            IconButton(
                                onClick = { weekWindowIdx = (safeWinIdx + 1).coerceAtMost(weekWindows.lastIndex) },
                                enabled = canNextWin,
                            ) {
                                Icon(
                                    imageVector = OliveIcons.ChevronRight,
                                    contentDescription = "Next weeks",
                                    tint = if (canNextWin) palette.ink else palette.border,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }

                        val weekPoints = remember(currentWeeks) {
                            currentWeeks.map { w ->
                                val topSuffix = w.topItem?.let { " · Top: $it" }.orEmpty()
                                GraphPoint(
                                    shortLabel = "${w.weekStart.dayOfMonth}/${w.weekStart.monthValue}",
                                    value = if (w.entryCount > 0) w.totalAmount.toFloat() else null,
                                    detailTitle = "${w.weekStart.format(shortFmt)} – ${w.weekEnd.format(shortFmt)}",
                                    detailSubtitle = if (w.entryCount > 0) {
                                        "${formatStatAmount(w.totalAmount)} · ${w.entryCount} item(s)$topSuffix"
                                    } else {
                                        "No expenses"
                                    },
                                )
                            }
                        }
                        val safeWeekIdx = selectedWeekInWindowIdx.coerceIn(0, (weekPoints.size - 1).coerceAtLeast(0))
                        val maxWeekSpend = (weekPoints.mapNotNull { it.value }.maxOrNull() ?: 1f).coerceAtLeast(1f)
                        if (graphMode == GraphVisualMode.LINE) {
                            OliveAnimatedLineGraph(
                                points = weekPoints,
                                minValue = 0f,
                                maxValue = maxWeekSpend,
                                selectedIndex = safeWeekIdx,
                                onSelectIndex = { selectedWeekInWindowIdx = it },
                                yAxisLabels = listOf(
                                    formatStatAmount(maxWeekSpend.toDouble()),
                                    formatStatAmount((maxWeekSpend / 2f).toDouble()),
                                    "0",
                                ),
                                animateIn = animateIn,
                                emptyMessage = "No expenses logged in this 10-week window.",
                            )
                        } else {
                            OliveAnimatedBarGraph(
                                points = weekPoints,
                                maxValue = maxWeekSpend,
                                minValue = 0f,
                                selectedIndex = safeWeekIdx,
                                onSelectIndex = { selectedWeekInWindowIdx = it },
                                animateIn = animateIn,
                                emptyMessage = "No expenses logged in this 10-week window.",
                            )
                        }
                    }

                    SpendGranularity.MONTH -> {
                        val monthlyPoints = remember(summary.monthlyStats) {
                            summary.monthlyStats.map { m ->
                                GraphPoint(
                                    shortLabel = OliveDate2027.shortMonthName(m.yearMonth).take(1),
                                    value = if (m.expenseCount > 0) m.expenseTotal.toFloat() else null,
                                    detailTitle = OliveDate2027.formatMonthYear(m.yearMonth),
                                    detailSubtitle = if (m.expenseCount > 0) {
                                        "${formatStatAmount(m.expenseTotal)} · ${m.expenseCount} item(s)"
                                    } else {
                                        "No expenses"
                                    },
                                )
                            }
                        }
                        val maxMonthlySpend = (monthlyPoints.mapNotNull { it.value }.maxOrNull() ?: 1f).coerceAtLeast(1f)
                        if (graphMode == GraphVisualMode.LINE) {
                            OliveAnimatedLineGraph(
                                points = monthlyPoints,
                                minValue = 0f,
                                maxValue = maxMonthlySpend,
                                selectedIndex = selectedMonthIdx.coerceIn(0, (monthlyPoints.size - 1).coerceAtLeast(0)),
                                onSelectIndex = { selectedMonthIdx = it },
                                yAxisLabels = listOf(
                                    formatStatAmount(maxMonthlySpend.toDouble()),
                                    formatStatAmount((maxMonthlySpend / 2f).toDouble()),
                                    "0",
                                ),
                                animateIn = animateIn,
                                emptyMessage = "Add expenses from any daily page to see monthly trend.",
                            )
                        } else {
                            OliveAnimatedBarGraph(
                                points = monthlyPoints,
                                maxValue = maxMonthlySpend,
                                minValue = 0f,
                                selectedIndex = selectedMonthIdx.coerceIn(0, (monthlyPoints.size - 1).coerceAtLeast(0)),
                                onSelectIndex = { selectedMonthIdx = it },
                                animateIn = animateIn,
                                emptyMessage = "Add expenses from any daily page to see monthly bars.",
                            )
                        }
                    }

                    SpendGranularity.ITEMS -> {
                        if (summary.topExpenseItems.isEmpty()) {
                            Text(
                                text = "No expense items recorded yet.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.mutedInk,
                            )
                        } else {
                            val topItems = summary.topExpenseItems.take(10)
                            val grandTotal = summary.totalExpensesAmount.coerceAtLeast(1.0)
                            val maxItemTotal = (topItems.maxOfOrNull { it.totalAmount } ?: 1.0).coerceAtLeast(1.0)
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                topItems.forEach { item ->
                                    val sharePct = ((item.totalAmount / grandTotal) * 100.0).roundToInt()
                                    OliveLabeledBarRow(
                                        label = item.itemName,
                                        valueText = "${formatStatAmount(item.totalAmount)} · $sharePct% (${item.entryCount}x)",
                                        fraction = (item.totalAmount / maxItemTotal).toFloat().coerceIn(0f, 1f),
                                        animateIn = animateIn,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Top Expense Items Donut Breakdown + Day-of-Week Spend Pattern
        if (summary.topExpenseItems.isNotEmpty()) {
            PaperCard {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "Spend Mix (Top Items)",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.ink,
                    )
                    val topColors = listOf(
                        palette.primary,
                        palette.primaryMuted,
                        palette.primary.copy(alpha = 0.65f),
                        palette.ink.copy(alpha = 0.55f),
                        palette.mutedInk.copy(alpha = 0.65f),
                    )
                    val topFour = summary.topExpenseItems.take(4)
                    val restSum = summary.topExpenseItems.drop(4).sumOf { it.totalAmount }
                    val slices = buildList {
                        topFour.forEachIndexed { idx, item ->
                            add(
                                DonutSlice(
                                    label = item.itemName,
                                    value = item.totalAmount.toFloat(),
                                    valueText = formatStatAmount(item.totalAmount),
                                    color = topColors[idx % topColors.size],
                                ),
                            )
                        }
                        if (restSum > 0.0) {
                            add(
                                DonutSlice(
                                    label = "Other",
                                    value = restSum.toFloat(),
                                    valueText = formatStatAmount(restSum),
                                    color = topColors[4],
                                ),
                            )
                        }
                    }
                    OliveDonutChart(
                        slices = slices,
                        centerLabel = "Total",
                        centerValue = formatStatAmount(summary.totalExpensesAmount),
                        animateIn = animateIn,
                        emptyMessage = "No expenses logged yet.",
                    )
                }
            }
        }

        // Day-of-Week Spend Pattern (Mon..Sun)
        if (summary.totalExpenseEntries > 0) {
            PaperCard {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "Spend by Weekday",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.ink,
                    )
                    val dowPoints = remember(summary.dayOfWeekExpenses) {
                        summary.dayOfWeekExpenses.map { d ->
                            GraphPoint(
                                shortLabel = d.shortLabel,
                                value = if (d.entryCount > 0) d.totalAmount.toFloat() else null,
                                detailTitle = d.fullLabel,
                                detailSubtitle = if (d.entryCount > 0) {
                                    "${formatStatAmount(d.totalAmount)} · ${d.entryCount} item(s)"
                                } else {
                                    "No expenses"
                                },
                            )
                        }
                    }
                    val maxDow = (dowPoints.mapNotNull { it.value }.maxOrNull() ?: 1f).coerceAtLeast(1f)
                    OliveAnimatedBarGraph(
                        points = dowPoints,
                        maxValue = maxDow,
                        minValue = 0f,
                        selectedIndex = selectedDowIdx.coerceIn(0, (dowPoints.size - 1).coerceAtLeast(0)),
                        onSelectIndex = { selectedDowIdx = it },
                        animateIn = animateIn,
                        emptyMessage = "No weekday expense pattern yet.",
                    )
                }
            }
        }

        // Detailed Breakdown Switcher: Daily | Weekly | Monthly
        if (summary.expenseDaysList.isEmpty()) {
            PaperCard {
                Text(
                    text = "Open any day page and tap \"+ Expenses\" at the top to log items, amounts, and notes.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.mutedInk,
                    modifier = Modifier.padding(18.dp),
                )
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Breakdown",
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.mutedInk,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SpendLogView.entries.forEach { v ->
                        CompactFilterChip(
                            label = v.label,
                            selected = logView == v,
                            onClick = { logView = v },
                            subtle = true,
                        )
                    }
                }
            }

            when (logView) {
                SpendLogView.DAILY -> {
                    summary.expenseDaysList.forEach { day ->
                        PaperCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenDailyEntry(OliveDate2027.formatIso(day.date)) },
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = day.date.format(dateFmt),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = palette.ink,
                                    )
                                    Text(
                                        text = formatStatAmount(day.totalAmount),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = palette.primary,
                                    )
                                }
                                HairlineDivider()
                                day.entries.forEach { exp ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = exp.item,
                                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                                color = palette.ink,
                                            )
                                            if (exp.note.isNotBlank()) {
                                                Text(
                                                    text = exp.note,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = palette.mutedInk,
                                                )
                                            }
                                        }
                                        Text(
                                            text = formatStatAmount(exp.amount),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.mutedInk,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                SpendLogView.WEEKLY -> {
                    val activeWeeksDesc = summary.weeklyExpenseStats.filter { it.entryCount > 0 }.asReversed()
                    activeWeeksDesc.forEach { w ->
                        PaperCard {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${w.weekStart.format(shortFmt)} – ${w.weekEnd.format(shortFmt)}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = palette.ink,
                                    )
                                    val topNote = w.topItem?.let { " · Top: $it" }.orEmpty()
                                    Text(
                                        text = "${w.entryCount} item(s) · ${w.activeDays} active day(s)$topNote",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.mutedInk,
                                    )
                                }
                                Text(
                                    text = formatStatAmount(w.totalAmount),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = palette.primary,
                                )
                            }
                        }
                    }
                }

                SpendLogView.MONTHLY -> {
                    val activeMonthsDesc = summary.monthlyStats.filter { it.expenseCount > 0 }.asReversed()
                    val grandTotal = summary.totalExpensesAmount.coerceAtLeast(1.0)
                    activeMonthsDesc.forEach { m ->
                        val sharePct = ((m.expenseTotal / grandTotal) * 100.0).roundToInt()
                        PaperCard {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = OliveDate2027.formatMonthYear(m.yearMonth),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = palette.ink,
                                    )
                                    Text(
                                        text = "${m.expenseCount} item(s) · $sharePct% of total spend",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.mutedInk,
                                    )
                                }
                                Text(
                                    text = formatStatAmount(m.expenseTotal),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = palette.primary,
                                )
                            }
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
    }
}

private fun spendDeltaLabel(current: Double, previous: Double, label: String): String {
    if (previous <= 0.0 && current <= 0.0) return "No spend yet"
    if (previous <= 0.0) return "$label: 0"
    val diffPct = (((current - previous) / previous) * 100.0).roundToInt()
    val sign = if (diffPct > 0) "+" else ""
    return "$sign$diffPct% vs $label"
}

@Composable
private fun PersonalInsightsCard(
    insights: List<PersonalInsight>,
) {
    val palette = LocalOlivePalette.current
    PaperCard {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column {
                Text(
                    text = "Personal Insights",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.ink,
                )
                Text(
                    text = "Observations derived from your recorded data",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.mutedInk,
                )
            }
            insights.forEachIndexed { idx, insight ->
                HairlineDivider()
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = insight.category.uppercase(Locale.getDefault()),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.primary,
                    )
                    Text(
                        text = insight.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.ink,
                    )
                    Text(
                        text = insight.detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.mutedInk,
                    )
                    Text(
                        text = insight.sampleNote,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.mutedInk.copy(alpha = 0.8f),
                    )
                }
            }
        }
    }
}

@Composable
private fun HabitMoodSpendCorrelationCard(
    summary: StatisticsSummary,
    animateIn: Boolean,
) {
    val palette = LocalOlivePalette.current
    val corr = summary.moodSpendCorrelation
    val hasMoodSpendData = corr.goodMoodAvgSpend != null || corr.lowMoodAvgSpend != null ||
        corr.goodMoodAvgHabitStars != null || corr.lowMoodAvgHabitStars != null
    val hasHabitImpacts = summary.habitImpacts.any {
        it.highDaysAvgMood != null || it.highDaysAvgSpend != null
    }
    if (!hasMoodSpendData && !hasHabitImpacts) return

    PaperCard {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column {
                Text(
                    text = "Habit × Mood & Spend",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.ink,
                )
                Text(
                    text = "Factual patterns across your rated days",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.mutedInk,
                )
            }

            if (corr.goodMoodAvgHabitStars != null || corr.lowMoodAvgHabitStars != null) {
                HairlineDivider()
                Text(
                    text = "Mood vs Habit Score",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.ink,
                )
                corr.goodMoodAvgHabitStars?.let { good ->
                    OliveLabeledBarRow(
                        label = "Great days (4–5/5 · ${corr.goodMoodDaysCount}d)",
                        valueText = String.format(Locale.US, "Avg %.1f ★", good),
                        fraction = (good / 5f).coerceIn(0f, 1f),
                        animateIn = animateIn,
                    )
                }
                corr.lowMoodAvgHabitStars?.let { low ->
                    OliveLabeledBarRow(
                        label = "Lower mood days (1–3/5 · ${corr.lowMoodDaysCount}d)",
                        valueText = String.format(Locale.US, "Avg %.1f ★", low),
                        fraction = (low / 5f).coerceIn(0f, 1f),
                        animateIn = animateIn,
                    )
                }
            }

            if (corr.goodMoodAvgSpend != null || corr.lowMoodAvgSpend != null) {
                HairlineDivider()
                Text(
                    text = "Mood vs Daily Spend",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.ink,
                )
                val maxSpend = maxOf(corr.goodMoodAvgSpend ?: 0.0, corr.lowMoodAvgSpend ?: 0.0)
                    .coerceAtLeast(1.0)
                corr.goodMoodAvgSpend?.let { goodSpend ->
                    OliveLabeledBarRow(
                        label = "Good mood days (4–5/5)",
                        valueText = "${formatStatAmount(goodSpend)} / day",
                        fraction = (goodSpend / maxSpend).toFloat().coerceIn(0f, 1f),
                        animateIn = animateIn,
                    )
                }
                corr.lowMoodAvgSpend?.let { lowSpend ->
                    OliveLabeledBarRow(
                        label = "Lower mood days (1–3/5)",
                        valueText = "${formatStatAmount(lowSpend)} / day",
                        fraction = (lowSpend / maxSpend).toFloat().coerceIn(0f, 1f),
                        animateIn = animateIn,
                    )
                }
            }

            val relevantImpacts = summary.habitImpacts.filter {
                it.highDaysAvgMood != null || it.highDaysAvgSpend != null
            }
            if (relevantImpacts.isNotEmpty()) {
                HairlineDivider()
                Text(
                    text = "High-Habit Days (≥ 4★)",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.ink,
                )
                relevantImpacts.forEach { impact ->
                    val moodPart = when {
                        impact.highDaysAvgMood != null && impact.otherDaysAvgMood != null ->
                            String.format(
                                Locale.US,
                                "Mood %.1f vs %.1f",
                                impact.highDaysAvgMood,
                                impact.otherDaysAvgMood,
                            )
                        impact.highDaysAvgMood != null ->
                            String.format(Locale.US, "Mood %.1f/5", impact.highDaysAvgMood)
                        else -> null
                    }
                    val spendPart = when {
                        impact.highDaysAvgSpend != null && impact.otherDaysAvgSpend != null ->
                            "Spend ${formatStatAmount(impact.highDaysAvgSpend)} vs ${formatStatAmount(impact.otherDaysAvgSpend)}"
                        impact.highDaysAvgSpend != null ->
                            "Spend ${formatStatAmount(impact.highDaysAvgSpend)}/d"
                        else -> null
                    }
                    val detailLine = listOfNotNull(moodPart, spendPart).joinToString(" · ")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${impact.title} (${impact.highDaysCount}d)",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = palette.ink,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = detailLine,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.primary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatMetricBox(
    title: String,
    value: String,
    sub: String,
    modifier: Modifier = Modifier,
) {
    val palette = LocalOlivePalette.current
    PaperCard(modifier = modifier) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(text = title, style = MaterialTheme.typography.labelSmall, color = palette.mutedInk)
            Text(text = value, style = MaterialTheme.typography.titleMedium, color = palette.ink, maxLines = 1)
            Text(text = sub, style = MaterialTheme.typography.labelSmall, color = palette.primary)
        }
    }
}

@Composable
private fun InlineMiniCount(
    label: String,
    value: String,
) {
    val palette = LocalOlivePalette.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = value, style = MaterialTheme.typography.titleSmall, color = palette.ink)
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = palette.mutedInk)
    }
}

@Composable
private fun AnimatedDistributionRow(
    label: String,
    count: Int,
    targetFraction: Float,
) {
    val palette = LocalOlivePalette.current
    val animFrac by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = tween(550, easing = FastOutSlowInEasing),
        label = "dist_bar_$label",
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = palette.ink,
            modifier = Modifier.width(26.dp),
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(8.dp)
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
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.labelSmall,
            color = palette.mutedInk,
            modifier = Modifier.width(24.dp),
        )
    }
}
