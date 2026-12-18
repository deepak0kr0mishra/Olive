package com.olive.diary.ui.statistics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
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
    ) { entries, habits, habitRatings, goals, goalRatings ->
        StatisticsCalculator.compute(
            dailyEntries = entries,
            habits = habits,
            habitRatings = habitRatings,
            goals = goals,
            goalRatings = goalRatings,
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
