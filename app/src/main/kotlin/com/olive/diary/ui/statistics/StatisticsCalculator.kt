package com.olive.diary.ui.statistics

import com.olive.diary.data.local.entity.DailyEntryEntity
import com.olive.diary.data.local.entity.ExpenseEntity
import com.olive.diary.data.local.entity.GoalEntity
import com.olive.diary.data.local.entity.GoalRatingEntity
import com.olive.diary.data.local.entity.HabitEntity
import com.olive.diary.data.local.entity.HabitRatingEntity
import com.olive.diary.data.model.PageBlock
import com.olive.diary.data.model.PageDocument
import com.olive.diary.ui.components.OliveDate2027
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

data class DayActivityDetail(
    val date: LocalDate,
    val hasWriting: Boolean,
    val wordCount: Int,
    val tableCount: Int,
    val imageCount: Int,
    val dayTitle: String,
    val dayRating: Int?,
    val isLocked: Boolean,
    val habitRatingsCount: Int,
    val habitAvgStars: Float?,
    val goalRatingsCount: Int,
    val goalAvgStars: Float?,
    val intensity: Int,
    val expenseCount: Int = 0,
    val expenseTotal: Double = 0.0,
) {
    val hasAnyActivity: Boolean
        get() = hasWriting || dayRating != null || habitRatingsCount > 0 || goalRatingsCount > 0 || expenseCount > 0
}

data class MonthlyStatistic(
    val yearMonth: YearMonth,
    val writtenDays: Int,
    val totalDays: Int,
    val totalWords: Int,
    val avgDayRating: Float?,
    val avgHabitStars: Float? = null,
    val habitRatingsCount: Int = 0,
    val avgGoalStars: Float? = null,
    val goalRatingsCount: Int = 0,
    val expenseTotal: Double = 0.0,
    val expenseCount: Int = 0,
)

data class ExpenseItemStatistic(
    val itemName: String,
    val totalAmount: Double,
    val entryCount: Int,
)

data class ExpenseDaySummary(
    val date: LocalDate,
    val totalAmount: Double,
    val entries: List<ExpenseEntity>,
)

data class HabitStatistic(
    val habitId: Long,
    val title: String,
    val ratedDaysCount: Int,
    val averageStars: Float?,
    val fiveStarCount: Int,
    val distribution: Map<Int, Int>,
    val recentRatedDates: List<Pair<LocalDate, Int>>,
    val chronologicalSeries: List<Pair<LocalDate, Int>> = emptyList(),
)

enum class GoalStatus(val label: String) {
    ACTIVE("Active"),
    UPCOMING("Upcoming"),
    COMPLETED("Completed"),
}

data class GoalStatistic(
    val goalId: Long,
    val title: String,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val spanDays: Int,
    val ratedDaysCount: Int,
    val coverageFraction: Float,
    val averageStars: Float?,
    val distribution: Map<Int, Int>,
    val status: GoalStatus,
    val recentRatedDates: List<Pair<LocalDate, Int>>,
    val chronologicalSeries: List<Pair<LocalDate, Int>> = emptyList(),
)

data class StatisticsSummary(
    val daysWrittenCount: Int = 0,
    val totalWords: Int = 0,
    val totalTables: Int = 0,
    val totalImages: Int = 0,
    val lockedDaysCount: Int = 0,
    val longestWritingRun: Int = 0,
    val ratedDaysCount: Int = 0,
    val averageDayRating: Float? = null,
    val dayRatingDistribution: Map<Int, Int> = emptyMap(),
    val habitCount: Int = 0,
    val totalHabitRatings: Int = 0,
    val overallHabitAvg: Float? = null,
    val goalCount: Int = 0,
    val activeGoalCount: Int = 0,
    val totalGoalRatings: Int = 0,
    val overallGoalAvg: Float? = null,
    val monthlyStats: List<MonthlyStatistic> = emptyList(),
    val dayDetailsByDate: Map<LocalDate, DayActivityDetail> = emptyMap(),
    val writtenDaysList: List<DayActivityDetail> = emptyList(),
    val habitStats: List<HabitStatistic> = emptyList(),
    val goalStats: List<GoalStatistic> = emptyList(),
    val habitRatingDistribution: Map<Int, Int> = emptyMap(),
    val goalRatingDistribution: Map<Int, Int> = emptyMap(),
    val totalExpensesAmount: Double = 0.0,
    val totalExpenseEntries: Int = 0,
    val expenseDaysCount: Int = 0,
    val avgSpendPerExpenseDay: Double? = null,
    val highestSpendDay: ExpenseDaySummary? = null,
    val topExpenseItems: List<ExpenseItemStatistic> = emptyList(),
    val expenseDaysList: List<ExpenseDaySummary> = emptyList(),
)

/** Pure aggregation engine computing 2027 writing, rating, habit, and goal statistics. */
object StatisticsCalculator {

    fun compute(
        dailyEntries: List<DailyEntryEntity>,
        habits: List<HabitEntity>,
        habitRatings: List<HabitRatingEntity>,
        goals: List<GoalEntity>,
        goalRatings: List<GoalRatingEntity>,
        expenses: List<ExpenseEntity> = emptyList(),
        today2027: LocalDate = OliveDate2027.todayClampedTo2027(),
    ): StatisticsSummary {
        val docByDate = mutableMapOf<LocalDate, PageDocument>()
        dailyEntries.forEach { entry ->
            val date = OliveDate2027.parse2027Date(entry.dateIso)
            docByDate[date] = PageDocument.deserialize(entry.content)
        }

        val hRatingsByDate = habitRatings.groupBy { OliveDate2027.parse2027Date(it.dateIso) }
        val gRatingsByDate = goalRatings.groupBy { OliveDate2027.parse2027Date(it.dateIso) }
        val expensesByDate = expenses.groupBy { OliveDate2027.parse2027Date(it.dateIso) }

        val allActiveDates = (docByDate.keys + hRatingsByDate.keys + gRatingsByDate.keys + expensesByDate.keys).toSortedSet()
        val dayDetails = linkedMapOf<LocalDate, DayActivityDetail>()

        var daysWritten = 0
        var totalWords = 0
        var totalTables = 0
        var totalImages = 0
        var lockedDays = 0
        val dayScores = mutableListOf<Int>()

        for (date in allActiveDates) {
            val doc = docByDate[date]
            val words = doc?.wordCount() ?: 0
            val tables = doc?.blocks?.count { it is PageBlock.TableBlock } ?: 0
            val images = doc?.blocks?.count { it is PageBlock.ImageBlock } ?: 0
            val hasProseOrBlocks = doc != null && (
                doc.dayTitle.isNotBlank() ||
                    doc.blocks.any { block ->
                        when (block) {
                            is PageBlock.TextBlock -> block.text.isNotBlank()
                            is PageBlock.TableBlock -> true
                            is PageBlock.ImageBlock -> true
                            is PageBlock.DividerBlock -> true
                        }
                    }
                )
            val dayRating = doc?.dayRating?.takeIf { it in 1..5 }
            val isLocked = doc?.isLocked == true

            if (hasProseOrBlocks) daysWritten++
            if (isLocked) lockedDays++
            if (dayRating != null) dayScores.add(dayRating)
            totalWords += words
            totalTables += tables
            totalImages += images

            val hList = hRatingsByDate[date].orEmpty()
            val gList = gRatingsByDate[date].orEmpty()
            val eList = expensesByDate[date].orEmpty()
            val hAvg = if (hList.isEmpty()) null else hList.map { it.rating }.average().toFloat()
            val gAvg = if (gList.isEmpty()) null else gList.map { it.rating }.average().toFloat()
            val eTotal = eList.sumOf { it.amount }

            val intensity = when {
                !hasProseOrBlocks && dayRating == null && hList.isEmpty() && gList.isEmpty() && eList.isEmpty() -> 0
                words >= 250 || (words >= 120 && (tables > 0 || images > 0)) -> 4
                words >= 100 || (tables > 0 || images > 0) -> 3
                words >= 25 || hasProseOrBlocks -> 2
                else -> 1
            }

            dayDetails[date] = DayActivityDetail(
                date = date,
                hasWriting = hasProseOrBlocks,
                wordCount = words,
                tableCount = tables,
                imageCount = images,
                dayTitle = doc?.dayTitle.orEmpty(),
                dayRating = dayRating,
                isLocked = isLocked,
                habitRatingsCount = hList.size,
                habitAvgStars = hAvg,
                goalRatingsCount = gList.size,
                goalAvgStars = gAvg,
                intensity = intensity,
                expenseCount = eList.size,
                expenseTotal = eTotal,
            )
        }

        // Longest consecutive writing run across 2027
        val writtenDatesSorted = dayDetails.values.filter { it.hasWriting }.map { it.date }.sorted()
        var longestRun = 0
        var currentRun = 0
        var prevDate: LocalDate? = null
        for (d in writtenDatesSorted) {
            currentRun = if (prevDate != null && prevDate.plusDays(1) == d) currentRun + 1 else 1
            if (currentRun > longestRun) longestRun = currentRun
            prevDate = d
        }

        // Monthly breakdown (Dec 2026..Jan 2028)
        val monthlyStats = OliveDate2027.ALL_MONTHS.map { ym ->
            val monthDetails = dayDetails.values.filter {
                it.date.year == ym.year && it.date.monthValue == ym.monthValue
            }
            val ratings = monthDetails.mapNotNull { it.dayRating }
            val monthHabitRatings = hRatingsByDate.entries
                .filter { (d, _) -> d.year == ym.year && d.monthValue == ym.monthValue }
                .flatMap { it.value }
            val monthGoalRatings = gRatingsByDate.entries
                .filter { (d, _) -> d.year == ym.year && d.monthValue == ym.monthValue }
                .flatMap { it.value }
            val monthExpenses = expensesByDate.entries
                .filter { (d, _) -> d.year == ym.year && d.monthValue == ym.monthValue }
                .flatMap { it.value }
            MonthlyStatistic(
                yearMonth = ym,
                writtenDays = monthDetails.count { it.hasWriting },
                totalDays = ym.lengthOfMonth(),
                totalWords = monthDetails.sumOf { it.wordCount },
                avgDayRating = if (ratings.isEmpty()) null else ratings.average().toFloat(),
                avgHabitStars = if (monthHabitRatings.isEmpty()) null else {
                    monthHabitRatings.map { it.rating }.average().toFloat()
                },
                habitRatingsCount = monthHabitRatings.size,
                avgGoalStars = if (monthGoalRatings.isEmpty()) null else {
                    monthGoalRatings.map { it.rating }.average().toFloat()
                },
                goalRatingsCount = monthGoalRatings.size,
                expenseTotal = monthExpenses.sumOf { it.amount },
                expenseCount = monthExpenses.size,
            )
        }

        // Habit stats
        val habitRatingsByHabit = habitRatings.groupBy { it.habitId }
        val habitStats = habits.map { habit ->
            val ratings = habitRatingsByHabit[habit.id].orEmpty()
            val ascDates = ratings.map {
                OliveDate2027.parse2027Date(it.dateIso) to it.rating
            }.sortedBy { it.first }
            val dist = (1..5).associateWith { star -> ratings.count { it.rating == star } }
            HabitStatistic(
                habitId = habit.id,
                title = habit.title,
                ratedDaysCount = ratings.size,
                averageStars = if (ratings.isEmpty()) null else ratings.map { it.rating }.average().toFloat(),
                fiveStarCount = ratings.count { it.rating == 5 },
                distribution = dist,
                recentRatedDates = ascDates.asReversed().take(14),
                chronologicalSeries = ascDates,
            )
        }

        // Goal stats
        val goalRatingsByGoal = goalRatings.groupBy { it.goalId }
        val goalStats = goals.map { goal ->
            val start = OliveDate2027.parse2027Date(goal.startDateIso)
            val end = OliveDate2027.parse2027Date(goal.endDateIso)
            val orderedStart = minOf(start, end)
            val orderedEnd = maxOf(start, end)
            val spanDays = (ChronoUnit.DAYS.between(orderedStart, orderedEnd).toInt() + 1).coerceAtLeast(1)

            val ratings = goalRatingsByGoal[goal.id].orEmpty()
            val ascDates = ratings.map {
                OliveDate2027.parse2027Date(it.dateIso) to it.rating
            }.sortedBy { it.first }
            val dist = (1..5).associateWith { star -> ratings.count { it.rating == star } }
            val status = when {
                today2027.isBefore(orderedStart) -> GoalStatus.UPCOMING
                today2027.isAfter(orderedEnd) -> GoalStatus.COMPLETED
                else -> GoalStatus.ACTIVE
            }

            GoalStatistic(
                goalId = goal.id,
                title = goal.title,
                startDate = orderedStart,
                endDate = orderedEnd,
                spanDays = spanDays,
                ratedDaysCount = ratings.size,
                coverageFraction = (ratings.size.toFloat() / spanDays.toFloat()).coerceIn(0f, 1f),
                averageStars = if (ratings.isEmpty()) null else ratings.map { it.rating }.average().toFloat(),
                distribution = dist,
                status = status,
                recentRatedDates = ascDates.asReversed().take(14),
                chronologicalSeries = ascDates,
            )
        }

        val overallHabitAvg = if (habitRatings.isEmpty()) null else {
            habitRatings.map { it.rating }.average().toFloat()
        }
        val overallGoalAvg = if (goalRatings.isEmpty()) null else {
            goalRatings.map { it.rating }.average().toFloat()
        }

        val expenseDaysList = expensesByDate.entries
            .map { (date, list) ->
                ExpenseDaySummary(
                    date = date,
                    totalAmount = list.sumOf { it.amount },
                    entries = list,
                )
            }
            .sortedByDescending { it.date }
        val totalExpensesAmount = expenses.sumOf { it.amount }
        val topExpenseItems = expenses
            .groupBy { it.item.trim().lowercase() }
            .values
            .map { group ->
                ExpenseItemStatistic(
                    itemName = group.first().item.trim().ifEmpty { "Expense" },
                    totalAmount = group.sumOf { it.amount },
                    entryCount = group.size,
                )
            }
            .sortedByDescending { it.totalAmount }

        return StatisticsSummary(
            daysWrittenCount = daysWritten,
            totalWords = totalWords,
            totalTables = totalTables,
            totalImages = totalImages,
            lockedDaysCount = lockedDays,
            longestWritingRun = longestRun,
            ratedDaysCount = dayScores.size,
            averageDayRating = if (dayScores.isEmpty()) null else dayScores.average().toFloat(),
            dayRatingDistribution = (1..5).associateWith { s -> dayScores.count { it == s } },
            habitCount = habits.size,
            totalHabitRatings = habitRatings.size,
            overallHabitAvg = overallHabitAvg,
            goalCount = goals.size,
            activeGoalCount = goalStats.count { it.status == GoalStatus.ACTIVE },
            totalGoalRatings = goalRatings.size,
            overallGoalAvg = overallGoalAvg,
            monthlyStats = monthlyStats,
            dayDetailsByDate = dayDetails,
            writtenDaysList = dayDetails.values.filter { it.hasAnyActivity }.sortedByDescending { it.date },
            habitStats = habitStats,
            goalStats = goalStats,
            habitRatingDistribution = (1..5).associateWith { s -> habitRatings.count { it.rating == s } },
            goalRatingDistribution = (1..5).associateWith { s -> goalRatings.count { it.rating == s } },
            totalExpensesAmount = totalExpensesAmount,
            totalExpenseEntries = expenses.size,
            expenseDaysCount = expenseDaysList.size,
            avgSpendPerExpenseDay = if (expenseDaysList.isEmpty()) null else totalExpensesAmount / expenseDaysList.size,
            highestSpendDay = expenseDaysList.maxByOrNull { it.totalAmount },
            topExpenseItems = topExpenseItems,
            expenseDaysList = expenseDaysList,
        )
    }
}
