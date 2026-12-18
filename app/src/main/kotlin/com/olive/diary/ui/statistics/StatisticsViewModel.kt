package com.olive.diary.ui.statistics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.olive.diary.data.local.entity.DailyEntryEntity
import com.olive.diary.data.local.entity.ExpenseEntity
import com.olive.diary.data.local.entity.GoalEntity
import com.olive.diary.data.local.entity.GoalRatingEntity
import com.olive.diary.data.local.entity.HabitEntity
import com.olive.diary.data.local.entity.HabitRatingEntity
import com.olive.diary.data.repository.OliveRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn

/** Reactive ViewModel providing full 2027 writing, rating, habit, and goal statistics. */
@OptIn(ExperimentalCoroutinesApi::class)
class StatisticsViewModel(
    private val repository: OliveRepository,
) : ViewModel() {

    private val profileIdFlow = repository.activeProfileId.filterNotNull()

    val uiState: StateFlow<StatisticsSummary> = combine(
        profileIdFlow.flatMapLatest { repository.observeDailyEntries(it) },
        profileIdFlow.flatMapLatest { repository.observeHabits(it) },
        profileIdFlow.flatMapLatest { repository.observeAllHabitRatings(it) },
        profileIdFlow.flatMapLatest { repository.observeGoals(it) },
        profileIdFlow.flatMapLatest { repository.observeAllGoalRatings(it) },
        profileIdFlow.flatMapLatest { repository.observeAllExpenses(it) },
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val entries = values[0] as List<DailyEntryEntity>
        @Suppress("UNCHECKED_CAST")
        val habits = values[1] as List<HabitEntity>
        @Suppress("UNCHECKED_CAST")
        val habitRatings = values[2] as List<HabitRatingEntity>
        @Suppress("UNCHECKED_CAST")
        val goals = values[3] as List<GoalEntity>
        @Suppress("UNCHECKED_CAST")
        val goalRatings = values[4] as List<GoalRatingEntity>
        @Suppress("UNCHECKED_CAST")
        val expenses = values[5] as List<ExpenseEntity>
        StatisticsCalculator.compute(
            dailyEntries = entries,
            habits = habits,
            habitRatings = habitRatings,
            goals = goals,
            goalRatings = goalRatings,
            expenses = expenses,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = StatisticsSummary(),
    )

    class Factory(private val repository: OliveRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return StatisticsViewModel(repository) as T
        }
    }
}
