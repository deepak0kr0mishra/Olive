package com.olive.diary.ui.settings

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.olive.diary.data.backup.BackupParseResult
import com.olive.diary.data.backup.BackupPreview
import com.olive.diary.data.preferences.ThemeMode
import com.olive.diary.data.repository.OliveRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface ImportDialogState {
    data object None : ImportDialogState
    data class NeedsPassphrase(val rawContent: String, val error: String? = null) : ImportDialogState
    data class ConfirmRestore(val preview: BackupPreview) : ImportDialogState
}

data class SettingsUiState(
    val themeMode: ThemeMode = ThemeMode.OLIVE_PAPER,
    val autoBackupTreeUri: String? = null,
    val autoMirrorDownloads: Boolean = true,
    val lastAutoBackupMs: Long = 0L,
    val statusMessage: String? = null,
    val isErrorStatus: Boolean = false,
    val importDialog: ImportDialogState = ImportDialogState.None,
)

/** ViewModel for theme switching, persistent auto-backup, and SAF-based export/import. */
class SettingsViewModel(
    private val repository: OliveRepository,
) : ViewModel() {

    private val _status = MutableStateFlow<Pair<String?, Boolean>>(null to false)
    private val _importDialog = MutableStateFlow<ImportDialogState>(ImportDialogState.None)

    val uiState: StateFlow<SettingsUiState> = combine(
        repository.themeMode,
        repository.autoBackupTreeUri,
        repository.autoMirrorDownloads,
        repository.lastAutoBackupMs,
        _status,
        _importDialog,
    ) { values ->
        val themeMode = values[0] as ThemeMode
        val treeUri = values[1] as String?
        val mirrorDownloads = values[2] as Boolean
        val lastBackupMs = values[3] as Long
        @Suppress("UNCHECKED_CAST")
        val statusPair = values[4] as Pair<String?, Boolean>
        val importDialog = values[5] as ImportDialogState
        SettingsUiState(
            themeMode = themeMode,
            autoBackupTreeUri = treeUri,
            autoMirrorDownloads = mirrorDownloads,
            lastAutoBackupMs = lastBackupMs,
            statusMessage = statusPair.first,
            isErrorStatus = statusPair.second,
            importDialog = importDialog,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsUiState(),
    )

    fun setThemeMode(mode: ThemeMode) {
        repository.setThemeMode(mode)
    }

    fun setAutoBackupFolder(treeUri: Uri) {
        repository.setAutoBackupTree(treeUri)
        viewModelScope.launch {
            val ok = repository.syncAutoBackupNow()
            _status.value = if (ok) {
                "Auto-backup folder linked and synced." to false
            } else {
                "Auto-backup folder linked (will sync on changes)." to false
            }
        }
    }

    fun clearAutoBackupFolder() {
        repository.setAutoBackupTree(null)
        _status.value = "Auto-backup folder unlinked." to false
    }

    fun setAutoMirrorDownloads(enabled: Boolean) {
        repository.setAutoMirrorDownloads(enabled)
        if (enabled) {
            viewModelScope.launch {
                val ok = repository.syncAutoBackupNow()
                if (ok) {
                    _status.value = "Synced backup to Downloads/Olive." to false
                }
            }
        }
    }

    fun syncAutoBackupNow() {
        viewModelScope.launch {
            val ok = repository.syncAutoBackupNow()
            _status.value = if (ok) {
                "Auto-backup synced cleanly." to false
            } else {
                "Enable Downloads auto-mirror or pick an Auto-Backup folder first." to true
            }
        }
    }

    fun restoreFromAutoBackupFolder(treeUri: Uri) {
        viewModelScope.launch {
            val raw = withContext(Dispatchers.IO) {
                repository.autoBackupManager?.readFromTree(treeUri)
            }
            if (raw.isNullOrBlank()) {
                _status.value = "No olive-auto-backup.json found in that folder." to true
            } else {
                handleParsedBackup(raw, passphrase = null)
            }
        }
    }

    fun clearStatus() {
        _status.value = null to false
    }

    fun exportBackupToUri(context: Context, uri: Uri, passphrase: String?) {
        viewModelScope.launch {
            val result = runCatching {
                val payload = repository.exportBackup(passphrase)
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(payload.toByteArray(Charsets.UTF_8))
                    } ?: error("Could not open destination file.")
                }
            }
            if (result.isSuccess) {
                val kind = if (passphrase.isNullOrBlank()) "JSON backup" else "Encrypted backup"
                _status.value = "$kind saved." to false
            } else {
                _status.value = (result.exceptionOrNull()?.message ?: "Export failed.") to true
            }
        }
    }

    fun inspectBackupUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            val raw = runCatching {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        stream.readBytes().toString(Charsets.UTF_8)
                    } ?: error("Could not read selected file.")
                }
            }
            if (raw.isFailure) {
                _status.value = (raw.exceptionOrNull()?.message ?: "Unable to read backup.") to true
                return@launch
            }
            handleParsedBackup(raw.getOrThrow(), passphrase = null)
        }
    }

    fun submitImportPassphrase(rawContent: String, passphrase: String) {
        handleParsedBackup(rawContent, passphrase)
    }

    private fun handleParsedBackup(rawContent: String, passphrase: String?) {
        when (val parsed = repository.parseBackup(rawContent, passphrase)) {
            is BackupParseResult.Ready -> {
                _importDialog.value = ImportDialogState.ConfirmRestore(parsed.preview)
            }
            BackupParseResult.NeedsPassphrase -> {
                _importDialog.value = ImportDialogState.NeedsPassphrase(rawContent)
            }
            is BackupParseResult.Error -> {
                if (passphrase != null) {
                    _importDialog.value = ImportDialogState.NeedsPassphrase(rawContent, parsed.message)
                } else {
                    _importDialog.value = ImportDialogState.None
                    _status.value = parsed.message to true
                }
            }
        }
    }

    fun dismissImportDialog() {
        _importDialog.value = ImportDialogState.None
    }

    fun confirmRestore(preview: BackupPreview) {
        _importDialog.value = ImportDialogState.None
        viewModelScope.launch {
            val result = runCatching {
                repository.restoreBackup(preview.backup)
            }
            if (result.isSuccess) {
                _status.value = "Restored ${preview.profileCount} profile(s), ${preview.dailyEntryCount} entries." to false
            } else {
                _status.value = (result.exceptionOrNull()?.message ?: "Restore failed.") to true
            }
        }
    }

    class Factory(private val repository: OliveRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SettingsViewModel(repository) as T
        }
    }
}
