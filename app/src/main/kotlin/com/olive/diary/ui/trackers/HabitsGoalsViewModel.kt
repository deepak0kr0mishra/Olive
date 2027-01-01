package com.olive.diary.ui.trackers

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.olive.diary.data.local.entity.GoalEntity
import com.olive.diary.data.local.entity.HabitEntity
import com.olive.diary.data.repository.OliveRepository
import com.olive.diary.ui.components.OliveDate2027
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.temporal.ChronoUnit

data class HabitWithStats(
    val habit: HabitEntity,
    val averageStars: Float?,
    val ratedCount: Int,
    val currentStreak: Int = 0,
    val todayRating: Int = 0,
    val last7Days: List<Pair<LocalDate, Int>> = emptyList(),
)

data class GoalWithStats(
    val goal: GoalEntity,
    val averageStars: Float?,
    val ratedCount: Int,
    val spanDays: Int = 1,
    val coverageFraction: Float = 0f,
    val todayRating: Int = 0,
)

data class HabitsGoalsUiState(
    val todayDate: LocalDate = OliveDate2027.todayClampedTo2027(),
    val habits: List<HabitWithStats> = emptyList(),
    val goals: List<GoalWithStats> = emptyList(),
)

/** ViewModel for creating, editing, rating today's progress, and reviewing Habits and date-bounded Goals. */
@OptIn(ExperimentalCoroutinesApi::class)
class HabitsGoalsViewModel(
    private val repository: OliveRepository,
) : ViewModel() {

    private val profileIdFlow = repository.activeProfileId.filterNotNull()

    private val habitsFlow = profileIdFlow.flatMapLatest { repository.observeHabits(it) }
    private val habitRatingsFlow = profileIdFlow.flatMapLatest { repository.observeAllHabitRatings(it) }
    private val goalsFlow = profileIdFlow.flatMapLatest { repository.observeGoals(it) }
    private val goalRatingsFlow = profileIdFlow.flatMapLatest { repository.observeAllGoalRatings(it) }

    val uiState: StateFlow<HabitsGoalsUiState> = combine(
        habitsFlow,
        habitRatingsFlow,
        goalsFlow,
        goalRatingsFlow,
    ) { habits, hRatings, goals, gRatings ->
        val today2027 = OliveDate2027.todayClampedTo2027()
        val todayIso = OliveDate2027.formatIso(today2027)
        val hMap = hRatings.groupBy { it.habitId }
        val gMap = gRatings.groupBy { it.goalId }
        val recent7Dates = (6L downTo 0L).map { today2027.minusDays(it) }

        HabitsGoalsUiState(
            todayDate = today2027,
            habits = habits.map { h ->
                val list = hMap[h.id].orEmpty()
                val byDate = list.associateBy({ OliveDate2027.parse2027Date(it.dateIso) }, { it.rating })
                HabitWithStats(
                    habit = h,
                    averageStars = if (list.isEmpty()) null else list.map { it.rating }.average().toFloat(),
                    ratedCount = list.size,
                    currentStreak = computeHabitStreak(byDate, today2027),
                    todayRating = list.firstOrNull { it.dateIso == todayIso }?.rating ?: 0,
                    last7Days = recent7Dates.map { d -> d to (byDate[d] ?: 0) },
                )
            },
            goals = goals.map { g ->
                val list = gMap[g.id].orEmpty()
                val startD = OliveDate2027.parse2027Date(g.startDateIso)
                val endD = OliveDate2027.parse2027Date(g.endDateIso)
                val span = (ChronoUnit.DAYS.between(minOf(startD, endD), maxOf(startD, endD)).toInt() + 1).coerceAtLeast(1)
                GoalWithStats(
                    goal = g,
                    averageStars = if (list.isEmpty()) null else list.map { it.rating }.average().toFloat(),
                    ratedCount = list.size,
                    spanDays = span,
                    coverageFraction = (list.size.toFloat() / span.toFloat()).coerceIn(0f, 1f),
                    todayRating = list.firstOrNull { it.dateIso == todayIso }?.rating ?: 0,
                )
            },
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HabitsGoalsUiState(),
    )

    fun rateHabitToday(habitId: Long, stars: Int?) {
        val profileId = repository.activeProfileId.value ?: return
        val todayIso = OliveDate2027.formatIso(OliveDate2027.todayClampedTo2027())
        viewModelScope.launch {
            repository.setHabitRating(profileId, habitId, todayIso, stars)
        }
    }

    fun rateGoalToday(goalId: Long, stars: Int?) {
        val profileId = repository.activeProfileId.value ?: return
        val todayIso = OliveDate2027.formatIso(OliveDate2027.todayClampedTo2027())
        viewModelScope.launch {
            repository.setGoalRating(profileId, goalId, todayIso, stars)
        }
    }

    fun createHabit(title: String) {
        val profileId = repository.activeProfileId.value ?: return
        viewModelScope.launch {
            repository.createHabit(profileId, title)
        }
    }

    fun renameHabit(habitId: Long, title: String) {
        viewModelScope.launch {
            repository.renameHabit(habitId, title)
        }
    }

    fun deleteHabit(habitId: Long) {
        viewModelScope.launch {
            repository.deleteHabit(habitId)
        }
    }

    fun createGoal(title: String, startDateIso: String, endDateIso: String) {
        val profileId = repository.activeProfileId.value ?: return
        viewModelScope.launch {
            repository.createGoal(profileId, title, startDateIso, endDateIso)
        }
    }

    fun updateGoal(goalId: Long, title: String, startDateIso: String, endDateIso: String) {
        viewModelScope.launch {
            repository.updateGoal(goalId, title, startDateIso, endDateIso)
        }
    }

    fun deleteGoal(goalId: Long) {
        viewModelScope.launch {
            repository.deleteGoal(goalId)
        }
    }

    class Factory(private val repository: OliveRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return HabitsGoalsViewModel(repository) as T
        }
    }
}

internal fun computeHabitStreak(
    ratingsByDate: Map<LocalDate, Int>,
    today: LocalDate,
): Int {
    val startAnchor = when {
        (ratingsByDate[today] ?: 0) >= 4 -> today
        (ratingsByDate[today.minusDays(1)] ?: 0) >= 4 -> today.minusDays(1)
        else -> return 0
    }
    var streak = 0
    var cursor = startAnchor
    while ((ratingsByDate[cursor] ?: 0) >= 4) {
        streak++
        cursor = cursor.minusDays(1)
    }
    return streak
}
