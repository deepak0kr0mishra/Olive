package com.olive.diary.ui.secret

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.olive.diary.data.media.MediaStorage
import com.olive.diary.data.model.PageDocument
import com.olive.diary.data.repository.OliveRepository
import com.olive.diary.data.repository.SecretPageSummary
import com.olive.diary.data.repository.SecretPatternUnlockResult
import com.olive.diary.data.security.PinHasher
import com.olive.diary.ui.components.SaveStatus
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class SecretGatePhase {
    LOADING,
    CREATE_PATTERN,
    CONFIRM_PATTERN,
    ENTER_PATTERN,
    UNLOCKED,
}

data class ActiveSecretEditorState(
    val pageId: Long,
    val title: String,
    val document: PageDocument = PageDocument(),
    val saveStatus: SaveStatus = SaveStatus.IDLE,
)

data class SecretUiState(
    val phase: SecretGatePhase = SecretGatePhase.LOADING,
    val profileId: Long? = null,
    val failedAttempts: Int = 0,
    val canResetAfterFailures: Boolean = false,
    val errorMessage: String? = null,
    val secretPages: List<SecretPageSummary> = emptyList(),
    val activeEditor: ActiveSecretEditorState? = null,
)

/**
 * ViewModel managing hidden Secret Pages offline: 4-dot 3x3 pattern setup/unlock,
 * 9-failed-attempts destructive pattern reset, unlimited encrypted pages, and auto-lock.
 */
class SecretViewModel(
    private val repository: OliveRepository,
) : ViewModel() {

    val mediaStorage: MediaStorage? = repository.mediaStorage

    private val _uiState = MutableStateFlow(SecretUiState())
    val uiState: StateFlow<SecretUiState> = _uiState.asStateFlow()

    private var activeProfileId: Long? = null
    private var pendingCreatePattern: List<Int> = emptyList()
    private var lastPersistedRaw: String = ""
    private var debounceJob: Job? = null
    private var pagesCollectJob: Job? = null

    init {
        viewModelScope.launch {
            val profileId = repository.ensureInitialized()
            activeProfileId = profileId
            val hasPattern = repository.observeHasSecretPattern(profileId).first()
            val attempts = repository.getSecretFailedAttempts(profileId)
            _uiState.update {
                it.copy(
                    profileId = profileId,
                    failedAttempts = attempts,
                    canResetAfterFailures = attempts >= RESET_THRESHOLD_ATTEMPTS,
                    phase = if (hasPattern) SecretGatePhase.ENTER_PATTERN else SecretGatePhase.CREATE_PATTERN,
                )
            }
        }
    }

    fun onPatternIncomplete() {
        _uiState.update { it.copy(errorMessage = "Connect 4 dots.") }
    }

    fun onPatternDrawn(dots: List<Int>) {
        if (!PinHasher.isValidPattern(dots)) {
            onPatternIncomplete()
            return
        }
        val state = _uiState.value
        when (state.phase) {
            SecretGatePhase.CREATE_PATTERN -> {
                pendingCreatePattern = dots
                _uiState.update {
                    it.copy(
                        phase = SecretGatePhase.CONFIRM_PATTERN,
                        errorMessage = null,
                    )
                }
            }
            SecretGatePhase.CONFIRM_PATTERN -> {
                if (dots != pendingCreatePattern) {
                    pendingCreatePattern = emptyList()
                    _uiState.update {
                        it.copy(
                            phase = SecretGatePhase.CREATE_PATTERN,
                            errorMessage = "Patterns did not match. Draw 4 dots again.",
                        )
                    }
                    return
                }
                val profileId = activeProfileId ?: return
                viewModelScope.launch {
                    repository.setupSecretPattern(profileId, dots)
                    repository.resetSecretFailedAttempts(profileId)
                    pendingCreatePattern = emptyList()
                    enterUnlockedState(profileId)
                }
            }
            SecretGatePhase.ENTER_PATTERN -> {
                val profileId = activeProfileId ?: return
                viewModelScope.launch {
                    when (repository.unlockSecretPagesWithPattern(profileId, dots)) {
                        SecretPatternUnlockResult.Unlocked -> {
                            repository.resetSecretFailedAttempts(profileId)
                            enterUnlockedState(profileId)
                        }
                        SecretPatternUnlockResult.WrongPattern -> {
                            val nextAttempts = repository.recordFailedSecretAttempt(profileId)
                            val unlockedReset = nextAttempts >= RESET_THRESHOLD_ATTEMPTS
                            _uiState.update {
                                it.copy(
                                    failedAttempts = nextAttempts,
                                    canResetAfterFailures = unlockedReset,
                                    errorMessage = if (unlockedReset) {
                                        "Incorrect pattern ($nextAttempts failed tries). Reset option unlocked below."
                                    } else {
                                        "Incorrect pattern ($nextAttempts/$RESET_THRESHOLD_ATTEMPTS)."
                                    },
                                )
                            }
                        }
                        SecretPatternUnlockResult.NoPatternSet -> {
                            _uiState.update {
                                it.copy(
                                    phase = SecretGatePhase.CREATE_PATTERN,
                                    failedAttempts = 0,
                                    canResetAfterFailures = false,
                                    errorMessage = null,
                                )
                            }
                        }
                    }
                }
            }
            else -> Unit
        }
    }

    /** Erases all secret pages and encrypted media for this profile after >= 9 failed tries. */
    fun eraseAllAndResetPattern() {
        val profileId = activeProfileId ?: return
        if (_uiState.value.failedAttempts < RESET_THRESHOLD_ATTEMPTS) return
        viewModelScope.launch {
            repository.eraseAllSecretDataAndResetPattern(profileId)
            pendingCreatePattern = emptyList()
            _uiState.update {
                SecretUiState(
                    profileId = profileId,
                    phase = SecretGatePhase.CREATE_PATTERN,
                    failedAttempts = 0,
                    canResetAfterFailures = false,
                    errorMessage = null,
                )
            }
        }
    }

    private fun enterUnlockedState(profileId: Long) {
        pagesCollectJob?.cancel()
        _uiState.update {
            it.copy(
                phase = SecretGatePhase.UNLOCKED,
                failedAttempts = 0,
                canResetAfterFailures = false,
                errorMessage = null,
                activeEditor = null,
            )
        }
        pagesCollectJob = viewModelScope.launch {
            repository.observeSecretPages(profileId).collect { list ->
                _uiState.update { it.copy(secretPages = list) }
            }
        }
    }

    fun createSecretPage(title: String) {
        val profileId = activeProfileId ?: return
        viewModelScope.launch {
            val id = repository.createSecretPage(profileId, title)
            openSecretPage(id)
        }
    }

    fun openSecretPage(pageId: Long) {
        val profileId = activeProfileId ?: return
        viewModelScope.launch {
            val page = repository.getSecretPage(profileId, pageId) ?: return@launch
            val doc = PageDocument.deserialize(page.content)
            lastPersistedRaw = PageDocument.serialize(doc)
            _uiState.update {
                it.copy(
                    activeEditor = ActiveSecretEditorState(
                        pageId = page.id,
                        title = page.title,
                        document = doc,
                        saveStatus = if (page.content.isNotEmpty()) SaveStatus.SAVED else SaveStatus.IDLE,
                    ),
                )
            }
        }
    }

    fun renameSecretPage(pageId: Long, newTitle: String) {
        val profileId = activeProfileId ?: return
        val clean = newTitle.trim()
        if (clean.isEmpty()) return
        _uiState.update { state ->
            val ed = state.activeEditor
            if (ed != null && ed.pageId == pageId) {
                state.copy(activeEditor = ed.copy(title = clean))
            } else {
                state
            }
        }
        repository.appScope.launch {
            repository.renameSecretPage(profileId, pageId, clean)
        }
    }

    fun deleteSecretPage(pageId: Long) {
        viewModelScope.launch {
            repository.deleteSecretPage(pageId)
        }
    }

    fun onEditorDocumentChange(newDocument: PageDocument) {
        val editor = _uiState.value.activeEditor ?: return
        val nextSerialized = PageDocument.serialize(newDocument)
        _uiState.update {
            it.copy(
                activeEditor = editor.copy(
                    document = newDocument,
                    saveStatus = if (nextSerialized != lastPersistedRaw) SaveStatus.SAVING else editor.saveStatus,
                ),
            )
        }
        if (nextSerialized != lastPersistedRaw) {
            scheduleDebouncedSave(editor.pageId)
        }
    }

    fun closeEditor() {
        flushEditorSave()
        lastPersistedRaw = ""
        _uiState.update { it.copy(activeEditor = null) }
    }

    private fun scheduleDebouncedSave(pageId: Long) {
        debounceJob?.cancel()
        debounceJob = viewModelScope.launch {
            delay(AUTO_SAVE_DEBOUNCE_MS)
            persistEditor(pageId)
        }
    }

    private suspend fun persistEditor(pageId: Long) {
        val profileId = activeProfileId ?: return
        val editor = _uiState.value.activeEditor ?: return
        if (editor.pageId != pageId) return
        val serialized = PageDocument.serialize(editor.document)
        if (serialized == lastPersistedRaw) {
            _uiState.update { state ->
                val cur = state.activeEditor
                if (cur != null && cur.pageId == pageId) {
                    state.copy(activeEditor = cur.copy(saveStatus = SaveStatus.SAVED))
                } else {
                    state
                }
            }
            return
        }
        withContext(NonCancellable) {
            repository.saveSecretPageContent(profileId, pageId, serialized)
            lastPersistedRaw = serialized
            _uiState.update { state ->
                val cur = state.activeEditor
                if (cur != null && cur.pageId == pageId && PageDocument.serialize(cur.document) == serialized) {
                    state.copy(activeEditor = cur.copy(saveStatus = SaveStatus.SAVED))
                } else {
                    state
                }
            }
        }
    }

    fun flushEditorSave() {
        debounceJob?.cancel()
        val profileId = activeProfileId ?: return
        val editor = _uiState.value.activeEditor ?: return
        val serialized = PageDocument.serialize(editor.document)
        if (serialized == lastPersistedRaw) return

        repository.appScope.launch {
            withContext(NonCancellable) {
                repository.saveSecretPageContent(profileId, editor.pageId, serialized)
                lastPersistedRaw = serialized
            }
        }
    }

    /** Flushes edits encrypted to SQLite and locks immediately, scrubbing decrypted data from memory. */
    fun flushAndLock() {
        flushEditorSave()
        pagesCollectJob?.cancel()
        pendingCreatePattern = emptyList()
        lastPersistedRaw = ""

        val state = _uiState.value
        val currentPhase = state.phase
        if (currentPhase == SecretGatePhase.UNLOCKED || currentPhase == SecretGatePhase.CONFIRM_PATTERN) {
            val attempts = activeProfileId?.let { repository.getSecretFailedAttempts(it) } ?: 0
            _uiState.update {
                SecretUiState(
                    profileId = activeProfileId,
                    failedAttempts = attempts,
                    canResetAfterFailures = attempts >= RESET_THRESHOLD_ATTEMPTS,
                    phase = if (currentPhase == SecretGatePhase.CONFIRM_PATTERN) {
                        SecretGatePhase.CREATE_PATTERN
                    } else {
                        SecretGatePhase.ENTER_PATTERN
                    },
                )
            }
        }
    }

    override fun onCleared() {
        flushAndLock()
        super.onCleared()
    }

    class Factory(private val repository: OliveRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SecretViewModel(repository) as T
        }
    }

    companion object {
        private const val AUTO_SAVE_DEBOUNCE_MS = 500L
        const val RESET_THRESHOLD_ATTEMPTS = 9
    }
}
