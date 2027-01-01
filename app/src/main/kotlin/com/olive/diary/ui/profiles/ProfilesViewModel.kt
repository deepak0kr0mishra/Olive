package com.olive.diary.ui.profiles

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.olive.diary.data.calendar.DeviceCalendar
import com.olive.diary.data.local.entity.ProfileEntity
import com.olive.diary.data.repository.OliveRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ProfilesUiState(
    val profiles: List<ProfileEntity> = emptyList(),
    val activeProfileId: Long? = null,
    val linkingProfile: ProfileEntity? = null,
    val deviceCalendars: List<DeviceCalendar> = emptyList(),
    val isLoadingCalendars: Boolean = false,
    val linkMessage: String? = null,
)

/** ViewModel for creating, renaming, deleting, switching, and calendar-linking isolated diary profiles. */
class ProfilesViewModel(
    private val repository: OliveRepository,
) : ViewModel() {

    private val _linkingState = MutableStateFlow<Triple<ProfileEntity?, Boolean, List<DeviceCalendar>>>(
        Triple(null, false, emptyList()),
    )
    private val _linkMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<ProfilesUiState> = combine(
        repository.observeProfiles(),
        repository.activeProfileId,
        _linkingState,
        _linkMessage,
    ) { profiles, activeId, linkState, msg ->
        ProfilesUiState(
            profiles = profiles,
            activeProfileId = activeId,
            linkingProfile = linkState.first,
            isLoadingCalendars = linkState.second,
            deviceCalendars = linkState.third,
            linkMessage = msg,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ProfilesUiState(),
    )

    fun hasCalendarPermissions(): Boolean = repository.hasCalendarPermissions()

    fun openCalendarPickerForProfile(profile: ProfileEntity) {
        viewModelScope.launch {
            _linkingState.value = Triple(profile, true, emptyList())
            val calendars = repository.listDeviceCalendars()
            _linkingState.value = Triple(profile, false, calendars)
        }
    }

    fun dismissCalendarPicker() {
        _linkingState.value = Triple(null, false, emptyList())
    }

    fun linkCalendarToProfile(profileId: Long, calendar: DeviceCalendar) {
        val profileName = uiState.value.profiles.firstOrNull { it.id == profileId }?.name ?: "Profile"
        _linkingState.value = Triple(null, false, emptyList())
        viewModelScope.launch {
            val count = repository.linkGoogleCalendar(profileId, calendar)
            _linkMessage.value = if (count > 0) {
                "Connected \"$profileName\" to ${calendar.displayName} (${calendar.accountName}) · $count reminder(s) synced."
            } else {
                "Connected \"$profileName\" to ${calendar.displayName} (${calendar.accountName}). All existing data kept."
            }
        }
    }

    fun disconnectCalendar(profileId: Long) {
        viewModelScope.launch {
            repository.unlinkGoogleCalendar(profileId)
            _linkMessage.value = "Disconnected Google Calendar. All local profile data remains intact."
        }
    }

    fun clearLinkMessage() {
        _linkMessage.value = null
    }

    fun switchProfile(profileId: Long) {
        repository.switchProfile(profileId)
    }

    fun createProfile(name: String) {
        viewModelScope.launch {
            repository.createProfile(name)
        }
    }

    fun renameProfile(profileId: Long, newName: String) {
        viewModelScope.launch {
            repository.renameProfile(profileId, newName)
        }
    }

    fun deleteProfile(profileId: Long) {
        viewModelScope.launch {
            repository.deleteProfile(profileId)
        }
    }

    class Factory(private val repository: OliveRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ProfilesViewModel(repository) as T
        }
    }
}
