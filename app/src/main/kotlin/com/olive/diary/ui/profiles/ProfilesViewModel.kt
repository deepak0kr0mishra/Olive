package com.olive.diary.ui.profiles

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.olive.diary.data.local.entity.ProfileEntity
import com.olive.diary.data.repository.OliveRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ProfilesUiState(
    val profiles: List<ProfileEntity> = emptyList(),
    val activeProfileId: Long? = null,
)

/** ViewModel for creating, renaming, deleting, and switching isolated diary profiles. */
class ProfilesViewModel(
    private val repository: OliveRepository,
) : ViewModel() {

    val uiState: StateFlow<ProfilesUiState> = combine(
        repository.observeProfiles(),
        repository.activeProfileId,
    ) { profiles, activeId ->
        ProfilesUiState(
            profiles = profiles,
            activeProfileId = activeId,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ProfilesUiState(),
    )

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
