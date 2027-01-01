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
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale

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

data class WeeklyExpenseStatistic(
    val weekStart: LocalDate,
    val weekEnd: LocalDate,
    val totalAmount: Double,
    val entryCount: Int,
    val activeDays: Int,
    val topItem: String? = null,
)

data class DayOfWeekExpenseStatistic(
    val dayOfWeek: DayOfWeek,
    val shortLabel: String,
    val fullLabel: String,
    val totalAmount: Double,
    val entryCount: Int,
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

data class HabitImpactInsight(
    val habitId: Long,
    val title: String,
    val highDaysCount: Int,
    val highDaysAvgMood: Float?,
    val otherDaysAvgMood: Float?,
    val highDaysAvgSpend: Double?,
    val otherDaysAvgSpend: Double?,
)

enum class HeatmapActivityFilter(val label: String) {
    ALL("All"),
    WRITING("Writing"),
    RATINGS("Ratings"),
    HABITS("Habits"),
    SPEND("Spend"),
}

enum class TrendPeriod(val label: String) {
    WEEK("Week"),
    MONTH("Month"),
    YEAR("Year"),
}

data class WeekdayWritingStatistic(
    val dayOfWeek: DayOfWeek,
    val shortLabel: String,
    val writtenDays: Int,
    val avgWords: Int,
)

data class PersonalInsight(
    val category: String,
    val title: String,
    val detail: String,
    val sampleNote: String,
)

data class MoodSpendCorrelation(
    val goodMoodDaysCount: Int = 0,
    val goodMoodAvgSpend: Double? = null,
    val lowMoodDaysCount: Int = 0,
    val lowMoodAvgSpend: Double? = null,
    val goodMoodAvgHabitStars: Float? = null,
    val lowMoodAvgHabitStars: Float? = null,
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
    val avgWeeklySpendActive: Double? = null,
    val avgMonthlySpendActive: Double? = null,
    val thisWeekSpend: Double = 0.0,
    val prevWeekSpend: Double = 0.0,
    val thisMonthSpend: Double = 0.0,
    val prevMonthSpend: Double = 0.0,
    val referenceDate: LocalDate = OliveDate2027.todayClampedTo2027(),
    val highestSpendDay: ExpenseDaySummary? = null,
    val topExpenseItems: List<ExpenseItemStatistic> = emptyList(),
    val expenseDaysList: List<ExpenseDaySummary> = emptyList(),
    val weeklyExpenseStats: List<WeeklyExpenseStatistic> = emptyList(),
    val dayOfWeekExpenses: List<DayOfWeekExpenseStatistic> = emptyList(),
    val habitImpacts: List<HabitImpactInsight> = emptyList(),
    val moodSpendCorrelation: MoodSpendCorrelation = MoodSpendCorrelation(),
    val elapsedDaysInSpan: Int = 1,
    val writingConsistencyPercent: Int = 0,
    val avgWordsPerWrittenDay: Int = 0,
    val habitConsistencyPercent: Int? = null,
    val highHabitRatingsCount: Int = 0,
    val completedGoalCount: Int = 0,
    val overallGoalCoveragePercent: Int? = null,
    val writtenDaysMomDelta: String? = null,
    val dayRatingMomDelta: String? = null,
    val habitAvgMomDelta: String? = null,
    val spendMomDelta: String? = null,
    val weekdayWritingStats: List<WeekdayWritingStatistic> = emptyList(),
    val personalInsights: List<PersonalInsight> = emptyList(),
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

        // Weekly expense series across the full span (Monday -> Sunday)
        val firstWeekMonday = OliveDate2027.MIN_DATE.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val lastWeekMonday = OliveDate2027.MAX_DATE.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val expensesByWeekStart = expenses.groupBy { exp ->
            OliveDate2027.parse2027Date(exp.dateIso).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        }
        val weeklyExpenseStats = buildList {
            var cursor = firstWeekMonday
            while (!cursor.isAfter(lastWeekMonday)) {
                val weekEntries = expensesByWeekStart[cursor].orEmpty()
                val topItem = weekEntries
                    .groupBy { it.item.trim().lowercase() }
                    .values
                    .maxByOrNull { grp -> grp.sumOf { it.amount } }
                    ?.firstOrNull()
                    ?.item
                    ?.trim()
                add(
                    WeeklyExpenseStatistic(
                        weekStart = cursor,
                        weekEnd = cursor.plusDays(6),
                        totalAmount = weekEntries.sumOf { it.amount },
                        entryCount = weekEntries.size,
                        activeDays = weekEntries.map { it.dateIso }.distinct().size,
                        topItem = topItem,
                    ),
                )
                cursor = cursor.plusWeeks(1)
            }
        }

        val activeWeeks = weeklyExpenseStats.filter { it.entryCount > 0 }
        val activeMonths = monthlyStats.filter { it.expenseCount > 0 }
        val thisWeekStart = today2027.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val prevWeekStart = thisWeekStart.minusWeeks(1)
        val thisYm = YearMonth.from(today2027)
        val prevYm = thisYm.minusMonths(1)

        val dayOfWeekExpenses = DayOfWeek.entries.map { dow ->
            val matching = expenses.filter { OliveDate2027.parse2027Date(it.dateIso).dayOfWeek == dow }
            DayOfWeekExpenseStatistic(
                dayOfWeek = dow,
                shortLabel = dow.getDisplayName(TextStyle.SHORT, Locale.getDefault()).take(3),
                fullLabel = dow.getDisplayName(TextStyle.FULL, Locale.getDefault()),
                totalAmount = matching.sumOf { it.amount },
                entryCount = matching.size,
            )
        }

        // Habit x Mood & Spend Correlations (100% local math)
        val ratedDayEntries = dayDetails.values.filter { it.dayRating != null }
        val habitImpacts = habits.mapNotNull { habit ->
            val ratings = habitRatingsByHabit[habit.id].orEmpty()
            if (ratings.isEmpty()) return@mapNotNull null
            val highDates = ratings.filter { it.rating >= 4 }
                .map { OliveDate2027.parse2027Date(it.dateIso) }
                .toSet()
            val lowHabitDates = ratings.filter { it.rating < 4 }
                .map { OliveDate2027.parse2027Date(it.dateIso) }
                .toSet()

            val highMoods = ratedDayEntries.filter { it.date in highDates }.mapNotNull { it.dayRating }
            val otherMoodBase = if (lowHabitDates.isNotEmpty()) {
                ratedDayEntries.filter { it.date in lowHabitDates }
            } else {
                ratedDayEntries.filter { it.date !in highDates }
            }
            val otherMoods = otherMoodBase.mapNotNull { it.dayRating }

            val highSpendDays = highDates.mapNotNull { d -> dayDetails[d] }.filter { it.expenseCount > 0 || it.dayRating != null || it.hasWriting }
            val otherSpendDays = (if (lowHabitDates.isNotEmpty()) lowHabitDates else dayDetails.keys - highDates)
                .mapNotNull { d -> dayDetails[d] }
                .filter { it.expenseCount > 0 || it.dayRating != null || it.hasWriting }

            HabitImpactInsight(
                habitId = habit.id,
                title = habit.title,
                highDaysCount = highDates.size,
                highDaysAvgMood = if (highMoods.isEmpty()) null else highMoods.average().toFloat(),
                otherDaysAvgMood = if (otherMoods.isEmpty()) null else otherMoods.average().toFloat(),
                highDaysAvgSpend = if (highSpendDays.isEmpty() || totalExpenseEntriesOrZero(highSpendDays) == 0) {
                    null
                } else {
                    highSpendDays.sumOf { it.expenseTotal } / highSpendDays.size
                },
                otherDaysAvgSpend = if (otherSpendDays.isEmpty() || totalExpenseEntriesOrZero(otherSpendDays) == 0) {
                    null
                } else {
                    otherSpendDays.sumOf { it.expenseTotal } / otherSpendDays.size
                },
            )
        }

        val goodMoodDays = ratedDayEntries.filter { (it.dayRating ?: 0) >= 4 }
        val lowMoodDays = ratedDayEntries.filter { (it.dayRating ?: 0) in 1..3 }
        val goodHabitStars = goodMoodDays.mapNotNull { it.habitAvgStars }
        val lowHabitStars = lowMoodDays.mapNotNull { it.habitAvgStars }
        val hasAnySpendOnRatedDays = ratedDayEntries.any { it.expenseCount > 0 }
        val moodSpendCorrelation = MoodSpendCorrelation(
            goodMoodDaysCount = goodMoodDays.size,
            goodMoodAvgSpend = if (!hasAnySpendOnRatedDays || goodMoodDays.isEmpty()) null else {
                goodMoodDays.sumOf { it.expenseTotal } / goodMoodDays.size
            },
            lowMoodDaysCount = lowMoodDays.size,
            lowMoodAvgSpend = if (!hasAnySpendOnRatedDays || lowMoodDays.isEmpty()) null else {
                lowMoodDays.sumOf { it.expenseTotal } / lowMoodDays.size
            },
            goodMoodAvgHabitStars = if (goodHabitStars.isEmpty()) null else goodHabitStars.average().toFloat(),
            lowMoodAvgHabitStars = if (lowHabitStars.isEmpty()) null else lowHabitStars.average().toFloat(),
        )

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
            avgWeeklySpendActive = if (activeWeeks.isEmpty()) null else totalExpensesAmount / activeWeeks.size,
            avgMonthlySpendActive = if (activeMonths.isEmpty()) null else totalExpensesAmount / activeMonths.size,
            thisWeekSpend = expensesByWeekStart[thisWeekStart].orEmpty().sumOf { it.amount },
            prevWeekSpend = expensesByWeekStart[prevWeekStart].orEmpty().sumOf { it.amount },
            thisMonthSpend = monthlyStats.firstOrNull { it.yearMonth == thisYm }?.expenseTotal ?: 0.0,
            prevMonthSpend = monthlyStats.firstOrNull { it.yearMonth == prevYm }?.expenseTotal ?: 0.0,
            referenceDate = today2027,
            highestSpendDay = expenseDaysList.maxByOrNull { it.totalAmount },
            topExpenseItems = topExpenseItems,
            expenseDaysList = expenseDaysList,
            weeklyExpenseStats = weeklyExpenseStats,
            dayOfWeekExpenses = dayOfWeekExpenses,
            habitImpacts = habitImpacts,
            moodSpendCorrelation = moodSpendCorrelation,
            elapsedDaysInSpan = computeElapsedDays(today2027),
            writingConsistencyPercent = if (daysWritten == 0) 0 else {
                ((daysWritten.toFloat() / computeElapsedDays(today2027).toFloat()) * 100f)
                    .toInt()
                    .coerceIn(1, 100)
            },
            avgWordsPerWrittenDay = if (daysWritten == 0) 0 else (totalWords / daysWritten),
            habitConsistencyPercent = if (habitRatings.isEmpty()) null else {
                ((habitRatings.count { it.rating >= 4 }.toFloat() / habitRatings.size.toFloat()) * 100f)
                    .toInt()
                    .coerceIn(0, 100)
            },
            highHabitRatingsCount = habitRatings.count { it.rating >= 4 },
            completedGoalCount = goalStats.count { it.status == GoalStatus.COMPLETED },
            overallGoalCoveragePercent = if (goalStats.isEmpty()) null else {
                (goalStats.map { it.coverageFraction }.average() * 100.0).toInt().coerceIn(0, 100)
            },
            writtenDaysMomDelta = computeWrittenMomDelta(monthlyStats, thisYm, prevYm),
            dayRatingMomDelta = computeRatingMomDelta(monthlyStats, thisYm, prevYm, useHabit = false),
            habitAvgMomDelta = computeRatingMomDelta(monthlyStats, thisYm, prevYm, useHabit = true),
            spendMomDelta = computeSpendMomDelta(monthlyStats, thisYm, prevYm),
            weekdayWritingStats = computeWeekdayWriting(dayDetails),
            personalInsights = buildPersonalInsights(
                monthlyStats = monthlyStats,
                habitStats = habitStats,
                habitImpacts = habitImpacts,
                dayOfWeekExpenses = dayOfWeekExpenses,
                longestRun = longestRun,
                totalWords = totalWords,
                daysWritten = daysWritten,
                thisYm = thisYm,
                prevYm = prevYm,
            ),
        )
    }

    private fun totalExpenseEntriesOrZero(days: List<DayActivityDetail>): Int =
        days.sumOf { it.expenseCount }

    private fun computeElapsedDays(today2027: LocalDate): Int {
        val start = LocalDate.of(2027, 1, 1)
        val clamped = when {
            today2027.isBefore(start) -> start
            today2027.isAfter(LocalDate.of(2027, 12, 31)) -> LocalDate.of(2027, 12, 31)
            else -> today2027
        }
        return (ChronoUnit.DAYS.between(start, clamped).toInt() + 1).coerceAtLeast(1)
    }

    private fun computeWrittenMomDelta(
        monthlyStats: List<MonthlyStatistic>,
        thisYm: YearMonth,
        prevYm: YearMonth,
    ): String? {
        val cur = monthlyStats.firstOrNull { it.yearMonth == thisYm } ?: return null
        val prev = monthlyStats.firstOrNull { it.yearMonth == prevYm } ?: return null
        if (prev.writtenDays == 0 && cur.writtenDays == 0) return null
        if (prev.writtenDays == 0) return "${cur.writtenDays}d this mo"
        val diff = cur.writtenDays - prev.writtenDays
        val sign = if (diff > 0) "+" else ""
        return "$sign${diff}d vs ${OliveDate2027.shortMonthName(prevYm)}"
    }

    private fun computeRatingMomDelta(
        monthlyStats: List<MonthlyStatistic>,
        thisYm: YearMonth,
        prevYm: YearMonth,
        useHabit: Boolean,
    ): String? {
        val cur = monthlyStats.firstOrNull { it.yearMonth == thisYm } ?: return null
        val prev = monthlyStats.firstOrNull { it.yearMonth == prevYm } ?: return null
        val curVal = if (useHabit) cur.avgHabitStars else cur.avgDayRating
        val prevVal = if (useHabit) prev.avgHabitStars else prev.avgDayRating
        if (curVal == null || prevVal == null) return null
        val diff = curVal - prevVal
        val sign = if (diff > 0f) "+" else ""
        return String.format(Locale.US, "%s%.1f vs %s", sign, diff, OliveDate2027.shortMonthName(prevYm))
    }

    private fun computeSpendMomDelta(
        monthlyStats: List<MonthlyStatistic>,
        thisYm: YearMonth,
        prevYm: YearMonth,
    ): String? {
        val cur = monthlyStats.firstOrNull { it.yearMonth == thisYm } ?: return null
        val prev = monthlyStats.firstOrNull { it.yearMonth == prevYm } ?: return null
        if (prev.expenseCount == 0) return null
        val pct = (((cur.expenseTotal - prev.expenseTotal) / prev.expenseTotal.coerceAtLeast(1.0)) * 100.0).toInt()
        val sign = if (pct > 0) "+" else ""
        return "$sign$pct% vs ${OliveDate2027.shortMonthName(prevYm)}"
    }

    private fun computeWeekdayWriting(
        dayDetails: Map<LocalDate, DayActivityDetail>,
    ): List<WeekdayWritingStatistic> {
        val written = dayDetails.values.filter { it.hasWriting }
        return DayOfWeek.entries.map { dow ->
            val matching = written.filter { it.date.dayOfWeek == dow }
            WeekdayWritingStatistic(
                dayOfWeek = dow,
                shortLabel = dow.getDisplayName(TextStyle.SHORT, Locale.getDefault()).take(3),
                writtenDays = matching.size,
                avgWords = if (matching.isEmpty()) 0 else matching.sumOf { it.wordCount } / matching.size,
            )
        }
    }

    private fun buildPersonalInsights(
        monthlyStats: List<MonthlyStatistic>,
        habitStats: List<HabitStatistic>,
        habitImpacts: List<HabitImpactInsight>,
        dayOfWeekExpenses: List<DayOfWeekExpenseStatistic>,
        longestRun: Int,
        totalWords: Int,
        daysWritten: Int,
        thisYm: YearMonth,
        prevYm: YearMonth,
    ): List<PersonalInsight> {
        val insights = mutableListOf<PersonalInsight>()

        // 1. Most consistent writing month
        val bestWrittenMonth = monthlyStats.filter { it.writtenDays >= 2 }.maxByOrNull { it.writtenDays }
        if (bestWrittenMonth != null) {
            val ratePct = ((bestWrittenMonth.writtenDays.toFloat() / bestWrittenMonth.totalDays) * 100f).toInt()
            insights += PersonalInsight(
                category = "Consistency",
                title = "Most consistent month: ${OliveDate2027.formatMonthYear(bestWrittenMonth.yearMonth)}",
                detail = "${bestWrittenMonth.writtenDays} of ${bestWrittenMonth.totalDays} days written ($ratePct%) · ${bestWrittenMonth.totalWords} words.",
                sampleNote = "Based on ${bestWrittenMonth.writtenDays} recorded entries",
            )
        }

        // 2. Best-rated month (requires >= 2 rated days in a month)
        val bestRatedMonth = monthlyStats.filter { it.avgDayRating != null }.maxByOrNull { it.avgDayRating ?: 0f }
        if (bestRatedMonth != null && bestRatedMonth.avgDayRating != null) {
            insights += PersonalInsight(
                category = "Mood",
                title = "Highest rated month: ${OliveDate2027.formatMonthYear(bestRatedMonth.yearMonth)}",
                detail = String.format(
                    Locale.US,
                    "Average day score of %.1f / 5 during this month.",
                    bestRatedMonth.avgDayRating,
                ),
                sampleNote = if (longestRun >= 2) "Longest consecutive writing run: $longestRun days" else "All rated days included",
            )
        } else if (daysWritten >= 2) {
            insights += PersonalInsight(
                category = "Writing",
                title = "Peak writing streak: $longestRun consecutive days",
                detail = "You have written $totalWords words across $daysWritten daily page(s).",
                sampleNote = "Sample: $daysWritten day(s)",
            )
        }

        // 3. Most consistent habit (requires >= 2 rated days)
        val topHabit = habitStats.filter { it.ratedDaysCount >= 2 && it.averageStars != null }
            .maxByOrNull { it.averageStars ?: 0f }
        if (topHabit != null && topHabit.averageStars != null) {
            insights += PersonalInsight(
                category = "Habits",
                title = "Steadiest habit: ${topHabit.title}",
                detail = String.format(
                    Locale.US,
                    "Averaging %.1f ★ with %d five-star day(s).",
                    topHabit.averageStars,
                    topHabit.fiveStarCount,
                ),
                sampleNote = "Sample: ${topHabit.ratedDaysCount} rated day(s)",
            )
        }

        // 4. Non-causal Habit × Mood association (only when both comparison groups have data)
        val bestImpact = habitImpacts.firstOrNull {
            it.highDaysCount >= 2 && it.highDaysAvgMood != null && it.otherDaysAvgMood != null
        }
        if (bestImpact != null && bestImpact.highDaysAvgMood != null && bestImpact.otherDaysAvgMood != null) {
            insights += PersonalInsight(
                category = "Pattern",
                title = "${bestImpact.title} & daily ratings often move together",
                detail = String.format(
                    Locale.US,
                    "On days rated ≥4★ for \"%s\", average day score was %.1f/5 vs %.1f/5 on other rated days.",
                    bestImpact.title,
                    bestImpact.highDaysAvgMood,
                    bestImpact.otherDaysAvgMood,
                ),
                sampleNote = "Observed across ${bestImpact.highDaysCount} high-habit day(s) · association only",
            )
        }

        // 5. Spending pattern (top weekday or month comparison)
        val topSpendWeekday = dayOfWeekExpenses.filter { it.entryCount >= 2 }.maxByOrNull { it.totalAmount }
        if (topSpendWeekday != null) {
            insights += PersonalInsight(
                category = "Spending",
                title = "Highest spend weekday: ${topSpendWeekday.fullLabel}",
                detail = "${formatStatAmount(topSpendWeekday.totalAmount)} total logged on ${topSpendWeekday.fullLabel}s.",
                sampleNote = "Sample: ${topSpendWeekday.entryCount} expense entry(s)",
            )
        } else {
            val spendDelta = computeSpendMomDelta(monthlyStats, thisYm, prevYm)
            if (spendDelta != null) {
                insights += PersonalInsight(
                    category = "Spending",
                    title = "Monthly spend pace: $spendDelta",
                    detail = "Compares your recorded spending this month against ${OliveDate2027.formatMonthYear(prevYm)}.",
                    sampleNote = "Based on logged daily expenses",
                )
            }
        }

        return insights
    }
}

fun heatmapIntensityForFilter(
    detail: DayActivityDetail?,
    filter: HeatmapActivityFilter,
): Int {
    if (detail == null) return 0
    return when (filter) {
        HeatmapActivityFilter.ALL -> detail.intensity
        HeatmapActivityFilter.WRITING -> when {
            !detail.hasWriting -> 0
            detail.wordCount >= 250 -> 4
            detail.wordCount >= 120 -> 3
            detail.wordCount >= 30 -> 2
            else -> 1
        }
        HeatmapActivityFilter.RATINGS -> when (val r = detail.dayRating) {
            null -> 0
            5 -> 4
            4 -> 3
            3 -> 2
            else -> 1
        }
        HeatmapActivityFilter.HABITS -> {
            val avg = detail.habitAvgStars ?: detail.goalAvgStars ?: return 0
            when {
                avg >= 4.5f -> 4
                avg >= 3.5f -> 3
                avg >= 2.5f -> 2
                else -> 1
            }
        }
        HeatmapActivityFilter.SPEND -> when {
            detail.expenseCount == 0 -> 0
            detail.expenseTotal >= 2000.0 -> 4
            detail.expenseTotal >= 800.0 -> 3
            detail.expenseTotal >= 200.0 -> 2
            else -> 1
        }
    }
}

fun dayHasRecordedMetricForFilter(
    detail: DayActivityDetail?,
    filter: HeatmapActivityFilter,
): Boolean {
    if (detail == null) return false
    return when (filter) {
        HeatmapActivityFilter.ALL -> detail.hasAnyActivity
        HeatmapActivityFilter.WRITING -> detail.hasWriting
        HeatmapActivityFilter.RATINGS -> detail.dayRating != null
        HeatmapActivityFilter.HABITS -> detail.habitRatingsCount > 0 || detail.goalRatingsCount > 0
        HeatmapActivityFilter.SPEND -> detail.expenseCount > 0
    }
}
