package com.olive.diary.ui.editor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.olive.diary.data.calendar.CalendarEventItem
import com.olive.diary.data.calendar.GoogleCalendarSyncManager
import com.olive.diary.data.local.entity.ExpenseEntity
import com.olive.diary.data.local.entity.ProfileEntity
import com.olive.diary.data.media.MediaStorage
import com.olive.diary.data.model.PageDocument
import com.olive.diary.data.model.PaperStyle
import com.olive.diary.data.repository.OliveRepository
import com.olive.diary.ui.components.OliveDate2027
import com.olive.diary.ui.components.SaveStatus
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class DailyHabitItem(
    val habitId: Long,
    val title: String,
    val rating: Int,
)

data class DailyGoalItem(
    val goalId: Long,
    val title: String,
    val startDateIso: String,
    val endDateIso: String,
    val rating: Int,
)

data class DailyEditorUiState(
    val isLoading: Boolean = true,
    val dateIso: String = "",
    val formattedDate: String = "",
    val document: PageDocument = PageDocument(paperStyle = PaperStyle.RULED),
    val habits: List<DailyHabitItem> = emptyList(),
    val activeGoals: List<DailyGoalItem> = emptyList(),
    val expenses: List<ExpenseEntity> = emptyList(),
    val dailyExpenseTotal: Double = 0.0,
    val linkedCalendarAccount: String? = null,
    val linkedCalendarName: String? = null,
    val calendarEvents: List<CalendarEventItem> = emptyList(),
    val hasCalendarPermission: Boolean = false,
    val saveStatus: SaveStatus = SaveStatus.IDLE,
)

/** ViewModel for a single daily diary page with ruled default, rating/title, lock, trackers, expenses, and auto-save. */
@OptIn(ExperimentalCoroutinesApi::class)
class DailyEditorViewModel(
    private val repository: OliveRepository,
    dateIsoRaw: String,
) : ViewModel() {

    private val date = OliveDate2027.parse2027Date(dateIsoRaw)
    private val dateIso = OliveDate2027.formatIso(date)

    val mediaStorage: MediaStorage? = repository.mediaStorage
    val googleCalendarSyncManager: GoogleCalendarSyncManager? = repository.googleCalendarSyncManager

    private val _calendarEvents = MutableStateFlow<List<CalendarEventItem>>(emptyList())
    private var hasLoadedInitialCalendar = false

    private val _uiState = MutableStateFlow(
        DailyEditorUiState(
            dateIso = dateIso,
            formattedDate = OliveDate2027.formatEditorTitle(date),
        ),
    )
    val uiState: StateFlow<DailyEditorUiState> = _uiState.asStateFlow()

    private var activeProfileId: Long? = null
    private var lastPersistedRaw: String = ""
    private var debounceJob: Job? = null

    init {
        viewModelScope.launch {
            googleCalendarSyncManager?.observeCalendarChanges()?.collect {
                refreshGoogleCalendarEvents()
            }
        }
        viewModelScope.launch {
            repository.ensureInitialized()
            repository.activeProfileId
                .filterNotNull()
                .distinctUntilChanged()
                .flatMapLatest { profileId ->
                    flushSave()
                    activeProfileId = profileId
                    val docFlow = flow {
                        val existingRaw = repository.getDailyEntryContent(profileId, dateIso)
                        val parsed = if (existingRaw.isEmpty()) {
                            PageDocument(paperStyle = PaperStyle.RULED)
                        } else {
                            PageDocument.deserialize(existingRaw)
                        }
                        lastPersistedRaw = PageDocument.serialize(parsed)
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                document = parsed,
                                saveStatus = if (existingRaw.isNotEmpty()) SaveStatus.SAVED else SaveStatus.IDLE,
                            )
                        }
                        emit(Unit)
                    }
                    combine(
                        docFlow,
                        repository.observeHabits(profileId),
                        repository.observeHabitRatingsForDate(profileId, dateIso),
                        repository.observeActiveGoalsForDate(profileId, dateIso),
                        repository.observeGoalRatingsForDate(profileId, dateIso),
                        repository.observeExpensesForDate(profileId, dateIso),
                        repository.observeProfile(profileId),
                        _calendarEvents,
                    ) { values ->
                        @Suppress("UNCHECKED_CAST")
                        val habits = values[1] as List<com.olive.diary.data.local.entity.HabitEntity>
                        @Suppress("UNCHECKED_CAST")
                        val hRatings = values[2] as Map<Long, Int>
                        @Suppress("UNCHECKED_CAST")
                        val goals = values[3] as List<com.olive.diary.data.local.entity.GoalEntity>
                        @Suppress("UNCHECKED_CAST")
                        val gRatings = values[4] as Map<Long, Int>
                        @Suppress("UNCHECKED_CAST")
                        val expenses = values[5] as List<ExpenseEntity>
                        val profile = values[6] as ProfileEntity?
                        @Suppress("UNCHECKED_CAST")
                        val calEvents = values[7] as List<CalendarEventItem>

                        val habitItems = habits.map { h ->
                            DailyHabitItem(
                                habitId = h.id,
                                title = h.title,
                                rating = hRatings[h.id] ?: 0,
                            )
                        }
                        val goalItems = goals.map { g ->
                            DailyGoalItem(
                                goalId = g.id,
                                title = g.title,
                                startDateIso = g.startDateIso,
                                endDateIso = g.endDateIso,
                                rating = gRatings[g.id] ?: 0,
                            )
                        }
                        Triple(
                            Triple(habitItems, goalItems, expenses),
                            profile,
                            calEvents,
                        )
                    }
                }.collect { (trackerData, profile, calEvents) ->
                    val (habitItems, goalItems, expenses) = trackerData
                    _uiState.update {
                        it.copy(
                            habits = habitItems,
                            activeGoals = goalItems,
                            expenses = expenses,
                            dailyExpenseTotal = expenses.sumOf { e -> e.amount },
                            linkedCalendarAccount = profile?.googleAccountName,
                            linkedCalendarName = profile?.googleCalendarName,
                            hasCalendarPermission = repository.hasCalendarPermissions(),
                            calendarEvents = calEvents,
                        )
                    }
                    val profileId = profile?.id
                    if (profileId != null && profile.googleCalendarId != null && repository.hasCalendarPermissions() && !hasLoadedInitialCalendar) {
                        hasLoadedInitialCalendar = true
                        refreshGoogleCalendarEvents()
                    }
                }
        }
    }

    fun refreshGoogleCalendarEvents() {
        val profileId = activeProfileId ?: return
        viewModelScope.launch {
            val events = repository.loadGoogleEventsForDate(profileId, dateIso)
            _calendarEvents.value = events
            _uiState.update { it.copy(hasCalendarPermission = repository.hasCalendarPermissions()) }
        }
    }

    fun requestBackgroundCalendarSync() {
        val profileId = activeProfileId ?: return
        repository.triggerAutoCalendarSync(profileId)
    }

    fun onDocumentChange(newDocument: PageDocument) {
        if (_uiState.value.document.isLocked) return
        val nextSerialized = PageDocument.serialize(newDocument)
        _uiState.update {
            it.copy(
                document = newDocument,
                saveStatus = if (nextSerialized != lastPersistedRaw) SaveStatus.SAVING else it.saveStatus,
            )
        }
        if (nextSerialized != lastPersistedRaw) {
            scheduleDebouncedSave()
        }
    }

    fun setDayRating(rating: Int?) {
        val current = _uiState.value.document
        if (current.isLocked) return
        onDocumentChange(current.copy(dayRating = rating?.coerceIn(1, 5)))
    }

    fun rateHabit(habitId: Long, rating: Int?) {
        if (_uiState.value.document.isLocked) return
        val profileId = activeProfileId ?: return
        viewModelScope.launch {
            repository.setHabitRating(profileId, habitId, dateIso, rating)
        }
    }

    fun rateGoal(goalId: Long, rating: Int?) {
        if (_uiState.value.document.isLocked) return
        val profileId = activeProfileId ?: return
        viewModelScope.launch {
            repository.setGoalRating(profileId, goalId, dateIso, rating)
        }
    }

    fun addExpense(item: String, amount: Double, note: String) {
        if (_uiState.value.document.isLocked) return
        val profileId = activeProfileId ?: return
        if (item.trim().isEmpty() || amount <= 0.0) return
        viewModelScope.launch {
            repository.addExpense(profileId, dateIso, item, amount, note)
        }
    }

    fun updateExpense(expenseId: Long, item: String, amount: Double, note: String) {
        if (_uiState.value.document.isLocked) return
        val profileId = activeProfileId ?: return
        if (item.trim().isEmpty() || amount <= 0.0) return
        viewModelScope.launch {
            repository.updateExpense(profileId, expenseId, item, amount, note)
        }
    }

    fun deleteExpense(expenseId: Long) {
        if (_uiState.value.document.isLocked) return
        val profileId = activeProfileId ?: return
        viewModelScope.launch {
            repository.deleteExpense(profileId, expenseId)
        }
    }

    /** Permanently locks this 2027 daily page as read-only and saves immediately. */
    fun lockPagePermanently() {
        val current = _uiState.value.document
        if (current.isLocked) return
        val lockedDoc = current.copy(isLocked = true)
        _uiState.update {
            it.copy(
                document = lockedDoc,
                saveStatus = SaveStatus.SAVING,
            )
        }
        flushSave()
    }

    private fun scheduleDebouncedSave() {
        debounceJob?.cancel()
        debounceJob = viewModelScope.launch {
            delay(AUTO_SAVE_DEBOUNCE_MS)
            persistLatest()
        }
    }

    /** Immediately writes any unsaved edits on the application scope so navigation never drops content. */
    fun flushSave() {
        debounceJob?.cancel()
        val profileId = activeProfileId ?: return
        val currentDoc = _uiState.value.document
        val serialized = PageDocument.serialize(currentDoc)
        if (serialized == lastPersistedRaw) return

        repository.appScope.launch {
            withContext(NonCancellable) {
                repository.saveDailyEntry(profileId, dateIso, serialized)
                lastPersistedRaw = serialized
                _uiState.update { state ->
                    if (PageDocument.serialize(state.document) == serialized) {
                        state.copy(saveStatus = SaveStatus.SAVED)
                    } else {
                        state
                    }
                }
            }
        }
    }

    private suspend fun persistLatest() {
        val profileId = activeProfileId ?: return
        val docToSave = _uiState.value.document
        val serialized = PageDocument.serialize(docToSave)
        if (serialized == lastPersistedRaw) {
            _uiState.update { it.copy(saveStatus = SaveStatus.SAVED) }
            return
        }
        withContext(NonCancellable) {
            repository.saveDailyEntry(profileId, dateIso, serialized)
            lastPersistedRaw = serialized
            _uiState.update { state ->
                if (PageDocument.serialize(state.document) == serialized) {
                    state.copy(saveStatus = SaveStatus.SAVED)
                } else {
                    state
                }
            }
        }
    }

    override fun onCleared() {
        flushSave()
        super.onCleared()
    }

    class Factory(
        private val repository: OliveRepository,
        private val dateIso: String,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return DailyEditorViewModel(repository, dateIso) as T
        }
    }

    companion object {
        private const val AUTO_SAVE_DEBOUNCE_MS = 500L
    }
}
