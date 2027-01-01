package com.olive.diary.ui.trackers

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class HabitsGoalsStreakTest {

    @Test
    fun computeHabitStreak_countsActiveAndYesterdayAnchoredRunsCorrectly() {
        val today = LocalDate.of(2027, 1, 10)

        val currentRun = mapOf(
            today to 5,
            today.minusDays(1) to 4,
            today.minusDays(2) to 4,
            today.minusDays(3) to 3, // breaks streak (<4)
            today.minusDays(4) to 5,
        )
        assertEquals(3, computeHabitStreak(currentRun, today))

        // Unrated today but completed yesterday keeps streak alive
        val yesterdayAnchored = mapOf(
            today.minusDays(1) to 4,
            today.minusDays(2) to 5,
        )
        assertEquals(2, computeHabitStreak(yesterdayAnchored, today))

        // Missing both today and yesterday resets streak to 0
        val stale = mapOf(today.minusDays(2) to 5)
        assertEquals(0, computeHabitStreak(stale, today))
    }
}
