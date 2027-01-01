package com.olive.diary.ui.settings

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.olive.diary.data.backup.BackupParseResult
import com.olive.diary.data.backup.BackupPreview
import com.olive.diary.data.calendar.DeviceCalendar
import com.olive.diary.data.local.entity.ProfileEntity
import com.olive.diary.data.preferences.ThemeMode
import com.olive.diary.data.repository.OliveRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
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
    val lastAutoBackupMs: Long = 0L,
    val activeProfile: ProfileEntity? = null,
    val deviceCalendars: List<DeviceCalendar> = emptyList(),
    val showCalendarPicker: Boolean = false,
    val isCalendarLoading: Boolean = false,
    val statusMessage: String? = null,
    val isErrorStatus: Boolean = false,
    val importDialog: ImportDialogState = ImportDialogState.None,
)

/** ViewModel for theme switching, Google Calendar profile sync, encrypted auto-backup, and SAF export/import. */
@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModel(
    private val repository: OliveRepository,
) : ViewModel() {

    private val _status = MutableStateFlow<Pair<String?, Boolean>>(null to false)
    private val _importDialog = MutableStateFlow<ImportDialogState>(ImportDialogState.None)
    private val _calendarPickerState = MutableStateFlow<Triple<Boolean, Boolean, List<DeviceCalendar>>>(
        Triple(false, false, emptyList()),
    )

    private val activeProfileFlow = repository.activeProfileId
        .filterNotNull()
        .flatMapLatest { repository.observeProfile(it) }

    val uiState: StateFlow<SettingsUiState> = combine(
        repository.themeMode,
        repository.autoBackupTreeUri,
        repository.lastAutoBackupMs,
        _status,
        _importDialog,
        activeProfileFlow,
        _calendarPickerState,
    ) { values ->
        val themeMode = values[0] as ThemeMode
        val treeUri = values[1] as String?
        val lastBackupMs = values[2] as Long
        @Suppress("UNCHECKED_CAST")
        val statusPair = values[3] as Pair<String?, Boolean>
        val importDialog = values[4] as ImportDialogState
        val activeProfile = values[5] as ProfileEntity?
        @Suppress("UNCHECKED_CAST")
        val calState = values[6] as Triple<Boolean, Boolean, List<DeviceCalendar>>
        SettingsUiState(
            themeMode = themeMode,
            autoBackupTreeUri = treeUri,
            lastAutoBackupMs = lastBackupMs,
            activeProfile = activeProfile,
            showCalendarPicker = calState.first,
            isCalendarLoading = calState.second,
            deviceCalendars = calState.third,
            statusMessage = statusPair.first,
            isErrorStatus = statusPair.second,
            importDialog = importDialog,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsUiState(),
    )

    fun hasCalendarPermissions(): Boolean = repository.hasCalendarPermissions()

    fun openCalendarPicker() {
        viewModelScope.launch {
            _calendarPickerState.value = Triple(true, true, emptyList())
            val calendars = repository.listDeviceCalendars()
            _calendarPickerState.value = Triple(true, false, calendars)
        }
    }

    fun dismissCalendarPicker() {
        _calendarPickerState.value = Triple(false, false, emptyList())
    }

    fun linkCalendarToActiveProfile(calendar: DeviceCalendar) {
        val profile = uiState.value.activeProfile ?: return
        _calendarPickerState.value = Triple(false, false, emptyList())
        viewModelScope.launch {
            val syncedCount = repository.linkGoogleCalendar(profile.id, calendar)
            val msg = if (syncedCount > 0) {
                "Linked ${calendar.displayName} (${calendar.accountName}) to \"${profile.name}\" and synced $syncedCount reminder(s)."
            } else {
                "Linked ${calendar.displayName} (${calendar.accountName}) to \"${profile.name}\". All existing diary entries stay untouched."
            }
            _status.value = msg to false
        }
    }

    fun syncCalendarRemindersNow() {
        val profile = uiState.value.activeProfile ?: return
        if (!repository.hasCalendarPermissions()) {
            _status.value = "Calendar permission needed before syncing." to true
            return
        }
        viewModelScope.launch {
            val count = repository.syncProfileRemindersToGoogleCalendar(profile.id)
            _status.value = if (count > 0) {
                "Synced $count reminder(s) with Google Calendar." to false
            } else {
                "Requested Google Calendar sync for ${profile.googleAccountName ?: profile.name}." to false
            }
        }
    }

    fun disconnectGoogleCalendar() {
        val profile = uiState.value.activeProfile ?: return
        viewModelScope.launch {
            repository.unlinkGoogleCalendar(profile.id)
            _status.value = "Disconnected Google Calendar from \"${profile.name}\". Local data unchanged." to false
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        repository.setThemeMode(mode)
    }

    fun configureEncryptedAutoBackup(treeUri: Uri, passphrase: String) {
        repository.configureEncryptedAutoBackup(treeUri, passphrase)
        viewModelScope.launch {
            val ok = repository.syncAutoBackupNow()
            _status.value = if (ok) {
                "Encrypted auto-backup folder linked and synced." to false
            } else {
                "Encrypted auto-backup folder linked." to false
            }
        }
    }

    fun clearAutoBackupFolder() {
        repository.clearAutoBackupTree()
        _status.value = "Auto-backup folder unlinked." to false
    }

    fun syncAutoBackupNow() {
        viewModelScope.launch {
            val ok = repository.syncAutoBackupNow()
            _status.value = if (ok) {
                "Encrypted auto-backup synced." to false
            } else {
                "Link an Auto-Backup folder with a passphrase first." to true
            }
        }
    }

    fun restoreFromAutoBackupFolder(treeUri: Uri) {
        viewModelScope.launch {
            val raw = withContext(Dispatchers.IO) {
                repository.autoBackupManager?.readFromTree(treeUri)
            }
            if (raw.isNullOrBlank()) {
                _status.value = "No Olive auto-backup file found in that folder." to true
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
