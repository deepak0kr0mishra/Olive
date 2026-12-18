package com.olive.diary.ui.trackers

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.olive.diary.data.local.entity.GoalEntity
import com.olive.diary.data.local.entity.HabitEntity
import com.olive.diary.data.repository.OliveRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HabitWithStats(
    val habit: HabitEntity,
    val averageStars: Float?,
    val ratedCount: Int,
)

data class GoalWithStats(
    val goal: GoalEntity,
    val averageStars: Float?,
    val ratedCount: Int,
)

data class HabitsGoalsUiState(
    val habits: List<HabitWithStats> = emptyList(),
    val goals: List<GoalWithStats> = emptyList(),
)

/** ViewModel for creating, editing, and reviewing daily Habits and date-bounded Goals. */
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
        val hMap = hRatings.groupBy { it.habitId }
        val gMap = gRatings.groupBy { it.goalId }

        HabitsGoalsUiState(
            habits = habits.map { h ->
                val list = hMap[h.id].orEmpty()
                HabitWithStats(
                    habit = h,
                    averageStars = if (list.isEmpty()) null else list.map { it.rating }.average().toFloat(),
                    ratedCount = list.size,
                )
            },
            goals = goals.map { g ->
                val list = gMap[g.id].orEmpty()
                GoalWithStats(
                    goal = g,
                    averageStars = if (list.isEmpty()) null else list.map { it.rating }.average().toFloat(),
                    ratedCount = list.size,
                )
            },
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HabitsGoalsUiState(),
    )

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
