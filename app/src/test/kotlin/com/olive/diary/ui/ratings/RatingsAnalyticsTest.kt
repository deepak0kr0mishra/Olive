package com.olive.diary.ui.ratings

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class RatingsAnalyticsTest {
    private val samplePoints = listOf(
        // Jan 2027: Jan 2 (Sat), Jan 3 (Sun), Jan 30 (Sat, month end), Jan 31 (Sun, month end)
        RatedDayPoint(LocalDate.of(2027, 1, 2), 4, "Saturday walk"),
        RatedDayPoint(LocalDate.of(2027, 1, 3), 5, "Sunday rest"),
        RatedDayPoint(LocalDate.of(2027, 1, 15), 2, "Busy Friday"),
        RatedDayPoint(LocalDate.of(2027, 1, 30), 4, "Month end review"),
        RatedDayPoint(LocalDate.of(2027, 2, 27), 3, "Feb end"),
    )

    @Test
    fun weekendsMode_filtersOnlySaturdayAndSunday() {
        val state = RatingsAnalytics.buildState(
            allRated = samplePoints,
            mode = RatingRangeMode.WEEKENDS,
            weekStart = LocalDate.of(2027, 1, 4),
            selectedMonth = YearMonth.of(2027, 1),
            customStart = LocalDate.of(2027, 1, 1),
            customEnd = LocalDate.of(2027, 12, 31),
        )
        // Jan 2 (Sat), Jan 3 (Sun), Jan 30 (Sat), Feb 27 (Sat)
        assertEquals(4, state.ratedDays.size)
        assertEquals(4.0f, state.averageRating!!, 0.01f)
    }

    @Test
    fun monthEndsMode_filtersLastThreeDaysOfEachMonth() {
        val state = RatingsAnalytics.buildState(
            allRated = samplePoints,
            mode = RatingRangeMode.MONTH_ENDS,
            weekStart = LocalDate.of(2027, 1, 4),
            selectedMonth = YearMonth.of(2027, 1),
            customStart = LocalDate.of(2027, 1, 1),
            customEnd = LocalDate.of(2027, 12, 31),
        )
        assertEquals(2, state.ratedDays.size)
        assertEquals(3.5f, state.averageRating!!, 0.01f)
    }

    @Test
    fun yearAndCustomModes_computeExactAveragesAndBuckets() {
        val yearState = RatingsAnalytics.buildState(
            allRated = samplePoints,
            mode = RatingRangeMode.YEAR,
            weekStart = LocalDate.of(2027, 1, 4),
            selectedMonth = YearMonth.of(2027, 1),
            customStart = LocalDate.of(2027, 1, 1),
            customEnd = LocalDate.of(2027, 12, 31),
        )
        assertEquals(14, yearState.chartPoints.size)
        assertEquals(null, yearState.chartPoints[0].value) // Dec 2026 empty
        assertEquals(3.75f, yearState.chartPoints[1].value!!, 0.01f) // Jan 2027 avg: (4+5+2+4)/4
        assertEquals(3.0f, yearState.chartPoints[2].value!!, 0.01f) // Feb 2027 avg: 3

        val customState = RatingsAnalytics.buildState(
            allRated = samplePoints,
            mode = RatingRangeMode.CUSTOM,
            weekStart = LocalDate.of(2027, 1, 4),
            selectedMonth = YearMonth.of(2027, 1),
            customStart = LocalDate.of(2027, 1, 1),
            customEnd = LocalDate.of(2027, 1, 20),
        )
        assertEquals(3, customState.ratedDays.size)
        assertEquals(5, customState.highestRating)
        assertEquals(2, customState.lowestRating)
    }
}
