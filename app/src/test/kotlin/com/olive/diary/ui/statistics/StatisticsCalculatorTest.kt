package com.olive.diary.ui.statistics

import com.olive.diary.data.local.entity.DailyEntryEntity
import com.olive.diary.data.local.entity.ExpenseEntity
import com.olive.diary.data.local.entity.GoalEntity
import com.olive.diary.data.local.entity.GoalRatingEntity
import com.olive.diary.data.local.entity.HabitEntity
import com.olive.diary.data.local.entity.HabitRatingEntity
import com.olive.diary.data.model.PageBlock
import com.olive.diary.data.model.PageDocument
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class StatisticsCalculatorTest {
    @Test
    fun compute_calculatesWritingRunWordsHabitsAndGoalsAccurately() {
        val doc1 = PageDocument.serialize(
            PageDocument(
                dayTitle = "Day One",
                dayRating = 5,
                isLocked = true,
                blocks = listOf(
                    PageBlock.TextBlock(id = "1", text = "Quiet morning walk and reading."),
                    PageBlock.TableBlock(id = "2", rows = listOf(listOf("Task", "Done"))),
                ),
            ),
        )
        val doc2 = PageDocument.serialize(
            PageDocument(
                dayRating = 3,
                blocks = listOf(PageBlock.TextBlock(id = "3", text = "Short note")),
            ),
        )
        val entries = listOf(
            DailyEntryEntity(1, 1, "2027-01-10", doc1, 100L),
            DailyEntryEntity(2, 1, "2027-01-11", doc2, 200L),
            DailyEntryEntity(3, 1, "2027-01-15", "Legacy plain text entry", 300L),
        )
        val habits = listOf(HabitEntity(10, 1, "Read", 10L))
        val habitRatings = listOf(
            HabitRatingEntity(10, 1, "2027-01-10", 5, 100L),
            HabitRatingEntity(10, 1, "2027-01-12", 4, 200L),
        )
        val goals = listOf(
            GoalEntity(20, 1, "Sprint", "2027-01-10", "2027-01-19", 10L),
            GoalEntity(21, 1, "Past Goal", "2027-01-01", "2027-01-05", 10L),
        )
        val goalRatings = listOf(
            GoalRatingEntity(20, 1, "2027-01-10", 4, 100L),
        )
        val expenses = listOf(
            ExpenseEntity(1, 1, "2027-01-10", "Coffee", 120.0, "Morning café", 100L, 100L),
            ExpenseEntity(2, 1, "2027-01-10", "Notebook", 330.0, "", 101L, 101L),
            ExpenseEntity(3, 1, "2027-01-18", "coffee", 80.0, "Afternoon", 200L, 200L),
        )

        val summary = StatisticsCalculator.compute(
            dailyEntries = entries,
            habits = habits,
            habitRatings = habitRatings,
            goals = goals,
            goalRatings = goalRatings,
            expenses = expenses,
            today2027 = LocalDate.of(2027, 1, 12),
        )

        assertEquals(3, summary.daysWrittenCount)
        assertEquals(1, summary.lockedDaysCount)
        assertEquals(1, summary.totalTables)
        assertEquals(2, summary.longestWritingRun) // Jan 10 & Jan 11
        assertEquals(2, summary.ratedDaysCount)
        assertEquals(4.0f, summary.averageDayRating!!, 0.01f)
        assertEquals(5, summary.writtenDaysList.size) // Jan 10, 11, 12 (habit rating), 15, 18 (expense)

        val day10 = summary.dayDetailsByDate[LocalDate.of(2027, 1, 10)]!!
        assertTrue(day10.hasWriting)
        assertTrue(day10.isLocked)
        assertEquals(5, day10.dayRating)

        val day12 = summary.dayDetailsByDate[LocalDate.of(2027, 1, 12)]!!
        assertFalse(day12.hasWriting)
        assertEquals(4.0f, day12.habitAvgStars!!, 0.01f)

        val habitStat = summary.habitStats.single()
        assertEquals(2, habitStat.ratedDaysCount)
        assertEquals(4.5f, habitStat.averageStars!!, 0.01f)
        assertEquals(1, habitStat.fiveStarCount)

        val activeGoal = summary.goalStats.first { it.goalId == 20L }
        assertEquals(GoalStatus.ACTIVE, activeGoal.status)
        assertEquals(10, activeGoal.spanDays)
        assertEquals(0.1f, activeGoal.coverageFraction, 0.01f)

        val pastGoal = summary.goalStats.first { it.goalId == 21L }
        assertEquals(GoalStatus.COMPLETED, pastGoal.status)

        // Monthly habit & goal stats and chronological series checks
        val janStat = summary.monthlyStats.first {
            it.yearMonth.year == 2027 && it.yearMonth.monthValue == 1
        }
        assertEquals(2, janStat.habitRatingsCount)
        assertEquals(4.5f, janStat.avgHabitStars!!, 0.01f)
        assertEquals(1, janStat.goalRatingsCount)
        assertEquals(4.0f, janStat.avgGoalStars!!, 0.01f)

        assertEquals(
            listOf(LocalDate.of(2027, 1, 10) to 5, LocalDate.of(2027, 1, 12) to 4),
            habitStat.chronologicalSeries,
        )
        assertEquals(1, summary.habitRatingDistribution[5])
        assertEquals(1, summary.habitRatingDistribution[4])
        assertEquals(1, summary.goalRatingDistribution[4])

        // Expense analytics assertions
        assertEquals(530.0, summary.totalExpensesAmount, 0.01)
        assertEquals(3, summary.totalExpenseEntries)
        assertEquals(2, summary.expenseDaysCount)
        assertEquals(265.0, summary.avgSpendPerExpenseDay!!, 0.01)
        assertEquals(LocalDate.of(2027, 1, 10), summary.highestSpendDay?.date)
        assertEquals(450.0, summary.highestSpendDay?.totalAmount!!, 0.01)
        assertEquals(530.0, janStat.expenseTotal, 0.01)
        assertEquals(3, janStat.expenseCount)
        assertEquals(2, summary.topExpenseItems.size)
        assertEquals("Notebook", summary.topExpenseItems[0].itemName)
        assertEquals(330.0, summary.topExpenseItems[0].totalAmount, 0.01)
        assertEquals("Coffee", summary.topExpenseItems[1].itemName)
        assertEquals(200.0, summary.topExpenseItems[1].totalAmount, 0.01)
        assertEquals(2, summary.topExpenseItems[1].entryCount)
    }
}
