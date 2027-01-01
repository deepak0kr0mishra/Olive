package com.olive.diary.ui.reminders

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.olive.diary.data.local.entity.ProfileEntity
import com.olive.diary.data.local.entity.ReminderEntity
import com.olive.diary.data.repository.OliveRepository
import com.olive.diary.notifications.OliveReminderScheduler
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter

data class RemindersUiState(
    val upcoming: List<ReminderEntity> = emptyList(),
    val pastOrDisabled: List<ReminderEntity> = emptyList(),
    val linkedCalendarAccount: String? = null,
    val linkedCalendarName: String? = null,
)

/** ViewModel for creating, scheduling, toggling, editing, and deleting reminders with optional Google Calendar sync. */
@OptIn(ExperimentalCoroutinesApi::class)
class RemindersViewModel(
    private val repository: OliveRepository,
) : ViewModel() {

    private val profileIdFlow = repository.activeProfileId.filterNotNull()

    val canScheduleExactAlarms: Boolean
        get() = repository.reminderScheduler?.canScheduleExactAlarms() ?: true

    val uiState: StateFlow<RemindersUiState> = combine(
        profileIdFlow.flatMapLatest { repository.observeReminders(it) },
        profileIdFlow.flatMapLatest { repository.observeProfile(it) },
    ) { list, profile: ProfileEntity? ->
        val now = System.currentTimeMillis()
        val upcoming = list.filter { it.isEnabled && it.triggerAtMillis > now }
        val other = list.filter { !it.isEnabled || it.triggerAtMillis <= now }
            .sortedByDescending { it.triggerAtMillis }
        RemindersUiState(
            upcoming = upcoming,
            pastOrDisabled = other,
            linkedCalendarAccount = profile?.googleAccountName,
            linkedCalendarName = profile?.googleCalendarName,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = RemindersUiState(),
    )

    init {
        repository.triggerAutoCalendarSync()
    }

    fun syncToGoogleCalendarNow() {
        val profileId = repository.activeProfileId.value ?: return
        viewModelScope.launch {
            repository.syncProfileRemindersToGoogleCalendar(profileId)
        }
    }

    fun createReminder(title: String, note: String, date: LocalDate, hour: Int, minute: Int) {
        val profileId = repository.activeProfileId.value ?: return
        val dateIso = date.format(DateTimeFormatter.ISO_LOCAL_DATE)
        val triggerAt = OliveReminderScheduler.computeTriggerMillis(date, hour, minute)
        viewModelScope.launch {
            repository.createReminder(
                profileId = profileId,
                title = title,
                note = note,
                dateIso = dateIso,
                hour = hour,
                minute = minute,
                triggerAtMillis = triggerAt,
            )
        }
    }

    fun updateReminder(
        reminderId: Long,
        title: String,
        note: String,
        date: LocalDate,
        hour: Int,
        minute: Int,
        isEnabled: Boolean,
    ) {
        val profileId = repository.activeProfileId.value ?: return
        val dateIso = date.format(DateTimeFormatter.ISO_LOCAL_DATE)
        val triggerAt = OliveReminderScheduler.computeTriggerMillis(date, hour, minute)
        viewModelScope.launch {
            repository.updateReminder(
                profileId = profileId,
                reminderId = reminderId,
                title = title,
                note = note,
                dateIso = dateIso,
                hour = hour,
                minute = minute,
                triggerAtMillis = triggerAt,
                isEnabled = isEnabled,
            )
        }
    }

    fun toggleReminder(reminderId: Long, enabled: Boolean) {
        val profileId = repository.activeProfileId.value ?: return
        viewModelScope.launch {
            repository.toggleReminderEnabled(profileId, reminderId, enabled)
        }
    }

    fun deleteReminder(reminderId: Long) {
        val profileId = repository.activeProfileId.value ?: return
        viewModelScope.launch {
            repository.deleteReminder(profileId, reminderId)
        }
    }

    class Factory(private val repository: OliveRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return RemindersViewModel(repository) as T
        }
    }
}
