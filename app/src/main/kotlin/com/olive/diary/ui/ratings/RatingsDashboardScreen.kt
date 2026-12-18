package com.olive.diary.ui.ratings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.olive.diary.ui.components.HairlineDivider
import com.olive.diary.ui.components.OliveDate2027
import com.olive.diary.ui.components.OliveIcons
import com.olive.diary.ui.components.OliveTopBar
import com.olive.diary.ui.components.PaperCard
import com.olive.diary.ui.theme.LocalOlivePalette
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun RatingsDashboardScreen(
    viewModel: RatingsDashboardViewModel,
    onBack: () -> Unit,
    onOpenDailyEntry: (String) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = LocalOlivePalette.current
    var showCustomRangeDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .navigationBarsPadding(),
    ) {
        OliveTopBar(
            title = "Day Ratings",
            subtitle = "2027 overview",
            onBack = onBack,
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Range mode chips: Week, Month, Year, Weekends, Month Ends, Custom
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                RatingRangeMode.entries.forEach { mode ->
                    val selected = state.mode == mode
                    val shape = RoundedCornerShape(16.dp)
                    Box(
                        modifier = Modifier
                            .clip(shape)
                            .background(if (selected) palette.primary else palette.surfaceCard)
                            .border(
                                1.dp,
                                if (selected) palette.primary else palette.border,
                                shape,
                            )
                            .clickable {
                                viewModel.selectMode(mode)
                                if (mode == RatingRangeMode.CUSTOM) {
                                    showCustomRangeDialog = true
                                }
                            }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                    ) {
                        Text(
                            text = mode.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) palette.onPrimary else palette.ink,
                        )
                    }
                }
            }

            // Period selector bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                if (state.canStepBackward) {
                    IconButton(onClick = { viewModel.stepPeriod(-1) }) {
                        Icon(
                            imageVector = OliveIcons.ChevronLeft,
                            contentDescription = "Previous",
                            tint = palette.ink,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.width(8.dp))
                }

                Text(
                    text = state.periodLabel,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.ink,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .then(
                            if (state.mode == RatingRangeMode.CUSTOM) {
                                Modifier.clickable { showCustomRangeDialog = true }
                            } else {
                                Modifier
                            },
                        )
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                )

                if (state.canStepForward) {
                    IconButton(onClick = { viewModel.stepPeriod(1) }) {
                        Icon(
                            imageVector = OliveIcons.ChevronRight,
                            contentDescription = "Next",
                            tint = palette.ink,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                } else if (state.mode == RatingRangeMode.CUSTOM) {
                    TextButton(onClick = { showCustomRangeDialog = true }) {
                        Text("Edit Dates", color = palette.primary)
                    }
                } else {
                    Spacer(modifier = Modifier.width(8.dp))
                }
            }

            // Summary metrics
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SummaryStatCard(
                    label = "Average",
                    value = state.averageRating?.let { String.format(Locale.US, "%.1f / 5", it) } ?: "—",
                    modifier = Modifier.weight(1f),
                )
                SummaryStatCard(
                    label = "Rated Days",
                    value = state.ratedDays.size.toString(),
                    modifier = Modifier.weight(1f),
                )
                SummaryStatCard(
                    label = "High / Low",
                    value = if (state.highestRating != null && state.lowestRating != null) {
                        "${state.highestRating} / ${state.lowestRating}"
                    } else {
                        "—"
                    },
                    modifier = Modifier.weight(1f),
                )
            }

            // Line Chart Card
            PaperCard {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Rating Trend",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.ink,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    if (state.chartPoints.none { it.value != null }) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "No rated days in this range yet.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.mutedInk,
                            )
                        }
                    } else {
                        RatingLineChart(
                            points = state.chartPoints,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(180.dp),
                        )
                    }
                }
            }

            // Score Distribution Card (1..5)
            PaperCard {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Distribution",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.ink,
                    )
                    val total = state.ratedDays.size.coerceAtLeast(1)
                    for (score in 5 downTo 1) {
                        val count = state.distribution[score] ?: 0
                        val fraction = count.toFloat() / total.toFloat()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = score.toString(),
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.ink,
                                modifier = Modifier.width(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(10.dp)
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(palette.background)
                                    .border(0.5.dp, palette.border, RoundedCornerShape(5.dp)),
                            ) {
                                if (count > 0) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(fraction.coerceIn(0.03f, 1f))
                                            .fillMaxHeight()
                                            .background(palette.primary),
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = count.toString(),
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.mutedInk,
                                modifier = Modifier.width(24.dp),
                            )
                        }
                    }
                }
            }

            // Rated Entries List
            if (state.ratedDays.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Entries (${state.ratedDays.size})",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.mutedInk,
                    )
                    PaperCard {
                        state.ratedDays.forEachIndexed { idx, item ->
                            val dateFmt = remember {
                                DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault())
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onOpenDailyEntry(OliveDate2027.formatIso(item.date))
                                    }
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.date.format(dateFmt),
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontWeight = FontWeight.Medium,
                                        ),
                                        color = palette.ink,
                                    )
                                    if (item.title.isNotBlank()) {
                                        Text(
                                            text = item.title,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.mutedInk,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(palette.primary),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = item.rating.toString(),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.SemiBold,
                                        ),
                                        color = palette.onPrimary,
                                    )
                                }
                            }
                            if (idx < state.ratedDays.lastIndex) {
                                HairlineDivider()
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCustomRangeDialog) {
        CustomDateRangeDialog(
            initialStart = state.customStart,
            initialEnd = state.customEnd,
            onConfirm = { start, end ->
                viewModel.setCustomRange(start, end)
                showCustomRangeDialog = false
            },
            onDismiss = { showCustomRangeDialog = false },
        )
    }
}

@Composable
private fun SummaryStatCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    val palette = LocalOlivePalette.current
    PaperCard(modifier = modifier) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = palette.mutedInk,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                color = palette.ink,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun RatingLineChart(
    points: List<ChartPoint>,
    modifier: Modifier = Modifier,
) {
    val palette = LocalOlivePalette.current
    Column(modifier = modifier) {
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            // Y-axis labels 5..1
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .padding(end = 8.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                for (score in 5 downTo 1) {
                    Text(
                        text = score.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.mutedInk,
                    )
                }
            }

            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(vertical = 6.dp),
            ) {
                val stroke = 1.dp.toPx()
                val lineStroke = 2.dp.toPx()
                val dotRadius = 3.5.dp.toPx()
                val gridColor = palette.border

                // Horizontal grid lines for 1..5
                for (level in 0..4) {
                    val y = size.height * (level / 4f)
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = stroke,
                    )
                }

                if (points.isEmpty()) return@Canvas
                val count = points.size
                fun xForIndex(i: Int): Float =
                    if (count == 1) size.width / 2f
                    else size.width * (i.toFloat() / (count - 1).toFloat())

                fun yForScore(score: Float): Float {
                    val norm = ((score - 1f) / 4f).coerceIn(0f, 1f)
                    return size.height * (1f - norm)
                }

                val path = Path()
                var hasStarted = false
                val coordinates = mutableListOf<Offset>()

                points.forEachIndexed { idx, point ->
                    val valScore = point.value
                    if (valScore != null) {
                        val pt = Offset(xForIndex(idx), yForScore(valScore))
                        coordinates.add(pt)
                        if (!hasStarted) {
                            path.moveTo(pt.x, pt.y)
                            hasStarted = true
                        } else {
                            path.lineTo(pt.x, pt.y)
                        }
                    } else {
                        hasStarted = false
                    }
                }

                if (coordinates.size >= 2) {
                    drawPath(
                        path = path,
                        color = palette.primary,
                        style = Stroke(
                            width = lineStroke,
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round,
                        ),
                    )
                }

                coordinates.forEach { pt ->
                    drawCircle(
                        color = palette.background,
                        radius = dotRadius + 1.5.dp.toPx(),
                        center = pt,
                    )
                    drawCircle(
                        color = palette.primary,
                        radius = dotRadius,
                        center = pt,
                    )
                }
            }
        }

        // X-axis sparse labels
        val labelIndices = if (points.size <= 12) {
            points.indices.toList()
        } else {
            listOf(0, points.lastIndex / 2, points.lastIndex).distinct()
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 18.dp, top = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            labelIndices.forEach { idx ->
                Text(
                    text = points[idx].label,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.mutedInk,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun CustomDateRangeDialog(
    initialStart: LocalDate,
    initialEnd: LocalDate,
    onConfirm: (LocalDate, LocalDate) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalOlivePalette.current
    val months = OliveDate2027.ALL_MONTHS
    var startYmIdx by remember {
        mutableIntStateOf(months.indexOf(YearMonth.from(initialStart)).let { if (it >= 0) it else 0 })
    }
    var startDay by remember { mutableIntStateOf(initialStart.dayOfMonth) }
    var endYmIdx by remember {
        mutableIntStateOf(months.indexOf(YearMonth.from(initialEnd)).let { if (it >= 0) it else months.lastIndex })
    }
    var endDay by remember { mutableIntStateOf(initialEnd.dayOfMonth) }

    val startYm = months[startYmIdx]
    val endYm = months[endYmIdx]
    val startMaxDay = startYm.lengthOfMonth()
    val endMaxDay = endYm.lengthOfMonth()
    if (startDay > startMaxDay) startDay = startMaxDay
    if (endDay > endMaxDay) endDay = endMaxDay

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = palette.background,
            border = BorderStroke(1.dp, palette.border),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "Custom Range",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.ink,
                )

                DateStepperRow(
                    label = "From",
                    monthIndex = startYmIdx,
                    day = startDay,
                    maxDay = startMaxDay,
                    onMonthIndexChange = { startYmIdx = it },
                    onDayChange = { startDay = it },
                )

                DateStepperRow(
                    label = "To",
                    monthIndex = endYmIdx,
                    day = endDay,
                    maxDay = endMaxDay,
                    onMonthIndexChange = { endYmIdx = it },
                    onDayChange = { endDay = it },
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel", color = palette.mutedInk)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            onConfirm(
                                startYm.atDay(startDay),
                                endYm.atDay(endDay),
                            )
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.primary,
                            contentColor = palette.onPrimary,
                        ),
                        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                    ) {
                        Text("Apply")
                    }
                }
            }
        }
    }
}

@Composable
private fun DateStepperRow(
    label: String,
    monthIndex: Int,
    day: Int,
    maxDay: Int,
    onMonthIndexChange: (Int) -> Unit,
    onDayChange: (Int) -> Unit,
) {
    val palette = LocalOlivePalette.current
    val months = OliveDate2027.ALL_MONTHS
    val ym = months[monthIndex]
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = palette.mutedInk,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MiniStepper(
                text = "${OliveDate2027.shortMonthName(ym)} '${ym.year % 100}",
                onPrev = { onMonthIndexChange(if (monthIndex > 0) monthIndex - 1 else months.lastIndex) },
                onNext = { onMonthIndexChange(if (monthIndex < months.lastIndex) monthIndex + 1 else 0) },
                modifier = Modifier.weight(1f),
            )
            MiniStepper(
                text = day.toString(),
                onPrev = { onDayChange(if (day > 1) day - 1 else maxDay) },
                onNext = { onDayChange(if (day < maxDay) day + 1 else 1) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun MiniStepper(
    text: String,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalOlivePalette.current
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(palette.surfaceCard)
            .border(1.dp, palette.border, RoundedCornerShape(8.dp))
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = "−",
            style = MaterialTheme.typography.titleMedium,
            color = palette.primary,
            modifier = Modifier
                .clickable(onClick = onPrev)
                .padding(horizontal = 8.dp, vertical = 4.dp),
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.ink,
        )
        Text(
            text = "+",
            style = MaterialTheme.typography.titleMedium,
            color = palette.primary,
            modifier = Modifier
                .clickable(onClick = onNext)
                .padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}
