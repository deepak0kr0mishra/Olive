package com.olive.diary.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.olive.diary.data.local.entity.CustomPageEntity
import com.olive.diary.data.local.entity.DailyEntryEntity
import com.olive.diary.data.local.entity.ExpenseEntity
import com.olive.diary.data.local.entity.GoalEntity
import com.olive.diary.data.local.entity.HabitEntity
import com.olive.diary.data.local.entity.ProfileEntity
import com.olive.diary.data.local.entity.ReminderEntity
import com.olive.diary.data.model.PageDocument
import com.olive.diary.data.repository.OliveRepository
import com.olive.diary.ui.components.OliveDate2027
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

data class HomeTodaySnapshot(
    val hasWriting: Boolean = false,
    val wordCount: Int = 0,
    val dayRating: Int? = null,
    val habitsRated: Int = 0,
    val habitsTotal: Int = 0,
    val goalsRated: Int = 0,
    val goalsTotal: Int = 0,
    val expenseTotal: Double = 0.0,
    val expenseCount: Int = 0,
    val upcomingRemindersCount: Int = 0,
)

data class HomeUiState(
    val isReady: Boolean = false,
    val activeProfile: ProfileEntity? = null,
    val todayDate: LocalDate = LocalDate.now(),
    val selectedMonth: YearMonth = OliveDate2027.defaultMonth2027(),
    val nonEmptyDateIsos: Set<String> = emptySet(),
    val pinnedSlots: List<CustomPageEntity?> = listOf(null, null, null),
    val allCustomPages: List<CustomPageEntity> = emptyList(),
    val todaySnapshot: HomeTodaySnapshot = HomeTodaySnapshot(),
)

/** ViewModel driving the Olive Home dashboard, monthly 2027 calendar, live Today snapshot, and pinned slots. */
@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(
    private val repository: OliveRepository,
) : ViewModel() {

    private val _selectedMonth = MutableStateFlow(OliveDate2027.defaultMonth2027())
    private val _todayDate = MutableStateFlow(LocalDate.now())

    init {
        viewModelScope.launch {
            repository.ensureInitialized()
        }
    }

    private val activeProfileIdFlow = repository.activeProfileId.filterNotNull()

    private val activeProfileFlow = activeProfileIdFlow.flatMapLatest { profileId ->
        repository.observeProfile(profileId)
    }

    private val nonEmptyDatesFlow = combine(
        activeProfileIdFlow,
        _selectedMonth,
    ) { profileId, month -> profileId to month }
        .flatMapLatest { (profileId, month) ->
            repository.observeNonEmptyDatesForMonth(profileId, month)
        }

    private val pinnedSlotsFlow = activeProfileIdFlow.flatMapLatest { profileId ->
        repository.observePinnedSlots(profileId)
    }

    private val customPagesFlow = activeProfileIdFlow.flatMapLatest { profileId ->
        repository.observeCustomPages(profileId)
    }

    private val todaySnapshotFlow = combine(activeProfileIdFlow, _todayDate) { profileId, today ->
        profileId to OliveDate2027.formatIso(OliveDate2027.todayClampedTo2027(today))
    }.flatMapLatest { (profileId, todayIso) ->
        combine(
            repository.observeDailyEntries(profileId),
            repository.observeHabits(profileId),
            repository.observeHabitRatingsForDate(profileId, todayIso),
            repository.observeActiveGoalsForDate(profileId, todayIso),
            repository.observeGoalRatingsForDate(profileId, todayIso),
            repository.observeExpensesForDate(profileId, todayIso),
            repository.observeReminders(profileId),
        ) { values ->
            @Suppress("UNCHECKED_CAST")
            val entries = values[0] as List<DailyEntryEntity>
            @Suppress("UNCHECKED_CAST")
            val habits = values[1] as List<HabitEntity>
            @Suppress("UNCHECKED_CAST")
            val habitRatings = values[2] as Map<Long, Int>
            @Suppress("UNCHECKED_CAST")
            val goals = values[3] as List<GoalEntity>
            @Suppress("UNCHECKED_CAST")
            val goalRatings = values[4] as Map<Long, Int>
            @Suppress("UNCHECKED_CAST")
            val expenses = values[5] as List<ExpenseEntity>
            @Suppress("UNCHECKED_CAST")
            val reminders = values[6] as List<ReminderEntity>

            val todayEntry = entries.firstOrNull { it.dateIso == todayIso }
            val doc = todayEntry?.let { PageDocument.deserialize(it.content) }
            val nowMs = System.currentTimeMillis()
            HomeTodaySnapshot(
                hasWriting = doc?.hasMeaningfulContent() == true,
                wordCount = doc?.wordCount() ?: 0,
                dayRating = doc?.dayRating,
                habitsRated = habitRatings.size,
                habitsTotal = habits.size,
                goalsRated = goalRatings.size,
                goalsTotal = goals.size,
                expenseTotal = expenses.sumOf { it.amount },
                expenseCount = expenses.size,
                upcomingRemindersCount = reminders.count { it.isEnabled && it.triggerAtMillis > nowMs },
            )
        }
    }

    private val baseFlow = combine(
        activeProfileFlow,
        _selectedMonth,
        nonEmptyDatesFlow,
        pinnedSlotsFlow,
        customPagesFlow,
    ) { profile, month, nonEmptyDates, pinnedSlots, customPages ->
        HomeUiState(
            isReady = profile != null,
            activeProfile = profile,
            selectedMonth = month,
            nonEmptyDateIsos = nonEmptyDates,
            pinnedSlots = pinnedSlots,
            allCustomPages = customPages,
        )
    }

    val uiState: StateFlow<HomeUiState> = combine(
        baseFlow,
        _todayDate,
        todaySnapshotFlow,
    ) { base, today, snapshot ->
        base.copy(todayDate = today, todaySnapshot = snapshot)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState(),
    )

    fun refreshToday() {
        val now = LocalDate.now()
        if (_todayDate.value != now) {
            _todayDate.value = now
        }
        repository.triggerAutoCalendarSync()
    }

    fun selectMonth(yearMonth: YearMonth) {
        if (OliveDate2027.ALL_MONTHS.contains(yearMonth)) {
            _selectedMonth.value = yearMonth
        }
    }

    fun stepMonth(delta: Int) {
        _selectedMonth.value = OliveDate2027.stepMonth(_selectedMonth.value, delta)
    }

    fun pinPageToSlot(slotIndex: Int, customPageId: Long) {
        val profileId = uiState.value.activeProfile?.id ?: return
        viewModelScope.launch {
            repository.pinPageToSlot(profileId, slotIndex, customPageId)
        }
    }

    class Factory(private val repository: OliveRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return HomeViewModel(repository) as T
        }
    }
}
