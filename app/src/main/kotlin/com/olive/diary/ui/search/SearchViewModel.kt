package com.olive.diary.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.olive.diary.data.local.entity.CustomPageEntity
import com.olive.diary.data.local.entity.DailyEntryEntity
import com.olive.diary.data.local.entity.ExpenseEntity
import com.olive.diary.data.local.entity.GoalEntity
import com.olive.diary.data.local.entity.HabitEntity
import com.olive.diary.data.local.entity.ReminderEntity
import com.olive.diary.data.repository.OliveRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn

data class SearchUiState(
    val query: String = "",
    val scope: SearchScope = SearchScope.ALL,
    val tags: List<String> = emptyList(),
    val results: List<SearchHit> = emptyList(),
)

/** Reactive ViewModel performing offline full-text search across the active profile. */
@OptIn(ExperimentalCoroutinesApi::class)
class SearchViewModel(
    private val repository: OliveRepository,
) : ViewModel() {

    private val profileIdFlow = repository.activeProfileId.filterNotNull()
    private val _query = MutableStateFlow("")
    private val _scope = MutableStateFlow(SearchScope.ALL)

    private val dataFlow = combine(
        profileIdFlow.flatMapLatest { repository.observeDailyEntries(it) },
        profileIdFlow.flatMapLatest { repository.observeCustomPages(it) },
        profileIdFlow.flatMapLatest { repository.observeAllExpenses(it) },
        profileIdFlow.flatMapLatest { repository.observeHabits(it) },
        profileIdFlow.flatMapLatest { repository.observeGoals(it) },
        profileIdFlow.flatMapLatest { repository.observeReminders(it) },
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        SearchCorpus(
            dailyEntries = values[0] as List<DailyEntryEntity>,
            customPages = values[1] as List<CustomPageEntity>,
            expenses = values[2] as List<ExpenseEntity>,
            habits = values[3] as List<HabitEntity>,
            goals = values[4] as List<GoalEntity>,
            reminders = values[5] as List<ReminderEntity>,
        )
    }

    val uiState: StateFlow<SearchUiState> = combine(
        _query,
        _scope,
        dataFlow,
    ) { query, scope, corpus ->
        SearchUiState(
            query = query,
            scope = scope,
            tags = OliveSearchEngine.extractTags(corpus.dailyEntries, corpus.customPages),
            results = OliveSearchEngine.search(
                queryRaw = query,
                scope = scope,
                dailyEntries = corpus.dailyEntries,
                customPages = corpus.customPages,
                expenses = corpus.expenses,
                habits = corpus.habits,
                goals = corpus.goals,
                reminders = corpus.reminders,
            ),
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SearchUiState(),
    )

    fun setQuery(value: String) {
        _query.value = value
    }

    fun setScope(scope: SearchScope) {
        _scope.value = scope
    }

    private data class SearchCorpus(
        val dailyEntries: List<DailyEntryEntity>,
        val customPages: List<CustomPageEntity>,
        val expenses: List<ExpenseEntity>,
        val habits: List<HabitEntity>,
        val goals: List<GoalEntity>,
        val reminders: List<ReminderEntity>,
    )

    class Factory(private val repository: OliveRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SearchViewModel(repository) as T
        }
    }
}
