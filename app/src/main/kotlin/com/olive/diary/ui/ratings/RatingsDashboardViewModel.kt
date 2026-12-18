package com.olive.diary.ui.ratings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.olive.diary.data.model.PageDocument
import com.olive.diary.data.repository.OliveRepository
import com.olive.diary.ui.components.OliveDate2027
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

enum class RatingRangeMode(val label: String) {
    WEEK("Week"),
    MONTH("Month"),
    YEAR("Year"),
    WEEKENDS("Weekends"),
    MONTH_ENDS("Month Ends"),
    CUSTOM("Custom"),
}

data class RatedDayPoint(
    val date: LocalDate,
    val rating: Int,
    val title: String,
)

data class ChartPoint(
    val label: String,
    val value: Float?,
    val targetDate: LocalDate?,
)

data class RatingsDashboardUiState(
    val mode: RatingRangeMode = RatingRangeMode.MONTH,
    val periodLabel: String = "",
    val canStepBackward: Boolean = false,
    val canStepForward: Boolean = false,
    val customStart: LocalDate = LocalDate.of(2027, 1, 1),
    val customEnd: LocalDate = LocalDate.of(2027, 12, 31),
    val chartPoints: List<ChartPoint> = emptyList(),
    val ratedDays: List<RatedDayPoint> = emptyList(),
    val averageRating: Float? = null,
    val highestRating: Int? = null,
    val lowestRating: Int? = null,
    val distribution: Map<Int, Int> = emptyMap(),
)

/** Pure filtering & aggregation engine for 2027 day-rating charts. */
object RatingsAnalytics {

    private val shortDateFmt = DateTimeFormatter.ofPattern("MMM d", Locale.getDefault())

    fun buildState(
        allRated: List<RatedDayPoint>,
        mode: RatingRangeMode,
        weekStart: LocalDate,
        selectedMonth: YearMonth,
        customStart: LocalDate,
        customEnd: LocalDate,
    ): RatingsDashboardUiState {
        val byDate = allRated.associateBy { it.date }
        val sortedAll = allRated.sortedBy { it.date }

        val periodLabel: String
        val canBack: Boolean
        val canForward: Boolean
        val chartPoints: List<ChartPoint>
        val filteredDays: List<RatedDayPoint>

        when (mode) {
            RatingRangeMode.WEEK -> {
                val clampedStart = weekStart.coerceIn(OliveDate2027.MIN_DATE, OliveDate2027.MAX_DATE)
                val weekEnd = (clampedStart.plusDays(6)).coerceAtMost(OliveDate2027.MAX_DATE)
                periodLabel = "${clampedStart.format(shortDateFmt)} – ${weekEnd.format(shortDateFmt)}"
                canBack = clampedStart.isAfter(OliveDate2027.MIN_DATE)
                canForward = weekEnd.isBefore(OliveDate2027.MAX_DATE)

                val days = generateSequence(clampedStart) { it.plusDays(1) }
                    .takeWhile { !it.isAfter(weekEnd) }
                    .toList()
                chartPoints = days.map { day ->
                    val entry = byDate[day]
                    ChartPoint(
                        label = day.dayOfWeek.name.take(3).lowercase()
                            .replaceFirstChar { it.titlecase(Locale.getDefault()) },
                        value = entry?.rating?.toFloat(),
                        targetDate = day,
                    )
                }
                filteredDays = days.mapNotNull { byDate[it] }
            }

            RatingRangeMode.MONTH -> {
                periodLabel = OliveDate2027.formatMonthYear(selectedMonth)
                canBack = OliveDate2027.canStepMonth(selectedMonth, -1)
                canForward = OliveDate2027.canStepMonth(selectedMonth, 1)
                val days = (1..selectedMonth.lengthOfMonth()).map { selectedMonth.atDay(it) }
                chartPoints = days.map { day ->
                    val entry = byDate[day]
                    ChartPoint(
                        label = if (day.dayOfMonth == 1 || day.dayOfMonth % 5 == 0) day.dayOfMonth.toString() else "",
                        value = entry?.rating?.toFloat(),
                        targetDate = day,
                    )
                }
                filteredDays = days.mapNotNull { byDate[it] }
            }

            RatingRangeMode.YEAR -> {
                periodLabel = "Dec '26 – Jan '28"
                canBack = false
                canForward = false
                val byMonth = sortedAll.groupBy { YearMonth.from(it.date) }
                chartPoints = OliveDate2027.ALL_MONTHS.map { ym ->
                    val entries = byMonth[ym].orEmpty()
                    val avg = if (entries.isEmpty()) null else entries.map { it.rating }.average().toFloat()
                    val firstTarget = entries.firstOrNull()?.date ?: ym.atDay(1)
                    ChartPoint(
                        label = OliveDate2027.shortMonthName(ym).take(1),
                        value = avg,
                        targetDate = firstTarget,
                    )
                }
                filteredDays = sortedAll
            }

            RatingRangeMode.WEEKENDS -> {
                periodLabel = "Weekends"
                canBack = false
                canForward = false
                filteredDays = sortedAll.filter {
                    it.date.dayOfWeek == DayOfWeek.SATURDAY || it.date.dayOfWeek == DayOfWeek.SUNDAY
                }
                chartPoints = filteredDays.map { entry ->
                    ChartPoint(
                        label = entry.date.format(shortDateFmt),
                        value = entry.rating.toFloat(),
                        targetDate = entry.date,
                    )
                }
            }

            RatingRangeMode.MONTH_ENDS -> {
                periodLabel = "Month Ends"
                canBack = false
                canForward = false
                filteredDays = sortedAll.filter { entry ->
                    val lastDay = entry.date.lengthOfMonth()
                    entry.date.dayOfMonth >= lastDay - 2
                }
                chartPoints = filteredDays.map { entry ->
                    ChartPoint(
                        label = entry.date.format(shortDateFmt),
                        value = entry.rating.toFloat(),
                        targetDate = entry.date,
                    )
                }
            }

            RatingRangeMode.CUSTOM -> {
                val start = minOf(customStart, customEnd)
                    .coerceIn(OliveDate2027.MIN_DATE, OliveDate2027.MAX_DATE)
                val end = maxOf(customStart, customEnd)
                    .coerceIn(OliveDate2027.MIN_DATE, OliveDate2027.MAX_DATE)
                periodLabel = "${start.format(shortDateFmt)} – ${end.format(shortDateFmt)}"
                canBack = false
                canForward = false
                filteredDays = sortedAll.filter { !it.date.isBefore(start) && !it.date.isAfter(end) }
                chartPoints = filteredDays.map { entry ->
                    ChartPoint(
                        label = entry.date.format(shortDateFmt),
                        value = entry.rating.toFloat(),
                        targetDate = entry.date,
                    )
                }
            }
        }

        val scores = filteredDays.map { it.rating }
        val avg = if (scores.isEmpty()) null else scores.average().toFloat()
        val dist = (1..5).associateWith { score -> scores.count { it == score } }

        return RatingsDashboardUiState(
            mode = mode,
            periodLabel = periodLabel,
            canStepBackward = canBack,
            canStepForward = canForward,
            customStart = customStart,
            customEnd = customEnd,
            chartPoints = chartPoints,
            ratedDays = filteredDays.sortedByDescending { it.date },
            averageRating = avg,
            highestRating = scores.maxOrNull(),
            lowestRating = scores.minOrNull(),
            distribution = dist,
        )
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class RatingsDashboardViewModel(
    private val repository: OliveRepository,
) : ViewModel() {

    private val _mode = MutableStateFlow(RatingRangeMode.MONTH)
    private val _weekStart = MutableStateFlow(defaultWeekStart())
    private val _selectedMonth = MutableStateFlow(OliveDate2027.defaultMonth2027())
    private val _customRange = MutableStateFlow(
        OliveDate2027.MIN_DATE to OliveDate2027.MAX_DATE,
    )

    private val ratedEntriesFlow = repository.activeProfileId
        .filterNotNull()
        .flatMapLatest { profileId -> repository.observeDailyEntries(profileId) }
        .map { entries ->
            entries.mapNotNull { entry ->
                val doc = PageDocument.deserialize(entry.content)
                val rating = doc.dayRating?.takeIf { it in 1..5 } ?: return@mapNotNull null
                val date = OliveDate2027.parse2027Date(entry.dateIso)
                RatedDayPoint(
                    date = date,
                    rating = rating,
                    title = doc.dayTitle,
                )
            }
        }

    val uiState: StateFlow<RatingsDashboardUiState> = combine(
        ratedEntriesFlow,
        _mode,
        _weekStart,
        _selectedMonth,
        _customRange,
    ) { allRated, mode, weekStart, month, (cStart, cEnd) ->
        RatingsAnalytics.buildState(
            allRated = allRated,
            mode = mode,
            weekStart = weekStart,
            selectedMonth = month,
            customStart = cStart,
            customEnd = cEnd,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = RatingsDashboardUiState(),
    )

    fun selectMode(mode: RatingRangeMode) {
        _mode.value = mode
    }

    fun stepPeriod(delta: Int) {
        when (_mode.value) {
            RatingRangeMode.WEEK -> {
                val next = _weekStart.value.plusWeeks(delta.toLong())
                    .coerceIn(OliveDate2027.MIN_DATE, OliveDate2027.MAX_DATE)
                _weekStart.value = next
            }
            RatingRangeMode.MONTH -> {
                _selectedMonth.value = OliveDate2027.stepMonth(_selectedMonth.value, delta)
            }
            else -> Unit
        }
    }

    fun setCustomRange(start: LocalDate, end: LocalDate) {
        val clampedStart = minOf(start, end).coerceIn(OliveDate2027.MIN_DATE, OliveDate2027.MAX_DATE)
        val clampedEnd = maxOf(start, end).coerceIn(OliveDate2027.MIN_DATE, OliveDate2027.MAX_DATE)
        _customRange.value = clampedStart to clampedEnd
    }

    private fun defaultWeekStart(): LocalDate {
        val today = OliveDate2027.todayClampedTo2027()
        return today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            .coerceIn(OliveDate2027.MIN_DATE, OliveDate2027.MAX_DATE)
    }

    class Factory(private val repository: OliveRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return RatingsDashboardViewModel(repository) as T
        }
    }
}
