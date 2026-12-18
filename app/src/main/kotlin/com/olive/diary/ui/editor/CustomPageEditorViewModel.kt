package com.olive.diary.ui.editor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.olive.diary.data.media.MediaStorage
import com.olive.diary.data.model.PageDocument
import com.olive.diary.data.repository.OliveRepository
import com.olive.diary.ui.components.SaveStatus
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class CustomPageEditorUiState(
    val isLoading: Boolean = true,
    val notFound: Boolean = false,
    val pageId: Long = 0L,
    val title: String = "",
    val document: PageDocument = PageDocument(),
    val saveStatus: SaveStatus = SaveStatus.IDLE,
)

/** ViewModel for editing a custom page with 500ms debounced auto-save and immediate lifecycle flush. */
class CustomPageEditorViewModel(
    private val repository: OliveRepository,
    private val pageId: Long,
) : ViewModel() {

    val mediaStorage: MediaStorage? = repository.mediaStorage

    private val _uiState = MutableStateFlow(CustomPageEditorUiState(pageId = pageId))
    val uiState: StateFlow<CustomPageEditorUiState> = _uiState.asStateFlow()

    private var lastPersistedRaw: String = ""
    private var debounceJob: Job? = null

    init {
        viewModelScope.launch {
            val page = repository.getCustomPage(pageId)
            if (page == null) {
                _uiState.update { it.copy(isLoading = false, notFound = true) }
            } else {
                val parsed = PageDocument.deserialize(page.content)
                lastPersistedRaw = PageDocument.serialize(parsed)
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        title = page.title,
                        document = parsed,
                        saveStatus = if (page.content.isNotEmpty()) SaveStatus.SAVED else SaveStatus.IDLE,
                    )
                }
            }
        }
    }

    fun onDocumentChange(newDocument: PageDocument) {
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

    fun renameTitle(newTitle: String) {
        val trimmed = newTitle.trim()
        if (trimmed.isEmpty()) return
        _uiState.update { it.copy(title = trimmed) }
        repository.appScope.launch {
            repository.renameCustomPage(pageId, trimmed)
        }
    }

    private fun scheduleDebouncedSave() {
        debounceJob?.cancel()
        debounceJob = viewModelScope.launch {
            delay(AUTO_SAVE_DEBOUNCE_MS)
            persistLatest()
        }
    }

    fun flushSave() {
        debounceJob?.cancel()
        if (_uiState.value.isLoading || _uiState.value.notFound) return
        val serialized = PageDocument.serialize(_uiState.value.document)
        if (serialized == lastPersistedRaw) return

        repository.appScope.launch {
            withContext(NonCancellable) {
                repository.saveCustomPageContent(pageId, serialized)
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
        val serialized = PageDocument.serialize(_uiState.value.document)
        if (serialized == lastPersistedRaw) {
            _uiState.update { it.copy(saveStatus = SaveStatus.SAVED) }
            return
        }
        withContext(NonCancellable) {
            repository.saveCustomPageContent(pageId, serialized)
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
        private val pageId: Long,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return CustomPageEditorViewModel(repository, pageId) as T
        }
    }

    companion object {
        private const val AUTO_SAVE_DEBOUNCE_MS = 500L
    }
}
