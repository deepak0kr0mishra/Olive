package com.olive.diary.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class OliveDate2027Test {
    @Test
    fun todayClampedTo2027_clampsBeforeAndAfterSpan() {
        assertEquals(
            LocalDate.of(2026, 12, 1),
            OliveDate2027.todayClampedTo2027(LocalDate.of(2026, 11, 17)),
        )
        assertEquals(
            LocalDate.of(2026, 12, 18),
            OliveDate2027.todayClampedTo2027(LocalDate.of(2026, 12, 18)),
        )
        assertEquals(
            LocalDate.of(2027, 6, 15),
            OliveDate2027.todayClampedTo2027(LocalDate.of(2027, 6, 15)),
        )
        assertEquals(
            LocalDate.of(2028, 1, 15),
            OliveDate2027.todayClampedTo2027(LocalDate.of(2028, 1, 15)),
        )
        assertEquals(
            LocalDate.of(2028, 1, 31),
            OliveDate2027.todayClampedTo2027(LocalDate.of(2028, 3, 1)),
        )
    }

    @Test
    fun monthGridCells_january2027StartsOnFriday() {
        val cells = OliveDate2027.monthGridCells(YearMonth.of(2027, 1))
        // Jan 1, 2027 is Friday -> Sun..Thu are 5 leading nulls
        assertEquals(null, cells[0])
        assertEquals(null, cells[4])
        assertEquals(LocalDate.of(2027, 1, 1), cells[5])
        assertEquals(LocalDate.of(2027, 1, 31), cells[35])
        assertEquals(0, cells.size % 7)
    }

    @Test
    fun allFourteenMonthsSpan_total427Days() {
        assertEquals(14, OliveDate2027.ALL_MONTHS.size)
        assertEquals(YearMonth.of(2026, 12), OliveDate2027.ALL_MONTHS.first())
        assertEquals(YearMonth.of(2028, 1), OliveDate2027.ALL_MONTHS.last())
        val totalDays = OliveDate2027.ALL_MONTHS.sumOf { it.lengthOfMonth() }
        assertEquals(427, totalDays)
        assertEquals(OliveDate2027.TOTAL_DAYS, totalDays)
    }
}
