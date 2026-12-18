package com.olive.diary.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.olive.diary.data.local.entity.CustomPageEntity
import com.olive.diary.data.local.entity.ProfileEntity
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

data class HomeUiState(
    val isReady: Boolean = false,
    val activeProfile: ProfileEntity? = null,
    val todayDate: LocalDate = LocalDate.now(),
    val selectedMonth: YearMonth = OliveDate2027.defaultMonth2027(),
    val nonEmptyDateIsos: Set<String> = emptySet(),
    val pinnedSlots: List<CustomPageEntity?> = listOf(null, null, null),
    val allCustomPages: List<CustomPageEntity> = emptyList(),
)

/** ViewModel driving the single-screen Olive home calendar (Dec 2026 – Jan 2028), Today action, and 3 pinned slots. */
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
    ) { base, today ->
        base.copy(todayDate = today)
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
