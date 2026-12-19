package com.olive.diary.ui.components

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

/** Calendar and formatting utilities spanning Dec 2026 through Jan 2028 (427 days). */
object OliveDate2027 {
    const val YEAR = 2027
    val MIN_MONTH: YearMonth = YearMonth.of(2026, 12)
    val MAX_MONTH: YearMonth = YearMonth.of(2028, 1)
    val MIN_DATE: LocalDate = MIN_MONTH.atDay(1)
    val MAX_DATE: LocalDate = MAX_MONTH.atEndOfMonth()
    val ALL_MONTHS: List<YearMonth> =
        listOf(MIN_MONTH) + (1..12).map { YearMonth.of(YEAR, it) } + listOf(MAX_MONTH)
    val TOTAL_DAYS: Int = ALL_MONTHS.sumOf { it.lengthOfMonth() }

    private val isoFormatter = DateTimeFormatter.ISO_LOCAL_DATE
    private val headerDateFormatter = DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.getDefault())
    private val todayBannerFormatter = DateTimeFormatter.ofPattern("EEEE, MMM d, yyyy", Locale.getDefault())
    private val monthYearFormatter = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault())

    /**
     * Returns [now] clamped to the Dec 2026 – Jan 2028 diary range so opening "Today"
     * always lands on the current day when within range.
     */
    fun todayClampedTo2027(now: LocalDate = LocalDate.now()): LocalDate {
        return now.coerceIn(MIN_DATE, MAX_DATE)
    }

    fun defaultMonth2027(now: LocalDate = LocalDate.now()): YearMonth {
        return YearMonth.from(todayClampedTo2027(now))
    }

    fun parse2027Date(dateIso: String): LocalDate {
        val parsed = runCatching { LocalDate.parse(dateIso, isoFormatter) }.getOrNull()
        return parsed?.coerceIn(MIN_DATE, MAX_DATE) ?: MIN_DATE
    }

    fun dayIndex(date: LocalDate): Int =
        ChronoUnit.DAYS.between(MIN_DATE, date.coerceIn(MIN_DATE, MAX_DATE)).toInt()

    fun dateAtIndex(index: Int): LocalDate =
        MIN_DATE.plusDays(index.toLong().coerceIn(0L, (TOTAL_DAYS - 1).toLong()))

    fun stepMonth(current: YearMonth, delta: Int): YearMonth {
        val idx = ALL_MONTHS.indexOf(current).let { if (it == -1) 1 else it }
        val nextIdx = (idx + delta).coerceIn(0, ALL_MONTHS.lastIndex)
        return ALL_MONTHS[nextIdx]
    }

    fun canStepMonth(current: YearMonth, delta: Int): Boolean {
        val idx = ALL_MONTHS.indexOf(current)
        if (idx == -1) return false
        val target = idx + delta
        return target in ALL_MONTHS.indices
    }

    fun formatIso(date: LocalDate): String = date.format(isoFormatter)

    fun formatEditorTitle(date: LocalDate): String = date.format(headerDateFormatter)

    fun formatTodayBanner(date: LocalDate = LocalDate.now()): String = date.format(todayBannerFormatter)

    fun formatMonthYear(yearMonth: YearMonth): String = yearMonth.format(monthYearFormatter)

    fun shortMonthName(monthValue: Int): String =
        YearMonth.of(YEAR, monthValue).month.getDisplayName(TextStyle.SHORT, Locale.getDefault())

    fun shortMonthName(yearMonth: YearMonth): String =
        yearMonth.month.getDisplayName(TextStyle.SHORT, Locale.getDefault())

    /**
     * Builds a Sunday-first 6x7 (or 5x7) list of nullable [LocalDate] cells for the given month.
     */
    fun monthGridCells(yearMonth: YearMonth): List<LocalDate?> {
        val firstDay = yearMonth.atDay(1)
        val leadingEmpty = when (firstDay.dayOfWeek) {
            DayOfWeek.SUNDAY -> 0
            DayOfWeek.MONDAY -> 1
            DayOfWeek.TUESDAY -> 2
            DayOfWeek.WEDNESDAY -> 3
            DayOfWeek.THURSDAY -> 4
            DayOfWeek.FRIDAY -> 5
            DayOfWeek.SATURDAY -> 6
        }
        val daysInMonth = yearMonth.lengthOfMonth()
        val cells = ArrayList<LocalDate?>(leadingEmpty + daysInMonth + 7)
        repeat(leadingEmpty) { cells.add(null) }
        for (day in 1..daysInMonth) {
            cells.add(yearMonth.atDay(day))
        }
        while (cells.size % 7 != 0) {
            cells.add(null)
        }
        return cells
    }
}
