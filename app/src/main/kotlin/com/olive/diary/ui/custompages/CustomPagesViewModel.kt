package com.olive.diary.ui.custompages

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.olive.diary.data.local.entity.CustomPageEntity
import com.olive.diary.data.repository.OliveRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CustomPageListItem(
    val page: CustomPageEntity,
    val pinnedSlotIndex: Int?,
)

data class CustomPagesUiState(
    val pages: List<CustomPageListItem> = emptyList(),
)

/** ViewModel for listing, creating, renaming, deleting, and pinning custom pages. */
@OptIn(ExperimentalCoroutinesApi::class)
class CustomPagesViewModel(
    private val repository: OliveRepository,
) : ViewModel() {

    private val activeProfileIdFlow = repository.activeProfileId.filterNotNull()

    private val customPagesFlow = activeProfileIdFlow.flatMapLatest { profileId ->
        repository.observeCustomPages(profileId)
    }

    private val pinnedSlotsFlow = activeProfileIdFlow.flatMapLatest { profileId ->
        repository.observePinnedSlots(profileId)
    }

    val uiState: StateFlow<CustomPagesUiState> = combine(
        customPagesFlow,
        pinnedSlotsFlow,
    ) { pages, slots ->
        val pageIdToSlot = mutableMapOf<Long, Int>()
        slots.forEachIndexed { index, pinnedPage ->
            if (pinnedPage != null) {
                pageIdToSlot[pinnedPage.id] = index
            }
        }
        CustomPagesUiState(
            pages = pages.map { page ->
                CustomPageListItem(
                    page = page,
                    pinnedSlotIndex = pageIdToSlot[page.id],
                )
            },
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CustomPagesUiState(),
    )

    fun createPage(title: String, onCreated: (Long) -> Unit) {
        val profileId = repository.activeProfileId.value ?: return
        viewModelScope.launch {
            val newId = repository.createCustomPage(profileId, title)
            onCreated(newId)
        }
    }

    fun renamePage(pageId: Long, newTitle: String) {
        viewModelScope.launch {
            repository.renameCustomPage(pageId, newTitle)
        }
    }

    fun deletePage(pageId: Long) {
        viewModelScope.launch {
            repository.deleteCustomPage(pageId)
        }
    }

    fun pinToSlot(pageId: Long, slotIndex: Int) {
        val profileId = repository.activeProfileId.value ?: return
        viewModelScope.launch {
            repository.pinPageToSlot(profileId, slotIndex, pageId)
        }
    }

    class Factory(private val repository: OliveRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return CustomPagesViewModel(repository) as T
        }
    }
}
